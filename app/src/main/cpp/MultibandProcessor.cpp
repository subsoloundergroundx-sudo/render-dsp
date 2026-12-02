#include "MultibandProcessor.h"
#include <cmath>
#include <algorithm>
#include <numbers>

// ============================================================================
// 1. LINKWITZ-RILEY 4TH ORDER (LR4) BIQUAD & CROSSOVER IMPLEMENTATION
// ============================================================================

void LR4Biquad::setLowpass(float cutoffHz, float sampleRate) {
    if (sampleRate <= 0.0f) sampleRate = 48000.0f;
    float normCutoff = std::clamp(cutoffHz / sampleRate, 0.0001f, 0.499f);
    float omega = 2.0f * static_cast<float>(M_PI) * normCutoff;
    float sn = std::sin(omega);
    float cs = std::cos(omega);
    float alpha = sn / (2.0f * 0.70710678f); // Q = 1/sqrt(2) for Butterworth

    float a0 = 1.0f + alpha;
    b0_ = ((1.0f - cs) * 0.5f) / a0;
    b1_ = (1.0f - cs) / a0;
    b2_ = ((1.0f - cs) * 0.5f) / a0;
    a1_ = (-2.0f * cs) / a0;
    a2_ = (1.0f - alpha) / a0;
}

void LR4Biquad::setHighpass(float cutoffHz, float sampleRate) {
    if (sampleRate <= 0.0f) sampleRate = 48000.0f;
    float normCutoff = std::clamp(cutoffHz / sampleRate, 0.0001f, 0.499f);
    float omega = 2.0f * static_cast<float>(M_PI) * normCutoff;
    float sn = std::sin(omega);
    float cs = std::cos(omega);
    float alpha = sn / (2.0f * 0.70710678f); // Q = 1/sqrt(2)

    float a0 = 1.0f + alpha;
    b0_ = ((1.0f + cs) * 0.5f) / a0;
    b1_ = (-(1.0f + cs)) / a0;
    b2_ = ((1.0f + cs) * 0.5f) / a0;
    a1_ = (-2.0f * cs) / a0;
    a2_ = (1.0f - alpha) / a0;
}

void LR4Biquad::reset() {
    x1_ = x2_ = y1_ = y2_ = 0.0f;
}

void LR4FilterStereo::setLowpass(float cutoffHz, float sampleRate) {
    biquad1L_.setLowpass(cutoffHz, sampleRate);
    biquad2L_.setLowpass(cutoffHz, sampleRate);
    biquad1R_.setLowpass(cutoffHz, sampleRate);
    biquad2R_.setLowpass(cutoffHz, sampleRate);
}

void LR4FilterStereo::setHighpass(float cutoffHz, float sampleRate) {
    biquad1L_.setHighpass(cutoffHz, sampleRate);
    biquad2L_.setHighpass(cutoffHz, sampleRate);
    biquad1R_.setHighpass(cutoffHz, sampleRate);
    biquad2R_.setHighpass(cutoffHz, sampleRate);
}

void LR4FilterStereo::reset() {
    biquad1L_.reset();
    biquad2L_.reset();
    biquad1R_.reset();
    biquad2R_.reset();
}

void LR4Crossover::init(int sampleRate, float lowMidHz, float midHighHz) {
    sampleRate_ = sampleRate > 0 ? sampleRate : 48000;
    setCrossoverFrequencies(lowMidHz, midHighHz, sampleRate_);
    reset();
}

void LR4Crossover::reset() {
    lpLow_.reset();
    hpLow_.reset();
    lpMid_.reset();
    hpMid_.reset();
}

void LR4Crossover::setCrossoverFrequencies(float lowMidHz, float midHighHz, int sampleRate) {
    sampleRate_ = sampleRate > 0 ? sampleRate : 48000;
    lowMidHz_ = std::clamp(lowMidHz, 40.0f, 1500.0f);
    midHighHz_ = std::clamp(midHighHz, lowMidHz_ + 100.0f, 18000.0f);

    lpLow_.setLowpass(lowMidHz_, static_cast<float>(sampleRate_));
    hpLow_.setHighpass(lowMidHz_, static_cast<float>(sampleRate_));
    lpMid_.setLowpass(midHighHz_, static_cast<float>(sampleRate_));
    hpMid_.setHighpass(midHighHz_, static_cast<float>(sampleRate_));
}

void LR4Crossover::processStereoSample(
    float inL, float inR,
    float& lowL, float& lowR,
    float& midL, float& midR,
    float& highL, float& highR
) {
    // 1. Split at lowMidHz
    lpLow_.processStereo(inL, inR, lowL, lowR);

    float aboveLowL = 0.0f, aboveLowR = 0.0f;
    hpLow_.processStereo(inL, inR, aboveLowL, aboveLowR);

    // 2. Split remainder at midHighHz
    lpMid_.processStereo(aboveLowL, aboveLowR, midL, midR);
    hpMid_.processStereo(aboveLowL, aboveLowR, highL, highR);
}

