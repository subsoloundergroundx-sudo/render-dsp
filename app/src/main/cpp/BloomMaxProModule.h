#pragma once

#include "DspModule.h"
#include <array>
#include <atomic>
#include <cstdint>

/**
 * BloomMaxProModule (Module ID: 28)
 *
 * Adaptive Spectral Tonal Contour & Variance Squash Processor (STFT WOLA):
 * - Real-time & HQ Render modes:
 *     - Normal: FFT 1024, Hop 512 (50% overlap, sqrt-Hann COLA)
 *     - HQ:     FFT 2048, Hop 512 (75% overlap, sqrt-Hann COLA, wider spectral smoothing)
 * - Dual adaptive envelopes per bin:
 *     - fastEnv (4ms attack / 35ms release) for transient peaks
 *     - slowEnv (28ms attack / 180ms release) for tonal body + 1800ms selfMemory
 * - Hybrid target: lerp(natural reference curve (120/f)^0.18 scaled level-invariantly, selfMemory, targetBlend)
 * - Smooth 4-region tonal bias (Low / Lo-Mid / Hi-Mid / High) + 1 kHz pivot spectral Tilt
 * - Non-linear spectral variance compression (Squash), spatial bin smoothing & temporal smoothing
 * - Automatic perceptual energy compensation (60ms smoothed sqrt(inEnergy / outEnergy))
 * - Wait-free 64-point log-spaced gain curve + energyDeltaDb + transientActivity telemetry
 */
class BloomMaxProModule final : public DspModule {
public:
    static constexpr int kTelemetryPoints = 64;
    static constexpr int kMaxFftSize = 2048;
    static constexpr int kMaxNumBins = (kMaxFftSize / 2) + 1;

    struct BloomMaxProState {
        float amount = 0.55f;         // [0.0 .. 1.0]
        float squash = 0.40f;         // [0.0 .. 1.0]
        float tilt = 0.00f;           // [-1.0 .. +1.0]
        float transientFocus = 0.35f; // [0.0 .. 1.0]
        float targetBlend = 0.55f;    // [0.0 .. 1.0]
        float biasLow = 0.00f;        // [-1.0 .. +1.0]
        float biasLoMid = 0.00f;      // [-1.0 .. +1.0]
        float biasHiMid = 0.00f;      // [-1.0 .. +1.0]
        float biasHigh = 0.00f;       // [-1.0 .. +1.0]
        bool hqRenderMode = false;
        bool bypass = false;
    };

    BloomMaxProModule() noexcept;
    ~BloomMaxProModule() override = default;

    BloomMaxProModule(const BloomMaxProModule&) = delete;
    BloomMaxProModule& operator=(const BloomMaxProModule&) = delete;

    void setSampleRate(int sampleRate) override;
    void reset() override;
    void setBypass(bool bypass) override;
    void process(float* buffer, int numFrames) override;

    void setParams(
        float amount,
        float squash,
        float tilt,
        float transientFocus,
        float targetBlend,
        float biasLow,
        float biasLoMid,
        float biasHiMid,
        float biasHigh,
        bool hqRenderMode
    ) noexcept;

    void setOfflineRenderMode(bool offline) noexcept;
    bool getHqRenderMode() const noexcept { return hqRenderModeParam_.load(std::memory_order_relaxed); }

    void getTelemetry(
        float* outGainCurveDb,
        int numPoints,
        float& outEnergyDeltaDb,
        float& outTransientActivity
    ) const noexcept;

private:
    static constexpr float kEpsilon = 1e-7f;

    static inline float clampf(float v, float lo, float hi) noexcept;
    static inline float smoothstep(float edge0, float edge1, float x) noexcept;
    static inline float sanitizeSample(float v) noexcept;

    void initFftTables() noexcept;
    void configure(float sr, bool isHq) noexcept;
    void updateBiasTiltLut(int numBins) noexcept;
    float coeffFromMs(float ms) const noexcept;
    float computeRegionBias(float freq) const noexcept;
    float computeTilt(float freq) const noexcept;

