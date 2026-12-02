package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspNative
import com.example.preset.PresetManager
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private val BackgroundCard = Color(0xFF141416)
private val SurfaceDark = Color(0xFF1C1C1F)
private val BorderDark = Color(0xFF2C2C30)
private val NeonCyan = Color(0xFF00E5FF)
private val NeonCoral = Color(0xFFFF5252)
private val NeonGreen = Color(0xFF00E676)
private val AmberYellow = Color(0xFFFFD600)
private val TextSecondary = Color(0xFF9E9E9E)

@Composable
fun TransientStereoEnhancerControls(
    module: com.example.DspModuleState? = null,
    occurrenceIndex: Int = 0
) {
    val slotId = module?.slotId ?: occurrenceIndex
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    var lowMidFreq by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("lowMidFreq") ?: AppState.tseLowMidFreq)
    }
    var midHighFreq by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("midHighFreq") ?: AppState.tseMidHighFreq)
    }
    var slope by remember(stateKey) {
        mutableIntStateOf(module?.params?.get("slope")?.toInt() ?: AppState.tseCrossoverSlope)
    }
    var sensitivity by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("sensitivity") ?: AppState.tseSensitivity)
    }
    var threshold by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("threshold") ?: AppState.tseThreshold)
    }
    var decayMs by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("decayMs") ?: AppState.tseTransientDecayMs)
    }
    var widthLow by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("widthLow") ?: AppState.tseBandWidths.getOrElse(0) { 1.0f })
    }
    var widthMid by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("widthMid") ?: AppState.tseBandWidths.getOrElse(1) { 1.6f })
    }
    var widthHigh by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("widthHigh") ?: AppState.tseBandWidths.getOrElse(2) { 2.0f })
    }
    var phaseThresh by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("phaseThresh") ?: AppState.tsePhaseSafetyThreshold)
    }
    var phaseEnabled by remember(stateKey) {
        mutableStateOf((module?.params?.get("phaseEnabled") ?: if (AppState.tsePhaseSafetyEnabled) 1f else 0f) > 0.5f)
    }
    var blend by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("blend") ?: AppState.tseBlend)
    }
    val bypass = module?.bypassed ?: AppState.tseBypass

    // Telemetry state
    var correlation by remember(stateKey) { mutableFloatStateOf(1.0f) }
    var transLow by remember(stateKey) { mutableFloatStateOf(0.0f) }
    var transMid by remember(stateKey) { mutableFloatStateOf(0.0f) }
    var transHigh by remember(stateKey) { mutableFloatStateOf(0.0f) }
    var safetyReduction by remember(stateKey) { mutableFloatStateOf(0.0f) }

    // Sync parameters to Native C++ DSP & update module parameter state
    LaunchedEffect(
        bypass, lowMidFreq, midHighFreq, slope, sensitivity, threshold, decayMs,
        widthLow, widthMid, widthHigh, phaseThresh, phaseEnabled, blend, slotId, module?.instanceId
    ) {
        module?.let { m ->
            m.params["lowMidFreq"] = lowMidFreq
            m.params["midHighFreq"] = midHighFreq
            m.params["slope"] = slope.toFloat()
            m.params["sensitivity"] = sensitivity
            m.params["threshold"] = threshold
            m.params["decayMs"] = decayMs
            m.params["widthLow"] = widthLow
            m.params["widthMid"] = widthMid
            m.params["widthHigh"] = widthHigh
            m.params["phaseThresh"] = phaseThresh
            m.params["phaseEnabled"] = if (phaseEnabled) 1f else 0f
            m.params["blend"] = blend
        }
        if (slotId == 0) {
            DspNative.setTSEBypass(bypass)
            DspNative.setTSELowMidFreq(lowMidFreq)
            DspNative.setTSEMidHighFreq(midHighFreq)
            DspNative.setTSECrossoverSlope(slope)
            DspNative.setTSESensitivity(sensitivity)
            DspNative.setTSEThreshold(threshold)
            DspNative.setTSETransientDecay(decayMs)
            DspNative.setTSEBandWidth(0, widthLow)
            DspNative.setTSEBandWidth(1, widthMid)
            DspNative.setTSEBandWidth(2, widthHigh)
            DspNative.setTSEPhaseSafetyThreshold(phaseThresh)
            DspNative.setTSEPhaseSafetyEnabled(phaseEnabled)
            DspNative.setTSEBlend(blend)
        } else {
            DspNative.setTSEInstanceParams(
                slotId,
                bypass, lowMidFreq, midHighFreq, slope, sensitivity, threshold, decayMs,
                widthLow, widthMid, widthHigh, phaseThresh, phaseEnabled, blend
            )
        }
    }

    // Playback-gated telemetry poll loop (30 FPS)
    LaunchedEffect(module?.instanceId, slotId, AppState.isAudioPlaying, bypass) {
        if (!AppState.isAudioPlaying || bypass) {
            correlation = 1.0f
            transLow = 0f
            transMid = 0f
            transHigh = 0f
            safetyReduction = 0f
            return@LaunchedEffect
        }
        val tele = FloatArray(5)
        while (true) {
            DspNative.withInstance(10, slotId) {
                DspNative.getTSETelemetry(tele)
            }
            correlation = tele[0]
            transLow = tele[1]
            transMid = tele[2]
            transHigh = tele[3]
            safetyReduction = tele[4]
            delay(33)
        }
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // === 1. REAL-TIME PHASE CORRELATION & TRANSIENT METERS ===
        PhaseCorrelationVisualizerCard(
            correlation = correlation,
            transLow = transLow,
            transMid = transMid,
            transHigh = transHigh,
            safetyReduction = safetyReduction,
            safetyThreshold = phaseThresh,
            safetyEnabled = phaseEnabled,
            lowMidFreq = lowMidFreq,
            midHighFreq = midHighFreq
        )

        // === 2. CROSSOVER FILTER SECTION ===
        CrossoverSectionCard(
            lowMidFreq = lowMidFreq,
            midHighFreq = midHighFreq,
            slope = slope,
            onLowMidChange = {
                lowMidFreq = it
                if (slotId == 0) AppState.tseLowMidFreq = it
                module?.params?.put("lowMidFreq", it)
                PresetManager.markModified()
            },
            onMidHighChange = {
                midHighFreq = it
                if (slotId == 0) AppState.tseMidHighFreq = it
                module?.params?.put("midHighFreq", it)
                PresetManager.markModified()
            },
            onSlopeChange = {
                slope = it
                if (slotId == 0) AppState.tseCrossoverSlope = it
                module?.params?.put("slope", it.toFloat())
                PresetManager.markModified()
            }
        )

        // === 3. TRANSIENT ENVELOPE DETECTION SECTION ===
        TransientDetectionCard(
            sensitivity = sensitivity,
            threshold = threshold,
            decayMs = decayMs,
            onSensitivityChange = {
                sensitivity = it
                if (slotId == 0) AppState.tseSensitivity = it
                module?.params?.put("sensitivity", it)
                PresetManager.markModified()
            },
            onThresholdChange = {
                threshold = it
                if (slotId == 0) AppState.tseThreshold = it
                module?.params?.put("threshold", it)
                PresetManager.markModified()
            },
            onDecayChange = {
                decayMs = it
                if (slotId == 0) AppState.tseTransientDecayMs = it
                module?.params?.put("decayMs", it)
                PresetManager.markModified()
            }
        )

        // === 4. PEAK-DRIVEN STEREO WIDENING (M/S EXPANSION) ===
        StereoWideningBandsCard(
            widthLow = widthLow,
            widthMid = widthMid,
            widthHigh = widthHigh,
            onWidthChange = { band, w ->
                when (band) {
                    0 -> { widthLow = w; module?.params?.put("widthLow", w) }
                    1 -> { widthMid = w; module?.params?.put("widthMid", w) }
                    2 -> { widthHigh = w; module?.params?.put("widthHigh", w) }
                }
                if (slotId == 0 && band in AppState.tseBandWidths.indices) {
                    AppState.tseBandWidths[band] = w
                }
                PresetManager.markModified()
            }
        )

        // === 5. PHASE-SAFE PROTECTION (M/S SAFETY NET) ===
        PhaseSafetyNetCard(
            enabled = phaseEnabled,
            threshold = phaseThresh,
            safetyReduction = safetyReduction,
            onToggle = {
                phaseEnabled = it
                if (slotId == 0) AppState.tsePhaseSafetyEnabled = it
                module?.params?.put("phaseEnabled", if (it) 1f else 0f)
                PresetManager.markModified()
            },
            onThresholdChange = {
                phaseThresh = it
                if (slotId == 0) AppState.tsePhaseSafetyThreshold = it
                module?.params?.put("phaseThresh", it)
                PresetManager.markModified()
            }
        )

        // === 6. STEREO BLEND & OUTPUT ===
        StereoBlendCard(
            blend = blend,
            onBlendChange = {
                blend = it
                if (slotId == 0) AppState.tseBlend = it
                module?.params?.put("blend", it)
                PresetManager.markModified()
            }
        )
    }
}

