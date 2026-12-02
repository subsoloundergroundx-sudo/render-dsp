#include "V3SpectralEngine.h"

V3SpectralEngine::V3SpectralEngine() {
    init(48000.0f);
}

void V3SpectralEngine::init(float sampleRate) {
    sampleRate_ = (sampleRate > 0.0f) ? sampleRate : 48000.0f;

    crossoverLowMidM_.init(lowMidFreq_, qLowMid_, sampleRate_);
    crossoverLowMidS_.init(lowMidFreq_, qLowMid_, sampleRate_);
    crossoverMidHighM_.init(midHighFreq_, qMidHigh_, sampleRate_);
    crossoverMidHighS_.init(midHighFreq_, qMidHigh_, sampleRate_);

    // Initialize default band parameters
    for (int b = 0; b < NUM_BANDS; ++b) {
        userParams_[b].thresholdDb = (b == 0) ? -16.0f : ((b == 1) ? -20.0f : -18.0f);
        userParams_[b].ratio = 2.5f;
        userParams_[b].attackMs = (b == 0) ? 25.0f : ((b == 1) ? 12.0f : 6.0f);
        userParams_[b].releaseMs = (b == 0) ? 140.0f : ((b == 1) ? 80.0f : 50.0f);
        userParams_[b].kneeDb = 4.0f;
        userParams_[b].offsetDb = 0.0f;
        userParams_[b].qFactor = 0.7071f;
        userParams_[b].msBalance = 0.0f;

        targetDynamicProfile_[b] = userParams_[b];
        activeParams_[b] = userParams_[b];
    }

    targetSpectrumFFT_.fill(0.0f);
    reset();
}

void V3SpectralEngine::reset() {
    crossoverLowMidM_.reset();
    crossoverLowMidS_.reset();
    crossoverMidHighM_.reset();
    crossoverMidHighS_.reset();

    envStateMid_.fill(0.0f);
    envStateSide_.fill(0.0f);
    liveGainReduction_.fill(0.0f);
}

void V3SpectralEngine::setCrossovers(float lowMidHz, float midHighHz, float qLow, float qHigh) {
    lowMidFreq_ = std::clamp(lowMidHz, 40.0f, 1200.0f);
    midHighFreq_ = std::clamp(midHighHz, 1500.0f, 16000.0f);
    qLowMid_ = std::clamp(qLow, 0.2f, 5.0f);
    qMidHigh_ = std::clamp(qHigh, 0.2f, 5.0f);

    crossoverLowMidM_.setCutoff(lowMidFreq_, qLowMid_, sampleRate_);
    crossoverLowMidS_.setCutoff(lowMidFreq_, qLowMid_, sampleRate_);
    crossoverMidHighM_.setCutoff(midHighFreq_, qMidHigh_, sampleRate_);
    crossoverMidHighS_.setCutoff(midHighFreq_, qMidHigh_, sampleRate_);
}

void V3SpectralEngine::setUserBandParams(int bandIdx, const V3BandParams& params) {
    if (bandIdx >= 0 && bandIdx < NUM_BANDS) {
        userParams_[bandIdx] = params;
    }
}

V3BandParams V3SpectralEngine::getActiveBandParams(int bandIdx) const {
    if (bandIdx >= 0 && bandIdx < NUM_BANDS) {
        return activeParams_[bandIdx];
    }
    return V3BandParams{};
}

