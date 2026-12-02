package com.example.project

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.AppState
import com.example.layout.CustomLayoutPreset
import com.example.layout.LayoutManager
import com.example.ui.theme.AppVisualTheme
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * AutosaveManager:
 * - Configurable interval autosave: Off (0 min), 10 min, 15 min (plus 5/20 min compatibility).
 * - Periodic background auto-saving of complete project JSON (with date, time, theme, DPI, layout, chain, and DSP state).
 * - Direct complete project JSON file save & import/export support.
 */
object AutosaveManager {
    private const val TAG = "AutosaveManager"
    private const val PREFS_NAME = "dsp_autosave_prefs"
    private const val KEY_AUTOSAVE_INTERVAL = "autosave_interval_minutes"
    private const val KEY_RENDER_COMPLETED = "last_render_completed"
    private const val KEY_LAST_AUTOSAVE_TIME = "last_autosave_timestamp"
    private const val KEY_LAST_SAVED_JSON_PATH = "last_saved_json_path"
    private const val RECOVERY_SESSION_FILE = "session_recovery.json"
    private const val SAVED_PROJECTS_DIR = "saved_projects_json"

    private var autosaveJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    var autosaveIntervalMinutes by mutableIntStateOf(10) // Options: 0 (Off), 10, 15 (and 5, 20)
        private set

    var lastAutosaveTimestamp by mutableLongStateOf(0L)
        private set