/**
 * Real-Time Visualizer displaying Phase Correlation Needle, Safety Threshold Zone,
 * and 3-Band Instantaneous Transient Bursts.
 */
@Composable
private fun PhaseCorrelationVisualizerCard(
    correlation: Float,
    transLow: Float,
    transMid: Float,
    transHigh: Float,
    safetyReduction: Float,
    safetyThreshold: Float,
    safetyEnabled: Boolean,
    lowMidFreq: Float,
    midHighFreq: Float
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundCard),
        border = BorderStroke(1.dp, BorderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.SurroundSound,
                        contentDescription = null,
                        tint = AppState.invertedAccentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "PHASE CORRELATION & TRANSIENTS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = 0.8.sp
                    )
                }

                // Numeric correlation badge
                val corrColor = when {
                    correlation >= 0.5f -> NeonGreen
                    correlation >= safetyThreshold -> AmberYellow
                    else -> NeonCoral
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = corrColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, corrColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "r = ${String.format(Locale.US, "%+.2f", correlation)}",
                        color = corrColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Real-Time Correlation Needle Bar
            val animatedCorr by animateFloatAsState(targetValue = correlation, label = "corr")
            val tickPositions = remember { floatArrayOf(0.0f, 0.25f, 0.5f, 0.75f, 1.0f) }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0D0D10))
            ) {
                val w = size.width
                val h = size.height

                // Draw correlation zones (-1 to +1)
                val safeX = ((safetyThreshold + 1.0f) / 2.0f) * w

                // Danger zone (below safe threshold)
                drawRect(
                    color = NeonCoral.copy(alpha = 0.15f),
                    topLeft = Offset(0f, 0f),
                    size = Size(safeX, h)
                )

                // Safe zone (above safe threshold)
                drawRect(
                    color = NeonGreen.copy(alpha = 0.12f),
                    topLeft = Offset(safeX, 0f),
                    size = Size(w - safeX, h)
                )

                // Scale ticks (-1.0, -0.5, 0.0, +0.5, +1.0)
                for (pos in tickPositions) {
                    val x = pos * w
                    drawLine(
                        color = Color.White.copy(alpha = 0.2f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f
                    )
                }

                // Safety Threshold Line
                drawLine(
                    color = AmberYellow,
                    start = Offset(safeX, 0f),
                    end = Offset(safeX, h),
                    strokeWidth = 2f
                )

                // Active Correlation Indicator
                val needleX = ((animatedCorr.coerceIn(-1.0f, 1.0f) + 1.0f) / 2.0f) * w
                val needleColor = if (animatedCorr >= safetyThreshold) NeonCyan else NeonCoral

                drawCircle(
                    color = needleColor,
                    radius = h * 0.38f,
                    center = Offset(needleX, h * 0.5f)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(needleX, 0f),
                    end = Offset(needleX, h),
                    strokeWidth = 2.5f
                )
            }

            // Legend labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("-1.0 (Out of Phase)", fontSize = 9.sp, color = NeonCoral)
                Text("0.0 (Stereo)", fontSize = 9.sp, color = TextSecondary)
                Text("+1.0 (Mono Phase)", fontSize = 9.sp, color = NeonGreen)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3-Band Transient Activity Bursts
            Text(
                "TRANSIENT PEAK BURSTS PER BAND",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
                letterSpacing = 0.6.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BandTransientMeter(
                    bandName = "LOW (<${lowMidFreq.roundToInt()}Hz)",
                    transient = transLow,
                    activeColor = Color(0xFF388E3C),
                    modifier = Modifier.weight(1f)
                )
                BandTransientMeter(
                    bandName = "MID (${lowMidFreq.roundToInt()}-${midHighFreq.roundToInt()}Hz)",
                    transient = transMid,
                    activeColor = Color(0xFFFFA000),
                    modifier = Modifier.weight(1f)
                )
                BandTransientMeter(
                    bandName = "HIGH (>${midHighFreq.roundToInt()}Hz)",
                    transient = transHigh,
                    activeColor = Color(0xFF00B0FF),
                    modifier = Modifier.weight(1f)
                )
            }

            // Phase Safety Trigger Notice
            AnimatedVisibility(visible = safetyEnabled && safetyReduction > 0.05f) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(NeonCoral.copy(alpha = 0.15f))
                        .border(1.dp, NeonCoral.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        tint = NeonCoral,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SAFETY NET CLAMPING: -${String.format(Locale.US, "%.0f%%", safetyReduction * 100f)} Side Gain to prevent mono cancellation",
                        color = NeonCoral,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun BandTransientMeter(
    bandName: String,
    transient: Float,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val animTrans by animateFloatAsState(targetValue = transient.coerceIn(0f, 1f), label = "meter")
    Column(modifier = modifier) {
        Text(
            text = bandName,
            fontSize = 9.sp,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 1,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(SurfaceDark)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animTrans)
                    .background(
                        Brush.horizontalGradient(
                            listOf(activeColor.copy(alpha = 0.6f), activeColor)
                        )
                    )
            )
        }
    }
}

