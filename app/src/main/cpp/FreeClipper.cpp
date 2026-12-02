#include "FreeClipper.h"
#include <algorithm>
#include <cmath>

namespace {
constexpr float kTwoPi = 6.28318530718f;
constexpr float kDenormalThreshold = 1e-18f;

inline float flushDenormal(float v) noexcept {
    return (std::abs(v) < kDenormalThreshold) ? 0.0f : v;
}
} // namespace

FreeClipper::FreeClipper() {
    sampleRate_ = 48000;
    reset();
}

void FreeClipper::setSampleRate(int sampleRate) {
    if (sampleRate > 0) {
        sampleRate_ = sampleRate;
    }
    reset();
}

void FreeClipper::reset() {
    channelState_[0] = ChannelState{};
    channelState_[0].rngState = 2463534242u;

    channelState_[1] = ChannelState{};
    channelState_[1].rngState = 362436069u; // Decorrelated L/R seed for stereo erosion
}

void FreeClipper::setInputGain(float gaindB) {
    float clampedDb = std::clamp(gaindB, -36.0f, 36.0f);
    inputGainLinear_.store(std::pow(10.0f, clampedDb / 20.0f), std::memory_order_relaxed);
}

void FreeClipper::setOutputGain(float gaindB) {
    float clampedDb = std::clamp(gaindB, -36.0f, 36.0f);
    outputGainLinear_.store(std::pow(10.0f, clampedDb / 20.0f), std::memory_order_relaxed);
}

void FreeClipper::setThreshold(float threshold) {
    threshold_.store(std::max(0.01f, threshold), std::memory_order_relaxed);
}

void FreeClipper::setSoftness(float softness) {
    softness_.store(std::clamp(softness, 0.0f, 1.0f), std::memory_order_relaxed);
}

void FreeClipper::setShape(int shape) {
    shape_.store(std::clamp(shape, 0, 9), std::memory_order_relaxed);
}

void FreeClipper::setMix(float mix) {
    mixLinear_.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed);
}

void FreeClipper::setErosionAmount(float erosion) {
    erosionAmount_.store(std::clamp(erosion, 0.0f, 1.0f), std::memory_order_relaxed);
}

float FreeClipper::getErosionAmount() const {
    return erosionAmount_.load(std::memory_order_relaxed);
}

void FreeClipper::setSlewAmount(float slew) {
    slewAmount_.store(std::clamp(slew, 0.0f, 1.0f), std::memory_order_relaxed);
}

float FreeClipper::getSlewAmount() const {
    return slewAmount_.load(std::memory_order_relaxed);
}

void FreeClipper::setAsymmetry(float asymmetry) {
    asymmetry_.store(std::clamp(asymmetry, -1.0f, 1.0f), std::memory_order_relaxed);
}

float FreeClipper::getAsymmetry() const {
    return asymmetry_.load(std::memory_order_relaxed);
}

void FreeClipper::setEnableDPC(bool enable) {
    enableDPC_.store(enable, std::memory_order_relaxed);
}

bool FreeClipper::getEnableDPC() const {
    return enableDPC_.load(std::memory_order_relaxed);
}

void FreeClipper::setDpcCutoff(float cutoffHz) {
    dpcCutoffHz_.store(std::clamp(cutoffHz, 200.0f, 20000.0f), std::memory_order_relaxed);
}

float FreeClipper::getDpcCutoff() const {
    return dpcCutoffHz_.load(std::memory_order_relaxed);
}

void FreeClipper::setDpcDetailMix(float mix) {
    dpcDetailMix_.store(std::clamp(mix, 0.0f, 2.0f), std::memory_order_relaxed);
}

float FreeClipper::getDpcDetailMix() const {
    return dpcDetailMix_.load(std::memory_order_relaxed);
}

inline float FreeClipper::nextWhiteNoise(ChannelState& state) noexcept {
    // Fast xorshift32 PRNG in [-1.0, +1.0] (mobile real-time safe, avoids rand())
    uint32_t x = state.rngState;
    x ^= (x << 13);
    x ^= (x >> 17);
    x ^= (x << 5);
    state.rngState = x;
    return (static_cast<float>(x) * (1.0f / 2147483647.5f)) - 1.0f;
}

inline float FreeClipper::highPassSample(float x, float& prevIn, float& prevOut, float alpha) noexcept {
    float y = alpha * (prevOut + x - prevIn);
    prevIn = x;
    prevOut = flushDenormal(y);
    return y;
}

