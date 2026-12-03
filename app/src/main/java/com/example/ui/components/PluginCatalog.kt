package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AppState

/**
 * Functional categories for native DSP mastering plugins
 */
enum class PluginCategory(
    val displayName: String,
    val shortName: String,
    val icon: ImageVector,
    val accentColor: Color,
    val description: String
) {
    DYNAMICS(
        displayName = "Dynamics",
        shortName = "Dynamics",
        icon = Icons.Default.BarChart,
        accentColor = Color(0xFFEF4444),
        description = "Compressors, Limiters, Clippers, Transients"
    ),
    EQ_FILTER(
        displayName = "EQ & Filter",
        shortName = "EQ & Filter",
        icon = Icons.Default.GraphicEq,
        accentColor = Color(0xFF38BDF8),
        description = "Graphic EQ, Parametric EQ, Dynamic Resonance Suppression"
    ),
    SPATIAL_UTILITY(
        displayName = "Spatial & Utility",
        shortName = "Spatial & Utility",
        icon = Icons.Default.SurroundSound,
        accentColor = Color(0xFFF59E0B),
        description = "Stereo Width, Saturators, Utility/Gain, Script Engine"
    )
}

/**
 * Metadata descriptor for each native DSP plugin in Render DSP Pro
 */
data class PluginDescriptor(
    val id: Int,
    val name: String,
    val shortCode: String,
    val category: PluginCategory,
    val subtitle: String,
    val description: String,
    val icon: ImageVector,
    val badge: String,
    val features: List<String>
)

object PluginCatalog {

