#include "SmartCompModule.h"

void SmartCompModule::BiquadFilter::setHighpass(float freq, float sampleRate, float Q) {
    freq = std::clamp(freq, 10.0f, sampleRate * 0.49f);
    float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
    float cosw0 = std::cos(w0);
    float alpha = std::sin(w0) / (2.0f * std::max(Q, 0.01f));
    float a0 = 1.0f + alpha;
    b0_ = ((1.0f + cosw0) * 0.5f) / a0;
    b1_ = (-(1.0f + cosw0)) / a0;
    b2_ = ((1.0f + cosw0) * 0.5f) / a0;
    a1_ = (-2.0f * cosw0) / a0;
    a2_ = (1.0f - alpha) / a0;
}

void SmartCompModule::BiquadFilter::setLowpass(float freq, float sampleRate, float Q) {
    freq = std::clamp(freq, 20.0f, sampleRate * 0.49f);
    float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
    float cosw0 = std::cos(w0);
    float alpha = std::sin(w0) / (2.0f * std::max(Q, 0.01f));
    float a0 = 1.0f + alpha;
    b0_ = ((1.0f - cosw0) * 0.5f) / a0;
    b1_ = (1.0f - cosw0) / a0;
    b2_ = ((1.0f - cosw0) * 0.5f) / a0;
    a1_ = (-2.0f * cosw0) / a0;
    a2_ = (1.0f - alpha) / a0;
}

void SmartCompModule::BiquadFilter::setPeaking(float freq, float gainDb, float sampleRate, float Q) {
    freq = std::clamp(freq, 20.0f, sampleRate * 0.49f);
    float A = std::pow(10.0f, gainDb * 0.025f);
    float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
    float cosw0 = std::cos(w0);
    float alpha = std::sin(w0) / (2.0f * std::max(Q, 0.01f));
    float a0 = 1.0f + alpha / A;
    b0_ = (1.0f + alpha * A) / a0;
    b1_ = (-2.0f * cosw0) / a0;
    b2_ = (1.0f - alpha * A) / a0;
    a1_ = (-2.0f * cosw0) / a0;
    a2_ = (1.0f - alpha / A) / a0;
}

SmartCompModule::SmartCompModule() {
    id_ = 21;
    sampleRate_ = 48000;
    reset();
    updateFilterCoefficients();
}

void SmartCompModule::setSampleRate(int sampleRate) {
    if (sampleRate_ != sampleRate && sampleRate > 0) {
        sampleRate_ = sampleRate;
        reset();
        updateFilterCoefficients();
    }
}

void SmartCompModule::reset() {
    fullCore_.reset();
    lowCore_.reset();
    midCore_.reset();
    highCore_.reset();

    scHpfL_.reset(); scHpfR_.reset();
    scLpfL_.reset(); scLpfR_.reset();
    scFocusL_.reset(); scFocusR_.reset();

    lrLowMidL_.reset(); lrLowMidR_.reset();
    lrMidHighL_.reset(); lrMidHighR_.reset();

    for (int i = 0; i < DRY_DELAY_SAMPLES; ++i) {
        dryDelayL_[i] = 0.0f;
        dryDelayR_[i] = 0.0f;
    }
    dryDelayIndex_ = 0;

    telemetryInLevelDb_.store(-60.0f, std::memory_order_relaxed);
    telemetryOutLevelDb_.store(-60.0f, std::memory_order_relaxed);
    telemetryGrDb_.store(0.0f, std::memory_order_relaxed);
    telemetryCrestDb_.store(6.0f, std::memory_order_relaxed);
}

void SmartCompModule::setAmount(float amount) {
    targetAmount_.store(std::clamp(amount, 0.0f, 1.0f), std::memory_order_relaxed);
}

void SmartCompModule::setDrive(float drive) {
    targetDrive_.store(std::clamp(drive, 0.0f, 3.0f), std::memory_order_relaxed);
}

void SmartCompModule::setMix(float mix) {
    targetMix_.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed);
}

void SmartCompModule::setHpf(float freqHz) {
    targetHpf_.store(std::clamp(freqHz, 20.0f, 300.0f), std::memory_order_relaxed);
}

void SmartCompModule::setLpf(float freqHz) {
    targetLpf_.store(std::clamp(freqHz, 2000.0f, 22000.0f), std::memory_order_relaxed);
}

