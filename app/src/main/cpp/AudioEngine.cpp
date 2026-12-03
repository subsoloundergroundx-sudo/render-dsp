#include "AudioEngine.h"
#include "AudioEngineManager.h"
#include <android/log.h>
#include <unordered_map>
#include <thread>
#include <chrono>
#include <cmath>
#include <algorithm>
#include <cstring>

#define TAG "AudioEngine"

AudioEngine::AudioEngine() {
    dspChain_ = std::make_shared<DspChain>();
    sidechainMatrix_ = std::make_shared<SidechainMatrix>();
    eq_ = std::make_shared<EqualizerMS>(); eq_->setId(0);
    comp_ = std::make_shared<RComp>(); comp_->setId(1);
    clipper_ = std::make_shared<FreeClipper>(); clipper_->setId(2);
    inflator_ = std::make_shared<SmartInflator>(); inflator_->setId(4);
    transientShaper_ = std::make_shared<TransientShaper>(); transientShaper_->setId(5);
    imager_ = std::make_shared<StereoImager>(); imager_->setId(6);
    fftX_ = std::make_shared<FftX>(); fftX_->setId(7);
    mbDynamics_ = std::make_shared<MultibandDynamics>(); mbDynamics_->setId(8);
    jsfx_ = std::make_shared<JsfxModule>(); jsfx_->setId(9);
    transientStereoEnhancer_ = std::make_shared<TransientStereoEnhancer>(); transientStereoEnhancer_->setId(10);
    multibandProcessor_ = std::make_shared<MultibandProcessor>(); multibandProcessor_->setId(11);
    irConvolver_ = std::make_shared<JamesConvolver>(); irConvolver_->setId(12);
    prismaticDyn_ = std::make_shared<PrismaticDyn>(); prismaticDyn_->setId(13);
    neuralTransient_ = std::make_shared<NeuralTransientTextureModule>(); neuralTransient_->setId(15);
    spiffTexture_ = std::make_shared<SpiffTextureModule>(); spiffTexture_->setId(16);
    vulfCompressor_ = std::make_shared<VulfCompressorModule>(); vulfCompressor_->setId(17);
    align_ = std::make_shared<AlignModule>(); align_->setId(18);
    ott_ = std::make_shared<OttModule>(); ott_->setId(19);
    tryCompress_ = std::make_shared<TryCompressModule>(); tryCompress_->setId(20);
    smartComp_ = std::make_shared<SmartCompModule>(); smartComp_->setId(21);
    blomDynamics_ = std::make_shared<BlomDynamicsModule>(); blomDynamics_->setId(22);
    ultimateComp_ = std::make_shared<ultimate_comp::UltimateComp>(); ultimateComp_->setId(23);
    adaptiveEq_ = std::make_shared<AdaptiveEqModule>(); adaptiveEq_->setId(24);
    puncherOne_ = std::make_shared<puncher::PuncherOneModule>(); puncherOne_->setId(25);
    intensify_ = std::make_shared<intensify::IntensifyModule>(); intensify_->setId(26);
    perfectEnds_ = std::make_shared<perfectends::PerfectEndsModule>(); perfectEnds_->setId(27);
    bloomMaxPro_ = std::make_shared<BloomMaxProModule>(); bloomMaxPro_->setId(28);
    fftAnalyzer_ = std::make_shared<FFTAnalyzer>(1024, audioSampleRate_);
    tonalBalanceAnalyzer_ = std::make_shared<TonalBalanceAnalyzer>(audioSampleRate_);
    tonalBalanceVisualizer_ = std::make_shared<TonalBalanceVisualizer>(64, static_cast<float>(audioSampleRate_));
    lookaheadBuffer_ = std::make_shared<LookaheadBuffer>(audioSampleRate_, 500.0f);
    cpuAffinityManager_ = std::make_shared<CpuAffinityManager>();
    dspChain_->setSidechainMatrix(sidechainMatrix_);
    aliveToken_ = std::make_shared<std::atomic<bool>>(true);
    pipelineInterleavedBuffer_.resize(16384 * 2, 0.0f);
    scopeData_.resize(512, 0.0f);
    vectorData_.resize(512, 0.0f);

    // Launch with Empty Master Chain: Zero audio processing until user adds modules or loads project
    eq_->setBypass(true);
    comp_->setBypass(true);
    clipper_->setBypass(true);
    inflator_->setBypass(true);
    transientShaper_->setBypass(true);
    imager_->setBypass(true);
    fftX_->setBypass(true);
    mbDynamics_->setBypass(true);
    jsfx_->setBypass(true);
    transientStereoEnhancer_->setBypass(true);
    multibandProcessor_->setBypass(true);
    irConvolver_->setBypass(true);
    prismaticDyn_->setBypass(true);
    neuralTransient_->setBypass(true);
    spiffTexture_->setBypass(true);
    vulfCompressor_->setBypass(true);
    align_->setBypass(true);
    ott_->setBypass(true);
    tryCompress_->setBypass(true);
    smartComp_->setBypass(true);
    blomDynamics_->setBypass(true);
    ultimateComp_->setBypass(true);
    adaptiveEq_->setBypass(true);
    puncherOne_->setBypass(true);
    intensify_->setBypass(true);
    perfectEnds_->setBypass(true);
    bloomMaxPro_->setBypass(true);

    dspChain_->addModule(eq_);
    dspChain_->addModule(comp_);
    dspChain_->addModule(clipper_);
    dspChain_->addModule(inflator_);
    dspChain_->addModule(transientShaper_);
    dspChain_->addModule(imager_);
    dspChain_->addModule(fftX_);
    dspChain_->addModule(mbDynamics_);
    dspChain_->addModule(jsfx_);
    dspChain_->addModule(transientStereoEnhancer_);
    dspChain_->addModule(multibandProcessor_);
    dspChain_->addModule(irConvolver_);
    dspChain_->addModule(prismaticDyn_);
    dspChain_->addModule(neuralTransient_);
    dspChain_->addModule(spiffTexture_);
    dspChain_->addModule(vulfCompressor_);
    dspChain_->addModule(align_);
    dspChain_->addModule(ott_);
    dspChain_->addModule(tryCompress_);
    dspChain_->addModule(smartComp_);
    dspChain_->addModule(blomDynamics_);
    dspChain_->addModule(ultimateComp_);
    dspChain_->addModule(adaptiveEq_);
    dspChain_->addModule(puncherOne_);
    dspChain_->addModule(intensify_);
    dspChain_->addModule(perfectEnds_);
    dspChain_->addModule(bloomMaxPro_);

    // Set initial chain order to EMPTY: zero processing until user adds modules
    dspChain_->setModuleOrder({});

    // Initialize default mixer tracks
    tracks_.push_back(std::make_shared<MixerTrack>(0, "Track 1 - Master Audio"));
    tracks_.push_back(std::make_shared<MixerTrack>(1, "Track 2 - Drums & Beats"));
    tracks_.push_back(std::make_shared<MixerTrack>(2, "Track 3 - Bass & Low End"));
    tracks_.push_back(std::make_shared<MixerTrack>(3, "Track 4 - Synths & FX"));
    auto initialSnapshot = std::make_shared<std::vector<std::shared_ptr<MixerTrack>>>(tracks_);
    std::atomic_store(&activeTracksSnapshot_, initialSnapshot);
}

AudioEngine::~AudioEngine() {
    if (aliveToken_) {
        aliveToken_->store(false, std::memory_order_release);
    }
    stop();
}

void AudioEngine::setupAudioStream() {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    if (stream_) {
        stop();
    }

    auto configureBuilder = [&](oboe::AudioStreamBuilder& builder, oboe::AudioApi api, oboe::PerformanceMode perfMode, int framesPerCb) {
        builder.setDirection(oboe::Direction::Output);
        builder.setUsage(oboe::Usage::Media);
        builder.setContentType(oboe::ContentType::Music);
        builder.setAudioApi(api);
        builder.setPerformanceMode(perfMode);
        builder.setSharingMode(oboe::SharingMode::Shared);
        if (framesPerCb > 0) {
            builder.setFramesPerDataCallback(framesPerCb);
        }
        builder.setFormat(oboe::AudioFormat::Float);
        builder.setChannelCount(2);
        if (audioSampleRate_ > 0) {
            builder.setSampleRate(audioSampleRate_);
            builder.setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium);
        }
        builder.setDataCallback(this);
        builder.setErrorCallback(this);
    };

    oboe::AudioApi api = oboe::AudioApi::Unspecified;
    if (audioBackend_ == 1) api = oboe::AudioApi::AAudio;
    else if (audioBackend_ == 2) api = oboe::AudioApi::OpenSLES;

    oboe::PerformanceMode mode = oboe::PerformanceMode::LowLatency;
    if (performanceMode_ == 0) mode = oboe::PerformanceMode::None;
    else if (performanceMode_ == 2) mode = oboe::PerformanceMode::PowerSaving;

    oboe::AudioStreamBuilder builder;
    configureBuilder(builder, api, mode, bufferSize_);

    oboe::Result result = builder.openStream(stream_);
    if (result != oboe::Result::OK) {
        __android_log_print(ANDROID_LOG_WARN, TAG, "Primary openStream failed (%s), retrying with default fallback", oboe::convertToText(result));
        stream_.reset();
        oboe::AudioStreamBuilder fallbackBuilder;
        configureBuilder(fallbackBuilder, oboe::AudioApi::Unspecified, oboe::PerformanceMode::None, 0);
        result = fallbackBuilder.openStream(stream_);
    }

    if (result != oboe::Result::OK) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "Failed to open stream: %s", oboe::convertToText(result));
        stream_.reset();
    } else if (stream_) {
        streamGen_.fetch_add(1, std::memory_order_acq_rel);
        int32_t framesPerBurst = stream_->getFramesPerBurst();
        if (framesPerBurst > 0 && bufferSize_ <= 0) {
            stream_->setBufferSizeInFrames(framesPerBurst * 2);
        }
        int streamSampleRate = stream_->getSampleRate();
        if (streamSampleRate > 0) {
            streamSampleRate_.store(streamSampleRate, std::memory_order_relaxed);
            dspChain_->setSampleRate(streamSampleRate);
            if (sidechainMatrix_) {
                sidechainMatrix_->setSampleRate(streamSampleRate);
            }
            if (fftAnalyzer_) {
                fftAnalyzer_->setSampleRate(streamSampleRate);
            }
            if (lookaheadBuffer_) {
                lookaheadBuffer_->setSampleRate(streamSampleRate);
            }
            if (spiffTexture_) {
                spiffTexture_->setSampleRate(streamSampleRate);
            }
            if (tonalBalanceAnalyzer_) {
                tonalBalanceAnalyzer_->initialize(streamSampleRate);
            }
            if (tonalBalanceVisualizer_) {
                tonalBalanceVisualizer_->initialize(64, static_cast<float>(streamSampleRate));
            }
        }
    }
}

bool AudioEngine::start() {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    isStopping_.store(false, std::memory_order_release);
    wantsPause_.store(false, std::memory_order_release);

    // Prepare the stream so hardware sample rate is negotiated, but avoid spinning
    // an active AudioTrack/AAudio callback loop while idle (isPlaying_ == false).
    if (!isPlaying_.load(std::memory_order_acquire)) {
        if (!stream_) {
            setupAudioStream();
        }
        return stream_ != nullptr;
    }

    if (stream_) {
        oboe::StreamState state = stream_->getState();
        if (state == oboe::StreamState::Started || state == oboe::StreamState::Starting) {
            return true;
        }
        if (state == oboe::StreamState::Open || state == oboe::StreamState::Paused || state == oboe::StreamState::Stopped) {
            oboe::Result res = stream_->start();
            if (res == oboe::Result::OK) return true;
        }
        stop();
        isStopping_.store(false, std::memory_order_release);
        wantsPause_.store(false, std::memory_order_release);
    }
    setupAudioStream();
    if (stream_) {
        oboe::Result result = stream_->start();
        if (result != oboe::Result::OK) {
            __android_log_print(ANDROID_LOG_ERROR, TAG, "Failed to start stream: %s", oboe::convertToText(result));
            return false;
        }
        return true;
    }
    return false;
}

