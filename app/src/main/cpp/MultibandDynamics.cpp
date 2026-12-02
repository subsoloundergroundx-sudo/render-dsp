#include "MultibandDynamics.h"
#include <cmath>
#include <algorithm>
#include <cstring>

MultibandDynamics::MultibandDynamics() {
    // Initialize default band parameters
    // Low band (e.g. tight low-end compression / punch)
    mode_[0].store(0); // Downward Comp
    threshDb_[0].store(-18.0f);
    ratio_[0].store(4.0f);
    rangeDb_[0].store(-12.0f);
    attackMs_[0].store(20.0f);
    releaseMs_[0].store(120.0f);
    gainDb_[0].store(0.0f);
    kneeDb_[0].store(4.0f);
    bandBypass_[0].store(false);
    solo_[0].store(false);
    mute_[0].store(false);
    grDisplay_[0].store(0.0f);
    envDisplay_[0].store(0.0f);

    // Mid band (transparent vocal/instruments control)
    mode_[1].store(0); // Downward Comp
    threshDb_[1].store(-16.0f);
    ratio_[1].store(3.0f);
    rangeDb_[1].store(-10.0f);
    attackMs_[1].store(12.0f);
    releaseMs_[1].store(80.0f);
    gainDb_[1].store(0.0f);
    kneeDb_[1].store(4.0f);
    bandBypass_[1].store(false);
    solo_[1].store(false);
    mute_[1].store(false);
    grDisplay_[1].store(0.0f);
    envDisplay_[1].store(0.0f);

    // High band (de-essing or air expand/compression)
    mode_[2].store(0); // Downward Comp
    threshDb_[2].store(-20.0f);
    ratio_[2].store(4.0f);
    rangeDb_[2].store(-8.0f);
    attackMs_[2].store(5.0f);
    releaseMs_[2].store(50.0f);
    gainDb_[2].store(0.0f);
    kneeDb_[2].store(3.0f);
    bandBypass_[2].store(false);
    solo_[2].store(false);
    mute_[2].store(false);
    grDisplay_[2].store(0.0f);
    envDisplay_[2].store(0.0f);

    for (int b = 0; b < 3; ++b) {
        updateEnvelopeCoeffs(b);
    }
    updateFilters();
    updateLookahead();
}

void MultibandDynamics::setSampleRate(int sampleRate) {
    if (sampleRate > 0) {
        sampleRate_ = static_cast<float>(sampleRate);
        for (int b = 0; b < 3; ++b) {
            updateEnvelopeCoeffs(b);
        }
        updateFilters();
        updateLookahead();
    }
}

void MultibandDynamics::updateFilters() {
    float nyquist = sampleRate_ * 0.49f;
    float f1 = std::clamp(freqLowMid_.load(), 20.0f, nyquist);
    float f2 = std::clamp(freqMidHigh_.load(), 20.0f, nyquist);

    // If f1 and f2 are close, allow narrow crossover separation without artificial blocking
    if (f2 < f1 + 1.0f) {
        f2 = std::min(f1 + 1.0f, nyquist);
    }

    for (int ch = 0; ch < 2; ++ch) {
        lp1_[ch].setLPF(f1, sampleRate_);
        hp1_[ch].setHPF(f1, sampleRate_);
        lp2_[ch].setLPF(f2, sampleRate_);
        hp2_[ch].setHPF(f2, sampleRate_);
    }
}

void MultibandDynamics::updateLookahead() {
    float ms = lookaheadMs_.load();
    int samples = static_cast<int>(ms * 0.001f * sampleRate_);
    samples = std::clamp(samples, 0, MAX_DELAY - 1);
    lookaheadSamples_.store(samples);
}

void MultibandDynamics::updateEnvelopeCoeffs(int band) {
    if (band < 0 || band >= 3) return;
    float att = std::max(0.1f, attackMs_[band].load());
    float rel = std::max(1.0f, releaseMs_[band].load());

    attackCoeff_[band] = 1.0f - std::exp(-1.0f / (att * 0.001f * sampleRate_));
    releaseCoeff_[band] = 1.0f - std::exp(-1.0f / (rel * 0.001f * sampleRate_));
}

