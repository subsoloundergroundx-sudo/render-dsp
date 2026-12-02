package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.AppState
import com.example.ui.theme.AppVisualTheme
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * AudacityWaveformScaleMode:
 * Linear (-1.0 to +1.0) or dBFS (0 dB down to -60 dB)
 */
enum class AudacityWaveformScaleMode {
    LINEAR,
    DB
}

/**
 * AudacityWaveformCanvas:
 * Faithful, high-precision rendering of the iconic Audacity digital audio waveform.
 * Features:
 * 1. Dual-Layer Audio Representation:
 *    - Outer Dark Navy Envelope: True Peak Amplitude (Min / Max).
 *    - Inner Light Sky Blue Core: RMS Loudness / Energy Level.
 * 2. Left Amplitude Scale Ruler:
 *    - Linear (+1.0, +0.5, 0.0, -0.5, -1.0) or dB (0dB, -6dB, -12dB, -24dB, -∞dB).
 * 3. Zero-Crossing Center Axis (0.0 DC reference line).
 * 4. Audacity "Show Clipping" Feature:
 *    - Displays vertical crimson red indicator lines on clipped samples (|amplitude| >= 0.985f).
 * 5. Audacity Cursor & Triangle Playhead with sub-pixel scrub tracking.
 * 6. Responsive support for standard, White Studio, and 16-Bit Pixel Art theme modes.
 */
