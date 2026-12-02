package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.ui.theme.NokiaSansFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

/**
 * DSP: VULF COMPRESSOR - AUDIOPHILE LO-FI MASTERING COMPRESSOR UI
 * Inspired by Goodhertz Vulf Compressor & Boss SP-303 Vinyl Sim.
 * 
 * Optimized for portrait mobile smartphone displays with zero horizontal overflow,
 * fluid 60/120Hz gesture response, tactile haptic detents, and real-time vinyl orbit telemetry.
 */
@Composable
fun VulfCompressorControls(
    module: DspModuleState? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params
    val sMap = module?.stringParams

    var cBypass by remember(stateKey, module?.bypassed) { mutableStateOf(module?.bypassed ?: false) }
    var cAmount by remember(stateKey) { mutableFloatStateOf(pMap?.get("amount") ?: 0.60f) }
    var cSpeed by remember(stateKey) { mutableFloatStateOf(pMap?.get("speed") ?: 0.55f) }
    var cMix by remember(stateKey) { mutableFloatStateOf(pMap?.get("mix") ?: 1.0f) }
    var cCrunch by remember(stateKey) { mutableFloatStateOf(pMap?.get("crunch") ?: 0.35f) }
    var cWow by remember(stateKey) { mutableFloatStateOf(pMap?.get("wow") ?: 0.20f) }
    var cFlutter by remember(stateKey) { mutableFloatStateOf(pMap?.get("flutter") ?: 0.15f) }
    var cNoise by remember(stateKey) { mutableFloatStateOf(pMap?.get("noise") ?: 0.10f) }
    var cNoiseMode by remember(stateKey) { mutableIntStateOf((pMap?.get("noiseMode") ?: 1f).toInt()) }
    var cNoiseDuck by remember(stateKey) { mutableFloatStateOf(pMap?.get("noiseDuck") ?: 0.75f) }
    var cLoss by remember(stateKey) { mutableFloatStateOf(pMap?.get("loss") ?: 0.10f) }
    var cHighCutHz by remember(stateKey) { mutableFloatStateOf(pMap?.get("highCut") ?: 18000f) }
    var cLowCutHz by remember(stateKey) { mutableFloatStateOf(pMap?.get("lowCut") ?: 30f) }
    var cSidechainHpfHz by remember(stateKey) { mutableFloatStateOf(pMap?.get("scHpf") ?: 90f) }
    var cStereoLink by remember(stateKey) { mutableFloatStateOf(pMap?.get("stereoLink") ?: 0.85f) }
    var cOutGainDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("outGain") ?: 0.0f) }
    var cOversampling by remember(stateKey) { mutableIntStateOf((pMap?.get("oversampling") ?: 2f).toInt()) }
    var cWarmth by remember(stateKey) { mutableFloatStateOf(pMap?.get("warmth") ?: 0.40f) }

    val curBypass = if (isClone) cBypass else AppState.vulfCompBypass
    val curAmount = if (isClone) cAmount else AppState.vulfCompAmount
    val curSpeed = if (isClone) cSpeed else AppState.vulfCompSpeed
    val curMix = if (isClone) cMix else AppState.vulfCompMix
    val curCrunch = if (isClone) cCrunch else AppState.vulfCompCrunch
    val curWow = if (isClone) cWow else AppState.vulfCompWow
    val curFlutter = if (isClone) cFlutter else AppState.vulfCompFlutter
    val curNoise = if (isClone) cNoise else AppState.vulfCompNoise
    val curNoiseMode = if (isClone) cNoiseMode else AppState.vulfCompNoiseMode
    val curNoiseDuck = if (isClone) cNoiseDuck else AppState.vulfCompNoiseDuck
    val curLoss = if (isClone) cLoss else AppState.vulfCompLoss
    val curHighCutHz = if (isClone) cHighCutHz else AppState.vulfCompHighCutHz
    val curLowCutHz = if (isClone) cLowCutHz else AppState.vulfCompLowCutHz
    val curSidechainHpfHz = if (isClone) cSidechainHpfHz else AppState.vulfCompSidechainHpfHz
    val curStereoLink = if (isClone) cStereoLink else AppState.vulfCompStereoLink
    val curOutGainDb = if (isClone) cOutGainDb else AppState.vulfCompOutGainDb
    val curOversampling = if (isClone) cOversampling else AppState.vulfCompOversampling
    val curWarmth = if (isClone) cWarmth else AppState.vulfCompAnalogWarmth

    // Live Telemetry state (0: GR dB, 1: InPeakL, 2: InPeakR, 3: OutPeakL, 4: OutPeakR, 5: InRms, 6: OutRms, 7: WowL, 8: WowR, 9: Flutter, 10: CrunchHarmonics, 11: NoiseFloor, 12: ScLevelDb, 13: ScIntensity)
    var telemetry by remember(stateKey) { mutableStateOf(FloatArray(14)) }
    var transferCurve by remember(stateKey) { mutableStateOf(FloatArray(64)) }
    var selectedPresetName by remember(stateKey) { mutableStateOf(sMap?.get("vulfPreset") ?: "Vulf Classic SP-303") }

    fun syncAllParams() {
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(17, slotId) {
                DspNative.setVulfCompressorBypass(if (isClone) cBypass else AppState.vulfCompBypass)
                DspNative.setVulfCompressorAllParams(
                    comp = if (isClone) cAmount else AppState.vulfCompAmount,
                    speed = if (isClone) cSpeed else AppState.vulfCompSpeed,
                    mix = if (isClone) cMix else AppState.vulfCompMix,
                    crunch = if (isClone) cCrunch else AppState.vulfCompCrunch,
                    wow = if (isClone) cWow else AppState.vulfCompWow,
                    flutter = if (isClone) cFlutter else AppState.vulfCompFlutter,
                    noise = if (isClone) cNoise else AppState.vulfCompNoise,
                    noiseMode = if (isClone) cNoiseMode else AppState.vulfCompNoiseMode,
                    noiseDuck = if (isClone) cNoiseDuck else AppState.vulfCompNoiseDuck,
                    loss = if (isClone) cLoss else AppState.vulfCompLoss,
                    highCut = if (isClone) cHighCutHz else AppState.vulfCompHighCutHz,
                    lowCut = if (isClone) cLowCutHz else AppState.vulfCompLowCutHz,
                    sidechainHpf = if (isClone) cSidechainHpfHz else AppState.vulfCompSidechainHpfHz,
                    stereoLink = if (isClone) cStereoLink else AppState.vulfCompStereoLink,
                    outGainDb = if (isClone) cOutGainDb else AppState.vulfCompOutGainDb,
                    oversampling = if (isClone) cOversampling else AppState.vulfCompOversampling,
                    analogWarmth = if (isClone) cWarmth else AppState.vulfCompAnalogWarmth
                )
            }
        } catch (ignored: Throwable) {}
    }

    val telemPool = remember(stateKey) { arrayOf(FloatArray(14), FloatArray(14)) }
    val curvePool = remember(stateKey) { arrayOf(FloatArray(64), FloatArray(64)) }

    LaunchedEffect(stateKey, AppState.isAudioPlaying, curBypass) {
        syncAllParams()
        var idx = 0
        try {
            if (DspNative.isNativeLoaded) {
                DspNative.withInstance(17, slotId) {
                    DspNative.getVulfCompressorTelemetry(telemPool[idx])
                    DspNative.getVulfCompressorCurve(curvePool[idx])
                }
                telemetry = telemPool[idx]
                transferCurve = curvePool[idx]
            }
        } catch (ignored: Throwable) {}

        if (!AppState.isAudioPlaying || curBypass) return@LaunchedEffect

        while (isActive) {
            delay(33) // ~30 FPS telemetry polling without per-frame heap allocations
            idx = 1 - idx
            try {
                if (DspNative.isNativeLoaded) {
                    DspNative.withInstance(17, slotId) {
                        DspNative.getVulfCompressorTelemetry(telemPool[idx])
                        DspNative.getVulfCompressorCurve(curvePool[idx])
                    }
                    telemetry = telemPool[idx]
                    transferCurve = curvePool[idx]
                }
            } catch (ignored: Throwable) {}
        }
    }

    // Goodhertz Vulf signature color palette (Cream Beige, Crimson Red, Warm Amber, Vinyl Obsidian)
    val vulfRed = Color(0xFFE53935)
    val vulfAmber = Color(0xFFFFB300)
    val vulfCream = Color(0xFFF7F3E9)
    val vulfDarkBg = Color(0xFF0C0E14)
    val vulfCardBg = Color(0xFF141824)
    val vulfBorder = Color(0xFF283046)

    val grDb = telemetry.getOrElse(0) { 0f }
    val inPeakL = telemetry.getOrElse(1) { 0f }
    val inPeakR = telemetry.getOrElse(2) { 0f }
    val outPeakL = telemetry.getOrElse(3) { 0f }
    val outPeakR = telemetry.getOrElse(4) { 0f }
    val wowOffsetL = telemetry.getOrElse(7) { 0f }
    val wowOffsetR = telemetry.getOrElse(8) { 0f }
    val flutterOffset = telemetry.getOrElse(9) { 0f }
    val scLevelDb = telemetry.getOrElse(12) { -96f }
    val scIntensity = telemetry.getOrElse(13) { 0f }
    val isLimiting = outPeakL > 0.98f || outPeakR > 0.98f

    // Layout designed specifically for portrait smartphone touch UX
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(vulfDarkBg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // =========================================================================
            // 1. VULF HEADER BANNER & PRESET SELECTOR
            // =========================================================================
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = vulfCardBg,
                    border = BorderStroke(1.dp, vulfRed.copy(alpha = 0.45f))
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
                                    color = vulfRed.copy(alpha = 0.2f),
                                    border = BorderStroke(1.2.dp, vulfRed),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Album,
                                        contentDescription = null,
                                        tint = vulfRed,
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        if (isClone) "VULF COMPRESSOR #${slotId + 1}" else "VULF COMPRESSOR",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = NokiaSansFontFamily,
                                        letterSpacing = 0.6.sp
                                    )
                                    Text(
                                        "Goodhertz & SP-303 Vinyl Sim DSP",
                                        color = vulfAmber,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // HQ Oversampling toggle
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (curOversampling > 1) vulfAmber.copy(alpha = 0.2f) else Color(0xFF1E2333),
                                    border = BorderStroke(1.dp, if (curOversampling > 1) vulfAmber else vulfBorder),
                                    modifier = Modifier.clickable {
                                        val nextOs = if (curOversampling == 4) 1 else curOversampling * 2
                                        if (isClone) { cOversampling = nextOs; pMap?.put("oversampling", nextOs.toFloat()) }
                                        else AppState.vulfCompOversampling = nextOs
                                        syncAllParams()
                                        TactileHaptics.performTick(context, haptic)
                                    }
                                ) {
                                    Text(
                                        "${curOversampling}X HQ",
                                        color = if (curOversampling > 1) vulfAmber else Color.Gray,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }

                                // Bypass Switch
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (!curBypass) vulfRed.copy(alpha = 0.25f) else Color(0xFF1E2333),
                                    border = BorderStroke(1.dp, if (!curBypass) vulfRed else Color.Gray.copy(alpha = 0.4f)),
                                    modifier = Modifier.clickable {
                                        val next = !curBypass
                                        if (isClone) cBypass = next else AppState.vulfCompBypass = next
                                        module?.bypassed = next
                                        syncAllParams()
                                        TactileHaptics.performDetent(context, haptic)
                                    }
                                ) {
                                    Text(
                                        if (!curBypass) "ACTIVE" else "BYPASS",
                                        color = if (!curBypass) vulfRed else Color.Gray,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        fun applyVulfValues(
                            amount: Float, speed: Float, mix: Float, crunch: Float,
                            wow: Float, flutter: Float, noise: Float, noiseMode: Int,
                            noiseDuck: Float, loss: Float, highCut: Float, lowCut: Float,
                            scHpf: Float, stereoLink: Float, outGain: Float
                        ) {
                            if (isClone) {
                                cAmount = amount; pMap?.put("amount", amount)
                                cSpeed = speed; pMap?.put("speed", speed)
                                cMix = mix; pMap?.put("mix", mix)
                                cCrunch = crunch; pMap?.put("crunch", crunch)
                                cWow = wow; pMap?.put("wow", wow)
                                cFlutter = flutter; pMap?.put("flutter", flutter)
                                cNoise = noise; pMap?.put("noise", noise)
                                cNoiseMode = noiseMode; pMap?.put("noiseMode", noiseMode.toFloat())
                                cNoiseDuck = noiseDuck; pMap?.put("noiseDuck", noiseDuck)
                                cLoss = loss; pMap?.put("loss", loss)
                                cHighCutHz = highCut; pMap?.put("highCut", highCut)
                                cLowCutHz = lowCut; pMap?.put("lowCut", lowCut)
                                cSidechainHpfHz = scHpf; pMap?.put("scHpf", scHpf)
                                cStereoLink = stereoLink; pMap?.put("stereoLink", stereoLink)
                                cOutGainDb = outGain; pMap?.put("outGain", outGain)
                            } else {
                                AppState.vulfCompAmount = amount
                                AppState.vulfCompSpeed = speed
                                AppState.vulfCompMix = mix
                                AppState.vulfCompCrunch = crunch
                                AppState.vulfCompWow = wow
                                AppState.vulfCompFlutter = flutter
                                AppState.vulfCompNoise = noise
                                AppState.vulfCompNoiseMode = noiseMode
                                AppState.vulfCompNoiseDuck = noiseDuck
                                AppState.vulfCompLoss = loss
                                AppState.vulfCompHighCutHz = highCut
                                AppState.vulfCompLowCutHz = lowCut
                                AppState.vulfCompSidechainHpfHz = scHpf
                                AppState.vulfCompStereoLink = stereoLink
                                AppState.vulfCompOutGainDb = outGain
                            }
                        }

                        // Curated Presets Horizontal Scrollable Chips
                        val presets = listOf(
                            "Vulf Classic SP-303" to {
                                applyVulfValues(0.70f, 0.65f, 1.0f, 0.45f, 0.25f, 0.18f, 0.12f, 1, 0.85f, 0.15f, 16000f, 35f, 100f, 0.85f, 1.5f)
                            },
                            "Tokyo Lo-Fi Beat" to {
                                applyVulfValues(0.55f, 0.40f, 0.90f, 0.50f, 0.40f, 0.30f, 0.18f, 1, 0.70f, 0.35f, 12000f, 50f, 120f, 0.50f, 0.0f)
                            },
                            "Beastie 808 Slam" to {
                                applyVulfValues(0.85f, 0.80f, 0.65f, 0.60f, 0.05f, 0.05f, 0.02f, 0, 0.90f, 0.0f, 20000f, 20f, 65f, 1.0f, 3.0f)
                            },
                            "Cassette Warmth Glue" to {
                                applyVulfValues(0.35f, 0.30f, 1.0f, 0.25f, 0.15f, 0.22f, 0.08f, 0, 0.60f, 0.05f, 17500f, 25f, 80f, 0.90f, 0.5f)
                            },
                            "Wobbly Rhodes & Keys" to {
                                applyVulfValues(0.45f, 0.50f, 1.0f, 0.35f, 0.55f, 0.40f, 0.10f, 1, 0.50f, 0.20f, 14000f, 40f, 110f, 0.30f, 1.0f)
                            },
                            "Extreme Pump Master" to {
                                applyVulfValues(0.95f, 0.90f, 1.0f, 0.70f, 0.10f, 0.10f, 0.15f, 1, 0.95f, 0.25f, 15000f, 30f, 140f, 0.70f, 2.0f)
                            }
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            presets.forEach { (name, applyPreset) ->
                                val isSelected = selectedPresetName == name
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) vulfRed.copy(alpha = 0.3f) else Color(0xFF181C28),
                                    border = BorderStroke(1.dp, if (isSelected) vulfRed else vulfBorder),
                                    modifier = Modifier.clickable {
                                        selectedPresetName = name
                                        sMap?.put("vulfPreset", name)
                                        applyPreset()
                                        syncAllParams()
                                        TactileHaptics.performDetent(context, haptic)
                                    }
                                ) {
                                    Text(
                                        name,
                                        color = if (isSelected) Color.White else Color.LightGray,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 2. HERO VINYL ORBIT RADAR & LIVE GAIN REDUCTION METER
            // =========================================================================
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0F121C),
                    border = BorderStroke(1.dp, vulfBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Title & Status
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "VINYL SIM DYNAMICS & WARBLE RADAR",
                                color = vulfCream.copy(alpha = 0.7f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isLimiting) {
                                    Text(
                                        "PEAK CEILING",
                                        color = Color(0xFFFF1744),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(end = 6.dp)
                                    )
                                }
                                Text(
                                    String.format(java.util.Locale.US, "GR %+.1f dB", grDb),
                                    color = if (grDb < -6f) vulfRed else vulfAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // Custom Interactive Vinyl & Warble Canvas
                        VulfVinylOrbitCanvas(
                            grDb = grDb,
                            inPeakL = inPeakL,
                            inPeakR = inPeakR,
                            outPeakL = outPeakL,
                            outPeakR = outPeakR,
                            wowOffsetL = wowOffsetL,
                            wowOffsetR = wowOffsetR,
                            flutterOffset = flutterOffset,
                            compAmount = curAmount,
                            crunch = curCrunch,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF080A10))
                        )

                        // Precision Dual Real-Time Feedback Meter (Sidechain Trigger Intensity & Gain Reduction)
                        VulfGainReductionBar(
                            grDb = grDb,
                            scLevelDb = scLevelDb,
                            scIntensity = scIntensity,
                            sidechainHpfHz = curSidechainHpfHz,
                            compAmount = curAmount
                        )
                    }
                }
            }

            // =========================================================================
            // 3. MAIN 4 HERO KNOBS (COMP, SPEED, CRUNCH, MIX)
            // =========================================================================
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = vulfCardBg,
                    border = BorderStroke(1.dp, vulfBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "CORE COMPRESSION & CHARACTER",
                            color = vulfAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // COMP KNOB
                            TactileArcKnob(
                                label = "COMP",
                                value = curAmount,
                                onValueChange = {
                                    if (isClone) { cAmount = it; pMap?.put("amount", it) }
                                    else AppState.vulfCompAmount = it
                                    syncAllParams()
                                },
                                unit = "%",
                                activeColor = vulfRed,
                                size = 68.dp
                            )

                            // SPEED KNOB
                            TactileArcKnob(
                                label = "SPEED",
                                value = curSpeed,
                                onValueChange = {
                                    if (isClone) { cSpeed = it; pMap?.put("speed", it) }
                                    else AppState.vulfCompSpeed = it
                                    syncAllParams()
                                },
                                unit = "%",
                                activeColor = vulfAmber,
                                size = 68.dp
                            )

                            // CRUNCH KNOB
                            TactileArcKnob(
                                label = "CRUNCH",
                                value = curCrunch,
                                onValueChange = {
                                    if (isClone) { cCrunch = it; pMap?.put("crunch", it) }
                                    else AppState.vulfCompCrunch = it
                                    syncAllParams()
                                },
                                unit = "%",
                                activeColor = Color(0xFFFF7043),
                                size = 68.dp
                            )

                            // MIX KNOB
                            TactileArcKnob(
                                label = "MIX",
                                value = curMix,
                                onValueChange = {
                                    if (isClone) { cMix = it; pMap?.put("mix", it) }
                                    else AppState.vulfCompMix = it
                                    syncAllParams()
                                },
                                unit = "%",
                                activeColor = Color(0xFF00E5FF),
                                size = 68.dp
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // 4. TAPE / VINYL MODULATION (WOW, FLUTTER, NOISE, DUCK)
            // =========================================================================
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = vulfCardBg,
                    border = BorderStroke(1.dp, vulfBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "TAPE & VINYL PITCH WARBLE",
                                color = vulfCream,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )

                            // Noise Mode Selector
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                val modes = listOf("CASSETTE", "VINYL", "DIGITAL")
                                modes.forEachIndexed { index, modeName ->
                                    val isSelected = curNoiseMode == index
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSelected) vulfAmber.copy(alpha = 0.25f) else Color(0xFF181C28),
                                        border = BorderStroke(0.8.dp, if (isSelected) vulfAmber else vulfBorder),
                                        modifier = Modifier.clickable {
                                            if (isClone) { cNoiseMode = index; pMap?.put("noiseMode", index.toFloat()) }
                                            else AppState.vulfCompNoiseMode = index
                                            syncAllParams()
                                            TactileHaptics.performTick(context, haptic)
                                        }
                                    ) {
                                        Text(
                                            modeName,
                                            color = if (isSelected) vulfAmber else Color.Gray,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // WOW Slider
                        TactileControlSlider(
                            label = "WOW",
                            value = curWow,
                            onValueChange = {
                                if (isClone) { cWow = it; pMap?.put("wow", it) }
                                else AppState.vulfCompWow = it
                                syncAllParams()
                            },
                            unit = "%",
                            displayMultiplier = 100f,
                            activeColor = vulfAmber
                        )

                        // FLUTTER Slider
                        TactileControlSlider(
                            label = "FLUTTER",
                            value = curFlutter,
                            onValueChange = {
                                if (isClone) { cFlutter = it; pMap?.put("flutter", it) }
                                else AppState.vulfCompFlutter = it
                                syncAllParams()
                            },
                            unit = "%",
                            displayMultiplier = 100f,
                            activeColor = Color(0xFFFF9800)
                        )

                        // NOISE LEVEL Slider
                        TactileControlSlider(
                            label = "NOISE",
                            value = curNoise,
                            onValueChange = {
                                if (isClone) { cNoise = it; pMap?.put("noise", it) }
                                else AppState.vulfCompNoise = it
                                syncAllParams()
                            },
                            unit = "%",
                            displayMultiplier = 100f,
                            activeColor = Color(0xFFB0BEC5)
                        )

                        // NOISE DUCK Slider (SP-303 breathing noise floor)
                        TactileControlSlider(
                            label = "DUCKING",
                            value = curNoiseDuck,
                            onValueChange = {
                                if (isClone) { cNoiseDuck = it; pMap?.put("noiseDuck", it) }
                                else AppState.vulfCompNoiseDuck = it
                                syncAllParams()
                            },
                            unit = "%",
                            displayMultiplier = 100f,
                            activeColor = vulfRed
                        )
                    }
                }
            }

            // =========================================================================
            // 5. DEGRADATION & FILTER MATRIX (LOSS, HIGH/LOW CUT, SIDECHAIN HPF, STEREO LINK)
            // =========================================================================
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = vulfCardBg,
                    border = BorderStroke(1.dp, vulfBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "DEGRADATION & DETECTION FILTER",
                            color = vulfCream,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )

                        // 12-bit/8-bit DAC LOSS Slider
                        TactileControlSlider(
                            label = "LOSS",
                            value = curLoss,
                            onValueChange = {
                                if (isClone) { cLoss = it; pMap?.put("loss", it) }
                                else AppState.vulfCompLoss = it
                                syncAllParams()
                            },
                            unit = "%",
                            displayMultiplier = 100f,
                            activeColor = Color(0xFFEC407A)
                        )

                        // SIDECHAIN HPF Slider
                        TactileControlSlider(
                            label = "SC HPF",
                            value = curSidechainHpfHz,
                            onValueChange = {
                                if (isClone) { cSidechainHpfHz = it; pMap?.put("scHpf", it) }
                                else AppState.vulfCompSidechainHpfHz = it
                                syncAllParams()
                            },
                            valueRange = 20f..600f,
                            defaultValue = 80f,
                            unit = "Hz",
                            activeColor = Color(0xFF26C6DA)
                        )

                        // HIGH CUT LPF Slider
                        TactileControlSlider(
                            label = "HI-CUT",
                            value = curHighCutHz,
                            onValueChange = {
                                if (isClone) { cHighCutHz = it; pMap?.put("highCut", it) }
                                else AppState.vulfCompHighCutHz = it
                                syncAllParams()
                            },
                            valueRange = 1000f..20000f,
                            defaultValue = 20000f,
                            unit = "Hz",
                            activeColor = Color(0xFF66BB6A)
                        )

                        // LOW CUT HPF Slider
                        TactileControlSlider(
                            label = "LO-CUT",
                            value = curLowCutHz,
                            onValueChange = {
                                if (isClone) { cLowCutHz = it; pMap?.put("lowCut", it) }
                                else AppState.vulfCompLowCutHz = it
                                syncAllParams()
                            },
                            valueRange = 20f..500f,
                            defaultValue = 20f,
                            unit = "Hz",
                            activeColor = Color(0xFF8D6E63)
                        )

                        // STEREO LINK Slider (Dual Mono vs Stereo Link)
                        TactileControlSlider(
                            label = "ST LINK",
                            value = curStereoLink,
                            onValueChange = {
                                if (isClone) { cStereoLink = it; pMap?.put("stereoLink", it) }
                                else AppState.vulfCompStereoLink = it
                                syncAllParams()
                            },
                            unit = "%",
                            displayMultiplier = 100f,
                            activeColor = Color(0xFFAB47BC)
                        )
                    }
                }
            }

            // =========================================================================
            // 6. MASTER TRIM & ANALOG WARMTH
            // =========================================================================
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = vulfCardBg,
                    border = BorderStroke(1.dp, vulfBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "MASTER OUTPUT & ANALOG DRIFT",
                            color = vulfCream,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )

                        // OUTPUT GAIN MAKEUP
                        TactileControlSlider(
                            label = "OUT GAIN",
                            value = curOutGainDb,
                            onValueChange = {
                                if (isClone) { cOutGainDb = it; pMap?.put("outGain", it) }
                                else AppState.vulfCompOutGainDb = it
                                syncAllParams()
                            },
                            valueRange = -24f..24f,
                            defaultValue = 0f,
                            unit = "dB",
                            activeColor = vulfRed
                        )

                        // ANALOG WARMTH DRIFT
                        TactileControlSlider(
                            label = "WARMTH",
                            value = curWarmth,
                            onValueChange = {
                                if (isClone) { cWarmth = it; pMap?.put("warmth", it) }
                                else AppState.vulfCompAnalogWarmth = it
                                syncAllParams()
                            },
                            unit = "%",
                            displayMultiplier = 100f,
                            activeColor = vulfAmber
                        )
                    }
                }
            }

            // Spacer for mobile bottom navigation clearance
            item {
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

/**
 * Custom Canvas Visualizer: Vinyl Sim Orbit, Pitch Warble Radar & Dual Waveform Display
 */
@Composable
private fun VulfVinylOrbitCanvas(
    grDb: Float,
    inPeakL: Float,
    inPeakR: Float,
    outPeakL: Float,
    outPeakR: Float,
    wowOffsetL: Float,
    wowOffsetR: Float,
    flutterOffset: Float,
    compAmount: Float,
    crunch: Float,
    modifier: Modifier = Modifier
) {
    val spinAngle = if (AppState.isAudioPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "VinylSpin")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3333, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "VinylAngle"
        ).value
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val centerX = width / 2f
        val centerY = height / 2f
        val radius = min(width, height) * 0.42f

        // 1. Background Grid & Vinyl Grooves
        drawCircle(
            color = Color(0xFF111420),
            radius = radius,
            center = Offset(centerX, centerY)
        )

        // Concentric Vinyl Micro-Grooves
        for (i in 1..5) {
            drawCircle(
                color = Color(0xFF1D2233).copy(alpha = 0.5f),
                radius = radius * (i / 5.5f),
                center = Offset(centerX, centerY),
                style = Stroke(width = 0.8f)
            )
        }

        // 2. Vinyl Center Label (Cream/Amber)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFB300), Color(0xFFD32F2F), Color(0xFF141824)),
                center = Offset(centerX, centerY),
                radius = radius * 0.35f
            ),
            radius = radius * 0.35f,
            center = Offset(centerX, centerY)
        )

        // Vinyl Center Spindle Hole
        drawCircle(
            color = Color(0xFF080A10),
            radius = radius * 0.08f,
            center = Offset(centerX, centerY)
        )

        // 3. Dynamic Vinyl Wow & Flutter Orbit Lissajous Curve
        val orbitPoints = 48
        val orbitPath = Path()
        val warbleScale = (wowOffsetL * 25f + flutterOffset * 15f)

        for (i in 0..orbitPoints) {
            val theta = (i.toFloat() / orbitPoints.toFloat()) * (2f * PI.toFloat()) + (spinAngle * PI.toFloat() / 180f)
            val wobble = sin(theta * 3f + spinAngle * 0.05f) * warbleScale
            val r = (radius * 0.65f) + wobble + (grDb * 0.8f).coerceAtLeast(-radius * 0.4f)
            val x = centerX + r * cos(theta)
            val y = centerY + r * sin(theta)

            if (i == 0) orbitPath.moveTo(x, y)
            else orbitPath.lineTo(x, y)
        }
        orbitPath.close()

        // Draw animated golden vinyl groove trajectory
        drawPath(
            path = orbitPath,
            brush = Brush.sweepGradient(
                colors = listOf(Color(0xFFE53935), Color(0xFFFFB300), Color(0xFF00E5FF), Color(0xFFE53935)),
                center = Offset(centerX, centerY)
            ),
            style = Stroke(width = 2.2f)
        )

        // 4. Stereo Input / Output Dynamic Peak Level Arcs
        val inAngleSweep = ((inPeakL + inPeakR) * 0.5f).coerceIn(0f, 1f) * 120f
        val outAngleSweep = ((outPeakL + outPeakR) * 0.5f).coerceIn(0f, 1f) * 120f

        // Left Arc: Input Level
        drawArc(
            color = Color(0xFF00E5FF).copy(alpha = 0.8f),
            startAngle = 120f,
            sweepAngle = inAngleSweep,
            useCenter = false,
            topLeft = Offset(centerX - radius * 0.88f, centerY - radius * 0.88f),
            size = Size(radius * 1.76f, radius * 1.76f),
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )

        // Right Arc: Output Level
        drawArc(
            color = if (outAngleSweep > 100f) Color(0xFFFF1744) else Color(0xFFFFB300),
            startAngle = 300f,
            sweepAngle = outAngleSweep,
            useCenter = false,
            topLeft = Offset(centerX - radius * 0.88f, centerY - radius * 0.88f),
            size = Size(radius * 1.76f, radius * 1.76f),
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )
    }
}

