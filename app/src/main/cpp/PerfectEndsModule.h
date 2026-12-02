#pragma once

#include "DspModule.h"
#include <array>
#include <atomic>
#include <cstdint>

namespace perfectends {

enum class PerfectEndsMode : int32_t {
    SPECTRAL_DE_RING = 0,
    TAPE_VELVET = 1,
    TRANSIENT_SMOOTH = 2
};

/**
 * PerfectEndsModule (Module ID: 27)
 * Plugin de masterização dedicado estritamente à banda do hi-hat [hat_low_hz .. hat_high_hz].
 * - Crossover Linkwitz-Riley 4ª ordem alinhado em fase (Bypass_Band + Hat_Band = soma unitária exata).
 * - 3 Modos exclusivos na banda isolada:
 *   0: SPECTRAL_DE_RING (FFT Hann 256 pts WOLA 75% zero-alocação + atraso compensado na Bypass Band)
 *   1: TAPE_VELVET      (Saturação assimétrica tanh com oversampling 2x e HF damping suave)
 *   2: TRANSIENT_SMOOTH (Detector de agulha rápido preservando o wash do prato)
 * - Abertura estéreo Mid/Side restrita exclusivamente à banda isolada do hi-hat.
 * - Zero alocação dinâmica, zero locks, proteção NaN/Inf e smoothing livre de cliques.
 */
class PerfectEndsModule final : public DspModule {
public:
    static constexpr int kFftSize = 256;
    static constexpr int kHopSize = 64;
    static constexpr int kNumBins = (kFftSize / 2) + 1; // 129 bins

    PerfectEndsModule() noexcept;
    ~PerfectEndsModule() override = default;

    PerfectEndsModule(const PerfectEndsModule&) = delete;
    PerfectEndsModule& operator=(const PerfectEndsModule&) = delete;

    void setSampleRate(int sampleRate) override;
    void reset() override;
    void setBypass(bool bypass) override;
    void process(float* buffer, int numFrames) override;

    void setParams(
        int mode,
        float hatLowHz,
        float hatHighHz,
        float softness,
        float stereoWidth,
        float mix
    ) noexcept;

    void getTelemetry(
        float& outHatEnergy,
        float& outAttenuationDb,
        float& outWidthActivity
    ) const noexcept;

private:
    struct BiquadCoeffs {
        float b0 = 1.0f;
        float b1 = 0.0f;
        float b2 = 0.0f;
        float a1 = 0.0f;
        float a2 = 0.0f;
    };

    struct BiquadState {
        float z1 = 0.0f;
        float z2 = 0.0f;
    };

    struct ChannelFilterState {
        BiquadState lpLow[2]{};
        BiquadState hpLow[2]{};
        BiquadState lpHigh[2]{};
        BiquadState hpHigh[2]{};
        BiquadState apHigh{};

        // Estágios de oversampling 2x + HF damping para TAPE_VELVET
        BiquadState osUpLp[2]{};
        BiquadState osDownLp[2]{};
        float osPrevSample = 0.0f;
        float velvetHfZ = 0.0f;
        float preDcIn = 0.0f;
        float preDcOut = 0.0f;
    };

    static inline float clampf(float v, float lo, float hi) noexcept;
    static inline float sanitizeSample(float v) noexcept;
    static inline float flushDenormal(float v) noexcept;
    static inline float fastTanh(float x) noexcept;
    static inline float processBiquad(float x, const BiquadCoeffs& c, BiquadState& s) noexcept;

    static void makeButterworthLPF(double freq, double sr, BiquadCoeffs& out) noexcept;
    static void makeButterworthHPF(double freq, double sr, BiquadCoeffs& out) noexcept;
    static void makeButterworthAPF(double freq, double sr, BiquadCoeffs& out) noexcept;

    void updateCrossoverCoeffs(float lowHz, float highHz) noexcept;
    void initFftTables() noexcept;
    void radix2Fft(std::array<float, kFftSize>& real, std::array<float, kFftSize>& imag, bool inverse) const noexcept;
    void processSpectralDeRingHop(float softness, float lowHz, float highHz) noexcept;

    // Parâmetros atômicos lock-free
    std::atomic<int32_t> modeParam_{static_cast<int32_t>(PerfectEndsMode::SPECTRAL_DE_RING)};
    std::atomic<float> hatLowHzParam_{6000.0f};
    std::atomic<float> hatHighHzParam_{14000.0f};
    std::atomic<float> softnessParam_{0.45f};
    std::atomic<float> stereoWidthParam_{1.25f};
    std::atomic<float> mixParam_{1.0f};
    std::atomic<bool> bypassParam_{false};

    // Telemetria atômica lock-free
    std::atomic<float> visHatEnergy_{0.0f};
    std::atomic<float> visAttenuationDb_{0.0f};
    std::atomic<float> visWidthActivity_{0.0f};

    double sampleRateD_ = 48000.0;
    float paramSmoothAlpha_ = 0.005f;
    float envFastAttAlpha_ = 0.1f;
    float envFastRelAlpha_ = 0.01f;
    float envSlowAttAlpha_ = 0.01f;
    float envSlowRelAlpha_ = 0.001f;
    float osHalfbandAlpha_ = 0.5f;
    float dcBlockerCoeff_ = 0.9985f;
    float telemetryDecay_ = 0.999f;

    // Parâmetros suavizados na Audio Thread
    float smoothedLowHz_ = 6000.0f;
    float smoothedHighHz_ = 14000.0f;
    float smoothedSoftness_ = 0.45f;
    float smoothedWidth_ = 1.25f;
    float smoothedMix_ = 1.0f;
    float coeffLowHz_ = -1.0f;
    float coeffHighHz_ = -1.0f;
    int32_t activeMode_ = static_cast<int32_t>(PerfectEndsMode::SPECTRAL_DE_RING);
    int32_t coeffUpdateCounter_ = 0;

    BiquadCoeffs lpLow_{}, hpLow_{};
    BiquadCoeffs lpHigh_{}, hpHigh_{}, apHigh_{};
    BiquadCoeffs osHalfbandCoeffs_{}; // Butterworth LP em 0.43 * sr para 2x oversampling

    std::array<ChannelFilterState, 2> chState_{};

    // Envelopes TRANSIENT_SMOOTH (estéreo-linkado para estabilidade de imagem)
    float tsFastEnv_ = 1e-4f;
    float tsSlowEnv_ = 1e-4f;

    // Buffers fixos pré-alocados para FFT Hann Overlap-Add (SPECTRAL_DE_RING)
    std::array<float, kFftSize> hannWindow_{};
    std::array<uint16_t, kFftSize> bitRevTable_{};
    std::array<float, kFftSize / 2> twiddleCos_{};
    std::array<float, kFftSize / 2> twiddleSin_{};

    std::array<std::array<float, kFftSize>, 2> fftInRing_{};
    std::array<std::array<float, kFftSize>, 2> fftOutRing_{};
    std::array<std::array<float, kFftSize>, 2> bypassDelayRing_{};
    std::array<std::array<float, kFftSize>, 2> dryHatDelayRing_{};
    std::array<float, kFftSize> fftWorkReal_{};
    std::array<float, kFftSize> fftWorkImag_{};
    std::array<float, kNumBins> fftMagScratch_{};

    int32_t fftWritePos_ = 0;
    int32_t fftHopCounter_ = 0;
    float lastSpectralGainReduction_ = 0.0f;

    // Telemetria hold
    float uiHatHold_ = 0.0f;
    float uiAttenDbHold_ = 0.0f;
    float uiWidthHold_ = 0.0f;
};

} // namespace perfectends
