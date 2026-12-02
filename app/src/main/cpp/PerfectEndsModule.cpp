#include "PerfectEndsModule.h"

#include <algorithm>
#include <cmath>

#if defined(__SSE__) || defined(_M_IX86) || defined(_M_X64)
#include <xmmintrin.h>
#endif

namespace perfectends {

namespace {

constexpr double kPi = 3.14159265358979323846;
constexpr double kButterworthQ = 0.70710678118654752440;
constexpr float kEpsilon = 1e-12f;
constexpr float kEnvFloor = 1e-4f;

class ScopedDenormalGuard {
public:
    ScopedDenormalGuard() noexcept {
#if defined(__aarch64__)
        uint64_t fpcr = 0;
        asm volatile("mrs %0, fpcr" : "=r"(fpcr));
        prevState_ = fpcr;
        asm volatile("msr fpcr, %0" : : "r"(fpcr | (1ULL << 24)));
#elif defined(__arm__) && defined(__VFP_FP__) && !defined(__SOFTFP__)
        uint32_t fpscr = 0;
        asm volatile("vmrs %0, fpscr" : "=r"(fpscr));
        prevState_ = fpscr;
        asm volatile("vmsr fpscr, %0" : : "r"(fpscr | (1U << 24)));
#elif defined(__SSE__)
        prevState_ = _mm_getcsr();
        _mm_setcsr(prevState_ | 0x8040U);
#endif
    }

