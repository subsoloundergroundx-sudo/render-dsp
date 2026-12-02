#pragma once
#include <vector>
#include <cmath>
#include <algorithm>

/**
 * Polyphase / Windowed-Sinc Anti-Aliasing Resampler for Mastering-Grade Oversampling
 * Supports factors: 1x (bypass), 2x, 4x, 8x.
 * Designed with a Kaiser-Hann windowed sinc kernel to eliminate aliasing fold-back
 * during high-drive nonlinear saturation/clipping.
 */
class OversamplingStage {
public:
    OversamplingStage(int maxFactor = 8, int sincPoints = 32)
        : maxFactor_(maxFactor), sincPoints_(sincPoints) {
        setFactor(2);
        reset();
    }

    void setFactor(int factor) {
        if (factor <= 1) {
            factor_ = 1;
        } else if (factor <= 2) {
            factor_ = 2;
        } else if (factor <= 4) {
            factor_ = 4;
        } else {
            factor_ = 8;
        }
        buildFilter();
        reset();
    }

    int getFactor() const { return factor_; }

    void reset() {
        int histLen = sincPoints_ * maxFactor_ + 16;
        historyInL_.assign(histLen, 0.0f);
        historyInR_.assign(histLen, 0.0f);
        historyDownL_.assign(histLen, 0.0f);
        historyDownR_.assign(histLen, 0.0f);
        histPosIn_ = 0;
        histPosDown_ = 0;
    }

    /**
     * Upsample input (stereo interleaved) by factor_
     * Input size: numInputFrames * 2
     * Output size: numInputFrames * factor_ * 2
     */
    void upsample(const float* input, float* output, int numInputFrames) {
        if (factor_ == 1) {
            std::copy(input, input + numInputFrames * 2, output);
            return;
        }

        const int M = filterLength_;
        const int halfM = M / 2;
        const int L = factor_;

        for (int i = 0; i < numInputFrames; ++i) {
            historyInL_[histPosIn_] = input[i * 2];
            historyInR_[histPosIn_] = input[i * 2 + 1];

            // Polyphase interpolation: produce L output samples for 1 input sample
            for (int sub = 0; sub < L; ++sub) {
                float sumL = 0.0f;
                float sumR = 0.0f;

                // Convolve polyphase branch
                int phaseIdx = sub;
                int k = 0;
                while (phaseIdx < M) {
                    int tapHistIdx = histPosIn_ - k;
                    if (tapHistIdx < 0) tapHistIdx += historyInL_.size();

                    float c = upCoeffs_[phaseIdx];
                    sumL += c * historyInL_[tapHistIdx];
                    sumR += c * historyInR_[tapHistIdx];

                    phaseIdx += L;
                    k++;
                }

                int outIdx = (i * L + sub) * 2;
                output[outIdx]     = sumL * L;
                output[outIdx + 1] = sumR * L;
            }

            histPosIn_++;
            if (histPosIn_ >= (int)historyInL_.size()) {
                histPosIn_ = 0;
            }
        }
    }

    /**
     * Downsample oversampled signal (stereo interleaved) back to 1x with linear-phase anti-aliasing
     * Input size: numInputFrames * factor_ * 2
     * Output size: numInputFrames * 2
     */
    void downsample(const float* input, float* output, int numOutputFrames) {
        if (factor_ == 1) {
            std::copy(input, input + numOutputFrames * 2, output);
            return;
        }

        const int M = filterLength_;
        const int L = factor_;
        const int totalOverFrames = numOutputFrames * L;

        int outFrame = 0;
        for (int i = 0; i < totalOverFrames; ++i) {
            historyDownL_[histPosDown_] = input[i * 2];
            historyDownR_[histPosDown_] = input[i * 2 + 1];

            // Subsample every L-th sample after linear-phase anti-aliasing FIR
            if ((i % L) == (L - 1)) {
                float sumL = 0.0f;
                float sumR = 0.0f;

                for (int k = 0; k < M; ++k) {
                    int tapHistIdx = histPosDown_ - k;
                    if (tapHistIdx < 0) tapHistIdx += historyDownL_.size();

                    float c = downCoeffs_[k];
                    sumL += c * historyDownL_[tapHistIdx];
                    sumR += c * historyDownR_[tapHistIdx];
                }

                if (outFrame < numOutputFrames) {
                    output[outFrame * 2]     = sumL;
                    output[outFrame * 2 + 1] = sumR;
                    outFrame++;
                }
            }

            histPosDown_++;
            if (histPosDown_ >= (int)historyDownL_.size()) {
                histPosDown_ = 0;
            }
        }
    }

private:
    void buildFilter() {
        if (factor_ <= 1) {
            filterLength_ = 1;
            upCoeffs_ = {1.0f};
            downCoeffs_ = {1.0f};
            return;
        }

        filterLength_ = sincPoints_ * factor_;
        if (filterLength_ % 2 == 0) filterLength_++; // Symmetric odd tap count
        upCoeffs_.assign(filterLength_, 0.0f);
        downCoeffs_.assign(filterLength_, 0.0f);

        int mid = (filterLength_ - 1) / 2;
        float fc = 0.45f / static_cast<float>(factor_); // Cutoff slightly below Nyquist of 1x

        float sum = 0.0f;
        for (int i = 0; i < filterLength_; ++i) {
            float n = static_cast<float>(i - mid);
            float sincVal;
            if (i == mid) {
                sincVal = 2.0f * fc;
            } else {
                sincVal = std::sin(2.0f * 3.14159265358979323846f * fc * n) / (3.14159265358979323846f * n);
            }
            // Blackman-Nutall window for >90dB stopband alias attenuation
            float a0 = 0.355768f;
            float a1 = 0.487396f;
            float a2 = 0.144232f;
            float a3 = 0.012604f;
            float phi = 2.0f * 3.14159265358979323846f * i / (filterLength_ - 1);
            float win = a0 - a1 * std::cos(phi) + a2 * std::cos(2.0f * phi) - a3 * std::cos(3.0f * phi);

            float val = sincVal * win;
            upCoeffs_[i] = val;
            downCoeffs_[i] = val;
            sum += val;
        }

        if (std::abs(sum) > 1e-6f) {
            float inv = 1.0f / sum;
            for (int i = 0; i < filterLength_; ++i) {
                upCoeffs_[i] *= inv;
                downCoeffs_[i] *= inv;
            }
        }
    }

    int factor_ = 2;
    int maxFactor_ = 8;
    int sincPoints_ = 32;
    int filterLength_ = 65;

    std::vector<float> upCoeffs_;
    std::vector<float> downCoeffs_;

    std::vector<float> historyInL_;
    std::vector<float> historyInR_;
    std::vector<float> historyDownL_;
    std::vector<float> historyDownR_;
    int histPosIn_ = 0;
    int histPosDown_ = 0;
};
