#include "FftX.h"
#include <android/log.h>
#include <cmath>
#include <algorithm>

#define TAG "FftX_SpectralEq"
const float PI = 3.14159265358979323846f;
const float TWO_PI = 6.28318530717958647692f;
const float EPSILON = 1e-9f;

FftX::FftX() {
    inputFifoL_.resize(FFT_SIZE, 0.0f);
    inputFifoR_.resize(FFT_SIZE, 0.0f);
    outFifoL_.resize(FFT_SIZE, 0.0f);
    outFifoR_.resize(FFT_SIZE, 0.0f);
    hopBufL_.resize(HOP_SIZE, 0.0f);
    hopBufR_.resize(HOP_SIZE, 0.0f);

    // Periodic Hann Window for analysis and synthesis
    window_.resize(FFT_SIZE);
    for (int i = 0; i < FFT_SIZE; ++i) {
        window_[i] = 0.5f * (1.0f - std::cos(TWO_PI * i / FFT_SIZE));
    }

    fftBufferL_.resize(FFT_SIZE);
    fftBufferR_.resize(FFT_SIZE);

    currentMag_.resize(HALF_FFT, 0.0f);
    currentRes_.resize(HALF_FFT, 0.0f);
    currentGainDb_.resize(HALF_FFT, 0.0f);
    targetGainDb_.resize(HALF_FFT, 0.0f);
    maskingEnvelope_.resize(HALF_FFT, 0.0f);

    spectrumMag_.resize(HALF_FFT, 0.0f);
    dynamicCorrectionCurveDb_.resize(HALF_FFT, 0.0f);
    activeResonances_.resize(HALF_FFT, 0.0f);

    updateDelayLineSize();
}

void FftX::updateDelayLineSize() {
    // Total latency through OLA is (FFT_SIZE - HOP_SIZE) + Lookahead samples
    float lookaheadMs = lookaheadMs_.load(std::memory_order_relaxed);
    size_t extraLookahead = static_cast<size_t>(lookaheadMs * 0.001f * sampleRate_);
    delaySamples_ = (FFT_SIZE - HOP_SIZE) + extraLookahead;

    size_t maxDelay = std::max(delaySamples_ * 2 + 1024, static_cast<size_t>(FFT_SIZE * 4));
    if (delayBufferL_.size() != maxDelay) {
        delayBufferL_.assign(maxDelay, 0.0f);
        delayBufferR_.assign(maxDelay, 0.0f);
        delayWritePos_ = 0;
        delayReadPos_ = 0;
    }
}

void FftX::reset() {
    std::fill(inputFifoL_.begin(), inputFifoL_.end(), 0.0f);
    std::fill(inputFifoR_.begin(), inputFifoR_.end(), 0.0f);
    std::fill(outFifoL_.begin(), outFifoL_.end(), 0.0f);
    std::fill(outFifoR_.begin(), outFifoR_.end(), 0.0f);
    std::fill(hopBufL_.begin(), hopBufL_.end(), 0.0f);
    std::fill(hopBufR_.begin(), hopBufR_.end(), 0.0f);
    hopPos_ = 0;

    std::fill(currentGainDb_.begin(), currentGainDb_.end(), 0.0f);
    std::fill(targetGainDb_.begin(), targetGainDb_.end(), 0.0f);
    std::fill(currentMag_.begin(), currentMag_.end(), 0.0f);
    std::fill(currentRes_.begin(), currentRes_.end(), 0.0f);
    std::fill(maskingEnvelope_.begin(), maskingEnvelope_.end(), 0.0f);

    std::fill(delayBufferL_.begin(), delayBufferL_.end(), 0.0f);
    std::fill(delayBufferR_.begin(), delayBufferR_.end(), 0.0f);
    delayWritePos_ = 0;
    delayReadPos_ = 0;
}

void FftX::setSampleRate(int sampleRate) {
    if (sampleRate_ != sampleRate && sampleRate > 0) {
        sampleRate_ = sampleRate;
        updateDelayLineSize();
        reset();
    }
}

void FftX::setBypass(bool bypass) {
    if (bypass_ != bypass) {
        if (!bypass) {
            reset();
        }
        bypass_ = bypass;
    }
}

void FftX::setTame(float tame) {
    tame_ = std::clamp(tame, 0.0f, 1.0f);
}

void FftX::setRecover(float recover) {
    recover_ = std::clamp(recover, 0.0f, 1.0f);
}

