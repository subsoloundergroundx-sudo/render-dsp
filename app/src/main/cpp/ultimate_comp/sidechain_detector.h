#pragma once
#include "fast_math.h"
#include <cmath>

namespace ultimate_comp {

class SidechainDetector {
public:
    void prepare(float sampleRate);
    void reset();
    void setHpfFreq(float freqHz);
    float processSample(float in, float rmsBlend);

private:
    float sr_ = 48000.0f;
    float hpfFreq_ = 90.0f;
    float b0_ = 1.0f, b1_ = 0.0f, b2_ = 0.0f, a1_ = 0.0f, a2_ = 0.0f;
    float z1_ = 0.0f, z2_ = 0.0f;
    float rmsState_ = 0.0f;
    float rmsCoeff_ = 0.99f;
    void updateCoeffs();
};

} // namespace ultimate_comp
