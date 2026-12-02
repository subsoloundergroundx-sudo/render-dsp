package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.ui.theme.NokiaSansFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

private val ATTACK_NAMES = listOf("KICK", "SNARE", "CLAP", "HI-HAT", "PERC", "VOCAL", "SYNTH", "BASS")
private val PROFILE_NAMES = listOf("HARD", "SOFT", "SHARP", "PUNCHY", "HARSH", "SMOOTH", "DENSE", "SPARSE")
private val SATURATION_MODELS = listOf("Tape", "Tube", "Transformer", "Punch Drive", "Soft Clip", "Hard Clip", "Analog Hybrid")

/**
 * NEURAL TRANSIENT TEXTURE PRO UI
 * 
 * Ultra-futuristic iOS 26 Design System:
 * - Liquid Frosted Glassmorphism with Specular Borders & Ambient Radiance
 * - Interactive Neural Transient Radar & Orb with Live Shockwaves and Particle Constellations
 * - Tactile Rotary Glass Knobs with Precision Angular Tracking & Haptic Response
 * - Sliding Glass Capsule Segmented Controls with Spring Physics
 * - Real-Time Stereophonic OLED VU Meters with True-Peak Hold
 * - Animated Reactive Icons: Pulsing Neural Synapse, Expanding Punch, Liquid Soften, Crystal Texture
 * - Floating Island Bottom Action Pill for Quick Bypass, Delta Audition & Limiter Safeguard
 */
