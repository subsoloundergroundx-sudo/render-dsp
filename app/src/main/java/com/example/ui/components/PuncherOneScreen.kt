package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.renderdsp.puncher.PuncherCurve
import com.example.renderdsp.puncher.PuncherFilterMode
import com.example.renderdsp.puncher.PuncherOneUiState
import com.example.renderdsp.puncher.PuncherOneViewModel
import com.example.renderdsp.puncher.PuncherTransientActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private object PuncherBrutalistPalette {
    val ChassisBg = Color(0xFF0A0B0E)
    val PanelSurface = Color(0xFF12141A)
    val PanelInset = Color(0xFF0D0F14)
    val BezelBorder = Color(0xFF2B3040)
    val TickInactive = Color(0xFF242936)
    val AmberNeon = Color(0xFFFF9E1B)
    val CyanNeon = Color(0xFF00E5FF)
    val ClipperOrange = Color(0xFFFF6D00)
    val ClipLedRed = Color(0xFFFF3D00)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextMuted = Color(0xFF7D8599)
}

/**
 * Integração direta com o DspChain / Multi-Instance Slot (Module ID: 25) do RenderDSP Pro.
 */
@Composable
fun PuncherOneControls(
    module: DspModuleState? = null,
    occurrenceIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val slotId = module?.slotId ?: occurrenceIndex
    val isPrimary = slotId == 0
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)

    var punch by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("punch") ?: AppState.puncherPunch).coerceIn(0f, 2f))
    }
    var bias by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("bias") ?: AppState.puncherBias).coerceIn(-1f, 1f))
    }
    var curveIndex by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("curveIndex")?.roundToInt() ?: AppState.puncherCurve).coerceIn(0, 3))
    }
    var isClipperOn by remember(stateKey) {
        mutableStateOf((module?.params?.get("clipperEnabled") ?: (if (AppState.puncherClipper) 1f else 0f)) >= 0.5f)
    }
    var filterMode by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("filterMode")?.roundToInt() ?: AppState.puncherFilterMode).coerceIn(0, 2))
    }
    var filterIsolate by remember(stateKey) {
        mutableStateOf((module?.params?.get("filterIsolate") ?: (if (AppState.puncherFilterIsolate) 1f else 0f)) >= 0.5f)
    }
    var bypassed by remember(stateKey, module?.bypassed) {
        mutableStateOf(module?.bypassed ?: AppState.puncherBypass)
    }

    val telemetryState = remember(stateKey) { mutableStateOf(PuncherTransientActivity()) }

    fun pushToNative() {
        if (module != null) {
            module.params["punch"] = punch
            module.params["bias"] = bias
            module.params["curveIndex"] = curveIndex.toFloat()
            module.params["clipperEnabled"] = if (isClipperOn) 1f else 0f
            module.params["filterMode"] = filterMode.toFloat()
            module.params["filterIsolate"] = if (filterIsolate) 1f else 0f
            module.bypassed = bypassed
        }
        if (isPrimary) {
            AppState.puncherPunch = punch
            AppState.puncherBias = bias
            AppState.puncherCurve = curveIndex
            AppState.puncherClipper = isClipperOn
            AppState.puncherFilterMode = filterMode
            AppState.puncherFilterIsolate = filterIsolate
            AppState.puncherBypass = bypassed
        }
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(25, slotId) {
                DspNative.setPuncherOneBypass(bypassed)
                DspNative.setPuncherOneParams(punch, bias, curveIndex, isClipperOn)
                DspNative.setPuncherOneFilter(filterMode, filterIsolate)
            }
        } catch (_: Throwable) {}
    }

    LaunchedEffect(stateKey, AppState.isAudioPlaying, bypassed) {
        pushToNative()
        val scratch = FloatArray(3)
        val initial = telemetryState.value
        var smoothLow = initial.lowEnergy
        var smoothHigh = initial.highEnergy
        var smoothGr = initial.clipperGr
        val shouldPoll = AppState.isAudioPlaying && !bypassed

        while (isActive) {
            var targetLow = 0f
            var targetHigh = 0f
            var targetGr = 0f
            if (shouldPoll && DspNative.isNativeLoaded) {
                try {
                    DspNative.withInstance(25, slotId) {
                        DspNative.getPuncherOneTelemetry(scratch)
                    }
                    targetLow = scratch[0].coerceIn(0f, 1f)
                    targetHigh = scratch[1].coerceIn(0f, 1f)
                    targetGr = scratch[2].coerceIn(0f, 1f)
                } catch (_: Throwable) {}
            }

            smoothLow = smoothEnvelopeFrame(smoothLow, targetLow, 0.45f, 0.85f)
            smoothHigh = smoothEnvelopeFrame(smoothHigh, targetHigh, 0.45f, 0.85f)
            smoothGr = smoothEnvelopeFrame(smoothGr, targetGr, 0.55f, 0.83f)

            val prev = telemetryState.value
            if (abs(prev.lowEnergy - smoothLow) > 1e-4f ||
                abs(prev.highEnergy - smoothHigh) > 1e-4f ||
                abs(prev.clipperGr - smoothGr) > 1e-4f
            ) {
                telemetryState.value = PuncherTransientActivity(
                    lowEnergy = smoothLow,
                    highEnergy = smoothHigh,
                    clipperGr = smoothGr
                )
            }

            if (!shouldPoll && smoothLow <= 1e-4f && smoothHigh <= 1e-4f && smoothGr <= 1e-4f) {
                if (prev.lowEnergy != 0f || prev.highEnergy != 0f || prev.clipperGr != 0f) {
                    telemetryState.value = PuncherTransientActivity()
                }
                break
            }
            delay(24)
        }
    }

    PuncherOneContent(
        uiState = PuncherOneUiState(
            punch = punch,
            bias = bias,
            curveIndex = curveIndex,
            isClipperOn = isClipperOn,
            filterMode = filterMode,
            filterIsolate = filterIsolate
        ),
        transientState = telemetryState,
        slotId = slotId,
        bypassed = bypassed,
        showBypassControls = true,
        onPunchChange = {
            punch = it.coerceIn(0f, 2f)
            pushToNative()
        },
        onBiasChange = {
            bias = it.coerceIn(-1f, 1f)
            pushToNative()
        },
        onCurveChange = {
            curveIndex = it.coerceIn(0, 3)
            pushToNative()
        },
        onClipperChange = {
            isClipperOn = it
            pushToNative()
        },
        onFilterModeChange = {
            filterMode = it.coerceIn(0, 2)
            pushToNative()
        },
        onFilterIsolateChange = {
            filterIsolate = it
            pushToNative()
        },
        onBypassToggle = {
            bypassed = !bypassed
            pushToNative()
        },
        onReset = {
            punch = 0.5f
            bias = 0.0f
            curveIndex = PuncherCurve.S_CURVE.index
            isClipperOn = true
            filterMode = PuncherFilterMode.FULL.index
            filterIsolate = true
            pushToNative()
        },
        modifier = modifier
    )
}

