package com.example.telegram

import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TelegramLightBlue
import com.example.ui.theme.TelegramVoiceGreen
import com.example.ui.theme.iOS26ElectricViolet
import com.example.ui.theme.iOS26LaserPink
import com.example.ui.theme.iOS26NeonCyan

/**
 * Telegram Category filter for audio & voice note streams
 */
enum class TelegramCategory(val title: String, val iconEmoji: String) {
    ALL("All Audio", "🎧"),
    SAVED_MESSAGES("Saved Messages", "☁️"),
    MUSIC_CHANNELS("Music Channels", "📻"),
    VOICE_NOTES("Voice Notes", "🎙️"),
    AUDIOPHILE("Lossless FLAC", "✨"),
    FAVORITES("Favorites", "⭐")
}

/**
 * Representation of an individual Telegram audio file or voice message
 */
data class TelegramTrack(
    val id: String,
    val title: String,
    val artist: String,
    val channelName: String,
    val durationMs: Long,
    val fileSizeStr: String,
    val bitrateStr: String,
    val isVoiceNote: Boolean = false,
    val voiceSpeaker: String = "",
    val waveformPeaks: List<Float> = emptyList(),
    val isDownloaded: Boolean = true,
    val downloadProgress: Float = 1.0f,
    val coverResId: Int? = null,
    val channelAvatarEmoji: String = "🎵",
    val channelColor: Color = TelegramBlue,
    val localUri: Uri? = null,
    val audioPath: String? = null,
    val isFavorite: Boolean = false,
    val dateStr: String = "Today",
    val sampleRate: Int = 44100
)

/**
 * Telegram Channel or Chat source
 */
data class TelegramChannel(
    val id: String,
    val name: String,
    val description: String,
    val memberCountStr: String,
    val avatarEmoji: String,
    val accentColor: Color,
    val isVerified: Boolean = true,
    val category: TelegramCategory
)
