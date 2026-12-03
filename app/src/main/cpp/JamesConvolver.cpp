/*
 * JamesConvolver: C++ DspModule wrapper around James DSP's TwoStageFFTConvolver,
 * JdspImpResToolbox (MPS / trimming / spectral profile), VacuumTube post-stage,
 * and libsamplerate for Render DSP Pro.
 *
 * Uses GPLv3 James DSP sources:
 *   - generalDSP/TwoStageFFTConvolver.c / .h
 *   - Effects/eel2/numericSys/FFTConvolver.c / .h
 *   - Effects/eel2/numericSys/codelet.c / .h
 *   - Effects/eel2/numericSys/libsamplerate/samplerate.c / .h
 *   - Effects/vacuumTube.c (via JamesVacuumTube.c / .h)
 *   - JdspImpResToolbox.c (via JdspIrToolbox.c / .h)
 */

#include "JamesConvolver.h"
#include "libsamplerate/samplerate.h"
#include "dr_wav.h"
#include "dr_flac.h"
#include "dr_mp3.h"

#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstring>
#include <fstream>
#include <vector>

#ifdef __ANDROID__
#include <android/log.h>
#define JC_LOGI(...) __android_log_print(ANDROID_LOG_INFO, "JamesConvolver", __VA_ARGS__)
#define JC_LOGW(...) __android_log_print(ANDROID_LOG_WARN, "JamesConvolver", __VA_ARGS__)
#define JC_LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "JamesConvolver", __VA_ARGS__)
#else
#include <cstdio>
#define JC_LOGI(...) do { std::printf("[INFO][JamesConvolver] "); std::printf(__VA_ARGS__); std::printf("\n"); } while (0)
#define JC_LOGW(...) do { std::printf("[WARN][JamesConvolver] "); std::printf(__VA_ARGS__); std::printf("\n"); } while (0)
#define JC_LOGE(...) do { std::printf("[ERR ][JamesConvolver] "); std::printf(__VA_ARGS__); std::printf("\n"); } while (0)
#endif

namespace {
constexpr int kDefaultCapacityFrames = 16384;
constexpr float kMaxDelayMs = 500.0f;

enum AudioContainerType {
    CONTAINER_INVALID = 0,
    CONTAINER_RIFF = 1,
    CONTAINER_FLAC = 2,
    CONTAINER_MP3 = 3,
    CONTAINER_RAW = 4
};

size_t nextPow2Size(size_t v) {
    size_t p = 1;
    while (p < v) p <<= 1;
    return p;
}

std::string extractBaseName(const std::string& path) {
    size_t slash = path.find_last_of("/\\");
    std::string file = (slash != std::string::npos) ? path.substr(slash + 1) : path;
    size_t dot = file.find_last_of('.');
    return (dot != std::string::npos && dot > 0) ? file.substr(0, dot) : file;
}

std::string extractLowerExtension(const std::string& path) {
    size_t slash = path.find_last_of("/\\");
    std::string file = (slash != std::string::npos) ? path.substr(slash + 1) : path;
    size_t dot = file.find_last_of('.');
    if (dot == std::string::npos) return "";
    std::string ext = file.substr(dot + 1);
    for (char& ch : ext) {
        ch = static_cast<char>(std::tolower(static_cast<unsigned char>(ch)));
    }
    return ext;
}

AudioContainerType detectContainer(const std::string& path, std::streamsize& outFileSize) {
    std::ifstream file(path, std::ios::binary | std::ios::ate);
    if (!file.is_open()) {
        outFileSize = 0;
        return CONTAINER_INVALID;
    }
    outFileSize = file.tellg();
    if (outFileSize <= 0) {
        return CONTAINER_INVALID;
    }

    unsigned char header[12] = {0};
    const std::streamsize toRead = std::min<std::streamsize>(outFileSize, 12);
    file.seekg(0, std::ios::beg);
    file.read(reinterpret_cast<char*>(header), toRead);
    if (!file) {
        return CONTAINER_INVALID;
    }

    if (toRead >= 12) {
        if ((std::memcmp(header, "RIFF", 4) == 0 && std::memcmp(header + 8, "WAVE", 4) == 0) ||
            (std::memcmp(header, "RF64", 4) == 0 && std::memcmp(header + 8, "WAVE", 4) == 0)) {
            return CONTAINER_RIFF;
        }
    }
    if (toRead >= 4 && std::memcmp(header, "fLaC", 4) == 0) {
        return CONTAINER_FLAC;
    }
    if (toRead >= 3 && std::memcmp(header, "ID3", 3) == 0) {
        return CONTAINER_MP3;
    }
    const std::string ext = extractLowerExtension(path);
    if (ext == "flac") return CONTAINER_FLAC;
    if (ext == "mp3") return CONTAINER_MP3;

    return CONTAINER_RAW;
}

bool looksLikeFloat32Pcm(const std::string& path, std::streamsize fileSize) {
    if (fileSize <= 0 || (fileSize % 4) != 0) {
        return false;
    }
    std::ifstream file(path, std::ios::binary);
    if (!file.is_open()) {
        return false;
    }
    const size_t checkCount = std::min<size_t>(static_cast<size_t>(fileSize / 4), 256);
    std::vector<float> buf(checkCount);
    file.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(checkCount * sizeof(float)));
    if (!file) {
        return false;
    }
    int validCount = 0;
    bool hasNonZero = false;
    for (float v : buf) {
        if (!std::isfinite(v) || std::fabs(v) > 8.0f) {
            return false;
        }
        if (std::fabs(v) > 1e-7f) {
            hasNonZero = true;
        }
        ++validCount;
    }
    return validCount > 0 && hasNonZero;
}
} // namespace

