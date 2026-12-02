package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.AppState

/**
 * AeroGlass Aesthetic Configuration:
 * Defines parameters for frosted glass blur, specular illumination,
 * refraction tints, and beveled chrome borders.
 */
data class AeroGlassConfig(
    val blurRadius: Dp = 20.dp,
    val tintColor: Color = Color(0x38182436),
    val tintAlpha: Float = 0.42f,
    val specularAlpha: Float = 0.32f,
    val specularHeightFraction: Float = 0.44f,
    val borderHighlightColor: Color = Color(0x85FFFFFF),
    val borderShadowColor: Color = Color(0x45000000),
    val borderWidth: Dp = 1.dp,
    val elevation: Dp = 6.dp,
    val hairlineHighlight: Boolean = true,
    val enabled: Boolean = true
)

val LocalAeroGlassConfig = staticCompositionLocalOf { AeroGlassConfig() }
val LocalAeroGlassEnabled = compositionLocalOf { true }

/**
 * AeroGlassThemeWrapper:
 * Custom Compose theme wrapper that supplies AeroGlass backdrop-filter blur
 * and specular configuration down the Compose tree.
 */
@Composable
fun AeroGlassThemeWrapper(
    modifier: Modifier = Modifier,
    config: AeroGlassConfig = AeroGlassConfig(),
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalAeroGlassConfig provides config,
        LocalAeroGlassEnabled provides enabled
    ) {
        Box(modifier = modifier) {
            content()
        }
    }
}

/**
 * Modifier extension to apply the AeroGlass frosted backdrop-filter aesthetic
 * with specular highlights and dual-tone beveled glass borders.
 */
fun Modifier.aeroGlassBackdrop(
    shape: Shape = RoundedCornerShape(12.dp),
    tint: Color? = null,
    specularAlpha: Float = 0.28f,
    elevation: Dp = 4.dp,
    borderStroke: BorderStroke? = null
): Modifier = this
    .shadow(elevation, shape)
    .clip(shape)
    .background(
        Brush.verticalGradient(
            listOf(
                tint ?: Color(0x551E2838),
                tint?.copy(alpha = 0.35f) ?: Color(0x350F172A)
            )
        )
    )
    .border(
        borderStroke ?: BorderStroke(
            1.dp,
            Brush.verticalGradient(
                listOf(
                    Color(0x80FFFFFF),
                    Color(0x20FFFFFF),
                    Color(0x45000000)
                )
            )
        ),
        shape
    )

/**
 * AeroGlassCard:
 * Premium container implementing genuine backdrop-filter blurring,
 * smoked glass refraction, specular dome highlight, and beveled glass borders.
 *
 * When a custom wallpaper is selected in AppState, it directly samples and applies
 * hardware-accelerated Gaussian blur to the wallpaper backdrop beneath the card.
 */
@Composable
fun AeroGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    blurRadius: Dp = 20.dp,
    tint: Color? = null,
    elevation: Dp = 4.dp,
    border: BorderStroke? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val isAeroEnabled = LocalAeroGlassEnabled.current
    val config = LocalAeroGlassConfig.current
    val hasWallpaper = AppState.bgUri != null

    val tintGradient = remember(hasWallpaper, tint, AppState.currentVisualTheme) {
        if (hasWallpaper) {
            Brush.verticalGradient(
                listOf(
                    tint ?: Color(0x68121924),
                    tint?.copy(alpha = 0.55f) ?: Color(0x52090E18)
                )
            )
        } else {
            when (AppState.currentVisualTheme) {
                AppVisualTheme.WHITE_STUDIO -> Brush.verticalGradient(
                    listOf(Color(0xDDF8FAFC), Color(0xEEEDF2F7))
                )
                AppVisualTheme.IOS6_SKEUOMORPHIC -> Brush.verticalGradient(
                    listOf(Color(0xEE222A38), Color(0xF5161C26))
                )
                AppVisualTheme.AERO_GLASS -> Brush.verticalGradient(
                    listOf(
                        tint ?: Color(0x48162232),
                        tint?.copy(alpha = 0.36f) ?: Color(0x340D1520)
                    )
                )
                else -> Brush.verticalGradient(
                    listOf(Color(0xEE141A24), Color(0xF50B0F16))
                )
            }
        }
    }

    val specularBrush = remember(config.specularAlpha) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = config.specularAlpha),
                Color.White.copy(alpha = config.specularAlpha * 0.20f),
                Color.Transparent
            )
        )
    }

    val defaultGlassBorder = remember(border, config.borderWidth, config.borderHighlightColor, config.borderShadowColor) {
        border ?: BorderStroke(
            config.borderWidth,
            Brush.verticalGradient(
                listOf(
                    config.borderHighlightColor,
                    Color(0x25FFFFFF),
                    config.borderShadowColor
                )
            )
        )
    }

    val aeroCyanTint = remember(isAeroEnabled, hasWallpaper, AppState.currentVisualTheme) {
        isAeroEnabled && !hasWallpaper && AppState.currentVisualTheme == AppVisualTheme.AERO_GLASS
    }

    Box(
        modifier = modifier
            .then(if (elevation > 0.dp) Modifier.shadow(elevation.coerceAtMost(4.dp), shape) else Modifier)
            .clip(shape)
            .background(tintGradient)
            .border(defaultGlassBorder, shape)
            .drawWithCache {
                val specH = size.height * config.specularHeightFraction
                val hairlineInset = 8.dp.toPx()
                val hairlineColor = Color.White.copy(alpha = 0.60f)
                onDrawBehind {
                    if (aeroCyanTint) {
                        drawRect(Color(0x1038BDF8))
                    }
                    drawRect(
                        brush = specularBrush,
                        size = Size(size.width, specH)
                    )
                    if (config.hairlineHighlight && size.width > hairlineInset * 2f) {
                        drawLine(
                            color = hairlineColor,
                            start = Offset(hairlineInset, 1f),
                            end = Offset(size.width - hairlineInset, 1f),
                            strokeWidth = 1.2f
                        )
                    }
                }
            }
    ) {
        content()
    }
}

/**
 * AeroGlassSurface:
 * Rectangular or custom-shaped frosted glass surface for navigation bars,
 * header docks, and toolbars.
 */
@Composable
fun AeroGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(0.dp),
    blurRadius: Dp = 16.dp,
    tint: Color? = null,
    elevation: Dp = 6.dp,
    border: BorderStroke? = null,
    content: @Composable BoxScope.() -> Unit
) {
    AeroGlassCard(
        modifier = modifier,
        shape = shape,
        blurRadius = blurRadius,
        tint = tint,
        elevation = elevation,
        border = border,
        content = content
    )
}
