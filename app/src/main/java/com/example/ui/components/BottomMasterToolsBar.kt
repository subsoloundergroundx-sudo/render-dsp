package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.layout.LayoutManager
import com.example.ui.theme.LightGray
import com.example.ui.theme.MediumGray
import com.example.ui.theme.White

/**
 * Bottom Master Tools Bar positioned directly underneath the audio player.
 * Contains drawer menu, brand/DPI indicator, AI assistant, project manager,
 * profiles, music folders, audio import, export, and quick layout/DPI controls.
 */
@Composable
fun BottomMasterToolsBar(
    onOpenDrawer: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenMusicFolder: () -> Unit,
    onOpenAudioPicker: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenQuickDpi: () -> Unit,
    onOpenTheme: () -> Unit,
    onToggleLayoutEditor: () -> Unit,
    onOpenLayoutPresets: () -> Unit,
    onResetLayout: () -> Unit,
    onOpenBatchQueue: () -> Unit,
    onOpenExportFolder: () -> Unit,
    onOpenOboeSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val menuTextColor = if (isWhiteStudio) Color(0xFF0F172A) else White
    val menuSecondaryColor = if (isWhiteStudio) Color(0xFF475569) else LightGray
    val isAero = visualTheme == com.example.ui.theme.AppVisualTheme.AERO_GLASS ||
                 (AppState.bgUri != null && visualTheme != com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC && !isWhiteStudio)

    val currentDpiPercent = (LayoutManager.activePreset.uiDensityScale * 100).toInt()

    val contentBar = @Composable {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. Navigation Drawer (Side menu / audio engine settings)
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Default.Menu,
                    contentDescription = "Menu Principal",
                    tint = AppState.invertedAccentColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            // 2. Interactive Brand & DPI Chip (Tapping opens quick DPI scaler)
            Surface(
                onClick = onOpenQuickDpi,
                shape = RoundedCornerShape(6.dp),
                color = if (visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO) Color(0xFFF1F5F9) else Color(0xFF141822),
                border = BorderStroke(
                    1.dp,
                    if (visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO) Color(0xFFCBD5E1) else Color(0xFF262D3D)
                ),
                modifier = Modifier.height(28.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RENDER DSP",
                        color = if (visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO) Color(0xFF0F172A) else White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "• $currentDpiPercent% DPI",
                        color = AppState.invertedAccentColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.width(2.dp))

            // 3. AI Smart Mastering Assistant
            IconButton(
                onClick = onOpenAiAssistant,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = "AI Smart Mastering Assistant",
                    tint = AppState.invertedAccentColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            // 4. Saved Projects (Save / Load / New)
            IconButton(
                onClick = onOpenProjects,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Default.FolderSpecial,
                    contentDescription = "Gerenciar Projetos (Salvar / Carregar)",
                    tint = if (isWhiteStudio) Color(0xFFB45309) else Color(0xFFF59E0B),
                    modifier = Modifier.size(19.dp)
                )
            }

            // 5. Mastering Profiles & Presets
            IconButton(
                onClick = onOpenProfiles,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Default.Tune,
                    contentDescription = "Perfis de Masterização & Presets",
                    tint = menuTextColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }

            // 6. Music Library Folder (Pasta Salva)
            IconButton(
                onClick = onOpenMusicFolder,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Default.LibraryMusic,
                    contentDescription = "Biblioteca de Músicas (Pasta Salva)",
                    tint = if (isWhiteStudio) Color(0xFF047857) else Color(0xFF34D399),
                    modifier = Modifier.size(19.dp)
                )
            }

            // 7. Open Audio Files in Folders (Procurar Áudio)
            IconButton(
                onClick = onOpenAudioPicker,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Default.FolderOpen,
                    contentDescription = "Procurar Áudio nas Pastas",
                    tint = menuTextColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }

            // 8. Render & Export (Download WAV)
            IconButton(
                onClick = onOpenExport,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Default.Download,
                    contentDescription = "Exportar Áudio Masterizado",
                    tint = AppState.invertedAccentColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            // 9. Quick DPI Scale Button
            IconButton(
                onClick = onOpenQuickDpi,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Default.AspectRatio,
                    contentDescription = "Ajustar DPI / Tamanho do Layout",
                    tint = menuSecondaryColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            // 10. More Options Menu (⋮)
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Mais opções",
                        tint = AppState.invertedAccentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier
                        .background(if (isWhiteStudio) Color(0xFFFFFFFF) else Color(0xFF161922))
                        .border(1.dp, if (isWhiteStudio) Color(0xFFE2E8F0) else MediumGray.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                ) {
                    // Quick DPI
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AspectRatio, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("Ajustar DPI (Tamanho do Layout)", color = menuTextColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Atual: $currentDpiPercent%", color = AppState.invertedAccentColor, fontSize = 11.sp)
                                }
                            }
                        },
                        onClick = {
                            showMenu = false
                            onOpenQuickDpi()
                        }
                    )

                    HorizontalDivider(color = MediumGray.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 4.dp))

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Palette, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Tema do Layout (iOS 6 / Branco / Dark)", color = menuTextColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        },
                        onClick = {
                            showMenu = false
                            onOpenTheme()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.DashboardCustomize, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (LayoutManager.isEditorModeActive) "Fechar Layout Editor" else "Edit Layout (Customizar Layout)",
                                    color = menuTextColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        },
                        onClick = {
                            showMenu = false
                            onToggleLayoutEditor()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ViewQuilt, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Layout Presets & Dimensões...", color = menuTextColor, fontSize = 13.sp)
                            }
                        },
                        onClick = {
                            showMenu = false
                            onOpenLayoutPresets()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.RestartAlt, contentDescription = null, tint = menuSecondaryColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Reset Layout to Default", color = menuSecondaryColor, fontSize = 13.sp)
                            }
                        },
                        onClick = {
                            showMenu = false
                            onResetLayout()
                        }
                    )

                    HorizontalDivider(color = MediumGray.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp))

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.FolderSpecial, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Saved Projects (Save / Load / New)", color = menuTextColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        },
                        onClick = {
                            showMenu = false
                            onOpenProjects()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = menuSecondaryColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Mastering Profiles & Presets", color = menuTextColor, fontSize = 13.sp)
                            }
                        },
                        onClick = {
                            showMenu = false
                            onOpenProfiles()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Layers, contentDescription = null, tint = menuSecondaryColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Batch Processing Queue", color = menuTextColor, fontSize = 13.sp)
                            }
                        },
                        onClick = {
                            showMenu = false
                            onOpenBatchQueue()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = menuSecondaryColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Pasta de Exportação", color = menuTextColor, fontSize = 13.sp)
                            }
                        },
                        onClick = {
                            showMenu = false
                            onOpenExportFolder()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Settings, contentDescription = null, tint = menuSecondaryColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Audio Engine Settings", color = menuTextColor, fontSize = 13.sp)
                            }
                        },
                        onClick = {
                            showMenu = false
                            onOpenOboeSettings()
                        }
                    )
                }
            }
        }
    }

    if (isAero) {
        com.example.ui.theme.AeroGlassSurface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(0.dp),
            blurRadius = 16.dp,
            tint = Color(0x35101622),
            border = BorderStroke(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color(0x50FFFFFF), Color(0x10FFFFFF), Color(0x30000000))
                )
            )
        ) {
            contentBar()
        }
    } else {
        val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT
        Surface(
            color = when {
                isPixel -> Color(0xFF141828)
                visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> Color(0xFFFAFAFA)
                else -> Color(0xFF090B0E)
            },
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (isPixel) {
                        Modifier.drawBehind {
                            drawRect(
                                color = Color(0xFF4C587D),
                                topLeft = Offset(0f, 0f),
                                size = Size(size.width, 2.dp.toPx())
                            )
                        }
                    } else {
                        Modifier
                    }
                ),
            border = if (isPixel) null else BorderStroke(1.dp, if (visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO) Color(0xFFE2E8F0) else Color(0xFF1B202A))
        ) {
            contentBar()
        }
    }
}