void AudioEngine::stop() {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    isStopping_.store(true, std::memory_order_release);
    wantsPause_.store(true, std::memory_order_release);
    streamGen_.fetch_add(1, std::memory_order_acq_rel);
    if (stream_) {
        // Give onAudioReady a brief window to observe isStopping_ and return
        // DataCallbackResult::Stop cleanly before forcing stream_->stop().
        for (int w = 0; w < 80; ++w) {
            oboe::StreamState st = stream_->getState();
            if (st != oboe::StreamState::Started && st != oboe::StreamState::Starting &&
                audioCallbackInFlight_.load(std::memory_order_acquire) == 0) {
                break;
            }
            std::this_thread::sleep_for(std::chrono::milliseconds(1));
        }
        oboe::StreamState state = stream_->getState();
        if (state == oboe::StreamState::Starting || state == oboe::StreamState::Started ||
            state == oboe::StreamState::Pausing || state == oboe::StreamState::Flushing) {
            stream_->stop();
        }
        for (int w = 0; w < 100 && audioCallbackInFlight_.load(std::memory_order_acquire) > 0; ++w) {
            std::this_thread::sleep_for(std::chrono::milliseconds(1));
        }
        state = stream_->getState();
        if (state != oboe::StreamState::Closed && state != oboe::StreamState::Closing) {
            stream_->close();
        }
        stream_.reset();
    }
    if (lookaheadBuffer_) {
        lookaheadBuffer_->reset();
    }
    if (fftAnalyzer_) {
        fftAnalyzer_->reset();
    }
    wantsPause_.store(false, std::memory_order_release);
    isStopping_.store(false, std::memory_order_release);
}

void AudioEngine::pause() {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    wantsPause_.store(true, std::memory_order_release);
    if (stream_) {
        for (int w = 0; w < 80; ++w) {
            oboe::StreamState st = stream_->getState();
            if (st != oboe::StreamState::Started && st != oboe::StreamState::Starting &&
                audioCallbackInFlight_.load(std::memory_order_acquire) == 0) {
                break;
            }
            std::this_thread::sleep_for(std::chrono::milliseconds(1));
        }
        oboe::StreamState state = stream_->getState();
        if (state == oboe::StreamState::Started || state == oboe::StreamState::Starting) {
            stream_->pause();
        }
    }
}

void AudioEngine::resume() {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    wantsPause_.store(false, std::memory_order_release);
    isStopping_.store(false, std::memory_order_release);
    if (!isPlaying_.load(std::memory_order_acquire)) {
        return;
    }
    if (stream_) {
        oboe::StreamState state = stream_->getState();
        if (state == oboe::StreamState::Started || state == oboe::StreamState::Starting) {
            return;
        }
        if (state == oboe::StreamState::Paused || state == oboe::StreamState::Stopped || state == oboe::StreamState::Open) {
            if (stream_->start() == oboe::Result::OK) {
                return;
            }
        }
    }
    start();
}

bool AudioEngine::restart() {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    stop();
    return start();
}

bool AudioEngine::isStreamOpen() const {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    if (!stream_) return false;
    oboe::StreamState s = stream_->getState();
    return s != oboe::StreamState::Closed && s != oboe::StreamState::Closing && s != oboe::StreamState::Uninitialized;
}

bool AudioEngine::isStreamRunning() const {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    if (!stream_) return false;
    return stream_->getState() == oboe::StreamState::Started;
}

void AudioEngine::setLookaheadMs(float ms) {
    if (lookaheadBuffer_) {
        lookaheadBuffer_->setLookaheadMs(ms);
    }
}

float AudioEngine::getLookaheadMs() const {
    return lookaheadBuffer_ ? lookaheadBuffer_->getLookaheadMs() : 0.0f;
}

void AudioEngine::getCoreSpectrum(float* outSpectrum, int numBands) {
    if (fftAnalyzer_ && outSpectrum && numBands > 0) {
        fftAnalyzer_->getLogSpectrum(outSpectrum, numBands);
    }
}

void AudioEngine::getCoreSpectralTelemetry(float* outTelemetry) {
    if (!outTelemetry) return;
    if (fftAnalyzer_) {
        outTelemetry[0] = fftAnalyzer_->getSpectralCentroid();
        outTelemetry[1] = fftAnalyzer_->getSpectralFlux();
        outTelemetry[2] = fftAnalyzer_->getPeakFrequency();
        outTelemetry[3] = fftAnalyzer_->getSpectralEnergy();
        outTelemetry[4] = fftAnalyzer_->getSpectralFlatness();
        outTelemetry[5] = getLookaheadMs();
    } else {
        std::memset(outTelemetry, 0, 6 * sizeof(float));
    }
}

void AudioEngine::onErrorAfterClose(oboe::AudioStream *audioStream, oboe::Result error) {
    __android_log_print(ANDROID_LOG_WARN, TAG, "AudioStream error after close: %s", oboe::convertToText(error));
    if (isStopping_.load(std::memory_order_acquire) || !aliveToken_ || !aliveToken_->load(std::memory_order_acquire)) {
        return;
    }
    if (isPlaying_.load(std::memory_order_acquire) && !isExporting_.load(std::memory_order_acquire)) {
        auto alive = aliveToken_;
        uint64_t expectedGen = streamGen_.load(std::memory_order_acquire);
        std::thread([this, alive, expectedGen]() {
            std::this_thread::sleep_for(std::chrono::milliseconds(150));
            if (!alive->load(std::memory_order_acquire) || isStopping_.load(std::memory_order_acquire)) {
                return;
            }
            std::lock_guard<std::recursive_mutex> lock(streamMutex_);
            if (!alive->load(std::memory_order_acquire) || isStopping_.load(std::memory_order_acquire)) {
                return;
            }
            if (streamGen_.load(std::memory_order_acquire) != expectedGen) {
                return;
            }
            if (isPlaying_.load(std::memory_order_acquire) && !isExporting_.load(std::memory_order_acquire)) {
                start();
            }
        }).detach();
    }
}

bool AudioEngine::onError(oboe::AudioStream *audioStream, oboe::Result error) {
    __android_log_print(ANDROID_LOG_WARN, TAG, "AudioStream error: %s", oboe::convertToText(error));
    return false; // Return false so Oboe properly stops/closes the stream and calls onErrorAfterClose
}

bool AudioEngine::loadAudioFile(const std::string& path) {
    bool wasPlaying = isPlaying_.load();
    isPlaying_ = false;
    
    std::vector<float> newBuffer;
    int newSampleRate = 48000;
    int newChannels = 2;
    
    bool success = AudioFileManager::loadFile(path, newBuffer, newSampleRate, newChannels);
    if (success) {
        int activeStreamSr = newSampleRate;
        {
            std::lock_guard<std::recursive_mutex> sLock(streamMutex_);
            if (stream_ && stream_->getSampleRate() > 0) {
                activeStreamSr = stream_->getSampleRate();
            }
        }
        {
            std::lock_guard<std::mutex> lock(audioMutex_);
            audioBuffer_ = newBuffer;
            audioSampleRate_ = newSampleRate;
            audioChannels_ = newChannels;
            playhead_ = 0;

            auto clip = std::make_shared<SingleTrackBuffer>();
            clip->samples = audioBuffer_;
            clip->sampleRate = newSampleRate;
            clip->channels = newChannels;
            std::atomic_store(&singleTrackSnapshot_, clip);

            dspChain_->setSampleRate(activeStreamSr);
        }
        {
            std::lock_guard<std::mutex> lock(mixerMutex_);
            if (!tracks_.empty()) {
                tracks_[0]->audioBuffer = std::move(newBuffer);
                tracks_[0]->sampleRate = newSampleRate;
                tracks_[0]->channels = newChannels;
                tracks_[0]->playhead.store(0, std::memory_order_relaxed);
                auto newSnapshot = std::make_shared<std::vector<std::shared_ptr<MixerTrack>>>(tracks_);
                std::atomic_store(&activeTracksSnapshot_, newSnapshot);
            }
        }
        __android_log_print(ANDROID_LOG_INFO, TAG, "Loaded audio file successfully: %zu samples, %d Hz, %d ch", audioBuffer_.size(), audioSampleRate_, audioChannels_);
    }
    
    if (wasPlaying) {
        isPlaying_ = true;
        std::lock_guard<std::recursive_mutex> sLock(streamMutex_);
        if (!stream_ || !isStreamRunning()) start();
    }
    return success;
}