/**
 * Crossover Split Frequencies and Slope Selection Card
 */
@Composable
private fun CrossoverSectionCard(
    lowMidFreq: Float,
    midHighFreq: Float,
    slope: Int,
    onLowMidChange: (Float) -> Unit,
    onMidHighChange: (Float) -> Unit,
    onSlopeChange: (Int) -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundCard),
        border = BorderStroke(1.dp, BorderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "FREQUENCY CROSSOVERS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 0.8.sp
                )

                // Slope Pill Switch (12 dB LR2 vs 24 dB LR4)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceDark)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SlopeButton(
                        text = "12 dB (LR2)",
                        isSelected = slope == 0,
                        onClick = { onSlopeChange(0) }
                    )
                    SlopeButton(
                        text = "24 dB (LR4)",
                        isSelected = slope == 1,
                        onClick = { onSlopeChange(1) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Low-Mid Crossover Slider
            ControlSlider(
                title = "Low / Mid Crossover",
                value = lowMidFreq,
                displayValue = "${lowMidFreq.roundToInt()} Hz",
                valueRange = 60f..1000f,
                accentColor = Color(0xFF388E3C),
                onValueChange = onLowMidChange
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Mid-High Crossover Slider
            ControlSlider(
                title = "Mid / High Crossover",
                value = midHighFreq,
                displayValue = "${midHighFreq.roundToInt()} Hz",
                valueRange = 1000f..12000f,
                accentColor = Color(0xFF00B0FF),
                onValueChange = onMidHighChange
            )
        }
    }
}

