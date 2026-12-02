#pragma once
#include <vector>
#include <complex>
#include <cmath>
#include <mutex>
#include <algorithm>
#include <atomic>
#include "DspModule.h"

/**
 * Gullfoss-Style Dynamic Spectral Equalizer (FftX Engine)
 *
 * Real-time FFT analysis & linear-phase synthesis engine.
 * Computes auditory critical-band masking thresholds, dynamically detecting
 * and attenuating harsh resonances (Tame), restoring masked subtle details (Recover),
 * applying perceptual spectral contouring (Boost), with configurable dynamic envelope
 * ballistics (Attack, Release, Threshold, Band Limits, Lookahead & Mix).
 */
class FftX : public DspModule {
public:
    FftX();
    ~FftX() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Core Gullfoss Controls
    void setBypass(bool bypass) override;
    void setTame(float tame);           // 0.0 .. 1.0 (0% .. 100%)
    void setRecover(float recover);     // 0.0 .. 1.0 (0% .. 100%)
    void setBoost(float boost);         // -1.0 .. +1.0 (-100% .. +100%)
    void setThreshold(float threshDb);  // -60.0 .. 0.0 dB
    void setAttack(float attackMs);     // 1.0 .. 200.0 ms
    void setRelease(float releaseMs);   // 10.0 .. 1000.0 ms
    void setFilterBand(float lowFreq, float highFreq); // Low Cut & High Cut (Hz)
    void setMix(float mix);             // 0.0 .. 1.0 (0% .. 100% Dry/Wet)
    void setLookahead(float ms);        // 0.0 .. 50.0 ms

    // Backwards compatibility & Advanced DSP Tuning
    void setIntensity(float intensity);
    void setSharpness(float sharpness);
    void setOversampling(int factor);

    // Getters for State & Parameters
    float getTame() const { return tame_.load(); }
    float getRecover() const { return recover_.load(); }
    float getBoost() const { return boost_.load(); }
    float getThreshold() const { return thresholdDb_.load(); }
    float getAttack() const { return attackMs_.load(); }
    float getRelease() const { return releaseMs_.load(); }
    float getLowFreq() const { return lowFreq_.load(); }
    float getHighFreq() const { return highFreq_.load(); }
    float getMix() const { return mix_.load(); }
    float getLookahead() const { return lookaheadMs_.load(); }
    float getSharpness() const { return sharpness_.load(); }
    int getOversampling() const { return oversampling_.load(); }

    // Visualizer & Telemetry Data Fetchers (Thread-safe for UI rendering)
    void getSpectrum(float* outMagnitudes, int numBins);
    void getDynamicCurve(float* outCurveDb, int numBins);
    void getActiveResonances(float* outResonances, int numBins);
    void getSpectralTelemetry(float* outTelemetry, int size);

private:
    static const int FFT_SIZE = 2048;
    static const int HOP_SIZE = 512;
    static const int HALF_FFT = FFT_SIZE / 2;

    std::atomic<bool> bypass_{false};
    std::atomic<float> tame_{0.30f};
    std::atomic<float> recover_{0.20f};
    std::atomic<float> boost_{0.0f};
    std::atomic<float> thresholdDb_{-30.0f};
    std::atomic<float> attackMs_{20.0f};
    std::atomic<float> releaseMs_{80.0f};
    std::atomic<float> lowFreq_{20.0f};
    std::atomic<float> highFreq_{20000.0f};
    std::atomic<float> mix_{1.0f};
    std::atomic<float> lookaheadMs_{10.0f};
    std::atomic<float> sharpness_{1.0f};
    std::atomic<int> oversampling_{1};
    std::atomic<float> intensity_{0.0f};

    // FIFO & Overlap-Add buffers
    std::vector<float> inputFifoL_;
    std::vector<float> inputFifoR_;
    std::vector<float> outFifoL_;
    std::vector<float> outFifoR_;
    std::vector<float> hopBufL_;
    std::vector<float> hopBufR_;
    int hopPos_ = 0;

    // Lookahead Delay Buffer (for dry/wet time alignment)
    std::vector<float> delayBufferL_;
    std::vector<float> delayBufferR_;
    size_t delayWritePos_ = 0;
    size_t delayReadPos_ = 0;
    size_t delaySamples_ = 0;

    // Window & Complex FFT work buffers
    std::vector<float> window_;
    std::vector<std::complex<float>> fftBufferL_;
    std::vector<std::complex<float>> fftBufferR_;

    // Spectral analysis & dynamic envelope state (persisted per bin)
    std::vector<float> currentMag_;
    std::vector<float> currentRes_;
    std::vector<float> currentGainDb_;
    std::vector<float> targetGainDb_;
    std::vector<float> maskingEnvelope_;

    // Telemetry & UI buffers (protected by mutex)
    std::mutex telemetryMutex_;
    std::vector<float> spectrumMag_;
    std::vector<float> dynamicCorrectionCurveDb_;
    std::vector<float> activeResonances_;
    float avgCutDb_ = 0.0f;
    float avgBoostDb_ = 0.0f;
    float maxCutDb_ = 0.0f;
    float maxBoostDb_ = 0.0f;

    void updateDelayLineSize();
    void processBlock();
    void computeAuditoryMasking();
    void computeFFT(std::vector<std::complex<float>>& data, bool inverse);
};
