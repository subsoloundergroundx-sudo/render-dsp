package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.preset.ModulePresetRepository
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.*

/**
 * Gullfoss-Style Dynamic Spectral Equalizer Component
 *
 * Provides real-time FFT-based spectral unmasking, resonance taming,
 * clarity recovery, spectral balance contouring, and interactive visualizer.
 */
@Composable
fun GullfossSpectralEqScreen(module: DspModuleState? = null) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null

    val bypass = if (isClone) module!!.bypassed else AppState.fftxBypass
    val tame = if (isClone) (module!!.params["tame"] ?: 0.35f) else AppState.fftxTame
    val recover = if (isClone) (module!!.params["recover"] ?: 0.25f) else AppState.fftxRecover
    val boost = if (isClone) (module!!.params["boost"] ?: 0.0f) else AppState.fftxBoost
    val threshold = if (isClone) (module!!.params["threshold"] ?: -30.0f) else AppState.fftxThreshold
    val attack = if (isClone) (module!!.params["attackMs"] ?: 20.0f) else AppState.fftxAttackMs
    val release = if (isClone) (module!!.params["releaseMs"] ?: 80.0f) else AppState.fftxReleaseMs
    val mix = if (isClone) (module!!.params["mix"] ?: 1.0f) else AppState.fftxMix
    val lowFreq = if (isClone) (module!!.params["lowFreq"] ?: 20f) else AppState.fftxLowFreq
    val highFreq = if (isClone) (module!!.params["highFreq"] ?: 20000f) else AppState.fftxHighFreq
    val sharpness = if (isClone) (module!!.params["sharpness"] ?: 1.0f) else AppState.fftxSharpness
    val lookahead = if (isClone) (module!!.params["lookaheadMs"] ?: 10.0f) else AppState.fftxLookaheadMs
    val oversampling = if (isClone) (module!!.params["oversampling"]?.toInt() ?: 1) else AppState.fftxOversampling

    var showCloneSettings by remember(module?.instanceId) { mutableStateOf(false) }

    val spectrum = remember(module?.instanceId) { FloatArray(512) }
    val peakSpectrum = remember(module?.instanceId) { FloatArray(512) }
    val peakHoldTimers = remember(module?.instanceId) { IntArray(512) }
    val dynamicCurve = remember(module?.instanceId) { FloatArray(512) }
    val resonances = remember(module?.instanceId) { FloatArray(512) }
    var telemetry by remember(module?.instanceId) { mutableStateOf(floatArrayOf(0f, 0f, 0f, 0f)) }
    var telemetryTick by remember(module?.instanceId) { mutableIntStateOf(0) }

    // Playback-gated telemetry polling with peak-hold decay processing (no per-frame clone allocations)
    LaunchedEffect(module?.instanceId, slotId, AppState.isAudioPlaying, bypass) {
        if (!AppState.isAudioPlaying || bypass) {
            spectrum.fill(0f)
            peakSpectrum.fill(0f)
            peakHoldTimers.fill(0)
            dynamicCurve.fill(0f)
            resonances.fill(0f)
            telemetry = floatArrayOf(0f, 0f, 0f, 0f)
            telemetryTick++
            return@LaunchedEffect
        }
        while (true) {
            var specData: FloatArray? = null
            var curveData: FloatArray? = null
            var resData: FloatArray? = null
            var telem: FloatArray? = null
            DspNative.withInstance(7, slotId) {
                specData = DspNative.getFftXSpectrum(512)
                curveData = DspNative.getFftXDynamicCurve(512)
                resData = DspNative.getFftXResonances(512)
                telem = DspNative.getFftXTelemetry()
            }

            if (specData != null && specData!!.isNotEmpty()) {
                val sd = specData!!
                val count = minOf(sd.size, spectrum.size)
                for (i in 0 until count) {
                    val curVal = sd[i]
                    spectrum[i] = curVal
                    if (curVal >= peakSpectrum[i]) {
                        peakSpectrum[i] = curVal
                        peakHoldTimers[i] = 18
                    } else if (peakHoldTimers[i] > 0) {
                        peakHoldTimers[i]--
                    } else {
                        peakSpectrum[i] = max(curVal, peakSpectrum[i] * 0.958f - 0.0004f)
                    }
                }
            }
            curveData?.let { cd ->
                val count = minOf(cd.size, dynamicCurve.size)
                cd.copyInto(dynamicCurve, 0, 0, count)
            }
            resData?.let { rd ->
                val count = minOf(rd.size, resonances.size)
                rd.copyInto(resonances, 0, 0, count)
            }
            if (telem != null && telem!!.size >= 4) telemetry = telem!!
            telemetryTick++

            delay(33) // ~30 FPS only while playing & active
        }
    }

    // Push changes to C++ DSP Engine
    LaunchedEffect(
        module?.instanceId, module?.paramVersion, slotId,
        bypass, tame, recover, boost, threshold, attack, release,
        mix, lowFreq, highFreq, sharpness, lookahead, oversampling
    ) {
        DspNative.withInstance(7, slotId) {
            DspNative.setFftXBypass(bypass)
            DspNative.setFftXTame(tame)
            DspNative.setFftXRecover(recover)
            DspNative.setFftXBoost(boost)
            DspNative.setFftXThreshold(threshold)
            DspNative.setFftXAttack(attack)
            DspNative.setFftXRelease(release)
            DspNative.setFftXMix(mix)
            DspNative.setFftXFilterBand(lowFreq, highFreq)
            DspNative.setFftXSharpness(sharpness)
            DspNative.setFftXLookahead(lookahead)
            DspNative.setFftXOversampling(oversampling)
        }
    }

    // Advanced Settings Modal Dialog
    if (if (isClone) showCloneSettings else AppState.showFftXSettings) {
        GullfossSettingsDialog(
            module = module,
            onDismiss = {
                if (isClone) showCloneSettings = false else AppState.showFftXSettings = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("gullfoss_spectral_eq_container")
    ) {
        // --- Header with Module Title, Live Telemetry Chips & Settings Button ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.GraphicEq,
                    contentDescription = "Spectral Dynamic EQ",
                    tint = AppState.themeColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        "SPECTRAL DYNAMIC EQ",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        "Gullfoss-Style Resonance Tamer & Clarity Unmasker",
                        color = LightGray.copy(alpha = 0.8f),
                        fontSize = 10.sp
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Live Activity Indicators
                Surface(
                    color = DarkGray,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(NeonRed.copy(alpha = if (telemetry[0] > 0.1f) 1f else 0.3f))
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = String.format("-%.1fdB", telemetry[0]),
                                color = NeonRed,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Divider(
                            modifier = Modifier
                                .height(10.dp)
                                .width(1.dp),
                            color = LightGray.copy(alpha = 0.3f)
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(NeonGreen.copy(alpha = if (telemetry[1] > 0.1f) 1f else 0.3f))
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = String.format("+%.1fdB", telemetry[1]),
                                color = NeonGreen,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = { if (isClone) showCloneSettings = true else AppState.showFftXSettings = true },
                    modifier = Modifier.size(32.dp).testTag("gullfoss_settings_button")
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Advanced Spectral Settings",
                        tint = LightGray,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // --- Interactive Spectrum Analyzer & Dynamic Correction Curve Visualizer ---
        GullfossInteractiveVisualizer(
            spectrum = spectrum,
            peakSpectrum = peakSpectrum,
            dynamicCurve = dynamicCurve,
            resonances = resonances,
            lowFreq = lowFreq,
            highFreq = highFreq,
            onLowFreqChange = { if (isClone) module!!.params["lowFreq"] = it else AppState.fftxLowFreq = it },
            onHighFreqChange = { if (isClone) module!!.params["highFreq"] = it else AppState.fftxHighFreq = it },
            redrawTick = telemetryTick,
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // --- Core Gullfoss Action Knobs (Tame, Recover, Boost, Threshold) ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // TAME Knob/Card
            GullfossParamCard(
                title = "TAME",
                subtitle = "Peak & Harshness Cut",
                valueText = "${(tame * 100).toInt()}%",
                value = tame,
                onValueChange = { if (isClone) module!!.params["tame"] = it else AppState.fftxTame = it },
                valueRange = 0f..1f,
                accentColor = NeonRed,
                icon = Icons.Default.Compress,
                modifier = Modifier.weight(1f)
            )

            // RECOVER Knob/Card
            GullfossParamCard(
                title = "RECOVER",
                subtitle = "Masked Detail Lift",
                valueText = "${(recover * 100).toInt()}%",
                value = recover,
                onValueChange = { if (isClone) module!!.params["recover"] = it else AppState.fftxRecover = it },
                valueRange = 0f..1f,
                accentColor = NeonGreen,
                icon = Icons.Default.AutoFixHigh,
                modifier = Modifier.weight(1f)
            )

            // BOOST Knob/Card
            GullfossParamCard(
                title = "BOOST",
                subtitle = "Spectral Air & Tilt",
                valueText = String.format("%+.1fdB", boost * 6.0f),
                value = (boost + 1.0f) * 0.5f,
                onValueChange = {
                    val v = (it * 2.0f) - 1.0f
                    if (isClone) module!!.params["boost"] = v else AppState.fftxBoost = v
                },
                valueRange = 0f..1f,
                accentColor = AppState.invertedAccentColor,
                icon = Icons.Default.TrendingUp,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // --- Secondary Fine-Tuning Controls (Threshold, Attack, Release, Mix) ---
        Surface(
            color = DarkGray.copy(alpha = 0.5f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Threshold & Dry/Wet Mix Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Threshold / Sensitivity
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sensitivity (Thresh)", color = LightGray, fontSize = 11.sp)
                            Text(
                                String.format("%.0f dB", threshold),
                                color = AppState.themeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        TactileSlider(
                            value = threshold,
                            onValueChange = { if (isClone) module!!.params["threshold"] = it else AppState.fftxThreshold = it },
                            valueRange = -60f..0f,
                            activeColor = AppState.themeColor,
                            defaultValue = -30f,
                            modifier = Modifier.fillMaxWidth().height(28.dp)
                        )
                    }

                    // Parallel Dry / Wet Mix
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Dry / Wet Mix", color = LightGray, fontSize = 11.sp)
                            Text(
                                "${(mix * 100).toInt()}%",
                                color = AppState.invertedAccentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        TactileSlider(
                            value = mix,
                            onValueChange = { if (isClone) module!!.params["mix"] = it else AppState.fftxMix = it },
                            valueRange = 0f..1f,
                            activeColor = AppState.invertedAccentColor,
                            defaultValue = 1.0f,
                            modifier = Modifier.fillMaxWidth().height(28.dp)
                        )
                    }
                }

                // Envelope Ballistics (Attack & Release)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Attack
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Attack Speed", color = LightGray, fontSize = 11.sp)
                            Text(
                                String.format("%.1f ms", attack),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        TactileSlider(
                            value = attack,
                            onValueChange = { if (isClone) module!!.params["attackMs"] = it else AppState.fftxAttackMs = it },
                            valueRange = 1f..100f,
                            activeColor = Color.White,
                            defaultValue = 20f,
                            modifier = Modifier.fillMaxWidth().height(28.dp)
                        )
                    }

                    // Release
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Release Speed", color = LightGray, fontSize = 11.sp)
                            Text(
                                String.format("%.0f ms", release),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        TactileSlider(
                            value = release,
                            onValueChange = { if (isClone) module!!.params["releaseMs"] = it else AppState.fftxReleaseMs = it },
                            valueRange = 10f..500f,
                            activeColor = Color.White,
                            defaultValue = 80f,
                            modifier = Modifier.fillMaxWidth().height(28.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Gullfoss Interactive Real-Time Spectrum Analyzer & Dynamic Correction Curve Visualizer
 */
@Composable
fun GullfossInteractiveVisualizer(
    spectrum: FloatArray,
    peakSpectrum: FloatArray,
    dynamicCurve: FloatArray,
    resonances: FloatArray,
    lowFreq: Float,
    highFreq: Float,
    onLowFreqChange: (Float) -> Unit,
    onHighFreqChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    redrawTick: Int = 0
) {
    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var activeDraggingHandle by remember { mutableStateOf<Int?>(null) } // 0 = low, 1 = high

    val themeColor = AppState.themeColor
    val invertedAccent = AppState.invertedAccentColor

    val specPath = remember { Path() }
    val peakPath = remember { Path() }
    val peakFillPath = remember { Path() }
    val curvePath = remember { Path() }
    val curveFillPath = remember { Path() }
    val hGridDash = remember { PathEffect.dashPathEffect(floatArrayOf(4f, 4f)) }
    val vGridDash = remember { PathEffect.dashPathEffect(floatArrayOf(3f, 4f)) }
    val peakDash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 3f)) }
    val dBMarkNormY = remember { floatArrayOf(0.15f, 0.325f, 0.50f, 0.675f, 0.85f) }
    val freqGridNormX = remember {
        val logMin = log10(20.0)
        val logSpan = log10(20000.0) - logMin
        floatArrayOf(50f, 100f, 250f, 500f, 1000f, 2500f, 5000f, 10000f, 20000f).map { f ->
            ((log10(f.toDouble()) - logMin) / logSpan).toFloat()
        }.toFloatArray()
    }
    val spikeX = remember { FloatArray(64) }
    val spikePeakY = remember { FloatArray(64) }
    val spikeSpecY = remember { FloatArray(64) }
    val specBrush = remember(themeColor) {
        Brush.verticalGradient(
            colors = listOf(themeColor.copy(alpha = 0.35f), themeColor.copy(alpha = 0.05f), Color.Transparent)
        )
    }
    val peakFillBrush = remember {
        Brush.verticalGradient(colors = listOf(Amber.copy(alpha = 0.09f), Color.Transparent))
    }
    val curveFillBrush = remember {
        Brush.verticalGradient(colors = listOf(NeonGreen.copy(alpha = 0.25f), Color.Transparent, NeonRed.copy(alpha = 0.25f)))
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, MediumGray.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
        color = Color(0xFF090C10)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val w = canvasSize.width
                                if (w > 0) {
                                    val logMin = log10(20.0)
                                    val logMax = log10(20000.0)
                                    val touchFreq = 10.0.pow(logMin + (offset.x / w).toDouble() * (logMax - logMin)).toFloat()

                                    val distLow = abs(touchFreq - lowFreq)
                                    val distHigh = abs(touchFreq - highFreq)

                                    activeDraggingHandle = if (distLow < distHigh) 0 else 1
                                }
                            },
                            onDragEnd = { activeDraggingHandle = null },
                            onDragCancel = { activeDraggingHandle = null },
                            onDrag = { change, _ ->
                                val w = canvasSize.width
                                if (w > 0) {
                                    val posNorm = (change.position.x / w).coerceIn(0f, 1f)
                                    val logMin = log10(20.0)
                                    val logMax = log10(20000.0)
                                    val freq = 10.0.pow(logMin + posNorm.toDouble() * (logMax - logMin)).toFloat()

                                    if (activeDraggingHandle == 0) {
                                        onLowFreqChange(freq.coerceIn(20f, (highFreq - 50f).coerceAtLeast(30f)))
                                    } else {
                                        onHighFreqChange(freq.coerceIn((lowFreq + 50f).coerceAtMost(19950f), 20000f))
                                    }
                                }
                            }
                        )
                    }
            ) {
                @Suppress("UNUSED_VARIABLE")
                val tick = redrawTick
                canvasSize = size
                val w = size.width
                val h = size.height

                val logMin = log10(20.0)
                val logMax = log10(20000.0)
                val nyquist = 24000.0

                // 1. Draw Grid Lines (dB and Frequency markers)
                val gridColor = Color.White.copy(alpha = 0.07f)
                val centerLineColor = Color.White.copy(alpha = 0.20f)
                val zeroLineY = h * 0.50f

                for (normY in dBMarkNormY) {
                    val yPos = h * normY
                    val isCenter = normY == 0.50f
                    drawLine(
                        color = if (isCenter) centerLineColor else gridColor,
                        start = Offset(0f, yPos),
                        end = Offset(w, yPos),
                        strokeWidth = if (isCenter) 1.5f else 1f,
                        pathEffect = if (isCenter) null else hGridDash
                    )
                }

                for (xNorm in freqGridNormX) {
                    val x = xNorm * w
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f,
                        pathEffect = vGridDash
                    )
                }

                // 2. Draw Real-Time Spectrum Analyzer (Background Audio Wave)
                specPath.reset()
                var first = true

                for (i in spectrum.indices) {
                    val freq = (i.toDouble() * nyquist) / spectrum.size.toDouble()
                    if (freq < 20.0 || freq > 20000.0) continue

                    val xNorm = (log10(freq) - logMin) / (logMax - logMin)
                    val x = (xNorm * w).toFloat()

                    val mag = spectrum[i]
                    val magDb = (20f * log10(mag.coerceAtLeast(1e-4f)) + 80f) / 80f
                    val y = h - (magDb * h * 0.85f).coerceIn(0f, h)

                    if (first) {
                        specPath.moveTo(x, h)
                        specPath.lineTo(x, y)
                        first = false
                    } else {
                        specPath.lineTo(x, y)
                    }
                }
                specPath.lineTo(w, h)
                specPath.close()

                drawPath(path = specPath, brush = specBrush)
                drawPath(
                    path = specPath,
                    color = themeColor.copy(alpha = 0.45f),
                    style = Stroke(width = 1.2f)
                )

                // 2.1 Draw Peak-Hold Envelope & Transient Frequency Spikes (Slow Decay)
                if (peakSpectrum.isNotEmpty()) {
                    peakPath.reset()
                    peakFillPath.reset()
                    var peakFirst = true
                    var spikeCount = 0

                    for (i in peakSpectrum.indices) {
                        val freq = (i.toDouble() * nyquist) / peakSpectrum.size.toDouble()
                        if (freq < 20.0 || freq > 20000.0) continue

                        val xNorm = (log10(freq) - logMin) / (logMax - logMin)
                        val x = (xNorm * w).toFloat()

                        val peakMag = peakSpectrum[i]
                        val peakMagDb = (20f * log10(peakMag.coerceAtLeast(1e-4f)) + 80f) / 80f
                        val peakY = h - (peakMagDb * h * 0.85f).coerceIn(0f, h)

                        val curMag = spectrum.getOrElse(i) { 0f }
                        val curMagDb = (20f * log10(curMag.coerceAtLeast(1e-4f)) + 80f) / 80f
                        val specY = h - (curMagDb * h * 0.85f).coerceIn(0f, h)

                        if (peakFirst) {
                            peakPath.moveTo(x, peakY)
                            peakFillPath.moveTo(x, peakY)
                            peakFirst = false
                        } else {
                            peakPath.lineTo(x, peakY)
                            peakFillPath.lineTo(x, peakY)
                        }

                        if (spikeCount < spikeX.size && peakMag - curMag > 0.035f && peakMag > 0.06f) {
                            val prev = peakSpectrum.getOrElse(i - 1) { 0f }
                            val next = peakSpectrum.getOrElse(i + 1) { 0f }
                            if (peakMag >= prev && peakMag >= next) {
                                spikeX[spikeCount] = x
                                spikePeakY[spikeCount] = peakY
                                spikeSpecY[spikeCount] = specY
                                spikeCount++
                            }
                        }
                    }

                    peakFillPath.lineTo(w, h)
                    peakFillPath.lineTo(0f, h)
                    peakFillPath.close()
                    drawPath(path = peakFillPath, brush = peakFillBrush)

                    drawPath(
                        path = peakPath,
                        color = Amber.copy(alpha = 0.80f),
                        style = Stroke(width = 1.5f, pathEffect = peakDash)
                    )

                    for (sIdx in 0 until spikeCount) {
                        val sx = spikeX[sIdx]
                        val spY = spikePeakY[sIdx]
                        val ssY = spikeSpecY[sIdx]
                        if (ssY - spY > 4f) {
                            drawLine(
                                color = Amber.copy(alpha = 0.55f),
                                start = Offset(sx, ssY),
                                end = Offset(sx, spY),
                                strokeWidth = 1.0f
                            )
                        }
                        drawCircle(
                            color = Amber.copy(alpha = 0.35f),
                            radius = 4.0f,
                            center = Offset(sx, spY)
                        )
                        drawCircle(
                            color = Color(0xFFFFD54F),
                            radius = 2.0f,
                            center = Offset(sx, spY)
                        )
                    }
                }

                // 3. Draw Active Harsh Resonance Dots
                for (i in resonances.indices) {
                    val res = resonances[i]
                    if (res > 0.05f) {
                        val freq = (i.toDouble() * nyquist) / resonances.size.toDouble()
                        if (freq < 20.0 || freq > 20000.0) continue

                        val xNorm = (log10(freq) - logMin) / (logMax - logMin)
                        val x = (xNorm * w).toFloat()

                        val mag = spectrum.getOrElse(i) { 0.01f }
                        val magDb = (20f * log10(mag.coerceAtLeast(1e-4f)) + 80f) / 80f
                        val y = h - (magDb * h * 0.85f).coerceIn(0f, h)

                        drawCircle(
                            color = NeonRed.copy(alpha = (res * 1.5f).coerceIn(0.4f, 0.95f)),
                            radius = 2.5f + (res * 5.0f),
                            center = Offset(x, y)
                        )
                    }
                }

                // 4. Draw Dynamic Correction Overlay Curve (Gullfoss Real-Time EQ Line)
                curvePath.reset()
                curveFillPath.reset()
                var curveFirst = true

                for (i in dynamicCurve.indices) {
                    val freq = (i.toDouble() * nyquist) / dynamicCurve.size.toDouble()
                    if (freq < 20.0 || freq > 20000.0) continue

                    val xNorm = (log10(freq) - logMin) / (logMax - logMin)
                    val x = (xNorm * w).toFloat()

                    val gainDb = dynamicCurve[i]
                    val deltaY = (gainDb / 18.0f) * (h * 0.45f)
                    val y = zeroLineY - deltaY

                    if (curveFirst) {
                        curvePath.moveTo(x, y)
                        curveFillPath.moveTo(x, zeroLineY)
                        curveFillPath.lineTo(x, y)
                        curveFirst = false
                    } else {
                        curvePath.lineTo(x, y)
                        curveFillPath.lineTo(x, y)
                    }
                }
                curveFillPath.lineTo(w, zeroLineY)
                curveFillPath.close()

                drawPath(path = curveFillPath, brush = curveFillBrush)

                drawPath(
                    path = curvePath,
                    color = NeonCyan.copy(alpha = 0.95f),
                    style = Stroke(width = 2.4f)
                )

                // 5. Draw Processing Band Limit Markers (Low Cut & High Cut draggable handles)
                val lowNorm = (log10(lowFreq.toDouble().coerceIn(20.0, 20000.0)) - logMin) / (logMax - logMin)
                val highNorm = (log10(highFreq.toDouble().coerceIn(20.0, 20000.0)) - logMin) / (logMax - logMin)

                val lx = (lowNorm * w).toFloat()
                val hx = (highNorm * w).toFloat()

                // Dimmed inactive outer bands
                drawRect(
                    color = Color.Black.copy(alpha = 0.55f),
                    topLeft = Offset(0f, 0f),
                    size = Size(lx, h)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.55f),
                    topLeft = Offset(hx, 0f),
                    size = Size(w - hx, h)
                )

                // Low Cut Boundary Handle Line
                drawLine(
                    color = NeonCyan,
                    start = Offset(lx, 0f),
                    end = Offset(lx, h),
                    strokeWidth = 2.0f
                )
                drawCircle(
                    color = NeonCyan,
                    radius = 6.0f,
                    center = Offset(lx, h * 0.25f)
                )

                // High Cut Boundary Handle Line
                drawLine(
                    color = NeonCyan,
                    start = Offset(hx, 0f),
                    end = Offset(hx, h),
                    strokeWidth = 2.0f
                )
                drawCircle(
                    color = NeonCyan,
                    radius = 6.0f,
                    center = Offset(hx, h * 0.75f)
                )
            }

            // Top-left dB Legend Readout
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(0.5.dp, MediumGray)
                ) {
                    Text(
                        text = "RANGE: ${formatFreq(lowFreq)} — ${formatFreq(highFreq)}",
                        color = NeonCyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(0.5.dp, Amber.copy(alpha = 0.6f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Amber)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "PEAK HOLD (SLOW DECAY)",
                            color = Amber,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            // Bottom-right Frequency Legend
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("100Hz", "1kHz", "10kHz").forEach { fText ->
                    Text(
                        text = fText,
                        color = LightGray.copy(alpha = 0.6f),
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

/**
 * Custom Gullfoss Parameter Card for Tame, Recover, Boost
 */
@Composable
fun GullfossParamCard(
    title: String,
    subtitle: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DarkGray.copy(alpha = 0.7f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
                Text(
                    text = valueText,
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(Modifier.height(4.dp))

            TactileSlider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                activeColor = accentColor,
                defaultValue = (valueRange.start + valueRange.endInclusive) * 0.5f,
                modifier = Modifier.fillMaxWidth().height(26.dp)
            )

            Text(
                text = subtitle,
                color = LightGray.copy(alpha = 0.7f),
                fontSize = 9.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * Advanced Settings & Preset Drawer Dialog for Gullfoss Spectral EQ
 */
@Composable
fun GullfossSettingsDialog(module: DspModuleState? = null, onDismiss: () -> Unit) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val oversampling = if (isClone) (module!!.params["oversampling"]?.toInt() ?: 1) else AppState.fftxOversampling
    val sharpness = if (isClone) (module!!.params["sharpness"] ?: 1.0f) else AppState.fftxSharpness
    val lookahead = if (isClone) (module!!.params["lookaheadMs"] ?: 10.0f) else AppState.fftxLookaheadMs
    val lowFreq = if (isClone) (module!!.params["lowFreq"] ?: 20f) else AppState.fftxLowFreq
    val highFreq = if (isClone) (module!!.params["highFreq"] ?: 20000f) else AppState.fftxHighFreq

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkGray,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Tune,
                    contentDescription = null,
                    tint = AppState.invertedAccentColor,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Spectral EQ Engine & Presets", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Configurações Avançadas de Resolução e Fase Linear", color = LightGray, fontSize = 11.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Presets Rápidos
                Text("PRESETS DE MASTERIZAÇÃO ESPECTRAL", color = AppState.themeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(ModulePresetRepository.fftxPresets) { preset ->
                        val activeName = if (isClone) module!!.stringParams["activePreset"] else ModulePresetRepository.activeModulePresets[7]
                        val isSelected = activeName == preset.name
                        Surface(
                            onClick = { ModulePresetRepository.applyPresetToModule(7, preset, module) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) AppState.themeColor.copy(alpha = 0.25f) else MediumGray,
                            border = BorderStroke(1.dp, if (isSelected) AppState.invertedAccentColor else Color.Transparent)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = preset.name,
                                    color = if (isSelected) AppState.invertedAccentColor else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                                Text(
                                    text = preset.tag,
                                    color = LightGray,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }

                Divider(color = MediumGray)

                // Oversampling Mode
                Text("Oversampling Quality", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 4, 8).forEach { factor ->
                        Button(
                            onClick = { if (isClone) module!!.params["oversampling"] = factor.toFloat() else AppState.fftxOversampling = factor },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (oversampling == factor) AppState.themeColor else MediumGray
                            ),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("${factor}x", color = if (oversampling == factor) Color.Black else Color.White, fontSize = 11.sp)
                        }
                    }
                }

                // Resonance Q / Sharpness
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Resonance Detection Sharpness (Q)", color = LightGray, fontSize = 12.sp)
                        Text(String.format("%.2f", sharpness), color = AppState.themeColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    TactileSlider(
                        value = sharpness,
                        onValueChange = { if (isClone) module!!.params["sharpness"] = it else AppState.fftxSharpness = it },
                        valueRange = 0.1f..10.0f,
                        activeColor = AppState.themeColor,
                        defaultValue = 1.0f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Look-Ahead Buffer
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Look-Ahead Buffer (Linear Phase Anticipation)", color = LightGray, fontSize = 12.sp)
                        Text(String.format("%.1f ms", lookahead), color = AppState.invertedAccentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    TactileSlider(
                        value = lookahead,
                        onValueChange = { if (isClone) module!!.params["lookaheadMs"] = it else AppState.fftxLookaheadMs = it },
                        valueRange = 0.0f..50.0f,
                        activeColor = AppState.invertedAccentColor,
                        defaultValue = 10.0f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Manual Frequency Band Limits
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Processing Band Limits", color = LightGray, fontSize = 12.sp)
                        Text("${formatFreq(lowFreq)} — ${formatFreq(highFreq)}", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (isClone) {
                                    module!!.params["lowFreq"] = 20f
                                    module.params["highFreq"] = 20000f
                                } else {
                                    AppState.fftxLowFreq = 20f
                                    AppState.fftxHighFreq = 20000f
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MediumGray),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text("Full Spectrum (20Hz-20kHz)", fontSize = 10.sp, color = Color.White)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = AppState.themeColor, fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Format frequency nicely for mastering readouts
 */
private fun formatFreq(freqHz: Float): String {
    return if (freqHz >= 1000f) {
        String.format("%.1f kHz", freqHz / 1000f)
    } else {
        String.format("%.0f Hz", freqHz)
    }
}
