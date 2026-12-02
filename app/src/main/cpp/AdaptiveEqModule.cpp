#include "AdaptiveEqModule.h"
#include <cstring>
#include <vector>

namespace {
    constexpr int kControlInterval = 32;
    constexpr float kEnvQ = 3.2f;
    constexpr float kEqPeakQ = 4.6f;
    // Scale adjacent 1/3-octave peaking overlap (~1.25x) so serial cascade closely tracks dB targets
    constexpr float kOverlapScale = 0.78f;
    constexpr float kDenormalGuard = 1e-24f;
}

AdaptiveEqModule::AdaptiveEqModule() {
    id_ = 24;
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        manualOffsetsDb_[b].store(0.0f, std::memory_order_relaxed);
        referenceTargetDb_[b].store(0.0f, std::memory_order_relaxed);
        visTargetDb_[b].store(0.0f, std::memory_order_relaxed);
        visDynamicGainDb_[b].store(0.0f, std::memory_order_relaxed);
        visInputDb_[b].store(-60.0f, std::memory_order_relaxed);
    }
    initProfiles();
    initFrequenciesAndCoeffs();
    reset();
}

void AdaptiveEqModule::initProfiles() {
    auto setProfile = [&](int idx, AdpPreset id, const char* name,
                          const float (&curve)[ADP_NUM_BANDS],
                          float subR, float crest, float highR) {
        profiles_[idx].id = id;
        profiles_[idx].name = name;
        std::memcpy(profiles_[idx].targetDb, curve, sizeof(curve));
        profiles_[idx].subRatio = subR;
        profiles_[idx].crestDb = crest;
        profiles_[idx].highRatio = highR;
    };

    const float flatCurve[ADP_NUM_BANDS] = {0};

    // JM-1 Meta: Modern diffuse-field tilt with clean sub extension and natural 3 kHz ear gain
    const float jm1Curve[ADP_NUM_BANDS] = {
        2.0f, 2.4f, 2.6f, 2.5f, 2.3f, 2.0f, 1.5f, 0.9f,
        0.3f, -0.3f, -0.7f, -0.9f, -1.0f, -0.8f, -0.5f, -0.2f,
        0.1f, 0.5f, 1.1f, 1.8f, 2.6f, 3.4f, 4.0f, 4.2f,
        3.6f, 2.6f, 1.7f, 1.1f, 0.5f, 0.0f, -0.6f, -1.2f
    };

    // Harman 2019: Authoritative sub-bass shelf + neutral mid + prominent 3 kHz pinna gain
    const float harmanCurve[ADP_NUM_BANDS] = {
        4.2f, 4.6f, 4.8f, 4.6f, 4.2f, 3.5f, 2.6f, 1.6f,
        0.6f, -0.2f, -0.8f, -1.1f, -1.0f, -0.7f, -0.3f, 0.0f,
        0.3f, 0.7f, 1.4f, 2.3f, 3.5f, 4.6f, 5.4f, 5.2f,
        4.2f, 3.0f, 1.9f, 1.0f, 0.2f, -0.6f, -1.4f, -2.2f
    };

    // EDM / Club: Punchy 45-70 Hz kick/sub, tight 250-400 Hz carve, crisp top end
    const float edmCurve[ADP_NUM_BANDS] = {
        2.5f, 3.4f, 4.0f, 4.2f, 4.0f, 3.4f, 2.5f, 1.4f,
        0.4f, -0.6f, -1.4f, -1.8f, -1.6f, -1.2f, -0.6f, -0.2f,
        0.2f, 0.5f, 0.8f, 1.2f, 1.6f, 2.0f, 2.2f, 2.0f,
        1.8f, 2.0f, 2.4f, 2.6f, 2.4f, 1.8f, 1.0f, 0.2f
    };

    // Trap / 808: Deep 30-55 Hz 808 weight, clean low-mid clearance, sharp hi-hat air
    const float trapCurve[ADP_NUM_BANDS] = {
        4.0f, 5.0f, 5.6f, 5.4f, 4.6f, 3.4f, 2.0f, 0.8f,
        -0.2f, -1.0f, -1.8f, -2.2f, -2.0f, -1.4f, -0.7f, -0.2f,
        0.2f, 0.6f, 1.0f, 1.4f, 1.7f, 1.9f, 1.8f, 1.5f,
        1.4f, 1.8f, 2.5f, 3.1f, 3.0f, 2.4f, 1.4f, 0.5f
    };

    // UKG / Lo-Fi: Warm 100-220 Hz body, gentle upper-mid relaxation, rolled-off analog air
    const float ukgLofiCurve[ADP_NUM_BANDS] = {
        1.2f, 1.8f, 2.2f, 2.4f, 2.5f, 2.6f, 2.6f, 2.5f,
        2.2f, 1.8f, 1.2f, 0.6f, 0.1f, -0.2f, -0.4f, -0.5f,
        -0.4f, -0.3f, -0.4f, -0.8f, -1.2f, -1.5f, -1.6f, -1.5f,
        -1.3f, -1.4f, -1.8f, -2.4f, -3.0f, -3.6f, -4.2f, -4.8f
    };

    // Jazz / Acoustic: Natural upright warmth, wooden midrange clarity, airy cymbals
    const float jazzCurve[ADP_NUM_BANDS] = {
        0.4f, 0.8f, 1.1f, 1.3f, 1.4f, 1.4f, 1.3f, 1.1f,
        0.8f, 0.4f, 0.0f, -0.3f, -0.4f, -0.2f, 0.1f, 0.4f,
        0.7f, 1.0f, 1.3f, 1.6f, 1.8f, 1.7f, 1.4f, 1.0f,
        0.7f, 0.6f, 0.8f, 1.1f, 1.3f, 1.2f, 0.8f, 0.2f
    };

    // Rock / Metal: Tight kick thump, scooped boxiness (280-450 Hz), energetic guitar bite
    const float rockCurve[ADP_NUM_BANDS] = {
        0.8f, 1.4f, 2.0f, 2.4f, 2.6f, 2.5f, 2.0f, 1.2f,
        0.2f, -0.8f, -1.7f, -2.4f, -2.6f, -2.2f, -1.4f, -0.5f,
        0.4f, 1.1f, 1.6f, 2.0f, 2.4f, 2.8f, 3.0f, 2.8f,
        2.2f, 1.6f, 1.3f, 1.4f, 1.5f, 1.2f, 0.6f, 0.0f
    };

    setProfile(0, AdpPreset::AUTO_DETECT,     "AUTO",            jm1Curve,    0.32f, 10.5f, 0.24f);
    setProfile(1, AdpPreset::JM1_META,        "JM-1 Meta",       jm1Curve,    0.30f, 11.5f, 0.24f);
    setProfile(2, AdpPreset::HARMAN_TARGET,   "Harman 2019",     harmanCurve, 0.36f, 11.0f, 0.23f);
    setProfile(3, AdpPreset::FLAT_STUDIO,     "Flat Studio",     flatCurve,   0.25f, 12.5f, 0.25f);
    setProfile(4, AdpPreset::EDM_CLUB,        "EDM / Club",      edmCurve,    0.42f, 7.5f,  0.30f);
    setProfile(5, AdpPreset::TRAP_808,        "Trap / 808",      trapCurve,   0.48f, 8.2f,  0.32f);
    setProfile(6, AdpPreset::UKG_LOFI,        "UKG / Lo-Fi",     ukgLofiCurve,0.34f, 9.0f,  0.14f);
    setProfile(7, AdpPreset::JAZZ_ACOUSTIC,   "Jazz / Acoustic", jazzCurve,   0.22f, 15.0f, 0.26f);
    setProfile(8, AdpPreset::ROCK_METAL,      "Rock / Metal",    rockCurve,   0.28f, 8.0f,  0.28f);
    setProfile(9, AdpPreset::CUSTOM_MANUAL,   "Manual",          flatCurve,   0.30f, 10.5f, 0.25f);
    setProfile(10, AdpPreset::REFERENCE_TRACK,"Ref Track",       flatCurve,   0.32f, 10.0f, 0.25f);

    // Calibration compensation curves (0..5)
    std::memset(calibrationProfiles_[0], 0, sizeof(calibrationProfiles_[0]));

    const float calIem[ADP_NUM_BANDS] = {
        1.4f, 1.3f, 1.1f, 0.8f, 0.5f, 0.2f, 0.0f, -0.2f,
        -0.3f, -0.2f, 0.0f, 0.1f, 0.2f, 0.2f, 0.1f, 0.0f,
        -0.1f, -0.2f, -0.3f, -0.4f, -0.3f, 0.0f, 0.4f, 0.6f,
        0.2f, -0.8f, -1.8f, -2.0f, -1.0f, 0.2f, 0.8f, 0.6f
    };
    std::memcpy(calibrationProfiles_[1], calIem, sizeof(calIem));

    const float calMonitors[ADP_NUM_BANDS] = {
        0.8f, 0.6f, 0.4f, 0.0f, -0.4f, -0.8f, -1.1f, -1.2f,
        -1.0f, -0.6f, -0.3f, 0.0f, 0.2f, 0.3f, 0.2f, 0.1f,
        0.0f, 0.0f, 0.0f, 0.1f, 0.2f, 0.3f, 0.3f, 0.2f,
        0.1f, 0.0f, -0.1f, -0.2f, -0.3f, -0.4f, -0.6f, -0.8f
    };
    std::memcpy(calibrationProfiles_[2], calMonitors, sizeof(calMonitors));

    const float calOpenBack[ADP_NUM_BANDS] = {
        4.2f, 3.8f, 3.3f, 2.7f, 2.0f, 1.3f, 0.7f, 0.2f,
        -0.2f, -0.4f, -0.4f, -0.2f, 0.0f, 0.1f, 0.2f, 0.2f,
        0.2f, 0.3f, 0.4f, 0.6f, 0.8f, 0.6f, 0.2f, -0.4f,
        -1.0f, -1.5f, -1.2f, -0.5f, 0.2f, 0.5f, 0.6f, 0.4f
    };
    std::memcpy(calibrationProfiles_[3], calOpenBack, sizeof(calOpenBack));

    const float calClosedBack[ADP_NUM_BANDS] = {
        1.2f, 1.0f, 0.7f, 0.3f, -0.2f, -0.8f, -1.4f, -1.8f,
        -1.9f, -1.6f, -1.1f, -0.5f, 0.0f, 0.4f, 0.6f, 0.7f,
        0.6f, 0.5f, 0.4f, 0.4f, 0.6f, 0.9f, 1.1f, 0.8f,
        0.2f, -0.6f, -1.4f, -2.2f, -1.8f, -0.8f, 0.0f, 0.4f
    };
    std::memcpy(calibrationProfiles_[4], calClosedBack, sizeof(calClosedBack));

    const float calMobile[ADP_NUM_BANDS] = {
        -1.0f, -0.5f, 0.2f, 0.8f, 1.2f, 1.4f, 1.2f, 0.8f,
        0.4f, 0.0f, -0.4f, -0.6f, -0.6f, -0.4f, -0.2f, 0.0f,
        0.1f, 0.0f, -0.3f, -0.7f, -1.1f, -1.3f, -1.2f, -0.9f,
        -0.5f, -0.2f, 0.2f, 0.5f, 0.7f, 0.6f, 0.3f, 0.0f
    };
    std::memcpy(calibrationProfiles_[5], calMobile, sizeof(calMobile));
}

