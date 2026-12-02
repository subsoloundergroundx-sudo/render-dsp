#pragma once

#include "DspModule.h"
#include <vector>
#include <cmath>
#include <algorithm>
#include <cstring>
#include <atomic>

/**
 * ============================================================================
 * MOBILE MASTERING SUITE RENDER DSP PRO - MULTIBAND DSP ENGINE
 * Target: Android NDK (C++20, Real-Time Audio Safe, Zero-Allocation in Audio Thread)
 * 
 * Architecture:
 * 1. 3-Band Architecture (Low / Mid / High)
 * 2. Crossover:
 *    - LR4 Crossover (Linkwitz-Riley 4th Order / 24dB/oct Min Phase)
 *    - Optional Linear Phase FIR Crossover
 * 3. Lookahead Buffer (0 - 10 ms delay compensation)
 * 4. Multiband Saturation Types:
 *    - 0: 404F (SP-404 Resonant Vinyl Isolator & Diode Distortion)
 *    - 1: Tape (3rd & 5th Harmonic Rich Magnetic Tape Saturation)
 *    - 2: Diode (Even-Order 2nd Harmonic Asymmetric Triode Tube Drive)
 *    - 3: Crunch (Wave-Folding & Lo-Fi Bitcrush/Downsampler)
 * 5. Per-Band Dynamics & Controls:
 *    - Bypass, Mute, Solo
 *    - Threshold (-60 to 0 dB), Ratio (1 to 20), Attack (0.1 to 100ms), Release (5 to 1000ms)
 *    - Drive (0 to 1.0), Mix (0 to 1.0)
 * 6. Master Lookahead Peak Limiter & Dry/Wet Blend
 * ============================================================================
 */

enum class SaturationType {
    SAT_404F = 0,
    SAT_TAPE = 1,
    SAT_DIODE = 2,
    SAT_CRUNCH = 3,
    SAT_MAGNETIC = 4,
    SAT_ATR102 = 5,
    SAT_MTR90 = 6,
    SAT_A800 = 7,
    SAT_MM1200 = 8,
    SAT_JH24 = 9
};

class LR4Biquad {
public:
    void setLowpass(float cutoffHz, float sampleRate);
    void setHighpass(float cutoffHz, float sampleRate);
    void reset();

    inline float process(float in) {
        float out = b0_ * in + b1_ * x1_ + b2_ * x2_ - a1_ * y1_ - a2_ * y2_;
        x2_ = x1_; x1_ = in;
        y2_ = y1_; y1_ = out;
        return out;
    }

private:
    float b0_ = 1.0f, b1_ = 0.0f, b2_ = 0.0f;
    float a1_ = 0.0f, a2_ = 0.0f;
    float x1_ = 0.0f, x2_ = 0.0f;
    float y1_ = 0.0f, y2_ = 0.0f;
};

// 4th-order Linkwitz-Riley Filter (2 cascaded 2nd-order Butterworth biquads)
class LR4FilterStereo {
public:
    void setLowpass(float cutoffHz, float sampleRate);
    void setHighpass(float cutoffHz, float sampleRate);
    void reset();

    void processStereo(float inL, float inR, float& outL, float& outR) {
        outL = biquad1L_.process(inL);
        outL = biquad2L_.process(outL);
        outR = biquad1R_.process(inR);
        outR = biquad2R_.process(outR);
    }

private:
    LR4Biquad biquad1L_, biquad2L_;
    LR4Biquad biquad1R_, biquad2R_;
};

class LR4Crossover {
public:
    void init(int sampleRate, float lowMidHz = 250.0f, float midHighHz = 3500.0f);
    void reset();
    void setCrossoverFrequencies(float lowMidHz, float midHighHz, int sampleRate);

    void processStereoSample(
        float inL, float inR,
        float& lowL, float& lowR,
        float& midL, float& midR,
        float& highL, float& highR
    );

private:
    int sampleRate_ = 48000;
    float lowMidHz_ = 250.0f;
    float midHighHz_ = 3500.0f;

    LR4FilterStereo lpLow_;      // Low band: LP4 at lowMid
    LR4FilterStereo hpLow_;      // Split above lowMid
    LR4FilterStereo lpMid_;      // Mid band: LP4 at midHigh
    LR4FilterStereo hpMid_;      // High band: HP4 at midHigh
};