// ============================================================================
// 2. LINEAR PHASE FIR CROSSOVER
// ============================================================================

LinearPhaseCrossover::LinearPhaseCrossover(int numTaps)
    : numTaps_(numTaps | 1), sampleRate_(48000), lowMidCutoff_(250.0f), midHighCutoff_(3500.0f) {
    firLowCoeffs_.resize(numTaps_, 0.0f);
    firHighCoeffs_.resize(numTaps_, 0.0f);
    historyL_.resize(numTaps_, 0.0f);
    historyR_.resize(numTaps_, 0.0f);
    designFilters();
}

void LinearPhaseCrossover::init(int numTaps, int sampleRate, float lowMidHz, float midHighHz) {
    numTaps_ = numTaps | 1; // force odd length for linear phase symmetric kernel
    sampleRate_ = sampleRate > 0 ? sampleRate : 48000;
    lowMidCutoff_ = std::clamp(lowMidHz, 40.0f, 1500.0f);
    midHighCutoff_ = std::clamp(midHighHz, lowMidCutoff_ + 100.0f, 18000.0f);

    firLowCoeffs_.assign(numTaps_, 0.0f);
    firHighCoeffs_.assign(numTaps_, 0.0f);
    historyL_.assign(numTaps_, 0.0f);
    historyR_.assign(numTaps_, 0.0f);
    head_ = 0;
    designFilters();
}

void LinearPhaseCrossover::reset() {
    std::fill(historyL_.begin(), historyL_.end(), 0.0f);
    std::fill(historyR_.begin(), historyR_.end(), 0.0f);
    head_ = 0;
}

void LinearPhaseCrossover::setCrossoverFrequencies(float lowMidHz, float midHighHz, int sampleRate) {
    lowMidCutoff_ = std::clamp(lowMidHz, 40.0f, 1500.0f);
    midHighCutoff_ = std::clamp(midHighHz, lowMidCutoff_ + 100.0f, 18000.0f);
    sampleRate_ = sampleRate > 0 ? sampleRate : 48000;
    designFilters();
}

void LinearPhaseCrossover::designFilters() {
    int N = numTaps_;
    int M = (N - 1) / 2;
    float fs = static_cast<float>(sampleRate_);
    float fcLow = lowMidCutoff_ / fs;
    float fcHigh = midHighCutoff_ / fs;

    float sumLow = 0.0f;
    float sumHigh = 0.0f;

    for (int n = 0; n < N; ++n) {
        float hann = 0.5f * (1.0f - std::cos(2.0f * static_cast<float>(M_PI) * n / (N - 1)));
        int k = n - M;

        // Sinc Lowpass
        float hLow = (k == 0) ? (2.0f * fcLow) : std::sin(2.0f * static_cast<float>(M_PI) * fcLow * k) / (static_cast<float>(M_PI) * k);
        hLow *= hann;
        firLowCoeffs_[n] = hLow;
        sumLow += hLow;

        // Sinc Highpass
        float hHigh = (k == 0) ? (1.0f - 2.0f * fcHigh) : -std::sin(2.0f * static_cast<float>(M_PI) * fcHigh * k) / (static_cast<float>(M_PI) * k);
        hHigh *= hann;
        firHighCoeffs_[n] = hHigh;
        sumHigh += hHigh;
    }

    if (sumLow > 1e-6f) {
        for (int n = 0; n < N; ++n) firLowCoeffs_[n] /= sumLow;
    }
    if (sumHigh > 1e-6f) {
        for (int n = 0; n < N; ++n) firHighCoeffs_[n] /= sumHigh;
    }
}

void LinearPhaseCrossover::processStereoSample(
    float inL, float inR,
    float& lowL, float& lowR,
    float& midL, float& midR,
    float& highL, float& highR
) {
    historyL_[head_] = inL;
    historyR_[head_] = inR;

    int N = numTaps_;
    int M = (N - 1) / 2;
    float accLowL = 0.0f, accLowR = 0.0f;
    float accHighL = 0.0f, accHighR = 0.0f;

    for (int i = 0; i < N; ++i) {
        int idx = (head_ - i + N) % N;
        float cLow = firLowCoeffs_[i];
        float cHigh = firHighCoeffs_[i];

        accLowL += cLow * historyL_[idx];
        accLowR += cLow * historyR_[idx];
        accHighL += cHigh * historyL_[idx];
        accHighR += cHigh * historyR_[idx];
    }

    int centerIdx = (head_ - M + N) % N;
    float centerL = historyL_[centerIdx];
    float centerR = historyR_[centerIdx];

    lowL = accLowL;
    lowR = accLowR;
    highL = accHighL;
    highR = accHighR;

    // Mid is complementary: Mid = Delay(Center) - Low - High
    midL = centerL - lowL - highL;
    midR = centerR - lowR - highR;

    head_ = (head_ + 1) % N;
}

// ============================================================================
// 3. BAND PROCESSOR IMPLEMENTATION (SATURATION, DYNAMICS, PER-BAND CONTROLS)
// ============================================================================

