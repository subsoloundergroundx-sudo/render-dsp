#include "TonalBalanceAnalyzer.h"
#include <chrono>
#include <cmath>
#include <cstring>
#include <algorithm>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

static void radix2Fft(std::vector<float>& real, std::vector<float>& imag, int n) {
    int j = 0;
    for (int i = 0; i < n - 1; ++i) {
        if (i < j) {
            std::swap(real[i], real[j]);
            std::swap(imag[i], imag[j]);
        }
        int k = n >> 1;
        while (k <= j) {
            j -= k;
            k >>= 1;
        }
        j += k;
    }

    for (int len = 2; len <= n; len <<= 1) {
        double angle = -2.0 * M_PI / len;
        double wlenCos = std::cos(angle);
        double wlenSin = std::sin(angle);
        int halfLen = len >> 1;

        for (int i = 0; i < n; i += len) {
            double wCos = 1.0;
            double wSin = 0.0;
            for (int k = 0; k < halfLen; ++k) {
                float uR = real[i + k];
                float uI = imag[i + k];
                float vR = static_cast<float>(real[i + k + halfLen] * wCos - imag[i + k + halfLen] * wSin);
                float vI = static_cast<float>(real[i + k + halfLen] * wSin + imag[i + k + halfLen] * wCos);

                real[i + k] = uR + vR;
                imag[i + k] = uI + vI;
                real[i + k + halfLen] = uR - vR;
                imag[i + k + halfLen] = uI - vI;

                double nextWCos = wCos * wlenCos - wSin * wlenSin;
                double nextWSin = wCos * wlenSin + wSin * wlenCos;
                wCos = nextWCos;
                wSin = nextWSin;
            }
        }
    }
}

TonalBalanceAnalyzer::TonalBalanceAnalyzer(int sampleRate)
    : sampleRate_(sampleRate > 0 ? sampleRate : 48000) {
    ringBuffer_.assign(RING_BUFFER_SIZE, 0.0f);
    writeHead_.store(0, std::memory_order_relaxed);
    readHead_.store(0, std::memory_order_relaxed);

    initBuffers();

    running_.store(true, std::memory_order_release);
    isAnalyzing_.store(true, std::memory_order_release);
    workerThread_ = std::thread(&TonalBalanceAnalyzer::analyzerThread, this);
}

TonalBalanceAnalyzer::~TonalBalanceAnalyzer() {
    running_.store(false, std::memory_order_release);
    if (workerThread_.joinable()) {
        workerThread_.join();
    }
}

void TonalBalanceAnalyzer::initialize(int sampleRate) {
    if (sampleRate > 0) sampleRate_ = sampleRate;
    initBuffers();
}

void TonalBalanceAnalyzer::initializeAudioPipeline(int size, float rate) {
    if (rate > 0) sampleRate_ = static_cast<int>(rate);
    isAnalyzing_.store(true, std::memory_order_release);
    initBuffers();
}

void TonalBalanceAnalyzer::initBuffers() {
    monoAccumulatorLow_.assign(FFT_LOW_SIZE, 0.0f);
    stereoLAccumulator_.assign(FFT_LOW_SIZE, 0.0f);
    stereoRAccumulator_.assign(FFT_LOW_SIZE, 0.0f);

    // Multi-band Low: 4096-sample Hann window for Sub-Bass & Bass (~11.7 Hz step @ 48kHz)
    windowLowCoeffs_.assign(FFT_LOW_SIZE, 0.0f);
    realLowBuffer_.assign(FFT_LOW_SIZE, 0.0f);
    imagLowBuffer_.assign(FFT_LOW_SIZE, 0.0f);
    spectrumLowPower_.assign(FFT_LOW_SIZE / 2, 1e-12f);

    windowLowSum_ = 0.0f;
    for (int i = 0; i < FFT_LOW_SIZE; ++i) {
        windowLowCoeffs_[i] = static_cast<float>(0.5 * (1.0 - std::cos(2.0 * M_PI * i / (FFT_LOW_SIZE - 1))));
        windowLowSum_ += windowLowCoeffs_[i];
    }
    if (windowLowSum_ <= 0.001f) windowLowSum_ = static_cast<float>(FFT_LOW_SIZE) * 0.5f;

    // Multi-band High: 1024-sample Hann window for Mid & High (~46.9 Hz step @ 48kHz, 21ms response)
    windowHighCoeffs_.assign(FFT_HIGH_SIZE, 0.0f);
    realHighBuffer_.assign(FFT_HIGH_SIZE, 0.0f);
    imagHighBuffer_.assign(FFT_HIGH_SIZE, 0.0f);
    spectrumHighPower_.assign(FFT_HIGH_SIZE / 2, 1e-12f);

    windowHighSum_ = 0.0f;
    for (int i = 0; i < FFT_HIGH_SIZE; ++i) {
        windowHighCoeffs_[i] = static_cast<float>(0.5 * (1.0 - std::cos(2.0 * M_PI * i / (FFT_HIGH_SIZE - 1))));
        windowHighSum_ += windowHighCoeffs_[i];
    }
    if (windowHighSum_ <= 0.001f) windowHighSum_ = static_cast<float>(FFT_HIGH_SIZE) * 0.5f;

    smoothedBandMagnitudes_.assign(TargetManager::NUM_BANDS, -24.0f);
}

