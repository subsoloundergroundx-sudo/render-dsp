#pragma once

#include <vector>
#include <cmath>
#include <atomic>
#include <algorithm>
#include <cstring>

/**
 * Smart Sidechain Processor supporting 3 Routing Modes:
 * 1. Volume Ducking: Broadband dynamic gain reduction triggered by sidechain level.
 * 2. Multiband Triggering: 4th-order Linkwitz-Riley crossover splitting; frequency-band selective ducking.
 * 3. Spectral Unmasking: Zero-latency dynamic multi-band peaking filterbank carving colliding frequencies.
 */
class SmartSidechain {
public:
    enum Mode {
        MODE_VOLUME_DUCKING = 0,
        MODE_MULTIBAND = 1,
        MODE_SPECTRAL = 2
    };

    enum TargetBand {
        BAND_LOW = 0,
        BAND_MID = 1,
        BAND_HIGH = 2,
        BAND_AUTO = 3
    };

    SmartSidechain();
    ~SmartSidechain() = default;

    void setSampleRate(int sampleRate);

    // Configuration
    void setEnabled(bool enabled) { enabled_.store(enabled, std::memory_order_relaxed); }
    bool isEnabled() const { return enabled_.load(std::memory_order_relaxed); }

    void setSourceTrack(int sourceTrack) { sourceTrack_.store(sourceTrack, std::memory_order_relaxed); }
    int getSourceTrack() const { return sourceTrack_.load(std::memory_order_relaxed); }

    void setMode(int mode) { mode_.store(std::clamp(mode, 0, 2), std::memory_order_relaxed); }
    int getMode() const { return mode_.load(std::memory_order_relaxed); }

    void setThresholdDb(float thresh) { thresholdDb_.store(std::clamp(thresh, -60.0f, 0.0f), std::memory_order_relaxed); }
    float getThresholdDb() const { return thresholdDb_.load(std::memory_order_relaxed); }

    void setAmount(float amount) { amount_.store(std::clamp(amount, 0.0f, 100.0f), std::memory_order_relaxed); }
    float getAmount() const { return amount_.load(std::memory_order_relaxed); }

    void setRatio(float ratio) { ratio_.store(std::clamp(ratio, 1.0f, 20.0f), std::memory_order_relaxed); }
    float getRatio() const { return ratio_.load(std::memory_order_relaxed); }

    void setAttackMs(float ms);
    float getAttackMs() const { return attackMs_.load(std::memory_order_relaxed); }

    void setReleaseMs(float ms);
    float getReleaseMs() const { return releaseMs_.load(std::memory_order_relaxed); }

    void setLowCrossover(float freq);
    float getLowCrossover() const { return lowCrossover_.load(std::memory_order_relaxed); }

    void setHighCrossover(float freq);
    float getHighCrossover() const { return highCrossover_.load(std::memory_order_relaxed); }

    void setTargetBand(int band) { targetBand_.store(std::clamp(band, 0, 3), std::memory_order_relaxed); }
    int getTargetBand() const { return targetBand_.load(std::memory_order_relaxed); }

    void setSpectralSensitivity(float sens) { spectralSens_.store(std::clamp(sens, 0.1f, 3.0f), std::memory_order_relaxed); }
    float getSpectralSensitivity() const { return spectralSens_.load(std::memory_order_relaxed); }

    void setSpectralSharpness(float sharp) { spectralSharp_.store(std::clamp(sharp, 0.5f, 2.0f), std::memory_order_relaxed); }
    float getSpectralSharpness() const { return spectralSharp_.load(std::memory_order_relaxed); }

    void setListen(bool listen) { listen_.store(listen, std::memory_order_relaxed); }
    bool isListen() const { return listen_.load(std::memory_order_relaxed); }

    // Telemetry
    float getGainReductionDb() const { return gainReductionDb_.load(std::memory_order_relaxed); }
    float getScInputLevel() const { return scInputLevel_.load(std::memory_order_relaxed); }
    float getBandLowGR() const { return bandLowGR_.load(std::memory_order_relaxed); }
    float getBandMidGR() const { return bandMidGR_.load(std::memory_order_relaxed); }
    float getBandHighGR() const { return bandHighGR_.load(std::memory_order_relaxed); }
    void getSpectralGR(float* out8Bins) const;

