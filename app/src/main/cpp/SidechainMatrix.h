#pragma once

#include <vector>
#include <array>
#include <memory>
#include <mutex>
#include <unordered_map>
#include <atomic>
#include "SmartSidechain.h"

class SidechainMatrix {
public:
    static constexpr int MAX_TRACKS = 32;
    static constexpr int MAX_FRAMES_PER_BUFFER = 4096;

    SidechainMatrix();
    ~SidechainMatrix() = default;

    void setSampleRate(int sampleRate);

    // Audio Thread: Record each track's isolated audio frame buffer for sidechain feeding
    void setTrackAudio(int trackIndex, const float* buffer, int numFrames);

    // Audio Thread: Retrieve track's current audio frame buffer
    const float* getTrackAudio(int trackIndex, int numFrames) const;

    // Get or instantiate a SmartSidechain processor for a specific plugin ID
    std::shared_ptr<SmartSidechain> getOrCreateSidechain(int pluginId);
    std::shared_ptr<SmartSidechain> getSidechain(int pluginId);

    // Process sidechain for a plugin module in-place on mainBuffer
    void processPluginSidechain(int pluginId, float* mainBuffer, int numFrames);

private:
    int sampleRate_ = 48000;

    // Track audio scratch buffers (Stereo: frames * 2)
    struct TrackAudioBus {
        std::vector<float> buffer;
        std::atomic<int> validFrames{0};

        TrackAudioBus() {
            buffer.resize(MAX_FRAMES_PER_BUFFER * 2, 0.0f);
            validFrames.store(0);
        }
    };
    std::array<TrackAudioBus, MAX_TRACKS> trackBuses_;

    mutable std::mutex matrixMutex_;
    std::unordered_map<int, std::shared_ptr<SmartSidechain>> pluginSidechains_;
};
