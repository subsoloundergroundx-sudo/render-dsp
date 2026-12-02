package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Windows7ProgressBar:
 * Authentic Windows 7 Aero Glass Green Marquee Progress Bar.
 *
 * Visual Characteristics:
 * - Aero Glass specular sheen with upper half cylindrical glass reflection
 * - Iconic emerald-to-lime green multi-stop gradient
 * - Classic Windows 7 vertical segment blocks (8px tile rhythm)
 * - Continuous animated green marquee shimmer traveling across the active fill
 * - Recessed beveled container with subtle inner shadow
 */
@Composable
fun Windows7ProgressBar(
    progress: Float, // 0.0f to 1.0f
    modifier: Modifier = Modifier,
    height: Dp = 22.dp,
    isIndeterminate: Boolean = false
) {
    val clampedProgress = progress.coerceIn(0f, 1f)

    // Smooth animation for progress changes
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = tween(durationMillis = 180, easing = LinearOutSlowInEasing),
        label = "win7_progress"
    )

    val isAnimating = isIndeterminate || (clampedProgress > 0f && clampedProgress < 1f)
    val marqueeOffset: Float
    val pulseGlow: Float
    if (isAnimating) {
        val infiniteTransition = rememberInfiniteTransition(label = "win7_marquee")
        marqueeOffset = infiniteTransition.animateFloat(
            initialValue = -0.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "win7_shimmer"
        ).value
        pulseGlow = infiniteTransition.animateFloat(
            initialValue = 0.5f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "win7_glow"
        ).value
    } else {
        marqueeOffset = -0.3f
        pulseGlow = 0f
    }

    val trackBgBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF0F1720), Color(0xFF182230), Color(0xFF202D3E))
        )
    }
    val trackBorderBrush = remember {
        Brush.verticalGradient(colors = listOf(Color(0xFF334155), Color(0xFF1E293B)))
    }
    val innerShadowBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.45f),
            0.3f to Color.Transparent,
            1.0f to Color.White.copy(alpha = 0.05f)
        )
    }
    val greenGradient = remember {
        Brush.verticalGradient(
            0.00f to Color(0xFF86EFAC),
            0.15f to Color(0xFF4ADE80),
            0.48f to Color(0xFF22C55E),
            0.50f to Color(0xFF16A34A),
            0.85f to Color(0xFF15803D),
            1.00f to Color(0xFF0F5A29)
        )
    }
    val glassHighlightBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.40f),
            0.8f to Color.White.copy(alpha = 0.15f),
            1.0f to Color.White.copy(alpha = 0.00f)
        )
    }
    val fillBorderBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.35f),
            1.0f to Color.Black.copy(alpha = 0.45f)
        )
    }

    Box(
        modifier = modifier
            .height(height)
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(brush = trackBgBrush)
            .border(width = 1.dp, brush = trackBorderBrush, shape = RoundedCornerShape(4.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height

            // 1. Recessed Inner Shadow in Track
            drawRect(brush = innerShadowBrush, size = size)

            val fillWidth = if (isIndeterminate) canvasWidth else canvasWidth * animatedProgress
            if (fillWidth > 1f) {
                val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                drawRoundRect(
                    brush = greenGradient,
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, canvasHeight),
                    cornerRadius = corner
                )

                // 3. Vertical Segment Dividers
                val segmentWidth = 10.dp.toPx()
                val dividerWidth = 1.5.dp.toPx()
                val pad = 1.dp.toPx()
                var segX = segmentWidth
                while (segX < fillWidth) {
                    drawLine(
                        color = Color(0xFF0A441E).copy(alpha = 0.5f),
                        start = Offset(segX, pad),
                        end = Offset(segX, canvasHeight - pad),
                        strokeWidth = dividerWidth
                    )
                    drawLine(
                        color = Color(0xFFA7F3D0).copy(alpha = 0.35f),
                        start = Offset(segX + dividerWidth, pad),
                        end = Offset(segX + dividerWidth, canvasHeight - pad),
                        strokeWidth = pad
                    )
                    segX += segmentWidth + dividerWidth
                }

                // 4. Active Marquee Gloss Shimmer Animation
                if (isAnimating) {
                    val shimmerWidth = 80.dp.toPx()
                    val shimmerCenter = fillWidth * marqueeOffset
                    val shimmerBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFBBF7D0).copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.75f),
                            Color(0xFFBBF7D0).copy(alpha = 0.45f),
                            Color.Transparent
                        ),
                        startX = shimmerCenter - shimmerWidth / 2,
                        endX = shimmerCenter + shimmerWidth / 2
                    )
                    drawRect(
                        brush = shimmerBrush,
                        topLeft = Offset.Zero,
                        size = Size(fillWidth, canvasHeight)
                    )
                }

                // 5. Upper Half Cylindrical Aero Glass Reflection
                drawRect(
                    brush = glassHighlightBrush,
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, canvasHeight * 0.48f)
                )

                // 6. Leading Edge Flare Glow (when actively rendering)
                if (isAnimating && !isIndeterminate && fillWidth < canvasWidth - 2.dp.toPx()) {
                    val flareX = fillWidth
                    val flareRadius = 12.dp.toPx()
                    drawCircle(
                        color = Color(0xFF4ADE80).copy(alpha = 0.32f * pulseGlow),
                        center = Offset(flareX, canvasHeight / 2),
                        radius = flareRadius
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.9f),
                        start = Offset(flareX, 1.dp.toPx()),
                        end = Offset(flareX, canvasHeight - 1.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                // 7. Beveled Border around the fill
                drawRoundRect(
                    brush = fillBorderBrush,
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, canvasHeight),
                    cornerRadius = corner,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}
