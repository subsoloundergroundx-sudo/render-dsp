#include "TryCompressModule.h"

static const TryCompressModule::VoicingParams kVoicings[4] = {
    // A: attack=10ms, knee=6dB, maxRatio=4, drive=1.5, hp=off, lp=off
    { 10.0f, 6.0f, 4.0f,  1.5f, false },
    // B: attack=30ms, knee=8dB, maxRatio=3, drive=1.2, hp=off, lp=off
    { 30.0f, 8.0f, 3.0f,  1.2f, false },
    // C: attack=3ms, knee=4dB, maxRatio=8, drive=2.5, hp=off, lp=off
    { 3.0f,  4.0f, 8.0f,  2.5f, false },
    // RADIO: attack=5ms, knee=3dB, maxRatio=10, drive=3.5, hp=100Hz, lp=10kHz
    { 5.0f,  3.0f, 10.0f, 3.5f, true  }
};

TryCompressModule::TryCompressModule() {
    id_ = 20; // Unique module ID
    sampleRate_ = 48000;
    reset();
    updateCoefficients();
}

void TryCompressModule::reset() {
    grState_ = 0.0f;
    rmsState_ = 0.0f;
    vuState_ = 0.0f;
    sustain_ = 0.0f;

    smoothGr_ = targetGr_.load(std::memory_order_relaxed);
    smoothRecovery_ = targetRecovery_.load(std::memory_order_relaxed);
    smoothMix_ = targetMix_.load(std::memory_order_relaxed);
    smoothOutDb_ = targetOutDb_.load(std::memory_order_relaxed);

    sidechainHpfL_.reset();
    sidechainHpfR_.reset();
    timbreHpL_.reset();
    timbreHpR_.reset();
    timbreLpL_.reset();
    timbreLpR_.reset();

    telemetryVuDb_.store(-60.0f, std::memory_order_relaxed);
    telemetryGrDb_.store(0.0f, std::memory_order_relaxed);
}

void TryCompressModule::setSampleRate(int sampleRate) {
    if (sampleRate <= 0) sampleRate = 48000;
    sampleRate_ = sampleRate;
    updateCoefficients();
}

void TryCompressModule::updateCoefficients() {
    float sr = static_cast<float>(sampleRate_);
    
    // Sidechain HPF at 80 Hz
    sidechainHpfL_.setHighpass(80.0f, sr, 0.7071f);
    sidechainHpfR_.setHighpass(80.0f, sr, 0.7071f);

    // RADIO voicing filters: 100 Hz HPF & 10 kHz LPF
    timbreHpL_.setHighpass(100.0f, sr, 0.7071f);
    timbreHpR_.setHighpass(100.0f, sr, 0.7071f);
    timbreLpL_.setLowpass(10000.0f, sr, 0.7071f);
    timbreLpR_.setLowpass(10000.0f, sr, 0.7071f);

    // Precomputed time-constant filter coefficients
    coefRms20ms_ = calcCoef(20.0f, sr);
    coefSustain2000ms_ = calcCoef(2000.0f, sr);
    coefVu300ms_ = calcCoef(300.0f, sr);
    coefParamSmooth15ms_ = calcCoef(15.0f, sr);
}

void TryCompressModule::setGr(float gr) {
    targetGr_.store(std::clamp(gr, 0.0f, 1.0f), std::memory_order_relaxed);
}

void TryCompressModule::setRecovery(float recoveryMs) {
    targetRecovery_.store(std::clamp(recoveryMs, 20.0f, 1500.0f), std::memory_order_relaxed);
}

void TryCompressModule::setRecAuto(bool recAuto) {
    targetRecAuto_.store(recAuto, std::memory_order_relaxed);
}

void TryCompressModule::setMix(float mix) {
    targetMix_.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed);
}

void TryCompressModule::setOutDb(float outDb) {
    targetOutDb_.store(std::clamp(outDb, -12.0f, 12.0f), std::memory_order_relaxed);
}

void TryCompressModule::setDetector(int detector) {
    targetDetector_.store(detector == 1 ? DETECTOR_RMS : DETECTOR_PEAK, std::memory_order_relaxed);
}

void TryCompressModule::setVoicing(int voicing) {
    targetVoicing_.store(std::clamp(voicing, 0, 3), std::memory_order_relaxed);
}

void TryCompressModule::setAllParams(float gr, float recoveryMs, bool recAuto, float mix, float outDb, int detector, int voicing) {
    setGr(gr);
    setRecovery(recoveryMs);
    setRecAuto(recAuto);
    setMix(mix);
    setOutDb(outDb);
    setDetector(detector);
    setVoicing(voicing);
}

void TryCompressModule::getTelemetry(TelemetryData& outTelem) const {
    outTelem.vuDb = telemetryVuDb_.load(std::memory_order_relaxed);
    outTelem.grDb = telemetryGrDb_.load(std::memory_order_relaxed);
}