    val allPlugins: List<PluginDescriptor> = listOf(
        // === DYNAMICS CATEGORY ===
        PluginDescriptor(
            id = 1,
            name = "RComp (Opto/VCA)",
            shortCode = "RCOMP",
            category = PluginCategory.DYNAMICS,
            subtitle = "Mastering Bus Compressor",
            description = "Studio mastering compressor with Opto and VCA style envelope detection, smooth auto-makeup gain, and precision threshold control.",
            icon = Icons.Default.BarChart,
            badge = "OPTO/VCA",
            features = listOf("Envelope Detection", "Auto Makeup", "Low Latency")
        ),
        PluginDescriptor(
            id = 8,
            name = "MB Dynamics (Pro-MB)",
            shortCode = "MB-DYN",
            category = PluginCategory.DYNAMICS,
            subtitle = "3-Band Multiband Dynamics",
            description = "FabFilter Pro-MB style 3-band compressor & expander with Linkwitz-Riley 4th order / Linear Phase crossovers, per-band lookahead, and solo/mute audition.",
            icon = Icons.Default.Tune,
            badge = "3-BAND PRO",
            features = listOf("3-Band Split", "Compress/Expand", "Lookahead")
        ),
        PluginDescriptor(
            id = 2,
            name = "Free Clipper",
            shortCode = "CLIP",
            category = PluginCategory.DYNAMICS,
            subtitle = "Mastering Soft/Hard Clipper",
            description = "High-precision wave clipper featuring hard and soft saturation curves, ceiling protection, and harmonic drive for competitive loudness.",
            icon = Icons.Default.Sensors,
            badge = "CLIPPER",
            features = listOf("Hard/Soft Curves", "Mix Blend", "True Ceiling")
        ),
        PluginDescriptor(
            id = 5,
            name = "MB Exciter / Transients",
            shortCode = "TRANSIENT",
            category = PluginCategory.DYNAMICS,
            subtitle = "3-Band Transient Sculptor",
            description = "3-band envelope shaper to dial in punch, snap, and sustain across adjustable low-mid and mid-high crossover frequencies.",
            icon = Icons.Rounded.Analytics,
            badge = "TRANSIENT",
            features = listOf("Attack & Punch", "Sustain Shaper", "3-Band Split")
        ),

        // === EQ & FILTER CATEGORY ===
        PluginDescriptor(
            id = 0,
            name = "Tonal EQ (M/S)",
            shortCode = "EQ-MS",
            category = PluginCategory.EQ_FILTER,
            subtitle = "5-Band Mid/Side Parametric EQ",
            description = "5-band mastering equalizer with independent Mid (center) and Side (stereo) channel sculpting, high-resolution Bell/Shelf filters.",
            icon = Icons.Default.GraphicEq,
            badge = "MID/SIDE",
            features = listOf("5-Band M/S", "Independent Channels", "Linear Response")
        ),
        PluginDescriptor(
            id = 7,
            name = "FFT X Suppressor",
            shortCode = "FFTX",
            category = PluginCategory.EQ_FILTER,
            subtitle = "Dynamic Spectral Suppressor",
            description = "Real-time FFT dynamic resonance and harshness suppressor. Automatically identifies and tames piercing peaks and acoustic room modes.",
            icon = Icons.Default.GraphicEq,
            badge = "SPECTRAL",
            features = listOf("Adaptive FFT", "Harshness Tamer", "Oversampling")
        ),

        // === SPATIAL & UTILITY CATEGORY ===
        PluginDescriptor(
            id = 6,
            name = "Stereo Imager",
            shortCode = "IMAGER",
            category = PluginCategory.SPATIAL_UTILITY,
            subtitle = "3-Band Stereo Width & Monomaker",
            description = "Multiband stereo expander and mono-maker utility. Tightens low-end frequencies into rock-solid mono while creating wide, immersive highs.",
            icon = Icons.Default.SurroundSound,
            badge = "IMAGER",
            features = listOf("3-Band Width", "Bass Mono Maker", "Phase Safe")
        ),
        PluginDescriptor(
            id = 10,
            name = "Transient Stereo Enhancer",
            shortCode = "TSE",
            category = PluginCategory.SPATIAL_UTILITY,
            subtitle = "M/S Dynamic Transient Widener",
            description = "Frequency-band transient envelope detection with peak-driven Mid/Side stereo widening and real-time phase correlation safety net to prevent mono cancellation.",
            icon = Icons.Default.SurroundSound,
            badge = "TRANSIENT M/S",
            features = listOf("3-Band Transient Split", "Peak-Only Widening", "Phase Coherence Guard")
        ),
        PluginDescriptor(
            id = 4,
            name = "Smart Inflator",
            shortCode = "INFLATOR",
            category = PluginCategory.SPATIAL_UTILITY,
            subtitle = "Tube Saturator & Maximizer",
            description = "Legendary Oxford-style tube and harmonic inflator. Increases apparent loudness, warmth, and density without sacrificing dynamic headroom.",
            icon = Icons.Default.ElectricBolt,
            badge = "INFLATOR",
            features = listOf("Tube Saturation", "Curve Control", "Auto-Gain")
        ),
        PluginDescriptor(
            id = 9,
            name = "JSFX Script Engine",
            shortCode = "JSFX",
            category = PluginCategory.SPATIAL_UTILITY,
            subtitle = "Programmable DSP Script Runner",
            description = "Live Jesusonic / EEL2 DSP script engine. Load, edit, or program custom tube saturation, filters, and audio algorithms in real time.",
            icon = Icons.Default.Code,
            badge = "EEL2 SCRIPT",
            features = listOf("Custom Code", "Real-Time DSP", "Live Sliders")
        ),
        PluginDescriptor(
            id = 11,
            name = "Montarbo DSP Pro",
            shortCode = "MONTARBO",
            category = PluginCategory.DYNAMICS,
            subtitle = "Linear Phase 3-Band Lo-Fi & Limiter",
            description = "3-Band Linear Phase Crossover with independent per-band saturation (404F analog emulation on highs), granular texture, crunch thickening, and lookahead master peak limiter.",
            icon = Icons.Default.Tune,
            badge = "MONTARBO DSP",
            features = listOf("Linear Phase", "404F Saturation", "Granular FX", "Crunch", "Peak Limiter")
        ),
        PluginDescriptor(
            id = 12,
            name = "IR Convolver",
            shortCode = "IR-CONV",
            category = PluginCategory.SPATIAL_UTILITY,
            subtitle = "James DSP Two-Stage FFT Convolver",
            description = "Convolver partitioned em dois estágios do James DSP (1x1 Mono, 1x2 Stereo e 2x2 / 2x4x2 True Stereo). Importa .wav e .irs com reamostragem automática via libsamplerate.",
            icon = Icons.Default.SurroundSound,
            badge = "TWO-STAGE FFT",
            features = listOf("Two-Stage FFT", "Mono / Stereo / True Stereo", "WAV & IRS Import", "libsamplerate SRC")
        ),
        PluginDescriptor(
            id = 13,
            name = "V3 spectral",
            shortCode = "V3 SPECTRAL",
            category = PluginCategory.DYNAMICS,
            subtitle = "Prismatic Spectral Dynamics Processor",
            description = "Prismatic multiband FFT dynamic processor with target spectrum mapping, inspired by DSM V3. Features offline WAV/MP3/FLAC target profiling, live sidechain capture, interactive touch curve sculpting, logarithmic FFT visualizer, and peak guard limiter.",
            icon = Icons.Default.GraphicEq,
            badge = "V3 SPECTRAL",
            features = listOf("Target Profile Match", "WAV/FLAC Import", "Compress/Expand/Freeze", "Peak Guard Limiter")
        ),
        PluginDescriptor(
            id = 15,
            name = "Neural Transient Texture",
            shortCode = "NEURAL TRANSIENT",
            category = PluginCategory.DYNAMICS,
            subtitle = "AI Spectral Transient Intelligence",
            description = "AI Assisted Spectral Transient Processor with adaptive neural decision engine. Detects, predicts, enhances, softens, textures, and saturates individual transient events. Features 8-stage transient detection & classification, 4-mode DSP (Soft, Punch, Texture, Saturate), touch-responsive interactive spectral targeting, lookahead anticipation buffer, and limiter safeguard.",
            icon = Icons.Default.Bolt,
            badge = "AI TRANSIENT",
            features = listOf("Neural Decision Engine", "Punch & Soften Modes", "Transient Micro-Texture", "7 Saturation Models", "Interactive Spectral Targeting", "Lookahead Buffer")
        ),
        PluginDescriptor(
            id = 16,
            name = "Spiff Texture",
            shortCode = "SPIFF TEXTURE",
            category = PluginCategory.DYNAMICS,
            subtitle = "Processador Espectral de Transientes",
            description = "Processador cirúrgico de transientes espectrais por bandas de frequência. Oferece modos BOOST e CUT, audição DELTA, lookahead, análise adaptativa Smart e reconstrução temporal de alta fidelidade via STFT Overlap-Add.",
            icon = Icons.Default.GraphicEq,
            badge = "SPECTRAL TRANSIENT",
            features = listOf("Modos Boost & Cut", "Modo Audição Delta", "STFT Overlap-Add", "Lookahead Antecipado", "Análise Smart Adaptativa", "Resolução 512 / 8192 FFT")
        ),
        PluginDescriptor(
            id = 17,
            name = "Vulf Compressor",
            shortCode = "VULF COMP",
            category = PluginCategory.DYNAMICS,
            subtitle = "Goodhertz / SP-303 Vinyl Sim DSP",
            description = "Compressor analógico lendário inspirado no Goodhertz Vulf Compressor e no algoritmo Vinyl Sim do Boss SP-303. Apresenta curva extrema de compressão, Crunch de saturação analógica, modulação de pitch duplo Wow & Flutter, gerador dinâmico de ruído de vinil/fita com ducking automático, degradação 12-bit/8-bit DAC Loss, sidechain HPF e oversampling linear.",
            icon = Icons.Default.Album,
            badge = "VULF / SP-303",
            features = listOf("SP-303 Vinyl Sim Curve", "Crunch Saturation", "Wow & Flutter Modulation", "Vinyl/Tape Noise Ducking", "12-bit / 8-bit DAC Loss", "Sidechain HPF", "Dual Mono / Stereo Link")
        ),
        PluginDescriptor(
            id = 18,
            name = "Align",
            shortCode = "ALIGN",
            category = PluginCategory.SPATIAL_UTILITY,
            subtitle = "Stereo Phase Alignment & Coherence DSP",
            description = "Mastering-grade phase alignment and stereo coherence processor. Features smart auto analyze & alignment, 6-band fractional delay & all-pass phase rotation, stereo width preservation, sub-bass phase lock, real-time goniometer vector scope, correlation meter, frequency phase heatmap, and 64-bit 8x oversampled offline rendering.",
            icon = Icons.Default.CompareArrows,
            badge = "ALIGN DSP",
            features = listOf("Smart Auto Alignment", "6-Band Phase & Delay", "Fractional Delay Alignment", "All-Pass Phase Rotation", "Stereo Width Preservation", "Goniometer & Heatmap", "Sub Phase Lock", "64-Bit 8x Oversampling")
        ),
        PluginDescriptor(
            id = 19,
            name = "OTT Multiband",
            shortCode = "OTT",
            category = PluginCategory.DYNAMICS,
            subtitle = "Upward/Downward Multiband Dynamics",
            description = "Classic mobile OTT multiband aggressive upward & downward compressor with Low, Mid, and High crossover bands. Supports responsive Grid and List layouts with compact spacing.",
            icon = Icons.Default.Tune,
            badge = "OTT MULTIBAND",
            features = listOf("Upward Expansion", "Downward Limiting", "3-Band Crossover", "Grid/List Switcher", "Depth & Time Control")
        ),
        PluginDescriptor(
            id = 20,
            name = "TryCompress",
            shortCode = "TRYCOMP",
            category = PluginCategory.DYNAMICS,
            subtitle = "Vintage Tube Compressor & Saturator",
            description = "Compressor analógico valvulado vintage com 4 voicings distintos (A, B, C e RADIO), saturação quente não-linear assimétrica, sidechain HPF de 80Hz, modos de detecção PEAK/RMS, recovery automático dependente de programa e medidor analógico VU de alta precisão.",
            icon = Icons.Default.Speed,
            badge = "TUBE COMP & SAT",
            features = listOf("4 Program Voicings (A/B/C/Radio)", "Asymmetric Tube Saturation", "80Hz Sidechain HPF", "Dynamic Auto Recovery", "Classic Analog VU Needle", "Soft-Knee Gain Computer", "Parallel Dry/Wet Mix")
        ),
        PluginDescriptor(
            id = 21,
            name = "Smart Comp",
            shortCode = "SMARTCOMP",
            category = PluginCategory.DYNAMICS,
            subtitle = "Compressor Musical 100% Automático",
            description = "Compressor inteligente adaptativo sem botões de ataque/release manuais. Detector híbrido Pico + RMS com medição do fator de crista, ataque dinâmico (5..35ms) e release duplo adaptativo. Saturação embutida estilo válvula + fita proporcional à redução de ganho. Sidechain com HPF, LPF, filtro Focus e modos Fullband/Multiband.",
            icon = Icons.Default.GraphicEq,
            badge = "SMART DYNAMICS",
            features = listOf("100% Auto Program Dependent", "Hybrid Peak/RMS Crest Detector", "Adaptive Attack (5-35ms)", "Dual Adaptive Release (60-600ms)", "Valve & Tape Saturation", "Sidechain HPF/LPF/Focus", "Linkwitz-Riley Multiband", "Parallel Mix & Limiter Safeguard")
        ),
        PluginDescriptor(
            id = 22,
            name = "Blom Dynamics",
            shortCode = "BLOMDYN",
            category = PluginCategory.DYNAMICS,
            subtitle = "Expansor Upward e Transient Shaper Musical",
            description = "Expansor dinâmico musical upward e modelador de transientes por diferença envoltória. Punch para realçar o ataque/impacto, Body para controlar o sustain/cauda, atuação em 3 faixas de frequência (Grave, Médio, Agudos) com proteção anti-sibilância e controle Air de brilho aéreo sem aspereza.",
            icon = Icons.Default.AutoAwesome,
            badge = "UPWARD & SHAPER",
            features = listOf("Automatic Upward Expansion", "Differential Envelope Shaper", "Punch Dynamic Attack Realce", "Body Tail Sustain Control", "3-Band Split Actuation", "Anti-Sibilance High Guard", "Air High Shelf Sheen", "Peak-Only Saturation")
        ),
        PluginDescriptor(
            id = 23,
            name = "Ultimate Comp",
            shortCode = "ULTCOMP",
            category = PluginCategory.DYNAMICS,
            subtitle = "Compressor Analógico & Smart Mastering C++20",
            description = "Compressor de masterização com 4 voicings (Opto, R-Comp, Smash, Vari-Mu), Lookahead real com deque monotônico O(1), Smart Ratio & Smart Recovery contínuos, saturação oversampled 2x/4x, Mid/Side com Mono Guard e medição lock-free a 60 fps.",
            icon = Icons.Default.GraphicEq,
            badge = "PRO MASTER",
            features = listOf("4 Voicings (Opto/R-Comp/Smash/Vari-Mu)", "True Lookahead O(1)", "Smart Ratio & Recovery", "2x/4x Oversampled Saturation", "M/S + Mono Guard LR4", "60fps Lock-Free Metering")
        ),
        PluginDescriptor(
            id = 24,
            name = "ADP Adaptive EQ X",
            shortCode = "ADPEQX",
            category = PluginCategory.EQ_FILTER,
            subtitle = "32-Band Real-Time Adaptive Equalizer",
            description = "Equalizador adaptativo de 32 bandas com detecção espectral AUTO (razões grave/médio/agudo + fator de crista), curvas alvo JM-1 Meta, Harman 2019 e perfis musicais, pincel manual com suavização Gaussiana e delimitação de janela HPF/LPF.",
            icon = Icons.Default.AutoFixHigh,
            badge = "ADAPTIVE EQ X",
            features = listOf("AUTO Spectral Detection", "JM-1 Meta & Harman 2019", "6 Musical Target Styles", "32-Band Gaussian Brush", "Recover / Tame / Bias / Brighten", "HPF/LPF Window Delimiters")
        ),
        PluginDescriptor(
            id = 25,
            name = "Puncher One",
            shortCode = "PUNCHER",
            category = PluginCategory.DYNAMICS,
            subtitle = "Zero-Latency 4-Band Intelligent Transient Shaper",
            description = "Modelador de transientes inteligente de latência zero com crossover Linkwitz-Riley 4ª ordem alinhado em fase, detecção diferencial psicoacústica (Bias Sub/Air), 4 curvas de ataque (Flat/Exp/S-Curve/Log) e Soft Clipper assimétrico.",
            icon = Icons.Default.Bolt,
            badge = "PUNCHER ONE",
            features = listOf("Zero-Latency LR4 4-Band", "Psychoacoustic Sub/Air Bias", "4 Transfer Curves (Flat/Exp/S-Curve/Log)", "Asymmetric Soft Clipper + GR LED", "60fps Orbital Transient Telemetry")
        ),
        PluginDescriptor(
            id = 26,
            name = "Intensify",
            shortCode = "INTENS",
            category = PluginCategory.DYNAMICS,
            subtitle = "Real-Time Density, Clarity & Loudness Processor",
            description = "Processador de densidade, microdetalhe e loudness percebido inspirado no Zynaptiq Intensity: separação corpo/detalhe 1-polo, boost adaptativo nos vales via envelope duplo tempo, curva BIAS espectral, saturação suave tanh e peak limiter brickwall.",
            icon = Icons.Default.AutoAwesome,
            badge = "INTENSIFY",
            features = listOf("1-Pole Body/Detail Split", "Dual-Time Valley Lift", "Spectral Bias (-1..+1)", "Tanh Soft Saturation", "Brickwall Peak Limiter + GR HUD")
        ),
        PluginDescriptor(
            id = 27,
            name = "Perfect Ends",
            shortCode = "ENDS",
            category = PluginCategory.EQ_FILTER,
            subtitle = "Strict Hi-Hat Band Mastering Processor",
            description = "Isola estritamente a janela do hi-hat [hat_low_hz .. hat_high_hz] com crossover LR4 alinhado em fase, preservando o restante da mix intacta. Oferece modos Spectral De-Ring (FFT Hann), Tape Velvet (tanh 2x OS) e Transient Smooth, além de abertura M/S restrita à banda.",
            icon = Icons.Default.AutoFixHigh,
            badge = "HI-HAT BAND",
            features = listOf("Strict LR4 Band Isolation", "Spectral De-Ring (FFT Hann)", "2x OS Tape Velvet", "Transient Needle Smooth", "Band-Restricted M/S Width")
        ),
        PluginDescriptor(
            id = 28,
            name = "Bloom Max Pro",
            shortCode = "BLOOM PRO",
            category = PluginCategory.EQ_FILTER,
            subtitle = "Adaptive STFT Spectral Contour & Variance Squash",
            description = "Escultor tonal inteligente via STFT WOLA com detecção espectral dupla (ataques rápidos + corpo tonal), compressão de variância espectral (Squash), inclinação 1 kHz (Tilt), mistura entre curva natural e auto-memória do áudio, bias em 4 regiões e modo HQ 2048 pontos.",
            icon = Icons.Default.AutoAwesome,
            badge = "SPECTRAL AI",
            features = listOf("WOLA STFT 1024/2048 HQ", "Fast/Slow Dual Envelopes", "Spectral Variance Squash", "1kHz Pivot Tilt + 4-Region Bias", "Auto RMS Energy Compensation", "64-Pt Live Pink Contour HUD")
        )
    )

