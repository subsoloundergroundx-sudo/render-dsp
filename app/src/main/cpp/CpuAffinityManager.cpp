#ifndef _GNU_SOURCE
#define _GNU_SOURCE 1
#endif
#include "CpuAffinityManager.h"
#include <android/log.h>
#include <unistd.h>
#include <sys/syscall.h>
#include <fcntl.h>
#include <cmath>
#include <cstring>
#include <cstdio>
#include <algorithm>

#define TAG "CpuAffinityManager"

#ifndef SYS_getcpu
#if defined(__aarch64__)
#define SYS_getcpu 168
#elif defined(__arm__)
#define SYS_getcpu 345
#elif defined(__x86_64__)
#define SYS_getcpu 309
#elif defined(__i386__)
#define SYS_getcpu 318
#else
#define SYS_getcpu 168
#endif
#endif

static inline int getCurrentCpuFallback() {
#if defined(__ANDROID_API__) && __ANDROID_API__ >= 28
    return sched_getcpu();
#else
    unsigned cpu = 0;
    if (syscall(SYS_getcpu, &cpu, nullptr, nullptr) == 0) {
        return static_cast<int>(cpu);
    }
    return -1;
#endif
}

int CpuAffinityManager::readIntFromFile(const std::string& path) {
    FILE* f = fopen(path.c_str(), "r");
    if (!f) return -1;
    int val = -1;
    if (fscanf(f, "%d", &val) != 1) {
        val = -1;
    }
    fclose(f);
    return val;
}

CpuAffinityManager::CpuAffinityManager() {
    detectCpuTopology();
}

void CpuAffinityManager::detectCpuTopology() {
    long nprocs = sysconf(_SC_NPROCESSORS_CONF);
    if (nprocs <= 0) {
        nprocs = 1;
    }
    totalCores_ = static_cast<int>(nprocs);
    coresInfo_.resize(totalCores_);

    int maxFoundFreqKHz = 0;
    int minFoundFreqKHz = 99999999;
    bool foundAnyFreq = false;

    for (int i = 0; i < totalCores_; ++i) {
        coresInfo_[i].coreIndex = i;
        char path1[128];
        snprintf(path1, sizeof(path1), "/sys/devices/system/cpu/cpu%d/cpufreq/cpuinfo_max_freq", i);
        int freq = readIntFromFile(path1);
        if (freq <= 0) {
            char path2[128];
            snprintf(path2, sizeof(path2), "/sys/devices/system/cpu/cpu%d/cpufreq/scaling_max_freq", i);
            freq = readIntFromFile(path2);
        }

        if (freq > 0) {
            coresInfo_[i].maxFreqKHz = freq;
            coresInfo_[i].maxFreqMHz = freq / 1000;
            foundAnyFreq = true;
            if (freq > maxFoundFreqKHz) maxFoundFreqKHz = freq;
            if (freq < minFoundFreqKHz) minFoundFreqKHz = freq;
        }
    }

    // Heuristics fallback if sysfs is blocked by OEM SELinux permissions
    if (!foundAnyFreq) {
        __android_log_print(ANDROID_LOG_INFO, TAG, "sysfs cpufreq inaccessible, applying Snapdragon/ARM topology heuristics for %d cores", totalCores_);
        if (totalCores_ >= 8) {
            // Typical Snapdragon 8-series / 7-series (e.g. 1 Prime + 3 Gold + 4 Silver or 1+5+2)
            for (int i = 0; i < 4; ++i) {
                coresInfo_[i].maxFreqKHz = 1800000;
                coresInfo_[i].maxFreqMHz = 1800;
            }
            for (int i = 4; i < 7; ++i) {
                coresInfo_[i].maxFreqKHz = 2800000;
                coresInfo_[i].maxFreqMHz = 2800;
            }
            coresInfo_[7].maxFreqKHz = 3200000;
            coresInfo_[7].maxFreqMHz = 3200;
            maxFoundFreqKHz = 3200000;
            minFoundFreqKHz = 1800000;
        } else if (totalCores_ == 6) {
            for (int i = 0; i < 4; ++i) {
                coresInfo_[i].maxFreqKHz = 1800000;
                coresInfo_[i].maxFreqMHz = 1800;
            }
            for (int i = 4; i < 6; ++i) {
                coresInfo_[i].maxFreqKHz = 2800000;
                coresInfo_[i].maxFreqMHz = 2800;
            }
            maxFoundFreqKHz = 2800000;
            minFoundFreqKHz = 1800000;
        } else if (totalCores_ == 4) {
            for (int i = 0; i < 2; ++i) {
                coresInfo_[i].maxFreqKHz = 1800000;
                coresInfo_[i].maxFreqMHz = 1800;
            }
            for (int i = 2; i < 4; ++i) {
                coresInfo_[i].maxFreqKHz = 2400000;
                coresInfo_[i].maxFreqMHz = 2400;
            }
            maxFoundFreqKHz = 2400000;
            minFoundFreqKHz = 1800000;
        } else {
            for (int i = 0; i < totalCores_; ++i) {
                coresInfo_[i].maxFreqKHz = 2000000;
                coresInfo_[i].maxFreqMHz = 2000;
            }
            maxFoundFreqKHz = 2000000;
            minFoundFreqKHz = 2000000;
        }
    }

    // Determine Prime core (highest clock frequency, with preference for highest core index on tie)
    primeCoreIndex_ = 0;
    int highestFreq = -1;
    for (int i = 0; i < totalCores_; ++i) {
        if (coresInfo_[i].maxFreqKHz >= highestFreq) {
            highestFreq = coresInfo_[i].maxFreqKHz;
            primeCoreIndex_ = i;
        }
    }
    coresInfo_[primeCoreIndex_].isPrime = true;

    // Performance threshold: Cores with frequency >= 80% of Prime max frequency
    int perfFreqThreshold = static_cast<int>(highestFreq * 0.80f);
    perfClusterMask_ = 0;
    efficiencyMask_ = 0;

    for (int i = 0; i < totalCores_; ++i) {
        if (coresInfo_[i].maxFreqKHz >= perfFreqThreshold) {
            coresInfo_[i].isPerformance = true;
            coresInfo_[i].isEfficiency = false;
            perfClusterMask_ |= (1u << i);
        } else {
            coresInfo_[i].isPerformance = false;
            coresInfo_[i].isEfficiency = true;
            efficiencyMask_ |= (1u << i);
        }
    }

    // If all cores ended up in performance (homogeneous CPU), ensure perf cluster is valid
    if (perfClusterMask_ == 0) {
        perfClusterMask_ = (1u << primeCoreIndex_);
    }

    manualCoreIndex_.store(primeCoreIndex_, std::memory_order_relaxed);

    __android_log_print(ANDROID_LOG_INFO, TAG,
        "CPU Topology: %d cores | Prime Core: %d (%d MHz) | Perf Cluster Mask: 0x%X | Eff Mask: 0x%X",
        totalCores_, primeCoreIndex_, coresInfo_[primeCoreIndex_].maxFreqMHz, perfClusterMask_, efficiencyMask_);
}

