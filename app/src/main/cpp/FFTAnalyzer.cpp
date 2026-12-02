#include "FFTAnalyzer.h"
#include <cmath>
#include <cstring>
#include <algorithm>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

static void radix2Fft(std::vector<float>& real, std::vector<float>& imag, int n) {
    // Bit reversal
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

    // Cooley-Tukey butterflies
    for (int len = 2; len <= n; len <<= 1) {
        double angle = -2.0 * M_PI / len;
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
}

FFTAnalyzer::FFTAnalyzer(int fftSize, int sampleRate)
    : fftSize_(std::clamp(fftSize, 256, 4096)), sampleRate_(sampleRate > 0 ? sampleRate : 48000) {
    initBuffers();
    for (auto& b : logBands_) {
        b.store(0.0f);
    }
}

void FFTAnalyzer::setSampleRate(int sampleRate) {
    if (sampleRate <= 0) sampleRate = 48000;
    sampleRate_ = sampleRate;
}

void FFTAnalyzer::setFftSize(int fftSize) {
    int valid = 1024;
    if (fftSize <= 512) valid = 512;
    else if (fftSize <= 1024) valid = 1024;
    else if (fftSize <= 2048) valid = 2048;
    else valid = 4096;

    if (valid != fftSize_) {
        fftSize_ = valid;
        initBuffers();
    }
}

void FFTAnalyzer::setWindowType(WindowType type) {
    windowType_ = type;
    generateWindow();
}

void FFTAnalyzer::initBuffers() {
    inputAccumulator_.assign(fftSize_, 0.0f);
    accumulatorPos_ = 0;
    windowCoeffs_.assign(fftSize_, 0.0f);
    realBuffer_.assign(fftSize_, 0.0f);
    imagBuffer_.assign(fftSize_, 0.0f);
    prevMagnitude_.assign(fftSize_ / 2, 0.0f);
    smoothedMagnitude_.assign(fftSize_ / 2, 0.0f);

    generateWindow();
}

void FFTAnalyzer::generateWindow() {
    for (int i = 0; i < fftSize_; ++i) {
        double ratio = static_cast<double>(i) / (fftSize_ - 1);
        switch (windowType_) {
            case WINDOW_BLACKMAN:
                windowCoeffs_[i] = static_cast<float>(0.42 - 0.5 * std::cos(2.0 * M_PI * ratio) + 0.08 * std::cos(4.0 * M_PI * ratio));
                break;
            case WINDOW_HAMMING:
                windowCoeffs_[i] = static_cast<float>(0.54 - 0.46 * std::cos(2.0 * M_PI * ratio));
                break;
            case WINDOW_RECTANGULAR:
                windowCoeffs_[i] = 1.0f;
                break;
            case WINDOW_HANN:
            default:
                windowCoeffs_[i] = static_cast<float>(0.5 * (1.0 - std::cos(2.0 * M_PI * ratio)));
                break;
        }
    }
}

void FFTAnalyzer::reset() {
    std::fill(inputAccumulator_.begin(), inputAccumulator_.end(), 0.0f);
    accumulatorPos_ = 0;
    std::fill(prevMagnitude_.begin(), prevMagnitude_.end(), 0.0f);
    std::fill(smoothedMagnitude_.begin(), smoothedMagnitude_.end(), 0.0f);
    for (auto& b : logBands_) {
        b.store(0.0f);
    }
    spectralCentroid_.store(1000.0f);
    spectralFlux_.store(0.0f);
    peakFrequency_.store(1000.0f);
    spectralEnergy_.store(0.0f);
    spectralFlatness_.store(0.0f);
}

void FFTAnalyzer::process(const float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0) return;

    for (int i = 0; i < numFrames; ++i) {
        // Mono downmix
        float mono = (buffer[i * 2] + buffer[i * 2 + 1]) * 0.5f;
        inputAccumulator_[accumulatorPos_++] = mono;

        if (accumulatorPos_ >= static_cast<size_t>(fftSize_)) {
            accumulatorPos_ = 0;
            performFft();
        }
    }
}

