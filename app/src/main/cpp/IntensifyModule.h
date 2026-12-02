#pragma once

#include "DspModule.h"
#include <array>
#include <atomic>
#include <cstdint>

namespace intensify {

enum class SatMode : int {
    SOFT_TUBE = 0,
    WARM_TAPE = 1,
    CRISP_HARMONIC = 2
};

/**
 * Intensify_Pro_RT (Module ID: 26)
 * Processador em tempo real de densidade musical, preservação dinâmica,
 * bias espectral e saturação harmônica multi-modo:
 * - Zero alocação dinâmica, zero locks, zero exp/log/pow/tanh no loop de áudio.
 * - Bias espectral musical (200 Hz low-shelf / 2.6 kHz high-band).
 * - Separação corpo (380 Hz) vs. detalhe com transient_guard controlado por dyn_preserve.
 * - Curva de densidade via LUT pré-computada (intensity^1.15).
 * - Saturação harmônica 3 modos: 0 = Soft Tube, 1 = Warm Tape, 2 = Crisp Harmonic.
 * - Peak limiter estéreo-linkado transparente no teto ceiling_db.
 */
class IntensifyEngine_RT {
public:
    static constexpr int kMaxChannels = 2;
    static constexpr int kCurveLutSize = 65;

    IntensifyEngine_RT() noexcept;
    ~IntensifyEngine_RT() = default;

    IntensifyEngine_RT(const IntensifyEngine_RT&) = delete;
    IntensifyEngine_RT& operator=(const IntensifyEngine_RT&) = delete;

    void prepare(float sampleRate) noexcept;
    void resetStates() noexcept;

    void setParams(
        float inIntensity,
        float inBias,
        float inDetailMix,
        float inDrive,
        int inSatMode,
        float inDynPreserve,
        float inCeilingDb
    ) noexcept;

    void setParams(
        float inIntensity,
        float inBias,
        float inDetailMix,
        float inDrive,
        float inCeilingDb
    ) noexcept;

    void setBypass(bool bypassed) noexcept;

    void getTelemetry(
        float& outDensityActivity,
        float& outLowEnergy,
        float& outHighEnergy,
        float& outLimiterGrDb
    ) const noexcept;

    void processStereoInterleaved(float* buffer, int numFrames) noexcept;

    struct FrameConstants {
        float loGain = 0.0f;
        float hiGain = 0.0f;
        float detailScale = 0.0f;
        float bodyScale = 0.0f;
        float dynGuardScale = 0.0f;
        float makeup = 1.0f;
        float satAmt = 0.0f;
        float satG = 1.0f;
        float satInvNorm = 1.0f;
        float satCrispTerm = 0.0f;
        float meterLoScale = 1.6f;
        float meterHiScale = 2.2f;
        float meterSatBias = 0.0f;
        float ceilingLin = 0.9660508f;
        bool  satActive = false;
    };

private:
    // 16-byte aligned Structure-of-Arrays stereo state for zero-gather SIMD L/R loads
    struct StereoStateSOA {
        alignas(16) float zLo[kMaxChannels]      = {0.0f, 0.0f};
        alignas(16) float zHi[kMaxChannels]      = {0.0f, 0.0f};
        alignas(16) float zBody[kMaxChannels]    = {0.0f, 0.0f};
        alignas(16) float zTransLp[kMaxChannels] = {0.0f, 0.0f};
        alignas(16) float zEnvFast[kMaxChannels] = {1e-4f, 1e-4f};
        alignas(16) float zEnvSlow[kMaxChannels] = {1e-4f, 1e-4f};
        float zLimGain = 1.0f;
    };

    static float calcAlpha(float timeMsOrHz, bool isHz, float sr) noexcept;
    static inline float clampf(float v, float lo, float hi) noexcept;
    static inline float flushDenormal(float v) noexcept;
    static inline float lerpf(float a, float b, float t) noexcept;
    static inline float fastTanh(float x) noexcept;
    inline float lookupDensityCurve(float x) const noexcept;
    inline FrameConstants buildFrameConstants(int satMode) const noexcept;

