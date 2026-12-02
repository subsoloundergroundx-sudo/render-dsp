#pragma once

#include <vector>
#include <complex>
#include <atomic>
#include <memory>
#include <string>
#include <mutex>
#include <cmath>
#include "DspModule.h"

/**
 * NonLinearIRConvolver - Render DSP Pro Module
 * 
 * High-End Zero-Latency Partitioned FFT Convolution Engine with Post-Convolution
 * Non-Linear Harmonic Saturation Stage (JamesDSP / Beats Pro Warm Tube & Tape Waveshaper).
 * 
 * Features:
 * 1. Unified file loader for .WAV and .IRS (Binary Impulse Response parsing).
 * 2. Zero-latency segmented Overlap-Add / Overlap-Save Partitioned FFT Convolution.
 * 3. Non-Linear Saturation Stage (Warm Tube / Tape Waveshaper with multi-order harmonic drive & body fatness).
 * 4. FuzzMeasure-Style Acoustic Extraction: RT60 (T20/T30), Clarity (C50/C80), ITDG, and 64-band Acoustic EQ Curve.
 * 5. Full control over Dry/Wet mix, Auto-Normalization, Output Gain, and Channel Delays.
 * 6. Lock-free, real-time thread-safe audio loop with zero allocations during playback.
 */

enum NonLinearIrMode {
    NL_IR_MODE_MONO = 0,
    NL_IR_MODE_STEREO = 1,
    NL_IR_MODE_TRUE_STEREO = 2
};

enum NonLinearIrOptimizationMode {
    NL_IR_OPT_ORIGINAL = 0,
    NL_IR_OPT_REDUCE = 1,
    NL_IR_OPT_MINIMUM_PHASE = 2
};

struct NonLinearIrAdvancedWaveConfig {
    float gainTrimDb = 0.0f;
    float highPassFreq = 0.0f;
    float lowPassFreq = 0.0f;
    bool invertPhase = false;
    float timeTaperMs = 0.0f;
    float maxTailMs = 0.0f;
};

struct NonLinearIrPartition {
    std::vector<std::complex<float>> freqData; // Frequency response of partition [FFT_SIZE]
};

struct NonLinearIrEngineKernel {
    int partitionSize = 256;
    int fftSize = 512;
    int numPartitions = 0;
    std::vector<NonLinearIrPartition> partitions;
};

struct NonLinearIrConvolutionData {
    int sampleRate = 48000;
    int mode = NL_IR_MODE_STEREO;
    bool isTrueStereo = false;
    int originalChannels = 2;
    int originalSampleRate = 48000;
    int lengthSamples = 0;
    float lengthMs = 0.0f;
    std::string displayName = "Dirac Unit Pass";

    // Kernels for up to 4 paths (Stereo L->L, R->R or True Stereo LL, LR, RL, RR)
    std::vector<NonLinearIrEngineKernel> kernels;

    // UI waveform preview
    std::vector<float> waveformMin;
    std::vector<float> waveformMax;

    // FuzzMeasure Acoustic Metrics
    float rt60Seconds = 0.0f;
    float clarityC50Db = 0.0f;
    float clarityC80Db = 0.0f;
    float itdgMs = 0.0f;
    float bassRatio = 1.0f;
    float trebleRatio = 1.0f;

    // FuzzMeasure 64-band Extracted Frequency Response / Acoustic EQ Curve (in dB)
    std::vector<float> acousticEqCurve;
};

class NonLinearIRConvolver : public DspModule {
public:
    NonLinearIRConvolver();
    ~NonLinearIRConvolver() override = default;

    // Real-Time Audio Processing (DspModule interface)
    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Block processing interface for direct buffers
    void processBlock(const float* inputBuffer, float* outputBuffer, int numSamples);

    // 1. Unified Impulse Loader (.WAV and .IRS)
    bool loadImpulseFile(const std::string& filePath);
    bool loadFromFile(const std::string& filePath) { return loadImpulseFile(filePath); }
    bool loadTrueStereoFromFiles(const std::string& path1, const std::string& path2);
    bool loadImpulseResponse(const std::vector<float>& samplesL,
                             const std::vector<float>& samplesR,
                             const std::vector<float>& samplesRL,
                             const std::vector<float>& samplesRR,
                             int length,
                             int fileSampleRate,
                             int channels,
                             bool isTrueStereo,
                             const std::string& name);

    // 2. Module Parameters (Lock-free thread-safe controls)
    void setSaturationDrive(float drive);
    float getSaturationDrive() const { return saturationDrive_.load(std::memory_order_relaxed); }

    void setOutputGainDb(float gainDb);
    void setGainDb(float gainDb) { setOutputGainDb(gainDb); }
    float getOutputGainDb() const { return outputGainDb_.load(std::memory_order_relaxed); }
    float getGainDb() const { return getOutputGainDb(); }

    void setDryWetMix(float mix);
    void setMix(float mix) { setDryWetMix(mix); }
    float getDryWetMix() const { return dryWetMix_.load(std::memory_order_relaxed); }
    float getMix() const { return getDryWetMix(); }

    void setAutoNormalize(bool normalize);
    void setNormalization(bool normalize) { setAutoNormalize(normalize); }
    bool isAutoNormalize() const { return autoNormalize_.load(std::memory_order_relaxed); }
    bool isNormalized() const { return isAutoNormalize(); }

    void setMinimumPhase(bool enabled);
    bool isMinimumPhase() const { return minimumPhase_.load(std::memory_order_relaxed); }

    void setChannelDelay(float delayLMs, float delayRMs);
    float getDelayLMs() const { return delayLMs_.load(std::memory_order_relaxed); }
    float getDelayRMs() const { return delayRMs_.load(std::memory_order_relaxed); }

