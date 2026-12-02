package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

private object IntensifyPalette {
    val BgTop = Color(0xFF070A10)
    val BgMid = Color(0xFF0C121D)
    val BgBot = Color(0xFF06080D)
    val CardSurface = Color(0xFF101622).copy(alpha = 0.92f)
    val InsetSurface = Color(0xFF090D15)
    val Border = Color(0xFF233044)
    val TickOff = Color(0xFF1E293B)
    val CyanNeon = Color(0xFF00E5FF)
    val EmeraldNeon = Color(0xFF00E676)
    val AmberNeon = Color(0xFFFFB300)
    val TapeCoral = Color(0xFFFF7043)
    val CrimsonLim = Color(0xFFFF5252)
    val VioletDyn = Color(0xFFA78BFA)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextMuted = Color(0xFF8494AB)
}

private data class IntensifySatModeInfo(
    val id: Int,
    val title: String,
    val subtitle: String,
    val accent: Color
)

private val intensifySatModes = listOf(
    IntensifySatModeInfo(0, "SOFT TUBE", "2ª/3ª harmônica", IntensifyPalette.AmberNeon),
    IntensifySatModeInfo(1, "WARM TAPE", "Fita magnética", IntensifyPalette.TapeCoral),
    IntensifySatModeInfo(2, "CRISP HARM", "Definição / Ar", IntensifyPalette.CyanNeon)
)

private data class IntensifyTelemetryState(
    val densityActivity: Float = 0f,
    val lowEnergy: Float = 0f,
    val highEnergy: Float = 0f,
    val limiterGrDb: Float = 0f
)

/**
 * MODULE: Intensify Pro (ID: 26)
 * - Knob central gigante INTENSITY (168dp+) com halo dinâmico reativo
 * - Knob secundário bipolar BIAS (-1.0 corpo/graves .. +1.0 presença/ar) com snap magnético em 0.0
 * - Seletor de saturação 3 modos (Soft Tube, Warm Tape, Crisp Harmonic) + curva waveshaper em tempo real
 * - Faders destravados (PointerEventPass.Initial) para DRIVE, DETAIL, DYN GUARD e CEILING
 */
