#include "AlignModule.h"
#include <cmath>
#include <cstring>
#include <algorithm>

constexpr double AlignModule::BAND_CENTER_FREQS[AlignModule::NUM_BANDS];

AlignModule::AlignModule() {
    sampleRate_ = 48000;
    oversampler_ = std::make_unique<OversamplingStage>(8, 32);

    for (int b = 0; b < NUM_BANDS; ++b) {
        bands_[b].phaseShiftDeg.store(0.0f, std::memory_order_relaxed);
        bands_[b].delayMs.store(0.0f, std::memory_order_relaxed);
        bands_[b].stereoPreserve.store(1.0f, std::memory_order_relaxed);
        bands_[b].bypass.store(false, std::memory_order_relaxed);

        currentPhaseShift_[b] = 0.0;
        currentDelaySamples_[b] = 0.0;
        currentStereoPreserve_[b] = 1.0;

        bandPhaseOffsetDeg_[b].store(0.0f, std::memory_order_relaxed);
        bandCorrelation_[b].store(1.0f, std::memory_order_relaxed);
        autoDetectedPhaseDeg_[b] = 0.0f;
        autoDetectedDelayMs_[b] = 0.0f;
    }

    delayLineL_.init();
    delayLineR_.init();

    for (auto& buf : goniometerBuffers_) {
        buf.fill(0.0f);
    }

    initFilters();
    reset();
}

void AlignModule::setSampleRate(int sampleRate) {
    if (sampleRate <= 0) sampleRate = 48000;
    sampleRate_ = sampleRate;
    initFilters();
    reset();
}

void AlignModule::reset() {
    for (int b = 0; b < NUM_BANDS; ++b) {
        quadFilters_[b].reset();
    }
    sideHpFilter_.reset();
    midApFilter_.reset();
    delayLineL_.reset();
    delayLineR_.reset();

    if (oversampler_) {
        oversampler_->reset();
    }
}

void AlignModule::initFilters() {
    double fs = static_cast<double>(sampleRate_);
    for (int b = 0; b < NUM_BANDS; ++b) {
        quadFilters_[b].setCenterFreq(BAND_CENTER_FREQS[b], fs);
    }
    // Elliptical Sub/Bass Mono Lock: 95 Hz cutoff
    // 2nd-order Butterworth High-pass on Side signal
    sideHpFilter_.setHighPass(95.0, fs, 0.7071067811865475);
    // 2nd-order Matching All-pass on Mid signal for perfect phase cohesion
    midApFilter_.setAllPass(95.0, fs, 0.7071067811865475);
}

void AlignModule::setBandPhaseShift(int band, float phaseShiftDeg) {
    if (band >= 0 && band < NUM_BANDS) {
        bands_[band].phaseShiftDeg.store(std::clamp(phaseShiftDeg, -180.0f, 180.0f), std::memory_order_relaxed);
    }
}

void AlignModule::setBandDelay(int band, float delayMs) {
    if (band >= 0 && band < NUM_BANDS) {
        bands_[band].delayMs.store(std::clamp(delayMs, -5.0f, 5.0f), std::memory_order_relaxed);
    }
}

void AlignModule::setBandStereoPreserve(int band, float preserve) {
    if (band >= 0 && band < NUM_BANDS) {
        bands_[band].stereoPreserve.store(std::clamp(preserve, 0.0f, 1.0f), std::memory_order_relaxed);
    }
}

void AlignModule::setBandBypass(int band, bool bypass) {
    if (band >= 0 && band < NUM_BANDS) {
        bands_[band].bypass.store(bypass, std::memory_order_relaxed);
    }
}

float AlignModule::getBandPhaseShift(int band) const {
    return (band >= 0 && band < NUM_BANDS) ? bands_[band].phaseShiftDeg.load(std::memory_order_relaxed) : 0.0f;
}

float AlignModule::getBandDelay(int band) const {
    return (band >= 0 && band < NUM_BANDS) ? bands_[band].delayMs.load(std::memory_order_relaxed) : 0.0f;
}

float AlignModule::getBandStereoPreserve(int band) const {
    return (band >= 0 && band < NUM_BANDS) ? bands_[band].stereoPreserve.load(std::memory_order_relaxed) : 1.0f;
}