    ~ScopedDenormalGuard() noexcept {
#if defined(__aarch64__)
        asm volatile("msr fpcr, %0" : : "r"(prevState_));
#elif defined(__arm__) && defined(__VFP_FP__) && !defined(__SOFTFP__)
        asm volatile("vmsr fpscr, %0" : : "r"(prevState_));
#elif defined(__SSE__)
        _mm_setcsr(prevState_);
#endif
    }

private:
#if defined(__aarch64__)
    uint64_t prevState_ = 0;
#elif defined(__arm__) && defined(__VFP_FP__) && !defined(__SOFTFP__)
    uint32_t prevState_ = 0;
#elif defined(__SSE__)
    unsigned int prevState_ = 0;
#endif
};

inline float calcOnePoleAlpha(double timeSec, double sr) noexcept {
    if (timeSec <= 0.0 || sr <= 0.0) return 1.0f;
    return static_cast<float>(1.0 - std::exp(-1.0 / (timeSec * sr)));
}

} // namespace

PerfectEndsModule::PerfectEndsModule() noexcept {
    id_ = 27;
    initFftTables();
    setSampleRate(48000);
}

inline float PerfectEndsModule::clampf(float v, float lo, float hi) noexcept {
    return (v < lo) ? lo : ((v > hi) ? hi : v);
}

inline float PerfectEndsModule::sanitizeSample(float v) noexcept {
    return std::isfinite(v) ? clampf(v, -16.0f, 16.0f) : 0.0f;
}

inline float PerfectEndsModule::flushDenormal(float v) noexcept {
    return (std::abs(v) < kEpsilon) ? 0.0f : v;
}

inline float PerfectEndsModule::fastTanh(float x) noexcept {
    if (x >= 3.0f) return 1.0f;
    if (x <= -3.0f) return -1.0f;
    const float x2 = x * x;
    return x * (27.0f + x2) / (27.0f + 9.0f * x2);
}

inline float PerfectEndsModule::processBiquad(float x, const BiquadCoeffs& c, BiquadState& s) noexcept {
    const float y = c.b0 * x + s.z1;
    s.z1 = flushDenormal(c.b1 * x - c.a1 * y + s.z2);
    s.z2 = flushDenormal(c.b2 * x - c.a2 * y);
    return y;
}

void PerfectEndsModule::makeButterworthLPF(double freq, double sr, BiquadCoeffs& out) noexcept {
    const double safeFreq = std::max(20.0, std::min(freq, sr * 0.46));
    const double w0 = 2.0 * kPi * safeFreq / sr;
    const double cosW0 = std::cos(w0);
    const double alpha = std::sin(w0) / (2.0 * kButterworthQ);
    const double invA0 = 1.0 / (1.0 + alpha);

    out.b0 = static_cast<float>(((1.0 - cosW0) * 0.5) * invA0);
    out.b1 = static_cast<float>((1.0 - cosW0) * invA0);
    out.b2 = out.b0;
    out.a1 = static_cast<float>((-2.0 * cosW0) * invA0);
    out.a2 = static_cast<float>((1.0 - alpha) * invA0);
}

void PerfectEndsModule::makeButterworthHPF(double freq, double sr, BiquadCoeffs& out) noexcept {
    const double safeFreq = std::max(20.0, std::min(freq, sr * 0.46));
    const double w0 = 2.0 * kPi * safeFreq / sr;
    const double cosW0 = std::cos(w0);
    const double alpha = std::sin(w0) / (2.0 * kButterworthQ);
    const double invA0 = 1.0 / (1.0 + alpha);

    out.b0 = static_cast<float>(((1.0 + cosW0) * 0.5) * invA0);
    out.b1 = static_cast<float>(-(1.0 + cosW0) * invA0);
    out.b2 = out.b0;
    out.a1 = static_cast<float>((-2.0 * cosW0) * invA0);
    out.a2 = static_cast<float>((1.0 - alpha) * invA0);
}

void PerfectEndsModule::makeButterworthAPF(double freq, double sr, BiquadCoeffs& out) noexcept {
    const double safeFreq = std::max(20.0, std::min(freq, sr * 0.46));
    const double w0 = 2.0 * kPi * safeFreq / sr;
    const double cosW0 = std::cos(w0);
    const double alpha = std::sin(w0) / (2.0 * kButterworthQ);
    const double invA0 = 1.0 / (1.0 + alpha);

    out.b0 = static_cast<float>((1.0 - alpha) * invA0);
    out.b1 = static_cast<float>((-2.0 * cosW0) * invA0);
    out.b2 = static_cast<float>((1.0 + alpha) * invA0);
    out.a1 = out.b1;
    out.a2 = out.b0;
}

void PerfectEndsModule::initFftTables() noexcept {
    for (int i = 0; i < kFftSize; ++i) {
        hannWindow_[i] = 0.5f * (1.0f - static_cast<float>(std::cos((2.0 * kPi * i) / kFftSize)));
    }
    int bits = 0;
    while ((1 << bits) < kFftSize) ++bits;
    for (int i = 0; i < kFftSize; ++i) {
        uint16_t rev = 0;
        for (int b = 0; b < bits; ++b) {
            if (i & (1 << b)) rev |= static_cast<uint16_t>(1 << (bits - 1 - b));
        }
        bitRevTable_[i] = rev;
    }
    for (int i = 0; i < kFftSize / 2; ++i) {
        const double angle = -2.0 * kPi * i / kFftSize;
        twiddleCos_[i] = static_cast<float>(std::cos(angle));
        twiddleSin_[i] = static_cast<float>(std::sin(angle));
    }
}

void PerfectEndsModule::radix2Fft(
    std::array<float, kFftSize>& real,
    std::array<float, kFftSize>& imag,
    bool inverse
) const noexcept {
    for (int i = 0; i < kFftSize; ++i) {
        const int j = bitRevTable_[i];
        if (i < j) {
            std::swap(real[i], real[j]);
            std::swap(imag[i], imag[j]);
        }
    }

    const float sinSign = inverse ? -1.0f : 1.0f;

    for (int len = 2; len <= kFftSize; len <<= 1) {
        const int halfLen = len >> 1;
        const int step = kFftSize / len;

        for (int i = 0; i < kFftSize; i += len) {
            for (int k = 0; k < halfLen; ++k) {
                const int twIdx = k * step;
                const float wr = twiddleCos_[twIdx];
                const float wi = twiddleSin_[twIdx] * sinSign;

                const int idx1 = i + k;
                const int idx2 = idx1 + halfLen;

                const float tr = wr * real[idx2] - wi * imag[idx2];
                const float ti = wr * imag[idx2] + wi * real[idx2];

                real[idx2] = real[idx1] - tr;
                imag[idx2] = imag[idx1] - ti;
                real[idx1] += tr;
                imag[idx1] += ti;
            }
        }
    }

    if (inverse) {
        constexpr float invN = 1.0f / static_cast<float>(kFftSize);
        for (int i = 0; i < kFftSize; ++i) {
            real[i] *= invN;
            imag[i] *= invN;
        }
    }
}

void PerfectEndsModule::updateCrossoverCoeffs(float lowHz, float highHz) noexcept {
    const float maxSafe = static_cast<float>(sampleRateD_ * 0.45);
    const float safeLow = clampf(lowHz, 4500.0f, std::min(10000.0f, maxSafe - 500.0f));
    const float safeHigh = clampf(std::max(highHz, safeLow + 500.0f), 10000.0f, std::min(18000.0f, maxSafe));

    makeButterworthLPF(safeLow, sampleRateD_, lpLow_);
    makeButterworthHPF(safeLow, sampleRateD_, hpLow_);
    makeButterworthLPF(safeHigh, sampleRateD_, lpHigh_);
    makeButterworthHPF(safeHigh, sampleRateD_, hpHigh_);
    makeButterworthAPF(safeHigh, sampleRateD_, apHigh_);

    coeffLowHz_ = safeLow;
    coeffHighHz_ = safeHigh;
}

void PerfectEndsModule::setSampleRate(int sampleRate) {
    sampleRate_ = sampleRate;
    sampleRateD_ = std::max(8000.0, std::min(static_cast<double>(sampleRate), 384000.0));

    paramSmoothAlpha_ = calcOnePoleAlpha(0.006, sampleRateD_);
    envFastAttAlpha_  = calcOnePoleAlpha(0.00015, sampleRateD_);
    envFastRelAlpha_  = calcOnePoleAlpha(0.0060, sampleRateD_);
    envSlowAttAlpha_  = calcOnePoleAlpha(0.0060, sampleRateD_);
    envSlowRelAlpha_  = calcOnePoleAlpha(0.0450, sampleRateD_);
    dcBlockerCoeff_   = static_cast<float>(std::exp(-2.0 * kPi * 15.0 / sampleRateD_));
    telemetryDecay_   = static_cast<float>(std::exp(-1.0 / (0.110 * sampleRateD_)));

    // Filtro half-band 2x oversampled (Nyquist/2 em 2x = 0.22 * 2*sr)
    makeButterworthLPF(sampleRateD_ * 0.43, sampleRateD_ * 2.0, osHalfbandCoeffs_);

    coeffLowHz_ = -1.0f;
    coeffHighHz_ = -1.0f;
    updateCrossoverCoeffs(
        hatLowHzParam_.load(std::memory_order_relaxed),
        hatHighHzParam_.load(std::memory_order_relaxed)
    );
    reset();
}

void PerfectEndsModule::reset() {
    for (auto& s : chState_) {
        s = ChannelFilterState{};
    }
    for (int ch = 0; ch < 2; ++ch) {
        fftInRing_[ch].fill(0.0f);
        fftOutRing_[ch].fill(0.0f);
        bypassDelayRing_[ch].fill(0.0f);
        dryHatDelayRing_[ch].fill(0.0f);
    }
    fftWorkReal_.fill(0.0f);
    fftWorkImag_.fill(0.0f);
    fftMagScratch_.fill(0.0f);
    fftWritePos_ = 0;
    fftHopCounter_ = 0;
    lastSpectralGainReduction_ = 0.0f;

    tsFastEnv_ = kEnvFloor;
    tsSlowEnv_ = kEnvFloor;

    smoothedLowHz_ = hatLowHzParam_.load(std::memory_order_relaxed);
    smoothedHighHz_ = hatHighHzParam_.load(std::memory_order_relaxed);
    smoothedSoftness_ = softnessParam_.load(std::memory_order_relaxed);
    smoothedWidth_ = stereoWidthParam_.load(std::memory_order_relaxed);
    smoothedMix_ = mixParam_.load(std::memory_order_relaxed);

    uiHatHold_ = 0.0f;
    uiAttenDbHold_ = 0.0f;
    uiWidthHold_ = 0.0f;

    visHatEnergy_.store(0.0f, std::memory_order_relaxed);
    visAttenuationDb_.store(0.0f, std::memory_order_relaxed);
    visWidthActivity_.store(0.0f, std::memory_order_relaxed);
}

void PerfectEndsModule::setBypass(bool bypass) {
    bypass_ = bypass;
    bypassParam_.store(bypass, std::memory_order_relaxed);
}

void PerfectEndsModule::setParams(
    int mode,
    float hatLowHz,
    float hatHighHz,
    float softness,
    float stereoWidth,
    float mix
) noexcept {
    const int32_t clampedMode = (mode < 0) ? 0 : ((mode > 2) ? 2 : mode);
    const float safeLow = std::isfinite(hatLowHz) ? clampf(hatLowHz, 4500.0f, 10000.0f) : 6000.0f;
    float safeHigh = std::isfinite(hatHighHz) ? clampf(hatHighHz, 10000.0f, 18000.0f) : 14000.0f;
    if (safeHigh < safeLow + 500.0f) {
        safeHigh = clampf(safeLow + 500.0f, 10000.0f, 18000.0f);
    }

    modeParam_.store(clampedMode, std::memory_order_relaxed);
    hatLowHzParam_.store(safeLow, std::memory_order_relaxed);
    hatHighHzParam_.store(safeHigh, std::memory_order_relaxed);
    softnessParam_.store(std::isfinite(softness) ? clampf(softness, 0.0f, 1.0f) : 0.45f, std::memory_order_relaxed);
    stereoWidthParam_.store(std::isfinite(stereoWidth) ? clampf(stereoWidth, 0.0f, 2.0f) : 1.25f, std::memory_order_relaxed);
    mixParam_.store(std::isfinite(mix) ? clampf(mix, 0.0f, 1.0f) : 1.0f, std::memory_order_relaxed);
}

void PerfectEndsModule::getTelemetry(
    float& outHatEnergy,
    float& outAttenuationDb,
    float& outWidthActivity
) const noexcept {
    outHatEnergy = visHatEnergy_.load(std::memory_order_relaxed);
    outAttenuationDb = visAttenuationDb_.load(std::memory_order_relaxed);
    outWidthActivity = visWidthActivity_.load(std::memory_order_relaxed);
}

void PerfectEndsModule::processSpectralDeRingHop(float softness, float lowHz, float highHz) noexcept {
    const double binHz = sampleRateD_ / static_cast<double>(kFftSize);
    const int minBin = std::max(2, static_cast<int>(std::floor(lowHz / binHz)));
    const int maxBin = std::min(kNumBins - 3, static_cast<int>(std::ceil(highHz / binHz)));
    const float ringThreshold = 2.35f - softness * 1.15f; // quanto maior softness, mais sensível a picos estreitos

    float hopMaxAtten = 0.0f;

    for (int ch = 0; ch < 2; ++ch) {
        // Lê janela circular dos últimos kFftSize samples do hatBand
        for (int i = 0; i < kFftSize; ++i) {
            const int idx = (fftWritePos_ + i) & (kFftSize - 1);
            fftWorkReal_[i] = fftInRing_[ch][idx] * hannWindow_[i];
            fftWorkImag_[i] = 0.0f;
        }

        radix2Fft(fftWorkReal_, fftWorkImag_, false);

        for (int k = 0; k < kNumBins; ++k) {
            const float re = fftWorkReal_[k];
            const float im = fftWorkImag_[k];
            fftMagScratch_[k] = std::sqrt(re * re + im * im);
        }

        // Atenua APENAS picos estreitos de ressonância dentro da faixa [hat_low_hz .. hat_high_hz]
        if (softness > 0.001f && maxBin >= minBin) {
            for (int k = minBin; k <= maxBin; ++k) {
                float neighborSum = 0.0f;
                int neighborCount = 0;
                for (int d = -4; d <= 4; ++d) {
                    if (std::abs(d) <= 1) continue; // ignora o próprio bin e adjacentes imediatos
                    const int nk = k + d;
                    if (nk >= 1 && nk < kNumBins) {
                        neighborSum += fftMagScratch_[nk];
                        ++neighborCount;
                    }
                }
                const float neighborAvg = (neighborCount > 0) ? (neighborSum / static_cast<float>(neighborCount)) : fftMagScratch_[k];
                const float prominence = fftMagScratch_[k] / (neighborAvg + 1e-6f);

                if (prominence > ringThreshold) {
                    const float excess = prominence - ringThreshold;
                    const float gain = std::max(0.18f, 1.0f / (1.0f + softness * 2.3f * excess));
                    fftWorkReal_[k] *= gain;
                    fftWorkImag_[k] *= gain;
                    if (k > 0 && k < kFftSize / 2) {
                        const int conjIdx = kFftSize - k;
                        fftWorkReal_[conjIdx] *= gain;
                        fftWorkImag_[conjIdx] *= gain;
                    }
                    const float atten = 1.0f - gain;
                    if (atten > hopMaxAtten) hopMaxAtten = atten;
                }
            }
        }

        radix2Fft(fftWorkReal_, fftWorkImag_, true);

        // Síntese Overlap-Add com normalização exata COLA 75% (2/3)
        constexpr float kColaNorm = 2.0f / 3.0f;
        for (int i = 0; i < kFftSize; ++i) {
            const int outIdx = (fftWritePos_ + i) & (kFftSize - 1);
            fftOutRing_[ch][outIdx] += fftWorkReal_[i] * hannWindow_[i] * kColaNorm;
        }
    }

    lastSpectralGainReduction_ = hopMaxAtten;
}

void PerfectEndsModule::process(float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0) return;

