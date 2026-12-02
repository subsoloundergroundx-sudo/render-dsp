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
import androidx.compose.material.icons.filled.AutoFixHigh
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
import androidx.compose.ui.text.style.TextAlign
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
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

private object PerfectEndsPalette {
    val BgTop = Color(0xFF070A10)
    val BgMid = Color(0xFF0D1320)
    val BgBot = Color(0xFF05070C)
    val CardSurface = Color(0xFF101724).copy(alpha = 0.92f)
    val InsetSurface = Color(0xFF090D15)
    val Border = Color(0xFF243147)
    val TickOff = Color(0xFF1D283A)
    val DeRingCyan = Color(0xFF00E5FF)
    val TapeAmber = Color(0xFFFFB300)
    val TransientEmerald = Color(0xFF00E676)
    val WidthViolet = Color(0xFFB388FF)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextMuted = Color(0xFF8899B2)
}

private data class PerfectEndsTelemetryState(
    val hatEnergy: Float = 0f,
    val attenuationDb: Float = 0f,
    val widthActivity: Float = 0f
)

private data class PerfectEndsModeDescriptor(
    val id: Int,
    val title: String,
    val subtitle: String,
    val accent: Color
)

private val perfectEndsModes = listOf(
    PerfectEndsModeDescriptor(0, "DE-RING", "FFT Hann", PerfectEndsPalette.DeRingCyan),
    PerfectEndsModeDescriptor(1, "TAPE VELVET", "2x OS Tanh", PerfectEndsPalette.TapeAmber),
    PerfectEndsModeDescriptor(2, "TRANSIENT", "Needle Tame", PerfectEndsPalette.TransientEmerald)
)

/**
 * MODULE: Perfect Ends (ID: 27)
 * Mastering processor strictly isolated to the hi-hat band [hatLowHz .. hatHighHz].
 * - Unlocked PointerEventPass.Initial gesture handling for knobs and MIX fader inside HorizontalPager/scroll.
 * - Live [hatLowHz .. hatHighHz] vs Bypass Band visualizer and 60fps telemetry metering.
 */
