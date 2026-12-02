#pragma once

#include "DspModule.h"
#include <atomic>
#include <cmath>
#include <algorithm>

/**
 * MODULE: BlomDynamics (ID: 22)
 *
 * Automatic Musical Upward Expander & 3-Band Transient Shaper:
 * - 3-Band Linkwitz-Riley crossover: Low (<200 Hz), Mid (200 Hz - 5 kHz), High (>5 kHz).
 * - Dual envelope followers per band:
 *     - envFast (attack 1ms, release 20ms)
 *     - envSlow (attack 20ms, release 200ms)
 *     - diffDb = toDb(envFast) - toDb(envSlow)
 * - Transient Shaper:
 *     - diffDb > 0: shapeDb = +diffDb * punch * bandPunchScale[b] (boosts attack)
 *     - diffDb <= 0: shapeDb = +diffDb * body * bandBodyScale[b] (controls tail/decay)
 * - Automatic Upward Expansion:
 *     - dynamic threshold: longLevel - 3 dB
 *     - upDb = max(0, levelDb - thresholdDb) * (1 - 1/upRatio(amount)) [upRatio 1.2 to 2.0]
 * - Combined gain smoothed with 2ms attack / 30ms release.
 * - Peak-only saturation on enhanced transients with DC blocking.
 * - High band Air blend with de-essing protection.
 * - Flat sum recombination with safety soft limiter (-0.3 dBFS ceiling).
 * - Delay-compensated parallel dry/wet mix.
 * - Lock-free telemetry for 3-band visualizer and meters.
 */
class BlomDynamicsModule : public DspModule {
public:
    struct TelemetryData {
        float inLevelDb = -60.0f;
        float outLevelDb = -60.0f;
        float lowGainDb = 0.0f;
        float midGainDb = 0.0f;
        float highGainDb = 0.0f;
        float expansionDb = 0.0f;
    };

    BlomDynamicsModule();
    ~BlomDynamicsModule() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Parameter Setters
    void setAmount(float amount);
    void setPunch(float punch);
    void setBody(float body);
    void setAir(float air);
    void setMix(float mix);
    void setAllParams(float amount, float punch, float body, float air, float mix);

    // Telemetry Getter
    void getTelemetry(TelemetryData& outTelem) const;

private:
    class BiquadFilter {
    public:
        void reset() { z1_ = 0.0f; z2_ = 0.0f; }
        void setHighpass(float freq, float sampleRate, float Q = 0.7071f);
        void setLowpass(float freq, float sampleRate, float Q = 0.7071f);

        inline float process(float in) {
            float out = b0_ * in + z1_;
            z1_ = b1_ * in - a1_ * out + z2_;
            z2_ = b2_ * in - a2_ * out;
            if (std::abs(z1_) < 1e-15f) z1_ = 0.0f;
            if (std::abs(z2_) < 1e-15f) z2_ = 0.0f;
            return out;
        }
    private:
        float b0_ = 1.0f, b1_ = 0.0f, b2_ = 0.0f;
        float a1_ = 0.0f, a2_ = 0.0f;
        float z1_ = 0.0f, z2_ = 0.0f;
    };

    // 4th-order Linkwitz-Riley Crossover Filter (Cascaded Butterworth pairs)
    class LinkwitzRiley4 {
    public:
        void reset() {
            lp1_.reset(); lp2_.reset();
            hp1_.reset(); hp2_.reset();
        }
        void setCutoff(float freq, float sampleRate) {
            lp1_.setLowpass(freq, sampleRate, 0.7071f);
            lp2_.setLowpass(freq, sampleRate, 0.7071f);
            hp1_.setHighpass(freq, sampleRate, 0.7071f);
            hp2_.setHighpass(freq, sampleRate, 0.7071f);
        }
        inline void process(float in, float& lowOut, float& highOut) {
            lowOut = lp2_.process(lp1_.process(in));
            highOut = hp2_.process(hp1_.process(in));
        }
    private:
        BiquadFilter lp1_, lp2_;
        BiquadFilter hp1_, hp2_;
    };

    // DC Blocker filter
    struct DcBlocker {
        float x1 = 0.0f;
        float y1 = 0.0f;
        void reset() { x1 = 0.0f; y1 = 0.0f; }
        inline float process(float x) {
            float y = x - x1 + 0.995f * y1;
            x1 = x;
            y1 = y;
            if (std::abs(y1) < 1e-15f) y1 = 0.0f;
            return y;
        }
    };

    // State per frequency band
    struct BandState {
        float envFast = 0.0f;
        float envSlow = 0.0f;
        float longLevel = -24.0f;
        float gainSmoothedDb = 0.0f;
        DcBlocker dcBlockerL;
        DcBlocker dcBlockerR;

        void reset() {
            envFast = 0.0f;
            envSlow = 0.0f;
            longLevel = -24.0f;
            gainSmoothedDb = 0.0f;
            dcBlockerL.reset();
            dcBlockerR.reset();
        }
    };

    static inline float calcCoef(float timeMs, float sampleRate) {
        if (timeMs <= 0.001f) return 1.0f;
        float tauSec = timeMs * 0.001f;
        return 1.0f - std::exp(-1.0f / (sampleRate * tauSec + 1e-9f));
    }

    static inline float dbToLin(float db) {
        return std::pow(10.0f, db * 0.05f);
    }

    static inline float toDb(float lin) {
        return 20.0f * std::log10(std::max(lin, 1e-9f));
    }

    static inline float protectSample(float s) {
        if (std::isnan(s) || std::isinf(s)) return 0.0f;
        if (std::abs(s) < 1e-15f) return 0.0f;
        return std::clamp(s, -3.0f, 3.0f);
    }

    void updateFilterCoefficients();

    // Target parameters
    std::atomic<float> targetAmount_{0.5f}; // 0..1
    std::atomic<float> targetPunch_{0.5f};  // 0..1
    std::atomic<float> targetBody_{0.5f};   // 0..1
    std::atomic<float> targetAir_{0.4f};    // 0..1
    std::atomic<float> targetMix_{1.0f};    // 0..1

    // Smoothed parameters
    float smoothAmount_ = 0.5f;
    float smoothPunch_ = 0.5f;
    float smoothBody_ = 0.5f;
    float smoothAir_ = 0.4f;
    float smoothMix_ = 1.0f;

    // 4th order Linkwitz-Riley Crossover Filters:
    // Split 1 at 200 Hz (Low / MidHigh)
    LinkwitzRiley4 lrLowMidL_, lrLowMidR_;
    // Split 2 at 5000 Hz (Mid / High)
    LinkwitzRiley4 lrMidHighL_, lrMidHighR_;

    // 3 Frequency bands: 0 = Low (<200 Hz), 1 = Mid (200-5000 Hz), 2 = High (>5000 Hz)
    BandState bands_[3];

    // Dry delay line for group-delay compensated parallel mix
    static constexpr int DRY_DELAY_SAMPLES = 16;
    float dryDelayL_[DRY_DELAY_SAMPLES] = {0.0f};
    float dryDelayR_[DRY_DELAY_SAMPLES] = {0.0f};
    int dryDelayIndex_ = 0;

    // Telemetry
    std::atomic<float> telemetryInLevelDb_{-60.0f};
    std::atomic<float> telemetryOutLevelDb_{-60.0f};
    std::atomic<float> telemetryLowGainDb_{0.0f};
    std::atomic<float> telemetryMidGainDb_{0.0f};
    std::atomic<float> telemetryHighGainDb_{0.0f};
    std::atomic<float> telemetryExpansionDb_{0.0f};
};
