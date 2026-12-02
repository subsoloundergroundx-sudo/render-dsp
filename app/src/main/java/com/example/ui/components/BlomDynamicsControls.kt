package com.example.ui.components

import androidx.compose.foundation.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

/**
 * MODULE: Blom Dynamics (ID: 22)
 *
 * Expansor Dinâmico Upward e Transient Shaper Musical 100% Automático:
 * - Expansão upward inteligente: o que já tem energia ganha mais impacto e presença sem esmagamento.
 * - Transient shaper diferencial:
 *     - Punch: realça transientes e ataque dinâmico inicial.
 *     - Body: sustenta ou controla o decaimento/cauda da envoltória.
 * - Atuação em 3 faixas independentes (Grave, Médio, Agudo com guarda anti-sibilância).
 * - Controle Air para abertura e brilho aéreo sem aspereza.
 * - Saturação sutil exclusiva nos picos realçados.
 * - Knobs grandes (>=64dp) com arrasto vertical, duplo toque para resetar,
 *   toque longo para ajuste fino e feedback tátil.
 */
@Composable
fun BlomDynamicsControls(
    module: com.example.DspModuleState? = null,
    occurrenceIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: occurrenceIndex
    val isInstance = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)

    var currentAmount by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("amount") ?: AppState.blomDynamicsAmount)
    }
    var currentPunch by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("punch") ?: AppState.blomDynamicsPunch)
    }
    var currentBody by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("body") ?: AppState.blomDynamicsBody)
    }
    var currentAir by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("air") ?: AppState.blomDynamicsAir)
    }
    var currentMix by remember(stateKey) {
        mutableFloatStateOf(module?.params?.get("mix") ?: AppState.blomDynamicsMix)
    }
    var currentBypassed by remember(stateKey, module?.bypassed) {
        mutableStateOf(module?.bypassed ?: AppState.blomDynamicsBypass)
    }

    // Telemetry data: [0]=inLevelDb, [1]=outLevelDb, [2]=lowGainDb, [3]=midGainDb, [4]=highGainDb, [5]=expansionDb
    var currentInDb by remember(stateKey) { mutableFloatStateOf(-60f) }
    var currentOutDb by remember(stateKey) { mutableFloatStateOf(-60f) }
    var currentLowGainDb by remember(stateKey) { mutableFloatStateOf(0f) }
    var currentMidGainDb by remember(stateKey) { mutableFloatStateOf(0f) }
    var currentHighGainDb by remember(stateKey) { mutableFloatStateOf(0f) }
    var currentExpDb by remember(stateKey) { mutableFloatStateOf(0f) }

    fun syncAllParams() {
        if (!DspNative.isNativeLoaded) return
        try {
            if (isInstance) {
                DspNative.setModuleInstanceBypass(22, slotId, currentBypassed)
                DspNative.setBlomDynamicsInstanceParams(
                    slotId,
                    bypass = currentBypassed,
                    amount = currentAmount,
                    punch = currentPunch,
                    body = currentBody,
                    air = currentAir,
                    mix = currentMix
                )
            } else {
                DspNative.setBlomDynamicsBypass(currentBypassed)
                DspNative.setBlomDynamicsParams(
                    amount = currentAmount,
                    punch = currentPunch,
                    body = currentBody,
                    air = currentAir,
                    mix = currentMix
                )
            }
        } catch (ignored: Throwable) {}
    }

    // Background Telemetry Loop gated on playback
    LaunchedEffect(stateKey, AppState.isAudioPlaying, currentBypassed) {
        syncAllParams()
        if (!AppState.isAudioPlaying || currentBypassed) {
            currentLowGainDb = 0f
            currentMidGainDb = 0f
            currentHighGainDb = 0f
            currentExpDb = 0f
            return@LaunchedEffect
        }
        val telem = FloatArray(6)
        while (isActive) {
            if (DspNative.isNativeLoaded) {
                try {
                    DspNative.withInstance(22, slotId) {
                        DspNative.getBlomDynamicsTelemetry(telem)
                    }
                    currentInDb = telem[0]
                    currentOutDb = telem[1]
                    currentLowGainDb = telem[2]
                    currentMidGainDb = telem[3]
                    currentHighGainDb = telem[4]
                    currentExpDb = telem[5]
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
        // 1. HEADER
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
                            text = if (isInstance) "BLOM DYNAMICS [SLOT #${slotId + 1}]" else "BLOM DYNAMICS",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (isPixelArt) FontFamily.Monospace else FontFamily.Default
                        )
                        Text(
                            text = "UPWARD EXPANDER & TRANSIENT SHAPER",
                            color = Color.LightGray.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Bypass Toggle Button
                Button(
                    onClick = {
                        currentBypassed = !currentBypassed
                        module?.bypassed = currentBypassed
                        if (!isInstance) AppState.blomDynamicsBypass = currentBypassed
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

        // 2. 3-BAND DYNAMICS & TRANSIENT ACTIVITY VISUALIZER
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
                        "3-BAND DYNAMICS ACTIVITY",
                        color = primaryCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        "MAX EXP: +${String.format(java.util.Locale.US, "%.1f", currentExpDb)} dB",
                        color = Color.LightGray,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Multi-Band Energy Bars (Low <200 Hz, Mid 200 Hz-5 kHz, High >5 kHz)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BandActivityBox(
                        label = "LOW (<200Hz)",
                        gainDb = currentLowGainDb,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                    BandActivityBox(
                        label = "MID (200-5k)",
                        gainDb = currentMidGainDb,
                        color = Color(0xFFFF007F),
                        modifier = Modifier.weight(1f)
                    )
                    BandActivityBox(
                        label = "AIR (>5kHz)",
                        gainDb = currentHighGainDb,
                        color = Color(0xFF00FF66),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. PRIMARY LARGE TACTILE KNOBS (Amount, Punch, Body, Air)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF131722),
            border = BorderStroke(1.dp, Color(0xFF242C3D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    "DYNAMIC SHAPING CONTROLS",
                    color = primaryCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // AMOUNT KNOB (0..100%)
                    SmartCompKnob(
                        value = currentAmount,
                        onValueChange = {
                            currentAmount = it
                            module?.params?.put("amount", it)
                            if (!isInstance) AppState.blomDynamicsAmount = it
                            syncAllParams()
                        },
                        defaultValue = 0.5f,
                        label = "AMOUNT",
                        valueDisplay = "${(currentAmount * 100).roundToInt()}%",
                        color = primaryCyan,
                        size = 72.dp
                    )

                    // PUNCH KNOB (Attack boost)
                    SmartCompKnob(
                        value = currentPunch,
                        onValueChange = {
                            currentPunch = it
                            module?.params?.put("punch", it)
                            if (!isInstance) AppState.blomDynamicsPunch = it
                            syncAllParams()
                        },
                        defaultValue = 0.5f,
                        label = "PUNCH",
                        valueDisplay = "${(currentPunch * 100).roundToInt()}%",
                        color = accentPink,
                        size = 72.dp
                    )

                    // BODY KNOB (Tail / sustain)
                    SmartCompKnob(
                        value = currentBody,
                        onValueChange = {
                            currentBody = it
                            module?.params?.put("body", it)
                            if (!isInstance) AppState.blomDynamicsBody = it
                            syncAllParams()
                        },
                        defaultValue = 0.5f,
                        label = "BODY",
                        valueDisplay = "${(currentBody * 100).roundToInt()}%",
                        color = Color(0xFFF59E0B),
                        size = 72.dp
                    )

                    // AIR KNOB (High shelf sheen)
                    SmartCompKnob(
                        value = currentAir,
                        onValueChange = {
                            currentAir = it
                            module?.params?.put("air", it)
                            if (!isInstance) AppState.blomDynamicsAir = it
                            syncAllParams()
                        },
                        defaultValue = 0.4f,
                        label = "AIR",
                        valueDisplay = "${(currentAir * 100).roundToInt()}%",
                        color = Color(0xFF00FF66),
                        size = 72.dp
                    )
                }
            }
        }

        // 4. PARALLEL MIX SLIDER
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF131722),
            border = BorderStroke(1.dp, Color(0xFF242C3D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                SmartCompSliderRow(
                    label = "PARALLEL DRY / WET MIX",
                    valueDisplay = "${(currentMix * 100).roundToInt()}%",
                    value = currentMix,
                    onValueChange = {
                        currentMix = it
                        module?.params?.put("mix", it)
                        if (!isInstance) AppState.blomDynamicsMix = it
                        syncAllParams()
                    },
                    color = primaryCyan
                )
            }
        }
    }
}

@Composable
fun BandActivityBox(
    label: String,
    gainDb: Float, // -6..+6 dB
    color: Color,
    modifier: Modifier = Modifier
) {
    val fraction = (gainDb / 6f).coerceIn(-1f, 1f)
    val displayStr = if (gainDb >= 0f) "+${String.format(java.util.Locale.US, "%.1f", gainDb)}" else String.format(java.util.Locale.US, "%.1f", gainDb)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF080A10))
            .border(1.dp, Color(0xFF1D2433), RoundedCornerShape(8.dp))
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = Color.LightGray,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
                Text(
                    text = "$displayStr dB",
                    color = color,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Meter Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF131722)),
                contentAlignment = Alignment.CenterStart
            ) {
                val absFrac = abs(fraction).coerceIn(0.04f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = absFrac)
                        .background(color)
                )
            }
        }
    }
}