JamesConvolver::ConvolverInstance::ConvolverInstance() {
    TwoStageFFTConvolver1x1Init(&conv1x1);
    TwoStageFFTConvolver1x2Init(&conv1x2);
    TwoStageFFTConvolver2x2Init(&conv2x2);
    TwoStageFFTConvolver2x4x2Init(&conv2x4x2);
}

JamesConvolver::ConvolverInstance::~ConvolverInstance() {
    TwoStageFFTConvolver1x1Free(&conv1x1);
    TwoStageFFTConvolver1x2Free(&conv1x2);
    TwoStageFFTConvolver2x2Free(&conv2x2);
    TwoStageFFTConvolver2x4x2Free(&conv2x4x2);
}

JamesConvolver::JamesConvolver() {
    sampleRate_ = 48000;
    id_ = 12;
    JamesVTInit(&tube_, static_cast<double>(sampleRate_));
    lastTubeSr_ = sampleRate_;
    ensureScratchCapacity(kDefaultCapacityFrames);
    ensureDelayBufferCapacity(sampleRate_);
}

JamesConvolver::~JamesConvolver() = default;

void JamesConvolver::ensureScratchCapacity(int numFrames) {
    if (numFrames <= 0) return;
    size_t needed = static_cast<size_t>(numFrames);
    if (scratchInL_.size() < needed) {
        scratchInL_.assign(needed, 0.0f);
        scratchInR_.assign(needed, 0.0f);
        scratchMono_.assign(needed, 0.0f);
        scratchOutL_.assign(needed, 0.0f);
        scratchOutR_.assign(needed, 0.0f);
    }
}

void JamesConvolver::ensureDelayBufferCapacity(int sampleRate) {
    int sr = std::max(8000, sampleRate);
    size_t minNeeded = static_cast<size_t>(std::ceil((kMaxDelayMs * 0.001f) * static_cast<float>(sr))) + 64;
    size_t pow2Cap = nextPow2Size(minNeeded);
    if (delayCapacity_ != pow2Cap) {
        delayCapacity_ = pow2Cap;
        delayMask_ = pow2Cap - 1;
        delayBufL_.assign(delayCapacity_, 0.0f);
        delayBufR_.assign(delayCapacity_, 0.0f);
        delayWriteIdx_ = 0;
    } else {
        std::fill(delayBufL_.begin(), delayBufL_.end(), 0.0f);
        std::fill(delayBufR_.begin(), delayBufR_.end(), 0.0f);
        delayWriteIdx_ = 0;
    }
}

void JamesConvolver::setBypass(bool bypass) {
    DspModule::setBypass(bypass);
}

void JamesConvolver::setMode(int mode) {
    int clamped = std::clamp(mode, static_cast<int>(MODE_MONO), static_cast<int>(MODE_TRUE_STEREO));
    int prev = mode_.exchange(clamped, std::memory_order_relaxed);
    if (prev != clamped) {
        std::lock_guard<std::mutex> lock(buildMutex_);
        if (hasIr_) {
            rebuildConvolverLocked();
        }
    }
}

void JamesConvolver::setDryWet(float mix) {
    dryWet_.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed);
}

void JamesConvolver::setGainDb(float gainDb) {
    gainDb_.store(std::clamp(gainDb, -12.0f, 12.0f), std::memory_order_relaxed);
}

void JamesConvolver::setDelay(float delayLMs, float delayRMs) {
    delayLMs_.store(std::clamp(delayLMs, 0.0f, 200.0f), std::memory_order_relaxed);
    delayRMs_.store(std::clamp(delayRMs, 0.0f, 200.0f), std::memory_order_relaxed);
}

void JamesConvolver::setProcessingParams(int mode, float startCutDb, float endCutDb, bool normalize) {
    int clampedMode = std::clamp(mode, static_cast<int>(JDSP_IR_PROC_ORIGINAL), static_cast<int>(JDSP_IR_PROC_MIN_PHASE));
    float clampedStart = std::clamp(startCutDb, -120.0f, -6.0f);
    float clampedEnd = std::clamp(endCutDb, -120.0f, -6.0f);

    int prevMode = procMode_.exchange(clampedMode, std::memory_order_relaxed);
    float prevStart = startCutDb_.exchange(clampedStart, std::memory_order_relaxed);
    float prevEnd = endCutDb_.exchange(clampedEnd, std::memory_order_relaxed);
    bool prevNorm = normalizeIr_.exchange(normalize, std::memory_order_relaxed);

    if (prevMode != clampedMode ||
        std::fabs(prevStart - clampedStart) > 0.05f ||
        std::fabs(prevEnd - clampedEnd) > 0.05f ||
        prevNorm != normalize) {
        std::lock_guard<std::mutex> lock(buildMutex_);
        if (hasIr_) {
            rebuildConvolverLocked();
        }
    }
}

void JamesConvolver::setTubeParams(bool enabled, float driveDb, float fatness) {
    tubeDriveDb_.store(std::clamp(driveDb, -3.0f, 12.0f), std::memory_order_relaxed);
    tubeFatness_.store(std::clamp(fatness, 0.0f, 1.0f), std::memory_order_relaxed);
    tubeEnabled_.store(enabled, std::memory_order_release);
}

void JamesConvolver::setSampleRate(int sampleRate) {
    int nextSr = std::max(8000, sampleRate);
    if (nextSr == sampleRate_) return;
    sampleRate_ = nextSr;
    ensureDelayBufferCapacity(sampleRate_);
    snapPending_.store(true, std::memory_order_release);
    tubeNeedReset_.store(true, std::memory_order_release);

    std::lock_guard<std::mutex> lock(buildMutex_);
    if (hasIr_) {
        rebuildConvolverLocked();
    }
}

