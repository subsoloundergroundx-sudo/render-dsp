#pragma once

#include "DspModule.h"
#include <vector>
#include <array>
#include <atomic>
#include <mutex>
#include <cmath>
#include <algorithm>

/**
 * DSP: SPIFF TEXTURE - PROCESSADOR ESPECTRAL DE TRANSIENTES
 * 
 * Surgical Spectral Transient Processor inspired by Oeksound Spiff.
 * Analyzes audio across individual frequency bins using STFT overlap-add.
 * Can BOOST or CUT transient information with adaptive smart thresholding,
 * lookahead anticipation, attack/decay ballistics, and delta audition mode.
 */
class SpiffTextureModule : public DspModule {
public:
    enum ModoProcessamento {
        REALTIME = 0,
        OFFLINE_RENDER = 1
    };

    enum ModoOperacao {
        BOOST = 0,
        CUT = 1
    };

    enum ModoAudicao {
        NORMAL = 0,
        DELTA = 1
    };

    struct TelemetryData {
        float peakActivity = 0.0f;
        float spectralFlux = 0.0f;
        float currentThreshold = 0.0f;
        int activeBands = 0;
        float meanGainFactor = 1.0f;
        float inputRms = 0.0f;
        float outputRms = 0.0f;
        int fftSize = 512;
        int operationMode = 0; // 0=BOOST, 1=CUT
        int auditionMode = 0;  // 0=NORMAL, 1=DELTA
        bool smartActive = true;
    };

    SpiffTextureModule();
    ~SpiffTextureModule() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Configuration controls matching ConfigDSP
    void setModoProcessamento(ModoProcessamento modo);
    ModoProcessamento getModoProcessamento() const { return modoProcessamento_.load(); }

    void setModoOperacao(ModoOperacao modo);
    ModoOperacao getModoOperacao() const { return modoOperacao_.load(); }

    void setModoAudicao(ModoAudicao modo);
    ModoAudicao getModoAudicao() const { return modoAudicao_.load(); }

    void setLookaheadAmostras(int amostras);
    int getLookaheadAmostras() const { return lookaheadAmostras_.load(); }

    void setProfundidade(float profundidade); // 0.0 to 1.0 (depth)
    float getProfundidade() const { return profundidade_.load(); }

    void setSensibilidadeBase(float sensibilidade); // 0.0 to 1.0
    float getSensibilidadeBase() const { return sensibilidadeBase_.load(); }

    void setAtaqueDecaimento(float ataqueDecaimento); // 0.0 to 1.0
    float getAtaqueDecaimento() const { return ataqueDecaimento_.load(); }

    void setModoSmartAtivo(bool ativo);
    bool isModoSmartAtivo() const { return modoSmartAtivo_.load(); }

    void setLowCutHz(float hz);
    void setHighCutHz(float hz);

    // Telemetry readouts for UI visualization
    void getTelemetry(TelemetryData& outData) const;
    void getSpectralCurve(float* outGainCurve, int numPoints) const;

private:
    int configurarTamanhoFFT(ModoProcessamento modo);
    void initBuffers();
    void processStftChannel(const float* inDelayed, float* outStream, int numFrames, int channel);

    // Module parameters
    std::atomic<ModoProcessamento> modoProcessamento_{REALTIME};
    std::atomic<ModoOperacao> modoOperacao_{BOOST};
    std::atomic<ModoAudicao> modoAudicao_{NORMAL};
    std::atomic<int> lookaheadAmostras_{480}; // ~10ms at 48kHz
    std::atomic<float> profundidade_{0.5f};
    std::atomic<float> sensibilidadeBase_{0.5f};
    std::atomic<float> ataqueDecaimento_{0.5f};
    std::atomic<bool> modoSmartAtivo_{true};
    std::atomic<float> lowCutHz_{20.0f};
    std::atomic<float> highCutHz_{20000.0f};

    // Lookahead Ring Buffer
    std::vector<float> lookaheadBufferL_;
    std::vector<float> lookaheadBufferR_;
    size_t ringWriteIndex_ = 0;
    size_t ringCapacity_ = 192000;

    // STFT Configuration
    int fftSize_ = 512;
    int hopSize_ = 128; // 75% overlap
    std::vector<float> windowCoeffs_;

    // Per-channel STFT Buffers (Left = 0, Right = 1)
    struct ChannelState {
        std::vector<float> inFifo;
        size_t inFifoPos = 0;
        std::vector<float> outAccumulator;
        size_t outReadPos = 0;

        std::vector<float> realBuffer;
        std::vector<float> imagBuffer;
        std::vector<float> currentMagnitude;
        std::vector<float> prevMagnitude;
        std::vector<float> gainEnvelope;
    };
    ChannelState channels_[2];

    // Telemetry and UI monitoring
    mutable std::mutex telemetryMutex_;
    TelemetryData telemetry_;
    std::array<std::atomic<float>, 64> visualGainCurve_;

    // Real-time zero-allocation scratch buffers (Snapdragon / ARM NEON cache aligned)
    std::vector<float> scratchInL_;
    std::vector<float> scratchInR_;
    std::vector<float> scratchDelayedL_;
    std::vector<float> scratchDelayedR_;
    std::vector<float> scratchOutL_;
    std::vector<float> scratchOutR_;
};