void SmartCompModule::setFocusFreq(float freqHz) {
    targetFocusFreq_.store(std::clamp(freqHz, 100.0f, 8000.0f), std::memory_order_relaxed);
}

void SmartCompModule::setFocusGain(float gainDb) {
    targetFocusGain_.store(std::clamp(gainDb, -12.0f, 12.0f), std::memory_order_relaxed);
}

void SmartCompModule::setMode(int mode) {
    targetMode_.store(mode == MODE_MULTI ? MODE_MULTI : MODE_FULL, std::memory_order_relaxed);
}

void SmartCompModule::setAllParams(float amount, float drive, float mix, float hpf, float lpf, float focusFreq, float focusGain, int mode) {
    setAmount(amount);
    setDrive(drive);
    setMix(mix);
    setHpf(hpf);
    setLpf(lpf);
    setFocusFreq(focusFreq);
    setFocusGain(focusGain);
    setMode(mode);
}

void SmartCompModule::getTelemetry(TelemetryData& outTelem) const {
    outTelem.inLevelDb = telemetryInLevelDb_.load(std::memory_order_relaxed);
    outTelem.outLevelDb = telemetryOutLevelDb_.load(std::memory_order_relaxed);
    outTelem.grDb = telemetryGrDb_.load(std::memory_order_relaxed);
    outTelem.crestDb = telemetryCrestDb_.load(std::memory_order_relaxed);
}

void SmartCompModule::updateFilterCoefficients() {
    float sr = static_cast<float>(sampleRate_);
    scHpfL_.setHighpass(smoothHpf_, sr);
    scHpfR_.setHighpass(smoothHpf_, sr);
    scLpfL_.setLowpass(smoothLpf_, sr);
    scLpfR_.setLowpass(smoothLpf_, sr);
    scFocusL_.setPeaking(smoothFocusFreq_, smoothFocusGain_, sr, 1.2f);
    scFocusR_.setPeaking(smoothFocusFreq_, smoothFocusGain_, sr, 1.2f);

    lrLowMidL_.setCutoff(200.0f, sr);
    lrLowMidR_.setCutoff(200.0f, sr);
    lrMidHighL_.setCutoff(3500.0f, sr);
    lrMidHighR_.setCutoff(3500.0f, sr);
}

