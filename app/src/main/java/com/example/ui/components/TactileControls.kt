package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.ui.theme.DarkGray
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LightGray
import com.example.ui.theme.MediumGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.White
import kotlin.math.*

/**
 * High-performance Tactile Audio Interaction Engine for Jetpack Compose.
 * Provides velocity-sensitive gesture scaling, magnetic detent snapping,
 * and low-latency multi-tier haptic feedback.
 */
object TactileHaptics {
    fun performTick(context: Context, haptic: HapticFeedback) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val vibrator = getVibrator(context)
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } catch (_: Exception) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun performDetent(context: Context, haptic: HapticFeedback) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val vibrator = getVibrator(context)
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } catch (_: Exception) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun performHeavyClick(context: Context, haptic: HapticFeedback) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val vibrator = getVibrator(context)
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } catch (_: Exception) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}

/**
 * High-performance, ultra-smooth Tactile Slider for Master DSP.
 * Uses native Compose slider mechanics for 100% responsive, lag-free dragging
 * forward and backward, with audiophile styling, magnetic detents, and tactile haptic feedback.
 */
@Composable
fun TactileSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    defaultValue: Float = (valueRange.start + valueRange.endInclusive) / 2f,
    detents: List<Float> = listOf((valueRange.start + valueRange.endInclusive) / 2f),
    activeColor: Color = AppState.themeColor,
    thumbColor: Color = AppState.invertedAccentColor,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentValueRange by rememberUpdatedState(valueRange)
    val rangeSpan = (currentValueRange.endInclusive - currentValueRange.start).coerceAtLeast(0.0001f)

    val viewConfig = LocalViewConfiguration.current
    var isDragging by remember { mutableStateOf(false) }
    var lastHapticValue by remember { mutableFloatStateOf(value) }
    var lastDetentPassed by remember { mutableStateOf<Float?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val slop = viewConfig.touchSlop * 0.45f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val pointerId = down.id
                    val startPos = down.position
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val snapThreshold = rangeSpan * 0.02f
                    var lockedHorizontal = false
                    var cancelledByVertical = false

                    fun computeSnapped(x: Float): Float {
                        val frac = (x / widthPx).coerceIn(0f, 1f)
                        var v = currentValueRange.start + frac * rangeSpan
                        for (detent in detents) {
                            if (abs(v - detent) <= snapThreshold) {
                                v = detent
                                break
                            }
                        }
                        return v
                    }

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            if (!cancelledByVertical) {
                                if (!lockedHorizontal) {
                                    val tapVal = computeSnapped(change.position.x)
                                    currentOnValueChange(tapVal)
                                    TactileHaptics.performTick(context, haptic)
                                }
                                onValueChangeFinished?.invoke()
                            }
                            break
                        }

                        val dx = change.position.x - startPos.x
                        val dy = change.position.y - startPos.y

                        if (!lockedHorizontal && !cancelledByVertical) {
                            if (abs(dx) > slop && abs(dx) >= abs(dy) * 0.8f) {
                                lockedHorizontal = true
                                isDragging = true
                                change.consume()
                            } else if (abs(dy) > slop * 1.4f && abs(dy) > abs(dx) * 1.3f) {
                                cancelledByVertical = true
                                isDragging = false
                            }
                        }

                        if (lockedHorizontal) {
                            change.consume()
                            val newVal = computeSnapped(change.position.x)
                            var hitDetent = false
                            for (detent in detents) {
                                if (newVal == detent) {
                                    hitDetent = true
                                    if (lastDetentPassed != detent) {
                                        TactileHaptics.performDetent(context, haptic)
                                        lastDetentPassed = detent
                                    }
                                    break
                                }
                            }
                            if (!hitDetent) {
                                lastDetentPassed = null
                                if (abs(newVal - lastHapticValue) >= (rangeSpan * 0.04f)) {
                                    TactileHaptics.performTick(context, haptic)
                                    lastHapticValue = newVal
                                }
                            }
                            currentOnValueChange(newVal)
                        }
                    }
                    isDragging = false
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val norm = ((currentValue - currentValueRange.start) / rangeSpan).coerceIn(0f, 1f)

        Canvas(modifier = Modifier.fillMaxWidth().height(34.dp)) {
            val centerY = size.height / 2f
            val trackH = 8.dp.toPx()
            val thumbR = 9.dp.toPx()

            // Inactive Track
            drawRoundRect(
                color = Color(0xFF14171E),
                topLeft = Offset(0f, centerY - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f, trackH / 2f)
            )

            // Detent tick marks
            for (detent in detents) {
                val detentNorm = ((detent - currentValueRange.start) / rangeSpan).coerceIn(0f, 1f)
                val detentX = detentNorm * size.width
                drawLine(
                    color = Color.White.copy(alpha = 0.4f),
                    start = Offset(detentX, centerY - trackH * 0.8f),
                    end = Offset(detentX, centerY + trackH * 0.8f),
                    strokeWidth = 1.5.dp.toPx()
                )
            }

            // Active Track
            val activeW = norm * size.width
            if (activeW > 0f) {
                drawRoundRect(
                    color = if (enabled) activeColor else Color.Gray,
                    topLeft = Offset(0f, centerY - trackH / 2f),
                    size = Size(activeW, trackH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f, trackH / 2f)
                )
            }

            // Thumb
            val thumbX = (norm * (size.width - thumbR * 2f)) + thumbR
            drawCircle(
                color = if (!enabled) Color.Gray else if (isDragging) Color.White else thumbColor,
                radius = if (isDragging) thumbR * 1.15f else thumbR,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.5f),
                radius = thumbR * 0.4f,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

/**
 * Universal Drop-in Tactile Slider Row with Label, Numerical Readout,
 * Velocity Sensitivity, and OLED Aesthetics.
 */
@Composable
fun TactileControlSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    defaultValue: Float = (valueRange.start + valueRange.endInclusive) / 2f,
    unit: String = "",
    displayMultiplier: Float = 1.0f,
    displayOffset: Float = 0.0f,
    valueFormatter: ((Float) -> String)? = null,
    activeColor: Color = AppState.themeColor,
    detents: List<Float> = listOf((valueRange.start + valueRange.endInclusive) / 2f)
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val formattedValue by remember(value, displayMultiplier, displayOffset, unit) {
        derivedStateOf {
            if (valueFormatter != null) {
                valueFormatter(value)
            } else {
                val real = (value * displayMultiplier) + displayOffset
                if (unit == "dB") {
                    String.format(java.util.Locale.US, "%+.1f dB", real)
                } else if (unit == "%") {
                    String.format(java.util.Locale.US, "%.0f%%", real)
                } else if (unit == "ms") {
                    String.format(java.util.Locale.US, "%.1f ms", real)
                } else if (unit == "Hz") {
                    if (real >= 1000f) String.format(java.util.Locale.US, "%.1f kHz", real / 1000f)
                    else String.format(java.util.Locale.US, "%.0f Hz", real)
                } else if (unit == ":1") {
                    String.format(java.util.Locale.US, "%.1f:1", real)
                } else {
                    String.format(java.util.Locale.US, "%.2f", real)
                }
            }
        }
    }

    var showDirectInputDialog by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .padding(horizontal = 2.dp)
    ) {
        // Label with double-tap-to-reset affordance
        Text(
            text = label,
            color = LightGray,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .width(58.dp)
                .pointerInput(defaultValue) {
                    detectTapGestures(
                        onDoubleTap = {
                            onValueChange(defaultValue)
                            TactileHaptics.performHeavyClick(context, haptic)
                        }
                    )
                }
        )

        // Native Ultra-Fluid Slider
        TactileSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            defaultValue = defaultValue,
            detents = detents,
            activeColor = activeColor,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        )

        // High-Contrast Numeric Readout Badge with tap for direct numeric edit
        Surface(
            color = Color(0xFF161920),
            shape = RoundedCornerShape(6.dp),
            border = androidx.compose.foundation.BorderStroke(0.6.dp, activeColor.copy(alpha = 0.35f)),
            modifier = Modifier
                .widthIn(min = 52.dp)
                .pointerInput(defaultValue) {
                    detectTapGestures(
                        onTap = {
                            showDirectInputDialog = true
                        },
                        onDoubleTap = {
                            onValueChange(defaultValue)
                            TactileHaptics.performHeavyClick(context, haptic)
                        },
                        onLongPress = {
                            showDirectInputDialog = true
                        }
                    )
                }
        ) {
            Text(
                text = formattedValue,
                color = AppState.invertedAccentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp)
            )
        }
    }

    if (showDirectInputDialog) {
        NumericValueInputDialog(
            currentValue = value,
            valueRange = valueRange,
            defaultValue = defaultValue,
            onDismiss = { showDirectInputDialog = false },
            onConfirm = { newVal ->
                onValueChange(newVal)
                TactileHaptics.performHeavyClick(context, haptic)
                showDirectInputDialog = false
            }
        )
    }
}