float MultibandDynamics::computeTargetGainDb(int band, float detectorDb) {
    int mode = mode_[band].load();
    float thresh = threshDb_[band].load();
    float ratio = ratio_[band].load();
    float range = rangeDb_[band].load();
    float knee = kneeDb_[band].load();

    float targetGainDb = 0.0f;
    float halfKnee = knee * 0.5f;

    switch (mode) {
        case 0: { // Downward Compression
            // Compresses levels ABOVE threshold down
            float overshoot = 0.0f;
            if (knee > 0.001f && detectorDb > (thresh - halfKnee) && detectorDb < (thresh + halfKnee)) {
                // Smooth quadratic knee
                float delta = detectorDb - (thresh - halfKnee);
                overshoot = (delta * delta) / (2.0f * knee);
            } else if (detectorDb >= (thresh + halfKnee)) {
                overshoot = detectorDb - thresh;
            }

            if (overshoot > 0.0f) {
                float rawReduction = -overshoot * (1.0f - 1.0f / ratio);
                // Clamp reduction by range (range is negative or absolute limit)
                float maxReduction = -std::abs(range);
                targetGainDb = std::max(rawReduction, maxReduction);
            }
            break;
        }

        case 1: { // Upward Compression
            // Boosts quiet levels BELOW threshold up towards threshold
            float undershoot = 0.0f;
            if (knee > 0.001f && detectorDb > (thresh - halfKnee) && detectorDb < (thresh + halfKnee)) {
                float delta = (thresh + halfKnee) - detectorDb;
                undershoot = (delta * delta) / (2.0f * knee);
            } else if (detectorDb <= (thresh - halfKnee)) {
                undershoot = thresh - detectorDb;
            }

            if (undershoot > 0.0f) {
                float rawBoost = undershoot * (1.0f - 1.0f / ratio);
                float maxBoost = std::abs(range);
                targetGainDb = std::min(rawBoost, maxBoost);
            }
            break;
        }

        case 2: { // Downward Expansion / Gate
            // Attenuates signals BELOW threshold (downward expansion)
            float undershoot = 0.0f;
            if (knee > 0.001f && detectorDb > (thresh - halfKnee) && detectorDb < (thresh + halfKnee)) {
                float delta = (thresh + halfKnee) - detectorDb;
                undershoot = (delta * delta) / (2.0f * knee);
            } else if (detectorDb <= (thresh - halfKnee)) {
                undershoot = thresh - detectorDb;
            }

            if (undershoot > 0.0f) {
                float rawAttenuation = -undershoot * (ratio - 1.0f);
                float maxAttenuation = -std::abs(range);
                targetGainDb = std::max(rawAttenuation, maxAttenuation);
            }
            break;
        }

        case 3: { // Upward Expansion
            // Boosts peaks ABOVE threshold (transient emphasis)
            float overshoot = 0.0f;
            if (knee > 0.001f && detectorDb > (thresh - halfKnee) && detectorDb < (thresh + halfKnee)) {
                float delta = detectorDb - (thresh - halfKnee);
                overshoot = (delta * delta) / (2.0f * knee);
            } else if (detectorDb >= (thresh + halfKnee)) {
                overshoot = detectorDb - thresh;
            }

            if (overshoot > 0.0f) {
                float rawExpansion = overshoot * (ratio - 1.0f);
                float maxExpansion = std::abs(range);
                targetGainDb = std::min(rawExpansion, maxExpansion);
            }
            break;
        }

        default:
            targetGainDb = 0.0f;
            break;
    }

    return targetGainDb;
}

