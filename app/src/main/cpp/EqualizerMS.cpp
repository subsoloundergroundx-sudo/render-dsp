#include "EqualizerMS.h"
#include <cmath>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

EqualizerMS::EqualizerMS() {
    updateCoefficients();
}

void EqualizerMS::setSampleRate(int sampleRate) {
    sampleRate_ = sampleRate;
    updateCoefficients();
}

void EqualizerMS::setGain(int band, float gainDb, int channel) {
    if (band >= 0 && band < 5) {
        if (channel == 0) gains_M_[band] = gainDb;
        else gains_S_[band] = gainDb;
        updateCoefficients();
    }
}

void EqualizerMS::setFreq(int band, float freq) {
    if (band >= 0 && band < 5) {
        freqs_[band] = freq;
        updateCoefficients();
    }
}

void EqualizerMS::setQ(int band, float q) {
    if (band >= 0 && band < 5) {
        qs_[band] = q;
        updateCoefficients();
    }
}

void EqualizerMS::setProcessingMode(int mode) {
    mode_ = mode;
}

void EqualizerMS::updateCoefficients() {
    for (int i = 0; i < 5; ++i) {
        bands_M_[i].calculatePeaking(freqs_[i], qs_[i], gains_M_[i], (float)sampleRate_);
        bands_S_[i].calculatePeaking(freqs_[i], qs_[i], gains_S_[i], (float)sampleRate_);
    }
}

void EqualizerMS::Biquad::calculatePeaking(float freq, float q, float gainDb, float sampleRate) {
    float A = std::pow(10.0f, gainDb / 40.0f);
    float w0 = 2.0f * M_PI * freq / sampleRate;
    float alpha = std::sin(w0) / (2.0f * q);

    float a0 = 1.0f + alpha / A;
    b0 = (1.0f + alpha * A) / a0;
    b1 = (-2.0f * std::cos(w0)) / a0;
    b2 = (1.0f - alpha * A) / a0;
    a1 = (-2.0f * std::cos(w0)) / a0;
    a2 = (1.0f - alpha / A) / a0;
}

float EqualizerMS::Biquad::process(float in) {
    float out = in * b0 + z1;
    z1 = in * b1 - out * a1 + z2;
    z2 = in * b2 - out * a2;
    return out;
}

void EqualizerMS::process(float* buffer, int numFrames) {
    if (bypass_) return;
    for (int i = 0; i < numFrames; ++i) {
        float l = buffer[i * 2];
        float r = buffer[i * 2 + 1];
        
        if (mode_ == 1) { // M/S Mode
            float mid = (l + r) * 0.7071f;
            float side = (l - r) * 0.7071f;

            for (int b = 0; b < 5; ++b) {
                mid = bands_M_[b].process(mid);
                side = bands_S_[b].process(side);
            }

            buffer[i * 2] = (mid + side) * 0.7071f;
            buffer[i * 2 + 1] = (mid - side) * 0.7071f;
        } else { // Stereo Mode
            for (int b = 0; b < 5; ++b) {
                l = bands_M_[b].process(l);
                r = bands_S_[b].process(r);
            }
            buffer[i * 2] = l;
            buffer[i * 2 + 1] = r;
        }
    }
}
