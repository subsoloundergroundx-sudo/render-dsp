package com.example.layout

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.vector.ImageVector
import org.json.JSONArray
import org.json.JSONObject

enum class LayoutBlock(val id: String, val displayName: String, val icon: ImageVector) {
    HEADER_PROFILE("header_profile", "Profile & Switcher Header", Icons.Default.Tune),
    SIGNAL_CHAIN("signal_chain", "Signal Chain Rack", Icons.Default.ViewStream),
    DSP_CONTROLS("dsp_controls", "Active DSP Controls Area", Icons.Default.Tune),
    WAVEFORM_NAVIGATOR("waveform_navigator", "Master Waveform Detail Pro", Icons.Default.GraphicEq),
    REALTIME_MONITOR("realtime_monitor", "Real-Time Scope & Vectorscope", Icons.Default.GraphicEq),
    METERING_BAR("metering_bar", "Dedicated Multi-Meters Dock", Icons.Default.BarChart),
    TRANSPORT_DOCK("transport_dock", "Transport & Playback Dock", Icons.Default.PlayArrow)
}

enum class ChainOrientation(val title: String) {
    HORIZONTAL_ROW("Horizontal Strip (Top/Inline)"),
    VERTICAL_SIDEBAR("Vertical Sidebar (Left Rail)"),
    COMPACT_GRID("Compact Quick Grid (2-Row)")
}

enum class MonitorMode(val title: String) {
    COMBINED("Combined (Triple: Scope + Vectorscope + Meters)"),
    SCOPE_ONLY("Oscilloscope"),
    MPEG_V_SPECTRUM("Spectrum Analyzer"),
    VECTORSCOPE_ONLY("Vectorscope"),
    METERS_ONLY("Meter"),
    PHASE_ONLY("Phase Meter"),
    TONAL_BALANCE_X("Tonal Balance X"),
    WAVEFORM_PRO("Master Waveform Detail Pro")
}

