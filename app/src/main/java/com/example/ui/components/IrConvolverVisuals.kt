package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.IRImportResult
import java.util.Locale

@Composable
internal fun IrParamSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    sliderTag: String,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onReset)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(sliderTag)
        )
    }
}

@Composable
internal fun IrProfileVisualizerCard(
    waveMin: FloatArray,
    waveMax: FloatArray,
    tonalCurve: FloatArray,
    peakDb: Float,
    rmsDb: Float,
    centroidHz: Float,
    decayTailMs: Float,
    tubeEnabled: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val waveColor = colors.primary
    val eqColor = if (tubeEnabled) colors.tertiary else colors.secondary
    val gridColor = colors.outlineVariant.copy(alpha = 0.55f)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceContainerHighest,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ir_profile_visualizer")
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
                    text = stringResource(R.string.ir_profile_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "Pk %.1fdB • RMS %.1fdB",
                        peakDb,
                        rmsDb
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = colors.onSurfaceVariant
                )
            }

            // Top: IR Envelope Waveform | Bottom: 20Hz-20kHz Tonal Magnitude Response
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Impulse Envelope Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceContainerLowest)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                        val w = size.width
                        val h = size.height
                        val midY = h * 0.5f
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, midY),
                            end = Offset(w, midY),
                            strokeWidth = 1.dp.toPx()
                        )
                        val count = minOf(waveMin.size, waveMax.size)
                        if (count > 1) {
                            val step = w / (count - 1).toFloat()
                            for (i in 0 until count) {
                                val x = i * step
                                val yTop = midY - waveMax[i].coerceIn(0f, 1f) * (midY * 0.92f)
                                val yBot = midY - waveMin[i].coerceIn(-1f, 0f) * (midY * 0.92f)
                                drawLine(
                                    color = waveColor.copy(alpha = 0.85f),
                                    start = Offset(x, yTop),
                                    end = Offset(x, maxOf(yTop + 1f, yBot)),
                                    strokeWidth = (step * 0.72f).coerceAtLeast(1.5f),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }

                // Tonal Spectral Curve Canvas (-24 to +24 dB across 20Hz..Nyquist)
                Box(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceContainerLowest)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                        val w = size.width
                        val h = size.height
                        val midY = h * 0.5f
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, midY),
                            end = Offset(w, midY),
                            strokeWidth = 1.dp.toPx()
                        )
                        val count = tonalCurve.size
                        if (count > 1) {
                            val linePath = Path()
                            val fillPath = Path()
                            val step = w / (count - 1).toFloat()
                            for (i in 0 until count) {
                                val x = i * step
                                val norm = (tonalCurve[i].coerceIn(-24f, 24f) / 24f)
                                val y = midY - norm * (midY * 0.88f)
                                if (i == 0) {
                                    linePath.moveTo(x, y)
                                    fillPath.moveTo(x, midY)
                                    fillPath.lineTo(x, y)
                                } else {
                                    linePath.lineTo(x, y)
                                    fillPath.lineTo(x, y)
                                }
                            }
                            fillPath.lineTo(w, midY)
                            fillPath.close()

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        eqColor.copy(alpha = 0.28f),
                                        eqColor.copy(alpha = 0.04f)
                                    )
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = eqColor,
                                style = Stroke(
                                    width = 2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = String.format(Locale.US, "Centroide: %.0f Hz", centroidHz),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = String.format(Locale.US, "Cauda T30/Decay: %.1f ms", decayTailMs),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun RawIrsParamsDialog(
    pending: IRImportResult.NeedsRawParams,
    onDismiss: () -> Unit,
    onConfirm: (sampleRate: Int, isFloat32: Boolean, channels: Int) -> Unit
) {
    var sampleRateText by remember { mutableStateOf("48000") }
    var isFloat32 by remember { mutableStateOf(pending.suggestedFloat32) }
    var channels by remember { mutableIntStateOf(2) }
    val presetsSr = listOf(44100, 48000, 88200, 96000, 192000)
    val parsedSr = sampleRateText.toIntOrNull()?.coerceIn(8000, 384000)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.ir_raw_dialog_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.ir_raw_dialog_message),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "${pending.displayName} (${pending.fileBytes} bytes)",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetsSr.forEach { sr ->
                        FilterChip(
                            selected = sampleRateText == sr.toString(),
                            onClick = { sampleRateText = sr.toString() },
                            label = { Text("${sr / 1000.0}k") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = sampleRateText,
                    onValueChange = { input -> sampleRateText = input.filter { it.isDigit() } },
                    label = { Text("Taxa de Amostragem (Hz)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = parsedSr == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ir_raw_samplerate_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isFloat32,
                        onClick = { isFloat32 = true },
                        label = { Text("Float 32-bit") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = !isFloat32,
                        onClick = { isFloat32 = false },
                        label = { Text("Int 16-bit") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = channels == 1,
                        onClick = { channels = 1 },
                        label = { Text("Mono (1 ch)") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = channels == 2,
                        onClick = { channels = 2 },
                        label = { Text("Stereo (2 ch)") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsedSr != null,
                onClick = {
                    if (parsedSr != null) {
                        onConfirm(parsedSr, isFloat32, channels)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ir_raw_confirm_button")
            ) {
                Text(stringResource(R.string.ir_confirm_load))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.ir_cancel))
            }
        }
    )
}