void JamesConvolver::reset() {
    if (!delayBufL_.empty()) std::fill(delayBufL_.begin(), delayBufL_.end(), 0.0f);
    if (!delayBufR_.empty()) std::fill(delayBufR_.begin(), delayBufR_.end(), 0.0f);
    delayWriteIdx_ = 0;
    snapPending_.store(true, std::memory_order_release);
    tubeNeedReset_.store(true, std::memory_order_release);

    if (buildMutex_.try_lock()) {
        std::lock_guard<std::mutex> lock(buildMutex_, std::adopt_lock);
        if (hasIr_) {
            rebuildConvolverLocked();
        }
    }
}

bool JamesConvolver::resampleChannel(
    const std::vector<float>& input,
    int srcRate,
    int dstRate,
    std::vector<float>& output
) {
    if (input.empty() || srcRate <= 0 || dstRate <= 0) {
        return false;
    }
    if (srcRate == dstRate) {
        output = input;
        return true;
    }

    double ratio = static_cast<double>(dstRate) / static_cast<double>(srcRate);
    if (!src_is_valid_ratio(ratio)) {
        JC_LOGE("Invalid libsamplerate ratio: %.6f (%d -> %d)", ratio, srcRate, dstRate);
        return false;
    }

    long outFrames = std::max<long>(1L, static_cast<long>(std::ceil(static_cast<double>(input.size()) * ratio)) + 16L);
    output.assign(static_cast<size_t>(outFrames), 0.0f);

    SRC_DATA data{};
    data.data_in = input.data();
    data.data_out = output.data();
    data.input_frames = static_cast<long>(input.size());
    data.output_frames = outFrames;
    data.src_ratio = ratio;

    int err = src_simple(&data, SRC_SINC_BEST_QUALITY, 1);
    if (err != 0) {
        JC_LOGE("libsamplerate src_simple error %d (%s)", err, src_strerror(err));
        return false;
    }

    if (data.output_frames_gen > 0) {
        output.resize(static_cast<size_t>(data.output_frames_gen));
    } else {
        output = input;
    }
    return true;
}

bool JamesConvolver::load(const float* irL, const float* irR, unsigned int irLen, int irSampleRate) {
    if (!irL || irLen == 0 || irSampleRate <= 0) {
        JC_LOGE("Invalid IR buffer passed to JamesConvolver::load (len=%u, sr=%d)", irLen, irSampleRate);
        return false;
    }

    std::lock_guard<std::mutex> lock(buildMutex_);
    rawLL_.assign(irL, irL + irLen);
    if (irR) {
        rawLR_.assign(irR, irR + irLen);
        rawChannels_ = 2;
    } else {
        // Mono channel 1 duplicated to both sides
        rawLR_ = rawLL_;
        rawChannels_ = 1;
    }
    rawRL_.clear();
    rawRR_.clear();
    rawSampleRate_ = irSampleRate;
    rawFrames_ = irLen;
    hasIr_ = true;

    return rebuildConvolverLocked();
}

bool JamesConvolver::loadTrueStereo(
    const float* irLL, const float* irLR,
    const float* irRL, const float* irRR,
    unsigned int irLen, int irSampleRate
) {
    if (!irLL || !irLR || !irRL || !irRR || irLen == 0 || irSampleRate <= 0) {
        JC_LOGE("Invalid 4ch True Stereo IR buffer (len=%u, sr=%d)", irLen, irSampleRate);
        return false;
    }

    std::lock_guard<std::mutex> lock(buildMutex_);
    rawLL_.assign(irLL, irLL + irLen);
    rawLR_.assign(irLR, irLR + irLen);
    rawRL_.assign(irRL, irRL + irLen);
    rawRR_.assign(irRR, irRR + irLen);
    rawSampleRate_ = irSampleRate;
    rawChannels_ = 4;
    rawFrames_ = irLen;
    hasIr_ = true;

    return rebuildConvolverLocked();
}

