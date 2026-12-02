#include "PrismaticDyn.h"
#include <android/log.h>
#include <cmath>
#include <algorithm>

#define TAG "PrismaticDyn"
const float PI = 3.14159265358979323846f;
const float TWO_PI = 6.28318530717958647692f;
const float SQRT2 = 1.4142135623730950488f;
const float EPSILON = 1e-9f;

// Calculate 2nd-order Butterworth biquad coefficients for Linkwitz-Riley cascading
void LinkwitzRiley4::calculate(float cutoffHz, float sampleRate, bool lowPass) {
    if (sampleRate <= 0.0f) sampleRate = 48000.0f;
    float normCutoff = std::clamp(cutoffHz, 10.0f, sampleRate * 0.48f);
    float omega = PI * normCutoff / sampleRate;
    float theta = std::tan(omega);
    float theta2 = theta * theta;

    // 2nd-order Butterworth coefficients with Q = 1/sqrt(2) = 0.7071
    float d = theta2 + SQRT2 * theta + 1.0f;

    BiquadLR bq;
    if (lowPass) {
        bq.b0 = theta2 / d;
        bq.b1 = 2.0f * bq.b0;
        bq.b2 = bq.b0;
    } else {
        bq.b0 = 1.0f / d;
        bq.b1 = -2.0f * bq.b0;
        bq.b2 = bq.b0;
    }
    bq.a1 = 2.0f * (theta2 - 1.0f) / d;
    bq.a2 = (theta2 - SQRT2 * theta + 1.0f) / d;

    // For LR4, cascade two identical 2nd-order Butterworth sections
    bq.z1L = bq.z2L = bq.z1R = bq.z2R = 0.0f;
    biquad1_ = bq;
    biquad2_ = bq;
}

void LinkwitzRiley4::reset() {
    biquad1_.reset();
    biquad2_.reset();
}

PrismaticDyn::PrismaticDyn() {
    setupBuffers();
}

void PrismaticDyn::setupBuffers() {
    currentFftSize_ = std::clamp(fftSize_.load(std::memory_order_relaxed), 2048, MAX_FFT_SIZE);
    currentHopSize_ = currentFftSize_ / 4;
    int halfFft = currentFftSize_ / 2;

    inputFifoL_.assign(currentFftSize_, 0.0f);
    inputFifoR_.assign(currentFftSize_, 0.0f);
    outFifoL_.assign(currentFftSize_, 0.0f);
    outFifoR_.assign(currentFftSize_, 0.0f);
    outRingPos_ = 0;
    hopBufL_.assign(currentHopSize_, 0.0f);
    hopBufR_.assign(currentHopSize_, 0.0f);
    hopPos_ = 0;

    lookaheadBufL_.assign(LOOKAHEAD_SAMPLES, 0.0f);
    lookaheadBufR_.assign(LOOKAHEAD_SAMPLES, 0.0f);
    lookaheadWriteIdx_ = 0;
    limiterGainSmoothed_ = 1.0f;

    // Periodic Hann Window
    window_.resize(currentFftSize_);
    for (int i = 0; i < currentFftSize_; ++i) {
        window_[i] = 0.5f * (1.0f - std::cos(TWO_PI * i / currentFftSize_));
    }

    freqDomainL_.resize(currentFftSize_);
    freqDomainR_.resize(currentFftSize_);

    targetProfile_.assign(halfFft, 0.05f);
    smoothedGain_.assign(halfFft, 1.0f);
    currentMags_.assign(halfFft, 0.0f);
    gainCurves_.assign(halfFft, 0.0f);
    currentMagDisplay_.assign(halfFft, 0.0f);
    targetMagDisplay_.assign(halfFft, 0.05f);
    gainCurveDisplay_.assign(halfFft, 0.0f);

    for (int b = 0; b < NUM_BANDS; ++b) {
        bandGR_[b].store(0.0f, std::memory_order_relaxed);
    }

    // Default band parameters:
    bandParams_[0] = { 0.04f, 2.5f, 20.0f, 120.0f, 1.0f, 0.90f, 0.0f, 0.707f, true };
    bandParams_[1] = { 0.05f, 2.0f, 10.0f, 80.0f, 1.0f, 0.95f, 0.0f, 0.707f, true };
    bandParams_[2] = { 0.03f, 2.2f, 5.0f, 60.0f, 1.0f, 0.92f, 0.0f, 0.707f, true };
    for (int b = 0; b < NUM_BANDS; ++b) {
        cachedBandParams_[b] = bandParams_[b];
    }

    // 8x Oversampling buffers (pre-allocated up to 4096 frames * 8x * stereo)
    upsampledBuffer_.assign(4096 * 8 * 2, 0.0f);
    oversampleHistoryL_.assign(16, 0.0f);
    oversampleHistoryR_.assign(16, 0.0f);
    decimateHistoryL_.assign(32, 0.0f);
    decimateHistoryR_.assign(32, 0.0f);

    updateCrossoverFilters();
}

