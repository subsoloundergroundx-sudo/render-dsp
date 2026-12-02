#include "BlomDynamicsModule.h"

void BlomDynamicsModule::BiquadFilter::setHighpass(float freq, float sampleRate, float Q) {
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

void BlomDynamicsModule::BiquadFilter::setLowpass(float freq, float sampleRate, float Q) {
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

BlomDynamicsModule::BlomDynamicsModule() {
    id_ = 22;
    sampleRate_ = 48000;
    reset();
    updateFilterCoefficients();
}

void BlomDynamicsModule::setSampleRate(int sampleRate) {
    if (sampleRate_ != sampleRate && sampleRate > 0) {
        sampleRate_ = sampleRate;
        reset();
        updateFilterCoefficients();
    }
}

void BlomDynamicsModule::reset() {
    for (int b = 0; b < 3; ++b) {
        bands_[b].reset();
    }

    lrLowMidL_.reset(); lrLowMidR_.reset();
    lrMidHighL_.reset(); lrMidHighR_.reset();

    for (int i = 0; i < DRY_DELAY_SAMPLES; ++i) {
        dryDelayL_[i] = 0.0f;
        dryDelayR_[i] = 0.0f;
    }
    dryDelayIndex_ = 0;

    telemetryInLevelDb_.store(-60.0f, std::memory_order_relaxed);
    telemetryOutLevelDb_.store(-60.0f, std::memory_order_relaxed);
    telemetryLowGainDb_.store(0.0f, std::memory_order_relaxed);
    telemetryMidGainDb_.store(0.0f, std::memory_order_relaxed);
    telemetryHighGainDb_.store(0.0f, std::memory_order_relaxed);
    telemetryExpansionDb_.store(0.0f, std::memory_order_relaxed);
}

void BlomDynamicsModule::setAmount(float amount) {
    targetAmount_.store(std::clamp(amount, 0.0f, 1.0f), std::memory_order_relaxed);
}

void BlomDynamicsModule::setPunch(float punch) {
    targetPunch_.store(std::clamp(punch, 0.0f, 1.0f), std::memory_order_relaxed);
}

void BlomDynamicsModule::setBody(float body) {
    targetBody_.store(std::clamp(body, 0.0f, 1.0f), std::memory_order_relaxed);
}

void BlomDynamicsModule::setAir(float air) {
    targetAir_.store(std::clamp(air, 0.0f, 1.0f), std::memory_order_relaxed);
}

void BlomDynamicsModule::setMix(float mix) {
    targetMix_.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed);
}

void BlomDynamicsModule::setAllParams(float amount, float punch, float body, float air, float mix) {
    setAmount(amount);
    setPunch(punch);
    setBody(body);
    setAir(air);
    setMix(mix);
}

void BlomDynamicsModule::getTelemetry(TelemetryData& outTelem) const {
    outTelem.inLevelDb = telemetryInLevelDb_.load(std::memory_order_relaxed);
    outTelem.outLevelDb = telemetryOutLevelDb_.load(std::memory_order_relaxed);
    outTelem.lowGainDb = telemetryLowGainDb_.load(std::memory_order_relaxed);
    outTelem.midGainDb = telemetryMidGainDb_.load(std::memory_order_relaxed);
    outTelem.highGainDb = telemetryHighGainDb_.load(std::memory_order_relaxed);
    outTelem.expansionDb = telemetryExpansionDb_.load(std::memory_order_relaxed);
}

void BlomDynamicsModule::updateFilterCoefficients() {
    float sr = static_cast<float>(sampleRate_);
    // Linkwitz-Riley 4th-order crossovers: Low (<200 Hz), Mid (200 - 5000 Hz), High (>5000 Hz)
    lrLowMidL_.setCutoff(200.0f, sr);
    lrLowMidR_.setCutoff(200.0f, sr);

    lrMidHighL_.setCutoff(5000.0f, sr);
    lrMidHighR_.setCutoff(5000.0f, sr);
}

void BlomDynamicsModule::process(float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0) return;

    if (bypass_) {
        telemetryLowGainDb_.store(0.0f, std::memory_order_relaxed);
        telemetryMidGainDb_.store(0.0f, std::memory_order_relaxed);
        telemetryHighGainDb_.store(0.0f, std::memory_order_relaxed);
        telemetryExpansionDb_.store(0.0f, std::memory_order_relaxed);
        return;
    }

    float amount = targetAmount_.load(std::memory_order_relaxed);
    float punch = targetPunch_.load(std::memory_order_relaxed);
    float body = targetBody_.load(std::memory_order_relaxed);
    float air = targetAir_.load(std::memory_order_relaxed);
    float mix = targetMix_.load(std::memory_order_relaxed);

    float sr = static_cast<float>(sampleRate_);
    float smoothRate = calcCoef(15.0f, sr);
    smoothAmount_ += (amount - smoothAmount_) * smoothRate;
    smoothPunch_ += (punch - smoothPunch_) * smoothRate;
    smoothBody_ += (body - smoothBody_) * smoothRate;
    smoothAir_ += (air - smoothAir_) * smoothRate;
    smoothMix_ += (mix - smoothMix_) * smoothRate;

    // Transient & upward expansion time constants
    float fastAtk = calcCoef(1.0f, sr);
    float fastRel = calcCoef(20.0f, sr);
    float slowAtk = calcCoef(20.0f, sr);
    float slowRel = calcCoef(200.0f, sr);
    float longLevelCoef = calcCoef(3000.0f, sr);
    float gainAtk = calcCoef(2.0f, sr);
    float gainRel = calcCoef(30.0f, sr);

    // Band scaling factors
    // 0: Low (<200 Hz), 1: Mid (200-5000 Hz), 2: High (>5000 Hz)
    constexpr float bandPunchScale[3] = {1.25f, 1.0f, 0.75f};
    constexpr float bandBodyScale[3]  = {1.20f, 1.0f, 0.70f};

    // Body factor: 0..1 mapped so 0.5 = 0, >0.5 extends tail, <0.5 shortens tail
    float bodyFactor = (smoothBody_ - 0.5f) * 2.0f; // -1 to +1

    // Upward expansion ratio: 1.2 to 2.0
    float upRatio = 1.2f + 0.8f * smoothAmount_;
    float upExpansionFactor = 1.0f - (1.0f / upRatio);

    float inPeakSum = 0.0f;
    float outPeakSum = 0.0f;
    float maxExp = 0.0f;

    for (int i = 0; i < numFrames; ++i) {
        float inL = buffer[i * 2];
        float inR = buffer[i * 2 + 1];

        inPeakSum = std::max(inPeakSum, std::max(std::abs(inL), std::abs(inR)));

        // Store dry sample into delay line for delay-compensated parallel mix
        float xDelayedL = dryDelayL_[dryDelayIndex_];
        float xDelayedR = dryDelayR_[dryDelayIndex_];
        dryDelayL_[dryDelayIndex_] = inL;
        dryDelayR_[dryDelayIndex_] = inR;
        dryDelayIndex_ = (dryDelayIndex_ + 1) % DRY_DELAY_SAMPLES;

        // 1. Split x into 3 bands with Linkwitz-Riley 4th order:
        // Split 1 at 200 Hz
        float lowL = 0.0f, midHighL = 0.0f;
        float lowR = 0.0f, midHighR = 0.0f;
        lrLowMidL_.process(inL, lowL, midHighL);
        lrLowMidR_.process(inR, lowR, midHighR);

        // Split 2 at 5000 Hz
        float midL = 0.0f, highL = 0.0f;
        float midR = 0.0f, highR = 0.0f;
        lrMidHighL_.process(midHighL, midL, highL);
        lrMidHighR_.process(midHighR, midR, highR);

        float xbL[3] = {lowL, midL, highL};
        float xbR[3] = {lowR, midR, highR};
        float ybL[3] = {0.0f, 0.0f, 0.0f};
        float ybR[3] = {0.0f, 0.0f, 0.0f};

        // 2. Process each band
        for (int b = 0; b < 3; ++b) {
            BandState& band = bands_[b];
            float curL = xbL[b];
            float curR = xbR[b];
            float mag = std::max(std::abs(curL), std::abs(curR));

            // Envelope followers: envFast (1ms / 20ms) and envSlow (20ms / 200ms)
            if (mag > band.envFast) band.envFast += (mag - band.envFast) * fastAtk;
            else band.envFast += (mag - band.envFast) * fastRel;

            if (mag > band.envSlow) band.envSlow += (mag - band.envSlow) * slowAtk;
            else band.envSlow += (mag - band.envSlow) * slowRel;

            float diffDb = toDb(band.envFast) - toDb(band.envSlow);

            // Transient shaper
            float shapeDb = 0.0f;
            if (diffDb > 0.0f) {
                // Realça ataque
                shapeDb = diffDb * smoothPunch_ * bandPunchScale[b];
            } else {
                // Controla cauda: body > 0 alonga (boosts decay), body < 0 encurta (attenuates decay)
                shapeDb = (-diffDb) * bodyFactor * bandBodyScale[b];
            }

            // Expansão upward automática
            float levelDb = toDb(band.envSlow);
            band.longLevel += (levelDb - band.longLevel) * longLevelCoef;
            float thresholdDb = band.longLevel - 3.0f;
            float upDb = std::max(0.0f, levelDb - thresholdDb) * upExpansionFactor;
            maxExp = std::max(maxExp, upDb);

            // Combined gain clamped between -6 dB and +6 dB, scaled by amount
            float gainDb = std::clamp(shapeDb + upDb, -6.0f, 6.0f) * smoothAmount_;

            // Smooth gain (2ms attack / 30ms release)
            if (gainDb > band.gainSmoothedDb) {
                band.gainSmoothedDb += (gainDb - band.gainSmoothedDb) * gainAtk;
            } else {
                band.gainSmoothedDb += (gainDb - band.gainSmoothedDb) * gainRel;
            }

            // Apply gain
            float linGain = dbToLin(band.gainSmoothedDb);
            float procL = curL * linGain;
            float procR = curR * linGain;

            // Saturação leve só nos picos realçados
            float peakWeight = std::clamp(band.gainSmoothedDb / 6.0f, 0.0f, 1.0f);
            if (peakWeight > 0.001f) {
                float satWeight = 0.25f * peakWeight;
                procL = (1.0f - satWeight) * procL + satWeight * (std::tanh(procL * 1.5f) / 1.5f);
                procR = (1.0f - satWeight) * procR + satWeight * (std::tanh(procR * 1.5f) / 1.5f);
                // DC blocker protection
                procL = band.dcBlockerL.process(procL);
                procR = band.dcBlockerR.process(procR);
            }

            // Agudos (band 2): controle de Air para abertura e proteção sibilante
            if (b == 2) {
                procL = (1.0f - smoothAir_) * curL + smoothAir_ * procL;
                procR = (1.0f - smoothAir_) * curR + smoothAir_ * procR;
            }

            ybL[b] = procL;
            ybR[b] = procR;
        }

        // 3. Sum bands (flat reconstruction)
        float yL = ybL[0] + ybL[1] + ybL[2];
        float yR = ybR[0] + ybR[1] + ybR[2];

        // 4. Safety soft limiter (-0.3 dBFS ceiling = 0.96605f)
        constexpr float CEIL = 0.96605f;
        if (std::abs(yL) > CEIL) yL = std::tanh(yL / CEIL) * CEIL;
        if (std::abs(yR) > CEIL) yR = std::tanh(yR / CEIL) * CEIL;

        yL = protectSample(yL);
        yR = protectSample(yR);

        // 5. Parallel dry/wet mix with group delay compensation
        float outL = (1.0f - smoothMix_) * xDelayedL + smoothMix_ * yL;
        float outR = (1.0f - smoothMix_) * xDelayedR + smoothMix_ * yR;

        outL = protectSample(outL);
        outR = protectSample(outR);

        buffer[i * 2] = outL;
        buffer[i * 2 + 1] = outR;

        outPeakSum = std::max(outPeakSum, std::max(std::abs(outL), std::abs(outR)));
    }

    float inDb = 20.0f * std::log10(std::max(inPeakSum, 1e-9f));
    float outDb = 20.0f * std::log10(std::max(outPeakSum, 1e-9f));

    telemetryInLevelDb_.store(inDb, std::memory_order_relaxed);
    telemetryOutLevelDb_.store(outDb, std::memory_order_relaxed);
    telemetryLowGainDb_.store(bands_[0].gainSmoothedDb, std::memory_order_relaxed);
    telemetryMidGainDb_.store(bands_[1].gainSmoothedDb, std::memory_order_relaxed);
    telemetryHighGainDb_.store(bands_[2].gainSmoothedDb, std::memory_order_relaxed);
    telemetryExpansionDb_.store(maxExp, std::memory_order_relaxed);
}