void TonalBalanceAnalyzer::processAudioCopy(const float* stereoInterleaved, int numFrames) {
    if (!stereoInterleaved || numFrames <= 0) return;
    if (!isAnalyzing_.load(std::memory_order_relaxed)) return;

    const size_t samplesToWrite = static_cast<size_t>(numFrames * 2);
    size_t w = writeHead_.load(std::memory_order_relaxed);
    size_t r = readHead_.load(std::memory_order_acquire);

    size_t freeSpace = (r > w) ? (r - w - 1) : (RING_BUFFER_SIZE - w + r - 1);
    size_t toCopy = std::min(samplesToWrite, freeSpace);

    for (size_t i = 0; i < toCopy; ++i) {
        ringBuffer_[(w + i) % RING_BUFFER_SIZE] = stereoInterleaved[i];
    }

    writeHead_.store((w + toCopy) % RING_BUFFER_SIZE, std::memory_order_release);
}

void TonalBalanceAnalyzer::processAudioStream(const float* inputAudioData, int numSamples) {
    if (!inputAudioData || numSamples <= 0) return;
    processAudioCopy(inputAudioData, numSamples / 2);
}

void TonalBalanceAnalyzer::selectTarget(const std::string& name) {
    targetManager_.selectTarget(name);
}

void TonalBalanceAnalyzer::setTargetCurve(const TargetProfile& target) {
    targetManager_.addCustomTarget(target);
    targetManager_.selectTarget(target.name);
}

bool TonalBalanceAnalyzer::getLatestSnapshot(TonalAnalyzerSnapshot& outSnapshot) const {
    std::lock_guard<std::mutex> lock(snapshotMutex_);
    outSnapshot = latestSnapshot_;
    return true;
}

// -----------------------------------------------------------------------------
// Core Analysis: Calibrated Multi-Band RMS with Studio Standard Weighting
// -----------------------------------------------------------------------------