// ----------------------------------------------------------------------------
// 1. TARGET SPECTRAL & DYNAMIC ANALYZER
// ----------------------------------------------------------------------------
void V3SpectralEngine::analyzeTargetBuffer(const float* targetAudioL, const float* targetAudioR, int numSamples, float sampleRate) {
    if (!targetAudioL || numSamples <= 0) return;

    std::vector<float> monoBuffer(numSamples, 0.0f);
    std::vector<float> midBuffer(numSamples, 0.0f);
    std::vector<float> sideBuffer(numSamples, 0.0f);

    for (int i = 0; i < numSamples; ++i) {
        float l = targetAudioL[i];
        float r = targetAudioR ? targetAudioR[i] : l;
        monoBuffer[i] = (l + r) * 0.5f;
        midBuffer[i] = (l + r) * 0.5f;
        sideBuffer[i] = (l - r) * 0.5f;
    }

    // A. Compute Spectral Curve (FFT)
    computeFFT(monoBuffer.data(), numSamples, targetSpectrumFFT_);

    // B. Analyze 3 Frequency Bands (Bass, Mid, Treble) for RMS, Peak, Crest, and M/S Balance
    V3LinkwitzRiley4 lrLowMid, lrMidHigh;
    lrLowMid.init(lowMidFreq_, qLowMid_, sampleRate);
    lrMidHigh.init(midHighFreq_, qMidHigh_, sampleRate);

    std::array<double, NUM_BANDS> sumSqMid = {0.0, 0.0, 0.0};
    std::array<double, NUM_BANDS> sumSqSide = {0.0, 0.0, 0.0};
    std::array<float, NUM_BANDS> peakMid = {0.0f, 0.0f, 0.0f};

    for (int i = 0; i < numSamples; ++i) {
        // Split Mid
        float lowM = 0.0f, highM = 0.0f, midM = 0.0f, trebleM = 0.0f;
        lrLowMid.process(midBuffer[i], lowM, highM);
        lrMidHigh.process(highM, midM, trebleM);

        // Split Side
        float lowS = 0.0f, highS = 0.0f, midS = 0.0f, trebleS = 0.0f;
        lrLowMid.process(sideBuffer[i], lowS, highS);
        lrMidHigh.process(highS, midS, trebleS);

        float mBands[3] = { lowM, midM, trebleM };
        float sBands[3] = { lowS, midS, trebleS };

        for (int b = 0; b < NUM_BANDS; ++b) {
            float absM = std::abs(mBands[b]);
            if (absM > peakMid[b]) peakMid[b] = absM;
            sumSqMid[b] += mBands[b] * mBands[b];
            sumSqSide[b] += sBands[b] * sBands[b];
        }
    }

    // C. Derive Dynamic Metrics per band
    for (int b = 0; b < NUM_BANDS; ++b) {
        float rmsM = static_cast<float>(std::sqrt(sumSqMid[b] / numSamples));
        float rmsS = static_cast<float>(std::sqrt(sumSqSide[b] / numSamples));
        float peak = std::max(peakMid[b], 1e-4f);
        float crestFactor = std::clamp(peak / std::max(rmsM, 1e-4f), 1.0f, 20.0f);

        // Auto-derive Threshold: RMS minus headroom offset
        float rmsDb = 20.0f * std::log10(std::max(rmsM, 1e-5f));
        targetDynamicProfile_[b].thresholdDb = std::clamp(rmsDb - 3.5f, -48.0f, -6.0f);

        // Auto-derive Ratio: based on crest density
        targetDynamicProfile_[b].ratio = std::clamp(1.2f + (crestFactor - 1.0f) * 0.45f, 1.3f, 8.0f);

        // Auto-derive Adaptive Attack & Release
        // Higher crest factor (punchy transient) = faster attack to control initial transient
        targetDynamicProfile_[b].attackMs = std::clamp(80.0f / crestFactor, 2.0f, 50.0f);
        targetDynamicProfile_[b].releaseMs = std::clamp(targetDynamicProfile_[b].attackMs * (8.0f + crestFactor * 1.5f), 20.0f, 400.0f);

        // Auto-derive Soft Knee based on crest factor
        targetDynamicProfile_[b].kneeDb = std::clamp(2.0f + crestFactor * 1.2f, 2.0f, 12.0f);

        // Mid/Side energy balance (-1.0 = mid only, +1.0 = side only)
        float totalRMS = rmsM + rmsS + 1e-6f;
        targetDynamicProfile_[b].msBalance = std::clamp((rmsS - rmsM) / totalRMS, -1.0f, 1.0f);
    }
}

