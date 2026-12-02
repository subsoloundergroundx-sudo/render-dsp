#include "SpiffTextureModule.h"
#include <cmath>
#include <cstring>
#include <algorithm>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

// Fast in-place Radix-2 Cooley-Tukey FFT & IFFT
static void radix2Fft(std::vector<float>& real, std::vector<float>& imag, int n, bool inverse) {
    int j = 0;
    for (int i = 0; i < n - 1; ++i) {
        if (i < j) {
            std::swap(real[i], real[j]);
            std::swap(imag[i], imag[j]);
        }
        int k = n >> 1;
        while (k <= j) {
            j -= k;
            k >>= 1;
        }
        j += k;
    }

    for (int len = 2; len <= n; len <<= 1) {
        double angle = (inverse ? 2.0 : -2.0) * M_PI / len;
        double wlenCos = std::cos(angle);
        double wlenSin = std::sin(angle);
        int halfLen = len >> 1;

        for (int i = 0; i < n; i += len) {
            double wCos = 1.0;
            double wSin = 0.0;
            for (int k = 0; k < halfLen; ++k) {
                float uR = real[i + k];
                float uI = imag[i + k];
                float vR = static_cast<float>(real[i + k + halfLen] * wCos - imag[i + k + halfLen] * wSin);
                float vI = static_cast<float>(real[i + k + halfLen] * wSin + imag[i + k + halfLen] * wCos);

                real[i + k] = uR + vR;
                imag[i + k] = uI + vI;
                real[i + k + halfLen] = uR - vR;
                imag[i + k + halfLen] = uI - vI;

                double nextWCos = wCos * wlenCos - wSin * wlenSin;
                double nextWSin = wCos * wlenSin + wSin * wlenCos;
                wCos = nextWCos;
                wSin = nextWSin;
            }
        }
    }

    if (inverse) {
        float invN = 1.0f / static_cast<float>(n);
        for (int i = 0; i < n; ++i) {
            real[i] *= invN;
            imag[i] *= invN;
        }
    }
}

// Selective peak saturation for transient boost
static inline float aplicarSaturacaoSeletiva(float val) {
    if (val > 1.0f) {
        return 1.0f + 0.35f * std::tanh((val - 1.0f) * 1.8f);
    }
    return val;
}

SpiffTextureModule::SpiffTextureModule() {
    id_ = 16;
    sampleRate_ = 48000;
    fftSize_ = configurarTamanhoFFT(modoProcessamento_.load());
    hopSize_ = fftSize_ / 4; // 75% overlap
    initBuffers();
    for (auto& b : visualGainCurve_) {
        b.store(1.0f);
    }
}

void SpiffTextureModule::setSampleRate(int sampleRate) {
    if (sampleRate <= 0) sampleRate = 48000;
    sampleRate_ = sampleRate;
    initBuffers();
}

int SpiffTextureModule::configurarTamanhoFFT(ModoProcessamento modo) {
    if (modo == OFFLINE_RENDER) {
        return 8192; // Alta resolução espectral para bounce
    } else {
        return 512;  // Baixa latência para monitoramento
    }
}

void SpiffTextureModule::setModoProcessamento(ModoProcessamento modo) {
    modoProcessamento_.store(modo);
    int newFftSize = configurarTamanhoFFT(modo);
    if (newFftSize != fftSize_) {
        fftSize_ = newFftSize;
        hopSize_ = fftSize_ / 4;
        initBuffers();
    }
}

void SpiffTextureModule::setModoOperacao(ModoOperacao modo) {
    modoOperacao_.store(modo);
}

void SpiffTextureModule::setModoAudicao(ModoAudicao modo) {
    modoAudicao_.store(modo);
}

void SpiffTextureModule::setLookaheadAmostras(int amostras) {
    lookaheadAmostras_.store(std::clamp(amostras, 0, static_cast<int>(ringCapacity_ / 2)));
}

void SpiffTextureModule::setProfundidade(float profundidade) {
    profundidade_.store(std::clamp(profundidade, 0.0f, 1.0f));
}

void SpiffTextureModule::setSensibilidadeBase(float sensibilidade) {
    sensibilidadeBase_.store(std::clamp(sensibilidade, 0.0f, 1.0f));
}

void SpiffTextureModule::setAtaqueDecaimento(float ataqueDecaimento) {
    ataqueDecaimento_.store(std::clamp(ataqueDecaimento, 0.0f, 1.0f));
}

void SpiffTextureModule::setModoSmartAtivo(bool ativo) {
    modoSmartAtivo_.store(ativo);
}

void SpiffTextureModule::setLowCutHz(float hz) {
    lowCutHz_.store(std::clamp(hz, 20.0f, 20000.0f));
}

