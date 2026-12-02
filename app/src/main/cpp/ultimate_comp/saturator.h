#pragma once
#include "oversampler.h"
#include "fast_math.h"
#include <vector>
#include <cmath>
#include <algorithm>

namespace ultimate_comp {

class DcBlocker {
public:
    void prepare(float sampleRate);
    void reset();
    float processSample(float x);

private:
    float r_ = 0.995f;
    float x1_ = 0.0f;
    float y1_ = 0.0f;
};

class Saturator {
public:
    void prepare(float sampleRate, int maxBlock);
    void reset();
    void process(float* L, float* R, int n, int voicing, float driveNorm, int osFactor);
    int getLatencySamples() const { return oversampler_.getLatencySamples(); }

private:
    Oversampler oversampler_;
    DcBlocker dcL_, dcR_;
    std::vector<float> upL_, upR_;

    float saturateSample(float x, int voicing, float driveNorm);
};

} // namespace ultimate_comp
