package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspNative
import com.example.model.WaveformDetailLevel
import com.example.ui.theme.AppVisualTheme
import com.example.ui.theme.LightGray
import com.example.ui.theme.Pixel16BevelHighlight
import com.example.ui.theme.Pixel16BevelShadow
import com.example.ui.theme.White
import com.example.ui.theme.WhiteStudioBorder
import com.example.ui.theme.WhiteStudioCard
import com.example.ui.theme.WhiteStudioTextPrimary
import com.example.ui.theme.WhiteStudioTextSecondary
import com.example.ui.theme.isPixel16Bit
import com.example.ui.theme.pixelBevelBorder
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class MasteringCueMarker(
    val id: String,
    val name: String,
    val position: Float, // 0.0f..1.0f
    val color: Color
)

private enum class MasterWaveColorMode {
    RGB_PRO,
    AUDACITY
}

/**
 * MasterWaveformDetailPro:
 * Pioneer Rekordbox / Serato-grade 3-Band RGB Waveform + 60 FPS Sample-Level Oscilloscope.
 * - Real C++ 3-band crossover frequency coloring: Red (Bass/Sub), Green/Amber (Mids), Blue/Magenta (Highs/Transients).
 * - Multi-touch pinch-to-zoom (1x down to 256-sample oscilloscope window).
 * - Playhead-locked auto-tracking at 60 FPS via withFrameNanos and zero-allocation JNI buffers.
 */
