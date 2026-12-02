package com.example.telegram

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.DspNative
import com.example.R
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TelegramLightBlue
import com.example.ui.theme.TelegramVoiceGreen
import com.example.ui.theme.iOS26ElectricViolet
import com.example.ui.theme.iOS26LaserPink
import com.example.ui.theme.iOS26NeonCyan
import com.example.ui.theme.iOS26SunsetAmber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Telegram Client Player Pro Engine & State Manager
 */
object TelegramPlayerManager {
    private const val TAG = "TelegramPlayerManager"

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var progressTrackerJob: Job? = null
    private var synthAudioJob: Job? = null

    @Volatile private var mediaPlayer: MediaPlayer? = null
    @Volatile private var synthAudioTrack: AudioTrack? = null
    private val synthTrackLock = Any()
    @Volatile private var stopSynthRequested = false

    // Playback State
    var isPlaying by mutableStateOf(false)
    var currentTrack by mutableStateOf<TelegramTrack?>(null)
    var currentPositionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(180000L)
    var playbackProgress by mutableFloatStateOf(0f)
    var playbackSpeed by mutableFloatStateOf(1.0f)
    var isLooping by mutableStateOf(false)
    var isShuffled by mutableStateOf(false)
    var isReversed by mutableStateOf(false)

    // DSP & Spatial Enhancements
    var isDspLinked by mutableStateOf(true)
    var spatialAudio3D by mutableStateOf(true)
    var bassBoost by mutableStateOf(true)
    var transientPunch by mutableStateOf(true)
    var vocalClarity by mutableStateOf(false)

    // Navigation & UI State
    var selectedCategory by mutableStateOf(TelegramCategory.ALL)
    var searchQuery by mutableStateOf("")
    var isDynamicIslandExpanded by mutableStateOf(false)
    var isProSheetExpanded by mutableStateOf(false)
    var cloudSyncStatus by mutableStateOf("Connected to MTProto Cloud • 38ms")
    var isCloudSyncing by mutableStateOf(false)

    // Preloaded Demo Tracks
    val trackList = mutableStateListOf<TelegramTrack>()
    val channels = mutableStateListOf<TelegramChannel>()
    val favoritesSet = mutableStateListOf<String>()

    init {
        initializeDemoData()
    }