void PrismaticDyn::updateCrossoverFilters() {
    float effectiveSr = sampleRate_ > 0 ? static_cast<float>(sampleRate_) : 48000.0f;
    if (oversampleFactor_.load(std::memory_order_relaxed) == 8) {
        effectiveSr *= 8.0f;
    }
    float lowMid = lowMidHz_.load(std::memory_order_relaxed);
    float midHigh = midHighHz_.load(std::memory_order_relaxed);

    lrLowPass1_.calculate(lowMid, effectiveSr, true);
    lrHighPass1_.calculate(lowMid, effectiveSr, false);
    lrLowPass2_.calculate(midHigh, effectiveSr, true);
    lrHighPass2_.calculate(midHigh, effectiveSr, false);
}

void PrismaticDyn::setSampleRate(int sampleRate) {
    if (sampleRate > 0 && sampleRate != sampleRate_) {
        sampleRate_ = sampleRate;
        reset();
        updateCrossoverFilters();
    }
}

void PrismaticDyn::reset() {
    std::fill(inputFifoL_.begin(), inputFifoL_.end(), 0.0f);
    std::fill(inputFifoR_.begin(), inputFifoR_.end(), 0.0f);
    std::fill(outFifoL_.begin(), outFifoL_.end(), 0.0f);
    std::fill(outFifoR_.begin(), outFifoR_.end(), 0.0f);
    outRingPos_ = 0;
    std::fill(hopBufL_.begin(), hopBufL_.end(), 0.0f);
    std::fill(hopBufR_.begin(), hopBufR_.end(), 0.0f);
    hopPos_ = 0;

    std::fill(lookaheadBufL_.begin(), lookaheadBufL_.end(), 0.0f);
    std::fill(lookaheadBufR_.begin(), lookaheadBufR_.end(), 0.0f);
    lookaheadWriteIdx_ = 0;
    limiterGainSmoothed_ = 1.0f;

    std::fill(smoothedGain_.begin(), smoothedGain_.end(), 1.0f);
    for (int b = 0; b < NUM_BANDS; ++b) {
        bandGR_[b].store(0.0f, std::memory_order_relaxed);
    }

    lrLowPass1_.reset();
    lrHighPass1_.reset();
    lrLowPass2_.reset();
    lrHighPass2_.reset();

    std::fill(oversampleHistoryL_.begin(), oversampleHistoryL_.end(), 0.0f);
    std::fill(oversampleHistoryR_.begin(), oversampleHistoryR_.end(), 0.0f);
    std::fill(decimateHistoryL_.begin(), decimateHistoryL_.end(), 0.0f);
    std::fill(decimateHistoryR_.begin(), decimateHistoryR_.end(), 0.0f);
}

void PrismaticDyn::setBypass(bool bypass) {
    bypass_.store(bypass, std::memory_order_relaxed);
}

void PrismaticDyn::setCrossovers(float lowMidHz, float midHighHz) {
    lowMidHz_.store(std::clamp(lowMidHz, 20.0f, 1500.0f), std::memory_order_relaxed);
    midHighHz_.store(std::clamp(midHighHz, 500.0f, 18000.0f), std::memory_order_relaxed);
    updateCrossoverFilters();
}

void PrismaticDyn::setBandParams(int bandIdx, float thresh, float ratio, float attackMs, float releaseMs, float expandRatio, float limitThresh) {
    if (bandIdx < 0 || bandIdx >= NUM_BANDS) return;
    std::lock_guard<std::mutex> lock(paramsMutex_);
    bandParams_[bandIdx].thresh = std::max(0.001f, thresh);
    bandParams_[bandIdx].ratio = std::max(1.0f, ratio);
    bandParams_[bandIdx].attack_ms = std::max(0.1f, attackMs);
    bandParams_[bandIdx].release_ms = std::max(5.0f, releaseMs);
    bandParams_[bandIdx].expand_ratio = std::max(0.2f, expandRatio);
    bandParams_[bandIdx].limit_thresh = std::clamp(limitThresh, 0.05f, 2.0f);
}

PrismaticDynParams PrismaticDyn::getBandParams(int bandIdx) const {
    if (bandIdx < 0 || bandIdx >= NUM_BANDS) return PrismaticDynParams{};
    std::lock_guard<std::mutex> lock(paramsMutex_);
    return bandParams_[bandIdx];
}

void PrismaticDyn::setMix(float mix) {
    mix_.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed);
}

