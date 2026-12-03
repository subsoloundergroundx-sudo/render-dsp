package com.example.ui.components

import android.os.SystemClock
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
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.res.stringResource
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
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private object BloomPalette {
    val BgTop = Color(0xFF0A0710)
    val BgMid = Color(0xFF140B1E)
    val BgBot = Color(0xFF07050B)
    val CardSurface = Color(0xFF171022).copy(alpha = 0.94f)
    val InsetSurface = Color(0xFF0D0814)
    val Border = Color(0xFF332046)
    val TickOff = Color(0xFF281A37)
    val RosePrimary = Color(0xFFFF4F9A)
    val MagentaGlow = Color(0xFFFF78B7)
    val CoolMint = Color(0xFF5CE6D0)
    val WarmAmber = Color(0xFFFFB86C)
    val TextPrimary = Color(0xFFF6ECF8)
    val TextMuted = Color(0xFFA78BB8)
}

private data class BloomTelemetryUiState(
    val gainCurveDb: FloatArray = FloatArray(64),
    val energyDeltaDb: Float = 0f,
    val transientActivity: Float = 0f
)

@Composable
fun BloomMaxProControls(
    module: DspModuleState? = null,
    occurrenceIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: occurrenceIndex
    val isPrimary = slotId == 0
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)

    var amount by remember(stateKey) { mutableFloatStateOf((module?.params?.get("amount") ?: AppState.bloomAmount).coerceIn(0f, 1f)) }
    var squash by remember(stateKey) { mutableFloatStateOf((module?.params?.get("squash") ?: AppState.bloomSquash).coerceIn(0f, 1f)) }
    var tilt by remember(stateKey) { mutableFloatStateOf((module?.params?.get("tilt") ?: AppState.bloomTilt).coerceIn(-1f, 1f)) }
    var transientFocus by remember(stateKey) { mutableFloatStateOf((module?.params?.get("transientFocus") ?: AppState.bloomTransientFocus).coerceIn(0f, 1f)) }
    var targetBlend by remember(stateKey) { mutableFloatStateOf((module?.params?.get("targetBlend") ?: AppState.bloomTargetBlend).coerceIn(0f, 1f)) }
    var biasLow by remember(stateKey) { mutableFloatStateOf((module?.params?.get("biasLow") ?: AppState.bloomBiasLow).coerceIn(-1f, 1f)) }
    var biasLoMid by remember(stateKey) { mutableFloatStateOf((module?.params?.get("biasLoMid") ?: AppState.bloomBiasLoMid).coerceIn(-1f, 1f)) }
    var biasHiMid by remember(stateKey) { mutableFloatStateOf((module?.params?.get("biasHiMid") ?: AppState.bloomBiasHiMid).coerceIn(-1f, 1f)) }
    var biasHigh by remember(stateKey) { mutableFloatStateOf((module?.params?.get("biasHigh") ?: AppState.bloomBiasHigh).coerceIn(-1f, 1f)) }
    var hqRenderMode by remember(stateKey) { mutableStateOf((module?.params?.get("hqRenderMode")?.let { it >= 0.5f } ?: AppState.bloomHqRenderMode)) }
    var bypassed by remember(stateKey, module?.bypassed) { mutableStateOf(module?.bypassed ?: AppState.bloomMaxProBypass) }

    val telemetryState = remember(stateKey) { mutableStateOf(BloomTelemetryUiState()) }

    fun pushToNative() {
        if (module != null) {
            module.params["amount"] = amount
            module.params["squash"] = squash
            module.params["tilt"] = tilt
            module.params["transientFocus"] = transientFocus
            module.params["targetBlend"] = targetBlend
            module.params["biasLow"] = biasLow
            module.params["biasLoMid"] = biasLoMid
            module.params["biasHiMid"] = biasHiMid
            module.params["biasHigh"] = biasHigh
            module.params["hqRenderMode"] = if (hqRenderMode) 1f else 0f
            module.bypassed = bypassed
        }
        if (isPrimary) {
            AppState.bloomAmount = amount
            AppState.bloomSquash = squash
            AppState.bloomTilt = tilt
            AppState.bloomTransientFocus = transientFocus
            AppState.bloomTargetBlend = targetBlend
            AppState.bloomBiasLow = biasLow
            AppState.bloomBiasLoMid = biasLoMid
            AppState.bloomBiasHiMid = biasHiMid
            AppState.bloomBiasHigh = biasHigh
            AppState.bloomHqRenderMode = hqRenderMode
            AppState.bloomMaxProBypass = bypassed
        }
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(28, slotId) {
                DspNative.setBloomMaxProBypass(bypassed)
                DspNative.setBloomMaxProParams(
                    amount, squash, tilt, transientFocus, targetBlend,
                    biasLow, biasLoMid, biasHiMid, biasHigh, hqRenderMode
                )
            }
        } catch (_: Throwable) {}
    }

    LaunchedEffect(stateKey, AppState.isAudioPlaying, bypassed) {
        pushToNative()
        val scratch = FloatArray(66)
        val smoothedCurve = FloatArray(64)
        var sEnergyDelta = telemetryState.value.energyDeltaDb
        var sTransient = telemetryState.value.transientActivity
        val shouldPoll = AppState.isAudioPlaying && !bypassed

        while (isActive) {
            var targetDelta = 0f
            var targetTrans = 0f
            if (shouldPoll && DspNative.isNativeLoaded) {
                try {
                    DspNative.withInstance(28, slotId) {
                        DspNative.getBloomMaxProTelemetry(scratch)
                    }
                    for (i in 0 until 64) {
                        val v = scratch[i].coerceIn(-12f, 12f)
                        smoothedCurve[i] += (v - smoothedCurve[i]) * 0.38f
                    }
                    targetDelta = scratch[64].coerceIn(-12f, 12f)
                    targetTrans = scratch[65].coerceIn(0f, 1f)
                } catch (_: Throwable) {}
            } else {
                for (i in 0 until 64) smoothedCurve[i] *= 0.80f
            }

            sEnergyDelta += (targetDelta - sEnergyDelta) * 0.30f
            sTransient = if (targetTrans > sTransient) {
                sTransient + (targetTrans - sTransient) * 0.48f
            } else {
                sTransient * 0.86f
            }

            telemetryState.value = BloomTelemetryUiState(
                gainCurveDb = smoothedCurve.copyOf(),
                energyDeltaDb = if (abs(sEnergyDelta) < 0.01f && !shouldPoll) 0f else sEnergyDelta,
                transientActivity = if (sTransient < 0.004f && !shouldPoll) 0f else sTransient
            )

            if (!shouldPoll && sTransient <= 0.004f && abs(sEnergyDelta) < 0.01f) {
                telemetryState.value = BloomTelemetryUiState()
                break
            }
            delay(24)
        }
    }

    val scrollState = rememberScrollState()
    val bgBrush = remember { Brush.verticalGradient(listOf(BloomPalette.BgTop, BloomPalette.BgMid, BloomPalette.BgBot)) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val knobSize = ((maxWidth - 60.dp) / 3f).coerceIn(76.dp, 108.dp)

        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. HEADER + HQ TOGGLE + RESET / BYPASS
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = BloomPalette.CardSurface,
                border = BorderStroke(1.dp, BloomPalette.Border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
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
                                .background(BloomPalette.RosePrimary.copy(alpha = 0.18f))
                                .border(1.dp, BloomPalette.RosePrimary.copy(alpha = 0.6f), RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = stringResource(R.string.bloom_max_pro_title),
                                tint = BloomPalette.RosePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.bloom_max_pro_title),
                                color = BloomPalette.TextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.bloom_max_pro_subtitle),
                                color = BloomPalette.MagentaGlow,
                                fontSize = 8.5.sp,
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
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (hqRenderMode) BloomPalette.RosePrimary.copy(alpha = 0.24f) else BloomPalette.InsetSurface,
                            border = BorderStroke(1.dp, if (hqRenderMode) BloomPalette.RosePrimary else BloomPalette.Border),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    hqRenderMode = !hqRenderMode
                                    pushToNative()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                .testTag("bloom_hq_toggle")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.bloom_hq_label),
                                    color = if (hqRenderMode) BloomPalette.MagentaGlow else BloomPalette.TextMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                amount = 0.55f
                                squash = 0.40f
                                tilt = 0.00f
                                transientFocus = 0.35f
                                targetBlend = 0.55f
                                biasLow = 0.00f
                                biasLoMid = 0.00f
                                biasHiMid = 0.00f
                                biasHigh = 0.00f
                                hqRenderMode = false
                                bypassed = false
                                pushToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bloom_reset_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Resetar Bloom Max Pro",
                                tint = BloomPalette.TextMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                bypassed = !bypassed
                                pushToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (!bypassed) BloomPalette.RosePrimary.copy(alpha = 0.18f) else BloomPalette.InsetSurface)
                                .border(1.dp, if (!bypassed) BloomPalette.RosePrimary.copy(alpha = 0.7f) else BloomPalette.Border, RoundedCornerShape(10.dp))
                                .testTag("bloom_bypass_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = if (bypassed) "Ativar Bloom Max Pro" else "Desativar Bloom Max Pro",
                                tint = if (!bypassed) BloomPalette.RosePrimary else Color(0xFF5D4C6D),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. PINK SPECTRAL CONTOUR VISUALIZER & COMPENSATION HUD
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = BloomPalette.CardSurface,
                border = BorderStroke(1.dp, BloomPalette.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val t = telemetryState.value
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hqRenderMode) "STFT 2048 · 75% WOLA" else "STFT 1024 · 50% WOLA",
                            color = BloomPalette.TextMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = String.format("COMP %+.1f dB · ATK %d%%", t.energyDeltaDb, (t.transientActivity * 100f).roundToInt()),
                            color = if (bypassed) BloomPalette.TextMuted else BloomPalette.MagentaGlow,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.testTag("bloom_telemetry_readout")
                        )
                    }

                    BloomSpectralVisualizer(
                        telemetryState = telemetryState,
                        bypassed = bypassed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("50 Hz", "200 Hz", "1 kHz", "5 kHz", "15 kHz").forEach { freq ->
                            Text(
                                text = freq,
                                color = BloomPalette.TextMuted,
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // 3. MAIN CONTOUR KNOBS (AMOUNT, SQUASH, TILT) + TRANSIENT & TARGET BLEND
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = BloomPalette.CardSurface,
                border = BorderStroke(1.dp, BloomPalette.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top
                    ) {
                        BloomKnob(
                            label = stringResource(R.string.bloom_amount_label),
                            value = amount,
                            minVal = 0f,
                            maxVal = 1f,
                            defaultVal = 0.55f,
                            bipolar = false,
                            knobSize = knobSize,
                            accentPrimary = BloomPalette.RosePrimary,
                            accentSecondary = BloomPalette.CoolMint,
                            valueText = "${(amount * 100f).roundToInt()}%",
                            activityProvider = { telemetryState.value.transientActivity },
                            testTag = "bloom_knob_amount",
                            onValueChange = { amount = it.coerceIn(0f, 1f); pushToNative() }
                        )
                        BloomKnob(
                            label = stringResource(R.string.bloom_squash_label),
                            value = squash,
                            minVal = 0f,
                            maxVal = 1f,
                            defaultVal = 0.40f,
                            bipolar = false,
                            knobSize = knobSize,
                            accentPrimary = BloomPalette.MagentaGlow,
                            accentSecondary = BloomPalette.CoolMint,
                            valueText = "${(squash * 100f).roundToInt()}%",
                            activityProvider = { (abs(telemetryState.value.energyDeltaDb) / 6f).coerceIn(0f, 1f) },
                            testTag = "bloom_knob_squash",
                            onValueChange = { squash = it.coerceIn(0f, 1f); pushToNative() }
                        )
                        BloomKnob(
                            label = stringResource(R.string.bloom_tilt_label),
                            value = tilt,
                            minVal = -1f,
                            maxVal = 1f,
                            defaultVal = 0.00f,
                            bipolar = true,
                            knobSize = knobSize,
                            accentPrimary = BloomPalette.WarmAmber,
                            accentSecondary = BloomPalette.CoolMint,
                            valueText = String.format("%+.0f%%", tilt * 100f),
                            activityProvider = { abs(tilt) * 0.6f },
                            testTag = "bloom_knob_tilt",
                            onValueChange = { tilt = it.coerceIn(-1f, 1f); pushToNative() }
                        )
                    }

                    BloomHorizontalSlider(
                        label = stringResource(R.string.bloom_transient_label),
                        value = transientFocus,
                        minVal = 0f,
                        maxVal = 1f,
                        defaultVal = 0.35f,
                        bipolar = false,
                        accentColor = BloomPalette.RosePrimary,
                        valueText = "${(transientFocus * 100f).roundToInt()}%",
                        testTag = "bloom_slider_transient",
                        onValueChange = { transientFocus = it.coerceIn(0f, 1f); pushToNative() }
                    )

                    BloomHorizontalSlider(
                        label = stringResource(R.string.bloom_target_label),
                        value = targetBlend,
                        minVal = 0f,
                        maxVal = 1f,
                        defaultVal = 0.55f,
                        bipolar = false,
                        accentColor = BloomPalette.MagentaGlow,
                        valueText = "${(targetBlend * 100f).roundToInt()}%",
                        testTag = "bloom_slider_target_blend",
                        onValueChange = { targetBlend = it.coerceIn(0f, 1f); pushToNative() }
                    )
                }
            }

            // 4. FOUR-REGION BIAS (LOW, LO-MID, HI-MID, HIGH)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = BloomPalette.CardSurface,
                border = BorderStroke(1.dp, BloomPalette.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.bloom_bias_section),
                        color = BloomPalette.TextMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    BloomHorizontalSlider(
                        label = stringResource(R.string.bloom_bias_low),
                        value = biasLow,
                        minVal = -1f,
                        maxVal = 1f,
                        defaultVal = 0f,
                        bipolar = true,
                        accentColor = BloomPalette.RosePrimary,
                        valueText = String.format("%+.2f", biasLow),
                        testTag = "bloom_bias_low",
                        onValueChange = { biasLow = it.coerceIn(-1f, 1f); pushToNative() }
                    )
                    BloomHorizontalSlider(
                        label = stringResource(R.string.bloom_bias_lomid),
                        value = biasLoMid,
                        minVal = -1f,
                        maxVal = 1f,
                        defaultVal = 0f,
                        bipolar = true,
                        accentColor = BloomPalette.MagentaGlow,
                        valueText = String.format("%+.2f", biasLoMid),
                        testTag = "bloom_bias_lomid",
                        onValueChange = { biasLoMid = it.coerceIn(-1f, 1f); pushToNative() }
                    )
                    BloomHorizontalSlider(
                        label = stringResource(R.string.bloom_bias_himid),
                        value = biasHiMid,
                        minVal = -1f,
                        maxVal = 1f,
                        defaultVal = 0f,
                        bipolar = true,
                        accentColor = BloomPalette.WarmAmber,
                        valueText = String.format("%+.2f", biasHiMid),
                        testTag = "bloom_bias_himid",
                        onValueChange = { biasHiMid = it.coerceIn(-1f, 1f); pushToNative() }
                    )
                    BloomHorizontalSlider(
                        label = stringResource(R.string.bloom_bias_high),
                        value = biasHigh,
                        minVal = -1f,
                        maxVal = 1f,
                        defaultVal = 0f,
                        bipolar = true,
                        accentColor = BloomPalette.CoolMint,
                        valueText = String.format("%+.2f", biasHigh),
                        testTag = "bloom_bias_high",
                        onValueChange = { biasHigh = it.coerceIn(-1f, 1f); pushToNative() }
                    )
                }
            }
        }
    }
}

