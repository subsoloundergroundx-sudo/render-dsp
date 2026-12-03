#pragma once

#include "DspModule.h"
#include "JamesVacuumTube.h"
#include "JdspIrToolbox.h"
#include "TwoStageFFTConvolver.h"
#include <atomic>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

class JamesConvolver : public DspModule {
public:
    enum Mode {
        MODE_MONO = 0,        // TwoStageFFTConvolver1x1
        MODE_STEREO = 1,      // TwoStageFFTConvolver1x2
        MODE_TRUE_STEREO = 2  // TwoStageFFTConvolver2x2 (2ch) or 2x4x2 (4ch)
    };

    static constexpr int kProfileBins = 64;

    JamesConvolver();
    ~JamesConvolver() override;

    // DspModule interface (interleaved stereo L, R, L, R...)
    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;
    void setBypass(bool bypass) override;

    // Core planar processing API
    void process(const float* inL, const float* inR, float* outL, float* outR, int numFrames);

    // Core impulse load API (resamples via libsamplerate if irSampleRate != sampleRate_)
    bool load(const float* irL, const float* irR, unsigned int irLen, int irSampleRate);
    bool loadTrueStereo(
        const float* irLL, const float* irLR,
        const float* irRL, const float* irRR,
        unsigned int irLen, int irSampleRate
    );

    // File inspection & loading (.wav, .irs RIFF/raw PCM, .flac, .mp3)
    // Status: 0 = invalid/error, 1 = decoded header/container, 2 = headerless raw PCM (needs user sampleRate)
    static int inspectFile(
        const std::string& path,
        int& outSampleRate,
        int& outChannels,
        unsigned int& outFrames,
        float& outDurationMs,
        bool& outSuggestedFloat32
    );

    bool loadFromFile(const std::string& path);
    bool loadRawPcmFile(const std::string& path, int userSampleRate, bool isFloat32, int channels);

    // Thread-safe parameter setters
    void setMode(int mode);
    void setDryWet(float mix);
    void setGainDb(float gainDb);
    void setDelay(float delayLMs, float delayRMs);

    // Extraction & conditioning (JdspIrToolbox)
    void setProcessingParams(int mode, float startCutDb, float endCutDb, bool normalize);

    // Post-convolver James DSP Vacuum Tube stage
    void setTubeParams(bool enabled, float driveDb, float fatness);

    int getMode() const { return mode_.load(std::memory_order_relaxed); }
    float getDryWet() const { return dryWet_.load(std::memory_order_relaxed); }
    float getGainDb() const { return gainDb_.load(std::memory_order_relaxed); }
    float getDelayLMs() const { return delayLMs_.load(std::memory_order_relaxed); }
    float getDelayRMs() const { return delayRMs_.load(std::memory_order_relaxed); }

    int getProcessingMode() const { return procMode_.load(std::memory_order_relaxed); }
    float getStartCutDb() const { return startCutDb_.load(std::memory_order_relaxed); }
    float getEndCutDb() const { return endCutDb_.load(std::memory_order_relaxed); }
    bool getNormalize() const { return normalizeIr_.load(std::memory_order_relaxed); }

    bool isTubeEnabled() const { return tubeEnabled_.load(std::memory_order_relaxed); }
    float getTubeDriveDb() const { return tubeDriveDb_.load(std::memory_order_relaxed); }
    float getTubeFatness() const { return tubeFatness_.load(std::memory_order_relaxed); }

    std::string getLoadedIrName() const;
    void getTelemetry(float* outTelemetry, int maxLen) const;
    void getTonalCurve(float* outDb, int numBins) const;
    void getWaveform(float* outMin, float* outMax, int numPoints) const;

private:
    struct ConvolverInstance {
        int activeMode = MODE_STEREO;
        bool isFourChannel = false;
        unsigned int headBlockSize = 128;
        unsigned int tailBlockSize = 2048;

        TwoStageFFTConvolver1x1 conv1x1;
        TwoStageFFTConvolver1x2 conv1x2;
        TwoStageFFTConvolver2x2 conv2x2;
        TwoStageFFTConvolver2x4x2 conv2x4x2;

        ConvolverInstance();
        ~ConvolverInstance();
    };

    bool rebuildConvolverLocked();
    void processInternalPrepared(
        const ConvolverInstance* conv,
        const float* inL,
        const float* inR,
        float* outL,
        float* outR,
        int numFrames
    );
    static bool resampleChannel(
        const std::vector<float>& input,
        int srcRate,
        int dstRate,
        std::vector<float>& output
    );
    void ensureScratchCapacity(int numFrames);
    void ensureDelayBufferCapacity(int sampleRate);

    // Thread-safe active engine pointer (swapped atomically after lock-guarded build)
    std::shared_ptr<ConvolverInstance> activeConvolver_;
    std::mutex buildMutex_;

    // Pristine un-resampled IR data so sample-rate, mode, or extraction switches rebuild cleanly
    std::vector<float> rawLL_;
    std::vector<float> rawLR_;
    std::vector<float> rawRL_;
    std::vector<float> rawRR_;
    int rawSampleRate_ = 48000;
    int rawChannels_ = 0;
    unsigned int rawFrames_ = 0;
    bool hasIr_ = false;
    bool wasResampled_ = false;
    unsigned int activeFrames_ = 0;
    float activeDurationMs_ = 0.0f;
    std::string loadedName_ = "Nenhum IR carregado";
    float tonalCurve_[kProfileBins]{};
    float waveMin_[kProfileBins]{};
    float waveMax_[kProfileBins]{};
    float profileStats_[4]{-120.0f, -120.0f, 0.0f, 0.0f};
    mutable std::mutex metaMutex_;

    // Atomic DSP parameters
    std::atomic<int> mode_{MODE_STEREO};
    std::atomic<float> dryWet_{1.0f};
    std::atomic<float> gainDb_{0.0f};
    std::atomic<float> delayLMs_{0.0f};
    std::atomic<float> delayRMs_{0.0f};

    // Extraction & conditioning parameters
    std::atomic<int> procMode_{JDSP_IR_PROC_ORIGINAL};
    std::atomic<float> startCutDb_{-80.0f};
    std::atomic<float> endCutDb_{-80.0f};
    std::atomic<bool> normalizeIr_{false};

    // Post-convolver Vacuum Tube parameters (owned/updated strictly on audio thread inside process)
    JamesVacuumTube tube_{};
    std::atomic<bool> tubeEnabled_{false};
    std::atomic<float> tubeDriveDb_{0.0f};
    std::atomic<float> tubeFatness_{0.40f};
    std::atomic<bool> tubeNeedReset_{true};
    int lastTubeSr_ = 0;
    bool lastTubeEnabled_ = false;
    float lastTubeDriveDb_ = -999.0f;
    float lastTubeFatness_ = -999.0f;

    // Audio-thread smoothing & scratch state (no allocations during steady-state process)
    std::atomic<bool> snapPending_{true};
    float smoothedDryWet_ = 1.0f;
    float smoothedGainLin_ = 1.0f;
    float smoothedDelaySamplesL_ = 0.0f;
    float smoothedDelaySamplesR_ = 0.0f;

    std::vector<float> scratchInL_;
    std::vector<float> scratchInR_;
    std::vector<float> scratchMono_;
    std::vector<float> scratchOutL_;
    std::vector<float> scratchOutR_;

    // Power-of-2 wet-channel delay lines (supports up to 500 ms per channel with bitmask indexing)
    std::vector<float> delayBufL_;
    std::vector<float> delayBufR_;
    size_t delayWriteIdx_ = 0;
    size_t delayCapacity_ = 0;
    size_t delayMask_ = 0;
};
