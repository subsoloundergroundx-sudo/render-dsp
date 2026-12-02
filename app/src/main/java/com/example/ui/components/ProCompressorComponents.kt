package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.RCompMemoryStore
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.*

data class TimeFreqModeInfo(
    val id: Int,
    val name: String,
    val shortName: String,
    val description: String,
    val tag: String
)

val TIME_FREQ_MODES = listOf(
    TimeFreqModeInfo(
        0,
        "Uniform (Fourier)",
        "Uniform FFT",
        "Standard linear-phase FFT analysis with equal time-frequency resolution grid across all frequencies.",
        "Linear Phase"
    ),
    TimeFreqModeInfo(
        1,
        "Multiresolution (Continuous Wavelet / Dual-Quad)",
        "Wavelet Tiling",
        "Variable time-frequency tiling with high time resolution in highs and fine frequency resolution in low bass.",
        "Perceptual"
    ),
    TimeFreqModeInfo(
        2,
        "Pseudo-Multiresolution (Subband Quad Decomposition)",
        "Subband Quad",
        "Efficient 4-band linear-phase FIR quadrature filterbank maintaining 100% flat phase response.",
        "Flat Phase"
    ),
    TimeFreqModeInfo(
        3,
        "Pseudo-Multiresolution (Time Domain, Zero Latency)",
        "Zero Latency",
        "Ultra-fast processing block optimized for real-time live monitoring and tracking with zero latency.",
        "Live 0-Latency"
    )
)

val GRANULARITY_MODES = listOf(
    "Smooth (Mastering)",
    "Standard (Balanced)",
    "Aggressive (Punch)",
    "Extreme (Micro-Granular)"
)

data class BandTextureOption(
    val id: Int,
    val name: String,
    val shortTag: String
)

val BAND_TEXTURE_OPTIONS = listOf(
    BandTextureOption(0, "Granular", "GRAN"),
    BandTextureOption(1, "Warm Tape Granular", "WTG"),
    BandTextureOption(2, "Tubo Válvula", "TUBO"),
    BandTextureOption(3, "Tape", "TAPE"),
    BandTextureOption(4, "Crunch", "CRUNCH"),
    BandTextureOption(5, "Wavefold", "FOLD"),
    BandTextureOption(6, "Warm", "WARM"),
    BandTextureOption(7, "Fuzz", "FUZZ")
)

class ProCompNodesState {
    val freqs = mutableStateListOf(80f, 450f, 2500f, 9000f)
    val gains = mutableStateListOf(0f, 0f, 0f, 0f)
    val qs = mutableStateListOf(0.707f, 1.0f, 1.0f, 0.707f)
    val ratioMults = mutableStateListOf(1.0f, 1.0f, 1.0f, 1.0f)
    val granularities = mutableStateListOf(0.0f, 0.0f, 0.0f, 0.0f)
    val textures = mutableStateListOf(0, 0, 0, 0)
}

