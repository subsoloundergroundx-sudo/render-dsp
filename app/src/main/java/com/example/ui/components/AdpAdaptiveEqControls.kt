package com.example.ui.components

import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.window.Dialog
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.util.AdpReferenceAnalyzer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.*

private const val ADP_BAND_COUNT = 32

private val AdpPresetLabels = listOf(
    "AUTO",
    "JM-1 Meta",
    "Harman 2019",
    "Flat Studio",
    "EDM / Club",
    "Trap / 808",
    "UKG / Lo-Fi",
    "Jazz / Acoustic",
    "Rock / Metal",
    "Manual",
    "Ref Track"
)

private val AdpStereoModeLabels = listOf(
    "M/S Clássico",
    "Psico Haas/Air",
    "Dyn Spread",
    "Center-Lock"
)

private val AdpStereoModeDescriptions = listOf(
    "Abertura M/S linear neutra e transparente",
    "Descorrelação all-pass no Side + brilho espacial",
    "Largura estéreo adaptativa guiada pelo EQ dinâmico",
    "Trava voz/grave no Mid e abre o ar dinamicamente"
)

private val AdpSpreadProfileLabels = listOf(
    "Full Band",
    "Bass >160Hz",
    "Air >1.8kHz"
)

private val AdpCalibrationLabels = listOf(
    "Off",
    "IEM Neutro",
    "Studio Mon",
    "Open-Back",
    "Closed-Back",
    "Mobile/PA"
)

private fun formatHzLabel(hz: Float): String {
    return if (hz >= 1000f) {
        String.format("%.1fk", hz / 1000f)
    } else {
        "${hz.roundToInt()}"
    }
}

private fun freqToNormX(freq: Float): Float {
    val clamped = freq.coerceIn(20f, 20000f)
    return (ln(clamped / 20f) / ln(1000f)).coerceIn(0f, 1f)
}

private fun normXToFreq(normX: Float): Float {
    val t = normX.coerceIn(0f, 1f)
    return 20f * 1000f.pow(t)
}

/**
 * MODULE: ADP Adaptive EQ X (ID: 24)
 *
 * Dark industrial mobile glassmorphism UI with:
 * - Real-time 32-band spectral visualizer (input energy, dashed target curve, dynamic EQ response)
 * - Interactive HPF / LPF window delimiters (drag handles on canvas + log sliders + quick windows)
 * - Touch/brush manual Gaussian curve editing + reset
 * - AUTO spectral detection + JM-1 Meta, Harman 2019, and 6 genre target profiles
 * - RECOVER, TAME, BIAS, BRIGHTEN tactile rotary controls
 */