// Fast Real-Time DSP Math Helpers (Zero libm calls in per-sample loop)
namespace {
    inline float fastTanh(float x) {
        if (x > 3.0f) return 1.0f;
        if (x < -3.0f) return -1.0f;
        float x2 = x * x;
        return x * (27.0f + x2) / (27.0f + 9.0f * x2);
    }

    inline float fastInvSqrt(float x) {
        if (x <= 1e-6f) return 1.0f;
        return 1.0f / std::sqrt(x); // Note: scalar sqrtf compiles to single VSQRT on ARMv8/NEON
    }

    inline float fastLog2(float val) {
        union { float f; uint32_t i; } vx = { val };
        float y = static_cast<float>(vx.i) * 1.1920928955078125e-7f;
        return y - 126.94269504f;
    }

    inline float fastExp2(float p) {
        float offset = (p < 0.0f) ? 1.0f : 0.0f;
        float clipp = (p < -126.0f) ? -126.0f : p;
        int w = static_cast<int>(clipp);
        float z = clipp - w + offset;
        union { uint32_t i; float f; } v = {
            static_cast<uint32_t>((1 << 23) * (clipp + 121.2740575f + 27.7280233f / (4.84252568f - z) - 1.49012907f * z))
        };
        return v.f;
    }

    inline float fastLinToDb(float lin) {
        return 6.0205999f * fastLog2(std::max(lin, 1e-6f));
    }

    inline float fastDbToLin(float db) {
        return fastExp2(db * 0.1660964047f); // db / 6.0205999
    }
}

BandProcessor::BandProcessor() {
    std::memset(grainBufferL_, 0, sizeof(grainBufferL_));
    std::memset(grainBufferR_, 0, sizeof(grainBufferR_));
    reset();
}

void BandProcessor::setSampleRate(int sampleRate) {
    sampleRate_ = sampleRate > 0 ? sampleRate : 48000;
    grainSize_ = std::clamp(sampleRate_ * 0.020f, 128.0f, static_cast<float>(MAX_GRAIN_BUFFER - 1));
    updateCoefficients();
    reset();
}

void BandProcessor::reset() {
    std::memset(grainBufferL_, 0, sizeof(grainBufferL_));
    std::memset(grainBufferR_, 0, sizeof(grainBufferR_));
    grainWritePos_ = 0;
    grainPhase1_ = 0.0f;
    grainPhase2_ = 0.5f;
    lfoPhase_ = 0.0f;
    crunchSampleHoldCounter_ = 0;
    crunchHoldL_ = 0.0f;
    crunchHoldR_ = 0.0f;
    envelope_ = 0.0f;
    hysteresisL_ = 0.0f;
    hysteresisR_ = 0.0f;
    bumpLpL_ = 0.0f;
    bumpLpR_ = 0.0f;
    silkLpL_ = 0.0f;
    silkLpR_ = 0.0f;
    dcX1L_ = dcY1L_ = 0.0f;
    dcX1R_ = dcY1R_ = 0.0f;
    filter404F_.reset();
    smoothDrive_ = drive_.load(std::memory_order_relaxed);
    smoothTapeColor_ = tapeColor_.load(std::memory_order_relaxed);
    smoothMix_ = mixValue_.load(std::memory_order_relaxed);
}

void BandProcessor::updateCoefficients() {
    float fs = static_cast<float>(sampleRate_ > 0 ? sampleRate_ : 48000);
    float attSec = std::max(0.0001f, attackMs_.load(std::memory_order_relaxed) * 0.001f);
    float relSec = std::max(0.001f, releaseMs_.load(std::memory_order_relaxed) * 0.001f);
    attackCoeff_ = std::exp(-1.0f / (attSec * fs));
    releaseCoeff_ = std::exp(-1.0f / (relSec * fs));

    // Precompute Magnetic Reel Speed (7.5 / 15 / 30 IPS) head-bump & HF silk filter coefficients
    auto onePoleAlpha = [fs](float hz) {
        return 1.0f - std::exp(-2.0f * static_cast<float>(M_PI) * std::min(hz, fs * 0.45f) / fs);
    };
    alphaBump_[0] = onePoleAlpha(110.0f);  // 7.5 IPS: deeper/wider low bump
    alphaBump_[1] = onePoleAlpha(85.0f);   // 15 IPS: tight punchy bump
    alphaBump_[2] = onePoleAlpha(62.0f);   // 30 IPS: sub weight only

    alphaSilk_[0] = onePoleAlpha(5200.0f);  // 7.5 IPS: warm vintage HF roll-off
    alphaSilk_[1] = onePoleAlpha(9200.0f);  // 15 IPS: classic analog silk
    alphaSilk_[2] = onePoleAlpha(14500.0f); // 30 IPS: extended studio air

    alphaDc_ = std::exp(-2.0f * static_cast<float>(M_PI) * 18.0f / fs);
    alphaParam_ = 1.0f - std::exp(-1.0f / (0.012f * fs)); // ~12ms smooth control interpolation
}

