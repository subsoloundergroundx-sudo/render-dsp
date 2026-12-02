#pragma once
#include <vector>

namespace ultimate_comp {

class Oversampler {
public:
    void prepare(float sampleRate, int maxBlock);
    void reset();
    void setFactor(int factor);
    int getFactor() const { return factor_; }
    int getLatencySamples() const { return (factor_ > 1) ? 4 : 0; }

    void upsample(const float* inL, const float* inR, float* outL, float* outR, int numFrames);
    void downsample(const float* inL, const float* inR, float* outL, float* outR, int numFrames);

private:
    int factor_ = 1;
    float prevInL_ = 0.0f, prevInR_ = 0.0f;
    float lpL_ = 0.0f, lpR_ = 0.0f;
};

} // namespace ultimate_comp
