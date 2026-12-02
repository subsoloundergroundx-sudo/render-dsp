#pragma once
#include <vector>
#include <cmath>
#include <algorithm>
#include "LinearPhaseFIR.h"
#include "OversamplingStage.h"

/**
 * DPC_ClipperDSP (Mastering Detail-Preserving Clipper with Oversampling)
 *
 * Professional DSP implementation matching the specification:
 * - enableDPC: Toggle para preservação de detalhes (microtransientes e harmônicos)
 * - enableOS: Toggle para Oversampling com filtro anti-aliasing sinc
 * - osFactor: Fator de Oversampling (2x, 4x, 8x)
 * - sampleRate: Taxa de amostragem
 * - drive: Saturação / Ganho de entrada linear
 * - cutoffFreq: Frequência de corte do filtro de detalhes
 * - detailMix: Mix de intensidade dos detalhes
 * - lookAheadMs: Tempo de Look Ahead em milissegundos
 *
 * Signal Flow:
 * 1. Upsampling (se enableOS ativo)
 * 2. Estágio de Saturação / Clipping Principal
 * 3. Preservação de Detalhes (DPC):
 *    - extractDetailSignal()
 *    - applyLinearPhaseFilter(cutoffFreq)
 *    - applyLookaheadDelay(lookAheadMs)
 *    - recombineDetail(detailMix)
 * 4. Downsampling e Filtro Anti-Aliasing (se enableOS ativo)
 */
class DPC_ClipperDSP {
public:
    // Parâmetros de Controle
    bool enableDPC = true;       // Toggle para preservação de detalhes
    bool enableOS = true;         // Toggle para Oversampling
    int  osFactor = 2;            // Fator de Oversampling (2x, 4x, 8x)
    
    float sampleRate = 48000.0f;  // Taxa de amostragem
    float drive = 1.0f;           // Saturação / Ganho de entrada linear
    float cutoffFreq = 8000.0f;   // Frequência de corte do filtro de detalhes
    float detailMix = 0.5f;       // Mix de intensidade dos detalhes
    float lookAheadMs = 0.35f;    // Tempo de Look Ahead em ms

    DPC_ClipperDSP() {
        setSampleRate(48000.0f);
        setCutoffFreq(8000.0f);
        setDrive(1.0f);
        setDetailMix(0.5f);
        setLookAheadMs(0.35f);
        setEnableDPC(true);
        setEnableOS(true);
        setOsFactor(2);
        reset();
    }

    void setSampleRate(float sr) {
        if (sr > 0.0f) {
            sampleRate = sr;
            updateFilters();
        }
    }

    void setCutoffFreq(float cutoff) {
        cutoffFreq = std::clamp(cutoff, 200.0f, 20000.0f);
        updateFilters();
    }

    void setDrive(float d) {
        drive = std::max(0.01f, d);
    }

    void setDetailMix(float mix) {
        detailMix = std::clamp(mix, 0.0f, 2.0f);
    }

    void setLookAheadMs(float ms) {
        lookAheadMs = std::clamp(ms, 0.0f, 10.0f);
    }

    void setLookAheadSamples(int samples) {
        if (sampleRate > 0.0f) {
            lookAheadMs = (static_cast<float>(samples) / sampleRate) * 1000.0f;
        }
    }

    int getLookAheadSamples() const {
        return static_cast<int>(std::round((lookAheadMs * 0.001f) * sampleRate));
    }

    void setEnableDPC(bool enable) {
        enableDPC = enable;
    }

    void setEnableOS(bool enable) {
        enableOS = enable;
    }

    void setOsFactor(int factor) {
        if (factor <= 2) osFactor = 2;
        else if (factor <= 4) osFactor = 4;
        else osFactor = 8;
        oversampler_.setFactor(osFactor);
        updateFilters();
    }

    void reset() {
        oversampler_.reset();
        firFilter_.reset();
        delayBufferL_.assign(MAX_DELAY_SAMPLES, 0.0f);
        delayBufferR_.assign(MAX_DELAY_SAMPLES, 0.0f);
        delayWritePos_ = 0;
    }

