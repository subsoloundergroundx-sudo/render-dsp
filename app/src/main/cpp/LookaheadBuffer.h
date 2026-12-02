#pragma once

#include <vector>
#include <atomic>
#include <algorithm>
#include <cstring>

/**
 * LookaheadBuffer - Core Lookahead Ring Buffer Pipeline Structure
 * 
 * Provides sample-accurate stereo audio delay and lookahead peeking
 * for transient anticipation, neural spectral analysis, and zero-overshoot
 * lookahead limiting.
 */
class LookaheadBuffer {
public:
    LookaheadBuffer(int sampleRate = 48000, float maxLookaheadMs = 500.0f)
        : sampleRate_(sampleRate > 0 ? sampleRate : 48000), maxLookaheadMs_(maxLookaheadMs) {
        initCapacity();
    }

    void setSampleRate(int sampleRate) {
        if (sampleRate <= 0) sampleRate = 48000;
        sampleRate_ = sampleRate;
        initCapacity();
    }

    void setLookaheadMs(float ms) {
        lookaheadMs_.store(std::clamp(ms, 0.0f, maxLookaheadMs_));
        updateDelayFrames();
    }

    float getLookaheadMs() const {
        return lookaheadMs_.load(std::memory_order_relaxed);
    }

    size_t getDelayFrames() const {
        return delayFrames_.load(std::memory_order_relaxed);
    }

    void reset() {
        std::fill(bufferL_.begin(), bufferL_.end(), 0.0f);
        std::fill(bufferR_.begin(), bufferR_.end(), 0.0f);
        writeIndex_ = 0;
    }

    // Push new incoming stereo audio into the lookahead buffer
    void write(const float* interleaved, int numFrames) {
        if (!interleaved || numFrames <= 0) return;
        size_t cap = capacity_;
        size_t w = writeIndex_;

        for (int i = 0; i < numFrames; ++i) {
            bufferL_[w] = interleaved[i * 2];
            bufferR_[w] = interleaved[i * 2 + 1];
            w = (w + 1) % cap;
        }
        writeIndex_ = w;
    }

    // Read delayed audio by delayFrames into the output buffer
    void readDelayed(float* outInterleaved, int numFrames) const {
        if (!outInterleaved || numFrames <= 0) return;
        size_t cap = capacity_;
        size_t delay = delayFrames_.load(std::memory_order_relaxed);
        
        // The delayed read position is (writeIndex + cap - delay - numFrames) % cap
        size_t r = (writeIndex_ + cap - delay - numFrames) % cap;

        for (int i = 0; i < numFrames; ++i) {
            size_t idx = (r + i) % cap;
            outInterleaved[i * 2] = bufferL_[idx];
            outInterleaved[i * 2 + 1] = bufferR_[idx];
        }
    }

    // Peek ahead in the buffer without consuming (useful for FFT & transient analysis)
    // peekOffsetFrames: 0 means most recently written frames
    void peek(float* outInterleaved, int numFrames, size_t peekOffsetFrames = 0) const {
        if (!outInterleaved || numFrames <= 0) return;
        size_t cap = capacity_;
        size_t r = (writeIndex_ + cap - numFrames - peekOffsetFrames) % cap;

        for (int i = 0; i < numFrames; ++i) {
            size_t idx = (r + i) % cap;
            outInterleaved[i * 2] = bufferL_[idx];
            outInterleaved[i * 2 + 1] = bufferR_[idx];
        }
    }

private:
    void initCapacity() {
        capacity_ = static_cast<size_t>((maxLookaheadMs_ / 1000.0f) * sampleRate_) + 4096;
        bufferL_.assign(capacity_, 0.0f);
        bufferR_.assign(capacity_, 0.0f);
        writeIndex_ = 0;
        updateDelayFrames();
    }

    void updateDelayFrames() {
        float ms = lookaheadMs_.load(std::memory_order_relaxed);
        size_t frames = static_cast<size_t>((ms / 1000.0f) * sampleRate_);
        delayFrames_.store(std::min(frames, capacity_ - 2048));
    }

    int sampleRate_ = 48000;
    float maxLookaheadMs_ = 500.0f;
    std::atomic<float> lookaheadMs_{10.0f};
    std::atomic<size_t> delayFrames_{480};

    size_t capacity_ = 192000;
    size_t writeIndex_ = 0;
    std::vector<float> bufferL_;
    std::vector<float> bufferR_;
};
