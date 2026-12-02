#pragma once

#include "TargetManager.h"
#include <vector>
#include <array>
#include <atomic>
#include <thread>
#include <mutex>
#include <condition_variable>
#include <string>

enum WeightingMode {
    WEIGHTING_NONE = 0,
    WEIGHTING_STUDIO_STANDARD = 1
};

struct BandEnergyLevels {
    float subBass = -24.0f; // 20.0 Hz - 60.0 Hz
    float bass = -18.0f;    // 60.0 Hz - 250.0 Hz
    float mid = -20.0f;     // 250.0 Hz - 4000.0 Hz
    float high = -24.0f;    // 4000.0 Hz - 20000.0 Hz
};

struct TonalBandResult {
    float differenceDb = 0.0f; // current - target
    int status = 0;            // 0 = GREEN, 1 = YELLOW, 2 = RED
    float currentDb = -18.0f;
    float targetDb = -18.0f;
};

struct TonalPhaseData {
    float correlation = 1.0f;     // -1.0 to +1.0
    float stereoWidth = 1.0f;     // 0.0 to 2.0
    int phaseCompatibility = 0;   // 0 = Good, 1 = Caution, 2 = Inverted
    int monoCompatibility = 0;    // 0 = Safe, 1 = Risk
};

struct TonalAnalyzerSnapshot {
    std::array<float, TargetManager::NUM_BANDS> currentCurve{};
    std::array<float, TargetManager::NUM_BANDS> targetCurve{};
    std::array<float, TargetManager::NUM_BANDS> upperTolerance{};
    std::array<float, TargetManager::NUM_BANDS> lowerTolerance{};
    std::array<float, TargetManager::NUM_BANDS> deviation{};
    TonalBandResult subBassBand;  // 20 Hz - 60 Hz
    TonalBandResult bassBand;     // Combined SUB/BASS (20 Hz - 250 Hz)
    TonalBandResult midBand;      // 250 Hz - 4000 Hz
    TonalBandResult highBand;     // 4000 Hz - 20000 Hz
    TonalPhaseData phaseData;
};

class TonalBalanceAnalyzer {
public:
    explicit TonalBalanceAnalyzer(int sampleRate = 48000);
    ~TonalBalanceAnalyzer();

    void initialize(int sampleRate);
    void initializeAudioPipeline(int size, float rate);

    /**
     * REAL-TIME SAFE: Called from Oboe audio callback.
     * Lock-free ring buffer push. Zero allocation, zero locks, zero FFT in callback.
     */
    void processAudioCopy(const float* stereoInterleaved, int numFrames);
    void processAudioStream(const float* inputAudioData, int numSamples);

    TargetManager& getTargetManager() { return targetManager_; }
    void selectTarget(const std::string& name);
    void setTargetCurve(const TargetProfile& target);

    /**
     * UI Thread read via JNI.
     */
    bool getLatestSnapshot(TonalAnalyzerSnapshot& outSnapshot) const;

    /**
     * Fast-tracking alert when user tweaks EQ / Bass / Treble / Mid.
     * Decreases inertia temporarily for immediate response like iZotope Ozone.
     */
    void notifyParameterChange(float deltaBoost = 0.0f) {
        paramChangeCountdown_.store(12, std::memory_order_release);
    }

    // Core Calibrated Analysis Methods
    BandEnergyLevels calculateCalibratedRMS(const float* spectrumLowPower, const float* spectrumHighPower);
    BandEnergyLevels calculateCalibratedRMS(const float* spectrumPower);
    float computeBandRMS(const float* spectrumPower, float startFreq, float endFreq, int weightingMode = WEIGHTING_STUDIO_STANDARD);
    float computeBandRMSHanning(const float* spectrumPower, int fftSize, int sampleRate, float startFreq, float endFreq, int weightingMode = WEIGHTING_STUDIO_STANDARD);
    void compareWithTarget(const BandEnergyLevels& levels, const TargetProfile& target, TonalAnalyzerSnapshot& snapshot);

private:
    void analyzerThread();
    void initBuffers();

    int sampleRate_ = 48000;
    static constexpr int FFT_LOW_SIZE = 4096;   // High resolution for Sub & Bass (~11.7 Hz bin step @ 48kHz)
    static constexpr int FFT_HIGH_SIZE = 1024;  // Crisp transient response for Mid & High (~46.9 Hz bin step @ 48kHz)
    static constexpr size_t RING_BUFFER_SIZE = 32768; // Samples capacity

    // Lock-free SPSC Ring Buffer
    std::vector<float> ringBuffer_;
    std::atomic<size_t> writeHead_{0};
    std::atomic<size_t> readHead_{0};

    // Dedicated native analyzer worker thread
    std::atomic<bool> running_{false};
    std::atomic<bool> isAnalyzing_{true};
    std::atomic<int> paramChangeCountdown_{0};
    std::thread workerThread_;

    // Working buffers on analyzer thread only (Multi-Band Hanning windows)
    std::vector<float> monoAccumulatorLow_;
    std::vector<float> stereoLAccumulator_;
    std::vector<float> stereoRAccumulator_;

    std::vector<float> windowLowCoeffs_;
    float windowLowSum_ = 2048.0f;
    std::vector<float> realLowBuffer_;
    std::vector<float> imagLowBuffer_;
    std::vector<float> spectrumLowPower_;

    std::vector<float> windowHighCoeffs_;
    float windowHighSum_ = 512.0f;
    std::vector<float> realHighBuffer_;
    std::vector<float> imagHighBuffer_;
    std::vector<float> spectrumHighPower_;

    std::vector<float> smoothedBandMagnitudes_;

    TargetManager targetManager_;

    // Thread-safe published snapshot for UI
    mutable std::mutex snapshotMutex_;
    TonalAnalyzerSnapshot latestSnapshot_;
};
