#include "RComp.h"
#include <cmath>
#include <algorithm>
#include <cstring>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

RComp::RComp() {
    lookaheadCapacity_ = 4096;
    lookaheadBufferL_.resize(lookaheadCapacity_, 0.0f);
    lookaheadBufferR_.resize(lookaheadCapacity_, 0.0f);
    fftBufferL_.resize(512, 0.0f);
    fftBufferR_.resize(512, 0.0f);
    spectrumMagnitudes_.resize(64, 0.0f);

    for (int i = 0; i < 4; ++i) {
        bandGrDb_[i].store(0.0f);
    }

    // Default 4-Band Frequency Nodes (Hz, GainOffset dB, Q, RatioMult, Granularity, TextureType, Active)
    // All offsets & granularities start at 0 so the plugin imparts zero unwanted effect until raised.
    nodes_[0] = { 80.0f,    0.0f, 0.707f, 1.0f, 0.0f, 0, true }; // Sub/Low
    nodes_[1] = { 450.0f,   0.0f, 1.0f,   1.0f, 0.0f, 0, true }; // Low-Mid
    nodes_[2] = { 2500.0f,  0.0f, 1.0f,   1.0f, 0.0f, 0, true }; // High-Mid
    nodes_[3] = { 9000.0f,  0.0f, 0.707f, 1.0f, 0.0f, 0, true }; // High/Air

    updateCoefficients();
    updateFilterbankCoefficients();
}

void RComp::setSampleRate(int sampleRate) {
    sampleRate_ = sampleRate > 0 ? sampleRate : 48000;
    updateCoefficients();
    updateFilterbankCoefficients();
}

void RComp::setThreshold(float threshDb) {
    thresholdDb_ = std::clamp(threshDb, -60.0f, 0.0f);
}

void RComp::setRatio(float ratio) {
    ratio_ = std::max(1.0f, ratio);
}

void RComp::setAttack(float attackMs) {
    attackMs_ = std::max(0.01f, attackMs); // Sub-millisecond precision down to 0.01ms (10 microseconds)
    updateCoefficients();
}

void RComp::setRelease(float releaseMs) {
    releaseMs_ = std::max(0.1f, releaseMs);
    updateCoefficients();
}

void RComp::setKnee(float kneeDb) {
    kneeDb_ = std::clamp(kneeDb, 0.0f, 24.0f);
}

void RComp::setMakeupGain(float gainDb) {
    makeupGainDb_ = std::clamp(gainDb, -24.0f, 24.0f);
}

void RComp::setAutoMakeup(bool enabled) {
    autoMakeup_ = enabled;
}

void RComp::setMix(float mix) {
    mix_ = std::clamp(mix, 0.0f, 1.0f);
}

void RComp::setStereoLink(float link) {
    stereoLink_ = std::clamp(link, 0.0f, 1.0f);
}

void RComp::setSidechainHpf(float freqHz) {
    sidechainHpfFreq_ = std::clamp(freqHz, 10.0f, 1000.0f);
    updateCoefficients();
}

void RComp::setGranularityMode(int mode) {
    granularityMode_ = static_cast<GranularityMode>(std::clamp(mode, 0, 3));
}

void RComp::setGranularity(float granularity) {
    granularity_ = std::clamp(granularity, 0.0f, 1.0f);
}

void RComp::setLookahead(float lookaheadMs, bool enabled) {
    lookaheadMs_ = std::clamp(lookaheadMs, 0.0f, 20.0f);
    lookaheadEnabled_ = enabled;
    updateCoefficients();
}

void RComp::setTimeFreqMode(int mode) {
    timeFreqMode_ = static_cast<TimeFreqMode>(std::clamp(mode, 0, 3));
}

void RComp::setNodeParams(int index, float freq, float gainDb, float q, float ratioMult, float granularity, bool active) {
    if (index >= 0 && index < 4) {
        nodes_[index].freq = std::clamp(freq, 20.0f, 20000.0f);
        nodes_[index].gainDb = std::clamp(gainDb, -24.0f, 24.0f);
        nodes_[index].q = std::clamp(q, 0.1f, 10.0f);
        nodes_[index].ratioMult = std::clamp(ratioMult, 0.2f, 5.0f);
        nodes_[index].granularity = std::clamp(granularity, 0.0f, 1.0f);
        nodes_[index].active = active;
        updateFilterbankCoefficients();
    }
}

void RComp::setNodeTextureType(int index, int textureType) {
    if (index >= 0 && index < 4) {
        nodes_[index].textureType = std::clamp(textureType, 0, 7);
    }
}

ProCompNode RComp::getNodeParams(int index) const {
    if (index >= 0 && index < 4) {
        return nodes_[index];
    }
    return ProCompNode{};
}