float TonalBalanceAnalyzer::computeBandRMSHanning(
    const float* spectrumPower,
    int fftSize,
    int sampleRate,
    float startFreq,
    float endFreq,
    int weightingMode
) {
    if (!spectrumPower || fftSize <= 0 || sampleRate <= 0) return -60.0f;
    const float binStep = static_cast<float>(sampleRate) / static_cast<float>(fftSize);
    const int numBins = fftSize / 2;

    float low = std::max(startFreq, 15.0f);
    float high = std::min(endFreq, static_cast<float>(sampleRate) * 0.49f);
    if (high <= low) return -60.0f;

    int startBin = std::clamp(static_cast<int>(low / binStep), 1, numBins - 1);
    int endBin = std::clamp(static_cast<int>(std::ceil(high / binStep)), startBin + 1, numBins);

    float totalPower = 0.0f;
    float totalWeight = 0.0f;

    for (int k = startBin; k < endBin; ++k) {
        float f = k * binStep;
        float binPwr = spectrumPower[k];

        // WEIGHTING_STUDIO_STANDARD:
        // Studio acoustic curve correction:
        // 1. Roll-off DC sub-rumble below 26 Hz
        // 2. High-shelf ultrasonic air control above 18.5 kHz
        float w = 1.0f;
        if (weightingMode == WEIGHTING_STUDIO_STANDARD) {
            if (f < 26.0f) {
                float ratio = f / 26.0f;
                w = ratio * ratio * ratio; // Steep cubic roll-off against subsonic pops/rumbles
            } else if (f > 18500.0f) {
                w = std::clamp(1.0f - (f - 18500.0f) / 3000.0f, 0.1f, 1.0f);
            }
        }

        // Fractional bin boundary coverage
        float binLow = (k - 0.5f) * binStep;
        float binHigh = (k + 0.5f) * binStep;
        float overlap = std::max(0.0f, std::min(high, binHigh) - std::max(low, binLow));
        float fraction = std::clamp(overlap / binStep, 0.0f, 1.0f);

        totalPower += binPwr * fraction * w;
        totalWeight += fraction * w;
    }

    if (totalPower <= 1e-12f || totalWeight <= 1e-6f) return -60.0f;

    // Integrated band power converted to dBFS
    float db = 10.0f * std::log10(totalPower);
    return std::clamp(db, -60.0f, +12.0f);
}

float TonalBalanceAnalyzer::computeBandRMS(const float* spectrumPower, float startFreq, float endFreq, int weightingMode) {
    return computeBandRMSHanning(spectrumPower, FFT_LOW_SIZE, sampleRate_, startFreq, endFreq, weightingMode);
}

BandEnergyLevels TonalBalanceAnalyzer::calculateCalibratedRMS(const float* spectrumLowPower, const float* spectrumHighPower) {
    BandEnergyLevels levels;

    // 1. Sub-Bass (20 Hz - 60 Hz): Evaluated from High-Resolution 4096-point FFT (~11.7 Hz bins)
    // Avoids phantom +20dB bass jumps with studio subsonic calibration
    levels.subBass = computeBandRMSHanning(spectrumLowPower, FFT_LOW_SIZE, sampleRate_, 20.0f, 60.0f, WEIGHTING_STUDIO_STANDARD);

    // 2. Bass (60 Hz - 250 Hz): Evaluated from High-Resolution 4096-point FFT
    levels.bass = computeBandRMSHanning(spectrumLowPower, FFT_LOW_SIZE, sampleRate_, 60.0f, 250.0f, WEIGHTING_STUDIO_STANDARD);

    // 3. Mid (250 Hz - 4000 Hz): Evaluated from Fast 1024-point FFT
    // Acoustic scaling calibrated to standard mastering target (-18 dB center)
    float rawMid = computeBandRMSHanning(spectrumHighPower, FFT_HIGH_SIZE, sampleRate_, 250.0f, 4000.0f, WEIGHTING_STUDIO_STANDARD);
    levels.mid = (rawMid <= -59.0f) ? -60.0f : (rawMid - 2.5f);

    // 4. High (4000 Hz - 20000 Hz): Evaluated from Fast 1024-point FFT
    // High band covers ~2.3 octaves; calibrate power density to standard target (-24 dB center)
    float rawHigh = computeBandRMSHanning(spectrumHighPower, FFT_HIGH_SIZE, sampleRate_, 4000.0f, 20000.0f, WEIGHTING_STUDIO_STANDARD);
    levels.high = (rawHigh <= -59.0f) ? -60.0f : (rawHigh - 4.5f);

    return levels;
}

BandEnergyLevels TonalBalanceAnalyzer::calculateCalibratedRMS(const float* spectrumPower) {
    return calculateCalibratedRMS(spectrumPower, spectrumPower);
}

