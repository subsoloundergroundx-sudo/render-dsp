package com.example.preset

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.AppState
import com.example.DspModuleState
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetManagerDialog(
    repository: PresetRepository,
    modules: List<DspModuleState>,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var selectedTab by remember { mutableStateOf(0) } // 0: Factory, 1: User Presets
    var showSaveDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var presetToDelete by remember { mutableStateOf<MasteringPreset?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }

    val userPresets by repository.userPresetsFlow.collectAsState(initial = emptyList())
    val factoryPresets = remember { repository.getFactoryPresets() }

    val categories = remember(selectedTab, factoryPresets, userPresets) {
        val list = if (selectedTab == 0) {
            factoryPresets.map { it.category }.distinct()
        } else {
            userPresets.map { it.category }.distinct()
        }
        listOf("All") + list
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        containerColor = DarkGray,
        title = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = null,
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Mastering Profiles & Presets",
                            color = White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = LightGray)
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Current Active Profile Banner
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (PresetManager.isCurrentStateModified) Color(0xFFFFB300) else AppState.invertedAccentColor)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    "ACTIVE PROFILE",
                                    color = LightGray,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        PresetManager.activePresetName,
                                        color = White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (PresetManager.isCurrentStateModified) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "• Modified",
                                            color = Color(0xFFFFB300),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        // Save current configuration button
                        FilledTonalButton(
                            onClick = { showSaveDialog = true },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = AppState.invertedAccentColor.copy(alpha = 0.2f),
                                contentColor = AppState.invertedAccentColor
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Current", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxSize()) {
                // Tab Selection (Factory vs User Presets)
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Black.copy(alpha = 0.4f),
                    contentColor = AppState.invertedAccentColor,
                    divider = {}
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            selectedCategoryFilter = null
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Factory Profiles (${factoryPresets.size})", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            selectedCategoryFilter = null
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("User Presets (${userPresets.size})", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Category Filter Chips
                if (categories.size > 2) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        items(categories) { cat ->
                            val isSelected = (selectedCategoryFilter == null && cat == "All") || selectedCategoryFilter == cat
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedCategoryFilter = if (cat == "All") null else cat
                                },
                                label = { Text(cat, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppState.invertedAccentColor.copy(alpha = 0.25f),
                                    selectedLabelColor = AppState.invertedAccentColor,
                                    containerColor = Color.Black.copy(alpha = 0.3f),
                                    labelColor = LightGray
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Presets List
                val displayedPresets = remember(selectedTab, selectedCategoryFilter, factoryPresets, userPresets) {
                    val baseList = if (selectedTab == 0) factoryPresets else userPresets
                    if (selectedCategoryFilter != null) {
                        baseList.filter { it.category == selectedCategoryFilter }
                    } else {
                        baseList
                    }
                }

                if (displayedPresets.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.3f))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                if (selectedTab == 0) Icons.Default.Layers else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = LightGray.copy(alpha = 0.5f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                if (selectedTab == 0) "No factory profiles in this category" else "No saved user presets yet",
                                color = LightGray,
                                fontSize = 14.sp
                            )
                            if (selectedTab == 1) {
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = { showSaveDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = DarkGray)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save Current DSP State", color = DarkGray, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayedPresets, key = { it.id }) { preset ->
                            val isActive = PresetManager.activePresetId == preset.id && !PresetManager.isCurrentStateModified

                            PresetCard(
                                preset = preset,
                                isActive = isActive,
                                onApply = {
                                    PresetManager.applyPreset(preset)
                                    // Update visual module bypass states
                                    modules.forEach { module ->
                                        module.bypassed = when (module.id) {
                                            0 -> preset.eq.bypass
                                            1 -> preset.comp.bypass
                                            2 -> preset.clipper.bypass
                                            4 -> preset.inflator.bypass
                                            5 -> preset.transientShaper.bypass
                                            6 -> preset.imager.bypass
                                            7 -> preset.fftx.bypass
                                            else -> module.bypassed
                                        }
                                    }
                                    Toast.makeText(context, "Loaded: ${preset.name}", Toast.LENGTH_SHORT).show()
                                },
                                onCopyJson = {
                                    clipboardManager.setText(AnnotatedString(preset.toJsonString()))
                                    Toast.makeText(context, "Preset JSON copied to clipboard", Toast.LENGTH_SHORT).show()
                                },
                                onDelete = if (!preset.isFactory) {
                                    { presetToDelete = preset }
                                } else null
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showImportDialog = true },
                    border = BorderStroke(1.dp, LightGray.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = LightGray, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import JSON", color = LightGray, fontSize = 12.sp)
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
                ) {
                    Text("Done", color = DarkGray, fontWeight = FontWeight.Bold)
                }
            }
        }
    )

    // Save Preset Dialog
    if (showSaveDialog) {
        var newPresetName by remember { mutableStateOf("") }
        var newPresetCategory by remember { mutableStateOf("User") }
        var newPresetDesc by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = DarkGray,
            title = {
                Text("Save Current DSP Profile", color = White, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Capture all active DSP parameters (EQ, Compressor, Clipper, Inflator, Exciter, Imager, FFTX) into a reusable preset.",
                        color = LightGray,
                        fontSize = 12.sp
                    )

                    OutlinedTextField(
                        value = newPresetName,
                        onValueChange = { newPresetName = it },
                        label = { Text("Preset Name") },
                        placeholder = { Text("e.g., Punchy Hip-Hop Master") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppState.invertedAccentColor,
                            focusedLabelColor = AppState.invertedAccentColor,
                            unfocusedTextColor = White,
                            focusedTextColor = White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newPresetCategory,
                        onValueChange = { newPresetCategory = it },
                        label = { Text("Category / Genre") },
                        placeholder = { Text("e.g., Hip-Hop, Acoustic, EDM") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppState.invertedAccentColor,
                            focusedLabelColor = AppState.invertedAccentColor,
                            unfocusedTextColor = White,
                            focusedTextColor = White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newPresetDesc,
                        onValueChange = { newPresetDesc = it },
                        label = { Text("Notes / Description (Optional)") },
                        maxLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppState.invertedAccentColor,
                            focusedLabelColor = AppState.invertedAccentColor,
                            unfocusedTextColor = White,
                            focusedTextColor = White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = newPresetName.trim().ifEmpty { "My Preset ${System.currentTimeMillis() % 1000}" }
                        val category = newPresetCategory.trim().ifEmpty { "User" }
                        val preset = PresetManager.captureCurrentState(
                            name = name,
                            category = category,
                            description = newPresetDesc.trim()
                        )
                        coroutineScope.launch {
                            val id = repository.savePreset(preset)
                            PresetManager.activePresetName = name
                            PresetManager.activePresetId = id
                            PresetManager.isCurrentStateModified = false
                            showSaveDialog = false
                            selectedTab = 1 // Switch to user presets tab
                            Toast.makeText(context, "Saved profile: $name", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
                ) {
                    Text("Save Preset", color = DarkGray, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel", color = LightGray)
                }
            }
        )
    }

    // Delete Confirmation Dialog
    presetToDelete?.let { preset ->
        AlertDialog(
            onDismissRequest = { presetToDelete = null },
            containerColor = DarkGray,
            title = { Text("Delete Preset?", color = White, fontWeight = FontWeight.Bold) },
            text = {
                Text("Are you sure you want to delete \"${preset.name}\"? This action cannot be undone.", color = LightGray)
            },
            confirmButton = {
                Button(
                    onClick = {
                        coroutineScope.launch {
                            repository.deletePreset(preset.id)
                            if (PresetManager.activePresetId == preset.id) {
                                PresetManager.activePresetId = null
                                PresetManager.isCurrentStateModified = true
                            }
                            presetToDelete = null
                            Toast.makeText(context, "Deleted: ${preset.name}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed)
                ) {
                    Text("Delete", color = White)
                }
            },
            dismissButton = {
                TextButton(onClick = { presetToDelete = null }) {
                    Text("Cancel", color = LightGray)
                }
            }
        )
    }

    // Import JSON Dialog
    if (showImportDialog) {
        var importJsonText by remember { mutableStateOf("") }
        var importError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = DarkGray,
            title = { Text("Import Preset from JSON", color = White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paste a mastering preset JSON string below:", color = LightGray, fontSize = 12.sp)
                    OutlinedTextField(
                        value = importJsonText,
                        onValueChange = {
                            importJsonText = it
                            importError = null
                        },
                        placeholder = { Text("{\"name\": \"Custom Master\", ...}") },
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppState.invertedAccentColor,
                            focusedTextColor = White,
                            unfocusedTextColor = White
                        )
                    )
                    if (importError != null) {
                        Text(importError!!, color = NeonRed, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        try {
                            val parsed = MasteringPreset.fromJsonString(importJsonText.trim())
                            coroutineScope.launch {
                                val newId = repository.savePreset(parsed.copy(id = 0, isFactory = false))
                                showImportDialog = false
                                selectedTab = 1
                                Toast.makeText(context, "Imported preset: ${parsed.name}", Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) {
                            importError = "Invalid JSON format: ${e.message}"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
                ) {
                    Text("Import & Save", color = DarkGray, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel", color = LightGray)
                }
            }
        )
    }
}

@Composable
fun PresetCard(
    preset: MasteringPreset,
    isActive: Boolean,
    onApply: () -> Unit,
    onCopyJson: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val borderColor = if (isActive) AppState.invertedAccentColor else MediumGray.copy(alpha = 0.5f)
    val cardBg = if (isActive) AppState.invertedAccentColor.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.35f)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cardBg,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onApply() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(AppState.invertedAccentColor)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        preset.name,
                        color = if (isActive) AppState.invertedAccentColor else White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Category badge
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (preset.isFactory) AppState.invertedAccentColor.copy(alpha = 0.2f) else MediumGray.copy(alpha = 0.4f),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        preset.category,
                        color = if (preset.isFactory) AppState.invertedAccentColor else LightGray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (preset.description.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    preset.description,
                    color = LightGray,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

            // Active DSP module summary chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeModules = mutableListOf<String>()
                if (!preset.eq.bypass) activeModules.add("EQ")
                if (!preset.comp.bypass) activeModules.add("Comp")
                if (!preset.clipper.bypass) activeModules.add("Clip")
                if (!preset.inflator.bypass) activeModules.add("Inflate")
                if (!preset.transientShaper.bypass) activeModules.add("Shaper")
                if (!preset.imager.bypass) activeModules.add("Stereo")
                if (!preset.fftx.bypass) activeModules.add("FFTX")

                Text("Active:", color = LightGray.copy(alpha = 0.7f), fontSize = 10.sp)
                activeModules.take(5).forEach { mod ->
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = Color.Black.copy(alpha = 0.4f)
                    ) {
                        Text(
                            mod,
                            color = AppState.invertedAccentColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                if (activeModules.size > 5) {
                    Text("+${activeModules.size - 5}", color = LightGray, fontSize = 9.sp)
                }

                Spacer(Modifier.weight(1f))

                // Actions
                IconButton(
                    onClick = onCopyJson,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = "Copy JSON",
                        tint = LightGray,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = NeonRed.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActive) AppState.invertedAccentColor else AppState.invertedAccentColor.copy(alpha = 0.8f)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        if (isActive) "Active" else "Load",
                        color = DarkGray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