    fun getById(id: Int): PluginDescriptor? = allPlugins.find { it.id == id }

    fun getByCategory(category: PluginCategory): List<PluginDescriptor> =
        allPlugins.filter { it.category == category }
}

/**
 * Categorized Plugin Selection Pop-Up Modal
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPluginModal(
    onDismiss: () -> Unit,
    onPluginSelected: (PluginDescriptor) -> Unit,
    activePluginIds: List<Int>,
    insertAtIndex: Int? = null
) {
    val haptic = LocalHapticFeedback.current
    var selectedCategoryFilter by remember { mutableStateOf<PluginCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isGridView by remember { mutableStateOf(true) }

    val filteredPlugins = remember(selectedCategoryFilter, searchQuery) {
        PluginCatalog.allPlugins.filter { plugin ->
            val matchesCategory = selectedCategoryFilter == null || plugin.category == selectedCategoryFilter
            val matchesSearch = searchQuery.isBlank() ||
                    plugin.name.contains(searchQuery, ignoreCase = true) ||
                    plugin.subtitle.contains(searchQuery, ignoreCase = true) ||
                    plugin.category.displayName.contains(searchQuery, ignoreCase = true) ||
                    plugin.features.any { it.contains(searchQuery, ignoreCase = true) }
            matchesCategory && matchesSearch
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF2A303C), RoundedCornerShape(16.dp)),
            color = Color(0xFF0F1218).copy(alpha = 0.98f),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Modal Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = AppState.invertedAccentColor.copy(alpha = 0.2f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, AppState.invertedAccentColor)
                            ) {
                                Box(modifier = Modifier.padding(6.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = AppState.invertedAccentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "INSERT DSP PLUGIN",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = if (insertAtIndex != null) "Inserting at Slot #${insertAtIndex + 1}" else "Build Custom Mastering Signal Chain",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Grid vs List View Mode Toggle
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF141822),
                            border = BorderStroke(0.8.dp, Color(0xFF2B3344)),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        isGridView = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (isGridView) AppState.invertedAccentColor.copy(alpha = 0.25f) else Color.Transparent
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.GridView,
                                            contentDescription = "Grid View",
                                            tint = if (isGridView) AppState.invertedAccentColor else Color.Gray,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            "GRID",
                                            color = if (isGridView) AppState.invertedAccentColor else Color.Gray,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        isGridView = false
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (!isGridView) AppState.invertedAccentColor.copy(alpha = 0.25f) else Color.Transparent
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.ViewList,
                                            contentDescription = "List View",
                                            tint = if (!isGridView) AppState.invertedAccentColor else Color.Gray,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            "LIST",
                                            color = if (!isGridView) AppState.invertedAccentColor else Color.Gray,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(32.dp)
                                .background(Color(0xFF1E232F), CircleShape)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Search Bar
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF161A23),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.5.dp, Color(0xFF2A303C))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search",
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text("Search plugins (e.g., Compressor, EQ, Clipper)...", color = Color(0xFF64748B), fontSize = 12.sp)
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = AppState.invertedAccentColor,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color(0xFF94A3B8), modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Category Tabs (All, Dynamics, EQ & Filter, Spatial & Utility)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // "All" Filter Chip
                    val isAllSelected = selectedCategoryFilter == null
                    Surface(
                        color = if (isAllSelected) AppState.invertedAccentColor else Color(0xFF181C26),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(
                            0.5.dp,
                            if (isAllSelected) AppState.invertedAccentColor else Color(0xFF2E3646)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedCategoryFilter = null
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "All (${PluginCatalog.allPlugins.size})",
                                color = if (isAllSelected) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }

                    PluginCategory.values().forEach { category ->
                        val isSelected = selectedCategoryFilter == category
                        Surface(
                            color = if (isSelected) category.accentColor else Color(0xFF181C26),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                0.5.dp,
                                if (isSelected) category.accentColor else Color(0xFF2E3646)
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .clickable {
                                    selectedCategoryFilter = category
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.Black else category.accentColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = category.shortName,
                                    color = if (isSelected) Color.Black else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (isGridView) {
                    // Minimized Plugin Module Grid (2 Columns, compact cards)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredPlugins, key = { it.id }) { plugin ->
                            val instanceCount = activePluginIds.count { it == plugin.id }

                            Surface(
                                color = Color(0xFF131722),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (instanceCount > 0) AppState.invertedAccentColor.copy(alpha = 0.6f)
                                    else plugin.category.accentColor.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPluginSelected(plugin)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    // Header: Category Badge + Instance Count
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = plugin.category.accentColor.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(3.dp),
                                            border = BorderStroke(0.5.dp, plugin.category.accentColor.copy(alpha = 0.6f))
                                        ) {
                                            Text(
                                                text = plugin.badge,
                                                color = plugin.category.accentColor,
                                                fontSize = 7.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }

                                        if (instanceCount > 0) {
                                            Surface(
                                                color = AppState.invertedAccentColor.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Text(
                                                    text = "x$instanceCount",
                                                    color = AppState.invertedAccentColor,
                                                    fontSize = 7.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Icon + Name
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(plugin.category.accentColor.copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = plugin.icon,
                                                contentDescription = null,
                                                tint = plugin.category.accentColor,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }

                                        Text(
                                            text = plugin.name,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    // Subtitle
                                    Text(
                                        text = plugin.subtitle,
                                        color = Color(0xFF94A3B8),
                                        fontSize = 8.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    // 1-Tap Insert Button (Minimized)
                                    Surface(
                                        color = if (instanceCount > 0) plugin.category.accentColor.copy(alpha = 0.2f) else AppState.invertedAccentColor,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(0.5.dp, if (instanceCount > 0) plugin.category.accentColor else Color.White.copy(alpha = 0.2f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 3.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Add,
                                                contentDescription = null,
                                                tint = if (instanceCount > 0) plugin.category.accentColor else Color.Black,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(Modifier.width(2.dp))
                                            Text(
                                                text = if (instanceCount > 0) "+ ADD ANOTHER" else "INSERT",
                                                color = if (instanceCount > 0) plugin.category.accentColor else Color.Black,
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Detailed Plugins List by Category
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredPlugins, key = { it.id }) { plugin ->
                            val isAlreadyInChain = activePluginIds.contains(plugin.id)

                            Surface(
                                color = Color(0xFF131720),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isAlreadyInChain) Color(0xFF2B3648) else plugin.category.accentColor.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPluginSelected(plugin)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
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
                                            // Plugin Icon Tile
                                            Surface(
                                                color = plugin.category.accentColor.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, plugin.category.accentColor.copy(alpha = 0.5f))
                                            ) {
                                                Box(modifier = Modifier.padding(8.dp)) {
                                                    Icon(
                                                        imageVector = plugin.icon,
                                                        contentDescription = null,
                                                        tint = plugin.category.accentColor,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }

                                            Spacer(Modifier.width(10.dp))

                                            Column {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = plugin.name,
                                                        color = Color.White,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Surface(
                                                        color = plugin.category.accentColor.copy(alpha = 0.2f),
                                                        shape = RoundedCornerShape(3.dp),
                                                        border = BorderStroke(0.5.dp, plugin.category.accentColor.copy(alpha = 0.7f))
                                                    ) {
                                                        Text(
                                                            text = plugin.badge,
                                                            color = plugin.category.accentColor,
                                                            fontSize = 8.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = plugin.subtitle,
                                                    color = Color(0xFF94A3B8),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }

                                        // Action Button / Status Badge (Multi-instance supported)
                                        val instanceCount = activePluginIds.count { it == plugin.id }
                                        if (instanceCount > 0) {
                                            Surface(
                                                color = plugin.category.accentColor.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(0.5.dp, plugin.category.accentColor.copy(alpha = 0.7f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Default.Add, contentDescription = null, tint = plugin.category.accentColor, modifier = Modifier.size(12.dp))
                                                    Spacer(Modifier.width(3.dp))
                                                    Text("ADD #${instanceCount + 1}", color = plugin.category.accentColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        } else {
                                            Surface(
                                                color = AppState.invertedAccentColor,
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.3f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(13.dp))
                                                    Spacer(Modifier.width(3.dp))
                                                    Text("INSERT", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(6.dp))

                                    // Description
                                    Text(
                                        text = plugin.description,
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(Modifier.height(6.dp))

                                    // Feature Tags
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        plugin.features.forEach { feat ->
                                            Surface(
                                                color = Color(0xFF0B0E14),
                                                shape = RoundedCornerShape(3.dp),
                                                border = BorderStroke(0.5.dp, Color(0xFF1E2533))
                                            ) {
                                                Text(
                                                    text = "• $feat",
                                                    color = Color(0xFF64748B),
                                                    fontSize = 8.5.sp,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Performance Note
                Surface(
                    color = Color(0xFF090B0F),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.5.dp, Color(0xFF1E2533)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Bolt,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Dynamic DSP Engine: Audio buffers & CPU cycles only allocate to inserted active plugins.",
                            color = Color(0xFF94A3B8),
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean Empty Signal Chain Canvas Placeholder with Prominent Semi-Transparent (+) Add Button
 */