void SpiffTextureModule::setHighCutHz(float hz) {
    highCutHz_.store(std::clamp(hz, 20.0f, 20000.0f));
}

void SpiffTextureModule::reset() {
    std::fill(lookaheadBufferL_.begin(), lookaheadBufferL_.end(), 0.0f);
    std::fill(lookaheadBufferR_.begin(), lookaheadBufferR_.end(), 0.0f);
    ringWriteIndex_ = 0;

    for (int ch = 0; ch < 2; ++ch) {
        std::fill(channels_[ch].inFifo.begin(), channels_[ch].inFifo.end(), 0.0f);
        channels_[ch].inFifoPos = 0;
        std::fill(channels_[ch].outAccumulator.begin(), channels_[ch].outAccumulator.end(), 0.0f);
        channels_[ch].outReadPos = 0;
        std::fill(channels_[ch].prevMagnitude.begin(), channels_[ch].prevMagnitude.end(), 0.0f);
        std::fill(channels_[ch].gainEnvelope.begin(), channels_[ch].gainEnvelope.end(), 1.0f);
    }
    for (auto& b : visualGainCurve_) {
        b.store(1.0f);
    }
}

void SpiffTextureModule::initBuffers() {
    ringCapacity_ = static_cast<size_t>(sampleRate_ * 1.0); // 1 sec lookahead
    lookaheadBufferL_.assign(ringCapacity_, 0.0f);
    lookaheadBufferR_.assign(ringCapacity_, 0.0f);
    ringWriteIndex_ = 0;

    // Periodic Hann Window
    windowCoeffs_.assign(fftSize_, 0.0f);
    for (int i = 0; i < fftSize_; ++i) {
        windowCoeffs_[i] = static_cast<float>(0.5 * (1.0 - std::cos(2.0 * M_PI * i / fftSize_)));
    }

    for (int ch = 0; ch < 2; ++ch) {
        // FIFO has capacity of 2 * fftSize_ to store continuous incoming stream
        channels_[ch].inFifo.assign(fftSize_ * 2, 0.0f);
        channels_[ch].inFifoPos = 0;
        
        // Accumulator has capacity of 4 * fftSize_ for continuous smooth overlap-add
        channels_[ch].outAccumulator.assign(fftSize_ * 4, 0.0f);
        channels_[ch].outReadPos = 0;

        channels_[ch].realBuffer.assign(fftSize_, 0.0f);
        channels_[ch].imagBuffer.assign(fftSize_, 0.0f);
        channels_[ch].currentMagnitude.assign(fftSize_ / 2 + 1, 0.0f);
        channels_[ch].prevMagnitude.assign(fftSize_ / 2 + 1, 0.0f);
        channels_[ch].gainEnvelope.assign(fftSize_ / 2 + 1, 1.0f);
    }

    // Pre-allocated real-time scratchpads (Zero-allocation in audio callback)
    scratchInL_.assign(8192, 0.0f);
    scratchInR_.assign(8192, 0.0f);
    scratchDelayedL_.assign(8192, 0.0f);
    scratchDelayedR_.assign(8192, 0.0f);
    scratchOutL_.assign(8192, 0.0f);
    scratchOutR_.assign(8192, 0.0f);
}

