package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.layout.LayoutManager
import com.example.DspNative
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// SIDECHAIN STATE & REGISTRY
// ---------------------------------------------------------------------------

class SidechainConfigState(
    val moduleId: Int,
    initialEnabled: Boolean = false,
    initialSourceTrack: Int = -1,
    initialMode: Int = 0, // 0=Volume, 1=Multiband, 2=Spectral
    initialThreshold: Float = -18f,
    initialAmount: Float = 60f,
    initialRatio: Float = 4f,
    initialAttack: Float = 10f,
    initialRelease: Float = 120f,
    initialLowCross: Float = 200f,
    initialHighCross: Float = 3500f,
    initialTargetBand: Int = 0, // 0=Low, 1=Mid, 2=High, 3=Auto
    initialSpectralSens: Float = 1.0f,
    initialSpectralSharp: Float = 1.0f,
    initialListen: Boolean = false
) {
    var enabled by mutableStateOf(initialEnabled)
    var sourceTrack by mutableStateOf(initialSourceTrack) // -1 = OFF
    var mode by mutableStateOf(initialMode)
    var thresholdDb by mutableStateOf(initialThreshold)
    var amount by mutableStateOf(initialAmount)
    var ratio by mutableStateOf(initialRatio)
    var attackMs by mutableStateOf(initialAttack)
    var releaseMs by mutableStateOf(initialRelease)
    var lowCrossover by mutableStateOf(initialLowCross)
    var highCrossover by mutableStateOf(initialHighCross)
    var targetBand by mutableStateOf(initialTargetBand)
    var spectralSens by mutableStateOf(initialSpectralSens)
    var spectralSharpness by mutableStateOf(initialSpectralSharp)
    var listen by mutableStateOf(initialListen)

    fun syncToNative() {
        DspNative.setSidechainConfig(
            moduleId = moduleId,
            enabled = enabled,
            sourceTrack = sourceTrack,
            mode = mode,
            thresholdDb = thresholdDb,
            amount = amount,
            ratio = ratio,
            attackMs = attackMs,
            releaseMs = releaseMs,
            lowCrossover = lowCrossover,
            highCrossover = highCrossover,
            targetBand = targetBand,
            spectralSensitivity = spectralSens,
            spectralSharpness = spectralSharpness,
            listen = listen
        )
    }
}

object SidechainRegistry {
    private val configs = mutableStateMapOf<Int, SidechainConfigState>()

    fun getOrCreate(moduleId: Int): SidechainConfigState {
        return configs.getOrPut(moduleId) {
            SidechainConfigState(moduleId = moduleId).apply {
                syncToNative()
            }
        }
    }

    fun getAllConfigs(): Map<Int, SidechainConfigState> = configs

    data class SidechainPreset(
        val name: String,
        val mode: Int,
        val thresholdDb: Float,
        val amount: Float,
        val ratio: Float,
        val attackMs: Float,
        val releaseMs: Float,
        val targetBand: Int = 0,
        val lowCross: Float = 200f,
        val highCross: Float = 3500f,
        val spectralSens: Float = 1.0f,
        val spectralSharpness: Float = 1.0f
    )

