package com.example.telegram.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TelegramLightBlue
import com.example.ui.theme.iOS26ElectricViolet
import com.example.ui.theme.iOS26LaserPink
import com.example.ui.theme.iOS26NeonCyan
import com.example.ui.theme.iOS26SunsetAmber
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * ============================================================================
 * iOS 26 LIQUID GLASS ANIMATED ICONS & INTERACTIVE MICRO-COMPONENTS
 * ============================================================================
 */

/**
 * Animated Play/Pause Button with Morphing Spring Scale & Pulsing Neon Aura
 */
@Composable
fun Ios26AnimatedPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    primaryColor: Color = iOS26NeonCyan,
    secondaryColor: Color = iOS26ElectricViolet
) {
    val haptic = LocalHapticFeedback.current
    val pulseScale: Float
    val pulseAlpha: Float
    if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        pulseScale = infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseScale"
        ).value
        pulseAlpha = infiniteTransition.animateFloat(
            initialValue = 0.5f,
            targetValue = 0.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        ).value
    } else {
        pulseScale = 1.0f
        pulseAlpha = 0.0f
    }

    var isPressed by remember { mutableStateOf(false) }
    val buttonScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "buttonScale"
    )

    Box(
        modifier = modifier
            .size(size)
            .scale(buttonScale)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        tryAwaitRelease()
                        isPressed = false
                        onClick()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Outer pulsing neon aura ring
        if (isPlaying) {
            Box(
                modifier = Modifier
                    .size(size)
                    .scale(pulseScale)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(primaryColor, secondaryColor, Color.Transparent)
                        )
                    )
            )
        }

        // Frosted liquid glass button disc
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.85f),
                            secondaryColor.copy(alpha = 0.90f)
                        )
                    )
                )
                .border(
                    1.5.dp,
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.8f), Color.White.copy(alpha = 0.15f))
                    ),
                    CircleShape
                )
                .shadow(elevation = 16.dp, shape = CircleShape, ambientColor = primaryColor, spotColor = primaryColor),
            contentAlignment = Alignment.Center
        ) {
            // Top specular gloss highlight
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
                                center = Offset(this.size.width * 0.35f, this.size.height * 0.25f),
                                radius = this.size.width * 0.65f
                            )
                        )
                    }
            )

            // Animated icon transition
            val iconRotation by animateFloatAsState(
                targetValue = if (isPlaying) 90f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "iconRotation"
            )

            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.Black,
                modifier = Modifier
                    .size(size * 0.52f)
                    .rotate(if (isPlaying) 0f else iconRotation)
            )
        }
    }
}

/**
 * Animated Telegram Audio Waveform Scrubber
 * Real peak amplitude bars with playback progress fill, touch scrubbing & rhythmic beat animation
 */
@Composable
fun Ios26TelegramWaveform(
    peaks: List<Float>,
    progress: Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    barWidth: Dp = 3.dp,
    barGap: Dp = 2.dp,
    activeColor: Color = iOS26NeonCyan,
    inactiveColor: Color = Color.White.copy(alpha = 0.25f),
    playedProgressColor: Color = TelegramLightBlue
) {
    val haptic = LocalHapticFeedback.current
    val waveBouncePhase = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "waveBounce")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        ).value
    } else {
        0f
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }

    val currentProgress = if (isScrubbing) scrubProgress else progress

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .pointerInput(peaks) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isScrubbing = true
                        val newProg = (offset.x / size.width).coerceIn(0f, 1f)
                        scrubProgress = newProg
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val newProg = (change.position.x / size.width).coerceIn(0f, 1f)
                        scrubProgress = newProg
                    },
                    onDragEnd = {
                        isScrubbing = false
                        onSeek(scrubProgress)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDragCancel = {
                        isScrubbing = false
                    }
                )
            }
            .pointerInput(peaks) {
                detectTapGestures { offset ->
                    val newProg = (offset.x / size.width).coerceIn(0f, 1f)
                    onSeek(newProg)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val totalBars = peaks.size.coerceAtLeast(1)
            val w = size.width
            val h = size.height
            val step = w / totalBars.toFloat()
            val drawBarWidth = (step * 0.65f).coerceIn(2f, 8f)

            for (i in 0 until totalBars) {
                val barProgress = i.toFloat() / totalBars.toFloat()
                val isPlayed = barProgress <= currentProgress

                // Raw peak with micro live bounce when playing
                val rawPeak = peaks[i].coerceIn(0.1f, 1.0f)
                val bounce = if (isPlaying && isPlayed) {
                    0.15f * sin(waveBouncePhase + i * 0.4f)
                } else 0f
                val barHeightFactor = (rawPeak + bounce).coerceIn(0.12f, 1.0f)
                val barHeight = h * barHeightFactor

                val x = i * step + step * 0.17f
                val y = (h - barHeight) / 2f

                val barColor = if (isPlayed) {
                    if (isScrubbing) iOS26LaserPink else playedProgressColor
                } else {
                    inactiveColor
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(drawBarWidth, barHeight),
                    cornerRadius = CornerRadius(drawBarWidth / 2f, drawBarWidth / 2f)
                )
            }

            // Scrubber thumb head when active
            val thumbX = currentProgress * w
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, activeColor),
                    center = Offset(thumbX, h / 2f),
                    radius = 8.dp.toPx()
                ),
                radius = if (isScrubbing) 8.dp.toPx() else 4.dp.toPx(),
                center = Offset(thumbX, h / 2f)
            )
        }
    }
}