@Composable
fun NeuralTransientTextureControls(
    module: DspModuleState? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params

    var cBypass by remember(stateKey, module?.bypassed) { mutableStateOf(module?.bypassed ?: false) }
    var cInGain by remember(stateKey) { mutableFloatStateOf(pMap?.get("inGain") ?: 0f) }
    var cOutGain by remember(stateKey) { mutableFloatStateOf(pMap?.get("outGain") ?: 0f) }
    var cLookaheadMs by remember(stateKey) { mutableFloatStateOf(pMap?.get("lookaheadMs") ?: 10f) }
    var cFftSize by remember(stateKey) { mutableIntStateOf((pMap?.get("fftSize") ?: 1024f).toInt()) }
    var cSensitivity by remember(stateKey) { mutableFloatStateOf(pMap?.get("sensitivity") ?: 0.5f) }
    var cTargetEnabled by remember(stateKey) { mutableStateOf((pMap?.get("targetEnabled") ?: 0f) > 0.5f) }
    var cTargetLowHz by remember(stateKey) { mutableFloatStateOf(pMap?.get("targetLowHz") ?: 80f) }
    var cTargetHighHz by remember(stateKey) { mutableFloatStateOf(pMap?.get("targetHighHz") ?: 16000f) }
    var cSoftEnabled by remember(stateKey) { mutableStateOf((pMap?.get("softEnabled") ?: 1f) > 0.5f) }
    var cSoftAmount by remember(stateKey) { mutableFloatStateOf(pMap?.get("softAmount") ?: 0.4f) }
    var cPunchEnabled by remember(stateKey) { mutableStateOf((pMap?.get("punchEnabled") ?: 1f) > 0.5f) }
    var cPunchAmount by remember(stateKey) { mutableFloatStateOf(pMap?.get("punchAmount") ?: 0.5f) }
    var cTextureEnabled by remember(stateKey) { mutableStateOf((pMap?.get("textureEnabled") ?: 1f) > 0.5f) }
    var cTextureAmount by remember(stateKey) { mutableFloatStateOf(pMap?.get("textureAmount") ?: 0.35f) }
    var cTextureDensity by remember(stateKey) { mutableFloatStateOf(pMap?.get("textureDensity") ?: 0.5f) }
    var cTextureCharacter by remember(stateKey) { mutableFloatStateOf(pMap?.get("textureCharacter") ?: 0.5f) }
    var cSatEnabled by remember(stateKey) { mutableStateOf((pMap?.get("satEnabled") ?: 1f) > 0.5f) }
    var cSatModel by remember(stateKey) { mutableIntStateOf((pMap?.get("satModel") ?: 6f).toInt()) }
    var cSatDrive by remember(stateKey) { mutableFloatStateOf(pMap?.get("satDrive") ?: 0.3f) }
    var cSatMix by remember(stateKey) { mutableFloatStateOf(pMap?.get("satMix") ?: 0.5f) }
    var cLimiter by remember(stateKey) { mutableStateOf((pMap?.get("limiter") ?: 1f) > 0.5f) }
    var cOfflineMode by remember(stateKey) { mutableStateOf((pMap?.get("offlineMode") ?: 0f) > 0.5f) }
    var cOversampling by remember(stateKey) { mutableIntStateOf((pMap?.get("oversampling") ?: 2f).toInt()) }
    var cWetMix by remember(stateKey) { mutableFloatStateOf(pMap?.get("wetMix") ?: 1.0f) }
    var cDeltaMode by remember(stateKey) { mutableStateOf((pMap?.get("deltaMode") ?: 0f) > 0.5f) }
    var cForceTestMode by remember(stateKey) { mutableStateOf((pMap?.get("forceTestMode") ?: 0f) > 0.5f) }

    val curBypass = if (isClone) cBypass else AppState.neuralTransientBypass
    val curInGain = if (isClone) cInGain else AppState.neuralTransientInGain
    val curOutGain = if (isClone) cOutGain else AppState.neuralTransientOutGain
    val curLookaheadMs = if (isClone) cLookaheadMs else AppState.neuralTransientLookaheadMs
    val curFftSize = if (isClone) cFftSize else AppState.neuralTransientFftSize
    val curSensitivity = if (isClone) cSensitivity else AppState.neuralTransientSensitivity
    val curTargetEnabled = if (isClone) cTargetEnabled else AppState.neuralTransientTargetEnabled
    val curTargetLowHz = if (isClone) cTargetLowHz else AppState.neuralTransientTargetLowHz
    val curTargetHighHz = if (isClone) cTargetHighHz else AppState.neuralTransientTargetHighHz
    val curSoftEnabled = if (isClone) cSoftEnabled else AppState.neuralTransientSoftEnabled
    val curSoftAmount = if (isClone) cSoftAmount else AppState.neuralTransientSoftAmount
    val curPunchEnabled = if (isClone) cPunchEnabled else AppState.neuralTransientPunchEnabled
    val curPunchAmount = if (isClone) cPunchAmount else AppState.neuralTransientPunchAmount
    val curTextureEnabled = if (isClone) cTextureEnabled else AppState.neuralTransientTextureEnabled
    val curTextureAmount = if (isClone) cTextureAmount else AppState.neuralTransientTextureAmount
    val curTextureDensity = if (isClone) cTextureDensity else AppState.neuralTransientTextureDensity
    val curTextureCharacter = if (isClone) cTextureCharacter else AppState.neuralTransientTextureCharacter
    val curSatEnabled = if (isClone) cSatEnabled else AppState.neuralTransientSaturateEnabled
    val curSatModel = if (isClone) cSatModel else AppState.neuralTransientSaturateModel
    val curSatDrive = if (isClone) cSatDrive else AppState.neuralTransientSaturateDrive
    val curSatMix = if (isClone) cSatMix else AppState.neuralTransientSaturateMix
    val curLimiter = if (isClone) cLimiter else AppState.neuralTransientLimiterSafeguard
    val curOfflineMode = if (isClone) cOfflineMode else AppState.neuralTransientOfflineMode
    val curOversampling = if (isClone) cOversampling else AppState.neuralTransientOversampling
    val curWetMix = if (isClone) cWetMix else AppState.neuralTransientWetMix
    val curDeltaMode = if (isClone) cDeltaMode else AppState.neuralTransientDeltaMode
    val curForceTestMode = if (isClone) cForceTestMode else AppState.neuralTransientForceTestMode

    // Live Telemetry Buffer (25 values updated at 50-60 FPS)
    var telemetry by remember(stateKey) { mutableStateOf(FloatArray(25)) }
    var spectrumData by remember(stateKey) { mutableStateOf(FloatArray(64)) }

    fun syncAllParams() {
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(15, slotId) {
                DspNative.setNeuralTransientConfig(
                    bypass = if (isClone) cBypass else AppState.neuralTransientBypass,
                    inGain = if (isClone) cInGain else AppState.neuralTransientInGain,
                    outGain = if (isClone) cOutGain else AppState.neuralTransientOutGain,
                    lookaheadMs = if (isClone) cLookaheadMs else AppState.neuralTransientLookaheadMs,
                    fftSize = if (isClone) cFftSize else AppState.neuralTransientFftSize,
                    sensitivity = if (isClone) cSensitivity else AppState.neuralTransientSensitivity,
                    targetLow = if (isClone) cTargetLowHz else AppState.neuralTransientTargetLowHz,
                    targetHigh = if (isClone) cTargetHighHz else AppState.neuralTransientTargetHighHz,
                    targetEnabled = if (isClone) cTargetEnabled else AppState.neuralTransientTargetEnabled,
                    softEnabled = if (isClone) cSoftEnabled else AppState.neuralTransientSoftEnabled,
                    softAmount = if (isClone) cSoftAmount else AppState.neuralTransientSoftAmount,
                    punchEnabled = if (isClone) cPunchEnabled else AppState.neuralTransientPunchEnabled,
                    punchAmount = if (isClone) cPunchAmount else AppState.neuralTransientPunchAmount,
                    textureEnabled = if (isClone) cTextureEnabled else AppState.neuralTransientTextureEnabled,
                    textureAmount = if (isClone) cTextureAmount else AppState.neuralTransientTextureAmount,
                    textureDensity = if (isClone) cTextureDensity else AppState.neuralTransientTextureDensity,
                    textureCharacter = if (isClone) cTextureCharacter else AppState.neuralTransientTextureCharacter,
                    satEnabled = if (isClone) cSatEnabled else AppState.neuralTransientSaturateEnabled,
                    satModel = if (isClone) cSatModel else AppState.neuralTransientSaturateModel,
                    satDrive = if (isClone) cSatDrive else AppState.neuralTransientSaturateDrive,
                    satMix = if (isClone) cSatMix else AppState.neuralTransientSaturateMix,
                    limiter = if (isClone) cLimiter else AppState.neuralTransientLimiterSafeguard,
                    forceTest = if (isClone) cForceTestMode else AppState.neuralTransientForceTestMode,
                    wetMix = if (isClone) cWetMix else AppState.neuralTransientWetMix,
                    oversample = if (isClone) cOversampling else AppState.neuralTransientOversampling,
                    deltaMode = if (isClone) cDeltaMode else AppState.neuralTransientDeltaMode
                )
            }
        } catch (ignored: Throwable) {}
    }

    val telemPool = remember(stateKey) { arrayOf(FloatArray(25), FloatArray(25)) }
    val specPool = remember(stateKey) { arrayOf(FloatArray(64), FloatArray(64)) }

    LaunchedEffect(stateKey, AppState.isAudioPlaying, curBypass) {
        syncAllParams()
        var idx = 0
        try {
            if (DspNative.isNativeLoaded) {
                DspNative.withInstance(15, slotId) {
                    DspNative.getNeuralTransientTelemetry(telemPool[idx])
                    DspNative.getNeuralTransientSpectrum(specPool[idx])
                }
                telemetry = telemPool[idx]
                spectrumData = specPool[idx]
            }
        } catch (ignored: Throwable) {}

        if (!AppState.isAudioPlaying || curBypass) return@LaunchedEffect

        while (isActive) {
            delay(33)
            idx = 1 - idx
            try {
                if (DspNative.isNativeLoaded) {
                    DspNative.withInstance(15, slotId) {
                        DspNative.getNeuralTransientTelemetry(telemPool[idx])
                        DspNative.getNeuralTransientSpectrum(specPool[idx])
                    }
                    telemetry = telemPool[idx]
                    spectrumData = specPool[idx]
                }
            } catch (ignored: Throwable) {}
        }
    }

    val detectedAttackIdx = telemetry.getOrElse(9) { 1f }.toInt().coerceIn(0, 7)
    val detectedProfileIdx = telemetry.getOrElse(10) { 3f }.toInt().coerceIn(0, 7)
    val neuralPunch = telemetry.getOrElse(11) { 0.5f }
    val neuralSoften = telemetry.getOrElse(12) { 0.4f }
    val neuralTexture = telemetry.getOrElse(13) { 0.35f }
    val neuralSat = telemetry.getOrElse(14) { 0.3f }
    val transientActivity = telemetry.getOrElse(15) { 0f }
    val crestFactor = telemetry.getOrElse(5) { 2f }
    val spectralCentroid = telemetry.getOrElse(7) { 1200f }
    val spectralFlux = telemetry.getOrElse(8) { 0.1f }

    // Live Telemetry Monitors
    val inputRms = telemetry.getOrElse(16) { 0f }
    val outputRms = telemetry.getOrElse(17) { 0f }
    val fftActivity = telemetry.getOrElse(18) { 0f }
    val transientCount = telemetry.getOrElse(19) { 0f }.toInt()
    val neuralActivity = telemetry.getOrElse(20) { 0f }
    val dspRoutingStatus = telemetry.getOrElse(21) { 0f }.toInt()
    val forceTestActive = telemetry.getOrElse(22) { 0f } > 0.5f
    val deltaActive = telemetry.getOrElse(24) { 0f } > 0.5f || curDeltaMode

    // Dynamic Primary Accent Color (cohesive studio palette)
    val primaryAccent = when {
        deltaActive -> Color(0xFFF59E0B)
        curBypass -> Color(0xFFE57373)
        curPunchEnabled -> Color(0xFF38BDF8)
        else -> Color(0xFF818CF8)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10)),
        contentAlignment = Alignment.TopCenter
    ) {

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 700.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ====================================================================
            // 1. DYNAMIC ISLAND HEADER BANNER (iOS 26 Frosted Glass)
            // ====================================================================
            item {
                IosGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = primaryAccent.copy(alpha = 0.4f),
                    ambientGlow = primaryAccent.copy(alpha = 0.15f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AnimatedNeuralCoreIcon(
                                    isActive = !curBypass,
                                    transientLevel = transientActivity,
                                    tint = primaryAccent
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            if (isClone) "NEURAL TRANSIENT PRO #${slotId + 1}" else "NEURAL TRANSIENT PRO",
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = NokiaSansFontFamily,
                                            letterSpacing = 0.8.sp
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = primaryAccent.copy(alpha = 0.2f),
                                            border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.6f))
                                        ) {
                                            Text(
                                                "64-BIT",
                                                color = primaryAccent,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = NokiaSansFontFamily,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "Spectral Transient Intelligence • Neural Decision Matrix",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 10.sp,
                                        fontFamily = NokiaSansFontFamily
                                    )
                                }
                            }

                            // Dynamic Status Pill
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (curBypass) Color(0xFF331417) else Color(0xFF0D281E),
                                border = BorderStroke(
                                    1.dp,
                                    if (curBypass) Color(0xFFEF4444).copy(alpha = 0.8f) else Color(0xFF10B981).copy(alpha = 0.8f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val next = !curBypass
                                        if (isClone) cBypass = next else AppState.neuralTransientBypass = next
                                        module?.bypassed = next
                                        syncAllParams()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (curBypass) Color(0xFFEF4444) else Color(0xFF10B981))
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (curBypass) "BYPASS" else "ACTIVE",
                                        color = if (curBypass) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = NokiaSansFontFamily
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Badges Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IosGlassBadge(
                                    label = if (curOfflineMode) "OFFLINE 8K" else "REALTIME 1K",
                                    color = if (curOfflineMode) Color(0xFFA855F7) else Color(0xFF00F0FF)
                                )
                                IosGlassBadge(
                                    label = "${curOversampling}x OS",
                                    color = Color(0xFF38BDF8)
                                )
                                IosGlassBadge(
                                    label = "${curLookaheadMs.toInt()}ms LOOKAHEAD",
                                    color = Color(0xFFF59E0B)
                                )
                                if (deltaActive) {
                                    IosGlassBadge(
                                        label = "DELTA AUDIT",
                                        color = Color(0xFFEAB308)
                                    )
                                }
                            }

                            // Transient Pulse Visual
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (transientActivity > 0.05f) Color(0xFF00F0FF) else Color(0xFF1E293B)
                                        )
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (transientActivity > 0.05f) "TRANSIENT PEAK" else "IDLE",
                                    color = if (transientActivity > 0.05f) Color(0xFF38BDF8) else Color(0xFF64748B),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = NokiaSansFontFamily
                                )
                            }
                        }
                    }
                }
            }

            // ====================================================================
            // 2. INTERACTIVE NEURAL TRANSIENT RADAR & ORB VISUALIZER
            // ====================================================================
            item {
                IosGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = Color(0xFF1E293B),
                    ambientGlow = primaryAccent.copy(alpha = 0.08f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Radar,
                                    contentDescription = null,
                                    tint = primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "NEURAL TRANSIENT RADAR & SPECTRUM",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = NokiaSansFontFamily
                                )
                            }
                            Text(
                                "Focus: ${spectralCentroid.toInt()} Hz • Flux: ${String.format("%.2f", spectralFlux)}",
                                color = Color(0xFF94A3B8),
                                fontSize = 9.sp,
                                fontFamily = NokiaSansFontFamily
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        // Interactive Canvas with Orb, Ripples & Spectrum
                        NeuralTransientOrbCanvas(
                            spectrumData = spectrumData,
                            transientActivity = transientActivity,
                            spectralCentroid = spectralCentroid,
                            crestFactor = crestFactor,
                            accentColor = primaryAccent,
                            targetLow = curTargetLowHz,
                            targetHigh = curTargetHighHz,
                            isTargetActive = curTargetEnabled,
                            onCalipersAdjusted = { low, high ->
                                if (isClone) {
                                    cTargetLowHz = low; pMap?.put("targetLowHz", low)
                                    cTargetHighHz = high; pMap?.put("targetHighHz", high)
                                    cTargetEnabled = true; pMap?.put("targetEnabled", 1f)
                                } else {
                                    AppState.neuralTransientTargetLowHz = low
                                    AppState.neuralTransientTargetHighHz = high
                                    AppState.neuralTransientTargetEnabled = true
                                }
                                syncAllParams()
                            }
                        )
                    }
                }
            }

            // ====================================================================
            // 3. NEURAL CLASSIFIER & SLIDING GLASS CAPSULE TRACKERS
            // ====================================================================
            item {
                IosGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = Color(0xFF1E293B)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "AI TRANSIENT RECOGNITION",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = NokiaSansFontFamily
                            )
                            Text(
                                "Auto-Classified: ${ATTACK_NAMES[detectedAttackIdx]} (${PROFILE_NAMES[detectedProfileIdx]})",
                                color = primaryAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = NokiaSansFontFamily
                            )
                        }

                        // Sliding Capsule for Detected Attack Type
                        Text("DETECTED ATTACK SOURCE", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
                        IosSlidingCapsuleBar(
                            items = ATTACK_NAMES,
                            selectedIndex = detectedAttackIdx,
                            activeColor = Color(0xFF00F0FF),
                            onSelect = {}
                        )

                        // Sliding Capsule for Detected Profile
                        Text("DETECTED TRANSIENT PROFILE", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
                        IosSlidingCapsuleBar(
                            items = PROFILE_NAMES,
                            selectedIndex = detectedProfileIdx,
                            activeColor = Color(0xFFA855F7),
                            onSelect = {}
                        )

                        // Real-time Neural Decision Bars
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                NeuralDecisionBar("PUNCH MOD", neuralPunch, Color(0xFF00F0FF))
                                Spacer(Modifier.height(4.dp))
                                NeuralDecisionBar("TEXTURE MOD", neuralTexture, Color(0xFFF59E0B))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                NeuralDecisionBar("SOFTEN MOD", neuralSoften, Color(0xFFA855F7))
                                Spacer(Modifier.height(4.dp))
                                NeuralDecisionBar("SATURATION MOD", neuralSat, Color(0xFFEC4899))
                            }
                        }
                    }
                }
            }

            // ====================================================================
            // 4. TACTILE LIQUID GLASS KNOBS GRID
            // ====================================================================
            item {
                IosGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = Color(0xFF1E293B)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "TACTILE CORE CONTROLS",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = NokiaSansFontFamily
                        )
                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // Sensitivity Knob
                            TactileLiquidKnob(
                                label = "SENSITIVITY",
                                value = curSensitivity,
                                displayValue = "${(curSensitivity * 100).toInt()}%",
                                accentColor = Color(0xFF00F0FF),
                                onValueChange = {
                                    if (isClone) { cSensitivity = it; pMap?.put("sensitivity", it) }
                                    else AppState.neuralTransientSensitivity = it
                                    syncAllParams()
                                }
                            )

                            // Lookahead Knob
                            TactileLiquidKnob(
                                label = "LOOKAHEAD",
                                value = (curLookaheadMs - 2f) / 48f,
                                displayValue = "${curLookaheadMs.toInt()}ms",
                                accentColor = Color(0xFFF59E0B),
                                onValueChange = {
                                    val ms = 2f + it * 48f
                                    if (isClone) { cLookaheadMs = ms; pMap?.put("lookaheadMs", ms) }
                                    else AppState.neuralTransientLookaheadMs = ms
                                    syncAllParams()
                                }
                            )

                            // Wet / Dry Mix Knob
                            TactileLiquidKnob(
                                label = "WET MIX",
                                value = curWetMix,
                                displayValue = "${(curWetMix * 100).toInt()}%",
                                accentColor = if (deltaActive) Color(0xFFF59E0B) else Color(0xFF10B981),
                                onValueChange = {
                                    if (isClone) { cWetMix = it; pMap?.put("wetMix", it) }
                                    else AppState.neuralTransientWetMix = it
                                    syncAllParams()
                                }
                            )
                        }
                    }
                }
            }

            // ====================================================================
            // 5. MODULAR DSP PROCESSING CARDS (Punch, Soft, Texture, Saturation)
            // ====================================================================
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // --- PUNCH MODE CARD ---
                    IosModeCard(
                        title = "TRANSIENT PUNCH INJECTION",
                        tagline = "Dynamic attack acceleration up to +12 dB",
                        accentColor = Color(0xFF00F0FF),
                        icon = Icons.Rounded.Speed,
                        isEnabled = curPunchEnabled,
                        onToggle = {
                            if (isClone) { cPunchEnabled = it; pMap?.put("punchEnabled", if (it) 1f else 0f) }
                            else AppState.neuralTransientPunchEnabled = it
                            syncAllParams()
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Punch Amount", color = Color(0xFF94A3B8), fontSize = 10.sp, fontFamily = NokiaSansFontFamily)
                                Text("${(curPunchAmount * 100).toInt()}% (+${String.format("%.1f", curPunchAmount * 12f)} dB)", color = Color(0xFF00F0FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            NeuralGlassSlider(
                                value = curPunchAmount,
                                onValueChange = {
                                    if (isClone) { cPunchAmount = it; pMap?.put("punchAmount", it) }
                                    else AppState.neuralTransientPunchAmount = it
                                    syncAllParams()
                                },
                                activeColor = Color(0xFF00F0FF)
                            )
                        }
                    }

                    // --- SOFT MODE CARD ---
                    IosModeCard(
                        title = "DYNAMIC TRANSIENT SOFTEN",
                        tagline = "Surgical peak smoothing & harshness suppression",
                        accentColor = Color(0xFFA855F7),
                        icon = Icons.Rounded.GraphicEq,
                        isEnabled = curSoftEnabled,
                        onToggle = {
                            if (isClone) { cSoftEnabled = it; pMap?.put("softEnabled", if (it) 1f else 0f) }
                            else AppState.neuralTransientSoftEnabled = it
                            syncAllParams()
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Softening Amount", color = Color(0xFF94A3B8), fontSize = 10.sp, fontFamily = NokiaSansFontFamily)
                                Text("${(curSoftAmount * 100).toInt()}% (-${String.format("%.1f", curSoftAmount * 6f)} dB)", color = Color(0xFFA855F7), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            NeuralGlassSlider(
                                value = curSoftAmount,
                                onValueChange = {
                                    if (isClone) { cSoftAmount = it; pMap?.put("softAmount", it) }
                                    else AppState.neuralTransientSoftAmount = it
                                    syncAllParams()
                                },
                                activeColor = Color(0xFFA855F7)
                            )
                        }
                    }

                    // --- TEXTURE ENGINE CARD ---
                    IosModeCard(
                        title = "MICRO-HARMONIC TEXTURE",
                        tagline = "Chebyshev harmonic excitation on transient peaks",
                        accentColor = Color(0xFFF59E0B),
                        icon = Icons.Rounded.AutoAwesome,
                        isEnabled = curTextureEnabled,
                        onToggle = {
                            if (isClone) { cTextureEnabled = it; pMap?.put("textureEnabled", if (it) 1f else 0f) }
                            else AppState.neuralTransientTextureEnabled = it
                            syncAllParams()
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Texture Excitation", color = Color(0xFF94A3B8), fontSize = 10.sp, fontFamily = NokiaSansFontFamily)
                                Text("${(curTextureAmount * 100).toInt()}%", color = Color(0xFFF59E0B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            NeuralGlassSlider(
                                value = curTextureAmount,
                                onValueChange = {
                                    if (isClone) { cTextureAmount = it; pMap?.put("textureAmount", it) }
                                    else AppState.neuralTransientTextureAmount = it
                                    syncAllParams()
                                },
                                activeColor = Color(0xFFF59E0B)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Density: ${(curTextureDensity * 100).toInt()}%", color = Color(0xFF94A3B8), fontSize = 9.sp, fontFamily = NokiaSansFontFamily)
                                Text("Character: ${(curTextureCharacter * 100).toInt()}%", color = Color(0xFF94A3B8), fontSize = 9.sp, fontFamily = NokiaSansFontFamily)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NeuralGlassSlider(
                                    value = curTextureDensity,
                                    onValueChange = {
                                        if (isClone) { cTextureDensity = it; pMap?.put("textureDensity", it) }
                                        else AppState.neuralTransientTextureDensity = it
                                        syncAllParams()
                                    },
                                    modifier = Modifier.weight(1f),
                                    activeColor = Color(0xFFFBBF24)
                                )
                                NeuralGlassSlider(
                                    value = curTextureCharacter,
                                    onValueChange = {
                                        if (isClone) { cTextureCharacter = it; pMap?.put("textureCharacter", it) }
                                        else AppState.neuralTransientTextureCharacter = it
                                        syncAllParams()
                                    },
                                    modifier = Modifier.weight(1f),
                                    activeColor = Color(0xFFF97316)
                                )
                            }
                        }
                    }

                    // --- SATURATION ENGINE CARD ---
                    IosModeCard(
                        title = "NEURAL ADAPTIVE SATURATION",
                        tagline = "Tape, Tube, Transformer, Punch & Analog Hybrids",
                        accentColor = Color(0xFFEC4899),
                        icon = Icons.Rounded.Whatshot,
                        isEnabled = curSatEnabled,
                        onToggle = {
                            if (isClone) { cSatEnabled = it; pMap?.put("satEnabled", if (it) 1f else 0f) }
                            else AppState.neuralTransientSaturateEnabled = it
                            syncAllParams()
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("SATURATION MODEL", color = Color(0xFF94A3B8), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(SATURATION_MODELS) { idx, name ->
                                    val isSel = curSatModel == idx
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSel) Color(0xFFEC4899).copy(alpha = 0.25f) else Color(0xFF0F172A),
                                        border = BorderStroke(1.dp, if (isSel) Color(0xFFEC4899) else Color(0xFF1E293B)),
                                        modifier = Modifier.clickable {
                                             haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                             if (isClone) { cSatModel = idx; pMap?.put("satModel", idx.toFloat()) }
                                             else AppState.neuralTransientSaturateModel = idx
                                             syncAllParams()
                                        }
                                    ) {
                                        Text(
                                            name,
                                            color = if (isSel) Color(0xFFF472B6) else Color(0xFF94A3B8),
                                            fontSize = 9.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            fontFamily = NokiaSansFontFamily,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Drive: ${(curSatDrive * 100).toInt()}%", color = Color(0xFF94A3B8), fontSize = 10.sp, fontFamily = NokiaSansFontFamily)
                                Text("Mix: ${(curSatMix * 100).toInt()}%", color = Color(0xFF94A3B8), fontSize = 10.sp, fontFamily = NokiaSansFontFamily)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NeuralGlassSlider(
                                    value = curSatDrive,
                                    onValueChange = {
                                        if (isClone) { cSatDrive = it; pMap?.put("satDrive", it) }
                                        else AppState.neuralTransientSaturateDrive = it
                                        syncAllParams()
                                    },
                                    modifier = Modifier.weight(1f),
                                    activeColor = Color(0xFFEC4899)
                                )
                                NeuralGlassSlider(
                                    value = curSatMix,
                                    onValueChange = {
                                        if (isClone) { cSatMix = it; pMap?.put("satMix", it) }
                                        else AppState.neuralTransientSaturateMix = it
                                        syncAllParams()
                                    },
                                    modifier = Modifier.weight(1f),
                                    activeColor = Color(0xFFDB2777)
                                )
                            }
                        }
                    }
                }
            }

            // ====================================================================
            // 6. MASTER GAINS & TRUE-PEAK LIMITER SAFEGUARD
            // ====================================================================
            item {
                IosGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = Color(0xFF1E293B)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "MASTER GAINS & TRUE-PEAK PROTECTION",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = NokiaSansFontFamily
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Input Gain", color = Color(0xFF94A3B8), fontSize = 9.sp, fontFamily = NokiaSansFontFamily)
                                    Text("${String.format("%+.1f", curInGain)} dB", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                NeuralGlassSlider(
                                    value = curInGain,
                                    onValueChange = {
                                        if (isClone) { cInGain = it; pMap?.put("inGain", it) }
                                        else AppState.neuralTransientInGain = it
                                        syncAllParams()
                                    },
                                    valueRange = -18f..18f,
                                    activeColor = Color(0xFF00F0FF)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Output Gain", color = Color(0xFF94A3B8), fontSize = 9.sp, fontFamily = NokiaSansFontFamily)
                                    Text("${String.format("%+.1f", curOutGain)} dB", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                NeuralGlassSlider(
                                    value = curOutGain,
                                    onValueChange = {
                                        if (isClone) { cOutGain = it; pMap?.put("outGain", it) }
                                        else AppState.neuralTransientOutGain = it
                                        syncAllParams()
                                    },
                                    valueRange = -18f..18f,
                                    activeColor = Color(0xFF00F0FF)
                                )
                            }
                        }

                        // Stereophonic Real-Time VU Meters
                        StereoVuMeterBar(
                            label = "LIVE INPUT RMS",
                            rmsLevel = inputRms,
                            meterColor = Color(0xFF00F0FF)
                        )
                        StereoVuMeterBar(
                            label = "LIVE OUTPUT RMS",
                            rmsLevel = outputRms,
                            meterColor = if (outputRms > 0.95f) Color(0xFFEF4444) else Color(0xFF10B981)
                        )

                        // Limiter Safe Guard Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (curLimiter) Color(0xFF10B981) else Color(0xFF64748B),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("TRUE-PEAK LIMITER SAFEGUARD", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = NokiaSansFontFamily)
                                    Text("Lookahead brickwall protection strictly < 0 dBFS", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
                                }
                            }
                            Switch(
                                checked = curLimiter,
                                onCheckedChange = {
                                    if (isClone) { cLimiter = it; pMap?.put("limiter", if (it) 1f else 0f) }
                                    else AppState.neuralTransientLimiterSafeguard = it
                                    syncAllParams()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF10B981),
                                    checkedTrackColor = Color(0xFF10B981).copy(alpha = 0.3f)
                                )
                            )
                        }
                    }
                }
            }

            // Bottom Spacing for Floating Island
            item {
                Spacer(Modifier.height(80.dp))
            }
        }

        // ====================================================================
        // 7. FLOATING ISLAND QUICK-ACTION PILL (iOS 26 Sticky Bottom Island)
        // ====================================================================
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 16.dp, start = 14.dp, end = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(primaryAccent.copy(alpha = 0.6f), Color(0xFFA855F7).copy(alpha = 0.4f)))),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Delta Audition Button
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (curDeltaMode) Color(0xFFEAB308).copy(alpha = 0.25f) else Color(0xFF1E293B),
                        border = BorderStroke(1.dp, if (curDeltaMode) Color(0xFFF59E0B) else Color(0xFF334155)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val next = !curDeltaMode
                                if (isClone) { cDeltaMode = next; pMap?.put("deltaMode", if (next) 1f else 0f) }
                                else AppState.neuralTransientDeltaMode = next
                                syncAllParams()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Hearing,
                                contentDescription = null,
                                tint = if (curDeltaMode) Color(0xFFFBBF24) else Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (curDeltaMode) "DELTA ON" else "DELTA",
                                color = if (curDeltaMode) Color(0xFFFBBF24) else Color(0xFFCBD5E1),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = NokiaSansFontFamily
                            )
                        }
                    }

                    // Smart AI Auto-Preset Button
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                // Calibrate optimal settings for the recognized transient type
                                when (detectedAttackIdx) {
                                    0 -> { // Kick
                                        if (isClone) {
                                            cPunchAmount = 0.65f; pMap?.put("punchAmount", 0.65f)
                                            cSoftAmount = 0.20f; pMap?.put("softAmount", 0.20f)
                                            cSatDrive = 0.40f; pMap?.put("satDrive", 0.40f)
                                            cSatModel = 3; pMap?.put("satModel", 3f)
                                        } else {
                                            AppState.neuralTransientPunchAmount = 0.65f
                                            AppState.neuralTransientSoftAmount = 0.20f
                                            AppState.neuralTransientSaturateDrive = 0.40f
                                            AppState.neuralTransientSaturateModel = 3 // Punch Drive
                                        }
                                    }
                                    1 -> { // Snare
                                        if (isClone) {
                                            cPunchAmount = 0.55f; pMap?.put("punchAmount", 0.55f)
                                            cTextureAmount = 0.45f; pMap?.put("textureAmount", 0.45f)
                                            cSatModel = 1; pMap?.put("satModel", 1f)
                                        } else {
                                            AppState.neuralTransientPunchAmount = 0.55f
                                            AppState.neuralTransientTextureAmount = 0.45f
                                            AppState.neuralTransientSaturateModel = 1 // Tube
                                        }
                                    }
                                    3 -> { // Hi-Hat
                                        if (isClone) {
                                            cPunchAmount = 0.30f; pMap?.put("punchAmount", 0.30f)
                                            cSoftAmount = 0.60f; pMap?.put("softAmount", 0.60f)
                                            cTextureAmount = 0.25f; pMap?.put("textureAmount", 0.25f)
                                        } else {
                                            AppState.neuralTransientPunchAmount = 0.30f
                                            AppState.neuralTransientSoftAmount = 0.60f
                                            AppState.neuralTransientTextureAmount = 0.25f
                                        }
                                    }
                                    else -> {
                                        if (isClone) {
                                            cPunchAmount = 0.50f; pMap?.put("punchAmount", 0.50f)
                                            cSoftAmount = 0.35f; pMap?.put("softAmount", 0.35f)
                                        } else {
                                            AppState.neuralTransientPunchAmount = 0.50f
                                            AppState.neuralTransientSoftAmount = 0.35f
                                        }
                                    }
                                }
                                syncAllParams()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "AI PRESET",
                                color = Color(0xFFBAE6FD),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = NokiaSansFontFamily
                            )
                        }
                    }

                    // Force Test Mode / Calibration Button
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (curForceTestMode) Color(0xFFEF4444).copy(alpha = 0.25f) else Color(0xFF1E293B),
                        border = BorderStroke(1.dp, if (curForceTestMode) Color(0xFFEF4444) else Color(0xFF334155)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val next = !curForceTestMode
                                if (isClone) { cForceTestMode = next; pMap?.put("forceTestMode", if (next) 1f else 0f) }
                                else AppState.neuralTransientForceTestMode = next
                                syncAllParams()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Science,
                                contentDescription = null,
                                tint = if (curForceTestMode) Color(0xFFFCA5A5) else Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (curForceTestMode) "TEST ON" else "AUDIT",
                                color = if (curForceTestMode) Color(0xFFFCA5A5) else Color(0xFFCBD5E1),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = NokiaSansFontFamily
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// REUSABLE iOS 26 GLASS COMPONENTS & ANIMATIONS
// ============================================================================

@Composable
private fun IosGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Color(0xFF1E293B),
    ambientGlow: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Brush.verticalGradient(listOf(borderColor, borderColor.copy(alpha = 0.2f)))),
        shadowElevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.radialGradient(
                        colors = listOf(ambientGlow, Color.Transparent),
                        center = Offset(0f, 0f),
                        radius = 400f
                    )
                )
        ) {
            content()
        }
    }
}