void PrismaticDyn::setOutputGainDb(float gainDb) {
    outputGainDb_.store(std::clamp(gainDb, -24.0f, 24.0f), std::memory_order_relaxed);
}

void PrismaticDyn::setGlobalV3Params(
    float thresholdDb,
    float ratio,
    float attackMs,
    float releaseMs,
    float kneeDb,
    float dryWet,
    float limiterDb,
    bool limiterOn,
    float outGainDb,
    float lfTiming,
    float hfTiming,
    int mode,
    int sidechainMode
) {
    globalThresholdDb_.store(std::clamp(thresholdDb, -72.0f, 0.0f), std::memory_order_relaxed);
    globalRatio_.store(std::clamp(ratio, 1.0f, 20.0f), std::memory_order_relaxed);
    globalAttackMs_.store(std::clamp(attackMs, 0.1f, 100.0f), std::memory_order_relaxed);
    globalReleaseMs_.store(std::clamp(releaseMs, 10.0f, 10000.0f), std::memory_order_relaxed);
    globalKneeDb_.store(std::clamp(kneeDb, 0.0f, 24.0f), std::memory_order_relaxed);
    mix_.store(std::clamp(dryWet, 0.0f, 1.0f), std::memory_order_relaxed);
    limiterThresholdDb_.store(std::clamp(limiterDb, -24.0f, 0.0f), std::memory_order_relaxed);
    limiterOn_.store(limiterOn, std::memory_order_relaxed);
    outputGainDb_.store(std::clamp(outGainDb, -24.0f, 24.0f), std::memory_order_relaxed);
    lfTiming_.store(std::clamp(lfTiming, -100.0f, 100.0f), std::memory_order_relaxed);
    hfTiming_.store(std::clamp(hfTiming, -100.0f, 100.0f), std::memory_order_relaxed);
    mode_.store(std::clamp(mode, 0, 2), std::memory_order_relaxed);
    sidechainMode_.store(std::clamp(sidechainMode, 0, 1), std::memory_order_relaxed);
}

void PrismaticDyn::setBandFilter(int bandIdx, float freqHz, float threshOffsetDb, float qFactor, bool active) {
    if (bandIdx < 0 || bandIdx >= NUM_BANDS) return;
    std::lock_guard<std::mutex> lock(paramsMutex_);
    bandParams_[bandIdx].thresh_offset_db = std::clamp(threshOffsetDb, -12.0f, 12.0f);
    bandParams_[bandIdx].q_factor = std::clamp(qFactor, 0.1f, 10.0f);
    bandParams_[bandIdx].active = active;

    if (bandIdx == 0 && freqHz > 0.0f) {
        lowMidHz_.store(std::clamp(freqHz, 20.0f, 1000.0f), std::memory_order_relaxed);
        updateCrossoverFilters();
    } else if (bandIdx == 1 && freqHz > 0.0f) {
        midHighHz_.store(std::clamp(freqHz, 500.0f, 10000.0f), std::memory_order_relaxed);
        updateCrossoverFilters();
    }
}

void PrismaticDyn::setZeroLatency(bool zeroLatency) {
    zeroLatency_.store(zeroLatency, std::memory_order_relaxed);
}

void PrismaticDyn::setFFTResolution(int windowSize) {
    int safeSize = 2048;
    if (windowSize >= 16384) safeSize = 16384;
    else if (windowSize >= 8192) safeSize = 8192;
    else if (windowSize >= 4096) safeSize = 4096;
    else safeSize = 2048;

    if (safeSize != fftSize_.load(std::memory_order_relaxed)) {
        fftSize_.store(safeSize, std::memory_order_relaxed);
        std::lock_guard<std::mutex> lock(displayMutex_);
        setupBuffers();
    }
}

void PrismaticDyn::setOversampleFactor(int factor) {
    int f = (factor >= 8) ? 8 : 1;
    if (f != oversampleFactor_.load(std::memory_order_relaxed)) {
        oversampleFactor_.store(f, std::memory_order_relaxed);
        reset();
        updateCrossoverFilters();
    }
}

void PrismaticDyn::triggerCaptureTarget() {
    captureRequested_.store(true, std::memory_order_relaxed);
    captureFramesLeft_ = (sampleRate_ > 0 ? sampleRate_ : 48000) / currentHopSize_;
    targetLoaded_.store(true, std::memory_order_relaxed);
}

void PrismaticDyn::setContinuousCapture(bool active) {
    continuousCapturing_.store(active, std::memory_order_relaxed);
    if (!active) {
        captureRequested_.store(false, std::memory_order_relaxed);
        targetLoaded_.store(true, std::memory_order_relaxed);
    }
}

