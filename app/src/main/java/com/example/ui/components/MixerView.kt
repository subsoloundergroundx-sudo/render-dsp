package com.example.ui.components

import kotlinx.coroutines.launch

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AudioEngineManager
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.copyUriToTempFile
import com.example.createDspModuleState
import com.example.ui.theme.AppVisualTheme
import com.example.ui.theme.Pixel16BevelHighlight
import com.example.ui.theme.Pixel16BevelShadow
import com.example.ui.theme.pixelBevelBorder
import com.example.ui.theme.isPixel16Bit
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.*

/**
 * State representing a single track in the Multi-track Mixer
 */
class MixerTrackState(
    var id: Int,
    initialName: String,
    val color: Color = getTrackColor(id),
    initialVolume: Float = 1.0f,
    initialPan: Float = 0.0f,
    initialMuted: Boolean = false,
    initialSoloed: Boolean = false,
    initialLooping: Boolean = true
) {
    val stableKey: Long = nextStableKey.incrementAndGet()
    var name by mutableStateOf(initialName)
    var volume by mutableFloatStateOf(initialVolume)
    var pan by mutableFloatStateOf(initialPan) // -1.0 (L) to +1.0 (R)
    var isMuted by mutableStateOf(initialMuted)
    var isSoloed by mutableStateOf(initialSoloed)
    var isLooping by mutableStateOf(initialLooping)
    var playhead by mutableFloatStateOf(0f)
    var peakL by mutableFloatStateOf(0f)
    var peakR by mutableFloatStateOf(0f)
    var audioFileName by mutableStateOf<String?>(null)
    var syncedGroup by mutableStateOf<String?>(null)
    var minPeaks by mutableStateOf(FloatArray(0))
    var maxPeaks by mutableStateOf(FloatArray(0))
    var rmsPeaks by mutableStateOf(FloatArray(0))
    var waveformPeaks by mutableStateOf<List<Float>>(emptyList())
    var audacityScaleMode by mutableStateOf(AudacityWaveformScaleMode.LINEAR)
    var showClipping by mutableStateOf(true)

    // Exactly 10 compact DSP slots per track
    val dspSlots: SnapshotStateList<DspModuleState?> = mutableStateListOf<DspModuleState?>().apply {
        repeat(10) { add(null) }
    }

    companion object {
        private val nextStableKey = AtomicLong(0L)

        fun getTrackColor(index: Int): Color {
            val palette = listOf(
                Color(0xFF38BDF8), // Studio Sky
                Color(0xFFE57373), // Console Red
                Color(0xFFF59E0B), // Warm Amber
                Color(0xFF34D399), // Bus Emerald
                Color(0xFFA78BFA), // Aux Violet
                Color(0xFFFB923C), // Copper Orange
                Color(0xFF60A5FA), // Slate Blue
                Color(0xFF2DD4BF)  // Teal
            )
            return palette[index % palette.size]
        }
    }
}

private fun loadTrackWaveform(trackIndex: Int, track: MixerTrackState) {
    val wavePoints = AppState.renderSettings.waveformDetailLevel.points
    val detail = DspNative.getTrackWaveformDetail(trackIndex, wavePoints)
    if (detail.isNotEmpty() && detail.size >= wavePoints * 3) {
        val newMin = FloatArray(wavePoints)
        val newMax = FloatArray(wavePoints)
        val newRms = FloatArray(wavePoints)
        for (p in 0 until wavePoints) {
            newMin[p] = detail[p * 3 + 0]
            newMax[p] = detail[p * 3 + 1]
            newRms[p] = detail[p * 3 + 2]
        }
        track.minPeaks = newMin
        track.maxPeaks = newMax
        track.rmsPeaks = newRms
        track.waveformPeaks = newMax.toList()
    } else {
        val realPeaks = DspNative.getTrackWaveform(trackIndex, wavePoints)
        if (realPeaks.isNotEmpty() && realPeaks.any { it > 0.001f }) {
            track.waveformPeaks = realPeaks.toList()
            track.maxPeaks = realPeaks
            track.minPeaks = FloatArray(wavePoints) { -realPeaks[it] }
            track.rmsPeaks = FloatArray(wavePoints) { realPeaks[it] * 0.45f }
        }
    }
}

/**
 * Mobile Mixer View
 */
