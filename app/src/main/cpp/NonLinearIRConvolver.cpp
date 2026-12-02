#include "NonLinearIRConvolver.h"
#include "AudioFileManager.h"
#include <android/log.h>
#include <cmath>
#include <algorithm>
#include <cstring>
#include <fstream>

#define TAG "NonLinearIRConvolver"

static const float PI = 3.14159265358979323846f;
static const float TWO_PI = 6.28318530717958647692f;
static const float EPSILON = 1e-12f;

NonLinearIRConvolver::NonLinearIRConvolver() {
    sampleRate_ = 48000;
    id_ = 12;

    // Allocate real-time processing buffers once at startup
    inputHistoryL_.resize(FFT_SIZE, 0.0f);
    inputHistoryR_.resize(FFT_SIZE, 0.0f);
    inputHistoryPosL_ = 0;
    inputHistoryPosR_ = 0;

    fftTimeBuffer_.resize(FFT_SIZE, std::complex<float>(0.0f, 0.0f));
    accumBufferL_.resize(FFT_SIZE, std::complex<float>(0.0f, 0.0f));
    accumBufferR_.resize(FFT_SIZE, std::complex<float>(0.0f, 0.0f));

    // Delay lines (max 20ms @ 192kHz)
    delayLineL_.resize(MAX_DELAY_SAMPLES, 0.0f);
    delayLineR_.resize(MAX_DELAY_SAMPLES, 0.0f);
    delayWritePosL_ = 0;
    delayWritePosR_ = 0;

    // Create a default clean unit impulse (Dirac delta)
    std::vector<float> defaultImpulse = { 1.0f, 0.0f };
    loadImpulseResponse(defaultImpulse, defaultImpulse, defaultImpulse, defaultImpulse, 2, 48000, 2, false, "Dirac Unit Pass");
}

void NonLinearIRConvolver::setSampleRate(int sampleRate) {
    if (sampleRate_ != sampleRate && sampleRate > 0) {
        sampleRate_ = sampleRate;
        reset();
        rebuildConvolutionData();
    }
}

void NonLinearIRConvolver::reset() {
    std::fill(inputHistoryL_.begin(), inputHistoryL_.end(), 0.0f);
    std::fill(inputHistoryR_.begin(), inputHistoryR_.end(), 0.0f);
    inputHistoryPosL_ = 0;
    inputHistoryPosR_ = 0;

    for (auto& pathHist : freqHistory_) {
        for (auto& part : pathHist) {
            std::fill(part.begin(), part.end(), std::complex<float>(0.0f, 0.0f));
        }
    }
    freqHistoryHead_ = 0;

    std::fill(delayLineL_.begin(), delayLineL_.end(), 0.0f);
    std::fill(delayLineR_.begin(), delayLineR_.end(), 0.0f);
    delayWritePosL_ = 0;
    delayWritePosR_ = 0;
}

void NonLinearIRConvolver::setBypass(bool bypass) {
    bypass_.store(bypass, std::memory_order_relaxed);
}

void NonLinearIRConvolver::setSaturationDrive(float drive) {
    saturationDrive_.store(std::clamp(drive, 0.0f, 5.0f), std::memory_order_relaxed);
}

void NonLinearIRConvolver::setOutputGainDb(float gainDb) {
    float clamped = std::clamp(gainDb, -36.0f, 24.0f);
    outputGainDb_.store(clamped, std::memory_order_relaxed);
    linearGain_.store(std::pow(10.0f, clamped / 20.0f), std::memory_order_relaxed);
    originalModeActive_.store(false, std::memory_order_relaxed);
}

void NonLinearIRConvolver::setDryWetMix(float mix) {
    dryWetMix_.store(std::clamp(mix, 0.0f, 1.0f), std::memory_order_relaxed);
}

void NonLinearIRConvolver::setAutoNormalize(bool normalize) {
    if (autoNormalize_.load() != normalize) {
        autoNormalize_.store(normalize, std::memory_order_relaxed);
        originalModeActive_.store(false, std::memory_order_relaxed);
        rebuildConvolutionData();
    }
}

void NonLinearIRConvolver::setMinimumPhase(bool enabled) {
    if (minimumPhase_.load() != enabled) {
        minimumPhase_.store(enabled, std::memory_order_relaxed);
        originalModeActive_.store(false, std::memory_order_relaxed);
        rebuildConvolutionData();
    }
}

void NonLinearIRConvolver::setChannelDelay(float delayLMs, float delayRMs) {
    delayLMs_.store(std::clamp(delayLMs, 0.0f, 20.0f), std::memory_order_relaxed);
    delayRMs_.store(std::clamp(delayRMs, 0.0f, 20.0f), std::memory_order_relaxed);
    originalModeActive_.store(false, std::memory_order_relaxed);
}

void NonLinearIRConvolver::setMode(int mode) {
    mode_.store(std::clamp(mode, 0, 2), std::memory_order_relaxed);
}

void NonLinearIRConvolver::setOptimizationMode(NonLinearIrOptimizationMode mode) {
    if (optimizationMode_.load() != mode) {
        optimizationMode_.store(mode, std::memory_order_relaxed);
        if (mode == NL_IR_OPT_MINIMUM_PHASE) {
            minimumPhase_.store(true, std::memory_order_relaxed);
        } else {
            minimumPhase_.store(false, std::memory_order_relaxed);
        }
        rebuildConvolutionData();
    }
}

void NonLinearIRConvolver::setAdvancedWaveConfig(const NonLinearIrAdvancedWaveConfig& config) {
    {
        std::lock_guard<std::mutex> lock(waveConfigMutex_);
        waveConfig_ = config;
    }
    rebuildConvolutionData();
}

NonLinearIrAdvancedWaveConfig NonLinearIRConvolver::getAdvancedWaveConfig() const {
    auto* self = const_cast<NonLinearIRConvolver*>(this);
    std::lock_guard<std::mutex> lock(self->waveConfigMutex_);
    return self->waveConfig_;
}

