#include "BloomMaxProModule.h"
#include <algorithm>
#include <cmath>

namespace {
constexpr double kPi = 3.14159265358979323846;
}

inline float BloomMaxProModule::clampf(float v, float lo, float hi) noexcept {
    return (v < lo) ? lo : ((v > hi) ? hi : v);
}

inline float BloomMaxProModule::smoothstep(float edge0, float edge1, float x) noexcept {
    float denom = (edge1 - edge0);
    if (denom <= 1e-9f) return (x >= edge1) ? 1.0f : 0.0f;
    float t = clampf((x - edge0) / denom, 0.0f, 1.0f);
    return t * t * (3.0f - 2.0f * t);
}

inline float BloomMaxProModule::sanitizeSample(float v) noexcept {
    if (std::isnan(v) || std::isinf(v)) return 0.0f;
    if (std::fabs(v) < 1e-18f) return 0.0f;
    return clampf(v, -8.0f, 8.0f);
}

BloomMaxProModule::BloomMaxProModule() noexcept {
    id_ = 28;
    sampleRate_ = 48000;
    initFftTables();
    configure(48000.0f, false);
    publishNeutralTelemetry();
}

void BloomMaxProModule::initFftTables() noexcept {
    auto fillTables = [](int n, auto& win, auto& bitRev, auto& twCos, auto& twSin) {
        int bits = 0;
        for (int tmp = n; tmp > 1; tmp >>= 1) ++bits;
        for (int i = 0; i < n; ++i) {
            win[i] = std::sqrt(0.5f * (1.0f - static_cast<float>(std::cos(2.0 * kPi * i / n))));
            unsigned int x = static_cast<unsigned int>(i);
            unsigned int r = 0;
            for (int b = 0; b < bits; ++b) {
                r = (r << 1) | (x & 1u);
                x >>= 1;
            }
            bitRev[i] = static_cast<uint16_t>(r);
        }
        int half = n >> 1;
        for (int i = 0; i < half; ++i) {
            double ang = -2.0 * kPi * static_cast<double>(i) / static_cast<double>(n);
            twCos[i] = static_cast<float>(std::cos(ang));
            twSin[i] = static_cast<float>(std::sin(ang));
        }
    };

    fillTables(1024, win1024_, bitRev1024_, twCos1024_, twSin1024_);
    fillTables(2048, win2048_, bitRev2048_, twCos2048_, twSin2048_);
}

void BloomMaxProModule::configure(float sr, bool isHq) noexcept {
    srFloat_ = std::max(8000.0f, sr);
    activeHq_ = isHq;
    fftSize_ = isHq ? 2048 : 1024;
    hopSize_ = isHq ? (fftSize_ / 4) : (fftSize_ / 2); // 512 samples in both modes
    numBins_ = (fftSize_ / 2) + 1;

    const float nyquist = srFloat_ * 0.5f;
    const int maxBin = std::max(numBins_ - 1, 1);

    audibleBinStart_ = numBins_ - 1;
    audibleBinEnd_ = 1;
    refCurveAudibleSum_ = 0.0f;

    for (int b = 0; b < numBins_; ++b) {
        float f = (static_cast<float>(b) / static_cast<float>(maxBin)) * nyquist;
        binFreqs_[b] = f;
        float fSafe = clampf(f, 20.0f, 20000.0f);
        referenceCurve_[b] = std::pow(120.0f / fSafe, 0.18f);

        if (f >= 20.0f && f <= std::min(20000.0f, nyquist * 0.95f)) {
            if (b < audibleBinStart_) audibleBinStart_ = b;
            if (b > audibleBinEnd_) audibleBinEnd_ = b;
            refCurveAudibleSum_ += referenceCurve_[b];
        }

        fastEnv_[b] = kEpsilon;
        slowEnv_[b] = referenceCurve_[b] * 0.01f;
        selfMemory_[b] = referenceCurve_[b] * 0.01f;
        prevGain_[b] = 1.0f;
        outBinGains_[b] = 1.0f;
    }
    if (audibleBinEnd_ < audibleBinStart_) {
        audibleBinStart_ = 1;
        audibleBinEnd_ = maxBin;
        refCurveAudibleSum_ = 1.0f;
    }
    refCurveAudibleSum_ = std::max(refCurveAudibleSum_, kEpsilon);

    // Precompute log-spaced telemetry bin map (20 Hz -> Nyquist)
    const double minFreq = 20.0;
    const double maxFreq = std::max(minFreq + 10.0, static_cast<double>(nyquist) * 0.98);
    const double ratio = maxFreq / minFreq;
    for (int i = 0; i < kTelemetryPoints; ++i) {
        double t = static_cast<double>(i) / static_cast<double>(kTelemetryPoints - 1);
        double freq = minFreq * std::pow(ratio, t);
        int binIdx = static_cast<int>(std::llround((freq / static_cast<double>(nyquist)) * static_cast<double>(maxBin)));
        teleBinMap_[i] = std::clamp(binIdx, 1, maxBin);
    }

    smoothedCompGain_ = 1.0f;
    firstSignalSeen_ = false;
    lutDirty_ = true;

    inRingL_.fill(0.0f);
    inRingR_.fill(0.0f);
    outOlaL_.fill(0.0f);
    outOlaR_.fill(0.0f);
    ringWritePos_ = 0;
    hopCounter_ = 0;

    updateBiasTiltLut(numBins_);
}

