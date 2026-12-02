package com.example.plugins.ott

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

enum class OttViewMode {
    GRID,
    LIST
}

data class OttBandData(
    val name: String,
    val freqRange: String,
    val color: Color,
    val upward: Float = 0.65f,      // 0..1
    val downward: Float = 0.55f,    // 0..1
    val gainDb: Float = 0.0f,       // -12..+12 dB
    val thresholdDb: Float = -24.0f // -40..0 dB
)

/**
 * OttMultibandPluginUI:
 * Professional 3-Band Upward & Downward Compressor UI.
 * Features:
 * - Fluid, responsive sub-pixel touch sliders with haptics for instantaneous parameter tweaking.
 * - Real-time live audio telemetry driving per-band UP/DOWN meter bars.
 * - Grid vs List view switching with minimized module cards.
 * - Full native DSP synchronization via DspNative.
 */
@Composable
fun OttMultibandPluginUI(
    module: DspModuleState? = null,
    modifier: Modifier = Modifier,
    initialDepth: Float = 1.0f,
    initialTimeScale: Float = 1.0f,
    initialInGain: Float = 0.0f,
    initialOutGain: Float = 0.0f,
    onDepthChange: ((Float) -> Unit)? = null,
    onTimeScaleChange: ((Float) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params
    val anyMap = module?.instanceAny

    var viewMode by remember(stateKey) {
        mutableStateOf(
            if ((pMap?.get("viewMode") ?: 0f) > 0.5f) OttViewMode.LIST else OttViewMode.GRID
        )
    }

    // Global parameters (persisted per instance)
    var globalDepth by remember(stateKey) { mutableFloatStateOf(pMap?.get("depth") ?: initialDepth) }
    var globalTime by remember(stateKey) { mutableFloatStateOf(pMap?.get("timeScale") ?: initialTimeScale) }
    var inGainDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("inGainDb") ?: initialInGain) }
    var outGainDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("outGainDb") ?: initialOutGain) }

    // 3 Multiband Bands: Low, Mid, High (persisted per instance)
    @Suppress("UNCHECKED_CAST")
    val bands: SnapshotStateList<OttBandData> = remember(stateKey) {
        val defaultBands = {
            mutableStateListOf(
                OttBandData(
                    name = "LOW",
                    freqRange = "< 180 Hz",
                    color = Color(0xFF00E5FF),
                    upward = 0.65f,
                    downward = 0.55f,
                    gainDb = 1.2f,
                    thresholdDb = -20f
                ),
                OttBandData(
                    name = "MID",
                    freqRange = "180Hz - 3.5kHz",
                    color = Color(0xFFFFB300),
                    upward = 0.50f,
                    downward = 0.60f,
                    gainDb = 0.0f,
                    thresholdDb = -24f
                ),
                OttBandData(
                    name = "HIGH",
                    freqRange = "> 3.5 kHz",
                    color = Color(0xFFE040FB),
                    upward = 0.70f,
                    downward = 0.65f,
                    gainDb = 0.8f,
                    thresholdDb = -22f
                )
            )
        }
        if (anyMap != null) {
            anyMap.getOrPut("ottBands") { defaultBands() } as SnapshotStateList<OttBandData>
        } else {
            defaultBands()
        }
    }

    // Telemetry meters for real-time visualization: [lowGr, lowUp, midGr, midUp, highGr, highUp]
    var telemetryMeters by remember(stateKey) { mutableStateOf(floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)) }

    // Sync initial state to DSP & start playback-gated telemetry polling
    LaunchedEffect(stateKey, AppState.isAudioPlaying) {
        if (DspNative.isNativeLoaded) {
            try {
                val bypass = if (isClone) (module?.bypassed ?: false) else AppState.ottBypass
                DspNative.withInstance(19, slotId) {
                    DspNative.setOttBypass(bypass)
                    DspNative.setOttGlobal(globalDepth, globalTime, inGainDb, outGainDb)
                    bands.forEachIndexed { idx, band ->
                        DspNative.setOttBand(idx, band.upward, band.downward, band.gainDb, band.thresholdDb)
                    }
                }
            } catch (_: Throwable) {}
        }
        if (!AppState.isAudioPlaying) {
            telemetryMeters = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)
            return@LaunchedEffect
        }
        while (isActive) {
            try {
                if (DspNative.isNativeLoaded) {
                    val data = DspNative.withInstance(19, slotId) {
                        DspNative.getOttTelemetry()
                    }
                    if (data.size >= 6) {
                        telemetryMeters = data
                    }
                }
            } catch (_: Exception) {}
            delay(33) // ~30 FPS telemetry refresh
        }
    }

    // Helper to push band change to native DSP
    val updateBandParam = { bandIndex: Int, newBand: OttBandData ->
        bands[bandIndex] = newBand
        if (DspNative.isNativeLoaded) {
            try {
                DspNative.withInstance(19, slotId) {
                    DspNative.setOttBand(bandIndex, newBand.upward, newBand.downward, newBand.gainDb, newBand.thresholdDb)
                }
            } catch (_: Throwable) {}
        }
    }

    val ottAccent = AppState.invertedAccentColor

    Surface(
        color = Color(0xFF0E1117),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color(0xFF232834)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Bar: Status, Mode Tag, and View Mode Toggle (Grid vs List)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = ottAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(0.5.dp, ottAccent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "UP / DOWN 3-BAND",
                            color = ottAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Grid / List Toggle Switch
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF141822),
                    border = BorderStroke(0.8.dp, Color(0xFF2B3344))
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                viewMode = OttViewMode.GRID
                                pMap?.put("viewMode", 0f)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            shape = RoundedCornerShape(4.dp),
                            color = if (viewMode == OttViewMode.GRID) Color(0xFF00E5FF).copy(alpha = 0.25f) else Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.GridView,
                                    contentDescription = "Grid View",
                                    tint = if (viewMode == OttViewMode.GRID) Color(0xFF00E5FF) else Color.Gray,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    "GRID",
                                    color = if (viewMode == OttViewMode.GRID) Color(0xFF00E5FF) else Color.Gray,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                viewMode = OttViewMode.LIST
                                pMap?.put("viewMode", 1f)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            shape = RoundedCornerShape(4.dp),
                            color = if (viewMode == OttViewMode.LIST) Color(0xFF00E5FF).copy(alpha = 0.25f) else Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.ViewList,
                                    contentDescription = "List View",
                                    tint = if (viewMode == OttViewMode.LIST) Color(0xFF00E5FF) else Color.Gray,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    "LIST",
                                    color = if (viewMode == OttViewMode.LIST) Color(0xFF00E5FF) else Color.Gray,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Global Master Controls: DEPTH, TIME, IN GAIN, OUT GAIN
            Surface(
                color = Color(0xFF10141D),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.6.dp, Color(0xFF222B3A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Global DEPTH Slider
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("DEPTH", color = Color(0xFF90A4AE), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                Text("${(globalDepth * 100).toInt()}%", color = Color(0xFF00E5FF), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                            }
                            OttTouchSlider(
                                value = globalDepth,
                                onValueChange = {
                                    globalDepth = it
                                    pMap?.put("depth", it)
                                    DspNative.withInstance(19, slotId) {
                                        DspNative.setOttGlobal(globalDepth, globalTime, inGainDb, outGainDb)
                                    }
                                    onDepthChange?.invoke(it)
                                },
                                activeColor = Color(0xFF00E5FF),
                                modifier = Modifier.fillMaxWidth().height(24.dp)
                            )
                        }

                        // Global TIME Slider
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("TIME SCALE", color = Color(0xFF90A4AE), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                Text("${(globalTime * 100).toInt()}%", color = Color(0xFFFFB300), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                            }
                            OttTouchSlider(
                                value = (globalTime - 0.1f) / 4.9f,
                                onValueChange = { norm ->
                                    globalTime = 0.1f + norm * 4.9f
                                    pMap?.put("timeScale", globalTime)
                                    DspNative.withInstance(19, slotId) {
                                        DspNative.setOttGlobal(globalDepth, globalTime, inGainDb, outGainDb)
                                    }
                                    onTimeScaleChange?.invoke(globalTime)
                                },
                                activeColor = Color(0xFFFFB300),
                                modifier = Modifier.fillMaxWidth().height(24.dp)
                            )
                        }
                    }

                    // Secondary row: IN / OUT TRIM
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // In Gain
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("IN:", color = Color.Gray, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            OttTouchSlider(
                                value = (inGainDb + 12f) / 24f,
                                onValueChange = {
                                    inGainDb = (it * 24f) - 12f
                                    pMap?.put("inGainDb", inGainDb)
                                    DspNative.withInstance(19, slotId) {
                                        DspNative.setOttGlobal(globalDepth, globalTime, inGainDb, outGainDb)
                                    }
                                },
                                activeColor = Color(0xFF81C784),
                                modifier = Modifier.weight(1f).height(20.dp)
                            )
                            Text(
                                String.format("%+.1fdB", inGainDb),
                                color = Color.White,
                                fontSize = 8.sp,
                                modifier = Modifier.width(36.dp)
                            )
                        }

                        // Out Gain
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("OUT:", color = Color.Gray, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            OttTouchSlider(
                                value = (outGainDb + 12f) / 24f,
                                onValueChange = {
                                    outGainDb = (it * 24f) - 12f
                                    pMap?.put("outGainDb", outGainDb)
                                    DspNative.withInstance(19, slotId) {
                                        DspNative.setOttGlobal(globalDepth, globalTime, inGainDb, outGainDb)
                                    }
                                },
                                activeColor = Color(0xFF64B5F6),
                                modifier = Modifier.weight(1f).height(20.dp)
                            )
                            Text(
                                String.format("%+.1fdB", outGainDb),
                                color = Color.White,
                                fontSize = 8.sp,
                                modifier = Modifier.width(36.dp)
                            )
                        }
                    }
                }
            }

            // OTT BANDS: GRID vs LIST MODE
            if (viewMode == OttViewMode.GRID) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bands.forEachIndexed { index, band ->
                        val meterGr = telemetryMeters.getOrElse(index * 2) { 0f }
                        val meterUp = telemetryMeters.getOrElse(index * 2 + 1) { 0f }

                        OttBandGridCard(
                            band = band,
                            meterGr = meterGr,
                            meterUp = meterUp,
                            onBandChange = { updated -> updateBandParam(index, updated) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bands.forEachIndexed { index, band ->
                        val meterGr = telemetryMeters.getOrElse(index * 2) { 0f }
                        val meterUp = telemetryMeters.getOrElse(index * 2 + 1) { 0f }

                        OttBandListRow(
                            band = band,
                            meterGr = meterGr,
                            meterUp = meterUp,
                            onBandChange = { updated -> updateBandParam(index, updated) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * OttBandGridCard:
 * Minimized vertical card with interactive UP/DOWN sliders, real-time live bouncing meters,
 * frequency badges, and gain trim.
 */
@Composable
private fun OttBandGridCard(
    band: OttBandData,
    meterGr: Float,
    meterUp: Float,
    onBandChange: (OttBandData) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF111520),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, band.color.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Header: Name + Freq Range
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(band.name, color = band.color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(band.freqRange, color = Color.Gray, fontSize = 7.sp)
            }

            // Real-Time Visualizer Meters: Upward Boost (Cyan) vs Downward Reduction (Red)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF080A0F))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Live UP Meter (Upward expansion boost)
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("UP", color = Color(0xFF00E5FF), fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF15222E)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        val boostNorm = (meterUp / 14f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(boostNorm)
                                .background(Brush.verticalGradient(listOf(Color(0xFF00E5FF), Color(0xFF00B0FF))))
                        )
                    }
                }

                // Live DOWN Meter (Downward compression gain reduction)
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("DN", color = Color(0xFFFF5252), fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF2E1519)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        val grNorm = (meterGr / 18f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(grNorm)
                                .background(Brush.verticalGradient(listOf(Color(0xFFFF5252), Color(0xFFD50000))))
                        )
                    }
                }
            }

            // Upward Compression Slider
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("UPWARD", color = Color(0xFF00E5FF), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                    Text("${(band.upward * 100).toInt()}%", color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                }
                OttTouchSlider(
                    value = band.upward,
                    onValueChange = { onBandChange(band.copy(upward = it)) },
                    activeColor = Color(0xFF00E5FF),
                    modifier = Modifier.fillMaxWidth().height(22.dp)
                )
            }

            // Downward Compression Slider
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("DOWNWARD", color = Color(0xFFFF5252), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                    Text("${(band.downward * 100).toInt()}%", color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                }
                OttTouchSlider(
                    value = band.downward,
                    onValueChange = { onBandChange(band.copy(downward = it)) },
                    activeColor = Color(0xFFFF5252),
                    modifier = Modifier.fillMaxWidth().height(22.dp)
                )
            }

            // Band Gain Trim Slider (-12 to +12 dB)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("TRIM", color = Color.Gray, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                    Text(String.format("%+.1fdB", band.gainDb), color = Color.LightGray, fontSize = 7.5.sp)
                }
                OttTouchSlider(
                    value = (band.gainDb + 12f) / 24f,
                    onValueChange = {
                        val newDb = (it * 24f) - 12f
                        onBandChange(band.copy(gainDb = newDb))
                    },
                    activeColor = band.color,
                    modifier = Modifier.fillMaxWidth().height(20.dp)
                )
            }
        }
    }
}