void NonLinearIRConvolver::setOriginalMode() {
    outputGainDb_.store(0.0f, std::memory_order_relaxed);
    linearGain_.store(1.0f, std::memory_order_relaxed);
    autoNormalize_.store(false, std::memory_order_relaxed);
    minimumPhase_.store(false, std::memory_order_relaxed);
    optimizationMode_.store(NL_IR_OPT_ORIGINAL, std::memory_order_relaxed);
    {
        std::lock_guard<std::mutex> lock(waveConfigMutex_);
        waveConfig_ = NonLinearIrAdvancedWaveConfig();
    }
    delayLMs_.store(0.0f, std::memory_order_relaxed);
    delayRMs_.store(0.0f, std::memory_order_relaxed);
    originalModeActive_.store(true, std::memory_order_relaxed);
    rebuildConvolutionData();
}

// JamesDSP Multi-Order Tube/Tape Non-Linear Waveshaper with Sub-Harmonic Body Fatness
float NonLinearIRConvolver::applyNonLinearWaveshaper(float inputSample) {
    float drive = saturationDrive_.load(std::memory_order_relaxed);
    if (drive <= 0.001f) return inputSample;

    float driven = inputSample * drive;
    // Multi-order asymmetric harmonic expansion (2nd harmonic warmth + 3rd harmonic punch)
    float sat = (driven + 0.18f * driven * driven - 0.08f * driven * driven * driven) /
                (1.0f + 0.18f * std::abs(driven) + 0.06f * driven * driven);
    return std::tanh(sat);
}

void NonLinearIRConvolver::applyJamesDspSaturationStereo(float inL, float inR, float& outL, float& outR) {
    float drive = saturationDrive_.load(std::memory_order_relaxed);
    if (drive <= 0.001f) {
        outL = inL;
        outR = inR;
        return;
    }

    // 1. Low-Frequency Acoustic Body & Fatness Extractor (< 160 Hz Linkwitz-Riley lowpass)
    double omega = 2.0 * 3.14159265358979323846 * 160.0 / static_cast<double>(sampleRate_);
    float alpha = static_cast<float>(std::sin(omega) * 0.70710678);
    float a0 = 1.0f + alpha;
    float b = static_cast<float>((1.0 - std::cos(omega)) * 0.5) / a0;
    float a1 = static_cast<float>(-2.0 * std::cos(omega)) / a0;
    float a2 = static_cast<float>(1.0 - alpha) / a0;

    float lowL = b * inL + bodyLpL1_;
    bodyLpL1_ = b * 2.0f * inL - a1 * lowL + bodyLpL2_;
    bodyLpL2_ = b * inL - a2 * lowL;

    float lowR = b * inR + bodyLpR1_;
    bodyLpR1_ = b * 2.0f * inR - a1 * lowR + bodyLpR2_;
    bodyLpR2_ = b * inR - a2 * lowR;

    // Dynamic Body Density / Fatness reinforcement (adds analog low-end weight)
    float fatnessFactor = 0.32f * std::min(drive, 2.5f);
    float bodyL = std::tanh(lowL * 2.2f) * fatnessFactor;
    float bodyR = std::tanh(lowR * 2.2f) * fatnessFactor;

    // 2. Multi-Order Asymmetric Tube & Tape Saturation Stage
    float drivenL = inL * drive;
    float drivenR = inR * drive;

    float satL = (drivenL + 0.18f * drivenL * drivenL - 0.08f * drivenL * drivenL * drivenL) /
                 (1.0f + 0.18f * std::abs(drivenL) + 0.06f * drivenL * drivenL);
    float satR = (drivenR + 0.18f * drivenR * drivenR - 0.08f * drivenR * drivenR * drivenR) /
                 (1.0f + 0.18f * std::abs(drivenR) + 0.06f * drivenR * drivenR);

    // Sum saturated signal with warm body density and apply soft knee limiter
    float norm = std::max(1.0f, drive * 0.85f);
    outL = std::tanh((satL + bodyL) / norm);
    outR = std::tanh((satR + bodyR) / norm);
}