@Composable
fun AudacityWaveformCanvas(
    minPeaks: FloatArray,
    maxPeaks: FloatArray,
    rmsPeaks: FloatArray,
    progress: Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    scaleMode: AudacityWaveformScaleMode = AudacityWaveformScaleMode.LINEAR,
    showClipping: Boolean = true,
    showRuler: Boolean = true,
    customPeakColor: Color? = null,
    customRmsColor: Color? = null,
    isInteractive: Boolean = true
) {
    var isDragging by remember { mutableStateOf(false) }

    // Reusable Path to eliminate per-frame GC allocations
    val playheadPath = remember { Path() }

    // Color Palette based on Active Theme & Classic Audacity
    val isPixelArt = AppState.currentVisualTheme == AppVisualTheme.PIXEL_16BIT
    val isWhiteTheme = AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO

    // Audacity Classic Signatures
    val trackBgColor = when {
        isPixelArt -> Color(0xFF0D101C)
        isWhiteTheme -> Color(0xFFF1F5F9)
        else -> Color(0xFF161B26) // Audacity Dark Slate
    }

    val audacityPeakPlayed = customPeakColor ?: when {
        isPixelArt -> Color(0xFF00E5FF) // 16-bit Arcade Cyan
        isWhiteTheme -> Color(0xFF0284C7)
        else -> Color(0xFF2979FF) // Classic Audacity Navy Peak
    }

    val audacityPeakUnplayed = when {
        isPixelArt -> Color(0xFF1E2840)
        isWhiteTheme -> Color(0xFFCBD5E1)
        else -> Color(0xFF243247) // Dimmed slate navy
    }

    val audacityRmsPlayed = customRmsColor ?: when {
        isPixelArt -> Color(0xFF00FF66) // 16-bit Chiptune Emerald
        isWhiteTheme -> Color(0xFF38BDF8)
        else -> Color(0xFF82B1FF) // Classic Audacity Sky Blue RMS
    }

    val audacityRmsUnplayed = when {
        isPixelArt -> Color(0xFF162E2E)
        isWhiteTheme -> Color(0xFFE2E8F0)
        else -> Color(0xFF334661)
    }

    val zeroLineColor = when {
        isPixelArt -> Color(0xFF4A5578)
        isWhiteTheme -> Color(0xFF94A3B8)
        else -> Color(0xFF475569)
    }

    val gridLineColor = when {
        isPixelArt -> Color(0xFF1F2436)
        isWhiteTheme -> Color(0xFFE2E8F0)
        else -> Color(0xFF1F2839)
    }

    val clippingColor = Color(0xFFFF1744) // Audacity Show Clipping Red

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isInteractive) {
                    Modifier
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val w = size.width
                                val rulerW = if (showRuler) 28f else 0f
                                val waveW = max(1f, w - rulerW)
                                val ratio = ((offset.x - rulerW) / waveW).coerceIn(0f, 1f)
                                onSeek(ratio)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    isDragging = true
                                    val w = size.width
                                    val rulerW = if (showRuler) 28f else 0f
                                    val waveW = max(1f, w - rulerW)
                                    val ratio = ((offset.x - rulerW) / waveW).coerceIn(0f, 1f)
                                    onSeek(ratio)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val w = size.width
                                    val rulerW = if (showRuler) 28f else 0f
                                    val waveW = max(1f, w - rulerW)
                                    val ratio = ((change.position.x - rulerW) / waveW).coerceIn(0f, 1f)
                                    onSeek(ratio)
                                },
                                onDragEnd = { isDragging = false },
                                onDragCancel = { isDragging = false }
                            )
                        }
                } else Modifier
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val totalW = size.width
            val totalH = size.height

            if (totalW <= 0f || totalH <= 0f) return@Canvas

            val rulerW = if (showRuler) 28f else 0f
            val waveX = rulerW
            val waveW = totalW - rulerW
            val midY = totalH / 2f
            val halfH = totalH * 0.48f

            // 1. Audacity Slate Track Background
            drawRect(
                color = trackBgColor,
                topLeft = Offset(0f, 0f),
                size = size
            )

            // 2. Horizontal Reference Grid & Ruler Axis
            // Zero-Crossing Center Line
            drawLine(
                color = zeroLineColor,
                start = Offset(waveX, midY),
                end = Offset(totalW, midY),
                strokeWidth = if (isPixelArt) 2f else 1.2f
            )

            // +1.0 and -1.0 Ceiling/Floor Lines
            drawLine(
                color = gridLineColor,
                start = Offset(waveX, midY - halfH),
                end = Offset(totalW, midY - halfH),
                strokeWidth = 1f
            )
            drawLine(
                color = gridLineColor,
                start = Offset(waveX, midY + halfH),
                end = Offset(totalW, midY + halfH),
                strokeWidth = 1f
            )

            // +0.5 and -0.5 Mid-Guideline (Dashed / Subtle)
            val halfMidTop = midY - halfH * 0.5f
            val halfMidBottom = midY + halfH * 0.5f
            drawLine(
                color = gridLineColor.copy(alpha = 0.7f),
                start = Offset(waveX, halfMidTop),
                end = Offset(totalW, halfMidTop),
                strokeWidth = 0.8f
            )
            drawLine(
                color = gridLineColor.copy(alpha = 0.7f),
                start = Offset(waveX, halfMidBottom),
                end = Offset(totalW, halfMidBottom),
                strokeWidth = 0.8f
            )

            // 3. Draw Left Amplitude Scale (Audacity Vertical Ruler)
            if (showRuler) {
                // Divider border between ruler and audio
                drawLine(
                    color = zeroLineColor,
                    start = Offset(rulerW, 0f),
                    end = Offset(rulerW, totalH),
                    strokeWidth = 1f
                )

                // Ruler Tick Marks (5 major levels: +1.0, +0.5, 0.0, -0.5, -1.0)
                val tickLevels = listOf(
                    midY - halfH,
                    midY - halfH * 0.5f,
                    midY,
                    midY + halfH * 0.5f,
                    midY + halfH
                )

                tickLevels.forEachIndexed { idx, yPos ->
                    val isCenter = idx == 2
                    val tickLen = if (isCenter) 7f else 4f
                    drawLine(
                        color = if (isCenter) zeroLineColor else gridLineColor.copy(alpha = 0.9f),
                        start = Offset(rulerW - tickLen, yPos),
                        end = Offset(rulerW, yPos),
                        strokeWidth = if (isCenter) 1.5f else 1f
                    )
                }
            }

            // 4. Render Dual-Layer Audacity Waveform (Peak + RMS)
            val pointCount = maxPeaks.size
            if (pointCount > 0 && waveW > 0f) {
                val stepX = waveW / pointCount.toFloat()
                val playheadX = waveX + (progress.coerceIn(0f, 1f) * waveW)

                // A. Outer Layer: True Peak Amplitude (Navy Blue in Audacity)
                for (i in 0 until pointCount) {
                    val x = waveX + i * stepX
                    val maxVal = maxPeaks.getOrElse(i) { 0f }.coerceIn(0f, 1.2f)
                    val minVal = minPeaks.getOrElse(i) { 0f }.coerceIn(-1.2f, 0f)

                    val topY: Float
                    val botY: Float

                    if (scaleMode == AudacityWaveformScaleMode.LINEAR) {
                        topY = midY - (maxVal * halfH)
                        botY = midY - (minVal * halfH)
                    } else {
                        // dBFS Logarithmic Scaling: 20 * log10(val)
                        val maxDb = if (maxVal > 1e-4f) (20f * log10(maxVal)).coerceIn(-60f, 0f) else -60f
                        val minDb = if (abs(minVal) > 1e-4f) (20f * log10(abs(minVal))).coerceIn(-60f, 0f) else -60f
                        val normMax = (maxDb + 60f) / 60f
                        val normMin = (minDb + 60f) / 60f
                        topY = midY - (normMax * halfH)
                        botY = midY + (normMin * halfH)
                    }

                    val isPlayed = x <= playheadX
                    val peakCol = if (isPlayed) audacityPeakPlayed else audacityPeakUnplayed

                    // Draw vertical peak slice
                    val barWidth = if (isPixelArt) max(2f, stepX) else max(1.2f, stepX * 0.95f)
                    drawLine(
                        color = peakCol,
                        start = Offset(x, topY.coerceAtLeast(1f)),
                        end = Offset(x, botY.coerceAtMost(totalH - 1f)),
                        strokeWidth = barWidth
                    )

                    // B. Inner Layer: RMS Loudness Core (Light Cyan in Audacity)
                    val rmsVal = rmsPeaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    if (rmsVal > 0.005f) {
                        val rmsH = if (scaleMode == AudacityWaveformScaleMode.LINEAR) {
                            rmsVal * halfH * 0.72f
                        } else {
                            val rmsDb = if (rmsVal > 1e-4f) (20f * log10(rmsVal)).coerceIn(-60f, 0f) else -60f
                            ((rmsDb + 60f) / 60f) * halfH * 0.72f
                        }

                        val rmsCol = if (isPlayed) audacityRmsPlayed else audacityRmsUnplayed
                        drawLine(
                            color = rmsCol,
                            start = Offset(x, midY - rmsH),
                            end = Offset(x, midY + rmsH),
                            strokeWidth = barWidth
                        )
                    }

                    // C. Audacity "Show Clipping" Red Mark
                    if (showClipping && (maxVal >= 0.985f || minVal <= -0.985f)) {
                        drawLine(
                            color = clippingColor,
                            start = Offset(x, midY - halfH),
                            end = Offset(x, midY + halfH),
                            strokeWidth = if (isPixelArt) 2f else 1.2f
                        )
                    }
                }
            }

            // 5. Audacity Cursor & Triangle Playhead
            val cursorX = waveX + (progress.coerceIn(0f, 1f) * waveW)
            val playheadColor = if (isDragging) Color.White else if (isPixelArt) Color(0xFFFF007F) else Color(0xFFFF5252)

            // Vertical line
            drawLine(
                color = playheadColor,
                start = Offset(cursorX, 0f),
                end = Offset(cursorX, totalH),
                strokeWidth = if (isDragging) 2.5f else 1.8f
            )

            // Audacity Downward Triangle Head
            playheadPath.reset()
            if (isPixelArt) {
                // Stepped 16-bit blocky cursor head
                playheadPath.moveTo(cursorX - 4f, 0f)
                playheadPath.lineTo(cursorX + 4f, 0f)
                playheadPath.lineTo(cursorX + 4f, 4f)
                playheadPath.lineTo(cursorX, 8f)
                playheadPath.lineTo(cursorX - 4f, 4f)
                playheadPath.close()
            } else {
                playheadPath.moveTo(cursorX - 5f, 0f)
                playheadPath.lineTo(cursorX + 5f, 0f)
                playheadPath.lineTo(cursorX, 7f)
                playheadPath.close()
            }
            drawPath(playheadPath, color = playheadColor)
        }
    }
}