bool JamesConvolver::rebuildConvolverLocked() {
    if (!hasIr_ || rawLL_.empty()) {
        return false;
    }

    const int targetSr = std::max(8000, sampleRate_);
    const bool resampled = (rawSampleRate_ != targetSr);
    const bool isFourCh = (rawChannels_ >= 4 && !rawRL_.empty() && !rawRR_.empty());

    std::vector<float> resLL;
    std::vector<float> resLR;
    std::vector<float> resRL;
    std::vector<float> resRR;

    if (!resampleChannel(rawLL_, rawSampleRate_, targetSr, resLL)) {
        return false;
    }
    if (rawChannels_ == 1) {
        resLR = resLL;
    } else {
        if (!resampleChannel(rawLR_, rawSampleRate_, targetSr, resLR)) {
            return false;
        }
    }

    if (isFourCh) {
        if (!resampleChannel(rawRL_, rawSampleRate_, targetSr, resRL) ||
            !resampleChannel(rawRR_, rawSampleRate_, targetSr, resRR)) {
            return false;
        }
    }

    unsigned int len = static_cast<unsigned int>(resLL.size());
    if (resLR.size() < len) resLR.resize(len, 0.0f);
    if (isFourCh) {
        if (resRL.size() < len) resRL.resize(len, 0.0f);
        if (resRR.size() < len) resRR.resize(len, 0.0f);
    }

    if (len == 0) {
        return false;
    }

    // Apply JdspIrToolbox extraction & conditioning pipeline
    const int pMode = procMode_.load(std::memory_order_relaxed);
    const float startCut = startCutDb_.load(std::memory_order_relaxed);
    const float endCut = endCutDb_.load(std::memory_order_relaxed);
    const bool doNorm = normalizeIr_.load(std::memory_order_relaxed);

    auto trimAllChannels = [&](int startIdx, int endIdx) {
        if (startIdx < 0) startIdx = 0;
        if (endIdx > static_cast<int>(len)) endIdx = static_cast<int>(len);
        int newLen = endIdx - startIdx;
        if (newLen <= 0 || (startIdx == 0 && newLen == static_cast<int>(len))) return;

        auto sliceVec = [startIdx, newLen](std::vector<float>& v) {
            std::vector<float> sliced(v.begin() + startIdx, v.begin() + startIdx + newLen);
            v.swap(sliced);
        };
        sliceVec(resLL);
        sliceVec(resLR);
        if (isFourCh) {
            sliceVec(resRL);
            sliceVec(resRR);
        }
        len = static_cast<unsigned int>(newLen);
    };

    if (pMode == JDSP_IR_PROC_TRIM_CUTS && len > 1) {
        float* ptrs[4] = { resLL.data(), resLR.data(), isFourCh ? resRL.data() : nullptr, isFourCh ? resRR.data() : nullptr };
        int nCh = isFourCh ? 4 : 2;
        int range[2] = { 0, static_cast<int>(len) };
        jdsp_ir_check_start_end(ptrs, nCh, static_cast<int>(len), startCut, endCut, range);
        trimAllChannels(range[0], range[1]);
    } else if (pMode == JDSP_IR_PROC_MIN_PHASE && len > 1) {
        auto applyMps = [&](std::vector<float>& chVec) {
            std::vector<float> mpsOut(len, 0.0f);
            if (jdsp_ir_compute_mps(chVec.data(), mpsOut.data(), len, -80.0f)) {
                chVec.swap(mpsOut);
            }
        };
        applyMps(resLL);
        if (rawChannels_ == 1) {
            resLR = resLL;
        } else {
            applyMps(resLR);
        }
        if (isFourCh) {
            applyMps(resRL);
            applyMps(resRR);
        }

        // Trim silence tail after minimum-phase concentration (preserve sample 0 impulse)
        if (endCut > -119.0f) {
            float* ptrs[4] = { resLL.data(), resLR.data(), isFourCh ? resRL.data() : nullptr, isFourCh ? resRR.data() : nullptr };
            int nCh = isFourCh ? 4 : 2;
            int range[2] = { 0, static_cast<int>(len) };
            jdsp_ir_check_start_end(ptrs, nCh, static_cast<int>(len), -110.0f, endCut, range);
            trimAllChannels(0, range[1]);
        }
    }

    if (doNorm) {
        float* ptrs[4] = { resLL.data(), resLR.data(), isFourCh ? resRL.data() : nullptr, isFourCh ? resRR.data() : nullptr };
        int nCh = isFourCh ? 4 : 2;
        jdsp_ir_normalize(ptrs, nCh, len, 1.0f);
    }

    // Extract tonal spectral response, waveform envelope, and energy stats
    float localSpec[kProfileBins]{};
    float localWaveMin[kProfileBins]{};
    float localWaveMax[kProfileBins]{};
    float localStats[4]{ -120.0f, -120.0f, 0.0f, 0.0f };
    jdsp_ir_analyze_profile(
        resLL.data(),
        (rawChannels_ == 1) ? nullptr : resLR.data(),
        len,
        targetSr,
        localSpec,
        kProfileBins,
        localWaveMin,
        localWaveMax,
        kProfileBins,
        localStats
    );

    // Choose TwoStage block sizes based on IR length
    unsigned int headBlock = (len <= 16384U) ? 128U : 256U;
    unsigned int tailBlock = (len <= 48000U) ? 2048U : 4096U;
    if (headBlock >= tailBlock) {
        tailBlock = headBlock * 4U;
    }

    auto nextConv = std::make_shared<ConvolverInstance>();
    int curMode = mode_.load(std::memory_order_relaxed);
    nextConv->activeMode = curMode;
    nextConv->headBlockSize = headBlock;
    nextConv->tailBlockSize = tailBlock;

    int ok = 0;
    if (curMode == MODE_MONO) {
        ok = TwoStageFFTConvolver1x1LoadImpulseResponse(
            &nextConv->conv1x1, headBlock, tailBlock, resLL.data(), len
        );
    } else if (curMode == MODE_STEREO) {
        ok = TwoStageFFTConvolver1x2LoadImpulseResponse(
            &nextConv->conv1x2, headBlock, tailBlock, resLL.data(), resLR.data(), len
        );
    } else {
        if (isFourCh) {
            nextConv->isFourChannel = true;
            ok = TwoStageFFTConvolver2x4x2LoadImpulseResponse(
                &nextConv->conv2x4x2, headBlock, tailBlock,
                resLL.data(), resLR.data(), resRL.data(), resRR.data(), len
            );
        } else {
            nextConv->isFourChannel = false;
            ok = TwoStageFFTConvolver2x2LoadImpulseResponse(
                &nextConv->conv2x2, headBlock, tailBlock,
                resLL.data(), resLR.data(), len
            );
        }
    }

    if (ok == 0) {
        JC_LOGW("TwoStageFFTConvolver load returned 0 (empty or all-zero IR, len=%u)", len);
        return false;
    }

    std::atomic_store(&activeConvolver_, nextConv);
    ensureDelayBufferCapacity(targetSr);
    snapPending_.store(true, std::memory_order_release);

    float durMs = (static_cast<float>(len) * 1000.0f) / static_cast<float>(targetSr);
    {
        std::lock_guard<std::mutex> mLock(metaMutex_);
        wasResampled_ = resampled;
        activeFrames_ = len;
        activeDurationMs_ = durMs;
        std::memcpy(tonalCurve_, localSpec, sizeof(tonalCurve_));
        std::memcpy(waveMin_, localWaveMin, sizeof(waveMin_));
        std::memcpy(waveMax_, localWaveMax, sizeof(waveMax_));
        std::memcpy(profileStats_, localStats, sizeof(profileStats_));
    }

    JC_LOGI(
        "IR loaded: name='%s' mode=%d proc=%d norm=%d origSr=%dHz targetSr=%dHz ch=%d frames=%u dur=%.2fms "
        "peak=%.1fdB rms=%.1fdB centroid=%.0fHz tail=%.1fms head=%u tailBlk=%u src=%s",
        loadedName_.c_str(), curMode, pMode, doNorm ? 1 : 0, rawSampleRate_, targetSr, rawChannels_, len, durMs,
        localStats[0], localStats[1], localStats[2], localStats[3],
        headBlock, tailBlock, resampled ? "YES(libsamplerate)" : "NO"
    );
    return true;
}