// FuzzMeasure-Style Acoustic Reverb & Frequency Response Extraction
void NonLinearIRConvolver::computeFuzzMeasureAcoustics(NonLinearIrConvolutionData& data, const std::vector<float>& samplesL, int sr) {
    if (samplesL.empty() || sr <= 0) return;

    size_t N = samplesL.size();
    std::vector<double> edc(N, 0.0);

    // Schroeder Backward Integration on Energy Decay Curve
    double accum = 0.0;
    for (int i = static_cast<int>(N) - 1; i >= 0; --i) {
        accum += static_cast<double>(samplesL[i] * samplesL[i]);
        edc[i] = accum;
    }

    double totalEnergy = edc[0];
    if (totalEnergy < 1e-12) {
        data.rt60Seconds = 0.0f;
        data.clarityC50Db = 0.0f;
        data.clarityC80Db = 0.0f;
        data.itdgMs = 0.0f;
        data.bassRatio = 1.0f;
        data.trebleRatio = 1.0f;
        data.acousticEqCurve.assign(64, 0.0f);
        return;
    }

    // 1. RT60 Estimation via T20 / T30 linear regression
    double tMinus5 = -1.0;
    double tMinus25 = -1.0;
    double tMinus35 = -1.0;

    for (size_t i = 0; i < N; ++i) {
        double ratioDb = 10.0 * std::log10(edc[i] / totalEnergy);
        if (tMinus5 < 0.0 && ratioDb <= -5.0) {
            tMinus5 = static_cast<double>(i) / sr;
        }
        if (tMinus25 < 0.0 && ratioDb <= -25.0) {
            tMinus25 = static_cast<double>(i) / sr;
        }
        if (tMinus35 < 0.0 && ratioDb <= -35.0) {
            tMinus35 = static_cast<double>(i) / sr;
        }
    }

    float estRt60 = 0.0f;
    if (tMinus5 >= 0.0 && tMinus35 >= 0.0) {
        estRt60 = static_cast<float>((tMinus35 - tMinus5) * 2.0); // T30 extrapolated
    } else if (tMinus5 >= 0.0 && tMinus25 >= 0.0) {
        estRt60 = static_cast<float>((tMinus25 - tMinus5) * 3.0); // T20 extrapolated
    } else {
        estRt60 = static_cast<float>(N) / static_cast<float>(sr);
    }
    data.rt60Seconds = std::clamp(estRt60, 0.02f, 15.0f);

    // 2. Clarity C50 (Speech) and C80 (Music)
    size_t idx50 = std::min(N, static_cast<size_t>(sr * 0.050));
    size_t idx80 = std::min(N, static_cast<size_t>(sr * 0.080));

    double eEarly50 = totalEnergy - edc[idx50];
    double eLate50 = std::max(1e-12, edc[idx50]);
    data.clarityC50Db = static_cast<float>(10.0 * std::log10(std::max(1e-12, eEarly50) / eLate50));

    double eEarly80 = totalEnergy - edc[idx80];
    double eLate80 = std::max(1e-12, edc[idx80]);
    data.clarityC80Db = static_cast<float>(10.0 * std::log10(std::max(1e-12, eEarly80) / eLate80));

    // 3. ITDG (Initial Time Delay Gap)
    float maxPeak = 0.0f;
    size_t peakIdx = 0;
    for (size_t i = 0; i < std::min(N, static_cast<size_t>(sr * 0.050)); ++i) {
        float absVal = std::abs(samplesL[i]);
        if (absVal > maxPeak) {
            maxPeak = absVal;
            peakIdx = i;
        }
    }

    size_t reflIdx = peakIdx;
    float threshRefl = maxPeak * 0.20f;
    for (size_t i = peakIdx + static_cast<size_t>(sr * 0.001); i < std::min(N, static_cast<size_t>(sr * 0.050)); ++i) {
        if (std::abs(samplesL[i]) > threshRefl) {
            reflIdx = i;
            break;
        }
    }
    data.itdgMs = static_cast<float>(reflIdx - peakIdx) * 1000.0f / sr;

    // 4. FuzzMeasure 64-Band Acoustic EQ Curve Extraction
    data.acousticEqCurve.assign(64, 0.0f);
    size_t fftN = 512;
    std::vector<std::complex<float>> fftBuf(fftN, std::complex<float>(0.0f, 0.0f));
    for (size_t i = 0; i < std::min(N, fftN); ++i) {
        float win = 0.5f * (1.0f - std::cos(2.0f * 3.14159265358979323846f * i / (fftN - 1)));
        fftBuf[i] = std::complex<float>(samplesL[i] * win, 0.0f);
    }
    computeFft(fftBuf, false);

    for (int b = 0; b < 64; ++b) {
        double freqHz = 20.0 * std::pow(20000.0 / 20.0, static_cast<double>(b) / 63.0);
        int binIdx = std::clamp(static_cast<int>(freqHz * fftN / sr), 1, 255);
        float mag = std::abs(fftBuf[binIdx]);
        float magDb = 20.0f * std::log10(std::max(1e-5f, mag));
        data.acousticEqCurve[b] = std::clamp(magDb, -48.0f, 24.0f);
    }

    float bassEnergy = 0.0f;
    float midEnergy = 0.0f;
    for (int b = 0; b < 16; ++b) bassEnergy += std::abs(fftBuf[b + 1]);
    for (int b = 16; b < 40; ++b) midEnergy += std::abs(fftBuf[b + 1]);
    data.bassRatio = (midEnergy > 1e-6f) ? std::clamp(bassEnergy / midEnergy, 0.2f, 3.0f) : 1.0f;
}

// 1. Unified Impulse Loader (.WAV and .IRS)
bool NonLinearIRConvolver::loadImpulseFile(const std::string& filePath) {
    if (filePath.empty()) return false;

    std::string lowerPath = filePath;
    std::transform(lowerPath.begin(), lowerPath.end(), lowerPath.begin(), ::tolower);

    std::vector<float> pcmData;
    int channels = 2;
    int sampleRate = 48000;

    if (lowerPath.find(".irs") != std::string::npos) {
        pcmData = parseIRSBinary(filePath);
        if (pcmData.empty()) {
            // Fallback to generic audio loader if raw IRS binary parser needed conversion
            AudioFileManager::loadFileMultiChannel(filePath, pcmData, sampleRate, channels);
        }
    } else if (lowerPath.find(".wav") != std::string::npos) {
        pcmData = parseWavFile(filePath);
        if (pcmData.empty()) {
            AudioFileManager::loadFileMultiChannel(filePath, pcmData, sampleRate, channels);
        }
    } else {
        if (!AudioFileManager::loadFileMultiChannel(filePath, pcmData, sampleRate, channels)) {
            return false;
        }
    }

    if (pcmData.empty()) return false;

    if (autoNormalize_.load(std::memory_order_relaxed)) {
        normalizeIR(pcmData);
    }

    std::string fileName = filePath.substr(filePath.find_last_of("/\\") + 1);
    size_t numFrames = pcmData.size() / channels;
    if (numFrames == 0) {
        numFrames = pcmData.size();
        channels = 1;
    }

    if (channels >= 4) {
        std::vector<float> sLL(numFrames), sLR(numFrames), sRL(numFrames), sRR(numFrames);
        for (size_t i = 0; i < numFrames; ++i) {
            sLL[i] = pcmData[i * channels];
            sLR[i] = pcmData[i * channels + 1];
            sRL[i] = pcmData[i * channels + 2];
            sRR[i] = pcmData[i * channels + 3];
        }
        return loadImpulseResponse(sLL, sLR, sRL, sRR, static_cast<int>(numFrames), sampleRate, 4, true, fileName);
    } else if (channels == 1) {
        std::vector<float> sL = pcmData;
        std::vector<float> sR = pcmData;
        return loadImpulseResponse(sL, sR, {}, {}, static_cast<int>(numFrames), sampleRate, 1, false, fileName);
    } else {
        std::vector<float> sL(numFrames);
        std::vector<float> sR(numFrames);
        for (size_t i = 0; i < numFrames; ++i) {
            sL[i] = pcmData[i * 2];
            sR[i] = pcmData[i * 2 + 1];
        }
        return loadImpulseResponse(sL, sR, {}, {}, static_cast<int>(numFrames), sampleRate, 2, false, fileName);
    }
}