    template <int Mode, bool SatActive>
    inline void process_sample(
        float* lrFrame,
        const FrameConstants& fc,
        float& blockLowPeak,
        float& blockHighPeak,
        float& blockDensityPeak,
        float& blockMinLimGain
    ) noexcept;

    template <int Mode, bool SatActive>
    void processBlockImpl(
        float* buffer,
        int numFrames,
        bool paramsSettled,
        float targetIntensity,
        float targetBias,
        float targetDetailMix,
        float targetDrive,
        float targetDynPreserve,
        float targetCeilingLin,
        const FrameConstants& staticConstants
    ) noexcept;

    // Parâmetros atômicos Lock-Free (UI/JNI -> Audio Thread)
    std::atomic<float> intensityParam_{0.35f};
    std::atomic<float> biasParam_{0.00f};
    std::atomic<float> detailMixParam_{0.65f};
    std::atomic<float> driveParam_{0.25f};
    std::atomic<int>   satModeParam_{0};
    std::atomic<float> dynPreserveParam_{0.70f};
    std::atomic<float> ceilingLinParam_{0.9660508f}; // -0.3 dBFS
    std::atomic<bool>  bypassParam_{false};

    // Telemetria atômica Lock-Free (Audio Thread -> UI Thread)
    std::atomic<float> visDensityActivity_{0.0f};
    std::atomic<float> visLowEnergy_{0.0f};
    std::atomic<float> visHighEnergy_{0.0f};
    std::atomic<float> visLimiterGrDb_{0.0f};

    // Configuração pré-calculada em prepare()
    float sampleRate_ = 48000.0f;
    float alphaLoBias_ = 0.0f;
    float alphaHiBias_ = 0.0f;
    float alphaBody_ = 0.0f;
    float alphaTrans_ = 0.0f;
    float alphaEnvFast_ = 0.0f;
    float alphaEnvSlow_ = 0.0f;
    float alphaLimRel_ = 0.0f;
    float alphaParamSmooth_ = 0.0f;
    float telemetryDecay_ = 0.95f;

    // LUT pré-calculada de pow(x, 1.15f) em prepare()
    std::array<float, kCurveLutSize> densityLut_{};

    // Parâmetros suavizados por amostra no Audio Thread
    float smoothedIntensity_ = 0.35f;
    float smoothedBias_ = 0.00f;
    float smoothedDetailMix_ = 0.65f;
    float smoothedDrive_ = 0.25f;
    float smoothedDynPreserve_ = 0.70f;
    float smoothedCeilingLin_ = 0.9660508f;

    // Estado de retenção suave da telemetria
    float uiDensityHold_ = 0.0f;
    float uiLowHold_ = 0.0f;
    float uiHighHold_ = 0.0f;
    float uiLimGrHold_ = 0.0f;

    StereoStateSOA stereoState_{};
};

/**
 * Adaptador DspModule para integração direta no DspChain / RenderDSP Pro (Module ID: 26)
 */
class IntensifyModule final : public DspModule {
public:
    IntensifyModule() {
        engine_.prepare(48000.0f);
    }

    ~IntensifyModule() override = default;

    void process(float* buffer, int numFrames) override {
        engine_.setBypass(bypass_);
        engine_.processStereoInterleaved(buffer, numFrames);
    }

    void setSampleRate(int sampleRate) override {
        sampleRate_ = sampleRate;
        engine_.prepare(static_cast<float>(sampleRate));
    }

    void reset() override {
        engine_.resetStates();
    }

    void setBypass(bool bypass) override {
        bypass_ = bypass;
        engine_.setBypass(bypass);
    }

    IntensifyEngine_RT& engine() noexcept { return engine_; }
    const IntensifyEngine_RT& engine() const noexcept { return engine_; }

private:
    IntensifyEngine_RT engine_;
};

} // namespace intensify