void SpiffTextureModule::processStftChannel(const float* inDelayed, float* outStream, int numFrames, int channel) {
    ChannelState& state = channels_[channel];
    float depth = profundidade_.load();
    float sensBase = sensibilidadeBase_.load();
    float decayParam = ataqueDecaimento_.load();
    bool isSmart = modoSmartAtivo_.load();
    ModoOperacao opMode = modoOperacao_.load();
    ModoAudicao auditMode = modoAudicao_.load();

    float lowHz = lowCutHz_.load();
    float highHz = highCutHz_.load();
    float binHz = static_cast<float>(sampleRate_) / fftSize_;
    int lowBin = std::clamp(static_cast<int>(lowHz / binHz), 1, fftSize_ / 2);
    int highBin = std::clamp(static_cast<int>(highHz / binHz), lowBin, fftSize_ / 2);

    int numBins = fftSize_ / 2 + 1;
    // For 75% overlap periodic Hann window: sum of squared windows = 1.5
    // Normalization factor to achieve exact unity gain reconstruction = 2.0 / 3.0
    const float olaNorm = 2.0f / 3.0f;

    size_t fifoCap = state.inFifo.size();
    size_t accumCap = state.outAccumulator.size();

    for (int i = 0; i < numFrames; ++i) {
        // Store incoming sample in input FIFO
        state.inFifo[state.inFifoPos] = inDelayed[i];
        state.inFifoPos = (state.inFifoPos + 1) % fifoCap;

        // Trigger STFT frame every hopSize_ samples
        if (state.inFifoPos % hopSize_ == 0) {
            // Extract the most recent fftSize_ samples from FIFO and apply window
            for (int k = 0; k < fftSize_; ++k) {
                size_t fifoIdx = (state.inFifoPos + fifoCap - fftSize_ + k) % fifoCap;
                state.realBuffer[k] = state.inFifo[fifoIdx] * windowCoeffs_[k];
                state.imagBuffer[k] = 0.0f;
            }

            // 1. Transformada de Fourier
            radix2Fft(state.realBuffer, state.imagBuffer, fftSize_, false);

            // Compute spectral magnitudes and sum for statistics (zero heap allocations)
            std::vector<float>& currentMag = state.currentMagnitude;
            float sumMag = 0.0f;
            for (int k = 0; k < numBins; ++k) {
                float r = state.realBuffer[k];
                float im = state.imagBuffer[k];
                float m = std::sqrt(r * r + im * im);
                currentMag[k] = m;
                sumMag += m;
            }

            // 2. Análise Adaptativa Smart (Ajuste Dinâmico do Limiar)
            float limiarAdaptativo;
            if (isSmart) {
                float meanMag = sumMag / static_cast<float>(numBins);
                limiarAdaptativo = meanMag * (0.05f + sensBase * 0.45f);
            } else {
                limiarAdaptativo = (0.002f + sensBase * 0.08f);
            }

            // 3. Processamento Cirúrgico por Banda de Frequência
            float decayFactor = 0.60f + 0.38f * (1.0f - decayParam);
            int activeTransientsCount = 0;

            for (int banda = 1; banda < numBins - 1; ++banda) {
                if (banda < lowBin || banda > highBin) {
                    continue;
                }

                // Detecção de variação dinâmica na banda espectral
                float variacaoEnergia = currentMag[banda] - state.prevMagnitude[banda];
                float gain = state.gainEnvelope[banda];

                if (variacaoEnergia > limiarAdaptativo) {
                    activeTransientsCount++;
                    // CalcularFatorModulacao(variacaoEnergia, depth)
                    float excessRatio = (variacaoEnergia - limiarAdaptativo) / (limiarAdaptativo + 1e-6f);
                    float targetBoost = 1.0f + std::tanh(excessRatio * 0.5f) * depth * 3.0f;
                    gain = targetBoost;
                } else {
                    // Aplicação de envelope de decaimento suave
                    gain = 1.0f + (gain - 1.0f) * decayFactor;
                }
                state.gainEnvelope[banda] = gain;

                float origM = currentMag[banda];
                float newM = origM;

                if (opMode == BOOST) {
                    // Acentuação com saturação de pico opcional
                    newM = aplicarSaturacaoSeletiva(origM * gain);
                } else if (opMode == CUT) {
                    // Atenuação / Amaciamento cirúrgico da frequência
                    newM = origM / std::max(gain, 1.0f);
                }

                // 4. Modo Delta (Auditar apenas a diferença / sinal transiente isolado)
                float finalM = newM;
                if (auditMode == DELTA) {
                    if (opMode == BOOST) {
                        finalM = std::max(0.0f, newM - origM) * (1.0f + depth * 2.5f);
                    } else {
                        finalM = std::max(0.0f, origM - newM) * (1.0f + depth * 2.5f);
                    }
                }

                // Modulate complex spectrum preserving original acoustic phase
                if (origM > 1e-7f) {
                    float scale = finalM / origM;
                    state.realBuffer[banda] *= scale;
                    state.imagBuffer[banda] *= scale;

                    // Mirror conjugate for real IFFT
                    int mirror = fftSize_ - banda;
                    state.realBuffer[mirror] = state.realBuffer[banda];
                    state.imagBuffer[mirror] = -state.imagBuffer[banda];
                }

                // Update visual curve for UI telemetry
                if (channel == 0 && (banda % std::max(1, numBins / 64) == 0)) {
                    int bIdx = (banda * 64) / numBins;
                    if (bIdx >= 0 && bIdx < 64) {
                        float oldG = visualGainCurve_[bIdx].load(std::memory_order_relaxed);
                        float currentG = (opMode == BOOST) ? gain : (1.0f / std::max(gain, 1.0f));
                        if (auditMode == DELTA) {
                            currentG = (gain - 1.0f) * depth * 2.0f + 1.0f;
                        }
                        visualGainCurve_[bIdx].store(oldG * 0.6f + currentG * 0.4f, std::memory_order_relaxed);
                    }
                }
            }

            // DC and Nyquist components
            if (auditMode == DELTA) {
                state.realBuffer[0] = 0.0f;
                state.imagBuffer[0] = 0.0f;
                state.realBuffer[fftSize_ / 2] = 0.0f;
                state.imagBuffer[fftSize_ / 2] = 0.0f;
            }

            // 5. Reconstrução Temporal (Síntese via IFFT)
            radix2Fft(state.realBuffer, state.imagBuffer, fftSize_, true);

            // Synthesis windowing & Overlap-Add accumulation
            // The synthesized frame is placed at the current read write offset
            size_t accumWritePos = (state.outReadPos + (fftSize_ - hopSize_)) % accumCap;
            for (int k = 0; k < fftSize_; ++k) {
                size_t accIdx = (accumWritePos + k) % accumCap;
                state.outAccumulator[accIdx] += state.realBuffer[k] * windowCoeffs_[k] * olaNorm;
            }

            // Update previous magnitude history without reallocation
            std::copy(currentMag.begin(), currentMag.end(), state.prevMagnitude.begin());
        }

        // Pull synthesized sample from accumulator
        float synthesizedSample = state.outAccumulator[state.outReadPos];
        state.outAccumulator[state.outReadPos] = 0.0f; // Clear after read
        state.outReadPos = (state.outReadPos + 1) % accumCap;

        outStream[i] = synthesizedSample;
    }
}

