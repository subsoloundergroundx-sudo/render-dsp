package com.example.renderdsp.adp

object AdpNative {
    init {
        try {
            System.loadLibrary("renderdsp")
        } catch (_: Throwable) {
        }
    }

    external fun nativeSetSampleRate(sampleRate: Float)
    external fun nativeSetPreset(presetId: Int)
    external fun nativeSetParams(
        recover: Float,
        tame: Float,
        bias: Float,
        brighten: Float,
        hpfFreq: Float,
        lpfFreq: Float
    )
    external fun nativeBrushManualBand(bandIndex: Int, deltaDb: Float)
    external fun nativeResetManual()
    external fun nativeProcessStereo(buffer: FloatArray, numFrames: Int)
    external fun nativeGetVisualizerState(
        outTargetDb: FloatArray,
        outDynamicGainDb: FloatArray,
        outInputDb: FloatArray
    )
    external fun nativeSetExtendedParams(
        msEnabled: Boolean,
        sideWidth: Float,
        sideTameFactor: Float,
        calibrationId: Int,
        calibrationMix: Float,
        limiterEnabled: Boolean,
        ceilingDb: Float,
        limiterReleaseMs: Float
    )
    external fun nativeGetLimiterGrDb(): Float
}