@Composable
fun IntensifyControls(
    module: DspModuleState? = null,
    occurrenceIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: occurrenceIndex
    val isPrimary = slotId == 0
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)

    var intensity by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("intensity") ?: AppState.intensifyIntensity).coerceIn(0f, 1f))
    }
    var bias by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("bias") ?: AppState.intensifyBias).coerceIn(-1f, 1f))
    }
    var detailMix by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("detailMix") ?: AppState.intensifyDetailMix).coerceIn(0f, 1f))
    }
    var drive by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("drive") ?: AppState.intensifyDrive).coerceIn(0f, 1f))
    }
    var satMode by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("satMode")?.roundToInt() ?: AppState.intensifySatMode).coerceIn(0, 2))
    }
    var dynPreserve by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("dynPreserve") ?: AppState.intensifyDynPreserve).coerceIn(0f, 1f))
    }
    var ceilingDb by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("ceilingDb") ?: AppState.intensifyCeilingDb).coerceIn(-3f, -0.1f))
    }
    var bypassed by remember(stateKey, module?.bypassed) {
        mutableStateOf(module?.bypassed ?: AppState.intensifyBypass)
    }

    val telemetryState = remember(stateKey) { mutableStateOf(IntensifyTelemetryState()) }

    fun pushToNative() {
        if (module != null) {
            module.params["intensity"] = intensity
            module.params["bias"] = bias
            module.params["detailMix"] = detailMix
            module.params["drive"] = drive
            module.params["satMode"] = satMode.toFloat()
            module.params["dynPreserve"] = dynPreserve
            module.params["ceilingDb"] = ceilingDb
            module.bypassed = bypassed
        }
        if (isPrimary) {
            AppState.intensifyIntensity = intensity
            AppState.intensifyBias = bias
            AppState.intensifyDetailMix = detailMix
            AppState.intensifyDrive = drive
            AppState.intensifySatMode = satMode
            AppState.intensifyDynPreserve = dynPreserve
            AppState.intensifyCeilingDb = ceilingDb
            AppState.intensifyBypass = bypassed
        }
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(26, slotId) {
                DspNative.setIntensifyBypass(bypassed)
                DspNative.setIntensifyParams(
                    intensity,
                    bias,
                    detailMix,
                    drive,
                    satMode,
                    dynPreserve,
                    ceilingDb
                )
            }
        } catch (_: Throwable) {}
    }

    LaunchedEffect(stateKey, AppState.isAudioPlaying, bypassed) {
        pushToNative()
        val scratch = FloatArray(4)
        val initial = telemetryState.value
        var sDensity = initial.densityActivity
        var sLow = initial.lowEnergy
        var sHigh = initial.highEnergy
        var sGrDb = initial.limiterGrDb
        val shouldPoll = AppState.isAudioPlaying && !bypassed

        while (isActive) {
            var tDensity = 0f
            var tLow = 0f
            var tHigh = 0f
            var tGrDb = 0f
            if (shouldPoll && DspNative.isNativeLoaded) {
                try {
                    DspNative.withInstance(26, slotId) {
                        DspNative.getIntensifyTelemetry(scratch)
                    }
                    tDensity = scratch[0].coerceIn(0f, 1f)
                    tLow = scratch[1].coerceIn(0f, 1f)
                    tHigh = scratch[2].coerceIn(0f, 1f)
                    tGrDb = scratch[3].coerceIn(-18f, 0f)
                } catch (_: Throwable) {}
            }

            sDensity = smoothPositiveFrame(sDensity, tDensity, 0.40f, 0.86f)
            sLow = smoothPositiveFrame(sLow, tLow, 0.42f, 0.86f)
            sHigh = smoothPositiveFrame(sHigh, tHigh, 0.42f, 0.86f)
            sGrDb = if (tGrDb < sGrDb) {
                sGrDb + (tGrDb - sGrDb) * 0.55f
            } else {
                val decayed = sGrDb * 0.85f
                if (tGrDb < decayed) tGrDb else if (abs(decayed) < 0.03f && abs(tGrDb) < 0.03f) 0f else decayed
            }

            val prev = telemetryState.value
            if (abs(prev.densityActivity - sDensity) > 1e-4f ||
                abs(prev.lowEnergy - sLow) > 1e-4f ||
                abs(prev.highEnergy - sHigh) > 1e-4f ||
                abs(prev.limiterGrDb - sGrDb) > 1e-3f
            ) {
                telemetryState.value = IntensifyTelemetryState(
                    densityActivity = sDensity,
                    lowEnergy = sLow,
                    highEnergy = sHigh,
                    limiterGrDb = sGrDb
                )
            }

            if (!shouldPoll && sDensity <= 1e-4f && sLow <= 1e-4f && sHigh <= 1e-4f && abs(sGrDb) <= 0.03f) {
                if (prev.densityActivity != 0f || prev.lowEnergy != 0f || prev.highEnergy != 0f || prev.limiterGrDb != 0f) {
                    telemetryState.value = IntensifyTelemetryState()
                }
                break
            }
            delay(24)
        }
    }

    val activeSatInfo = intensifySatModes.getOrElse(satMode) { intensifySatModes[0] }
    val scrollState = rememberScrollState()
    val bgBrush = remember {
        Brush.verticalGradient(
            colors = listOf(IntensifyPalette.BgTop, IntensifyPalette.BgMid, IntensifyPalette.BgBot)
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val availableWidth = maxWidth
        val giantKnobSize = (availableWidth * 0.48f).coerceIn(164.dp, 208.dp)
        val biasKnobSize = (availableWidth * 0.25f).coerceIn(88.dp, 112.dp)

        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. HEADER FUTURISTA + MODO ATIVO
            Surface(
                color = IntensifyPalette.CardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, IntensifyPalette.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(activeSatInfo.accent.copy(alpha = 0.14f))
                                .border(1.dp, activeSatInfo.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "Intensify Pro Engine",
                                tint = activeSatInfo.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "INTENSIFY PRO",
                                    color = IntensifyPalette.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.2.sp
                                )
                                if (slotId > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "#$slotId",
                                        color = IntensifyPalette.CyanNeon,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            Text(
                                text = "SAT: ${activeSatInfo.title} · DYN GUARD ${(dynPreserve * 100f).roundToInt()}%",
                                color = activeSatInfo.accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                intensity = 0.35f
                                bias = 0.00f
                                detailMix = 0.65f
                                drive = 0.25f
                                satMode = 0
                                dynPreserve = 0.70f
                                ceilingDb = -0.30f
                                pushToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(IntensifyPalette.InsetSurface)
                                .border(1.dp, IntensifyPalette.Border, RoundedCornerShape(10.dp))
                                .testTag("intensify_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Resetar Intensify Pro",
                                tint = IntensifyPalette.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                bypassed = !bypassed
                                pushToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (bypassed) Color(0xFF3F1D24) else IntensifyPalette.CyanNeon.copy(alpha = 0.16f)
                                )
                                .border(
                                    1.dp,
                                    if (bypassed) IntensifyPalette.CrimsonLim else IntensifyPalette.CyanNeon,
                                    RoundedCornerShape(10.dp)
                                )
                                .testTag("intensify_bypass_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = if (bypassed) "Ativar Intensify Pro" else "Bypass Intensify Pro",
                                tint = if (bypassed) IntensifyPalette.CrimsonLim else IntensifyPalette.CyanNeon,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 2. PALCO CENTRAL: KNOB GIGANTE INTENSITY + KNOB BIPOLAR BIAS + TELEMETRIA
            Surface(
                color = IntensifyPalette.CardSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, IntensifyPalette.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IntensifyFuturisticKnob(
                            label = "INTENSITY",
                            value = intensity,
                            minVal = 0f,
                            maxVal = 1f,
                            defaultVal = 0.35f,
                            bipolar = false,
                            knobSize = giantKnobSize,
                            accentPrimary = IntensifyPalette.CyanNeon,
                            accentSecondary = IntensifyPalette.EmeraldNeon,
                            valueText = "${(intensity * 100f).roundToInt()}%",
                            telemetryProvider = { telemetryState.value.densityActivity },
                            testTag = "intensify_knob_intensity",
                            onValueChange = {
                                intensity = it
                                pushToNative()
                            }
                        )

                        IntensifyFuturisticKnob(
                            label = "BIAS",
                            value = bias,
                            minVal = -1f,
                            maxVal = 1f,
                            defaultVal = 0.0f,
                            bipolar = true,
                            knobSize = biasKnobSize,
                            accentPrimary = IntensifyPalette.CyanNeon,
                            accentSecondary = IntensifyPalette.AmberNeon,
                            valueText = formatIntensifyBias(bias),
                            telemetryProvider = {
                                if (bias < 0f) telemetryState.value.lowEnergy else telemetryState.value.highEnergy
                            },
                            testTag = "intensify_knob_bias",
                            onValueChange = {
                                bias = it
                                pushToNative()
                            }
                        )
                    }

                    IntensifyTelemetryHud(
                        telemetryState = telemetryState,
                        ceilingDb = ceilingDb,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 3. ESTÁGIO DE SATURAÇÃO HARMÔNICA (MODO + CURVA + DRIVE)
            Surface(
                color = IntensifyPalette.CardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, IntensifyPalette.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HARMONIC SATURATION STAGE",
                            color = IntensifyPalette.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.9.sp
                        )
                        val effSatPct = ((drive * 0.85f + intensity.pow(1.15f) * 0.25f).coerceIn(0f, 1f) * 100f).roundToInt()
                        Text(
                            text = "SAT EFF $effSatPct%",
                            color = activeSatInfo.accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // 3 Saturation Mode Pills (>= 48dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        intensifySatModes.forEach { modeInfo ->
                            val selected = satMode == modeInfo.id
                            Surface(
                                color = if (selected) modeInfo.accent.copy(alpha = 0.18f) else IntensifyPalette.InsetSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) modeInfo.accent else IntensifyPalette.Border),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .testTag("intensify_sat_mode_${modeInfo.id}")
                                    .semantics { contentDescription = "Modo de saturação ${modeInfo.title}" }
                                    .clickable {
                                        satMode = modeInfo.id
                                        pushToNative()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = modeInfo.title,
                                        color = if (selected) modeInfo.accent else IntensifyPalette.TextPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = modeInfo.subtitle,
                                        color = IntensifyPalette.TextMuted,
                                        fontSize = 8.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Mini Waveshaper Transfer Curve Preview + Drive Fader
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IntensifySaturationCurvePreview(
                            satMode = satMode,
                            satDrive = (drive * 0.85f + intensity.pow(1.15f) * 0.25f).coerceIn(0f, 1f),
                            accentColor = activeSatInfo.accent,
                            modifier = Modifier
                                .width(64.dp)
                                .height(42.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            IntensifyUnlockedFaderRow(
                                label = "DRIVE",
                                value = drive,
                                minVal = 0f,
                                maxVal = 1f,
                                defaultVal = 0.25f,
                                accentColor = activeSatInfo.accent,
                                valueText = "${(drive * 100f).roundToInt()}%",
                                testTag = "intensify_slider_drive",
                                onValueChange = {
                                    drive = it
                                    pushToNative()
                                }
                            )
                        }
                    }
                }
            }

            // 4. TEXTURA, PRESERVAÇÃO DINÂMICA & TETO DE SAÍDA (targets >= 48dp)
            Surface(
                color = IntensifyPalette.CardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, IntensifyPalette.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "TEXTURE, DYNAMICS & OUTPUT CEILING",
                        color = IntensifyPalette.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.9.sp
                    )

                    IntensifyUnlockedFaderRow(
                        label = "DETAIL",
                        value = detailMix,
                        minVal = 0f,
                        maxVal = 1f,
                        defaultVal = 0.65f,
                        accentColor = IntensifyPalette.EmeraldNeon,
                        valueText = "${(detailMix * 100f).roundToInt()}%",
                        testTag = "intensify_slider_detail",
                        onValueChange = {
                            detailMix = it
                            pushToNative()
                        }
                    )

                    IntensifyUnlockedFaderRow(
                        label = "DYN GUARD",
                        value = dynPreserve,
                        minVal = 0f,
                        maxVal = 1f,
                        defaultVal = 0.70f,
                        accentColor = IntensifyPalette.VioletDyn,
                        valueText = "${(dynPreserve * 100f).roundToInt()}%",
                        testTag = "intensify_slider_dyn_preserve",
                        onValueChange = {
                            dynPreserve = it
                            pushToNative()
                        }
                    )

                    IntensifyUnlockedFaderRow(
                        label = "CEILING",
                        value = ceilingDb,
                        minVal = -3.0f,
                        maxVal = -0.1f,
                        defaultVal = -0.30f,
                        accentColor = IntensifyPalette.CrimsonLim,
                        valueText = String.format("%.2fdB", ceilingDb),
                        testTag = "intensify_slider_ceiling",
                        onValueChange = {
                            ceilingDb = it
                            pushToNative()
                        }
                    )
                }
            }
        }
    }
}

private fun smoothPositiveFrame(prev: Float, target: Float, attackAlpha: Float, releaseDecay: Float): Float {
    val next = if (target >= prev) {
        prev + (target - prev) * attackAlpha
    } else {
        val decayed = prev * releaseDecay
        if (target > decayed) target else decayed
    }
    return if (next < 0.002f && target < 0.002f) 0f else next.coerceIn(0f, 1f)
}

private fun formatIntensifyBias(bias: Float): String {
    val pct = (bias * 100f).roundToInt()
    return when {
        pct < -3 -> "BODY ${abs(pct)}%"
        pct > 3 -> "AIR +$pct%"
        else -> "NEUTRAL"
    }
}

@Composable
private fun IntensifySaturationCurvePreview(
    satMode: Int,
    satDrive: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(IntensifyPalette.InsetSurface)
            .border(1.dp, IntensifyPalette.Border, RoundedCornerShape(8.dp))
    ) {
        val w = size.width
        val h = size.height
        // Grid crosshair
        drawLine(
            color = Color(0xFF1C2738),
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f),
            strokeWidth = 1f
        )
        drawLine(
            color = Color(0xFF1C2738),
            start = Offset(w * 0.5f, 0f),
            end = Offset(w * 0.5f, h),
            strokeWidth = 1f
        )
        // Linear unity diagonal
        drawLine(
            color = Color(0xFF28354A),
            start = Offset(3f, h - 3f),
            end = Offset(w - 3f, 3f),
            strokeWidth = 1f
        )

        val path = Path()
        val steps = 28
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val x = (t * 2f) - 1f // -1 .. +1
            val y = if (satDrive <= 0.001f) {
                x
            } else {
                when (satMode) {
                    0 -> {
                        val g = 1f + satDrive * 2.2f
                        val shaped = (tanh((x * g).toDouble()) / tanh(g.toDouble())).toFloat()
                        x + 0.85f * (shaped - x)
                    }
                    1 -> {
                        val g = 1f + satDrive * 2.6f
                        val soft = x / (1f + abs(x * g) * 0.65f)
                        x + 0.80f * (soft - x)
                    }
                    else -> {
                        val g = 1f + satDrive * 1.8f
                        val signX = if (x >= 0f) 1f else -1f
                        val harm = x + 0.18f * satDrive * (x * x * signX)
                        (tanh((harm * g).toDouble()) / tanh(g.toDouble())).toFloat()
                    }
                }
            }
            val px = 3f + t * (w - 6f)
            val py = h * 0.5f - y.coerceIn(-1f, 1f) * (h * 0.42f)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }

        drawPath(
            path = path,
            color = accentColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun IntensifyFuturisticKnob(
    label: String,
    value: Float,
    minVal: Float,
    maxVal: Float,
    defaultVal: Float,
    bipolar: Boolean,
    knobSize: Dp,
    accentPrimary: Color,
    accentSecondary: Color,
    valueText: String,
    telemetryProvider: () -> Float,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val norm = ((value - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            color = IntensifyPalette.TextMuted,
            fontSize = if (knobSize >= 150.dp) 12.sp else 10.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.6.sp
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(knobSize)
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag(testTag)
                .semantics { contentDescription = "$label $valueText" }
                .pointerInput(minVal, maxVal, defaultVal, bipolar) {
                    var lastTapMs = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        val downPos = down.position
                        var lastY = downPos.y
                        var maxTravel = 0f
                        var currentRaw = latestValue
                        var snappedZero = bipolar && abs(currentRaw) < 0.035f
                        var lastStep = (((currentRaw - minVal) / (maxVal - minVal)) * 30f).roundToInt()

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val travel = hypot(change.position.x - downPos.x, change.position.y - downPos.y)
                            if (travel > maxTravel) maxTravel = travel

                            val dy = change.position.y - lastY
                            lastY = change.position.y
                            change.consume()

                            if (abs(dy) > 0.05f) {
                                val deltaNorm = -dy / 220f
                                currentRaw = (currentRaw + deltaNorm * (maxVal - minVal)).coerceIn(minVal, maxVal)
                                val outVal = if (bipolar && abs(currentRaw) <= 0.035f) {
                                    if (!snappedZero) {
                                        snappedZero = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    0.0f
                                } else {
                                    snappedZero = false
                                    currentRaw
                                }

                                val step = (((outVal - minVal) / (maxVal - minVal)) * 30f).roundToInt()
                                if (step != lastStep) {
                                    lastStep = step
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                latestOnChange(outVal)
                            }
                        }

                        if (maxTravel < viewConfig.touchSlop) {
                            val now = SystemClock.uptimeMillis()
                            if (now - lastTapMs <= viewConfig.doubleTapTimeoutMillis) {
                                lastTapMs = 0L
                                latestOnChange(defaultVal)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else {
                                lastTapMs = now
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val minDim = size.minDimension
                val activity = telemetryProvider().coerceIn(0f, 1f)

                val outerHaloR = minDim * (0.44f + activity * 0.05f)
                val arcR = minDim * 0.41f
                val bodyR = minDim * 0.33f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentPrimary.copy(alpha = 0.06f + activity * 0.24f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerHaloR
                    ),
                    radius = outerHaloR,
                    center = center
                )

                val segmentCount = 32
                val startDeg = 135f
                val totalSweep = 270f
                val normIdx = (norm * (segmentCount - 1)).roundToInt()
                val midIdx = (segmentCount - 1) / 2

                for (i in 0 until segmentCount) {
                    val frac = i.toFloat() / (segmentCount - 1).toFloat()
                    val rad = Math.toRadians((startDeg + frac * totalSweep).toDouble())
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()

                    val lit = if (bipolar) {
                        if (normIdx >= midIdx) i in midIdx..normIdx else i in normIdx..midIdx
                    } else {
                        i <= normIdx
                    }

                    val segColor = when {
                        !lit -> IntensifyPalette.TickOff
                        bipolar && i < midIdx -> accentSecondary
                        !bipolar && frac > 0.72f -> accentSecondary
                        else -> accentPrimary
                    }

                    val inner = arcR - 5.dp.toPx()
                    val outer = arcR + (if (lit) 3.dp.toPx() else 1.dp.toPx())
                    drawLine(
                        color = segColor,
                        start = Offset(center.x + cosA * inner, center.y + sinA * inner),
                        end = Offset(center.x + cosA * outer, center.y + sinA * outer),
                        strokeWidth = if (lit) 2.8.dp.toPx() else 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1F2A3D), Color(0xFF101622), Color(0xFF080C12)),
                        center = Offset(center.x - bodyR * 0.22f, center.y - bodyR * 0.22f),
                        radius = bodyR * 1.4f
                    ),
                    radius = bodyR,
                    center = center
                )
                drawCircle(
                    color = accentPrimary.copy(alpha = 0.25f + activity * 0.35f),
                    radius = bodyR,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                val pointerRad = Math.toRadians((startDeg + norm * totalSweep).toDouble())
                val pCos = cos(pointerRad).toFloat()
                val pSin = sin(pointerRad).toFloat()
                val pColor = if (bipolar && norm < 0.49f) accentSecondary else accentPrimary

                drawLine(
                    color = pColor,
                    start = Offset(center.x + pCos * (bodyR * 0.32f), center.y + pSin * (bodyR * 0.32f)),
                    end = Offset(center.x + pCos * (bodyR * 0.88f), center.y + pSin * (bodyR * 0.88f)),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            if (knobSize >= 150.dp) {
                Text(
                    text = valueText,
                    color = IntensifyPalette.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        if (knobSize < 150.dp) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(IntensifyPalette.InsetSurface)
                    .border(1.dp, IntensifyPalette.Border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = valueText,
                    color = if (bipolar && value < -0.03f) accentSecondary else accentPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun IntensifyTelemetryHud(
    telemetryState: State<IntensifyTelemetryState>,
    ceilingDb: Float,
    modifier: Modifier = Modifier
) {
    val grDb = telemetryState.value.limiterGrDb
    val grColor by animateColorAsState(
        targetValue = if (grDb < -0.2f) IntensifyPalette.CrimsonLim else IntensifyPalette.TextMuted,
        animationSpec = tween(120),
        label = "intensify_gr_color"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(IntensifyPalette.InsetSurface)
            .border(1.dp, IntensifyPalette.Border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(22.dp)
                .semantics { contentDescription = "Medidor espectral Low, Density e High" }
        ) {
            val t = telemetryState.value
            val barW = (size.width - 16.dp.toPx()) / 3f
            val barH = 8.dp.toPx()
            val y = (size.height - barH) * 0.5f

            val items = listOf(
                Pair(t.lowEnergy, IntensifyPalette.AmberNeon),
                Pair(t.densityActivity, IntensifyPalette.EmeraldNeon),
                Pair(t.highEnergy, IntensifyPalette.CyanNeon)
            )

            items.forEachIndexed { idx, (level, color) ->
                val x = idx * (barW + 8.dp.toPx())
                drawRoundRect(
                    color = Color(0xFF172030),
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, y),
                    size = Size(barW * level.coerceIn(0f, 1f), barH),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = String.format("CEIL %.1f | GR %.1fdB", ceilingDb, grDb),
            color = grColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.testTag("intensify_gr_readout")
        )
    }
}

@Composable
private fun IntensifyUnlockedFaderRow(
    label: String,
    value: Float,
    minVal: Float,
    maxVal: Float,
    defaultVal: Float,
    accentColor: Color,
    valueText: String,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val latestOnChange by rememberUpdatedState(onValueChange)
    val norm = ((value - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = accentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(66.dp),
            maxLines = 1
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag(testTag)
                .semantics { contentDescription = "$label $valueText" }
                .pointerInput(minVal, maxVal, defaultVal) {
                    var lastTapMs = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        val downPos = down.position
                        var maxTravel = 0f
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        var current = (minVal + (downPos.x / widthPx).coerceIn(0f, 1f) * (maxVal - minVal)).coerceIn(minVal, maxVal)
                        var lastStep = (((current - minVal) / (maxVal - minVal)) * 25f).roundToInt()
                        latestOnChange(current)

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val travel = hypot(change.position.x - downPos.x, change.position.y - downPos.y)
                            if (travel > maxTravel) maxTravel = travel
                            change.consume()

                            current = (minVal + (change.position.x / widthPx).coerceIn(0f, 1f) * (maxVal - minVal)).coerceIn(minVal, maxVal)
                            val step = (((current - minVal) / (maxVal - minVal)) * 25f).roundToInt()
                            if (step != lastStep) {
                                lastStep = step
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestOnChange(current)
                        }

                        if (maxTravel < viewConfig.touchSlop) {
                            val now = SystemClock.uptimeMillis()
                            if (now - lastTapMs <= viewConfig.doubleTapTimeoutMillis) {
                                lastTapMs = 0L
                                latestOnChange(defaultVal)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else {
                                lastTapMs = now
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackH = 7.dp.toPx()
                val cy = size.height * 0.5f
                val padX = 8.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val fillW = usableW * norm

                drawRoundRect(
                    color = Color(0xFF1B2433),
                    topLeft = Offset(padX, cy - trackH * 0.5f),
                    size = Size(usableW, trackH),
                    cornerRadius = CornerRadius(trackH * 0.5f)
                )
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(padX, cy - trackH * 0.5f),
                    size = Size(fillW, trackH),
                    cornerRadius = CornerRadius(trackH * 0.5f)
                )
                drawCircle(
                    color = IntensifyPalette.TextPrimary,
                    radius = 9.dp.toPx(),
                    center = Offset(padX + fillW, cy)
                )
                drawCircle(
                    color = accentColor,
                    radius = 5.dp.toPx(),
                    center = Offset(padX + fillW, cy)
                )
            }
        }
        Text(
            text = valueText,
            color = IntensifyPalette.TextPrimary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(54.dp),
            maxLines = 1
        )
    }
}
