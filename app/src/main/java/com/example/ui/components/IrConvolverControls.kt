package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.R
import com.example.audio.IRImportResult
import com.example.audio.IRLibraryEntry
import com.example.audio.IRLibraryManager
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun IrConvolverControls(
    module: DspModuleState? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params
    val sMap = module?.stringParams

    fun <T> wrapIr(block: () -> T): T = DspNative.withInstance(12, slotId, block)

    var loadedName by remember(stateKey) {
        mutableStateOf(
            sMap?.get("loadedName")
                ?: if (!isClone) AppState.irLoadedName else context.getString(R.string.ir_no_file_loaded)
        )
    }
    var loadedChannels by remember(stateKey) {
        mutableIntStateOf(pMap?.get("loadedChannels")?.toInt() ?: if (!isClone) AppState.irLoadedChannels else 0)
    }
    var loadedSampleRate by remember(stateKey) {
        mutableIntStateOf(pMap?.get("loadedSampleRate")?.toInt() ?: if (!isClone) AppState.irLoadedSampleRate else 0)
    }
    var loadedLengthMs by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("loadedLengthMs") ?: if (!isClone) AppState.irLoadedLengthMs else 0f)
    }
    var loadedResampled by remember(stateKey) {
        mutableStateOf((pMap?.get("loadedWasResampled") ?: if (!isClone && AppState.irLoadedWasResampled) 1f else 0f) > 0.5f)
    }

    var mode by remember(stateKey) {
        mutableIntStateOf(pMap?.get("mode")?.toInt() ?: if (!isClone) AppState.irConvolverMode else 1)
    }
    var dryWet by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("mix") ?: if (!isClone) AppState.irDryWetMix else 1.0f)
    }
    var gainDb by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("gainDb") ?: if (!isClone) AppState.irConvolverGainDb else 0.0f)
    }
    var delayLMs by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("delayL") ?: if (!isClone) AppState.irConvolverDelayLMs else 0.0f)
    }
    var delayRMs by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("delayR") ?: if (!isClone) AppState.irConvolverDelayRMs else 0.0f)
    }
    var bypassed by remember(stateKey) {
        mutableStateOf(module?.bypassed ?: AppState.irConvolverBypass)
    }

    // JdspImpResToolbox extraction controls
    var procMode by remember(stateKey) {
        mutableIntStateOf(pMap?.get("procMode")?.toInt() ?: if (!isClone) AppState.irProcessingMode else 0)
    }
    var startCutDb by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("startCutDb") ?: if (!isClone) AppState.irStartCutDb else -80.0f)
    }
    var endCutDb by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("endCutDb") ?: if (!isClone) AppState.irEndCutDb else -80.0f)
    }
    var normalizeIr by remember(stateKey) {
        mutableStateOf((pMap?.get("normalizeIr") ?: if (!isClone && AppState.irNormalize) 1f else 0f) > 0.5f)
    }

    // Post-Convolver James DSP Vacuum Tube stage
    var tubeEnabled by remember(stateKey) {
        mutableStateOf((pMap?.get("tubeEnabled") ?: if (!isClone && AppState.irTubeEnabled) 1f else 0f) > 0.5f)
    }
    var tubeDriveDb by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("tubeDriveDb") ?: if (!isClone) AppState.irTubeDriveDb else 0.0f)
    }
    var tubeFatness by remember(stateKey) {
        mutableFloatStateOf(pMap?.get("tubeFatness") ?: if (!isClone) AppState.irTubeFatness else 0.40f)
    }

    // Extracted telemetry + waveform + tonal curve
    var peakDb by remember(stateKey) { mutableFloatStateOf(-120f) }
    var rmsDb by remember(stateKey) { mutableFloatStateOf(-120f) }
    var centroidHz by remember(stateKey) { mutableFloatStateOf(0f) }
    var decayTailMs by remember(stateKey) { mutableFloatStateOf(0f) }
    var tonalCurve by remember(stateKey) { mutableStateOf(FloatArray(64)) }
    var waveMin by remember(stateKey) { mutableStateOf(FloatArray(64)) }
    var waveMax by remember(stateKey) { mutableStateOf(FloatArray(64)) }

    var libraryEntries by remember { mutableStateOf(emptyList<IRLibraryEntry>()) }
    var pendingRawPrompt by remember { mutableStateOf<IRImportResult.NeedsRawParams?>(null) }

    fun refreshProfileFromNative() {
        if (!DspNative.isNativeLoaded) return
        val tele = FloatArray(14)
        val spec = FloatArray(64)
        val wMin = FloatArray(64)
        val wMax = FloatArray(64)
        wrapIr {
            DspNative.getIrTelemetry(tele)
            DspNative.getIrTonalCurve(spec)
            DspNative.getIrWaveform(wMin, wMax)
        }
        if (tele[0] > 0.5f) {
            val nativeName = wrapIr { DspNative.getIrLoadedName() }
            if (nativeName.isNotBlank() && nativeName != "Nenhum IR carregado") {
                loadedName = nativeName
            }
            loadedSampleRate = tele[1].toInt()
            loadedChannels = tele[2].toInt()
            loadedLengthMs = tele[3]
            loadedResampled = tele[5] > 0.5f
            peakDb = tele[8]
            rmsDb = tele[9]
            centroidHz = tele[10]
            decayTailMs = tele[11]
            tonalCurve = spec
            waveMin = wMin
            waveMax = wMax
        }
    }

    fun applyLoadedMetadata(entry: IRLibraryEntry) {
        loadedName = entry.name
        loadedChannels = entry.channels
        loadedSampleRate = entry.sampleRate
        loadedLengthMs = entry.lengthMs
        loadedResampled = entry.wasResampled
        peakDb = entry.peakDb
        rmsDb = entry.rmsDb
        centroidHz = entry.centroidHz
        decayTailMs = entry.decayTailMs

        sMap?.put("loadedName", entry.name)
        pMap?.put("loadedChannels", entry.channels.toFloat())
        pMap?.put("loadedSampleRate", entry.sampleRate.toFloat())
        pMap?.put("loadedLengthMs", entry.lengthMs)
        pMap?.put("loadedLengthSamples", entry.lengthSamples.toFloat())
        pMap?.put("loadedWasResampled", if (entry.wasResampled) 1f else 0f)

        if (!isClone) {
            AppState.irLoadedName = entry.name
            AppState.irLoadedPath = entry.filePath
            AppState.irLoadedChannels = entry.channels
            AppState.irLoadedSampleRate = entry.sampleRate
            AppState.irLoadedLengthMs = entry.lengthMs
            AppState.irLoadedLengthSamples = entry.lengthSamples
            AppState.irLoadedWasResampled = entry.wasResampled
        }
        refreshProfileFromNative()
        libraryEntries = IRLibraryManager.libraryItems.toList()
    }

    LaunchedEffect(stateKey) {
        IRLibraryManager.init(context)
        libraryEntries = IRLibraryManager.libraryItems.toList()
        if (DspNative.isNativeLoaded) {
            wrapIr {
                DspNative.setIrBypass(bypassed)
                DspNative.setIrMode(mode)
                DspNative.setIrDryWet(dryWet)
                DspNative.setIrGain(gainDb)
                DspNative.setIrDelay(delayLMs, delayRMs)
                DspNative.setIrProcessingParams(procMode, startCutDb, endCutDb, normalizeIr)
                DspNative.setIrTubeParams(tubeEnabled, tubeDriveDb, tubeFatness)
            }
            refreshProfileFromNative()
        }
    }

    val irFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            when (val res = IRLibraryManager.importIrUri(context, uri, slotId = slotId)) {
                is IRImportResult.Loaded -> {
                    applyLoadedMetadata(res.entry)
                    Toast.makeText(context, "IR carregado: ${res.entry.name}", Toast.LENGTH_SHORT).show()
                }
                is IRImportResult.NeedsRawParams -> pendingRawPrompt = res
                is IRImportResult.Error -> {
                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    pendingRawPrompt?.let { pending ->
        RawIrsParamsDialog(
            pending = pending,
            onDismiss = {
                IRLibraryManager.discardPendingFile(pending.filePath)
                pendingRawPrompt = null
            },
            onConfirm = { sampleRate, isFloat32, channels ->
                pendingRawPrompt = null
                scope.launch {
                    val entry = IRLibraryManager.confirmRawImport(
                        context = context,
                        filePath = pending.filePath,
                        displayName = pending.displayName,
                        sampleRate = sampleRate,
                        isFloat32 = isFloat32,
                        channels = channels,
                        slotId = slotId
                    )
                    if (entry != null) {
                        applyLoadedMetadata(entry)
                        Toast.makeText(context, "IRS carregado: ${entry.name}", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Falha ao carregar IRS cru.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ir_convolver_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header: Title + Bypass
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SurroundSound,
                                contentDescription = stringResource(R.string.ir_convolver_title),
                                tint = colors.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.ir_convolver_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.ir_convolver_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ir_bypass_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (bypassed) colors.error else colors.onSurfaceVariant
                        )
                        Switch(
                            checked = bypassed,
                            onCheckedChange = { next ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                bypassed = next
                                module?.bypassed = next
                                if (!isClone) AppState.irConvolverBypass = next
                                wrapIr { DspNative.setIrBypass(next) }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ir_bypass_switch")
                        )
                    }
                }

                // Loaded IR info + "Carregar IR" button
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceContainerHigh,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (loadedChannels > 0 && !bypassed) colors.primary
                                            else colors.outline
                                        )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = loadedName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (loadedChannels > 0 && loadedSampleRate > 0) {
                                val channelText = when (loadedChannels) {
                                    1 -> "1 ch (Mono)"
                                    2 -> "2 ch (Stereo)"
                                    else -> "$loadedChannels ch (True Stereo)"
                                }
                                val resampledTag = if (loadedResampled) " • SRC" else ""
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%s • %d Hz • %.1f ms%s",
                                        channelText,
                                        loadedSampleRate,
                                        loadedLengthMs,
                                        resampledTag
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = colors.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.ir_no_file_loaded),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                irFilePicker.launch(arrayOf("audio/*", "application/octet-stream", "*/*"))
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ir_load_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = stringResource(R.string.ir_load_button),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.ir_load_button),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Local IR library quick chips
                if (libraryEntries.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        libraryEntries.forEach { entry ->
                            val selected = entry.name == loadedName && loadedChannels > 0
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    scope.launch {
                                        val loaded = IRLibraryManager.loadSavedEntry(entry, slotId = slotId)
                                        if (loaded != null) {
                                            applyLoadedMetadata(loaded)
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        text = entry.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remover ${entry.name}",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                IRLibraryManager.deleteEntry(context, entry)
                                                libraryEntries = IRLibraryManager.libraryItems.toList()
                                            }
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                if (loadedChannels > 0 && loadedSampleRate > 0) {
                    IrProfileVisualizerCard(
                        waveMin = waveMin,
                        waveMax = waveMax,
                        tonalCurve = tonalCurve,
                        peakDb = peakDb,
                        rmsDb = rmsDb,
                        centroidHz = centroidHz,
                        decayTailMs = decayTailMs,
                        tubeEnabled = tubeEnabled
                    )
                }

                // Extraction & Conditioning (JdspImpResToolbox)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceContainerHigh,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.ir_proc_section_title),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.ir_normalize_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurface
                                )
                                Switch(
                                    checked = normalizeIr,
                                    onCheckedChange = { next ->
                                        normalizeIr = next
                                        pMap?.put("normalizeIr", if (next) 1f else 0f)
                                        if (!isClone) AppState.irNormalize = next
                                        wrapIr {
                                            DspNative.setIrProcessingParams(procMode, startCutDb, endCutDb, next)
                                        }
                                        refreshProfileFromNative()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ir_normalize_switch")
                                )
                            }
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val procModes = listOf(
                                0 to stringResource(R.string.ir_proc_original),
                                1 to stringResource(R.string.ir_proc_trim),
                                2 to stringResource(R.string.ir_proc_mps)
                            )
                            val procTags = listOf("ir_proc_original", "ir_proc_trim", "ir_proc_mps")
                            procModes.forEachIndexed { idx, (idVal, label) ->
                                SegmentedButton(
                                    selected = procMode == idVal,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        procMode = idVal
                                        pMap?.put("procMode", idVal.toFloat())
                                        if (!isClone) AppState.irProcessingMode = idVal
                                        wrapIr {
                                            DspNative.setIrProcessingParams(idVal, startCutDb, endCutDb, normalizeIr)
                                        }
                                        refreshProfileFromNative()
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = procModes.size),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag(procTags[idx])
                                ) {
                                    Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                                }
                            }
                        }

                        if (procMode == 1) {
                            IrParamSlider(
                                label = stringResource(R.string.ir_start_cut_label),
                                valueText = String.format(Locale.US, "%.0f dB", startCutDb),
                                value = startCutDb,
                                valueRange = -120f..-6f,
                                sliderTag = "ir_start_cut_slider",
                                onValueChange = { next ->
                                    startCutDb = next
                                    pMap?.put("startCutDb", next)
                                    if (!isClone) AppState.irStartCutDb = next
                                    wrapIr {
                                        DspNative.setIrProcessingParams(procMode, next, endCutDb, normalizeIr)
                                    }
                                    refreshProfileFromNative()
                                },
                                onReset = {
                                    startCutDb = -80f
                                    pMap?.put("startCutDb", -80f)
                                    if (!isClone) AppState.irStartCutDb = -80f
                                    wrapIr {
                                        DspNative.setIrProcessingParams(procMode, -80f, endCutDb, normalizeIr)
                                    }
                                    refreshProfileFromNative()
                                }
                            )
                        }

                        if (procMode == 1 || procMode == 2) {
                            IrParamSlider(
                                label = stringResource(R.string.ir_end_cut_label),
                                valueText = String.format(Locale.US, "%.0f dB", endCutDb),
                                value = endCutDb,
                                valueRange = -120f..-6f,
                                sliderTag = "ir_end_cut_slider",
                                onValueChange = { next ->
                                    endCutDb = next
                                    pMap?.put("endCutDb", next)
                                    if (!isClone) AppState.irEndCutDb = next
                                    wrapIr {
                                        DspNative.setIrProcessingParams(procMode, startCutDb, next, normalizeIr)
                                    }
                                    refreshProfileFromNative()
                                },
                                onReset = {
                                    endCutDb = -80f
                                    pMap?.put("endCutDb", -80f)
                                    if (!isClone) AppState.irEndCutDb = -80f
                                    wrapIr {
                                        DspNative.setIrProcessingParams(procMode, startCutDb, -80f, normalizeIr)
                                    }
                                    refreshProfileFromNative()
                                }
                            )
                        }
                    }
                }

                // Mode selector: Mono (1x1), Stereo (1x2), True Stereo (2x2 / 2x4x2)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.ir_mode_label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val modes = listOf(
                            0 to stringResource(R.string.ir_mode_mono),
                            1 to stringResource(R.string.ir_mode_stereo),
                            2 to stringResource(R.string.ir_mode_true_stereo)
                        )
                        val tags = listOf("ir_mode_mono", "ir_mode_stereo", "ir_mode_true_stereo")
                        modes.forEachIndexed { index, (modeId, label) ->
                            SegmentedButton(
                                selected = mode == modeId,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    mode = modeId
                                    pMap?.put("mode", modeId.toFloat())
                                    if (!isClone) AppState.irConvolverMode = modeId
                                    wrapIr { DspNative.setIrMode(modeId) }
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(tags[index])
                            ) {
                                Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Core Convolver Sliders
                IrParamSlider(
                    label = stringResource(R.string.ir_dry_wet_label),
                    valueText = String.format(Locale.US, "%.2f (%d%%)", dryWet, (dryWet * 100f).toInt()),
                    value = dryWet,
                    valueRange = 0f..1f,
                    sliderTag = "ir_dry_wet_slider",
                    onValueChange = { next ->
                        dryWet = next
                        pMap?.put("mix", next)
                        if (!isClone) AppState.irDryWetMix = next
                        wrapIr { DspNative.setIrDryWet(next) }
                    },
                    onReset = {
                        dryWet = 1.0f
                        pMap?.put("mix", 1.0f)
                        if (!isClone) AppState.irDryWetMix = 1.0f
                        wrapIr { DspNative.setIrDryWet(1.0f) }
                    }
                )

                IrParamSlider(
                    label = stringResource(R.string.ir_gain_label),
                    valueText = String.format(Locale.US, "%+.1f dB", gainDb),
                    value = gainDb,
                    valueRange = -12f..12f,
                    sliderTag = "ir_gain_slider",
                    onValueChange = { next ->
                        gainDb = next
                        pMap?.put("gainDb", next)
                        if (!isClone) AppState.irConvolverGainDb = next
                        wrapIr { DspNative.setIrGain(next) }
                    },
                    onReset = {
                        gainDb = 0.0f
                        pMap?.put("gainDb", 0.0f)
                        if (!isClone) AppState.irConvolverGainDb = 0.0f
                        wrapIr { DspNative.setIrGain(0.0f) }
                    }
                )

                IrParamSlider(
                    label = stringResource(R.string.ir_delay_l_label),
                    valueText = String.format(Locale.US, "%.1f ms", delayLMs),
                    value = delayLMs,
                    valueRange = 0f..200f,
                    sliderTag = "ir_delay_l_slider",
                    onValueChange = { next ->
                        delayLMs = next
                        pMap?.put("delayL", next)
                        if (!isClone) AppState.irConvolverDelayLMs = next
                        wrapIr { DspNative.setIrDelay(next, delayRMs) }
                    },
                    onReset = {
                        delayLMs = 0.0f
                        pMap?.put("delayL", 0.0f)
                        if (!isClone) AppState.irConvolverDelayLMs = 0.0f
                        wrapIr { DspNative.setIrDelay(0.0f, delayRMs) }
                    }
                )

                IrParamSlider(
                    label = stringResource(R.string.ir_delay_r_label),
                    valueText = String.format(Locale.US, "%.1f ms", delayRMs),
                    value = delayRMs,
                    valueRange = 0f..200f,
                    sliderTag = "ir_delay_r_slider",
                    onValueChange = { next ->
                        delayRMs = next
                        pMap?.put("delayR", next)
                        if (!isClone) AppState.irConvolverDelayRMs = next
                        wrapIr { DspNative.setIrDelay(delayLMs, next) }
                    },
                    onReset = {
                        delayRMs = 0.0f
                        pMap?.put("delayR", 0.0f)
                        if (!isClone) AppState.irConvolverDelayRMs = 0.0f
                        wrapIr { DspNative.setIrDelay(delayLMs, 0.0f) }
                    }
                )

                // Post-Convolver Vacuum Tube stage (James DSP vacuumTube.c)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (tubeEnabled) colors.tertiary.copy(alpha = 0.65f) else colors.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.ir_tube_section_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tubeEnabled) colors.tertiary else colors.onSurface
                                )
                                Text(
                                    text = "6-Band LR2 • Harmônicos Pares + Saturação Triodo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = tubeEnabled,
                                onCheckedChange = { next ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    tubeEnabled = next
                                    pMap?.put("tubeEnabled", if (next) 1f else 0f)
                                    if (!isClone) AppState.irTubeEnabled = next
                                    wrapIr { DspNative.setIrTubeParams(next, tubeDriveDb, tubeFatness) }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ir_tube_switch")
                            )
                        }

                        IrParamSlider(
                            label = stringResource(R.string.ir_tube_drive_label),
                            valueText = String.format(Locale.US, "%+.1f dB", tubeDriveDb),
                            value = tubeDriveDb,
                            valueRange = -3f..12f,
                            sliderTag = "ir_tube_drive_slider",
                            onValueChange = { next ->
                                tubeDriveDb = next
                                pMap?.put("tubeDriveDb", next)
                                if (!isClone) AppState.irTubeDriveDb = next
                                wrapIr { DspNative.setIrTubeParams(tubeEnabled, next, tubeFatness) }
                            },
                            onReset = {
                                tubeDriveDb = 0.0f
                                pMap?.put("tubeDriveDb", 0.0f)
                                if (!isClone) AppState.irTubeDriveDb = 0.0f
                                wrapIr { DspNative.setIrTubeParams(tubeEnabled, 0.0f, tubeFatness) }
                            }
                        )

                        IrParamSlider(
                            label = stringResource(R.string.ir_tube_fatness_label),
                            valueText = String.format(Locale.US, "%d%%", (tubeFatness * 100f).toInt()),
                            value = tubeFatness,
                            valueRange = 0f..1f,
                            sliderTag = "ir_tube_fatness_slider",
                            onValueChange = { next ->
                                tubeFatness = next
                                pMap?.put("tubeFatness", next)
                                if (!isClone) AppState.irTubeFatness = next
                                wrapIr { DspNative.setIrTubeParams(tubeEnabled, tubeDriveDb, next) }
                            },
                            onReset = {
                                tubeFatness = 0.40f
                                pMap?.put("tubeFatness", 0.40f)
                                if (!isClone) AppState.irTubeFatness = 0.40f
                                wrapIr { DspNative.setIrTubeParams(tubeEnabled, tubeDriveDb, 0.40f) }
                            }
                        )
                    }
                }
            }
        }
    }
}
