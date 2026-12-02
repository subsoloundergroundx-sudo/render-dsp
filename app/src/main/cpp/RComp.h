#pragma once
#include "DspModule.h"
#include <vector>
#include <array>
#include <atomic>
#include <cmath>
#include <algorithm>

enum class TimeFreqMode : int {
    UNIFORM_FOURIER = 0,               // Standard linear-phase FFT analysis (equal time-freq resolution)
    MULTIRESOLUTION_WAVELET = 1,       // Continuous Wavelet / Dual-Quad Incomplete (variable tiling)
    PSEUDO_MULTI_SUBBAND_QUAD = 2,     // Subband Quad Decomposition (linear-phase flat response)
    PSEUDO_MULTI_TIME_DOMAIN = 3       // Zero Latency Time-Domain (ultra-fast monitoring)
};

enum class GranularityMode : int {
    SMOOTH = 0,     // Musical smooth RMS averaging
    STANDARD = 1,   // Balanced Peak/RMS hybrid
    AGGRESSIVE = 2, // Fast transient punch preservation
    EXTREME = 3     // Micro-transient granular sample-level clamp
};

enum class BandTextureType : int {
    GRANULAR = 0,            // Micro-transient ring-tap density + dynamic harmonic grit
    WARM_TAPE_GRANULAR = 1,  // Magnetic tape hysteresis + HF damping + warm 2nd harmonic + micro-grain taps
    TUBO_VALVULA = 2,        // Asymmetric triode vacuum valve curve + dynamic sag + DC blocker
    TAPE = 3,                // Analog magnetic tape hysteresis + soft saturation + HF smoothing
    CRUNCH = 4,              // Mid-focused pre-emphasis + diode harmonic bite
    WAVEFOLD = 5,            // Controlled smooth harmonic wavefolder
    WARM = 6,                // Fat even-order harmonic warmth + low-mid body
    FUZZ = 7                 // High-gain asymmetric fuzz shaping with dynamic envelope bias
};

struct ProCompNode {
    float freq = 1000.0f;       // Center frequency (Hz)
    float gainDb = 0.0f;        // Threshold / Gain offset (dB)
    float q = 1.0f;             // Bandwidth / Q factor
    float ratioMult = 1.0f;     // Band ratio multiplier
    float granularity = 0.0f;   // Band texture / granularity amount (0 = off by default)
    int textureType = 0;        // BandTextureType index (0..7)
    bool active = true;
};

class RComp : public DspModule {
public:
    // Multi-Resolution Subband Filterbank States (for modes 0, 1, 2, 3)
    struct BiquadState {
        float x1 = 0.0f, x2 = 0.0f, y1 = 0.0f, y2 = 0.0f;
        float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f, a1 = 0.0f, a2 = 0.0f;
        void process(float in, float& out) {
            out = b0 * in + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
            x2 = x1; x1 = in;
            y2 = y1; y1 = out;
        }
        void reset() { x1 = x2 = y1 = y2 = 0.0f; }
    };

