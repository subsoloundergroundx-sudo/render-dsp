package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlinx.coroutines.delay
import kotlin.math.*

private data class UcPreset(
    val name: String,
    val voicing: Int,
    val inputDb: Float,
    val thresholdDb: Float,
    val ratio: Float,
    val attackMs: Float,
    val releaseMs: Float,
    val lookaheadMs: Float,
    val drive: Float,
    val mix: Float,
    val width: Float,
    val outputDb: Float,
    val autoGain: Boolean
)

private val ucFactoryPresets = listOf(
    UcPreset("Vocal Smooth", 0, 0f, -18f, 3.5f, 10f, 220f, 5f, 0.25f, 1.0f, 1.0f, 1.5f, true),
    UcPreset("Hot and Slow", 1, 2f, -16f, 4.0f, 18f, 350f, 4f, 0.45f, 1.0f, 1.0f, 0.5f, true),
    UcPreset("Drum Smash", 2, 3f, -22f, 10.0f, 0.5f, 70f, 2f, 0.60f, 0.75f, 1.1f, 0.0f, true),
    UcPreset("Bus Glue", 3, 0f, -14f, 2.5f, 15f, 400f, 5f, 0.30f, 1.0f, 1.05f, 0.5f, true),
    UcPreset("Master Gentle", 0, 0f, -12f, 2.0f, 20f, 300f, 6f, 0.15f, 1.0f, 1.0f, 0.0f, true),
    UcPreset("Parallel Crush", 2, 4f, -28f, 12.0f, 1.0f, 90f, 3f, 0.55f, 0.40f, 1.0f, 0.0f, false),
    UcPreset("Wide Mix Bus", 3, 0f, -15f, 3.0f, 12f, 280f, 5f, 0.25f, 1.0f, 1.30f, 0.0f, true),
    UcPreset("Limiter Safe", 2, 0f, -8f, 16.0f, 0.05f, 80f, 8f, 0.10f, 1.0f, 1.0f, 0.0f, false)
)

