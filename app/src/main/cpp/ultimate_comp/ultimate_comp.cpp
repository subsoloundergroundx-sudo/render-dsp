#include "ultimate_comp.h"
#include <algorithm>
#include <cmath>

namespace ultimate_comp {

UltimateComp::UltimateComp() {
    params_[P_INPUT_GAIN_DB].store(0.0f, std::memory_order_relaxed);
    params_[P_THRESHOLD_DB].store(-15.0f, std::memory_order_relaxed);
    params_[P_RATIO].store(4.0f, std::memory_order_relaxed);
    params_[P_AUTO_RATIO].store(0.0f, std::memory_order_relaxed);
    params_[P_ATTACK_MS].store(10.0f, std::memory_order_relaxed);
    params_[P_AUTO_RECOVERY].store(1.0f, std::memory_order_relaxed);
    params_[P_RELEASE_MS].store(250.0f, std::memory_order_relaxed);
    params_[P_LOOKAHEAD_MS].store(5.0f, std::memory_order_relaxed);
    params_[P_LOOKAHEAD_SAFE].store(0.0f, std::memory_order_relaxed);
    params_[P_VOICING].store(0.0f, std::memory_order_relaxed);
    params_[P_SATURATION_DRIVE].store(0.25f, std::memory_order_relaxed);
    params_[P_MIX_PARALLEL].store(1.0f, std::memory_order_relaxed);
    params_[P_STEREO_LINK].store(1.0f, std::memory_order_relaxed);
    params_[P_MS_MODE].store(0.0f, std::memory_order_relaxed);
    params_[P_SIDE_THR_OFFSET_DB].store(0.0f, std::memory_order_relaxed);
    params_[P_STEREO_WIDTH].store(1.0f, std::memory_order_relaxed);
    params_[P_MONO_GUARD].store(1.0f, std::memory_order_relaxed);
    params_[P_MONO_FREQ_HZ].store(140.0f, std::memory_order_relaxed);
    params_[P_SC_HPF_HZ].store(90.0f, std::memory_order_relaxed);
    params_[P_AUTO_GAIN].store(1.0f, std::memory_order_relaxed);
    params_[P_OUTPUT_GAIN_DB].store(0.0f, std::memory_order_relaxed);
    params_[P_SAFETY_CEILING].store(1.0f, std::memory_order_relaxed);
    params_[P_HQ_OVERSAMPLING].store(1.0f, std::memory_order_relaxed);
    params_[P_BYPASS].store(0.0f, std::memory_order_relaxed);
    params_[P_LINEAR_PHASE_4].store(0.0f, std::memory_order_relaxed);
    prepare(48000.0f, 2048);
}

void UltimateComp::prepare(float sr, int maxBlock) {
    sr_ = (sr > 0.0f) ? sr : 48000.0f;
    maxBlock_ = std::max(maxBlock, 256);

    inGainSm_.prepare(sr_, 20.0f);
    outGainSm_.prepare(sr_, 20.0f);
    mixSm_.prepare(sr_, 20.0f);
    widthSm_.prepare(sr_, 20.0f);
    bypassSm_.prepare(sr_, 15.0f);

    detL_.prepare(sr_);
    detR_.prepare(sr_);
    balL_.prepare(sr_);
    balR_.prepare(sr_);
    audioDelay_.prepare(sr_, 25.0f);
    dryDelay_.prepare(sr_, 25.0f);
    grWindowL_.prepare(static_cast<int>(sr_ * 0.025f) + 16);
    grWindowR_.prepare(static_cast<int>(sr_ * 0.025f) + 16);
    smart_.prepare(sr_);
    saturator_.prepare(sr_, maxBlock_);
    msProc_.prepare(sr_);
    meters_.prepare(sr_);

    planarL_.assign(maxBlock_, 0.0f);
    planarR_.assign(maxBlock_, 0.0f);
    dryL_.assign(maxBlock_, 0.0f);
    dryR_.assign(maxBlock_, 0.0f);

    reset();
}

void UltimateComp::reset() {
    inGainSm_.reset(fastDbToLin(params_[P_INPUT_GAIN_DB].load(std::memory_order_relaxed)));
    outGainSm_.reset(fastDbToLin(params_[P_OUTPUT_GAIN_DB].load(std::memory_order_relaxed)));
    mixSm_.reset(params_[P_MIX_PARALLEL].load(std::memory_order_relaxed));
    widthSm_.reset(params_[P_STEREO_WIDTH].load(std::memory_order_relaxed));
    bypassSm_.reset(params_[P_BYPASS].load(std::memory_order_relaxed) > 0.5f ? 0.0f : 1.0f);

    detL_.reset(); detR_.reset();
    balL_.reset(); balR_.reset();
    audioDelay_.reset(); dryDelay_.reset();
    grWindowL_.reset(); grWindowR_.reset();
    smart_.reset();
    saturator_.reset();
    msProc_.reset();
    meters_.reset();
    prevGrL_ = prevGrR_ = 0.0f;
    autoGainDb_ = 0.0f;
    preRms_ = postRms_ = 0.0f;
}

void UltimateComp::setParam(int id, float v) {
    if (id >= 0 && id < P_COUNT) {
        params_[id].store(v, std::memory_order_relaxed);
        if (id == P_BYPASS) {
            setBypass(v > 0.5f);
        }
    }
}

float UltimateComp::getParam(int id) const {
    if (id >= 0 && id < P_COUNT) return params_[id].load(std::memory_order_relaxed);
    return 0.0f;
}

int UltimateComp::getLatencySamples() const {
    return audioDelay_.getDelaySamples() + saturator_.getLatencySamples();
}

void UltimateComp::process(float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0) return;
    enableFtzDaz();

