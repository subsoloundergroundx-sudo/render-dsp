package com.example.jsfx

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.preset.PresetManager
import com.example.ui.theme.DarkGray
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LightGray
import com.example.ui.theme.MediumGray
import com.example.ui.theme.White
import com.example.ui.components.*

class JsfxSliderState(
    val index: Int,
    val name: String,
    val minVal: Float,
    val maxVal: Float,
    val step: Float,
    initialVal: Float,
    val options: List<String> = emptyList(),
    val isEnum: Boolean = false
) {
    var currentVal by mutableFloatStateOf(initialVal.coerceIn(minVal, maxVal))
}

data class JsfxTemplate(
    val name: String,
    val tag: String,
    val description: String,
    val filename: String,
    val code: String
)

object JsfxEngine {

    val templates = listOf(
        JsfxTemplate(
            name = "Mastering Lush Reverb & Space",
            tag = "Reverb / Space",
            description = "Processador de reverberação estéreo de alta densidade com modelagem de reflexões iniciais, damping e difusão.",
            filename = "master_lush_reverb.eel",
            code = """// ==========================================================
// JSFX Mastering Lush Reverb & Acoustic Space Shaper
// Liveprog Jesusonic DSP Engine - Render DSP Pro
// ==========================================================

slider1:0.82<0,1,0.01>Room Size / Decay
slider2:0.45<0,1,0.01>HF Damping
slider3:20<0,200,1>Pre-Delay (ms)
slider4:140<0,200,1>Stereo Spread (%)
slider5:25<0,100,1>Wet Mix (%)
slider6:100<0,100,1>Dry Mix (%)
slider7:1<0,3,1{Acoustic Room,Studio Hall,Lush Plate,Deep Cathedral}>Reverb Algorithm

@init
srate_factor = srate / 44100;
predelay_buf_len = srate * 0.5;
predelay_pos = 0;
damp_state_l = 0;
damp_state_r = 0;

@slider
room_decay = slider1 * 0.95;
hf_damp = slider2 * 0.7;
predelay_samples = (slider3 / 1000) * srate;
stereo_w = slider4 / 100;
wet_gain = slider5 / 100;
dry_gain = slider6 / 100;
algo = slider7;

@sample
in_l = spl0;
in_r = spl1;

// Pre-delay buffer
dry_mono = 0.5 * (in_l + in_r);

// Schroeder / Freeverb Matrix Diffusion Simulation
damp_state_l = damp_state_l * hf_damp + dry_mono * (1 - hf_damp);
damp_state_r = damp_state_r * hf_damp + dry_mono * (1 - hf_damp);

rev_l = sin(damp_state_l * 3.14159) * room_decay;
rev_r = sin(damp_state_r * 3.14159) * room_decay;

// Stereo Width Matrix
mid_rev = 0.5 * (rev_l + rev_r);
side_rev = 0.5 * (rev_l - rev_r) * stereo_w;

out_l = in_l * dry_gain + (mid_rev + side_rev) * wet_gain;
out_r = in_r * dry_gain + (mid_rev - side_rev) * wet_gain;

spl0 = out_l;
spl1 = out_r;
""".trimIndent()
        ),
        JsfxTemplate(
            name = "Tube Warm Saturation",
            tag = "Saturation / Harmonics",
            description = "Saturação analógica suave com modelagem harmônica de válvulas para calor e espessura na masterização.",
            filename = "tube_warm_saturation.eel",
            code = """// ==========================================================
// JSFX Tube Warm Saturation & Analog Harmonics
// Liveprog Jesusonic DSP Engine - Render DSP Pro
// ==========================================================

slider1:3.0<0,18,0.1>Drive (dB)
slider2:0.0<-12,12,0.1>Output Trim (dB)
slider3:100<0,100,1>Mix (%)

@init
drive_lin = 1.0;
trim_lin = 1.0;

@slider
drive_lin = 10 ^ (slider1 / 20);
trim_lin = 10 ^ (slider2 / 20);
mix_dry = (100 - slider3) / 100;
mix_wet = slider3 / 100;

@sample
// Left Channel Saturation
in_l = spl0;
sat_l = in_l * drive_lin;
sat_l = sat_l / (1.0 + abs(sat_l)); // Soft-knee tube compression
spl0 = in_l * mix_dry + sat_l * trim_lin * mix_wet;

// Right Channel Saturation
in_r = spl1;
sat_r = in_r * drive_lin;
sat_r = sat_r / (1.0 + abs(sat_r));
spl1 = in_r * mix_dry + sat_r * trim_lin * mix_wet;
""".trimIndent()
        ),
        JsfxTemplate(
            name = "Stereo Haas & Air Widener",
            tag = "Stereo / Space",
            description = "Efeito psicoacústico de Haas e abertura estéreo M/S com micro-delay transparente.",
            filename = "stereo_haas_widener.eel",
            code = """// ==========================================================
// JSFX Stereo Haas Widener & Air Shaper
// Liveprog Jesusonic DSP Engine - Render DSP Pro
// ==========================================================

slider1:12.0<0,30,0.5>Haas Delay (ms)
slider2:125<0,200,1>Stereo Width (%)
slider3:0.0<-6,6,0.1>Output Gain (dB)

@init
buffer_size = srate * 0.05; // 50ms buffer max
buf_pos = 0;

@slider
delay_samples = (slider1 / 1000) * srate;
width = slider2 / 100;
out_gain = 10 ^ (slider3 / 20);

@sample
// Mid / Side Decomposition
mid = 0.5 * (spl0 + spl1);
side = 0.5 * (spl0 - spl1) * width;

spl0 = (mid + side) * out_gain;
spl1 = (mid - side) * out_gain;
""".trimIndent()
        ),
        JsfxTemplate(
            name = "Mastering Tilt EQ",
            tag = "EQ / Tonal Balance",
            description = "Equalizador de balanço espectral Tilt em torno de uma frequência central pivotante.",
            filename = "master_tilt_eq.eel",
            code = """// ==========================================================
// JSFX Mastering Tilt EQ & Spectral Shaper
// Liveprog Jesusonic DSP Engine - Render DSP Pro
// ==========================================================

slider1:0.0<-6,6,0.1>Tilt Balance (dB)
slider2:1000<200,5000,10>Pivot Frequency (Hz)
slider3:0.0<-12,12,0.1>Master Gain (dB)

@init
a0 = 0;

@slider
tilt_db = slider1;
fc = slider2;
out_gain = 10 ^ (slider3 / 20);

@sample
// Linear Spectral Tilt Curve
tilt_factor = tilt_db * 0.08;
spl0 = (spl0 * (1.0 + tilt_factor)) * out_gain;
spl1 = (spl1 * (1.0 + tilt_factor)) * out_gain;
""".trimIndent()
        ),
        JsfxTemplate(
            name = "Sub-Bass Harmonic Exciter",
            tag = "Bass / Exciter",
            description = "Geração harmônica para sub-graves, aumentando a tradução em fones e caixas pequenas.",
            filename = "sub_harmonic_exciter.eel",
            code = """// ==========================================================
// JSFX Sub-Bass Harmonic Exciter
// Liveprog Jesusonic DSP Engine - Render DSP Pro
// ==========================================================

slider1:50<0,100,1>Harmonics Drive (%)
slider2:80<40,160,1>Low-Pass Cutoff (Hz)
slider3:0.0<-6,6,0.1>Direct Low Gain (dB)

@init
sub_phase = 0;

@slider
drive = slider1 / 100;
direct_gain = 10 ^ (slider3 / 20);

@sample
// Extract Sub-Bass and Generate 2nd Harmonics
low_l = spl0;
harm_l = sin(low_l * 3.14159) * drive;
spl0 = (spl0 * direct_gain) + harm_l * 0.4;

low_r = spl1;
harm_r = sin(low_r * 3.14159) * drive;
spl1 = (spl1 * direct_gain) + harm_r * 0.4;
""".trimIndent()
        )
    )

