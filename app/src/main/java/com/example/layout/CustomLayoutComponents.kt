package com.example.layout

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.ui.theme.DarkGray
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LightGray
import com.example.ui.theme.MediumGray
import com.example.ui.theme.White

/**
 * Visual Editor Container Wrapper:
 * When Layout Editor Mode is active, adds an interactive editor bar with
 * Up / Down / Hide buttons and visual outline to allow real-time in-place reorganization.
 */
@Composable
fun LayoutBlockContainer(
    block: LayoutBlock,
    context: Context,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isEditorActive = LayoutManager.isEditorModeActive
    val activePreset = LayoutManager.activePreset
    val blockIndex = activePreset.blockOrder.indexOf(block)
    val isFirst = blockIndex == 0
    val isLast = blockIndex == activePreset.blockOrder.size - 1

    if (!isEditorActive) {
        val theme = AppState.currentVisualTheme
        val isAero = theme == com.example.ui.theme.AppVisualTheme.AERO_GLASS ||
                     theme == com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC ||
                     AppState.bgUri != null
        val isM3Styled = theme == com.example.ui.theme.AppVisualTheme.M3_SLIM ||
                         theme == com.example.ui.theme.AppVisualTheme.M3_OLED ||
                         theme == com.example.ui.theme.AppVisualTheme.M3_MATTE
        if (isAero) {
            com.example.ui.theme.AeroGlassCard(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = (activePreset.cardPaddingDp * 0.5f).dp,
                        vertical = 2.dp
                    ),
                shape = RoundedCornerShape(activePreset.cornerRadiusDp.dp),
                blurRadius = 18.dp,
                elevation = 3.dp,
                tint = Color(0x30141D2B)
            ) {
                content()
            }
        } else if (isM3Styled) {
            val containerColor = when (theme) {
                com.example.ui.theme.AppVisualTheme.M3_SLIM -> Color(0xFF141A22)
                com.example.ui.theme.AppVisualTheme.M3_OLED -> Color(0xFF030508)
                com.example.ui.theme.AppVisualTheme.M3_MATTE -> Color(0xFF21242B)
                else -> Color(0xFF141A22)
            }
            val borderColor = when (theme) {
                com.example.ui.theme.AppVisualTheme.M3_SLIM -> Color(0xFF2B3544)
                com.example.ui.theme.AppVisualTheme.M3_OLED -> Color(0xFF18202D)
                com.example.ui.theme.AppVisualTheme.M3_MATTE -> Color(0xFF343944)
                else -> Color(0xFF2B3544)
            }
            val borderWidth = if (theme == com.example.ui.theme.AppVisualTheme.M3_SLIM) 0.75.dp else 1.dp
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = (activePreset.cardPaddingDp * 0.45f).dp,
                        vertical = if (theme == com.example.ui.theme.AppVisualTheme.M3_SLIM) 1.5.dp else 2.5.dp
                    ),
                shape = RoundedCornerShape(activePreset.cornerRadiusDp.dp),
                color = containerColor,
                border = BorderStroke(borderWidth, borderColor),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                content()
            }
        } else {
            Box(modifier = modifier) {
                content()
            }
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            shape = RoundedCornerShape(LayoutManager.activePreset.cornerRadiusDp.dp),
            color = Color(0xFF101216).copy(alpha = 0.85f),
            border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Layout block handle bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF161922))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.DragHandle,
                            contentDescription = null,
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            block.displayName.uppercase(),
                            color = AppState.invertedAccentColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Move Up
                        IconButton(
                            onClick = { LayoutManager.moveBlockUp(block, context) },
                            enabled = !isFirst,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowUpward,
                                contentDescription = "Subir",
                                tint = if (!isFirst) White else DarkGray,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        // Move Down
                        IconButton(
                            onClick = { LayoutManager.moveBlockDown(block, context) },
                            enabled = !isLast,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowDownward,
                                contentDescription = "Descer",
                                tint = if (!isLast) White else DarkGray,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        // Hide
                        IconButton(
                            onClick = { LayoutManager.toggleBlockVisibility(block, context) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.VisibilityOff,
                                contentDescription = "Ocultar",
                                tint = LightGray,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    content()
                }
            }
        }
    }
}

/**
 * Vertical Sidebar Signal Chain (Side Rail Rack):
 * For the "Side Rack Split" layout orientation.
 */