void RComp::updateCoefficients() {
    if (sampleRate_ <= 0) return;

    // Granularity scaling modifies the effective attack/release timing sensitivity
    float granMult = 1.0f;
    switch (granularityMode_) {
        case GranularityMode::SMOOTH:     granMult = 1.6f * (1.0f + 0.5f * (1.0f - granularity_)); break;
        case GranularityMode::STANDARD:   granMult = 1.0f; break;
        case GranularityMode::AGGRESSIVE: granMult = 0.5f * (1.0f - 0.4f * granularity_); break;
        case GranularityMode::EXTREME:    granMult = 0.15f * (1.0f - 0.5f * granularity_); break;
    }

    float effectiveAttackMs = std::max(0.005f, attackMs_ * granMult);
    float effectiveReleaseMs = std::max(0.05f, releaseMs_ * granMult);

    attackCoef_ = std::exp(-1.0f / (effectiveAttackMs * 0.001f * sampleRate_));
    releaseCoef_ = std::exp(-1.0f / (effectiveReleaseMs * 0.001f * sampleRate_));

    // Per-band granular & dynamic micro-envelope coefficients
    bandSlowAtkCoef_ = std::exp(-1.0f / (0.012f * sampleRate_));
    bandSlowRelCoef_ = std::exp(-1.0f / (0.090f * sampleRate_));
    bandFastAtkCoef_ = std::exp(-1.0f / (0.0012f * sampleRate_));
    bandFastRelCoef_ = std::exp(-1.0f / (0.025f * sampleRate_));

    // Sidechain HPF (1-pole high-pass)
    float w = 2.0f * static_cast<float>(M_PI) * sidechainHpfFreq_ / static_cast<float>(sampleRate_);
    scHpfCoef_ = 1.0f / (1.0f + w);

    // Per-band texture filter & DC-blocker coefficients
    float sr = static_cast<float>(sampleRate_);
    dcBlockCoef_ = std::exp(-2.0f * static_cast<float>(M_PI) * 18.0f / sr);
    tapeLpCoef_ = 1.0f - std::exp(-2.0f * static_cast<float>(M_PI) * 7200.0f / sr);
    crunchLpCoef_ = 1.0f - std::exp(-2.0f * static_cast<float>(M_PI) * 950.0f / sr);

    // Lookahead delay in samples
    if (lookaheadEnabled_ && lookaheadMs_ > 0.0f) {
        lookaheadDelaySamples_ = static_cast<size_t>(lookaheadMs_ * 0.001f * sampleRate_);
        if (lookaheadDelaySamples_ >= lookaheadCapacity_ - 16) {
            lookaheadDelaySamples_ = lookaheadCapacity_ - 16;
        }
    } else {
        lookaheadDelaySamples_ = 0;
    }
}

static void calculateBiquadBandpass(float freq, float q, float sampleRate, RComp::BiquadState& biquad) {
    float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
    float alpha = std::sin(w0) / (2.0f * q);
    float a0 = 1.0f + alpha;

    biquad.b0 = alpha / a0;
    biquad.b1 = 0.0f;
    biquad.b2 = -alpha / a0;
    biquad.a1 = (-2.0f * std::cos(w0)) / a0;
    biquad.a2 = (1.0f - alpha) / a0;
}

static void calculateBiquadLowpass(float freq, float q, float sampleRate, RComp::BiquadState& biquad) {
    float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
    float cosw = std::cos(w0);
    float alpha = std::sin(w0) / (2.0f * q);
    float a0 = 1.0f + alpha;

    biquad.b0 = ((1.0f - cosw) / 2.0f) / a0;
    biquad.b1 = (1.0f - cosw) / a0;
    biquad.b2 = ((1.0f - cosw) / 2.0f) / a0;
    biquad.a1 = (-2.0f * cosw) / a0;
    biquad.a2 = (1.0f - alpha) / a0;
}

static void calculateBiquadHighpass(float freq, float q, float sampleRate, RComp::BiquadState& biquad) {
    float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
    float cosw = std::cos(w0);
    float alpha = std::sin(w0) / (2.0f * q);
    float a0 = 1.0f + alpha;

    biquad.b0 = ((1.0f + cosw) / 2.0f) / a0;
    biquad.b1 = (-(1.0f + cosw)) / a0;
    biquad.b2 = ((1.0f + cosw) / 2.0f) / a0;
    biquad.a1 = (-2.0f * cosw) / a0;
    biquad.a2 = (1.0f - alpha) / a0;
}

void RComp::updateFilterbankCoefficients() {
    if (sampleRate_ <= 0) return;
    float sr = static_cast<float>(sampleRate_);

    calculateBiquadLowpass(nodes_[0].freq, nodes_[0].q, sr, bandFilters_.lowL);
    bandFilters_.lowR = bandFilters_.lowL;

    calculateBiquadBandpass(nodes_[1].freq, nodes_[1].q, sr, bandFilters_.midLowL);
    bandFilters_.midLowR = bandFilters_.midLowL;

    calculateBiquadBandpass(nodes_[2].freq, nodes_[2].q, sr, bandFilters_.midHighL);
    bandFilters_.midHighR = bandFilters_.midHighL;

    calculateBiquadHighpass(nodes_[3].freq, nodes_[3].q, sr, bandFilters_.highL);
    bandFilters_.highR = bandFilters_.highL;
}

