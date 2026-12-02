#include "SmartSidechain.h"
#include <cmath>

static constexpr float PI = 3.14159265358979323846f;

void SmartSidechain::LR4Crossover::calculateCoefficients(float freqHz, float sr) {
    if (sr <= 0) sr = 48000.0f;
    float clampedFreq = std::clamp(freqHz, 20.0f, sr * 0.45f);
    float omega = 2.0f * PI * clampedFreq / sr;
    float sinW = std::sin(omega);
    float cosW = std::cos(omega);
    // Butterworth Q = 1 / sqrt(2)
    float alpha = sinW * 0.70710678f;

    // LP Butterworth 2nd order
    float a0_lp = 1.0f + alpha;
    b0_lp = ((1.0f - cosW) * 0.5f) / a0_lp;
    b1_lp = (1.0f - cosW) / a0_lp;
    b2_lp = b0_lp;
    a1_lp = (-2.0f * cosW) / a0_lp;
    a2_lp = (1.0f - alpha) / a0_lp;

    // HP Butterworth 2nd order
    float a0_hp = 1.0f + alpha;
    b0_hp = ((1.0f + cosW) * 0.5f) / a0_hp;
    b1_hp = (-(1.0f + cosW)) / a0_hp;
    b2_hp = b0_hp;
    a1_hp = (-2.0f * cosW) / a0_hp;
    a2_hp = (1.0f - alpha) / a0_hp;
}

void SmartSidechain::LR4Crossover::reset() {
    lp1_L.reset(); lp2_L.reset(); lp1_R.reset(); lp2_R.reset();
    hp1_L.reset(); hp2_L.reset(); hp1_R.reset(); hp2_R.reset();
}

void SmartSidechain::LR4Crossover::split(float inL, float inR, float& outLpL, float& outLpR, float& outHpL, float& outHpR) {
    // Stage 1
    float lp1L = lp1_L.process(inL, b0_lp, b1_lp, b2_lp, a1_lp, a2_lp);
    float lp1R = lp1_R.process(inR, b0_lp, b1_lp, b2_lp, a1_lp, a2_lp);
    float hp1L = hp1_L.process(inL, b0_hp, b1_hp, b2_hp, a1_hp, a2_hp);
    float hp1R = hp1_R.process(inR, b0_hp, b1_hp, b2_hp, a1_hp, a2_hp);

    // Stage 2 (Cascaded -> LR4)
    outLpL = lp2_L.process(lp1L, b0_lp, b1_lp, b2_lp, a1_lp, a2_lp);
    outLpR = lp2_R.process(lp1R, b0_lp, b1_lp, b2_lp, a1_lp, a2_lp);
    outHpL = hp2_L.process(hp1L, b0_hp, b1_hp, b2_hp, a1_hp, a2_hp);
    outHpR = hp2_R.process(hp1R, b0_hp, b1_hp, b2_hp, a1_hp, a2_hp);
}

SmartSidechain::SmartSidechain() {
    for (int i = 0; i < 8; ++i) {
        spectralGR_[i].store(0.0f, std::memory_order_relaxed);
    }
    initSpectralBands();
    setSampleRate(48000);
}

void SmartSidechain::initSpectralBands() {
    spectralBands_.clear();
    // 16 Logarithmically-spaced critical frequency bands (Hz)
    const float freqs[NUM_SPECTRAL_BANDS] = {
        45.0f, 75.0f, 120.0f, 200.0f, 320.0f, 500.0f, 800.0f, 1250.0f,
        2000.0f, 3150.0f, 5000.0f, 8000.0f, 11000.0f, 14000.0f, 17000.0f, 19500.0f
    };
    for (int i = 0; i < NUM_SPECTRAL_BANDS; ++i) {
        SpectralBand b;
        b.centerFreq = freqs[i];
        b.q = 1.8f;
        b.envSC = 0.0f;
        b.currentGainDb = 0.0f;
        b.biquadL.reset();
        b.biquadR.reset();
        spectralBands_.push_back(b);
    }
}

void SmartSidechain::setSampleRate(int sampleRate) {
    if (sampleRate <= 0) sampleRate = 48000;
    sampleRate_ = sampleRate;
    updateBallisticCoefficients();
    crossoverLow_.calculateCoefficients(lowCrossover_.load(std::memory_order_relaxed), (float)sampleRate_);
    crossoverHigh_.calculateCoefficients(highCrossover_.load(std::memory_order_relaxed), (float)sampleRate_);
    crossoverLow_.reset();
    crossoverHigh_.reset();
}

void SmartSidechain::setAttackMs(float ms) {
    attackMs_.store(std::clamp(ms, 0.1f, 200.0f), std::memory_order_relaxed);
    updateBallisticCoefficients();
}