    private fun initializeDemoData() {
        // Initialize Channels
        channels.clear()
        channels.addAll(
            listOf(
                TelegramChannel(
                    id = "chan_saved",
                    name = "Saved Messages",
                    description = "Personal Telegram cloud storage & audio drafts",
                    memberCountStr = "Personal Cloud",
                    avatarEmoji = "☁️",
                    accentColor = TelegramBlue,
                    category = TelegramCategory.SAVED_MESSAGES
                ),
                TelegramChannel(
                    id = "chan_phonk",
                    name = "Cyber Wave & Phonk 2026",
                    description = "Heavy 808 transients, cyber drift, spatial atmosphere",
                    memberCountStr = "1.4M subscribers",
                    avatarEmoji = "🚀",
                    accentColor = iOS26LaserPink,
                    category = TelegramCategory.MUSIC_CHANNELS
                ),
                TelegramChannel(
                    id = "chan_lofi",
                    name = "Midnight Lo-Fi & Coffee",
                    description = "Chillhop, warm vinyl saturation, binaural rain",
                    memberCountStr = "890K subscribers",
                    avatarEmoji = "☕",
                    accentColor = iOS26SunsetAmber,
                    category = TelegramCategory.MUSIC_CHANNELS
                ),
                TelegramChannel(
                    id = "chan_audiophile",
                    name = "Audiophile Studio Masters",
                    description = "Uncompressed 24-bit 96kHz FLAC & DSD Master Stems",
                    memberCountStr = "420K subscribers",
                    avatarEmoji = "🎧",
                    accentColor = iOS26NeonCyan,
                    category = TelegramCategory.AUDIOPHILE
                ),
                TelegramChannel(
                    id = "chan_voice",
                    name = "Studio Voice Archive",
                    description = "Vocal takes, podcast notes, speech mastering tests",
                    memberCountStr = "Private Vault",
                    avatarEmoji = "🎙️",
                    accentColor = TelegramVoiceGreen,
                    category = TelegramCategory.VOICE_NOTES
                )
            )
        )

        // Helper to generate realistic waveform peaks for speech or music
        fun generateWaveform(count: Int, isVoice: Boolean): List<Float> {
            val list = mutableListOf<Float>()
            var prev = 0.3f
            for (i in 0 until count) {
                val base = if (isVoice) {
                    if (i % 6 == 0) 0.15f else 0.45f + 0.4f * sin(i * 0.35f)
                } else {
                    0.5f + 0.35f * sin(i * 0.25f)
                }
                val jitter = (Random.nextFloat() - 0.5f) * 0.25f
                val nextVal = (base + jitter).coerceIn(0.12f, 0.98f)
                prev = prev * 0.4f + nextVal * 0.6f
                list.add(prev)
            }
            return list
        }

        // Initialize Tracks
        trackList.clear()
        trackList.addAll(
            listOf(
                TelegramTrack(
                    id = "t1",
                    title = "Liquid Cyan (iOS 26 Theme)",
                    artist = "Telegram Studio Pro",
                    channelName = "Cyber Wave & Phonk 2026",
                    durationMs = 214000L,
                    fileSizeStr = "9.8 MB",
                    bitrateStr = "320 kbps MP3",
                    isVoiceNote = false,
                    waveformPeaks = generateWaveform(48, false),
                    isDownloaded = true,
                    coverResId = R.drawable.img_telegram_player_art,
                    channelAvatarEmoji = "🚀",
                    channelColor = iOS26NeonCyan,
                    dateStr = "12:45 PM"
                ),
                TelegramTrack(
                    id = "t2",
                    title = "Spatial Drift Transient",
                    artist = "SubZero Master",
                    channelName = "Audiophile Studio Masters",
                    durationMs = 265000L,
                    fileSizeStr = "42.1 MB",
                    bitrateStr = "24-bit 96kHz FLAC",
                    isVoiceNote = false,
                    waveformPeaks = generateWaveform(48, false),
                    isDownloaded = true,
                    coverResId = R.drawable.img_telegram_player_art,
                    channelAvatarEmoji = "🎧",
                    channelColor = iOS26ElectricViolet,
                    dateStr = "10:18 AM"
                ),
                TelegramTrack(
                    id = "t3",
                    title = "Mastering Feedback & Transient Note",
                    artist = "Alex Producer",
                    channelName = "Saved Messages",
                    durationMs = 45000L,
                    fileSizeStr = "860 KB",
                    bitrateStr = "Opus 160 kbps",
                    isVoiceNote = true,
                    voiceSpeaker = "Alex (Audio Engineer)",
                    waveformPeaks = generateWaveform(48, true),
                    isDownloaded = true,
                    channelAvatarEmoji = "🎙️",
                    channelColor = TelegramVoiceGreen,
                    dateStr = "09:04 AM"
                ),
                TelegramTrack(
                    id = "t4",
                    title = "Analog Sunset Horizon",
                    artist = "Kavinsky Echo",
                    channelName = "Midnight Lo-Fi & Coffee",
                    durationMs = 198000L,
                    fileSizeStr = "8.2 MB",
                    bitrateStr = "320 kbps MP3",
                    isVoiceNote = false,
                    waveformPeaks = generateWaveform(48, false),
                    isDownloaded = true,
                    coverResId = R.drawable.img_telegram_player_art,
                    channelAvatarEmoji = "☕",
                    channelColor = iOS26SunsetAmber,
                    dateStr = "Yesterday"
                ),
                TelegramTrack(
                    id = "t5",
                    title = "Neural Bassline Stem (Bypass Test)",
                    artist = "Demucs Neural Model",
                    channelName = "Saved Messages",
                    durationMs = 175000L,
                    fileSizeStr = "38.5 MB",
                    bitrateStr = "Lossless FLAC",
                    isVoiceNote = false,
                    waveformPeaks = generateWaveform(48, false),
                    isDownloaded = true,
                    coverResId = R.drawable.img_telegram_player_art,
                    channelAvatarEmoji = "☁️",
                    channelColor = TelegramBlue,
                    dateStr = "Yesterday"
                ),
                TelegramTrack(
                    id = "t6",
                    title = "Podcast Voice Memo #42",
                    artist = "Studio Host",
                    channelName = "Studio Voice Archive",
                    durationMs = 78000L,
                    fileSizeStr = "1.4 MB",
                    bitrateStr = "Opus 128 kbps",
                    isVoiceNote = true,
                    voiceSpeaker = "Elena R.",
                    waveformPeaks = generateWaveform(48, true),
                    isDownloaded = false,
                    channelAvatarEmoji = "🎙️",
                    channelColor = TelegramVoiceGreen,
                    dateStr = "Sep 23"
                ),
                TelegramTrack(
                    id = "t7",
                    title = "Hyperdrive Tokyo Neon",
                    artist = "Synthwave Matrix",
                    channelName = "Cyber Wave & Phonk 2026",
                    durationMs = 242000L,
                    fileSizeStr = "11.2 MB",
                    bitrateStr = "320 kbps MP3",
                    isVoiceNote = false,
                    waveformPeaks = generateWaveform(48, false),
                    isDownloaded = true,
                    coverResId = R.drawable.img_telegram_player_art,
                    channelAvatarEmoji = "🚀",
                    channelColor = iOS26LaserPink,
                    dateStr = "Sep 22"
                )
            )
        )

        currentTrack = trackList.firstOrNull()
        durationMs = currentTrack?.durationMs ?: 180000L
    }