class LinearPhaseCrossover {
public:
    LinearPhaseCrossover(int numTaps = 63);
    ~LinearPhaseCrossover() = default;

    void init(int numTaps, int sampleRate, float lowMidHz = 250.0f, float midHighHz = 3500.0f);
    void reset();
    void setCrossoverFrequencies(float lowMidHz, float midHighHz, int sampleRate);
    int getLatencySamples() const { return (numTaps_ - 1) / 2; }

    void processStereoSample(
        float inL, float inR,
        float& lowL, float& lowR,
        float& midL, float& midR,
        float& highL, float& highR
    );

private:
    int numTaps_ = 63;
    int sampleRate_ = 48000;
    float lowMidCutoff_ = 250.0f;
    float midHighCutoff_ = 3500.0f;

    std::vector<float> firLowCoeffs_;
    std::vector<float> firHighCoeffs_;
    std::vector<float> historyL_;
    std::vector<float> historyR_;
    int head_ = 0;

    void designFilters();
};

class BandProcessor {
public:
    BandProcessor();
    ~BandProcessor() = default;

    void setSampleRate(int sampleRate);
    void reset();

    // Controls
    void setSaturationType(int type) { satType_.store(std::clamp(type, 0, 9), std::memory_order_relaxed); }
    void setDrive(float val) { drive_.store(std::clamp(val, 0.0f, 1.0f), std::memory_order_relaxed); }
    void setGranularAmount(float val) { granularAmount_.store(std::clamp(val, 0.0f, 1.0f), std::memory_order_relaxed); }
    void setCrunchDrive(float val) { crunchDrive_.store(std::clamp(val, 0.0f, 1.0f), std::memory_order_relaxed); }
    void setMix(float val) { mixValue_.store(std::clamp(val, 0.0f, 1.0f), std::memory_order_relaxed); }
    void setBypass(bool bypass) { bypassed_.store(bypass, std::memory_order_relaxed); }
    void setMute(bool mute) { muted_.store(mute, std::memory_order_relaxed); }
    void setSolo(bool solo) { soloed_.store(solo, std::memory_order_relaxed); }
    void setTapeColor(float color) { tapeColor_.store(std::clamp(color, -1.0f, 1.0f), std::memory_order_relaxed); }
    void setReelSpeed(int speed) { reelSpeed_.store(std::clamp(speed, 0, 2), std::memory_order_relaxed); }

    // Dynamics Controls
    void setThresholdDb(float threshDb) { threshDb_.store(std::clamp(threshDb, -60.0f, 0.0f), std::memory_order_relaxed); }
    void setRatio(float ratio) { ratio_.store(std::clamp(ratio, 1.0f, 20.0f), std::memory_order_relaxed); }
    void setAttackMs(float attackMs) {
        attackMs_.store(std::clamp(attackMs, 0.1f, 200.0f), std::memory_order_relaxed);
        updateCoefficients();
    }
    void setReleaseMs(float releaseMs) {
        releaseMs_.store(std::clamp(releaseMs, 5.0f, 1000.0f), std::memory_order_relaxed);
        updateCoefficients();
    }

    int getSaturationType() const { return satType_.load(std::memory_order_relaxed); }
    float getDrive() const { return drive_.load(std::memory_order_relaxed); }
    float getMix() const { return mixValue_.load(std::memory_order_relaxed); }
    bool isBypassed() const { return bypassed_.load(std::memory_order_relaxed); }
    bool isMuted() const { return muted_.load(std::memory_order_relaxed); }
    bool isSoloed() const { return soloed_.load(std::memory_order_relaxed); }
    float getTapeColor() const { return tapeColor_.load(std::memory_order_relaxed); }
    int getReelSpeed() const { return reelSpeed_.load(std::memory_order_relaxed); }
    float getThresholdDb() const { return threshDb_.load(std::memory_order_relaxed); }
    float getRatio() const { return ratio_.load(std::memory_order_relaxed); }
    float getAttackMs() const { return attackMs_.load(std::memory_order_relaxed); }
    float getReleaseMs() const { return releaseMs_.load(std::memory_order_relaxed); }

    void setActivity(float val) { activity_.store(val, std::memory_order_relaxed); }
    float getActivity() const { return activity_.load(std::memory_order_relaxed); }