void FftX::setBoost(float boost) {
    boost_ = std::clamp(boost, -1.0f, 1.0f);
}

void FftX::setThreshold(float threshDb) {
    thresholdDb_ = std::clamp(threshDb, -60.0f, 0.0f);
}

void FftX::setAttack(float attackMs) {
    attackMs_ = std::clamp(attackMs, 0.5f, 200.0f);
}

void FftX::setRelease(float releaseMs) {
    releaseMs_ = std::clamp(releaseMs, 5.0f, 1000.0f);
}

void FftX::setFilterBand(float lowFreq, float highFreq) {
    lowFreq_ = std::clamp(lowFreq, 20.0f, 20000.0f);
    highFreq_ = std::clamp(highFreq, 20.0f, 20000.0f);
}

void FftX::setMix(float mix) {
    mix_ = std::clamp(mix, 0.0f, 1.0f);
}

void FftX::setLookahead(float ms) {
    lookaheadMs_ = std::clamp(ms, 0.0f, 50.0f);
    updateDelayLineSize();
}

void FftX::setIntensity(float intensity) {
    intensity_ = std::clamp(intensity, 0.0f, 1.0f);
    // Map legacy intensity to tame and recover if they are at defaults
    tame_ = intensity * 0.6f;
    recover_ = intensity * 0.4f;
}

void FftX::setSharpness(float sharpness) {
    sharpness_ = std::clamp(sharpness, 0.1f, 10.0f);
}

void FftX::setOversampling(int factor) {
    oversampling_ = factor;
}

void FftX::process(float* buffer, int numFrames) {
    if (bypass_.load(std::memory_order_relaxed)) {
        return;
    }

    const float mix = mix_.load(std::memory_order_relaxed);
    const size_t bufSize = delayBufferL_.size();

    for (int i = 0; i < numFrames; ++i) {
        float inL = buffer[i * 2];
        float inR = buffer[i * 2 + 1];

        // Store into delay line for lookahead & dry signal alignment
        delayBufferL_[delayWritePos_] = inL;
        delayBufferR_[delayWritePos_] = inR;

        // Read time-aligned dry sample
        size_t readIdx = (delayWritePos_ + bufSize - delaySamples_) % bufSize;
        float dryL = delayBufferL_[readIdx];
        float dryR = delayBufferR_[readIdx];

        delayWritePos_ = (delayWritePos_ + 1) % bufSize;

        // Read processed audio from output FIFO
        float wetL = outFifoL_[hopPos_];
        float wetR = outFifoR_[hopPos_];

        // Parallel Dry/Wet Mix
        buffer[i * 2] = (1.0f - mix) * dryL + mix * wetL;
        buffer[i * 2 + 1] = (1.0f - mix) * dryR + mix * wetR;

        // Store current input in hop buffer
        hopBufL_[hopPos_] = inL;
        hopBufR_[hopPos_] = inR;

        hopPos_++;

        if (hopPos_ >= HOP_SIZE) {
            // Shift input FIFO left by HOP_SIZE and append new hop
            std::copy(inputFifoL_.begin() + HOP_SIZE, inputFifoL_.end(), inputFifoL_.begin());
            std::copy(inputFifoR_.begin() + HOP_SIZE, inputFifoR_.end(), inputFifoR_.begin());
            std::copy(hopBufL_.begin(), hopBufL_.end(), inputFifoL_.end() - HOP_SIZE);
            std::copy(hopBufR_.begin(), hopBufR_.end(), inputFifoR_.end() - HOP_SIZE);

            // Shift output FIFO left by HOP_SIZE and zero newly exposed tail
            std::copy(outFifoL_.begin() + HOP_SIZE, outFifoL_.end(), outFifoL_.begin());
            std::copy(outFifoR_.begin() + HOP_SIZE, outFifoR_.end(), outFifoR_.begin());
            std::fill(outFifoL_.end() - HOP_SIZE, outFifoL_.end(), 0.0f);
            std::fill(outFifoR_.end() - HOP_SIZE, outFifoR_.end(), 0.0f);

            // Execute Gullfoss Spectral Dynamic Engine
            processBlock();

            hopPos_ = 0;
        }
    }
}

