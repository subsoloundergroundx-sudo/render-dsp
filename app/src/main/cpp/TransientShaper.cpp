#include "TransientShaper.h"
#include <cstring>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

TransientShaper::TransientShaper() {
    for(int i = 0; i < 3; ++i) {
        thresh_[i].store(0.1f);
        drive_[i].store(0.0f);
        mix_[i].store(1.0f);
        envDisplay_[i].store(0.0f);
        satType_[i].store(0);
        delta_[i].store(false);
    }
    std::memset(delayBuffer_, 0, sizeof(delayBuffer_));
    updateFilters();
    updateLookahead();
    updateEnvelopeCoeffs();
}

void TransientShaper::setSampleRate(int sampleRate) {
    sampleRate_ = static_cast<float>(sampleRate);
    updateFilters();
    updateLookahead();
    updateEnvelopeCoeffs();
}

void TransientShaper::updateFilters() {
    float f1 = freqLowMid_.load();
    float f2 = freqMidHigh_.load();
    for (int ch = 0; ch < 2; ++ch) {
        lp1_[ch].setLPF(f1, sampleRate_);
        hp1_[ch].setHPF(f1, sampleRate_);
        lp2_[ch].setLPF(f2, sampleRate_);
        hp2_[ch].setHPF(f2, sampleRate_);
    }
}

void TransientShaper::updateLookahead() {
    float ms = lookaheadMs_.load();
    int samples = static_cast<int>(ms * 0.001f * sampleRate_);
    samples = std::clamp(samples, 0, DELAY_SIZE - 2);
    lookaheadSamples_.store(samples);
}

void TransientShaper::updateEnvelopeCoeffs() {
    float att = std::max(0.05f, attackMs_.load());
    float rel = std::max(5.0f, releaseMs_.load());
    fastCoeff_.store(1.0f - std::exp(-1.0f / (att * 0.001f * sampleRate_)));
    slowCoeff_.store(1.0f - std::exp(-1.0f / (rel * 0.001f * sampleRate_)));
}

inline float TransientShaper::tapeSaturation(float in, float drive) {
    float x = in * (1.0f + drive * 2.0f);
    return std::tanh(x) / (1.0f + drive * 0.5f);
}

inline float TransientShaper::tubeSaturation(float in, float drive) {
    float x = in * (1.0f + drive * 3.0f);
    // Asymmetric tube-like soft clip
    float y = (x > 0.0f) ? std::tanh(x) : (std::tanh(x * 1.2f) / 1.2f);
    return y / (1.0f + drive * 0.5f);
}

inline float TransientShaper::diodeSaturation(float in, float drive) {
    float x = in * (1.0f + drive * 4.0f);
    // Harder clipping for diode
    float y = (x / (1.0f + std::abs(x))) * 0.8f + std::tanh(x) * 0.2f;
    return y / (1.0f + drive * 0.5f);
}

inline float TransientShaper::warmSaturation(float in, float drive) {
    float x = in * (1.0f + drive * 2.0f);
    float y = x / std::sqrt(1.0f + x * x);
    return y / (1.0f + drive * 0.3f);
}

inline float TransientShaper::triodeSaturation(float in, float drive) {
    float x = in * (1.0f + drive * 3.0f);
    // Asymmetric with strong even harmonics
    float y = (x > 0.0f) ? std::tanh(x) : (x / (1.0f - x));
    return y / (1.0f + drive * 0.5f);
}

inline float TransientShaper::punchSaturation(float in, float drive) {
    // Dynamic punch curve: enhances initial transient wavefront with punchy asymmetric drive & snap
    float x = in * (1.0f + drive * 3.8f);
    float y = (x >= 0.0f) ? (x / (1.0f + 0.65f * x)) : (x / (1.0f - 0.45f * x));
    return y / (1.0f + drive * 0.4f);
}

inline float TransientShaper::hardClipper(float in, float drive) {
    // Hard threshold clipper on transient peaks
    float x = in * (1.0f + drive * 4.0f);
    float limit = 0.98f;
    float y = std::clamp(x, -limit, limit);
    return y / (1.0f + drive * 0.45f);
}

