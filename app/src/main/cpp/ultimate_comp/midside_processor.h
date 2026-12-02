#pragma once
#include "fast_math.h"
#include <cmath>
#include <algorithm>

namespace ultimate_comp {

class MidSideProcessor {
public:
    void prepare(float sampleRate);
    void reset();
    void setMonoGuard(bool enabled, float freqHz);
    void process(float* L, float* R, int n, float width);

private:
    float sr_ = 48000.0f;
    bool monoGuard_ = true;
    float monoFreq_ = 140.0f;

    // Linkwitz-Riley 4th order HPF on Side channel
    float b0_ = 1.0f, b1_ = 0.0f, b2_ = 0.0f, a1_ = 0.0f, a2_ = 0.0f;
    float s1_z1_ = 0.0f, s1_z2_ = 0.0f;
    float s2_z1_ = 0.0f, s2_z2_ = 0.0f;

    float corrNum_ = 0.0f, corrDenL_ = 1e-6f, corrDenR_ = 1e-6f;
    float corrCoeff_ = 0.999f;

    void updateCoeffs();
};

} // namespace ultimate_comp
