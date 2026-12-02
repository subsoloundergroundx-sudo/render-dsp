#include "TransientStereoEnhancer.h"
#include <cmath>
#include <algorithm>

TransientStereoEnhancer::TransientStereoEnhancer() {
    bandWidth_[0].store(1.0f);  // Low band: default neutral (1.0x) to preserve tight bass
    bandWidth_[1].store(1.6f);  // Mid band: +60% transient stereo boost
    bandWidth_[2].store(2.0f);  // High band: +100% transient stereo boost

    for (int i = 0; i < 3; ++i) {
        bandTransientDisplay_[i].store(0.0f);
    }

    updateCoefficients();
    updateFilters();
}

void TransientStereoEnhancer::setSampleRate(int sampleRate) {
    sampleRate_ = sampleRate > 0 ? static_cast<float>(sampleRate) : 48000.0f;
    updateCoefficients();
    updateFilters();
}

void TransientStereoEnhancer::setLowMidFreq(float freq) {
    float f = std::clamp(freq, 60.0f, 1200.0f);
    lowMidFreq_.store(f);
    updateFilters();
}

void TransientStereoEnhancer::setMidHighFreq(float freq) {
    float f = std::clamp(freq, 1000.0f, 12000.0f);
    midHighFreq_.store(f);
    updateFilters();
}

void TransientStereoEnhancer::setCrossoverSlope(int slope) {
    crossoverSlope_.store(slope != 0 ? 1 : 0);
    updateFilters();
}

void TransientStereoEnhancer::setSensitivity(float sens) {
    sensitivity_.store(std::clamp(sens, 0.1f, 3.0f));
}

void TransientStereoEnhancer::setThreshold(float thresh) {
    threshold_.store(std::clamp(thresh, 0.01f, 0.8f));
}

void TransientStereoEnhancer::setTransientDecay(float ms) {
    transientDecayMs_.store(std::clamp(ms, 5.0f, 150.0f));
    updateCoefficients();
}

void TransientStereoEnhancer::setBandWidth(int band, float width) {
    if (band >= 0 && band < 3) {
        bandWidth_[band].store(std::clamp(width, 0.0f, 3.0f));
    }
}

void TransientStereoEnhancer::setGlobalWidth(float width) {
    float w = std::clamp(width, 0.0f, 3.0f);
    for (int i = 0; i < 3; ++i) {
        bandWidth_[i].store(w);
    }
}

void TransientStereoEnhancer::setPhaseSafetyThreshold(float thresh) {
    phaseSafetyThreshold_.store(std::clamp(thresh, -0.5f, 0.8f));
}

void TransientStereoEnhancer::setPhaseSafetyEnabled(bool enabled) {
    phaseSafetyEnabled_.store(enabled);
}

void TransientStereoEnhancer::setBlend(float blend) {
    blend_.store(std::clamp(blend, 0.0f, 1.0f));
}

void TransientStereoEnhancer::updateCoefficients() {
    float sr = sampleRate_ > 0.0f ? sampleRate_ : 48000.0f;

    // Fast attack (~0.3ms) for rapid transient detection
    float attackMs = 0.35f;
    fastAttackCoeff_ = 1.0f - std::exp(-1.0f / (attackMs * 0.001f * sr));

    // Fast release (controlled by user transient decay)
    float releaseMs = transientDecayMs_.load();
    fastReleaseCoeff_ = 1.0f - std::exp(-1.0f / (releaseMs * 0.001f * sr));

    // Slow envelope (~65ms) captures steady-state musical body
    float slowMs = 65.0f;
    slowCoeff_ = 1.0f - std::exp(-1.0f / (slowMs * 0.001f * sr));
}

void TransientStereoEnhancer::updateFilters() {
    float sr = sampleRate_ > 0.0f ? sampleRate_ : 48000.0f;
    float fLM = std::clamp(lowMidFreq_.load(), 40.0f, sr * 0.45f);
    float fMH = std::clamp(midHighFreq_.load(), fLM + 50.0f, sr * 0.45f);
    int slope = crossoverSlope_.load();

    for (int ch = 0; ch < 2; ++ch) {
        xoverLowMidLP_[ch].setLPF(fLM, sr, slope);
        xoverLowMidHP_[ch].setHPF(fLM, sr, slope);

        xoverMidHighLP_[ch].setLPF(fMH, sr, slope);
        xoverMidHighHP_[ch].setHPF(fMH, sr, slope);
    }
}