    struct BandFilterBank {
        static constexpr int kGrainRingSize = 64;
        BiquadState lowL, lowR;
        BiquadState midLowL, midLowR;
        BiquadState midHighL, midHighR;
        BiquadState highL, highR;
        std::array<float, 4> slowEnv{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> fastEnv{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<std::array<float, kGrainRingSize>, 4> grainRingL{};
        std::array<std::array<float, kGrainRingSize>, 4> grainRingR{};
        std::array<int, 4> grainWriteIdx{ 0, 0, 0, 0 };
        std::array<float, 4> tapeHystL{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> tapeHystR{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> tapeLpL{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> tapeLpR{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> dcInL{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> dcOutL{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> dcInR{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> dcOutR{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> crunchLpL{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> crunchLpR{ 0.0f, 0.0f, 0.0f, 0.0f };
        std::array<float, 4> grainPhase{ 0.0f, 0.0f, 0.0f, 0.0f };
    };

    RComp();
    ~RComp() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;

    // Core Dynamic Range Compression
    void setThreshold(float threshDb);
    void setRatio(float ratio);
    void setAttack(float attackMs);
    void setRelease(float releaseMs);
    void setKnee(float kneeDb);
    void setMakeupGain(float gainDb);
    void setAutoMakeup(bool enabled);
    void setMix(float mix);
    void setStereoLink(float link);
    void setSidechainHpf(float freqHz);

    // Granularity & Lookahead
    void setGranularityMode(int mode);
    void setGranularity(float granularity);
    void setLookahead(float lookaheadMs, bool enabled);

    // Time-Frequency Transformation Mode
    void setTimeFreqMode(int mode);

    // Node & Band Shaping
    void setNodeParams(int index, float freq, float gainDb, float q, float ratioMult, float granularity, bool active);
    void setNodeTextureType(int index, int textureType);
    ProCompNode getNodeParams(int index) const;

    // Telemetry & Visualizer Feedback
    float getGainReductionDb() const;
    float getInputLevelDb() const;
    float getOutputLevelDb() const;
    float getSidechainTriggerDb() const;
    float getSidechainPeakDb() const;
    float getSidechainIntensity() const;
    void getTelemetry(float* outData) const; // [grDb, inDb, outDb, scTrigDb, lookaheadMs, mode, b0gr, b1gr, b2gr, b3gr, scPeakDb, scIntensity]
    void getTransferCurve(float* outCurve, int numPoints) const;
    void getSpectrum(float* outSpectrum, int numBins) const;

private:
    // Core Parameters (Neutral 0-effect defaults until user adjusts controls)
    float thresholdDb_ = 0.0f;
    float ratio_ = 1.0f;
    float attackMs_ = 5.0f;
    float releaseMs_ = 80.0f;
    float kneeDb_ = 0.0f;
    float makeupGainDb_ = 0.0f;
    bool autoMakeup_ = false;
    float mix_ = 1.0f;                  // 1.0 = 100% Wet
    float stereoLink_ = 1.0f;           // 1.0 = 100% Linked
    float sidechainHpfFreq_ = 30.0f;

    // Granularity & Lookahead
    GranularityMode granularityMode_ = GranularityMode::STANDARD;
    float granularity_ = 0.0f;
    float lookaheadMs_ = 0.0f;
    bool lookaheadEnabled_ = false;

    // Time-Frequency Mode
    TimeFreqMode timeFreqMode_ = TimeFreqMode::MULTIRESOLUTION_WAVELET;

    // Interactive Nodes (4 Bands: Low, Low-Mid, High-Mid, High)
    std::array<ProCompNode, 4> nodes_;

    // Internal Envelope & Gain Reduction States
    float envL_ = 0.0f;
    float rmsAccum_ = 0.0f;
    float attackCoef_ = 0.0f;
    float releaseCoef_ = 0.0f;
    float bandSlowAtkCoef_ = 0.0f;
    float bandSlowRelCoef_ = 0.0f;
    float bandFastAtkCoef_ = 0.0f;
    float bandFastRelCoef_ = 0.0f;
    float scHpfPrevInL_ = 0.0f;
    float scHpfPrevInR_ = 0.0f;
    float scHpfOutL_ = 0.0f;
    float scHpfOutR_ = 0.0f;
    float scHpfCoef_ = 0.0f;
    float dcBlockCoef_ = 0.995f;
    float tapeLpCoef_ = 0.35f;
    float crunchLpCoef_ = 0.22f;

    // Telemetry States (Atomic or thread-safe readouts)
    std::atomic<float> gainReductionDb_{0.0f};
    std::atomic<float> inputLevelDb_{-100.0f};
    std::atomic<float> outputLevelDb_{-100.0f};
    std::atomic<float> sidechainTriggerDb_{-100.0f};
    std::atomic<float> sidechainPeakDb_{-100.0f};
    std::atomic<float> sidechainIntensity_{0.0f};
    std::array<std::atomic<float>, 4> bandGrDb_;

    // Lookahead Circular Ring Buffer
    std::vector<float> lookaheadBufferL_;
    std::vector<float> lookaheadBufferR_;
    size_t lookaheadCapacity_ = 2048;
    size_t lookaheadWriteIndex_ = 0;
    size_t lookaheadDelaySamples_ = 0;

    BandFilterBank bandFilters_;
    std::vector<float> fftBufferL_;
    std::vector<float> fftBufferR_;
    std::vector<float> spectrumMagnitudes_;

    void updateCoefficients();
    void updateFilterbankCoefficients();
    float computeStaticCharacteristic(float inDb, float bandThresh, float bandRatio, float bandKnee) const;
    float processDetector(float inL, float inR, float& envState);
    void processBandTexture(int bandIdx, float& sampleL, float& sampleR, float amount, float granModeScale, int textureType);
};
