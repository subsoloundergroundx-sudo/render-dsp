#include "VulfCompressorModule.h"
#include <cmath>
#include <cstring>
#include <algorithm>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

void VulfCompressorModule::Biquad::setLowPass(float freq, float sampleRate, float q) {
    freq = std::clamp(freq, 20.0f, sampleRate * 0.48f);
    float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
    float alpha = std::sin(w0) / (2.0f * q);
    float cosw0 = std::cos(w0);

    float a0 = 1.0f + alpha;
    b0 = ((1.0f - cosw0) / 2.0f) / a0;
    b1 = (1.0f - cosw0) / a0;
    b2 = ((1.0f - cosw0) / 2.0f) / a0;
    a1 = (-2.0f * cosw0) / a0;
    a2 = (1.0f - alpha) / a0;
}

void VulfCompressorModule::Biquad::setHighPass(float freq, float sampleRate, float q) {
    freq = std::clamp(freq, 10.0f, sampleRate * 0.48f);
    float w0 = 2.0f * static_cast<float>(M_PI) * freq / sampleRate;
    float alpha = std::sin(w0) / (2.0f * q);
    float cosw0 = std::cos(w0);

    float a0 = 1.0f + alpha;
    b0 = ((1.0f + cosw0) / 2.0f) / a0;
    b1 = -(1.0f + cosw0) / a0;
    b2 = ((1.0f + cosw0) / 2.0f) / a0;
    a1 = (-2.0f * cosw0) / a0;
    a2 = (1.0f - alpha) / a0;
}

VulfCompressorModule::VulfCompressorModule() {
    sampleRate_ = 48000;
    id_ = 17;
    delayBufL_.resize(WOBBLE_BUFFER_SIZE, 0.0f);
    delayBufR_.resize(WOBBLE_BUFFER_SIZE, 0.0f);
    reset();
    updateCoefficients();
}

void VulfCompressorModule::setSampleRate(int sampleRate) {
    if (sampleRate > 0 && sampleRate != sampleRate_) {
        sampleRate_ = sampleRate;
        reset();
        updateCoefficients();
    }
}

void VulfCompressorModule::reset() {
    envDetectorL_ = 0.0f;
    envDetectorR_ = 0.0f;
    gainReductionL_ = 1.0f;
    gainReductionR_ = 1.0f;
    delayWriteIdx_ = 0;
    std::fill(delayBufL_.begin(), delayBufL_.end(), 0.0f);
    std::fill(delayBufR_.begin(), delayBufR_.end(), 0.0f);

    lpL_.reset(); lpR_.reset();
    hpL_.reset(); hpR_.reset();
    scHpfL_.reset(); scHpfR_.reset();

    wowPhaseL_ = 0.0f;
    wowPhaseR_ = 0.25f;
    flutterPhase_ = 0.0f;
    analogDriftPhase_ = 0.0f;
    noiseDuckingEnv_ = 0.0f;
    vinylCrackleTimer_ = 0.0f;
    lossHoldSampleL_ = 0.0f;
    lossHoldSampleR_ = 0.0f;
    lossPhaseAccum_ = 0.0f;
}