void TonalBalanceAnalyzer::compareWithTarget(const BandEnergyLevels& levels, const TargetProfile& target, TonalAnalyzerSnapshot& snapshot) {
    auto evalBand = [](float cur, float targetDb, float tol) -> TonalBandResult {
        TonalBandResult res;
        res.currentDb = cur;
        res.targetDb = targetDb;
        res.differenceDb = cur - targetDb;
        float absDiff = std::abs(res.differenceDb);

        // GREEN: signal is inside tolerance envelope of selected target curve
        // YELLOW: slightly outside (+2.5 dB margin)
        // RED: significantly outside target boundary
        if (absDiff <= tol) {
            res.status = 0; // GREEN
        } else if (absDiff <= (tol + 2.5f)) {
            res.status = 1; // YELLOW
        } else {
            res.status = 2; // RED
        }
        return res;
    };

    // Sub-Bass (20 Hz - 60 Hz)
    snapshot.subBassBand = evalBand(levels.subBass, target.bassTargetDb, target.toleranceDb);

    // Combined SUB/BASS (20 Hz - 250 Hz)
    float combinedBass = (levels.subBass + levels.bass) * 0.5f;
    snapshot.bassBand = evalBand(combinedBass, target.bassTargetDb, target.toleranceDb);

    // Mid (250 Hz - 4000 Hz)
    snapshot.midBand = evalBand(levels.mid, target.midTargetDb, target.toleranceDb);

    // High (4000 Hz - 20000 Hz)
    snapshot.highBand = evalBand(levels.high, target.highTargetDb, target.toleranceDb);
}

// -----------------------------------------------------------------------------
// Continuous Analysis Worker Thread (Target 60 FPS Real-Time UI Rendering)
// -----------------------------------------------------------------------------

