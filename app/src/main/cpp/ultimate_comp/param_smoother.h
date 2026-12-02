#pragma once
#include <cmath>

namespace ultimate_comp {

class ParamSmoother {
public:
    void prepare(float sampleRate, float smoothMs = 20.0f) {
        if (sampleRate <= 0.0f) sampleRate = 48000.0f;
        float tau = (smoothMs * 0.001f) * sampleRate;
        coeff_ = (tau > 1.0f) ? std::exp(-1.0f / tau) : 0.0f;
    }

    void reset(float val) {
        current_ = val;
        target_ = val;
    }

    void setTarget(float val) { target_ = val; }

    float process() {
        current_ = coeff_ * current_ + (1.0f - coeff_) * target_;
        return current_;
    }

    float getCurrent() const { return current_; }
    float getTarget() const { return target_; }

private:
    float current_ = 0.0f;
    float target_ = 0.0f;
    float coeff_ = 0.99f;
};

} // namespace ultimate_comp