    const bool isBypassed = bypass_ || bypassParam_.load(std::memory_order_relaxed);
    if (isBypassed) {
        for (int i = 0; i < numFrames * 2; ++i) {
            buffer[i] = sanitizeSample(buffer[i]);
        }
        const float blockDecay = clampf(1.0f - static_cast<float>(numFrames) * (1.0f - telemetryDecay_), 0.65f, 0.995f);
        uiHatHold_ = flushDenormal(uiHatHold_ * blockDecay);
        uiAttenDbHold_ = flushDenormal(uiAttenDbHold_ * blockDecay);
        uiWidthHold_ = flushDenormal(uiWidthHold_ * blockDecay);
        visHatEnergy_.store(uiHatHold_, std::memory_order_relaxed);
        visAttenuationDb_.store(uiAttenDbHold_, std::memory_order_relaxed);
        visWidthActivity_.store(uiWidthHold_, std::memory_order_relaxed);
        return;
    }

    ScopedDenormalGuard denormalGuard;

    const int32_t targetMode = modeParam_.load(std::memory_order_relaxed);
    const float targetLowHz = hatLowHzParam_.load(std::memory_order_relaxed);
    const float targetHighHz = hatHighHzParam_.load(std::memory_order_relaxed);
    const float targetSoftness = softnessParam_.load(std::memory_order_relaxed);
    const float targetWidth = stereoWidthParam_.load(std::memory_order_relaxed);
    const float targetMix = mixParam_.load(std::memory_order_relaxed);