void SmartCompModule::processCore(float inL, float inR, float scInL, float scInR,
                                 CompressorCore& core,
                                 float amount, float drive,
                                 float& outL, float& outR) {
    float sr = static_cast<float>(sampleRate_);

    // 1. Hybrid Peak + RMS detector
    float scAbsL = std::abs(scInL);
    float scAbsR = std::abs(scInR);
    float scAbs = std::max(scAbsL, scAbsR);
    float scSq = 0.5f * (scInL * scInL + scInR * scInR);

    // Peak follower: fast attack (1ms), natural release (50ms)
    float peakAtkCoef = calcCoef(1.0f, sr);
    float peakRelCoef = calcCoef(50.0f, sr);
    if (scAbs > core.envPeak) {
        core.envPeak += (scAbs - core.envPeak) * peakAtkCoef;
    } else {
        core.envPeak += (scAbs - core.envPeak) * peakRelCoef;
    }

    // RMS follower (~50ms window)
    float rmsCoef = calcCoef(50.0f, sr);
    core.envRms += (scSq - core.envRms) * rmsCoef;
    float rmsVal = std::sqrt(std::max(core.envRms, 1e-9f));

    // Hybrid level: blend 65% RMS + 35% Peak
    float level = (1.0f - 0.35f) * rmsVal + 0.35f * core.envPeak;
    float levelDb = linToDb(level);

    // 2. Reading music / Crest factor tracking
    float instPeakDb = linToDb(core.envPeak);
    float instRmsDb = linToDb(rmsVal);
    float instCrest = std::max(instPeakDb - instRmsDb, 0.0f);
    float crestCoef = calcCoef(500.0f, sr);
    core.crest += (instCrest - core.crest) * crestCoef;

    // crestNorm: 0 = sustained (dense pads/drones), 1 = very transient (drums/percussion)
    float crestNorm = std::clamp((core.crest - 6.0f) / 12.0f, 0.0f, 1.0f);

    // Program long-term average level (~3 sec window)
    float longLevelCoef = calcCoef(3000.0f, sr);
    core.longLevel += (levelDb - core.longLevel) * longLevelCoef;

    // 3. Automatic attack and release times
    // High transient -> slower attack (35ms) to preserve punch; sustained -> fast attack (5ms)
    float attackMs = (1.0f - crestNorm) * 5.0f + crestNorm * 35.0f;
    float relFastMs = 60.0f;
    float relSlowMs = 600.0f;
    float relMix = 1.0f - crestNorm; // sustained -> slow release
    float baseRelMs = (1.0f - relMix) * relFastMs + relMix * relSlowMs;

    // 4. Gain computer with wide knee (10 dB)
    // Max GR capped between 3 and 6 dB based on Amount
    float maxGrDb = (1.0f - amount) * 3.0f + amount * 6.0f;
    // Release elongates when gain reduction is deep
    float deepGrFactor = 1.0f + 0.5f * (std::abs(core.grSmoothed) / (maxGrDb + 1e-6f));
    float relMs = baseRelMs * deepGrFactor;

    float thresholdDb = core.longLevel + 2.0f - amount * 6.0f;
    float ratio = 1.5f + amount * 2.5f; // ratio 1.5:1 to 4:1
    float kneeDb = 10.0f;

    // Soft-knee computation
    float over = levelDb - thresholdDb;
    float outDb;
    if (2.0f * over < -kneeDb) {
        outDb = levelDb;
    } else if (2.0f * std::abs(over) <= kneeDb) {
        float kneeOffset = over + kneeDb * 0.5f;
        outDb = levelDb + (1.0f / ratio - 1.0f) * (kneeOffset * kneeOffset) / (2.0f * kneeDb);
    } else {
        outDb = thresholdDb + over / ratio;
    }

    float grTarget = outDb - levelDb; // reduction in dB (<= 0)
    grTarget = std::max(grTarget, -maxGrDb); // clamp max reduction

    // 5. Adaptive envelope smoothing
    if (grTarget < core.grSmoothed) {
        core.grSmoothed += (grTarget - core.grSmoothed) * calcCoef(attackMs, sr);
    } else {
        core.grSmoothed += (grTarget - core.grSmoothed) * calcCoef(relMs, sr);
    }

    // 6. Apply gain + auto makeup + saturation inside signal path
    float autoMakeupDb = -thresholdDb * (1.0f - 1.0f / ratio) * 0.35f;
    float linGain = dbToLin(core.grSmoothed + autoMakeupDb);

    float yL = inL * linGain;
    float yR = inR * linGain;

    // Saturation intensity scales with GR depth
    float satAmount = drive * (0.3f + 0.7f * std::abs(core.grSmoothed) / (maxGrDb + 1e-6f));

    // Valve even harmonics (y + 0.2*y*y)
    float evenL = yL + 0.2f * yL * yL;
    float evenR = yR + 0.2f * yR * yR;

    // Tape odd harmonics (tanh soft rounding)
    float driveScale = 1.0f + 2.0f * satAmount;
    float oddL = std::tanh(yL * driveScale) / driveScale;
    float oddR = std::tanh(yR * driveScale) / driveScale;

    // Combined color (40% tube even + 60% tape odd)
    float satL = (1.0f - 0.4f) * oddL + 0.4f * evenL;
    float satR = (1.0f - 0.4f) * oddR + 0.4f * evenR;

    // DC Blocker after asymmetric saturation
    outL = core.dcBlockerL.process(satL);
    outR = core.dcBlockerR.process(satR);
}