@Composable
private fun IosGlassBadge(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            label,
            color = color,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = NokiaSansFontFamily,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun IosModeCard(
    title: String,
    tagline: String,
    accentColor: Color,
    icon: ImageVector,
    isEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    IosGlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isEnabled) accentColor.copy(alpha = 0.6f) else Color(0xFF1E293B),
        ambientGlow = if (isEnabled) accentColor.copy(alpha = 0.12f) else Color.Transparent
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = if (isEnabled) accentColor.copy(alpha = 0.2f) else Color(0xFF1E293B),
                        border = BorderStroke(1.dp, if (isEnabled) accentColor else Color(0xFF334155)),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (isEnabled) accentColor else Color(0xFF64748B),
                            modifier = Modifier.padding(5.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            title,
                            color = if (isEnabled) accentColor else Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = NokiaSansFontFamily
                        )
                        Text(
                            tagline,
                            color = Color(0xFF64748B),
                            fontSize = 8.sp,
                            fontFamily = NokiaSansFontFamily
                        )
                    }
                }

                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = accentColor,
                        checkedTrackColor = accentColor.copy(alpha = 0.35f)
                    )
                )
            }

            AnimatedVisibility(
                visible = isEnabled,
                enter = fadeIn() + expandVertically(animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    content()
                }
            }
        }
    }
}

