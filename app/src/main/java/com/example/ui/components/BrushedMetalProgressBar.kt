package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import kotlin.math.abs

/**
 * Charcoal Brushed Metal Music Progress Bar with:
 * - Realistic dark charcoal brushed metal plate with horizontal micro-grain & vertical anisotropic reflections
 * - Outwardly overlapping polished chrome/metallic raised beveled rails on top and bottom
 * - Smooth horizontal fade-out / vignette on left and right edges
 * - Recessed glowing progress groove with high-precision drag & tap seeking
 * - Polished hardware thumb with metallic radial sheen
 */
@Composable
fun CharcoalBrushedMetalProgressBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    activeColor: Color = AppState.invertedAccentColor,
    thumbColor: Color = Color(0xFFE2E8F0),
    trackGrooveColor: Color = Color(0xFF090A0C),
    showTimeLabels: Boolean = false,
    currentDurationSeconds: Int = 0,
    totalDurationSeconds: Int = 0,
    onSeekStarted: (() -> Unit)? = null,
    onSeekFinished: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    var lastHapticProgress by remember { mutableFloatStateOf(progress) }

    val currentProgress = if (isDragging) dragProgress else progress.coerceIn(0f, 1f)
    
    // Smooth thumb animation when not dragging
    val animatedProgress by animateFloatAsState(
        targetValue = currentProgress,
        animationSpec = if (isDragging) tween(0) else tween(100),
        label = "animatedProgress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val railPadding = 28f // Left & right horizontal margin inside the rail
                    val availableWidth = (size.width - railPadding * 2).coerceAtLeast(1f)
                    val newProgress = ((offset.x - railPadding) / availableWidth).coerceIn(0f, 1f)
                    onSeek(newProgress)
                    TactileHaptics.performTick(context, haptic)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        onSeekStarted?.invoke()
                        val railPadding = 28f
                        val availableWidth = (size.width - railPadding * 2).coerceAtLeast(1f)
                        dragProgress = ((offset.x - railPadding) / availableWidth).coerceIn(0f, 1f)
                        onSeek(dragProgress)
                        TactileHaptics.performDetent(context, haptic)
                    },
                    onDragEnd = {
                        isDragging = false
                        onSeek(dragProgress)
                        onSeekFinished?.invoke()
                        TactileHaptics.performDetent(context, haptic)
                    },
                    onDragCancel = {
                        isDragging = false
                        onSeekFinished?.invoke()
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val railPadding = 28f
                        val availableWidth = (size.width - railPadding * 2).coerceAtLeast(1f)
                        val newProgress = ((change.position.x - railPadding) / availableWidth).coerceIn(0f, 1f)
                        dragProgress = newProgress
                        onSeek(newProgress)

                        // Haptic feedback tick every 5%
                        if (abs(newProgress - lastHapticProgress) >= 0.05f) {
                            TactileHaptics.performTick(context, haptic)
                            lastHapticProgress = newProgress
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val railOverhang = 3.5f // Height of the top and bottom metallic rails
            val railInsetX = 4f
            val activeProgressVal = animatedProgress.coerceIn(0f, 1f)
            val seekPaddingX = 28f
            val seekTrackWidth = (w - seekPaddingX * 2).coerceAtLeast(1f)
            val trackCenterY = h / 2f
            val trackHeight = 7.5f

            // ==========================================
            // 1. CHARCOAL BRUSHED METAL BACKGROUND
            // ==========================================
            // Base dark charcoal fill with horizontal brushed undertone
            val charcoalBaseBrush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF1E2126), // Top subtle specular
                    Color(0xFF121417), // Upper dark charcoal
                    Color(0xFF191C20), // Center mid-charcoal
                    Color(0xFF0F1113), // Lower dark charcoal
                    Color(0xFF1C1E23)  // Bottom ambient reflection
                ),
                startY = 0f,
                endY = h
            )
            drawRect(brush = charcoalBaseBrush, size = size)

            // Horizontal fine micro-brushed texture lines
            val grainCount = 32
            for (i in 0 until grainCount) {
                val yPos = (h / grainCount) * i + (i % 3) * 0.8f
                val grainAlpha = if (i % 2 == 0) 0.07f else 0.035f
                val grainColor = if (i % 3 == 0) Color(0xFF94A3B8) else Color(0xFF000000)
                drawLine(
                    color = grainColor.copy(alpha = grainAlpha),
                    start = Offset(0f, yPos),
                    end = Offset(w, yPos),
                    strokeWidth = 1f
                )
            }

            // Dual Anisotropic Metallic Specular Light Columns (matching uploaded reference)
            // Column 1: Left-center wide brushed reflection (~28% of width)
            val spec1CenterX = w * 0.28f
            val spec1Width = w * 0.22f
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFCBD5E1).copy(alpha = 0.05f),
                        Color(0xFFFFFFFF).copy(alpha = 0.14f),
                        Color(0xFFE2E8F0).copy(alpha = 0.18f),
                        Color(0xFFFFFFFF).copy(alpha = 0.12f),
                        Color(0xFF94A3B8).copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    startX = spec1CenterX - spec1Width,
                    endX = spec1CenterX + spec1Width
                ),
                size = size
            )

            // Column 2: Right-side crisp metallic reflection (~86% of width)
            val spec2CenterX = w * 0.86f
            val spec2Width = w * 0.18f
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF94A3B8).copy(alpha = 0.04f),
                        Color(0xFFFFFFFF).copy(alpha = 0.15f),
                        Color(0xFFF1F5F9).copy(alpha = 0.20f),
                        Color(0xFFFFFFFF).copy(alpha = 0.14f),
                        Color(0xFFCBD5E1).copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    startX = spec2CenterX - spec2Width,
                    endX = spec2CenterX + spec2Width
                ),
                size = size
            )

            // Subtle vertical center sheen
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF).copy(alpha = 0.08f),
                        Color.Transparent,
                        Color(0xFF000000).copy(alpha = 0.35f)
                    ),
                    startY = 0f,
                    endY = h
                ),
                size = size
            )

            // ==========================================
            // 2. RECESSED TRACK GROOVE & PROGRESS BAR
            // ==========================================
            val trackTop = trackCenterY - trackHeight / 2f
            val trackCorner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            // Outer bevel shadow around recessed groove (inset look)
            drawRoundRect(
                color = Color(0xFF000000).copy(alpha = 0.75f),
                topLeft = Offset(seekPaddingX - 1f, trackTop - 1f),
                size = Size(seekTrackWidth + 2f, trackHeight + 2f),
                cornerRadius = CornerRadius((trackHeight + 2f) / 2f, (trackHeight + 2f) / 2f)
            )

            // Recessed groove background (deep metallic charcoal slot)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF07080A),
                        Color(0xFF0E1014),
                        Color(0xFF14171C)
                    ),
                    startY = trackTop,
                    endY = trackTop + trackHeight
                ),
                topLeft = Offset(seekPaddingX, trackTop),
                size = Size(seekTrackWidth, trackHeight),
                cornerRadius = trackCorner
            )

            // Inactive track hairline highlight on bottom edge for 3D depth
            drawLine(
                color = Color(0xFFFFFFFF).copy(alpha = 0.18f),
                start = Offset(seekPaddingX + 4f, trackTop + trackHeight),
                end = Offset(seekPaddingX + seekTrackWidth - 4f, trackTop + trackHeight),
                strokeWidth = 0.75f
            )

            // Active Progress Fill
            val activeWidth = (seekTrackWidth * activeProgressVal).coerceIn(0f, seekTrackWidth)
            if (activeWidth > 2f) {
                // Active Luminous Track Fill
                val activeTrackBrush = Brush.horizontalGradient(
                    colors = listOf(
                        activeColor.copy(alpha = 0.75f),
                        activeColor.copy(alpha = 0.95f),
                        Color(0xFFFFFFFF).copy(alpha = 0.95f)
                    ),
                    startX = seekPaddingX,
                    endX = seekPaddingX + activeWidth
                )

                drawRoundRect(
                    brush = activeTrackBrush,
                    topLeft = Offset(seekPaddingX, trackTop),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = trackCorner
                )

                // Active Track Top Gloss / Specular highlight line
                drawLine(
                    color = Color.White.copy(alpha = 0.6f),
                    start = Offset(seekPaddingX + 2f, trackTop + 1.2f),
                    end = Offset(seekPaddingX + activeWidth - 1f, trackTop + 1.2f),
                    strokeWidth = 1.2f,
                    cap = StrokeCap.Round
                )
            }

            // ==========================================
            // 3. POLISHED HARDWARE THUMB (SCRUBBER HEAD)
            // ==========================================
            val thumbCenterX = seekPaddingX + activeWidth
            val thumbRadius = if (isDragging) 11.5f else 9.5f

            // Thumb Cast Shadow
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = thumbRadius + 2.5f,
                center = Offset(thumbCenterX, trackCenterY + 1.5f)
            )

            // Thumb Outer Polished Chrome Bevel Ring
            val chromeThumbRingBrush = Brush.sweepGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFF94A3B8),
                    Color(0xFF1E293B),
                    Color(0xFFFFFFFF),
                    Color(0xFF64748B),
                    Color(0xFF0F172A),
                    Color(0xFFFFFFFF)
                ),
                center = Offset(thumbCenterX, trackCenterY)
            )
            drawCircle(
                brush = chromeThumbRingBrush,
                radius = thumbRadius,
                center = Offset(thumbCenterX, trackCenterY)
            )

            // Thumb Inner Brushed Disc
            val innerThumbRadius = thumbRadius - 2.2f
            if (innerThumbRadius > 1f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF334155),
                            Color(0xFF1E293B),
                            Color(0xFF0F172A)
                        ),
                        center = Offset(thumbCenterX, trackCenterY),
                        radius = innerThumbRadius
                    ),
                    radius = innerThumbRadius,
                    center = Offset(thumbCenterX, trackCenterY)
                )

                // Thumb Center Glowing Jewel / LED Indicator
                val jewelRadius = if (isDragging) 3.5f else 2.6f
                drawCircle(
                    color = activeColor,
                    radius = jewelRadius,
                    center = Offset(thumbCenterX, trackCenterY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = jewelRadius * 0.5f,
                    center = Offset(thumbCenterX - 0.6f, trackCenterY - 0.6f)
                )
            }

            // ==========================================
            // 4. POLISHED METALLIC EMBOSSED OVERLAPPING RAILS (TOP & BOTTOM)
            // ==========================================
            // TOP EMBOSSED METALLIC RAIL (Extruding outwards with specular chrome gradient)
            val topRailBrush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFFFFF).copy(alpha = 0.95f), // Top crisp mirror highlight
                    Color(0xFFE2E8F0).copy(alpha = 0.90f), // Chrome body
                    Color(0xFF94A3B8).copy(alpha = 0.85f), // Satin bevel
                    Color(0xFF334155).copy(alpha = 0.95f), // Under bevel shadow
                    Color(0xFF0F172A).copy(alpha = 0.98f)  // Extrusion shadow casting downward
                ),
                startY = 0f,
                endY = railOverhang + 2f
            )
            // Top rail main extrusion
            drawRect(
                brush = topRailBrush,
                topLeft = Offset(railInsetX, 0f),
                size = Size(w - railInsetX * 2, railOverhang)
            )
            // Top rail outer drop shadow casting onto brushed panel
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.65f),
                        Color.Transparent
                    ),
                    startY = railOverhang,
                    endY = railOverhang + 3f
                ),
                topLeft = Offset(railInsetX, railOverhang),
                size = Size(w - railInsetX * 2, 3f)
            )

            // BOTTOM EMBOSSED METALLIC RAIL (Extruding outwards with specular chrome gradient)
            val bottomRailTopY = h - railOverhang
            val bottomRailBrush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0F172A).copy(alpha = 0.98f), // Extrusion shadow edge from panel
                    Color(0xFF475569).copy(alpha = 0.90f), // Dark chrome bevel
                    Color(0xFF94A3B8).copy(alpha = 0.85f), // Mid silver
                    Color(0xFFE2E8F0).copy(alpha = 0.90f), // Chrome body
                    Color(0xFFFFFFFF).copy(alpha = 0.95f)  // Bottom crisp mirror rim highlight
                ),
                startY = bottomRailTopY - 2f,
                endY = h
            )
            // Bottom rail shadow casting from panel onto rail
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.60f)
                    ),
                    startY = bottomRailTopY - 3f,
                    endY = bottomRailTopY
                ),
                topLeft = Offset(railInsetX, bottomRailTopY - 3f),
                size = Size(w - railInsetX * 2, 3f)
            )
            // Bottom rail main extrusion
            drawRect(
                brush = bottomRailBrush,
                topLeft = Offset(railInsetX, bottomRailTopY),
                size = Size(w - railInsetX * 2, railOverhang)
            )

            // ==========================================
            // 5. SMOOTH HORIZONTAL FADE ON LEFT & RIGHT EDGES
            // ==========================================
            val fadeWidth = 24f // Soft smooth fade distance on ends

            // Left edge fade-out gradient (to transparent/deep dark charcoal)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF08090A),
                        Color(0xFF08090A).copy(alpha = 0.85f),
                        Color(0xFF08090A).copy(alpha = 0.40f),
                        Color.Transparent
                    ),
                    startX = 0f,
                    endX = fadeWidth
                ),
                topLeft = Offset(0f, 0f),
                size = Size(fadeWidth, h)
            )

            // Right edge fade-out gradient (to transparent/deep dark charcoal)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF08090A).copy(alpha = 0.40f),
                        Color(0xFF08090A).copy(alpha = 0.85f),
                        Color(0xFF08090A)
                    ),
                    startX = w - fadeWidth,
                    endX = w
                ),
                topLeft = Offset(w - fadeWidth, 0f),
                size = Size(fadeWidth, h)
            )
        }

        // Optional Studio Time Labels Overlay
        if (showTimeLabels) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val currentSec = if (totalDurationSeconds > 0) (currentProgress * totalDurationSeconds).toInt() else currentDurationSeconds
                val currentMin = currentSec / 60
                val currentRemSec = currentSec % 60
                val totalMin = totalDurationSeconds / 60
                val totalRemSec = totalDurationSeconds % 60

                Text(
                    text = String.format("%02d:%02d", currentMin, currentRemSec),
                    color = Color(0xFF94A3B8),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = String.format("%02d:%02d", totalMin, totalRemSec),
                    color = Color(0xFF64748B),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
