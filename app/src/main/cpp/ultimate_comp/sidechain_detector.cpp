#include "sidechain_detector.h"
#include <algorithm>

namespace ultimate_comp {

static constexpr float PI = 3.14159265358979323846f;

void SidechainDetector::prepare(float sampleRate) {
    sr_ = (sampleRate > 0.0f) ? sampleRate : 48000.0f;
    rmsCoeff_ = std::exp(-1.0f / (0.030f * sr_));
    updateCoeffs();
    reset();
}

void SidechainDetector::reset() {
    z1_ = 0.0f;
    z2_ = 0.0f;
    rmsState_ = 0.0f;
}

void SidechainDetector::setHpfFreq(float freqHz) {
    float clamped = std::clamp(freqHz, 20.0f, 300.0f);
    if (std::fabs(clamped - hpfFreq_) > 0.1f) {
        hpfFreq_ = clamped;
        updateCoeffs();
    }
}

void SidechainDetector::updateCoeffs() {
    float omega = 2.0f * PI * std::clamp(hpfFreq_, 20.0f, sr_ * 0.45f) / sr_;
    float cosW = std::cos(omega);
    float sinW = std::sin(omega);
    float alpha = sinW * 0.70710678f; // Butterworth Q = 1/sqrt(2)
    float a0 = 1.0f + alpha;
    b0_ = ((1.0f + cosW) * 0.5f) / a0;
    b1_ = -(1.0f + cosW) / a0;
    b2_ = b0_;
    a1_ = (-2.0f * cosW) / a0;
    a2_ = (1.0f - alpha) / a0;
}

float SidechainDetector::processSample(float in, float rmsBlend) {
    float hp = in * b0_ + z1_;
    z1_ = in * b1_ - hp * a1_ + z2_;
    z2_ = in * b2_ - hp * a2_;
    if (!std::isfinite(hp)) {
        z1_ = z2_ = 0.0f;
        hp = 0.0f;
    }
    float absHp = std::fabs(hp);
    rmsState_ = rmsCoeff_ * rmsState_ + (1.0f - rmsCoeff_) * (hp * hp);
    float rms = std::sqrt(std::max(rmsState_, 0.0f));
    return lerp(absHp, rms, rmsBlend);
}

} // namespace ultimate_comp