void AdaptiveEqModule::initFrequenciesAndCoeffs() {
    const double sr = static_cast<double>(std::max(8000.0f, sampleRateF_));
    const double maxFreq = sr * 0.45;

    auto computeBpf = [&](double freq, double q) -> AdpBiquadCoeffs {
        const double f = std::min(freq, maxFreq);
        const double w0 = 2.0 * M_PI * f / sr;
        const double sinW = std::sin(w0);
        const double cosW = std::cos(w0);
        const double alpha = sinW / (2.0 * q);
        const double a0 = 1.0 + alpha;
        AdpBiquadCoeffs c;
        c.nb0 = static_cast<float>(alpha / a0);
        c.na1 = static_cast<float>((-2.0 * cosW) / a0);
        c.na2 = static_cast<float>((1.0 - alpha) / a0);
        return c;
    };

    auto computeHpf = [&](double freq, double q) -> AdpFullBiquad {
        const double f = std::min(freq, maxFreq);
        const double w0 = 2.0 * M_PI * f / sr;
        const double sinW = std::sin(w0);
        const double cosW = std::cos(w0);
        const double alpha = sinW / (2.0 * q);
        const double a0 = 1.0 + alpha;
        AdpFullBiquad c;
        c.b0 = static_cast<float>(((1.0 + cosW) * 0.5) / a0);
        c.b1 = static_cast<float>((-(1.0 + cosW)) / a0);
        c.b2 = c.b0;
        c.a1 = static_cast<float>((-2.0 * cosW) / a0);
        c.a2 = static_cast<float>((1.0 - alpha) / a0);
        return c;
    };

    for (int i = 0; i < ADP_NUM_BANDS; ++i) {
        const double t = static_cast<double>(i) / static_cast<double>(ADP_NUM_BANDS - 1);
        const double freq = 20.0 * std::pow(1000.0, t);
        bandFreqs_[i] = static_cast<float>(freq);
        envCoeffs_[i] = computeBpf(freq, kEnvQ);

        const double fEq = std::min(freq, maxFreq);
        const double w0 = 2.0 * M_PI * fEq / sr;
        const double sinW = std::sin(w0);
        const double cosW = std::cos(w0);
        sinW_[i] = static_cast<float>(sinW);
        cosW_[i] = static_cast<float>(cosW);
        alphaPeak_[i] = static_cast<float>(sinW / (2.0 * kEqPeakQ));
    }

    sideHpf160Coeffs_ = computeHpf(160.0, 0.70710678);
    sideHpf1800Coeffs_ = computeHpf(1800.0, 0.70710678);

    // 1st-order all-pass coefficients for gentle Side spatial decorrelation (~1.2 kHz and ~4.8 kHz)
    auto calcAp1 = [&](double fc) -> float {
        double k = std::tan(M_PI * std::min(fc, sr * 0.42) / sr);
        return static_cast<float>((k - 1.0) / (k + 1.0));
    };
    sideAp1Coeff_ = calcAp1(1150.0);
    sideAp2Coeff_ = calcAp1(4600.0);
}

void AdaptiveEqModule::updatePeakingCoeffs(int bandIndex, float gainDb, AdpPeakingCoeffs& outCoeffs) const {
    const float scaledGainDb = gainDb * kOverlapScale;
    if (std::abs(scaledGainDb) < 0.03f) {
        outCoeffs.b0 = 1.0f;
        outCoeffs.b1 = 0.0f;
        outCoeffs.b2 = 0.0f;
        outCoeffs.a1 = 0.0f;
        outCoeffs.a2 = 0.0f;
        outCoeffs.active = false;
        return;
    }

    const float A = std::pow(10.0f, scaledGainDb * 0.025f); // 10^(dB / 40)
    const float invA = 1.0f / std::max(A, 1e-4f);
    const float alpha = alphaPeak_[bandIndex];
    const float cosW = cosW_[bandIndex];

    const float b0 = 1.0f + alpha * A;
    const float b1 = -2.0f * cosW;
    const float b2 = 1.0f - alpha * A;
    const float a0 = 1.0f + alpha * invA;
    const float a1 = -2.0f * cosW;
    const float a2 = 1.0f - alpha * invA;
    const float invA0 = 1.0f / std::max(a0, 1e-6f);

    outCoeffs.b0 = b0 * invA0;
    outCoeffs.b1 = b1 * invA0;
    outCoeffs.b2 = b2 * invA0;
    outCoeffs.a1 = a1 * invA0;
    outCoeffs.a2 = a2 * invA0;
    outCoeffs.active = true;
}

