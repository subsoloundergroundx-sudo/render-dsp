package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.util.AudioProfileExtractor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * V3 EXPECTRAL - Prismatic Spectral Dynamics Processor
 * Inspired by DSM V3 Architecture.
 * Touch-First Pro Audio Mobile Interface with:
 * - FFT Window Resolution Settings Gear (2048, 4096, 8192, 16384)
 * - 8x Oversampling Engine (Render / High-Precision Mode)
 * - Manual Continuous Target Recording (Start / Stop & Freeze)
 * - Psychoacoustic Spectrum Mapping with offline MP3/WAV/FLAC extractor
 * - Linkwitz-Riley 4th Order (LR4) 3-band Crossover Network
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrismaticDynControls(
    module: DspModuleState? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params

    var cBypass by remember(stateKey, module?.bypassed) { mutableStateOf(module?.bypassed ?: false) }
    var cThresholdDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("thresh") ?: -10.0f) }
    var cRatio by remember(stateKey) { mutableFloatStateOf(pMap?.get("ratio") ?: 2.5f) }
    var cAttackMs by remember(stateKey) { mutableFloatStateOf(pMap?.get("attack") ?: 10.0f) }
    var cReleaseMs by remember(stateKey) { mutableFloatStateOf(pMap?.get("release") ?: 80.0f) }
    var cKneeDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("knee") ?: 4.0f) }
    var cMix by remember(stateKey) { mutableFloatStateOf(pMap?.get("mix") ?: 1.0f) }
    var cLimiterDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("limiterDb") ?: 0.0f) }
    var cLimiterOn by remember(stateKey) { mutableStateOf((pMap?.get("limiterOn") ?: 1f) > 0.5f) }
    var cOutputGainDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("outputGainDb") ?: 0.0f) }
    var cLfTiming by remember(stateKey) { mutableFloatStateOf(pMap?.get("lfTiming") ?: 0.0f) }
    var cHfTiming by remember(stateKey) { mutableFloatStateOf(pMap?.get("hfTiming") ?: 0.0f) }
    var cMode by remember(stateKey) { mutableIntStateOf((pMap?.get("mode") ?: 0f).toInt()) }
    var cSidechainMode by remember(stateKey) { mutableIntStateOf((pMap?.get("scMode") ?: 0f).toInt()) }
    var cLowMidCross by remember(stateKey) { mutableFloatStateOf(pMap?.get("lowMidCrossover") ?: 250.0f) }
    var cLowThreshOffset by remember(stateKey) { mutableFloatStateOf(pMap?.get("lowThreshOffset") ?: 0.0f) }
    var cLowQ by remember(stateKey) { mutableFloatStateOf(pMap?.get("lowQ") ?: 0.707f) }
    var cLowActive by remember(stateKey) { mutableStateOf((pMap?.get("lowActive") ?: 1f) > 0.5f) }
    var cMidHighCross by remember(stateKey) { mutableFloatStateOf(pMap?.get("midHighCrossover") ?: 4000.0f) }
    var cMidThreshOffset by remember(stateKey) { mutableFloatStateOf(pMap?.get("midThreshOffset") ?: 0.0f) }
    var cMidQ by remember(stateKey) { mutableFloatStateOf(pMap?.get("midQ") ?: 0.707f) }
    var cMidActive by remember(stateKey) { mutableStateOf((pMap?.get("midActive") ?: 1f) > 0.5f) }
    var cHighFreq by remember(stateKey) { mutableFloatStateOf(pMap?.get("highFreq") ?: 8000.0f) }
    var cHighThreshOffset by remember(stateKey) { mutableFloatStateOf(pMap?.get("highThreshOffset") ?: 0.0f) }
    var cHighQ by remember(stateKey) { mutableFloatStateOf(pMap?.get("highQ") ?: 0.707f) }
    var cHighActive by remember(stateKey) { mutableStateOf((pMap?.get("highActive") ?: 1f) > 0.5f) }
    var cZeroLatency by remember(stateKey) { mutableStateOf((pMap?.get("zeroLat") ?: 0f) > 0.5f) }
    var cFftResolution by remember(stateKey) { mutableIntStateOf((pMap?.get("fftRes") ?: 2048f).toInt()) }
    var cOversampling by remember(stateKey) { mutableStateOf((pMap?.get("oversample") ?: 0f) > 0.5f) }
    var cContinuousCapturing by remember(stateKey) { mutableStateOf((pMap?.get("capturing") ?: 0f) > 0.5f) }

    val curBypass = if (isClone) cBypass else AppState.prismaticBypass
    val curThresholdDb = if (isClone) cThresholdDb else AppState.v3ThresholdDb
    val curRatio = if (isClone) cRatio else AppState.v3Ratio
    val curAttackMs = if (isClone) cAttackMs else AppState.v3AttackMs
    val curReleaseMs = if (isClone) cReleaseMs else AppState.v3ReleaseMs
    val curKneeDb = if (isClone) cKneeDb else AppState.v3KneeDb
    val curMix = if (isClone) cMix else AppState.prismaticMix
    val curLimiterDb = if (isClone) cLimiterDb else AppState.v3LimiterDb
    val curLimiterOn = if (isClone) cLimiterOn else AppState.v3LimiterOn
    val curOutputGainDb = if (isClone) cOutputGainDb else AppState.prismaticOutputGainDb
    val curLfTiming = if (isClone) cLfTiming else AppState.v3LfTiming
    val curHfTiming = if (isClone) cHfTiming else AppState.v3HfTiming
    val curMode = if (isClone) cMode else AppState.v3Mode
    val curSidechainMode = if (isClone) cSidechainMode else AppState.v3SidechainMode
    val curLowMidCross = if (isClone) cLowMidCross else AppState.prismaticLowMidCrossover
    val curLowThreshOffset = if (isClone) cLowThreshOffset else AppState.v3LowThreshOffsetDb
    val curLowQ = if (isClone) cLowQ else AppState.v3LowQ
    val curLowActive = if (isClone) cLowActive else AppState.v3LowActive
    val curMidHighCross = if (isClone) cMidHighCross else AppState.prismaticMidHighCrossover
    val curMidThreshOffset = if (isClone) cMidThreshOffset else AppState.v3MidThreshOffsetDb
    val curMidQ = if (isClone) cMidQ else AppState.v3MidQ
    val curMidActive = if (isClone) cMidActive else AppState.v3MidActive
    val curHighFreq = if (isClone) cHighFreq else AppState.v3HighFreq
    val curHighThreshOffset = if (isClone) cHighThreshOffset else AppState.v3HighThreshOffsetDb
    val curHighQ = if (isClone) cHighQ else AppState.v3HighQ
    val curHighActive = if (isClone) cHighActive else AppState.v3HighActive
    val curZeroLatency = if (isClone) cZeroLatency else AppState.v3ZeroLatency
    val curFftResolution = if (isClone) cFftResolution else AppState.v3FftResolution
    val curOversampling = if (isClone) cOversampling else AppState.v3Oversampling
    val curContinuousCapturing = if (isClone) cContinuousCapturing else AppState.v3ContinuousCapturing

    val numBins = 256
    var currentMags by remember(stateKey) { mutableStateOf(FloatArray(numBins)) }
    var targetProfile by remember(stateKey) { mutableStateOf(FloatArray(numBins)) }
    var gainCurve by remember(stateKey) { mutableStateOf(FloatArray(numBins)) }
    var telemetry by remember(stateKey) { mutableStateOf(FloatArray(6)) } // [Low GR, Mid GR, High GR, In, Out, Capturing]

    var isDecodingFile by remember(stateKey) { mutableStateOf(false) }
    var showPresetDialog by remember(stateKey) { mutableStateOf(false) }
    var showDspSettingsDialog by remember(stateKey) { mutableStateOf(false) }

    // Canvas zoom & pan gestures
    var zoomScale by remember(stateKey) { mutableFloatStateOf(1.0f) }
    var panOffsetX by remember(stateKey) { mutableFloatStateOf(0.0f) }

    // Touch editing mode for the Yellow Target Profile
    var isTouchSculptingTarget by remember(stateKey) { mutableStateOf(false) }

    val recAlpha = if (curContinuousCapturing) {
        val infiniteTransition = rememberInfiniteTransition(label = "RecBlink")
        infiniteTransition.animateFloat(
            initialValue = 0.2f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(600),
                repeatMode = RepeatMode.Reverse
            ),
            label = "RecAlpha"
        ).value
    } else {
        0.4f
    }

    // Sync all DSP parameters to native engine
    fun syncDsp() {
        val bp = if (isClone) cBypass else AppState.prismaticBypass
        val tDb = if (isClone) cThresholdDb else AppState.v3ThresholdDb
        val rat = if (isClone) cRatio else AppState.v3Ratio
        val atk = if (isClone) cAttackMs else AppState.v3AttackMs
        val rel = if (isClone) cReleaseMs else AppState.v3ReleaseMs
        val kn = if (isClone) cKneeDb else AppState.v3KneeDb
        val mx = if (isClone) cMix else AppState.prismaticMix
        val lDb = if (isClone) cLimiterDb else AppState.v3LimiterDb
        val lOn = if (isClone) cLimiterOn else AppState.v3LimiterOn
        val outG = if (isClone) cOutputGainDb else AppState.prismaticOutputGainDb
        val lf = if (isClone) cLfTiming else AppState.v3LfTiming
        val hf = if (isClone) cHfTiming else AppState.v3HfTiming
        val md = if (isClone) cMode else AppState.v3Mode
        val sc = if (isClone) cSidechainMode else AppState.v3SidechainMode
        val lm = if (isClone) cLowMidCross else AppState.prismaticLowMidCrossover
        val lOff = if (isClone) cLowThreshOffset else AppState.v3LowThreshOffsetDb
        val lQ = if (isClone) cLowQ else AppState.v3LowQ
        val lAct = if (isClone) cLowActive else AppState.v3LowActive
        val mh = if (isClone) cMidHighCross else AppState.prismaticMidHighCrossover
        val mOff = if (isClone) cMidThreshOffset else AppState.v3MidThreshOffsetDb
        val mQ = if (isClone) cMidQ else AppState.v3MidQ
        val mAct = if (isClone) cMidActive else AppState.v3MidActive
        val hF = if (isClone) cHighFreq else AppState.v3HighFreq
        val hOff = if (isClone) cHighThreshOffset else AppState.v3HighThreshOffsetDb
        val hQ = if (isClone) cHighQ else AppState.v3HighQ
        val hAct = if (isClone) cHighActive else AppState.v3HighActive
        val zl = if (isClone) cZeroLatency else AppState.v3ZeroLatency
        val fftR = if (isClone) cFftResolution else AppState.v3FftResolution
        val os = if (isClone) cOversampling else AppState.v3Oversampling
        val cap = if (isClone) cContinuousCapturing else AppState.v3ContinuousCapturing

        DspNative.withInstance(13, slotId) {
            DspNative.setPrismaticBypass(bp)
            DspNative.setPrismaticGlobalParams(tDb, rat, atk, rel, kn, mx, lDb, lOn, outG, lf, hf, md, sc)
            DspNative.setPrismaticBandFilter(0, lm, lOff, lQ, lAct)
            DspNative.setPrismaticBandFilter(1, mh, mOff, mQ, mAct)
            DspNative.setPrismaticBandFilter(2, hF, hOff, hQ, hAct)
            DspNative.setPrismaticZeroLatency(zl)
            DspNative.setPrismaticFFTResolution(fftR)
            DspNative.setPrismaticOversampleFactor(if (os) 8 else 1)
            DspNative.setPrismaticContinuousCapture(cap)
        }
    }

    // Initial sync
    LaunchedEffect(stateKey) {
        syncDsp()
    }

    // Pre-allocated ping-pong buffers (zero per-frame heap allocation)
    val curPool = remember(stateKey) { arrayOf(FloatArray(numBins), FloatArray(numBins)) }
    val tgtPool = remember(stateKey) { arrayOf(FloatArray(numBins), FloatArray(numBins)) }
    val gnPool = remember(stateKey) { arrayOf(FloatArray(numBins), FloatArray(numBins)) }
    val telePool = remember(stateKey) { arrayOf(FloatArray(6), FloatArray(6)) }

    // Realtime telemetry loop gated on playback/capture
    LaunchedEffect(stateKey, AppState.isAudioPlaying, curBypass, curContinuousCapturing) {
        var idx = 0
        // Always pull once on mount/change so target profile stays visible when paused
        DspNative.withInstance(13, slotId) {
            DspNative.getPrismaticSpectrumData(curPool[idx], tgtPool[idx], gnPool[idx])
            DspNative.getPrismaticTelemetry(telePool[idx])
        }
        currentMags = curPool[idx]
        if (!isTouchSculptingTarget) {
            targetProfile = tgtPool[idx]
        }
        gainCurve = gnPool[idx]
        telemetry = telePool[idx]

        if (!AppState.isAudioPlaying && !curContinuousCapturing) return@LaunchedEffect

        while (true) {
            delay(33) // ~30 FPS
            idx = 1 - idx
            DspNative.withInstance(13, slotId) {
                DspNative.getPrismaticSpectrumData(curPool[idx], tgtPool[idx], gnPool[idx])
                DspNative.getPrismaticTelemetry(telePool[idx])
            }
            currentMags = curPool[idx]
            if (!isTouchSculptingTarget) {
                targetProfile = tgtPool[idx]
            }
            gainCurve = gnPool[idx]
            telemetry = telePool[idx]
        }
    }

    // Audio file picker for local reference profiling (MP3, WAV, FLAC, AAC)
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isDecodingFile = true
            coroutineScope.launch {
                try {
                    val extractedProfile = AudioProfileExtractor.extractProfileFromFile(context, uri)
                    targetProfile = extractedProfile
                    DspNative.withInstance(13, slotId) {
                        DspNative.setPrismaticTargetProfile(extractedProfile)
                    }
                    Toast.makeText(context, "Target Spectrum successfully profiled from file!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Failed to analyze audio: ${e.message}", Toast.LENGTH_SHORT).show()
                } finally {
                    isDecodingFile = false
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
            .verticalScroll(scrollState)
            .padding(12.dp)
    ) {
        // ============================================================================
        // SECTION A: TOP BAR & CONTROLS (WITH SETTINGS GEAR & PRESETS)
        // ============================================================================
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF12151C),
            border = BorderStroke(1.dp, Color(0xFF232834))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(if (curBypass) Color(0xFFEF4444) else Color(0xFF00E5FF))
                                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isClone) "V3 expectral #${slotId + 1}" else "V3 expectral",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.5.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = if (curOversampling) Color(0xFFFF9100).copy(alpha = 0.15f) else Color(0xFF00E5FF).copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (curOversampling) Color(0xFFFF9100).copy(alpha = 0.6f) else Color(0xFF00E5FF).copy(alpha = 0.4f)
                                    )
                                ) {
                                    Text(
                                        text = if (curOversampling) "8x OVERSAMPLE" else "DSM LR4",
                                        color = if (curOversampling) Color(0xFFFF9100) else Color(0xFF00E5FF),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "PRISMATIC SPECTRAL DYNAMICS • FFT $curFftResolution BINS",
                                color = Color(0xFF64748B),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Settings Gear (FFT Resolution & 8x Oversampling)
                        IconButton(
                            onClick = {
                                showDspSettingsDialog = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1E293B))
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = if (curOversampling) Color(0xFFFF9100) else Color(0xFF00E5FF),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Presets Button
                        OutlinedButton(
                            onClick = { showPresetDialog = true },
                            modifier = Modifier.height(30.dp),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            border = BorderStroke(1.dp, Color(0xFF334155))
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Presets", tint = Color(0xFF94A3B8), modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PRESETS", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color.White)
                        }

                        // Bypass Toggle
                        OutlinedButton(
                            onClick = {
                                val next = !curBypass
                                if (isClone) {
                                    cBypass = next
                                    module.bypassed = next
                                } else {
                                    AppState.prismaticBypass = next
                                    module?.bypassed = next
                                }
                                DspNative.withInstance(13, slotId) {
                                    DspNative.setPrismaticBypass(next)
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            modifier = Modifier.height(30.dp),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            border = BorderStroke(
                                1.dp,
                                if (curBypass) Color(0xFFFF5252) else Color(0xFF00E5FF).copy(alpha = 0.5f)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (curBypass) Color(0xFFFF5252).copy(alpha = 0.15f) else Color.Transparent
                            )
                        ) {
                            Text(
                                text = if (curBypass) "BYPASS" else "ON",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (curBypass) Color(0xFFFF5252) else Color(0xFF00E5FF)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Mode Selector [Compress, Expand, Freeze] & Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mode Selector
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF080D18))
                            .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(6.dp))
                            .padding(2.dp)
                    ) {
                        val modes = listOf("COMPRESS", "EXPAND", "FREEZE")
                        modes.forEachIndexed { idx, label ->
                            val isSelected = curMode == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (isSelected) {
                                            if (idx == 0) Color(0xFF00E5FF) else if (idx == 1) Color(0xFF00E676) else Color(0xFFFFD600)
                                        } else Color.Transparent
                                    )
                                    .clickable {
                                        if (isClone) {
                                            cMode = idx
                                            pMap?.put("mode", idx.toFloat())
                                        } else {
                                            AppState.v3Mode = idx
                                        }
                                        syncDsp()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 9.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (isSelected) Color.Black else Color(0xFF94A3B8)
                                )
                            }
                        }
                    }

                    // Sidechain & Zero Latency Controls
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Sidechain Select (Direct / SC)
                        OutlinedButton(
                            onClick = {
                                val next = if (curSidechainMode == 0) 1 else 0
                                if (isClone) {
                                    cSidechainMode = next
                                    pMap?.put("scMode", next.toFloat())
                                } else {
                                    AppState.v3SidechainMode = next
                                }
                                syncDsp()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            modifier = Modifier.height(28.dp),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            border = BorderStroke(
                                1.dp,
                                if (curSidechainMode == 1) Color(0xFFFF9100) else Color(0xFF334155)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (curSidechainMode == 1) Color(0xFFFF9100).copy(alpha = 0.15f) else Color.Transparent
                            )
                        ) {
                            Text(
                                text = if (curSidechainMode == 1) "SC EXT" else "DIRECT",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (curSidechainMode == 1) Color(0xFFFF9100) else Color(0xFF94A3B8)
                            )
                        }

                        // Zero Latency Toggle
                        OutlinedButton(
                            onClick = {
                                val next = !curZeroLatency
                                if (isClone) {
                                    cZeroLatency = next
                                    pMap?.put("zeroLat", if (next) 1f else 0f)
                                } else {
                                    AppState.v3ZeroLatency = next
                                }
                                syncDsp()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            modifier = Modifier.height(28.dp),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            border = BorderStroke(
                                1.dp,
                                if (curZeroLatency) Color(0xFF00E676) else Color(0xFF334155)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (curZeroLatency) Color(0xFF00E676).copy(alpha = 0.15f) else Color.Transparent
                            )
                        ) {
                            Text(
                                text = if (curZeroLatency) "0-LAT ON" else "LOOKAHEAD",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (curZeroLatency) Color(0xFF00E676) else Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ============================================================================
        // SECTION B: TOUCH SPECTRUM DISPLAY (INTERACTIVE CANVAS)
        // With Manual Continuous Target Recording (START / STOP & FREEZE)
        // Layers: 1) Realtime FFT, 2) Target Profile Curve (Yellow), 3) Descending GR meters
        // ============================================================================
        val isCapturing = telemetry[5] > 0.5f || curContinuousCapturing

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF060910))
                .border(
                    BorderStroke(
                        1.dp,
                        if (isCapturing) Color(0xFFFF5252).copy(alpha = recAlpha) else Color(0xFF1E293B)
                    ),
                    RoundedCornerShape(12.dp)
                )
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        zoomScale = (zoomScale * zoom).coerceIn(1.0f, 4.0f)
                        panOffsetX = (panOffsetX + pan.x).coerceIn(-(zoomScale - 1f) * 600f, 0f)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { isTouchSculptingTarget = true },
                        onDragEnd = {
                            isTouchSculptingTarget = false
                            DspNative.withInstance(13, slotId) {
                                DspNative.setPrismaticTargetProfile(targetProfile)
                            }
                        },
                        onDragCancel = { isTouchSculptingTarget = false }
                    ) { change, _ ->
                        val pos = change.position
                        val fractionX = (pos.x / size.width).coerceIn(0f, 1f)
                        val binIdx = (fractionX * (numBins - 1)).toInt().coerceIn(0, numBins - 1)
                        val fractionY = 1.0f - (pos.y / size.height).coerceIn(0.05f, 0.95f)
                        val newMag = fractionY * 0.7f

                        val radius = 8
                        for (offset in -radius..radius) {
                            val targetIdx = binIdx + offset
                            if (targetIdx in 0 until numBins) {
                                val dist = abs(offset).toFloat() / radius
                                val weight = cos(dist * (Math.PI / 2)).toFloat().pow(2)
                                val currentVal = targetProfile[targetIdx]
                                targetProfile[targetIdx] = (currentVal * (1f - weight) + newMag * weight).coerceIn(0.015f, 1.2f)
                            }
                        }
                        change.consume()
                    }
                }
        ) {
            val gridNorms = remember {
                val denom = log10(20000f / 20f)
                floatArrayOf(100f, 500f, 1000f, 5000f, 10000f).map { freq ->
                    (log10(freq / 20f) / denom).coerceIn(0f, 1f)
                }.toFloatArray()
            }
            val fftFillPath = remember { Path() }
            val fftStrokePath = remember { Path() }
            val targetPath = remember { Path() }
            val gainModPath = remember { Path() }
            val fftFillBrush = remember {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF00E5FF).copy(alpha = 0.35f),
                        Color(0xFF00E5FF).copy(alpha = 0.05f),
                        Color.Transparent
                    )
                )
            }
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp)) {
                val w = size.width
                val h = size.height

                // Frequency grid lines (100Hz, 500Hz, 1kHz, 5kHz, 10kHz)
                for (normLog in gridNorms) {
                    val x = (normLog * zoomScale * w) + panOffsetX
                    if (x in 0f..w) {
                        drawLine(
                            color = Color(0xFF1E293B).copy(alpha = 0.7f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 1f
                        )
                    }
                }

                // Crossover division lines
                val xLowMid = ((log10(curLowMidCross / 20f) / log10(20000f / 20f)).coerceIn(0f, 1f) * zoomScale * w) + panOffsetX
                val xMidHigh = ((log10(curMidHighCross / 20f) / log10(20000f / 20f)).coerceIn(0f, 1f) * zoomScale * w) + panOffsetX

                if (xLowMid in 0f..w) {
                    drawLine(
                        color = Color(0xFF00E5FF).copy(alpha = 0.5f),
                        start = Offset(xLowMid, 0f),
                        end = Offset(xLowMid, h),
                        strokeWidth = 1.5f
                    )
                }
                if (xMidHigh in 0f..w) {
                    drawLine(
                        color = Color(0xFFFF9100).copy(alpha = 0.5f),
                        start = Offset(xMidHigh, 0f),
                        end = Offset(xMidHigh, h),
                        strokeWidth = 1.5f
                    )
                }

                // LAYER 1: Realtime Audio FFT (Gradient fill Cyan/White)
                if (currentMags.isNotEmpty()) {
                    fftFillPath.reset()
                    fftStrokePath.reset()
                    targetPath.reset()
                    gainModPath.reset()

                    fftFillPath.moveTo(panOffsetX, h)

                    val binCount = currentMags.size
                    for (i in 0 until binCount) {
                        val frac = i.toFloat() / (binCount - 1)
                        val x = (frac * zoomScale * w) + panOffsetX

                        val mag = currentMags[i].coerceIn(0f, 1.2f)
                        val yMag = h - (mag * h * 0.85f)

                        val tgt = targetProfile.getOrElse(i) { 0.05f }.coerceIn(0f, 1.2f)
                        val yTgt = h - (tgt * h * 0.85f)

                        val gn = gainCurve.getOrElse(i) { 1.0f }
                        val gnDb = 20f * log10(max(gn, 0.0001f))
                        val yGain = (h * 0.45f) - (gnDb / 18f) * (h * 0.35f)

                        if (i == 0) {
                            fftStrokePath.moveTo(x, yMag)
                            fftFillPath.lineTo(x, yMag)
                            targetPath.moveTo(x, yTgt)
                            gainModPath.moveTo(x, yGain)
                        } else {
                            fftStrokePath.lineTo(x, yMag)
                            fftFillPath.lineTo(x, yMag)
                            targetPath.lineTo(x, yTgt)
                            gainModPath.lineTo(x, yGain)
                        }
                    }

                    fftFillPath.lineTo((zoomScale * w) + panOffsetX, h)
                    fftFillPath.close()

                    drawPath(path = fftFillPath, brush = fftFillBrush)
                    drawPath(fftStrokePath, Color(0xFF00E5FF), style = Stroke(width = 1.8f))

                    // LAYER 2: Target Profile Curve (Solid Yellow, touch-editable)
                    drawPath(targetPath, Color(0xFFFFD600), style = Stroke(width = 2.4f, cap = StrokeCap.Round))

                    // Dynamic Gain Reduction/Correction Curve (Neon Green)
                    drawPath(gainModPath, Color(0xFF00E676), style = Stroke(width = 1.6f))
                }

                // LAYER 3: Descending Gain Reduction Meters at top
                val grLow = telemetry[0].coerceIn(-24f, 0f)
                val grMid = telemetry[1].coerceIn(-24f, 0f)
                val grHigh = telemetry[2].coerceIn(-24f, 0f)

                val grBarH = 6f
                val wLow = xLowMid.coerceIn(0f, w)
                val wMid = (xMidHigh - xLowMid).coerceAtLeast(0f)
                val wHigh = (w - xMidHigh).coerceAtLeast(0f)

                // Low GR top bar
                val lowFrac = (grLow / -18f).coerceIn(0f, 1f)
                drawRect(
                    color = Color(0xFFFF5252).copy(alpha = 0.7f),
                    topLeft = Offset(0f, 0f),
                    size = androidx.compose.ui.geometry.Size(wLow, grBarH * lowFrac * 2.5f)
                )

                // Mid GR top bar
                val midFrac = (grMid / -18f).coerceIn(0f, 1f)
                drawRect(
                    color = Color(0xFFFF5252).copy(alpha = 0.7f),
                    topLeft = Offset(xLowMid.coerceAtLeast(0f), 0f),
                    size = androidx.compose.ui.geometry.Size(wMid, grBarH * midFrac * 2.5f)
                )

                // High GR top bar
                val highFrac = (grHigh / -18f).coerceIn(0f, 1f)
                drawRect(
                    color = Color(0xFFFF5252).copy(alpha = 0.7f),
                    topLeft = Offset(xMidHigh.coerceAtLeast(0f), 0f),
                    size = androidx.compose.ui.geometry.Size(wHigh, grBarH * highFrac * 2.5f)
                )
            }

            // Overlay Legend & Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Legend
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("• LIVE FFT", color = Color(0xFF00E5FF), fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("• TARGET (TOUCH)", color = Color(0xFFFFD600), fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("• GAIN MOD", color = Color(0xFF00E676), fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }

                // Action Buttons: Continuous Capture (REC / STOP), Load Audio Target, Reset
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Manual Continuous Recording Button (Record / Stop)
                    Surface(
                        onClick = {
                            val next = !curContinuousCapturing
                            if (isClone) {
                                cContinuousCapturing = next
                                pMap?.put("capturing", if (next) 1f else 0f)
                            } else {
                                AppState.v3ContinuousCapturing = next
                            }
                            DspNative.withInstance(13, slotId) {
                                DspNative.setPrismaticContinuousCapture(next)
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (!next) {
                                Toast.makeText(context, "Target Spectrum Frozen & Saved!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(4.dp),
                        color = if (curContinuousCapturing) Color(0xFFFF5252).copy(alpha = 0.25f) else Color(0xFF0E1726),
                        border = BorderStroke(
                            1.dp,
                            if (curContinuousCapturing) Color(0xFFFF5252).copy(alpha = recAlpha) else Color(0xFF334155)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (curContinuousCapturing) Color(0xFFFF5252) else Color(0xFF00E5FF))
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (curContinuousCapturing) "STOP & FREEZE" else "REC TARGET",
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (curContinuousCapturing) Color(0xFFFF5252) else Color.White
                            )
                        }
                    }

                    // Load WAV / MP3 / FLAC Audio Target
                    Surface(
                        onClick = {
                            filePickerLauncher.launch("audio/*")
                        },
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFF0E1726),
                        border = BorderStroke(1.dp, Color(0xFF334155))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(11.dp), tint = Color(0xFFFFD600))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (isDecodingFile) "READING..." else "LOAD AUDIO",
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    // Reset Profile
                    IconButton(
                        onClick = {
                            if (isClone) {
                                cContinuousCapturing = false
                                pMap?.put("capturing", 0f)
                            } else {
                                AppState.v3ContinuousCapturing = false
                            }
                            DspNative.withInstance(13, slotId) {
                                DspNative.setPrismaticContinuousCapture(false)
                                DspNative.resetPrismaticTarget()
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = Color(0xFF64748B), modifier = Modifier.size(13.dp))
                    }
                }
            }

            // Bottom indicators: Frequency labels & Zoom indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("20 Hz", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                Text("1 kHz", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                Text("20 kHz", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                Text(
                    text = "${String.format("%.1f", zoomScale)}x ZOOM",
                    color = Color(0xFF00E5FF).copy(alpha = 0.7f),
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ============================================================================
        // SECTION C: GLOBAL DYNAMICS (RESPONSIVE TOUCH FADERS GRID)
        // Controls Threshold, Ratio, Attack, and Release mapped to Oboe DSP backend
        // Followed by Secondary Dynamics: Knee, Dry/Wet, Limiter, and Output Gain
        // ============================================================================
        TouchFadersGrid(
            modifier = Modifier.fillMaxWidth(),
            thresholdDb = curThresholdDb,
            ratio = curRatio,
            attackMs = curAttackMs,
            releaseMs = curReleaseMs,
            writeAppState = !isClone,
            pushGlobalParams = { tDb, r, atk, rel ->
                DspNative.withInstance(13, slotId) {
                    DspNative.setPrismaticGlobalParams(
                        tDb, r, atk, rel,
                        curKneeDb, curMix, curLimiterDb, curLimiterOn, curOutputGainDb,
                        curLfTiming, curHfTiming, curMode, curSidechainMode
                    )
                }
            },
            onThresholdChange = {
                if (isClone) {
                    cThresholdDb = it; pMap?.put("thresh", it)
                } else {
                    AppState.v3ThresholdDb = it
                }
            },
            onRatioChange = {
                if (isClone) {
                    cRatio = it; pMap?.put("ratio", it)
                } else {
                    AppState.v3Ratio = it
                }
            },
            onAttackChange = {
                if (isClone) {
                    cAttackMs = it; pMap?.put("attack", it)
                } else {
                    AppState.v3AttackMs = it
                }
            },
            onReleaseChange = {
                if (isClone) {
                    cReleaseMs = it; pMap?.put("release", it)
                } else {
                    AppState.v3ReleaseMs = it
                }
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Secondary Dynamics Card (Knee, Dry/Wet, Limiter, OutGain)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0C1322),
            border = BorderStroke(1.dp, Color(0xFF1E293B))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SECONDARY DYNAMICS & OUTPUT",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "KNEE • MIX • LIMITER • GAIN",
                        color = Color(0xFF64748B),
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Faders Grid (Row 2: Knee, Dry/Wet, Limiter, OutGain)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 5. Knee [0.0, 24.0] dB
                    TouchFaderColumn(
                        label = "KNEE",
                        value = curKneeDb,
                        valueRange = 0.0f..24.0f,
                        displayValue = "${String.format("%.1f", curKneeDb)} dB",
                        accentColor = Color(0xFF818CF8),
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            if (isClone) { cKneeDb = it; pMap?.put("knee", it) } else AppState.v3KneeDb = it
                            syncDsp()
                        }
                    )

                    // 6. Dry/Wet Mix [0, 100]%
                    TouchFaderColumn(
                        label = "DRY/WET",
                        value = curMix,
                        valueRange = 0.0f..1.0f,
                        displayValue = "${(curMix * 100).toInt()}%",
                        accentColor = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            if (isClone) { cMix = it; pMap?.put("mix", it) } else AppState.prismaticMix = it
                            syncDsp()
                        }
                    )

                    // 7. Peak Guard Limiter [-24.0, 0.0] dBFS + Toggle
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TouchFaderColumn(
                            label = "LIMITER",
                            value = curLimiterDb,
                            valueRange = -24.0f..0.0f,
                            displayValue = "${String.format("%.1f", curLimiterDb)} dB",
                            accentColor = if (curLimiterOn) Color(0xFFFF5252) else Color(0xFF64748B),
                            modifier = Modifier.fillMaxWidth(),
                            onValueChange = {
                                if (isClone) { cLimiterDb = it; pMap?.put("limiterDb", it) } else AppState.v3LimiterDb = it
                                syncDsp()
                            }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            onClick = {
                                val next = !curLimiterOn
                                if (isClone) { cLimiterOn = next; pMap?.put("limiterOn", if (next) 1f else 0f) } else AppState.v3LimiterOn = next
                                syncDsp()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            shape = RoundedCornerShape(4.dp),
                            color = if (curLimiterOn) Color(0xFFFF5252).copy(alpha = 0.2f) else Color(0xFF1E293B),
                            border = BorderStroke(1.dp, if (curLimiterOn) Color(0xFFFF5252) else Color(0xFF334155))
                        ) {
                            Text(
                                text = if (curLimiterOn) "GUARD ON" else "OFF",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (curLimiterOn) Color(0xFFFF5252) else Color(0xFF94A3B8),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // 8. Out Gain [-24.0, 24.0] dB
                    TouchFaderColumn(
                        label = "OUT GAIN",
                        value = curOutputGainDb,
                        valueRange = -24.0f..24.0f,
                        displayValue = "${if (curOutputGainDb >= 0) "+" else ""}${String.format("%.1f", curOutputGainDb)} dB",
                        accentColor = Color(0xFF10B981),
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            if (isClone) { cOutputGainDb = it; pMap?.put("outputGainDb", it) } else AppState.prismaticOutputGainDb = it
                            syncDsp()
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ============================================================================
        // SECTION D: TIMING & BAND FILTERS (INFERIOR)
        // With fluid LF/HF Timing response & Linkwitz-Riley 4th Order 3-band Grid
        // ============================================================================
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0C1322),
            border = BorderStroke(1.dp, Color(0xFF1E293B))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // Global Frequency Timing Envelopes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SPECTRAL TIMING & LR4 CROSSOVERS",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "LINKWITZ-RILEY 24dB/OCT",
                        color = Color(0xFF64748B),
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // LF Timing [-100, +100]%
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("LF TIMING (BASS)", color = Color(0xFF00E5FF), fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Text("${if (curLfTiming >= 0) "+" else ""}${curLfTiming.toInt()}%", color = Color.White, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        TactileHorizontalSlider(
                            value = curLfTiming,
                            onValueChange = {
                                if (isClone) { cLfTiming = it; pMap?.put("lfTiming", it) } else AppState.v3LfTiming = it
                                syncDsp()
                            },
                            valueRange = -100f..100f,
                            accentColor = Color(0xFF00E5FF),
                            isBipolar = true
                        )
                    }

                    // HF Timing [-100, +100]%
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("HF TIMING (TREBLE)", color = Color(0xFFFF9100), fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Text("${if (curHfTiming >= 0) "+" else ""}${curHfTiming.toInt()}%", color = Color.White, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        TactileHorizontalSlider(
                            value = curHfTiming,
                            onValueChange = {
                                if (isClone) { cHfTiming = it; pMap?.put("hfTiming", it) } else AppState.v3HfTiming = it
                                syncDsp()
                            },
                            valueRange = -100f..100f,
                            accentColor = Color(0xFFFF9100),
                            isBipolar = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3-Column Band Filters Grid (Low, Mid, High)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // BAND LOW
                    BandFilterCard(
                        title = "BAND LOW",
                        accentColor = Color(0xFF00E5FF),
                        freqLabel = "CROSSOVER",
                        freqValue = "${curLowMidCross.toInt()} Hz",
                        freqRange = 20f..500f,
                        currentFreq = curLowMidCross,
                        onFreqChange = {
                            if (isClone) { cLowMidCross = it; pMap?.put("lowMidCrossover", it) } else AppState.prismaticLowMidCrossover = it
                            syncDsp()
                        },
                        threshOffset = curLowThreshOffset,
                        onThreshOffsetChange = {
                            if (isClone) { cLowThreshOffset = it; pMap?.put("lowThreshOffset", it) } else AppState.v3LowThreshOffsetDb = it
                            syncDsp()
                        },
                        qFactor = curLowQ,
                        onQChange = {
                            if (isClone) { cLowQ = it; pMap?.put("lowQ", it) } else AppState.v3LowQ = it
                            syncDsp()
                        },
                        isActive = curLowActive,
                        onToggleActive = {
                            val next = !curLowActive
                            if (isClone) { cLowActive = next; pMap?.put("lowActive", if (next) 1f else 0f) } else AppState.v3LowActive = next
                            syncDsp()
                        },
                        modifier = Modifier.weight(1f)
                    )

                    // BAND MID
                    BandFilterCard(
                        title = "BAND MID",
                        accentColor = Color(0xFF00E676),
                        freqLabel = "CROSSOVER",
                        freqValue = "${curMidHighCross.toInt()} Hz",
                        freqRange = 500f..5000f,
                        currentFreq = curMidHighCross,
                        onFreqChange = {
                            if (isClone) { cMidHighCross = it; pMap?.put("midHighCrossover", it) } else AppState.prismaticMidHighCrossover = it
                            syncDsp()
                        },
                        threshOffset = curMidThreshOffset,
                        onThreshOffsetChange = {
                            if (isClone) { cMidThreshOffset = it; pMap?.put("midThreshOffset", it) } else AppState.v3MidThreshOffsetDb = it
                            syncDsp()
                        },
                        qFactor = curMidQ,
                        onQChange = {
                            if (isClone) { cMidQ = it; pMap?.put("midQ", it) } else AppState.v3MidQ = it
                            syncDsp()
                        },
                        isActive = curMidActive,
                        onToggleActive = {
                            val next = !curMidActive
                            if (isClone) { cMidActive = next; pMap?.put("midActive", if (next) 1f else 0f) } else AppState.v3MidActive = next
                            syncDsp()
                        },
                        modifier = Modifier.weight(1f)
                    )

                    // BAND HIGH
                    BandFilterCard(
                        title = "BAND HIGH",
                        accentColor = Color(0xFFFF9100),
                        freqLabel = "TOP FREQ",
                        freqValue = "${(curHighFreq / 1000f).toInt()} kHz",
                        freqRange = 5000f..20000f,
                        currentFreq = curHighFreq,
                        onFreqChange = {
                            if (isClone) { cHighFreq = it; pMap?.put("highFreq", it) } else AppState.v3HighFreq = it
                            syncDsp()
                        },
                        threshOffset = curHighThreshOffset,
                        onThreshOffsetChange = {
                            if (isClone) { cHighThreshOffset = it; pMap?.put("highThreshOffset", it) } else AppState.v3HighThreshOffsetDb = it
                            syncDsp()
                        },
                        qFactor = curHighQ,
                        onQChange = {
                            if (isClone) { cHighQ = it; pMap?.put("highQ", it) } else AppState.v3HighQ = it
                            syncDsp()
                        },
                        isActive = curHighActive,
                        onToggleActive = {
                            val next = !curHighActive
                            if (isClone) { cHighActive = next; pMap?.put("highActive", if (next) 1f else 0f) } else AppState.v3HighActive = next
                            syncDsp()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // ============================================================================
    // DSP SETTINGS DIALOG (FFT RESOLUTION & 8X OVERSAMPLING)
    // ============================================================================
    if (showDspSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showDspSettingsDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "V3 DSP & FFT RESOLUTION",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // FFT Resolution Selection
                    Text(
                        text = "FFT WINDOW SIZE (SPECTRAL ACCURACY):",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF94A3B8)
                    )

                    val resolutions = listOf(
                        2048 to "2048 (Low-Latency Responsive)",
                        4096 to "4096 (Mastering Studio Standard)",
                        8192 to "8192 (High Bass Precision)",
                        16384 to "16384 (Ultra Scientific Analysis)"
                    )

                    resolutions.forEach { (res, desc) ->
                        val isSelected = curFftResolution == res
                        Surface(
                            onClick = {
                                if (isClone) {
                                    cFftResolution = res
                                    pMap?.put("fftRes", res.toFloat())
                                } else {
                                    AppState.v3FftResolution = res
                                }
                                DspNative.withInstance(13, slotId) {
                                    DspNative.setPrismaticFFTResolution(res)
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) Color(0xFF00E5FF).copy(alpha = 0.15f) else Color(0xFF1E293B),
                            border = BorderStroke(1.dp, if (isSelected) Color(0xFF00E5FF) else Color(0xFF334155)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF00E5FF))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = desc,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (isSelected) Color.White else Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFF334155))

                    // 8x Oversampling Toggle Card
                    Surface(
                        onClick = {
                            val next = !curOversampling
                            if (isClone) {
                                cOversampling = next
                                pMap?.put("oversample", if (next) 1f else 0f)
                            } else {
                                AppState.v3Oversampling = next
                            }
                            DspNative.withInstance(13, slotId) {
                                DspNative.setPrismaticOversampleFactor(if (next) 8 else 1)
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (curOversampling) Color(0xFFFF9100).copy(alpha = 0.15f) else Color(0xFF1E293B),
                        border = BorderStroke(1.dp, if (curOversampling) Color(0xFFFF9100) else Color(0xFF334155)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "8x OVERSAMPLING",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = if (curOversampling) Color(0xFFFF9100) else Color.White
                                )
                                Text(
                                    text = "Polyphase 384 kHz anti-aliasing engine for ultra-clean spectral harmonics.",
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            Switch(
                                checked = curOversampling,
                                onCheckedChange = { checked ->
                                    if (isClone) {
                                        cOversampling = checked
                                        pMap?.put("oversample", if (checked) 1f else 0f)
                                    } else {
                                        AppState.v3Oversampling = checked
                                    }
                                    DspNative.withInstance(13, slotId) {
                                        DspNative.setPrismaticOversampleFactor(if (checked) 8 else 1)
                                    }
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFFF9100),
                                    checkedTrackColor = Color(0xFFFF9100).copy(alpha = 0.4f)
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDspSettingsDialog = false }) {
                    Text("APPLY & CLOSE", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Preset Manager Dialog
    if (showPresetDialog) {
        fun applyPresetValues(
            tDb: Float, r: Float, atk: Float, rel: Float, kn: Float, mx: Float,
            lDb: Float, lOn: Boolean, lf: Float? = null, hf: Float? = null,
            md: Int = 0, zl: Boolean? = null
        ) {
            if (isClone) {
                cThresholdDb = tDb; pMap?.put("thresh", tDb)
                cRatio = r; pMap?.put("ratio", r)
                cAttackMs = atk; pMap?.put("attack", atk)
                cReleaseMs = rel; pMap?.put("release", rel)
                cKneeDb = kn; pMap?.put("knee", kn)
                cMix = mx; pMap?.put("mix", mx)
                cLimiterDb = lDb; pMap?.put("limiterDb", lDb)
                cLimiterOn = lOn; pMap?.put("limiterOn", if (lOn) 1f else 0f)
                if (lf != null) { cLfTiming = lf; pMap?.put("lfTiming", lf) }
                if (hf != null) { cHfTiming = hf; pMap?.put("hfTiming", hf) }
                cMode = md; pMap?.put("mode", md.toFloat())
                if (zl != null) { cZeroLatency = zl; pMap?.put("zeroLat", if (zl) 1f else 0f) }
            } else {
                AppState.v3ThresholdDb = tDb
                AppState.v3Ratio = r
                AppState.v3AttackMs = atk
                AppState.v3ReleaseMs = rel
                AppState.v3KneeDb = kn
                AppState.prismaticMix = mx
                AppState.v3LimiterDb = lDb
                AppState.v3LimiterOn = lOn
                if (lf != null) AppState.v3LfTiming = lf
                if (hf != null) AppState.v3HfTiming = hf
                AppState.v3Mode = md
                if (zl != null) AppState.v3ZeroLatency = zl
            }
            syncDsp()
        }

        AlertDialog(
            onDismissRequest = { showPresetDialog = false },
            title = {
                Text(
                    text = "V3 SPECTRAL PRESETS",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = listOf(
                        "Mastering Reference Glue" to {
                            applyPresetValues(-12.0f, 2.2f, 15.0f, 120.0f, 6.0f, 1.0f, -0.5f, true, 10.0f, -15.0f, 0)
                        },
                        "Punchy Drum Bus Prism" to {
                            applyPresetValues(-16.0f, 4.0f, 25.0f, 60.0f, 3.0f, 0.85f, 0.0f, true, -20.0f, 30.0f, 0)
                        },
                        "Vocal Air & Sibilance Tamer" to {
                            applyPresetValues(-14.0f, 3.2f, 4.0f, 45.0f, 4.0f, 1.0f, 0.0f, false, 0.0f, -40.0f, 0)
                        },
                        "Dynamic Upward Expander" to {
                            applyPresetValues(-18.0f, 1.8f, 8.0f, 90.0f, 5.0f, 0.9f, -1.0f, true, null, null, 1)
                        },
                        "Broadcast Loudness (Zero-Latency)" to {
                            applyPresetValues(-8.0f, 5.0f, 2.0f, 40.0f, 2.0f, 1.0f, -0.1f, true, null, null, 0, true)
                        }
                    )

                    presets.forEach { (name, applyPreset) ->
                        Surface(
                            onClick = {
                                applyPreset()
                                showPresetDialog = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                Toast.makeText(context, "Loaded preset: $name", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1E293B),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = name,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPresetDialog = false }) {
                    Text("CLOSE", fontFamily = FontFamily.Monospace)
                }
            }
        )
    }
}

/**
 * Long Vertical Touch Fader with precision digital readout tooltip on hold/drag
 * Seamless gesture binding with zero-lag slider tracking
 */
@Composable
fun TouchFaderColumn(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit
) {
    var isDragging by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Parameter Label
        Text(
            text = label,
            color = Color(0xFF94A3B8),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(3.dp))

        // Readout display or floating tooltip
        Box(
            modifier = Modifier
                .height(18.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (isDragging) accentColor.copy(alpha = 0.25f) else Color(0xFF080D18))
                .border(1.dp, if (isDragging) accentColor else Color(0xFF1E293B), RoundedCornerShape(3.dp))
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = displayValue,
                color = if (isDragging) accentColor else Color.White,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Vertical Track & Thumb Canvas
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(90.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF080E1A))
                .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(6.dp))
                .pointerInput(valueRange) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true

                        val trackMargin = 8.dp.toPx()
                        val trackHeight = (size.height - trackMargin * 2f).coerceAtLeast(1f)
                        val rangeSpan = valueRange.endInclusive - valueRange.start

                        // Immediate update on touch
                        val initialNormY = (1.0f - ((down.position.y - trackMargin) / trackHeight)).coerceIn(0f, 1f)
                        val initialVal = (valueRange.start + initialNormY * rangeSpan).coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(initialVal)

                        // Smooth drag loop that prevents parent scroll interception
                        while (true) {
                            val event = awaitPointerEvent()
                            val pointerChange = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull() ?: break
                            if (!pointerChange.pressed) {
                                isDragging = false
                                break
                            }
                            pointerChange.consume()
                            val normY = (1.0f - ((pointerChange.position.y - trackMargin) / trackHeight)).coerceIn(0f, 1f)
                            val newVal = (valueRange.start + normY * rangeSpan).coerceIn(valueRange.start, valueRange.endInclusive)
                            onValueChange(newVal)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp)) {
                val w = size.width
                val h = size.height
                val rangeSpan = valueRange.endInclusive - valueRange.start
                val norm = if (rangeSpan > 0.0001f) ((value - valueRange.start) / rangeSpan).coerceIn(0f, 1f) else 0.5f

                // Central track line
                val trackX = w / 2f
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(trackX, 0f),
                    end = Offset(trackX, h),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )

                // Active glowing track
                val thumbY = h - (norm * h)
                drawLine(
                    color = accentColor,
                    start = Offset(trackX, h),
                    end = Offset(trackX, thumbY),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )

                // Fader Thumb (Knurled Metal Pill with LED notch)
                val thumbH = 14f
                val thumbW = w * 0.85f
                val thumbRectTop = (thumbY - thumbH / 2f).coerceIn(0f, h - thumbH)

                // Thumb background
                drawRoundRect(
                    color = Color(0xFF334155),
                    topLeft = Offset((w - thumbW) / 2f, thumbRectTop),
                    size = androidx.compose.ui.geometry.Size(thumbW, thumbH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                )

                // Glowing LED Center line
                drawLine(
                    color = accentColor,
                    start = Offset((w - thumbW) / 2f + 2f, thumbRectTop + thumbH / 2f),
                    end = Offset((w + thumbW) / 2f - 2f, thumbRectTop + thumbH / 2f),
                    strokeWidth = 2f
                )
            }
        }
    }
}

/**
 * 3-Column Band Filter Card (Low, Mid, High)
 */
@Composable
fun BandFilterCard(
    title: String,
    accentColor: Color,
    freqLabel: String,
    freqValue: String,
    freqRange: ClosedFloatingPointRange<Float>,
    currentFreq: Float,
    onFreqChange: (Float) -> Unit,
    threshOffset: Float,
    onThreshOffsetChange: (Float) -> Unit,
    qFactor: Float,
    onQChange: (Float) -> Unit,
    isActive: Boolean,
    onToggleActive: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF080D18),
        border = BorderStroke(1.dp, if (isActive) accentColor.copy(alpha = 0.5f) else Color(0xFF1E293B))
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            // Header with Active Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = if (isActive) accentColor else Color(0xFF64748B),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )

                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (isActive) accentColor.copy(alpha = 0.2f) else Color(0xFF1E293B))
                        .border(1.dp, if (isActive) accentColor else Color(0xFF334155), CircleShape)
                        .clickable { onToggleActive() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isActive) accentColor else Color(0xFF64748B))
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Crossover / Frequency Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(freqLabel, color = Color(0xFF94A3B8), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                Text(freqValue, color = Color.White, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(2.dp))
            TactileHorizontalSlider(
                value = currentFreq,
                onValueChange = onFreqChange,
                valueRange = freqRange,
                accentColor = accentColor,
                enabled = isActive
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Threshold Offset [-12, +12 dB]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("OFFSET", color = Color(0xFF94A3B8), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                Text("${if (threshOffset >= 0) "+" else ""}${String.format("%.1f", threshOffset)} dB", color = Color.White, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(2.dp))
            TactileHorizontalSlider(
                value = threshOffset,
                onValueChange = onThreshOffsetChange,
                valueRange = -12f..12f,
                accentColor = accentColor,
                enabled = isActive,
                isBipolar = true
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Q Factor [0.1, 10.0]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Q FACTOR", color = Color(0xFF94A3B8), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                Text(String.format("%.2f", qFactor), color = Color.White, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(2.dp))
            TactileHorizontalSlider(
                value = qFactor,
                onValueChange = onQChange,
                valueRange = 0.1f..10.0f,
                accentColor = accentColor,
                enabled = isActive
            )
        }
    }
}

/**
 * TactileHorizontalSlider
 * High-precision, zero-latency touch slider with custom metal hardware styling.
 * Consumes horizontal gestures to prevent interference from parent vertical scroll.
 */
@Composable
fun TactileHorizontalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isBipolar: Boolean = false,
    height: androidx.compose.ui.unit.Dp = 22.dp
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF070B14))
            .border(BorderStroke(1.dp, if (isDragging) accentColor.copy(alpha = 0.5f) else Color(0xFF1E293B)), RoundedCornerShape(4.dp))
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    val margin = 8.dp.toPx()
                    val trackWidth = (size.width - margin * 2f).coerceAtLeast(1f)
                    val span = valueRange.endInclusive - valueRange.start

                    val initialNormX = ((down.position.x - margin) / trackWidth).coerceIn(0f, 1f)
                    val initialVal = (valueRange.start + initialNormX * span).coerceIn(valueRange.start, valueRange.endInclusive)
                    onValueChange(initialVal)

                    while (true) {
                        val event = awaitPointerEvent()
                        val pointerChange = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull() ?: break
                        if (!pointerChange.pressed) {
                            isDragging = false
                            break
                        }
                        pointerChange.consume()
                        val normX = ((pointerChange.position.x - margin) / trackWidth).coerceIn(0f, 1f)
                        val newVal = (valueRange.start + normX * span).coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(newVal)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 3.dp)) {
            val w = size.width
            val h = size.height
            val span = valueRange.endInclusive - valueRange.start
            val norm = if (span > 0.0001f) ((value - valueRange.start) / span).coerceIn(0f, 1f) else 0.5f

            val trackY = h / 2f
            val trackH = 4f

            // Inactive recessed groove
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(0f, trackY - trackH / 2f),
                size = androidx.compose.ui.geometry.Size(w, trackH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
            )

            // Active luminous bar
            val thumbX = norm * w
            if (isBipolar) {
                val midX = w / 2f
                val barLeft = min(midX, thumbX)
                val barW = abs(thumbX - midX)
                drawRoundRect(
                    color = if (enabled) accentColor.copy(alpha = 0.85f) else Color(0xFF334155),
                    topLeft = Offset(barLeft, trackY - trackH / 2f),
                    size = androidx.compose.ui.geometry.Size(barW, trackH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
                )
            } else {
                drawRoundRect(
                    color = if (enabled) accentColor.copy(alpha = 0.85f) else Color(0xFF334155),
                    topLeft = Offset(0f, trackY - trackH / 2f),
                    size = androidx.compose.ui.geometry.Size(thumbX, trackH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
                )
            }

            // Slider Thumb Cap (Knurled Metal Hardware)
            val thumbW = 10f
            val thumbH = (h * 0.85f).coerceIn(12f, 18f)
            val thumbLeft = (thumbX - thumbW / 2f).coerceIn(0f, w - thumbW)
            val thumbTop = (h - thumbH) / 2f

            drawRoundRect(
                color = if (enabled) Color(0xFF334155) else Color(0xFF1E293B),
                topLeft = Offset(thumbLeft, thumbTop),
                size = androidx.compose.ui.geometry.Size(thumbW, thumbH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5f, 2.5f)
            )

            // Thumb center LED indicator notch
            drawLine(
                color = if (enabled) accentColor else Color(0xFF475569),
                start = Offset(thumbLeft + thumbW / 2f, thumbTop + 2f),
                end = Offset(thumbLeft + thumbW / 2f, thumbTop + thumbH - 2f),
                strokeWidth = 1.8f
            )
        }
    }
}

