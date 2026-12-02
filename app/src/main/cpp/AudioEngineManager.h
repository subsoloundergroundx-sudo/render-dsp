#pragma once

#include <memory>
#include <unordered_map>
#include <vector>
#include <mutex>
#include <string>
#include <cstdint>
#include <android/log.h>
#include "DspModule.h"

class SidechainMatrix;

/**
 * AudioEngineManager - RENDER DSP PRO
 * Handles:
 * 1. LockPluginFocus UI focus lock state
 * 2. AllocatePluginInstance: Multi-instance memory pooling without pointer/buffer conflicts
 * 3. ProcessAudioBuffer: Thread-safe buffer processing, overflow protection & ResetBufferSafely
 */
class AudioEngineManager {
public:
    static AudioEngineManager& getInstance();

    // Multi-instance allocation for signal chain slots
    std::shared_ptr<DspModule> allocateSlotInstance(int pluginType, int slotId, int sampleRate = 48000);
    std::shared_ptr<DspModule> getSlotInstance(int pluginType, int slotId);

    // 2. Gerenciamento de Multiplas Instancias Identicas na Signal Chain
    std::shared_ptr<DspModule> allocatePluginInstance(int pluginType, int instanceID, int sampleRate = 48000);
    
    // Create new DSP context for a plugin type
    std::shared_ptr<DspModule> initializeDSPContext(int pluginType);
    
    // Duplicate context with completely isolated buffer and state
    std::shared_ptr<DspModule> duplicateDSPContext(int pluginType);

    // 3. Prevencao de Travamentos e Estalos de Audio (Buffer & Thread Safety)
    void processAudioBuffer(const std::vector<std::shared_ptr<DspModule>>& activeChain,
                            float* bufferStream,
                            int numFrames,
                            std::shared_ptr<SidechainMatrix> sidechainMatrix = nullptr);

    void resetBufferSafely(std::shared_ptr<DspModule> instance);

    void clearPool();

private:
    AudioEngineManager() = default;
    ~AudioEngineManager() = default;

    std::mutex poolMutex_;
    std::unordered_map<uint64_t, std::shared_ptr<DspModule>> memoryPool_;
};
