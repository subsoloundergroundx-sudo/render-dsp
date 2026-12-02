package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspNative
import kotlin.math.*

/**
 * Touch_Faders_Grid
 *
 * High-Precision Pro Audio Touch Faders Grid for Mobile & Tablet screens.
 * Controls the core dynamics parameters:
 * 1. THRESHOLD: [-72.0, 0.0] dB
 * 2. RATIO: [1.0, 20.0]:1
 * 3. ATTACK: [0.1, 100.0] ms
 * 4. RELEASE: [10.0, 1000.0] ms
 *
 * Mapped directly to the Oboe DSP engine in real-time via DspNative.
 */
@Composable
fun TouchFadersGrid(
    modifier: Modifier = Modifier,
    thresholdDb: Float = AppState.v3ThresholdDb,
    ratio: Float = AppState.v3Ratio,
    attackMs: Float = AppState.v3AttackMs,
    releaseMs: Float = AppState.v3ReleaseMs,
    writeAppState: Boolean = true,
    pushGlobalParams: ((tDb: Float, r: Float, atk: Float, rel: Float) -> Unit)? = null,
    onThresholdChange: ((Float) -> Unit)? = null,
    onRatioChange: ((Float) -> Unit)? = null,
    onAttackChange: ((Float) -> Unit)? = null,
    onReleaseChange: ((Float) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current

    // Helper to sync changes directly to Oboe DSP backend
    fun pushToOboe(
        tDb: Float = thresholdDb,
        r: Float = ratio,
        atk: Float = attackMs,
        rel: Float = releaseMs
    ) {
        if (pushGlobalParams != null) {
            pushGlobalParams(tDb, r, atk, rel)
        } else {
            DspNative.setPrismaticGlobalParams(
                tDb,
                r,
                atk,
                rel,
                AppState.v3KneeDb,
                AppState.prismaticMix,
                AppState.v3LimiterDb,
                AppState.v3LimiterOn,
                AppState.prismaticOutputGainDb,
                AppState.v3LfTiming,
                AppState.v3HfTiming,
                AppState.v3Mode,
                AppState.v3SidechainMode
            )
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF090E18),
        border = BorderStroke(1.dp, Color(0xFF1E293B)),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            // Header with status indicator & info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF))
                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "TOUCH FADERS GRID",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.5.sp
                    )
                }

                Surface(
                    color = Color(0xFF00E5FF).copy(alpha = 0.12f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.3f))
                ) {
                    Text(
                        text = "OBOE DSP • REALTIME",
                        color = Color(0xFF00E5FF),
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Responsive 4-column Faders layout
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val availableWidth = maxWidth
                val faderHeight: Dp = if (availableWidth > 450.dp) 130.dp else 105.dp

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. THRESHOLD FADER
                    TouchFaderChannel(
                        modifier = Modifier.weight(1f),
                        label = "THRESH",
                        subLabel = "dB",
                        value = thresholdDb,
                        defaultValue = -10.0f,
                        valueRange = -72.0f..0.0f,
                        displayValue = "${String.format("%.1f", thresholdDb)} dB",
                        accentColor = Color(0xFF00E5FF),
                        faderHeight = faderHeight,
                        ticks = listOf("0", "-18", "-36", "-72"),
                        onValueChange = { newVal ->
                            if (writeAppState) AppState.v3ThresholdDb = newVal
                            onThresholdChange?.invoke(newVal)
                            pushToOboe(tDb = newVal)
                        }
                    )

                    // 2. RATIO FADER
                    TouchFaderChannel(
                        modifier = Modifier.weight(1f),
                        label = "RATIO",
                        subLabel = ":1",
                        value = ratio,
                        defaultValue = 2.5f,
                        valueRange = 1.0f..20.0f,
                        displayValue = "${String.format("%.1f", ratio)}:1",
                        accentColor = Color(0xFF00E676),
                        faderHeight = faderHeight,
                        ticks = listOf("20", "8", "4", "1"),
                        onValueChange = { newVal ->
                            if (writeAppState) AppState.v3Ratio = newVal
                            onRatioChange?.invoke(newVal)
                            pushToOboe(r = newVal)
                        }
                    )

                    // 3. ATTACK FADER
                    TouchFaderChannel(
                        modifier = Modifier.weight(1f),
                        label = "ATTACK",
                        subLabel = "ms",
                        value = attackMs,
                        defaultValue = 10.0f,
                        valueRange = 0.1f..100.0f,
                        displayValue = "${String.format("%.1f", attackMs)} ms",
                        accentColor = Color(0xFFFFD600),
                        faderHeight = faderHeight,
                        ticks = listOf("100", "30", "10", "0.1"),
                        onValueChange = { newVal ->
                            if (writeAppState) AppState.v3AttackMs = newVal
                            onAttackChange?.invoke(newVal)
                            pushToOboe(atk = newVal)
                        }
                    )

                    // 4. RELEASE FADER
                    TouchFaderChannel(
                        modifier = Modifier.weight(1f),
                        label = "RELEASE",
                        subLabel = "ms",
                        value = releaseMs,
                        defaultValue = 80.0f,
                        valueRange = 10.0f..1000.0f,
                        displayValue = "${releaseMs.toInt()} ms",
                        accentColor = Color(0xFFFF9100),
                        faderHeight = faderHeight,
                        ticks = listOf("1000", "300", "80", "10"),
                        onValueChange = { newVal ->
                            if (writeAppState) AppState.v3ReleaseMs = newVal
                            onReleaseChange?.invoke(newVal)
                            pushToOboe(rel = newVal)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Footer note
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TAP TO JUMP • DRAG TO GLIDE",
                    color = Color(0xFF475569),
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "DOUBLE-TAP TO RESET",
                    color = Color(0xFF475569),
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

/**
 * Single Touch Fader Channel with metallic knurled handle, graduation tick marks,
 * and high-visibility digital readout pill.
 */
@Composable
fun TouchFaderChannel(
    modifier: Modifier = Modifier,
    label: String,
    subLabel: String,
    value: Float,
    defaultValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    accentColor: Color,
    faderHeight: Dp = 110.dp,
    ticks: List<String> = emptyList(),
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Parameter Label
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = Color(0xFFCBD5E1),
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(modifier = Modifier.height(3.dp))

        // Value Readout Pill (Double-tap to reset)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .clickable {
                    onValueChange(defaultValue)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
            shape = RoundedCornerShape(4.dp),
            color = if (isDragging) accentColor.copy(alpha = 0.25f) else Color(0xFF0F172A),
            border = BorderStroke(
                1.dp,
                if (isDragging) accentColor else Color(0xFF1E293B)
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayValue,
                    color = if (isDragging) accentColor else Color.White,
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        // Vertical Fader Body with ticks & knurled fader cap
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(faderHeight)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF070B14),
                            Color(0xFF0A0F1C),
                            Color(0xFF070B14)
                        )
                    )
                )
                .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(8.dp))
                .pointerInput(valueRange) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        val trackMargin = 9.dp.toPx()
                        val trackHeight = (size.height - trackMargin * 2f).coerceAtLeast(1f)
                        val span = valueRange.endInclusive - valueRange.start

                        // Immediate value update on tap/press down
                        val initialNormY = (1.0f - ((down.position.y - trackMargin) / trackHeight)).coerceIn(0f, 1f)
                        val initialVal = (valueRange.start + initialNormY * span).coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(initialVal)

                        // Fluid continuous drag tracking (prevents parent verticalScroll interference)
                        while (true) {
                            val event = awaitPointerEvent()
                            val pointerChange = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull() ?: break
                            if (!pointerChange.pressed) {
                                isDragging = false
                                break
                            }
                            pointerChange.consume()
                            val normY = (1.0f - ((pointerChange.position.y - trackMargin) / trackHeight)).coerceIn(0f, 1f)
                            val newVal = (valueRange.start + normY * span).coerceIn(valueRange.start, valueRange.endInclusive)
                            onValueChange(newVal)
                        }
                    }
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 9.dp)
            ) {
                val w = size.width
                val h = size.height
                val span = valueRange.endInclusive - valueRange.start
                val norm = if (span > 0.0001f) ((value - valueRange.start) / span).coerceIn(0f, 1f) else 0.5f

                // Draw background tick marks along the sides
                val numTicks = 5
                for (i in 0 until numTicks) {
                    val tickNorm = i.toFloat() / (numTicks - 1)
                    val tickY = tickNorm * h
                    // Left tick
                    drawLine(
                        color = Color(0xFF334155).copy(alpha = 0.6f),
                        start = Offset(2f, tickY),
                        end = Offset(7f, tickY),
                        strokeWidth = 1f
                    )
                    // Right tick
                    drawLine(
                        color = Color(0xFF334155).copy(alpha = 0.6f),
                        start = Offset(w - 7f, tickY),
                        end = Offset(w - 2f, tickY),
                        strokeWidth = 1f
                    )
                }

                // Central Recessed Track
                val trackX = w / 2f
                val trackW = 4f

                // Inactive track slot
                drawLine(
                    color = Color(0xFF0F172A),
                    start = Offset(trackX, 0f),
                    end = Offset(trackX, h),
                    strokeWidth = trackW,
                    cap = StrokeCap.Round
                )

                // Active luminous LED bar
                val thumbY = h - (norm * h)
                drawLine(
                    color = accentColor.copy(alpha = 0.85f),
                    start = Offset(trackX, h),
                    end = Offset(trackX, thumbY),
                    strokeWidth = trackW,
                    cap = StrokeCap.Round
                )

                // Metallic Fader Cap (Skeuomorphic hardware style)
                val capH = 16f
                val capW = (w * 0.72f).coerceIn(24f, 48f)
                val capLeft = (w - capW) / 2f
                val capTop = (thumbY - capH / 2f).coerceIn(0f, h - capH)

                // Fader cap shadow & body
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(3f, 3f)
                )

                // Fader cap brushed metal gradient highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFF475569),
                            Color(0xFF334155),
                            Color(0xFF1E293B)
                        ),
                        startY = capTop,
                        endY = capTop + capH
                    ),
                    topLeft = Offset(capLeft + 1f, capTop + 1f),
                    size = Size(capW - 2f, capH - 2f),
                    cornerRadius = CornerRadius(2.5f, 2.5f)
                )

                // Knurled grip grooves on fader cap
                val grooveColor = Color(0xFF0F172A)
                drawLine(
                    color = grooveColor,
                    start = Offset(capLeft + 4f, capTop + capH * 0.25f),
                    end = Offset(capLeft + capW - 4f, capTop + capH * 0.25f),
                    strokeWidth = 1f
                )
                drawLine(
                    color = grooveColor,
                    start = Offset(capLeft + 4f, capTop + capH * 0.75f),
                    end = Offset(capLeft + capW - 4f, capTop + capH * 0.75f),
                    strokeWidth = 1f
                )

                // Illuminated Center LED line
                drawLine(
                    color = accentColor,
                    start = Offset(capLeft + 2f, capTop + capH / 2f),
                    end = Offset(capLeft + capW - 2f, capTop + capH / 2f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