data class CustomLayoutPreset(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean = false,
    val blockOrder: List<LayoutBlock> = listOf(
        LayoutBlock.HEADER_PROFILE,
        LayoutBlock.SIGNAL_CHAIN,
        LayoutBlock.DSP_CONTROLS,
        LayoutBlock.REALTIME_MONITOR,
        LayoutBlock.TRANSPORT_DOCK
    ),
    val hiddenBlocks: Set<LayoutBlock> = emptySet(),
    val chainOrientation: ChainOrientation = ChainOrientation.HORIZONTAL_ROW,
    val chainHeightDp: Int = 88,
    val visualizerHeightDp: Int = 160,
    val monitorMode: MonitorMode = MonitorMode.COMBINED,
    val uiDensityScale: Float = 1.0f,
    val cardPaddingDp: Int = 8,
    val cornerRadiusDp: Int = 12,
    val showMetersSeparately: Boolean = false
) {
    fun toJson(): JSONObject {
        val json = JSONObject()
        json.put("id", id)
        json.put("name", name)
        json.put("isBuiltIn", isBuiltIn)
        
        val blocksArr = JSONArray()
        blockOrder.forEach { blocksArr.put(it.name) }
        json.put("blockOrder", blocksArr)

        val hiddenArr = JSONArray()
        hiddenBlocks.forEach { hiddenArr.put(it.name) }
        json.put("hiddenBlocks", hiddenArr)

        json.put("chainOrientation", chainOrientation.name)
        json.put("chainHeightDp", chainHeightDp)
        json.put("visualizerHeightDp", visualizerHeightDp)
        json.put("monitorMode", monitorMode.name)
        json.put("uiDensityScale", uiDensityScale.toDouble())
        json.put("cardPaddingDp", cardPaddingDp)
        json.put("cornerRadiusDp", cornerRadiusDp)
        json.put("showMetersSeparately", showMetersSeparately)
        return json
    }

    companion object {
        fun fromJson(json: JSONObject): CustomLayoutPreset {
            val id = json.optString("id", "custom_${System.currentTimeMillis()}")
            val name = json.optString("name", "Custom Preset")
            val isBuiltIn = json.optBoolean("isBuiltIn", false)

            val blockOrder = mutableListOf<LayoutBlock>()
            val blocksArr = json.optJSONArray("blockOrder")
            if (blocksArr != null) {
                for (i in 0 until blocksArr.length()) {
                    try {
                        blockOrder.add(LayoutBlock.valueOf(blocksArr.getString(i)))
                    } catch (e: Exception) {}
                }
            }
            if (blockOrder.isEmpty()) {
                blockOrder.addAll(listOf(
                    LayoutBlock.HEADER_PROFILE,
                    LayoutBlock.SIGNAL_CHAIN,
                    LayoutBlock.DSP_CONTROLS,
                    LayoutBlock.REALTIME_MONITOR,
                    LayoutBlock.TRANSPORT_DOCK
                ))
            }

            val hiddenBlocks = mutableSetOf<LayoutBlock>()
            val hiddenArr = json.optJSONArray("hiddenBlocks")
            if (hiddenArr != null) {
                for (i in 0 until hiddenArr.length()) {
                    try {
                        hiddenBlocks.add(LayoutBlock.valueOf(hiddenArr.getString(i)))
                    } catch (e: Exception) {}
                }
            }

            val chainOrientation = try {
                ChainOrientation.valueOf(json.optString("chainOrientation", ChainOrientation.HORIZONTAL_ROW.name))
            } catch (e: Exception) {
                ChainOrientation.HORIZONTAL_ROW
            }

            val chainHeightDp = json.optInt("chainHeightDp", 88)
            val visualizerHeightDp = json.optInt("visualizerHeightDp", 160)
            val monitorMode = try {
                MonitorMode.valueOf(json.optString("monitorMode", MonitorMode.COMBINED.name))
            } catch (e: Exception) {
                MonitorMode.COMBINED
            }

            val uiDensityScale = json.optDouble("uiDensityScale", 1.0).toFloat()
            val cardPaddingDp = json.optInt("cardPaddingDp", 8)
            val cornerRadiusDp = json.optInt("cornerRadiusDp", 12)
            val showMetersSeparately = json.optBoolean("showMetersSeparately", false)

            return CustomLayoutPreset(
                id = id,
                name = name,
                isBuiltIn = isBuiltIn,
                blockOrder = blockOrder,
                hiddenBlocks = hiddenBlocks,
                chainOrientation = chainOrientation,
                chainHeightDp = chainHeightDp,
                visualizerHeightDp = visualizerHeightDp,
                monitorMode = monitorMode,
                uiDensityScale = uiDensityScale,
                cardPaddingDp = cardPaddingDp,
                cornerRadiusDp = cornerRadiusDp,
                showMetersSeparately = showMetersSeparately
            )
        }
    }
}

object LayoutManager {

