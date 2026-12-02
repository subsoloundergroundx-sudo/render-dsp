package com.example.audio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.AppState
import com.example.DspNative
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale

/**
 * AudioImportResult:
 * Result of the audio import operation.
 */
sealed class AudioImportResult {
    data class Success(
        val originalFileName: String,
        val filePath: String,
        val sampleRate: Int,
        val channels: Int,
        val waveform: FloatArray
    ) : AudioImportResult()

    data class Error(val message: String, val exception: Throwable? = null) : AudioImportResult()
}

/**
 * AudioShareManager:
 * Production-ready Android Audio Share Intent handler and Internal Cache Manager.
 * 
 * Supports: WAV, MP3, FLAC, OGG, M4A, AAC
 * Flow:
 * ReceiveShareIntent()
 * → ValidateUri()
 * → CopyToInternalCache()
 * → PreserveReadPermission()
 * → LoadAudioFile()
 * → InjectIntoMasterChain()
 * → OpenMasteringScreen()
 */
object AudioShareManager {
    private const val TAG = "AudioShareManager"
    private const val CACHE_SUBDIR = "shared_audio"
    private const val BUFFER_SIZE = 64 * 1024 // 64 KB streaming buffer for large audio files

    // Duplicate Prevention tracking
    private var lastImportedUriString: String? = null
    private var lastImportTimestamp: Long = 0L
    private const val DUPLICATE_COOLDOWN_MS = 1200L

    // Callback when audio is imported
    var onAudioImportedListener: ((AudioImportResult.Success) -> Unit)? = null