float BloomMaxProModule::coeffFromMs(float ms) const noexcept {
    float dtSec = static_cast<float>(hopSize_) / std::max(srFloat_, 1.0f);
    float tauSec = std::max(ms * 0.001f, 0.0005f);
    return std::exp(-dtSec / tauSec);
}

float BloomMaxProModule::computeRegionBias(float freq) const noexcept {
    float lowMask   = 1.0f - smoothstep(160.0f, 320.0f, freq);
    float loMidMask = smoothstep(160.0f, 320.0f, freq) * (1.0f - smoothstep(1000.0f, 1800.0f, freq));
    float hiMidMask = smoothstep(1000.0f, 1800.0f, freq) * (1.0f - smoothstep(4800.0f, 7500.0f, freq));
    float highMask  = smoothstep(4800.0f, 7500.0f, freq);

    float weighted = (lowMask * cachedBiasLow_) +
                     (loMidMask * cachedBiasLoMid_) +
                     (hiMidMask * cachedBiasHiMid_) +
                     (highMask * cachedBiasHigh_);

    return std::pow(2.0f, clampf(weighted, -1.5f, 1.5f));
}

float BloomMaxProModule::computeTilt(float freq) const noexcept {
    float fSafe = clampf(freq, 20.0f, 20000.0f);
    float octaves = std::log2(fSafe / 1000.0f);
    return std::pow(2.0f, cachedTilt_ * octaves * 0.55f);
}

void BloomMaxProModule::updateBiasTiltLut(int numBins) noexcept {
    cachedTilt_ = tiltParam_.load(std::memory_order_relaxed);
    cachedBiasLow_ = biasLowParam_.load(std::memory_order_relaxed);
    cachedBiasLoMid_ = biasLoMidParam_.load(std::memory_order_relaxed);
    cachedBiasHiMid_ = biasHiMidParam_.load(std::memory_order_relaxed);
    cachedBiasHigh_ = biasHighParam_.load(std::memory_order_relaxed);

    for (int b = 0; b < numBins; ++b) {
        float f = binFreqs_[b];
        biasTiltLut_[b] = computeRegionBias(f) * computeTilt(f);
    }
    lutDirty_ = false;
}

void BloomMaxProModule::setSampleRate(int sampleRate) {
    int nextSr = std::max(8000, sampleRate);
    if (nextSr != sampleRate_) {
        sampleRate_ = nextSr;
        bool hq = hqRenderModeParam_.load(std::memory_order_relaxed) ||
                  offlineRenderParam_.load(std::memory_order_relaxed);
        configure(static_cast<float>(nextSr), hq);
    }
}

void BloomMaxProModule::reset() {
    bool hq = hqRenderModeParam_.load(std::memory_order_relaxed) ||
              offlineRenderParam_.load(std::memory_order_relaxed);
    configure(static_cast<float>(std::max(8000, sampleRate_)), hq);
    publishNeutralTelemetry();
}

void BloomMaxProModule::setBypass(bool bypass) {
    DspModule::setBypass(bypass);
    bypassParam_.store(bypass, std::memory_order_release);
    if (bypass) {
        publishNeutralTelemetry();
    }
}

void BloomMaxProModule::setOfflineRenderMode(bool offline) noexcept {
    offlineRenderParam_.store(offline, std::memory_order_release);
}