    val BUILT_IN_PRESETS = listOf(
        CustomLayoutPreset(
            id = "preset_m3_slim",
            name = "Material Design 3 Slim",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 78,
            visualizerHeightDp = 135,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 0.95f,
            cardPaddingDp = 4,
            cornerRadiusDp = 8
        ),
        CustomLayoutPreset(
            id = "preset_m3_oled",
            name = "Material Design 3 OLED",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 86,
            visualizerHeightDp = 155,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 1.0f,
            cardPaddingDp = 6,
            cornerRadiusDp = 12
        ),
        CustomLayoutPreset(
            id = "preset_m3_matte",
            name = "Material Design 3 Fosco",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 88,
            visualizerHeightDp = 155,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 1.0f,
            cardPaddingDp = 8,
            cornerRadiusDp = 14
        ),
        CustomLayoutPreset(
            id = "preset_ios6",
            name = "iOS 6 Skeuomorphic (2012)",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 92,
            visualizerHeightDp = 150,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 1.0f,
            cardPaddingDp = 10,
            cornerRadiusDp = 14
        ),
        CustomLayoutPreset(
            id = "preset_aeroglass",
            name = "Aero Glass (Frosted Blur)",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 92,
            visualizerHeightDp = 150,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 1.0f,
            cardPaddingDp = 10,
            cornerRadiusDp = 14
        ),
        CustomLayoutPreset(
            id = "preset_white_studio",
            name = "Branco (Clean Studio Light)",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 88,
            visualizerHeightDp = 160,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 1.0f,
            cardPaddingDp = 8,
            cornerRadiusDp = 12
        ),
        CustomLayoutPreset(
            id = "preset_dark_oled",
            name = "Dark (OLED Pro Studio)",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 88,
            visualizerHeightDp = 160,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 1.0f,
            cardPaddingDp = 8,
            cornerRadiusDp = 10
        ),
        CustomLayoutPreset(
            id = "preset_default",
            name = "Default Balanced",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 88,
            visualizerHeightDp = 160,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 1.0f,
            cardPaddingDp = 8,
            cornerRadiusDp = 12
        ),
        CustomLayoutPreset(
            id = "preset_vertical_stack",
            name = "Vertical Stack Focus",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 68,
            visualizerHeightDp = 115,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 1.05f,
            cardPaddingDp = 6,
            cornerRadiusDp = 10
        ),
        CustomLayoutPreset(
            id = "preset_scope_focused",
            name = "Scope & Metering Studio",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.HORIZONTAL_ROW,
            chainHeightDp = 76,
            visualizerHeightDp = 235,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 0.95f,
            cardPaddingDp = 6,
            cornerRadiusDp = 10
        ),
        CustomLayoutPreset(
            id = "preset_compact_oled",
            name = "Compact Studio (OLED Pro)",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.SIGNAL_CHAIN,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            hiddenBlocks = setOf(LayoutBlock.HEADER_PROFILE),
            chainOrientation = ChainOrientation.COMPACT_GRID,
            chainHeightDp = 80,
            visualizerHeightDp = 110,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 0.85f,
            cardPaddingDp = 4,
            cornerRadiusDp = 6
        ),
        CustomLayoutPreset(
            id = "preset_side_rack",
            name = "Side Rack Split Studio",
            isBuiltIn = true,
            blockOrder = listOf(
                LayoutBlock.HEADER_PROFILE,
                LayoutBlock.DSP_CONTROLS,
                LayoutBlock.REALTIME_MONITOR,
                LayoutBlock.TRANSPORT_DOCK
            ),
            chainOrientation = ChainOrientation.VERTICAL_SIDEBAR,
            chainHeightDp = 88,
            visualizerHeightDp = 135,
            monitorMode = MonitorMode.COMBINED,
            uiDensityScale = 0.95f,
            cardPaddingDp = 6,
            cornerRadiusDp = 10
        )
    )

    // Active Layout State
    var activePreset by mutableStateOf(BUILT_IN_PRESETS[0])
    var isEditorModeActive by mutableStateOf(false)
    val customPresets = mutableStateListOf<CustomLayoutPreset>()