@Composable
fun BandTextureGrid(
    selectedTextureId: Int,
    granularity: Float,
    bandNumber: Int,
    onSelectTexture: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeOption = BAND_TEXTURE_OPTIONS.getOrElse(selectedTextureId) { BAND_TEXTURE_OPTIONS[0] }
    val row1 = listOf(BAND_TEXTURE_OPTIONS[0], BAND_TEXTURE_OPTIONS[1], BAND_TEXTURE_OPTIONS[2])
    val row2 = listOf(BAND_TEXTURE_OPTIONS[3], BAND_TEXTURE_OPTIONS[4], BAND_TEXTURE_OPTIONS[5])
    val row3 = listOf(BAND_TEXTURE_OPTIONS[6], BAND_TEXTURE_OPTIONS[7])

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BANDA $bandNumber TEXTURA / DISTORÇÃO",
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = LightGray.copy(alpha = 0.82f),
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = if (granularity > 0.005f) {
                    "ATIVO: ${activeOption.name.uppercase()}"
                } else {
                    "${activeOption.name.uppercase()} · SUBA TEXTURE"
                },
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (granularity > 0.005f) SkyBlueAccent else LightGray.copy(alpha = 0.6f),
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Row 1: Granular | Warm Tape Granular | Tubo Válvula
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val weights = listOf(0.9f, 1.55f, 1.15f)
            row1.forEachIndexed { idx, option ->
                BandTextureChip(
                    option = option,
                    isSelected = selectedTextureId == option.id,
                    onClick = { onSelectTexture(option.id) },
                    modifier = Modifier.weight(weights[idx])
                )
            }
        }

        // Row 2: Tape | Crunch | Wavefold
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val weights = listOf(0.95f, 1.0f, 1.1f)
            row2.forEachIndexed { idx, option ->
                BandTextureChip(
                    option = option,
                    isSelected = selectedTextureId == option.id,
                    onClick = { onSelectTexture(option.id) },
                    modifier = Modifier.weight(weights[idx])
                )
            }
        }

        // Row 3: Warm | Fuzz
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            row3.forEach { option ->
                BandTextureChip(
                    option = option,
                    isSelected = selectedTextureId == option.id,
                    onClick = { onSelectTexture(option.id) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BandTextureChip(
    option: BandTextureOption,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (isSelected) ElectricBlue.copy(alpha = 0.38f) else Color(0xFF0E1625),
        border = BorderStroke(
            1.dp,
            if (isSelected) ProBlue else MediumGray.copy(alpha = 0.65f)
        ),
        modifier = modifier
            .testTag("band_texture_chip_${option.id}")
            .heightIn(min = 34.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Text(
                text = option.name,
                fontSize = 8.5.sp,
                fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                color = if (isSelected) ProBlue else LightGray,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Main Pro Compressor Rack Card UI
 * Includes Pro-Q 3 style 4-band EQ, all 8 visible per-band texture/distortion selectors,
 * and full R-Comp compressor controls directly on the card.
 */
@Composable
fun ProCompressorCard(
    onOpenGraphDialog: () -> Unit,
    modifier: Modifier = Modifier,
    module: DspModuleState? = null
) {
    val context = LocalContext.current
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null

    var selectedNodeIndex by remember(module?.instanceId) { mutableIntStateOf(0) }

    val bypass = if (isClone) module!!.bypassed else AppState.compBypass
    val threshold = if (isClone) (module!!.params["threshold"] ?: 0.0f) else AppState.compThresholdDb
    val ratio = if (isClone) (module!!.params["ratio"] ?: 1.0f) else AppState.compRatio
    val attack = if (isClone) (module!!.params["attack"] ?: 5.0f) else AppState.compAttackMs
    val release = if (isClone) (module!!.params["release"] ?: 80.0f) else AppState.compReleaseMs
    val makeup = if (isClone) (module!!.params["makeup"] ?: 0.0f) else AppState.compMakeupDb
    val knee = if (isClone) (module!!.params["knee"] ?: 0.0f) else AppState.compKneeDb
    val lookaheadMs = if (isClone) (module!!.params["lookaheadMs"] ?: 0.0f) else AppState.compLookaheadMs
    val lookaheadEnabled = if (isClone) ((module!!.params["lookaheadEnabled"] ?: 0.0f) > 0.5f) else AppState.compLookaheadEnabled
    val timeFreqMode = if (isClone) (module!!.params["timeFreqMode"]?.toInt() ?: 1) else AppState.compTimeFreqMode
    val granularityMode = if (isClone) (module!!.params["granularityMode"]?.toInt() ?: 1) else AppState.compGranularityMode
    val granularity = if (isClone) (module!!.params["granularity"] ?: 0.0f) else AppState.compGranularity
    val mix = if (isClone) (module!!.params["mix"] ?: 100.0f) else AppState.compMix
    val stereoLink = if (isClone) (module!!.params["stereoLink"] ?: 100.0f) else AppState.compStereoLink
    val autoMakeup = if (isClone) ((module!!.params["autoMakeup"] ?: 0.0f) > 0.5f) else AppState.compAutoMakeup
    val sidechainHpf = if (isClone) (module!!.params["sidechainHpf"] ?: 30.0f) else AppState.compSidechainHpf

    val cloneNodesState = remember(module?.instanceId, isClone) {
        if (isClone) {
            (module?.instanceAny?.getOrPut("proCompNodes") { ProCompNodesState() } as? ProCompNodesState)
                ?: ProCompNodesState()
        } else null
    }
    val nodeFreqs = if (isClone) cloneNodesState!!.freqs else AppState.compNodeFreqs
    val nodeGains = if (isClone) cloneNodesState!!.gains else AppState.compNodeGains
    val nodeQs = if (isClone) cloneNodesState!!.qs else AppState.compNodeQs
    val nodeRatioMults = if (isClone) cloneNodesState!!.ratioMults else AppState.compNodeRatioMults
    val nodeGranularities = if (isClone) cloneNodesState!!.granularities else AppState.compNodeGranularities
    val nodeTextures = if (isClone) cloneNodesState!!.textures else AppState.compNodeTextures

    fun syncCardNode(index: Int, persist: Boolean = true) {
        if (isClone) {
            DspNative.withInstance(1, slotId) {
                DspNative.setCompNodeParams(
                    index,
                    nodeFreqs[index],
                    nodeGains[index],
                    nodeQs[index],
                    nodeRatioMults[index],
                    nodeGranularities[index],
                    true
                )
                DspNative.setCompNodeTexture(index, nodeTextures[index])
            }
        } else {
            RCompMemoryStore.updateNode(
                index = index,
                freq = nodeFreqs[index],
                gainDb = nodeGains[index],
                q = nodeQs[index],
                ratioMult = nodeRatioMults[index],
                granularity = nodeGranularities[index],
                textureType = nodeTextures[index],
                context = if (persist) context else null
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!isClone) {
                RCompMemoryStore.saveToPreferences(context)
            }
        }
    }

    // Sync state + 4 EQ/granular nodes with Native C++ DSP Engine
    LaunchedEffect(
        module?.instanceId, module?.paramVersion, slotId,
        bypass, threshold, ratio, attack, release, makeup, knee,
        lookaheadMs, lookaheadEnabled, timeFreqMode, granularityMode, granularity,
        mix, stereoLink, autoMakeup, sidechainHpf
    ) {
        DspNative.withInstance(1, slotId) {
            DspNative.setCompBypass(bypass)
            DspNative.setCompThreshold(threshold)
            DspNative.setCompRatio(ratio)
            DspNative.setCompAttack(attack)
            DspNative.setCompRelease(release)
            DspNative.setCompMakeup(makeup)
            DspNative.setCompKnee(knee)
            DspNative.setCompAutoMakeup(autoMakeup)
            DspNative.setCompMix(mix / 100f)
            DspNative.setCompStereoLink(stereoLink / 100f)
            DspNative.setCompSidechainHpf(sidechainHpf)
            DspNative.setCompGranularityMode(granularityMode)
            DspNative.setCompGranularity(granularity)
            DspNative.setCompLookahead(lookaheadMs, lookaheadEnabled)
            DspNative.setCompTimeFreqMode(timeFreqMode)

            for (i in 0..3) {
                DspNative.setCompNodeParams(
                    i,
                    nodeFreqs[i],
                    nodeGains[i],
                    nodeQs[i],
                    nodeRatioMults[i],
                    nodeGranularities[i],
                    true
                )
                DspNative.setCompNodeTexture(i, nodeTextures[i])
            }
        }
    }

    // Live Telemetry + Spectrum Polling
    var grDb by remember(module?.instanceId) { mutableFloatStateOf(0f) }
    var scTriggerDb by remember(module?.instanceId) { mutableFloatStateOf(-96f) }
    var spectrumTick by remember(module?.instanceId) { mutableIntStateOf(0) }
    val telemetryArray = remember(module?.instanceId) { FloatArray(12) }
    val spectrum = remember(module?.instanceId) { FloatArray(64) }
    val peakSpectrum = remember(module?.instanceId) { FloatArray(64) }
    val peakHoldTimers = remember(module?.instanceId) { IntArray(64) }

    LaunchedEffect(module?.instanceId, slotId, AppState.isAudioPlaying, bypass) {
        if (!AppState.isAudioPlaying || bypass) {
            grDb = 0f
            return@LaunchedEffect
        }
        while (true) {
            DspNative.withInstance(1, slotId) {
                DspNative.getCompTelemetry(telemetryArray)
                DspNative.getCompSpectrum(spectrum)
            }
            for (i in spectrum.indices) {
                val curVal = spectrum[i]
                if (curVal >= peakSpectrum[i]) {
                    peakSpectrum[i] = curVal
                    peakHoldTimers[i] = 10
                } else {
                    if (peakHoldTimers[i] > 0) {
                        peakHoldTimers[i]--
                    } else {
                        peakSpectrum[i] = max(curVal, peakSpectrum[i] * 0.94f - 0.05f)
                    }
                }
            }
            grDb = telemetryArray[0]
            scTriggerDb = telemetryArray[3]
            spectrumTick++
            delay(33)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // --- Top Bar: Mode, Lookahead & Expanded Pro-Q 3 + Comp Trigger ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ElectricBlue.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, ProBlue.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .testTag("card_mode_selector_chip")
                        .clickable { onOpenGraphDialog() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (!bypass) ProBlue else MediumGray)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = TIME_FREQ_MODES.getOrElse(timeFreqMode) { TIME_FREQ_MODES[0] }.shortName.uppercase(),
                            color = if (!bypass) ProBlue else LightGray,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Mode",
                            tint = ProBlue,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(5.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (lookaheadEnabled) SkyBlueAccent.copy(alpha = 0.15f) else DarkGray,
                    border = BorderStroke(1.dp, if (lookaheadEnabled) SkyBlueAccent.copy(alpha = 0.4f) else MediumGray)
                ) {
                    Text(
                        text = if (lookaheadEnabled) "LA: ${String.format("%.1f", lookaheadMs)}ms" else "LA: OFF",
                        color = if (lookaheadEnabled) SkyBlueAccent else LightGray.copy(alpha = 0.6f),
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                    )
                }
            }

            Button(
                onClick = onOpenGraphDialog,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricBlue.copy(alpha = 0.25f),
                    contentColor = ProBlue
                ),
                border = BorderStroke(1.dp, ProBlue.copy(alpha = 0.7f)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier
                    .testTag("pro_comp_open_dialog_btn")
                    .height(26.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Expand Pro-Q 3 and Compressor",
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("PRO-Q 3 + COMP", fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold)
            }
        }

        // --- Live Interactive Pro-Q 3 EQ Curve + Dual SC/GR Meter ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF040810))
                    .border(1.dp, ProBlue.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            ) {
                InteractiveProCompCanvas(
                    thresholdDb = threshold,
                    currentGrDb = grDb,
                    scTriggerDb = scTriggerDb,
                    nodeFreqs = nodeFreqs,
                    nodeGains = nodeGains,
                    nodeQs = nodeQs,
                    selectedNode = selectedNodeIndex,
                    spectrum = spectrum,
                    peakSpectrum = peakSpectrum,
                    spectrumTick = spectrumTick,
                    onSelectNode = { selectedNodeIndex = it },
                    onUpdateNode = { idx, freq, gain ->
                        nodeFreqs[idx] = freq
                        nodeGains[idx] = gain
                        syncCardNode(idx)
                    }
                )

                Text(
                    text = "PRO-Q 3 EQ · ${nodeFreqs[selectedNodeIndex].toInt()}Hz ${String.format("%+.1f", nodeGains[selectedNodeIndex])}dB",
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ProBlue.copy(alpha = 0.9f),
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Black.copy(alpha = 0.65f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }

            ProDualFeedbackMeter(
                grDb = grDb,
                scTriggerDb = scTriggerDb,
                thresholdDb = threshold,
                modifier = Modifier
                    .width(66.dp)
                    .fillMaxHeight()
            )
        }

        // --- 4 Pro-Q 3 Band Selector Pills ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val shortBands = listOf("LOW", "L-MID", "H-MID", "AIR")
            shortBands.forEachIndexed { idx, title ->
                val isSelected = selectedNodeIndex == idx
                val texShort = BAND_TEXTURE_OPTIONS.getOrElse(nodeTextures[idx]) { BAND_TEXTURE_OPTIONS[0] }.shortTag
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) ElectricBlue.copy(alpha = 0.35f) else Color(0xFF0C1322),
                    border = BorderStroke(1.dp, if (isSelected) ProBlue else MediumGray.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("card_band_pill_$idx")
                        .clickable { selectedNodeIndex = idx }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "$title ${nodeFreqs[idx].toInt()}Hz",
                            fontSize = 7.5.sp,
                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                            color = if (isSelected) ProBlue else LightGray,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (nodeGranularities[idx] > 0.01f) {
                                "${String.format("%+.1f", nodeGains[idx])}dB · $texShort"
                            } else {
                                "${String.format("%+.1f", nodeGains[idx])}dB · Q${String.format("%.1f", nodeQs[idx])}"
                            },
                            fontSize = 6.8.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (nodeGranularities[idx] > 0.01f) SkyBlueAccent else White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // --- Visible Pro-Q 3 Band EQ + All 8 Textures / Distortions ---
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0A101C)),
            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.3f))
        ) {
            Column(
                modifier = Modifier.padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PRO-Q 3 · BANDA ${selectedNodeIndex + 1} (${nodeFreqs[selectedNodeIndex].toInt()}Hz)",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        color = ProBlue,
                        fontFamily = FontFamily.Monospace
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF101B2E),
                        border = BorderStroke(0.8.dp, ProBlue.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .testTag("card_reset_flat_btn")
                            .clickable {
                                if (isClone) {
                                    val defFreqs = floatArrayOf(80f, 450f, 2500f, 9000f)
                                    val defQs = floatArrayOf(0.707f, 1.0f, 1.0f, 0.707f)
                                    for (i in 0..3) {
                                        nodeFreqs[i] = defFreqs[i]
                                        nodeGains[i] = 0f
                                        nodeQs[i] = defQs[i]
                                        nodeRatioMults[i] = 1.0f
                                        nodeGranularities[i] = 0.0f
                                        nodeTextures[i] = 0
                                        syncCardNode(i, persist = false)
                                    }
                                } else {
                                    RCompMemoryStore.resetToNeutral(context)
                                }
                            }
                    ) {
                        Text(
                            text = "RESET FLAT",
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold,
                            color = SkyBlueAccent,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                BandTextureGrid(
                    selectedTextureId = nodeTextures[selectedNodeIndex],
                    granularity = nodeGranularities[selectedNodeIndex],
                    bandNumber = selectedNodeIndex + 1,
                    onSelectTexture = { texId ->
                        nodeTextures[selectedNodeIndex] = texId
                        syncCardNode(selectedNodeIndex)
                    }
                )

                CompactProSlider(
                    label = "TEXTURE",
                    value = nodeGranularities[selectedNodeIndex],
                    range = 0f..1f,
                    unit = "",
                    accentColor = SkyBlueAccent,
                    onValueChange = {
                        nodeGranularities[selectedNodeIndex] = it
                        syncCardNode(selectedNodeIndex)
                    }
                )
                CompactProSlider(
                    label = "EQ GAIN",
                    value = nodeGains[selectedNodeIndex],
                    range = -18f..18f,
                    unit = "dB",
                    accentColor = ProBlue,
                    onValueChange = {
                        nodeGains[selectedNodeIndex] = it
                        syncCardNode(selectedNodeIndex)
                    }
                )
                CompactProSlider(
                    label = "Q / BW",
                    value = nodeQs[selectedNodeIndex],
                    range = 0.1f..6.0f,
                    unit = "",
                    accentColor = IceBlue,
                    onValueChange = {
                        nodeQs[selectedNodeIndex] = it
                        syncCardNode(selectedNodeIndex)
                    }
                )
                CompactProSlider(
                    label = "RATIO X",
                    value = nodeRatioMults[selectedNodeIndex],
                    range = 0.2f..3.0f,
                    unit = "x",
                    accentColor = ElectricBlue,
                    onValueChange = {
                        nodeRatioMults[selectedNodeIndex] = it
                        syncCardNode(selectedNodeIndex)
                    }
                )
            }
        }

        // --- Visible R-Comp Compressor Controls ---
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0A101C)),
            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.3f))
        ) {
            Column(
                modifier = Modifier.padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "COMPRESSOR (R-COMP)",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        color = ProBlue,
                        fontFamily = FontFamily.Monospace
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "GR: -${String.format("%.1f", grDb.coerceIn(0f, 24f))}dB",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (grDb > 0.5f) SkyBlueAccent else LightGray.copy(alpha = 0.65f),
                            fontFamily = FontFamily.Monospace
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (autoMakeup) ElectricBlue.copy(alpha = 0.35f) else DarkGray,
                            border = BorderStroke(0.8.dp, if (autoMakeup) ProBlue else MediumGray),
                            modifier = Modifier
                                .testTag("card_auto_makeup_toggle")
                                .clickable {
                                    val next = !autoMakeup
                                    if (isClone) {
                                        module!!.params["autoMakeup"] = if (next) 1f else 0f
                                    } else {
                                        RCompMemoryStore.updateMemory(autoMakeup = next, context = context)
                                    }
                                }
                        ) {
                            Text(
                                text = if (autoMakeup) "AUTO: ON" else "AUTO: OFF",
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (autoMakeup) ProBlue else LightGray,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                CompactProSlider(
                    label = "THRESH",
                    value = threshold,
                    range = -60f..0f,
                    unit = "dB",
                    accentColor = ProBlue,
                    onValueChange = {
                        if (isClone) {
                            module!!.params["threshold"] = it
                        } else {
                            AppState.compThresholdDb = it
                            RCompMemoryStore.updateMemory(threshold = it, context = context)
                        }
                    }
                )

                CompactProSlider(
                    label = "RATIO",
                    value = ratio,
                    range = 1f..30f,
                    unit = ":1",
                    accentColor = SkyBlueAccent,
                    onValueChange = {
                        if (isClone) {
                            module!!.params["ratio"] = it
                        } else {
                            AppState.compRatio = it
                            RCompMemoryStore.updateMemory(ratio = it, context = context)
                        }
                    }
                )

                CompactProSlider(
                    label = "ATTACK",
                    value = attack,
                    range = 0.01f..100f,
                    unit = "ms",
                    isLog = true,
                    accentColor = ElectricBlue,
                    onValueChange = {
                        if (isClone) {
                            module!!.params["attack"] = it
                        } else {
                            AppState.compAttackMs = it
                            RCompMemoryStore.updateMemory(attack = it, context = context)
                        }
                    }
                )

                CompactProSlider(
                    label = "RELEASE",
                    value = release,
                    range = 1f..1500f,
                    unit = "ms",
                    isLog = true,
                    accentColor = IceBlue,
                    onValueChange = {
                        if (isClone) {
                            module!!.params["release"] = it
                        } else {
                            AppState.compReleaseMs = it
                            RCompMemoryStore.updateMemory(release = it, context = context)
                        }
                    }
                )

                CompactProSlider(
                    label = "MAKEUP",
                    value = makeup,
                    range = -12f..24f,
                    unit = "dB",
                    accentColor = ProBlue,
                    onValueChange = {
                        if (isClone) {
                            module!!.params["makeup"] = it
                        } else {
                            AppState.compMakeupDb = it
                            RCompMemoryStore.updateMemory(makeup = it, context = context)
                        }
                    }
                )

                CompactProSlider(
                    label = "MIX",
                    value = mix,
                    range = 0f..100f,
                    unit = "%",
                    accentColor = SkyBlueAccent,
                    onValueChange = {
                        if (isClone) {
                            module!!.params["mix"] = it
                        } else {
                            AppState.compMix = it
                            RCompMemoryStore.updateMemory(mix = it, context = context)
                        }
                    }
                )
            }
        }
    }
}