std::vector<float> NonLinearIRConvolver::parseIRSBinary(const std::string& path) {
    std::vector<float> pcmData;
    std::ifstream file(path, std::ios::binary);
    if (!file.is_open()) return pcmData;

    file.seekg(0, std::ios::end);
    std::streamsize fileSize = file.tellg();
    file.seekg(0, std::ios::beg);

    if (fileSize < 12) return pcmData;

    std::vector<uint8_t> buffer(static_cast<size_t>(fileSize));
    file.read(reinterpret_cast<char*>(buffer.data()), fileSize);

    // Check if it is RIFF WAV wrapped (common in JamesDSP/ViPER4Android .irs files)
    if (buffer[0] == 'R' && buffer[1] == 'I' && buffer[2] == 'F' && buffer[3] == 'F') {
        file.close();
        return parseWavFile(path);
    }

    // Direct binary PCM IRS parsing (Raw float32 or int16 PCM)
    // Check if raw float32: divisible by 4
    if (fileSize % 4 == 0) {
        const float* fPtr = reinterpret_cast<const float*>(buffer.data());
        size_t count = fileSize / 4;
        bool validFloat = true;
        for (size_t i = 0; i < std::min(count, static_cast<size_t>(100)); ++i) {
            if (std::isnan(fPtr[i]) || std::isinf(fPtr[i]) || std::abs(fPtr[i]) > 100.0f) {
                validFloat = false;
                break;
            }
        }
        if (validFloat) {
            pcmData.assign(fPtr, fPtr + count);
            return pcmData;
        }
    }

    // Raw 16-bit signed PCM IRS
    if (fileSize % 2 == 0) {
        const int16_t* sPtr = reinterpret_cast<const int16_t*>(buffer.data());
        size_t count = fileSize / 2;
        pcmData.resize(count);
        for (size_t i = 0; i < count; ++i) {
            pcmData[i] = static_cast<float>(sPtr[i]) / 32768.0f;
        }
    }

    return pcmData;
}

std::vector<float> NonLinearIRConvolver::parseWavFile(const std::string& path) {
    std::vector<float> buffer;
    int sampleRate = 48000;
    int channels = 2;
    AudioFileManager::loadFileMultiChannel(path, buffer, sampleRate, channels);
    return buffer;
}

void NonLinearIRConvolver::normalizeIR(std::vector<float>& ir) {
    applyNormalization(ir);
}

void NonLinearIRConvolver::setupPartitionedFFT(const std::vector<float>& ir) {
    rebuildConvolutionData();
}

void NonLinearIRConvolver::performFFTConvolution(const float* inL, const float* inR, float* outL, float* outR, int samples) {
    auto dataPtr = std::atomic_load(&activeData_);
    if (!dataPtr || dataPtr->kernels.empty()) {
        std::memcpy(outL, inL, samples * sizeof(float));
        std::memcpy(outR, inR, samples * sizeof(float));
        return;
    }
    processBlockInternal(inL, inR, outL, outR, samples, *dataPtr);
}

// Direct Block Processing Interface (Real-Time Audio Loop)
void NonLinearIRConvolver::processBlock(const float* inputBuffer, float* outputBuffer, int numSamples) {
    if (!inputBuffer || !outputBuffer || numSamples <= 0) return;

    if (bypass_.load(std::memory_order_relaxed)) {
        std::memcpy(outputBuffer, inputBuffer, numSamples * sizeof(float));
        return;
    }

    std::vector<float> convolvedBlock(numSamples, 0.0f);
    std::vector<float> dummyR(numSamples, 0.0f);
    performFFTConvolution(inputBuffer, inputBuffer, convolvedBlock.data(), dummyR.data(), numSamples);

    float linearOutputGain = linearGain_.load(std::memory_order_relaxed);
    float mix = dryWetMix_.load(std::memory_order_relaxed);

    for (int i = 0; i < numSamples; ++i) {
        float wetSample = convolvedBlock[i];
        float saturatedSample = applyNonLinearWaveshaper(wetSample);
        float finalSample = (inputBuffer[i] * (1.0f - mix)) + (saturatedSample * mix);
        outputBuffer[i] = finalSample * linearOutputGain;
    }
}

// Fast Cooley-Tukey Radix-2 FFT
void NonLinearIRConvolver::computeFft(std::vector<std::complex<float>>& data, bool inverse) {
    int n = static_cast<int>(data.size());
    if (n <= 1) return;

    int shift = 0;
    while ((1 << shift) < n) shift++;
    shift = 32 - shift;

    for (int i = 1; i < n; ++i) {
        uint32_t j = static_cast<uint32_t>(i);
        j = ((j & 0xaaaaaaaa) >> 1) | ((j & 0x55555555) << 1);
        j = ((j & 0xcccccccc) >> 2) | ((j & 0x33333333) << 2);
        j = ((j & 0xf0f0f0f0) >> 4) | ((j & 0x0f0f0f0f) << 4);
        j = ((j & 0xff00ff00) >> 8) | ((j & 0x00ff00ff) << 8);
        j = (j >> 16) | (j << 16);
        j >>= shift;
        if (i < static_cast<int>(j)) {
            std::swap(data[i], data[j]);
        }
    }

    for (int len = 2; len <= n; len <<= 1) {
        float angle = TWO_PI / static_cast<float>(len) * (inverse ? -1.0f : 1.0f);
        std::complex<float> wlen(std::cos(angle), std::sin(angle));
        for (int i = 0; i < n; i += len) {
            std::complex<float> w(1.0f, 0.0f);
            int halfLen = len >> 1;
            for (int j = 0; j < halfLen; ++j) {
                std::complex<float> u = data[i + j];
                std::complex<float> v = data[i + j + halfLen] * w;
                data[i + j] = u + v;
                data[i + j + halfLen] = u - v;
                w *= wlen;
            }
        }
    }

    if (inverse) {
        float invN = 1.0f / static_cast<float>(n);
        for (int i = 0; i < n; ++i) {
            data[i] *= invN;
        }
    }
}

