package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.preset.PresetManager
import com.example.ui.theme.DarkGray
import com.example.ui.theme.LightGray
import com.example.ui.theme.MediumGray
import com.example.ui.theme.White
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

private data class SaturationMachineSpec(
    val id: Int,
    val shortName: String,
    val description: String,
    val isMagneticTape: Boolean
)

private val SATURATION_MACHINES = listOf(
    SaturationMachineSpec(0, "404F", "SP-404 resonant vinyl isolator & warm diode saturation", false),
    SaturationMachineSpec(1, "Tape", "Classic 3rd & 5th harmonic magnetic tape warmth", true),
    SaturationMachineSpec(2, "Diode", "Asymmetric triode tube & even-order 2nd harmonic drive", false),
    SaturationMachineSpec(3, "CruncH", "Wave-folding & aggressive lo-fi harmonic edge", false),
    SaturationMachineSpec(4, "MAGN.", "Nomad Magnetic reel hysteresis & musical tape compression", true),
    SaturationMachineSpec(5, "ATR-102", "Half-inch mastering deck: tight sub punch & silky 2nd/3rd harmonics", true),
    SaturationMachineSpec(6, "MTR-90", "Otari 2-inch console weight with creamy low-mid density", true),
    SaturationMachineSpec(7, "A800", "Studer transformer saturation with smooth analog presence", true),
    SaturationMachineSpec(8, "MM1200", "Ampex thick magnetic oxide warmth & soft peak rounding", true),
    SaturationMachineSpec(9, "JH24", "MCI transparent high-headroom tape polish & transient snap", true)
)

private fun saturationName(typeId: Int): String =
    SATURATION_MACHINES.getOrNull(typeId)?.shortName ?: "Tape"

