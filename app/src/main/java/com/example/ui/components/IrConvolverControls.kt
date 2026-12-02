package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AppState
import com.example.DspNative
import com.example.audio.IRLibraryEntry
import com.example.audio.IRLibraryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max

@Composable
fun IrConvolverControls(
    module: com.example.DspModuleState? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params
    val sMap = module?.stringParams

    fun <T> wrapIr(block: () -> T): T = DspNative.withInstance(12, slotId, block)

    var irLoadedName by remember(stateKey) {
        mutableStateOf(sMap?.get("loadedName") ?: if (!isClone) AppState.irLoadedName else "No IR Loaded")
    }
    var irLoadedCategory by remember(stateKey) {
        mutableStateOf(sMap?.get("loadedCategory") ?: if (!isClone) AppState.irLoadedCategory else "Custom / User")
    }
    var irLoadedLengthMs by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("loadedLengthMs") ?: if (!isClone) AppState.irLoadedLengthMs else 0f)
    }
    var irLoadedChannels by remember(stateKey) {
        mutableIntStateOf(pMap?.get("loadedChannels")?.toInt() ?: if (!isClone) AppState.irLoadedChannels else 2)
    }
    var irLoadedSampleRate by remember(stateKey) {
        mutableIntStateOf(pMap?.get("loadedSampleRate")?.toInt() ?: if (!isClone) AppState.irLoadedSampleRate else 48000)
    }
    var irLoadedIsTrueStereo by remember(stateKey) {
        mutableStateOf((pMap?.get("loadedIsTrueStereo") ?: if (!isClone && AppState.irLoadedIsTrueStereo) 1f else 0f) > 0.5f)
    }
    var irLoadedLengthSamples by remember(stateKey) {
        mutableIntStateOf(pMap?.get("loadedLengthSamples")?.toInt() ?: if (!isClone) AppState.irLoadedLengthSamples else 0)
    }
    var irConvolverMode by remember(stateKey) {
        mutableIntStateOf(pMap?.get("mode")?.toInt() ?: if (!isClone) AppState.irConvolverMode else 1)
    }
    var irOptimizationMode by remember(stateKey) {
        mutableIntStateOf(pMap?.get("optMode")?.toInt() ?: if (!isClone) AppState.irOptimizationMode else 0)
    }
    var irConvolverMinPhase by remember(stateKey) {
        mutableStateOf((pMap?.get("minPhase") ?: if (!isClone && AppState.irConvolverMinPhase) 1f else 0f) > 0.5f)
    }
    var irConvolverNormalize by remember(stateKey) {
        mutableStateOf((pMap?.get("normalize") ?: if (!isClone && AppState.irConvolverNormalize) 1f else 0f) > 0.5f)
    }
    var irConvolverGainDb by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("gainDb") ?: if (!isClone) AppState.irConvolverGainDb else 0.0f)
    }
    var irSaturationDrive by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("satDrive") ?: if (!isClone) AppState.irSaturationDrive else 1.25f)
    }
    var irDryWetMix by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("mix") ?: if (!isClone) AppState.irDryWetMix else 1.0f)
    }
    var irConvolverDelayLMs by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("delayL") ?: if (!isClone) AppState.irConvolverDelayLMs else 0.0f)
    }
    var irConvolverDelayRMs by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("delayR") ?: if (!isClone) AppState.irConvolverDelayRMs else 0.0f)
    }
    val isBypassed = module?.bypassed ?: AppState.irConvolverBypass

    var showLibraryDialog by remember(stateKey) { mutableStateOf(false) }
    var showImportTrueStereoDialog by remember(stateKey) { mutableStateOf(false) }
    var showWaveEditDialog by remember(stateKey) { mutableStateOf(false) }
    var showFuzzMeasureDialog by remember(stateKey) { mutableStateOf(false) }

    // Real-time IR telemetry
    var irTelemetry by remember(stateKey) { mutableStateOf(FloatArray(12)) }
    var minPeaks by remember(stateKey) { mutableStateOf(FloatArray(256)) }
    var maxPeaks by remember(stateKey) { mutableStateOf(FloatArray(256)) }
    var acousticEqCurve by remember(stateKey) { mutableStateOf(FloatArray(64)) }

    val telePool = remember(stateKey) { arrayOf(FloatArray(12), FloatArray(12)) }
    val eqPool = remember(stateKey) { arrayOf(FloatArray(64), FloatArray(64)) }

    // Initial sync & playback-gated telemetry update
    LaunchedEffect(stateKey, isBypassed, AppState.isAudioPlaying) {
        IRLibraryManager.init(context)
        try {
            wrapIr {
                DspNative.setIrConvolverBypass(isBypassed)
                DspNative.setIrConvolverMode(irConvolverMode)
                DspNative.setIrConvolverOptimizationMode(irOptimizationMode)
                DspNative.setIrConvolverNormalize(irConvolverNormalize)
                DspNative.setIrConvolverGain(irConvolverGainDb)
                DspNative.setIrConvolverSaturationDrive(irSaturationDrive)
                DspNative.setIrConvolverDryWetMix(irDryWetMix)
                DspNative.setIrConvolverChannelDelay(irConvolverDelayLMs, irConvolverDelayRMs)
            }
        } catch (_: Throwable) {}

        var idx = 0
        fun pullIrOnce() {
            val tele = telePool[idx]
            val eqCurve = eqPool[idx]
            var count = 0
            var eqCount = 0
            wrapIr {
                DspNative.getIrTelemetry(tele)
                count = DspNative.getIrWaveformData(minPeaks, maxPeaks, 256)
                eqCount = DspNative.getIrAcousticEqCurve(eqCurve, 64)
            }
            irTelemetry = tele

            if (count > 0 && tele[0] > 0f) {
                val lenMs = tele[0]
                val ch = tele[1].toInt()
                val sr = tele[2].toInt()
                val trueStereo = tele[3] > 0.5f
                val samples = tele[4].toInt()
                if (irLoadedLengthMs != lenMs || irLoadedChannels != ch || irLoadedSampleRate != sr ||
                    irLoadedIsTrueStereo != trueStereo || irLoadedLengthSamples != samples
                ) {
                    irLoadedLengthMs = lenMs
                    irLoadedChannels = ch
                    irLoadedSampleRate = sr
                    irLoadedIsTrueStereo = trueStereo
                    irLoadedLengthSamples = samples
                    pMap?.put("loadedLengthMs", lenMs)
                    pMap?.put("loadedChannels", ch.toFloat())
                    pMap?.put("loadedSampleRate", sr.toFloat())
                    pMap?.put("loadedIsTrueStereo", if (trueStereo) 1f else 0f)
                    pMap?.put("loadedLengthSamples", samples.toFloat())
                    if (!isClone) {
                        AppState.irLoadedLengthMs = lenMs
                        AppState.irLoadedChannels = ch
                        AppState.irLoadedSampleRate = sr
                        AppState.irLoadedIsTrueStereo = trueStereo
                        AppState.irLoadedLengthSamples = samples
                    }
                }
            }
            if (eqCount > 0) {
                acousticEqCurve = eqCurve
            }
            idx = 1 - idx
        }

        pullIrOnce()
        if (!AppState.isAudioPlaying || isBypassed) return@LaunchedEffect

        while (true) {
            delay(100)
            pullIrOnce()
        }
    }

    // Document Picker for Single IR file
    val singleIrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val entry = IRLibraryManager.importUserIr(context, uri, slotId = slotId)
                if (entry != null) {
                    val loaded = IRLibraryManager.loadEntryIntoConvolver(entry, slotId = slotId)
                    if (loaded) {
                        irLoadedName = entry.name
                        irLoadedCategory = entry.category
                        sMap?.put("loadedName", entry.name)
                        sMap?.put("loadedCategory", entry.category)
                        if (!isClone) {
                            AppState.irLoadedName = entry.name
                            AppState.irLoadedCategory = entry.category
                        }
                        Toast.makeText(context, "Loaded: ${entry.name}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Failed to decode impulse response", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (showLibraryDialog) {
        IRLibraryDialog(
            onDismiss = { showLibraryDialog = false },
            onSelectEntry = { entry ->
                coroutineScope.launch {
                    val loaded = IRLibraryManager.loadEntryIntoConvolver(entry, slotId = slotId)
                    if (loaded) {
                        irLoadedName = entry.name
                        irLoadedCategory = entry.category
                        sMap?.put("loadedName", entry.name)
                        sMap?.put("loadedCategory", entry.category)
                        if (!isClone) {
                            AppState.irLoadedName = entry.name
                            AppState.irLoadedCategory = entry.category
                        }
                        Toast.makeText(context, "Loaded: ${entry.name}", Toast.LENGTH_SHORT).show()
                    }
                }
                showLibraryDialog = false
            },
            onOpenSingleFilePicker = {
                singleIrLauncher.launch(arrayOf("audio/*", "application/octet-stream"))
            },
            onOpenTrueStereoPicker = {
                showImportTrueStereoDialog = true
            }
        )
    }

    if (showImportTrueStereoDialog) {
        ImportTrueStereoDialog(
            slotId = slotId,
            onDismiss = { showImportTrueStereoDialog = false },
            onImportSuccess = { entry ->
                showImportTrueStereoDialog = false
                coroutineScope.launch {
                    val loaded = IRLibraryManager.loadEntryIntoConvolver(entry, slotId = slotId)
                    if (loaded) {
                        irLoadedName = entry.name
                        irLoadedCategory = entry.category
                        sMap?.put("loadedName", entry.name)
                        sMap?.put("loadedCategory", entry.category)
                        if (!isClone) {
                            AppState.irLoadedName = entry.name
                            AppState.irLoadedCategory = entry.category
                        }
                        Toast.makeText(context, "Loaded True Stereo: ${entry.name}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    if (showWaveEditDialog) {
        IRWaveEditDialog(
            module = module,
            onDismiss = { showWaveEditDialog = false }
        )
    }

    if (showFuzzMeasureDialog) {
        FuzzMeasureAcousticDialog(
            irTelemetry = irTelemetry,
            acousticEqCurve = acousticEqCurve,
            defaultSatDrive = irSaturationDrive,
            onDismiss = { showFuzzMeasureDialog = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        // ==========================================
        // 1. TOP STATUS & LIBRARY BUTTON
        // ==========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0F141C))
                .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isBypassed) Color(0xFF64748B) else Color(0xFF00E5FF))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isClone) "$irLoadedName [#${slotId + 1}]" else irLoadedName,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${String.format("%.1f", irLoadedLengthMs)}ms  •  ${irLoadedSampleRate / 1000}kHz  •  ",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = if (irLoadedIsTrueStereo) "4-CH TRUE STEREO" else if (irLoadedChannels == 1) "MONO" else "STEREO",
                        color = if (irLoadedIsTrueStereo) Color(0xFFFFD600) else Color(0xFF00E5FF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showFuzzMeasureDialog = true
                    },
                    modifier = Modifier.height(34.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF00E5FF)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF00E5FF)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = "FuzzMeasure",
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "ACÚSTICA",
                        color = Color(0xFF00E5FF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showWaveEditDialog = true
                    },
                    modifier = Modifier.height(34.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFFFF9100)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF9100)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Wave Edit",
                        tint = Color(0xFFFF9100),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "WAVE EDIT",
                        color = Color(0xFFFF9100),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showLibraryDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = "IR Library",
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "LIBRARY",
                        color = Color.Black,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ==========================================
        // 2. WAVEFORM & DECAY CANVAS
        // ==========================================
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF080C14))
                .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(10.dp))
        ) {
            IrWaveformCanvas(
                minPeaks = minPeaks,
                maxPeaks = maxPeaks,
                lengthMs = irLoadedLengthMs,
                modifier = Modifier.fillMaxSize()
            )

            // Overlaid telemetry badges
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xCC000000))
                    .border(BorderStroke(0.5.dp, Color(0xFF334155)), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LATENCY: 0 SAMPLES (DIRECT FFT)",
                    color = Color(0xFF00E676),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            // FuzzMeasure Acoustic Extraction Badge (RT60, Clarity C50, ITDG)
            val rt60 = irTelemetry.getOrElse(6) { 0f }
            val c50 = irTelemetry.getOrElse(7) { 0f }
            val itdg = irTelemetry.getOrElse(8) { 0f }
            if (rt60 > 0.01f) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xD90A101D))
                        .border(BorderStroke(0.5.dp, Color(0xFF00E5FF).copy(alpha = 0.5f)), RoundedCornerShape(6.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showFuzzMeasureDialog = true
                        }
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = null,
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "FUZZMEASURE: RT60 ${String.format(java.util.Locale.US, "%.2f", rt60)}s  •  C50 ${String.format(java.util.Locale.US, "%+.1f", c50)}dB  •  ITDG ${String.format(java.util.Locale.US, "%.1f", itdg)}ms",
                        color = Color(0xFF00E5FF),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ==========================================
        // 3. MODE SELECTOR & TRANSFORMATION TOGGLES
        // ==========================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Channel Mode Selector
            val modeLabels = listOf("MONO", "STEREO", "TRUE STEREO")
            Row(
                modifier = Modifier
                    .weight(1.5f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0F172A))
                    .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(8.dp))
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                modeLabels.forEachIndexed { index, label ->
                    val isSelected = irConvolverMode == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) Color(0xFF00E5FF) else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                irConvolverMode = index
                                pMap?.put("mode", index.toFloat())
                                if (!isClone) AppState.irConvolverMode = index
                                wrapIr { DspNative.setIrConvolverMode(index) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.Black else Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Reset to Original Mode Button
            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val tele = FloatArray(6)
                    wrapIr {
                        DspNative.resetIrConvolverOriginalMode()
                        DspNative.getIrTelemetry(tele)
                    }
                    irLoadedIsTrueStereo = tele[3] > 0.5f
                    irConvolverMode = if (tele[3] > 0.5f) 2 else if (tele[1] > 1.5f) 1 else 0
                    pMap?.put("loadedIsTrueStereo", if (irLoadedIsTrueStereo) 1f else 0f)
                    pMap?.put("mode", irConvolverMode.toFloat())
                    if (!isClone) {
                        AppState.irLoadedIsTrueStereo = irLoadedIsTrueStereo
                        AppState.irConvolverMode = irConvolverMode
                    }
                    Toast.makeText(context, "Reset to Native IR Format", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.height(38.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF94A3B8)),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Original", modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("NATIVE", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 4. OPTIMIZATION MODE & AUTO-NORMALIZE
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Optimization Mode Selector (Original, Reduce, Min Phase)
            val optModes = listOf("ORIGINAL", "REDUCE", "MIN PHASE")
            Row(
                modifier = Modifier
                    .weight(1.3f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0F172A))
                    .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(8.dp))
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                optModes.forEachIndexed { index, label ->
                    val isSelected = irOptimizationMode == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isSelected) {
                                    if (index == 1) Color(0xFF00E676) else if (index == 2) Color(0xFFFF9100) else Color(0xFF00E5FF)
                                } else Color.Transparent
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                irOptimizationMode = index
                                irConvolverMinPhase = (index == 2)
                                pMap?.put("optMode", index.toFloat())
                                pMap?.put("minPhase", if (irConvolverMinPhase) 1f else 0f)
                                if (!isClone) {
                                    AppState.irOptimizationMode = index
                                    AppState.irConvolverMinPhase = irConvolverMinPhase
                                }
                                wrapIr { DspNative.setIrConvolverOptimizationMode(index) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.Black else Color(0xFF94A3B8),
                            fontSize = 9.5.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Auto-Normalize Peak Toggle
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val next = !irConvolverNormalize
                    irConvolverNormalize = next
                    pMap?.put("normalize", if (next) 1f else 0f)
                    if (!isClone) AppState.irConvolverNormalize = next
                    wrapIr { DspNative.setIrConvolverNormalize(next) }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp),
                shape = RoundedCornerShape(8.dp),
                color = if (irConvolverNormalize) Color(0xFF0F2E28) else Color(0xFF0F172A),
                border = BorderStroke(
                    1.dp,
                    if (irConvolverNormalize) Color(0xFF00E676) else Color(0xFF1E293B)
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (irConvolverNormalize) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Normalize",
                        tint = if (irConvolverNormalize) Color(0xFF00E676) else Color(0xFF64748B),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "AUTO-NORMALIZE",
                        color = if (irConvolverNormalize) Color(0xFF00E676) else Color(0xFF94A3B8),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ==========================================
        // 4. LINEAR SLIDERS (STRICTLY NO ROTARY KNOBS)
        // ==========================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0B0F17))
                .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            // Slider 1: Gain / Makeup (-24 dB to +24 dB)
            IrLinearSliderRow(
                label = "OUTPUT GAIN",
                valueDisplay = "${if (irConvolverGainDb >= 0f) "+" else ""}${String.format("%.1f", irConvolverGainDb)} dB",
                value = irConvolverGainDb,
                valueRange = -24.0f..24.0f,
                accentColor = Color(0xFF00E5FF),
                onValueChange = {
                    irConvolverGainDb = it
                    pMap?.put("gainDb", it)
                    if (!isClone) AppState.irConvolverGainDb = it
                    wrapIr { DspNative.setIrConvolverGain(it) }
                },
                onReset = {
                    irConvolverGainDb = 0.0f
                    pMap?.put("gainDb", 0.0f)
                    if (!isClone) AppState.irConvolverGainDb = 0.0f
                    wrapIr { DspNative.setIrConvolverGain(0.0f) }
                }
            )

            // Slider 2: JamesDSP Harmonic Saturation Drive & Body Fatness (0.0 to 4.0)
            IrLinearSliderRow(
                label = "JAMESDSP DRIVE & FATNESS",
                valueDisplay = "${String.format("%.2f", irSaturationDrive)}x",
                value = irSaturationDrive,
                valueRange = 0.0f..4.0f,
                accentColor = Color(0xFFFF5252),
                onValueChange = {
                    irSaturationDrive = it
                    pMap?.put("satDrive", it)
                    if (!isClone) AppState.irSaturationDrive = it
                    wrapIr { DspNative.setIrConvolverSaturationDrive(it) }
                },
                onReset = {
                    irSaturationDrive = 1.25f
                    pMap?.put("satDrive", 1.25f)
                    if (!isClone) AppState.irSaturationDrive = 1.25f
                    wrapIr { DspNative.setIrConvolverSaturationDrive(1.25f) }
                }
            )

            // Slider 3: Dry / Wet Mix (0% to 100%)
            IrLinearSliderRow(
                label = "DRY / WET MIX",
                valueDisplay = "${(irDryWetMix * 100).toInt()}%",
                value = irDryWetMix,
                valueRange = 0.0f..1.0f,
                accentColor = Color(0xFFE040FB),
                onValueChange = {
                    irDryWetMix = it
                    pMap?.put("mix", it)
                    if (!isClone) AppState.irDryWetMix = it
                    wrapIr { DspNative.setIrConvolverDryWetMix(it) }
                },
                onReset = {
                    irDryWetMix = 1.0f
                    pMap?.put("mix", 1.0f)
                    if (!isClone) AppState.irDryWetMix = 1.0f
                    wrapIr { DspNative.setIrConvolverDryWetMix(1.0f) }
                }
            )

            // Slider 4: Channel Delay L (0 to 20 ms)
            IrLinearSliderRow(
                label = "DELAY LEFT",
                valueDisplay = "${String.format("%.2f", irConvolverDelayLMs)} ms",
                value = irConvolverDelayLMs,
                valueRange = 0.0f..20.0f,
                accentColor = Color(0xFF00E676),
                onValueChange = {
                    irConvolverDelayLMs = it
                    pMap?.put("delayL", it)
                    if (!isClone) AppState.irConvolverDelayLMs = it
                    wrapIr { DspNative.setIrConvolverChannelDelay(it, irConvolverDelayRMs) }
                },
                onReset = {
                    irConvolverDelayLMs = 0.0f
                    pMap?.put("delayL", 0.0f)
                    if (!isClone) AppState.irConvolverDelayLMs = 0.0f
                    wrapIr { DspNative.setIrConvolverChannelDelay(0.0f, irConvolverDelayRMs) }
                }
            )

            // Slider 5: Channel Delay R (0 to 20 ms)
            IrLinearSliderRow(
                label = "DELAY RIGHT",
                valueDisplay = "${String.format("%.2f", irConvolverDelayRMs)} ms",
                value = irConvolverDelayRMs,
                valueRange = 0.0f..20.0f,
                accentColor = Color(0xFFFFD600),
                onValueChange = {
                    irConvolverDelayRMs = it
                    pMap?.put("delayR", it)
                    if (!isClone) AppState.irConvolverDelayRMs = it
                    wrapIr { DspNative.setIrConvolverChannelDelay(irConvolverDelayLMs, it) }
                },
                onReset = {
                    irConvolverDelayRMs = 0.0f
                    pMap?.put("delayR", 0.0f)
                    if (!isClone) AppState.irConvolverDelayRMs = 0.0f
                    wrapIr { DspNative.setIrConvolverChannelDelay(irConvolverDelayLMs, 0.0f) }
                }
            )
        }
    }
}

