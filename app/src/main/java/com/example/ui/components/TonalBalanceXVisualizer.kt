package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspNative
import com.example.ui.theme.*
import com.example.visualizer.VisualizerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*

/**
 * Tonal Balance X - Mastering Reference Curve Visualizer & Analyzer
 * 
 * Professional mobile mastering analyzer inspired by industry-standard
 * tonal balance workflows. READ-ONLY analysis bus feed.
 */
@Composable
fun TonalBalanceXVisualizer(
    trigger: Int,
    modifier: Modifier = Modifier,
    isExpanded: Boolean = false,
    onToggleExpand: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var selectedTarget by remember { mutableStateOf("Universal") }
    var availableTargets by remember { mutableStateOf(listOf("Universal", "EDM", "Dubstep", "Trap", "Bass Music", "Hip Hop", "Boom Bap", "Pop", "Rock", "Classical")) }
    var showTargetMenu by remember { mutableStateOf(false) }
    var zoomFine by remember { mutableStateOf(false) } // false = ±18dB, true = ±9dB
    var showPhaseDetails by remember { mutableStateOf(true) }

    // Buffers for 64-band analysis data
    val currentCurve = remember { FloatArray(64) { -18f } }
    val targetCurve = remember { FloatArray(64) { -18f } }
    val upperTol = remember { FloatArray(64) { -14.5f } }
    val lowerTol = remember { FloatArray(64) { -21.5f } }
    val deviation = remember { FloatArray(64) { 0f } }
    val bandData = remember { FloatArray(16) }   // 4 bands * 4 values (Bass, Mid, High, SubBass)
    val phaseData = remember { FloatArray(4) }  // corr, width, phaseCompat, monoCompat

    val coroutineScope = rememberCoroutineScope()
    var renderSignal by remember { mutableLongStateOf(0L) }

    // Cached Canvas geometry & paints
    val envPath = remember { Path() }
    val targetPath = remember { Path() }
    val devPath = remember { Path() }
    val snapPath = remember { Path() }
    val envBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF26A69A).copy(alpha = 0.22f),
                Color(0xFF00897B).copy(alpha = 0.15f),
                Color(0xFF004D40).copy(alpha = 0.10f)
            )
        )
    }
    val targetDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 4f)) }
    val snapDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 6f)) }
    val gridFreqSpecs = remember {
        floatArrayOf(30f, 60f, 100f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f).map { f ->
            ((log10(f / 20f) / 3f).coerceIn(0f, 1f)) to (abs(f - 250f) < 1f || abs(f - 4000f) < 1f)
        }
    }
    val xBassEndNorm = remember { log10(250f / 20f) / 3f }
    val xMidEndNorm = remember { log10(4000f / 20f) / 3f }

    // Touch inspection state
    var touchFreq by remember { mutableStateOf<Float?>(null) }
    var touchCurDb by remember { mutableStateOf<Float?>(null) }
    var touchTargetDb by remember { mutableStateOf<Float?>(null) }
    var touchDevDb by remember { mutableStateOf<Float?>(null) }
    var touchXNormalized by remember { mutableStateOf<Float?>(null) }

    // Load targets on initial launch
    LaunchedEffect(Unit) {
        if (DspNative.isNativeLoaded) {
            try {
                val targets = DspNative.getTonalBalanceTargets()
                if (targets.isNotEmpty()) {
                    availableTargets = targets.toList()
                }
                selectedTarget = DspNative.getTonalBalanceTargetName()
            } catch (_: Throwable) {}
        }
    }

    // Gate Tonal Balance polling on playback state (~30 FPS active, 1 snapshot refresh when paused/target changes)
    LaunchedEffect(AppState.isAudioPlaying, selectedTarget, trigger) {
        fun sampleOnce() {
            if (DspNative.isNativeLoaded) {
                try {
                    DspNative.getTonalBalanceData(
                        currentCurve,
                        targetCurve,
                        upperTol,
                        lowerTol,
                        deviation,
                        bandData,
                        phaseData
                    )
                } catch (_: Throwable) {}
            }
            renderSignal++
        }

        if (!AppState.isAudioPlaying) {
            sampleOnce()
            return@LaunchedEffect
        }

        while (isActive && AppState.isAudioPlaying) {
            sampleOnce()
            delay(33L)
        }
    }

    // Reference Audio File Import Launcher
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launchImport(context, uri) { success, newName ->
                if (success) {
                    if (DspNative.isNativeLoaded) {
                        try {
                            val targets = DspNative.getTonalBalanceTargets()
                            availableTargets = targets.toList()
                            selectedTarget = newName
                            renderSignal++
                        } catch (_: Throwable) {}
                    }
                }
            }
        }
    }

    // Band status values:
    // [0] = Bass diff, [1] = Bass status, [2] = Bass cur, [3] = Bass target
    // [4] = Mid diff,  [5] = Mid status,  [6] = Mid cur,  [7] = Mid target
    // [8] = High diff, [9] = High status, [10] = High cur, [11] = High target
    // [12] = SubBass diff, [13] = SubBass status, [14] = SubBass cur, [15] = SubBass target
    val bassDiff = bandData[0]
    val bassStatus = bandData[1].toInt()
    val midDiff = bandData[4]
    val midStatus = bandData[5].toInt()
    val highDiff = bandData[8]
    val highStatus = bandData[9].toInt()
    val subBassDiff = bandData.getOrElse(12) { 0f }
    val subBassStatus = bandData.getOrElse(13) { 0f }.toInt()

    val correlation = phaseData[0]
    val stereoWidth = phaseData[1]
    val phaseCompat = phaseData[2].toInt()
    val monoCompat = phaseData[3].toInt()

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0B0E14))
            .padding(6.dp)
    ) {
        // --- TOP TOOLBAR: Target Selector, Reference Import, Zoom & 3-Band Badges ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Target Profile Selector Pill
                Box {
                    Surface(
                        onClick = { showTargetMenu = true },
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFF161B24),
                        border = BorderStroke(0.8.dp, AppState.invertedAccentColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = null,
                                tint = AppState.invertedAccentColor,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "TARGET: $selectedTarget",
                                color = White,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = LightGray,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showTargetMenu,
                        onDismissRequest = { showTargetMenu = false },
                        modifier = Modifier.background(Color(0xFF161B24))
                    ) {
                        Text(
                            "BUILT-IN PROFILES",
                            color = LightGray,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                        availableTargets.forEach { targetName ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            targetName,
                                            color = if (targetName == selectedTarget) AppState.invertedAccentColor else White,
                                            fontSize = 11.sp,
                                            fontWeight = if (targetName == selectedTarget) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (targetName.startsWith("Ref:") || targetName.contains("Custom")) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("IMPORTED", color = EmeraldGreen, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                                Spacer(Modifier.width(6.dp))
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Delete Imported Reference",
                                                    tint = Color(0xFFFF5252),
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clickable {
                                                            if (DspNative.isNativeLoaded) {
                                                                DspNative.deleteTonalBalanceReference(targetName)
                                                                val updated = DspNative.getTonalBalanceTargets()
                                                                if (updated.isNotEmpty()) {
                                                                    availableTargets = updated.toList()
                                                                }
                                                                if (selectedTarget == targetName) {
                                                                    selectedTarget = "Universal"
                                                                    DspNative.setTonalBalanceTarget("Universal")
                                                                }
                                                            }
                                                        }
                                                )
                                            }
                                        }
                                    }
                                },
                                onClick = {
                                    selectedTarget = targetName
                                    if (DspNative.isNativeLoaded) {
                                        try {
                                            DspNative.setTonalBalanceTarget(targetName)
                                        } catch (ignored: Throwable) {}
                                    }
                                    showTargetMenu = false
                                }
                            )
                        }
                    }
                }

                // Import Reference Audio Button
                Surface(
                    onClick = { importLauncher.launch("audio/*") },
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFF1A2230),
                    border = BorderStroke(0.6.dp, Color(0xFF38475E))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            Icons.Default.FileUpload,
                            contentDescription = "Import Reference",
                            tint = EmeraldGreen,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "IMPORT REF",
                            color = EmeraldGreen,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Zoom Toggle (Fine ±9dB vs Broad ±18dB)
                Surface(
                    onClick = { zoomFine = !zoomFine },
                    shape = RoundedCornerShape(4.dp),
                    color = if (zoomFine) AppState.themeColor.copy(alpha = 0.2f) else Color(0xFF161B24),
                    border = BorderStroke(0.5.dp, if (zoomFine) AppState.themeColor else MediumGray)
                ) {
                    Text(
                        text = if (zoomFine) "ZOOM: FINE (±9dB)" else "ZOOM: BROAD",
                        color = if (zoomFine) AppState.themeColor else LightGray,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.5.dp)
                    )
                }

                // Snapshot Compare / Freeze Controls
                Surface(
                    onClick = {
                        if (VisualizerManager.isSnapshotFrozen) {
                            VisualizerManager.clearSnapshot()
                        } else {
                            VisualizerManager.captureSnapshot(
                                label = "Snap ${selectedTarget.take(8)}",
                                targetName = selectedTarget,
                                deviation = deviation,
                                currentCurve = currentCurve,
                                bassDiffDb = bassDiff,
                                midDiffDb = midDiff,
                                highDiffDb = highDiff,
                                correlation = correlation,
                                stereoWidth = stereoWidth
                            )
                        }
                    },
                    shape = RoundedCornerShape(4.dp),
                    color = if (VisualizerManager.isSnapshotFrozen) Color(0xFF00E5FF).copy(alpha = 0.22f) else Color(0xFF161B24),
                    border = BorderStroke(0.6.dp, if (VisualizerManager.isSnapshotFrozen) Color(0xFF00E5FF) else MediumGray)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = if (VisualizerManager.isSnapshotFrozen) Icons.Default.AcUnit else Icons.Default.CameraAlt,
                            contentDescription = "Snapshot Compare",
                            tint = if (VisualizerManager.isSnapshotFrozen) Color(0xFF00E5FF) else LightGray,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (VisualizerManager.isSnapshotFrozen) "SNAP FROZEN (A/B)" else "SNAPSHOT",
                            color = if (VisualizerManager.isSnapshotFrozen) Color(0xFF00E5FF) else LightGray,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (VisualizerManager.isSnapshotFrozen) {
                    Surface(
                        onClick = { VisualizerManager.toggleSnapshotOverlay() },
                        shape = RoundedCornerShape(4.dp),
                        color = if (VisualizerManager.showSnapshotOverlay) Color(0xFF1E2838) else Color(0xFF161B24),
                        border = BorderStroke(0.5.dp, if (VisualizerManager.showSnapshotOverlay) Color(0xFF00E5FF).copy(alpha = 0.6f) else MediumGray)
                    ) {
                        Text(
                            text = if (VisualizerManager.showSnapshotOverlay) "SNAP: ON" else "SNAP: HIDDEN",
                            color = if (VisualizerManager.showSnapshotOverlay) Color(0xFF00E5FF) else LightGray.copy(alpha = 0.6f),
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.5.dp)
                        )
                    }
                }
            }

            // Right side: Expand/Fullscreen toggle if provided
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onToggleExpand != null) {
                    Surface(
                        onClick = onToggleExpand,
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFF161B24),
                        border = BorderStroke(0.5.dp, MediumGray)
                    ) {
                        Icon(
                            if (isExpanded) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = "Toggle Fullscreen",
                            tint = LightGray,
                            modifier = Modifier
                                .size(18.dp)
                                .padding(2.dp)
                        )
                    }
                }
            }
        }

        // --- THREE-BAND STATUS STRIP & CORRECTION RECOMMENDATIONS ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BandStatusCard(
                label = "SUB/BASS",
                freqRange = "20-250Hz",
                diffDb = bassDiff,
                status = bassStatus,
                modifier = Modifier.weight(1f)
            )
            BandStatusCard(
                label = "MID",
                freqRange = "250-4kHz",
                diffDb = midDiff,
                status = midStatus,
                modifier = Modifier.weight(1f)
            )
            BandStatusCard(
                label = "HIGH",
                freqRange = "4k-20kHz",
                diffDb = highDiff,
                status = highStatus,
                modifier = Modifier.weight(1f)
            )
        }

        // --- RECOMMENDATION ADVICE BAR ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 1.dp)
                .background(Color(0xFF0F131C), RoundedCornerShape(3.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val recommendationText = remember(bassDiff, midDiff, highDiff, bassStatus, midStatus, highStatus, subBassDiff, subBassStatus) {
                val issues = mutableListOf<String>()
                if (bassStatus > 0) {
                    val act = if (bassDiff > 0) "Reduce approximately ${String.format(java.util.Locale.US, "%.1f", bassDiff)} dB" else "Increase approximately ${String.format(java.util.Locale.US, "%.1f", -bassDiff)} dB"
                    issues.add("BASS ${if (bassDiff >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", bassDiff)} dB ($act)")
                }
                if (midStatus > 0) {
                    val act = if (midDiff > 0) "Reduce approximately ${String.format(java.util.Locale.US, "%.1f", midDiff)} dB" else "Increase approximately ${String.format(java.util.Locale.US, "%.1f", -midDiff)} dB"
                    issues.add("MID ${if (midDiff >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", midDiff)} dB ($act)")
                }
                if (highStatus > 0) {
                    val act = if (highDiff > 0) "Reduce approximately ${String.format(java.util.Locale.US, "%.1f", highDiff)} dB" else "Increase approximately ${String.format(java.util.Locale.US, "%.1f", -highDiff)} dB"
                    issues.add("HIGH ${if (highDiff >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", highDiff)} dB ($act)")
                }

                if (issues.isEmpty()) {
                    "✓ Master spectral energy is inside target tolerance"
                } else {
                    "Analysis: " + issues.joinToString(" • ")
                }
            }

            Text(
                text = recommendationText,
                color = when {
                    bassStatus == 2 || midStatus == 2 || highStatus == 2 -> Color(0xFFFF5252)
                    bassStatus == 1 || midStatus == 1 || highStatus == 1 -> Color(0xFFFFD54F)
                    else -> EmeraldGreen
                },
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = "Informational Only",
                color = LightGray.copy(alpha = 0.6f),
                fontSize = 6.5.sp
            )
        }

        // --- MAIN TONAL BALANCE X CANVAS (Real-Time Curves & Tolerance Envelope) ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF07090E))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { offset ->
                            val normX = (offset.x / size.width).coerceIn(0f, 1f)
                            touchXNormalized = normX
                            val b = (normX * 63).toInt().coerceIn(0, 63)
                            val f = 20f * 10f.pow(3f * b / 63f)
                            touchFreq = f
                            touchCurDb = currentCurve[b]
                            touchTargetDb = targetCurve[b]
                            touchDevDb = deviation[b]
                            tryAwaitRelease()
                            touchFreq = null
                            touchXNormalized = null
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDrag = { change, _ ->
                            val normX = (change.position.x / size.width).coerceIn(0f, 1f)
                            touchXNormalized = normX
                            val b = (normX * 63).toInt().coerceIn(0, 63)
                            val f = 20f * 10f.pow(3f * b / 63f)
                            touchFreq = f
                            touchCurDb = currentCurve[b]
                            touchTargetDb = targetCurve[b]
                            touchDevDb = deviation[b]
                        },
                        onDragEnd = {
                            touchFreq = null
                            touchXNormalized = null
                        },
                        onDragCancel = {
                            touchFreq = null
                            touchXNormalized = null
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val _animTick = renderSignal + trigger // Free-flowing 60-120 FPS continuous redraw on every hardware VSYNC
                val w = size.width
                val h = size.height

                // Visual scale mapping calibrated: -30.0 dB to +12.0 dB visual scale
                val minDb = if (zoomFine) -24f else -30f
                val maxDb = if (zoomFine) +6f else +12f
                val dbSpan = maxDb - minDb

                fun yForDb(db: Float): Float {
                    val clamped = db.coerceIn(minDb, maxDb)
                    return h - ((clamped - minDb) / dbSpan) * h
                }

                fun xForIndex(i: Int): Float {
                    return (i / 63f) * w
                }

                // 1. Draw dB horizontal grid lines
                val stepDb = if (zoomFine) 3f else 6f
                var curGridDb = minDb
                while (curGridDb <= maxDb) {
                    val y = yForDb(curGridDb)
                    drawLine(
                        color = Color(0xFF1E2533),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 0.8f
                    )
                    curGridDb += stepDb
                }

                // 2. Draw frequency vertical grid lines
                for ((normLog, isBoundary) in gridFreqSpecs) {
                    val x = normLog * w
                    drawLine(
                        color = if (isBoundary) Color(0xFF38475E) else Color(0xFF161B26),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = if (isBoundary) 1.5f else 0.8f
                    )
                }

                // 3. Draw Band Background Tint (Sub/Bass, Mid, High based on status)
                val xBassEnd = xBassEndNorm * w
                val xMidEnd = xMidEndNorm * w

                val bassColor = statusToColor(bassStatus).copy(alpha = 0.05f)
                val midColor = statusToColor(midStatus).copy(alpha = 0.05f)
                val highColor = statusToColor(highStatus).copy(alpha = 0.05f)

                drawRect(bassColor, topLeft = Offset(0f, 0f), size = Size(xBassEnd, h))
                drawRect(midColor, topLeft = Offset(xBassEnd, 0f), size = Size(xMidEnd - xBassEnd, h))
                drawRect(highColor, topLeft = Offset(xMidEnd, 0f), size = Size(w - xMidEnd, h))

                // 4. Construct Target Envelope Polygon (Upper to Lower tolerance)
                envPath.reset()
                envPath.moveTo(xForIndex(0), yForDb(upperTol[0]))
                for (i in 1..63) {
                    envPath.lineTo(xForIndex(i), yForDb(upperTol[i]))
                }
                for (i in 63 downTo 0) {
                    envPath.lineTo(xForIndex(i), yForDb(lowerTol[i]))
                }
                envPath.close()

                drawPath(envPath, brush = envBrush)
                drawPath(
                    envPath,
                    color = Color(0xFF26A69A).copy(alpha = 0.45f),
                    style = Stroke(width = 1.0f)
                )

                // 5. Draw Target Center Reference Curve (Subtle dashed line)
                targetPath.reset()
                targetPath.moveTo(xForIndex(0), yForDb(targetCurve[0]))
                for (i in 1..63) {
                    targetPath.lineTo(xForIndex(i), yForDb(targetCurve[i]))
                }
                drawPath(
                    targetPath,
                    color = Color(0xFF80CBC4).copy(alpha = 0.6f),
                    style = Stroke(
                        width = 1.2f,
                        pathEffect = targetDashEffect
                    )
                )

                // 6. Draw Deviation Shading (Fill between Current Curve and Target Envelope)
                devPath.reset()
                devPath.moveTo(xForIndex(0), yForDb(currentCurve[0]))
                for (i in 1..63) {
                    devPath.lineTo(xForIndex(i), yForDb(currentCurve[i]))
                }
                for (i in 63 downTo 0) {
                    val clampedToEnv = currentCurve[i].coerceIn(lowerTol[i], upperTol[i])
                    devPath.lineTo(xForIndex(i), yForDb(clampedToEnv))
                }
                devPath.close()
                drawPath(
                    devPath,
                    color = Color(0xFFFF5252).copy(alpha = 0.25f)
                )

                // 7. Draw Live Moving Spectrum Curve
                for (i in 0 until 63) {
                    val x1 = xForIndex(i)
                    val y1 = yForDb(currentCurve[i])
                    val x2 = xForIndex(i + 1)
                    val y2 = yForDb(currentCurve[i + 1])

                    val curVal = (currentCurve[i] + currentCurve[i + 1]) * 0.5f
                    val upVal = (upperTol[i] + upperTol[i + 1]) * 0.5f
                    val lowVal = (lowerTol[i] + lowerTol[i + 1]) * 0.5f

                    val segmentColor = when {
                        curVal > upVal + 2.0f -> Color(0xFFFF3344)
                        curVal > upVal -> Color(0xFFFFB300)
                        curVal < lowVal - 2.0f -> Color(0xFFFF5252)
                        curVal < lowVal -> Color(0xFFFFD54F)
                        else -> Color(0xFFE0F7FA)
                    }

                    drawLine(
                        color = segmentColor.copy(alpha = 0.45f),
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = 4.5f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = segmentColor,
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                }

                // 7b. Draw Frozen Comparison Snapshot Curve (if frozen and enabled)
                if (VisualizerManager.isSnapshotFrozen && VisualizerManager.showSnapshotOverlay && VisualizerManager.activeSnapshot != null) {
                    val snapCurve = VisualizerManager.activeSnapshot!!.currentCurve
                    snapPath.reset()
                    snapPath.moveTo(xForIndex(0), yForDb(snapCurve[0]))
                    for (i in 1..63) {
                        snapPath.lineTo(xForIndex(i), yForDb(snapCurve[i]))
                    }
                    drawPath(
                        snapPath,
                        color = Color(0xFF00E5FF).copy(alpha = 0.85f),
                        style = Stroke(
                            width = 2.2f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = snapDashEffect
                        )
                    )
                }

                // 8. Draw Touch Crosshair Inspection
                if (touchXNormalized != null && touchCurDb != null) {
                    val tx = touchXNormalized!! * w
                    val ty = yForDb(touchCurDb!!)
                    drawLine(
                        color = White.copy(alpha = 0.5f),
                        start = Offset(tx, 0f),
                        end = Offset(tx, h),
                        strokeWidth = 1f
                    )
                    drawCircle(
                        color = White,
                        radius = 4f,
                        center = Offset(tx, ty)
                    )
                }
            }

            // Floating Inspection Tooltip
            if (touchFreq != null && touchCurDb != null && touchDevDb != null) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFF101520).copy(alpha = 0.92f),
                    border = BorderStroke(0.6.dp, AppState.invertedAccentColor),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${touchFreq!!.toInt()} Hz",
                            color = White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Live: ${String.format(java.util.Locale.US, "%.1f", touchCurDb)} dB",
                            color = AppState.invertedAccentColor,
                            fontSize = 8.sp
                        )
                        Text(
                            text = "Target: ${String.format(java.util.Locale.US, "%.1f", touchTargetDb ?: 0f)} dB",
                            color = Color(0xFF80CBC4),
                            fontSize = 8.sp
                        )
                        val devVal = touchDevDb!!
                        Text(
                            text = "Dev: ${if (devVal >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", devVal)} dB",
                            color = if (abs(devVal) <= 2f) EmeraldGreen else if (abs(devVal) <= 4.5f) Color(0xFFFFD54F) else Color(0xFFFF5252),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Frequency scale markings at bottom
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("20Hz", color = LightGray.copy(alpha = 0.6f), fontSize = 6.5.sp)
                Text("100Hz", color = LightGray.copy(alpha = 0.6f), fontSize = 6.5.sp)
                Text("250Hz", color = Color(0xFF80CBC4), fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
                Text("1kHz", color = LightGray.copy(alpha = 0.6f), fontSize = 6.5.sp)
                Text("4kHz", color = Color(0xFF80CBC4), fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
                Text("10kHz", color = LightGray.copy(alpha = 0.6f), fontSize = 6.5.sp)
                Text("20kHz", color = LightGray.copy(alpha = 0.6f), fontSize = 6.5.sp)
            }

            // Snapshot A/B Legend Badge
            if (VisualizerManager.isSnapshotFrozen && VisualizerManager.showSnapshotOverlay && VisualizerManager.activeSnapshot != null) {
                val snap = VisualizerManager.activeSnapshot!!
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = Color(0xFF0D1420).copy(alpha = 0.88f),
                    border = BorderStroke(0.6.dp, Color(0xFF00E5FF).copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00E5FF))
                        )
                        Text(
                            text = "A (FROZEN): ${snap.label}",
                            color = Color(0xFF00E5FF),
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "|  B: LIVE DSP",
                            color = AppState.invertedAccentColor,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // --- SECONDARY TELEMETRY STRIP: Stereo Width & Phase Indicators ---
        if (showPhaseDetails) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Correlation Meter
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("CORRELATION:", color = LightGray, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF161B24))
                    ) {
                        // Center 0 line
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .align(Alignment.Center)
                                .background(DarkGray)
                        )
                        // Bar fill (-1..1 mapped to 0..1)
                        val normVal = ((correlation + 1f) * 0.5f).coerceIn(0f, 1f)
                        val barColor = when {
                            correlation >= 0.4f -> EmeraldGreen
                            correlation >= 0.0f -> Color(0xFFFFD54F)
                            else -> Color(0xFFFF5252)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(normVal)
                                .background(barColor)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        String.format(java.util.Locale.US, "%+.2f", correlation),
                        color = if (correlation >= 0f) EmeraldGreen else Color(0xFFFF5252),
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Stereo Width
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("WIDTH:", color = LightGray, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "${(stereoWidth * 100f).toInt()}%",
                        color = White,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Phase Status Tag
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = when (phaseCompat) {
                        0 -> EmeraldGreen.copy(alpha = 0.2f)
                        1 -> Color(0xFFFFD54F).copy(alpha = 0.2f)
                        else -> Color(0xFFFF5252).copy(alpha = 0.2f)
                    }
                ) {
                    Text(
                        text = when (phaseCompat) {
                            0 -> "PHASE: GOOD"
                            1 -> "PHASE: CAUTION"
                            else -> "PHASE: INVERTED"
                        },
                        color = when (phaseCompat) {
                            0 -> EmeraldGreen
                            1 -> Color(0xFFFFD54F)
                            else -> Color(0xFFFF5252)
                        },
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }

                Spacer(Modifier.width(4.dp))

                // Mono Compatibility Tag
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = if (monoCompat == 0) EmeraldGreen.copy(alpha = 0.2f) else Color(0xFFFF5252).copy(alpha = 0.2f)
                ) {
                    Text(
                        text = if (monoCompat == 0) "MONO: SAFE" else "MONO: RISK",
                        color = if (monoCompat == 0) EmeraldGreen else Color(0xFFFF5252),
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BandStatusCard(
    label: String,
    freqRange: String,
    diffDb: Float,
    status: Int,
    modifier: Modifier = Modifier
) {
    val statusColor = statusToColor(status)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = Color(0xFF131722),
        border = BorderStroke(0.7.dp, statusColor.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(freqRange, color = LightGray.copy(alpha = 0.6f), fontSize = 6.sp)
                Text(
                    text = "${if (diffDb >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", diffDb)} dB",
                    color = statusColor,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            val correctionLabel = when {
                status == 0 -> "Target OK (±0 dB)"
                diffDb > 0 -> "Reduce ~${String.format(java.util.Locale.US, "%.1f", diffDb)} dB"
                else -> "Increase ~${String.format(java.util.Locale.US, "%.1f", -diffDb)} dB"
            }
            Text(
                text = correctionLabel,
                color = if (status == 0) EmeraldGreen.copy(alpha = 0.85f) else statusColor,
                fontSize = 6.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

private fun statusToColor(status: Int): Color {
    return when (status) {
        0 -> EmeraldGreen        // Inside Target
        1 -> Color(0xFFFFD54F)  // Yellow: Slightly outside
        else -> Color(0xFFFF5252) // Red: Significantly outside
    }
}

// Background Reference Import Worker
private fun kotlinx.coroutines.CoroutineScope.launchImport(
    context: Context,
    uri: Uri,
    onComplete: (Boolean, String) -> Unit
) {
    launch(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver
            val inputStream = contentResolver.openInputStream(uri) ?: return@launch
            val fileName = "ref_${System.currentTimeMillis()}.tmp"
            val tempFile = File(context.cacheDir, fileName)
            FileOutputStream(tempFile).use { out ->
                inputStream.copyTo(out)
            }
            inputStream.close()

            // Derive display name from URI
            val cleanName = "Ref: " + (uri.lastPathSegment?.substringAfterLast('/')?.take(14) ?: "Custom")

            val success = if (DspNative.isNativeLoaded) {
                DspNative.importTonalBalanceReference(tempFile.absolutePath, cleanName)
            } else false

            tempFile.delete()

            withContext(Dispatchers.Main) {
                onComplete(success, cleanName)
            }
        } catch (e: Throwable) {
            withContext(Dispatchers.Main) {
                onComplete(false, "")
            }
        }
    }
}