// ----------------------------------------------------------------------------
// 2. PARAMETER RECALCULATION (SMART AUTO vs MANUAL OVERRIDE)
// ----------------------------------------------------------------------------
void V3SpectralEngine::updateActiveParameters() {
    bool isSmart = smartAutoEnabled_.load(std::memory_order_relaxed);

    for (int b = 0; b < NUM_BANDS; ++b) {
        if (isSmart) {
            // Target dynamics control base parameters + User manual relative offsets
            activeParams_[b].thresholdDb = std::clamp(targetDynamicProfile_[b].thresholdDb + userParams_[b].thresholdDb, -60.0f, 0.0f);
            activeParams_[b].ratio = std::clamp(targetDynamicProfile_[b].ratio * (userParams_[b].ratio / 2.5f), 1.0f, 20.0f);
            activeParams_[b].attackMs = std::clamp(targetDynamicProfile_[b].attackMs, 0.5f, 100.0f);
            activeParams_[b].releaseMs = std::clamp(targetDynamicProfile_[b].releaseMs, 10.0f, 1000.0f);
            activeParams_[b].kneeDb = std::clamp(targetDynamicProfile_[b].kneeDb + userParams_[b].kneeDb, 0.0f, 24.0f);
            activeParams_[b].offsetDb = userParams_[b].offsetDb;
            activeParams_[b].msBalance = std::clamp(targetDynamicProfile_[b].msBalance + userParams_[b].msBalance, -1.0f, 1.0f);
        } else {
            // Full manual direct user parameters
            activeParams_[b] = userParams_[b];
        }
    }
}

// ----------------------------------------------------------------------------
// 3. 3-BAND LINKWITZ-RILEY CROSSOVER SPLIT (LR4 - 24dB/oct)
// ----------------------------------------------------------------------------
void V3SpectralEngine::split3BandLR4(float inSample, float& outBass, float& outMid, float& outTreble) {
    float lowPass1 = 0.0f, highPass1 = 0.0f;
    crossoverLowMidM_.process(inSample, lowPass1, highPass1);
    outBass = lowPass1;

    float lowPass2 = 0.0f, highPass2 = 0.0f;
    crossoverMidHighM_.process(highPass1, lowPass2, highPass2);
    outMid = lowPass2;
    outTreble = highPass2;
}