void AdaptiveEqModule::setSampleRate(int sampleRate) {
    int safeSr = std::max(8000, sampleRate);
    sampleRate_ = safeSr;
    sampleRateF_ = static_cast<float>(safeSr);
    initFrequenciesAndCoeffs();
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        updatePeakingCoeffs(b, smoothedGainsDb_[b], midPeakCoeffs_[b]);
        updatePeakingCoeffs(b, smoothedGainsSideDb_[b], sidePeakCoeffs_[b]);
        lastMidCoeffGainDb_[b] = smoothedGainsDb_[b];
        lastSideCoeffGainDb_[b] = smoothedGainsSideDb_[b];
    }
}

void AdaptiveEqModule::reset() {
    std::memset(envBpL_, 0, sizeof(envBpL_));
    std::memset(envBpR_, 0, sizeof(envBpR_));
    std::memset(eqMidState_, 0, sizeof(eqMidState_));
    std::memset(eqSideState_, 0, sizeof(eqSideState_));
    std::memset(&sideHpfState_, 0, sizeof(sideHpfState_));
    std::memset(&sideAirState_, 0, sizeof(sideAirState_));
    sideAp1Z_ = 0.0f;
    sideAp2Z_ = 0.0f;

    std::memset(smoothedGainsDb_, 0, sizeof(smoothedGainsDb_));
    std::memset(smoothedGainsSideDb_, 0, sizeof(smoothedGainsSideDb_));
    std::memset(lastMidCoeffGainDb_, 0, sizeof(lastMidCoeffGainDb_));
    std::memset(lastSideCoeffGainDb_, 0, sizeof(lastSideCoeffGainDb_));

    const int presetId = std::max(0, std::min(activePreset_.load(std::memory_order_relaxed), ADP_PRESET_COUNT - 1));
    const int calId = std::max(0, std::min(calibrationId_.load(std::memory_order_relaxed), ADP_CALIBRATION_COUNT - 1));
    const float calMix = calibrationMix_.load(std::memory_order_relaxed);
    const bool hasRef = hasReferenceCurve_.load(std::memory_order_relaxed);

    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        midPeakCoeffs_[b] = AdpPeakingCoeffs{};
        sidePeakCoeffs_[b] = AdpPeakingCoeffs{};
        envL_[b] = 1e-5f;
        envR_[b] = 1e-5f;
        inputBandDb_[b] = -60.0f;
        inputSideBandDb_[b] = -60.0f;
        autoTargetDb_[b] = profiles_[1].targetDb[b];
        float initTarget = 0.0f;
        if (presetId == static_cast<int>(AdpPreset::AUTO_DETECT)) {
            initTarget = autoTargetDb_[b];
        } else if (presetId == static_cast<int>(AdpPreset::REFERENCE_TRACK) && hasRef) {
            initTarget = referenceTargetDb_[b].load(std::memory_order_relaxed);
        } else {
            initTarget = profiles_[presetId].targetDb[b];
        }
        initTarget += manualOffsetsDb_[b].load(std::memory_order_relaxed);
        initTarget += calibrationProfiles_[calId][b] * calMix;
        currentTargetDb_[b] = initTarget;
        visTargetDb_[b].store(initTarget, std::memory_order_relaxed);
        visDynamicGainDb_[b].store(0.0f, std::memory_order_relaxed);
        visInputDb_[b].store(-60.0f, std::memory_order_relaxed);
    }

    broadbandRms_ = 0.001f;
    broadbandPeak_ = 0.001f;
    smoothSubRatio_ = 0.30f;
    smoothHighRatio_ = 0.25f;
    smoothCrestDb_ = 10.0f;
    dynamicSideMacroScale_ = 1.0f;
    limiterGainEnv_ = 1.0f;
    corrProd_ = 0.0f;
    corrL2_ = 1e-6f;
    corrR2_ = 1e-6f;
    smoothCorr_ = 1.0f;
    monoGuardScale_ = 1.0f;
    prevMsEnabled_ = msEnabled_.load(std::memory_order_relaxed);
    prevStereoMode_ = stereoMode_.load(std::memory_order_relaxed);
    visLimiterGrDb_.store(0.0f, std::memory_order_relaxed);
    visCorrelation_.store(1.0f, std::memory_order_relaxed);
    visEffectiveWidth_.store(sideWidth_.load(std::memory_order_relaxed), std::memory_order_relaxed);
    visMonoGuardAmount_.store(0.0f, std::memory_order_relaxed);
    controlSampleCounter_ = 0;
}

void AdaptiveEqModule::refreshTargetSnapshot() {
    const int presetId = std::max(0, std::min(activePreset_.load(std::memory_order_relaxed), ADP_PRESET_COUNT - 1));
    const float bias = bias_.load(std::memory_order_relaxed);
    const float brighten = brighten_.load(std::memory_order_relaxed);
    const float hpfFreq = hpfFreq_.load(std::memory_order_relaxed);
    const float lpfFreq = lpfFreq_.load(std::memory_order_relaxed);
    const int calId = std::max(0, std::min(calibrationId_.load(std::memory_order_relaxed), ADP_CALIBRATION_COUNT - 1));
    const float calMix = calibrationMix_.load(std::memory_order_relaxed);
    const float logHpf = std::log2(std::max(hpfFreq, 20.0f));
    const float logLpf = std::log2(std::max(lpfFreq, 200.0f));
    const bool hasRef = hasReferenceCurve_.load(std::memory_order_relaxed);

    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        const float manualDb = manualOffsetsDb_[b].load(std::memory_order_relaxed);
        float baseTarget = 0.0f;
        if (presetId == static_cast<int>(AdpPreset::AUTO_DETECT)) {
            baseTarget = autoTargetDb_[b];
        } else if (presetId == static_cast<int>(AdpPreset::REFERENCE_TRACK) && hasRef) {
            baseTarget = referenceTargetDb_[b].load(std::memory_order_relaxed);
        } else {
            baseTarget = profiles_[presetId].targetDb[b];
        }

        const float normPos = static_cast<float>(b) / static_cast<float>(ADP_NUM_BANDS - 1);
        const float highTiltPos = clampf((normPos - 0.52f) / 0.48f, 0.0f, 1.0f);
        const float brightenDb = brighten * 4.5f * (highTiltPos * highTiltPos * (3.0f - 2.0f * highTiltPos));
        const float biasTiltDb = bias * 2.2f * ((normPos - 0.5f) * 2.0f);
        const float calDb = calibrationProfiles_[calId][b] * calMix;
        const float effectiveTarget = clampf(baseTarget + manualDb + brightenDb + biasTiltDb + calDb, -14.0f, 14.0f);
        visTargetDb_[b].store(effectiveTarget, std::memory_order_relaxed);

        if (presetId == static_cast<int>(AdpPreset::CUSTOM_MANUAL)) {
            const float logF = std::log2(bandFreqs_[b]);
            float hpfWeight = 1.0f;
            if (hpfFreq > 20.5f) {
                float t = clampf((logF - (logHpf - 0.45f)) / 0.70f, 0.0f, 1.0f);
                hpfWeight = t * t * (3.0f - 2.0f * t);
            }
            float lpfWeight = 1.0f;
            if (lpfFreq < 19950.0f) {
                float t = clampf(((logLpf + 0.45f) - logF) / 0.70f, 0.0f, 1.0f);
                lpfWeight = t * t * (3.0f - 2.0f * t);
            }
            const float staticManualGain = clampf((manualDb + brightenDb + biasTiltDb + calDb) * 0.90f, -12.0f, 12.0f) * hpfWeight * lpfWeight;
            visDynamicGainDb_[b].store(staticManualGain, std::memory_order_relaxed);
        }
    }
    if (presetId != static_cast<int>(AdpPreset::AUTO_DETECT)) {
        visDetectedPreset_.store(presetId, std::memory_order_relaxed);
    }
}

