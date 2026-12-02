package com.example.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.ui.theme.*

/**
 * Procedural iOS 6 Skeuomorphic Linen Texture Background:
 * Mimics the legendary Apple iOS 6 (2012) diagonal cross-hatched dark woven linen texture.
 */
fun Modifier.ios6LinenBackground(): Modifier = this.drawBehind {
    val step = 8f
    val w = size.width
    val h = size.height

    // Base background color
    drawRect(color = Color(0xFF202227))

    // Cross-weave 45-degree subtle lines
    var x = -h
    while (x < w + h) {
        drawLine(
            color = Color(0xFF282C34).copy(alpha = 0.55f),
            start = Offset(x, 0f),
            end = Offset(x + h, h),
            strokeWidth = 1.2f
        )
        drawLine(
            color = Color(0xFF181A1F).copy(alpha = 0.55f),
            start = Offset(x + h, 0f),
            end = Offset(x, h),
            strokeWidth = 1.2f
        )
        x += step
    }

    // Top inset shadow (Skeuomorphic depth)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent),
            startY = 0f,
            endY = 24f
        )
    )
}

/**
 * Skeuomorphic iOS 6 Gloss Navigation Bar:
 * Metallic brushed chrome gradient with glossy light reflection and beveled border.
 */
@Composable
fun iOS6GlossBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(0.dp)),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFB0B9C6), // Gloss top reflection highlight
                            Color(0xFF8896A8),
                            Color(0xFF6B7B90),
                            Color(0xFF566579)  // Shadow bottom
                        )
                    )
                )
                .border(
                    BorderStroke(
                        0.8.dp,
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFFD6DFEB),
                                Color(0xFF384352)
                            )
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                content = content
            )
        }
    }
}

/**
 * iOS 6 Skeuomorphic Glossy Blue Button:
 * The classic rounded button with high-gloss convex reflection and subtle drop-shadow.
 */
@Composable
fun iOS6GlossyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBlue: Boolean = true
) {
    val gradientColors = if (isBlue) {
        listOf(
            Color(0xFF7FAFE8), // Gloss light highlight
            Color(0xFF4C87D6),
            Color(0xFF2766BA),
            Color(0xFF1B4E94)  // Bevel bottom
        )
    } else {
        listOf(
            Color(0xFFFFFFFF),
            Color(0xFFE4E7EB),
            Color(0xFFB6BCC6),
            Color(0xFF8A92A0)
        )
    }

    val textColor = if (isBlue) Color.White else Color(0xFF2A303C)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        shadowElevation = 3.dp,
        border = BorderStroke(0.8.dp, if (isBlue) Color(0xFF133667) else Color(0xFF636C7A)),
        modifier = modifier.height(32.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .background(Brush.verticalGradient(gradientColors))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = textColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            )
        }
    }
}

/**
 * Theme Selector Dialog:
 * Switch between iOS 6 Skeuomorphic (2012), Branco (Clean Studio Light), and Dark (OLED Pro Studio).
 */
@Composable
fun ThemeSelectionDialog(
    currentTheme: AppVisualTheme,
    onThemeSelected: (AppVisualTheme) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Seletor de Tema do Layout",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO) WhiteStudioTextPrimary else Color.White
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Selecione o estilo visual da interface do estúdio:",
                    fontSize = 12.5.sp,
                    color = if (AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO) WhiteStudioTextSecondary else LightGray
                )

                AppVisualTheme.values().forEach { theme ->
                    val isSelected = currentTheme == theme
                    Surface(
                        onClick = { onThemeSelected(theme) },
                        shape = RoundedCornerShape(10.dp),
                        color = when (theme) {
                            AppVisualTheme.M3_SLIM -> Color(0xFF141A22)
                            AppVisualTheme.M3_OLED -> Color(0xFF030508)
                            AppVisualTheme.M3_MATTE -> Color(0xFF23262E)
                            AppVisualTheme.IOS26_GLASS -> Color(0xFF0F1522)
                            AppVisualTheme.IOS6_SKEUOMORPHIC -> Color(0xFF2C3038)
                            AppVisualTheme.AERO_GLASS -> Color(0xFF162335)
                            AppVisualTheme.WHITE_STUDIO -> Color(0xFFFFFFFF)
                            AppVisualTheme.DARK_OLED -> Color(0xFF12141A)
                            AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> Color(0xFF141828)
                        },
                        border = BorderStroke(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) AppState.invertedAccentColor else Color.Gray.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onThemeSelected(theme) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = AppState.invertedAccentColor
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = theme.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = when (theme) {
                                            AppVisualTheme.M3_SLIM -> Color(0xFF38BDF8)
                                            AppVisualTheme.M3_OLED -> Color(0xFF00E5FF)
                                            AppVisualTheme.M3_MATTE -> Color(0xFFA8C7FA)
                                            AppVisualTheme.IOS26_GLASS -> Color(0xFF00F0FF)
                                            AppVisualTheme.WHITE_STUDIO -> Color(0xFF0F172A)
                                            AppVisualTheme.IOS6_SKEUOMORPHIC -> Color(0xFFECEFF4)
                                            AppVisualTheme.AERO_GLASS -> Color(0xFFE0F2FE)
                                            AppVisualTheme.DARK_OLED -> Color.White
                                            AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> Color(0xFF00FF66)
                                        }
                                    )
                                    if (isSelected) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = AppState.invertedAccentColor.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                "ATIVO",
                                                color = AppState.invertedAccentColor,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = theme.description,
                                    fontSize = 10.5.sp,
                                    color = when (theme) {
                                        AppVisualTheme.WHITE_STUDIO -> Color(0xFF64748B)
                                        AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> Color(0xFF8895A8)
                                        else -> LightGray.copy(alpha = 0.8f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
            ) {
                Text("Confirmar", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = when (AppState.currentVisualTheme) {
            AppVisualTheme.M3_SLIM -> Color(0xFF0D1117)
            AppVisualTheme.M3_OLED -> Color(0xFF05070A)
            AppVisualTheme.M3_MATTE -> Color(0xFF1C1E24)
            AppVisualTheme.IOS26_GLASS -> Color(0xFF0B1019)
            AppVisualTheme.WHITE_STUDIO -> Color(0xFFF1F5F9)
            AppVisualTheme.IOS6_SKEUOMORPHIC -> Color(0xFF22262E)
            AppVisualTheme.AERO_GLASS -> Color(0xFF131D2A)
            AppVisualTheme.DARK_OLED -> DarkGray
            AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> Color(0xFF0D101C)
        }
    )
}
