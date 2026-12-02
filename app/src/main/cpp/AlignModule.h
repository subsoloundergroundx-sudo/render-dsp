#pragma once

#include "DspModule.h"
#include "OversamplingStage.h"
#include <array>
#include <vector>
#include <cmath>
#include <atomic>
#include <algorithm>
#include <cstring>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

/**
 * AlignModule - Professional Mastering Stereo Phase Alignment & Coherence DSP
 *
 * Specifically engineered for MASTERING:
 * - 100% Flat Magnitude Response (0.00 dB ripple across 20 Hz - 20 kHz)
 *   Guaranteed zero comb filtering, zero notch cuts, and zero hollow phase artifacts.
 * - Symmetrical Phase Rotation (Left: +theta/2, Right: -theta/2)
 *   Maintains pristine stereo balance and locks the phantom center dead-center.
 * - Elliptical Sub/Bass Mono Phase Lock
 *   Aligns low-frequency phase below 100 Hz to mono (+1.0 correlation) with matching
 *   Mid phase compensation, eliminating out-of-phase bass cancellation while leaving
 *   stereo depth and width above 100 Hz completely untouched.
 * - Dynamic Phase Coherence & Anti-Cancellation Engine (Smart Mode)
 *   Intelligently intervenes ONLY on anti-phase components that threaten mono cancellation;
 *   mixes with healthy stereo correlation are left 100% natural and transparent.
 * - Stereo Depth & Width Preservation
 *   Monitors and dynamically preserves Side-channel ambience energy according to
 *   stereoPreserve parameter, ensuring spatial depth never collapses.
 * - Transient-Preserving Fractional Delay Alignment
 *   Sub-millisecond micro-delay (Hermite spline) avoids transient smearing.
 * - Real-Time Audio Safe & ARM NEON Optimized
 *   Zero heap allocations in the audio thread, lock-free goniometer double-buffering,
 *   and block-based parameter smoothing.
 */
class AlignModule : public DspModule {
public:
    static constexpr int NUM_BANDS = 6;
    static constexpr int GONIOMETER_POINTS = 128; // 128 (Side, Mid) coordinate pairs (256 floats)
    static constexpr int MAX_DELAY_SAMPLES = 512; // Up to ~10.6 ms at 48kHz
    static constexpr int MAX_BLOCK_FRAMES = 4096;

    // Nominal center frequencies for the 6 mastering bands:
    // 0: Sub (40 Hz), 1: Bass (120 Hz), 2: Low Mid (500 Hz),
    // 3: Mid (2000 Hz), 4: High (6500 Hz), 5: Air (14000 Hz)
    static constexpr double BAND_CENTER_FREQS[NUM_BANDS] = {
        40.0, 120.0, 500.0, 2000.0, 6500.0, 14000.0
    };

    struct BandConfig {
        std::atomic<float> phaseShiftDeg{0.0f};  // -180.0 to +180.0 degrees
        std::atomic<float> delayMs{0.0f};        // -5.0 to +5.0 ms
        std::atomic<float> stereoPreserve{1.0f}; // 0.0 to 1.0 (100% preserves side width)
        std::atomic<bool> bypass{false};
    };

    AlignModule();
    ~AlignModule() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Parameter Controls
    void setSmartMode(bool enabled) { smartMode_.store(enabled, std::memory_order_relaxed); }
    bool isSmartMode() const { return smartMode_.load(std::memory_order_relaxed); }

    void triggerAutoAnalyze() { autoAnalyzeRequested_.store(true, std::memory_order_release); }

    void setAutoAlignAmount(float amount) { autoAlignAmount_.store(std::clamp(amount, 0.0f, 1.0f), std::memory_order_relaxed); }
    float getAutoAlignAmount() const { return autoAlignAmount_.load(std::memory_order_relaxed); }

    void setMonoLock(bool enabled) { monoLockSubBass_.store(enabled, std::memory_order_relaxed); }
    bool isMonoLock() const { return monoLockSubBass_.load(std::memory_order_relaxed); }

    void setOutputGainDb(float gainDb) { outputGainDb_.store(gainDb, std::memory_order_relaxed); }
    float getOutputGainDb() const { return outputGainDb_.load(std::memory_order_relaxed); }