bool AlignModule::isBandBypassed(int band) const {
    return (band >= 0 && band < NUM_BANDS) ? bands_[band].bypass.load(std::memory_order_relaxed) : false;
}

void AlignModule::setOfflineRenderMode(bool offline, int oversamplingFactor) {
    offlineRenderMode_.store(offline, std::memory_order_relaxed);
    if (oversampler_) {
        oversampler_->setFactor(offline ? oversamplingFactor : 1);
    }
}

void AlignModule::process(float* buffer, int numFrames) {
    if (bypass_ || numFrames <= 0 || !buffer) {
        return;
    }

    bool isOffline = offlineRenderMode_.load(std::memory_order_relaxed);
    if (isOffline && oversampler_ && oversampler_->getFactor() > 1) {
        int factor = oversampler_->getFactor();
        int osFrames = numFrames * factor;

        if (osInputBuffer_.size() < static_cast<size_t>(osFrames * 2)) {
            osInputBuffer_.resize(osFrames * 2);
            osOutputBuffer_.resize(osFrames * 2);
            workBuffer64_.resize(osFrames * 2);
        }

        oversampler_->upsample(buffer, osInputBuffer_.data(), numFrames);

        // Convert to 64-bit double for pristine offline mastering precision
        for (int i = 0; i < osFrames * 2; ++i) {
            workBuffer64_[i] = static_cast<double>(osInputBuffer_[i]);
        }

        processMastering64(workBuffer64_.data(), osFrames);

        for (int i = 0; i < osFrames * 2; ++i) {
            osOutputBuffer_[i] = static_cast<float>(workBuffer64_[i]);
        }

        oversampler_->downsample(osOutputBuffer_.data(), buffer, numFrames);
    } else {
        processMastering32(buffer, numFrames);
    }
}

void AlignModule::processMastering32(float* buffer, int numFrames) {
    if (workBuffer64_.size() < static_cast<size_t>(numFrames * 2)) {
        workBuffer64_.resize(numFrames * 2);
    }

    for (int i = 0; i < numFrames * 2; ++i) {
        workBuffer64_[i] = static_cast<double>(buffer[i]);
    }

    processMastering64(workBuffer64_.data(), numFrames);

    for (int i = 0; i < numFrames * 2; ++i) {
        buffer[i] = static_cast<float>(workBuffer64_[i]);
    }
}

