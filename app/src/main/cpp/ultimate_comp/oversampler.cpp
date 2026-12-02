#include "oversampler.h"
#include <algorithm>

namespace ultimate_comp {

void Oversampler::prepare(float, int) { reset(); }

void Oversampler::reset() {
    prevInL_ = prevInR_ = 0.0f;
    lpL_ = lpR_ = 0.0f;
}

void Oversampler::setFactor(int factor) {
    factor_ = (factor >= 4) ? 4 : ((factor == 2) ? 2 : 1);
}

void Oversampler::upsample(const float* inL, const float* inR, float* outL, float* outR, int numFrames) {
    if (factor_ <= 1) {
        std::copy(inL, inL + numFrames, outL);
        std::copy(inR, inR + numFrames, outR);
        return;
    }
    const float invF = 1.0f / static_cast<float>(factor_);
    for (int i = 0; i < numFrames; ++i) {
        float curL = inL[i], curR = inR[i];
        for (int k = 0; k < factor_; ++k) {
            float t = static_cast<float>(k + 1) * invF;
            outL[i * factor_ + k] = prevInL_ + (curL - prevInL_) * t;
            outR[i * factor_ + k] = prevInR_ + (curR - prevInR_) * t;
        }
        prevInL_ = curL;
        prevInR_ = curR;
    }
}

void Oversampler::downsample(const float* inL, const float* inR, float* outL, float* outR, int numFrames) {
    if (factor_ <= 1) {
        std::copy(inL, inL + numFrames, outL);
        std::copy(inR, inR + numFrames, outR);
        return;
    }
    const float invF = 1.0f / static_cast<float>(factor_);
    for (int i = 0; i < numFrames; ++i) {
        float sumL = 0.0f, sumR = 0.0f;
        for (int k = 0; k < factor_; ++k) {
            sumL += inL[i * factor_ + k];
            sumR += inR[i * factor_ + k];
        }
        outL[i] = sumL * invF;
        outR[i] = sumR * invF;
    }
}

} // namespace ultimate_comp
