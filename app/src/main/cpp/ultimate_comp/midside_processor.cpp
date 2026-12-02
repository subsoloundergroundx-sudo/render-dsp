#include "midside_processor.h"

namespace ultimate_comp {

static constexpr float PI = 3.14159265358979323846f;

void MidSideProcessor::prepare(float sampleRate) {
    sr_ = (sampleRate > 0.0f) ? sampleRate : 48000.0f;
    corrCoeff_ = std::exp(-1.0f / (0.300f * sr_));
    updateCoeffs();
    reset();
}

void MidSideProcessor::reset() {
    s1_z1_ = s1_z2_ = s2_z1_ = s2_z2_ = 0.0f;
    corrNum_ = 0.0f;
    corrDenL_ = corrDenR_ = 1e-6f;
}

void MidSideProcessor::setMonoGuard(bool enabled, float freqHz) {
    monoGuard_ = enabled;
    float clamped = std::clamp(freqHz, 60.0f, 300.0f);
    if (std::fabs(clamped - monoFreq_) > 0.5f) {
        monoFreq_ = clamped;
        updateCoeffs();
    }
}

void MidSideProcessor::updateCoeffs() {
    float omega = 2.0f * PI * std::clamp(monoFreq_, 60.0f, sr_ * 0.45f) / sr_;
    float cosW = std::cos(omega);
    float sinW = std::sin(omega);
    float alpha = sinW * 0.70710678f;
    float a0 = 1.0f + alpha;
    b0_ = ((1.0f + cosW) * 0.5f) / a0;
    b1_ = -(1.0f + cosW) / a0;
    b2_ = b0_;
    a1_ = (-2.0f * cosW) / a0;
    a2_ = (1.0f - alpha) / a0;
}

void MidSideProcessor::process(float* L, float* R, int n, float width) {
    for (int i = 0; i < n; ++i) {
        float l = L[i], r = R[i];
        corrNum_ = corrCoeff_ * corrNum_ + (1.0f - corrCoeff_) * (l * r);
        corrDenL_ = corrCoeff_ * corrDenL_ + (1.0f - corrCoeff_) * (l * l);
        corrDenR_ = corrCoeff_ * corrDenR_ + (1.0f - corrCoeff_) * (r * r);
        float denom = std::sqrt(std::max(corrDenL_ * corrDenR_, 1e-12f));
        float corr = corrNum_ / denom;

        float effWidth = width;
        if (monoGuard_ && corr < 0.0f) {
            float scale = lerp(1.0f, 0.5f, std::clamp(-corr / 0.3f, 0.0f, 1.0f));
            effWidth *= scale;
        }

        float m = 0.5f * (l + r);
        float s = 0.5f * (l - r);

        if (monoGuard_) {
            float s1 = s * b0_ + s1_z1_;
            s1_z1_ = s * b1_ - s1 * a1_ + s1_z2_;
            s1_z2_ = s * b2_ - s1 * a2_;
            float s2 = s1 * b0_ + s2_z1_;
            s2_z1_ = s1 * b1_ - s2 * a1_ + s2_z2_;
            s2_z2_ = s1 * b2_ - s2 * a2_;
            s = s2;
        }

        s *= effWidth;
        L[i] = m + s;
        R[i] = m - s;
    }
}

} // namespace ultimate_comp