    /**
     * Start playing a specific track
     */
    fun playTrack(track: TelegramTrack, context: Context? = null) {
        if (currentTrack?.id == track.id && isPlaying) {
            pause()
            return
        }

        currentTrack = track
        durationMs = track.durationMs
        currentPositionMs = 0L
        playbackProgress = 0f

        startPlaybackInternal(context)
    }

    fun togglePlayPause(context: Context? = null) {
        if (isPlaying) {
            pause()
        } else {
            if (currentTrack == null && trackList.isNotEmpty()) {
                currentTrack = trackList.first()
                durationMs = currentTrack?.durationMs ?: 180000L
            }
            startPlaybackInternal(context)
        }
    }

    private fun startPlaybackInternal(context: Context? = null) {
        isPlaying = true

        // Route to DspNative if linked
        if (isDspLinked && DspNative.isNativeLoaded) {
            try {
                DspNative.setPlaying(true)
            } catch (e: Throwable) {
                Log.w(TAG, "DspNative setPlaying error: ${e.message}")
            }
        }

        // Start progressive audio generation or media player
        startAudioEngine(context)
        startProgressTracker()
    }

    fun pause() {
        isPlaying = false
        stopAudioEngine()
        progressTrackerJob?.cancel()

        if (isDspLinked && DspNative.isNativeLoaded) {
            try {
                DspNative.setPlaying(false)
            } catch (e: Throwable) {
                Log.w(TAG, "DspNative pause error: ${e.message}")
            }
        }
    }

    fun seekTo(progress: Float) {
        val targetProgress = progress.coerceIn(0f, 1f)
        playbackProgress = targetProgress
        currentPositionMs = (durationMs * targetProgress).toLong()

        if (mediaPlayer?.isPlaying == true) {
            try {
                mediaPlayer?.seekTo(currentPositionMs.toInt())
            } catch (ignored: Throwable) {}
        }

        if (isDspLinked && DspNative.isNativeLoaded) {
            try {
                DspNative.setPlaybackPosition(targetProgress)
            } catch (ignored: Throwable) {}
        }
    }

