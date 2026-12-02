package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.AppState
import com.example.extractColorFromUri
import java.io.File
import java.io.FileOutputStream

object WallpaperManager {

    private const val PREFS_NAME = "dsp_wallpaper_prefs"
    private const val KEY_HAS_WALLPAPER = "has_wallpaper"
    private const val KEY_SCALE_MODE = "scale_mode"
    private const val KEY_THEME_COLOR = "theme_color_argb"
    private const val WALLPAPER_FILE_NAME = "saved_wallpaper.png"

    /**
     * Copies the picked wallpaper image into the app's permanent private storage,
     * extracts dynamic theme color, updates AppState, and saves preferences to SharedPreferences.
     */
    fun saveWallpaper(context: Context, sourceUri: Uri, onCompleted: (() -> Unit)? = null) {
        try {
            val destinationFile = File(context.filesDir, WALLPAPER_FILE_NAME)
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destinationFile).use { output ->
                    input.copyTo(output)
                }
            }

            val savedUri = Uri.fromFile(destinationFile)
            AppState.bgUri = savedUri

            extractColorFromUri(context, savedUri) { extractedColor ->
                AppState.setDynamicThemeColor(extractedColor)
                persistPreferences(context, hasWallpaper = true, scaleMode = AppState.bgScaleMode, themeColor = extractedColor)
                onCompleted?.invoke()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Loads the saved wallpaper and scale mode preferences on app startup.
     */
    fun loadSavedWallpaper(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val hasWallpaper = prefs.getBoolean(KEY_HAS_WALLPAPER, false)
            val wallpaperFile = File(context.filesDir, WALLPAPER_FILE_NAME)

            if (hasWallpaper && wallpaperFile.exists() && wallpaperFile.length() > 0) {
                AppState.bgUri = Uri.fromFile(wallpaperFile)
                AppState.bgScaleMode = prefs.getInt(KEY_SCALE_MODE, 0)
                val colorInt = prefs.getInt(KEY_THEME_COLOR, 0)
                if (colorInt != 0) {
                    AppState.setDynamicThemeColor(Color(colorInt))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Updates and persists scaling mode (Fit, Extend, Stretch).
     */
    fun setScaleMode(context: Context, mode: Int) {
        AppState.bgScaleMode = mode
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putInt(KEY_SCALE_MODE, mode).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Removes the saved wallpaper file and resets background state.
     */
    fun removeWallpaper(context: Context) {
        try {
            val wallpaperFile = File(context.filesDir, WALLPAPER_FILE_NAME)
            if (wallpaperFile.exists()) {
                wallpaperFile.delete()
            }
            AppState.bgUri = null
            AppState.setDynamicThemeColor(com.example.ui.theme.NeonCyan)

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean(KEY_HAS_WALLPAPER, false)
                .putInt(KEY_SCALE_MODE, 0)
                .remove(KEY_THEME_COLOR)
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun persistPreferences(context: Context, hasWallpaper: Boolean, scaleMode: Int, themeColor: Color) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean(KEY_HAS_WALLPAPER, hasWallpaper)
                .putInt(KEY_SCALE_MODE, scaleMode)
                .putInt(KEY_THEME_COLOR, themeColor.toArgb())
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