    void setMode(int mode);
    int getMode() const { return mode_.load(std::memory_order_relaxed); }

    void setBypass(bool bypass) override;
    bool isBypass() const { return bypass_.load(std::memory_order_relaxed); }

    void setOriginalMode();
    bool isOriginalMode() const { return originalModeActive_.load(std::memory_order_relaxed); }

    void setOptimizationMode(NonLinearIrOptimizationMode mode);
    NonLinearIrOptimizationMode getOptimizationMode() const { return optimizationMode_.load(std::memory_order_relaxed); }

    void setAdvancedWaveConfig(const NonLinearIrAdvancedWaveConfig& config);
    NonLinearIrAdvancedWaveConfig getAdvancedWaveConfig() const;

    // Telemetry & UI visualization
    int getWaveformData(float* outMinPeaks, float* outMaxPeaks, int numPoints);
    void getTelemetry(float* outTelemetry, int size);
    std::string getLoadedIrName() const;
    int getAcousticEqCurve(float* outEqCurve, int numBins);

private:
    static const int PARTITION_SIZE = 256;
    static const int FFT_SIZE = PARTITION_SIZE * 2; // 512
    static const int MAX_DELAY_SAMPLES = 3840; // 20 ms @ 192 kHz

    // Internal DSP Methods: JamesDSP-inspired non-linear saturation & body fatness
    float applyNonLinearWaveshaper(float inputSample);
    void applyJamesDspSaturationStereo(float inL, float inR, float& outL, float& outR);

    // FuzzMeasure Acoustic Extraction
    static void computeFuzzMeasureAcoustics(NonLinearIrConvolutionData& data, const std::vector<float>& samplesL, int sr);

    std::vector<float> parseIRSBinary(const std::string& path);
    std::vector<float> parseWavFile(const std::string& path);
    void normalizeIR(std::vector<float>& ir);
    void setupPartitionedFFT(const std::vector<float>& ir);
    void performFFTConvolution(const float* inL, const float* inR, float* outL, float* outR, int samples);

    // Helpers
    void rebuildConvolutionData();
    static std::vector<float> resampleAudio(const std::vector<float>& inSamples, int inRate, int outRate);
    static void applyNormalization(std::vector<float>& samples);
    static std::vector<float> convertToMinimumPhase(const std::vector<float>& samples);
    static void applyWaveEditing(std::vector<float>& samples, int sampleRate, const NonLinearIrAdvancedWaveConfig& config);
    static void applyReduceOptimization(std::vector<float>& samples, int sampleRate);
    static void computeFft(std::vector<std::complex<float>>& data, bool inverse);
    static void buildKernel(const std::vector<float>& impulse, NonLinearIrEngineKernel& kernel, int partSize);

    void processBlockInternal(const float* inL, const float* inR, float* outL, float* outR, int numFrames, const NonLinearIrConvolutionData& data);

    // Atomic Parameters
    std::atomic<bool> bypass_{false};
    std::atomic<float> saturationDrive_{1.25f}; // Warm Tube/Tape Drive & Body (JamesDSP style)
    std::atomic<float> outputGainDb_{0.0f};     // Output Gain in dB
    std::atomic<float> linearGain_{1.0f};       // Linear output gain
    std::atomic<float> dryWetMix_{1.0f};        // 1.0 = 100% Wet
    std::atomic<bool> autoNormalize_{true};     // Auto normalize
    std::atomic<bool> minimumPhase_{false};
    std::atomic<float> delayLMs_{0.0f};
    std::atomic<float> delayRMs_{0.0f};
    std::atomic<int> mode_{NL_IR_MODE_STEREO};
    std::atomic<bool> originalModeActive_{false};
    std::atomic<NonLinearIrOptimizationMode> optimizationMode_{NL_IR_OPT_ORIGINAL};

    // Advanced Wave config
    std::mutex waveConfigMutex_;
    NonLinearIrAdvancedWaveConfig waveConfig_;

    // Active Convolution Data (Lock-free atomic shared pointer swap)
    std::shared_ptr<NonLinearIrConvolutionData> activeData_;
    std::mutex loadMutex_;

    // Cached raw impulse response data
    std::vector<float> rawSamplesL_;
    std::vector<float> rawSamplesR_;
    std::vector<float> rawSamplesRL_;
    std::vector<float> rawSamplesRR_;
    int rawLength_ = 0;
    int rawSampleRate_ = 48000;
    int rawChannels_ = 2;
    bool rawIsTrueStereo_ = false;
    std::string rawName_ = "Dirac Unit Pass";

    // JamesDSP Low-Frequency Body / Fatness Filter State (< 160 Hz)
    float bodyLpL1_ = 0.0f, bodyLpL2_ = 0.0f;
    float bodyLpR1_ = 0.0f, bodyLpR2_ = 0.0f;

    // Audio Thread Real-Time State (Pre-allocated, zero heap allocations in process)
    std::vector<float> inputHistoryL_;
    std::vector<float> inputHistoryR_;
    int inputHistoryPosL_ = 0;
    int inputHistoryPosR_ = 0;

    std::vector<std::vector<std::vector<std::complex<float>>>> freqHistory_;
    int freqHistoryHead_ = 0;

    std::vector<std::complex<float>> fftTimeBuffer_;
    std::vector<std::complex<float>> accumBufferL_;
    std::vector<std::complex<float>> accumBufferR_;

    std::vector<float> delayLineL_;
    std::vector<float> delayLineR_;
    size_t delayWritePosL_ = 0;
    size_t delayWritePosR_ = 0;
};