void FFTAnalyzer::performFft() {
    for (int i = 0; i < fftSize_; ++i) {
        realBuffer_[i] = inputAccumulator_[i] * windowCoeffs_[i];
        imagBuffer_[i] = 0.0f;
    }

    radix2Fft(realBuffer_, imagBuffer_, fftSize_);

    int numBins = fftSize_ / 2;
    float sumMag = 0.0f;
    float sumWeightedFreq = 0.0f;
    float maxMag = 0.0f;
    int maxBin = 1;
    float flux = 0.0f;
    double logSum = 0.0;
    float binHz = static_cast<float>(sampleRate_) / fftSize_;

    for (int i = 1; i < numBins; ++i) {
        float r = realBuffer_[i];
        float im = imagBuffer_[i];
        float mag = std::sqrt(r * r + im * im) / (fftSize_ * 0.5f);

        // Smooth magnitude with fast attack and natural release
        float prev = smoothedMagnitude_[i];
        float smoothed = (mag > prev) ? (prev + (mag - prev) * 0.7f) : (prev * 0.88f);
        smoothedMagnitude_[i] = smoothed;

        sumMag += smoothed;
        float freq = i * binHz;
        sumWeightedFreq += freq * smoothed;

        if (smoothed > maxMag) {
            maxMag = smoothed;
            maxBin = i;
        }

        float diff = smoothed - prevMagnitude_[i];
        if (diff > 0.0f) flux += diff;
        prevMagnitude_[i] = smoothed;

        logSum += std::log(std::max(smoothed, 1e-7f));
    }

    float centroid = (sumMag > 1e-6f) ? (sumWeightedFreq / sumMag) : 1000.0f;
    float peakFreq = maxBin * binHz;
    float avgMag = sumMag / (numBins - 1);
    float geomMean = std::exp(logSum / (numBins - 1));
    float flatness = (avgMag > 1e-6f) ? std::clamp(geomMean / avgMag, 0.0f, 1.0f) : 0.0f;

    spectralCentroid_.store(centroid, std::memory_order_relaxed);
    spectralFlux_.store(flux, std::memory_order_relaxed);
    peakFrequency_.store(peakFreq, std::memory_order_relaxed);
    spectralEnergy_.store(sumMag, std::memory_order_relaxed);
    spectralFlatness_.store(flatness, std::memory_order_relaxed);

    // Map to 64 logarithmic bands (20 Hz to 20 kHz)
    {
        std::lock_guard<std::mutex> lock(readMutex_);
        for (size_t b = 0; b < NUM_LOG_BANDS; ++b) {
            double fLow = 20.0 * std::pow(1000.0, static_cast<double>(b) / NUM_LOG_BANDS);
            double fHigh = 20.0 * std::pow(1000.0, static_cast<double>(b + 1) / NUM_LOG_BANDS);

            int startBin = std::clamp(static_cast<int>(fLow / binHz), 1, numBins - 1);
            int endBin = std::clamp(static_cast<int>(fHigh / binHz), startBin, numBins - 1);

            float bSum = 0.0f;
            int count = 0;
            for (int k = startBin; k <= endBin; ++k) {
                bSum += smoothedMagnitude_[k];
                count++;
            }
            float bandVal = (count > 0) ? (bSum / count) : 0.0f;
            float normVal = std::clamp(bandVal * 10.0f, 0.0f, 1.0f);

            float old = logBands_[b].load(std::memory_order_relaxed);
            logBands_[b].store(normVal > old ? normVal : old * 0.85f, std::memory_order_relaxed);
        }
    }
}

void FFTAnalyzer::getMagnitudes(float* outMagnitudes, int numBins) const {
    if (!outMagnitudes || numBins <= 0) return;
    std::lock_guard<std::mutex> lock(readMutex_);
    int count = std::min(numBins, static_cast<int>(smoothedMagnitude_.size()));
    std::memcpy(outMagnitudes, smoothedMagnitude_.data(), count * sizeof(float));
}

void FFTAnalyzer::getLogSpectrum(float* outSpectrum, int numBands) const {
    if (!outSpectrum || numBands <= 0) return;
    int count = std::min(numBands, static_cast<int>(NUM_LOG_BANDS));
    for (int i = 0; i < count; ++i) {
        outSpectrum[i] = logBands_[i].load(std::memory_order_relaxed);
    }
}
