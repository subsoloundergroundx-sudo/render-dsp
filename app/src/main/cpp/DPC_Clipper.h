#pragma once
#include <vector>
#include <cmath>
#include <algorithm>
#include "LinearPhaseFIR.h"

/**
 * DPC_Clipper (Detail-Preserving Clipper)
 *
 * Professional mastering DSP module that preserves delicate transient details
 * and high-frequency harmonics during heavy clipping:
 *
 * 1. Drives & applies primary soft/hard saturation.
 * 2. Computes the standard clipped signal.
 * 3. When DPC is enabled:
 *    - Isolates detail loss: detail = saturatedInput - clippedSignal.
 *    - Filters the detail signal through a linear-phase FIR filter.
 *    - Delays the clipped signal by the lookahead / FIR group delay to achieve
 *      perfect phase alignment.
 *    - Re-injects the detail signal with adjustable detailMix.
 * 4. When DPC is disabled:
 *    - Returns the standard clipped signal directly.
 */
class DPC_Clipper {
public:
    DPC_Clipper() {
        setSampleRate(48000.0f);
        setCutoffFreq(8000.0f);
        setDrive(1.0f);
        setDetailMix(0.5f);
        setLookAhead(15);
        setEnableDPC(true);
        reset();
    }

    void setSampleRate(float sr) {
        if (sr > 0.0f) {
            sampleRate_ = sr;
            firFilter_.setCutoff(cutoffFreq_, sampleRate_);
        }
    }

    void setCutoffFreq(float cutoff) {
        cutoffFreq_ = std::clamp(cutoff, 500.0f, 20000.0f);
        firFilter_.setCutoff(cutoffFreq_, sampleRate_);
    }

    void setDrive(float drive) {
        drive_ = std::max(0.1f, drive);
    }

    void setDetailMix(float mix) {
        detailMix_ = std::clamp(mix, 0.0f, 2.0f);
    }

    void setLookAhead(int samples) {
        lookAhead_ = std::clamp(samples, 0, MAX_LOOKAHEAD);
    }

    void setEnableDPC(bool enable) {
        enableDPC_ = enable;
    }

    bool getEnableDPC() const { return enableDPC_; }
    float getCutoffFreq() const { return cutoffFreq_; }
    float getDrive() const { return drive_; }
    float getDetailMix() const { return detailMix_; }
    int getLookAhead() const { return lookAhead_; }

    void reset() {
        firFilter_.reset();
        delayBufferL_.assign(MAX_LOOKAHEAD * 2, 0.0f);
        delayBufferR_.assign(MAX_LOOKAHEAD * 2, 0.0f);
        delayWritePos_ = 0;
    }

    /**
     * Stereo in-place or separate buffer processing
     * buffer format: interleaved L, R, L, R...
     */
    void process(float* inputBuffer, float* outputBuffer, int numFrames) {
        if (!inputBuffer || !outputBuffer || numFrames <= 0) return;

        int firDelay = firFilter_.getGroupDelay();
        int totalDelay = std::clamp(lookAhead_ + firDelay, 0, MAX_LOOKAHEAD * 2 - 1);
        const int delayBufMask = (MAX_LOOKAHEAD * 2) - 1;

        for (int i = 0; i < numFrames; ++i) {
            float inL = inputBuffer[i * 2];
            float inR = inputBuffer[i * 2 + 1];

            // 1. Aplica o ganho de entrada e saturação (Drive)
            float drivenL = inL * drive_;
            float drivenR = inR * drive_;

            // 2. Calcula o sinal clipado (hard clipper / bounded clipper)
            float clippedL = std::clamp(drivenL, -1.0f, 1.0f);
            float clippedR = std::clamp(drivenR, -1.0f, 1.0f);

            if (enableDPC_) {
                // 3. Isola a perda de detalhes (diferença entre o sinal com drive e o clipado)
                float detailLossL = drivenL - clippedL;
                float detailLossR = drivenR - clippedR;

                // 4. Filtra o sinal de detalhe com filtro de fase linear
                float filteredDetailL = 0.0f;
                float filteredDetailR = 0.0f;
                firFilter_.processSample(detailLossL, detailLossR, filteredDetailL, filteredDetailR);

                // 5. Adiciona atraso de Look Ahead ao sinal clipado para compensar a latência e alinhar fases
                delayBufferL_[delayWritePos_] = clippedL;
                delayBufferR_[delayWritePos_] = clippedR;

                int readPos = (delayWritePos_ - totalDelay + (MAX_LOOKAHEAD * 2)) & delayBufMask;
                float delayedClippedL = delayBufferL_[readPos];
                float delayedClippedR = delayBufferR_[readPos];

                delayWritePos_ = (delayWritePos_ + 1) & delayBufMask;

                // 6. Soma o sinal clipado atrasado com o detalhe filtrado (ponderado pelo detailMix)
                outputBuffer[i * 2]     = delayedClippedL + filteredDetailL * detailMix_;
                outputBuffer[i * 2 + 1] = delayedClippedR + filteredDetailR * detailMix_;
            } else {
                // Retorna apenas o sinal clipado padrão
                outputBuffer[i * 2]     = clippedL;
                outputBuffer[i * 2 + 1] = clippedR;
            }
        }
    }

private:
    static constexpr int MAX_LOOKAHEAD = 128;

    float sampleRate_ = 48000.0f;
    float cutoffFreq_ = 8000.0f;
    float drive_ = 1.0f;
    float detailMix_ = 0.5f;
    int lookAhead_ = 15;
    bool enableDPC_ = true;

    LinearPhaseFIR firFilter_{31};
    std::vector<float> delayBufferL_{256, 0.0f};
    std::vector<float> delayBufferR_{256, 0.0f};
    int delayWritePos_ = 0;
};
