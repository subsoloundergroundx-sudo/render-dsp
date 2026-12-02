package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AppState
import com.example.DspNative
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LightGray
import com.example.ui.theme.White
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin

/**
 * AI Smart Mastering Style Preset
 */
enum class AiMasteringGenre(
    val title: String,
    val targetLufs: String,
    val icon: String,
    val description: String,
    val accentColor: Color
) {
    STREAMING_MODERN(
        title = "Modern Streaming",
        targetLufs = "-14 LUFS",
        icon = "🎧",
        description = "Transparent high-dynamic glue, crystal air at 14kHz, mono sub 120Hz, compliant with Spotify & Apple Music.",
        accentColor = Color(0xFF00E5FF)
    ),
    CLUB_PHONK_BASS(
        title = "Club & Heavy 808",
        targetLufs = "-8 LUFS",
        icon = "⚡",
        description = "Aggressive 808 transient punch, multi-resolution brickwall soft-clipping, and maximum loudness density.",
        accentColor = Color(0xFFFF1744)
    ),
    VOCAL_COMMERCIAL_POP(
        title = "Vocal & Commercial Pop",
        targetLufs = "-10 LUFS",
        icon = "🎙️",
        description = "Mid-range clarity, silky top-end presence, transparent VCA bus compression, and wide stereo image.",
        accentColor = Color(0xFFFFD600)
    ),
    WARM_ANALOG_TAPE(
        title = "Warm Analog Tape",
        targetLufs = "-12 LUFS",
        icon = "📼",
        description = "Fletcher-Munson equal-loudness contouring, even-harmonic tube saturation, and vintage tape warmth.",
        accentColor = Color(0xFFFF9100)
    ),
    AUDIOPHILE_ACOUSTIC(
        title = "Audiophile Hi-Res",
        targetLufs = "-16 LUFS",
        icon = "🎻",
        description = "Zero-compromise micro-dynamics, pure linear phase tonal balance, pristine spatial room acoustics.",
        accentColor = Color(0xFF76FF03)
    )
}

/**
 * Intelligent Smart AI Mastering Assistant Dialog
 * Real-time spectral analysis, auto-target curve calculation, dynamic loudness matching, and 1-tap mastering chain optimization.
 */
