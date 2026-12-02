#ifndef STEREO_IMAGER_H
#define STEREO_IMAGER_H

#include "DspModule.h"
#include <cmath>
#include <atomic>

class StereoImager : public DspModule {
public:
    StereoImager();
    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;

    void setBandWidth(int band, float width); // band: 0=Low, 1=Mid, 2=High. width: 0.0 to 2.0
    void setCrossovers(float lowMidFreq, float midHighFreq);
    void setMonomaker(float freq); // 0 = off, up to 300Hz

    float getPhaseCorrelation() const { return currentCorrelation_.load(); }

private:
    float sampleRate_ = 44100.0f;
    
    std::atomic<float> widthL_{1.0f};
    std::atomic<float> widthM_{1.0f};
    std::atomic<float> widthH_{1.0f};
    
    std::atomic<float> freqLM_{200.0f};
    std::atomic<float> freqMH_{2500.0f};
    std::atomic<float> monoFreq_{0.0f};

    std::atomic<float> currentCorrelation_{1.0f};

    struct SVF {
        float ic1eq[2] = {0,0}, ic2eq[2] = {0,0};
        float g, k, a1, a2, a3;
        
        void setCoeffs(float freq, float Q, float fs) {
            g = std::tan(M_PI * freq / fs);
            k = 1.0f / Q;
            a1 = 1.0f / (1.0f + g * (g + k));
            a2 = g * a1;
            a3 = g * a2;
        }
        
        void process(float inL, float inR, float& lpL, float& hpL, float& lpR, float& hpR) {
            // Left
            float v3L = inL - ic2eq[0];
            float v1L = a1 * ic1eq[0] + a2 * v3L;
            float v2L = ic2eq[0] + a2 * ic1eq[0] + a3 * v3L;
            ic1eq[0] = 2.0f * v1L - ic1eq[0];
            ic2eq[0] = 2.0f * v2L - ic2eq[0];
            lpL = v2L;
            hpL = inL - k * v1L - v2L;
            
            // Right
            float v3R = inR - ic2eq[1];
            float v1R = a1 * ic1eq[1] + a2 * v3R;
            float v2R = ic2eq[1] + a2 * ic1eq[1] + a3 * v3R;
            ic1eq[1] = 2.0f * v1R - ic1eq[1];
            ic2eq[1] = 2.0f * v2R - ic2eq[1];
            lpR = v2R;
            hpR = inR - k * v1R - v2R;
        }
    };

    // For LR4 (24dB/oct), we cascade two Butterworth filters (Q = 0.7071)
    SVF lp1A, lp1B, hp1A, hp1B; // Low-Mid crossover
    SVF lp2A, lp2B, hp2A, hp2B; // Mid-High crossover
    
    // Monomaker filter (HPF on side channel, 12dB/oct Butterworth is usually fine, or 24dB)
    SVF monoHP;

    void updateFilters();
    
    // Correlation calculation
    float sumXY = 0.0f;
    float sumXX = 0.0f;
    float sumYY = 0.0f;
    int corrCount = 0;
};

#endif