void TryCompressModule::process(float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0) return;

    if (bypass_) {
        // When bypassed: preserve audio untouched, smoothly decay GR and calculate dry VU
        for (int i = 0; i < numFrames; ++i) {
            float xL = buffer[i * 2];
            float xR = buffer[i * 2 + 1];
            grState_ *= 0.99f;
            float pwr = 0.5f * (xL * xL + xR * xR);
            vuState_ += (pwr - vuState_) * coefVu300ms_;
        }
        telemetryVuDb_.store(10.0f * std::log10(vuState_ + 1e-9f), std::memory_order_relaxed);
        telemetryGrDb_.store(grState_, std::memory_order_relaxed);
        return;
    }

    const float targetGr = targetGr_.load(std::memory_order_relaxed);
    const float targetRecovery = targetRecovery_.load(std::memory_order_relaxed);
    const bool recAuto = targetRecAuto_.load(std::memory_order_relaxed);
    const float targetMix = targetMix_.load(std::memory_order_relaxed);
    const float targetOutDb = targetOutDb_.load(std::memory_order_relaxed);
    const int detector = targetDetector_.load(std::memory_order_relaxed);
    const int voicingIdx = std::clamp(targetVoicing_.load(std::memory_order_relaxed), 0, 3);

    const VoicingParams& v = kVoicings[voicingIdx];
    const float sr = static_cast<float>(sampleRate_);
    const float atkC = calcCoef(v.attack, sr);
    const float bias = 0.1f;
    const float tanhBias = std::tanh(bias);
    float denomDrive = std::tanh(v.drive);
    if (std::abs(denomDrive) < 1e-4f) denomDrive = 1e-4f;

    for (int i = 0; i < numFrames; ++i) {
        // Parameter smoothing (15ms time-constant)
        smoothGr_ += (targetGr - smoothGr_) * coefParamSmooth15ms_;
        smoothRecovery_ += (targetRecovery - smoothRecovery_) * coefParamSmooth15ms_;
        smoothMix_ += (targetMix - smoothMix_) * coefParamSmooth15ms_;
        smoothOutDb_ += (targetOutDb - smoothOutDb_) * coefParamSmooth15ms_;

        const float thr = 0.0f + (-30.0f - 0.0f) * smoothGr_; // lerp(0, -30, p.gr)
        const float ratio = 1.5f + (v.maxRatio - 1.5f) * smoothGr_; // lerp(1.5, v.maxRatio, p.gr)

        const float dryL = buffer[i * 2];
        const float dryR = buffer[i * 2 + 1];

        // 1. Detector (stereo: max of L/R with 80Hz sidechain HPF)
        const float sL = sidechainHpfL_.process(dryL);
        const float sR = sidechainHpfR_.process(dryR);
        const float s = std::max(std::abs(sL), std::abs(sR));

        float levelDb;
        if (detector == DETECTOR_PEAK) {
            levelDb = 20.0f * std::log10(s + 1e-9f);
        } else {
            rmsState_ += (s * s - rmsState_) * coefRms20ms_;
            if (rmsState_ < 0.0f) rmsState_ = 0.0f;
            levelDb = 10.0f * std::log10(rmsState_ + 1e-9f);
        }

        // 2. Gain computer with soft knee
        const float over = levelDb - thr;
        float curveOutDb;
        if (2.0f * over < -v.knee) {
            curveOutDb = levelDb;
        } else if (2.0f * std::abs(over) <= v.knee) {
            const float kTerm = over + v.knee * 0.5f;
            curveOutDb = levelDb + (1.0f / ratio - 1.0f) * (kTerm * kTerm) / (2.0f * v.knee);
        } else {
            curveOutDb = thr + over / ratio;
        }
        float targetGR = levelDb - curveOutDb;
        if (targetGR < 0.0f) targetGR = 0.0f;

        // 3. Release (manual or auto)
        float relC;
        if (recAuto) {
            const float grNorm = std::clamp(grState_ / 12.0f, 0.0f, 1.0f);
            sustain_ += (grNorm - sustain_) * coefSustain2000ms_;
            const float relMs = 70.0f + (800.0f - 70.0f) * sustain_; // lerp(70, 800, sustain)
            relC = calcCoef(relMs, sr);
        } else {
            relC = calcCoef(smoothRecovery_, sr);
        }

        // 4. Smooth gain reduction
        if (targetGR > grState_) {
            grState_ += (targetGR - grState_) * atkC;
        } else {
            grState_ += (targetGR - grState_) * relC;
        }

        // 5. Apply gain reduction + auto makeup
        const float makeupDb = -thr * (1.0f - 1.0f / ratio) * 0.5f;
        const float gainLin = std::pow(10.0f, (-grState_ + makeupDb) * 0.05f);
        float compL = dryL * gainLin;
        float compR = dryR * gainLin;

        // 6. Asymmetric tube / valve saturation
        compL = (std::tanh(v.drive * compL + bias) - tanhBias) / denomDrive;
        compR = (std::tanh(v.drive * compR + bias) - tanhBias) / denomDrive;

        // 7. Voicing timbre filtering (RADIO mode uses 100Hz HPF + 10kHz LPF)
        if (v.hasTimbre) {
            compL = timbreHpL_.process(compL);
            compR = timbreHpR_.process(compR);
            compL = timbreLpL_.process(compL);
            compR = timbreLpR_.process(compR);
        }

        // 8. Parallel dry/wet mix + output gain
        const float outGainLin = std::pow(10.0f, smoothOutDb_ * 0.05f);
        float yL = (dryL * (1.0f - smoothMix_) + compL * smoothMix_) * outGainLin;
        float yR = (dryR * (1.0f - smoothMix_) + compR * smoothMix_) * outGainLin;

        // NaN / Inf / Denormal protection
        yL = protectAudio(yL);
        yR = protectAudio(yR);

        buffer[i * 2] = yL;
        buffer[i * 2 + 1] = yR;

        // 9. Output RMS VU (~300ms ballistic)
        const float pwr = 0.5f * (yL * yL + yR * yR);
        vuState_ += (pwr - vuState_) * coefVu300ms_;
    }

    // Publish telemetry for UI thread (30-60 fps)
    const float vuDb = 10.0f * std::log10(vuState_ + 1e-9f);
    telemetryVuDb_.store(vuDb, std::memory_order_relaxed);
    telemetryGrDb_.store(grState_, std::memory_order_relaxed);
}