/**
 * OttBandListRow:
 * Minimized horizontal row for ultra-compact vertical spacing.
 */
@Composable
private fun OttBandListRow(
    band: OttBandData,
    meterGr: Float,
    meterUp: Float,
    onBandChange: (OttBandData) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF111520),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, band.color.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Band badge
            Column(modifier = Modifier.width(55.dp)) {
                Text(band.name, color = band.color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(band.freqRange, color = Color.Gray, fontSize = 6.8.sp)
            }

            // Mini Meters (UP & DN)
            Row(
                modifier = Modifier
                    .width(24.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF080A0F))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // UP
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().background(Color(0xFF15222E)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight((meterUp / 14f).coerceIn(0f, 1f))
                            .background(Color(0xFF00E5FF))
                    )
                }
                // DN
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().background(Color(0xFF2E1519)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight((meterGr / 18f).coerceIn(0f, 1f))
                            .background(Color(0xFFFF5252))
                    )
                }
            }

            // UPWARD Slider
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("UP:", color = Color(0xFF00E5FF), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                OttTouchSlider(
                    value = band.upward,
                    onValueChange = { onBandChange(band.copy(upward = it)) },
                    activeColor = Color(0xFF00E5FF),
                    modifier = Modifier.weight(1f).height(20.dp)
                )
                Text("${(band.upward * 100).toInt()}%", color = Color.White, fontSize = 8.sp, modifier = Modifier.width(28.dp))
            }

            // DOWNWARD Slider
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("DN:", color = Color(0xFFFF5252), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                OttTouchSlider(
                    value = band.downward,
                    onValueChange = { onBandChange(band.copy(downward = it)) },
                    activeColor = Color(0xFFFF5252),
                    modifier = Modifier.weight(1f).height(20.dp)
                )
                Text("${(band.downward * 100).toInt()}%", color = Color.White, fontSize = 8.sp, modifier = Modifier.width(28.dp))
            }
        }
    }
}

