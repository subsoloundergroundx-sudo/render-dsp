#pragma once

#include <string>
#include <vector>
#include <memory>
#include <mutex>
#include <cmath>

struct TargetProfile {
    std::string name;
    bool isCustom = false;
    std::vector<float> centerCurve;     // 64 points (dB)
    std::vector<float> upperTolerance;   // 64 points (dB)
    std::vector<float> lowerTolerance;   // 64 points (dB)
    float bassTargetDb = -14.0f;        // 20 - 250 Hz
    float midTargetDb = -18.0f;         // 250 - 4000 Hz
    float highTargetDb = -24.0f;        // 4000 - 20000 Hz
    float toleranceDb = 3.5f;
};

class TargetManager {
public:
    static constexpr size_t NUM_BANDS = 64;
    static constexpr size_t SUB_BASS_END = 23;  // indices 0..22 (20 Hz - ~250 Hz)
    static constexpr size_t MID_END = 49;       // indices 23..48 (~250 Hz - ~4000 Hz)
                                                // indices 49..63 (~4000 Hz - 20000 Hz)

    TargetManager();
    ~TargetManager() = default;

    std::vector<std::string> getTargetNames();
    bool selectTarget(const std::string& name);
    TargetProfile getSelectedTarget();
    std::string getSelectedTargetName();

    bool addCustomTarget(const TargetProfile& profile);
    bool deleteCustomTarget(const std::string& name);

    void setToleranceMargin(float toleranceDb);
    float getToleranceMargin() const;

    static float getCenterFreq(size_t index);

private:
    void initBuiltInTargets();
    TargetProfile generateProfile(
        const std::string& name,
        float bassOffsetDb,
        float lowMidOffsetDb,
        float highMidOffsetDb,
        float highAirOffsetDb,
        float toleranceDb
    );

    std::vector<TargetProfile> profiles_;
    size_t selectedIndex_ = 0;
    mutable std::mutex mutex_;
};
