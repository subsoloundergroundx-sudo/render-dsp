#include "meter_bank.h"
#include "fast_math.h"
#include <cmath>
#include <algorithm>

namespace ultimate_comp {

void MeterBank::prepare(float sampleRate) {
    sr_ = (sampleRate > 0.0f) ? sampleRate : 48000.0f;
    vuCoeff_ = std::exp(-1.0f / (0.300f * sr_));
    reset();
}

void MeterBank::reset() {
    vuState_ = 0.0f;
    metrics_.grDB.store(0.0f, std::memory_order_relaxed);
    metrics_.inPeakL.store(0.0f, std::memory_order_relaxed);
    metrics_.inPeakR.store(0.0f, std::memory_order_relaxed);
    metrics_.outPeakL.store(0.0f, std::memory_order_relaxed);
    metrics_.outPeakR.store(0.0f, std::memory_order_relaxed);
    metrics_.outRMS.store(0.0f, std::memory_order_relaxed);
    metrics_.vu.store(0.0f, std::memory_order_relaxed);
    metrics_.isRed.store(false, std::memory_order_relaxed);
    metrics_.blockCount.store(0, std::memory_order_relaxed);
}

void MeterBank::update(float grDb, float inPkL, float inPkR, float outPkL, float outPkR,
                       float outRmsLin, float effRatio, float effRelMs, float crestDb, float density, bool sampleClip, int numFrames) {
    float blockDecay = std::pow(vuCoeff_, static_cast<float>(numFrames));
    vuState_ = blockDecay * vuState_ + (1.0f - blockDecay) * outRmsLin;

    float maxOut = std::max(outPkL, outPkR);
    bool red = (grDb > 12.0f) || (maxOut >= 0.98855f) || sampleClip;

    metrics_.grDB.store(grDb, std::memory_order_relaxed);
    metrics_.inPeakL.store(inPkL, std::memory_order_relaxed);
    metrics_.inPeakR.store(inPkR, std::memory_order_relaxed);
    metrics_.outPeakL.store(outPkL, std::memory_order_relaxed);
    metrics_.outPeakR.store(outPkR, std::memory_order_relaxed);
    metrics_.outRMS.store(outRmsLin, std::memory_order_relaxed);
    metrics_.vu.store(vuState_, std::memory_order_relaxed);
    metrics_.effRatio.store(effRatio, std::memory_order_relaxed);
    metrics_.effReleaseMs.store(effRelMs, std::memory_order_relaxed);
    metrics_.crestDB.store(crestDb, std::memory_order_relaxed);
    metrics_.density.store(density, std::memory_order_relaxed);
    metrics_.isRed.store(red, std::memory_order_relaxed);
    metrics_.blockCount.fetch_add(1, std::memory_order_relaxed);
}

} // namespace ultimate_comp