void BandProcessor::StateVariable404F::processStereo(
    float inL, float inR, float& outL, float& outR, float sampleRate, float intensity
) {
    float f = std::clamp(0.05f + intensity * 0.25f, 0.02f, 0.45f);
    float q = 1.0f / (0.8f + intensity * 1.5f);

    // SVF Left
    float hpL = inL - s1_L * q - s2_L;
    float bpL = hpL * f + s1_L;
    float lpL = bpL * f + s2_L;
    s1_L = bpL; s2_L = lpL;

    // SVF Right
    float hpR = inR - s1_R * q - s2_R;
    float bpR = hpR * f + s1_R;
    float lpR = bpR * f + s2_R;
    s1_R = bpR; s2_R = lpR;

    outL = lpL * 0.7f + bpL * (0.3f + intensity * 0.4f);
    outR = lpR * 0.7f + bpR * (0.3f + intensity * 0.4f);
}

void BandProcessor::applyTapeColorContour(
    float& sL, float& sR, float tapeColor, int reelSpeed, float driveAmt
) {
    int spd = std::clamp(reelSpeed, 0, 2);
    float aBump = alphaBump_[spd];
    float aSilk = alphaSilk_[spd];

    bumpLpL_ += aBump * (sL - bumpLpL_);
    bumpLpR_ += aBump * (sR - bumpLpR_);
    silkLpL_ += aSilk * (sL - silkLpL_);
    silkLpR_ += aSilk * (sR - silkLpR_);

    // Vintage color (< 0): reinforces low head-bump warmth and softens HF harshness (tape self-erasure)
    // Modern/Focus color (> 0): gently lifts upper harmonics / focus and tightens low-end mud
    float vintageAmt = std::max(0.0f, -tapeColor);
    float focusAmt = std::max(0.0f, tapeColor);

    float headBumpGain = (0.10f * driveAmt + 0.16f * vintageAmt) * (spd == 0 ? 1.15f : (spd == 1 ? 1.0f : 0.75f));
    float hfFocusGain = 0.24f * focusAmt;
    float hfRollMix = vintageAmt * 0.42f;

    float baseL = sL * (1.0f - hfRollMix) + silkLpL_ * hfRollMix;
    float baseR = sR * (1.0f - hfRollMix) + silkLpR_ * hfRollMix;

    float airL = sL - silkLpL_;
    float airR = sR - silkLpR_;

    sL = baseL + bumpLpL_ * headBumpGain + airL * hfFocusGain - bumpLpL_ * (0.08f * focusAmt);
    sR = baseR + bumpLpR_ * headBumpGain + airR * hfFocusGain - bumpLpR_ * (0.08f * focusAmt);
}

