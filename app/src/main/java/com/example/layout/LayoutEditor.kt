package com.example.layout

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AppState
import com.example.ui.theme.DarkGray
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LightGray
import com.example.ui.theme.MediumGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.White

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayoutEditorFloatingBar(
    context: Context,
    onOpenFullSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF14161B).copy(alpha = 0.95f),
        border = BorderStroke(1.5.dp, AppState.invertedAccentColor),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(AppState.invertedAccentColor)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "LAYOUT EDITOR",
                            color = White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = AppState.invertedAccentColor.copy(alpha = 0.2f)
                        ) {
                            Text(
                                LayoutManager.activePreset.name,
                                color = AppState.invertedAccentColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        "Modo de customização visual ativo",
                        color = LightGray,
                        fontSize = 9.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Customize full settings button
                Button(
                    onClick = onOpenFullSettings,
                    colors = ButtonDefaults.buttonColors(containerColor = MediumGray),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp), tint = White)
                    Spacer(Modifier.width(4.dp))
                    Text("Ajustes", fontSize = 11.sp, color = White)
                }

                // Done button
                Button(
                    onClick = {
                        LayoutManager.isEditorModeActive = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Black)
                    Spacer(Modifier.width(4.dp))
                    Text("Concluir", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayoutEditorDialog(
    context: Context,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F1115),
            border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF161920))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.DashboardCustomize,
                            contentDescription = null,
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "Layout & Interface Customizer",
                                color = White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Organize blocos, dimensões, orientação e DPI",
                                color = LightGray,
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = LightGray)
                    }
                }

                // Tab Selector
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color(0xFF14171E),
                    contentColor = AppState.invertedAccentColor,
                    divider = { Divider(color = MediumGray.copy(alpha = 0.4f)) }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Blocos & Ordem", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Orientação & Modo", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("DPI & Dimensões", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("Presets", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                }

                // Content according to selected tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    when (selectedTab) {
                        0 -> BlocksReorderTab(context = context)
                        1 -> OrientationAndModesTab(context = context)
                        2 -> DimensionsAndDpiTab(context = context)
                        3 -> PresetsManagerTab(
                            context = context,
                            onSaveNewPresetClicked = {
                                newPresetName = "Meu Layout ${LayoutManager.customPresets.size + 1}"
                                showSavePresetDialog = true
                            }
                        )
                    }
                }

                Divider(color = MediumGray.copy(alpha = 0.5f))

                // Footer Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF161920))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            LayoutManager.resetToDefault(context)
                        }
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = LightGray)
                        Spacer(Modifier.width(4.dp))
                        Text("Restaurar Padrão", color = LightGray, fontSize = 12.sp)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                newPresetName = "Custom ${LayoutManager.customPresets.size + 1}"
                                showSavePresetDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MediumGray),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp), tint = White)
                            Spacer(Modifier.width(4.dp))
                            Text("Salvar Preset", fontSize = 12.sp, color = White)
                        }

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Aplicar & Fechar", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Salvar Layout Personalizado", color = White) },
            text = {
                Column {
                    Text(
                        "Digite um nome para o seu preset de layout:",
                        color = LightGray,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPresetName,
                        onValueChange = { newPresetName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = White,
                            unfocusedTextColor = White,
                            focusedBorderColor = AppState.invertedAccentColor,
                            unfocusedBorderColor = MediumGray
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        LayoutManager.saveCurrentAsNewPreset(newPresetName, context)
                        showSavePresetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
                ) {
                    Text("Salvar", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text("Cancelar", color = LightGray)
                }
            },
            containerColor = DarkGray
        )
    }
}