float RComp::computeStaticCharacteristic(float inDb, float bandThresh, float bandRatio, float bandKnee) const {
    float overDb = inDb - bandThresh;
    if (overDb <= -bandKnee / 2.0f) {
        return 0.0f; // Below threshold & knee
    } else if (std::abs(overDb) <= bandKnee / 2.0f && bandKnee > 0.001f) {
        // Soft knee quadratic interpolation
        float x = overDb + bandKnee / 2.0f;
        return ((1.0f - 1.0f / bandRatio) * (x * x)) / (2.0f * bandKnee);
    } else {
        // Above knee: linear compression
        return overDb * (1.0f - 1.0f / bandRatio);
    }
}

float RComp::processDetector(float inL, float inR, float& envState) {
    // 1-pole Sidechain HPF: y[n] = a * (y[n-1] + x[n] - x[n-1])
    scHpfOutL_ = scHpfCoef_ * (scHpfOutL_ + inL - scHpfPrevInL_);
    scHpfPrevInL_ = inL;
    scHpfOutR_ = scHpfCoef_ * (scHpfOutR_ + inR - scHpfPrevInR_);
    scHpfPrevInR_ = inR;

    float absL = std::abs(scHpfOutL_);
    float absR = std::abs(scHpfOutR_);

    // Stereo Link blending
    float peakMax = std::max(absL, absR);
    float linkedPeak = (1.0f - stereoLink_) * absL + stereoLink_ * (0.5f * (absL + absR) + 0.5f * peakMax);

    // Granularity-adaptive detection (RMS vs Peak blending)
    float targetKey = linkedPeak;
    if (granularityMode_ == GranularityMode::SMOOTH) {
        rmsAccum_ = 0.98f * rmsAccum_ + 0.02f * (linkedPeak * linkedPeak);
        targetKey = std::sqrt(std::max(1e-10f, rmsAccum_));
    } else if (granularityMode_ == GranularityMode::STANDARD) {
        rmsAccum_ = 0.92f * rmsAccum_ + 0.08f * (linkedPeak * linkedPeak);
        float rms = std::sqrt(std::max(1e-10f, rmsAccum_));
        targetKey = 0.6f * linkedPeak + 0.4f * rms;
    } else if (granularityMode_ == GranularityMode::AGGRESSIVE) {
        targetKey = linkedPeak;
    } else if (granularityMode_ == GranularityMode::EXTREME) {
        targetKey = linkedPeak * (1.0f + 0.2f * granularity_);
    }

    float inDb = (targetKey < 1e-6f) ? -120.0f : 20.0f * std::log10(targetKey);
    float targetGrDb = computeStaticCharacteristic(inDb, thresholdDb_, ratio_, kneeDb_);

    // Ballistics envelope smoothing
    if (targetGrDb > envState) {
        envState = attackCoef_ * envState + (1.0f - attackCoef_) * targetGrDb;
    } else {
        envState = releaseCoef_ * envState + (1.0f - releaseCoef_) * targetGrDb;
    }

    return envState;
}

