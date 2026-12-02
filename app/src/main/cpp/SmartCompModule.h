#pragma once

#include "DspModule.h"
#include <atomic>
#include <cmath>
#include <algorithm>
#include <vector>

/**
 * MODULE: SmartComp (ID: 21)
 *
 * 100% Automatic Musical Compressor & Dynamic Color Processor:
 * - NO manual attack or release knobs: fully program-dependent.
 * - Hybrid Peak + RMS detector with crest factor analysis.
 * - Dynamic attack (5..35 ms: slow on transients to preserve punch, fast on sustained material).
 * - Dual release (fast 60ms + slow 600ms, automatic blend + extension on deep GR).
 * - Automatic threshold & ratio tracking average musical program level (ratio 1.5:1 to 4:1).
 * - Wide soft-knee (10 dB) gain computer with max GR capped between 3 and 6 dB based on Amount.
 * - In-path musical saturation: valve/tube even harmonics + tape odd harmonics with DC blocker.
 * - Sidechain filtering: HPF (20..300 Hz), LPF (2kHz..22kHz), Focus peaking filter (100Hz..8kHz, -12..+12dB).
 * - Dual Modes: FULL (Fullband) and MULTI (3-Band Linkwitz-Riley 4th order linear crossover).
 * - Parallel dry/wet mix with dry delay compensation and output safety soft limiter (-0.3 dBFS).
 * - Real-time lock-free telemetry: inputLevel, outputLevel, grSmoothed, crest.
 */
class SmartCompModule : public DspModule {
public:
    enum CompMode {
        MODE_FULL = 0,
        MODE_MULTI = 1
    };

    struct TelemetryData {
        float inLevelDb = -60.0f;
        float outLevelDb = -60.0f;
        float grDb = 0.0f;
        float crestDb = 0.0f;
    };

    SmartCompModule();
    ~SmartCompModule() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Parameter Setters
    void setAmount(float amount);
    void setDrive(float drive);
    void setMix(float mix);
    void setHpf(float freqHz);
    void setLpf(float freqHz);
    void setFocusFreq(float freqHz);
    void setFocusGain(float gainDb);
    void setMode(int mode);
    void setAllParams(float amount, float drive, float mix, float hpf, float lpf, float focusFreq, float focusGain, int mode);

    // Telemetry Getter
    void getTelemetry(TelemetryData& outTelem) const;

private:
    class BiquadFilter {
    public:
        void reset() {
            z1_ = 0.0f;
            z2_ = 0.0f;
        }

        void setHighpass(float freq, float sampleRate, float Q = 0.7071f);
        void setLowpass(float freq, float sampleRate, float Q = 0.7071f);
        void setPeaking(float freq, float gainDb, float sampleRate, float Q = 1.2f);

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

    // 4th-order Linkwitz-Riley crossover filter (cascaded Butterworth Q=0.7071)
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

    // Single band compression channel state
    struct CompressorCore {
        float envPeak = 0.0f;
        float envRms = 0.0f;
        float crest = 6.0f;
        float longLevel = -24.0f;
        float grSmoothed = 0.0f;
        DcBlocker dcBlockerL;
        DcBlocker dcBlockerR;

        void reset() {
            envPeak = 0.0f;
            envRms = 0.0f;
            crest = 6.0f;
            longLevel = -24.0f;
            grSmoothed = 0.0f;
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

    static inline float linToDb(float lin) {
        return 20.0f * std::log10(std::max(lin, 1e-9f));
    }

    static inline float protectSample(float s) {
        if (std::isnan(s) || std::isinf(s)) return 0.0f;
        if (std::abs(s) < 1e-15f) return 0.0f;
        return std::clamp(s, -3.0f, 3.0f);
    }

    void updateFilterCoefficients();

    // Core compression processing on a single stereo sample pair
    void processCore(float inL, float inR, float scInL, float scInR,
                     CompressorCore& core,
                     float amount, float drive,
                     float& outL, float& outR);

    // Target parameters
    std::atomic<float> targetAmount_{0.5f};      // 0..1
    std::atomic<float> targetDrive_{1.0f};       // 0..3
    std::atomic<float> targetMix_{1.0f};         // 0..1
    std::atomic<float> targetHpf_{60.0f};        // 20..300 Hz
    std::atomic<float> targetLpf_{20000.0f};     // 2k..22k Hz
    std::atomic<float> targetFocusFreq_{2500.0f};// 100..8000 Hz
    std::atomic<float> targetFocusGain_{0.0f};   // -12..+12 dB
    std::atomic<int> targetMode_{MODE_FULL};     // 0=FULL, 1=MULTI

    // Smoothed parameters
    float smoothAmount_ = 0.5f;
    float smoothDrive_ = 1.0f;
    float smoothMix_ = 1.0f;
    float smoothHpf_ = 60.0f;
    float smoothLpf_ = 20000.0f;
    float smoothFocusFreq_ = 2500.0f;
    float smoothFocusGain_ = 0.0f;

    // Filters for Fullband Sidechain
    BiquadFilter scHpfL_, scHpfR_;
    BiquadFilter scLpfL_, scLpfR_;
    BiquadFilter scFocusL_, scFocusR_;

    // Multiband Crossover Filters (Low/Mid split at 200Hz, Mid/High split at 3500Hz)
    LinkwitzRiley4 lrLowMidL_, lrLowMidR_;
    LinkwitzRiley4 lrMidHighL_, lrMidHighR_;

    // Compression Cores: 1 for Fullband, 3 for Multiband
    CompressorCore fullCore_;
    CompressorCore lowCore_;
    CompressorCore midCore_;
    CompressorCore highCore_;

    // Delay buffer for phase-aligned dry mix when filtering
    static constexpr int DRY_DELAY_SAMPLES = 8;
    float dryDelayL_[DRY_DELAY_SAMPLES] = {0.0f};
    float dryDelayR_[DRY_DELAY_SAMPLES] = {0.0f};
    int dryDelayIndex_ = 0;

    // Telemetry
    std::atomic<float> telemetryInLevelDb_{-60.0f};
    std::atomic<float> telemetryOutLevelDb_{-60.0f};
    std::atomic<float> telemetryGrDb_{0.0f};
    std::atomic<float> telemetryCrestDb_{6.0f};
};