std::vector<float> NonLinearIRConvolver::resampleAudio(const std::vector<float>& inSamples, int inRate, int outRate) {
    if (inRate == outRate || inSamples.empty()) return inSamples;
    double ratio = static_cast<double>(outRate) / static_cast<double>(inRate);
    size_t outSize = static_cast<size_t>(std::ceil(inSamples.size() * ratio));
    std::vector<float> out(outSize, 0.0f);

    for (size_t i = 0; i < outSize; ++i) {
        double srcPos = i / ratio;
        int idx = static_cast<int>(srcPos);
        double frac = srcPos - idx;

        float p0 = (idx > 0) ? inSamples[idx - 1] : inSamples[0];
        float p1 = (idx < static_cast<int>(inSamples.size())) ? inSamples[idx] : inSamples.back();
        float p2 = (idx + 1 < static_cast<int>(inSamples.size())) ? inSamples[idx + 1] : p1;
        float p3 = (idx + 2 < static_cast<int>(inSamples.size())) ? inSamples[idx + 2] : p2;

        float a0 = -0.5f * p0 + 1.5f * p1 - 1.5f * p2 + 0.5f * p3;
        float a1 = p0 - 2.5f * p1 + 2.0f * p2 - 0.5f * p3;
        float a2 = -0.5f * p0 + 0.5f * p2;
        float a3 = p1;

        out[i] = static_cast<float>(((a0 * frac + a1) * frac + a2) * frac + a3);
    }
    return out;
}

void NonLinearIRConvolver::applyNormalization(std::vector<float>& samples) {
    if (samples.empty()) return;
    float maxPeak = 0.0f;
    for (float s : samples) {
        float absVal = std::abs(s);
        if (absVal > maxPeak) maxPeak = absVal;
    }
    if (maxPeak > 1e-6f) {
        float normFactor = 0.95f / maxPeak;
        for (float& s : samples) s *= normFactor;
    }
}

std::vector<float> NonLinearIRConvolver::convertToMinimumPhase(const std::vector<float>& samples) {
    if (samples.empty()) return samples;
    int n = static_cast<int>(samples.size());
    int fftN = 1;
    while (fftN < n * 2) fftN <<= 1;
    if (fftN < 512) fftN = 512;

    std::vector<std::complex<float>> work(fftN, std::complex<float>(0.0f, 0.0f));
    for (int i = 0; i < n; ++i) work[i] = std::complex<float>(samples[i], 0.0f);
    computeFft(work, false);

    for (int i = 0; i < fftN; ++i) {
        float mag = std::abs(work[i]);
        if (mag < 1e-12f) mag = 1e-12f;
        work[i] = std::complex<float>(std::log(mag), 0.0f);
    }
    computeFft(work, true);

    for (int i = 1; i < fftN / 2; ++i) work[i] *= 2.0f;
    for (int i = fftN / 2 + 1; i < fftN; ++i) work[i] = std::complex<float>(0.0f, 0.0f);

    computeFft(work, false);
    for (int i = 0; i < fftN; ++i) work[i] = std::exp(work[i]);
    computeFft(work, true);

    std::vector<float> result(n, 0.0f);
    for (int i = 0; i < n; ++i) result[i] = work[i].real();
    applyNormalization(result);
    return result;
}

void NonLinearIRConvolver::buildKernel(const std::vector<float>& impulse, NonLinearIrEngineKernel& kernel, int partSize) {
    kernel.partitionSize = partSize;
    kernel.fftSize = partSize * 2;
    int impLen = static_cast<int>(impulse.size());
    if (impLen == 0) {
        kernel.numPartitions = 0;
        kernel.partitions.clear();
        return;
    }

    int numParts = (impLen + partSize - 1) / partSize;
    kernel.numPartitions = numParts;
    kernel.partitions.resize(numParts);

    std::vector<std::complex<float>> partTime(kernel.fftSize, std::complex<float>(0.0f, 0.0f));

    for (int p = 0; p < numParts; ++p) {
        int offset = p * partSize;
        for (int i = 0; i < partSize; ++i) {
            int srcIdx = offset + i;
            partTime[i] = (srcIdx < impLen) ? std::complex<float>(impulse[srcIdx], 0.0f) : std::complex<float>(0.0f, 0.0f);
        }
        for (int i = partSize; i < kernel.fftSize; ++i) {
            partTime[i] = std::complex<float>(0.0f, 0.0f);
        }

        computeFft(partTime, false);
        kernel.partitions[p].freqData = partTime;
    }
}