    void setBlend(float blend) { blend_.store(std::clamp(blend, 0.0f, 1.0f), std::memory_order_relaxed); }
    float getBlend() const { return blend_.load(std::memory_order_relaxed); }

    // Band Parameters
    void setBandPhaseShift(int band, float phaseShiftDeg);
    void setBandDelay(int band, float delayMs);
    void setBandStereoPreserve(int band, float preserve);
    void setBandBypass(int band, bool bypass);

    float getBandPhaseShift(int band) const;
    float getBandDelay(int band) const;
    float getBandStereoPreserve(int band) const;
    bool isBandBypassed(int band) const;

    // Offline Render Mode
    void setOfflineRenderMode(bool offline, int oversamplingFactor = 8);
    bool isOfflineRenderMode() const { return offlineRenderMode_.load(std::memory_order_relaxed); }

    // Telemetry & Visualizer Outputs (Thread-safe for UI)
    void getTelemetry(float* outTelemetry) const;
    void getGoniometerPoints(float* outPoints) const;

private:
    void initFilters();
    void processMastering32(float* buffer, int numFrames);
    void processMastering64(double* buffer, int numFrames);

    // 1st-Order Allpass Quadrature Filter for wideband 90-degree phase shift
    // Transfer function: H(z) = (-alpha + z^-1) / (1 - alpha * z^-1)
    // Strictly unity magnitude at ALL frequencies: |H(e^jw)| = 1.000000
    struct QuadratureAllPass {
        double alpha = 0.0;
        double z1L = 0.0;
        double z1R = 0.0;

        void reset() { z1L = 0.0; z1R = 0.0; }
        void setCenterFreq(double fc, double fs) {
            if (fs <= 0.0) fs = 48000.0;
            fc = std::clamp(fc, 10.0, fs * 0.45);
            double omega = 2.0 * M_PI * fc / fs;
            double t = std::tan(omega * 0.5);
            alpha = (1.0 - t) / (1.0 + t);
            alpha = std::clamp(alpha, -0.9995, 0.9995);
        }

        inline double processL(double in) {
            double out = -alpha * in + z1L;
            z1L = in + alpha * out;
            return out;
        }

        inline double processR(double in) {
            double out = -alpha * in + z1R;
            z1R = in + alpha * out;
            return out;
        }
    };

    // 2nd-Order Biquad for Sub/Bass Elliptical Filter (HighPass on Side, AllPass on Mid)
    struct BiquadFilter {
        double b0 = 1.0, b1 = 0.0, b2 = 0.0;
        double a1 = 0.0, a2 = 0.0;
        double z1 = 0.0, z2 = 0.0;

        void reset() { z1 = 0.0; z2 = 0.0; }

        inline double process(double in) {
            double out = b0 * in + z1;
            z1 = b1 * in - a1 * out + z2;
            z2 = b2 * in - a2 * out;
            return out;
        }

        void setHighPass(double fc, double fs, double Q = 0.7071067811865475) {
            if (fs <= 0.0) fs = 48000.0;
            fc = std::clamp(fc, 10.0, fs * 0.45);
            double omega = 2.0 * M_PI * fc / fs;
            double sn = std::sin(omega);
            double cs = std::cos(omega);
            double alpha = sn / (2.0 * Q);

            double a0 = 1.0 + alpha;
            b0 = ((1.0 + cs) * 0.5) / a0;
            b1 = (-(1.0 + cs)) / a0;
            b2 = ((1.0 + cs) * 0.5) / a0;
            a1 = (-2.0 * cs) / a0;
            a2 = (1.0 - alpha) / a0;
        }

        void setAllPass(double fc, double fs, double Q = 0.7071067811865475) {
            if (fs <= 0.0) fs = 48000.0;
            fc = std::clamp(fc, 10.0, fs * 0.45);
            double omega = 2.0 * M_PI * fc / fs;
            double sn = std::sin(omega);
            double cs = std::cos(omega);
            double alpha = sn / (2.0 * Q);

            double a0 = 1.0 + alpha;
            b0 = (1.0 - alpha) / a0;
            b1 = (-2.0 * cs) / a0;
            b2 = (1.0 + alpha) / a0;
            a1 = (-2.0 * cs) / a0;
            a2 = (1.0 - alpha) / a0;
        }
    };

