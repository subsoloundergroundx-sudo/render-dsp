#pragma once

#include <oboe/Oboe.h>
#include <memory>
#include <vector>
#include <string>
#include <atomic>
#include <mutex>
#include "DspChain.h"
#include "SidechainMatrix.h"
#include "ultimate_comp/ultimate_comp.h"
#include "EqualizerMS.h"
#include "RComp.h"
#include "FreeClipper.h"
#include "StereoImager.h"
#include "SmartInflator.h"
#include "TransientShaper.h"
#include "MultibandDynamics.h"
#include "TransientStereoEnhancer.h"
#include "JsfxModule.h"
#include "MultibandProcessor.h"
#include "JamesConvolver.h"
#include "PrismaticDyn.h"
#include "NeuralTransientTextureModule.h"
#include "SpiffTextureModule.h"
#include "VulfCompressorModule.h"
#include "AlignModule.h"
#include "OttModule.h"
#include "TryCompressModule.h"
#include "SmartCompModule.h"
#include "BlomDynamicsModule.h"
#include "AdaptiveEqModule.h"
#include "PuncherOneDSP.h"
#include "IntensifyModule.h"
#include "PerfectEndsModule.h"
#include "BloomMaxProModule.h"
#include "FFTAnalyzer.h"
#include "LookaheadBuffer.h"
#include "AudioFileManager.h"
#include "FftX.h"
#include "CpuAffinityManager.h"
#include "TonalBalanceAnalyzer.h"
#include "TonalBalanceVisualizer.h"

class AudioEngine : public oboe::AudioStreamCallback {
public:
    AudioEngine();
    ~AudioEngine();

    bool start();
    void stop();
    
    bool loadAudioFile(const std::string& path);
    void clearAudio();
    bool exportAudioFile(const std::string& path, int targetSampleRate, int bitDepth);
    bool isExporting() const { return isExporting_.load(); }
    float getExportProgress() const { return exportProgress_.load(); }
    std::string getRenderError() const {
        std::lock_guard<std::mutex> lock(errorMutex_);
        return lastRenderError_;
    }
    void setRenderSettings(int interpolationPoints, int oversamplingFactor) {
        int clampedPts = (interpolationPoints > 0) ? std::clamp(interpolationPoints, 16, 1024) : 500;
        int os = 8;
        if (oversamplingFactor <= 1) os = 1;
        else if (oversamplingFactor <= 2) os = 2;
        else if (oversamplingFactor <= 4) os = 4;
        else os = 8;
        renderInterpolationPoints_.store(clampedPts, std::memory_order_relaxed);
        renderOversamplingFactor_.store(os, std::memory_order_relaxed);
    }
    int getRenderInterpolationPoints() const { return renderInterpolationPoints_.load(); }
    int getRenderOversamplingFactor() const { return renderOversamplingFactor_.load(); }
    int getAudioSampleRate() const {
        if (audioBuffer_.empty()) {
            auto snapshot = std::atomic_load(&activeTracksSnapshot_);
            if (snapshot) {
                for (const auto& trk : *snapshot) {
                    if (!trk->audioBuffer.empty()) return trk->sampleRate;
                }
            }
        }
        return audioSampleRate_;
    }
    int getAudioChannels() const {
        if (audioBuffer_.empty()) {
            auto snapshot = std::atomic_load(&activeTracksSnapshot_);
            if (snapshot) {
                for (const auto& trk : *snapshot) {
                    if (!trk->audioBuffer.empty()) return trk->channels;
                }
            }
        }
        return audioChannels_;
    }
    size_t getAudioBufferSize() {
        std::lock_guard<std::mutex> lock(audioMutex_);
        if (!audioBuffer_.empty()) return audioBuffer_.size();
        auto snapshot = std::atomic_load(&activeTracksSnapshot_);
        if (snapshot) {
            size_t maxFrames = 0;
            for (const auto& trk : *snapshot) {
                if (!trk->audioBuffer.empty()) {
                    int ch = trk->channels > 0 ? trk->channels : 2;
                    size_t f = trk->audioBuffer.size() / static_cast<size_t>(ch);
                    if (f > maxFrames) maxFrames = f;
                }
            }
            return maxFrames * 2;
        }
        return 0;
    }
    bool getAudioBufferData(float* outBuffer, size_t maxSamples) {
        std::lock_guard<std::mutex> lock(audioMutex_);
        if (!audioBuffer_.empty()) {
            size_t count = std::min(maxSamples, audioBuffer_.size());
            std::memcpy(outBuffer, audioBuffer_.data(), count * sizeof(float));
            return true;
        }
        auto snapshot = std::atomic_load(&activeTracksSnapshot_);
        if (snapshot && !snapshot->empty()) {
            size_t maxFrames = 0;
            for (const auto& trk : *snapshot) {
                if (!trk->audioBuffer.empty()) {
                    int ch = trk->channels > 0 ? trk->channels : 2;
                    size_t f = trk->audioBuffer.size() / static_cast<size_t>(ch);
                    if (f > maxFrames) maxFrames = f;
                }
            }
            if (maxFrames == 0) return false;
            size_t framesToCopy = std::min(maxSamples / 2, maxFrames);
            std::memset(outBuffer, 0, framesToCopy * 2 * sizeof(float));
            for (const auto& trk : *snapshot) {
                if (trk->audioBuffer.empty()) continue;
                float vol = trk->volume.load(std::memory_order_relaxed);
                int ch = trk->channels > 0 ? trk->channels : 2;
                size_t trkFrames = trk->audioBuffer.size() / static_cast<size_t>(ch);
                const float* src = trk->audioBuffer.data();
                for (size_t f = 0; f < framesToCopy; ++f) {
                    if (f < trkFrames) {
                        float sL = src[f * ch] * vol;
                        float sR = ((ch >= 2) ? src[f * ch + 1] : src[f * ch]) * vol;
                        outBuffer[f * 2] += sL;
                        outBuffer[f * 2 + 1] += sR;
                    }
                }
            }
            return true;
        }
        return false;
    }
    void setPlaying(bool playing);
    void setPlaybackPosition(float progress);
    float getPlaybackPosition() const;
    
