#ifndef MULTIBAND_DYNAMICS_H
#define MULTIBAND_DYNAMICS_H

#include "DspModule.h"
#include <atomic>
#include <cmath>
#include <algorithm>
#include <vector>

/**
 * FabFilter Pro-MB inspired 3-Band Multiband Dynamics Processor (Compressor & Expander)
 * Features:
 * - 3-Band phase-matched Linkwitz-Riley 4th Order (LR4) crossovers
 * - Downward/Upward Compression & Downward/Upward Expansion per band
 * - Adjustable Threshold, Ratio, Range (dB), Attack, Release, Knee, and Band Makeup Gain
 * - Configurable Lookahead Delay Buffer (0-20ms) for transparent zero-overshoot transient detection
 * - Solo, Mute, and Bypass switches per band
 * - Real-time Gain Reduction (GR) telemetry per band
 */
class MultibandDynamics : public DspModule {
public:
    MultibandDynamics();
    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;

    // Phase mode: 0 = Minimum Phase (LR4), 1 = Linear Phase (Phase-Aligned)
    void setPhaseMode(int mode) { phaseMode_.store(mode); }
    int getPhaseMode() const { return phaseMode_.load(); }

    void setBandAutoMakeup(int band, bool enabled) { if (band >= 0 && band < 3) autoMakeup_[band].store(enabled); }
    bool isBandAutoMakeup(int band) const { return (band >= 0 && band < 3) ? autoMakeup_[band].load() : false; }

    // Crossover frequencies (Free crossover: no artificial narrow-band or hard lockouts)
    void setFreqLowMid(float freq) {
        float f = std::clamp(freq, 20.0f, 20000.0f);
        freqLowMid_.store(f);
        updateFilters();
    }
    void setFreqMidHigh(float freq) {
        float f = std::clamp(freq, 20.0f, 20000.0f);
        freqMidHigh_.store(f);
        updateFilters();
    }
    void setCrossoverFrequency(int bandIndex, float freqHz) {
        float f = std::clamp(freqHz, 20.0f, 20000.0f);
        if (bandIndex == 0) {
            float maxF = freqMidHigh_.load() - 1.0f;
            freqLowMid_.store(std::clamp(f, 20.0f, maxF > 20.0f ? maxF : 20000.0f));
        } else if (bandIndex == 1) {
            float minF = freqLowMid_.load() + 1.0f;
            freqMidHigh_.store(std::clamp(f, minF < 20000.0f ? minF : 20.0f, 20000.0f));
        }
        updateFilters();
    }
    float getFreqLowMid() const { return freqLowMid_.load(); }
    float getFreqMidHigh() const { return freqMidHigh_.load(); }

    // Band parameters (band = 0: Low, 1: Mid, 2: High)
    // Mode: 0 = Downward Comp, 1 = Upward Comp, 2 = Downward Exp, 3 = Upward Exp
    void setBandMode(int band, int mode) { if (band >= 0 && band < 3) mode_[band].store(mode); }
    void setBandThreshold(int band, float threshDb) { if (band >= 0 && band < 3) threshDb_[band].store(std::clamp(threshDb, -60.0f, 0.0f)); }
    void setBandRatio(int band, float ratio) { if (band >= 0 && band < 3) ratio_[band].store(std::clamp(ratio, 1.0f, 30.0f)); }
    void setBandRange(int band, float rangeDb) { if (band >= 0 && band < 3) rangeDb_[band].store(std::clamp(rangeDb, -36.0f, 36.0f)); }
    void setBandAttack(int band, float attackMs) {
        if (band >= 0 && band < 3) {
            attackMs_[band].store(std::clamp(attackMs, 0.1f, 200.0f));
            updateEnvelopeCoeffs(band);
        }
    }
    void setBandRelease(int band, float releaseMs) {
        if (band >= 0 && band < 3) {
            releaseMs_[band].store(std::clamp(releaseMs, 5.0f, 2000.0f));
            updateEnvelopeCoeffs(band);
        }
    }
    void setBandGain(int band, float gainDb) { if (band >= 0 && band < 3) gainDb_[band].store(std::clamp(gainDb, -24.0f, 24.0f)); }
    void setBandKnee(int band, float kneeDb) { if (band >= 0 && band < 3) kneeDb_[band].store(std::clamp(kneeDb, 0.0f, 20.0f)); }
    void setBandBypass(int band, bool bypass) { if (band >= 0 && band < 3) bandBypass_[band].store(bypass); }
    void setBandSolo(int band, bool solo) { if (band >= 0 && band < 3) solo_[band].store(solo); }
    void setBandMute(int band, bool mute) { if (band >= 0 && band < 3) mute_[band].store(mute); }

    // Lookahead and global settings
    void setLookaheadMs(float ms) {
        lookaheadMs_.store(std::clamp(ms, 0.0f, 20.0f));
        updateLookahead();
    }
    void setLookaheadEnabled(bool enabled) { lookaheadEnabled_.store(enabled); }
    void setStereoLink(float link) { stereoLink_.store(std::clamp(link, 0.0f, 1.0f)); }

    // Telemetry
    float getGainReductionDb(int band) const {
        return (band >= 0 && band < 3) ? grDisplay_[band].load() : 0.0f;
    }
    float getBandEnvelope(int band) const {
        return (band >= 0 && band < 3) ? envDisplay_[band].load() : 0.0f;
    }
    float getLookaheadMs() const { return lookaheadMs_.load(); }
    bool isLookaheadEnabled() const { return lookaheadEnabled_.load(); }
    float getStereoLink() const { return stereoLink_.load(); }