bool AudioEngine::exportAudioFile(const std::string& path, int targetSampleRate, int bitDepth) {
    std::lock_guard<std::mutex> exportLock(exportMutex_);
    exportProgress_.store(0.0f, std::memory_order_relaxed);
    isExporting_.store(true, std::memory_order_release);

    bool wasPlaying = isPlaying_.load(std::memory_order_acquire);
    isPlaying_.store(false, std::memory_order_release);

    bool wasStreamStarted = false;
    wantsPause_.store(true, std::memory_order_release);
    {
        std::lock_guard<std::recursive_mutex> sLock(streamMutex_);
        if (stream_ && stream_->getState() == oboe::StreamState::Started) {
            wasStreamStarted = true;
            for (int w = 0; w < 80; ++w) {
                oboe::StreamState st = stream_->getState();
                if (st != oboe::StreamState::Started &&
                    audioCallbackInFlight_.load(std::memory_order_acquire) == 0) {
                    break;
                }
                std::this_thread::sleep_for(std::chrono::milliseconds(1));
            }
            if (stream_->getState() == oboe::StreamState::Started) {
                stream_->pause();
            }
        }
    }

    // Wait for any in-flight real-time callback to exit cleanly before touching DSP state
    for (int w = 0; w < 100 && audioCallbackInFlight_.load(std::memory_order_acquire) > 0; ++w) {
        std::this_thread::sleep_for(std::chrono::milliseconds(1));
    }

    int playbackSampleRate = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
    {
        std::lock_guard<std::recursive_mutex> sLock(streamMutex_);
        if (stream_ && stream_->getSampleRate() > 0) {
            playbackSampleRate = stream_->getSampleRate();
        }
    }

    struct SavedModuleExportState {
        std::shared_ptr<DspModule> mod;
        int pluginId = -1;
        int prevOs = 1;
        int prevNeuralFft = 1024;
        float prevNeuralLookahead = 10.0f;
    };
    std::vector<SavedModuleExportState> savedExportStates;
    auto trackSnapshot = std::atomic_load(&activeTracksSnapshot_);

    auto collectModuleState = [&](const std::shared_ptr<DspModule>& m) {
        if (!m) return;
        for (const auto& existing : savedExportStates) {
            if (existing.mod.get() == m.get()) return;
        }
        int pid = m->getId();
        if (auto inf = std::dynamic_pointer_cast<SmartInflator>(m)) {
            savedExportStates.push_back({m, 4, inf->getOversampling(), 1024, 10.0f});
        } else if (auto fx = std::dynamic_pointer_cast<FftX>(m)) {
            savedExportStates.push_back({m, 7, fx->getOversampling(), 1024, 10.0f});
        } else if (auto ntt = std::dynamic_pointer_cast<NeuralTransientTextureModule>(m)) {
            auto cfg = ntt->getConfig();
            savedExportStates.push_back({m, 15, cfg.oversampleFactor, cfg.fftSize, cfg.lookaheadMs});
        } else if (auto vulf = std::dynamic_pointer_cast<VulfCompressorModule>(m)) {
            savedExportStates.push_back({m, 17, vulf->getOversampling(), 1024, 10.0f});
        } else if (auto aln = std::dynamic_pointer_cast<AlignModule>(m)) {
            savedExportStates.push_back({m, 18, 1, 1024, 10.0f});
        } else if (auto bmp = std::dynamic_pointer_cast<BloomMaxProModule>(m)) {
            savedExportStates.push_back({m, 28, bmp->getHqRenderMode() ? 1 : 0, 1024, 10.0f});
        }
    };

    collectModuleState(inflator_);
    collectModuleState(fftX_);
    collectModuleState(neuralTransient_);
    collectModuleState(vulfCompressor_);
    collectModuleState(align_);
    collectModuleState(bloomMaxPro_);
    if (dspChain_) {
        for (const auto& m : dspChain_->getModules()) collectModuleState(m);
    }
    if (trackSnapshot) {
        for (const auto& trk : *trackSnapshot) {
            if (trk && trk->dspChain) {
                for (const auto& m : trk->dspChain->getModules()) collectModuleState(m);
            }
        }
    }

    struct ExportScopeGuard {
        AudioEngine* engine;
        std::shared_ptr<std::vector<std::shared_ptr<MixerTrack>>> tracks;
        std::vector<SavedModuleExportState> savedStates;
        int playbackSr;
        bool wasPlaying;
        bool wasStreamStarted;

        ~ExportScopeGuard() {
            for (const auto& st : savedStates) {
                if (!st.mod) continue;
                if (st.pluginId == 4) {
                    if (auto inf = std::dynamic_pointer_cast<SmartInflator>(st.mod)) inf->setOversampling(st.prevOs);
                } else if (st.pluginId == 7) {
                    if (auto fx = std::dynamic_pointer_cast<FftX>(st.mod)) fx->setOversampling(st.prevOs);
                } else if (st.pluginId == 15) {
                    if (auto ntt = std::dynamic_pointer_cast<NeuralTransientTextureModule>(st.mod)) {
                        ntt->setOfflineRenderMode(false, st.prevOs);
                        ntt->setFftSize(st.prevNeuralFft);
                        ntt->setLookaheadMs(st.prevNeuralLookahead);
                    }
                } else if (st.pluginId == 17) {
                    if (auto vulf = std::dynamic_pointer_cast<VulfCompressorModule>(st.mod)) vulf->setOversampling(st.prevOs);
                } else if (st.pluginId == 18) {
                    if (auto aln = std::dynamic_pointer_cast<AlignModule>(st.mod)) aln->setOfflineRenderMode(false, 1);
                } else if (st.pluginId == 28) {
                    if (auto bmp = std::dynamic_pointer_cast<BloomMaxProModule>(st.mod)) bmp->setOfflineRenderMode(false);
                }
            }

            if (engine->dspChain_) {
                engine->dspChain_->setSampleRate(playbackSr);
                engine->dspChain_->reset();
            }
            if (engine->sidechainMatrix_) {
                engine->sidechainMatrix_->setSampleRate(playbackSr);
            }
            if (tracks) {
                for (const auto& trk : *tracks) {
                    if (trk && trk->dspChain) {
                        trk->dspChain->setSampleRate(playbackSr);
                        trk->dspChain->reset();
                    }
                }
            }

            engine->isExporting_.store(false, std::memory_order_release);
            engine->wantsPause_.store(false, std::memory_order_release);
            if (wasPlaying) {
                engine->isPlaying_.store(true, std::memory_order_release);
            }
            if (wasPlaying || wasStreamStarted) {
                std::lock_guard<std::recursive_mutex> sLock(engine->streamMutex_);
                if (engine->stream_) {
                    oboe::StreamState st = engine->stream_->getState();
                    if (st == oboe::StreamState::Paused || st == oboe::StreamState::Stopped || st == oboe::StreamState::Open) {
                        engine->stream_->start();
                    }
                }
            }
        }
    } guard{
        this,
        trackSnapshot,
        savedExportStates,
        playbackSampleRate,
        wasPlaying,
        wasStreamStarted
    };

    std::vector<float> processBuffer;
    int srcSampleRate = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
    int srcChannels = 2;

    bool hasMultiTrack = false;
    bool anySolo = false;
    size_t maxTrackFrames = 0;

    if (trackSnapshot && !trackSnapshot->empty()) {
        bool foundFirstTrackSr = false;
        for (const auto& trk : *trackSnapshot) {
            if (!trk->audioBuffer.empty()) {
                hasMultiTrack = true;
                if (!foundFirstTrackSr && trk->sampleRate > 0) {
                    srcSampleRate = trk->sampleRate;
                    foundFirstTrackSr = true;
                }
                size_t ch = static_cast<size_t>(trk->channels > 0 ? trk->channels : 2);
                size_t tf = trk->audioBuffer.size() / ch;
                if (tf > maxTrackFrames) maxTrackFrames = tf;
            }
            if (trk->soloed.load(std::memory_order_relaxed)) {
                anySolo = true;
            }
        }
    }

    if (!hasMultiTrack) {
        std::lock_guard<std::mutex> lock(audioMutex_);
        if (audioBuffer_.empty()) {
            std::lock_guard<std::mutex> errLock(errorMutex_);
            lastRenderError_ = "RenderError: Input audio buffer and mixer tracks are empty";
            return false;
        }
        processBuffer = audioBuffer_;
        srcSampleRate = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
        srcChannels = audioChannels_ > 0 ? audioChannels_ : 2;

        // Convert mono input buffer to stereo interleaved for safe DSP processing
        if (srcChannels == 1 && !processBuffer.empty()) {
            std::vector<float> stereoBuffer(processBuffer.size() * 2);
            for (size_t i = 0; i < processBuffer.size(); ++i) {
                stereoBuffer[i * 2] = processBuffer[i];
                stereoBuffer[i * 2 + 1] = processBuffer[i];
            }
            processBuffer = std::move(stereoBuffer);
            srcChannels = 2;
        }
    }

    exportProgress_.store(0.05f, std::memory_order_relaxed);

    int finalSampleRate = (targetSampleRate > 0) ? targetSampleRate : srcSampleRate;

    // Shine MP3 encoder supports up to 48000 Hz (MPEG1: 32k, 44.1k, 48k)
    std::string ext;
    size_t dotPos = path.find_last_of('.');
    if (dotPos != std::string::npos) {
        ext = path.substr(dotPos + 1);
        std::transform(ext.begin(), ext.end(), ext.begin(), ::tolower);
    }
    if (ext == "mp3" && finalSampleRate > 48000) {
        finalSampleRate = (finalSampleRate % 44100 == 0) ? 44100 : 48000;
    }

    // Apply exact user-selected Offline Oversampling (1x, 2x, 4x, or 8x) across primaries and cloned modules
    int osFactor = renderOversamplingFactor_.load(std::memory_order_relaxed);
    if (osFactor <= 1) osFactor = 1;
    else if (osFactor <= 2) osFactor = 2;
    else if (osFactor <= 4) osFactor = 4;
    else osFactor = 8;

    for (const auto& st : savedExportStates) {
        if (!st.mod) continue;
        if (st.pluginId == 4) {
            if (auto inf = std::dynamic_pointer_cast<SmartInflator>(st.mod)) inf->setOversampling(osFactor);
        } else if (st.pluginId == 7) {
            if (auto fx = std::dynamic_pointer_cast<FftX>(st.mod)) fx->setOversampling(osFactor);
        } else if (st.pluginId == 15) {
            if (auto ntt = std::dynamic_pointer_cast<NeuralTransientTextureModule>(st.mod)) ntt->setOfflineRenderMode(osFactor > 1, osFactor);
        } else if (st.pluginId == 17) {
            if (auto vulf = std::dynamic_pointer_cast<VulfCompressorModule>(st.mod)) vulf->setOversampling(std::min(osFactor, 4));
        } else if (st.pluginId == 18) {
            if (auto aln = std::dynamic_pointer_cast<AlignModule>(st.mod)) aln->setOfflineRenderMode(osFactor > 1, osFactor);
        } else if (st.pluginId == 28) {
            if (auto bmp = std::dynamic_pointer_cast<BloomMaxProModule>(st.mod)) bmp->setOfflineRenderMode(true);
        }
    }

    const int BLOCK_SIZE = 1024;
    if (dspChain_) {
        dspChain_->setSampleRate(srcSampleRate);
        dspChain_->reset();
    }
    if (sidechainMatrix_) {
        sidechainMatrix_->setSampleRate(srcSampleRate);
    }

    if (hasMultiTrack && trackSnapshot && maxTrackFrames > 0) {
        // Prepare per-track stereo buffers resampled to srcSampleRate when track rates differ
        struct ExportTrackWork {
            std::shared_ptr<MixerTrack> trk;
            std::vector<float> convertedStereo;
            const float* stereoPtr = nullptr;
            size_t totalFrames = 0;
        };

        std::vector<ExportTrackWork> trackWorks;
        trackWorks.reserve(trackSnapshot->size());
        maxTrackFrames = 0;

        for (const auto& trk : *trackSnapshot) {
            ExportTrackWork work;
            work.trk = trk;
            if (trk && !trk->audioBuffer.empty()) {
                int ch = trk->channels > 0 ? trk->channels : 2;
                int trkSr = trk->sampleRate > 0 ? trk->sampleRate : srcSampleRate;
                size_t inFrames = trk->audioBuffer.size() / static_cast<size_t>(ch);

                if (trk->dspChain) {
                    trk->dspChain->setSampleRate(srcSampleRate);
                    trk->dspChain->reset();
                }

                if (trkSr != srcSampleRate && inFrames > 1) {
                    double ratio = static_cast<double>(trkSr) / static_cast<double>(srcSampleRate);
                    size_t outFrames = static_cast<size_t>(std::max<double>(1.0, std::round(inFrames / ratio)));
                    work.convertedStereo.resize(outFrames * 2, 0.0f);
                    const float* src = trk->audioBuffer.data();
                    for (size_t i = 0; i < outFrames; ++i) {
                        double pos = i * ratio;
                        size_t idx0 = std::min(static_cast<size_t>(pos), inFrames - 1);
                        double frac = pos - idx0;
                        size_t idx1 = std::min(idx0 + 1, inFrames - 1);
                        float l0 = src[idx0 * ch];
                        float l1 = src[idx1 * ch];
                        float r0 = (ch >= 2) ? src[idx0 * ch + 1] : l0;
                        float r1 = (ch >= 2) ? src[idx1 * ch + 1] : l1;
                        work.convertedStereo[i * 2] = static_cast<float>(l0 + (l1 - l0) * frac);
                        work.convertedStereo[i * 2 + 1] = static_cast<float>(r0 + (r1 - r0) * frac);
                    }
                    work.stereoPtr = work.convertedStereo.data();
                    work.totalFrames = outFrames;
                } else if (ch != 2) {
                    work.convertedStereo.resize(inFrames * 2, 0.0f);
                    const float* src = trk->audioBuffer.data();
                    for (size_t i = 0; i < inFrames; ++i) {
                        float l = src[i * ch];
                        float r = (ch >= 2) ? src[i * ch + 1] : l;
                        work.convertedStereo[i * 2] = l;
                        work.convertedStereo[i * 2 + 1] = r;
                    }
                    work.stereoPtr = work.convertedStereo.data();
                    work.totalFrames = inFrames;
                } else {
                    work.stereoPtr = trk->audioBuffer.data();
                    work.totalFrames = inFrames;
                }

                if (work.totalFrames > maxTrackFrames) {
                    maxTrackFrames = work.totalFrames;
                }
            }
            trackWorks.push_back(std::move(work));
        }

        if (maxTrackFrames == 0) {
            std::lock_guard<std::mutex> errLock(errorMutex_);
            lastRenderError_ = "RenderError: Mixer tracks contain zero frames";
            return false;
        }

        // Render All Multitrack Mixer Tracks with Block-by-Block Sidechain Feeding
        processBuffer.resize(maxTrackFrames * 2, 0.0f);
        std::vector<float> blockMix(BLOCK_SIZE * 2, 0.0f);
        std::vector<float> blockTrkAudio(BLOCK_SIZE * 2, 0.0f);

        for (size_t f = 0; f < maxTrackFrames; f += BLOCK_SIZE) {
            int framesToProcess = static_cast<int>(std::min(static_cast<size_t>(BLOCK_SIZE), maxTrackFrames - f));
            std::fill(blockMix.begin(), blockMix.begin() + framesToProcess * 2, 0.0f);

            int trkIdx = 0;
            for (const auto& work : trackWorks) {
                const auto& trk = work.trk;
                if (!trk || !work.stereoPtr || work.totalFrames == 0) {
                    trkIdx++;
                    continue;
                }
                std::fill(blockTrkAudio.begin(), blockTrkAudio.begin() + framesToProcess * 2, 0.0f);

                float vol = trk->volume.load(std::memory_order_relaxed);
                float panVal = trk->pan.load(std::memory_order_relaxed);
                float panAngle = (panVal + 1.0f) * 0.25f * 3.141592653589793f;
                float gainL = std::cos(panAngle) * 1.41421356f * vol;
                float gainR = std::sin(panAngle) * 1.41421356f * vol;

                const float* src = work.stereoPtr;
                for (int i = 0; i < framesToProcess; ++i) {
                    size_t framePos = f + i;
                    if (framePos < work.totalFrames) {
                        blockTrkAudio[i * 2] = src[framePos * 2] * gainL;
                        blockTrkAudio[i * 2 + 1] = src[framePos * 2 + 1] * gainR;
                    }
                }

                // Process per-track DSP slots before mixing and sidechain routing
                if (trk->dspChain && !globalBypass_) {
                    trk->dspChain->process(blockTrkAudio.data(), framesToProcess);
                }

                // Feed Sidechain Matrix for this track (even if muted)
                if (sidechainMatrix_) {
                    sidechainMatrix_->setTrackAudio(trkIdx, blockTrkAudio.data(), framesToProcess);
                    sidechainMatrix_->setTrackAudio(trk->id, blockTrkAudio.data(), framesToProcess);
                }

                // Accumulate to master mix if active
                bool isMuted = trk->muted.load(std::memory_order_relaxed);
                bool isSoloed = trk->soloed.load(std::memory_order_relaxed);
                if (!isMuted && (!anySolo || isSoloed)) {
                    for (int i = 0; i < framesToProcess * 2; ++i) {
                        blockMix[i] += blockTrkAudio[i];
                    }
                }
                trkIdx++;
            }

            // Process through Master DSP Chain
            if (dspChain_ && !globalBypass_) {
                dspChain_->process(blockMix.data(), framesToProcess);
            }

            // Copy to processBuffer
            std::memcpy(&processBuffer[f * 2], blockMix.data(), framesToProcess * 2 * sizeof(float));

            if (f % (BLOCK_SIZE * 4) == 0) {
                exportProgress_.store(0.05f + 0.75f * ((float)f / (float)maxTrackFrames), std::memory_order_relaxed);
            }
        }
    } else {
        // Single File Processing
        int numFrames = static_cast<int>(processBuffer.size() / srcChannels);
        if (dspChain_ && !globalBypass_) {
            for (int i = 0; i < numFrames; i += BLOCK_SIZE) {
                int framesToProcess = std::min(BLOCK_SIZE, numFrames - i);
                if (sidechainMatrix_) {
                    sidechainMatrix_->setTrackAudio(0, &processBuffer[i * srcChannels], framesToProcess);
                }
                dspChain_->process(&processBuffer[i * srcChannels], framesToProcess);

                if (i % (BLOCK_SIZE * 4) == 0) {
                    exportProgress_.store(0.05f + 0.75f * ((float)i / (float)numFrames), std::memory_order_relaxed);
                }
            }
        }
    }

    exportProgress_.store(0.85f, std::memory_order_relaxed);

    // High-Performance Bandlimited Windowed-Sinc Resampler (Studio Mastering Grade)
    std::vector<float> finalBuffer;
    int srcTotalFrames = static_cast<int>(processBuffer.size() / srcChannels);
    if (finalSampleRate != srcSampleRate && srcTotalFrames > 0) {
        double ratio = (double)srcSampleRate / (double)finalSampleRate;
        int inFrames = srcTotalFrames;
        int outFrames = static_cast<int>(std::round(inFrames / ratio));
        if (outFrames <= 0) outFrames = 1;
        finalBuffer.resize(static_cast<size_t>(outFrames) * srcChannels);

        // Precompute Polyphase Windowed-Sinc Table scaled by user interpolationPoints setting
        int interpPts = std::clamp(renderInterpolationPoints_.load(std::memory_order_relaxed), 64, 512);
        const int NUM_PHASES = 512;
        const int TAPS = std::clamp((interpPts / 8) * 2, 16, 64);
        const int HALF_TAPS = TAPS / 2;
        std::vector<float> sincTable(NUM_PHASES * TAPS, 0.0f);

        // Bandlimited cutoff frequency: prevent aliasing foldback when downsampling or upsampling
        double fc = (finalSampleRate < srcSampleRate) ? (0.45 * (double)finalSampleRate / (double)srcSampleRate) : 0.45;

        for (int p = 0; p < NUM_PHASES; ++p) {
            double frac = (double)p / (double)NUM_PHASES;
            double sumWeights = 0.0;
            float* phaseRow = &sincTable[p * TAPS];

            for (int k = 0; k < TAPS; ++k) {
                double t = (double)(k - (HALF_TAPS - 1)) - frac;
                double x = 2.0 * M_PI * fc * t;
                double sincVal = (std::abs(t) < 1e-7) ? (2.0 * fc) : (std::sin(x) / (M_PI * t));

                // 4-term Blackman-Harris window for maximum spectral purity
                double phi = 2.0 * M_PI * k / (double)(TAPS - 1);
                double win = 0.35875 - 0.48829 * std::cos(phi) + 0.14128 * std::cos(2.0 * phi) - 0.01168 * std::cos(3.0 * phi);

                double w = sincVal * win;
                phaseRow[k] = static_cast<float>(w);
                sumWeights += w;
            }

            // Normalize unity gain across each phase
            if (std::abs(sumWeights) > 1e-9) {
                float inv = static_cast<float>(1.0 / sumWeights);
                for (int k = 0; k < TAPS; ++k) {
                    phaseRow[k] *= inv;
                }
            }
        }

        // Fast Inner Convolver with zero transcendental functions in the audio loop
        for (int i = 0; i < outFrames; ++i) {
            double inIndex = i * ratio;
            int centerIdx = static_cast<int>(inIndex);
            double frac = inIndex - centerIdx;
            int phaseIdx = std::clamp(static_cast<int>(frac * NUM_PHASES), 0, NUM_PHASES - 1);
            const float* __restrict kernel = &sincTable[phaseIdx * TAPS];
            int startIdx = centerIdx - (HALF_TAPS - 1);

            if (srcChannels == 2) {
                float sumL = 0.0f;
                float sumR = 0.0f;
                for (int k = 0; k < TAPS; ++k) {
                    int sampleIdx = startIdx + k;
                    if (sampleIdx >= 0 && sampleIdx < inFrames) {
                        float w = kernel[k];
                        sumL += processBuffer[sampleIdx * 2] * w;
                        sumR += processBuffer[sampleIdx * 2 + 1] * w;
                    }
                }
                finalBuffer[i * 2]     = sumL;
                finalBuffer[i * 2 + 1] = sumR;
            } else {
                for (int c = 0; c < srcChannels; ++c) {
                    float sum = 0.0f;
                    for (int k = 0; k < TAPS; ++k) {
                        int sampleIdx = startIdx + k;
                        if (sampleIdx >= 0 && sampleIdx < inFrames) {
                            sum += processBuffer[sampleIdx * srcChannels + c] * kernel[k];
                        }
                    }
                    finalBuffer[i * srcChannels + c] = sum;
                }
            }

            if ((i & 0x7FFF) == 0) {
                exportProgress_.store(0.85f + 0.10f * ((float)i / (float)outFrames), std::memory_order_relaxed);
            }
        }
    } else {
        finalBuffer = std::move(processBuffer);
    }

    // Final NaN/Inf sanitization before writing file
    for (float& s : finalBuffer) {
        if (!std::isfinite(s)) s = 0.0f;
    }

    exportProgress_.store(0.95f, std::memory_order_relaxed);

    bool success = AudioFileManager::saveAudio(path, finalBuffer, finalSampleRate, srcChannels, bitDepth);
    if (!success) {
        std::lock_guard<std::mutex> errLock(errorMutex_);
        lastRenderError_ = "RenderError: Failed to write audio file (" + path + ") to storage";
        return false;
    }

    {
        std::lock_guard<std::mutex> errLock(errorMutex_);
        lastRenderError_ = "";
    }

    exportProgress_.store(1.0f, std::memory_order_relaxed);
    return true;
}

