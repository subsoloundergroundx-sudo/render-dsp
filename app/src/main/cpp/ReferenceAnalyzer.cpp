#include "ReferenceAnalyzer.h"
#include "AudioFileManager.h"
#include <cmath>
#include <vector>
#include <algorithm>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

static void offlineRadix2Fft(std::vector<float>& real, std::vector<float>& imag, int n) {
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

bool ReferenceAnalyzer::analyzeReferenceFile(
    const std::string& filePath,
    const std::string& profileName,
    TargetProfile& outProfile,
    float toleranceDb
) {
    std::vector<float> audioData;
    int sampleRate = 48000;
    int channels = 2;

    if (!AudioFileManager::loadFile(filePath, audioData, sampleRate, channels)) {
        return false;
    }

    if (audioData.empty() || sampleRate <= 0 || channels <= 0) {
        return false;
    }

    const int totalFrames = static_cast<int>(audioData.size() / channels);
    if (totalFrames < 2048) {
        return false;
    }

    // Convert to mono
    std::vector<float> mono(totalFrames);
    if (channels == 1) {
        std::copy(audioData.begin(), audioData.end(), mono.begin());
    } else {
        for (int i = 0; i < totalFrames; ++i) {
            float sum = 0.0f;
            for (int c = 0; c < channels; ++c) {
                sum += audioData[i * channels + c];
            }
            mono[i] = sum / static_cast<float>(channels);
        }
    }

    const int fftSize = 2048;
    const int hopSize = 1024;
    const int numBins = fftSize / 2;
    const float binFreqStep = static_cast<float>(sampleRate) / static_cast<float>(fftSize);

    // Prepare Hann window
    std::vector<float> window(fftSize);
    for (int i = 0; i < fftSize; ++i) {
        window[i] = 0.5f * (1.0f - std::cos(2.0f * static_cast<float>(M_PI) * i / (fftSize - 1)));
    }

    std::vector<float> real(fftSize);
    std::vector<float> imag(fftSize);
    std::vector<double> accumulatedBands(TargetManager::NUM_BANDS, 0.0);
    int frameCount = 0;

    for (int pos = 0; pos + fftSize <= totalFrames; pos += hopSize) {
        for (int i = 0; i < fftSize; ++i) {
            real[i] = mono[pos + i] * window[i];
            imag[i] = 0.0f;
        }

        offlineRadix2Fft(real, imag, fftSize);

        // Map FFT bins to 64 logarithmic bands
        for (size_t b = 0; b < TargetManager::NUM_BANDS; ++b) {
            float centerF = TargetManager::getCenterFreq(b);
            float lowerF = (b == 0) ? 15.0f : std::sqrt(TargetManager::getCenterFreq(b - 1) * centerF);
            float upperF = (b == TargetManager::NUM_BANDS - 1) ? 22000.0f : std::sqrt(centerF * TargetManager::getCenterFreq(b + 1));

            int startBin = std::clamp(static_cast<int>(lowerF / binFreqStep), 1, numBins - 1);
            int endBin = std::clamp(static_cast<int>(upperF / binFreqStep), startBin + 1, numBins);

            double bandPower = 0.0;
            for (int k = startBin; k < endBin; ++k) {
                float mag2 = real[k] * real[k] + imag[k] * imag[k];
                bandPower += mag2;
            }
            bandPower /= static_cast<double>(endBin - startBin);
            accumulatedBands[b] += bandPower;
        }

        frameCount++;
    }

    if (frameCount == 0) {
        return false;
    }

    // Average energy, convert to dB
    std::vector<float> rawDb(TargetManager::NUM_BANDS);
    for (size_t b = 0; b < TargetManager::NUM_BANDS; ++b) {
        double avgPower = accumulatedBands[b] / static_cast<double>(frameCount);
        rawDb[b] = static_cast<float>(10.0 * std::log10(std::max(avgPower, 1e-12)));
    }

    // 1/3 octave smoothing (3-point weighted moving average across bands)
    std::vector<float> smoothed(TargetManager::NUM_BANDS);
    for (size_t b = 0; b < TargetManager::NUM_BANDS; ++b) {
        if (b == 0) {
            smoothed[b] = 0.7f * rawDb[0] + 0.3f * rawDb[1];
        } else if (b == TargetManager::NUM_BANDS - 1) {
            smoothed[b] = 0.3f * rawDb[b - 1] + 0.7f * rawDb[b];
        } else {
            smoothed[b] = 0.25f * rawDb[b - 1] + 0.5f * rawDb[b] + 0.25f * rawDb[b + 1];
        }
    }

    // Normalize curve: center mid-range (indices 23..48) around -18.0 dBFS
    float midSum = 0.0f;
    for (size_t b = TargetManager::SUB_BASS_END; b < TargetManager::MID_END; ++b) {
        midSum += smoothed[b];
    }
    float midAvg = midSum / static_cast<float>(TargetManager::MID_END - TargetManager::SUB_BASS_END);
    float offset = -18.0f - midAvg;

    outProfile.name = profileName.empty() ? "Custom Reference" : profileName;
    outProfile.isCustom = true;
    outProfile.toleranceDb = toleranceDb;
    outProfile.centerCurve.resize(TargetManager::NUM_BANDS);
    outProfile.upperTolerance.resize(TargetManager::NUM_BANDS);
    outProfile.lowerTolerance.resize(TargetManager::NUM_BANDS);

    float sumBass = 0.0f;
    float sumMid = 0.0f;
    float sumHigh = 0.0f;

    for (size_t b = 0; b < TargetManager::NUM_BANDS; ++b) {
        float normalizedVal = smoothed[b] + offset;
        outProfile.centerCurve[b] = normalizedVal;
        outProfile.upperTolerance[b] = normalizedVal + toleranceDb;
        outProfile.lowerTolerance[b] = normalizedVal - toleranceDb;

        if (b < TargetManager::SUB_BASS_END) {
            sumBass += normalizedVal;
        } else if (b < TargetManager::MID_END) {
            sumMid += normalizedVal;
        } else {
            sumHigh += normalizedVal;
        }
    }

    outProfile.bassTargetDb = sumBass / static_cast<float>(TargetManager::SUB_BASS_END);
    outProfile.midTargetDb = sumMid / static_cast<float>(TargetManager::MID_END - TargetManager::SUB_BASS_END);
    outProfile.highTargetDb = sumHigh / static_cast<float>(TargetManager::NUM_BANDS - TargetManager::MID_END);

    return true;
}