void BandProcessor::applySaturation(
    float inL, float inR, float& outL, float& outR, int satType, float intensity, float tapeColor, int reelSpeed
) {
    if (intensity <= 0.001f && std::abs(tapeColor) <= 0.005f) {
        outL = inL;
        outR = inR;
        return;
    }

    inL = sanitize(inL);
    inR = sanitize(inR);

    float sL = inL;
    float sR = inR;

    if (intensity > 0.001f) {
        switch (satType) {
            case 0: { // 404F: SP-404 Resonant Vinyl Isolator & Asymmetric Diode Overdrive
                float drive = 1.0f + intensity * 8.5f;
                float xL = inL * drive;
                float xR = inR * drive;

                auto diode = [&](float x) {
                    const float posThresh = 0.38f;
                    const float negThresh = -0.30f;
                    float sat;
                    if (x > posThresh) {
                        float excess = (x - posThresh) / (1.0f - posThresh + 0.001f);
                        sat = posThresh + (1.0f - posThresh) * fastTanh(excess);
                    } else if (x < negThresh) {
                        float excess = (x - negThresh) / (1.0f + negThresh + 0.001f);
                        sat = negThresh + (-1.0f - negThresh) * fastTanh(excess);
                    } else {
                        sat = x;
                    }
                    sat += 0.12f * intensity * (x * x);
                    return sat;
                };

                float satL = diode(xL);
                float satR = diode(xR);
                float fL = satL, fR = satR;
                filter404F_.processStereo(satL, satR, fL, fR, static_cast<float>(sampleRate_), intensity);

                float makeup = fastInvSqrt(1.0f + intensity * 4.0f);
                sL = fL * makeup;
                sR = fR * makeup;
                break;
            }

            case 1: { // Tape: Classic 3rd & 5th Order Harmonic Tape Saturation
                float drive = 1.0f + intensity * 6.5f;
                float xL = inL * drive;
                float xR = inR * drive;

                auto tapePoly = [](float x) {
                    float tx = fastTanh(x * 0.9f);
                    return tx * 1.12f - 0.15f * (tx * tx * tx);
                };

                float makeup = fastInvSqrt(1.0f + intensity * 3.2f);
                sL = tapePoly(xL) * makeup;
                sR = tapePoly(xR) * makeup;
                break;
            }

            case 2: { // Diode: Asymmetric Triode Tube Saturation
                float drive = 1.0f + intensity * 5.5f;
                float xL = inL * drive;
                float xR = inR * drive;

                auto tubeTriode = [&](float x) {
                    float shaped = (x + 0.16f * intensity * x * x) / (1.0f + 0.38f * std::abs(x));
                    return fastTanh(shaped) * 0.98f;
                };

                float makeup = 1.0f / (1.0f + intensity * 1.8f);
                sL = tubeTriode(xL) * makeup;
                sR = tubeTriode(xR) * makeup;
                break;
            }

            case 3: { // Crunch: Wave-Folding
                float drive = 1.0f + intensity * 8.0f;
                float xL = inL * drive;
                float xR = inR * drive;

                auto foldback = [](float x) {
                    int guard = 0;
                    while (std::abs(x) > 1.0f && guard++ < 6) {
                        x = (x > 0.0f) ? (2.0f - x) : (-2.0f - x);
                    }
                    return std::clamp(x, -1.0f, 1.0f);
                };

                float makeup = fastInvSqrt(1.0f + intensity * 4.5f);
                sL = foldback(xL) * makeup;
                sR = foldback(xR) * makeup;
                break;
            }

            case 4: { // MAGN. (Nomad Magnetic Flagship): Asymmetric Hysteresis + Even/Odd Flux + Warm Head Glue
                float drive = 1.0f + intensity * 5.2f;
                float xL = inL * drive;
                float xR = inR * drive;

                // Magnetic flux hysteresis lag (tape remanence memory)
                hysteresisL_ = hysteresisL_ * 0.72f + xL * 0.28f;
                hysteresisR_ = hysteresisR_ * 0.72f + xR * 0.28f;

                auto magneticCore = [&](float x, float hyst) {
                    float bias = 0.085f * intensity * (1.0f + 0.35f * hyst);
                    float y = fastTanh((x + bias) * 0.92f) - fastTanh(bias * 0.92f);
                    // 3rd order tape saturation + subtle 2nd harmonic warmth
                    float y2 = y * y;
                    return (y * 1.06f - 0.11f * y * y2) + 0.05f * intensity * y2;
                };

                float makeup = fastInvSqrt(1.0f + intensity * 2.9f);
                sL = magneticCore(xL, hysteresisL_) * makeup;
                sR = magneticCore(xR, hysteresisR_) * makeup;
                break;
            }

            case 5: { // ATR-102 (1/2" Mastering Velvet): Ultra-clean harmonic polish + wide dynamic headroom
                float drive = 1.0f + intensity * 3.6f;
                float xL = inL * drive;
                float xR = inR * drive;

                auto atrCurve = [](float x) {
                    float ax = std::abs(x);
                    float soft = x / (1.0f + 0.32f * ax + 0.12f * ax * ax);
                    return fastTanh(soft * 1.15f);
                };

                float makeup = fastInvSqrt(1.0f + intensity * 1.95f);
                sL = atrCurve(xL) * makeup;
                sR = atrCurve(xR) * makeup;
                break;
            }

            case 6: { // MTR-90 (2" Punch Analog): Thick magnetic body + punchy transient compression
                float drive = 1.0f + intensity * 5.8f;
                float xL = inL * drive;
                float xR = inR * drive;

                hysteresisL_ = hysteresisL_ * 0.65f + xL * 0.35f;
                hysteresisR_ = hysteresisR_ * 0.65f + xR * 0.35f;

                auto mtrCurve = [&](float x, float hyst) {
                    float flux = x + 0.12f * intensity * hyst;
                    float tx = fastTanh(flux * 0.95f);
                    return tx * 1.08f - 0.14f * tx * tx * tx + 0.06f * intensity * tx * tx;
                };

                float makeup = fastInvSqrt(1.0f + intensity * 3.1f);
                sL = mtrCurve(xL, hysteresisL_) * makeup;
                sR = mtrCurve(xR, hysteresisR_) * makeup;
                break;
            }

            case 7: { // A800 / A80 (Swiss Vintage Tape): Creamy 2nd-order saturation + smooth warm knee
                float drive = 1.0f + intensity * 4.8f;
                float xL = inL * drive;
                float xR = inR * drive;

                auto studerCurve = [&](float x) {
                    float pos = x > 0.0f ? fastTanh(x * 1.05f) : fastTanh(x * 0.88f);
                    return pos + 0.09f * intensity * (pos * pos);
                };

                float makeup = fastInvSqrt(1.0f + intensity * 2.5f);
                sL = studerCurve(xL) * makeup;
                sR = studerCurve(xR) * makeup;
                // Gentle natural A800 HF creaminess
                silkLpL_ += alphaSilk_[0] * (sL - silkLpL_);
                silkLpR_ += alphaSilk_[0] * (sR - silkLpR_);
                sL = sL * 0.78f + silkLpL_ * 0.22f;
                sR = sR * 0.78f + silkLpR_ * 0.22f;
                break;
            }

            case 8: { // MM1200 (Heavy 24-Track Rock Tape): Dense harmonic glue + thick midrange weight
                float drive = 1.0f + intensity * 7.2f;
                float xL = inL * drive;
                float xR = inR * drive;

                auto mmCurve = [&](float x) {
                    float t = fastTanh(x * 1.18f);
                    float t3 = t * t * t;
                    return (t * 1.15f - 0.18f * t3) + 0.08f * intensity * (t * t);
                };

                float makeup = fastInvSqrt(1.0f + intensity * 4.0f);
                sL = mmCurve(xL) * makeup;
                sR = mmCurve(xR) * makeup;
                break;
            }

            case 9: // JH24 (Crisp Studio Focus Tape): Bright harmonic sheen + tight low end
            default: {
                float drive = 1.0f + intensity * 4.5f;
                float xL = inL * drive;
                float xR = inR * drive;

                auto jhCurve = [](float x) {
                    // Odd-leaning crisp harmonic excitation without mud
                    float t = fastTanh(x * 0.85f);
                    return t * 1.05f + 0.08f * (x / (1.0f + x * x));
                };

                float makeup = fastInvSqrt(1.0f + intensity * 2.25f);
                sL = jhCurve(xL) * makeup;
                sR = jhCurve(xR) * makeup;
                break;
            }
        }
    }

    // Apply Magnetic Tape Color & Reel Speed Contour (Head Bump + HF Silk/Focus)
    if (std::abs(tapeColor) > 0.005f || satType >= 4) {
        float effectiveColor = tapeColor;
        // Subtle intrinsic voicing when Magnetic machines are active at neutral color
        if (satType == 7) effectiveColor = std::clamp(tapeColor - 0.15f, -1.0f, 1.0f);
        else if (satType == 9) effectiveColor = std::clamp(tapeColor + 0.18f, -1.0f, 1.0f);
        applyTapeColorContour(sL, sR, effectiveColor, reelSpeed, intensity);
    }

    // Lightweight 1st-order DC blocker to keep asymmetric tube/tape harmonics centered cleanly
    float yL = sL - dcX1L_ + alphaDc_ * dcY1L_;
    dcX1L_ = sL;
    dcY1L_ = sanitize(yL);

    float yR = sR - dcX1R_ + alphaDc_ * dcY1R_;
    dcX1R_ = sR;
    dcY1R_ = sanitize(yR);

    outL = sanitize(yL);
    outR = sanitize(yR);
}