void AudioEngine::setBufferSize(int size) {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    if (bufferSize_ == size && stream_) return;
    bufferSize_ = size;
    bool wasRunning = isStreamRunning() || isPlaying_.load(std::memory_order_acquire);
    stop();
    setupAudioStream();
    if (stream_ && wasRunning) stream_->start();
}

void AudioEngine::setGlobalBypass(bool bypass) {
    globalBypass_ = bypass;
}

void AudioEngine::setPerformanceMode(int mode) {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    if (performanceMode_ == mode && stream_) return;
    performanceMode_ = mode;
    bool wasRunning = isStreamRunning() || isPlaying_.load(std::memory_order_acquire);
    stop();
    setupAudioStream();
    if (stream_ && wasRunning) stream_->start();
}

void AudioEngine::setAudioBackend(int backend) {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    if (audioBackend_ == backend && stream_) return;
    audioBackend_ = backend;
    bool wasRunning = isStreamRunning() || isPlaying_.load(std::memory_order_acquire);
    stop();
    setupAudioStream();
    if (stream_ && wasRunning) stream_->start();
}

void AudioEngine::configureAudioStream(int backend, int mode, int bufferSize) {
    std::lock_guard<std::recursive_mutex> lock(streamMutex_);
    if (audioBackend_ == backend && performanceMode_ == mode && bufferSize_ == bufferSize && stream_) {
        return;
    }
    audioBackend_ = backend;
    performanceMode_ = mode;
    bufferSize_ = bufferSize;
    bool wasRunning = isStreamRunning() || isPlaying_.load(std::memory_order_acquire);
    stop();
    setupAudioStream();
    if (stream_ && wasRunning) stream_->start();
}

void AudioEngine::setPlaying(bool playing) {
    isPlaying_.store(playing, std::memory_order_release);
    if (playing) {
        wantsPause_.store(false, std::memory_order_release);
        std::lock_guard<std::recursive_mutex> lock(streamMutex_);
        if (!isStreamRunning()) {
            start();
        }
    } else {
        wantsPause_.store(true, std::memory_order_release);
    }
}

void AudioEngine::setPlaybackPosition(float progress) {
    float clamped = std::clamp(progress, 0.0f, 1.0f);
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    size_t maxTrackFrames = 0;
    if (snapshot) {
        for (auto& trk : *snapshot) {
            if (!trk->audioBuffer.empty()) {
                int ch = trk->channels > 0 ? trk->channels : 2;
                size_t tf = trk->audioBuffer.size() / static_cast<size_t>(ch);
                if (tf > maxTrackFrames) maxTrackFrames = tf;
                trk->playhead.store(static_cast<size_t>(clamped * tf), std::memory_order_relaxed);
            }
        }
    }
    auto clipSnapshot = std::atomic_load(&singleTrackSnapshot_);
    if (clipSnapshot && !clipSnapshot->samples.empty()) {
        int ch = clipSnapshot->channels > 0 ? clipSnapshot->channels : 2;
        size_t totalFrames = clipSnapshot->samples.size() / ch;
        if (totalFrames > maxTrackFrames) maxTrackFrames = totalFrames;
        playhead_.store(static_cast<size_t>(clamped * totalFrames), std::memory_order_relaxed);
    }
    masterPlayhead_.store(static_cast<size_t>(clamped * maxTrackFrames), std::memory_order_relaxed);
}

float AudioEngine::getPlaybackPosition() const {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    size_t maxTrackFrames = 0;
    if (snapshot && !snapshot->empty()) {
        for (const auto& trk : *snapshot) {
            if (!trk->audioBuffer.empty()) {
                int ch = trk->channels > 0 ? trk->channels : 2;
                size_t tf = trk->audioBuffer.size() / static_cast<size_t>(ch);
                if (tf > maxTrackFrames) maxTrackFrames = tf;
            }
        }
    }
    if (maxTrackFrames > 0) {
        size_t mph = masterPlayhead_.load(std::memory_order_relaxed);
        return static_cast<float>(mph) / maxTrackFrames;
    }
    auto clipSnapshot = std::atomic_load(&singleTrackSnapshot_);
    if (clipSnapshot && !clipSnapshot->samples.empty()) {
        int ch = clipSnapshot->channels > 0 ? clipSnapshot->channels : 2;
        size_t totalFrames = clipSnapshot->samples.size() / ch;
        if (totalFrames == 0) return 0.0f;
        return static_cast<float>(playhead_.load(std::memory_order_relaxed)) / totalFrames;
    }
    return 0.0f;
}

