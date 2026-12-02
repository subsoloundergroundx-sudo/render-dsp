#include "TargetManager.h"
#include <algorithm>
#include <cmath>

float TargetManager::getCenterFreq(size_t index) {
    if (index >= NUM_BANDS) index = NUM_BANDS - 1;
    return 20.0f * std::pow(10.0f, 3.0f * static_cast<float>(index) / 63.0f);
}

TargetManager::TargetManager() {
    initBuiltInTargets();
}

void TargetManager::initBuiltInTargets() {
    profiles_.clear();

    // 1. Universal: Balanced reference mastering target with standard acoustic slope
    profiles_.push_back(generateProfile("Universal", 0.0f, 0.0f, 0.0f, 0.0f, 3.0f));

    // 2. EDM: Powerful sub-bass boost, scooped low-mids, bright energetic top-end
    profiles_.push_back(generateProfile("EDM", +3.8f, -1.8f, +1.0f, +2.5f, 2.5f));

    // 3. Trap: Prominent 808 sub impact, clean lean mid-bass, sparkling hi-hat presence
    profiles_.push_back(generateProfile("Trap", +4.8f, -2.4f, +0.5f, +3.0f, 2.0f));

    // 4. Harman: Official Harman reference target curve (calibrated bass shelf + pinna rise)
    profiles_.push_back(generateProfile("Harman", +4.2f, -0.6f, +2.8f, +0.5f, 2.0f));

    // 5. UKG: UK Garage / 2-Step (punchy 50-100Hz bassline, scooped low-mids, crisp top)
    profiles_.push_back(generateProfile("UKG", +4.0f, -2.0f, +1.8f, +2.8f, 2.0f));

    // 6. IDM: Intelligent Dance Music (deep surgical sub, linear mids, crystal transient air)
    profiles_.push_back(generateProfile("IDM", +3.8f, -0.5f, +1.2f, +3.2f, 2.0f));

    // 7. Dubstep: Heavy sub-bass foundation (30-80Hz), punchy mid-range, sharp highs
    profiles_.push_back(generateProfile("Dubstep", +4.5f, -1.2f, +2.0f, +2.2f, 2.5f));

    // 8. Bass Music: Extended sub frequency weight, controlled mids, smooth top end
    profiles_.push_back(generateProfile("Bass Music", +4.2f, -1.5f, +0.8f, +1.5f, 2.5f));

    // 9. Hip Hop: Rich punchy low-end kick/bass, solid vocal presence in mids, rounded highs
    profiles_.push_back(generateProfile("Hip Hop", +3.5f, -0.8f, +1.5f, +0.5f, 2.5f));

    // 10. Boom Bap: Warm organic bass punch, rich snaring mids, classic rolled-off top
    profiles_.push_back(generateProfile("Boom Bap", +2.5f, +1.2f, +1.0f, -2.5f, 3.0f));

    // 11. Pop: Polished tight low-end, forward vocal clarity, smooth modern air
    profiles_.push_back(generateProfile("Pop", +1.8f, -0.5f, +1.8f, +2.0f, 2.5f));

    // 12. Rock: Punchy low-end, dense energetic guitars/snare mid-range, aggressive highs
    profiles_.push_back(generateProfile("Rock", +2.0f, +1.8f, +2.5f, +0.2f, 2.5f));

    // 13. Classical: Natural acoustic slope, full orchestral body, gentle smooth air
    profiles_.push_back(generateProfile("Classical", -1.0f, +1.5f, -1.2f, -3.5f, 3.0f));

    selectedIndex_ = 0;
}