    int offset = 0;
    while (offset < numFrames) {
        int chunk = std::min(numFrames - offset, maxBlock_);
        for (int i = 0; i < chunk; ++i) {
            planarL_[i] = buffer[(offset + i) * 2];
            planarR_[i] = buffer[(offset + i) * 2 + 1];
        }
        processPlanar(planarL_.data(), planarR_.data(), chunk);
        for (int i = 0; i < chunk; ++i) {
            buffer[(offset + i) * 2] = planarL_[i];
            buffer[(offset + i) * 2 + 1] = planarR_[i];
        }
        offset += chunk;
    }
}

void UltimateComp::processPlanar(float* L, float* R, int n) {
    if (!L || !R || n <= 0) return;

    int voicingIdx = std::clamp(static_cast<int>(params_[P_VOICING].load(std::memory_order_relaxed)), 0, 3);
    VoicingProfile vp = getVoicingProfile(voicingIdx);

    inGainSm_.setTarget(fastDbToLin(params_[P_INPUT_GAIN_DB].load(std::memory_order_relaxed)));
    outGainSm_.setTarget(fastDbToLin(params_[P_OUTPUT_GAIN_DB].load(std::memory_order_relaxed)));
    mixSm_.setTarget(std::clamp(params_[P_MIX_PARALLEL].load(std::memory_order_relaxed), 0.0f, 1.0f));
    widthSm_.setTarget(std::clamp(params_[P_STEREO_WIDTH].load(std::memory_order_relaxed), 0.0f, 2.0f));
    bypassSm_.setTarget((bypass_ || params_[P_BYPASS].load(std::memory_order_relaxed) > 0.5f) ? 0.0f : 1.0f);

    float scHpf = params_[P_SC_HPF_HZ].load(std::memory_order_relaxed);
    detL_.setHpfFreq(scHpf);
    detR_.setHpfFreq(scHpf);

    msProc_.setMonoGuard(params_[P_MONO_GUARD].load(std::memory_order_relaxed) > 0.5f,
                         params_[P_MONO_FREQ_HZ].load(std::memory_order_relaxed));

    float lookaheadMs = std::clamp(params_[P_LOOKAHEAD_MS].load(std::memory_order_relaxed), 0.0f, 20.0f);
    int laSamples = static_cast<int>(lookaheadMs * 0.001f * sr_);
    audioDelay_.setDelaySamples(laSamples);
    dryDelay_.setDelaySamples(laSamples + saturator_.getLatencySamples());

    bool autoRatio = params_[P_AUTO_RATIO].load(std::memory_order_relaxed) > 0.5f;
    bool autoRec = params_[P_AUTO_RECOVERY].load(std::memory_order_relaxed) > 0.5f;
    float effRatio = autoRatio ? smart_.getSmartRatio(1.5f, vp.maxRatio)
                               : std::clamp(params_[P_RATIO].load(std::memory_order_relaxed), 1.1f, vp.maxRatio);
    float effRelMs = autoRec ? smart_.getSmartReleaseMs()
                             : std::max(params_[P_RELEASE_MS].load(std::memory_order_relaxed), vp.minReleaseMs);
    float effAttMs = std::max(params_[P_ATTACK_MS].load(std::memory_order_relaxed), vp.minAttackMs);

    balL_.setTimes(effAttMs, effRelMs, voicingIdx == 0);
    balR_.setTimes(effAttMs, effRelMs, voicingIdx == 0);

    float thrDb = params_[P_THRESHOLD_DB].load(std::memory_order_relaxed);
    float sideOffDb = params_[P_SIDE_THR_OFFSET_DB].load(std::memory_order_relaxed);
    bool msMode = params_[P_MS_MODE].load(std::memory_order_relaxed) > 0.5f;
    float link = std::clamp(params_[P_STEREO_LINK].load(std::memory_order_relaxed), 0.0f, 1.0f);
    bool laSafe = params_[P_LOOKAHEAD_SAFE].load(std::memory_order_relaxed) > 0.5f;

    float inPkL = 0.0f, inPkR = 0.0f, maxGr = 0.0f;
    float preSumSq = 0.0f;

    for (int i = 0; i < n; ++i) {
        float gIn = inGainSm_.process();
        float xL = L[i] * gIn;
        float xR = R[i] * gIn;

        inPkL = std::max(inPkL, std::fabs(xL));
        inPkR = std::max(inPkR, std::fabs(xR));
        preSumSq += 0.5f * (xL * xL + xR * xR);

        float scA = msMode ? 0.5f * (xL + xR) : xL;
        float scB = msMode ? 0.5f * (xL - xR) : xR;
        smart_.processSample(scA);

        float lvlA = detL_.processSample(scA, vp.rmsBlend);
        float lvlB = detR_.processSample(scB, vp.rmsBlend);
        float dbA = std::max(-120.0f, fastLinToDb(lvlA)) - (vp.isFeedback ? prevGrL_ : 0.0f);
        float dbB = std::max(-120.0f, fastLinToDb(lvlB)) - (vp.isFeedback ? prevGrR_ : 0.0f);

        float grRawA = (voicingIdx == 3)
            ? GainComputer::computeVariMu(dbA, thrDb, effRatio)
            : GainComputer::computeSoftKnee(dbA, thrDb, effRatio, vp.kneeDb);
        float grRawB = (voicingIdx == 3)
            ? GainComputer::computeVariMu(dbB, thrDb + (msMode ? sideOffDb : 0.0f), effRatio)
            : GainComputer::computeSoftKnee(dbB, thrDb + (msMode ? sideOffDb : 0.0f), effRatio, vp.kneeDb);

        float maxWinA = grWindowL_.push(grRawA, std::max(1, laSamples));
        float maxWinB = grWindowR_.push(grRawB, std::max(1, laSamples));

        float grMax = std::max(maxWinA, maxWinB);
        float grA = lerp(maxWinA, grMax, link);
        float grB = lerp(maxWinB, grMax, link);

        float grSmA = balL_.process(grA);
        float grSmB = balR_.process(grB);
        if (laSafe) {
            grSmA = std::max(grSmA, grRawA);
            grSmB = std::max(grSmB, grRawB);
        }

        prevGrL_ = grSmA;
        prevGrR_ = grSmB;
        maxGr = std::max(maxGr, std::max(grSmA, grSmB));

        float delL, delR;
        audioDelay_.processSample(xL, xR, delL, delR);
        dryDelay_.processSample(xL, xR, dryL_[i], dryR_[i]);

        if (msMode) {
            float m = 0.5f * (delL + delR) * fastDbToLin(-grSmA);
            float s = 0.5f * (delL - delR) * fastDbToLin(-grSmB);
            L[i] = m + s;
            R[i] = m - s;
        } else {
            L[i] = delL * fastDbToLin(-grSmA);
            R[i] = delR * fastDbToLin(-grSmB);
        }
    }

    smart_.updateControlRate(n);

    int osMode = static_cast<int>(params_[P_HQ_OVERSAMPLING].load(std::memory_order_relaxed) + 0.5f);
    bool lp4 = params_[P_LINEAR_PHASE_4].load(std::memory_order_relaxed) > 0.5f;
    int osFactor = lp4 ? 4 : (osMode >= 2 ? 4 : (osMode == 1 ? 2 : 1));
    float driveNorm = std::clamp(params_[P_SATURATION_DRIVE].load(std::memory_order_relaxed), 0.0f, 1.0f);
    saturator_.process(L, R, n, voicingIdx, driveNorm, osFactor);

    msProc_.process(L, R, n, widthSm_.getCurrent());

    bool autoGain = params_[P_AUTO_GAIN].load(std::memory_order_relaxed) > 0.5f;
    bool safetyCeil = params_[P_SAFETY_CEILING].load(std::memory_order_relaxed) > 0.5f;
    float outPkL = 0.0f, outPkR = 0.0f, postSumSq = 0.0f;
    bool sampleClip = false;

    for (int i = 0; i < n; ++i) {
        float mix = mixSm_.process();
        float wetL = L[i] * mix + dryL_[i] * (1.0f - mix);
        float wetR = R[i] * mix + dryR_[i] * (1.0f - mix);

        float gOut = outGainSm_.process() * (autoGain ? fastDbToLin(autoGainDb_) : 1.0f);
        wetL *= gOut;
        wetR *= gOut;

        if (safetyCeil) {
            wetL = std::clamp(wetL, -0.966f, 0.966f); // -0.3 dBFS
            wetR = std::clamp(wetR, -0.966f, 0.966f);
        }

        float bp = bypassSm_.process();
        float outL = lerp(dryL_[i], wetL, bp);
        float outR = lerp(dryR_[i], wetR, bp);

        L[i] = outL;
        R[i] = outR;

        float aL = std::fabs(outL), aR = std::fabs(outR);
        outPkL = std::max(outPkL, aL);
        outPkR = std::max(outPkR, aR);
        if (aL >= 1.0f || aR >= 1.0f) sampleClip = true;
        postSumSq += 0.5f * (outL * outL + outR * outR);
    }

    float preRmsBlock = std::sqrt(preSumSq / static_cast<float>(n));
    float postRmsBlock = std::sqrt(postSumSq / static_cast<float>(n));
    preRms_ = lerp(preRms_, preRmsBlock, 0.05f);
    postRms_ = lerp(postRms_, postRmsBlock, 0.05f);
    if (autoGain && postRms_ > 1e-5f) {
        float targetAg = std::clamp(fastLinToDb(preRms_) - fastLinToDb(postRms_), -12.0f, 12.0f);
        autoGainDb_ = lerp(autoGainDb_, targetAg, 0.05f);
    }

    meters_.update(maxGr, inPkL, inPkR, outPkL, outPkR, postRmsBlock,
                   effRatio, effRelMs, smart_.getCrestDb(), smart_.getDensity(), sampleClip, n);
}

} // namespace ultimate_comp
