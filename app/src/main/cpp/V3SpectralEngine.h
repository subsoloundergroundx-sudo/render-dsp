#pragma once

#include <array>
#include <vector>
#include <complex>
#include <cmath>
#include <algorithm>
#include <atomic>

#if defined(__ARM_NEON) || defined(__ARM_NEON__)
#include <arm_neon.h>
#endif

/**
 * ============================================================================
 * V3 SPECTRAL ENGINE - MOBILE REAL-TIME DSP CORE (ARM NEON SIMD OPTIMIZED)
 * Linkwitz-Riley 4th-Order (LR4) 3-Band Split + Mid/Side Dynamics + Target Analyzer
 * ============================================================================
 */

struct V3BandParams {
    float thresholdDb = -18.0f; // dBFS
    float ratio = 2.5f;         // Compression ratio (e.g. 2.5:1)
    float attackMs = 10.0f;     // ms
    float releaseMs = 80.0f;    // ms
    float kneeDb = 4.0f;        // Soft-knee width in dB
    float offsetDb = 0.0f;      // Manual makeup / offset in dB
    float qFactor = 0.7071f;    // Filter Q
    float msBalance = 0.0f;     // -1.0 (Mid only) to +1.0 (Side only)
};

struct V3MidSideFrame {
    float mid;
    float side;
};

// 2nd-Order Biquad Section (used in cascaded pairs for LR4 24dB/oct)
class V3Biquad {
public:
    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
    float a1 = 0.0f, a2 = 0.0f;
    float z1 = 0.0f, z2 = 0.0f;

    void reset() { z1 = 0.0f; z2 = 0.0f; }

    inline float process(float in) {
        float out = in * b0 + z1;
        z1 = in * b1 - out * a1 + z2;
        z2 = in * b2 - out * a2;
        return out;
    }

    void setLowPass(float freqHz, float q, float sampleRate) {
        float w0 = 2.0f * static_cast<float>(M_PI) * (freqHz / sampleRate);
        float cosw0 = std::cos(w0);
        float sinw0 = std::sin(w0);
        float alpha = sinw0 / (2.0f * q);

        float a0 = 1.0f + alpha;
        b0 = ((1.0f - cosw0) * 0.5f) / a0;
        b1 = (1.0f - cosw0) / a0;
        b2 = ((1.0f - cosw0) * 0.5f) / a0;
        a1 = (-2.0f * cosw0) / a0;
        a2 = (1.0f - alpha) / a0;
    }

    void setHighPass(float freqHz, float q, float sampleRate) {
        float w0 = 2.0f * static_cast<float>(M_PI) * (freqHz / sampleRate);
        float cosw0 = std::cos(w0);
        float sinw0 = std::sin(w0);
        float alpha = sinw0 / (2.0f * q);

        float a0 = 1.0f + alpha;
        b0 = ((1.0f + cosw0) * 0.5f) / a0;
        b1 = (-(1.0f + cosw0)) / a0;
        b2 = ((1.0f + cosw0) * 0.5f) / a0;
        a1 = (-2.0f * cosw0) / a0;
        a2 = (1.0f - alpha) / a0;
    }
};

// 4th-Order Linkwitz-Riley Filter Pair (24dB/octave slope, flat summing)
class V3LinkwitzRiley4 {
private:
    V3Biquad lp1, lp2;
    V3Biquad hp1, hp2;
    float currentFreq_ = 1000.0f;
    float currentQ_ = 0.7071f;
    float targetFreq_ = 1000.0f;
    float targetQ_ = 0.7071f;

public:
    void init(float freqHz, float q, float sampleRate) {
        currentFreq_ = targetFreq_ = freqHz;
        currentQ_ = targetQ_ = q;
        updateCoeffs(sampleRate);
        reset();
    }

    void reset() {
        lp1.reset(); lp2.reset();
        hp1.reset(); hp2.reset();
    }

    void setCutoff(float freqHz, float q, float sampleRate) {
        targetFreq_ = std::clamp(freqHz, 20.0f, sampleRate * 0.45f);
        targetQ_ = std::clamp(q, 0.1f, 10.0f);
        updateCoeffs(sampleRate);
    }

    void updateCoeffs(float sampleRate) {
        // Q-smoothing: one-pole smoothing of cutoff and Q
        currentFreq_ += (targetFreq_ - currentFreq_) * 0.05f;
        currentQ_ += (targetQ_ - currentQ_) * 0.05f;

        lp1.setLowPass(currentFreq_, currentQ_, sampleRate);
        lp2.setLowPass(currentFreq_, currentQ_, sampleRate);
        hp1.setHighPass(currentFreq_, currentQ_, sampleRate);
        hp2.setHighPass(currentFreq_, currentQ_, sampleRate);
    }