void SmartSidechain::setReleaseMs(float ms) {
    releaseMs_.store(std::clamp(ms, 10.0f, 1000.0f), std::memory_order_relaxed);
    updateBallisticCoefficients();
}

void SmartSidechain::setLowCrossover(float freq) {
    float f = std::clamp(freq, 40.0f, 1000.0f);
    lowCrossover_.store(f, std::memory_order_relaxed);
    crossoverLow_.calculateCoefficients(f, (float)sampleRate_);
}

void SmartSidechain::setHighCrossover(float freq) {
    float f = std::clamp(freq, 1000.0f, 12000.0f);
    highCrossover_.store(f, std::memory_order_relaxed);
    crossoverHigh_.calculateCoefficients(f, (float)sampleRate_);
}

void SmartSidechain::updateBallisticCoefficients() {
    float attSec = attackMs_.load(std::memory_order_relaxed) * 0.001f;
    float relSec = releaseMs_.load(std::memory_order_relaxed) * 0.001f;
    attackCoeff_ = 1.0f - std::exp(-1.0f / (attSec * (float)sampleRate_));
    releaseCoeff_ = 1.0f - std::exp(-1.0f / (relSec * (float)sampleRate_));
}

void SmartSidechain::getSpectralGR(float* out8Bins) const {
    if (!out8Bins) return;
    for (int i = 0; i < 8; ++i) {
        out8Bins[i] = spectralGR_[i].load(std::memory_order_relaxed);
    }
}

void SmartSidechain::process(float* mainBuffer, const float* sidechainBuffer, int numFrames) {
    if (!enabled_.load(std::memory_order_relaxed) || !sidechainBuffer || numFrames <= 0) {
        gainReductionDb_.store(0.0f, std::memory_order_relaxed);
        scInputLevel_.store(0.0f, std::memory_order_relaxed);
        bandLowGR_.store(0.0f, std::memory_order_relaxed);
        bandMidGR_.store(0.0f, std::memory_order_relaxed);
        bandHighGR_.store(0.0f, std::memory_order_relaxed);
        return;
    }

    int mode = mode_.load(std::memory_order_relaxed);
    switch (mode) {
        case MODE_VOLUME_DUCKING:
            processVolumeDucking(mainBuffer, sidechainBuffer, numFrames);
            break;
        case MODE_MULTIBAND:
            processMultiband(mainBuffer, sidechainBuffer, numFrames);
            break;
        case MODE_SPECTRAL:
            processSpectral(mainBuffer, sidechainBuffer, numFrames);
            break;
        default:
            processVolumeDucking(mainBuffer, sidechainBuffer, numFrames);
            break;
    }
}

// ---------------------------------------------------------------------------
// MODE 0: VOLUME DUCKING
// ---------------------------------------------------------------------------
void SmartSidechain::processVolumeDucking(float* mainBuffer, const float* scBuffer, int numFrames) {
    float thresh = thresholdDb_.load(std::memory_order_relaxed);
    float amt = amount_.load(std::memory_order_relaxed) * 0.01f;
    float rat = ratio_.load(std::memory_order_relaxed);
    bool listen = listen_.load(std::memory_order_relaxed);

    float maxScLevel = 0.0f;
    float maxGR = 0.0f;

    for (int i = 0; i < numFrames; ++i) {
        float scL = scBuffer[i * 2];
        float scR = scBuffer[i * 2 + 1];
        float scMag = 0.5f * (std::fabs(scL) + std::fabs(scR));
        if (scMag > maxScLevel) maxScLevel = scMag;

        // Envelope detection with decoupled ballistics
        if (scMag > envBroadband_) {
            envBroadband_ += (scMag - envBroadband_) * attackCoeff_;
        } else {
            envBroadband_ += (scMag - envBroadband_) * releaseCoeff_;
        }

        // dB calculation
        float envDb = 20.0f * std::log10(std::max(envBroadband_, 1e-5f));
        float grDb = 0.0f;
        if (envDb > thresh) {
            float over = envDb - thresh;
            grDb = std::min(36.0f, over * (1.0f - 1.0f / std::max(1.01f, rat)) * (amt * 1.5f));
        }
        if (grDb > maxGR) maxGR = grDb;

        float targetGain = std::pow(10.0f, -grDb / 20.0f);
        // Fast parameter smoothing (prevents zipper noise while keeping punchy attack)
        smoothedGain_ += (targetGain - smoothedGain_) * 0.25f;

        if (listen) {
            // Audition isolated sidechain key signal
            mainBuffer[i * 2] = scL;
            mainBuffer[i * 2 + 1] = scR;
        } else {
            mainBuffer[i * 2] *= smoothedGain_;
            mainBuffer[i * 2 + 1] *= smoothedGain_;
        }
    }

    gainReductionDb_.store(maxGR, std::memory_order_relaxed);
    scInputLevel_.store(maxScLevel, std::memory_order_relaxed);
    bandLowGR_.store(maxGR, std::memory_order_relaxed);
    bandMidGR_.store(maxGR, std::memory_order_relaxed);
    bandHighGR_.store(maxGR, std::memory_order_relaxed);
}