    val PRESETS = listOf(
        SidechainPreset(
            name = "Kick Duck (Punchy)",
            mode = 0,
            thresholdDb = -18f,
            amount = 75f,
            ratio = 5f,
            attackMs = 3f,
            releaseMs = 90f
        ),
        SidechainPreset(
            name = "Kick Duck (Smooth)",
            mode = 0,
            thresholdDb = -14f,
            amount = 45f,
            ratio = 3f,
            attackMs = 12f,
            releaseMs = 150f
        ),
        SidechainPreset(
            name = "Sub Duck Only (<180Hz)",
            mode = 1,
            thresholdDb = -16f,
            amount = 85f,
            ratio = 6f,
            attackMs = 5f,
            releaseMs = 100f,
            targetBand = 0,
            lowCross = 180f
        ),
        SidechainPreset(
            name = "Vocal Mid Carve (300Hz-3.5k)",
            mode = 1,
            thresholdDb = -15f,
            amount = 65f,
            ratio = 4f,
            attackMs = 8f,
            releaseMs = 140f,
            targetBand = 1,
            lowCross = 300f,
            highCross = 3500f
        ),
        SidechainPreset(
            name = "Air Unmask (>4.5kHz)",
            mode = 1,
            thresholdDb = -18f,
            amount = 50f,
            ratio = 3.5f,
            attackMs = 6f,
            releaseMs = 120f,
            targetBand = 2,
            highCross = 4500f
        ),
        SidechainPreset(
            name = "Dynamic Spectral Space",
            mode = 2,
            thresholdDb = -22f,
            amount = 70f,
            ratio = 4f,
            attackMs = 10f,
            releaseMs = 110f,
            spectralSens = 1.2f,
            spectralSharpness = 1.0f
        ),
        SidechainPreset(
            name = "Surgical De-clash (Soothe Style)",
            mode = 2,
            thresholdDb = -26f,
            amount = 90f,
            ratio = 6f,
            attackMs = 4f,
            releaseMs = 80f,
            spectralSens = 1.8f,
            spectralSharpness = 1.6f
        ),
        SidechainPreset(
            name = "Vocal / Snare Spectral Split",
            mode = 2,
            thresholdDb = -16f,
            amount = 60f,
            ratio = 4f,
            attackMs = 8f,
            releaseMs = 120f,
            spectralSens = 1.0f,
            spectralSharpness = 1.2f
        )
    )
}

// ---------------------------------------------------------------------------
// SMART SIDECHAIN BUTTON (Header Pill)
// ---------------------------------------------------------------------------

