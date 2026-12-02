package com.example.ui.components

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspNative
import com.example.ui.theme.EmeraldGreen
import kotlin.math.pow

/**
 * Ultra-Minimalist, OLED-Optimized Micro UI Component for Real-Time DSP Parameters
 * 
 * Takes very minimal screen height (~24dp in pill/chip mode, or compact row)
 * so it never pollutes the mobile layout or pushes out the plugin chain.
 *
 * Provides:
 * 1. Compact Single-Line Bar showing tiny chips:
 *    - GAIN (+0.0 dB)
 *    - THRESH (-16.0 dB)
 *    - EQ (1.00 kHz)
 * 2. Tap on any chip or drag inline directly adjusts the parameter with micro scrub.
 * 3. Expandable micro-fader popup/drawer only if the user specifically taps it,
 *    keeping 98% of the mobile screen clean and free for the main DSP plugins.
 */
@Composable
fun OledDspParameterStrip(
    modifier: Modifier = Modifier,
    gainDb: Float = AppState.masterGainDb,
    compThresholdDb: Float = AppState.compThresholdDb,
    eqFrequencyHz: Float = AppState.eqFrequency,
    onGainChange: (Float) -> Unit = { 
        AppState.masterGainDb = it
        if (DspNative.isNativeLoaded) {
            DspNative.setClipperInputGain((it + 18f) / 30f)
        }
    },
    onCompThresholdChange: (Float) -> Unit = { 
        AppState.compThresholdDb = it
        AppState.compThreshold = ((it + 60f) / 60f).coerceIn(0f, 1f)
        if (DspNative.isNativeLoaded) {
            DspNative.setCompThreshold(it)
        }
    },
    onEqFrequencyChange: (Float) -> Unit = { 
        AppState.eqFrequency = it
        if (DspNative.isNativeLoaded) {
            val band = when {
                it < 150f -> 0
                it < 500f -> 1
                it < 2000f -> 2
                it < 6000f -> 3
                else -> 4
            }
            DspNative.setEqGain(band, 0.0f, 0)
        }
    }
) {
    var expandedParam by remember { mutableStateOf<String?>(null) } // "gain", "thresh", "eq", or null
    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                  visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
    val containerBg = when {
        isWhiteStudio -> com.example.ui.theme.WhiteStudioCard
        visualTheme == com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> Color(0xFF1E242E)
        else -> Color(0xFF0A0D12)
    }
    val containerBorder = when {
        isWhiteStudio -> com.example.ui.theme.WhiteStudioBorder
        visualTheme == com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> Color(0xFF3E4756)
        else -> Color(0xFF1F2733)
    }
    val labelMutedColor = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextSecondary else Color(0xFF94A3B8)
    val gainAccent = if (isWhiteStudio) com.example.ui.theme.WhiteStudioAccent else Color(0xFF38BDF8)
    val threshAccent = if (isWhiteStudio) Color(0xFFB45309) else Color(0xFFF59E0B)
    val eqAccent = if (isWhiteStudio) Color(0xFF047857) else EmeraldGreen
    val stripShape = RoundedCornerShape(if (isPixel) 0.dp else 14.dp)

    Surface(
        color = containerBg,
        shape = stripShape,
        border = BorderStroke(0.8.dp, containerBorder),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            // Ultra-Compact Header & Chips Bar (Height ~24dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Micro Indicator & Label
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(gainAccent)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "CORE",
                        color = labelMutedColor,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }

                // 3 Micro Chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    // Micro Chip: GAIN
                    MicroParamChip(
                        label = "G",
                        valueText = String.format(java.util.Locale.US, "%+.1fdB", gainDb),
                        color = gainAccent,
                        isSelected = expandedParam == "gain",
                        isWhiteStudio = isWhiteStudio,
                        isPixel = isPixel,
                        onClick = {
                            expandedParam = if (expandedParam == "gain") null else "gain"
                        },
                        onQuickDelta = { delta ->
                            val newVal = (gainDb + delta).coerceIn(-18f, 12f)
                            onGainChange(newVal)
                        },
                        onReset = { onGainChange(0f) }
                    )

                    // Micro Chip: THRESH
                    MicroParamChip(
                        label = "T",
                        valueText = String.format(java.util.Locale.US, "%.0fdB", compThresholdDb),
                        color = threshAccent,
                        isSelected = expandedParam == "thresh",
                        isWhiteStudio = isWhiteStudio,
                        isPixel = isPixel,
                        onClick = {
                            expandedParam = if (expandedParam == "thresh") null else "thresh"
                        },
                        onQuickDelta = { delta ->
                            val newVal = (compThresholdDb + delta).coerceIn(-60f, 0f)
                            onCompThresholdChange(newVal)
                        },
                        onReset = { onCompThresholdChange(-16f) }
                    )

                    // Micro Chip: EQ FREQ
                    val eqText = if (eqFrequencyHz >= 1000f) {
                        String.format(java.util.Locale.US, "%.1fk", eqFrequencyHz / 1000f)
                    } else {
                        String.format(java.util.Locale.US, "%.0fHz", eqFrequencyHz)
                    }
                    MicroParamChip(
                        label = "EQ",
                        valueText = eqText,
                        color = eqAccent,
                        isSelected = expandedParam == "eq",
                        isWhiteStudio = isWhiteStudio,
                        isPixel = isPixel,
                        onClick = {
                            expandedParam = if (expandedParam == "eq") null else "eq"
                        },
                        onQuickDelta = { delta ->
                            val mult = 1f + (delta * 0.05f)
                            val newVal = (eqFrequencyHz * mult).coerceIn(20f, 20000f)
                            onEqFrequencyChange(newVal)
                        },
                        onReset = { onEqFrequencyChange(1000f) }
                    )
                }

                // Close / Quick Toggle button if opened
                if (expandedParam != null) {
                    IconButton(
                        onClick = { expandedParam = null },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar micro ajuste",
                            tint = labelMutedColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            // Single Active Micro Slider (Only shown when user taps one chip, super compact height 20dp)
            AnimatedVisibility(
                visible = expandedParam != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                when (expandedParam) {
                    "gain" -> {
                        MicroInlineSlider(
                            label = "GAIN",
                            value = gainDb,
                            valueRange = -18f..12f,
                            defaultValue = 0f,
                            color = gainAccent,
                            isWhiteStudio = isWhiteStudio,
                            onValueChange = onGainChange,
                            formatter = { String.format(java.util.Locale.US, "%+.1f dB", it) }
                        )
                    }
                    "thresh" -> {
                        MicroInlineSlider(
                            label = "THRESH",
                            value = compThresholdDb,
                            valueRange = -60f..0f,
                            defaultValue = -16f,
                            color = threshAccent,
                            isWhiteStudio = isWhiteStudio,
                            onValueChange = onCompThresholdChange,
                            formatter = { String.format(java.util.Locale.US, "%.1f dB", it) }
                        )
                    }
                    "eq" -> {
                        MicroInlineSlider(
                            label = "EQ FREQ",
                            value = eqFrequencyHz,
                            valueRange = 20f..20000f,
                            defaultValue = 1000f,
                            color = eqAccent,
                            isWhiteStudio = isWhiteStudio,
                            isLogarithmic = true,
                            onValueChange = onEqFrequencyChange,
                            formatter = {
                                if (it >= 1000f) String.format(java.util.Locale.US, "%.2f kHz", it / 1000f)
                                else String.format(java.util.Locale.US, "%.0f Hz", it)
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tiny clickable and draggable chip for ultra-compact display
 */
@Composable
private fun MicroParamChip(
    label: String,
    valueText: String,
    color: Color,
    isSelected: Boolean,
    isWhiteStudio: Boolean,
    isPixel: Boolean,
    onClick: () -> Unit,
    onQuickDelta: (Float) -> Unit,
    onReset: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val chipBg = when {
        isSelected -> color.copy(alpha = if (isWhiteStudio) 0.14f else 0.2f)
        isWhiteStudio -> Color(0xFFF1F5F9)
        else -> Color(0xFF131820)
    }
    val chipBorder = when {
        isSelected -> color
        isWhiteStudio -> com.example.ui.theme.WhiteStudioBorder
        else -> Color(0xFF283242)
    }

    Surface(
        color = chipBg,
        shape = RoundedCornerShape(if (isPixel) 0.dp else 8.dp),
        border = BorderStroke(0.7.dp, chipBorder),
        modifier = Modifier
            .height(20.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onClick() },
                    onDoubleTap = {
                        onReset()
                        TactileHaptics.performHeavyClick(context, haptic)
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures { _, dragAmount ->
                    val delta = -dragAmount.y * 0.1f + dragAmount.x * 0.1f
                    if (kotlin.math.abs(delta) > 0.1f) {
                        onQuickDelta(delta)
                        TactileHaptics.performTick(context, haptic)
                    }
                }
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
            Text(
                text = label,
                color = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextSecondary else Color(0xFF94A3B8),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = valueText,
                color = color,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

/**
 * Micro single-line slider rendered only when a chip is active (~22dp)
 */
@Composable
private fun MicroInlineSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    color: Color,
    isWhiteStudio: Boolean = false,
    isLogarithmic: Boolean = false,
    onValueChange: (Float) -> Unit,
    formatter: (Float) -> String
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val normalized = remember(value, valueRange, isLogarithmic) {
        if (isLogarithmic) {
            val minLog = kotlin.math.log10(valueRange.start)
            val maxLog = kotlin.math.log10(valueRange.endInclusive)
            val curLog = kotlin.math.log10(value.coerceIn(valueRange.start, valueRange.endInclusive))
            ((curLog - minLog) / (maxLog - minLog)).coerceIn(0f, 1f)
        } else {
            ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .padding(top = 2.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .width(42.dp)
                .clickable { onValueChange(defaultValue) }
        )

        Slider(
            value = normalized,
            onValueChange = { norm ->
                val newVal = if (isLogarithmic) {
                    val minLog = kotlin.math.log10(valueRange.start)
                    val maxLog = kotlin.math.log10(valueRange.endInclusive)
                    10f.toDouble().pow((minLog + norm * (maxLog - minLog)).toDouble()).toFloat()
                } else {
                    valueRange.start + norm * (valueRange.endInclusive - valueRange.start)
                }
                onValueChange(newVal)
                TactileHaptics.performTick(context, haptic)
            },
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color,
                inactiveTrackColor = if (isWhiteStudio) Color(0xFFE2E8F0) else Color(0xFF1F2733)
            ),
            modifier = Modifier
                .weight(1f)
                .height(18.dp)
                .padding(horizontal = 2.dp)
        )

        Text(
            text = formatter(value),
            color = color,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.widthIn(min = 45.dp)
        )
    }
}