void PrismaticDyn::setAutoMatch(bool enabled) {
    autoMatch_.store(enabled, std::memory_order_relaxed);
}

void PrismaticDyn::resetTargetProfile() {
    std::lock_guard<std::mutex> lock(displayMutex_);
    std::fill(targetProfile_.begin(), targetProfile_.end(), 0.05f);
    std::fill(targetMagDisplay_.begin(), targetMagDisplay_.end(), 0.05f);
    targetLoaded_.store(false, std::memory_order_relaxed);
    continuousCapturing_.store(false, std::memory_order_relaxed);
}

void PrismaticDyn::setTargetProfileDirect(const float* bins, int numBins) {
    if (!bins || numBins <= 0) return;
    std::lock_guard<std::mutex> lock(displayMutex_);
    int halfFft = currentFftSize_ / 2;
    const float minF = 20.0f;
    const float maxF = sampleRate_ > 0 ? (sampleRate_ * 0.5f) : 24000.0f;
    const float logMin = std::log10(minF);
    const float logMax = std::log10(maxF);

    for (int i = 0; i < halfFft; ++i) {
        float freq = std::max(minF, (static_cast<float>(i) / static_cast<float>(halfFft)) * maxF);
        float normLog = (std::log10(freq) - logMin) / (logMax - logMin);
        float srcPos = std::clamp(normLog, 0.0f, 1.0f) * static_cast<float>(numBins - 1);

        int idx0 = std::clamp(static_cast<int>(srcPos), 0, numBins - 1);
        int idx1 = std::clamp(idx0 + 1, 0, numBins - 1);
        float frac = srcPos - static_cast<float>(idx0);
        float val = bins[idx0] * (1.0f - frac) + bins[idx1] * frac;
        val = std::clamp(val, 0.001f, 1.5f);

        targetProfile_[i] = val;
        targetMagDisplay_[i] = val;
    }
    targetLoaded_.store(true, std::memory_order_relaxed);
}

int PrismaticDyn::getBandIndex(int bin, float binFreq) const {
    float freq = bin * binFreq;
    if (freq < lowMidHz_.load(std::memory_order_relaxed)) {
        return 0; // Low
    } else if (freq < midHighHz_.load(std::memory_order_relaxed)) {
        return 1; // Mid
    } else {
        return 2; // High
    }
}

float PrismaticDyn::computeGain(float current_mag, float target_mag, const PrismaticDynParams& p, int bin, int band_idx, float alphaAttack, float alphaRelease) {
    if (!p.active) {
        return 1.0f;
    }

    int currentMode = mode_.load(std::memory_order_relaxed);
    if (currentMode == 2) {
        // Freeze mode: hold existing gain curve without adaptation
        return (bin >= 0 && bin < static_cast<int>(smoothedGain_.size())) ? smoothedGain_[bin] : 1.0f;
    }

    float gThreshDb = globalThresholdDb_.load(std::memory_order_relaxed);
    float gRatio = globalRatio_.load(std::memory_order_relaxed);
    float gKneeDb = globalKneeDb_.load(std::memory_order_relaxed);

    float curDb = 20.0f * std::log10(std::max(current_mag, EPSILON));
    float tgtDb = 20.0f * std::log10(std::max(target_mag, EPSILON));

    // True DSM V3 differential: energy relative to target curve + threshold
    float effThreshDb = tgtDb + gThreshDb + p.thresh_offset_db;
    float deltaDb = curDb - effThreshDb;

    float gainDb = 0.0f;
    float halfKnee = std::max(0.001f, gKneeDb * 0.5f);

    if (currentMode == 0) {
        // Mode 0: COMPRESS (Exact VST Soft-Knee Characteristic)
        if (deltaDb <= -halfKnee) {
            gainDb = 0.0f;
        } else if (deltaDb < halfKnee) {
            float x = deltaDb + halfKnee;
            gainDb = -((1.0f - 1.0f / gRatio) * (x * x) / (2.0f * gKneeDb));
        } else {
            gainDb = -(deltaDb * (1.0f - 1.0f / gRatio));
        }
    } else if (currentMode == 1) {
        // Mode 1: EXPAND (Upward / Downward expansion around target profile)
        if (deltaDb > 0.0f) {
            gainDb = deltaDb * std::min(gRatio - 1.0f, 4.0f) * 0.4f;
        } else {
            gainDb = deltaDb * (1.0f - 1.0f / gRatio) * 0.5f;
        }
        gainDb = std::clamp(gainDb, -24.0f, 18.0f);
    }

    float targetGain = std::pow(10.0f, gainDb / 20.0f);
    targetGain = std::clamp(targetGain, 0.005f, 8.0f);

    float prevGain = (bin >= 0 && bin < static_cast<int>(smoothedGain_.size())) ? smoothedGain_[bin] : 1.0f;
    float alpha = (targetGain < prevGain) ? alphaAttack : alphaRelease;
    float finalGain = prevGain + alpha * (targetGain - prevGain);
    if (bin >= 0 && bin < static_cast<int>(smoothedGain_.size())) {
        smoothedGain_[bin] = finalGain;
    }

    return finalGain;
}

