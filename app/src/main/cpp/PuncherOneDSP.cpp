#include "PuncherOneDSP.h"

#include <algorithm>
#include <cmath>

#if defined(__SSE__) || defined(_M_IX86) || defined(_M_X64)
#include <xmmintrin.h>
#endif

namespace puncher {

namespace {

constexpr double kPi = 3.14159265358979323846;
constexpr double kButterworthQ = 0.70710678118654752440;
constexpr float kEpsilon = 1e-12f;
constexpr float kNoiseFloor = 1e-4f;
constexpr float kMaxBoostScale = 1.5f;

constexpr std::array<float, PuncherOneDSP::kNumBands> kBandBiasPos = {
    -1.0f,
    -0.333333f,
    +0.333333f,
    +1.0f
};

class ScopedDenormalGuard {
public:
    ScopedDenormalGuard() noexcept {
#if defined(__aarch64__)
        uint64_t fpcr = 0;
        asm volatile("mrs %0, fpcr" : "=r"(fpcr));
        prevState_ = fpcr;
        asm volatile("msr fpcr, %0" : : "r"(fpcr | (1ULL << 24)));
#elif defined(__arm__) && defined(__VFP_FP__) && !defined(__SOFTFP__)
        uint32_t fpscr = 0;
        asm volatile("vmrs %0, fpscr" : "=r"(fpscr));
        prevState_ = fpscr;
        asm volatile("vmsr fpscr, %0" : : "r"(fpscr | (1U << 24)));
#elif defined(__SSE__)
        prevState_ = _mm_getcsr();
        _mm_setcsr(prevState_ | 0x8040U);
#endif
    }

