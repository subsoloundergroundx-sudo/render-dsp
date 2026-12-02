package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.DspNative
import kotlin.math.log10

/**
 * RealTimeAudioWaveform:
 * Live rendering audio waveform display for the RenderExport module.
 */
@Composable
fun RealTimeAudioWaveform(
    progress: Float, // 0.0f to 1.0f
    modifier: Modifier = Modifier,
    height: Dp = 90.dp,
    samplePeaks: List<Float>? = null
) {
    val peaks = remember(samplePeaks) {
        if (!samplePeaks.isNullOrEmpty() && samplePeaks.any { it > 0.001f }) {
            samplePeaks
        } else {
            val nativePeaks = try {
                DspNative.getTrackWaveform(0, 120).toList()
            } catch (_: Throwable) {
                emptyList()
            }
            if (nativePeaks.isNotEmpty() && nativePeaks.any { it > 0.001f }) {
                nativePeaks
            } else {
                emptyList()
            }
        }
    }

    val peakLabel = remember(peaks) {
        val maxPeak = peaks.maxOrNull() ?: 0f
        if (maxPeak > 0.0001f) {
            val dbfs = (20.0 * log10(maxPeak.toDouble())).coerceIn(-96.0, 6.0)
            "TRACK PEAK: ${String.format("%.1f", dbfs)} dBFS"
        } else {
            "TRACK PEAK: — dBFS"
        }
    }

    val isRendering = progress > 0f && progress < 1f
    val scanPulse = if (isRendering) {
        val infiniteTransition = rememberInfiniteTransition(label = "waveform_scan")
        infiniteTransition.animateFloat(
            initialValue = 0.6f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scan_pulse"
        ).value
    } else {
        1.0f
    }

    Box(
        modifier = modifier
            .height(height)
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF090D13))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val centerY = canvasHeight / 2f
            val maxAmp = (canvasHeight / 2f) * 0.88f

            // 1. Grid lines: Center line & -6 dB indicators
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(0f, centerY),
                end = Offset(canvasWidth, centerY),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = Color(0xFF141D2B),
                start = Offset(0f, centerY - maxAmp * 0.5f),
                end = Offset(canvasWidth, centerY - maxAmp * 0.5f),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = Color(0xFF141D2B),
                start = Offset(0f, centerY + maxAmp * 0.5f),
                end = Offset(canvasWidth, centerY + maxAmp * 0.5f),
                strokeWidth = 1.dp.toPx()
            )

            // 2. Renderhead X position
            val headX = (canvasWidth * progress).coerceIn(0f, canvasWidth)

            // 3. Draw real waveform bars when loaded
            val numBars = peaks.size
            if (numBars > 0) {
                val barSpacing = canvasWidth / numBars.toFloat()
                val barWidth = (barSpacing * 0.72f).coerceAtLeast(1.5f)
                val renderedUpper = Color(0xFF22C55E).copy(alpha = 0.95f)
                val pendingUpper = Color(0xFF334155).copy(alpha = 0.45f)
                val renderedLower = Color(0xFF10B981).copy(alpha = 0.85f)
                val pendingLower = Color(0xFF1E293B).copy(alpha = 0.45f)

                for (i in 0 until numBars) {
                    val x = i * barSpacing + barSpacing / 2f
                    val rawAmp = peaks[i].coerceIn(0.02f, 1.0f)
                    val barHeight = rawAmp * maxAmp
                    val isRendered = x <= headX

                    drawLine(
                        color = if (isRendered) renderedUpper else pendingUpper,
                        start = Offset(x, centerY),
                        end = Offset(x, centerY - barHeight),
                        strokeWidth = barWidth
                    )
                    drawLine(
                        color = if (isRendered) renderedLower else pendingLower,
                        start = Offset(x, centerY),
                        end = Offset(x, centerY + barHeight * 0.85f),
                        strokeWidth = barWidth
                    )
                }
            }

            // 4. Rendered area highlight & renderhead cursor
            if (headX > 1f) {
                drawRect(
                    color = Color(0xFF22C55E).copy(alpha = 0.14f),
                    topLeft = Offset.Zero,
                    size = Size(headX, canvasHeight)
                )

                drawLine(
                    color = Color.White.copy(alpha = 0.95f),
                    start = Offset(headX, 0f),
                    end = Offset(headX, canvasHeight),
                    strokeWidth = 2.dp.toPx()
                )

                if (isRendering) {
                    drawCircle(
                        color = Color(0xFF22C55E).copy(alpha = 0.25f * scanPulse),
                        center = Offset(headX, centerY),
                        radius = 12.dp.toPx()
                    )
                }
            }
        }

        // Overlay Telemetry: Real-time status badge
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(
                        if (progress >= 1f) Color(0xFF22C55E) else Color(0xFF38BDF8),
                        RoundedCornerShape(3.dp)
                    )
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = when {
                    progress >= 1f -> "RENDER CONCLUÍDO"
                    peaks.isEmpty() -> "SEM FORMA DE ONDA • ${(progress * 100).toInt()}%"
                    else -> "RENDER • ${(progress * 100).toInt()}%"
                },
                color = if (progress >= 1f) Color(0xFF22C55E) else Color(0xFF94A3B8),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "00:00",
                color = Color(0xFF64748B),
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = peakLabel,
                color = Color(0xFF64748B),
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
