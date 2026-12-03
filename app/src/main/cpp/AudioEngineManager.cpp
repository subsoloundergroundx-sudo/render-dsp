#include "AudioEngineManager.h"
#include "EqualizerMS.h"
#include "RComp.h"
#include "FreeClipper.h"
#include "StereoImager.h"
#include "SmartInflator.h"
#include "TransientShaper.h"
#include "FftX.h"
#include "MultibandDynamics.h"
#include "TransientStereoEnhancer.h"
#include "JsfxModule.h"
#include "MultibandProcessor.h"
#include "JamesConvolver.h"
#include "PrismaticDyn.h"
#include "NeuralTransientTextureModule.h"
#include "SpiffTextureModule.h"
#include "VulfCompressorModule.h"
#include "AlignModule.h"
#include "OttModule.h"
#include "TryCompressModule.h"
#include "SmartCompModule.h"
#include "BlomDynamicsModule.h"
#include "AdaptiveEqModule.h"
#include "PuncherOneDSP.h"
#include "IntensifyModule.h"
#include "PerfectEndsModule.h"
#include "BloomMaxProModule.h"
#include "ultimate_comp/ultimate_comp.h"
#include "SidechainMatrix.h"
#include <cmath>
#include <algorithm>

#define TAG "AudioEngineManager"

AudioEngineManager& AudioEngineManager::getInstance() {
    static AudioEngineManager instance;
    return instance;
}

std::shared_ptr<DspModule> AudioEngineManager::initializeDSPContext(int pluginType) {
    std::shared_ptr<DspModule> context;
    switch (pluginType) {
        case 0: // EQ
            context = std::make_shared<EqualizerMS>();
            break;
        case 1: // RComp
            context = std::make_shared<RComp>();
            break;
        case 2: // FreeClipper
            context = std::make_shared<FreeClipper>();
            break;
        case 4: // Smart Inflator
            context = std::make_shared<SmartInflator>();
            break;
        case 5: // Transient Shaper / MB Exciter
            context = std::make_shared<TransientShaper>();
            break;
        case 6: // Stereo Imager
            context = std::make_shared<StereoImager>();
            break;
        case 7: // FFTX
            context = std::make_shared<FftX>();
            break;
        case 8: // Multiband Dynamics
            context = std::make_shared<MultibandDynamics>();
            break;
        case 9: // JSFX
            context = std::make_shared<JsfxModule>();
            break;
        case 10: // Transient Stereo Enhancer
            context = std::make_shared<TransientStereoEnhancer>();
            break;
        case 11: // Multiband Processor (Montarbo DSP Pro / Lo-Fi Multiband)
            context = std::make_shared<MultibandProcessor>();
            break;
        case 12: // IR Convolver
            context = std::make_shared<JamesConvolver>();
            break;
        case 13: // Prismatic Dyn
            context = std::make_shared<PrismaticDyn>();
            break;
        case 15: // Neural Transient Texture
            context = std::make_shared<NeuralTransientTextureModule>();
            break;
        case 16: // Spiff Texture
            context = std::make_shared<SpiffTextureModule>();
            break;
        case 17: // Vulf Compressor
            context = std::make_shared<VulfCompressorModule>();
            break;
        case 18: // Align
            context = std::make_shared<AlignModule>();
            break;
        case 19: // OTT Multiband
            context = std::make_shared<OttModule>();
            break;
        case 20: // TryCompress
            context = std::make_shared<TryCompressModule>();
            break;
        case 21: // SmartComp
            context = std::make_shared<SmartCompModule>();
            break;
        case 22: // BlomDynamics
            context = std::make_shared<BlomDynamicsModule>();
            break;
        case 23: // UltimateComp
            context = std::make_shared<ultimate_comp::UltimateComp>();
            break;
        case 24: // ADP Adaptive EQ X
            context = std::make_shared<AdaptiveEqModule>();
            break;
        case 25: // Puncher One
            context = std::make_shared<puncher::PuncherOneModule>();
            break;
        case 26: // Intensify
            context = std::make_shared<intensify::IntensifyModule>();
            break;
        case 27: // Perfect Ends
            context = std::make_shared<perfectends::PerfectEndsModule>();
            break;
        case 28: // Bloom Max Pro
            context = std::make_shared<BloomMaxProModule>();
            break;
        default:
            context = std::make_shared<RComp>();
            break;
    }
    if (context) {
        context->setId(pluginType);
    }
    return context;
}