@Composable
fun MasterWaveformDetailPro(
    progress: Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAudioPicker: (() -> Unit)? = null
) {
    var zoomLevel by remember { mutableFloatStateOf(1.0f) }
    var scrollOffsetRatio by remember { mutableFloatStateOf(0.0f) }
    var autoFollowPlayhead by remember { mutableStateOf(true) }
    val showOverviewStrip = true

    // A-B Loop Region State
    var isLoopActive by remember { mutableStateOf(false) }
    var loopStart by remember { mutableFloatStateOf(0.25f) }
    var loopEnd by remember { mutableFloatStateOf(0.50f) }

    // Cue Markers State
    val cueMarkers = remember { mutableStateListOf<MasteringCueMarker>() }

    var waveColorMode by remember { mutableStateOf(MasterWaveColorMode.RGB_PRO) }
    var audacityScaleMode by remember { mutableStateOf(AudacityWaveformScaleMode.LINEAR) }
    var showClipping by remember { mutableStateOf(true) }

    // Track Metadata & Native Buffers (Pre-allocated once -> 0 GC allocations during 60fps render)
    var totalDurationSec by remember { mutableFloatStateOf(0.0f) }
    var totalFrames by remember { mutableLongStateOf(0L) }
    var sampleRate by remember { mutableIntStateOf(48000) }
    var isDataLoaded by remember { mutableStateOf(false) }

    val detailLevel = AppState.renderSettings.waveformDetailLevel
    val numRgbBuckets = when (detailLevel) {
        WaveformDetailLevel.LOW -> 220
        WaveformDetailLevel.MEDIUM -> 320
        WaveformDetailLevel.HIGH -> 420
        WaveformDetailLevel.ULTRA -> 560
    }
    val overviewBuckets = 240

    val rgbWindowBuffer = remember(numRgbBuckets) { FloatArray(numRgbBuckets * 6) }
    val overviewRgbBuffer = remember { FloatArray(overviewBuckets * 6) }
    val scopeBuffer = remember { FloatArray(4096 * 4) }

    var rgbBucketCount by remember { mutableIntStateOf(0) }
    var overviewCount by remember { mutableIntStateOf(0) }
    var scopeSampleCount by remember { mutableIntStateOf(0) }
    var waveformDrawTick by remember { mutableIntStateOf(0) }

    // Pre-allocated Path objects reused in Canvas
    val gridTrianglePath = remember { Path() }
    val needleTrianglePath = remember { Path() }

    // Live 60 FPS playhead state
    var liveProgress by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    LaunchedEffect(progress, isPlaying) {
        if (!isPlaying) {
            liveProgress = progress.coerceIn(0f, 1f)
        }
    }

    // Dynamic maxZoom ensures max pinch reaches ~256 audio samples (~5.3ms @ 48kHz) regardless of track length
    val maxZoom = remember(totalFrames) {
        if (totalFrames > 0L) (totalFrames.toFloat() / 256f).coerceIn(64f, 150000f) else 512f
    }

    val visibleWindowRatio = (1.0f / zoomLevel).coerceIn(1f / maxZoom, 1.0f)
    val visibleEndRatio = (scrollOffsetRatio + visibleWindowRatio).coerceAtMost(1.0f)
    val visibleSamples = if (totalFrames > 0L) (totalFrames * visibleWindowRatio).toInt().coerceAtLeast(1) else 48000
    // Smooth blend from RGB bar envelope (<= 6000 samples) into pure sample-level oscilloscope (<= 2200 samples)
    val scopeBlend = if (totalFrames > 0L && visibleSamples < 6000) {
        ((6000f - visibleSamples.toFloat()) / 3800f).coerceIn(0f, 1f)
    } else {
        0f
    }
    val isScopeActive = scopeBlend > 0.05f

    // Load track metadata + full overview RGB strip when track/playing changes
    LaunchedEffect(detailLevel, isPlaying, progress == 0f) {
        try {
            val dur = DspNative.getTotalDurationSeconds()
            val frames = DspNative.getTotalAudioFrames()
            val sr = DspNative.getAudioSampleRate().let { if (it > 0) it else 48000 }
            totalDurationSec = if (dur > 0f) dur else 180f
            totalFrames = frames
            sampleRate = sr

            if (frames > 0L) {
                val ov = DspNative.getTrackRgbWaveformWindowInto(0, 0f, 1f, overviewRgbBuffer, overviewBuckets)
                overviewCount = ov
                var hasNonZero = false
                for (i in 0 until ov) {
                    val idx = i * 6
                    if (overviewRgbBuffer[idx + 1] > 0.005f || overviewRgbBuffer[idx + 0] < -0.005f) {
                        hasNonZero = true
                        break
                    }
                }
                isDataLoaded = hasNonZero || ov > 0
                val winGot = DspNative.getTrackRgbWaveformWindowInto(0, scrollOffsetRatio, visibleEndRatio, rgbWindowBuffer, numRgbBuckets)
                rgbBucketCount = winGot
                waveformDrawTick++
            } else {
                isDataLoaded = false
                overviewCount = 0
                rgbBucketCount = 0
            }
        } catch (_: Throwable) {
        }
    }

    // Immediate paused/static refresh on zoom, scroll, or seek
    LaunchedEffect(isDataLoaded, zoomLevel, scrollOffsetRatio, liveProgress, isPlaying, detailLevel) {
        if (!isDataLoaded || isPlaying) return@LaunchedEffect
        val winStart = scrollOffsetRatio.coerceIn(0f, 1f)
        val winEnd = (winStart + visibleWindowRatio).coerceIn(winStart, 1f)
        if (scopeBlend < 0.99f) {
            rgbBucketCount = DspNative.getTrackRgbWaveformWindowInto(0, winStart, winEnd, rgbWindowBuffer, numRgbBuckets)
        }
        if (scopeBlend > 0.01f) {
            val reqSamples = visibleSamples.coerceIn(128, 4096)
            val center = if (autoFollowPlayhead) liveProgress else (winStart + visibleWindowRatio * 0.5f)
            scopeSampleCount = DspNative.getTrackOscilloscopeWindowInto(0, center, reqSamples, scopeBuffer)
        } else {
            scopeSampleCount = 0
        }
        waveformDrawTick++
    }

    // 60 FPS Playhead Tracking & Real-Time Oscilloscope Engine while playing
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentAutoFollow by rememberUpdatedState(autoFollowPlayhead)
    val currentZoom by rememberUpdatedState(zoomLevel)
    val currentScroll by rememberUpdatedState(scrollOffsetRatio)
    val currentLoopActive by rememberUpdatedState(isLoopActive)
    val currentLoopStart by rememberUpdatedState(loopStart)
    val currentLoopEnd by rememberUpdatedState(loopEnd)

    LaunchedEffect(isPlaying, isDataLoaded, numRgbBuckets) {
        if (!isPlaying || !isDataLoaded) return@LaunchedEffect
        var frameTick = 0
        var lastWinStart = -1f
        var lastWinEnd = -1f
        while (isActive) {
            withFrameNanos {
                val nativePos = DspNative.getPlaybackPosition().coerceIn(0f, 1f)
                liveProgress = nativePos

                if (currentLoopActive && currentLoopEnd > currentLoopStart &&
                    (nativePos >= currentLoopEnd || nativePos < currentLoopStart)
                ) {
                    currentOnSeek(currentLoopStart)
                    DspNative.setPlaybackPosition(currentLoopStart)
                    liveProgress = currentLoopStart
                }

                val z = currentZoom
                val win = (1.0f / z).coerceIn(1f / maxZoom, 1.0f)
                if (z > 1.0f && currentAutoFollow) {
                    val targetScroll = (liveProgress - win * 0.5f).coerceIn(0f, (1f - win).coerceAtLeast(0f))
                    scrollOffsetRatio = targetScroll
                }

                val winStart = if (z > 1.0f && currentAutoFollow) {
                    (liveProgress - win * 0.5f).coerceIn(0f, (1f - win).coerceAtLeast(0f))
                } else {
                    currentScroll
                }
                val winEnd = (winStart + win).coerceIn(winStart, 1f)
                val visSamples = if (totalFrames > 0L) (totalFrames * win).toInt().coerceAtLeast(1) else 48000
                val blend = if (totalFrames > 0L && visSamples < 6000) {
                    ((6000f - visSamples.toFloat()) / 3800f).coerceIn(0f, 1f)
                } else {
                    0f
                }

                if (blend < 0.99f) {
                    val windowChanged = abs(winStart - lastWinStart) > 0.00005f || abs(winEnd - lastWinEnd) > 0.00005f
                    if (windowChanged || rgbBucketCount == 0 || (frameTick and 7) == 0) {
                        rgbBucketCount = DspNative.getTrackRgbWaveformWindowInto(0, winStart, winEnd, rgbWindowBuffer, numRgbBuckets)
                        lastWinStart = winStart
                        lastWinEnd = winEnd
                    }
                }
                if (blend > 0.01f) {
                    val reqSamples = visSamples.coerceIn(128, 4096)
                    val center = if (currentAutoFollow) liveProgress else (winStart + win * 0.5f)
                    scopeSampleCount = DspNative.getTrackOscilloscopeWindowInto(0, center, reqSamples, scopeBuffer)
                } else {
                    scopeSampleCount = 0
                }
                waveformDrawTick++
                frameTick++
            }
        }
    }

    val currentSeconds = liveProgress * totalDurationSec
    val themeColor = AppState.invertedAccentColor
    val isPixelArt = isPixel16Bit()
    val isWhiteTheme = AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO

    val surfaceBg = when {
        isPixelArt -> Color(0xFF141828)
        isWhiteTheme -> WhiteStudioCard
        else -> Color(0xFF0B0D13)
    }
    val surfaceBorder = when {
        isWhiteTheme -> WhiteStudioBorder
        else -> Color(0xFF1E2533)
    }
    val headerTitleColor = if (isWhiteTheme && !isPixelArt) WhiteStudioTextPrimary else White
    val headerSecondaryColor = if (isWhiteTheme && !isPixelArt) WhiteStudioTextSecondary else LightGray
    val chipBg = if (isWhiteTheme && !isPixelArt) Color(0xFFF1F5F9) else Color(0xFF141824)
    val chipBorder = if (isWhiteTheme && !isPixelArt) Color(0xFFCBD5E1) else Color(0xFF263345)
    val chipRadius = if (isPixelArt) 0.dp else 8.dp

    // Latest gesture state refs so pointerInput never restarts mid-pinch
    val latestProgress by rememberUpdatedState(liveProgress)
    val latestVisibleSamples by rememberUpdatedState(visibleSamples)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp))
            .then(
                if (isPixelArt) {
                    Modifier.pixelBevelBorder(
                        highlightColor = Pixel16BevelHighlight,
                        shadowColor = Pixel16BevelShadow,
                        borderWidth = 2.dp
                    )
                } else {
                    Modifier
                }
            ),
        color = surfaceBg,
        border = if (isPixelArt) null else BorderStroke(1.dp, surfaceBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(if (isPixelArt) RoundedCornerShape(0.dp) else CircleShape)
                            .background(if (isPlaying) Color(0xFF22C55E) else themeColor)
                    )
                    Text(
                        text = if (isPixelArt) "[RGB WAVE 16-BIT]" else "WAVEFORM DETAIL PRO",
                        color = headerTitleColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (isPixelArt) FontFamily.Monospace else null,
                        letterSpacing = 0.4.sp
                    )

                    // Zoom / Oscilloscope Status Badge
                    val zoomLabel = if (isScopeActive) {
                        val msWin = (visibleSamples.toFloat() / sampleRate.toFloat()) * 1000f
                        "SCOPE ${String.format(java.util.Locale.US, "%.1f", msWin)}ms"
                    } else if (zoomLevel >= 100f) {
                        "${zoomLevel.roundToInt()}x"
                    } else {
                        "${(zoomLevel * 10f).roundToInt() / 10f}x"
                    }
                    Surface(
                        shape = RoundedCornerShape(chipRadius),
                        color = if (isScopeActive) Color(0xFFEF4444).copy(alpha = 0.16f) else chipBg,
                        border = BorderStroke(
                            0.6.dp,
                            if (isScopeActive) Color(0xFFEF4444).copy(alpha = 0.7f) else chipBorder
                        )
                    ) {
                        Text(
                            text = zoomLabel,
                            color = if (isScopeActive) Color(0xFFEF4444) else themeColor,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    // Color Mode Toggle: RGB PRO (Rekordbox/Serato) vs AUD (Audacity)
                    Surface(
                        shape = RoundedCornerShape(chipRadius),
                        color = if (waveColorMode == MasterWaveColorMode.RGB_PRO) {
                            Color(0xFF38BDF8).copy(alpha = 0.15f)
                        } else {
                            chipBg
                        },
                        border = BorderStroke(
                            0.6.dp,
                            if (waveColorMode == MasterWaveColorMode.RGB_PRO) Color(0xFF38BDF8).copy(alpha = 0.7f) else chipBorder
                        ),
                        modifier = Modifier
                            .testTag("master_wave_mode_chip")
                            .clickable {
                                waveColorMode = if (waveColorMode == MasterWaveColorMode.RGB_PRO) {
                                    MasterWaveColorMode.AUDACITY
                                } else {
                                    MasterWaveColorMode.RGB_PRO
                                }
                            }
                    ) {
                        Text(
                            text = if (waveColorMode == MasterWaveColorMode.RGB_PRO) "RGB" else "AUD",
                            color = if (waveColorMode == MasterWaveColorMode.RGB_PRO) Color(0xFF38BDF8) else headerSecondaryColor,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    // Scale Mode Chip (LIN vs dB)
                    Surface(
                        shape = RoundedCornerShape(chipRadius),
                        color = chipBg,
                        border = BorderStroke(0.6.dp, chipBorder),
                        modifier = Modifier
                            .testTag("master_wave_scale_chip")
                            .clickable {
                                audacityScaleMode = if (audacityScaleMode == AudacityWaveformScaleMode.LINEAR) {
                                    AudacityWaveformScaleMode.DB
                                } else {
                                    AudacityWaveformScaleMode.LINEAR
                                }
                            }
                    ) {
                        Text(
                            text = if (audacityScaleMode == AudacityWaveformScaleMode.LINEAR) "LIN" else "dB",
                            color = if (audacityScaleMode == AudacityWaveformScaleMode.DB) Color(0xFF38BDF8) else headerSecondaryColor,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    // Show Clipping Chip
                    Surface(
                        shape = RoundedCornerShape(chipRadius),
                        color = chipBg,
                        border = BorderStroke(0.6.dp, if (showClipping) Color(0xFFEF4444).copy(alpha = 0.7f) else chipBorder),
                        modifier = Modifier
                            .testTag("master_wave_clip_chip")
                            .clickable { showClipping = !showClipping }
                    ) {
                        Text(
                            text = "CLIP",
                            color = if (showClipping) Color(0xFFEF4444) else headerSecondaryColor.copy(alpha = 0.7f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                // Timecode Readout
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatPreciseTime(currentSeconds),
                        color = headerTitleColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = " / ${formatPreciseTime(totalDurationSec)}",
                        color = headerSecondaryColor,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(Modifier.height(5.dp))

            // OVERVIEW STRIP (Full-track Pioneer-style RGB Frequency Minimap)
            if (showOverviewStrip && overviewCount > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .clip(if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(6.dp))
                        .background(Color(0xFF040508))
                        .border(0.6.dp, Color(0xFF1E2533), if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(6.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val targetRatio = (offset.x / size.width).coerceIn(0f, 1f)
                                liveProgress = targetRatio
                                onSeek(targetRatio)
                                DspNative.setPlaybackPosition(targetRatio)
                                if (zoomLevel > 1f) {
                                    scrollOffsetRatio = (targetRatio - visibleWindowRatio * 0.5f)
                                        .coerceIn(0f, (1f - visibleWindowRatio).coerceAtLeast(0f))
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val midY = h * 0.5f
                        val count = overviewCount
                        if (count > 0) {
                            val stepX = w / count.toFloat()
                            for (i in 0 until count) {
                                val idx = i * 6
                                val maxV = overviewRgbBuffer[idx + 1].coerceIn(0f, 1f)
                                val minV = overviewRgbBuffer[idx + 0].coerceIn(-1f, 0f)
                                val topY = midY - maxV * (h * 0.44f)
                                val botY = midY - minV * (h * 0.44f)
                                val col = if (waveColorMode == MasterWaveColorMode.RGB_PRO) {
                                    Color(
                                        red = overviewRgbBuffer[idx + 3].coerceIn(0f, 1f),
                                        green = overviewRgbBuffer[idx + 4].coerceIn(0f, 1f),
                                        blue = overviewRgbBuffer[idx + 5].coerceIn(0f, 1f),
                                        alpha = 0.9f
                                    )
                                } else {
                                    Color(0xFF38BDF8).copy(alpha = 0.7f)
                                }
                                drawLine(
                                    color = col,
                                    start = Offset(i * stepX, topY),
                                    end = Offset(i * stepX, botY),
                                    strokeWidth = max(1.2f, stepX * 0.9f)
                                )
                            }
                        }

                        if (isLoopActive && loopEnd > loopStart) {
                            val loopStartX = loopStart * w
                            val loopWidth = (loopEnd - loopStart) * w
                            drawRect(
                                color = Color(0xFFF59E0B).copy(alpha = 0.22f),
                                topLeft = Offset(loopStartX, 0f),
                                size = Size(loopWidth, h)
                            )
                        }

                        // Viewport frame
                        val viewX = scrollOffsetRatio * w
                        val viewW = (visibleWindowRatio * w).coerceIn(2f, w - viewX)
                        drawRect(
                            color = Color.White.copy(alpha = 0.12f),
                            topLeft = Offset(viewX, 0f),
                            size = Size(viewW, h)
                        )
                        drawRect(
                            color = Color.White.copy(alpha = 0.7f),
                            topLeft = Offset(viewX, 0f),
                            size = Size(viewW, h),
                            style = Stroke(width = 1f)
                        )

                        // Playhead needle in overview
                        val needleX = liveProgress.coerceIn(0f, 1f) * w
                        drawLine(
                            color = Color(0xFFEF4444),
                            start = Offset(needleX, 0f),
                            end = Offset(needleX, h),
                            strokeWidth = 1.8f
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
            }

            // MAIN INTERACTIVE PINCH-TO-ZOOM RGB WAVEFORM & 60 FPS OSCILLOSCOPE CANVAS
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .clip(if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(10.dp))
                    .background(if (isPixelArt) Color(0xFF0A0D18) else Color(0xFF030407))
                    .then(
                        if (isPixelArt) {
                            Modifier.pixelBevelBorder(
                                highlightColor = Pixel16BevelHighlight,
                                shadowColor = Pixel16BevelShadow,
                                borderWidth = 1.5.dp
                            )
                        } else {
                            Modifier.border(1.dp, Color(0xFF1E2535), RoundedCornerShape(10.dp))
                        }
                    )
                    .pointerInput(isDataLoaded, maxZoom) {
                        if (!isDataLoaded) return@pointerInput
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            var isMultiTouch = false
                            var totalMovement = 0f
                            var isPanning = false
                            val startedInTopRuler = firstDown.position.y < 22.dp.toPx()

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) {
                                    // Finger lifted: if single tap without drag -> seek!
                                    if (!isMultiTouch && totalMovement < touchSlop) {
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val localRatio = (firstDown.position.x / w).coerceIn(0f, 1f)
                                        val curWin = (1.0f / currentZoom).coerceIn(1f / maxZoom, 1.0f)
                                        val targetPos = (currentScroll + localRatio * curWin).coerceIn(0f, 1f)
                                        liveProgress = targetPos
                                        currentOnSeek(targetPos)
                                        DspNative.setPlaybackPosition(targetPos)
                                        if (currentAutoFollow && currentZoom > 1.0f) {
                                            scrollOffsetRatio = (targetPos - curWin * 0.5f)
                                                .coerceIn(0f, (1f - curWin).coerceAtLeast(0f))
                                        }
                                    }
                                    break
                                }

                                if (pressedCount >= 2) {
                                    isMultiTouch = true
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)

                                    if (abs(zoomChange - 1f) > 0.002f || abs(panChange.x) > 0.5f) {
                                        val oldZoom = currentZoom
                                        val oldWin = (1.0f / oldZoom).coerceIn(1f / maxZoom, 1.0f)
                                        val newZoom = (oldZoom * zoomChange).coerceIn(1.0f, maxZoom)
                                        val newWin = (1.0f / newZoom).coerceIn(1f / maxZoom, 1.0f)

                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val anchorScreenRatio = if (currentAutoFollow) {
                                            0.5f
                                        } else {
                                            (centroid.x / w).coerceIn(0f, 1f)
                                        }
                                        val anchorTrackPos = if (currentAutoFollow) {
                                            latestProgress
                                        } else {
                                            (currentScroll + anchorScreenRatio * oldWin).coerceIn(0f, 1f)
                                        }
                                        val panShift = if (currentAutoFollow) 0f else (-panChange.x / w) * newWin
                                        val nextScroll = (anchorTrackPos - anchorScreenRatio * newWin + panShift)
                                            .coerceIn(0f, (1f - newWin).coerceAtLeast(0f))

                                        zoomLevel = newZoom
                                        scrollOffsetRatio = nextScroll

                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                } else if (!isMultiTouch) {
                                    val change = event.changes.first()
                                    val delta = change.position - change.previousPosition
                                    totalMovement += abs(delta.x) + abs(delta.y)
                                    if (totalMovement > touchSlop) {
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val curWin = (1.0f / currentZoom).coerceIn(1f / maxZoom, 1.0f)
                                        if (currentZoom > 1.0f && (startedInTopRuler || !currentAutoFollow)) {
                                            isPanning = true
                                            val deltaRatio = (-delta.x / w) * curWin
                                            scrollOffsetRatio = (currentScroll + deltaRatio)
                                                .coerceIn(0f, (1f - curWin).coerceAtLeast(0f))
                                        } else if (!isPanning) {
                                            val localRatio = (change.position.x / w).coerceIn(0f, 1f)
                                            val targetPos = (currentScroll + localRatio * curWin).coerceIn(0f, 1f)
                                            liveProgress = targetPos
                                            currentOnSeek(targetPos)
                                            DspNative.setPlaybackPosition(targetPos)
                                            if (currentAutoFollow && currentZoom > 1.0f) {
                                                scrollOffsetRatio = (targetPos - curWin * 0.5f)
                                                    .coerceIn(0f, (1f - curWin).coerceAtLeast(0f))
                                            }
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }
                    }
            ) {
                if (!isDataLoaded) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = "Sem áudio carregado",
                            tint = Color(0xFF475569),
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Nenhum arquivo de áudio carregado",
                            color = LightGray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (onOpenAudioPicker != null) {
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = onOpenAudioPicker,
                                colors = ButtonDefaults.buttonColors(containerColor = themeColor),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Carregar Faixa", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Read draw tick so Canvas invalidates cleanly at 60 FPS without recreating Path objects
                        @Suppress("UNUSED_VARIABLE")
                        val tick = waveformDrawTick
                        val w = size.width
                        val h = size.height
                        val padY = 8.dp.toPx()
                        val waveTop = padY
                        val waveBot = h - padY
                        val waveH = max(1f, waveBot - waveTop)
                        val midY = waveTop + waveH * 0.5f
                        val maxAmpH = waveH * 0.46f

                        // 1. Subtle Graticule & Zero-Crossing Center Line
                        drawLine(
                            color = Color(0xFF1E2636),
                            start = Offset(0f, midY),
                            end = Offset(w, midY),
                            strokeWidth = 1f
                        )
                        drawLine(
                            color = Color(0xFF101520),
                            start = Offset(0f, midY - maxAmpH * 0.5f),
                            end = Offset(w, midY - maxAmpH * 0.5f),
                            strokeWidth = 0.6f
                        )
                        drawLine(
                            color = Color(0xFF101520),
                            start = Offset(0f, midY + maxAmpH * 0.5f),
                            end = Offset(w, midY + maxAmpH * 0.5f),
                            strokeWidth = 0.6f
                        )

                        // 2. Beat / Time Grid Hairlines with Top & Bottom Gray Inward Triangles (Rekordbox-style)
                        val windowStartSec = scrollOffsetRatio * totalDurationSec
                        val windowDurationSec = max(0.001f, visibleWindowRatio * totalDurationSec)
                        val timeStepSec = when {
                            windowDurationSec <= 0.02f -> 0.002f
                            windowDurationSec <= 0.08f -> 0.01f
                            windowDurationSec <= 0.35f -> 0.05f
                            windowDurationSec <= 1.5f -> 0.25f
                            windowDurationSec <= 5f -> 0.5f
                            windowDurationSec <= 15f -> 1.0f
                            windowDurationSec <= 35f -> 2.5f
                            windowDurationSec <= 90f -> 5.0f
                            else -> 15.0f
                        }
                        val firstTickIndex = kotlin.math.ceil((windowStartSec / timeStepSec).toDouble()).toInt()
                        val lastTickIndex = kotlin.math.floor(((windowStartSec + windowDurationSec) / timeStepSec).toDouble()).toInt()
                        val triHalf = 3.dp.toPx()
                        val triH = 4.5.dp.toPx()
                        val maxGridLines = 18
                        val gridStep = max(1, (lastTickIndex - firstTickIndex) / maxGridLines)

                        for (ti in firstTickIndex..lastTickIndex step gridStep) {
                            val tickTime = ti * timeStepSec
                            val gx = ((tickTime - windowStartSec) / windowDurationSec) * w
                            if (gx in 1f..(w - 1f)) {
                                drawLine(
                                    color = Color(0xFF3E4758).copy(alpha = 0.45f),
                                    start = Offset(gx, 0f),
                                    end = Offset(gx, h),
                                    strokeWidth = 0.8f
                                )
                                // Top gray inward triangle
                                gridTrianglePath.reset()
                                gridTrianglePath.moveTo(gx - triHalf, 0f)
                                gridTrianglePath.lineTo(gx + triHalf, 0f)
                                gridTrianglePath.lineTo(gx, triH)
                                gridTrianglePath.close()
                                drawPath(gridTrianglePath, color = Color(0xFF6B7280))

                                // Bottom gray inward triangle
                                gridTrianglePath.reset()
                                gridTrianglePath.moveTo(gx - triHalf, h)
                                gridTrianglePath.lineTo(gx + triHalf, h)
                                gridTrianglePath.lineTo(gx, h - triH)
                                gridTrianglePath.close()
                                drawPath(gridTrianglePath, color = Color(0xFF6B7280))
                            }
                        }

                        // 3. A-B Loop Highlight
                        if (isLoopActive && loopEnd > loopStart) {
                            val lStartX = (((loopStart - scrollOffsetRatio) / visibleWindowRatio) * w).coerceIn(0f, w)
                            val lEndX = (((loopEnd - scrollOffsetRatio) / visibleWindowRatio) * w).coerceIn(0f, w)
                            if (lEndX > lStartX) {
                                drawRect(
                                    color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                                    topLeft = Offset(lStartX, waveTop),
                                    size = Size(lEndX - lStartX, waveH)
                                )
                                drawLine(Color(0xFFF59E0B), Offset(lStartX, waveTop), Offset(lStartX, waveBot), strokeWidth = 1.4f)
                                drawLine(Color(0xFFF59E0B), Offset(lEndX, waveTop), Offset(lEndX, waveBot), strokeWidth = 1.4f)
                            }
                        }

                        // 4. RGB 3-Band Waveform Envelope Layer (fades smoothly out above ~3000 visible samples)
                        val waveLayerAlpha = (1.0f - scopeBlend).coerceIn(0f, 1f)
                        if (waveLayerAlpha > 0.01f && rgbBucketCount > 0) {
                            val stepX = w / rgbBucketCount.toFloat()
                            val strokeW = max(1.1f, stepX * 0.92f)
                            val capStyle = if (isPixelArt) StrokeCap.Square else StrokeCap.Butt

                            for (b in 0 until rgbBucketCount) {
                                val idx = b * 6
                                val rawMin = rgbWindowBuffer[idx + 0].coerceIn(-1f, 0f)
                                val rawMax = rgbWindowBuffer[idx + 1].coerceIn(0f, 1f)
                                val rawRms = rgbWindowBuffer[idx + 2].coerceIn(0f, 1f)

                                val maxV = if (audacityScaleMode == AudacityWaveformScaleMode.DB) {
                                    if (rawMax > 0.001f) ((20f * log10(rawMax) + 60f) / 60f).coerceIn(0f, 1f) else 0f
                                } else {
                                    rawMax
                                }
                                val minV = if (audacityScaleMode == AudacityWaveformScaleMode.DB) {
                                    if (abs(rawMin) > 0.001f) -((20f * log10(abs(rawMin)) + 60f) / 60f).coerceIn(0f, 1f) else 0f
                                } else {
                                    rawMin
                                }
                                val rmsV = if (audacityScaleMode == AudacityWaveformScaleMode.DB) {
                                    if (rawRms > 0.001f) ((20f * log10(rawRms) + 60f) / 60f).coerceIn(0f, 1f) else 0f
                                } else {
                                    rawRms
                                }

                                val x = b * stepX + stepX * 0.5f
                                val topY = midY - maxV * maxAmpH
                                val botY = midY - minV * maxAmpH

                                val bucketPos = scrollOffsetRatio + ((b + 0.5f) / rgbBucketCount.toFloat()) * visibleWindowRatio
                                val isPlayed = bucketPos <= liveProgress
                                val playedGain = if (isPlayed) 1.0f else 0.88f

                                val rCol: Float
                                val gCol: Float
                                val bCol: Float
                                if (waveColorMode == MasterWaveColorMode.RGB_PRO) {
                                    rCol = rgbWindowBuffer[idx + 3].coerceIn(0f, 1f)
                                    gCol = rgbWindowBuffer[idx + 4].coerceIn(0f, 1f)
                                    bCol = rgbWindowBuffer[idx + 5].coerceIn(0f, 1f)
                                } else {
                                    if (isPlayed) {
                                        rCol = 0.16f; gCol = 0.48f; bCol = 1.0f
                                    } else {
                                        rCol = 0.16f; gCol = 0.24f; bCol = 0.36f
                                    }
                                }

                                val outerColor = Color(
                                    red = rCol,
                                    green = gCol,
                                    blue = bCol,
                                    alpha = playedGain * waveLayerAlpha
                                )
                                drawLine(
                                    color = outerColor,
                                    start = Offset(x, topY),
                                    end = Offset(x, botY),
                                    strokeWidth = strokeW,
                                    cap = capStyle
                                )

                                // Luminous Inner RMS Spine (characteristic Pioneer Rekordbox/Serato core density)
                                if (rmsV > 0.01f) {
                                    val coreH = rmsV * maxAmpH * 0.85f
                                    val coreColor = Color(
                                        red = min(1f, rCol * 1.25f + 0.14f),
                                        green = min(1f, gCol * 1.25f + 0.14f),
                                        blue = min(1f, bCol * 1.25f + 0.14f),
                                        alpha = 0.72f * playedGain * waveLayerAlpha
                                    )
                                    drawLine(
                                        color = coreColor,
                                        start = Offset(x, midY - coreH),
                                        end = Offset(x, midY + coreH),
                                        strokeWidth = max(1f, strokeW * 0.78f),
                                        cap = capStyle
                                    )
                                }

                                // Clipping indicator
                                if (showClipping && (rawMax >= 0.985f || abs(rawMin) >= 0.985f)) {
                                    drawLine(
                                        color = Color(0xFFFF1744).copy(alpha = 0.85f * waveLayerAlpha),
                                        start = Offset(x, waveTop),
                                        end = Offset(x, waveBot),
                                        strokeWidth = max(1.4f, strokeW)
                                    )
                                }
                            }
                        }

                        // 5. Sample-Level 60 FPS RGB Oscilloscope Layer (crossfades in smoothly at max zoom)
                        if (scopeBlend > 0.01f && scopeSampleCount >= 2) {
                            val stride = max(1, scopeSampleCount / 220)
                            var prevX = 0f
                            var prevY = midY
                            var hasPrev = false

                            var s = 0
                            while (s < scopeSampleCount) {
                                val idx = s * 4
                                val sampleVal = scopeBuffer[idx + 0].coerceIn(-1f, 1f)
                                val scaledS = if (audacityScaleMode == AudacityWaveformScaleMode.DB) {
                                    val mag = abs(sampleVal)
                                    val dbMag = if (mag > 0.001f) ((20f * log10(mag) + 60f) / 60f).coerceIn(0f, 1f) else 0f
                                    if (sampleVal >= 0f) dbMag else -dbMag
                                } else {
                                    sampleVal
                                }
                                val x = (s.toFloat() / (scopeSampleCount - 1).toFloat()) * w
                                val y = midY - scaledS * maxAmpH

                                val rCol: Float
                                val gCol: Float
                                val bCol: Float
                                if (waveColorMode == MasterWaveColorMode.RGB_PRO) {
                                    rCol = scopeBuffer[idx + 1].coerceIn(0f, 1f)
                                    gCol = scopeBuffer[idx + 2].coerceIn(0f, 1f)
                                    bCol = scopeBuffer[idx + 3].coerceIn(0f, 1f)
                                } else {
                                    rCol = 0.22f; gCol = 0.74f; bCol = 0.97f
                                }

                                val segColor = Color(rCol, gCol, bCol, alpha = scopeBlend)

                                // Subtle vertical fill stem linking wave energy to center DC line
                                drawLine(
                                    color = segColor.copy(alpha = 0.16f * scopeBlend),
                                    start = Offset(x, midY),
                                    end = Offset(x, y),
                                    strokeWidth = max(1.2f, w / 220f)
                                )

                                if (hasPrev) {
                                    // Soft glow pass
                                    drawLine(
                                        color = segColor.copy(alpha = 0.26f * scopeBlend),
                                        start = Offset(prevX, prevY),
                                        end = Offset(x, y),
                                        strokeWidth = 5.5f,
                                        cap = StrokeCap.Round
                                    )
                                    // Razor-sharp 60 FPS primary oscilloscope trace
                                    drawLine(
                                        color = Color(
                                            red = min(1f, rCol * 1.15f + 0.1f),
                                            green = min(1f, gCol * 1.15f + 0.1f),
                                            blue = min(1f, bCol * 1.15f + 0.1f),
                                            alpha = scopeBlend
                                        ),
                                        start = Offset(prevX, prevY),
                                        end = Offset(x, y),
                                        strokeWidth = 2.4f,
                                        cap = StrokeCap.Round
                                    )
                                }
                                prevX = x
                                prevY = y
                                hasPrev = true
                                s += stride
                            }
                        }

                        // 6. Cue Markers
                        cueMarkers.forEach { marker ->
                            val markerScreenRatio = (marker.position - scrollOffsetRatio) / visibleWindowRatio
                            if (markerScreenRatio in 0f..1f) {
                                val mx = markerScreenRatio * w
                                drawLine(
                                    color = marker.color,
                                    start = Offset(mx, 0f),
                                    end = Offset(mx, h),
                                    strokeWidth = 1.4f
                                )
                                drawCircle(
                                    color = marker.color,
                                    radius = 3.5.dp.toPx(),
                                    center = Offset(mx, 5.dp.toPx())
                                )
                            }
                        }

                        // 7. Playhead Needle (White Core + Red Top & Bottom Triangles matching reference)
                        val needleScreenRatio = if (isScopeActive && autoFollowPlayhead) {
                            0.5f
                        } else {
                            (liveProgress - scrollOffsetRatio) / visibleWindowRatio
                        }
                        if (needleScreenRatio in 0f..1f) {
                            val nx = needleScreenRatio * w
                            // Dark outline for high visibility over white/magenta peaks
                            drawLine(
                                color = Color.Black.copy(alpha = 0.55f),
                                start = Offset(nx, 0f),
                                end = Offset(nx, h),
                                strokeWidth = 4.4f
                            )
                            // Bright crisp white playhead line
                            drawLine(
                                color = Color.White,
                                start = Offset(nx, 0f),
                                end = Offset(nx, h),
                                strokeWidth = 2.2f
                            )

                            val pTriHalf = 4.5.dp.toPx()
                            val pTriH = 6.dp.toPx()
                            // Red downward triangle at top
                            needleTrianglePath.reset()
                            needleTrianglePath.moveTo(nx - pTriHalf, 0f)
                            needleTrianglePath.lineTo(nx + pTriHalf, 0f)
                            needleTrianglePath.lineTo(nx, pTriH)
                            needleTrianglePath.close()
                            drawPath(needleTrianglePath, color = Color(0xFFEF4444))

                            // Red upward triangle at bottom
                            needleTrianglePath.reset()
                            needleTrianglePath.moveTo(nx - pTriHalf, h)
                            needleTrianglePath.lineTo(nx + pTriHalf, h)
                            needleTrianglePath.lineTo(nx, h - pTriH)
                            needleTrianglePath.close()
                            drawPath(needleTrianglePath, color = Color(0xFFEF4444))
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // BOTTOM CONTROL STRIP: Zoom Presets (including SCOPE), Follow Lock, Jump, Loop & Cue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val zoomPresets = listOf(
                    1.0f to "1x FIT",
                    4.0f to "4x",
                    16.0f to "16x",
                    64.0f to "64x",
                    maxZoom to "SCOPE"
                )
                zoomPresets.forEach { (level, label) ->
                    val isSelected = if (label == "SCOPE") {
                        isScopeActive
                    } else {
                        abs(zoomLevel - level) < level * 0.25f && !isScopeActive
                    }
                    Surface(
                        onClick = {
                            zoomLevel = level
                            if (level <= 1.01f) {
                                scrollOffsetRatio = 0.0f
                            } else {
                                val window = (1.0f / level).coerceIn(1f / maxZoom, 1.0f)
                                scrollOffsetRatio = (liveProgress - window * 0.5f)
                                    .coerceIn(0f, (1f - window).coerceAtLeast(0f))
                            }
                        },
                        shape = RoundedCornerShape(chipRadius),
                        color = if (isSelected) themeColor.copy(alpha = 0.22f) else chipBg,
                        border = BorderStroke(0.6.dp, if (isSelected) themeColor else chipBorder),
                        modifier = Modifier
                            .then(if (label == "SCOPE") Modifier.testTag("master_wave_scope_btn") else Modifier)
                            .height(26.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) themeColor else headerSecondaryColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }

                // Auto-Follow Playhead Lock Toggle
                Surface(
                    onClick = { autoFollowPlayhead = !autoFollowPlayhead },
                    shape = RoundedCornerShape(chipRadius),
                    color = if (autoFollowPlayhead) Color(0xFF38BDF8).copy(alpha = 0.18f) else chipBg,
                    border = BorderStroke(
                        0.6.dp,
                        if (autoFollowPlayhead) Color(0xFF38BDF8) else chipBorder
                    ),
                    modifier = Modifier
                        .testTag("master_wave_follow_chip")
                        .height(26.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.TrackChanges,
                            contentDescription = "Seguir agulha",
                            tint = if (autoFollowPlayhead) Color(0xFF38BDF8) else headerSecondaryColor,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (autoFollowPlayhead) "FOLLOW ON" else "FOLLOW",
                            color = if (autoFollowPlayhead) Color(0xFF38BDF8) else headerSecondaryColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Step Jump Buttons
                val safeDur = totalDurationSec.coerceAtLeast(1f)
                listOf(-5f to "-5s", -1f to "-1s", 1f to "+1s", 5f to "+5s").forEach { (deltaSec, label) ->
                    Surface(
                        onClick = {
                            val newPos = (liveProgress + deltaSec / safeDur).coerceIn(0f, 1f)
                            liveProgress = newPos
                            onSeek(newPos)
                            DspNative.setPlaybackPosition(newPos)
                            if (autoFollowPlayhead && zoomLevel > 1f) {
                                scrollOffsetRatio = (newPos - visibleWindowRatio * 0.5f)
                                    .coerceIn(0f, (1f - visibleWindowRatio).coerceAtLeast(0f))
                            }
                        },
                        shape = RoundedCornerShape(chipRadius),
                        color = chipBg,
                        border = BorderStroke(0.6.dp, chipBorder),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Text(
                            text = label,
                            color = headerSecondaryColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }

                // A-B Loop Toggle
                Surface(
                    onClick = {
                        if (!isLoopActive) {
                            loopStart = liveProgress
                            loopEnd = (liveProgress + 0.15f).coerceAtMost(1.0f)
                            isLoopActive = true
                        } else {
                            isLoopActive = false
                        }
                    },
                    shape = RoundedCornerShape(chipRadius),
                    color = if (isLoopActive) Color(0xFFF59E0B).copy(alpha = 0.22f) else chipBg,
                    border = BorderStroke(0.6.dp, if (isLoopActive) Color(0xFFF59E0B) else chipBorder),
                    modifier = Modifier.height(26.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Repeat,
                            contentDescription = "Loop A-B",
                            tint = if (isLoopActive) Color(0xFFF59E0B) else headerSecondaryColor,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (isLoopActive) "LOOP A-B" else "LOOP",
                            color = if (isLoopActive) Color(0xFFF59E0B) else headerSecondaryColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isLoopActive) {
                    Surface(
                        onClick = { loopStart = liveProgress },
                        shape = RoundedCornerShape(chipRadius),
                        color = chipBg,
                        border = BorderStroke(0.6.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                        modifier = Modifier.height(24.dp)
                    ) {
                        Text("SET A", color = Color(0xFFF59E0B), fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp))
                    }
                    Surface(
                        onClick = { loopEnd = liveProgress },
                        shape = RoundedCornerShape(chipRadius),
                        color = chipBg,
                        border = BorderStroke(0.6.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                        modifier = Modifier.height(24.dp)
                    ) {
                        Text("SET B", color = Color(0xFFF59E0B), fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp))
                    }
                }

                // Drop Cue Marker
                Surface(
                    onClick = {
                        val markerCount = cueMarkers.size + 1
                        val colors = listOf(Color(0xFF38BDF8), Color(0xFFE11D48), Color(0xFFF59E0B), Color(0xFF22C55E), Color(0xFFA78BFA))
                        cueMarkers.add(
                            MasteringCueMarker(
                                id = "cue_${System.currentTimeMillis()}",
                                name = "M$markerCount",
                                position = liveProgress,
                                color = colors[(markerCount - 1) % colors.size]
                            )
                        )
                    },
                    shape = RoundedCornerShape(chipRadius),
                    color = chipBg,
                    border = BorderStroke(0.6.dp, chipBorder),
                    modifier = Modifier.height(26.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.BookmarkAdd,
                            contentDescription = "Adicionar Cue",
                            tint = Color(0xFF22C55E),
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text("+CUE", color = Color(0xFF22C55E), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                cueMarkers.forEach { marker ->
                    Surface(
                        onClick = {
                            liveProgress = marker.position
                            onSeek(marker.position)
                            DspNative.setPlaybackPosition(marker.position)
                            if (autoFollowPlayhead && zoomLevel > 1f) {
                                scrollOffsetRatio = (marker.position - visibleWindowRatio * 0.5f)
                                    .coerceIn(0f, (1f - visibleWindowRatio).coerceAtLeast(0f))
                            }
                        },
                        shape = RoundedCornerShape(chipRadius),
                        color = marker.color.copy(alpha = 0.18f),
                        border = BorderStroke(0.6.dp, marker.color),
                        modifier = Modifier.height(24.dp)
                    ) {
                        Text(
                            text = marker.name,
                            color = marker.color,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp)
                        )
                    }
                }

                if (cueMarkers.isNotEmpty()) {
                    IconButton(
                        onClick = { cueMarkers.clear() },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = "Limpar Cues", tint = Color(0xFFEF4444), modifier = Modifier.size(12.dp))
                    }
                }
            }
        }
    }
}

private fun formatPreciseTime(seconds: Float): String {
    if (seconds <= 0f || seconds.isNaN() || seconds.isInfinite()) return "00:00.0"
    val totalSec = seconds.toInt()
    val mins = totalSec / 60
    val secs = totalSec % 60
    val millis = ((seconds - totalSec) * 10).toInt()
    return String.format(java.util.Locale.US, "%02d:%02d.%01d", mins, secs, millis)
}