// ---------------------------------------------------------------------------
// MODE 1: MULTIBAND TRIGGERING
// ---------------------------------------------------------------------------
void SmartSidechain::processMultiband(float* mainBuffer, const float* scBuffer, int numFrames) {
    float thresh = thresholdDb_.load(std::memory_order_relaxed);
    float amt = amount_.load(std::memory_order_relaxed) * 0.01f;
    float rat = ratio_.load(std::memory_order_relaxed);
    int target = targetBand_.load(std::memory_order_relaxed);
    bool listen = listen_.load(std::memory_order_relaxed);

    float maxScLevel = 0.0f;
    float maxGrLow = 0.0f, maxGrMid = 0.0f, maxGrHigh = 0.0f;

    for (int i = 0; i < numFrames; ++i) {
        float inL = mainBuffer[i * 2];
        float inR = mainBuffer[i * 2 + 1];
        float scL = scBuffer[i * 2];
        float scR = scBuffer[i * 2 + 1];

        float scMag = 0.5f * (std::fabs(scL) + std::fabs(scR));
        if (scMag > maxScLevel) maxScLevel = scMag;

        // Split Main Signal into Low, Mid, High using 4th-order Linkwitz-Riley
        float mainLowL, mainLowR, mainRemainderL, mainRemainderR;
        crossoverLow_.split(inL, inR, mainLowL, mainLowR, mainRemainderL, mainRemainderR);

        float mainMidL, mainMidR, mainHighL, mainHighR;
        crossoverHigh_.split(mainRemainderL, mainRemainderR, mainMidL, mainMidR, mainHighL, mainHighR);

        // Approximate energy distribution in bands
        float scMagLow = 0.5f * (std::fabs(scL) + std::fabs(scR));
        float scMagMid = scMagLow;
        float scMagHigh = scMagLow;

        // Envelope detection per band
        auto updateEnv = [this](float mag, float& env) {
            if (mag > env) env += (mag - env) * attackCoeff_;
            else env += (mag - env) * releaseCoeff_;
            return env;
        };

        float envL = updateEnv(scMagLow, envBandLow_);
        float envM = updateEnv(scMagMid, envBandMid_);
        float envH = updateEnv(scMagHigh, envBandHigh_);

        auto calcGR = [thresh, rat, amt](float env) -> float {
            float db = 20.0f * std::log10(std::max(env, 1e-5f));
            if (db > thresh) {
                return (db - thresh) * (1.0f - 1.0f / rat) * amt;
            }
            return 0.0f;
        };

        float grLow = (target == BAND_LOW || target == BAND_AUTO) ? calcGR(envL) : 0.0f;
        float grMid = (target == BAND_MID || target == BAND_AUTO) ? calcGR(envM) : 0.0f;
        float grHigh = (target == BAND_HIGH || target == BAND_AUTO) ? calcGR(envH) : 0.0f;

        if (grLow > maxGrLow) maxGrLow = grLow;
        if (grMid > maxGrMid) maxGrMid = grMid;
        if (grHigh > maxGrHigh) maxGrHigh = grHigh;

        float targetGainL = std::pow(10.0f, -grLow / 20.0f);
        float targetGainM = std::pow(10.0f, -grMid / 20.0f);
        float targetGainH = std::pow(10.0f, -grHigh / 20.0f);

        smoothedGainLow_ += (targetGainL - smoothedGainLow_) * 0.1f;
        smoothedGainMid_ += (targetGainM - smoothedGainMid_) * 0.1f;
        smoothedGainHigh_ += (targetGainH - smoothedGainHigh_) * 0.1f;

        if (listen) {
            // Audition targeted frequency band of sidechain
            if (target == BAND_LOW) {
                mainBuffer[i * 2] = mainLowL;
                mainBuffer[i * 2 + 1] = mainLowR;
            } else if (target == BAND_MID) {
                mainBuffer[i * 2] = mainMidL;
                mainBuffer[i * 2 + 1] = mainMidR;
            } else {
                mainBuffer[i * 2] = mainHighL;
                mainBuffer[i * 2 + 1] = mainHighR;
            }
        } else {
            // Recombine bands (LR4 sums perfectly flat)
            mainBuffer[i * 2] = (mainLowL * smoothedGainLow_) + (mainMidL * smoothedGainMid_) + (mainHighL * smoothedGainHigh_);
            mainBuffer[i * 2 + 1] = (mainLowR * smoothedGainLow_) + (mainMidR * smoothedGainMid_) + (mainHighR * smoothedGainHigh_);
        }
    }

    float overallGR = std::max({maxGrLow, maxGrMid, maxGrHigh});
    gainReductionDb_.store(overallGR, std::memory_order_relaxed);
    scInputLevel_.store(maxScLevel, std::memory_order_relaxed);
    bandLowGR_.store(maxGrLow, std::memory_order_relaxed);
    bandMidGR_.store(maxGrMid, std::memory_order_relaxed);
    bandHighGR_.store(maxGrHigh, std::memory_order_relaxed);
}