void NonLinearIRConvolver::rebuildConvolutionData() {
    std::lock_guard<std::mutex> lock(loadMutex_);
    if (rawSamplesL_.empty()) return;

    auto newData = std::make_shared<NonLinearIrConvolutionData>();
    newData->sampleRate = sampleRate_;
    newData->displayName = rawName_;
    newData->originalChannels = rawChannels_;
    newData->originalSampleRate = rawSampleRate_;
    newData->isTrueStereo = rawIsTrueStereo_;

    std::vector<float> pL = (rawSampleRate_ != sampleRate_) ? resampleAudio(rawSamplesL_, rawSampleRate_, sampleRate_) : rawSamplesL_;
    std::vector<float> pR = (rawSampleRate_ != sampleRate_) ? resampleAudio(rawSamplesR_, rawSampleRate_, sampleRate_) : rawSamplesR_;
    std::vector<float> pRL = (rawIsTrueStereo_ && rawSampleRate_ != sampleRate_) ? resampleAudio(rawSamplesRL_, rawSampleRate_, sampleRate_) : rawSamplesRL_;
    std::vector<float> pRR = (rawIsTrueStereo_ && rawSampleRate_ != sampleRate_) ? resampleAudio(rawSamplesRR_, rawSampleRate_, sampleRate_) : rawSamplesRR_;

    if (minimumPhase_.load(std::memory_order_relaxed)) {
        pL = convertToMinimumPhase(pL);
        pR = convertToMinimumPhase(pR);
        if (rawIsTrueStereo_) {
            pRL = convertToMinimumPhase(pRL);
            pRR = convertToMinimumPhase(pRR);
        }
    }

    if (autoNormalize_.load(std::memory_order_relaxed)) {
        applyNormalization(pL);
        applyNormalization(pR);
        if (rawIsTrueStereo_) {
            applyNormalization(pRL);
            applyNormalization(pRR);
        }
    }

    newData->lengthSamples = static_cast<int>(pL.size());
    newData->lengthMs = (newData->lengthSamples * 1000.0f) / sampleRate_;

    // Waveform preview (256 bins)
    int numWaveBins = 256;
    newData->waveformMin.assign(numWaveBins, 0.0f);
    newData->waveformMax.assign(numWaveBins, 0.0f);
    if (!pL.empty()) {
        int step = std::max(1, static_cast<int>(pL.size() / numWaveBins));
        for (int i = 0; i < numWaveBins; ++i) {
            float minV = 0.0f, maxV = 0.0f;
            int start = i * step;
            int end = std::min(start + step, static_cast<int>(pL.size()));
            for (int s = start; s < end; ++s) {
                float v = pL[s];
                if (v < minV) minV = v;
                if (v > maxV) maxV = v;
            }
            newData->waveformMin[i] = minV;
            newData->waveformMax[i] = maxV;
        }
    }

    // FuzzMeasure Acoustic Analysis: RT60, C50/C80, ITDG, and 64-band Acoustic EQ Extraction
    computeFuzzMeasureAcoustics(*newData, pL, sampleRate_);

    // Build Kernels
    if (rawIsTrueStereo_) {
        newData->mode = NL_IR_MODE_TRUE_STEREO;
        newData->kernels.resize(4);
        buildKernel(pL, newData->kernels[0], PARTITION_SIZE);
        buildKernel(pR, newData->kernels[1], PARTITION_SIZE);
        buildKernel(pRL, newData->kernels[2], PARTITION_SIZE);
        buildKernel(pRR, newData->kernels[3], PARTITION_SIZE);
    } else {
        newData->mode = (rawChannels_ == 1) ? NL_IR_MODE_MONO : NL_IR_MODE_STEREO;
        newData->kernels.resize(2);
        buildKernel(pL, newData->kernels[0], PARTITION_SIZE);
        buildKernel(pR, newData->kernels[1], PARTITION_SIZE);
    }

    int maxPartitions = 1;
    for (const auto& k : newData->kernels) {
        if (k.numPartitions > maxPartitions) maxPartitions = k.numPartitions;
    }

    int numPaths = rawIsTrueStereo_ ? 4 : 2;
    freqHistory_.assign(numPaths, std::vector<std::vector<std::complex<float>>>(
        maxPartitions, std::vector<std::complex<float>>(FFT_SIZE, std::complex<float>(0.0f, 0.0f))
    ));
    freqHistoryHead_ = 0;

    std::atomic_store(&activeData_, newData);
}

bool NonLinearIRConvolver::loadImpulseResponse(const std::vector<float>& samplesL,
                                              const std::vector<float>& samplesR,
                                              const std::vector<float>& samplesRL,
                                              const std::vector<float>& samplesRR,
                                              int length,
                                              int fileSampleRate,
                                              int channels,
                                              bool isTrueStereo,
                                              const std::string& name) {
    if (samplesL.empty()) return false;
    {
        std::lock_guard<std::mutex> lock(loadMutex_);
        rawSamplesL_ = samplesL;
        rawSamplesR_ = samplesR.empty() ? samplesL : samplesR;
        rawSamplesRL_ = samplesRL;
        rawSamplesRR_ = samplesRR;
        rawLength_ = length;
        rawSampleRate_ = fileSampleRate;
        rawChannels_ = channels;
        rawIsTrueStereo_ = isTrueStereo;
        rawName_ = name.empty() ? "Custom IR" : name;
    }
    rebuildConvolutionData();
    return true;
}

bool NonLinearIRConvolver::loadTrueStereoFromFiles(const std::string& path1, const std::string& path2) {
    std::vector<float> buf1, buf2;
    int sr1 = 48000, sr2 = 48000;
    int ch1 = 2, ch2 = 2;

    if (!AudioFileManager::loadFileMultiChannel(path1, buf1, sr1, ch1) ||
        !AudioFileManager::loadFileMultiChannel(path2, buf2, sr2, ch2)) {
        return false;
    }

    size_t numFrames1 = buf1.size() / ch1;
    size_t numFrames2 = buf2.size() / ch2;
    size_t minFrames = std::min(numFrames1, numFrames2);

    std::vector<float> sLL(minFrames), sLR(minFrames), sRL(minFrames), sRR(minFrames);
    for (size_t i = 0; i < minFrames; ++i) {
        sLL[i] = buf1[i * ch1];
        sLR[i] = (ch1 > 1) ? buf1[i * ch1 + 1] : buf1[i * ch1];
        sRL[i] = buf2[i * ch2];
        sRR[i] = (ch2 > 1) ? buf2[i * ch2 + 1] : buf2[i * ch2];
    }

    std::string name1 = path1.substr(path1.find_last_of("/\\") + 1);
    std::string name2 = path2.substr(path2.find_last_of("/\\") + 1);
    return loadImpulseResponse(sLL, sLR, sRL, sRR, static_cast<int>(minFrames), sr1, 4, true, name1 + " + " + name2);
}