int JamesConvolver::inspectFile(
    const std::string& path,
    int& outSampleRate,
    int& outChannels,
    unsigned int& outFrames,
    float& outDurationMs,
    bool& outSuggestedFloat32
) {
    outSampleRate = 0;
    outChannels = 0;
    outFrames = 0;
    outDurationMs = 0.0f;
    outSuggestedFloat32 = false;

    std::streamsize fileSize = 0;
    const AudioContainerType container = detectContainer(path, fileSize);
    if (container == CONTAINER_INVALID || fileSize <= 0) {
        return 0;
    }

    if (container == CONTAINER_RIFF) {
        drwav wav;
        if (drwav_init_file(&wav, path.c_str(), nullptr)) {
            outSampleRate = static_cast<int>(wav.sampleRate);
            outChannels = static_cast<int>(wav.channels);
            outFrames = static_cast<unsigned int>(wav.totalPCMFrameCount);
            outDurationMs = (wav.sampleRate > 0)
                ? (static_cast<float>(wav.totalPCMFrameCount) * 1000.0f / static_cast<float>(wav.sampleRate))
                : 0.0f;
            drwav_uninit(&wav);
            return (outFrames > 0 && outSampleRate > 0 && outChannels > 0) ? 1 : 0;
        }
        return 0;
    }

    if (container == CONTAINER_FLAC) {
        drflac* flac = drflac_open_file(path.c_str(), nullptr);
        if (flac) {
            outSampleRate = static_cast<int>(flac->sampleRate);
            outChannels = static_cast<int>(flac->channels);
            outFrames = static_cast<unsigned int>(flac->totalPCMFrameCount);
            outDurationMs = (flac->sampleRate > 0)
                ? (static_cast<float>(flac->totalPCMFrameCount) * 1000.0f / static_cast<float>(flac->sampleRate))
                : 0.0f;
            drflac_close(flac);
            return (outFrames > 0 && outSampleRate > 0 && outChannels > 0) ? 1 : 0;
        }
        return 0;
    }

    if (container == CONTAINER_MP3) {
        drmp3 mp3;
        if (drmp3_init_file(&mp3, path.c_str(), nullptr)) {
            drmp3_uint64 pcmCount = drmp3_get_pcm_frame_count(&mp3);
            outSampleRate = static_cast<int>(mp3.sampleRate);
            outChannels = static_cast<int>(mp3.channels);
            outFrames = static_cast<unsigned int>(pcmCount);
            outDurationMs = (mp3.sampleRate > 0)
                ? (static_cast<float>(pcmCount) * 1000.0f / static_cast<float>(mp3.sampleRate))
                : 0.0f;
            drmp3_uninit(&mp3);
            return (outFrames > 0 && outSampleRate > 0 && outChannels > 0) ? 1 : 0;
        }
        return 0;
    }

    // Headerless raw PCM (.irs without RIFF header)
    outSuggestedFloat32 = looksLikeFloat32Pcm(path, fileSize);
    outFrames = static_cast<unsigned int>(fileSize); // bytes reported for raw file info
    return 2;
}

bool JamesConvolver::loadFromFile(const std::string& path) {
    std::streamsize fileSize = 0;
    const AudioContainerType container = detectContainer(path, fileSize);
    if (container == CONTAINER_INVALID) {
        return false;
    }
    if (container == CONTAINER_RAW) {
        JC_LOGW("File '%s' has no RIFF/FLAC/MP3 header; raw PCM requires user sample rate", path.c_str());
        return false;
    }

    unsigned int channels = 0;
    unsigned int sr = 0;
    unsigned int frames = 0;
    float* pcm = nullptr;
    auto freePcm = [&](float* p) {
        if (!p) return;
        if (container == CONTAINER_RIFF) drwav_free(p, nullptr);
        else if (container == CONTAINER_FLAC) drflac_free(p, nullptr);
        else if (container == CONTAINER_MP3) drmp3_free(p, nullptr);
    };

    if (container == CONTAINER_RIFF) {
        drwav_uint64 totalFrames = 0;
        pcm = drwav_open_file_and_read_pcm_frames_f32(path.c_str(), &channels, &sr, &totalFrames, nullptr);
        frames = static_cast<unsigned int>(totalFrames);
    } else if (container == CONTAINER_FLAC) {
        drflac_uint64 totalFrames = 0;
        pcm = drflac_open_file_and_read_pcm_frames_f32(path.c_str(), &channels, &sr, &totalFrames, nullptr);
        frames = static_cast<unsigned int>(totalFrames);
    } else if (container == CONTAINER_MP3) {
        drmp3_config cfg{};
        drmp3_uint64 totalFrames = 0;
        pcm = drmp3_open_file_and_read_pcm_frames_f32(path.c_str(), &cfg, &totalFrames, nullptr);
        channels = cfg.channels;
        sr = cfg.sampleRate;
        frames = static_cast<unsigned int>(totalFrames);
    }

    if (!pcm || frames == 0 || sr == 0 || channels == 0) {
        freePcm(pcm);
        JC_LOGE("Failed to decode IR container (%d) '%s'", static_cast<int>(container), path.c_str());
        return false;
    }

    {
        std::lock_guard<std::mutex> mLock(metaMutex_);
        loadedName_ = extractBaseName(path);
    }

    float rawDurMs = (static_cast<float>(frames) * 1000.0f) / static_cast<float>(sr);
    JC_LOGI("Imported IR '%s': container=%d channels=%u sampleRate=%uHz frames=%u duration=%.2fms",
            path.c_str(), static_cast<int>(container), channels, sr, frames, rawDurMs);

    bool ok = false;
    if (channels == 1) {
        ok = load(pcm, nullptr, frames, static_cast<int>(sr));
    } else if (channels >= 4) {
        std::vector<float> cLL(frames), cLR(frames), cRL(frames), cRR(frames);
        for (unsigned int i = 0; i < frames; ++i) {
            cLL[i] = pcm[i * channels + 0];
            cLR[i] = pcm[i * channels + 1];
            cRL[i] = pcm[i * channels + 2];
            cRR[i] = pcm[i * channels + 3];
        }
        ok = loadTrueStereo(cLL.data(), cLR.data(), cRL.data(), cRR.data(), frames, static_cast<int>(sr));
    } else {
        std::vector<float> cL(frames), cR(frames);
        for (unsigned int i = 0; i < frames; ++i) {
            cL[i] = pcm[i * channels + 0];
            cR[i] = pcm[i * channels + 1];
        }
        ok = load(cL.data(), cR.data(), frames, static_cast<int>(sr));
    }

    freePcm(pcm);
    return ok;
}