void FftX::processBlock() {
    // 1. Windowing & Complex FFT Analysis
    for (int i = 0; i < FFT_SIZE; ++i) {
        fftBufferL_[i] = std::complex<float>(inputFifoL_[i] * window_[i], 0.0f);
        fftBufferR_[i] = std::complex<float>(inputFifoR_[i] * window_[i], 0.0f);
    }

    computeFFT(fftBufferL_, false);
    computeFFT(fftBufferR_, false);

    const float nyquist = sampleRate_ > 0 ? (sampleRate_ * 0.5f) : 24000.0f;
    const float binFreq = nyquist / static_cast<float>(HALF_FFT);
    const float lowF = std::min(lowFreq_.load(std::memory_order_relaxed), highFreq_.load(std::memory_order_relaxed));
    const float highF = std::max(lowFreq_.load(std::memory_order_relaxed), highFreq_.load(std::memory_order_relaxed));
    const float tame = tame_.load(std::memory_order_relaxed);
    const float recover = recover_.load(std::memory_order_relaxed);
    const float boost = boost_.load(std::memory_order_relaxed);
    const float threshDb = thresholdDb_.load(std::memory_order_relaxed);
    const float sharpness = sharpness_.load(std::memory_order_relaxed);
    const float attackMs = attackMs_.load(std::memory_order_relaxed);
    const float releaseMs = releaseMs_.load(std::memory_order_relaxed);

    // 2. Extract Spectral Magnitudes
    for (int i = 0; i < HALF_FFT; ++i) {
        float magL = std::abs(fftBufferL_[i]);
        float magR = std::abs(fftBufferR_[i]);
        currentMag_[i] = (magL + magR) * 0.5f;
    }

    // 3. Compute Auditory Masking Threshold / Critical Band Envelope
    computeAuditoryMasking();

    // 4. Dynamic Time Constants per Hop
    const float hopTimeSec = static_cast<float>(HOP_SIZE) / static_cast<float>(sampleRate_ > 0 ? sampleRate_ : 48000);
    const float alphaAttack = 1.0f - std::exp(-hopTimeSec / (std::max(0.001f, attackMs * 0.001f)));
    const float alphaRelease = 1.0f - std::exp(-hopTimeSec / (std::max(0.005f, releaseMs * 0.001f)));

    float totalCut = 0.0f;
    float totalBoost = 0.0f;
    float mCut = 0.0f;
    float mBoost = 0.0f;
    int activeCount = 0;

    // 5. Calculate Spectral Correction per Frequency Bin
    for (int i = 0; i < HALF_FFT; ++i) {
        float freq = i * binFreq;
        float mag = currentMag_[i];
        float mask = maskingEnvelope_[i];

        // Convert to dB
        float magDb = 20.0f * std::log10(mag + EPSILON);
        float maskDb = 20.0f * std::log10(mask + EPSILON);
        float deltaDb = magDb - maskDb; // Positive = prominent peak, Negative = masked valley

        // Band limit transition weighting (smooth roll-off outside lowCut / highCut)
        float bandWeight = 1.0f;
        if (freq < lowF) {
            float ratio = freq / std::max(20.0f, lowF);
            bandWeight = ratio * ratio;
        } else if (freq > highF) {
            float ratio = highF / std::max(highF, freq);
            bandWeight = ratio * ratio;
        }

        // Noise gate / Sensitivity threshold
        float gate = 1.0f;
        if (magDb < threshDb) {
            gate = std::clamp((magDb - (threshDb - 18.0f)) / 18.0f, 0.0f, 1.0f);
        }

        // --- TAME CALCULATION (Resonance & Buildup Suppression) ---
        float tameDb = 0.0f;
        if (deltaDb > 0.0f && tame > 0.001f) {
            float excess = deltaDb * sharpness;
            tameDb = -tame * std::min(24.0f, excess * 1.6f) * gate;
            currentRes_[i] = std::clamp(-tameDb / 12.0f, 0.0f, 1.0f);
        } else {
            currentRes_[i] = 0.0f;
        }

        // --- RECOVER CALCULATION (Clarity & Masked Detail Restoration) ---
        float recoverDb = 0.0f;
        if (deltaDb < 0.0f && recover > 0.001f) {
            float deficit = -deltaDb;
            recoverDb = recover * std::min(15.0f, deficit * 1.3f) * gate;
        }

        // --- BOOST CONTOURING (Spectral Balance & Air Tilt) ---
        float boostDb = 0.0f;
        if (std::abs(boost) > 0.001f) {
            // Smooth tilt curve emphasizing upper mids & air
            float fNorm = std::clamp((std::log10(std::max(20.0f, freq)) - std::log10(500.0f)) / (std::log10(20000.0f) - std::log10(500.0f)), -0.5f, 1.0f);
            boostDb = boost * 7.5f * fNorm * gate;
        }

        // Net Target Gain for this bin
        float targetDb = (tameDb + recoverDb + boostDb) * bandWeight;
        targetGainDb_[i] = targetDb;

        // Dynamic Envelope Smoothing (Attack & Release ballistics)
        if (targetDb < currentGainDb_[i]) {
            currentGainDb_[i] += alphaAttack * (targetDb - currentGainDb_[i]);
        } else {
            currentGainDb_[i] += alphaRelease * (targetDb - currentGainDb_[i]);
        }

        // Stats tracking
        if (freq >= lowF && freq <= highF) {
            if (currentGainDb_[i] < 0.0f) {
                totalCut += -currentGainDb_[i];
                mCut = std::max(mCut, -currentGainDb_[i]);
            } else {
                totalBoost += currentGainDb_[i];
                mBoost = std::max(mBoost, currentGainDb_[i]);
            }
            activeCount++;
        }

        // Convert gain dB to linear multiplier
        float gainLinear = std::pow(10.0f, currentGainDb_[i] * 0.05f);

        // Apply Linear-Phase Gain to Bin
        fftBufferL_[i] *= gainLinear;
        fftBufferR_[i] *= gainLinear;

        // Enforce symmetric conjugate spectrum for IFFT
        if (i > 0) {
            int mirrorIdx = FFT_SIZE - i;
            fftBufferL_[mirrorIdx] *= gainLinear;
            fftBufferR_[mirrorIdx] *= gainLinear;
        }
    }

    // Update Telemetry for UI Visualizer
    {
        std::lock_guard<std::mutex> lock(telemetryMutex_);
        for (int i = 0; i < HALF_FFT; ++i) {
            spectrumMag_[i] = spectrumMag_[i] * 0.7f + currentMag_[i] * 0.3f;
            dynamicCorrectionCurveDb_[i] = dynamicCorrectionCurveDb_[i] * 0.6f + currentGainDb_[i] * 0.4f;
            activeResonances_[i] = activeResonances_[i] * 0.5f + currentRes_[i] * 0.5f;
        }
        avgCutDb_ = activeCount > 0 ? (totalCut / activeCount) : 0.0f;
        avgBoostDb_ = activeCount > 0 ? (totalBoost / activeCount) : 0.0f;
        maxCutDb_ = mCut;
        maxBoostDb_ = mBoost;
    }

    // 6. Inverse FFT
    computeFFT(fftBufferL_, true);
    computeFFT(fftBufferR_, true);

    // 7. Synthesis Overlap-Add with Normalization
    // For 75% overlap with Hann analysis + synthesis window, scale is 2/3
    const float olaScale = 2.0f / 3.0f;
    for (int i = 0; i < FFT_SIZE; ++i) {
        outFifoL_[i] += fftBufferL_[i].real() * window_[i] * olaScale;
        outFifoR_[i] += fftBufferR_[i].real() * window_[i] * olaScale;
    }
}

