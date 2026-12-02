package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState

/**
 * 16-BIT PIXEL ART THEME SPECIFICATION
 * Authentic Chiptune & Arcade Console Aesthetic:
 * - 3D Stepped Bevel Pixel Borders (Highlight top/left, Shadow bottom/right).
 * - Vibrant 16-bit Arcade Palette (Neon Chiptune Cyan, Hot Magenta, Coin Gold, Crimson).
 * - Sharp geometric zero-radius / cut-corner shapes (No modern smooth pills).
 * - Blocky monospace typography with bracketed headers [TRACK 01], [16-BIT].
 * - Discrete segmented LED pixel meters.
 * - Subtle CRT scanline & dithering overlay.
 */

// 16-Bit Arcade Palette
val Pixel16Night = Color(0xFF090B12)
val Pixel16Surface = Color(0xFF141828)
val Pixel16SurfaceElevated = Color(0xFF1A1F33)
val Pixel16BevelHighlight = Color(0xFF4C587D)
val Pixel16BevelShadow = Color(0xFF05070B)
val Pixel16Cyan = Color(0xFF00F0FF)
val Pixel16Green = Color(0xFF00FF66)
val Pixel16Magenta = Color(0xFFFF007F)
val Pixel16Gold = Color(0xFFFFD600)
val Pixel16Crimson = Color(0xFFFF1744)
val Pixel16Text = Color(0xFFE2E8F0)
val Pixel16TextDim = Color(0xFF8895A8)

val Pixel16BitColorScheme = darkColorScheme(
    primary = Pixel16Cyan,
    secondary = Pixel16Magenta,
    tertiary = Pixel16Gold,
    background = Pixel16Night,
    surface = Pixel16Surface,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onTertiary = Color.Black,
    onBackground = Pixel16Cyan,
    onSurface = Pixel16Text
)

/**
 * Check if the active visual theme is 16-Bit Pixel Art
 */
fun isPixel16Bit(): Boolean = AppState.currentVisualTheme == AppVisualTheme.PIXEL_16BIT

/**
 * Draws a classic 16-bit 3D beveled pixel border:
 * - Top & Left edges: Light highlight color.
 * - Bottom & Right edges: Dark shadow color.
 */
fun Modifier.pixelBevelBorder(
    highlightColor: Color = Pixel16BevelHighlight,
    shadowColor: Color = Pixel16BevelShadow,
    borderWidth: Dp = 2.dp
): Modifier = this.drawBehind {
    val strokePx = borderWidth.toPx()
    val w = size.width
    val h = size.height

    // Top Highlight Line
    drawRect(
        color = highlightColor,
        topLeft = Offset(0f, 0f),
        size = Size(w, strokePx)
    )
    // Left Highlight Line
    drawRect(
        color = highlightColor,
        topLeft = Offset(0f, 0f),
        size = Size(strokePx, h)
    )
    // Bottom Shadow Line
    drawRect(
        color = shadowColor,
        topLeft = Offset(0f, h - strokePx),
        size = Size(w, strokePx)
    )
    // Right Shadow Line
    drawRect(
        color = shadowColor,
        topLeft = Offset(w - strokePx, 0f),
        size = Size(strokePx, h)
    )
}

/**
 * 16-Bit Pixel Box Container
 */
@Composable
fun PixelBox(
    modifier: Modifier = Modifier,
    backgroundColor: Color = Pixel16Surface,
    highlightColor: Color = Pixel16BevelHighlight,
    shadowColor: Color = Pixel16BevelShadow,
    borderWidth: Dp = 2.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .background(backgroundColor)
            .pixelBevelBorder(highlightColor, shadowColor, borderWidth),
        content = content
    )
}

/**
 * 16-Bit Pixel Arcade Button
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    activeColor: Color = Pixel16Cyan,
    inactiveBg: Color = Pixel16SurfaceElevated,
    textColor: Color = if (isActive) Color.Black else Pixel16Text
) {
    val bg = if (isActive) activeColor else inactiveBg
    val hl = if (isActive) Color.White.copy(alpha = 0.6f) else Pixel16BevelHighlight
    val sh = if (isActive) Color.Black.copy(alpha = 0.5f) else Pixel16BevelShadow

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(bg)
            .pixelBevelBorder(hl, sh, 2.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = "[ $text ]",
            color = textColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp
        )
    }
}

/**
 * 16-Bit CRT Scanline and Pixel Grid Atmosphere
 */
@Composable
fun PixelCrtScanlineOverlay(
    modifier: Modifier = Modifier,
    scanlineAlpha: Float = 0.05f
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val h = size.height
        val w = size.width
        val lineSpacing = 3.dp.toPx()
        var y = 0f
        while (y < h) {
            drawLine(
                color = Color.Black.copy(alpha = scanlineAlpha),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f
            )
            y += lineSpacing
        }
    }
}

/**
 * 16-Bit Segmented Pixel Peak / VU Meter
 */
@Composable
fun PixelSegmentedMeter(
    level: Float, // 0.0f to 1.0f
    modifier: Modifier = Modifier,
    numSegments: Int = 12
) {
    val normLevel = level.coerceIn(0f, 1f)
    val activeCount = (normLevel * numSegments).toInt()

    Row(
        modifier = modifier
            .background(Pixel16BevelShadow)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until numSegments) {
            val isActive = i < activeCount
            val segColor = when {
                i >= numSegments - 2 -> Pixel16Crimson
                i >= numSegments - 4 -> Pixel16Gold
                else -> Pixel16Green
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (isActive) segColor else segColor.copy(alpha = 0.12f))
            )
        }
    }
}