oboe::DataCallbackResult AudioEngine::onAudioReady(oboe::AudioStream *audioStream, void *audioData, int32_t numFrames) {
    if (!audioData || numFrames <= 0) {
        return oboe::DataCallbackResult::Continue;
    }

    struct CallbackInFlightGuard {
        std::atomic<int>& counter;
        explicit CallbackInFlightGuard(std::atomic<int>& c) : counter(c) {
            counter.fetch_add(1, std::memory_order_acq_rel);
        }
        ~CallbackInFlightGuard() {
            counter.fetch_sub(1, std::memory_order_acq_rel);
        }
    } inFlightGuard(audioCallbackInFlight_);

    const int activeSr = streamSampleRate_.load(std::memory_order_relaxed);
    if (cpuAffinityManager_) {
        cpuAffinityManager_->onAudioCallbackBegin(numFrames, activeSr);
    }

    float *floatData = static_cast<float *>(audioData);

    if (isStopping_.load(std::memory_order_acquire) || wantsPause_.load(std::memory_order_acquire) ||
        isExporting_.load(std::memory_order_acquire) || !isPlaying_.load(std::memory_order_acquire)) {
        memset(floatData, 0, numFrames * 2 * sizeof(float));
        if (cpuAffinityManager_) {
            cpuAffinityManager_->onAudioCallbackEnd();
        }
        return oboe::DataCallbackResult::Stop;
    }

    auto trackSnapshot = std::atomic_load(&activeTracksSnapshot_);
    auto clipSnapshot = std::atomic_load(&singleTrackSnapshot_);
    bool hasMultiTrack = false;
    bool anySolo = false;
    size_t maxTrackFrames = 0;
    if (trackSnapshot && !trackSnapshot->empty()) {
        for (const auto& trk : *trackSnapshot) {
            if (!trk->audioBuffer.empty()) {
                hasMultiTrack = true;
                int ch = trk->channels > 0 ? trk->channels : 2;
                size_t tf = trk->audioBuffer.size() / static_cast<size_t>(ch);
                if (tf > maxTrackFrames) maxTrackFrames = tf;
            }
            if (trk->soloed.load(std::memory_order_relaxed)) {
                anySolo = true;
            }
        }
    }

    bool hasSingleClip = (clipSnapshot && !clipSnapshot->samples.empty());
    if (!hasMultiTrack && !hasSingleClip) {
        memset(floatData, 0, numFrames * 2 * sizeof(float));
        if (cpuAffinityManager_) {
            cpuAffinityManager_->onAudioCallbackEnd();
        }
        return oboe::DataCallbackResult::Continue;
    }

    memset(floatData, 0, numFrames * 2 * sizeof(float));

    if (hasMultiTrack && trackSnapshot && maxTrackFrames > 0) {
        constexpr int MAX_TRK_STACK = 4096;
        float stackTrkAudio[MAX_TRK_STACK * 2];
        float* trkAudioPtr = stackTrkAudio;
        int32_t framesToRender = numFrames;
        if (numFrames > MAX_TRK_STACK) {
            if (static_cast<size_t>(numFrames) * 2 <= pipelineInterleavedBuffer_.size()) {
                trkAudioPtr = pipelineInterleavedBuffer_.data();
            } else {
                framesToRender = MAX_TRK_STACK;
            }
        }

        size_t masterPh = masterPlayhead_.load(std::memory_order_relaxed);

        int trkIndex = 0;
        for (auto& trk : *trackSnapshot) {
            if (trk->audioBuffer.empty()) {
                trkIndex++;
                continue;
            }

            float vol = trk->volume.load(std::memory_order_relaxed);
            float panVal = trk->pan.load(std::memory_order_relaxed); // -1.0 to +1.0
            float panAngle = (panVal + 1.0f) * 0.25f * 3.141592653589793f;
            float gainL = std::cos(panAngle) * 1.41421356f * vol;
            float gainR = std::sin(panAngle) * 1.41421356f * vol;

            int ch = trk->channels > 0 ? trk->channels : 2;
            size_t totalTrkFrames = trk->audioBuffer.size() / static_cast<size_t>(ch);
            bool looping = trk->looping.load(std::memory_order_relaxed);
            float trkPeakL = 0.0f;
            float trkPeakR = 0.0f;
            const float* src = trk->audioBuffer.data();

            bool isMuted = trk->muted.load(std::memory_order_relaxed);
            bool isSoloed = trk->soloed.load(std::memory_order_relaxed);
            bool shouldAudible = !isMuted && (!anySolo || isSoloed);

            // Synchronized sample-accurate reading locked to masterPlayhead_
            for (int i = 0; i < framesToRender; ++i) {
                size_t masterFrame = masterPh + i;
                size_t currentFrame = 0;
                if (looping) {
                    currentFrame = (totalTrkFrames > 0) ? (masterFrame % totalTrkFrames) : 0;
                } else {
                    currentFrame = masterFrame;
                }

                float outL = 0.0f;
                float outR = 0.0f;

                if (currentFrame < totalTrkFrames) {
                    float sL = src[currentFrame * ch];
                    float sR = (ch >= 2) ? src[currentFrame * ch + 1] : sL;
                    outL = sL * gainL;
                    outR = sR * gainR;
                }

                trkAudioPtr[i * 2] = outL;
                trkAudioPtr[i * 2 + 1] = outR;
            }

            // Process per-track DSP slots in real-time before summing to master mix
            if (trk->dspChain && !globalBypass_) {
                trk->dspChain->process(trkAudioPtr, framesToRender);
            }

            for (int i = 0; i < framesToRender; ++i) {
                float outL = trkAudioPtr[i * 2];
                float outR = trkAudioPtr[i * 2 + 1];

                if (shouldAudible) {
                    floatData[i * 2] += outL;
                    floatData[i * 2 + 1] += outR;
                }

                float absL = fabsf(outL);
                float absR = fabsf(outR);
                if (absL > trkPeakL) trkPeakL = absL;
                if (absR > trkPeakR) trkPeakR = absR;
            }

            // Record track audio to Sidechain Matrix using both sequential index and track ID
            // CRITICAL: Even if muted in master mix, sidechain trigger signal MUST be sent to Sidechain Matrix!
            if (sidechainMatrix_) {
                sidechainMatrix_->setTrackAudio(trkIndex, trkAudioPtr, framesToRender);
                sidechainMatrix_->setTrackAudio(trk->id, trkAudioPtr, framesToRender);
            }

            // Update individual track playhead for UI progress bar
            size_t trackEndFrame = masterPh + numFrames;
            if (looping && totalTrkFrames > 0) {
                trk->playhead.store(trackEndFrame % totalTrkFrames, std::memory_order_relaxed);
            } else {
                trk->playhead.store(std::min(trackEndFrame, totalTrkFrames), std::memory_order_relaxed);
            }

            // Smooth natural decay for meter physics
            float prevPeakL = trk->peakL.load(std::memory_order_relaxed);
            float prevPeakR = trk->peakR.load(std::memory_order_relaxed);
            trk->peakL.store(trkPeakL > prevPeakL ? trkPeakL : prevPeakL * 0.92f, std::memory_order_relaxed);
            trk->peakR.store(trkPeakR > prevPeakR ? trkPeakR : prevPeakR * 0.92f, std::memory_order_relaxed);

            trkIndex++;
        }

        // Advance master playhead locked to loop length
        size_t nextMasterPh = masterPh + numFrames;
        if (maxTrackFrames > 0) {
            masterPlayhead_.store(nextMasterPh % maxTrackFrames, std::memory_order_relaxed);
            playhead_.store(nextMasterPh % maxTrackFrames, std::memory_order_relaxed);
        } else {
            masterPlayhead_.store(nextMasterPh, std::memory_order_relaxed);
            playhead_.store(nextMasterPh, std::memory_order_relaxed);
        }
    } else if (hasSingleClip) {
        size_t ph = playhead_.load(std::memory_order_relaxed);
        int clipCh = clipSnapshot->channels > 0 ? clipSnapshot->channels : 2;
        size_t totalFrames = clipSnapshot->samples.size() / static_cast<size_t>(clipCh);
        const float* src = clipSnapshot->samples.data();
        if (totalFrames > 0) {
            if (ph >= totalFrames) {
                ph = 0;
            }
            if (ph + numFrames <= totalFrames && clipCh == 2) {
                for (int i = 0; i < numFrames; ++i) {
                    floatData[i * 2] = src[(ph + i) * 2];
                    floatData[i * 2 + 1] = src[(ph + i) * 2 + 1];
                }
                ph += numFrames;
            } else {
                for (int i = 0; i < numFrames; ++i) {
                    if (ph >= totalFrames) {
                        ph = 0; // Wrap seamlessly before reading sample i
                    }
                    float sL = src[ph * clipCh];
                    float sR = (clipCh >= 2) ? src[ph * clipCh + 1] : sL;
                    floatData[i * 2] = sL;
                    floatData[i * 2 + 1] = sR;
                    ph++;
                }
            }
        }
        playhead_.store(ph, std::memory_order_relaxed);
        if (sidechainMatrix_) {
            sidechainMatrix_->setTrackAudio(0, floatData, numFrames);
        }
    }

    // Core Processing Pipeline: Lookahead Buffer & Real-Time FFT Analysis
    if (lookaheadBuffer_) {
        lookaheadBuffer_->write(floatData, numFrames);
    }
    if (fftAnalyzer_) {
        fftAnalyzer_->process(floatData, numFrames);
    }

    // Apply lookahead delay to processing stream if lookahead delay is active
    if (lookaheadBuffer_ && lookaheadBuffer_->getDelayFrames() > 0) {
        lookaheadBuffer_->readDelayed(floatData, numFrames);
    }

    // Process through DSP chain
    if (!globalBypass_) {
        dspChain_->process(floatData, numFrames);
    }

    // Read-only analysis feed to Tonal Balance X
    if (tonalBalanceAnalyzer_) {
        tonalBalanceAnalyzer_->processAudioCopy(floatData, numFrames);
    }

    // Update Visualizer Buffers
    

    float peakL = 0.0f;
    float peakR = 0.0f;

    for (int i = 0; i < numFrames; ++i) {
        float l = floatData[i * 2];
        float r = floatData[i * 2 + 1];

        // Scope (mono downmix)
        scopeData_[scopeIndex_] = (l + r) * 0.5f;
        scopeIndex_ = (scopeIndex_ + 1) % 512;

        // Vector (stereo interleaved)
        vectorData_[vectorIndex_ * 2] = l;
        vectorData_[vectorIndex_ * 2 + 1] = r;
        vectorIndex_ = (vectorIndex_ + 1) % 256;

        // Meters
        if (std::abs(l) > peakL) peakL = std::abs(l);
        if (std::abs(r) > peakR) peakR = std::abs(r);
        
        currentRmsLSum_ += l * l;
        currentRmsRSum_ += r * r;
        rmsSampleCount_++;
    }
    
    // EMA Fluid RMS (400ms integration)
    if (rmsSampleCount_ > 0) {
        float bufRmsL = std::sqrt(currentRmsLSum_ / rmsSampleCount_);
        float bufRmsR = std::sqrt(currentRmsRSum_ / rmsSampleCount_);
        
        // alpha for 400ms tau at buffer rate
        float sr = activeSr > 0 ? static_cast<float>(activeSr) : 48000.0f;
        float dt = (float)rmsSampleCount_ / sr;
        float alpha = 1.0f - std::exp(-dt / 0.4f);
        
        float prevL = lastRmsL_.load(std::memory_order_relaxed);
        float prevR = lastRmsR_.load(std::memory_order_relaxed);
        lastRmsL_.store(prevL + alpha * (bufRmsL - prevL), std::memory_order_relaxed);
        lastRmsR_.store(prevR + alpha * (bufRmsR - prevR), std::memory_order_relaxed);
        
        currentRmsLSum_ = 0.0f;
        currentRmsRSum_ = 0.0f;
        rmsSampleCount_ = 0;

    }
    
    // Smooth peak decay
    float curL = currentPeakL_.load(std::memory_order_relaxed);
    float curR = currentPeakR_.load(std::memory_order_relaxed);
    currentPeakL_.store(peakL > curL ? peakL : curL * 0.95f, std::memory_order_relaxed);
    currentPeakR_.store(peakR > curR ? peakR : curR * 0.95f, std::memory_order_relaxed);

    if (cpuAffinityManager_) {
        cpuAffinityManager_->onAudioCallbackEnd();
    }

    return oboe::DataCallbackResult::Continue;
}

void AudioEngine::setDspChainOrder(const std::vector<int>& order) {
    if (!dspChain_) return;
    std::vector<int> slotIds;
    slotIds.reserve(order.size());
    std::unordered_map<int, int> pluginOccurrenceCount;
    for (int id : order) {
        slotIds.push_back(pluginOccurrenceCount[id]++);
    }
    setDspChainOrderWithSlots(order, slotIds, {});
}

