#ifndef TRANSIENT_STEREO_ENHANCER_H
#define TRANSIENT_STEREO_ENHANCER_H

#include "DspModule.h"
#include <atomic>
#include <cmath>
#include <algorithm>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

class TransientStereoEnhancer : public DspModule {
public:
    TransientStereoEnhancer();
    ~TransientStereoEnhancer() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;

    // Crossover Frequency & Slope Controls
    void setLowMidFreq(float freq);
    void setMidHighFreq(float freq);
    void setCrossoverSlope(int slope); // 0 = 12 dB/oct (LR2), 1 = 24 dB/oct (LR4)

    // Transient Detection Controls
    void setSensitivity(float sens);     // 0.1 to 3.0, default 1.0
    void setThreshold(float thresh);     // 0.01 to 0.8, default 0.12
    void setTransientDecay(float ms);    // 5.0 to 120.0 ms, default 35.0

    // Stereo Width Amount (0.0 to 3.0, 1.0 = normal, 2.0 = +100% transient side expansion)
    void setBandWidth(int band, float width);
    void setGlobalWidth(float width);

    // Phase Coherence & Safety Net Controls
    void setPhaseSafetyThreshold(float thresh); // -0.5 to 0.8, default 0.25
    void setPhaseSafetyEnabled(bool enabled);

    // Dry / Wet Blend (0.0 = Dry, 1.0 = 100% Processed)
    void setBlend(float blend);

    // Real-Time Telemetry Getters
    float getPhaseCorrelation() const { return globalCorrelation_.load(); }
    float getBandTransient(int band) const {
        return (band >= 0 && band < 3) ? bandTransientDisplay_[band].load() : 0.0f;
    }
    float getSafetyReduction() const { return safetyReductionDisplay_.load(); }

    float getLowMidFreq() const { return lowMidFreq_.load(); }
    float getMidHighFreq() const { return midHighFreq_.load(); }
    int getCrossoverSlope() const { return crossoverSlope_.load(); }
    float getSensitivity() const { return sensitivity_.load(); }
    float getThreshold() const { return threshold_.load(); }
    float getTransientDecay() const { return transientDecayMs_.load(); }
    float getBandWidth(int band) const {
        return (band >= 0 && band < 3) ? bandWidth_[band].load() : 1.0f;
    }
    float getPhaseSafetyThreshold() const { return phaseSafetyThreshold_.load(); }
    bool getPhaseSafetyEnabled() const { return phaseSafetyEnabled_.load(); }
    float getBlend() const { return blend_.load(); }

private:
    float sampleRate_ = 48000.0f;

    // Parameters
    std::atomic<float> lowMidFreq_{250.0f};
    std::atomic<float> midHighFreq_{3000.0f};
    std::atomic<int> crossoverSlope_{1}; // 1 = 24 dB/oct (LR4)

    std::atomic<float> sensitivity_{1.0f};
    std::atomic<float> threshold_{0.12f};
    std::atomic<float> transientDecayMs_{35.0f};

    std::atomic<float> bandWidth_[3]; // 0=Low, 1=Mid, 2=High
    std::atomic<float> phaseSafetyThreshold_{0.25f};
    std::atomic<bool> phaseSafetyEnabled_{true};
    std::atomic<float> blend_{1.0f};

    // Telemetry Atoms
    std::atomic<float> globalCorrelation_{1.0f};
    std::atomic<float> bandTransientDisplay_[3];
    std::atomic<float> safetyReductionDisplay_{0.0f};

    // Linkwitz-Riley Biquad implementation for crossovers
    struct Biquad {
        float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f, a1 = 0.0f, a2 = 0.0f;
        float x1 = 0.0f, x2 = 0.0f, y1 = 0.0f, y2 = 0.0f;

        inline float process(float in) {
            float out = in * b0 + x1 * b1 + x2 * b2 - y1 * a1 - y2 * a2;
            x2 = x1; x1 = in; y2 = y1; y1 = out;
            return out;
        }