    ~ScopedDenormalGuard() noexcept {
#if defined(__aarch64__)
        asm volatile("msr fpcr, %0" : : "r"(prevState_));
#elif defined(__arm__) && defined(__VFP_FP__) && !defined(__SOFTFP__)
        asm volatile("vmsr fpscr, %0" : : "r"(prevState_));
#elif defined(__SSE__)
        _mm_setcsr(prevState_);
#endif
    }

private:
#if defined(__aarch64__)
    uint64_t prevState_ = 0;
#elif defined(__arm__) && defined(__VFP_FP__) && !defined(__SOFTFP__)
    uint32_t prevState_ = 0;
#elif defined(__SSE__)
    unsigned int prevState_ = 0;
#endif
};

inline float clampf(float v, float lo, float hi) noexcept {
    return (v < lo) ? lo : ((v > hi) ? hi : v);
}

inline float calcExpCoeff(double timeSec, double sampleRate) noexcept {
    if (timeSec <= 0.0 || sampleRate <= 0.0) return 0.0f;
    return static_cast<float>(std::exp(-1.0 / (timeSec * sampleRate)));
}

inline void computeBandFilterTargets(
    MultibandFilterMode mode,
    bool isolate,
    std::array<float, PuncherOneDSP::kNumBands>& outDryTarget,
    std::array<float, PuncherOneDSP::kNumBands>& outPunchTarget
) noexcept {
    switch (mode) {
        case MultibandFilterMode::KICK_ONLY:
            // Kick focus: Sub (<120Hz) + Low-Mid (120-800Hz)
            outPunchTarget = {1.0f, 1.0f, 0.0f, 0.0f};
            outDryTarget = isolate
                ? std::array<float, PuncherOneDSP::kNumBands>{1.0f, 1.0f, 0.0f, 0.0f}
                : std::array<float, PuncherOneDSP::kNumBands>{1.0f, 1.0f, 1.0f, 1.0f};
            break;
        case MultibandFilterMode::SNARE_ONLY:
            // Snare focus: Body (120-800Hz) + Crack/Snap (800-5000Hz)
            outPunchTarget = {0.0f, 1.0f, 1.0f, 0.0f};
            outDryTarget = isolate
                ? std::array<float, PuncherOneDSP::kNumBands>{0.0f, 1.0f, 1.0f, 0.0f}
                : std::array<float, PuncherOneDSP::kNumBands>{1.0f, 1.0f, 1.0f, 1.0f};
            break;
        case MultibandFilterMode::FULL:
        default:
            outPunchTarget = {1.0f, 1.0f, 1.0f, 1.0f};
            outDryTarget   = {1.0f, 1.0f, 1.0f, 1.0f};
            break;
    }
}

} // namespace

PuncherOneDSP::PuncherOneDSP() noexcept {
    prepare(48000.0, 512);
}

void PuncherOneDSP::prepare(double sampleRate, int32_t /*maxBlockSize*/) noexcept {
    sampleRate_ = (sampleRate < 8000.0) ? 8000.0 : ((sampleRate > 384000.0) ? 384000.0 : sampleRate);

    makeButterworthLPF(120.0, sampleRate_, lp120_);
    makeButterworthHPF(120.0, sampleRate_, hp120_);
    makeButterworthAPF(120.0, sampleRate_, ap120_);

    makeButterworthLPF(800.0, sampleRate_, lp800_);
    makeButterworthHPF(800.0, sampleRate_, hp800_);

    makeButterworthLPF(5000.0, sampleRate_, lp5000_);
    makeButterworthHPF(5000.0, sampleRate_, hp5000_);
    makeButterworthAPF(5000.0, sampleRate_, ap5000_);

    envCoeffs_.fastAttack  = calcExpCoeff(0.0001, sampleRate_);
    envCoeffs_.fastRelease = calcExpCoeff(0.0150, sampleRate_);
    envCoeffs_.slowAttack  = calcExpCoeff(0.0150, sampleRate_);
    envCoeffs_.slowRelease = calcExpCoeff(0.1200, sampleRate_);

    // Suavização de 6ms para punch, bias e crossfade do soft clipper (zero estalos/zipper noise)
    paramSmoothCoeff_ = calcExpCoeff(0.006, sampleRate_);
    // DC Blocker leve (~10 Hz) pré e pós saturação assimétrica
    dcBlockerCoeff_   = calcExpCoeff(1.0 / (2.0 * kPi * 10.0), sampleRate_);

    reset();
}

void PuncherOneDSP::reset() noexcept {
    for (auto& ch : channelStates_) {
        ch = ChannelCrossoverState{};
    }
    for (auto& env : bandEnvelopes_) {
        env = BandEnvelopeState{};
    }
    smoothedPunch_      = punchParam_.load(std::memory_order_relaxed);
    smoothedBias_       = biasParam_.load(std::memory_order_relaxed);
    smoothedClipperMix_ = clipperEnabledParam_.load(std::memory_order_relaxed) ? 1.0f : 0.0f;
    computeBandFilterTargets(
        static_cast<MultibandFilterMode>(filterModeParam_.load(std::memory_order_relaxed)),
        filterIsolateParam_.load(std::memory_order_relaxed),
        smoothedBandDryGain_,
        smoothedBandPunchGain_
    );

    uiLowHold_    = 0.0f;
    uiHighHold_   = 0.0f;
    uiClipGrHold_ = 0.0f;

    lowTransientActivity_.store(0.0f, std::memory_order_relaxed);
    highTransientActivity_.store(0.0f, std::memory_order_relaxed);
    clipperGrActivity_.store(0.0f, std::memory_order_relaxed);
}

void PuncherOneDSP::setPunch(float punchNormalized) noexcept {
    punchParam_.store(clampf(punchNormalized, 0.0f, 2.0f), std::memory_order_relaxed);
}

void PuncherOneDSP::setBias(float bias) noexcept {
    biasParam_.store(clampf(bias, -1.0f, 1.0f), std::memory_order_relaxed);
}

void PuncherOneDSP::setCurveType(CurveType curve) noexcept {
    curveParam_.store(static_cast<int32_t>(curve), std::memory_order_relaxed);
}

void PuncherOneDSP::setClipperEnabled(bool enabled) noexcept {
    clipperEnabledParam_.store(enabled, std::memory_order_relaxed);
}

void PuncherOneDSP::setFilterMode(MultibandFilterMode mode) noexcept {
    int32_t raw = static_cast<int32_t>(mode);
    if (raw < 0) raw = 0;
    else if (raw > 2) raw = 2;
    filterModeParam_.store(raw, std::memory_order_relaxed);
}

void PuncherOneDSP::setFilterIsolate(bool isolate) noexcept {
    filterIsolateParam_.store(isolate, std::memory_order_relaxed);
}

void PuncherOneDSP::setBypass(bool bypassed) noexcept {
    bypassParam_.store(bypassed, std::memory_order_relaxed);
}

void PuncherOneDSP::getTransientActivity(float& outLow, float& outHigh) const noexcept {
    outLow  = lowTransientActivity_.load(std::memory_order_relaxed);
    outHigh = highTransientActivity_.load(std::memory_order_relaxed);
}

void PuncherOneDSP::getTelemetry(float& outLow, float& outHigh, float& outClipperGr) const noexcept {
    outLow       = lowTransientActivity_.load(std::memory_order_relaxed);
    outHigh      = highTransientActivity_.load(std::memory_order_relaxed);
    outClipperGr = clipperGrActivity_.load(std::memory_order_relaxed);
}

inline float PuncherOneDSP::flushDenormal(float v) noexcept {
    return (std::abs(v) < kEpsilon) ? 0.0f : v;
}

inline float PuncherOneDSP::processBiquad(float x, const BiquadCoeffs& c, BiquadState& s) noexcept {
    const float y = c.b0 * x + s.z1;
    s.z1 = flushDenormal(c.b1 * x - c.a1 * y + s.z2);
    s.z2 = flushDenormal(c.b2 * x - c.a2 * y);
    return y;
}

void PuncherOneDSP::makeButterworthLPF(double freq, double sampleRate, BiquadCoeffs& out) noexcept {
    const double safeFreq = std::min(freq, sampleRate * 0.45);
    const double w0 = 2.0 * kPi * safeFreq / sampleRate;
    const double cosW0 = std::cos(w0);
    const double alpha = std::sin(w0) / (2.0 * kButterworthQ);
    const double invA0 = 1.0 / (1.0 + alpha);

    out.b0 = static_cast<float>(((1.0 - cosW0) * 0.5) * invA0);
    out.b1 = static_cast<float>((1.0 - cosW0) * invA0);
    out.b2 = out.b0;
    out.a1 = static_cast<float>((-2.0 * cosW0) * invA0);
    out.a2 = static_cast<float>((1.0 - alpha) * invA0);
}

void PuncherOneDSP::makeButterworthHPF(double freq, double sampleRate, BiquadCoeffs& out) noexcept {
    const double safeFreq = std::min(freq, sampleRate * 0.45);
    const double w0 = 2.0 * kPi * safeFreq / sampleRate;
    const double cosW0 = std::cos(w0);
    const double alpha = std::sin(w0) / (2.0 * kButterworthQ);
    const double invA0 = 1.0 / (1.0 + alpha);

    out.b0 = static_cast<float>(((1.0 + cosW0) * 0.5) * invA0);
    out.b1 = static_cast<float>(-(1.0 + cosW0) * invA0);
    out.b2 = out.b0;
    out.a1 = static_cast<float>((-2.0 * cosW0) * invA0);
    out.a2 = static_cast<float>((1.0 - alpha) * invA0);
}

void PuncherOneDSP::makeButterworthAPF(double freq, double sampleRate, BiquadCoeffs& out) noexcept {
    const double safeFreq = std::min(freq, sampleRate * 0.45);
    const double w0 = 2.0 * kPi * safeFreq / sampleRate;
    const double cosW0 = std::cos(w0);
    const double alpha = std::sin(w0) / (2.0 * kButterworthQ);
    const double invA0 = 1.0 / (1.0 + alpha);

    out.b0 = static_cast<float>((1.0 - alpha) * invA0);
    out.b1 = static_cast<float>((-2.0 * cosW0) * invA0);
    out.b2 = static_cast<float>((1.0 + alpha) * invA0);
    out.a1 = out.b1;
    out.a2 = out.b0;
}

inline void PuncherOneDSP::splitFourBands(
    float sample,
    ChannelCrossoverState& state,
    std::array<float, kNumBands>& outBands
) const noexcept {
    float lowBranch = processBiquad(sample, lp800_, state.split800.lp[0]);
    lowBranch       = processBiquad(lowBranch, lp800_, state.split800.lp[1]);

    float highBranch = processBiquad(sample, hp800_, state.split800.hp[0]);
    highBranch       = processBiquad(highBranch, hp800_, state.split800.hp[1]);

    // Compensação all-pass: garante soma exatamente unitária em magnitude (0.0 dB) quando Punch=0
    lowBranch  = processBiquad(lowBranch, ap5000_, state.ap5000);
    highBranch = processBiquad(highBranch, ap120_, state.ap120);

    float subBand = processBiquad(lowBranch, lp120_, state.split120.lp[0]);
    subBand       = processBiquad(subBand, lp120_, state.split120.lp[1]);

    float lowMidBand = processBiquad(lowBranch, hp120_, state.split120.hp[0]);
    lowMidBand       = processBiquad(lowMidBand, hp120_, state.split120.hp[1]);

    float highMidBand = processBiquad(highBranch, lp5000_, state.split5000.lp[0]);
    highMidBand       = processBiquad(highMidBand, lp5000_, state.split5000.lp[1]);

    float airBand = processBiquad(highBranch, hp5000_, state.split5000.hp[0]);
    airBand       = processBiquad(airBand, hp5000_, state.split5000.hp[1]);

    outBands[0] = subBand;
    outBands[1] = lowMidBand;
    outBands[2] = highMidBand;
    outBands[3] = airBand;
}

inline float PuncherOneDSP::shapeTransient(float t, CurveType curve) noexcept {
    t = clampf(t, 0.0f, 1.0f);
    switch (curve) {
        case CurveType::FLAT:
            return t;
        case CurveType::EXPONENTIAL:
            return t * t * t;
        case CurveType::S_CURVE:
            return t * t * (3.0f - 2.0f * t);
        case CurveType::LOGARITHMIC:
            return std::log1p(t * 9.0f) * 0.4342944819f;
        default:
            return t;
    }
}

inline float PuncherOneDSP::softClipAsymmetric(float x) noexcept {
    constexpr float kDrive = 1.15f;
    constexpr float kGainComp = 1.0f / kDrive;
    constexpr float kAsymAmount = 0.14f;

    const float dx = x * kDrive;
    const float dxSq = dx * dx;
    const float u = dx + kAsymAmount * (dxSq / (1.0f + dxSq));

    float y;
    if (u >= 3.0f) {
        y = 1.0f;
    } else if (u <= -3.0f) {
        y = -1.0f;
    } else {
        const float u2 = u * u;
        y = u * (27.0f + u2) / (27.0f + 9.0f * u2);
    }
    return y * kGainComp;
}

inline void PuncherOneDSP::publishTelemetry(
    float blockLowPeak,
    float blockHighPeak,
    float blockClipGrPeak,
    int32_t numFrames
) noexcept {
    const float transientDecay = static_cast<float>(
        std::exp(-static_cast<double>(numFrames) / (0.110 * sampleRate_))
    );
    const float clipGrDecay = static_cast<float>(
        std::exp(-static_cast<double>(numFrames) / (0.135 * sampleRate_))
    );

    uiLowHold_    = flushDenormal(std::max(blockLowPeak, uiLowHold_ * transientDecay));
    uiHighHold_   = flushDenormal(std::max(blockHighPeak, uiHighHold_ * transientDecay));
    uiClipGrHold_ = flushDenormal(std::max(blockClipGrPeak, uiClipGrHold_ * clipGrDecay));

    lowTransientActivity_.store(clampf(uiLowHold_, 0.0f, 1.0f), std::memory_order_relaxed);
    highTransientActivity_.store(clampf(uiHighHold_, 0.0f, 1.0f), std::memory_order_relaxed);
    clipperGrActivity_.store(clampf(uiClipGrHold_, 0.0f, 1.0f), std::memory_order_relaxed);
}

void PuncherOneDSP::processBlock(
    float* const* channelData,
    int32_t numChannels,
    int32_t numSamples
) noexcept {
    if (!channelData || numChannels <= 0 || numSamples <= 0) return;
    if (bypassParam_.load(std::memory_order_relaxed)) {
        publishTelemetry(0.0f, 0.0f, 0.0f, numSamples);
        return;
    }

    const int32_t activeChannels = (numChannels > kMaxChannels) ? kMaxChannels : numChannels;
    for (int32_t ch = 0; ch < activeChannels; ++ch) {
        if (!channelData[ch]) return;
    }

    ScopedDenormalGuard denormalGuard;

    const float targetPunch      = punchParam_.load(std::memory_order_relaxed);
    const float targetBias       = biasParam_.load(std::memory_order_relaxed);
    const auto curve             = static_cast<CurveType>(curveParam_.load(std::memory_order_relaxed));
    const float targetClipperMix = clipperEnabledParam_.load(std::memory_order_relaxed) ? 1.0f : 0.0f;
    const auto filterMode        = static_cast<MultibandFilterMode>(filterModeParam_.load(std::memory_order_relaxed));
    const bool filterIsolate     = filterIsolateParam_.load(std::memory_order_relaxed);

    std::array<float, kNumBands> targetDryGain{};
    std::array<float, kNumBands> targetPunchGain{};
    computeBandFilterTargets(filterMode, filterIsolate, targetDryGain, targetPunchGain);

    const float oneMinusSmooth = 1.0f - paramSmoothCoeff_;
    const float fastAtt = envCoeffs_.fastAttack;
    const float fastRel = envCoeffs_.fastRelease;
    const float slowAtt = envCoeffs_.slowAttack;
    const float slowRel = envCoeffs_.slowRelease;
    const float oneMinusFastAtt = 1.0f - fastAtt;
    const float oneMinusFastRel = 1.0f - fastRel;
    const float oneMinusSlowAtt = 1.0f - slowAtt;
    const float oneMinusSlowRel = 1.0f - slowRel;

    std::array<std::array<float, kNumBands>, kMaxChannels> bands{};
    float blockLowPeak = 0.0f;
    float blockHighPeak = 0.0f;
    float blockClipGrPeak = 0.0f;

    for (int32_t n = 0; n < numSamples; ++n) {
        smoothedPunch_      = paramSmoothCoeff_ * smoothedPunch_      + oneMinusSmooth * targetPunch;
        smoothedBias_       = paramSmoothCoeff_ * smoothedBias_       + oneMinusSmooth * targetBias;
        smoothedClipperMix_ = paramSmoothCoeff_ * smoothedClipperMix_ + oneMinusSmooth * targetClipperMix;
        for (int32_t b = 0; b < kNumBands; ++b) {
            smoothedBandDryGain_[b]   = paramSmoothCoeff_ * smoothedBandDryGain_[b]   + oneMinusSmooth * targetDryGain[b];
            smoothedBandPunchGain_[b] = paramSmoothCoeff_ * smoothedBandPunchGain_[b] + oneMinusSmooth * targetPunchGain[b];
        }

        for (int32_t ch = 0; ch < activeChannels; ++ch) {
            splitFourBands(channelData[ch][n], channelStates_[ch], bands[ch]);
        }

        std::array<float, kNumBands> bandExtraGain{};
        for (int32_t b = 0; b < kNumBands; ++b) {
            float peakAbs = std::abs(bands[0][b]);
            for (int32_t ch = 1; ch < activeChannels; ++ch) {
                const float mag = std::abs(bands[ch][b]);
                if (mag > peakAbs) peakAbs = mag;
            }

            BandEnvelopeState& env = bandEnvelopes_[b];
            env.fastEnv = (peakAbs > env.fastEnv)
                ? (fastAtt * env.fastEnv + oneMinusFastAtt * peakAbs)
                : (fastRel * env.fastEnv + oneMinusFastRel * peakAbs);
            env.slowEnv = (peakAbs > env.slowEnv)
                ? (slowAtt * env.slowEnv + oneMinusSlowAtt * peakAbs)
                : (slowRel * env.slowEnv + oneMinusSlowRel * peakAbs);

            env.fastEnv = flushDenormal(env.fastEnv);
            env.slowEnv = flushDenormal(env.slowEnv);

            const float diff = env.fastEnv - env.slowEnv;
            const float rawTransient = (diff > 0.0f) ? (diff / (env.fastEnv + kNoiseFloor)) : 0.0f;
            const float shaped = shapeTransient(rawTransient, curve);
            const float biasWeight = clampf(1.0f + smoothedBias_ * kBandBiasPos[b] * 0.85f, 0.15f, 1.85f);
            const float bandPunchMask = smoothedBandPunchGain_[b];

            const float weightedActivity = clampf(shaped * biasWeight * bandPunchMask, 0.0f, 1.0f);
            if (b < 2) {
                if (weightedActivity > blockLowPeak) blockLowPeak = weightedActivity;
            } else {
                if (weightedActivity > blockHighPeak) blockHighPeak = weightedActivity;
            }

            // Apenas o ganho extra do transiente ponderado por Bias e filtro multibanda; quando Punch=0, extra=0
            bandExtraGain[b] = shaped * biasWeight * smoothedPunch_ * kMaxBoostScale * bandPunchMask;
        }

        for (int32_t ch = 0; ch < activeChannels; ++ch) {
            const float drySum = bands[ch][0] * smoothedBandDryGain_[0]
                               + bands[ch][1] * smoothedBandDryGain_[1]
                               + bands[ch][2] * smoothedBandDryGain_[2]
                               + bands[ch][3] * smoothedBandDryGain_[3];
            const float transientAdd = bands[ch][0] * bandExtraGain[0]
                                     + bands[ch][1] * bandExtraGain[1]
                                     + bands[ch][2] * bandExtraGain[2]
                                     + bands[ch][3] * bandExtraGain[3];
            float out = drySum + transientAdd;

            auto& cs = channelStates_[ch];

            // Filtro DC-block leve antes do SoftClipper (mantém estado aquecido evitando estalos no toggle)
            const float preDc = out - cs.preDcPrevIn + dcBlockerCoeff_ * cs.preDcPrevOut;
            cs.preDcPrevIn = out;
            cs.preDcPrevOut = flushDenormal(preDc);

            if (smoothedClipperMix_ > 1e-5f) {
                const float clipped = softClipAsymmetric(preDc);
                const float postDc = clipped - cs.postDcPrevIn + dcBlockerCoeff_ * cs.postDcPrevOut;
                cs.postDcPrevIn = clipped;
                cs.postDcPrevOut = flushDenormal(postDc);

                const float absIn = std::abs(preDc);
                const float absOut = std::abs(postDc);
                if (absIn > 0.02f && absOut < absIn) {
                    const float grNorm = clampf((1.0f - (absOut / absIn)) * 3.2f * smoothedClipperMix_, 0.0f, 1.0f);
                    if (grNorm > blockClipGrPeak) blockClipGrPeak = grNorm;
                }

                // Crossfade suave entre sinal limpo e estágio SoftClipper (anti-estalo)
                out = out + smoothedClipperMix_ * (postDc - out);
            } else {
                cs.postDcPrevIn = preDc;
                cs.postDcPrevOut = flushDenormal(preDc);
            }

            channelData[ch][n] = out;
        }
    }

    publishTelemetry(blockLowPeak, blockHighPeak, blockClipGrPeak, numSamples);
}

void PuncherOneDSP::processBlockInterleaved(
    float* interleavedData,
    int32_t numChannels,
    int32_t numFrames
) noexcept {
    if (!interleavedData || numChannels <= 0 || numFrames <= 0) return;
    if (bypassParam_.load(std::memory_order_relaxed)) {
        publishTelemetry(0.0f, 0.0f, 0.0f, numFrames);
        return;
    }

    const int32_t activeChannels = (numChannels > kMaxChannels) ? kMaxChannels : numChannels;

    ScopedDenormalGuard denormalGuard;

    const float targetPunch      = punchParam_.load(std::memory_order_relaxed);
    const float targetBias       = biasParam_.load(std::memory_order_relaxed);
    const auto curve             = static_cast<CurveType>(curveParam_.load(std::memory_order_relaxed));
    const float targetClipperMix = clipperEnabledParam_.load(std::memory_order_relaxed) ? 1.0f : 0.0f;
    const auto filterMode        = static_cast<MultibandFilterMode>(filterModeParam_.load(std::memory_order_relaxed));
    const bool filterIsolate     = filterIsolateParam_.load(std::memory_order_relaxed);

    std::array<float, kNumBands> targetDryGain{};
    std::array<float, kNumBands> targetPunchGain{};
    computeBandFilterTargets(filterMode, filterIsolate, targetDryGain, targetPunchGain);

    const float oneMinusSmooth = 1.0f - paramSmoothCoeff_;
    const float fastAtt = envCoeffs_.fastAttack;
    const float fastRel = envCoeffs_.fastRelease;
    const float slowAtt = envCoeffs_.slowAttack;
    const float slowRel = envCoeffs_.slowRelease;
    const float oneMinusFastAtt = 1.0f - fastAtt;
    const float oneMinusFastRel = 1.0f - fastRel;
    const float oneMinusSlowAtt = 1.0f - slowAtt;
    const float oneMinusSlowRel = 1.0f - slowRel;

    std::array<std::array<float, kNumBands>, kMaxChannels> bands{};
    float blockLowPeak = 0.0f;
    float blockHighPeak = 0.0f;
    float blockClipGrPeak = 0.0f;

    for (int32_t n = 0; n < numFrames; ++n) {
        smoothedPunch_      = paramSmoothCoeff_ * smoothedPunch_      + oneMinusSmooth * targetPunch;
        smoothedBias_       = paramSmoothCoeff_ * smoothedBias_       + oneMinusSmooth * targetBias;
        smoothedClipperMix_ = paramSmoothCoeff_ * smoothedClipperMix_ + oneMinusSmooth * targetClipperMix;
        for (int32_t b = 0; b < kNumBands; ++b) {
            smoothedBandDryGain_[b]   = paramSmoothCoeff_ * smoothedBandDryGain_[b]   + oneMinusSmooth * targetDryGain[b];
            smoothedBandPunchGain_[b] = paramSmoothCoeff_ * smoothedBandPunchGain_[b] + oneMinusSmooth * targetPunchGain[b];
        }

        const int32_t baseIdx = n * numChannels;

        for (int32_t ch = 0; ch < activeChannels; ++ch) {
            splitFourBands(interleavedData[baseIdx + ch], channelStates_[ch], bands[ch]);
        }

        std::array<float, kNumBands> bandExtraGain{};
        for (int32_t b = 0; b < kNumBands; ++b) {
            float peakAbs = std::abs(bands[0][b]);
            for (int32_t ch = 1; ch < activeChannels; ++ch) {
                const float mag = std::abs(bands[ch][b]);
                if (mag > peakAbs) peakAbs = mag;
            }

            BandEnvelopeState& env = bandEnvelopes_[b];
            env.fastEnv = (peakAbs > env.fastEnv)
                ? (fastAtt * env.fastEnv + oneMinusFastAtt * peakAbs)
                : (fastRel * env.fastEnv + oneMinusFastRel * peakAbs);
            env.slowEnv = (peakAbs > env.slowEnv)
                ? (slowAtt * env.slowEnv + oneMinusSlowAtt * peakAbs)
                : (slowRel * env.slowEnv + oneMinusSlowRel * peakAbs);

            env.fastEnv = flushDenormal(env.fastEnv);
            env.slowEnv = flushDenormal(env.slowEnv);

            const float diff = env.fastEnv - env.slowEnv;
            const float rawTransient = (diff > 0.0f) ? (diff / (env.fastEnv + kNoiseFloor)) : 0.0f;
            const float shaped = shapeTransient(rawTransient, curve);
            const float biasWeight = clampf(1.0f + smoothedBias_ * kBandBiasPos[b] * 0.85f, 0.15f, 1.85f);
            const float bandPunchMask = smoothedBandPunchGain_[b];

            const float weightedActivity = clampf(shaped * biasWeight * bandPunchMask, 0.0f, 1.0f);
            if (b < 2) {
                if (weightedActivity > blockLowPeak) blockLowPeak = weightedActivity;
            } else {
                if (weightedActivity > blockHighPeak) blockHighPeak = weightedActivity;
            }

            bandExtraGain[b] = shaped * biasWeight * smoothedPunch_ * kMaxBoostScale * bandPunchMask;
        }

        for (int32_t ch = 0; ch < activeChannels; ++ch) {
            const float drySum = bands[ch][0] * smoothedBandDryGain_[0]
                               + bands[ch][1] * smoothedBandDryGain_[1]
                               + bands[ch][2] * smoothedBandDryGain_[2]
                               + bands[ch][3] * smoothedBandDryGain_[3];
            const float transientAdd = bands[ch][0] * bandExtraGain[0]
                                     + bands[ch][1] * bandExtraGain[1]
                                     + bands[ch][2] * bandExtraGain[2]
                                     + bands[ch][3] * bandExtraGain[3];
            float out = drySum + transientAdd;

            auto& cs = channelStates_[ch];

            const float preDc = out - cs.preDcPrevIn + dcBlockerCoeff_ * cs.preDcPrevOut;
            cs.preDcPrevIn = out;
            cs.preDcPrevOut = flushDenormal(preDc);

            if (smoothedClipperMix_ > 1e-5f) {
                const float clipped = softClipAsymmetric(preDc);
                const float postDc = clipped - cs.postDcPrevIn + dcBlockerCoeff_ * cs.postDcPrevOut;
                cs.postDcPrevIn = clipped;
                cs.postDcPrevOut = flushDenormal(postDc);

                const float absIn = std::abs(preDc);
                const float absOut = std::abs(postDc);
                if (absIn > 0.02f && absOut < absIn) {
                    const float grNorm = clampf((1.0f - (absOut / absIn)) * 3.2f * smoothedClipperMix_, 0.0f, 1.0f);
                    if (grNorm > blockClipGrPeak) blockClipGrPeak = grNorm;
                }

                out = out + smoothedClipperMix_ * (postDc - out);
            } else {
                cs.postDcPrevIn = preDc;
                cs.postDcPrevOut = flushDenormal(preDc);
            }

            interleavedData[baseIdx + ch] = out;
        }
    }

    publishTelemetry(blockLowPeak, blockHighPeak, blockClipGrPeak, numFrames);
}

} // namespace puncher