    void setPerformanceMode(int mode);
    void setBufferSize(int size);
    void setAudioBackend(int backend);
    void configureAudioStream(int backend, int mode, int bufferSize);
    void setGlobalBypass(bool bypass);
    void setDspChainOrder(const std::vector<int>& order);
    void setDspChainOrderWithSlots(const std::vector<int>& order, const std::vector<int>& slotIds, const std::vector<bool>& bypassStates);

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream *audioStream, void *audioData, int32_t numFrames) override;
    void onErrorAfterClose(oboe::AudioStream *audioStream, oboe::Result error) override;
    bool onError(oboe::AudioStream *audioStream, oboe::Result error) override;

    std::shared_ptr<DspChain> getDspChain() { return dspChain_; }
    std::shared_ptr<SidechainMatrix> getSidechainMatrix() { return sidechainMatrix_; }
    std::shared_ptr<EqualizerMS> getEq() { return eq_; }
    std::shared_ptr<RComp> getComp() { return comp_; }
    std::shared_ptr<FreeClipper> getClipper() { return clipper_; }
    std::shared_ptr<SmartInflator> getInflator() { return inflator_; }
    std::shared_ptr<StereoImager> getImager() { return imager_; }
    std::shared_ptr<FftX> getFftX() { return fftX_; }
    std::shared_ptr<TransientShaper> getTransientShaper() { return transientShaper_; }
    std::shared_ptr<MultibandDynamics> getMBDynamics() { return mbDynamics_; }
    std::shared_ptr<TransientStereoEnhancer> getTransientStereoEnhancer() { return transientStereoEnhancer_; }
    std::shared_ptr<JsfxModule> getJsfx() { return jsfx_; }
    std::shared_ptr<MultibandProcessor> getMultibandProcessor() { return multibandProcessor_; }
    std::shared_ptr<JamesConvolver> getIrConvolver() { return irConvolver_; }
    std::shared_ptr<PrismaticDyn> getPrismaticDyn() { return prismaticDyn_; }
    std::shared_ptr<NeuralTransientTextureModule> getNeuralTransient() { return neuralTransient_; }
    std::shared_ptr<SpiffTextureModule> getSpiffTexture() { return spiffTexture_; }
    std::shared_ptr<VulfCompressorModule> getVulfCompressor() { return vulfCompressor_; }
    std::shared_ptr<AlignModule> getAlign() { return align_; }
    std::shared_ptr<OttModule> getOtt() { return ott_; }
    std::shared_ptr<TryCompressModule> getTryCompress() { return tryCompress_; }
    std::shared_ptr<SmartCompModule> getSmartComp() { return smartComp_; }
    std::shared_ptr<BlomDynamicsModule> getBlomDynamics() { return blomDynamics_; }
    std::shared_ptr<ultimate_comp::UltimateComp> getUltimateComp() { return ultimateComp_; }
    std::shared_ptr<AdaptiveEqModule> getAdaptiveEq() { return adaptiveEq_; }
    std::shared_ptr<puncher::PuncherOneModule> getPuncherOne() { return puncherOne_; }
    std::shared_ptr<intensify::IntensifyModule> getIntensify() { return intensify_; }
    std::shared_ptr<perfectends::PerfectEndsModule> getPerfectEnds() { return perfectEnds_; }
    std::shared_ptr<BloomMaxProModule> getBloomMaxPro() { return bloomMaxPro_; }
    std::shared_ptr<DspModule> getModuleInstance(int pluginType, int occurrenceIndex = 0);

    // Core Processing Pipeline Structures: FFT Analyzer & Lookahead Buffer
    std::shared_ptr<FFTAnalyzer> getFFTAnalyzer() { return fftAnalyzer_; }
    std::shared_ptr<LookaheadBuffer> getLookaheadBuffer() { return lookaheadBuffer_; }
    std::shared_ptr<TonalBalanceAnalyzer> getTonalBalanceAnalyzer() { return tonalBalanceAnalyzer_; }
    std::shared_ptr<TonalBalanceVisualizer> getTonalBalanceVisualizer() { return tonalBalanceVisualizer_; }
    void setLookaheadMs(float ms);
    float getLookaheadMs() const;
    void getCoreSpectrum(float* outSpectrum, int numBands);
    void getCoreSpectralTelemetry(float* outTelemetry);

    // CPU Core Pinning & Real-Time Priority Management
    void setCpuPinningMode(int mode, int manualCore = -1);
    int getCpuPinningMode() const;
    int getPinnedCpuCore() const;
    int getCurrentCpuCore() const;
    bool isRealtimePriorityActive() const;
    void getCpuTelemetry(float* outTelemetry, int maxCount) const;
    int getCpuCoreCount() const;
    int getCpuCoreFreq(int coreIndex) const;
    std::shared_ptr<CpuAffinityManager> getCpuAffinityManager() { return cpuAffinityManager_; }

    // Oboe Stream Lifecycle Management
    bool isStreamOpen() const;
    bool isStreamRunning() const;
    bool restart();
    void pause();
    void resume();

    void getVisualizerData(float* outScope, int scopeSize, float* outVector, int vectorSize, float* outLevels); 

    // Multi-track Mixer
    int getTrackCount();
    int addTrack(const std::string& name);
    void removeTrack(int index);
    void clearTracks();
    bool loadTrackAudioFile(int index, const std::string& path);
    void setTrackVolume(int index, float volume);
    void setTrackPan(int index, float pan);
    void setTrackMute(int index, bool mute);
    void setTrackSolo(int index, bool solo);
    void setTrackPosition(int index, float progress);
    float getTrackPosition(int index);
    void setTrackLoop(int index, bool loop);
    void getTrackPeaks(int index, float* outPeakL, float* outPeakR);
    int getTrackWaveform(int index, float* outPeaks, int numPoints);
    int getTrackWaveformDetail(int index, float* outMin, float* outMax, float* outRms, int numPoints);
    int getTrackRgbWaveformWindow(int index, float startRatio, float endRatio, float* outData, int numBuckets);
    int getTrackOscilloscopeWindow(int index, float centerRatio, int windowSamples, float* outData);
    float getTotalDurationSeconds();
    int64_t getTotalAudioFrames();

    void syncTrackDspChain(int trackIndex, const std::vector<int>& moduleIds, const std::vector<bool>& bypassStates, const std::vector<int>& occurrenceIndices);

