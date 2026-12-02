#include "OttModule.h"
#include <cmath>
#include <algorithm>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

// Fast approximate log10 and 10^x for real-time DSP
static inline float fast_log10(float x) {
    if (x <= 1e-9f) return -180.0f;
    return std::log10(x);
}

static inline float fast_db_to_linear(float db) {
    return std::pow(10.0f, db * 0.05f);
}

static inline float fast_linear_to_db(float lin) {
    if (lin <= 1e-6f) return -120.0f;
    return 20.0f * fast_log10(lin);
}

// -----------------------------------------------------------------------------
// Filter implementation (Linkwitz-Riley 4th order via 2 cascaded Butterworths)
// -----------------------------------------------------------------------------
void OttBandFilter::setLowpass(float cutoffHz, float sampleRate) {
    float wc = 2.0f * static_cast<float>(M_PI) * cutoffHz / sampleRate;
    float wc2 = wc * wc;
    float k = wc / std::tan(wc * 0.5f);
    float k2 = k * k;
    float sqrt2 = 1.41421356f;
    float norm = 1.0f / (k2 + sqrt2 * k + 1.0f);

    b0 = norm;
    b1 = 2.0f * norm;
    b2 = norm;
    a1 = 2.0f * (1.0f - k2) * norm;
    a2 = (k2 - sqrt2 * k + 1.0f) * norm;
}

void OttBandFilter::setHighpass(float cutoffHz, float sampleRate) {
    float wc = 2.0f * static_cast<float>(M_PI) * cutoffHz / sampleRate;
    float k = wc / std::tan(wc * 0.5f);
    float k2 = k * k;
    float sqrt2 = 1.41421356f;
    float norm = 1.0f / (k2 + sqrt2 * k + 1.0f);

    b0 = k2 * norm;
    b1 = -2.0f * k2 * norm;
    b2 = k2 * norm;
    a1 = 2.0f * (1.0f - k2) * norm;
    a2 = (k2 - sqrt2 * k + 1.0f) * norm;
}

void OttBandFilter::reset() {
    x1_1 = x2_1 = y1_1 = y2_1 = 0.0f;
    x1_2 = x2_2 = y1_2 = y2_2 = 0.0f;
}

// -----------------------------------------------------------------------------
// OttModule implementation
// -----------------------------------------------------------------------------
OttModule::OttModule() {
    setId(19);

    upwardComp_[0].store(0.65f);   // Low
    downwardComp_[0].store(0.55f);
    bandGainDb_[0].store(1.2f);
    bandThreshDb_[0].store(-20.0f);

    upwardComp_[1].store(0.50f);   // Mid
    downwardComp_[1].store(0.60f);
    bandGainDb_[1].store(0.0f);
    bandThreshDb_[1].store(-24.0f);

    upwardComp_[2].store(0.70f);   // High
    downwardComp_[2].store(0.65f);
    bandGainDb_[2].store(0.8f);
    bandThreshDb_[2].store(-22.0f);

    for (int b = 0; b < 3; ++b) {
        meterGr_[b].store(0.0f);
        meterUp_[b].store(0.0f);
    }

    bandBufferLow_.resize(1024, 0.0f);
    bandBufferMid_.resize(1024, 0.0f);
    bandBufferHigh_.resize(1024, 0.0f);

    updateCrossovers();
    updateEnvelopeCoefficients();
}

void OttModule::setSampleRate(int sampleRate) {
    sampleRate_ = sampleRate;
    updateCrossovers();
    updateEnvelopeCoefficients();
}

void OttModule::reset() {
    for (int ch = 0; ch < 2; ++ch) {
        lpLowMid_[ch].reset();
        hpLowMid_[ch].reset();
        lpMidHigh_[ch].reset();
        hpMidHigh_[ch].reset();
        for (int b = 0; b < 3; ++b) {
            envDetector_[b][ch] = 0.0f;
        }
    }
    for (int b = 0; b < 3; ++b) {
        gainReductionSmooth_[b] = 0.0f;
        upwardBoostSmooth_[b] = 0.0f;
        meterGr_[b].store(0.0f);
        meterUp_[b].store(0.0f);
    }
}

void OttModule::updateCrossovers() {
    float sr = static_cast<float>(sampleRate_);
    float fLow = lowMidHz_.load();
    float fHigh = midHighHz_.load();

    for (int ch = 0; ch < 2; ++ch) {
        lpLowMid_[ch].setLowpass(fLow, sr);
        hpLowMid_[ch].setHighpass(fLow, sr);
        lpMidHigh_[ch].setLowpass(fHigh, sr);
        hpMidHigh_[ch].setHighpass(fHigh, sr);
    }
}

void OttModule::updateEnvelopeCoefficients() {
    float sr = static_cast<float>(sampleRate_);
    float tScale = timeScale_.load();

    // Default OTT times:
    // Low:  Attack ~20ms, Release ~150ms
    // Mid:  Attack ~10ms, Release ~80ms
    // High: Attack ~5ms,  Release ~40ms
    float baseAttackMs[3] = { 20.0f, 10.0f, 5.0f };
    float baseReleaseMs[3] = { 150.0f, 80.0f, 40.0f };

    for (int b = 0; b < 3; ++b) {
        float attSec = (baseAttackMs[b] * tScale * 0.001f);
        float relSec = (baseReleaseMs[b] * tScale * 0.001f);
        attackCoeff_[b] = std::exp(-1.0f / (attSec * sr));
        releaseCoeff_[b] = std::exp(-1.0f / (relSec * sr));
    }
}