/**
 * Animated Neural Synapse / Core Icon with orbiting particle ring
 */
@Composable
private fun AnimatedNeuralCoreIcon(
    isActive: Boolean,
    transientLevel: Float,
    tint: Color
) {
    val shouldAnimate = isActive && AppState.isAudioPlaying
    val rotation = if (shouldAnimate) {
        val infiniteTransition = rememberInfiniteTransition(label = "core_anim")
        val rot by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(4000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "core_rot"
        )
        rot
    } else 0f

    val scale by animateFloatAsState(
        targetValue = if (isActive && transientLevel > 0.05f) 1.25f else 1.0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "core_scale"
    )
    val glowColorsActive = remember(tint) { listOf(tint.copy(alpha = 0.6f), Color.Transparent) }
    val glowColorsIdle = remember(tint) { listOf(tint.copy(alpha = 0.15f), Color.Transparent) }

    Box(
        modifier = Modifier.size(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.width / 2f) - 2.dp.toPx()

            // Outer Orbit
            if (isActive) {
                drawCircle(
                    color = tint.copy(alpha = 0.3f),
                    radius = radius,
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), rotation))
                )
            }

            // Core Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isActive) glowColorsActive else glowColorsIdle,
                    center = center,
                    radius = (radius * scale).coerceAtLeast(1f)
                )
            )
        }

        Icon(
            Icons.Default.Bolt,
            contentDescription = null,
            tint = if (isActive) tint else Color(0xFF64748B),
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * Interactive Neural Transient Radar & Orb with Live Shockwaves and Spectral Wave
 */
@Composable
private fun NeuralTransientOrbCanvas(
    spectrumData: FloatArray,
    transientActivity: Float,
    spectralCentroid: Float,
    crestFactor: Float,
    accentColor: Color,
    targetLow: Float,
    targetHigh: Float,
    isTargetActive: Boolean,
    onCalipersAdjusted: (Float, Float) -> Unit
) {
    val pulseAngle = if (AppState.isAudioPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(animation = tween(6000, easing = LinearEasing)),
            label = "pulse_angle"
        )
        angle
    } else 0f

    val specPath = remember { Path() }
    val strokePath = remember { Path() }
    val specFillBrush = remember(accentColor) {
        Brush.verticalGradient(colors = listOf(accentColor.copy(alpha = 0.35f), Color.Transparent))
    }
    val orbCoreColors = remember(accentColor) {
        listOf(Color.White.copy(alpha = 0.9f), accentColor.copy(alpha = 0.7f), Color.Transparent)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF070B12))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val normX = (offset.x / size.width).coerceIn(0f, 1f)
                    val freq = 20.0 * (20000.0 / 20.0).pow(normX.toDouble())
                    val halfOctave = 1.414
                    val low = (freq / halfOctave).toFloat().coerceIn(20f, 19000f)
                    val high = (freq * halfOctave).toFloat().coerceIn(low + 50f, 20000f)
                    onCalipersAdjusted(low, high)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f

            // 1. Grid Lines
            val gridColor = Color(0xFF1E293B).copy(alpha = 0.6f)
            drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), 1f)
            drawLine(gridColor, Offset(cx, 0f), Offset(cx, h), 1f)

            // 2. 64-bin FFT Spectrum Fill
            if (spectrumData.isNotEmpty()) {
                specPath.reset()
                strokePath.reset()
                specPath.moveTo(0f, h)
                val step = w / (spectrumData.size - 1).toFloat()
                for (i in spectrumData.indices) {
                    val mag = spectrumData[i].coerceIn(0f, 1f)
                    val x = i * step
                    val y = h - (mag * (h - 20f))
                    specPath.lineTo(x, y)
                    if (i == 0) strokePath.moveTo(x, y) else strokePath.lineTo(x, y)
                }
                specPath.lineTo(w, h)
                specPath.close()

                drawPath(path = specPath, brush = specFillBrush)
                drawPath(
                    path = strokePath,
                    color = accentColor.copy(alpha = 0.8f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // 3. Central Morphing Neural Orb & Shockwave
            val baseRadius = 24.dp.toPx()
            val transientBoost = transientActivity * 20.dp.toPx()
            val orbRadius = baseRadius + transientBoost

            if (transientActivity > 0.08f) {
                drawCircle(
                    color = accentColor.copy(alpha = (transientActivity * 0.4f).coerceIn(0f, 0.6f)),
                    radius = orbRadius * 1.6f,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFFA855F7).copy(alpha = (transientActivity * 0.25f).coerceIn(0f, 0.4f)),
                    radius = orbRadius * 2.2f,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = orbCoreColors,
                    center = Offset(cx, cy),
                    radius = orbRadius.coerceAtLeast(1f)
                )
            )

            // Orbiting Particles
            val numParticles = 6
            val orbitR = orbRadius * 1.25f
            val dotR = 2.5.dp.toPx()
            for (p in 0 until numParticles) {
                val angle = Math.toRadians((pulseAngle + p * (360f / numParticles)).toDouble())
                val px = cx + cos(angle).toFloat() * orbitR
                val py = cy + sin(angle).toFloat() * orbitR
                drawCircle(
                    color = Color(0xFF00F0FF),
                    radius = dotR,
                    center = Offset(px, py)
                )
            }

            // 4. Target Band Calipers
            if (isTargetActive) {
                val minF = 20.0
                val maxF = 20000.0
                val lowNorm = (ln(targetLow.toDouble() / minF) / ln(maxF / minF)).toFloat().coerceIn(0f, 1f)
                val highNorm = (ln(targetHigh.toDouble() / minF) / ln(maxF / minF)).toFloat().coerceIn(0f, 1f)
                val lowX = lowNorm * w
                val highX = highNorm * w

                // Shaded region between calipers
                drawRect(
                    color = Color(0xFFA855F7).copy(alpha = 0.18f),
                    topLeft = Offset(lowX, 0f),
                    size = Size(max(0f, highX - lowX), h)
                )

                // Caliper Lines
                drawLine(Color(0xFF00F0FF), Offset(lowX, 0f), Offset(lowX, h), 2.dp.toPx())
                drawLine(Color(0xFFA855F7), Offset(highX, 0f), Offset(highX, h), 2.dp.toPx())
            }
        }
    }
}

