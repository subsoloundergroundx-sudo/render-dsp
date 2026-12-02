#pragma once
#include <vector>
#include <cmath>
#include <algorithm>

/**
 * Linear-Phase FIR Filter (Type I, symmetric odd-length FIR)
 * Designed with a Hann-windowed Sinc function for high-frequency attenuation
 * or low-pass isolation of loss-of-detail harmonics with perfect linear phase
 * and a constant group delay of exactly (M - 1) / 2 samples.
 */
class LinearPhaseFIR {
public:
    LinearPhaseFIR(int numTaps = 31) {
        init(numTaps);
    }

    void init(int numTaps) {
        // Ensure odd number of taps for integer group delay
        if (numTaps % 2 == 0) numTaps++;
        numTaps_ = std::clamp(numTaps, 5, 127);
        coeffs_.assign(numTaps_, 0.0f);
        historyL_.assign(numTaps_, 0.0f);
        historyR_.assign(numTaps_, 0.0f);
        head_ = 0;
        setCutoff(8000.0f, 48000.0f);
    }

    void setCutoff(float cutoffHz, float sampleRate) {
        if (sampleRate <= 0.0f) sampleRate = 48000.0f;
        cutoffHz = std::clamp(cutoffHz, 200.0f, sampleRate * 0.49f);
        float fc = cutoffHz / sampleRate; // Normalized frequency 0 to 0.5
        int M = numTaps_;
        int mid = (M - 1) / 2;

        float sum = 0.0f;
        for (int i = 0; i < M; ++i) {
            float n = static_cast<float>(i - mid);
            float sincVal;
            if (i == mid) {
                sincVal = 2.0f * fc;
            } else {
                sincVal = std::sin(2.0f * 3.14159265358979323846f * fc * n) / (3.14159265358979323846f * n);
            }
            // Hann window
            float win = 0.5f * (1.0f - std::cos(2.0f * 3.14159265358979323846f * i / (M - 1)));
            coeffs_[i] = sincVal * win;
            sum += coeffs_[i];
        }

        // Normalize DC gain to unity
        if (std::abs(sum) > 1e-6f) {
            float invSum = 1.0f / sum;
            for (int i = 0; i < M; ++i) {
                coeffs_[i] *= invSum;
            }
        }
    }

    int getGroupDelay() const {
        return (numTaps_ - 1) / 2;
    }

    void reset() {
        std::fill(historyL_.begin(), historyL_.end(), 0.0f);
        std::fill(historyR_.begin(), historyR_.end(), 0.0f);
        head_ = 0;
    }

    inline void processSample(float inL, float inR, float& outL, float& outR) {
        historyL_[head_] = inL;
        historyR_[head_] = inR;

        float accL = 0.0f;
        float accR = 0.0f;
        int idx = head_;
        const int M = numTaps_;
        const float* __restrict c = coeffs_.data();

        for (int i = 0; i < M; ++i) {
            accL += c[i] * historyL_[idx];
            accR += c[i] * historyR_[idx];
            if (--idx < 0) idx = M - 1;
        }

        outL = accL;
        outR = accR;

        if (++head_ >= M) head_ = 0;
    }

    inline float processL(float inL) {
        historyL_[head_] = inL;
        float accL = 0.0f;
        int idx = head_;
        const int M = numTaps_;
        const float* __restrict c = coeffs_.data();
        for (int i = 0; i < M; ++i) {
            accL += c[i] * historyL_[idx];
            if (--idx < 0) idx = M - 1;
        }
        return accL;
    }

    inline float processR(float inR) {
        historyR_[head_] = inR;
        float accR = 0.0f;
        int idx = head_;
        const int M = numTaps_;
        const float* __restrict c = coeffs_.data();
        for (int i = 0; i < M; ++i) {
            accR += c[i] * historyR_[idx];
            if (--idx < 0) idx = M - 1;
        }
        if (++head_ >= M) head_ = 0;
        return accR;
    }

private:
    int numTaps_ = 31;
    std::vector<float> coeffs_;
    std::vector<float> historyL_;
    std::vector<float> historyR_;
    int head_ = 0;
};