bool JamesConvolver::loadRawPcmFile(const std::string& path, int userSampleRate, bool isFloat32, int channels) {
    if (userSampleRate < 8000 || userSampleRate > 384000) {
        JC_LOGE("Invalid user sample rate %d for raw IR '%s'", userSampleRate, path.c_str());
        return false;
    }
    int ch = (channels <= 1) ? 1 : 2;

    std::ifstream file(path, std::ios::binary | std::ios::ate);
    if (!file.is_open()) {
        JC_LOGE("Cannot open raw IR file '%s'", path.c_str());
        return false;
    }
    std::streamsize fileSize = file.tellg();
    file.seekg(0, std::ios::beg);
    if (fileSize <= 0) {
        return false;
    }

    size_t sampleSize = isFloat32 ? sizeof(float) : sizeof(int16_t);
    size_t frameSize = sampleSize * static_cast<size_t>(ch);
    unsigned int frames = static_cast<unsigned int>(static_cast<size_t>(fileSize) / frameSize);
    if (frames == 0) {
        return false;
    }

    std::vector<float> cL(frames, 0.0f);
    std::vector<float> cR(frames, 0.0f);

    if (isFloat32) {
        std::vector<float> raw(static_cast<size_t>(frames) * ch);
        file.read(reinterpret_cast<char*>(raw.data()), static_cast<std::streamsize>(raw.size() * sizeof(float)));
        if (ch == 1) {
            cL = std::move(raw);
        } else {
            for (unsigned int i = 0; i < frames; ++i) {
                cL[i] = raw[i * 2];
                cR[i] = raw[i * 2 + 1];
            }
        }
    } else {
        std::vector<int16_t> raw(static_cast<size_t>(frames) * ch);
        file.read(reinterpret_cast<char*>(raw.data()), static_cast<std::streamsize>(raw.size() * sizeof(int16_t)));
        constexpr float kInvInt16 = 1.0f / 32768.0f;
        if (ch == 1) {
            for (unsigned int i = 0; i < frames; ++i) {
                cL[i] = static_cast<float>(raw[i]) * kInvInt16;
            }
        } else {
            for (unsigned int i = 0; i < frames; ++i) {
                cL[i] = static_cast<float>(raw[i * 2]) * kInvInt16;
                cR[i] = static_cast<float>(raw[i * 2 + 1]) * kInvInt16;
            }
        }
    }

    {
        std::lock_guard<std::mutex> mLock(metaMutex_);
        loadedName_ = extractBaseName(path);
    }

    float rawDurMs = (static_cast<float>(frames) * 1000.0f) / static_cast<float>(userSampleRate);
    JC_LOGI("Imported RAW PCM IR '%s': fmt=%s ch=%d sampleRate=%dHz frames=%u duration=%.2fms",
            path.c_str(), isFloat32 ? "float32" : "int16", ch, userSampleRate, frames, rawDurMs);

    return (ch == 1)
        ? load(cL.data(), nullptr, frames, userSampleRate)
        : load(cL.data(), cR.data(), frames, userSampleRate);
}