void AudioEngine::setDspChainOrderWithSlots(const std::vector<int>& order, const std::vector<int>& slotIds, const std::vector<bool>& bypassStates) {
    if (!dspChain_) return;
    std::vector<std::shared_ptr<DspModule>> newOrder;
    newOrder.reserve(order.size());

    int sr = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
    {
        std::lock_guard<std::recursive_mutex> sLock(streamMutex_);
        if (stream_ && stream_->getSampleRate() > 0) {
            sr = stream_->getSampleRate();
        }
    }

    bool hasBypassStates = (bypassStates.size() == order.size());

    for (size_t i = 0; i < order.size(); ++i) {
        int id = order[i];
        int slotId = (i < slotIds.size()) ? slotIds[i] : 0;
        std::shared_ptr<DspModule> mod;
        if (slotId == 0) {
            switch (id) {
                case 0: mod = eq_; break;
                case 1: mod = comp_; break;
                case 2: mod = clipper_; break;
                case 4: mod = inflator_; break;
                case 5: mod = transientShaper_; break;
                case 6: mod = imager_; break;
                case 7: mod = fftX_; break;
                case 8: mod = mbDynamics_; break;
                case 9: mod = jsfx_; break;
                case 10: mod = transientStereoEnhancer_; break;
                case 11: mod = multibandProcessor_; break;
                case 12: mod = irConvolver_; break;
                case 13: mod = prismaticDyn_; break;
                case 15: mod = neuralTransient_; break;
                case 16: mod = spiffTexture_; break;
                case 17: mod = vulfCompressor_; break;
                case 18: mod = align_; break;
                case 19: mod = ott_; break;
                case 20: mod = tryCompress_; break;
                case 21: mod = smartComp_; break;
                case 22: mod = blomDynamics_; break;
                case 23: mod = ultimateComp_; break;
                case 24: mod = adaptiveEq_; break;
                case 25: mod = puncherOne_; break;
                case 26: mod = intensify_; break;
                case 27: mod = perfectEnds_; break;
                case 28: mod = bloomMaxPro_; break;
                default: break;
            }
        } else {
            mod = AudioEngineManager::getInstance().allocateSlotInstance(id, slotId, sr);
        }
        if (mod) {
            if (hasBypassStates) {
                mod->setBypass(bypassStates[i]);
            }
            newOrder.push_back(mod);
        }
    }
    dspChain_->setModuleOrder(newOrder);
}

void AudioEngine::getVisualizerData(float* outScope, int scopeSize, float* outVector, int vectorSize, float* outLevels) {
    if (scopeData_.size() == 512 && outScope && scopeSize >= 512) {
        size_t start = scopeIndex_.load(std::memory_order_relaxed);
        for (int i = 0; i < 512; ++i) {
            outScope[i] = scopeData_[(start + i) % 512];
        }
    }
    if (vectorData_.size() == 512 && outVector && vectorSize >= 512) {
        size_t start = vectorIndex_.load(std::memory_order_relaxed);
        for (int i = 0; i < 256; ++i) {
            outVector[i * 2] = vectorData_[((start + i) % 256) * 2];
            outVector[i * 2 + 1] = vectorData_[((start + i) % 256) * 2 + 1];
        }
    }
    if (outLevels) {
        outLevels[0] = currentPeakL_.load(std::memory_order_relaxed);
        outLevels[1] = currentPeakR_.load(std::memory_order_relaxed);
        outLevels[2] = lastRmsL_.load(std::memory_order_relaxed);
        outLevels[3] = lastRmsR_.load(std::memory_order_relaxed);
    }
}

int AudioEngine::getTrackCount() {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    return snapshot ? static_cast<int>(snapshot->size()) : 0;
}

int AudioEngine::addTrack(const std::string& name) {
    std::lock_guard<std::mutex> lock(mixerMutex_);
    int newId = static_cast<int>(tracks_.size());
    tracks_.push_back(std::make_shared<MixerTrack>(newId, name.empty() ? ("Track " + std::to_string(newId + 1)) : name));
    auto newSnapshot = std::make_shared<std::vector<std::shared_ptr<MixerTrack>>>(tracks_);
    std::atomic_store(&activeTracksSnapshot_, newSnapshot);
    return newId;
}

void AudioEngine::removeTrack(int index) {
    std::lock_guard<std::mutex> lock(mixerMutex_);
    if (index >= 0 && index < static_cast<int>(tracks_.size())) {
        tracks_.erase(tracks_.begin() + index);
        auto newSnapshot = std::make_shared<std::vector<std::shared_ptr<MixerTrack>>>(tracks_);
        std::atomic_store(&activeTracksSnapshot_, newSnapshot);
    }
}

void AudioEngine::clearTracks() {
    std::lock_guard<std::mutex> lock(mixerMutex_);
    tracks_.clear();
    auto newSnapshot = std::make_shared<std::vector<std::shared_ptr<MixerTrack>>>();
    std::atomic_store(&activeTracksSnapshot_, newSnapshot);
}

bool AudioEngine::loadTrackAudioFile(int index, const std::string& path) {
    std::vector<float> newBuffer;
    int newSampleRate = 48000;
    int newChannels = 2;
    bool success = AudioFileManager::loadFile(path, newBuffer, newSampleRate, newChannels);
    if (success) {
        std::lock_guard<std::mutex> lock(mixerMutex_);
        if (index >= 0 && index < static_cast<int>(tracks_.size())) {
            tracks_[index]->audioBuffer = std::move(newBuffer);
            tracks_[index]->sampleRate = newSampleRate;
            tracks_[index]->channels = newChannels;
            tracks_[index]->playhead.store(0, std::memory_order_relaxed);
            auto newSnapshot = std::make_shared<std::vector<std::shared_ptr<MixerTrack>>>(tracks_);
            std::atomic_store(&activeTracksSnapshot_, newSnapshot);
            __android_log_print(ANDROID_LOG_INFO, TAG, "Track %d loaded audio file: %s", index, path.c_str());
        }
    }
    return success;
}

void AudioEngine::setTrackVolume(int index, float volume) {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        (*snapshot)[index]->volume.store(std::max(0.0f, volume), std::memory_order_relaxed);
    }
}

void AudioEngine::setTrackPan(int index, float pan) {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        (*snapshot)[index]->pan.store(std::clamp(pan, -1.0f, 1.0f), std::memory_order_relaxed);
    }
}

void AudioEngine::setTrackMute(int index, bool mute) {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        (*snapshot)[index]->muted.store(mute, std::memory_order_relaxed);
    }
}

void AudioEngine::setTrackSolo(int index, bool solo) {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        (*snapshot)[index]->soloed.store(solo, std::memory_order_relaxed);
    }
}

void AudioEngine::setTrackPosition(int index, float progress) {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        auto& trk = (*snapshot)[index];
        if (!trk->audioBuffer.empty()) {
            int ch = trk->channels > 0 ? trk->channels : 2;
            size_t totalFrames = trk->audioBuffer.size() / static_cast<size_t>(ch);
            trk->playhead.store(static_cast<size_t>(std::clamp(progress, 0.0f, 1.0f) * totalFrames), std::memory_order_relaxed);
        }
    }
}

float AudioEngine::getTrackPosition(int index) {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        auto& trk = (*snapshot)[index];
        if (!trk->audioBuffer.empty()) {
            int ch = trk->channels > 0 ? trk->channels : 2;
            size_t totalFrames = trk->audioBuffer.size() / static_cast<size_t>(ch);
            if (totalFrames > 0) {
                return static_cast<float>(trk->playhead.load(std::memory_order_relaxed)) / totalFrames;
            }
        }
    }
    return 0.0f;
}

void AudioEngine::setTrackLoop(int index, bool loop) {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        (*snapshot)[index]->looping.store(loop, std::memory_order_relaxed);
    }
}

void AudioEngine::getTrackPeaks(int index, float* outPeakL, float* outPeakR) {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        auto& trk = (*snapshot)[index];
        if (outPeakL) *outPeakL = trk->peakL.load(std::memory_order_relaxed);
        if (outPeakR) *outPeakR = trk->peakR.load(std::memory_order_relaxed);
    } else {
        if (outPeakL) *outPeakL = 0.0f;
        if (outPeakR) *outPeakR = 0.0f;
    }
}

int AudioEngine::getTrackWaveform(int index, float* outPeaks, int numPoints) {
    if (!outPeaks || numPoints <= 0) return 0;
    const float* bufferData = nullptr;
    size_t totalSamples = 0;
    int channels = 2;

    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        const auto& trk = (*snapshot)[index];
        if (!trk->audioBuffer.empty()) {
            bufferData = trk->audioBuffer.data();
            totalSamples = trk->audioBuffer.size();
            channels = trk->channels > 0 ? trk->channels : 2;
        }
    }

    if (!bufferData) {
        std::lock_guard<std::mutex> lock(audioMutex_);
        if (!audioBuffer_.empty()) {
            bufferData = audioBuffer_.data();
            totalSamples = audioBuffer_.size();
            channels = audioChannels_ > 0 ? audioChannels_ : 2;
        }
    }

    if (!bufferData || totalSamples == 0) return 0;

    size_t totalFrames = totalSamples / channels;
    if (totalFrames == 0) return 0;

    size_t step = totalFrames / numPoints;
    if (step == 0) step = 1;

    for (int p = 0; p < numPoints; ++p) {
        size_t startFrame = p * step;
        size_t endFrame = std::min(startFrame + step, totalFrames);
        float peak = 0.0f;
        for (size_t f = startFrame; f < endFrame; ++f) {
            float val = std::abs(bufferData[f * channels]);
            if (val > peak) peak = val;
        }
        outPeaks[p] = std::clamp(peak, 0.0f, 1.0f);
    }
    return numPoints;
}

int AudioEngine::getTrackWaveformDetail(int index, float* outMin, float* outMax, float* outRms, int numPoints) {
    if (!outMin || !outMax || !outRms || numPoints <= 0) return 0;

    const float* bufferData = nullptr;
    size_t totalSamples = 0;
    int channels = 2;

    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && index >= 0 && index < static_cast<int>(snapshot->size())) {
        const auto& trk = (*snapshot)[index];
        if (!trk->audioBuffer.empty()) {
            bufferData = trk->audioBuffer.data();
            totalSamples = trk->audioBuffer.size();
            channels = trk->channels > 0 ? trk->channels : 2;
        }
    }

    if (!bufferData) {
        std::lock_guard<std::mutex> lock(audioMutex_);
        if (!audioBuffer_.empty()) {
            bufferData = audioBuffer_.data();
            totalSamples = audioBuffer_.size();
            channels = audioChannels_ > 0 ? audioChannels_ : 2;
        }
    }

    if (!bufferData || totalSamples == 0) {
        std::memset(outMin, 0, numPoints * sizeof(float));
        std::memset(outMax, 0, numPoints * sizeof(float));
        std::memset(outRms, 0, numPoints * sizeof(float));
        return 0;
    }

    size_t totalFrames = totalSamples / channels;
    if (totalFrames == 0) return 0;
    size_t step = totalFrames / numPoints;
    if (step == 0) step = 1;

    for (int p = 0; p < numPoints; ++p) {
        size_t startFrame = p * step;
        size_t endFrame = std::min(startFrame + step, totalFrames);
        float minVal = 0.0f;
        float maxVal = 0.0f;
        double sumSq = 0.0;
        size_t count = 0;

        for (size_t f = startFrame; f < endFrame; ++f) {
            float val = bufferData[f * channels];
            if (channels >= 2) {
                val = 0.5f * (val + bufferData[f * channels + 1]);
            }
            if (val < minVal) minVal = val;
            if (val > maxVal) maxVal = val;
            sumSq += static_cast<double>(val) * static_cast<double>(val);
            count++;
        }

        outMin[p] = std::clamp(minVal, -1.0f, 0.0f);
        outMax[p] = std::clamp(maxVal, 0.0f, 1.0f);
        float rms = (count > 0) ? static_cast<float>(std::sqrt(sumSq / count)) : 0.0f;
        outRms[p] = std::clamp(rms, 0.0f, 1.0f);
    }
    return numPoints;
}

static inline void computeRekordboxRgbColor(
    float lowRms, float midRms, float highRms,
    float& outR, float& outG, float& outB
) {
    // Perceptual pink-noise tilt compensation so mids/highs pop alongside heavy bass
    float eL = std::pow(lowRms * 1.00f, 0.85f);
    float eM = std::pow(midRms * 1.60f, 0.85f);
    float eH = std::pow(highRms * 2.55f, 0.85f);
    float maxE = std::max(eL, std::max(eM, eH));
    if (maxE <= 1e-6f) {
        outR = 0.08f; outG = 0.14f; outB = 0.24f;
        return;
    }
    float wL = eL / maxE;
    float wM = eM / maxE;
    float wH = eH / maxE;

    // Calibrated Pioneer Rekordbox / Serato RGB palette:
    // Low -> Fiery Red/Orange | Mid -> Emerald/Amber | High -> Electric Cobalt/Cyan
    // Low + High overlap naturally blends into luminous Magenta/Pink, 3-band transient -> Ice White
    float r = wL * 1.00f + wM * 0.16f + wH * 0.14f;
    float g = wL * 0.13f + wM * 0.92f + wH * 0.42f;
    float b = wL * 0.04f + wM * 0.22f + wH * 1.00f;

    // Boost saturation gently on dominant peaks without clipping everything to white
    float peakC = std::max(r, std::max(g, b));
    if (peakC > 1.0f) {
        r /= peakC;
        g /= peakC;
        b /= peakC;
    }
    outR = std::clamp(r, 0.0f, 1.0f);
    outG = std::clamp(g, 0.0f, 1.0f);
    outB = std::clamp(b, 0.0f, 1.0f);
}

