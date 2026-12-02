#pragma once

#include "DspModule.h"
#include <array>
#include <atomic>
#include <algorithm>
#include <cmath>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

constexpr int ADP_NUM_BANDS = 32;
constexpr int ADP_PRESET_COUNT = 11;
constexpr int ADP_CALIBRATION_COUNT = 6;

enum class AdpPreset {
    AUTO_DETECT = 0,
    JM1_META = 1,
    HARMAN_TARGET = 2,
    FLAT_STUDIO = 3,
    EDM_CLUB = 4,
    TRAP_808 = 5,
    UKG_LOFI = 6,
    JAZZ_ACOUSTIC = 7,
    ROCK_METAL = 8,
    CUSTOM_MANUAL = 9,
    REFERENCE_TRACK = 10
};

enum class AdpStereoMode {
    CLASSIC_MS = 0,
    PSYCHO_HAAS_AIR = 1,
    DYNAMIC_SPECTRAL_SPREAD = 2,
    CENTER_LOCK_VELVET = 3
};

enum class AdpStereoSpreadProfile {
    FULL_BAND = 0,
    BASS_SAFE_160HZ = 1,
    HIGH_AIR_1800HZ = 2
};

struct AdpProfile {
    AdpPreset id;
    const char* name;
    float targetDb[ADP_NUM_BANDS];
    float subRatio;
    float crestDb;
    float highRatio;
};

struct AdpBiquadState {
    float z1 = 0.0f;
    float z2 = 0.0f;
};

struct AdpBiquadCoeffs {
    float nb0 = 0.0f;
    float na1 = 0.0f;
    float na2 = 0.0f;
};

struct AdpPeakingCoeffs {
    float b0 = 1.0f;
    float b1 = 0.0f;
    float b2 = 0.0f;
    float a1 = 0.0f;
    float a2 = 0.0f;
    bool active = false;
};

struct AdpFullBiquad {
    float b0 = 1.0f;
    float b1 = 0.0f;
    float b2 = 0.0f;
    float a1 = 0.0f;
    float a2 = 0.0f;
};

/**
 * ADP Adaptive EQ X (Module ID: 24)
 *
 * Deterministic, zero-allocation 32-band adaptive spectral equalizer optimized
 * for mobile ARM real-time audio threads:
 * - Precomputed 1/3-octave TDF-II detector bank + serial minimum-phase peaking EQ bank.
 * - Full reference track tonal target extraction (MP3/WAV/M4A/FLAC) into Preset 10 (REFERENCE_TRACK).
 * - Psychoacoustic Stereo Lab: Classic M/S, Psycho Haas/Air, Dynamic Spectral Spread, Center-Lock Velvet.
 * - Frequency-selective Side spread profiles (Full Band, Bass-Safe >160Hz, High Air >1.8kHz).
 * - Real-time Phase Correlation Meter & Mono Compatibility Guard.
 * - Reference headphone/monitor calibration compensation & zero-overshoot brickwall limiter.
 */
class AdaptiveEqModule : public DspModule {
public:
    AdaptiveEqModule();
    ~AdaptiveEqModule() override = default;

    void setSampleRate(int sampleRate) override;
    void reset() override;
    void process(float* buffer, int numFrames) override;

    void setPreset(int presetId);
    int getPreset() const { return activePreset_.load(std::memory_order_relaxed); }

    void setParams(float recover, float tame, float bias, float brighten, float hpfFreq, float lpfFreq);
    void setExtendedParams(
        bool msEnabled,
        float sideWidth,
        float sideTameFactor,
        int calibrationId,
        float calibrationMix,
        bool limiterEnabled,
        float ceilingDb,
        float limiterReleaseMs
    );
    void setStereoLabParams(int stereoMode, int spreadProfile, bool monoCompatEnabled);

    void setManualBandBrush(int centerBand, float deltaDb);
    void setManualOffsets(const float* offsets32);
    void resetManualOffsets();

    bool analyzeReferencePcm(const float* monoSamples, int numFrames, int sampleRate);
    void setReferenceCurve(const float* targetDb32);
    void getReferenceCurve(float* outTargetDb32) const;
    bool hasReferenceCurve() const { return hasReferenceCurve_.load(std::memory_order_relaxed); }

    void getVisualizerState(
        float* outTargetDb,
        float* outDynamicGainDb,
        float* outInputDb,
        int* outDetectedPreset = nullptr
    ) const;

    void getStereoTelemetry(
        float& outCorrelation,
        float& outEffectiveWidth,
        float& outMonoGuardAmount
    ) const;

    void getManualOffsets(float* outOffsets32) const;
    float getLimiterGrDb() const { return visLimiterGrDb_.load(std::memory_order_relaxed); }

private:
    static inline float dbToLin(float db) {
        return std::pow(10.0f, db * 0.05f);
    }

    static inline float linToDb(float lin) {
        return 20.0f * std::log10(std::max(lin, 1e-7f));
    }

    static inline float clampf(float v, float lo, float hi) {
        return std::max(lo, std::min(v, hi));
    }

    void initProfiles();
    void initFrequenciesAndCoeffs();
    void refreshTargetSnapshot();
    void updatePeakingCoeffs(int bandIndex, float gainDb, AdpPeakingCoeffs& outCoeffs) const;
    void updateControlBlock(
        int presetId,
        float recover,
        float tame,
        float bias,
        float brighten,
        float hpfFreq,
        float lpfFreq,
        bool msEnabled,
        float sideWidth,
        float sideTameFactor,
        int stereoMode,
        int spreadProfile,
        int calibrationId,
        float calibrationMix,
        float dtSec
    );

    std::array<AdpProfile, ADP_PRESET_COUNT> profiles_{};
    float calibrationProfiles_[ADP_CALIBRATION_COUNT][ADP_NUM_BANDS]{};

