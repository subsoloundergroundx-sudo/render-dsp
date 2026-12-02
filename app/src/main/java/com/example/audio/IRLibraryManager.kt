package com.example.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.DspNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.*

data class IRLibraryEntry(
    val id: String,
    var name: String,
    val category: String, // "Room", "Plate", "Hardware / Tape", "Cabinet / Speaker", "Custom / User"
    val sampleRate: Int,
    val channels: Int,
    val lengthMs: Float,
    val lengthSamples: Int,
    val isTrueStereo: Boolean,
    val filePath: String?,
    val isFactory: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

object IRLibraryManager {
    private const val TAG = "IRLibraryManager"
    private const val PREFS_NAME = "ir_library_prefs"
    private const val PREFS_KEY_ITEMS = "library_items_json"

    val libraryItems = mutableListOf<IRLibraryEntry>()

    fun init(context: Context) {
        libraryItems.clear()
        val irDir = File(context.filesDir, "ir_library")
        if (!irDir.exists()) irDir.mkdirs()

        // 1. Load factory presets if not already generated
        loadFactoryPresets(context, irDir)

        // 2. Load user items from SharedPreferences
        loadSavedUserEntries(context)
    }

    private fun loadFactoryPresets(context: Context, irDir: File) {
        val factoryPresets = listOf(
            IRLibraryEntry(
                id = "factory_lexicon_room",
                name = "Lexicon 480L Studio Room",
                category = "Room",
                sampleRate = 48000,
                channels = 2,
                lengthMs = 1200f,
                lengthSamples = 57600,
                isTrueStereo = false,
                filePath = null,
                isFactory = true
            ),
            IRLibraryEntry(
                id = "factory_emt_plate",
                name = "EMT 140 Lush Vintage Plate",
                category = "Plate",
                sampleRate = 48000,
                channels = 2,
                lengthMs = 1850f,
                lengthSamples = 88800,
                isTrueStereo = false,
                filePath = null,
                isFactory = true
            ),
            IRLibraryEntry(
                id = "factory_studer_tape",
                name = "Studer A800 Magnetic Tape Head",
                category = "Hardware / Tape",
                sampleRate = 48000,
                channels = 2,
                lengthMs = 350f,
                lengthSamples = 16800,
                isTrueStereo = false,
                filePath = null,
                isFactory = true
            ),
            IRLibraryEntry(
                id = "factory_clean_cab",
                name = "Audiophile Studio Linear Monitor",
                category = "Cabinet / Speaker",
                sampleRate = 48000,
                channels = 2,
                lengthMs = 250f,
                lengthSamples = 12000,
                isTrueStereo = false,
                filePath = null,
                isFactory = true
            ),
            IRLibraryEntry(
                id = "factory_true_stereo_ambience",
                name = "4-Ch True Stereo Concert Ambience",
                category = "Spatial / True Stereo",
                sampleRate = 48000,
                channels = 4,
                lengthMs = 1500f,
                lengthSamples = 72000,
                isTrueStereo = true,
                filePath = null,
                isFactory = true
            )
        )

        for (fp in factoryPresets) {
            libraryItems.add(fp)
        }
    }

    private fun loadSavedUserEntries(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonStr = prefs.getString(PREFS_KEY_ITEMS, null) ?: return
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val entry = IRLibraryEntry(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    category = obj.optString("category", "Custom / User"),
                    sampleRate = obj.getInt("sampleRate"),
                    channels = obj.getInt("channels"),
                    lengthMs = obj.getDouble("lengthMs").toFloat(),
                    lengthSamples = obj.getInt("lengthSamples"),
                    isTrueStereo = obj.getBoolean("isTrueStereo"),
                    filePath = obj.optString("filePath", null),
                    isFactory = false,
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                )
                // Check if file still exists
                if (entry.filePath != null && File(entry.filePath).exists()) {
                    libraryItems.add(entry)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading saved IR entries", e)
        }
    }

    fun saveUserEntries(context: Context) {
        try {
            val array = JSONArray()
            for (item in libraryItems) {
                if (!item.isFactory) {
                    val obj = JSONObject()
                    obj.put("id", item.id)
                    obj.put("name", item.name)
                    obj.put("category", item.category)
                    obj.put("sampleRate", item.sampleRate)
                    obj.put("channels", item.channels)
                    obj.put("lengthMs", item.lengthMs.toDouble())
                    obj.put("lengthSamples", item.lengthSamples)
                    obj.put("isTrueStereo", item.isTrueStereo)
                    obj.put("filePath", item.filePath)
                    obj.put("timestamp", item.timestamp)
                    array.put(obj)
                }
            }
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(PREFS_KEY_ITEMS, array.toString()).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving IR entries", e)
        }
    }

    suspend fun loadEntryIntoConvolver(entry: IRLibraryEntry, slotId: Int = 0): Boolean = withContext(Dispatchers.IO) {
        DspNative.withInstance(12, slotId) {
            if (entry.isFactory) {
                // Generate synthetic factory impulse and load directly into C++ engine buffer
                return@withInstance loadFactoryImpulse(entry.id, entry.name)
            }

            if (entry.filePath != null && File(entry.filePath).exists()) {
                return@withInstance DspNative.loadIrFromFile(entry.filePath)
            }

            return@withInstance false
        }
    }

    private fun loadFactoryImpulse(factoryId: String, displayName: String): Boolean {
        val sampleRate = 48000
        val rnd = java.util.Random(1337)

        when (factoryId) {
            "factory_lexicon_room" -> {
                val len = (sampleRate * 1.2f).toInt()
                val left = FloatArray(len)
                val right = FloatArray(len)
                left[0] = 1.0f
                right[0] = 1.0f

                // Early reflections + dense decay tail
                val earlyTimes = intArrayOf(120, 260, 480, 820, 1150, 1600, 2200)
                val earlyGains = floatArrayOf(0.7f, -0.55f, 0.45f, -0.38f, 0.28f, -0.2f, 0.15f)
                for (i in earlyTimes.indices) {
                    val tL = earlyTimes[i]
                    val tR = earlyTimes[i] + 45
                    if (tL < len) left[tL] += earlyGains[i]
                    if (tR < len) right[tR] += earlyGains[i] * 0.9f
                }

                // Diffuse decay tail
                val decayRate = 6.91 / (sampleRate * 1.2) // -60dB at 1.2s
                var lpfL = 0.0f
                var lpfR = 0.0f
                for (i in 100 until len) {
                    val env = exp(-decayRate * i).toFloat()
                    val noiseL = (rnd.nextFloat() * 2f - 1f) * env * 0.35f
                    val noiseR = (rnd.nextFloat() * 2f - 1f) * env * 0.35f
                    lpfL += 0.3f * (noiseL - lpfL)
                    lpfR += 0.3f * (noiseR - lpfR)
                    left[i] += lpfL
                    right[i] += lpfR
                }

                return DspNative.loadIrFromBuffer(left, right, null, null, len, sampleRate, 2, false, displayName)
            }

            "factory_emt_plate" -> {
                val len = (sampleRate * 1.85f).toInt()
                val left = FloatArray(len)
                val right = FloatArray(len)
                left[0] = 0.9f
                right[0] = 0.9f

                val decayRate = 6.91 / (sampleRate * 1.85)
                var stateL = 0.0f
                var stateR = 0.0f
                for (i in 0 until len) {
                    val env = exp(-decayRate * i).toFloat()
                    // Shimmering high-density plate dispersion
                    val noiseL = (rnd.nextFloat() * 2f - 1f) * env * 0.45f
                    val noiseR = (rnd.nextFloat() * 2f - 1f) * env * 0.45f
                    val hf = sin(i * 0.08) * env * 0.15f
                    stateL = 0.75f * stateL + 0.25f * noiseL
                    stateR = 0.75f * stateR + 0.25f * noiseR
                    left[i] += (stateL + hf).toFloat()
                    right[i] += (stateR - hf).toFloat()
                }

                return DspNative.loadIrFromBuffer(left, right, null, null, len, sampleRate, 2, false, displayName)
            }

            "factory_studer_tape" -> {
                val len = (sampleRate * 0.35f).toInt()
                val left = FloatArray(len)
                val right = FloatArray(len)

                // Main tape head pulse (Sinc-like head resonance + warm low bump)
                for (i in 0 until min(512, len)) {
                    val t = (i - 16).toFloat()
                    val sinc = if (t == 0f) 1.0f else (sin(t * 0.4f) / (t * 0.4f))
                    val bump = exp(-0.02 * i).toFloat() * 0.15f
                    left[i] = sinc * exp(-0.05 * abs(t)).toFloat() + bump
                    right[i] = left[i]
                }

                return DspNative.loadIrFromBuffer(left, right, null, null, len, sampleRate, 2, false, displayName)
            }

            "factory_clean_cab" -> {
                val len = (sampleRate * 0.25f).toInt()
                val left = FloatArray(len)
                val right = FloatArray(len)

                // Speaker cone resonance and air dispersion
                for (i in 0 until min(1024, len)) {
                    val env = exp(-0.015 * i).toFloat()
                    val res = sin(i * 0.15).toFloat() * env * 0.6f
                    left[i] = if (i == 0) 1.0f else res
                    right[i] = left[i]
                }

                return DspNative.loadIrFromBuffer(left, right, null, null, len, sampleRate, 2, false, displayName)
            }

            "factory_true_stereo_ambience" -> {
                val len = (sampleRate * 1.5f).toInt()
                val sLL = FloatArray(len)
                val sLR = FloatArray(len)
                val sRL = FloatArray(len)
                val sRR = FloatArray(len)

                sLL[0] = 1.0f
                sRR[0] = 1.0f
                // Cross-talk Haas delay (15ms delay on LR and RL cross-kernels)
                val crossDelay = (sampleRate * 0.015f).toInt()
                if (crossDelay < len) {
                    sLR[crossDelay] = 0.45f
                    sRL[crossDelay] = 0.45f
                }

                val decayRate = 6.91 / (sampleRate * 1.5)
                for (i in 100 until len) {
                    val env = exp(-decayRate * i).toFloat()
                    sLL[i] += (rnd.nextFloat() * 2f - 1f) * env * 0.25f
                    sRR[i] += (rnd.nextFloat() * 2f - 1f) * env * 0.25f
                    sLR[i] += (rnd.nextFloat() * 2f - 1f) * env * 0.18f
                    sRL[i] += (rnd.nextFloat() * 2f - 1f) * env * 0.18f
                }

                return DspNative.loadIrFromBuffer(sLL, sLR, sRL, sRR, len, sampleRate, 4, true, displayName)
            }
        }
        return false
    }

    suspend fun importUserIr(context: Context, uri: Uri, customName: String? = null, slotId: Int = 0): IRLibraryEntry? = withContext(Dispatchers.IO) {
        try {
            val fileName = customName ?: getFileName(context, uri) ?: "imported_ir.wav"
            val irDir = File(context.filesDir, "ir_library")
            if (!irDir.exists()) irDir.mkdirs()

            val destFile = File(irDir, "ir_${System.currentTimeMillis()}_${cleanFileName(fileName)}")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }

            if (!destFile.exists() || destFile.length() == 0L) {
                return@withContext null
            }

            val tele = FloatArray(6)
            val loaded = DspNative.withInstance(12, slotId) {
                val ok = DspNative.loadIrFromFile(destFile.absolutePath)
                if (ok) DspNative.getIrTelemetry(tele)
                ok
            }
            if (!loaded) {
                destFile.delete()
                return@withContext null
            }

            val lengthMs = tele[0]
            val channels = tele[1].toInt()
            val sampleRate = tele[2].toInt()
            val isTrueStereo = tele[3] > 0.5f
            val lengthSamples = tele[4].toInt()

            val entry = IRLibraryEntry(
                id = "user_${System.currentTimeMillis()}",
                name = fileName.substringBeforeLast("."),
                category = "Custom / User",
                sampleRate = if (sampleRate > 0) sampleRate else 48000,
                channels = if (channels > 0) channels else 2,
                lengthMs = if (lengthMs > 0f) lengthMs else 500f,
                lengthSamples = lengthSamples,
                isTrueStereo = isTrueStereo,
                filePath = destFile.absolutePath,
                isFactory = false
            )

            libraryItems.add(entry)
            saveUserEntries(context)
            return@withContext entry
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import IR file", e)
            return@withContext null
        }
    }

    suspend fun importTrueStereoPair(
        context: Context,
        uri1: Uri,
        uri2: Uri,
        customName: String? = null,
        slotId: Int = 0
    ): IRLibraryEntry? = withContext(Dispatchers.IO) {
        try {
            val name1 = getFileName(context, uri1) ?: "left_pair.wav"
            val name2 = getFileName(context, uri2) ?: "right_pair.wav"
            val baseName = customName ?: "${name1.substringBeforeLast(".")} + ${name2.substringBeforeLast(".")}"

            val irDir = File(context.filesDir, "ir_library")
            if (!irDir.exists()) irDir.mkdirs()

            val destFile1 = File(irDir, "ts1_${System.currentTimeMillis()}_${cleanFileName(name1)}")
            val destFile2 = File(irDir, "ts2_${System.currentTimeMillis()}_${cleanFileName(name2)}")

            context.contentResolver.openInputStream(uri1)?.use { input ->
                FileOutputStream(destFile1).use { output -> input.copyTo(output) }
            }
            context.contentResolver.openInputStream(uri2)?.use { input ->
                FileOutputStream(destFile2).use { output -> input.copyTo(output) }
            }

            val tele = FloatArray(6)
            val loaded = DspNative.withInstance(12, slotId) {
                val ok = DspNative.loadTrueStereoIrFromFiles(destFile1.absolutePath, destFile2.absolutePath)
                if (ok) DspNative.getIrTelemetry(tele)
                ok
            }
            if (!loaded) {
                destFile1.delete()
                destFile2.delete()
                return@withContext null
            }

            val lengthMs = tele[0]
            val channels = 4
            val sampleRate = tele[2].toInt()
            val lengthSamples = tele[4].toInt()

            val entry = IRLibraryEntry(
                id = "ts_pair_${System.currentTimeMillis()}",
                name = baseName,
                category = "Spatial / True Stereo",
                sampleRate = if (sampleRate > 0) sampleRate else 48000,
                channels = channels,
                lengthMs = if (lengthMs > 0f) lengthMs else 500f,
                lengthSamples = lengthSamples,
                isTrueStereo = true,
                filePath = destFile1.absolutePath,
                isFactory = false
            )

            libraryItems.add(entry)
            saveUserEntries(context)
            return@withContext entry
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import True Stereo IR pair", e)
            return@withContext null
        }
    }

    fun deleteEntry(context: Context, entry: IRLibraryEntry): Boolean {
        if (entry.isFactory) return false
        if (entry.filePath != null) {
            try {
                File(entry.filePath).delete()
            } catch (e: Exception) {
                Log.e(TAG, "Could not delete file ${entry.filePath}", e)
            }
        }
        libraryItems.remove(entry)
        saveUserEntries(context)
        return true
    }

    fun renameEntry(context: Context, entry: IRLibraryEntry, newName: String) {
        entry.name = newName
        saveUserEntries(context)
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) {
                        result = it.getString(nameIndex)
                    }
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result
    }

    private fun cleanFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}