void BloomMaxProModule::setParams(
    float amount,
    float squash,
    float tilt,
    float transientFocus,
    float targetBlend,
    float biasLow,
    float biasLoMid,
    float biasHiMid,
    float biasHigh,
    bool hqRenderMode
) noexcept {
    amountParam_.store(clampf(amount, 0.0f, 1.0f), std::memory_order_relaxed);
    squashParam_.store(clampf(squash, 0.0f, 1.0f), std::memory_order_relaxed);
    tiltParam_.store(clampf(tilt, -1.0f, 1.0f), std::memory_order_relaxed);
    transientFocusParam_.store(clampf(transientFocus, 0.0f, 1.0f), std::memory_order_relaxed);
    targetBlendParam_.store(clampf(targetBlend, 0.0f, 1.0f), std::memory_order_relaxed);
    biasLowParam_.store(clampf(biasLow, -1.0f, 1.0f), std::memory_order_relaxed);
    biasLoMidParam_.store(clampf(biasLoMid, -1.0f, 1.0f), std::memory_order_relaxed);
    biasHiMidParam_.store(clampf(biasHiMid, -1.0f, 1.0f), std::memory_order_relaxed);
    biasHighParam_.store(clampf(biasHigh, -1.0f, 1.0f), std::memory_order_relaxed);
    hqRenderModeParam_.store(hqRenderMode, std::memory_order_release);
}

void BloomMaxProModule::radix2Fft(
    int fftSize,
    std::array<float, kMaxFftSize>& real,
    std::array<float, kMaxFftSize>& imag,
    bool inverse
) const noexcept {
    const uint16_t* bitRev = (fftSize == 2048) ? bitRev2048_.data() : bitRev1024_.data();
    const float* twCos = (fftSize == 2048) ? twCos2048_.data() : twCos1024_.data();
    const float* twSin = (fftSize == 2048) ? twSin2048_.data() : twSin1024_.data();

    for (int i = 0; i < fftSize; ++i) {
        int j = static_cast<int>(bitRev[i]);
        if (i < j) {
            std::swap(real[i], real[j]);
            std::swap(imag[i], imag[j]);
        }
    }

    const float sinSign = inverse ? -1.0f : 1.0f;
    for (int len = 2; len <= fftSize; len <<= 1) {
        int halfLen = len >> 1;
        int step = fftSize / len;
        for (int start = 0; start < fftSize; start += len) {
            for (int k = 0; k < halfLen; ++k) {
                int twIdx = k * step;
                float wr = twCos[twIdx];
                float wi = twSin[twIdx] * sinSign;
                int evenIdx = start + k;
                int oddIdx = evenIdx + halfLen;
                float tr = wr * real[oddIdx] - wi * imag[oddIdx];
                float ti = wr * imag[oddIdx] + wi * real[oddIdx];
                real[oddIdx] = real[evenIdx] - tr;
                imag[oddIdx] = imag[evenIdx] - ti;
                real[evenIdx] += tr;
                imag[evenIdx] += ti;
            }
        }
    }

    if (inverse) {
        const float invN = 1.0f / static_cast<float>(fftSize);
        for (int i = 0; i < fftSize; ++i) {
            real[i] *= invN;
            imag[i] *= invN;
        }
    }
}