    if (targetMode != activeMode_) {
        // Ao alternar de/para FFT, zera acumuladores OLA para transição limpa sem resíduo
        for (int ch = 0; ch < 2; ++ch) {
            fftInRing_[ch].fill(0.0f);
            fftOutRing_[ch].fill(0.0f);
            bypassDelayRing_[ch].fill(0.0f);
            dryHatDelayRing_[ch].fill(0.0f);
        }
        fftWritePos_ = 0;
        fftHopCounter_ = 0;
        lastSpectralGainReduction_ = 0.0f;
        activeMode_ = targetMode;
    }

    float blockHatPeak = 0.0f;
    float blockAttenPeak = 0.0f;
    float blockWidthPeak = 0.0f;

    for (int n = 0; n < numFrames; ++n) {
        smoothedLowHz_    += paramSmoothAlpha_ * (targetLowHz - smoothedLowHz_);
        smoothedHighHz_   += paramSmoothAlpha_ * (targetHighHz - smoothedHighHz_);
        smoothedSoftness_ += paramSmoothAlpha_ * (targetSoftness - smoothedSoftness_);
        smoothedWidth_    += paramSmoothAlpha_ * (targetWidth - smoothedWidth_);
        smoothedMix_      += paramSmoothAlpha_ * (targetMix - smoothedMix_);

        // Atualiza coeficientes do crossover suavemente a cada 32 samples se houve movimento > 2 Hz
        if ((++coeffUpdateCounter_ & 31) == 0) {
            if (std::abs(smoothedLowHz_ - coeffLowHz_) > 2.0f || std::abs(smoothedHighHz_ - coeffHighHz_) > 2.0f) {
                updateCrossoverCoeffs(smoothedLowHz_, smoothedHighHz_);
            }
        }

        float bypassBand[2] = {0.0f, 0.0f};
        float hatBand[2] = {0.0f, 0.0f};

        // 1. ISOLAMENTO ESTRITO DA BANDA DO HI-HAT (LR4 alinhado em fase)
        for (int ch = 0; ch < 2; ++ch) {
            const float x = sanitizeSample(buffer[n * 2 + ch]);
            ChannelFilterState& cs = chState_[ch];

            float lowBand = processBiquad(x, lpLow_, cs.lpLow[0]);
            lowBand       = processBiquad(lowBand, lpLow_, cs.lpLow[1]);
            lowBand       = processBiquad(lowBand, apHigh_, cs.apHigh); // compensação de fase do split superior

            float aboveLow = processBiquad(x, hpLow_, cs.hpLow[0]);
            aboveLow       = processBiquad(aboveLow, hpLow_, cs.hpLow[1]);

            float hat = processBiquad(aboveLow, lpHigh_, cs.lpHigh[0]);
            hat       = processBiquad(hat, lpHigh_, cs.lpHigh[1]);

            float superHigh = processBiquad(aboveLow, hpHigh_, cs.hpHigh[0]);
            superHigh       = processBiquad(superHigh, hpHigh_, cs.hpHigh[1]);

            bypassBand[ch] = lowBand + superHigh;
            hatBand[ch] = hat;

            const float hatMag = std::abs(hat);
            if (hatMag > blockHatPeak) blockHatPeak = hatMag;
        }

        // 2. PROCESSAMENTO EXCLUSIVO NA BANDA DO HI-HAT
        float procHat[2] = {hatBand[0], hatBand[1]};
        float dryHat[2] = {hatBand[0], hatBand[1]};
        float outBypass[2] = {bypassBand[0], bypassBand[1]};

        if (activeMode_ == static_cast<int32_t>(PerfectEndsMode::SPECTRAL_DE_RING)) {
            // Delay exatamente compensado (kFftSize samples) para alinhamento perfeito Bypass + Hat
            for (int ch = 0; ch < 2; ++ch) {
                fftInRing_[ch][fftWritePos_] = hatBand[ch];
                dryHat[ch] = dryHatDelayRing_[ch][fftWritePos_];
                dryHatDelayRing_[ch][fftWritePos_] = hatBand[ch];

                outBypass[ch] = bypassDelayRing_[ch][fftWritePos_];
                bypassDelayRing_[ch][fftWritePos_] = bypassBand[ch];

                procHat[ch] = fftOutRing_[ch][fftWritePos_];
                fftOutRing_[ch][fftWritePos_] = 0.0f;
            }

            fftWritePos_ = (fftWritePos_ + 1) & (kFftSize - 1);
            if (++fftHopCounter_ >= kHopSize) {
                fftHopCounter_ = 0;
                processSpectralDeRingHop(smoothedSoftness_, coeffLowHz_, coeffHighHz_);
            }
            if (lastSpectralGainReduction_ > blockAttenPeak) {
                blockAttenPeak = lastSpectralGainReduction_;
            }
        } else if (activeMode_ == static_cast<int32_t>(PerfectEndsMode::TAPE_VELVET)) {
            // Saturação assimétrica tanh com 2x oversampling + HF velvet damping suave apenas na banda do hi-hat
            const float drive = 1.0f + smoothedSoftness_ * 3.4f;
            const float gainComp = 1.0f / std::max(fastTanh(drive), 0.1f);
            const float dampAlpha = clampf(0.18f + smoothedSoftness_ * 0.42f, 0.1f, 0.7f);

            for (int ch = 0; ch < 2; ++ch) {
                ChannelFilterState& cs = chState_[ch];
                const float inSample = hatBand[ch];

                // DC-block leve antes da saturação assimétrica
                const float clean = inSample - cs.preDcIn + dcBlockerCoeff_ * cs.preDcOut;
                cs.preDcIn = inSample;
                cs.preDcOut = flushDenormal(clean);

                // Upsampling 2x (interpolação linear + half-band Butterworth LP)
                const float midPt = 0.5f * (cs.osPrevSample + clean);
                cs.osPrevSample = clean;

                float up0 = processBiquad(midPt * 2.0f, osHalfbandCoeffs_, cs.osUpLp[0]);
                up0       = processBiquad(up0, osHalfbandCoeffs_, cs.osUpLp[1]);
                float up1 = processBiquad(clean * 2.0f, osHalfbandCoeffs_, cs.osUpLp[0]);
                up1       = processBiquad(up1, osHalfbandCoeffs_, cs.osUpLp[1]);

                auto saturateSample = [drive, gainComp, s = smoothedSoftness_](float v) -> float {
                    if (s <= 0.001f) return v;
                    const float d = v * drive;
                    const float asym = d + (0.14f * s) * (d * d / (1.0f + d * d));
                    const float sat = fastTanh(asym) * gainComp;
                    return v + s * (sat - v);
                };

                const float s0 = saturateSample(up0);
                const float s1 = saturateSample(up1);

                // Downsampling 2x com anti-aliasing LP
                float d0 = processBiquad(s0, osHalfbandCoeffs_, cs.osDownLp[0]);
                d0       = processBiquad(d0, osHalfbandCoeffs_, cs.osDownLp[1]);
                float d1 = processBiquad(s1, osHalfbandCoeffs_, cs.osDownLp[0]);
                d1       = processBiquad(d1, osHalfbandCoeffs_, cs.osDownLp[1]);

                // Velvet HF damping suave na banda do hi-hat
                cs.velvetHfZ = flushDenormal(cs.velvetHfZ + (1.0f - dampAlpha) * (d1 - cs.velvetHfZ));
                const float damped = d1 + (smoothedSoftness_ * 0.45f) * (cs.velvetHfZ - d1);

                const float absIn = std::abs(clean);
                const float absOut = std::abs(damped);
                if (absIn > 0.015f && absOut < absIn) {
                    const float atten = clampf(1.0f - (absOut / absIn), 0.0f, 1.0f);
                    if (atten > blockAttenPeak) blockAttenPeak = atten;
                }
                procHat[ch] = damped;
            }
        } else {
            // TRANSIENT_SMOOTH: detector rápido de envelope (ataque curto, release curto) preservando o wash
            const float peakHat = std::max(std::abs(hatBand[0]), std::abs(hatBand[1]));
            const float magFloor = std::max(peakHat, kEnvFloor);

            tsFastEnv_ += ((magFloor > tsFastEnv_) ? envFastAttAlpha_ : envFastRelAlpha_) * (magFloor - tsFastEnv_);
            tsSlowEnv_ += ((magFloor > tsSlowEnv_) ? envSlowAttAlpha_ : envSlowRelAlpha_) * (magFloor - tsSlowEnv_);
            tsFastEnv_ = flushDenormal(std::max(tsFastEnv_, kEnvFloor));
            tsSlowEnv_ = flushDenormal(std::max(tsSlowEnv_, kEnvFloor));

            const float diff = tsFastEnv_ - tsSlowEnv_;
            const float needleRatio = (diff > 0.0f) ? clampf(diff / (tsFastEnv_ + kEnvFloor), 0.0f, 1.0f) : 0.0f;
            const float smoothGain = clampf(1.0f - needleRatio * smoothedSoftness_ * 0.88f, 0.22f, 1.0f);

            procHat[0] = hatBand[0] * smoothGain;
            procHat[1] = hatBand[1] * smoothGain;

            const float atten = 1.0f - smoothGain;
            if (atten > blockAttenPeak) blockAttenPeak = atten;
        }

        // 3. ABERTURA ESTÉREO MID/SIDE RESTRITA EXCLUSIVAMENTE À BANDA DO HI-HAT
        const float hatMid = 0.5f * (procHat[0] + procHat[1]);
        const float hatSide = 0.5f * (procHat[0] - procHat[1]) * smoothedWidth_;
        const float wideHatL = hatMid + hatSide;
        const float wideHatR = hatMid - hatSide;

        const float sideActivity = std::abs(hatSide);
        if (sideActivity > blockWidthPeak) blockWidthPeak = sideActivity;

        // 4. RECOMBINAÇÃO EXATA: Output = Bypass_Band + Processed_Hat_Band (com mix)
        const float dryOutL = outBypass[0] + dryHat[0];
        const float dryOutR = outBypass[1] + dryHat[1];
        const float wetOutL = outBypass[0] + wideHatL;
        const float wetOutR = outBypass[1] + wideHatR;

        buffer[n * 2]     = sanitizeSample(dryOutL + smoothedMix_ * (wetOutL - dryOutL));
        buffer[n * 2 + 1] = sanitizeSample(dryOutR + smoothedMix_ * (wetOutR - dryOutR));
    }

    // Telemetria lock-free com decaimento suave
    const float blockFactor = clampf(1.0f - static_cast<float>(numFrames) * (1.0f - telemetryDecay_), 0.65f, 0.995f);
    const float hatNorm = clampf(blockHatPeak * 3.2f, 0.0f, 1.0f);
    const float attenDb = clampf(blockAttenPeak * 12.0f, 0.0f, 12.0f);
    const float widthNorm = clampf(blockWidthPeak * 3.5f, 0.0f, 1.0f);

    uiHatHold_     = flushDenormal(std::max(hatNorm, uiHatHold_ * blockFactor));
    uiAttenDbHold_ = flushDenormal(std::max(attenDb, uiAttenDbHold_ * blockFactor));
    uiWidthHold_   = flushDenormal(std::max(widthNorm, uiWidthHold_ * blockFactor));

    visHatEnergy_.store(uiHatHold_, std::memory_order_relaxed);
    visAttenuationDb_.store(uiAttenDbHold_, std::memory_order_relaxed);
    visWidthActivity_.store(uiWidthHold_, std::memory_order_relaxed);
}

} // namespace perfectends
