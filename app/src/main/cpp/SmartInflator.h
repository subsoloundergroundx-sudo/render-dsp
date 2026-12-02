#ifndef SMART_INFLATOR_H
#define SMART_INFLATOR_H

#include "DspModule.h"
#include "OversamplingStage.h"
#include <cmath>
#include <algorithm>
#include <atomic>
#include <vector>

class SmartInflator : public DspModule {
public:
    SmartInflator();
    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    void setDrive(float drive) { drive_.store(drive / 100.0f, std::memory_order_relaxed); }
    void setCurve(float curve) {
        float c = curve / 50.0f;
        curve_.store(c, std::memory_order_relaxed);
        curvePower_.store(std::pow(10.0f, c), std::memory_order_relaxed);
    }
    void setAutoGain(bool autoGain) { autoGain_.store(autoGain, std::memory_order_relaxed); }
    void setOversampling(int factor);
    int getOversampling() const { return oversampling_.load(std::memory_order_relaxed); }
    void setMix(float mix) { mix_.store(mix / 100.0f, std::memory_order_relaxed); }

private:
    static constexpr int MAX_CHUNK_FRAMES = 4096;

    std::atomic<float> drive_{0.0f};
    std::atomic<float> curve_{0.0f};
    std::atomic<float> curvePower_{1.0f};
    std::atomic<bool> autoGain_{true};
    std::atomic<int> oversampling_{1};
    std::atomic<float> mix_{1.0f};
    float sampleRate_ = 48000.0f;

    std::atomic<bool> filtersNeedUpdate_{false};

    OversamplingStage oversampler_{8, 32};
    std::vector<float> osBuffer_;
    std::vector<float> dryScratch_;

    void updateFilters();
    inline float processSample(float x, float d, float p, float comp);
};

#endif
