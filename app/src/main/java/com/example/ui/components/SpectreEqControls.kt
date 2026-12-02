package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspNative
import kotlinx.coroutines.delay
import kotlin.math.exp

private data class SpectreBandMeta(
    val label: String,
    val defaultFreqHz: Float,
    val freqLabel: String,
    val filterType: String,
    val color: Color
)

private val spectreBands = listOf(
    SpectreBandMeta("Low", 85f, "85 Hz", "L-Shelf", Color(0xFFFF2EC4)),
    SpectreBandMeta("L-Mid", 240f, "240 Hz", "Bell", Color(0xFFB5179E)),
    SpectreBandMeta("Mid", 1000f, "1.0 kHz", "Bell", Color(0xFF7209B7)),
    SpectreBandMeta("H-Mid", 3500f, "3.5 kHz", "Bell", Color(0xFF4361EE)),
    SpectreBandMeta("High", 9500f, "9.5 kHz", "H-Shelf", Color(0xFF00E5FF))
)

private data class SpectrePreset(
    val name: String,
    val gainsNorm: FloatArray // 0.5f = 0 dB
)

private val spectrePresets = listOf(
    SpectrePreset("Flat", floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)),
    SpectrePreset("Bass Boost", floatArrayOf(0.62f, 0.56f, 0.50f, 0.51f, 0.54f)),
    SpectrePreset("Vocal Air", floatArrayOf(0.47f, 0.48f, 0.53f, 0.59f, 0.64f)),
    SpectrePreset("Master Glue", floatArrayOf(0.55f, 0.51f, 0.49f, 0.53f, 0.57f)),
    SpectrePreset("Warm Analog", floatArrayOf(0.58f, 0.54f, 0.52f, 0.48f, 0.46f)),
    SpectrePreset("Scoop Punch", floatArrayOf(0.60f, 0.46f, 0.44f, 0.54f, 0.61f))
)