@Composable
private fun SlopeButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (isSelected) AppState.invertedAccentColor else Color.Transparent
    val textColor = if (isSelected) Color.Black else TextSecondary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = textColor
        )
    }
}

/**
 * Multi-Band Transient Detection Envelope Controls
 */
@Composable
private fun TransientDetectionCard(
    sensitivity: Float,
    threshold: Float,
    decayMs: Float,
    onSensitivityChange: (Float) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onDecayChange: (Float) -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundCard),
        border = BorderStroke(1.dp, BorderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                "TRANSIENT ENVELOPE DETECTOR",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            ControlSlider(
                title = "Transient Sensitivity",
                value = sensitivity,
                displayValue = String.format(Locale.US, "%.1fx", sensitivity),
                valueRange = 0.1f..3.0f,
                accentColor = NeonCyan,
                onValueChange = onSensitivityChange
            )

            Spacer(modifier = Modifier.height(8.dp))

            ControlSlider(
                title = "Detection Threshold",
                value = threshold,
                displayValue = String.format(Locale.US, "%.2f", threshold),
                valueRange = 0.01f..0.50f,
                accentColor = AmberYellow,
                onValueChange = onThresholdChange
            )

            Spacer(modifier = Modifier.height(8.dp))

            ControlSlider(
                title = "Transient Release / Decay",
                value = decayMs,
                displayValue = "${decayMs.roundToInt()} ms",
                valueRange = 5f..120f,
                accentColor = NeonGreen,
                onValueChange = onDecayChange
            )
        }
    }
}

/**
 * Peak-Driven Stereo Widening (M/S Transient Expansion)
 */