    // Atomic parameters written from UI/JNI thread, read lock-free in audio thread
    std::atomic<int> activePreset_{static_cast<int>(AdpPreset::AUTO_DETECT)};
    std::atomic<float> recover_{0.55f};          // 0.0 .. 1.0
    std::atomic<float> tame_{0.55f};             // 0.0 .. 1.0
    std::atomic<float> bias_{0.0f};              // -1.0 .. +1.0
    std::atomic<float> brighten_{0.0f};          // -1.0 .. +1.0
    std::atomic<float> hpfFreq_{20.0f};          // 20 Hz .. 10000 Hz
    std::atomic<float> lpfFreq_{20000.0f};       // 200 Hz .. 20000 Hz

    // Mid/Side + Psychoacoustic Stereo Lab + Calibration + Brickwall Limiter atomics
    std::atomic<bool> msEnabled_{true};
    std::atomic<float> sideWidth_{1.0f};         // 0.0 .. 2.0
    std::atomic<float> sideTameFactor_{0.6f};    // 0.0 .. 1.0
    std::atomic<int> stereoMode_{0};             // 0..3 (AdpStereoMode)
    std::atomic<int> stereoSpreadProfile_{0};    // 0..2 (AdpStereoSpreadProfile)
    std::atomic<bool> monoCompatEnabled_{false}; // Phase correlation guard
    std::atomic<int> calibrationId_{0};          // 0 .. ADP_CALIBRATION_COUNT - 1
    std::atomic<float> calibrationMix_{1.0f};    // 0.0 .. 1.0
    std::atomic<bool> limiterEnabled_{true};
    std::atomic<float> ceilingDb_{-0.3f};        // -6.0 .. 0.0 dBFS
    std::atomic<float> limiterReleaseMs_{60.0f}; // 10.0 .. 300.0 ms

    std::array<std::atomic<float>, ADP_NUM_BANDS> manualOffsetsDb_{};
    std::array<std::atomic<float>, ADP_NUM_BANDS> referenceTargetDb_{};
    std::atomic<bool> hasReferenceCurve_{false};

    // Telemetry snapshots read by UI thread (lock-free)
    std::array<std::atomic<float>, ADP_NUM_BANDS> visTargetDb_{};
    std::array<std::atomic<float>, ADP_NUM_BANDS> visDynamicGainDb_{};
    std::array<std::atomic<float>, ADP_NUM_BANDS> visInputDb_{};
    std::atomic<int> visDetectedPreset_{static_cast<int>(AdpPreset::JM1_META)};
    std::atomic<float> visLimiterGrDb_{0.0f};
    std::atomic<float> visCorrelation_{1.0f};
    std::atomic<float> visEffectiveWidth_{1.0f};
    std::atomic<float> visMonoGuardAmount_{0.0f};

    // Audio-thread only DSP state (zero heap allocation)
    float sampleRateF_ = 48000.0f;
    float bandFreqs_[ADP_NUM_BANDS]{};
    float sinW_[ADP_NUM_BANDS]{};
    float cosW_[ADP_NUM_BANDS]{};
    float alphaPeak_[ADP_NUM_BANDS]{};
    AdpBiquadCoeffs envCoeffs_[ADP_NUM_BANDS]{};

    AdpBiquadState envBpL_[ADP_NUM_BANDS]{};
    AdpBiquadState envBpR_[ADP_NUM_BANDS]{};
    AdpBiquadState eqMidState_[ADP_NUM_BANDS]{};
    AdpBiquadState eqSideState_[ADP_NUM_BANDS]{};
    AdpPeakingCoeffs midPeakCoeffs_[ADP_NUM_BANDS]{};
    AdpPeakingCoeffs sidePeakCoeffs_[ADP_NUM_BANDS]{};
    float lastMidCoeffGainDb_[ADP_NUM_BANDS]{};
    float lastSideCoeffGainDb_[ADP_NUM_BANDS]{};

    // Psychoacoustic Side filters (All-pass decorrelation + Bass-Safe HPF + High-Air Shelf)
    AdpFullBiquad sideHpf160Coeffs_{};
    AdpFullBiquad sideHpf1800Coeffs_{};
    AdpBiquadState sideHpfState_{};
    AdpBiquadState sideAirState_{};
    float sideAp1Coeff_ = 0.45f;
    float sideAp2Coeff_ = -0.35f;
    float sideAp1Z_ = 0.0f;
    float sideAp2Z_ = 0.0f;

    float envL_[ADP_NUM_BANDS]{};
    float envR_[ADP_NUM_BANDS]{};
    float currentTargetDb_[ADP_NUM_BANDS]{};
    float autoTargetDb_[ADP_NUM_BANDS]{};
    float smoothedGainsDb_[ADP_NUM_BANDS]{};
    float smoothedGainsSideDb_[ADP_NUM_BANDS]{};
    float inputBandDb_[ADP_NUM_BANDS]{};
    float inputSideBandDb_[ADP_NUM_BANDS]{};

    float broadbandRms_ = 0.001f;
    float broadbandPeak_ = 0.001f;
    float smoothSubRatio_ = 0.30f;
    float smoothHighRatio_ = 0.25f;
    float smoothCrestDb_ = 10.0f;
    float dynamicSideMacroScale_ = 1.0f;
    float limiterGainEnv_ = 1.0f;

    // Phase correlation & mono guard state
    float corrProd_ = 0.0f;
    float corrL2_ = 1e-6f;
    float corrR2_ = 1e-6f;
    float smoothCorr_ = 1.0f;
    float monoGuardScale_ = 1.0f;

    bool prevMsEnabled_ = true;
    int prevStereoMode_ = 0;
    int controlSampleCounter_ = 0;
};
