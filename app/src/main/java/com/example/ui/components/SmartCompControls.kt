package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspNative
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

/**
 * MODULE: Smart Comp (ID: 21)
 *
 * 100% Automatic Musical Compressor & Dynamic Color Processor:
 * - Sem controles manuais de ataque e release (adaptação contínua automática).
 * - Detector híbrido Pico + RMS com medição de fator de crista.
 * - Saturação estilo válvula + fita proporcional à redução de ganho.
 * - Sidechain com HPF (20..300Hz), LPF (2k..22kHz) e filtro Focus peaking.
 * - Modos Fullband e Multiband (crossover Linkwitz-Riley).
 * - Knobs grandes táteis (>=64dp) com arrasto vertical, duplo toque para resetar,
 *   toque longo para ajuste fino e feedback tátil.
 */
@Composable
fun SmartCompControls(
    module: com.example.DspModuleState? = null,
    occurrenceIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: occurrenceIndex
    val isInstance = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)

    var currentAmount by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("amount") ?: AppState.smartCompAmount)
    }
    var currentDrive by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("drive") ?: AppState.smartCompDrive)
    }
    var currentMix by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("mix") ?: AppState.smartCompMix)
    }
    var currentHpf by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("hpf") ?: AppState.smartCompHpf)
    }
    var currentLpf by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("lpf") ?: AppState.smartCompLpf)
    }
    var currentFocusFreq by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("focusFreq") ?: AppState.smartCompFocusFreq)
    }
    var currentFocusGain by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("focusGain") ?: AppState.smartCompFocusGain)
    }
    var currentMode by remember(stateKey) {
        mutableIntStateOf((module?.params?.get("mode") ?: AppState.smartCompMode.toFloat()).toInt())
    }
    var currentBypassed by remember(stateKey, module?.bypassed) {
        mutableStateOf(module?.bypassed ?: AppState.smartCompBypass)
    }

    // Telemetry data: [0]=inLevelDb, [1]=outLevelDb, [2]=grDb, [3]=crestDb
    var currentInDb by remember(stateKey) { mutableFloatStateOf(-60f) }
    var currentOutDb by remember(stateKey) { mutableFloatStateOf(-60f) }
    var currentGrDb by remember(stateKey) { mutableFloatStateOf(0f) }
    var currentCrestDb by remember(stateKey) { mutableFloatStateOf(0f) }

    fun syncAllParams() {
        if (!DspNative.isNativeLoaded) return
        try {
            if (isInstance) {
                DspNative.setModuleInstanceBypass(21, slotId, currentBypassed)
                DspNative.setSmartCompInstanceParams(
                    slotId,
                    bypass = currentBypassed,
                    amount = currentAmount,
                    drive = currentDrive,
                    mix = currentMix,
                    hpf = currentHpf,
                    lpf = currentLpf,
                    focusFreq = currentFocusFreq,
                    focusGain = currentFocusGain,
                    mode = currentMode
                )
            } else {
                DspNative.setSmartCompBypass(currentBypassed)
                DspNative.setSmartCompParams(
                    amount = currentAmount,
                    drive = currentDrive,
                    mix = currentMix,
                    hpf = currentHpf,
                    lpf = currentLpf,
                    focusFreq = currentFocusFreq,
                    focusGain = currentFocusGain,
                    mode = currentMode
                )
            }
        } catch (ignored: Throwable) {}
    }

    // Background Telemetry Reader gated on playback
    LaunchedEffect(stateKey, AppState.isAudioPlaying, currentBypassed) {
        syncAllParams()
        if (!AppState.isAudioPlaying || currentBypassed) {
            currentGrDb = 0f
            return@LaunchedEffect
        }
        val telem = FloatArray(4)
        while (isActive) {
            if (DspNative.isNativeLoaded) {
                try {
                    DspNative.withInstance(21, slotId) {
                        DspNative.getSmartCompTelemetry(telem)
                    }
                    currentInDb = telem[0]
                    currentOutDb = telem[1]
                    currentGrDb = telem[2]
                    currentCrestDb = telem[3]
                } catch (ignored: Throwable) {}
            }
            delay(33)
        }
    }

    val visualTheme = AppState.currentVisualTheme
    val isPixelArt = visualTheme == AppVisualTheme.PIXEL_16BIT
    val primaryCyan = AppState.themeColor
    val accentPink = AppState.invertedAccentColor

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. TOP HEADER STRIP: Title, Mode Toggle, Bypass
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF131722),
            border = BorderStroke(1.dp, if (isPixelArt) Color(0xFF3B4866) else Color(0xFF242C3D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (!currentBypassed) Color(0xFF00FF66) else Color.DarkGray)
                            .border(1.dp, Color.Black, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isInstance) "SMART COMP [SLOT #${slotId + 1}]" else "SMART COMP",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (isPixelArt) FontFamily.Monospace else FontFamily.Default
                        )
                        Text(
                            text = "100% PROGRAM ADAPTIVE COMPRESSOR",
                            color = Color.LightGray.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Mode Toggle (FULL vs MULTI)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF1E2433))
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (currentMode == 0) primaryCyan else Color.Transparent)
                                .clickable {
                                    currentMode = 0
                                    module?.params?.put("mode", 0f)
                                    if (!isInstance) AppState.smartCompMode = 0
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    syncAllParams()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "FULL",
                                color = if (currentMode == 0) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (currentMode == 1) accentPink else Color.Transparent)
                                .clickable {
                                    currentMode = 1
                                    module?.params?.put("mode", 1f)
                                    if (!isInstance) AppState.smartCompMode = 1
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    syncAllParams()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "MULTI",
                                color = if (currentMode == 1) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Bypass Toggle Button
                    Button(
                        onClick = {
                            currentBypassed = !currentBypassed
                            module?.bypassed = currentBypassed
                            if (!isInstance) AppState.smartCompBypass = currentBypassed
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            syncAllParams()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (currentBypassed) Color(0xFF333842) else Color(0xFF00FF66)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = if (currentBypassed) "BYPASS" else "ON",
                            color = if (currentBypassed) Color.White else Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 2. METERS & DYNAMIC CURVE VISUALIZER
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0F131D),
            border = BorderStroke(1.dp, Color(0xFF222938)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "METERS & DYNAMIC CURVE",
                        color = primaryCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        "CREST: ${String.format(java.util.Locale.US, "%.1f dB", currentCrestDb)} (${if (currentCrestDb > 10f) "TRANSIENT" else "SUSTAINED"})",
                        color = Color.LightGray,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Canvas Dynamic Transfer Curve & Meters
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Transfer Curve Box
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF080A10))
                            .border(1.dp, Color(0xFF1D2433), RoundedCornerShape(8.dp))
                    ) {
                        SmartCompTransferCanvas(
                            amount = currentAmount,
                            grDb = currentGrDb,
                            inDb = currentInDb,
                            accentColor = primaryCyan,
                            grColor = accentPink,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Stereo VU & GR Meters Strip
                    Column(
                        modifier = Modifier
                            .width(110.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        MeterBar(label = "IN", valueDb = currentInDb, minDb = -48f, maxDb = 3f, barColor = primaryCyan)
                        MeterBar(label = "GR", valueDb = -abs(currentGrDb), minDb = -12f, maxDb = 0f, barColor = accentPink, isGr = true)
                        MeterBar(label = "OUT", valueDb = currentOutDb, minDb = -48f, maxDb = 3f, barColor = Color(0xFF00FF66))
                    }
                }
            }
        }

        // 3. MAIN TACTILE KNOBS (Amount, Drive, Focus Freq, Focus Gain)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF131722),
            border = BorderStroke(1.dp, Color(0xFF242C3D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    "PRIMARY CONTROLS",
                    color = primaryCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // 1. AMOUNT KNOB (0..100%)
                    SmartCompKnob(
                        value = currentAmount,
                        onValueChange = {
                            currentAmount = it
                            module?.params?.put("amount", it)
                            if (!isInstance) AppState.smartCompAmount = it
                            syncAllParams()
                        },
                        defaultValue = 0.5f,
                        label = "AMOUNT",
                        valueDisplay = "${(currentAmount * 100).roundToInt()}%",
                        color = primaryCyan,
                        size = 72.dp
                    )

                    // 2. DRIVE KNOB (0..100%)
                    SmartCompKnob(
                        value = currentDrive,
                        onValueChange = {
                            currentDrive = it
                            module?.params?.put("drive", it)
                            if (!isInstance) AppState.smartCompDrive = it
                            syncAllParams()
                        },
                        defaultValue = 0.3f,
                        label = "DRIVE",
                        valueDisplay = "${(currentDrive * 100).roundToInt()}%",
                        color = Color(0xFFFF9900),
                        size = 72.dp
                    )

                    // 3. FOCUS FREQ KNOB (100Hz .. 8000Hz)
                    val freqNormalized = log10(currentFocusFreq / 100f) / log10(8000f / 100f)
                    SmartCompKnob(
                        value = freqNormalized.coerceIn(0f, 1f),
                        onValueChange = { norm ->
                            val freq = 100f * 10.0.pow(norm * log10(8000.0 / 100.0)).toFloat()
                            currentFocusFreq = freq
                            module?.params?.put("focusFreq", freq)
                            if (!isInstance) AppState.smartCompFocusFreq = freq
                            syncAllParams()
                        },
                        defaultValue = (log10(1000f / 100f) / log10(8000f / 100f)).toFloat(),
                        label = "FOCUS",
                        valueDisplay = if (currentFocusFreq >= 1000f) "${String.format(java.util.Locale.US, "%.1f", currentFocusFreq / 1000f)}k" else "${currentFocusFreq.roundToInt()}Hz",
                        color = accentPink,
                        size = 72.dp
                    )

                    // 4. FOCUS GAIN KNOB (-12dB .. +12dB)
                    val gainNormalized = (currentFocusGain + 12f) / 24f
                    SmartCompKnob(
                        value = gainNormalized.coerceIn(0f, 1f),
                        onValueChange = { norm ->
                            val gain = (norm * 24f) - 12f
                            currentFocusGain = gain
                            module?.params?.put("focusGain", gain)
                            if (!isInstance) AppState.smartCompFocusGain = gain
                            syncAllParams()
                        },
                        defaultValue = 0.5f,
                        label = "GAIN",
                        valueDisplay = "${if (currentFocusGain > 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", currentFocusGain)}dB",
                        color = Color(0xFFC084FC),
                        size = 72.dp
                    )
                }
            }
        }

        // 4. SIDECHAIN & MIX SLIDERS (HPF, LPF, MIX)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF131722),
            border = BorderStroke(1.dp, Color(0xFF242C3D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "SIDECHAIN FILTERS & PARALLEL MIX",
                    color = primaryCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )

                // HPF Slider (20Hz .. 300Hz)
                SmartCompSliderRow(
                    label = "SIDECHAIN HPF",
                    valueDisplay = "${currentHpf.roundToInt()} Hz",
                    value = (currentHpf - 20f) / 280f,
                    onValueChange = {
                        val h = 20f + it * 280f
                        currentHpf = h
                        module?.params?.put("hpf", h)
                        if (!isInstance) AppState.smartCompHpf = h
                        syncAllParams()
                    },
                    color = primaryCyan
                )

                // LPF Slider (2kHz .. 22kHz)
                SmartCompSliderRow(
                    label = "SIDECHAIN LPF",
                    valueDisplay = "${String.format(java.util.Locale.US, "%.1f", currentLpf / 1000f)} kHz",
                    value = (currentLpf - 2000f) / 20000f,
                    onValueChange = {
                        val l = 2000f + it * 20000f
                        currentLpf = l
                        module?.params?.put("lpf", l)
                        if (!isInstance) AppState.smartCompLpf = l
                        syncAllParams()
                    },
                    color = Color(0xFFF59E0B)
                )

                // Parallel MIX Slider (0% .. 100%)
                SmartCompSliderRow(
                    label = "PARALLEL MIX",
                    valueDisplay = "${(currentMix * 100).roundToInt()}%",
                    value = currentMix,
                    onValueChange = {
                        currentMix = it
                        module?.params?.put("mix", it)
                        if (!isInstance) AppState.smartCompMix = it
                        syncAllParams()
                    },
                    color = Color(0xFF00FF66)
                )
            }
        }
    }
}

