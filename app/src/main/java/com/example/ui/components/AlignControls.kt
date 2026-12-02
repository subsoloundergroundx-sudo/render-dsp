package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.*

/**
 * AlignControls - UI Component for the Align DSP Plugin
 *
 * Professional Stereo Phase Alignment, Coherence & Mono Compatibility Engine.
 */
private inline fun safeNative(crossinline action: () -> Unit) {
    if (DspNative.isNativeLoaded) {
        try {
            action()
        } catch (ignored: Throwable) {}
    }
}

@Composable
fun AlignControls(
    module: DspModuleState? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params
    val anyMap = module?.instanceAny

    var cBypass by remember(stateKey, module?.bypassed) { mutableStateOf(module?.bypassed ?: false) }
    var cSmartMode by remember(stateKey) { mutableStateOf((pMap?.get("smartMode") ?: 0f) > 0.5f) }
    var cAutoAmount by remember(stateKey) { mutableFloatStateOf(pMap?.get("autoAmount") ?: 0.75f) }
    var cMonoLock by remember(stateKey) { mutableStateOf((pMap?.get("monoLock") ?: 1f) > 0.5f) }
    var cOutGainDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("outGainDb") ?: 0.0f) }
    var cBlend by remember(stateKey) { mutableFloatStateOf(pMap?.get("blend") ?: 1.0f) }

    val curBypass = if (isClone) cBypass else AppState.alignBypass
    val curSmartMode = if (isClone) cSmartMode else AppState.alignSmartMode
    val curAutoAmount = if (isClone) cAutoAmount else AppState.alignAutoAmount
    val curMonoLock = if (isClone) cMonoLock else AppState.alignMonoLock
    val curOutGainDb = if (isClone) cOutGainDb else AppState.alignOutGainDb
    val curBlend = if (isClone) cBlend else AppState.alignBlend

    @Suppress("UNCHECKED_CAST")
    val bandPhaseShift: SnapshotStateList<Float> = remember(stateKey) {
        if (isClone && anyMap != null) {
            anyMap.getOrPut("alignPhaseShift") { mutableStateListOf(0f, 0f, 0f, 0f, 0f, 0f) } as SnapshotStateList<Float>
        } else {
            AppState.alignBandPhaseShift
        }
    }
    @Suppress("UNCHECKED_CAST")
    val bandDelayMs: SnapshotStateList<Float> = remember(stateKey) {
        if (isClone && anyMap != null) {
            anyMap.getOrPut("alignDelayMs") { mutableStateListOf(0f, 0f, 0f, 0f, 0f, 0f) } as SnapshotStateList<Float>
        } else {
            AppState.alignBandDelayMs
        }
    }
    @Suppress("UNCHECKED_CAST")
    val bandStereoPreserve: SnapshotStateList<Float> = remember(stateKey) {
        if (isClone && anyMap != null) {
            anyMap.getOrPut("alignStereoPreserve") { mutableStateListOf(1f, 1f, 1f, 1f, 1f, 1f) } as SnapshotStateList<Float>
        } else {
            AppState.alignBandStereoPreserve
        }
    }
    @Suppress("UNCHECKED_CAST")
    val bandBypass: SnapshotStateList<Boolean> = remember(stateKey) {
        if (isClone && anyMap != null) {
            anyMap.getOrPut("alignBandBypass") { mutableStateListOf(false, false, false, false, false, false) } as SnapshotStateList<Boolean>
        } else {
            AppState.alignBandBypass
        }
    }

    var selectedBandIndex by remember(stateKey) { mutableIntStateOf(0) }
    val latestBypass by rememberUpdatedState(curBypass)

    // Live Telemetry from Native DSP Engine
    // 0: globalCorrelation [-1.0 .. 1.0]
    // 1: monoCompatibility [0.0 .. 1.0]
    // 2: phaseQualityScore [0.0 .. 100.0]
    // 3: monoCancellationRisk [0.0 .. 1.0]
    // 4: stereoImbalance [-1.0 .. 1.0]
    // 5..16: 6 bands * (phaseOffsetDeg, correlation)
    var telemetry by remember(stateKey) { mutableStateOf(FloatArray(17)) }
    var goniometerPoints by remember(stateKey) { mutableStateOf(FloatArray(256)) }
    var isAnalyzingAnim by remember(stateKey) { mutableStateOf(false) }

    val telPool = remember(stateKey) { arrayOf(FloatArray(17), FloatArray(17)) }
    val gonioPool = remember(stateKey) { arrayOf(FloatArray(256), FloatArray(256)) }

    // Initial DSP sync + playback-gated polling for real-time oscilloscope & meters
    LaunchedEffect(stateKey, AppState.isAudioPlaying, curBypass) {
        safeNative {
            DspNative.withInstance(18, slotId) {
                DspNative.setAlignBypass(curBypass)
                DspNative.setAlignSmartMode(curSmartMode)
                DspNative.setAlignGlobalParams(curAutoAmount, curMonoLock, curOutGainDb, curBlend)
                for (b in 0 until 6) {
                    DspNative.setAlignBandParams(
                        b,
                        bandPhaseShift[b],
                        bandDelayMs[b],
                        bandStereoPreserve[b],
                        bandBypass[b]
                    )
                }
            }
        }
        if (!AppState.isAudioPlaying || curBypass) return@LaunchedEffect

        var idx = 0
        while (isActive) {
            try {
                if (!latestBypass) {
                    safeNative {
                        DspNative.withInstance(18, slotId) {
                            DspNative.getAlignTelemetry(telPool[idx])
                            DspNative.getAlignGoniometer(gonioPool[idx])
                        }
                    }
                    telemetry = telPool[idx]
                    goniometerPoints = gonioPool[idx]
                    idx = 1 - idx
                }
            } catch (ignored: Throwable) {}
            delay(33) // ~30fps without per-frame heap allocations
        }
    }

    val globalCorrelation = telemetry.getOrElse(0) { 1.0f }.coerceIn(-1.0f, 1.0f)
    val monoCompatibility = telemetry.getOrElse(1) { 1.0f }.coerceIn(0.0f, 1.0f)
    val phaseQualityScore = telemetry.getOrElse(2) { 100.0f }.coerceIn(0.0f, 100.0f)
    val monoCancellationRisk = telemetry.getOrElse(3) { 0.0f }.coerceIn(0.0f, 1.0f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. TOP HEADER & TELEMETRY SUMMARY
        AlignHeaderCard(
            title = if (isClone) "ALIGN #${slotId + 1}" else "ALIGN",
            isBypassed = curBypass,
            globalCorrelation = globalCorrelation,
            monoCompatibility = monoCompatibility,
            phaseQualityScore = phaseQualityScore,
            monoCancellationRisk = monoCancellationRisk,
            onBypassToggle = { bypass ->
                if (isClone) cBypass = bypass else AppState.alignBypass = bypass
                module?.bypassed = bypass
                safeNative {
                    DspNative.withInstance(18, slotId) { DspNative.setAlignBypass(bypass) }
                }
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        )

        // 2. GONIOMETER & CORRELATION VECTOR DISPLAY
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Goniometer Lissajous Scope (Left 60%)
            AlignGoniometerCard(
                points = goniometerPoints,
                correlation = globalCorrelation,
                modifier = Modifier
                    .weight(0.62f)
                    .fillMaxHeight()
            )

            // Correlation Meter & Mono Compatibility Arc (Right 38%)
            AlignMetricsCard(
                correlation = globalCorrelation,
                monoCompatibility = monoCompatibility,
                qualityScore = phaseQualityScore,
                modifier = Modifier
                    .weight(0.38f)
                    .fillMaxHeight()
            )
        }

        // 3. SMART AUTO-ALIGNMENT PANEL
        AlignSmartEngineCard(
            isSmart = curSmartMode,
            autoAmount = curAutoAmount,
            monoLock = curMonoLock,
            isAnalyzing = isAnalyzingAnim,
            onToggleSmart = { enabled ->
                if (isClone) { cSmartMode = enabled; pMap?.put("smartMode", if (enabled) 1f else 0f) }
                else AppState.alignSmartMode = enabled
                safeNative {
                    DspNative.withInstance(18, slotId) { DspNative.setAlignSmartMode(enabled) }
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
            onTriggerAnalyze = {
                safeNative {
                    DspNative.withInstance(18, slotId) { DspNative.triggerAlignAutoAnalyze() }
                }
                isAnalyzingAnim = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onAutoAmountChange = { amt ->
                if (isClone) { cAutoAmount = amt; pMap?.put("autoAmount", amt) }
                else AppState.alignAutoAmount = amt
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignGlobalParams(amt, curMonoLock, curOutGainDb, curBlend)
                    }
                }
            },
            onMonoLockToggle = { lock ->
                if (isClone) { cMonoLock = lock; pMap?.put("monoLock", if (lock) 1f else 0f) }
                else AppState.alignMonoLock = lock
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignGlobalParams(curAutoAmount, lock, curOutGainDb, curBlend)
                    }
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        )

        // 4. FREQUENCY PHASE HEATMAP (6 Bands Overview)
        AlignFrequencyHeatmap(
            telemetry = telemetry,
            selectedBand = selectedBandIndex,
            onSelectBand = { idx ->
                selectedBandIndex = idx
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        )

        // 5. 6-BAND MANUAL CORRECTION MATRIX
        AlignManualMatrixCard(
            bandIndex = selectedBandIndex,
            phaseShift = bandPhaseShift[selectedBandIndex],
            delayMs = bandDelayMs[selectedBandIndex],
            stereoPreserve = bandStereoPreserve[selectedBandIndex],
            isBypassed = bandBypass[selectedBandIndex],
            detectedPhase = telemetry.getOrElse(5 + selectedBandIndex * 2) { 0f },
            bandCorrelation = telemetry.getOrElse(6 + selectedBandIndex * 2) { 1f },
            onPhaseShiftChange = { deg ->
                bandPhaseShift[selectedBandIndex] = deg
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignBandParams(
                            selectedBandIndex,
                            deg,
                            bandDelayMs[selectedBandIndex],
                            bandStereoPreserve[selectedBandIndex],
                            bandBypass[selectedBandIndex]
                        )
                    }
                }
            },
            onDelayChange = { ms ->
                bandDelayMs[selectedBandIndex] = ms
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignBandParams(
                            selectedBandIndex,
                            bandPhaseShift[selectedBandIndex],
                            ms,
                            bandStereoPreserve[selectedBandIndex],
                            bandBypass[selectedBandIndex]
                        )
                    }
                }
            },
            onStereoPreserveChange = { p ->
                bandStereoPreserve[selectedBandIndex] = p
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignBandParams(
                            selectedBandIndex,
                            bandPhaseShift[selectedBandIndex],
                            bandDelayMs[selectedBandIndex],
                            p,
                            bandBypass[selectedBandIndex]
                        )
                    }
                }
            },
            onBypassToggle = { bypass ->
                bandBypass[selectedBandIndex] = bypass
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignBandParams(
                            selectedBandIndex,
                            bandPhaseShift[selectedBandIndex],
                            bandDelayMs[selectedBandIndex],
                            bandStereoPreserve[selectedBandIndex],
                            bypass
                        )
                    }
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
            onInvertPhase = {
                val current = bandPhaseShift[selectedBandIndex]
                val inverted = if (current >= 0) current - 180f else current + 180f
                bandPhaseShift[selectedBandIndex] = inverted
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignBandParams(
                            selectedBandIndex,
                            inverted,
                            bandDelayMs[selectedBandIndex],
                            bandStereoPreserve[selectedBandIndex],
                            bandBypass[selectedBandIndex]
                        )
                    }
                }
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onResetZero = {
                bandPhaseShift[selectedBandIndex] = 0.0f
                bandDelayMs[selectedBandIndex] = 0.0f
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignBandParams(
                            selectedBandIndex,
                            0.0f,
                            0.0f,
                            bandStereoPreserve[selectedBandIndex],
                            bandBypass[selectedBandIndex]
                        )
                    }
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        )

        // 6. GLOBAL OUTPUT & BLEND CONTROLS
        AlignGlobalControlsCard(
            outGainDb = curOutGainDb,
            blend = curBlend,
            onOutGainChange = { gain ->
                if (isClone) { cOutGainDb = gain; pMap?.put("outGainDb", gain) }
                else AppState.alignOutGainDb = gain
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignGlobalParams(curAutoAmount, curMonoLock, gain, curBlend)
                    }
                }
            },
            onBlendChange = { blend ->
                if (isClone) { cBlend = blend; pMap?.put("blend", blend) }
                else AppState.alignBlend = blend
                safeNative {
                    DspNative.withInstance(18, slotId) {
                        DspNative.setAlignGlobalParams(curAutoAmount, curMonoLock, curOutGainDb, blend)
                    }
                }
            }
        )
    }
}

