#pragma once

#include "DspModule.h"
#include <vector>
#include <array>
#include <atomic>
#include <cmath>
#include <algorithm>
#include <random>

/**
 * DSP: VULF COMPRESSOR - AUDIOPHILE LO-FI MASTERING COMPRESSOR
 * Inspired by Goodhertz Vulf Compressor & Boss SP-303 Vinyl Sim.
 * 
 * Features:
 * - SP-303 Vinyl Sim non-linear compression curve with dynamic threshold & soft knee
 * - Variable Speed envelope ballistics (Ultra-fast snappy smash to slow breathing pump)
 * - Analog preamp & diode Crunch saturation (2nd & 3rd harmonics)
 * - Dual Tape/Vinyl Pitch Warble Engine: Low-frequency Wow + High-frequency Flutter with fractional delay
 * - Dynamic Vinyl / Cassette noise generator with envelope ducking
 * - Vintage DAC Loss & Anti-Aliasing Degradation (12-bit / 8-bit sampler emulation)
 * - Sidechain HPF detection filter & variable Stereo Link
 * - 2x/4x Linear-Phase / Polyphase Oversampling for alias-free crunch
 * - Real-time Lock-Free Telemetry for mobile visualizer canvases
 */
class VulfCompressorModule : public DspModule {
public:
    enum NoiseMode {
        NOISE_CASSETTE = 0,
        NOISE_VINYL = 1,
        NOISE_DIGITAL_DITHER = 2
    };

    struct TelemetryData {
        float gainReductionDb = 0.0f;
        float inputPeakL = 0.0f;
        float inputPeakR = 0.0f;
        float outputPeakL = 0.0f;
        float outputPeakR = 0.0f;
        float inputRms = 0.0f;
        float outputRms = 0.0f;
        float wowOffsetL = 0.0f;
        float wowOffsetR = 0.0f;
        float flutterOffset = 0.0f;
        float crunchHarmonics = 0.0f;
        float noiseFloor = 0.0f;
        float sidechainLevelDb = -96.0f;
        float sidechainTriggerIntensity = 0.0f;
        bool isLimiting = false;
    };

    VulfCompressorModule();
    ~VulfCompressorModule() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Core Parameter Setters
    void setComp(float amount);           // 0.0 to 1.0 (0% - 100%)
    float getComp() const { return comp_.load(); }

    void setSpeed(float speed);          // 0.0 to 1.0 (Slow breathing to Fast snap)
    float getSpeed() const { return speed_.load(); }

    void setMix(float mix);              // 0.0 to 1.0 (Dry/Wet)
    float getMix() const { return mix_.load(); }

    void setCrunch(float crunch);        // 0.0 to 1.0 (Harmonic saturation & diode drive)
    float getCrunch() const { return crunch_.load(); }

    void setWow(float wow);              // 0.0 to 1.0 (Low-frequency tape/vinyl warp)
    float getWow() const { return wow_.load(); }

    void setFlutter(float flutter);      // 0.0 to 1.0 (High-frequency tape jitter)
    float getFlutter() const { return flutter_.load(); }

    void setNoise(float noise);          // 0.0 to 1.0 (Noise level)
    float getNoise() const { return noise_.load(); }

    void setNoiseMode(int mode);         // 0=Cassette, 1=Vinyl, 2=Digital
    int getNoiseMode() const { return noiseMode_.load(); }

    void setNoiseDuck(float duck);       // 0.0 to 1.0 (Noise ducking sensitivity)
    float getNoiseDuck() const { return noiseDuck_.load(); }

    void setLoss(float loss);            // 0.0 to 1.0 (12-bit/8-bit DAC loss & sample rate reduction)
    float getLoss() const { return loss_.load(); }

    void setHighCut(float hz);           // 1000Hz to 20000Hz
    float getHighCut() const { return highCutHz_.load(); }

    void setLowCut(float hz);            // 20Hz to 500Hz
    float getLowCut() const { return lowCutHz_.load(); }

    void setSidechainHpf(float hz);      // 20Hz to 600Hz
    float getSidechainHpf() const { return sidechainHpf_.load(); }

    void setStereoLink(float link);      // 0.0 (Dual Mono) to 1.0 (Stereo Linked)
    float getStereoLink() const { return stereoLink_.load(); }

    void setOutGainDb(float gainDb);     // -24.0dB to +24.0dB
    float getOutGainDb() const { return outGainDb_.load(); }