void TonalBalanceAnalyzer::analyzerThread() {
    std::vector<float> readChunk(FFT_LOW_SIZE * 2);
    size_t accumPos = 0;

    constexpr auto TARGET_FRAME_INTERVAL = std::chrono::milliseconds(16);
    auto lastFrameTime = std::chrono::steady_clock::now();

    while (running_.load(std::memory_order_relaxed)) {
        auto now = std::chrono::steady_clock::now();
        auto elapsed = std::chrono::duration_cast<std::chrono::milliseconds>(now - lastFrameTime);
        if (elapsed < TARGET_FRAME_INTERVAL) {
            std::this_thread::sleep_for(TARGET_FRAME_INTERVAL - elapsed);
        }
        lastFrameTime = std::chrono::steady_clock::now();

        size_t w = writeHead_.load(std::memory_order_acquire);
        size_t r = readHead_.load(std::memory_order_relaxed);

        size_t availableSamples = (w >= r) ? (w - r) : (RING_BUFFER_SIZE - r + w);

        if (availableSamples < 2) {
            // Signal decay toward silence when audio is paused or idle
            bool decayed = false;
            {
                std::lock_guard<std::mutex> lock(snapshotMutex_);
                for (size_t b = 0; b < TargetManager::NUM_BANDS; ++b) {
                    if (smoothedBandMagnitudes_[b] > -34.0f) {
                        smoothedBandMagnitudes_[b] -= 0.6f;
                        latestSnapshot_.currentCurve[b] = smoothedBandMagnitudes_[b];
                        latestSnapshot_.deviation[b] = latestSnapshot_.currentCurve[b] - latestSnapshot_.targetCurve[b];
                        decayed = true;
                    }
                }
            }
            continue;
        }

        // Drain ring buffer in stereo pairs
        size_t samplesToRead = std::min(availableSamples, readChunk.size());
        samplesToRead -= (samplesToRead % 2);

        for (size_t i = 0; i < samplesToRead; ++i) {
            readChunk[i] = ringBuffer_[(r + i) % RING_BUFFER_SIZE];
        }
        readHead_.store((r + samplesToRead) % RING_BUFFER_SIZE, std::memory_order_release);

        size_t framesRead = samplesToRead / 2;

        for (size_t f = 0; f < framesRead; ++f) {
            float l = readChunk[f * 2];
            float rSample = readChunk[f * 2 + 1];

            stereoLAccumulator_[accumPos] = l;
            stereoRAccumulator_[accumPos] = rSample;
            monoAccumulatorLow_[accumPos] = (l + rSample) * 0.5f;

            accumPos++;
            if (accumPos >= FFT_LOW_SIZE) {
                break;
            }
        }

        if (accumPos >= FFT_LOW_SIZE) {
            // 1. Low-Band 4096-Point FFT: High resolution for Sub & Bass (~11.7 Hz bin step)
            for (int i = 0; i < FFT_LOW_SIZE; ++i) {
                realLowBuffer_[i] = monoAccumulatorLow_[i] * windowLowCoeffs_[i];
                imagLowBuffer_[i] = 0.0f;
            }
            radix2Fft(realLowBuffer_, imagLowBuffer_, FFT_LOW_SIZE);

            const float invNormLow = (2.0f / windowLowSum_) / 1.41421356f;
            const int halfLow = FFT_LOW_SIZE / 2;
            for (int k = 0; k < halfLow; ++k) {
                float mag = std::sqrt(realLowBuffer_[k] * realLowBuffer_[k] + imagLowBuffer_[k] * imagLowBuffer_[k]);
                float rmsMag = mag * invNormLow;
                spectrumLowPower_[k] = rmsMag * rmsMag;
            }

            // 2. High-Band 1024-Point FFT: Crisp transient response for Mid & High (~46.9 Hz bin step)
            // Uses the most recent 1024 samples from mono accumulator
            const int offsetHigh = FFT_LOW_SIZE - FFT_HIGH_SIZE;
            for (int i = 0; i < FFT_HIGH_SIZE; ++i) {
                realHighBuffer_[i] = monoAccumulatorLow_[offsetHigh + i] * windowHighCoeffs_[i];
                imagHighBuffer_[i] = 0.0f;
            }
            radix2Fft(realHighBuffer_, imagHighBuffer_, FFT_HIGH_SIZE);

            const float invNormHigh = (2.0f / windowHighSum_) / 1.41421356f;
            const int halfHigh = FFT_HIGH_SIZE / 2;
            for (int k = 0; k < halfHigh; ++k) {
                float mag = std::sqrt(realHighBuffer_[k] * realHighBuffer_[k] + imagHighBuffer_[k] * imagHighBuffer_[k]);
                float rmsMag = mag * invNormHigh;
                spectrumHighPower_[k] = rmsMag * rmsMag;
            }

            // 3. Calibrated RMS across frequency bands with multi-band Hanning integration
            BandEnergyLevels levels = calculateCalibratedRMS(spectrumLowPower_.data(), spectrumHighPower_.data());

            // 4. Compute 64 logarithmic bands for real-time spectrum visualization
            for (size_t b = 0; b < TargetManager::NUM_BANDS; ++b) {
                float centerF = TargetManager::getCenterFreq(b);
                float lowerF = (b == 0) ? 15.0f : std::sqrt(TargetManager::getCenterFreq(b - 1) * centerF);
                float upperF = (b == TargetManager::NUM_BANDS - 1) ? 22000.0f : std::sqrt(centerF * TargetManager::getCenterFreq(b + 1));

                float rawBandDb;
                if (b < TargetManager::SUB_BASS_END) {
                    // Bands 0..22 (20 Hz - ~250 Hz): High resolution 4096-point FFT
                    rawBandDb = computeBandRMSHanning(spectrumLowPower_.data(), FFT_LOW_SIZE, sampleRate_, lowerF, upperF, WEIGHTING_STUDIO_STANDARD);
                } else {
                    // Bands 23..63 (~250 Hz - 20000 Hz): Fast transient 1024-point FFT
                    rawBandDb = computeBandRMSHanning(spectrumHighPower_.data(), FFT_HIGH_SIZE, sampleRate_, lowerF, upperF, WEIGHTING_STUDIO_STANDARD);
                }

                // Normalization tilt curve:
                // Normalizes band power density so standard mastered tracks sit naturally in the -18 dB visual center
                float tiltCompDb = 13.5f + 1.2f * std::log10(centerF / 1000.0f);
                float bandDb = (rawBandDb <= -59.0f) ? -34.0f : std::clamp(rawBandDb + tiltCompDb, -34.0f, +6.0f);

                // iZotope Ozone Tonal Balance Ballistics:
                // Full-song reference inertia: alpha ~0.08 / 0.03 for slow, organic, reference movement
                // Instantaneous parameter response: when user tweaks EQ / Bass / High, alpha jumps to 0.75 for immediate feedback
                float current = smoothedBandMagnitudes_[b];
                int countdown = paramChangeCountdown_.load(std::memory_order_relaxed);
                float alpha;
                if (countdown > 0) {
                    alpha = (bandDb > current) ? 0.75f : 0.60f; // Instantaneous tactile tracking
                } else {
                    alpha = (bandDb > current) ? 0.12f : 0.04f; // Ozone-style smooth, heavy inertia
                }
                smoothedBandMagnitudes_[b] = (current * (1.0f - alpha)) + (bandDb * alpha);
            }

            if (paramChangeCountdown_.load(std::memory_order_relaxed) > 0) {
                paramChangeCountdown_.fetch_sub(1, std::memory_order_relaxed);
            }

            // 5. Normalization and Comparison with Target Profile (Universal, EDM, Trap, Hip Hop, etc.)
            TargetProfile targetProfile = targetManager_.getSelectedTarget();
            TonalAnalyzerSnapshot snapshot;

            for (size_t b = 0; b < TargetManager::NUM_BANDS; ++b) {
                snapshot.currentCurve[b] = smoothedBandMagnitudes_[b];
                snapshot.targetCurve[b] = (b < targetProfile.centerCurve.size()) ? targetProfile.centerCurve[b] : -18.0f;
                snapshot.upperTolerance[b] = (b < targetProfile.upperTolerance.size()) ? targetProfile.upperTolerance[b] : -14.5f;
                snapshot.lowerTolerance[b] = (b < targetProfile.lowerTolerance.size()) ? targetProfile.lowerTolerance[b] : -21.5f;
                snapshot.deviation[b] = snapshot.currentCurve[b] - snapshot.targetCurve[b];
            }

            // Band comparisons
            compareWithTarget(levels, targetProfile, snapshot);

            // Phase and Stereo Telemetry
            double sumLR = 0.0, sumLL = 0.0, sumRR = 0.0;
            double sumMidPwr = 0.0, sumSidePwr = 0.0;
            for (int i = 0; i < FFT_LOW_SIZE; ++i) {
                float l = stereoLAccumulator_[i];
                float r = stereoRAccumulator_[i];
                sumLR += l * r;
                sumLL += l * l;
                sumRR += r * r;

                float m = (l + r) * 0.7071f;
                float s = (l - r) * 0.7071f;
                sumMidPwr += m * m;
                sumSidePwr += s * s;
            }

            double denom = std::sqrt(sumLL * sumRR);
            float corr = (denom > 1e-9) ? static_cast<float>(sumLR / denom) : 1.0f;
            corr = std::clamp(corr, -1.0f, 1.0f);

            float width = (sumMidPwr > 1e-9) ? static_cast<float>(std::sqrt(sumSidePwr / sumMidPwr)) : 1.0f;
            width = std::clamp(width, 0.0f, 2.5f);

            snapshot.phaseData.correlation = corr;
            snapshot.phaseData.stereoWidth = width;
            if (corr >= 0.35f) {
                snapshot.phaseData.phaseCompatibility = 0; // Good
            } else if (corr >= -0.1f) {
                snapshot.phaseData.phaseCompatibility = 1; // Caution
            } else {
                snapshot.phaseData.phaseCompatibility = 2; // Inverted / Risk
            }
            snapshot.phaseData.monoCompatibility = (corr >= 0.0f) ? 0 : 1;

            // Atomically publish snapshot for UI
            {
                std::lock_guard<std::mutex> lock(snapshotMutex_);
                latestSnapshot_ = snapshot;
            }

            // Slide 512 samples for smooth 87.5% overlap hopping
            constexpr size_t HOP_SIZE = 512;
            std::memmove(monoAccumulatorLow_.data(), monoAccumulatorLow_.data() + HOP_SIZE, (FFT_LOW_SIZE - HOP_SIZE) * sizeof(float));
            std::memmove(stereoLAccumulator_.data(), stereoLAccumulator_.data() + HOP_SIZE, (FFT_LOW_SIZE - HOP_SIZE) * sizeof(float));
            std::memmove(stereoRAccumulator_.data(), stereoRAccumulator_.data() + HOP_SIZE, (FFT_LOW_SIZE - HOP_SIZE) * sizeof(float));
            accumPos = FFT_LOW_SIZE - HOP_SIZE;
        }
    }
}