void SpiffTextureModule::process(float* buffer, int numFrames) {
    if (bypass_ || !buffer || numFrames <= 0) return;

    if (scratchInL_.size() < static_cast<size_t>(numFrames)) {
        size_t newCap = std::max(static_cast<size_t>(numFrames * 2), static_cast<size_t>(4096));
        scratchInL_.resize(newCap);
        scratchInR_.resize(newCap);
        scratchDelayedL_.resize(newCap);
        scratchDelayedR_.resize(newCap);
        scratchOutL_.resize(newCap);
        scratchOutR_.resize(newCap);
    }

    float* inL = scratchInL_.data();
    float* inR = scratchInR_.data();
    float* delayedL = scratchDelayedL_.data();
    float* delayedR = scratchDelayedR_.data();
    float* outL = scratchOutL_.data();
    float* outR = scratchOutR_.data();

    int lookaheadFrames = lookaheadAmostras_.load();
    float inSqSum = 0.0f;

    // 1. Write input into lookahead buffer
    for (int i = 0; i < numFrames; ++i) {
        float l = buffer[i * 2];
        float r = buffer[i * 2 + 1];
        inL[i] = l;
        inR[i] = r;
        inSqSum += (l * l + r * r) * 0.5f;

        lookaheadBufferL_[ringWriteIndex_] = l;
        lookaheadBufferR_[ringWriteIndex_] = r;
        ringWriteIndex_ = (ringWriteIndex_ + 1) % ringCapacity_;
    }

    // 2. Read lookahead anticipation stream
    size_t delayedReadPos = (ringWriteIndex_ + ringCapacity_ - lookaheadFrames - numFrames) % ringCapacity_;
    for (int i = 0; i < numFrames; ++i) {
        size_t idx = (delayedReadPos + i) % ringCapacity_;
        delayedL[i] = lookaheadBufferL_[idx];
        delayedR[i] = lookaheadBufferR_[idx];
    }

    // 3. Process STFT on Left and Right channels
    processStftChannel(delayedL, outL, numFrames, 0);
    processStftChannel(delayedR, outR, numFrames, 1);

    // 4. Output back to interleaved stream
    float outSqSum = 0.0f;
    for (int i = 0; i < numFrames; ++i) {
        float l = outL[i];
        float r = outR[i];
        buffer[i * 2] = l;
        buffer[i * 2 + 1] = r;
        outSqSum += (l * l + r * r) * 0.5f;
    }

    // Update Telemetry (non-blocking for real-time audio thread)
    {
        std::unique_lock<std::mutex> lock(telemetryMutex_, std::try_to_lock);
        if (lock.owns_lock()) {
            telemetry_.inputRms = std::sqrt(inSqSum / static_cast<float>(numFrames));
            telemetry_.outputRms = std::sqrt(outSqSum / static_cast<float>(numFrames));
            telemetry_.fftSize = fftSize_;
            telemetry_.operationMode = static_cast<int>(modoOperacao_.load());
            telemetry_.auditionMode = static_cast<int>(modoAudicao_.load());
            telemetry_.smartActive = modoSmartAtivo_.load();
        }
    }
}

void SpiffTextureModule::getTelemetry(TelemetryData& outData) const {
    std::lock_guard<std::mutex> lock(telemetryMutex_);
    outData = telemetry_;
}

void SpiffTextureModule::getSpectralCurve(float* outGainCurve, int numPoints) const {
    if (!outGainCurve || numPoints <= 0) return;
    int count = std::min(numPoints, 64);
    for (int i = 0; i < count; ++i) {
        outGainCurve[i] = visualGainCurve_[i].load(std::memory_order_relaxed);
    }
}