/**
 * iOS 26 Tactile Liquid Rotary Knob with angle tracking & central readout
 * Fully lock-free, consumes touches to prevent parent pager/scroll hijacking
 */
@Composable
private fun TactileLiquidKnob(
    label: String,
    value: Float,
    displayValue: String,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(86.dp)
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        var accumVal = currentValue.coerceIn(0f, 1f)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }

                            val dy = change.position.y - change.previousPosition.y
                            val dx = change.position.x - change.previousPosition.x
                            val dragDelta = -dy * 0.007f + dx * 0.004f

                            if (abs(dragDelta) > 0.0001f) {
                                change.consume()
                                accumVal = (accumVal + dragDelta).coerceIn(0f, 1f)
                                currentOnChange(accumVal)
                            }
                        }
                        isDragging = false
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = (size.width / 2f) - 6.dp.toPx()

                // Background Bevel Circle
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1E293B), Color(0xFF0B132B)),
                        center = center,
                        radius = radius
                    )
                )

                // Outer Hairline Ring
                drawCircle(
                    color = Color(0xFF334155),
                    radius = radius,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Arc Track (-135 to +135 deg = 270 deg range)
                val startAngle = 135f
                val sweepAngle = 270f * value.coerceIn(0f, 1f)

                // Background track
                drawArc(
                    color = Color(0xFF1E293B).copy(alpha = 0.8f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Active Arc Track
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(accentColor.copy(alpha = 0.4f), accentColor),
                        center = center
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Needle Indicator
                val needleAngle = Math.toRadians((startAngle + sweepAngle).toDouble())
                val needleStart = Offset(
                    center.x + cos(needleAngle).toFloat() * (radius * 0.35f),
                    center.y + sin(needleAngle).toFloat() * (radius * 0.35f)
                )
                val needleEnd = Offset(
                    center.x + cos(needleAngle).toFloat() * (radius * 0.88f),
                    center.y + sin(needleAngle).toFloat() * (radius * 0.88f)
                )
                drawLine(
                    color = if (isDragging) Color.White else accentColor,
                    start = needleStart,
                    end = needleEnd,
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Digital value inside knob
            Text(
                displayValue,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = NokiaSansFontFamily
            )
        }

        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = Color(0xFF94A3B8),
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = NokiaSansFontFamily,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * iOS 26 Sliding Glass Capsule Segmented Control
 */
@Composable
private fun IosSlidingCapsuleBar(
    items: List<String>,
    selectedIndex: Int,
    activeColor: Color,
    onSelect: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF090D16),
        border = BorderStroke(1.dp, Color(0xFF1E293B)),
        modifier = Modifier.fillMaxWidth()
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(items) { index, item ->
                val isSelected = index == selectedIndex
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) activeColor.copy(alpha = 0.22f) else Color.Transparent,
                    border = BorderStroke(1.dp, if (isSelected) activeColor else Color.Transparent),
                    modifier = Modifier.clickable { onSelect(index) }
                ) {
                    Text(
                        item,
                        color = if (isSelected) Color.White else Color(0xFF64748B),
                        fontSize = 9.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        fontFamily = NokiaSansFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NeuralDecisionBar(label: String, value: Float, color: Color) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 8.sp, fontWeight = FontWeight.Medium, fontFamily = NokiaSansFontFamily)
            Text("${(value * 100).toInt()}%", color = color, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = NokiaSansFontFamily)
        }
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(Color(0xFF1E2838))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun StereoVuMeterBar(
    label: String,
    rmsLevel: Float,
    meterColor: Color
) {
    val norm = rmsLevel.coerceIn(0f, 1f)
    val db = if (rmsLevel > 1e-4f) (20.0 * log10(rmsLevel.toDouble())).toFloat() else -60f

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
            Text(
                if (db <= -58f) "-∞ dB" else "${String.format("%+.1f", db)} dB",
                color = meterColor,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = NokiaSansFontFamily
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF0F172A))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(norm)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF10B981), Color(0xFFFBBF24), Color(0xFFEF4444))
                        )
                    )
            )
        }
    }
}

