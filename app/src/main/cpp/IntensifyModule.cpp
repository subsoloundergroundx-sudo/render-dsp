#include "IntensifyModule.h"

#include <algorithm>
#include <cmath>

#if defined(__ARM_NEON) || defined(__aarch64__)
#include <arm_neon.h>
#endif

#if defined(__SSE__) || defined(__SSE2__) || defined(_M_IX86) || defined(_M_X64)
#include <xmmintrin.h>
#if defined(__SSE2__) || defined(_M_X64) || (defined(_M_IX86_FP) && _M_IX86_FP >= 2)
#include <emmintrin.h>
#endif
#endif

namespace intensify {

namespace {

constexpr float kPi = 3.14159265358979323846f;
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

} // namespace

IntensifyEngine_RT::IntensifyEngine_RT() noexcept {
    prepare(48000.0f);
}

inline float IntensifyEngine_RT::clampf(float v, float lo, float hi) noexcept {
    return (v < lo) ? lo : ((v > hi) ? hi : v);
}

inline float IntensifyEngine_RT::flushDenormal(float v) noexcept {
    return (std::abs(v) < kEpsilon) ? 0.0f : v;
}

inline float IntensifyEngine_RT::lerpf(float a, float b, float t) noexcept {
    return a + t * (b - a);
}

inline float IntensifyEngine_RT::fastTanh(float x) noexcept {
    if (x >= 3.0f) return 1.0f;
    if (x <= -3.0f) return -1.0f;
    const float x2 = x * x;
    return x * (27.0f + x2) / (27.0f + 9.0f * x2);
}

#if defined(__ARM_NEON) || defined(__aarch64__)
namespace simd_neon {

static inline float32x2_t fma2(float32x2_t acc, float32x2_t a, float32x2_t b) noexcept {
#if defined(__aarch64__)
    return vfma_f32(acc, a, b);
#else
    return vmla_f32(acc, a, b);
#endif
}

static inline float32x2_t div2(float32x2_t num, float32x2_t den) noexcept {
#if defined(__aarch64__)
    return vdiv_f32(num, den);
#else
    float32x2_t rec = vrecpe_f32(den);
    rec = vmul_f32(rec, vrecps_f32(den, rec));
    rec = vmul_f32(rec, vrecps_f32(den, rec));
    return vmul_f32(num, rec);
#endif
}

static inline float hmax2(float32x2_t v) noexcept {
#if defined(__aarch64__)
    return vmaxv_f32(v);
#else
    float32x2_t m = vpmax_f32(v, v);
    return vget_lane_f32(m, 0);
#endif
}

static inline float32x2_t fastTanh2(float32x2_t x) noexcept {
    const float32x2_t three = vdup_n_f32(3.0f);
    const float32x2_t negThree = vdup_n_f32(-3.0f);
    const float32x2_t xc = vmin_f32(vmax_f32(x, negThree), three);
    const float32x2_t x2 = vmul_f32(xc, xc);
    const float32x2_t c27 = vdup_n_f32(27.0f);
    const float32x2_t c9 = vdup_n_f32(9.0f);
    const float32x2_t num = vmul_f32(xc, vadd_f32(c27, x2));
    const float32x2_t den = fma2(c27, c9, x2);
    return div2(num, den);
}

} // namespace simd_neon
#elif defined(__SSE2__) || defined(_M_X64) || (defined(_M_IX86_FP) && _M_IX86_FP >= 2)
namespace simd_sse {

static inline __m128 loadPair(const float* p) noexcept {
    return _mm_loadl_pi(_mm_setzero_ps(), reinterpret_cast<const __m64*>(p));
}

static inline void storePair(float* p, __m128 v) noexcept {
    _mm_storel_pi(reinterpret_cast<__m64*>(p), v);
}

static inline __m128 abs2(__m128 v) noexcept {
    const __m128 signMask = _mm_set1_ps(-0.0f);
    return _mm_andnot_ps(signMask, v);
}

static inline float hmax2(__m128 v) noexcept {
    const __m128 swapped = _mm_shuffle_ps(v, v, _MM_SHUFFLE(1, 1, 0, 1));
    return _mm_cvtss_f32(_mm_max_ss(v, swapped));
}

static inline __m128 fastTanh2(__m128 x) noexcept {
    const __m128 xc = _mm_min_ps(_mm_max_ps(x, _mm_set1_ps(-3.0f)), _mm_set1_ps(3.0f));
    const __m128 x2 = _mm_mul_ps(xc, xc);
    const __m128 c27 = _mm_set1_ps(27.0f);
    const __m128 num = _mm_mul_ps(xc, _mm_add_ps(c27, x2));
    const __m128 den = _mm_add_ps(c27, _mm_mul_ps(_mm_set1_ps(9.0f), x2));
    return _mm_div_ps(num, den);
}

} // namespace simd_sse
#endif

inline float IntensifyEngine_RT::lookupDensityCurve(float x) const noexcept {
    const float clamped = clampf(x, 0.0f, 1.0f);
    const float scaled = clamped * static_cast<float>(kCurveLutSize - 1);
    const int idx = static_cast<int>(scaled);
    if (idx >= kCurveLutSize - 1) {
        return densityLut_[kCurveLutSize - 1];
    }
    const float frac = scaled - static_cast<float>(idx);
    return lerpf(densityLut_[idx], densityLut_[idx + 1], frac);
}

inline IntensifyEngine_RT::FrameConstants IntensifyEngine_RT::buildFrameConstants(int satMode) const noexcept {
    FrameConstants fc;
    const float loW = (smoothedBias_ < 0.0f)
        ? (1.0f + (-smoothedBias_) * 0.40f)
        : (1.0f - smoothedBias_ * 0.12f);
    const float hiW = (smoothedBias_ > 0.0f)
        ? (1.0f + smoothedBias_ * 0.40f)
        : (1.0f - (-smoothedBias_) * 0.12f);

    const float densityCurve = lookupDensityCurve(smoothedIntensity_);
    const float satDrive = clampf(smoothedDrive_ * 0.85f + densityCurve * 0.25f, 0.0f, 1.0f);

    fc.loGain = loW - 1.0f;
    fc.hiGain = hiW - 1.0f;
    fc.detailScale = densityCurve * smoothedDetailMix_ * 0.85f;
    fc.bodyScale = densityCurve * 0.25f;
    fc.dynGuardScale = smoothedDynPreserve_ * 1.2f;
    fc.makeup = 1.0f + densityCurve * 0.12f;
    fc.satAmt = satDrive;
    fc.satActive = (satDrive > 0.0001f);

    if (fc.satActive) {
        if (satMode == 0) {
            fc.satG = 1.0f + satDrive * 2.2f;
            fc.satInvNorm = 1.0f / std::max(fastTanh(fc.satG), 1e-5f);
        } else if (satMode == 1) {
            fc.satG = 1.0f + satDrive * 2.6f;
        } else {
            fc.satG = 1.0f + satDrive * 1.8f;
            fc.satCrispTerm = 0.18f * satDrive;
            fc.satInvNorm = 1.0f / std::max(fastTanh(fc.satG), 1e-5f);
        }
    }

    fc.meterLoScale = loW * 1.6f;
    fc.meterHiScale = hiW * 2.2f;
    fc.meterSatBias = satDrive * 0.25f;
    fc.ceilingLin = smoothedCeilingLin_;
    return fc;
}

float IntensifyEngine_RT::calcAlpha(float timeMsOrHz, bool isHz, float sr) noexcept {
    if (isHz) {
        const float hz = clampf(timeMsOrHz, 10.0f, 0.45f * sr);
        return 1.0f - std::exp(-2.0f * kPi * hz / sr);
    }
    const float tauSec = std::max(timeMsOrHz * 0.001f, 0.0005f);
    return 1.0f - std::exp(-1.0f / (tauSec * sr));
}

void IntensifyEngine_RT::prepare(float sampleRate) noexcept {
    sampleRate_ = clampf(sampleRate, 8000.0f, 384000.0f);

    alphaLoBias_      = calcAlpha(200.0f,  true,  sampleRate_);
    alphaHiBias_      = calcAlpha(2600.0f, true,  sampleRate_);
    alphaBody_        = calcAlpha(380.0f,  true,  sampleRate_);
    alphaTrans_       = calcAlpha(1800.0f, true,  sampleRate_);
    alphaEnvFast_     = calcAlpha(4.0f,    false, sampleRate_);
    alphaEnvSlow_     = calcAlpha(140.0f,  false, sampleRate_);
    alphaLimRel_      = calcAlpha(70.0f,   false, sampleRate_);
    alphaParamSmooth_ = calcAlpha(6.0f,    false, sampleRate_);
    telemetryDecay_   = std::exp(-1.0f / (0.110f * sampleRate_));

    for (int i = 0; i < kCurveLutSize; ++i) {
        const float t = static_cast<float>(i) / static_cast<float>(kCurveLutSize - 1);
        densityLut_[i] = std::pow(t, 1.15f);
    }

    resetStates();
}

void IntensifyEngine_RT::resetStates() noexcept {
    stereoState_ = StereoStateSOA{};
    smoothedIntensity_   = intensityParam_.load(std::memory_order_relaxed);
    smoothedBias_        = biasParam_.load(std::memory_order_relaxed);
    smoothedDetailMix_   = detailMixParam_.load(std::memory_order_relaxed);
    smoothedDrive_       = driveParam_.load(std::memory_order_relaxed);
    smoothedDynPreserve_ = dynPreserveParam_.load(std::memory_order_relaxed);
    smoothedCeilingLin_  = ceilingLinParam_.load(std::memory_order_relaxed);

    uiDensityHold_ = 0.0f;
    uiLowHold_ = 0.0f;
    uiHighHold_ = 0.0f;
    uiLimGrHold_ = 0.0f;

    visDensityActivity_.store(0.0f, std::memory_order_relaxed);
    visLowEnergy_.store(0.0f, std::memory_order_relaxed);
    visHighEnergy_.store(0.0f, std::memory_order_relaxed);
    visLimiterGrDb_.store(0.0f, std::memory_order_relaxed);
}

void IntensifyEngine_RT::setParams(
    float inIntensity,
    float inBias,
    float inDetailMix,
    float inDrive,
    int inSatMode,
    float inDynPreserve,
    float inCeilingDb
) noexcept {
    intensityParam_.store(clampf(inIntensity, 0.0f, 1.0f), std::memory_order_relaxed);
    biasParam_.store(clampf(inBias, -1.0f, 1.0f), std::memory_order_relaxed);
    detailMixParam_.store(clampf(inDetailMix, 0.0f, 1.0f), std::memory_order_relaxed);
    driveParam_.store(clampf(inDrive, 0.0f, 1.0f), std::memory_order_relaxed);
    satModeParam_.store(std::clamp(inSatMode, 0, 2), std::memory_order_relaxed);
    dynPreserveParam_.store(clampf(inDynPreserve, 0.0f, 1.0f), std::memory_order_relaxed);

    const float clampedCeilingDb = clampf(inCeilingDb, -6.0f, -0.1f);
    const float ceilingLin = std::pow(10.0f, clampedCeilingDb * 0.05f);
    ceilingLinParam_.store(ceilingLin, std::memory_order_relaxed);
}

void IntensifyEngine_RT::setParams(
    float inIntensity,
    float inBias,
    float inDetailMix,
    float inDrive,
    float inCeilingDb
) noexcept {
    setParams(
        inIntensity,
        inBias,
        inDetailMix,
        inDrive,
        satModeParam_.load(std::memory_order_relaxed),
        dynPreserveParam_.load(std::memory_order_relaxed),
        inCeilingDb
    );
}

void IntensifyEngine_RT::setBypass(bool bypassed) noexcept {
    bypassParam_.store(bypassed, std::memory_order_relaxed);
}

void IntensifyEngine_RT::getTelemetry(
    float& outDensityActivity,
    float& outLowEnergy,
    float& outHighEnergy,
    float& outLimiterGrDb
) const noexcept {
    outDensityActivity = visDensityActivity_.load(std::memory_order_relaxed);
    outLowEnergy       = visLowEnergy_.load(std::memory_order_relaxed);
    outHighEnergy      = visHighEnergy_.load(std::memory_order_relaxed);
    outLimiterGrDb     = visLimiterGrDb_.load(std::memory_order_relaxed);
}

template <int Mode, bool SatActive>
inline void IntensifyEngine_RT::process_sample(
    float* lrFrame,
    const FrameConstants& fc,
    float& blockLowPeak,
    float& blockHighPeak,
    float& blockDensityPeak,
    float& blockMinLimGain
) noexcept {
#if defined(__ARM_NEON) || defined(__aarch64__)
    using namespace simd_neon;

    const float32x2_t x = vld1_f32(lrFrame);

    float32x2_t zLo = vld1_f32(stereoState_.zLo);
    float32x2_t zHi = vld1_f32(stereoState_.zHi);
    zLo = fma2(zLo, vdup_n_f32(alphaLoBias_), vsub_f32(x, zLo));
    zHi = fma2(zHi, vdup_n_f32(alphaHiBias_), vsub_f32(x, zHi));
    vst1_f32(stereoState_.zLo, zLo);
    vst1_f32(stereoState_.zHi, zHi);

    const float32x2_t hiBp = vsub_f32(x, zHi);
    const float32x2_t biased = fma2(fma2(x, zLo, vdup_n_f32(fc.loGain)), hiBp, vdup_n_f32(fc.hiGain));

    float32x2_t zBody = vld1_f32(stereoState_.zBody);
    zBody = fma2(zBody, vdup_n_f32(alphaBody_), vsub_f32(biased, zBody));
    vst1_f32(stereoState_.zBody, zBody);

    const float32x2_t detail = vsub_f32(biased, zBody);
    float32x2_t zTransLp = vld1_f32(stereoState_.zTransLp);
    zTransLp = fma2(zTransLp, vdup_n_f32(alphaTrans_), vsub_f32(detail, zTransLp));
    vst1_f32(stereoState_.zTransLp, zTransLp);

    const float32x2_t envFloor = vdup_n_f32(kEnvFloor);
    const float32x2_t absD = vmax_f32(vabs_f32(detail), envFloor);
    float32x2_t zEnvFast = vld1_f32(stereoState_.zEnvFast);
    float32x2_t zEnvSlow = vld1_f32(stereoState_.zEnvSlow);
    zEnvFast = fma2(zEnvFast, vdup_n_f32(alphaEnvFast_), vsub_f32(absD, zEnvFast));
    zEnvSlow = fma2(zEnvSlow, vdup_n_f32(alphaEnvSlow_), vsub_f32(absD, zEnvSlow));
    vst1_f32(stereoState_.zEnvFast, zEnvFast);
    vst1_f32(stereoState_.zEnvSlow, zEnvSlow);

    const float32x2_t one = vdup_n_f32(1.0f);
    const float32x2_t zero = vdup_n_f32(0.0f);
    const float32x2_t transientRatio = div2(zEnvFast, vmax_f32(zEnvSlow, envFloor));
    const float32x2_t transientExcess = vmax_f32(vsub_f32(transientRatio, one), zero);
    const float32x2_t transientGuard = div2(one, fma2(one, transientExcess, vdup_n_f32(fc.dynGuardScale)));

    const float32x2_t detailBoost = fma2(one, vdup_n_f32(fc.detailScale), transientGuard);
    const float32x2_t bodyBoost = fma2(one, vdup_n_f32(fc.bodyScale), transientGuard);
    const float32x2_t preSat = fma2(vmul_f32(zBody, bodyBoost), detail, detailBoost);

    float32x2_t satOut = preSat;
    if constexpr (SatActive) {
        if constexpr (Mode == 0) {
            const float32x2_t y = vmul_f32(fastTanh2(vmul_f32(preSat, vdup_n_f32(fc.satG))), vdup_n_f32(fc.satInvNorm));
            satOut = fma2(preSat, vdup_n_f32(0.85f), vsub_f32(y, preSat));
        } else if constexpr (Mode == 1) {
            const float32x2_t denom = fma2(one, vabs_f32(vmul_f32(preSat, vdup_n_f32(fc.satG))), vdup_n_f32(0.65f));
            const float32x2_t soft = div2(preSat, denom);
            satOut = fma2(preSat, vdup_n_f32(0.80f), vsub_f32(soft, preSat));
        } else {
            const float32x2_t harm = fma2(preSat, vmul_f32(preSat, vabs_f32(preSat)), vdup_n_f32(fc.satCrispTerm));
            satOut = vmul_f32(fastTanh2(vmul_f32(harm, vdup_n_f32(fc.satG))), vdup_n_f32(fc.satInvNorm));
        }
    }

    const float32x2_t outLR = vmul_f32(satOut, vdup_n_f32(fc.makeup));
    const float stereoPeakAbs = hmax2(vabs_f32(outLR));

    const float targetGain = (stereoPeakAbs > fc.ceilingLin && stereoPeakAbs > 1e-6f)
        ? (fc.ceilingLin / stereoPeakAbs)
        : 1.0f;

    float limGain = stereoState_.zLimGain;
    if (targetGain < limGain) {
        limGain = targetGain;
    } else {
        limGain += alphaLimRel_ * (targetGain - limGain);
    }
    stereoState_.zLimGain = limGain;
    if (limGain < blockMinLimGain) {
        blockMinLimGain = limGain;
    }

    const float32x2_t ceilVec = vdup_n_f32(fc.ceilingLin);
    const float32x2_t negCeilVec = vdup_n_f32(-fc.ceilingLin);
    const float32x2_t limited = vmin_f32(vmax_f32(vmul_f32(outLR, vdup_n_f32(limGain)), negCeilVec), ceilVec);
    vst1_f32(lrFrame, limited);

    const float loM = hmax2(vabs_f32(vmul_f32(zLo, vdup_n_f32(fc.meterLoScale))));
    const float hiM = hmax2(vabs_f32(vmul_f32(hiBp, vdup_n_f32(fc.meterHiScale))));
    const float densM = hmax2(fma2(vdup_n_f32(fc.meterSatBias), vsub_f32(detailBoost, one), vdup_n_f32(1.15f)));
    if (loM > blockLowPeak) blockLowPeak = loM;
    if (hiM > blockHighPeak) blockHighPeak = hiM;
    if (densM > blockDensityPeak) blockDensityPeak = densM;

#elif defined(__SSE2__) || defined(_M_X64) || (defined(_M_IX86_FP) && _M_IX86_FP >= 2)
    using namespace simd_sse;

    const __m128 x = loadPair(lrFrame);

    __m128 zLo = loadPair(stereoState_.zLo);
    __m128 zHi = loadPair(stereoState_.zHi);
    zLo = _mm_add_ps(zLo, _mm_mul_ps(_mm_set1_ps(alphaLoBias_), _mm_sub_ps(x, zLo)));
    zHi = _mm_add_ps(zHi, _mm_mul_ps(_mm_set1_ps(alphaHiBias_), _mm_sub_ps(x, zHi)));
    storePair(stereoState_.zLo, zLo);
    storePair(stereoState_.zHi, zHi);

    const __m128 hiBp = _mm_sub_ps(x, zHi);
    const __m128 biased = _mm_add_ps(
        _mm_add_ps(x, _mm_mul_ps(zLo, _mm_set1_ps(fc.loGain))),
        _mm_mul_ps(hiBp, _mm_set1_ps(fc.hiGain))
    );

    __m128 zBody = loadPair(stereoState_.zBody);
    zBody = _mm_add_ps(zBody, _mm_mul_ps(_mm_set1_ps(alphaBody_), _mm_sub_ps(biased, zBody)));
    storePair(stereoState_.zBody, zBody);

    const __m128 detail = _mm_sub_ps(biased, zBody);
    __m128 zTransLp = loadPair(stereoState_.zTransLp);
    zTransLp = _mm_add_ps(zTransLp, _mm_mul_ps(_mm_set1_ps(alphaTrans_), _mm_sub_ps(detail, zTransLp)));
    storePair(stereoState_.zTransLp, zTransLp);

    const __m128 envFloor = _mm_set1_ps(kEnvFloor);
    const __m128 absD = _mm_max_ps(abs2(detail), envFloor);
    __m128 zEnvFast = loadPair(stereoState_.zEnvFast);
    __m128 zEnvSlow = loadPair(stereoState_.zEnvSlow);
    zEnvFast = _mm_add_ps(zEnvFast, _mm_mul_ps(_mm_set1_ps(alphaEnvFast_), _mm_sub_ps(absD, zEnvFast)));
    zEnvSlow = _mm_add_ps(zEnvSlow, _mm_mul_ps(_mm_set1_ps(alphaEnvSlow_), _mm_sub_ps(absD, zEnvSlow)));
    storePair(stereoState_.zEnvFast, zEnvFast);
    storePair(stereoState_.zEnvSlow, zEnvSlow);

    const __m128 one = _mm_set1_ps(1.0f);
    const __m128 zero = _mm_setzero_ps();
    const __m128 transientRatio = _mm_div_ps(zEnvFast, _mm_max_ps(zEnvSlow, envFloor));
    const __m128 transientExcess = _mm_max_ps(_mm_sub_ps(transientRatio, one), zero);
    const __m128 transientGuard = _mm_div_ps(
        one,
        _mm_add_ps(one, _mm_mul_ps(transientExcess, _mm_set1_ps(fc.dynGuardScale)))
    );

    const __m128 detailBoost = _mm_add_ps(one, _mm_mul_ps(_mm_set1_ps(fc.detailScale), transientGuard));
    const __m128 bodyBoost = _mm_add_ps(one, _mm_mul_ps(_mm_set1_ps(fc.bodyScale), transientGuard));
    const __m128 preSat = _mm_add_ps(
        _mm_mul_ps(zBody, bodyBoost),
        _mm_mul_ps(detail, detailBoost)
    );

    __m128 satOut = preSat;
    if constexpr (SatActive) {
        if constexpr (Mode == 0) {
            const __m128 y = _mm_mul_ps(fastTanh2(_mm_mul_ps(preSat, _mm_set1_ps(fc.satG))), _mm_set1_ps(fc.satInvNorm));
            satOut = _mm_add_ps(preSat, _mm_mul_ps(_mm_set1_ps(0.85f), _mm_sub_ps(y, preSat)));
        } else if constexpr (Mode == 1) {
            const __m128 denom = _mm_add_ps(one, _mm_mul_ps(abs2(_mm_mul_ps(preSat, _mm_set1_ps(fc.satG))), _mm_set1_ps(0.65f)));
            const __m128 soft = _mm_div_ps(preSat, denom);
            satOut = _mm_add_ps(preSat, _mm_mul_ps(_mm_set1_ps(0.80f), _mm_sub_ps(soft, preSat)));
        } else {
            const __m128 harm = _mm_add_ps(
                preSat,
                _mm_mul_ps(_mm_set1_ps(fc.satCrispTerm), _mm_mul_ps(preSat, abs2(preSat)))
            );
            satOut = _mm_mul_ps(fastTanh2(_mm_mul_ps(harm, _mm_set1_ps(fc.satG))), _mm_set1_ps(fc.satInvNorm));
        }
    }

    const __m128 outLR = _mm_mul_ps(satOut, _mm_set1_ps(fc.makeup));
    const float stereoPeakAbs = hmax2(abs2(outLR));

    const float targetGain = (stereoPeakAbs > fc.ceilingLin && stereoPeakAbs > 1e-6f)
        ? (fc.ceilingLin / stereoPeakAbs)
        : 1.0f;

    float limGain = stereoState_.zLimGain;
    if (targetGain < limGain) {
        limGain = targetGain;
    } else {
        limGain += alphaLimRel_ * (targetGain - limGain);
    }
    stereoState_.zLimGain = limGain;
    if (limGain < blockMinLimGain) {
        blockMinLimGain = limGain;
    }

    const __m128 ceilVec = _mm_set1_ps(fc.ceilingLin);
    const __m128 negCeilVec = _mm_set1_ps(-fc.ceilingLin);
    const __m128 limited = _mm_min_ps(_mm_max_ps(_mm_mul_ps(outLR, _mm_set1_ps(limGain)), negCeilVec), ceilVec);
    storePair(lrFrame, limited);

    const float loM = hmax2(abs2(_mm_mul_ps(zLo, _mm_set1_ps(fc.meterLoScale))));
    const float hiM = hmax2(abs2(_mm_mul_ps(hiBp, _mm_set1_ps(fc.meterHiScale))));
    const float densM = hmax2(_mm_add_ps(_mm_set1_ps(fc.meterSatBias), _mm_mul_ps(_mm_sub_ps(detailBoost, one), _mm_set1_ps(1.15f))));
    if (loM > blockLowPeak) blockLowPeak = loM;
    if (hiM > blockHighPeak) blockHighPeak = hiM;
    if (densM > blockDensityPeak) blockDensityPeak = densM;

#else
    float outLR[kMaxChannels];
    float stereoPeakAbs = 0.0f;

    for (int ch = 0; ch < kMaxChannels; ++ch) {
        const float x = lrFrame[ch];
        const float zLo = stereoState_.zLo[ch] + alphaLoBias_ * (x - stereoState_.zLo[ch]);
        const float zHi = stereoState_.zHi[ch] + alphaHiBias_ * (x - stereoState_.zHi[ch]);
        stereoState_.zLo[ch] = zLo;
        stereoState_.zHi[ch] = zHi;

        const float hiBp = x - zHi;
        const float biased = x + zLo * fc.loGain + hiBp * fc.hiGain;

        const float zBody = stereoState_.zBody[ch] + alphaBody_ * (biased - stereoState_.zBody[ch]);
        stereoState_.zBody[ch] = zBody;
        const float detail = biased - zBody;
        stereoState_.zTransLp[ch] += alphaTrans_ * (detail - stereoState_.zTransLp[ch]);

        const float absD = std::max(std::abs(detail), kEnvFloor);
        stereoState_.zEnvFast[ch] += alphaEnvFast_ * (absD - stereoState_.zEnvFast[ch]);
        stereoState_.zEnvSlow[ch] += alphaEnvSlow_ * (absD - stereoState_.zEnvSlow[ch]);

        const float transientRatio = stereoState_.zEnvFast[ch] / std::max(stereoState_.zEnvSlow[ch], kEnvFloor);
        const float transientExcess = (transientRatio > 1.0f) ? (transientRatio - 1.0f) : 0.0f;
        const float transientGuard = 1.0f / (1.0f + transientExcess * fc.dynGuardScale);

        const float detailBoost = 1.0f + fc.detailScale * transientGuard;
        const float bodyBoost = 1.0f + fc.bodyScale * transientGuard;
        const float preSat = (zBody * bodyBoost) + (detail * detailBoost);

        float satOut = preSat;
        if constexpr (SatActive) {
            if constexpr (Mode == 0) {
                const float y = fastTanh(preSat * fc.satG) * fc.satInvNorm;
                satOut = lerpf(preSat, y, 0.85f);
            } else if constexpr (Mode == 1) {
                const float soft = preSat / (1.0f + std::abs(preSat * fc.satG) * 0.65f);
                satOut = lerpf(preSat, soft, 0.80f);
            } else {
                const float harm = preSat + fc.satCrispTerm * (preSat * std::abs(preSat));
                satOut = fastTanh(harm * fc.satG) * fc.satInvNorm;
            }
        }

        const float outSample = satOut * fc.makeup;
        outLR[ch] = outSample;
        stereoPeakAbs = std::max(stereoPeakAbs, std::abs(outSample));

        blockLowPeak = std::max(blockLowPeak, std::abs(zLo * fc.meterLoScale));
        blockHighPeak = std::max(blockHighPeak, std::abs(hiBp * fc.meterHiScale));
        blockDensityPeak = std::max(blockDensityPeak, (detailBoost - 1.0f) * 1.15f + fc.meterSatBias);
    }

    const float targetGain = (stereoPeakAbs > fc.ceilingLin && stereoPeakAbs > 1e-6f)
        ? (fc.ceilingLin / stereoPeakAbs)
        : 1.0f;

    float limGain = stereoState_.zLimGain;
    if (targetGain < limGain) {
        limGain = targetGain;
    } else {
        limGain += alphaLimRel_ * (targetGain - limGain);
    }
    stereoState_.zLimGain = limGain;
    blockMinLimGain = std::min(blockMinLimGain, limGain);

    lrFrame[0] = clampf(outLR[0] * limGain, -fc.ceilingLin, fc.ceilingLin);
    lrFrame[1] = clampf(outLR[1] * limGain, -fc.ceilingLin, fc.ceilingLin);
#endif
}

template <int Mode, bool SatActive>
void IntensifyEngine_RT::processBlockImpl(
    float* buffer,
    int numFrames,
    bool paramsSettled,
    float targetIntensity,
    float targetBias,
    float targetDetailMix,
    float targetDrive,
    float targetDynPreserve,
    float targetCeilingLin,
    const FrameConstants& staticConstants
) noexcept {
    float blockDensityPeak = 0.0f;
    float blockLowPeak = 0.0f;
    float blockHighPeak = 0.0f;
    float blockMinLimGain = 1.0f;

    if (paramsSettled) {
        for (int n = 0; n < numFrames; ++n) {
            process_sample<Mode, SatActive>(
                buffer + n * 2,
                staticConstants,
                blockLowPeak,
                blockHighPeak,
                blockDensityPeak,
                blockMinLimGain
            );
        }
    } else {
        for (int n = 0; n < numFrames; ++n) {
            smoothedIntensity_   += alphaParamSmooth_ * (targetIntensity - smoothedIntensity_);
            smoothedBias_        += alphaParamSmooth_ * (targetBias - smoothedBias_);
            smoothedDetailMix_   += alphaParamSmooth_ * (targetDetailMix - smoothedDetailMix_);
            smoothedDrive_       += alphaParamSmooth_ * (targetDrive - smoothedDrive_);
            smoothedDynPreserve_ += alphaParamSmooth_ * (targetDynPreserve - smoothedDynPreserve_);
            smoothedCeilingLin_  += alphaParamSmooth_ * (targetCeilingLin - smoothedCeilingLin_);

            const FrameConstants dynamicFc = buildFrameConstants(Mode);
            process_sample<Mode, SatActive>(
                buffer + n * 2,
                dynamicFc,
                blockLowPeak,
                blockHighPeak,
                blockDensityPeak,
                blockMinLimGain
            );
        }
    }

    blockLowPeak = clampf(blockLowPeak, 0.0f, 1.0f);
    blockHighPeak = clampf(blockHighPeak, 0.0f, 1.0f);
    blockDensityPeak = clampf(blockDensityPeak, 0.0f, 1.0f);

    // Flush denormals once per block instead of inside every sample
    for (int ch = 0; ch < kMaxChannels; ++ch) {
        stereoState_.zLo[ch] = flushDenormal(stereoState_.zLo[ch]);
        stereoState_.zHi[ch] = flushDenormal(stereoState_.zHi[ch]);
        stereoState_.zBody[ch] = flushDenormal(stereoState_.zBody[ch]);
        stereoState_.zTransLp[ch] = flushDenormal(stereoState_.zTransLp[ch]);
    }

    // Telemetria lock-free com decaimento suave por bloco
    const float blockFactor = clampf(1.0f - static_cast<float>(numFrames) * (1.0f - telemetryDecay_), 0.65f, 0.995f);
    uiDensityHold_ = flushDenormal(std::max(blockDensityPeak, uiDensityHold_ * blockFactor));
    uiLowHold_     = flushDenormal(std::max(blockLowPeak, uiLowHold_ * blockFactor));
    uiHighHold_    = flushDenormal(std::max(blockHighPeak, uiHighHold_ * blockFactor));

    const float approxGrDb = (blockMinLimGain < 0.999f)
        ? clampf((blockMinLimGain - 1.0f) * 20.0f, -18.0f, 0.0f)
        : 0.0f;
    uiLimGrHold_ = (approxGrDb < uiLimGrHold_)
        ? approxGrDb
        : flushDenormal(uiLimGrHold_ * blockFactor);

    visDensityActivity_.store(uiDensityHold_, std::memory_order_relaxed);
    visLowEnergy_.store(uiLowHold_, std::memory_order_relaxed);
    visHighEnergy_.store(uiHighHold_, std::memory_order_relaxed);
    visLimiterGrDb_.store(uiLimGrHold_, std::memory_order_relaxed);
}

void IntensifyEngine_RT::processStereoInterleaved(float* buffer, int numFrames) noexcept {
    if (!buffer || numFrames <= 0) return;

    if (bypassParam_.load(std::memory_order_relaxed)) {
        const float blockDecay = (numFrames >= 4096) ? 0.0f : std::max(0.0f, 1.0f - static_cast<float>(numFrames) * (1.0f - telemetryDecay_));
        uiDensityHold_ = flushDenormal(uiDensityHold_ * blockDecay);
        uiLowHold_     = flushDenormal(uiLowHold_ * blockDecay);
        uiHighHold_    = flushDenormal(uiHighHold_ * blockDecay);
        uiLimGrHold_   = flushDenormal(uiLimGrHold_ * blockDecay);
        visDensityActivity_.store(uiDensityHold_, std::memory_order_relaxed);
        visLowEnergy_.store(uiLowHold_, std::memory_order_relaxed);
        visHighEnergy_.store(uiHighHold_, std::memory_order_relaxed);
        visLimiterGrDb_.store(uiLimGrHold_, std::memory_order_relaxed);
        return;
    }

    ScopedDenormalGuard denormalGuard;

    const float targetIntensity   = intensityParam_.load(std::memory_order_relaxed);
    const float targetBias        = biasParam_.load(std::memory_order_relaxed);
    const float targetDetailMix   = detailMixParam_.load(std::memory_order_relaxed);
    const float targetDrive       = driveParam_.load(std::memory_order_relaxed);
    const int   satMode           = satModeParam_.load(std::memory_order_relaxed);
    const float targetDynPreserve = dynPreserveParam_.load(std::memory_order_relaxed);
    const float targetCeilingLin  = ceilingLinParam_.load(std::memory_order_relaxed);

    constexpr float kParamEps = 1e-6f;
    const bool paramsSettled =
        (std::abs(targetIntensity - smoothedIntensity_) < kParamEps) &&
        (std::abs(targetBias - smoothedBias_) < kParamEps) &&
        (std::abs(targetDetailMix - smoothedDetailMix_) < kParamEps) &&
        (std::abs(targetDrive - smoothedDrive_) < kParamEps) &&
        (std::abs(targetDynPreserve - smoothedDynPreserve_) < kParamEps) &&
        (std::abs(targetCeilingLin - smoothedCeilingLin_) < kParamEps);

    if (paramsSettled) {
        smoothedIntensity_   = targetIntensity;
        smoothedBias_        = targetBias;
        smoothedDetailMix_   = targetDetailMix;
        smoothedDrive_       = targetDrive;
        smoothedDynPreserve_ = targetDynPreserve;
        smoothedCeilingLin_  = targetCeilingLin;
    }

    const FrameConstants staticFc = buildFrameConstants(satMode);
    const bool satActive = !paramsSettled || staticFc.satActive;

    switch (satMode) {
        case 0:
            if (satActive) processBlockImpl<0, true>(buffer, numFrames, paramsSettled, targetIntensity, targetBias, targetDetailMix, targetDrive, targetDynPreserve, targetCeilingLin, staticFc);
            else           processBlockImpl<0, false>(buffer, numFrames, paramsSettled, targetIntensity, targetBias, targetDetailMix, targetDrive, targetDynPreserve, targetCeilingLin, staticFc);
            break;
        case 1:
            if (satActive) processBlockImpl<1, true>(buffer, numFrames, paramsSettled, targetIntensity, targetBias, targetDetailMix, targetDrive, targetDynPreserve, targetCeilingLin, staticFc);
            else           processBlockImpl<1, false>(buffer, numFrames, paramsSettled, targetIntensity, targetBias, targetDetailMix, targetDrive, targetDynPreserve, targetCeilingLin, staticFc);
            break;
        default:
            if (satActive) processBlockImpl<2, true>(buffer, numFrames, paramsSettled, targetIntensity, targetBias, targetDetailMix, targetDrive, targetDynPreserve, targetCeilingLin, staticFc);
            else           processBlockImpl<2, false>(buffer, numFrames, paramsSettled, targetIntensity, targetBias, targetDetailMix, targetDrive, targetDynPreserve, targetCeilingLin, staticFc);
            break;
    }
}

} // namespace intensify
