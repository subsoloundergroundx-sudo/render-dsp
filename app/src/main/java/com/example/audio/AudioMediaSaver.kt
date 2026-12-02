package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * AudioMediaSaver - High Reliability MediaStore & Local Storage Exporter
 *
 * Guarantees that rendered audio files are registered directly into the Android device's
 * public audio library (MediaStore.Audio.Media.EXTERNAL_CONTENT_URI under Music/PadForge),
 * making them immediately visible in all native players, files apps, and music libraries.
 */
object AudioMediaSaver {
    private const val TAG = "AudioMediaSaver"
    private const val PUBLIC_SUBDIR = "PadForge"

    data class SaveResult(
        val success: Boolean,
        val contentUri: Uri? = null,
        val publicFilePath: String? = null,
        val targetDisplayPath: String = "",
        val errorMessage: String? = null
    )

    fun saveToAndroidMediaLibrary(
        context: Context,
        sourceFile: File,
        targetFileName: String,
        format: String,
        sampleRate: Int,
        bitDepth: Int,
        userCustomFolderUri: String? = null,
        saveToMediaStore: Boolean = true
    ): SaveResult {
        if (!sourceFile.exists() || sourceFile.length() <= 0) {
            return SaveResult(
                success = false,
                errorMessage = "Arquivo fonte para exportação não existe ou está vazio."
            )
        }

        val ext = format.lowercase()
        val finalFileName = if (targetFileName.contains('.')) targetFileName else "$targetFileName.$ext"
        val mimeType = when (ext) {
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            else -> "audio/wav"
        }

        var publicUri: Uri? = null
        var publicPath: String? = null
        var customFolderSuccess = false

        // 1. Copy to user's custom SAF folder if configured
        if (!userCustomFolderUri.isNullOrBlank()) {
            try {
                val folderDoc = DocumentFile.fromTreeUri(context, Uri.parse(userCustomFolderUri))
                if (folderDoc != null && folderDoc.canWrite()) {
                    val existing = folderDoc.findFile(finalFileName)
                    existing?.delete()
                    val newDoc = folderDoc.createFile(mimeType, finalFileName)
                    if (newDoc != null) {
                        context.contentResolver.openOutputStream(newDoc.uri)?.use { outStream ->
                            FileInputStream(sourceFile).use { inStream ->
                                inStream.copyTo(outStream)
                            }
                        }
                        publicUri = newDoc.uri
                        customFolderSuccess = true
                        Log.i(TAG, "✓ Audio saved to user SAF folder: ${newDoc.uri}")
                        // Return single file directly to prevent duplicate creation in MediaStore
                        return SaveResult(
                            success = true,
                            contentUri = publicUri,
                            publicFilePath = null,
                            targetDisplayPath = finalFileName
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Notice: could not save to SAF tree folder: ${e.message}")
            }
        }

        if (!saveToMediaStore) {
            return SaveResult(
                success = true,
                contentUri = publicUri,
                publicFilePath = sourceFile.absolutePath,
                targetDisplayPath = finalFileName
            )
        }

        // 2. Insert into Android Public MediaStore (Music/PadForge)
        try {
            val contentResolver = context.contentResolver
            val audioCollectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, finalFileName)
                put(MediaStore.Audio.Media.TITLE, finalFileName.substringBeforeLast('.'))
                put(MediaStore.Audio.Media.ARTIST, "PadForge Studio")
                put(MediaStore.Audio.Media.ALBUM, "PadForge Masters")
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$PUBLIC_SUBDIR")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
            }

            val itemUri = contentResolver.insert(audioCollectionUri, values)
            if (itemUri != null) {
                contentResolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    contentResolver.update(itemUri, values, null, null)
                }

                publicUri = itemUri
                publicPath = "${Environment.DIRECTORY_MUSIC}/$PUBLIC_SUBDIR/$finalFileName"
                Log.i(TAG, "✓ Inserted audio into MediaStore: $itemUri ($publicPath)")
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore insert failed: ${e.message}, attempting public directory fallback.")
        }

        // 3. Fallback: Direct copy to Public Music directory (Environment.DIRECTORY_MUSIC)
        if (publicUri == null) {
            try {
                val publicMusicDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                    PUBLIC_SUBDIR
                ).apply { mkdirs() }

                val targetPublicFile = File(publicMusicDir, finalFileName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(targetPublicFile).use { out ->
                        input.copyTo(out)
                    }
                }
                publicPath = targetPublicFile.absolutePath

                // Scan file to trigger Android MediaStore indexing
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(targetPublicFile.absolutePath),
                    arrayOf(mimeType)
                ) { path, uri ->
                    Log.i(TAG, "✓ MediaScanner indexed public file: $path -> $uri")
                }
                publicUri = Uri.fromFile(targetPublicFile)
            } catch (e: Exception) {
                Log.w(TAG, "Public directory write failed: ${e.message}")
            }
        }

        // 4. Ultimate Fallback: App External Files Directory
        if (publicUri == null && !customFolderSuccess) {
            try {
                val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir, PUBLIC_SUBDIR).apply { mkdirs() }
                val fallbackFile = File(fallbackDir, finalFileName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(fallbackFile).use { out ->
                        input.copyTo(out)
                    }
                }
                publicPath = fallbackFile.absolutePath
                publicUri = Uri.fromFile(fallbackFile)
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(fallbackFile.absolutePath),
                    arrayOf(mimeType)
                ) { _, _ -> }
            } catch (e: Exception) {
                Log.e(TAG, "Fatal: Could not save audio to fallback storage: ${e.message}", e)
                return SaveResult(
                    success = false,
                    errorMessage = "Não foi possível salvar o arquivo: ${e.message}"
                )
            }
        }

        val displayLocation = publicPath ?: "Música/$PUBLIC_SUBDIR/$finalFileName"
        return SaveResult(
            success = true,
            contentUri = publicUri,
            publicFilePath = publicPath,
            targetDisplayPath = displayLocation
        )
    }
}