void CpuAffinityManager::setPinningMode(int mode, int manualCore) {
    if (manualCore >= 0 && manualCore < totalCores_) {
        manualCoreIndex_.store(manualCore, std::memory_order_relaxed);
    }
    pinningMode_.store(mode, std::memory_order_release);
    reapplyNeeded_.store(true, std::memory_order_release);
}

int CpuAffinityManager::getCoreFreqMHz(int coreIndex) const {
    if (coreIndex >= 0 && coreIndex < static_cast<int>(coresInfo_.size())) {
        return coresInfo_[coreIndex].maxFreqMHz;
    }
    return 0;
}

int CpuAffinityManager::getCurrentRunningCore() const {
    return getCurrentCpuFallback();
}

void CpuAffinityManager::applyAffinityAndPriority(pid_t tid) {
    // 1. Thread Name identification for systrace / simpleperf
    pthread_setname_np(pthread_self(), "OboeAudioRT");

    // 2. Real-Time Scheduling Priority
    // Attempt standard POSIX SCHED_FIFO first
    struct sched_param sp;
    std::memset(&sp, 0, sizeof(sp));
    sp.sched_priority = sched_get_priority_max(SCHED_FIFO);
    if (sp.sched_priority <= 0) sp.sched_priority = 98;

    int retFifo = pthread_setschedparam(pthread_self(), SCHED_FIFO, &sp);
    if (retFifo != 0) {
        // Fallback to SCHED_RR
        sp.sched_priority = sched_get_priority_max(SCHED_RR);
        if (sp.sched_priority <= 0) sp.sched_priority = 98;
        retFifo = pthread_setschedparam(pthread_self(), SCHED_RR, &sp);
    }

    // Set maximum nice priority (-19 matches Android's THREAD_PRIORITY_URGENT_AUDIO)
    // This succeeds in Android for audio threads even without CAP_SYS_NICE
    int retNice = setpriority(PRIO_PROCESS, 0, -19);
    realtimePriorityActive_.store(retFifo == 0 || retNice == 0, std::memory_order_release);

    // 3. CPU Core Affinity Pinning
    int mode = pinningMode_.load(std::memory_order_acquire);
    cpu_set_t cpuset;
    CPU_ZERO(&cpuset);
    uint32_t appliedMask = 0;
    int pinnedCore = -1;

    switch (mode) {
        case PIN_AUTO_PRIME: {
            // Pin directly to Prime core
            pinnedCore = primeCoreIndex_;
            CPU_SET(primeCoreIndex_, &cpuset);
            appliedMask = (1u << primeCoreIndex_);
            break;
        }
        case PIN_PERF_CLUSTER: {
            // Pin to all high-performance and prime cores
            pinnedCore = -1; // Cluster mode
            appliedMask = perfClusterMask_;
            for (int i = 0; i < totalCores_; ++i) {
                if ((perfClusterMask_ >> i) & 1u) {
                    CPU_SET(i, &cpuset);
                }
            }
            break;
        }
        case PIN_MANUAL: {
            int target = manualCoreIndex_.load(std::memory_order_relaxed);
            if (target < 0 || target >= totalCores_) target = primeCoreIndex_;
            pinnedCore = target;
            CPU_SET(target, &cpuset);
            appliedMask = (1u << target);
            break;
        }
        case PIN_DISABLED:
        default: {
            // Unpinned: Allow all available cores
            pinnedCore = -1;
            for (int i = 0; i < totalCores_; ++i) {
                CPU_SET(i, &cpuset);
                appliedMask |= (1u << i);
            }
            break;
        }
    }

    int retAffinity = sched_setaffinity(0, sizeof(cpu_set_t), &cpuset);
    if (retAffinity == 0) {
        lastPinnedTid_.store(tid, std::memory_order_release);
        lastPinnedCore_.store(pinnedCore, std::memory_order_release);
        lastAppliedMask_.store(appliedMask, std::memory_order_release);
        reapplyNeeded_.store(false, std::memory_order_release);

        __android_log_print(ANDROID_LOG_INFO, TAG,
            "Applied Affinity: Mode=%d, TargetCore=%d, Mask=0x%X to thread %d | RT FIFO=%d Nice=%d",
            mode, pinnedCore, appliedMask, tid, retFifo, retNice);
    } else {
        __android_log_print(ANDROID_LOG_WARN, TAG,
            "Failed sched_setaffinity: errno=%d for tid %d", errno, tid);
    }
}