// 8x Polyphase Linear-Phase Upsampling
void PrismaticDyn::upsample8x(const float* inBuf, float* outBuf, int numFrames) {
    for (int i = 0; i < numFrames; ++i) {
        float inL = inBuf[i * 2];
        float inR = inBuf[i * 2 + 1];

        float prevL = oversampleHistoryL_[0];
        float prevR = oversampleHistoryR_[0];

        // 8x Linear Interpolation (zero-delay polyphase approximation)
        for (int step = 0; step < 8; ++step) {
            float frac = static_cast<float>(step) / 8.0f;
            outBuf[(i * 8 + step) * 2]     = prevL + frac * (inL - prevL);
            outBuf[(i * 8 + step) * 2 + 1] = prevR + frac * (inR - prevR);
        }

        oversampleHistoryL_[0] = inL;
        oversampleHistoryR_[0] = inR;
    }
}

// 8x Anti-Aliasing Box/Moving-Average Decimation
void PrismaticDyn::downsample8x(const float* inBuf, float* outBuf, int numFrames) {
    for (int i = 0; i < numFrames; ++i) {
        float sumL = 0.0f;
        float sumR = 0.0f;
        for (int step = 0; step < 8; ++step) {
            sumL += inBuf[(i * 8 + step) * 2];
            sumR += inBuf[(i * 8 + step) * 2 + 1];
        }
        outBuf[i * 2]     = sumL * (1.0f / 8.0f);
        outBuf[i * 2 + 1] = sumR * (1.0f / 8.0f);
    }
}

