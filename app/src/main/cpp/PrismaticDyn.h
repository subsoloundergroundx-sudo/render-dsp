#pragma once
#include <vector>
#include <complex>
#include <cmath>
#include <mutex>
#include <atomic>
#include <algorithm>
#include "DspModule.h"

/**
 * V3 EXPECTRAL - Prismatic Spectral Dynamics Processor
 * 
 * Features:
 * 1. Configurable FFT Resolution: 2048, 4096, 8192, 16384.
 * 2. 8x Oversampling Engine (Render / High-Precision Mode).
 * 3. 3-Band Linkwitz-Riley 4th Order (LR4) Crossover Filter Network.
 * 4. Continuous Manual Target Capture (Start / Stop Record).
 * 5. Psychoacoustic Spectral Target Profile Mapping.
 * 6. Lookahead Peak Guard Limiter & Zero-Latency Mode.
 * 7. Realtime Dynamic Telemetry & Spectrum Visualizer.
 */

struct PrismaticDynParams {
    float thresh = 0.05f;       // Difference threshold above/below target
    float ratio = 2.0f;         // Compression ratio (> 1.0)
    float attack_ms = 10.0f;    // Dynamic smoothing attack
    float release_ms = 80.0f;   // Dynamic smoothing release
    float expand_ratio = 1.0f;  // Expansion ratio (1.0 = off, > 1.0 = expand)
    float limit_thresh = 0.95f; // Brickwall limiter peak guard
    float thresh_offset_db = 0.0f; // Band threshold offset [-12, +12 dB]
    float q_factor = 0.707f;    // Band Q / Resonance
    bool active = true;         // Band Active toggle
};

// 2nd-Order Biquad Filter for Linkwitz-Riley Cascades
struct BiquadLR {
    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
    float a1 = 0.0f, a2 = 0.0f;
    float z1L = 0.0f, z2L = 0.0f;
    float z1R = 0.0f, z2R = 0.0f;

    void reset() {
        z1L = z2L = z1R = z2R = 0.0f;
    }

    inline void process(float inL, float inR, float& outL, float& outR) {
        float outValL = b0 * inL + z1L;
        z1L = b1 * inL - a1 * outValL + z2L;
        z2L = b2 * inL - a2 * outValL;

        float outValR = b0 * inR + z1R;
        z1R = b1 * inR - a1 * outValR + z2R;
        z2R = b2 * inR - a2 * outValR;

        outL = outValL;
        outR = outValR;
    }
};

// 4th Order Linkwitz-Riley Filter Pair (Low-Pass & High-Pass, 24 dB/oct)
class LinkwitzRiley4 {
public:
    void calculate(float cutoffHz, float sampleRate, bool lowPass);
    void reset();
    inline void process(float inL, float inR, float& outL, float& outR) {
        float midL, midR;
        biquad1_.process(inL, inR, midL, midR);
        biquad2_.process(midL, midR, outL, outR);
    }
private:
    BiquadLR biquad1_;
    BiquadLR biquad2_;
};

class PrismaticDyn : public DspModule {
public:
    static const int MAX_FFT_SIZE = 16384;
    static const int DEFAULT_FFT_SIZE = 2048;
    static const int NUM_BANDS = 3; // 0 = Low, 1 = Mid, 2 = High
    static const int LOOKAHEAD_SAMPLES = 64;

    PrismaticDyn();
    ~PrismaticDyn() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Plugin Controls
    void setBypass(bool bypass) override;
    void setCrossovers(float lowMidHz, float midHighHz);
    void setBandParams(int bandIdx, float thresh, float ratio, float attackMs, float releaseMs, float expandRatio, float limitThresh);
    void setMix(float mix);
    void setOutputGainDb(float gainDb);

    // V3 Spectral Enhanced Controls
    void setGlobalV3Params(
        float thresholdDb,
        float ratio,
        float attackMs,
        float releaseMs,
        float kneeDb,
        float dryWet,
        float limiterDb,
        bool limiterOn,
        float outGainDb,
        float lfTiming,
        float hfTiming,
        int mode,
        int sidechainMode
    );

    void setBandFilter(int bandIdx, float freqHz, float threshOffsetDb, float qFactor, bool active);
    void setZeroLatency(bool zeroLatency);

    // Advanced DSP Config (Gear Settings)
    void setFFTResolution(int windowSize);
    int getFFTResolution() const { return fftSize_.load(std::memory_order_relaxed); }
    void setOversampleFactor(int factor); // 1 or 8
    int getOversampleFactor() const { return oversampleFactor_.load(std::memory_order_relaxed); }

    // Target Spectrum Capture & Import
    void triggerCaptureTarget();
    void setContinuousCapture(bool active);
    bool isContinuousCapturing() const { return continuousCapturing_.load(std::memory_order_relaxed); }
    void setAutoMatch(bool enabled);
    void resetTargetProfile();
    void setTargetProfileDirect(const float* bins, int numBins);

    // Telemetry & Spectrum Visualizer
    void getSpectrumData(float* outCurrentMag, float* outTargetProfile, float* outGainCurve, int numBins);
    void getTelemetry(float* outTelemetry, int size); // [0: Low GR, 1: Mid GR, 2: High GR, 3: Peak In, 4: Peak Out, 5: Match Progress]

