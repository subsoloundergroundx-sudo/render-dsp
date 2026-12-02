package com.example.project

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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppState
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsManagerDialog(
    projectViewModel: ProjectViewModel,
    onDismiss: () -> Unit
) {
    val projects by projectViewModel.projects.collectAsStateWithLifecycle()
    val activeProjectId by projectViewModel.activeProjectId.collectAsStateWithLifecycle()
    val currentProjectName by projectViewModel.currentProjectName.collectAsStateWithLifecycle()
    val isSaving by projectViewModel.isSaving.collectAsStateWithLifecycle()
    val statusMessage by projectViewModel.statusMessage.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var newProjectNameInput by remember { mutableStateOf(if (currentProjectName == "New Session" || currentProjectName == "New Clean Session") "" else currentProjectName) }
    var projectToDelete by remember { mutableStateOf<ProjectEntity?>(null) }
    var showSaveSection by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedAutosaveInterval by remember { mutableIntStateOf(AutosaveManager.autosaveIntervalMinutes) }

    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val filteredProjects = remember(projects, searchQuery) {
        if (searchQuery.isBlank()) projects
        else projects.filter { it.name.contains(searchQuery, ignoreCase = true) || (it.audioFileName?.contains(searchQuery, ignoreCase = true) == true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C0E14)),
            border = BorderStroke(1.dp, Color(0xFF1E2433))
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
                            color = NeonCyan.copy(alpha = 0.15f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.FolderSpecial,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "PROJECT MANAGER",
                                color = White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Salvar, Carregar & Restaurar Sessões de Masterização",
                                color = LightGray,
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar", tint = LightGray)
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Status Message Snackbar-like banner
                AnimatedVisibility(visible = statusMessage != null) {
                    Surface(
                        color = Color(0xFF16222F),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = statusMessage ?: "",
                                color = NeonCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(
                                onClick = { projectViewModel.clearStatus() },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = LightGray, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                // Action Bar: New Clean Project & Save Current Project
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            projectViewModel.createNewCleanProject()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B202E)),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF2C354A)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Novo Projeto Limpo", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            showSaveSection = !showSaveSection
                            if (showSaveSection && newProjectNameInput.isBlank()) {
                                newProjectNameInput = currentProjectName ?: "Master Project ${filteredProjects.size + 1}"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (showSaveSection) NeonCyan else Color(0xFF00796B)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, tint = if (showSaveSection) Color.Black else White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (showSaveSection) "Ocultar Salvar" else "Salvar Sessão",
                            color = if (showSaveSection) Color.Black else White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Expandable Save Section
                AnimatedVisibility(visible = showSaveSection) {
                    Surface(
                        color = Color(0xFF10141E),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF263248)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "SALVAR PROJETO ATUAL",
                                color = NeonCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newProjectNameInput,
                                    onValueChange = { newProjectNameInput = it },
                                    placeholder = { Text("Nome do Projeto (Ex: Album Master Final)", color = Gray, fontSize = 12.sp) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NeonCyan,
                                        unfocusedBorderColor = Color(0xFF2E384D),
                                        focusedTextColor = White,
                                        unfocusedTextColor = White
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (activeProjectId != null) {
                                        Button(
                                            onClick = {
                                                if (newProjectNameInput.isNotBlank()) {
                                                    projectViewModel.saveCurrentProject(newProjectNameInput, asNew = false) {
                                                        showSaveSection = false
                                                    }
                                                }
                                            },
                                            enabled = newProjectNameInput.isNotBlank() && !isSaving,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text("Atualizar", color = White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            if (newProjectNameInput.isNotBlank()) {
                                                projectViewModel.saveCurrentProject(newProjectNameInput, asNew = true) {
                                                    showSaveSection = false
                                                }
                                            }
                                        },
                                        enabled = newProjectNameInput.isNotBlank() && !isSaving,
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        if (isSaving) {
                                            CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Text(if (activeProjectId != null) "Salvar Novo" else "Salvar", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Autosave & Crash Recovery Configuration Card
                Surface(
                    color = Color(0xFF10141E),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF222B3D)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Sync, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "AUTOSAVE AUTOMÁTICO",
                                    color = NeonCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            }
                            if (AutosaveManager.lastAutosaveTimestamp > 0) {
                                Text(
                                    "Salvo às ${timeFormat.format(Date(AutosaveManager.lastAutosaveTimestamp))}",
                                    color = LightGray,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val intervals = listOf(
                                0 to "Off",
                                5 to "5m",
                                10 to "10m",
                                15 to "15m",
                                20 to "20m"
                            )
                            for ((mins, label) in intervals) {
                                val isSelected = selectedAutosaveInterval == mins
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) NeonCyan else Color(0xFF1B202E))
                                        .border(1.dp, if (isSelected) NeonCyan else Color(0xFF2C354A), RoundedCornerShape(6.dp))
                                        .clickable {
                                            selectedAutosaveInterval = mins
                                            AutosaveManager.setAutosaveInterval(context, mins)
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color.Black else White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar projeto por nome ou áudio...", color = Gray, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = LightGray, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = null, tint = LightGray, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color(0xFF1E2433),
                        focusedTextColor = White,
                        unfocusedTextColor = White,
                        focusedContainerColor = Color(0xFF090B10),
                        unfocusedContainerColor = Color(0xFF090B10)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                // Projects List Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PROJETOS SALVOS (${filteredProjects.size})",
                        color = LightGray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }

                Spacer(Modifier.height(6.dp))

                // Projects List
                if (filteredProjects.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = DarkGray,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (searchQuery.isEmpty()) "Nenhum projeto salvo ainda." else "Nenhum projeto encontrado.",
                                color = LightGray,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Clique em 'Salvar Sessão' acima para salvar o estado atual.",
                                color = Gray,
                                fontSize = 11.sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredProjects, key = { it.id }) { proj ->
                            val isActive = proj.id == activeProjectId
                            val dateStr = dateFormat.format(Date(proj.dateTime))
                            val timeStr = timeFormat.format(Date(proj.dateTime))

                            val moduleCount = try {
                                org.json.JSONArray(proj.pluginChainJson).length()
                            } catch (e: Exception) { 0 }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isActive) Color(0xFF131A26) else Color(0xFF0D1017),
                                border = BorderStroke(1.dp, if (isActive) NeonCyan.copy(alpha = 0.6f) else Color(0xFF1E2433)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // Project Info
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = proj.name,
                                                color = if (isActive) NeonCyan else White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (isActive) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = NeonCyan.copy(alpha = 0.2f)
                                                ) {
                                                    Text(
                                                        text = "ATIVO",
                                                        color = NeonCyan,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Black,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(4.dp))

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            // Date
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Gray, modifier = Modifier.size(11.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text(text = dateStr, color = LightGray, fontSize = 11.sp)
                                            }

                                            // Time
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Schedule, contentDescription = null, tint = Gray, modifier = Modifier.size(11.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text(text = timeStr, color = LightGray, fontSize = 11.sp)
                                            }

                                            // Module Count
                                            Surface(
                                                shape = RoundedCornerShape(3.dp),
                                                color = Color(0xFF1B2232)
                                            ) {
                                                Text(
                                                    text = "$moduleCount Plugins",
                                                    color = Color(0xFF81D4FA),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp)
                                                )
                                            }
                                        }

                                        if (!proj.audioFileName.isNullOrBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(12.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = proj.audioFileName ?: "",
                                                    color = NeonCyan.copy(alpha = 0.85f),
                                                    fontSize = 11.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    // Action buttons: Load & Delete
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                projectViewModel.loadProject(proj) {
                                                    onDismiss()
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isActive) Color(0xFF1C3146) else NeonCyan
                                            ),
                                            shape = RoundedCornerShape(6.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                tint = if (isActive) NeonCyan else Color.Black,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isActive) "Recarregar" else "Load",
                                                color = if (isActive) NeonCyan else Color.Black,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        IconButton(
                                            onClick = { projectToDelete = proj },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = "Delete",
                                                tint = Color(0xFFFF5252),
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

    // Safety Confirmation Dialog for Deletion
    projectToDelete?.let { proj ->
        AlertDialog(
            onDismissRequest = { projectToDelete = null },
            title = { Text("Excluir Projeto?", color = White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Deseja remover permanentemente o projeto '${proj.name}'? Esta ação não pode ser desfeita.",
                    color = LightGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        projectViewModel.deleteProject(proj)
                        projectToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))
                ) {
                    Text("Excluir", color = White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToDelete = null }) {
                    Text("Cancelar", color = LightGray)
                }
            },
            containerColor = Color(0xFF141822),
            shape = RoundedCornerShape(12.dp)
        )
    }
}