/**
 * Modern Audiophile Rotary Knob (Arc Potentiometer)
 * with Velocity-Sensitive Vertical/Angular Drag, Detents, and Haptics.
 */
@Composable
fun TactileArcKnob(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    defaultValue: Float = (valueRange.start + valueRange.endInclusive) / 2f,
    unit: String = "",
    size: Dp = 68.dp,
    activeColor: Color = AppState.themeColor
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val rangeSpan = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)
    val currentValueRange by rememberUpdatedState(valueRange)
    val currentDefaultValue by rememberUpdatedState(defaultValue)

    var isDragging by remember { mutableStateOf(false) }
    var isFineMode by remember { mutableStateOf(false) }
    var dragAccumulatedNorm by remember { mutableFloatStateOf(0f) }
    var lastHapticValue by remember { mutableFloatStateOf(value) }
    var showDirectInputDialog by remember { mutableStateOf(false) }
    val velocityTracker = remember { VelocityTracker() }

    val currentNormValue = ((value - valueRange.start) / rangeSpan).coerceIn(0f, 1f)
    val displayNorm = if (isDragging) dragAccumulatedNorm else currentNormValue

    val formattedValue by remember(value, unit) {
        derivedStateOf {
            if (unit == "dB") String.format(java.util.Locale.US, "%+.1f dB", value)
            else if (unit == "%") String.format(java.util.Locale.US, "%.0f%%", value * 100f)
            else if (unit == "ms") String.format(java.util.Locale.US, "%.0f ms", value)
            else if (unit == "Hz") String.format(java.util.Locale.US, "%.0f Hz", value)
            else String.format(java.util.Locale.US, "%.2f", value)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        isDragging = true
                        velocityTracker.resetTracking()
                        val span = (currentValueRange.endInclusive - currentValueRange.start).coerceAtLeast(0.0001f)
                        dragAccumulatedNorm = ((currentValue - currentValueRange.start) / span).coerceIn(0f, 1f)
                        lastHapticValue = currentValue
                        TactileHaptics.performTick(context, haptic)

                        val currentPointerId = down.id
                        var previousPosition = down.position

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == currentPointerId } ?: break
                            if (!change.pressed) {
                                break
                            }
                            change.consume()
                            val dragAmount = change.position - previousPosition
                            previousPosition = change.position

                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val velocityY = abs(velocityTracker.calculateVelocity().y)

                            val sensitivity = when {
                                velocityY < 150f -> {
                                    isFineMode = true
                                    0.45f
                                }
                                velocityY > 1400f -> {
                                    isFineMode = false
                                    1.3f
                                }
                                else -> {
                                    isFineMode = false
                                    1.0f
                                }
                            }

                            // Both vertical (-dy) and horizontal (+dx) drag turn the knob smoothly and responsively
                            val deltaPixels = -dragAmount.y + (dragAmount.x * 0.85f)
                            val deltaNorm = (deltaPixels / 200f) * sensitivity
                            dragAccumulatedNorm = (dragAccumulatedNorm + deltaNorm).coerceIn(0f, 1f)

                            val calc = currentValueRange.start + dragAccumulatedNorm * span

                            if (abs(calc - lastHapticValue) >= (span * 0.03f)) {
                                TactileHaptics.performTick(context, haptic)
                                lastHapticValue = calc
                            }

                            currentOnValueChange(calc)
                        }
                        isDragging = false
                        isFineMode = false
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = (this.size.minDimension * 0.075f).coerceIn(3.5.dp.toPx(), 6.5.dp.toPx())
                val radius = (this.size.minDimension - strokeWidth * 2.4f) / 2f
                val centerOffset = Offset(this.size.width / 2f, this.size.height / 2f)

                val startAngle = 135f
                val sweepAngle = 270f
                val currentSweep = (displayNorm * sweepAngle).coerceIn(0f, sweepAngle)

                // Background Track Arc
                drawArc(
                    color = Color(0xFF1B2028),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = Offset(centerOffset.x - radius, centerOffset.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Active Arc
                if (currentSweep > 0.5f) {
                    drawArc(
                        color = activeColor,
                        startAngle = startAngle,
                        sweepAngle = currentSweep,
                        useCenter = false,
                        topLeft = Offset(centerOffset.x - radius, centerOffset.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = strokeWidth + if (isDragging) 1.2f else 0f, cap = StrokeCap.Round)
                    )
                }

                // Knob Center Dial Face
                drawCircle(
                    color = if (isDragging) Color(0xFF1E242E) else Color(0xFF11151C),
                    radius = radius * 0.74f,
                    center = centerOffset
                )

                drawCircle(
                    color = if (isFineMode) EmeraldGreen.copy(alpha = 0.85f) else activeColor.copy(alpha = 0.35f),
                    radius = radius * 0.74f,
                    center = centerOffset,
                    style = Stroke(width = 1.2f)
                )

                // Indicator Needle / Pointer Dot
                val indicatorAngleRad = Math.toRadians((startAngle + currentSweep).toDouble())
                val needleLen = radius * 0.56f
                val needleEnd = Offset(
                    x = centerOffset.x + (needleLen * cos(indicatorAngleRad)).toFloat(),
                    y = centerOffset.y + (needleLen * sin(indicatorAngleRad)).toFloat()
                )

                drawCircle(
                    color = if (isFineMode) EmeraldGreen else White,
                    radius = 3.2.dp.toPx(),
                    center = needleEnd
                )
            }

            // Center Fine-Mode micro indicator
            if (isFineMode) {
                Text(
                    text = "FINE",
                    color = EmeraldGreen,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (label.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = LightGray,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }

        // Numeric Readout Badge with tap for direct input / double tap to reset
        Surface(
            color = Color(0xFF14171E),
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(0.5.dp, activeColor.copy(alpha = 0.35f)),
            modifier = Modifier
                .padding(top = 2.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { showDirectInputDialog = true },
                        onDoubleTap = {
                            currentOnValueChange(currentDefaultValue)
                            TactileHaptics.performHeavyClick(context, haptic)
                        },
                        onLongPress = { showDirectInputDialog = true }
                    )
                }
        ) {
            Text(
                text = formattedValue,
                color = AppState.invertedAccentColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }

    if (showDirectInputDialog) {
        NumericValueInputDialog(
            currentValue = value,
            valueRange = valueRange,
            defaultValue = currentDefaultValue,
            onDismiss = { showDirectInputDialog = false },
            onConfirm = { newVal ->
                currentOnValueChange(newVal)
                TactileHaptics.performHeavyClick(context, haptic)
                showDirectInputDialog = false
            }
        )
    }
}

/**
 * Numeric Direct Value Input Dialog on Long Press.
 */
@Composable
fun NumericValueInputDialog(
    currentValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit
) {
    var textInput by remember { mutableStateOf(String.format(java.util.Locale.US, "%.3f", currentValue)) }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = AppState.themeColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Exact Parameter Value", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter precise numerical value between ${String.format(java.util.Locale.US, "%.2f", valueRange.start)} and ${String.format(java.util.Locale.US, "%.2f", valueRange.endInclusive)}:",
                    color = LightGray,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = textInput,
                    onValueChange = {
                        textInput = it
                        val parsed = it.toFloatOrNull()
                        isError = parsed == null || parsed !in valueRange
                    },
                    isError = isError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            val parsed = textInput.toFloatOrNull()
                            if (parsed != null && parsed in valueRange) {
                                onConfirm(parsed)
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppState.themeColor,
                        unfocusedBorderColor = MediumGray,
                        focusedTextColor = White,
                        unfocusedTextColor = White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            textInput = String.format(java.util.Locale.US, "%.3f", defaultValue)
                            isError = false
                        }
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Default", fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = textInput.toFloatOrNull()
                    if (parsed != null && parsed in valueRange) {
                        onConfirm(parsed)
                    }
                },
                enabled = !isError && textInput.toFloatOrNull() != null,
                colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
            ) {
                Text("Set Value", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LightGray)
            }
        },
        containerColor = DarkGray
    )
}