void BandProcessor::applyDynamics(float inL, float inR, float& outL, float& outR, float threshDb, float ratio) {
    if (threshDb >= -0.1f) {
        outL = inL;
        outR = inR;
        return;
    }

    float peak = std::max(std::abs(inL), std::abs(inR));
    if (peak > envelope_) {
        envelope_ = attackCoeff_ * envelope_ + (1.0f - attackCoeff_) * peak;
    } else {
        envelope_ = releaseCoeff_ * envelope_ + (1.0f - releaseCoeff_) * peak;
    }

    float envDb = fastLinToDb(envelope_);

    float gainDb = 0.0f;
    if (envDb > threshDb) {
        gainDb = (threshDb - envDb) * (1.0f - 1.0f / std::max(1.0f, ratio));
    }

    float gainLinear = fastDbToLin(gainDb);
    outL = inL * gainLinear;
    outR = inR * gainLinear;
}

void BandProcessor::processSample(float inL, float inR, float& outL, float& outR) {
    BlockParams p = loadBlockParams();
    processSampleFast(inL, inR, outL, outR, p);
}

void BandProcessor::processSampleFast(float inL, float inR, float& outL, float& outR, const BlockParams& p) {
    if (p.muted) {
        outL = 0.0f;
        outR = 0.0f;
        return;
    }

    if (p.bypassed) {
        outL = inL;
        outR = inR;
        return;
    }

    // Smooth parameter changes per sample (anti-zipper)
    smoothDrive_ += alphaParam_ * (p.drive - smoothDrive_);
    smoothTapeColor_ += alphaParam_ * (p.tapeColor - smoothTapeColor_);
    smoothMix_ += alphaParam_ * (p.mix - smoothMix_);

    float dryL = inL;
    float dryR = inR;

    // 1. Apply Dynamics (Threshold, Ratio, Attack, Release)
    float dynL = inL, dynR = inR;
    applyDynamics(inL, inR, dynL, dynR, p.threshDb, p.ratio);

    // 2. Apply Saturation + Magnetic Tape Color
    float satL = dynL, satR = dynR;
    applySaturation(dynL, dynR, satL, satR, p.satType, smoothDrive_, smoothTapeColor_, p.reelSpeed);

    // 3. Dry/Wet Mix per band
    outL = dryL * (1.0f - smoothMix_) + satL * smoothMix_;
    outR = dryR * (1.0f - smoothMix_) + satR * smoothMix_;
}

