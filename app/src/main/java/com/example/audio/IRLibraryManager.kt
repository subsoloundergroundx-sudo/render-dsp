package com.example.audio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.DspNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class IRLibraryEntry(
    val id: String,
    val name: String,
    val sampleRate: Int,
    val channels: Int,
    val lengthMs: Float,
    val lengthSamples: Int,
    val wasResampled: Boolean,
    val isRawPcm: Boolean,
    val rawIsFloat32: Boolean,
    val filePath: String,
    val peakDb: Float = 0f,
    val rmsDb: Float = -60f,
    val centroidHz: Float = 0f,
    val decayTailMs: Float = 0f,
    val timestamp: Long = System.currentTimeMillis()
)

sealed class IRImportResult {
    data class Loaded(val entry: IRLibraryEntry) : IRImportResult()
    data class NeedsRawParams(
        val filePath: String,
        val displayName: String,
        val fileBytes: Long,
        val suggestedFloat32: Boolean
    ) : IRImportResult()
    data class Error(val message: String) : IRImportResult()
}

object IRLibraryManager {
    private const val TAG = "IRLibraryManager"
    private const val PREFS_NAME = "ir_library_prefs"
    private const val PREFS_KEY_ITEMS = "library_items_json_v2"

    val libraryItems = mutableListOf<IRLibraryEntry>()

    fun init(context: Context) {
        libraryItems.clear()
        val irDir = File(context.filesDir, "ir_library")
        if (!irDir.exists()) irDir.mkdirs()
        loadSavedUserEntries(context)
    }