void RComp::processBandTexture(int bandIdx, float& sampleL, float& sampleR, float amount, float granModeScale, int textureType) {
    if (amount <= 0.001f) return;

    auto& ringL = bandFilters_.grainRingL[bandIdx];
    auto& ringR = bandFilters_.grainRingR[bandIdx];
    const int wIdx = bandFilters_.grainWriteIdx[bandIdx];
    ringL[wIdx] = sampleL;
    ringR[wIdx] = sampleR;
    bandFilters_.grainWriteIdx[bandIdx] = (wIdx + 1) & (BandFilterBank::kGrainRingSize - 1);

    auto tapL = [&](int delay) -> float {
        return ringL[(wIdx - delay) & (BandFilterBank::kGrainRingSize - 1)];
    };
    auto tapR = [&](int delay) -> float {
        return ringR[(wIdx - delay) & (BandFilterBank::kGrainRingSize - 1)];
    };

    auto dcBlockL = [&](float x) -> float {
        float y = x - bandFilters_.dcInL[bandIdx] + dcBlockCoef_ * bandFilters_.dcOutL[bandIdx];
        bandFilters_.dcInL[bandIdx] = x;
        bandFilters_.dcOutL[bandIdx] = y;
        return y;
    };
    auto dcBlockR = [&](float x) -> float {
        float y = x - bandFilters_.dcInR[bandIdx] + dcBlockCoef_ * bandFilters_.dcOutR[bandIdx];
        bandFilters_.dcInR[bandIdx] = x;
        bandFilters_.dcOutR[bandIdx] = y;
        return y;
    };

    const float slowEnv = bandFilters_.slowEnv[bandIdx];
    const float fastEnv = bandFilters_.fastEnv[bandIdx];
    const float crest = fastEnv / std::max(slowEnv, 1e-4f);
    const float transientExcess = std::clamp(crest - 1.0f, 0.0f, 2.5f);
    const float levelSense = (slowEnv > 0.002f) ? std::clamp(0.22f / std::max(slowEnv, 0.05f), 1.0f, 3.0f) : 1.0f;
    const float detectorGain = granModeScale * (1.0f + 0.32f * transientExcess);

    float outL = sampleL;
    float outR = sampleR;

    const BandTextureType mode = static_cast<BandTextureType>(std::clamp(textureType, 0, 7));

    switch (mode) {
        case BandTextureType::GRANULAR: {
            float& phase = bandFilters_.grainPhase[bandIdx];
            phase += 0.032f + 0.075f * amount;
            if (phase >= 1.0f) phase -= 1.0f;
            float win = 1.0f - std::abs(2.0f * phase - 1.0f);

            float gL = 0.48f * tapL(7) + (0.28f + 0.14f * win) * tapL(23) + (0.24f - 0.10f * win) * tapL(47);
            float gR = 0.48f * tapR(7) + (0.28f + 0.14f * (1.0f - win)) * tapR(23) + (0.24f - 0.10f * (1.0f - win)) * tapR(47);

            float mixGrain = 0.25f + 0.45f * amount;
            float inL = sampleL * 0.72f + gL * mixGrain;
            float inR = sampleR * 0.72f + gR * mixGrain;

            float drive = std::min(1.0f + amount * detectorGain * 2.2f * levelSense, 10.0f);
            float norm = 1.0f / std::max(0.68f * std::tanh(drive * 0.75f), 0.75f);
            float microMod = 1.0f / (1.0f + transientExcess * amount * granModeScale * 0.45f);
            float thicken = 1.0f + 0.18f * amount;

            outL = std::tanh(inL * drive) * norm * microMod * thicken;
            outR = std::tanh(inR * drive) * norm * microMod * thicken;
            break;
        }

        case BandTextureType::WARM_TAPE_GRANULAR: {
            // Magnetic tape hysteresis + warm 2nd harmonic thickness + micro-granular cluster taps
            float thickL = sampleL * 0.74f + (0.34f * tapL(9) + 0.22f * tapL(31)) * (0.50f + 0.50f * amount);
            float thickR = sampleR * 0.74f + (0.34f * tapR(9) + 0.22f * tapR(31)) * (0.50f + 0.50f * amount);

            float drive = std::min(1.0f + amount * detectorGain * 2.15f * levelSense, 9.5f);
            float norm = 1.0f / std::max(0.70f * std::tanh(drive * 0.72f), 0.78f);

            float coreL = thickL * drive + 0.22f * bandFilters_.tapeHystL[bandIdx];
            float coreR = thickR * drive + 0.22f * bandFilters_.tapeHystR[bandIdx];

            float satL = std::tanh(coreL) + 0.18f * amount * (coreL * coreL) / (1.0f + coreL * coreL);
            float satR = std::tanh(coreR) + 0.18f * amount * (coreR * coreR) / (1.0f + coreR * coreR);

            bandFilters_.tapeHystL[bandIdx] = 0.62f * bandFilters_.tapeHystL[bandIdx] + 0.38f * std::tanh(coreL);
            bandFilters_.tapeHystR[bandIdx] = 0.62f * bandFilters_.tapeHystR[bandIdx] + 0.38f * std::tanh(coreR);

            float& lpL = bandFilters_.tapeLpL[bandIdx];
            float& lpR = bandFilters_.tapeLpR[bandIdx];
            lpL += tapeLpCoef_ * (satL - lpL);
            lpR += tapeLpCoef_ * (satR - lpR);

            float dampedL = satL * 0.45f + lpL * 0.55f;
            float dampedR = satR * 0.45f + lpR * 0.55f;

            float thicken = 1.0f + 0.22f * amount;
            outL = dcBlockL(dampedL * norm * thicken);
            outR = dcBlockR(dampedR * norm * thicken);
            break;
        }

        case BandTextureType::TUBO_VALVULA: {
            // Vacuum triode valve asymmetric transfer curve + power supply sag + DC blocker
            float drive = std::min(1.0f + amount * detectorGain * 2.5f * levelSense, 10.0f);
            float sag = 1.0f / (1.0f + 0.32f * amount * slowEnv);
            float norm = 1.0f / std::max(0.72f * std::tanh(drive * 0.75f), 0.78f);

            auto valveCurve = [&](float x) -> float {
                float u = x * drive * sag;
                if (u >= 0.0f) {
                    return std::tanh(u * 1.12f + 0.22f * u * u);
                } else {
                    return std::tanh(u * 0.86f) - (0.09f * u * std::abs(u)) / (1.0f + u * u);
                }
            };

            float thicken = 1.0f + 0.16f * amount;
            outL = dcBlockL(valveCurve(sampleL) * norm * thicken);
            outR = dcBlockR(valveCurve(sampleR) * norm * thicken);
            break;
        }

        case BandTextureType::TAPE: {
            // Classic analog tape hysteresis + soft compression + HF smoothing
            float drive = std::min(1.0f + amount * detectorGain * 2.0f * levelSense, 9.0f);
            float norm = 1.0f / std::max(0.70f * std::tanh(drive * 0.75f), 0.78f);

            float coreL = sampleL * drive + 0.24f * bandFilters_.tapeHystL[bandIdx];
            float coreR = sampleR * drive + 0.24f * bandFilters_.tapeHystR[bandIdx];

            float satL = std::tanh(coreL) * norm;
            float satR = std::tanh(coreR) * norm;

            bandFilters_.tapeHystL[bandIdx] = 0.58f * bandFilters_.tapeHystL[bandIdx] + 0.42f * satL;
            bandFilters_.tapeHystR[bandIdx] = 0.58f * bandFilters_.tapeHystR[bandIdx] + 0.42f * satR;

            float& lpL = bandFilters_.tapeLpL[bandIdx];
            float& lpR = bandFilters_.tapeLpR[bandIdx];
            lpL += tapeLpCoef_ * (satL - lpL);
            lpR += tapeLpCoef_ * (satR - lpR);

            float hfBlend = 0.35f + 0.35f * amount;
            outL = satL * (1.0f - hfBlend) + lpL * hfBlend;
            outR = satR * (1.0f - hfBlend) + lpR * hfBlend;
            break;
        }

        case BandTextureType::CRUNCH: {
            // Mid-presence pre-emphasis + asymmetric diode crunch
            float& clpL = bandFilters_.crunchLpL[bandIdx];
            float& clpR = bandFilters_.crunchLpR[bandIdx];
            clpL += crunchLpCoef_ * (sampleL - clpL);
            clpR += crunchLpCoef_ * (sampleR - clpR);

            float preL = sampleL + (0.55f * amount) * (sampleL - clpL);
            float preR = sampleR + (0.55f * amount) * (sampleR - clpR);

            float drive = std::min(1.0f + amount * detectorGain * 3.2f * levelSense, 12.0f);
            float norm = 1.0f / std::max(0.75f * std::tanh(drive * 0.65f), 0.80f);
            constexpr float kInvHalfPi = 0.63661977f;

            auto diode = [&](float x) -> float {
                float u = x * drive;
                return 0.62f * kInvHalfPi * std::atan(u) + 0.38f * std::tanh(u * 1.2f + 0.12f * u * std::abs(u));
            };

            outL = dcBlockL(diode(preL) * norm);
            outR = dcBlockR(diode(preR) * norm);
            break;
        }

        case BandTextureType::WAVEFOLD: {
            // Smooth controlled harmonic wavefolding
            float foldGain = std::min(1.0f + amount * detectorGain * 2.6f * levelSense, 8.5f);
            constexpr float kHalfPi = 1.5707963f;

            auto foldSample = [&](float x) -> float {
                float u = std::clamp(x * foldGain, -4.5f, 4.5f);
                return std::sin(u * kHalfPi * (1.0f + 0.40f * amount)) * 0.72f + std::tanh(u) * 0.28f;
            };

            float norm = 0.88f;
            outL = foldSample(sampleL) * norm;
            outR = foldSample(sampleR) * norm;
            break;
        }

        case BandTextureType::WARM: {
            // Smooth fat even-order harmonic warmth + low-mid body
            float drive = std::min(1.0f + amount * detectorGain * 1.8f * levelSense, 8.0f);
            float norm = 1.0f / std::max(0.72f * std::tanh(drive * 0.75f), 0.80f);

            auto warmCurve = [&](float x) -> float {
                float u = x * drive;
                return std::tanh(u * 0.88f) + 0.28f * amount * ((u * u) / (1.0f + u * u));
            };

            float sL = warmCurve(sampleL) * norm;
            float sR = warmCurve(sampleR) * norm;

            float& lpL = bandFilters_.tapeLpL[bandIdx];
            float& lpR = bandFilters_.tapeLpR[bandIdx];
            lpL += tapeLpCoef_ * (sL - lpL);
            lpR += tapeLpCoef_ * (sR - lpR);

            float thicken = 1.0f + 0.20f * amount;
            outL = dcBlockL((sL * 0.65f + lpL * 0.35f) * thicken);
            outR = dcBlockR((sR * 0.65f + lpR * 0.35f) * thicken);
            break;
        }

        case BandTextureType::FUZZ: {
            // High-gain asymmetrical fuzz shaping with dynamic envelope bias
            float drive = std::min(2.0f + amount * detectorGain * 5.2f * levelSense, 16.0f);
            float envBias = 0.16f * amount * std::clamp(fastEnv * 4.0f, 0.0f, 1.0f);
            float norm = 0.82f;

            auto fuzzCurve = [&](float x) -> float {
                float u = x * drive + envBias;
                float asym = std::tanh(u + 0.35f * u * std::abs(u));
                float octave = 0.18f * amount * (std::abs(std::tanh(u * 0.7f)) - 0.15f);
                return std::clamp((asym + octave) * norm, -1.25f, 1.25f);
            };

            outL = dcBlockL(fuzzCurve(sampleL));
            outR = dcBlockR(fuzzCurve(sampleR));
            break;
        }
    }

    float blend = std::clamp(amount * 0.92f, 0.0f, 1.0f);
    sampleL = sampleL * (1.0f - blend) + outL * blend;
    sampleR = sampleR * (1.0f - blend) + outR * blend;
}