@Composable
fun IrLinearSliderRow(
    label: String,
    valueDisplay: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color(0xFF94A3B8),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onReset()
                }
            ) {
                Text(
                    text = valueDisplay,
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Slider(
            value = value,
            onValueChange = {
                onValueChange(it)
            },
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color(0xFF1E293B)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        )
    }
}

@Composable
fun IrWaveformCanvas(
    minPeaks: FloatArray,
    maxPeaks: FloatArray,
    lengthMs: Float,
    modifier: Modifier = Modifier
) {
    val topPath = remember { Path() }
    val bottomPath = remember { Path() }
    val fillPath = remember { Path() }
    val waveformBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0x9900E5FF),
                Color(0x3300E5FF),
                Color(0x3300E676),
                Color(0x9900E676)
            )
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Draw background grid lines (time markers)
        val gridLines = 8
        for (i in 1..gridLines) {
            val x = (w / gridLines) * i
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1f
            )
        }
        drawLine(
            color = Color(0xFF334155),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1f
        )

        val count = minPeaks.size
        if (count < 2) return@Canvas

        topPath.reset()
        bottomPath.reset()
        fillPath.reset()

        for (i in 0 until count) {
            val x = (i.toFloat() / (count - 1)) * w
            val maxVal = maxPeaks[i].coerceIn(-1f, 1f)
            val minVal = minPeaks[i].coerceIn(-1f, 1f)

            val yTop = midY - (maxVal * midY * 0.9f)
            val yBottom = midY - (minVal * midY * 0.9f)

            if (i == 0) {
                topPath.moveTo(x, yTop)
                bottomPath.moveTo(x, yBottom)
            } else {
                topPath.lineTo(x, yTop)
                bottomPath.lineTo(x, yBottom)
            }
        }

        fillPath.addPath(topPath)
        for (i in count - 1 downTo 0) {
            val x = (i.toFloat() / (count - 1)) * w
            val minVal = minPeaks[i].coerceIn(-1f, 1f)
            val yBottom = midY - (minVal * midY * 0.9f)
            fillPath.lineTo(x, yBottom)
        }
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = waveformBrush
        )

        // Draw crisp top & bottom contour strokes
        drawPath(
            path = topPath,
            color = Color(0xFF00E5FF),
            style = Stroke(width = 1.5f)
        )
        drawPath(
            path = bottomPath,
            color = Color(0xFF00E676),
            style = Stroke(width = 1.5f)
        )
    }
}