@Composable
fun AdpAdaptiveEqControls(
    module: DspModuleState? = null,
    occurrenceIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val slotId = module?.slotId ?: occurrenceIndex
    val isPrimary = slotId == 0
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)

    var presetId by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("presetId")?.roundToInt() ?: AppState.adpEqPresetId).coerceIn(0, 10))
    }
    var recover by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("recover") ?: AppState.adpEqRecover).coerceIn(0f, 1f))
    }
    var tame by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("tame") ?: AppState.adpEqTame).coerceIn(0f, 1f))
    }
    var bias by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("bias") ?: AppState.adpEqBias).coerceIn(-1f, 1f))
    }
    var brighten by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("brighten") ?: AppState.adpEqBrighten).coerceIn(-1f, 1f))
    }
    var hpfFreq by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("hpfFreq") ?: AppState.adpEqHpfFreq).coerceIn(20f, 10000f))
    }
    var lpfFreq by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("lpfFreq") ?: AppState.adpEqLpfFreq).coerceIn(200f, 20000f))
    }
    var bypassed by remember(stateKey, module?.bypassed) {
        mutableStateOf(module?.bypassed ?: AppState.adpEqBypass)
    }

    // Extended parameters: Mid/Side, Calibration, Output Brickwall Limiter
    var msEnabled by remember(stateKey) {
        mutableStateOf((module?.params?.get("msEnabled") ?: (if (AppState.adpEqMsEnabled) 1f else 0f)) >= 0.5f)
    }
    var sideWidth by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("sideWidth") ?: AppState.adpEqSideWidth).coerceIn(0f, 2f))
    }
    var sideTameFactor by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("sideTameFactor") ?: AppState.adpEqSideTameFactor).coerceIn(0f, 1f))
    }
    var calibrationId by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("calibrationId")?.roundToInt() ?: AppState.adpEqCalibrationId).coerceIn(0, 5))
    }
    var calibrationMix by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("calibrationMix") ?: AppState.adpEqCalibrationMix).coerceIn(0f, 1f))
    }
    var limiterEnabled by remember(stateKey) {
        mutableStateOf((module?.params?.get("limiterEnabled") ?: (if (AppState.adpEqLimiterEnabled) 1f else 0f)) >= 0.5f)
    }
    var ceilingDb by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("ceilingDb") ?: AppState.adpEqCeilingDb).coerceIn(-6f, 0f))
    }
    var limiterReleaseMs by remember(stateKey) {
        mutableFloatStateOf((module?.params?.get("limiterReleaseMs") ?: AppState.adpEqLimiterReleaseMs).coerceIn(10f, 300f))
    }
    var limiterGrDb by remember(stateKey) { mutableFloatStateOf(0f) }

    // Psychoacoustic Stereo Lab & Mono Compatibility
    var stereoMode by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("stereoMode")?.roundToInt() ?: AppState.adpEqStereoMode).coerceIn(0, 3))
    }
    var spreadProfile by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("stereoSpreadProfile")?.roundToInt() ?: AppState.adpEqStereoSpreadProfile).coerceIn(0, 2))
    }
    var monoCompatEnabled by remember(stateKey) {
        mutableStateOf((module?.params?.get("monoCompatEnabled") ?: (if (AppState.adpEqMonoCompatEnabled) 1f else 0f)) >= 0.5f)
    }
    var showStereoLabDialog by remember { mutableStateOf(false) }
    var stereoCorr by remember(stateKey) { mutableFloatStateOf(1f) }
    var effectiveWidth by remember(stateKey) { mutableFloatStateOf(1f) }
    var monoGuardAmount by remember(stateKey) { mutableFloatStateOf(0f) }

    // Reference Track Target Import
    var refTrackName by remember(stateKey) {
        mutableStateOf(
            (module?.instanceAny?.get("adpRefTrackName") as? String)
                ?: if (isPrimary) AppState.adpEqRefTrackName else ""
        )
    }
    var hasRefCurve by remember(stateKey) {
        mutableStateOf(
            (module?.instanceAny?.get("adpHasRefCurve") as? Boolean)
                ?: if (isPrimary) AppState.adpEqHasRefCurve else false
        )
    }
    var isAnalyzingRef by remember { mutableStateOf(false) }
    var refStatusMessage by remember { mutableStateOf<String?>(null) }

    var brushMode by remember(stateKey) { mutableStateOf(true) }
    var detectedPresetId by remember(stateKey) { mutableIntStateOf(1) }

    // Real-time 32-band arrays for canvas
    val targetCurve = remember(stateKey) { FloatArray(ADP_BAND_COUNT) }
    val dynamicCurve = remember(stateKey) { FloatArray(ADP_BAND_COUNT) }
    val inputCurve = remember(stateKey) { FloatArray(ADP_BAND_COUNT) { -24f } }
    var frameTick by remember { mutableIntStateOf(0) }

    val visTargetScratch = remember(stateKey) { FloatArray(ADP_BAND_COUNT) }
    val visDynScratch = remember(stateKey) { FloatArray(ADP_BAND_COUNT) }
    val visInputScratch = remember(stateKey) { FloatArray(ADP_BAND_COUNT) }
    val visStereoScratch = remember(stateKey) { FloatArray(3) }

    fun pullVisualizerSnapshot() {
        if (!DspNative.isNativeLoaded) return
        try {
            val det = DspNative.withInstance(24, slotId) {
                val d = DspNative.getAdaptiveEqVisualizer(visTargetScratch, visDynScratch, visInputScratch)
                limiterGrDb = DspNative.getAdaptiveEqLimiterGrDb()
                DspNative.getAdaptiveEqStereoTelemetry(visStereoScratch)
                d
            }
            System.arraycopy(visTargetScratch, 0, targetCurve, 0, ADP_BAND_COUNT)
            System.arraycopy(visDynScratch, 0, dynamicCurve, 0, ADP_BAND_COUNT)
            System.arraycopy(visInputScratch, 0, inputCurve, 0, ADP_BAND_COUNT)
            detectedPresetId = det.coerceIn(0, 10)
            stereoCorr = visStereoScratch[0].coerceIn(-1f, 1f)
            effectiveWidth = visStereoScratch[1].coerceIn(0f, 2.5f)
            monoGuardAmount = visStereoScratch[2].coerceIn(0f, 1f)
            frameTick++
        } catch (_: Throwable) {}
    }

    fun pushParamsToNative() {
        if (module != null) {
            module.params["presetId"] = presetId.toFloat()
            module.params["recover"] = recover
            module.params["tame"] = tame
            module.params["bias"] = bias
            module.params["brighten"] = brighten
            module.params["hpfFreq"] = hpfFreq
            module.params["lpfFreq"] = lpfFreq
            module.params["msEnabled"] = if (msEnabled) 1f else 0f
            module.params["sideWidth"] = sideWidth
            module.params["sideTameFactor"] = sideTameFactor
            module.params["calibrationId"] = calibrationId.toFloat()
            module.params["calibrationMix"] = calibrationMix
            module.params["limiterEnabled"] = if (limiterEnabled) 1f else 0f
            module.params["ceilingDb"] = ceilingDb
            module.params["limiterReleaseMs"] = limiterReleaseMs
            module.params["stereoMode"] = stereoMode.toFloat()
            module.params["stereoSpreadProfile"] = spreadProfile.toFloat()
            module.params["monoCompatEnabled"] = if (monoCompatEnabled) 1f else 0f
            module.bypassed = bypassed
        }
        if (isPrimary) {
            AppState.adpEqPresetId = presetId
            AppState.adpEqRecover = recover
            AppState.adpEqTame = tame
            AppState.adpEqBias = bias
            AppState.adpEqBrighten = brighten
            AppState.adpEqHpfFreq = hpfFreq
            AppState.adpEqLpfFreq = lpfFreq
            AppState.adpEqMsEnabled = msEnabled
            AppState.adpEqSideWidth = sideWidth
            AppState.adpEqSideTameFactor = sideTameFactor
            AppState.adpEqCalibrationId = calibrationId
            AppState.adpEqCalibrationMix = calibrationMix
            AppState.adpEqLimiterEnabled = limiterEnabled
            AppState.adpEqCeilingDb = ceilingDb
            AppState.adpEqLimiterReleaseMs = limiterReleaseMs
            AppState.adpEqStereoMode = stereoMode
            AppState.adpEqStereoSpreadProfile = spreadProfile
            AppState.adpEqMonoCompatEnabled = monoCompatEnabled
            AppState.adpEqBypass = bypassed
        }
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(24, slotId) {
                DspNative.setAdaptiveEqBypass(bypassed)
                DspNative.setAdaptiveEqPreset(presetId)
                DspNative.setAdaptiveEqParams(recover, tame, bias, brighten, hpfFreq, lpfFreq)
                DspNative.setAdaptiveEqExtendedParams(
                    msEnabled,
                    sideWidth,
                    sideTameFactor,
                    calibrationId,
                    calibrationMix,
                    limiterEnabled,
                    ceilingDb,
                    limiterReleaseMs
                )
                DspNative.setAdaptiveEqStereoLabParams(
                    stereoMode,
                    spreadProfile,
                    monoCompatEnabled
                )
            }
            if (!AppState.isAudioPlaying) {
                pullVisualizerSnapshot()
            }
        } catch (_: Throwable) {}
    }

    val refPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isAnalyzingRef = true
        refStatusMessage = "Analisando curva tonal..."
        coroutineScope.launch {
            val res = AdpReferenceAnalyzer.importReferenceTrack(context, uri, slotId)
            isAnalyzingRef = false
            if (res.success) {
                refTrackName = res.displayName
                hasRefCurve = true
                presetId = 10
                refStatusMessage = "Alvo carregado: ${res.displayName}"
                module?.instanceAny?.put("adpRefCurve", res.curveDb32)
                module?.instanceAny?.put("adpRefTrackName", res.displayName)
                module?.instanceAny?.put("adpHasRefCurve", true)
                if (isPrimary) {
                    System.arraycopy(res.curveDb32, 0, AppState.adpEqRefCurve, 0, ADP_BAND_COUNT)
                    AppState.adpEqRefTrackName = res.displayName
                    AppState.adpEqHasRefCurve = true
                }
                pushParamsToNative()
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else {
                refStatusMessage = "Falha ao ler áudio de referência"
            }
        }
    }

    fun persistManualOffsetsFromNative() {
        if (!DspNative.isNativeLoaded) return
        try {
            if (module != null) {
                val offsets = FloatArray(ADP_BAND_COUNT)
                DspNative.withInstance(24, slotId) {
                    DspNative.getAdaptiveEqManualOffsets(offsets)
                }
                module.instanceAny["adpManualOffsets"] = offsets
            }
            if (!AppState.isAudioPlaying) {
                pullVisualizerSnapshot()
            }
        } catch (_: Throwable) {}
    }

    // Initial sync & restoration of per-instance manual offsets/ref curve + playback-gated visualizer polling
    LaunchedEffect(stateKey, AppState.isAudioPlaying, bypassed) {
        if (DspNative.isNativeLoaded) {
            try {
                val savedOffsets = module?.instanceAny?.get("adpManualOffsets") as? FloatArray
                if (savedOffsets != null && savedOffsets.size == ADP_BAND_COUNT) {
                    DspNative.withInstance(24, slotId) {
                        DspNative.setAdaptiveEqManualOffsets(savedOffsets)
                    }
                }
                val savedRefCurve = (module?.instanceAny?.get("adpRefCurve") as? FloatArray)
                    ?: if (isPrimary && AppState.adpEqHasRefCurve) AppState.adpEqRefCurve else null
                if (savedRefCurve != null && savedRefCurve.size == ADP_BAND_COUNT && hasRefCurve) {
                    DspNative.withInstance(24, slotId) {
                        DspNative.setAdaptiveEqReferenceCurve(savedRefCurve)
                    }
                }
            } catch (_: Throwable) {}
        }
        pushParamsToNative()
        pullVisualizerSnapshot()

        if (!AppState.isAudioPlaying || bypassed) return@LaunchedEffect

        while (isActive) {
            pullVisualizerSnapshot()
            delay(33)
        }
    }

    val cyanAccent = Color(0xFF00E5FF)
    val amberAccent = Color(0xFFFFCA28)
    val emeraldAccent = Color(0xFF00E676)
    val glassSurface = Color(0xFF10151F).copy(alpha = 0.88f)
    val glassBorder = Color(0xFF283448)
    val scrollState = rememberScrollState()
    val bgBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF080B10), Color(0xFF0D131D), Color(0xFF090C12))
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ============================================================
        // 1. HEADER GLASS BAR
        // ============================================================
        Surface(
            color = glassSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(cyanAccent.copy(alpha = 0.14f))
                            .border(1.dp, cyanAccent.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = "ADP Adaptive EQ X",
                            tint = cyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ADP ADAPTIVE EQ X",
                                color = Color(0xFFF1F5F9),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                            if (slotId > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "#$slotId",
                                    color = cyanAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        val statusText = when {
                            presetId == 10 && refTrackName.isNotBlank() -> "REF → $refTrackName"
                            presetId == 0 -> "AUTO → ${AdpPresetLabels.getOrElse(detectedPresetId) { "JM-1 Meta" }}"
                            else -> "TARGET: ${AdpPresetLabels.getOrElse(presetId) { "JM-1 Meta" }}"
                        }
                        Text(
                            text = statusText,
                            color = when {
                                presetId == 10 -> Color(0xFFF472B6)
                                presetId == 0 -> emeraldAccent
                                else -> amberAccent
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Brush Toggle (48dp touch target)
                    Surface(
                        color = if (brushMode) amberAccent.copy(alpha = 0.2f) else Color(0xFF171E2B),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (brushMode) amberAccent else Color(0xFF2D394D)
                        ),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("adp_brush_toggle")
                            .clickable {
                                brushMode = !brushMode
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Brush,
                                contentDescription = "Modo pincel manual",
                                tint = if (brushMode) amberAccent else Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "PINCEL",
                                color = if (brushMode) amberAccent else Color(0xFF94A3B8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Reset Manual Offsets & Default Params (48dp touch target)
                    IconButton(
                        onClick = {
                            if (DspNative.isNativeLoaded) {
                                try {
                                    DspNative.withInstance(24, slotId) {
                                        DspNative.resetAdaptiveEqManualOffsets()
                                    }
                                    module?.instanceAny?.remove("adpManualOffsets")
                                } catch (_: Throwable) {}
                            }
                            recover = 0.55f
                            tame = 0.55f
                            bias = 0.0f
                            brighten = 0.0f
                            hpfFreq = 20.0f
                            lpfFreq = 20000.0f
                            msEnabled = true
                            sideWidth = 1.0f
                            sideTameFactor = 0.6f
                            calibrationId = 0
                            calibrationMix = 1.0f
                            limiterEnabled = true
                            ceilingDb = -0.3f
                            limiterReleaseMs = 60.0f
                            stereoMode = 0
                            spreadProfile = 0
                            monoCompatEnabled = false
                            pushParamsToNative()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF171E2B))
                            .border(1.dp, Color(0xFF2D394D), RoundedCornerShape(10.dp))
                            .testTag("adp_reset_brush_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Limpar edição manual",
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Bypass Button (48dp touch target)
                    IconButton(
                        onClick = {
                            bypassed = !bypassed
                            pushParamsToNative()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (bypassed) Color(0xFF3F1D24) else cyanAccent.copy(alpha = 0.16f)
                            )
                            .border(
                                1.dp,
                                if (bypassed) Color(0xFFFF5252) else cyanAccent,
                                RoundedCornerShape(10.dp)
                            )
                            .testTag("adp_bypass_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PowerSettingsNew,
                            contentDescription = if (bypassed) "Ativar módulo" else "Bypass do módulo",
                            tint = if (bypassed) Color(0xFFFF6B6B) else cyanAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // ============================================================
        // 2. PRESET TARGET PROFILE STRIP
        // ============================================================
        val refAccent = Color(0xFFF472B6)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(AdpPresetLabels) { idx, label ->
                val isSelected = presetId == idx
                val pillColor = when {
                    isSelected && idx == 0 -> emeraldAccent
                    isSelected && idx == 9 -> amberAccent
                    isSelected && idx == 10 -> refAccent
                    isSelected -> cyanAccent
                    idx == 10 && hasRefCurve -> refAccent.copy(alpha = 0.78f)
                    else -> Color(0xFF94A3B8)
                }
                Surface(
                    color = if (isSelected) pillColor.copy(alpha = 0.18f) else Color(0xFF121824),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) pillColor else if (idx == 10 && hasRefCurve) refAccent.copy(alpha = 0.45f) else Color(0xFF243042)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("adp_preset_pill_$idx")
                        .clickable {
                            if (idx == 10 && !hasRefCurve) {
                                refPickerLauncher.launch(arrayOf("audio/*"))
                            } else {
                                presetId = idx
                                if (idx == 9) brushMode = true
                                pushParamsToNative()
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (idx == 10 && hasRefCurve) "★ Ref Track" else label,
                            color = if (isSelected) Color.White else pillColor,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // ============================================================
        // 2B. LOCAL REFERENCE TRACK IMPORTER (MP3 / WAV / M4A / FLAC)
        // ============================================================
        Surface(
            color = glassSurface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
                1.dp,
                if (hasRefCurve && presetId == 10) refAccent.copy(alpha = 0.55f) else glassBorder
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = refAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, refAccent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("adp_import_ref_button")
                        .semantics { contentDescription = "Importar faixa de referência local MP3 WAV M4A" }
                        .clickable(enabled = !isAnalyzingRef) {
                            refPickerLauncher.launch(arrayOf("audio/*"))
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isAnalyzingRef) {
                            CircularProgressIndicator(
                                color = refAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.UploadFile,
                                contentDescription = null,
                                tint = refAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (isAnalyzingRef) "LENDO..." else "IMPORTAR REF",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AudioFile,
                            contentDescription = null,
                            tint = if (hasRefCurve) refAccent else Color(0xFF64748B),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (hasRefCurve && refTrackName.isNotBlank()) refTrackName else "Referência MP3 / WAV / M4A",
                            color = if (hasRefCurve) Color(0xFFF8FAFC) else Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = refStatusMessage ?: if (hasRefCurve) {
                            "Curva de 32 bandas pronta · Use Recover/Tame 100% p/ colar"
                        } else {
                            "Extraia o perfil tonal exato de qualquer música local"
                        },
                        color = Color(0xFF64748B),
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasRefCurve) {
                    val isMatchedMax = presetId == 10 && recover >= 0.98f && tame >= 0.98f
                    Surface(
                        color = if (isMatchedMax) refAccent.copy(alpha = 0.28f) else Color(0xFF171E2B),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isMatchedMax) refAccent else Color(0xFF334155)),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("adp_ref_match_100_button")
                            .semantics { contentDescription = "Aplicar matching 100 por cento com a referência" }
                            .clickable {
                                presetId = 10
                                recover = 1.0f
                                tame = 1.0f
                                pushParamsToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = "100%\nMATCH",
                                color = if (isMatchedMax) Color.White else refAccent,
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // ============================================================
        // 3. REAL-TIME 32-BAND SPECTRAL & DYNAMIC EQ GRAPH
        // ============================================================
        Surface(
            color = Color(0xFF0A0E16),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, glassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(224.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val handleHitRadiusPx = with(density) { 26.dp.toPx() }
                var activeDragMode by remember { mutableIntStateOf(0) } // 0=none, 1=HPF, 2=LPF, 3=Brush
                var touchHudText by remember { mutableStateOf<String?>(null) }
                var touchPoint by remember { mutableStateOf<Offset?>(null) }

                val gridFreqNormX = remember {
                    floatArrayOf(50f, 100f, 250f, 500f, 1000f, 2000f, 5000f, 10000f).map { freqToNormX(it) }.toFloatArray()
                }
                val dbGridMarks = remember { floatArrayOf(-6f, 0f, 6f) }
                val spectraPath = remember { Path() }
                val targetPath = remember { Path() }
                val dynPath = remember { Path() }
                val dynFillPath = remember { Path() }
                val targetDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 9f), 0f) }
                val spectraFillBrush = remember(emeraldAccent) {
                    Brush.verticalGradient(colors = listOf(emeraldAccent.copy(alpha = 0.18f), emeraldAccent.copy(alpha = 0.02f)))
                }
                val dynFillBrush = remember(cyanAccent) {
                    Brush.verticalGradient(colors = listOf(cyanAccent.copy(alpha = 0.28f), cyanAccent.copy(alpha = 0.04f), cyanAccent.copy(alpha = 0.24f)))
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("adp_eq_canvas")
                        .pointerInput(hpfFreq, lpfFreq, brushMode, presetId) {
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val hpfX = freqToNormX(hpfFreq) * w
                                    val lpfX = freqToNormX(lpfFreq) * w
                                    val dHpf = abs(startOffset.x - hpfX)
                                    val dLpf = abs(startOffset.x - lpfX)
                                    activeDragMode = when {
                                        dHpf <= handleHitRadiusPx && dHpf <= dLpf -> 1
                                        dLpf <= handleHitRadiusPx -> 2
                                        brushMode || presetId == 9 -> 3
                                        else -> 0
                                    }
                                    touchPoint = startOffset
                                    if (activeDragMode == 1 || activeDragMode == 2) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = {
                                    if (activeDragMode == 3) {
                                        persistManualOffsetsFromNative()
                                    }
                                    activeDragMode = 0
                                    touchHudText = null
                                    touchPoint = null
                                },
                                onDragCancel = {
                                    activeDragMode = 0
                                    touchHudText = null
                                    touchPoint = null
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    touchPoint = Offset(
                                        change.position.x.coerceIn(0f, w),
                                        change.position.y.coerceIn(0f, h)
                                    )
                                    when (activeDragMode) {
                                        1 -> {
                                            val freq = normXToFreq(change.position.x / w)
                                                .coerceIn(20f, min(10000f, lpfFreq * 0.85f))
                                            hpfFreq = freq
                                            touchHudText = "HPF · ${formatHzLabel(freq)} Hz"
                                            pushParamsToNative()
                                        }
                                        2 -> {
                                            val freq = normXToFreq(change.position.x / w)
                                                .coerceIn(max(200f, hpfFreq * 1.18f), 20000f)
                                            lpfFreq = freq
                                            touchHudText = "LPF · ${formatHzLabel(freq)} Hz"
                                            pushParamsToNative()
                                        }
                                        3 -> {
                                            val normX = (change.position.x / w).coerceIn(0f, 1f)
                                            val bandIdx = (normX * (ADP_BAND_COUNT - 1)).roundToInt().coerceIn(0, ADP_BAND_COUNT - 1)
                                            val bandHz = normXToFreq(bandIdx.toFloat() / (ADP_BAND_COUNT - 1))
                                            val deltaDb = (-dragAmount.y / h) * 24f
                                            if (DspNative.isNativeLoaded && abs(deltaDb) > 0.01f) {
                                                try {
                                                    DspNative.withInstance(24, slotId) {
                                                        DspNative.setAdaptiveEqManualBrush(bandIdx, deltaDb)
                                                    }
                                                } catch (_: Throwable) {}
                                            }
                                            val curTarget = targetCurve.getOrElse(bandIdx) { 0f }
                                            touchHudText = "B${bandIdx + 1} · ${formatHzLabel(bandHz)}Hz · ${if (curTarget >= 0f) "+" else ""}${String.format("%.1f", curTarget)}dB"
                                        }
                                    }
                                }
                            )
                        }
                        .pointerInput(brushMode, presetId) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (brushMode || presetId == 9) {
                                        if (DspNative.isNativeLoaded) {
                                            try {
                                                DspNative.withInstance(24, slotId) {
                                                    DspNative.resetAdaptiveEqManualOffsets()
                                                }
                                                module?.instanceAny?.remove("adpManualOffsets")
                                            } catch (_: Throwable) {}
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            )
                        }
                ) {
                    // Read frameTick so Canvas redraws on telemetry update
                    val tick = frameTick
                    val w = size.width
                    val h = size.height
                    val centerY = h * 0.5f
                    val dbRange = 12f // -12 .. +12 dB

                    fun dbToY(db: Float): Float {
                        return centerY - (db.coerceIn(-dbRange, dbRange) / dbRange) * (h * 0.44f)
                    }

                    // 1. Background Frequency Grid
                    for (normX in gridFreqNormX) {
                        val gx = normX * w
                        drawLine(
                            color = Color(0xFF1A2232),
                            start = Offset(gx, 0f),
                            end = Offset(gx, h),
                            strokeWidth = 1f
                        )
                    }

                    // Horizontal dB Grid (-6, 0, +6 dB)
                    for (db in dbGridMarks) {
                        val gy = dbToY(db)
                        drawLine(
                            color = if (db == 0f) Color(0xFF334155) else Color(0xFF182030),
                            start = Offset(0f, gy),
                            end = Offset(w, gy),
                            strokeWidth = if (db == 0f) 1.5f else 1f
                        )
                    }

                    // 2. Live Input Spectrum (Translucent Area + Fine Bars)
                    spectraPath.reset()
                    val barW = (w / ADP_BAND_COUNT) * 0.42f
                    val barColor = emeraldAccent.copy(alpha = 0.22f)
                    for (b in 0 until ADP_BAND_COUNT) {
                        val bx = (b.toFloat() / (ADP_BAND_COUNT - 1)) * w
                        val inDb = inputCurve[b].coerceIn(-24f, 12f)
                        val normHeight = ((inDb + 24f) / 36f).coerceIn(0f, 1f)
                        val barH = normHeight * h * 0.85f
                        val sy = h - barH
                        if (b == 0) {
                            spectraPath.moveTo(0f, h)
                            spectraPath.lineTo(bx, sy)
                        } else {
                            spectraPath.lineTo(bx, sy)
                        }
                        if (b == ADP_BAND_COUNT - 1) {
                            spectraPath.lineTo(w, h)
                            spectraPath.close()
                        }
                        if (barH > 2f) {
                            drawRect(
                                color = barColor,
                                topLeft = Offset(bx - barW * 0.5f, sy),
                                size = Size(barW, barH)
                            )
                        }
                    }
                    drawPath(
                        path = spectraPath,
                        brush = spectraFillBrush
                    )

                    // 3. Smooth Target Curve (Dashed)
                    targetPath.reset()
                    dynPath.reset()
                    dynFillPath.reset()

                    for (b in 0 until ADP_BAND_COUNT) {
                        val px = (b.toFloat() / (ADP_BAND_COUNT - 1)) * w
                        val ty = dbToY(targetCurve[b])
                        val dy = dbToY(dynamicCurve[b])
                        if (b == 0) {
                            targetPath.moveTo(px, ty)
                            dynPath.moveTo(px, dy)
                            dynFillPath.moveTo(px, centerY)
                            dynFillPath.lineTo(px, dy)
                        } else {
                            val prevX = ((b - 1).toFloat() / (ADP_BAND_COUNT - 1)) * w
                            val midX = 0.5f * (prevX + px)
                            val prevTy = dbToY(targetCurve[b - 1])
                            val prevDy = dbToY(dynamicCurve[b - 1])
                            targetPath.cubicTo(midX, prevTy, midX, ty, px, ty)
                            dynPath.cubicTo(midX, prevDy, midX, dy, px, dy)
                            dynFillPath.cubicTo(midX, prevDy, midX, dy, px, dy)
                        }
                        if (b == ADP_BAND_COUNT - 1) {
                            dynFillPath.lineTo(px, centerY)
                            dynFillPath.close()
                        }
                    }

                    // Fill under dynamic EQ response curve
                    drawPath(
                        path = dynFillPath,
                        brush = dynFillBrush
                    )

                    // Dashed Target Curve
                    drawPath(
                        path = targetPath,
                        color = amberAccent.copy(alpha = 0.85f),
                        style = Stroke(
                            width = 2.5f,
                            pathEffect = targetDashEffect,
                            cap = StrokeCap.Round
                        )
                    )

                    // Solid Real-Time Dynamic EQ Curve
                    drawPath(
                        path = dynPath,
                        color = if (bypassed) Color(0xFF64748B) else cyanAccent,
                        style = Stroke(
                            width = 3.5f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // 4. Shaded HPF / LPF Exclusion Regions & Handles
                    val hpfX = freqToNormX(hpfFreq) * w
                    val lpfX = freqToNormX(lpfFreq) * w

                    if (hpfX > 1f) {
                        drawRect(
                            color = Color(0xAA04060A),
                            topLeft = Offset.Zero,
                            size = Size(hpfX, h)
                        )
                    }
                    if (lpfX < w - 1f) {
                        drawRect(
                            color = Color(0xAA04060A),
                            topLeft = Offset(lpfX, 0f),
                            size = Size(w - lpfX, h)
                        )
                    }

                    // HPF Vertical Line & Thumb
                    drawLine(
                        color = cyanAccent.copy(alpha = 0.85f),
                        start = Offset(hpfX, 0f),
                        end = Offset(hpfX, h),
                        strokeWidth = 2.2f
                    )
                    drawCircle(
                        color = Color(0xFF0A0E16),
                        radius = 12f,
                        center = Offset(hpfX, 26f)
                    )
                    drawCircle(
                        color = cyanAccent,
                        radius = 10f,
                        center = Offset(hpfX, 26f),
                        style = Stroke(width = 3f)
                    )

                    // LPF Vertical Line & Thumb
                    drawLine(
                        color = amberAccent.copy(alpha = 0.85f),
                        start = Offset(lpfX, 0f),
                        end = Offset(lpfX, h),
                        strokeWidth = 2.2f
                    )
                    drawCircle(
                        color = Color(0xFF0A0E16),
                        radius = 12f,
                        center = Offset(lpfX, 26f)
                    )
                    drawCircle(
                        color = amberAccent,
                        radius = 10f,
                        center = Offset(lpfX, 26f),
                        style = Stroke(width = 3f)
                    )

                    // Touch Reticle while dragging curve
                    touchPoint?.let { pt ->
                        if (activeDragMode == 3) {
                            drawCircle(
                                color = amberAccent.copy(alpha = 0.28f),
                                radius = 24f,
                                center = pt
                            )
                            drawCircle(
                                color = amberAccent,
                                radius = 7f,
                                center = pt,
                                style = Stroke(width = 2.5f)
                            )
                        }
                    }
                }

                // Touch Indicator HUD (Top Left while dragging)
                touchHudText?.let { hud ->
                    Surface(
                        color = Color(0xDD0F172A),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, amberAccent.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = hud,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Legend Overlay (Top Right)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .background(Color(0xB30B1018), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "-- TARGET",
                        color = amberAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "— DYN EQ",
                        color = cyanAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Bottom Frequency Labels
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("20", "100", "500", "1k", "5k", "20k").forEach { lbl ->
                        Text(
                            text = lbl,
                            color = Color(0xFF64748B),
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // ============================================================
        // 4. TACTILE ADAPTIVE KNOBS (RECOVER, TAME, BIAS, BRIGHTEN)
        // ============================================================
        Surface(
            color = glassSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AdpRotaryKnob(
                    label = "RECOVER",
                    value = recover,
                    minVal = 0f,
                    maxVal = 1f,
                    defaultVal = 0.55f,
                    bipolar = false,
                    accentColor = emeraldAccent,
                    valueFormatter = { "${(it * 100f).roundToInt()}%" },
                    testTag = "adp_knob_recover",
                    onValueChange = {
                        recover = it
                        pushParamsToNative()
                    }
                )
                AdpRotaryKnob(
                    label = "TAME",
                    value = tame,
                    minVal = 0f,
                    maxVal = 1f,
                    defaultVal = 0.55f,
                    bipolar = false,
                    accentColor = cyanAccent,
                    valueFormatter = { "${(it * 100f).roundToInt()}%" },
                    testTag = "adp_knob_tame",
                    onValueChange = {
                        tame = it
                        pushParamsToNative()
                    }
                )
                AdpRotaryKnob(
                    label = "BIAS",
                    value = bias,
                    minVal = -1f,
                    maxVal = 1f,
                    defaultVal = 0f,
                    bipolar = true,
                    accentColor = Color(0xFF818CF8),
                    valueFormatter = {
                        val pct = (it * 100f).roundToInt()
                        if (pct > 0) "+$pct%" else "$pct%"
                    },
                    testTag = "adp_knob_bias",
                    onValueChange = {
                        bias = it
                        pushParamsToNative()
                    }
                )
                AdpRotaryKnob(
                    label = "BRIGHTEN",
                    value = brighten,
                    minVal = -1f,
                    maxVal = 1f,
                    defaultVal = 0f,
                    bipolar = true,
                    accentColor = amberAccent,
                    valueFormatter = {
                        val pct = (it * 100f).roundToInt()
                        if (pct > 0) "+$pct%" else "$pct%"
                    },
                    testTag = "adp_knob_brighten",
                    onValueChange = {
                        brighten = it
                        pushParamsToNative()
                    }
                )
            }
        }

        // ============================================================
        // 5. HPF / LPF RANGE DELIMITER CARD
        // ============================================================
        Surface(
            color = glassSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "JANELA ADAPTATIVA (HPF / LPF)",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "${formatHzLabel(hpfFreq)} Hz – ${formatHzLabel(lpfFreq)} Hz",
                        color = cyanAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Quick Isolation Window Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val windows = listOf(
                        Triple("Full", 20f, 20000f),
                        Triple("Mids", 220f, 4500f),
                        Triple("Top Air", 2500f, 20000f),
                        Triple("Sub/Low", 20f, 260f)
                    )
                    windows.forEach { (title, wHpf, wLpf) ->
                        val active = abs(hpfFreq - wHpf) < 15f && abs(lpfFreq - wLpf) < 150f
                        Surface(
                            color = if (active) cyanAccent.copy(alpha = 0.16f) else Color(0xFF171E2B),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) cyanAccent else Color(0xFF283448)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    hpfFreq = wHpf
                                    lpfFreq = wLpf
                                    pushParamsToNative()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = title,
                                    color = if (active) cyanAccent else Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // HPF Log Slider (20 Hz .. 10000 Hz)
                val hpfNorm = (ln(hpfFreq.coerceIn(20f, 10000f) / 20f) / ln(500f)).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HPF",
                        color = cyanAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(34.dp)
                    )
                    Slider(
                        value = hpfNorm,
                        onValueChange = { t ->
                            val raw = 20f * 500f.pow(t.coerceIn(0f, 1f))
                            hpfFreq = raw.coerceIn(20f, min(10000f, lpfFreq * 0.85f))
                            pushParamsToNative()
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = cyanAccent,
                            activeTrackColor = cyanAccent,
                            inactiveTrackColor = Color(0xFF1F2937)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adp_slider_hpf")
                    )
                    Text(
                        text = "${formatHzLabel(hpfFreq)}Hz",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(56.dp)
                    )
                }

                // LPF Log Slider (200 Hz .. 20000 Hz)
                val lpfNorm = (ln(lpfFreq.coerceIn(200f, 20000f) / 200f) / ln(100f)).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LPF",
                        color = amberAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(34.dp)
                    )
                    Slider(
                        value = lpfNorm,
                        onValueChange = { t ->
                            val raw = 200f * 100f.pow(t.coerceIn(0f, 1f))
                            lpfFreq = raw.coerceIn(max(200f, hpfFreq * 1.18f), 20000f)
                            pushParamsToNative()
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = amberAccent,
                            activeTrackColor = amberAccent,
                            inactiveTrackColor = Color(0xFF1F2937)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adp_slider_lpf")
                    )
                    Text(
                        text = "${formatHzLabel(lpfFreq)}Hz",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(56.dp)
                    )
                }
            }
        }

        // ============================================================
        // 5. MID / SIDE MATRIX CARD
        // ============================================================
        Surface(
            color = glassSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MID / SIDE MATRIX",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (msEnabled) "Separação M/S + Tame independente no Side" else "Modo Stereo Link (L/R)",
                            color = Color(0xFF64748B),
                            fontSize = 10.sp
                        )
                    }
                    Surface(
                        color = if (msEnabled) cyanAccent.copy(alpha = 0.18f) else Color(0xFF171E2B),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (msEnabled) cyanAccent else Color(0xFF2D394D)),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("adp_ms_toggle")
                            .clickable {
                                msEnabled = !msEnabled
                                pushParamsToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = if (msEnabled) "M/S ON" else "M/S OFF",
                                color = if (msEnabled) cyanAccent else Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // Side Width Slider (0 .. 200%) + Psychoacoustic Stereo Lab Gear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "WIDTH",
                        color = cyanAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(56.dp)
                    )
                    AdpUnlockedHorizontalFader(
                        value = sideWidth,
                        minVal = 0f,
                        maxVal = 2f,
                        defaultVal = 1.0f,
                        accentColor = cyanAccent,
                        testTag = "adp_slider_side_width",
                        contentDesc = "Largura estéreo Side ${(sideWidth * 100f).roundToInt()} por cento",
                        onValueChange = { v ->
                            sideWidth = v.coerceIn(0f, 2f)
                            pushParamsToNative()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(sideWidth * 100f).roundToInt()}%",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(42.dp)
                    )
                    val gearHighlighted = stereoMode != 0 || spreadProfile != 0 || monoCompatEnabled
                    IconButton(
                        onClick = {
                            showStereoLabDialog = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (gearHighlighted) cyanAccent.copy(alpha = 0.16f) else Color(0xFF171E2B)
                            )
                            .border(
                                1.dp,
                                if (gearHighlighted) cyanAccent else Color(0xFF2D394D),
                                RoundedCornerShape(10.dp)
                            )
                            .testTag("adp_stereo_lab_gear")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Laboratório psicoacústico de estéreo e monocompatibilidade",
                            tint = if (gearHighlighted) cyanAccent else Color(0xFFCBD5E1),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Side Tame Factor Slider (0 .. 100%)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SIDE TAME",
                        color = amberAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(68.dp)
                    )
                    Slider(
                        value = sideTameFactor,
                        onValueChange = { v ->
                            sideTameFactor = v.coerceIn(0f, 1f)
                            pushParamsToNative()
                        },
                        enabled = msEnabled,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = amberAccent,
                            activeTrackColor = amberAccent,
                            inactiveTrackColor = Color(0xFF1F2937)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adp_slider_side_tame")
                    )
                    Text(
                        text = "${(sideTameFactor * 100f).roundToInt()}%",
                        color = if (msEnabled) Color(0xFFE2E8F0) else Color(0xFF64748B),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(48.dp)
                    )
                }

                // Live Stereo Mode + Correlation Status Strip
                val phaseAlert = stereoCorr < 0.05f
                val phaseWarn = stereoCorr < 0.22f
                val corrColor = when {
                    phaseAlert -> Color(0xFFFF5252)
                    phaseWarn -> amberAccent
                    else -> emeraldAccent
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0A0E16))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${AdpStereoModeLabels.getOrElse(stereoMode) { "M/S" }} · ${AdpSpreadProfileLabels.getOrElse(spreadProfile) { "Full" }}",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (monoCompatEnabled) {
                            Text(
                                text = if (monoGuardAmount > 0.03f) "GUARD -${(monoGuardAmount * 100f).roundToInt()}%" else "MONO SAFE",
                                color = if (monoGuardAmount > 0.03f) amberAccent else cyanAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            text = if (phaseAlert) {
                                "CORR ${String.format("%+.2f", stereoCorr)} FASE!"
                            } else {
                                "CORR ${String.format("%+.2f", stereoCorr)}"
                            },
                            color = corrColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.testTag("adp_stereo_corr_readout")
                        )
                    }
                }
            }
        }

        // ============================================================
        // 6. REFERENCE CALIBRATION PROFILES CARD
        // ============================================================
        Surface(
            color = glassSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, glassBorder),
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
                        text = "CALIBRAÇÃO DE REFERÊNCIA",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = AdpCalibrationLabels.getOrElse(calibrationId) { "Off" },
                        color = if (calibrationId == 0) Color(0xFF64748B) else emeraldAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(AdpCalibrationLabels) { idx, label ->
                        val selected = idx == calibrationId
                        Surface(
                            color = if (selected) emeraldAccent.copy(alpha = 0.18f) else Color(0xFF171E2B),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) emeraldAccent else Color(0xFF2D394D)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("adp_cal_pill_$idx")
                                .clickable {
                                    calibrationId = idx
                                    pushParamsToNative()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) emeraldAccent else Color(0xFFCBD5E1),
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CAL MIX",
                        color = emeraldAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(68.dp)
                    )
                    Slider(
                        value = calibrationMix,
                        onValueChange = { v ->
                            calibrationMix = v.coerceIn(0f, 1f)
                            pushParamsToNative()
                        },
                        enabled = calibrationId != 0,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = emeraldAccent,
                            activeTrackColor = emeraldAccent,
                            inactiveTrackColor = Color(0xFF1F2937)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adp_slider_cal_mix")
                    )
                    Text(
                        text = "${(calibrationMix * 100f).roundToInt()}%",
                        color = if (calibrationId != 0) Color(0xFFE2E8F0) else Color(0xFF64748B),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(48.dp)
                    )
                }
            }
        }

        // ============================================================
        // 7. OUTPUT BRICKWALL LIMITER CARD
        // ============================================================
        val limiterColor = Color(0xFFFF7043)
        Surface(
            color = glassSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "BRICKWALL LIMITER DE SAÍDA",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        val grDisplay = if (limiterEnabled) {
                            String.format("GR: %.1f dB", if (limiterGrDb < -0.05f) limiterGrDb else 0.0f)
                        } else {
                            "GR: BYPASS"
                        }
                        Text(
                            text = grDisplay,
                            color = if (limiterEnabled && limiterGrDb < -0.1f) limiterColor else Color(0xFF64748B),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.testTag("adp_limiter_gr_readout")
                        )
                    }
                    Surface(
                        color = if (limiterEnabled) limiterColor.copy(alpha = 0.18f) else Color(0xFF171E2B),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (limiterEnabled) limiterColor else Color(0xFF2D394D)),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 76.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("adp_limiter_toggle")
                            .clickable {
                                limiterEnabled = !limiterEnabled
                                pushParamsToNative()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = if (limiterEnabled) "LIMIT ON" else "LIMIT OFF",
                                color = if (limiterEnabled) limiterColor else Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // Ceiling dBFS Slider (-6.0 .. 0.0 dBFS)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CEILING",
                        color = limiterColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(68.dp)
                    )
                    Slider(
                        value = ceilingDb,
                        onValueChange = { v ->
                            ceilingDb = v.coerceIn(-6f, 0f)
                            pushParamsToNative()
                        },
                        enabled = limiterEnabled,
                        valueRange = -6f..0f,
                        colors = SliderDefaults.colors(
                            thumbColor = limiterColor,
                            activeTrackColor = limiterColor,
                            inactiveTrackColor = Color(0xFF1F2937)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adp_slider_ceiling")
                    )
                    Text(
                        text = String.format("%.1fdB", ceilingDb),
                        color = if (limiterEnabled) Color(0xFFE2E8F0) else Color(0xFF64748B),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(52.dp)
                    )
                }

                // Limiter Release Slider (10 .. 300 ms)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RELEASE",
                        color = cyanAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(68.dp)
                    )
                    Slider(
                        value = limiterReleaseMs,
                        onValueChange = { v ->
                            limiterReleaseMs = v.coerceIn(10f, 300f)
                            pushParamsToNative()
                        },
                        enabled = limiterEnabled,
                        valueRange = 10f..300f,
                        colors = SliderDefaults.colors(
                            thumbColor = cyanAccent,
                            activeTrackColor = cyanAccent,
                            inactiveTrackColor = Color(0xFF1F2937)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adp_slider_lim_release")
                    )
                    Text(
                        text = "${limiterReleaseMs.roundToInt()}ms",
                        color = if (limiterEnabled) Color(0xFFE2E8F0) else Color(0xFF64748B),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(52.dp)
                    )
                }
            }
        }

        if (showStereoLabDialog) {
            AdpStereoLabDialog(
                stereoMode = stereoMode,
                spreadProfile = spreadProfile,
                monoCompatEnabled = monoCompatEnabled,
                stereoCorr = stereoCorr,
                effectiveWidth = effectiveWidth,
                monoGuardAmount = monoGuardAmount,
                onSelectStereoMode = { mode ->
                    stereoMode = mode
                    pushParamsToNative()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onSelectSpreadProfile = { profile ->
                    spreadProfile = profile
                    pushParamsToNative()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onToggleMonoCompat = { enabled ->
                    monoCompatEnabled = enabled
                    pushParamsToNative()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onDismiss = { showStereoLabDialog = false }
            )
        }
    }
}

@Composable
private fun AdpStereoLabDialog(
    stereoMode: Int,
    spreadProfile: Int,
    monoCompatEnabled: Boolean,
    stereoCorr: Float,
    effectiveWidth: Float,
    monoGuardAmount: Float,
    onSelectStereoMode: (Int) -> Unit,
    onSelectSpreadProfile: (Int) -> Unit,
    onToggleMonoCompat: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val cyanAccent = Color(0xFF00E5FF)
    val amberAccent = Color(0xFFFFCA28)
    val emeraldAccent = Color(0xFF00E676)
    val dangerAccent = Color(0xFFFF5252)

    val phaseCancel = stereoCorr < 0.05f
    val phaseWarn = stereoCorr < 0.22f
    val corrColor = when {
        phaseCancel -> dangerAccent
        phaseWarn -> amberAccent
        else -> emeraldAccent
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF0D131F),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0xFF283448)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adp_stereo_lab_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LAB PSICOACÚSTICO ESTÉREO",
                            color = Color(0xFFF8FAFC),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            text = "Abertura dinâmica integrada ao EQ adaptativo",
                            color = Color(0xFF64748B),
                            fontSize = 10.sp
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("adp_stereo_lab_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar laboratório estéreo",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }

                // 1. Tipo de Estéreo (Psicoacústico)
                Text(
                    text = "TIPO DE ESTÉREO",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (rowIdx in 0..1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (colIdx in 0..1) {
                                val modeIdx = rowIdx * 2 + colIdx
                                val selected = stereoMode == modeIdx
                                Surface(
                                    color = if (selected) cyanAccent.copy(alpha = 0.16f) else Color(0xFF141C2B),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) cyanAccent else Color(0xFF263348)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .testTag("adp_stereo_mode_$modeIdx")
                                        .clickable { onSelectStereoMode(modeIdx) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = AdpStereoModeLabels[modeIdx],
                                            color = if (selected) cyanAccent else Color(0xFFE2E8F0),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = AdpStereoModeDescriptions[modeIdx],
                                            color = Color(0xFF64748B),
                                            fontSize = 9.sp,
                                            lineHeight = 11.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Tipo de Abertura (Recorte de Banda)
                Text(
                    text = "TIPO DE ABERTURA (BANDA)",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdpSpreadProfileLabels.forEachIndexed { idx, label ->
                        val selected = spreadProfile == idx
                        Surface(
                            color = if (selected) amberAccent.copy(alpha = 0.18f) else Color(0xFF141C2B),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selected) amberAccent else Color(0xFF263348)),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("adp_spread_profile_$idx")
                                .clickable { onSelectSpreadProfile(idx) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) amberAccent else Color(0xFFCBD5E1),
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 3. Monocompatibilidade + Medidor de Correlação de Fase
                Surface(
                    color = Color(0xFF090D15),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (phaseCancel) dangerAccent.copy(alpha = 0.65f) else Color(0xFF222E42)),
                    modifier = Modifier.fillMaxWidth()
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = if (monoCompatEnabled) emeraldAccent else Color(0xFF64748B),
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "MONOCOMPATIBILIDADE",
                                        color = Color(0xFFF1F5F9),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Protege contra cancelamento de fase em mono",
                                        color = Color(0xFF64748B),
                                        fontSize = 9.sp
                                    )
                                }
                            }
                            Switch(
                                checked = monoCompatEnabled,
                                onCheckedChange = onToggleMonoCompat,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = emeraldAccent,
                                    uncheckedThumbColor = Color(0xFF94A3B8),
                                    uncheckedTrackColor = Color(0xFF1E293B)
                                ),
                                modifier = Modifier.testTag("adp_mono_compat_toggle")
                            )
                        }

                        // Correlation Gauge (-1.0 .. +1.0)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    phaseCancel -> "CANCELAMENTO DE FASE!"
                                    phaseWarn -> "ATENÇÃO: CORRELAÇÃO BAIXA"
                                    else -> "FASE COERENTE · MONO OK"
                                },
                                color = corrColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "${String.format("%+.2f", stereoCorr)} · ${(effectiveWidth * 100f).roundToInt()}%",
                                color = Color(0xFFE2E8F0),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                        ) {
                            val h = size.height
                            val w = size.width
                            val barH = 8.dp.toPx()
                            val top = (h - barH) * 0.5f

                            drawRoundRect(
                                color = Color(0xFF171E2B),
                                topLeft = Offset(0f, top),
                                size = Size(w, barH),
                                cornerRadius = CornerRadius(barH * 0.5f)
                            )
                            // Danger zone (< 0.0 -> left half)
                            drawRoundRect(
                                color = dangerAccent.copy(alpha = 0.22f),
                                topLeft = Offset(0f, top),
                                size = Size(w * 0.5f, barH),
                                cornerRadius = CornerRadius(barH * 0.5f)
                            )
                            // Center tick (0.0)
                            drawLine(
                                color = Color(0xFF64748B),
                                start = Offset(w * 0.5f, 1f),
                                end = Offset(w * 0.5f, h - 1f),
                                strokeWidth = 2f
                            )
                            // Marker needle
                            val normCorr = ((stereoCorr + 1f) * 0.5f).coerceIn(0f, 1f)
                            val markerX = normCorr * w
                            val fillStart = min(w * 0.5f, markerX)
                            val fillW = abs(markerX - w * 0.5f)
                            if (fillW > 1f) {
                                drawRect(
                                    color = corrColor.copy(alpha = 0.7f),
                                    topLeft = Offset(fillStart, top),
                                    size = Size(fillW, barH)
                                )
                            }
                            drawCircle(
                                color = Color.White,
                                radius = 6.dp.toPx(),
                                center = Offset(markerX, h * 0.5f)
                            )
                            drawCircle(
                                color = corrColor,
                                radius = 3.5.dp.toPx(),
                                center = Offset(markerX, h * 0.5f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("-1.0 FASE", color = dangerAccent.copy(alpha = 0.8f), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                            Text("0.0 WIDE", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                            Text("+1.0 MONO", color = emeraldAccent.copy(alpha = 0.8f), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                        }

                        if (monoCompatEnabled && monoGuardAmount > 0.02f) {
                            Text(
                                text = "Mono Guard atuando: reduzindo abertura excedente em ${(monoGuardAmount * 100f).roundToInt()}%",
                                color = amberAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdpUnlockedHorizontalFader(
    value: Float,
    minVal: Float,
    maxVal: Float,
    defaultVal: Float,
    accentColor: Color,
    testTag: String,
    contentDesc: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val latestOnChange by rememberUpdatedState(onValueChange)
    val norm = ((value - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
            .semantics { contentDescription = contentDesc }
            .pointerInput(minVal, maxVal, defaultVal) {
                var lastTapMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    down.consume()
                    val downPos = down.position
                    var maxTravel = 0f
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    var current = (minVal + (downPos.x / widthPx).coerceIn(0f, 1f) * (maxVal - minVal))
                    if (abs(current - defaultVal) < 0.035f) current = defaultVal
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

                        var nextVal = minVal + (change.position.x / widthPx).coerceIn(0f, 1f) * (maxVal - minVal)
                        if (abs(nextVal - defaultVal) < 0.03f) nextVal = defaultVal
                        current = nextVal.coerceIn(minVal, maxVal)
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
                color = Color(0xFF1F2937),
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
            // Center tick for 100% (1.0f)
            val defNorm = ((defaultVal - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
            val defX = padX + usableW * defNorm
            drawLine(
                color = Color(0xFF94A3B8),
                start = Offset(defX, cy - 8.dp.toPx()),
                end = Offset(defX, cy + 8.dp.toPx()),
                strokeWidth = 1.5.dp.toPx()
            )
            drawCircle(
                color = Color.White,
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
}

@Composable
private fun AdpRotaryKnob(
    label: String,
    value: Float,
    minVal: Float,
    maxVal: Float,
    defaultVal: Float,
    bipolar: Boolean,
    accentColor: Color,
    valueFormatter: (Float) -> String,
    testTag: String,
    knobSize: Dp = 56.dp,
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val currentValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val norm = ((value - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.width(74.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(knobSize)
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag(testTag)
                .semantics { contentDescription = "$label ${valueFormatter(value)}" }
                .pointerInput(minVal, maxVal, defaultVal) {
                    var lastTapMs = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        val downPos = down.position
                        var lastY = downPos.y
                        var maxTravel = 0f
                        var current = currentValue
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
                                val deltaNorm = -dy / 200f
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
                val strokeW = 4.dp.toPx()
                val inset = strokeW * 0.7f
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val arcTopLeft = Offset(inset, inset)

                // Track arc (135 deg to 405 deg = 270 deg sweep)
                drawArc(
                    color = Color(0xFF1E2736),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Active arc
                if (bipolar) {
                    val centerNorm = (0f - minVal) / (maxVal - minVal)
                    val sweep = (norm - centerNorm) * 270f
                    drawArc(
                        color = accentColor,
                        startAngle = 135f + centerNorm * 270f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                } else {
                    drawArc(
                        color = accentColor,
                        startAngle = 135f,
                        sweepAngle = norm * 270f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }

                // Inner metallic cap
                val capRadius = size.minDimension * 0.34f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF283244), Color(0xFF131823)),
                        center = Offset(center.x - capRadius * 0.25f, center.y - capRadius * 0.25f),
                        radius = capRadius * 1.4f
                    ),
                    radius = capRadius,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF39465E),
                    radius = capRadius,
                    center = center,
                    style = Stroke(width = 1.2f)
                )

                // Indicator pointer line
                val angleRad = Math.toRadians((135f + norm * 270f).toDouble())
                val pStart = Offset(
                    center.x + (cos(angleRad) * capRadius * 0.32f).toFloat(),
                    center.y + (sin(angleRad) * capRadius * 0.32f).toFloat()
                )
                val pEnd = Offset(
                    center.x + (cos(angleRad) * capRadius * 0.85f).toFloat(),
                    center.y + (sin(angleRad) * capRadius * 0.85f).toFloat()
                )
                drawLine(
                    color = accentColor,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round
                )
            }
        }

        Text(
            text = label,
            color = Color(0xFFCBD5E1),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            maxLines = 1
        )
        Text(
            text = valueFormatter(value),
            color = accentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}