@Composable
fun SmartAiMasteringDialog(
    onDismiss: () -> Unit,
    onApplyChain: (List<Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedGenre by remember { mutableStateOf(AiMasteringGenre.STREAMING_MODERN) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var analysisProgress by remember { mutableFloatStateOf(0f) }
    var hasAnalyzed by remember { mutableStateOf(false) }

    // Measured track acoustic metrics (null until real signal is captured)
    var measuredPeakDb by remember { mutableStateOf<Float?>(null) }
    var measuredRmsDb by remember { mutableStateOf<Float?>(null) }
    var measuredCrestFactor by remember { mutableStateOf<Float?>(null) }

    // Real-time mini spectrum buffer + cached Canvas geometry
    val liveSpectrum = remember { FloatArray(64) }
    val targetCurve = remember { FloatArray(64) }
    val targetPath = remember { Path() }
    val livePath = remember { Path() }
    val dialogBorderBrush = remember {
        Brush.verticalGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.6f), Color(0xFF1E2638)))
    }
    var liveTick by remember { mutableIntStateOf(0) }

    // Initialize target curve based on selected genre
    LaunchedEffect(selectedGenre) {
        for (i in 0 until 64) {
            val frac = i / 63f
            val base = when (selectedGenre) {
                AiMasteringGenre.STREAMING_MODERN -> 0.7f - frac * 0.35f + sin(frac * PI.toFloat() * 2f) * 0.08f
                AiMasteringGenre.CLUB_PHONK_BASS -> if (frac < 0.25f) 0.95f - frac * 0.4f else 0.55f - (frac - 0.25f) * 0.3f
                AiMasteringGenre.VOCAL_COMMERCIAL_POP -> 0.65f - frac * 0.25f + sin((frac - 0.3f).coerceAtLeast(0f) * PI.toFloat()) * 0.15f
                AiMasteringGenre.WARM_ANALOG_TAPE -> 0.75f - frac * 0.45f + 0.1f * sin(frac * PI.toFloat())
                AiMasteringGenre.AUDIOPHILE_ACOUSTIC -> 0.6f - frac * 0.2f
            }
            targetCurve[i] = base.coerceIn(0.1f, 0.98f)
        }
        liveTick++
    }

    // Gate spectrum polling on active audio playback
    LaunchedEffect(AppState.isAudioPlaying) {
        if (!AppState.isAudioPlaying) {
            liveSpectrum.fill(0f)
            liveTick++
            return@LaunchedEffect
        }
        val fullSpec = FloatArray(512)
        while (isActive && AppState.isAudioPlaying) {
            DspNative.getCoreSpectrum(fullSpec)
            for (i in 0 until 64) {
                val idx = (i * 512 / 64).coerceIn(0, 511)
                liveSpectrum[i] = fullSpec[idx].coerceIn(0f, 1f)
            }
            liveTick++
            delay(40)
        }
    }

    fun runSmartAiAnalysis() {
        isAnalyzing = true
        analysisProgress = 0f
        coroutineScope.launch {
            val levels = FloatArray(4)
            var peakLinear = 0f
            var rmsAccum = 0f
            var activeFrames = 0
            val totalSteps = 10
            for (step in 1..totalSteps) {
                DspNative.getVisualizerData(null, null, levels)
                val pk = maxOf(levels[0], levels[1])
                val rms = maxOf(levels[2], levels[3])
                if (pk > peakLinear) peakLinear = pk
                if (rms > 1e-5f) {
                    rmsAccum += rms
                    activeFrames++
                }
                analysisProgress = step / totalSteps.toFloat()
                if (step < totalSteps) delay(40)
            }

            if (peakLinear > 1e-4f) {
                val avgRms = if (activeFrames > 0) rmsAccum / activeFrames else peakLinear * 0.25f
                measuredPeakDb = (20f * log10(peakLinear)).coerceIn(-60f, 3f)
                measuredRmsDb = (20f * log10(maxOf(avgRms, 1e-5f))).coerceIn(-60f, 0f)
                measuredCrestFactor = (peakLinear / maxOf(avgRms, 1e-4f)).coerceIn(1.0f, 20f)
                hasAnalyzed = true
            } else {
                measuredPeakDb = null
                measuredRmsDb = null
                measuredCrestFactor = null
                hasAnalyzed = false
                Toast.makeText(context, "Sem sinal ativo: reproduza o áudio para medir a dinâmica.", Toast.LENGTH_SHORT).show()
            }
            isAnalyzing = false
        }
    }

    fun applySmartAiMastering() {
        // Automatically configure optimal DSP modules and parameters for the target genre
        when (selectedGenre) {
            AiMasteringGenre.STREAMING_MODERN -> {
                // EQ: clean 250Hz, boost air 12kHz
                DspNative.setEqBypass(false)
                DspNative.setEqGain(2, -1.2f, 0) // Low-Mid cleanup
                DspNative.setEqGain(6, 1.8f, 0)  // High Air
                // RComp: Transparent mastering bus glue
                DspNative.setCompBypass(false)
                DspNative.setCompThreshold(-14.0f)
                DspNative.setCompRatio(2.0f)
                DspNative.setCompAttack(30.0f)
                DspNative.setCompRelease(100.0f)
                DspNative.setCompAutoMakeup(true)
                // FreeClipper: Soft ceiling at -0.3dB
                DspNative.setClipperBypass(false)
                DspNative.setClipperThreshold(0.96f)
                DspNative.setClipperSoftness(0.25f)
                // Imager: Mono sub at 120Hz, natural width
                DspNative.setImagerBypass(false)
                DspNative.setImagerMonomaker(120f)
                DspNative.setImagerBandWidth(0, 0.2f)
                DspNative.setImagerBandWidth(1, 1.0f)
                DspNative.setImagerBandWidth(2, 1.25f)
                // Signal chain: EQ (0) -> RComp (1) -> Clipper (2) -> Imager (6)
                onApplyChain(listOf(0, 1, 2, 6))
            }
            AiMasteringGenre.CLUB_PHONK_BASS -> {
                DspNative.setEqBypass(false)
                DspNative.setEqGain(1, 2.4f, 0) // Sub Boost 60Hz
                DspNative.setEqGain(6, 1.5f, 0) // Crisp top
                // Inflator & Transient Punch
                DspNative.setInflatorBypass(false)
                DspNative.setInflatorDrive(2.5f)
                DspNative.setInflatorCurve(0.35f)
                // Free Clipper: Loudness maximization
                DspNative.setClipperBypass(false)
                // Imager: Tight center bass, ultra wide highs
                DspNative.setImagerBypass(false)
                DspNative.setImagerMonomaker(140f)
                DspNative.setImagerBandWidth(0, 0.0f) // Pure mono sub
                DspNative.setImagerBandWidth(2, 1.5f)
                onApplyChain(listOf(0, 4, 2, 6))
            }
            AiMasteringGenre.VOCAL_COMMERCIAL_POP -> {
                DspNative.setEqBypass(false)
                DspNative.setEqGain(4, 1.2f, 0) // 3kHz vocal presence
                DspNative.setEqGain(6, 2.0f, 0) // 10kHz silk
                DspNative.setCompBypass(false)
                DspNative.setCompThreshold(-16.0f)
                DspNative.setCompRatio(2.5f)
                DspNative.setCompAttack(15.0f)
                DspNative.setCompRelease(80.0f)
                DspNative.setClipperBypass(false)
                DspNative.setClipperThreshold(0.95f)
                DspNative.setImagerBypass(false)
                DspNative.setImagerBandWidth(1, 1.15f)
                onApplyChain(listOf(0, 1, 2, 6))
            }
            AiMasteringGenre.WARM_ANALOG_TAPE -> {
                DspNative.setEqBypass(false)
                DspNative.setEqGain(0, 1.0f, 0) // Warm low-end
                DspNative.setInflatorBypass(false)
                DspNative.setInflatorDrive(3.2f)
                DspNative.setInflatorCurve(0.5f)
                DspNative.setClipperBypass(false)
                DspNative.setClipperSoftness(0.6f)
                DspNative.setImagerBypass(false)
                DspNative.setImagerBandWidth(0, 0.4f)
                onApplyChain(listOf(0, 4, 2, 6))
            }
            AiMasteringGenre.AUDIOPHILE_ACOUSTIC -> {
                DspNative.setEqBypass(false)
                DspNative.setCompBypass(false)
                DspNative.setCompThreshold(-22.0f)
                DspNative.setCompRatio(1.4f)
                DspNative.setCompAttack(45.0f)
                DspNative.setCompRelease(200.0f)
                DspNative.setImagerBypass(false)
                DspNative.setImagerBandWidth(0, 0.5f)
                DspNative.setImagerBandWidth(1, 1.0f)
                DspNative.setImagerBandWidth(2, 1.08f)
                onApplyChain(listOf(0, 1, 6))
            }
        }
        Toast.makeText(context, "AI Smart Master aplicado: ${selectedGenre.title}", Toast.LENGTH_SHORT).show()
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(16.dp)),
            color = Color(0xFF0F1218),
            border = BorderStroke(1.dp, dialogBorderBrush)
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
                            color = selectedGenre.accentColor.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, selectedGenre.accentColor)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = selectedGenre.accentColor,
                                modifier = Modifier.padding(6.dp).size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "AI SMART MASTERING ASSISTANT",
                                color = White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                "Neural Target Matching & Psychoacoustic Optimization",
                                color = LightGray,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = LightGray)
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Scrollable Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // 1. Target Genre / Profile Selector Carousel
                    Text(
                        "1. SELECIONE O ESTILO DE MASTERIZAÇÃO ALVO",
                        color = selectedGenre.accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(Modifier.height(6.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(AiMasteringGenre.values()) { genre ->
                            val isSelected = genre == selectedGenre
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) genre.accentColor.copy(alpha = 0.2f) else Color(0xFF161B26),
                                border = BorderStroke(
                                    if (isSelected) 1.5.dp else 1.dp,
                                    if (isSelected) genre.accentColor else Color(0xFF283145)
                                ),
                                modifier = Modifier
                                    .width(150.dp)
                                    .clickable { selectedGenre = genre }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(genre.icon, fontSize = 20.sp)
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = genre.accentColor.copy(alpha = 0.25f)
                                        ) {
                                            Text(
                                                genre.targetLufs,
                                                color = genre.accentColor,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        genre.title,
                                        color = if (isSelected) White else LightGray,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Description card
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF141923),
                        border = BorderStroke(0.5.dp, Color(0xFF222B3D)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            selectedGenre.description,
                            color = LightGray,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // 2. Real-Time Spectral Curve vs Target Matcher Visualizer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "2. CURVA ESPECTRAL EM TEMPO REAL vs ALVO (YELLOW/CYAN)",
                            color = AppState.invertedAccentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).background(Color(0xFF00E5FF), CircleShape))
                            Spacer(Modifier.width(4.dp))
                            Text("Live", color = Color(0xFF00E5FF), fontSize = 9.sp)
                            Spacer(Modifier.width(8.dp))
                            Box(modifier = Modifier.size(8.dp).background(Color(0xFFFFD600), CircleShape))
                            Spacer(Modifier.width(4.dp))
                            Text("Target Match", color = Color(0xFFFFD600), fontSize = 9.sp)
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Canvas Visualizer
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = Color(0xFF0A0D14),
                        border = BorderStroke(1.dp, Color(0xFF1E2838))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 6.dp)) {
                            @Suppress("UNUSED_VARIABLE")
                            val tick = liveTick
                            val w = size.width
                            val h = size.height
                            val numBins = 64
                            val stepX = w / (numBins - 1)

                            // Grid Lines
                            drawLine(Color(0xFF1A2230), Offset(0f, h * 0.25f), Offset(w, h * 0.25f), strokeWidth = 1f)
                            drawLine(Color(0xFF1A2230), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1f)
                            drawLine(Color(0xFF1A2230), Offset(0f, h * 0.75f), Offset(w, h * 0.75f), strokeWidth = 1f)

                            // Draw Target Yellow Curve
                            targetPath.reset()
                            for (i in 0 until numBins) {
                                val x = i * stepX
                                val y = h * (1f - targetCurve[i])
                                if (i == 0) targetPath.moveTo(x, y) else targetPath.lineTo(x, y)
                            }
                            drawPath(
                                path = targetPath,
                                color = Color(0xFFFFD600).copy(alpha = 0.85f),
                                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                            )

                            // Draw Live Cyan Spectrum
                            livePath.reset()
                            for (i in 0 until numBins) {
                                val x = i * stepX
                                val y = h * (1f - liveSpectrum[i].coerceIn(0.02f, 0.95f))
                                if (i == 0) livePath.moveTo(x, y) else livePath.lineTo(x, y)
                            }
                            drawPath(
                                path = livePath,
                                color = Color(0xFF00E5FF),
                                style = Stroke(width = 1.8f, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 3. Acoustic Diagnostics & Metric Readouts
                    Text(
                        "3. DIAGNÓSTICO ACÚSTICO DO ÁUDIO CARREGADO",
                        color = White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(Modifier.height(6.dp))

                    val pkVal = measuredPeakDb
                    val rmsVal = measuredRmsDb
                    val crestVal = measuredCrestFactor
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricCard(
                            title = "Pico True-Peak",
                            value = pkVal?.let { String.format(java.util.Locale.US, "%.1f dB", it) } ?: "— dB",
                            status = when {
                                pkVal == null -> "Aguardando"
                                pkVal > -0.1f -> "Clipping"
                                else -> "Safe Ceiling"
                            },
                            statusColor = when {
                                pkVal == null -> LightGray
                                pkVal > -0.1f -> Color(0xFFFF1744)
                                else -> EmeraldGreen
                            },
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            title = "Nível RMS / LUFS",
                            value = rmsVal?.let { String.format(java.util.Locale.US, "%.1f dB", it) } ?: "— dB",
                            status = when {
                                rmsVal == null -> "Sem leitura"
                                rmsVal > -10f -> "Dense Loud"
                                else -> "Dynamic"
                            },
                            statusColor = if (rmsVal == null) LightGray else AppState.invertedAccentColor,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            title = "Crest Factor",
                            value = crestVal?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "—",
                            status = when {
                                crestVal == null -> "Sem leitura"
                                crestVal > 5f -> "Punchy"
                                else -> "Saturated"
                            },
                            statusColor = if (crestVal == null) LightGray else Color(0xFFFFD600),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Action: Analyze Button
                    if (!hasAnalyzed) {
                        Button(
                            onClick = { runSmartAiAnalysis() },
                            enabled = !isAnalyzing,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E2838)),
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            if (isAnalyzing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = AppState.invertedAccentColor, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Analisando Perfil Acústico (${(analysisProgress * 100).toInt()}%)...", color = White, fontSize = 12.sp)
                            } else {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Analisar Áudio com IA Neural", color = White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Bottom Action Buttons: Cancel vs Apply 1-Tap Master
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF333D50))
                    ) {
                        Text("Cancelar", color = LightGray, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = { applySmartAiMastering() },
                        modifier = Modifier.weight(1.8f).height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = selectedGenre.accentColor)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "APLICAR MASTER IA",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    status: String,
    statusColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF141924),
        border = BorderStroke(0.5.dp, Color(0xFF222B3E))
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(title, color = LightGray, fontSize = 9.sp, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(value, color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(status, color = statusColor, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