@Composable
private fun StereoWideningBandsCard(
    widthLow: Float,
    widthMid: Float,
    widthHigh: Float,
    onWidthChange: (Int, Float) -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundCard),
        border = BorderStroke(1.dp, BorderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "TRANSIENT STEREO WIDENING",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        "Expands Side channel exclusively during detected peaks",
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                }

                // Quick Macro Presets
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MacroWidthPill(label = "Safe", onClick = {
                        onWidthChange(0, 1.0f)
                        onWidthChange(1, 1.3f)
                        onWidthChange(2, 1.6f)
                    })
                    MacroWidthPill(label = "Wide", onClick = {
                        onWidthChange(0, 1.0f)
                        onWidthChange(1, 1.7f)
                        onWidthChange(2, 2.2f)
                    })
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Low Band Width
            ControlSlider(
                title = "Low Band Width (Sub/Bass)",
                value = widthLow,
                displayValue = formatWidthDisplay(widthLow),
                valueRange = 0.0f..2.5f,
                accentColor = Color(0xFF388E3C),
                onValueChange = { onWidthChange(0, it) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Mid Band Width
            ControlSlider(
                title = "Mid Band Width (Body/Snare)",
                value = widthMid,
                displayValue = formatWidthDisplay(widthMid),
                valueRange = 0.0f..3.0f,
                accentColor = Color(0xFFFFA000),
                onValueChange = { onWidthChange(1, it) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // High Band Width
            ControlSlider(
                title = "High Band Width (Air/Hats)",
                value = widthHigh,
                displayValue = formatWidthDisplay(widthHigh),
                valueRange = 0.0f..3.0f,
                accentColor = Color(0xFF00B0FF),
                onValueChange = { onWidthChange(2, it) }
            )
        }
    }
}

private fun formatWidthDisplay(w: Float): String {
    val pct = (w * 100f).roundToInt()
    return when {
        w < 0.05f -> "0% (Mono)"
        w in 0.95f..1.05f -> "100% (Unity)"
        w > 1.0f -> "$pct% (+${pct - 100}%)"
        else -> "$pct%"
    }
}

@Composable
private fun MacroWidthPill(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderDark)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/**
 * Phase Issue Detection & Phase-Safe Protection (M/S Safety Net)
 */
@Composable
private fun PhaseSafetyNetCard(
    enabled: Boolean,
    threshold: Float,
    safetyReduction: Float,
    onToggle: (Boolean) -> Unit,
    onThresholdChange: (Float) -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundCard),
        border = BorderStroke(1.dp, if (enabled) AppState.invertedAccentColor.copy(alpha = 0.35f) else BorderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (enabled) NeonGreen else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            "PHASE-COHERENCE SAFETY NET",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            "Prevents phase cancellation & mono collapse",
                            fontSize = 10.sp,
                            color = TextSecondary
                        )
                    }
                }

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = AppState.invertedAccentColor,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = SurfaceDark
                    )
                )
            }

            if (enabled) {
                Spacer(modifier = Modifier.height(10.dp))

                ControlSlider(
                    title = "Phase Safety Threshold",
                    value = threshold,
                    displayValue = String.format(Locale.US, "r = %+.2f", threshold),
                    valueRange = -0.20f..0.60f,
                    accentColor = NeonCoral,
                    onValueChange = onThresholdChange
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "If transient Left/Right phase correlation dips below this floor, transient Side gain is dynamically compressed to guarantee mono compatibility.",
                    fontSize = 10.sp,
                    color = TextSecondary,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

/**
 * Master Stereo Blend & Output Card
 */
@Composable
private fun StereoBlendCard(
    blend: Float,
    onBlendChange: (Float) -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundCard),
        border = BorderStroke(1.dp, BorderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                "STEREO BLEND (DRY / WET)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            ControlSlider(
                title = "Dry / Wet Mix",
                value = blend,
                displayValue = "${(blend * 100f).roundToInt()}%",
                valueRange = 0.0f..1.0f,
                accentColor = AppState.invertedAccentColor,
                onValueChange = onBlendChange
            )
        }
    }
}

/**
 * Reusable Sleek High-Precision Slider with Numeric Header
 */
@Composable
private fun ControlSlider(
    title: String,
    value: Float,
    displayValue: String,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Medium)
            Text(
                displayValue,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = accentColor
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = SurfaceDark
            ),
            modifier = Modifier.height(26.dp)
        )
    }
}