void TransientStereoEnhancer::process(float* buffer, int numFrames) {
    if (numFrames <= 0) return;

    // Handle bypass
    if (bypass_) {
        // Still update correlation for metering even when bypassed
        float sumL2 = 0.0f, sumR2 = 0.0f, sumLR = 0.0f;
        for (int i = 0; i < numFrames; ++i) {
            float l = buffer[i * 2];
            float r = buffer[i * 2 + 1];
            sumL2 += l * l;
            sumR2 += r * r;
            sumLR += l * r;
        }
        float denom = std::sqrt(sumL2 * sumR2);
        float corr = (denom > 1e-6f) ? (sumLR / denom) : 1.0f;
        globalCorrelation_.store(std::clamp(corr, -1.0f, 1.0f));
        bandTransientDisplay_[0].store(0.0f);
        bandTransientDisplay_[1].store(0.0f);
        bandTransientDisplay_[2].store(0.0f);
        safetyReductionDisplay_.store(0.0f);
        return;
    }

    const float sens = sensitivity_.load();
    const float thresh = threshold_.load();
    const float width0 = bandWidth_[0].load();
    const float width1 = bandWidth_[1].load();
    const float width2 = bandWidth_[2].load();
    const float phaseThresh = phaseSafetyThreshold_.load();
    const bool phaseSafety = phaseSafetyEnabled_.load();
    const float blend = blend_.load();
    const int slope = crossoverSlope_.load();

    float maxTransient[3] = {0.0f, 0.0f, 0.0f};
    float maxSafetyReduction = 0.0f;

    for (int i = 0; i < numFrames; ++i) {
        float inL = buffer[i * 2];
        float inR = buffer[i * 2 + 1];

        // 1. Multi-band Crossover Split
        // Split input into Low and MidHigh components
        float lowL = xoverLowMidLP_[0].process(inL, slope);
        float lowR = xoverLowMidLP_[1].process(inR, slope);

        float midHighL = xoverLowMidHP_[0].process(inL, slope);
        float midHighR = xoverLowMidHP_[1].process(inR, slope);

        // Split MidHigh into Mid and High components
        float midL = xoverMidHighLP_[0].process(midHighL, slope);
        float midR = xoverMidHighLP_[1].process(midHighR, slope);

        float highL = xoverMidHighHP_[0].process(midHighL, slope);
        float highR = xoverMidHighHP_[1].process(midHighR, slope);

        float bL[3] = { lowL, midL, highL };
        float bR[3] = { lowR, midR, highR };
        float widths[3] = { width0, width1, width2 };

        float outBandL[3];
        float outBandR[3];

        // 2. Process each frequency band
        for (int b = 0; b < 3; ++b) {
            float curL = bL[b];
            float curR = bR[b];

            // Real-time band correlation accumulation (leaky accumulator)
            bandCorrL2_[b] = 0.992f * bandCorrL2_[b] + 0.008f * (curL * curL);
            bandCorrR2_[b] = 0.992f * bandCorrR2_[b] + 0.008f * (curR * curR);
            bandCorrLR_[b] = 0.992f * bandCorrLR_[b] + 0.008f * (curL * curR);

            float bandDenom = std::sqrt(bandCorrL2_[b] * bandCorrR2_[b]);
            float bandCorr = (bandDenom > 1e-7f) ? (bandCorrLR_[b] / bandDenom) : 1.0f;
            bandCorr = std::clamp(bandCorr, -1.0f, 1.0f);

            // Phase Safety Factor Calculation
            float phaseSafeFactor = 1.0f;
            if (phaseSafety && bandCorr < phaseThresh) {
                float range = std::max(0.01f, phaseThresh - (-1.0f));
                float reduction = std::clamp((phaseThresh - bandCorr) / range, 0.0f, 1.0f);
                phaseSafeFactor = 1.0f - reduction;
                maxSafetyReduction = std::max(maxSafetyReduction, reduction);
            }

            // Mono signal for transient envelope detection
            float monoX = 0.5f * (std::abs(curL) + std::abs(curR));
            float transFactor = detectors_[b].process(monoX, fastAttackCoeff_, fastReleaseCoeff_, slowCoeff_, thresh, sens);
            maxTransient[b] = std::max(maxTransient[b], transFactor);

            // Mid / Side decomposition
            float mid = 0.5f * (curL + curR);
            float side = 0.5f * (curL - curR);

            // Peak-driven dynamic side expansion (Transient-Only Expansion)
            // When transFactor == 0 (steady-state signal), effectiveWidth == 1.0f (Side is untouched)
            float targetWidth = widths[b];
            float dynamicBoost = (targetWidth - 1.0f) * transFactor * phaseSafeFactor;
            float effectiveSide = side * (1.0f + dynamicBoost);

            // M/S reconstruction
            outBandL[b] = mid + effectiveSide;
            outBandR[b] = mid - effectiveSide;
        }

        // 3. Sum reconstructed frequency bands
        float procL = outBandL[0] + outBandL[1] + outBandL[2];
        float procR = outBandR[0] + outBandR[1] + outBandR[2];

        // 4. Dry/Wet Blend
        float finalL = (1.0f - blend) * inL + blend * procL;
        float finalR = (1.0f - blend) * inR + blend * procR;

        buffer[i * 2] = finalL;
        buffer[i * 2 + 1] = finalR;

        // Overall correlation statistics
        corrL2_ = 0.995f * corrL2_ + 0.005f * (finalL * finalL);
        corrR2_ = 0.995f * corrR2_ + 0.005f * (finalR * finalR);
        corrLR_ = 0.995f * corrLR_ + 0.005f * (finalL * finalR);
    }

    // Telemetry display smoothing
    float denom = std::sqrt(corrL2_ * corrR2_);
    float corr = (denom > 1e-6f) ? (corrLR_ / denom) : 1.0f;
    globalCorrelation_.store(std::clamp(corr, -1.0f, 1.0f));

    for (int b = 0; b < 3; ++b) {
        float prev = bandTransientDisplay_[b].load();
        bandTransientDisplay_[b].store(prev * 0.8f + maxTransient[b] * 0.2f);
    }

    float prevRed = safetyReductionDisplay_.load();
    safetyReductionDisplay_.store(prevRed * 0.85f + maxSafetyReduction * 0.15f);
}
