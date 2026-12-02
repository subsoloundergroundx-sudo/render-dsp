package com.example.telegram.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.telegram.TelegramCategory
import com.example.telegram.TelegramPlayerManager
import com.example.telegram.TelegramTrack
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TelegramChatBubble
import com.example.ui.theme.TelegramLightBlue
import com.example.ui.theme.TelegramVoiceGreen
import com.example.ui.theme.iOS26BorderSubtle
import com.example.ui.theme.iOS26ElectricViolet
import com.example.ui.theme.iOS26GlassHighlight
import com.example.ui.theme.iOS26GlassSurface
import com.example.ui.theme.iOS26GlassSurfaceLight
import com.example.ui.theme.iOS26LaserPink
import com.example.ui.theme.iOS26NeonCyan
import com.example.ui.theme.iOS26SpatialBlack
import com.example.ui.theme.iOS26SunsetAmber

/**
 * Format milliseconds into M:SS or MM:SS
 */
fun formatTimeMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

/**
 * Telegram Client Player Pro - Full Screen UI (iOS 26 Liquid Glass Architecture)
 */
@Composable
fun TelegramPlayerView(
    onNavigateBack: () -> Unit,
    onOpenDspSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    // Audio file picker launcher
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = uri.lastPathSegment ?: "Imported Telegram Track"
            TelegramPlayerManager.addCustomTrack(uri, fileName, "Local Storage / Telegram")
        }
    }

    var isSearchExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(iOS26SpatialBlack)
    ) {
        // Spatial liquid glass ambient backdrop gradients
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            TelegramBlue.copy(alpha = 0.15f),
                            iOS26ElectricViolet.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        radius = 1200f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // iOS 26 Liquid Glass Header
            Ios26TelegramHeader(
                cloudStatus = TelegramPlayerManager.cloudSyncStatus,
                isSyncing = TelegramPlayerManager.isCloudSyncing,
                onSyncClick = { TelegramPlayerManager.syncFromTelegramCloud() },
                onImportClick = { audioPickerLauncher.launch("audio/*") },
                onSearchToggle = { isSearchExpanded = !isSearchExpanded },
                onDspClick = onOpenDspSettings
            )

            // Search Bar (Expandable)
            AnimatedVisibility(visible = isSearchExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    OutlinedTextField(
                        value = TelegramPlayerManager.searchQuery,
                        onValueChange = { TelegramPlayerManager.searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search tracks, voice memos, channels...", color = Color.White.copy(alpha = 0.5f)) },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = "Search", tint = iOS26NeonCyan)
                        },
                        trailingIcon = {
                            if (TelegramPlayerManager.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { TelegramPlayerManager.searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear", tint = Color.White)
                                }
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = iOS26GlassSurface,
                            unfocusedContainerColor = iOS26GlassSurface.copy(alpha = 0.6f),
                            focusedBorderColor = iOS26NeonCyan,
                            unfocusedBorderColor = iOS26BorderSubtle,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )
                }
            }

            // Categories & Channels Tab Row
            Ios26CategoryFilterBar(
                selectedCategory = TelegramPlayerManager.selectedCategory,
                onSelectCategory = { TelegramPlayerManager.selectedCategory = it }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Main Track List
            val tracks = TelegramPlayerManager.getFilteredTracks()
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tracks.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No Telegram audio found", color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Ios26AnimatedCloudSyncButton(
                                    isSyncing = TelegramPlayerManager.isCloudSyncing,
                                    onClick = { TelegramPlayerManager.syncFromTelegramCloud() }
                                )
                            }
                        }
                    }
                }

                items(tracks, key = { it.id }) { track ->
                    val isCurrent = TelegramPlayerManager.currentTrack?.id == track.id
                    val isPlaying = isCurrent && TelegramPlayerManager.isPlaying

                    if (track.isVoiceNote) {
                        TelegramVoiceMessageBubble(
                            track = track,
                            isPlaying = isPlaying,
                            progress = if (isCurrent) TelegramPlayerManager.playbackProgress else 0f,
                            onPlayToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                TelegramPlayerManager.playTrack(track, context)
                            },
                            onSeek = { prog ->
                                if (isCurrent) TelegramPlayerManager.seekTo(prog)
                            },
                            onSpeedToggle = { TelegramPlayerManager.toggleSpeed() },
                            speed = TelegramPlayerManager.playbackSpeed,
                            onOpenProPlayer = {
                                TelegramPlayerManager.currentTrack = track
                                TelegramPlayerManager.isProSheetExpanded = true
                            }
                        )
                    } else {
                        TelegramMusicGlassCard(
                            track = track,
                            isPlaying = isPlaying,
                            isCurrent = isCurrent,
                            progress = if (isCurrent) TelegramPlayerManager.playbackProgress else 0f,
                            onPlayToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                TelegramPlayerManager.playTrack(track, context)
                            },
                            onSeek = { prog ->
                                if (isCurrent) TelegramPlayerManager.seekTo(prog)
                            },
                            onFavoriteToggle = {
                                TelegramPlayerManager.toggleFavorite(track.id)
                            },
                            onCardClick = {
                                TelegramPlayerManager.currentTrack = track
                                TelegramPlayerManager.isProSheetExpanded = true
                            }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(90.dp)) // Padding for bottom player island
                }
            }
        }

        // Floating Dynamic Island / Now Playing Bar at bottom
        val currentTrack = TelegramPlayerManager.currentTrack
        if (currentTrack != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp, start = 16.dp, end = 16.dp)
            ) {
                Ios26FloatingDynamicIsland(
                    track = currentTrack,
                    isPlaying = TelegramPlayerManager.isPlaying,
                    progress = TelegramPlayerManager.playbackProgress,
                    positionMs = TelegramPlayerManager.currentPositionMs,
                    durationMs = TelegramPlayerManager.durationMs,
                    onPlayPause = { TelegramPlayerManager.togglePlayPause(context) },
                    onExpandSheet = { TelegramPlayerManager.isProSheetExpanded = true },
                    onNext = { TelegramPlayerManager.playNext(context) }
                )
            }
        }

        // Full Screen Hero Pro Sheet
        AnimatedVisibility(
            visible = TelegramPlayerManager.isProSheetExpanded && currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            if (currentTrack != null) {
                Ios26ProPlayerSheet(
                    track = currentTrack,
                    isPlaying = TelegramPlayerManager.isPlaying,
                    progress = TelegramPlayerManager.playbackProgress,
                    positionMs = TelegramPlayerManager.currentPositionMs,
                    durationMs = TelegramPlayerManager.durationMs,
                    speed = TelegramPlayerManager.playbackSpeed,
                    isLooping = TelegramPlayerManager.isLooping,
                    isShuffled = TelegramPlayerManager.isShuffled,
                    isDspLinked = TelegramPlayerManager.isDspLinked,
                    spatialAudio = TelegramPlayerManager.spatialAudio3D,
                    bassBoost = TelegramPlayerManager.bassBoost,
                    transientPunch = TelegramPlayerManager.transientPunch,
                    onPlayPause = { TelegramPlayerManager.togglePlayPause(context) },
                    onSeek = { TelegramPlayerManager.seekTo(it) },
                    onNext = { TelegramPlayerManager.playNext(context) },
                    onPrevious = { TelegramPlayerManager.playPrevious(context) },
                    onToggleSpeed = { TelegramPlayerManager.toggleSpeed() },
                    onToggleLoop = { TelegramPlayerManager.toggleLoop() },
                    onToggleShuffle = { TelegramPlayerManager.toggleShuffle() },
                    onToggleDspLink = { TelegramPlayerManager.toggleDspLink() },
                    onToggleSpatial = { TelegramPlayerManager.spatialAudio3D = !TelegramPlayerManager.spatialAudio3D },
                    onToggleBass = { TelegramPlayerManager.bassBoost = !TelegramPlayerManager.bassBoost },
                    onToggleTransient = { TelegramPlayerManager.transientPunch = !TelegramPlayerManager.transientPunch },
                    onDismiss = { TelegramPlayerManager.isProSheetExpanded = false },
                    onOpenDspSettings = onOpenDspSettings
                )
            }
        }
    }
}

