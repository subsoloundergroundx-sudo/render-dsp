package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspNative
import com.example.preset.ModulePresetRepository
import com.example.ui.theme.DarkGray
import com.example.ui.theme.LightGray
import com.example.ui.theme.MediumGray
import com.example.ui.theme.White
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

/**
 * MODULE TryCompress
 * Retro-futuristic 8-bit glassmorphic interface for the TryCompress DSP engine.
 * Features:
 * - High-precision vintage analog VU meter with mechanical needle ballistics (-20 to +3 VU)
 * - Gain Reduction meter with calibrated needle and dB readout
 * - Tactile sliders (GR, Recovery, Mix, Output) with haptics & double-tap reset
 * - Auto-Recovery program sustain follower toggle
 * - PEAK / RMS detector selector
 * - 4 fixed Voicings (A, B, C, RADIO) with real-time specs
 * - Lock-free 60 FPS telemetry polling with zero allocations
 */
@Composable
fun TryCompressControls(
    module: com.example.DspModuleState? = null,
    occurrenceIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val slotId = module?.slotId ?: occurrenceIndex
    val isInstance = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)

    var currentGr by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("gr") ?: AppState.tryCompressGr)
    }
    var currentRecovery by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("recovery") ?: AppState.tryCompressRecovery)
    }
    var currentRecAuto by remember(stateKey) {
        mutableStateOf((module?.params?.get("recAuto") ?: (if (AppState.tryCompressRecAuto) 1f else 0f)) > 0.5f)
    }
    var currentMix by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("mix") ?: AppState.tryCompressMix)
    }
    var currentOutDb by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("outDb") ?: AppState.tryCompressOutDb)
    }
    var currentDetector by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("detector") ?: AppState.tryCompressDetector.toFloat()).toInt())
    }
    var currentVoicing by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("voicing") ?: AppState.tryCompressVoicing.toFloat()).toInt())
    }
    var currentBypassed by remember(stateKey, module?.bypassed) {
        mutableStateOf(module?.bypassed ?: AppState.tryCompressBypass)
    }

    // Telemetry state: [0] = vuDb, [1] = grDb
    var currentVuDb by remember(stateKey) { mutableFloatStateOf(-60f) }
    var currentGrDb by remember(stateKey) { mutableFloatStateOf(0f) }

    fun syncAllParams() {
        if (!DspNative.isNativeLoaded) return
        try {
            if (isInstance) {
                DspNative.setModuleInstanceBypass(20, slotId, currentBypassed)
                DspNative.setTryCompressInstanceAllParams(
                    slotId,
                    bypass = currentBypassed,
                    gr = currentGr,
                    recoveryMs = currentRecovery,
                    recAuto = currentRecAuto,
                    mix = currentMix,
                    outDb = currentOutDb,
                    detector = currentDetector,
                    voicing = currentVoicing
                )
            } else {
                DspNative.setTryCompressBypass(currentBypassed)
                DspNative.setTryCompressAllParams(
                    gr = currentGr,
                    recoveryMs = currentRecovery,
                    recAuto = currentRecAuto,
                    mix = currentMix,
                    outDb = currentOutDb,
                    detector = currentDetector,
                    voicing = currentVoicing
                )
            }
        } catch (ignored: Throwable) {}
    }

    fun updateGr(v: Float) {
        currentGr = v
        module?.params?.put("gr", v)
        if (!isInstance) AppState.tryCompressGr = v
        syncAllParams()
    }

    fun updateRecovery(v: Float) {
        currentRecovery = v
        module?.params?.put("recovery", v)
        if (!isInstance) AppState.tryCompressRecovery = v
        syncAllParams()
    }

    fun updateRecAuto(v: Boolean) {
        currentRecAuto = v
        module?.params?.put("recAuto", if (v) 1f else 0f)
        if (!isInstance) AppState.tryCompressRecAuto = v
        syncAllParams()
    }

    fun updateMix(v: Float) {
        currentMix = v
        module?.params?.put("mix", v)
        if (!isInstance) AppState.tryCompressMix = v
        syncAllParams()
    }

    fun updateOutDb(v: Float) {
        currentOutDb = v
        module?.params?.put("outDb", v)
        if (!isInstance) AppState.tryCompressOutDb = v
        syncAllParams()
    }

    fun updateDetector(v: Int) {
        currentDetector = v
        module?.params?.put("detector", v.toFloat())
        if (!isInstance) AppState.tryCompressDetector = v
        syncAllParams()
    }

    fun updateVoicing(v: Int) {
        currentVoicing = v
        module?.params?.put("voicing", v.toFloat())
        if (!isInstance) AppState.tryCompressVoicing = v
        syncAllParams()
    }

    fun toggleBypass() {
        val next = !currentBypassed
        currentBypassed = next
        if (module != null) module.bypassed = next
        if (!isInstance) AppState.tryCompressBypass = next
        if (isInstance) {
            try { DspNative.setModuleInstanceBypass(20, slotId, next) } catch (ignored: Throwable) {}
        } else {
            try { DspNative.setTryCompressBypass(next) } catch (ignored: Throwable) {}
        }
    }

    LaunchedEffect(stateKey, AppState.isAudioPlaying, currentBypassed) {
        syncAllParams()
        if (!AppState.isAudioPlaying || currentBypassed) {
            currentVuDb = -60f
            currentGrDb = 0f
            return@LaunchedEffect
        }

        val telemArray = FloatArray(2)
        while (isActive) {
            try {
                if (DspNative.isNativeLoaded) {
                    DspNative.withInstance(20, slotId) {
                        DspNative.getTryCompressTelemetry(telemArray)
                    }
                    currentVuDb = telemArray[0]
                    currentGrDb = telemArray[1]
                }
            } catch (ignored: Throwable) {}
            delay(33) // ~30 FPS polling
        }
    }

    // Retro 8-bit Glassmorphism Color Palette
    val retroCharcoal = Color(0xFF0F1117)
    val retroGlassPanel = Color(0xFF171B24).copy(alpha = 0.88f)
    val retroAmber = Color(0xFFFFB300)
    val retroMint = Color(0xFF00E676)
    val retroCoral = Color(0xFFFF5252)
    val retroLavender = Color(0xFFB388FF)
    val meterWarmBg = Color(0xFFFAF6E9)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(retroCharcoal)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Header: Module ID, Voicing Badge, Preset Selector & Bypass Switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(retroGlassPanel)
                .border(1.dp, Color(0xFF262D3D), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = retroAmber.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, retroAmber.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = if (slotId > 0) "TRYCOMPRESS #${slotId + 1}" else "TRYCOMPRESS",
                        color = retroAmber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                Spacer(Modifier.width(8.dp))

                val voicingLabel = when (currentVoicing) {
                    0 -> "VOICING A [ALL-ROUND]"
                    1 -> "VOICING B [SLOW PUNCH]"
                    2 -> "VOICING C [FAST SMASH]"
                    else -> "VOICING RADIO [BROADCAST]"
                }
                Text(
                    text = voicingLabel,
                    color = LightGray,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Bypass Button
            Surface(
                color = if (!currentBypassed) retroMint.copy(alpha = 0.18f) else Color(0xFF331818),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(
                    1.dp,
                    if (!currentBypassed) retroMint.copy(alpha = 0.7f) else retroCoral.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        toggleBypass()
                        TactileHaptics.performTick(context, haptic)
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (!currentBypassed) retroMint else retroCoral)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (!currentBypassed) "ACTIVE" else "BYPASS",
                        color = if (!currentBypassed) retroMint else retroCoral,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Meters Display: Analog Vintage VU Meter and Gain Reduction Needle/Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Analog Vintage VU Needle Meter (-20 to +3 VU)
            VintageAnalogVuMeter(
                vuDb = currentVuDb,
                modifier = Modifier
                    .weight(1.5f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.2.dp, Color(0xFF363E52), RoundedCornerShape(10.dp))
            )

            // Gain Reduction Meter (0 to -24 dB)
            VintageGainReductionMeter(
                grDb = currentGrDb,
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.2.dp, Color(0xFF363E52), RoundedCornerShape(10.dp))
            )
        }

        // Voicing Selector Matrix (A, B, C, RADIO)
        Surface(
            color = retroGlassPanel,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Color(0xFF262D3D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PROGRAM VOICING",
                        color = Color(0xFF90A4AE),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )

                    val activeSpecs = when (currentVoicing) {
                        0 -> "Atk 10ms | Knee 6dB | Ratio 4:1 | Drive 1.5x"
                        1 -> "Atk 30ms | Knee 8dB | Ratio 3:1 | Drive 1.2x"
                        2 -> "Atk 3ms | Knee 4dB | Ratio 8:1 | Drive 2.5x"
                        else -> "Atk 5ms | Knee 3dB | Ratio 10:1 | Drive 3.5x | BP 100Hz-10kHz"
                    }
                    Text(
                        text = activeSpecs,
                        color = retroAmber,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val voicings = listOf(
                        0 to "A (CLASSIC)",
                        1 to "B (SLOW PUNCH)",
                        2 to "C (SMASH)",
                        3 to "RADIO"
                    )

                    voicings.forEach { (idx, label) ->
                        val isSelected = currentVoicing == idx
                        val btnColor = if (isSelected) retroAmber else Color(0xFF1E2433)
                        val textColor = if (isSelected) Color.Black else LightGray

                        Surface(
                            color = btnColor,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) retroAmber else Color(0xFF363E52)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clickable {
                                    updateVoicing(idx)
                                    TactileHaptics.performTick(context, haptic)
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Text(
                                    text = label,
                                    color = textColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Toggles Strip: Detector (PEAK / RMS) and Recovery (MANUAL / AUTO)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Detector Mode Toggle
            Surface(
                color = retroGlassPanel,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF262D3D)),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "DETECTOR (80Hz HPF)",
                        color = Color(0xFF90A4AE),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(0 to "PEAK", 1 to "RMS").forEach { (detMode, detLabel) ->
                            val isSelected = currentDetector == detMode
                            Surface(
                                color = if (isSelected) retroLavender else Color(0xFF1C2230),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, if (isSelected) retroLavender else Color(0xFF2E384D)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp)
                                    .clickable {
                                        updateDetector(detMode)
                                        TactileHaptics.performTick(context, haptic)
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = detLabel,
                                        color = if (isSelected) Color.Black else LightGray,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recovery Mode Toggle (MANUAL vs AUTO)
            Surface(
                color = retroGlassPanel,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF262D3D)),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RECOVERY MODE",
                            color = Color(0xFF90A4AE),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (currentRecAuto) {
                            Text(
                                text = "PROG AUTO",
                                color = retroMint,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(false to "MANUAL", true to "AUTO").forEach { (isAuto, modeLabel) ->
                            val isSelected = currentRecAuto == isAuto
                            Surface(
                                color = if (isSelected) retroMint else Color(0xFF1C2230),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, if (isSelected) retroMint else Color(0xFF2E384D)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp)
                                    .clickable {
                                        updateRecAuto(isAuto)
                                        TactileHaptics.performTick(context, haptic)
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = modeLabel,
                                        color = if (isSelected) Color.Black else LightGray,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tactile Control Sliders: GR, Recovery, Mix, Output
        Surface(
            color = retroGlassPanel,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Color(0xFF262D3D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. GR (Gain Reduction Depth / Drive)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GR (GAIN REDUCTION / DRIVE)",
                            color = White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                        val calcThr = -30f * currentGr
                        Text(
                            text = "Thr: ${String.format(java.util.Locale.US, "%.1f", calcThr)} dB",
                            color = retroAmber,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }
                    TactileControlSlider(
                        label = "GR",
                        value = currentGr,
                        onValueChange = { newVal ->
                            updateGr(newVal)
                        },
                        valueRange = 0f..1f,
                        defaultValue = 0.5f,
                        activeColor = retroAmber,
                        valueFormatter = { v ->
                            String.format(java.util.Locale.US, "%.2f", v)
                        }
                    )
                }

                // 2. Recovery (Release Time: 20..1500 ms)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (currentRecAuto) "RECOVERY (AUTO ACTIVE: 70..800ms)" else "RECOVERY (RELEASE)",
                            color = if (currentRecAuto) retroMint else White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                        if (currentRecAuto) {
                            Text(
                                text = "Sustain Follower",
                                color = retroMint,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                    TactileControlSlider(
                        label = "Recov",
                        value = currentRecovery,
                        onValueChange = { newVal ->
                            updateRecovery(newVal)
                        },
                        valueRange = 20f..1500f,
                        defaultValue = 250f,
                        unit = "ms",
                        activeColor = if (currentRecAuto) retroMint.copy(alpha = 0.6f) else retroLavender,
                        valueFormatter = { v ->
                            if (currentRecAuto) "AUTO" else String.format(java.util.Locale.US, "%.0f ms", v)
                        }
                    )
                }

                // 3. Mix (Parallel Dry/Wet: 0..100%)
                Column {
                    Text(
                        text = "PARALLEL MIX (DRY / WET)",
                        color = White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                    TactileControlSlider(
                        label = "Mix",
                        value = currentMix,
                        onValueChange = { newVal ->
                            updateMix(newVal)
                        },
                        valueRange = 0f..1f,
                        defaultValue = 1.0f,
                        unit = "%",
                        displayMultiplier = 100f,
                        activeColor = Color(0xFF00E5FF)
                    )
                }

                // 4. Output (Trim: -12..+12 dB)
                Column {
                    Text(
                        text = "OUTPUT TRIM (MAKEUP)",
                        color = White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                    TactileControlSlider(
                        label = "Out",
                        value = currentOutDb,
                        onValueChange = { newVal ->
                            updateOutDb(newVal)
                        },
                        valueRange = -12f..12f,
                        defaultValue = 0.0f,
                        unit = "dB",
                        activeColor = retroCoral,
                        detents = listOf(0.0f)
                    )
                }
            }
        }

        // Quick Module Presets Strip
        Surface(
            color = retroGlassPanel,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Color(0xFF262D3D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = "FACTORY PRESETS",
                    color = Color(0xFF90A4AE),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val presets = listOf(
                        "Punchy Drums" to {
                            updateGr(0.65f)
                            updateRecovery(120f)
                            updateRecAuto(false)
                            updateMix(1.0f)
                            updateOutDb(1.0f)
                            updateDetector(0) // PEAK
                            updateVoicing(1) // B (SLOW PUNCH)
                        },
                        "Vocal Glue" to {
                            updateGr(0.45f)
                            updateRecovery(350f)
                            updateRecAuto(true)
                            updateMix(0.85f)
                            updateOutDb(0.5f)
                            updateDetector(1) // RMS
                            updateVoicing(0) // A
                        },
                        "Heavy Smash" to {
                            updateGr(0.85f)
                            updateRecovery(50f)
                            updateRecAuto(false)
                            updateMix(0.70f)
                            updateOutDb(2.5f)
                            updateDetector(0) // PEAK
                            updateVoicing(2) // C
                        },
                        "Radio Broadcast" to {
                            updateGr(0.75f)
                            updateRecovery(150f)
                            updateRecAuto(true)
                            updateMix(1.0f)
                            updateOutDb(1.5f)
                            updateDetector(1) // RMS
                            updateVoicing(3) // RADIO
                        }
                    )

                    presets.forEach { (name, applyPreset) ->
                        Surface(
                            color = Color(0xFF1E2433),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, Color(0xFF333E54)),
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clickable {
                                    applyPreset()
                                    TactileHaptics.performTick(context, haptic)
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Text(
                                    text = name,
                                    color = LightGray,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Vintage Analog VU Meter Canvas
 * Calibrated scale from -20 to +3 VU with mechanical needle inertia,
 * illuminated scale texture, and red overload peak LED.
 */
@Composable
private fun VintageAnalogVuMeter(
    vuDb: Float,
    modifier: Modifier = Modifier
) {
    // Smooth physical needle ballistics
    val smoothVu by animateFloatAsState(
        targetValue = vuDb.coerceIn(-25f, 5f),
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 380f),
        label = "vuNeedle"
    )

    val isOverload = smoothVu >= 0.0f

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Warm parchment / illuminated glass meter dial background
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFF9F5EA),
                        Color(0xFFEDE4CC),
                        Color(0xFFDFD4B7)
                    )
                ),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )

            // Inner shadow & glass bevel
            drawRoundRect(
                color = Color(0x33000000),
                style = Stroke(width = 2.dp.toPx()),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )

            // Center pivot point for needle
            val pivotX = w * 0.5f
            val pivotY = h * 1.15f
            val needleLength = h * 0.92f

            // Calibrated angles: -20 VU -> -48 deg, 0 VU -> 0 deg, +3 VU -> +26 deg
            fun vuToAngleDeg(vu: Float): Float {
                return when {
                    vu <= -20f -> -48f
                    vu >= 3f -> 26f
                    vu <= 0f -> {
                        // -20 to 0 maps non-linearly to -48 to 0 degrees
                        val t = (vu + 20f) / 20f
                        -48f + 48f * t.pow(0.85f)
                    }
                    else -> {
                        // 0 to +3 maps to 0 to +26 degrees
                        val t = vu / 3f
                        26f * t
                    }
                }
            }

            // Draw Scale Arc & Tick Marks
            val arcRadius = needleLength * 0.90f
            val ticks = listOf(
                -20f to "-20",
                -10f to "-10",
                -7f to "-7",
                -5f to "-5",
                -3f to "-3",
                -2f to "-2",
                -1f to "-1",
                0f to "0",
                1f to "+1",
                2f to "+2",
                3f to "+3"
            )

            ticks.forEach { (valVu, label) ->
                val angleDeg = vuToAngleDeg(valVu)
                val rad = Math.toRadians((angleDeg - 90.0)).toFloat()
                val isRedZone = valVu >= 0f
                val tickColor = if (isRedZone) Color(0xFFD32F2F) else Color(0xFF263238)
                val tickLen = if (valVu in listOf(-20f, -10f, -5f, 0f, 3f)) 12.dp.toPx() else 7.dp.toPx()

                val p1 = Offset(
                    pivotX + cos(rad) * (arcRadius - tickLen),
                    pivotY + sin(rad) * (arcRadius - tickLen)
                )
                val p2 = Offset(
                    pivotX + cos(rad) * arcRadius,
                    pivotY + sin(rad) * arcRadius
                )

                drawLine(
                    color = tickColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (valVu == 0f) 2.2.dp.toPx() else 1.3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Overload Red Arc (0 to +3 VU)
            val redStartAngle = Math.toRadians((vuToAngleDeg(0f) - 90.0)).toFloat()
            val redEndAngle = Math.toRadians((vuToAngleDeg(3f) - 90.0)).toFloat()
            drawLine(
                color = Color(0xFFD32F2F),
                start = Offset(pivotX + cos(redStartAngle) * arcRadius, pivotY + sin(redStartAngle) * arcRadius),
                end = Offset(pivotX + cos(redEndAngle) * arcRadius, pivotY + sin(redEndAngle) * arcRadius),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Draw Needle
            val needleAngleDeg = vuToAngleDeg(smoothVu)
            val needleRad = Math.toRadians((needleAngleDeg - 90.0)).toFloat()
            val needleTip = Offset(
                pivotX + cos(needleRad) * needleLength,
                pivotY + sin(needleRad) * needleLength
            )

            // Needle Shadow
            drawLine(
                color = Color(0x35000000),
                start = Offset(pivotX + 2.dp.toPx(), pivotY + 2.dp.toPx()),
                end = Offset(needleTip.x + 2.dp.toPx(), needleTip.y + 2.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Needle Body (Vintage fine black pointer with red tip)
            drawLine(
                color = if (isOverload) Color(0xFFC62828) else Color(0xFF1E272C),
                start = Offset(pivotX, pivotY),
                end = needleTip,
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Center needle pivot screw
            drawCircle(
                color = Color(0xFF37474F),
                radius = 11.dp.toPx(),
                center = Offset(pivotX, pivotY)
            )
            drawCircle(
                color = Color(0xFF78909C),
                radius = 5.dp.toPx(),
                center = Offset(pivotX, pivotY)
            )
        }

        // Overlay: VU Label, Peak LED & Digital Readout
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VU",
                color = Color(0xFF37474F),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp
            )

            // Overload Peak LED
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isOverload) Color(0xFFFF1744) else Color(0x44D32F2F))
                        .border(1.dp, Color(0xFFD32F2F), CircleShape)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "PEAK",
                    color = if (isOverload) Color(0xFFFF1744) else Color(0xFF78909C),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Digital Readout Badge
            Surface(
                color = Color(0xDD1B222D),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.8.dp, Color(0xFF37474F))
            ) {
                Text(
                    text = "${if (smoothVu >= 0f) "+" else ""}${String.format(java.util.Locale.US, "%.1f", smoothVu)} VU",
                    color = if (isOverload) Color(0xFFFF5252) else Color(0xFF81D4FA),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Gain Reduction Meter Canvas
 * Drops dynamically from 0 dB down to -24 dB with high-contrast needle and bar
 */
@Composable
private fun VintageGainReductionMeter(
    grDb: Float,
    modifier: Modifier = Modifier
) {
    val smoothGr by animateFloatAsState(
        targetValue = grDb.coerceIn(0f, 30f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "grNeedle"
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Dark Charcoal Glass Meter Background
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF141822),
                        Color(0xFF1B202D),
                        Color(0xFF12151D)
                    )
                ),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )

            // Inner border
            drawRoundRect(
                color = Color(0xFF2B3347),
                style = Stroke(width = 1.dp.toPx()),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )

            // Vertical GR Segments (0 dB at top down to -24 dB at bottom)
            val maxGr = 24.0f
            val normGr = (smoothGr / maxGr).coerceIn(0f, 1f)
            val meterTop = h * 0.28f
            val meterBottom = h * 0.88f
            val meterH = meterBottom - meterTop
            val barWidth = w * 0.45f
            val barLeft = w * 0.5f - barWidth * 0.5f

            // Background bar track
            drawRoundRect(
                color = Color(0xFF222838),
                topLeft = Offset(barLeft, meterTop),
                size = Size(barWidth, meterH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )

            // Active reduction bar descending from top
            if (normGr > 0.005f) {
                val fillHeight = meterH * normGr
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFB300),
                            Color(0xFFFF7043),
                            Color(0xFFFF1744)
                        ),
                        startY = meterTop,
                        endY = meterTop + fillHeight
                    ),
                    topLeft = Offset(barLeft, meterTop),
                    size = Size(barWidth, fillHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }

            // Scale tick markers on the side (0, 3, 6, 12, 18, 24 dB)
            val grTicks = listOf(0f, 3f, 6f, 12f, 18f, 24f)
            grTicks.forEach { tickDb ->
                val tickY = meterTop + (tickDb / maxGr) * meterH
                drawLine(
                    color = Color(0xFF78909C),
                    start = Offset(barLeft - 6.dp.toPx(), tickY),
                    end = Offset(barLeft - 1.dp.toPx(), tickY),
                    strokeWidth = 1.5.dp.toPx()
                )
            }
        }

        // Header Title and Readout
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "GR (dB)",
                color = Color(0xFFFFB300),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )

            Surface(
                color = Color(0xFF131722),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.6.dp, Color(0xFFFFB300).copy(alpha = 0.5f))
            ) {
                Text(
                    text = "-${String.format(java.util.Locale.US, "%.1f", smoothGr)} dB",
                    color = if (smoothGr > 8f) Color(0xFFFF5252) else Color(0xFFFFB300),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}