// =========================================================================
// SUB-COMPONENTS & PRECISION VISUALIZERS
// =========================================================================

@Composable
private fun AlignHeaderCard(
    title: String,
    isBypassed: Boolean,
    globalCorrelation: Float,
    monoCompatibility: Float,
    phaseQualityScore: Float,
    monoCancellationRisk: Float,
    onBypassToggle: (Boolean) -> Unit
) {
    val scoreColor = when {
        phaseQualityScore >= 85f -> Color(0xFF00E676) // Green (Pristine)
        phaseQualityScore >= 65f -> Color(0xFFFFD600) // Yellow (Moderate)
        else -> Color(0xFFFF1744)                     // Red (Severe)
    }

    val scoreLabel = when {
        phaseQualityScore >= 90f -> "PRISTINE STEREO"
        phaseQualityScore >= 75f -> "STUDIO COHERENT"
        phaseQualityScore >= 60f -> "MODERATE SMEAR"
        else -> "PHASE HAZARD"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF10141C)),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0xFF263238))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(scoreColor)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = scoreColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = scoreLabel,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = scoreColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Mastering Phase Alignment & Coherence DSP • Transparent 0 dB Ripple",
                    fontSize = 10.sp,
                    color = Color(0xFF90A4AE)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Quality Score Badge
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${phaseQualityScore.toInt()}/100",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = scoreColor,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "QUALITY",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF78909C)
                    )
                }

                // Bypass Button
                Surface(
                    onClick = { onBypassToggle(!isBypassed) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isBypassed) Color(0xFFFF1744).copy(alpha = 0.2f) else Color(0xFF263238),
                    border = BorderStroke(1.dp, if (isBypassed) Color(0xFFFF1744) else Color(0xFF455A64))
                ) {
                    Text(
                        text = if (isBypassed) "BYPASS" else "ACTIVE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isBypassed) Color(0xFFFF5252) else Color(0xFF00E5FF),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

/**
 * Goniometer Lissajous Scope (Mid vs Side vector phase plot)
 */
@Composable
private fun AlignGoniometerCard(
    points: FloatArray,
    correlation: Float,
    modifier: Modifier = Modifier
) {
    val traceColor = when {
        correlation >= 0.6f -> Color(0xFF00E676)
        correlation >= 0.2f -> Color(0xFFFFD600)
        else -> Color(0xFFFF1744)
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0D14)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF1E293B))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GONIOMETER SCOPE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF00E5FF),
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = "L/R POLAR",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF64748B)
                )
            }

            Spacer(Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF06080D))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = min(cx, cy) * 0.90f

                    // 1. Grid & Guide axes
                    // Polar circle
                    drawCircle(
                        color = Color(0xFF1E293B),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(1.dp.toPx())
                    )
                    drawCircle(
                        color = Color(0xFF0F172A),
                        radius = radius * 0.5f,
                        center = Offset(cx, cy),
                        style = Stroke(1.dp.toPx())
                    )

                    // Vertical Axis (M: Mono / In-Phase)
                    drawLine(
                        color = Color(0xFF334155),
                        start = Offset(cx, cy - radius),
                        end = Offset(cx, cy + radius),
                        strokeWidth = 1.dp.toPx()
                    )

                    // Horizontal Axis (S: Side / Out-of-Phase)
                    drawLine(
                        color = Color(0xFF334155),
                        start = Offset(cx - radius, cy),
                        end = Offset(cx + radius, cy),
                        strokeWidth = 1.dp.toPx()
                    )

                    // 45-degree diagonal lines (+L and +R)
                    val diagOffset = radius * 0.7071f
                    drawLine(
                        color = Color(0xFF1E293B),
                        start = Offset(cx - diagOffset, cy - diagOffset),
                        end = Offset(cx + diagOffset, cy + diagOffset),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = Color(0xFF1E293B),
                        start = Offset(cx + diagOffset, cy - diagOffset),
                        end = Offset(cx - diagOffset, cy + diagOffset),
                        strokeWidth = 1.dp.toPx()
                    )

                    // 2. Draw Vector Points
                    // points is an interleaved array: [side0, mid0, side1, mid1, ...]
                    // In-phase signals lie along vertical mid axis (cx, cy - mid)
                    // Side signals deflect along horizontal axis (cx + side, cy)
                    val numPoints = points.size / 2
                    val scale = radius * 1.3f

                    if (numPoints > 1) {
                        val path = Path()
                        var first = true

                        for (i in 0 until numPoints) {
                            val side = points[i * 2]
                            val mid = points[i * 2 + 1]

                            val px = (cx + side * scale).coerceIn(cx - radius, cx + radius)
                            val py = (cy - mid * scale).coerceIn(cy - radius, cy + radius)

                            if (first) {
                                path.moveTo(px, py)
                                first = false
                            } else {
                                path.lineTo(px, py)
                            }

                            // Glowing particle dots
                            if (i % 4 == 0) {
                                drawCircle(
                                    color = traceColor.copy(alpha = 0.5f),
                                    radius = 1.5.dp.toPx(),
                                    center = Offset(px, py)
                                )
                            }
                        }

                        drawPath(
                            path = path,
                            color = traceColor.copy(alpha = 0.85f),
                            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                // Axis Labels
                Text(
                    text = "MONO",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF00E676),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                )
                Text(
                    text = "-S",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF5252),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 4.dp)
                )
                Text(
                    text = "+S",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF5252),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp)
                )
            }
        }
    }
}