    inline void process(float in, float& outLow, float& outHigh) {
        // Cascaded Butterworth sections form Linkwitz-Riley 4th order
        outLow = lp2.process(lp1.process(in));
        outHigh = hp2.process(hp1.process(in));
    }
};

class V3SpectralEngine {
public:
    static constexpr int NUM_BANDS = 3; // 0=Bass, 1=Mid, 2=Treble
    static constexpr int FFT_SIZE = 512;

    V3SpectralEngine();
    ~V3SpectralEngine() = default;

    void init(float sampleRate);
    void reset();

    // ------------------------------------------------------------------------
    // 1. TARGET SPECTRAL & DYNAMIC ANALYZER
    // ------------------------------------------------------------------------
    void analyzeTargetBuffer(const float* targetAudioL, const float* targetAudioR, int numSamples, float sampleRate);

    // ------------------------------------------------------------------------
    // 2. SMART / MANUAL OVERRIDE & PARAMETER SYSTEM
    // ------------------------------------------------------------------------
    void setSmartAutoEnabled(bool enabled) { smartAutoEnabled_.store(enabled, std::memory_order_relaxed); }
    bool isSmartAutoEnabled() const { return smartAutoEnabled_.load(std::memory_order_relaxed); }

    void setMidSideEnabled(bool enabled) { midSideEnabled_.store(enabled, std::memory_order_relaxed); }
    bool isMidSideEnabled() const { return midSideEnabled_.load(std::memory_order_relaxed); }

    void setCrossovers(float lowMidHz, float midHighHz, float qLow = 0.7071f, float qHigh = 0.7071f);
    void setUserBandParams(int bandIdx, const V3BandParams& params);
    V3BandParams getActiveBandParams(int bandIdx) const;

    // ------------------------------------------------------------------------
    // 3. REAL-TIME AUDIO BUFFER PROCESSING (Zero Heap Allocation)
    // ------------------------------------------------------------------------
    void processAudioBlock(float* leftChannel, float* rightChannel, int numFrames, float sampleRate);

    // Telemetry readouts
    void getTargetSpectrum(float* outSpectrum, int numBins) const;
    void getGainReduction(float* outGR) const;

private:
    void updateActiveParameters();
    void computeFFT(const float* inMono, int numSamples, std::array<float, FFT_SIZE>& outMag);
    void split3BandLR4(float inSample, float& outBass, float& outMid, float& outTreble);

    inline V3MidSideFrame encodeMidSide(float left, float right) const {
        return { 0.5f * (left + right), 0.5f * (left - right) };
    }

    inline void decodeMidSide(float mid, float side, float& outLeft, float& outRight) const {
        outLeft = mid + side;
        outRight = mid - side;
    }

    float computeSoftKneeGainReduction(float envDb, float threshDb, float ratio, float kneeDb);
    float updateEnvelope(float input, float& state, float attackMs, float releaseMs, float sampleRate);

    // Engine States
    std::atomic<bool> smartAutoEnabled_{true};
    std::atomic<bool> midSideEnabled_{true};
    float sampleRate_ = 48000.0f;

    // 3-Band LR4 Crossover Filters
    V3LinkwitzRiley4 crossoverLowMidM_, crossoverLowMidS_;
    V3LinkwitzRiley4 crossoverMidHighM_, crossoverMidHighS_;

    float lowMidFreq_ = 350.0f;
    float midHighFreq_ = 3800.0f;
    float qLowMid_ = 0.7071f;
    float qMidHigh_ = 0.7071f;

    // Envelope states per band [Band]
    std::array<float, NUM_BANDS> envStateMid_{0.0f, 0.0f, 0.0f};
    std::array<float, NUM_BANDS> envStateSide_{0.0f, 0.0f, 0.0f};
    std::array<float, NUM_BANDS> liveGainReduction_{0.0f, 0.0f, 0.0f};

    // Parameters
    std::array<V3BandParams, NUM_BANDS> targetDynamicProfile_;
    std::array<V3BandParams, NUM_BANDS> userParams_;
    std::array<V3BandParams, NUM_BANDS> activeParams_;

    // Target Frequency Spectrum
    std::array<float, FFT_SIZE> targetSpectrumFFT_{};
};