void PrismaticDyn::process(float* buffer, int numFrames) {
    if (bypass_.load(std::memory_order_relaxed) || !buffer || numFrames <= 0) {
        return;
    }

    const int oversample = oversampleFactor_.load(std::memory_order_relaxed);

    if (oversample == 8) {
        // Allocate/resize temporary 8x buffer if needed
        int upFrames = numFrames * 8;
        if (static_cast<int>(upsampledBuffer_.size()) < upFrames * 2) {
            upsampledBuffer_.resize(upFrames * 2);
        }

        upsample8x(buffer, upsampledBuffer_.data(), numFrames);

        // Process at 8x oversampled rate
        const float mix = mix_.load(std::memory_order_relaxed);
        const float outGain = std::pow(10.0f, outputGainDb_.load(std::memory_order_relaxed) / 20.0f);
        const bool limiterActive = limiterOn_.load(std::memory_order_relaxed);
        const float limiterCeilingLinear = std::pow(10.0f, limiterThresholdDb_.load(std::memory_order_relaxed) / 20.0f);

        for (int f = 0; f < upFrames; ++f) {
            float inL = upsampledBuffer_[f * 2];
            float inR = upsampledBuffer_[f * 2 + 1];

            // Pop from overlap-add output circular FIFO (synchronized on subsampled 1x rate)
            float specWetL = outFifoL_[outRingPos_];
            float specWetR = outFifoR_[outRingPos_];

            // Push to hop buffer for FFT analysis & telemetry (subsampled by 8 to maintain hop timing)
            if ((f % 8) == 0) {
                hopBufL_[hopPos_] = inL;
                hopBufR_[hopPos_] = inR;
                hopPos_++;

                outFifoL_[outRingPos_] = 0.0f;
                outFifoR_[outRingPos_] = 0.0f;
                outRingPos_ = (outRingPos_ + 1) % currentFftSize_;

                if (hopPos_ >= currentHopSize_) {
                    std::copy(inputFifoL_.begin() + currentHopSize_, inputFifoL_.end(), inputFifoL_.begin());
                    std::copy(inputFifoR_.begin() + currentHopSize_, inputFifoR_.end(), inputFifoR_.begin());
                    std::copy(hopBufL_.begin(), hopBufL_.end(), inputFifoL_.end() - currentHopSize_);
                    std::copy(hopBufR_.begin(), hopBufR_.end(), inputFifoR_.end() - currentHopSize_);

                    processHopBlock();
                    hopPos_ = 0;
                }
            }

            float dryWetL = (inL * (1.0f - mix) + specWetL * mix) * outGain;
            float dryWetR = (inR * (1.0f - mix) + specWetR * mix) * outGain;

            // Peak Guard Limiter at 8x rate
            if (limiterActive) {
                float peak = std::max(std::abs(dryWetL), std::abs(dryWetR));
                float targetGain = 1.0f;
                if (peak > limiterCeilingLinear && peak > EPSILON) {
                    targetGain = limiterCeilingLinear / peak;
                }
                float limAlpha = (targetGain < limiterGainSmoothed_) ? 0.95f : 0.002f;
                limiterGainSmoothed_ += limAlpha * (targetGain - limiterGainSmoothed_);
                dryWetL *= limiterGainSmoothed_;
                dryWetR *= limiterGainSmoothed_;
            }

            upsampledBuffer_[f * 2]     = dryWetL;
            upsampledBuffer_[f * 2 + 1] = dryWetR;
        }

        // Decimate 8x back to original buffer
        downsample8x(upsampledBuffer_.data(), buffer, numFrames);
        return;
    }

    // 1x Processing Mode
    const float mix = mix_.load(std::memory_order_relaxed);
    const float outGain = std::pow(10.0f, outputGainDb_.load(std::memory_order_relaxed) / 20.0f);
    const bool limiterActive = limiterOn_.load(std::memory_order_relaxed);
    const float limiterCeilingLinear = std::pow(10.0f, limiterThresholdDb_.load(std::memory_order_relaxed) / 20.0f);
    const bool zeroLatency = zeroLatency_.load(std::memory_order_relaxed);

    float maxIn = 0.0f;
    float maxOut = 0.0f;

    for (int frame = 0; frame < numFrames; ++frame) {
        float inL = buffer[frame * 2];
        float inR = buffer[frame * 2 + 1];

        float absL = std::abs(inL);
        float absR = std::abs(inR);
        if (absL > maxIn) maxIn = absL;
        if (absR > maxIn) maxIn = absR;

        // Push to input hop buffer
        hopBufL_[hopPos_] = inL;
        hopBufR_[hopPos_] = inR;
        hopPos_++;

        // Pop from output overlap-add circular FIFO in O(1)
        float wetL = outFifoL_[outRingPos_];
        float wetR = outFifoR_[outRingPos_];
        outFifoL_[outRingPos_] = 0.0f;
        outFifoR_[outRingPos_] = 0.0f;
        outRingPos_ = (outRingPos_ + 1) % currentFftSize_;

        // When hop buffer is full, trigger FFT processing block
        if (hopPos_ >= currentHopSize_) {
            std::copy(inputFifoL_.begin() + currentHopSize_, inputFifoL_.end(), inputFifoL_.begin());
            std::copy(inputFifoR_.begin() + currentHopSize_, inputFifoR_.end(), inputFifoR_.begin());
            std::copy(hopBufL_.begin(), hopBufL_.end(), inputFifoL_.end() - currentHopSize_);
            std::copy(hopBufR_.begin(), hopBufR_.end(), inputFifoR_.end() - currentHopSize_);

            processHopBlock();
            hopPos_ = 0;
        }

        // Apply Wet/Dry Mix and Output Gain
        float dryWetL = (inL * (1.0f - mix) + wetL * mix) * outGain;
        float dryWetR = (inR * (1.0f - mix) + wetR * mix) * outGain;

        float finalL = dryWetL;
        float finalR = dryWetR;

        if (limiterActive) {
            if (zeroLatency) {
                float peak = std::max(std::abs(dryWetL), std::abs(dryWetR));
                float targetGain = 1.0f;
                if (peak > limiterCeilingLinear && peak > EPSILON) {
                    targetGain = limiterCeilingLinear / peak;
                }
                float limAlpha = (targetGain < limiterGainSmoothed_) ? 0.95f : 0.005f;
                limiterGainSmoothed_ += limAlpha * (targetGain - limiterGainSmoothed_);
                finalL = dryWetL * limiterGainSmoothed_;
                finalR = dryWetR * limiterGainSmoothed_;
            } else {
                lookaheadBufL_[lookaheadWriteIdx_] = dryWetL;
                lookaheadBufR_[lookaheadWriteIdx_] = dryWetR;

                int readIdx = (lookaheadWriteIdx_ + 1) % LOOKAHEAD_SAMPLES;
                float delayedL = lookaheadBufL_[readIdx];
                float delayedR = lookaheadBufR_[readIdx];

                float futurePeak = std::max(std::abs(dryWetL), std::abs(dryWetR));
                float targetGain = 1.0f;
                if (futurePeak > limiterCeilingLinear && futurePeak > EPSILON) {
                    targetGain = limiterCeilingLinear / futurePeak;
                }
                float limAlpha = (targetGain < limiterGainSmoothed_) ? 0.85f : 0.004f;
                limiterGainSmoothed_ += limAlpha * (targetGain - limiterGainSmoothed_);

                finalL = delayedL * limiterGainSmoothed_;
                finalR = delayedR * limiterGainSmoothed_;

                lookaheadWriteIdx_ = readIdx;
            }
        }

        buffer[frame * 2] = finalL;
        buffer[frame * 2 + 1] = finalR;

        float outAbsL = std::abs(finalL);
        float outAbsR = std::abs(finalR);
        if (outAbsL > maxOut) maxOut = outAbsL;
        if (outAbsR > maxOut) maxOut = outAbsR;
    }

    peakIn_.store(maxIn, std::memory_order_relaxed);
    peakOut_.store(maxOut, std::memory_order_relaxed);
}