// ============================================================================
// 4. MASTER PEAK LIMITER IMPLEMENTATION
// ============================================================================

PeakLimiter::PeakLimiter(float lookaheadMs) {
    std::memset(lookaheadBufL_, 0, sizeof(lookaheadBufL_));
    std::memset(lookaheadBufR_, 0, sizeof(lookaheadBufR_));
    setLookahead(lookaheadMs);
    reset();
}

void PeakLimiter::setSampleRate(int sampleRate) {
    sampleRate_ = sampleRate > 0 ? sampleRate : 48000;
    setRelease(50.0f);
    reset();
}

void PeakLimiter::setCeiling(float ceilingDb) {
    float linear = std::pow(10.0f, std::clamp(ceilingDb, -12.0f, 0.0f) / 20.0f);
    ceilingLinear_.store(linear, std::memory_order_relaxed);
}

void PeakLimiter::setRelease(float releaseMs) {
    float relSec = std::max(0.001f, releaseMs * 0.001f);
    float coeff = std::exp(-1.0f / (relSec * static_cast<float>(sampleRate_)));
    releaseCoeff_.store(coeff, std::memory_order_relaxed);
}

void PeakLimiter::setLookahead(float lookaheadMs) {
    int samples = static_cast<int>(std::clamp(lookaheadMs, 0.0f, 10.0f) * 0.001f * static_cast<float>(sampleRate_));
    lookaheadSamples_ = std::clamp(samples, 0, MAX_LOOKAHEAD - 1);
}

void PeakLimiter::reset() {
    std::memset(lookaheadBufL_, 0, sizeof(lookaheadBufL_));
    std::memset(lookaheadBufR_, 0, sizeof(lookaheadBufR_));
    writePos_ = 0;
    envelope_ = 0.0f;
    lastMinGain_ = 1.0f;
}

void PeakLimiter::processStereoSample(float inL, float inR, float& outL, float& outR) {
    lookaheadBufL_[writePos_] = inL;
    lookaheadBufR_[writePos_] = inR;

    float peak = std::max(std::abs(inL), std::abs(inR));
    if (peak > envelope_) {
        envelope_ = peak;
    } else {
        envelope_ = releaseCoeff_.load(std::memory_order_relaxed) * envelope_;
    }

    float ceiling = ceilingLinear_.load(std::memory_order_relaxed);
    float gain = 1.0f;
    if (envelope_ > ceiling && envelope_ > 1e-6f) {
        gain = ceiling / envelope_;
    }
    if (gain < lastMinGain_) lastMinGain_ = gain;

    int readPos = (writePos_ - lookaheadSamples_ + MAX_LOOKAHEAD) % MAX_LOOKAHEAD;
    outL = std::clamp(lookaheadBufL_[readPos] * gain, -1.0f, 1.0f);
    outR = std::clamp(lookaheadBufR_[readPos] * gain, -1.0f, 1.0f);

    writePos_ = (writePos_ + 1) % MAX_LOOKAHEAD;
}

// ============================================================================
// 5. MULTIBAND PROCESSOR MODULE IMPLEMENTATION
// ============================================================================

MultibandProcessor::MultibandProcessor() {
    std::memset(dryDelayL_, 0, sizeof(dryDelayL_));
    std::memset(dryDelayR_, 0, sizeof(dryDelayR_));
    setSampleRate(48000);
}

void MultibandProcessor::setSampleRate(int sampleRate) {
    if (sampleRate <= 0) sampleRate = 48000;
    sampleRate_ = sampleRate;

    lr4Crossover_.init(sampleRate_, lowMidHz_.load(), midHighHz_.load());
    firCrossover_.init(63, sampleRate_, lowMidHz_.load(), midHighHz_.load());

    lowBand_.setSampleRate(sampleRate_);
    midBand_.setSampleRate(sampleRate_);
    highBand_.setSampleRate(sampleRate_);

    limiter_.setSampleRate(sampleRate_);
    setLookaheadMs(lookaheadMs_.load());
    reset();
}

void MultibandProcessor::setLookaheadMs(float ms) {
    lookaheadMs_.store(std::clamp(ms, 0.0f, 10.0f), std::memory_order_relaxed);
    limiter_.setLookahead(lookaheadMs_.load());
}

void MultibandProcessor::reset() {
    lr4Crossover_.reset();
    firCrossover_.reset();
    lowBand_.reset();
    midBand_.reset();
    highBand_.reset();
    limiter_.reset();
    std::memset(dryDelayL_, 0, sizeof(dryDelayL_));
    std::memset(dryDelayR_, 0, sizeof(dryDelayR_));
    dryWritePos_ = 0;
    limiterGrDb_.store(0.0f, std::memory_order_relaxed);
    lowBand_.setActivity(0.0f);
    midBand_.setActivity(0.0f);
    highBand_.setActivity(0.0f);
}