    int getBandMode(int band) const { return (band >= 0 && band < 3) ? mode_[band].load() : 0; }
    float getBandThreshold(int band) const { return (band >= 0 && band < 3) ? threshDb_[band].load() : -18.0f; }
    float getBandRatio(int band) const { return (band >= 0 && band < 3) ? ratio_[band].load() : 4.0f; }
    float getBandRange(int band) const { return (band >= 0 && band < 3) ? rangeDb_[band].load() : -12.0f; }
    float getBandAttack(int band) const { return (band >= 0 && band < 3) ? attackMs_[band].load() : 15.0f; }
    float getBandRelease(int band) const { return (band >= 0 && band < 3) ? releaseMs_[band].load() : 100.0f; }
    float getBandGain(int band) const { return (band >= 0 && band < 3) ? gainDb_[band].load() : 0.0f; }
    float getBandKnee(int band) const { return (band >= 0 && band < 3) ? kneeDb_[band].load() : 4.0f; }
    bool isBandBypassed(int band) const { return (band >= 0 && band < 3) ? bandBypass_[band].load() : false; }
    bool isBandSolo(int band) const { return (band >= 0 && band < 3) ? solo_[band].load() : false; }
    bool isBandMuted(int band) const { return (band >= 0 && band < 3) ? mute_[band].load() : false; }

private:
    std::atomic<float> freqLowMid_{200.0f};
    std::atomic<float> freqMidHigh_{3200.0f};

    // 3 Bands parameters
    std::atomic<int> mode_[3];       // 0: Down Comp, 1: Up Comp, 2: Down Exp, 3: Up Exp
    std::atomic<float> threshDb_[3];
    std::atomic<float> ratio_[3];
    std::atomic<float> rangeDb_[3];
    std::atomic<float> attackMs_[3];
    std::atomic<float> releaseMs_[3];
    std::atomic<float> gainDb_[3];
    std::atomic<float> kneeDb_[3];
    std::atomic<bool> bandBypass_[3];
    std::atomic<bool> solo_[3];
    std::atomic<bool> mute_[3];
    std::atomic<bool> autoMakeup_[3];

    // Phase mode: 0 = Min-Phase, 1 = Linear-Phase
    std::atomic<int> phaseMode_{0};

    // Gain reduction & envelope display
    std::atomic<float> grDisplay_[3];
    std::atomic<float> envDisplay_[3];

    // Lookahead and Expert
    std::atomic<float> lookaheadMs_{3.0f};
    std::atomic<bool> lookaheadEnabled_{true};
    std::atomic<float> stereoLink_{1.0f}; // 1.0 = 100% linked

    float sampleRate_ = 48000.0f;
    std::atomic<int> lookaheadSamples_{144};

    // Envelope follower coefficients per band
    float attackCoeff_[3] = {0.0f};
    float releaseCoeff_[3] = {0.0f};
    float envDb_[3][2] = {{0.0f}}; // [band][channel]

    // Linkwitz-Riley 4th order (2 Cascaded Butterworth Biquads)
    struct Biquad {
        float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f, a1 = 0.0f, a2 = 0.0f;
        float x1 = 0.0f, x2 = 0.0f, y1 = 0.0f, y2 = 0.0f;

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
            b0 = ((1.0f - cosw0) / 2.0f) / a0;
            b1 = (1.0f - cosw0) / a0;
            b2 = b0;
            a1 = (-2.0f * cosw0) / a0;
            a2 = (1.0f - alpha) / a0;
        }

        void setHPF(float f0, float sr) {
            float w0 = 2.0f * (float)M_PI * f0 / sr;
            float alpha = std::sin(w0) / (2.0f * 0.7071f);
            float cosw0 = std::cos(w0);
            float a0 = 1.0f + alpha;
            b0 = ((1.0f + cosw0) / 2.0f) / a0;
            b1 = -(1.0f + cosw0) / a0;
            b2 = b0;
            a1 = (-2.0f * cosw0) / a0;
            a2 = (1.0f - alpha) / a0;
        }
    };

    struct LR4 {
        Biquad f1, f2;
        void setLPF(float f0, float sr) { f1.setLPF(f0, sr); f2.setLPF(f0, sr); }
        void setHPF(float f0, float sr) { f1.setHPF(f0, sr); f2.setHPF(f0, sr); }
        inline float process(float in) { return f2.process(f1.process(in)); }
    };

    LR4 lp1_[2], hp1_[2]; // Low-Mid crossover (Ch L, Ch R)
    LR4 lp2_[2], hp2_[2]; // Mid-High crossover (Ch L, Ch R)

    // Lookahead ring buffer for audio delay
    static const int MAX_DELAY = 2048; // ~42ms at 48kHz
    float delayBuffer_[3][2][MAX_DELAY] = {{{0.0f}}};
    int delayWriteIndex_ = 0;

    void updateFilters();
    void updateLookahead();
    void updateEnvelopeCoeffs(int band);

    // Compute dynamic gain for a given detector level in dB
    float computeTargetGainDb(int band, float detectorDb);
};

#endif // MULTIBAND_DYNAMICS_H