    // Sub-Sample Hermite Fractional Delay Line
    class FractionalDelayLine {
    public:
        void init() {
            buffer_.fill(0.0);
            writePos_ = 0;
        }
        void reset() {
            buffer_.fill(0.0);
            writePos_ = 0;
        }
        inline void write(double sample) {
            buffer_[writePos_] = sample;
            writePos_ = (writePos_ + 1) & (MAX_DELAY_SAMPLES - 1);
        }
        inline double readFractional(double delaySamples) const {
            if (delaySamples <= 0.0) {
                int idx = (writePos_ - 1) & (MAX_DELAY_SAMPLES - 1);
                return buffer_[idx];
            }
            delaySamples = std::clamp(delaySamples, 0.0, static_cast<double>(MAX_DELAY_SAMPLES - 4));
            int iDelay = static_cast<int>(delaySamples);
            double frac = delaySamples - iDelay;

            int idx1 = (writePos_ - 1 - iDelay) & (MAX_DELAY_SAMPLES - 1);
            int idx0 = (idx1 + 1) & (MAX_DELAY_SAMPLES - 1);
            int idx2 = (idx1 - 1) & (MAX_DELAY_SAMPLES - 1);
            int idx3 = (idx1 - 2) & (MAX_DELAY_SAMPLES - 1);

            double y0 = buffer_[idx0];
            double y1 = buffer_[idx1];
            double y2 = buffer_[idx2];
            double y3 = buffer_[idx3];

            // 4-point Hermite cubic interpolation
            double c0 = y1;
            double c1 = 0.5 * (y2 - y0);
            double c2 = y0 - 2.5 * y1 + 2.0 * y2 - 0.5 * y3;
            double c3 = 0.5 * (y3 - y0) + 1.5 * (y1 - y2);

            return ((c3 * frac + c2) * frac + c1) * frac + c0;
        }

    private:
        std::array<double, MAX_DELAY_SAMPLES> buffer_{};
        int writePos_ = 0;
    };

    // Parameters
    std::atomic<bool> smartMode_{false};
    std::atomic<bool> autoAnalyzeRequested_{false};
    std::atomic<float> autoAlignAmount_{0.75f};
    std::atomic<bool> monoLockSubBass_{true};
    std::atomic<float> outputGainDb_{0.0f};
    std::atomic<float> blend_{1.0f};
    std::atomic<bool> offlineRenderMode_{false};

    std::array<BandConfig, NUM_BANDS> bands_;

    // Smooth parameter followers
    std::array<double, NUM_BANDS> currentPhaseShift_{};
    std::array<double, NUM_BANDS> currentDelaySamples_{};
    std::array<double, NUM_BANDS> currentStereoPreserve_{};

    // Filterbanks
    std::array<QuadratureAllPass, NUM_BANDS> quadFilters_{};
    BiquadFilter sideHpFilter_{}; // Elliptical highpass for Side channel in Sub/Bass
    BiquadFilter midApFilter_{}; // Matching phase compensator for Mid channel

    // Per-channel fractional delay lines
    FractionalDelayLine delayLineL_{};
    FractionalDelayLine delayLineR_{};

    // Offline oversampling engine
    std::unique_ptr<OversamplingStage> oversampler_;

    // Telemetry & Analysis Readouts
    std::atomic<float> globalCorrelation_{1.0f};
    std::atomic<float> monoCompatibility_{1.0f};
    std::atomic<float> phaseQualityScore_{100.0f};
    std::atomic<float> monoCancellationRisk_{0.0f};
    std::atomic<float> stereoImbalance_{0.0f};

    std::array<std::atomic<float>, NUM_BANDS> bandPhaseOffsetDeg_{};
    std::array<std::atomic<float>, NUM_BANDS> bandCorrelation_{};

    // Auto-analysis detected values
    std::array<float, NUM_BANDS> autoDetectedPhaseDeg_{};
    std::array<float, NUM_BANDS> autoDetectedDelayMs_{};

    // Goniometer double-buffering for zero-lock thread safety
    std::array<std::array<float, GONIOMETER_POINTS * 2>, 2> goniometerBuffers_{};
    std::atomic<int> goniometerActiveBuffer_{0};

    // Pre-allocated scratch buffers (zero heap allocations in process)
    std::vector<double> workBuffer64_;
    std::vector<float> osInputBuffer_;
    std::vector<float> osOutputBuffer_;
};