// ----------------------------------------------------------------------------
// 4. REAL-TIME AUDIO BUFFER PROCESSING (ARM NEON SIMD ACCELERATED)
// ----------------------------------------------------------------------------
void V3SpectralEngine::processAudioBlock(float* leftChannel, float* rightChannel, int numFrames, float sampleRate) {
    if (!leftChannel || !rightChannel || numFrames <= 0) return;

    // Smooth crossover filter coefficients per block
    crossoverLowMidM_.updateCoeffs(sampleRate);
    crossoverLowMidS_.updateCoeffs(sampleRate);
    crossoverMidHighM_.updateCoeffs(sampleRate);
    crossoverMidHighS_.updateCoeffs(sampleRate);

    updateActiveParameters();

    bool isMS = midSideEnabled_.load(std::memory_order_relaxed);

#if defined(__ARM_NEON) || defined(__ARM_NEON__)
    // Pre-load dynamic parameters into SIMD registers
    float threshArr[4] = { activeParams_[0].thresholdDb, activeParams_[1].thresholdDb, activeParams_[2].thresholdDb, 0.0f };
    float ratioArr[4]  = { activeParams_[0].ratio,       activeParams_[1].ratio,       activeParams_[2].ratio,       1.0f };
    float kneeArr[4]   = { activeParams_[0].kneeDb,      activeParams_[1].kneeDb,      activeParams_[2].kneeDb,      0.0f };
    float offsetArr[4] = { activeParams_[0].offsetDb,    activeParams_[1].offsetDb,    activeParams_[2].offsetDb,    0.0f };
    float msBalArr[4]  = { activeParams_[0].msBalance,   activeParams_[1].msBalance,   activeParams_[2].msBalance,   0.0f };

    float32x4_t v_thresh = vld1q_f32(threshArr);
    float32x4_t v_knee   = vld1q_f32(kneeArr);
    float32x4_t v_halfKnee = vmulq_n_f32(v_knee, 0.5f);
    float32x4_t v_negHalfKnee = vnegq_f32(v_halfKnee);

    float slopeArr[4];
    for (int b = 0; b < 4; ++b) {
        slopeArr[b] = (ratioArr[b] > 1.001f) ? ((1.0f / ratioArr[b]) - 1.0f) : 0.0f;
    }
    float32x4_t v_slope = vld1q_f32(slopeArr);

    float twoKneeRecipArr[4];
    for (int b = 0; b < 4; ++b) {
        twoKneeRecipArr[b] = (kneeArr[b] > 1e-4f) ? (1.0f / (2.0f * kneeArr[b])) : 0.0f;
    }
    float32x4_t v_twoKneeRecip = vld1q_f32(twoKneeRecipArr);

    float midGainWeightArr[4], sideGainWeightArr[4];
    for (int b = 0; b < 3; ++b) {
        float msBal = msBalArr[b];
        midGainWeightArr[b] = (msBal < 0.0f) ? (1.0f - msBal * 0.5f) : (1.0f - msBal * 0.3f);
        sideGainWeightArr[b] = (msBal > 0.0f) ? (1.0f + msBal * 0.5f) : (1.0f + msBal * 0.3f);
    }
    midGainWeightArr[3] = 0.0f;
    sideGainWeightArr[3] = 0.0f;

    float32x4_t v_midWeight  = vld1q_f32(midGainWeightArr);
    float32x4_t v_sideWeight = vld1q_f32(sideGainWeightArr);

    for (int i = 0; i < numFrames; ++i) {
        float inL = leftChannel[i];
        float inR = rightChannel[i];

        // A. Mid/Side Matrix Encoding
        V3MidSideFrame ms = isMS ? encodeMidSide(inL, inR) : V3MidSideFrame{ inL, inR };

        // B. 3-Band LR4 Crossover Split for Mid and Side channels
        float lowM = 0.0f, highM = 0.0f, midM = 0.0f, trebleM = 0.0f;
        crossoverLowMidM_.process(ms.mid, lowM, highM);
        crossoverMidHighM_.process(highM, midM, trebleM);

        float lowS = 0.0f, highS = 0.0f, sideMid = 0.0f, sideTreble = 0.0f;
        crossoverLowMidS_.process(ms.side, lowS, highS);
        crossoverMidHighS_.process(highS, sideMid, sideTreble);

        float bandMidArr[4]  = { lowM, midM, trebleM, 0.0f };
        float bandSideArr[4] = { lowS, sideMid, sideTreble, 0.0f };

        // C. Envelope Follower calculation
        float envDbArr[4] = {
            updateEnvelope(lowM, envStateMid_[0], activeParams_[0].attackMs, activeParams_[0].releaseMs, sampleRate),
            updateEnvelope(midM, envStateMid_[1], activeParams_[1].attackMs, activeParams_[1].releaseMs, sampleRate),
            updateEnvelope(trebleM, envStateMid_[2], activeParams_[2].attackMs, activeParams_[2].releaseMs, sampleRate),
            0.0f
        };

        // SIMD NEON Vector Soft-Knee Dynamics
        float32x4_t v_env = vld1q_f32(envDbArr);
        float32x4_t v_diff = vsubq_f32(v_env, v_thresh);

        // Vector Masks
        uint32x4_t mask_below = vcltq_f32(v_diff, v_negHalfKnee);
        uint32x4_t mask_inside = vcleq_f32(v_diff, v_halfKnee);

        // Quadratic soft-knee: slope * (delta^2) / (2 * knee)
        float32x4_t v_delta = vaddq_f32(v_diff, v_halfKnee);
        float32x4_t v_deltaSq = vmulq_f32(v_delta, v_delta);
        float32x4_t v_grKnee = vmulq_f32(v_slope, vmulq_f32(v_deltaSq, v_twoKneeRecip));

        // Linear reduction above knee: slope * diff
        float32x4_t v_grLinear = vmulq_f32(v_slope, v_diff);

        // Conditional select via NEON bitselect (vbslq_f32)
        float32x4_t v_gr = vbslq_f32(mask_inside, v_grKnee, v_grLinear);
        float32x4_t v_zero = vdupq_n_f32(0.0f);
        v_gr = vbslq_f32(mask_below, v_zero, v_gr);

        float grResultArr[4];
        vst1q_f32(grResultArr, v_gr);

        liveGainReduction_[0] = grResultArr[0];
        liveGainReduction_[1] = grResultArr[1];
        liveGainReduction_[2] = grResultArr[2];

        // Linear Gain calculation
        float linGainArr[4] = {
            std::pow(10.0f, (grResultArr[0] + offsetArr[0]) / 20.0f),
            std::pow(10.0f, (grResultArr[1] + offsetArr[1]) / 20.0f),
            std::pow(10.0f, (grResultArr[2] + offsetArr[2]) / 20.0f),
            0.0f
        };

        float32x4_t v_linGain = vld1q_f32(linGainArr);
        float32x4_t v_bandM   = vld1q_f32(bandMidArr);
        float32x4_t v_bandS   = vld1q_f32(bandSideArr);

        // Vector Multiply & Accumulate: sMid * (linGain * midWeight)
        float32x4_t v_outMidVec  = vmulq_f32(v_bandM, vmulq_f32(v_linGain, v_midWeight));
        float32x4_t v_outSideVec = vmulq_f32(v_bandS, vmulq_f32(v_linGain, v_sideWeight));

        float outMArr[4], outSArr[4];
        vst1q_f32(outMArr, v_outMidVec);
        vst1q_f32(outSArr, v_outSideVec);

        float processedMid  = outMArr[0] + outMArr[1] + outMArr[2];
        float processedSide = outSArr[0] + outSArr[1] + outSArr[2];

        // D. Mid/Side Matrix Decoding back to L/R
        if (isMS) {
            decodeMidSide(processedMid, processedSide, leftChannel[i], rightChannel[i]);
        } else {
            leftChannel[i] = processedMid;
            rightChannel[i] = processedSide;
        }
    }
#else
    // Scalar Portable Fallback
    for (int i = 0; i < numFrames; ++i) {
        float inL = leftChannel[i];
        float inR = rightChannel[i];

        // A. Mid/Side Matrix Encoding
        V3MidSideFrame ms = isMS ? encodeMidSide(inL, inR) : V3MidSideFrame{ inL, inR };

        // B. 3-Band LR4 Crossover Split for Mid and Side channels
        float midBass = 0.0f, midMid = 0.0f, midTreble = 0.0f;
        float sideBass = 0.0f, sideMid = 0.0f, sideTreble = 0.0f;

        // Split Mid Channel
        float lowM = 0.0f, highM = 0.0f;
        crossoverLowMidM_.process(ms.mid, lowM, highM);
        crossoverMidHighM_.process(highM, midMid, midTreble);
        midBass = lowM;

        // Split Side Channel
        float lowS = 0.0f, highS = 0.0f;
        crossoverLowMidS_.process(ms.side, lowS, highS);
        crossoverMidHighS_.process(highS, sideMid, sideTreble);
        sideBass = lowS;

        float bandMid[3] = { midBass, midMid, midTreble };
        float bandSide[3] = { sideBass, sideMid, sideTreble };

        float processedMid = 0.0f;
        float processedSide = 0.0f;

        // C. Per-Band Dynamic Processing with Auto-Knee & Adaptive Release
        for (int b = 0; b < NUM_BANDS; ++b) {
            float sMid = bandMid[b];
            float sSide = bandSide[b];

            // Envelope detection on Mid channel
            float envMidDb = updateEnvelope(sMid, envStateMid_[b], activeParams_[b].attackMs, activeParams_[b].releaseMs, sampleRate);
            float grDb = computeSoftKneeGainReduction(envMidDb, activeParams_[b].thresholdDb, activeParams_[b].ratio, activeParams_[b].kneeDb);
            liveGainReduction_[b] = grDb;

            // Apply linear gain reduction + manual makeup offset
            float linGain = std::pow(10.0f, (grDb + activeParams_[b].offsetDb) / 20.0f);
            
            // Sidechain & M/S stereo balance weighting
            float msBal = activeParams_[b].msBalance;
            float midGainWeight = (msBal < 0.0f) ? (1.0f - msBal * 0.5f) : (1.0f - msBal * 0.3f);
            float sideGainWeight = (msBal > 0.0f) ? (1.0f + msBal * 0.5f) : (1.0f + msBal * 0.3f);

            processedMid += sMid * (linGain * midGainWeight);
            processedSide += sSide * (linGain * sideGainWeight);
        }

        // D. Mid/Side Matrix Decoding back to L/R
        if (isMS) {
            decodeMidSide(processedMid, processedSide, leftChannel[i], rightChannel[i]);
        } else {
            leftChannel[i] = processedMid;
            rightChannel[i] = processedSide;
        }
    }
#endif
}

