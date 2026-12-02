#pragma once
#include "fast_math.h"
#include <cmath>
#include <algorithm>

namespace ultimate_comp {

class SmartAnalyzer {
public:
    void prepare(float sampleRate);
    void reset();
    void processSample(float sidechainSample);
    void updateControlRate(int numSamples);

    float getCrestDb() const { return crestDb_; }
    float getDensity() const { return density_; }
    float getSmartRatio(float minR, float maxR) const;
    float getSmartReleaseMs() const;

private:
    float sr_ = 48000.0f;
    float peakEnv_ = 0.0f;
    float rmsEnv_ = 0.0f;
    float fastEnv_ = 0.0f;
    float prevFastEnv_ = 0.0f;
    float lowEnergy_ = 0.0f;
    float totalEnergy_ = 0.0f;
    float lpState_ = 0.0f;
    float lpCoeff_ = 0.02f;

    float peakRelCoeff_ = 0.999f;
    float rmsCoeff_ = 0.999f;
    float onsetAccum_ = 0.0f;

    float crestDb_ = 10.0f;
    float density_ = 0.2f;
    float smoothedT_ = 0.2f;
    float slewedRatio_ = 4.0f;
};

} // namespace ultimate_comp