void RComp::process(float* buffer, int numFrames) {
    if (bypass_ || numFrames <= 0) return;

    // Automatic Makeup Gain calculation if enabled
    float effectiveMakeupDb = makeupGainDb_;
    if (autoMakeup_) {
        float compSlope = 1.0f - 1.0f / ratio_;
        float estimatedGrDb = std::abs(thresholdDb_) * compSlope * 0.5f;
        effectiveMakeupDb += estimatedGrDb;
    }
    float makeupLinear = std::pow(10.0f, effectiveMakeupDb / 20.0f);

    float maxGrInBlock = 0.0f;
    float peakInL = 0.0f, peakInR = 0.0f;
    float peakOutL = 0.0f, peakOutR = 0.0f;
    float maxScTriggerDb = -120.0f;
    float maxScPeakDb = -120.0f;

    std::array<float, 4> bandMaxGr = { 0.0f, 0.0f, 0.0f, 0.0f };

    // Fast dB-to-linear helper: 10^(db/20) = exp(db * ln(10)/20)
    constexpr float kDbToLn = 0.11512925465f;
    const float granModeScale = [&]() {
        switch (granularityMode_) {
            case GranularityMode::SMOOTH:     return 0.55f;
            case GranularityMode::STANDARD:   return 0.85f;
            case GranularityMode::AGGRESSIVE: return 1.25f;
            case GranularityMode::EXTREME:    return 1.75f;
        }
        return 0.85f;
    }();

    const float tfModeDriveScale = [&]() {
        switch (timeFreqMode_) {
            case TimeFreqMode::UNIFORM_FOURIER:          return 0.95f;
            case TimeFreqMode::MULTIRESOLUTION_WAVELET:  return 1.00f;
            case TimeFreqMode::PSEUDO_MULTI_SUBBAND_QUAD:return 1.05f;
            case TimeFreqMode::PSEUDO_MULTI_TIME_DOMAIN: return 1.12f;
        }
        return 1.0f;
    }();

    const bool anyNodeActive =
        (std::abs(nodes_[0].gainDb) > 0.01f || std::abs(nodes_[0].ratioMult - 1.0f) > 0.005f || nodes_[0].granularity > 0.001f) ||
        (std::abs(nodes_[1].gainDb) > 0.01f || std::abs(nodes_[1].ratioMult - 1.0f) > 0.005f || nodes_[1].granularity > 0.001f) ||
        (std::abs(nodes_[2].gainDb) > 0.01f || std::abs(nodes_[2].ratioMult - 1.0f) > 0.005f || nodes_[2].granularity > 0.001f) ||
        (std::abs(nodes_[3].gainDb) > 0.01f || std::abs(nodes_[3].ratioMult - 1.0f) > 0.005f || nodes_[3].granularity > 0.001f);

    const float staticBandGains[4] = {
        std::exp(nodes_[0].gainDb * kDbToLn),
        std::exp(nodes_[1].gainDb * kDbToLn),
        std::exp(nodes_[2].gainDb * kDbToLn),
        std::exp(nodes_[3].gainDb * kDbToLn)
    };

    for (int i = 0; i < numFrames; ++i) {
        float dryL = buffer[i * 2];
        float dryR = buffer[i * 2 + 1];

        peakInL = std::max(peakInL, std::abs(dryL));
        peakInR = std::max(peakInR, std::abs(dryR));

        // 1. Lookahead Storage: Store incoming uncompressed audio into delay line
        lookaheadBufferL_[lookaheadWriteIndex_] = dryL;
        lookaheadBufferR_[lookaheadWriteIndex_] = dryR;

        // 2. Compute lookahead-aligned read pointer
        size_t readIndex = (lookaheadWriteIndex_ + lookaheadCapacity_ - lookaheadDelaySamples_) % lookaheadCapacity_;
        lookaheadWriteIndex_ = (lookaheadWriteIndex_ + 1) % lookaheadCapacity_;

        // Delayed clean audio to be modulated
        float delayL = lookaheadBufferL_[readIndex];
        float delayR = lookaheadBufferR_[readIndex];

        // Calculate main envelope detector from lookahead input
        float currentGr = processDetector(dryL, dryR, envL_);
        maxGrInBlock = std::max(maxGrInBlock, currentGr);

        // Sidechain trigger level estimation (reuses HPF output from processDetector)
        float scSigL = std::abs(scHpfOutL_);
        float scSigR = std::abs(scHpfOutR_);
        float scPeak = std::max(scSigL, scSigR);
        float scDb = (scPeak < 1e-6f) ? -120.0f : 20.0f * std::log10(scPeak);
        maxScTriggerDb = std::max(maxScTriggerDb, scDb);
        maxScPeakDb = std::max(maxScPeakDb, scDb);

        float wideGain = std::exp(-currentGr * kDbToLn);
        float wetL = delayL * wideGain * makeupLinear;
        float wetR = delayR * wideGain * makeupLinear;

        // 3. Apply Subband EQ, Ratio Shaping, and Per-Band Texture/Distortion across ALL 4 TimeFreqModes
        // ONLY when user raises parameters for a given band (0 effect at neutral defaults)
        if (anyNodeActive) {
            float bL[4], bR[4];
            bandFilters_.lowL.process(delayL, bL[0]);
            bandFilters_.lowR.process(delayR, bR[0]);
            bandFilters_.midLowL.process(delayL, bL[1]);
            bandFilters_.midLowR.process(delayR, bR[1]);
            bandFilters_.midHighL.process(delayL, bL[2]);
            bandFilters_.midHighR.process(delayR, bR[2]);
            bandFilters_.highL.process(delayL, bL[3]);
            bandFilters_.highR.process(delayR, bR[3]);

            float deltaL = 0.0f;
            float deltaR = 0.0f;

            for (int k = 0; k < 4; ++k) {
                const ProCompNode& node = nodes_[k];
                if (!node.active) continue;

                const bool hasBandGain = std::abs(node.gainDb) > 0.01f;
                const bool hasBandRatio = std::abs(node.ratioMult - 1.0f) > 0.005f;
                const bool hasBandGran = node.granularity > 0.001f;
                if (!hasBandGain && !hasBandRatio && !hasBandGran) continue;

                float bandGrDb = currentGr * (node.ratioMult - 1.0f);
                float baseL = bL[k] * wideGain;
                float baseR = bR[k] * wideGain;
                float bandLevel = 0.5f * (std::abs(baseL) + std::abs(baseR));

                // Update per-band envelopes only for bands with dynamic/texture activity
                if (hasBandGran || hasBandRatio) {
                    float& slowEnv = bandFilters_.slowEnv[k];
                    float& fastEnv = bandFilters_.fastEnv[k];
                    slowEnv = (bandLevel > slowEnv)
                        ? (bandSlowAtkCoef_ * slowEnv + (1.0f - bandSlowAtkCoef_) * bandLevel)
                        : (bandSlowRelCoef_ * slowEnv + (1.0f - bandSlowRelCoef_) * bandLevel);
                    fastEnv = (bandLevel > fastEnv)
                        ? (bandFastAtkCoef_ * fastEnv + (1.0f - bandFastAtkCoef_) * bandLevel)
                        : (bandFastRelCoef_ * fastEnv + (1.0f - bandFastRelCoef_) * bandLevel);

                    // Independent per-band compression when Ratio Mult is raised above 1.0x
                    if (hasBandRatio && node.ratioMult > 1.005f) {
                        float bandDb = (slowEnv < 1e-6f) ? -120.0f : 20.0f * std::log10(slowEnv);
                        float effThresh = std::min(thresholdDb_, -18.0f);
                        if (bandDb > effThresh) {
                            float extraGr = (bandDb - effThresh) * (1.0f - 1.0f / node.ratioMult);
                            bandGrDb += extraGr;
                        }
                    }
                }

                float bandDynGain = std::exp(-bandGrDb * kDbToLn);
                float bandGain = staticBandGains[k] * bandDynGain;

                float shapedL = baseL * bandGain;
                float shapedR = baseR * bandGain;

                // Per-band selectable texture / distortion (Granular, Warm Tape Granular, Tubo Valvula, etc.)
                if (hasBandGran) {
                    float gAmt = std::clamp(node.granularity * (1.0f + granularity_ * 0.35f), 0.0f, 1.0f);
                    processBandTexture(k, shapedL, shapedR, gAmt, granModeScale * tfModeDriveScale, node.textureType);
                }

                // Additive delta relative to unmodified subband keeps flat 0dB phase-coherent unity
                deltaL += (shapedL - baseL);
                deltaR += (shapedR - baseR);

                bandMaxGr[k] = std::max(bandMaxGr[k], currentGr * node.ratioMult + std::max(0.0f, bandGrDb));
            }

            wetL = (delayL * wideGain + deltaL) * makeupLinear;
            wetR = (delayR * wideGain + deltaR) * makeupLinear;
        } else {
            for (int k = 0; k < 4; ++k) {
                bandMaxGr[k] = std::max(bandMaxGr[k], currentGr);
            }
        }

        // 4. Dry/Wet Parallel Mix
        float outL = (1.0f - mix_) * delayL + mix_ * wetL;
        float outR = (1.0f - mix_) * delayR + mix_ * wetR;

        buffer[i * 2] = outL;
        buffer[i * 2 + 1] = outR;

        peakOutL = std::max(peakOutL, std::abs(outL));
        peakOutR = std::max(peakOutR, std::abs(outR));
    }

    // Update telemetry meters
    gainReductionDb_.store(maxGrInBlock, std::memory_order_relaxed);
    
    float inPeak = std::max(peakInL, peakInR);
    float inDb = (inPeak < 1e-6f) ? -96.0f : 20.0f * std::log10(inPeak);
    inputLevelDb_.store(inDb, std::memory_order_relaxed);

    float outPeak = std::max(peakOutL, peakOutR);
    float outDb = (outPeak < 1e-6f) ? -96.0f : 20.0f * std::log10(outPeak);
    outputLevelDb_.store(outDb, std::memory_order_relaxed);

    sidechainTriggerDb_.store(maxScTriggerDb, std::memory_order_relaxed);
    sidechainPeakDb_.store(maxScPeakDb, std::memory_order_relaxed);
    float intensity = std::clamp((maxScTriggerDb - thresholdDb_) / 20.0f, 0.0f, 1.0f);
    sidechainIntensity_.store(intensity, std::memory_order_relaxed);

    for (int b = 0; b < 4; ++b) {
        bandGrDb_[b].store(bandMaxGr[b], std::memory_order_relaxed);
    }
}