/**
 * Animated Spinning Holographic Glass Vinyl Disc
 */
@Composable
fun Ios26AnimatedHologramDisc(
    isPlaying: Boolean,
    albumArtEmoji: String = "🎵",
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    accentColor: Color = iOS26NeonCyan
) {
    val currentRotation = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "discRotate")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rotation"
        ).value
    } else {
        0f
    }

    val discBgBrush = remember {
        Brush.radialGradient(colors = listOf(Color(0xFF141923), Color(0xFF090C12), Color.Black))
    }
    val discBorderBrush = remember(accentColor) {
        Brush.sweepGradient(
            listOf(
                Color.White.copy(alpha = 0.6f),
                accentColor.copy(alpha = 0.8f),
                iOS26LaserPink.copy(alpha = 0.5f),
                Color.White.copy(alpha = 0.6f)
            )
        )
    }
    val sweepHighlightBrush = remember(accentColor) {
        Brush.sweepGradient(
            listOf(
                Color.Transparent,
                accentColor.copy(alpha = 0.18f),
                Color.Transparent,
                iOS26LaserPink.copy(alpha = 0.18f),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .shadow(24.dp, shape = CircleShape, ambientColor = accentColor.copy(alpha = 0.3f), spotColor = accentColor)
            .clip(CircleShape)
            .background(discBgBrush)
            .border(1.5.dp, discBorderBrush, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        // Concentric vinyl grooves with rotating specular refraction
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .rotate(currentRotation)
        ) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.width / 2f

            // Concentric grooves
            for (r in (maxR * 0.4f).toInt()..(maxR * 0.95f).toInt() step (maxR * 0.07f).toInt().coerceAtLeast(4)) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = r.toFloat(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Holographic rainbow reflection sweep
            drawCircle(
                brush = sweepHighlightBrush,
                radius = maxR * 0.96f,
                center = center
            )
        }

        // Center label with album art or emoji
        Box(
            modifier = Modifier
                .size(size * 0.38f)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(TelegramBlue, iOS26ElectricViolet)
                    )
                )
                .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = albumArtEmoji,
                fontSize = (size.value * 0.14f).sp
            )
        }

        // Center spindle hole
        Box(
            modifier = Modifier
                .size(size * 0.08f)
                .clip(CircleShape)
                .background(Color(0xFF07090E))
                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
        )
    }
}

/**
 * Animated Equalizer Frequency Bars
 */
@Composable
fun Ios26AnimatedEqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 5,
    color: Color = iOS26NeonCyan,
    height: Dp = 18.dp
) {
    val barBrush = remember(color) {
        Brush.verticalGradient(listOf(color, color.copy(alpha = 0.4f)))
    }
    val barValues: List<Float> = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "eqBars")
        List(barCount) { i ->
            infiniteTransition.animateFloat(
                initialValue = 0.2f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(280 + i * 110, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "barScale$i"
            ).value
        }
    } else {
        remember(barCount) { List(barCount) { 0.25f } }
    }

    Row(
        modifier = modifier.height(height),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        barValues.forEach { curScale ->
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = height * curScale)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(barBrush)
            )
        }
    }
}

/**
 * Animated Speed Rocket Button (1.0x -> 1.25x -> 1.5x -> 2.0x -> 2.5x)
 */
@Composable
fun Ios26AnimatedSpeedButton(
    speed: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = iOS26SunsetAmber
) {
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "speedScale"
    )

    val isBoosted = speed > 1.0f

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isBoosted) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f)
            )
            .border(
                1.dp,
                if (isBoosted) accentColor.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.2f),
                RoundedCornerShape(14.dp)
            )
            .clickable {
                isPressed = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
                isPressed = false
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isBoosted) Icons.Filled.RocketLaunch else Icons.Filled.Speed,
                contentDescription = "Playback Speed",
                tint = if (isBoosted) accentColor else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "${speed}x",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isBoosted) accentColor else Color.White
            )
        }
    }
}

/**
 * Animated Telegram Cloud Sync Button
 */
@Composable
fun Ios26AnimatedCloudSyncButton(
    isSyncing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = TelegramLightBlue
) {
    val haptic = LocalHapticFeedback.current
    val rotateAngle = if (isSyncing) {
        val infiniteTransition = rememberInfiniteTransition(label = "cloudRotate")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cloudSyncRotate"
        ).value
    } else {
        0f
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isSyncing) Icons.Filled.CloudSync else Icons.Filled.CloudDone,
                contentDescription = "Telegram Cloud Sync",
                tint = if (isSyncing) accentColor else Color.White.copy(alpha = 0.8f),
                modifier = Modifier
                    .size(16.dp)
                    .rotate(if (isSyncing) rotateAngle else 0f)
            )
            Text(
                text = if (isSyncing) "Syncing..." else "Telegram Cloud",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}

/**
 * Animated Heart / Star Favorite Button
 */
@Composable
fun Ios26AnimatedHeartButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = iOS26LaserPink
) {
    val haptic = LocalHapticFeedback.current
    val scale = remember { Animatable(1.0f) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.07f))
            .clickable {
                scope.launch {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    scale.animateTo(1.4f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                    scale.animateTo(1.0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = "Favorite",
            tint = if (isFavorite) activeColor else Color.White.copy(alpha = 0.6f),
            modifier = Modifier
                .size(20.dp)
                .scale(scale.value)
        )
    }
}