@Composable
fun MixerView(
    context: Context,
    tracks: SnapshotStateList<MixerTrackState>,
    isPlaying: Boolean,
    playbackProgress: Float,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    onRenderDspEditor: @Composable (module: DspModuleState, onBypassToggle: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var showInsertSelectorFor by remember { mutableStateOf<Pair<Int, Int>?>(null) } // (trackIndex, slotIndex)
    var activeModalEditorFor by remember { mutableStateOf<Pair<Int, Int>?>(null) } // (trackIndex, slotIndex)
    var trackToRename by remember { mutableStateOf<MixerTrackState?>(null) }
    var trackPendingStemLoad by remember { mutableStateOf<Int?>(null) }
    var showConfirmClearDeskDialog by remember { mutableStateOf(false) }
    var trackToRemove by remember { mutableStateOf<Pair<Int, MixerTrackState>?>(null) }

    fun initializeMixer() {
        tracks.clear()
        DspNative.clearTracks()
    }

    fun removeTrack(trackIndex: Int) {
        if (trackIndex in 0 until tracks.size) {
            tracks.removeAt(trackIndex)
            DspNative.removeTrack(trackIndex)
            tracks.forEachIndexed { idx, trk -> trk.id = idx }
        }
    }

    fun handleAddTrackButton(actionType: String = "empty", folderUri: Uri? = null) {
        if (actionType == "import_folder" && folderUri != null) {
            val rootDoc = DocumentFile.fromTreeUri(context, folderUri)
            if (rootDoc != null && rootDoc.isDirectory) {
                val stemFiles = rootDoc.listFiles().filter { doc ->
                    val name = doc.name?.lowercase() ?: ""
                    name.endsWith(".wav") || name.endsWith(".mp3") || name.endsWith(".flac") || name.endsWith(".ogg")
                }
                for (doc in stemFiles) {
                    val nextId = tracks.size
                    val baseName = doc.name?.substringBeforeLast('.') ?: "Stem ${nextId + 1}"
                    val trk = MixerTrackState(nextId, baseName)
                    val localPath = copyUriToTempFile(context, doc.uri)
                    DspNative.addTrack(baseName)
                    if (localPath != null && DspNative.loadTrackAudioFile(nextId, localPath)) {
                        trk.audioFileName = doc.name ?: baseName
                        loadTrackWaveform(nextId, trk)
                    }
                    tracks.add(trk)
                }
            }
        } else {
            val nextId = tracks.size
            val name = "Track ${nextId + 1}"
            DspNative.addTrack(name)
            tracks.add(MixerTrackState(nextId, name))
        }
    }

    val importCoroutineScope = rememberCoroutineScope()
    val stemsZipOrAudioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val docName = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, uri)?.name
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "Stem"

        if (docName.endsWith(".zip", ignoreCase = true)) {
            importCoroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val tempDir = java.io.File(context.cacheDir, "RenderDSP_Stems_${System.currentTimeMillis()}")
                try {
                    tempDir.mkdirs()
                    val canonicalDest = tempDir.canonicalPath
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        java.util.zip.ZipInputStream(java.io.BufferedInputStream(inputStream)).use { zis ->
                            var entry = zis.nextEntry
                            val buffer = ByteArray(8192)
                            while (entry != null) {
                                if (!entry.isDirectory && !entry.name.contains("__MACOSX")) {
                                    val entryName = java.io.File(entry.name).name
                                    val lower = entryName.lowercase()
                                    if (!entryName.startsWith("._") && !entryName.startsWith(".") &&
                                        (lower.endsWith(".wav") || lower.endsWith(".mp3") || lower.endsWith(".flac") ||
                                        lower.endsWith(".ogg") || lower.endsWith(".m4a") || lower.endsWith(".aac"))
                                    ) {
                                        val outFile = java.io.File(tempDir, entryName)
                                        if (outFile.canonicalPath.startsWith(canonicalDest)) {
                                            java.io.FileOutputStream(outFile).use { fos ->
                                                var len: Int
                                                while (zis.read(buffer).also { len = it } > 0) {
                                                    fos.write(buffer, 0, len)
                                                }
                                            }
                                        }
                                    }
                                }
                                zis.closeEntry()
                                entry = zis.nextEntry
                            }
                        }
                    }

                    val audioFiles = tempDir.listFiles()?.filter { f ->
                        val l = f.name.lowercase()
                        f.isFile && (l.endsWith(".wav") || l.endsWith(".mp3") || l.endsWith(".flac") ||
                            l.endsWith(".ogg") || l.endsWith(".m4a") || l.endsWith(".aac"))
                    }?.sortedBy { it.name } ?: emptyList()

                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        if (audioFiles.isEmpty()) {
                            android.widget.Toast.makeText(context, "Nenhum arquivo de áudio encontrado no ZIP", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            audioFiles.forEach { audioFile ->
                                val trackIdx = tracks.size
                                val trackName = audioFile.nameWithoutExtension
                                val newTrack = MixerTrackState(
                                    id = trackIdx,
                                    initialName = trackName
                                ).apply {
                                    audioFileName = audioFile.name
                                    syncedGroup = "Projeto_Principal"
                                }
                                tracks.add(newTrack)
                                DspNative.addTrack(trackName)
                                if (DspNative.loadTrackAudioFile(trackIdx, audioFile.absolutePath)) {
                                    loadTrackWaveform(trackIdx, newTrack)
                                }
                            }
                            android.widget.Toast.makeText(context, "${audioFiles.size} stems importados do ZIP", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    tempDir.deleteRecursively()
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Falha ao extrair o arquivo ZIP: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            }
        } else {
            val path = copyUriToTempFile(context, uri)
            if (path != null) {
                val trackIdx = tracks.size
                val trackName = docName.substringBeforeLast('.')
                val newTrack = MixerTrackState(
                    id = trackIdx,
                    initialName = trackName
                ).apply {
                    audioFileName = docName
                }
                tracks.add(newTrack)
                DspNative.addTrack(trackName)
                if (DspNative.loadTrackAudioFile(trackIdx, path)) {
                    loadTrackWaveform(trackIdx, newTrack)
                }
            }
        }
    }

    val stemPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val trackIdx = trackPendingStemLoad
        if (uri != null && trackIdx != null && trackIdx in 0 until tracks.size) {
            val path = copyUriToTempFile(context, uri)
            if (path != null) {
                val success = DspNative.loadTrackAudioFile(trackIdx, path)
                if (success) {
                    val track = tracks[trackIdx]
                    val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "Stem #${trackIdx + 1}"
                    track.audioFileName = fileName
                    loadTrackWaveform(trackIdx, track)
                }
            }
        }
        trackPendingStemLoad = null
    }

    val reusablePeakBuffer = remember { FloatArray(2) }
    var showSidechainMatrixDialog by remember { mutableStateOf(false) }

    // Real-time telemetry polling gated on playback (decays smoothly to rest when paused)
    LaunchedEffect(isPlaying, tracks.size) {
        if (tracks.isEmpty()) return@LaunchedEffect
        if (!isPlaying) {
            var anyActive = true
            while (isActive && anyActive) {
                anyActive = false
                tracks.forEach { track ->
                    track.playhead = playbackProgress
                    if (track.peakL > 0.002f || track.peakR > 0.002f) {
                        track.peakL *= 0.78f
                        track.peakR *= 0.78f
                        anyActive = true
                    } else {
                        track.peakL = 0f
                        track.peakR = 0f
                    }
                }
                if (anyActive) delay(33)
            }
            return@LaunchedEffect
        }
        while (isActive) {
            tracks.forEachIndexed { index, track ->
                val pos = DspNative.getTrackPosition(index)
                track.playhead = if (pos > 0f) pos else playbackProgress
                if (DspNative.getTrackPeaksInto(index, reusablePeakBuffer)) {
                    track.peakL = reusablePeakBuffer[0].coerceIn(0f, 1.5f)
                    track.peakR = reusablePeakBuffer[1].coerceIn(0f, 1.5f)
                }
            }
            delay(33)
        }
    }

    val cs = MaterialTheme.colorScheme
    val deskBg = if (AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO) cs.background else Color(0xFF0A0C10)
    val panelSurface = if (AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO) cs.surface else Color(0xFF12151C)
    val panelBorder = if (AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO) cs.outline.copy(alpha = 0.4f) else Color(0xFF232834)
    val accent = AppState.invertedAccentColor

    Box(modifier = modifier.fillMaxSize().background(deskBg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Mixer Header Summary Bar
            MixerTopInfoBar(
                trackCount = tracks.size,
                onAddTrack = { handleAddTrackButton("empty") },
                onImportStemsFolder = {
                    stemsZipOrAudioPickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "audio/*"))
                },
                onInitializeMixer = { showConfirmClearDeskDialog = true },
                onOpenSidechainMatrix = { showSidechainMatrixDialog = true }
            )

            // Empty Desk State aligned with studio console aesthetic
            if (tracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(panelSurface)
                            .border(1.dp, panelBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 24.dp, vertical = 28.dp)
                    ) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(32.dp)
                        )

                        Spacer(Modifier.height(12.dp))

                        Text(
                            text = "Nenhuma faixa no Mixer",
                            color = cs.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        )

                        Spacer(Modifier.height(6.dp))

                        Text(
                            text = "Crie uma faixa vazia ou importe stems (WAV, MP3, FLAC ou ZIP) para rotear EQ, dinâmica e sidechain.",
                            color = cs.onSurface.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 17.sp
                        )

                        Spacer(Modifier.height(20.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { handleAddTrackButton("empty") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Nova Faixa", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    stemsZipOrAudioPickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "audio/*"))
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.onSurface),
                                border = BorderStroke(1.dp, panelBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Importar Stems", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }
            } else {
                // Scrollable Channel Strips
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(tracks, key = { _, track -> track.stableKey }) { trackIndex, track ->
                        MixerChannelStrip(
                            trackIndex = trackIndex,
                            track = track,
                            isPlaying = isPlaying,
                            onRenameClick = { trackToRename = track },
                            onLoadStemClick = {
                                trackPendingStemLoad = trackIndex
                                stemPickerLauncher.launch(arrayOf("audio/*", "application/ogg", "*/*"))
                            },
                            onRemoveTrackClick = {
                                trackToRemove = Pair(trackIndex, track)
                            },
                            onEmptySlotClick = { slotIdx ->
                                showInsertSelectorFor = Pair(trackIndex, slotIdx)
                            },
                            onInsertedSlotClick = { slotIdx ->
                                activeModalEditorFor = Pair(trackIndex, slotIdx)
                            },
                            onRemoveSlotPlugin = { slotIdx ->
                                track.dspSlots[slotIdx] = null
                                val activeMods = track.dspSlots.filterNotNull()
                                DspNative.syncTrackDspChain(
                                    trackIndex = trackIndex,
                                    moduleIds = activeMods.map { it.id }.toIntArray(),
                                    bypassStates = activeMods.map { it.bypassed }.toBooleanArray(),
                                    occurrenceIndices = activeMods.map { it.slotId }.toIntArray()
                                )
                            }
                        )
                    }

                    // Add Track Button at the bottom of the list
                    item {
                        Button(
                            onClick = {
                                val nextId = tracks.size
                                val name = "Track ${nextId + 1}"
                                DspNative.addTrack(name)
                                tracks.add(MixerTrackState(nextId, name))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF13161F),
                                contentColor = AppState.invertedAccentColor
                            ),
                            border = BorderStroke(1.dp, Color(0xFF262C3D)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Add Track", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    // Padding spacer for bottom bar
                    item {
                        Spacer(modifier = Modifier.height(56.dp))
                    }
                }
            }
        }

        // INSERT DSP PLUGIN Modal Selector (Reusing existing PluginCatalog)
        if (showInsertSelectorFor != null) {
            val (trIdx, slotIdx) = showInsertSelectorFor!!
            val currentTrack = tracks.getOrNull(trIdx)
            val activeIds = currentTrack?.dspSlots?.filterNotNull()?.map { it.id } ?: emptyList()

            AddPluginModal(
                onDismiss = { showInsertSelectorFor = null },
                onPluginSelected = { plugin ->
                    if (currentTrack != null && slotIdx in 0 until currentTrack.dspSlots.size) {
                        val uniqueSlotId = AudioEngineManager.allocateNextSlotId()
                        val newModule = createDspModuleState(
                            id = plugin.id,
                            bypassed = false,
                            slotId = uniqueSlotId,
                            useAppStateDefaults = false
                        )
                        currentTrack.dspSlots[slotIdx] = newModule
                        val activeMods = currentTrack.dspSlots.filterNotNull()
                        DspNative.syncTrackDspChain(
                            trackIndex = trIdx,
                            moduleIds = activeMods.map { it.id }.toIntArray(),
                            bypassStates = activeMods.map { it.bypassed }.toBooleanArray(),
                            occurrenceIndices = activeMods.map { it.slotId }.toIntArray()
                        )
                    }
                    showInsertSelectorFor = null
                },
                activePluginIds = activeIds,
                insertAtIndex = slotIdx
            )
        }

        // MODAL POP-UP DSP EDITOR (Dims the mixer behind it while audio playback continues uninterrupted!)
        if (activeModalEditorFor != null) {
            val (trIdx, slotIdx) = activeModalEditorFor!!
            val currentTrack = tracks.getOrNull(trIdx)
            val slotModule = currentTrack?.dspSlots?.getOrNull(slotIdx)

            if (currentTrack != null && slotModule != null) {
                MixerDspModalOverlay(
                    trackName = currentTrack.name,
                    trackColor = currentTrack.color,
                    slotIndex = slotIdx,
                    module = slotModule,
                    isPlaying = isPlaying,
                    playbackProgress = playbackProgress,
                    onPlayPause = onPlayPause,
                    onSeek = onSeek,
                    onDismiss = { activeModalEditorFor = null },
                    onBypassToggle = {
                        slotModule.bypassed = it
                        val activeMods = currentTrack.dspSlots.filterNotNull()
                        DspNative.syncTrackDspChain(
                            trackIndex = trIdx,
                            moduleIds = activeMods.map { mod -> mod.id }.toIntArray(),
                            bypassStates = activeMods.map { mod -> mod.bypassed }.toBooleanArray(),
                            occurrenceIndices = activeMods.map { mod -> mod.slotId }.toIntArray()
                        )
                    },
                    onRenderDspEditor = onRenderDspEditor
                )
            }
        }

        // Rename Track Dialog
        if (trackToRename != null) {
            val trk = trackToRename!!
            var editName by remember { mutableStateOf(trk.name) }
            AlertDialog(
                onDismissRequest = { trackToRename = null },
                containerColor = Color(0xFF13161F),
                title = { Text("Rename Track #${trk.id + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = AppState.invertedAccentColor,
                            unfocusedBorderColor = Color(0xFF323A4D)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (editName.isNotBlank()) {
                            trk.name = editName.trim()
                        }
                        trackToRename = null
                    }) {
                        Text("Save", color = AppState.invertedAccentColor, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { trackToRename = null }) {
                        Text("Cancel", color = Color.Gray)
                    }
                }
            )
        }

        // Smart Sidechain Matrix Dialog
        if (showSidechainMatrixDialog) {
            val allPlugins = remember(tracks) {
                val list = mutableListOf<SidechainPluginInfo>()
                tracks.forEachIndexed { _, trk ->
                    trk.dspSlots.forEachIndexed { _, slot ->
                        if (slot != null) {
                            list.add(SidechainPluginInfo(slot.id, "${trk.name}: ${slot.name.replace("\n", " ")}"))
                        }
                    }
                }
                list
            }
            SmartSidechainMatrixDialog(
                allPlugins = allPlugins,
                trackNames = tracks.map { it.name },
                onDismiss = { showSidechainMatrixDialog = false }
            )
        }

        // Dialog: Confirm Desk Initialization (InitializeMixer)
        if (showConfirmClearDeskDialog) {
            AlertDialog(
                onDismissRequest = { showConfirmClearDeskDialog = false },
                icon = {
                    Icon(
                        Icons.Default.DeleteSweep,
                        contentDescription = null,
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(28.dp)
                    )
                },
                title = {
                    Text(
                        text = "Inicializar Mixer Desk",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                },
                text = {
                    Text(
                        text = "Deseja inicializar o Mixer Desk? Todas as ${tracks.size} faixas e processamentos atuais serão descarregados (Tracks = []).",
                        color = Color(0xFFBAC3D6),
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            initializeMixer()
                            showConfirmClearDeskDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))
                    ) {
                        Text("Inicializar Desk", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmClearDeskDialog = false }) {
                        Text("Cancelar", color = Color(0xFF8895AB))
                    }
                },
                containerColor = Color(0xFF141824),
                shape = RoundedCornerShape(14.dp)
            )
        }

        // Dialog: Confirm Track Removal (RemoveTrack)
        trackToRemove?.let { (trackIndex, track) ->
            AlertDialog(
                onDismissRequest = { trackToRemove = null },
                icon = {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(28.dp)
                    )
                },
                title = {
                    Text(
                        text = "Remover Faixa",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                },
                text = {
                    Text(
                        text = "Deseja remover '${track.name}' (TRK %02d) do Mixer Desk? Seus plugins e stem serão descarregados.".format(trackIndex + 1),
                        color = Color(0xFFBAC3D6),
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            removeTrack(trackIndex)
                            trackToRemove = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))
                    ) {
                        Text("Remover", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { trackToRemove = null }) {
                        Text("Cancelar", color = Color(0xFF8895AB))
                    }
                },
                containerColor = Color(0xFF141824),
                shape = RoundedCornerShape(14.dp)
            )
        }
    }
}

