#include "smart_analyzer.h"

namespace ultimate_comp {

void SmartAnalyzer::prepare(float sampleRate) {
    sr_ = (sampleRate > 0.0f) ? sampleRate : 48000.0f;
    peakRelCoeff_ = std::exp(-1.0f / (0.300f * sr_));
    rmsCoeff_ = std::exp(-1.0f / (0.300f * sr_));
    lpCoeff_ = 1.0f - std::exp(-2.0f * 3.14159265f * 150.0f / sr_);
    reset();
}

void SmartAnalyzer::reset() {
    peakEnv_ = 0.0f;
    rmsEnv_ = 0.0f;
    fastEnv_ = 0.0f;
    prevFastEnv_ = 0.0f;
    lowEnergy_ = 0.0f;
    totalEnergy_ = 0.0f;
    lpState_ = 0.0f;
    onsetAccum_ = 0.0f;
    crestDb_ = 10.0f;
    density_ = 0.2f;
    smoothedT_ = 0.2f;
    slewedRatio_ = 4.0f;
}

void SmartAnalyzer::processSample(float sc) {
    float absSc = std::fabs(sc);
    peakEnv_ = (absSc > peakEnv_) ? absSc : (peakRelCoeff_ * peakEnv_);
    rmsEnv_ = rmsCoeff_ * rmsEnv_ + (1.0f - rmsCoeff_) * (sc * sc);

    lpState_ += lpCoeff_ * (sc - lpState_);
    lowEnergy_ = rmsCoeff_ * lowEnergy_ + (1.0f - rmsCoeff_) * (lpState_ * lpState_);
    totalEnergy_ = rmsCoeff_ * totalEnergy_ + (1.0f - rmsCoeff_) * (sc * sc);

    fastEnv_ = 0.99f * fastEnv_ + 0.01f * absSc;
    if (fastEnv_ > prevFastEnv_ * 2.0f && fastEnv_ > 0.01f) {
        onsetAccum_ += 1.0f;
    }
    prevFastEnv_ = fastEnv_;
    onsetAccum_ *= 0.9999f;
}

void SmartAnalyzer::updateControlRate(int numSamples) {
    float peakDb = fastLinToDb(std::max(peakEnv_, 1e-6f));
    float rmsDb = fastLinToDb(std::sqrt(std::max(rmsEnv_, 1e-12f)));
    crestDb_ = std::clamp(peakDb - rmsDb, 0.0f, 30.0f);

    density_ = std::clamp(onsetAccum_ * 0.125f, 0.0f, 1.0f);
    float crestN = std::clamp((crestDb_ - 4.0f) / 12.0f, 0.0f, 1.0f);
    float targetT = 0.55f * density_ + 0.45f * (1.0f - crestN);
    smoothedT_ = lerp(smoothedT_, targetT, 0.05f);

    float targetRatio = lerp(8.0f, 2.0f, smoothstep(4.0f, 16.0f, crestDb_));
    float maxSlew = 2.0f * (static_cast<float>(numSamples) / sr_);
    slewedRatio_ += std::clamp(targetRatio - slewedRatio_, -maxSlew, maxSlew);
}

float SmartAnalyzer::getSmartRatio(float minR, float maxR) const {
    return std::clamp(slewedRatio_, minR, maxR);
}

float SmartAnalyzer::getSmartReleaseMs() const {
    float relMs = std::exp(lerp(std::log(800.0f), std::log(60.0f), smoothedT_));
    float lowRatio = (totalEnergy_ > 1e-9f) ? std::clamp(lowEnergy_ / totalEnergy_, 0.0f, 1.0f) : 0.0f;
    return relMs * (1.0f + 0.5f * lowRatio);
}

} // namespace ultimate_comp