@Composable
fun UltimateCompControls(
    module: DspModuleState? = null,
    modifier: Modifier = Modifier
) {
    val slotId = module?.slotId ?: 0
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params

    fun sendParam(id: Int, value: Float) {
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(23, slotId) {
                DspNative.setUltimateCompParam(id, value)
            }
        } catch (_: Throwable) {}
    }

    // Bank A / B state
    var activeBank by remember(stateKey) { mutableIntStateOf(pMap?.get("activeBank")?.toInt() ?: 0) }
    var presetIndex by remember(stateKey) { mutableIntStateOf(pMap?.get("presetIndex")?.toInt() ?: 1) }
    var showPresetDialog by remember(stateKey) { mutableStateOf(false) }
    var showAdvancedDrawer by remember(stateKey) { mutableStateOf(false) }
    var vuModeGr by remember(stateKey) { mutableStateOf((pMap?.get("vuModeGr") ?: 0f) > 0.5f) }

    // Parameters (clean defaults when cloned / first opened)
    var voicing by remember(stateKey) { mutableIntStateOf(pMap?.get("voicing")?.toInt() ?: ucFactoryPresets[1].voicing) }
    var inputDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("inputDb") ?: 0f) }
    var thresholdDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("thresholdDb") ?: -15f) }
    var ratio by remember(stateKey) { mutableFloatStateOf(pMap?.get("ratio") ?: 4f) }
    var attackMs by remember(stateKey) { mutableFloatStateOf(pMap?.get("attackMs") ?: 10f) }
    var releaseMs by remember(stateKey) { mutableFloatStateOf(pMap?.get("releaseMs") ?: 250f) }
    var lookaheadMs by remember(stateKey) { mutableFloatStateOf(pMap?.get("lookaheadMs") ?: 5f) }
    var drive by remember(stateKey) { mutableFloatStateOf(pMap?.get("drive") ?: 0.25f) }
    var mix by remember(stateKey) { mutableFloatStateOf(pMap?.get("mix") ?: 1f) }
    var width by remember(stateKey) { mutableFloatStateOf(pMap?.get("width") ?: 1f) }
    var outputDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("outputDb") ?: 0f) }
    var scHpfHz by remember(stateKey) { mutableFloatStateOf(pMap?.get("scHpfHz") ?: 90f) }

    var isLimitMode by remember(stateKey) { mutableStateOf((pMap?.get("isLimitMode") ?: 0f) > 0.5f) }
    var linkMode by remember(stateKey) { mutableIntStateOf(pMap?.get("linkMode")?.toInt() ?: 0) } // 0=Linked, 1=Unlinked, 2=M/S
    var monoGuard by remember(stateKey) { mutableStateOf((pMap?.get("monoGuard") ?: 1f) > 0.5f) }
    var autoGain by remember(stateKey) { mutableStateOf((pMap?.get("autoGain") ?: 1f) > 0.5f) }
    var tubeOn by remember(stateKey) { mutableStateOf((pMap?.get("tubeOn") ?: 1f) > 0.5f) }
    var autoRatio by remember(stateKey) { mutableStateOf((pMap?.get("autoRatio") ?: 0f) > 0.5f) }
    var autoRecovery by remember(stateKey) { mutableStateOf((pMap?.get("autoRecovery") ?: 1f) > 0.5f) }
    var lookaheadSafe by remember(stateKey) { mutableStateOf((pMap?.get("lookaheadSafe") ?: 0f) > 0.5f) }
    var safetyCeiling by remember(stateKey) { mutableStateOf((pMap?.get("safetyCeiling") ?: 1f) > 0.5f) }
    var oversampleMode by remember(stateKey) { mutableIntStateOf(pMap?.get("oversampleMode")?.toInt() ?: 1) } // 0=OFF, 1=2x, 2=4x
    var linearPhase4 by remember(stateKey) { mutableStateOf((pMap?.get("linearPhase4") ?: 0f) > 0.5f) }
    var isBypassed by remember(stateKey, module?.bypassed) { mutableStateOf(module?.bypassed ?: false) }

    // Bank B snapshot persisted per module instance
    var bankBState by remember(stateKey) {
        val stored = module?.instanceAny?.get("ucBankB") as? UcPreset
        mutableStateOf(stored ?: ucFactoryPresets[0])
    }

    fun syncAllToNative() {
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(23, slotId) {
                DspNative.setUltimateCompParam(0, inputDb)
                DspNative.setUltimateCompParam(1, thresholdDb)
                DspNative.setUltimateCompParam(2, if (isLimitMode) 16f else ratio)
                DspNative.setUltimateCompParam(3, if (autoRatio) 1f else 0f)
                DspNative.setUltimateCompParam(4, attackMs)
                DspNative.setUltimateCompParam(5, if (autoRecovery) 1f else 0f)
                DspNative.setUltimateCompParam(6, releaseMs)
                DspNative.setUltimateCompParam(7, lookaheadMs)
                DspNative.setUltimateCompParam(8, if (lookaheadSafe) 1f else 0f)
                DspNative.setUltimateCompParam(9, voicing.toFloat())
                DspNative.setUltimateCompParam(10, if (tubeOn) drive else 0f)
                DspNative.setUltimateCompParam(11, mix)
                DspNative.setUltimateCompParam(12, if (linkMode == 0) 1f else 0f)
                DspNative.setUltimateCompParam(13, if (linkMode == 2) 1f else 0f)
                DspNative.setUltimateCompParam(15, width)
                DspNative.setUltimateCompParam(16, if (monoGuard) 1f else 0f)
                DspNative.setUltimateCompParam(18, scHpfHz)
                DspNative.setUltimateCompParam(19, if (autoGain) 1f else 0f)
                DspNative.setUltimateCompParam(20, outputDb)
                DspNative.setUltimateCompParam(21, if (safetyCeiling) 1f else 0f)
                DspNative.setUltimateCompParam(22, oversampleMode.toFloat())
                DspNative.setUltimateCompParam(23, if (isBypassed) 1f else 0f)
                DspNative.setUltimateCompParam(24, if (linearPhase4) 1f else 0f)
            }
        } catch (_: Throwable) {}
    }

    LaunchedEffect(stateKey, isBypassed) {
        syncAllToNative()
    }

    fun applyPreset(p: UcPreset) {
        voicing = p.voicing; pMap?.put("voicing", p.voicing.toFloat()); sendParam(9, p.voicing.toFloat())
        inputDb = p.inputDb; pMap?.put("inputDb", p.inputDb); sendParam(0, p.inputDb)
        thresholdDb = p.thresholdDb; pMap?.put("thresholdDb", p.thresholdDb); sendParam(1, p.thresholdDb)
        ratio = p.ratio; pMap?.put("ratio", p.ratio); sendParam(2, if (isLimitMode) 16f else p.ratio)
        attackMs = p.attackMs; pMap?.put("attackMs", p.attackMs); sendParam(4, p.attackMs)
        releaseMs = p.releaseMs; pMap?.put("releaseMs", p.releaseMs); sendParam(6, p.releaseMs)
        lookaheadMs = p.lookaheadMs; pMap?.put("lookaheadMs", p.lookaheadMs); sendParam(7, p.lookaheadMs)
        drive = p.drive; pMap?.put("drive", p.drive); sendParam(10, if (tubeOn) p.drive else 0f)
        mix = p.mix; pMap?.put("mix", p.mix); sendParam(11, p.mix)
        width = p.width; pMap?.put("width", p.width); sendParam(15, p.width)
        outputDb = p.outputDb; pMap?.put("outputDb", p.outputDb); sendParam(20, p.outputDb)
        autoGain = p.autoGain; pMap?.put("autoGain", if (p.autoGain) 1f else 0f); sendParam(19, if (p.autoGain) 1f else 0f)
    }

    // Lock-free metrics + spring VU needle (zero per-frame heap allocations)
    val metricsPool = remember(stateKey) { arrayOf(FloatArray(13), FloatArray(13)) }
    var metrics by remember(stateKey) { mutableStateOf(metricsPool[0]) }
    var needlePos by remember(stateKey) { mutableFloatStateOf(0f) }
    var needleVel by remember(stateKey) { mutableFloatStateOf(0f) }
    var redHoldFrames by remember(stateKey) { mutableIntStateOf(0) }
    val grRing = remember(stateKey) { FloatArray(60) }
    var grRingHead by remember(stateKey) { mutableIntStateOf(0) }
    val grPath = remember { Path() }

    LaunchedEffect(stateKey, AppState.isAudioPlaying, vuModeGr) {
        var bufIdx = 0
        if (!AppState.isAudioPlaying) {
            // Settle spring needle smoothly to rest, then stop polling
            while (needlePos > 0.002f || kotlin.math.abs(needleVel) > 0.005f || redHoldFrames > 0) {
                val stiffness = 180f
                val damping = 18f
                val dt = 0.025f
                val acc = stiffness * (0f - needlePos) - damping * needleVel
                needleVel += acc * dt
                needlePos = (needlePos + needleVel * dt).coerceIn(0f, 1.05f)
                if (redHoldFrames > 0) redHoldFrames--
                delay(25)
            }
            needlePos = 0f
            needleVel = 0f
            return@LaunchedEffect
        }
        while (true) {
            bufIdx = 1 - bufIdx
            val targetBuf = metricsPool[bufIdx]
            if (DspNative.isNativeLoaded) {
                try {
                    DspNative.withInstance(23, slotId) {
                        DspNative.getUltimateCompMetrics(targetBuf)
                    }
                    metrics = targetBuf
                } catch (_: Throwable) {}
            }
            val gr = targetBuf[0].coerceIn(0f, 20f)
            val vu = targetBuf[6].coerceIn(0f, 1.4f)
            val target = if (vuModeGr) (gr / 20f).coerceIn(0f, 1f) else (vu * 0.85f).coerceIn(0f, 1f)

            val stiffness = 180f
            val damping = 18f
            val dt = 0.025f
            val acc = stiffness * (target - needlePos) - damping * needleVel
            needleVel += acc * dt
            needlePos = (needlePos + needleVel * dt).coerceIn(0f, 1.05f)

            if (targetBuf[11] > 0.5f || gr > 12f) {
                redHoldFrames = 60
            } else if (redHoldFrames > 0) {
                redHoldFrames--
            }

            grRing[grRingHead] = gr
            grRingHead = (grRingHead + 1) % 60
            delay(25) // ~40 FPS smooth telemetry without saturating 60/120Hz frame budgets
        }
    }

    val panelBrush = remember { Brush.verticalGradient(listOf(Color(0xFFC9CACC), Color(0xFFB9BABD))) }
    val textDark = Color(0xFF3A3A3C)
    val voicingNames = remember { listOf("Opto", "R-Comp", "Smash", "Vari-Mu") }
    val linkNames = remember { listOf("Linked", "Unlinked", "M/S") }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(panelBrush, RoundedCornerShape(10.dp))
            .border(1.dp, Color(0xFF8E9094), RoundedCornerShape(10.dp))
    ) {
        val useLandscapeLayout = maxWidth > maxHeight * 1.25f

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Preset & Utility Bar (#A9AAAD) — proportional weight
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (useLandscapeLayout) 0.11f else 0.09f)
                    .background(Color(0xFFA9AAAD), RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (slotId > 0) "ULTIMATE COMP #${slotId + 1}" else "ULTIMATE COMP",
                        color = Color(0xFF1F2022),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.32f)
                    )

                    Row(
                        modifier = Modifier.weight(0.42f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = "Presets",
                            tint = textDark,
                            modifier = Modifier.size(16.dp).clickable { showPresetDialog = true }
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Prev Preset",
                            tint = textDark,
                            modifier = Modifier.size(18.dp).clickable {
                                presetIndex = (presetIndex - 1 + ucFactoryPresets.size) % ucFactoryPresets.size
                                pMap?.put("presetIndex", presetIndex.toFloat())
                                applyPreset(ucFactoryPresets[presetIndex])
                            }
                        )
                        Text(
                            text = ucFactoryPresets[presetIndex].name,
                            color = Color(0xFF1F2022),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Preset",
                            tint = textDark,
                            modifier = Modifier.size(18.dp).clickable {
                                presetIndex = (presetIndex + 1) % ucFactoryPresets.size
                                pMap?.put("presetIndex", presetIndex.toFloat())
                                applyPreset(ucFactoryPresets[presetIndex])
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.weight(0.26f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            onClick = {
                                val cur = UcPreset("Custom", voicing, inputDb, thresholdDb, ratio, attackMs, releaseMs, lookaheadMs, drive, mix, width, outputDb, autoGain)
                                applyPreset(bankBState)
                                bankBState = cur
                                module?.instanceAny?.put("ucBankB", cur)
                                activeBank = 1 - activeBank
                                pMap?.put("activeBank", activeBank.toFloat())
                            },
                            shape = RoundedCornerShape(4.dp),
                            color = if (activeBank == 0) Color(0xFF8C8E92) else Color(0xFF2B2D30)
                        ) {
                            Text(
                                text = if (activeBank == 0) "A/B" else "B/A",
                                color = if (activeBank == 0) Color(0xFF1F2022) else Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Default.PowerSettingsNew,
                            contentDescription = "Bypass",
                            tint = if (isBypassed) Color(0xFF6B6D70) else Color(0xFFB71C1C),
                            modifier = Modifier.size(17.dp).clickable {
                                isBypassed = !isBypassed
                                module?.bypassed = isBypassed
                                sendParam(23, if (isBypassed) 1f else 0f)
                            }
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Advanced",
                            tint = if (showAdvancedDrawer) Color(0xFF1565C0) else textDark,
                            modifier = Modifier.size(17.dp).clickable { showAdvancedDrawer = !showAdvancedDrawer }
                        )
                    }
                }
            }

            // Main Body Box: weighted sub-regions with aspectRatio scaling and zero scroll clipping
            Box(
                modifier = Modifier
                    .weight(if (useLandscapeLayout) 0.83f else 0.86f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (useLandscapeLayout) {
                    // Landscape 3-column weighted layout (~2.8:1)
                    Column(
                        modifier = Modifier.fillMaxWidth(0.97f).fillMaxHeight(0.96f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Model selector strip
                        Box(
                            modifier = Modifier.weight(0.11f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text("MODEL: ", color = textDark, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                SkeuoDropdown(text = voicingNames[voicing.coerceIn(0, 3)]) {
                                    voicing = (voicing + 1) % 4
                                    pMap?.put("voicing", voicing.toFloat())
                                    sendParam(9, voicing.toFloat())
                                }
                            }
                        }

                        // 3-Column body
                        Row(
                            modifier = Modifier.weight(0.89f).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left Column: INPUT, ATTACK, THRESHOLD, COMP/LIMIT
                            Row(
                                modifier = Modifier.weight(0.30f).fillMaxHeight(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(0.45f).fillMaxHeight()) {
                                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        SkeuoKnob("INPUT", String.format("%.1f dB", inputDb), (inputDb + 24f) / 48f) {
                                            inputDb = -24f + it * 48f
                                            pMap?.put("inputDb", inputDb)
                                            sendParam(0, inputDb)
                                        }
                                    }
                                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        SkeuoKnob("ATTACK", String.format("%.1f ms", attackMs), (ln(attackMs / 0.05f) / ln(100f / 0.05f)).coerceIn(0f, 1f)) {
                                            attackMs = 0.05f * (100f / 0.05f).pow(it)
                                            pMap?.put("attackMs", attackMs)
                                            sendParam(4, attackMs)
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                                    Box(Modifier.weight(0.68f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        SkeuoKnob("THRESHOLD", String.format("%.1f dB", thresholdDb), (thresholdDb + 60f) / 60f, showNumerals = true) {
                                            thresholdDb = -60f + it * 60f
                                            pMap?.put("thresholdDb", thresholdDb)
                                            sendParam(1, thresholdDb)
                                        }
                                    }
                                    Box(Modifier.weight(0.32f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        SkeuoToggle("COMP", "LIMIT", isLimitMode) {
                                            isLimitMode = it
                                            pMap?.put("isLimitMode", if (it) 1f else 0f)
                                            sendParam(2, if (it) 16f else ratio)
                                        }
                                    }
                                }
                            }

                            // Center Column: Analog VU + LINK MODE + WIDTH + MONO GUARD
                            Column(
                                modifier = Modifier.weight(0.40f).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                BoxWithConstraints(
                                    modifier = Modifier.weight(0.64f).fillMaxWidth(0.95f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val targetRatio = 2.5f
                                    val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else targetRatio
                                    val vuMod = if (containerRatio >= targetRatio) {
                                        Modifier.fillMaxHeight().aspectRatio(targetRatio, matchHeightConstraintsFirst = true)
                                    } else {
                                        Modifier.fillMaxWidth().aspectRatio(targetRatio, matchHeightConstraintsFirst = false)
                                    }
                                    AnalogVuMeter(
                                        needlePos = needlePos,
                                        vuModeGr = vuModeGr,
                                        outPeak = max(metrics[3], metrics[4]),
                                        isRed = redHoldFrames > 0,
                                        onToggleMode = {
                                            vuModeGr = !vuModeGr
                                            pMap?.put("vuModeGr", if (vuModeGr) 1f else 0f)
                                        },
                                        modifier = vuMod
                                    )
                                }

                                Row(
                                    modifier = Modifier.weight(0.36f).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.weight(1.1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("LINK MODE", color = textDark, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            SkeuoDropdown(linkNames[linkMode]) {
                                                linkMode = (linkMode + 1) % 3
                                                pMap?.put("linkMode", linkMode.toFloat())
                                                sendParam(12, if (linkMode == 0) 1f else 0f)
                                                sendParam(13, if (linkMode == 2) 1f else 0f)
                                            }
                                        }
                                    }
                                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                        SkeuoKnob("WIDTH", "${(width * 100).toInt()}%", width / 2f) {
                                            width = it * 2f
                                            pMap?.put("width", width)
                                            sendParam(15, width)
                                        }
                                    }
                                    Box(Modifier.weight(0.9f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                        SkeuoToggle("MONO", "GUARD", monoGuard) {
                                            monoGuard = it
                                            pMap?.put("monoGuard", if (it) 1f else 0f)
                                            sendParam(16, if (it) 1f else 0f)
                                        }
                                    }
                                }
                            }

                            // Right Column: MAKE-UP, AUTO GAIN, MIX, DRIVE, TUBE SAT
                            Row(
                                modifier = Modifier.weight(0.30f).fillMaxHeight(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                                    Box(Modifier.weight(0.68f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        SkeuoKnob("MAKE-UP", String.format("%.2f dB", outputDb), (outputDb + 24f) / 48f, showNumerals = true) {
                                            outputDb = -24f + it * 48f
                                            pMap?.put("outputDb", outputDb)
                                            sendParam(20, outputDb)
                                        }
                                    }
                                    Box(Modifier.weight(0.32f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        SkeuoToggle("AUTO", "GAIN", autoGain) {
                                            autoGain = it
                                            pMap?.put("autoGain", if (it) 1f else 0f)
                                            sendParam(19, if (it) 1f else 0f)
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(0.45f).fillMaxHeight()) {
                                    Box(Modifier.weight(0.36f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        SkeuoKnob("MIX", "${(mix * 100).toInt()}%", mix) {
                                            mix = it
                                            pMap?.put("mix", mix)
                                            sendParam(11, mix)
                                        }
                                    }
                                    Box(Modifier.weight(0.36f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        SkeuoKnob("DRIVE", "${(drive * 100).toInt()}%", drive) {
                                            drive = it
                                            pMap?.put("drive", drive)
                                            sendParam(10, if (tubeOn) drive else 0f)
                                        }
                                    }
                                    Box(Modifier.weight(0.28f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        SkeuoToggle("TUBE", "SAT", tubeOn) {
                                            tubeOn = it
                                            pMap?.put("tubeOn", if (it) 1f else 0f)
                                            sendParam(10, if (it) drive else 0f)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Portrait Weighted + AspectRatio Layout: guarantees ALL controls including WIDTH, MONO GUARD, and LINK fit on every screen aspect ratio
                    Column(
                        modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.98f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Row 0: MODEL Dropdown
                        Box(
                            modifier = Modifier.weight(0.08f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text("MODEL: ", color = textDark, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                SkeuoDropdown(text = voicingNames[voicing.coerceIn(0, 3)]) {
                                    voicing = (voicing + 1) % 4
                                    pMap?.put("voicing", voicing.toFloat())
                                    sendParam(9, voicing.toFloat())
                                }
                            }
                        }

                        // Row 1: Analog VU Meter constrained cleanly by container width/height & 2.5:1 aspectRatio
                        BoxWithConstraints(
                            modifier = Modifier.weight(0.27f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            val targetRatio = 2.5f
                            val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else targetRatio
                            val vuMod = if (containerRatio >= targetRatio) {
                                Modifier.fillMaxHeight().aspectRatio(targetRatio, matchHeightConstraintsFirst = true)
                            } else {
                                Modifier.fillMaxWidth().aspectRatio(targetRatio, matchHeightConstraintsFirst = false)
                            }
                            AnalogVuMeter(
                                needlePos = needlePos,
                                vuModeGr = vuModeGr,
                                outPeak = max(metrics[3], metrics[4]),
                                isRed = redHoldFrames > 0,
                                onToggleMode = {
                                    vuModeGr = !vuModeGr
                                    pMap?.put("vuModeGr", if (vuModeGr) 1f else 0f)
                                },
                                modifier = vuMod
                            )
                        }

                        // Row 2: Main Big Knobs (THRESHOLD + COMP/LIMIT + AUTO GAIN + MAKE-UP)
                        Row(
                            modifier = Modifier.weight(0.25f).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.weight(1.05f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoKnob("THRESHOLD", String.format("%.1f dB", thresholdDb), (thresholdDb + 60f) / 60f, showNumerals = true) {
                                    thresholdDb = -60f + it * 60f
                                    pMap?.put("thresholdDb", thresholdDb)
                                    sendParam(1, thresholdDb)
                                }
                            }
                            Box(Modifier.weight(0.55f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoToggle("COMP", "LIMIT", isLimitMode) {
                                    isLimitMode = it
                                    pMap?.put("isLimitMode", if (it) 1f else 0f)
                                    sendParam(2, if (it) 16f else ratio)
                                }
                            }
                            Box(Modifier.weight(0.55f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoToggle("AUTO", "GAIN", autoGain) {
                                    autoGain = it
                                    pMap?.put("autoGain", if (it) 1f else 0f)
                                    sendParam(19, if (it) 1f else 0f)
                                }
                            }
                            Box(Modifier.weight(1.05f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoKnob("MAKE-UP", String.format("%.2f dB", outputDb), (outputDb + 24f) / 48f, showNumerals = true) {
                                    outputDb = -24f + it * 48f
                                    pMap?.put("outputDb", outputDb)
                                    sendParam(20, outputDb)
                                }
                            }
                        }

                        // Row 3: Secondary Knobs (INPUT, ATTACK, MIX, DRIVE)
                        Row(
                            modifier = Modifier.weight(0.20f).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoKnob("INPUT", String.format("%.1f dB", inputDb), (inputDb + 24f) / 48f) {
                                    inputDb = -24f + it * 48f
                                    pMap?.put("inputDb", inputDb)
                                    sendParam(0, inputDb)
                                }
                            }
                            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoKnob("ATTACK", String.format("%.1f ms", attackMs), (ln(attackMs / 0.05f) / ln(100f / 0.05f)).coerceIn(0f, 1f)) {
                                    attackMs = 0.05f * (100f / 0.05f).pow(it)
                                    pMap?.put("attackMs", attackMs)
                                    sendParam(4, attackMs)
                                }
                            }
                            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoKnob("MIX", "${(mix * 100).toInt()}%", mix) {
                                    mix = it
                                    pMap?.put("mix", mix)
                                    sendParam(11, mix)
                                }
                            }
                            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoKnob("DRIVE", "${(drive * 100).toInt()}%", drive) {
                                    drive = it
                                    pMap?.put("drive", drive)
                                    sendParam(10, if (tubeOn) drive else 0f)
                                }
                            }
                        }

                        // Row 4: Stereo / Link / Saturation Strip (LINK MODE, WIDTH, MONO GUARD, TUBE SAT)
                        Row(
                            modifier = Modifier.weight(0.20f).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.weight(1.1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text("LINK MODE", color = textDark, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    SkeuoDropdown(linkNames[linkMode]) {
                                        linkMode = (linkMode + 1) % 3
                                        pMap?.put("linkMode", linkMode.toFloat())
                                        sendParam(12, if (linkMode == 0) 1f else 0f)
                                        sendParam(13, if (linkMode == 2) 1f else 0f)
                                    }
                                }
                            }
                            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoKnob("WIDTH", "${(width * 100).toInt()}%", width / 2f) {
                                    width = it * 2f
                                    pMap?.put("width", width)
                                    sendParam(15, width)
                                }
                            }
                            Box(Modifier.weight(0.95f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoToggle("MONO", "GUARD", monoGuard) {
                                    monoGuard = it
                                    pMap?.put("monoGuard", if (it) 1f else 0f)
                                    sendParam(16, if (it) 1f else 0f)
                                }
                            }
                            Box(Modifier.weight(0.95f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                SkeuoToggle("TUBE", "SAT", tubeOn) {
                                    tubeOn = it
                                    pMap?.put("tubeOn", if (it) 1f else 0f)
                                    sendParam(10, if (it) drive else 0f)
                                }
                            }
                        }
                    }
                }

                // Advanced Drawer + LCD Analyzer Overlay inside Body Box
                this@Column.AnimatedVisibility(
                    visible = showAdvancedDrawer,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xF0B0B2B6))
                            .border(1.dp, Color(0xFF707276)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.95f),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Header row
                            Row(
                                modifier = Modifier.weight(0.11f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "ADVANCED DSP & ANALYZER",
                                    color = Color(0xFF1F2022),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                IconButton(
                                    onClick = { showAdvancedDrawer = false },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Close Advanced", tint = Color(0xFF1F2022))
                                }
                            }

                            // Advanced Knobs Row
                            Row(
                                modifier = Modifier.weight(0.32f).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoKnob("RATIO", String.format("%.1f:1", ratio), (ratio - 1.1f) / 18.9f) {
                                        ratio = 1.1f + it * 18.9f
                                        pMap?.put("ratio", ratio)
                                        if (!isLimitMode) sendParam(2, ratio)
                                    }
                                }
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoKnob("RELEASE", "${releaseMs.toInt()} ms", (releaseMs - 20f) / 1980f) {
                                        releaseMs = 20f + it * 1980f
                                        pMap?.put("releaseMs", releaseMs)
                                        sendParam(6, releaseMs)
                                    }
                                }
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoKnob("LOOKAHEAD", String.format("%.1f ms", lookaheadMs), lookaheadMs / 20f) {
                                        lookaheadMs = it * 20f
                                        pMap?.put("lookaheadMs", lookaheadMs)
                                        sendParam(7, lookaheadMs)
                                    }
                                }
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoKnob("SC HPF", "${scHpfHz.toInt()} Hz", (scHpfHz - 20f) / 280f) {
                                        scHpfHz = 20f + it * 280f
                                        pMap?.put("scHpfHz", scHpfHz)
                                        sendParam(18, scHpfHz)
                                    }
                                }
                            }

                            // Advanced Toggles & Oversample / Linear Phase 4 Row
                            Row(
                                modifier = Modifier.weight(0.25f).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoToggle("AUTO", "RATIO", autoRatio) {
                                        autoRatio = it
                                        pMap?.put("autoRatio", if (it) 1f else 0f)
                                        sendParam(3, if (it) 1f else 0f)
                                    }
                                }
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoToggle("SMART", "REC", autoRecovery) {
                                        autoRecovery = it
                                        pMap?.put("autoRecovery", if (it) 1f else 0f)
                                        sendParam(5, if (it) 1f else 0f)
                                    }
                                }
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoToggle("LA", "SAFE", lookaheadSafe) {
                                        lookaheadSafe = it
                                        pMap?.put("lookaheadSafe", if (it) 1f else 0f)
                                        sendParam(8, if (it) 1f else 0f)
                                    }
                                }
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoToggle("CEIL", "-0.3", safetyCeiling) {
                                        safetyCeiling = it
                                        pMap?.put("safetyCeiling", if (it) 1f else 0f)
                                        sendParam(21, if (it) 1f else 0f)
                                    }
                                }
                                Box(Modifier.weight(1.1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoDropdown("OS:${listOf("OFF", "2x", "4x")[oversampleMode]}") {
                                        oversampleMode = (oversampleMode + 1) % 3
                                        pMap?.put("oversampleMode", oversampleMode.toFloat())
                                        sendParam(22, oversampleMode.toFloat())
                                    }
                                }
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    SkeuoToggle("PHASE", "LIN 4", linearPhase4) {
                                        linearPhase4 = it
                                        pMap?.put("linearPhase4", if (it) 1f else 0f)
                                        sendParam(24, if (it) 1f else 0f)
                                    }
                                }
                            }

                            // Dark LCD Analyzer (GR History + Smart Readouts)
                            Box(
                                modifier = Modifier
                                    .weight(0.32f)
                                    .fillMaxWidth()
                                    .background(Color(0xFF0D111A), RoundedCornerShape(6.dp))
                                    .border(1.dp, Color(0xFF2A3142), RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.88f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "SMART RATIO: ${String.format("%.1f:1", metrics[7])}",
                                            color = Color(0xFF00E5FF),
                                            fontSize = 8.5.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            "REL: ${metrics[8].toInt()} ms",
                                            color = Color(0xFF00E676),
                                            fontSize = 8.5.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            "CREST: ${String.format("%.1f dB", metrics[9])}",
                                            color = Color(0xFFFFB703),
                                            fontSize = 8.5.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                    Canvas(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        val w = size.width
                                        val h = size.height
                                        val step = w / 59f
                                        grPath.reset()
                                        for (i in 0 until 60) {
                                            val ringIdx = (grRingHead + i) % 60
                                            val x = i * step
                                            val y = (grRing[ringIdx] / 20f).coerceIn(0f, 1f) * h
                                            if (i == 0) grPath.moveTo(x, y) else grPath.lineTo(x, y)
                                        }
                                        drawPath(grPath, Color(0xFF00E5FF), style = Stroke(width = 2f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Thin Black Footer (#0B0B0B) with live DSP Proof Telemetry + Version
            val inPkLin = max(metrics[1], metrics[2]).coerceAtLeast(1e-5f)
            val outPkLin = max(metrics[3], metrics[4]).coerceAtLeast(1e-5f)
            val inDb = 20f * log10(inPkLin)
            val outDb = 20f * log10(outPkLin)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (useLandscapeLayout) 0.06f else 0.05f)
                    .background(Color(0xFF0B0B0B), RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(0.96f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "BLK:${metrics[12].toLong()}  IN:${String.format("%.1f", inDb)}dB  OUT:${String.format("%.1f", outDb)}dB  GR:-${String.format("%.1f", metrics[0])}dB",
                        color = Color(0xFF00E5FF),
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "1.0.0 arm64",
                        color = Color(0xFF9CA3AF),
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showPresetDialog) {
        AlertDialog(
            onDismissRequest = { showPresetDialog = false },
            title = { Text("Ultimate Comp Presets") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ucFactoryPresets.forEachIndexed { idx, p ->
                        TextButton(
                            onClick = {
                                presetIndex = idx
                                pMap?.put("presetIndex", idx.toFloat())
                                applyPreset(p)
                                showPresetDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(p.name, color = if (idx == presetIndex) Color(0xFF00E5FF) else Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPresetDialog = false }) { Text("Fechar") }
            }
        )
    }
}

@Composable
private fun AnalogVuMeter(
    needlePos: Float,
    vuModeGr: Boolean,
    outPeak: Float,
    isRed: Boolean,
    onToggleMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1A1B1E))
            .border(2.dp, Color(0xFF3A3C42), RoundedCornerShape(6.dp))
            .padding(3.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Backlit cream face
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF3EAD3), Color(0xFFD5C8A8)),
                    center = Offset(w * 0.5f, h * 0.65f),
                    radius = w * 0.7f
                )
            )

            // Arc scales
            val pivot = Offset(w * 0.5f, h * 1.05f)
            val radius = h * 0.85f
            for (i in 0..20) {
                val frac = i / 20f
                val angleDeg = -130f + frac * 80f
                val rad = Math.toRadians(angleDeg.toDouble())
                val inner = radius * if (i % 5 == 0) 0.80f else 0.86f
                val outer = radius * 0.94f
                val isRedZone = frac >= 0.75f
                drawLine(
                    color = if (isRedZone) Color(0xFFC62828) else Color(0xFF2B2D30),
                    start = Offset(pivot.x + (inner * cos(rad)).toFloat(), pivot.y + (inner * sin(rad)).toFloat()),
                    end = Offset(pivot.x + (outer * cos(rad)).toFloat(), pivot.y + (outer * sin(rad)).toFloat()),
                    strokeWidth = if (i % 5 == 0) 2.5f else 1.2f
                )
            }

            // Blue GR arc
            drawArc(
                color = Color(0xFF1976D2),
                startAngle = -130f,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = Offset(pivot.x - radius * 0.74f, pivot.y - radius * 0.74f),
                size = Size(radius * 1.48f, radius * 1.48f),
                style = Stroke(width = 3f)
            )

            // Needle with shadow
            val needleAngle = Math.toRadians((-130f + needlePos * 80f).toDouble())
            val tipX = pivot.x + (radius * 0.96f * cos(needleAngle)).toFloat()
            val tipY = pivot.y + (radius * 0.96f * sin(needleAngle)).toFloat()
            drawLine(Color.Black.copy(alpha = 0.25f), Offset(pivot.x + 2f, pivot.y), Offset(tipX + 2f, tipY + 2f), strokeWidth = 3f)
            drawLine(Color(0xFF1B1C1E), pivot, Offset(tipX, tipY), strokeWidth = 2.2f)

            // Right-edge blue peak LED bar + Red clip LED
            val ledX = w - 10f
            val ledH = (outPeak.coerceIn(0f, 1f)) * (h - 20f).coerceAtLeast(1f)
            drawRect(Color(0xFF22252A), Offset(ledX, 12f), Size(6f, (h - 20f).coerceAtLeast(1f)))
            if (ledH > 1f) {
                drawRect(Color(0xFF00B0FF), Offset(ledX, h - 8f - ledH), Size(6f, ledH))
            }
            drawCircle(
                color = if (isRed) Color(0xFFFF1744) else Color(0xFF4A151B),
                radius = 4f,
                center = Offset(ledX + 3f, 6f)
            )
        }

        // Face text & OUT|GR selector
        Text(
            text = "ULTIMATE COMP · ADAPTIVE DYNAMICS",
            color = Color(0xFF4A4B4D),
            fontSize = 6.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
        )
        Surface(
            onClick = onToggleMode,
            color = Color(0xFF2B2D30),
            shape = RoundedCornerShape(3.dp),
            modifier = Modifier.align(Alignment.BottomStart).padding(3.dp)
        ) {
            Text(
                text = if (vuModeGr) "OUT | [GR]" else "[OUT] | GR",
                color = Color(0xFFF3EAD3),
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun SkeuoKnob(
    label: String,
    valueText: String,
    normValue: Float,
    modifier: Modifier = Modifier,
    showNumerals: Boolean = false,
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var currentNorm by remember(normValue) { mutableFloatStateOf(normValue.coerceIn(0f, 1f)) }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            color = Color(0xFF3A3A3C),
            fontSize = 7.5.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val squareMod = if (maxWidth >= maxHeight) {
                Modifier.fillMaxHeight(0.94f).aspectRatio(1f, matchHeightConstraintsFirst = true)
            } else {
                Modifier.fillMaxWidth(0.94f).aspectRatio(1f, matchHeightConstraintsFirst = false)
            }

            Box(
                modifier = squareMod
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onValueChange(0.5f)
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            var lastY = down.position.y
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val dy = lastY - change.position.y
                                lastY = change.position.y
                                change.consume()
                                if (abs(dy) > 0.1f) {
                                    currentNorm = (currentNorm + dy / 220f).coerceIn(0f, 1f)
                                    onValueChange(currentNorm)
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = this.size.width * 0.5f
                    val cy = this.size.height * 0.5f
                    val r = (this.size.minDimension * 0.5f) - 3f
                    if (r <= 2f) return@Canvas

                    // Ticks around 270 deg (-135 to +135)
                    val tickCount = if (showNumerals) 10 else 8
                    for (i in 0..tickCount) {
                        val deg = -225f + (i / tickCount.toFloat()) * 270f
                        val rad = Math.toRadians(deg.toDouble())
                        drawLine(
                            color = Color(0xFF5A5C60),
                            start = Offset(cx + ((r - 2f) * cos(rad)).toFloat(), cy + ((r - 2f) * sin(rad)).toFloat()),
                            end = Offset(cx + ((r + 2.5f) * cos(rad)).toFloat(), cy + ((r + 2.5f) * sin(rad)).toFloat()),
                            strokeWidth = 1.4f
                        )
                    }

                    // Contact shadow
                    drawCircle(Color.Black.copy(alpha = 0.28f), radius = r * 0.78f, center = Offset(cx + 1.8f, cy + 2.5f))

                    // Matte black knob body
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFF3E4044), Color(0xFF141517)),
                            center = Offset(cx - r * 0.2f, cy - r * 0.2f),
                            radius = r * 1.1f
                        ),
                        radius = r * 0.76f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(Color(0xFF55575C), radius = r * 0.76f, center = Offset(cx, cy), style = Stroke(width = 1.4f))

                    // White indicator line
                    val angle = Math.toRadians((-225f + currentNorm * 270f).toDouble())
                    drawLine(
                        color = Color.White,
                        start = Offset(cx + (r * 0.25f * cos(angle)).toFloat(), cy + (r * 0.25f * sin(angle)).toFloat()),
                        end = Offset(cx + (r * 0.72f * cos(angle)).toFloat(), cy + (r * 0.72f * sin(angle)).toFloat()),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        Text(
            text = valueText,
            color = Color(0xFF4A4B4E),
            fontSize = 7.5.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SkeuoToggle(
    topLabel: String,
    bottomLabel: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .clickable { onCheckedChange(!checked) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = topLabel,
            color = if (!checked) Color(0xFF1F2022) else Color(0xFF6E7074),
            fontSize = 7.sp,
            lineHeight = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val switchMod = if (maxHeight > 24.dp) {
                Modifier.heightIn(max = 26.dp).fillMaxHeight(0.85f).aspectRatio(0.64f)
            } else {
                Modifier.fillMaxHeight(0.9f).aspectRatio(0.64f)
            }
            Box(
                modifier = switchMod
                    .background(Color(0xFF2B2D30), RoundedCornerShape(9.dp))
                    .border(1.dp, Color(0xFF6B6D70), RoundedCornerShape(9.dp))
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .align(if (checked) Alignment.BottomCenter else Alignment.TopCenter)
                        .background(Color(0xFFDADCDF), CircleShape)
                        .border(1.dp, Color(0xFF7A7C80), CircleShape)
                )
            }
        }
        Text(
            text = bottomLabel,
            color = if (checked) Color(0xFF1F2022) else Color(0xFF6E7074),
            fontSize = 7.sp,
            lineHeight = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SkeuoDropdown(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(4.dp),
        color = Color(0xFFB3B5B8),
        border = BorderStroke(1.dp, Color(0xFF828488))
    ) {
        Text(
            text = "$text ▾",
            color = Color(0xFF1F2022),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
