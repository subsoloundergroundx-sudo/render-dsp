package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * RenderProgressDialog:
 * Complete mastering export progress modal featuring:
 * - progress_bar: Windows7_style_green_marquee
 * - waveform_display: real_time_audio_waveform
 * - eta_estimator: time_remaining_countdown
 */
@Composable
fun RenderProgressDialog(
    exportProgress: Float,
    renderStepLabel: String,
    fileName: String,
    formatName: String,
    sampleRate: Int,
    bitDepth: Int,
    samplePeaks: List<Float>? = null,
    onCancel: () -> Unit = {}
) {
    Dialog(
        onDismissRequest = { /* Modal during active render */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0B0F17),
            border = BorderStroke(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color(0xFF22C55E).copy(alpha = 0.6f), Color(0xFF1E293B))
                )
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Header with file metadata
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF16A34A).copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF22C55E)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Renderizando Áudio Master",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = fileName,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    // Format badge
                    Surface(
                        color = Color(0xFF141E2D),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "$formatName • ${sampleRate / 1000}kHz",
                            color = Color(0xFF4ADE80),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // 2. Real-Time Audio Waveform Display (waveform_display)
                RealTimeAudioWaveform(
                    progress = exportProgress,
                    samplePeaks = samplePeaks,
                    height = 92.dp,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))

                // 3. Windows 7 Style Green Marquee Progress Bar (progress_bar)
                Windows7ProgressBar(
                    progress = exportProgress,
                    height = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                // 4. ETA Estimator Countdown (eta_estimator)
                EtaCountdownEstimator(
                    progress = exportProgress,
                    renderStepLabel = renderStepLabel.ifBlank { "Processando Render em Alta Precisão" },
                    audioDurationSeconds = 180f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