    // Core Audio Processing (in-place on mainBuffer, driven by sidechainBuffer)
    void process(float* mainBuffer, const float* sidechainBuffer, int numFrames);

private:
    int sampleRate_ = 48000;

    std::atomic<bool> enabled_{false};
    std::atomic<int> sourceTrack_{-1}; // -1 = None/Disabled
    std::atomic<int> mode_{MODE_VOLUME_DUCKING};
    std::atomic<float> thresholdDb_{-18.0f};
    std::atomic<float> amount_{60.0f};
    std::atomic<float> ratio_{4.0f};
    std::atomic<float> attackMs_{10.0f};
    std::atomic<float> releaseMs_{120.0f};
    std::atomic<float> lowCrossover_{200.0f};
    std::atomic<float> highCrossover_{3500.0f};
    std::atomic<int> targetBand_{BAND_LOW};
    std::atomic<float> spectralSens_{1.0f};
    std::atomic<float> spectralSharp_{1.0f};
    std::atomic<bool> listen_{false};

    // Telemetry atomics
    std::atomic<float> gainReductionDb_{0.0f};
    std::atomic<float> scInputLevel_{0.0f};
    std::atomic<float> bandLowGR_{0.0f};
    std::atomic<float> bandMidGR_{0.0f};
    std::atomic<float> bandHighGR_{0.0f};
    std::atomic<float> spectralGR_[8];

    // Internal Envelope States
    float envBroadband_ = 0.0f;
    float attackCoeff_ = 0.05f;
    float releaseCoeff_ = 0.005f;
    float smoothedGain_ = 1.0f;

    // Multiband Crossover Filters (4th-order Linkwitz-Riley)
    struct BiquadState {
        float x1 = 0.0f, x2 = 0.0f;
        float y1 = 0.0f, y2 = 0.0f;
        void reset() { x1 = x2 = y1 = y2 = 0.0f; }
        inline float process(float in, float b0, float b1, float b2, float a1, float a2) {
            float out = b0 * in + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
            x2 = x1; x1 = in;
            y2 = y1; y1 = out;
            return out;
        }
    };

    struct LR4Crossover {
        float b0_lp = 0.f, b1_lp = 0.f, b2_lp = 0.f, a1_lp = 0.f, a2_lp = 0.f;
        float b0_hp = 0.f, b1_hp = 0.f, b2_hp = 0.f, a1_hp = 0.f, a2_hp = 0.f;
        BiquadState lp1_L, lp2_L, lp1_R, lp2_R;
        BiquadState hp1_L, hp2_L, hp1_R, hp2_R;

        void calculateCoefficients(float freqHz, float sr);
        void reset();
        void split(float inL, float inR, float& outLpL, float& outLpR, float& outHpL, float& outHpR);
    };

    LR4Crossover crossoverLow_;
    LR4Crossover crossoverHigh_;
    float envBandLow_ = 0.0f;
    float envBandMid_ = 0.0f;
    float envBandHigh_ = 0.0f;
    float smoothedGainLow_ = 1.0f;
    float smoothedGainMid_ = 1.0f;
    float smoothedGainHigh_ = 1.0f;

    // Spectral Unmasking Filterbank (16 logarithmic bands)
    static constexpr int NUM_SPECTRAL_BANDS = 16;
    struct SpectralBand {
        float centerFreq = 1000.0f;
        float q = 1.414f;
        float envSC = 0.0f;
        float currentGainDb = 0.0f;
        BiquadState biquadL;
        BiquadState biquadR;
    };
    std::vector<SpectralBand> spectralBands_;

    void initSpectralBands();
    void updateBallisticCoefficients();

    // Specific mode processors
    void processVolumeDucking(float* mainBuffer, const float* scBuffer, int numFrames);
    void processMultiband(float* mainBuffer, const float* scBuffer, int numFrames);
    void processSpectral(float* mainBuffer, const float* scBuffer, int numFrames);
};
