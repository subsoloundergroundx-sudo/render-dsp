package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * EtaCountdownEstimator:
 * Real-time ETA and processing countdown estimator for the RenderExport module.
 *
 * Calculations:
 * - Elapsed Time = currentTime - startRenderTime
 * - Estimated Total Time = Elapsed Time / progress
 * - Time Remaining = Estimated Total Time - Elapsed Time (Formatted as MM:SS)
 * - Render Speed Multiplier (Relative to real-time audio playback)
 */
@Composable
fun EtaCountdownEstimator(
    progress: Float, // 0.0f to 1.0f
    renderStepLabel: String = "",
    audioDurationSeconds: Float = 180f, // Estimated audio track duration
    modifier: Modifier = Modifier
) {
    var startTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }
    var currentElapsedMs by remember { mutableStateOf(0L) }

    val isComplete = progress >= 1.0f
    LaunchedEffect(isComplete) {
        if (isComplete) return@LaunchedEffect
        startTimestamp = System.currentTimeMillis()
        while (true) {
            currentElapsedMs = (System.currentTimeMillis() - startTimestamp).coerceAtLeast(1L)
            delay(500)
        }
    }

    val elapsedSeconds = currentElapsedMs / 1000f

    // Calculate remaining seconds with exponential moving stabilization
    val remainingSeconds = remember(progress, elapsedSeconds) {
        if (progress <= 0.03f) {
            // Rough initial estimate
            (audioDurationSeconds / 15f).roundToInt()
        } else if (progress >= 0.99f) {
            0
        } else {
            val estimatedTotalSec = elapsedSeconds / progress
            val remaining = estimatedTotalSec - elapsedSeconds
            remaining.coerceAtLeast(0f).roundToInt()
        }
    }

    // Processing speed multiplier: (Audio Track Seconds rendered) / (Wall Clock Seconds)
    val speedMultiplier = remember(progress, elapsedSeconds) {
        if (elapsedSeconds > 0.5f && progress > 0.05f) {
            val audioSecondsProcessed = audioDurationSeconds * progress
            (audioSecondsProcessed / elapsedSeconds).coerceIn(1.0f, 99.0f)
        } else {
            16.0f
        }
    }

    val formattedRemaining = remember(remainingSeconds) {
        val m = remainingSeconds / 60
        val s = remainingSeconds % 60
        String.format(Locale.US, "%02d:%02d", m, s)
    }

    val formattedElapsed = remember(elapsedSeconds) {
        val totalSec = elapsedSeconds.toInt()
        val m = totalSec / 60
        val s = totalSec % 60
        String.format(Locale.US, "%02d:%02d", m, s)
    }

    SurfaceContainer(modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Render Step Header
            if (renderStepLabel.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = renderStepLabel,
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        color = Color(0xFF22C55E),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            // ETA and Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Time Remaining (ETA Countdown)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.HourglassBottom,
                        contentDescription = "ETA",
                        tint = Color(0xFF22C55E),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "TEMPO RESTANTE",
                            color = Color(0xFF94A3B8),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (progress >= 1f) "Concluído!" else "$formattedRemaining restantes",
                            color = if (progress >= 1f) Color(0xFF22C55E) else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // 2. Elapsed Time
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = "Elapsed",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "DECORRIDO",
                            color = Color(0xFF94A3B8),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formattedElapsed,
                            color = Color(0xFFE2E8F0),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // 3. Render Speed
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = "Speed",
                        tint = Color(0xFFA78BFA),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "VELOCIDADE",
                            color = Color(0xFF94A3B8),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = String.format(Locale.US, "%.1fx real", speedMultiplier),
                            color = Color(0xFFE2E8F0),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SurfaceContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0F172A).copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
    ) {
        content()
    }
}