        void setLPF(float f0, float sr, float q = 0.7071f) {
            float w0 = 2.0f * static_cast<float>(M_PI) * f0 / sr;
            float alpha = std::sin(w0) / (2.0f * q);
            float cosw0 = std::cos(w0);
            float a0 = 1.0f + alpha;
            b0 = ((1.0f - cosw0) / 2.0f) / a0;
            b1 = (1.0f - cosw0) / a0;
            b2 = b0;
            a1 = (-2.0f * cosw0) / a0;
            a2 = (1.0f - alpha) / a0;
        }

        void setHPF(float f0, float sr, float q = 0.7071f) {
            float w0 = 2.0f * static_cast<float>(M_PI) * f0 / sr;
            float alpha = std::sin(w0) / (2.0f * q);
            float cosw0 = std::cos(w0);
            float a0 = 1.0f + alpha;
            b0 = ((1.0f + cosw0) / 2.0f) / a0;
            b1 = (-(1.0f + cosw0)) / a0;
            b2 = b0;
            a1 = (-2.0f * cosw0) / a0;
            a2 = (1.0f - alpha) / a0;
        }

        void reset() {
            x1 = x2 = y1 = y2 = 0.0f;
        }
    };

    // Cascaded biquads for LR4 (24dB/oct) or single biquad for LR2 (12dB/oct)
    struct CrossoverFilter {
        Biquad b1, b2;
        void setLPF(float f0, float sr, int order) {
            float q = (order == 1) ? 0.70710678f : 0.5f;
            b1.setLPF(f0, sr, q);
            b2.setLPF(f0, sr, q);
        }
        void setHPF(float f0, float sr, int order) {
            float q = (order == 1) ? 0.70710678f : 0.5f;
            b1.setHPF(f0, sr, q);
            b2.setHPF(f0, sr, q);
        }
        inline float process(float in, int order) {
            float out1 = b1.process(in);
            return (order == 1) ? b2.process(out1) : out1;
        }
        void reset() {
            b1.reset();
            b2.reset();
        }
    };

    // Crossover instances for Stereo L and R channels
    CrossoverFilter xoverLowMidLP_[2];  // Low band L, R
    CrossoverFilter xoverLowMidHP_[2];  // Mid/High band L, R
    CrossoverFilter xoverMidHighLP_[2]; // Mid band L, R
    CrossoverFilter xoverMidHighHP_[2]; // High band L, R

    // Envelope followers per band
    struct TransientDetector {
        float fastEnv = 0.0f;
        float slowEnv = 0.0f;
        float currentTransient = 0.0f;

        inline float process(float monoIn, float fastAttackCoeff, float fastReleaseCoeff, float slowCoeff, float thresh, float sens) {
            float absX = std::abs(monoIn);

            // Fast envelope with asymmetric attack / decay
            if (absX > fastEnv) {
                fastEnv += fastAttackCoeff * (absX - fastEnv);
            } else {
                fastEnv += fastReleaseCoeff * (absX - fastEnv);
            }

            // Slow envelope (baseline / sustained dynamic level)
            slowEnv += slowCoeff * (absX - slowEnv);

            // Transient differential energy
            float diff = std::max(0.0f, fastEnv - slowEnv);
            float excess = diff - thresh;
            if (excess > 0.0f) {
                float rawFactor = (excess / (0.04f + thresh * 0.5f)) * sens;
                currentTransient = std::clamp(rawFactor, 0.0f, 1.0f);
            } else {
                currentTransient = 0.0f;
            }
            return currentTransient;
        }

        void reset() {
            fastEnv = slowEnv = currentTransient = 0.0f;
        }
    };

    TransientDetector detectors_[3]; // 0=Low, 1=Mid, 2=High

    // Coefficients
    float fastAttackCoeff_ = 0.0f;
    float fastReleaseCoeff_ = 0.0f;
    float slowCoeff_ = 0.0f;

    // Phase correlation accumulators
    float corrL2_ = 0.0f;
    float corrR2_ = 0.0f;
    float corrLR_ = 0.0f;
    int corrSampleCount_ = 0;

    // Per-band phase correlation accumulators
    float bandCorrL2_[3] = {0.0f};
    float bandCorrR2_[3] = {0.0f};
    float bandCorrLR_[3] = {0.0f};

    void updateCoefficients();
    void updateFilters();
};

#endif // TRANSIENT_STEREO_ENHANCER_H