/**
 * Real-Time Dual Feedback Meter for Compressor
 * Displays:
 * 1. Sidechain Key Trigger Signal Intensity (dBFS scale -60dB to 0dB, dynamic Threshold marker line, active trigger pulse LED)
 * 2. Gain Reduction (Inverted 0dB to -24dB meter with multi-gradient ballistics and numeric readout)
 */
@Composable
fun ProDualFeedbackMeter(
    grDb: Float,
    scTriggerDb: Float,
    thresholdDb: Float,
    scIntensity: Float = 0f,
    modifier: Modifier = Modifier
) {
    val isTriggered = scTriggerDb >= thresholdDb && scTriggerDb > -58f
    val clampedScDb = scTriggerDb.coerceIn(-60f, 0f)
    val clampedGrDb = grDb.coerceIn(0f, 24f)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF080D18))
            .border(1.dp, ProBlue.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // --- 1. SIDECHAIN KEY TRIGGER METER ---
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isTriggered) NeonCyan else Color(0xFF16233B))
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    "SC",
                    color = if (isTriggered) NeonCyan else LightGray,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Vertical SC Level Bar with Threshold Line Marker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF04070D))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Signal intensity fill from bottom to top (-60dB to 0dB)
                    val scNorm = ((clampedScDb + 60f) / 60f).coerceIn(0f, 1f)
                    val fillHeight = h * scNorm

                    if (fillHeight > 0.5f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    if (isTriggered) NeonCyan else SkyBlueAccent,
                                    ProBlue,
                                    Color(0xFF0D254C)
                                ),
                                startY = h - fillHeight,
                                endY = h
                            ),
                            topLeft = Offset(0f, h - fillHeight),
                            size = Size(w, fillHeight)
                        )
                    }

                    // Threshold Marker Line
                    val threshNorm = ((thresholdDb.coerceIn(-60f, 0f) + 60f) / 60f).coerceIn(0f, 1f)
                    val threshY = h - (threshNorm * h)
                    drawLine(
                        color = Amber,
                        start = Offset(0f, threshY),
                        end = Offset(w, threshY),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }

            Text(
                text = String.format("%.0f", clampedScDb),
                color = if (isTriggered) NeonCyan else LightGray.copy(alpha = 0.7f),
                fontSize = 7.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }

        // --- 2. GAIN REDUCTION METER ---
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "GR",
                color = if (clampedGrDb > 0.5f) ProBlue else LightGray,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )

            // Vertical GR Bar (Inverted: fills from top 0dB downwards)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF04070D))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    val maxGr = 24f
                    val frac = (clampedGrDb / maxGr).coerceIn(0f, 1f)
                    val barHeight = h * frac

                    if (barHeight > 0.5f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(ProBlue, SkyBlueAccent, Amber, NeonRed),
                                startY = 0f,
                                endY = barHeight.coerceAtLeast(1f)
                            ),
                            topLeft = Offset(0f, 0f),
                            size = Size(w, barHeight)
                        )
                    }
                }
            }

            Text(
                text = String.format("-%.1f", clampedGrDb),
                color = if (clampedGrDb > 6f) NeonRed else if (clampedGrDb > 0.5f) ProBlue else LightGray,
                fontSize = 7.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Compact high-precision slider for the Rack View
 */
@Composable
fun CompactProSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    isLog: Boolean = false,
    accentColor: Color = ProBlue,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            color = LightGray,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(56.dp)
        )

        // Custom Compact Touch Slider Track
        Box(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(DarkGray)
                .pointerInput(range, isLog) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val norm = (change.position.x / size.width).coerceIn(0f, 1f)
                        val newValue = if (isLog) {
                            val minVal = max(0.001f, range.start)
                            val maxVal = range.endInclusive
                            minVal * (maxVal / minVal).pow(norm)
                        } else {
                            range.start + norm * (range.endInclusive - range.start)
                        }
                        onValueChange(newValue)
                    }
                }
                .pointerInput(range, isLog) {
                    detectTapGestures { offset ->
                        val norm = (offset.x / size.width).coerceIn(0f, 1f)
                        val newValue = if (isLog) {
                            val minVal = max(0.001f, range.start)
                            val maxVal = range.endInclusive
                            minVal * (maxVal / minVal).pow(norm)
                        } else {
                            range.start + norm * (range.endInclusive - range.start)
                        }
                        onValueChange(newValue)
                    }
                }
        ) {
            val normProgress = if (isLog) {
                val minVal = max(0.001f, range.start)
                val maxVal = range.endInclusive
                val clamped = value.coerceIn(minVal, maxVal)
                (ln(clamped / minVal) / ln(maxVal / minVal)).coerceIn(0f, 1f)
            } else {
                ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.4f), accentColor)
                    ),
                    size = Size(size.width * normProgress, size.height)
                )

                // Playhead thumb line
                val thumbX = size.width * normProgress
                drawLine(
                    color = White,
                    start = Offset(thumbX, 0f),
                    end = Offset(thumbX, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        // Value text
        val absVal = abs(value)
        val formattedValue = when {
            absVal < 0.1f -> String.format("%.2f", value)
            absVal < 10f -> String.format("%.1f", value)
            else -> String.format("%.0f", value)
        }
        Text(
            text = "$formattedValue$unit",
            fontSize = 8.sp,
            color = accentColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(46.dp)
        )
    }
}