@Composable
fun EmptySignalChainPlaceholder(
    onAddPlugin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                onAddPlugin()
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
        color = Color(0xFF0E1116).copy(alpha = 0.65f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF2B3240).copy(alpha = 0.5f),
                    AppState.invertedAccentColor.copy(alpha = 0.5f),
                    Color(0xFF2B3240).copy(alpha = 0.5f)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Prominent Semi-Transparent Add Button (+)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AppState.invertedAccentColor.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.8f)),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Plugin",
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SIGNAL CHAIN EMPTY",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = Color(0xFF10B981).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(3.dp),
                            border = BorderStroke(0.5.dp, Color(0xFF10B981).copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "0% DSP LOAD",
                                color = Color(0xFF10B981),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "Clean canvas • Tap (+) to insert Compressors, EQ, Clippers or Saturators",
                        color = Color(0xFF94A3B8),
                        fontSize = 9.5.sp
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = AppState.invertedAccentColor,
                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ADD PLUGIN", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Semi-Transparent Add Plugin Slot Button (rendered at end of rack or in empty slot)
 */
@Composable
fun AddPluginSlotCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "ADD"
) {
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = modifier
            .width(68.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(9.dp))
            .clickable {
                onClick()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
        color = Color(0xFF11141B).copy(alpha = 0.6f),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(
            1.dp,
            AppState.invertedAccentColor.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = AppState.invertedAccentColor.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.8f)),
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Plugin",
                        tint = AppState.invertedAccentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = label,
                color = AppState.invertedAccentColor,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
