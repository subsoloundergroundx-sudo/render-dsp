package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

/**
 * MPEG-V Sensory Audio-Visual Spatial Spectrum Analyzer
 * Compliant with ISO/IEC 23005 sensory information & audio telemetry styling
 */
@Composable
fun MpegVSpectrumCanvas(
    scopeData: FloatArray,
    trigger: Int,
    modifier: Modifier = Modifier
) {
    var touchX by remember { mutableStateOf<Float?>(null) }
    var touchFreq by remember { mutableStateOf<Float?>(null) }
    var touchDb by remember { mutableStateOf<Float?>(null) }

    // 32 ISO standard frequency bands from 20Hz to 20kHz
    val numBands = 32
    val dftWindowSize = 512
    val smoothBands = remember { FloatArray(numBands) { 0.05f } }
    val peakBands = remember { FloatArray(numBands) { 0.05f } }
    val peakHoldTime = remember { IntArray(numBands) { 0 } }

    val isoFrequencies = remember {
        floatArrayOf(
            20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f,
            125f, 160f, 200f, 250f, 315f, 400f, 500f, 630f,
            800f, 1000f, 1250f, 1600f, 2000f, 2500f, 3150f, 4000f,
            5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 18000f, 20000f
        )
    }

    // Precomputed Hann window + DFT sin/cos basis + tilt weights (zero trig ops per frame)
    val hannTable = remember {
        FloatArray(dftWindowSize) { s ->
            (0.5 * (1.0 - cos(2.0 * PI * s / (dftWindowSize - 1)))).toFloat()
        }
    }
    val cosBasis = remember {
        FloatArray(numBands * dftWindowSize).apply {
            val sampleRate = 48000.0
            for (b in 0 until numBands) {
                val k = isoFrequencies[b] * dftWindowSize / sampleRate
                val omega = 2.0 * PI * k / dftWindowSize
                val rowOffset = b * dftWindowSize
                for (s in 0 until dftWindowSize) {
                    this[rowOffset + s] = cos(omega * s).toFloat()
                }
            }
        }
    }
    val sinBasis = remember {
        FloatArray(numBands * dftWindowSize).apply {
            val sampleRate = 48000.0
            for (b in 0 until numBands) {
                val k = isoFrequencies[b] * dftWindowSize / sampleRate
                val omega = 2.0 * PI * k / dftWindowSize
                val rowOffset = b * dftWindowSize
                for (s in 0 until dftWindowSize) {
                    this[rowOffset + s] = sin(omega * s).toFloat()
                }
            }
        }
    }
    val tiltWeights = remember {
        FloatArray(numBands) { b ->
            (1.0 + 1.8 * log10((isoFrequencies[b] / 100.0).coerceAtLeast(1.0))).toFloat()
        }
    }
    val windowedSamples = remember { FloatArray(dftWindowSize) }

    // Precomputed Canvas geometry & reusable objects
    val spectrumPath = remember { Path() }
    val areaPath = remember { Path() }
    val pointsX = remember { FloatArray(numBands) }
    val pointsY = remember { FloatArray(numBands) }
    val dbLevels = remember { floatArrayOf(0f, -6f, -12f, -18f, -24f, -36f, -48f) }
    val isoMarkerNormX = remember {
        floatArrayOf(50f, 100f, 250f, 1000f, 4000f, 10000f).map { freq ->
            (log10(freq / 20.0) / log10(1000.0)).toFloat().coerceIn(0f, 1f)
        }.toFloatArray()
    }
    val bandZoneColors = remember {
        Array(numBands) { b ->
            when {
                isoFrequencies[b] <= 80f -> Color(0xFFEF4444)
                isoFrequencies[b] <= 250f -> Color(0xFFF59E0B)
                isoFrequencies[b] <= 2000f -> Color(0xFF38BDF8)
                isoFrequencies[b] <= 8000f -> Color(0xFF22C55E)
                else -> Color(0xFF818CF8)
            }.copy(alpha = 0.35f)
        }
    }
    val cursorDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) }
    val mpegVBrushHolder = remember {
        object {
            var cachedHeight = -1f
            var brush: Brush? = null
            val colors = listOf(
                Color(0xFFEF4444).copy(alpha = 0.65f),
                Color(0xFF6366F1).copy(alpha = 0.50f),
                Color(0xFF38BDF8).copy(alpha = 0.42f),
                Color(0xFF22C55E).copy(alpha = 0.20f),
                Color(0xFF050D1A).copy(alpha = 0.05f)
            )
        }
    }

    // Telemetry computations
    var spectralCentroid by remember { mutableFloatStateOf(1000f) }
    var sensoryFlux by remember { mutableFloatStateOf(0.45f) }
    var bassImpactIndex by remember { mutableFloatStateOf(0.3f) }

    // Real-time calculation from scope buffer executed on background worker thread
    LaunchedEffect(trigger) {
        if (scopeData.isNotEmpty()) {
            withContext(Dispatchers.Default) {
                var weightedSum = 0f
                var energySum = 0f
                var bassEnergy = 0f
                var totalEnergy = 0f

                val n = minOf(scopeData.size, dftWindowSize)
                for (s in 0 until n) {
                    windowedSamples[s] = scopeData[s] * hannTable[s]
                }
                val normScale = 1.5f / (n * 0.25f)

                for (b in 0 until numBands) {
                    val centerFreq = isoFrequencies[b]
                    val rowOffset = b * dftWindowSize
                    var real = 0f
                    var imag = 0f

                    for (s in 0 until n) {
                        val sample = windowedSamples[s]
                        real += sample * cosBasis[rowOffset + s]
                        imag -= sample * sinBasis[rowOffset + s]
                    }

                    val mag = sqrt(real * real + imag * imag)
                    val targetVal = (mag * normScale * tiltWeights[b]).coerceIn(0.01f, 1.35f)

                    // Smooth attack and decay
                    val alpha = if (targetVal > smoothBands[b]) 0.45f else 0.15f
                    val smoothed = smoothBands[b] + alpha * (targetVal - smoothBands[b])
                    smoothBands[b] = smoothed

                    // Peak hold mechanics
                    if (smoothed >= peakBands[b]) {
                        peakBands[b] = smoothed
                        peakHoldTime[b] = 8
                    } else if (peakHoldTime[b] > 0) {
                        peakHoldTime[b]--
                    } else {
                        peakBands[b] = max(smoothed, peakBands[b] * 0.94f)
                    }

                    weightedSum += centerFreq * smoothed
                    energySum += smoothed
                    totalEnergy += smoothed * smoothed
                    if (centerFreq <= 160f) {
                        bassEnergy += smoothed
                    }
                }

                val calcCentroid = if (energySum > 0.001f) {
                    (weightedSum / energySum).coerceIn(20f, 20000f)
                } else 1000f
                val calcFlux = (totalEnergy / numBands.toFloat()).coerceIn(0f, 1f)
                val calcImpact = (bassEnergy / (energySum.coerceAtLeast(0.001f) * 0.35f)).coerceIn(0f, 1f)

                withContext(Dispatchers.Main) {
                    spectralCentroid = calcCentroid
                    sensoryFlux = calcFlux
                    bassImpactIndex = calcImpact
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0A0D14))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        touchX = offset.x
                        val frac = (offset.x / size.width).coerceIn(0f, 1f)
                        touchFreq = 20f * (1000.0.pow(frac.toDouble())).toFloat()
                        val bandIdx = (frac * (numBands - 1)).toInt().coerceIn(0, numBands - 1)
                        val lin = smoothBands[bandIdx]
                        touchDb = if (lin > 0.0001f) 20f * log10(lin) else -60f
                        tryAwaitRelease()
                        touchX = null
                        touchFreq = null
                        touchDb = null
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, _ ->
                        touchX = change.position.x
                        val frac = (change.position.x / size.width).coerceIn(0f, 1f)
                        touchFreq = 20f * (1000.0.pow(frac.toDouble())).toFloat()
                        val bandIdx = (frac * (numBands - 1)).toInt().coerceIn(0, numBands - 1)
                        val lin = smoothBands[bandIdx]
                        touchDb = if (lin > 0.0001f) 20f * log10(lin) else -60f
                    },
                    onDragEnd = {
                        touchX = null
                        touchFreq = null
                        touchDb = null
                    },
                    onDragCancel = {
                        touchX = null
                        touchFreq = null
                        touchDb = null
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE")
            val frameTrigger = trigger
            val w = size.width
            val h = size.height
            val bottomPadding = 18.dp.toPx()
            val effectiveHeight = (h - bottomPadding).coerceAtLeast(1f)

            // 1. Cybernetic MPEG-V Grid lines
            for (db in dbLevels) {
                val normY = (1f - (db + 60f) / 60f).coerceIn(0f, 1f)
                val y = normY * effectiveHeight
                drawLine(
                    color = Color(0xFF1E2838).copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
            }

            // ISO band markers & vertical guidelines
            for (frac in isoMarkerNormX) {
                val x = frac * w
                drawLine(
                    color = Color(0xFF192233).copy(alpha = 0.5f),
                    start = Offset(x, 0f),
                    end = Offset(x, effectiveHeight),
                    strokeWidth = 1f
                )
            }

            // 2. Multi-Zone MPEG-V Sensory Color Shading
            spectrumPath.reset()
            areaPath.reset()
            val bandWidth = w / numBands.toFloat()

            for (b in 0 until numBands) {
                pointsX[b] = b * bandWidth + (bandWidth * 0.5f)
                val normalizedHeight = (smoothBands[b] / 1.1f).coerceIn(0.02f, 1.0f)
                pointsY[b] = effectiveHeight * (1.0f - normalizedHeight)
            }

            spectrumPath.moveTo(0f, pointsY[0])
            areaPath.moveTo(0f, effectiveHeight)
            areaPath.lineTo(0f, pointsY[0])

            for (i in 0 until numBands - 1) {
                val p0x = pointsX[i]
                val p0y = pointsY[i]
                val midX = (p0x + pointsX[i + 1]) * 0.5f
                val midY = (p0y + pointsY[i + 1]) * 0.5f
                spectrumPath.quadraticTo(p0x, p0y, midX, midY)
                areaPath.quadraticTo(p0x, p0y, midX, midY)
            }

            val lastY = pointsY[numBands - 1]
            spectrumPath.lineTo(w, lastY)
            areaPath.lineTo(w, lastY)
            areaPath.lineTo(w, effectiveHeight)
            areaPath.close()

            if (mpegVBrushHolder.brush == null || abs(mpegVBrushHolder.cachedHeight - effectiveHeight) > 1f) {
                mpegVBrushHolder.cachedHeight = effectiveHeight
                mpegVBrushHolder.brush = Brush.verticalGradient(
                    colors = mpegVBrushHolder.colors,
                    startY = 0f,
                    endY = effectiveHeight
                )
            }

            // Fill translucent sensory area
            drawPath(areaPath, brush = mpegVBrushHolder.brush!!)

            // Neon Glow line
            drawPath(
                spectrumPath,
                color = Color(0xFF00F0FF).copy(alpha = 0.9f),
                style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // 3. Discrete ISO Spectrum Pillars & Peak Bars
            val colW = (bandWidth - 3f).coerceAtLeast(2f)
            for (b in 0 until numBands) {
                val x = b * bandWidth + 1.5f
                val normH = (smoothBands[b] / 1.1f).coerceIn(0.02f, 1.0f)
                val barH = effectiveHeight * normH
                val barY = effectiveHeight - barH

                drawRect(
                    color = bandZoneColors[b],
                    topLeft = Offset(x, barY),
                    size = Size(colW, barH)
                )

                val peakNormH = (peakBands[b] / 1.1f).coerceIn(0.02f, 1.0f)
                val peakY = (effectiveHeight * (1.0f - peakNormH)).coerceIn(2f, effectiveHeight - 4f)
                drawLine(
                    color = Color.White.copy(alpha = 0.9f),
                    start = Offset(x, peakY),
                    end = Offset(x + colW, peakY),
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
            }

            // 4. Interactive Touch Inspector Cursor
            touchX?.let { tx ->
                val safeX = tx.coerceIn(0f, w)
                drawLine(
                    color = Color(0xFFFFEA00),
                    start = Offset(safeX, 0f),
                    end = Offset(safeX, effectiveHeight),
                    strokeWidth = 1.5f,
                    pathEffect = cursorDashEffect
                )
                drawCircle(
                    color = Color(0xFFFFEA00),
                    radius = 4.dp.toPx(),
                    center = Offset(safeX, (effectiveHeight * (1f - ((touchDb ?: -60f) + 60f) / 60f)).coerceIn(0f, effectiveHeight))
                )
            }
        }

        // Header Sensory Telemetry HUD
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MpegVTag("MPEG-V TELEMETRY", Color(0xFF38BDF8))
                MpegVReadout("CENTROID", "${spectralCentroid.toInt()} Hz", Color.White)
                MpegVReadout("TACTILE BASS", "${(bassImpactIndex * 100).toInt()}%", Color(0xFFEF4444))
            }

            if (touchFreq != null && touchDb != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MpegVReadout("FREQ", "${touchFreq?.toInt()} Hz", Color(0xFFF59E0B))
                    MpegVReadout("LVL", "${String.format(java.util.Locale.US, "%.1f", touchDb)} dB", Color(0xFFF59E0B))
                }
            } else {
                MpegVReadout("SENSORY FLUX", "${(sensoryFlux * 100).toInt()}%", Color(0xFF22C55E))
            }
        }

        // Bottom ISO Zone Labels
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("20Hz", color = Color(0xFF6B7280), fontSize = 7.sp, fontFamily = FontFamily.Monospace)
            Text("SUB", color = Color(0xFFEF4444), fontSize = 7.sp, fontWeight = FontWeight.Bold)
            Text("250Hz", color = Color(0xFF6B7280), fontSize = 7.sp, fontFamily = FontFamily.Monospace)
            Text("MID", color = Color(0xFF38BDF8), fontSize = 7.sp, fontWeight = FontWeight.Bold)
            Text("4kHz", color = Color(0xFF6B7280), fontSize = 7.sp, fontFamily = FontFamily.Monospace)
            Text("AIR", color = Color(0xFF818CF8), fontSize = 7.sp, fontWeight = FontWeight.Bold)
            Text("20kHz", color = Color(0xFF6B7280), fontSize = 7.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun MpegVTag(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.15f),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, color.copy(alpha = 0.6f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun MpegVReadout(label: String, value: String, valueColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$label: ",
            color = Color(0xFF94A3B8),
            fontSize = 7.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}