void AdaptiveEqModule::setPreset(int presetId) {
    int clamped = std::max(0, std::min(presetId, ADP_PRESET_COUNT - 1));
    activePreset_.store(clamped, std::memory_order_relaxed);
    refreshTargetSnapshot();
}

void AdaptiveEqModule::setParams(float recover, float tame, float bias, float brighten, float hpfFreq, float lpfFreq) {
    recover_.store(clampf(recover, 0.0f, 1.0f), std::memory_order_relaxed);
    tame_.store(clampf(tame, 0.0f, 1.0f), std::memory_order_relaxed);
    bias_.store(clampf(bias, -1.0f, 1.0f), std::memory_order_relaxed);
    brighten_.store(clampf(brighten, -1.0f, 1.0f), std::memory_order_relaxed);
    float safeHpf = clampf(hpfFreq, 20.0f, 10000.0f);
    float safeLpf = clampf(lpfFreq, 200.0f, 20000.0f);
    if (safeHpf > safeLpf * 0.85f) {
        safeHpf = std::max(20.0f, safeLpf * 0.85f);
    }
    hpfFreq_.store(safeHpf, std::memory_order_relaxed);
    lpfFreq_.store(safeLpf, std::memory_order_relaxed);
    refreshTargetSnapshot();
}

void AdaptiveEqModule::setExtendedParams(
    bool msEnabled,
    float sideWidth,
    float sideTameFactor,
    int calibrationId,
    float calibrationMix,
    bool limiterEnabled,
    float ceilingDb,
    float limiterReleaseMs
) {
    msEnabled_.store(msEnabled, std::memory_order_relaxed);
    sideWidth_.store(clampf(sideWidth, 0.0f, 2.0f), std::memory_order_relaxed);
    sideTameFactor_.store(clampf(sideTameFactor, 0.0f, 1.0f), std::memory_order_relaxed);
    calibrationId_.store(std::max(0, std::min(calibrationId, ADP_CALIBRATION_COUNT - 1)), std::memory_order_relaxed);
    calibrationMix_.store(clampf(calibrationMix, 0.0f, 1.0f), std::memory_order_relaxed);
    limiterEnabled_.store(limiterEnabled, std::memory_order_relaxed);
    ceilingDb_.store(clampf(ceilingDb, -6.0f, 0.0f), std::memory_order_relaxed);
    limiterReleaseMs_.store(clampf(limiterReleaseMs, 10.0f, 300.0f), std::memory_order_relaxed);
    refreshTargetSnapshot();
}

void AdaptiveEqModule::setStereoLabParams(int stereoMode, int spreadProfile, bool monoCompatEnabled) {
    stereoMode_.store(clampf(static_cast<float>(stereoMode), 0.0f, 3.0f), std::memory_order_relaxed);
    stereoSpreadProfile_.store(clampf(static_cast<float>(spreadProfile), 0.0f, 2.0f), std::memory_order_relaxed);
    monoCompatEnabled_.store(monoCompatEnabled, std::memory_order_relaxed);
}

void AdaptiveEqModule::setManualBandBrush(int centerBand, float deltaDb) {
    if (centerBand < 0 || centerBand >= ADP_NUM_BANDS) return;
    constexpr float sigma = 1.65f;
    constexpr float invTwoSigmaSq = 1.0f / (2.0f * sigma * sigma);
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        float dist = static_cast<float>(b - centerBand);
        if (std::abs(dist) > 5.0f) continue;
        float w = std::exp(-(dist * dist) * invTwoSigmaSq);
        float prev = manualOffsetsDb_[b].load(std::memory_order_relaxed);
        float next = clampf(prev + deltaDb * w, -12.0f, 12.0f);
        manualOffsetsDb_[b].store(next, std::memory_order_relaxed);
    }
    refreshTargetSnapshot();
}

void AdaptiveEqModule::setManualOffsets(const float* offsets32) {
    if (!offsets32) return;
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        manualOffsetsDb_[b].store(clampf(offsets32[b], -12.0f, 12.0f), std::memory_order_relaxed);
    }
    refreshTargetSnapshot();
}

void AdaptiveEqModule::resetManualOffsets() {
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        manualOffsetsDb_[b].store(0.0f, std::memory_order_relaxed);
    }
    refreshTargetSnapshot();
}

bool AdaptiveEqModule::analyzeReferencePcm(const float* monoSamples, int numFrames, int sampleRate) {
    if (!monoSamples || numFrames < 1024 || sampleRate < 8000) return false;

    const double sr = static_cast<double>(sampleRate);
    const double maxFreq = sr * 0.45;
    AdpBiquadCoeffs refCoeffs[ADP_NUM_BANDS]{};
    AdpBiquadState refStates[ADP_NUM_BANDS]{};
    double energyAccum[ADP_NUM_BANDS]{};

    for (int i = 0; i < ADP_NUM_BANDS; ++i) {
        const double t = static_cast<double>(i) / static_cast<double>(ADP_NUM_BANDS - 1);
        const double freq = std::min(20.0 * std::pow(1000.0, t), maxFreq);
        const double w0 = 2.0 * M_PI * freq / sr;
        const double sinW = std::sin(w0);
        const double cosW = std::cos(w0);
        const double alpha = sinW / (2.0 * kEnvQ);
        const double a0 = 1.0 + alpha;
        refCoeffs[i].nb0 = static_cast<float>(alpha / a0);
        refCoeffs[i].na1 = static_cast<float>((-2.0 * cosW) / a0);
        refCoeffs[i].na2 = static_cast<float>((1.0 - alpha) / a0);
    }

    // Analyze in chunks of 256 samples, skipping near-silent sections (< -58 dBFS RMS)
    constexpr int kChunk = 256;
    const float silenceThreshSq = 1.5e-6f; // ~ -58 dBFS
    int activeFrames = 0;

    for (int start = 0; start + kChunk <= numFrames; start += kChunk) {
        double chunkEnergy = 0.0;
        for (int n = 0; n < kChunk; ++n) {
            float x = monoSamples[start + n];
            if (!std::isfinite(x)) x = 0.0f;
            chunkEnergy += static_cast<double>(x) * static_cast<double>(x);
        }
        if (chunkEnergy / static_cast<double>(kChunk) < silenceThreshSq) {
            continue;
        }

        for (int n = 0; n < kChunk; ++n) {
            float x = monoSamples[start + n];
            if (!std::isfinite(x)) x = 0.0f;
            for (int b = 0; b < ADP_NUM_BANDS; ++b) {
                const AdpBiquadCoeffs& ec = refCoeffs[b];
                AdpBiquadState& st = refStates[b];
                const float y = ec.nb0 * x + st.z1;
                st.z1 = -ec.na1 * y + st.z2 + kDenormalGuard;
                st.z2 = -ec.nb0 * x - ec.na2 * y;
                energyAccum[b] += static_cast<double>(y) * static_cast<double>(y);
            }
        }
        activeFrames += kChunk;
    }

    if (activeFrames < kChunk) {
        // Fallback if track is very quiet overall: process all samples
        std::memset(refStates, 0, sizeof(refStates));
        std::memset(energyAccum, 0, sizeof(energyAccum));
        for (int n = 0; n < numFrames; ++n) {
            float x = std::isfinite(monoSamples[n]) ? monoSamples[n] : 0.0f;
            for (int b = 0; b < ADP_NUM_BANDS; ++b) {
                const AdpBiquadCoeffs& ec = refCoeffs[b];
                AdpBiquadState& st = refStates[b];
                const float y = ec.nb0 * x + st.z1;
                st.z1 = -ec.na1 * y + st.z2 + kDenormalGuard;
                st.z2 = -ec.nb0 * x - ec.na2 * y;
                energyAccum[b] += static_cast<double>(y) * static_cast<double>(y);
            }
        }
        activeFrames = numFrames;
    }

    // Match the exact RMS-to-abs ratio calibration of updateControlBlock (abs mean ~ 0.85 * rms)
    float bandDb[ADP_NUM_BANDS]{};
    float activeSum = 0.0f;
    int activeCount = 0;
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        double meanSq = energyAccum[b] / static_cast<double>(std::max(1, activeFrames));
        float rmsEst = static_cast<float>(std::sqrt(std::max(meanSq, 1e-14))) * 0.85f;
        bandDb[b] = linToDb(rmsEst);
        if (b >= 3 && b <= 28) {
            activeSum += bandDb[b];
            activeCount++;
        }
    }

    const float avgDb = (activeCount > 0) ? (activeSum / static_cast<float>(activeCount)) : -48.0f;
    float relDb[ADP_NUM_BANDS]{};
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        relDb[b] = bandDb[b] - avgDb;
    }

    // Subtle 3-tap perceptual smoothing [0.15, 0.70, 0.15] preserving exact curve shape
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        float val;
        if (b == 0) val = 0.85f * relDb[0] + 0.15f * relDb[1];
        else if (b == ADP_NUM_BANDS - 1) val = 0.15f * relDb[b - 1] + 0.85f * relDb[b];
        else val = 0.15f * relDb[b - 1] + 0.70f * relDb[b] + 0.15f * relDb[b + 1];
        referenceTargetDb_[b].store(clampf(val, -14.0f, 14.0f), std::memory_order_relaxed);
    }

    hasReferenceCurve_.store(true, std::memory_order_relaxed);
    setPreset(static_cast<int>(AdpPreset::REFERENCE_TRACK));
    return true;
}

