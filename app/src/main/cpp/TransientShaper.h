#ifndef TRANSIENT_SHAPER_H
#define TRANSIENT_SHAPER_H

#include "DspModule.h"
#include <atomic>
#include <cmath>
#include <algorithm>

class TransientShaper : public DspModule {
public:
    TransientShaper();
    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;

    void setFreqLowMid(float freq) { freqLowMid_.store(freq); updateFilters(); }
    void setFreqMidHigh(float freq) { freqMidHigh_.store(freq); updateFilters(); }
    void setThreshold(int band, float thresh) { if(band>=0 && band<3) thresh_[band].store(thresh); }
    void setDrive(int band, float drive) { if(band>=0 && band<3) drive_[band].store(drive); }
    void setMix(int band, float mix) { if(band>=0 && band<3) mix_[band].store(mix); }
    void setSatType(int band, int type) { if(band>=0 && band<3) satType_[band].store(type); }
    void setDelta(int band, bool delta) { if(band>=0 && band<3) delta_[band].store(delta); }
    float getEnvelope(int band) { return (band>=0 && band<3) ? envDisplay_[band].load() : 0.0f; }

    // Lookahead and transient envelope settings
    void setLookaheadMs(float ms) {
        lookaheadMs_.store(std::clamp(ms, 0.0f, 25.0f));
        updateLookahead();
    }
    void setEnvelopeTimes(float attackMs, float releaseMs) {
        attackMs_.store(std::clamp(attackMs, 0.05f, 50.0f));
        releaseMs_.store(std::clamp(releaseMs, 5.0f, 500.0f));
        updateEnvelopeCoeffs();
    }
    void setSensitivity(float sens) {
        sensitivity_.store(std::clamp(sens, 0.1f, 5.0f));
    }
    float getLookaheadMs() const { return lookaheadMs_.load(); }
    float getAttackMs() const { return attackMs_.load(); }
    float getReleaseMs() const { return releaseMs_.load(); }
    float getSensitivity() const { return sensitivity_.load(); }

private:
    std::atomic<float> freqLowMid_{250.0f};
    std::atomic<float> freqMidHigh_{2500.0f};
    std::atomic<float> thresh_[3];
    std::atomic<float> drive_[3];
    std::atomic<float> mix_[3];
    std::atomic<float> envDisplay_[3];
    std::atomic<int> satType_[3];
    std::atomic<bool> delta_[3];

    std::atomic<float> lookaheadMs_{2.5f};
    std::atomic<float> attackMs_{1.0f};
    std::atomic<float> releaseMs_{50.0f};
    std::atomic<float> sensitivity_{1.0f};

    float sampleRate_ = 48000.0f;
    std::atomic<int> lookaheadSamples_{120};
    std::atomic<float> fastCoeff_{0.0f};
    std::atomic<float> slowCoeff_{0.0f};

    struct Biquad {
        float b0=1, b1=0, b2=0, a1=0, a2=0;
        float x1=0, x2=0, y1=0, y2=0;
        inline float process(float in) {
            float out = in * b0 + x1 * b1 + x2 * b2 - y1 * a1 - y2 * a2;
            x2 = x1; x1 = in; y2 = y1; y1 = out;
            return out;
        }
        void setLPF(float f0, float sr) {
            float w0 = 2.0f * (float)M_PI * f0 / sr;
            float alpha = std::sin(w0) / (2.0f * 0.7071f);
            float cosw0 = std::cos(w0);
            float a0 = 1.0f + alpha;
            b0 = ((1.0f - cosw0) / 2.0f) / a0; b1 = (1.0f - cosw0) / a0; b2 = b0;
            a1 = (-2.0f * cosw0) / a0; a2 = (1.0f - alpha) / a0;
        }
        void setHPF(float f0, float sr) {
            float w0 = 2.0f * (float)M_PI * f0 / sr;
            float alpha = std::sin(w0) / (2.0f * 0.7071f);
            float cosw0 = std::cos(w0);
            float a0 = 1.0f + alpha;
            b0 = ((1.0f + cosw0) / 2.0f) / a0; b1 = -(1.0f + cosw0) / a0; b2 = b0;
            a1 = (-2.0f * cosw0) / a0; a2 = (1.0f - alpha) / a0;
        }
    };

    struct LR4 {
        Biquad f1, f2;
        void setLPF(float f0, float sr) { f1.setLPF(f0, sr); f2.setLPF(f0, sr); }
        void setHPF(float f0, float sr) { f1.setHPF(f0, sr); f2.setHPF(f0, sr); }
        inline float process(float in) { return f2.process(f1.process(in)); }
    };

    LR4 lp1_[2], hp1_[2]; // LowMid crossover
    LR4 lp2_[2], hp2_[2]; // MidHigh crossover

    struct EnvFollower {
        float envFast=0, envSlow=0;
        inline float process(float in, float fastCoef, float slowCoef) {
            float absIn = std::abs(in);
            envFast = envFast + fastCoef * (absIn - envFast);
            envSlow = envSlow + slowCoef * (absIn - envSlow);
            return std::max(0.0f, envFast - envSlow);
        }
    };
    EnvFollower envs_[3][2];

    static const int DELAY_SIZE = 2048; // Up to ~42ms at 48kHz
    float delayBuffer_[3][2][DELAY_SIZE] = {0};
    int delayIdx_ = 0;
    
    void updateFilters();
    void updateLookahead();
    void updateEnvelopeCoeffs();

    // Saturation and Distortion Models
    inline float tapeSaturation(float in, float drive);
    inline float tubeSaturation(float in, float drive);
    inline float diodeSaturation(float in, float drive);
    inline float warmSaturation(float in, float drive);
    inline float triodeSaturation(float in, float drive);
    inline float punchSaturation(float in, float drive);
    inline float hardClipper(float in, float drive);
    inline float softClipper(float in, float drive);
};
#endif
