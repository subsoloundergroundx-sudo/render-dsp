#include "StereoImager.h"

StereoImager::StereoImager() {
     // Use ID 5 for Stereo Imager (assuming 0=EQ, 1=Comp, 2=Clipper, 3=Transient, 4=M.Clipper)
    updateFilters();
}

void StereoImager::setSampleRate(int sampleRate) {
    sampleRate_ = (float)sampleRate;
    updateFilters();
}

void StereoImager::setBandWidth(int band, float width) {
    if (band == 0) widthL_.store(width);
    else if (band == 1) widthM_.store(width);
    else if (band == 2) widthH_.store(width);
}

void StereoImager::setCrossovers(float lowMidFreq, float midHighFreq) {
    freqLM_.store(lowMidFreq);
    freqMH_.store(midHighFreq);
    updateFilters();
}

void StereoImager::setMonomaker(float freq) {
    monoFreq_.store(freq);
    updateFilters();
}

void StereoImager::updateFilters() {
    float q = 0.70710678f; // Butterworth Q
    
    // Low-Mid Crossover
    float fLM = freqLM_.load();
    lp1A.setCoeffs(fLM, q, sampleRate_);
    lp1B.setCoeffs(fLM, q, sampleRate_);
    hp1A.setCoeffs(fLM, q, sampleRate_);
    hp1B.setCoeffs(fLM, q, sampleRate_);

    // Mid-High Crossover
    float fMH = freqMH_.load();
    lp2A.setCoeffs(fMH, q, sampleRate_);
    lp2B.setCoeffs(fMH, q, sampleRate_);
    hp2A.setCoeffs(fMH, q, sampleRate_);
    hp2B.setCoeffs(fMH, q, sampleRate_);

    // Monomaker
    float monoF = monoFreq_.load();
    if (monoF < 10.0f) monoF = 10.0f;
    monoHP.setCoeffs(monoF, q, sampleRate_); // Only need 1 for 12dB/oct, or cascade for 24dB. Let's use 12dB/oct on side.
}

void StereoImager::process(float* buffer, int numFrames) {
    if (bypass_) {
        // Still calculate correlation for metering even if bypassed
        for (int i = 0; i < numFrames; ++i) {
            float l = buffer[i*2];
            float r = buffer[i*2+1];
            sumXY += l * r;
            sumXX += l * l;
            sumYY += r * r;
            corrCount++;
        }
        if (corrCount >= 2048) {
            float denom = std::sqrt(sumXX * sumYY);
            float corr = (denom > 1e-6f) ? (sumXY / denom) : 0.0f;
            currentCorrelation_.store(corr);
            sumXY = sumXX = sumYY = 0.0f;
            corrCount = 0;
        }
        return;
    }

    float wL = widthL_.load();
    float wM = widthM_.load();
    float wH = widthH_.load();
    float monoF = monoFreq_.load();
    bool doMono = monoF >= 20.0f;

    for (int i = 0; i < numFrames; ++i) {
        float inL = buffer[i*2];
        float inR = buffer[i*2+1];
        
        // --- 1. Crossover Split ---
        float low1L_lp, low1L_hp, low1R_lp, low1R_hp;
        lp1A.process(inL, inR, low1L_lp, low1L_hp, low1R_lp, low1R_hp);
        
        float lowL, lowR; // LR4 Low band
        lp1B.process(low1L_lp, low1R_lp, lowL, low1L_hp, lowR, low1R_hp); 

        float high1L_lp, high1L_hp, high1R_lp, high1R_hp;
        hp1A.process(inL, inR, high1L_lp, high1L_hp, high1R_lp, high1R_hp);
        
        float highPartL, highPartR; // LR4 High part (contains Mid + High)
        hp1B.process(high1L_hp, high1R_hp, high1L_lp, highPartL, high1R_lp, highPartR);

        // Split HighPart into Mid and High
        float mid1L_lp, mid1L_hp, mid1R_lp, mid1R_hp;
        lp2A.process(highPartL, highPartR, mid1L_lp, mid1L_hp, mid1R_lp, mid1R_hp);
        float midL, midR; // LR4 Mid band
        lp2B.process(mid1L_lp, mid1R_lp, midL, mid1L_hp, midR, mid1R_hp);

        float high2L_lp, high2L_hp, high2R_lp, high2R_hp;
        hp2A.process(highPartL, highPartR, high2L_lp, high2L_hp, high2R_lp, high2R_hp);
        float highL, highR; // LR4 High band
        hp2B.process(high2L_hp, high2R_hp, high2L_lp, highL, high2R_lp, highR);

        // Phase align Low band by passing it through Crossover 2 and summing outputs
        float alL_lp, alL_hp, alR_lp, alR_hp;
        lp2A.process(lowL, lowR, alL_lp, alL_hp, alR_lp, alR_hp);
        float lowAlignedL_lp, lowAlignedR_lp;
        lp2B.process(alL_lp, alR_lp, lowAlignedL_lp, alL_hp, lowAlignedR_lp, alR_hp);
        
        hp2A.process(lowL, lowR, alL_lp, alL_hp, alR_lp, alR_hp);
        float lowAlignedL_hp, lowAlignedR_hp;
        hp2B.process(alL_hp, alR_hp, alL_lp, lowAlignedL_hp, alR_lp, lowAlignedR_hp);

        // Now perfectly phase-aligned low band
        float lowAlignedL = lowAlignedL_lp + lowAlignedL_hp;
        float lowAlignedR = lowAlignedR_lp + lowAlignedR_hp;
        // Due to LR4 inversion properties, we might need to negate the high bands depending on implementation, 
        // but cascaded SVFs typically maintain correct polarity sum if we just sum them.
        // Actually, LR4 = LP - HP in some topologies, but here LP + HP = AP.
        
        // --- 2. Width Processing per band ---
        auto processWidth = [](float& l, float& r, float width) {
            float mid = (l + r) * 0.5f;
            float side = (l - r) * 0.5f;
            side *= width;
            l = mid + side;
            r = mid - side;
        };

        processWidth(lowAlignedL, lowAlignedR, wL);
        processWidth(midL, midR, wM);
        processWidth(highL, highR, wH);

        // --- 3. Summing ---
        float outL = lowAlignedL + midL + highL;
        float outR = lowAlignedR + midR + highR;

        // --- 4. Monomaker ---
        if (doMono) {
            float m = (outL + outR) * 0.5f;
            float s = (outL - outR) * 0.5f;
            
            // HPF on side
            float s_lp, s_hp, dummy1, dummy2;
            monoHP.process(s, 0.0f, s_lp, s_hp, dummy1, dummy2);
            // s_hp is the high-passed side. The low frequencies of side are removed.
            
            outL = m + s_hp;
            outR = m - s_hp;
        }

        buffer[i*2] = outL;
        buffer[i*2+1] = outR;

        // --- 5. Correlation Metering ---
        sumXY += outL * outR;
        sumXX += outL * outL;
        sumYY += outR * outR;
        corrCount++;
    }

    if (corrCount >= 2048) {
        float denom = std::sqrt(sumXX * sumYY);
        float corr = (denom > 1e-6f) ? (sumXY / denom) : 0.0f;
        
        // Smooth
        float prev = currentCorrelation_.load();
        currentCorrelation_.store(prev * 0.8f + corr * 0.2f);
        
        sumXY = sumXX = sumYY = 0.0f;
        corrCount = 0;
    }
}