    // Block snapshot parameters for zero-atomic-load inner loop
    struct BlockParams {
        int satType;
        float drive;
        float tapeColor;
        int reelSpeed;
        float mix;
        bool bypassed;
        bool muted;
        float threshDb;
        float ratio;
    };
    BlockParams loadBlockParams() const {
        return {
            satType_.load(std::memory_order_relaxed),
            drive_.load(std::memory_order_relaxed),
            tapeColor_.load(std::memory_order_relaxed),
            reelSpeed_.load(std::memory_order_relaxed),
            mixValue_.load(std::memory_order_relaxed),
            bypassed_.load(std::memory_order_relaxed),
            muted_.load(std::memory_order_relaxed),
            threshDb_.load(std::memory_order_relaxed),
            ratio_.load(std::memory_order_relaxed)
        };
    }

    void processSample(float inL, float inR, float& outL, float& outR);
    void processSampleFast(float inL, float inR, float& outL, float& outR, const BlockParams& p);

private:
    int sampleRate_ = 48000;

    std::atomic<int> satType_{0};
    std::atomic<float> drive_{0.2f};
    std::atomic<float> granularAmount_{0.0f};
    std::atomic<float> crunchDrive_{0.1f};
    std::atomic<float> mixValue_{1.0f};
    std::atomic<bool> bypassed_{false};
    std::atomic<bool> muted_{false};
    std::atomic<bool> soloed_{false};
    std::atomic<float> tapeColor_{0.0f}; // -1.0 Vintage Warm .. 0.0 Neutral .. +1.0 Focus Crisp
    std::atomic<int> reelSpeed_{1};      // 0 = 7.5 IPS, 1 = 15 IPS, 2 = 30 IPS
    std::atomic<float> activity_{0.0f};

    std::atomic<float> threshDb_{0.0f};
    std::atomic<float> ratio_{2.0f};
    std::atomic<float> attackMs_{20.0f};
    std::atomic<float> releaseMs_{100.0f};

    float attackCoeff_ = 0.9f;
    float releaseCoeff_ = 0.99f;
    float envelope_ = 0.0f;

    // Smoothed audio-thread parameters (anti-zipper)
    float smoothDrive_ = 0.2f;
    float smoothTapeColor_ = 0.0f;
    float smoothMix_ = 1.0f;

    // Magnetic tape hysteresis & color state per channel
    float hysteresisL_ = 0.0f;
    float hysteresisR_ = 0.0f;
    float bumpLpL_ = 0.0f;
    float bumpLpR_ = 0.0f;
    float silkLpL_ = 0.0f;
    float silkLpR_ = 0.0f;
    float dcX1L_ = 0.0f, dcY1L_ = 0.0f;
    float dcX1R_ = 0.0f, dcY1R_ = 0.0f;

    // Precomputed coefficients (updated in setSampleRate / updateCoefficients)
    float alphaBump_[3] = {0.015f, 0.011f, 0.008f}; // Head-bump LPF (7.5 / 15 / 30 IPS)
    float alphaSilk_[3] = {0.42f, 0.58f, 0.74f};    // HF self-erasure / silk LPF
    float alphaDc_ = 0.996f;
    float alphaParam_ = 0.002f;

    static constexpr int MAX_GRAIN_BUFFER = 4096;
    float grainBufferL_[MAX_GRAIN_BUFFER];
    float grainBufferR_[MAX_GRAIN_BUFFER];
    int grainWritePos_ = 0;
    float grainPhase1_ = 0.0f;
    float grainPhase2_ = 0.5f;
    float grainSize_ = 512.0f;
    float lfoPhase_ = 0.0f;

    int crunchSampleHoldCounter_ = 0;
    float crunchHoldL_ = 0.0f;
    float crunchHoldR_ = 0.0f;

    struct StateVariable404F {
        float s1_L = 0.0f, s2_L = 0.0f;
        float s1_R = 0.0f, s2_R = 0.0f;
        void reset() { s1_L = s2_L = s1_R = s2_R = 0.0f; }
        void processStereo(float inL, float inR, float& outL, float& outR, float sampleRate, float intensity);
    } filter404F_;

    void updateCoefficients();
    void applySaturation(float inL, float inR, float& outL, float& outR, int satType, float intensity, float tapeColor, int reelSpeed);
    void applyDynamics(float inL, float inR, float& outL, float& outR, float threshDb, float ratio);
    void applyTapeColorContour(float& sL, float& sR, float tapeColor, int reelSpeed, float driveAmt);

