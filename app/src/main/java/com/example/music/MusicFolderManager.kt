package com.example.music

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class AudioTrackItem(
    val name: String,
    val uriString: String,
    val sizeBytes: Long,
    val extension: String
) {
    val formattedSize: String
        get() {
            if (sizeBytes <= 0) return "Desconhecido"
            val mb = sizeBytes / (1024.0 * 1024.0)
            return String.format(Locale.US, "%.1f MB", mb)
        }

    val uri: Uri
        get() = Uri.parse(uriString)
}

object MusicFolderManager {

    private const val PREFS_NAME = "dsp_music_folder_prefs"
    private const val KEY_FOLDER_URI = "saved_music_folder_uri"
    private const val KEY_FOLDER_NAME = "saved_music_folder_name"
    private const val KEY_TRACKS_JSON = "saved_music_tracks_json"

    val supportedExtensions = setOf("wav", "mp3", "flac", "ogg", "m4a", "aac", "aiff", "opus")

    var currentFolderUri by mutableStateOf<String?>(null)
    var currentFolderName by mutableStateOf<String?>(null)
    var isScanning by mutableStateOf(false)
    val savedTracks = mutableStateListOf<AudioTrackItem>()

    /**
     * Initializes and loads any previously saved folder and audio library from SharedPreferences.
     */
    fun init(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val uriStr = prefs.getString(KEY_FOLDER_URI, null)
            val nameStr = prefs.getString(KEY_FOLDER_NAME, null)
            val jsonStr = prefs.getString(KEY_TRACKS_JSON, null)

            currentFolderUri = uriStr
            currentFolderName = nameStr

            if (!jsonStr.isNullOrEmpty()) {
                val list = parseTracksJson(jsonStr)
                savedTracks.clear()
                savedTracks.addAll(list)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Scans an OpenDocumentTree folder for all supported audio files, takes persistable URI permissions,
     * updates reactive state, and persists the playlist to SharedPreferences.
     */
    suspend fun scanAndSaveDirectory(context: Context, treeUri: Uri): List<AudioTrackItem> {
        return withContext(Dispatchers.IO) {
            isScanning = true
            val results = mutableListOf<AudioTrackItem>()
            try {
                // Grant persistable permission so it survives phone restarts
                try {
                    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                    context.contentResolver.takePersistableUriPermission(treeUri, flags)
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                val docTree = DocumentFile.fromTreeUri(context, treeUri)
                val folderName = docTree?.name ?: "Pasta de Músicas"

                scanRecursive(docTree, results)

                // Sort alphabetically by file name
                results.sortBy { it.name.lowercase() }

                // Save to state
                withContext(Dispatchers.Main) {
                    currentFolderUri = treeUri.toString()
                    currentFolderName = folderName
                    savedTracks.clear()
                    savedTracks.addAll(results)
                }

                // Persist to SharedPreferences
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val jsonArr = JSONArray()
                results.forEach { item ->
                    val obj = JSONObject()
                    obj.put("name", item.name)
                    obj.put("uri", item.uriString)
                    obj.put("size", item.sizeBytes)
                    obj.put("ext", item.extension)
                    jsonArr.put(obj)
                }

                prefs.edit()
                    .putString(KEY_FOLDER_URI, treeUri.toString())
                    .putString(KEY_FOLDER_NAME, folderName)
                    .putString(KEY_TRACKS_JSON, jsonArr.toString())
                    .apply()

            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                withContext(Dispatchers.Main) {
                    isScanning = false
                }
            }
            results
        }
    }

    /**
     * Rescans the currently active folder if one was previously selected.
     */
    suspend fun rescanCurrentFolder(context: Context): List<AudioTrackItem> {
        val uriStr = currentFolderUri ?: return emptyList()
        return scanAndSaveDirectory(context, Uri.parse(uriStr))
    }

    /**
     * Clears the saved library preferences.
     */
    fun clearLibrary(context: Context) {
        currentFolderUri = null
        currentFolderName = null
        savedTracks.clear()
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().clear().apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun scanRecursive(docFile: DocumentFile?, outList: MutableList<AudioTrackItem>) {
        if (docFile == null || !docFile.exists()) return
        val files = docFile.listFiles()
        for (file in files) {
            if (file.isDirectory) {
                scanRecursive(file, outList)
            } else {
                val fileName = file.name ?: ""
                val ext = fileName.substringAfterLast('.', "").lowercase()
                val isAudioMime = file.type?.startsWith("audio/") == true
                if (supportedExtensions.contains(ext) || isAudioMime) {
                    outList.add(
                        AudioTrackItem(
                            name = fileName,
                            uriString = file.uri.toString(),
                            sizeBytes = file.length(),
                            extension = ext.ifEmpty { "audio" }.uppercase()
                        )
                    )
                }
            }
        }
    }

    private fun parseTracksJson(jsonStr: String): List<AudioTrackItem> {
        val list = mutableListOf<AudioTrackItem>()
        val arr = JSONArray(jsonStr)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                AudioTrackItem(
                    name = obj.getString("name"),
                    uriString = obj.getString("uri"),
                    sizeBytes = obj.optLong("size", 0L),
                    extension = obj.optString("ext", "WAV")
                )
            )
        }
        return list
    }
}
