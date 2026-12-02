#include <jni.h>
#include <memory>
#include "AudioEngine.h"
#include "ReferenceAnalyzer.h"

static std::unique_ptr<AudioEngine> audioEngine;
static thread_local int tl_targetPluginType = -1;
static thread_local int tl_targetSlotId = 0;

template<typename T>
static std::shared_ptr<T> resolveModule(int pluginType, const std::shared_ptr<T>& primary) {
    if (!audioEngine) return nullptr;
    if (tl_targetPluginType == pluginType && tl_targetSlotId > 0) {
        auto inst = std::dynamic_pointer_cast<T>(audioEngine->getModuleInstance(pluginType, tl_targetSlotId));
        if (inst) return inst;
    }
    return primary;
}

extern "C" {

JNIEXPORT void JNICALL
Java_com_example_DspNative_beginInstanceScope(JNIEnv *env, jobject thiz, jint pluginType, jint slotId) {
    tl_targetPluginType = pluginType;
    tl_targetSlotId = slotId;
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_endInstanceScope(JNIEnv *env, jobject thiz) {
    tl_targetPluginType = -1;
    tl_targetSlotId = 0;
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_startEngine(JNIEnv *env, jobject thiz) {
    if (!audioEngine) {
        audioEngine = std::make_unique<AudioEngine>();
    }
    audioEngine->start();
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_stopEngine(JNIEnv *env, jobject thiz) {
    if (audioEngine) {
        if (audioEngine->isExporting()) {
            audioEngine->setPlaying(false);
            return;
        }
        audioEngine->stop();
        audioEngine.reset();
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_pauseEngine(JNIEnv *env, jobject thiz) {
    if (audioEngine) {
        audioEngine->pause();
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_resumeEngine(JNIEnv *env, jobject thiz) {
    if (audioEngine) {
        audioEngine->resume();
    }
}

JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_restartEngine(JNIEnv *env, jobject thiz) {
    if (!audioEngine) {
        audioEngine = std::make_unique<AudioEngine>();
    }
    return audioEngine->restart() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_isEngineRunning(JNIEnv *env, jobject thiz) {
    return (audioEngine && audioEngine->isStreamRunning()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setEngineLookaheadMs(JNIEnv *env, jobject thiz, jfloat ms) {
    if (audioEngine) {
        audioEngine->setLookaheadMs(ms);
    }
}

JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getEngineLookaheadMs(JNIEnv *env, jobject thiz) {
    return audioEngine ? audioEngine->getLookaheadMs() : 0.0f;
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_getCoreSpectrum(JNIEnv *env, jobject thiz, jfloatArray outSpectrum) {
    if (!audioEngine || !outSpectrum) return;
    jsize len = env->GetArrayLength(outSpectrum);
    jfloat *data = env->GetFloatArrayElements(outSpectrum, nullptr);
    if (data) {
        audioEngine->getCoreSpectrum(data, len);
        env->ReleaseFloatArrayElements(outSpectrum, data, 0);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_getCoreSpectralTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    if (!audioEngine || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 6) return;
    jfloat *data = env->GetFloatArrayElements(outTelemetry, nullptr);
    if (data) {
        audioEngine->getCoreSpectralTelemetry(data);
        env->ReleaseFloatArrayElements(outTelemetry, data, 0);
    }
}

JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_loadAudioFile(JNIEnv *env, jobject thiz, jstring path) {
    if (!audioEngine || !path) return JNI_FALSE;
    const char *pathStr = env->GetStringUTFChars(path, nullptr);
    if (!pathStr) return JNI_FALSE;
    bool success = audioEngine->loadAudioFile(pathStr);
    env->ReleaseStringUTFChars(path, pathStr);
    return success ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_exportAudioFile(JNIEnv *env, jobject thiz, jstring path, jint sampleRate, jint bitDepth) {
    if (!audioEngine || !path) return JNI_FALSE;
    const char *pathStr = env->GetStringUTFChars(path, nullptr);
    if (!pathStr) return JNI_FALSE;
    bool success = audioEngine->exportAudioFile(pathStr, sampleRate, bitDepth);
    env->ReleaseStringUTFChars(path, pathStr);
    return success ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_example_DspNative_getRenderError(JNIEnv *env, jobject thiz) {
    if (!audioEngine) return env->NewStringUTF("");
    std::string err = audioEngine->getRenderError();
    return env->NewStringUTF(err.c_str());
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setRenderSettings(JNIEnv *env, jobject thiz, jint interpolationPoints, jint oversamplingFactor) {
    if (audioEngine) {
        audioEngine->setRenderSettings(interpolationPoints, oversamplingFactor);
    }
}

JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getExportProgress(JNIEnv *env, jobject thiz) {
    if (audioEngine) return audioEngine->getExportProgress();
    return 0.0f;
}

JNIEXPORT jint JNICALL
Java_com_example_DspNative_getAudioSampleRate(JNIEnv *env, jobject thiz) {
    if (audioEngine) return audioEngine->getAudioSampleRate();
    return 48000;
}

JNIEXPORT jint JNICALL
Java_com_example_DspNative_getAudioChannels(JNIEnv *env, jobject thiz) {
    if (audioEngine) return audioEngine->getAudioChannels();
    return 2;
}

JNIEXPORT jint JNICALL
Java_com_example_DspNative_getAudioBufferSize(JNIEnv *env, jobject thiz) {
    if (audioEngine) return static_cast<jint>(audioEngine->getAudioBufferSize());
    return 0;
}

JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_getAudioBufferData(JNIEnv *env, jobject thiz, jfloatArray outBuffer, jint maxSamples) {
    if (!audioEngine || !outBuffer || maxSamples <= 0) return JNI_FALSE;
    jsize arrLen = env->GetArrayLength(outBuffer);
    jint safeSamples = std::min(maxSamples, arrLen);
    if (safeSamples <= 0) return JNI_FALSE;
    jfloat *data = env->GetFloatArrayElements(outBuffer, nullptr);
    if (!data) return JNI_FALSE;
    bool success = audioEngine->getAudioBufferData(data, static_cast<size_t>(safeSamples));
    env->ReleaseFloatArrayElements(outBuffer, data, 0);
    return success ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setOboePerformanceMode(JNIEnv *env, jobject thiz, jint mode) {
    if (audioEngine) audioEngine->setPerformanceMode(mode);
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setAudioBackend(JNIEnv *env, jobject thiz, jint backend) {
    if (audioEngine) audioEngine->setAudioBackend(backend);
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_configureAudioStream(JNIEnv *env, jobject thiz, jint backend, jint mode, jint bufferSize) {
    if (audioEngine) audioEngine->configureAudioStream(backend, mode, bufferSize);
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_moveModule(JNIEnv *env, jobject thiz, jint fromIndex, jint toIndex) {
    if (audioEngine) audioEngine->getDspChain()->moveModule(fromIndex, toIndex);
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setPlaying(JNIEnv *env, jobject thiz, jboolean playing) {
    if (audioEngine) audioEngine->setPlaying(playing);
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setPlaybackPosition(JNIEnv *env, jobject thiz, jfloat progress) {
    if (audioEngine) audioEngine->setPlaybackPosition(progress);
}

JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getPlaybackPosition(JNIEnv *env, jobject thiz) {
    if (audioEngine) return audioEngine->getPlaybackPosition();
    return 0.0f;
}

// EQ
JNIEXPORT void JNICALL
Java_com_example_DspNative_setEqGain(JNIEnv *env, jobject thiz, jint band, jfloat gain, jint channel) {
    if (auto mod = resolveModule<EqualizerMS>(0, audioEngine ? audioEngine->getEq() : nullptr)) {
        mod->setGain(band, gain, channel);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setEqMode(JNIEnv *env, jobject thiz, jint mode) {
    if (auto mod = resolveModule<EqualizerMS>(0, audioEngine ? audioEngine->getEq() : nullptr)) {
        mod->setProcessingMode(mode);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setEqBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<EqualizerMS>(0, audioEngine ? audioEngine->getEq() : nullptr)) {
        mod->setBypass(bypass);
    }
}

// Compressor
JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompThreshold(JNIEnv *env, jobject thiz, jfloat threshold) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setThreshold(threshold);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompRatio(JNIEnv *env, jobject thiz, jfloat ratio) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setRatio(ratio);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompAttack(JNIEnv *env, jobject thiz, jfloat attack) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setAttack(attack);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompRelease(JNIEnv *env, jobject thiz, jfloat release) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setRelease(release);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompMakeup(JNIEnv *env, jobject thiz, jfloat makeup) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setMakeupGain(makeup);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompKnee(JNIEnv *env, jobject thiz, jfloat kneeDb) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setKnee(kneeDb);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompAutoMakeup(JNIEnv *env, jobject thiz, jboolean enabled) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setAutoMakeup(enabled);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setMix(mix);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompStereoLink(JNIEnv *env, jobject thiz, jfloat link) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setStereoLink(link);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompSidechainHpf(JNIEnv *env, jobject thiz, jfloat freqHz) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setSidechainHpf(freqHz);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompGranularityMode(JNIEnv *env, jobject thiz, jint mode) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setGranularityMode(mode);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompGranularity(JNIEnv *env, jobject thiz, jfloat granularity) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setGranularity(granularity);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompLookahead(JNIEnv *env, jobject thiz, jfloat lookaheadMs, jboolean enabled) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setLookahead(lookaheadMs, enabled);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompTimeFreqMode(JNIEnv *env, jobject thiz, jint mode) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setTimeFreqMode(mode);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompNodeParams(JNIEnv *env, jobject thiz, jint index, jfloat freq, jfloat gainDb, jfloat q, jfloat ratioMult, jfloat granularity, jboolean active) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setNodeParams(index, freq, gainDb, q, ratioMult, granularity, active);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompNodeTexture(JNIEnv *env, jobject thiz, jint index, jint textureType) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setNodeTextureType(index, textureType);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setCompBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        mod->setBypass(bypass);
    }
}

JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getCompGainReduction(JNIEnv *env, jobject thiz) {
    if (auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr)) {
        return mod->getGainReductionDb();
    }
    return 0.0f;
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_getCompTelemetry(JNIEnv *env, jobject thiz, jfloatArray outData) {
    auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr);
    if (mod && outData != nullptr && env->GetArrayLength(outData) >= 12) {
        jfloat* data = env->GetFloatArrayElements(outData, nullptr);
        if (data) {
            mod->getTelemetry(data);
            env->ReleaseFloatArrayElements(outData, data, 0);
        }
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_getCompTransferCurve(JNIEnv *env, jobject thiz, jfloatArray outCurve) {
    auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr);
    if (mod && outCurve != nullptr) {
        jsize len = env->GetArrayLength(outCurve);
        jfloat* data = env->GetFloatArrayElements(outCurve, nullptr);
        if (data) {
            mod->getTransferCurve(data, len);
            env->ReleaseFloatArrayElements(outCurve, data, 0);
        }
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_getCompSpectrum(JNIEnv *env, jobject thiz, jfloatArray outSpectrum) {
    auto mod = resolveModule<RComp>(1, audioEngine ? audioEngine->getComp() : nullptr);
    if (mod && outSpectrum != nullptr) {
        jsize len = env->GetArrayLength(outSpectrum);
        jfloat* data = env->GetFloatArrayElements(outSpectrum, nullptr);
        if (data) {
            mod->getSpectrum(data, len);
            env->ReleaseFloatArrayElements(outSpectrum, data, 0);
        }
    }
}

// Clipper
JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperInputGain(JNIEnv *env, jobject thiz, jfloat gain) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setInputGain(gain);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperOutputGain(JNIEnv *env, jobject thiz, jfloat gain) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setOutputGain(gain);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperThreshold(JNIEnv *env, jobject thiz, jfloat threshold) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setThreshold(threshold);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperSoftness(JNIEnv *env, jobject thiz, jfloat softness) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setSoftness(softness);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperShape(JNIEnv *env, jobject thiz, jint shape) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setShape(shape);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setBypass(bypass);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setMix(mix);
    }
}

// DPC (Detail-Preserving Clipping - Zero Latency) & BuzzCut Shaper Controls
extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperEnableDPC(JNIEnv *env, jobject thiz, jboolean enable) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setEnableDPC(enable == JNI_TRUE);
    }
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_getClipperEnableDPC(JNIEnv *env, jobject thiz) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        return mod->getEnableDPC() ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperDpcCutoff(JNIEnv *env, jobject thiz, jfloat cutoffHz) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setDpcCutoff(cutoffHz);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperDpcDetailMix(JNIEnv *env, jobject thiz, jfloat detailMix) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setDpcDetailMix(detailMix);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperErosion(JNIEnv *env, jobject thiz, jfloat erosion) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setErosionAmount(erosion);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperSlew(JNIEnv *env, jobject thiz, jfloat slew) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setSlewAmount(slew);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setClipperAsymmetry(JNIEnv *env, jobject thiz, jfloat asymmetry) {
    if (auto mod = resolveModule<FreeClipper>(2, audioEngine ? audioEngine->getClipper() : nullptr)) {
        mod->setAsymmetry(asymmetry);
    }
}

// JSFX Script DSP Module
extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setJsfxBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<JsfxModule>(9, audioEngine ? audioEngine->getJsfx() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setJsfxSlider(JNIEnv *env, jobject thiz, jint index, jfloat value) {
    if (auto mod = resolveModule<JsfxModule>(9, audioEngine ? audioEngine->getJsfx() : nullptr)) {
        mod->setSlider(index, value);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setJsfxScript(JNIEnv *env, jobject thiz, jstring code, jstring name) {
    auto mod = resolveModule<JsfxModule>(9, audioEngine ? audioEngine->getJsfx() : nullptr);
    if (mod && code) {
        const char *cCode = env->GetStringUTFChars(code, nullptr);
        const char *cName = name ? env->GetStringUTFChars(name, nullptr) : nullptr;
        if (cCode) {
            mod->setScript(std::string(cCode), std::string(cName ? cName : "script.eel"));
            env->ReleaseStringUTFChars(code, cCode);
        }
        if (name && cName) env->ReleaseStringUTFChars(name, cName);
    }
}


// Visualizer Data
JNIEXPORT void JNICALL
Java_com_example_DspNative_getVisualizerData(JNIEnv *env, jobject thiz, jfloatArray scope, jfloatArray vector, jfloatArray levels) {
    if (!audioEngine) return;
    
    jfloat* scopeData = scope ? env->GetFloatArrayElements(scope, nullptr) : nullptr;
    jfloat* vectorData = vector ? env->GetFloatArrayElements(vector, nullptr) : nullptr;
    jfloat* levelsData = levels ? env->GetFloatArrayElements(levels, nullptr) : nullptr;
    
    jsize scopeLen = scope ? env->GetArrayLength(scope) : 0;
    jsize vectorLen = vector ? env->GetArrayLength(vector) : 0;
    
    audioEngine->getVisualizerData(scopeData, scopeLen, vectorData, vectorLen, levelsData);
    
    if (scopeData) env->ReleaseFloatArrayElements(scope, scopeData, 0);
    if (vectorData) env->ReleaseFloatArrayElements(vector, vectorData, 0);
    if (levelsData) env->ReleaseFloatArrayElements(levels, levelsData, 0);
}

} // extern "C"

// --- Smart Inflator ---
extern "C" {
JNIEXPORT void JNICALL Java_com_example_DspNative_setInflatorDrive(JNIEnv *env, jobject thiz, jfloat drive) {
    if (auto mod = resolveModule<SmartInflator>(4, audioEngine ? audioEngine->getInflator() : nullptr)) mod->setDrive(drive);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setInflatorCurve(JNIEnv *env, jobject thiz, jfloat curve) {
    if (auto mod = resolveModule<SmartInflator>(4, audioEngine ? audioEngine->getInflator() : nullptr)) mod->setCurve(curve);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setInflatorMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto mod = resolveModule<SmartInflator>(4, audioEngine ? audioEngine->getInflator() : nullptr)) mod->setMix(mix);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setInflatorAutoGain(JNIEnv *env, jobject thiz, jboolean autoGain) {
    if (auto mod = resolveModule<SmartInflator>(4, audioEngine ? audioEngine->getInflator() : nullptr)) mod->setAutoGain(autoGain);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setInflatorOversampling(JNIEnv *env, jobject thiz, jint factor) {
    if (auto mod = resolveModule<SmartInflator>(4, audioEngine ? audioEngine->getInflator() : nullptr)) mod->setOversampling(factor);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setInflatorBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<SmartInflator>(4, audioEngine ? audioEngine->getInflator() : nullptr)) mod->setBypass(bypass);
}
}

extern "C" {
JNIEXPORT void JNICALL Java_com_example_DspNative_setTsBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<TransientShaper>(5, audioEngine ? audioEngine->getTransientShaper() : nullptr)) mod->setBypass(bypass);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setTsFreqs(JNIEnv *env, jobject thiz, jfloat lowMid, jfloat midHigh) {
    if (auto mod = resolveModule<TransientShaper>(5, audioEngine ? audioEngine->getTransientShaper() : nullptr)) {
        mod->setFreqLowMid(lowMid);
        mod->setFreqMidHigh(midHigh);
    }
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setTsBandParams(JNIEnv *env, jobject thiz, jint band, jfloat thresh, jfloat drive, jfloat mix) {
    if (auto mod = resolveModule<TransientShaper>(5, audioEngine ? audioEngine->getTransientShaper() : nullptr)) {
        mod->setThreshold(band, thresh);
        mod->setDrive(band, drive);
        mod->setMix(band, mix);
    }
}
JNIEXPORT jfloat JNICALL Java_com_example_DspNative_getTsEnvelope(JNIEnv *env, jobject thiz, jint band) {
    if (auto mod = resolveModule<TransientShaper>(5, audioEngine ? audioEngine->getTransientShaper() : nullptr)) {
        return mod->getEnvelope(band);
    }
    return 0.0f;
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setTsSatType(JNIEnv *env, jobject thiz, jint band, jint type) {
    if (auto mod = resolveModule<TransientShaper>(5, audioEngine ? audioEngine->getTransientShaper() : nullptr)) mod->setSatType(band, type);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setTsDelta(JNIEnv *env, jobject thiz, jint band, jboolean delta) {
    if (auto mod = resolveModule<TransientShaper>(5, audioEngine ? audioEngine->getTransientShaper() : nullptr)) mod->setDelta(band, delta);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setTsLookahead(JNIEnv *env, jobject thiz, jfloat lookaheadMs) {
    if (auto mod = resolveModule<TransientShaper>(5, audioEngine ? audioEngine->getTransientShaper() : nullptr)) mod->setLookaheadMs(lookaheadMs);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setTsEnvelopeTimes(JNIEnv *env, jobject thiz, jfloat attackMs, jfloat releaseMs) {
    if (auto mod = resolveModule<TransientShaper>(5, audioEngine ? audioEngine->getTransientShaper() : nullptr)) mod->setEnvelopeTimes(attackMs, releaseMs);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setTsSensitivity(JNIEnv *env, jobject thiz, jfloat sens) {
    if (auto mod = resolveModule<TransientShaper>(5, audioEngine ? audioEngine->getTransientShaper() : nullptr)) mod->setSensitivity(sens);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setOboeBufferSize(JNIEnv *env, jobject thiz, jint size) {
    if (audioEngine) audioEngine->setBufferSize(size);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setGlobalBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (audioEngine) audioEngine->setGlobalBypass(bypass);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setDspChainOrder(JNIEnv *env, jobject thiz, jintArray orderArray) {
    if (!audioEngine || !orderArray) return;
    jsize len = env->GetArrayLength(orderArray);
    std::vector<int> order;
    if (len > 0) {
        jint *body = env->GetIntArrayElements(orderArray, nullptr);
        if (!body) return;
        order.assign(body, body + len);
        env->ReleaseIntArrayElements(orderArray, body, JNI_ABORT);
    }
    audioEngine->setDspChainOrder(order);
}
JNIEXPORT void JNICALL Java_com_example_DspNative_setDspChainOrderWithSlots(JNIEnv *env, jobject thiz, jintArray orderArray, jintArray slotIdsArray, jbooleanArray bypassArray) {
    if (!audioEngine || !orderArray) return;
    jsize len = env->GetArrayLength(orderArray);
    std::vector<int> order;
    if (len > 0) {
        jint *orderBody = env->GetIntArrayElements(orderArray, nullptr);
        if (!orderBody) return;
        order.assign(orderBody, orderBody + len);
        env->ReleaseIntArrayElements(orderArray, orderBody, JNI_ABORT);
    }

    std::vector<int> slotIds(len, 0);
    if (len > 0 && slotIdsArray && env->GetArrayLength(slotIdsArray) == len) {
        jint *slotBody = env->GetIntArrayElements(slotIdsArray, nullptr);
        if (slotBody) {
            for (jsize i = 0; i < len; ++i) slotIds[i] = slotBody[i];
            env->ReleaseIntArrayElements(slotIdsArray, slotBody, JNI_ABORT);
        }
    }

    std::vector<bool> bypasses;
    if (len > 0 && bypassArray && env->GetArrayLength(bypassArray) == len) {
        jboolean *bpBody = env->GetBooleanArrayElements(bypassArray, nullptr);
        if (bpBody) {
            bypasses.resize(len, false);
            for (jsize i = 0; i < len; ++i) bypasses[i] = (bpBody[i] != JNI_FALSE);
            env->ReleaseBooleanArrayElements(bypassArray, bpBody, JNI_ABORT);
        }
    }

    audioEngine->setDspChainOrderWithSlots(order, slotIds, bypasses);
}
}
// --- Stereo Imager ---
extern "C" {
JNIEXPORT void JNICALL
Java_com_example_DspNative_setImagerBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<StereoImager>(6, audioEngine ? audioEngine->getImager() : nullptr)) {
        mod->setBypass(bypass);
    }
}
JNIEXPORT void JNICALL
Java_com_example_DspNative_setImagerBandWidth(JNIEnv *env, jobject thiz, jint band, jfloat width) {
    if (auto mod = resolveModule<StereoImager>(6, audioEngine ? audioEngine->getImager() : nullptr)) {
        mod->setBandWidth(band, width);
    }
}
JNIEXPORT void JNICALL
Java_com_example_DspNative_setImagerCrossovers(JNIEnv *env, jobject thiz, jfloat lowMid, jfloat midHigh) {
    if (auto mod = resolveModule<StereoImager>(6, audioEngine ? audioEngine->getImager() : nullptr)) {
        mod->setCrossovers(lowMid, midHigh);
    }
}
JNIEXPORT void JNICALL
Java_com_example_DspNative_setImagerMonomaker(JNIEnv *env, jobject thiz, jfloat freq) {
    if (auto mod = resolveModule<StereoImager>(6, audioEngine ? audioEngine->getImager() : nullptr)) {
        mod->setMonomaker(freq);
    }
}
JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getImagerCorrelation(JNIEnv *env, jobject thiz) {
    if (auto mod = resolveModule<StereoImager>(6, audioEngine ? audioEngine->getImager() : nullptr)) {
        return mod->getPhaseCorrelation();
    }
    return 0.0f;
}
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setBypass(bypass);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXTame(JNIEnv *env, jobject thiz, jfloat tame) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setTame(tame);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXRecover(JNIEnv *env, jobject thiz, jfloat recover) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setRecover(recover);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXBoost(JNIEnv *env, jobject thiz, jfloat boost) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setBoost(boost);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXThreshold(JNIEnv *env, jobject thiz, jfloat threshDb) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setThreshold(threshDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXAttack(JNIEnv *env, jobject thiz, jfloat attackMs) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setAttack(attackMs);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXRelease(JNIEnv *env, jobject thiz, jfloat releaseMs) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setRelease(releaseMs);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setMix(mix);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXIntensity(JNIEnv *env, jobject thiz, jfloat intensity) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setIntensity(intensity);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXOversampling(JNIEnv *env, jobject thiz, jint factor) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setOversampling(factor);
    }
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_example_DspNative_getFftXSpectrum(JNIEnv *env, jobject thiz, jint numBins) {
    jfloatArray result = env->NewFloatArray(numBins);
    auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr);
    if (mod && result != nullptr) {
        float* spectrum = new float[numBins];
        mod->getSpectrum(spectrum, numBins);
        env->SetFloatArrayRegion(result, 0, numBins, spectrum);
        delete[] spectrum;
    }
    return result;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_example_DspNative_getFftXDynamicCurve(JNIEnv *env, jobject thiz, jint numBins) {
    jfloatArray result = env->NewFloatArray(numBins);
    auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr);
    if (mod && result != nullptr) {
        float* curve = new float[numBins];
        mod->getDynamicCurve(curve, numBins);
        env->SetFloatArrayRegion(result, 0, numBins, curve);
        delete[] curve;
    }
    return result;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_example_DspNative_getFftXTelemetry(JNIEnv *env, jobject thiz) {
    jfloatArray result = env->NewFloatArray(4);
    auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr);
    if (mod && result != nullptr) {
        float telemetry[4] = {0.0f, 0.0f, 0.0f, 0.0f};
        mod->getSpectralTelemetry(telemetry, 4);
        env->SetFloatArrayRegion(result, 0, 4, telemetry);
    }
    return result;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXFilterBand(JNIEnv *env, jobject thiz, jfloat lowFreq, jfloat highFreq) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setFilterBand(lowFreq, highFreq);
    }
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_example_DspNative_getFftXResonances(JNIEnv *env, jobject thiz, jint numBins) {
    jfloatArray result = env->NewFloatArray(numBins);
    auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr);
    if (mod && result != nullptr) {
        float* res = new float[numBins];
        mod->getActiveResonances(res, numBins);
        env->SetFloatArrayRegion(result, 0, numBins, res);
        delete[] res;
    }
    return result;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXSharpness(JNIEnv *env, jobject thiz, jfloat sharpness) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setSharpness(sharpness);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setFftXLookahead(JNIEnv *env, jobject thiz, jfloat ms) {
    if (auto mod = resolveModule<FftX>(7, audioEngine ? audioEngine->getFftX() : nullptr)) {
        mod->setLookahead(ms);
    }
}

// ----------------------------------------------------------------------------
// Multiband Dynamics (FabFilter Pro-MB Style 3-Band Compressor & Expander)
// ----------------------------------------------------------------------------

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsCrossoverLowMid(JNIEnv *env, jobject thiz, jfloat freq) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setFreqLowMid(freq);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsCrossoverMidHigh(JNIEnv *env, jobject thiz, jfloat freq) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setFreqMidHigh(freq);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandMode(JNIEnv *env, jobject thiz, jint band, jint mode) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandMode(band, mode);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandThreshold(JNIEnv *env, jobject thiz, jint band, jfloat threshDb) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandThreshold(band, threshDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandRatio(JNIEnv *env, jobject thiz, jint band, jfloat ratio) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandRatio(band, ratio);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandRange(JNIEnv *env, jobject thiz, jint band, jfloat rangeDb) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandRange(band, rangeDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandAttack(JNIEnv *env, jobject thiz, jint band, jfloat attackMs) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandAttack(band, attackMs);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandRelease(JNIEnv *env, jobject thiz, jint band, jfloat releaseMs) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandRelease(band, releaseMs);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandGain(JNIEnv *env, jobject thiz, jint band, jfloat gainDb) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandGain(band, gainDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandKnee(JNIEnv *env, jobject thiz, jint band, jfloat kneeDb) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandKnee(band, kneeDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandBypass(JNIEnv *env, jobject thiz, jint band, jboolean bypass) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandBypass(band, bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandSolo(JNIEnv *env, jobject thiz, jint band, jboolean solo) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandSolo(band, solo == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsBandMute(JNIEnv *env, jobject thiz, jint band, jboolean mute) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandMute(band, mute == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsLookahead(JNIEnv *env, jobject thiz, jfloat ms, jboolean enabled) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setLookaheadMs(ms);
        mod->setLookaheadEnabled(enabled == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsStereoLink(JNIEnv *env, jobject thiz, jfloat link) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setStereoLink(link);
    }
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getMBDynamicsGainReduction(JNIEnv *env, jobject thiz, jint band) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        return mod->getGainReductionDb(band);
    }
    return 0.0f;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsPhaseMode(JNIEnv *env, jobject thiz, jint mode) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setPhaseMode(mode);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMBDynamicsAutoMakeup(JNIEnv *env, jobject thiz, jint band, jboolean enabled) {
    if (auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr)) {
        mod->setBandAutoMakeup(band, enabled == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getMBDynamicsTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto mod = resolveModule<MultibandDynamics>(8, audioEngine ? audioEngine->getMBDynamics() : nullptr);
    if (!mod || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len >= 6) {
        float temp[6];
        temp[0] = mod->getGainReductionDb(0);
        temp[1] = mod->getGainReductionDb(1);
        temp[2] = mod->getGainReductionDb(2);
        temp[3] = mod->getBandEnvelope(0);
        temp[4] = mod->getBandEnvelope(1);
        temp[5] = mod->getBandEnvelope(2);
        env->SetFloatArrayRegion(outTelemetry, 0, 6, temp);
    }
}

// === Transient Stereo Enhancer JNI Bridge ===

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSEBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSELowMidFreq(JNIEnv *env, jobject thiz, jfloat freq) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setLowMidFreq(freq);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSEMidHighFreq(JNIEnv *env, jobject thiz, jfloat freq) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setMidHighFreq(freq);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSECrossoverSlope(JNIEnv *env, jobject thiz, jint slope) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setCrossoverSlope(slope);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSESensitivity(JNIEnv *env, jobject thiz, jfloat sens) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setSensitivity(sens);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSEThreshold(JNIEnv *env, jobject thiz, jfloat thresh) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setThreshold(thresh);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSETransientDecay(JNIEnv *env, jobject thiz, jfloat ms) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setTransientDecay(ms);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSEBandWidth(JNIEnv *env, jobject thiz, jint band, jfloat width) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setBandWidth(band, width);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSEGlobalWidth(JNIEnv *env, jobject thiz, jfloat width) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setGlobalWidth(width);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSEPhaseSafetyThreshold(JNIEnv *env, jobject thiz, jfloat thresh) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setPhaseSafetyThreshold(thresh);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSEPhaseSafetyEnabled(JNIEnv *env, jobject thiz, jboolean enabled) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setPhaseSafetyEnabled(enabled == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSEBlend(JNIEnv *env, jobject thiz, jfloat blend) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        mod->setBlend(blend);
    }
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getTSEPhaseCorrelation(JNIEnv *env, jobject thiz) {
    if (auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr)) {
        return mod->getPhaseCorrelation();
    }
    return 1.0f;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getTSETelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto mod = resolveModule<TransientStereoEnhancer>(10, audioEngine ? audioEngine->getTransientStereoEnhancer() : nullptr);
    if (!mod || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len >= 5) {
        float temp[5];
        temp[0] = mod->getPhaseCorrelation();
        temp[1] = mod->getBandTransient(0);
        temp[2] = mod->getBandTransient(1);
        temp[3] = mod->getBandTransient(2);
        temp[4] = mod->getSafetyReduction();
        env->SetFloatArrayRegion(outTelemetry, 0, 5, temp);
    }
}

// Multi-track Mixer JNI
extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getTrackCount(JNIEnv *env, jobject thiz) {
    if (audioEngine) return audioEngine->getTrackCount();
    return 0;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_addTrack(JNIEnv *env, jobject thiz, jstring name) {
    if (!audioEngine) return -1;
    const char *nameStr = name ? env->GetStringUTFChars(name, nullptr) : "";
    int id = audioEngine->addTrack(nameStr ? nameStr : "");
    if (name) env->ReleaseStringUTFChars(name, nameStr);
    return id;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_removeTrack(JNIEnv *env, jobject thiz, jint index) {
    if (audioEngine) audioEngine->removeTrack(index);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_clearTracks(JNIEnv *env, jobject thiz) {
    if (audioEngine) audioEngine->clearTracks();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_loadTrackAudioFile(JNIEnv *env, jobject thiz, jint index, jstring path) {
    if (!audioEngine || !path) return JNI_FALSE;
    const char *pathStr = env->GetStringUTFChars(path, nullptr);
    if (!pathStr) return JNI_FALSE;
    bool success = audioEngine->loadTrackAudioFile(index, pathStr);
    env->ReleaseStringUTFChars(path, pathStr);
    return success ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTrackVolume(JNIEnv *env, jobject thiz, jint index, jfloat volume) {
    if (audioEngine) audioEngine->setTrackVolume(index, volume);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTrackPan(JNIEnv *env, jobject thiz, jint index, jfloat pan) {
    if (audioEngine) audioEngine->setTrackPan(index, pan);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTrackMute(JNIEnv *env, jobject thiz, jint index, jboolean mute) {
    if (audioEngine) audioEngine->setTrackMute(index, mute);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTrackSolo(JNIEnv *env, jobject thiz, jint index, jboolean solo) {
    if (audioEngine) audioEngine->setTrackSolo(index, solo);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTrackPosition(JNIEnv *env, jobject thiz, jint index, jfloat progress) {
    if (audioEngine) audioEngine->setTrackPosition(index, progress);
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getTrackPosition(JNIEnv *env, jobject thiz, jint index) {
    if (audioEngine) return audioEngine->getTrackPosition(index);
    return 0.0f;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setTrackLoop(JNIEnv *env, jobject thiz, jint index, jboolean loop) {
    if (audioEngine) audioEngine->setTrackLoop(index, loop);
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_example_DspNative_getTrackPeaks(JNIEnv *env, jobject thiz, jint index) {
    jfloatArray result = env->NewFloatArray(2);
    if (!result) return nullptr;
    float peaks[2] = {0.0f, 0.0f};
    if (audioEngine) {
        audioEngine->getTrackPeaks(index, &peaks[0], &peaks[1]);
    }
    env->SetFloatArrayRegion(result, 0, 2, peaks);
    return result;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_getTrackPeaksInto(JNIEnv *env, jobject thiz, jint index, jfloatArray outPeaks) {
    if (!outPeaks) return JNI_FALSE;
    if (audioEngine) {
        float peaks[2] = {0.0f, 0.0f};
        audioEngine->getTrackPeaks(index, &peaks[0], &peaks[1]);
        env->SetFloatArrayRegion(outPeaks, 0, 2, peaks);
        return JNI_TRUE;
    }
    return JNI_FALSE;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_example_DspNative_getTrackWaveform(JNIEnv *env, jobject thiz, jint index, jint numPoints) {
    if (numPoints <= 0) return env->NewFloatArray(0);
    jfloatArray result = env->NewFloatArray(numPoints);
    if (!result) return nullptr;
    std::vector<float> buffer(numPoints, 0.0f);
    if (audioEngine) {
        audioEngine->getTrackWaveform(index, buffer.data(), numPoints);
    }
    env->SetFloatArrayRegion(result, 0, numPoints, buffer.data());
    return result;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_example_DspNative_getTrackWaveformDetail(JNIEnv *env, jobject thiz, jint index, jint numPoints) {
    if (numPoints <= 0) return env->NewFloatArray(0);
    int totalElements = numPoints * 3;
    jfloatArray result = env->NewFloatArray(totalElements);
    if (!result) return nullptr;
    std::vector<float> minBuffer(numPoints, 0.0f);
    std::vector<float> maxBuffer(numPoints, 0.0f);
    std::vector<float> rmsBuffer(numPoints, 0.0f);
    if (audioEngine) {
        audioEngine->getTrackWaveformDetail(index, minBuffer.data(), maxBuffer.data(), rmsBuffer.data(), numPoints);
    }
    std::vector<float> combined(totalElements, 0.0f);
    for (int i = 0; i < numPoints; ++i) {
        combined[i * 3 + 0] = minBuffer[i];
        combined[i * 3 + 1] = maxBuffer[i];
        combined[i * 3 + 2] = rmsBuffer[i];
    }
    env->SetFloatArrayRegion(result, 0, totalElements, combined.data());
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getTrackRgbWaveformWindowInto(
        JNIEnv *env, jobject thiz,
        jint index, jfloat startRatio, jfloat endRatio,
        jfloatArray outData, jint numBuckets) {
    if (!audioEngine || !outData || numBuckets <= 0) return 0;
    const jsize arrLen = env->GetArrayLength(outData);
    const jint safeBuckets = std::min(numBuckets, arrLen / 6);
    if (safeBuckets <= 0) return 0;
    std::vector<float> buf(static_cast<size_t>(safeBuckets) * 6, 0.0f);
    const int written = audioEngine->getTrackRgbWaveformWindow(index, startRatio, endRatio, buf.data(), safeBuckets);
    env->SetFloatArrayRegion(outData, 0, safeBuckets * 6, buf.data());
    return written;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getTrackOscilloscopeWindowInto(
        JNIEnv *env, jobject thiz,
        jint index, jfloat centerRatio, jint windowSamples,
        jfloatArray outData) {
    if (!audioEngine || !outData || windowSamples <= 0) return 0;
    const jsize arrLen = env->GetArrayLength(outData);
    const jint safeSamples = std::min(windowSamples, arrLen / 4);
    if (safeSamples <= 0) return 0;
    std::vector<float> buf(static_cast<size_t>(safeSamples) * 4, 0.0f);
    const int written = audioEngine->getTrackOscilloscopeWindow(index, centerRatio, safeSamples, buf.data());
    if (written > 0) {
        env->SetFloatArrayRegion(outData, 0, std::min(written, safeSamples) * 4, buf.data());
    }
    return written;
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getTotalDurationSeconds(JNIEnv *env, jobject thiz) {
    if (audioEngine) {
        return audioEngine->getTotalDurationSeconds();
    }
    return 0.0f;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_example_DspNative_getTotalAudioFrames(JNIEnv *env, jobject thiz) {
    if (audioEngine) {
        return static_cast<jlong>(audioEngine->getTotalAudioFrames());
    }
    return 0L;
}

// ----------------------------------------------------------------------------
// Smart Sidechain Matrix (3 Routing Modes: Volume, Multiband, Spectral)
// ----------------------------------------------------------------------------

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainConfig(
        JNIEnv *env, jobject thiz,
        jint moduleId, jboolean enabled, jint sourceTrack, jint mode,
        jfloat thresholdDb, jfloat amount, jfloat ratio,
        jfloat attackMs, jfloat releaseMs,
        jfloat lowCrossover, jfloat highCrossover, jint targetBand,
        jfloat spectralSensitivity, jfloat spectralSharpness, jboolean listen) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) {
            sc->setEnabled(enabled == JNI_TRUE);
            sc->setSourceTrack(sourceTrack);
            sc->setMode(mode);
            sc->setThresholdDb(thresholdDb);
            sc->setAmount(amount);
            sc->setRatio(ratio);
            sc->setAttackMs(attackMs);
            sc->setReleaseMs(releaseMs);
            sc->setLowCrossover(lowCrossover);
            sc->setHighCrossover(highCrossover);
            sc->setTargetBand(targetBand);
            sc->setSpectralSensitivity(spectralSensitivity);
            sc->setSpectralSharpness(spectralSharpness);
            sc->setListen(listen == JNI_TRUE);
        }
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainEnabled(JNIEnv *env, jobject thiz, jint moduleId, jboolean enabled) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setEnabled(enabled == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainSource(JNIEnv *env, jobject thiz, jint moduleId, jint sourceTrack) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setSourceTrack(sourceTrack);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainMode(JNIEnv *env, jobject thiz, jint moduleId, jint mode) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setMode(mode);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainThreshold(JNIEnv *env, jobject thiz, jint moduleId, jfloat threshDb) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setThresholdDb(threshDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainAmount(JNIEnv *env, jobject thiz, jint moduleId, jfloat amount) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setAmount(amount);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainRatio(JNIEnv *env, jobject thiz, jint moduleId, jfloat ratio) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setRatio(ratio);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainAttack(JNIEnv *env, jobject thiz, jint moduleId, jfloat attackMs) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setAttackMs(attackMs);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainRelease(JNIEnv *env, jobject thiz, jint moduleId, jfloat releaseMs) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setReleaseMs(releaseMs);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainCrossovers(JNIEnv *env, jobject thiz, jint moduleId, jfloat lowCross, jfloat highCross) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) {
            sc->setLowCrossover(lowCross);
            sc->setHighCrossover(highCross);
        }
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainTargetBand(JNIEnv *env, jobject thiz, jint moduleId, jint targetBand) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setTargetBand(targetBand);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainSpectralParams(JNIEnv *env, jobject thiz, jint moduleId, jfloat sens, jfloat sharpness) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) {
            sc->setSpectralSensitivity(sens);
            sc->setSpectralSharpness(sharpness);
        }
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSidechainListen(JNIEnv *env, jobject thiz, jint moduleId, jboolean listen) {
    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getOrCreateSidechain(moduleId);
        if (sc) sc->setListen(listen == JNI_TRUE);
    }
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_getSidechainTelemetry(JNIEnv *env, jobject thiz, jint moduleId, jfloatArray outTelemetry) {
    if (!outTelemetry) return JNI_FALSE;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 13) return JNI_FALSE;

    if (audioEngine && audioEngine->getSidechainMatrix()) {
        auto sc = audioEngine->getSidechainMatrix()->getSidechain(moduleId);
        if (sc) {
            float tele[13] = {0.0f};
            tele[0] = sc->getGainReductionDb();
            tele[1] = sc->getScInputLevel();
            tele[2] = sc->getBandLowGR();
            tele[3] = sc->getBandMidGR();
            tele[4] = sc->getBandHighGR();
            sc->getSpectralGR(&tele[5]); // 8 bins: indices 5 to 12
            env->SetFloatArrayRegion(outTelemetry, 0, 13, tele);
            return JNI_TRUE;
        }
    }
    return JNI_FALSE;
}

// === Montarbo DSP Pro / Multiband Lo-Fi Processor JNI Bridge ===

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMultibandBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMultibandCrossover(JNIEnv *env, jobject thiz, jfloat lowMidHz, jfloat midHighHz) {
    if (auto mod = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        mod->setCrossover(lowMidHz, midHighHz);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMultibandBandParams(
    JNIEnv *env, jobject thiz,
    jint band,
    jfloat satIntensity,
    jfloat granularAmount,
    jfloat crunchDrive,
    jfloat mix,
    jboolean bypass
) {
    if (auto mb = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        BandProcessor* bp = nullptr;
        if (band == 0) bp = &mb->getLowBand();
        else if (band == 1) bp = &mb->getMidBand();
        else if (band == 2) bp = &mb->getHighBand();

        if (bp) {
            bp->setDrive(satIntensity);
            bp->setGranularAmount(granularAmount);
            bp->setCrunchDrive(crunchDrive);
            bp->setMix(mix);
            bp->setBypass(bypass == JNI_TRUE);
        }
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMultibandLimiterParams(
    JNIEnv *env, jobject thiz,
    jfloat ceilingDb,
    jfloat releaseMs,
    jboolean enabled
) {
    if (auto mb = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        mb->setLimiterCeiling(ceilingDb);
        mb->setLimiterRelease(releaseMs);
        mb->setEnableLimiter(enabled == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMultibandMasterMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto mb = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        mb->setMasterDryWet(mix);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMultibandCrossoverMode(JNIEnv *env, jobject thiz, jint mode) {
    if (auto mb = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        mb->setCrossoverMode(mode);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMultibandLookahead(JNIEnv *env, jobject thiz, jfloat lookaheadMs) {
    if (auto mb = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        mb->setLookaheadMs(lookaheadMs);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMultibandBandFull(
    JNIEnv *env, jobject thiz,
    jint band,
    jint satType,
    jfloat drive,
    jfloat threshDb,
    jfloat ratio,
    jfloat attackMs,
    jfloat releaseMs,
    jfloat mix,
    jboolean bypass,
    jboolean mute,
    jboolean solo
) {
    if (auto mb = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        if (band >= 0 && band < 3) {
            auto& bp = mb->getBand(band);
            bp.setSaturationType(satType);
            bp.setDrive(drive);
            bp.setThresholdDb(threshDb);
            bp.setRatio(ratio);
            bp.setAttackMs(attackMs);
            bp.setReleaseMs(releaseMs);
            bp.setMix(mix);
            bp.setBypass(bypass == JNI_TRUE);
            bp.setMute(mute == JNI_TRUE);
            bp.setSolo(solo == JNI_TRUE);
        }
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setMultibandBandTape(
    JNIEnv *env, jobject thiz,
    jint band,
    jfloat tapeColor,
    jint reelSpeed
) {
    if (auto mb = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        if (band >= 0 && band < 3) {
            auto& bp = mb->getBand(band);
            bp.setTapeColor(tapeColor);
            bp.setReelSpeed(reelSpeed);
        }
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getMultibandTelemetry(
    JNIEnv *env, jobject thiz,
    jfloatArray outTelemetry
) {
    if (!outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 4) return;
    float tmp[4] = {0.0f, 0.0f, 0.0f, 0.0f};
    if (auto mb = resolveModule<MultibandProcessor>(11, audioEngine ? audioEngine->getMultibandProcessor() : nullptr)) {
        mb->getTelemetry(tmp);
    }
    env->SetFloatArrayRegion(outTelemetry, 0, 4, tmp);
}

// ==========================================
// IR CONVOLVER (Zero-Latency Partitioned FFT Convolver)
// ==========================================

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverGain(JNIEnv *env, jobject thiz, jfloat gainDb) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setGainDb(gainDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverNormalize(JNIEnv *env, jobject thiz, jboolean normalize) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setNormalization(normalize == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverMinPhase(JNIEnv *env, jobject thiz, jboolean minPhase) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setMinimumPhase(minPhase == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverChannelDelay(JNIEnv *env, jobject thiz, jfloat delayLMs, jfloat delayRMs) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setChannelDelay(delayLMs, delayRMs);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverMode(JNIEnv *env, jobject thiz, jint mode) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setMode(mode);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_resetIrConvolverOriginalMode(JNIEnv *env, jobject thiz) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setOriginalMode();
    }
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_loadIrFromFile(JNIEnv *env, jobject thiz, jstring path) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    if (!mod || !path) return JNI_FALSE;
    const char *pathStr = env->GetStringUTFChars(path, nullptr);
    if (!pathStr) return JNI_FALSE;
    bool result = mod->loadFromFile(pathStr);
    env->ReleaseStringUTFChars(path, pathStr);
    return result ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_loadTrueStereoIrFromFiles(JNIEnv *env, jobject thiz, jstring path1, jstring path2) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    if (!mod || !path1 || !path2) return JNI_FALSE;
    const char *p1 = env->GetStringUTFChars(path1, nullptr);
    const char *p2 = env->GetStringUTFChars(path2, nullptr);
    bool result = false;
    if (p1 && p2) {
        result = mod->loadTrueStereoFromFiles(p1, p2);
    }
    if (p1) env->ReleaseStringUTFChars(path1, p1);
    if (p2) env->ReleaseStringUTFChars(path2, p2);
    return result ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_loadIrFromBuffer(
    JNIEnv *env, jobject thiz,
    jfloatArray samplesL,
    jfloatArray samplesR,
    jfloatArray samplesRL,
    jfloatArray samplesRR,
    jint length,
    jint sampleRate,
    jint channels,
    jboolean isTrueStereo,
    jstring name
) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    if (!mod || !samplesL || length <= 0 || env->GetArrayLength(samplesL) < length) return JNI_FALSE;

    std::vector<float> vecL(length);
    env->GetFloatArrayRegion(samplesL, 0, length, vecL.data());

    std::vector<float> vecR;
    if (samplesR && env->GetArrayLength(samplesR) >= length) {
        vecR.resize(length);
        env->GetFloatArrayRegion(samplesR, 0, length, vecR.data());
    }

    std::vector<float> vecRL;
    if (samplesRL && env->GetArrayLength(samplesRL) >= length) {
        vecRL.resize(length);
        env->GetFloatArrayRegion(samplesRL, 0, length, vecRL.data());
    }

    std::vector<float> vecRR;
    if (samplesRR && env->GetArrayLength(samplesRR) >= length) {
        vecRR.resize(length);
        env->GetFloatArrayRegion(samplesRR, 0, length, vecRR.data());
    }

    std::string nameStr = "Impulse Response";
    if (name) {
        const char* n = env->GetStringUTFChars(name, nullptr);
        if (n) {
            nameStr = n;
            env->ReleaseStringUTFChars(name, n);
        }
    }

    bool result = mod->loadImpulseResponse(
        vecL, vecR, vecRL, vecRR, length, sampleRate, channels, isTrueStereo == JNI_TRUE, nameStr
    );
    return result ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getIrWaveformData(
    JNIEnv *env, jobject thiz,
    jfloatArray outMinPeaks,
    jfloatArray outMaxPeaks,
    jint numPoints
) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    if (!mod || !outMinPeaks || !outMaxPeaks || numPoints <= 0) return 0;
    std::vector<float> minP(numPoints, 0.0f);
    std::vector<float> maxP(numPoints, 0.0f);
    int count = mod->getWaveformData(minP.data(), maxP.data(), numPoints);
    if (count > 0) {
        env->SetFloatArrayRegion(outMinPeaks, 0, count, minP.data());
        env->SetFloatArrayRegion(outMaxPeaks, 0, count, maxP.data());
    }
    return count;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getIrTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    if (!mod || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 6) return;
    std::vector<float> tele(len, 0.0f);
    mod->getTelemetry(tele.data(), len);
    env->SetFloatArrayRegion(outTelemetry, 0, len, tele.data());
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getIrAcousticEqCurve(JNIEnv *env, jobject thiz, jfloatArray outCurve, jint numBins) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    if (!mod || !outCurve || numBins <= 0) return 0;
    jsize len = env->GetArrayLength(outCurve);
    int count = std::min(static_cast<int>(len), numBins);
    std::vector<float> curve(count, 0.0f);
    int res = mod->getAcousticEqCurve(curve.data(), count);
    if (res > 0) {
        env->SetFloatArrayRegion(outCurve, 0, res, curve.data());
    }
    return res;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_DspNative_getIrLoadedName(JNIEnv *env, jobject thiz) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    if (!mod) {
        return env->NewStringUTF("None");
    }
    std::string name = mod->getLoadedIrName();
    return env->NewStringUTF(name.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverOptimizationMode(JNIEnv *env, jobject thiz, jint mode) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setOptimizationMode(static_cast<IROptimizationMode>(mode));
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverAdvancedWaveConfig(
    JNIEnv *env, jobject thiz,
    jfloat gainTrimDb,
    jfloat highPassFreq,
    jfloat lowPassFreq,
    jboolean invertPhase,
    jfloat timeTaperMs,
    jfloat maxTailMs
) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        AdvancedWaveConfig cfg;
        cfg.gainTrimDb = gainTrimDb;
        cfg.highPassFreq = highPassFreq;
        cfg.lowPassFreq = lowPassFreq;
        cfg.invertPhase = (invertPhase == JNI_TRUE);
        cfg.timeTaperMs = timeTaperMs;
        cfg.maxTailMs = maxTailMs;
        mod->setAdvancedWaveConfig(cfg);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverSaturationDrive(JNIEnv *env, jobject thiz, jfloat drive) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setSaturationDrive(drive);
    }
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getIrConvolverSaturationDrive(JNIEnv *env, jobject thiz) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    return mod ? mod->getSaturationDrive() : 1.25f;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIrConvolverDryWetMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr)) {
        mod->setDryWetMix(mix);
    }
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getIrConvolverDryWetMix(JNIEnv *env, jobject thiz) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    return mod ? mod->getDryWetMix() : 1.0f;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_loadNonLinearIrFile(JNIEnv *env, jobject thiz, jstring path) {
    auto mod = resolveModule<IrConvolver>(12, audioEngine ? audioEngine->getIrConvolver() : nullptr);
    if (!mod || !path) return JNI_FALSE;
    const char *pathStr = env->GetStringUTFChars(path, nullptr);
    if (!pathStr) return JNI_FALSE;
    bool result = mod->loadImpulseFile(pathStr);
    env->ReleaseStringUTFChars(path, pathStr);
    return result ? JNI_TRUE : JNI_FALSE;
}

// ==========================================
// PRISMATIC SPECTRAL DYNAMICS JNI BINDINGS
// ==========================================
extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setBypass(bypass);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticCrossovers(JNIEnv *env, jobject thiz, jfloat lowMidHz, jfloat midHighHz) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setCrossovers(lowMidHz, midHighHz);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticBandParams(
    JNIEnv *env, jobject thiz,
    jint bandIdx,
    jfloat thresh,
    jfloat ratio,
    jfloat attackMs,
    jfloat releaseMs,
    jfloat expandRatio,
    jfloat limitThresh
) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setBandParams(bandIdx, thresh, ratio, attackMs, releaseMs, expandRatio, limitThresh);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setMix(mix);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticOutputGain(JNIEnv *env, jobject thiz, jfloat gainDb) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setOutputGainDb(gainDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_triggerPrismaticCapture(JNIEnv *env, jobject thiz) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->triggerCaptureTarget();
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_resetPrismaticTarget(JNIEnv *env, jobject thiz) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->resetTargetProfile();
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getPrismaticSpectrumData(
    JNIEnv *env, jobject thiz,
    jfloatArray outCurrentMag,
    jfloatArray outTargetProfile,
    jfloatArray outGainCurve
) {
    auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr);
    if (!mod) return;
    if (!outCurrentMag || !outTargetProfile || !outGainCurve) return;

    jsize len = std::min({
        env->GetArrayLength(outCurrentMag),
        env->GetArrayLength(outTargetProfile),
        env->GetArrayLength(outGainCurve)
    });
    if (len <= 0) return;

    std::vector<float> curMag(len, 0.0f);
    std::vector<float> tgtMag(len, 0.0f);
    std::vector<float> gnCrv(len, 0.0f);

    mod->getSpectrumData(curMag.data(), tgtMag.data(), gnCrv.data(), len);

    env->SetFloatArrayRegion(outCurrentMag, 0, len, curMag.data());
    env->SetFloatArrayRegion(outTargetProfile, 0, len, tgtMag.data());
    env->SetFloatArrayRegion(outGainCurve, 0, len, gnCrv.data());
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getPrismaticTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr);
    if (!mod || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 6) return;

    std::vector<float> tele(len, 0.0f);
    mod->getTelemetry(tele.data(), len);
    env->SetFloatArrayRegion(outTelemetry, 0, len, tele.data());
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticGlobalParams(
    JNIEnv *env, jobject thiz,
    jfloat thresholdDb,
    jfloat ratio,
    jfloat attackMs,
    jfloat releaseMs,
    jfloat kneeDb,
    jfloat dryWet,
    jfloat limiterDb,
    jboolean limiterOn,
    jfloat outGainDb,
    jfloat lfTiming,
    jfloat hfTiming,
    jint mode,
    jint sidechainMode
) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setGlobalV3Params(
            thresholdDb, ratio, attackMs, releaseMs, kneeDb, dryWet,
            limiterDb, limiterOn, outGainDb, lfTiming, hfTiming, mode, sidechainMode
        );
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticBandFilter(
    JNIEnv *env, jobject thiz,
    jint bandIdx,
    jfloat freqHz,
    jfloat threshOffsetDb,
    jfloat qFactor,
    jboolean active
) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setBandFilter(bandIdx, freqHz, threshOffsetDb, qFactor, active);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticZeroLatency(JNIEnv *env, jobject thiz, jboolean zeroLatency) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setZeroLatency(zeroLatency);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticTargetProfile(JNIEnv *env, jobject thiz, jfloatArray targetBins) {
    auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr);
    if (!mod || !targetBins) return;
    jsize len = env->GetArrayLength(targetBins);
    if (len <= 0) return;

    std::vector<float> bins(len);
    env->GetFloatArrayRegion(targetBins, 0, len, bins.data());
    mod->setTargetProfileDirect(bins.data(), len);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticContinuousCapture(JNIEnv *env, jobject thiz, jboolean active) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setContinuousCapture(active);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticFFTResolution(JNIEnv *env, jobject thiz, jint windowSize) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setFFTResolution(windowSize);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPrismaticOversampleFactor(JNIEnv *env, jobject thiz, jint factor) {
    if (auto mod = resolveModule<PrismaticDyn>(13, audioEngine ? audioEngine->getPrismaticDyn() : nullptr)) {
        mod->setOversampleFactor(factor);
    }
}

// ============================================================================
// NEURAL TRANSIENT TEXTURE NATIVE JNI
// ============================================================================
extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setBypass(bypass);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientGains(JNIEnv *env, jobject thiz, jfloat inGain, jfloat outGain) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setInputGainDb(inGain);
        mod->setOutputGainDb(outGain);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientLookahead(JNIEnv *env, jobject thiz, jfloat ms, jint fftSize) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setLookaheadMs(ms);
        mod->setFftSize(fftSize);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientSensitivity(JNIEnv *env, jobject thiz, jfloat sens) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setSensitivity(sens);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientSpectralTarget(JNIEnv *env, jobject thiz, jfloat lowHz, jfloat highHz, jboolean enabled) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setSpectralTarget(lowHz, highHz, enabled);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientSoftMode(JNIEnv *env, jobject thiz, jboolean enabled, jfloat amount) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setSoftMode(enabled, amount);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientPunchMode(JNIEnv *env, jobject thiz, jboolean enabled, jfloat amount) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setPunchMode(enabled, amount);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientTextureMode(JNIEnv *env, jobject thiz, jboolean enabled, jfloat amount, jfloat density, jfloat character) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setTextureMode(enabled, amount, density, character);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientSaturateMode(JNIEnv *env, jobject thiz, jboolean enabled, jint model, jfloat drive, jfloat mix) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setSaturateMode(enabled, model, drive, mix);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientLimiter(JNIEnv *env, jobject thiz, jboolean enabled) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setLimiterSafeguard(enabled);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientForceTestMode(JNIEnv *env, jobject thiz, jboolean enabled) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setForceTestMode(enabled);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientWetMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setWetMix(mix);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientDeltaMode(JNIEnv *env, jobject thiz, jboolean enabled) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setDeltaMode(enabled);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientOversampling(JNIEnv *env, jobject thiz, jint factor) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        mod->setOversampling(factor);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientConfig(
    JNIEnv *env, jobject thiz,
    jboolean bypass, jfloat inGain, jfloat outGain,
    jfloat lookaheadMs, jint fftSize, jfloat sensitivity,
    jfloat targetLow, jfloat targetHigh, jboolean targetEnabled,
    jboolean softEnabled, jfloat softAmount,
    jboolean punchEnabled, jfloat punchAmount,
    jboolean textureEnabled, jfloat textureAmount, jfloat textureDensity, jfloat textureCharacter,
    jboolean satEnabled, jint satModel, jfloat satDrive, jfloat satMix,
    jboolean limiter, jboolean forceTest, jfloat wetMix, jint oversample, jboolean deltaMode) {
    if (auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr)) {
        NeuralTransientTextureModule::Config c;
        c.bypass = bypass;
        c.inputGainDb = inGain;
        c.outputGainDb = outGain;
        c.lookaheadMs = lookaheadMs;
        c.fftSize = fftSize;
        c.sensitivity = sensitivity;
        c.targetLowHz = targetLow;
        c.targetHighHz = targetHigh;
        c.targetEnabled = targetEnabled;
        c.softEnabled = softEnabled;
        c.softAmount = softAmount;
        c.punchEnabled = punchEnabled;
        c.punchAmount = punchAmount;
        c.textureEnabled = textureEnabled;
        c.textureAmount = textureAmount;
        c.textureDensity = textureDensity;
        c.textureCharacter = textureCharacter;
        c.saturateEnabled = satEnabled;
        c.saturateModel = satModel;
        c.saturateDrive = satDrive;
        c.saturateMix = satMix;
        c.limiterSafeguard = limiter;
        c.forceTestMode = forceTest;
        c.wetMix = wetMix;
        c.oversampleFactor = oversample;
        c.deltaMode = deltaMode;
        mod->setConfig(c);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setNeuralTransientConfigArray(JNIEnv *env, jobject thiz, jfloatArray configArray) {
    auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr);
    if (!mod || !configArray) return;
    jsize len = env->GetArrayLength(configArray);
    if (len < 24) return;
    jfloat *data = env->GetFloatArrayElements(configArray, nullptr);
    if (data) {
        NeuralTransientTextureModule::Config c;
        c.bypass = data[0] > 0.5f;
        c.inputGainDb = data[1];
        c.outputGainDb = data[2];
        c.lookaheadMs = data[3];
        c.fftSize = static_cast<int>(data[4]);
        c.sensitivity = data[5];
        c.targetLowHz = data[6];
        c.targetHighHz = data[7];
        c.targetEnabled = data[8] > 0.5f;
        c.softEnabled = data[9] > 0.5f;
        c.softAmount = data[10];
        c.punchEnabled = data[11] > 0.5f;
        c.punchAmount = data[12];
        c.textureEnabled = data[13] > 0.5f;
        c.textureAmount = data[14];
        c.textureDensity = data[15];
        c.textureCharacter = data[16];
        c.saturateEnabled = data[17] > 0.5f;
        c.saturateModel = static_cast<int>(data[18]);
        c.saturateDrive = data[19];
        c.saturateMix = data[20];
        c.limiterSafeguard = data[21] > 0.5f;
        c.forceTestMode = data[22] > 0.5f;
        c.wetMix = data[23];
        if (len >= 25) c.oversampleFactor = static_cast<int>(data[24]);
        mod->setConfig(c);
        env->ReleaseFloatArrayElements(configArray, data, JNI_ABORT);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getNeuralTransientTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr);
    if (!mod || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 16) return;
    jfloat *data = env->GetFloatArrayElements(outTelemetry, nullptr);
    if (data) {
        NeuralTransientTextureModule::TelemetryData t;
        mod->getTelemetry(t);
        data[0] = t.peakEnergy;
        data[1] = t.attackSpeed;
        data[2] = t.transientDensity;
        data[3] = t.spectralBalance;
        data[4] = t.frequencyFocus;
        data[5] = t.crestFactor;
        data[6] = t.rmsEnergy;
        data[7] = t.spectralCentroid;
        data[8] = t.spectralFlux;
        data[9] = static_cast<float>(t.detectedAttack);
        data[10] = static_cast<float>(t.detectedProfile);
        data[11] = t.neuralPunch;
        data[12] = t.neuralSoften;
        data[13] = t.neuralTexture;
        data[14] = t.neuralSat;
        data[15] = t.transientActivity;
        if (len >= 24) {
            data[16] = t.inputRMS;
            data[17] = t.outputRMS;
            data[18] = t.fftActivity;
            data[19] = static_cast<float>(t.transientCount);
            data[20] = t.neuralActivity;
            data[21] = static_cast<float>(t.dspRoutingStatus);
            data[22] = t.forceTestModeActive ? 1.0f : 0.0f;
            data[23] = t.wetDryMix;
        }
        if (len >= 25) {
            data[24] = t.deltaModeActive ? 1.0f : 0.0f;
        }
        env->ReleaseFloatArrayElements(outTelemetry, data, 0);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getNeuralTransientSpectrum(JNIEnv *env, jobject thiz, jfloatArray outSpectrum) {
    auto mod = resolveModule<NeuralTransientTextureModule>(15, audioEngine ? audioEngine->getNeuralTransient() : nullptr);
    if (!mod || !outSpectrum) return;
    jsize len = env->GetArrayLength(outSpectrum);
    jfloat *data = env->GetFloatArrayElements(outSpectrum, nullptr);
    if (data) {
        mod->getSpectrum(data, len);
        env->ReleaseFloatArrayElements(outSpectrum, data, 0);
    }
}

// ========================================================================
// SPIFF TEXTURE - SPECTRAL TRANSIENT PROCESSOR JNI BINDINGS
// ========================================================================
extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setBypass(bypass);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureModoProcessamento(JNIEnv *env, jobject thiz, jint modo) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setModoProcessamento(static_cast<SpiffTextureModule::ModoProcessamento>(modo));
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureModoOperacao(JNIEnv *env, jobject thiz, jint modo) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setModoOperacao(static_cast<SpiffTextureModule::ModoOperacao>(modo));
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureModoAudicao(JNIEnv *env, jobject thiz, jint modo) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setModoAudicao(static_cast<SpiffTextureModule::ModoAudicao>(modo));
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureLookahead(JNIEnv *env, jobject thiz, jint amostras) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setLookaheadAmostras(amostras);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureProfundidade(JNIEnv *env, jobject thiz, jfloat profundidade) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setProfundidade(profundidade);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureSensibilidade(JNIEnv *env, jobject thiz, jfloat sensibilidade) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setSensibilidadeBase(sensibilidade);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureAtaqueDecaimento(JNIEnv *env, jobject thiz, jfloat ataqueDecaimento) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setAtaqueDecaimento(ataqueDecaimento);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureModoSmart(JNIEnv *env, jobject thiz, jboolean ativo) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setModoSmartAtivo(ativo);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setSpiffTextureFrequencyCut(JNIEnv *env, jobject thiz, jfloat lowHz, jfloat highHz) {
    if (auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr)) {
        mod->setLowCutHz(lowHz);
        mod->setHighCutHz(highHz);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getSpiffTextureTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr);
    if (!mod || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 10) return;
    jfloat *data = env->GetFloatArrayElements(outTelemetry, nullptr);
    if (data) {
        SpiffTextureModule::TelemetryData t;
        mod->getTelemetry(t);
        data[0] = t.peakActivity;
        data[1] = t.spectralFlux;
        data[2] = t.currentThreshold;
        data[3] = static_cast<float>(t.activeBands);
        data[4] = t.meanGainFactor;
        data[5] = t.inputRms;
        data[6] = t.outputRms;
        data[7] = static_cast<float>(t.fftSize);
        data[8] = static_cast<float>(t.operationMode);
        data[9] = static_cast<float>(t.auditionMode);
        env->ReleaseFloatArrayElements(outTelemetry, data, 0);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getSpiffTextureCurve(JNIEnv *env, jobject thiz, jfloatArray outCurve) {
    auto mod = resolveModule<SpiffTextureModule>(16, audioEngine ? audioEngine->getSpiffTexture() : nullptr);
    if (!mod || !outCurve) return;
    jsize len = env->GetArrayLength(outCurve);
    jfloat *data = env->GetFloatArrayElements(outCurve, nullptr);
    if (data) {
        mod->getSpectralCurve(data, len);
        env->ReleaseFloatArrayElements(outCurve, data, 0);
    }
}

// =========================================================================
// VULF COMPRESSOR (GOODHERTZ / SP-303 VINYL SIM DSP) JNI BINDINGS
// =========================================================================

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setBypass(bypass);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorComp(JNIEnv *env, jobject thiz, jfloat comp) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setComp(comp);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorSpeed(JNIEnv *env, jobject thiz, jfloat speed) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setSpeed(speed);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setMix(mix);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorCrunch(JNIEnv *env, jobject thiz, jfloat crunch) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setCrunch(crunch);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorWow(JNIEnv *env, jobject thiz, jfloat wow) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setWow(wow);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorFlutter(JNIEnv *env, jobject thiz, jfloat flutter) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setFlutter(flutter);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorNoise(JNIEnv *env, jobject thiz, jfloat noise) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setNoise(noise);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorNoiseMode(JNIEnv *env, jobject thiz, jint mode) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setNoiseMode(mode);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorNoiseDuck(JNIEnv *env, jobject thiz, jfloat duck) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setNoiseDuck(duck);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorLoss(JNIEnv *env, jobject thiz, jfloat loss) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setLoss(loss);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorHighCut(JNIEnv *env, jobject thiz, jfloat hz) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setHighCut(hz);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorLowCut(JNIEnv *env, jobject thiz, jfloat hz) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setLowCut(hz);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorSidechainHpf(JNIEnv *env, jobject thiz, jfloat hz) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setSidechainHpf(hz);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorStereoLink(JNIEnv *env, jobject thiz, jfloat link) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setStereoLink(link);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorOutGainDb(JNIEnv *env, jobject thiz, jfloat gainDb) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setOutGainDb(gainDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorOversampling(JNIEnv *env, jobject thiz, jint factor) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setOversampling(factor);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorAnalogWarmth(JNIEnv *env, jobject thiz, jfloat warmth) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setAnalogWarmth(warmth);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setVulfCompressorAllParams(
    JNIEnv *env, jobject thiz,
    jfloat comp, jfloat speed, jfloat mix, jfloat crunch,
    jfloat wow, jfloat flutter, jfloat noise, jint noiseMode, jfloat noiseDuck,
    jfloat loss, jfloat highCut, jfloat lowCut, jfloat sidechainHpf,
    jfloat stereoLink, jfloat outGainDb, jint oversampling, jfloat analogWarmth
) {
    if (auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr)) {
        v->setComp(comp);
        v->setSpeed(speed);
        v->setMix(mix);
        v->setCrunch(crunch);
        v->setWow(wow);
        v->setFlutter(flutter);
        v->setNoise(noise);
        v->setNoiseMode(noiseMode);
        v->setNoiseDuck(noiseDuck);
        v->setLoss(loss);
        v->setHighCut(highCut);
        v->setLowCut(lowCut);
        v->setSidechainHpf(sidechainHpf);
        v->setStereoLink(stereoLink);
        v->setOutGainDb(outGainDb);
        v->setOversampling(oversampling);
        v->setAnalogWarmth(analogWarmth);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getVulfCompressorTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr);
    if (!v || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 12) return;
    jfloat *data = env->GetFloatArrayElements(outTelemetry, nullptr);
    if (data) {
        VulfCompressorModule::TelemetryData t;
        v->getTelemetry(t);
        data[0] = t.gainReductionDb;
        data[1] = t.inputPeakL;
        data[2] = t.inputPeakR;
        data[3] = t.outputPeakL;
        data[4] = t.outputPeakR;
        data[5] = t.inputRms;
        data[6] = t.outputRms;
        data[7] = t.wowOffsetL;
        data[8] = t.wowOffsetR;
        data[9] = t.flutterOffset;
        data[10] = t.crunchHarmonics;
        data[11] = t.noiseFloor;
        if (len >= 14) {
            data[12] = t.sidechainLevelDb;
            data[13] = t.sidechainTriggerIntensity;
        }
        env->ReleaseFloatArrayElements(outTelemetry, data, 0);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getVulfCompressorCurve(JNIEnv *env, jobject thiz, jfloatArray outCurve) {
    auto v = resolveModule<VulfCompressorModule>(17, audioEngine ? audioEngine->getVulfCompressor() : nullptr);
    if (!v || !outCurve) return;
    jsize len = env->GetArrayLength(outCurve);
    jfloat *data = env->GetFloatArrayElements(outCurve, nullptr);
    if (data) {
        v->getTransferCurve(data, len);
        env->ReleaseFloatArrayElements(outCurve, data, 0);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setCpuPinningMode(JNIEnv *env, jobject thiz, jint mode, jint manualCore) {
    if (audioEngine) {
        audioEngine->setCpuPinningMode(mode, manualCore);
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getCpuPinningMode(JNIEnv *env, jobject thiz) {
    return audioEngine ? audioEngine->getCpuPinningMode() : 0;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getPinnedCpuCore(JNIEnv *env, jobject thiz) {
    return audioEngine ? audioEngine->getPinnedCpuCore() : -1;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getCurrentCpuCore(JNIEnv *env, jobject thiz) {
    return audioEngine ? audioEngine->getCurrentCpuCore() : -1;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_isRealtimePriorityActive(JNIEnv *env, jobject thiz) {
    return (audioEngine && audioEngine->isRealtimePriorityActive()) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getCpuTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    if (!audioEngine || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 10) return;
    jfloat *data = env->GetFloatArrayElements(outTelemetry, nullptr);
    if (data) {
        audioEngine->getCpuTelemetry(data, len);
        env->ReleaseFloatArrayElements(outTelemetry, data, 0);
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getCpuCoreCount(JNIEnv *env, jobject thiz) {
    return audioEngine ? audioEngine->getCpuCoreCount() : 1;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getCpuCoreFreq(JNIEnv *env, jobject thiz, jint coreIndex) {
    return audioEngine ? audioEngine->getCpuCoreFreq(coreIndex) : 0;
}

// ==========================================
// ALIGN (Stereo Phase Coherence & Alignment DSP)
// ==========================================

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAlignBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto align = resolveModule<AlignModule>(18, audioEngine ? audioEngine->getAlign() : nullptr)) {
        align->setBypass(bypass);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAlignSmartMode(JNIEnv *env, jobject thiz, jboolean enabled) {
    if (auto align = resolveModule<AlignModule>(18, audioEngine ? audioEngine->getAlign() : nullptr)) {
        align->setSmartMode(enabled);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_triggerAlignAutoAnalyze(JNIEnv *env, jobject thiz) {
    if (auto align = resolveModule<AlignModule>(18, audioEngine ? audioEngine->getAlign() : nullptr)) {
        align->triggerAutoAnalyze();
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAlignBandParams(JNIEnv *env, jobject thiz,
                                              jint band, jfloat phaseShiftDeg, jfloat delayMs,
                                              jfloat stereoPreserve, jboolean bypass) {
    if (auto align = resolveModule<AlignModule>(18, audioEngine ? audioEngine->getAlign() : nullptr)) {
        align->setBandPhaseShift(band, phaseShiftDeg);
        align->setBandDelay(band, delayMs);
        align->setBandStereoPreserve(band, stereoPreserve);
        align->setBandBypass(band, bypass);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAlignGlobalParams(JNIEnv *env, jobject thiz,
                                                jfloat autoAmount, jboolean monoLock,
                                                jfloat outGainDb, jfloat blend) {
    if (auto align = resolveModule<AlignModule>(18, audioEngine ? audioEngine->getAlign() : nullptr)) {
        align->setAutoAlignAmount(autoAmount);
        align->setMonoLock(monoLock);
        align->setOutputGainDb(outGainDb);
        align->setBlend(blend);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getAlignTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto align = resolveModule<AlignModule>(18, audioEngine ? audioEngine->getAlign() : nullptr);
    if (!align || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 17) return;
    jfloat *data = env->GetFloatArrayElements(outTelemetry, nullptr);
    if (data) {
        align->getTelemetry(data);
        env->ReleaseFloatArrayElements(outTelemetry, data, 0);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getAlignGoniometer(JNIEnv *env, jobject thiz, jfloatArray outPoints) {
    auto align = resolveModule<AlignModule>(18, audioEngine ? audioEngine->getAlign() : nullptr);
    if (!align || !outPoints) return;
    jsize len = env->GetArrayLength(outPoints);
    if (len < 256) return;
    jfloat *data = env->GetFloatArrayElements(outPoints, nullptr);
    if (data) {
        align->getGoniometerPoints(data);
        env->ReleaseFloatArrayElements(outPoints, data, 0);
    }
}

// --- Tonal Balance X Visualizer & Analyzer (Read-Only) ---
extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_getTonalBalanceData(
    JNIEnv *env, jobject thiz,
    jfloatArray outCurrentCurve,
    jfloatArray outTargetCurve,
    jfloatArray outUpperTol,
    jfloatArray outLowerTol,
    jfloatArray outDeviation,
    jfloatArray outBandData,
    jfloatArray outPhaseData
) {
    if (!audioEngine || !audioEngine->getTonalBalanceAnalyzer()) return JNI_FALSE;
    auto tb = audioEngine->getTonalBalanceAnalyzer();

    TonalAnalyzerSnapshot snapshot;
    if (!tb->getLatestSnapshot(snapshot)) return JNI_FALSE;

    if (outCurrentCurve && env->GetArrayLength(outCurrentCurve) >= TargetManager::NUM_BANDS) {
        env->SetFloatArrayRegion(outCurrentCurve, 0, TargetManager::NUM_BANDS, snapshot.currentCurve.data());
    }
    if (outTargetCurve && env->GetArrayLength(outTargetCurve) >= TargetManager::NUM_BANDS) {
        env->SetFloatArrayRegion(outTargetCurve, 0, TargetManager::NUM_BANDS, snapshot.targetCurve.data());
    }
    if (outUpperTol && env->GetArrayLength(outUpperTol) >= TargetManager::NUM_BANDS) {
        env->SetFloatArrayRegion(outUpperTol, 0, TargetManager::NUM_BANDS, snapshot.upperTolerance.data());
    }
    if (outLowerTol && env->GetArrayLength(outLowerTol) >= TargetManager::NUM_BANDS) {
        env->SetFloatArrayRegion(outLowerTol, 0, TargetManager::NUM_BANDS, snapshot.lowerTolerance.data());
    }
    if (outDeviation && env->GetArrayLength(outDeviation) >= TargetManager::NUM_BANDS) {
        env->SetFloatArrayRegion(outDeviation, 0, TargetManager::NUM_BANDS, snapshot.deviation.data());
    }
    if (outBandData) {
        jsize len = env->GetArrayLength(outBandData);
        if (len > 0) {
            float bands[16] = {
                snapshot.bassBand.differenceDb,
                static_cast<float>(snapshot.bassBand.status),
                snapshot.bassBand.currentDb,
                snapshot.bassBand.targetDb,
                snapshot.midBand.differenceDb,
                static_cast<float>(snapshot.midBand.status),
                snapshot.midBand.currentDb,
                snapshot.midBand.targetDb,
                snapshot.highBand.differenceDb,
                static_cast<float>(snapshot.highBand.status),
                snapshot.highBand.currentDb,
                snapshot.highBand.targetDb,
                snapshot.subBassBand.differenceDb,
                static_cast<float>(snapshot.subBassBand.status),
                snapshot.subBassBand.currentDb,
                snapshot.subBassBand.targetDb
            };
            env->SetFloatArrayRegion(outBandData, 0, std::min(static_cast<int>(len), 16), bands);
        }
    }
    if (outPhaseData && env->GetArrayLength(outPhaseData) >= 4) {
        float phase[4] = {
            snapshot.phaseData.correlation,
            snapshot.phaseData.stereoWidth,
            static_cast<float>(snapshot.phaseData.phaseCompatibility),
            static_cast<float>(snapshot.phaseData.monoCompatibility)
        };
        env->SetFloatArrayRegion(outPhaseData, 0, 4, phase);
    }

    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTonalBalanceTarget(JNIEnv *env, jobject thiz, jstring targetName) {
    if (!audioEngine || !audioEngine->getTonalBalanceAnalyzer() || !targetName) return;
    const char *cName = env->GetStringUTFChars(targetName, nullptr);
    if (cName) {
        audioEngine->getTonalBalanceAnalyzer()->selectTarget(std::string(cName));
        env->ReleaseStringUTFChars(targetName, cName);
    }
}

JNIEXPORT jstring JNICALL
Java_com_example_DspNative_getTonalBalanceTargetName(JNIEnv *env, jobject thiz) {
    if (!audioEngine || !audioEngine->getTonalBalanceAnalyzer()) {
        return env->NewStringUTF("Universal");
    }
    std::string name = audioEngine->getTonalBalanceAnalyzer()->getTargetManager().getSelectedTargetName();
    return env->NewStringUTF(name.c_str());
}

JNIEXPORT jobjectArray JNICALL
Java_com_example_DspNative_getTonalBalanceTargets(JNIEnv *env, jobject thiz) {
    if (!audioEngine || !audioEngine->getTonalBalanceAnalyzer()) {
        jclass strClass = env->FindClass("java/lang/String");
        jobjectArray arr = env->NewObjectArray(1, strClass, env->NewStringUTF("Universal"));
        return arr;
    }
    std::vector<std::string> names = audioEngine->getTonalBalanceAnalyzer()->getTargetManager().getTargetNames();
    jclass strClass = env->FindClass("java/lang/String");
    jobjectArray arr = env->NewObjectArray(static_cast<jsize>(names.size()), strClass, nullptr);
    for (size_t i = 0; i < names.size(); ++i) {
        jstring str = env->NewStringUTF(names[i].c_str());
        env->SetObjectArrayElement(arr, static_cast<jsize>(i), str);
        env->DeleteLocalRef(str);
    }
    return arr;
}

JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_importTonalBalanceReference(JNIEnv *env, jobject thiz, jstring filePath, jstring profileName) {
    if (!audioEngine || !audioEngine->getTonalBalanceAnalyzer() || !filePath) return JNI_FALSE;
    const char *cPath = env->GetStringUTFChars(filePath, nullptr);
    const char *cName = profileName ? env->GetStringUTFChars(profileName, nullptr) : nullptr;

    std::string pathStr = cPath ? cPath : "";
    std::string nameStr = cName ? cName : "Custom Reference";

    if (cPath) env->ReleaseStringUTFChars(filePath, cPath);
    if (cName && profileName) env->ReleaseStringUTFChars(profileName, cName);

    TargetProfile profile;
    bool success = ReferenceAnalyzer::analyzeReferenceFile(pathStr, nameStr, profile, 3.5f);
    if (success) {
        audioEngine->getTonalBalanceAnalyzer()->getTargetManager().addCustomTarget(profile);
        audioEngine->getTonalBalanceAnalyzer()->selectTarget(profile.name);
        return JNI_TRUE;
    }
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_deleteTonalBalanceReference(JNIEnv *env, jobject thiz, jstring profileName) {
    if (!audioEngine || !audioEngine->getTonalBalanceAnalyzer() || !profileName) return JNI_FALSE;
    const char *cName = env->GetStringUTFChars(profileName, nullptr);
    bool success = false;
    if (cName) {
        success = audioEngine->getTonalBalanceAnalyzer()->getTargetManager().deleteCustomTarget(std::string(cName));
        env->ReleaseStringUTFChars(profileName, cName);
    }
    return success ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_getTonalBalanceVisualizerData(
    JNIEnv *env, jobject thiz,
    jfloatArray outSmoothed,
    jfloatArray outTargetLower,
    jfloatArray outTargetUpper,
    jbooleanArray outOutOfTarget
) {
    if (!audioEngine || !audioEngine->getTonalBalanceVisualizer()) return JNI_FALSE;
    auto tbVis = audioEngine->getTonalBalanceVisualizer();

    // Alimenta o visualizer com a leitura mais recente do analisador
    if (audioEngine->getTonalBalanceAnalyzer()) {
        TonalAnalyzerSnapshot snap;
        if (audioEngine->getTonalBalanceAnalyzer()->getLatestSnapshot(snap)) {
            // Converte linear aproximado para alimentar o processAudioFrame
            std::vector<float> mags(64);
            for (size_t i = 0; i < 64; ++i) {
                mags[i] = std::pow(10.0f, snap.currentCurve[i] * 0.05f);
            }
            tbVis->processAudioFrame(mags.data(), false, 0.0f);
        }
    }

    int numBins = tbVis->getNumBins();
    std::vector<float> smoothed(numBins);
    std::vector<float> lower(numBins);
    std::vector<float> upper(numBins);
    std::vector<uint8_t> outOfTarget(numBins);

    tbVis->getVisualizerData(smoothed.data(), lower.data(), upper.data(), outOfTarget.data(), numBins);

    if (outSmoothed) {
        jsize c = std::min<jsize>(numBins, env->GetArrayLength(outSmoothed));
        if (c > 0) env->SetFloatArrayRegion(outSmoothed, 0, c, smoothed.data());
    }
    if (outTargetLower) {
        jsize c = std::min<jsize>(numBins, env->GetArrayLength(outTargetLower));
        if (c > 0) env->SetFloatArrayRegion(outTargetLower, 0, c, lower.data());
    }
    if (outTargetUpper) {
        jsize c = std::min<jsize>(numBins, env->GetArrayLength(outTargetUpper));
        if (c > 0) env->SetFloatArrayRegion(outTargetUpper, 0, c, upper.data());
    }
    if (outOutOfTarget) {
        jsize c = std::min<jsize>(numBins, env->GetArrayLength(outOutOfTarget));
        if (c > 0) {
            std::vector<jboolean> jBools(c);
            for (jsize i = 0; i < c; ++i) {
                jBools[i] = (outOfTarget[i] != 0) ? JNI_TRUE : JNI_FALSE;
            }
            env->SetBooleanArrayRegion(outOutOfTarget, 0, c, jBools.data());
        }
    }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTonalBalanceVisualizerProfile(JNIEnv *env, jobject thiz, jstring profileName) {
    if (!audioEngine || !audioEngine->getTonalBalanceVisualizer() || !profileName) return;
    const char *cName = env->GetStringUTFChars(profileName, nullptr);
    if (cName) {
        audioEngine->getTonalBalanceVisualizer()->setTargetProfile(std::string(cName));
        env->ReleaseStringUTFChars(profileName, cName);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTonalBalanceVisualizerSmoothing(JNIEnv *env, jobject thiz, jfloat alpha) {
    if (audioEngine && audioEngine->getTonalBalanceVisualizer()) {
        audioEngine->getTonalBalanceVisualizer()->setSmoothingAlpha(alpha);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_notifyTonalBalanceVisualizerEqChange(JNIEnv *env, jobject thiz, jboolean changing, jfloat deltaGain) {
    if (!audioEngine) return;
    if (audioEngine->getTonalBalanceAnalyzer()) {
        audioEngine->getTonalBalanceAnalyzer()->notifyParameterChange(deltaGain);
        TonalAnalyzerSnapshot snap;
        if (audioEngine->getTonalBalanceAnalyzer()->getLatestSnapshot(snap) && audioEngine->getTonalBalanceVisualizer()) {
            std::vector<float> mags(64);
            for (size_t i = 0; i < 64; ++i) {
                mags[i] = std::pow(10.0f, snap.currentCurve[i] * 0.05f);
            }
            audioEngine->getTonalBalanceVisualizer()->processAudioFrame(mags.data(), changing == JNI_TRUE, deltaGain);
        }
    }
}

// ----------------------------------------------------------------------------
// OTT Multiband Dynamics Processor
// ----------------------------------------------------------------------------

JNIEXPORT void JNICALL
Java_com_example_DspNative_setOttBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto ott = resolveModule<OttModule>(19, audioEngine ? audioEngine->getOtt() : nullptr)) {
        ott->setBypass(bypass == JNI_TRUE);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setOttGlobal(JNIEnv *env, jobject thiz, jfloat depth, jfloat timeScale, jfloat inGainDb, jfloat outGainDb) {
    if (auto ott = resolveModule<OttModule>(19, audioEngine ? audioEngine->getOtt() : nullptr)) {
        ott->setDepth(depth);
        ott->setTimeScale(timeScale);
        ott->setInGainDb(inGainDb);
        ott->setOutGainDb(outGainDb);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setOttBand(JNIEnv *env, jobject thiz, jint band, jfloat upward, jfloat downward, jfloat gainDb, jfloat thresholdDb) {
    if (auto ott = resolveModule<OttModule>(19, audioEngine ? audioEngine->getOtt() : nullptr)) {
        ott->setBandUpward(band, upward);
        ott->setBandDownward(band, downward);
        ott->setBandGainDb(band, gainDb);
        ott->setBandThresholdDb(band, thresholdDb);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setOttCrossovers(JNIEnv *env, jobject thiz, jfloat lowMidHz, jfloat midHighHz) {
    if (auto ott = resolveModule<OttModule>(19, audioEngine ? audioEngine->getOtt() : nullptr)) {
        ott->setCrossovers(lowMidHz, midHighHz);
    }
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_DspNative_getOttTelemetry(JNIEnv *env, jobject thiz) {
    jfloatArray result = env->NewFloatArray(6);
    if (!result) return nullptr;
    float telemetry[6] = {0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f};
    if (auto ott = resolveModule<OttModule>(19, audioEngine ? audioEngine->getOtt() : nullptr)) {
        ott->getTelemetry(telemetry);
    }
    env->SetFloatArrayRegion(result, 0, 6, telemetry);
    return result;
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr)) {
        tc->setBypass(bypass == JNI_TRUE);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressGr(JNIEnv *env, jobject thiz, jfloat gr) {
    if (auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr)) {
        tc->setGr(gr);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressRecovery(JNIEnv *env, jobject thiz, jfloat recoveryMs) {
    if (auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr)) {
        tc->setRecovery(recoveryMs);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressRecAuto(JNIEnv *env, jobject thiz, jboolean recAuto) {
    if (auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr)) {
        tc->setRecAuto(recAuto == JNI_TRUE);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressMix(JNIEnv *env, jobject thiz, jfloat mix) {
    if (auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr)) {
        tc->setMix(mix);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressOutDb(JNIEnv *env, jobject thiz, jfloat outDb) {
    if (auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr)) {
        tc->setOutDb(outDb);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressDetector(JNIEnv *env, jobject thiz, jint detector) {
    if (auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr)) {
        tc->setDetector(detector);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressVoicing(JNIEnv *env, jobject thiz, jint voicing) {
    if (auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr)) {
        tc->setVoicing(voicing);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressAllParams(JNIEnv *env, jobject thiz,
                                                  jfloat gr, jfloat recoveryMs, jboolean recAuto,
                                                  jfloat mix, jfloat outDb, jint detector, jint voicing) {
    if (auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr)) {
        tc->setAllParams(gr, recoveryMs, recAuto == JNI_TRUE, mix, outDb, detector, voicing);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_getTryCompressTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto tc = resolveModule<TryCompressModule>(20, audioEngine ? audioEngine->getTryCompress() : nullptr);
    if (!tc || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 2) return;
    jfloat *data = env->GetFloatArrayElements(outTelemetry, nullptr);
    if (data) {
        TryCompressModule::TelemetryData t;
        tc->getTelemetry(t);
        data[0] = t.vuDb;
        data[1] = t.grDb;
        env->ReleaseFloatArrayElements(outTelemetry, data, 0);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTSEInstanceParams(
    JNIEnv *env, jobject thiz,
    jint occurrenceIndex,
    jboolean bypass, jfloat lowMidFreq, jfloat midHighFreq, jint slope,
    jfloat sensitivity, jfloat threshold, jfloat decayMs,
    jfloat widthLow, jfloat widthMid, jfloat widthHigh,
    jfloat phaseThresh, jboolean phaseEnabled, jfloat blend
) {
    if (!audioEngine) return;
    auto mod = std::dynamic_pointer_cast<TransientStereoEnhancer>(
        audioEngine->getModuleInstance(10, occurrenceIndex)
    );
    if (mod) {
        mod->setBypass(bypass == JNI_TRUE);
        mod->setLowMidFreq(lowMidFreq);
        mod->setMidHighFreq(midHighFreq);
        mod->setCrossoverSlope(slope);
        mod->setSensitivity(sensitivity);
        mod->setThreshold(threshold);
        mod->setTransientDecay(decayMs);
        mod->setBandWidth(0, widthLow);
        mod->setBandWidth(1, widthMid);
        mod->setBandWidth(2, widthHigh);
        mod->setPhaseSafetyThreshold(phaseThresh);
        mod->setPhaseSafetyEnabled(phaseEnabled == JNI_TRUE);
        mod->setBlend(blend);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTsInstanceBandParams(
    JNIEnv *env, jobject thiz,
    jint occurrenceIndex,
    jint band, jfloat thresh, jfloat drive, jfloat mix, jint satType, jboolean delta
) {
    if (!audioEngine) return;
    auto mod = std::dynamic_pointer_cast<TransientShaper>(
        audioEngine->getModuleInstance(5, occurrenceIndex)
    );
    if (mod) {
        mod->setThreshold(band, thresh);
        mod->setDrive(band, drive);
        mod->setMix(band, mix);
        mod->setSatType(band, satType);
        mod->setDelta(band, delta == JNI_TRUE);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setTryCompressInstanceAllParams(
    JNIEnv *env, jobject thiz,
    jint occurrenceIndex,
    jboolean bypass,
    jfloat gr, jfloat recoveryMs, jboolean recAuto,
    jfloat mix, jfloat outDb, jint detector, jint voicing
) {
    if (!audioEngine) return;
    auto mod = std::dynamic_pointer_cast<TryCompressModule>(
        audioEngine->getModuleInstance(20, occurrenceIndex)
    );
    if (mod) {
        mod->setBypass(bypass == JNI_TRUE);
        mod->setAllParams(gr, recoveryMs, recAuto == JNI_TRUE, mix, outDb, detector, voicing);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setModuleInstanceBypass(
    JNIEnv *env, jobject thiz,
    jint pluginType, jint occurrenceIndex, jboolean bypass
) {
    if (!audioEngine) return;
    auto mod = audioEngine->getModuleInstance(pluginType, occurrenceIndex);
    if (mod) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

// ==========================================
// SMART COMP (100% Automatic Musical Compressor)
// ==========================================

JNIEXPORT void JNICALL
Java_com_example_DspNative_setSmartCompBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<SmartCompModule>(21, audioEngine ? audioEngine->getSmartComp() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setSmartCompParams(
    JNIEnv *env, jobject thiz,
    jfloat amount, jfloat drive, jfloat mix,
    jfloat hpf, jfloat lpf, jfloat focusFreq, jfloat focusGain,
    jint mode
) {
    if (auto mod = resolveModule<SmartCompModule>(21, audioEngine ? audioEngine->getSmartComp() : nullptr)) {
        mod->setAllParams(amount, drive, mix, hpf, lpf, focusFreq, focusGain, mode);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_getSmartCompTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto mod = resolveModule<SmartCompModule>(21, audioEngine ? audioEngine->getSmartComp() : nullptr);
    if (!mod || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 4) return;
    jfloat *data = env->GetFloatArrayElements(outTelemetry, nullptr);
    if (data) {
        SmartCompModule::TelemetryData t;
        mod->getTelemetry(t);
        data[0] = t.inLevelDb;
        data[1] = t.outLevelDb;
        data[2] = t.grDb;
        data[3] = t.crestDb;
        env->ReleaseFloatArrayElements(outTelemetry, data, 0);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setSmartCompInstanceParams(
    JNIEnv *env, jobject thiz,
    jint occurrenceIndex,
    jboolean bypass,
    jfloat amount, jfloat drive, jfloat mix,
    jfloat hpf, jfloat lpf, jfloat focusFreq, jfloat focusGain,
    jint mode
) {
    if (!audioEngine) return;
    auto mod = std::dynamic_pointer_cast<SmartCompModule>(
        audioEngine->getModuleInstance(21, occurrenceIndex)
    );
    if (mod) {
        mod->setBypass(bypass == JNI_TRUE);
        mod->setAllParams(amount, drive, mix, hpf, lpf, focusFreq, focusGain, mode);
    }
}

// ==========================================
// BLOM DYNAMICS (Automatic Upward Expander & Transient Shaper)
// ==========================================

JNIEXPORT void JNICALL
Java_com_example_DspNative_setBlomDynamicsBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<BlomDynamicsModule>(22, audioEngine ? audioEngine->getBlomDynamics() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setBlomDynamicsParams(
    JNIEnv *env, jobject thiz,
    jfloat amount, jfloat punch, jfloat body, jfloat air, jfloat mix
) {
    if (auto mod = resolveModule<BlomDynamicsModule>(22, audioEngine ? audioEngine->getBlomDynamics() : nullptr)) {
        mod->setAllParams(amount, punch, body, air, mix);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_getBlomDynamicsTelemetry(JNIEnv *env, jobject thiz, jfloatArray outTelemetry) {
    auto mod = resolveModule<BlomDynamicsModule>(22, audioEngine ? audioEngine->getBlomDynamics() : nullptr);
    if (!mod || !outTelemetry) return;
    jsize len = env->GetArrayLength(outTelemetry);
    if (len < 4) return;
    jfloat *data = env->GetFloatArrayElements(outTelemetry, nullptr);
    if (data) {
        BlomDynamicsModule::TelemetryData t;
        mod->getTelemetry(t);
        data[0] = t.inLevelDb;
        data[1] = t.outLevelDb;
        data[2] = t.lowGainDb;
        data[3] = t.midGainDb;
        if (len >= 5) data[4] = t.highGainDb;
        if (len >= 6) data[5] = t.expansionDb;
        env->ReleaseFloatArrayElements(outTelemetry, data, 0);
    }
}

JNIEXPORT void JNICALL
Java_com_example_DspNative_setBlomDynamicsInstanceParams(
    JNIEnv *env, jobject thiz,
    jint occurrenceIndex,
    jboolean bypass,
    jfloat amount, jfloat punch, jfloat body, jfloat air, jfloat mix
) {
    if (!audioEngine) return;
    auto mod = std::dynamic_pointer_cast<BlomDynamicsModule>(
        audioEngine->getModuleInstance(22, occurrenceIndex)
    );
    if (mod) {
        mod->setBypass(bypass == JNI_TRUE);
        mod->setAllParams(amount, punch, body, air, mix);
    }
}

} // extern "C"












extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_syncTrackDspChain(JNIEnv *env, jobject thiz, jint trackIndex, jintArray moduleIds, jbooleanArray bypassStates, jintArray occurrenceIndices) {
    if (!audioEngine || !moduleIds) return;
    jsize len = env->GetArrayLength(moduleIds);
    std::vector<int> ids(len);
    std::vector<bool> bypass(len, false);
    std::vector<int> occs(len, 0);

    if (len > 0) {
        jint* idPtr = env->GetIntArrayElements(moduleIds, nullptr);
        if (!idPtr) return;
        for (jsize i = 0; i < len; ++i) ids[i] = idPtr[i];
        env->ReleaseIntArrayElements(moduleIds, idPtr, JNI_ABORT);

        if (bypassStates && env->GetArrayLength(bypassStates) == len) {
            jboolean* bpPtr = env->GetBooleanArrayElements(bypassStates, nullptr);
            if (bpPtr) {
                for (jsize i = 0; i < len; ++i) bypass[i] = (bpPtr[i] != JNI_FALSE);
                env->ReleaseBooleanArrayElements(bypassStates, bpPtr, JNI_ABORT);
            }
        }

        if (occurrenceIndices && env->GetArrayLength(occurrenceIndices) == len) {
            jint* occPtr = env->GetIntArrayElements(occurrenceIndices, nullptr);
            if (occPtr) {
                for (jsize i = 0; i < len; ++i) occs[i] = occPtr[i];
                env->ReleaseIntArrayElements(occurrenceIndices, occPtr, JNI_ABORT);
            }
        }
    }

    audioEngine->syncTrackDspChain(trackIndex, ids, bypass, occs);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_clearAudio(JNIEnv *env, jobject thiz) {
    if (audioEngine) {
        audioEngine->clearAudio();
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setUltimateCompParam(JNIEnv *env, jobject thiz, jint id, jfloat value) {
    if (auto uc = resolveModule<ultimate_comp::UltimateComp>(23, audioEngine ? audioEngine->getUltimateComp() : nullptr)) {
        uc->setParam(id, value);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getUltimateCompMetrics(JNIEnv *env, jobject thiz, jfloatArray outMetrics) {
    if (!outMetrics) return;
    jsize len = env->GetArrayLength(outMetrics);
    if (len < 12) return;
    auto uc = resolveModule<ultimate_comp::UltimateComp>(23, audioEngine ? audioEngine->getUltimateComp() : nullptr);
    if (!uc) return;
    const auto& m = uc->getMetrics();
    jfloat buf[13];
    buf[0] = m.grDB.load(std::memory_order_relaxed);
    buf[1] = m.inPeakL.load(std::memory_order_relaxed);
    buf[2] = m.inPeakR.load(std::memory_order_relaxed);
    buf[3] = m.outPeakL.load(std::memory_order_relaxed);
    buf[4] = m.outPeakR.load(std::memory_order_relaxed);
    buf[5] = m.outRMS.load(std::memory_order_relaxed);
    buf[6] = m.vu.load(std::memory_order_relaxed);
    buf[7] = m.effRatio.load(std::memory_order_relaxed);
    buf[8] = m.effReleaseMs.load(std::memory_order_relaxed);
    buf[9] = m.crestDB.load(std::memory_order_relaxed);
    buf[10] = m.density.load(std::memory_order_relaxed);
    buf[11] = m.isRed.load(std::memory_order_relaxed) ? 1.0f : 0.0f;
    buf[12] = static_cast<jfloat>(m.blockCount.load(std::memory_order_relaxed));
    env->SetFloatArrayRegion(outMetrics, 0, len >= 13 ? 13 : 12, buf);
}

// ==========================================
// ADP ADAPTIVE EQ X (Module ID: 24)
// ==========================================

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAdaptiveEqBypass(JNIEnv *env, jobject thiz, jboolean bypass) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAdaptiveEqPreset(JNIEnv *env, jobject thiz, jint presetId) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setPreset(presetId);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAdaptiveEqParams(
    JNIEnv *env, jobject thiz,
    jfloat recover, jfloat tame, jfloat bias, jfloat brighten,
    jfloat hpfFreq, jfloat lpfFreq
) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setParams(recover, tame, bias, brighten, hpfFreq, lpfFreq);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAdaptiveEqManualBrush(JNIEnv *env, jobject thiz, jint centerBand, jfloat deltaDb) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setManualBandBrush(centerBand, deltaDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAdaptiveEqManualOffsets(JNIEnv *env, jobject thiz, jfloatArray offsets) {
    if (!offsets) return;
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    if (!mod) return;
    jsize len = env->GetArrayLength(offsets);
    if (len < ADP_NUM_BANDS) return;
    jfloat* ptr = env->GetFloatArrayElements(offsets, nullptr);
    if (ptr) {
        mod->setManualOffsets(ptr);
        env->ReleaseFloatArrayElements(offsets, ptr, JNI_ABORT);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_resetAdaptiveEqManualOffsets(JNIEnv *env, jobject thiz) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->resetManualOffsets();
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_DspNative_getAdaptiveEqVisualizer(
    JNIEnv *env, jobject thiz,
    jfloatArray outTargetDb, jfloatArray outDynamicGainDb, jfloatArray outInputDb
) {
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    if (!mod) return 1;

    float target[ADP_NUM_BANDS]{};
    float dyn[ADP_NUM_BANDS]{};
    float input[ADP_NUM_BANDS]{};
    int detected = 1;
    mod->getVisualizerState(target, dyn, input, &detected);

    if (outTargetDb && env->GetArrayLength(outTargetDb) >= ADP_NUM_BANDS) {
        env->SetFloatArrayRegion(outTargetDb, 0, ADP_NUM_BANDS, target);
    }
    if (outDynamicGainDb && env->GetArrayLength(outDynamicGainDb) >= ADP_NUM_BANDS) {
        env->SetFloatArrayRegion(outDynamicGainDb, 0, ADP_NUM_BANDS, dyn);
    }
    if (outInputDb && env->GetArrayLength(outInputDb) >= ADP_NUM_BANDS) {
        env->SetFloatArrayRegion(outInputDb, 0, ADP_NUM_BANDS, input);
    }
    return detected;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getAdaptiveEqManualOffsets(JNIEnv *env, jobject thiz, jfloatArray outOffsets) {
    if (!outOffsets) return;
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    if (!mod) return;
    if (env->GetArrayLength(outOffsets) < ADP_NUM_BANDS) return;
    float offsets[ADP_NUM_BANDS]{};
    mod->getManualOffsets(offsets);
    env->SetFloatArrayRegion(outOffsets, 0, ADP_NUM_BANDS, offsets);
}

// Compatibility JNI bridge for com.example.renderdsp.adp.AdpNative
// Routes directly into the active AudioEngine/DspChain AdaptiveEqModule (no isolated gAdpEngine).
extern "C" JNIEXPORT void JNICALL
Java_com_example_renderdsp_adp_AdpNative_nativeSetSampleRate(JNIEnv*, jobject, jfloat sampleRate) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setSampleRate(static_cast<int>(sampleRate));
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_renderdsp_adp_AdpNative_nativeSetPreset(JNIEnv*, jobject, jint presetId) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setPreset(presetId);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_renderdsp_adp_AdpNative_nativeSetParams(
        JNIEnv*, jobject,
        jfloat recover, jfloat tame, jfloat bias, jfloat brighten,
        jfloat hpfFreq, jfloat lpfFreq) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setParams(recover, tame, bias, brighten, hpfFreq, lpfFreq);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_renderdsp_adp_AdpNative_nativeBrushManualBand(
        JNIEnv*, jobject, jint bandIndex, jfloat deltaDb) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setManualBandBrush(bandIndex, deltaDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_renderdsp_adp_AdpNative_nativeResetManual(JNIEnv*, jobject) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->resetManualOffsets();
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_renderdsp_adp_AdpNative_nativeProcessStereo(
        JNIEnv* env, jobject, jfloatArray buffer, jint numFrames) {
    if (!buffer || numFrames <= 0) return;
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    if (!mod) return;
    jsize len = env->GetArrayLength(buffer);
    if (len < numFrames * 2) return;
    jfloat* ptr = env->GetFloatArrayElements(buffer, nullptr);
    if (!ptr) return;
    mod->process(ptr, numFrames);
    env->ReleaseFloatArrayElements(buffer, ptr, 0);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_renderdsp_adp_AdpNative_nativeGetVisualizerState(
        JNIEnv* env, jobject,
        jfloatArray outTargetDb, jfloatArray outDynamicGainDb, jfloatArray outInputDb) {
    if (!outTargetDb || !outDynamicGainDb || !outInputDb) return;
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    if (!mod) return;
    float targetBuf[ADP_NUM_BANDS]{};
    float dynBuf[ADP_NUM_BANDS]{};
    float inBuf[ADP_NUM_BANDS]{};
    mod->getVisualizerState(targetBuf, dynBuf, inBuf);
    if (env->GetArrayLength(outTargetDb) >= ADP_NUM_BANDS) {
        env->SetFloatArrayRegion(outTargetDb, 0, ADP_NUM_BANDS, targetBuf);
    }
    if (env->GetArrayLength(outDynamicGainDb) >= ADP_NUM_BANDS) {
        env->SetFloatArrayRegion(outDynamicGainDb, 0, ADP_NUM_BANDS, dynBuf);
    }
    if (env->GetArrayLength(outInputDb) >= ADP_NUM_BANDS) {
        env->SetFloatArrayRegion(outInputDb, 0, ADP_NUM_BANDS, inBuf);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAdaptiveEqExtendedParams(
    JNIEnv*, jobject,
    jboolean msEnabled,
    jfloat sideWidth,
    jfloat sideTameFactor,
    jint calibrationId,
    jfloat calibrationMix,
    jboolean limiterEnabled,
    jfloat ceilingDb,
    jfloat limiterReleaseMs
) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setExtendedParams(
            msEnabled == JNI_TRUE,
            sideWidth,
            sideTameFactor,
            calibrationId,
            calibrationMix,
            limiterEnabled == JNI_TRUE,
            ceilingDb,
            limiterReleaseMs
        );
    }
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_example_DspNative_getAdaptiveEqLimiterGrDb(JNIEnv*, jobject) {
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    return mod ? mod->getLimiterGrDb() : 0.0f;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAdaptiveEqStereoLabParams(
    JNIEnv*, jobject,
    jint stereoMode,
    jint spreadProfile,
    jboolean monoCompatEnabled
) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setStereoLabParams(stereoMode, spreadProfile, monoCompatEnabled == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getAdaptiveEqStereoTelemetry(JNIEnv* env, jobject, jfloatArray outTelemetry) {
    if (!outTelemetry || env->GetArrayLength(outTelemetry) < 3) return;
    float data[3] = {1.0f, 1.0f, 0.0f};
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->getStereoTelemetry(data[0], data[1], data[2]);
    }
    env->SetFloatArrayRegion(outTelemetry, 0, 3, data);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_analyzeAdaptiveEqReferencePcm(
    JNIEnv* env, jobject,
    jfloatArray monoSamples,
    jint numFrames,
    jint sampleRate
) {
    if (!monoSamples || numFrames <= 0 || sampleRate < 8000) return JNI_FALSE;
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    if (!mod) return JNI_FALSE;
    const jsize len = env->GetArrayLength(monoSamples);
    if (len < numFrames) return JNI_FALSE;
    jfloat* ptr = env->GetFloatArrayElements(monoSamples, nullptr);
    if (!ptr) return JNI_FALSE;
    const bool ok = mod->analyzeReferencePcm(ptr, numFrames, sampleRate);
    env->ReleaseFloatArrayElements(monoSamples, ptr, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_DspNative_analyzeAdaptiveEqReferenceFile(JNIEnv* env, jobject, jstring filePath) {
    if (!filePath) return JNI_FALSE;
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    if (!mod) return JNI_FALSE;
    const char* rawPath = env->GetStringUTFChars(filePath, nullptr);
    if (!rawPath) return JNI_FALSE;
    std::string pathStr(rawPath);
    env->ReleaseStringUTFChars(filePath, rawPath);

    std::vector<float> stereoData;
    int sr = 48000;
    int ch = 2;
    if (!AudioFileManager::loadFile(pathStr, stereoData, sr, ch) || stereoData.empty() || ch <= 0) {
        return JNI_FALSE;
    }
    const int totalFrames = static_cast<int>(stereoData.size() / static_cast<size_t>(ch));
    const int maxFrames = std::min(totalFrames, sr * 75);
    std::vector<float> mono(static_cast<size_t>(maxFrames));
    for (int i = 0; i < maxFrames; ++i) {
        if (ch == 1) {
            mono[i] = stereoData[i];
        } else {
            mono[i] = 0.5f * (stereoData[i * ch] + stereoData[i * ch + 1]);
        }
    }
    return mod->analyzeReferencePcm(mono.data(), maxFrames, sr) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setAdaptiveEqReferenceCurve(JNIEnv* env, jobject, jfloatArray targetDb32) {
    if (!targetDb32 || env->GetArrayLength(targetDb32) < ADP_NUM_BANDS) return;
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    if (!mod) return;
    jfloat* ptr = env->GetFloatArrayElements(targetDb32, nullptr);
    if (ptr) {
        mod->setReferenceCurve(ptr);
        env->ReleaseFloatArrayElements(targetDb32, ptr, JNI_ABORT);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getAdaptiveEqReferenceCurve(JNIEnv* env, jobject, jfloatArray outTargetDb32) {
    if (!outTargetDb32 || env->GetArrayLength(outTargetDb32) < ADP_NUM_BANDS) return;
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    if (!mod) return;
    float curve[ADP_NUM_BANDS]{};
    mod->getReferenceCurve(curve);
    env->SetFloatArrayRegion(outTargetDb32, 0, ADP_NUM_BANDS, curve);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_renderdsp_adp_AdpNative_nativeSetExtendedParams(
    JNIEnv*, jobject,
    jboolean msEnabled,
    jfloat sideWidth,
    jfloat sideTameFactor,
    jint calibrationId,
    jfloat calibrationMix,
    jboolean limiterEnabled,
    jfloat ceilingDb,
    jfloat limiterReleaseMs
) {
    if (auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr)) {
        mod->setExtendedParams(
            msEnabled == JNI_TRUE,
            sideWidth,
            sideTameFactor,
            calibrationId,
            calibrationMix,
            limiterEnabled == JNI_TRUE,
            ceilingDb,
            limiterReleaseMs
        );
    }
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_example_renderdsp_adp_AdpNative_nativeGetLimiterGrDb(JNIEnv*, jobject) {
    auto mod = resolveModule<AdaptiveEqModule>(24, audioEngine ? audioEngine->getAdaptiveEq() : nullptr);
    return mod ? mod->getLimiterGrDb() : 0.0f;
}

// ============================================================================
// PUNCHER ONE (Module ID: 25) - Zero-Latency 4-Band Transient Shaper
// ============================================================================
extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPuncherOneBypass(JNIEnv*, jobject, jboolean bypass) {
    if (auto mod = resolveModule<puncher::PuncherOneModule>(25, audioEngine ? audioEngine->getPuncherOne() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPuncherOneParams(
    JNIEnv*, jobject,
    jfloat punch,
    jfloat bias,
    jint curveIndex,
    jboolean clipperEnabled
) {
    if (auto mod = resolveModule<puncher::PuncherOneModule>(25, audioEngine ? audioEngine->getPuncherOne() : nullptr)) {
        auto& dsp = mod->engine();
        dsp.setPunch(punch);
        dsp.setBias(bias);
        const int32_t clamped = (curveIndex < 0) ? 0 : ((curveIndex > 3) ? 3 : curveIndex);
        dsp.setCurveType(static_cast<puncher::CurveType>(clamped));
        dsp.setClipperEnabled(clipperEnabled == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPuncherOneFilter(
    JNIEnv*, jobject,
    jint filterMode,
    jboolean isolate
) {
    if (auto mod = resolveModule<puncher::PuncherOneModule>(25, audioEngine ? audioEngine->getPuncherOne() : nullptr)) {
        auto& dsp = mod->engine();
        const int32_t clamped = (filterMode < 0) ? 0 : ((filterMode > 2) ? 2 : filterMode);
        dsp.setFilterMode(static_cast<puncher::MultibandFilterMode>(clamped));
        dsp.setFilterIsolate(isolate == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getPuncherOneTelemetry(JNIEnv* env, jobject, jfloatArray outTelemetry) {
    if (!outTelemetry) return;
    const jsize len = env->GetArrayLength(outTelemetry);
    if (len < 2) return;

    float data[3] = {0.0f, 0.0f, 0.0f};
    if (auto mod = resolveModule<puncher::PuncherOneModule>(25, audioEngine ? audioEngine->getPuncherOne() : nullptr)) {
        mod->engine().getTelemetry(data[0], data[1], data[2]);
    }
    const jsize count = (len >= 3) ? 3 : 2;
    env->SetFloatArrayRegion(outTelemetry, 0, count, data);
}

// ============================================================================
// INTENSIFY (Module ID: 26) - Real-Time Density, Clarity & Loudness Engine
// ============================================================================
extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIntensifyBypass(JNIEnv*, jobject, jboolean bypass) {
    if (auto mod = resolveModule<intensify::IntensifyModule>(26, audioEngine ? audioEngine->getIntensify() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setIntensifyParams(
    JNIEnv*, jobject,
    jfloat intensity,
    jfloat bias,
    jfloat detailMix,
    jfloat drive,
    jint satMode,
    jfloat dynPreserve,
    jfloat ceilingDb
) {
    if (auto mod = resolveModule<intensify::IntensifyModule>(26, audioEngine ? audioEngine->getIntensify() : nullptr)) {
        mod->engine().setParams(intensity, bias, detailMix, drive, satMode, dynPreserve, ceilingDb);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getIntensifyTelemetry(JNIEnv* env, jobject, jfloatArray outTelemetry) {
    if (!outTelemetry || env->GetArrayLength(outTelemetry) < 4) return;
    float data[4] = {0.0f, 0.0f, 0.0f, 0.0f};
    if (auto mod = resolveModule<intensify::IntensifyModule>(26, audioEngine ? audioEngine->getIntensify() : nullptr)) {
        mod->engine().getTelemetry(data[0], data[1], data[2], data[3]);
    }
    env->SetFloatArrayRegion(outTelemetry, 0, 4, data);
}

// ============================================================================
// PERFECT ENDS (Module ID: 27 - Hi-Hat Band Mastering Processor)
// ============================================================================
extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPerfectEndsBypass(JNIEnv*, jobject, jboolean bypass) {
    if (auto mod = resolveModule<perfectends::PerfectEndsModule>(27, audioEngine ? audioEngine->getPerfectEnds() : nullptr)) {
        mod->setBypass(bypass == JNI_TRUE);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_setPerfectEndsParams(
    JNIEnv*, jobject,
    jint mode,
    jfloat hatLowHz,
    jfloat hatHighHz,
    jfloat softness,
    jfloat stereoWidth,
    jfloat mix
) {
    if (auto mod = resolveModule<perfectends::PerfectEndsModule>(27, audioEngine ? audioEngine->getPerfectEnds() : nullptr)) {
        mod->setParams(mode, hatLowHz, hatHighHz, softness, stereoWidth, mix);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_DspNative_getPerfectEndsTelemetry(JNIEnv* env, jobject, jfloatArray outTelemetry) {
    if (!outTelemetry || env->GetArrayLength(outTelemetry) < 3) return;
    float data[3] = {0.0f, 0.0f, 0.0f};
    if (auto mod = resolveModule<perfectends::PerfectEndsModule>(27, audioEngine ? audioEngine->getPerfectEnds() : nullptr)) {
        mod->getTelemetry(data[0], data[1], data[2]);
    }
    env->SetFloatArrayRegion(outTelemetry, 0, 3, data);
}