@Composable
fun PerfectEndsControls(
    module: DspModuleState? = null,
    occurrenceIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: occurrenceIndex
    val isPrimary = slotId == 0
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)

    var mode by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("mode")?.roundToInt() ?: AppState.perfectEndsMode).coerceIn(0, 2))
    }
    var hatLowHz by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("hatLowHz") ?: AppState.perfectEndsHatLowHz).coerceIn(4500f, 10000f))
    }
    var hatHighHz by remember(stateKey) {
        mutableFloatStateOf(
            (module?.params?.get("hatHighHz") ?: AppState.perfectEndsHatHighHz)
                .coerceIn(10000f, 18000f)
                .coerceAtLeast(hatLowHz + 500f)
        )
    }
    var softness by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("softness") ?: AppState.perfectEndsSoftness).coerceIn(0f, 1f))
    }
    var stereoWidth by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("stereoWidth") ?: AppState.perfectEndsStereoWidth).coerceIn(0f, 2f))
    }
    var mix by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("mix") ?: AppState.perfectEndsMix).coerceIn(0f, 1f))
    }
    var bypassed by remember(stateKey, module?.bypassed) {
        mutableStateOf(module?.bypassed ?: AppState.perfectEndsBypass)
    }

    val telemetryState = remember(stateKey) { mutableStateOf(PerfectEndsTelemetryState()) }

    fun pushToNative() {
        val safeLow = hatLowHz.coerceIn(4500f, 10000f)
        val safeHigh = hatHighHz.coerceIn(10000f, 18000f).coerceAtLeast(safeLow + 500f)
        if (module != null) {
            module.params["mode"] = mode.toFloat()
            module.params["hatLowHz"] = safeLow
            module.params["hatHighHz"] = safeHigh
            module.params["softness"] = softness
            module.params["stereoWidth"] = stereoWidth
            module.params["mix"] = mix
            module.bypassed = bypassed
        }
        if (isPrimary) {
            AppState.perfectEndsMode = mode
            AppState.perfectEndsHatLowHz = safeLow
            AppState.perfectEndsHatHighHz = safeHigh
            AppState.perfectEndsSoftness = softness
            AppState.perfectEndsStereoWidth = stereoWidth
            AppState.perfectEndsMix = mix
            AppState.perfectEndsBypass = bypassed
        }
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(27, slotId) {
                DspNative.setPerfectEndsBypass(bypassed)
                DspNative.setPerfectEndsParams(mode, safeLow, safeHigh, softness, stereoWidth, mix)
            }
        } catch (_: Throwable) {}
    }

    LaunchedEffect(stateKey, AppState.isAudioPlaying, bypassed) {
        pushToNative()
        val scratch = FloatArray(3)
        val initial = telemetryState.value
        var sHat = initial.hatEnergy
        var sAtten = initial.attenuationDb
        var sWidth = initial.widthActivity
        val shouldPoll = AppState.isAudioPlaying && !bypassed

        while (isActive) {
            var tHat = 0f
            var tAtten = 0f
            var tWidth = 0f
            if (shouldPoll && DspNative.isNativeLoaded) {
                try {
                    DspNative.withInstance(27, slotId) {
                        DspNative.getPerfectEndsTelemetry(scratch)
                    }
                    tHat = scratch[0].coerceIn(0f, 1f)
                    tAtten = scratch[1].coerceIn(0f, 24f)
                    tWidth = scratch[2].coerceIn(0f, 1f)
                } catch (_: Throwable) {}
            }

            sHat = smoothTelemetryValue(sHat, tHat, 0.42f, 0.86f)
            sAtten = smoothTelemetryValue(sAtten, tAtten, 0.48f, 0.85f)
            sWidth = smoothTelemetryValue(sWidth, tWidth, 0.40f, 0.86f)

            val prev = telemetryState.value
            if (abs(prev.hatEnergy - sHat) > 1e-4f ||
                abs(prev.attenuationDb - sAtten) > 1e-3f ||
                abs(prev.widthActivity - sWidth) > 1e-4f
            ) {
                telemetryState.value = PerfectEndsTelemetryState(
                    hatEnergy = sHat,
                    attenuationDb = sAtten,
                    widthActivity = sWidth
                )
            }

            if (!shouldPoll && sHat <= 1e-4f && sAtten <= 1e-3f && sWidth <= 1e-4f) {
                if (prev.hatEnergy != 0f || prev.attenuationDb != 0f || prev.widthActivity != 0f) {
                    telemetryState.value = PerfectEndsTelemetryState()
                }
                break
            }
            delay(24)
        }
    }

    val activeModeDesc = perfectEndsModes[mode.coerceIn(0, 2)]
    val modeAccent by animateColorAsState(
        targetValue = activeModeDesc.accent,
        animationSpec = tween(180),
        label = "perfect_ends_mode_accent"
    )
    val scrollState = rememberScrollState()
    val bgBrush = remember {
        Brush.verticalGradient(
            colors = listOf(PerfectEndsPalette.BgTop, PerfectEndsPalette.BgMid, PerfectEndsPalette.BgBot)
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
        val knobSize = ((maxWidth - 48.dp) * 0.42f).coerceIn(92.dp, 132.dp)

        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. HEADER + BYPASS / RESET (48dp touch targets)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = PerfectEndsPalette.CardSurface,
                border = BorderStroke(1.dp, PerfectEndsPalette.Border)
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(modeAccent.copy(alpha = 0.16f))
                                .border(1.dp, modeAccent.copy(alpha = 0.55f), RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = "Perfect Ends",
                                tint = modeAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "PERFECT ENDS",
                                color = PerfectEndsPalette.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.2.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "HI-HAT BAND ISOLATION DSP",
                                color = modeAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                mode = 0
                                hatLowHz = 6000f
                                hatHighHz = 14000f
                                softness = 0.45f
                                stereoWidth = 1.25f
                                mix = 1.0f
                                bypassed = false
                                pushToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("perfect_ends_reset_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Resetar Perfect Ends",
                                tint = PerfectEndsPalette.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        val bypassTint = if (!bypassed) modeAccent else Color(0xFF475569)
                        IconButton(
                            onClick = {
                                bypassed = !bypassed
                                pushToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (!bypassed) modeAccent.copy(alpha = 0.16f) else Color(0xFF141B29)
                                )
                                .border(
                                    1.dp,
                                    if (!bypassed) modeAccent.copy(alpha = 0.65f) else PerfectEndsPalette.Border,
                                    RoundedCornerShape(10.dp)
                                )
                                .testTag("perfect_ends_bypass_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = if (bypassed) "Ativar Perfect Ends" else "Desativar Perfect Ends",
                                tint = bypassTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. SELETOR EXCLUSIVO DOS 3 MODOS (48dp height)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                perfectEndsModes.forEach { m ->
                    val selected = mode == m.id
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) m.accent.copy(alpha = 0.18f) else PerfectEndsPalette.CardSurface,
                        border = BorderStroke(
                            width = if (selected) 1.4.dp else 1.dp,
                            color = if (selected) m.accent else PerfectEndsPalette.Border
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable {
                                mode = m.id
                                pushToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            .testTag("perfect_ends_mode_${m.id}")
                            .semantics { contentDescription = "${m.title} ${m.subtitle}" }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = m.title,
                                color = if (selected) m.accent else PerfectEndsPalette.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = m.subtitle,
                                color = if (selected) PerfectEndsPalette.TextPrimary.copy(alpha = 0.85f) else PerfectEndsPalette.TextMuted,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // 3. VISUALIZADOR DE BANDA ISOLADA [hatLowHz .. hatHighHz] + TELEMETRIA
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = PerfectEndsPalette.CardSurface,
                border = BorderStroke(1.dp, PerfectEndsPalette.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BAND: ${formatPerfectEndsFreq(hatLowHz)} – ${formatPerfectEndsFreq(hatHighHz)}",
                            color = modeAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "BYPASS: < ${formatPerfectEndsFreq(hatLowHz)} & > ${formatPerfectEndsFreq(hatHighHz)}",
                            color = PerfectEndsPalette.TextMuted,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    PerfectEndsBandVisualizer(
                        hatLowHz = hatLowHz,
                        hatHighHz = hatHighHz,
                        softness = softness,
                        stereoWidth = stereoWidth,
                        modeAccent = modeAccent,
                        bypassed = bypassed,
                        telemetryState = telemetryState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                    )

                    PerfectEndsTelemetryHud(
                        telemetryState = telemetryState,
                        modeAccent = modeAccent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 4. GRID 2x2 DE KNOBS ANTI-TRAVAMENTO
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = PerfectEndsPalette.CardSurface,
                border = BorderStroke(1.dp, PerfectEndsPalette.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top
                    ) {
                        PerfectEndsKnob(
                            label = "HAT LOW",
                            value = hatLowHz,
                            minVal = 4500f,
                            maxVal = 10000f,
                            defaultVal = 6000f,
                            bipolar = false,
                            knobSize = knobSize,
                            accentPrimary = modeAccent,
                            accentSecondary = PerfectEndsPalette.WidthViolet,
                            valueText = formatPerfectEndsFreq(hatLowHz),
                            activityProvider = { telemetryState.value.hatEnergy * 0.6f },
                            testTag = "perfect_ends_knob_hat_low",
                            onValueChange = { nextLow ->
                                val clampedLow = nextLow.coerceIn(4500f, 10000f)
                                hatLowHz = clampedLow
                                if (hatHighHz < clampedLow + 500f) {
                                    hatHighHz = (clampedLow + 500f).coerceIn(10000f, 18000f)
                                }
                                pushToNative()
                            }
                        )

                        PerfectEndsKnob(
                            label = "HAT HIGH",
                            value = hatHighHz,
                            minVal = 10000f,
                            maxVal = 18000f,
                            defaultVal = 14000f,
                            bipolar = false,
                            knobSize = knobSize,
                            accentPrimary = modeAccent,
                            accentSecondary = PerfectEndsPalette.WidthViolet,
                            valueText = formatPerfectEndsFreq(hatHighHz),
                            activityProvider = { telemetryState.value.hatEnergy * 0.6f },
                            testTag = "perfect_ends_knob_hat_high",
                            onValueChange = { nextHigh ->
                                val minAllowed = (hatLowHz + 500f).coerceAtLeast(10000f)
                                hatHighHz = nextHigh.coerceIn(minAllowed, 18000f)
                                pushToNative()
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top
                    ) {
                        PerfectEndsKnob(
                            label = "SOFTNESS",
                            value = softness,
                            minVal = 0f,
                            maxVal = 1f,
                            defaultVal = 0.45f,
                            bipolar = false,
                            knobSize = knobSize,
                            accentPrimary = modeAccent,
                            accentSecondary = PerfectEndsPalette.TapeAmber,
                            valueText = "${(softness * 100f).roundToInt()}%",
                            activityProvider = { (telemetryState.value.attenuationDb / 8f).coerceIn(0f, 1f) },
                            testTag = "perfect_ends_knob_softness",
                            onValueChange = { nextSoft ->
                                softness = nextSoft.coerceIn(0f, 1f)
                                pushToNative()
                            }
                        )

                        PerfectEndsKnob(
                            label = "HAT WIDTH",
                            value = stereoWidth,
                            minVal = 0f,
                            maxVal = 2f,
                            defaultVal = 1.25f,
                            bipolar = true,
                            knobSize = knobSize,
                            accentPrimary = PerfectEndsPalette.WidthViolet,
                            accentSecondary = PerfectEndsPalette.DeRingCyan,
                            valueText = "${(stereoWidth * 100f).roundToInt()}%",
                            activityProvider = { telemetryState.value.widthActivity },
                            testTag = "perfect_ends_knob_width",
                            onValueChange = { nextWidth ->
                                stereoWidth = nextWidth.coerceIn(0f, 2f)
                                pushToNative()
                            }
                        )
                    }
                }
            }

            // 5. FADER MIX DRY / WET ANTI-TRAVAMENTO (48dp touch height)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = PerfectEndsPalette.CardSurface,
                border = BorderStroke(1.dp, PerfectEndsPalette.Border)
            ) {
                PerfectEndsHorizontalFader(
                    label = "MIX",
                    value = mix,
                    defaultVal = 1.0f,
                    accentColor = modeAccent,
                    valueText = "${(mix * 100f).roundToInt()}%",
                    testTag = "perfect_ends_mix_slider",
                    onValueChange = { nextMix ->
                        mix = nextMix.coerceIn(0f, 1f)
                        pushToNative()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }
    }
}

private fun smoothTelemetryValue(current: Float, target: Float, attackCoeff: Float, releaseDecay: Float): Float {
    val next = if (target > current) {
        current + (target - current) * attackCoeff
    } else {
        val decayed = current * releaseDecay
        if (target > decayed) target else decayed
    }
    return if (next < 0.004f && target < 0.004f) 0f else next.coerceIn(0f, 24f)
}

private fun formatPerfectEndsFreq(hz: Float): String {
    return if (hz >= 1000f) {
        String.format("%.1f kHz", hz / 1000f)
    } else {
        "${hz.roundToInt()} Hz"
    }
}

@Composable
private fun PerfectEndsBandVisualizer(
    hatLowHz: Float,
    hatHighHz: Float,
    softness: Float,
    stereoWidth: Float,
    modeAccent: Color,
    bypassed: Boolean,
    telemetryState: State<PerfectEndsTelemetryState>,
    modifier: Modifier = Modifier
) {
    val curvePath = remember { Path() }
    val gridFreqs = remember { floatArrayOf(2000f, 4000f, 8000f, 12000f, 16000f) }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(PerfectEndsPalette.InsetSurface)
            .border(1.dp, PerfectEndsPalette.Border, RoundedCornerShape(10.dp))
            .semantics {
                contentDescription = "Visualizador da janela do hi-hat entre ${formatPerfectEndsFreq(hatLowHz)} e ${formatPerfectEndsFreq(hatHighHz)}"
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@Canvas

        val minLog = ln(1500f)
        val maxLog = ln(20000f)
        fun freqToX(hz: Float): Float {
            val t = ((ln(hz.coerceIn(1500f, 20000f)) - minLog) / (maxLog - minLog)).coerceIn(0f, 1f)
            return t * w
        }

        val xLow = freqToX(hatLowHz)
        val xHigh = freqToX(hatHighHz)
        val t = telemetryState.value
        val energy = if (bypassed) 0f else t.hatEnergy.coerceIn(0f, 1f)
        val attenNorm = if (bypassed) 0f else (t.attenuationDb / 10f).coerceIn(0f, 1f)
        val activeColor = if (bypassed) Color(0xFF64748B) else modeAccent

        // Grid logarítmico discreto (2k, 4k, 8k, 12k, 16k)
        for (gf in gridFreqs) {
            val gx = freqToX(gf)
            drawLine(
                color = Color(0xFF172233),
                start = Offset(gx, 0f),
                end = Offset(gx, h),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Regiões Bypass (Escuras / Intactas)
        drawRect(
            color = Color(0xFF060910).copy(alpha = 0.65f),
            topLeft = Offset(0f, 0f),
            size = Size(xLow, h)
        )
        drawRect(
            color = Color(0xFF060910).copy(alpha = 0.65f),
            topLeft = Offset(xHigh, 0f),
            size = Size((w - xHigh).coerceAtLeast(0f), h)
        )

        // Janela isolada do Hi-Hat [hatLowHz .. hatHighHz]
        val bandW = (xHigh - xLow).coerceAtLeast(4f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    activeColor.copy(alpha = 0.24f + energy * 0.26f),
                    activeColor.copy(alpha = 0.04f)
                )
            ),
            topLeft = Offset(xLow, 0f),
            size = Size(bandW, h)
        )

        // Curva de resposta da banda isolada + atenuação ativa
        curvePath.reset()
        val steps = 48
        val baseLineY = h * 0.80f
        val peakHeight = h * (0.28f + softness * 0.22f + energy * 0.22f)
        val dipFactor = attenNorm * 0.42f

        for (i in 0..steps) {
            val x = (i.toFloat() / steps.toFloat()) * w
            val inWindow = if (x in xLow..xHigh) {
                val u = ((x - xLow) / bandW).coerceIn(0f, 1f)
                sin(u * Math.PI).toFloat()
            } else {
                0f
            }
            val ripple = if (x in xLow..xHigh) {
                0.08f * sin((i * 0.9f)).toFloat() * (1f - dipFactor)
            } else {
                0f
            }
            val y = (baseLineY - inWindow * peakHeight * (1f - dipFactor) + ripple * h).coerceIn(6.dp.toPx(), h - 6.dp.toPx())
            if (i == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
        }

        drawPath(
            path = curvePath,
            color = activeColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Indicador sutil de largura estéreo dentro da janela
        val widthGlowW = (bandW * (stereoWidth.coerceIn(0f, 2f) * 0.45f)).coerceAtMost(bandW)
        val midX = (xLow + xHigh) * 0.5f
        drawLine(
            color = PerfectEndsPalette.WidthViolet.copy(alpha = 0.55f + t.widthActivity * 0.4f),
            start = Offset(midX - widthGlowW * 0.5f, h - 5.dp.toPx()),
            end = Offset(midX + widthGlowW * 0.5f, h - 5.dp.toPx()),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Fronteiras de corte [hatLowHz] e [hatHighHz]
        drawLine(
            color = activeColor.copy(alpha = 0.85f),
            start = Offset(xLow, 0f),
            end = Offset(xLow, h),
            strokeWidth = 1.8.dp.toPx()
        )
        drawLine(
            color = activeColor.copy(alpha = 0.85f),
            start = Offset(xHigh, 0f),
            end = Offset(xHigh, h),
            strokeWidth = 1.8.dp.toPx()
        )
    }
}

@Composable
private fun PerfectEndsTelemetryHud(
    telemetryState: State<PerfectEndsTelemetryState>,
    modeAccent: Color,
    modifier: Modifier = Modifier
) {
    val t = telemetryState.value
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(PerfectEndsPalette.InsetSurface)
            .border(1.dp, PerfectEndsPalette.Border, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(18.dp)
                .semantics { contentDescription = "Telemetria de energia do hi-hat, atenuação e largura estéreo" }
        ) {
            val cur = telemetryState.value
            val barW = (size.width - 16.dp.toPx()) / 3f
            val barH = 7.dp.toPx()
            val y = (size.height - barH) * 0.5f

            val items = listOf(
                Pair(cur.hatEnergy.coerceIn(0f, 1f), modeAccent),
                Pair((cur.attenuationDb / 12f).coerceIn(0f, 1f), PerfectEndsPalette.TapeAmber),
                Pair(cur.widthActivity.coerceIn(0f, 1f), PerfectEndsPalette.WidthViolet)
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
                    size = Size(barW * level, barH),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = String.format("DE-RING -%.1f dB", t.attenuationDb),
            color = if (t.attenuationDb > 0.25f) modeAccent else PerfectEndsPalette.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.testTag("perfect_ends_atten_readout")
        )
    }
}

@Composable
private fun PerfectEndsKnob(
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
    activityProvider: () -> Float,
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
            color = PerfectEndsPalette.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.4.sp
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(knobSize)
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag(testTag)
                .semantics { contentDescription = "$label $valueText" }
                .pointerInput(minVal, maxVal, defaultVal) {
                    var lastTapMs = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        val downPos = down.position
                        var lastY = downPos.y
                        var maxTravel = 0f
                        var current = latestValue
                        var lastStep = (((current - minVal) / (maxVal - minVal)) * 30f).roundToInt()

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
                                val deltaNorm = -dy / 210f
                                current = (current + deltaNorm * (maxVal - minVal)).coerceIn(minVal, maxVal)
                                val step = (((current - minVal) / (maxVal - minVal)) * 30f).roundToInt()
                                if (step != lastStep) {
                                    lastStep = step
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                latestOnChange(current)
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
                val activity = activityProvider().coerceIn(0f, 1f)

                val haloR = minDim * (0.45f + activity * 0.04f)
                val arcR = minDim * 0.42f
                val bodyR = minDim * 0.33f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentPrimary.copy(alpha = 0.05f + activity * 0.22f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = haloR
                    ),
                    radius = haloR,
                    center = center
                )

                val segmentCount = 28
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
                        !lit -> PerfectEndsPalette.TickOff
                        bipolar && i < midIdx -> accentSecondary
                        else -> accentPrimary
                    }

                    val inner = arcR - 4.dp.toPx()
                    val outer = arcR + (if (lit) 3.dp.toPx() else 1.dp.toPx())
                    drawLine(
                        color = segColor,
                        start = Offset(center.x + cosA * inner, center.y + sinA * inner),
                        end = Offset(center.x + cosA * outer, center.y + sinA * outer),
                        strokeWidth = if (lit) 2.6.dp.toPx() else 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF202C40), Color(0xFF101724), Color(0xFF070B11)),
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
                    style = Stroke(width = 1.4.dp.toPx())
                )

                val pointerRad = Math.toRadians((startDeg + norm * totalSweep).toDouble())
                val pCos = cos(pointerRad).toFloat()
                val pSin = sin(pointerRad).toFloat()
                val pColor = if (bipolar && norm < 0.49f) accentSecondary else accentPrimary

                drawLine(
                    color = pColor,
                    start = Offset(center.x + pCos * (bodyR * 0.30f), center.y + pSin * (bodyR * 0.30f)),
                    end = Offset(center.x + pCos * (bodyR * 0.88f), center.y + pSin * (bodyR * 0.88f)),
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(PerfectEndsPalette.InsetSurface)
                .border(1.dp, PerfectEndsPalette.Border, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = valueText,
                color = if (bipolar && norm < 0.48f) accentSecondary else accentPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun PerfectEndsHorizontalFader(
    label: String,
    value: Float,
    defaultVal: Float,
    accentColor: Color,
    valueText: String,
    testTag: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val latestOnChange by rememberUpdatedState(onValueChange)
    val norm = value.coerceIn(0f, 1f)

    Row(
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            color = accentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(34.dp)
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag(testTag)
                .semantics { contentDescription = "$label $valueText" }
                .pointerInput(defaultVal) {
                    var lastTapMs = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        val downPos = down.position
                        var maxTravel = 0f
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        var current = (downPos.x / widthPx).coerceIn(0f, 1f)
                        var lastStep = (current * 25f).roundToInt()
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

                            current = (change.position.x / widthPx).coerceIn(0f, 1f)
                            val step = (current * 25f).roundToInt()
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
                val trackH = 8.dp.toPx()
                val cy = size.height * 0.5f
                val padX = 8.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val fillW = usableW * norm

                drawRoundRect(
                    color = Color(0xFF192233),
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
                    color = PerfectEndsPalette.TextPrimary,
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

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(52.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(PerfectEndsPalette.InsetSurface)
                .border(1.dp, PerfectEndsPalette.Border, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Text(
                text = valueText,
                color = PerfectEndsPalette.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
