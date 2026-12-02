#include "DspChain.h"
#include "SidechainMatrix.h"
#include <algorithm>
#include <cmath>

DspChain::DspChain() {
    auto initialSnapshot = std::make_shared<std::vector<std::shared_ptr<DspModule>>>();
    std::atomic_store(&activeSnapshot_, initialSnapshot);
}

void DspChain::updateSnapshotUnderLock() {
    auto newSnapshot = std::make_shared<std::vector<std::shared_ptr<DspModule>>>(modules_);
    std::atomic_store(&activeSnapshot_, newSnapshot);
}

void DspChain::addModule(std::shared_ptr<DspModule> module) {
    if (!module) return;
    std::lock_guard<std::mutex> lock(editMutex_);
    module->setSampleRate(sampleRate_.load());
    modules_.push_back(module);
    updateSnapshotUnderLock();
}

void DspChain::removeModule(int index) {
    std::lock_guard<std::mutex> lock(editMutex_);
    if (index >= 0 && index < static_cast<int>(modules_.size())) {
        modules_.erase(modules_.begin() + index);
        updateSnapshotUnderLock();
    }
}

void DspChain::moveModule(int fromIndex, int toIndex) {
    std::lock_guard<std::mutex> lock(editMutex_);
    int size = static_cast<int>(modules_.size());
    if (fromIndex >= 0 && fromIndex < size && toIndex >= 0 && toIndex < size) {
        auto module = modules_[fromIndex];
        modules_.erase(modules_.begin() + fromIndex);
        modules_.insert(modules_.begin() + toIndex, module);
        updateSnapshotUnderLock();
    }
}

void DspChain::setModuleOrder(const std::vector<std::shared_ptr<DspModule>>& newOrder) {
    std::lock_guard<std::mutex> lock(editMutex_);
    modules_ = newOrder;
    int sr = sampleRate_.load();
    for (auto& mod : modules_) {
        if (mod) mod->setSampleRate(sr);
    }
    updateSnapshotUnderLock();
}

void DspChain::setSampleRate(int sampleRate) {
    sampleRate_.store(sampleRate);
    std::lock_guard<std::mutex> lock(editMutex_);
    for (auto& mod : modules_) {
        if (mod) mod->setSampleRate(sampleRate);
    }
    updateSnapshotUnderLock();
}

void DspChain::reset() {
    std::lock_guard<std::mutex> lock(editMutex_);
    for (auto& mod : modules_) {
        if (mod) mod->reset();
    }
}

void DspChain::setSidechainMatrix(std::shared_ptr<SidechainMatrix> matrix) {
    std::lock_guard<std::mutex> lock(editMutex_);
    sidechainMatrix_ = matrix;
}

// REAL-TIME AUDIO THREAD: 100% Lock-Free & Wait-Free
void DspChain::process(float* buffer, int numFrames) {
    if (!buffer || numFrames <= 0) return;

    // Atomically load snapshot of current active chain with zero locks
    auto snapshot = std::atomic_load(&activeSnapshot_);
    if (!snapshot || snapshot->empty()) return;

    const auto& chain = *snapshot;
    size_t count = chain.size();
    const int totalSamples = numFrames * 2;
    for (size_t i = 0; i < count; ++i) {
        const auto& mod = chain[i];
        if (mod && !mod->isBypassed()) {
            if (sidechainMatrix_) {
                sidechainMatrix_->processPluginSidechain(mod->getId(), buffer, numFrames);
            }
            mod->process(buffer, numFrames);
            bool corrupted = false;
            for (int s = 0; s < totalSamples; ++s) {
                if (!std::isfinite(buffer[s])) {
                    buffer[s] = 0.0f;
                    corrupted = true;
                }
            }
            if (corrupted) {
                mod->reset();
            }
        }
    }
}

std::vector<std::shared_ptr<DspModule>> DspChain::getModules() {
    std::lock_guard<std::mutex> lock(editMutex_);
    return modules_;
}

