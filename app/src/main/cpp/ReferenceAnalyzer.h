#pragma once

#include "TargetManager.h"
#include <string>

class ReferenceAnalyzer {
public:
    /**
     * Analyzes an audio file offline, calculating long-term averaged spectral energy,
     * smoothing and normalizing the response, and generating a TargetProfile.
     * Offline analysis only - NEVER executed inside audio callbacks.
     */
    static bool analyzeReferenceFile(
        const std::string& filePath,
        const std::string& profileName,
        TargetProfile& outProfile,
        float toleranceDb = 3.5f
    );
};
