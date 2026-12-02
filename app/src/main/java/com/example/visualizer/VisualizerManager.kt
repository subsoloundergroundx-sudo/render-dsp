package com.example.visualizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.layout.MonitorMode

/**
 * Data structure representing a snapshot of the visualizer analysis state,
 * specifically target deviation and frequency response, to allow freezing
 * and A/B comparison across signal chain DSP adjustments.
 */
data class VisualizerSnapshot(
    val id: String = System.currentTimeMillis().toString(),
    val timestampMs: Long = System.currentTimeMillis(),
    val label: String = "Snapshot",
    val targetName: String = "",
    val deviationCurve: FloatArray = FloatArray(64),
    val currentCurve: FloatArray = FloatArray(64),
    val bassDiffDb: Float = 0f,
    val midDiffDb: Float = 0f,
    val highDiffDb: Float = 0f,
    val correlation: Float = 0f,
    val stereoWidth: Float = 0f
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as VisualizerSnapshot
        return id == other.id && timestampMs == other.timestampMs
    }

    override fun hashCode(): Int {
        return id.hashCode()
    }
}

/**
 * VisualizerManager manages visualizer selection, active modes,
 * and the Snapshot A/B comparison state across visualizers.
 */
object VisualizerManager {
    // Current active visualizer mode
    var activeMode by mutableStateOf(MonitorMode.COMBINED)

    // Frozen snapshot for A/B comparison against modified DSP chain
    var activeSnapshot by mutableStateOf<VisualizerSnapshot?>(null)
    var isSnapshotFrozen by mutableStateOf(false)
    var showSnapshotOverlay by mutableStateOf(true)

    /**
     * Captures a snapshot of the current analyzer state.
     */
    fun captureSnapshot(
        label: String = "Snap ${System.currentTimeMillis() % 10000}",
        targetName: String,
        deviation: FloatArray,
        currentCurve: FloatArray,
        bassDiffDb: Float,
        midDiffDb: Float,
        highDiffDb: Float,
        correlation: Float = 0f,
        stereoWidth: Float = 0f
    ): VisualizerSnapshot {
        val snap = VisualizerSnapshot(
            id = System.currentTimeMillis().toString(),
            timestampMs = System.currentTimeMillis(),
            label = label,
            targetName = targetName,
            deviationCurve = deviation.clone(),
            currentCurve = currentCurve.clone(),
            bassDiffDb = bassDiffDb,
            midDiffDb = midDiffDb,
            highDiffDb = highDiffDb,
            correlation = correlation,
            stereoWidth = stereoWidth
        )
        activeSnapshot = snap
        isSnapshotFrozen = true
        showSnapshotOverlay = true
        return snap
    }

    /**
     * Clears or unfreezes the current comparison snapshot.
     */
    fun clearSnapshot() {
        activeSnapshot = null
        isSnapshotFrozen = false
    }

    /**
     * Toggles visibility of the frozen snapshot overlay curve.
     */
    fun toggleSnapshotOverlay() {
        showSnapshotOverlay = !showSnapshotOverlay
    }

    /**
     * Selects an active visualizer mode.
     */
    fun select(mode: MonitorMode) {
        activeMode = mode
    }
}