void AdaptiveEqModule::setReferenceCurve(const float* targetDb32) {
    if (!targetDb32) return;
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        referenceTargetDb_[b].store(clampf(targetDb32[b], -14.0f, 14.0f), std::memory_order_relaxed);
    }
    hasReferenceCurve_.store(true, std::memory_order_relaxed);
    refreshTargetSnapshot();
}

void AdaptiveEqModule::getReferenceCurve(float* outTargetDb32) const {
    if (!outTargetDb32) return;
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        outTargetDb32[b] = referenceTargetDb_[b].load(std::memory_order_relaxed);
    }
}

void AdaptiveEqModule::getManualOffsets(float* outOffsets32) const {
    if (!outOffsets32) return;
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        outOffsets32[b] = manualOffsetsDb_[b].load(std::memory_order_relaxed);
    }
}

void AdaptiveEqModule::getVisualizerState(
    float* outTargetDb,
    float* outDynamicGainDb,
    float* outInputDb,
    int* outDetectedPreset
) const {
    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        if (outTargetDb) {
            outTargetDb[b] = visTargetDb_[b].load(std::memory_order_relaxed);
        }
        if (outDynamicGainDb) {
            outDynamicGainDb[b] = visDynamicGainDb_[b].load(std::memory_order_relaxed);
        }
        if (outInputDb) {
            outInputDb[b] = visInputDb_[b].load(std::memory_order_relaxed);
        }
    }
    if (outDetectedPreset) {
        *outDetectedPreset = visDetectedPreset_.load(std::memory_order_relaxed);
    }
}

void AdaptiveEqModule::getStereoTelemetry(
    float& outCorrelation,
    float& outEffectiveWidth,
    float& outMonoGuardAmount
) const {
    outCorrelation = visCorrelation_.load(std::memory_order_relaxed);
    outEffectiveWidth = visEffectiveWidth_.load(std::memory_order_relaxed);
    outMonoGuardAmount = visMonoGuardAmount_.load(std::memory_order_relaxed);
}