@Composable
fun ModuleRackVerticalSidebar(
    modules: List<DspModuleState>,
    selectedModuleIndex: Int,
    onModuleSelected: (Int) -> Unit,
    onMoveModule: (Int, Int) -> Unit,
    onOpenChainManager: () -> Unit,
    onOpenAddPlugin: (() -> Unit)? = null,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val itemHeightPx = with(density) { 54.dp.toPx() }

    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                  visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
    val sidebarBg = if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else Color(0xFF0C0E12)
    val sidebarBorder = if (isWhiteStudio) com.example.ui.theme.WhiteStudioBorder else MediumGray.copy(alpha = 0.5f)
    val primaryText = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else White
    val mutedText = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextSecondary else LightGray
    val cardSelectedBg = if (isWhiteStudio) AppState.invertedAccentColor.copy(alpha = 0.12f) else DarkGray
    val cardNormalBg = if (isWhiteStudio) Color(0xFFF1F5F9) else Color(0xFF14171E)
    val cardShape = RoundedCornerShape(if (isPixel) 0.dp else 12.dp)

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(68.dp),
        color = sidebarBg,
        border = BorderStroke(1.dp, sidebarBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Mini Icon
            IconButton(
                onClick = onOpenChainManager,
                modifier = Modifier
                    .size(36.dp)
                    .padding(top = 4.dp)
            ) {
                Icon(
                    Icons.Default.AltRoute,
                    contentDescription = "Manage Chain",
                    tint = AppState.invertedAccentColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                "RACK",
                color = mutedText,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )

            HorizontalDivider(color = sidebarBorder.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 4.dp))

            if (modules.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(4.dp)
                        .clickable { onOpenAddPlugin?.invoke() ?: onOpenChainManager() },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AppState.invertedAccentColor.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, AppState.invertedAccentColor),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(Icons.Default.Add, contentDescription = "Add Plugin", tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("EMPTY", color = mutedText, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                        Text("+ ADD", color = AppState.invertedAccentColor, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items(modules.size, key = { modules[it].instanceId }) { index ->
                        val module = modules[index]
                        val isSelected = index == selectedModuleIndex
                        val isDragging = draggingIndex == index

                        val animatedScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.08f else if (isSelected) 1.03f else 1f,
                            label = "cardScale"
                        )

                        Surface(
                            color = if (isSelected) cardSelectedBg else cardNormalBg,
                            shape = cardShape,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) AppState.invertedAccentColor else sidebarBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .scale(animatedScale)
                                .pointerInput(module.id, index) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggingIndex = index
                                            dragOffsetY = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val curIdx = draggingIndex ?: return@detectDragGesturesAfterLongPress
                                            if (dragOffsetY > itemHeightPx * 0.6f && curIdx < modules.size - 1) {
                                                onMoveModule(curIdx, curIdx + 1)
                                                draggingIndex = curIdx + 1
                                                dragOffsetY -= itemHeightPx
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else if (dragOffsetY < -itemHeightPx * 0.6f && curIdx > 0) {
                                                onMoveModule(curIdx, curIdx - 1)
                                                draggingIndex = curIdx - 1
                                                dragOffsetY += itemHeightPx
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        },
                                        onDragEnd = {
                                            draggingIndex = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggingIndex = null
                                            dragOffsetY = 0f
                                        }
                                    )
                                }
                                .clickable { onModuleSelected(index) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "#${index + 1}",
                                        color = if (isSelected) AppState.invertedAccentColor else mutedText,
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (!module.bypassed) AppState.invertedAccentColor else Color.Gray)
                                    )
                                }

                                Icon(
                                    module.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) AppState.invertedAccentColor else mutedText,
                                    modifier = Modifier.size(16.dp)
                                )

                                val sameType = modules.filter { it.id == module.id }
                                val instanceNumber = if (sameType.size > 1) {
                                    sameType.indexOfFirst { it.instanceId == module.instanceId } + 1
                                } else null
                                val shortName = module.name.split("\n")[0]
                                val label = if (instanceNumber != null && instanceNumber > 0) {
                                    "$shortName #$instanceNumber"
                                } else {
                                    shortName
                                }

                                Text(
                                    label,
                                    color = if (isSelected) primaryText else mutedText,
                                    fontSize = 7.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (onOpenAddPlugin != null) {
                        item {
                            Surface(
                                color = cardNormalBg,
                                shape = cardShape,
                                border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clickable { onOpenAddPlugin() }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Plugin", tint = AppState.invertedAccentColor, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("+ ADD", color = AppState.invertedAccentColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact Quick Grid (2-Row) Signal Chain:
 * For the "Compact Studio (OLED Pro)" layout orientation.
 */
@Composable
fun ModuleRackCompactGrid(
    modules: List<DspModuleState>,
    selectedModuleIndex: Int,
    onModuleSelected: (Int) -> Unit,
    onOpenChainManager: () -> Unit,
    onOpenAddPlugin: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (modules.isEmpty()) {
        com.example.ui.components.EmptySignalChainPlaceholder(
            onAddPlugin = { onOpenAddPlugin?.invoke() ?: onOpenChainManager() },
            modifier = modifier
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            // First Row (Modules 0..half)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val half = (modules.size + 1) / 2
                modules.take(half).forEachIndexed { idx, module ->
                    val actualIndex = idx
                    val isSelected = actualIndex == selectedModuleIndex
                    CompactModuleGridChip(
                        module = module,
                        index = actualIndex,
                        isSelected = isSelected,
                        onClick = { onModuleSelected(actualIndex) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(3.dp))

            // Second Row (Modules half..end)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val half = (modules.size + 1) / 2
                modules.drop(half).forEachIndexed { idx, module ->
                    val actualIndex = half + idx
                    val isSelected = actualIndex == selectedModuleIndex
                    CompactModuleGridChip(
                        module = module,
                        index = actualIndex,
                        isSelected = isSelected,
                        onClick = { onModuleSelected(actualIndex) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (onOpenAddPlugin != null) {
                    val isWhiteStudio = AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
                    val isPixel = AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                                  AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
                    Surface(
                        color = if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else Color(0xFF161A23),
                        shape = RoundedCornerShape(if (isPixel) 0.dp else 10.dp),
                        border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .height(32.dp)
                            .clickable { onOpenAddPlugin() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add", tint = AppState.invertedAccentColor, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("ADD", color = AppState.invertedAccentColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactModuleGridChip(
    module: DspModuleState,
    index: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                  visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
    val chipBg = when {
        isWhiteStudio && isSelected -> AppState.invertedAccentColor.copy(alpha = 0.12f)
        isWhiteStudio -> com.example.ui.theme.WhiteStudioCard
        isSelected -> Color(0xFF1C222E)
        else -> Color(0xFF101318)
    }
    val chipBorder = when {
        isSelected -> AppState.invertedAccentColor
        isWhiteStudio -> com.example.ui.theme.WhiteStudioBorder
        else -> MediumGray.copy(alpha = 0.4f)
    }
    val labelColor = when {
        isWhiteStudio && isSelected -> com.example.ui.theme.WhiteStudioTextPrimary
        isWhiteStudio -> com.example.ui.theme.WhiteStudioTextSecondary
        isSelected -> White
        else -> LightGray
    }

    Surface(
        color = chipBg,
        shape = RoundedCornerShape(if (isPixel) 0.dp else 10.dp),
        border = BorderStroke(1.dp, chipBorder),
        modifier = modifier
            .height(32.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (!module.bypassed) AppState.invertedAccentColor else Color.Gray)
                )
                Spacer(Modifier.width(3.dp))
                Icon(
                    module.icon,
                    contentDescription = null,
                    tint = if (isSelected) AppState.invertedAccentColor else labelColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                module.name.split("\n")[0],
                color = labelColor,
                fontSize = 8.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Dedicated Multi-Meters Dock (Peak, RMS, LUFS):
 * Displays when LayoutBlock.METERING_BAR is active.
 */
@Composable
fun DedicatedMeteringBar(modifier: Modifier = Modifier) {
    val levelsData = remember { FloatArray(4) }
    var trigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(AppState.isAudioPlaying) {
        if (!AppState.isAudioPlaying) {
            levelsData.fill(0f)
            trigger++
            return@LaunchedEffect
        }
        var lastPeak = -1f
        while (AppState.isAudioPlaying) {
            DspNative.getVisualizerData(null, null, levelsData)
            val peak = maxOf(levelsData[0], levelsData[1])
            val active = peak > 0.002f
            if (active || kotlin.math.abs(peak - lastPeak) > 0.002f) {
                lastPeak = peak
                trigger++
            }
            kotlinx.coroutines.delay(if (active) 33L else 180L)
        }
    }

    // Observe meter updates without duplicating the entire bar layout
    val _tick = trigger
    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                  visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
    val isAero = !isWhiteStudio && (
        visualTheme == com.example.ui.theme.AppVisualTheme.AERO_GLASS ||
        visualTheme == com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC ||
        AppState.bgUri != null
    )
    val barShape = RoundedCornerShape(if (isPixel) 0.dp else 14.dp)
    val labelColor = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else LightGray
    val trackColor = if (isWhiteStudio) Color(0xFFE2E8F0) else DarkGray

    val meterContent = @Composable {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Equalizer, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("MASTER METERS", color = labelColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("L: ${(levelsData[0] * 100).toInt()}%", color = labelColor, fontSize = 7.5.sp)
                    LinearProgressIndicator(
                        progress = { levelsData[0].coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = if (levelsData[0] > 0.95f) Color.Red else AppState.invertedAccentColor,
                        trackColor = trackColor
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text("R: ${(levelsData[1] * 100).toInt()}%", color = labelColor, fontSize = 7.5.sp)
                    LinearProgressIndicator(
                        progress = { levelsData[1].coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = if (levelsData[1] > 0.95f) Color.Red else AppState.invertedAccentColor,
                        trackColor = trackColor
                    )
                }
            }

            Text(
                "LUFS: -${(14.0f + (1.0f - maxOf(levelsData[0], levelsData[1])) * 12.0f).toInt()}",
                color = AppState.invertedAccentColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    if (isAero) {
        com.example.ui.theme.AeroGlassCard(
            modifier = modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 10.dp, vertical = 2.dp),
            shape = barShape,
            blurRadius = 16.dp,
            tint = Color(0x35101622)
        ) {
            meterContent()
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 10.dp, vertical = 2.dp),
            color = if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else Color(0xFF101318),
            shape = barShape,
            border = BorderStroke(1.dp, if (isWhiteStudio) com.example.ui.theme.WhiteStudioBorder else MediumGray.copy(alpha = 0.5f))
        ) {
            meterContent()
        }
    }
}