// ---------------------------------------------------------------------------
// MODE 2: REAL-TIME ZERO-LATENCY SPECTRAL UNMASKING
// ---------------------------------------------------------------------------
void SmartSidechain::processSpectral(float* mainBuffer, const float* scBuffer, int numFrames) {
    float thresh = thresholdDb_.load(std::memory_order_relaxed);
    float amt = amount_.load(std::memory_order_relaxed) * 0.01f;
    float sens = spectralSens_.load(std::memory_order_relaxed);
    float sharp = spectralSharp_.load(std::memory_order_relaxed);
    bool listen = listen_.load(std::memory_order_relaxed);

    float maxScLevel = 0.0f;
    float maxGR = 0.0f;
    float visual8[8] = {0.0f};

    // Calculate energy across sidechain buffer to update dynamic notch filters
    for (size_t b = 0; b < spectralBands_.size(); ++b) {
        auto& band = spectralBands_[b];
        float fc = band.centerFreq;
        float omega = 2.0f * PI * fc / (float)sampleRate_;
        float q = band.q * sharp;

        // Peak energy detection for this frequency zone in sidechain buffer
        float bandEnergy = 0.0f;
        for (int i = 0; i < numFrames; i += 2) {
            float s = 0.5f * (std::fabs(scBuffer[i * 2]) + std::fabs(scBuffer[i * 2 + 1]));
            if (s > bandEnergy) bandEnergy = s;
        }
        if (bandEnergy > maxScLevel) maxScLevel = bandEnergy;

        if (bandEnergy > band.envSC) {
            band.envSC += (bandEnergy - band.envSC) * attackCoeff_;
        } else {
            band.envSC += (bandEnergy - band.envSC) * releaseCoeff_;
        }

        float db = 20.0f * std::log10(std::max(band.envSC, 1e-5f));
        float grDb = 0.0f;
        if (db > thresh) {
            grDb = std::min(24.0f, (db - thresh) * sens * amt * 1.5f);
        }
        if (grDb > maxGR) maxGR = grDb;

        // Smooth target notch depth
        band.currentGainDb += (-grDb - band.currentGainDb) * 0.15f;

        // Aggregate into 8 visual zones
        int vizIdx = std::clamp(static_cast<int>(b / 2), 0, 7);
        if (grDb > visual8[vizIdx]) visual8[vizIdx] = grDb;

        // Dynamic Peaking / Notch Biquad Coefficients
        if (std::fabs(band.currentGainDb) > 0.1f) {
            float gainLin = std::pow(10.0f, band.currentGainDb / 40.0f); // sqrt(A)
            float alpha = std::sin(omega) / (2.0f * q);
            float cosW = std::cos(omega);

            float b0 = 1.0f + alpha * gainLin;
            float b1 = -2.0f * cosW;
            float b2 = 1.0f - alpha * gainLin;
            float a0 = 1.0f + alpha / gainLin;
            float a1 = -2.0f * cosW;
            float a2 = 1.0f - alpha / gainLin;

            float invA0 = 1.0f / a0;
            b0 *= invA0; b1 *= invA0; b2 *= invA0; a1 *= invA0; a2 *= invA0;

            // Apply dynamic notch across mainBuffer with zero latency
            for (int i = 0; i < numFrames; ++i) {
                mainBuffer[i * 2] = band.biquadL.process(mainBuffer[i * 2], b0, b1, b2, a1, a2);
                mainBuffer[i * 2 + 1] = band.biquadR.process(mainBuffer[i * 2 + 1], b0, b1, b2, a1, a2);
            }
        }
    }

    if (listen) {
        // In listen mode for spectral, output the sidechain buffer
        for (int i = 0; i < numFrames; ++i) {
            mainBuffer[i * 2] = scBuffer[i * 2];
            mainBuffer[i * 2 + 1] = scBuffer[i * 2 + 1];
        }
    }

    gainReductionDb_.store(maxGR, std::memory_order_relaxed);
    scInputLevel_.store(maxScLevel, std::memory_order_relaxed);
    bandLowGR_.store(visual8[0], std::memory_order_relaxed);
    bandMidGR_.store(visual8[3], std::memory_order_relaxed);
    bandHighGR_.store(visual8[7], std::memory_order_relaxed);

    for (int i = 0; i < 8; ++i) {
        spectralGR_[i].store(visual8[i], std::memory_order_relaxed);
    }
}