void AdaptiveEqModule::updateControlBlock(
    int presetId,
    float recover,
    float tame,
    float bias,
    float brighten,
    float hpfFreq,
    float lpfFreq,
    bool msEnabled,
    float sideWidth,
    float sideTameFactor,
    int stereoMode,
    int spreadProfile,
    int calibrationId,
    float calibrationMix,
    float dtSec
) {
    float lowSum = 0.0f;
    float midSum = 0.0f;
    float highSum = 0.0f;
    float activeDbSum = 0.0f;
    int activeBandCount = 0;
    float midBandTotal = 0.0f;
    float sideBandTotal = 0.0f;

    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        float primaryEnv = msEnabled ? std::max(envL_[b], envR_[b] * 0.7f) : (0.5f * (envL_[b] + envR_[b]));
        float dbPrimary = linToDb(primaryEnv);
        inputBandDb_[b] = dbPrimary;
        inputSideBandDb_[b] = linToDb(envR_[b]);

        if (b <= 8) lowSum += primaryEnv;
        else if (b <= 22) midSum += primaryEnv;
        else highSum += primaryEnv;

        if (b >= 3 && b <= 28) {
            activeDbSum += dbPrimary;
            activeBandCount++;
            midBandTotal += envL_[b];
            sideBandTotal += envR_[b];
        }
    }

    const float totalEnergy = std::max(lowSum + midSum + highSum, 1e-6f);
    const float rawSubRatio = lowSum / totalEnergy;
    const float rawHighRatio = highSum / totalEnergy;
    const float rawCrestDb = clampf(linToDb(broadbandPeak_ / std::max(broadbandRms_, 1e-6f)), 3.0f, 22.0f);

    const float ratioAlpha = clampf(dtSec / 0.35f, 0.005f, 0.25f);
    smoothSubRatio_ += ratioAlpha * (rawSubRatio - smoothSubRatio_);
    smoothHighRatio_ += ratioAlpha * (rawHighRatio - smoothHighRatio_);
    smoothCrestDb_ += ratioAlpha * (rawCrestDb - smoothCrestDb_);

    if (presetId == static_cast<int>(AdpPreset::AUTO_DETECT)) {
        float weights[ADP_PRESET_COUNT]{};
        float weightSum = 0.0f;
        int bestIdx = 1;
        float bestWeight = -1.0f;

        for (int p = 1; p <= 8; ++p) {
            if (p == static_cast<int>(AdpPreset::FLAT_STUDIO)) continue;
            const AdpProfile& prof = profiles_[p];
            float dSub = (smoothSubRatio_ - prof.subRatio) * 8.0f;
            float dHigh = (smoothHighRatio_ - prof.highRatio) * 8.0f;
            float dCrest = (smoothCrestDb_ - prof.crestDb) * 0.25f;
            float distSq = dSub * dSub + dHigh * dHigh + dCrest * dCrest;
            float w = std::exp(-distSq * 1.4f);
            weights[p] = w;
            weightSum += w;
            if (w > bestWeight) {
                bestWeight = w;
                bestIdx = p;
            }
        }
        visDetectedPreset_.store(bestIdx, std::memory_order_relaxed);

        const float autoMorphAlpha = clampf(dtSec / 0.25f, 0.01f, 0.2f);
        for (int b = 0; b < ADP_NUM_BANDS; ++b) {
            float blended = 0.0f;
            if (weightSum > 1e-6f) {
                for (int p = 1; p <= 8; ++p) {
                    if (weights[p] > 0.0f) {
                        blended += profiles_[p].targetDb[b] * (weights[p] / weightSum);
                    }
                }
            } else {
                blended = profiles_[1].targetDb[b];
            }
            autoTargetDb_[b] += autoMorphAlpha * (blended - autoTargetDb_[b]);
        }
    } else {
        visDetectedPreset_.store(presetId, std::memory_order_relaxed);
    }

    const float avgBandDb = (activeBandCount > 0) ? (activeDbSum / static_cast<float>(activeBandCount)) : -48.0f;
    const bool isSignalPresent = avgBandDb > -65.0f;
    const bool hasRef = hasReferenceCurve_.load(std::memory_order_relaxed);

    // Compute adaptive macro stereo dynamics when using Psychoacoustic / Dynamic Spread modes
    float targetMacroSide = 1.0f;
    if (msEnabled && isSignalPresent && stereoMode != static_cast<int>(AdpStereoMode::CLASSIC_MS)) {
        const float sideRatio = clampf(sideBandTotal / std::max(midBandTotal, 1e-5f), 0.0f, 1.5f);
        const float widthDrive = std::abs(sideWidth - 1.0f);
        if (stereoMode == static_cast<int>(AdpStereoMode::PSYCHO_HAAS_AIR)) {
            // Subtle adaptive air-bloom responsive to high-frequency density
            targetMacroSide = 1.0f + clampf((0.28f - smoothHighRatio_) * 0.6f, -0.15f, 0.22f) * widthDrive;
        } else if (stereoMode == static_cast<int>(AdpStereoMode::DYNAMIC_SPECTRAL_SPREAD)) {
            // Adaptive M/S auto-balance: blooms quiet side signals, reins in overloaded side
            targetMacroSide = clampf(1.18f - sideRatio * 0.42f, 0.72f, 1.32f);
        } else if (stereoMode == static_cast<int>(AdpStereoMode::CENTER_LOCK_VELVET)) {
            // Protects vocal/kick transient focus on tight crest signals, opens sustain
            const float crestFactor = clampf((smoothCrestDb_ - 7.0f) * 0.04f, -0.18f, 0.20f);
            targetMacroSide = 1.0f - crestFactor * 0.7f;
        }
    }
    const float macroAlpha = clampf(dtSec / 0.060f, 0.02f, 0.35f);
    dynamicSideMacroScale_ += macroAlpha * (targetMacroSide - dynamicSideMacroScale_);

    const float attackAlpha = clampf(dtSec / 0.025f, 0.02f, 0.5f);
    const float releaseAlpha = clampf(dtSec / 0.130f, 0.01f, 0.25f);
    const float logHpf = std::log2(std::max(hpfFreq, 20.0f));
    const float logLpf = std::log2(std::max(lpfFreq, 200.0f));

    const float recoverBiasMult = 1.0f + 0.35f * bias;
    const float tameBiasMult = 1.0f - 0.35f * bias;
    const int calProfileIdx = std::max(0, std::min(calibrationId, ADP_CALIBRATION_COUNT - 1));
    const float widthStrength = clampf(sideWidth - 1.0f, -1.0f, 1.0f);

    for (int b = 0; b < ADP_NUM_BANDS; ++b) {
        const float manualDb = manualOffsetsDb_[b].load(std::memory_order_relaxed);
        float baseTarget = 0.0f;
        if (presetId == static_cast<int>(AdpPreset::AUTO_DETECT)) {
            baseTarget = autoTargetDb_[b];
        } else if (presetId == static_cast<int>(AdpPreset::REFERENCE_TRACK) && hasRef) {
            baseTarget = referenceTargetDb_[b].load(std::memory_order_relaxed);
        } else {
            baseTarget = profiles_[presetId].targetDb[b];
        }

        const float normPos = static_cast<float>(b) / static_cast<float>(ADP_NUM_BANDS - 1);
        const float highTiltPos = clampf((normPos - 0.52f) / 0.48f, 0.0f, 1.0f);
        const float brightenDb = brighten * 4.5f * (highTiltPos * highTiltPos * (3.0f - 2.0f * highTiltPos));
        const float tiltCentered = (normPos - 0.5f) * 2.0f;
        const float biasTiltDb = bias * 2.2f * tiltCentered;
        const float calDb = calibrationProfiles_[calProfileIdx][b] * calibrationMix;

        const float effectiveTarget = clampf(baseTarget + manualDb + brightenDb + biasTiltDb + calDb, -14.0f, 14.0f);
        currentTargetDb_[b] = effectiveTarget;

        const float logF = std::log2(bandFreqs_[b]);
        float hpfWeight = 1.0f;
        if (hpfFreq > 20.5f) {
            float t = clampf((logF - (logHpf - 0.45f)) / 0.70f, 0.0f, 1.0f);
            hpfWeight = t * t * (3.0f - 2.0f * t);
        }
        float lpfWeight = 1.0f;
        if (lpfFreq < 19950.0f) {
            float t = clampf(((logLpf + 0.45f) - logF) / 0.70f, 0.0f, 1.0f);
            lpfWeight = t * t * (3.0f - 2.0f * t);
        }
        const float windowWeight = hpfWeight * lpfWeight;

        float desiredGainDb = 0.0f;
        float desiredSideGainDb = 0.0f;

        if (presetId == static_cast<int>(AdpPreset::CUSTOM_MANUAL)) {
            float dynComp = 0.0f;
            float dynSide = 0.0f;
            if (isSignalPresent) {
                float relDb = inputBandDb_[b] - avgBandDb;
                float err = effectiveTarget - relDb;
                dynComp = (err > 0.0f)
                    ? clampf(err * recover * 0.55f * recoverBiasMult, 0.0f, 7.0f)
                    : clampf(err * tame * 0.55f * tameBiasMult, -7.0f, 0.0f);

                if (msEnabled) {
                    float relSide = inputSideBandDb_[b] - avgBandDb;
                    float errSide = effectiveTarget - relSide;
                    dynSide = (errSide > 0.0f)
                        ? clampf(errSide * recover * 0.55f * recoverBiasMult, 0.0f, 7.0f)
                        : clampf(errSide * (tame + sideTameFactor * 0.35f) * 0.55f * tameBiasMult, -8.5f, 0.0f);
                }
            }
            const float manualStatic = (manualDb + brightenDb + biasTiltDb + calDb) * 0.90f;
            desiredGainDb = clampf(manualStatic + dynComp, -14.0f, 14.0f);
            desiredSideGainDb = msEnabled ? clampf(manualStatic + dynSide, -14.0f, 14.0f) : desiredGainDb;
        } else if (isSignalPresent) {
            float relDb = inputBandDb_[b] - avgBandDb;
            float errorDb = effectiveTarget - relDb;
            // Full +-14 dB adaptive matching range so 100% Recover/Tame faithfully hits target/reference curves
            if (errorDb > 0.0f) {
                desiredGainDb = clampf(errorDb * recover * recoverBiasMult, 0.0f, 14.0f);
            } else {
                desiredGainDb = clampf(errorDb * tame * tameBiasMult, -14.0f, 0.0f);
            }

            if (msEnabled) {
                float relSideDb = inputSideBandDb_[b] - avgBandDb;
                float errSideDb = effectiveTarget - relSideDb;
                if (errSideDb > 0.0f) {
                    desiredSideGainDb = clampf(errSideDb * recover * recoverBiasMult * (1.0f - 0.32f * sideTameFactor), 0.0f, 12.0f);
                } else {
                    float extraSideTame = clampf(tame + sideTameFactor * 0.45f, 0.0f, 1.35f);
                    desiredSideGainDb = clampf(errSideDb * extraSideTame * tameBiasMult, -14.0f, 0.0f);
                }
            } else {
                desiredSideGainDb = desiredGainDb;
            }
        }

        // Dynamic per-band psychoacoustic stereo width shaping in Side EQ
        if (msEnabled && isSignalPresent && stereoMode != static_cast<int>(AdpStereoMode::CLASSIC_MS)) {
            float spreadTiltDb = 0.0f;
            const float freq = bandFreqs_[b];

            if (stereoMode == static_cast<int>(AdpStereoMode::PSYCHO_HAAS_AIR)) {
                // Keep sub centered, bloom psychoacoustic stereo air smoothly above 400 Hz
                float airWeight = clampf((normPos - 0.38f) / 0.50f, 0.0f, 1.0f);
                float subCut = (freq < 140.0f) ? -3.5f * std::max(0.0f, widthStrength) : 0.0f;
                spreadTiltDb = subCut + airWeight * widthStrength * 3.8f;
            } else if (stereoMode == static_cast<int>(AdpStereoMode::DYNAMIC_SPECTRAL_SPREAD)) {
                // Per-band dynamic stereo adaptation driven by spectral error & EQ action!
                float relMid = inputBandDb_[b] - avgBandDb;
                float bandErr = effectiveTarget - relMid;
                float spaceLift = (bandErr > 0.0f)
                    ? clampf(bandErr * recover * 0.45f, 0.0f, 3.6f)
                    : clampf(bandErr * (0.25f + sideTameFactor * 0.35f), -4.2f, 0.0f);
                float bandWeight = clampf((normPos - 0.25f) / 0.55f, 0.15f, 1.0f);
                spreadTiltDb = spaceLift * bandWeight * clampf(sideWidth, 0.2f, 1.8f);
            } else if (stereoMode == static_cast<int>(AdpStereoMode::CENTER_LOCK_VELVET)) {
                // Lock 100-700 Hz vocal/bass core in Mid; expand >900 Hz silky air on Side
                float coreDamp = (freq >= 80.0f && freq <= 750.0f) ? -2.4f : 0.0f;
                float velvetLift = (freq > 900.0f) ? clampf((normPos - 0.55f) / 0.40f, 0.0f, 1.0f) * widthStrength * 4.2f : 0.0f;
                spreadTiltDb = coreDamp + velvetLift;
            }

            if (spreadProfile == static_cast<int>(AdpStereoSpreadProfile::BASS_SAFE_160HZ) && freq < 160.0f) {
                spreadTiltDb -= 4.0f;
            } else if (spreadProfile == static_cast<int>(AdpStereoSpreadProfile::HIGH_AIR_1800HZ) && freq < 1800.0f) {
                spreadTiltDb -= 2.5f * (1.0f - clampf(normPos / 0.65f, 0.0f, 1.0f));
            }

            desiredSideGainDb = clampf(desiredSideGainDb + spreadTiltDb, -15.0f, 15.0f);
        }

        desiredGainDb *= windowWeight;
        desiredSideGainDb *= windowWeight;

        const float diffMid = desiredGainDb - smoothedGainsDb_[b];
        const float alphaMid = (std::abs(desiredGainDb) > std::abs(smoothedGainsDb_[b])) ? attackAlpha : releaseAlpha;
        smoothedGainsDb_[b] += alphaMid * diffMid;

        if (msEnabled) {
            const float diffSide = desiredSideGainDb - smoothedGainsSideDb_[b];
            const float alphaSide = (std::abs(desiredSideGainDb) > std::abs(smoothedGainsSideDb_[b])) ? attackAlpha : releaseAlpha;
            smoothedGainsSideDb_[b] += alphaSide * diffSide;
        } else {
            smoothedGainsSideDb_[b] = smoothedGainsDb_[b];
        }

        if (std::abs(smoothedGainsDb_[b] - lastMidCoeffGainDb_[b]) > 0.02f) {
            updatePeakingCoeffs(b, smoothedGainsDb_[b], midPeakCoeffs_[b]);
            lastMidCoeffGainDb_[b] = smoothedGainsDb_[b];
        }
        if (std::abs(smoothedGainsSideDb_[b] - lastSideCoeffGainDb_[b]) > 0.02f) {
            updatePeakingCoeffs(b, smoothedGainsSideDb_[b], sidePeakCoeffs_[b]);
            lastSideCoeffGainDb_[b] = smoothedGainsSideDb_[b];
        }

        visTargetDb_[b].store(effectiveTarget, std::memory_order_relaxed);
        visDynamicGainDb_[b].store(smoothedGainsDb_[b], std::memory_order_relaxed);
        visInputDb_[b].store(clampf(inputBandDb_[b] - avgBandDb, -24.0f, 18.0f), std::memory_order_relaxed);
    }
}