@Composable
fun SmartSidechainButton(
    moduleId: Int,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = remember(moduleId) { SidechainRegistry.getOrCreate(moduleId) }

    // Read real-time telemetry when enabled
    val tele = remember { FloatArray(13) }
    var currentGR by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(moduleId, config.enabled, config.sourceTrack, AppState.isAudioPlaying) {
        if (!AppState.isAudioPlaying || !config.enabled || config.sourceTrack < 0) {
            currentGR = 0f
            return@LaunchedEffect
        }
        while (AppState.isAudioPlaying && config.enabled && config.sourceTrack >= 0) {
            val ok = DspNative.getSidechainTelemetry(moduleId, tele)
            currentGR = if (ok) tele[0] else 0f
            delay(50)
        }
        currentGR = 0f
    }

    val isActive = config.enabled && config.sourceTrack >= 0
    val modeColor = when (config.mode) {
        0 -> Color(0xFF00E5FF) // Cyan (Volume Ducking)
        1 -> Color(0xFFFFB300) // Amber (Multiband)
        else -> Color(0xFFE040FB) // Magenta/Violet (Spectral)
    }

    Surface(
        onClick = onToggleExpand,
        shape = RoundedCornerShape(20.dp),
        color = when {
            isExpanded -> modeColor.copy(alpha = 0.25f)
            isActive -> modeColor.copy(alpha = 0.15f)
            else -> Color(0xFF222222)
        },
        border = BorderStroke(
            1.dp,
            when {
                isExpanded -> modeColor
                isActive -> modeColor.copy(alpha = 0.7f)
                else -> Color.White.copy(alpha = 0.2f)
            }
        ),
        modifier = modifier.testTag("sidechain_button_$moduleId")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AltRoute,
                contentDescription = "Smart Sidechain",
                tint = if (isActive) modeColor else Color.LightGray,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (!isActive) "SC: OFF" else {
                    val modeLabel = when (config.mode) {
                        0 -> "DUCK"
                        1 -> "MB"
                        else -> "SPECTRAL"
                    }
                    if (currentGR > 0.5f) {
                        "SC TRK ${config.sourceTrack + 1} -${currentGR.roundToInt()}dB"
                    } else {
                        "SC TRK ${config.sourceTrack + 1} $modeLabel"
                    }
                },
                color = if (isActive) Color.White else Color.LightGray,
                fontSize = 11.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
            )
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = if (isActive) modeColor else Color.LightGray,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// SMART SIDECHAIN MATRIX INSPECTOR
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartSidechainInspector(
    moduleId: Int,
    moduleName: String,
    trackNames: List<String>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = remember(moduleId) { SidechainRegistry.getOrCreate(moduleId) }

    // Telemetry Polling (13 floats + live 64-bin FFT)
    val tele = remember { FloatArray(13) }
    val fftBins = remember { FloatArray(64) }
    var spectrumTick by remember { mutableIntStateOf(0) }
    var currentGR by remember { mutableFloatStateOf(0f) }
    var currentScLevel by remember { mutableFloatStateOf(0f) }
    var grLow by remember { mutableFloatStateOf(0f) }
    var grMid by remember { mutableFloatStateOf(0f) }
    var grHigh by remember { mutableFloatStateOf(0f) }
    val spectralBins = remember { mutableStateListOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f) }

    LaunchedEffect(moduleId, config.enabled, config.sourceTrack, AppState.isAudioPlaying) {
        if (!AppState.isAudioPlaying || !config.enabled || config.sourceTrack < 0) {
            currentGR = 0f
            currentScLevel = 0f
            grLow = 0f; grMid = 0f; grHigh = 0f
            for (i in 0 until 8) spectralBins[i] = 0f
            fftBins.fill(0f)
            spectrumTick++
            return@LaunchedEffect
        }
        while (AppState.isAudioPlaying && config.enabled && config.sourceTrack >= 0) {
            val ok = DspNative.getSidechainTelemetry(moduleId, tele)
            DspNative.getVisualizerData(fftBins, null, null)
            if (ok) {
                currentGR = tele[0]
                currentScLevel = tele[1]
                grLow = tele[2]
                grMid = tele[3]
                grHigh = tele[4]
                for (i in 0 until 8) {
                    spectralBins[i] = tele[5 + i]
                }
            } else {
                currentGR = 0f
                currentScLevel = 0f
            }
            spectrumTick++
            delay(40)
        }
        currentGR = 0f
        currentScLevel = 0f
        grLow = 0f; grMid = 0f; grHigh = 0f
        for (i in 0 until 8) spectralBins[i] = 0f
        fftBins.fill(0f)
        spectrumTick++
    }

    var showPresetMenu by remember { mutableStateOf(false) }

    val modeColor = when (config.mode) {
        0 -> Color(0xFF00E5FF) // Cyan
        1 -> Color(0xFFFFB300) // Amber
        else -> Color(0xFFE040FB) // Magenta
    }

    // Dynamic DPI scaling & compact padding calculation
    val dpiScale = LayoutManager.activePreset.uiDensityScale.coerceIn(0.45f, 1.40f)
    val isCompact = dpiScale < 0.95f
    val dynamicPadding = (if (isCompact) 8 * dpiScale else 14 * dpiScale).coerceAtLeast(4f).dp
    val dynamicSpacing = (if (isCompact) 6 * dpiScale else 10 * dpiScale).coerceAtLeast(2f).dp

    Card(
        shape = RoundedCornerShape((14 * dpiScale).coerceAtLeast(8f).dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF141418)),
        border = BorderStroke(1.dp, modeColor.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("sidechain_inspector_$moduleId")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(dynamicPadding),
            verticalArrangement = Arrangement.spacedBy(dynamicSpacing)
        ) {
            // HEADER BAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(modeColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AltRoute,
                            contentDescription = null,
                            tint = modeColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            "SMART SIDECHAIN MATRIX",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            moduleName.replace("\n", " "),
                            color = modeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // SC Listen (Audition) Toggle
                    FilterChip(
                        selected = config.listen,
                        onClick = {
                            config.listen = !config.listen
                            config.syncToNative()
                        },
                        label = { Text("LISTEN", fontSize = 9.sp, fontWeight = FontWeight.Bold) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Listen",
                                modifier = Modifier.size(11.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFF5722),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFF222226),
                            labelColor = Color.Gray
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            borderColor = if (config.listen) Color(0xFFFF5722) else Color(0xFF333333),
                            enabled = true,
                            selected = config.listen
                        ),
                        modifier = Modifier.height(28.dp)
                    )

                    // Presets Dropdown Button
                    Box {
                        IconButton(
                            onClick = { showPresetMenu = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Presets", tint = Color.LightGray, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(
                            expanded = showPresetMenu,
                            onDismissRequest = { showPresetMenu = false },
                            modifier = Modifier.background(Color(0xFF1E1E24))
                        ) {
                            Text(
                                "STUDIO SIDECHAIN PRESETS",
                                color = Color.Gray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            HorizontalDivider(color = Color(0xFF333333))
                            SidechainRegistry.PRESETS.forEach { preset ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(preset.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            val modeLabel = when (preset.mode) {
                                                0 -> "Volume Ducking"
                                                1 -> "Multiband"
                                                else -> "Spectral Unmask"
                                            }
                                            Text(modeLabel, color = Color.Gray, fontSize = 10.sp)
                                        }
                                    },
                                    onClick = {
                                        config.mode = preset.mode
                                        config.thresholdDb = preset.thresholdDb
                                        config.amount = preset.amount
                                        config.ratio = preset.ratio
                                        config.attackMs = preset.attackMs
                                        config.releaseMs = preset.releaseMs
                                        config.targetBand = preset.targetBand
                                        config.lowCrossover = preset.lowCross
                                        config.highCrossover = preset.highCross
                                        config.spectralSens = preset.spectralSens
                                        config.spectralSharpness = preset.spectralSharpness
                                        config.syncToNative()
                                        showPresetMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Power Toggle
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = {
                            config.enabled = it
                            config.syncToNative()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = modeColor,
                            uncheckedThumbColor = Color.Gray,
                            uncheckedTrackColor = Color(0xFF222226)
                        ),
                        modifier = Modifier.height(28.dp)
                    )

                    // Close Button
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.LightGray, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // SOURCE SELECTOR (Horizontal chip bar)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "SIDECHAIN SOURCE TRACK",
                    color = Color.LightGray,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // OFF Chip
                    FilterChip(
                        selected = config.sourceTrack == -1,
                        onClick = {
                            config.sourceTrack = -1
                            config.syncToNative()
                        },
                        label = { Text("NONE", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF333333),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFF1E1E22),
                            labelColor = Color.Gray
                        ),
                        modifier = Modifier.height(30.dp)
                    )

                    // Tracks Chips
                    val trackCount = maxOf(trackNames.size, 4)
                    for (i in 0 until trackCount) {
                        val trackLabel = trackNames.getOrNull(i) ?: "Track ${i + 1}"
                        val isSelected = config.sourceTrack == i
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                config.sourceTrack = i
                                config.enabled = true
                                config.syncToNative()
                            },
                            label = {
                                Text(
                                    "TRK ${i + 1}: ${trackLabel.replace("Track ${i + 1} - ", "").take(14)}",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = modeColor,
                                selectedLabelColor = Color.Black,
                                containerColor = Color(0xFF1E1E24),
                                labelColor = Color.White
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                borderColor = if (isSelected) modeColor else Color(0xFF333338),
                                enabled = true,
                                selected = isSelected
                            ),
                            modifier = Modifier.height(30.dp)
                        )
                    }
                }
            }

            // 3 ROUTING MODES SELECTOR
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "ROUTING MODE",
                    color = Color.LightGray,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModeCard(
                        title = "VOLUME DUCKING",
                        subtitle = "Dynamic Broadband",
                        icon = Icons.Default.TrendingDown,
                        isSelected = config.mode == 0,
                        accentColor = Color(0xFF00E5FF),
                        onClick = {
                            config.mode = 0
                            config.syncToNative()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ModeCard(
                        title = "MULTIBAND",
                        subtitle = "Crossover Trigger",
                        icon = Icons.Default.Tune,
                        isSelected = config.mode == 1,
                        accentColor = Color(0xFFFFB300),
                        onClick = {
                            config.mode = 1
                            config.syncToNative()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ModeCard(
                        title = "SPECTRAL UNMASK",
                        subtitle = "Zero-Latency Notch",
                        icon = Icons.Default.GraphicEq,
                        isSelected = config.mode == 2,
                        accentColor = Color(0xFFE040FB),
                        onClick = {
                            config.mode = 2
                            config.syncToNative()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // REAL-TIME VISUALIZER & DYNAMIC TELEMETRY DISPLAY
            RealtimeSidechainTelemetryView(
                mode = config.mode,
                gainReductionDb = currentGR,
                scLevel = currentScLevel,
                grLow = grLow,
                grMid = grMid,
                grHigh = grHigh,
                spectralBins = spectralBins,
                mainFftBins = fftBins,
                spectrumTick = spectrumTick,
                accentColor = modeColor
            )

            // DYNAMICS CONTROLS (Threshold, Amount, Ratio, Attack, Release)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Primary Knobs Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SidechainSliderField(
                        label = "THRESHOLD",
                        valueText = "${config.thresholdDb.roundToInt()} dB",
                        value = (config.thresholdDb + 60f) / 60f,
                        onValueChange = {
                            config.thresholdDb = (it * 60f) - 60f
                            config.syncToNative()
                        },
                        accentColor = modeColor,
                        modifier = Modifier.weight(1f)
                    )
                    SidechainSliderField(
                        label = "AMOUNT",
                        valueText = "${config.amount.roundToInt()}%",
                        value = config.amount / 100f,
                        onValueChange = {
                            config.amount = it * 100f
                            config.syncToNative()
                        },
                        accentColor = modeColor,
                        modifier = Modifier.weight(1f)
                    )
                    SidechainSliderField(
                        label = "RATIO",
                        valueText = String.format("%.1f:1", config.ratio),
                        value = (config.ratio - 1f) / 19f,
                        onValueChange = {
                            config.ratio = 1f + (it * 19f)
                            config.syncToNative()
                        },
                        accentColor = modeColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Attack & Release Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SidechainSliderField(
                        label = "ATTACK",
                        valueText = String.format("%.1f ms", config.attackMs),
                        value = (config.attackMs - 0.1f) / 199.9f,
                        onValueChange = {
                            config.attackMs = 0.1f + (it * 199.9f)
                            config.syncToNative()
                        },
                        accentColor = modeColor,
                        modifier = Modifier.weight(1f)
                    )
                    SidechainSliderField(
                        label = "RELEASE",
                        valueText = "${config.releaseMs.roundToInt()} ms",
                        value = (config.releaseMs - 10f) / 990f,
                        onValueChange = {
                            config.releaseMs = 10f + (it * 990f)
                            config.syncToNative()
                        },
                        accentColor = modeColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // MODE-SPECIFIC ADVANCED CONTROLS
            AnimatedVisibility(visible = config.mode == 1) {
                // MULTIBAND TRIGGERING PARAMETERS
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1C1C22))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "MULTIBAND TARGET & CROSSOVER (LR4 24dB/oct)",
                        color = Color(0xFFFFB300),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("LOW (SUB)", "MID (VOCAL)", "HIGH (AIR)", "AUTO (ALL)").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = config.targetBand == idx,
                                onClick = {
                                    config.targetBand = idx
                                    config.syncToNative()
                                },
                                label = { Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFFFB300),
                                    selectedLabelColor = Color.Black,
                                    containerColor = Color(0xFF26262E),
                                    labelColor = Color.White
                                ),
                                modifier = Modifier.weight(1f).height(28.dp)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SidechainSliderField(
                            label = "LOW X-OVER",
                            valueText = "${config.lowCrossover.roundToInt()} Hz",
                            value = (config.lowCrossover - 40f) / 960f,
                            onValueChange = {
                                config.lowCrossover = 40f + (it * 960f)
                                config.syncToNative()
                            },
                            accentColor = Color(0xFFFFB300),
                            modifier = Modifier.weight(1f)
                        )
                        SidechainSliderField(
                            label = "HIGH X-OVER",
                            valueText = String.format("%.1f kHz", config.highCrossover / 1000f),
                            value = (config.highCrossover - 1000f) / 11000f,
                            onValueChange = {
                                config.highCrossover = 1000f + (it * 11000f)
                                config.syncToNative()
                            },
                            accentColor = Color(0xFFFFB300),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = config.mode == 2) {
                // SPECTRAL UNMASKING PARAMETERS
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1C1C22))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "REAL-TIME SPECTRAL CARVING (Zero-Latency Dynamic Filterbank)",
                        color = Color(0xFFE040FB),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SidechainSliderField(
                            label = "SENSITIVITY",
                            valueText = String.format("%.2fx", config.spectralSens),
                            value = (config.spectralSens - 0.1f) / 2.9f,
                            onValueChange = {
                                config.spectralSens = 0.1f + (it * 2.9f)
                                config.syncToNative()
                            },
                            accentColor = Color(0xFFE040FB),
                            modifier = Modifier.weight(1f)
                        )
                        SidechainSliderField(
                            label = "SHARPNESS (Q)",
                            valueText = String.format("%.2fx", config.spectralSharpness),
                            value = (config.spectralSharpness - 0.5f) / 1.5f,
                            onValueChange = {
                                config.spectralSharpness = 0.5f + (it * 1.5f)
                                config.syncToNative()
                            },
                            accentColor = Color(0xFFE040FB),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// ROUTING MODE CARD
// ---------------------------------------------------------------------------

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) accentColor.copy(alpha = 0.15f) else Color(0xFF1C1C22),
        border = BorderStroke(
            1.dp,
            if (isSelected) accentColor else Color(0xFF2E2E36)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) accentColor else Color.Gray,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                color = if (isSelected) Color.White else Color.LightGray,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = if (isSelected) accentColor else Color.Gray,
                fontSize = 8.sp
            )
        }
    }
}

// ---------------------------------------------------------------------------
// REAL-TIME TELEMETRY VISUALIZER
// ---------------------------------------------------------------------------

private val SIDECHAIN_BAND_LABELS = listOf("45", "120", "320", "800", "2k", "5k", "11k", "18k")

@Composable
private fun RealtimeSidechainTelemetryView(
    mode: Int,
    gainReductionDb: Float,
    scLevel: Float,
    grLow: Float,
    grMid: Float,
    grHigh: Float,
    spectralBins: List<Float>,
    mainFftBins: FloatArray,
    spectrumTick: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0C0C10),
        border = BorderStroke(1.dp, Color(0xFF24242C)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Main GR readout & VU Key meter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "GAIN REDUCTION: ",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format("-%.1f dB", gainReductionDb),
                        color = if (gainReductionDb > 0.5f) accentColor else Color.LightGray,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "KEY INPUT: ",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    // Mini LED peak indicator
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (scLevel > 0.05f) accentColor else Color(0xFF333333)
                            )
                    )
                }
            }

            // Gain Reduction Bar (Horizontal meter)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF1E1E26))
            ) {
                val clampedFrac = (gainReductionDb / 24f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(clampedFrac)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accentColor.copy(alpha = 0.5f), accentColor)
                            )
                        )
                )
            }

            // Dual-Color Spectral FFT Visualization (COLOR_PRIMARY: Main vs COLOR_SIDECHAIN: Sidechain Key)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF07080D))
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "DUAL-COLOR FFT SPECTRUM",
                        color = Color.Gray,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF00E5FF)))
                            Spacer(Modifier.width(3.dp))
                            Text("MAIN DUCKED", color = Color(0xFF00E5FF), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Color(0xFFFF5252)))
                            Spacer(Modifier.width(3.dp))
                            Text("SIDECHAIN KEY", color = Color(0xFFFF5252), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Dual FFT Canvas: Live Main Audio (Cyan) overlaid with real Sidechain Band/Key envelope (Coral)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    @Suppress("UNUSED_VARIABLE")
                    val tick = spectrumTick
                    val w = size.width
                    val h = size.height
                    val binCount = 32
                    val barWidth = (w / binCount.toFloat()) - 1.5f
                    val duckFactor = (1.0f - (gainReductionDb / 30f)).coerceIn(0.15f, 1f)
                    val scColor = Color(0xFFFF5252).copy(alpha = 0.65f)
                    val mainColor = Color(0xFF00E5FF).copy(alpha = 0.85f)

                    for (i in 0 until binCount) {
                        val x = i * (w / binCount.toFloat())
                        val fftIdx0 = (i * 2).coerceAtMost(mainFftBins.size - 1)
                        val fftIdx1 = (i * 2 + 1).coerceAtMost(mainFftBins.size - 1)
                        val rawMain = maxOf(mainFftBins[fftIdx0], mainFftBins[fftIdx1]).coerceIn(0f, 1f)

                        val bandIdx = (i / 4).coerceIn(0, spectralBins.lastIndex)
                        val bandGr = if (mode == 2) spectralBins[bandIdx] else gainReductionDb
                        val scActivity = (scLevel * 0.6f + (bandGr / 24f) * 0.4f).coerceIn(0f, 1f)

                        val scBarHeight = scActivity * h
                        val mainBarHeight = (rawMain * duckFactor).coerceIn(0f, 1f) * h

                        if (scBarHeight > 0.5f) {
                            drawRect(
                                color = scColor,
                                topLeft = Offset(x, h - scBarHeight),
                                size = Size(barWidth, scBarHeight)
                            )
                        }

                        if (mainBarHeight > 0.5f) {
                            drawRect(
                                color = mainColor,
                                topLeft = Offset(x + 1f, h - mainBarHeight),
                                size = Size(barWidth.coerceAtLeast(1f), mainBarHeight)
                            )
                        }
                    }
                }
            }

            // Mode-specific graphic telemetry
            when (mode) {
                1 -> {
                    // 3-Band GR Meter (Low, Mid, High)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BandGrBar(label = "LOW", grDb = grLow, accentColor = accentColor, modifier = Modifier.weight(1f))
                        BandGrBar(label = "MID", grDb = grMid, accentColor = accentColor, modifier = Modifier.weight(1f))
                        BandGrBar(label = "HIGH", grDb = grHigh, accentColor = accentColor, modifier = Modifier.weight(1f))
                    }
                }
                2 -> {
                    // 8-Band Live Spectral Carving Graph
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            spectralBins.forEach { grVal ->
                                val frac = (grVal / 24f).coerceIn(0.05f, 1f)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(frac)
                                        .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                        .background(accentColor)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SIDECHAIN_BAND_LABELS.forEach { label ->
                                Text(
                                    text = label,
                                    color = Color.DarkGray,
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BandGrBar(
    label: String,
    grDb: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color.Gray, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text(String.format("-%.1f", grDb), color = Color.White, fontSize = 8.sp)
        }
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF22222A))
        ) {
            val frac = (grDb / 24f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(frac)
                    .background(accentColor)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// SIDECHAIN SLIDER FIELD
// ---------------------------------------------------------------------------

@Composable
private fun SidechainSliderField(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            Text(valueText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color(0xFF282830)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        )
    }
}

data class SidechainPluginInfo(val id: Int, val name: String)

// ---------------------------------------------------------------------------
// GLOBAL SMART SIDECHAIN MATRIX DIALOG (Project-wide overview)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartSidechainMatrixDialog(
    allPlugins: List<SidechainPluginInfo>,
    trackNames: List<String>,
    onDismiss: () -> Unit
) {
    val dpiScale = LayoutManager.activePreset.uiDensityScale.coerceIn(0.45f, 1.40f)
    val isCompact = dpiScale < 0.95f
    val dynamicPadding = (if (isCompact) 8 * dpiScale else 14 * dpiScale).coerceAtLeast(4f).dp
    val dynamicSpacing = (if (isCompact) 4 * dpiScale else 8 * dpiScale).coerceAtLeast(2f).dp

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .padding((12 * dpiScale).coerceAtLeast(4f).dp)
            .clip(RoundedCornerShape((16 * dpiScale).coerceAtLeast(10f).dp))
            .background(Color(0xFF101014))
            .border(1.dp, Color(0xFF2C2C38), RoundedCornerShape((16 * dpiScale).coerceAtLeast(10f).dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dynamicPadding),
            verticalArrangement = Arrangement.spacedBy(dynamicSpacing)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AltRoute, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size((18 * dpiScale).coerceAtLeast(14f).dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text("SMART SIDECHAIN MATRIX", color = Color.White, fontSize = (14 * dpiScale).coerceAtLeast(11f).sp, fontWeight = FontWeight.Bold)
                        Text("Cross-module routing across tracks", color = Color.Gray, fontSize = (9.5f * dpiScale).coerceAtLeast(8f).sp)
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.LightGray)
                }
            }

            HorizontalDivider(color = Color(0xFF282832))

            // Scrollable list of modules and their assigned sidechain routes
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(dynamicSpacing)
            ) {
                allPlugins.forEach { plugin ->
                    val config = remember(plugin.id) { SidechainRegistry.getOrCreate(plugin.id) }
                    val isActive = config.enabled && config.sourceTrack >= 0
                    val modeColor = when (config.mode) {
                        0 -> Color(0xFF00E5FF)
                        1 -> Color(0xFFFFB300)
                        else -> Color(0xFFE040FB)
                    }

                    Surface(
                        shape = RoundedCornerShape((10 * dpiScale).coerceAtLeast(6f).dp),
                        color = if (isActive) Color(0xFF181822) else Color(0xFF141418),
                        border = BorderStroke(1.dp, if (isActive) modeColor.copy(alpha = 0.5f) else Color(0xFF24242E)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = (10 * dpiScale).coerceAtLeast(6f).dp, vertical = (6 * dpiScale).coerceAtLeast(3f).dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    plugin.name.replace("\n", " "),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    if (!isActive) "Sidechain: Disabled"
                                    else {
                                        val modeName = when (config.mode) {
                                            0 -> "Volume Ducking"
                                            1 -> "Multiband (${when(config.targetBand){0->"Low";1->"Mid";2->"High";else->"Auto"}})"
                                            else -> "Spectral Unmask"
                                        }
                                        "Trigger: Trk ${config.sourceTrack + 1} • $modeName"
                                    },
                                    color = if (isActive) modeColor else Color.Gray,
                                    fontSize = 10.sp
                                )
                            }

                            // Quick Track Selector Dropdown / Row
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Switch(
                                    checked = config.enabled,
                                    onCheckedChange = {
                                        config.enabled = it
                                        if (it && config.sourceTrack < 0) config.sourceTrack = 0
                                        config.syncToNative()
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = modeColor,
                                        uncheckedThumbColor = Color.Gray,
                                        uncheckedTrackColor = Color(0xFF222226)
                                    ),
                                    modifier = Modifier.height(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