    /**
     * Processamento de bloco (Stereo Interleaved [L, R, L, R...])
     */
    void processBlock(float* inputBuffer, float* outputBuffer, int numSamples) {
        if (!inputBuffer || !outputBuffer || numSamples <= 0) return;

        int activeFactor = (enableOS && osFactor > 1) ? osFactor : 1;
        int oversampledFrames = numSamples * activeFactor;

        // Ensure internal buffers capacity
        if ((int)osBufferIn_.size() < oversampledFrames * 2) {
            osBufferIn_.resize(oversampledFrames * 2);
            osBufferOut_.resize(oversampledFrames * 2);
        }

        // 1. Aplica Oversampling na entrada (se ativado)
        if (enableOS && activeFactor > 1) {
            oversampler_.upsample(inputBuffer, osBufferIn_.data(), numSamples);
        } else {
            std::copy(inputBuffer, inputBuffer + numSamples * 2, osBufferIn_.data());
        }

        float effectiveSampleRate = sampleRate * activeFactor;
        int lookAheadSamples = static_cast<int>(std::round((lookAheadMs * 0.001f) * effectiveSampleRate));
        int firDelay = firFilter_.getGroupDelay();
        int totalDelay = std::clamp(lookAheadSamples + firDelay, 0, MAX_DELAY_SAMPLES - 1);

        float* workIn = osBufferIn_.data();
        float* workOut = osBufferOut_.data();

        // 2 & 3. Processamento em taxa oversampled
        for (int i = 0; i < oversampledFrames; ++i) {
            float inL = workIn[i * 2];
            float inR = workIn[i * 2 + 1];

            // 2. Estágio de Saturação / Clipping Principal
            float drivenL = inL * drive;
            float drivenR = inR * drive;

            float clippedL = std::clamp(drivenL, -1.0f, 1.0f);
            float clippedR = std::clamp(drivenR, -1.0f, 1.0f);

            // 3. Processamento de Preservação de Detalhes (DPC)
            if (enableDPC) {
                // extractDetailSignal(): Isola a perda dos picos
                float detailL = drivenL - clippedL;
                float detailR = drivenR - clippedR;

                // applyLinearPhaseFilter(cutoffFreq): Filtro FIR de fase linear
                float filteredDetailL = 0.0f;
                float filteredDetailR = 0.0f;
                firFilter_.processSample(detailL, detailR, filteredDetailL, filteredDetailR);

                // applyLookaheadDelay(lookAheadMs): Alinhamento temporal com buffer circular
                delayBufferL_[delayWritePos_] = clippedL;
                delayBufferR_[delayWritePos_] = clippedR;

                int readPos = (delayWritePos_ - totalDelay + MAX_DELAY_SAMPLES) % MAX_DELAY_SAMPLES;
                float delayedClippedL = delayBufferL_[readPos];
                float delayedClippedR = delayBufferR_[readPos];

                delayWritePos_ = (delayWritePos_ + 1) % MAX_DELAY_SAMPLES;

                // recombineDetail(detailMix): Recombina o sinal clipado atrasado com detalhe filtrado
                workOut[i * 2]     = delayedClippedL + filteredDetailL * detailMix;
                workOut[i * 2 + 1] = delayedClippedR + filteredDetailR * detailMix;
            } else {
                workOut[i * 2]     = clippedL;
                workOut[i * 2 + 1] = clippedR;
            }
        }

        // 4. Downsampling e Filtro Anti-Aliasing (se ativado)
        if (enableOS && activeFactor > 1) {
            oversampler_.downsample(osBufferOut_.data(), outputBuffer, numSamples);
        } else {
            std::copy(osBufferOut_.data(), osBufferOut_.data() + numSamples * 2, outputBuffer);
        }
    }

private:
    void updateFilters() {
        int activeFactor = (enableOS && osFactor > 1) ? osFactor : 1;
        float currentWorkingSr = sampleRate * activeFactor;
        firFilter_.setCutoff(cutoffFreq, currentWorkingSr);
    }

    static constexpr int MAX_DELAY_SAMPLES = 2048;

    OversamplingStage oversampler_{8, 32};
    LinearPhaseFIR firFilter_{31};

    std::vector<float> osBufferIn_;
    std::vector<float> osBufferOut_;

    std::vector<float> delayBufferL_{MAX_DELAY_SAMPLES, 0.0f};
    std::vector<float> delayBufferR_{MAX_DELAY_SAMPLES, 0.0f};
    int delayWritePos_ = 0;
};
