package com.example.renderdsp.puncher

import android.view.Choreographer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class PuncherCurve(val index: Int, val label: String) {
    FLAT(0, "FLAT"),
    EXPONENTIAL(1, "EXP"),
    S_CURVE(2, "S-CURVE"),
    LOGARITHMIC(3, "LOG");

    companion object {
        fun fromIndex(index: Int): PuncherCurve =
            entries.firstOrNull { it.index == index } ?: S_CURVE
    }
}

enum class PuncherFilterMode(val index: Int, val label: String, val rangeLabel: String) {
    FULL(0, "FULL", "20Hz – 20kHz ALL BANDS"),
    KICK_ONLY(1, "ONLY KICK", "LR4 < 800Hz KICK"),
    SNARE_ONLY(2, "ONLY SNARE", "LR4 120Hz – 5kHz SNARE");

    companion object {
        fun fromIndex(index: Int): PuncherFilterMode =
            entries.firstOrNull { it.index == index } ?: FULL
    }
}

data class PuncherOneUiState(
    val punch: Float = 0.5f,
    val bias: Float = 0.0f,
    val curveIndex: Int = PuncherCurve.S_CURVE.index,
    val isClipperOn: Boolean = true,
    val filterMode: Int = PuncherFilterMode.FULL.index,
    val filterIsolate: Boolean = true
)

data class PuncherTransientActivity(
    val lowEnergy: Float = 0.0f,
    val highEnergy: Float = 0.0f,
    val clipperGr: Float = 0.0f
)

class PuncherOneViewModel(
    private val dspBridge: PuncherOneNative = PuncherOneNative()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PuncherOneUiState())
    val uiState: StateFlow<PuncherOneUiState> = _uiState.asStateFlow()

    private val _transientActivity = MutableStateFlow(PuncherTransientActivity())
    val transientActivity: StateFlow<PuncherTransientActivity> = _transientActivity.asStateFlow()

    // Buffer pré-alocado reutilizado em todo frame (alocação zero a 60fps)
    private val telemetryScratch = FloatArray(3)
    private var isTelemetryActive = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isTelemetryActive) return

            dspBridge.getTransientActivity(telemetryScratch)
            val targetLow = telemetryScratch[0].coerceIn(0f, 1f)
            val targetHigh = telemetryScratch[1].coerceIn(0f, 1f)
            val targetGr = telemetryScratch[2].coerceIn(0f, 1f)

            val prev = _transientActivity.value
            // Suavização fluida por frame com decaimento garantido até 0 quando silencioso
            val nextLow = smoothDecay(prev.lowEnergy, targetLow, 0.42f, 0.86f)
            val nextHigh = smoothDecay(prev.highEnergy, targetHigh, 0.42f, 0.86f)
            val nextGr = smoothDecay(prev.clipperGr, targetGr, 0.50f, 0.84f)

            if (abs(prev.lowEnergy - nextLow) > 1e-4f ||
                abs(prev.highEnergy - nextHigh) > 1e-4f ||
                abs(prev.clipperGr - nextGr) > 1e-4f
            ) {
                _transientActivity.value = PuncherTransientActivity(
                    lowEnergy = nextLow,
                    highEnergy = nextHigh,
                    clipperGr = nextGr
                )
            }

            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        syncAllParamsToNative(_uiState.value)
    }

    fun initEngine(sampleRate: Double) {
        dspBridge.init(sampleRate)
        syncAllParamsToNative(_uiState.value)
    }

    fun setPunch(value: Float) {
        val clamped = value.coerceIn(0f, 2f)
        _uiState.update { it.copy(punch = clamped) }
        dspBridge.setPunch(clamped)
    }

    fun setBias(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        _uiState.update { it.copy(bias = clamped) }
        dspBridge.setBias(clamped)
    }

    fun setCurve(curveIndex: Int) {
        val clamped = curveIndex.coerceIn(0, 3)
        _uiState.update { it.copy(curveIndex = clamped) }
        dspBridge.setCurve(clamped)
    }

    fun setClipper(enabled: Boolean) {
        _uiState.update { it.copy(isClipperOn = enabled) }
        dspBridge.setClipper(enabled)
    }

    fun setFilterMode(mode: Int) {
        val clamped = mode.coerceIn(0, 2)
        _uiState.update { it.copy(filterMode = clamped) }
        dspBridge.setFilterMode(clamped)
    }

    fun setFilterIsolate(isolate: Boolean) {
        _uiState.update { it.copy(filterIsolate = isolate) }
        dspBridge.setFilterIsolate(isolate)
    }

    fun startTelemetry() {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            if (isTelemetryActive) return@launch
            isTelemetryActive = true
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    fun stopTelemetry() {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            isTelemetryActive = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }
    }

    private fun syncAllParamsToNative(state: PuncherOneUiState) {
        dspBridge.setPunch(state.punch)
        dspBridge.setBias(state.bias)
        dspBridge.setCurve(state.curveIndex)
        dspBridge.setClipper(state.isClipperOn)
        dspBridge.setFilterMode(state.filterMode)
        dspBridge.setFilterIsolate(state.filterIsolate)
    }

    private fun smoothDecay(prev: Float, target: Float, attackAlpha: Float, releaseDecay: Float): Float {
        val next = if (target >= prev) {
            prev + (target - prev) * attackAlpha
        } else {
            val decayed = prev * releaseDecay
            if (target > decayed) target else decayed
        }
        return if (next < 0.002f && target < 0.002f) 0f else next.coerceIn(0f, 1f)
    }

    override fun onCleared() {
        isTelemetryActive = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        dspBridge.close()
        super.onCleared()
    }
}
