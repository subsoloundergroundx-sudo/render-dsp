#pragma once
#include "DspModule.h"

class EqualizerMS : public DspModule {
public:
    EqualizerMS();
    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;

    void setGain(int band, float gainDb, int channel); // channel: 0=Mid/Left, 1=Side/Right
    void setFreq(int band, float freq);
    void setQ(int band, float q);
    void setProcessingMode(int mode); // 0=Stereo, 1=M/S

private:
    struct Biquad {
        float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
        float a1 = 0.0f, a2 = 0.0f;
        float z1 = 0.0f, z2 = 0.0f;

        void calculatePeaking(float freq, float q, float gainDb, float sampleRate);
        float process(float in);
    };

    Biquad bands_M_[5];
    Biquad bands_S_[5];
    float gains_M_[5] = {0.0f};
    float gains_S_[5] = {0.0f};
    float freqs_[5] = {100.0f, 250.0f, 1000.0f, 4000.0f, 8000.0f};
    float qs_[5] = {1.0f, 1.0f, 1.0f, 1.0f, 1.0f};
    int mode_ = 1; // 1 = M/S, 0 = Stereo

    void updateCoefficients();
};