int AudioEngine::getTrackRgbWaveformWindow(int index, float startRatio, float endRatio, float* outData, int numBuckets) {
    if (!outData || numBuckets <= 0) return 0;

    const float* bufferData = nullptr;
    size_t totalSamples = 0;
    int channels = 2;
    int sr = 48000;

    std::shared_ptr<SingleTrackBuffer> singleSnap;
    std::shared_ptr<std::vector<std::shared_ptr<MixerTrack>>> tracksSnap = std::atomic_load(&activeTracksSnapshot_);
    if (tracksSnap && index >= 0 && index < static_cast<int>(tracksSnap->size())) {
        const auto& trk = (*tracksSnap)[index];
        if (!trk->audioBuffer.empty()) {
            bufferData = trk->audioBuffer.data();
            totalSamples = trk->audioBuffer.size();
            channels = trk->channels > 0 ? trk->channels : 2;
            sr = trk->sampleRate > 0 ? trk->sampleRate : 48000;
        }
    }

    if (!bufferData) {
        singleSnap = std::atomic_load(&singleTrackSnapshot_);
        if (singleSnap && !singleSnap->samples.empty()) {
            bufferData = singleSnap->samples.data();
            totalSamples = singleSnap->samples.size();
            channels = singleSnap->channels > 0 ? singleSnap->channels : 2;
            sr = singleSnap->sampleRate > 0 ? singleSnap->sampleRate : 48000;
        }
    }

    std::unique_lock<std::mutex> audioLock(audioMutex_, std::defer_lock);
    if (!bufferData) {
        audioLock.lock();
        if (!audioBuffer_.empty()) {
            bufferData = audioBuffer_.data();
            totalSamples = audioBuffer_.size();
            channels = audioChannels_ > 0 ? audioChannels_ : 2;
            sr = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
        }
    }

    if (!bufferData || totalSamples == 0) {
        std::memset(outData, 0, static_cast<size_t>(numBuckets) * 6 * sizeof(float));
        return 0;
    }

    const size_t totalFrames = totalSamples / static_cast<size_t>(channels);
    if (totalFrames == 0) {
        std::memset(outData, 0, static_cast<size_t>(numBuckets) * 6 * sizeof(float));
        return 0;
    }

    float sRatio = std::clamp(startRatio, 0.0f, 1.0f);
    float eRatio = std::clamp(endRatio, sRatio, 1.0f);
    if (eRatio <= sRatio) {
        eRatio = std::min(1.0f, sRatio + (1.0f / static_cast<float>(totalFrames)));
    }

    size_t startFrame = static_cast<size_t>(sRatio * static_cast<double>(totalFrames));
    size_t endFrame = static_cast<size_t>(eRatio * static_cast<double>(totalFrames));
    if (startFrame >= totalFrames) startFrame = totalFrames - 1;
    if (endFrame <= startFrame) endFrame = std::min(totalFrames, startFrame + 1);
    const size_t visibleFrames = endFrame - startFrame;

    constexpr float kTwoPi = 6.28318530718f;
    const float gLow = 1.0f - std::exp(-kTwoPi * 220.0f / static_cast<float>(sr));
    const float gMid = 1.0f - std::exp(-kTwoPi * 2200.0f / static_cast<float>(sr));

    auto readMono = [&](size_t f) -> float {
        const size_t base = f * static_cast<size_t>(channels);
        float v = bufferData[base];
        if (channels >= 2) v = 0.5f * (v + bufferData[base + 1]);
        return v;
    };

    // High-resolution direct PCM path when window <= 480k frames (~10s) for crisp micro-transients
    if (visibleFrames <= 480000 || totalFrames <= 480000) {
        float lp1 = 0.0f, lp2 = 0.0f, mp1 = 0.0f, mp2 = 0.0f;
        const size_t warmup = std::min<size_t>(256, startFrame);
        for (size_t f = startFrame - warmup; f < startFrame; ++f) {
            float x = readMono(f);
            lp1 += gLow * (x - lp1);
            lp2 += gLow * (lp1 - lp2);
            mp1 += gMid * (x - mp1);
            mp2 += gMid * (mp1 - mp2);
        }

        const double step = static_cast<double>(visibleFrames) / static_cast<double>(numBuckets);
        size_t cursor = startFrame;
        for (int b = 0; b < numBuckets; ++b) {
            size_t bEnd = startFrame + static_cast<size_t>(std::round((b + 1) * step));
            if (bEnd <= cursor && cursor < endFrame) bEnd = cursor + 1;
            if (bEnd > endFrame) bEnd = endFrame;

            float minVal = 0.0f;
            float maxVal = 0.0f;
            double sumSq = 0.0, sumLow = 0.0, sumMid = 0.0, sumHigh = 0.0;
            size_t count = 0;

            if (cursor >= endFrame) {
                size_t clampF = endFrame > 0 ? endFrame - 1 : 0;
                float x = readMono(clampF);
                minVal = std::min(0.0f, x);
                maxVal = std::max(0.0f, x);
                sumSq = static_cast<double>(x) * x;
                count = 1;
            } else {
                for (size_t f = cursor; f < bEnd; ++f) {
                    float x = readMono(f);
                    lp1 += gLow * (x - lp1);
                    lp2 += gLow * (lp1 - lp2);
                    mp1 += gMid * (x - mp1);
                    mp2 += gMid * (mp1 - mp2);

                    float low = lp2;
                    float mid = mp2 - low;
                    float high = x - mp2;

                    if (x < minVal) minVal = x;
                    if (x > maxVal) maxVal = x;
                    sumSq += static_cast<double>(x) * x;
                    sumLow += static_cast<double>(low) * low;
                    sumMid += static_cast<double>(mid) * mid;
                    sumHigh += static_cast<double>(high) * high;
                    count++;
                }
            }
            cursor = bEnd;

            float invN = (count > 0) ? (1.0f / static_cast<float>(count)) : 1.0f;
            float rms = std::sqrt(static_cast<float>(sumSq) * invN);
            float rCol, gCol, bCol;
            computeRekordboxRgbColor(
                std::sqrt(static_cast<float>(sumLow) * invN),
                std::sqrt(static_cast<float>(sumMid) * invN),
                std::sqrt(static_cast<float>(sumHigh) * invN),
                rCol, gCol, bCol
            );

            const size_t outIdx = static_cast<size_t>(b) * 6;
            outData[outIdx + 0] = std::clamp(minVal, -1.0f, 0.0f);
            outData[outIdx + 1] = std::clamp(maxVal, 0.0f, 1.0f);
            outData[outIdx + 2] = std::clamp(rms, 0.0f, 1.0f);
            outData[outIdx + 3] = rCol;
            outData[outIdx + 4] = gCol;
            outData[outIdx + 5] = bCol;
        }
        return numBuckets;
    }

    // Wide/Overview zoom path: O(1) pooled lookup from 4096-bucket precomputed master RGB cache
    constexpr int kCacheBuckets = 4096;
    float fp = readMono(0) + readMono(totalFrames / 2) * 0.5f + readMono(totalFrames - 1) * 0.25f;

    std::lock_guard<std::mutex> cacheLock(rgbCacheMutex_);
    if (rgbCache_.sourcePtr != bufferData ||
        rgbCache_.totalFrames != totalFrames ||
        rgbCache_.sampleRate != sr ||
        rgbCache_.channels != channels ||
        std::abs(rgbCache_.fingerprint - fp) > 1e-6f ||
        rgbCache_.numBuckets != kCacheBuckets ||
        rgbCache_.data.size() != static_cast<size_t>(kCacheBuckets) * 6) {
        rgbCache_.sourcePtr = bufferData;
        rgbCache_.totalFrames = totalFrames;
        rgbCache_.sampleRate = sr;
        rgbCache_.channels = channels;
        rgbCache_.fingerprint = fp;
        rgbCache_.numBuckets = kCacheBuckets;
        rgbCache_.data.resize(static_cast<size_t>(kCacheBuckets) * 6);

        float lp1 = 0.0f, lp2 = 0.0f, mp1 = 0.0f, mp2 = 0.0f;
        const double step = static_cast<double>(totalFrames) / static_cast<double>(kCacheBuckets);
        size_t cursor = 0;
        for (int b = 0; b < kCacheBuckets; ++b) {
            size_t bEnd = static_cast<size_t>(std::round((b + 1) * step));
            if (bEnd <= cursor && cursor < totalFrames) bEnd = cursor + 1;
            if (bEnd > totalFrames) bEnd = totalFrames;

            float minVal = 0.0f, maxVal = 0.0f;
            double sumSq = 0.0, sumLow = 0.0, sumMid = 0.0, sumHigh = 0.0;
            size_t count = 0;
            for (size_t f = cursor; f < bEnd; ++f) {
                float x = readMono(f);
                lp1 += gLow * (x - lp1);
                lp2 += gLow * (lp1 - lp2);
                mp1 += gMid * (x - mp1);
                mp2 += gMid * (mp1 - mp2);

                float low = lp2;
                float mid = mp2 - low;
                float high = x - mp2;

                if (x < minVal) minVal = x;
                if (x > maxVal) maxVal = x;
                sumSq += static_cast<double>(x) * x;
                sumLow += static_cast<double>(low) * low;
                sumMid += static_cast<double>(mid) * mid;
                sumHigh += static_cast<double>(high) * high;
                count++;
            }
            cursor = bEnd;

            float invN = (count > 0) ? (1.0f / static_cast<float>(count)) : 1.0f;
            float rms = std::sqrt(static_cast<float>(sumSq) * invN);
            float rCol, gCol, bCol;
            computeRekordboxRgbColor(
                std::sqrt(static_cast<float>(sumLow) * invN),
                std::sqrt(static_cast<float>(sumMid) * invN),
                std::sqrt(static_cast<float>(sumHigh) * invN),
                rCol, gCol, bCol
            );
            const size_t idx = static_cast<size_t>(b) * 6;
            rgbCache_.data[idx + 0] = std::clamp(minVal, -1.0f, 0.0f);
            rgbCache_.data[idx + 1] = std::clamp(maxVal, 0.0f, 1.0f);
            rgbCache_.data[idx + 2] = std::clamp(rms, 0.0f, 1.0f);
            rgbCache_.data[idx + 3] = rCol;
            rgbCache_.data[idx + 4] = gCol;
            rgbCache_.data[idx + 5] = bCol;
        }
    }

    const double cStart = sRatio * kCacheBuckets;
    const double cSpan = (eRatio - sRatio) * kCacheBuckets;
    const double cStep = cSpan / static_cast<double>(numBuckets);

    for (int b = 0; b < numBuckets; ++b) {
        int i0 = std::clamp(static_cast<int>(std::floor(cStart + b * cStep)), 0, kCacheBuckets - 1);
        int i1 = std::clamp(static_cast<int>(std::ceil(cStart + (b + 1) * cStep)), i0 + 1, kCacheBuckets);

        float minVal = 0.0f, maxVal = 0.0f;
        float rmsSum = 0.0f, rSum = 0.0f, gSum = 0.0f, bSum = 0.0f, weightSum = 0.0f;
        for (int ci = i0; ci < i1; ++ci) {
            const size_t idx = static_cast<size_t>(ci) * 6;
            float cMin = rgbCache_.data[idx + 0];
            float cMax = rgbCache_.data[idx + 1];
            float cRms = rgbCache_.data[idx + 2];
            if (cMin < minVal) minVal = cMin;
            if (cMax > maxVal) maxVal = cMax;
            float w = cRms + 0.02f;
            rmsSum += cRms;
            rSum += rgbCache_.data[idx + 3] * w;
            gSum += rgbCache_.data[idx + 4] * w;
            bSum += rgbCache_.data[idx + 5] * w;
            weightSum += w;
        }
        float invC = 1.0f / static_cast<float>(i1 - i0);
        float invW = (weightSum > 0.0f) ? (1.0f / weightSum) : 1.0f;
        const size_t outIdx = static_cast<size_t>(b) * 6;
        outData[outIdx + 0] = minVal;
        outData[outIdx + 1] = maxVal;
        outData[outIdx + 2] = rmsSum * invC;
        outData[outIdx + 3] = std::clamp(rSum * invW, 0.0f, 1.0f);
        outData[outIdx + 4] = std::clamp(gSum * invW, 0.0f, 1.0f);
        outData[outIdx + 5] = std::clamp(bSum * invW, 0.0f, 1.0f);
    }

    return numBuckets;
}