    fun seekToMs(positionMs: Long) {
        val target = positionMs.coerceIn(0L, durationMs)
        currentPositionMs = target
        playbackProgress = if (durationMs > 0) target.toFloat() / durationMs.toFloat() else 0f

        if (mediaPlayer?.isPlaying == true) {
            try {
                mediaPlayer?.seekTo(target.toInt())
            } catch (ignored: Throwable) {}
        }
    }

    fun playNext(context: Context? = null) {
        val current = currentTrack ?: return
        val list = getFilteredTracks()
        if (list.isEmpty()) return

        val currentIndex = list.indexOfFirst { it.id == current.id }
        val nextIndex = if (isShuffled) {
            Random.nextInt(list.size)
        } else {
            (currentIndex + 1) % list.size
        }
        playTrack(list[nextIndex], context)
    }

    fun playPrevious(context: Context? = null) {
        val current = currentTrack ?: return
        val list = getFilteredTracks()
        if (list.isEmpty()) return

        // If played more than 3 seconds, restart current track
        if (currentPositionMs > 3000L) {
            seekTo(0f)
            return
        }

        val currentIndex = list.indexOfFirst { it.id == current.id }
        val prevIndex = if (currentIndex <= 0) list.size - 1 else currentIndex - 1
        playTrack(list[prevIndex], context)
    }