    private fun loadSavedUserEntries(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonStr = prefs.getString(PREFS_KEY_ITEMS, null) ?: return
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val path = obj.optString("filePath", "")
                if (path.isNotEmpty() && File(path).exists()) {
                    libraryItems.add(
                        IRLibraryEntry(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            sampleRate = obj.getInt("sampleRate"),
                            channels = obj.getInt("channels"),
                            lengthMs = obj.getDouble("lengthMs").toFloat(),
                            lengthSamples = obj.getInt("lengthSamples"),
                            wasResampled = obj.optBoolean("wasResampled", false),
                            isRawPcm = obj.optBoolean("isRawPcm", false),
                            rawIsFloat32 = obj.optBoolean("rawIsFloat32", true),
                            filePath = path,
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao carregar histórico de IRs", e)
        }
    }

    private fun saveUserEntries(context: Context) {
        try {
            val array = JSONArray()
            for (item in libraryItems) {
                val obj = JSONObject()
                obj.put("id", item.id)
                obj.put("name", item.name)
                obj.put("sampleRate", item.sampleRate)
                obj.put("channels", item.channels)
                obj.put("lengthMs", item.lengthMs.toDouble())
                obj.put("lengthSamples", item.lengthSamples)
                obj.put("wasResampled", item.wasResampled)
                obj.put("isRawPcm", item.isRawPcm)
                obj.put("rawIsFloat32", item.rawIsFloat32)
                obj.put("filePath", item.filePath)
                obj.put("timestamp", item.timestamp)
                array.put(obj)
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(PREFS_KEY_ITEMS, array.toString())
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao salvar histórico de IRs", e)
        }
    }

    suspend fun importIrUri(
        context: Context,
        uri: Uri,
        slotId: Int = 0
    ): IRImportResult = withContext(Dispatchers.IO) {
        try {
            val fileName = getFileName(context, uri) ?: "impulse.wav"
            val ext = fileName.substringAfterLast('.', "").lowercase()
            if (ext.isNotEmpty() && ext !in setOf("wav", "irs", "flac", "mp3")) {
                Log.w(TAG, "Formato '$ext' selecionado ($fileName); tentando decodificar como WAV/IRS/FLAC/MP3.")
            }

            val irDir = File(context.filesDir, "ir_library")
            if (!irDir.exists()) irDir.mkdirs()

            val destFile = File(irDir, "ir_${System.currentTimeMillis()}_${cleanFileName(fileName)}")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }

            if (!destFile.exists() || destFile.length() == 0L) {
                return@withContext IRImportResult.Error("Falha ao copiar arquivo para armazenamento interno.")
            }

            val meta = FloatArray(5)
            val status = DspNative.inspectIrFile(destFile.absolutePath, meta)
            return@withContext when (status) {
                1 -> {
                    // Valid RIFF/WAV (.wav or RIFF .irs)
                    val entry = loadIntoConvolverInternal(
                        context = context,
                        filePath = destFile.absolutePath,
                        displayName = fileName.substringBeforeLast('.').ifEmpty { fileName },
                        isRawPcm = false,
                        rawSampleRate = meta[0].toInt(),
                        rawIsFloat32 = true,
                        rawChannels = meta[1].toInt(),
                        slotId = slotId
                    )
                    if (entry != null) {
                        IRImportResult.Loaded(entry)
                    } else {
                        destFile.delete()
                        IRImportResult.Error("Não foi possível carregar o IR no convolver.")
                    }
                }
                2 -> {
                    // Headerless raw PCM .irs -> ask user for sample rate, format, and channels
                    IRImportResult.NeedsRawParams(
                        filePath = destFile.absolutePath,
                        displayName = fileName.substringBeforeLast('.').ifEmpty { fileName },
                        fileBytes = destFile.length(),
                        suggestedFloat32 = meta[4] > 0.5f
                    )
                }
                else -> {
                    destFile.delete()
                    IRImportResult.Error("Arquivo inválido ou não suportado (.wav / .irs).")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao importar IR", e)
            IRImportResult.Error(e.message ?: "Erro ao importar arquivo IR.")
        }
    }

    suspend fun confirmRawImport(
        context: Context,
        filePath: String,
        displayName: String,
        sampleRate: Int,
        isFloat32: Boolean,
        channels: Int,
        slotId: Int = 0
    ): IRLibraryEntry? = withContext(Dispatchers.IO) {
        val entry = loadIntoConvolverInternal(
            context = context,
            filePath = filePath,
            displayName = displayName,
            isRawPcm = true,
            rawSampleRate = sampleRate,
            rawIsFloat32 = isFloat32,
            rawChannels = channels,
            slotId = slotId
        )
        if (entry == null) {
            runCatching { File(filePath).delete() }
        }
        entry
    }

    fun discardPendingFile(filePath: String) {
        runCatching { File(filePath).delete() }
    }

    suspend fun loadSavedEntry(
        entry: IRLibraryEntry,
        slotId: Int = 0
    ): IRLibraryEntry? = withContext(Dispatchers.IO) {
        if (!File(entry.filePath).exists()) return@withContext null
        val tele = FloatArray(14)
        val ok = DspNative.withInstance(12, slotId) {
            val loaded = if (entry.isRawPcm) {
                DspNative.loadIrRaw(entry.filePath, entry.sampleRate, entry.rawIsFloat32, entry.channels)
            } else {
                DspNative.loadIr(entry.filePath)
            }
            if (loaded) DspNative.getIrTelemetry(tele)
            loaded
        }
        if (!ok) return@withContext null

        val updated = entry.copy(
            sampleRate = if (tele[1].toInt() > 0) tele[1].toInt() else entry.sampleRate,
            channels = if (tele[2].toInt() > 0) tele[2].toInt() else entry.channels,
            lengthMs = if (tele[3] > 0f) tele[3] else entry.lengthMs,
            lengthSamples = if (tele[4].toInt() > 0) tele[4].toInt() else entry.lengthSamples,
            wasResampled = tele[5] > 0.5f,
            peakDb = tele[8],
            rmsDb = tele[9],
            centroidHz = tele[10],
            decayTailMs = tele[11]
        )
        Log.i(
            TAG,
            "IR carregado da biblioteca: nome='${updated.name}', taxa=${updated.sampleRate}Hz, canais=${updated.channels}, " +
                "duração=${"%.2f".format(updated.lengthMs)}ms, peak=${"%.1f".format(updated.peakDb)}dB, " +
                "rms=${"%.1f".format(updated.rmsDb)}dB, centroide=${"%.0f".format(updated.centroidHz)}Hz, " +
                "tail=${"%.1f".format(updated.decayTailMs)}ms, reamostrado=${updated.wasResampled}"
        )
        updated
    }

    fun deleteEntry(context: Context, entry: IRLibraryEntry) {
        runCatching { File(entry.filePath).delete() }
        libraryItems.removeAll { it.id == entry.id }
        saveUserEntries(context)
    }

    private fun loadIntoConvolverInternal(
        context: Context,
        filePath: String,
        displayName: String,
        isRawPcm: Boolean,
        rawSampleRate: Int,
        rawIsFloat32: Boolean,
        rawChannels: Int,
        slotId: Int
    ): IRLibraryEntry? {
        val tele = FloatArray(14)
        val loaded = DspNative.withInstance(12, slotId) {
            val ok = if (isRawPcm) {
                DspNative.loadIrRaw(filePath, rawSampleRate, rawIsFloat32, rawChannels)
            } else {
                DspNative.loadIr(filePath)
            }
            if (ok) DspNative.getIrTelemetry(tele)
            ok
        }
        if (!loaded) return null

        val sr = if (tele[1].toInt() > 0) tele[1].toInt() else rawSampleRate
        val ch = if (tele[2].toInt() > 0) tele[2].toInt() else rawChannels
        val durationMs = tele[3]
        val samples = tele[4].toInt()
        val resampled = tele[5] > 0.5f
        val peakDb = tele[8]
        val rmsDb = tele[9]
        val centroidHz = tele[10]
        val decayTailMs = tele[11]

        Log.i(
            TAG,
            "IR importado: nome='$displayName', taxa=${sr}Hz, canais=$ch, duração=${"%.2f".format(durationMs)}ms, " +
                "frames=$samples, peak=${"%.1f".format(peakDb)}dB, rms=${"%.1f".format(rmsDb)}dB, " +
                "centroide=${"%.0f".format(centroidHz)}Hz, tail=${"%.1f".format(decayTailMs)}ms, reamostrado=$resampled"
        )

        val entry = IRLibraryEntry(
            id = "ir_${System.currentTimeMillis()}",
            name = displayName,
            sampleRate = sr,
            channels = ch,
            lengthMs = durationMs,
            lengthSamples = samples,
            wasResampled = resampled,
            isRawPcm = isRawPcm,
            rawIsFloat32 = rawIsFloat32,
            filePath = filePath,
            peakDb = peakDb,
            rmsDb = rmsDb,
            centroidHz = centroidHz,
            decayTailMs = decayTailMs
        )

        libraryItems.removeAll { it.filePath == filePath }
        libraryItems.add(0, entry)
        saveUserEntries(context)
        return entry
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) result = cursor.getString(idx)
                }
            }
        }
        if (result == null) {
            result = uri.path?.substringAfterLast('/')
        }
        return result
    }

    private fun cleanFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}