void NonLinearIRConvolver::processBlockInternal(const float* inL, const float* inR, float* outL, float* outR, int numFrames, const NonLinearIrConvolutionData& data) {
    int activeMode = mode_.load(std::memory_order_relaxed);
    bool isTrueSt = (data.mode == NL_IR_MODE_TRUE_STEREO || activeMode == NL_IR_MODE_TRUE_STEREO) && (data.kernels.size() >= 4);

    for (int i = 0; i < numFrames; ++i) {
        inputHistoryL_[PARTITION_SIZE + i] = inL[i];
        inputHistoryR_[PARTITION_SIZE + i] = inR[i];
    }

    // FFT Left
    for (int i = 0; i < FFT_SIZE; ++i) {
        fftTimeBuffer_[i] = std::complex<float>(inputHistoryL_[i], 0.0f);
    }
    computeFft(fftTimeBuffer_, false);
    if (!freqHistory_.empty() && !freqHistory_[0].empty()) {
        freqHistory_[0][freqHistoryHead_] = fftTimeBuffer_;
    }

    // FFT Right
    for (int i = 0; i < FFT_SIZE; ++i) {
        fftTimeBuffer_[i] = std::complex<float>(inputHistoryR_[i], 0.0f);
    }
    computeFft(fftTimeBuffer_, false);
    if (freqHistory_.size() > 1 && !freqHistory_[1].empty()) {
        freqHistory_[1][freqHistoryHead_] = fftTimeBuffer_;
    }

    std::fill(accumBufferL_.begin(), accumBufferL_.end(), std::complex<float>(0.0f, 0.0f));
    std::fill(accumBufferR_.begin(), accumBufferR_.end(), std::complex<float>(0.0f, 0.0f));

    if (isTrueSt) {
        const auto& kLL = data.kernels[0];
        const auto& kLR = data.kernels[1];
        const auto& kRL = data.kernels[2];
        const auto& kRR = data.kernels[3];
        int numParts = kLL.numPartitions;
        int histLen = static_cast<int>(freqHistory_[0].size());

        for (int p = 0; p < numParts; ++p) {
            int histIdx = (freqHistoryHead_ - p + histLen) % histLen;
            const auto& inFreqL = freqHistory_[0][histIdx];
            const auto& inFreqR = freqHistory_[1][histIdx];

            const auto& hLL = kLL.partitions[p].freqData;
            const auto& hLR = kLR.partitions[p].freqData;
            const auto& hRL = kRL.partitions[p].freqData;
            const auto& hRR = kRR.partitions[p].freqData;

            for (int k = 0; k < FFT_SIZE; ++k) {
                accumBufferL_[k] += (inFreqL[k] * hLL[k]) + (inFreqR[k] * hRL[k]);
                accumBufferR_[k] += (inFreqR[k] * hRR[k]) + (inFreqL[k] * hLR[k]);
            }
        }
    } else if (activeMode == NL_IR_MODE_MONO || data.mode == NL_IR_MODE_MONO) {
        const auto& kMono = data.kernels[0];
        int numParts = kMono.numPartitions;
        int histLen = static_cast<int>(freqHistory_[0].size());

        for (int p = 0; p < numParts; ++p) {
            int histIdx = (freqHistoryHead_ - p + histLen) % histLen;
            const auto& inFreqL = freqHistory_[0][histIdx];
            const auto& inFreqR = freqHistory_[1][histIdx];
            const auto& hM = kMono.partitions[p].freqData;

            for (int k = 0; k < FFT_SIZE; ++k) {
                std::complex<float> mixedIn = (inFreqL[k] + inFreqR[k]) * 0.5f;
                accumBufferL_[k] += mixedIn * hM[k];
            }
        }
        accumBufferR_ = accumBufferL_;
    } else {
        const auto& kL = data.kernels[0];
        const auto& kR = (data.kernels.size() > 1) ? data.kernels[1] : data.kernels[0];
        int numParts = std::max(kL.numPartitions, kR.numPartitions);
        int histLen = static_cast<int>(freqHistory_[0].size());

        for (int p = 0; p < numParts; ++p) {
            int histIdx = (freqHistoryHead_ - p + histLen) % histLen;
            const auto& inFreqL = freqHistory_[0][histIdx];
            const auto& inFreqR = freqHistory_[1][histIdx];

            if (p < kL.numPartitions) {
                const auto& hL = kL.partitions[p].freqData;
                for (int k = 0; k < FFT_SIZE; ++k) {
                    accumBufferL_[k] += inFreqL[k] * hL[k];
                }
            }
            if (p < kR.numPartitions) {
                const auto& hR = kR.partitions[p].freqData;
                for (int k = 0; k < FFT_SIZE; ++k) {
                    accumBufferR_[k] += inFreqR[k] * hR[k];
                }
            }
        }
    }

    computeFft(accumBufferL_, true);
    computeFft(accumBufferR_, true);

    for (int i = 0; i < numFrames; ++i) {
        outL[i] = accumBufferL_[PARTITION_SIZE + i].real();
        outR[i] = accumBufferR_[PARTITION_SIZE + i].real();
    }

    std::memcpy(inputHistoryL_.data(), inputHistoryL_.data() + PARTITION_SIZE, PARTITION_SIZE * sizeof(float));
    std::memcpy(inputHistoryR_.data(), inputHistoryR_.data() + PARTITION_SIZE, PARTITION_SIZE * sizeof(float));

    int histLen = static_cast<int>(freqHistory_[0].size());
    freqHistoryHead_ = (freqHistoryHead_ + 1) % histLen;
}