void CpuAffinityManager::onAudioCallbackBegin(int32_t numFrames, int32_t sampleRate) {
    pid_t currentTid = gettid();

    // Check if affinity reapplication is required (thread changed or config changed)
    if (reapplyNeeded_.load(std::memory_order_relaxed) || lastPinnedTid_.load(std::memory_order_relaxed) != currentTid) {
        applyAffinityAndPriority(currentTid);
    }

    // Jitter tracking calculation
    struct timespec now;
    clock_gettime(CLOCK_MONOTONIC, &now);

    totalCallbacks_.fetch_add(1, std::memory_order_relaxed);

    if (hasLastCallbackTime_ && sampleRate > 0 && numFrames > 0) {
        double elapsedUs = (now.tv_sec - lastCallbackTime_.tv_sec) * 1000000.0 +
                           (now.tv_nsec - lastCallbackTime_.tv_nsec) / 1000.0;
        double targetUs = (static_cast<double>(numFrames) / sampleRate) * 1000000.0;
        double jitterUs = std::abs(elapsedUs - targetUs);

        // Exponential moving average filter for smooth jitter metric
        float currentAvg = avgJitterUs_.load(std::memory_order_relaxed);
        float newAvg = currentAvg * 0.95f + static_cast<float>(jitterUs) * 0.05f;
        avgJitterUs_.store(newAvg, std::memory_order_relaxed);

        // Track max peak jitter with slow decay
        if (jitterUs > maxJitterDecay_) {
            maxJitterDecay_ = static_cast<float>(jitterUs);
            maxJitterUs_.store(maxJitterDecay_, std::memory_order_relaxed);
        } else {
            maxJitterDecay_ *= 0.999f;
            maxJitterUs_.store(maxJitterDecay_, std::memory_order_relaxed);
        }

        // Count jitter spikes exceeding 1.5x buffer duration
        if (jitterUs > targetUs * 0.5) {
            jitterSpikesCount_.fetch_add(1, std::memory_order_relaxed);
        }
    } else {
        hasLastCallbackTime_ = true;
    }
    lastCallbackTime_ = now;
}

void CpuAffinityManager::onAudioCallbackEnd() {
    // Optional post-callback telemetry hook
}

void CpuAffinityManager::getTelemetry(float* outData, int maxCount) const {
    if (!outData || maxCount < 10) return;
    outData[0] = static_cast<float>(getCurrentCpuFallback());
    outData[1] = static_cast<float>(lastPinnedCore_.load(std::memory_order_relaxed));
    outData[2] = static_cast<float>(pinningMode_.load(std::memory_order_relaxed));
    outData[3] = realtimePriorityActive_.load(std::memory_order_relaxed) ? 1.0f : 0.0f;
    outData[4] = avgJitterUs_.load(std::memory_order_relaxed);
    outData[5] = maxJitterUs_.load(std::memory_order_relaxed);
    outData[6] = static_cast<float>(totalCores_);
    outData[7] = static_cast<float>(primeCoreIndex_);
    outData[8] = static_cast<float>(lastAppliedMask_.load(std::memory_order_relaxed));
    outData[9] = static_cast<float>(jitterSpikesCount_.load(std::memory_order_relaxed));
}