int AudioEngine::getTrackOscilloscopeWindow(int index, float centerRatio, int windowSamples, float* outData) {
    if (!outData || windowSamples <= 0) return 0;
    const int safeWindow = std::clamp(windowSamples, 64, 4096);

    const float* bufferData = nullptr;
    size_t totalSamples = 0;
    int channels = 2;
    int sr = 48000;

    std::shared_ptr<SingleTrackBuffer> singleSnap;
    std::shared_ptr<std::vector<std::shared_ptr<MixerTrack>>> tracksSnap = std::atomic_load(&activeTracksSnapshot_);
    if (tracksSnap && index >= 0 && index < static_cast<int>(tracksSnap->size())) {
        const auto& trk = (*tracksSnap)[index];
        if (!trk->audioBuffer.empty()) {
            bufferData = trk->audioBuffer.data();
            totalSamples = trk->audioBuffer.size();
            channels = trk->channels > 0 ? trk->channels : 2;
            sr = trk->sampleRate > 0 ? trk->sampleRate : 48000;
        }
    }

    if (!bufferData) {
        singleSnap = std::atomic_load(&singleTrackSnapshot_);
        if (singleSnap && !singleSnap->samples.empty()) {
            bufferData = singleSnap->samples.data();
            totalSamples = singleSnap->samples.size();
            channels = singleSnap->channels > 0 ? singleSnap->channels : 2;
            sr = singleSnap->sampleRate > 0 ? singleSnap->sampleRate : 48000;
        }
    }

    std::unique_lock<std::mutex> audioLock(audioMutex_, std::defer_lock);
    if (!bufferData) {
        audioLock.lock();
        if (!audioBuffer_.empty()) {
            bufferData = audioBuffer_.data();
            totalSamples = audioBuffer_.size();
            channels = audioChannels_ > 0 ? audioChannels_ : 2;
            sr = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
        }
    }

    if (!bufferData || totalSamples == 0) {
        std::memset(outData, 0, static_cast<size_t>(safeWindow) * 4 * sizeof(float));
        return 0;
    }

    const int64_t totalFrames = static_cast<int64_t>(totalSamples / static_cast<size_t>(channels));
    if (totalFrames <= 0) {
        std::memset(outData, 0, static_cast<size_t>(safeWindow) * 4 * sizeof(float));
        return 0;
    }

    const int64_t centerFrame = static_cast<int64_t>(std::clamp(centerRatio, 0.0f, 1.0f) * static_cast<double>(totalFrames));
    const int64_t startFrame = centerFrame - (safeWindow / 2);

    auto readMono = [&](int64_t f) -> float {
        if (f < 0 || f >= totalFrames) return 0.0f;
        const size_t base = static_cast<size_t>(f) * static_cast<size_t>(channels);
        float v = bufferData[base];
        if (channels >= 2) v = 0.5f * (v + bufferData[base + 1]);
        return v;
    };

    constexpr float kTwoPi = 6.28318530718f;
    const float gLow = 1.0f - std::exp(-kTwoPi * 220.0f / static_cast<float>(sr));
    const float gMid = 1.0f - std::exp(-kTwoPi * 2200.0f / static_cast<float>(sr));

    float lp1 = 0.0f, lp2 = 0.0f, mp1 = 0.0f, mp2 = 0.0f;
    for (int64_t f = startFrame - 256; f < startFrame; ++f) {
        float x = readMono(f);
        lp1 += gLow * (x - lp1);
        lp2 += gLow * (lp1 - lp2);
        mp1 += gMid * (x - mp1);
        mp2 += gMid * (mp1 - mp2);
    }

    // Fast envelope followers per band so oscilloscope color smoothly traces instantaneous frequency content
    float envL = 0.0f, envM = 0.0f, envH = 0.0f;
    const float envDecay = 0.94f;

    for (int i = 0; i < safeWindow; ++i) {
        float x = readMono(startFrame + i);
        lp1 += gLow * (x - lp1);
        lp2 += gLow * (lp1 - lp2);
        mp1 += gMid * (x - mp1);
        mp2 += gMid * (mp1 - mp2);

        float low = lp2;
        float mid = mp2 - low;
        float high = x - mp2;

        envL = std::max(std::abs(low), envL * envDecay);
        envM = std::max(std::abs(mid), envM * envDecay);
        envH = std::max(std::abs(high), envH * envDecay);

        float rCol, gCol, bCol;
        computeRekordboxRgbColor(envL, envM, envH, rCol, gCol, bCol);

        const size_t outIdx = static_cast<size_t>(i) * 4;
        outData[outIdx + 0] = std::clamp(x, -1.0f, 1.0f);
        outData[outIdx + 1] = rCol;
        outData[outIdx + 2] = gCol;
        outData[outIdx + 3] = bCol;
    }

    return safeWindow;
}

void AudioEngine::setCpuPinningMode(int mode, int manualCore) {
    if (cpuAffinityManager_) {
        cpuAffinityManager_->setPinningMode(mode, manualCore);
    }
}

int AudioEngine::getCpuPinningMode() const {
    return cpuAffinityManager_ ? cpuAffinityManager_->getPinningMode() : 0;
}

int AudioEngine::getPinnedCpuCore() const {
    return cpuAffinityManager_ ? cpuAffinityManager_->getPinnedCore() : -1;
}

int AudioEngine::getCurrentCpuCore() const {
    return cpuAffinityManager_ ? cpuAffinityManager_->getCurrentRunningCore() : -1;
}

bool AudioEngine::isRealtimePriorityActive() const {
    return cpuAffinityManager_ ? cpuAffinityManager_->isRealtimePriorityActive() : false;
}

void AudioEngine::getCpuTelemetry(float* outTelemetry, int maxCount) const {
    if (cpuAffinityManager_) {
        cpuAffinityManager_->getTelemetry(outTelemetry, maxCount);
    }
}

int AudioEngine::getCpuCoreCount() const {
    return cpuAffinityManager_ ? cpuAffinityManager_->getCoreCount() : 1;
}

int AudioEngine::getCpuCoreFreq(int coreIndex) const {
    return cpuAffinityManager_ ? cpuAffinityManager_->getCoreFreqMHz(coreIndex) : 0;
}

float AudioEngine::getTotalDurationSeconds() {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && !snapshot->empty()) {
        size_t maxTrackFrames = 0;
        int sr = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
        for (const auto& trk : *snapshot) {
            if (!trk->audioBuffer.empty()) {
                size_t tf = trk->audioBuffer.size() / (trk->channels > 0 ? trk->channels : 2);
                if (tf > maxTrackFrames) {
                    maxTrackFrames = tf;
                    if (trk->sampleRate > 0) sr = trk->sampleRate;
                }
            }
        }
        if (maxTrackFrames > 0) {
            return static_cast<float>(maxTrackFrames) / static_cast<float>(sr);
        }
    }
    std::lock_guard<std::mutex> lock(audioMutex_);
    if (!audioBuffer_.empty()) {
        int ch = audioChannels_ > 0 ? audioChannels_ : 2;
        int sr = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
        size_t totalFrames = audioBuffer_.size() / ch;
        return static_cast<float>(totalFrames) / static_cast<float>(sr);
    }
    return 0.0f;
}

int64_t AudioEngine::getTotalAudioFrames() {
    auto snapshot = std::atomic_load(&activeTracksSnapshot_);
    if (snapshot && !snapshot->empty()) {
        size_t maxTrackFrames = 0;
        for (const auto& trk : *snapshot) {
            if (!trk->audioBuffer.empty()) {
                size_t tf = trk->audioBuffer.size() / (trk->channels > 0 ? trk->channels : 2);
                if (tf > maxTrackFrames) maxTrackFrames = tf;
            }
        }
        if (maxTrackFrames > 0) return static_cast<int64_t>(maxTrackFrames);
    }
    std::lock_guard<std::mutex> lock(audioMutex_);
    if (!audioBuffer_.empty()) {
        int ch = audioChannels_ > 0 ? audioChannels_ : 2;
        return static_cast<int64_t>(audioBuffer_.size() / ch);
    }
    return 0;
}

std::shared_ptr<DspModule> AudioEngine::getModuleInstance(int pluginType, int slotId) {
    if (slotId == 0) {
        switch (pluginType) {
            case 0: return eq_;
            case 1: return comp_;
            case 2: return clipper_;
            case 4: return inflator_;
            case 5: return transientShaper_;
            case 6: return imager_;
            case 7: return fftX_;
            case 8: return mbDynamics_;
            case 9: return jsfx_;
            case 10: return transientStereoEnhancer_;
            case 11: return multibandProcessor_;
            case 12: return irConvolver_;
            case 13: return prismaticDyn_;
            case 15: return neuralTransient_;
            case 16: return spiffTexture_;
            case 17: return vulfCompressor_;
            case 18: return align_;
            case 19: return ott_;
            case 20: return tryCompress_;
            case 21: return smartComp_;
            case 22: return blomDynamics_;
            case 23: return ultimateComp_;
            case 24: return adaptiveEq_;
            case 25: return puncherOne_;
            case 26: return intensify_;
            case 27: return perfectEnds_;
            case 28: return bloomMaxPro_;
            default: return nullptr;
        }
    } else {
        auto inst = AudioEngineManager::getInstance().getSlotInstance(pluginType, slotId);
        if (!inst) {
            int sr = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
            {
                std::lock_guard<std::recursive_mutex> sLock(streamMutex_);
                if (stream_ && stream_->getSampleRate() > 0) {
                    sr = stream_->getSampleRate();
                }
            }
            inst = AudioEngineManager::getInstance().allocateSlotInstance(pluginType, slotId, sr);
        }
        return inst;
    }
}

void AudioEngine::syncTrackDspChain(int trackIndex, const std::vector<int>& moduleIds, const std::vector<bool>& bypassStates, const std::vector<int>& occurrenceIndices) {
    std::shared_ptr<MixerTrack> targetTrack;
    {
        std::lock_guard<std::mutex> lock(mixerMutex_);
        if (trackIndex >= 0 && trackIndex < static_cast<int>(tracks_.size())) {
            targetTrack = tracks_[trackIndex];
        }
    }
    if (!targetTrack || !targetTrack->dspChain) return;

    if (sidechainMatrix_) {
        targetTrack->dspChain->setSidechainMatrix(sidechainMatrix_);
    }

    int sr = audioSampleRate_ > 0 ? audioSampleRate_ : 48000;
    {
        std::lock_guard<std::recursive_mutex> sLock(streamMutex_);
        if (stream_ && stream_->getSampleRate() > 0) {
            sr = stream_->getSampleRate();
        }
    }

    std::vector<std::shared_ptr<DspModule>> newChain;
    size_t count = moduleIds.size();
    for (size_t i = 0; i < count; ++i) {
        int id = moduleIds[i];
        bool bypassed = (i < bypassStates.size()) ? bypassStates[i] : false;
        int occ = (i < occurrenceIndices.size()) ? occurrenceIndices[i] : 0;
        auto mod = AudioEngineManager::getInstance().getSlotInstance(id, occ);
        if (!mod) {
            mod = AudioEngineManager::getInstance().allocateSlotInstance(id, occ, sr);
        }
        if (mod) {
            mod->setBypass(bypassed);
            newChain.push_back(mod);
        }
    }
    targetTrack->dspChain->setModuleOrder(newChain);
}




void AudioEngine::clearAudio() {
    isPlaying_.store(false, std::memory_order_release);
    playhead_.store(0, std::memory_order_relaxed);
    masterPlayhead_.store(0, std::memory_order_relaxed);
    {
        std::lock_guard<std::mutex> lock(audioMutex_);
        audioBuffer_.clear();
        std::atomic_store(&singleTrackSnapshot_, std::shared_ptr<SingleTrackBuffer>(nullptr));
    }
    {
        std::lock_guard<std::mutex> lock(mixerMutex_);
        tracks_.clear();
        auto emptySnap = std::make_shared<std::vector<std::shared_ptr<MixerTrack>>>();
        std::atomic_store(&activeTracksSnapshot_, emptySnap);
    }
}