    // Getters for State
    PrismaticDynParams getBandParams(int bandIdx) const;
    float getLowMidCrossover() const { return lowMidHz_.load(std::memory_order_relaxed); }
    float getMidHighCrossover() const { return midHighHz_.load(std::memory_order_relaxed); }
    float getMix() const { return mix_.load(std::memory_order_relaxed); }
    float getOutputGainDb() const { return outputGainDb_.load(std::memory_order_relaxed); }
    bool isAutoMatch() const { return autoMatch_.load(std::memory_order_relaxed); }
    int getMode() const { return mode_.load(std::memory_order_relaxed); }
    bool isTargetLoaded() const { return targetLoaded_.load(std::memory_order_relaxed); }

private:
    void setupBuffers();
    void updateCrossoverFilters();
    void processHopBlock();
    int getBandIndex(int bin, float binFreq) const;
    float computeGain(float current_mag, float target_mag, const PrismaticDynParams& p, int bin, int band_idx, float alphaAttack, float alphaRelease);
    static void executeFFT(std::vector<std::complex<float>>& data, bool inverse);

    // 8x Oversampling routines
    void upsample8x(const float* inBuf, float* outBuf, int numFrames);
    void downsample8x(const float* inBuf, float* outBuf, int numFrames);

    std::atomic<bool> bypass_{false};
    std::atomic<float> mix_{1.0f};
    std::atomic<float> outputGainDb_{0.0f};
    std::atomic<float> lowMidHz_{250.0f};
    std::atomic<float> midHighHz_{4000.0f};
    std::atomic<bool> autoMatch_{false};
    std::atomic<bool> captureRequested_{false};
    std::atomic<bool> continuousCapturing_{false};
    int captureFramesLeft_ = 0;

    // Advanced Config
    std::atomic<int> fftSize_{DEFAULT_FFT_SIZE};
    int currentFftSize_ = DEFAULT_FFT_SIZE;
    int currentHopSize_ = DEFAULT_FFT_SIZE / 4;
    std::atomic<int> oversampleFactor_{1}; // 1 = 1x, 8 = 8x

    // V3 Global Dynamics
    std::atomic<float> globalThresholdDb_{-10.0f};
    std::atomic<float> globalRatio_{2.5f};
    std::atomic<float> globalAttackMs_{10.0f};
    std::atomic<float> globalReleaseMs_{80.0f};
    std::atomic<float> globalKneeDb_{4.0f};
    std::atomic<float> limiterThresholdDb_{0.0f};
    std::atomic<bool> limiterOn_{true};
    std::atomic<float> lfTiming_{0.0f}; // -100 to +100%
    std::atomic<float> hfTiming_{0.0f}; // -100 to +100%
    std::atomic<int> mode_{0};          // 0 = Compress, 1 = Expand, 2 = Freeze
    std::atomic<int> sidechainMode_{0}; // 0 = Direct, 1 = SC
    std::atomic<bool> zeroLatency_{false};
    std::atomic<bool> targetLoaded_{false};

    // Linkwitz-Riley 4th Order Crossover Filters
    LinkwitzRiley4 lrLowPass1_;  // Low band LP at lowMidHz
    LinkwitzRiley4 lrHighPass1_; // Mid band HP at lowMidHz
    LinkwitzRiley4 lrLowPass2_;  // Mid band LP at midHighHz
    LinkwitzRiley4 lrHighPass2_; // High band HP at midHighHz

    // Per-Band Dynamics Parameters
    PrismaticDynParams bandParams_[NUM_BANDS];
    PrismaticDynParams cachedBandParams_[NUM_BANDS];
    mutable std::mutex paramsMutex_;

    // Ringbuffers for Overlap-Add
    std::vector<float> inputFifoL_;
    std::vector<float> inputFifoR_;
    std::vector<float> outFifoL_;
    std::vector<float> outFifoR_;
    int outRingPos_ = 0;
    std::vector<float> hopBufL_;
    std::vector<float> hopBufR_;
    int hopPos_ = 0;

    // Lookahead limiter buffer
    std::vector<float> lookaheadBufL_;
    std::vector<float> lookaheadBufR_;
    int lookaheadWriteIdx_ = 0;
    float limiterGainSmoothed_ = 1.0f;

    // Hann Window
    std::vector<float> window_;

    // FFT & Spectrum buffers
    std::vector<std::complex<float>> freqDomainL_;
    std::vector<std::complex<float>> freqDomainR_;
    std::vector<float> targetProfile_;
    std::vector<float> smoothedGain_;
    std::vector<float> currentMags_;
    std::vector<float> gainCurves_;
    std::vector<float> currentMagDisplay_;
    std::vector<float> targetMagDisplay_;
    std::vector<float> gainCurveDisplay_;
    std::mutex displayMutex_;

    // Telemetry
    std::atomic<float> bandGR_[NUM_BANDS];
    std::atomic<float> peakIn_{0.0f};
    std::atomic<float> peakOut_{0.0f};

    // 8x Oversampling buffers & state
    std::vector<float> upsampledBuffer_;
    std::vector<float> oversampleHistoryL_;
    std::vector<float> oversampleHistoryR_;
    std::vector<float> decimateHistoryL_;
    std::vector<float> decimateHistoryR_;
};