void FftX::computeAuditoryMasking() {
    const float nyquist = sampleRate_ > 0 ? (sampleRate_ * 0.5f) : 24000.0f;
    const float binFreq = nyquist / static_cast<float>(HALF_FFT);

    // Fast Bark-scale / ERB auditory spreading function
    for (int i = 0; i < HALF_FFT; ++i) {
        float freq = i * binFreq;
        
        // Critical Bandwidth (Moore & Glasberg ERB model approximation)
        float erbHz = 24.7f * (4.37f * (freq * 0.001f) + 1.0f);
        int binRadius = std::max(1, static_cast<int>(erbHz / binFreq * 0.65f));

        int startBin = std::max(0, i - binRadius);
        int endBin = std::min(HALF_FFT - 1, i + binRadius);

        float sumWeight = 0.0f;
        float sumMag = 0.0f;

        for (int j = startBin; j <= endBin; ++j) {
            float dist = static_cast<float>(std::abs(i - j)) / static_cast<float>(binRadius);
            float weight = 1.0f - dist * dist; // Parabolic weighting
            sumMag += currentMag_[j] * weight;
            sumWeight += weight;
        }

        maskingEnvelope_[i] = sumWeight > 0.0f ? (sumMag / sumWeight) : currentMag_[i];
    }
}

