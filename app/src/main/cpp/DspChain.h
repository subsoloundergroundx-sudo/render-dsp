#pragma once
#include <vector>
#include <memory>
#include <mutex>
#include <atomic>
#include "DspModule.h"

class SidechainMatrix;

/**
 * DspChain:
 * Lock-Free Real-Time Safe Signal Processing Chain.
 * Uses atomic shared_ptr snapshot double-buffering (RCU pattern) so the audio
 * rendering thread (onAudioReady) NEVER acquires a mutex or blocks, eliminating
 * buffer underruns, stutter, and priority inversion when executing multiple instances.
 */
class DspChain {
public:
    DspChain();
    void addModule(std::shared_ptr<DspModule> module);
    void removeModule(int index);
    void moveModule(int fromIndex, int toIndex);
    
    void setModuleOrder(const std::vector<std::shared_ptr<DspModule>>& newOrder);
    
    void setSampleRate(int sampleRate);
    void reset();
    void setSidechainMatrix(std::shared_ptr<SidechainMatrix> matrix);
    void process(float* buffer, int numFrames);

    std::vector<std::shared_ptr<DspModule>> getModules();

private:
    void updateSnapshotUnderLock();

    std::vector<std::shared_ptr<DspModule>> modules_;
    std::mutex editMutex_;
    std::atomic<int> sampleRate_{48000};
    std::shared_ptr<SidechainMatrix> sidechainMatrix_;

    // Lock-free atomic snapshot for real-time audio thread
    std::shared_ptr<std::vector<std::shared_ptr<DspModule>>> activeSnapshot_;
};