TargetProfile TargetManager::generateProfile(
    const std::string& name,
    float bassOffsetDb,
    float lowMidOffsetDb,
    float highMidOffsetDb,
    float highAirOffsetDb,
    float toleranceDb
) {
    TargetProfile p;
    p.name = name;
    p.isCustom = false;
    p.toleranceDb = toleranceDb;
    p.centerCurve.resize(NUM_BANDS);
    p.upperTolerance.resize(NUM_BANDS);
    p.lowerTolerance.resize(NUM_BANDS);

    float sumBass = 0.0f;
    float sumMid = 0.0f;
    float sumHigh = 0.0f;

    for (size_t i = 0; i < NUM_BANDS; ++i) {
        float f = getCenterFreq(i);
        // Base pink-noise mastering curve (~-4.5 dB per decade / ~-1.35 dB per octave relative to 1kHz)
        float baseSlope = -4.5f * std::log10(f / 1000.0f);

        // Apply smooth frequency bell/shelf offsets
        float bassW = std::exp(-std::pow(std::log10(f / 60.0f) / 0.65f, 2.0f));
        float lowMidW = std::exp(-std::pow(std::log10(f / 350.0f) / 0.55f, 2.0f));
        float highMidW = std::exp(-std::pow(std::log10(f / 2500.0f) / 0.60f, 2.0f));
        float airW = 1.0f / (1.0f + std::exp(- (std::log10(f / 8000.0f) * 4.0f)));

        float val = -18.0f + baseSlope
                    + bassOffsetDb * bassW
                    + lowMidOffsetDb * lowMidW
                    + highMidOffsetDb * highMidW
                    + highAirOffsetDb * airW;

        // Subsonic roll-off below 30Hz
        if (f < 30.0f) {
            val -= (30.0f - f) * 0.4f;
        }
        // Extreme ultrasonic roll-off above 16kHz
        if (f > 16000.0f) {
            val -= (f - 16000.0f) * 0.0015f;
        }

        p.centerCurve[i] = val;
        p.upperTolerance[i] = val + toleranceDb;
        p.lowerTolerance[i] = val - toleranceDb;

        if (i < SUB_BASS_END) {
            sumBass += val;
        } else if (i < MID_END) {
            sumMid += val;
        } else {
            sumHigh += val;
        }
    }

    p.bassTargetDb = sumBass / static_cast<float>(SUB_BASS_END);
    p.midTargetDb = sumMid / static_cast<float>(MID_END - SUB_BASS_END);
    p.highTargetDb = sumHigh / static_cast<float>(NUM_BANDS - MID_END);

    return p;
}

std::vector<std::string> TargetManager::getTargetNames() {
    std::lock_guard<std::mutex> lock(mutex_);
    std::vector<std::string> names;
    names.reserve(profiles_.size());
    for (const auto& p : profiles_) {
        names.push_back(p.name);
    }
    return names;
}

bool TargetManager::selectTarget(const std::string& name) {
    std::lock_guard<std::mutex> lock(mutex_);
    for (size_t i = 0; i < profiles_.size(); ++i) {
        if (profiles_[i].name == name) {
            selectedIndex_ = i;
            return true;
        }
    }
    return false;
}

TargetProfile TargetManager::getSelectedTarget() {
    std::lock_guard<std::mutex> lock(mutex_);
    if (selectedIndex_ < profiles_.size()) {
        return profiles_[selectedIndex_];
    }
    return profiles_.empty() ? TargetProfile{} : profiles_[0];
}

std::string TargetManager::getSelectedTargetName() {
    std::lock_guard<std::mutex> lock(mutex_);
    if (selectedIndex_ < profiles_.size()) {
        return profiles_[selectedIndex_].name;
    }
    return "Universal";
}

bool TargetManager::addCustomTarget(const TargetProfile& profile) {
    std::lock_guard<std::mutex> lock(mutex_);
    // If target with same name exists, update it
    for (size_t i = 0; i < profiles_.size(); ++i) {
        if (profiles_[i].name == profile.name) {
            profiles_[i] = profile;
            selectedIndex_ = i;
            return true;
        }
    }
    profiles_.push_back(profile);
    selectedIndex_ = profiles_.size() - 1;
    return true;
}

bool TargetManager::deleteCustomTarget(const std::string& name) {
    std::lock_guard<std::mutex> lock(mutex_);
    for (auto it = profiles_.begin(); it != profiles_.end(); ++it) {
        if (it->name == name && it->isCustom) {
            profiles_.erase(it);
            if (selectedIndex_ >= profiles_.size()) {
                selectedIndex_ = 0;
            }
            return true;
        }
    }
    return false;
}