    fun toggleSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f)
        val currentIndex = speeds.indexOfFirst { it == playbackSpeed }
        playbackSpeed = if (currentIndex == -1 || currentIndex == speeds.size - 1) {
            speeds.first()
        } else {
            speeds[currentIndex + 1]
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && mediaPlayer != null && isPlaying) {
            try {
                mediaPlayer?.playbackParams = mediaPlayer!!.playbackParams.setSpeed(playbackSpeed)
            } catch (ignored: Throwable) {}
        }
    }

    fun toggleLoop() {
        isLooping = !isLooping
        mediaPlayer?.isLooping = isLooping
    }

    fun toggleShuffle() {
        isShuffled = !isShuffled
    }

    fun toggleReverse() {
        isReversed = !isReversed
    }

    fun toggleFavorite(trackId: String) {
        if (favoritesSet.contains(trackId)) {
            favoritesSet.remove(trackId)
        } else {
            favoritesSet.add(trackId)
        }
        val idx = trackList.indexOfFirst { it.id == trackId }
        if (idx != -1) {
            val item = trackList[idx]
            trackList[idx] = item.copy(isFavorite = favoritesSet.contains(trackId))
        }
    }

    fun toggleDspLink() {
        isDspLinked = !isDspLinked
        if (isDspLinked && isPlaying && DspNative.isNativeLoaded) {
            try {
                DspNative.setPlaying(true)
            } catch (ignored: Throwable) {}
        }
    }

    fun syncFromTelegramCloud() {
        scope.launch {
            isCloudSyncing = true
            cloudSyncStatus = "Connecting to Telegram MTProto Gateway..."
            delay(400)
            cloudSyncStatus = "Syncing Telegram Audio Cache & Voice Notes..."
            delay(700)
            cloudSyncStatus = "Downloaded 4 new lossless stems (84.2 MB)"
            delay(500)
            isCloudSyncing = false
            cloudSyncStatus = "Connected to MTProto Cloud • 24ms"
        }
    }

    fun getFilteredTracks(): List<TelegramTrack> {
        val query = searchQuery.trim().lowercase()
        return trackList.filter { track ->
            val matchesCategory = when (selectedCategory) {
                TelegramCategory.ALL -> true
                TelegramCategory.SAVED_MESSAGES -> track.channelName.contains("Saved", ignoreCase = true)
                TelegramCategory.MUSIC_CHANNELS -> !track.isVoiceNote && !track.channelName.contains("Saved", ignoreCase = true)
                TelegramCategory.VOICE_NOTES -> track.isVoiceNote
                TelegramCategory.AUDIOPHILE -> track.bitrateStr.contains("FLAC", ignoreCase = true) || track.bitrateStr.contains("24-bit", ignoreCase = true)
                TelegramCategory.FAVORITES -> favoritesSet.contains(track.id) || track.isFavorite
            }

            val matchesSearch = query.isEmpty() ||
                    track.title.lowercase().contains(query) ||
                    track.artist.lowercase().contains(query) ||
                    track.channelName.lowercase().contains(query)

            matchesCategory && matchesSearch
        }
    }

    private fun startProgressTracker() {
        progressTrackerJob?.cancel()
        progressTrackerJob = scope.launch {
            while (isActive && isPlaying) {
                delay(50) // 20 FPS updates
                val step = (50L * playbackSpeed).toLong()
                currentPositionMs += step

                if (currentPositionMs >= durationMs) {
                    if (isLooping) {
                        currentPositionMs = 0L
                        playbackProgress = 0f
                    } else {
                        currentPositionMs = durationMs
                        playbackProgress = 1f
                        playNext()
                        break
                    }
                } else {
                    playbackProgress = if (durationMs > 0) currentPositionMs.toFloat() / durationMs.toFloat() else 0f
                }
            }
        }
    }

    /**
     * High-fidelity audio synthesizer & player for instant response even without local storage audio
     */
    private fun startAudioEngine(context: Context?) {
        stopAudioEngine()

        val track = currentTrack
        if (track?.localUri != null && context != null) {
            try {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    setOnErrorListener { mp, what, extra ->
                        Log.w(TAG, "MediaPlayer error ($what, $extra), resetting cleanly")
                        try {
                            mp.reset()
                            mp.release()
                        } catch (ignored: Throwable) {}
                        if (mediaPlayer === mp) {
                            mediaPlayer = null
                        }
                        true
                    }
                    setOnCompletionListener { mp ->
                        if (!this@TelegramPlayerManager.isLooping) {
                            this@TelegramPlayerManager.isPlaying = false
                            progressTrackerJob?.cancel()
                            try {
                                mp.seekTo(0)
                            } catch (ignored: Throwable) {}
                        }
                    }
                    setDataSource(context, track.localUri)
                    isLooping = this@TelegramPlayerManager.isLooping
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        playbackParams = playbackParams.setSpeed(playbackSpeed)
                    }
                    prepare()
                    seekTo(currentPositionMs.toInt())
                    start()
                }
                return
            } catch (e: Exception) {
                Log.w(TAG, "Failed to play via MediaPlayer, falling back to real-time synth: ${e.message}")
                try {
                    mediaPlayer?.reset()
                    mediaPlayer?.release()
                } catch (ignored: Throwable) {}
                mediaPlayer = null
            }
        }

        // Real-time warm synth audio engine (generates soothing harmonic electronic audio stream)
        stopSynthRequested = false
        synthAudioJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 44100
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val minShorts = if (minBufBytes > 0) minBufBytes / 2 else 2048
            val bufferSize = ((minShorts / 2) * 2).coerceAtLeast(2048)

            var localTrack: AudioTrack? = null
            try {
                localTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize * 4)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                if (localTrack.state != AudioTrack.STATE_INITIALIZED) {
                    Log.w(TAG, "AudioTrack not initialized, skipping synth playback")
                    return@launch
                }

                synchronized(synthTrackLock) {
                    if (stopSynthRequested || !isActive || !isPlaying) {
                        return@launch
                    }
                    synthAudioTrack = localTrack
                    localTrack.play()
                }

                val audioBuffer = ShortArray(bufferSize)
                var phaseL = 0.0
                var phaseR = 0.0
                var lfoPhase = 0.0
                val chordNotes = if (track?.isVoiceNote == true) {
                    doubleArrayOf(220.0, 330.0) // Warm voice tone
                } else {
                    doubleArrayOf(130.81, 164.81, 196.0, 246.94) // C-major7 lush electronic chords
                }

                while (isActive && isPlaying && !stopSynthRequested) {
                    val currentTrack = synthAudioTrack ?: break
                    if (currentTrack.playState != AudioTrack.PLAYSTATE_PLAYING) break

                    val bassMult = if (bassBoost) 1.6f else 1.0f
                    val spatialPan = if (spatialAudio3D) 0.35 * sin(lfoPhase * 0.5) else 0.0

                    for (i in 0 until bufferSize step 2) {
                        lfoPhase += 2.0 * PI * 0.4 / sampleRate
                        val lfo = 0.5 + 0.5 * sin(lfoPhase)
                        
                        // Select current chord note
                        val noteIndex = ((lfoPhase * 0.8).toInt()) % chordNotes.size
                        val freq = chordNotes[noteIndex]

                        phaseL += 2.0 * PI * freq / sampleRate
                        phaseR += 2.0 * PI * (freq * 1.003) / sampleRate // Subtle stereo detune

                        var sampleL = sin(phaseL) * 0.35 + sin(phaseL * 0.5) * 0.4 * bassMult
                        var sampleR = sin(phaseR) * 0.35 + sin(phaseR * 0.5) * 0.4 * bassMult

                        // Transient punch excitation
                        if (transientPunch && (i % 22050 < 1000)) {
                            sampleL *= 1.4
                            sampleR *= 1.4
                        }

                        // Spatial 3D pan modulation
                        val panL = (1.0 - spatialPan).coerceIn(0.2, 1.0)
                        val panR = (1.0 + spatialPan).coerceIn(0.2, 1.0)

                        val finalL = (sampleL * panL * 18000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                        val finalR = (sampleR * panR * 18000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()

                        audioBuffer[i] = finalL
                        audioBuffer[i + 1] = finalR
                    }

                    val written = currentTrack.write(audioBuffer, 0, bufferSize, AudioTrack.WRITE_BLOCKING)
                    if (written < 0) {
                        Log.d(TAG, "Synth audio stream write error ($written), exiting loop")
                        break
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Synth audio stream stopped: ${e.message}")
            } finally {
                releaseSynthTrack(localTrack)
            }
        }
    }

    private fun releaseSynthTrack(track: AudioTrack?) {
        synchronized(synthTrackLock) {
            if (track != null && synthAudioTrack === track) {
                synthAudioTrack = null
            }
            try {
                track?.let { trk ->
                    if (trk.state == AudioTrack.STATE_INITIALIZED) {
                        if (trk.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            trk.pause()
                        }
                        trk.flush()
                        if (trk.playState != AudioTrack.PLAYSTATE_STOPPED) {
                            trk.stop()
                        }
                    }
                }
            } catch (_: Throwable) {}
            try {
                track?.release()
            } catch (_: Throwable) {}
        }
    }

    private fun stopAudioEngine() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            try {
                if (mp.isPlaying) {
                    mp.stop()
                }
                mp.reset()
            } catch (_: Throwable) {}
            try {
                mp.release()
            } catch (_: Throwable) {}
        }

        stopSynthRequested = true
        val trackToStop: AudioTrack?
        synchronized(synthTrackLock) {
            trackToStop = synthAudioTrack
            synthAudioTrack = null
            try {
                if (trackToStop != null && trackToStop.state == AudioTrack.STATE_INITIALIZED &&
                    trackToStop.playState == AudioTrack.PLAYSTATE_PLAYING
                ) {
                    // Pause + flush unblocks any pending WRITE_BLOCKING write cleanly without racing release()
                    trackToStop.pause()
                    trackToStop.flush()
                }
            } catch (_: Throwable) {}
        }
        synthAudioJob?.cancel()
        synthAudioJob = null
    }

    fun addCustomTrack(uri: Uri, title: String, artist: String) {
        val newTrack = TelegramTrack(
            id = "custom_${System.currentTimeMillis()}",
            title = title,
            artist = artist,
            channelName = "Saved Messages",
            durationMs = 210000L,
            fileSizeStr = "Imported",
            bitrateStr = "Local Audio",
            localUri = uri,
            channelAvatarEmoji = "📁",
            channelColor = TelegramBlue,
            coverResId = R.drawable.img_telegram_player_art
        )
        trackList.add(0, newTrack)
        playTrack(newTrack)
    }
}
