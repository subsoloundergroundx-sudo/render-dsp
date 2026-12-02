#include "SmartInflator.h"

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

inline float fast_pow(float x, float p) {
    if (p == 1.0f) return x;
    return std::pow(x, p);
}

SmartInflator::SmartInflator() {
    osBuffer_.assign(MAX_CHUNK_FRAMES * 8 * 2, 0.0f);
    dryScratch_.assign(MAX_CHUNK_FRAMES * 2, 0.0f);
    oversampler_.setFactor(1);
    updateFilters();
}

void SmartInflator::setSampleRate(int sampleRate) {
    if (sampleRate > 0) {
        sampleRate_ = static_cast<float>(sampleRate);
    }
    filtersNeedUpdate_.store(true, std::memory_order_relaxed);
}

void SmartInflator::reset() {
    oversampler_.reset();
}

void SmartInflator::setOversampling(int factor) {
    int f = 1;
    if (factor >= 8) f = 8;
    else if (factor >= 4) f = 4;
    else if (factor >= 2) f = 2;
    oversampling_.store(f, std::memory_order_relaxed);
    filtersNeedUpdate_.store(true, std::memory_order_relaxed);
}

void SmartInflator::updateFilters() {
    int os = oversampling_.load(std::memory_order_relaxed);
    if (oversampler_.getFactor() != os) {
        oversampler_.setFactor(os);
    }
    filtersNeedUpdate_.store(false, std::memory_order_relaxed);
}

inline float SmartInflator::processSample(float x, float d, float p, float comp) {
    float absX = std::abs(x);
    if (absX > 1.0f) absX = 1.0f;

    // Inflator waveshaper formula
    float shaped = x * (1.0f + d * (1.0f - fast_pow(absX, p)));

    return shaped * comp;
}

void SmartInflator::process(float* buffer, int numFrames) {
    if (bypass_ || !buffer || numFrames <= 0) return;

    if (filtersNeedUpdate_.load(std::memory_order_relaxed)) {
        updateFilters();
    }

    const float d = drive_.load(std::memory_order_relaxed);
    const float p = curvePower_.load(std::memory_order_relaxed);
    const float m = mix_.load(std::memory_order_relaxed);
    const bool ag = autoGain_.load(std::memory_order_relaxed);
    const int os = oversampler_.getFactor();

    const float comp = ag ? (1.0f - (d * 0.25f)) : 1.0f;

    if (os <= 1) {
        const int totalSamples = numFrames * 2;
        for (int s = 0; s < totalSamples; ++s) {
            float in = buffer[s];
            float out = processSample(in, d, p, comp);
            buffer[s] = (out * m) + (in * (1.0f - m));
        }
        return;
    }

    int offset = 0;
    while (offset < numFrames) {
        int chunkFrames = std::min(numFrames - offset, MAX_CHUNK_FRAMES);
        float* chunkPtr = buffer + offset * 2;
        const int chunkSamples = chunkFrames * 2;

        // Preserve dry signal for parallel mix
        std::copy(chunkPtr, chunkPtr + chunkSamples, dryScratch_.data());

        // Upsample -> Waveshape -> Downsample (zero aliasing foldback)
        oversampler_.upsample(chunkPtr, osBuffer_.data(), chunkFrames);

        const int osSamples = chunkFrames * os * 2;
        for (int s = 0; s < osSamples; ++s) {
            osBuffer_[s] = processSample(osBuffer_[s], d, p, comp);
        }

        oversampler_.downsample(osBuffer_.data(), chunkPtr, chunkFrames);

        for (int s = 0; s < chunkSamples; ++s) {
            chunkPtr[s] = (chunkPtr[s] * m) + (dryScratch_[s] * (1.0f - m));
        }

        offset += chunkFrames;
    }
}