    var lastSavedJsonPath by mutableStateOf<String?>(null)
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        autosaveIntervalMinutes = prefs.getInt(KEY_AUTOSAVE_INTERVAL, 10)
        lastAutosaveTimestamp = prefs.getLong(KEY_LAST_AUTOSAVE_TIME, 0L)
        lastSavedJsonPath = prefs.getString(KEY_LAST_SAVED_JSON_PATH, null)
        startAutosaveLoop(context)
    }

    fun setAutosaveInterval(context: Context, minutes: Int) {
        autosaveIntervalMinutes = when (minutes) {
            0, 5, 10, 15, 20 -> minutes
            else -> 10
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_AUTOSAVE_INTERVAL, autosaveIntervalMinutes).apply()
        startAutosaveLoop(context)
    }

    fun startAutosaveLoop(context: Context) {
        autosaveJob?.cancel()
        if (autosaveIntervalMinutes <= 0) {
            Log.i(TAG, "Autosave loop stopped (disabled by user).")
            return
        }

        autosaveJob = scope.launch {
            while (isActive) {
                delay(autosaveIntervalMinutes * 60 * 1000L)
                try {
                    if (AppState.chainOrder.isNotEmpty() || !AppState.importedAudioPath.isNullOrEmpty()) {
                        performAutosave(context)
                    }
                } catch (e: Throwable) {
                    Log.e(TAG, "Error in autosave loop: ${e.message}")
                }
            }
        }
    }

    /**
     * Builds a complete JSON snapshot including date/time metadata, theme, DPI, layout preset,
     * minimalist mode, plugin chain, and all DSP module parameters.
     */
    fun buildCompleteProjectJson(projectName: String = "RenderDSP Project"): JSONObject {
        val nowMs = System.currentTimeMillis()
        val nowDate = Date(nowMs)
        val dateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())

        val chainArr = JSONArray()
        AppState.chainOrder.forEach { chainArr.put(it) }

        val dspStateObj = try {
            JSONObject(ProjectSerializer.serializeCurrentState())
        } catch (_: Throwable) {
            JSONObject()
        }

        return JSONObject().apply {
            put("format", "RenderDSP_CompleteProject_v2")
            put("projectName", projectName.ifBlank { "RenderDSP Project" })
            put("savedAtMillis", nowMs)
            put("savedDate", dateFmt.format(nowDate))
            put("savedTime", timeFmt.format(nowDate))
            put("savedDateTimeIso", isoFmt.format(nowDate))
            put("autosaveIntervalMinutes", autosaveIntervalMinutes)
            put("theme", AppState.currentVisualTheme.name)
            put("dpiScale", LayoutManager.activePreset.uiDensityScale.toDouble())
            put("minimalistOptionsMode", AppState.minimalistOptionsMode)
            put("layoutPreset", LayoutManager.activePreset.toJson())
            put("chainOrder", chainArr)
            put("chain", chainArr.toString())
            put("state", dspStateObj.toString())
            put("dspState", dspStateObj)
            put("timestamp", nowMs)
        }
    }

    /**
     * Saves a complete timestamped JSON project file in internal storage and updates recovery state.
     */
    fun saveCompleteProjectJsonFile(context: Context, projectName: String = "RenderDSP_Project"): File? {
        return try {
            val nowMs = System.currentTimeMillis()
            val fileStamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault()).format(Date(nowMs))
            val safeName = projectName.trim().ifBlank { "Projeto" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val dir = File(context.filesDir, SAVED_PROJECTS_DIR).apply { if (!exists()) mkdirs() }
            val jsonFile = File(dir, "${safeName}_$fileStamp.json")
            val jsonObj = buildCompleteProjectJson(projectName)
            jsonFile.writeText(jsonObj.toString(2))

            // Also update crash-recovery session file
            val recoveryFile = File(context.filesDir, RECOVERY_SESSION_FILE)
            recoveryFile.writeText(jsonObj.toString())

            lastAutosaveTimestamp = nowMs
            lastSavedJsonPath = jsonFile.absolutePath
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putLong(KEY_LAST_AUTOSAVE_TIME, lastAutosaveTimestamp)
                .putString(KEY_LAST_SAVED_JSON_PATH, lastSavedJsonPath)
                .putBoolean(KEY_RENDER_COMPLETED, false)
                .apply()

            Log.i(TAG, "✓ Complete project JSON saved: ${jsonFile.name} (${jsonFile.length()} bytes)")
            jsonFile
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to save complete project JSON: ${e.message}")
            null
        }
    }

    fun getSavedJsonFiles(context: Context): List<File> {
        val dir = File(context.filesDir, SAVED_PROJECTS_DIR)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    /**
     * Restores a complete project JSON exported/saved via buildCompleteProjectJson.
     */
    fun restoreCompleteProjectJson(context: Context, jsonText: String): Boolean {
        return try {
            val obj = JSONObject(jsonText)
            val chainJson = when {
                obj.has("chainOrder") -> obj.getJSONArray("chainOrder").toString()
                obj.has("chain") -> obj.getString("chain")
                else -> "[]"
            }
            val stateJson = when {
                obj.has("dspState") -> obj.getJSONObject("dspState").toString()
                obj.has("state") -> obj.getString("state")
                else -> return false
            }

            ProjectSerializer.restoreState(chainJson, stateJson)

            obj.optString("theme", "").takeIf { it.isNotBlank() }?.let { themeName ->
                try {
                    AppState.setVisualTheme(AppVisualTheme.valueOf(themeName), context)
                } catch (_: Throwable) {}
            }

            if (obj.has("layoutPreset")) {
                try {
                    val preset = CustomLayoutPreset.fromJson(obj.getJSONObject("layoutPreset"))
                    LayoutManager.applyPreset(preset, context)
                } catch (_: Throwable) {}
            } else if (obj.has("dpiScale")) {
                LayoutManager.setUiDensityScale(obj.optDouble("dpiScale", 1.0).toFloat(), context)
            }

            if (obj.has("minimalistOptionsMode")) {
                AppState.setMinimalistOptionsMode(obj.optBoolean("minimalistOptionsMode", false), context)
            }

            true
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to restore complete project JSON: ${e.message}")
            false
        }
    }

    fun formatTimestamp(ms: Long): String {
        if (ms <= 0L) return "Ainda não salvo"
        return SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date(ms))
    }

    /**
     * Saves current session to persistent recovery file (and rolling autosave JSON).
     */
    fun performAutosave(context: Context) {
        try {
            val jsonObj = buildCompleteProjectJson("Autosave")
            val recoveryFile = File(context.filesDir, RECOVERY_SESSION_FILE)
            recoveryFile.writeText(jsonObj.toString())

            val dir = File(context.filesDir, SAVED_PROJECTS_DIR).apply { if (!exists()) mkdirs() }
            val rollingFile = File(dir, "autosave_latest.json")
            rollingFile.writeText(jsonObj.toString(2))

            lastAutosaveTimestamp = jsonObj.optLong("savedAtMillis", System.currentTimeMillis())
            lastSavedJsonPath = rollingFile.absolutePath
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putLong(KEY_LAST_AUTOSAVE_TIME, lastAutosaveTimestamp)
                .putString(KEY_LAST_SAVED_JSON_PATH, lastSavedJsonPath)
                .putBoolean(KEY_RENDER_COMPLETED, false)
                .apply()
            Log.i(TAG, "✓ Autosave completed at ${formatTimestamp(lastAutosaveTimestamp)} (${recoveryFile.length()} bytes)")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to perform autosave: ${e.message}")
        }
    }

    fun clearRecoverySession(context: Context) {
        val recoveryFile = File(context.filesDir, RECOVERY_SESSION_FILE)
        if (recoveryFile.exists()) {
            recoveryFile.delete()
        }
    }

    fun onAppStartup(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val renderCompleted = prefs.getBoolean(KEY_RENDER_COMPLETED, false)
        val recoveryFile = File(context.filesDir, RECOVERY_SESSION_FILE)

        if (renderCompleted) {
            Log.i(TAG, "Last project was rendered successfully. Initializing clean workspace.")
            ProjectSerializer.resetToCleanState()
            if (recoveryFile.exists()) {
                recoveryFile.delete()
            }
            prefs.edit().putBoolean(KEY_RENDER_COMPLETED, false).apply()
            return false
        } else {
            if (recoveryFile.exists() && recoveryFile.length() > 0) {
                try {
                    val content = recoveryFile.readText()
                    val sessionObj = JSONObject(content)
                    val chainJson = when {
                        sessionObj.has("chainOrder") -> sessionObj.getJSONArray("chainOrder").toString()
                        else -> sessionObj.getString("chain")
                    }
                    val stateJson = when {
                        sessionObj.has("dspState") -> sessionObj.getJSONObject("dspState").toString()
                        else -> sessionObj.getString("state")
                    }
                    Log.i(TAG, "Restoring previous active session from recovery file...")
                    ProjectSerializer.restoreState(chainJson, stateJson)
                    return true
                } catch (e: Throwable) {
                    Log.e(TAG, "Failed to restore autosaved session: ${e.message}")
                }
            }
        }
        return false
    }

    fun markRenderCompleted(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_RENDER_COMPLETED, true).apply()
        clearRecoverySession(context)
        Log.i(TAG, "✓ Render marked as completed. Next app launch will start clean.")
    }

    fun markSessionDirty(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_RENDER_COMPLETED, false)) {
            prefs.edit().putBoolean(KEY_RENDER_COMPLETED, false).apply()
        }
    }
}
