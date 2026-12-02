#pragma once

#include "DspModule.h"
#include <atomic>
#include <cmath>
#include <algorithm>

/**
 * MODULE: TryCompress
 * 
 * Vintage Tube Compressor & Mastering Saturator
 * Features:
 * - 4 Program Voicings: A (All-Round), B (Slow Punch), C (Fast Smash), RADIO (Broadcast)
 * - 80Hz Sidechain HPF on detector
 * - Dual PEAK and RMS detection modes
 * - Soft-knee gain computer with dynamic auto-makeup gain
 * - Program-dependent Auto-Recovery sustain follower or manual recovery (20..1500 ms)
 * - Asymmetric valve / vacuum tube non-linear saturation
 * - Radio broadcast voicing filters (100Hz HPF + 10kHz LPF)
 * - Parallel dry/wet mix & output gain trim (-12..+12 dB)
 * - Denormal, inf, and NaN zero-protection
 * - Real-time Lock-Free 300ms RMS analog VU & Gain Reduction telemetry
 */
class TryCompressModule : public DspModule {
public:
    enum DetectorMode {
        DETECTOR_PEAK = 0,
        DETECTOR_RMS = 1
    };

    enum VoicingMode {
        VOICING_A = 0,
        VOICING_B = 1,
        VOICING_C = 2,
        VOICING_RADIO = 3
    };

    struct VoicingParams {
        float attack;   // ms
        float knee;     // dB
        float maxRatio;
        float drive;
        bool hasTimbre; // true for RADIO (100Hz HPF, 10kHz LPF)
    };

    struct TelemetryData {
        float vuDb = -60.0f;
        float grDb = 0.0f;
    };

    TryCompressModule();
    ~TryCompressModule() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Parameter Setters
    void setGr(float gr);
    void setRecovery(float recoveryMs);
    void setRecAuto(bool recAuto);
    void setMix(float mix);
    void setOutDb(float outDb);
    void setDetector(int detector);
    void setVoicing(int voicing);
    void setAllParams(float gr, float recoveryMs, bool recAuto, float mix, float outDb, int detector, int voicing);

    // Telemetry Getter
    void getTelemetry(TelemetryData& outTelem) const;

private:
    class BiquadFilter {
    public:
        void reset() {
            z1_ = 0.0f;
            z2_ = 0.0f;
        }

        void setHighpass(float freq, float sampleRate, float Q = 0.7071f) {
            float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
            float cosw0 = std::cos(w0);
            float alpha = std::sin(w0) / (2.0f * Q);
            float a0 = 1.0f + alpha;
            b0_ = ((1.0f + cosw0) * 0.5f) / a0;
            b1_ = (-(1.0f + cosw0)) / a0;
            b2_ = ((1.0f + cosw0) * 0.5f) / a0;
            a1_ = (-2.0f * cosw0) / a0;
            a2_ = (1.0f - alpha) / a0;
        }

        void setLowpass(float freq, float sampleRate, float Q = 0.7071f) {
            float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
            float cosw0 = std::cos(w0);
            float alpha = std::sin(w0) / (2.0f * Q);
            float a0 = 1.0f + alpha;
            b0_ = ((1.0f - cosw0) * 0.5f) / a0;
            b1_ = (1.0f - cosw0) / a0;
            b2_ = ((1.0f - cosw0) * 0.5f) / a0;
            a1_ = (-2.0f * cosw0) / a0;
            a2_ = (1.0f - alpha) / a0;
        }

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

    static inline float calcCoef(float timeMs, float sampleRate) {
        if (timeMs <= 0.001f) return 1.0f;
        float tauSec = timeMs * 0.001f;
        return 1.0f - std::exp(-1.0f / (sampleRate * tauSec + 1e-9f));
    }

    static inline float protectAudio(float y) {
        if (std::isnan(y) || std::isinf(y)) return 0.0f;
        if (std::abs(y) < 1e-15f) return 0.0f;
        return std::clamp(y, -3.0f, 3.0f);
    }

    void updateCoefficients();

    // Target parameters (atomic for thread safety)
    std::atomic<float> targetGr_{0.5f};            // 0..1
    std::atomic<float> targetRecovery_{250.0f};     // 20..1500 ms
    std::atomic<bool> targetRecAuto_{false};
    std::atomic<float> targetMix_{1.0f};           // 0..1
    std::atomic<float> targetOutDb_{0.0f};         // -12..+12 dB
    std::atomic<int> targetDetector_{0};           // PEAK=0, RMS=1
    std::atomic<int> targetVoicing_{0};            // 0=A, 1=B, 2=C, 3=RADIO

    // Smoothed parameters
    float smoothGr_ = 0.5f;
    float smoothRecovery_ = 250.0f;
    float smoothMix_ = 1.0f;
    float smoothOutDb_ = 0.0f;

    // DSP State Variables
    float grState_ = 0.0f;
    float rmsState_ = 0.0f;
    float vuState_ = 0.0f;
    float sustain_ = 0.0f;

    // Filters (stereo pairs)
    BiquadFilter sidechainHpfL_;
    BiquadFilter sidechainHpfR_;
    BiquadFilter timbreHpL_;
    BiquadFilter timbreHpR_;
    BiquadFilter timbreLpL_;
    BiquadFilter timbreLpR_;

    // Precomputed coefficients
    float coefRms20ms_ = 0.0f;
    float coefSustain2000ms_ = 0.0f;
    float coefVu300ms_ = 0.0f;
    float coefParamSmooth15ms_ = 0.0f;

    // Real-time telemetry (lock-free)
    std::atomic<float> telemetryVuDb_{-60.0f};
    std::atomic<float> telemetryGrDb_{0.0f};
};