/**
 * Quick DPI Scaler Dialog:
 * Allows user to rapidly shrink or enlarge the entire app layout to fit their screen.
 */
@Composable
fun QuickDpiScaleDialog(
    currentScale: Float,
    onScaleChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val percent = (currentScale * 100).toInt()
    val scaleLabel = when {
        currentScale <= 0.69f -> "Ultra Compacto (Tela Pequena)"
        currentScale <= 0.82f -> "Muito Compacto"
        currentScale <= 0.94f -> "Compacto Recomendado"
        currentScale in 0.95f..1.05f -> "Tamanho Padrão (100%)"
        else -> "Espaçoso / Grande"
    }

    val isWhiteStudio = AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val accent = AppState.invertedAccentColor
    val dialogTextPrimary = if (isWhiteStudio) Color(0xFF0F172A) else White
    val dialogTextSecondary = if (isWhiteStudio) Color(0xFF64748B) else LightGray
    val dialogCardBg = if (isWhiteStudio) Color(0xFFF1F5F9) else Color(0xFF161922)
    val dialogBg = if (isWhiteStudio) Color(0xFFFFFFFF) else Color(0xFF0D0F14)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.AspectRatio,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text("Escala de DPI do Layout", color = dialogTextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Ajuste o tamanho de todo o aplicativo (botões, knobs, racks e fontes) para encaixar certinho na tela do seu celular.",
                    color = dialogTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )

                Spacer(Modifier.height(14.dp))

                // Highlighted Display Chip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = dialogCardBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$percent%",
                            color = accent,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = scaleLabel,
                                color = dialogTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Live Scale Slider
                Slider(
                    value = currentScale,
                    onValueChange = onScaleChange,
                    valueRange = 0.45f..1.40f,
                    steps = 19,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))

                // Quick Presets
                Text("Predefinições Rápidas:", color = dialogTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = currentScale in 0.48f..0.54f,
                        onClick = { onScaleChange(0.50f) },
                        label = { Text("50% Micro", fontSize = 9.5.sp) }
                    )
                    FilterChip(
                        selected = currentScale in 0.63f..0.67f,
                        onClick = { onScaleChange(0.65f) },
                        label = { Text("65% Mini", fontSize = 9.5.sp) }
                    )
                    FilterChip(
                        selected = currentScale in 0.73f..0.77f,
                        onClick = { onScaleChange(0.75f) },
                        label = { Text("75% Peq", fontSize = 9.5.sp) }
                    )
                    FilterChip(
                        selected = currentScale in 0.83f..0.87f,
                        onClick = { onScaleChange(0.85f) },
                        label = { Text("85% Comp", fontSize = 9.5.sp) }
                    )
                    FilterChip(
                        selected = currentScale in 0.98f..1.02f,
                        onClick = { onScaleChange(1.0f) },
                        label = { Text("100%", fontSize = 9.5.sp) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text("Concluir", color = White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { onScaleChange(1.0f) }) {
                Text("Padrão (100%)", color = dialogTextSecondary)
            }
        },
        containerColor = dialogBg,
        shape = RoundedCornerShape(18.dp)
    )
}