/**
 * High-Precision Dual Real-Time Feedback Meter (Sidechain Trigger Intensity & Gain Reduction)
 */
@Composable
private fun VulfGainReductionBar(
    grDb: Float,
    scLevelDb: Float = -96f,
    scIntensity: Float = 0f,
    sidechainHpfHz: Float = 80f,
    compAmount: Float = 0.5f,
    modifier: Modifier = Modifier
) {
    val totalSegments = 24
    val absGr = abs(grDb.coerceIn(-36f, 0f))
    val activeGrSegments = ((absGr / 36f) * totalSegments).toInt().coerceIn(0, totalSegments)

    // Sidechain key level mapped from -60dB to 0dB
    val clampedScDb = scLevelDb.coerceIn(-60f, 0f)
    val scNorm = ((clampedScDb + 60f) / 60f).coerceIn(0f, 1f)
    val activeScSegments = (scNorm * totalSegments).toInt().coerceIn(0, totalSegments)
    val thresholdDb = -compAmount * 38f
    val isTriggerActive = scLevelDb > thresholdDb && compAmount > 0.05f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. SIDECHAIN TRIGGER SIGNAL INTENSITY METER
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isTriggerActive) Color(0xFF00E5FF) else Color(0xFF1E2638))
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "SIDECHAIN TRIGGER (HPF ${sidechainHpfHz.toInt()}Hz)",
                        color = if (isTriggerActive) Color(0xFF00E5FF) else Color(0xFF8E99B0),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(
                    text = String.format(java.util.Locale.US, "%.1f dBFS %s", clampedScDb, if (isTriggerActive) "⚡TRIG" else ""),
                    color = if (isTriggerActive) Color(0xFF00E5FF) else Color.Gray,
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            // Sidechain Level LED Meter Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF0A0D14)),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until totalSegments) {
                    val isActive = i < activeScSegments
                    val segDb = -60f + (i / (totalSegments - 1).toFloat()) * 60f
                    val isPastThreshold = segDb >= thresholdDb
                    val segmentColor = when {
                        isPastThreshold -> Color(0xFF00E5FF)
                        i < 12 -> Color(0xFF0288D1)
                        else -> Color(0xFF29B6F6)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(if (isActive) segmentColor else Color(0xFF131826))
                    )
                }
            }
        }

        // 2. GAIN REDUCTION LED METER BAR
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "GAIN REDUCTION",
                    color = if (absGr > 0.5f) Color(0xFFFFB300) else Color(0xFF8E99B0),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = String.format(java.util.Locale.US, "-%.1f dB", absGr),
                    color = if (absGr > 6f) Color(0xFFE53935) else if (absGr > 0.5f) Color(0xFFFFB300) else Color.Gray,
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF0A0D14)),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until totalSegments) {
                    val isActive = i < activeGrSegments
                    val segmentColor = when {
                        i < 8 -> Color(0xFF4CAF50)     // Gentle 0-12dB reduction (Green)
                        i < 16 -> Color(0xFFFFB300)    // Heavy 12-24dB punch (Amber)
                        else -> Color(0xFFE53935)      // Extreme 24-36dB smash (Red)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(if (isActive) segmentColor else Color(0xFF161A26))
                    )
                }
            }

            // Calibration markers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0 dB", color = Color.Gray, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                Text("-6", color = Color.Gray, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                Text("-12", color = Color.Gray, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                Text("-18", color = Color.Gray, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                Text("-24", color = Color.Gray, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                Text("-36 dB", color = Color.Gray, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}