/**
 * OttTouchSlider:
 * High-performance, ultra-responsive touch slider component.
 * Uses pointerInput directly with zero size constraints or material clipping,
 * delivering 100% immediate tactile response for audio parameters.
 */
@Composable
fun OttTouchSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color(0xFF00E5FF),
    trackColor: Color = Color(0xFF1A2230),
    knobColor: Color = Color.White
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val width = size.width.toFloat()
                    if (width > 0) {
                        val newNormalized = (offset.x / width).coerceIn(0f, 1f)
                        onValueChange(newNormalized)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val width = size.width.toFloat()
                        if (width > 0) {
                            val newNormalized = (offset.x / width).coerceIn(0f, 1f)
                            onValueChange(newNormalized)
                        }
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, _ ->
                        change.consume()
                        val width = size.width.toFloat()
                        if (width > 0) {
                            val newNormalized = (change.position.x / width).coerceIn(0f, 1f)
                            onValueChange(newNormalized)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackHeight = 4.dp.toPx()
            val knobRadius = if (isDragging) 6.dp.toPx() else 5.dp.toPx()
            val yCenter = size.height / 2f
            val clampedVal = value.coerceIn(0f, 1f)

            // Inactive Track
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, yCenter - trackHeight / 2f),
                size = Size(size.width, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            )

            // Active Track
            val activeWidth = size.width * clampedVal
            if (activeWidth > 0) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(activeColor.copy(alpha = 0.7f), activeColor)
                    ),
                    topLeft = Offset(0f, yCenter - trackHeight / 2f),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                )
            }

            // Knob Glow
            if (isDragging) {
                drawCircle(
                    color = activeColor.copy(alpha = 0.35f),
                    radius = knobRadius * 1.8f,
                    center = Offset(activeWidth, yCenter)
                )
            }

            // Knob
            drawCircle(
                color = knobColor,
                radius = knobRadius,
                center = Offset(activeWidth, yCenter)
            )

            drawCircle(
                color = activeColor,
                radius = knobRadius * 0.5f,
                center = Offset(activeWidth, yCenter)
            )
        }
    }
}