// Dynamic Soft-Knee Gain Reduction
float V3SpectralEngine::computeSoftKneeGainReduction(float envDb, float threshDb, float ratio, float kneeDb) {
    if (ratio <= 1.001f) return 0.0f;

    float diff = envDb - threshDb;
    float halfKnee = kneeDb * 0.5f;

    if (diff < -halfKnee) {
        return 0.0f; // Below threshold & knee
    } else if (diff <= halfKnee && kneeDb > 1e-4f) {
        // Inside smooth quadratic soft-knee transition zone
        float delta = diff + halfKnee;
        return ((1.0f / ratio) - 1.0f) * (delta * delta) / (2.0f * kneeDb);
    } else {
        // Above knee (linear dB gain reduction)
        return ((1.0f / ratio) - 1.0f) * diff;
    }
}

// Envelope Follower with attack/release ballistics
float V3SpectralEngine::updateEnvelope(float input, float& state, float attackMs, float releaseMs, float sampleRate) {
    float absIn = std::abs(input);
    float attCoeff = std::exp(-1.0f / (0.001f * std::max(0.1f, attackMs) * sampleRate));
    float relCoeff = std::exp(-1.0f / (0.001f * std::max(1.0f, releaseMs) * sampleRate));

    float coeff = (absIn > state) ? attCoeff : relCoeff;
    state = coeff * state + (1.0f - coeff) * absIn;

    return 20.0f * std::log10(std::max(state, 1e-5f));
}