float RComp::getGainReductionDb() const {
    return gainReductionDb_.load(std::memory_order_relaxed);
}

float RComp::getInputLevelDb() const {
    return inputLevelDb_.load(std::memory_order_relaxed);
}

float RComp::getOutputLevelDb() const {
    return outputLevelDb_.load(std::memory_order_relaxed);
}

float RComp::getSidechainTriggerDb() const {
    return sidechainTriggerDb_.load(std::memory_order_relaxed);
}

float RComp::getSidechainPeakDb() const {
    return sidechainPeakDb_.load(std::memory_order_relaxed);
}

float RComp::getSidechainIntensity() const {
    return sidechainIntensity_.load(std::memory_order_relaxed);
}

void RComp::getTelemetry(float* outData) const {
    if (!outData) return;
    outData[0] = gainReductionDb_.load(std::memory_order_relaxed);
    outData[1] = inputLevelDb_.load(std::memory_order_relaxed);
    outData[2] = outputLevelDb_.load(std::memory_order_relaxed);
    outData[3] = sidechainTriggerDb_.load(std::memory_order_relaxed);
    outData[4] = lookaheadEnabled_ ? lookaheadMs_ : 0.0f;
    outData[5] = static_cast<float>(timeFreqMode_);
    outData[6] = bandGrDb_[0].load(std::memory_order_relaxed);
    outData[7] = bandGrDb_[1].load(std::memory_order_relaxed);
    outData[8] = bandGrDb_[2].load(std::memory_order_relaxed);
    outData[9] = bandGrDb_[3].load(std::memory_order_relaxed);
    outData[10] = sidechainPeakDb_.load(std::memory_order_relaxed);
    outData[11] = sidechainIntensity_.load(std::memory_order_relaxed);
}