void PrismaticDyn::processHopBlock() {
    int fftSize = currentFftSize_;
    int halfFft = fftSize / 2;

    for (int i = 0; i < fftSize; ++i) {
        freqDomainL_[i] = std::complex<float>(inputFifoL_[i] * window_[i], 0.0f);
        freqDomainR_[i] = std::complex<float>(inputFifoR_[i] * window_[i], 0.0f);
    }

    executeFFT(freqDomainL_, false);
    executeFFT(freqDomainR_, false);

    const float nyquist = sampleRate_ > 0 ? (sampleRate_ * 0.5f) : 24000.0f;
    const float binFreq = nyquist / static_cast<float>(halfFft);
    const float hopTimeSec = static_cast<float>(currentHopSize_) / static_cast<float>(sampleRate_ > 0 ? sampleRate_ : 48000);

    PrismaticDynParams params[NUM_BANDS];
    {
        std::unique_lock<std::mutex> lock(paramsMutex_, std::try_to_lock);
        if (lock.owns_lock()) {
            for (int b = 0; b < NUM_BANDS; ++b) {
                cachedBandParams_[b] = bandParams_[b];
            }
        }
        for (int b = 0; b < NUM_BANDS; ++b) {
            params[b] = cachedBandParams_[b];
        }
    }

    // Check if continuous capture or timed capture is active
    bool isContinuous = continuousCapturing_.load(std::memory_order_relaxed);
    bool isTimedCapture = captureRequested_.load(std::memory_order_relaxed);
    bool isCapturing = isContinuous || isTimedCapture;

    float bandGainSum[NUM_BANDS] = {0.0f, 0.0f, 0.0f};
    int bandBinCount[NUM_BANDS] = {0, 0, 0};

    const float gAttackMs = globalAttackMs_.load(std::memory_order_relaxed);
    const float gReleaseMs = globalReleaseMs_.load(std::memory_order_relaxed);
    const float lfTiming = lfTiming_.load(std::memory_order_relaxed);
    const float hfTiming = hfTiming_.load(std::memory_order_relaxed);

    for (int bin = 0; bin < halfFft; ++bin) {
        float magL = std::abs(freqDomainL_[bin]);
        float magR = std::abs(freqDomainR_[bin]);
        float current_mag = (magL + magR) * 0.5f;
        currentMags_[bin] = current_mag;

        // Continuous or Timed Target Spectrum Capture
        if (isCapturing) {
            float alphaCapture = isContinuous ? 0.08f : 0.25f;
            targetProfile_[bin] = targetProfile_[bin] * (1.0f - alphaCapture) + current_mag * alphaCapture;
        }

        int band_idx = getBandIndex(bin, binFreq);
        const auto& p = params[band_idx];

        float timingMod = 1.0f;
        if (band_idx == 0) {
            timingMod = std::clamp(1.0f + lfTiming * 0.01f, 0.1f, 3.0f);
        } else if (band_idx == 2) {
            timingMod = std::clamp(1.0f + hfTiming * 0.01f, 0.1f, 3.0f);
        }

        float bandAttack = std::max(0.1f, gAttackMs * timingMod);
        float bandRelease = std::max(5.0f, gReleaseMs * timingMod);

        float alphaAttack = 1.0f - std::exp(-hopTimeSec / (std::max(0.0005f, bandAttack * 0.001f)));
        float alphaRelease = 1.0f - std::exp(-hopTimeSec / (std::max(0.002f, bandRelease * 0.001f)));

        float target_mag = targetProfile_[bin];
        float gain = computeGain(current_mag, target_mag, p, bin, band_idx, alphaAttack, alphaRelease);
        gainCurves_[bin] = gain;

        bandGainSum[band_idx] += gain;
        bandBinCount[band_idx]++;

        freqDomainL_[bin] *= gain;
        freqDomainR_[bin] *= gain;

        if (bin > 0 && bin < halfFft) {
            freqDomainL_[fftSize - bin] = std::conj(freqDomainL_[bin]);
            freqDomainR_[fftSize - bin] = std::conj(freqDomainR_[bin]);
        }
    }

    if (isTimedCapture && !isContinuous) {
        captureFramesLeft_--;
        if (captureFramesLeft_ <= 0) {
            captureRequested_.store(false, std::memory_order_relaxed);
        }
    }

    for (int b = 0; b < NUM_BANDS; ++b) {
        if (bandBinCount[b] > 0) {
            float avgGain = bandGainSum[b] / static_cast<float>(bandBinCount[b]);
            float grDb = 20.0f * std::log10(std::max(avgGain, 0.0001f));
            bandGR_[b].store(grDb, std::memory_order_relaxed);
        }
    }

    {
        std::unique_lock<std::mutex> lock(displayMutex_, std::try_to_lock);
        if (lock.owns_lock()) {
            std::copy(currentMags_.begin(), currentMags_.end(), currentMagDisplay_.begin());
            std::copy(targetProfile_.begin(), targetProfile_.end(), targetMagDisplay_.begin());
            std::copy(gainCurves_.begin(), gainCurves_.end(), gainCurveDisplay_.begin());
        }
    }

    executeFFT(freqDomainL_, true);
    executeFFT(freqDomainR_, true);

    const float olaScale = 2.0f / 3.0f;
    for (int i = 0; i < fftSize; ++i) {
        int ringIdx = (outRingPos_ + i) % fftSize;
        outFifoL_[ringIdx] += freqDomainL_[i].real() * window_[i] * olaScale;
        outFifoR_[ringIdx] += freqDomainR_[i].real() * window_[i] * olaScale;
    }
}