@Composable
private fun BlocksReorderTab(context: Context) {
    val activePreset = LayoutManager.activePreset
    val allBlocks = LayoutBlock.values()

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            "Ordem e Visibilidade dos Módulos Principais:",
            color = White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Use as setas [▲ / ▼] para mover os blocos ou o botão do olho para ocultar/exibir.",
            color = LightGray,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(activePreset.blockOrder) { index, block ->
                val isHidden = activePreset.hiddenBlocks.contains(block)
                Surface(
                    color = if (isHidden) Color(0xFF15181E).copy(alpha = 0.5f) else Color(0xFF1E222B),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isHidden) MediumGray.copy(alpha = 0.3f) else AppState.invertedAccentColor.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isHidden) MediumGray.copy(alpha = 0.3f) else AppState.invertedAccentColor.copy(alpha = 0.2f),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        block.icon,
                                        contentDescription = null,
                                        tint = if (isHidden) LightGray else AppState.invertedAccentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    block.displayName,
                                    color = if (isHidden) LightGray else White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    when (block) {
                                        LayoutBlock.HEADER_PROFILE -> "Barra de status do perfil e troca rápida"
                                        LayoutBlock.SIGNAL_CHAIN -> "Rack de módulos da cadeia de áudio"
                                        LayoutBlock.DSP_CONTROLS -> "Controles, knobs e sliders do módulo selecionado"
                                        LayoutBlock.WAVEFORM_NAVIGATOR -> "Visualizador e navegador de forma de onda (Waveform Detail Pro)"
                                        LayoutBlock.REALTIME_MONITOR -> "Osciloscópio, vectorscópio e visualizadores"
                                        LayoutBlock.METERING_BAR -> "Barra dedicada de níveis estéreo Peak e RMS"
                                        LayoutBlock.TRANSPORT_DOCK -> "Controles de Play, Pause, Seek e Bypass Master"
                                    },
                                    color = LightGray.copy(alpha = 0.7f),
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Move Up
                            IconButton(
                                onClick = { LayoutManager.moveBlockUp(block, context) },
                                enabled = index > 0,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Default.ArrowUpward,
                                    contentDescription = "Mover para cima",
                                    tint = if (index > 0) White else DarkGray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            // Move Down
                            IconButton(
                                onClick = { LayoutManager.moveBlockDown(block, context) },
                                enabled = index < activePreset.blockOrder.size - 1,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Default.ArrowDownward,
                                    contentDescription = "Mover para baixo",
                                    tint = if (index < activePreset.blockOrder.size - 1) White else DarkGray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Spacer(Modifier.width(4.dp))

                            // Visibility Toggle
                            IconButton(
                                onClick = { LayoutManager.toggleBlockVisibility(block, context) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Alternar visibilidade",
                                    tint = if (isHidden) LightGray else AppState.invertedAccentColor,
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

@Composable
private fun OrientationAndModesTab(context: Context) {
    val activePreset = LayoutManager.activePreset

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Signal Chain Orientation
        Column {
            Text(
                "Orientação do Signal Chain (Rack de Efeitos):",
                color = White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Alterne entre barra horizontal superior, barra lateral vertical ou grade compacta.",
                color = LightGray,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(8.dp))

            ChainOrientation.values().forEach { orientation ->
                val isSelected = activePreset.chainOrientation == orientation
                Surface(
                    color = if (isSelected) Color(0xFF1E222B) else Color(0xFF13151A),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) AppState.invertedAccentColor else MediumGray.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clickable {
                            LayoutManager.setChainOrientation(orientation, context)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { LayoutManager.setChainOrientation(orientation, context) },
                            colors = RadioButtonDefaults.colors(selectedColor = AppState.invertedAccentColor)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                orientation.title,
                                color = if (isSelected) White else LightGray,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                            Text(
                                when (orientation) {
                                    ChainOrientation.HORIZONTAL_ROW -> "Módulos dispostos horizontalmente com scroll fluido no topo"
                                    ChainOrientation.VERTICAL_SIDEBAR -> "Barra lateral vertical à esquerda com acesso rápido aos módulos"
                                    ChainOrientation.COMPACT_GRID -> "Módulos organizados em grade de 2 linhas para toques imediatos"
                                },
                                color = LightGray.copy(alpha = 0.7f),
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        Divider(color = MediumGray.copy(alpha = 0.4f))

        // Monitor Display Mode
        Column {
            Text(
                "Modo de Exibição do Monitor em Tempo Real:",
                color = White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Escolha o foco dos medidores e analisadores de sinal.",
                color = LightGray,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(8.dp))

            MonitorMode.values().forEach { mode ->
                val isSelected = activePreset.monitorMode == mode
                Surface(
                    color = if (isSelected) Color(0xFF1E222B) else Color(0xFF13151A),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) AppState.invertedAccentColor else MediumGray.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clickable {
                            LayoutManager.setMonitorMode(mode, context)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { LayoutManager.setMonitorMode(mode, context) },
                            colors = RadioButtonDefaults.colors(selectedColor = AppState.invertedAccentColor)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                mode.title,
                                color = if (isSelected) White else LightGray,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                            Text(
                                when (mode) {
                                    MonitorMode.COMBINED -> "Osciloscópio estéreo + Vectorscópio Polar + Medidores Peak/RMS"
                                    MonitorMode.SCOPE_ONLY -> "Osciloscópio de alta resolução ocupando a largura total"
                                    MonitorMode.MPEG_V_SPECTRUM -> "Espectro espacial MPEG-V com bandas ISO e telemetria sensorial"
                                    MonitorMode.VECTORSCOPE_ONLY -> "Diagrama polar de fase estéreo / Lissajous ampliado"
                                    MonitorMode.METERS_ONLY -> "Barras de medição Peak, RMS e LUFS em destaque"
                                    MonitorMode.PHASE_ONLY -> "Medidor de correlação e balanço de fase estéreo"
                                    MonitorMode.TONAL_BALANCE_X -> "Tonal Balance X - Analisador de curva de masterização com envelopes de referência"
                                    MonitorMode.WAVEFORM_PRO -> "Master Waveform Detail Pro - Navegação com zoom, scrubbing e marcadores de masterização"
                                },
                                color = LightGray.copy(alpha = 0.7f),
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DimensionsAndDpiTab(context: Context) {
    val activePreset = LayoutManager.activePreset

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // UI Density Scaling
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Escala de Densidade da Interface (DPI Scale):",
                    color = White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${(activePreset.uiDensityScale * 100).toInt()}%",
                    color = AppState.invertedAccentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                "Ajuste a densidade visual e tamanho dos elementos para sua tela.",
                color = LightGray,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(4.dp))
            Slider(
                value = activePreset.uiDensityScale,
                onValueChange = { LayoutManager.setUiDensityScale(it, context) },
                valueRange = 0.45f..1.40f,
                steps = 19,
                colors = SliderDefaults.colors(
                    thumbColor = AppState.invertedAccentColor,
                    activeTrackColor = AppState.invertedAccentColor
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = activePreset.uiDensityScale in 0.48f..0.54f,
                    onClick = { LayoutManager.setUiDensityScale(0.50f, context) },
                    label = { Text("50% Micro", fontSize = 9.sp) }
                )
                FilterChip(
                    selected = activePreset.uiDensityScale in 0.63f..0.67f,
                    onClick = { LayoutManager.setUiDensityScale(0.65f, context) },
                    label = { Text("65% Mini", fontSize = 9.sp) }
                )
                FilterChip(
                    selected = activePreset.uiDensityScale in 0.83f..0.87f,
                    onClick = { LayoutManager.setUiDensityScale(0.85f, context) },
                    label = { Text("85% Comp", fontSize = 9.sp) }
                )
                FilterChip(
                    selected = activePreset.uiDensityScale in 0.98f..1.02f,
                    onClick = { LayoutManager.setUiDensityScale(1.0f, context) },
                    label = { Text("100%", fontSize = 9.sp) }
                )
                FilterChip(
                    selected = activePreset.uiDensityScale >= 1.12f,
                    onClick = { LayoutManager.setUiDensityScale(1.15f, context) },
                    label = { Text("115%", fontSize = 9.sp) }
                )
            }
        }

        Divider(color = MediumGray.copy(alpha = 0.4f))

        // Visualizer Height
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Altura do Monitor em Tempo Real:",
                    color = White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${activePreset.visualizerHeightDp} dp",
                    color = AppState.invertedAccentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Slider(
                value = activePreset.visualizerHeightDp.toFloat(),
                onValueChange = { LayoutManager.setVisualizerHeight(it.toInt(), context) },
                valueRange = 80f..320f,
                steps = 12,
                colors = SliderDefaults.colors(
                    thumbColor = AppState.invertedAccentColor,
                    activeTrackColor = AppState.invertedAccentColor
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(100, 140, 160, 220, 280).forEach { h ->
                    FilterChip(
                        selected = activePreset.visualizerHeightDp == h,
                        onClick = { LayoutManager.setVisualizerHeight(h, context) },
                        label = { Text("${h}dp", fontSize = 10.sp) }
                    )
                }
            }
        }

        Divider(color = MediumGray.copy(alpha = 0.4f))

        // Signal Chain Height
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Altura dos Cards do Signal Chain:",
                    color = White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${activePreset.chainHeightDp} dp",
                    color = AppState.invertedAccentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Slider(
                value = activePreset.chainHeightDp.toFloat(),
                onValueChange = { LayoutManager.setChainHeight(it.toInt(), context) },
                valueRange = 60f..140f,
                steps = 8,
                colors = SliderDefaults.colors(
                    thumbColor = AppState.invertedAccentColor,
                    activeTrackColor = AppState.invertedAccentColor
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(68, 88, 110, 130).forEach { h ->
                    FilterChip(
                        selected = activePreset.chainHeightDp == h,
                        onClick = { LayoutManager.setChainHeight(h, context) },
                        label = { Text("${h}dp", fontSize = 10.sp) }
                    )
                }
            }
        }

        Divider(color = MediumGray.copy(alpha = 0.4f))

        // Card Padding & Corner Radius
        Column {
            Text(
                "Espaçamento e Curvatura dos Cards:",
                color = White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Padding Interno", color = LightGray, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(4 to "4dp", 8 to "8dp", 12 to "12dp").forEach { (pad, lbl) ->
                            FilterChip(
                                selected = activePreset.cardPaddingDp == pad,
                                onClick = { LayoutManager.setCardPadding(pad, context) },
                                label = { Text(lbl, fontSize = 10.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text("Raio dos Cantos", color = LightGray, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(4 to "4dp", 12 to "12dp", 20 to "20dp").forEach { (rad, lbl) ->
                            FilterChip(
                                selected = activePreset.cornerRadiusDp == rad,
                                onClick = { LayoutManager.setCornerRadius(rad, context) },
                                label = { Text(lbl, fontSize = 10.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetsManagerTab(
    context: Context,
    onSaveNewPresetClicked: () -> Unit
) {
    val activePreset = LayoutManager.activePreset
    val builtInPresets = LayoutManager.BUILT_IN_PRESETS
    val customPresets = LayoutManager.customPresets

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Built-in Presets
        Column {
            Text(
                "Presets Integrados de Fábrica:",
                color = White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))

            builtInPresets.forEach { preset ->
                val isSelected = activePreset.id == preset.id
                Surface(
                    color = if (isSelected) Color(0xFF1E222B) else Color(0xFF13151A),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) AppState.invertedAccentColor else MediumGray.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable {
                            LayoutManager.applyPreset(preset, context)
                            when (preset.id) {
                                "preset_ios6" -> AppState.setVisualTheme(com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC, context)
                                "preset_aeroglass" -> AppState.setVisualTheme(com.example.ui.theme.AppVisualTheme.AERO_GLASS, context)
                                "preset_white_studio" -> AppState.setVisualTheme(com.example.ui.theme.AppVisualTheme.WHITE_STUDIO, context)
                                "preset_dark_oled" -> AppState.setVisualTheme(com.example.ui.theme.AppVisualTheme.DARK_OLED, context)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    preset.name,
                                    color = if (isSelected) AppState.invertedAccentColor else White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                if (isSelected) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = AppState.invertedAccentColor.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            "ATIVO",
                                            color = AppState.invertedAccentColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                when (preset.id) {
                                    "preset_ios6" -> "Tema iOS 6 de 2012 Skeuomorphic com linho, bordas chanfradas e gloss"
                                    "preset_aeroglass" -> "Tema Aero Glass com desfoque de fundo (backdrop-filter) e reflexo especular"
                                    "preset_white_studio" -> "Tema Branco (Clean Studio Light): alumínio puro e alto contraste"
                                    "preset_dark_oled" -> "Tema Dark (OLED Pro Studio): preto absoluto e acentos neon"
                                    "preset_default" -> "Equilibrado: Signal chain no topo, controles médios, monitor 160dp"
                                    "preset_vertical_stack" -> "Foco em controles: Signal chain compacto e controles maximizados"
                                    "preset_scope_focused" -> "Monitor em destaque no topo (240dp) com osciloscópio gigante"
                                    "preset_compact_oled" -> "OLED Pro: Grade compacta, alta densidade e padding mínimo"
                                    "preset_side_rack" -> "Split Studio: Signal chain lateral à esquerda e controles à direita"
                                    else -> "Preset de layout"
                                },
                                color = LightGray,
                                fontSize = 10.sp
                            )
                        }

                        Button(
                            onClick = {
                                LayoutManager.applyPreset(preset, context)
                                when (preset.id) {
                                    "preset_ios6" -> AppState.setVisualTheme(com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC, context)
                                    "preset_aeroglass" -> AppState.setVisualTheme(com.example.ui.theme.AppVisualTheme.AERO_GLASS, context)
                                    "preset_white_studio" -> AppState.setVisualTheme(com.example.ui.theme.AppVisualTheme.WHITE_STUDIO, context)
                                    "preset_dark_oled" -> AppState.setVisualTheme(com.example.ui.theme.AppVisualTheme.DARK_OLED, context)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) AppState.invertedAccentColor else MediumGray
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                if (isSelected) "Ativo" else "Carregar",
                                fontSize = 11.sp,
                                color = if (isSelected) Color.Black else White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Divider(color = MediumGray.copy(alpha = 0.4f))

        // Custom Presets
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Seus Presets Salvos (${customPresets.size}):",
                    color = White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = onSaveNewPresetClicked,
                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Black)
                    Spacer(Modifier.width(4.dp))
                    Text("Salvar Atual", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))

            if (customPresets.isEmpty()) {
                Text(
                    "Nenhum preset personalizado salvo ainda. Ajuste os blocos e clique em 'Salvar Atual'!",
                    color = LightGray,
                    fontSize = 11.sp
                )
            } else {
                customPresets.forEach { preset ->
                    val isSelected = activePreset.id == preset.id
                    Surface(
                        color = if (isSelected) Color(0xFF1E222B) else Color(0xFF13151A),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) AppState.invertedAccentColor else MediumGray.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    preset.name,
                                    color = if (isSelected) AppState.invertedAccentColor else White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    "Orientação: ${preset.chainOrientation.name} • Scope: ${preset.visualizerHeightDp}dp • DPI: ${(preset.uiDensityScale * 100).toInt()}%",
                                    color = LightGray,
                                    fontSize = 10.sp
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { LayoutManager.applyPreset(preset, context) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) AppState.invertedAccentColor else MediumGray
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        if (isSelected) "Ativo" else "Carregar",
                                        fontSize = 11.sp,
                                        color = if (isSelected) Color.Black else White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                IconButton(
                                    onClick = { LayoutManager.deleteCustomPreset(preset.id, context) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Deletar", tint = Color.Red.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