/**
 * Precision Correlation Meter & Mono Compatibility Arc
 */
@Composable
private fun AlignMetricsCard(
    correlation: Float,
    monoCompatibility: Float,
    qualityScore: Float,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0D14)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF1E293B))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "PHASE METRICS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF00E5FF),
                letterSpacing = 0.5.sp
            )

            // Correlation Meter (-1.0 to +1.0)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "CORRELATION", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                    val corrFormatted = String.format(Locale.US, "%+.2f", correlation)
                    val corrColor = when {
                        correlation >= 0.6f -> Color(0xFF00E676)
                        correlation >= 0.2f -> Color(0xFFFFD600)
                        else -> Color(0xFFFF1744)
                    }
                    Text(text = corrFormatted, fontSize = 11.sp, fontWeight = FontWeight.Black, color = corrColor, fontFamily = FontFamily.Monospace)
                }

                Spacer(Modifier.height(4.dp))

                // Dual-zone horizontal correlation bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF1E293B))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val midX = w / 2f

                        // Red zone: left half (-1.0 to 0.0)
                        drawRect(color = Color(0x33FF1744), topLeft = Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(midX, h))
                        // Green zone: right half (0.0 to +1.0)
                        drawRect(color = Color(0x3300E676), topLeft = Offset(midX, 0f), size = androidx.compose.ui.geometry.Size(midX, h))

                        // Center line at 0.0
                        drawLine(color = Color(0xFF64748B), start = Offset(midX, 0f), end = Offset(midX, h), strokeWidth = 1.dp.toPx())

                        // Needle indicator: map -1..1 to 0..w
                        val needleX = ((correlation + 1f) / 2f).coerceIn(0f, 1f) * w
                        val needleColor = when {
                            correlation >= 0.6f -> Color(0xFF00E676)
                            correlation >= 0.2f -> Color(0xFFFFD600)
                            else -> Color(0xFFFF1744)
                        }
                        drawCircle(color = needleColor, radius = 4.dp.toPx(), center = Offset(needleX, h / 2f))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "-1", fontSize = 8.sp, color = Color(0xFFFF5252))
                    Text(text = "0", fontSize = 8.sp, color = Color(0xFF64748B))
                    Text(text = "+1", fontSize = 8.sp, color = Color(0xFF00E676))
                }
            }

            // Mono Compatibility Meter (0% to 100%)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "MONO RETENTION", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                    val monoPct = (monoCompatibility * 100f).toInt()
                    val monoColor = if (monoCompatibility >= 0.70f) Color(0xFF00E676) else Color(0xFFFF9100)
                    Text(text = "$monoPct%", fontSize = 11.sp, fontWeight = FontWeight.Black, color = monoColor, fontFamily = FontFamily.Monospace)
                }

                Spacer(Modifier.height(4.dp))

                LinearProgressIndicator(
                    progress = { monoCompatibility },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (monoCompatibility >= 0.70f) Color(0xFF00E676) else Color(0xFFFF9100),
                    trackColor = Color(0xFF1E293B)
                )
            }

            // Bottom status badge
            Surface(
                color = Color(0xFF0F172A),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (correlation >= 0.3f) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (correlation >= 0.3f) Color(0xFF00E676) else Color(0xFFFF1744),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (correlation >= 0.3f) "STEREO COMPATIBLE" else "CANCELLATION RISK",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (correlation >= 0.3f) Color(0xFF00E676) else Color(0xFFFF1744)
                    )
                }
            }
        }
    }
}