/**
 * Top information header for the mixer view
 */
@Composable
fun MixerTopInfoBar(
    trackCount: Int,
    onAddTrack: () -> Unit,
    onImportStemsFolder: () -> Unit,
    onInitializeMixer: () -> Unit,
    onOpenSidechainMatrix: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isLight = AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO
    val barBg = if (isLight) cs.surface else Color(0xFF101319)
    val barBorder = if (isLight) cs.outline.copy(alpha = 0.35f) else Color(0xFF212632)
    val accent = AppState.invertedAccentColor

    Surface(
        color = barBg,
        border = BorderStroke(1.dp, barBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (trackCount > 0) Color(0xFF34D399) else cs.onSurface.copy(alpha = 0.35f))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "CONSOLE",
                    color = cs.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "$trackCount ${if (trackCount == 1) "faixa" else "faixas"}",
                    color = cs.onSurface.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                if (trackCount > 0) {
                    Surface(
                        onClick = onInitializeMixer,
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF281317),
                        border = BorderStroke(1.dp, Color(0xFFE57373).copy(alpha = 0.45f)),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = "Limpar Console",
                                tint = Color(0xFFE57373),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("LIMPAR", color = Color(0xFFE57373), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Surface(
                    onClick = onOpenSidechainMatrix,
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AltRoute, contentDescription = "Sidechain", tint = accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("SIDECHAIN", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                Surface(
                    onClick = onImportStemsFolder,
                    shape = RoundedCornerShape(6.dp),
                    color = if (isLight) cs.surfaceVariant else Color(0xFF171C26),
                    border = BorderStroke(1.dp, barBorder),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Importar Stems", tint = cs.onSurface, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("STEMS", color = cs.onSurface, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                Surface(
                    onClick = onAddTrack,
                    shape = RoundedCornerShape(6.dp),
                    color = accent,
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Nova Faixa", tint = Color.Black, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("FAIXA", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Individual channel strip card
 */
@Composable
fun MixerChannelStrip(
    trackIndex: Int,
    track: MixerTrackState,
    isPlaying: Boolean,
    onRenameClick: () -> Unit,
    onLoadStemClick: () -> Unit,
    onRemoveTrackClick: () -> Unit,
    onEmptySlotClick: (Int) -> Unit,
    onInsertedSlotClick: (Int) -> Unit,
    onRemoveSlotPlugin: (Int) -> Unit
) {
    val isPixelArt = isPixel16Bit()
    val isLight = AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO
    val cs = MaterialTheme.colorScheme
    val cardBg = if (isPixelArt) Color(0xFF141828) else if (isLight) cs.surface else Color(0xFF12151C)
    val trackBorderColor = if (track.isSoloed) Color(0xFFF59E0B).copy(alpha = 0.85f) else if (isLight) cs.outline.copy(alpha = 0.35f) else Color(0xFF232834)

    Surface(
        color = cardBg,
        shape = if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(10.dp),
        border = if (isPixelArt) null else BorderStroke(1.dp, trackBorderColor),
        modifier = Modifier
            .fillMaxWidth()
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
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            // Track Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Track Index Badge & Name
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onRenameClick() }
                ) {
                    Box(
                        modifier = Modifier
                            .clip(if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(4.dp))
                            .background(track.color.copy(alpha = 0.2f))
                            .border(1.dp, track.color, if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "TRK %02d".format(trackIndex + 1),
                            color = track.color,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = track.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        fontFamily = if (isPixelArt) FontFamily.Monospace else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Rename",
                        tint = Color(0xFF555F73),
                        modifier = Modifier.size(12.dp)
                    )
                }

                // Stem Loader Icon
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (track.audioFileName != null) {
                        Text(
                            text = track.audioFileName!!,
                            color = Color(0xFF7E8B9F),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 90.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }

                    IconButton(
                        onClick = onLoadStemClick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.Default.AudioFile,
                            contentDescription = "Load Audio Stem",
                            tint = if (track.audioFileName != null) track.color else Color(0xFF758199),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onRemoveTrackClick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Remove Track",
                            tint = Color(0xFFE57373).copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Interactive Waveform with Audacity High-Detail Dual-Tone & Toggles
            TrackWaveformScrubber(
                track = track,
                trackColor = track.color,
                isPlaying = isPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
            )

            Spacer(Modifier.height(10.dp))

            // Controls Row: Pan, Mute, Solo, Loop & Volume
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mute Button
                MixerTactileButton(
                    label = "M",
                    isActive = track.isMuted,
                    activeColor = Color(0xFFFF3D00), // Amber/Red
                    onClick = {
                        track.isMuted = !track.isMuted
                        DspNative.setTrackMute(track.id, track.isMuted)
                    }
                )

                Spacer(Modifier.width(6.dp))

                // Solo Button
                MixerTactileButton(
                    label = "S",
                    isActive = track.isSoloed,
                    activeColor = Color(0xFFFFD600), // Neon Yellow
                    onClick = {
                        track.isSoloed = !track.isSoloed
                        DspNative.setTrackSolo(track.id, track.isSoloed)
                    }
                )

                Spacer(Modifier.width(6.dp))

                // Loop Toggle Button
                MixerTactileIconButton(
                    icon = Icons.Default.Repeat,
                    isActive = track.isLooping,
                    activeColor = track.color,
                    onClick = {
                        track.isLooping = !track.isLooping
                        DspNative.setTrackLoop(track.id, track.isLooping)
                    }
                )

                Spacer(Modifier.width(10.dp))

                // Pan Slider
                MixerPanSlider(
                    pan = track.pan,
                    onPanChange = { newPan ->
                        track.pan = newPan
                        DspNative.setTrackPan(track.id, newPan)
                    },
                    modifier = Modifier.weight(0.9f)
                )

                Spacer(Modifier.width(10.dp))

                // Volume Fader & Peak Meter (Lambda providers to avoid strip recomposition)
                MixerVolumeSection(
                    volume = track.volume,
                    peakLProvider = { track.peakL },
                    peakRProvider = { track.peakR },
                    accentColor = track.color,
                    onVolumeChange = { newVol ->
                        track.volume = newVol
                        DspNative.setTrackVolume(track.id, newVol)
                    },
                    modifier = Modifier.weight(1.3f)
                )
            }

            Spacer(Modifier.height(10.dp))

            // 10 Compact DSP Slots Section
            TrackDspSlotsRow(
                slots = track.dspSlots,
                accentColor = track.color,
                onEmptySlotClick = onEmptySlotClick,
                onInsertedSlotClick = onInsertedSlotClick,
                onRemoveSlot = onRemoveSlotPlugin
            )
        }
    }
}

/**
 * Interactive Waveform with Audacity Dual-Layer (Peak + RMS) Rendering,
 * Amplitude Scale Toggles, Clipping Detection, and Touch Drag Positioning.
 */
@Composable
fun TrackWaveformScrubber(
    track: MixerTrackState,
    trackColor: Color,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isPixelArt = AppState.currentVisualTheme == AppVisualTheme.PIXEL_16BIT
    val isWhiteTheme = AppState.currentVisualTheme == AppVisualTheme.WHITE_STUDIO

    Box(
        modifier = modifier
            .clip(if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(6.dp))
            .background(if (isPixelArt) Color(0xFF0D101C) else if (isWhiteTheme) Color(0xFFF1F5F9) else Color(0xFF07090D))
            .then(
                if (isPixelArt) {
                    Modifier.pixelBevelBorder(
                        highlightColor = Pixel16BevelHighlight,
                        shadowColor = Pixel16BevelShadow,
                        borderWidth = 1.5.dp
                    )
                } else {
                    Modifier.border(1.dp, Color(0xFF1E2330), RoundedCornerShape(6.dp))
                }
            )
    ) {
        if (track.audioFileName != null && track.waveformPeaks.isNotEmpty()) {
            // High-Precision Audacity Dual-Layer Waveform Canvas
            AudacityWaveformCanvas(
                minPeaks = track.minPeaks,
                maxPeaks = track.maxPeaks,
                rmsPeaks = track.rmsPeaks,
                progress = track.playhead,
                isPlaying = isPlaying,
                onSeek = { frac ->
                    track.playhead = frac
                    DspNative.setTrackPosition(track.id, frac)
                },
                modifier = Modifier.fillMaxSize(),
                scaleMode = track.audacityScaleMode,
                showClipping = track.showClipping,
                showRuler = true,
                customPeakColor = trackColor,
                isInteractive = true
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sem áudio carregado",
                    color = Color(0xFF475569),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Overlay Header: Mode Toggles (LIN/dB, CLIP) and Playhead percentage
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Mode badges (LIN / dB) and (CLIP)
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Scale Mode Chip (Linear vs dBFS)
                Surface(
                    shape = if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(3.dp),
                    color = Color.Black.copy(alpha = 0.70f),
                    border = BorderStroke(0.5.dp, Color(0xFF334155)),
                    modifier = Modifier.clickable {
                        track.audacityScaleMode = if (track.audacityScaleMode == AudacityWaveformScaleMode.LINEAR) {
                            AudacityWaveformScaleMode.DB
                        } else {
                            AudacityWaveformScaleMode.LINEAR
                        }
                    }
                ) {
                    Text(
                        text = if (track.audacityScaleMode == AudacityWaveformScaleMode.LINEAR) "LIN" else "dB",
                        color = if (track.audacityScaleMode == AudacityWaveformScaleMode.DB) Color(0xFF00E5FF) else Color(0xFF94A3B8),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }

                Spacer(Modifier.width(4.dp))

                // Show Clipping Chip
                Surface(
                    shape = if (isPixelArt) RoundedCornerShape(0.dp) else RoundedCornerShape(3.dp),
                    color = Color.Black.copy(alpha = 0.70f),
                    border = BorderStroke(0.5.dp, if (track.showClipping) Color(0xFFFF1744) else Color(0xFF334155)),
                    modifier = Modifier.clickable {
                        track.showClipping = !track.showClipping
                    }
                ) {
                    Text(
                        text = "CLIP",
                        color = if (track.showClipping) Color(0xFFFF1744) else Color(0xFF64748B),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            // Playhead readout
            TrackPlayheadPercentageText(
                playheadProvider = { track.playhead },
                color = trackColor
            )
        }
    }
}

@Composable
private fun TrackPlayheadPercentageText(
    playheadProvider: () -> Float,
    color: Color
) {
    Text(
        text = "%.1f%%".format(playheadProvider() * 100f),
        color = color,
        fontSize = 8.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold
    )
}

/**
 * Tactile Studio Mute / Solo Button (>= 44dp touch target)
 */
@Composable
fun MixerTactileButton(
    label: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (isActive) activeColor else Color(0xFF181C24),
        border = BorderStroke(1.dp, if (isActive) activeColor else Color(0xFF2D3342)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                color = if (isActive) Color.Black else Color(0xFFA5B2C6),
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

/**
 * Tactile Studio Icon Button (>= 44dp touch target)
 */
@Composable
fun MixerTactileIconButton(
    icon: ImageVector,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (isActive) activeColor.copy(alpha = 0.2f) else Color(0xFF181C24),
        border = BorderStroke(1.dp, if (isActive) activeColor else Color(0xFF2D3342)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = "Loop",
                tint = if (isActive) activeColor else Color(0xFF7E8B9F),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Precision Pan Slider with Center Detent & PointerEventPass.Initial isolation
 */
@Composable
fun MixerPanSlider(
    pan: Float,
    onPanChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val panLabel = when {
        abs(pan) < 0.05f -> "C"
        pan < 0f -> "L %d".format((abs(pan) * 100).toInt())
        else -> "R %d".format((pan * 100).toInt())
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PAN", color = Color(0xFF8390A6), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(panLabel, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        TactileSlider(
            value = pan,
            onValueChange = onPanChange,
            valueRange = -1.0f..1.0f,
            defaultValue = 0.0f,
            detents = listOf(0.0f),
            activeColor = AppState.invertedAccentColor,
            thumbColor = Color.White,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private val MeterLedGradient = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFF3D00), // Red clip
        Color(0xFFFFD600), // Amber
        Color(0xFF00E676)  // Green
    )
)

/**
 * Precision Volume Section with dB display, TactileSlider, and Peak Meter
 */
@Composable
fun MixerVolumeSection(
    volume: Float,
    peakLProvider: () -> Float,
    peakRProvider: () -> Float,
    accentColor: Color,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val dbVal = if (volume <= 0.001f) "-inf" else "%.1f dB".format(20.0 * log10(volume.toDouble()))

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("GAIN", color = Color(0xFF8390A6), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(dbVal, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileSlider(
                value = volume,
                onValueChange = onVolumeChange,
                valueRange = 0.0f..1.5f,
                defaultValue = 1.0f,
                detents = listOf(1.0f),
                activeColor = accentColor,
                thumbColor = Color.White,
                modifier = Modifier.weight(1f)
            )

            Spacer(Modifier.width(6.dp))

            MixerDualMiniMeter(
                peakLProvider = peakLProvider,
                peakRProvider = peakRProvider,
                modifier = Modifier
                    .width(12.dp)
                    .height(28.dp)
            )
        }
    }
}

/**
 * Dual LED Bar Peak Meter with Clip Indicator
 */
@Composable
fun MixerDualMiniMeter(
    peakLProvider: () -> Float,
    peakRProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        MixerSingleMeterBar(peakProvider = peakLProvider, modifier = Modifier.weight(1f).fillMaxHeight())
        MixerSingleMeterBar(peakProvider = peakRProvider, modifier = Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
fun MixerSingleMeterBar(
    peakProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(Color(0xFF0A0C10), RoundedCornerShape(2.dp))) {
        val peak = peakProvider()
        val h = size.height
        val w = size.width
        val fillH = (peak.coerceIn(0f, 1.2f) / 1.2f) * h

        if (fillH > 0f) {
            drawRect(
                brush = MeterLedGradient,
                topLeft = Offset(0f, h - fillH),
                size = Size(w, fillH)
            )
        }
        // Clip LED cap when peak >= 1.0f (0 dBFS)
        if (peak >= 1.0f) {
            drawRect(
                color = Color(0xFFFF1744),
                topLeft = Offset(0f, 0f),
                size = Size(w, 3.dp.toPx())
            )
        }
    }
}

/**
 * 10 Compact DSP Slots Row
 */
@Composable
fun TrackDspSlotsRow(
    slots: SnapshotStateList<DspModuleState?>,
    accentColor: Color,
    onEmptySlotClick: (Int) -> Unit,
    onInsertedSlotClick: (Int) -> Unit,
    onRemoveSlot: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DSP SLOTS (1-10)",
                color = Color(0xFF6B7891),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Text(
                text = "${slots.count { it != null }}/10 INSERTED",
                color = accentColor,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(4.dp))

        // Horizontal scrolling row of 10 compact DSP slots with stable keys
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(10, key = { it }) { slotIndex ->
                val module = slots.getOrNull(slotIndex)
                if (module != null) {
                    // Populated Slot Chip
                    MixerInsertedDspSlotChip(
                        slotIndex = slotIndex,
                        module = module,
                        accentColor = accentColor,
                        onClick = { onInsertedSlotClick(slotIndex) },
                        onRemove = { onRemoveSlot(slotIndex) }
                    )
                } else {
                    // Empty Slot Chip
                    MixerEmptyDspSlotChip(
                        slotIndex = slotIndex,
                        onClick = { onEmptySlotClick(slotIndex) }
                    )
                }
            }
        }
    }
}

/**
 * Compact Empty Slot Chip: "+ 1", "+ 2", etc.
 */
@Composable
fun MixerEmptyDspSlotChip(
    slotIndex: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = Color(0xFF10131B),
        border = BorderStroke(1.dp, Color(0xFF222838)),
        modifier = Modifier
            .width(68.dp)
            .height(38.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Insert Plugin",
                    tint = Color(0xFF536079),
                    modifier = Modifier.size(11.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "SLOT ${slotIndex + 1}",
                    color = Color(0xFF6B7891),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Text(
                text = "INSERT",
                color = Color(0xFF434E64),
                fontSize = 7.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Compact Inserted DSP Slot Chip
 */
@Composable
fun MixerInsertedDspSlotChip(
    slotIndex: Int,
    module: DspModuleState,
    accentColor: Color,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val shortName = getPluginShortName(module.id)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (module.bypassed) Color(0xFF181B24) else Color(0xFF131A26),
        border = BorderStroke(
            1.dp,
            if (module.bypassed) Color(0xFF333D52) else accentColor.copy(alpha = 0.8f)
        ),
        modifier = Modifier
            .width(76.dp)
            .height(38.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (module.bypassed) Color(0xFFFF9100) else Color(0xFF00E676))
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "#${slotIndex + 1}",
                        color = Color(0xFF7A88A1),
                        fontSize = 7.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(
                    text = shortName,
                    color = if (module.bypassed) Color(0xFF9EABB2) else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(16.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Remove Plugin",
                    tint = Color(0xFF7A88A1),
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

/**
 * Modal Pop-up DSP Editor
 * Dims the mixer behind it with a dark scrim, keeps audio playback running live,
 * and renders the exact existing DSP editor!
 */
@Composable
fun MixerDspModalOverlay(
    trackName: String,
    trackColor: Color,
    slotIndex: Int,
    module: DspModuleState,
    isPlaying: Boolean,
    playbackProgress: Float,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    onDismiss: () -> Unit,
    onBypassToggle: (Boolean) -> Unit,
    onRenderDspEditor: @Composable (module: DspModuleState, onBypassToggle: (Boolean) -> Unit) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        // Dimmed Scrim Background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f))
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            // Modal Card Surface
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .shadow(16.dp, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0D0F16),
                border = BorderStroke(1.dp, trackColor.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Modal Header Bar
                    Surface(
                        color = Color(0xFF131722),
                        border = BorderStroke(1.dp, Color(0xFF222838)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(trackColor.copy(alpha = 0.2f))
                                        .border(1.dp, trackColor, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "SLOT ${slotIndex + 1}",
                                        color = trackColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }

                                Spacer(Modifier.width(10.dp))

                                Column {
                                    Text(
                                        text = module.name.replace("\n", " "),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = trackName.uppercase(),
                                        color = Color(0xFF7E8B9F),
                                        fontSize = 10.sp,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Bypass Toggle Button
                                Surface(
                                    onClick = { onBypassToggle(!module.bypassed) },
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (module.bypassed) Color(0xFFFF9100).copy(alpha = 0.2f) else Color(0xFF00E676).copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, if (module.bypassed) Color(0xFFFF9100) else Color(0xFF00E676)),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.PowerSettingsNew,
                                            contentDescription = "Bypass",
                                            tint = if (module.bypassed) Color(0xFFFF9100) else Color(0xFF00E676),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (module.bypassed) "BYPASS" else "ACTIVE",
                                            color = if (module.bypassed) Color(0xFFFF9100) else Color(0xFF00E676),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Spacer(Modifier.width(10.dp))

                                // Close Button (Dismiss Modal)
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Close Modal",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        onRenderDspEditor(module, onBypassToggle)
                    }

                    // Pinned Bottom Global Play Control while editing in Modal
                    Surface(
                        color = Color(0xFF10131B),
                        border = BorderStroke(1.dp, Color(0xFF222838)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onPlayPause,
                                shape = CircleShape,
                                color = if (isPlaying) AppState.invertedAccentColor.copy(alpha = 0.2f) else Color(0xFF1A1E29),
                                border = BorderStroke(1.dp, if (isPlaying) AppState.invertedAccentColor else Color(0xFF3F4B63)),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = if (isPlaying) AppState.invertedAccentColor else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isPlaying) "PLAYING (REAL-TIME DSP ACTIVE)" else "PAUSED",
                                        color = if (isPlaying) Color(0xFF00E676) else Color(0xFF7E8B9F),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "%.1f%%".format(playbackProgress * 100f),
                                        color = Color.White,
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Slider(
                                    value = playbackProgress,
                                    onValueChange = onSeek,
                                    colors = SliderDefaults.colors(
                                        thumbColor = AppState.invertedAccentColor,
                                        activeTrackColor = AppState.invertedAccentColor,
                                        inactiveTrackColor = Color(0xFF1F2533)
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Short badge name for compact slot display
 */
fun getPluginShortName(moduleId: Int): String {
    return PluginCatalog.getById(moduleId)?.shortCode ?: "DSP #$moduleId"
}
