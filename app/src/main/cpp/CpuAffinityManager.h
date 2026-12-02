#pragma once

#include <cstdint>
#include <atomic>
#include <vector>
#include <string>
#include <sched.h>
#include <pthread.h>
#include <sys/resource.h>
#include <sys/time.h>
#include <time.h>

enum CpuPinningMode {
    PIN_AUTO_PRIME = 0,       // Pin to single highest-frequency core (Snapdragon Prime / Cortex-X)
    PIN_PERF_CLUSTER = 1,     // Pin to all Performance & Prime cores (exclude LITTLE efficiency cores)
    PIN_MANUAL = 2,           // Pin to user-specified core index
    PIN_DISABLED = 3          // Unpinned (OS default scheduling across all cores)
};

struct CpuCoreInfo {
    int coreIndex = 0;
    int maxFreqKHz = 0;
    int maxFreqMHz = 0;
    bool isPrime = false;
    bool isPerformance = false;
    bool isEfficiency = false;
};

class CpuAffinityManager {
public:
    CpuAffinityManager();
    ~CpuAffinityManager() = default;

    // Call on every audio callback entry
    void onAudioCallbackBegin(int32_t numFrames, int32_t sampleRate);
    
    // Call on audio callback exit
    void onAudioCallbackEnd();

    // Configuration
    void setPinningMode(int mode, int manualCore = -1);
    int getPinningMode() const { return pinningMode_.load(std::memory_order_relaxed); }
    int getManualCore() const { return manualCoreIndex_.load(std::memory_order_relaxed); }
    int getPinnedCore() const { return lastPinnedCore_.load(std::memory_order_relaxed); }
    
    // Runtime Diagnostics
    int getCurrentRunningCore() const;
    bool isRealtimePriorityActive() const { return realtimePriorityActive_.load(std::memory_order_relaxed); }
    float getAvgJitterUs() const { return avgJitterUs_.load(std::memory_order_relaxed); }
    float getMaxJitterUs() const { return maxJitterUs_.load(std::memory_order_relaxed); }
    uint64_t getTotalCallbacks() const { return totalCallbacks_.load(std::memory_order_relaxed); }
    uint64_t getJitterSpikesCount() const { return jitterSpikesCount_.load(std::memory_order_relaxed); }

    // System CPU Topology
    int getCoreCount() const { return totalCores_; }
    int getPrimeCoreIndex() const { return primeCoreIndex_; }
    uint32_t getPerfClusterMask() const { return perfClusterMask_; }
    const std::vector<CpuCoreInfo>& getCoresInfo() const { return coresInfo_; }
    int getCoreFreqMHz(int coreIndex) const;

    // Telemetry pack for JNI
    void getTelemetry(float* outData, int maxCount) const;

private:
    void detectCpuTopology();
    void applyAffinityAndPriority(pid_t tid);
    static int readIntFromFile(const std::string& path);

    // CPU Topology
    int totalCores_ = 1;
    int primeCoreIndex_ = 0;
    uint32_t perfClusterMask_ = 0;
    uint32_t efficiencyMask_ = 0;
    std::vector<CpuCoreInfo> coresInfo_;

    // Config (Atomic for lock-free audio thread reads)
    std::atomic<int> pinningMode_{PIN_AUTO_PRIME};
    std::atomic<int> manualCoreIndex_{7};
    std::atomic<bool> reapplyNeeded_{true};

    // Audio Thread State
    std::atomic<pid_t> lastPinnedTid_{0};
    std::atomic<int> lastPinnedCore_{-1};
    std::atomic<uint32_t> lastAppliedMask_{0};
    std::atomic<bool> realtimePriorityActive_{false};

    // Jitter & Telemetry Tracking
    struct timespec lastCallbackTime_{0, 0};
    bool hasLastCallbackTime_ = false;
    std::atomic<float> avgJitterUs_{0.0f};
    std::atomic<float> maxJitterUs_{0.0f};
    std::atomic<uint64_t> totalCallbacks_{0};
    std::atomic<uint64_t> jitterSpikesCount_{0};
    float maxJitterDecay_ = 0.0f;
};