inline float TransientShaper::softClipper(float in, float drive) {
    // Smooth cubic polynomial soft-knee ceiling
    float x = in * (1.0f + drive * 3.0f);
    float y;
    if (x > 1.5f) {
        y = 1.0f;
    } else if (x < -1.5f) {
        y = -1.0f;
    } else {
        y = (x - (4.0f / 27.0f) * x * x * x);
    }
    return y / (1.0f + drive * 0.35f);
}

void TransientShaper::process(float* buffer, int numFrames) {
    if (bypass_) return;
    
    float fastA = fastCoeff_.load();
    float slowA = slowCoeff_.load();
    float sens = sensitivity_.load();
    int lookahead = lookaheadSamples_.load();
    
    float t[3] = { thresh_[0].load(), thresh_[1].load(), thresh_[2].load() };
    float d[3] = { drive_[0].load(), drive_[1].load(), drive_[2].load() };
    float m[3] = { mix_[0].load(), mix_[1].load(), mix_[2].load() };
    
    float maxEnv[3] = {0, 0, 0};

    for (int i = 0; i < numFrames; ++i) {
        for (int ch = 0; ch < 2; ++ch) {
            float in = buffer[i * 2 + ch];
            
            // 3-Band LR4 Crossover
            float low = lp1_[ch].process(in);
            float highPass1 = hp1_[ch].process(in);
            float mid = lp2_[ch].process(highPass1);
            float high = hp2_[ch].process(highPass1);
            
            float bands[3] = {low, mid, high};
            float outBands[3] = {0};
            
            for(int b = 0; b < 3; ++b) {
                // 1. Envelope Follower analyzes the current instantaneous signal
                float trans = envs_[b][ch].process(bands[b], fastA, slowA) * sens;
                if (trans > maxEnv[b]) maxEnv[b] = trans;
                
                // 2. Write current band into circular delay buffer
                delayBuffer_[b][ch][delayIdx_] = bands[b];
                
                // 3. Read delayed audio for lookahead processing
                int readIdx = (delayIdx_ - lookahead + DELAY_SIZE) % DELAY_SIZE;
                float delayed = (lookahead > 0) ? delayBuffer_[b][ch][readIdx] : bands[b];
                
                // 4. Apply saturation/shaper when transient exceeds threshold and drive is active
                float shaped = delayed;
                if (trans > t[b] && d[b] > 0.0f) {
                    float over = trans - t[b];
                    // Enhance transient by applying envelope-based gain
                    float boosted = delayed * (1.0f + d[b] * over * 10.0f);
                    
                    // Drive amount is aggressive on transient spikes
                    float driveAmount = d[b] * (1.0f + over * 15.0f); 
                    
                    int type = satType_[b].load();
                    switch(type) {
                        case 0: shaped = tapeSaturation(boosted, driveAmount); break;
                        case 1: shaped = tubeSaturation(boosted, driveAmount); break;
                        case 2: shaped = diodeSaturation(boosted, driveAmount); break;
                        case 3: shaped = warmSaturation(boosted, driveAmount); break;
                        case 4: shaped = triodeSaturation(boosted, driveAmount); break;
                        case 5: shaped = punchSaturation(boosted, driveAmount); break;
                        case 6: shaped = hardClipper(boosted, driveAmount); break;
                        case 7: shaped = softClipper(boosted, driveAmount); break;
                        default: shaped = tapeSaturation(boosted, driveAmount); break;
                    }
                }
                
                float normalOut = (shaped * m[b]) + (delayed * (1.0f - m[b]));
                if (delta_[b].load()) {
                    outBands[b] = shaped - delayed;
                } else {
                    outBands[b] = normalOut;
                }
            }
            
            buffer[i * 2 + ch] = outBands[0] + outBands[1] + outBands[2];
        }
        delayIdx_ = (delayIdx_ + 1) % DELAY_SIZE;
    }
    
    // Update display envelope state for UI
    for(int b = 0; b < 3; ++b) {
        float current = envDisplay_[b].load();
        envDisplay_[b].store(std::max(current * 0.9f, maxEnv[b]));
    }
}