// FFT computation for Target Spectrum curve
void V3SpectralEngine::computeFFT(const float* inMono, int numSamples, std::array<float, FFT_SIZE>& outMag) {
    if (!inMono || numSamples <= 0) return;

    int n = std::min(numSamples, FFT_SIZE);
    std::vector<std::complex<float>> work(FFT_SIZE, std::complex<float>(0.0f, 0.0f));

    for (int i = 0; i < n; ++i) {
        // Hann window
        float win = 0.5f * (1.0f - std::cos(2.0f * static_cast<float>(M_PI) * i / (n - 1)));
        work[i] = std::complex<float>(inMono[i] * win, 0.0f);
    }

    // Cooley-Tukey Radix-2 FFT
    int shift = 0;
    while ((1 << shift) < FFT_SIZE) shift++;
    shift = 32 - shift;

    for (int i = 1; i < FFT_SIZE; ++i) {
        uint32_t j = static_cast<uint32_t>(i);
        j = ((j & 0xaaaaaaaa) >> 1) | ((j & 0x55555555) << 1);
        j = ((j & 0xcccccccc) >> 2) | ((j & 0x33333333) << 2);
        j = ((j & 0xf0f0f0f0) >> 4) | ((j & 0x0f0f0f0f) << 4);
        j = ((j & 0xff00ff00) >> 8) | ((j & 0x00ff00ff) << 8);
        j = (j >> 16) | (j << 16);
        j >>= shift;
        if (i < static_cast<int>(j)) {
            std::swap(work[i], work[j]);
        }
    }

    for (int len = 2; len <= FFT_SIZE; len <<= 1) {
        float angle = -2.0f * static_cast<float>(M_PI) / len;
        std::complex<float> wlen(std::cos(angle), std::sin(angle));
        for (int i = 0; i < FFT_SIZE; i += len) {
            std::complex<float> w(1.0f, 0.0f);
            int halfLen = len >> 1;
            for (int j = 0; j < halfLen; ++j) {
                std::complex<float> u = work[i + j];
                std::complex<float> v = work[i + j + halfLen] * w;
                work[i + j] = u + v;
                work[i + j + halfLen] = u - v;
                w *= wlen;
            }
        }
    }

    for (int i = 0; i < FFT_SIZE / 2; ++i) {
        float mag = std::abs(work[i]) / (n * 0.5f);
        outMag[i] = mag;
    }
}

void V3SpectralEngine::getTargetSpectrum(float* outSpectrum, int numBins) const {
    if (!outSpectrum || numBins <= 0) return;
    int count = std::min(numBins, FFT_SIZE / 2);
    for (int i = 0; i < count; ++i) {
        outSpectrum[i] = targetSpectrumFFT_[i];
    }
    for (int i = count; i < numBins; ++i) {
        outSpectrum[i] = 0.0f;
    }
}

void V3SpectralEngine::getGainReduction(float* outGR) const {
    if (!outGR) return;
    for (int b = 0; b < NUM_BANDS; ++b) {
        outGR[b] = liveGainReduction_[b];
    }
}
