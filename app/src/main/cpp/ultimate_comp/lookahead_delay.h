#pragma once
#include <vector>
#include <algorithm>

namespace ultimate_comp {

class SlidingWindowMax {
public:
    void prepare(int maxWindow);
    void reset();
    float push(float val, int windowSize);

private:
    std::vector<float> vals_;
    std::vector<int> idxs_;
    int head_ = 0;
    int tail_ = 0;
    int cap_ = 0;
    int currentIdx_ = 0;
};

class LookaheadDelay {
public:
    void prepare(float maxSampleRate, float maxMs = 20.0f);
    void reset();
    void setDelaySamples(int samples);
    void processSample(float inL, float inR, float& outL, float& outR);
    int getDelaySamples() const { return targetDelay_; }

private:
    std::vector<float> bufL_;
    std::vector<float> bufR_;
    int writePos_ = 0;
    int maxSamples_ = 4096;
    int targetDelay_ = 0;
};

} // namespace ultimate_comp