/**
 * Full-Featured IR Library Browser Modal Dialog
 */
@Composable
fun IRLibraryDialog(
    onDismiss: () -> Unit,
    onSelectEntry: (IRLibraryEntry) -> Unit,
    onOpenSingleFilePicker: () -> Unit,
    onOpenTrueStereoPicker: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var itemsList by remember { mutableStateOf(IRLibraryManager.libraryItems.toList()) }

    fun refreshList() {
        itemsList = IRLibraryManager.libraryItems.toList()
    }

    val categories = listOf("ALL", "Room", "Plate", "Hardware / Tape", "Cabinet / Speaker", "Spatial / True Stereo", "Custom / User")

    val filtered = itemsList.filter { item ->
        (selectedCategory == "ALL" || item.category == selectedCategory) &&
                (searchQuery.isBlank() || item.name.contains(searchQuery, ignoreCase = true))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0D121B))
                .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FolderSpecial,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "IMPULSE RESPONSE LIBRARY",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Import Buttons Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenSingleFilePicker,
                        modifier = Modifier.weight(1f).height(38.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("IMPORT WAV/FLAC", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }

                    Button(
                        onClick = onOpenTrueStereoPicker,
                        modifier = Modifier.weight(1f).height(38.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD600)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.CallSplit, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("TRUE STEREO PAIR", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search Box
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search impulses...", color = Color(0xFF64748B), fontSize = 12.sp) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF64748B)) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF00E5FF),
                        unfocusedBorderColor = Color(0xFF1E293B),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Category Filter Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.take(4).forEach { cat ->
                        val isSelected = selectedCategory == cat
                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) Color(0xFF00E5FF) else Color(0xFF1E293B)
                        ) {
                            Text(
                                text = cat,
                                color = if (isSelected) Color.Black else Color(0xFF94A3B8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Item List
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        IRLibraryItemRow(
                            entry = item,
                            onSelect = { onSelectEntry(item) },
                            onDelete = {
                                IRLibraryManager.deleteEntry(context, item)
                                refreshList()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IRLibraryItemRow(
    entry: IRLibraryEntry,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF131A26))
            .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(8.dp))
            .clickable { onSelect() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.name,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.isFactory) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF0F382E))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text("FACTORY", color = Color(0xFF00E676), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${entry.category}  •  ${String.format("%.1f", entry.lengthMs)}ms  •  ",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = if (entry.isTrueStereo) "4-CH TRUE STEREO" else if (entry.channels == 1) "MONO" else "STEREO",
                    color = if (entry.isTrueStereo) Color(0xFFFFD600) else Color(0xFF00E5FF),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSelect, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Load", tint = Color(0xFF00E5FF))
            }
            if (!entry.isFactory) {
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFFF5252))
                }
            }
        }
    }
}