float FreeClipper::applyClipCurve(float sample, float ceiling, float softness, int shape) noexcept {
    const float T = std::max(1e-5f, ceiling);
    const float u = sample / T;

    switch (shape) {
        case 0: {
            // 0: Hard Clip
            return std::clamp(sample, -T, T);
        }
        case 1: {
            // 1: Cubic Soft Clip (preserves FreeClip soft-knee behavior)
            if (softness < 0.01f) return std::clamp(sample, -T, T);
            constexpr float limit = 1.5f;
            if (u > limit) return T;
            if (u < -limit) return -T;
            const float normDenom = std::max(0.05f, 1.0f - (softness / 3.0f));
            const float outNorm = (u - (u * u * u) / 3.0f * softness) / normDenom;
            return std::clamp(outNorm * T, -T, T);
        }
        case 2: {
            // 2: Quintic Soft Clip
            if (softness < 0.01f) return std::clamp(sample, -T, T);
            const float clampedU = std::clamp(u, -1.0f, 1.0f);
            const float u3 = clampedU * clampedU * clampedU;
            const float u5 = u3 * clampedU * clampedU;
            const float poly = clampedU - (2.0f / 3.0f) * u3 * softness + (1.0f / 5.0f) * u5 * softness;
            const float norm = 1.0f - (2.0f / 3.0f) * softness + (1.0f / 5.0f) * softness;
            return (poly / (norm > 0.001f ? norm : 1.0f)) * T;
        }
        case 3: {
            // 3: Tanh (Analog Tape)
            const float drive = 1.0f + softness * 1.5f;
            return T * std::tanh(u * drive) / std::tanh(drive);
        }
        case 4: {
            // 4: Arctan (Tube Saturation)
            constexpr float TWO_OVER_PI = 0.63661977236f;
            constexpr float HALF_PI = 1.57079632679f;
            const float drive = 1.0f + softness * 3.0f;
            return T * TWO_OVER_PI * std::atan(HALF_PI * u * drive) / (TWO_OVER_PI * std::atan(HALF_PI * drive));
        }
        case 5: {
            // 5: Sine / Half-Sine
            constexpr float HALF_PI = 1.57079632679f;
            const float clampedU = std::clamp(u, -1.0f, 1.0f);
            return T * std::sin(clampedU * HALF_PI);
        }
        case 6: {
            // 6: Algebraic / Rational Soft Knee
            const float drive = 1.0f + softness * 2.0f;
            const float uDriven = u * drive;
            return T * (uDriven / std::sqrt(1.0f + uDriven * uDriven));
        }
        case 7: {
            // 7: Wavefolder / Foldback Distortion
            float foldU = u * (1.0f + softness * 2.0f);
            int safety = 0;
            while (std::abs(foldU) > 1.0f && safety < 8) {
                if (foldU > 1.0f) foldU = 2.0f - foldU;
                else if (foldU < -1.0f) foldU = -2.0f - foldU;
                safety++;
            }
            return std::clamp(foldU * T, -T, T);
        }
        case 8: {
            // 8: Diode / Asymmetric Germanium
            if (u >= 0.0f) {
                const float posDrive = 1.0f + softness * 2.5f;
                const float sat = (1.0f - std::exp(-u * posDrive)) / (1.0f - std::exp(-posDrive));
                return sat * T;
            } else {
                const float negSat = std::clamp(-u, 0.0f, 1.0f);
                return -negSat * T;
            }
        }
        case 9: {
            // 9: Asymptotic Overdrive / Exponential
            const float sign = (u >= 0.0f) ? 1.0f : -1.0f;
            const float absU = std::abs(u);
            const float drive = 1.0f + softness * 4.0f;
            const float sat = 1.0f - std::exp(-absU * drive);
            return sign * sat * T;
        }
        default:
            return std::clamp(sample, -T, T);
    }
}

inline float FreeClipper::applyDPC(
    float dryBeforeClip,
    float clippedSample,
    float dpcAmount,
    float hpAlpha,
    ChannelState& state
) noexcept {
    if (dpcAmount <= 0.0001f) {
        return clippedSample;
    }

    // Extract high-frequency transient/detail component (zero latency)
    const float detailHigh = highPassSample(
        dryBeforeClip,
        state.hpDetailPrevIn,
        state.hpDetailPrevOut,
        hpAlpha
    );

    // Measure how strongly the peak was compressed/clipped and re-inject crisp detail
    const float compressionFactor = std::clamp(
        std::abs(dryBeforeClip - clippedSample) / std::max(1e-5f, std::abs(dryBeforeClip)),
        0.0f,
        1.0f
    );
    const float boost = detailHigh * dpcAmount * (0.35f + 0.65f * compressionFactor);
    return clippedSample + boost;
}