    fun loadLayoutPreferences(context: Context) {
        try {
            val prefs = context.getSharedPreferences("dsp_layout_prefs", Context.MODE_PRIVATE)
            
            // Load custom presets list
            customPresets.clear()
            val customPresetsJsonStr = prefs.getString("user_custom_presets", null)
            if (!customPresetsJsonStr.isNullOrEmpty()) {
                val jsonArr = JSONArray(customPresetsJsonStr)
                for (i in 0 until jsonArr.length()) {
                    try {
                        val obj = jsonArr.getJSONObject(i)
                        customPresets.add(CustomLayoutPreset.fromJson(obj))
                    } catch (e: Exception) {}
                }
            }

            // Load active preset
            val activePresetJsonStr = prefs.getString("active_layout_preset", null)
            if (!activePresetJsonStr.isNullOrEmpty()) {
                activePreset = CustomLayoutPreset.fromJson(JSONObject(activePresetJsonStr))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun saveLayoutPreferences(context: Context) {
        try {
            val prefs = context.getSharedPreferences("dsp_layout_prefs", Context.MODE_PRIVATE)
            val customArr = JSONArray()
            customPresets.forEach { customArr.put(it.toJson()) }

            prefs.edit()
                .putString("active_layout_preset", activePreset.toJson().toString())
                .putString("user_custom_presets", customArr.toString())
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun applyPreset(preset: CustomLayoutPreset, context: Context) {
        activePreset = preset
        saveLayoutPreferences(context)
    }

    fun resetToDefault(context: Context) {
        activePreset = BUILT_IN_PRESETS[0]
        saveLayoutPreferences(context)
    }

    fun saveCurrentAsNewPreset(name: String, context: Context): CustomLayoutPreset {
        val newPreset = activePreset.copy(
            id = "custom_${System.currentTimeMillis()}",
            name = name.ifBlank { "Custom ${customPresets.size + 1}" },
            isBuiltIn = false
        )
        customPresets.add(newPreset)
        activePreset = newPreset
        saveLayoutPreferences(context)
        return newPreset
    }

    fun deleteCustomPreset(presetId: String, context: Context) {
        customPresets.removeAll { it.id == presetId }
        if (activePreset.id == presetId) {
            activePreset = BUILT_IN_PRESETS[0]
        }
        saveLayoutPreferences(context)
    }

    fun moveBlockUp(block: LayoutBlock, context: Context) {
        val currentList = activePreset.blockOrder.toMutableList()
        val index = currentList.indexOf(block)
        if (index > 0) {
            val item = currentList.removeAt(index)
            currentList.add(index - 1, item)
            activePreset = activePreset.copy(blockOrder = currentList)
            saveLayoutPreferences(context)
        }
    }

    fun moveBlockDown(block: LayoutBlock, context: Context) {
        val currentList = activePreset.blockOrder.toMutableList()
        val index = currentList.indexOf(block)
        if (index >= 0 && index < currentList.size - 1) {
            val item = currentList.removeAt(index)
            currentList.add(index + 1, item)
            activePreset = activePreset.copy(blockOrder = currentList)
            saveLayoutPreferences(context)
        }
    }

    fun toggleBlockVisibility(block: LayoutBlock, context: Context) {
        val currentHidden = activePreset.hiddenBlocks.toMutableSet()
        if (currentHidden.contains(block)) {
            currentHidden.remove(block)
        } else {
            // Do not allow hiding all blocks
            if (activePreset.blockOrder.size - currentHidden.size > 1) {
                currentHidden.add(block)
            }
        }
        activePreset = activePreset.copy(hiddenBlocks = currentHidden)
        saveLayoutPreferences(context)
    }

    fun setChainOrientation(orientation: ChainOrientation, context: Context) {
        val newOrder = activePreset.blockOrder.toMutableList()
        if (orientation == ChainOrientation.VERTICAL_SIDEBAR) {
            // When vertical sidebar is chosen, remove SIGNAL_CHAIN from vertical main stack if present
            newOrder.remove(LayoutBlock.SIGNAL_CHAIN)
        } else {
            if (!newOrder.contains(LayoutBlock.SIGNAL_CHAIN)) {
                newOrder.add(0, LayoutBlock.SIGNAL_CHAIN)
            }
        }
        activePreset = activePreset.copy(chainOrientation = orientation, blockOrder = newOrder)
        saveLayoutPreferences(context)
    }

    fun setVisualizerHeight(heightDp: Int, context: Context) {
        activePreset = activePreset.copy(visualizerHeightDp = heightDp.coerceIn(70, 360))
        saveLayoutPreferences(context)
    }

    fun setChainHeight(heightDp: Int, context: Context) {
        activePreset = activePreset.copy(chainHeightDp = heightDp.coerceIn(56, 160))
        saveLayoutPreferences(context)
    }

    fun setMonitorMode(mode: MonitorMode, context: Context) {
        activePreset = activePreset.copy(monitorMode = mode)
        saveLayoutPreferences(context)
    }

    fun setUiDensityScale(scale: Float, context: Context) {
        activePreset = activePreset.copy(uiDensityScale = scale.coerceIn(0.45f, 1.40f))
        saveLayoutPreferences(context)
    }

    fun setCardPadding(paddingDp: Int, context: Context) {
        activePreset = activePreset.copy(cardPaddingDp = paddingDp.coerceIn(2, 20))
        saveLayoutPreferences(context)
    }

    fun setCornerRadius(radiusDp: Int, context: Context) {
        activePreset = activePreset.copy(cornerRadiusDp = radiusDp.coerceIn(2, 24))
        saveLayoutPreferences(context)
    }

    fun setShowMetersSeparately(show: Boolean, context: Context) {
        val newOrder = activePreset.blockOrder.toMutableList()
        if (show && !newOrder.contains(LayoutBlock.METERING_BAR)) {
            val monitorIdx = newOrder.indexOf(LayoutBlock.REALTIME_MONITOR)
            if (monitorIdx != -1) {
                newOrder.add(monitorIdx + 1, LayoutBlock.METERING_BAR)
            } else {
                newOrder.add(LayoutBlock.METERING_BAR)
            }
        } else if (!show) {
            newOrder.remove(LayoutBlock.METERING_BAR)
        }
        activePreset = activePreset.copy(showMetersSeparately = show, blockOrder = newOrder)
        saveLayoutPreferences(context)
    }
}