void BloomMaxProModule::processStftHop(const BloomMaxProState& st) noexcept {
    const int n = fftSize_;
    const int mask = n - 1;
    const float* win = (n == 2048) ? win2048_.data() : win1024_.data();
    const float synthScale = (n == 2048) ? 0.5f : 1.0f; // 75% overlap sum=2 -> 0.5; 50% overlap sum=1 -> 1.0

    // Window & load stereo hop into FFT work buffers
    for (int i = 0; i < n; ++i) {
        int idx = (ringWritePos_ + i) & mask;
        float w = win[i];
        workRealL_[i] = inRingL_[idx] * w;
        workImagL_[i] = 0.0f;
        workRealR_[i] = inRingR_[idx] * w;
        workImagR_[i] = 0.0f;
    }

    radix2Fft(n, workRealL_, workImagL_, false);
    radix2Fft(n, workRealR_, workImagR_, false);

    // Check if region bias or tilt parameters changed since LUT build
    if (lutDirty_ ||
        st.tilt != cachedTilt_ ||
        st.biasLow != cachedBiasLow_ ||
        st.biasLoMid != cachedBiasLoMid_ ||
        st.biasHiMid != cachedBiasHiMid_ ||
        st.biasHigh != cachedBiasHigh_) {
        cachedTilt_ = st.tilt;
        cachedBiasLow_ = st.biasLow;
        cachedBiasLoMid_ = st.biasLoMid;
        cachedBiasHiMid_ = st.biasHiMid;
        cachedBiasHigh_ = st.biasHigh;
        for (int b = 0; b < numBins_; ++b) {
            float f = binFreqs_[b];
            biasTiltLut_[b] = computeRegionBias(f) * computeTilt(f);
        }
        lutDirty_ = false;
    }

    // Normalized stereo-linked magnitude spectrum (level consistent between 1024 & 2048 FFT)
    const float magNorm = 2.0f / static_cast<float>(n);
    float frameAudibleSum = 0.0f;
    float inEnergy = kEpsilon;

    for (int b = 0; b < numBins_; ++b) {
        float reL = workRealL_[b] * magNorm;
        float imL = workImagL_[b] * magNorm;
        float reR = workRealR_[b] * magNorm;
        float imR = workImagR_[b] * magNorm;
        float m2 = 0.5f * (reL * reL + imL * imL + reR * reR + imR * imR);
        float m = std::max(std::sqrt(m2), kEpsilon);
        magScratch_[b] = m;
        inEnergy += m * m;
        if (b >= audibleBinStart_ && b <= audibleBinEnd_) {
            frameAudibleSum += m;
        }
    }

    // Seed envelopes directly from actual initial magnitudes so silent bins hold zero phantom energy
    if (!firstSignalSeen_ && frameAudibleSum > 1e-5f) {
        for (int b = 0; b < numBins_; ++b) {
            float m = std::max(magScratch_[b], kEpsilon);
            fastEnv_[b] = m;
            slowEnv_[b] = m;
            selfMemory_[b] = m;
        }
        firstSignalSeen_ = true;
    }

    const float aFastAtk = coeffFromMs(4.0f);
    const float aFastRel = coeffFromMs(35.0f);
    const float aSlowAtk = coeffFromMs(28.0f);
    const float aSlowRel = coeffFromMs(180.0f);
    const float aMemory  = coeffFromMs(1800.0f);

    float dotSS = kEpsilon;
    float dotSR = kEpsilon;
    for (int b = 0; b < numBins_; ++b) {
        float mag = magScratch_[b];
        float cFast = (mag > fastEnv_[b]) ? aFastAtk : aFastRel;
        float cSlow = (mag > slowEnv_[b]) ? aSlowAtk : aSlowRel;

        fastEnv_[b] = cFast * fastEnv_[b] + (1.0f - cFast) * mag;
        slowEnv_[b] = cSlow * slowEnv_[b] + (1.0f - cSlow) * mag;
        selfMemory_[b] = aMemory * selfMemory_[b] + (1.0f - aMemory) * slowEnv_[b];

        if (b >= audibleBinStart_ && b <= audibleBinEnd_) {
            float s = slowEnv_[b];
            dotSS += s * s;
            dotSR += s * referenceCurve_[b];
        }
    }

    // Level-invariant least-squares spectral projection (works equally on sparse tones and full dense mixes)
    const float refLevelScale = std::max(dotSS / std::max(dotSR, kEpsilon), kEpsilon);

    const float noiseFloor = std::max(kEpsilon * 100.0f, refLevelScale * 0.025f);
    const float invRefScale = 1.0f / std::max(refLevelScale, kEpsilon);

    float transientSum = 0.0f;
    float gainSum = 0.0f;
    float gainWeightSum = 0.0f;

    for (int b = 0; b < numBins_; ++b) {
        float slowVal = std::max(slowEnv_[b], kEpsilon);
        float transRatio = std::max(0.0f, (fastEnv_[b] - slowVal) / slowVal);
        transientSum += std::min(transRatio, 2.0f);

        float activeMag = slowVal + st.transientFocus * (fastEnv_[b] - slowVal);

        float refScaled = referenceCurve_[b] * refLevelScale;
        float targetBase = refScaled + st.targetBlend * (selfMemory_[b] - refScaled);
        float targetShaped = targetBase * biasTiltLut_[b];

        float activity = smoothstep(noiseFloor * 0.25f, noiseFloor * 4.0f, activeMag);
        float ratioActive = targetShaped / std::max(activeMag, noiseFloor * 0.25f);
        if (std::fabs(ratioActive - 1.0f) < 0.02f) {
            ratioActive = 1.0f;
        }

        float ratio = biasTiltLut_[b] + activity * (ratioActive - biasTiltLut_[b]);
        float g = 1.0f + st.amount * (ratio - 1.0f);
        g = clampf(g, 0.35f, 2.82f);
        rawGainsScratch_[b] = g;

        float wBin = 0.001f + activity * (activeMag * invRefScale);
        gainSum += g * wBin;
        gainWeightSum += wBin;
    }
    rawGainsScratch_[0] = 1.0f; // Keep DC neutral

    // Non-linear spectral variance compression (SQUASH)
    if (st.squash > 0.001f) {
        float avgGain = gainSum / std::max(gainWeightSum, kEpsilon);
        for (int b = 1; b < numBins_; ++b) {
            float delta = rawGainsScratch_[b] - avgGain;
            float squashedDelta = delta / (1.0f + st.squash * 3.0f * std::fabs(delta));
            rawGainsScratch_[b] = avgGain + squashedDelta;
        }
    }

    // Energy-weighted spatial smoothing across neighboring bins (prevents sidelobe skirts from distorting tonal bins)
    const int radius = st.hqRenderMode ? 4 : 2;
    spatialGainsScratch_[0] = 1.0f;
    for (int b = 1; b < numBins_; ++b) {
        int lo = std::max(1, b - radius);
        int hi = std::min(numBins_ - 1, b + radius);
        float acc = 0.0f;
        float wSum = 0.0f;
        for (int k = lo; k <= hi; ++k) {
            float binWeight = (noiseFloor * 0.25f) + slowEnv_[k];
            float w = static_cast<float>((radius + 1) - std::abs(k - b)) * binWeight;
            acc += rawGainsScratch_[k] * w;
            wSum += w;
        }
        spatialGainsScratch_[b] = (wSum > 0.0f) ? (acc / wSum) : rawGainsScratch_[b];
    }

    // Temporal smoothing & post-gain energy measurement
    const float smoothFactor = st.hqRenderMode ? 0.45f : 0.35f;
    float outEnergy = kEpsilon;
    for (int b = 0; b < numBins_; ++b) {
        prevGain_[b] = prevGain_[b] + smoothFactor * (spatialGainsScratch_[b] - prevGain_[b]);
        float magAfter = magScratch_[b] * prevGain_[b];
        outEnergy += magAfter * magAfter;
    }

    // Automatic perceptual energy compensation (60 ms)
    float rawComp = clampf(std::sqrt(inEnergy / std::max(outEnergy, kEpsilon)), 0.5f, 2.0f);
    float compAlpha = coeffFromMs(60.0f);
    smoothedCompGain_ = compAlpha * smoothedCompGain_ + (1.0f - compAlpha) * rawComp;

    for (int b = 0; b < numBins_; ++b) {
        outBinGains_[b] = clampf(prevGain_[b] * smoothedCompGain_, 0.25f, 3.2f);
    }
    outBinGains_[0] = 1.0f;

    // Apply zero-phase real spectral multiplier with Hermitian symmetry
    workRealL_[0] *= outBinGains_[0];
    workImagL_[0] *= outBinGains_[0];
    workRealR_[0] *= outBinGains_[0];
    workImagR_[0] *= outBinGains_[0];

    const int nyqBin = n >> 1;
    for (int b = 1; b < nyqBin; ++b) {
        float g = outBinGains_[b];
        int sym = n - b;
        workRealL_[b] *= g;
        workImagL_[b] *= g;
        workRealL_[sym] *= g;
        workImagL_[sym] *= g;

        workRealR_[b] *= g;
        workImagR_[b] *= g;
        workRealR_[sym] *= g;
        workImagR_[sym] *= g;
    }
    workRealL_[nyqBin] *= outBinGains_[nyqBin];
    workImagL_[nyqBin] *= outBinGains_[nyqBin];
    workRealR_[nyqBin] *= outBinGains_[nyqBin];
    workImagR_[nyqBin] *= outBinGains_[nyqBin];

    radix2Fft(n, workRealL_, workImagL_, true);
    radix2Fft(n, workRealR_, workImagR_, true);

    // Overlap-add into circular output buffer
    for (int i = 0; i < n; ++i) {
        int idx = (ringWritePos_ + i) & mask;
        float w = win[i] * synthScale;
        outOlaL_[idx] += workRealL_[i] * w;
        outOlaR_[idx] += workRealR_[i] * w;
    }

    float avgTrans = transientSum / static_cast<float>(std::max(numBins_, 1));
    publishTelemetry(numBins_, smoothedCompGain_, avgTrans);
}