void MultibandDynamics::process(float* buffer, int numFrames) {
    if (bypass_ || !buffer || numFrames <= 0) return;

    bool anySolo = solo_[0].load() || solo_[1].load() || solo_[2].load();
    int lookaheadDelay = lookaheadEnabled_.load() ? lookaheadSamples_.load() : 0;
    float link = stereoLink_.load();

    float maxGr[3] = {0.0f, 0.0f, 0.0f};
    float maxEnv[3] = {0.0f, 0.0f, 0.0f};

    for (int i = 0; i < numFrames; ++i) {
        float inL = buffer[i * 2];
        float inR = buffer[i * 2 + 1];

        // 1. Split into 3 bands via Linkwitz-Riley 4th Order crossovers
        // Low/High split at f1
        float low1_L = lp1_[0].process(inL);
        float high1_L = hp1_[0].process(inL);
        float low1_R = lp1_[1].process(inR);
        float high1_R = hp1_[1].process(inR);

        // High1 split at f2 into Mid and High
        float mid_L = lp2_[0].process(high1_L);
        float high_L = hp2_[0].process(high1_L);
        float mid_R = lp2_[1].process(high1_R);
        float high_R = hp2_[1].process(high1_R);

        float bandSamples[3][2] = {
            { low1_L, low1_R },
            { mid_L,  mid_R },
            { high_L, high_R }
        };

        float outL = 0.0f;
        float outR = 0.0f;

        // Write into lookahead delay buffer
        int currentWriteIdx = delayWriteIndex_;
        int readIdx = (currentWriteIdx - lookaheadDelay + MAX_DELAY) % MAX_DELAY;

        for (int b = 0; b < 3; ++b) {
            delayBuffer_[b][0][currentWriteIdx] = bandSamples[b][0];
            delayBuffer_[b][1][currentWriteIdx] = bandSamples[b][1];

            // If band is muted, or if solo active and this band is not solo, produce zero
            bool isMuted = mute_[b].load() || (anySolo && !solo_[b].load());
            if (isMuted) {
                continue;
            }

            // Delayed audio sample for processing
            float delayedL = delayBuffer_[b][0][readIdx];
            float delayedR = delayBuffer_[b][1][readIdx];

            if (bandBypass_[b].load()) {
                outL += delayedL;
                outR += delayedR;
                continue;
            }

            // Detector uses the non-delayed input sample for zero-overshoot lookahead!
            float detL = std::abs(bandSamples[b][0]);
            float detR = std::abs(bandSamples[b][1]);

            // Stereo linking calculation
            float linkedDet = std::max(detL, detR);
            float finalDetL = detL * (1.0f - link) + linkedDet * link;
            float finalDetR = detR * (1.0f - link) + linkedDet * link;

            // Convert to dB
            float detDbL = (finalDetL > 1e-5f) ? (20.0f * std::log10(finalDetL)) : -100.0f;
            float detDbR = (finalDetR > 1e-5f) ? (20.0f * std::log10(finalDetR)) : -100.0f;

            float targetGainDbL = computeTargetGainDb(b, detDbL);
            float targetGainDbR = computeTargetGainDb(b, detDbR);

            // Ballistics smoothing (attack / release) in dB domain
            float attCoeff = attackCoeff_[b];
            float relCoeff = releaseCoeff_[b];

            // Left channel ballistics
            if (targetGainDbL < envDb_[b][0]) {
                // Attacking towards more gain reduction
                envDb_[b][0] += attCoeff * (targetGainDbL - envDb_[b][0]);
            } else {
                // Releasing towards 0 dB
                envDb_[b][0] += relCoeff * (targetGainDbL - envDb_[b][0]);
            }

            // Right channel ballistics
            if (targetGainDbR < envDb_[b][1]) {
                envDb_[b][1] += attCoeff * (targetGainDbR - envDb_[b][1]);
            } else {
                envDb_[b][1] += relCoeff * (targetGainDbR - envDb_[b][1]);
            }

            // Makeup gain & conversion to linear multiplier
            float makeupGainDb = gainDb_[b].load();
            if (autoMakeup_[b].load()) {
                float th = threshDb_[b].load();
                float rat = ratio_[b].load();
                int m = mode_[b].load();
                if (m == 0 && rat > 1.0f) {
                    makeupGainDb += -(th * 0.5f) * (1.0f - 1.0f / rat);
                }
            }
            float gainLinL = std::pow(10.0f, (envDb_[b][0] + makeupGainDb) * 0.05f);
            float gainLinR = std::pow(10.0f, (envDb_[b][1] + makeupGainDb) * 0.05f);

            outL += delayedL * gainLinL;
            outR += delayedR * gainLinR;

            // Track maximum telemetry
            float grDb = (envDb_[b][0] + envDb_[b][1]) * 0.5f;
            if (std::abs(grDb) > std::abs(maxGr[b])) {
                maxGr[b] = grDb;
            }
            float curEnv = (finalDetL + finalDetR) * 0.5f;
            if (curEnv > maxEnv[b]) {
                maxEnv[b] = curEnv;
            }
        }

        delayWriteIndex_ = (currentWriteIdx + 1) % MAX_DELAY;

        buffer[i * 2] = outL;
        buffer[i * 2 + 1] = outR;
    }

    // Update telemetry display atoms
    for (int b = 0; b < 3; ++b) {
        grDisplay_[b].store(maxGr[b]);
        envDisplay_[b].store(maxEnv[b]);
    }
}