void OttModule::getTelemetry(float* outTelemetry) {
    if (!outTelemetry) return;
    for (int b = 0; b < 3; ++b) {
        outTelemetry[b * 2 + 0] = meterGr_[b].load(std::memory_order_relaxed);
        outTelemetry[b * 2 + 1] = meterUp_[b].load(std::memory_order_relaxed);
    }
}

void OttModule::process(float* buffer, int numFrames) {
    if (bypass_ || !buffer || numFrames <= 0) return;

    size_t samplesNeeded = static_cast<size_t>(numFrames * 2);
    if (bandBufferLow_.size() < samplesNeeded) {
        bandBufferLow_.resize(samplesNeeded);
        bandBufferMid_.resize(samplesNeeded);
        bandBufferHigh_.resize(samplesNeeded);
    }

    float inGain = fast_db_to_linear(inGainDb_.load());
    float outGain = fast_db_to_linear(outGainDb_.load());
    float depth = depth_.load();
    float invDepth = 1.0f - depth;

    // Snapshot parameters
    float upAmount[3], downAmount[3], bGain[3], bThresh[3];
    for (int b = 0; b < 3; ++b) {
        upAmount[b] = upwardComp_[b].load();
        downAmount[b] = downwardComp_[b].load();
        bGain[b] = fast_db_to_linear(bandGainDb_[b].load());
        bThresh[b] = bandThreshDb_[b].load();
    }

    // Step 1: Input gain and 3-Band Crossover Split
    for (int i = 0; i < numFrames; ++i) {
        for (int ch = 0; ch < 2; ++ch) {
            float inSample = buffer[i * 2 + ch] * inGain;

            // Split into Low and (Mid+High)
            float low = lpLowMid_[ch].process(inSample);
            float midHigh = hpLowMid_[ch].process(inSample);

            // Split MidHigh into Mid and High
            float mid = lpMidHigh_[ch].process(midHigh);
            float high = hpMidHigh_[ch].process(midHigh);

            bandBufferLow_[i * 2 + ch] = low;
            bandBufferMid_[i * 2 + ch] = mid;
            bandBufferHigh_[i * 2 + ch] = high;
        }
    }

    float* bandBuffers[3] = {
        bandBufferLow_.data(),
        bandBufferMid_.data(),
        bandBufferHigh_.data()
    };

    float peakGr[3] = { 0.0f, 0.0f, 0.0f };
    float peakUp[3] = { 0.0f, 0.0f, 0.0f };

    // Step 2: Per-Band Dynamics Processing (Upward + Downward)
    for (int b = 0; b < 3; ++b) {
        float* bBuf = bandBuffers[b];
        float att = attackCoeff_[b];
        float rel = releaseCoeff_[b];
        float thresh = bThresh[b];
        float upDepth = upAmount[b] * depth;
        float downDepth = downAmount[b] * depth;
        float makeup = bGain[b];

        // Downward: aggressive compression above thresh (ratio ~ 1:8)
        // Upward: expand signals below (thresh - 12dB) with upward boost (ratio ~ 1:2.5)
        float upThresh = thresh - 10.0f;

        for (int i = 0; i < numFrames; ++i) {
            // Stereo envelope detector
            float inL = std::fabs(bBuf[i * 2 + 0]);
            float inR = std::fabs(bBuf[i * 2 + 1]);
            float peakIn = std::max(inL, inR);

            // Envelope follower
            float& env = envDetector_[b][0];
            if (peakIn > env) {
                env = peakIn + att * (env - peakIn);
            } else {
                env = peakIn + rel * (env - peakIn);
            }

            float envDb = fast_linear_to_db(env);

            // Compute Downward Gain Reduction (dB <= 0)
            float grDb = 0.0f;
            if (envDb > thresh) {
                float overDb = envDb - thresh;
                // Ratio 8:1 -> gain reduction = overDb * (1 - 1/8) = overDb * 0.875
                grDb = -overDb * 0.875f * downDepth;
            }

            // Compute Upward Gain Boost (dB >= 0)
            float upDb = 0.0f;
            if (envDb < upThresh && envDb > -70.0f) {
                float underDb = upThresh - envDb;
                // Upward expansion: boost quieter parts up toward threshold
                upDb = std::min(underDb * 0.5f * upDepth, 18.0f * upDepth);
            }

            float totalBandGainDb = grDb + upDb;
            float bandGainLinear = fast_db_to_linear(totalBandGainDb) * makeup;

            bBuf[i * 2 + 0] *= bandGainLinear;
            bBuf[i * 2 + 1] *= bandGainLinear;

            if (-grDb > peakGr[b]) peakGr[b] = -grDb;
            if (upDb > peakUp[b]) peakUp[b] = upDb;
        }

        // Smooth telemetry metrics
        gainReductionSmooth_[b] = 0.8f * gainReductionSmooth_[b] + 0.2f * peakGr[b];
        upwardBoostSmooth_[b] = 0.8f * upwardBoostSmooth_[b] + 0.2f * peakUp[b];
        meterGr_[b].store(gainReductionSmooth_[b], std::memory_order_relaxed);
        meterUp_[b].store(upwardBoostSmooth_[b], std::memory_order_relaxed);
    }

    // Step 3: Summing Bands + Master Depth (Dry/Wet) + Output Gain
    for (int i = 0; i < numFrames; ++i) {
        for (int ch = 0; ch < 2; ++ch) {
            float dry = buffer[i * 2 + ch];
            float wet = (bandBufferLow_[i * 2 + ch] +
                         bandBufferMid_[i * 2 + ch] +
                         bandBufferHigh_[i * 2 + ch]) * outGain;

            // Dry/Wet Blend
            buffer[i * 2 + ch] = dry * invDepth + wet * depth;
        }
    }
}
