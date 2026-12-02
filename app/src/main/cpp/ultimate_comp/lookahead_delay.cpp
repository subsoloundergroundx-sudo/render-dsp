#include "lookahead_delay.h"
#include <algorithm>

namespace ultimate_comp {

void SlidingWindowMax::prepare(int maxWindow) {
    cap_ = std::max(maxWindow + 2, 64);
    vals_.assign(cap_, 0.0f);
    idxs_.assign(cap_, 0);
    reset();
}

void SlidingWindowMax::reset() {
    head_ = 0;
    tail_ = 0;
    currentIdx_ = 0;
}

float SlidingWindowMax::push(float val, int windowSize) {
    if (cap_ <= 0) return val;
    int win = std::clamp(windowSize, 1, cap_ - 1);
    while (head_ != tail_) {
        int back = (tail_ - 1 + cap_) % cap_;
        if (vals_[back] <= val) {
            tail_ = back;
        } else {
            break;
        }
    }
    vals_[tail_] = val;
    idxs_[tail_] = currentIdx_;
    tail_ = (tail_ + 1) % cap_;

    while (head_ != tail_ && idxs_[head_] <= currentIdx_ - win) {
        head_ = (head_ + 1) % cap_;
    }
    currentIdx_++;
    return (head_ != tail_) ? vals_[head_] : val;
}

void LookaheadDelay::prepare(float maxSampleRate, float maxMs) {
    maxSamples_ = static_cast<int>(maxSampleRate * (maxMs * 0.001f)) + 16;
    bufL_.assign(maxSamples_, 0.0f);
    bufR_.assign(maxSamples_, 0.0f);
    reset();
}

void LookaheadDelay::reset() {
    std::fill(bufL_.begin(), bufL_.end(), 0.0f);
    std::fill(bufR_.begin(), bufR_.end(), 0.0f);
    writePos_ = 0;
}

void LookaheadDelay::setDelaySamples(int samples) {
    targetDelay_ = std::clamp(samples, 0, maxSamples_ - 1);
}

void LookaheadDelay::processSample(float inL, float inR, float& outL, float& outR) {
    bufL_[writePos_] = inL;
    bufR_[writePos_] = inR;
    int readPos = writePos_ - targetDelay_;
    if (readPos < 0) readPos += maxSamples_;
    outL = bufL_[readPos];
    outR = bufR_[readPos];
    writePos_ = (writePos_ + 1) % maxSamples_;
}

} // namespace ultimate_comp
