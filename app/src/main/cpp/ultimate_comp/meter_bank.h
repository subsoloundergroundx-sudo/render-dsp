#pragma once
#include <atomic>

namespace ultimate_comp {

struct UIMetrics {
    std::atomic<float> grDB{0.0f};
    std::atomic<float> inPeakL{0.0f};
    std::atomic<float> inPeakR{0.0f};
    std::atomic<float> outPeakL{0.0f};
    std::atomic<float> outPeakR{0.0f};
    std::atomic<float> outRMS{0.0f};
    std::atomic<float> vu{0.0f};
    std::atomic<float> effRatio{4.0f};
    std::atomic<float> effReleaseMs{250.0f};
    std::atomic<float> crestDB{10.0f};
    std::atomic<float> density{0.2f};
    std::atomic<bool> isRed{false};
    std::atomic<uint64_t> blockCount{0};
};

class MeterBank {
public:
    void prepare(float sampleRate);
    void reset();
    void update(float grDb, float inPkL, float inPkR, float outPkL, float outPkR,
                float outRmsLin, float effRatio, float effRelMs, float crestDb, float density, bool sampleClip, int numFrames);
    const UIMetrics& getMetrics() const { return metrics_; }

private:
    float sr_ = 48000.0f;
    float vuState_ = 0.0f;
    float vuCoeff_ = 0.99f;
    UIMetrics metrics_;
};

} // namespace ultimate_comp