/**
 * MONTARBO DSP PRO - MULTIBAND PROCESSOR & MAGNETIC TAPE CONSOLE
 *
 * Features:
 * - Unlocked draggable 3-band crossover spectrum bar (LR4 Min-Phase / Linear Phase)
 * - 10 per-band saturation & Nomad Magnetic reel-to-reel machines (404F .. JH24)
 * - Per-band Tape Color (-1 Vintage .. +1 Focus) and Reel Speed (7.5 / 15 / 30 IPS)
 * - Per-band Dynamics (Threshold, Ratio, Attack, Release, Mute, Solo, Bypass)
 * - Master Lookahead Peak Limiter with live Gain Reduction & Band Activity telemetry
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultibandProcessorControls(
    module: DspModuleState? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null

    val defaultSatTypes = remember { listOf(2, 1, 0) }
    val defaultDrives = remember { listOf(0.2f, 0.35f, 0.55f) }
    val defaultAttacks = remember { listOf(10f, 15f, 20f) }

    fun getLowMidFreq() = if (isClone) (module!!.params["lowMidFreq"] ?: 250f) else AppState.mbProLowMidFreq
    fun setLowMidFreq(v: Float) { if (isClone) module!!.params["lowMidFreq"] = v else AppState.mbProLowMidFreq = v }
    fun getMidHighFreq() = if (isClone) (module!!.params["midHighFreq"] ?: 3500f) else AppState.mbProMidHighFreq
    fun setMidHighFreq(v: Float) { if (isClone) module!!.params["midHighFreq"] = v else AppState.mbProMidHighFreq = v }
    fun getCrossoverMode() = if (isClone) (module!!.params["crossoverMode"]?.toInt() ?: 0) else AppState.mbProCrossoverMode
    fun setCrossoverMode(v: Int) { if (isClone) module!!.params["crossoverMode"] = v.toFloat() else AppState.mbProCrossoverMode = v }
    fun getLookaheadMs() = if (isClone) (module!!.params["lookaheadMs"] ?: 0f) else AppState.mbProLookaheadMs
    fun setLookaheadMs(v: Float) { if (isClone) module!!.params["lookaheadMs"] = v else AppState.mbProLookaheadMs = v }
    fun getMasterMix() = if (isClone) (module!!.params["masterMix"] ?: 1f) else AppState.mbProMasterMix
    fun setMasterMix(v: Float) { if (isClone) module!!.params["masterMix"] = v else AppState.mbProMasterMix = v }
    fun getLimiterEnabled() = if (isClone) ((module!!.params["limiterEnabled"] ?: 1f) > 0.5f) else AppState.mbProLimiterEnabled
    fun setLimiterEnabled(v: Boolean) { if (isClone) module!!.params["limiterEnabled"] = if (v) 1f else 0f else AppState.mbProLimiterEnabled = v }
    fun getLimiterCeiling() = if (isClone) (module!!.params["limiterCeiling"] ?: -0.1f) else AppState.mbProLimiterCeiling
    fun setLimiterCeiling(v: Float) { if (isClone) module!!.params["limiterCeiling"] = v else AppState.mbProLimiterCeiling = v }
    fun getLimiterRelease() = if (isClone) (module!!.params["limiterRelease"] ?: 50f) else AppState.mbProLimiterRelease
    fun setLimiterRelease(v: Float) { if (isClone) module!!.params["limiterRelease"] = v else AppState.mbProLimiterRelease = v }

    fun getSatType(b: Int) = if (isClone) (module!!.params["satType$b"]?.toInt() ?: defaultSatTypes[b]) else AppState.mbProSatType[b]
    fun setSatType(b: Int, v: Int) { if (isClone) module!!.params["satType$b"] = v.toFloat() else AppState.mbProSatType[b] = v }
    fun getDrive(b: Int) = if (isClone) (module!!.params["drive$b"] ?: defaultDrives[b]) else AppState.mbProDrive[b]
    fun setDrive(b: Int, v: Float) { if (isClone) module!!.params["drive$b"] = v else AppState.mbProDrive[b] = v }
    fun getThresh(b: Int) = if (isClone) (module!!.params["thresh$b"] ?: 0f) else AppState.mbProThreshold[b]
    fun setThresh(b: Int, v: Float) { if (isClone) module!!.params["thresh$b"] = v else AppState.mbProThreshold[b] = v }
    fun getRatio(b: Int) = if (isClone) (module!!.params["ratio$b"] ?: 2f) else AppState.mbProRatio[b]
    fun setRatio(b: Int, v: Float) { if (isClone) module!!.params["ratio$b"] = v else AppState.mbProRatio[b] = v }
    fun getAttack(b: Int) = if (isClone) (module!!.params["attack$b"] ?: defaultAttacks[b]) else AppState.mbProAttack[b]
    fun setAttack(b: Int, v: Float) { if (isClone) module!!.params["attack$b"] = v else AppState.mbProAttack[b] = v }
    fun getRelease(b: Int) = if (isClone) (module!!.params["release$b"] ?: 100f) else AppState.mbProRelease[b]
    fun setRelease(b: Int, v: Float) { if (isClone) module!!.params["release$b"] = v else AppState.mbProRelease[b] = v }
    fun getMix(b: Int) = if (isClone) (module!!.params["mix$b"] ?: 1f) else AppState.mbProMix[b]
    fun setMix(b: Int, v: Float) { if (isClone) module!!.params["mix$b"] = v else AppState.mbProMix[b] = v }
    fun getBandBypass(b: Int) = if (isClone) ((module!!.params["bp$b"] ?: 0f) > 0.5f) else AppState.mbProBandBypass[b]
    fun setBandBypass(b: Int, v: Boolean) { if (isClone) module!!.params["bp$b"] = if (v) 1f else 0f else AppState.mbProBandBypass[b] = v }
    fun getBandMute(b: Int) = if (isClone) ((module!!.params["mute$b"] ?: 0f) > 0.5f) else AppState.mbProBandMute[b]
    fun setBandMute(b: Int, v: Boolean) { if (isClone) module!!.params["mute$b"] = if (v) 1f else 0f else AppState.mbProBandMute[b] = v }
    fun getBandSolo(b: Int) = if (isClone) ((module!!.params["solo$b"] ?: 0f) > 0.5f) else AppState.mbProBandSolo[b]
    fun setBandSolo(b: Int, v: Boolean) { if (isClone) module!!.params["solo$b"] = if (v) 1f else 0f else AppState.mbProBandSolo[b] = v }
    fun getTapeColor(b: Int) = if (isClone) (module!!.params["tapeColor$b"] ?: 0f) else AppState.mbProTapeColor[b]
    fun setTapeColor(b: Int, v: Float) { if (isClone) module!!.params["tapeColor$b"] = v else AppState.mbProTapeColor[b] = v }
    fun getReelSpeed(b: Int) = if (isClone) (module!!.params["reelSpeed$b"]?.toInt() ?: 1) else AppState.mbProReelSpeed[b]
    fun setReelSpeed(b: Int, v: Int) { if (isClone) module!!.params["reelSpeed$b"] = v.toFloat() else AppState.mbProReelSpeed[b] = v }

    var selectedBand by remember(module?.instanceId) { mutableIntStateOf(1) } // 0=Low, 1=Mid, 2=High
    var showAdvancedSettings by remember(module?.instanceId) { mutableStateOf(false) }

    // Lightweight telemetry states (only updated on meaningful change)
    var actLow by remember(module?.instanceId) { mutableFloatStateOf(0f) }
    var actMid by remember(module?.instanceId) { mutableFloatStateOf(0f) }
    var actHigh by remember(module?.instanceId) { mutableFloatStateOf(0f) }
    var limiterGrDb by remember(module?.instanceId) { mutableFloatStateOf(0f) }

    LaunchedEffect(module?.instanceId, slotId, AppState.isAudioPlaying) {
        if (!AppState.isAudioPlaying) {
            actLow = 0f
            actMid = 0f
            actHigh = 0f
            limiterGrDb = 0f
            return@LaunchedEffect
        }
        val buf = FloatArray(4)
        while (true) {
            DspNative.withInstance(11, slotId) {
                DspNative.getMultibandTelemetry(buf)
            }
            val n0 = buf[0].coerceIn(0f, 1f)
            val n1 = buf[1].coerceIn(0f, 1f)
            val n2 = buf[2].coerceIn(0f, 1f)
            val nGr = buf[3]
            if (abs(n0 - actLow) > 0.004f) actLow = n0
            if (abs(n1 - actMid) > 0.004f) actMid = n1
            if (abs(n2 - actHigh) > 0.004f) actHigh = n2
            if (abs(nGr - limiterGrDb) > 0.05f) limiterGrDb = nGr
            val idle = n0 < 0.003f && n1 < 0.003f && n2 < 0.003f && abs(nGr) < 0.05f
            kotlinx.coroutines.delay(if (idle) 220L else 55L)
        }
    }

    fun bandActivity(b: Int): Float = when (b) {
        0 -> actLow
        1 -> actMid
        else -> actHigh
    }

    fun syncBand(bandIdx: Int) {
        DspNative.withInstance(11, slotId) {
            DspNative.setMultibandBandFull(
                band = bandIdx,
                satType = getSatType(bandIdx),
                drive = getDrive(bandIdx),
                threshDb = getThresh(bandIdx),
                ratio = getRatio(bandIdx),
                attackMs = getAttack(bandIdx),
                releaseMs = getRelease(bandIdx),
                mix = getMix(bandIdx),
                bypass = getBandBypass(bandIdx),
                mute = getBandMute(bandIdx),
                solo = getBandSolo(bandIdx)
            )
        }
        PresetManager.markModified()
    }

    fun syncBandTape(bandIdx: Int) {
        DspNative.withInstance(11, slotId) {
            DspNative.setMultibandBandTape(
                band = bandIdx,
                tapeColor = getTapeColor(bandIdx),
                reelSpeed = getReelSpeed(bandIdx)
            )
        }
        PresetManager.markModified()
    }

    fun syncCrossover() {
        DspNative.withInstance(11, slotId) {
            DspNative.setMultibandCrossover(getLowMidFreq(), getMidHighFreq())
            DspNative.setMultibandCrossoverMode(getCrossoverMode())
        }
        PresetManager.markModified()
    }

    fun syncLookahead() {
        DspNative.withInstance(11, slotId) {
            DspNative.setMultibandLookahead(getLookaheadMs())
        }
        PresetManager.markModified()
    }

    fun syncLimiter() {
        DspNative.withInstance(11, slotId) {
            DspNative.setMultibandLimiterParams(
                getLimiterCeiling(),
                getLimiterRelease(),
                getLimiterEnabled()
            )
        }
        PresetManager.markModified()
    }

    fun syncMasterMix() {
        DspNative.withInstance(11, slotId) {
            DspNative.setMultibandMasterMix(getMasterMix())
        }
        PresetManager.markModified()
    }

    // Initial mount & preset re-sync
    LaunchedEffect(module?.instanceId, module?.paramVersion, slotId) {
        if (isClone) {
            DspNative.withInstance(11, slotId) {
                DspNative.setMultibandBypass(module!!.bypassed)
            }
        }
        for (b in 0..2) {
            syncBand(b)
            syncBandTape(b)
        }
        syncCrossover()
        syncLookahead()
        syncLimiter()
        syncMasterMix()
    }

    val bandColors = remember {
        listOf(
            Color(0xFF00E5FF), // Low: Cyan Sub
            Color(0xFFFFD600), // Mid: Amber Body
            Color(0xFFFF5252)  // High: Crimson Air
        )
    }
    val tapeAmber = remember { Color(0xFFFFB300) }
    val activeBandColor = bandColors[selectedBand]

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // =====================================================================
        // 1. HEADER, DRAGGABLE CROSSOVER SPECTRUM BAR & LOOKAHEAD SETTINGS
        // =====================================================================
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1017)),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "MONTARBO DSP PRO • MAGNETIC",
                                color = White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = tapeAmber.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(0.5.dp, tapeAmber.copy(alpha = 0.8f))
                            ) {
                                Text(
                                    text = if (getCrossoverMode() == 0) "LR4" else "LIN PHASE",
                                    color = tapeAmber,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Arraste as divisórias ou toque numa banda • X-Over ${getLowMidFreq().toInt()}Hz / ${getMidHighFreq().toInt()}Hz",
                            color = LightGray,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { showAdvancedSettings = !showAdvancedSettings },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("mb_advanced_toggle")
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = "Crossover & Lookahead Settings",
                            tint = if (showAdvancedSettings) AppState.invertedAccentColor else LightGray
                        )
                    }
                }

                AnimatedVisibility(visible = showAdvancedSettings) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        HorizontalDivider(color = MediumGray.copy(alpha = 0.4f))
                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Crossover Phase", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = getCrossoverMode() == 0,
                                    onClick = {
                                        setCrossoverMode(0)
                                        syncCrossover()
                                        TactileHaptics.performTick(context, haptic)
                                    },
                                    modifier = Modifier.testTag("mb_xover_lr4"),
                                    label = { Text("LR4 Min-Phase", fontSize = 10.sp) }
                                )
                                FilterChip(
                                    selected = getCrossoverMode() == 1,
                                    onClick = {
                                        setCrossoverMode(1)
                                        syncCrossover()
                                        TactileHaptics.performTick(context, haptic)
                                    },
                                    modifier = Modifier.testTag("mb_xover_linear"),
                                    label = { Text("Linear Phase", fontSize = 10.sp) }
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        MbControlsSlider(
                            label = "Lookahead Time",
                            value = getLookaheadMs(),
                            valueRange = 0.0f..10.0f,
                            defaultValue = 0.0f,
                            valueText = String.format("%.1f ms", getLookaheadMs()),
                            activeColor = AppState.invertedAccentColor,
                            testTag = "mb_lookahead_slider",
                            onValueChange = {
                                setLookaheadMs(it)
                                syncLookahead()
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // =============================================================
                // INTERACTIVE DRAGGABLE CROSSOVER SPECTRUM BAR (UNLOCKED)
                // =============================================================
                val minLog = remember { log10(20.0) }
                val maxLog = remember { log10(20000.0) }
                val handleThresholdPx = with(density) { 26.dp.toPx() }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF06090F))
                        .border(1.dp, Color(0xFF232F42), RoundedCornerShape(8.dp))
                        .testTag("mb_crossover_bar")
                        .semantics { contentDescription = "Interactive Crossover Spectrum Bar" }
                        .pointerInput(module?.instanceId) {
                            val slop = viewConfig.touchSlop * 0.45f
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val pointerId = down.id
                                val startPos = down.position
                                val w = size.width.toFloat().coerceAtLeast(1f)

                                val lowFrac0 = ((log10(getLowMidFreq().toDouble()) - minLog) / (maxLog - minLog))
                                    .toFloat().coerceIn(0.05f, 0.85f)
                                val highFrac0 = ((log10(getMidHighFreq().toDouble()) - minLog) / (maxLog - minLog))
                                    .toFloat().coerceIn(lowFrac0 + 0.05f, 0.95f)
                                val x1 = lowFrac0 * w
                                val x2 = highFrac0 * w

                                val d1 = abs(startPos.x - x1)
                                val d2 = abs(startPos.x - x2)
                                val activeHandle = when {
                                    d1 <= handleThresholdPx && d1 <= d2 -> 0
                                    d2 <= handleThresholdPx -> 1
                                    else -> -1
                                }

                                var lockedHorizontal = false
                                var cancelledByVertical = false
                                var lastHapticX = startPos.x

                                fun xToFreq(px: Float): Float {
                                    val frac = (px / w).coerceIn(0.02f, 0.98f)
                                    val logVal = minLog + frac * (maxLog - minLog)
                                    return 10.0.pow(logVal).toFloat()
                                }

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        if (!cancelledByVertical && !lockedHorizontal) {
                                            val tappedBand = when {
                                                change.position.x < x1 -> 0
                                                change.position.x < x2 -> 1
                                                else -> 2
                                            }
                                            selectedBand = tappedBand
                                            TactileHaptics.performTick(context, haptic)
                                        }
                                        break
                                    }

                                    val dx = change.position.x - startPos.x
                                    val dy = change.position.y - startPos.y

                                    if (!lockedHorizontal && !cancelledByVertical) {
                                        if (activeHandle >= 0 && abs(dx) > slop * 0.7f && abs(dx) >= abs(dy) * 0.75f) {
                                            lockedHorizontal = true
                                            change.consume()
                                            TactileHaptics.performDetent(context, haptic)
                                        } else if (abs(dy) > slop * 1.4f && abs(dy) > abs(dx) * 1.25f) {
                                            cancelledByVertical = true
                                        } else if (activeHandle == -1 && abs(dx) > slop * 1.2f && abs(dx) > abs(dy)) {
                                            // Dragging inside a band body smoothly scrubs selection without blocking pager if gentle,
                                            // or switches band under finger cleanly.
                                            lockedHorizontal = true
                                            change.consume()
                                        }
                                    }

                                    if (lockedHorizontal) {
                                        change.consume()
                                        if (activeHandle == 0) {
                                            val maxLow = (getMidHighFreq() - 120f).coerceAtLeast(160f)
                                            val newFreq = xToFreq(change.position.x).coerceIn(40f, maxLow)
                                            setLowMidFreq(newFreq)
                                            syncCrossover()
                                            if (abs(change.position.x - lastHapticX) > 18f) {
                                                TactileHaptics.performTick(context, haptic)
                                                lastHapticX = change.position.x
                                            }
                                        } else if (activeHandle == 1) {
                                            val minHigh = (getLowMidFreq() + 120f).coerceAtMost(17500f)
                                            val newFreq = xToFreq(change.position.x).coerceIn(minHigh, 18000f)
                                            setMidHighFreq(newFreq)
                                            syncCrossover()
                                            if (abs(change.position.x - lastHapticX) > 18f) {
                                                TactileHaptics.performTick(context, haptic)
                                                lastHapticX = change.position.x
                                            }
                                        } else {
                                            val hovered = when {
                                                change.position.x < x1 -> 0
                                                change.position.x < x2 -> 1
                                                else -> 2
                                            }
                                            if (hovered != selectedBand) {
                                                selectedBand = hovered
                                                TactileHaptics.performTick(context, haptic)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val lowFrac = ((log10(getLowMidFreq().toDouble()) - minLog) / (maxLog - minLog))
                            .toFloat().coerceIn(0.05f, 0.85f)
                        val highFrac = ((log10(getMidHighFreq().toDouble()) - minLog) / (maxLog - minLog))
                            .toFloat().coerceIn(lowFrac + 0.05f, 0.95f)
                        val x1 = lowFrac * w
                        val x2 = highFrac * w

                        // Band fills + live telemetry glow
                        val lowAlpha = (if (selectedBand == 0) 0.30f else 0.11f) + actLow * 0.20f
                        val midAlpha = (if (selectedBand == 1) 0.30f else 0.11f) + actMid * 0.20f
                        val highAlpha = (if (selectedBand == 2) 0.30f else 0.11f) + actHigh * 0.20f

                        drawRect(bandColors[0].copy(alpha = lowAlpha.coerceAtMost(0.55f)), Offset.Zero, Size(x1, h))
                        drawRect(bandColors[1].copy(alpha = midAlpha.coerceAtMost(0.55f)), Offset(x1, 0f), Size(x2 - x1, h))
                        drawRect(bandColors[2].copy(alpha = highAlpha.coerceAtMost(0.55f)), Offset(x2, 0f), Size(w - x2, h))

                        // Live energy level bars along the bottom of each band
                        drawRect(bandColors[0].copy(alpha = 0.85f), Offset(0f, h - 4f), Size(x1 * actLow.coerceIn(0.05f, 1f), 4f))
                        drawRect(bandColors[1].copy(alpha = 0.85f), Offset(x1, h - 4f), Size((x2 - x1) * actMid.coerceIn(0.05f, 1f), 4f))
                        drawRect(bandColors[2].copy(alpha = 0.85f), Offset(x2, h - 4f), Size((w - x2) * actHigh.coerceIn(0.05f, 1f), 4f))

                        // Draggable Crossover Split Handles
                        drawLine(White.copy(alpha = 0.9f), Offset(x1, 0f), Offset(x1, h), strokeWidth = 3f)
                        drawCircle(tapeAmber, radius = 6.dp.toPx(), center = Offset(x1, h * 0.5f))
                        drawCircle(Color(0xFF0A0E14), radius = 2.5.dp.toPx(), center = Offset(x1, h * 0.5f))

                        drawLine(White.copy(alpha = 0.9f), Offset(x2, 0f), Offset(x2, h), strokeWidth = 3f)
                        drawCircle(tapeAmber, radius = 6.dp.toPx(), center = Offset(x2, h * 0.5f))
                        drawCircle(Color(0xFF0A0E14), radius = 2.5.dp.toPx(), center = Offset(x2, h * 0.5f))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.padding(top = 5.dp)) {
                            Text(
                                text = "LOW (SUB)",
                                color = if (selectedBand == 0) White else bandColors[0],
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "20-${getLowMidFreq().toInt()}Hz",
                                color = LightGray.copy(alpha = 0.75f),
                                fontSize = 8.sp
                            )
                        }
                        Column(
                            modifier = Modifier.padding(top = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "MID (BODY)",
                                color = if (selectedBand == 1) White else bandColors[1],
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${getLowMidFreq().toInt()}-${getMidHighFreq().toInt()}Hz",
                                color = LightGray.copy(alpha = 0.75f),
                                fontSize = 8.sp
                            )
                        }
                        Column(
                            modifier = Modifier.padding(top = 5.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "HIGH (AIR)",
                                color = if (selectedBand == 2) White else bandColors[2],
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${(getMidHighFreq() / 1000f).let { String.format("%.1fk", it) }}-20kHz",
                                color = LightGray.copy(alpha = 0.75f),
                                fontSize = 8.sp
                            )
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 2. BAND SELECTOR TABS (SPACIOUS, LIVE TELEMETRY & TAPE STATUS)
        // =====================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("LOW BAND", "MID BAND", "HIGH BAND").forEachIndexed { index, label ->
                val isSelected = selectedBand == index
                val color = bandColors[index]
                val satName = saturationName(getSatType(index))
                val tc = getTapeColor(index)
                val tcTag = when {
                    tc < -0.15f -> "VINT"
                    tc > 0.15f -> "FOCUS"
                    else -> "NEUT"
                }
                val ipsTag = when (getReelSpeed(index)) {
                    0 -> "7.5"
                    2 -> "30"
                    else -> "15"
                }
                val bandAct = bandActivity(index)
                val statusTint = when {
                    getBandMute(index) -> Color.Red
                    getBandSolo(index) -> Color(0xFFFFD600)
                    getBandBypass(index) -> Color(0xFFFF9100)
                    else -> null
                }

                Surface(
                    onClick = {
                        selectedBand = index
                        TactileHaptics.performTick(context, haptic)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("mb_band_tab_$index")
                        .semantics { contentDescription = "Select $label" },
                    color = if (isSelected) color.copy(alpha = 0.22f) else DarkGray,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) color else MediumGray.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) color else LightGray,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 11.sp
                            )
                            if (statusTint != null) {
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusTint)
                                )
                            }
                        }
                        Text(
                            text = "$satName • $tcTag ${ipsTag}IPS",
                            color = if (isSelected) White else LightGray.copy(alpha = 0.75f),
                            fontSize = 8.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        // Live band activity bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(bandAct.coerceIn(0.04f, 1f))
                                    .background(if (getBandBypass(index)) Color.Gray else color)
                            )
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 3. ACTIVE BAND MAGNETIC TAPE & SATURATION CONSOLE
        // =====================================================================
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkGray),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, activeBandColor.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Band Status Bar (Mute, Solo, Bypass)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(activeBandColor)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when (selectedBand) {
                                0 -> "LOW (20-${getLowMidFreq().toInt()}Hz)"
                                1 -> "MID (${getLowMidFreq().toInt()}-${getMidHighFreq().toInt()}Hz)"
                                else -> "HIGH (${getMidHighFreq().toInt()}Hz-20k)"
                            },
                            color = White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val isMuted = getBandMute(selectedBand)
                        Surface(
                            onClick = {
                                setBandMute(selectedBand, !isMuted)
                                syncBand(selectedBand)
                                TactileHaptics.performTick(context, haptic)
                            },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("mb_band_mute"),
                            shape = RoundedCornerShape(6.dp),
                            color = if (isMuted) Color.Red else Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (isMuted) Color.Red else MediumGray)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text("MUTE", color = if (isMuted) White else LightGray, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        val isSoloed = getBandSolo(selectedBand)
                        Surface(
                            onClick = {
                                setBandSolo(selectedBand, !isSoloed)
                                syncBand(selectedBand)
                                TactileHaptics.performTick(context, haptic)
                            },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("mb_band_solo"),
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSoloed) Color(0xFFFFD600) else Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (isSoloed) Color(0xFFFFD600) else MediumGray)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text("SOLO", color = if (isSoloed) Color.Black else LightGray, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        val isBandBp = getBandBypass(selectedBand)
                        Surface(
                            onClick = {
                                setBandBypass(selectedBand, !isBandBp)
                                syncBand(selectedBand)
                                TactileHaptics.performTick(context, haptic)
                            },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("mb_band_bypass"),
                            shape = RoundedCornerShape(6.dp),
                            color = if (isBandBp) Color(0xFFFF9100) else Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (isBandBp) Color(0xFFFF9100) else MediumGray)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text("BYPASS", color = if (isBandBp) Color.Black else LightGray, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MediumGray.copy(alpha = 0.4f))

                // 10 Tape & Saturation Machines (2 rows x 5 columns)
                val currentSatType = getSatType(selectedBand)
                val activeMachine = SATURATION_MACHINES.getOrNull(currentSatType) ?: SATURATION_MACHINES[1]

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MAGNETIC TAPE & SATURATION ENGINE",
                        color = LightGray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Surface(
                        color = if (activeMachine.isMagneticTape) tapeAmber.copy(alpha = 0.18f) else activeBandColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (activeMachine.isMagneticTape) "REEL TAPE" else "ANALOG SAT",
                            color = if (activeMachine.isMagneticTape) tapeAmber else activeBandColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SATURATION_MACHINES.chunked(5).forEach { rowMachines ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            rowMachines.forEach { machine ->
                                val isSelected = currentSatType == machine.id
                                val chipAccent = if (machine.isMagneticTape) tapeAmber else activeBandColor
                                Surface(
                                    onClick = {
                                        setSatType(selectedBand, machine.id)
                                        syncBand(selectedBand)
                                        TactileHaptics.performDetent(context, haptic)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 46.dp)
                                        .testTag("mb_sat_machine_${machine.id}")
                                        .semantics { contentDescription = "Select ${machine.shortName} saturation" },
                                    color = if (isSelected) chipAccent.copy(alpha = 0.26f) else Color(0xFF0A0D13),
                                    shape = RoundedCornerShape(7.dp),
                                    border = BorderStroke(
                                        if (isSelected) 1.5.dp else 1.dp,
                                        if (isSelected) chipAccent else MediumGray.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = machine.shortName,
                                            color = if (isSelected) White else LightGray,
                                            fontSize = 9.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "${activeMachine.shortName}: ${activeMachine.description}",
                    color = LightGray.copy(alpha = 0.8f),
                    fontSize = 9.5.sp
                )

                // =============================================================
                // TAPE COLOR (VINTAGE <-> FOCUS) & REEL SPEED (7.5 / 15 / 30 IPS)
                // =============================================================
                Surface(
                    color = Color(0xFF0A0E15),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, tapeAmber.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val tapeColorVal = getTapeColor(selectedBand)
                        val tapeColorLabel = when {
                            tapeColorVal < -0.08f -> "VINTAGE ${(-tapeColorVal * 100).toInt()}%"
                            tapeColorVal > 0.08f -> "FOCUS +${(tapeColorVal * 100).toInt()}%"
                            else -> "NEUTRAL 0%"
                        }

                        MbControlsSlider(
                            label = "Tape Color (Vintage ↔ Focus)",
                            value = tapeColorVal,
                            valueRange = -1.0f..1.0f,
                            defaultValue = 0.0f,
                            valueText = tapeColorLabel,
                            activeColor = tapeAmber,
                            testTag = "mb_tape_color_slider",
                            onValueChange = {
                                setTapeColor(selectedBand, it)
                                syncBandTape(selectedBand)
                            }
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Reel Speed (IPS)", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = when (getReelSpeed(selectedBand)) {
                                        0 -> "7.5 IPS • Heavy Head Bump"
                                        2 -> "30 IPS • Wide HF Openness"
                                        else -> "15 IPS • Classic Studio Tone"
                                    },
                                    color = tapeAmber,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    0 to "7.5 IPS",
                                    1 to "15 IPS",
                                    2 to "30 IPS"
                                ).forEach { (speedIdx, speedLabel) ->
                                    val isSel = getReelSpeed(selectedBand) == speedIdx
                                    Surface(
                                        onClick = {
                                            setReelSpeed(selectedBand, speedIdx)
                                            syncBandTape(selectedBand)
                                            TactileHaptics.performDetent(context, haptic)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .testTag("mb_reel_speed_$speedIdx")
                                            .semantics { contentDescription = "Reel speed $speedLabel" },
                                        color = if (isSel) tapeAmber.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(7.dp),
                                        border = BorderStroke(
                                            if (isSel) 1.5.dp else 1.dp,
                                            if (isSel) tapeAmber else MediumGray.copy(alpha = 0.35f)
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = speedLabel,
                                                color = if (isSel) White else LightGray,
                                                fontSize = 10.5.sp,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Drive & Band Dry/Wet Mix Sliders
                MbControlsSlider(
                    label = "Saturation Drive / Intensity",
                    value = getDrive(selectedBand),
                    valueRange = 0.0f..1.0f,
                    defaultValue = defaultDrives[selectedBand],
                    valueText = "${(getDrive(selectedBand) * 100).toInt()}%",
                    activeColor = activeBandColor,
                    testTag = "mb_band_drive_slider",
                    onValueChange = {
                        setDrive(selectedBand, it)
                        syncBand(selectedBand)
                    }
                )

                MbControlsSlider(
                    label = "Band Dry / Wet Mix",
                    value = getMix(selectedBand),
                    valueRange = 0.0f..1.0f,
                    defaultValue = 1.0f,
                    valueText = "${(getMix(selectedBand) * 100).toInt()}%",
                    activeColor = activeBandColor,
                    testTag = "mb_band_mix_slider",
                    onValueChange = {
                        setMix(selectedBand, it)
                        syncBand(selectedBand)
                    }
                )

                HorizontalDivider(color = MediumGray.copy(alpha = 0.4f))

                // =============================================================
                // 4. PER-BAND DYNAMICS (THRESHOLD, RATIO, ATTACK, RELEASE)
                // =============================================================
                Text(
                    text = "PER-BAND DYNAMICS PROCESSOR",
                    color = LightGray,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MbControlsSlider(
                            label = "Threshold",
                            value = getThresh(selectedBand),
                            valueRange = -60.0f..0.0f,
                            defaultValue = 0.0f,
                            valueText = String.format("%.1f dB", getThresh(selectedBand)),
                            activeColor = activeBandColor,
                            testTag = "mb_band_thresh_slider",
                            onValueChange = {
                                setThresh(selectedBand, it)
                                syncBand(selectedBand)
                            }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        MbControlsSlider(
                            label = "Ratio",
                            value = getRatio(selectedBand),
                            valueRange = 1.0f..20.0f,
                            defaultValue = 2.0f,
                            valueText = String.format("%.1f:1", getRatio(selectedBand)),
                            activeColor = activeBandColor,
                            testTag = "mb_band_ratio_slider",
                            onValueChange = {
                                setRatio(selectedBand, it)
                                syncBand(selectedBand)
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MbControlsSlider(
                            label = "Attack",
                            value = getAttack(selectedBand),
                            valueRange = 0.1f..200.0f,
                            defaultValue = defaultAttacks[selectedBand],
                            valueText = String.format("%.1f ms", getAttack(selectedBand)),
                            activeColor = activeBandColor,
                            testTag = "mb_band_attack_slider",
                            onValueChange = {
                                setAttack(selectedBand, it)
                                syncBand(selectedBand)
                            }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        MbControlsSlider(
                            label = "Release",
                            value = getRelease(selectedBand),
                            valueRange = 5.0f..1000.0f,
                            defaultValue = 100.0f,
                            valueText = String.format("%.0f ms", getRelease(selectedBand)),
                            activeColor = activeBandColor,
                            testTag = "mb_band_release_slider",
                            onValueChange = {
                                setRelease(selectedBand, it)
                                syncBand(selectedBand)
                            }
                        )
                    }
                }
            }
        }

        // =====================================================================
        // 5. MASTER DRY / WET & PEAK LIMITER
        // =====================================================================
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1017)),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MASTER BLEND & PEAK LIMITER",
                        color = White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (getLimiterEnabled()) {
                            Surface(
                                color = if (limiterGrDb < -0.5f) Color(0xFFFF5252).copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(0.5.dp, if (limiterGrDb < -0.5f) Color(0xFFFF5252) else MediumGray)
                            ) {
                                Text(
                                    text = String.format("GR %.1f dB", limiterGrDb),
                                    color = if (limiterGrDb < -0.5f) Color(0xFFFF8A80) else LightGray,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        val limOn = getLimiterEnabled()
                        Surface(
                            onClick = {
                                setLimiterEnabled(!limOn)
                                syncLimiter()
                                TactileHaptics.performDetent(context, haptic)
                            },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("mb_limiter_toggle"),
                            shape = RoundedCornerShape(6.dp),
                            color = if (limOn) tapeAmber.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (limOn) tapeAmber else MediumGray)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(
                                    text = if (limOn) "LIMITER ON" else "LIMITER OFF",
                                    color = if (limOn) tapeAmber else LightGray,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                MbControlsSlider(
                    label = "Master Dry / Wet Mix",
                    value = getMasterMix(),
                    valueRange = 0.0f..1.0f,
                    defaultValue = 1.0f,
                    valueText = "${(getMasterMix() * 100).toInt()}% WET",
                    activeColor = AppState.invertedAccentColor,
                    testTag = "mb_master_mix_slider",
                    onValueChange = {
                        setMasterMix(it)
                        syncMasterMix()
                    }
                )

                AnimatedVisibility(visible = getLimiterEnabled()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            MbControlsSlider(
                                label = "Ceiling",
                                value = getLimiterCeiling(),
                                valueRange = -12.0f..-0.1f,
                                defaultValue = -0.1f,
                                valueText = String.format("%.1f dB", getLimiterCeiling()),
                                activeColor = tapeAmber,
                                testTag = "mb_limiter_ceiling_slider",
                                onValueChange = {
                                    setLimiterCeiling(it)
                                    syncLimiter()
                                }
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            MbControlsSlider(
                                label = "Lim. Release",
                                value = getLimiterRelease(),
                                valueRange = 5.0f..500.0f,
                                defaultValue = 50.0f,
                                valueText = String.format("%.0f ms", getLimiterRelease()),
                                activeColor = tapeAmber,
                                testTag = "mb_limiter_release_slider",
                                onValueChange = {
                                    setLimiterRelease(it)
                                    syncLimiter()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MbControlsSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    activeColor: Color,
    defaultValue: Float = (valueRange.start + valueRange.endInclusive) / 2f,
    testTag: String? = null,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = LightGray,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Surface(
                color = Color.Black.copy(alpha = 0.5f),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.5.dp, activeColor.copy(alpha = 0.5f))
            ) {
                Text(
                    text = valueText,
                    color = activeColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        TactileSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            defaultValue = defaultValue,
            activeColor = activeColor,
            modifier = Modifier
                .fillMaxWidth()
                .let { if (testTag != null) it.testTag(testTag) else it }
        )
    }
}
