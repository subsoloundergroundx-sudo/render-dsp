#include "saturator.h"

namespace ultimate_comp {

void DcBlocker::prepare(float sampleRate) {
    float sr = (sampleRate > 0.0f) ? sampleRate : 48000.0f;
    r_ = 1.0f - (2.0f * 3.14159265f * 10.0f / sr);
    reset();
}

void DcBlocker::reset() { x1_ = y1_ = 0.0f; }

float DcBlocker::processSample(float x) {
    float y = x - x1_ + r_ * y1_;
    x1_ = x;
    y1_ = y;
    return y;
}

void Saturator::prepare(float sampleRate, int maxBlock) {
    oversampler_.prepare(sampleRate, maxBlock);
    dcL_.prepare(sampleRate);
    dcR_.prepare(sampleRate);
    upL_.assign(maxBlock * 4, 0.0f);
    upR_.assign(maxBlock * 4, 0.0f);
    reset();
}

void Saturator::reset() {
    oversampler_.reset();
    dcL_.reset();
    dcR_.reset();
}

float Saturator::saturateSample(float x, int voicing, float driveNorm) {
    if (driveNorm <= 0.001f) return x;
    float a = 1.0f + driveNorm * 3.0f;
    switch (voicing) {
        case 0: // Opto: smooth tanh with unity small-signal gain
            return std::tanh(a * 0.8f * x) / std::max(a * 0.8f, 1e-4f);
        case 1: { // R-Comp: cubic soft-clip
            float v = std::clamp(x * (1.0f + driveNorm * 0.8f), -1.0f, 1.0f);
            return (v - (v * v * v) * 0.3333333f);
        }
        case 2: { // Smash: hard-ish clip + makeup
            float g = 1.0f + driveNorm * 2.5f;
            return std::clamp(x * g, -1.0f, 1.0f) / std::sqrt(g);
        }
        case 3: // Vari-Mu: asymmetric tube (2nd harmonic)
        default: {
            float b = 0.15f * driveNorm;
            float bias = std::tanh(b);
            return (std::tanh(a * x + b) - bias) / std::max(a, 1e-4f);
        }
    }
}

void Saturator::process(float* L, float* R, int n, int voicing, float driveNorm, int osFactor) {
    if (driveNorm <= 0.001f || n <= 0) return;
    oversampler_.setFactor(osFactor);
    int factor = oversampler_.getFactor();
    int upN = n * factor;
    if (static_cast<int>(upL_.size()) < upN) return;

    oversampler_.upsample(L, R, upL_.data(), upR_.data(), n);
    for (int i = 0; i < upN; ++i) {
        upL_[i] = saturateSample(upL_[i], voicing, driveNorm);
        upR_[i] = saturateSample(upR_[i], voicing, driveNorm);
    }
    oversampler_.downsample(upL_.data(), upR_.data(), L, R, n);

    if (voicing == 3) {
        for (int i = 0; i < n; ++i) {
            L[i] = dcL_.processSample(L[i]);
            R[i] = dcR_.processSample(R[i]);
        }
    }
}

} // namespace ultimate_comp
