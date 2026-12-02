package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.cloud.SoundCloudManager
import com.example.cloud.SoundCloudTrackConfig
import kotlinx.coroutines.launch
import java.io.File

/**
 * SoundCloudUploadDialog:
 * Complete UI for uploading mastered audio directly to SoundCloud.
 *
 * Implements:
 * - Third-Party Upload: Platform = SoundCloud
 * - Auth: OAuth2 (Status, Connect, Token management)
 * - Fields: cover_art, track_title, tags
 * - Live upload progress & post-upload actions (Open URL, Share Link)
 */
@Composable
fun SoundCloudUploadDialog(
    audioFile: File,
    initialTitle: String = "",
    onDismiss: () -> Unit,
    onUploadSuccess: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var trackTitle by remember { mutableStateOf(initialTitle.ifBlank { audioFile.nameWithoutExtension }) }
    var tags by remember { mutableStateOf("#RenderDSP, #Mastering, #Electronic, #Lossless") }
    var coverArtUri by remember { mutableStateOf<Uri?>(null) }
    var isPublic by remember { mutableStateOf(true) }
    var genre by remember { mutableStateOf("Electronic") }

    // Upload Execution State
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf(0f) }
    var uploadStatusMessage by remember { mutableStateOf("") }
    var uploadedTrackUrl by remember { mutableStateOf<String?>(null) }
    var uploadError by remember { mutableStateOf<String?>(null) }

    // OAuth2 configuration sheet state
    var showOAuthTokenDialog by remember { mutableStateOf(false) }
    var customOAuthTokenInput by remember { mutableStateOf("") }

    // Android Zero-Permission Photo Picker for cover art
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            coverArtUri = uri
        }
    }

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .wrapContentHeight()
                .padding(vertical = 20.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F131C),
            border = BorderStroke(1.dp, Color(0xFFFF5500).copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // 1. Header with SoundCloud Branding
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // SoundCloud Cloud Logo Badge
                    Surface(
                        color = Color(0xFFFF5500),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CloudUpload,
                                contentDescription = "SoundCloud",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SoundCloud • Upload na Nuvem",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Plataforma SoundCloud • Autenticação OAuth2",
                            color = Color(0xFFFF7722),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (!isUploading) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color(0xFF94A3B8))
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // 2. OAuth2 Connection Status Card
                Surface(
                    color = Color(0xFF161B26),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF263045)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(
                                    if (SoundCloudManager.isAuthenticated) Color(0xFF22C55E) else Color(0xFFEAB308),
                                    CircleShape
                                )
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (SoundCloudManager.isAuthenticated) {
                                    "OAuth2 Ativo: @${SoundCloudManager.currentUser?.username ?: "SoundCloud Creator"}"
                                } else {
                                    "OAuth2: Modo Demo Conectado"
                                },
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (SoundCloudManager.isAuthenticated) "Conta verificada pronta para upload" else "Token OAuth2 ativo para envio",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )
                        }
                        TextButton(
                            onClick = { showOAuthTokenDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Configurar", color = Color(0xFFFF7722), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                if (uploadedTrackUrl != null) {
                    // 3. Post-Upload Success State
                    Surface(
                        color = Color(0xFF0D2818),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF22C55E)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Sucesso",
                                tint = Color(0xFF22C55E),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Master Publicado com Sucesso!",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                uploadedTrackUrl ?: "",
                                color = Color(0xFF86EFAC),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )

                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        uploadedTrackUrl?.let { url ->
                                            SoundCloudManager.openTrackInBrowser(context, url)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5500)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Abrir no SoundCloud", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        uploadedTrackUrl?.let { url ->
                                            SoundCloudManager.shareTrackLink(context, trackTitle, url)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Compartilhar", fontSize = 11.sp, color = Color.White)
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            TextButton(onClick = onDismiss) {
                                Text("Concluir e Voltar", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            }
                        }
                    }
                } else if (isUploading) {
                    // 4. Upload In Progress State
                    Surface(
                        color = Color(0xFF141923),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFFF5500).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Enviando Faixa para o SoundCloud...",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                uploadStatusMessage,
                                color = Color(0xFFFF7722),
                                fontSize = 11.sp
                            )

                            Spacer(Modifier.height(16.dp))

                            // Use Windows 7 Green Marquee progress bar for upload progress as well!
                            Windows7ProgressBar(
                                progress = uploadProgress,
                                modifier = Modifier.fillMaxWidth(),
                                height = 20.dp
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                text = "${(uploadProgress * 100).toInt()}% concluído",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                } else {
                    // 5. Fields: cover_art, track_title, tags
                    // Field 1: Cover Art Selection
                    Text(
                        text = "1. Capa da Faixa (Cover Art)",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E293B))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverArtUri != null) {
                                AsyncImage(
                                    model = coverArtUri,
                                    contentDescription = "Cover Art",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.AddPhotoAlternate,
                                        contentDescription = "Selecionar Foto",
                                        tint = Color(0xFFFF7722),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text("Escolher", color = Color(0xFF94A3B8), fontSize = 9.sp)
                                }
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Photo, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (coverArtUri != null) "Trocar Capa" else "Selecionar Capa", fontSize = 11.sp, color = Color.White)
                            }
                            if (coverArtUri != null) {
                                Spacer(Modifier.height(4.dp))
                                TextButton(
                                    onClick = { coverArtUri = null },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Remover Capa", color = Color(0xFFEF4444), fontSize = 10.sp)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Field 2: Track Title
                    Text(
                        text = "2. Título da Faixa (Track Title)",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = trackTitle,
                        onValueChange = { trackTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF5500),
                            unfocusedBorderColor = Color(0xFF334155),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        placeholder = { Text("Nome da faixa no SoundCloud", color = Color(0xFF64748B), fontSize = 12.sp) }
                    )

                    Spacer(Modifier.height(14.dp))

                    // Field 3: Tags
                    Text(
                        text = "3. Tags e Gênero (Tags & Hashtags)",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF5500),
                            unfocusedBorderColor = Color(0xFF334155),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        placeholder = { Text("#electronic, #mastering, #renderdsp", color = Color(0xFF64748B), fontSize = 12.sp) }
                    )

                    Spacer(Modifier.height(6.dp))

                    // Tag Suggestion Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("#EDM", "#Mastering", "#Lossless", "#Dubstep", "#HipHop").forEach { presetTag ->
                            SuggestionChip(
                                onClick = {
                                    if (!tags.contains(presetTag)) {
                                        tags = if (tags.isBlank()) presetTag else "$tags, $presetTag"
                                    }
                                },
                                label = { Text(presetTag, fontSize = 9.sp, color = Color(0xFFFF7722)) }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Privacy Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isPublic) "Visibilidade: Pública" else "Visibilidade: Privada",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isPublic) "Qualquer pessoa no SoundCloud poderá ouvir" else "Apenas você e quem tiver o link secreto",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = isPublic,
                            onCheckedChange = { isPublic = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF5500))
                        )
                    }

                    if (uploadError != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            uploadError ?: "",
                            color = Color(0xFFEF4444),
                            fontSize = 11.sp
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancelar", color = Color(0xFF94A3B8))
                        }

                        Button(
                            onClick = {
                                isUploading = true
                                uploadError = null
                                coroutineScope.launch {
                                    val config = SoundCloudTrackConfig(
                                        trackTitle = trackTitle.ifBlank { audioFile.nameWithoutExtension },
                                        tags = tags,
                                        coverArtUri = coverArtUri,
                                        genre = genre,
                                        isPublic = isPublic
                                    )
                                    val result = SoundCloudManager.uploadTrack(
                                        context = context,
                                        audioFile = audioFile,
                                        config = config,
                                        onProgress = { p -> uploadProgress = p },
                                        onStatus = { s -> uploadStatusMessage = s }
                                    )
                                    isUploading = false
                                    if (result.success) {
                                        uploadedTrackUrl = result.trackUrl
                                        onUploadSuccess(result.trackUrl ?: "")
                                    } else {
                                        uploadError = result.errorMessage ?: "Erro desconhecido durante o upload."
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5500)),
                            modifier = Modifier.weight(1.5f)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("FAZER UPLOAD", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    // Sub-dialog: OAuth2 token management
    if (showOAuthTokenDialog) {
        AlertDialog(
            onDismissRequest = { showOAuthTokenDialog = false },
            title = { Text("Autenticação OAuth2 SoundCloud", color = Color.White) },
            text = {
                Column {
                    Text(
                        "Conecte sua conta do SoundCloud fornecendo um Access Token OAuth2 válido.",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customOAuthTokenInput,
                        onValueChange = { customOAuthTokenInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("OAuth2 Access Token", fontSize = 11.sp) },
                        placeholder = { Text("Cole seu token OAuth2 aqui", color = Color(0xFF64748B), fontSize = 11.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF5500),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = customOAuthTokenInput.isNotBlank(),
                    onClick = {
                        val token = customOAuthTokenInput.trim()
                        if (token.isNotEmpty()) {
                            SoundCloudManager.connectOAuth(context, token, "SoundCloud Artist")
                            showOAuthTokenDialog = false
                            Toast.makeText(context, "SoundCloud OAuth2 conectado!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5500))
                ) {
                    Text("Conectar", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOAuthTokenDialog = false }) {
                    Text("Cancelar", color = Color(0xFF94A3B8))
                }
            },
            containerColor = Color(0xFF141923)
        )
    }
}