/**
 * Tela standalone compatível com PuncherOneViewModel (Material 3 Dark Brutalista).
 */
@Composable
fun PuncherOneScreen(
    viewModel: PuncherOneViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val transientState = viewModel.transientActivity.collectAsStateWithLifecycle()

    DisposableEffect(viewModel) {
        viewModel.startTelemetry()
        onDispose { viewModel.stopTelemetry() }
    }

    PuncherOneContent(
        uiState = uiState,
        transientState = transientState,
        slotId = 0,
        bypassed = false,
        showBypassControls = false,
        onPunchChange = viewModel::setPunch,
        onBiasChange = viewModel::setBias,
        onCurveChange = viewModel::setCurve,
        onClipperChange = viewModel::setClipper,
        onFilterModeChange = viewModel::setFilterMode,
        onFilterIsolateChange = viewModel::setFilterIsolate,
        onBypassToggle = {},
        onReset = {
            viewModel.setPunch(0.5f)
            viewModel.setBias(0.0f)
            viewModel.setCurve(PuncherCurve.S_CURVE.index)
            viewModel.setClipper(true)
            viewModel.setFilterMode(PuncherFilterMode.FULL.index)
            viewModel.setFilterIsolate(true)
        },
        modifier = modifier
    )
}

@Composable
private fun PuncherOneContent(
    uiState: PuncherOneUiState,
    transientState: State<PuncherTransientActivity>,
    slotId: Int,
    bypassed: Boolean,
    showBypassControls: Boolean,
    onPunchChange: (Float) -> Unit,
    onBiasChange: (Float) -> Unit,
    onCurveChange: (Int) -> Unit,
    onClipperChange: (Boolean) -> Unit,
    onFilterModeChange: (Int) -> Unit,
    onFilterIsolateChange: (Boolean) -> Unit,
    onBypassToggle: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0D0F14),
                        PuncherBrutalistPalette.ChassisBg,
                        Color(0xFF07080B)
                    )
                )
            )
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val availableWidth = maxWidth
        val isCompactVertical = availableWidth < 330.dp

        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. HEADER INDUSTRIAL
            Surface(
                color = PuncherBrutalistPalette.PanelSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, PuncherBrutalistPalette.BezelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "PUNCHER ONE",
                                color = PuncherBrutalistPalette.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.4.sp
                            )
                            if (slotId > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "#$slotId",
                                    color = PuncherBrutalistPalette.AmberNeon,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        Text(
                            text = "ZERO-LATENCY 4-BAND TRANSIENT SHAPER",
                            color = PuncherBrutalistPalette.TextMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.9.sp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Telemetria rápida Low / High
                        Canvas(
                            modifier = Modifier
                                .width(56.dp)
                                .height(24.dp)
                                .semantics { contentDescription = "Atividade de transientes Low e High" }
                        ) {
                            val low = transientState.value.lowEnergy.coerceIn(0f, 1f)
                            val high = transientState.value.highEnergy.coerceIn(0f, 1f)
                            val barH = 6.dp.toPx()
                            val gap = 5.dp.toPx()

                            drawRoundRect(
                                color = PuncherBrutalistPalette.PanelInset,
                                topLeft = Offset(0f, 2.dp.toPx()),
                                size = Size(size.width, barH),
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )
                            drawRoundRect(
                                color = PuncherBrutalistPalette.AmberNeon,
                                topLeft = Offset(0f, 2.dp.toPx()),
                                size = Size(size.width * low, barH),
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )

                            val secondY = 2.dp.toPx() + barH + gap
                            drawRoundRect(
                                color = PuncherBrutalistPalette.PanelInset,
                                topLeft = Offset(0f, secondY),
                                size = Size(size.width, barH),
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )
                            drawRoundRect(
                                color = PuncherBrutalistPalette.CyanNeon,
                                topLeft = Offset(0f, secondY),
                                size = Size(size.width * high, barH),
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )
                        }

                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onReset()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PuncherBrutalistPalette.PanelInset)
                                .border(1.dp, PuncherBrutalistPalette.BezelBorder, RoundedCornerShape(10.dp))
                                .testTag("puncher_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Resetar Puncher One",
                                tint = PuncherBrutalistPalette.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (showBypassControls) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onBypassToggle()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (bypassed) Color(0xFF3F1D24) else PuncherBrutalistPalette.AmberNeon.copy(alpha = 0.16f)
                                    )
                                    .border(
                                        1.dp,
                                        if (bypassed) Color(0xFFFF5252) else PuncherBrutalistPalette.AmberNeon,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .testTag("puncher_bypass_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PowerSettingsNew,
                                    contentDescription = if (bypassed) "Ativar Puncher One" else "Bypass Puncher One",
                                    tint = if (bypassed) Color(0xFFFF5252) else PuncherBrutalistPalette.AmberNeon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. PAINEL PRINCIPAL: KNOBS DESTRAVADOS + ORBITAIS + DISPLAY CENTRAL DE CURVAS
            Surface(
                color = PuncherBrutalistPalette.PanelSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, PuncherBrutalistPalette.BezelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isCompactVertical) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BrutalistOrbitalKnob(
                            label = "PUNCH",
                            value = uiState.punch,
                            minValue = 0f,
                            maxValue = 2f,
                            defaultValue = 0.5f,
                            bipolar = false,
                            accentColor = PuncherBrutalistPalette.AmberNeon,
                            valueText = "${(uiState.punch * 100f).roundToInt()}%",
                            knobSize = 132.dp,
                            orbitSide = OrbitSide.LEFT,
                            activityProvider = { transientState.value.lowEnergy },
                            testTag = "puncher_knob_punch",
                            onValueChange = onPunchChange
                        )
                        CurveMorphDisplay(
                            curveIndex = uiState.curveIndex,
                            boxSize = 92.dp,
                            onCycleCurve = { onCurveChange((uiState.curveIndex + 1) % 4) }
                        )
                        BrutalistOrbitalKnob(
                            label = "BIAS",
                            value = uiState.bias,
                            minValue = -1f,
                            maxValue = 1f,
                            defaultValue = 0f,
                            bipolar = true,
                            accentColor = PuncherBrutalistPalette.CyanNeon,
                            valueText = formatBiasLabel(uiState.bias),
                            knobSize = 132.dp,
                            orbitSide = OrbitSide.RIGHT,
                            activityProvider = { transientState.value.highEnergy },
                            testTag = "puncher_knob_bias",
                            onValueChange = onBiasChange
                        )
                    }
                } else {
                    val knobSize = ((availableWidth - 134.dp) * 0.48f).coerceIn(112.dp, 166.dp)
                    val curveBoxSize = (availableWidth * 0.22f).coerceIn(76.dp, 114.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrutalistOrbitalKnob(
                            label = "PUNCH",
                            value = uiState.punch,
                            minValue = 0f,
                            maxValue = 2f,
                            defaultValue = 0.5f,
                            bipolar = false,
                            accentColor = PuncherBrutalistPalette.AmberNeon,
                            valueText = "${(uiState.punch * 100f).roundToInt()}%",
                            knobSize = knobSize,
                            orbitSide = OrbitSide.LEFT,
                            activityProvider = { transientState.value.lowEnergy },
                            testTag = "puncher_knob_punch",
                            onValueChange = onPunchChange
                        )

                        CurveMorphDisplay(
                            curveIndex = uiState.curveIndex,
                            boxSize = curveBoxSize,
                            onCycleCurve = { onCurveChange((uiState.curveIndex + 1) % 4) }
                        )

                        BrutalistOrbitalKnob(
                            label = "BIAS",
                            value = uiState.bias,
                            minValue = -1f,
                            maxValue = 1f,
                            defaultValue = 0f,
                            bipolar = true,
                            accentColor = PuncherBrutalistPalette.CyanNeon,
                            valueText = formatBiasLabel(uiState.bias),
                            knobSize = knobSize,
                            orbitSide = OrbitSide.RIGHT,
                            activityProvider = { transientState.value.highEnergy },
                            testTag = "puncher_knob_bias",
                            onValueChange = onBiasChange
                        )
                    }
                }
            }

            // 3. FILTRO MULTIBANDA LR4 (FULL / ONLY KICK / ONLY SNARE)
            MultibandFilterPanel(
                filterMode = uiState.filterMode,
                filterIsolate = uiState.filterIsolate,
                transientState = transientState,
                onFilterModeChange = onFilterModeChange,
                onFilterIsolateChange = onFilterIsolateChange,
                modifier = Modifier.fillMaxWidth()
            )

            // 4. BOTÃO CLIPPER INDUSTRIAL COM LED DE REDUÇÃO DE GANHO REAL
            IndustrialClipperSwitch(
                enabled = uiState.isClipperOn,
                clipperGrProvider = { transientState.value.clipperGr },
                onToggle = { onClipperChange(!uiState.isClipperOn) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private enum class OrbitSide {
    LEFT,
    RIGHT
}

private fun smoothEnvelopeFrame(
    prev: Float,
    target: Float,
    attackAlpha: Float,
    releaseDecay: Float
): Float {
    val next = if (target >= prev) {
        prev + (target - prev) * attackAlpha
    } else {
        val decayed = prev * releaseDecay
        if (target > decayed) target else decayed
    }
    return if (next < 0.002f && target < 0.002f) 0f else next.coerceIn(0f, 1f)
}

private fun formatBiasLabel(bias: Float): String {
    val pct = (bias * 100f).roundToInt()
    return when {
        pct < -3 -> "SUB ${abs(pct)}%"
        pct > 3 -> "AIR +$pct%"
        else -> "CENTER"
    }
}

@Composable
private fun BrutalistOrbitalKnob(
    label: String,
    value: Float,
    minValue: Float,
    maxValue: Float,
    defaultValue: Float,
    bipolar: Boolean,
    accentColor: Color,
    valueText: String,
    knobSize: Dp,
    orbitSide: OrbitSide,
    activityProvider: () -> Float,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val norm = ((value - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = PuncherBrutalistPalette.TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.8.sp
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(knobSize)
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag(testTag)
                .semantics { contentDescription = "$label $valueText" }
                // Intercepta na fase Initial para impedir que VerticalScroll/Pager roubem o arrasto do knob
                .pointerInput(minValue, maxValue, defaultValue) {
                    var lastTapUptimeMs = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        val downPos = down.position
                        var lastY = downPos.y
                        var maxTravel = 0f
                        var current = latestValue
                        var lastStep = (((current - minValue) / (maxValue - minValue)) * 28f).roundToInt()

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }

                            val travel = hypot(
                                change.position.x - downPos.x,
                                change.position.y - downPos.y
                            )
                            if (travel > maxTravel) maxTravel = travel

                            val dy = change.position.y - lastY
                            lastY = change.position.y
                            change.consume()

                            if (abs(dy) > 0.05f) {
                                val deltaNorm = -dy / 220f
                                current = (current + deltaNorm * (maxValue - minValue))
                                    .coerceIn(minValue, maxValue)
                                val step = (((current - minValue) / (maxValue - minValue)) * 28f).roundToInt()
                                if (step != lastStep) {
                                    lastStep = step
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                latestOnChange(current)
                            }
                        }

                        // Double-tap para reset suave sem conflitar com o arrasto
                        if (maxTravel < viewConfig.touchSlop) {
                            val now = android.os.SystemClock.uptimeMillis()
                            if (now - lastTapUptimeMs <= viewConfig.doubleTapTimeoutMillis) {
                                lastTapUptimeMs = 0L
                                latestOnChange(defaultValue)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else {
                                lastTapUptimeMs = now
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val minDim = size.minDimension
                val segmentOuterR = minDim * 0.44f
                val segmentInnerR = minDim * 0.36f
                val bodyR = minDim * 0.31f

                val segmentCount = 29
                val startDeg = 135f
                val totalSweepDeg = 270f
                val normRounded = (norm * (segmentCount - 1)).roundToInt()
                val centerIndex = (segmentCount - 1) / 2

                for (i in 0 until segmentCount) {
                    val frac = i.toFloat() / (segmentCount - 1).toFloat()
                    val angleRad = Math.toRadians((startDeg + frac * totalSweepDeg).toDouble())
                    val cosA = cos(angleRad).toFloat()
                    val sinA = sin(angleRad).toFloat()

                    val isLit = if (bipolar) {
                        if (normRounded >= centerIndex) i in centerIndex..normRounded else i in normRounded..centerIndex
                    } else {
                        i <= normRounded
                    }

                    val segColor = when {
                        !isLit -> PuncherBrutalistPalette.TickInactive
                        bipolar && i < centerIndex -> PuncherBrutalistPalette.AmberNeon
                        else -> accentColor
                    }

                    drawLine(
                        color = segColor,
                        start = Offset(center.x + cosA * segmentInnerR, center.y + sinA * segmentInnerR),
                        end = Offset(center.x + cosA * segmentOuterR, center.y + sinA * segmentOuterR),
                        strokeWidth = if (isLit) 3.dp.toPx() else 2.dp.toPx(),
                        cap = StrokeCap.Butt
                    )
                }

                // Corpo do knob metálico brutalista
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF282D3B), Color(0xFF14171F), Color(0xFF0C0E13)),
                        center = Offset(center.x - bodyR * 0.25f, center.y - bodyR * 0.25f),
                        radius = bodyR * 1.4f
                    ),
                    radius = bodyR,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF363D4F),
                    radius = bodyR,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Indicador tátil de posição
                val pointerAngleRad = Math.toRadians((startDeg + norm * totalSweepDeg).toDouble())
                val pCos = cos(pointerAngleRad).toFloat()
                val pSin = sin(pointerAngleRad).toFloat()
                val pointerColor = if (bipolar && norm < 0.49f) PuncherBrutalistPalette.AmberNeon else accentColor

                drawLine(
                    color = pointerColor,
                    start = Offset(center.x + pCos * (bodyR * 0.30f), center.y + pSin * (bodyR * 0.30f)),
                    end = Offset(center.x + pCos * (bodyR * 0.88f), center.y + pSin * (bodyR * 0.88f)),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Esfera orbital animada a 60fps
                val activity = activityProvider().coerceIn(0f, 1f)
                val orbitRadius = minDim * 0.475f
                val baseOrbitDeg = if (orbitSide == OrbitSide.LEFT) 180.0 else 0.0
                val orbitSwingDeg = if (orbitSide == OrbitSide.LEFT) {
                    baseOrbitDeg - activity * 42.0
                } else {
                    baseOrbitDeg + activity * 42.0
                }
                val orbitRad = Math.toRadians(orbitSwingDeg)
                val orbCenter = Offset(
                    x = center.x + cos(orbitRad).toFloat() * orbitRadius,
                    y = center.y + sin(orbitRad).toFloat() * orbitRadius
                )
                val sphereR = 3.0.dp.toPx() + activity * 4.5.dp.toPx()
                val glowR = sphereR * (1.8f + activity * 1.6f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.28f + activity * 0.62f),
                            Color.Transparent
                        ),
                        center = orbCenter,
                        radius = glowR
                    ),
                    radius = glowR,
                    center = orbCenter
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.48f + activity * 0.52f),
                    radius = sphereR,
                    center = orbCenter
                )
                if (activity > 0.06f) {
                    drawCircle(
                        color = Color.White.copy(alpha = (activity * 0.92f).coerceIn(0f, 1f)),
                        radius = sphereR * 0.42f,
                        center = orbCenter
                    )
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(PuncherBrutalistPalette.PanelInset)
                .border(1.dp, PuncherBrutalistPalette.BezelBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = valueText,
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun CurveMorphDisplay(
    curveIndex: Int,
    boxSize: Dp,
    onCycleCurve: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val activeCurve = PuncherCurve.fromIndex(curveIndex)

    val wFlat by animateFloatAsState(
        targetValue = if (curveIndex == 0) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "curve_flat"
    )
    val wExp by animateFloatAsState(
        targetValue = if (curveIndex == 1) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "curve_exp"
    )
    val wSCurve by animateFloatAsState(
        targetValue = if (curveIndex == 2) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "curve_scurve"
    )
    val wLog by animateFloatAsState(
        targetValue = if (curveIndex == 3) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "curve_log"
    )

    val curveAccent by animateColorAsState(
        targetValue = when (activeCurve) {
            PuncherCurve.FLAT -> Color(0xFFE5E7EB)
            PuncherCurve.EXPONENTIAL -> PuncherBrutalistPalette.AmberNeon
            PuncherCurve.S_CURVE -> PuncherBrutalistPalette.CyanNeon
            PuncherCurve.LOGARITHMIC -> Color(0xFF00E676)
        },
        animationSpec = tween(durationMillis = 200),
        label = "curve_accent"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "CURVE",
            color = PuncherBrutalistPalette.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.4.sp
        )

        Surface(
            color = PuncherBrutalistPalette.PanelInset,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.5.dp, curveAccent.copy(alpha = 0.65f)),
            modifier = Modifier
                .size(boxSize)
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .testTag("puncher_curve_display")
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Alternar curva de envelope"
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCycleCurve()
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            ) {
                val w = size.width
                val h = size.height

                for (i in 1..3) {
                    val x = w * (i / 4f)
                    val y = h * (i / 4f)
                    drawLine(
                        color = Color(0xFF1D222E),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = Color(0xFF1D222E),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                drawLine(
                    color = Color(0xFF2B3242),
                    start = Offset(0f, h),
                    end = Offset(w, 0f),
                    strokeWidth = 1.dp.toPx()
                )

                val steps = 40
                val strokePath = Path()
                val fillPath = Path()
                fillPath.moveTo(0f, h)

                for (s in 0..steps) {
                    val t = s.toFloat() / steps.toFloat()
                    val yFlat = t
                    val yExp = t * t * t
                    val ySCurve = t * t * (3f - 2f * t)
                    val yLog = (ln(1f + 9f * t) / ln(10f)).coerceIn(0f, 1f)

                    val yVal = (wFlat * yFlat + wExp * yExp + wSCurve * ySCurve + wLog * yLog)
                        .coerceIn(0f, 1f)

                    val px = t * w
                    val py = h - yVal * h
                    if (s == 0) strokePath.moveTo(px, py) else strokePath.lineTo(px, py)
                    fillPath.lineTo(px, py)
                }

                fillPath.lineTo(w, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(curveAccent.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                drawPath(
                    path = strokePath,
                    color = curveAccent,
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        Text(
            text = activeCurve.label,
            color = curveAccent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.0.sp
        )
    }
}

@Composable
private fun MultibandFilterPanel(
    filterMode: Int,
    filterIsolate: Boolean,
    transientState: State<PuncherTransientActivity>,
    onFilterModeChange: (Int) -> Unit,
    onFilterIsolateChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val activeMode = PuncherFilterMode.fromIndex(filterMode)
    val modeAccent by animateColorAsState(
        targetValue = when (activeMode) {
            PuncherFilterMode.FULL -> Color(0xFFE5E7EB)
            PuncherFilterMode.KICK_ONLY -> PuncherBrutalistPalette.AmberNeon
            PuncherFilterMode.SNARE_ONLY -> PuncherBrutalistPalette.CyanNeon
        },
        animationSpec = tween(180),
        label = "filter_mode_accent"
    )

    val bandActive = when (activeMode) {
        PuncherFilterMode.FULL -> booleanArrayOf(true, true, true, true)
        PuncherFilterMode.KICK_ONLY -> booleanArrayOf(true, true, false, false)
        PuncherFilterMode.SNARE_ONLY -> booleanArrayOf(false, true, true, false)
    }

    val bandLabels = remember { arrayOf("SUB <120", "LO 120-800", "HI 800-5k", "AIR >5k") }
    val modeTags = remember {
        mapOf(
            PuncherFilterMode.FULL.index to "puncher_filter_full",
            PuncherFilterMode.KICK_ONLY.index to "puncher_filter_kick",
            PuncherFilterMode.SNARE_ONLY.index to "puncher_filter_snare"
        )
    }

    Surface(
        color = PuncherBrutalistPalette.PanelSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (activeMode == PuncherFilterMode.FULL) {
                PuncherBrutalistPalette.BezelBorder
            } else {
                modeAccent.copy(alpha = 0.65f)
            }
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MULTIBAND FILTER",
                        color = PuncherBrutalistPalette.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        text = if (activeMode == PuncherFilterMode.FULL) {
                            activeMode.rangeLabel
                        } else if (filterIsolate) {
                            "${activeMode.rangeLabel} • ISOLATED"
                        } else {
                            "${activeMode.rangeLabel} • PUNCH ONLY"
                        },
                        color = modeAccent.copy(alpha = 0.85f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.6.sp
                    )
                }

                val isolateActive = activeMode != PuncherFilterMode.FULL && filterIsolate
                val isolateTint = if (activeMode == PuncherFilterMode.FULL) {
                    PuncherBrutalistPalette.TextMuted
                } else if (filterIsolate) {
                    modeAccent
                } else {
                    PuncherBrutalistPalette.TextPrimary
                }

                Surface(
                    color = if (isolateActive) {
                        modeAccent.copy(alpha = 0.16f)
                    } else {
                        PuncherBrutalistPalette.PanelInset
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isolateActive) {
                            modeAccent
                        } else {
                            PuncherBrutalistPalette.BezelBorder
                        }
                    ),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .testTag("puncher_filter_isolate_button")
                        .clickable(
                            role = Role.Switch,
                            onClickLabel = if (filterIsolate) {
                                "Alternar para Punch Only sem isolar banda"
                            } else {
                                "Alternar para Isolate filtrando outras bandas"
                            }
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFilterIsolateChange(!filterIsolate)
                        }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (filterIsolate) "ISOLATE" else "PUNCH ONLY",
                            color = isolateTint,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.9.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PuncherFilterMode.entries.forEach { mode ->
                    val selected = filterMode == mode.index
                    val buttonAccent = when (mode) {
                        PuncherFilterMode.FULL -> Color(0xFFE5E7EB)
                        PuncherFilterMode.KICK_ONLY -> PuncherBrutalistPalette.AmberNeon
                        PuncherFilterMode.SNARE_ONLY -> PuncherBrutalistPalette.CyanNeon
                    }

                    Surface(
                        color = if (selected) {
                            buttonAccent.copy(alpha = 0.16f)
                        } else {
                            PuncherBrutalistPalette.PanelInset
                        },
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) buttonAccent else PuncherBrutalistPalette.BezelBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .testTag(modeTags[mode.index] ?: "puncher_filter_${mode.index}")
                            .clickable(
                                role = Role.RadioButton,
                                onClickLabel = "Selecionar filtro ${mode.label}"
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFilterModeChange(mode.index)
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) buttonAccent else PuncherBrutalistPalette.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.9.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Faixa visual LR4 das 4 bandas
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (b in 0 until 4) {
                    val isLit = bandActive[b]
                    val bandColor = when {
                        !isLit -> PuncherBrutalistPalette.TickInactive
                        b <= 1 && activeMode == PuncherFilterMode.FULL -> PuncherBrutalistPalette.AmberNeon
                        b >= 2 && activeMode == PuncherFilterMode.FULL -> PuncherBrutalistPalette.CyanNeon
                        else -> modeAccent
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(PuncherBrutalistPalette.PanelInset)
                            .border(
                                width = 1.dp,
                                color = if (isLit) bandColor.copy(alpha = 0.45f) else PuncherBrutalistPalette.BezelBorder.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .semantics {
                                    contentDescription = "${bandLabels[b]} ${if (isLit) "ativa" else "atenuada"}"
                                }
                        ) {
                            val activity = if (isLit) {
                                if (b <= 1) transientState.value.lowEnergy.coerceIn(0f, 1f)
                                else transientState.value.highEnergy.coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            drawRoundRect(
                                color = if (isLit) bandColor.copy(alpha = 0.24f) else PuncherBrutalistPalette.TickInactive.copy(alpha = 0.5f),
                                size = size,
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )
                            if (isLit) {
                                val fillFrac = (0.35f + activity * 0.65f).coerceIn(0.35f, 1f)
                                drawRoundRect(
                                    color = bandColor,
                                    size = Size(size.width * fillFrac, size.height),
                                    cornerRadius = CornerRadius(2.dp.toPx())
                                )
                            }
                        }

                        Text(
                            text = bandLabels[b],
                            color = if (isLit) PuncherBrutalistPalette.TextPrimary else PuncherBrutalistPalette.TextMuted.copy(alpha = 0.55f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IndustrialClipperSwitch(
    enabled: Boolean,
    clipperGrProvider: () -> Float,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    val switchBorderColor by animateColorAsState(
        targetValue = if (enabled) PuncherBrutalistPalette.ClipperOrange else PuncherBrutalistPalette.BezelBorder,
        animationSpec = tween(160),
        label = "clipper_border"
    )
    val switchFillColor by animateColorAsState(
        targetValue = if (enabled) PuncherBrutalistPalette.ClipperOrange.copy(alpha = 0.16f) else PuncherBrutalistPalette.PanelSurface,
        animationSpec = tween(160),
        label = "clipper_fill"
    )

    Surface(
        color = switchFillColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, switchBorderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 62.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag("puncher_clipper_button")
            .clickable(
                role = Role.Switch,
                onClickLabel = "Ativar ou desativar Soft Clipper de saída"
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggle()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HardwareRockerIndicator(enabled = enabled)

                Column {
                    Text(
                        text = "SOFT CLIPPER",
                        color = if (enabled) PuncherBrutalistPalette.ClipperOrange else PuncherBrutalistPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        text = if (enabled) "ASYMMETRIC SATURATION ACTIVE" else "OUTPUT STAGE BYPASSED",
                        color = PuncherBrutalistPalette.TextMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val grLevel = if (enabled) clipperGrProvider().coerceIn(0f, 1f) else 0f
                Text(
                    text = "GR",
                    color = if (grLevel > 0.08f) {
                        PuncherBrutalistPalette.ClipLedRed
                    } else {
                        PuncherBrutalistPalette.TextMuted
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )

                Canvas(
                    modifier = Modifier
                        .size(22.dp)
                        .testTag("puncher_clipper_gr_led")
                        .semantics { contentDescription = "LED de redução de ganho real do Soft Clipper" }
                ) {
                    val ledLevel = if (enabled) clipperGrProvider().coerceIn(0f, 1f) else 0f
                    drawHardwareLed(
                        ledLevel = ledLevel,
                        baseOffColor = Color(0xFF231614),
                        litColor = PuncherBrutalistPalette.ClipLedRed
                    )
                }
            }
        }
    }
}

@Composable
private fun HardwareRockerIndicator(enabled: Boolean) {
    Canvas(
        modifier = Modifier
            .width(42.dp)
            .height(26.dp)
            .semantics {
                contentDescription = if (enabled) "Interruptor ligado" else "Interruptor desligado"
            }
    ) {
        val w = size.width
        val h = size.height
        val r = 5.dp.toPx()

        drawRoundRect(
            color = PuncherBrutalistPalette.PanelInset,
            size = size,
            cornerRadius = CornerRadius(r)
        )
        drawRoundRect(
            color = PuncherBrutalistPalette.BezelBorder,
            size = size,
            cornerRadius = CornerRadius(r),
            style = Stroke(width = 1.2.dp.toPx())
        )

        val thumbW = w * 0.48f
        val thumbX = if (enabled) w - thumbW - 2.dp.toPx() else 2.dp.toPx()
        val thumbColor = if (enabled) PuncherBrutalistPalette.ClipperOrange else Color(0xFF3E4556)

        drawRoundRect(
            color = thumbColor,
            topLeft = Offset(thumbX, 2.dp.toPx()),
            size = Size(thumbW, h - 4.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx())
        )
    }
}

private fun DrawScope.drawHardwareLed(
    ledLevel: Float,
    baseOffColor: Color,
    litColor: Color
) {
    val c = Offset(size.width * 0.5f, size.height * 0.5f)
    val outerR = size.minDimension * 0.45f
    val innerR = size.minDimension * 0.30f

    if (ledLevel > 0.03f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(litColor.copy(alpha = 0.78f * ledLevel), Color.Transparent),
                center = c,
                radius = outerR * 1.45f
            ),
            radius = outerR * 1.45f,
            center = c
        )
    }

    drawCircle(
        color = PuncherBrutalistPalette.BezelBorder,
        radius = innerR + 1.5.dp.toPx(),
        center = c
    )

    val coreColor = if (ledLevel > 0.03f) {
        litColor.copy(alpha = (0.35f + ledLevel * 0.65f).coerceIn(0f, 1f))
    } else {
        baseOffColor
    }

    drawCircle(
        color = coreColor,
        radius = innerR,
        center = c
    )

    if (ledLevel > 0.40f) {
        drawCircle(
            color = Color(0xFFFFE0B2).copy(alpha = ((ledLevel - 0.40f) / 0.60f).coerceIn(0f, 0.92f)),
            radius = innerR * 0.42f,
            center = c
        )
    }
}