inline float FreeClipper::processSample(
    float rawInput,
    const Params& p,
    float srScale,
    float hpNoiseAlpha,
    float hpDetailAlpha,
    ChannelState& state
) noexcept {
    // 1. Input gain (zero lookahead buffer)
    float x = rawInput * p.inputGainLinear;

    // 2. SlewStep Limiting (limits sample-to-sample delta y / delta t before clipping)
    if (p.slewAmount > 0.0001f) {
        const float slewSq = p.slewAmount * p.slewAmount;
        const float maxDelta = (1.5f + (0.08f - 1.5f) * slewSq) * srScale;
        const float delta = x - state.prevSlewSample;
        const float clampedDelta = std::clamp(delta, -maxDelta, maxDelta);
        x = state.prevSlewSample + clampedDelta;
    }
    state.prevSlewSample = flushDenormal(x);

    const float preClipSignal = x;
    const float ceiling = std::max(1e-4f, p.threshold);

    // 3. Erosion Clipping (high-pass white noise modulates threshold near ceiling)
    const float white = nextWhiteNoise(state);
    const float hpNoise = highPassSample(white, state.hpNoisePrevIn, state.hpNoisePrevOut, hpNoiseAlpha);
    const float overDrive = std::max(0.0f, std::abs(x) - ceiling * 0.75f) / std::max(1e-5f, ceiling);
    const float erosionMod = hpNoise * p.erosionAmount * std::clamp(overDrive * 2.0f, 0.0f, 1.0f) * (ceiling * 0.25f);

    // 4. Asymmetric Threshold (independent positive and negative ceilings)
    const float posCeiling = std::max(1e-5f, ceiling * (1.0f + std::max(0.0f, p.asymmetry * 0.5f)) + erosionMod);
    const float negCeiling = std::max(1e-5f, ceiling * (1.0f + std::max(0.0f, -p.asymmetry * 0.5f)) - erosionMod);

    // 5. FreeClip Saturation Curve applied per half-cycle
    const float activeCeiling = (x >= 0.0f) ? posCeiling : negCeiling;
    const float clipped = applyClipCurve(x, activeCeiling, p.softness, p.shape);

    // 6. DPC (Detail Preserving Clipping) - preserves transient sharpness without lookahead
    const float dpcAmount = p.enableDPC ? p.dpcDetailMix : 0.0f;
    const float detailed = applyDPC(preClipSignal, clipped, dpcAmount, hpDetailAlpha, state);

    // Final safety ceiling guard so DPC boost cannot cause unwanted spikes
    const float posSafetyLimit = std::max(posCeiling, ceiling) * 1.05f;
    const float negSafetyLimit = std::max(negCeiling, ceiling) * 1.05f;
    const float finalSample = std::clamp(detailed, -negSafetyLimit, posSafetyLimit);

    // 7. Output gain & wet/dry blend
    const float wetOut = finalSample * p.outputGainLinear;
    return rawInput * (1.0f - p.mixLinear) + wetOut * p.mixLinear;
}

void FreeClipper::process(float* buffer, int numFrames) {
    if (bypass_ || !buffer || numFrames <= 0) return;

    // Load parameters lock-free once per block
    Params p;
    p.inputGainLinear  = inputGainLinear_.load(std::memory_order_relaxed);
    p.outputGainLinear = outputGainLinear_.load(std::memory_order_relaxed);
    p.threshold        = threshold_.load(std::memory_order_relaxed);
    p.softness         = softness_.load(std::memory_order_relaxed);
    p.shape            = shape_.load(std::memory_order_relaxed);
    p.mixLinear        = mixLinear_.load(std::memory_order_relaxed);
    p.erosionAmount    = erosionAmount_.load(std::memory_order_relaxed);
    p.slewAmount       = slewAmount_.load(std::memory_order_relaxed);
    p.asymmetry        = asymmetry_.load(std::memory_order_relaxed);
    p.enableDPC        = enableDPC_.load(std::memory_order_relaxed);
    p.dpcCutoffHz      = dpcCutoffHz_.load(std::memory_order_relaxed);
    p.dpcDetailMix     = dpcDetailMix_.load(std::memory_order_relaxed);

    const float sr = (sampleRate_ > 0) ? static_cast<float>(sampleRate_) : 48000.0f;
    const float srScale = 48000.0f / sr;
    const float hpNoiseAlpha = std::clamp(1.0f - (1.0f - 0.65f) * srScale, 0.25f, 0.92f);
    const float hpDetailAlpha = std::clamp(sr / (sr + kTwoPi * p.dpcCutoffHz), 0.10f, 0.98f);

    for (int i = 0; i < numFrames; ++i) {
        const int idxL = i * 2;
        const int idxR = idxL + 1;
        buffer[idxL] = processSample(buffer[idxL], p, srScale, hpNoiseAlpha, hpDetailAlpha, channelState_[0]);
        buffer[idxR] = processSample(buffer[idxR], p, srScale, hpNoiseAlpha, hpDetailAlpha, channelState_[1]);
    }
}