void JamesConvolver::processInternalPrepared(
    const ConvolverInstance* conv,
    const float* inL,
    const float* inR,
    float* outL,
    float* outR,
    int numFrames
) {
    auto* mutConv = const_cast<ConvolverInstance*>(conv);
    const unsigned int n = static_cast<unsigned int>(numFrames);

    if (mutConv->activeMode == MODE_MONO) {
        for (int i = 0; i < numFrames; ++i) {
            scratchMono_[i] = 0.5f * (inL[i] + inR[i]);
        }
        TwoStageFFTConvolver1x1Process(&mutConv->conv1x1, scratchMono_.data(), scratchOutL_.data(), n);
        std::memcpy(scratchOutR_.data(), scratchOutL_.data(), static_cast<size_t>(numFrames) * sizeof(float));
    } else if (mutConv->activeMode == MODE_STEREO) {
        for (int i = 0; i < numFrames; ++i) {
            scratchMono_[i] = 0.5f * (inL[i] + inR[i]);
        }
        TwoStageFFTConvolver1x2Process(&mutConv->conv1x2, scratchMono_.data(), scratchOutL_.data(), scratchOutR_.data(), n);
    } else {
        if (mutConv->isFourChannel) {
            TwoStageFFTConvolver2x4x2Process(
                &mutConv->conv2x4x2,
                inL, inR,
                scratchOutL_.data(), scratchOutR_.data(),
                n
            );
        } else {
            TwoStageFFTConvolver2x2Process(
                &mutConv->conv2x2,
                inL, inR,
                scratchOutL_.data(), scratchOutR_.data(),
                n
            );
        }
    }

    // Post-convolver Vacuum Tube harmonic warmth & saturation stage
    if (tubeEnabled_.load(std::memory_order_acquire)) {
        const int srCur = std::max(8000, sampleRate_);
        if (lastTubeSr_ != srCur || tubeNeedReset_.exchange(false, std::memory_order_acq_rel)) {
            JamesVTInit(&tube_, static_cast<double>(srCur));
            lastTubeSr_ = srCur;
            lastTubeDriveDb_ = -999.0f;
            lastTubeFatness_ = -999.0f;
        }
        if (!lastTubeEnabled_) {
            JamesVTReset(&tube_);
            lastTubeEnabled_ = true;
        }
        const float driveDb = tubeDriveDb_.load(std::memory_order_relaxed);
        const float fat = tubeFatness_.load(std::memory_order_relaxed);
        if (driveDb != lastTubeDriveDb_) {
            JamesVTSetGain(&tube_, static_cast<double>(driveDb));
            lastTubeDriveDb_ = driveDb;
        }
        if (fat != lastTubeFatness_) {
            JamesVTSetFatness(&tube_, fat);
            lastTubeFatness_ = fat;
        }
        JamesVTProcess(
            &tube_,
            scratchOutL_.data(), scratchOutR_.data(),
            scratchOutL_.data(), scratchOutR_.data(),
            static_cast<size_t>(numFrames)
        );
    } else {
        lastTubeEnabled_ = false;
    }

    const float sr = static_cast<float>(std::max(8000, sampleRate_));
    const float targetDryWet = dryWet_.load(std::memory_order_relaxed);
    const float targetGainLin = std::pow(10.0f, gainDb_.load(std::memory_order_relaxed) * 0.05f);
    const float maxDelaySamples = static_cast<float>(delayCapacity_ > 4 ? delayCapacity_ - 4 : 0);
    const float targetDelayL = std::clamp(
        static_cast<float>((static_cast<double>(delayLMs_.load(std::memory_order_relaxed)) * static_cast<double>(sr)) / 1000.0),
        0.0f, maxDelaySamples
    );
    const float targetDelayR = std::clamp(
        static_cast<float>((static_cast<double>(delayRMs_.load(std::memory_order_relaxed)) * static_cast<double>(sr)) / 1000.0),
        0.0f, maxDelaySamples
    );

    if (snapPending_.exchange(false, std::memory_order_acq_rel)) {
        smoothedDryWet_ = targetDryWet;
        smoothedGainLin_ = targetGainLin;
        smoothedDelaySamplesL_ = targetDelayL;
        smoothedDelaySamplesR_ = targetDelayR;
    }

    const float coeff = 1.0f - std::exp(-1.0f / (0.008f * sr));
    const size_t cap = delayCapacity_;
    const size_t mask = delayMask_;
    const bool skipDelayInterp = (targetDelayL == 0.0f && targetDelayR == 0.0f &&
                                  smoothedDelaySamplesL_ < 1e-4f && smoothedDelaySamplesR_ < 1e-4f);

    if (skipDelayInterp && cap > 4) {
        smoothedDelaySamplesL_ = 0.0f;
        smoothedDelaySamplesR_ = 0.0f;
        for (int i = 0; i < numFrames; ++i) {
            smoothedDryWet_ += coeff * (targetDryWet - smoothedDryWet_);
            smoothedGainLin_ += coeff * (targetGainLin - smoothedGainLin_);

            const float wL = scratchOutL_[i];
            const float wR = scratchOutR_[i];
            delayBufL_[delayWriteIdx_] = wL;
            delayBufR_[delayWriteIdx_] = wR;
            delayWriteIdx_ = (delayWriteIdx_ + 1) & mask;

            const float dryMix = 1.0f - smoothedDryWet_;
            outL[i] = dryMix * inL[i] + smoothedDryWet_ * (wL * smoothedGainLin_);
            outR[i] = dryMix * inR[i] + smoothedDryWet_ * (wR * smoothedGainLin_);
        }
        return;
    }

    for (int i = 0; i < numFrames; ++i) {
        smoothedDryWet_ += coeff * (targetDryWet - smoothedDryWet_);
        smoothedGainLin_ += coeff * (targetGainLin - smoothedGainLin_);
        smoothedDelaySamplesL_ += coeff * (targetDelayL - smoothedDelaySamplesL_);
        smoothedDelaySamplesR_ += coeff * (targetDelayR - smoothedDelaySamplesR_);

        float wetL = scratchOutL_[i];
        float wetR = scratchOutR_[i];

        if (cap > 4) {
            delayBufL_[delayWriteIdx_] = wetL;
            delayBufR_[delayWriteIdx_] = wetR;

            float dL = std::clamp(smoothedDelaySamplesL_, 0.0f, maxDelaySamples);
            if (dL >= 1e-4f) {
                int idxL0 = static_cast<int>(dL);
                float fracL = dL - static_cast<float>(idxL0);
                if (fracL < 1e-4f) fracL = 0.0f;
                else if (fracL > 0.9999f) { ++idxL0; fracL = 0.0f; }
                size_t rL0 = (delayWriteIdx_ + cap - static_cast<size_t>(idxL0)) & mask;
                size_t rL1 = (delayWriteIdx_ + cap - static_cast<size_t>(idxL0 + 1)) & mask;
                wetL = delayBufL_[rL0] * (1.0f - fracL) + delayBufL_[rL1] * fracL;
            }

            float dR = std::clamp(smoothedDelaySamplesR_, 0.0f, maxDelaySamples);
            if (dR >= 1e-4f) {
                int idxR0 = static_cast<int>(dR);
                float fracR = dR - static_cast<float>(idxR0);
                if (fracR < 1e-4f) fracR = 0.0f;
                else if (fracR > 0.9999f) { ++idxR0; fracR = 0.0f; }
                size_t rR0 = (delayWriteIdx_ + cap - static_cast<size_t>(idxR0)) & mask;
                size_t rR1 = (delayWriteIdx_ + cap - static_cast<size_t>(idxR0 + 1)) & mask;
                wetR = delayBufR_[rR0] * (1.0f - fracR) + delayBufR_[rR1] * fracR;
            }

            delayWriteIdx_ = (delayWriteIdx_ + 1) & mask;
        }

        wetL *= smoothedGainLin_;
        wetR *= smoothedGainLin_;

        const float dryMix = 1.0f - smoothedDryWet_;
        outL[i] = dryMix * inL[i] + smoothedDryWet_ * wetL;
        outR[i] = dryMix * inR[i] + smoothedDryWet_ * wetR;
    }
}

