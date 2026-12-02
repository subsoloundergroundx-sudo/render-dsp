#pragma once

namespace ultimate_comp {

enum class VoicingType : int {
    OPTO = 0,
    R_COMP = 1,
    SMASH = 2,
    VARI_MU = 3
};

struct VoicingProfile {
    bool isFeedback;
    float kneeDb;
    float rmsBlend;
    float minAttackMs;
    float minReleaseMs;
    float maxRatio;
    int oversamplingFactor;
};

inline VoicingProfile getVoicingProfile(int voicingIndex) {
    switch (voicingIndex) {
        case 0: // Opto
            return {true, 12.0f, 0.70f, 1.0f, 40.0f, 10.0f, 2};
        case 1: // R-Comp (Slow Punch)
            return {false, 6.0f, 0.50f, 12.0f, 30.0f, 20.0f, 2};
        case 2: // Smash
            return {false, 1.0f, 0.00f, 0.05f, 30.0f, 20.0f, 4};
        case 3: // Vari-Mu
        default:
            return {true, 18.0f, 0.60f, 4.0f, 120.0f, 10.0f, 2};
    }
}

} // namespace ultimate_comp