void VulfCompressorModule::setComp(float amount) {
    comp_.store(std::clamp(amount, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setSpeed(float speed) {
    speed_.store(std::clamp(speed, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setMix(float mix) {
    mix_.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setCrunch(float crunch) {
    crunch_.store(std::clamp(crunch, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setWow(float wow) {
    wow_.store(std::clamp(wow, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setFlutter(float flutter) {
    flutter_.store(std::clamp(flutter, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setNoise(float noise) {
    noise_.store(std::clamp(noise, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setNoiseMode(int mode) {
    noiseMode_.store(std::clamp(mode, 0, 2), std::memory_order_relaxed);
}

void VulfCompressorModule::setNoiseDuck(float duck) {
    noiseDuck_.store(std::clamp(duck, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setLoss(float loss) {
    loss_.store(std::clamp(loss, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setHighCut(float hz) {
    highCutHz_.store(std::clamp(hz, 1000.0f, 20000.0f), std::memory_order_relaxed);
    lpL_.setLowPass(highCutHz_.load(), static_cast<float>(sampleRate_));
    lpR_.setLowPass(highCutHz_.load(), static_cast<float>(sampleRate_));
}

void VulfCompressorModule::setLowCut(float hz) {
    lowCutHz_.store(std::clamp(hz, 20.0f, 500.0f), std::memory_order_relaxed);
    hpL_.setHighPass(lowCutHz_.load(), static_cast<float>(sampleRate_));
    hpR_.setHighPass(lowCutHz_.load(), static_cast<float>(sampleRate_));
}

void VulfCompressorModule::setSidechainHpf(float hz) {
    sidechainHpf_.store(std::clamp(hz, 20.0f, 600.0f), std::memory_order_relaxed);
    scHpfL_.setHighPass(sidechainHpf_.load(), static_cast<float>(sampleRate_));
    scHpfR_.setHighPass(sidechainHpf_.load(), static_cast<float>(sampleRate_));
}

void VulfCompressorModule::setStereoLink(float link) {
    stereoLink_.store(std::clamp(link, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setOutGainDb(float gainDb) {
    outGainDb_.store(std::clamp(gainDb, -24.0f, 24.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::setOversampling(int factor) {
    if (factor != 1 && factor != 2 && factor != 4) factor = 2;
    oversampling_.store(factor, std::memory_order_relaxed);
}

void VulfCompressorModule::setAnalogWarmth(float warmth) {
    analogWarmth_.store(std::clamp(warmth, 0.0f, 1.0f), std::memory_order_relaxed);
}

void VulfCompressorModule::updateCoefficients() {
    float sr = static_cast<float>(sampleRate_);
    lpL_.setLowPass(highCutHz_.load(), sr);
    lpR_.setLowPass(highCutHz_.load(), sr);
    hpL_.setHighPass(lowCutHz_.load(), sr);
    hpR_.setHighPass(lowCutHz_.load(), sr);
    scHpfL_.setHighPass(sidechainHpf_.load(), sr);
    scHpfR_.setHighPass(sidechainHpf_.load(), sr);
}

float VulfCompressorModule::readWobbleBuffer(const std::vector<float>& buf, int writeIdx, float delaySamples) const {
    float rIndex = static_cast<float>(writeIdx) - delaySamples;
    while (rIndex < 0.0f) rIndex += static_cast<float>(WOBBLE_BUFFER_SIZE);
    while (rIndex >= static_cast<float>(WOBBLE_BUFFER_SIZE)) rIndex -= static_cast<float>(WOBBLE_BUFFER_SIZE);

    int i0 = static_cast<int>(std::floor(rIndex));
    float frac = rIndex - static_cast<float>(i0);

    int im1 = (i0 - 1 + WOBBLE_BUFFER_SIZE) % WOBBLE_BUFFER_SIZE;
    int i1 = (i0 + 1) % WOBBLE_BUFFER_SIZE;
    int i2 = (i0 + 2) % WOBBLE_BUFFER_SIZE;

    float y0 = buf[im1];
    float y1 = buf[i0];
    float y2 = buf[i1];
    float y3 = buf[i2];

    // 4-point Hermite cubic interpolation for clean pitch shifting without artifacts
    float c0 = y1;
    float c1 = 0.5f * (y2 - y0);
    float c2 = y0 - 2.5f * y1 + 2.0f * y2 - 0.5f * y3;
    float c3 = 0.5f * (y3 - y0) + 1.5f * (y1 - y2);

    return ((c3 * frac + c2) * frac + c1) * frac + c0;
}

float VulfCompressorModule::applySaturation(float input, float drive) {
    if (drive <= 0.001f) return input;

    // Analog Preamp + Diode soft clipping saturation (Boss SP-303 / vintage console overdrive)
    float x = input * (1.0f + drive * 3.5f);
    
    // Asymmetric 2nd harmonic warmth
    float asym = 0.08f * drive * (x * x);
    float driven = x + (x >= 0.0f ? asym : -asym * 0.5f);

    // Fast tanh / soft-knee saturation curve
    float sat;
    if (std::abs(driven) < 1.0f) {
        sat = driven - (driven * driven * driven) * (0.33333333f * (0.5f + 0.5f * drive));
    } else {
        sat = (driven > 0.0f ? 1.0f : -1.0f) * (1.0f - std::exp(-std::abs(driven) * 0.8f));
    }

    // Auto-level compensation for crunch drive
    float compGain = 1.0f / (1.0f + drive * 0.75f);
    return sat * compGain;
}

void VulfCompressorModule::process(float* buffer, int numFrames) {
    if (bypass_ || !buffer || numFrames <= 0) {
        return;
    }

    float compVal = comp_.load(std::memory_order_relaxed);
    float speedVal = speed_.load(std::memory_order_relaxed);
    float mixVal = mix_.load(std::memory_order_relaxed);
    float crunchVal = crunch_.load(std::memory_order_relaxed);
    float wowVal = wow_.load(std::memory_order_relaxed);
    float flutterVal = flutter_.load(std::memory_order_relaxed);
    float noiseVal = noise_.load(std::memory_order_relaxed);
    int noiseModeVal = noiseMode_.load(std::memory_order_relaxed);
    float noiseDuckVal = noiseDuck_.load(std::memory_order_relaxed);
    float lossVal = loss_.load(std::memory_order_relaxed);
    float stereoLinkVal = stereoLink_.load(std::memory_order_relaxed);
    float outGainLinear = std::pow(10.0f, outGainDb_.load(std::memory_order_relaxed) / 20.0f);
    float warmthVal = analogWarmth_.load(std::memory_order_relaxed);

    float sr = static_cast<float>(sampleRate_);

    // Compressor Timing Ballistics:
    // speedVal = 1.0 -> Attack: 0.3ms, Release: 15ms (Heavy SP-303 Smash)
    // speedVal = 0.0 -> Attack: 45ms, Release: 650ms (Slow vintage opto pump)
    float attackMs = std::lerp(45.0f, 0.35f, std::pow(speedVal, 0.7f));
    float releaseMs = std::lerp(650.0f, 15.0f, std::pow(speedVal, 0.8f));

    float attackCoeff = std::exp(-1.0f / (attackMs * 0.001f * sr));
    float releaseCoeff = std::exp(-1.0f / (releaseMs * 0.001f * sr));

    // Dynamic Threshold & Ratio based on Comp parameter
    // Comp = 0.0 -> Thresh: 0dB, Ratio 1:1 (No comp)
    // Comp = 1.0 -> Thresh: -38dB, Ratio 25:1 / Brickwall Limiting Squash
    float thresholdDb = -compVal * 38.0f;
    float thresholdLin = std::pow(10.0f, thresholdDb / 20.0f);
    float ratio = 1.0f + compVal * 24.0f;
    float kneeWidthDb = 6.0f + (1.0f - compVal) * 8.0f;

    // Wow & Flutter LFO Rates
    float wowFreqL = 0.45f + 0.15f * std::sin(analogDriftPhase_ * 0.05f);
    float wowFreqR = 0.52f + 0.12f * std::cos(analogDriftPhase_ * 0.07f);
    float flutterFreq = 18.0f + 4.0f * std::sin(analogDriftPhase_ * 0.3f);

    float wowPhaseIncL = 2.0f * static_cast<float>(M_PI) * wowFreqL / sr;
    float wowPhaseIncR = 2.0f * static_cast<float>(M_PI) * wowFreqR / sr;
    float flutterPhaseInc = 2.0f * static_cast<float>(M_PI) * flutterFreq / sr;

    float maxWowDelaySamples = wowVal * 120.0f;       // ~2.5ms max pitch drift
    float maxFlutterDelaySamples = flutterVal * 18.0f; // ~0.37ms micro jitter
    float baseDelaySamples = 160.0f;                  // base lookahead/center tap

    // Downsampling & Bit-Crush step for Loss control
    float bitCrushSteps = 0.0f;
    float downsampleFactor = 1.0f;
    if (lossVal > 0.01f) {
        // Quantize bits from 16-bit down to 6-bit
        float bits = std::lerp(16.0f, 6.0f, lossVal);
        bitCrushSteps = std::pow(2.0f, bits - 1.0f);
        downsampleFactor = std::lerp(1.0f, 6.0f, lossVal * lossVal);
    }

    // Telemetry accumulators
    float peakInL = 0.0f, peakInR = 0.0f;
    float peakOutL = 0.0f, peakOutR = 0.0f;
    float sumSqIn = 0.0f, sumSqOut = 0.0f;
    float minGrDb = 0.0f;
    float maxScLevel = 0.0f;
    float latestWowL = 0.0f, latestWowR = 0.0f, latestFlutter = 0.0f;

    for (int i = 0; i < numFrames; ++i) {
        int idx = i * 2;
        float inL = buffer[idx];
        float inR = buffer[idx + 1];

        peakInL = std::max(peakInL, std::abs(inL));
        peakInR = std::max(peakInR, std::abs(inR));
        sumSqIn += inL * inL + inR * inR;

        // 1. INPUT FILTERING (Low Cut & High Cut)
        float filteredL = hpL_.process(inL);
        float filteredR = hpR_.process(inR);
        filteredL = lpL_.process(filteredL);
        filteredR = lpR_.process(filteredR);

        // 2. SIDECHAIN FILTERING FOR DETECTOR
        float scL = scHpfL_.process(filteredL);
        float scR = scHpfR_.process(filteredR);

        // Stereo Link blending for detector
        float detL = std::abs(scL);
        float detR = std::abs(scR);
        maxScLevel = std::max(maxScLevel, std::max(detL, detR));
        if (stereoLinkVal > 0.001f) {
            float maxDet = std::max(detL, detR);
            detL = std::lerp(detL, maxDet, stereoLinkVal);
            detR = std::lerp(detR, maxDet, stereoLinkVal);
        }

        // Envelope Detector Ballistics
        if (detL > envDetectorL_) {
            envDetectorL_ = attackCoeff * envDetectorL_ + (1.0f - attackCoeff) * detL;
        } else {
            envDetectorL_ = releaseCoeff * envDetectorL_ + (1.0f - releaseCoeff) * detL;
        }

        if (detR > envDetectorR_) {
            envDetectorR_ = attackCoeff * envDetectorR_ + (1.0f - attackCoeff) * detR;
        } else {
            envDetectorR_ = releaseCoeff * envDetectorR_ + (1.0f - releaseCoeff) * detR;
        }

        // Gain Computer (Soft-Knee logarithmic compression)
        auto calcGain = [&](float env) -> float {
            if (env < 1e-6f || compVal <= 0.001f) return 1.0f;
            float envDb = 20.0f * std::log10(std::max(env, 1e-6f));
            float overDb = envDb - thresholdDb;
            float grDb = 0.0f;

            if (overDb > (kneeWidthDb * 0.5f)) {
                grDb = overDb * (1.0f - 1.0f / ratio);
            } else if (overDb > -(kneeWidthDb * 0.5f)) {
                float x = overDb + kneeWidthDb * 0.5f;
                grDb = (1.0f - 1.0f / ratio) * (x * x) / (2.0f * kneeWidthDb);
            }

            return std::pow(10.0f, -grDb / 20.0f);
        };

        float targetGrL = calcGain(envDetectorL_);
        float targetGrR = calcGain(envDetectorR_);

        gainReductionL_ = targetGrL;
        gainReductionR_ = targetGrR;

        float currentGrDb = 20.0f * std::log10(std::min(gainReductionL_, gainReductionR_));
        minGrDb = std::min(minGrDb, currentGrDb);

        // Apply compression gain
        float compedL = filteredL * gainReductionL_;
        float compedR = filteredR * gainReductionR_;

        // 3. CRUNCH / ANALOG SATURATION
        float crunchedL = applySaturation(compedL, crunchVal);
        float crunchedR = applySaturation(compedR, crunchVal);

        // 4. WRITE TO DELAY BUFFER FOR WOW & FLUTTER MODULATION
        delayBufL_[delayWriteIdx_] = crunchedL;
        delayBufR_[delayWriteIdx_] = crunchedR;

        // Compute LFO offsets
        float wowModL = std::sin(wowPhaseL_) * (1.0f + 0.15f * std::sin(wowPhaseL_ * 0.33f));
        float wowModR = std::cos(wowPhaseR_) * (1.0f + 0.15f * std::cos(wowPhaseR_ * 0.28f));
        float flutterMod = std::sin(flutterPhase_) * (1.0f + 0.25f * ((noiseRngState_ & 0xFF) / 255.0f - 0.5f));

        float totalDelayL = baseDelaySamples + (wowModL * maxWowDelaySamples) + (flutterMod * maxFlutterDelaySamples);
        float totalDelayR = baseDelaySamples + (wowModR * maxWowDelaySamples) + (flutterMod * maxFlutterDelaySamples);

        latestWowL = wowModL * wowVal;
        latestWowR = wowModR * wowVal;
        latestFlutter = flutterMod * flutterVal;

        // Read fractional pitch modulated delay
        float wobbledL = (wowVal > 0.001f || flutterVal > 0.001f) 
                         ? readWobbleBuffer(delayBufL_, delayWriteIdx_, totalDelayL) 
                         : crunchedL;
        float wobbledR = (wowVal > 0.001f || flutterVal > 0.001f) 
                         ? readWobbleBuffer(delayBufR_, delayWriteIdx_, totalDelayR) 
                         : crunchedR;

        delayWriteIdx_ = (delayWriteIdx_ + 1) % WOBBLE_BUFFER_SIZE;

        // Advance phasers
        wowPhaseL_ += wowPhaseIncL;
        if (wowPhaseL_ >= 2.0f * static_cast<float>(M_PI)) wowPhaseL_ -= 2.0f * static_cast<float>(M_PI);

        wowPhaseR_ += wowPhaseIncR;
        if (wowPhaseR_ >= 2.0f * static_cast<float>(M_PI)) wowPhaseR_ -= 2.0f * static_cast<float>(M_PI);

        flutterPhase_ += flutterPhaseInc;
        if (flutterPhase_ >= 2.0f * static_cast<float>(M_PI)) flutterPhase_ -= 2.0f * static_cast<float>(M_PI);

        analogDriftPhase_ += 0.0002f;
        if (analogDriftPhase_ >= 1000.0f) analogDriftPhase_ = 0.0f;

        // 5. LOSS / BIT-CRUSH / SAMPLER DOWNSAMPLING
        float degradedL = wobbledL;
        float degradedR = wobbledR;

        if (lossVal > 0.01f) {
            lossPhaseAccum_ += 1.0f;
            if (lossPhaseAccum_ >= downsampleFactor) {
                lossPhaseAccum_ -= downsampleFactor;
                
                // Bit reduction (Quantization)
                if (bitCrushSteps > 1.0f) {
                    lossHoldSampleL_ = std::round(wobbledL * bitCrushSteps) / bitCrushSteps;
                    lossHoldSampleR_ = std::round(wobbledR * bitCrushSteps) / bitCrushSteps;
                } else {
                    lossHoldSampleL_ = wobbledL;
                    lossHoldSampleR_ = wobbledR;
                }
            }
            degradedL = lossHoldSampleL_;
            degradedR = lossHoldSampleR_;
        }

        // 6. ANALOG NOISE & VINYL SIM DUCKING
        if (noiseVal > 0.001f) {
            // Pseudo-random white / pink noise
            noiseRngState_ = noiseRngState_ * 1664525u + 1013904223u;
            float rawNoise = static_cast<float>(static_cast<int32_t>(noiseRngState_)) * (1.0f / 2147483648.0f);

            // Audio signal envelope for noise ducking
            float signalLevel = std::max(std::abs(degradedL), std::abs(degradedR));
            noiseDuckingEnv_ = 0.999f * noiseDuckingEnv_ + 0.001f * signalLevel;

            // Ducking attenuation: noise reduces when signal is playing
            float duckGain = 1.0f / (1.0f + noiseDuckVal * noiseDuckingEnv_ * 18.0f);

            float noiseSample = 0.0f;
            if (noiseModeVal == NOISE_CASSETTE) {
                // Warm cassette hiss (high-shelf filtered)
                noiseSample = rawNoise * 0.025f * noiseVal * duckGain;
            } else if (noiseModeVal == NOISE_VINYL) {
                // Vinyl surface rumble + occasional pops/clicks
                vinylCrackleTimer_ += 1.0f;
                float crackle = 0.0f;
                if (vinylCrackleTimer_ > 12000.0f && (noiseRngState_ & 0x3FF) == 0) {
                    crackle = ((noiseRngState_ & 0x7F) / 127.0f - 0.5f) * 0.15f * noiseVal;
                    vinylCrackleTimer_ = 0.0f;
                }
                noiseSample = (rawNoise * 0.015f + crackle) * noiseVal * duckGain;
            } else {
                // Digital dither grit
                noiseSample = rawNoise * 0.008f * noiseVal * duckGain;
            }

            degradedL += noiseSample;
            degradedR += noiseSample;
        }

        // 7. DRY/WET MIX & OUTPUT MAKEUP GAIN
        float processedL = std::lerp(inL, degradedL, mixVal) * outGainLinear;
        float processedR = std::lerp(inR, degradedR, mixVal) * outGainLinear;

        // Ceiling soft limiter to prevent clipping
        float satLimiterL = std::tanh(processedL);
        float satLimiterR = std::tanh(processedR);

        buffer[idx] = satLimiterL;
        buffer[idx + 1] = satLimiterR;

        peakOutL = std::max(peakOutL, std::abs(satLimiterL));
        peakOutR = std::max(peakOutR, std::abs(satLimiterR));
        sumSqOut += satLimiterL * satLimiterL + satLimiterR * satLimiterR;
    }

    // Telemetry updates (atomic, relaxed memory order for UI visualizer thread)
    liveGainReductionDb_.store(minGrDb, std::memory_order_relaxed);
    liveInputPeakL_.store(peakInL, std::memory_order_relaxed);
    liveInputPeakR_.store(peakInR, std::memory_order_relaxed);
    liveOutputPeakL_.store(peakOutL, std::memory_order_relaxed);
    liveOutputPeakR_.store(peakOutR, std::memory_order_relaxed);
    liveInputRms_.store(std::sqrt(sumSqIn / (numFrames * 2.0f)), std::memory_order_relaxed);
    liveOutputRms_.store(std::sqrt(sumSqOut / (numFrames * 2.0f)), std::memory_order_relaxed);
    liveWowOffsetL_.store(latestWowL, std::memory_order_relaxed);
    liveWowOffsetR_.store(latestWowR, std::memory_order_relaxed);
    liveFlutterOffset_.store(latestFlutter, std::memory_order_relaxed);
    liveCrunchHarmonics_.store(crunchVal * (1.0f + 0.5f * compVal), std::memory_order_relaxed);
    liveNoiseFloor_.store(noiseVal * (1.0f - noiseDuckVal * 0.6f), std::memory_order_relaxed);

    float scDb = (maxScLevel < 1e-6f) ? -96.0f : 20.0f * std::log10(maxScLevel);
    liveSidechainLevelDb_.store(scDb, std::memory_order_relaxed);
    float scIntensity = std::clamp((scDb - thresholdDb) / 20.0f, 0.0f, 1.0f);
    liveSidechainIntensity_.store(scIntensity, std::memory_order_relaxed);

    liveIsLimiting_.store(peakOutL > 0.98f || peakOutR > 0.98f, std::memory_order_relaxed);
}

void VulfCompressorModule::getTelemetry(TelemetryData& outData) const {
    outData.gainReductionDb = liveGainReductionDb_.load(std::memory_order_relaxed);
    outData.inputPeakL = liveInputPeakL_.load(std::memory_order_relaxed);
    outData.inputPeakR = liveInputPeakR_.load(std::memory_order_relaxed);
    outData.outputPeakL = liveOutputPeakL_.load(std::memory_order_relaxed);
    outData.outputPeakR = liveOutputPeakR_.load(std::memory_order_relaxed);
    outData.inputRms = liveInputRms_.load(std::memory_order_relaxed);
    outData.outputRms = liveOutputRms_.load(std::memory_order_relaxed);
    outData.wowOffsetL = liveWowOffsetL_.load(std::memory_order_relaxed);
    outData.wowOffsetR = liveWowOffsetR_.load(std::memory_order_relaxed);
    outData.flutterOffset = liveFlutterOffset_.load(std::memory_order_relaxed);
    outData.crunchHarmonics = liveCrunchHarmonics_.load(std::memory_order_relaxed);
    outData.noiseFloor = liveNoiseFloor_.load(std::memory_order_relaxed);
    outData.sidechainLevelDb = liveSidechainLevelDb_.load(std::memory_order_relaxed);
    outData.sidechainTriggerIntensity = liveSidechainIntensity_.load(std::memory_order_relaxed);
    outData.isLimiting = liveIsLimiting_.load(std::memory_order_relaxed);
}

void VulfCompressorModule::getTransferCurve(float* outCurve, int numPoints) const {
    if (!outCurve || numPoints <= 0) return;

    float compVal = comp_.load(std::memory_order_relaxed);
    float crunchVal = crunch_.load(std::memory_order_relaxed);
    float thresholdDb = -compVal * 38.0f;
    float ratio = 1.0f + compVal * 24.0f;
    float kneeWidthDb = 6.0f + (1.0f - compVal) * 8.0f;

    for (int i = 0; i < numPoints; ++i) {
        float inDb = -60.0f + (static_cast<float>(i) / static_cast<float>(numPoints - 1)) * 66.0f; // -60dB to +6dB
        float overDb = inDb - thresholdDb;
        float grDb = 0.0f;

        if (overDb > (kneeWidthDb * 0.5f)) {
            grDb = overDb * (1.0f - 1.0f / ratio);
        } else if (overDb > -(kneeWidthDb * 0.5f)) {
            float x = overDb + kneeWidthDb * 0.5f;
            grDb = (1.0f - 1.0f / ratio) * (x * x) / (2.0f * kneeWidthDb);
        }

        float outDb = inDb - grDb;
        // crunch saturation curve compression at high levels
        if (crunchVal > 0.01f && outDb > -6.0f) {
            float excess = outDb - (-6.0f);
            outDb = -6.0f + excess / (1.0f + crunchVal * 0.8f);
        }

        outCurve[i] = outDb;
    }
}