void JamesConvolver::process(const float* inL, const float* inR, float* outL, float* outR, int numFrames) {
    if (!inL || !inR || !outL || !outR || numFrames <= 0) {
        return;
    }

    if (bypass_) {
        if (outL != inL) std::memmove(outL, inL, static_cast<size_t>(numFrames) * sizeof(float));
        if (outR != inR) std::memmove(outR, inR, static_cast<size_t>(numFrames) * sizeof(float));
        return;
    }

    auto conv = std::atomic_load(&activeConvolver_);
    if (!conv) {
        if (outL != inL) std::memmove(outL, inL, static_cast<size_t>(numFrames) * sizeof(float));
        if (outR != inR) std::memmove(outR, inR, static_cast<size_t>(numFrames) * sizeof(float));
        return;
    }

    ensureScratchCapacity(numFrames);

    // Preserve dry input even if outL/outR aliases inL/inR
    std::memcpy(scratchInL_.data(), inL, static_cast<size_t>(numFrames) * sizeof(float));
    std::memcpy(scratchInR_.data(), inR, static_cast<size_t>(numFrames) * sizeof(float));

    processInternalPrepared(conv.get(), scratchInL_.data(), scratchInR_.data(), outL, outR, numFrames);
}

void JamesConvolver::process(float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0 || bypass_) {
        return;
    }
    auto conv = std::atomic_load(&activeConvolver_);
    if (!conv) {
        return;
    }

    ensureScratchCapacity(numFrames);

    // Direct de-interleave into scratchInL_/R_ and interleaved writeback without intermediate memcpy
    for (int i = 0; i < numFrames; ++i) {
        scratchInL_[i] = buffer[i * 2];
        scratchInR_[i] = buffer[i * 2 + 1];
    }

    processInternalPrepared(
        conv.get(),
        scratchInL_.data(), scratchInR_.data(),
        scratchOutL_.data(), scratchOutR_.data(),
        numFrames
    );

    for (int i = 0; i < numFrames; ++i) {
        buffer[i * 2] = scratchOutL_[i];
        buffer[i * 2 + 1] = scratchOutR_[i];
    }
}

std::string JamesConvolver::getLoadedIrName() const {
    std::lock_guard<std::mutex> lock(metaMutex_);
    return loadedName_;
}

void JamesConvolver::getTelemetry(float* outTelemetry, int maxLen) const {
    if (!outTelemetry || maxLen <= 0) return;
    std::fill(outTelemetry, outTelemetry + maxLen, 0.0f);

    std::lock_guard<std::mutex> lock(metaMutex_);
    if (maxLen >= 1) outTelemetry[0] = hasIr_ ? 1.0f : 0.0f;
    if (maxLen >= 2) outTelemetry[1] = static_cast<float>(rawSampleRate_);
    if (maxLen >= 3) outTelemetry[2] = static_cast<float>(rawChannels_);
    if (maxLen >= 4) outTelemetry[3] = activeDurationMs_;
    if (maxLen >= 5) outTelemetry[4] = static_cast<float>(activeFrames_);
    if (maxLen >= 6) outTelemetry[5] = wasResampled_ ? 1.0f : 0.0f;
    if (maxLen >= 7) outTelemetry[6] = static_cast<float>(sampleRate_);
    if (maxLen >= 8) outTelemetry[7] = static_cast<float>(rawFrames_);
    if (maxLen >= 9) outTelemetry[8] = profileStats_[0];
    if (maxLen >= 10) outTelemetry[9] = profileStats_[1];
    if (maxLen >= 11) outTelemetry[10] = profileStats_[2];
    if (maxLen >= 12) outTelemetry[11] = profileStats_[3];
    if (maxLen >= 13) outTelemetry[12] = tubeEnabled_.load(std::memory_order_relaxed) ? 1.0f : 0.0f;
    if (maxLen >= 14) outTelemetry[13] = static_cast<float>(procMode_.load(std::memory_order_relaxed));
}

void JamesConvolver::getTonalCurve(float* outDb, int numBins) const {
    if (!outDb || numBins <= 0) return;
    std::lock_guard<std::mutex> lock(metaMutex_);
    int cnt = std::min(numBins, kProfileBins);
    std::memcpy(outDb, tonalCurve_, static_cast<size_t>(cnt) * sizeof(float));
    if (numBins > cnt) {
        std::fill(outDb + cnt, outDb + numBins, 0.0f);
    }
}

void JamesConvolver::getWaveform(float* outMin, float* outMax, int numPoints) const {
    if (!outMin || !outMax || numPoints <= 0) return;
    std::lock_guard<std::mutex> lock(metaMutex_);
    int cnt = std::min(numPoints, kProfileBins);
    std::memcpy(outMin, waveMin_, static_cast<size_t>(cnt) * sizeof(float));
    std::memcpy(outMax, waveMax_, static_cast<size_t>(cnt) * sizeof(float));
    if (numPoints > cnt) {
        std::fill(outMin + cnt, outMin + numPoints, 0.0f);
        std::fill(outMax + cnt, outMax + numPoints, 0.0f);
    }
}
