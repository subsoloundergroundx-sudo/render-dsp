#pragma once
#include "DspModule.h"
#include <atomic>
#include <cstdint>

/**
 * FreeClipper (Zero-Latency Mobile Mastering Clipper)
 *
 * Processing pipeline (sample-by-sample, zero lookahead, zero oversampling, zero heap alloc):
 *  1. Input Gain
 *  2. SlewStep Limiting (delta y / delta t rate limiter before clipping)
 *  3. Erosion Clipping (xorshift32 + 1st-order HP noise modulating threshold near ceiling)
 *  4. Asymmetric Threshold (independent positive & negative ceilings)
 *  5. FreeClip Saturation Curve (preserves all 10 shapes + Softness per half-cycle)
 *  6. DPC - Detail Preserving Clipping (zero-latency HP transient reinjection)
 *  7. Final Safety Ceiling Clamp + Output Gain + Wet/Dry Mix
 */
class FreeClipper : public DspModule {
public:
    struct Params {
        float inputGainLinear  = 1.0f;
        float outputGainLinear = 1.0f;
        float threshold        = 1.0f;
        float softness         = 0.3f;
        int   shape            = 1;     // 0=Hard..9=Overdrive
        float mixLinear        = 1.0f;

        // BuzzCut-inspired zero-latency shaping
        float erosionAmount    = 0.15f; // 0.0 .. 1.0
        float slewAmount       = 0.25f; // 0.0 .. 1.0 (0.0 disables SlewStep)
        float asymmetry        = 0.0f;  // -1.0 .. +1.0

        // Detail Preserving Clipping (DPC)
        bool  enableDPC        = true;
        float dpcCutoffHz      = 8000.0f; // 200 .. 20000 Hz
        float dpcDetailMix     = 0.40f;   // 0.0 .. 2.0
    };

    struct ChannelState {
        float    prevSlewSample  = 0.0f;
        float    hpNoisePrevIn   = 0.0f;
        float    hpNoisePrevOut  = 0.0f;
        float    hpDetailPrevIn  = 0.0f;
        float    hpDetailPrevOut = 0.0f;
        uint32_t rngState        = 2463534242u;
    };

    FreeClipper();
    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Core FreeClip Controls
    void setInputGain(float gaindB);
    void setOutputGain(float gaindB);
    void setThreshold(float threshold);
    void setSoftness(float softness);
    void setShape(int shape);
    void setMix(float mix);

    // BuzzCut-inspired Controls
    void setErosionAmount(float erosion);
    float getErosionAmount() const;
    void setSlewAmount(float slew);
    float getSlewAmount() const;
    void setAsymmetry(float asymmetry);
    float getAsymmetry() const;

    // DPC (Detail-Preserving Clipping) Controls (Zero-Latency)
    void setEnableDPC(bool enable);
    bool getEnableDPC() const;
    void setDpcCutoff(float cutoffHz);
    float getDpcCutoff() const;
    void setDpcDetailMix(float mix);
    float getDpcDetailMix() const;

private:
    std::atomic<float> inputGainLinear_{1.0f};
    std::atomic<float> outputGainLinear_{1.0f};
    std::atomic<float> threshold_{1.0f};
    std::atomic<float> softness_{0.3f};
    std::atomic<int>   shape_{1};
    std::atomic<float> mixLinear_{1.0f};

    std::atomic<float> erosionAmount_{0.15f};
    std::atomic<float> slewAmount_{0.25f};
    std::atomic<float> asymmetry_{0.0f};

    std::atomic<bool>  enableDPC_{true};
    std::atomic<float> dpcCutoffHz_{8000.0f};
    std::atomic<float> dpcDetailMix_{0.40f};

    ChannelState channelState_[2];

    static inline float nextWhiteNoise(ChannelState& state) noexcept;
    static inline float highPassSample(float x, float& prevIn, float& prevOut, float alpha) noexcept;
    static float applyClipCurve(float sample, float ceiling, float softness, int shape) noexcept;
    static inline float applyDPC(float dryBeforeClip, float clippedSample, float dpcAmount, float hpAlpha, ChannelState& state) noexcept;
    inline float processSample(float rawInput, const Params& p, float srScale, float hpNoiseAlpha, float hpDetailAlpha, ChannelState& state) noexcept;
};