void AdaptiveEqModule::process(float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0) return;

    const int presetId = std::max(0, std::min(activePreset_.load(std::memory_order_relaxed), ADP_PRESET_COUNT - 1));
    const float recover = recover_.load(std::memory_order_relaxed);
    const float tame = tame_.load(std::memory_order_relaxed);
    const float bias = bias_.load(std::memory_order_relaxed);
    const float brighten = brighten_.load(std::memory_order_relaxed);
    const float hpfFreq = hpfFreq_.load(std::memory_order_relaxed);
    const float lpfFreq = lpfFreq_.load(std::memory_order_relaxed);

    const bool msEnabled = msEnabled_.load(std::memory_order_relaxed);
    const float sideWidth = sideWidth_.load(std::memory_order_relaxed);
    const float sideTameFactor = sideTameFactor_.load(std::memory_order_relaxed);
    const int stereoMode = stereoMode_.load(std::memory_order_relaxed);
    const int spreadProfile = stereoSpreadProfile_.load(std::memory_order_relaxed);
    const bool monoCompatEnabled = monoCompatEnabled_.load(std::memory_order_relaxed);
    const int calibrationId = std::max(0, std::min(calibrationId_.load(std::memory_order_relaxed), ADP_CALIBRATION_COUNT - 1));
    const float calibrationMix = calibrationMix_.load(std::memory_order_relaxed);
    const bool limiterEnabled = limiterEnabled_.load(std::memory_order_relaxed);
    const float ceilingLin = dbToLin(clampf(ceilingDb_.load(std::memory_order_relaxed), -6.0f, 0.0f));
    const float limRelMs = clampf(limiterReleaseMs_.load(std::memory_order_relaxed), 10.0f, 300.0f);

    if (msEnabled != prevMsEnabled_) {
        std::memset(envBpL_, 0, sizeof(envBpL_));
        std::memset(envBpR_, 0, sizeof(envBpR_));
        std::memset(eqMidState_, 0, sizeof(eqMidState_));
        std::memset(eqSideState_, 0, sizeof(eqSideState_));
        std::memset(&sideHpfState_, 0, sizeof(sideHpfState_));
        std::memset(&sideAirState_, 0, sizeof(sideAirState_));
        sideAp1Z_ = 0.0f;
        sideAp2Z_ = 0.0f;
        prevMsEnabled_ = msEnabled;
    }
    if (stereoMode != prevStereoMode_) {
        sideAp1Z_ = 0.0f;
        sideAp2Z_ = 0.0f;
        prevStereoMode_ = stereoMode;
    }

    const float sr = std::max(8000.0f, sampleRateF_);
    const float envAtk = 1.0f - std::exp(-1.0f / (0.015f * sr));
    const float envRel = 1.0f - std::exp(-1.0f / (0.140f * sr));
    const float broadRel = 1.0f - std::exp(-1.0f / (0.250f * sr));
    const float limRel = 1.0f - std::exp(-1.0f / ((limRelMs * 0.001f) * sr));
    const float corrAlpha = 1.0f - std::exp(-1.0f / (0.035f * sr));
    const float guardAtk = 1.0f - std::exp(-1.0f / (0.018f * sr));
    const float guardRel = 1.0f - std::exp(-1.0f / (0.180f * sr));
    const float dtControlSec = static_cast<float>(kControlInterval) / sr;

    float minLimGain = 1.0f;
    float lastEffWidth = sideWidth;

    for (int n = 0; n < numFrames; ++n) {
        float inL = buffer[n * 2];
        float inR = buffer[n * 2 + 1];
        if (!std::isfinite(inL)) inL = 0.0f;
        if (!std::isfinite(inR)) inR = 0.0f;

        const float chA = msEnabled ? 0.5f * (inL + inR) : inL;
        const float chB = msEnabled ? 0.5f * (inL - inR) : inR;

        const float absBroad = msEnabled ? std::abs(chA) : (0.5f * (std::abs(inL) + std::abs(inR)));
        broadbandRms_ += (absBroad > broadbandRms_ ? envAtk : broadRel) * (absBroad - broadbandRms_);
        broadbandPeak_ = std::max(std::max(std::abs(inL), std::abs(inR)), broadbandPeak_ * 0.9995f);

        // 1. Update 32-band envelope detector
        for (int b = 0; b < ADP_NUM_BANDS; ++b) {
            const AdpBiquadCoeffs& ec = envCoeffs_[b];
            AdpBiquadState& eStateA = envBpL_[b];
            const float bpEnvA = ec.nb0 * chA + eStateA.z1;
            eStateA.z1 = -ec.na1 * bpEnvA + eStateA.z2 + kDenormalGuard;
            eStateA.z2 = -ec.nb0 * chA - ec.na2 * bpEnvA;

            AdpBiquadState& eStateB = envBpR_[b];
            const float bpEnvB = ec.nb0 * chB + eStateB.z1;
            eStateB.z1 = -ec.na1 * bpEnvB + eStateB.z2 + kDenormalGuard;
            eStateB.z2 = -ec.nb0 * chB - ec.na2 * bpEnvB;

            const float absEnvA = std::abs(bpEnvA);
            const float absEnvB = std::abs(bpEnvB);
            envL_[b] += (absEnvA > envL_[b] ? envAtk : envRel) * (absEnvA - envL_[b]);
            envR_[b] += (absEnvB > envR_[b] ? envAtk : envRel) * (absEnvB - envR_[b]);
        }

        // 2. Serial minimum-phase 32-band peaking EQ processing
        float procA = chA;
        float procB = chB;
        for (int b = 0; b < ADP_NUM_BANDS; ++b) {
            const AdpPeakingCoeffs& mc = midPeakCoeffs_[b];
            if (mc.active) {
                AdpBiquadState& st = eqMidState_[b];
                const float y = mc.b0 * procA + st.z1;
                st.z1 = mc.b1 * procA - mc.a1 * y + st.z2 + kDenormalGuard;
                st.z2 = mc.b2 * procA - mc.a2 * y;
                procA = y;
            }

            const AdpPeakingCoeffs& sc = msEnabled ? sidePeakCoeffs_[b] : midPeakCoeffs_[b];
            if (sc.active) {
                AdpBiquadState& st = eqSideState_[b];
                const float y = sc.b0 * procB + st.z1;
                st.z1 = sc.b1 * procB - sc.a1 * y + st.z2 + kDenormalGuard;
                st.z2 = sc.b2 * procB - sc.a2 * y;
                procB = y;
            }
        }

        if (++controlSampleCounter_ >= kControlInterval) {
            controlSampleCounter_ = 0;
            updateControlBlock(
                presetId, recover, tame, bias, brighten, hpfFreq, lpfFreq,
                msEnabled, sideWidth, sideTameFactor, stereoMode, spreadProfile,
                calibrationId, calibrationMix, dtControlSec
            );
        }

        float outL = 0.0f;
        float outR = 0.0f;

        if (msEnabled) {
            // 3. Frequency-selective stereo spread filtering on Side channel
            float shapedSide = procB;
            if (spreadProfile == static_cast<int>(AdpStereoSpreadProfile::BASS_SAFE_160HZ)) {
                const float y = sideHpf160Coeffs_.b0 * shapedSide + sideHpfState_.z1;
                sideHpfState_.z1 = sideHpf160Coeffs_.b1 * shapedSide - sideHpf160Coeffs_.a1 * y + sideHpfState_.z2 + kDenormalGuard;
                sideHpfState_.z2 = sideHpf160Coeffs_.b2 * shapedSide - sideHpf160Coeffs_.a2 * y;
                shapedSide = y;
            } else if (spreadProfile == static_cast<int>(AdpStereoSpreadProfile::HIGH_AIR_1800HZ)) {
                const float hi = sideHpf1800Coeffs_.b0 * shapedSide + sideAirState_.z1;
                sideAirState_.z1 = sideHpf1800Coeffs_.b1 * shapedSide - sideHpf1800Coeffs_.a1 * hi + sideAirState_.z2 + kDenormalGuard;
                sideAirState_.z2 = sideHpf1800Coeffs_.b2 * shapedSide - sideHpf1800Coeffs_.a2 * hi;
                const float lo = shapedSide - hi;
                // Keep low/mids below 1.8 kHz at neutral 1.0x width while width slider acts on >1.8 kHz air
                const float airBoost = shapedSide - lo + lo * (1.0f / std::max(sideWidth, 0.25f));
                shapedSide = (sideWidth > 1.0f) ? (lo * 0.65f + hi * 1.18f) : (lo * 0.85f + hi);
                (void)airBoost;
            }

            // 4. Psychoacoustic Side spatial decorrelation (All-Pass ONLY on Side -> zero mono comb!)
            if (stereoMode == static_cast<int>(AdpStereoMode::PSYCHO_HAAS_AIR)) {
                const float ap1 = sideAp1Coeff_ * shapedSide + sideAp1Z_;
                sideAp1Z_ = shapedSide - sideAp1Coeff_ * ap1 + kDenormalGuard;
                const float ap2 = sideAp2Coeff_ * ap1 + sideAp2Z_;
                sideAp2Z_ = ap1 - sideAp2Coeff_ * ap2 + kDenormalGuard;
                const float wetRatio = clampf(std::abs(sideWidth - 1.0f) * 0.75f + 0.25f, 0.0f, 0.85f);
                shapedSide = shapedSide * (1.0f - wetRatio) + ap2 * wetRatio;
            }

            // 5. Combine dynamic macro width + Mono Compatibility Phase Guard
            const float dynamicWidth = clampf(sideWidth * dynamicSideMacroScale_, 0.0f, 2.25f);
            float targetGuard = 1.0f;
            if (monoCompatEnabled && smoothCorr_ < 0.18f) {
                // Smoothly pull down Side width if stereo correlation drops toward phase cancellation
                targetGuard = clampf(0.15f + (smoothCorr_ + 0.45f) * 1.35f, 0.12f, 1.0f);
            }
            const float gAlpha = (targetGuard < monoGuardScale_) ? guardAtk : guardRel;
            monoGuardScale_ += gAlpha * (targetGuard - monoGuardScale_);

            const float effectiveWidth = clampf(dynamicWidth * monoGuardScale_, 0.0f, 2.25f);
            lastEffWidth = effectiveWidth;

            const float outSide = shapedSide * effectiveWidth;
            outL = procA + outSide;
            outR = procA - outSide;
        } else {
            monoGuardScale_ = 1.0f;
            lastEffWidth = 1.0f;
            outL = procA;
            outR = procB;
        }

        // 6. Real-time Stereo Phase Correlation Detector: corr = E[L*R] / sqrt(E[L^2] * E[R^2])
        corrProd_ += corrAlpha * (outL * outR - corrProd_);
        corrL2_ += corrAlpha * (outL * outL - corrL2_);
        corrR2_ += corrAlpha * (outR * outR - corrR2_);
        const float denom = std::sqrt(std::max(corrL2_ * corrR2_, 1e-12f));
        const float instCorr = (denom > 1e-6f) ? clampf(corrProd_ / denom, -1.0f, 1.0f) : 1.0f;
        smoothCorr_ += corrAlpha * (instCorr - smoothCorr_);

        // 7. Output Brickwall Limiter
        if (limiterEnabled) {
            const float peak = std::max(std::abs(outL), std::abs(outR));
            const float targetGain = (peak > ceilingLin && peak > 1e-9f) ? (ceilingLin / peak) : 1.0f;
            if (targetGain < limiterGainEnv_) {
                limiterGainEnv_ = targetGain;
            } else {
                limiterGainEnv_ += limRel * (1.0f - limiterGainEnv_);
            }
            if (limiterGainEnv_ < minLimGain) {
                minLimGain = limiterGainEnv_;
            }
            outL = clampf(outL * limiterGainEnv_, -ceilingLin, ceilingLin);
            outR = clampf(outR * limiterGainEnv_, -ceilingLin, ceilingLin);
        } else {
            limiterGainEnv_ = 1.0f;
        }

        buffer[n * 2] = outL;
        buffer[n * 2 + 1] = outR;
    }

    visLimiterGrDb_.store(limiterEnabled ? clampf(linToDb(minLimGain), -24.0f, 0.0f) : 0.0f, std::memory_order_relaxed);
    visCorrelation_.store(smoothCorr_, std::memory_order_relaxed);
    visEffectiveWidth_.store(lastEffWidth, std::memory_order_relaxed);
    visMonoGuardAmount_.store(clampf(1.0f - monoGuardScale_, 0.0f, 1.0f), std::memory_order_relaxed);
}
