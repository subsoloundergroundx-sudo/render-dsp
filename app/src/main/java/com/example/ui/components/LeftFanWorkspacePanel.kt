package com.example.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppState
import com.example.DspModuleState
import com.example.layout.ChainOrientation
import com.example.layout.LayoutBlock
import com.example.layout.LayoutManager
import com.example.layout.MonitorMode
import com.example.project.AutosaveManager
import com.example.project.ProjectViewModel
import com.example.ui.theme.AppVisualTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class FanSection(val title: String, val shortTitle: String, val icon: ImageVector) {
    ALL_GRID("Grade Geral", "Grade", Icons.Default.GridView),
    PROJECT("Projeto & JSON", "Projeto", Icons.Default.Save),
    THEME_DPI("Temas M3 & DPI", "Temas", Icons.Default.Palette),
    MODULES("Módulos & Layout", "Módulos", Icons.Default.ViewModule)
}

private data class FanGridAction(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit
)

@Composable
fun LeftFanWorkspacePanel(
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    projectViewModel: ProjectViewModel,
    modules: List<DspModuleState>,
    onMoveDspModule: (Int, Int) -> Unit,
    onToggleDspModuleBypass: (Int) -> Unit,
    onOpenAddPlugin: () -> Unit,
    onNewCleanProject: () -> Unit,
    onExportJsonSaf: (String) -> Unit,
    onImportJsonSaf: () -> Unit,
    onOpenProjectManager: () -> Unit,
    onOpenAudioPicker: () -> Unit,
    onOpenMusicFolder: () -> Unit,
    onOpenExportAudio: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenSidechainMatrix: () -> Unit,
    onOpenOboeSettings: () -> Unit,
    onOpenLayoutEditorDialog: () -> Unit,
    onThemeSelected: (AppVisualTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visualTheme = AppState.currentVisualTheme
    val isMinimalist = AppState.minimalistOptionsMode
    val currentPreset = LayoutManager.activePreset
    val activeProjectName by projectViewModel.currentProjectName.collectAsStateWithLifecycle()

    var activeSection by remember { mutableStateOf(FanSection.ALL_GRID) }
    var projectNameInput by remember(activeProjectName) {
        mutableStateOf(
            if (activeProjectName == "New Session" || activeProjectName == "New Clean Session") "Master Studio"
            else activeProjectName
        )
    }
    var confirmClearVisible by remember { mutableStateOf(false) }
    var lastSaveStatus by remember { mutableStateOf<String?>(null) }
    var autosaveInterval by remember { mutableIntStateOf(AutosaveManager.autosaveIntervalMinutes) }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            autosaveInterval = AutosaveManager.autosaveIntervalMinutes
            confirmClearVisible = false
        }
    }

    // Theme-aware styling (M3 Slim, M3 OLED, M3 Fosco, or existing studio themes)
    val panelSurfaceColor = when (visualTheme) {
        AppVisualTheme.M3_SLIM -> Color(0xFF11161E)
        AppVisualTheme.M3_OLED -> Color(0xFF000000)
        AppVisualTheme.M3_MATTE -> Color(0xFF1F2229)
        AppVisualTheme.WHITE_STUDIO -> Color(0xFFF8FAFC)
        else -> Color(0xFF0E121A)
    }
    val cardSurfaceColor = when (visualTheme) {
        AppVisualTheme.M3_SLIM -> Color(0xFF18202B)
        AppVisualTheme.M3_OLED -> Color(0xFF080A0F)
        AppVisualTheme.M3_MATTE -> Color(0xFF282C35)
        AppVisualTheme.WHITE_STUDIO -> Color(0xFFFFFFFF)
        else -> Color(0xFF151A25)
    }
    val borderColor = when (visualTheme) {
        AppVisualTheme.M3_SLIM -> Color(0xFF2C3849)
        AppVisualTheme.M3_OLED -> Color(0xFF1A2232)
        AppVisualTheme.M3_MATTE -> Color(0xFF3A3F4B)
        AppVisualTheme.WHITE_STUDIO -> Color(0xFFCBD5E1)
        else -> Color(0xFF283144)
    }
    val textPrimary = if (visualTheme == AppVisualTheme.WHITE_STUDIO) Color(0xFF0F172A) else Color(0xFFF1F5F9)
    val textSecondary = if (visualTheme == AppVisualTheme.WHITE_STUDIO) Color(0xFF64748B) else Color(0xFF94A3B8)
    val accent = AppState.invertedAccentColor
    val panelRadius = if (visualTheme == AppVisualTheme.M3_SLIM) 12.dp else 18.dp
    val cardBorderWidth = if (visualTheme == AppVisualTheme.M3_SLIM) 0.75.dp else 1.dp

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim backdrop when fan is open
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onOpenChange(false) }
            )
        }

        // Left-Edge Docked Fan Handle (visible when collapsed)
        AnimatedVisibility(
            visible = !isOpen,
            enter = fadeIn() + slideInHorizontally { -it },
            exit = fadeOut() + slideOutHorizontally { -it },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Surface(
                onClick = { onOpenChange(true) },
                shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
                color = panelSurfaceColor.copy(alpha = 0.94f),
                border = BorderStroke(cardBorderWidth, accent.copy(alpha = 0.75f)),
                shadowElevation = if (visualTheme == AppVisualTheme.M3_MATTE) 0.dp else 6.dp,
                modifier = Modifier
                    .width(28.dp)
                    .height(118.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Fan-arcs mini icon
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val origin = Offset(2f, size.height * 0.85f)
                        for (i in 0..3) {
                            val angle = Math.toRadians((-78.0 + i * 22.0))
                            val len = size.width * 0.88f
                            drawLine(
                                color = if (i == 0) accent else accent.copy(alpha = 0.65f),
                                start = origin,
                                end = Offset(
                                    origin.x + (len * cos(angle)).toFloat(),
                                    origin.y + (len * sin(angle)).toFloat()
                                ),
                                strokeWidth = 2.2f,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    Text(
                        text = "LEQUE",
                        color = textPrimary,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        modifier = Modifier.rotate(-90f)
                    )

                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Abrir leque lateral",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Expanded Left Fan Workspace Drawer
        AnimatedVisibility(
            visible = isOpen,
            enter = slideInHorizontally(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .statusBarsPadding()
                .navigationBarsPadding()
                .fillMaxHeight()
                .fillMaxWidth(0.88f)
                .widthIn(max = 420.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(topEnd = panelRadius, bottomEnd = panelRadius),
                color = panelSurfaceColor,
                border = BorderStroke(cardBorderWidth, borderColor),
                tonalElevation = 0.dp,
                shadowElevation = if (visualTheme == AppVisualTheme.M3_MATTE || visualTheme == AppVisualTheme.M3_OLED) 0.dp else 12.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isMinimalist) 10.dp else 12.dp, vertical = 10.dp)
                ) {
                    // Header: Brand + Minimalist quick switch + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Widgets, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "CENTRAL EM LEQUE",
                                    color = textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.7.sp
                                )
                                if (!isMinimalist) {
                                    Text(
                                        text = "${visualTheme.title} • ${(currentPreset.uiDensityScale * 100).roundToInt()}% DPI",
                                        color = accent,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Minimalist Mode Pill
                        Surface(
                            onClick = {
                                AppState.setMinimalistOptionsMode(!isMinimalist, context)
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isMinimalist) accent else cardSurfaceColor,
                            border = BorderStroke(cardBorderWidth, if (isMinimalist) accent else borderColor),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.FilterBAndW,
                                    contentDescription = "Modo Minimalista",
                                    tint = if (isMinimalist) Color.Black else textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isMinimalist) "Minimal" else "Mínimo",
                                    color = if (isMinimalist) Color.Black else textPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.width(6.dp))

                        IconButton(
                            onClick = { onOpenChange(false) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Recolher leque",
                                tint = textPrimary
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Fan Petals Selector (Leque de Abas)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FanSection.values().forEachIndexed { idx, section ->
                            val selected = activeSection == section
                            val fanTilt = (idx - 1.5f) * 1.6f
                            Surface(
                                onClick = { activeSection = section },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) accent else cardSurfaceColor,
                                border = BorderStroke(cardBorderWidth, if (selected) accent else borderColor),
                                modifier = Modifier
                                    .rotate(if (selected) 0f else fanTilt)
                                    .height(32.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        section.icon,
                                        contentDescription = null,
                                        tint = if (selected) Color.Black else accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (isMinimalist) section.shortTitle else section.title,
                                        color = if (selected) Color.Black else textPrimary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Scrollable Body inside Left Fan
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(if (isMinimalist) 8.dp else 10.dp)
                    ) {
                        // 1. PROJECT JSON (Date & Time) + AUTOSAVE 10/15 MIN + NEW PROJECT
                        if (activeSection == FanSection.ALL_GRID || activeSection == FanSection.PROJECT) {
                            FanSectionCard(
                                title = "PROJETO JSON & AUTOSAVE",
                                subtitle = if (isMinimalist) null else "Snapshot completo com data, hora e limpeza total",
                                icon = Icons.Default.Save,
                                cardColor = cardSurfaceColor,
                                borderColor = borderColor,
                                borderWidth = cardBorderWidth,
                                accent = accent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                cornerRadius = panelRadius
                            ) {
                                if (!isMinimalist) {
                                    OutlinedTextField(
                                        value = projectNameInput,
                                        onValueChange = { projectNameInput = it },
                                        label = { Text("Nome do Projeto", fontSize = 11.sp) },
                                        singleLine = true,
                                        textStyle = LocalTextStyle.current.copy(color = textPrimary, fontSize = 12.sp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accent,
                                            unfocusedBorderColor = borderColor,
                                            focusedTextColor = textPrimary,
                                            unfocusedTextColor = textPrimary,
                                            focusedLabelColor = accent,
                                            unfocusedLabelColor = textSecondary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }

                                // Save JSON (with Date & Time) + Export .json + New Clean Project
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val cleanName = projectNameInput.ifBlank { "Master Studio" }
                                            val file = AutosaveManager.saveCompleteProjectJsonFile(context, cleanName)
                                            projectViewModel.saveCurrentProject(cleanName, asNew = false)
                                            val nowText = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date())
                                            lastSaveStatus = if (file != null) {
                                                "JSON salvo em $nowText (${file.name})"
                                            } else {
                                                "Erro ao gerar arquivo JSON"
                                            }
                                            Toast.makeText(context, "Projeto JSON salvo ($nowText)", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.DataObject, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = if (isMinimalist) "Salvar JSON" else "Salvar JSON (Data/Hora)",
                                            color = Color.Black,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            confirmClearVisible = !confirmClearVisible
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.75f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier.weight(0.75f)
                                    ) {
                                        Icon(Icons.Default.CleaningServices, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Novo/Limpar",
                                            color = Color(0xFFF87171),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = confirmClearVisible) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF3A1216),
                                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "Limpar toda a cadeia e áudio?",
                                                color = Color.White,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                TextButton(
                                                    onClick = { confirmClearVisible = false },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Não", color = Color.LightGray, fontSize = 10.5.sp)
                                                }
                                                Button(
                                                    onClick = {
                                                        confirmClearVisible = false
                                                        onNewCleanProject()
                                                        lastSaveStatus = "Novo projeto limpo iniciado."
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Limpar Tudo", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))

                                // Export / Import / Manager row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onExportJsonSaf(projectNameInput.ifBlank { "RenderDSP_Project" }) },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(cardBorderWidth, borderColor),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.FileUpload, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Exportar .json", color = textPrimary, fontSize = 10.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = onImportJsonSaf,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(cardBorderWidth, borderColor),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Abrir .json", color = textPrimary, fontSize = 10.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onOpenChange(false)
                                            onOpenProjectManager()
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(cardBorderWidth, borderColor),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(0.85f)
                                    ) {
                                        Icon(Icons.Default.FolderSpecial, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("Lista", color = textPrimary, fontSize = 10.sp, maxLines = 1)
                                    }
                                }

                                Spacer(Modifier.height(8.dp))

                                // Autosave 10 / 15 minutes
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "AUTOSAVE AUTOMÁTICO",
                                        color = textSecondary,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        AutosaveManager.formatTimestamp(AutosaveManager.lastAutosaveTimestamp),
                                        color = accent,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        0 to "Desligado",
                                        10 to "10 min",
                                        15 to "15 min"
                                    ).forEach { (mins, label) ->
                                        val isSel = autosaveInterval == mins
                                        Surface(
                                            onClick = {
                                                autosaveInterval = mins
                                                AutosaveManager.setAutosaveInterval(context, mins)
                                                Toast.makeText(
                                                    context,
                                                    if (mins == 0) "Autosave desativado" else "Autosave a cada $mins minutos",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSel) accent else panelSurfaceColor,
                                            border = BorderStroke(cardBorderWidth, if (isSel) accent else borderColor),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSel) Color.Black else textPrimary,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                lastSaveStatus?.let { msg ->
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = msg,
                                        color = Color(0xFF34D399),
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }

                        // 2. MATERIAL DESIGN 3 THEMES (Slim / OLED / Fosco) + DPI FIT ADJUSTER
                        if (activeSection == FanSection.ALL_GRID || activeSection == FanSection.THEME_DPI) {
                            FanSectionCard(
                                title = "TEMAS MATERIAL DESIGN 3 & DPI",
                                subtitle = if (isMinimalist) null else "Selecione M3 Slim, M3 OLED ou M3 Fosco e ajuste a escala DPI",
                                icon = Icons.Default.Palette,
                                cardColor = cardSurfaceColor,
                                borderColor = borderColor,
                                borderWidth = cardBorderWidth,
                                accent = accent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                cornerRadius = panelRadius
                            ) {
                                val m3Themes = listOf(
                                    Triple(AppVisualTheme.M3_SLIM, "M3 Slim", Color(0xFF38BDF8)),
                                    Triple(AppVisualTheme.M3_OLED, "M3 OLED", Color(0xFF00E5FF)),
                                    Triple(AppVisualTheme.M3_MATTE, "M3 Fosco", Color(0xFFA8C7FA))
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    m3Themes.forEach { (theme, shortLabel, swatch) ->
                                        val isSelected = visualTheme == theme
                                        Surface(
                                            onClick = { onThemeSelected(theme) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = when (theme) {
                                                AppVisualTheme.M3_SLIM -> Color(0xFF141A22)
                                                AppVisualTheme.M3_OLED -> Color(0xFF000000)
                                                AppVisualTheme.M3_MATTE -> Color(0xFF252830)
                                                else -> panelSurfaceColor
                                            },
                                            border = BorderStroke(
                                                if (isSelected) 1.6.dp else cardBorderWidth,
                                                if (isSelected) swatch else borderColor
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(swatch)
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = shortLabel,
                                                    color = Color.White,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                                if (!isMinimalist) {
                                                    Text(
                                                        text = if (isSelected) "ATIVO" else "Aplicar",
                                                        color = if (isSelected) swatch else Color(0xFF94A3B8),
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (!isMinimalist) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "Outros Estilos do Estúdio:",
                                        color = textSecondary,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        AppVisualTheme.values()
                                            .filter { it != AppVisualTheme.M3_SLIM && it != AppVisualTheme.M3_OLED && it != AppVisualTheme.M3_MATTE }
                                            .forEach { theme ->
                                                val sel = visualTheme == theme
                                                FilterChip(
                                                    selected = sel,
                                                    onClick = { onThemeSelected(theme) },
                                                    label = {
                                                        Text(
                                                            theme.title.substringBefore(" ("),
                                                            fontSize = 9.5.sp,
                                                            maxLines = 1
                                                        )
                                                    }
                                                )
                                            }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))

                                // DPI Fit Adjuster
                                val dpiScale = currentPreset.uiDensityScale
                                val dpiPercent = (dpiScale * 100).roundToInt()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "AJUSTE DE DPI (ENCAIXE)",
                                        color = textSecondary,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { LayoutManager.setUiDensityScale((dpiScale - 0.05f).coerceIn(0.45f, 1.40f), context) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Diminuir DPI", tint = textPrimary, modifier = Modifier.size(14.dp))
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = accent.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                                        ) {
                                            Text(
                                                "$dpiPercent%",
                                                color = accent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { LayoutManager.setUiDensityScale((dpiScale + 0.05f).coerceIn(0.45f, 1.40f), context) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Aumentar DPI", tint = textPrimary, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }

                                Slider(
                                    value = dpiScale,
                                    onValueChange = { LayoutManager.setUiDensityScale(it, context) },
                                    valueRange = 0.45f..1.40f,
                                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(0.65f to "65%", 0.78f to "78%", 0.90f to "90%", 1.0f to "100%", 1.15f to "115%").forEach { (scale, lbl) ->
                                        val active = kotlin.math.abs(dpiScale - scale) < 0.03f
                                        Surface(
                                            onClick = { LayoutManager.setUiDensityScale(scale, context) },
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (active) accent else panelSurfaceColor,
                                            border = BorderStroke(cardBorderWidth, if (active) accent else borderColor),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                lbl,
                                                color = if (active) Color.Black else textPrimary,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. REORGANIZED OPTIONS GRID (with Minimalist Mode Toggle)
                        if (activeSection == FanSection.ALL_GRID) {
                            FanSectionCard(
                                title = "GRADE ORGANIZADA DE OPÇÕES",
                                subtitle = if (isMinimalist) null else "Acesso rápido reformulado em grade compacta",
                                icon = Icons.Default.GridView,
                                cardColor = cardSurfaceColor,
                                borderColor = borderColor,
                                borderWidth = cardBorderWidth,
                                accent = accent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                cornerRadius = panelRadius
                            ) {
                                val actions = listOf(
                                    FanGridAction("Importar Áudio", "Abrir faixa", Icons.Default.FolderOpen, Color(0xFFFF8A65)) {
                                        onOpenChange(false); onOpenAudioPicker()
                                    },
                                    FanGridAction("Músicas", "Pasta local", Icons.Default.LibraryMusic, Color(0xFF81C784)) {
                                        onOpenChange(false); onOpenMusicFolder()
                                    },
                                    FanGridAction("Exportar", "Render master", Icons.Default.Download, Color(0xFF4DD0E1)) {
                                        onOpenChange(false); onOpenExportAudio()
                                    },
                                    FanGridAction("Perfis DSP", "Mastering", Icons.Default.Tune, Color(0xFF64B5F6)) {
                                        onOpenChange(false); onOpenProfiles()
                                    },
                                    FanGridAction("AI Master", "Assistente", Icons.Default.AutoAwesome, Color(0xFF00E5FF)) {
                                        onOpenChange(false); onOpenAiAssistant()
                                    },
                                    FanGridAction("Sidechain", "Matriz rotas", Icons.Default.AltRoute, Color(0xFFE040FB)) {
                                        onOpenChange(false); onOpenSidechainMatrix()
                                    },
                                    FanGridAction("Motor Áudio", "Oboe/AAudio", Icons.Default.SettingsInputComponent, Color(0xFFFFB74D)) {
                                        onOpenChange(false); onOpenOboeSettings()
                                    },
                                    FanGridAction("Layout Pro", "Dimensões", Icons.Default.ViewQuilt, Color(0xFF38BDF8)) {
                                        onOpenChange(false); onOpenLayoutEditorDialog()
                                    }
                                )

                                val cols = if (isMinimalist) 3 else 2
                                val rows = actions.chunked(cols)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rows.forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            rowItems.forEach { item ->
                                                Surface(
                                                    onClick = item.onClick,
                                                    shape = RoundedCornerShape(9.dp),
                                                    color = panelSurfaceColor,
                                                    border = BorderStroke(cardBorderWidth, borderColor),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    if (isMinimalist) {
                                                        Column(
                                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Icon(item.icon, contentDescription = item.title, tint = item.tint, modifier = Modifier.size(17.dp))
                                                            Spacer(Modifier.height(3.dp))
                                                            Text(
                                                                item.title,
                                                                color = textPrimary,
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    } else {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Icon(item.icon, contentDescription = null, tint = item.tint, modifier = Modifier.size(18.dp))
                                                            Spacer(Modifier.width(8.dp))
                                                            Column {
                                                                Text(
                                                                    item.title,
                                                                    color = textPrimary,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    item.subtitle,
                                                                    color = textSecondary,
                                                                    fontSize = 9.sp,
                                                                    maxLines = 1
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            repeat(cols - rowItems.size) {
                                                Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 4. ORGANIZE FUNCTIONALITIES INTO MODULES (UI Blocks + DSP Modules)
                        if (activeSection == FanSection.ALL_GRID || activeSection == FanSection.MODULES) {
                            FanSectionCard(
                                title = "ORGANIZAÇÃO EM MÓDULOS",
                                subtitle = if (isMinimalist) null else "Reordene, oculte ou agrupe módulos de interface e DSP",
                                icon = Icons.Default.ViewModule,
                                cardColor = cardSurfaceColor,
                                borderColor = borderColor,
                                borderWidth = cardBorderWidth,
                                accent = accent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                cornerRadius = panelRadius
                            ) {
                                // Live Modular Edit Toggle + Orientation Grid
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Modo Editor de Módulos",
                                        color = textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Switch(
                                        checked = LayoutManager.isEditorModeActive,
                                        onCheckedChange = { LayoutManager.isEditorModeActive = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = accent)
                                    )
                                }

                                // Layout Orientation Chips
                                Text("DISPOSIÇÃO DA GRADE", color = textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    listOf(
                                        ChainOrientation.HORIZONTAL_ROW to "Faixa Horiz.",
                                        ChainOrientation.VERTICAL_SIDEBAR to "Barra Esq.",
                                        ChainOrientation.COMPACT_GRID to "Grade 2x"
                                    ).forEach { (ori, lbl) ->
                                        val active = currentPreset.chainOrientation == ori
                                        Surface(
                                            onClick = { LayoutManager.setChainOrientation(ori, context) },
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (active) accent else panelSurfaceColor,
                                            border = BorderStroke(cardBorderWidth, if (active) accent else borderColor),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                lbl,
                                                color = if (active) Color.Black else textPrimary,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))

                                // Monitor mode compact pills
                                Text("MÓDULO DE MONITORAMENTO", color = textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    listOf(
                                        MonitorMode.COMBINED to "3-em-1",
                                        MonitorMode.SCOPE_ONLY to "Scope",
                                        MonitorMode.MPEG_V_SPECTRUM to "Espectro",
                                        MonitorMode.VECTORSCOPE_ONLY to "Vector",
                                        MonitorMode.METERS_ONLY to "LUFS/Pk",
                                        MonitorMode.PHASE_ONLY to "Fase"
                                    ).forEach { (mode, lbl) ->
                                        val active = currentPreset.monitorMode == mode
                                        Surface(
                                            onClick = { LayoutManager.setMonitorMode(mode, context) },
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (active) accent else panelSurfaceColor,
                                            border = BorderStroke(cardBorderWidth, if (active) accent else borderColor)
                                        ) {
                                            Text(
                                                lbl,
                                                color = if (active) Color.Black else textPrimary,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // UI Interface Modules List (Reorder & Show/Hide)
                                Text("MÓDULOS DA INTERFACE", color = textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    currentPreset.blockOrder.forEachIndexed { idx, block ->
                                        val isHidden = currentPreset.hiddenBlocks.contains(block)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = panelSurfaceColor,
                                            border = BorderStroke(cardBorderWidth, borderColor),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        block.icon,
                                                        contentDescription = null,
                                                        tint = if (isHidden) textSecondary else accent,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        block.displayName,
                                                        color = if (isHidden) textSecondary else textPrimary,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = { LayoutManager.moveBlockUp(block, context) },
                                                        enabled = idx > 0,
                                                        modifier = Modifier.size(26.dp)
                                                    ) {
                                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Subir módulo", tint = if (idx > 0) textPrimary else textSecondary.copy(alpha = 0.3f), modifier = Modifier.size(14.dp))
                                                    }
                                                    IconButton(
                                                        onClick = { LayoutManager.moveBlockDown(block, context) },
                                                        enabled = idx < currentPreset.blockOrder.size - 1,
                                                        modifier = Modifier.size(26.dp)
                                                    ) {
                                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Descer módulo", tint = if (idx < currentPreset.blockOrder.size - 1) textPrimary else textSecondary.copy(alpha = 0.3f), modifier = Modifier.size(14.dp))
                                                    }
                                                    IconButton(
                                                        onClick = { LayoutManager.toggleBlockVisibility(block, context) },
                                                        modifier = Modifier.size(26.dp)
                                                    ) {
                                                        Icon(
                                                            if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                            contentDescription = "Visibilidade",
                                                            tint = if (isHidden) textSecondary else accent,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Active DSP Chain Modules quick organizer
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("MÓDULOS DE ÁUDIO (${modules.size})", color = textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    TextButton(
                                        onClick = {
                                            onOpenChange(false)
                                            onOpenAddPlugin()
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("Adicionar", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (modules.isEmpty()) {
                                    Text(
                                        "Cadeia vazia. Toque em Adicionar para inserir módulos DSP.",
                                        color = textSecondary,
                                        fontSize = 10.sp
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        modules.forEachIndexed { idx, mod ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = panelSurfaceColor,
                                                border = BorderStroke(cardBorderWidth, if (mod.bypassed) borderColor else accent.copy(alpha = 0.45f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        "${idx + 1}. ${mod.name.replace("\n", " ")}",
                                                        color = if (mod.bypassed) textSecondary else textPrimary,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        IconButton(
                                                            onClick = { onMoveDspModule(idx, idx - 1) },
                                                            enabled = idx > 0,
                                                            modifier = Modifier.size(24.dp)
                                                        ) {
                                                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Mover acima", tint = if (idx > 0) textPrimary else textSecondary.copy(alpha = 0.3f), modifier = Modifier.size(15.dp))
                                                        }
                                                        IconButton(
                                                            onClick = { onMoveDspModule(idx, idx + 1) },
                                                            enabled = idx < modules.size - 1,
                                                            modifier = Modifier.size(24.dp)
                                                        ) {
                                                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Mover abaixo", tint = if (idx < modules.size - 1) textPrimary else textSecondary.copy(alpha = 0.3f), modifier = Modifier.size(15.dp))
                                                        }
                                                        IconButton(
                                                            onClick = { onToggleDspModuleBypass(idx) },
                                                            modifier = Modifier.size(24.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.PowerSettingsNew,
                                                                contentDescription = "Bypass módulo",
                                                                tint = if (mod.bypassed) textSecondary else Color(0xFF34D399),
                                                                modifier = Modifier.size(14.dp)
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
                }
            }
        }
    }
}

@Composable
private fun FanSectionCard(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    cardColor: Color,
    borderColor: Color,
    borderWidth: androidx.compose.ui.unit.Dp,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    cornerRadius: androidx.compose.ui.unit.Dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = cardColor,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = title,
                    color = textPrimary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = textSecondary,
                    fontSize = 9.5.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}