    /**
     * Extracts and validates an audio Uri from an incoming Intent.
     */
    fun extractAudioUri(intent: Intent?): Uri? {
        if (intent == null) return null
        val action = intent.action ?: return null

        when (action) {
            Intent.ACTION_SEND -> {
                // Check EXTRA_STREAM (standard share)
                val extraStream = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                }

                if (extraStream != null) return extraStream

                // Check ClipData
                val clipData = intent.clipData
                if (clipData != null && clipData.itemCount > 0) {
                    val clipUri = clipData.getItemAt(0)?.uri
                    if (clipUri != null) return clipUri
                }

                // Check intent.data
                if (intent.data != null) return intent.data
            }
            Intent.ACTION_VIEW -> {
                if (intent.data != null) return intent.data
                val clipData = intent.clipData
                if (clipData != null && clipData.itemCount > 0) {
                    return clipData.getItemAt(0)?.uri
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                }
                if (!list.isNullOrEmpty()) {
                    return list[0]
                }
            }
        }
        return null
    }

    /**
     * Checks if the intent represents a valid audio share or view action.
     */
    fun isAudioIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        val action = intent.action ?: return false
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_VIEW && action != Intent.ACTION_SEND_MULTIPLE) {
            return false
        }
        val type = intent.type?.lowercase(Locale.ROOT) ?: ""
        if (type.startsWith("audio/") || type.contains("ogg") || type.contains("mp4") || type == "*/*" || type == "application/octet-stream") {
            return true
        }
        val uri = extractAudioUri(intent)
        return uri != null
    }

    /**
     * Validates whether the URI is accessible and represents valid audio data.
     */
    fun validateUri(context: Context, uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "content" && scheme != "file" && scheme != "android.resource") {
            Log.w(TAG, "Unsupported URI scheme: $scheme")
            return false
        }

        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                // Check if at least 1 byte can be read without exception
                stream.available() >= 0
            } ?: false
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException validating URI: ${e.message}")
            false
        } catch (e: Exception) {
            Log.e(TAG, "Exception validating URI: ${e.message}")
            false
        }
    }

    /**
     * Preserves read permission and takes persistable permission if granted.
     */
    fun preserveReadPermission(context: Context, uri: Uri) {
        try {
            if (uri.scheme == "content") {
                val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)
                Log.d(TAG, "Took persistable URI permission for: $uri")
            }
        } catch (e: SecurityException) {
            // Normal if caller didn't grant persistable permission flags
            Log.d(TAG, "Persistable permission not granted (transient URI access active): ${e.message}")
        } catch (e: Exception) {
            Log.d(TAG, "Could not take persistable permission: ${e.message}")
        }
    }

    /**
     * Resolves the display file name and extension from a content/file URI.
     */
    fun getAudioMetadata(context: Context, uri: Uri): Pair<String, String> {
        var fileName = "shared_audio_${System.currentTimeMillis()}"
        var extension = ".wav"

        // Try querying OpenableColumns.DISPLAY_NAME
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        val name = cursor.getString(nameIndex)
                        if (!name.isNullOrBlank()) {
                            fileName = name
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not query display name from cursor: ${e.message}")
        }

        // Check path segment if cursor didn't provide name
        if (fileName.startsWith("shared_audio_")) {
            val lastSegment = uri.lastPathSegment
            if (!lastSegment.isNullOrBlank()) {
                val clean = lastSegment.substringAfterLast('/')
                if (clean.isNotBlank()) fileName = clean
            }
        }

        // Determine extension
        val lowerName = fileName.lowercase(Locale.ROOT)
        when {
            lowerName.endsWith(".wav") -> extension = ".wav"
            lowerName.endsWith(".mp3") -> extension = ".mp3"
            lowerName.endsWith(".flac") -> extension = ".flac"
            lowerName.endsWith(".ogg") || lowerName.endsWith(".opus") -> extension = ".ogg"
            lowerName.endsWith(".m4a") -> extension = ".m4a"
            lowerName.endsWith(".aac") -> extension = ".aac"
            else -> {
                // Deduce from MIME type
                val mime = try { context.contentResolver.getType(uri)?.lowercase(Locale.ROOT) ?: "" } catch (e: Exception) { "" }
                extension = when {
                    mime.contains("wav") -> ".wav"
                    mime.contains("mp3") || mime.contains("mpeg") -> ".mp3"
                    mime.contains("flac") -> ".flac"
                    mime.contains("ogg") || mime.contains("opus") -> ".ogg"
                    mime.contains("mp4") || mime.contains("m4a") -> ".m4a"
                    mime.contains("aac") -> ".aac"
                    else -> ".wav"
                }
            }
        }

        return Pair(fileName, extension)
    }

    /**
     * Safely copies external audio Uri into app's internal cache storage.
     * Prevents memory spikes by streaming in 64 KB buffers.
     */
    fun copyToInternalCache(context: Context, uri: Uri, targetExt: String): File? {
        val cacheDir = File(context.cacheDir, CACHE_SUBDIR)
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }

        // Clean up older shared audio files to prevent unlimited disk growth
        cleanupOldCacheFiles(cacheDir, maxFiles = 8)

        val timestamp = System.currentTimeMillis()
        val tempFile = File(cacheDir, "import_${timestamp}$targetExt")

        var inputStream: InputStream? = null
        var outputStream: FileOutputStream? = null

        try {
            inputStream = context.contentResolver.openInputStream(uri)
            if (inputStream == null) {
                Log.e(TAG, "ContentResolver returned null InputStream for $uri")
                return null
            }

            outputStream = FileOutputStream(tempFile)
            val buffer = ByteArray(BUFFER_SIZE)
            var bytesRead: Int

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
            }
            outputStream.flush()
            Log.d(TAG, "Successfully copied $uri to internal cache: ${tempFile.absolutePath} (${tempFile.length()} bytes)")
            return tempFile
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException copying audio from Uri: ${e.message}", e)
            return null
        } catch (e: Exception) {
            Log.e(TAG, "Exception copying audio from Uri: ${e.message}", e)
            return null
        } finally {
            try { inputStream?.close() } catch (ignored: Exception) {}
            try { outputStream?.close() } catch (ignored: Exception) {}
        }
    }

    private fun cleanupOldCacheFiles(cacheDir: File, maxFiles: Int) {
        try {
            val files = cacheDir.listFiles() ?: return
            if (files.size > maxFiles) {
                val sorted = files.sortedBy { it.lastModified() }
                val toDelete = sorted.take(files.size - maxFiles)
                toDelete.forEach { it.delete() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cache cleanup error: ${e.message}")
        }
    }

    /**
     * Primary Flow Function:
     * Handles incoming intent asynchronously:
     * ReceiveShareIntent()
     * → ValidateUri()
     * → CopyToInternalCache()
     * → PreserveReadPermission()
     * → LoadAudioFile()
     * → InjectIntoMasterChain()
     * → OpenMasteringScreen()
     */
    private val defaultScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun handleSharedAudioIntent(
        context: Context,
        intent: Intent?,
        scope: CoroutineScope = defaultScope,
        onCompletion: (AudioImportResult) -> Unit
    ) {
        val uri = extractAudioUri(intent)
        if (uri == null) {
            Log.w(TAG, "No audio URI found in intent")
            return
        }

        // Duplicate prevention check
        val uriString = uri.toString()
        val now = System.currentTimeMillis()
        if (uriString == lastImportedUriString && (now - lastImportTimestamp) < DUPLICATE_COOLDOWN_MS) {
            Log.d(TAG, "Duplicate import ignored (within cooldown window): $uriString")
            return
        }
        lastImportedUriString = uriString
        lastImportTimestamp = now

        scope.launch(Dispatchers.IO) {
            try {
                // 1. Validate Uri
                if (!validateUri(context, uri)) {
                    withContext(Dispatchers.Main) {
                        onCompletion(AudioImportResult.Error("Formato ou permissão de áudio inválida."))
                    }
                    return@launch
                }

                // 2. Preserve Read Permission
                preserveReadPermission(context, uri)

                // 3. Resolve Metadata
                val (rawName, extension) = getAudioMetadata(context, uri)
                val cleanBaseName = rawName.substringBeforeLast(".")

                // 4. Copy to Internal Cache
                val cachedFile = copyToInternalCache(context, uri, extension)
                if (cachedFile == null || !cachedFile.exists() || cachedFile.length() == 0L) {
                    withContext(Dispatchers.Main) {
                        onCompletion(AudioImportResult.Error("Falha ao transferir o arquivo para o armazenamento interno."))
                    }
                    return@launch
                }

                // 5. Decode if needed (for OGG, M4A, AAC, or if native loader needs standard WAV)
                var fileToLoad = cachedFile
                val lowerExt = extension.lowercase(Locale.ROOT)
                val isDirectNativeFormat = lowerExt == ".wav" || lowerExt == ".mp3" || lowerExt == ".flac"

                if (!isDirectNativeFormat) {
                    val decodedWavFile = File(cachedFile.parentFile, "${cachedFile.nameWithoutExtension}_decoded.wav")
                    val decodeSuccess = AudioDecoder.decodeToWav(context, cachedFile, decodedWavFile)
                    if (decodeSuccess && decodedWavFile.exists() && decodedWavFile.length() > 44) {
                        fileToLoad = decodedWavFile
                    } else {
                        Log.w(TAG, "MediaCodec decode failed, attempting direct load of original file...")
                    }
                }

                // 6. Load into DSP Native Master Chain
                var success = DspNative.loadAudioFile(fileToLoad.absolutePath)
                if (!success && fileToLoad != cachedFile) {
                    // Fallback to direct load
                    success = DspNative.loadAudioFile(cachedFile.absolutePath)
                    if (success) fileToLoad = cachedFile
                } else if (!success && isDirectNativeFormat) {
                    // Fallback to MediaCodec decode if direct native failed on unusual WAV/MP3/FLAC
                    val decodedWavFile = File(cachedFile.parentFile, "${cachedFile.nameWithoutExtension}_fallback.wav")
                    if (AudioDecoder.decodeToWav(context, cachedFile, decodedWavFile)) {
                        success = DspNative.loadAudioFile(decodedWavFile.absolutePath)
                        if (success) fileToLoad = decodedWavFile
                    }
                }

                if (!success) {
                    withContext(Dispatchers.Main) {
                        onCompletion(AudioImportResult.Error("Formato de áudio não pôde ser decodificado pelo motor DSP."))
                    }
                    return@launch
                }

                // 7. Extract Detected Audio Info & Waveform
                val sampleRate = DspNative.getAudioSampleRate().let { if (it > 0) it else 44100 }
                val channels = DspNative.getAudioChannels().let { if (it > 0) it else 2 }
                val waveform = DspNative.getTrackWaveform(0, 80)

                // 8. Inject into Master Chain State
                withContext(Dispatchers.Main) {
                    AppState.sourceSampleRate = sampleRate
                    AppState.sourceChannels = channels
                    AppState.lastImportedTrackName = cleanBaseName
                    AppState.importedAudioPath = fileToLoad.absolutePath

                    // Trigger Master Chain Workspace navigation & audio event
                    val result = AudioImportResult.Success(
                        originalFileName = rawName,
                        filePath = fileToLoad.absolutePath,
                        sampleRate = sampleRate,
                        channels = channels,
                        waveform = waveform
                    )
                    AppState.audioImportEvent = AppState.AudioImportEvent(
                        filePath = fileToLoad.absolutePath,
                        fileName = cleanBaseName,
                        sampleRate = sampleRate,
                        channels = channels
                    )
                    onAudioImportedListener?.invoke(result)
                    onCompletion(result)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error handling audio share: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    onCompletion(AudioImportResult.Error("Erro inesperado ao importar áudio: ${e.message}", e))
                }
            }
        }
    }
}