void MultibandProcessor::setCrossover(float lowMidHz, float midHighHz) {
    lowMidHz_.store(lowMidHz, std::memory_order_relaxed);
    midHighHz_.store(midHighHz, std::memory_order_relaxed);
    lr4Crossover_.setCrossoverFrequencies(lowMidHz, midHighHz, sampleRate_);
    firCrossover_.setCrossoverFrequencies(lowMidHz, midHighHz, sampleRate_);
}

void MultibandProcessor::getTelemetry(float* out4) const {
    if (!out4) return;
    out4[0] = lowBand_.getActivity();
    out4[1] = midBand_.getActivity();
    out4[2] = highBand_.getActivity();
    out4[3] = limiterGrDb_.load(std::memory_order_relaxed);
}

void MultibandProcessor::process(float* buffer, int numFrames) {
    if (isBypassed() || !buffer || numFrames <= 0) return;

    const int mode = crossoverMode_.load(std::memory_order_relaxed);
    const bool limEnabled = enableLimiter_.load(std::memory_order_relaxed);
    const float masterMix = masterMix_.load(std::memory_order_relaxed);

    const bool lowSolo = lowBand_.isSoloed();
    const bool midSolo = midBand_.isSoloed();
    const bool highSolo = highBand_.isSoloed();
    const bool anySolo = lowSolo || midSolo || highSolo;

    const auto lowP = lowBand_.loadBlockParams();
    const auto midP = midBand_.loadBlockParams();
    const auto highP = highBand_.loadBlockParams();

    int totalLatency = (mode == 1) ? firCrossover_.getLatencySamples() + limiter_.getLookaheadSamples() : limiter_.getLookaheadSamples();
    totalLatency = std::clamp(totalLatency, 0, MAX_DELAY - 1);

    float peakLow = 0.0f;
    float peakMid = 0.0f;
    float peakHigh = 0.0f;
    limiter_.resetMinGain();

    for (int i = 0; i < numFrames; ++i) {
        float inL = buffer[2 * i];
        float inR = buffer[2 * i + 1];

        // Dry delay buffer for master wet/dry alignment
        dryDelayL_[dryWritePos_] = inL;
        dryDelayR_[dryWritePos_] = inR;
        int dryReadPos = (dryWritePos_ - totalLatency + MAX_DELAY) % MAX_DELAY;
        float delayedDryL = dryDelayL_[dryReadPos];
        float delayedDryR = dryDelayR_[dryReadPos];
        dryWritePos_ = (dryWritePos_ + 1) % MAX_DELAY;

        // 1. Crossover Split (LR4 or Linear Phase)
        float lowL = 0.0f, lowR = 0.0f;
        float midL = 0.0f, midR = 0.0f;
        float highL = 0.0f, highR = 0.0f;

        if (mode == 1) {
            firCrossover_.processStereoSample(inL, inR, lowL, lowR, midL, midR, highL, highR);
        } else {
            lr4Crossover_.processStereoSample(inL, inR, lowL, lowR, midL, midR, highL, highR);
        }

        // 2. Process each band
        float procLowL = 0.0f, procLowR = 0.0f;
        float procMidL = 0.0f, procMidR = 0.0f;
        float procHighL = 0.0f, procHighR = 0.0f;

        if (!anySolo || lowSolo) {
            lowBand_.processSampleFast(lowL, lowR, procLowL, procLowR, lowP);
            peakLow = std::max(peakLow, std::max(std::abs(procLowL), std::abs(procLowR)));
        }
        if (!anySolo || midSolo) {
            midBand_.processSampleFast(midL, midR, procMidL, procMidR, midP);
            peakMid = std::max(peakMid, std::max(std::abs(procMidL), std::abs(procMidR)));
        }
        if (!anySolo || highSolo) {
            highBand_.processSampleFast(highL, highR, procHighL, procHighR, highP);
            peakHigh = std::max(peakHigh, std::max(std::abs(procHighL), std::abs(procHighR)));
        }

        // 3. Sum processed bands
        float wetL = procLowL + procMidL + procHighL;
        float wetR = procLowR + procMidR + procHighR;

        // 4. Master Peak Limiter
        float limL = wetL, limR = wetR;
        if (limEnabled) {
            limiter_.processStereoSample(wetL, wetR, limL, limR);
        }

        // 5. Master Dry/Wet Blend
        buffer[2 * i] = delayedDryL * (1.0f - masterMix) + limL * masterMix;
        buffer[2 * i + 1] = delayedDryR * (1.0f - masterMix) + limR * masterMix;
    }

    // Update lock-free telemetry once per block
    lowBand_.setActivity(std::clamp(peakLow, 0.0f, 1.0f));
    midBand_.setActivity(std::clamp(peakMid, 0.0f, 1.0f));
    highBand_.setActivity(std::clamp(peakHigh, 0.0f, 1.0f));
    float minG = limiter_.getLastMinGain();
    limiterGrDb_.store(minG < 0.9999f ? fastLinToDb(minG) : 0.0f, std::memory_order_relaxed);
}