@Composable
private fun BloomSpectralVisualizer(
    telemetryState: State<BloomTelemetryUiState>,
    bypassed: Boolean,
    modifier: Modifier = Modifier
) {
    val linePath = remember { Path() }
    val fillPath = remember { Path() }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BloomPalette.InsetSurface)
            .border(1.dp, BloomPalette.Border, RoundedCornerShape(10.dp))
            .semantics { contentDescription = "Curva de contorno espectral adaptativo Bloom Max Pro" }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas

        val midY = h * 0.5f
        val strokePx = 1.dp.toPx()

        for (frac in floatArrayOf(0.25f, 0.5f, 0.75f)) {
            drawLine(
                color = if (frac == 0.5f) Color(0xFF42295A) else Color(0xFF21142D),
                start = Offset(0f, h * frac),
                end = Offset(w, h * frac),
                strokeWidth = strokePx
            )
        }
        for (i in 1..4) {
            val gx = w * (i / 5f)
            drawLine(color = Color(0xFF21142D), start = Offset(gx, 0f), end = Offset(gx, h), strokeWidth = strokePx)
        }

        val t = telemetryState.value
        val curve = t.gainCurveDb
        val trans = if (bypassed) 0f else t.transientActivity.coerceIn(0f, 1f)
        val n = curve.size.coerceAtLeast(2)

        linePath.reset()
        fillPath.reset()

        for (i in 0 until n) {
            val x = (i.toFloat() / (n - 1).toFloat()) * w
            val db = if (bypassed) 0f else curve[i].coerceIn(-12f, 12f)
            val y = (midY - (db / 12f) * (h * 0.44f)).coerceIn(4.dp.toPx(), h - 4.dp.toPx())
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, midY)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, midY)
        fillPath.close()

        val activeColor = if (bypassed) Color(0xFF645577) else BloomPalette.RosePrimary
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(
                    activeColor.copy(alpha = 0.28f + trans * 0.26f),
                    activeColor.copy(alpha = 0.04f),
                    BloomPalette.CoolMint.copy(alpha = 0.14f)
                )
            )
        )
        if (!bypassed) {
            drawPath(
                path = linePath,
                color = BloomPalette.MagentaGlow.copy(alpha = 0.28f + trans * 0.45f),
                style = Stroke(width = (5.5f + trans * 4f).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        drawPath(
            path = linePath,
            color = if (bypassed) Color(0xFF7D6B91) else BloomPalette.MagentaGlow,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun BloomKnob(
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
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            color = BloomPalette.TextMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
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
                            maxTravel = maxOf(maxTravel, hypot(change.position.x - downPos.x, change.position.y - downPos.y))
                            val dy = change.position.y - lastY
                            lastY = change.position.y
                            change.consume()
                            if (abs(dy) > 0.05f) {
                                current = (current + (-dy / 200f) * (maxVal - minVal)).coerceIn(minVal, maxVal)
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
                val haloR = minDim * (0.45f + activity * 0.05f)
                val arcR = minDim * 0.42f
                val bodyR = minDim * 0.33f

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accentPrimary.copy(alpha = 0.06f + activity * 0.24f), Color.Transparent),
                        center = center,
                        radius = haloR
                    ),
                    radius = haloR,
                    center = center
                )

                val segments = 24
                val normIdx = (norm * (segments - 1)).roundToInt()
                val midIdx = (segments - 1) / 2
                for (i in 0 until segments) {
                    val rad = Math.toRadians((135f + (i.toFloat() / (segments - 1)) * 270f).toDouble())
                    val c = cos(rad).toFloat()
                    val s = sin(rad).toFloat()
                    val lit = if (bipolar) (if (normIdx >= midIdx) i in midIdx..normIdx else i in normIdx..midIdx) else (i <= normIdx)
                    val segColor = when {
                        !lit -> BloomPalette.TickOff
                        bipolar && i < midIdx -> accentSecondary
                        else -> accentPrimary
                    }
                    val inner = arcR - 3.5.dp.toPx()
                    val outer = arcR + (if (lit) 2.5.dp.toPx() else 1.dp.toPx())
                    drawLine(
                        color = segColor,
                        start = Offset(center.x + c * inner, center.y + s * inner),
                        end = Offset(center.x + c * outer, center.y + s * outer),
                        strokeWidth = if (lit) 2.3.dp.toPx() else 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF2B1C3A), Color(0xFF150E1E), Color(0xFF0A0610)),
                        center = Offset(center.x - bodyR * 0.22f, center.y - bodyR * 0.22f),
                        radius = bodyR * 1.4f
                    ),
                    radius = bodyR,
                    center = center
                )
                drawCircle(
                    color = accentPrimary.copy(alpha = 0.28f + activity * 0.35f),
                    radius = bodyR,
                    center = center,
                    style = Stroke(width = 1.3.dp.toPx())
                )

                val ptrRad = Math.toRadians((135f + norm * 270f).toDouble())
                val pc = cos(ptrRad).toFloat()
                val ps = sin(ptrRad).toFloat()
                drawLine(
                    color = if (bipolar && norm < 0.49f) accentSecondary else accentPrimary,
                    start = Offset(center.x + pc * (bodyR * 0.30f), center.y + ps * (bodyR * 0.30f)),
                    end = Offset(center.x + pc * (bodyR * 0.86f), center.y + ps * (bodyR * 0.86f)),
                    strokeWidth = 2.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(BloomPalette.InsetSurface)
                .border(1.dp, BloomPalette.Border, RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = valueText,
                color = if (bipolar && norm < 0.48f) accentSecondary else accentPrimary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun BloomHorizontalSlider(
    label: String,
    value: Float,
    minVal: Float,
    maxVal: Float,
    defaultVal: Float,
    bipolar: Boolean,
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
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(66.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
                        var currentNorm = (downPos.x / widthPx).coerceIn(0f, 1f)
                        var lastStep = (currentNorm * 25f).roundToInt()
                        latestOnChange(minVal + currentNorm * (maxVal - minVal))

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            maxTravel = maxOf(maxTravel, hypot(change.position.x - downPos.x, change.position.y - downPos.y))
                            change.consume()
                            currentNorm = (change.position.x / widthPx).coerceIn(0f, 1f)
                            val step = (currentNorm * 25f).roundToInt()
                            if (step != lastStep) {
                                lastStep = step
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestOnChange(minVal + currentNorm * (maxVal - minVal))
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
                val fillX = padX + usableW * norm

                drawRoundRect(
                    color = BloomPalette.TickOff,
                    topLeft = Offset(padX, cy - trackH * 0.5f),
                    size = Size(usableW, trackH),
                    cornerRadius = CornerRadius(trackH * 0.5f)
                )
                if (bipolar) {
                    val midX = padX + usableW * 0.5f
                    val startX = minOf(midX, fillX)
                    val segW = abs(fillX - midX)
                    drawRoundRect(
                        color = if (norm < 0.5f) BloomPalette.CoolMint else accentColor,
                        topLeft = Offset(startX, cy - trackH * 0.5f),
                        size = Size(segW, trackH),
                        cornerRadius = CornerRadius(trackH * 0.5f)
                    )
                } else {
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(padX, cy - trackH * 0.5f),
                        size = Size(usableW * norm, trackH),
                        cornerRadius = CornerRadius(trackH * 0.5f)
                    )
                }
                drawCircle(color = BloomPalette.TextPrimary, radius = 8.dp.toPx(), center = Offset(fillX, cy))
                drawCircle(
                    color = if (bipolar && norm < 0.49f) BloomPalette.CoolMint else accentColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(fillX, cy)
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(50.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(BloomPalette.InsetSurface)
                .border(1.dp, BloomPalette.Border, RoundedCornerShape(6.dp))
                .padding(horizontal = 5.dp, vertical = 3.dp)
        ) {
            Text(
                text = valueText,
                color = BloomPalette.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