/**
 * Interactive Pro Pop-up Window Dialog
 * Supports:
 * - Real-time Node Dragging (Frequency, Threshold / Gain, Bandwidth Q)
 * - Frequency-specific bandwidth & granularity shaping
 * - Linear Phase Time-Frequency Transformation Mode Dropdown Menu
 * - Sub-millisecond Time Constants & Lookahead Buffer controls
 * - Live real-time audio feedback with spectrum & dynamic transfer curves
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProCompressorGraphDialog(
    module: DspModuleState? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null

    var selectedNodeIndex by remember(module?.instanceId) { mutableIntStateOf(0) }
    var showModeDropdown by remember(module?.instanceId) { mutableStateOf(false) }

    // Read/write parameters from module (clone) or AppState (primary) — neutral 0% effect defaults
    var threshold = if (isClone) (module!!.params["threshold"] ?: 0.0f) else AppState.compThresholdDb
    var ratio = if (isClone) (module!!.params["ratio"] ?: 1.0f) else AppState.compRatio
    var attack = if (isClone) (module!!.params["attack"] ?: 5.0f) else AppState.compAttackMs
    var release = if (isClone) (module!!.params["release"] ?: 80.0f) else AppState.compReleaseMs
    var makeup = if (isClone) (module!!.params["makeup"] ?: 0.0f) else AppState.compMakeupDb
    var knee = if (isClone) (module!!.params["knee"] ?: 0.0f) else AppState.compKneeDb
    var lookaheadMs = if (isClone) (module!!.params["lookaheadMs"] ?: 0.0f) else AppState.compLookaheadMs
    var lookaheadEnabled = if (isClone) ((module!!.params["lookaheadEnabled"] ?: 0.0f) > 0.5f) else AppState.compLookaheadEnabled
    var timeFreqMode = if (isClone) (module!!.params["timeFreqMode"]?.toInt() ?: 1) else AppState.compTimeFreqMode
    var granularityMode = if (isClone) (module!!.params["granularityMode"]?.toInt() ?: 1) else AppState.compGranularityMode
    var mix = if (isClone) (module!!.params["mix"] ?: 100.0f) else AppState.compMix
    var stereoLink = if (isClone) (module!!.params["stereoLink"] ?: 100.0f) else AppState.compStereoLink
    var autoMakeup = if (isClone) ((module!!.params["autoMakeup"] ?: 0.0f) > 0.5f) else AppState.compAutoMakeup
    var sidechainHpf = if (isClone) (module!!.params["sidechainHpf"] ?: 30.0f) else AppState.compSidechainHpf

    fun setThreshold(v: Float) { if (isClone) module!!.params["threshold"] = v else RCompMemoryStore.updateMemory(threshold = v, context = context) }
    fun setRatio(v: Float) { if (isClone) module!!.params["ratio"] = v else RCompMemoryStore.updateMemory(ratio = v, context = context) }
    fun setAttack(v: Float) { if (isClone) module!!.params["attack"] = v else RCompMemoryStore.updateMemory(attack = v, context = context) }
    fun setRelease(v: Float) { if (isClone) module!!.params["release"] = v else RCompMemoryStore.updateMemory(release = v, context = context) }
    fun setMakeup(v: Float) { if (isClone) module!!.params["makeup"] = v else RCompMemoryStore.updateMemory(makeup = v, context = context) }
    fun setKnee(v: Float) { if (isClone) module!!.params["knee"] = v else RCompMemoryStore.updateMemory(knee = v, context = context) }
    fun setLookaheadMs(v: Float) { if (isClone) module!!.params["lookaheadMs"] = v else RCompMemoryStore.updateMemory(lookaheadMs = v, context = context) }
    fun setLookaheadEnabled(v: Boolean) {
        if (isClone) {
            module!!.params["lookaheadEnabled"] = if (v) 1f else 0f
            if (v && (module.params["lookaheadMs"] ?: 0f) < 0.1f) {
                module.params["lookaheadMs"] = 3.0f
            }
        } else {
            val nextMs = if (v && lookaheadMs < 0.1f) 3.0f else lookaheadMs
            RCompMemoryStore.updateMemory(lookaheadMs = nextMs, lookaheadEnabled = v, context = context)
        }
    }
    fun setTimeFreqMode(v: Int) { if (isClone) module!!.params["timeFreqMode"] = v.toFloat() else RCompMemoryStore.updateMemory(timeFreqMode = v, context = context) }
    fun setGranularityMode(v: Int) { if (isClone) module!!.params["granularityMode"] = v.toFloat() else RCompMemoryStore.updateMemory(granularityMode = v, context = context) }
    fun setMix(v: Float) { if (isClone) module!!.params["mix"] = v else RCompMemoryStore.updateMemory(mix = v, context = context) }
    fun setStereoLink(v: Float) { if (isClone) module!!.params["stereoLink"] = v else RCompMemoryStore.updateMemory(stereoLink = v, context = context) }
    fun setAutoMakeup(v: Boolean) { if (isClone) module!!.params["autoMakeup"] = if (v) 1f else 0f else RCompMemoryStore.updateMemory(autoMakeup = v, context = context) }
    fun setSidechainHpf(v: Float) { if (isClone) module!!.params["sidechainHpf"] = v else RCompMemoryStore.updateMemory(sidechainHpf = v, context = context) }

    // 4 Dynamic Frequency Shaping Nodes (Primary reads/writes AppState directly so leaving & re-entering never resets)
    val cloneNodesState = remember(module?.instanceId, isClone) {
        if (isClone) {
            (module?.instanceAny?.getOrPut("proCompNodes") { ProCompNodesState() } as? ProCompNodesState)
                ?: ProCompNodesState()
        } else null
    }
    val nodeFreqs = if (isClone) cloneNodesState!!.freqs else AppState.compNodeFreqs
    val nodeGains = if (isClone) cloneNodesState!!.gains else AppState.compNodeGains
    val nodeQs = if (isClone) cloneNodesState!!.qs else AppState.compNodeQs
    val nodeRatioMults = if (isClone) cloneNodesState!!.ratioMults else AppState.compNodeRatioMults
    val nodeGranularities = if (isClone) cloneNodesState!!.granularities else AppState.compNodeGranularities
    val nodeTextures = if (isClone) cloneNodesState!!.textures else AppState.compNodeTextures

    // Live Telemetry Data
    val telemetry = remember(module?.instanceId) { FloatArray(12) }
    val spectrum = remember(module?.instanceId) { FloatArray(64) }
    val peakSpectrum = remember(module?.instanceId) { FloatArray(64) }
    val peakHoldTimers = remember(module?.instanceId) { IntArray(64) }
    var grDb by remember(module?.instanceId) { mutableFloatStateOf(0f) }
    var scTriggerDb by remember(module?.instanceId) { mutableFloatStateOf(-96f) }
    var spectrumTick by remember(module?.instanceId) { mutableIntStateOf(0) }

    // Sync Native DSP Engine when cloned parameters change inside dialog
    LaunchedEffect(
        module?.instanceId, module?.paramVersion, slotId,
        threshold, ratio, attack, release, makeup, knee,
        lookaheadMs, lookaheadEnabled, timeFreqMode, granularityMode,
        mix, stereoLink, autoMakeup, sidechainHpf
    ) {
        if (isClone) {
            DspNative.withInstance(1, slotId) {
                DspNative.setCompThreshold(threshold)
                DspNative.setCompRatio(ratio)
                DspNative.setCompAttack(attack)
                DspNative.setCompRelease(release)
                DspNative.setCompMakeup(makeup)
                DspNative.setCompKnee(knee)
                DspNative.setCompAutoMakeup(autoMakeup)
                DspNative.setCompMix(mix / 100f)
                DspNative.setCompStereoLink(stereoLink / 100f)
                DspNative.setCompSidechainHpf(sidechainHpf)
                DspNative.setCompGranularityMode(granularityMode)
                DspNative.setCompLookahead(lookaheadMs, lookaheadEnabled)
                DspNative.setCompTimeFreqMode(timeFreqMode)
            }
        }
    }

    // Sync Nodes to Native DSP + Persist Primary Node Edits
    fun syncNode(index: Int, persist: Boolean = true) {
        if (isClone) {
            DspNative.withInstance(1, slotId) {
                DspNative.setCompNodeParams(
                    index,
                    nodeFreqs[index],
                    nodeGains[index],
                    nodeQs[index],
                    nodeRatioMults[index],
                    nodeGranularities[index],
                    true
                )
                DspNative.setCompNodeTexture(index, nodeTextures[index])
            }
        } else {
            RCompMemoryStore.updateNode(
                index = index,
                freq = nodeFreqs[index],
                gainDb = nodeGains[index],
                q = nodeQs[index],
                ratioMult = nodeRatioMults[index],
                granularity = nodeGranularities[index],
                textureType = nodeTextures[index],
                context = if (persist) context else null
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!isClone) {
                RCompMemoryStore.saveToPreferences(context)
            }
        }
    }

    LaunchedEffect(module?.instanceId, slotId, AppState.isAudioPlaying) {
        for (i in 0..3) syncNode(i, persist = false)
        if (!AppState.isAudioPlaying) {
            grDb = 0f
            return@LaunchedEffect
        }
        while (true) {
            DspNative.withInstance(1, slotId) {
                DspNative.getCompTelemetry(telemetry)
                DspNative.getCompSpectrum(spectrum)
            }

            // Peak hold decay calculation for compressor spectrum
            for (i in spectrum.indices) {
                val curVal = spectrum[i]
                if (curVal >= peakSpectrum[i]) {
                    peakSpectrum[i] = curVal
                    peakHoldTimers[i] = 10
                } else {
                    if (peakHoldTimers[i] > 0) {
                        peakHoldTimers[i]--
                    } else {
                        peakSpectrum[i] = max(curVal, peakSpectrum[i] * 0.94f - 0.05f)
                    }
                }
            }

            grDb = telemetry[0]
            scTriggerDb = telemetry[3]
            spectrumTick++
            delay(33)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF070C16)),
            border = BorderStroke(1.dp, ProBlue.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .shadow(10.dp, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                // --- Top Header ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElectricBlue.copy(alpha = 0.3f))
                                .border(1.dp, ProBlue, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = ProBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column {
                            Text(
                                text = "PRO DYNAMIC COMPRESSOR",
                                color = White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "Multi-Resolution Linear-Phase Processing Chain",
                                color = ProBlue.copy(alpha = 0.8f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Live Top Dual Feedback Meter in Dialog
                        ProDualFeedbackMeter(
                            grDb = grDb,
                            scTriggerDb = scTriggerDb,
                            thresholdDb = threshold,
                            modifier = Modifier
                                .width(78.dp)
                                .height(38.dp)
                        )

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = LightGray
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // --- Transformation Mode Selector Bar with Pop-up Menu ---
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E1626))
                        .border(1.dp, ElectricBlue.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TIME-FREQUENCY TRANSFORMATION MODE",
                            color = LightGray.copy(alpha = 0.6f),
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = TIME_FREQ_MODES.getOrElse(timeFreqMode) { TIME_FREQ_MODES[0] }.name,
                            color = ProBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Mode Selection Trigger
                    Box {
                        Button(
                            onClick = { showModeDropdown = true },
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue.copy(alpha = 0.3f),
                                contentColor = White
                            ),
                            border = BorderStroke(1.dp, ProBlue),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("CHANGE MODE", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(14.dp))
                        }

                        // Mixing Plugin Style Pop-up Menu
                        DropdownMenu(
                            expanded = showModeDropdown,
                            onDismissRequest = { showModeDropdown = false },
                            modifier = Modifier
                                .background(Color(0xFF0A101D))
                                .border(1.dp, ProBlue.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .width(320.dp)
                        ) {
                            TIME_FREQ_MODES.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = mode.name,
                                                    color = if (timeFreqMode == mode.id) ProBlue else White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(3.dp),
                                                    color = if (timeFreqMode == mode.id) ElectricBlue.copy(alpha = 0.3f) else DarkGray,
                                                    border = BorderStroke(0.5.dp, if (timeFreqMode == mode.id) ProBlue else MediumGray)
                                                ) {
                                                    Text(
                                                        text = mode.tag,
                                                        color = if (timeFreqMode == mode.id) ProBlue else LightGray,
                                                        fontSize = 7.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = mode.description,
                                                color = LightGray.copy(alpha = 0.7f),
                                                fontSize = 8.5.sp,
                                                lineHeight = 11.sp
                                            )
                                        }
                                    },
                                    onClick = {
                                        setTimeFreqMode(mode.id)
                                        showModeDropdown = false
                                    },
                                    modifier = Modifier.background(
                                        if (timeFreqMode == mode.id) ElectricBlue.copy(alpha = 0.15f) else Color.Transparent
                                    )
                                )
                                if (mode.id < 3) {
                                    Divider(color = MediumGray.copy(alpha = 0.5f), thickness = 0.5.dp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // --- Interactive Dynamic Frequency & Transfer Canvas ---
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF040810))
                        .border(1.dp, ElectricBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                ) {
                    InteractiveProCompCanvas(
                        thresholdDb = threshold,
                        currentGrDb = grDb,
                        scTriggerDb = scTriggerDb,
                        nodeFreqs = nodeFreqs,
                        nodeGains = nodeGains,
                        nodeQs = nodeQs,
                        selectedNode = selectedNodeIndex,
                        spectrum = spectrum,
                        peakSpectrum = peakSpectrum,
                        spectrumTick = spectrumTick,
                        onSelectNode = { selectedNodeIndex = it },
                        onUpdateNode = { idx, freq, gain ->
                            nodeFreqs[idx] = freq
                            nodeGains[idx] = gain
                            syncNode(idx)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // --- Node Selector Pills & Band Shaping Quick Controls ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bandNames = listOf("LOW (80Hz)", "LOW-MID (450Hz)", "HIGH-MID (2.5k)", "HIGH/AIR (9k)")
                    bandNames.forEachIndexed { index, name ->
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (selectedNodeIndex == index) ElectricBlue.copy(alpha = 0.35f) else Color(0xFF0C1322),
                            border = BorderStroke(
                                1.dp,
                                if (selectedNodeIndex == index) ProBlue else MediumGray.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedNodeIndex = index }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = name,
                                    fontSize = 8.sp,
                                    fontWeight = if (selectedNodeIndex == index) FontWeight.Black else FontWeight.Bold,
                                    color = if (selectedNodeIndex == index) ProBlue else LightGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val texShort = BAND_TEXTURE_OPTIONS.getOrElse(nodeTextures[index]) { BAND_TEXTURE_OPTIONS[0] }.shortTag
                                val subLabel = if (nodeGranularities[index] > 0.01f) {
                                    "${String.format("%.1f", nodeGains[index])}dB · $texShort ${(nodeGranularities[index] * 100).toInt()}%"
                                } else {
                                    "${String.format("%.1f", nodeGains[index])}dB / Q:${String.format("%.2f", nodeQs[index])}"
                                }
                                Text(
                                    text = subLabel,
                                    fontSize = 6.8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (nodeGranularities[index] > 0.01f) SkyBlueAccent else if (selectedNodeIndex == index) White else LightGray.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // --- Scrollable Parameters & Precision Shaping Controls ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Selected Band Granularity & Bandwidth Shaping
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A101C)),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.25f))
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "BAND ${selectedNodeIndex + 1} SHAPING (NODE ${selectedNodeIndex + 1})",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ProBlue,
                                    fontFamily = FontFamily.Monospace
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "FREQ: ${nodeFreqs[selectedNodeIndex].toInt()}Hz",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = White,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF101B2E),
                                        border = BorderStroke(0.8.dp, ProBlue.copy(alpha = 0.55f)),
                                        modifier = Modifier.clickable {
                                            if (isClone) {
                                                val defFreqs = floatArrayOf(80f, 450f, 2500f, 9000f)
                                                val defQs = floatArrayOf(0.707f, 1.0f, 1.0f, 0.707f)
                                                for (i in 0..3) {
                                                    nodeFreqs[i] = defFreqs[i]
                                                    nodeGains[i] = 0f
                                                    nodeQs[i] = defQs[i]
                                                    nodeRatioMults[i] = 1.0f
                                                    nodeGranularities[i] = 0.0f
                                                    nodeTextures[i] = 0
                                                    syncNode(i, persist = false)
                                                }
                                                module!!.params["threshold"] = 0.0f
                                                module.params["ratio"] = 1.0f
                                                module.params["knee"] = 0.0f
                                                module.params["makeup"] = 0.0f
                                                module.params["lookaheadMs"] = 0.0f
                                                module.params["lookaheadEnabled"] = 0.0f
                                            } else {
                                                RCompMemoryStore.resetToNeutral(context)
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = "RESET FLAT",
                                            fontSize = 7.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SkyBlueAccent,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    CompactProSlider(
                                        label = "Q / BW",
                                        value = nodeQs[selectedNodeIndex],
                                        range = 0.1f..6.0f,
                                        unit = "",
                                        accentColor = SkyBlueAccent,
                                        onValueChange = {
                                            nodeQs[selectedNodeIndex] = it
                                            syncNode(selectedNodeIndex)
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    CompactProSlider(
                                        label = "RATIO MULT",
                                        value = nodeRatioMults[selectedNodeIndex],
                                        range = 0.2f..3.0f,
                                        unit = "x",
                                        accentColor = ProBlue,
                                        onValueChange = {
                                            nodeRatioMults[selectedNodeIndex] = it
                                            syncNode(selectedNodeIndex)
                                        }
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    CompactProSlider(
                                        label = "TEXTURE",
                                        value = nodeGranularities[selectedNodeIndex],
                                        range = 0f..1f,
                                        unit = "",
                                        accentColor = IceBlue,
                                        onValueChange = {
                                            nodeGranularities[selectedNodeIndex] = it
                                            syncNode(selectedNodeIndex)
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    CompactProSlider(
                                        label = "OFFSET",
                                        value = nodeGains[selectedNodeIndex],
                                        range = -18f..18f,
                                        unit = "dB",
                                        accentColor = ElectricBlue,
                                        onValueChange = {
                                            nodeGains[selectedNodeIndex] = it
                                            syncNode(selectedNodeIndex)
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            BandTextureGrid(
                                selectedTextureId = nodeTextures[selectedNodeIndex],
                                granularity = nodeGranularities[selectedNodeIndex],
                                bandNumber = selectedNodeIndex + 1,
                                onSelectTexture = { texId ->
                                    nodeTextures[selectedNodeIndex] = texId
                                    syncNode(selectedNodeIndex)
                                }
                            )
                        }
                    }

                    // Compressor Dynamics (R-Comp) Section
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A101C)),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "COMPRESSOR DYNAMICS (R-COMP)",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ProBlue,
                                    fontFamily = FontFamily.Monospace
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "AUTO MAKEUP",
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (autoMakeup) SkyBlueAccent else LightGray.copy(alpha = 0.65f),
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Switch(
                                        checked = autoMakeup,
                                        onCheckedChange = { setAutoMakeup(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = ProBlue,
                                            checkedTrackColor = ElectricBlue.copy(alpha = 0.4f)
                                        ),
                                        modifier = Modifier
                                            .testTag("dialog_auto_makeup_switch")
                                            .height(20.dp)
                                    )
                                }
                            }

                            CompactProSlider(
                                label = "THRESH",
                                value = threshold,
                                range = -60f..0f,
                                unit = "dB",
                                accentColor = ProBlue,
                                onValueChange = { setThreshold(it) }
                            )
                            CompactProSlider(
                                label = "RATIO",
                                value = ratio,
                                range = 1f..30f,
                                unit = ":1",
                                accentColor = SkyBlueAccent,
                                onValueChange = { setRatio(it) }
                            )
                            CompactProSlider(
                                label = "MAKEUP",
                                value = makeup,
                                range = -12f..24f,
                                unit = "dB",
                                accentColor = ElectricBlue,
                                onValueChange = { setMakeup(it) }
                            )
                        }
                    }

                    // Lookahead Buffer & Granularity Mode Section
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A101C)),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.25f))
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "LOOKAHEAD BUFFER",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ProBlue,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Switch(
                                        checked = lookaheadEnabled,
                                        onCheckedChange = { setLookaheadEnabled(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = ProBlue,
                                            checkedTrackColor = ElectricBlue.copy(alpha = 0.4f)
                                        ),
                                        modifier = Modifier.height(20.dp)
                                    )
                                }

                                Text(
                                    text = if (lookaheadEnabled) "${String.format("%.1f", lookaheadMs)} ms (Zero Overshoot)" else "BYPASSED",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (lookaheadEnabled) SkyBlueAccent else LightGray.copy(alpha = 0.5f),
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            if (lookaheadEnabled) {
                                Spacer(modifier = Modifier.height(4.dp))
                                CompactProSlider(
                                    label = "BUFFER TIME",
                                    value = lookaheadMs,
                                    range = 0.1f..15.0f,
                                    unit = "ms",
                                    accentColor = SkyBlueAccent,
                                    onValueChange = { setLookaheadMs(it) }
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Granularity Mode Selector
                            Text(
                                text = "GRANULARITY DETECTOR SCALING",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = LightGray.copy(alpha = 0.7f),
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                GRANULARITY_MODES.forEachIndexed { idx, label ->
                                    val isSelected = granularityMode == idx
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) ElectricBlue.copy(alpha = 0.4f) else DarkGray,
                                        border = BorderStroke(1.dp, if (isSelected) ProBlue else MediumGray),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { setGranularityMode(idx) }
                                    ) {
                                        Text(
                                            text = label.split(" ")[0].uppercase(),
                                            fontSize = 7.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Normal,
                                            color = if (isSelected) ProBlue else LightGray,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Advanced Dynamics Time Constants (Attack, Release, Knee, HPF, Stereo Link, Mix)
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A101C)),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.25f))
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = "ADVANCED TIME CONSTANTS & ROUTING",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = ProBlue,
                                fontFamily = FontFamily.Monospace
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    CompactProSlider(
                                        label = "ATTACK",
                                        value = attack,
                                        range = 0.01f..200f,
                                        unit = "ms",
                                        isLog = true,
                                        accentColor = ProBlue,
                                        onValueChange = { setAttack(it) }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    CompactProSlider(
                                        label = "RELEASE",
                                        value = release,
                                        range = 0.5f..2000f,
                                        unit = "ms",
                                        isLog = true,
                                        accentColor = SkyBlueAccent,
                                        onValueChange = { setRelease(it) }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    CompactProSlider(
                                        label = "KNEE",
                                        value = knee,
                                        range = 0f..24f,
                                        unit = "dB",
                                        accentColor = ElectricBlue,
                                        onValueChange = { setKnee(it) }
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    CompactProSlider(
                                        label = "SC HPF",
                                        value = sidechainHpf,
                                        range = 10f..400f,
                                        unit = "Hz",
                                        accentColor = IceBlue,
                                        onValueChange = { setSidechainHpf(it) }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    CompactProSlider(
                                        label = "ST LINK",
                                        value = stereoLink,
                                        range = 0f..100f,
                                        unit = "%",
                                        accentColor = ProBlue,
                                        onValueChange = { setStereoLink(it) }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    CompactProSlider(
                                        label = "PARALLEL MIX",
                                        value = mix,
                                        range = 0f..100f,
                                        unit = "%",
                                        accentColor = SkyBlueAccent,
                                        onValueChange = { setMix(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive Touch Canvas with Multi-Resolution Waterfall & Draggable Nodes
 */