// Master Interleaved Stereo DSP Loop
void NonLinearIRConvolver::process(float* buffer, int numFrames) {
    if (bypass_.load(std::memory_order_relaxed)) return;

    auto dataPtr = std::atomic_load(&activeData_);
    if (!dataPtr || dataPtr->kernels.empty()) return;

    float gain = linearGain_.load(std::memory_order_relaxed);
    float mix = dryWetMix_.load(std::memory_order_relaxed);
    float dLMs = delayLMs_.load(std::memory_order_relaxed);
    float dRMs = delayRMs_.load(std::memory_order_relaxed);

    float delaySamplesL = (dLMs * 0.001f) * sampleRate_;
    float delaySamplesR = (dRMs * 0.001f) * sampleRate_;

    int framesRemaining = numFrames;
    int frameOffset = 0;

    alignas(16) float chunkInL[PARTITION_SIZE];
    alignas(16) float chunkInR[PARTITION_SIZE];
    alignas(16) float chunkOutL[PARTITION_SIZE];
    alignas(16) float chunkOutR[PARTITION_SIZE];

    while (framesRemaining > 0) {
        int chunkSize = std::min(framesRemaining, PARTITION_SIZE);

        for (int i = 0; i < chunkSize; ++i) {
            chunkInL[i] = buffer[(frameOffset + i) * 2];
            chunkInR[i] = buffer[(frameOffset + i) * 2 + 1];
        }
        for (int i = chunkSize; i < PARTITION_SIZE; ++i) {
            chunkInL[i] = 0.0f;
            chunkInR[i] = 0.0f;
        }

        // 1. Zero-latency partitioned FFT convolution
        processBlockInternal(chunkInL, chunkInR, chunkOutL, chunkOutR, PARTITION_SIZE, *dataPtr);

        // 2. Post-convolution Non-Linear Harmonic Saturation (Warm Tube/Tape) + Dry/Wet + Gain
        for (int i = 0; i < chunkSize; ++i) {
            float dryL = chunkInL[i];
            float dryR = chunkInR[i];

            float convolvedL = chunkOutL[i];
            float convolvedR = chunkOutR[i];

            // JamesDSP Harmonic saturation stage with Sub-Harmonic Body Fatness
            float satL = 0.0f, satR = 0.0f;
            applyJamesDspSaturationStereo(convolvedL, convolvedR, satL, satR);

            // Dry/Wet Mix
            float mixedL = (dryL * (1.0f - mix)) + (satL * mix);
            float mixedR = (dryR * (1.0f - mix)) + (satR * mix);

            // Output Linear Gain
            float outSampleL = mixedL * gain;
            float outSampleR = mixedR * gain;

            // Channel Delays
            if (delaySamplesL > 0.01f) {
                delayLineL_[delayWritePosL_] = outSampleL;
                double readPos = static_cast<double>(delayWritePosL_) - delaySamplesL;
                while (readPos < 0.0) readPos += MAX_DELAY_SAMPLES;
                int r0 = static_cast<int>(std::floor(readPos)) % MAX_DELAY_SAMPLES;
                int r1 = (r0 + 1) % MAX_DELAY_SAMPLES;
                float frac = static_cast<float>(readPos - std::floor(readPos));
                outSampleL = delayLineL_[r0] * (1.0f - frac) + delayLineL_[r1] * frac;
                delayWritePosL_ = (delayWritePosL_ + 1) % MAX_DELAY_SAMPLES;
            }

            if (delaySamplesR > 0.01f) {
                delayLineR_[delayWritePosR_] = outSampleR;
                double readPos = static_cast<double>(delayWritePosR_) - delaySamplesR;
                while (readPos < 0.0) readPos += MAX_DELAY_SAMPLES;
                int r0 = static_cast<int>(std::floor(readPos)) % MAX_DELAY_SAMPLES;
                int r1 = (r0 + 1) % MAX_DELAY_SAMPLES;
                float frac = static_cast<float>(readPos - std::floor(readPos));
                outSampleR = delayLineR_[r0] * (1.0f - frac) + delayLineR_[r1] * frac;
                delayWritePosR_ = (delayWritePosR_ + 1) % MAX_DELAY_SAMPLES;
            }

            buffer[(frameOffset + i) * 2] = outSampleL;
            buffer[(frameOffset + i) * 2 + 1] = outSampleR;
        }

        framesRemaining -= chunkSize;
        frameOffset += chunkSize;
    }
}

int NonLinearIRConvolver::getWaveformData(float* outMinPeaks, float* outMaxPeaks, int numPoints) {
    auto dataPtr = std::atomic_load(&activeData_);
    if (!dataPtr || dataPtr->waveformMin.empty() || numPoints <= 0) return 0;

    int srcBins = static_cast<int>(dataPtr->waveformMin.size());
    for (int i = 0; i < numPoints; ++i) {
        int srcIdx = (i * srcBins) / numPoints;
        srcIdx = std::clamp(srcIdx, 0, srcBins - 1);
        outMinPeaks[i] = dataPtr->waveformMin[srcIdx];
        outMaxPeaks[i] = dataPtr->waveformMax[srcIdx];
    }
    return numPoints;
}

void NonLinearIRConvolver::getTelemetry(float* outTelemetry, int size) {
    if (!outTelemetry || size < 6) return;
    auto dataPtr = std::atomic_load(&activeData_);
    if (dataPtr) {
        outTelemetry[0] = dataPtr->lengthMs;
        outTelemetry[1] = static_cast<float>(dataPtr->originalChannels);
        outTelemetry[2] = static_cast<float>(dataPtr->originalSampleRate);
        outTelemetry[3] = dataPtr->isTrueStereo ? 1.0f : 0.0f;
        outTelemetry[4] = static_cast<float>(dataPtr->lengthSamples);
        outTelemetry[5] = outputGainDb_.load(std::memory_order_relaxed);
        if (size >= 12) {
            outTelemetry[6] = dataPtr->rt60Seconds;
            outTelemetry[7] = dataPtr->clarityC50Db;
            outTelemetry[8] = dataPtr->itdgMs;
            outTelemetry[9] = dataPtr->bassRatio;
            outTelemetry[10] = dataPtr->clarityC80Db;
            outTelemetry[11] = saturationDrive_.load(std::memory_order_relaxed);
        }
    } else {
        std::fill(outTelemetry, outTelemetry + size, 0.0f);
    }
}

int NonLinearIRConvolver::getAcousticEqCurve(float* outEqCurve, int numBins) {
    if (!outEqCurve || numBins <= 0) return 0;
    auto dataPtr = std::atomic_load(&activeData_);
    if (!dataPtr || dataPtr->acousticEqCurve.empty()) {
        std::fill(outEqCurve, outEqCurve + numBins, 0.0f);
        return 0;
    }
    int count = std::min(numBins, static_cast<int>(dataPtr->acousticEqCurve.size()));
    std::memcpy(outEqCurve, dataPtr->acousticEqCurve.data(), count * sizeof(float));
    return count;
}

std::string NonLinearIRConvolver::getLoadedIrName() const {
    auto dataPtr = std::atomic_load(&activeData_);
    if (dataPtr) return dataPtr->displayName;
    return "None";
}