    void radix2Fft(
        int fftSize,
        std::array<float, kMaxFftSize>& real,
        std::array<float, kMaxFftSize>& imag,
        bool inverse
    ) const noexcept;

    void processStftHop(const BloomMaxProState& st) noexcept;
    void publishTelemetry(int numBins, float compGain, float avgTrans) noexcept;
    void publishNeutralTelemetry() noexcept;

    // Atomic parameters from UI/JNI
    std::atomic<float> amountParam_{0.55f};
    std::atomic<float> squashParam_{0.40f};
    std::atomic<float> tiltParam_{0.00f};
    std::atomic<float> transientFocusParam_{0.35f};
    std::atomic<float> targetBlendParam_{0.55f};
    std::atomic<float> biasLowParam_{0.00f};
    std::atomic<float> biasLoMidParam_{0.00f};
    std::atomic<float> biasHiMidParam_{0.00f};
    std::atomic<float> biasHighParam_{0.00f};
    std::atomic<bool> hqRenderModeParam_{false};
    std::atomic<bool> offlineRenderParam_{false};
    std::atomic<bool> bypassParam_{false};

    // Wait-free telemetry snapshots
    std::array<std::atomic<float>, kTelemetryPoints> teleGainCurveDb_{};
    std::atomic<float> teleEnergyDeltaDb_{0.0f};
    std::atomic<float> teleTransientActivity_{0.0f};

    // Audio-thread configuration state
    float srFloat_ = 48000.0f;
    int fftSize_ = 1024;
    int hopSize_ = 512;
    int numBins_ = 513;
    bool activeHq_ = false;
    bool lutDirty_ = true;
    bool firstSignalSeen_ = false;

    float cachedTilt_ = 0.0f;
    float cachedBiasLow_ = 0.0f;
    float cachedBiasLoMid_ = 0.0f;
    float cachedBiasHiMid_ = 0.0f;
    float cachedBiasHigh_ = 0.0f;

    int audibleBinStart_ = 1;
    int audibleBinEnd_ = 512;
    float refCurveAudibleSum_ = 1.0f;

    // Spectral arrays (max 1025 bins)
    std::array<float, kMaxNumBins> binFreqs_{};
    std::array<float, kMaxNumBins> referenceCurve_{};
    std::array<float, kMaxNumBins> biasTiltLut_{};
    std::array<float, kMaxNumBins> fastEnv_{};
    std::array<float, kMaxNumBins> slowEnv_{};
    std::array<float, kMaxNumBins> selfMemory_{};
    std::array<float, kMaxNumBins> prevGain_{};
    std::array<float, kMaxNumBins> magScratch_{};
    std::array<float, kMaxNumBins> rawGainsScratch_{};
    std::array<float, kMaxNumBins> spatialGainsScratch_{};
    std::array<float, kMaxNumBins> outBinGains_{};
    float smoothedCompGain_ = 1.0f;

    // Precomputed FFT & sqrt-Hann tables for 1024 and 2048
    std::array<float, 1024> win1024_{};
    std::array<float, 2048> win2048_{};
    std::array<uint16_t, 1024> bitRev1024_{};
    std::array<uint16_t, 2048> bitRev2048_{};
    std::array<float, 512> twCos1024_{};
    std::array<float, 512> twSin1024_{};
    std::array<float, 1024> twCos2048_{};
    std::array<float, 1024> twSin2048_{};

    // Precomputed log-spaced bin indices for 64 telemetry points
    std::array<int, kTelemetryPoints> teleBinMap_{};

    // Circular STFT overlap-add buffers
    std::array<float, kMaxFftSize> inRingL_{};
    std::array<float, kMaxFftSize> inRingR_{};
    std::array<float, kMaxFftSize> outOlaL_{};
    std::array<float, kMaxFftSize> outOlaR_{};
    std::array<float, kMaxFftSize> workRealL_{};
    std::array<float, kMaxFftSize> workImagL_{};
    std::array<float, kMaxFftSize> workRealR_{};
    std::array<float, kMaxFftSize> workImagR_{};
    int ringWritePos_ = 0;
    int hopCounter_ = 0;
};