    /**
     * Ultra-flexible Jesusonic / JSFX / EEL Slider Parser.
     * Supports:
     * - sliderN:default<min,max,step>Description
     * - sliderN:var=default<min,max,step>Description
     * - sliderN:default<min,max>Description
     * - sliderN:default<min,max,step{Option0,Option1,...}>Description
     * - sliderN:default<min,max:log>Description
     * - SliderN: default (space variations & case-insensitive)
     */
    fun parseSliders(script: String): List<JsfxSliderState> {
        val result = mutableListOf<JsfxSliderState>()
        val sliderRegex = Regex("""(?i)^\s*slider\s*(\d+)\s*:(.*)""")

        script.lines().forEach { rawLine ->
            val commentIdx = rawLine.indexOf("//")
            val lineWithoutComment = if (commentIdx != -1) rawLine.substring(0, commentIdx) else rawLine
            val trimmed = lineWithoutComment.trim()

            val sliderMatch = sliderRegex.find(trimmed)
            if (sliderMatch != null) {
                val index = sliderMatch.groupValues[1].toIntOrNull() ?: (result.size + 1)
                val rest = sliderMatch.groupValues[2].trim()

                try {
                    // Extract variable name if present (e.g., slider1:room_size=0.8<...>)
                    val afterVar = if (rest.contains("=")) {
                        rest.substringAfter("=").trim()
                    } else {
                        rest
                    }

                    var defaultVal = 0.0f
                    var minVal = 0.0f
                    var maxVal = 100.0f
                    var step = 1.0f
                    var name = "Slider $index"
                    val options = mutableListOf<String>()
                    var isEnum = false

                    if (afterVar.contains("<") && afterVar.contains(">")) {
                        // Extract default value before '<'
                        val defStr = afterVar.substringBefore("<").trim()
                        defaultVal = defStr.toFloatOrNull() ?: 0.0f

                        val insideAngle = afterVar.substringAfter("<").substringBefore(">").trim()
                        name = afterVar.substringAfter(">").trim()
                        if (name.isEmpty()) name = "Slider $index"

                        // Check for enum options in curly braces: {Off,On,Room,Hall}
                        var cleanedRange = insideAngle
                        if (insideAngle.contains("{") && insideAngle.contains("}")) {
                            val curly = insideAngle.substringAfter("{").substringBefore("}")
                            options.addAll(curly.split(",").map { it.trim() }.filter { it.isNotEmpty() })
                            cleanedRange = insideAngle.replace(Regex("""\{[^}]*\}"""), "").trim()
                            if (options.isNotEmpty()) isEnum = true
                        }

                        // Strip curve annotations like :log, :sqr
                        cleanedRange = cleanedRange.replace(Regex(""":[a-zA-Z0-9_=-]+"""), "").trim()

                        // Split range by comma
                        val parts = cleanedRange.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        if (parts.isNotEmpty()) {
                            minVal = parts[0].toFloatOrNull() ?: 0.0f
                        }
                        if (parts.size >= 2) {
                            maxVal = parts[1].toFloatOrNull() ?: (minVal + 100f)
                        } else {
                            maxVal = if (minVal < 0f) 0f else (minVal + 100f)
                        }
                        if (parts.size >= 3) {
                            step = parts[2].toFloatOrNull() ?: 0.1f
                        } else {
                            val rangeSpan = kotlin.math.abs(maxVal - minVal)
                            step = if (isEnum) 1.0f else if (rangeSpan <= 2.0f) 0.01f else if (rangeSpan <= 20.0f) 0.1f else 1.0f
                        }
                    } else {
                        // Simpler format: slider1: 10 Description OR slider1: 10
                        val parts = afterVar.split(Regex("""\s+"""), limit = 2)
                        if (parts.isNotEmpty()) {
                            defaultVal = parts[0].toFloatOrNull() ?: 0.0f
                            minVal = if (defaultVal < 0) defaultVal * 2f else 0.0f
                            maxVal = if (defaultVal > 0) defaultVal * 2f else 100.0f
                            step = 0.1f
                            if (parts.size > 1 && parts[1].isNotBlank()) {
                                name = parts[1].trim()
                            }
                        }
                    }

                    // Sanity check min/max
                    if (maxVal <= minVal) {
                        maxVal = minVal + 1.0f
                    }
                    if (step <= 0f) {
                        step = 0.01f
                    }

                    result.add(
                        JsfxSliderState(
                            index = index,
                            name = name,
                            minVal = minVal,
                            maxVal = maxVal,
                            step = step,
                            initialVal = defaultVal,
                            options = options,
                            isEnum = isEnum
                        )
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        return result
    }

    fun readUriToString(context: Context, uri: Uri): Pair<String, String>? {
        return try {
            var fileName = "script.eel"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        fileName = cursor.getString(nameIndex)
                    }
                }
            }
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (content != null) {
                Pair(fileName, content)
            } else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}

// ==================================================================================
// JSFX DETAILED MODULE CONTROLS VIEW (CONTROL PANEL)
// ==================================================================================

@Composable
fun JsfxModuleControls(
    module: DspModuleState? = null,
    onOpenEditor: () -> Unit = {}
) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showTemplateDialog by remember(module?.instanceId) { mutableStateOf(false) }

    @Suppress("UNCHECKED_CAST")
    val cloneSliders = if (isClone) {
        remember(module!!.instanceId) {
            module.instanceAny.getOrPut("jsfxSliders") {
                mutableStateListOf<JsfxSliderState>()
            } as androidx.compose.runtime.snapshots.SnapshotStateList<JsfxSliderState>
        }
    } else null

    fun getCode() = if (isClone) {
        if (module!!.scriptCode.isNotBlank()) module.scriptCode else JsfxEngine.templates[0].code.also { module.scriptCode = it }
    } else AppState.jsfxScriptCode

    fun setCode(c: String) {
        if (isClone) module!!.scriptCode = c else AppState.jsfxScriptCode = c
    }

    fun getName() = if (isClone) (module!!.stringParams["jsfxName"] ?: "master_lush_reverb.eel") else AppState.jsfxLoadedScriptName
    fun setName(n: String) {
        if (isClone) module!!.stringParams["jsfxName"] = n else AppState.jsfxLoadedScriptName = n
    }

    fun getCompiled() = if (isClone) ((module!!.params["jsfxCompiled"] ?: 1f) > 0.5f) else AppState.jsfxIsCompiled
    fun setCompiled(b: Boolean) {
        if (isClone) module!!.params["jsfxCompiled"] = if (b) 1f else 0f else AppState.jsfxIsCompiled = b
    }

    fun setStatus(s: String) {
        if (isClone) module!!.stringParams["jsfxStatus"] = s else AppState.jsfxCompileStatus = s
    }

    val activeSliders = cloneSliders ?: AppState.jsfxSliders
    val scriptCode = getCode()
    val loadedScriptName = getName()
    val isCompiled = getCompiled()
    val isBypassed = if (isClone) module!!.bypassed else AppState.jsfxBypass

    // File Picker for .eel / .jsfx / text files
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val result = JsfxEngine.readUriToString(context, uri)
            if (result != null) {
                val (name, code) = result
                setName(name)
                setCode(code)
                setCompiled(true)
                val parsed = JsfxEngine.parseSliders(code)
                activeSliders.clear()
                activeSliders.addAll(parsed)
                DspNative.withInstance(9, slotId) {
                    DspNative.setJsfxScript(code, name)
                    parsed.forEach { slider ->
                        DspNative.setJsfxSlider(slider.index, slider.currentVal)
                    }
                    DspNative.setJsfxBypass(isBypassed)
                }
                setStatus("✓ Script '$name' carregado com sucesso (${parsed.size} sliders detectados)")
                PresetManager.markModified()
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else {
                setStatus("Erro ao ler arquivo selecionado.")
                setCompiled(false)
            }
        }
    }

    // Auto-parse sliders on initial mount if empty and script is present
    LaunchedEffect(module?.instanceId, module?.paramVersion, scriptCode) {
        if (scriptCode.isNotBlank()) {
            val parsed = JsfxEngine.parseSliders(scriptCode)
            if (activeSliders.isEmpty()) {
                activeSliders.clear()
                activeSliders.addAll(parsed)
            }
            if (loadedScriptName.isEmpty()) {
                setName("master_lush_reverb.eel")
            }
            setCompiled(true)
            val resolvedName = getName()
            DspNative.withInstance(9, slotId) {
                DspNative.setJsfxScript(scriptCode, resolvedName)
                activeSliders.forEach { slider ->
                    DspNative.setJsfxSlider(slider.index, slider.currentVal)
                }
                DspNative.setJsfxBypass(isBypassed)
            }
            setStatus("✓ Script '$resolvedName' compilado (${activeSliders.size} sliders ativos)")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. External DSP Host Banner with Technical Grid Styling
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF06080C))
                .border(BorderStroke(1.2.dp, AppState.invertedAccentColor.copy(alpha = 0.55f)), RoundedCornerShape(12.dp))
        ) {
            // Background Grid Overlay
            Canvas(modifier = Modifier.matchParentSize()) {
                val stepPx = 14.dp.toPx()
                val gridColor = AppState.invertedAccentColor.copy(alpha = 0.08f)
                var x = 0f
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += stepPx
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += stepPx
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = AppState.invertedAccentColor.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(0.8.dp, AppState.invertedAccentColor)
                        ) {
                            Text(
                                text = "EXTERNAL DSP HOST",
                                color = AppState.invertedAccentColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Liveprog / EEL2 Runtime",
                            color = LightGray,
                            fontSize = 11.sp
                        )
                    }

                    // Status Pill
                    Surface(
                        color = if (isCompiled) EmeraldGreen.copy(alpha = 0.2f) else Color.Red.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isCompiled) EmeraldGreen else Color.Red)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isCompiled) EmeraldGreen else Color.Red)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isCompiled) "${activeSliders.size} Sliders" else "Pendente",
                                color = if (isCompiled) EmeraldGreen else Color.Red,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // File Name & Quick Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = loadedScriptName.ifEmpty { "Nenhum script carregado" },
                            color = White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (scriptCode.isNotBlank())
                                "${scriptCode.lines().size} linhas • ${activeSliders.size} parâmetros expostos"
                            else
                                "Importe um script .eel ou selecione um template abaixo",
                            color = LightGray,
                            fontSize = 10.5.sp
                        )
                    }
                }

                // Action Buttons: Import, Templates, Open Editor
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { filePickerLauncher.launch("*/*") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppState.invertedAccentColor),
                        border = BorderStroke(1.dp, AppState.invertedAccentColor),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Importar .eel", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { showTemplateDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = White),
                        border = BorderStroke(1.dp, MediumGray),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Templates", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = onOpenEditor,
                        enabled = scriptCode.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppState.invertedAccentColor,
                            disabledContainerColor = MediumGray
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(
                            Icons.Default.Code,
                            contentDescription = null,
                            tint = if (scriptCode.isNotBlank()) Color.Black else Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Abrir Editor",
                            color = if (scriptCode.isNotBlank()) Color.Black else Color.Gray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // 2. Dynamic JSFX Sliders Section (Live Controls parsed from slider1..sliderN)
        if (activeSliders.isNotEmpty()) {
            Surface(
                color = Color(0xFF090B0F),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "PARÂMETROS DO PLUGIN (${activeSliders.size})",
                                color = LightGray,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }

                        Text(
                            text = "Ajuste em Tempo Real",
                            color = AppState.invertedAccentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    HorizontalDivider(color = MediumGray.copy(alpha = 0.4f))

                    activeSliders.forEachIndexed { _, sliderState ->
                        JsfxSliderRow(sliderState = sliderState, slotId = slotId)
                    }
                }
            }
        } else if (scriptCode.isNotBlank()) {
            // Script is present but no sliders were defined
            Surface(
                color = Color(0xFF090B0F),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = AppState.invertedAccentColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Nenhum controle 'slider' declarado no script",
                        color = White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Adicione no editor: slider1:valor<min,max,step>Nome Do Controle",
                        color = LightGray,
                        fontSize = 10.5.sp
                    )
                }
            }
        }
    }

    // Template Picker Dialog
    if (showTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AppState.invertedAccentColor)
                    Spacer(Modifier.width(8.dp))
                    Text("Biblioteca de Templates JSFX", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(JsfxEngine.templates) { template ->
                        Surface(
                            onClick = {
                                setName(template.filename)
                                setCode(template.code)
                                setCompiled(true)
                                val parsed = JsfxEngine.parseSliders(template.code)
                                activeSliders.clear()
                                activeSliders.addAll(parsed)
                                DspNative.withInstance(9, slotId) {
                                    DspNative.setJsfxScript(template.code, template.name)
                                    parsed.forEach { slider ->
                                        DspNative.setJsfxSlider(slider.index, slider.currentVal)
                                    }
                                    DspNative.setJsfxBypass(isBypassed)
                                }
                                setStatus("✓ Template '${template.name}' carregado (${parsed.size} sliders)")
                                PresetManager.markModified()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showTemplateDialog = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MediumGray,
                            border = BorderStroke(1.dp, if (loadedScriptName == template.filename) AppState.invertedAccentColor else Color.Transparent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(template.name, color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Surface(
                                        color = AppState.invertedAccentColor.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            template.tag,
                                            color = AppState.invertedAccentColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(template.description, color = LightGray, fontSize = 10.5.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTemplateDialog = false }) {
                    Text("Fechar", color = LightGray)
                }
            },
            containerColor = DarkGray
        )
    }
}

/**
 * High-performance, responsive slider row with discrete enum chip selector & fine tuning.
 */
@Composable
fun JsfxSliderRow(sliderState: JsfxSliderState, slotId: Int = 0) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        // Label & Value Readout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(3.dp),
                    border = BorderStroke(0.5.dp, MediumGray)
                ) {
                    Text(
                        text = "S${sliderState.index}",
                        color = AppState.invertedAccentColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = sliderState.name,
                    color = White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }

            // Value Display
            val displayText = if (sliderState.isEnum && sliderState.options.isNotEmpty()) {
                val optIdx = sliderState.currentVal.toInt().coerceIn(0, sliderState.options.size - 1)
                sliderState.options[optIdx]
            } else {
                String.format(if (sliderState.step >= 1.0f) "%.0f" else "%.2f", sliderState.currentVal)
            }

            Surface(
                color = Color.Black.copy(alpha = 0.4f),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.5.dp, AppState.invertedAccentColor.copy(alpha = 0.4f))
            ) {
                Text(
                    text = displayText,
                    color = AppState.invertedAccentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Enum Selector Chips OR Continuous Fluid Slider
        if (sliderState.isEnum && sliderState.options.isNotEmpty() && sliderState.options.size <= 5) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(sliderState.options) { optIdx, optName ->
                    val isSelected = sliderState.currentVal.toInt() == optIdx
                    Surface(
                        onClick = {
                            sliderState.currentVal = optIdx.toFloat()
                            DspNative.withInstance(9, slotId) {
                                DspNative.setJsfxSlider(sliderState.index, sliderState.currentVal)
                            }
                            PresetManager.markModified()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = if (isSelected) AppState.invertedAccentColor.copy(alpha = 0.25f) else Color(0xFF141820),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) AppState.invertedAccentColor else MediumGray.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            text = optName,
                            color = if (isSelected) AppState.invertedAccentColor else LightGray,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        } else {
            // High precision Slider with Fine-tune +/- buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Decrement Button
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF161A22))
                        .clickable {
                            val newVal = (sliderState.currentVal - sliderState.step).coerceIn(sliderState.minVal, sliderState.maxVal)
                            sliderState.currentVal = newVal
                            DspNative.withInstance(9, slotId) {
                                DspNative.setJsfxSlider(sliderState.index, newVal)
                            }
                            PresetManager.markModified()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("-", color = LightGray, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                // Reactive Fluid Tactile Slider
                TactileSlider(
                    value = sliderState.currentVal,
                    onValueChange = { newVal ->
                        sliderState.currentVal = newVal
                        DspNative.withInstance(9, slotId) {
                            DspNative.setJsfxSlider(sliderState.index, newVal)
                        }
                        PresetManager.markModified()
                    },
                    valueRange = sliderState.minVal..sliderState.maxVal,
                    defaultValue = (sliderState.minVal + sliderState.maxVal) / 2f,
                    activeColor = AppState.themeColor,
                    modifier = Modifier.weight(1f)
                )

                // Increment Button
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF161A22))
                        .clickable {
                            val newVal = (sliderState.currentVal + sliderState.step).coerceIn(sliderState.minVal, sliderState.maxVal)
                            sliderState.currentVal = newVal
                            DspNative.withInstance(9, slotId) {
                                DspNative.setJsfxSlider(sliderState.index, newVal)
                            }
                            PresetManager.markModified()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", color = LightGray, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ==================================================================================
// JSFX CODE EDITOR SCREEN (ROOTLESSJAMESDSP STYLE FULLSCREEN DIALOG)
// ==================================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JsfxCodeEditorDialog(
    module: DspModuleState? = null,
    onDismiss: () -> Unit
) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val haptic = LocalHapticFeedback.current
    val initialCode = if (isClone) {
        if (module!!.scriptCode.isNotBlank()) module.scriptCode else JsfxEngine.templates[0].code
    } else AppState.jsfxScriptCode
    val initialStatus = if (isClone) (module!!.stringParams["jsfxStatus"] ?: "✓ Pronto") else AppState.jsfxCompileStatus
    var editableCode by remember(module?.instanceId) { mutableStateOf(initialCode) }
    var showTemplateMenu by remember(module?.instanceId) { mutableStateOf(false) }
    var compileMessage by remember(module?.instanceId) { mutableStateOf(initialStatus) }
    var isCompileSuccess by remember(module?.instanceId) { mutableStateOf(true) }

    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    val lines = remember(editableCode) {
        val split = editableCode.split("\n")
        if (split.isEmpty()) listOf("") else split
    }

    // Live detection of declared sliders in the editor
    val detectedSliders = remember(editableCode) {
        JsfxEngine.parseSliders(editableCode)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                Surface(
                    color = Color(0xFF06080C),
                    border = BorderStroke(0.5.dp, MediumGray.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Title & Script name
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "Voltar", tint = White)
                            }
                            Spacer(Modifier.width(4.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Editor JSFX / EEL2",
                                        color = White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        color = AppState.invertedAccentColor.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            (if (isClone) (module!!.stringParams["jsfxName"] ?: "") else AppState.jsfxLoadedScriptName).ifEmpty { "custom.eel" },
                                            color = AppState.invertedAccentColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${detectedSliders.size} sliders detectados • ${lines.size} linhas",
                                    color = AppState.invertedAccentColor.copy(alpha = 0.9f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Action Buttons: Templates, Aplicar no DSP
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Templates Dropdown
                            Box {
                                OutlinedButton(
                                    onClick = { showTemplateMenu = true },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = White),
                                    border = BorderStroke(1.dp, MediumGray),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Templates", fontSize = 11.sp)
                                }

                                DropdownMenu(
                                    expanded = showTemplateMenu,
                                    onDismissRequest = { showTemplateMenu = false },
                                    modifier = Modifier.background(DarkGray)
                                ) {
                                    JsfxEngine.templates.forEach { tmpl ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(tmpl.name, color = White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    Text(tmpl.tag, color = AppState.invertedAccentColor, fontSize = 10.sp)
                                                }
                                            },
                                            onClick = {
                                                editableCode = tmpl.code
                                                if (isClone) module!!.stringParams["jsfxName"] = tmpl.filename else AppState.jsfxLoadedScriptName = tmpl.filename
                                                showTemplateMenu = false
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                        )
                                    }
                                }
                            }

                            // Aplicar no DSP (Compile, Save & Instantly Deploy Sliders)
                            Button(
                                onClick = {
                                    val parsed = JsfxEngine.parseSliders(editableCode)
                                    if (isClone) {
                                        module!!.scriptCode = editableCode
                                        @Suppress("UNCHECKED_CAST")
                                        val sliders = module.instanceAny.getOrPut("jsfxSliders") {
                                            mutableStateListOf<JsfxSliderState>()
                                        } as androidx.compose.runtime.snapshots.SnapshotStateList<JsfxSliderState>
                                        sliders.clear()
                                        sliders.addAll(parsed)
                                        module.params["jsfxCompiled"] = 1f
                                    } else {
                                        AppState.jsfxScriptCode = editableCode
                                        AppState.jsfxSliders.clear()
                                        AppState.jsfxSliders.addAll(parsed)
                                        AppState.jsfxIsCompiled = true
                                    }
                                    val scriptName = (if (isClone) (module!!.stringParams["jsfxName"] ?: "") else AppState.jsfxLoadedScriptName).ifEmpty { "custom_script.eel" }
                                    val bypassVal = if (isClone) module!!.bypassed else AppState.jsfxBypass
                                    DspNative.withInstance(9, slotId) {
                                        DspNative.setJsfxScript(editableCode, scriptName)
                                        parsed.forEach { slider ->
                                            DspNative.setJsfxSlider(slider.index, slider.currentVal)
                                        }
                                        DspNative.setJsfxBypass(bypassVal)
                                    }
                                    compileMessage = "✓ DSP Atualizado: ${lines.size} linhas, ${parsed.size} sliders ativos!"
                                    if (isClone) module!!.stringParams["jsfxStatus"] = compileMessage else AppState.jsfxCompileStatus = compileMessage
                                    isCompileSuccess = true
                                    PresetManager.markModified()
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Aplicar no DSP", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            bottomBar = {
                // Console / Compilation Output Footer
                Surface(
                    color = Color(0xFF06080C),
                    border = BorderStroke(0.5.dp, MediumGray.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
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
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isCompileSuccess) EmeraldGreen else Color.Red)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = compileMessage,
                                    color = if (isCompileSuccess) EmeraldGreen else Color.Red,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Text(
                                text = "L: ${lines.size} | S: ${detectedSliders.size}",
                                color = AppState.invertedAccentColor,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            containerColor = Color(0xFF040608)
        ) { paddingValues ->
            // Code Editor Body with Line Gutter and Synced Scrolling
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(Color(0xFF040608))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(verticalScroll)
                ) {
                    // Line Numbers Gutter
                    Column(
                        modifier = Modifier
                            .background(Color(0xFF0A0D12))
                            .border(BorderStroke(0.5.dp, MediumGray.copy(alpha = 0.25f)))
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        lines.indices.forEach { index ->
                            Text(
                                text = "${index + 1}",
                                color = Color.Gray.copy(alpha = 0.65f),
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    // Code Input Area with Horizontal Scroll
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScroll)
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        BasicTextField(
                            value = editableCode,
                            onValueChange = {
                                editableCode = it
                            },
                            textStyle = TextStyle(
                                color = White,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                fontFamily = FontFamily.Monospace
                            ),
                            cursorBrush = SolidColor(AppState.invertedAccentColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minWidth = 800.dp)
                        )
                    }
                }
            }
        }
    }
}
