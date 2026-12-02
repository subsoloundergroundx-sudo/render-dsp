#pragma once
#include <cmath>
#include <algorithm>

namespace ultimate_comp {

class Ballistics {
public:
    void prepare(float sampleRate);
    void reset();
    void setTimes(float attackMs, float releaseMs, bool isOpto);
    float process(float grTarget);

private:
    float sr_ = 48000.0f;
    float aA_ = 0.99f;
    float aR_ = 0.999f;
    float aR_slow_ = 0.9999f;
    float y1_ = 0.0f;
    float yL_ = 0.0f;
    float hFast_ = 0.0f;
    float hSlow_ = 0.0f;
    float optoMemory_ = 0.0f;
    bool isOpto_ = false;
};

} // namespace ultimate_comp