/**
 * Smart Auto-Analyze & Auto-Correct Control Card
 */
@Composable
private fun AlignSmartEngineCard(
    isSmart: Boolean,
    autoAmount: Float,
    monoLock: Boolean,
    isAnalyzing: Boolean,
    onToggleSmart: (Boolean) -> Unit,
    onTriggerAnalyze: () -> Unit,
    onAutoAmountChange: (Float) -> Unit,
    onMonoLockToggle: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0E131E)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isSmart) Color(0xFF00E5FF).copy(alpha = 0.5f) else Color(0xFF1E293B))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (isSmart) Color(0xFF00E5FF) else Color(0xFF64748B),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "SMART AUTO-ALIGN ENGINE",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // Smart Mode Toggle
                Switch(
                    checked = isSmart,
                    onCheckedChange = onToggleSmart,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF00E5FF),
                        checkedTrackColor = Color(0xFF00E5FF).copy(alpha = 0.3f),
                        uncheckedThumbColor = Color(0xFF64748B),
                        uncheckedTrackColor = Color(0xFF1E293B)
                    )
                )
            }

            // Action: Run Analysis Button
            Button(
                onClick = onTriggerAnalyze,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSmart) Color(0xFF00E5FF) else Color(0xFF2563EB)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = if (isSmart) Color(0xFF001E2B) else Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isAnalyzing) "ANALYZING STEREO PHASE..." else "DETECT & AUTO-ALIGN PHASE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSmart) Color(0xFF001E2B) else Color.White
                )
            }

            // Controls row: Auto Align Amount & Sub-Bass Mono Lock
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Auto Align Amount Slider (60%)
                Column(modifier = Modifier.weight(0.6f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "CORRECTION AMOUNT", fontSize = 10.sp, color = Color(0xFF94A3B8), fontWeight = FontWeight.SemiBold)
                        Text(text = "${(autoAmount * 100).toInt()}%", fontSize = 10.sp, color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = autoAmount,
                        onValueChange = onAutoAmountChange,
                        valueRange = 0.0f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF00E5FF),
                            activeTrackColor = Color(0xFF00E5FF),
                            inactiveTrackColor = Color(0xFF1E293B)
                        )
                    )
                }

                // Sub Mono Lock Pill (40%)
                Surface(
                    onClick = { onMonoLockToggle(!monoLock) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (monoLock) Color(0xFF00E676).copy(alpha = 0.15f) else Color(0xFF1E293B),
                    border = BorderStroke(1.dp, if (monoLock) Color(0xFF00E676) else Color(0xFF334155)),
                    modifier = Modifier
                        .weight(0.4f)
                        .height(52.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "SUB PHASE LOCK",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = if (monoLock) Color(0xFF00E676) else Color(0xFF94A3B8)
                        )
                        Text(
                            text = if (monoLock) "ENABLED (SAFE)" else "UNLOCKED",
                            fontSize = 8.sp,
                            color = if (monoLock) Color(0xFF00E676) else Color(0xFF64748B)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 6-Band Frequency Phase Heatmap
 */
@Composable
private fun AlignFrequencyHeatmap(
    telemetry: FloatArray,
    selectedBand: Int,
    onSelectBand: (Int) -> Unit
) {
    val bandNames = listOf("SUB", "BASS", "LOW MID", "MID", "HIGH", "AIR")
    val bandFreqs = listOf("< 60 Hz", "60-250 Hz", "250-1k Hz", "1k-4k Hz", "4k-10k Hz", "> 10k Hz")

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FREQUENCY PHASE HEATMAP (6 BANDS)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF00E5FF),
                letterSpacing = 0.5.sp
            )
            Text(
                text = "TAP BAND TO EDIT",
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF64748B)
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(bandNames) { index, name ->
                val isSelected = selectedBand == index
                val phaseDeg = telemetry.getOrElse(5 + index * 2) { 0f }
                val corr = telemetry.getOrElse(6 + index * 2) { 1f }

                val bandColor = when {
                    corr >= 0.6f && abs(phaseDeg) < 30f -> Color(0xFF00E676) // Green (Good)
                    corr >= 0.2f && abs(phaseDeg) < 70f -> Color(0xFFFFD600) // Yellow (Moderate)
                    else -> Color(0xFFFF1744)                                // Red (Severe)
                }

                Surface(
                    onClick = { onSelectBand(index) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) Color(0xFF1E293B) else Color(0xFF0F172A),
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) Color(0xFF00E5FF) else Color(0xFF1E293B)
                    ),
                    modifier = Modifier.width(96.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = name,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isSelected) Color(0xFF00E5FF) else Color.White
                        )
                        Text(
                            text = bandFreqs[index],
                            fontSize = 8.sp,
                            color = Color(0xFF64748B)
                        )

                        Spacer(Modifier.height(2.dp))

                        // Phase Offset Badge
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(bandColor.copy(alpha = 0.15f))
                                .border(1.dp, bandColor.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                .padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = String.format(Locale.US, "%+.0f°", phaseDeg),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = bandColor,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        // Correlation indicator
                        Text(
                            text = String.format(Locale.US, "r: %+.2f", corr),
                            fontSize = 8.sp,
                            color = bandColor,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

/**
 * 6-Band Manual Phase & Delay Correction Matrix Card
 */
@Composable
private fun AlignManualMatrixCard(
    bandIndex: Int,
    phaseShift: Float,
    delayMs: Float,
    stereoPreserve: Float,
    isBypassed: Boolean,
    detectedPhase: Float,
    bandCorrelation: Float,
    onPhaseShiftChange: (Float) -> Unit,
    onDelayChange: (Float) -> Unit,
    onStereoPreserveChange: (Float) -> Unit,
    onBypassToggle: (Boolean) -> Unit,
    onInvertPhase: () -> Unit,
    onResetZero: () -> Unit
) {
    val bandNames = listOf("SUB (< 60Hz)", "BASS (60-250Hz)", "LOW MID (250-1kHz)", "MID (1k-4kHz)", "HIGH (4k-10kHz)", "AIR (> 10kHz)")
    val currentBandName = bandNames.getOrElse(bandIndex) { "BAND #$bandIndex" }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101522)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF263238))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Band Title & Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "MANUAL CORRECTION: $currentBandName",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF00E5FF)
                    )
                    Text(
                        text = "Detected Offset: ${String.format(Locale.US, "%+.1f°", detectedPhase)}  |  Corr: ${String.format(Locale.US, "%+.2f", bandCorrelation)}",
                        fontSize = 9.sp,
                        color = Color(0xFF78909C),
                        fontFamily = FontFamily.Monospace
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Invert 180° button
                    Surface(
                        onClick = onInvertPhase,
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF475569))
                    ) {
                        Text(
                            text = "Ø 180°",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFD600),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }

                    // Reset 0 button
                    Surface(
                        onClick = onResetZero,
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF475569))
                    ) {
                        Text(
                            text = "RESET",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }

                    // Band Bypass
                    Surface(
                        onClick = { onBypassToggle(!isBypassed) },
                        shape = RoundedCornerShape(6.dp),
                        color = if (isBypassed) Color(0xFFFF1744).copy(alpha = 0.2f) else Color(0xFF1E293B),
                        border = BorderStroke(1.dp, if (isBypassed) Color(0xFFFF1744) else Color(0xFF475569))
                    ) {
                        Text(
                            text = if (isBypassed) "MUTED" else "ACTIVE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBypassed) Color(0xFFFF5252) else Color(0xFF00E676),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Divider(color = Color(0xFF1E293B), thickness = 1.dp)

            // 1. Phase Shift Control (-180° to +180°)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "ALL-PASS PHASE ROTATION", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFCBD5E1))
                    Text(
                        text = String.format(Locale.US, "%+.1f°", phaseShift),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF00E5FF),
                        fontFamily = FontFamily.Monospace
                    )
                }
                Slider(
                    value = phaseShift,
                    onValueChange = onPhaseShiftChange,
                    valueRange = -180.0f..180.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF00E5FF),
                        activeTrackColor = Color(0xFF00E5FF),
                        inactiveTrackColor = Color(0xFF1E293B)
                    )
                )
            }

            // 2. Fractional Delay Control (-5.0 ms to +5.0 ms)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "FRACTIONAL DELAY ALIGNMENT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFCBD5E1))
                    val samples = (delayMs * 48.0f).toInt()
                    Text(
                        text = String.format(Locale.US, "%+.2f ms (%+d smp)", delayMs, samples),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF00E676),
                        fontFamily = FontFamily.Monospace
                    )
                }
                Slider(
                    value = delayMs,
                    onValueChange = onDelayChange,
                    valueRange = -5.0f..5.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF00E676),
                        activeTrackColor = Color(0xFF00E676),
                        inactiveTrackColor = Color(0xFF1E293B)
                    )
                )
            }

            // 3. Stereo Preserve Control (0% to 100%)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "STEREO IMAGE PRESERVE (SIDE WIDTH)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFCBD5E1))
                    Text(
                        text = "${(stereoPreserve * 100).toInt()}%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFFFD600),
                        fontFamily = FontFamily.Monospace
                    )
                }
                Slider(
                    value = stereoPreserve,
                    onValueChange = onStereoPreserveChange,
                    valueRange = 0.0f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFFFFD600),
                        activeTrackColor = Color(0xFFFFD600),
                        inactiveTrackColor = Color(0xFF1E293B)
                    )
                )
            }
        }
    }
}

