#include "ballistics.h"

namespace ultimate_comp {

void Ballistics::prepare(float sampleRate) {
    sr_ = (sampleRate > 0.0f) ? sampleRate : 48000.0f;
    aR_slow_ = std::exp(-1.0f / (2.5f * sr_));
    reset();
}

void Ballistics::reset() {
    y1_ = 0.0f;
    yL_ = 0.0f;
    hFast_ = 0.0f;
    hSlow_ = 0.0f;
    optoMemory_ = 0.0f;
}

void Ballistics::setTimes(float attackMs, float releaseMs, bool isOpto) {
    isOpto_ = isOpto;
    float attSec = std::max(attackMs, 0.05f) * 0.001f;
    float relSec = std::max(releaseMs, 10.0f) * 0.001f;
    aA_ = std::exp(-1.0f / (attSec * sr_));
    aR_ = std::exp(-1.0f / (relSec * sr_));
}

float Ballistics::process(float grTarget) {
    if (isOpto_) {
        float aFast = std::exp(-1.0f / (std::max(0.015f, (1.0f - aR_) > 0 ? 0.15f / ((1.0f - aR_) * sr_) : 0.05f) * sr_));
        hFast_ = std::fmax(grTarget, aFast * hFast_ + (1.0f - aFast) * grTarget);
        hSlow_ = std::fmax(grTarget, aR_slow_ * hSlow_ + (1.0f - aR_slow_) * grTarget);
        if (grTarget > 3.0f) {
            optoMemory_ = std::min(1.0f, optoMemory_ + 1.0f / (4.0f * sr_));
        } else {
            optoMemory_ = std::max(0.0f, optoMemory_ - 1.0f / (8.0f * sr_));
        }
        y1_ = (1.0f - optoMemory_) * hFast_ + optoMemory_ * hSlow_;
    } else {
        y1_ = std::fmax(grTarget, aR_ * y1_ + (1.0f - aR_) * grTarget);
    }
    yL_ = aA_ * yL_ + (1.0f - aA_) * y1_;
    return yL_;
}

} // namespace ultimate_comp
