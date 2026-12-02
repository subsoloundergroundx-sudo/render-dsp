#include "SidechainMatrix.h"
#include <algorithm>
#include <cstring>

SidechainMatrix::SidechainMatrix() {
    for (int i = 0; i < MAX_TRACKS; ++i) {
        trackBuses_[i].validFrames.store(0, std::memory_order_relaxed);
    }
}

void SidechainMatrix::setSampleRate(int sampleRate) {
    if (sampleRate <= 0) sampleRate = 48000;
    sampleRate_ = sampleRate;

    std::lock_guard<std::mutex> lock(matrixMutex_);
    for (auto& pair : pluginSidechains_) {
        if (pair.second) {
            pair.second->setSampleRate(sampleRate_);
        }
    }
}

void SidechainMatrix::setTrackAudio(int trackIndex, const float* buffer, int numFrames) {
    if (trackIndex < 0 || trackIndex >= MAX_TRACKS || !buffer || numFrames <= 0) return;
    int framesToCopy = std::min(numFrames, MAX_FRAMES_PER_BUFFER);

    auto& bus = trackBuses_[trackIndex];
    std::memcpy(bus.buffer.data(), buffer, framesToCopy * 2 * sizeof(float));
    bus.validFrames.store(framesToCopy, std::memory_order_release);
}

const float* SidechainMatrix::getTrackAudio(int trackIndex, int numFrames) const {
    if (trackIndex < 0 || trackIndex >= MAX_TRACKS) return nullptr;
    const auto& bus = trackBuses_[trackIndex];
    int valid = bus.validFrames.load(std::memory_order_acquire);
    if (valid < numFrames) return nullptr;
    return bus.buffer.data();
}

std::shared_ptr<SmartSidechain> SidechainMatrix::getOrCreateSidechain(int pluginId) {
    std::lock_guard<std::mutex> lock(matrixMutex_);
    auto it = pluginSidechains_.find(pluginId);
    if (it != pluginSidechains_.end()) {
        return it->second;
    }
    auto sc = std::make_shared<SmartSidechain>();
    sc->setSampleRate(sampleRate_);
    pluginSidechains_[pluginId] = sc;
    return sc;
}

std::shared_ptr<SmartSidechain> SidechainMatrix::getSidechain(int pluginId) {
    std::lock_guard<std::mutex> lock(matrixMutex_);
    auto it = pluginSidechains_.find(pluginId);
    if (it != pluginSidechains_.end()) {
        return it->second;
    }
    return nullptr;
}

void SidechainMatrix::processPluginSidechain(int pluginId, float* mainBuffer, int numFrames) {
    std::shared_ptr<SmartSidechain> sc;
    {
        std::unique_lock<std::mutex> lock(matrixMutex_, std::try_to_lock);
        if (!lock.owns_lock()) return; // Never block real-time audio thread
        auto it = pluginSidechains_.find(pluginId);
        if (it == pluginSidechains_.end() || !it->second) return;
        sc = it->second;
    }

    if (!sc->isEnabled()) return;
    int sourceTrk = sc->getSourceTrack();
    if (sourceTrk < 0) return;

    const float* scAudio = getTrackAudio(sourceTrk, numFrames);
    if (scAudio) {
        sc->process(mainBuffer, scAudio, numFrames);
    }
}