void FftX::computeFFT(std::vector<std::complex<float>>& data, bool inverse) {
    const int n = static_cast<int>(data.size());
    if (n <= 1) return;

    int shift = 1;
    while ((1 << shift) < n) shift++;
    shift = 32 - shift;

    // Bit reversal permutation
    for (int i = 1; i < n; ++i) {
        uint32_t j = static_cast<uint32_t>(i);
        j = ((j & 0xaaaaaaaa) >> 1) | ((j & 0x55555555) << 1);
        j = ((j & 0xcccccccc) >> 2) | ((j & 0x33333333) << 2);
        j = ((j & 0xf0f0f0f0) >> 4) | ((j & 0x0f0f0f0f) << 4);
        j = ((j & 0xff00ff00) >> 8) | ((j & 0x00ff00ff) << 8);
        j = (j >> 16) | (j << 16);
        j >>= shift;
        if (i < static_cast<int>(j)) {
            std::swap(data[i], data[j]);
        }
    }

    // Cooley-Tukey Radix-2 FFT
    for (int len = 2; len <= n; len <<= 1) {
        float angle = TWO_PI / static_cast<float>(len) * (inverse ? -1.0f : 1.0f);
        std::complex<float> wlen(std::cos(angle), std::sin(angle));
        for (int i = 0; i < n; i += len) {
            std::complex<float> w(1.0f, 0.0f);
            int halfLen = len >> 1;
            for (int j = 0; j < halfLen; ++j) {
                std::complex<float> u = data[i + j];
                std::complex<float> v = data[i + j + halfLen] * w;
                data[i + j] = u + v;
                data[i + j + halfLen] = u - v;
                w *= wlen;
            }
        }
    }

    if (inverse) {
        float invN = 1.0f / static_cast<float>(n);
        for (int i = 0; i < n; ++i) {
            data[i] *= invN;
        }
    }
}

void FftX::getSpectrum(float* outMagnitudes, int numBins) {
    std::lock_guard<std::mutex> lock(telemetryMutex_);
    int binStep = HALF_FFT / numBins;
    if (binStep == 0) binStep = 1;

    for (int i = 0; i < numBins; ++i) {
        float sum = 0.0f;
        int maxJ = std::min(binStep, HALF_FFT - (i * binStep));
        for (int j = 0; j < maxJ; ++j) {
            sum += spectrumMag_[i * binStep + j];
        }
        outMagnitudes[i] = maxJ > 0 ? (sum / static_cast<float>(maxJ)) : 0.0f;
    }
}

void FftX::getDynamicCurve(float* outCurveDb, int numBins) {
    std::lock_guard<std::mutex> lock(telemetryMutex_);
    int binStep = HALF_FFT / numBins;
    if (binStep == 0) binStep = 1;

    for (int i = 0; i < numBins; ++i) {
        float sum = 0.0f;
        int maxJ = std::min(binStep, HALF_FFT - (i * binStep));
        for (int j = 0; j < maxJ; ++j) {
            sum += dynamicCorrectionCurveDb_[i * binStep + j];
        }
        outCurveDb[i] = maxJ > 0 ? (sum / static_cast<float>(maxJ)) : 0.0f;
    }
}

void FftX::getActiveResonances(float* outResonances, int numBins) {
    std::lock_guard<std::mutex> lock(telemetryMutex_);
    int binStep = HALF_FFT / numBins;
    if (binStep == 0) binStep = 1;

    for (int i = 0; i < numBins; ++i) {
        float maxRes = 0.0f;
        int maxJ = std::min(binStep, HALF_FFT - (i * binStep));
        for (int j = 0; j < maxJ; ++j) {
            if (activeResonances_[i * binStep + j] > maxRes) {
                maxRes = activeResonances_[i * binStep + j];
            }
        }
        outResonances[i] = maxRes;
    }
}

void FftX::getSpectralTelemetry(float* outTelemetry, int size) {
    std::lock_guard<std::mutex> lock(telemetryMutex_);
    if (size >= 4) {
        outTelemetry[0] = avgCutDb_;
        outTelemetry[1] = avgBoostDb_;
        outTelemetry[2] = maxCutDb_;
        outTelemetry[3] = maxBoostDb_;
    }
}