void BloomMaxProModule::publishTelemetry(int numBins, float compGain, float avgTrans) noexcept {
    for (int i = 0; i < kTelemetryPoints; ++i) {
        int binIdx = std::min(teleBinMap_[i], numBins - 1);
        float g = std::max(outBinGains_[binIdx], kEpsilon);
        float db = clampf(20.0f * std::log10(g), -12.0f, 12.0f);
        teleGainCurveDb_[i].store(db, std::memory_order_relaxed);
    }
    float energyDb = 20.0f * std::log10(std::max(compGain, kEpsilon));
    teleEnergyDeltaDb_.store(clampf(energyDb, -12.0f, 12.0f), std::memory_order_relaxed);
    teleTransientActivity_.store(clampf(avgTrans, 0.0f, 1.0f), std::memory_order_relaxed);
}

void BloomMaxProModule::publishNeutralTelemetry() noexcept {
    for (int i = 0; i < kTelemetryPoints; ++i) {
        teleGainCurveDb_[i].store(0.0f, std::memory_order_relaxed);
    }
    teleEnergyDeltaDb_.store(0.0f, std::memory_order_relaxed);
    teleTransientActivity_.store(0.0f, std::memory_order_relaxed);
}

void BloomMaxProModule::process(float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0) return;

    if (bypass_ || bypassParam_.load(std::memory_order_acquire)) {
        return;
    }

    const bool wantHq = hqRenderModeParam_.load(std::memory_order_acquire) ||
                        offlineRenderParam_.load(std::memory_order_acquire);
    if (wantHq != activeHq_) {
        configure(srFloat_, wantHq);
    }

    BloomMaxProState st{};
    st.amount = amountParam_.load(std::memory_order_relaxed);
    st.squash = squashParam_.load(std::memory_order_relaxed);
    st.tilt = tiltParam_.load(std::memory_order_relaxed);
    st.transientFocus = transientFocusParam_.load(std::memory_order_relaxed);
    st.targetBlend = targetBlendParam_.load(std::memory_order_relaxed);
    st.biasLow = biasLowParam_.load(std::memory_order_relaxed);
    st.biasLoMid = biasLoMidParam_.load(std::memory_order_relaxed);
    st.biasHiMid = biasHiMidParam_.load(std::memory_order_relaxed);
    st.biasHigh = biasHighParam_.load(std::memory_order_relaxed);
    st.hqRenderMode = wantHq;
    st.bypass = false;

    const int mask = fftSize_ - 1;
    for (int f = 0; f < numFrames; ++f) {
        float inL = sanitizeSample(buffer[f * 2]);
        float inR = sanitizeSample(buffer[f * 2 + 1]);

        inRingL_[ringWritePos_] = inL;
        inRingR_[ringWritePos_] = inR;

        float outL = sanitizeSample(outOlaL_[ringWritePos_]);
        float outR = sanitizeSample(outOlaR_[ringWritePos_]);
        outOlaL_[ringWritePos_] = 0.0f;
        outOlaR_[ringWritePos_] = 0.0f;

        buffer[f * 2] = outL;
        buffer[f * 2 + 1] = outR;

        ringWritePos_ = (ringWritePos_ + 1) & mask;
        ++hopCounter_;
        if (hopCounter_ >= hopSize_) {
            hopCounter_ = 0;
            processStftHop(st);
        }
    }
}

void BloomMaxProModule::getTelemetry(
    float* outGainCurveDb,
    int numPoints,
    float& outEnergyDeltaDb,
    float& outTransientActivity
) const noexcept {
    if (outGainCurveDb && numPoints > 0) {
        int cnt = std::min(numPoints, kTelemetryPoints);
        for (int i = 0; i < cnt; ++i) {
            outGainCurveDb[i] = teleGainCurveDb_[i].load(std::memory_order_relaxed);
        }
        for (int i = cnt; i < numPoints; ++i) {
            outGainCurveDb[i] = 0.0f;
        }
    }
    outEnergyDeltaDb = teleEnergyDeltaDb_.load(std::memory_order_relaxed);
    outTransientActivity = teleTransientActivity_.load(std::memory_order_relaxed);
}