    void setOversampling(int factor);    // 1, 2, 4
    int getOversampling() const { return oversampling_.load(); }

    void setAnalogWarmth(float warmth);  // 0.0 to 1.0 (Subtle analog drift)
    float getAnalogWarmth() const { return analogWarmth_.load(); }

    // Telemetry & Visualizer Readouts
    void getTelemetry(TelemetryData& outData) const;
    void getTransferCurve(float* outCurve, int numPoints) const;

private:
    void updateCoefficients();
    float applySaturation(float input, float drive);
    float readWobbleBuffer(const std::vector<float>& buf, int writeIdx, float delaySamples) const;

    // Parameters (atomic for lock-free thread safety)
    std::atomic<float> comp_{0.5f};
    std::atomic<float> speed_{0.5f};
    std::atomic<float> mix_{1.0f};
    std::atomic<float> crunch_{0.25f};
    std::atomic<float> wow_{0.15f};
    std::atomic<float> flutter_{0.10f};
    std::atomic<float> noise_{0.08f};
    std::atomic<int> noiseMode_{NOISE_VINYL};
    std::atomic<float> noiseDuck_{0.75f};
    std::atomic<float> loss_{0.0f};
    std::atomic<float> highCutHz_{20000.0f};
    std::atomic<float> lowCutHz_{20.0f};
    std::atomic<float> sidechainHpf_{80.0f};
    std::atomic<float> stereoLink_{1.0f};
    std::atomic<float> outGainDb_{0.0f};
    std::atomic<int> oversampling_{2};
    std::atomic<float> analogWarmth_{0.3f};

    // State Variables
    float envDetectorL_ = 0.0f;
    float envDetectorR_ = 0.0f;
    float gainReductionL_ = 1.0f;
    float gainReductionR_ = 1.0f;

    // Filters (Biquad Direct Form II Transposed)
    struct Biquad {
        float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
        float a1 = 0.0f, a2 = 0.0f;
        float z1 = 0.0f, z2 = 0.0f;

        inline float process(float in) {
            float out = in * b0 + z1;
            z1 = in * b1 - out * a1 + z2;
            z2 = in * b2 - out * a2;
            return out;
        }

        void reset() {
            z1 = z2 = 0.0f;
        }

        void setLowPass(float freq, float sampleRate, float q = 0.7071f);
        void setHighPass(float freq, float sampleRate, float q = 0.7071f);
    };

    Biquad lpL_, lpR_;
    Biquad hpL_, hpR_;
    Biquad scHpfL_, scHpfR_;

    // Tape / Vinyl Wobble Delay Buffers
    static constexpr int WOBBLE_BUFFER_SIZE = 4096;
    std::vector<float> delayBufL_;
    std::vector<float> delayBufR_;
    int delayWriteIdx_ = 0;

    // Wow & Flutter LFO Phasers
    float wowPhaseL_ = 0.0f;
    float wowPhaseR_ = 0.0f;
    float flutterPhase_ = 0.0f;
    float analogDriftPhase_ = 0.0f;

    // Noise Generator State
    uint32_t noiseRngState_ = 0x12345678;
    float noiseDuckingEnv_ = 0.0f;
    float vinylCrackleTimer_ = 0.0f;

    // Loss / Bit-Crush / Downsampler state
    float lossHoldSampleL_ = 0.0f;
    float lossHoldSampleR_ = 0.0f;
    float lossPhaseAccum_ = 0.0f;

    // Telemetry atomics
    std::atomic<float> liveGainReductionDb_{0.0f};
    std::atomic<float> liveInputPeakL_{0.0f};
    std::atomic<float> liveInputPeakR_{0.0f};
    std::atomic<float> liveOutputPeakL_{0.0f};
    std::atomic<float> liveOutputPeakR_{0.0f};
    std::atomic<float> liveInputRms_{0.0f};
    std::atomic<float> liveOutputRms_{0.0f};
    std::atomic<float> liveWowOffsetL_{0.0f};
    std::atomic<float> liveWowOffsetR_{0.0f};
    std::atomic<float> liveFlutterOffset_{0.0f};
    std::atomic<float> liveCrunchHarmonics_{0.0f};
    std::atomic<float> liveNoiseFloor_{0.0f};
    std::atomic<float> liveSidechainLevelDb_{-96.0f};
    std::atomic<float> liveSidechainIntensity_{0.0f};
    std::atomic<bool> liveIsLimiting_{false};
};
