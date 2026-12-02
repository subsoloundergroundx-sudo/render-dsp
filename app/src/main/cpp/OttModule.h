#pragma once

#include "DspModule.h"
#include <atomic>
#include <cmath>
#include <algorithm>
#include <vector>
#include <cstring>

/**
 * OttModule:
 * Professional High-Performance 3-Band Upward/Downward Multiband Dynamics Processor.
 * Inspired by classic Xfer OTT / Ableton Multiband Dynamics.
 *
 * Real-time Audio Architecture:
 * - Linkwitz-Riley 4th Order (LR4) 24 dB/oct Crossover Split: Low, Mid, High bands.
 * - Per-band Dual Dynamics Engine:
 *     1. Downward Compression (tames peaks above high threshold with aggressive ratio)
 *     2. Upward Compression (lifts quiet details below low threshold)
 * - Attack & Release envelopes scaled dynamically by global Time factor.
 * - Global Depth (dry/wet blend) and Input/Output Gain trims.
 * - Telemetry metrics for UI visualization: per-band gain reduction & upward boost.
 * - Fast math, branch-free where possible, zero allocation in audio callback.
 */

struct OttBandFilter {
    // 2 cascaded 2nd-order Butterworth biquads = 4th order Linkwitz-Riley
    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
    float a1 = 0.0f, a2 = 0.0f;
    float x1_1 = 0.0f, x2_1 = 0.0f, y1_1 = 0.0f, y2_1 = 0.0f;
    float x1_2 = 0.0f, x2_2 = 0.0f, y1_2 = 0.0f, y2_2 = 0.0f;

    void setLowpass(float cutoffHz, float sampleRate);
    void setHighpass(float cutoffHz, float sampleRate);
    void reset();

    inline float process(float in) {
        // Stage 1
        float stage1 = b0 * in + b1 * x1_1 + b2 * x2_1 - a1 * y1_1 - a2 * y2_1;
        x2_1 = x1_1; x1_1 = in;
        y2_1 = y1_1; y1_1 = stage1;

        // Stage 2
        float stage2 = b0 * stage1 + b1 * x1_2 + b2 * x2_2 - a1 * y1_2 - a2 * y2_2;
        x2_2 = x1_2; x1_2 = stage1;
        y2_2 = y1_2; y1_2 = stage2;

        return stage2;
    }
};

class OttModule : public DspModule {
public:
    OttModule();
    ~OttModule() override = default;

    void process(float* buffer, int numFrames) override;
    void reset() override;
    void setSampleRate(int sampleRate) override;

    // Global parameters
    void setDepth(float depth) { depth_.store(std::clamp(depth, 0.0f, 1.0f)); }
    float getDepth() const { return depth_.load(); }

    void setTimeScale(float timeScale) {
        timeScale_.store(std::clamp(timeScale, 0.1f, 5.0f));
        updateEnvelopeCoefficients();
    }
    float getTimeScale() const { return timeScale_.load(); }

    void setInGainDb(float gainDb) { inGainDb_.store(std::clamp(gainDb, -24.0f, 24.0f)); }
    float getInGainDb() const { return inGainDb_.load(); }

    void setOutGainDb(float gainDb) { outGainDb_.store(std::clamp(gainDb, -24.0f, 24.0f)); }
    float getOutGainDb() const { return outGainDb_.load(); }

    void setCrossovers(float lowMidHz, float midHighHz) {
        lowMidHz_.store(std::clamp(lowMidHz, 40.0f, 1000.0f));
        midHighHz_.store(std::clamp(midHighHz, 800.0f, 12000.0f));
        updateCrossovers();
    }
    float getLowMidHz() const { return lowMidHz_.load(); }
    float getMidHighHz() const { return midHighHz_.load(); }

    // Band parameters: band 0=Low, 1=Mid, 2=High
    void setBandUpward(int band, float amount) {
        if (band >= 0 && band < 3) upwardComp_[band].store(std::clamp(amount, 0.0f, 1.0f));
    }
    float getBandUpward(int band) const {
        return (band >= 0 && band < 3) ? upwardComp_[band].load() : 0.0f;
    }

    void setBandDownward(int band, float amount) {
        if (band >= 0 && band < 3) downwardComp_[band].store(std::clamp(amount, 0.0f, 1.0f));
    }
    float getBandDownward(int band) const {
        return (band >= 0 && band < 3) ? downwardComp_[band].load() : 0.0f;
    }

    void setBandGainDb(int band, float gainDb) {
        if (band >= 0 && band < 3) bandGainDb_[band].store(std::clamp(gainDb, -18.0f, 18.0f));
    }
    float getBandGainDb(int band) const {
        return (band >= 0 && band < 3) ? bandGainDb_[band].load() : 0.0f;
    }

    void setBandThresholdDb(int band, float threshDb) {
        if (band >= 0 && band < 3) bandThreshDb_[band].store(std::clamp(threshDb, -60.0f, 0.0f));
    }
    float getBandThresholdDb(int band) const {
        return (band >= 0 && band < 3) ? bandThreshDb_[band].load() : -24.0f;
    }

    // Telemetry for UI visualization (gain reduction in dB, upward boost in dB)
    void getTelemetry(float* outTelemetry); // [lowGr, lowUp, midGr, midUp, highGr, highUp]

private:
    void updateCrossovers();
    void updateEnvelopeCoefficients();

    std::atomic<float> depth_{1.0f};       // 0..1
    std::atomic<float> timeScale_{1.0f};   // 0.1..5.0
    std::atomic<float> inGainDb_{0.0f};
    std::atomic<float> outGainDb_{0.0f};

    std::atomic<float> lowMidHz_{180.0f};
    std::atomic<float> midHighHz_{3500.0f};

    // 3 Bands: 0=Low, 1=Mid, 2=High
    std::atomic<float> upwardComp_[3];
    std::atomic<float> downwardComp_[3];
    std::atomic<float> bandGainDb_[3];
    std::atomic<float> bandThreshDb_[3];

    // Filter banks for stereo channels
    OttBandFilter lpLowMid_[2];   // Low band extraction
    OttBandFilter hpLowMid_[2];   // Mid+High extraction
    OttBandFilter lpMidHigh_[2];  // Mid extraction from Mid+High
    OttBandFilter hpMidHigh_[2];  // High extraction from Mid+High

    // Envelope followers per band (stereo)
    float envDetector_[3][2]{};
    float gainReductionSmooth_[3]{};
    float upwardBoostSmooth_[3]{};

    // Coefficients
    float attackCoeff_[3]{};
    float releaseCoeff_[3]{};

    // Telemetry atomics
    std::atomic<float> meterGr_[3]{};
    std::atomic<float> meterUp_[3]{};

    // Pre-allocated scratch buffers
    std::vector<float> bandBufferLow_;
    std::vector<float> bandBufferMid_;
    std::vector<float> bandBufferHigh_;
};