/**
 * Touch-prioritized non-locking slider that consumes gestures and prevents parent pagers from hijacking
 */
@Composable
private fun NeuralGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeColor: Color = Color(0xFF00F0FF)
) {
    val haptic = LocalHapticFeedback.current
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)

    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive
    val rangeSpan = (maxVal - minVal).coerceAtLeast(1e-4f)
    val fraction = ((currentValue - minVal) / rangeSpan).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val newFrac = (down.position.x / w).coerceIn(0f, 1f)
                    currentOnChange(minVal + newFrac * rangeSpan)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        val dragFrac = (change.position.x / w).coerceIn(0f, 1f)
                        currentOnChange(minVal + dragFrac * rangeSpan)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
            val trackH = 4.dp.toPx()
            val centerY = size.height / 2f
            val trackW = size.width

            // Track background
            drawRoundRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(0f, centerY - trackH / 2f),
                size = Size(trackW, trackH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f, trackH / 2f)
            )

            // Active track fill
            val activeW = trackW * fraction
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, centerY - trackH / 2f),
                size = Size(activeW, trackH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f, trackH / 2f)
            )

            // Glass thumb
            val thumbX = trackW * fraction
            val thumbRadius = 8.dp.toPx()
            drawCircle(
                color = Color(0xFF0F172A),
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = activeColor,
                radius = thumbRadius,
                center = Offset(thumbX, centerY),
                style = Stroke(width = 2.5.dp.toPx())
            )
            drawCircle(
                color = Color.White,
                radius = 3.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
        }
    }
}
