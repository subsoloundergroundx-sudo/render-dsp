#include <jni.h>
#include <cstdint>
#include <new>
#include "PuncherOneDSP.h"

namespace {

inline puncher::PuncherOneDSP* fromHandle(jlong handle) noexcept {
    return reinterpret_cast<puncher::PuncherOneDSP*>(static_cast<intptr_t>(handle));
}

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeCreate(JNIEnv*, jobject) {
    auto* dsp = new (std::nothrow) puncher::PuncherOneDSP();
    return static_cast<jlong>(reinterpret_cast<intptr_t>(dsp));
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeDestroy(JNIEnv*, jobject, jlong handle) {
    delete fromHandle(handle);
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeInit(
    JNIEnv*, jobject, jlong handle, jdouble sampleRate
) {
    if (auto* dsp = fromHandle(handle)) {
        dsp->prepare(sampleRate);
    }
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeProcessBlock(
    JNIEnv* env, jobject, jlong handle, jfloatArray buffer, jint numChannels
) {
    auto* dsp = fromHandle(handle);
    if (!dsp || !buffer || numChannels <= 0) return;

    const jsize totalSamples = env->GetArrayLength(buffer);
    const jint numFrames = totalSamples / numChannels;
    if (numFrames <= 0) return;

    void* rawPtr = env->GetPrimitiveArrayCritical(buffer, nullptr);
    if (!rawPtr) return;

    dsp->processBlockInterleaved(static_cast<float*>(rawPtr), numChannels, numFrames);
    env->ReleasePrimitiveArrayCritical(buffer, rawPtr, 0);
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeSetPunch(
    JNIEnv*, jobject, jlong handle, jfloat punch
) {
    if (auto* dsp = fromHandle(handle)) {
        dsp->setPunch(punch);
    }
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeSetBias(
    JNIEnv*, jobject, jlong handle, jfloat bias
) {
    if (auto* dsp = fromHandle(handle)) {
        dsp->setBias(bias);
    }
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeSetCurve(
    JNIEnv*, jobject, jlong handle, jint curveIndex
) {
    if (auto* dsp = fromHandle(handle)) {
        const int32_t clamped = (curveIndex < 0) ? 0 : ((curveIndex > 3) ? 3 : curveIndex);
        dsp->setCurveType(static_cast<puncher::CurveType>(clamped));
    }
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeSetClipper(
    JNIEnv*, jobject, jlong handle, jboolean enabled
) {
    if (auto* dsp = fromHandle(handle)) {
        dsp->setClipperEnabled(enabled == JNI_TRUE);
    }
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeSetFilterMode(
    JNIEnv*, jobject, jlong handle, jint filterMode
) {
    if (auto* dsp = fromHandle(handle)) {
        const int32_t clamped = (filterMode < 0) ? 0 : ((filterMode > 2) ? 2 : filterMode);
        dsp->setFilterMode(static_cast<puncher::MultibandFilterMode>(clamped));
    }
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeSetFilterIsolate(
    JNIEnv*, jobject, jlong handle, jboolean isolate
) {
    if (auto* dsp = fromHandle(handle)) {
        dsp->setFilterIsolate(isolate == JNI_TRUE);
    }
}

JNIEXPORT void JNICALL
Java_com_example_renderdsp_puncher_PuncherOneNative_nativeGetTransientActivity(
    JNIEnv* env, jobject, jlong handle, jfloatArray outActivity
) {
    if (!outActivity) return;
    const jsize len = env->GetArrayLength(outActivity);
    if (len < 2) return;

    float telemetry[3] = {0.0f, 0.0f, 0.0f};
    if (auto* dsp = fromHandle(handle)) {
        dsp->getTelemetry(telemetry[0], telemetry[1], telemetry[2]);
    }
    const jsize count = (len >= 3) ? 3 : 2;
    env->SetFloatArrayRegion(outActivity, 0, count, telemetry);
}

} // extern "C"