/**
 * Global Output Gain, Dry/Wet Blend, and Offline Quality Card
 */
@Composable
private fun AlignGlobalControlsCard(
    outGainDb: Float,
    blend: Float,
    onOutGainChange: (Float) -> Unit,
    onBlendChange: (Float) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0E131E)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF1E293B))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "MASTER TRIM & BLEND",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF00E5FF),
                letterSpacing = 0.5.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Output Gain (-12 dB to +12 dB)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "OUTPUT TRIM", fontSize = 10.sp, color = Color(0xFF94A3B8), fontWeight = FontWeight.SemiBold)
                        Text(
                            text = String.format(Locale.US, "%+.1f dB", outGainDb),
                            fontSize = 10.sp,
                            color = Color(0xFF00E5FF),
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Slider(
                        value = outGainDb,
                        onValueChange = onOutGainChange,
                        valueRange = -12.0f..12.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF00E5FF),
                            activeTrackColor = Color(0xFF00E5FF),
                            inactiveTrackColor = Color(0xFF1E293B)
                        )
                    )
                }

                // Dry/Wet Blend (0% to 100%)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "DRY / WET MIX", fontSize = 10.sp, color = Color(0xFF94A3B8), fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${(blend * 100).toInt()}%",
                            fontSize = 10.sp,
                            color = Color(0xFF00E676),
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Slider(
                        value = blend,
                        onValueChange = onBlendChange,
                        valueRange = 0.0f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF00E676),
                            activeTrackColor = Color(0xFF00E676),
                            inactiveTrackColor = Color(0xFF1E293B)
                        )
                    )
                }
            }
        }
    }
}