std::shared_ptr<DspModule> AudioEngineManager::duplicateDSPContext(int pluginType) {
    // Exact isolated duplicate context with independent buffers
    auto newContext = initializeDSPContext(pluginType);
    if (newContext) {
        newContext->reset();
    }
    return newContext;
}

static inline uint64_t makeSlotPoolKey(int pluginType, int slotId) {
    return (static_cast<uint64_t>(static_cast<uint32_t>(pluginType)) << 32) |
           static_cast<uint32_t>(slotId);
}

static inline uint64_t makeInstancePoolKey(int instanceID) {
    return (1ULL << 63) | static_cast<uint32_t>(instanceID);
}

std::shared_ptr<DspModule> AudioEngineManager::allocateSlotInstance(int pluginType, int slotId, int sampleRate) {
    std::lock_guard<std::mutex> lock(poolMutex_);
    uint64_t poolKey = makeSlotPoolKey(pluginType, slotId);
    auto it = memoryPool_.find(poolKey);
    if (it != memoryPool_.end() && it->second) {
        it->second->setSampleRate(sampleRate);
        return it->second;
    }

    auto newInstance = duplicateDSPContext(pluginType);
    if (newInstance) {
        newInstance->setSampleRate(sampleRate);
        memoryPool_[poolKey] = newInstance;
    }
    return newInstance;
}

std::shared_ptr<DspModule> AudioEngineManager::getSlotInstance(int pluginType, int slotId) {
    std::lock_guard<std::mutex> lock(poolMutex_);
    uint64_t poolKey = makeSlotPoolKey(pluginType, slotId);
    auto it = memoryPool_.find(poolKey);
    if (it != memoryPool_.end()) {
        return it->second;
    }
    return nullptr;
}

std::shared_ptr<DspModule> AudioEngineManager::allocatePluginInstance(int pluginType, int instanceID, int sampleRate) {
    std::lock_guard<std::mutex> lock(poolMutex_);
    uint64_t poolKey = makeInstancePoolKey(instanceID);
    auto it = memoryPool_.find(poolKey);
    if (it == memoryPool_.end()) {
        auto newContext = initializeDSPContext(pluginType);
        if (newContext) {
            newContext->setSampleRate(sampleRate);
            memoryPool_[poolKey] = newContext;
        }
        return newContext;
    } else {
        // Isolated duplicate registered for this distinct instance ID
        auto isolatedContext = duplicateDSPContext(pluginType);
        if (isolatedContext) {
            isolatedContext->setSampleRate(sampleRate);
            memoryPool_[poolKey] = isolatedContext;
        }
        return isolatedContext;
    }
}

void AudioEngineManager::resetBufferSafely(std::shared_ptr<DspModule> instance) {
    if (instance) {
        try {
            instance->reset();
        } catch (...) {
            __android_log_print(ANDROID_LOG_WARN, TAG, "Exception during buffer reset for instance %d", instance->getId());
        }
    }
}

void AudioEngineManager::processAudioBuffer(const std::vector<std::shared_ptr<DspModule>>& activeChain,
                                            float* bufferStream,
                                            int numFrames,
                                            std::shared_ptr<SidechainMatrix> sidechainMatrix) {
    if (!bufferStream || numFrames <= 0) return;

    for (const auto& instance : activeChain) {
        if (!instance || instance->isBypassed()) continue;

        try {
            // Check for potential buffer corruption / NaN prior to processing
            if (sidechainMatrix) {
                sidechainMatrix->processPluginSidechain(instance->getId(), bufferStream, numFrames);
            }
            instance->process(bufferStream, numFrames);

            // Sanitize against buffer corruption or Xrun spikes
            for (int i = 0; i < numFrames * 2; ++i) {
                if (std::isnan(bufferStream[i]) || std::isinf(bufferStream[i])) {
                    bufferStream[i] = 0.0f;
                    resetBufferSafely(instance);
                }
            }
        } catch (...) {
            __android_log_print(ANDROID_LOG_ERROR, TAG, "AudioBuffer exception in plugin instance %d", instance->getId());
            resetBufferSafely(instance);
        }
    }
}

void AudioEngineManager::clearPool() {
    std::lock_guard<std::mutex> lock(poolMutex_);
    memoryPool_.clear();
}