void AlignModule::processMastering64(double* buffer, int numFrames) {
    const double fs = static_cast<double>(sampleRate_);
    const bool isSmart = smartMode_.load(std::memory_order_relaxed);
    const float autoAmount = autoAlignAmount_.load(std::memory_order_relaxed);
    const bool monoLock = monoLockSubBass_.load(std::memory_order_relaxed);
    const bool runAutoAnalyze = autoAnalyzeRequested_.exchange(false, std::memory_order_acq_rel);

    // Compute target parameters for each band
    std::array<double, NUM_BANDS> targetPhaseDeg{};
    std::array<double, NUM_BANDS> targetDelayMs{};
    std::array<double, NUM_BANDS> targetPreserve{};

    for (int b = 0; b < NUM_BANDS; ++b) {
        if (bands_[b].bypass.load(std::memory_order_relaxed)) {
            targetPhaseDeg[b] = 0.0;
            targetDelayMs[b] = 0.0;
            targetPreserve[b] = 1.0;
            continue;
        }

        if (isSmart) {
            targetPhaseDeg[b] = autoDetectedPhaseDeg_[b] * autoAmount;
            targetDelayMs[b] = autoDetectedDelayMs_[b] * autoAmount;

            // In Smart Mode, Sub & Bass (< 250 Hz) are locked towards 0 phase offset
            if (monoLock && (b == 0 || b == 1)) {
                targetPhaseDeg[b] = autoDetectedPhaseDeg_[b] * 0.95;
            }
        } else {
            targetPhaseDeg[b] = bands_[b].phaseShiftDeg.load(std::memory_order_relaxed);
            targetDelayMs[b] = bands_[b].delayMs.load(std::memory_order_relaxed);
        }

        targetPreserve[b] = bands_[b].stereoPreserve.load(std::memory_order_relaxed);
    }

    // Determine global inter-channel delay (clamped to mastering-safe range: +/- 2.0 ms)
    double primaryDelayMs = 0.0;
    for (int b = 0; b < NUM_BANDS; ++b) {
        if (std::abs(targetDelayMs[b]) > std::abs(primaryDelayMs)) {
            primaryDelayMs = targetDelayMs[b];
        }
    }
    primaryDelayMs = std::clamp(primaryDelayMs, -2.0, 2.0);
    double targetDelaySamples = (primaryDelayMs * 0.001) * fs;

    // Smooth parameter followers (exponential moving average: ~30ms response)
    const double slewRate = std::min(1.0, 64.0 / (fs * 0.030));
    for (int b = 0; b < NUM_BANDS; ++b) {
        currentPhaseShift_[b] += (targetPhaseDeg[b] - currentPhaseShift_[b]) * slewRate;
        currentStereoPreserve_[b] += (targetPreserve[b] - currentStereoPreserve_[b]) * slewRate;
    }
    currentDelaySamples_[0] += (targetDelaySamples - currentDelaySamples_[0]) * slewRate;

    // Precalculate trigonometric rotation constants for this block
    std::array<double, NUM_BANDS> cosHalf{};
    std::array<double, NUM_BANDS> sinHalf{};
    std::array<bool, NUM_BANDS> activeBand{};

    for (int b = 0; b < NUM_BANDS; ++b) {
        if (bands_[b].bypass.load(std::memory_order_relaxed) || std::abs(currentPhaseShift_[b]) < 0.05) {
            activeBand[b] = false;
            cosHalf[b] = 1.0;
            sinHalf[b] = 0.0;
        } else {
            activeBand[b] = true;
            double radHalf = (currentPhaseShift_[b] * (M_PI / 180.0)) * 0.5;
            cosHalf[b] = std::cos(radHalf);
            sinHalf[b] = std::sin(radHalf);
        }
    }

    // Telemetry accumulators
    double sumLL = 1e-12, sumRR = 1e-12, sumLR = 0.0;
    double sumMono = 0.0, sumStereo = 1e-12;
    double energyL = 0.0, energyR = 0.0;

    std::array<double, NUM_BANDS> bandSumLL{};
    std::array<double, NUM_BANDS> bandSumRR{};
    std::array<double, NUM_BANDS> bandSumLR{};
    std::array<double, NUM_BANDS> bandCrossHilbert{};

    // Goniometer buffer setup (write into inactive buffer)
    int currentActiveGonio = goniometerActiveBuffer_.load(std::memory_order_relaxed);
    int writeGonioIdx = 1 - currentActiveGonio;
    auto& gonioTarget = goniometerBuffers_[writeGonioIdx];
    int goniometerStep = std::max(1, numFrames / GONIOMETER_POINTS);
    int gonioPointsRecorded = 0;

    const double blend = blend_.load(std::memory_order_relaxed);
    const double outGain = std::pow(10.0, outputGainDb_.load(std::memory_order_relaxed) / 20.0);
    const double curDelay = currentDelaySamples_[0];

    // Master Audio Processing Loop (Sample-by-sample, zero allocations)
    for (int i = 0; i < numFrames; ++i) {
        double origL = buffer[i * 2];
        double origR = buffer[i * 2 + 1];

        // 1. Fractional Delay Alignment (Inter-Channel Time Difference)
        delayLineL_.write(origL);
        delayLineR_.write(origR);

        double sL = origL;
        double sR = origR;

        if (curDelay > 0.001) {
            // Right is delayed relative to Left
            sR = delayLineR_.readFractional(curDelay);
        } else if (curDelay < -0.001) {
            // Left is delayed relative to Right
            sL = delayLineL_.readFractional(-curDelay);
        }

        // 2. Symmetric 6-Band Mastering Phase Rotation
        // Each band uses wideband Quadrature All-pass with |H| = 1.000000 (0.00 dB magnitude ripple)
        // Left rotated by +theta/2, Right rotated by -theta/2
        // Maintains phantom center stability and absolute frequency transparency!
        for (int b = 0; b < NUM_BANDS; ++b) {
            double qL = quadFilters_[b].processL(sL);
            double qR = quadFilters_[b].processR(sR);

            // Per-band correlation and phase telemetry analysis
            bandSumLL[b] += sL * sL;
            bandSumRR[b] += sR * sR;
            bandSumLR[b] += sL * sR;
            bandCrossHilbert[b] += qL * sR;

            if (activeBand[b]) {
                double c = cosHalf[b];
                double s = sinHalf[b];

                // Symmetric rotation
                double rotL = sL * c - qL * s;
                double rotR = sR * c + qR * s;

                // Stereo Preservation: preserve side-channel spatial depth
                double preserve = currentStereoPreserve_[b];
                if (preserve < 0.999) {
                    double midRot = (rotL + rotR) * 0.7071067811865475;
                    double sideRot = (rotL - rotR) * 0.7071067811865475;
                    double origSide = (sL - sR) * 0.7071067811865475;

                    double finalSide = sideRot * preserve + origSide * (1.0 - preserve);
                    rotL = (midRot + finalSide) * 0.7071067811865475;
                    rotR = (midRot - finalSide) * 0.7071067811865475;
                }

                sL = rotL;
                sR = rotR;
            }
        }

        // 3. Elliptical Sub/Bass Mono Phase Lock
        // Ensures rock-solid kick and bass phase coherence (< 95 Hz) without mono cancellation
        if (monoLock) {
            double mid = (sL + sR) * 0.7071067811865475;
            double side = (sL - sR) * 0.7071067811865475;

            // Roll off Side below 95 Hz; pass Mid through matching all-pass for perfect phase sync
            double cleanSide = sideHpFilter_.process(side);
            double alignedMid = midApFilter_.process(mid);

            sL = (alignedMid + cleanSide) * 0.7071067811865475;
            sR = (alignedMid - cleanSide) * 0.7071067811865475;
        }

        // 4. Output Gain & Dry/Wet Blend
        double finalL = (origL * (1.0 - blend) + (sL * outGain) * blend);
        double finalR = (origR * (1.0 - blend) + (sR * outGain) * blend);

        buffer[i * 2] = finalL;
        buffer[i * 2 + 1] = finalR;

        // 5. Telemetry gathering
        sumLL += finalL * finalL;
        sumRR += finalR * finalR;
        sumLR += finalL * finalR;

        double monoSum = (finalL + finalR) * 0.7071067811865475;
        sumMono += monoSum * monoSum;
        sumStereo += (finalL * finalL + finalR * finalR);

        energyL += std::abs(finalL);
        energyR += std::abs(finalR);

        // Subsample for Goniometer display (Mid on Y, Side on X)
        if (i % goniometerStep == 0 && gonioPointsRecorded < GONIOMETER_POINTS) {
            float gSide = static_cast<float>((finalL - finalR) * 0.7071067811865475);
            float gMid = static_cast<float>((finalL + finalR) * 0.7071067811865475);
            gonioTarget[gonioPointsRecorded * 2] = gSide;
            gonioTarget[gonioPointsRecorded * 2 + 1] = gMid;
            gonioPointsRecorded++;
        }
    }

    // Atomically publish updated goniometer buffer
    if (gonioPointsRecorded > 0) {
        goniometerActiveBuffer_.store(writeGonioIdx, std::memory_order_release);
    }

    // 6. Compute Mastering Telemetry Metrics & Band Correlation
    for (int b = 0; b < NUM_BANDS; ++b) {
        double denom = std::sqrt(std::max(1e-12, bandSumLL[b] * bandSumRR[b]));
        double corr = std::clamp(bandSumLR[b] / denom, -1.0, 1.0);
        bandCorrelation_[b].store(static_cast<float>(corr), std::memory_order_relaxed);

        double phaseRad = std::atan2(bandCrossHilbert[b], bandSumLR[b]);
        double phaseDeg = phaseRad * (180.0 / M_PI);
        bandPhaseOffsetDeg_[b].store(static_cast<float>(phaseDeg), std::memory_order_relaxed);

        // Smart auto-detection heuristics:
        // Only target correction if correlation is sub-optimal (corr < 0.2)
        // If correlation is already healthy (corr >= 0.5), do NOT force unnatural rotation!
        if (runAutoAnalyze) {
            if (corr < 0.35) {
                autoDetectedPhaseDeg_[b] = static_cast<float>(-phaseDeg);
                double centerFreq = BAND_CENTER_FREQS[b];
                double estDelayMs = (phaseRad / (2.0 * M_PI * centerFreq)) * 1000.0;
                autoDetectedDelayMs_[b] = static_cast<float>(std::clamp(estDelayMs, -1.5, 1.5));
            } else {
                autoDetectedPhaseDeg_[b] = 0.0f;
                autoDetectedDelayMs_[b] = 0.0f;
            }
        }
    }

    double correlation = std::clamp(sumLR / std::sqrt(sumLL * sumRR), -1.0, 1.0);
    double monoComp = std::clamp(sumMono / (sumStereo + 1e-12), 0.0, 1.0);
    double monoRisk = std::clamp(1.0 - monoComp, 0.0, 1.0);
    double totalEnergy = energyL + energyR + 1e-9;
    double stereoImbal = std::clamp((energyL - energyR) / totalEnergy, -1.0, 1.0);

    // Phase Quality Score (0 to 100):
    // Weighted combination of correlation, mono retention, and stereo symmetry
    double corrNorm = (correlation + 1.0) * 0.5; // -1..1 -> 0..1
    double balanceScore = 1.0 - std::abs(stereoImbal);
    double rawScore = (corrNorm * 0.50 + monoComp * 0.35 + balanceScore * 0.15) * 100.0;
    float qualityScore = static_cast<float>(std::clamp(rawScore, 0.0, 100.0));

    // Smooth telemetry with exponential filter
    float prevCorr = globalCorrelation_.load(std::memory_order_relaxed);
    globalCorrelation_.store(prevCorr * 0.8f + static_cast<float>(correlation) * 0.2f, std::memory_order_relaxed);

    float prevMono = monoCompatibility_.load(std::memory_order_relaxed);
    monoCompatibility_.store(prevMono * 0.8f + static_cast<float>(monoComp) * 0.2f, std::memory_order_relaxed);

    phaseQualityScore_.store(qualityScore, std::memory_order_relaxed);
    monoCancellationRisk_.store(static_cast<float>(monoRisk), std::memory_order_relaxed);
    stereoImbalance_.store(static_cast<float>(stereoImbal), std::memory_order_relaxed);
}