@Composable
fun InteractiveProCompCanvas(
    thresholdDb: Float,
    currentGrDb: Float,
    scTriggerDb: Float = -96f,
    nodeFreqs: List<Float>,
    nodeGains: List<Float>,
    nodeQs: List<Float> = listOf(0.707f, 1.0f, 1.0f, 0.707f),
    selectedNode: Int,
    spectrum: FloatArray,
    peakSpectrum: FloatArray = FloatArray(0),
    spectrumTick: Int = 0,
    onSelectNode: (Int) -> Unit,
    onUpdateNode: (Int, Float, Float) -> Unit
) {
    var draggingNodeIndex by remember { mutableIntStateOf(-1) }

    val spectrumPath = remember { Path() }
    val peakPath = remember { Path() }
    val nodePath = remember { Path() }
    val fillPath = remember { Path() }

    val logFreqNormX = remember {
        val logRange = ln(20000f / 20f)
        val freqs = floatArrayOf(50f, 100f, 250f, 500f, 1000f, 2500f, 5000f, 10000f, 15000f)
        FloatArray(freqs.size) { i -> (ln(freqs[i] / 20f) / logRange).coerceIn(0f, 1f) }
    }
    val gainGridDbs = remember { floatArrayOf(-12f, -6f, 0f, 6f, 12f) }
    val curveSampleFreqs = remember {
        FloatArray(81) { i -> 20f * (20000f / 20f).pow(i / 80f) }
    }
    val spectrumBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(SkyBlueAccent.copy(alpha = 0.4f), ProBlue.copy(alpha = 0.7f), White.copy(alpha = 0.9f))
        )
    }
    val grBarBrush = remember {
        Brush.verticalGradient(colors = listOf(ProBlue, SkyBlueAccent, Amber, NeonRed))
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(nodeFreqs, nodeGains) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val w = size.width
                        val h = size.height
                        val logRange = ln(20000f / 20f)

                        var closestIdx = -1
                        var closestDist = 48.dp.toPx()

                        nodeFreqs.forEachIndexed { i, freq ->
                            val normX = (ln(freq / 20f) / logRange).coerceIn(0f, 1f)
                            val normY = (1f - ((nodeGains[i] + 18f) / 36f)).coerceIn(0f, 1f)
                            val dist = hypot(offset.x - normX * w, offset.y - normY * h)
                            if (dist < closestDist) {
                                closestDist = dist
                                closestIdx = i
                            }
                        }

                        if (closestIdx != -1) {
                            draggingNodeIndex = closestIdx
                            onSelectNode(closestIdx)
                        }
                    },
                    onDragEnd = { draggingNodeIndex = -1 },
                    onDragCancel = { draggingNodeIndex = -1 },
                    onDrag = { change, _ ->
                        if (draggingNodeIndex != -1) {
                            change.consume()
                            val w = size.width
                            val h = size.height
                            val normX = (change.position.x / w).coerceIn(0f, 1f)
                            val normY = (change.position.y / h).coerceIn(0f, 1f)
                            val newFreq = 20f * (20000f / 20f).pow(normX)
                            val newGain = (1f - normY) * 36f - 18f
                            onUpdateNode(draggingNodeIndex, newFreq, newGain)
                        }
                    }
                )
            }
            .pointerInput(nodeFreqs, nodeGains) {
                detectTapGestures { offset ->
                    val w = size.width
                    val h = size.height
                    val logRange = ln(20000f / 20f)
                    var closestIdx = 0
                    var minDist = Float.MAX_VALUE
                    nodeFreqs.forEachIndexed { i, freq ->
                        val normX = (ln(freq / 20f) / logRange).coerceIn(0f, 1f)
                        val normY = (1f - ((nodeGains[i] + 18f) / 36f)).coerceIn(0f, 1f)
                        val dist = hypot(offset.x - normX * w, offset.y - normY * h)
                        if (dist < minDist) {
                            minDist = dist
                            closestIdx = i
                        }
                    }
                    onSelectNode(closestIdx)
                }
            }
    ) {
        // Read spectrumTick so live spectrum redraws smoothly on each poll
        @Suppress("UNUSED_VARIABLE")
        val frameTick = spectrumTick
        val w = size.width
        val h = size.height
        val logRange = ln(20000f / 20f)
        val ln2 = ln(2f)

        // 1. Frequency & dB Grid
        for (i in logFreqNormX.indices) {
            val px = logFreqNormX[i] * w
            drawLine(
                color = Color(0xFF101B2E),
                start = Offset(px, 0f),
                end = Offset(px, h),
                strokeWidth = 1f
            )
        }
        for (i in gainGridDbs.indices) {
            val g = gainGridDbs[i]
            val py = (1f - ((g + 18f) / 36f)) * h
            drawLine(
                color = if (g == 0f) Color(0xFF1B2B48) else Color(0xFF0F1829),
                start = Offset(0f, py),
                end = Offset(w, py),
                strokeWidth = if (g == 0f) 1.5f else 1f
            )
        }

        // 2. Real-time Multi-Resolution Spectrum Waterfall
        if (spectrum.isNotEmpty()) {
            spectrumPath.reset()
            val numBins = spectrum.size
            val denom = (numBins - 1).coerceAtLeast(1).toFloat()

            for (i in 0 until numBins) {
                val px = (i / denom) * w
                val specGainDb = spectrum[i].coerceIn(-30f, 18f)
                val py = (1f - ((specGainDb + 18f) / 36f)).coerceIn(0f, 1f) * h
                if (i == 0) spectrumPath.moveTo(px, py) else spectrumPath.lineTo(px, py)
            }

            drawPath(
                spectrumPath,
                brush = spectrumBrush,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // 2.1 Peak-Hold Envelope with Slow Decay
            if (peakSpectrum.size == numBins) {
                peakPath.reset()
                for (i in 0 until numBins) {
                    val px = (i / denom) * w
                    val peakGainDb = peakSpectrum[i].coerceIn(-30f, 18f)
                    val py = (1f - ((peakGainDb + 18f) / 36f)).coerceIn(0f, 1f) * h
                    if (i == 0) peakPath.moveTo(px, py) else peakPath.lineTo(px, py)

                    if (peakGainDb - spectrum[i] > 2.5f) {
                        drawCircle(
                            color = Amber.copy(alpha = 0.75f),
                            radius = 2.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                }
                drawPath(
                    peakPath,
                    color = Amber.copy(alpha = 0.65f),
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                    )
                )
            }
        }

        // 3. Frequency Dynamic Shaping Curve through Nodes
        nodePath.reset()
        fillPath.reset()
        fillPath.moveTo(0f, h / 2f)

        val sampleCount = curveSampleFreqs.size - 1
        for (i in curveSampleFreqs.indices) {
            val freqHz = curveSampleFreqs[i]
            var compositeGain = 0f
            for (idx in nodeFreqs.indices) {
                val dist = abs(ln(freqHz / nodeFreqs[idx]) / ln2)
                val q = (if (idx < nodeQs.size) nodeQs[idx] else 1.0f).coerceIn(0.15f, 6.0f)
                val sigmaOct = (1.0f / q).coerceIn(0.15f, 2.5f)
                val weight = exp(-0.5f * (dist * dist) / (sigmaOct * sigmaOct))
                compositeGain += nodeGains[idx] * weight
            }

            val px = (i / sampleCount.toFloat()) * w
            val py = (1f - ((compositeGain + 18f) / 36f)).coerceIn(0f, 1f) * h

            if (i == 0) nodePath.moveTo(px, py) else nodePath.lineTo(px, py)
            fillPath.lineTo(px, py)
        }
        fillPath.lineTo(w, h / 2f)
        fillPath.close()

        drawPath(
            fillPath,
            color = ElectricBlue.copy(alpha = 0.14f)
        )

        drawPath(
            nodePath,
            color = ProBlue,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        // 4. Interactive Node Handles
        for (index in nodeFreqs.indices) {
            val freq = nodeFreqs[index]
            val normX = (ln(freq / 20f) / logRange).coerceIn(0f, 1f)
            val normY = (1f - ((nodeGains[index] + 18f) / 36f)).coerceIn(0f, 1f)
            val nodeX = normX * w
            val nodeY = normY * h
            val isSelected = selectedNode == index

            if (isSelected) {
                drawCircle(
                    color = ProBlue.copy(alpha = 0.28f),
                    radius = 16.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )
            }

            drawCircle(
                color = if (isSelected) White else ElectricBlue,
                radius = if (isSelected) 8.dp.toPx() else 6.dp.toPx(),
                center = Offset(nodeX, nodeY)
            )
            drawCircle(
                color = if (isSelected) ProBlue else DarkGray,
                radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(),
                center = Offset(nodeX, nodeY)
            )
        }

        // 5. Live Sidechain Key Trigger Indicator
        if (scTriggerDb > -58f) {
            val isTriggered = scTriggerDb >= thresholdDb
            val scPy = (1f - ((scTriggerDb.coerceIn(-30f, 18f) + 18f) / 36f)).coerceIn(0f, 1f) * h

            drawLine(
                color = if (isTriggered) NeonCyan.copy(alpha = 0.85f) else SkyBlueAccent.copy(alpha = 0.4f),
                start = Offset(0f, scPy),
                end = Offset(w, scPy),
                strokeWidth = if (isTriggered) 1.5.dp.toPx() else 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            )
            drawCircle(
                color = if (isTriggered) NeonCyan else SkyBlueAccent,
                radius = if (isTriggered) 4.dp.toPx() else 2.5.dp.toPx(),
                center = Offset(6.dp.toPx(), scPy)
            )
        }

        // 6. Right-Edge Live Gain Reduction Mini-Tower
        if (currentGrDb > 0.1f) {
            val grBarW = 6.dp.toPx()
            val grH = h * (currentGrDb / 24f).coerceIn(0f, 1f)
            drawRect(
                brush = grBarBrush,
                topLeft = Offset(w - grBarW - 4.dp.toPx(), 4.dp.toPx()),
                size = Size(grBarW, grH)
            )
        }
    }
}