/**
 * Large Interactive Tactile Rotary Knob (>= 64dp, vertical drag, double-tap reset, long-press fine adjust)
 */
@Composable
fun SmartCompKnob(
    value: Float, // 0..1
    onValueChange: (Float) -> Unit,
    defaultValue: Float = 0.5f,
    label: String,
    valueDisplay: String,
    color: Color = Color.Cyan,
    size: Dp = 72.dp
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    var isFineMode by remember { mutableStateOf(false) }

    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentDefaultValue by rememberUpdatedState(defaultValue)

    var lastTapTimeMs by remember { mutableLongStateOf(0L) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(size + 14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true

                        val now = System.currentTimeMillis()
                        if (now - lastTapTimeMs < 300) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnValueChange(currentDefaultValue)
                            lastTapTimeMs = 0L
                        } else {
                            lastTapTimeMs = now
                        }

                        var accumulated = currentValue
                        val pointerId = down.id
                        var lastPos = down.position

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break

                            val dragY = change.position.y - lastPos.y
                            val dragX = change.position.x - lastPos.x
                            lastPos = change.position

                            if (abs(dragY) > 0.4f || abs(dragX) > 0.4f) {
                                change.consume() // Impede qualquer scroll pai de cancelar o drag
                                val sensitivity = if (isFineMode) 0.0018f else 0.0065f
                                val delta = (-dragY * sensitivity) + (dragX * (sensitivity * 0.7f))
                                accumulated = (accumulated + delta).coerceIn(0f, 1f)
                                currentOnValueChange(accumulated)
                            }
                        }
                        isDragging = false
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val radius = (this.size.width / 2f) - 6.dp.toPx()

                // Background track arc (270 degrees total)
                drawArc(
                    color = Color(0xFF1E2433),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )

                // Active value arc
                val sweep = value.coerceIn(0f, 1f) * 270f
                if (sweep > 0f) {
                    drawArc(
                        color = color,
                        startAngle = 135f,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Inner Knob Body
                drawCircle(
                    color = if (isDragging) Color(0xFF283144) else Color(0xFF161B26),
                    radius = radius - 4.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.5f),
                    radius = radius - 4.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Pointer indicator needle
                val angleRad = Math.toRadians((135.0 + sweep).toDouble())
                val needleStart = Offset(
                    (center.x + (radius * 0.35f) * cos(angleRad)).toFloat(),
                    (center.y + (radius * 0.35f) * sin(angleRad)).toFloat()
                )
                val needleEnd = Offset(
                    (center.x + (radius * 0.85f) * cos(angleRad)).toFloat(),
                    (center.y + (radius * 0.85f) * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = if (isDragging) Color.White else color,
                    start = needleStart,
                    end = needleEnd,
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = label,
            color = Color.LightGray,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = valueDisplay,
            color = if (isDragging) color else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
        )
    }
}

/**
 * Clean Horizontally Oriented Slider Row with Priority Touch Interception:
 * - down.consume() and change.consume() guarantee HorizontalPager will NOT hijack the gesture.
 * - Smooth tap and continuous drag across the entire track width.
 */
@Composable
fun SmartCompSliderRow(
    label: String,
    valueDisplay: String,
    value: Float, // 0..1
    onValueChange: (Float) -> Unit,
    color: Color
) {
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var isDragging by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color.LightGray,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = valueDisplay,
                color = color,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.height(3.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume() // Garante exclusividade de toque contra HorizontalPager
                        isDragging = true

                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val clickFrac = (down.position.x / widthPx).coerceIn(0f, 1f)
                        currentOnValueChange(clickFrac)

                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break

                            change.consume()
                            val frac = (change.position.x / widthPx).coerceIn(0f, 1f)
                            currentOnValueChange(frac)
                        }
                        isDragging = false
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(32.dp)) {
                val centerY = size.height / 2f
                val trackH = 8.dp.toPx()
                val thumbR = 9.dp.toPx()

                // Background track
                drawRoundRect(
                    color = Color(0xFF141720),
                    topLeft = Offset(0f, centerY - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f, trackH / 2f)
                )

                // Active track
                val activeW = currentValue.coerceIn(0f, 1f) * size.width
                if (activeW > 0f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(0f, centerY - trackH / 2f),
                        size = Size(activeW, trackH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f, trackH / 2f)
                    )
                }

                // Thumb
                val thumbX = (currentValue.coerceIn(0f, 1f) * (size.width - thumbR * 2f)) + thumbR
                drawCircle(
                    color = if (isDragging) Color.White else color,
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
}

/**
 * Vertical / Horizontal Meter Bar
 */
@Composable
fun MeterBar(
    label: String,
    valueDb: Float,
    minDb: Float,
    maxDb: Float,
    barColor: Color,
    isGr: Boolean = false
) {
    val norm = ((valueDb - minDb) / (maxDb - minDb)).coerceIn(0f, 1f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            color = Color.Gray,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(24.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF0A0C14))
                .border(0.5.dp, Color(0xFF242C3D), RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = norm)
                    .background(barColor)
            )
        }
        Text(
            text = "${valueDb.roundToInt()}",
            color = Color.White,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(22.dp),
            textAlign = TextAlign.End
        )
    }
}