    static inline float sanitize(float val) {
        if (std::isnan(val) || std::isinf(val)) return 0.0f;
        if (std::abs(val) < 1e-15f) return 0.0f;
        return val;
    }
};

class PeakLimiter {
public:
    PeakLimiter(float lookaheadMs = 3.0f);
    ~PeakLimiter() = default;

    void setSampleRate(int sampleRate);
    void setCeiling(float ceilingDb);
    void setRelease(float releaseMs);
    void setLookahead(float lookaheadMs);
    void reset();

    int getLookaheadSamples() const { return lookaheadSamples_; }
    float getLastMinGain() const { return lastMinGain_; }
    void resetMinGain() { lastMinGain_ = 1.0f; }
    void processStereoSample(float inL, float inR, float& outL, float& outR);

private:
    int sampleRate_ = 48000;
    std::atomic<float> ceilingLinear_{0.988553f}; // -0.1 dBFS
    std::atomic<float> releaseCoeff_{0.999f};
    float envelope_ = 0.0f;
    float lastMinGain_ = 1.0f;

    static constexpr int MAX_LOOKAHEAD = 2048;
    float lookaheadBufL_[MAX_LOOKAHEAD];
    float lookaheadBufR_[MAX_LOOKAHEAD];
    int writePos_ = 0;
    int lookaheadSamples_ = 144;
};

class MultibandProcessor : public DspModule {
public:
    MultibandProcessor();
    ~MultibandProcessor() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Crossover Mode: 0 = LR4 Min Phase, 1 = Linear Phase FIR
    void setCrossoverMode(int mode) { crossoverMode_.store(mode, std::memory_order_relaxed); }
    int getCrossoverMode() const { return crossoverMode_.load(std::memory_order_relaxed); }

    void setLookaheadMs(float ms);
    float getLookaheadMs() const { return lookaheadMs_.load(std::memory_order_relaxed); }

    // Band Access
    BandProcessor& getLowBand() { return lowBand_; }
    BandProcessor& getMidBand() { return midBand_; }
    BandProcessor& getHighBand() { return highBand_; }
    BandProcessor& getBand(int index) {
        if (index == 0) return lowBand_;
        if (index == 1) return midBand_;
        return highBand_;
    }

    // Crossover Frequency Cutoffs
    void setCrossover(float lowMidHz, float midHighHz);
    float getLowMidHz() const { return lowMidHz_.load(std::memory_order_relaxed); }
    float getMidHighHz() const { return midHighHz_.load(std::memory_order_relaxed); }

    // Limiter Master
    void setLimiterCeiling(float ceilingDb) { limiter_.setCeiling(ceilingDb); }
    void setLimiterRelease(float releaseMs) { limiter_.setRelease(releaseMs); }
    void setEnableLimiter(bool enable) { enableLimiter_.store(enable, std::memory_order_relaxed); }
    bool isLimiterEnabled() const { return enableLimiter_.load(std::memory_order_relaxed); }

    // Master Mix
    void setMasterDryWet(float mix) { masterMix_.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed); }
    float getMasterDryWet() const { return masterMix_.load(std::memory_order_relaxed); }

    // Telemetry for UI (lock-free, 4 floats: lowAct, midAct, highAct, limiterGrDb)
    void getTelemetry(float* out4) const;

private:
    LR4Crossover lr4Crossover_;
    LinearPhaseCrossover firCrossover_;
    std::atomic<int> crossoverMode_{0}; // 0 = LR4, 1 = Linear Phase

    BandProcessor lowBand_;
    BandProcessor midBand_;
    BandProcessor highBand_;
    PeakLimiter limiter_{3.0f};

    std::atomic<float> lowMidHz_{250.0f};
    std::atomic<float> midHighHz_{3500.0f};
    std::atomic<float> lookaheadMs_{2.5f};
    std::atomic<bool> enableLimiter_{true};
    std::atomic<float> masterMix_{1.0f};
    std::atomic<float> limiterGrDb_{0.0f};

    static constexpr int MAX_DELAY = 4096;
    float dryDelayL_[MAX_DELAY];
    float dryDelayR_[MAX_DELAY];
    int dryWritePos_ = 0;
};
