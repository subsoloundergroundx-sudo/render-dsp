#pragma once

#include "DspModule.h"
#include <array>
#include <atomic>
#include <cstdint>

namespace puncher {

enum class CurveType : int32_t {
    FLAT = 0,
    EXPONENTIAL = 1,
    S_CURVE = 2,
    LOGARITHMIC = 3
};

enum class MultibandFilterMode : int32_t {
    FULL = 0,
    KICK_ONLY = 1,
    SNARE_ONLY = 2
};

/**
 * PuncherOneDSP
 * Motor de modelagem de transientes de 4 bandas com latência zero,
 * crossover Linkwitz-Riley 4ª ordem alinhado em fase (soma plana 0 dB em Punch=0),
 * smoothing por amostra em Punch/Bias/Clipper, DC-blocker pré-clipper
 * e saturação assimétrica com telemetria lock-free.
 */
class PuncherOneDSP {
public:
    using CurveType = puncher::CurveType;

    static constexpr int kNumBands = 4;
    static constexpr int kMaxChannels = 2;

    PuncherOneDSP() noexcept;
    ~PuncherOneDSP() = default;

    PuncherOneDSP(const PuncherOneDSP&) = delete;
    PuncherOneDSP& operator=(const PuncherOneDSP&) = delete;

    void prepare(double sampleRate, int32_t maxBlockSize = 0) noexcept;
    void reset() noexcept;

    void setPunch(float punchNormalized) noexcept;       // 0.0f .. 2.0f
    void setBias(float bias) noexcept;                   // -1.0f .. +1.0f
    void setCurveType(CurveType curve) noexcept;
    void setClipperEnabled(bool enabled) noexcept;
    void setFilterMode(MultibandFilterMode mode) noexcept;
    void setFilterIsolate(bool isolate) noexcept;
    void setBypass(bool bypassed) noexcept;

    void getTransientActivity(float& outLow, float& outHigh) const noexcept;
    void getTelemetry(float& outLow, float& outHigh, float& outClipperGr) const noexcept;

    void processBlock(float* const* channelData, int32_t numChannels, int32_t numSamples) noexcept;
    void processBlockInterleaved(float* interleavedData, int32_t numChannels, int32_t numFrames) noexcept;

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

    struct CrossoverStage {
        BiquadState lp[2]{};
        BiquadState hp[2]{};
    };

    struct ChannelCrossoverState {
        CrossoverStage split800{};
        CrossoverStage split120{};
        CrossoverStage split5000{};
        BiquadState ap120{};
        BiquadState ap5000{};
        float preDcPrevIn = 0.0f;
        float preDcPrevOut = 0.0f;
        float postDcPrevIn = 0.0f;
        float postDcPrevOut = 0.0f;
    };

    struct BandEnvelopeState {
        float fastEnv = 0.0f;
        float slowEnv = 0.0f;
    };

    struct EnvelopeCoeffs {
        float fastAttack = 0.0f;
        float fastRelease = 0.0f;
        float slowAttack = 0.0f;
        float slowRelease = 0.0f;
    };

    static inline float flushDenormal(float v) noexcept;
    static inline float processBiquad(float x, const BiquadCoeffs& c, BiquadState& s) noexcept;
    static inline float shapeTransient(float t, CurveType curve) noexcept;
    static inline float softClipAsymmetric(float x) noexcept;

    static void makeButterworthLPF(double freq, double sampleRate, BiquadCoeffs& out) noexcept;
    static void makeButterworthHPF(double freq, double sampleRate, BiquadCoeffs& out) noexcept;
    static void makeButterworthAPF(double freq, double sampleRate, BiquadCoeffs& out) noexcept;

    inline void splitFourBands(
        float sample,
        ChannelCrossoverState& state,
        std::array<float, kNumBands>& outBands
    ) const noexcept;

    inline void publishTelemetry(
        float blockLowPeak,
        float blockHighPeak,
        float blockClipGrPeak,
        int32_t numFrames
    ) noexcept;

    std::atomic<float> punchParam_{0.5f};
    std::atomic<float> biasParam_{0.0f};
    std::atomic<int32_t> curveParam_{static_cast<int32_t>(CurveType::S_CURVE)};
    std::atomic<bool> clipperEnabledParam_{true};
    std::atomic<int32_t> filterModeParam_{static_cast<int32_t>(MultibandFilterMode::FULL)};
    std::atomic<bool> filterIsolateParam_{true};
    std::atomic<bool> bypassParam_{false};

    std::atomic<float> lowTransientActivity_{0.0f};
    std::atomic<float> highTransientActivity_{0.0f};
    std::atomic<float> clipperGrActivity_{0.0f};

    double sampleRate_ = 48000.0;
    float paramSmoothCoeff_ = 0.995f;
    float smoothedPunch_ = 0.5f;
    float smoothedBias_ = 0.0f;
    float smoothedClipperMix_ = 1.0f;
    std::array<float, kNumBands> smoothedBandDryGain_{1.0f, 1.0f, 1.0f, 1.0f};
    std::array<float, kNumBands> smoothedBandPunchGain_{1.0f, 1.0f, 1.0f, 1.0f};
    float dcBlockerCoeff_ = 0.9985f;

    float uiLowHold_ = 0.0f;
    float uiHighHold_ = 0.0f;
    float uiClipGrHold_ = 0.0f;

    BiquadCoeffs lp120_{}, hp120_{}, ap120_{};
    BiquadCoeffs lp800_{}, hp800_{};
    BiquadCoeffs lp5000_{}, hp5000_{}, ap5000_{};
    EnvelopeCoeffs envCoeffs_{};

    std::array<ChannelCrossoverState, kMaxChannels> channelStates_{};
    std::array<BandEnvelopeState, kNumBands> bandEnvelopes_{};
};

/**
 * Adaptador DspModule para integração direta no DspChain / RenderDSP Pro (Module ID: 25)
 */
class PuncherOneModule final : public DspModule {
public:
    PuncherOneModule() {
        dsp_.prepare(48000.0, 512);
    }

    ~PuncherOneModule() override = default;

    void process(float* buffer, int numFrames) override {
        if (bypass_) {
            dsp_.setBypass(true);
            dsp_.processBlockInterleaved(buffer, 2, numFrames);
            return;
        }
        dsp_.setBypass(false);
        dsp_.processBlockInterleaved(buffer, 2, numFrames);
    }

    void setSampleRate(int sampleRate) override {
        sampleRate_ = sampleRate;
        dsp_.prepare(static_cast<double>(sampleRate), 1024);
    }

    void reset() override {
        dsp_.reset();
    }

    void setBypass(bool bypass) override {
        bypass_ = bypass;
        dsp_.setBypass(bypass);
    }

    PuncherOneDSP& engine() noexcept { return dsp_; }
    const PuncherOneDSP& engine() const noexcept { return dsp_; }

private:
    PuncherOneDSP dsp_;
};

} // namespace puncher