/**
 * Canvas Transfer Curve: Shows soft-knee input/output compression curve with real-time operating point
 */
@Composable
fun SmartCompTransferCanvas(
    amount: Float,
    grDb: Float,
    inDb: Float,
    accentColor: Color,
    grColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Background Grid Lines
        val gridColor = Color(0xFF1B2230)
        for (i in 1..3) {
            val gx = (w / 4f) * i
            val gy = (h / 4f) * i
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
        }

        // 1:1 Unity Line (dashed)
        drawLine(
            color = Color.DarkGray,
            start = Offset(0f, h),
            end = Offset(w, 0f),
            strokeWidth = 1.5f
        )

        // Transfer Curve Path
        val path = Path()
        val numPoints = 64
        val ratio = 1.5f + amount * 2.5f
        val threshDb = -18f - amount * 8f
        val kneeDb = 10f

        for (i in 0..numPoints) {
            val inValDb = -48f + (i.toFloat() / numPoints) * 48f
            val over = inValDb - threshDb
            val outValDb: Float = when {
                2f * over < -kneeDb -> inValDb
                2f * abs(over) <= kneeDb -> inValDb + (1f / ratio - 1f) * (over + kneeDb / 2f).pow(2) / (2f * kneeDb)
                else -> threshDb + over / ratio
            }

            val x = ((inValDb + 48f) / 48f) * w
            val y = h - ((outValDb + 48f) / 48f) * h

            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = accentColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        // Real-Time Operating Point
        val ptX = ((inDb.coerceIn(-48f, 0f) + 48f) / 48f) * w
        val ptOut = (inDb - abs(grDb)).coerceIn(-48f, 0f)
        val ptY = h - ((ptOut + 48f) / 48f) * h

        drawCircle(
            color = grColor,
            radius = 4.dp.toPx(),
            center = Offset(ptX, ptY)
        )
    }
}