/**
 * Top Header with Telegram Cloud Status & Pro Quick Controls
 */
@Composable
fun Ios26TelegramHeader(
    cloudStatus: String,
    isSyncing: Boolean,
    onSyncClick: () -> Unit,
    onImportClick: () -> Unit,
    onSearchToggle: () -> Unit,
    onDspClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(iOS26GlassSurface, iOS26GlassSurfaceLight.copy(alpha = 0.3f))
                )
            )
            .border(1.dp, iOS26BorderSubtle, RoundedCornerShape(24.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(TelegramBlue, TelegramLightBlue))),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✈️", fontSize = 16.sp)
                }

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Telegram Player Pro",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(iOS26NeonCyan.copy(alpha = 0.2f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text("iOS 26", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = iOS26NeonCyan)
                        }
                    }
                    Text(
                        cloudStatus,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onSearchToggle, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.Search, contentDescription = "Search", tint = Color.White.copy(alpha = 0.8f))
                }

                IconButton(onClick = onImportClick, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = "Import Audio", tint = iOS26NeonCyan)
                }

                Ios26AnimatedCloudSyncButton(isSyncing = isSyncing, onClick = onSyncClick)
            }
        }
    }
}

/**
 * Filter Pill Tabs for Telegram Channels & Audio Types
 */
