package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AppState
import com.example.music.AudioTrackItem
import com.example.music.MusicFolderManager

private val DialogBackground = Color(0xFF121418)
private val CardBackground = Color(0xFF1A1D24)
private val BorderDark = Color(0xFF282C37)
private val TextMuted = Color(0xFF8E95A5)

@Composable
fun MusicFolderDialog(
    onDismiss: () -> Unit,
    onPickFolderClick: () -> Unit,
    onRescanClick: () -> Unit,
    onTrackSelected: (AudioTrackItem) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val savedTracks = MusicFolderManager.savedTracks
    val folderName = MusicFolderManager.currentFolderName
    val isScanning = MusicFolderManager.isScanning

    val filteredTracks = remember(searchQuery, savedTracks.size) {
        if (searchQuery.isBlank()) {
            savedTracks
        } else {
            savedTracks.filter { it.name.contains(searchQuery, ignoreCase = true) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DialogBackground,
            border = BorderStroke(1.dp, BorderDark),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = AppState.invertedAccentColor.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, AppState.invertedAccentColor),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.FolderSpecial,
                                    contentDescription = null,
                                    tint = AppState.invertedAccentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                "Biblioteca de Músicas",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (folderName != null) "📁 $folderName (${savedTracks.size} faixas salvas)" else "Nenhuma pasta configurada",
                                color = TextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Action Bar: Change folder & Rescan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPickFolderClick,
                        colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.CreateNewFolder,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (folderName == null) "Escanear Pasta" else "Trocar Pasta",
                            color = Color.Black,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (folderName != null) {
                        OutlinedButton(
                            onClick = onRescanClick,
                            enabled = !isScanning,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BorderDark),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Default.Sync,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Atualizar", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                // Scanning Progress Indicator
                AnimatedVisibility(visible = isScanning) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LinearProgressIndicator(
                            color = AppState.invertedAccentColor,
                            trackColor = Color(0xFF20232B),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Escaneando pasta e salvando faixas...",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }

                // Search Filter Box
                if (savedTracks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Filtrar por nome...", color = TextMuted, fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Limpar", tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = AppState.invertedAccentColor,
                            unfocusedBorderColor = BorderDark,
                            focusedContainerColor = CardBackground,
                            unfocusedContainerColor = CardBackground
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Track List / Empty State
                if (savedTracks.isEmpty() && !isScanning) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                Icons.Default.MusicOff,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "Nenhuma música salva na biblioteca",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Toque no botão acima para escolher uma pasta no seu dispositivo. A lista permanecerá salva mesmo após fechar o aplicativo!",
                                color = TextMuted,
                                fontSize = 11.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                lineHeight = 16.sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredTracks, key = { it.uriString }) { track ->
                            val isCurrentlyActive = AppState.lastImportedTrackName == track.name

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrentlyActive) AppState.invertedAccentColor.copy(alpha = 0.12f) else CardBackground,
                                border = BorderStroke(
                                    1.dp,
                                    if (isCurrentlyActive) AppState.invertedAccentColor else BorderDark
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onTrackSelected(track) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentlyActive) Icons.Default.PlayCircleFilled else Icons.Default.AudioFile,
                                        contentDescription = null,
                                        tint = if (isCurrentlyActive) AppState.invertedAccentColor else Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.name,
                                            color = if (isCurrentlyActive) AppState.invertedAccentColor else Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isCurrentlyActive) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Format Tag
                                            Surface(
                                                shape = RoundedCornerShape(3.dp),
                                                color = Color(0xFF262B35),
                                                modifier = Modifier.padding(vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = track.extension,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AppState.invertedAccentColor,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }

                                            Text(
                                                text = track.formattedSize,
                                                fontSize = 10.sp,
                                                color = TextMuted
                                            )

                                            if (isCurrentlyActive) {
                                                Text(
                                                    text = "• CARREGADO NO DSP",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AppState.invertedAccentColor
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    IconButton(
                                        onClick = { onTrackSelected(track) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = "Tocar / Carregar",
                                            tint = if (isCurrentlyActive) AppState.invertedAccentColor else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
