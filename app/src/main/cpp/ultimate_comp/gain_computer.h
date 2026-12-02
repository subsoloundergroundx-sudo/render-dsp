#pragma once
#include "fast_math.h"
#include <cmath>
#include <algorithm>

namespace ultimate_comp {

class GainComputer {
public:
    static float computeSoftKnee(float levelDb, float thresholdDb, float ratio, float kneeDb) {
        float d = levelDb - thresholdDb;
        float s = 1.0f - 1.0f / std::max(ratio, 1.01f);
        if (kneeDb < 0.01f) return d > 0.0f ? s * d : 0.0f;
        if (2.0f * d < -kneeDb) return 0.0f;
        if (2.0f * std::fabs(d) <= kneeDb) {
            float k = d + 0.5f * kneeDb;
            return s * k * k / (2.0f * kneeDb);
        }
        return s * d;
    }

    static float computeVariMu(float levelDb, float thresholdDb, float maxRatio) {
        float d = std::max(0.0f, levelDb - thresholdDb);
        float rv = 1.5f + (std::max(maxRatio, 1.5f) - 1.5f) * smoothstep(0.0f, 20.0f, d);
        float gr = computeSoftKnee(levelDb, thresholdDb, rv, 18.0f);
        return std::min(gr, 40.0f);
    }
};

} // namespace ultimate_comp