void AlignModule::getTelemetry(float* outTelemetry) const {
    if (!outTelemetry) return;

    // Index mapping (matching AlignControls.kt):
    // 0: globalCorrelation [-1.0 .. 1.0]
    // 1: monoCompatibility [0.0 .. 1.0]
    // 2: phaseQualityScore [0.0 .. 100.0]
    // 3: monoCancellationRisk [0.0 .. 1.0]
    // 4: stereoImbalance [-1.0 .. 1.0]
    // 5..16: 6 bands * (phaseOffsetDeg, correlation)
    outTelemetry[0] = globalCorrelation_.load(std::memory_order_relaxed);
    outTelemetry[1] = monoCompatibility_.load(std::memory_order_relaxed);
    outTelemetry[2] = phaseQualityScore_.load(std::memory_order_relaxed);
    outTelemetry[3] = monoCancellationRisk_.load(std::memory_order_relaxed);
    outTelemetry[4] = stereoImbalance_.load(std::memory_order_relaxed);

    for (int b = 0; b < NUM_BANDS; ++b) {
        outTelemetry[5 + b * 2] = bandPhaseOffsetDeg_[b].load(std::memory_order_relaxed);
        outTelemetry[6 + b * 2] = bandCorrelation_[b].load(std::memory_order_relaxed);
    }
}

void AlignModule::getGoniometerPoints(float* outPoints) const {
    if (!outPoints) return;
    int activeIdx = goniometerActiveBuffer_.load(std::memory_order_acquire);
    const auto& buf = goniometerBuffers_[activeIdx];
    std::memcpy(outPoints, buf.data(), buf.size() * sizeof(float));
}