@Composable
fun SpectreEqControls(
    mode: Int,
    activeChannel: Int,
    gains: MutableList<FloatArray>,
    onModeChange: (Int) -> Unit,
    onChannelChange: (Int) -> Unit,
    onGainChange: (bandIndex: Int, newNormValue: Float) -> Unit
) {
    var selectedBand by remember { mutableIntStateOf(0) }
    var activePresetName by remember { mutableStateOf("Custom") }
    val fftBins = remember { FloatArray(64) }
    var fftTick by remember { mutableIntStateOf(0) }

    val fftPath = remember { Path() }
    val bandCurvePaths = remember { Array(5) { Path() } }
    val bandFillPaths = remember { Array(5) { Path() } }
    val bandYCache = remember { FloatArray(5) }
    val gridXFracs = remember { floatArrayOf(0.10f, 0.28f, 0.46f, 0.65f, 0.83f) }
    val bandXFracs = remember { floatArrayOf(0.12f, 0.30f, 0.50f, 0.70f, 0.88f) }

    // Poll real-time FFT spectrum only while audio is playing
    LaunchedEffect(AppState.isAudioPlaying) {
        if (!AppState.isAudioPlaying) {
            fftBins.fill(0f)
            fftTick++
            return@LaunchedEffect
        }
        while (true) {
            DspNative.getCoreSpectrum(fftBins)
            fftTick++
            delay(45)
        }
    }

    val currentGains = gains[activeChannel]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF070A18), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFF1E2646), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header: Spectre Branding + Stereo/M/S + L/R or Mid/Side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "S P E C T R E",
                color = Color(0xFF00E5FF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                maxLines = 1,
                softWrap = false
            )

            // Stereo vs M/S Mode
            Row(
                modifier = Modifier
                    .background(Color(0xFF0F152B), RoundedCornerShape(6.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf("Stereo" to 0, "M/S" to 1).forEach { (label, m) ->
                    val isSel = mode == m
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSel) Color(0xFF4361EE) else Color.Transparent)
                            .clickable { onModeChange(m) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (isSel) Color.White else Color(0xFF8B98B8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Left/Right or Mid/Side Channel Selector
            Row(
                modifier = Modifier
                    .background(Color(0xFF0F152B), RoundedCornerShape(6.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val ch0 = if (mode == 1) "Mid" else "L"
                val ch1 = if (mode == 1) "Side" else "R"
                listOf(ch0 to 0, ch1 to 1).forEach { (label, ch) ->
                    val isSel = activeChannel == ch
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSel) Color(0xFF00E5FF).copy(alpha = 0.2f) else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (isSel) Color(0xFF00E5FF) else Color.Transparent,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .clickable { onChannelChange(ch) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (isSel) Color(0xFF00E5FF) else Color(0xFF8B98B8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Interactive Touch EQ & FFT Spectrum Graph
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0B1026), Color(0xFF070914))
                    )
                )
                .border(1.dp, Color(0xFF202A52), RoundedCornerShape(10.dp))
                .pointerInput(activeChannel) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val normX = (offset.x / w).coerceIn(0f, 1f)
                        val bandIdx = (normX * 5f).toInt().coerceIn(0, 4)
                        selectedBand = bandIdx
                    }
                }
                .pointerInput(activeChannel) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val normX = (offset.x / w).coerceIn(0f, 1f)
                            selectedBand = (normX * 5f).toInt().coerceIn(0, 4)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val yNorm = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                            activePresetName = "Custom"
                            onGainChange(selectedBand, yNorm)
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_VARIABLE")
                val tick = fftTick
                val w = size.width
                val h = size.height
                val midY = h * 0.5f

                // Grid lines
                for (i in gridXFracs.indices) {
                    val gx = w * gridXFracs[i]
                    drawLine(
                        color = Color(0xFF1A2244),
                        start = Offset(gx, 0f),
                        end = Offset(gx, h),
                        strokeWidth = 1f
                    )
                }
                drawLine(
                    color = Color(0xFF283360),
                    start = Offset(0f, midY),
                    end = Offset(w, midY),
                    strokeWidth = 1.5f
                )

                // FFT Spectrum Background (zero per-frame Path allocation)
                if (AppState.isAudioPlaying && fftBins.isNotEmpty()) {
                    fftPath.reset()
                    fftPath.moveTo(0f, h)
                    val step = w / (fftBins.size - 1).coerceAtLeast(1)
                    for (i in fftBins.indices) {
                        val mag = fftBins[i].coerceIn(0f, 1f)
                        fftPath.lineTo(i * step, h - (mag * h * 0.85f))
                    }
                    fftPath.lineTo(w, h)
                    fftPath.close()
                    drawPath(
                        path = fftPath,
                        color = Color(0xFF00E5FF).copy(alpha = 0.09f)
                    )
                }

                for (idx in 0 until 5) {
                    bandYCache[idx] = h * (1f - currentGains[idx].coerceIn(0f, 1f))
                }

                // Draw each band's smooth EQ curve using reused Path instances
                val samples = 96
                for (b in 0 until 5) {
                    val curvePath = bandCurvePaths[b]
                    val fillPath = bandFillPaths[b]
                    curvePath.reset()
                    fillPath.reset()
                    val bColor = spectreBands[b].color
                    val gainOffset = (bandYCache[b] - midY)
                    val cx = w * bandXFracs[b]
                    val sigma = w * (if (b == 0 || b == 4) 0.18f else 0.11f)
                    val invTwoSigmaSq = 1f / (2f * sigma * sigma)

                    fillPath.moveTo(0f, midY)
                    for (s in 0..samples) {
                        val x = (s.toFloat() / samples) * w
                        val dx = x - cx
                        val weight = when (b) {
                            0 -> if (x < cx) 1f else exp(-(dx * dx) * invTwoSigmaSq)
                            4 -> if (x > cx) 1f else exp(-(dx * dx) * invTwoSigmaSq)
                            else -> exp(-(dx * dx) * invTwoSigmaSq)
                        }
                        val y = midY + gainOffset * weight
                        if (s == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    fillPath.lineTo(w, midY)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        color = bColor.copy(alpha = if (selectedBand == b) 0.34f else 0.18f)
                    )
                    drawPath(
                        path = curvePath,
                        color = bColor,
                        style = Stroke(width = if (selectedBand == b) 3.5f else 2f, cap = StrokeCap.Round)
                    )
                }

                // Draw interactive touch nodes
                for (b in 0 until 5) {
                    val isSel = selectedBand == b
                    val nodeColor = spectreBands[b].color
                    val cx = w * bandXFracs[b]
                    val cy = bandYCache[b]
                    drawCircle(
                        color = nodeColor.copy(alpha = 0.35f),
                        radius = if (isSel) 18f else 12f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = if (isSel) Color.White else nodeColor,
                        radius = if (isSel) 8f else 6f,
                        center = Offset(cx, cy)
                    )
                }
            }

            // Frequency axis labels
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("30", "100", "300", "1k", "3k", "10k").forEach { freq ->
                    Text(freq, color = Color(0xFF7B89B0), fontSize = 9.sp)
                }
            }
        }

        // 5-Band Readout Strip (Tap to select band)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            spectreBands.forEachIndexed { idx, meta ->
                val gainDb = (currentGains[idx] - 0.5f) * 48f
                val isSel = selectedBand == idx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSel) meta.color.copy(alpha = 0.18f) else Color(0xFF0E1328))
                        .border(
                            1.dp,
                            if (isSel) meta.color else Color(0xFF1D2442),
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { selectedBand = idx }
                        .padding(vertical = 5.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = meta.freqLabel,
                        color = meta.color,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format("%+.1f dB", gainDb),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = meta.filterType,
                        color = Color(0xFF7B89B0),
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // EQ Curve Presets Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PRESET:", color = Color(0xFF7B89B0), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            spectrePresets.forEach { preset ->
                val isSel = activePresetName == preset.name
                Surface(
                    onClick = {
                        activePresetName = preset.name
                        preset.gainsNorm.forEachIndexed { idx, v ->
                            onGainChange(idx, v)
                        }
                    },
                    shape = RoundedCornerShape(5.dp),
                    color = if (isSel) Color(0xFF00E5FF).copy(alpha = 0.2f) else Color(0xFF0F152B),
                    border = BorderStroke(1.dp, if (isSel) Color(0xFF00E5FF) else Color(0xFF222B4E))
                ) {
                    Text(
                        text = preset.name,
                        color = if (isSel) Color(0xFF00E5FF) else Color(0xFF8B98B8),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