/**
 * True Stereo Dual File Importer Dialog
 */
@Composable
fun ImportTrueStereoDialog(
    slotId: Int = 0,
    onDismiss: () -> Unit,
    onImportSuccess: (IRLibraryEntry) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var uriL by remember { mutableStateOf<Uri?>(null) }
    var uriR by remember { mutableStateOf<Uri?>(null) }
    var presetName by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }

    val launcherL = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uriL = it }
    val launcherR = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uriR = it }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0D121B))
                .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "IMPORT 4-CHANNEL TRUE STEREO PAIR",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { launcherL.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (uriL != null) Color(0xFF00E676) else Color(0xFF334155))
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, tint = if (uriL != null) Color(0xFF00E676) else Color(0xFF94A3B8))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uriL != null) "LEFT FILE SELECTED" else "SELECT LEFT CHANNEL IR (L)",
                        color = if (uriL != null) Color(0xFF00E676) else Color.White,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = { launcherR.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (uriR != null) Color(0xFF00E676) else Color(0xFF334155))
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, tint = if (uriR != null) Color(0xFF00E676) else Color(0xFF94A3B8))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uriR != null) "RIGHT FILE SELECTED" else "SELECT RIGHT CHANNEL IR (R)",
                        color = if (uriR != null) Color(0xFF00E676) else Color.White,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    placeholder = { Text("Custom Preset Name (Optional)", color = Color(0xFF64748B), fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("CANCEL", color = Color(0xFF94A3B8))
                    }

                    Button(
                        onClick = {
                            if (uriL != null && uriR != null) {
                                isImporting = true
                                coroutineScope.launch {
                                    val entry = IRLibraryManager.importTrueStereoPair(
                                        context,
                                        uriL!!,
                                        uriR!!,
                                        presetName.ifBlank { null },
                                        slotId = slotId
                                    )
                                    isImporting = false
                                    if (entry != null) {
                                        onImportSuccess(entry)
                                    } else {
                                        Toast.makeText(context, "Failed to combine True Stereo files", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        enabled = uriL != null && uriR != null && !isImporting,
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD600))
                    ) {
                        Text("COMBINE & LOAD", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun IRWaveEditDialog(
    module: com.example.DspModuleState? = null,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params

    var gainTrimDb by remember(stateKey) { mutableFloatStateOf(pMap?.get("waveGainTrimDb") ?: if (!isClone) AppState.irWaveGainTrimDb else 0.0f) }
    var highPassFreq by remember(stateKey) { mutableFloatStateOf(pMap?.get("waveHighPassFreq") ?: if (!isClone) AppState.irWaveHighPassFreq else 0.0f) }
    var lowPassFreq by remember(stateKey) { mutableFloatStateOf(pMap?.get("waveLowPassFreq") ?: if (!isClone) AppState.irWaveLowPassFreq else 0.0f) }
    var invertPhase by remember(stateKey) { mutableStateOf((pMap?.get("waveInvertPhase") ?: if (!isClone && AppState.irWaveInvertPhase) 1f else 0f) > 0.5f) }
    var timeTaperMs by remember(stateKey) { mutableFloatStateOf(pMap?.get("waveTimeTaperMs") ?: if (!isClone) AppState.irWaveTimeTaperMs else 0.0f) }
    var maxTailMs by remember(stateKey) { mutableFloatStateOf(pMap?.get("waveMaxTailMs") ?: if (!isClone) AppState.irWaveMaxTailMs else 0.0f) }

    fun applyConfig() {
        pMap?.put("waveGainTrimDb", gainTrimDb)
        pMap?.put("waveHighPassFreq", highPassFreq)
        pMap?.put("waveLowPassFreq", lowPassFreq)
        pMap?.put("waveInvertPhase", if (invertPhase) 1f else 0f)
        pMap?.put("waveTimeTaperMs", timeTaperMs)
        pMap?.put("waveMaxTailMs", maxTailMs)
        if (!isClone) {
            AppState.irWaveGainTrimDb = gainTrimDb
            AppState.irWaveHighPassFreq = highPassFreq
            AppState.irWaveLowPassFreq = lowPassFreq
            AppState.irWaveInvertPhase = invertPhase
            AppState.irWaveTimeTaperMs = timeTaperMs
            AppState.irWaveMaxTailMs = maxTailMs
        }
        DspNative.withInstance(12, slotId) {
            DspNative.setIrConvolverAdvancedWaveConfig(
                gainTrimDb,
                highPassFreq,
                lowPassFreq,
                invertPhase,
                timeTaperMs,
                maxTailMs
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.dp, Color(0xFF334155))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = Color(0xFFFF9100),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ADVANCED WAVE EDITING",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            text = "Filter, polarity, trim, and decay envelope shaping",
                            color = Color(0xFF64748B),
                            fontSize = 11.sp
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Waveform Editing Controls
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0B0F17))
                        .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Gain Trim (-18 dB to +18 dB)
                    IrLinearSliderRow(
                        label = "GAIN TRIM",
                        valueDisplay = "${if (gainTrimDb >= 0f) "+" else ""}${String.format("%.1f", gainTrimDb)} dB",
                        value = gainTrimDb,
                        valueRange = -18.0f..18.0f,
                        accentColor = Color(0xFFFF9100),
                        onValueChange = {
                            gainTrimDb = it
                            applyConfig()
                        },
                        onReset = {
                            gainTrimDb = 0.0f
                            applyConfig()
                        }
                    )

                    // High-Pass Filter (0 = Off, 20 Hz to 1000 Hz)
                    IrLinearSliderRow(
                        label = "HIGH-PASS FILTER",
                        valueDisplay = if (highPassFreq <= 0.5f) "OFF" else "${highPassFreq.toInt()} Hz",
                        value = highPassFreq,
                        valueRange = 0.0f..1000.0f,
                        accentColor = Color(0xFF00E5FF),
                        onValueChange = {
                            highPassFreq = it
                            applyConfig()
                        },
                        onReset = {
                            highPassFreq = 0.0f
                            applyConfig()
                        }
                    )

                    // Low-Pass Filter (0 = Off, 1000 Hz to 22000 Hz)
                    IrLinearSliderRow(
                        label = "LOW-PASS FILTER",
                        valueDisplay = if (lowPassFreq <= 0.5f) "OFF" else "${lowPassFreq.toInt()} Hz",
                        value = lowPassFreq,
                        valueRange = 0.0f..22000.0f,
                        accentColor = Color(0xFF00E676),
                        onValueChange = {
                            lowPassFreq = it
                            applyConfig()
                        },
                        onReset = {
                            lowPassFreq = 0.0f
                            applyConfig()
                        }
                    )

                    // Time Taper / Fade In (0 to 50 ms)
                    IrLinearSliderRow(
                        label = "ATTACK TAPER",
                        valueDisplay = if (timeTaperMs <= 0.01f) "OFF" else "${String.format("%.1f", timeTaperMs)} ms",
                        value = timeTaperMs,
                        valueRange = 0.0f..50.0f,
                        accentColor = Color(0xFFFFD600),
                        onValueChange = {
                            timeTaperMs = it
                            applyConfig()
                        },
                        onReset = {
                            timeTaperMs = 0.0f
                            applyConfig()
                        }
                    )

                    // Max Tail Limit (0 = Full, 50 to 2000 ms)
                    IrLinearSliderRow(
                        label = "MAX TAIL LENGTH",
                        valueDisplay = if (maxTailMs <= 0.5f) "FULL LENGTH" else "${maxTailMs.toInt()} ms",
                        value = maxTailMs,
                        valueRange = 0.0f..2000.0f,
                        accentColor = Color(0xFFE040FB),
                        onValueChange = {
                            maxTailMs = it
                            applyConfig()
                        },
                        onReset = {
                            maxTailMs = 0.0f
                            applyConfig()
                        }
                    )

                    // Polarity Inversion Toggle
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            invertPhase = !invertPhase
                            applyConfig()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = if (invertPhase) Color(0xFF3B1E1E) else Color(0xFF0F172A),
                        border = BorderStroke(
                            1.dp,
                            if (invertPhase) Color(0xFFFF5252) else Color(0xFF1E293B)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (invertPhase) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = "Invert Polarity",
                                    tint = if (invertPhase) Color(0xFFFF5252) else Color(0xFF64748B),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "INVERT POLARITY (180° PHASE)",
                                    color = if (invertPhase) Color(0xFFFF5252) else Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Text(
                                text = if (invertPhase) "-1.0x" else "+1.0x",
                                color = if (invertPhase) Color(0xFFFF5252) else Color(0xFF64748B),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            gainTrimDb = 0.0f
                            highPassFreq = 0.0f
                            lowPassFreq = 0.0f
                            invertPhase = false
                            timeTaperMs = 0.0f
                            maxTailMs = 0.0f
                            applyConfig()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF334155))
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF94A3B8))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESET ALL", color = Color(0xFF94A3B8), fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100))
                    ) {
                        Text("DONE", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

/**
 * FuzzMeasure Acoustic Extraction & Frequency Response Modal Dialog
 */
@Composable
fun FuzzMeasureAcousticDialog(
    irTelemetry: FloatArray,
    acousticEqCurve: FloatArray,
    defaultSatDrive: Float = AppState.irSaturationDrive,
    onDismiss: () -> Unit
) {
    val rt60 = irTelemetry.getOrElse(6) { 0f }
    val c50 = irTelemetry.getOrElse(7) { 0f }
    val itdg = irTelemetry.getOrElse(8) { 0f }
    val bassRatio = irTelemetry.getOrElse(9) { 1.0f }
    val c80 = irTelemetry.getOrElse(10) { 0f }
    val satDrive = irTelemetry.getOrElse(11) { defaultSatDrive }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF090D15))
                .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "FUZZMEASURE ACOUSTIC ENGINE",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Extração de Reverb, Resposta ao Impulso & EQ Acústico",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                    }
                }

                // 1. Acoustic Metrics Grid (RT60, Clarity C50, C80, ITDG, Bass Ratio)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Metric 1: RT60
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F172A))
                            .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("REVERB RT60", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (rt60 > 0.01f) "${String.format(java.util.Locale.US, "%.2f", rt60)} s" else "0.00 s",
                            color = Color(0xFF00E5FF),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text("Decaimento T20/T30", color = Color(0xFF64748B), fontSize = 8.sp)
                    }

                    // Metric 2: Clarity C50
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F172A))
                            .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("CLAREZA C50", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${if (c50 >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", c50)} dB",
                            color = Color(0xFF00E676),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text("Inteligibilidade 50ms", color = Color(0xFF64748B), fontSize = 8.sp)
                    }

                    // Metric 3: Clarity C80
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F172A))
                            .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("CLAREZA C80", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${if (c80 >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", c80)} dB",
                            color = Color(0xFFFFD600),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text("Energia Musical 80ms", color = Color(0xFF64748B), fontSize = 8.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Metric 4: ITDG
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F172A))
                            .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("ITDG (1ª REFLEXÃO)", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.1f", itdg)} ms",
                            color = Color(0xFFFF9100),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text("Atraso som direto", color = Color(0xFF64748B), fontSize = 8.sp)
                    }

                    // Metric 5: Bass Ratio
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F172A))
                            .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("BASS RATIO", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.2f", bassRatio)}x",
                            color = Color(0xFFE040FB),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text("Calor Graves/Médios", color = Color(0xFF64748B), fontSize = 8.sp)
                    }
                }

                // 2. FuzzMeasure 64-Band Extracted Acoustic EQ Frequency Response Curve
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF080C14))
                        .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RESPOSTA EM FREQUÊNCIA EXTRAÍDA (EQ ACÚSTICO • 20 Hz – 20 kHz)",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "64 BANDS MAGNITUDE",
                            color = Color(0xFF00E5FF),
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    AcousticEqCurveCanvas(
                        curve = acousticEqCurve,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                }

                // 3. JamesDSP Non-Linear Saturation & Body Fatness Stage
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0F172A))
                        .border(BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.5f)), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Whatshot,
                                contentDescription = null,
                                tint = Color(0xFFFF5252),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "JAMESDSP HARMONIC SATURATION & BODY FATNESS",
                                color = Color(0xFFFF5252),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.2f", satDrive)}x DRIVE",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Text(
                        text = "• Ondulador não-linear multi-ordem assimétrico (2ª harmônica quente de válvula + 3ª harmônica de fita).\n• Gerador de corpo e densidade analógica sub-harmônica (< 160 Hz Linkwitz-Riley).\n• Compressão suave anti-aliasing preservando a dinâmica musical sem distorção áspera.",
                        color = Color(0xFFCBD5E1),
                        fontSize = 10.sp,
                        lineHeight = 15.sp
                    )
                }

                // Bottom Close Button
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("FECHAR ANÁLISE", color = Color.Black, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

/**
 * 64-Band Extracted Acoustic EQ Frequency Response Canvas (dB scale -36 to +18 dB)
 */
@Composable
fun AcousticEqCurveCanvas(
    curve: FloatArray,
    modifier: Modifier = Modifier
) {
    val path = remember { Path() }
    val fillPath = remember { Path() }
    val eqFillBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0x8000E5FF),
                Color(0x3000E5FF),
                Color(0x1000E676)
            )
        )
    }
    val gridDbs = remember { floatArrayOf(-24f, -12f, 0f, 12f) }
    val gridFreqNormX = remember {
        val logMin = kotlin.math.log10(20f)
        val logSpan = kotlin.math.log10(20000f) - logMin
        floatArrayOf(100f, 1000f, 10000f).map { f ->
            (kotlin.math.log10(f) - logMin) / logSpan
        }.toFloatArray()
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minDb = -36f
        val maxDb = 18f
        val rangeDb = maxDb - minDb
        val zeroY = ((maxDb - 0f) / rangeDb) * h

        // 1. Grid horizontal lines (-24dB, -12dB, 0dB, +12dB)
        for (db in gridDbs) {
            val y = ((maxDb - db) / rangeDb) * h
            drawLine(
                color = if (db == 0f) Color(0xFF64748B) else Color(0xFF1E293B),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (db == 0f) 1.5f else 1f
            )
        }

        // 2. Frequency vertical grid lines (100Hz, 1kHz, 10kHz)
        for (normX in gridFreqNormX) {
            val x = normX * w
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1f
            )
        }

        val count = curve.size
        if (count < 2) return@Canvas

        path.reset()
        fillPath.reset()

        for (i in 0 until count) {
            val x = (i.toFloat() / (count - 1)) * w
            val dbVal = curve[i].coerceIn(minDb, maxDb)
            val y = ((maxDb - dbVal) / rangeDb) * h

            if (i == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, zeroY)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, zeroY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = eqFillBrush
        )

        // Draw curve contour stroke
        drawPath(
            path = path,
            color = Color(0xFF00E5FF),
            style = Stroke(width = 2f)
        )
    }
}