void PrismaticDyn::getSpectrumData(float* outCurrentMag, float* outTargetProfile, float* outGainCurve, int numBins) {
    if (!outCurrentMag || !outTargetProfile || !outGainCurve || numBins <= 0) return;
    std::lock_guard<std::mutex> lock(displayMutex_);

    int halfFft = currentFftSize_ / 2;
    const float minF = 20.0f;
    const float maxF = sampleRate_ > 0 ? (sampleRate_ * 0.5f) : 24000.0f;
    const float logMin = std::log10(minF);
    const float logMax = std::log10(maxF);

    for (int i = 0; i < numBins; ++i) {
        float frac = static_cast<float>(i) / static_cast<float>(numBins - 1);
        float freq = std::pow(10.0f, logMin + frac * (logMax - logMin));
        int srcIdx = static_cast<int>((freq / maxF) * halfFft);
        srcIdx = std::clamp(srcIdx, 0, halfFft - 1);

        outCurrentMag[i] = currentMagDisplay_[srcIdx];
        outTargetProfile[i] = targetMagDisplay_[srcIdx];
        outGainCurve[i] = gainCurveDisplay_[srcIdx];
    }
}

void PrismaticDyn::getTelemetry(float* outTelemetry, int size) {
    if (!outTelemetry || size < 6) return;
    outTelemetry[0] = bandGR_[0].load(std::memory_order_relaxed);
    outTelemetry[1] = bandGR_[1].load(std::memory_order_relaxed);
    outTelemetry[2] = bandGR_[2].load(std::memory_order_relaxed);
    outTelemetry[3] = peakIn_.load(std::memory_order_relaxed);
    outTelemetry[4] = peakOut_.load(std::memory_order_relaxed);
    bool isCapturing = continuousCapturing_.load(std::memory_order_relaxed) || captureRequested_.load(std::memory_order_relaxed);
    outTelemetry[5] = isCapturing ? 1.0f : 0.0f;
}

void PrismaticDyn::executeFFT(std::vector<std::complex<float>>& data, bool inverse) {
    const int n = static_cast<int>(data.size());
    if (n <= 1) return;

    for (int i = 1, j = 0; i < n; ++i) {
        int bit = n >> 1;
        for (; j & bit; bit >>= 1) {
            j ^= bit;
        }
        j ^= bit;
        if (i < j) {
            std::swap(data[i], data[j]);
        }
    }

    for (int len = 2; len <= n; len <<= 1) {
        float angle = (inverse ? TWO_PI : -TWO_PI) / static_cast<float>(len);
        std::complex<float> wlen(std::cos(angle), std::sin(angle));
        for (int i = 0; i < n; i += len) {
            std::complex<float> w(1.0f, 0.0f);
            for (int j = 0; j < len / 2; ++j) {
                std::complex<float> u = data[i + j];
                std::complex<float> v = data[i + j + len / 2] * w;
                data[i + j] = u + v;
                data[i + j + len / 2] = u - v;
                w *= wlen;
            }
        }
    }

    if (inverse) {
        const float invN = 1.0f / static_cast<float>(n);
        for (int i = 0; i < n; ++i) {
            data[i] *= invN;
        }
    }
}