@Composable
fun Ios26CategoryFilterBar(
    selectedCategory: TelegramCategory,
    onSelectCategory: (TelegramCategory) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(TelegramCategory.values()) { category ->
            val isSelected = category == selectedCategory
            val haptic = LocalHapticFeedback.current

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (isSelected) {
                            Brush.linearGradient(listOf(TelegramBlue, iOS26ElectricViolet))
                        } else {
                            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.04f)))
                        }
                    )
                    .border(
                        1.dp,
                        if (isSelected) iOS26NeonCyan.copy(alpha = 0.8f) else iOS26BorderSubtle,
                        RoundedCornerShape(18.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectCategory(category)
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(category.iconEmoji, fontSize = 13.sp)
                    Text(
                        category.title,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Telegram Chat Voice Note Bubble (Opus Speech Waveform Scrubber)
 */
@Composable
fun TelegramVoiceMessageBubble(
    track: TelegramTrack,
    isPlaying: Boolean,
    progress: Float,
    onPlayToggle: () -> Unit,
    onSeek: (Float) -> Unit,
    onSpeedToggle: () -> Unit,
    speed: Float,
    onOpenProPlayer: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable { onOpenProPlayer() },
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = TelegramChatBubble),
        border = BorderStroke(1.dp, iOS26BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Speaker Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(TelegramVoiceGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = "Voice", tint = Color.Black, modifier = Modifier.size(14.dp))
                    }
                    Text(
                        track.voiceSpeaker.ifEmpty { track.title },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text("• ${track.dateStr}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                }

                Ios26AnimatedSpeedButton(speed = speed, onClick = onSpeedToggle)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Player Row: Play Button + Waveform + Duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Ios26AnimatedPlayPauseButton(
                    isPlaying = isPlaying,
                    onClick = onPlayToggle,
                    size = 46.dp,
                    primaryColor = TelegramVoiceGreen,
                    secondaryColor = TelegramLightBlue
                )

                Column(modifier = Modifier.weight(1f)) {
                    Ios26TelegramWaveform(
                        peaks = track.waveformPeaks,
                        progress = progress,
                        isPlaying = isPlaying,
                        onSeek = onSeek,
                        activeColor = TelegramVoiceGreen,
                        playedProgressColor = TelegramVoiceGreen
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val currentMs = (track.durationMs * progress).toLong()
                        Text(formatTimeMs(currentMs), fontSize = 10.sp, color = TelegramVoiceGreen)
                        Text(formatTimeMs(track.durationMs), fontSize = 10.sp, color = Color.White.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

/**
 * Telegram Music Glass Card (Full Track item with Waveform and Metadata)
 */
@Composable
fun TelegramMusicGlassCard(
    track: TelegramTrack,
    isPlaying: Boolean,
    isCurrent: Boolean,
    progress: Float,
    onPlayToggle: () -> Unit,
    onSeek: (Float) -> Unit,
    onFavoriteToggle: () -> Unit,
    onCardClick: () -> Unit
) {
    val cardBorderColor = if (isCurrent) iOS26NeonCyan.copy(alpha = 0.6f) else iOS26BorderSubtle
    val cardBg = if (isCurrent) iOS26GlassSurface.copy(alpha = 0.85f) else iOS26GlassSurface.copy(alpha = 0.45f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable { onCardClick() },
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, cardBorderColor)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Album Cover Thumbnail / Emoji
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(track.channelColor, iOS26ElectricViolet)))
                            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (track.coverResId != null) {
                            Image(
                                painter = painterResource(id = track.coverResId),
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(track.channelAvatarEmoji, fontSize = 20.sp)
                        }
                    }

                    Column {
                        Text(
                            track.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                track.artist,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.7f),
                                maxLines = 1
                            )
                            Text("•", fontSize = 11.sp, color = Color.White.copy(alpha = 0.4f))
                            Text(
                                track.channelName,
                                fontSize = 11.sp,
                                color = TelegramLightBlue,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Ios26AnimatedHeartButton(isFavorite = track.isFavorite, onClick = onFavoriteToggle)
                    Ios26AnimatedPlayPauseButton(
                        isPlaying = isPlaying,
                        onClick = onPlayToggle,
                        size = 44.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Waveform scrubber preview
            Ios26TelegramWaveform(
                peaks = track.waveformPeaks,
                progress = progress,
                isPlaying = isPlaying,
                onSeek = onSeek,
                modifier = Modifier.height(36.dp)
            )

            // Tags row (Duration, Bitrate, Size)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(track.bitrateStr, fontSize = 10.sp, color = iOS26NeonCyan, fontWeight = FontWeight.Bold)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(track.fileSizeStr, fontSize = 10.sp, color = Color.White.copy(alpha = 0.6f))
                    }
                }

                Text(
                    formatTimeMs(track.durationMs),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.5f),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Floating Dynamic Island / Now-Playing Pill
 */
@Composable
fun Ios26FloatingDynamicIsland(
    track: TelegramTrack,
    isPlaying: Boolean,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    onPlayPause: () -> Unit,
    onExpandSheet: () -> Unit,
    onNext: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(28.dp, shape = RoundedCornerShape(32.dp), ambientColor = iOS26NeonCyan.copy(alpha = 0.35f), spotColor = iOS26NeonCyan)
            .clip(RoundedCornerShape(32.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF0F1522),
                        Color(0xFF161E30)
                    )
                )
            )
            .border(
                1.5.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.7f),
                        iOS26NeonCyan.copy(alpha = 0.5f),
                        iOS26ElectricViolet.copy(alpha = 0.3f),
                        Color.White.copy(alpha = 0.1f)
                    )
                ),
                RoundedCornerShape(32.dp)
            )
            .clickable { onExpandSheet() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Mini Disc / Cover
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(TelegramBlue, iOS26ElectricViolet)))
                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (track.coverResId != null) {
                        Image(
                            painter = painterResource(id = track.coverResId),
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(track.channelAvatarEmoji, fontSize = 16.sp)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        track.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${formatTimeMs(positionMs)} / ${formatTimeMs(durationMs)}",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                        if (TelegramPlayerManager.isDspLinked) {
                            Text("• DSP ON", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = iOS26NeonCyan)
                        }
                    }
                }

                // Mini Animated Equalizer bars
                Ios26AnimatedEqualizerBars(
                    isPlaying = isPlaying,
                    barCount = 4,
                    color = iOS26NeonCyan,
                    height = 16.dp
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Ios26AnimatedPlayPauseButton(
                    isPlaying = isPlaying,
                    onClick = onPlayPause,
                    size = 40.dp
                )

                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White)
                }
            }
        }
    }
}