void RComp::getTransferCurve(float* outCurve, int numPoints) const {
    if (!outCurve || numPoints <= 0) return;
    for (int i = 0; i < numPoints; ++i) {
        float inDb = -60.0f + (static_cast<float>(i) / static_cast<float>(numPoints - 1)) * 60.0f; // -60 to 0 dB
        float grDb = computeStaticCharacteristic(inDb, thresholdDb_, ratio_, kneeDb_);
        float outDb = inDb - grDb + makeupGainDb_;
        outCurve[i] = std::clamp(outDb, -60.0f, 12.0f);
    }
}

void RComp::getSpectrum(float* outSpectrum, int numBins) const {
    if (!outSpectrum || numBins <= 0) return;
    float currentGr = gainReductionDb_.load(std::memory_order_relaxed);
    for (int i = 0; i < numBins; ++i) {
        float normFreq = static_cast<float>(i) / static_cast<float>(numBins);
        float freqHz = 20.0f * std::pow(1000.0f, normFreq); // 20 Hz to 20 kHz log scale
        
        // Compute combined response across 4 nodes
        float nodeGain = 0.0f;
        for (const auto& node : nodes_) {
            if (!node.active) continue;
            float ratio = freqHz / node.freq;
            float dist = std::abs(std::log2(ratio));
            float weight = std::exp(-0.5f * (dist * dist) / (node.q * node.q));
            nodeGain += (node.gainDb - currentGr * (node.ratioMult - 1.0f)) * weight;
        }
        outSpectrum[i] = -currentGr + nodeGain;
    }
}
