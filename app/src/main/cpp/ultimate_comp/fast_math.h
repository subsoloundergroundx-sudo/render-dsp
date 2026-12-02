#pragma once
#include <cmath>
#include <cstdint>
#include <algorithm>

namespace ultimate_comp {

inline void enableFtzDaz() {
#if defined(__aarch64__) || defined(_M_ARM64)
    uint64_t fpcr;
    __asm__ __volatile__("mrs %0, fpcr" : "=r"(fpcr));
    fpcr |= (1ULL << 24); // FZ: Flush-to-zero
    __asm__ __volatile__("msr fpcr, %0" : : "r"(fpcr));
#elif defined(__arm__)
    uint32_t fpscr;
    __asm__ __volatile__("vmrs %0, fpscr" : "=r"(fpscr));
    fpscr |= (1U << 24);
    __asm__ __volatile__("vmsr fpscr, %0" : : "r"(fpscr));
#endif
}

inline float fastLog2(float x) {
    if (x <= 1e-12f) return -40.0f;
    union { float f; uint32_t i; } vx = { x };
    float y = static_cast<float>(vx.i) * 1.1920928955078125e-7f - 126.94269504f;
    return y;
}

inline float fastExp2(float p) {
    float clipp = std::clamp(p, -126.0f, 126.0f);
    float w = std::floor(clipp);
    float z = clipp - w;
    float approx = 1.0f + z * (0.69314718f + z * (0.24022651f + z * 0.05550411f));
    union { uint32_t i; float f; } v;
    v.i = static_cast<uint32_t>((w + 127.0f) * 8388608.0f);
    return v.f * approx;
}

inline float fastDbToLin(float db) {
    return fastExp2(db * 0.3321928094887362f); // log2(10)/20
}

inline float fastLinToDb(float lin) {
    return 6.020599913279624f * fastLog2(std::max(lin, 1e-6f));
}

inline float smoothstep(float edge0, float edge1, float x) {
    float t = std::clamp((x - edge0) / std::max(edge1 - edge0, 1e-6f), 0.0f, 1.0f);
    return t * t * (3.0f - 2.0f * t);
}

inline float lerp(float a, float b, float t) {
    return a + (b - a) * t;
}

} // namespace ultimate_comp