/**
 * iOS 26 Pro Player Full-Screen Sheet
 */
@Composable
fun Ios26ProPlayerSheet(
    track: TelegramTrack,
    isPlaying: Boolean,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    speed: Float,
    isLooping: Boolean,
    isShuffled: Boolean,
    isDspLinked: Boolean,
    spatialAudio: Boolean,
    bassBoost: Boolean,
    transientPunch: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleSpeed: () -> Unit,
    onToggleLoop: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleDspLink: () -> Unit,
    onToggleSpatial: () -> Unit,
    onToggleBass: () -> Unit,
    onToggleTransient: () -> Unit,
    onDismiss: () -> Unit,
    onOpenDspSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = iOS26SpatialBlack
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Ambient liquid glow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                track.channelColor.copy(alpha = 0.25f),
                                iOS26ElectricViolet.copy(alpha = 0.15f),
                                Color(0xFF07090E)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Grabber & Dismiss Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = Color.White)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("PLAYING FROM", fontSize = 10.sp, color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold)
                        Text(track.channelName, fontSize = 13.sp, color = TelegramLightBlue, fontWeight = FontWeight.SemiBold)
                    }

                    IconButton(onClick = onOpenDspSettings) {
                        Icon(Icons.Filled.Tune, contentDescription = "DSP Settings", tint = iOS26NeonCyan)
                    }
                }

                // Hologram Spinning Disc
                Box(
                    modifier = Modifier.padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Ios26AnimatedHologramDisc(
                        isPlaying = isPlaying,
                        albumArtEmoji = track.channelAvatarEmoji,
                        size = 220.dp,
                        accentColor = track.channelColor
                    )
                }

                // Track Title & Channel Details
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        track.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        track.artist,
                        fontSize = 15.sp,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(track.bitrateStr, fontSize = 11.sp, color = iOS26NeonCyan, fontWeight = FontWeight.Bold)
                        Text("•", fontSize = 11.sp, color = Color.White.copy(alpha = 0.4f))
                        Text(track.fileSizeStr, fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                    }
                }

                // Full Telegram Waveform Scrubber
                Column(modifier = Modifier.fillMaxWidth()) {
                    Ios26TelegramWaveform(
                        peaks = track.waveformPeaks,
                        progress = progress,
                        isPlaying = isPlaying,
                        onSeek = onSeek,
                        activeColor = track.channelColor,
                        playedProgressColor = iOS26NeonCyan,
                        modifier = Modifier.height(58.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatTimeMs(positionMs), fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                        Text("-${formatTimeMs((durationMs - positionMs).coerceAtLeast(0L))}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.5f))
                    }
                }

                // Primary Playback Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            Icons.Filled.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (isShuffled) iOS26NeonCyan else Color.White.copy(alpha = 0.4f)
                        )
                    }

                    IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    Ios26AnimatedPlayPauseButton(
                        isPlaying = isPlaying,
                        onClick = onPlayPause,
                        size = 72.dp,
                        primaryColor = iOS26NeonCyan,
                        secondaryColor = iOS26ElectricViolet
                    )

                    IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    IconButton(onClick = onToggleLoop) {
                        Icon(
                            if (isLooping) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = "Repeat",
                            tint = if (isLooping) iOS26NeonCyan else Color.White.copy(alpha = 0.4f)
                        )
                    }
                }

                // iOS 26 Glass Control Center (DSP & Spatial Toggles)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(iOS26GlassSurface)
                        .border(1.dp, iOS26BorderSubtle, RoundedCornerShape(26.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Ios26AnimatedSpeedButton(speed = speed, onClick = onToggleSpeed)

                        // DSP Master Chain Link
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDspLinked) iOS26NeonCyan.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f))
                                .clickable { onToggleDspLink() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Filled.Tune,
                                contentDescription = "DSP Chain Link",
                                tint = if (isDspLinked) iOS26NeonCyan else Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "DSP Link",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDspLinked) iOS26NeonCyan else Color.White
                            )
                        }

                        // Spatial 3D
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (spatialAudio) iOS26ElectricViolet.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f))
                                .clickable { onToggleSpatial() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Sensors,
                                contentDescription = "Spatial 3D",
                                tint = if (spatialAudio) iOS26ElectricViolet else Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "3D Audio",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (spatialAudio) iOS26ElectricViolet else Color.White
                            )
                        }

                        // Neural Transient Boost
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (transientPunch) iOS26LaserPink.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f))
                                .clickable { onToggleTransient() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("⚡", fontSize = 12.sp)
                            Text(
                                "Punch",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (transientPunch) iOS26LaserPink else Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