private:
    struct MixerTrack {
        int id = 0;
        std::string name = "Track";
        std::vector<float> audioBuffer;
        int sampleRate = 48000;
        int channels = 2;
        std::atomic<size_t> playhead{0};
        std::atomic<float> volume{1.0f};
        std::atomic<float> pan{0.0f}; // -1.0 to +1.0
        std::atomic<bool> muted{false};
        std::atomic<bool> soloed{false};
        std::atomic<bool> looping{true};
        std::atomic<float> peakL{0.0f};
        std::atomic<float> peakR{0.0f};
        std::shared_ptr<DspChain> dspChain;

        MixerTrack(int trackId, const std::string& trackName)
            : id(trackId), name(trackName), dspChain(std::make_shared<DspChain>()) {}
    };

    std::mutex mixerMutex_;
    std::vector<std::shared_ptr<MixerTrack>> tracks_;
    std::shared_ptr<std::vector<std::shared_ptr<MixerTrack>>> activeTracksSnapshot_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::shared_ptr<DspChain> dspChain_;
    std::shared_ptr<SidechainMatrix> sidechainMatrix_;
    std::shared_ptr<EqualizerMS> eq_;
    std::shared_ptr<RComp> comp_;
    std::shared_ptr<FreeClipper> clipper_;
    std::shared_ptr<SmartInflator> inflator_;
    std::shared_ptr<TransientShaper> transientShaper_;
    std::shared_ptr<StereoImager> imager_;
    std::shared_ptr<FftX> fftX_;
    std::shared_ptr<MultibandDynamics> mbDynamics_;
    std::shared_ptr<TransientStereoEnhancer> transientStereoEnhancer_;
    std::shared_ptr<JsfxModule> jsfx_;
    std::shared_ptr<MultibandProcessor> multibandProcessor_;
    std::shared_ptr<JamesConvolver> irConvolver_;
    std::shared_ptr<PrismaticDyn> prismaticDyn_;
    std::shared_ptr<NeuralTransientTextureModule> neuralTransient_;
    std::shared_ptr<SpiffTextureModule> spiffTexture_;
    std::shared_ptr<VulfCompressorModule> vulfCompressor_;
    std::shared_ptr<AlignModule> align_;
    std::shared_ptr<OttModule> ott_;
    std::shared_ptr<TryCompressModule> tryCompress_;
    std::shared_ptr<SmartCompModule> smartComp_;
    std::shared_ptr<BlomDynamicsModule> blomDynamics_;
    std::shared_ptr<ultimate_comp::UltimateComp> ultimateComp_;
    std::shared_ptr<AdaptiveEqModule> adaptiveEq_;
    std::shared_ptr<puncher::PuncherOneModule> puncherOne_;
    std::shared_ptr<intensify::IntensifyModule> intensify_;
    std::shared_ptr<perfectends::PerfectEndsModule> perfectEnds_;
    std::shared_ptr<BloomMaxProModule> bloomMaxPro_;

    // Core Pipeline Structures
    std::shared_ptr<FFTAnalyzer> fftAnalyzer_;
    std::shared_ptr<LookaheadBuffer> lookaheadBuffer_;
    std::shared_ptr<TonalBalanceAnalyzer> tonalBalanceAnalyzer_;
    std::shared_ptr<TonalBalanceVisualizer> tonalBalanceVisualizer_;
    std::vector<float> pipelineInterleavedBuffer_;



    struct SingleTrackBuffer {
        std::vector<float> samples;
        int sampleRate = 48000;
        int channels = 2;
    };

    void setupAudioStream();

    // Audio Buffer State
    mutable std::recursive_mutex streamMutex_;
    std::mutex audioMutex_;
    std::vector<float> audioBuffer_;
    std::shared_ptr<SingleTrackBuffer> singleTrackSnapshot_;
    int audioSampleRate_ = 48000;
    int audioChannels_ = 2;
    std::atomic<int> streamSampleRate_{48000};
    std::atomic<size_t> playhead_{0};
    std::atomic<size_t> masterPlayhead_{0};
    std::atomic<bool> isPlaying_{false};
    std::atomic<bool> isExporting_{false};
    std::atomic<bool> isStopping_{false};
    std::atomic<bool> wantsPause_{false};
    std::atomic<uint64_t> streamGen_{0};
    std::shared_ptr<std::atomic<bool>> aliveToken_;
    std::atomic<int> audioCallbackInFlight_{0};
    std::mutex exportMutex_;
    std::atomic<float> exportProgress_{0.0f};
    int performanceMode_ = 1; // 1 = LowLatency
    int bufferSize_ = 0;
    int audioBackend_ = 0; // 0 = Oboe (Unspecified), 1 = AAudio, 2 = OpenSLES
    bool globalBypass_ = false;
    std::vector<float> scopeData_; 
    std::vector<float> vectorData_; 
    std::atomic<size_t> scopeIndex_{0}; 
    std::atomic<size_t> vectorIndex_{0}; 
    std::atomic<float> currentPeakL_{0.0f}; 
    std::atomic<float> currentPeakR_{0.0f}; 
    float currentRmsLSum_ = 0.0f; 
    float currentRmsRSum_ = 0.0f; 
    int rmsSampleCount_ = 0; 
    std::atomic<float> lastRmsL_{0.0f}; 
    std::atomic<float> lastRmsR_{0.0f}; 
    std::atomic<int> renderInterpolationPoints_{500};
    std::atomic<int> renderOversamplingFactor_{8};
    mutable std::mutex errorMutex_;
    std::string lastRenderError_ = "";

    struct RgbWaveformCache {
        const float* sourcePtr = nullptr;
        size_t totalFrames = 0;
        int sampleRate = 48000;
        int channels = 2;
        float fingerprint = 0.0f;
        int numBuckets = 0;
        std::vector<float> data; // numBuckets * 6: min, max, rms, r, g, b
    };
    mutable std::mutex rgbCacheMutex_;
    RgbWaveformCache rgbCache_;

    std::shared_ptr<CpuAffinityManager> cpuAffinityManager_;
};

