#pragma once

#include <vector>
#include <array>
#include <atomic>
#include <mutex>
#include <cmath>
#include <algorithm>

/**
 * FFTAnalyzer - Core Real-Time Spectral Analysis Engine
 * 
 * High-performance Radix-2 FFT Analyzer with windowing, spectral feature
 * extraction (Centroid, Flux, Peak Frequency, Energy), and smooth 64/128-band
 * magnitude spectrum visualizer buffer. Thread-safe for audio callbacks.
 */
class FFTAnalyzer {
public:
    enum WindowType {
        WINDOW_HANN = 0,
        WINDOW_BLACKMAN,
        WINDOW_HAMMING,
        WINDOW_RECTANGULAR
    };

    FFTAnalyzer(int fftSize = 1024, int sampleRate = 48000);
    ~FFTAnalyzer() = default;

    void setSampleRate(int sampleRate);
    void setFftSize(int fftSize);
    void setWindowType(WindowType type);

    // Process stereo interleaved buffer in real time
    void process(const float* buffer, int numFrames);
    void reset();

    // Spectral Telemetry & Visualizer readouts
    void getMagnitudes(float* outMagnitudes, int numBins) const;
    void getLogSpectrum(float* outSpectrum, int numBands) const;
    float getSpectralCentroid() const { return spectralCentroid_.load(std::memory_order_relaxed); }
    float getSpectralFlux() const { return spectralFlux_.load(std::memory_order_relaxed); }
    float getPeakFrequency() const { return peakFrequency_.load(std::memory_order_relaxed); }
    float getSpectralEnergy() const { return spectralEnergy_.load(std::memory_order_relaxed); }
    float getSpectralFlatness() const { return spectralFlatness_.load(std::memory_order_relaxed); }

private:
    void initBuffers();
    void generateWindow();
    void performFft();

    int fftSize_ = 1024;
    int sampleRate_ = 48000;
    WindowType windowType_ = WINDOW_HANN;

    // Working buffers
    std::vector<float> inputAccumulator_;
    size_t accumulatorPos_ = 0;
    std::vector<float> windowCoeffs_;
    std::vector<float> realBuffer_;
    std::vector<float> imagBuffer_;
    std::vector<float> prevMagnitude_;
    std::vector<float> smoothedMagnitude_;

    // Telemetry
    std::atomic<float> spectralCentroid_{1000.0f};
    std::atomic<float> spectralFlux_{0.0f};
    std::atomic<float> peakFrequency_{1000.0f};
    std::atomic<float> spectralEnergy_{0.0f};
    std::atomic<float> spectralFlatness_{0.0f};

    // 64-band visualizer output
    static constexpr size_t NUM_LOG_BANDS = 64;
    std::array<std::atomic<float>, NUM_LOG_BANDS> logBands_;
    mutable std::mutex readMutex_;
};