void SmartCompModule::process(float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0) return;

    if (bypass_) {
        telemetryGrDb_.store(0.0f, std::memory_order_relaxed);
        return;
    }

    float amount = targetAmount_.load(std::memory_order_relaxed);
    float drive = targetDrive_.load(std::memory_order_relaxed);
    float mix = targetMix_.load(std::memory_order_relaxed);
    float hpf = targetHpf_.load(std::memory_order_relaxed);
    float lpf = targetLpf_.load(std::memory_order_relaxed);
    float focusFreq = targetFocusFreq_.load(std::memory_order_relaxed);
    float focusGain = targetFocusGain_.load(std::memory_order_relaxed);
    int mode = targetMode_.load(std::memory_order_relaxed);

    float smoothRate = calcCoef(15.0f, static_cast<float>(sampleRate_));
    smoothAmount_ += (amount - smoothAmount_) * smoothRate;
    smoothDrive_ += (drive - smoothDrive_) * smoothRate;
    smoothMix_ += (mix - smoothMix_) * smoothRate;
    smoothHpf_ += (hpf - smoothHpf_) * smoothRate;
    smoothLpf_ += (lpf - smoothLpf_) * smoothRate;
    smoothFocusFreq_ += (focusFreq - smoothFocusFreq_) * smoothRate;
    smoothFocusGain_ += (focusGain - smoothFocusGain_) * smoothRate;

    updateFilterCoefficients();

    float inPeakSum = 0.0f;
    float outPeakSum = 0.0f;
    float primaryGr = 0.0f;
    float primaryCrest = 6.0f;

    for (int i = 0; i < numFrames; ++i) {
        float inL = buffer[i * 2];
        float inR = buffer[i * 2 + 1];

        inPeakSum = std::max(inPeakSum, std::max(std::abs(inL), std::abs(inR)));

        // Phase alignment dry buffer
        dryDelayL_[dryDelayIndex_] = inL;
        dryDelayR_[dryDelayIndex_] = inR;
        int readIndex = (dryDelayIndex_ - 2 + DRY_DELAY_SAMPLES) % DRY_DELAY_SAMPLES;
        float dryDelayedL = dryDelayL_[readIndex];
        float dryDelayedR = dryDelayR_[readIndex];
        dryDelayIndex_ = (dryDelayIndex_ + 1) % DRY_DELAY_SAMPLES;

        float wetL = 0.0f;
        float wetR = 0.0f;

        if (mode == MODE_FULL) {
            // Fullband Sidechain: HPF -> LPF -> Focus Peaking
            float scL = scFocusL_.process(scLpfL_.process(scHpfL_.process(inL)));
            float scR = scFocusR_.process(scLpfR_.process(scHpfR_.process(inR)));

            processCore(inL, inR, scL, scR, fullCore_, smoothAmount_, smoothDrive_, wetL, wetR);
            primaryGr = fullCore_.grSmoothed;
            primaryCrest = fullCore_.crest;
        } else {
            // Multiband mode: 3-band Linkwitz-Riley 4th order crossover
            float lowInL, midHighInL;
            lrLowMidL_.process(inL, lowInL, midHighInL);
            float midInL, highInL;
            lrMidHighL_.process(midHighInL, midInL, highInL);

            float lowInR, midHighInR;
            lrLowMidR_.process(inR, lowInR, midHighInR);
            float midInR, highInR;
            lrMidHighR_.process(midHighInR, midInR, highInR);

            float lowWetL, lowWetR;
            processCore(lowInL, lowInR, lowInL, lowInR, lowCore_, smoothAmount_, smoothDrive_, lowWetL, lowWetR);

            float midWetL, midWetR;
            processCore(midInL, midInR, midInL, midInR, midCore_, smoothAmount_, smoothDrive_, midWetL, midWetR);

            float highWetL, highWetR;
            processCore(highInL, highInR, highInL, highInR, highCore_, smoothAmount_, smoothDrive_, highWetL, highWetR);

            wetL = lowWetL + midWetL + highWetL;
            wetR = lowWetR + midWetR + highWetR;

            primaryGr = std::min({lowCore_.grSmoothed, midCore_.grSmoothed, highCore_.grSmoothed});
            primaryCrest = midCore_.crest;
        }

        // Parallel Dry/Wet Mix
        float outL = (1.0f - smoothMix_) * dryDelayedL + smoothMix_ * wetL;
        float outR = (1.0f - smoothMix_) * dryDelayedR + smoothMix_ * wetR;

        // Soft Safety Output Limiter (-0.3 dBFS ceiling = ~0.966)
        constexpr float CEIL = 0.96605f;
        if (std::abs(outL) > CEIL) {
            outL = std::tanh(outL / CEIL) * CEIL;
        }
        if (std::abs(outR) > CEIL) {
            outR = std::tanh(outR / CEIL) * CEIL;
        }

        outL = protectSample(outL);
        outR = protectSample(outR);

        buffer[i * 2] = outL;
        buffer[i * 2 + 1] = outR;

        outPeakSum = std::max(outPeakSum, std::max(std::abs(outL), std::abs(outR)));
    }

    // Publish telemetry to UI thread lock-free
    telemetryInLevelDb_.store(linToDb(inPeakSum), std::memory_order_relaxed);
    telemetryOutLevelDb_.store(linToDb(outPeakSum), std::memory_order_relaxed);
    telemetryGrDb_.store(primaryGr, std::memory_order_relaxed);
    telemetryCrestDb_.store(primaryCrest, std::memory_order_relaxed);
}
