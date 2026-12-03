package com.example
import com.example.preset.*
import com.example.jsfx.*
import com.example.layout.*
import com.example.audio.*
import com.example.cloud.*
import com.example.ui.components.*
import com.example.visualizer.VisualizerManager
import androidx.palette.graphics.Palette
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.documentfile.provider.DocumentFile
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material3.*
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll

import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.PointMode
import coil.compose.AsyncImage
import coil.ImageLoader
import coil.decode.ImageDecoderDecoder
import android.os.Build

import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Random
import kotlin.math.roundToInt

fun invertRgbColor(color: Color): Color {
    val invR = (1.0f - color.red).coerceIn(0f, 1f)
    val invG = (1.0f - color.green).coerceIn(0f, 1f)
    val invB = (1.0f - color.blue).coerceIn(0f, 1f)
    return Color(red = invR, green = invG, blue = invB, alpha = 1.0f)
}

object AppState {

    // Visual Theme (iOS 6 Skeuomorphic 2012, Branco Light Studio, Dark OLED Studio)
    var currentVisualTheme by mutableStateOf(com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC)
    var minimalistOptionsMode by mutableStateOf(false)
    var isAudioPlaying by mutableStateOf(false)

    // Themes & Dynamic Inverted Palette
    var bgUri by mutableStateOf<Uri?>(null)
    var themeColor by mutableStateOf(Color(0xFF5D98DF)) // Dynamic extracted color (for sliders)
    var invertedAccentColor by mutableStateOf(Color(0xFF3880E0)) // Theme-calibrated accent color
    var bgScaleMode by mutableStateOf(0) // 0=Fit, 1=Extend/Crop, 2=Stretch/FillBounds

    fun setDynamicThemeColor(color: Color) {
        themeColor = color
        invertedAccentColor = invertRgbColor(color)
    }

    fun setMinimalistOptionsMode(enabled: Boolean, context: android.content.Context) {
        minimalistOptionsMode = enabled
        try {
            val prefs = context.getSharedPreferences("dsp_theme_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putBoolean("minimalist_options_mode", enabled).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setVisualTheme(theme: com.example.ui.theme.AppVisualTheme, context: android.content.Context) {
        currentVisualTheme = theme
        try {
            val prefs = context.getSharedPreferences("dsp_theme_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("active_visual_theme", theme.name).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        when (theme) {
            com.example.ui.theme.AppVisualTheme.M3_SLIM -> {
                invertedAccentColor = Color(0xFF38BDF8)
                themeColor = Color(0xFF38BDF8)
            }
            com.example.ui.theme.AppVisualTheme.M3_OLED -> {
                invertedAccentColor = Color(0xFF38BDF8)
                themeColor = Color(0xFF22C55E)
            }
            com.example.ui.theme.AppVisualTheme.M3_MATTE -> {
                invertedAccentColor = Color(0xFFA8C7FA)
                themeColor = Color(0xFF93D9B5)
            }
            com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> {
                invertedAccentColor = Color(0xFF3880E0)
                themeColor = Color(0xFF5D98DF)
            }
            com.example.ui.theme.AppVisualTheme.AERO_GLASS -> {
                invertedAccentColor = Color(0xFF38BDF8)
                themeColor = Color(0xFF60A5FA)
            }
            com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> {
                invertedAccentColor = Color(0xFF0284C7)
                themeColor = Color(0xFF0284C7)
            }
            com.example.ui.theme.AppVisualTheme.DARK_OLED -> {
                invertedAccentColor = Color(0xFF38BDF8)
                themeColor = com.example.ui.theme.EmeraldGreen
            }
            com.example.ui.theme.AppVisualTheme.IOS26_GLASS -> {
                invertedAccentColor = Color(0xFF38BDF8)
                themeColor = Color(0xFF60A5FA)
            }
            com.example.ui.theme.AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> {
                invertedAccentColor = Color(0xFFE11D48) // Calibrated Arcade Crimson
                themeColor = Color(0xFF22C55E) // Calibrated Chiptune Green
            }
        }
    }

    fun loadVisualThemePreferences(context: android.content.Context) {
        try {
            val prefs = context.getSharedPreferences("dsp_theme_prefs", android.content.Context.MODE_PRIVATE)
            val savedName = prefs.getString("active_visual_theme", com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC.name)
            if (savedName != null) {
                currentVisualTheme = com.example.ui.theme.AppVisualTheme.valueOf(savedName)
            }
            minimalistOptionsMode = prefs.getBoolean("minimalist_options_mode", false)
        } catch (e: Exception) {
            currentVisualTheme = com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC
        }
    }
    // FFTX / Gullfoss Dynamic Spectral Equalizer
    var fftxBypass by mutableStateOf(false)
    var fftxIntensity by mutableStateOf(0.0f)
    var fftxTame by mutableStateOf(0.35f)
    var fftxRecover by mutableStateOf(0.25f)
    var fftxBoost by mutableStateOf(0.0f)
    var fftxThreshold by mutableStateOf(-30.0f)
    var fftxAttackMs by mutableStateOf(20.0f)
    var fftxReleaseMs by mutableStateOf(80.0f)
    var fftxMix by mutableStateOf(1.0f)
    var fftxOversampling by mutableStateOf(1)
    var fftxLowFreq by mutableStateOf(20f)
    var fftxHighFreq by mutableStateOf(20000f)
    var fftxSharpness by mutableStateOf(1.0f)
    var fftxLookaheadMs by mutableStateOf(10.0f)
    var showFftXSettings by mutableStateOf(false)

    // Stereo Imager
    var imBypass by mutableStateOf(false)
    var imFreqLowMid by mutableStateOf(0.3f) 
    var imFreqMidHigh by mutableStateOf(0.6f) 
    var imWidth = mutableStateListOf(0.5f, 0.5f, 0.5f)
    var imMonomaker by mutableStateOf(0.0f)

    // Smart Sidechain Matrix
    var showGlobalSidechainMatrix by mutableStateOf(false)
    var availableTrackNames by mutableStateOf<List<String>>(emptyList())


    // Master Gain & Quick EQ Parameters (Real-time Core)
    var masterGainDb by mutableFloatStateOf(0.0f)
    var eqFrequency by mutableFloatStateOf(1000.0f)

    // EQ
    var eqMode by mutableStateOf(1)
    var eqActiveChannel by mutableStateOf(0)
    var eqBypass by mutableStateOf(false)
    val eqGains = mutableStateListOf(
        floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
        floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
    )

    // Comp (Pro Dynamic Range Compressor & Multi-Resolution Engine — 0% effect by default until user lifts controls)
    var compBypass by mutableStateOf(false)
    var compThreshold by mutableStateOf(1.0f)
    var compRatio by mutableFloatStateOf(1.0f)
    var compAttack by mutableStateOf(0.049f)
    var compRelease by mutableStateOf(0.0707f)
    var compMakeup by mutableStateOf(0.333f)

    var compThresholdDb by mutableFloatStateOf(0.0f)
    var compAttackMs by mutableFloatStateOf(5.0f)
    var compReleaseMs by mutableFloatStateOf(80.0f)
    var compMakeupDb by mutableFloatStateOf(0.0f)
    var compKneeDb by mutableFloatStateOf(0.0f)
    var compLookaheadMs by mutableFloatStateOf(0.0f)
    var compLookaheadEnabled by mutableStateOf(false)
    var compTimeFreqMode by mutableIntStateOf(1) // 0=Uniform, 1=Wavelet, 2=Subband Quad, 3=Time Domain
    var compGranularityMode by mutableIntStateOf(1) // 0=Smooth, 1=Standard, 2=Aggressive, 3=Extreme
    var compGranularity by mutableFloatStateOf(0.0f)
    var compMix by mutableFloatStateOf(100f) // 0-100%
    var compStereoLink by mutableFloatStateOf(100f) // 0-100%
    var compAutoMakeup by mutableStateOf(false)
    var compSidechainHpf by mutableFloatStateOf(30f)

    // 4 Dynamic EQ & Granular Band Nodes (LOW 80Hz, LOW-MID 450Hz, HIGH-MID 2.5kHz, HIGH/AIR 9kHz)
    val compNodeFreqs = mutableStateListOf(80f, 450f, 2500f, 9000f)
    val compNodeGains = mutableStateListOf(0f, 0f, 0f, 0f)
    val compNodeQs = mutableStateListOf(0.707f, 1.0f, 1.0f, 0.707f)
    val compNodeRatioMults = mutableStateListOf(1.0f, 1.0f, 1.0f, 1.0f)
    val compNodeGranularities = mutableStateListOf(0.0f, 0.0f, 0.0f, 0.0f)
    val compNodeTextures = mutableStateListOf(0, 0, 0, 0)

    // Clipper (FreeClip Zero-Latency + BuzzCut Shaper)
    var clipperBypass by mutableStateOf(false)
    var clipperShape by mutableStateOf(1)
    var clipperInputGain by mutableStateOf(0.5f)
    var clipperThreshold by mutableStateOf(1.0f)
    var clipperSoftness by mutableStateOf(0.3f)
    var clipperOutputGain by mutableStateOf(0.5f)
    var clipperMix by mutableStateOf(1.0f)
    var clipperErosion by mutableFloatStateOf(0.15f)
    var clipperSlew by mutableFloatStateOf(0.25f)
    var clipperAsymmetry by mutableFloatStateOf(0.0f)
    var clipperEnableDPC by mutableStateOf(true)
    var clipperDpcCutoff by mutableFloatStateOf(8000f)
    var clipperDpcDetailMix by mutableFloatStateOf(0.40f)

    // Smart Inflator
    var inflatorBypass by mutableStateOf(false)
    var inflatorDrive by mutableStateOf(0f)
    var inflatorCurve by mutableStateOf(0f)
    var inflatorMix by mutableStateOf(100f)
    var inflatorAutoGain by mutableStateOf(true)
    var inflatorOversampling by mutableStateOf(1)

    // Transient Shaper
    var tsBypass by mutableStateOf(false)
    var tsFreqLowMid by mutableStateOf(250f)
    var tsFreqMidHigh by mutableStateOf(2500f)
    var tsLookaheadMs by mutableStateOf(2.5f)
    var tsAttackMs by mutableStateOf(1.0f)
    var tsReleaseMs by mutableStateOf(50.0f)
    var tsSensitivity by mutableStateOf(1.0f)
    var oboeBufferSize by mutableStateOf(0)
    var oboePerformanceMode by mutableStateOf(1)
    var audioBackend by mutableStateOf(0) // 0 = Oboe, 1 = AAudio
    var aaudioPerformanceMode by mutableStateOf(1) // 0=None, 1=LowLatency, 2=PowerSaving
    var aaudioBufferSize by mutableStateOf(0)
    var globalBypass by mutableStateOf(false)

    // CPU Core Pinning & Real-Time Priority (Snapdragon & ARM Mobile Optimization)
    var cpuPinningMode by mutableStateOf(0) // 0=Auto Prime Core, 1=Perf Cluster, 2=Manual, 3=Unpinned
    var cpuManualCore by mutableStateOf(7)
    var cpuCurrentCore by mutableStateOf(-1)
    var cpuPinnedCore by mutableStateOf(-1)
    var cpuIsRealtime by mutableStateOf(false)
    var cpuAvgJitterUs by mutableFloatStateOf(0f)
    var cpuMaxJitterUs by mutableFloatStateOf(0f)
    var cpuTotalCores by mutableStateOf(8)
    var cpuPrimeCoreIndex by mutableStateOf(7)
    var cpuJitterSpikes by mutableStateOf(0L)

    fun applyCpuPinning(mode: Int, manualCore: Int = cpuManualCore) {
        cpuPinningMode = mode
        cpuManualCore = manualCore
        if (DspNative.isNativeLoaded) {
            DspNative.setCpuPinningMode(mode, manualCore)
        }
    }

    fun updateCpuTelemetry() {
        if (!DspNative.isNativeLoaded) return
        try {
            val telemetry = FloatArray(10)
            DspNative.getCpuTelemetry(telemetry)
            cpuCurrentCore = telemetry[0].toInt()
            cpuPinnedCore = telemetry[1].toInt()
            cpuIsRealtime = telemetry[3] > 0.5f
            cpuAvgJitterUs = telemetry[4]
            cpuMaxJitterUs = telemetry[5]
            cpuTotalCores = telemetry[6].toInt().coerceAtLeast(1)
            cpuPrimeCoreIndex = telemetry[7].toInt()
            cpuJitterSpikes = telemetry[9].toLong()
        } catch (e: Throwable) {
            // Native not ready
        }
    }

    val tsThresholds = mutableStateListOf(0.1f, 0.1f, 0.1f)
    val tsDrives = mutableStateListOf(0.0f, 0.0f, 0.0f)
    val tsMixes = mutableStateListOf(100f, 100f, 100f)
    val tsSatTypes = mutableStateListOf(0, 0, 0)
    val tsDeltas = mutableStateListOf(false, false, false)

    // Multiband Dynamics (FabFilter Pro-MB Style 3-Band Compressor & Expander)
    var mbDynBypass by mutableStateOf(false)
    var mbDynFreqLowMid by mutableStateOf(250f)
    var mbDynFreqMidHigh by mutableStateOf(3000f)
    var mbDynLookaheadMs by mutableStateOf(2.5f)
    var mbDynLookaheadEnabled by mutableStateOf(true)
    var mbDynStereoLink by mutableStateOf(100f)
    var mbDynPhaseMode by mutableStateOf(0) // 0=Min Phase (LR4), 1=Linear Phase
    val mbDynModes = mutableStateListOf(0, 0, 0) // 0=Compress, 1=Expand
    val mbDynThresholds = mutableStateListOf(0f, 0f, 0f)
    val mbDynRatios = mutableStateListOf(2.0f, 2.0f, 2.0f)
    val mbDynRanges = mutableStateListOf(-12f, -12f, -12f)
    val mbDynAttacks = mutableStateListOf(20f, 15f, 10f)
    val mbDynReleases = mutableStateListOf(100f, 80f, 60f)
    val mbDynGains = mutableStateListOf(0f, 0f, 0f)
    val mbDynKnees = mutableStateListOf(4f, 4f, 4f)
    val mbDynBypasses = mutableStateListOf(false, false, false)
    val mbDynSolos = mutableStateListOf(false, false, false)
    val mbDynMutes = mutableStateListOf(false, false, false)
    val mbDynAutoMakeups = mutableStateListOf(true, true, true)

    // JSFX Plugin Script Engine (Jesusonic / EEL2 Liveprog DSP Module)
    var jsfxBypass by mutableStateOf(false)
    var jsfxLoadedScriptName by mutableStateOf("tube_warm_saturation.eel")
    var jsfxScriptCode by mutableStateOf(JsfxEngine.templates[0].code)
    var jsfxIsCompiled by mutableStateOf(true)
    var jsfxCompileStatus by mutableStateOf("✓ Script compilado com sucesso")
    val jsfxSliders = mutableStateListOf<JsfxSliderState>()

    // Transient Stereo Enhancer (Frequency-Band Transient Envelope Detection & M/S Widener)
    var tseBypass by mutableStateOf(false)
    var tseLowMidFreq by mutableFloatStateOf(250f)
    var tseMidHighFreq by mutableFloatStateOf(3000f)
    var tseCrossoverSlope by mutableIntStateOf(1) // 0=12dB/oct (LR2), 1=24dB/oct (LR4)
    var tseSensitivity by mutableFloatStateOf(1.0f)
    var tseThreshold by mutableFloatStateOf(0.12f)
    var tseTransientDecayMs by mutableFloatStateOf(35f)
    val tseBandWidths = mutableStateListOf(1.0f, 1.6f, 2.0f)
    var tsePhaseSafetyThreshold by mutableFloatStateOf(0.25f)
    var tsePhaseSafetyEnabled by mutableStateOf(true)
    var tseBlend by mutableFloatStateOf(1.0f)

    // Montarbo DSP Pro / Multiband DSP Processor
    var mbProBypass by mutableStateOf(false)
    var mbProCrossoverMode by mutableIntStateOf(0) // 0 = LR4 (Min Phase), 1 = Linear Phase
    var mbProLowMidFreq by mutableFloatStateOf(250f)
    var mbProMidHighFreq by mutableFloatStateOf(3500f)
    var mbProLookaheadMs by mutableFloatStateOf(0.0f) // 0 - 10ms
    var mbProMasterMix by mutableFloatStateOf(1.0f)
    var mbProLimiterEnabled by mutableStateOf(true)
    var mbProLimiterCeiling by mutableFloatStateOf(-0.1f)
    var mbProLimiterRelease by mutableFloatStateOf(50f)

    // Per-Band Saturation & Controls (Low, Mid, High)
    val mbProSatType = mutableStateListOf(2, 1, 0) // Low=Diode (2), Mid=Tape (1), High=404F (0)
    val mbProDrive = mutableStateListOf(0.2f, 0.35f, 0.55f)
    val mbProThreshold = mutableStateListOf(0.0f, 0.0f, 0.0f) // 0 dB = off
    val mbProRatio = mutableStateListOf(2.0f, 2.0f, 2.0f)
    val mbProAttack = mutableStateListOf(10.0f, 15.0f, 20.0f)
    val mbProRelease = mutableStateListOf(100.0f, 100.0f, 100.0f)
    val mbProMix = mutableStateListOf(1.0f, 1.0f, 1.0f)
    val mbProBandBypass = mutableStateListOf(false, false, false)
    val mbProBandMute = mutableStateListOf(false, false, false)
    val mbProBandSolo = mutableStateListOf(false, false, false)
    val mbProTapeColor = mutableStateListOf(0.0f, 0.0f, 0.0f)
    val mbProReelSpeed = mutableStateListOf(1, 1, 1) // 0 = 7.5 IPS, 1 = 15 IPS, 2 = 30 IPS

    // Backward compatibility aliases
    val mbProSaturation = mbProDrive
    val mbProGranular = mutableStateListOf(0.0f, 0.15f, 0.35f)
    val mbProCrunch = mutableStateListOf(0.1f, 0.25f, 0.15f)

    // IR Convolver (James DSP TwoStageFFTConvolver)
    var irConvolverBypass by mutableStateOf(false)
    var irConvolverGainDb by mutableFloatStateOf(0.0f)
    var irDryWetMix by mutableFloatStateOf(1.0f)
    var irConvolverDelayLMs by mutableFloatStateOf(0.0f)
    var irConvolverDelayRMs by mutableFloatStateOf(0.0f)
    var irConvolverMode by mutableIntStateOf(1) // 0=Mono, 1=Stereo, 2=True Stereo
    var irLoadedName by mutableStateOf("Nenhum IR carregado")
    var irLoadedPath by mutableStateOf("")
    var irLoadedChannels by mutableIntStateOf(0)
    var irLoadedSampleRate by mutableIntStateOf(0)
    var irLoadedLengthMs by mutableFloatStateOf(0f)
    var irLoadedLengthSamples by mutableIntStateOf(0)
    var irLoadedWasResampled by mutableStateOf(false)
    var irProcessingMode by mutableIntStateOf(0) // 0=Original, 1=Cortes, 2=Min-Phase (MPS)
    var irStartCutDb by mutableFloatStateOf(-80.0f)
    var irEndCutDb by mutableFloatStateOf(-80.0f)
    var irNormalize by mutableStateOf(false)
    var irTubeEnabled by mutableStateOf(false)
    var irTubeDriveDb by mutableFloatStateOf(0.0f)
    var irTubeFatness by mutableFloatStateOf(0.40f)

    // Prismatic Spectral Dynamics State
    var prismaticBypass by mutableStateOf(false)
    var prismaticLowMidCrossover by mutableFloatStateOf(250.0f)
    var prismaticMidHighCrossover by mutableFloatStateOf(4000.0f)
    var prismaticMix by mutableFloatStateOf(1.0f)
    var prismaticOutputGainDb by mutableFloatStateOf(0.0f)
    var prismaticSelectedBand by mutableIntStateOf(1) // 0=Low, 1=Mid, 2=High
    // Low Band Params
    var prismaticLowThresh by mutableFloatStateOf(0.04f)
    var prismaticLowRatio by mutableFloatStateOf(2.5f)
    var prismaticLowAttackMs by mutableFloatStateOf(20.0f)
    var prismaticLowReleaseMs by mutableFloatStateOf(120.0f)
    var prismaticLowExpandRatio by mutableFloatStateOf(1.0f)
    var prismaticLowLimitThresh by mutableFloatStateOf(0.90f)
    // Mid Band Params
    var prismaticMidThresh by mutableFloatStateOf(0.05f)
    var prismaticMidRatio by mutableFloatStateOf(2.0f)
    var prismaticMidAttackMs by mutableFloatStateOf(10.0f)
    var prismaticMidReleaseMs by mutableFloatStateOf(80.0f)
    var prismaticMidExpandRatio by mutableFloatStateOf(1.0f)
    var prismaticMidLimitThresh by mutableFloatStateOf(0.95f)
    // High Band Params
    var prismaticHighThresh by mutableFloatStateOf(0.03f)
    var prismaticHighRatio by mutableFloatStateOf(2.2f)
    var prismaticHighAttackMs by mutableFloatStateOf(5.0f)
    var prismaticHighReleaseMs by mutableFloatStateOf(60.0f)
    var prismaticHighExpandRatio by mutableFloatStateOf(1.0f)
    var prismaticHighLimitThresh by mutableFloatStateOf(0.92f)

    // V3 Spectral Global Dynamics & Touch Architecture State
    var v3ThresholdDb by mutableFloatStateOf(-10.0f)
    var v3Ratio by mutableFloatStateOf(2.5f)
    var v3AttackMs by mutableFloatStateOf(10.0f)
    var v3ReleaseMs by mutableFloatStateOf(80.0f)
    var v3KneeDb by mutableFloatStateOf(4.0f)
    var v3LimiterDb by mutableFloatStateOf(0.0f)
    var v3LimiterOn by mutableStateOf(true)
    var v3LfTiming by mutableFloatStateOf(0.0f)
    var v3HfTiming by mutableFloatStateOf(0.0f)
    var v3Mode by mutableIntStateOf(0) // 0=Compress, 1=Expand, 2=Freeze
    var v3SidechainMode by mutableIntStateOf(0) // 0=Direct, 1=SC
    var v3ZeroLatency by mutableStateOf(false)
    var v3LowThreshOffsetDb by mutableFloatStateOf(0.0f)
    var v3LowQ by mutableFloatStateOf(0.707f)
    var v3LowActive by mutableStateOf(true)
    var v3MidThreshOffsetDb by mutableFloatStateOf(0.0f)
    var v3MidQ by mutableFloatStateOf(0.707f)
    var v3MidActive by mutableStateOf(true)
    var v3HighFreq by mutableFloatStateOf(8000.0f)
    var v3HighThreshOffsetDb by mutableFloatStateOf(0.0f)
    var v3HighQ by mutableFloatStateOf(0.707f)
    var v3HighActive by mutableStateOf(true)
    var v3FftResolution by mutableIntStateOf(2048) // 2048, 4096, 8192, 16384
    var v3Oversampling by mutableStateOf(false)    // false=1x, true=8x oversampling
    var v3ContinuousCapturing by mutableStateOf(false)

    // ========================================================================
    // Neural Transient Texture Module State
    // ========================================================================
    var neuralTransientBypass by mutableStateOf(false)
    var neuralTransientInGain by mutableFloatStateOf(0f)
    var neuralTransientOutGain by mutableFloatStateOf(0f)
    var neuralTransientLookaheadMs by mutableFloatStateOf(10f)
    var neuralTransientFftSize by mutableIntStateOf(1024)
    var neuralTransientSensitivity by mutableFloatStateOf(0.5f)
    var neuralTransientTargetEnabled by mutableStateOf(false)
    var neuralTransientTargetLowHz by mutableFloatStateOf(80f)
    var neuralTransientTargetHighHz by mutableFloatStateOf(16000f)
    var neuralTransientSoftEnabled by mutableStateOf(true)
    var neuralTransientSoftAmount by mutableFloatStateOf(0.4f)
    var neuralTransientPunchEnabled by mutableStateOf(true)
    var neuralTransientPunchAmount by mutableFloatStateOf(0.5f)
    var neuralTransientTextureEnabled by mutableStateOf(true)
    var neuralTransientTextureAmount by mutableFloatStateOf(0.35f)
    var neuralTransientTextureDensity by mutableFloatStateOf(0.5f)
    var neuralTransientTextureCharacter by mutableFloatStateOf(0.5f)
    var neuralTransientSaturateEnabled by mutableStateOf(true)
    var neuralTransientSaturateModel by mutableIntStateOf(6) // Analog Hybrid
    var neuralTransientSaturateDrive by mutableFloatStateOf(0.3f)
    var neuralTransientSaturateMix by mutableFloatStateOf(0.5f)
    var neuralTransientLimiterSafeguard by mutableStateOf(true)
    var neuralTransientOfflineMode by mutableStateOf(false)
    var neuralTransientOversampling by mutableIntStateOf(2)
    var neuralTransientWetMix by mutableFloatStateOf(1.0f)
    var neuralTransientDeltaMode by mutableStateOf(false)
    var neuralTransientForceTestMode by mutableStateOf(false)

    // ========================================================================
    // DSP: SPIFF TEXTURE - PROCESSADOR ESPECTRAL DE TRANSIENTES
    // ========================================================================
    var spiffTextureBypass by mutableStateOf(true)
    var spiffTextureModoProcessamento by mutableIntStateOf(0) // 0=REALTIME (512), 1=OFFLINE_RENDER (8192)
    var spiffTextureModoOperacao by mutableIntStateOf(0) // 0=BOOST, 1=CUT
    var spiffTextureModoAudicao by mutableIntStateOf(0) // 0=NORMAL, 1=DELTA
    var spiffTextureLookaheadAmostras by mutableIntStateOf(480)
    var spiffTextureProfundidade by mutableFloatStateOf(0.5f)
    var spiffTextureSensibilidadeBase by mutableFloatStateOf(0.5f)
    var spiffTextureAtaqueDecaimento by mutableFloatStateOf(0.5f)
    var spiffTextureModoSmartAtivo by mutableStateOf(true)
    var spiffTextureLowCutHz by mutableFloatStateOf(20f)
    var spiffTextureHighCutHz by mutableFloatStateOf(20000f)

    // ========================================================================
    // DSP: VULF COMPRESSOR - (GOODHERTZ & SP-303 VINYL SIM DSP)
    // ========================================================================
    var vulfCompBypass by mutableStateOf(false)
    var vulfCompAmount by mutableFloatStateOf(0.60f)
    var vulfCompSpeed by mutableFloatStateOf(0.55f)
    var vulfCompMix by mutableFloatStateOf(1.0f)
    var vulfCompCrunch by mutableFloatStateOf(0.35f)
    var vulfCompWow by mutableFloatStateOf(0.20f)
    var vulfCompFlutter by mutableFloatStateOf(0.15f)
    var vulfCompNoise by mutableFloatStateOf(0.10f)
    var vulfCompNoiseMode by mutableIntStateOf(1) // 0=Cassette, 1=Vinyl, 2=Digital
    var vulfCompNoiseDuck by mutableFloatStateOf(0.75f)
    var vulfCompLoss by mutableFloatStateOf(0.10f)
    var vulfCompHighCutHz by mutableFloatStateOf(18000f)
    var vulfCompLowCutHz by mutableFloatStateOf(30f)
    var vulfCompSidechainHpfHz by mutableFloatStateOf(90f)
    var vulfCompStereoLink by mutableFloatStateOf(0.85f)
    var vulfCompOutGainDb by mutableFloatStateOf(0.0f)
    var vulfCompOversampling by mutableIntStateOf(2)
    var vulfCompAnalogWarmth by mutableFloatStateOf(0.40f)

    // Align (Stereo Phase Coherence & Alignment DSP)
    var alignBypass by mutableStateOf(false)
    var alignSmartMode by mutableStateOf(false)
    var alignAutoAmount by mutableFloatStateOf(0.75f)
    var alignMonoLock by mutableStateOf(true)
    var alignOutGainDb by mutableFloatStateOf(0.0f)
    var alignBlend by mutableFloatStateOf(1.0f)

    // OTT Multiband Dynamics Processor
    var ottBypass by mutableStateOf(false)

    // TryCompress (Vintage Tube Compressor & Saturator)
    var tryCompressBypass by mutableStateOf(false)
    var tryCompressGr by mutableFloatStateOf(0.5f) // 0..1
    var tryCompressRecovery by mutableFloatStateOf(250.0f) // 20..1500 ms
    var tryCompressRecAuto by mutableStateOf(false)
    var tryCompressMix by mutableFloatStateOf(1.0f) // 0..1
    var tryCompressOutDb by mutableFloatStateOf(0.0f) // -12..+12 dB
    var tryCompressDetector by mutableIntStateOf(0) // 0=PEAK, 1=RMS
    var tryCompressVoicing by mutableIntStateOf(0) // 0=A, 1=B, 2=C, 3=RADIO

    // SmartComp (100% Automatic Musical Compressor)
    var smartCompBypass by mutableStateOf(false)
    var smartCompAmount by mutableFloatStateOf(0.5f) // 0..1
    var smartCompDrive by mutableFloatStateOf(0.3f) // 0..1
    var smartCompMix by mutableFloatStateOf(1.0f) // 0..1
    var smartCompHpf by mutableFloatStateOf(40.0f) // 20..300 Hz
    var smartCompLpf by mutableFloatStateOf(20000.0f) // 2000..22000 Hz
    var smartCompFocusFreq by mutableFloatStateOf(1000.0f) // 100..8000 Hz
    var smartCompFocusGain by mutableFloatStateOf(0.0f) // -12..+12 dB
    var smartCompMode by mutableIntStateOf(0) // 0=FULL, 1=MULTI

    // BlomDynamics (Automatic Upward Expander & Transient Shaper)
    var blomDynamicsBypass by mutableStateOf(false)
    var blomDynamicsAmount by mutableFloatStateOf(0.5f) // 0..1
    var blomDynamicsPunch by mutableFloatStateOf(0.5f) // 0..1
    var blomDynamicsBody by mutableFloatStateOf(0.5f) // 0..1
    var blomDynamicsAir by mutableFloatStateOf(0.4f) // 0..1
    var blomDynamicsMix by mutableFloatStateOf(1.0f) // 0..1

    // ADP Adaptive EQ X (32-Band Spectral Adaptive Equalizer)
    var adpEqBypass by mutableStateOf(false)
    var adpEqPresetId by mutableIntStateOf(0) // 0=AUTO
    var adpEqRecover by mutableFloatStateOf(0.55f) // 0..1
    var adpEqTame by mutableFloatStateOf(0.55f) // 0..1
    var adpEqBias by mutableFloatStateOf(0.0f) // -1..+1
    var adpEqBrighten by mutableFloatStateOf(0.0f) // -1..+1
    var adpEqHpfFreq by mutableFloatStateOf(20.0f) // 20..10000 Hz
    var adpEqLpfFreq by mutableFloatStateOf(20000.0f) // 200..20000 Hz
    var adpEqMsEnabled by mutableStateOf(true)
    var adpEqSideWidth by mutableFloatStateOf(1.0f) // 0..2
    var adpEqSideTameFactor by mutableFloatStateOf(0.6f) // 0..1
    var adpEqCalibrationId by mutableIntStateOf(0) // 0..5
    var adpEqCalibrationMix by mutableFloatStateOf(1.0f) // 0..1
    var adpEqLimiterEnabled by mutableStateOf(true)
    var adpEqCeilingDb by mutableFloatStateOf(-0.3f) // -6..0 dBFS
    var adpEqLimiterReleaseMs by mutableFloatStateOf(60.0f) // 10..300 ms
    var adpEqStereoMode by mutableIntStateOf(0) // 0=Classic M/S, 1=Haas/Air, 2=Dynamic Spread, 3=Center-Lock Velvet
    var adpEqStereoSpreadProfile by mutableIntStateOf(0) // 0=Full, 1=Bass-Safe >160Hz, 2=High Air >1.8kHz
    var adpEqMonoCompatEnabled by mutableStateOf(false)
    var adpEqRefTrackName by mutableStateOf("")
    var adpEqHasRefCurve by mutableStateOf(false)
    var adpEqRefCurve = FloatArray(32)

    // Puncher One (Module ID: 25)
    var puncherBypass by mutableStateOf(false)
    var puncherPunch by mutableFloatStateOf(0.5f) // 0.0 .. 2.0
    var puncherBias by mutableFloatStateOf(0.0f) // -1.0 .. +1.0
    var puncherCurve by mutableIntStateOf(2) // 0=Flat, 1=Exp, 2=S-Curve, 3=Log
    var puncherClipper by mutableStateOf(true)
    var puncherFilterMode by mutableIntStateOf(0) // 0=Full, 1=Only Kick, 2=Only Snare
    var puncherFilterIsolate by mutableStateOf(true)

    // Intensify (Module ID: 26)
    var intensifyBypass by mutableStateOf(false)
    var intensifyIntensity by mutableFloatStateOf(0.35f)   // 0.0 .. 1.0
    var intensifyBias by mutableFloatStateOf(0.00f)        // -1.0 .. +1.0
    var intensifyDetailMix by mutableFloatStateOf(0.65f)   // 0.0 .. 1.0
    var intensifyDrive by mutableFloatStateOf(0.25f)       // 0.0 .. 1.0
    var intensifySatMode by mutableIntStateOf(0)           // 0=Soft Tube, 1=Warm Tape, 2=Crisp Harmonic
    var intensifyDynPreserve by mutableFloatStateOf(0.70f) // 0.0 .. 1.0
    var intensifyCeilingDb by mutableFloatStateOf(-0.30f)  // -3.0 .. -0.1 dBFS

    // Perfect Ends (Module ID: 27 - Hi-Hat Band Mastering Processor)
    var perfectEndsBypass by mutableStateOf(false)
    var perfectEndsMode by mutableIntStateOf(0)          // 0=De-Ring, 1=Tape Velvet, 2=Transient Smooth
    var perfectEndsHatLowHz by mutableFloatStateOf(6000.0f)  // 4500 .. 10000 Hz
    var perfectEndsHatHighHz by mutableFloatStateOf(14000.0f)// 10000 .. 18000 Hz
    var perfectEndsSoftness by mutableFloatStateOf(0.45f)    // 0.0 .. 1.0
    var perfectEndsStereoWidth by mutableFloatStateOf(1.25f) // 0.0 .. 2.0
    var perfectEndsMix by mutableFloatStateOf(1.0f)          // 0.0 .. 1.0

    // Bloom Max Pro (Module ID: 28 - Adaptive STFT Spectral Contour & Variance Squash)
    var bloomMaxProBypass by mutableStateOf(false)
    var bloomAmount by mutableFloatStateOf(0.55f)            // 0.0 .. 1.0
    var bloomSquash by mutableFloatStateOf(0.40f)            // 0.0 .. 1.0
    var bloomTilt by mutableFloatStateOf(0.00f)              // -1.0 .. +1.0
    var bloomTransientFocus by mutableFloatStateOf(0.35f)    // 0.0 .. 1.0
    var bloomTargetBlend by mutableFloatStateOf(0.55f)       // 0.0 .. 1.0
    var bloomBiasLow by mutableFloatStateOf(0.00f)           // -1.0 .. +1.0
    var bloomBiasLoMid by mutableFloatStateOf(0.00f)         // -1.0 .. +1.0
    var bloomBiasHiMid by mutableFloatStateOf(0.00f)         // -1.0 .. +1.0
    var bloomBiasHigh by mutableFloatStateOf(0.00f)          // -1.0 .. +1.0
    var bloomHqRenderMode by mutableStateOf(false)

    val alignBandPhaseShift = mutableStateListOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f)
    val alignBandDelayMs = mutableStateListOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f)
    val alignBandStereoPreserve = mutableStateListOf(1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f)
    val alignBandBypass = mutableStateListOf(false, false, false, false, false, false)

    /**
     * Chain DSP Pro:
     * Configures the professional calibrated process order:
     * Stem (14) -> EQ (0) -> Compressor (1) -> Saturation (4) -> Clipper (2) -> Stereo (6) -> Limiter (3)
     */
    fun applyChainDspPro(updateNative: Boolean = true) {
        chainOrder.clear()
        chainOrder.addAll(listOf(0, 1, 4, 2, 6))
        if (updateNative) {
            try {
                DspNative.setDspChainOrder(chainOrder.toIntArray())
            } catch (ignored: Throwable) {}
        }

        // 0: EQ (EqualizerMS)
        eqBypass = false
        if (updateNative) {
            try { DspNative.setEqBypass(false) } catch (ignored: Throwable) {}
        }

        // 1: Compressor (RComp)
        compBypass = false
        compThresholdDb = -14.0f
        compRatio = 2.0f
        compAttackMs = 30.0f
        compReleaseMs = 120.0f
        compMakeupDb = 1.5f
        compThreshold = ((compThresholdDb + 60f) / 60f).coerceIn(0f, 1f)
        compAttack = ((compAttackMs - 0.1f) / 99.9f).coerceIn(0f, 1f)
        compRelease = ((compReleaseMs - 10f) / 990f).coerceIn(0f, 1f)
        compMakeup = ((compMakeupDb + 12f) / 36f).coerceIn(0f, 1f)
        RCompMemoryStore.syncFromAppState()
        if (updateNative) {
            try {
                DspNative.setCompBypass(false)
                DspNative.setCompThreshold(compThresholdDb)
                DspNative.setCompRatio(compRatio)
                DspNative.setCompAttack(compAttackMs)
                DspNative.setCompRelease(compReleaseMs)
                DspNative.setCompMakeup(compMakeupDb)
            } catch (ignored: Throwable) {}
        }

        // 4: Saturation (Smart Inflator)
        inflatorBypass = false
        inflatorDrive = 2.5f
        inflatorCurve = 0.45f
        inflatorMix = 100f
        if (updateNative) {
            try {
                DspNative.setInflatorBypass(false)
                DspNative.setInflatorDrive(inflatorDrive)
                DspNative.setInflatorCurve(inflatorCurve)
                DspNative.setInflatorMix(inflatorMix)
            } catch (ignored: Throwable) {}
        }

        // 2: Clipper (Free Clipper)
        clipperBypass = false
        clipperThreshold = 0.95f
        clipperSoftness = 0.15f
        if (updateNative) {
            try {
                DspNative.setClipperBypass(false)
                DspNative.setClipperThreshold(clipperThreshold)
                DspNative.setClipperSoftness(clipperSoftness)
            } catch (ignored: Throwable) {}
        }

        // 6: Stereo (Stereo Imager)
        imBypass = false
        imWidth[0] = 0.1f // Mono sub (0.1 * 2f = 0.2f)
        imWidth[1] = 0.5f // Natural mid (0.5 * 2f = 1.0f)
        imWidth[2] = 0.6f // Wide highs (0.6 * 2f = 1.2f)
        imMonomaker = 120f
        if (updateNative) {
            try {
                DspNative.setImagerBypass(false)
                DspNative.setImagerBandWidth(0, imWidth[0] * 2f)
                DspNative.setImagerBandWidth(1, imWidth[1] * 2f)
                DspNative.setImagerBandWidth(2, imWidth[2] * 2f)
                DspNative.setImagerMonomaker(imMonomaker)
            } catch (ignored: Throwable) {}
        }
    }

    // Oscilloscope & Visualizer Performance & Speed Tuning
    var scopeFpsMode by mutableIntStateOf(1) // 0=20 FPS (Eco), 1=30 FPS (Smooth Balanced), 2=45 FPS (Fluid)
    var scopeSpeedMultiplier by mutableFloatStateOf(1.0f) // 0.5x, 1.0x, 1.5x, 2.0x

    // Master Signal Chain Order: Launch with EMPTY chain by default for clean DSP state & zero processing
    val chainOrder = mutableStateListOf<Int>()

    // Render & Export Settings (Struct RenderSettings)
    var renderSettings by mutableStateOf(com.example.model.RenderSettings())
    var exportFolderUri by mutableStateOf<String?>(null)
    var exportFolderName by mutableStateOf<String?>(null)
    var renderCounter by mutableIntStateOf(1)
    var autoSaveToFolder by mutableStateOf(true)
    var lastImportedTrackName by mutableStateOf<String?>(null)
    var importedAudioPath by mutableStateOf<String?>(null)
    var audioSourceUri by mutableStateOf<String?>(null)
    var sourceSampleRate by mutableIntStateOf(44100)
    var sourceChannels by mutableIntStateOf(2)
    var isImportingAudio by mutableStateOf(false)
    var switchToMasteringScreenRequest by mutableIntStateOf(0)
    var showSmartAiMasteringDialog by mutableStateOf(false)

    data class AudioImportEvent(
        val filePath: String,
        val fileName: String,
        val sampleRate: Int,
        val channels: Int,
        val timestamp: Long = System.currentTimeMillis()
    )
    var audioImportEvent by mutableStateOf<AudioImportEvent?>(null)

    fun loadExportPreferences(context: Context) {
        try {
            val prefs = context.getSharedPreferences("dsp_export_prefs", Context.MODE_PRIVATE)
            exportFolderUri = prefs.getString("export_folder_uri", null)
            exportFolderName = prefs.getString("export_folder_name", null)
            renderCounter = prefs.getInt("render_counter", 1)
            autoSaveToFolder = prefs.getBoolean("auto_save_to_folder", true)

            val interp = prefs.getInt("render_interp_points", 500)
            val osModeStr = prefs.getString("render_oversampling", com.example.model.OversamplingMode.X8.name)
            val waveDetailStr = prefs.getString("render_waveform_detail", com.example.model.WaveformDetailLevel.HIGH.name)
            val formatStr = prefs.getString("render_export_format", com.example.model.AudioExportFormat.WAV.name)
            val outputOptStr = prefs.getString("render_output_option", com.example.model.RenderOutputOption.SAVE_LOCAL_STORAGE.name)
            val osMode = try { com.example.model.OversamplingMode.valueOf(osModeStr ?: "X8") } catch (e: Exception) { com.example.model.OversamplingMode.X8 }
            val waveDetail = try { com.example.model.WaveformDetailLevel.valueOf(waveDetailStr ?: "HIGH") } catch (e: Exception) { com.example.model.WaveformDetailLevel.HIGH }
            val format = try { com.example.model.AudioExportFormat.valueOf(formatStr ?: "WAV") } catch (e: Exception) { com.example.model.AudioExportFormat.WAV }
            val outputOpt = try { com.example.model.RenderOutputOption.valueOf(outputOptStr ?: "SAVE_LOCAL_STORAGE") } catch (e: Exception) { com.example.model.RenderOutputOption.SAVE_LOCAL_STORAGE }
            renderSettings = com.example.model.RenderSettings(
                interpolationPoints = interp,
                oversamplingMode = osMode,
                waveformDetailLevel = waveDetail,
                exportFormat = format,
                outputOption = outputOpt
            )
            exportFormat = format
            DspNative.setRenderSettings(renderSettings.interpolationPoints, renderSettings.oversamplingMode.multiplier)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    var exportFormat by mutableStateOf(com.example.model.AudioExportFormat.WAV)
    var isExporting by mutableStateOf(false)
    var exportProgress by mutableFloatStateOf(0f)
    var exportCurrentStepLabel by mutableStateOf("1/6 • Carregando Áudio Fonte")

    fun saveExportPreferences(context: Context) {
        try {
            val prefs = context.getSharedPreferences("dsp_export_prefs", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("export_folder_uri", exportFolderUri)
                .putString("export_folder_name", exportFolderName)
                .putInt("render_counter", renderCounter)
                .putBoolean("auto_save_to_folder", autoSaveToFolder)
                .putInt("render_interp_points", renderSettings.interpolationPoints)
                .putString("render_oversampling", renderSettings.oversamplingMode.name)
                .putString("render_waveform_detail", renderSettings.waveformDetailLevel.name)
                .putString("render_export_format", exportFormat.name)
                .putString("render_output_option", renderSettings.outputOption.name)
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadCompressorPreferences(context: Context) {
        RCompMemoryStore.init(context)
    }

    fun saveCompressorPreferences(context: Context) {
        RCompMemoryStore.saveToPreferences(context)
    }

    fun generateSmartRenderName(
        sampleRate: Int,
        bitDepth: Int,
        baseName: String = "Render Master",
        format: com.example.model.AudioExportFormat = exportFormat
    ): String {
        val rateFormatted = when (sampleRate) {
            44100 -> "44.1kHz"
            48000 -> "48kHz"
            88200 -> "88.2kHz"
            96000 -> "96kHz"
            192000 -> "192kHz"
            else -> "${sampleRate / 1000f}kHz"
        }
        val qualityTag = when (format) {
            com.example.model.AudioExportFormat.WAV -> "${bitDepth}bit"
            com.example.model.AudioExportFormat.FLAC -> "${bitDepth}bit Lossless"
            com.example.model.AudioExportFormat.MP3 -> "320kbps HQ"
        }
        val prefix = if (baseName.isNotBlank()) baseName.trim() else "Render Master"
        return "$prefix $renderCounter ($rateFormatted, $qualityTag).${format.extension}"
    }
}

class MainActivity : ComponentActivity() {
    private var enginePausedByLifecycle = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppState.loadExportPreferences(this)
        AppState.loadVisualThemePreferences(this)
        AppState.loadCompressorPreferences(this)
        LayoutManager.loadLayoutPreferences(this)
        com.example.ui.WallpaperManager.loadSavedWallpaper(this)
        com.example.music.MusicFolderManager.init(this)
        DspNative.startEngine()

        // Initialize Autosave and handle Crash/Session Recovery or Post-Render Clean Startup
        com.example.project.AutosaveManager.init(this)
        val restoredSession = com.example.project.AutosaveManager.onAppStartup(this)
        // Preserve memorized R-Comp EQ/compressor state on clean startup when no active session was restored
        if (!restoredSession && RCompMemoryStore.hasSavedUserPreferences(this)) {
            RCompMemoryStore.loadFromPreferences(this)
        }

        // Automatically process incoming Audio Share Intent on cold start
        handleIncomingAudioIntent(intent)

        setContent {
            MyApplicationTheme(appVisualTheme = AppState.currentVisualTheme) {
                MainScreen(this)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (enginePausedByLifecycle && DspNative.isNativeLoaded) {
            enginePausedByLifecycle = false
            DspNative.resumeEngine()
        }
    }

    override fun onPause() {
        super.onPause()
        AppState.saveCompressorPreferences(this)
        com.example.project.AutosaveManager.performAutosave(this)
    }

    override fun onStop() {
        super.onStop()
        AppState.saveCompressorPreferences(this)
        com.example.project.AutosaveManager.performAutosave(this)
        if (!AppState.isAudioPlaying && !AppState.isExporting && DspNative.isNativeLoaded) {
            DspNative.pauseEngine()
            enginePausedByLifecycle = true
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Automatically process incoming Audio Share Intent on resume/warm start
        handleIncomingAudioIntent(intent)
    }

    private fun handleIncomingAudioIntent(incomingIntent: Intent?) {
        if (AudioShareManager.isAudioIntent(incomingIntent)) {
            DspNative.clearAudio()
            com.example.project.ProjectSerializer.resetToCleanState()
            AppState.isImportingAudio = true
            AudioShareManager.handleSharedAudioIntent(this, incomingIntent) { result ->
                AppState.isImportingAudio = false
                when (result) {
                    is AudioImportResult.Success -> {
                        AppState.switchToMasteringScreenRequest++
                        Toast.makeText(
                            this,
                            "✓ Áudio importado: ${result.originalFileName}\n(${result.sampleRate} Hz, ${if (result.channels == 2) "Stereo" else "Mono"})",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    is AudioImportResult.Error -> {
                        Toast.makeText(this, "⚠ ${result.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!AppState.isExporting) {
            DspNative.stopEngine()
        }
    }
}

fun copyUriToTempFile(context: Context, uri: Uri): String? {
    try {
        val (fileName, ext) = AudioShareManager.getAudioMetadata(context, uri)
        val cleanBase = fileName.substringBeforeLast(".")
        if (cleanBase.isNotBlank()) {
            AppState.lastImportedTrackName = cleanBase
        }

        val cachedFile = AudioShareManager.copyToInternalCache(context, uri, ext) ?: return null
        val lowerExt = ext.lowercase(java.util.Locale.ROOT)
        val isDirectFormat = lowerExt == ".wav" || lowerExt == ".mp3" || lowerExt == ".flac"

        if (!isDirectFormat) {
            val decodedWav = File(cachedFile.parentFile, "${cachedFile.nameWithoutExtension}_decoded.wav")
            if (AudioDecoder.decodeToWav(context, cachedFile, decodedWav)) {
                return decodedWav.absolutePath
            }
        }

        return cachedFile.absolutePath
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return null
}

data class BatchItem(val uri: Uri, val name: String, var status: String = "Pending")

class DspModuleState(
    val id: Int,
    val name: String,
    val icon: ImageVector,
    initialBypassed: Boolean = false,
    val isScript: Boolean = false,
    var scriptCode: String = "",
    var parsedSliders: List<ScriptSlider> = emptyList(),
    val instanceId: String = java.util.UUID.randomUUID().toString(),
    val slotId: Int = 0
) {
    var bypassed by mutableStateOf(initialBypassed)
    val params = mutableStateMapOf<String, Float>()
    val stringParams = mutableStateMapOf<String, String>()
    val instanceAny = mutableStateMapOf<String, Any>()
    var paramVersion by mutableIntStateOf(0)

    fun copy(
        id: Int = this.id,
        name: String = this.name,
        icon: ImageVector = this.icon,
        bypassed: Boolean = this.bypassed,
        isScript: Boolean = this.isScript,
        scriptCode: String = this.scriptCode,
        parsedSliders: List<ScriptSlider> = this.parsedSliders,
        instanceId: String = java.util.UUID.randomUUID().toString(),
        slotId: Int = this.slotId
    ): DspModuleState {
        val newState = DspModuleState(id, name, icon, bypassed, isScript, scriptCode, parsedSliders, instanceId, slotId)
        newState.params.putAll(this.params)
        newState.stringParams.putAll(this.stringParams)
        return newState
    }
}

data class ScriptSlider(val id: Int, val name: String, val minValue: Float, val maxValue: Float, val def: Float, var current: Float)

fun syncNativeSignalChain(modules: List<DspModuleState>) {
    if (!DspNative.isNativeLoaded) return
    val ids = IntArray(modules.size) { modules[it].id }
    val slots = IntArray(modules.size) { modules[it].slotId }
    val bypasses = BooleanArray(modules.size) { modules[it].bypassed }
    try {
        DspNative.setDspChainOrderWithSlots(ids, slots, bypasses)
    } catch (_: Throwable) {}
}

// Helper to generate fresh module states per instance in chain
fun createDspModuleState(
    id: Int,
    bypassed: Boolean = false,
    instanceId: String = java.util.UUID.randomUUID().toString(),
    slotId: Int = 0,
    useAppStateDefaults: Boolean = (slotId == 0)
): DspModuleState {
    val state = when (id) {
        0 -> DspModuleState(0, "Tonal EQ\n(M/S)", Icons.Default.GraphicEq, bypassed, instanceId = instanceId, slotId = slotId)
        1 -> DspModuleState(1, "RComp\n(Opto/VCA)", Icons.Default.BarChart, bypassed, instanceId = instanceId, slotId = slotId)
        2 -> DspModuleState(2, "Free\nClipper", Icons.Default.Sensors, bypassed, instanceId = instanceId, slotId = slotId)
        4 -> DspModuleState(4, "Smart\nInflator", Icons.Default.ElectricBolt, bypassed, instanceId = instanceId, slotId = slotId)
        5 -> DspModuleState(5, "MB\nExciter", Icons.Rounded.Analytics, bypassed, instanceId = instanceId, slotId = slotId)
        6 -> DspModuleState(6, "Stereo\nImager", Icons.Default.SurroundSound, bypassed, instanceId = instanceId, slotId = slotId)
        7 -> DspModuleState(7, "Spectral\nEQ", Icons.Default.GraphicEq, bypassed, instanceId = instanceId, slotId = slotId)
        8 -> DspModuleState(8, "MB\nDynamics", Icons.Default.Tune, bypassed, instanceId = instanceId, slotId = slotId)
        9 -> DspModuleState(9, "JSFX\nScript", Icons.Default.Code, bypassed, isScript = true, instanceId = instanceId, slotId = slotId)
        10 -> DspModuleState(10, "Transient\nEnhancer", Icons.Default.SurroundSound, bypassed, instanceId = instanceId, slotId = slotId)
        11 -> DspModuleState(11, "Montarbo\nDSP Pro", Icons.Default.Tune, bypassed, instanceId = instanceId, slotId = slotId)
        12 -> DspModuleState(12, "IR\nConvolver", Icons.Default.SurroundSound, bypassed, instanceId = instanceId, slotId = slotId)
        13 -> DspModuleState(13, "V3\nSpectral", Icons.Default.GraphicEq, bypassed, instanceId = instanceId, slotId = slotId)
        15 -> DspModuleState(15, "Neural\nTransient", Icons.Default.Bolt, bypassed, instanceId = instanceId, slotId = slotId)
        16 -> DspModuleState(16, "Spiff\nTexture", Icons.Default.GraphicEq, bypassed, instanceId = instanceId, slotId = slotId)
        17 -> DspModuleState(17, "Vulf\nCompressor", Icons.Default.Tune, bypassed, instanceId = instanceId, slotId = slotId)
        18 -> DspModuleState(18, "Align\nPhase", Icons.Default.CompareArrows, bypassed, instanceId = instanceId, slotId = slotId)
        19 -> DspModuleState(19, "OTT\nMultiband", Icons.Default.Tune, bypassed, instanceId = instanceId, slotId = slotId)
        20 -> DspModuleState(20, "TryCompress\n(Tube)", Icons.Default.Speed, bypassed, instanceId = instanceId, slotId = slotId)
        21 -> DspModuleState(21, "SmartComp\n(Auto)", Icons.Default.GraphicEq, bypassed, instanceId = instanceId, slotId = slotId)
        22 -> DspModuleState(22, "BlomDyn\n(Expander)", Icons.Default.AutoAwesome, bypassed, instanceId = instanceId, slotId = slotId)
        23 -> DspModuleState(23, "Ultimate\nComp", Icons.Default.GraphicEq, bypassed, instanceId = instanceId, slotId = slotId)
        24 -> DspModuleState(24, "ADP\nAdaptive EQ X", Icons.Default.AutoFixHigh, bypassed, instanceId = instanceId, slotId = slotId)
        25 -> DspModuleState(25, "Puncher\nOne", Icons.Default.Bolt, bypassed, instanceId = instanceId, slotId = slotId)
        26 -> DspModuleState(26, "Intensify\nDensity", Icons.Default.AutoAwesome, bypassed, instanceId = instanceId, slotId = slotId)
        27 -> DspModuleState(27, "Perfect\nEnds", Icons.Default.AutoFixHigh, bypassed, instanceId = instanceId, slotId = slotId)
        28 -> DspModuleState(28, "Bloom Max\nPro", Icons.Default.AutoAwesome, bypassed, instanceId = instanceId, slotId = slotId)
        else -> DspModuleState(id, "Plugin\n#$id", Icons.Default.Tune, bypassed, instanceId = instanceId, slotId = slotId)
    }

    // Initialize clean defaults for cloned instances (slotId > 0) or AppState defaults for primary instances
    when (id) {
        1 -> {
            state.params["threshold"] = if (useAppStateDefaults) AppState.compThresholdDb else 0.0f
            state.params["ratio"] = if (useAppStateDefaults) AppState.compRatio else 1.0f
            state.params["attack"] = if (useAppStateDefaults) AppState.compAttackMs else 5.0f
            state.params["release"] = if (useAppStateDefaults) AppState.compReleaseMs else 80.0f
            state.params["makeup"] = if (useAppStateDefaults) AppState.compMakeupDb else 0.0f
            state.params["knee"] = if (useAppStateDefaults) AppState.compKneeDb else 0.0f
            state.params["lookaheadMs"] = if (useAppStateDefaults) AppState.compLookaheadMs else 0.0f
            state.params["lookaheadEnabled"] = if (useAppStateDefaults) (if (AppState.compLookaheadEnabled) 1f else 0f) else 0f
            state.params["timeFreqMode"] = if (useAppStateDefaults) AppState.compTimeFreqMode.toFloat() else 1f
            state.params["granularityMode"] = if (useAppStateDefaults) AppState.compGranularityMode.toFloat() else 1f
            state.params["granularity"] = if (useAppStateDefaults) AppState.compGranularity else 0.0f
            state.params["mix"] = if (useAppStateDefaults) AppState.compMix else 100.0f
            state.params["stereoLink"] = if (useAppStateDefaults) AppState.compStereoLink else 100.0f
            state.params["autoMakeup"] = if (useAppStateDefaults) (if (AppState.compAutoMakeup) 1f else 0f) else 0f
            state.params["sidechainHpf"] = if (useAppStateDefaults) AppState.compSidechainHpf else 30.0f
        }
        10 -> {
            state.params["lowMidFreq"] = if (useAppStateDefaults) AppState.tseLowMidFreq else 200f
            state.params["midHighFreq"] = if (useAppStateDefaults) AppState.tseMidHighFreq else 2500f
            state.params["slope"] = if (useAppStateDefaults) AppState.tseCrossoverSlope.toFloat() else 0f
            state.params["sensitivity"] = if (useAppStateDefaults) AppState.tseSensitivity else 1.5f
            state.params["threshold"] = if (useAppStateDefaults) AppState.tseThreshold else -24f
            state.params["decayMs"] = if (useAppStateDefaults) AppState.tseTransientDecayMs else 50f
            state.params["widthLow"] = if (useAppStateDefaults) AppState.tseBandWidths.getOrElse(0) { 1.0f } else 1.0f
            state.params["widthMid"] = if (useAppStateDefaults) AppState.tseBandWidths.getOrElse(1) { 1.6f } else 1.6f
            state.params["widthHigh"] = if (useAppStateDefaults) AppState.tseBandWidths.getOrElse(2) { 2.0f } else 2.0f
            state.params["phaseThresh"] = if (useAppStateDefaults) AppState.tsePhaseSafetyThreshold else 0.0f
            state.params["phaseEnabled"] = if (useAppStateDefaults) (if (AppState.tsePhaseSafetyEnabled) 1f else 0f) else 1f
            state.params["blend"] = if (useAppStateDefaults) AppState.tseBlend else 1.0f
        }
        11 -> {
            state.params["lowMidFreq"] = if (useAppStateDefaults) AppState.mbProLowMidFreq else 250f
            state.params["midHighFreq"] = if (useAppStateDefaults) AppState.mbProMidHighFreq else 3500f
            state.params["crossoverMode"] = if (useAppStateDefaults) AppState.mbProCrossoverMode.toFloat() else 0f
            state.params["lookaheadMs"] = if (useAppStateDefaults) AppState.mbProLookaheadMs else 0f
            state.params["masterMix"] = if (useAppStateDefaults) AppState.mbProMasterMix else 1f
            state.params["limiterEnabled"] = if (useAppStateDefaults) (if (AppState.mbProLimiterEnabled) 1f else 0f) else 1f
            state.params["limiterCeiling"] = if (useAppStateDefaults) AppState.mbProLimiterCeiling else -0.1f
            state.params["limiterRelease"] = if (useAppStateDefaults) AppState.mbProLimiterRelease else 50f
            val defSat = listOf(2f, 1f, 0f)
            val defDrive = listOf(0.2f, 0.35f, 0.55f)
            val defAtk = listOf(10f, 15f, 20f)
            for (b in 0..2) {
                state.params["satType$b"] = if (useAppStateDefaults) AppState.mbProSatType[b].toFloat() else defSat[b]
                state.params["drive$b"] = if (useAppStateDefaults) AppState.mbProDrive[b] else defDrive[b]
                state.params["thresh$b"] = if (useAppStateDefaults) AppState.mbProThreshold[b] else 0f
                state.params["ratio$b"] = if (useAppStateDefaults) AppState.mbProRatio[b] else 2f
                state.params["attack$b"] = if (useAppStateDefaults) AppState.mbProAttack[b] else defAtk[b]
                state.params["release$b"] = if (useAppStateDefaults) AppState.mbProRelease[b] else 100f
                state.params["mix$b"] = if (useAppStateDefaults) AppState.mbProMix[b] else 1f
                state.params["bp$b"] = if (useAppStateDefaults) (if (AppState.mbProBandBypass[b]) 1f else 0f) else 0f
                state.params["mute$b"] = if (useAppStateDefaults) (if (AppState.mbProBandMute[b]) 1f else 0f) else 0f
                state.params["solo$b"] = if (useAppStateDefaults) (if (AppState.mbProBandSolo[b]) 1f else 0f) else 0f
                state.params["tapeColor$b"] = if (useAppStateDefaults) AppState.mbProTapeColor[b] else 0f
                state.params["reelSpeed$b"] = if (useAppStateDefaults) AppState.mbProReelSpeed[b].toFloat() else 1f
            }
        }
        5 -> {
            state.params["freqLowMid"] = if (useAppStateDefaults) AppState.tsFreqLowMid else 250f
            state.params["freqMidHigh"] = if (useAppStateDefaults) AppState.tsFreqMidHigh else 3500f
            state.params["sensitivity"] = if (useAppStateDefaults) AppState.tsSensitivity else 1.0f
            state.params["lookaheadMs"] = if (useAppStateDefaults) AppState.tsLookaheadMs else 0.0f
            state.params["attackMs"] = if (useAppStateDefaults) AppState.tsAttackMs else 1.5f
            state.params["releaseMs"] = if (useAppStateDefaults) AppState.tsReleaseMs else 50.0f
        }
        20 -> {
            state.params["gr"] = if (useAppStateDefaults) AppState.tryCompressGr else 0.25f
            state.params["recovery"] = if (useAppStateDefaults) AppState.tryCompressRecovery else 200f
            state.params["recAuto"] = if (useAppStateDefaults) (if (AppState.tryCompressRecAuto) 1f else 0f) else 1f
            state.params["mix"] = if (useAppStateDefaults) AppState.tryCompressMix else 1.0f
            state.params["outDb"] = if (useAppStateDefaults) AppState.tryCompressOutDb else 0.0f
            state.params["detector"] = if (useAppStateDefaults) AppState.tryCompressDetector.toFloat() else 0f
            state.params["voicing"] = if (useAppStateDefaults) AppState.tryCompressVoicing.toFloat() else 0f
        }
        21 -> {
            state.params["amount"] = if (useAppStateDefaults) AppState.smartCompAmount else 0.35f
            state.params["drive"] = if (useAppStateDefaults) AppState.smartCompDrive else 0.15f
            state.params["mix"] = if (useAppStateDefaults) AppState.smartCompMix else 1.0f
            state.params["hpf"] = if (useAppStateDefaults) AppState.smartCompHpf else 20.0f
            state.params["lpf"] = if (useAppStateDefaults) AppState.smartCompLpf else 20000.0f
            state.params["focusFreq"] = if (useAppStateDefaults) AppState.smartCompFocusFreq else 1000.0f
            state.params["focusGain"] = if (useAppStateDefaults) AppState.smartCompFocusGain else 0.0f
            state.params["mode"] = if (useAppStateDefaults) AppState.smartCompMode.toFloat() else 0f
        }
        22 -> {
            state.params["amount"] = if (useAppStateDefaults) AppState.blomDynamicsAmount else 0.30f
            state.params["punch"] = if (useAppStateDefaults) AppState.blomDynamicsPunch else 0.35f
            state.params["body"] = if (useAppStateDefaults) AppState.blomDynamicsBody else 0.25f
            state.params["air"] = if (useAppStateDefaults) AppState.blomDynamicsAir else 0.30f
            state.params["mix"] = if (useAppStateDefaults) AppState.blomDynamicsMix else 1.0f
        }
        24 -> {
            state.params["presetId"] = if (useAppStateDefaults) AppState.adpEqPresetId.toFloat() else 0f
            state.params["recover"] = if (useAppStateDefaults) AppState.adpEqRecover else 0.55f
            state.params["tame"] = if (useAppStateDefaults) AppState.adpEqTame else 0.55f
            state.params["bias"] = if (useAppStateDefaults) AppState.adpEqBias else 0.0f
            state.params["brighten"] = if (useAppStateDefaults) AppState.adpEqBrighten else 0.0f
            state.params["hpfFreq"] = if (useAppStateDefaults) AppState.adpEqHpfFreq else 20.0f
            state.params["lpfFreq"] = if (useAppStateDefaults) AppState.adpEqLpfFreq else 20000.0f
            state.params["msEnabled"] = if (useAppStateDefaults) (if (AppState.adpEqMsEnabled) 1f else 0f) else 1f
            state.params["sideWidth"] = if (useAppStateDefaults) AppState.adpEqSideWidth else 1.0f
            state.params["sideTameFactor"] = if (useAppStateDefaults) AppState.adpEqSideTameFactor else 0.6f
            state.params["calibrationId"] = if (useAppStateDefaults) AppState.adpEqCalibrationId.toFloat() else 0f
            state.params["calibrationMix"] = if (useAppStateDefaults) AppState.adpEqCalibrationMix else 1.0f
            state.params["limiterEnabled"] = if (useAppStateDefaults) (if (AppState.adpEqLimiterEnabled) 1f else 0f) else 1f
            state.params["ceilingDb"] = if (useAppStateDefaults) AppState.adpEqCeilingDb else -0.3f
            state.params["limiterReleaseMs"] = if (useAppStateDefaults) AppState.adpEqLimiterReleaseMs else 60.0f
            state.params["stereoMode"] = if (useAppStateDefaults) AppState.adpEqStereoMode.toFloat() else 0f
            state.params["stereoSpreadProfile"] = if (useAppStateDefaults) AppState.adpEqStereoSpreadProfile.toFloat() else 0f
            state.params["monoCompatEnabled"] = if (useAppStateDefaults) (if (AppState.adpEqMonoCompatEnabled) 1f else 0f) else 0f
        }
        25 -> {
            state.params["punch"] = if (useAppStateDefaults) AppState.puncherPunch else 0.5f
            state.params["bias"] = if (useAppStateDefaults) AppState.puncherBias else 0.0f
            state.params["curveIndex"] = if (useAppStateDefaults) AppState.puncherCurve.toFloat() else 2.0f
            state.params["clipperEnabled"] = if (useAppStateDefaults) (if (AppState.puncherClipper) 1f else 0f) else 1f
            state.params["filterMode"] = if (useAppStateDefaults) AppState.puncherFilterMode.toFloat() else 0f
            state.params["filterIsolate"] = if (useAppStateDefaults) (if (AppState.puncherFilterIsolate) 1f else 0f) else 1f
        }
        26 -> {
            state.params["intensity"] = if (useAppStateDefaults) AppState.intensifyIntensity else 0.35f
            state.params["bias"] = if (useAppStateDefaults) AppState.intensifyBias else 0.00f
            state.params["detailMix"] = if (useAppStateDefaults) AppState.intensifyDetailMix else 0.65f
            state.params["drive"] = if (useAppStateDefaults) AppState.intensifyDrive else 0.25f
            state.params["satMode"] = if (useAppStateDefaults) AppState.intensifySatMode.toFloat() else 0.0f
            state.params["dynPreserve"] = if (useAppStateDefaults) AppState.intensifyDynPreserve else 0.70f
            state.params["ceilingDb"] = if (useAppStateDefaults) AppState.intensifyCeilingDb else -0.30f
        }
        27 -> {
            state.params["mode"] = if (useAppStateDefaults) AppState.perfectEndsMode.toFloat() else 0f
            state.params["hatLowHz"] = if (useAppStateDefaults) AppState.perfectEndsHatLowHz else 6000.0f
            state.params["hatHighHz"] = if (useAppStateDefaults) AppState.perfectEndsHatHighHz else 14000.0f
            state.params["softness"] = if (useAppStateDefaults) AppState.perfectEndsSoftness else 0.45f
            state.params["stereoWidth"] = if (useAppStateDefaults) AppState.perfectEndsStereoWidth else 1.25f
            state.params["mix"] = if (useAppStateDefaults) AppState.perfectEndsMix else 1.0f
        }
        28 -> {
            state.params["amount"] = if (useAppStateDefaults) AppState.bloomAmount else 0.55f
            state.params["squash"] = if (useAppStateDefaults) AppState.bloomSquash else 0.40f
            state.params["tilt"] = if (useAppStateDefaults) AppState.bloomTilt else 0.00f
            state.params["transientFocus"] = if (useAppStateDefaults) AppState.bloomTransientFocus else 0.35f
            state.params["targetBlend"] = if (useAppStateDefaults) AppState.bloomTargetBlend else 0.55f
            state.params["biasLow"] = if (useAppStateDefaults) AppState.bloomBiasLow else 0.00f
            state.params["biasLoMid"] = if (useAppStateDefaults) AppState.bloomBiasLoMid else 0.00f
            state.params["biasHiMid"] = if (useAppStateDefaults) AppState.bloomBiasHiMid else 0.00f
            state.params["biasHigh"] = if (useAppStateDefaults) AppState.bloomBiasHigh else 0.00f
            state.params["hqRenderMode"] = if (useAppStateDefaults) (if (AppState.bloomHqRenderMode) 1f else 0f) else 0f
        }
    }
    return state
}

@Composable
fun StudioHeaderNavTabs(
    currentPage: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val visualTheme = AppState.currentVisualTheme
    val isAero = visualTheme == com.example.ui.theme.AppVisualTheme.AERO_GLASS || visualTheme == com.example.ui.theme.AppVisualTheme.IOS26_GLASS || AppState.bgUri != null
    val containerBg = when (visualTheme) {
        com.example.ui.theme.AppVisualTheme.M3_SLIM -> Color(0xFF141A22)
        com.example.ui.theme.AppVisualTheme.M3_OLED -> Color(0xFF000000)
        com.example.ui.theme.AppVisualTheme.M3_MATTE -> Color(0xFF21242B)
        com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> Color(0xFF282C34)
        com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> Color(0xFFFFFFFF)
        com.example.ui.theme.AppVisualTheme.AERO_GLASS, com.example.ui.theme.AppVisualTheme.IOS26_GLASS -> Color(0x30121C2A)
        com.example.ui.theme.AppVisualTheme.DARK_OLED -> Color(0xFF0C0E14)
        com.example.ui.theme.AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> Color(0xFF141828)
    }
    val containerBorder = when (visualTheme) {
        com.example.ui.theme.AppVisualTheme.M3_SLIM -> Color(0xFF2B3544)
        com.example.ui.theme.AppVisualTheme.M3_OLED -> Color(0xFF1A2232)
        com.example.ui.theme.AppVisualTheme.M3_MATTE -> Color(0xFF3A3F4B)
        com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> Color(0xFF4A5260)
        com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> Color(0xFFE2E8F0)
        com.example.ui.theme.AppVisualTheme.AERO_GLASS, com.example.ui.theme.AppVisualTheme.IOS26_GLASS -> Color(0x60FFFFFF)
        com.example.ui.theme.AppVisualTheme.DARK_OLED -> Color(0xFF1E2332)
        com.example.ui.theme.AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> Color(0xFF4C587D)
    }

    val tabsContent = @Composable {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                Pair("MASTER CHAIN", Icons.Default.Tune),
                Pair("MULTI-TRACK MIXER", Icons.Default.Equalizer)
            )

            tabs.forEachIndexed { index, (title, icon) ->
                val isSelected = currentPage == index
                val activeBg = when (visualTheme) {
                    com.example.ui.theme.AppVisualTheme.M3_SLIM -> {
                        if (isSelected) Color(0xFF38BDF8).copy(alpha = 0.16f) else Color(0xFF141A22)
                    }
                    com.example.ui.theme.AppVisualTheme.M3_OLED -> {
                        if (isSelected) Color(0xFF38BDF8).copy(alpha = 0.16f) else Color(0xFF05070A)
                    }
                    com.example.ui.theme.AppVisualTheme.M3_MATTE -> {
                        if (isSelected) Color(0xFFA8C7FA).copy(alpha = 0.18f) else Color(0xFF252830)
                    }
                    com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> {
                        if (isSelected) Color(0xFF3880E0) else Color(0xFF323742)
                    }
                    com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> {
                        if (isSelected) Color(0xFFE0F2FE) else Color(0xFFFAFAFA)
                    }
                    com.example.ui.theme.AppVisualTheme.AERO_GLASS, com.example.ui.theme.AppVisualTheme.IOS26_GLASS -> {
                        if (isSelected) Color(0x4038BDF8) else Color(0x20FFFFFF)
                    }
                    com.example.ui.theme.AppVisualTheme.DARK_OLED -> {
                        if (isSelected) AppState.invertedAccentColor.copy(alpha = 0.16f) else Color(0xFF131620)
                    }
                    com.example.ui.theme.AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> {
                        if (isSelected) Color(0xFF22C55E).copy(alpha = 0.20f) else Color(0xFF090B12)
                    }
                }
                val activeBorder = when (visualTheme) {
                    com.example.ui.theme.AppVisualTheme.M3_SLIM -> {
                        if (isSelected) Color(0xFF38BDF8) else Color(0xFF2B3544)
                    }
                    com.example.ui.theme.AppVisualTheme.M3_OLED -> {
                        if (isSelected) Color(0xFF38BDF8) else Color(0xFF1A2232)
                    }
                    com.example.ui.theme.AppVisualTheme.M3_MATTE -> {
                        if (isSelected) Color(0xFFA8C7FA) else Color(0xFF3A3F4B)
                    }
                    com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> {
                        if (isSelected) Color(0xFF1B4E94) else Color(0xFF4A5260)
                    }
                    com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> {
                        if (isSelected) AppState.invertedAccentColor else Color(0xFFE2E8F0)
                    }
                    com.example.ui.theme.AppVisualTheme.AERO_GLASS, com.example.ui.theme.AppVisualTheme.IOS26_GLASS -> {
                        if (isSelected) Color(0xFF38BDF8) else Color(0x40FFFFFF)
                    }
                    com.example.ui.theme.AppVisualTheme.DARK_OLED -> {
                        if (isSelected) AppState.invertedAccentColor else Color(0xFF222736)
                    }
                    com.example.ui.theme.AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> {
                        if (isSelected) Color(0xFF22C55E) else Color(0xFF4C587D)
                    }
                }
                val activeText = when (visualTheme) {
                    com.example.ui.theme.AppVisualTheme.M3_SLIM -> {
                        if (isSelected) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                    }
                    com.example.ui.theme.AppVisualTheme.M3_OLED -> {
                        if (isSelected) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                    }
                    com.example.ui.theme.AppVisualTheme.M3_MATTE -> {
                        if (isSelected) Color(0xFFA8C7FA) else Color(0xFFA8B0BE)
                    }
                    com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> {
                        if (isSelected) Color.White else Color(0xFFB0B9C6)
                    }
                    com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> {
                        if (isSelected) com.example.ui.theme.WhiteStudioTextPrimary else Color(0xFF64748B)
                    }
                    com.example.ui.theme.AppVisualTheme.AERO_GLASS, com.example.ui.theme.AppVisualTheme.IOS26_GLASS -> {
                        if (isSelected) Color.White else Color(0xFFD8E4F0)
                    }
                    com.example.ui.theme.AppVisualTheme.DARK_OLED -> {
                        if (isSelected) AppState.invertedAccentColor else Color(0xFF828F9E)
                    }
                    com.example.ui.theme.AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> {
                        if (isSelected) Color(0xFF22C55E) else Color(0xFF8895A8)
                    }
                }

                Surface(
                    onClick = { onTabSelected(index) },
                    shape = if (visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT) RoundedCornerShape(0.dp) else RoundedCornerShape(8.dp),
                    color = activeBg,
                    border = BorderStroke(1.dp, activeBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = activeText,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = title,
                            color = activeText,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.6.sp
                        )
                    }
                }
            }
        }
    }

    if (isAero) {
        com.example.ui.theme.AeroGlassSurface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(0.dp),
            blurRadius = 16.dp,
            tint = Color(0x30101824),
            border = BorderStroke(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color(0x60FFFFFF), Color(0x15FFFFFF), Color(0x35000000))
                )
            )
        ) {
            tabsContent()
        }
    } else {
        Surface(
            color = containerBg,
            border = BorderStroke(1.dp, containerBorder),
            modifier = modifier.fillMaxWidth()
        ) {
            tabsContent()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(context: Context) {
    var selectedModuleIndex by remember { mutableStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    val playbackProgressState = remember { mutableFloatStateOf(0f) }
    var showAddPluginDialog by remember { mutableStateOf(false) }
    var insertPluginIndex by remember { mutableStateOf<Int?>(null) }
    val coroutineScope = rememberCoroutineScope()

    // Multi-track Mixer State (Starts clean with 0 tracks to save RAM)
    val mixerTracks = remember {
        mutableStateListOf<MixerTrackState>()
    }
    LaunchedEffect(mixerTracks.size) {
        AppState.availableTrackNames = mixerTracks.map { it.name }
    }
    val appPagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })

    // Runtime Permission for Background Notifications & Beep (Android 13+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        android.util.Log.i("MainActivity", "Notification permission result: $isGranted")
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Modules State ordered by Master Signal Chain Order
    val modules = remember {
        mutableStateListOf<DspModuleState>().apply {
            val seen = mutableSetOf<Int>()
            AppState.chainOrder.forEach { id ->
                val slotId = if (seen.add(id)) 0 else AudioEngineManager.allocateNextSlotId()
                add(createDspModuleState(id, false, slotId = slotId, useAppStateDefaults = (slotId == 0)))
            }
        }
    }

    // Synchronize initial bypass states directly to native engine on launch
    LaunchedEffect(Unit) {
        DspNative.setEqBypass(AppState.eqBypass)
        DspNative.setCompBypass(AppState.compBypass)
        DspNative.setCompThreshold(AppState.compThresholdDb)
        DspNative.setCompRatio(AppState.compRatio)
        DspNative.setCompAttack(AppState.compAttackMs)
        DspNative.setCompRelease(AppState.compReleaseMs)
        DspNative.setCompMakeup(AppState.compMakeupDb)
        DspNative.setCompKnee(AppState.compKneeDb)
        DspNative.setCompAutoMakeup(AppState.compAutoMakeup)
        DspNative.setCompMix(AppState.compMix / 100f)
        DspNative.setCompStereoLink(AppState.compStereoLink / 100f)
        DspNative.setCompSidechainHpf(AppState.compSidechainHpf)
        DspNative.setCompGranularityMode(AppState.compGranularityMode)
        DspNative.setCompGranularity(AppState.compGranularity)
        DspNative.setCompLookahead(AppState.compLookaheadMs, AppState.compLookaheadEnabled)
        DspNative.setCompTimeFreqMode(AppState.compTimeFreqMode)
        for (i in 0..3) {
            DspNative.setCompNodeParams(
                i,
                AppState.compNodeFreqs[i],
                AppState.compNodeGains[i],
                AppState.compNodeQs[i],
                AppState.compNodeRatioMults[i],
                AppState.compNodeGranularities[i],
                true
            )
            DspNative.setCompNodeTexture(i, AppState.compNodeTextures[i])
        }
        DspNative.setClipperBypass(AppState.clipperBypass)
        DspNative.setClipperErosion(AppState.clipperErosion)
        DspNative.setClipperSlew(AppState.clipperSlew)
        DspNative.setClipperAsymmetry(AppState.clipperAsymmetry)
        DspNative.setClipperEnableDPC(AppState.clipperEnableDPC)
        DspNative.setClipperDpcCutoff(AppState.clipperDpcCutoff)
        DspNative.setClipperDpcDetailMix(AppState.clipperDpcDetailMix)
        DspNative.setInflatorBypass(AppState.inflatorBypass)
        DspNative.setTsBypass(AppState.tsBypass)
        DspNative.setImagerBypass(AppState.imBypass)
        DspNative.setFftXBypass(AppState.fftxBypass)
        DspNative.setMBDynamicsBypass(AppState.mbDynBypass)
        DspNative.setJsfxBypass(AppState.jsfxBypass)
        DspNative.setTSEBypass(AppState.tseBypass)
        DspNative.setMultibandBypass(AppState.mbProBypass)
        DspNative.setMultibandCrossover(AppState.mbProLowMidFreq, AppState.mbProMidHighFreq)
        DspNative.setMultibandCrossoverMode(AppState.mbProCrossoverMode)
        DspNative.setMultibandLookahead(AppState.mbProLookaheadMs)
        DspNative.setMultibandLimiterParams(AppState.mbProLimiterCeiling, AppState.mbProLimiterRelease, AppState.mbProLimiterEnabled)
        DspNative.setMultibandMasterMix(AppState.mbProMasterMix)
        for (b in 0..2) {
            DspNative.setMultibandBandFull(
                band = b,
                satType = AppState.mbProSatType[b],
                drive = AppState.mbProDrive[b],
                threshDb = AppState.mbProThreshold[b],
                ratio = AppState.mbProRatio[b],
                attackMs = AppState.mbProAttack[b],
                releaseMs = AppState.mbProRelease[b],
                mix = AppState.mbProMix[b],
                bypass = AppState.mbProBandBypass[b],
                mute = AppState.mbProBandMute[b],
                solo = AppState.mbProBandSolo[b]
            )
            DspNative.setMultibandBandTape(b, AppState.mbProTapeColor[b], AppState.mbProReelSpeed[b])
        }
        DspNative.setIrBypass(AppState.irConvolverBypass)
        DspNative.setIrMode(AppState.irConvolverMode)
        DspNative.setIrDryWet(AppState.irDryWetMix)
        DspNative.setIrGain(AppState.irConvolverGainDb)
        DspNative.setIrDelay(AppState.irConvolverDelayLMs, AppState.irConvolverDelayRMs)
        DspNative.setIrProcessingParams(
            AppState.irProcessingMode,
            AppState.irStartCutDb,
            AppState.irEndCutDb,
            AppState.irNormalize
        )
        DspNative.setIrTubeParams(
            AppState.irTubeEnabled,
            AppState.irTubeDriveDb,
            AppState.irTubeFatness
        )
        DspNative.setPrismaticBypass(AppState.prismaticBypass)
        DspNative.setNeuralTransientBypass(AppState.neuralTransientBypass)
        DspNative.setSpiffTextureBypass(AppState.spiffTextureBypass)
        DspNative.setVulfCompressorBypass(AppState.vulfCompBypass)
        DspNative.setAlignBypass(AppState.alignBypass)
        DspNative.setOttBypass(AppState.ottBypass)
        DspNative.setTryCompressBypass(AppState.tryCompressBypass)
        DspNative.setSmartCompBypass(AppState.smartCompBypass)
        DspNative.setBlomDynamicsBypass(AppState.blomDynamicsBypass)
        DspNative.setAdaptiveEqBypass(AppState.adpEqBypass)
        if (AppState.adpEqHasRefCurve) {
            DspNative.setAdaptiveEqReferenceCurve(AppState.adpEqRefCurve)
        }
        DspNative.setAdaptiveEqPreset(AppState.adpEqPresetId)
        DspNative.setAdaptiveEqParams(
            AppState.adpEqRecover,
            AppState.adpEqTame,
            AppState.adpEqBias,
            AppState.adpEqBrighten,
            AppState.adpEqHpfFreq,
            AppState.adpEqLpfFreq
        )
        DspNative.setAdaptiveEqExtendedParams(
            AppState.adpEqMsEnabled,
            AppState.adpEqSideWidth,
            AppState.adpEqSideTameFactor,
            AppState.adpEqCalibrationId,
            AppState.adpEqCalibrationMix,
            AppState.adpEqLimiterEnabled,
            AppState.adpEqCeilingDb,
            AppState.adpEqLimiterReleaseMs
        )
        DspNative.setAdaptiveEqStereoLabParams(
            AppState.adpEqStereoMode,
            AppState.adpEqStereoSpreadProfile,
            AppState.adpEqMonoCompatEnabled
        )
        DspNative.setPuncherOneBypass(AppState.puncherBypass)
        DspNative.setPuncherOneParams(
            AppState.puncherPunch,
            AppState.puncherBias,
            AppState.puncherCurve,
            AppState.puncherClipper
        )
        DspNative.setPuncherOneFilter(AppState.puncherFilterMode, AppState.puncherFilterIsolate)
        DspNative.setIntensifyBypass(AppState.intensifyBypass)
        DspNative.setIntensifyParams(
            AppState.intensifyIntensity,
            AppState.intensifyBias,
            AppState.intensifyDetailMix,
            AppState.intensifyDrive,
            AppState.intensifySatMode,
            AppState.intensifyDynPreserve,
            AppState.intensifyCeilingDb
        )
        DspNative.setPerfectEndsBypass(AppState.perfectEndsBypass)
        DspNative.setPerfectEndsParams(
            AppState.perfectEndsMode,
            AppState.perfectEndsHatLowHz,
            AppState.perfectEndsHatHighHz,
            AppState.perfectEndsSoftness,
            AppState.perfectEndsStereoWidth,
            AppState.perfectEndsMix
        )
        DspNative.setBloomMaxProBypass(AppState.bloomMaxProBypass)
        DspNative.setBloomMaxProParams(
            AppState.bloomAmount,
            AppState.bloomSquash,
            AppState.bloomTilt,
            AppState.bloomTransientFocus,
            AppState.bloomTargetBlend,
            AppState.bloomBiasLow,
            AppState.bloomBiasLoMid,
            AppState.bloomBiasHiMid,
            AppState.bloomBiasHigh,
            AppState.bloomHqRenderMode
        )
        syncNativeSignalChain(modules)
    }

    // Keep modules list in sync if AppState.chainOrder is updated by PresetManager / ProjectSerializer
    LaunchedEffect(AppState.chainOrder.toList()) {
        val currentIds = modules.map { it.id }
        if (currentIds != AppState.chainOrder.toList()) {
            val selectedModInstanceId = modules.getOrNull(selectedModuleIndex)?.instanceId
            val seen = mutableSetOf<Int>()
            modules.clear()
            AppState.chainOrder.forEach { pluginId ->
                val slotId = if (seen.add(pluginId)) 0 else AudioEngineManager.allocateNextSlotId()
                modules.add(createDspModuleState(pluginId, false, slotId = slotId, useAppStateDefaults = (slotId == 0)))
            }
            syncNativeSignalChain(modules)
            if (selectedModInstanceId != null) {
                val newIdx = modules.indexOfFirst { it.instanceId == selectedModInstanceId }
                if (newIdx != -1) {
                    selectedModuleIndex = newIdx
                } else {
                    selectedModuleIndex = (modules.size - 1).coerceAtLeast(0)
                }
            } else {
                selectedModuleIndex = 0
            }
        }
    }

    // Automatically react to Audio Share Intent & external audio import:
    // Update track waveform, reset playback position, and focus Mastering Screen (Page 0)
    LaunchedEffect(AppState.audioImportEvent) {
        AppState.audioImportEvent?.let { event ->
            playbackProgressState.floatValue = 0f
            if (mixerTracks.isNotEmpty()) {
                mixerTracks[0].audioFileName = event.fileName
                val realPeaks = DspNative.getTrackWaveform(0, 80)
                if (realPeaks.isNotEmpty() && realPeaks.any { p -> p > 0.001f }) {
                    mixerTracks[0].waveformPeaks = realPeaks.toList()
                }
            }
            if (appPagerState.currentPage != 0) {
                appPagerState.animateScrollToPage(0)
            }
        }
    }

    LaunchedEffect(AppState.switchToMasteringScreenRequest) {
        if (AppState.switchToMasteringScreenRequest > 0) {
            if (appPagerState.currentPage != 0) {
                appPagerState.animateScrollToPage(0)
            }
        }
    }

    val onMoveModule: (Int, Int) -> Unit = { fromIndex, toIndex ->
        if (fromIndex != toIndex && fromIndex in modules.indices && toIndex in modules.indices) {
            val selectedModInstanceId = modules.getOrNull(selectedModuleIndex)?.instanceId
            val item = modules.removeAt(fromIndex)
            modules.add(toIndex, item)

            AppState.chainOrder.clear()
            AppState.chainOrder.addAll(modules.map { it.id })
            syncNativeSignalChain(modules)
            PresetManager.markModified()

            if (selectedModInstanceId != null) {
                val newIdx = modules.indexOfFirst { it.instanceId == selectedModInstanceId }
                if (newIdx != -1) selectedModuleIndex = newIdx
            }
        }
    }

    val onRemoveModule: (Int) -> Unit = { index ->
        if (index in modules.indices) {
            modules.removeAt(index)
            AppState.chainOrder.clear()
            AppState.chainOrder.addAll(modules.map { it.id })
            syncNativeSignalChain(modules)
            PresetManager.markModified()
            if (selectedModuleIndex >= modules.size) {
                selectedModuleIndex = (modules.size - 1).coerceAtLeast(0)
            }
        }
    }

    // Export State (Bound directly to AppState for background persistence)
    var showExportDialog by remember { mutableStateOf(false) }
    val isExporting = AppState.isExporting
    val exportProgress = AppState.exportProgress
    val exportCurrentStepLabel = AppState.exportCurrentStepLabel
    var showSoundCloudDialog by remember { mutableStateOf(false) }
    var soundCloudTargetFile by remember { mutableStateOf<File?>(null) }
    var exportSampleRate by remember { mutableStateOf(AppState.sourceSampleRate) }
    var exportBitDepth by remember { mutableStateOf(24) } // 24-bit Studio PCM default for full compatibility & punch
    var exportCustomBaseName by remember { mutableStateOf("Render Master") }
    var exportRenderFileName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        SoundCloudManager.init(context)
    }
    
    // Auto-update suggested file name when dialog opens or parameters change
    LaunchedEffect(showExportDialog, exportSampleRate, exportBitDepth, AppState.renderCounter, exportCustomBaseName) {
        if (showExportDialog) {
            if (AppState.sourceSampleRate > 0 && (exportSampleRate == 44100 || exportSampleRate == 0)) {
                exportSampleRate = AppState.sourceSampleRate
            }
            exportRenderFileName = AppState.generateSmartRenderName(exportSampleRate, exportBitDepth, exportCustomBaseName)
        }
    }
    
    // Oboe State
    var showOboeSettings by remember { mutableStateOf(false) }
    var showPresets by remember { mutableStateOf(false) }
    var showChainDialog by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showQuickDpiDialog by remember { mutableStateOf(false) }
    var showLayoutEditorDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    val presetRepository = remember { PresetRepository(AppDatabase.getDatabase(context).presetDao()) }
    val projectViewModel: com.example.project.ProjectViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    var showProjectManagerDialog by remember { mutableStateOf(false) }
    var showBatchQueue by remember { mutableStateOf(false) }
    val batchFiles = remember { androidx.compose.runtime.mutableStateListOf<BatchItem>() }
    var isBatchProcessing by remember { mutableStateOf(false) }
    var batchProgress by remember { mutableStateOf(0f) }
    var oboePerformanceMode by remember { mutableStateOf(1) } // 0=None, 1=LowLatency, 2=PowerSaving

    
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var showMusicFolderDialog by remember { mutableStateOf(false) }
    var isLeftFanOpen by remember { mutableStateOf(false) }
    var pendingJsonProjectName by remember { mutableStateOf("RenderDSP_Project") }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        uri?.let { destUri ->
            try {
                val jsonText = com.example.project.AutosaveManager.buildCompleteProjectJson(pendingJsonProjectName).toString(2)
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "✓ Projeto JSON exportado com data e hora!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Erro ao exportar JSON: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { srcUri ->
            try {
                val jsonText = context.contentResolver.openInputStream(srcUri)?.bufferedReader()?.use { it.readText() } ?: ""
                val ok = com.example.project.AutosaveManager.restoreCompleteProjectJson(context, jsonText)
                Toast.makeText(
                    context,
                    if (ok) "✓ Projeto JSON carregado com sucesso!" else "Arquivo JSON inválido.",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Erro ao abrir JSON: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val bgPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { 
            com.example.ui.WallpaperManager.saveWallpaper(context, it)
        }
    }

    val soundCloudCoverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            SoundCloudManager.uploadConfig = SoundCloudManager.uploadConfig.copy(coverArtUri = uri)
        }
    }

    val musicFolderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        treeUri?.let { uri ->
            coroutineScope.launch {
                com.example.music.MusicFolderManager.scanAndSaveDirectory(context, uri)
                Toast.makeText(context, "Pasta escaneada e salva com sucesso!", Toast.LENGTH_SHORT).show()
            }
        }
    }


    val multiFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        uris.forEach { uri ->
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                cursor.moveToFirst()
                cursor.getString(nameIndex)
            } ?: "Audio File"
            batchFiles.add(BatchItem(uri, name, "Pending"))
        }
    }
    
    val batchFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { destTreeUri ->
        destTreeUri?.let { treeUri ->
            isBatchProcessing = true
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val docTree = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, treeUri)
                DspNative.setRenderSettings(
                    AppState.renderSettings.interpolationPoints.coerceIn(64, 500),
                    AppState.renderSettings.oversamplingMode.multiplier.coerceIn(1, 8)
                )

                for (i in batchFiles.indices) {
                    val item = batchFiles[i]
                    batchFiles[i] = item.copy(status = "Processing...")

                    val tempInput = copyUriToTempFile(context, item.uri)
                    if (tempInput != null && DspNative.loadAudioFile(tempInput)) {
                        val tempOutput = java.io.File(context.cacheDir, "temp_batch_out.wav")
                        try {
                            val exportOkRef = java.util.concurrent.atomic.AtomicBoolean(false)
                            val exportJob = launch {
                                exportOkRef.set(DspNative.exportAudioFile(tempOutput.absolutePath, exportSampleRate, exportBitDepth))
                            }

                            while (exportJob.isActive) {
                                batchProgress = DspNative.getExportProgress()
                                kotlinx.coroutines.delay(50)
                            }
                            exportJob.join()
                            val exportOk = exportOkRef.get()
                            batchProgress = 1.0f

                            if (exportOk && tempOutput.exists() && tempOutput.length() > 32) {
                                val newFile = docTree?.createFile("audio/wav", "Processed_${item.name}")
                                if (newFile != null) {
                                    context.contentResolver.openOutputStream(newFile.uri)?.use { outStream ->
                                        tempOutput.inputStream().use { inStream ->
                                            inStream.copyTo(outStream)
                                        }
                                    }
                                    batchFiles[i] = item.copy(status = "Done")
                                } else {
                                    batchFiles[i] = item.copy(status = "Error")
                                }
                            } else {
                                batchFiles[i] = item.copy(status = "Error")
                            }
                        } catch (e: Exception) {
                            batchFiles[i] = item.copy(status = "Error")
                        } finally {
                            try { tempOutput.delete() } catch (_: Throwable) {}
                        }
                    } else {
                        batchFiles[i] = item.copy(status = "Error")
                    }
                }
                isBatchProcessing = false
            }
        }
    }

    val scriptLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                val text = inputStream?.bufferedReader()?.use { reader -> reader.readText() } ?: ""
                
                // Parse sliders: slider1:0<-90,0,0.5>wet gain
                val parsed = mutableListOf<ScriptSlider>()
                val regex = Regex("slider(\\d+):(-?[\\d\\.]+)<-?([\\d\\.]+),([\\d\\.]+),?([\\d\\.]+)?>(.*)")
                text.lines().forEach { line ->
                    val match = regex.find(line)
                    if (match != null) {
                        try {
                            val id = match.groupValues[1].toInt()
                            val def = match.groupValues[2].toFloat()
                            val minValue = match.groupValues[3].toFloat()
                            val maxValue = match.groupValues[4].toFloat()
                            val name = match.groupValues[6].trim()
                            parsed.add(ScriptSlider(id, name, minValue, maxValue, def, def))
                        } catch(e:Exception){}
                    }
                }
                
                val newId = modules.maxOf { it.id } + 1
                modules.add(DspModuleState(newId, "JSFX\nScript", Icons.Default.Code, isScript = true, scriptCode = text, parsedSliders = parsed))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            val path = copyUriToTempFile(context, it)
            if (path != null) {
                AppState.importedAudioPath = path
                AppState.audioSourceUri = it.toString()
                val success = DspNative.loadAudioFile(path)
                if (success) {
                    playbackProgressState.floatValue = 0f
                    val detectedSr = DspNative.getAudioSampleRate()
                    if (detectedSr > 0) {
                        AppState.sourceSampleRate = detectedSr
                        exportSampleRate = detectedSr
                    }
                    val detectedCh = DspNative.getAudioChannels()
                    if (detectedCh > 0) {
                        AppState.sourceChannels = detectedCh
                    }
                    val fileName = it.lastPathSegment?.substringAfterLast('/') ?: "Master Audio"
                    AppState.lastImportedTrackName = fileName.substringBeforeLast(".")
                    if (mixerTracks.isNotEmpty()) {
                        mixerTracks[0].audioFileName = fileName
                        val realPeaks = DspNative.getTrackWaveform(0, 80)
                        if (realPeaks.isNotEmpty() && realPeaks.any { p -> p > 0.001f }) {
                            mixerTracks[0].waveformPeaks = realPeaks.toList()
                        }
                    }
                    Toast.makeText(context, "Áudio importado com sucesso! (${AppState.sourceSampleRate} Hz)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Falha ao carregar formato de áudio", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    
    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        treeUri?.let { uri ->
            try {
                val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)
                val doc = DocumentFile.fromTreeUri(context, uri)
                AppState.exportFolderUri = uri.toString()
                AppState.exportFolderName = doc?.name ?: "Selected Folder"
                AppState.autoSaveToFolder = true
                AppState.saveExportPreferences(context)
                Toast.makeText(context, "Pasta de exportação definida:\n${AppState.exportFolderName}", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Erro ao configurar pasta: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val executeExportToFolder: (String) -> Unit = { targetFileName ->
        val folderUriStr = AppState.exportFolderUri
        if (folderUriStr == null) {
            Toast.makeText(context, "Nenhuma pasta configurada", Toast.LENGTH_SHORT).show()
        } else {
            val folderUri = Uri.parse(folderUriStr)
            val folderDoc = DocumentFile.fromTreeUri(context, folderUri)
            if (folderDoc == null || !folderDoc.canWrite()) {
                Toast.makeText(context, "Permissão da pasta expirou. Selecione a pasta novamente.", Toast.LENGTH_LONG).show()
                folderPickerLauncher.launch(null)
            } else {
                val format = AppState.exportFormat
                val finalName = if (targetFileName.contains('.')) targetFileName else "$targetFileName.${format.extension}"
                val ext = finalName.substringAfterLast('.').lowercase()
                val mimeType = when (ext) {
                    "mp3" -> "audio/mpeg"
                    "flac" -> "audio/flac"
                    else -> "audio/wav"
                }
                AppState.isExporting = true
                showExportDialog = false

                com.example.audio.AudioRenderManager.applicationScope.launch {
                    val tempFile = File(context.cacheDir, "temp_render_${System.currentTimeMillis()}.$ext")
                    val renderResult = com.example.audio.AudioRenderManager.executeOfflineRender(
                        context = context,
                        targetFile = tempFile,
                        targetSampleRate = exportSampleRate,
                        targetBitDepth = exportBitDepth,
                        customFileName = finalName,
                        onProgress = { p, step ->
                            AppState.exportProgress = p
                            AppState.exportCurrentStepLabel = step.label
                        }
                    )

                    withContext(Dispatchers.Main) {
                        if (!renderResult.success) {
                            Toast.makeText(
                                context,
                                renderResult.errorMessage ?: "RenderError na renderização offline",
                                Toast.LENGTH_LONG
                            ).show()
                            AppState.isExporting = false
                            return@withContext
                        }

                        AppState.renderCounter++
                        AppState.saveExportPreferences(context)
                        val savedName = renderResult.outputFile?.name ?: finalName
                        Toast.makeText(
                            context,
                            "✓ Salvo na Biblioteca de Músicas (Music/PadForge):\n$savedName",
                            Toast.LENGTH_LONG
                        ).show()

                        if (AppState.renderSettings.outputOption != com.example.model.RenderOutputOption.SAVE_LOCAL_STORAGE) {
                            soundCloudTargetFile = renderResult.outputFile ?: tempFile
                            showSoundCloudDialog = true
                        }
                        AppState.isExporting = false
                    }
                }
            }
        }
    }

    val executeExportDirect: (String) -> Unit = { targetFileName ->
        val format = AppState.exportFormat
        val finalName = if (targetFileName.contains('.')) targetFileName else "$targetFileName.${format.extension}"
        val ext = finalName.substringAfterLast('.').lowercase()
        val workFile = File(context.cacheDir, "padforge_master_${System.currentTimeMillis()}.$ext")
        AppState.isExporting = true
        showExportDialog = false

        com.example.audio.AudioRenderManager.applicationScope.launch {
            val renderResult = com.example.audio.AudioRenderManager.executeOfflineRender(
                context = context,
                targetFile = workFile,
                targetSampleRate = exportSampleRate,
                targetBitDepth = exportBitDepth,
                customFileName = finalName,
                onProgress = { p, step ->
                    AppState.exportProgress = p
                    AppState.exportCurrentStepLabel = step.label
                }
            )

            withContext(Dispatchers.Main) {
                if (!renderResult.success) {
                    Toast.makeText(
                        context,
                        renderResult.errorMessage ?: "RenderError na exportação",
                        Toast.LENGTH_LONG
                    ).show()
                    AppState.isExporting = false
                    return@withContext
                }

                AppState.renderCounter++
                AppState.saveExportPreferences(context)
                val savedName = renderResult.outputFile?.name ?: finalName
                Toast.makeText(
                    context,
                    "✓ Salvo na Biblioteca de Músicas (Music/PadForge):\n$savedName",
                    Toast.LENGTH_LONG
                ).show()

                if (AppState.renderSettings.outputOption != com.example.model.RenderOutputOption.SAVE_LOCAL_STORAGE) {
                    soundCloudTargetFile = renderResult.outputFile ?: workFile
                    showSoundCloudDialog = true
                }
                AppState.isExporting = false
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/*")) { uri: Uri? ->
        uri?.let { destUri ->
            AppState.isExporting = true
            showExportDialog = false
            com.example.audio.AudioRenderManager.applicationScope.launch {
                val format = AppState.exportFormat
                val ext = if (exportRenderFileName.contains('.')) exportRenderFileName.substringAfterLast('.').lowercase() else format.extension
                val tempFile = File(context.cacheDir, "saf_render_${System.currentTimeMillis()}.$ext")
                val renderResult = com.example.audio.AudioRenderManager.executeOfflineRender(
                    context = context,
                    targetFile = tempFile,
                    targetSampleRate = exportSampleRate,
                    targetBitDepth = exportBitDepth,
                    customFileName = exportRenderFileName,
                    saveToMediaStore = false,
                    onProgress = { p, step ->
                        AppState.exportProgress = p
                        AppState.exportCurrentStepLabel = step.label
                    }
                )

                if (!renderResult.success) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context,
                            renderResult.errorMessage ?: "RenderError na exportação",
                            Toast.LENGTH_LONG
                        ).show()
                        AppState.isExporting = false
                    }
                    return@launch
                }

                var copySuccess = false
                try {
                    context.contentResolver.openOutputStream(destUri)?.use { outputStream ->
                        tempFile.inputStream().use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                    copySuccess = true
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "SAF stream write failed: ${e.message}")
                } finally {
                    try { tempFile.delete() } catch (ignored: Throwable) {}
                }

                withContext(Dispatchers.Main) {
                    AppState.renderCounter++
                    AppState.saveExportPreferences(context)
                    if (copySuccess) {
                        Toast.makeText(context, "✓ Áudio salvo na Biblioteca e no arquivo selecionado!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "✓ Áudio salvo na Biblioteca de Músicas (Music/PadForge)!", Toast.LENGTH_SHORT).show()
                    }
                    if (AppState.renderSettings.outputOption != com.example.model.RenderOutputOption.SAVE_LOCAL_STORAGE) {
                        soundCloudTargetFile = renderResult.outputFile ?: tempFile
                        showSoundCloudDialog = true
                    }
                    AppState.isExporting = false
                }
            }
        }
    }

    LaunchedEffect(isPlaying) {
        AppState.isAudioPlaying = isPlaying
        DspNative.setPlaying(isPlaying)
        while (isPlaying) {
            val pos = DspNative.getPlaybackPosition()
            if (kotlin.math.abs(playbackProgressState.floatValue - pos) > 0.0001f) {
                playbackProgressState.floatValue = pos
            }
            androidx.compose.runtime.withFrameNanos { }
        }
    }

    val isWhiteStudio = AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val drawerContainerBg = if (isWhiteStudio) com.example.ui.theme.WhiteStudioBackground else DarkGray
    val drawerTextPrimary = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else White
    val drawerTextSecondary = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextSecondary else LightGray

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = drawerContainerBg,
                drawerContentColor = drawerTextPrimary,
                modifier = Modifier.width(300.dp)
            ) {
                Spacer(Modifier.height(32.dp))
                Text("Themes & Customizations", color = drawerTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                Spacer(Modifier.height(16.dp))
                
                Button(
                    onClick = {
                        bgPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Galeria de Fotos (Wallpaper)", color = Color.White, fontWeight = FontWeight.Bold)
                }
                
                if (AppState.bgUri != null) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { 
                            com.example.ui.WallpaperManager.removeWallpaper(context)
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha=0.75f))
                    ) {
                        Text("Remove Background", color = Color.White)
                    }
                }
                
                Spacer(Modifier.height(24.dp))
                Text("Scaling Mode", color = drawerTextSecondary, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(8.dp))
                
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    FilterChip(
                        selected = AppState.bgScaleMode == 0,
                        onClick = { com.example.ui.WallpaperManager.setScaleMode(context, 0) },
                        label = { Text("Fit") }
                    )
                    FilterChip(
                        selected = AppState.bgScaleMode == 1,
                        onClick = { com.example.ui.WallpaperManager.setScaleMode(context, 1) },
                        label = { Text("Extend") }
                    )
                    FilterChip(
                        selected = AppState.bgScaleMode == 2,
                        onClick = { com.example.ui.WallpaperManager.setScaleMode(context, 2) },
                        label = { Text("Stretch") }
                    )
                }
                
                Spacer(Modifier.height(24.dp))
                Text("Biblioteca de Áudio", color = drawerTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                NavigationDrawerItem(
                    label = {
                        Column {
                            Text("Pasta Salva de Músicas", color = drawerTextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (com.example.music.MusicFolderManager.currentFolderName != null)
                                    "📁 ${com.example.music.MusicFolderManager.currentFolderName} (${com.example.music.MusicFolderManager.savedTracks.size} faixas)"
                                else "Escanear e salvar pasta local...",
                                color = if (com.example.music.MusicFolderManager.currentFolderName != null) AppState.invertedAccentColor else drawerTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    },
                    icon = {
                        Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = AppState.invertedAccentColor)
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        showMusicFolderDialog = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(16.dp))
                Text("Project Management", color = drawerTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                NavigationDrawerItem(
                    label = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FolderSpecial, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Saved Projects (Save / Load / New)", color = drawerTextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        showProjectManagerDialog = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(16.dp))
                Text("AI Smart Assistant", color = drawerTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                NavigationDrawerItem(
                    label = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("AI Smart Mastering Assistant", color = drawerTextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        AppState.showSmartAiMasteringDialog = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(16.dp))
                Text("Profiles & Presets", color = drawerTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                NavigationDrawerItem(
                    label = { Text("Mastering Profiles & Presets", color = drawerTextPrimary) },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        showPresets = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                
                Spacer(Modifier.height(16.dp))
                Text("Batch Queue", color = drawerTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                NavigationDrawerItem(
                    label = { Text("Batch Processing Queue", color = drawerTextPrimary) },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        showBatchQueue = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(16.dp))
                Text("Render & Export", color = drawerTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                NavigationDrawerItem(
                    label = { 
                        Column {
                            Text("Export Destination Folder", color = drawerTextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (AppState.exportFolderName != null) "📁 ${AppState.exportFolderName}" else "Nenhuma pasta configurada (clique para escolher)",
                                color = if (AppState.exportFolderName != null) AppState.invertedAccentColor else drawerTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        folderPickerLauncher.launch(null)
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(16.dp))
                Text("Interface & Layout", color = drawerTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                NavigationDrawerItem(
                    label = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Palette, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Tema do Layout (iOS 6 / Branco / Dark)", color = drawerTextPrimary, fontWeight = FontWeight.SemiBold)
                                Text(
                                    AppState.currentVisualTheme.title,
                                    color = AppState.invertedAccentColor,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        showThemeDialog = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DashboardCustomize, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Edit Layout (Customizar Layout)", color = drawerTextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    selected = LayoutManager.isEditorModeActive,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        LayoutManager.isEditorModeActive = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ViewQuilt, contentDescription = null, tint = drawerTextSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Layout Presets & Dimensões", color = drawerTextPrimary)
                        }
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        showLayoutEditorDialog = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AltRoute, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Smart Sidechain Matrix", color = drawerTextPrimary)
                        }
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        AppState.showGlobalSidechainMatrix = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(16.dp))
                Text("Settings", color = drawerTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                NavigationDrawerItem(
                    label = { Text("Audio Engine Settings", color = drawerTextPrimary) },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        showOboeSettings = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (AppState.bgUri != null) {
                val imageLoader = remember(context) { 
                    ImageLoader.Builder(context)
                        .components {
                            if (Build.VERSION.SDK_INT >= 28) {
                                add(coil.decode.ImageDecoderDecoder.Factory())
                            } else {
                                add(coil.decode.GifDecoder.Factory())
                            }
                        }
                        .build()
                }
                    
                AsyncImage(
                    model = AppState.bgUri,
                    imageLoader = imageLoader,
                    contentDescription = "Background",
                    contentScale = when (AppState.bgScaleMode) {
                        0 -> ContentScale.Fit
                        1 -> ContentScale.Crop
                        2 -> ContentScale.FillBounds
                        else -> ContentScale.Fit
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.AERO_GLASS) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF0A131F),
                                    Color(0xFF0F1E30),
                                    Color(0xFF091421),
                                    Color(0xFF060C14)
                                )
                            )
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val w = size.width
                                val h = size.height
                                val glow1 = Brush.radialGradient(
                                    listOf(Color(0x2838BDF8), Color(0x120284C7), Color.Transparent),
                                    center = Offset(w * 0.75f, h * 0.15f),
                                    radius = (w * 0.70f).coerceAtLeast(1f)
                                )
                                val glow2 = Brush.radialGradient(
                                    listOf(Color(0x24475569), Color(0x103B82F6), Color.Transparent),
                                    center = Offset(w * 0.2f, h * 0.6f),
                                    radius = (w * 0.80f).coerceAtLeast(1f)
                                )
                                val glow3 = Brush.radialGradient(
                                    listOf(Color(0x180284C7), Color.Transparent),
                                    center = Offset(w * 0.85f, h * 0.8f),
                                    radius = (w * 0.55f).coerceAtLeast(1f)
                                )
                                onDrawBehind {
                                    drawRect(glow1)
                                    drawRect(glow2)
                                    drawRect(glow3)
                                }
                            }
                    )
                }
            } else if (AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF090B12))
                ) {
                    com.example.ui.theme.PixelCrtScanlineOverlay(scanlineAlpha = 0.06f)
                }
            }

            val visualTheme = AppState.currentVisualTheme
            val scaffoldBackground = when {
                AppState.bgUri != null || visualTheme == com.example.ui.theme.AppVisualTheme.AERO_GLASS -> Color.Transparent
                visualTheme == com.example.ui.theme.AppVisualTheme.M3_SLIM -> Color(0xFF0D1117)
                visualTheme == com.example.ui.theme.AppVisualTheme.M3_OLED -> Color(0xFF000000)
                visualTheme == com.example.ui.theme.AppVisualTheme.M3_MATTE -> Color(0xFF181A1F)
                visualTheme == com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> com.example.ui.theme.iOS6LinenBackground
                visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> com.example.ui.theme.WhiteStudioBackground
                visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT || visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE -> Color(0xFF090B12)
                else -> Black
            }
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = scaffoldBackground
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(
                            if (AppState.bgUri != null) Color.Black.copy(alpha = 0.5f)
                            else if (visualTheme == com.example.ui.theme.AppVisualTheme.AERO_GLASS) Color.Transparent
                            else scaffoldBackground
                        )
                ) {
            HorizontalPager(
                state = appPagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                if (pageIndex == 0) {
                    // PAGE 0: MASTER CHAIN
                    Column(modifier = Modifier.fillMaxSize()) {
            val pagerState = rememberPagerState(
                initialPage = selectedModuleIndex.coerceIn(0, (modules.size - 1).coerceAtLeast(0)),
                pageCount = { modules.size }
            )
            val currentPreset = LayoutManager.activePreset
            
            LaunchedEffect(selectedModuleIndex, modules.size) {
                if (modules.isNotEmpty()) {
                    val target = selectedModuleIndex.coerceIn(0, modules.size - 1)
                    if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
                        try {
                            pagerState.animateScrollToPage(target)
                        } catch (e: Throwable) {
                            try {
                                pagerState.scrollToPage(target)
                            } catch (ignored: Throwable) {}
                        }
                    }
                }
            }
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.settledPage }.collectLatest { page ->
                    if (page in 0 until modules.size && selectedModuleIndex != page) {
                        selectedModuleIndex = page
                    }
                }
            }

            // Layout Editor Floating Bar (Active Mode)
            if (LayoutManager.isEditorModeActive) {
                LayoutEditorFloatingBar(
                    context = context,
                    onOpenFullSettings = { showLayoutEditorDialog = true }
                )
            }

            // Composable block renderer function
            val renderBlock: @Composable (LayoutBlock) -> Unit = { block ->
                if (!currentPreset.hiddenBlocks.contains(block)) {
                    when (block) {
                        LayoutBlock.HEADER_PROFILE -> {
                            if (!AppState.minimalistOptionsMode) {
                            val isWhiteProfile = AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
                            val isPixelProfile = AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                                                 AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
                            LayoutBlockContainer(block = block, context = context) {
                                Surface(
                                    color = if (isWhiteProfile) com.example.ui.theme.WhiteStudioCard else Color.Black.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showPresets = true }
                                        .padding(
                                            horizontal = (currentPreset.cardPaddingDp * 1.5f).dp,
                                            vertical = (currentPreset.cardPaddingDp * 0.25f).dp
                                        ),
                                    shape = RoundedCornerShape(if (isPixelProfile) 0.dp else currentPreset.cornerRadiusDp.coerceAtLeast(12).dp),
                                    border = BorderStroke(1.dp, if (isWhiteProfile) com.example.ui.theme.WhiteStudioBorder else MediumGray.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                horizontal = (currentPreset.cardPaddingDp * 1.25f).dp,
                                                vertical = (currentPreset.cardPaddingDp * 0.6f).dp
                                            ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                                    .background(if (PresetManager.isCurrentStateModified) Color(0xFFD97706) else AppState.invertedAccentColor)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "PROFILE: ",
                                                color = if (isWhiteProfile) com.example.ui.theme.WhiteStudioTextSecondary else LightGray,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp
                                            )
                                            Text(
                                                text = PresetManager.activePresetName,
                                                color = AppState.invertedAccentColor,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                            if (PresetManager.isCurrentStateModified) {
                                                Text(
                                                    text = " (Mod)",
                                                    color = if (isWhiteProfile) Color(0xFFB45309) else Color(0xFFF59E0B),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Normal
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "SWITCH",
                                                color = if (isWhiteProfile) com.example.ui.theme.WhiteStudioTextSecondary else LightGray,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Icon(
                                                Icons.Default.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = AppState.invertedAccentColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            }
                        }

                        LayoutBlock.SIGNAL_CHAIN -> {
                            LayoutBlockContainer(block = block, context = context) {
                                if (currentPreset.chainOrientation == ChainOrientation.COMPACT_GRID) {
                                    ModuleRackCompactGrid(
                                        modules = modules,
                                        selectedModuleIndex = selectedModuleIndex,
                                        onModuleSelected = { selectedModuleIndex = it },
                                        onOpenChainManager = { showChainDialog = true },
                                        onOpenAddPlugin = {
                                            insertPluginIndex = null
                                            showAddPluginDialog = true
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(currentPreset.chainHeightDp.dp)
                                    )
                                } else {
                                    ModuleRack(
                                        modules = modules,
                                        selectedModuleIndex = selectedModuleIndex,
                                        onModuleSelected = { selectedModuleIndex = it },
                                        onMoveModule = onMoveModule,
                                        onOpenChainManager = { showChainDialog = true },
                                        onOpenAddPlugin = { targetIdx ->
                                            insertPluginIndex = targetIdx
                                            showAddPluginDialog = true
                                        },
                                        isPlaying = isPlaying,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(currentPreset.chainHeightDp.dp)
                                    )
                                }
                            }
                        }

                        LayoutBlock.DSP_CONTROLS -> {
                            LayoutBlockContainer(
                                block = block,
                                context = context,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    // Minimalist OLED-optimized UI parameter strip (hidden in minimalist options mode)
                                    if (!AppState.minimalistOptionsMode) {
                                        com.example.ui.components.OledDspParameterStrip()
                                    }

                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        if (modules.isEmpty()) {
                                        EmptySignalChainPlaceholder(
                                            onAddPlugin = {
                                                insertPluginIndex = null
                                                showAddPluginDialog = true
                                            },
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(16.dp)
                                        )
                                    } else {
                                        HorizontalPager(
                                            state = pagerState,
                                            key = { page -> modules.getOrNull(page)?.instanceId ?: page },
                                            modifier = Modifier.fillMaxSize()
                                        ) { page ->
                                            val module = modules[page]
                                            val sameType = modules.filter { it.id == module.id }
                                            val sameTypeBefore = modules.take(page).count { it.id == module.id }
                                            val instanceNumber = if (sameType.size > 1) {
                                                sameType.indexOfFirst { it.instanceId == module.instanceId } + 1
                                            } else null
                                            val displayName = if (instanceNumber != null && instanceNumber > 0) {
                                                "${module.name.replace("\n", " ")} #$instanceNumber"
                                            } else {
                                                module.name
                                            }
                                            val moduleAlpha by androidx.compose.animation.core.animateFloatAsState(targetValue = if (module.bypassed) 0.4f else 1.0f, label = "moduleAlpha")
                                            val moduleScale by androidx.compose.animation.core.animateFloatAsState(targetValue = if (module.bypassed) 0.98f else 1.0f, label = "moduleScale")

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        alpha = moduleAlpha
                                                        scaleX = moduleScale
                                                        scaleY = moduleScale
                                                    }
                                            ) {
                                                ExpandedControls(
                                                    moduleId = module.id,
                                                    moduleName = displayName,
                                                    isBypassed = module.bypassed,
                                                    onBypassToggle = { bypass ->
                                                        module.bypassed = bypass
                                                        if (module.slotId > 0) {
                                                            try {
                                                                DspNative.setModuleInstanceBypass(module.id, module.slotId, bypass)
                                                            } catch (ignored: Throwable) {}
                                                        } else {
                                                            when (module.id) {
                                                                0 -> {
                                                                    AppState.eqBypass = bypass
                                                                    DspNative.setEqBypass(bypass)
                                                                }
                                                                1 -> {
                                                                    AppState.compBypass = bypass
                                                                    DspNative.setCompBypass(bypass)
                                                                }
                                                                2 -> {
                                                                    AppState.clipperBypass = bypass
                                                                    DspNative.setClipperBypass(bypass)
                                                                }
                                                                4 -> {
                                                                    AppState.inflatorBypass = bypass
                                                                    DspNative.setInflatorBypass(bypass)
                                                                }
                                                                5 -> {
                                                                    AppState.tsBypass = bypass
                                                                    DspNative.setTsBypass(bypass)
                                                                }
                                                                6 -> {
                                                                    AppState.imBypass = bypass
                                                                    DspNative.setImagerBypass(bypass)
                                                                }
                                                                7 -> {
                                                                    AppState.fftxBypass = bypass
                                                                    DspNative.setFftXBypass(bypass)
                                                                }
                                                                8 -> {
                                                                    AppState.mbDynBypass = bypass
                                                                    DspNative.setMBDynamicsBypass(bypass)
                                                                }
                                                                9 -> {
                                                                    AppState.jsfxBypass = bypass
                                                                    DspNative.setJsfxBypass(bypass)
                                                                }
                                                                10 -> {
                                                                    AppState.tseBypass = bypass
                                                                    DspNative.setTSEBypass(bypass)
                                                                }
                                                                11 -> {
                                                                    AppState.mbProBypass = bypass
                                                                    DspNative.setMultibandBypass(bypass)
                                                                }
                                                                12 -> {
                                                                    AppState.irConvolverBypass = bypass
                                                                    DspNative.setIrBypass(bypass)
                                                                }
                                                                13 -> {
                                                                    AppState.prismaticBypass = bypass
                                                                    DspNative.setPrismaticBypass(bypass)
                                                                }
                                                                15 -> {
                                                                    AppState.neuralTransientBypass = bypass
                                                                    DspNative.setNeuralTransientBypass(bypass)
                                                                }
                                                                16 -> {
                                                                    AppState.spiffTextureBypass = bypass
                                                                    DspNative.setSpiffTextureBypass(bypass)
                                                                }
                                                                17 -> {
                                                                    AppState.vulfCompBypass = bypass
                                                                    DspNative.setVulfCompressorBypass(bypass)
                                                                }
                                                                18 -> {
                                                                    AppState.alignBypass = bypass
                                                                    DspNative.setAlignBypass(bypass)
                                                                }
                                                                19 -> {
                                                                    AppState.ottBypass = bypass
                                                                    DspNative.setOttBypass(bypass)
                                                                }
                                                                20 -> {
                                                                    AppState.tryCompressBypass = bypass
                                                                    DspNative.setTryCompressBypass(bypass)
                                                                }
                                                                21 -> {
                                                                    AppState.smartCompBypass = bypass
                                                                    DspNative.setSmartCompBypass(bypass)
                                                                }
                                                                22 -> {
                                                                    AppState.blomDynamicsBypass = bypass
                                                                    DspNative.setBlomDynamicsBypass(bypass)
                                                                }
                                                                23 -> {
                                                                    DspNative.setUltimateCompParam(23, if (bypass) 1f else 0f)
                                                                }
                                                                24 -> {
                                                                    AppState.adpEqBypass = bypass
                                                                    DspNative.setAdaptiveEqBypass(bypass)
                                                                }
                                                                25 -> {
                                                                    AppState.puncherBypass = bypass
                                                                    DspNative.setPuncherOneBypass(bypass)
                                                                }
                                                                26 -> {
                                                                    AppState.intensifyBypass = bypass
                                                                    DspNative.setIntensifyBypass(bypass)
                                                                }
                                                                27 -> {
                                                                    AppState.perfectEndsBypass = bypass
                                                                    DspNative.setPerfectEndsBypass(bypass)
                                                                }
                                                                28 -> {
                                                                    AppState.bloomMaxProBypass = bypass
                                                                    DspNative.setBloomMaxProBypass(bypass)
                                                                }
                                                            }
                                                        }
                                                    },
                                                    module = module,
                                                    occurrenceIndex = module.slotId,
                                                    onClone = {
                                                        val cloned = AudioEngineManager.clonePluginInstance(module)
                                                        val insertPos = page + 1
                                                        modules.add(insertPos, cloned)
                                                        AppState.chainOrder.add(insertPos, cloned.id)
                                                        syncNativeSignalChain(modules)
                                                        PresetManager.markModified()
                                                        coroutineScope.launch {
                                                            pagerState.animateScrollToPage(insertPos)
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }

                                    // Master Bypass Scrim & Giant "BYPASS" Display
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = AppState.globalBypass,
                                        enter = androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(250)),
                                        exit = androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(200)),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.88f))
                                                .clickable {
                                                    AppState.globalBypass = false
                                                    DspNative.setGlobalBypass(false)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .padding(20.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(Color(0xFF0F1115).copy(alpha = 0.95f))
                                                    .border(1.5.dp, Color(0xFFFF1744).copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                                                    .padding(horizontal = 28.dp, vertical = 20.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Color(0xFFFF1744).copy(alpha = 0.18f),
                                                    border = BorderStroke(1.dp, Color(0xFFFF1744))
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(7.dp)
                                                                .clip(androidx.compose.foundation.shape.CircleShape)
                                                                .background(Color(0xFFFF1744))
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(
                                                            text = "MASTER DSP STATUS",
                                                            color = Color(0xFFFF5252),
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            letterSpacing = 1.sp
                                                        )
                                                    }
                                                }

                                                Spacer(Modifier.height(10.dp))

                                                Text(
                                                    text = "BYPASS",
                                                    color = Color(0xFFFF1744),
                                                    fontSize = 42.sp,
                                                    fontWeight = FontWeight.Black,
                                                    letterSpacing = 6.sp
                                                )

                                                Spacer(Modifier.height(4.dp))

                                                Text(
                                                    text = "RAW DRY AUDIO • ALL MODULES BYPASSED",
                                                    color = LightGray,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = 0.5.sp,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                )

                                                Spacer(Modifier.height(4.dp))

                                                Text(
                                                    text = "Oscilloscope below displays live dry pass-through signal",
                                                    color = LightGray.copy(alpha = 0.7f),
                                                    fontSize = 9.5.sp,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                )

                                                Spacer(Modifier.height(14.dp))

                                                Button(
                                                    onClick = {
                                                        AppState.globalBypass = false
                                                        DspNative.setGlobalBypass(false)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.PowerSettingsNew,
                                                        contentDescription = null,
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        "RE-ENGAGE MASTERING CHAIN",
                                                        color = Color.Black,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                        LayoutBlock.WAVEFORM_NAVIGATOR -> {
                            LayoutBlockContainer(block = block, context = context) {
                                IsolatedWaveformDetailHost(
                                    progressProvider = { playbackProgressState.floatValue },
                                    isPlaying = isPlaying,
                                    onSeek = {
                                        playbackProgressState.floatValue = it
                                        DspNative.setPlaybackPosition(it)
                                    },
                                    onPlayPause = { isPlaying = !isPlaying },
                                    onOpenAudioPicker = { importLauncher.launch(arrayOf("audio/*", "application/ogg", "*/*")) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }

                        LayoutBlock.REALTIME_MONITOR -> {
                            LayoutBlockContainer(block = block, context = context) {
                                AnalysisDock(
                                    monitorMode = currentPreset.monitorMode,
                                    progressProvider = { playbackProgressState.floatValue },
                                    isPlaying = isPlaying,
                                    onSeek = {
                                        playbackProgressState.floatValue = it
                                        DspNative.setPlaybackPosition(it)
                                    },
                                    onPlayPause = { isPlaying = !isPlaying },
                                    onOpenAudioPicker = { importLauncher.launch(arrayOf("audio/*", "application/ogg", "*/*")) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(currentPreset.visualizerHeightDp.dp)
                                )
                            }
                        }

                        LayoutBlock.METERING_BAR -> {
                            LayoutBlockContainer(block = block, context = context) {
                                DedicatedMeteringBar(modifier = Modifier.fillMaxWidth())
                            }
                        }

                        LayoutBlock.TRANSPORT_DOCK -> {
                            LayoutBlockContainer(block = block, context = context) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    BottomPlayBar(
                                        isPlaying = isPlaying,
                                        globalBypass = AppState.globalBypass,
                                        onGlobalBypassChange = {
                                            AppState.globalBypass = it
                                            DspNative.setGlobalBypass(it)
                                        },
                                        progressProvider = { playbackProgressState.floatValue },
                                        onPlayPause = { isPlaying = !isPlaying },
                                        onSeek = {
                                            playbackProgressState.floatValue = it
                                            DspNative.setPlaybackPosition(it)
                                        },
                                        onOpenAudioPicker = { importLauncher.launch(arrayOf("audio/*", "application/ogg", "*/*")) }
                                    )

                                    // Studio Header Navigation Tabs (Moved beneath the player!)
                                    StudioHeaderNavTabs(
                                        currentPage = appPagerState.currentPage,
                                        onTabSelected = { targetPage ->
                                            coroutineScope.launch { appPagerState.animateScrollToPage(targetPage) }
                                        }
                                    )

                                    com.example.ui.components.BottomMasterToolsBar(
                                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                        onOpenAiAssistant = { AppState.showSmartAiMasteringDialog = true },
                                        onOpenProjects = { showProjectManagerDialog = true },
                                        onOpenProfiles = { showPresets = true },
                                        onOpenMusicFolder = { showMusicFolderDialog = true },
                                        onOpenAudioPicker = { importLauncher.launch(arrayOf("audio/*", "application/ogg", "*/*")) },
                                        onOpenExport = { showExportDialog = true },
                                        onOpenQuickDpi = { showQuickDpiDialog = true },
                                        onOpenTheme = { showThemeDialog = true },
                                        onToggleLayoutEditor = { LayoutManager.isEditorModeActive = !LayoutManager.isEditorModeActive },
                                        onOpenLayoutPresets = { showLayoutEditorDialog = true },
                                        onResetLayout = {
                                            LayoutManager.resetToDefault(context)
                                            Toast.makeText(context, "Layout restaurado para o padrão", Toast.LENGTH_SHORT).show()
                                        },
                                        onOpenBatchQueue = { showBatchQueue = true },
                                        onOpenExportFolder = { folderPickerLauncher.launch(null) },
                                        onOpenOboeSettings = { showOboeSettings = true }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Render according to Orientation
            if (currentPreset.chainOrientation == ChainOrientation.VERTICAL_SIDEBAR) {
                // Split Screen: Left vertical chain rack + Right dynamic column
                Row(modifier = Modifier.fillMaxSize()) {
                    if (!currentPreset.hiddenBlocks.contains(LayoutBlock.SIGNAL_CHAIN)) {
                        LayoutBlockContainer(block = LayoutBlock.SIGNAL_CHAIN, context = context) {
                            ModuleRackVerticalSidebar(
                                modules = modules,
                                selectedModuleIndex = selectedModuleIndex,
                                onModuleSelected = { selectedModuleIndex = it },
                                onMoveModule = onMoveModule,
                                onOpenChainManager = { showChainDialog = true },
                                onOpenAddPlugin = {
                                    insertPluginIndex = null
                                    showAddPluginDialog = true
                                },
                                isPlaying = isPlaying
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f)
                    ) {
                        currentPreset.blockOrder.forEach { block ->
                            if (block != LayoutBlock.SIGNAL_CHAIN) {
                                renderBlock(block)
                            }
                        }
                    }
                }
            } else {
                // Standard Stacked Column based on custom blockOrder
                Column(modifier = Modifier.fillMaxSize()) {
                    currentPreset.blockOrder.forEach { block ->
                        renderBlock(block)
                    }
                }
            }
                    } // End Column Page 0 (Master Chain)
                } else {
                    // PAGE 1: MOBILE MULTI-TRACK MIXER
                    Column(modifier = Modifier.fillMaxSize()) {
                        IsolatedMixerViewHost(
                            context = context,
                            tracks = mixerTracks,
                            isPlaying = isPlaying,
                            progressProvider = { playbackProgressState.floatValue },
                            onPlayPause = { isPlaying = !isPlaying },
                            onSeek = {
                                playbackProgressState.floatValue = it
                                DspNative.setPlaybackPosition(it)
                            },
                            onRenderDspEditor = { slotModule, onBypassToggle ->
                                ExpandedControls(
                                    moduleId = slotModule.id,
                                    moduleName = slotModule.name,
                                    isBypassed = slotModule.bypassed,
                                    onBypassToggle = onBypassToggle,
                                    module = slotModule,
                                    hideHeader = true
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )

                        // Global Play Control & Tools visible at the bottom of the Mixer View
                        Column(modifier = Modifier.fillMaxWidth()) {
                            BottomPlayBar(
                                isPlaying = isPlaying,
                                globalBypass = AppState.globalBypass,
                                onGlobalBypassChange = {
                                    AppState.globalBypass = it
                                    DspNative.setGlobalBypass(it)
                                },
                                progressProvider = { playbackProgressState.floatValue },
                                onPlayPause = { isPlaying = !isPlaying },
                                onSeek = {
                                    playbackProgressState.floatValue = it
                                    DspNative.setPlaybackPosition(it)
                                },
                                onOpenAudioPicker = { importLauncher.launch(arrayOf("audio/*", "application/ogg", "*/*")) }
                            )

                            // Studio Header Navigation Tabs (Moved beneath the player!)
                            StudioHeaderNavTabs(
                                currentPage = appPagerState.currentPage,
                                onTabSelected = { targetPage ->
                                    coroutineScope.launch { appPagerState.animateScrollToPage(targetPage) }
                                }
                            )

                            com.example.ui.components.BottomMasterToolsBar(
                                onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                onOpenAiAssistant = { AppState.showSmartAiMasteringDialog = true },
                                onOpenProjects = { showProjectManagerDialog = true },
                                onOpenProfiles = { showPresets = true },
                                onOpenMusicFolder = { showMusicFolderDialog = true },
                                onOpenAudioPicker = { importLauncher.launch(arrayOf("audio/*", "application/ogg", "*/*")) },
                                onOpenExport = { showExportDialog = true },
                                onOpenQuickDpi = { showQuickDpiDialog = true },
                                onOpenTheme = { showThemeDialog = true },
                                onToggleLayoutEditor = { LayoutManager.isEditorModeActive = !LayoutManager.isEditorModeActive },
                                onOpenLayoutPresets = { showLayoutEditorDialog = true },
                                onResetLayout = {
                                    LayoutManager.resetToDefault(context)
                                    Toast.makeText(context, "Layout restaurado para o padrão", Toast.LENGTH_SHORT).show()
                                },
                                onOpenBatchQueue = { showBatchQueue = true },
                                onOpenExportFolder = { folderPickerLauncher.launch(null) },
                                onOpenOboeSettings = { showOboeSettings = true }
                            )
                        }
                    }
                }
            } // End HorizontalPager
        } // End Main Column
    } // End Scaffold

        // Left-side expandable fan workspace tab
        com.example.ui.components.LeftFanWorkspacePanel(
            isOpen = isLeftFanOpen,
            onOpenChange = { isLeftFanOpen = it },
            projectViewModel = projectViewModel,
            modules = modules,
            onMoveDspModule = onMoveModule,
            onToggleDspModuleBypass = { idx ->
                if (idx in modules.indices) {
                    val m = modules[idx]
                    val nextBypass = !m.bypassed
                    m.bypassed = nextBypass
                    val sameTypeBefore = modules.take(idx).count { it.id == m.id }
                    if (sameTypeBefore > 0) {
                        try {
                            DspNative.setModuleInstanceBypass(m.id, sameTypeBefore, nextBypass)
                        } catch (_: Throwable) {}
                    } else {
                        when (m.id) {
                            0 -> { AppState.eqBypass = nextBypass; DspNative.setEqBypass(nextBypass) }
                            1 -> { AppState.compBypass = nextBypass; DspNative.setCompBypass(nextBypass) }
                            2 -> { AppState.clipperBypass = nextBypass; DspNative.setClipperBypass(nextBypass) }
                            4 -> { AppState.inflatorBypass = nextBypass; DspNative.setInflatorBypass(nextBypass) }
                            5 -> { AppState.tsBypass = nextBypass; DspNative.setTsBypass(nextBypass) }
                            6 -> { AppState.imBypass = nextBypass; DspNative.setImagerBypass(nextBypass) }
                            7 -> { AppState.fftxBypass = nextBypass; DspNative.setFftXBypass(nextBypass) }
                            8 -> { AppState.mbDynBypass = nextBypass; DspNative.setMBDynamicsBypass(nextBypass) }
                            9 -> { AppState.jsfxBypass = nextBypass; DspNative.setJsfxBypass(nextBypass) }
                            10 -> { AppState.tseBypass = nextBypass; DspNative.setTSEBypass(nextBypass) }
                            11 -> { AppState.mbProBypass = nextBypass; DspNative.setMultibandBypass(nextBypass) }
                            12 -> { AppState.irConvolverBypass = nextBypass; DspNative.setIrBypass(nextBypass) }
                            13 -> { AppState.prismaticBypass = nextBypass; DspNative.setPrismaticBypass(nextBypass) }
                            15 -> { AppState.neuralTransientBypass = nextBypass; DspNative.setNeuralTransientBypass(nextBypass) }
                            16 -> { AppState.spiffTextureBypass = nextBypass; DspNative.setSpiffTextureBypass(nextBypass) }
                            17 -> { AppState.vulfCompBypass = nextBypass; DspNative.setVulfCompressorBypass(nextBypass) }
                            18 -> { AppState.alignBypass = nextBypass; DspNative.setAlignBypass(nextBypass) }
                            19 -> { AppState.ottBypass = nextBypass; DspNative.setOttBypass(nextBypass) }
                            20 -> { AppState.tryCompressBypass = nextBypass; DspNative.setTryCompressBypass(nextBypass) }
                            21 -> { AppState.smartCompBypass = nextBypass; DspNative.setSmartCompBypass(nextBypass) }
                            22 -> { AppState.blomDynamicsBypass = nextBypass; DspNative.setBlomDynamicsBypass(nextBypass) }
                            23 -> DspNative.setUltimateCompParam(23, if (nextBypass) 1f else 0f)
                            24 -> { AppState.adpEqBypass = nextBypass; DspNative.setAdaptiveEqBypass(nextBypass) }
                            25 -> { AppState.puncherBypass = nextBypass; DspNative.setPuncherOneBypass(nextBypass) }
                            26 -> { AppState.intensifyBypass = nextBypass; DspNative.setIntensifyBypass(nextBypass) }
                            27 -> { AppState.perfectEndsBypass = nextBypass; DspNative.setPerfectEndsBypass(nextBypass) }
                            28 -> { AppState.bloomMaxProBypass = nextBypass; DspNative.setBloomMaxProBypass(nextBypass) }
                        }
                    }
                    PresetManager.markModified()
                }
            },
            onOpenAddPlugin = {
                insertPluginIndex = null
                showAddPluginDialog = true
            },
            onNewCleanProject = {
                projectViewModel.createNewCleanProject()
                com.example.project.AutosaveManager.clearRecoverySession(context)
                modules.clear()
                selectedModuleIndex = 0
                Toast.makeText(context, "Novo projeto limpo criado!", Toast.LENGTH_SHORT).show()
            },
            onExportJsonSaf = { projName ->
                pendingJsonProjectName = projName
                val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm", java.util.Locale.getDefault()).format(java.util.Date())
                exportJsonLauncher.launch("${projName.replace(" ", "_")}_$stamp.json")
            },
            onImportJsonSaf = {
                importJsonLauncher.launch(arrayOf("application/json", "*/*"))
            },
            onOpenProjectManager = { showProjectManagerDialog = true },
            onOpenAudioPicker = { importLauncher.launch(arrayOf("audio/*", "application/ogg", "*/*")) },
            onOpenMusicFolder = { showMusicFolderDialog = true },
            onOpenExportAudio = { showExportDialog = true },
            onOpenProfiles = { showPresets = true },
            onOpenAiAssistant = { AppState.showSmartAiMasteringDialog = true },
            onOpenSidechainMatrix = { AppState.showGlobalSidechainMatrix = true },
            onOpenOboeSettings = { showOboeSettings = true },
            onOpenLayoutEditorDialog = { showLayoutEditorDialog = true },
            onThemeSelected = { newTheme ->
                AppState.setVisualTheme(newTheme, context)
                val targetPresetId = when (newTheme) {
                    com.example.ui.theme.AppVisualTheme.M3_SLIM -> "preset_m3_slim"
                    com.example.ui.theme.AppVisualTheme.M3_OLED -> "preset_m3_oled"
                    com.example.ui.theme.AppVisualTheme.M3_MATTE -> "preset_m3_matte"
                    com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> "preset_ios6"
                    com.example.ui.theme.AppVisualTheme.AERO_GLASS -> "preset_aeroglass"
                    com.example.ui.theme.AppVisualTheme.IOS26_GLASS -> "preset_aeroglass"
                    com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> "preset_white_studio"
                    com.example.ui.theme.AppVisualTheme.DARK_OLED -> "preset_dark_oled"
                    com.example.ui.theme.AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> "preset_dark_oled"
                }
                LayoutManager.BUILT_IN_PRESETS.firstOrNull { it.id == targetPresetId }?.let { matchedPreset ->
                    LayoutManager.applyPreset(matchedPreset, context)
                }
                Toast.makeText(context, "Tema aplicado: ${newTheme.title}", Toast.LENGTH_SHORT).show()
            }
        )

        } // End Box
    } // End ModalNavigationDrawer

    if (showQuickDpiDialog) {
        com.example.ui.components.QuickDpiScaleDialog(
            currentScale = LayoutManager.activePreset.uiDensityScale,
            onScaleChange = { LayoutManager.setUiDensityScale(it, context) },
            onDismiss = { showQuickDpiDialog = false }
        )
    }

    if (showMusicFolderDialog) {
        com.example.ui.components.MusicFolderDialog(
            onDismiss = { showMusicFolderDialog = false },
            onPickFolderClick = {
                musicFolderPickerLauncher.launch(null)
            },
            onRescanClick = {
                coroutineScope.launch {
                    com.example.music.MusicFolderManager.rescanCurrentFolder(context)
                    Toast.makeText(context, "Lista de músicas atualizada!", Toast.LENGTH_SHORT).show()
                }
            },
            onTrackSelected = { track ->
                val path = copyUriToTempFile(context, track.uri)
                if (path != null) {
                    AppState.importedAudioPath = path
                    AppState.audioSourceUri = track.uri.toString()
                    val success = DspNative.loadAudioFile(path)
                    if (success) {
                        playbackProgressState.floatValue = 0f
                        val detectedSr = DspNative.getAudioSampleRate()
                        if (detectedSr > 0) {
                            AppState.sourceSampleRate = detectedSr
                            exportSampleRate = detectedSr
                        }
                        val detectedCh = DspNative.getAudioChannels()
                        if (detectedCh > 0) {
                            AppState.sourceChannels = detectedCh
                        }
                        AppState.lastImportedTrackName = track.name.substringBeforeLast(".")
                        if (mixerTracks.isNotEmpty()) {
                            mixerTracks[0].audioFileName = track.name
                            val realPeaks = DspNative.getTrackWaveform(0, 80)
                            if (realPeaks.isNotEmpty() && realPeaks.any { p -> p > 0.001f }) {
                                mixerTracks[0].waveformPeaks = realPeaks.toList()
                            }
                        }
                        Toast.makeText(context, "Carregado: ${track.name}", Toast.LENGTH_SHORT).show()
                        showMusicFolderDialog = false
                    } else {
                        Toast.makeText(context, "Falha ao carregar áudio", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    if (AppState.showSmartAiMasteringDialog) {
        com.example.ui.components.SmartAiMasteringDialog(
            onDismiss = { AppState.showSmartAiMasteringDialog = false },
            onApplyChain = { newChain ->
                AppState.chainOrder.clear()
                AppState.chainOrder.addAll(newChain)
                if (newChain.isNotEmpty()) {
                    selectedModuleIndex = 0
                }
            }
        )
    }

    if (AppState.showGlobalSidechainMatrix) {
        val pluginList = remember(modules) {
            modules.map { com.example.ui.components.SidechainPluginInfo(it.id, it.name) }
        }
        com.example.ui.components.SmartSidechainMatrixDialog(
            allPlugins = pluginList,
            trackNames = AppState.availableTrackNames,
            onDismiss = { AppState.showGlobalSidechainMatrix = false }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Album,
                            contentDescription = null,
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Render & Export Audio", color = White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Processamento DSP Offline com Alta Precisão", color = LightGray, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = { showExportDialog = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = LightGray)
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Smart Filename Section
                    Text("Nome do Arquivo (Auto-Sugerido)", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = exportRenderFileName,
                        onValueChange = { exportRenderFileName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Default.AudioFile, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(20.dp))
                        },
                        trailingIcon = {
                            IconButton(onClick = {
                                exportRenderFileName = AppState.generateSmartRenderName(exportSampleRate, exportBitDepth, exportCustomBaseName)
                            }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Regenerar nome inteligente", tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = White,
                            unfocusedTextColor = White,
                            focusedBorderColor = AppState.invertedAccentColor,
                            unfocusedBorderColor = MediumGray,
                            focusedContainerColor = Color.Black.copy(alpha = 0.5f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.3f)
                        )
                    )

                    Spacer(Modifier.height(8.dp))

                    // Counter Stepper & Quick Suggesters Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Stepper Chip
                        Surface(
                            color = MediumGray.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.4f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("#${AppState.renderCounter}", color = White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Spacer(Modifier.width(4.dp))
                                IconButton(
                                    onClick = {
                                        if (AppState.renderCounter > 1) {
                                            AppState.renderCounter--
                                            AppState.saveExportPreferences(context)
                                            exportRenderFileName = AppState.generateSmartRenderName(exportSampleRate, exportBitDepth, exportCustomBaseName)
                                        }
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Diminuir", tint = LightGray, modifier = Modifier.size(14.dp))
                                }
                                IconButton(
                                    onClick = {
                                        AppState.renderCounter++
                                        AppState.saveExportPreferences(context)
                                        exportRenderFileName = AppState.generateSmartRenderName(exportSampleRate, exportBitDepth, exportCustomBaseName)
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Aumentar", tint = AppState.invertedAccentColor, modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        // Prefix chips
                        FilterChip(
                            selected = exportCustomBaseName == "Render Master",
                            onClick = {
                                exportCustomBaseName = "Render Master"
                                exportRenderFileName = AppState.generateSmartRenderName(exportSampleRate, exportBitDepth, "Render Master")
                            },
                            label = { Text("Render Master", fontSize = 11.sp) }
                        )

                        if (AppState.lastImportedTrackName != null) {
                            FilterChip(
                                selected = exportCustomBaseName == AppState.lastImportedTrackName,
                                onClick = {
                                    exportCustomBaseName = AppState.lastImportedTrackName!!
                                    exportRenderFileName = AppState.generateSmartRenderName(exportSampleRate, exportBitDepth, exportCustomBaseName)
                                },
                                label = { 
                                    Text(
                                        AppState.lastImportedTrackName!!,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    ) 
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Audio Format Selection (Formato de Áudio)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Formato de Áudio", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(AppState.exportFormat.description, color = AppState.invertedAccentColor, fontSize = 10.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.example.model.AudioExportFormat.values().forEach { fmt ->
                            FilterChip(
                                selected = AppState.exportFormat == fmt,
                                onClick = {
                                    AppState.exportFormat = fmt
                                    AppState.saveExportPreferences(context)
                                    if (fmt == com.example.model.AudioExportFormat.MP3) {
                                        exportBitDepth = 16
                                    } else if (fmt == com.example.model.AudioExportFormat.FLAC && exportBitDepth == 32) {
                                        exportBitDepth = 24
                                    }
                                    exportRenderFileName = AppState.generateSmartRenderName(exportSampleRate, exportBitDepth, exportCustomBaseName, fmt)
                                },
                                label = {
                                    Text(
                                        when(fmt) {
                                            com.example.model.AudioExportFormat.WAV -> "WAV (PCM)"
                                            com.example.model.AudioExportFormat.MP3 -> "MP3 (320k HQ)"
                                            com.example.model.AudioExportFormat.FLAC -> "FLAC (Lossless)"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = if (AppState.exportFormat == fmt) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Sample Rate Selection
                    Text("Sample Rate (Taxa de Amostragem)", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    val standardRates = listOf(44100, 48000, 96000, 192000)
                    val availableRates = if (AppState.sourceSampleRate > 0 && AppState.sourceSampleRate !in standardRates) {
                        listOf(AppState.sourceSampleRate) + standardRates
                    } else {
                        standardRates
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableRates.forEach { rate ->
                            val baseLabel = when(rate) {
                                44100 -> "44.1k"
                                48000 -> "48k"
                                96000 -> "96k"
                                192000 -> "192k"
                                else -> "${rate/1000}k"
                            }
                            val label = if (rate == AppState.sourceSampleRate) "$baseLabel★" else baseLabel
                            FilterChip(
                                selected = exportSampleRate == rate,
                                onClick = {
                                    exportSampleRate = rate
                                    exportRenderFileName = AppState.generateSmartRenderName(rate, exportBitDepth, exportCustomBaseName, AppState.exportFormat)
                                },
                                label = { Text(label, fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Bit Depth / Quality Selection
                    if (AppState.exportFormat == com.example.model.AudioExportFormat.MP3) {
                        Text("Resolução & Taxa de Bits", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            color = Color(0xFF141923),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.HighQuality, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("MP3 Máxima Qualidade: 320 kbps CBR", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("Codificação estereofônica de alta fidelidade calibrada a 16-bit PCM", color = LightGray, fontSize = 10.sp)
                                }
                            }
                        }
                    } else {
                        val availableDepths = if (AppState.exportFormat == com.example.model.AudioExportFormat.FLAC) {
                            listOf(16, 24)
                        } else {
                            listOf(16, 24, 32)
                        }
                        Text("Bit Depth (Resolução em Bits)", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableDepths.forEach { depth ->
                                val label = when(depth) {
                                    16 -> "16-bit (CD)"
                                    24 -> if (AppState.exportFormat == com.example.model.AudioExportFormat.FLAC) "24-bit Studio Lossless" else "24-bit Studio"
                                    32 -> "32-bit Float"
                                    else -> "$depth-bit"
                                }
                                FilterChip(
                                    selected = exportBitDepth == depth,
                                    onClick = {
                                        exportBitDepth = depth
                                        exportRenderFileName = AppState.generateSmartRenderName(exportSampleRate, depth, exportCustomBaseName, AppState.exportFormat)
                                    },
                                    label = { Text(label, fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Configurações de Exportação e Processamento (Struct RenderSettings)
                    Surface(
                        color = Color(0xFF0F131C),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF263045)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Engineering,
                                    contentDescription = null,
                                    tint = AppState.invertedAccentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Configurações de Exportação & DSP",
                                    color = White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            // OversamplingMode (Anti-Aliasing Offline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Oversampling Mode", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text(AppState.renderSettings.oversamplingMode.description, color = AppState.invertedAccentColor, fontSize = 10.sp)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                com.example.model.OversamplingMode.values().forEach { mode ->
                                    FilterChip(
                                        selected = AppState.renderSettings.oversamplingMode == mode,
                                        onClick = {
                                            AppState.renderSettings = AppState.renderSettings.copy(oversamplingMode = mode)
                                            DspNative.setRenderSettings(AppState.renderSettings.interpolationPoints, mode.multiplier)
                                            AppState.saveExportPreferences(context)
                                        },
                                        label = { Text(mode.label, fontSize = 11.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            // InterpolationPoints (Ajuste Frequência/Sinc)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Pontos de Interpolação (Sinc)", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("${AppState.renderSettings.interpolationPoints} pts", color = AppState.invertedAccentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(64, 128, 256, 500).forEach { pts ->
                                    FilterChip(
                                        selected = AppState.renderSettings.interpolationPoints == pts,
                                        onClick = {
                                            AppState.renderSettings = AppState.renderSettings.copy(interpolationPoints = pts)
                                            DspNative.setRenderSettings(pts, AppState.renderSettings.oversamplingMode.multiplier)
                                            AppState.saveExportPreferences(context)
                                        },
                                        label = { Text("$pts pts", fontSize = 11.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            // WaveformDetailLevel (Visualização contínua)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Waveform Detail Level", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text(AppState.renderSettings.waveformDetailLevel.description, color = AppState.invertedAccentColor, fontSize = 10.sp)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                com.example.model.WaveformDetailLevel.values().forEach { level ->
                                    FilterChip(
                                        selected = AppState.renderSettings.waveformDetailLevel == level,
                                        onClick = {
                                            AppState.renderSettings = AppState.renderSettings.copy(waveformDetailLevel = level)
                                            AppState.saveExportPreferences(context)
                                        },
                                        label = { Text(level.label, fontSize = 11.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Output Options Section (RenderExport: save_local_storage, upload_cloud, both)
                    Text("Destino da Exportação (Output Options)", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.example.model.RenderOutputOption.values().forEach { opt ->
                            FilterChip(
                                selected = AppState.renderSettings.outputOption == opt,
                                onClick = {
                                    AppState.renderSettings = AppState.renderSettings.copy(outputOption = opt)
                                    AppState.saveExportPreferences(context)
                                },
                                label = {
                                    Text(
                                        when(opt) {
                                            com.example.model.RenderOutputOption.SAVE_LOCAL_STORAGE -> "Local"
                                            com.example.model.RenderOutputOption.UPLOAD_CLOUD -> "SoundCloud"
                                            com.example.model.RenderOutputOption.BOTH -> "Local + Nuvem"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = if (AppState.renderSettings.outputOption == opt) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Third-party upload: SoundCloud OAuth2 fields (cover_art, track_title, tags)
                    if (AppState.renderSettings.outputOption != com.example.model.RenderOutputOption.SAVE_LOCAL_STORAGE) {
                        Surface(
                            color = Color(0xFF16121D),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFFF5500).copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.CloudUpload,
                                        contentDescription = "SoundCloud",
                                        tint = Color(0xFFFF5500),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("SoundCloud • Upload na Nuvem", color = White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(
                                            if (SoundCloudManager.isAuthenticated) "OAuth2 Ativo: @${SoundCloudManager.currentUser?.username ?: "SoundCloud"}" else "Autenticação OAuth2 Ativa",
                                            color = Color(0xFFFF7722),
                                            fontSize = 10.sp
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Field 1: Cover Art
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF24202D))
                                            .border(1.dp, Color(0xFF3B3346), RoundedCornerShape(8.dp))
                                            .clickable {
                                                soundCloudCoverPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (SoundCloudManager.uploadConfig.coverArtUri != null) {
                                            AsyncImage(
                                                model = SoundCloudManager.uploadConfig.coverArtUri,
                                                contentDescription = "Cover",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = Color(0xFFFF7722), modifier = Modifier.size(22.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Capa do Álbum (Cover Art)", color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            if (SoundCloudManager.uploadConfig.coverArtUri != null) "✓ Imagem vinculada ao upload" else "Selecione arte de capa",
                                            color = if (SoundCloudManager.uploadConfig.coverArtUri != null) Color(0xFF22C55E) else LightGray,
                                            fontSize = 10.sp
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            soundCloudCoverPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(if (SoundCloudManager.uploadConfig.coverArtUri != null) "Trocar" else "Capa", fontSize = 10.sp, color = White)
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Field 2: Track Title
                                OutlinedTextField(
                                    value = SoundCloudManager.uploadConfig.trackTitle,
                                    onValueChange = {
                                        SoundCloudManager.uploadConfig = SoundCloudManager.uploadConfig.copy(trackTitle = it)
                                    },
                                    label = { Text("Título da Faixa (Track Title)", fontSize = 10.sp) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFFFF5500),
                                        unfocusedBorderColor = Color(0xFF334155),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    )
                                )

                                Spacer(Modifier.height(8.dp))

                                // Field 3: Tags
                                OutlinedTextField(
                                    value = SoundCloudManager.uploadConfig.tags,
                                    onValueChange = {
                                        SoundCloudManager.uploadConfig = SoundCloudManager.uploadConfig.copy(tags = it)
                                    },
                                    label = { Text("Tags SoundCloud (Tags / Gênero)", fontSize = 10.sp) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFFFF5500),
                                        unfocusedBorderColor = Color(0xFF334155),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    )
                                )

                                Spacer(Modifier.height(6.dp))

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("#EDM", "#Mastering", "#Lossless", "#RenderDSP").forEach { pt ->
                                        SuggestionChip(
                                            onClick = {
                                                if (!SoundCloudManager.uploadConfig.tags.contains(pt)) {
                                                    val cur = SoundCloudManager.uploadConfig.tags
                                                    SoundCloudManager.uploadConfig = SoundCloudManager.uploadConfig.copy(
                                                        tags = if (cur.isBlank()) pt else "$cur, $pt"
                                                    )
                                                }
                                            },
                                            label = { Text(pt, fontSize = 9.sp, color = Color(0xFFFF7722)) }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                    }

                    // Export Folder Section
                    Surface(
                        color = Color.Black.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (AppState.exportFolderUri != null) AppState.invertedAccentColor.copy(alpha = 0.6f) else MediumGray.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = if (AppState.exportFolderUri != null) AppState.invertedAccentColor else LightGray,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pasta Padrão de Salvamento", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (AppState.exportFolderName != null) {
                                        Text("📁 ${AppState.exportFolderName}", color = AppState.invertedAccentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text("✓ Gravação direta automática com 1 clique", color = EmeraldGreen, fontSize = 10.sp)
                                    } else {
                                        Text("Nenhuma pasta configurada (salvará perguntando o local a cada vez)", color = LightGray, fontSize = 11.sp)
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (AppState.exportFolderUri != null) {
                                    TextButton(
                                        onClick = {
                                            AppState.exportFolderUri = null
                                            AppState.exportFolderName = null
                                            AppState.saveExportPreferences(context)
                                        }
                                    ) {
                                        Text("Remover", color = Color.Red.copy(alpha = 0.8f), fontSize = 12.sp)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { folderPickerLauncher.launch(null) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("Alterar Pasta", fontSize = 12.sp, color = White)
                                    }
                                } else {
                                    Button(
                                        onClick = { folderPickerLauncher.launch(null) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Definir Pasta para Salvar Todas as Renderizações", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isCloudActive = AppState.renderSettings.outputOption != com.example.model.RenderOutputOption.SAVE_LOCAL_STORAGE
                    val confirmBtnLabel = when(AppState.renderSettings.outputOption) {
                        com.example.model.RenderOutputOption.UPLOAD_CLOUD -> "RENDERIZAR & UPLOAD SOUNDCLOUD"
                        com.example.model.RenderOutputOption.BOTH -> "RENDERIZAR & PUBLICAR (LOCAL + NUVEM)"
                        else -> if (AppState.exportFolderUri != null) "RENDERIZAR NA PASTA" else "RENDERIZAR & SALVAR"
                    }
                    val confirmBtnColor = if (AppState.renderSettings.outputOption == com.example.model.RenderOutputOption.UPLOAD_CLOUD) Color(0xFFFF5500) else AppState.invertedAccentColor

                    if (AppState.exportFolderUri != null) {
                        Button(
                            onClick = {
                                executeExportToFolder(exportRenderFileName)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = confirmBtnColor)
                        ) {
                            Icon(if (isCloudActive) Icons.Default.CloudUpload else Icons.Default.FlashOn, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(confirmBtnLabel, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    showExportDialog = false
                                    val format = AppState.exportFormat
                                    val finalName = if (exportRenderFileName.contains('.')) exportRenderFileName else "$exportRenderFileName.${format.extension}"
                                    exportLauncher.launch(finalName)
                                }
                            ) {
                                Text("Salvar Como... (Outro Local)", color = LightGray, fontSize = 12.sp)
                            }

                            TextButton(onClick = { showExportDialog = false }) {
                                Text("Cancelar", color = LightGray, fontSize = 12.sp)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    showExportDialog = false
                                    val format = AppState.exportFormat
                                    val finalName = if (exportRenderFileName.contains('.')) exportRenderFileName else "$exportRenderFileName.${format.extension}"
                                    exportLauncher.launch(finalName)
                                }
                            ) {
                                Text("Salvar Como...", color = LightGray, fontSize = 12.sp)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showExportDialog = false }) {
                                    Text("Cancelar", color = LightGray)
                                }
                                Button(
                                    onClick = {
                                        executeExportDirect(exportRenderFileName)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = confirmBtnColor)
                                ) {
                                    Text(confirmBtnLabel, color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = null,
            containerColor = if (AppState.bgUri != null) Color.Black.copy(alpha = 0.92f) else DarkGray
        )
    }
    
    if (isExporting) {
        RenderProgressDialog(
            exportProgress = exportProgress,
            renderStepLabel = exportCurrentStepLabel,
            fileName = exportRenderFileName,
            formatName = AppState.exportFormat.displayName,
            sampleRate = exportSampleRate,
            bitDepth = exportBitDepth,
            samplePeaks = mixerTracks.firstOrNull()?.waveformPeaks
        )
    }

    if (showSoundCloudDialog && soundCloudTargetFile != null) {
        SoundCloudUploadDialog(
            audioFile = soundCloudTargetFile!!,
            initialTitle = exportRenderFileName.substringBeforeLast('.'),
            onDismiss = {
                showSoundCloudDialog = false
                soundCloudTargetFile = null
            },
            onUploadSuccess = { url ->
                Toast.makeText(context, "Publicado no SoundCloud: $url", Toast.LENGTH_LONG).show()
            }
        )
    }



    if (showBatchQueue) {
        AlertDialog(
            onDismissRequest = { if (!isBatchProcessing) showBatchQueue = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxSize().padding(16.dp),
            containerColor = DarkGray,
            title = {
                Text("Batch Processing Queue", color = AppState.themeColor, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Button(
                            onClick = { multiFileLauncher.launch("audio/*") },
                            enabled = !isBatchProcessing,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen)
                        ) {
                            Text("Add Files", color = DarkGray)
                        }
                        Button(
                            onClick = { batchFiles.clear() },
                            enabled = !isBatchProcessing && batchFiles.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed)
                        ) {
                            Text("Clear", color = White)
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black).padding(8.dp)) {
                        items(batchFiles.size) { i ->
                            val item = batchFiles[i]
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, color = White, fontSize = 14.sp, maxLines = 1)
                                    Text(item.status, color = if(item.status == "Done") EmeraldGreen else if(item.status.contains("Error")) NeonRed else LightGray, fontSize = 12.sp)
                                }
                                IconButton(onClick = { batchFiles.removeAt(i) }, enabled = !isBatchProcessing) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = NeonRed)
                                }
                            }
                            HorizontalDivider(color = MediumGray)
                        }
                    }
                    
                    if (isBatchProcessing) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Processing: ${(batchProgress * 100).toInt()}%", color = White)
                        LinearProgressIndicator(progress = { batchProgress }, modifier = Modifier.fillMaxWidth(), color = AppState.themeColor)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { batchFolderLauncher.launch(null) },
                    enabled = !isBatchProcessing && batchFiles.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = AppState.themeColor)
                ) {
                    Text("Process ${batchFiles.size} Files", color = DarkGray)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchQueue = false }, enabled = !isBatchProcessing) {
                    Text("Close", color = LightGray)
                }
            }
        )
    }

    if (showPresets) {
        PresetManagerDialog(
            repository = presetRepository,
            modules = modules,
            onDismiss = { showPresets = false }
        )
    }

    if (showProjectManagerDialog) {
        com.example.project.ProjectsManagerDialog(
            projectViewModel = projectViewModel,
            onDismiss = { showProjectManagerDialog = false }
        )
    }

    if (showChainDialog) {
        ChainRoutingDialog(
            modules = modules,
            onMoveModule = onMoveModule,
            onRemoveModule = onRemoveModule,
            onOpenAddPlugin = { index ->
                insertPluginIndex = index
                showAddPluginDialog = true
            },
            onCloneModule = { index ->
                if (index in modules.indices) {
                    val source = modules[index]
                    val cloned = AudioEngineManager.clonePluginInstance(source)
                    val insertPos = index + 1
                    modules.add(insertPos, cloned)
                    AppState.chainOrder.add(insertPos, cloned.id)
                    syncNativeSignalChain(modules)
                    PresetManager.markModified()
                }
            },
            onSwapModules = { srcIdx, tgtIdx ->
                if (srcIdx in modules.indices && tgtIdx in modules.indices && srcIdx != tgtIdx) {
                    val selectedModInstanceId = modules.getOrNull(selectedModuleIndex)?.instanceId
                    val tmp = modules[srcIdx]
                    modules[srcIdx] = modules[tgtIdx]
                    modules[tgtIdx] = tmp
                    AppState.chainOrder.clear()
                    AppState.chainOrder.addAll(modules.map { it.id })
                    syncNativeSignalChain(modules)
                    PresetManager.markModified()
                    if (selectedModInstanceId != null) {
                        val newIdx = modules.indexOfFirst { it.instanceId == selectedModInstanceId }
                        if (newIdx != -1) selectedModuleIndex = newIdx
                    }
                }
            },
            onSetFullOrder = { newOrder ->
                AppState.chainOrder.clear()
                AppState.chainOrder.addAll(newOrder)
                PresetManager.markModified()
            },
            onClearChain = {
                AppState.chainOrder.clear()
                modules.clear()
                syncNativeSignalChain(modules)
                PresetManager.markModified()
                selectedModuleIndex = 0
            },
            onDismiss = { showChainDialog = false }
        )
    }

    if (showAddPluginDialog) {
        AddPluginModal(
            onDismiss = {
                showAddPluginDialog = false
                insertPluginIndex = null
            },
            onPluginSelected = { plugin ->
                val targetIdx = insertPluginIndex
                val newModule = AudioEngineManager.allocatePluginInstance(plugin.id, modules)
                if (targetIdx != null && targetIdx in 0..AppState.chainOrder.size) {
                    AppState.chainOrder.add(targetIdx, plugin.id)
                    modules.add(targetIdx, newModule)
                    selectedModuleIndex = targetIdx
                } else {
                    AppState.chainOrder.add(plugin.id)
                    modules.add(newModule)
                    selectedModuleIndex = (modules.size - 1).coerceAtLeast(0)
                }
                AudioEngineManager.lockPluginFocusByIndex(modules, selectedModuleIndex)
                syncNativeSignalChain(modules)
                PresetManager.markModified()
                showAddPluginDialog = false
                insertPluginIndex = null
            },
            activePluginIds = AppState.chainOrder.toList(),
            insertAtIndex = insertPluginIndex
        )
    }

    if (showLayoutEditorDialog) {
        LayoutEditorDialog(
            context = context,
            onDismiss = { showLayoutEditorDialog = false }
        )
    }

    if (showThemeDialog) {
        com.example.ui.ThemeSelectionDialog(
            currentTheme = AppState.currentVisualTheme,
            onThemeSelected = { newTheme ->
                AppState.setVisualTheme(newTheme, context)
                // Also optionally align the layout preset to match the theme
                val targetPresetId = when (newTheme) {
                    com.example.ui.theme.AppVisualTheme.M3_SLIM -> "preset_m3_slim"
                    com.example.ui.theme.AppVisualTheme.M3_OLED -> "preset_m3_oled"
                    com.example.ui.theme.AppVisualTheme.M3_MATTE -> "preset_m3_matte"
                    com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> "preset_ios6"
                    com.example.ui.theme.AppVisualTheme.AERO_GLASS -> "preset_aeroglass"
                    com.example.ui.theme.AppVisualTheme.IOS26_GLASS -> "preset_aeroglass"
                    com.example.ui.theme.AppVisualTheme.WHITE_STUDIO -> "preset_white_studio"
                    com.example.ui.theme.AppVisualTheme.DARK_OLED -> "preset_dark_oled"
                    com.example.ui.theme.AppVisualTheme.PIXEL_16BIT, AppVisualTheme.PIXEL_16BIT_LITE -> "preset_dark_oled"
                }
                LayoutManager.BUILT_IN_PRESETS.firstOrNull { it.id == targetPresetId }?.let { matchedPreset ->
                    LayoutManager.applyPreset(matchedPreset, context)
                }
                showThemeDialog = false
                Toast.makeText(context, "Tema aplicado: ${newTheme.title}", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showOboeSettings) {
        LaunchedEffect(showOboeSettings) {
            while (showOboeSettings) {
                AppState.updateCpuTelemetry()
                kotlinx.coroutines.delay(200)
            }
        }

        AlertDialog(
            onDismissRequest = { showOboeSettings = false },
            title = { Text("Audio Engine Settings", color = White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text("Backend Engine", color = LightGray, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Oboe", 1 to "AAudio").forEach { (backend, label) ->
                            val isSelected = AppState.audioBackend == backend
                            androidx.compose.material3.FilterChip(
                                selected = isSelected,
                                onClick = {
                                    AppState.audioBackend = backend
                                    val currentMode = if (backend == 1) AppState.aaudioPerformanceMode else AppState.oboePerformanceMode
                                    val currentBuf = if (backend == 1) AppState.aaudioBufferSize else AppState.oboeBufferSize
                                    DspNative.configureAudioStream(backend, currentMode, currentBuf)
                                },
                                label = { Text(label, color = if (isSelected) Color.Black else White) },
                                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppState.themeColor,
                                    selectedLabelColor = Color.Black
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = Color.DarkGray)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Performance Mode", color = LightGray, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    val currentPerfMode = if (AppState.audioBackend == 1) AppState.aaudioPerformanceMode else AppState.oboePerformanceMode
                    listOf(
                        0 to "None (Fallback)",
                        1 to "Low Latency (Pro Audio)",
                        2 to "Power Saving"
                    ).forEach { (mode, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { 
                                    if (AppState.audioBackend == 1) {
                                        AppState.aaudioPerformanceMode = mode
                                    } else {
                                        AppState.oboePerformanceMode = mode
                                    }
                                    DspNative.setOboePerformanceMode(mode)
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = currentPerfMode == mode,
                                onClick = { 
                                    if (AppState.audioBackend == 1) {
                                        AppState.aaudioPerformanceMode = mode
                                    } else {
                                        AppState.oboePerformanceMode = mode
                                    }
                                    DspNative.setOboePerformanceMode(mode)
                                },
                                colors = androidx.compose.material3.RadioButtonDefaults.colors(
                                    selectedColor = AppState.themeColor
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(label, color = White, fontSize = 14.sp)
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Buffer Size", color = LightGray, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    var expanded by remember { mutableStateOf(false) }
                    val bufferOptions = listOf(0, 128, 256, 512, 1024, 2048, 4096)
                    val activeBufferSize = if (AppState.audioBackend == 1) AppState.aaudioBufferSize else AppState.oboeBufferSize
                    val currentLabel = if (activeBufferSize == 0) "Auto" else "$activeBufferSize Frames"
                    
                    Box(modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = { expanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(currentLabel, color = White)
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier.background(DarkGray)
                        ) {
                            bufferOptions.forEach { size ->
                                val label = if (size == 0) "Auto" else "$size Frames"
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(label, color = White) },
                                    onClick = {
                                        if (AppState.audioBackend == 1) {
                                            AppState.aaudioBufferSize = size
                                        } else {
                                            AppState.oboeBufferSize = size
                                        }
                                        DspNative.setOboeBufferSize(size)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = Color.DarkGray)
                    Spacer(modifier = Modifier.height(16.dp))

                    // CPU Core Pinning & Real-Time Priority Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CPU Core Pinning & RT Priority", color = LightGray, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("Snapdragon & ARM Mobile Jitter Elimination", color = Color.Gray, fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (AppState.cpuIsRealtime) Color(0xFF1B5E20) else Color(0xFF424242))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                if (AppState.cpuIsRealtime) "RT ACTIVE (-19)" else "NORMAL",
                                color = if (AppState.cpuIsRealtime) Color(0xFF81C784) else Color.LightGray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val cpuPinOptions = listOf(
                        0 to "Auto Prime Core (Cortex-X / Super Gold)",
                        1 to "Performance Cluster (Big Cores)",
                        2 to "Manual Core Pinning",
                        3 to "Unpinned (OS Default)"
                    )

                    cpuPinOptions.forEach { (mode, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AppState.applyCpuPinning(mode)
                                }
                                .padding(vertical = 3.dp)
                        ) {
                            RadioButton(
                                selected = AppState.cpuPinningMode == mode,
                                onClick = { AppState.applyCpuPinning(mode) },
                                colors = androidx.compose.material3.RadioButtonDefaults.colors(
                                    selectedColor = AppState.themeColor
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(label, color = White, fontSize = 13.sp)
                        }
                    }

                    if (AppState.cpuPinningMode == 2) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Target CPU Core:", color = Color.Gray, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val totalCores = AppState.cpuTotalCores.coerceIn(1, 16)
                            for (core in 0 until totalCores) {
                                val isSelected = AppState.cpuManualCore == core
                                val isPrime = core == AppState.cpuPrimeCoreIndex
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { AppState.applyCpuPinning(2, core) },
                                    label = {
                                        Text(
                                            if (isPrime) "Core $core ★" else "Core $core",
                                            fontSize = 12.sp,
                                            color = if (isSelected) Color.Black else White
                                        )
                                    },
                                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AppState.themeColor,
                                        selectedLabelColor = Color.Black
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E24)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Active Running Core:", color = Color.Gray, fontSize = 12.sp)
                                val coreName = if (AppState.cpuCurrentCore >= 0) {
                                    val isPrime = AppState.cpuCurrentCore == AppState.cpuPrimeCoreIndex
                                    "CPU ${AppState.cpuCurrentCore} " + if (isPrime) "(Prime Core ★)" else "(Big Core)"
                                } else "Detecting..."
                                Text(coreName, color = AppState.themeColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Average Jitter:", color = Color.Gray, fontSize = 12.sp)
                                Text("${String.format("%.1f", AppState.cpuAvgJitterUs)} µs", color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Peak Max Jitter:", color = Color.Gray, fontSize = 12.sp)
                                Text("${String.format("%.1f", AppState.cpuMaxJitterUs)} µs", color = if (AppState.cpuMaxJitterUs > 1000f) Color(0xFFE57373) else Color(0xFFFFB74D), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            if (AppState.cpuJitterSpikes > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Buffer Jitter Spikes:", color = Color.Gray, fontSize = 12.sp)
                                    Text("${AppState.cpuJitterSpikes}", color = Color(0xFFFF8A65), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOboeSettings = false }) { Text("Close", color = AppState.themeColor) }
            },
            containerColor = if (AppState.bgUri != null) Color.Black.copy(alpha=0.85f) else DarkGray
        )
    }
}

@Composable
fun ModuleRack(
    modules: List<DspModuleState>,
    selectedModuleIndex: Int,
    onModuleSelected: (Int) -> Unit,
    onMoveModule: (Int, Int) -> Unit,
    onOpenChainManager: () -> Unit,
    onOpenAddPlugin: (Int?) -> Unit,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var rackViewGrid by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val itemWidthPx = with(density) { 76.dp.toPx() }
    val sharedLivePeak = remember { mutableFloatStateOf(0.05f) }

    // Single shared metering coroutine for all module cards in the rack
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            val levels = FloatArray(4)
            while (isPlaying) {
                DspNative.getVisualizerData(null, null, levels)
                val nextPeak = (maxOf(levels[0], levels[1]) * 1.3f).coerceIn(0.05f, 1f)
                if (kotlin.math.abs(sharedLivePeak.floatValue - nextPeak) > 0.004f) {
                    sharedLivePeak.floatValue = nextPeak
                }
                kotlinx.coroutines.delay(65)
            }
        } else {
            sharedLivePeak.floatValue = 0.05f
        }
    }

    // Auto-scroll to selected index when not actively dragging
    LaunchedEffect(selectedModuleIndex) {
        if (draggingIndex == null && selectedModuleIndex in modules.indices) {
            listState.animateScrollToItem(selectedModuleIndex)
        }
    }

    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                  visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
    val rackTitleColor = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else LightGray
    val rackSubtleTextColor = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextSecondary else LightGray.copy(alpha = 0.65f)
    val rackChipBg = if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else DarkGray.copy(alpha = 0.9f)
    val rackChipBorder = if (isWhiteStudio) com.example.ui.theme.WhiteStudioBorder else MediumGray.copy(alpha = 0.45f)
    val rackChipText = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else White
    val rackChipShape = RoundedCornerShape(if (isPixel) 0.dp else 10.dp)

    Column(modifier = modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        // Master Signal Chain Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.AltRoute,
                    contentDescription = null,
                    tint = AppState.invertedAccentColor,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "SIGNAL CHAIN",
                    color = rackTitleColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (modules.isEmpty()) "• Clean canvas" else "• ${modules.size} active",
                    color = rackSubtleTextColor,
                    fontSize = 8.5.sp
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = if (isWhiteStudio) Color(0xFFECFDF5) else Color(0xFF064E3B).copy(alpha = 0.9f),
                    shape = rackChipShape,
                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.8f)),
                    modifier = Modifier.clickable {
                        AppState.applyChainDspPro()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Bolt,
                            contentDescription = "Chain DSP Pro",
                            tint = if (isWhiteStudio) Color(0xFF047857) else Color(0xFF34D399),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "DSP PRO",
                            color = if (isWhiteStudio) Color(0xFF047857) else Color(0xFF34D399),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    color = rackChipBg,
                    shape = rackChipShape,
                    border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.6f)),
                    modifier = Modifier.clickable { onOpenAddPlugin(null) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Add Plugin",
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "+ PLUGIN",
                            color = AppState.invertedAccentColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    color = rackChipBg,
                    shape = rackChipShape,
                    border = BorderStroke(1.dp, rackChipBorder),
                    modifier = Modifier.clickable { onOpenChainManager() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.SwapHoriz,
                            contentDescription = "Reorder Chain",
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "MANAGE",
                            color = rackChipText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    color = if (rackViewGrid) AppState.invertedAccentColor.copy(alpha = if (isWhiteStudio) 0.14f else 0.25f) else rackChipBg,
                    shape = rackChipShape,
                    border = BorderStroke(1.dp, if (rackViewGrid) AppState.invertedAccentColor else rackChipBorder),
                    modifier = Modifier.clickable {
                        rackViewGrid = !rackViewGrid
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (rackViewGrid) Icons.Default.ViewList else Icons.Default.GridView,
                            contentDescription = "Toggle Grid / Minimized View",
                            tint = if (rackViewGrid) AppState.invertedAccentColor else rackSubtleTextColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (rackViewGrid) "ROW" else "GRID",
                            color = if (rackViewGrid) AppState.invertedAccentColor else rackChipText,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // LazyRow of Cards or Minimized Grid or Empty State
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (modules.isEmpty()) {
                EmptySignalChainPlaceholder(
                    onAddPlugin = { onOpenAddPlugin(null) },
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)
                )
            } else if (rackViewGrid) {
                // Minimized Modules Grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 115.dp),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(modules, key = { _, mod -> mod.instanceId }) { index, module ->
                        val isSelected = index == selectedModuleIndex
                        val sameType = modules.filter { it.id == module.id }
                        val instanceNumber = if (sameType.size > 1) {
                            sameType.indexOfFirst { it.instanceId == module.instanceId } + 1
                        } else null
                        val displayName = if (instanceNumber != null && instanceNumber > 0) {
                            "${module.name.replace("\n", " ")} #$instanceNumber"
                        } else {
                            module.name.replace("\n", " ")
                        }

                        Surface(
                            color = when {
                                isWhiteStudio && isSelected -> Color(0xFFE0F2FE)
                                isWhiteStudio -> com.example.ui.theme.WhiteStudioCard
                                isSelected -> Color(0xFF141926)
                                else -> DarkGray.copy(alpha = 0.85f)
                            },
                            shape = RoundedCornerShape(if (isPixel) 0.dp else 10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) AppState.invertedAccentColor else rackChipBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clickable { onModuleSelected(index) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "#${index + 1}",
                                        color = if (isSelected) AppState.invertedAccentColor else rackSubtleTextColor,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = module.icon,
                                        contentDescription = null,
                                        tint = if (module.bypassed) Color.Gray else if (isSelected) AppState.invertedAccentColor else rackSubtleTextColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = displayName,
                                        color = if (module.bypassed) Color.Gray else rackChipText,
                                        fontSize = 8.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }

                                // Bypass Power Dot
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(if (!module.bypassed) EmeraldGreen else Color.DarkGray)
                                        .border(0.5.dp, Color.Black, androidx.compose.foundation.shape.CircleShape)
                                        .clickable {
                                            module.bypassed = !module.bypassed
                                            if (module.slotId > 0) {
                                                try {
                                                    DspNative.setModuleInstanceBypass(module.id, module.slotId, module.bypassed)
                                                } catch (_: Throwable) {}
                                            } else {
                                                when (module.id) {
                                                    0 -> { AppState.eqBypass = module.bypassed; DspNative.setEqBypass(module.bypassed) }
                                                    1 -> { AppState.compBypass = module.bypassed; DspNative.setCompBypass(module.bypassed) }
                                                    2 -> { AppState.clipperBypass = module.bypassed; DspNative.setClipperBypass(module.bypassed) }
                                                    4 -> { AppState.inflatorBypass = module.bypassed; DspNative.setInflatorBypass(module.bypassed) }
                                                    5 -> { AppState.tsBypass = module.bypassed; DspNative.setTsBypass(module.bypassed) }
                                                    6 -> { AppState.imBypass = module.bypassed; DspNative.setImagerBypass(module.bypassed) }
                                                    7 -> { AppState.fftxBypass = module.bypassed; DspNative.setFftXBypass(module.bypassed) }
                                                    8 -> { AppState.mbDynBypass = module.bypassed; DspNative.setMBDynamicsBypass(module.bypassed) }
                                                    9 -> { AppState.jsfxBypass = module.bypassed; DspNative.setJsfxBypass(module.bypassed) }
                                                    10 -> DspNative.setTSEBypass(module.bypassed)
                                                    11 -> DspNative.setMultibandBypass(module.bypassed)
                                                    12 -> { AppState.irConvolverBypass = module.bypassed; DspNative.setIrBypass(module.bypassed) }
                                                    13 -> DspNative.setPrismaticBypass(module.bypassed)
                                                    15 -> { AppState.neuralTransientBypass = module.bypassed; DspNative.setNeuralTransientBypass(module.bypassed) }
                                                    16 -> { AppState.spiffTextureBypass = module.bypassed; DspNative.setSpiffTextureBypass(module.bypassed) }
                                                    17 -> { AppState.vulfCompBypass = module.bypassed; DspNative.setVulfCompressorBypass(module.bypassed) }
                                                    18 -> { AppState.alignBypass = module.bypassed; DspNative.setAlignBypass(module.bypassed) }
                                                    19 -> { AppState.ottBypass = module.bypassed; DspNative.setOttBypass(module.bypassed) }
                                                    20 -> { AppState.tryCompressBypass = module.bypassed; DspNative.setTryCompressBypass(module.bypassed) }
                                                    21 -> { AppState.smartCompBypass = module.bypassed; DspNative.setSmartCompBypass(module.bypassed) }
                                                    22 -> { AppState.blomDynamicsBypass = module.bypassed; DspNative.setBlomDynamicsBypass(module.bypassed) }
                                                    24 -> { AppState.adpEqBypass = module.bypassed; DspNative.setAdaptiveEqBypass(module.bypassed) }
                                                    25 -> { AppState.puncherBypass = module.bypassed; DspNative.setPuncherOneBypass(module.bypassed) }
                                                    26 -> { AppState.intensifyBypass = module.bypassed; DspNative.setIntensifyBypass(module.bypassed) }
                                                    27 -> { AppState.perfectEndsBypass = module.bypassed; DspNative.setPerfectEndsBypass(module.bypassed) }
                                                    28 -> { AppState.bloomMaxProBypass = module.bypassed; DspNative.setBloomMaxProBypass(module.bypassed) }
                                                    else -> DspNative.setModuleInstanceBypass(module.id, module.slotId, module.bypassed)
                                                }
                                            }
                                        }
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            color = if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else DarkGray.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(if (isPixel) 0.dp else 10.dp),
                            border = BorderStroke(1.dp, rackChipBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clickable { onOpenAddPlugin(null) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("+ INSERT", color = AppState.invertedAccentColor, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                androidx.compose.foundation.lazy.LazyRow(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(modules.size, key = { modules[it].instanceId }) { index ->
                    val module = modules[index]
                    val isSelected by remember(index, selectedModuleIndex) { derivedStateOf { index == selectedModuleIndex } }
                    val isDragging by remember(index, draggingIndex) { derivedStateOf { draggingIndex == index } }
                    val isExternalPlugin by remember(module.id, module.isScript) { derivedStateOf { module.isScript || module.id == 9 } }

                    val animatedScale by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (isDragging) 1.06f else if (isSelected) 1.02f else 1f,
                        label = "cardScale"
                    )
                    val alpha by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (module.bypassed) 0.55f else 1f,
                        label = "cardAlpha"
                    )

                    val borderColor by remember(isDragging, isSelected, isExternalPlugin, isWhiteStudio) {
                        derivedStateOf {
                            if (isDragging) AppState.invertedAccentColor
                            else if (isSelected) AppState.invertedAccentColor.copy(alpha = 0.95f)
                            else if (isExternalPlugin) AppState.invertedAccentColor.copy(alpha = 0.55f)
                            else if (isWhiteStudio) com.example.ui.theme.WhiteStudioBorder
                            else MediumGray.copy(alpha = 0.55f)
                        }
                    }

                    val bgColor by remember(isDragging, isSelected, isExternalPlugin, isWhiteStudio) {
                        derivedStateOf {
                            if (isWhiteStudio) {
                                when {
                                    isDragging -> Color(0xFFBAE6FD)
                                    isSelected -> Color(0xFFE0F2FE)
                                    isExternalPlugin -> Color(0xFFF1F5F9)
                                    else -> com.example.ui.theme.WhiteStudioCard
                                }
                            } else if (isExternalPlugin) {
                                if (isDragging) Color(0xFF030407)
                                else if (isSelected) Color(0xFF07090F)
                                else Color(0xFF05070B)
                            } else {
                                if (isDragging) DarkGray.copy(alpha = 0.95f)
                                else if (isSelected) DarkGray
                                else MediumGray.copy(alpha = 0.85f)
                            }
                        }
                    }

                    val badgeText by remember(index, modules.size, isExternalPlugin) {
                        derivedStateOf {
                            if (isExternalPlugin) "EXT #${index + 1}"
                            else when (index) {
                                0 -> "1 IN"
                                modules.size - 1 -> "${index + 1} OUT"
                                else -> "#${index + 1}"
                            }
                        }
                    }
                    val cardCornerShape = RoundedCornerShape(if (isPixel) 0.dp else 12.dp)

                    Box(
                        modifier = Modifier
                            .zIndex(if (isDragging) 10f else if (isSelected) 2f else 1f)
                            .graphicsLayer {
                                scaleX = animatedScale
                                scaleY = animatedScale
                                if (isDragging) {
                                    translationX = dragOffsetX
                                    shadowElevation = 10f
                                }
                            }
                            .width(76.dp)
                            .fillMaxHeight()
                            .clip(cardCornerShape)
                            .background(bgColor)
                            .border(
                                width = if (isDragging) 1.5.dp else if (isSelected) 1.2.dp else 0.8.dp,
                                color = borderColor,
                                shape = cardCornerShape
                            )
                            .pointerInput(module.id, index) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingIndex = index
                                        dragOffsetX = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetX += dragAmount.x
                                        val curIdx = draggingIndex ?: return@detectDragGesturesAfterLongPress
                                        if (dragOffsetX > itemWidthPx * 0.6f && curIdx < modules.size - 1) {
                                             onMoveModule(curIdx, curIdx + 1)
                                             draggingIndex = curIdx + 1
                                             dragOffsetX -= itemWidthPx
                                             haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (dragOffsetX < -itemWidthPx * 0.6f && curIdx > 0) {
                                             onMoveModule(curIdx, curIdx - 1)
                                             draggingIndex = curIdx - 1
                                             dragOffsetX += itemWidthPx
                                             haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                    onDragEnd = {
                                        draggingIndex = null
                                        dragOffsetX = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = null
                                        dragOffsetX = 0f
                                    }
                                )
                            }
                            .clickable { onModuleSelected(index) }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .alpha(alpha)
                    ) {
                        // Special Grid overlay for External JSFX Plugin
                        if (isExternalPlugin) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val stepPx = 5.dp.toPx()
                                val gridColor = if (isSelected || isDragging) {
                                    AppState.invertedAccentColor.copy(alpha = 0.2f)
                                } else if (isWhiteStudio) {
                                    Color(0xFF0F172A).copy(alpha = 0.05f)
                                } else {
                                    Color.White.copy(alpha = 0.07f)
                                }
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
                        }

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Top Row: Chain Badge & Power Dot
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = when {
                                        isSelected || isDragging -> AppState.invertedAccentColor.copy(alpha = 0.2f)
                                        isWhiteStudio -> Color(0xFFF1F5F9)
                                        isExternalPlugin -> Color(0xFF101620)
                                        else -> Color.Black.copy(alpha = 0.45f)
                                    },
                                    shape = RoundedCornerShape(if (isPixel) 0.dp else 5.dp),
                                    border = BorderStroke(
                                        0.5.dp,
                                        if (isExternalPlugin) AppState.invertedAccentColor.copy(alpha = 0.65f)
                                        else if (isSelected || isDragging) AppState.invertedAccentColor
                                        else if (isWhiteStudio) com.example.ui.theme.WhiteStudioBorder
                                        else LightGray.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Text(
                                        text = badgeText,
                                        color = if (isExternalPlugin || isSelected || isDragging) AppState.invertedAccentColor else rackSubtleTextColor,
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(if (!module.bypassed) AppState.invertedAccentColor else Color.Gray)
                                        .border(
                                            0.5.dp,
                                            if (!module.bypassed && !isWhiteStudio) White.copy(alpha = 0.7f) else Color.Transparent,
                                            androidx.compose.foundation.shape.CircleShape
                                        )
                                )
                            }

                            // Center Icon (Large & Clear)
                            Icon(
                                imageVector = module.icon,
                                contentDescription = null,
                                tint = if (module.bypassed) Color.Gray else if (isSelected || isDragging) AppState.invertedAccentColor else AppState.invertedAccentColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp)
                            )

                            val sameType = modules.filter { it.id == module.id }
                            val instanceNumber = if (sameType.size > 1) {
                                sameType.indexOfFirst { it.instanceId == module.instanceId } + 1
                            } else null
                            val cardLabel = if (instanceNumber != null && instanceNumber > 0) {
                                "${module.name.replace("\n", " ")} #$instanceNumber"
                            } else {
                                module.name.replace("\n", " ")
                            }

                            // Module Name (Bold & Legible)
                            Text(
                                text = cardLabel,
                                color = if (isSelected || isDragging) rackChipText else rackSubtleTextColor,
                                fontSize = 8.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                fontWeight = if (isSelected || isDragging) FontWeight.Bold else FontWeight.Medium,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )

                            // Bottom Mini-Meter Bar
                            ModuleLiveMeter(
                                isPlaying = isPlaying,
                                isBypassed = module.bypassed,
                                peakProvider = { sharedLivePeak.floatValue },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                        }
                    }
                    }

                    item(key = "add_plugin_slot") {
                        AddPluginSlotCard(
                            onClick = { onOpenAddPlugin(null) },
                            modifier = Modifier.fillMaxHeight().padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ModuleLiveMeter(
    isPlaying: Boolean,
    isBypassed: Boolean,
    modifier: Modifier = Modifier,
    peakProvider: (() -> Float)? = null
) {
    if (isBypassed) {
        Box(
            modifier = modifier
                .background(Color.Black.copy(alpha = 0.8f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.DarkGray.copy(alpha = 0.3f))
            )
        }
        return
    }

    var localLivePeak by remember { mutableFloatStateOf(0.05f) }
    if (peakProvider == null) {
        LaunchedEffect(isPlaying) {
            if (isPlaying) {
                val levels = FloatArray(4)
                while (isPlaying) {
                    DspNative.getVisualizerData(null, null, levels)
                    val peak = maxOf(levels[0], levels[1])
                    localLivePeak = (peak * 1.3f).coerceIn(0.05f, 1f)
                    kotlinx.coroutines.delay(65)
                }
            } else {
                localLivePeak = 0.05f
            }
        }
    }

    val meterBrush = remember(AppState.themeColor, AppState.invertedAccentColor) {
        Brush.horizontalGradient(
            colors = listOf(
                AppState.themeColor.copy(alpha = 0.8f),
                AppState.invertedAccentColor,
                Color(0xFFFFD600)
            )
        )
    }

    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.8f))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val peakValue = if (isPlaying) (peakProvider?.invoke() ?: localLivePeak) else 0.05f
            val fillWidth = size.width * peakValue
            drawRect(
                brush = meterBrush,
                size = androidx.compose.ui.geometry.Size(fillWidth, size.height)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChainRoutingDialog(
    modules: List<DspModuleState>,
    onMoveModule: (Int, Int) -> Unit,
    onRemoveModule: (Int) -> Unit,
    onOpenAddPlugin: (Int?) -> Unit,
    onCloneModule: ((Int) -> Unit)? = null,
    onSwapModules: ((Int, Int) -> Unit)? = null,
    onSetFullOrder: (List<Int>) -> Unit,
    onClearChain: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var swapSourceIndex by remember { mutableStateOf<Int?>(null) }
    var swapTargetIndex by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.96f)
            .fillMaxHeight(0.92f)
            .padding(6.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.AltRoute,
                        contentDescription = null,
                        tint = AppState.invertedAccentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Signal Chain Manager",
                        color = White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = LightGray)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Quick Action Bar (+ INSERT PLUGIN / CHAIN DSP PRO / CLEAR ALL)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onOpenAddPlugin(null) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("INSERT", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            AppState.applyChainDspPro()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CHAIN DSP PRO", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    if (modules.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                onClearChain()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.7f))
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CLEAR", color = Color(0xFFFF5252), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Signal Flow Visual Ribbon
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "AUDIO SIGNAL FLOW",
                            color = AppState.invertedAccentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("IN ➔", color = EmeraldGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(4.dp))
                            if (modules.isEmpty()) {
                                Text(
                                    text = "(Clean Canvas - No Active Plugins) ➔ OUT",
                                    color = LightGray.copy(alpha = 0.8f),
                                    fontSize = 10.sp,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                )
                            } else {
                                Text(
                                    text = modules.map { mod ->
                                        val sameType = modules.filter { it.id == mod.id }
                                        val shortName = mod.name.replace("\n", " ").split(" ")[0]
                                        if (sameType.size > 1) {
                                            val num = sameType.indexOfFirst { it.instanceId == mod.instanceId } + 1
                                            "$shortName#$num"
                                        } else {
                                            shortName
                                        }
                                    }.joinToString(" ➔ ") + " ➔ OUT",
                                    color = White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Direct 1-Tap Module Placement & Reordering List
                Text("ACTIVE PLUGINS & ORDER (${modules.size})", color = LightGray, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))

                if (modules.isEmpty()) {
                    Surface(
                        color = MediumGray.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("No plugins active in signal chain", color = White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("Insert dynamic DSP modules to begin processing audio", color = LightGray, fontSize = 10.sp)
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { onOpenAddPlugin(null) },
                                colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add First Plugin", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        modules.forEachIndexed { index, module ->
                            Surface(
                                color = MediumGray.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, DarkGray),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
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
                                                color = AppState.invertedAccentColor.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(4.dp),
                                                border = BorderStroke(0.5.dp, AppState.invertedAccentColor)
                                            ) {
                                                Text(
                                                    text = when (index) {
                                                        0 -> "1 IN"
                                                        modules.size - 1 -> "${index + 1} OUT"
                                                        else -> "#${index + 1}"
                                                    },
                                                    color = AppState.invertedAccentColor,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Icon(
                                                imageVector = module.icon,
                                                contentDescription = null,
                                                tint = if (module.bypassed) Color.Gray else AppState.invertedAccentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            val sameType = modules.filter { it.id == module.id }
                                            val instanceNumber = if (sameType.size > 1) {
                                                sameType.indexOfFirst { it.instanceId == module.instanceId } + 1
                                            } else null
                                            val cardTitle = if (instanceNumber != null && instanceNumber > 0) {
                                                "${module.name.replace("\n", " ")} (#$instanceNumber)"
                                            } else {
                                                module.name.replace("\n", " ")
                                            }
                                            Text(
                                                text = cardTitle,
                                                color = White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        // Quick Navigation & Remove Buttons
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            // Send directly to FIRST position (Start of chain)
                                            Surface(
                                                color = if (index > 0) AppState.invertedAccentColor.copy(alpha = 0.2f) else DarkGray,
                                                shape = RoundedCornerShape(4.dp),
                                                border = BorderStroke(0.5.dp, if (index > 0) AppState.invertedAccentColor else Color.Transparent),
                                                modifier = Modifier.clickable(enabled = index > 0) {
                                                    onMoveModule(index, 0)
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                            ) {
                                                Text(
                                                    "⏮ START",
                                                    color = if (index > 0) AppState.invertedAccentColor else Color.Gray,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                                                )
                                            }

                                            IconButton(
                                                onClick = {
                                                    if (index > 0) {
                                                        onMoveModule(index, index - 1)
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                },
                                                enabled = index > 0,
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.KeyboardArrowUp,
                                                    contentDescription = "Move Earlier",
                                                    tint = if (index > 0) White else Color.DarkGray
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (index < modules.size - 1) {
                                                        onMoveModule(index, index + 1)
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                },
                                                enabled = index < modules.size - 1,
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.KeyboardArrowDown,
                                                    contentDescription = "Move Later",
                                                    tint = if (index < modules.size - 1) White else Color.DarkGray
                                                )
                                            }

                                            // Send directly to LAST position (End of chain)
                                            Surface(
                                                color = if (index < modules.size - 1) AppState.invertedAccentColor.copy(alpha = 0.2f) else DarkGray,
                                                shape = RoundedCornerShape(4.dp),
                                                border = BorderStroke(0.5.dp, if (index < modules.size - 1) AppState.invertedAccentColor else Color.Transparent),
                                                modifier = Modifier.clickable(enabled = index < modules.size - 1) {
                                                    onMoveModule(index, modules.size - 1)
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                            ) {
                                                Text(
                                                    "END ⏭",
                                                    color = if (index < modules.size - 1) AppState.invertedAccentColor else Color.Gray,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                                                )
                                            }

                                            Spacer(Modifier.width(4.dp))

                                            // Clone / Duplicate Plugin in chain
                                            if (onCloneModule != null) {
                                                IconButton(
                                                    onClick = {
                                                        onCloneModule(index)
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    modifier = Modifier.size(26.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.ContentCopy,
                                                        contentDescription = "Clone Plugin",
                                                        tint = AppState.invertedAccentColor,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Spacer(Modifier.width(2.dp))
                                            }

                                            // Delete / Remove Plugin from chain
                                            IconButton(
                                                onClick = {
                                                    onRemoveModule(index)
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = "Remove Plugin",
                                                    tint = Color(0xFFFF5252)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(4.dp))

                                    // Quick Slot Assignment Chips (Tap any position 1..N to jump directly there)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("Slot:", color = LightGray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        modules.indices.forEach { targetSlot ->
                                            val isCurrentSlot = targetSlot == index
                                            Surface(
                                                color = if (isCurrentSlot) AppState.invertedAccentColor else DarkGray,
                                                shape = RoundedCornerShape(3.dp),
                                                border = BorderStroke(0.5.dp, if (isCurrentSlot) AppState.invertedAccentColor else MediumGray.copy(alpha = 0.5f)),
                                                modifier = Modifier.clickable {
                                                    if (targetSlot != index) {
                                                        onMoveModule(index, targetSlot)
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            ) {
                                                Text(
                                                    text = "${targetSlot + 1}",
                                                    color = if (isCurrentSlot) Color.Black else White,
                                                    fontSize = 9.sp,
                                                    fontWeight = if (isCurrentSlot) FontWeight.Bold else FontWeight.Normal,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (modules.size >= 2) {
                    Spacer(Modifier.height(14.dp))

                    // Direct 1-Tap Module Swap Matrix (e.g. Swap EQ & MB Exciter)
                    Surface(
                        color = DarkGray.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = AppState.invertedAccentColor, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Quick Module Swap (e.g. EQ ⇄ MB Exciter)", color = White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Tap 2 modules to swap their positions in the DSP master chain:", color = LightGray, fontSize = 10.5.sp)
                            Spacer(Modifier.height(6.dp))

                            // Module Selection Chips
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                modules.forEachIndexed { idx, mod ->
                                    val isFirst = swapSourceIndex == idx
                                    val isSecond = swapTargetIndex == idx
                                    val isSelected = isFirst || isSecond

                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            when {
                                                swapSourceIndex == null -> swapSourceIndex = idx
                                                swapSourceIndex == idx -> swapSourceIndex = null
                                                swapTargetIndex == null -> swapTargetIndex = idx
                                                swapTargetIndex == idx -> swapTargetIndex = null
                                                else -> {
                                                    swapSourceIndex = idx
                                                    swapTargetIndex = null
                                                }
                                            }
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        },
                                        label = {
                                            Text(
                                                text = "#${idx + 1} " + mod.name.replace("\n", " "),
                                                fontSize = 10.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AppState.invertedAccentColor,
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                }
                            }

                            if (swapSourceIndex != null && swapTargetIndex != null) {
                                Spacer(Modifier.height(8.dp))
                                val srcIdx = swapSourceIndex!!
                                val tgtIdx = swapTargetIndex!!
                                val srcMod = modules[srcIdx]
                                val tgtMod = modules[tgtIdx]

                                Button(
                                    onClick = {
                                        if (onSwapModules != null) {
                                            onSwapModules(srcIdx, tgtIdx)
                                        } else {
                                            val newOrder = modules.map { it.id }.toMutableList()
                                            val temp = newOrder[srcIdx]
                                            newOrder[srcIdx] = newOrder[tgtIdx]
                                            newOrder[tgtIdx] = temp
                                            onSetFullOrder(newOrder)
                                        }
                                        swapSourceIndex = null
                                        swapTargetIndex = null
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "SWAP #${srcIdx + 1} (${srcMod.name.replace("\n", " ")}) ⇄ #${tgtIdx + 1} (${tgtMod.name.replace("\n", " ")})",
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Chain Topology Quick Presets
                Text("CHAIN TOPOLOGY PRESETS", color = LightGray, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))

                val presets = listOf(
                    "Pro Studio Master (EQ ➔ Neural Transient ➔ Vulf Comp ➔ Montarbo ➔ Clipper ➔ Imager)" to listOf(0, 15, 17, 11, 2, 6),
                    "Lo-Fi Vintage Vinyl (Vulf Comp ➔ Spiff ➔ Montarbo ➔ Inflator ➔ Imager ➔ Free Clipper)" to listOf(17, 16, 11, 4, 6, 2),
                    "Surgical Spectral Dynamics (Spiff ➔ Neural Transient ➔ V3 Spectral ➔ EQ ➔ Pro-MB ➔ Clipper)" to listOf(16, 15, 13, 0, 8, 2),
                    "Standard Mastering (EQ ➔ Comp ➔ MB Dyn ➔ Clipper ➔ Inflator ➔ Exciter ➔ Imager ➔ FFT X ➔ JSFX)" to listOf(0, 1, 8, 2, 4, 5, 6, 7, 9),
                    "JSFX Tube & Punch First (JSFX ➔ Exciter ➔ EQ ➔ Comp ➔ MB Dyn ➔ Inflator ➔ Imager ➔ Clipper ➔ FFT X)" to listOf(9, 5, 0, 1, 8, 4, 6, 2, 7),
                    "Warm Saturation Tone (Inflator ➔ Exciter ➔ JSFX ➔ EQ ➔ Comp ➔ MB Dyn ➔ Clipper ➔ Imager ➔ FFT X)" to listOf(4, 5, 9, 0, 1, 8, 2, 6, 7)
                )

                presets.forEach { (label, order) ->
                    OutlinedButton(
                        onClick = {
                            onSetFullOrder(order)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = label,
                            color = White,
                            fontSize = 10.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
            ) {
                Text("Done", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = if (AppState.bgUri != null) Color.Black.copy(alpha=0.88f) else DarkGray
    )
}
@Composable
fun ExpandedControls(
    moduleId: Int, 
    moduleName: String, 
    isBypassed: Boolean,
    onBypassToggle: (Boolean) -> Unit,
    module: DspModuleState? = null,
    occurrenceIndex: Int = 0,
    onClone: (() -> Unit)? = null,
    hideHeader: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showTsLookaheadSettings by remember { mutableStateOf(false) }
    var showMbDynamicsSettings by remember { mutableStateOf(false) }
    var showJsfxEditor by remember { mutableStateOf(false) }
    var showModulePresetDialog by remember { mutableStateOf(false) }
    var showSidechainInspector by remember { mutableStateOf(false) }
    val isClone = (module?.slotId ?: 0) > 0
    val activePresetName = if (isClone) {
        module?.stringParams?.get("activePreset")
    } else {
        ModulePresetRepository.activeModulePresets[moduleId]
    }

    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                  visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
    val headerPrimaryText = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else White
    val headerMutedText = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextSecondary else LightGray
    val headerChipBg = if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else DarkGray
    val headerChipBorder = if (isWhiteStudio) com.example.ui.theme.WhiteStudioBorder else LightGray.copy(alpha = 0.35f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        if (!hideHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = AppState.invertedAccentColor)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = moduleName.replace("\n", " "),
                    color = headerPrimaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Quick Clone Button
                if (onClone != null) {
                    Surface(
                        onClick = onClone,
                        shape = RoundedCornerShape(if (isPixel) 0.dp else 20.dp),
                        color = headerChipBg,
                        border = BorderStroke(1.dp, headerChipBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Clonar Plugin",
                                tint = AppState.invertedAccentColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "CLONAR",
                                color = headerPrimaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Preset Quick Button / Pill next to module name
                Surface(
                    onClick = { showModulePresetDialog = true },
                    shape = RoundedCornerShape(if (isPixel) 0.dp else 20.dp),
                    color = if (activePresetName != null) AppState.invertedAccentColor.copy(alpha = if (isWhiteStudio) 0.14f else 0.2f) else headerChipBg,
                    border = BorderStroke(
                        1.dp, 
                        if (activePresetName != null) AppState.invertedAccentColor else headerChipBorder
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Presets",
                            tint = if (activePresetName != null) AppState.invertedAccentColor else headerMutedText,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = activePresetName ?: "Preset",
                            color = if (activePresetName != null) headerPrimaryText else headerMutedText,
                            fontSize = 11.sp,
                            fontWeight = if (activePresetName != null) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 120.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = if (activePresetName != null) AppState.invertedAccentColor else headerMutedText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Smart Sidechain Matrix Quick Pill
                com.example.ui.components.SmartSidechainButton(
                    moduleId = moduleId,
                    isExpanded = showSidechainInspector,
                    onToggleExpand = { showSidechainInspector = !showSidechainInspector }
                )

                // Gear settings button for MB Exciter Lookahead & Envelope Engine
                if (moduleId == 5) {
                    IconButton(
                        onClick = { showTsLookaheadSettings = true },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(headerChipBg)
                            .border(1.dp, AppState.invertedAccentColor.copy(alpha = 0.5f), androidx.compose.foundation.shape.CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Lookahead Settings",
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Gear settings button for MB Dynamics (Lookahead & Stereo Link & Phase Mode)
                if (moduleId == 8) {
                    IconButton(
                        onClick = { showMbDynamicsSettings = true },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(headerChipBg)
                            .border(1.dp, AppState.invertedAccentColor.copy(alpha = 0.5f), androidx.compose.foundation.shape.CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "MB Dynamics Settings",
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                    IconButton(
                        onClick = { onBypassToggle(!isBypassed) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (!isBypassed) AppState.invertedAccentColor.copy(alpha = 0.15f) else headerChipBg)
                            .border(1.dp, if (!isBypassed) AppState.invertedAccentColor.copy(alpha = 0.5f) else headerChipBorder, androidx.compose.foundation.shape.CircleShape)
                    ) {
                        Icon(
                            Icons.Default.PowerSettingsNew,
                            contentDescription = "Power",
                            tint = if (!isBypassed) AppState.invertedAccentColor else headerMutedText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Smart Sidechain Matrix Inspector
        androidx.compose.animation.AnimatedVisibility(
            visible = showSidechainInspector,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically()
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                com.example.ui.components.SmartSidechainInspector(
                    moduleId = moduleId,
                    moduleName = moduleName,
                    trackNames = AppState.availableTrackNames,
                    onDismiss = { showSidechainInspector = false }
                )
            }
        }
        
        if (showModulePresetDialog) {
            ModulePresetSelectorDialog(
                moduleId = moduleId,
                moduleName = moduleName,
                module = module,
                onDismiss = { showModulePresetDialog = false }
            )
        }

        var showProCompGraphDialog by remember { mutableStateOf(false) }
        if (showProCompGraphDialog) {
            ProCompressorGraphDialog(module = module, onDismiss = { showProCompGraphDialog = false })
        }

        if (showTsLookaheadSettings) {
            TsLookaheadDialog(module = module, onDismiss = { showTsLookaheadSettings = false })
        }

        if (showMbDynamicsSettings) {
            MbDynamicsSettingsDialog(module = module, onDismiss = { showMbDynamicsSettings = false })
        }

        if (showJsfxEditor) {
            JsfxCodeEditorDialog(module = module, onDismiss = { showJsfxEditor = false })
        }

        Spacer(modifier = Modifier.height(6.dp))

        val pluginShape = RoundedCornerShape(if (isPixel) 0.dp else 18.dp)
        val pluginFrameBorder = when {
            isWhiteStudio -> com.example.ui.theme.WhiteStudioBorder
            visualTheme == com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> Color(0xFF475569).copy(alpha = 0.7f)
            else -> MediumGray.copy(alpha = 0.55f)
        }
        val pluginFrameBg = when {
            isWhiteStudio -> Color(0xFF141923) // Dark precision DSP surface framed cleanly inside light shell
            visualTheme == com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC -> Color(0xFF10151E)
            else -> Color(0xFF0A0D12)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(pluginShape)
                .background(pluginFrameBg)
                .border(1.dp, pluginFrameBorder, pluginShape)
                .padding(4.dp)
        ) {
            when (moduleId) {
                0 -> EqControls(module = module)
                1 -> CompControls(module = module, onOpenGraphDialog = { showProCompGraphDialog = true })
                2 -> ClipperControls(module = module)
                4 -> SmartInflatorControls(module = module)
                5 -> TransientShaperControls(module = module, onOpenSettings = { showTsLookaheadSettings = true })
                6 -> ImagerControls(module = module)
                7 -> FftXControls(module = module)
                8 -> MBDynamicsControls(module = module, onOpenSettings = { showMbDynamicsSettings = true })
                9 -> JsfxModuleControls(module = module, onOpenEditor = { showJsfxEditor = true })
                10 -> com.example.ui.components.TransientStereoEnhancerControls(module = module, occurrenceIndex = occurrenceIndex)
                11 -> com.example.ui.components.MultibandProcessorControls(module = module, modifier = Modifier.fillMaxSize())
                12 -> com.example.ui.components.IrConvolverControls(module = module, modifier = Modifier.fillMaxSize())
                13 -> com.example.ui.components.PrismaticDynControls(module = module, modifier = Modifier.fillMaxSize())
                15 -> com.example.ui.components.NeuralTransientTextureControls(module = module, modifier = Modifier.fillMaxSize())
                16 -> com.example.ui.components.SpiffTextureControls(module = module, modifier = Modifier.fillMaxSize())
                17 -> com.example.ui.components.VulfCompressorControls(module = module, modifier = Modifier.fillMaxSize())
                18 -> com.example.ui.components.AlignControls(module = module, modifier = Modifier.fillMaxSize())
                19 -> com.example.plugins.ott.OttMultibandPluginUI(module = module, modifier = Modifier.fillMaxSize())
                20 -> com.example.ui.components.TryCompressControls(module = module, occurrenceIndex = occurrenceIndex, modifier = Modifier.fillMaxSize())
                21 -> com.example.ui.components.SmartCompControls(module = module, occurrenceIndex = occurrenceIndex, modifier = Modifier.fillMaxSize())
                22 -> com.example.ui.components.BlomDynamicsControls(module = module, occurrenceIndex = occurrenceIndex, modifier = Modifier.fillMaxSize())
                23 -> com.example.ui.components.UltimateCompControls(module = module, modifier = Modifier.fillMaxSize())
                24 -> com.example.ui.components.AdpAdaptiveEqControls(module = module, occurrenceIndex = occurrenceIndex, modifier = Modifier.fillMaxSize())
                25 -> com.example.ui.components.PuncherOneControls(module = module, occurrenceIndex = occurrenceIndex, modifier = Modifier.fillMaxSize())
                26 -> com.example.ui.components.IntensifyControls(module = module, occurrenceIndex = occurrenceIndex, modifier = Modifier.fillMaxSize())
                27 -> com.example.ui.components.PerfectEndsControls(module = module, occurrenceIndex = occurrenceIndex, modifier = Modifier.fillMaxSize())
                28 -> com.example.ui.components.BloomMaxProControls(module = module, occurrenceIndex = occurrenceIndex, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
fun TsLookaheadDialog(module: DspModuleState? = null, onDismiss: () -> Unit) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val lookaheadMs = if (isClone) (module!!.params["lookaheadMs"] ?: 0.0f) else AppState.tsLookaheadMs
    val attackMs = if (isClone) (module!!.params["attackMs"] ?: 1.5f) else AppState.tsAttackMs
    val releaseMs = if (isClone) (module!!.params["releaseMs"] ?: 50.0f) else AppState.tsReleaseMs
    val sensitivity = if (isClone) (module!!.params["sensitivity"] ?: 1.0f) else AppState.tsSensitivity
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = null,
                    tint = AppState.invertedAccentColor,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        "MB Exciter Lookahead Engine",
                        color = White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Predictive Buffer & Envelope Dynamics",
                        color = LightGray,
                        fontSize = 11.sp
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Predictive Lookahead Time
                Card(
                    colors = CardDefaults.cardColors(containerColor = MediumGray),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Lookahead Buffer",
                                color = White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            val samples = (lookaheadMs * 48.0f).toInt()
                            Text(
                                String.format(java.util.Locale.US, "%.1f ms (%d smp)", lookaheadMs, samples),
                                color = AppState.themeColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        Slider(
                            value = lookaheadMs,
                            onValueChange = { 
                                if (isClone) module!!.params["lookaheadMs"] = it else AppState.tsLookaheadMs = it
                                DspNative.withInstance(5, slotId) { DspNative.setTsLookahead(it) }
                            },
                            valueRange = 0.0f..15.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = AppState.themeColor,
                                activeTrackColor = AppState.themeColor,
                                inactiveTrackColor = DarkGray
                            )
                        )
                        
                        // Preset chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val chips = listOf(
                                "Off" to 0.0f,
                                "0.5ms" to 0.5f,
                                "2.5ms" to 2.5f,
                                "5.0ms" to 5.0f,
                                "10.0ms" to 10.0f
                            )
                            chips.forEach { (label, value) ->
                                val isSelected = Math.abs(lookaheadMs - value) < 0.1f
                                Surface(
                                    onClick = {
                                        if (isClone) module!!.params["lookaheadMs"] = value else AppState.tsLookaheadMs = value
                                        DspNative.withInstance(5, slotId) { DspNative.setTsLookahead(value) }
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isSelected) AppState.invertedAccentColor else DarkGray,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color.Black else White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Envelope Detection & Attack/Release
                Card(
                    colors = CardDefaults.cardColors(containerColor = MediumGray),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Transient Detection Dynamics",
                            color = White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        // Attack Time
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Attack Time", color = LightGray, fontSize = 12.sp)
                                Text(
                                    String.format(java.util.Locale.US, "%.1f ms", attackMs),
                                    color = AppState.themeColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = attackMs,
                                onValueChange = {
                                    if (isClone) module!!.params["attackMs"] = it else AppState.tsAttackMs = it
                                    DspNative.withInstance(5, slotId) { DspNative.setTsEnvelopeTimes(it, releaseMs) }
                                },
                                valueRange = 0.1f..15.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = AppState.themeColor,
                                    activeTrackColor = AppState.themeColor,
                                    inactiveTrackColor = DarkGray
                                )
                            )
                        }

                        // Release Time
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Release Time", color = LightGray, fontSize = 12.sp)
                                Text(
                                    String.format(java.util.Locale.US, "%.0f ms", releaseMs),
                                    color = AppState.themeColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = releaseMs,
                                onValueChange = {
                                    if (isClone) module!!.params["releaseMs"] = it else AppState.tsReleaseMs = it
                                    DspNative.withInstance(5, slotId) { DspNative.setTsEnvelopeTimes(attackMs, it) }
                                },
                                valueRange = 10.0f..200.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = AppState.themeColor,
                                    activeTrackColor = AppState.themeColor,
                                    inactiveTrackColor = DarkGray
                                )
                            )
                        }

                        // Sensitivity
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Detection Sensitivity", color = LightGray, fontSize = 12.sp)
                                Text(
                                    String.format(java.util.Locale.US, "%.2fx", sensitivity),
                                    color = AppState.themeColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = sensitivity,
                                onValueChange = {
                                    if (isClone) module!!.params["sensitivity"] = it else AppState.tsSensitivity = it
                                    DspNative.withInstance(5, slotId) { DspNative.setTsSensitivity(it) }
                                },
                                valueRange = 0.2f..3.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = AppState.themeColor,
                                    activeTrackColor = AppState.themeColor,
                                    inactiveTrackColor = DarkGray
                                )
                            )
                        }
                    }
                }

                // Info note
                Surface(
                    color = DarkGray,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MediumGray)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Lookahead delays the audio path to predict transient attack wavefronts in advance before applying punch and saturation, eliminating transient distortion smearing.",
                            color = LightGray,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AppState.invertedAccentColor)
            ) {
                Text("Done", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = DarkGray
    )
}



@Composable
fun SmartInflatorControls(module: DspModuleState? = null) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val bypass = if (isClone) module!!.bypassed else AppState.inflatorBypass
    val drive = if (isClone) (module!!.params["drive"] ?: 0f) else AppState.inflatorDrive
    val curve = if (isClone) (module!!.params["curve"] ?: 0f) else AppState.inflatorCurve
    val mix = if (isClone) (module!!.params["mix"] ?: 100f) else AppState.inflatorMix
    val autoGain = if (isClone) ((module!!.params["autoGain"] ?: 0f) > 0.5f) else AppState.inflatorAutoGain
    val oversampling = if (isClone) (module!!.params["oversampling"]?.toInt() ?: 1) else AppState.inflatorOversampling

    LaunchedEffect(module?.instanceId, module?.paramVersion, bypass, drive, curve, mix, autoGain, oversampling) {
        DspNative.withInstance(4, slotId) {
            DspNative.setInflatorBypass(bypass)
            DspNative.setInflatorDrive(drive)
            DspNative.setInflatorCurve(curve)
            DspNative.setInflatorMix(mix)
            DspNative.setInflatorAutoGain(autoGain)
            DspNative.setInflatorOversampling(oversampling)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Auto-Gain", color = LightGray, fontSize = 10.sp)
                Switch(checked = autoGain, onCheckedChange = {
                    if (isClone) module!!.params["autoGain"] = if (it) 1f else 0f else AppState.inflatorAutoGain = it
                }, modifier = Modifier.scale(0.7f))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable {
                val next = when (oversampling) {
                    1 -> 2
                    2 -> 4
                    4 -> 8
                    else -> 1
                }
                if (isClone) module!!.params["oversampling"] = next.toFloat() else AppState.inflatorOversampling = next
            }) {
                Text("OS: ${oversampling}x", color = AppState.themeColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
                ControlSlider("Drive", drive / 100f) {
                    val v = it * 100f
                    if (isClone) module!!.params["drive"] = v else AppState.inflatorDrive = v
                }
                ControlSlider("Curve", (curve + 50f) / 100f) {
                    val v = (it * 100f) - 50f
                    if (isClone) module!!.params["curve"] = v else AppState.inflatorCurve = v
                }
                ControlSlider("Mix", mix / 100f) {
                    val v = it * 100f
                    if (isClone) module!!.params["mix"] = v else AppState.inflatorMix = v
                }
            }
            
            // Curve Transfer Graph
            Box(modifier = Modifier.weight(1f).padding(8.dp).clip(RoundedCornerShape(8.dp)).background(DarkGray)) {
                Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    val w = size.width
                    val h = size.height
                    
                    drawLine(Color.Gray.copy(alpha=0.5f), Offset(0f, h/2), Offset(w, h/2), strokeWidth = 1f)
                    drawLine(Color.Gray.copy(alpha=0.5f), Offset(w/2, 0f), Offset(w/2, h), strokeWidth = 1f)
                    
                    val path = Path()
                    for (i in 0..100) {
                        val xNorm = (i / 100f) * 2f - 1f
                        val absX = Math.abs(xNorm)
                        val p = Math.pow(10.0, (curve / 50.0).toDouble()).toFloat()
                        val yNorm = xNorm * (1f + (drive/100f) * (1f - Math.pow(absX.toDouble(), p.toDouble()).toFloat()))
                        
                        val px = (xNorm + 1f) / 2f * w
                        val py = h - ((yNorm + 1f) / 2f * h)
                        if (i == 0) path.moveTo(px, py)
                        else path.lineTo(px, py)
                    }
                    drawPath(path, color = Amber, style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}


@Composable
fun TransientShaperControls(module: DspModuleState? = null, onOpenSettings: (() -> Unit)? = null) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val bypass = if (isClone) module!!.bypassed else AppState.tsBypass
    val fLowMid = if (isClone) (module!!.params["freqLowMid"] ?: 250f) else AppState.tsFreqLowMid
    val fMidHigh = if (isClone) (module!!.params["freqMidHigh"] ?: 3500f) else AppState.tsFreqMidHigh
    val tsLookahead = if (isClone) (module!!.params["lookaheadMs"] ?: 0.0f) else AppState.tsLookaheadMs
    val tsAttack = if (isClone) (module!!.params["attackMs"] ?: 1.5f) else AppState.tsAttackMs
    val tsRelease = if (isClone) (module!!.params["releaseMs"] ?: 50.0f) else AppState.tsReleaseMs
    val tsSens = if (isClone) (module!!.params["sensitivity"] ?: 1.0f) else AppState.tsSensitivity

    fun bandThresh(b: Int) = if (isClone) (module!!.params["t$b"] ?: 0f) else AppState.tsThresholds[b]
    fun setBandThresh(b: Int, v: Float) { if (isClone) module!!.params["t$b"] = v else AppState.tsThresholds[b] = v }
    fun bandDrive(b: Int) = if (isClone) (module!!.params["d$b"] ?: 0f) else AppState.tsDrives[b]
    fun setBandDrive(b: Int, v: Float) { if (isClone) module!!.params["d$b"] = v else AppState.tsDrives[b] = v }
    fun bandMix(b: Int) = if (isClone) (module!!.params["m$b"] ?: 100f) else AppState.tsMixes[b]
    fun setBandMix(b: Int, v: Float) { if (isClone) module!!.params["m$b"] = v else AppState.tsMixes[b] = v }
    fun bandSatType(b: Int) = if (isClone) (module!!.params["s$b"]?.toInt() ?: 0) else AppState.tsSatTypes[b]
    fun setBandSatType(b: Int, v: Int) { if (isClone) module!!.params["s$b"] = v.toFloat() else AppState.tsSatTypes[b] = v }
    fun bandDelta(b: Int) = if (isClone) ((module!!.params["delta$b"] ?: 0f) > 0.5f) else AppState.tsDeltas[b]
    fun setBandDelta(b: Int, v: Boolean) { if (isClone) module!!.params["delta$b"] = if (v) 1f else 0f else AppState.tsDeltas[b] = v }

    var selectedBand by remember { mutableStateOf(1) } // 0=Low, 1=Mid, 2=High
    var showSatPicker by remember { mutableStateOf(false) }
    
    var envLow by remember { mutableStateOf(0f) }
    var envMid by remember { mutableStateOf(0f) }
    var envHigh by remember { mutableStateOf(0f) }
    
    val satTypes = listOf(
        "Tape", 
        "Tube", 
        "Diode", 
        "Warm", 
        "Triode", 
        "Punch", 
        "Hard Clip", 
        "Soft Clip"
    )
    val satBadges = listOf("📼", "📻", "⚡", "☀️", "🎛️", "💥", "🪓", "🌊")
    val satDescriptions = listOf(
        "Warm analog tape compression & magnetic saturation",
        "Asymmetric tube warmth with 2nd & 3rd harmonics",
        "Diode crunch clipper for aggressive bite and edge",
        "Smooth hyperbolic saturation with soft-knee curve",
        "Triode vacuum tube with rich even-order harmonics",
        "Dynamic transient punch distortion - punchy wavefront snap",
        "Hard clipper - solid threshold clipping on transient bursts",
        "Soft clipper - smooth cubic polynomial knee peak rounding"
    )
    
    LaunchedEffect(module?.instanceId, slotId) {
        while(true) {
            val nLow = DspNative.withInstance(5, slotId) { DspNative.getTsEnvelope(0) }
            val nMid = DspNative.withInstance(5, slotId) { DspNative.getTsEnvelope(1) }
            val nHigh = DspNative.withInstance(5, slotId) { DspNative.getTsEnvelope(2) }
            val changed = kotlin.math.abs(nLow - envLow) > 0.002f ||
                kotlin.math.abs(nMid - envMid) > 0.002f ||
                kotlin.math.abs(nHigh - envHigh) > 0.002f
            if (changed) {
                envLow = nLow
                envMid = nMid
                envHigh = nHigh
            }
            val idle = nLow < 0.002f && nMid < 0.002f && nHigh < 0.002f
            kotlinx.coroutines.delay(if (idle) 180L else 55L)
        }
    }
    
    LaunchedEffect(module?.instanceId, module?.paramVersion, bypass, fLowMid, fMidHigh) {
        DspNative.withInstance(5, slotId) {
            DspNative.setTsBypass(bypass)
            DspNative.setTsFreqs(fLowMid, fMidHigh)
        }
    }
    
    LaunchedEffect(module?.instanceId, module?.paramVersion, tsLookahead, tsAttack, tsRelease, tsSens) {
        DspNative.withInstance(5, slotId) {
            DspNative.setTsLookahead(tsLookahead)
            DspNative.setTsEnvelopeTimes(tsAttack, tsRelease)
            DspNative.setTsSensitivity(tsSens)
        }
    }
    
    LaunchedEffect(module?.instanceId, module?.paramVersion, bandThresh(0), bandDrive(0), bandMix(0), bandSatType(0), bandDelta(0)) {
        DspNative.withInstance(5, slotId) {
            DspNative.setTsBandParams(0, bandThresh(0), bandDrive(0), bandMix(0) / 100f)
            DspNative.setTsSatType(0, bandSatType(0))
            DspNative.setTsDelta(0, bandDelta(0))
        }
    }
    LaunchedEffect(module?.instanceId, module?.paramVersion, bandThresh(1), bandDrive(1), bandMix(1), bandSatType(1), bandDelta(1)) {
        DspNative.withInstance(5, slotId) {
            DspNative.setTsBandParams(1, bandThresh(1), bandDrive(1), bandMix(1) / 100f)
            DspNative.setTsSatType(1, bandSatType(1))
            DspNative.setTsDelta(1, bandDelta(1))
        }
    }
    LaunchedEffect(module?.instanceId, module?.paramVersion, bandThresh(2), bandDrive(2), bandMix(2), bandSatType(2), bandDelta(2)) {
        DspNative.withInstance(5, slotId) {
            DspNative.setTsBandParams(2, bandThresh(2), bandDrive(2), bandMix(2) / 100f)
            DspNative.setTsSatType(2, bandSatType(2))
            DspNative.setTsDelta(2, bandDelta(2))
        }
    }

    if (showSatPicker) {
        AlertDialog(
            onDismissRequest = { showSatPicker = false },
            title = {
                Text("Select Saturation / Distortion Flavor", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    satTypes.forEachIndexed { idx, name ->
                        val isSelected = bandSatType(selectedBand) == idx
                        Surface(
                            onClick = {
                                setBandSatType(selectedBand, idx)
                                showSatPicker = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) AppState.themeColor.copy(alpha = 0.2f) else DarkGray,
                            border = BorderStroke(1.dp, if (isSelected) AppState.themeColor else MediumGray),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(satBadges[idx], fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        name,
                                        color = if (isSelected) AppState.themeColor else White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        satDescriptions[idx],
                                        color = LightGray,
                                        fontSize = 11.sp
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = AppState.themeColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSatPicker = false }) {
                    Text("Close", color = AppState.themeColor)
                }
            },
            containerColor = DarkGray
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MB Transient Exciter", color = AppState.themeColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            
            // Lookahead status pill
            Surface(
                onClick = { onOpenSettings?.invoke() },
                shape = RoundedCornerShape(12.dp),
                color = DarkGray,
                border = BorderStroke(1.dp, AppState.themeColor.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Lookahead Engine",
                        tint = AppState.themeColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Lookahead: ${String.format(java.util.Locale.US, "%.1f ms", tsLookahead)}",
                        color = White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        
        // Crossover Visualizer & Frequency Control
        Box(modifier = Modifier.fillMaxWidth().height(130.dp).padding(4.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha=0.5f))) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                
                val x1 = (Math.log10(fLowMid.toDouble() / 20.0) / Math.log10(20000.0 / 20.0)).toFloat() * w
                val x2 = (Math.log10(fMidHigh.toDouble() / 20.0) / Math.log10(20000.0 / 20.0)).toFloat() * w
                
                // Draw bands
                drawRect(color = Color.Red.copy(alpha = 0.1f + Math.min(envLow * 5f, 0.6f)), topLeft = Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(x1, h))
                drawRect(color = EmeraldGreen.copy(alpha = 0.1f + Math.min(envMid * 5f, 0.6f)), topLeft = Offset(x1, 0f), size = androidx.compose.ui.geometry.Size(x2-x1, h))
                drawRect(color = AppState.themeColor.copy(alpha = 0.1f + Math.min(envHigh * 5f, 0.6f)), topLeft = Offset(x2, 0f), size = androidx.compose.ui.geometry.Size(w-x2, h))
                
                // Lines
                drawLine(Color.White, Offset(x1, 0f), Offset(x1, h), strokeWidth = 2f)
                drawLine(Color.White, Offset(x2, 0f), Offset(x2, h), strokeWidth = 2f)
            }
            
            // Frequency Sliders overlay
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.Bottom) {
                Slider(
                    value = (Math.log10(fLowMid.toDouble() / 20.0) / Math.log10(20000.0 / 20.0)).toFloat(),
                    onValueChange = {
                        val v = (20.0 * Math.pow(1000.0, it.toDouble())).toFloat().coerceAtMost(fMidHigh - 100f)
                        if (isClone) module!!.params["freqLowMid"] = v else AppState.tsFreqLowMid = v
                    },
                    modifier = Modifier.weight(1f)
                )
                Slider(
                    value = (Math.log10(fMidHigh.toDouble() / 20.0) / Math.log10(20000.0 / 20.0)).toFloat(),
                    onValueChange = {
                        val v = (20.0 * Math.pow(1000.0, it.toDouble())).toFloat().coerceAtLeast(fLowMid + 100f)
                        if (isClone) module!!.params["freqMidHigh"] = v else AppState.tsFreqMidHigh = v
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        
        // Band Selection Tabs
        TabRow(selectedTabIndex = selectedBand, containerColor = Color.Transparent, contentColor = AppState.themeColor) {
            Tab(selected = selectedBand == 0, onClick = { selectedBand = 0 }, text = { Text("Lows", fontSize=12.sp) })
            Tab(selected = selectedBand == 1, onClick = { selectedBand = 1 }, text = { Text("Mids", fontSize=12.sp) })
            Tab(selected = selectedBand == 2, onClick = { selectedBand = 2 }, text = { Text("Highs", fontSize=12.sp) })
        }
        
        // Band Controls
        Row(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp)) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    Text("Delta (Listen)", color = LightGray, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Switch(
                        checked = bandDelta(selectedBand),
                        onCheckedChange = { setBandDelta(selectedBand, it) },
                        modifier = Modifier.scale(0.7f)
                    )
                }
                ControlSlider("Thresh", bandThresh(selectedBand)) { setBandThresh(selectedBand, it) }
                
                // Drive with Saturation Type selector under it
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ControlSlider("Drive", bandDrive(selectedBand)) { setBandDrive(selectedBand, it) }
                    
                    val currentSat = bandSatType(selectedBand).coerceIn(0, satTypes.size - 1)
                    
                    // Saturation Type card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MediumGray),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .clickable { showSatPicker = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(satBadges[currentSat], fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        "Distortion Flavor",
                                        color = LightGray,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        satTypes[currentSat],
                                        color = AppState.themeColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        setBandSatType(selectedBand, (currentSat - 1 + satTypes.size) % satTypes.size)
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ChevronLeft,
                                        contentDescription = "Previous Distortion",
                                        tint = LightGray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        setBandSatType(selectedBand, (currentSat + 1) % satTypes.size)
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ChevronRight,
                                        contentDescription = "Next Distortion",
                                        tint = AppState.themeColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                
                ControlSlider("Mix", bandMix(selectedBand) / 100f) { setBandMix(selectedBand, it * 100f) }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun EqControls(module: DspModuleState? = null) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val mode = if (isClone) (module!!.params["eqMode"]?.toInt() ?: 0) else AppState.eqMode
    val activeChannel = if (isClone) (module!!.params["eqChannel"]?.toInt() ?: 0) else AppState.eqActiveChannel
    val bypass = if (isClone) module!!.bypassed else AppState.eqBypass
    @Suppress("UNCHECKED_CAST")
    val gains = if (isClone) {
        remember(module!!.instanceId) {
            module.instanceAny.getOrPut("eqGains") {
                mutableStateListOf(
                    floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
                    floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
                )
            } as androidx.compose.runtime.snapshots.SnapshotStateList<FloatArray>
        }
    } else {
        AppState.eqGains
    }

    LaunchedEffect(module?.instanceId, module?.paramVersion, mode) {
        DspNative.withInstance(0, slotId) {
            DspNative.setEqMode(mode)
            if (isClone) {
                for (ch in 0..1) {
                    val arr = gains.getOrNull(ch) ?: continue
                    for (b in arr.indices) {
                        DspNative.setEqGain(b, (arr[b] - 0.5f) * 48f, ch)
                    }
                }
            }
        }
    }
    
    LaunchedEffect(module?.instanceId, module?.paramVersion, bypass) {
        DspNative.withInstance(0, slotId) { DspNative.setEqBypass(bypass) }
    }

    com.example.ui.components.SpectreEqControls(
        mode = mode,
        activeChannel = activeChannel,
        gains = gains,
        onModeChange = { if (isClone) module!!.params["eqMode"] = it.toFloat() else AppState.eqMode = it },
        onChannelChange = { if (isClone) module!!.params["eqChannel"] = it.toFloat() else AppState.eqActiveChannel = it },
        onGainChange = { index, newVal ->
            val currentGains = gains[activeChannel]
            val newGains = currentGains.clone()
            newGains[index] = newVal
            gains[activeChannel] = newGains
            DspNative.withInstance(0, slotId) {
                DspNative.setEqGain(index, (newVal - 0.5f) * 48f, activeChannel)
            }
        }
    )
}

@Composable
fun CompControls(module: DspModuleState? = null, onOpenGraphDialog: () -> Unit = {}) {
    ProCompressorCard(module = module, onOpenGraphDialog = onOpenGraphDialog)
}

@Composable
fun ClipperControls(module: DspModuleState? = null) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val bypass = if (isClone) module!!.bypassed else AppState.clipperBypass
    val shape = if (isClone) (module!!.params["shape"]?.toInt() ?: 0) else AppState.clipperShape
    val inputGain = if (isClone) (module!!.params["inGain"] ?: 0.5f) else AppState.clipperInputGain
    val threshold = if (isClone) (module!!.params["threshold"] ?: 1.0f) else AppState.clipperThreshold
    val softness = if (isClone) (module!!.params["softness"] ?: 0.5f) else AppState.clipperSoftness
    val outputGain = if (isClone) (module!!.params["outGain"] ?: 0.5f) else AppState.clipperOutputGain
    val mix = if (isClone) (module!!.params["mix"] ?: 1.0f) else AppState.clipperMix
    val erosion = if (isClone) (module!!.params["erosion"] ?: 0.15f) else AppState.clipperErosion
    val slew = if (isClone) (module!!.params["slew"] ?: 0.25f) else AppState.clipperSlew
    val asymmetry = if (isClone) (module!!.params["asymmetry"] ?: 0.0f) else AppState.clipperAsymmetry
    val enableDPC = if (isClone) ((module!!.params["enableDPC"] ?: 1.0f) > 0.5f) else AppState.clipperEnableDPC
    val dpcCutoff = if (isClone) (module!!.params["dpcCutoff"] ?: 8000f) else AppState.clipperDpcCutoff
    val dpcDetailMix = if (isClone) (module!!.params["dpcDetailMix"] ?: 0.40f) else AppState.clipperDpcDetailMix

    val shapesList = listOf(
        "Hard Clip",
        "Cubic Soft",
        "Quintic",
        "Tape (Tanh)",
        "Tube (Arctan)",
        "Sine Fold",
        "Algebraic",
        "Wavefolder",
        "Diode",
        "Overdrive"
    )

    LaunchedEffect(
        module?.instanceId, module?.paramVersion,
        bypass, shape, inputGain, threshold, softness, outputGain, mix,
        erosion, slew, asymmetry, enableDPC, dpcCutoff, dpcDetailMix
    ) {
        DspNative.withInstance(2, slotId) {
            DspNative.setClipperBypass(bypass)
            DspNative.setClipperShape(shape)
            DspNative.setClipperInputGain((inputGain * 48f) - 24f)
            DspNative.setClipperThreshold(threshold)
            DspNative.setClipperSoftness(softness)
            DspNative.setClipperOutputGain((outputGain * 48f) - 24f)
            DspNative.setClipperMix(mix)
            DspNative.setClipperErosion(erosion)
            DspNative.setClipperSlew(slew)
            DspNative.setClipperAsymmetry(asymmetry)
            DspNative.setClipperEnableDPC(enableDPC)
            DspNative.setClipperDpcCutoff(dpcCutoff)
            DspNative.setClipperDpcDetailMix(dpcDetailMix)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Column(
                modifier = Modifier.weight(1.1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp)
                ) {
                    Text(
                        text = "Distortion",
                        color = LightGray,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = DarkGray,
                        border = BorderStroke(0.8.dp, AppState.invertedAccentColor.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .testTag("freeclip_shape_selector")
                            .clickable {
                                val nextShape = (shape + 1) % shapesList.size
                                if (isClone) module!!.params["shape"] = nextShape.toFloat() else AppState.clipperShape = nextShape
                            }
                    ) {
                        Text(
                            text = shapesList.getOrElse(shape) { "Hard" },
                            color = AppState.invertedAccentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                ControlSlider("In Gain", inputGain) { if (isClone) module!!.params["inGain"] = it else AppState.clipperInputGain = it }
                ControlSlider("Ceiling", threshold) { if (isClone) module!!.params["threshold"] = it else AppState.clipperThreshold = it }
                ControlSlider("Softness", softness) { if (isClone) module!!.params["softness"] = it else AppState.clipperSoftness = it }
                ControlSlider("Out Gain", outputGain) { if (isClone) module!!.params["outGain"] = it else AppState.clipperOutputGain = it }
                ControlSlider("Mix", mix) { if (isClone) module!!.params["mix"] = it else AppState.clipperMix = it }
            }

            Box(
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight()
                    .padding(start = 12.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.dp, DarkGray)
                ) {
                    val width = size.width
                    val height = size.height
                    val gridColor = MediumGray
                    drawLine(gridColor, Offset(width / 2f, 0f), Offset(width / 2f, height))
                    drawLine(gridColor, Offset(0f, height / 2f), Offset(width, height / 2f))

                    val baseCeiling = threshold.coerceAtLeast(0.01f)
                    val posCeiling = (baseCeiling * (1f + kotlin.math.max(0f, asymmetry * 0.5f))).coerceAtLeast(0.01f)
                    val negCeiling = (baseCeiling * (1f + kotlin.math.max(0f, -asymmetry * 0.5f))).coerceAtLeast(0.01f)

                    // Subtle asymmetric ceiling guide lines
                    val posY = height - (((posCeiling.coerceIn(-1f, 1f)) + 1f) / 2f * height)
                    val negY = height - ((((-negCeiling).coerceIn(-1f, 1f)) + 1f) / 2f * height)
                    drawLine(
                        color = AppState.invertedAccentColor.copy(alpha = 0.25f),
                        start = Offset(0f, posY),
                        end = Offset(width, posY),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = AppState.invertedAccentColor.copy(alpha = 0.25f),
                        start = Offset(0f, negY),
                        end = Offset(width, negY),
                        strokeWidth = 1f
                    )

                    val path = Path()
                    val points = 80
                    for (i in 0..points) {
                        val x = i.toFloat() / points
                        val input = (x * 2f) - 1f
                        val activeT = if (input >= 0f) posCeiling else negCeiling
                        val u = input / activeT

                        // Transfer curve visualization matching C++ FreeClipper::applyClipCurve
                        val out = when (shape) {
                            0 -> input.coerceIn(-activeT, activeT)
                            1 -> {
                                if (softness < 0.01f) input.coerceIn(-activeT, activeT)
                                else if (u > 1.5f) activeT
                                else if (u < -1.5f) -activeT
                                else {
                                    val normDenom = (1f - softness / 3f).coerceAtLeast(0.05f)
                                    val outNorm = (u - (u * u * u) / 3f * softness) / normDenom
                                    (outNorm * activeT).coerceIn(-activeT, activeT)
                                }
                            }
                            2 -> {
                                if (softness < 0.01f) input.coerceIn(-activeT, activeT)
                                else {
                                    val cu = u.coerceIn(-1f, 1f)
                                    val poly = cu - (2f / 3f) * cu * cu * cu * softness + (1f / 5f) * cu * cu * cu * cu * cu * softness
                                    val norm = 1f - (2f / 3f) * softness + (1f / 5f) * softness
                                    (poly / (if (norm > 0.001f) norm else 1f)) * activeT
                                }
                            }
                            3 -> {
                                val drive = 1f + softness * 1.5f
                                activeT * (kotlin.math.tanh((u * drive).toDouble()) / kotlin.math.tanh(drive.toDouble())).toFloat()
                            }
                            4 -> {
                                val twoOverPi = 0.63661977236f
                                val halfPi = 1.57079632679f
                                val drive = 1f + softness * 3f
                                (activeT * twoOverPi * kotlin.math.atan((halfPi * u * drive).toDouble()) / (twoOverPi * kotlin.math.atan((halfPi * drive).toDouble()))).toFloat()
                            }
                            5 -> {
                                val halfPi = 1.57079632679f
                                activeT * kotlin.math.sin((u.coerceIn(-1f, 1f) * halfPi).toDouble()).toFloat()
                            }
                            6 -> {
                                val drive = 1f + softness * 2f
                                val uDriven = u * drive
                                activeT * (uDriven / kotlin.math.sqrt(1f + uDriven * uDriven))
                            }
                            7 -> {
                                var foldU = u * (1f + softness * 2f)
                                var safety = 0
                                while (kotlin.math.abs(foldU) > 1f && safety < 8) {
                                    foldU = if (foldU > 1f) 2f - foldU else -2f - foldU
                                    safety++
                                }
                                (foldU * activeT).coerceIn(-activeT, activeT)
                            }
                            8 -> {
                                if (u >= 0f) {
                                    val posDrive = 1f + softness * 2.5f
                                    val sat = (1.0 - kotlin.math.exp((-u * posDrive).toDouble())) / (1.0 - kotlin.math.exp((-posDrive).toDouble()))
                                    sat.toFloat() * activeT
                                } else {
                                    -(-u).coerceIn(0f, 1f) * activeT
                                }
                            }
                            9 -> {
                                val sign = if (u >= 0f) 1f else -1f
                                val drive = 1f + softness * 4f
                                sign * (1f - kotlin.math.exp((-kotlin.math.abs(u) * drive).toDouble()).toFloat()) * activeT
                            }
                            else -> input.coerceIn(-activeT, activeT)
                        }

                        val mixedOut = (input * (1f - mix) + out * mix).coerceIn(-1f, 1f)
                        val px = x * width
                        val py = height - ((mixedOut + 1f) / 2f * height)
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(path, color = EmeraldGreen, style = Stroke(width = 2.5f))
                }

                // Compact zero-latency status pill
                Surface(
                    color = DarkGray.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        text = "0ms LAT",
                        color = EmeraldGreen,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // BuzzCut Zero-Latency Shaper Panel: SlewStep • Erosion • Asymmetric Threshold
        Surface(
            color = MediumGray.copy(alpha = 0.45f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(
                1.dp,
                if (slew > 0.001f || erosion > 0.001f || kotlin.math.abs(asymmetry) > 0.001f)
                    EmeraldGreen.copy(alpha = 0.45f)
                else DarkGray
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SHAPER TRANSIENTE & LIMIAR (ZERO LATENCY)",
                        color = EmeraldGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "SlewStep • Erosion • Asym",
                        color = LightGray,
                        fontSize = 8.5.sp
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Slew", color = White, fontSize = 9.5.sp)
                            Text(
                                text = if (slew <= 0.001f) "OFF" else String.format(java.util.Locale.US, "%.0f%%", slew * 100f),
                                color = if (slew <= 0.001f) LightGray else AppState.invertedAccentColor,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TactileSlider(
                            value = slew,
                            onValueChange = {
                                val v = it.coerceIn(0f, 1f)
                                if (isClone) module!!.params["slew"] = v else AppState.clipperSlew = v
                            },
                            activeColor = AppState.themeColor,
                            defaultValue = 0.25f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("freeclip_slew_slider")
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Erosion", color = White, fontSize = 9.5.sp)
                            Text(
                                text = String.format(java.util.Locale.US, "%.0f%%", erosion * 100f),
                                color = AppState.invertedAccentColor,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TactileSlider(
                            value = erosion,
                            onValueChange = {
                                val v = it.coerceIn(0f, 1f)
                                if (isClone) module!!.params["erosion"] = v else AppState.clipperErosion = v
                            },
                            activeColor = EmeraldGreen,
                            defaultValue = 0.15f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("freeclip_erosion_slider")
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Asym", color = White, fontSize = 9.5.sp)
                            Text(
                                text = String.format(java.util.Locale.US, "%+.0f%%", asymmetry * 100f),
                                color = AppState.invertedAccentColor,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TactileSlider(
                            value = asymmetry,
                            onValueChange = {
                                val v = it.coerceIn(-1f, 1f)
                                if (isClone) module!!.params["asymmetry"] = v else AppState.clipperAsymmetry = v
                            },
                            valueRange = -1f..1f,
                            defaultValue = 0f,
                            detents = listOf(0f),
                            activeColor = AppState.themeColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("freeclip_asym_slider")
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // DPC (Detail-Preserving Clipping) Zero-Latency Panel
        Surface(
            color = MediumGray.copy(alpha = 0.5f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(
                1.dp,
                if (enableDPC) AppState.invertedAccentColor.copy(alpha = 0.5f) else DarkGray
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "DPC ENGINE (DETAIL PRESERVATION)",
                            color = if (enableDPC) AppState.invertedAccentColor else LightGray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            "Extração passa-alta zero-latency para nitidez de agudos e transientes",
                            color = LightGray,
                            fontSize = 9.sp
                        )
                    }
                    Switch(
                        checked = enableDPC,
                        onCheckedChange = {
                            if (isClone) module!!.params["enableDPC"] = if (it) 1f else 0f else AppState.clipperEnableDPC = it
                        },
                        modifier = Modifier.testTag("freeclip_dpc_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AppState.invertedAccentColor,
                            checkedTrackColor = AppState.themeColor.copy(alpha = 0.5f)
                        )
                    )
                }

                if (enableDPC) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Cutoff Freq", color = White, fontSize = 9.5.sp)
                                Text(
                                    String.format(java.util.Locale.US, "%.0f Hz", dpcCutoff),
                                    color = AppState.invertedAccentColor,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TactileSlider(
                                value = (dpcCutoff - 200f) / 19800f,
                                onValueChange = {
                                    val v = 200f + it * 19800f
                                    if (isClone) module!!.params["dpcCutoff"] = v else AppState.clipperDpcCutoff = v
                                },
                                activeColor = AppState.themeColor,
                                defaultValue = (8000f - 200f) / 19800f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("freeclip_dpc_cutoff_slider")
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Detail Mix", color = White, fontSize = 9.5.sp)
                                Text(
                                    String.format(java.util.Locale.US, "%.0f%%", dpcDetailMix * 100f),
                                    color = AppState.invertedAccentColor,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TactileSlider(
                                value = dpcDetailMix / 2.0f,
                                onValueChange = {
                                    val v = it * 2.0f
                                    if (isClone) module!!.params["dpcDetailMix"] = v else AppState.clipperDpcDetailMix = v
                                },
                                activeColor = EmeraldGreen,
                                defaultValue = 0.20f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("freeclip_dpc_mix_slider")
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun ControlSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    TactileControlSlider(
        label = label,
        value = value,
        onValueChange = onValueChange,
        valueRange = 0f..1f,
        defaultValue = 0.5f,
        activeColor = AppState.themeColor
    )
}

@Composable
fun AnalysisDock(
    modifier: Modifier = Modifier,
    monitorMode: MonitorMode = LayoutManager.activePreset.monitorMode,
    playbackProgress: Float = 0f,
    isPlaying: Boolean = false,
    onSeek: (Float) -> Unit = {},
    onPlayPause: () -> Unit = {},
    onOpenAudioPicker: (() -> Unit)? = null,
    progressProvider: (() -> Float)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var isDockMaximized by remember { mutableStateOf(false) }
    var showModeDropdown by remember { mutableStateOf(false) }

    val actualModifier = if (isDockMaximized) {
        Modifier
            .fillMaxWidth()
            .height(380.dp)
    } else {
        modifier
    }

    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                  visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
    val dockLabelPrimary = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else White
    val dockLabelSecondary = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextSecondary else LightGray
    val dockChipBg = if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else DarkGray
    val dockChipBorder = if (isWhiteStudio) com.example.ui.theme.WhiteStudioBorder else MediumGray
    val dockChipShape = RoundedCornerShape(if (isPixel) 0.dp else 8.dp)

    Column(
        modifier = actualModifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        // Visualizer Controls Header (FPS & Speed toggles & Visualizer Mode Selector)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when (monitorMode) {
                        MonitorMode.COMBINED -> "REAL-TIME MONITOR"
                        MonitorMode.SCOPE_ONLY -> "OSCILLOSCOPE"
                        MonitorMode.MPEG_V_SPECTRUM -> "SPECTRUM ANALYZER"
                        MonitorMode.VECTORSCOPE_ONLY -> "VECTORSCOPE"
                        MonitorMode.METERS_ONLY -> "MASTER METERS"
                        MonitorMode.PHASE_ONLY -> "PHASE METER"
                        MonitorMode.TONAL_BALANCE_X -> "TONAL BALANCE X"
                        MonitorMode.WAVEFORM_PRO -> "WAVEFORM DETAIL PRO"
                    },
                    color = dockLabelSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                if (AppState.globalBypass) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(if (isPixel) 0.dp else 6.dp),
                        color = Color(0xFFEF4444).copy(alpha = 0.18f),
                        border = BorderStroke(0.5.dp, Color(0xFFEF4444))
                    ) {
                        Text(
                            text = "LIVE DRY SIGNAL",
                            color = if (isWhiteStudio) Color(0xFFB91C1C) else Color(0xFFF87171),
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Visualizer Mode Selector (Dropdown & Quick Tap)
                Box {
                    Surface(
                        shape = dockChipShape,
                        color = if (monitorMode == MonitorMode.TONAL_BALANCE_X || monitorMode == MonitorMode.MPEG_V_SPECTRUM || monitorMode == MonitorMode.WAVEFORM_PRO) {
                            AppState.invertedAccentColor.copy(alpha = if (isWhiteStudio) 0.14f else 0.2f)
                        } else dockChipBg,
                        border = BorderStroke(
                            0.7.dp,
                            if (monitorMode == MonitorMode.TONAL_BALANCE_X || monitorMode == MonitorMode.MPEG_V_SPECTRUM || monitorMode == MonitorMode.WAVEFORM_PRO) {
                                AppState.invertedAccentColor
                            } else dockChipBorder
                        ),
                        modifier = Modifier.clickable {
                            showModeDropdown = true
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = when (monitorMode) {
                                    MonitorMode.COMBINED -> "MODE: 3-IN-1"
                                    MonitorMode.SCOPE_ONLY -> "MODE: SCOPE"
                                    MonitorMode.MPEG_V_SPECTRUM -> "MODE: SPECTRUM"
                                    MonitorMode.VECTORSCOPE_ONLY -> "MODE: VECTOR"
                                    MonitorMode.METERS_ONLY -> "MODE: METER"
                                    MonitorMode.PHASE_ONLY -> "MODE: PHASE"
                                    MonitorMode.TONAL_BALANCE_X -> "MODE: TONAL X"
                                    MonitorMode.WAVEFORM_PRO -> "MODE: WAVEFORM"
                                },
                                color = if (monitorMode == MonitorMode.TONAL_BALANCE_X || monitorMode == MonitorMode.MPEG_V_SPECTRUM || monitorMode == MonitorMode.WAVEFORM_PRO) {
                                    AppState.invertedAccentColor
                                } else dockLabelPrimary,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = dockLabelSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showModeDropdown,
                        onDismissRequest = { showModeDropdown = false },
                        modifier = Modifier.background(if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else Color(0xFF161B24))
                    ) {
                        Text(
                            "VISUALIZER SELECTOR",
                            color = dockLabelSecondary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                        val allModes = listOf(
                            MonitorMode.SCOPE_ONLY to "Oscilloscope",
                            MonitorMode.MPEG_V_SPECTRUM to "Spectrum",
                            MonitorMode.VECTORSCOPE_ONLY to "Vectorscope",
                            MonitorMode.METERS_ONLY to "Meter",
                            MonitorMode.PHASE_ONLY to "Phase",
                            MonitorMode.TONAL_BALANCE_X to "Tonal Balance X",
                            MonitorMode.WAVEFORM_PRO to "Waveform Detail Pro",
                            MonitorMode.COMBINED to "Combined (3-in-1)"
                        )
                        allModes.forEach { (mode, label) ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            label,
                                            color = if (monitorMode == mode) AppState.invertedAccentColor else dockLabelPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = if (monitorMode == mode) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (mode == MonitorMode.TONAL_BALANCE_X || mode == MonitorMode.WAVEFORM_PRO) {
                                            Text("MASTERING", color = EmeraldGreen, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                },
                                onClick = {
                                    VisualizerManager.select(mode)
                                    LayoutManager.setMonitorMode(mode, context)
                                    showModeDropdown = false
                                }
                            )
                        }
                    }
                }

                // FPS Toggle Button
                Surface(
                    shape = dockChipShape,
                    color = dockChipBg,
                    border = BorderStroke(0.7.dp, dockChipBorder),
                    modifier = Modifier.clickable {
                        AppState.scopeFpsMode = (AppState.scopeFpsMode + 1) % 3
                    }
                ) {
                    Text(
                        text = when (AppState.scopeFpsMode) {
                            0 -> "FPS: 20"
                            1 -> "FPS: 30"
                            else -> "FPS: 60"
                        },
                        color = AppState.invertedAccentColor,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                    )
                }

                // Speed / Zoom Multiplier Toggle
                Surface(
                    shape = dockChipShape,
                    color = dockChipBg,
                    border = BorderStroke(0.7.dp, dockChipBorder),
                    modifier = Modifier.clickable {
                        AppState.scopeSpeedMultiplier = when (AppState.scopeSpeedMultiplier) {
                            0.25f -> 0.5f
                            0.5f -> 1.0f
                            1.0f -> 1.5f
                            1.5f -> 2.0f
                            2.0f -> 3.0f
                            else -> 0.25f
                        }
                    }
                ) {
                    Text(
                        text = "SPD: ${AppState.scopeSpeedMultiplier}x",
                        color = dockLabelPrimary,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                    )
                }

                // Snapshot Freeze indicator / button if snapshot is active
                if (VisualizerManager.isSnapshotFrozen) {
                    val snapColor = AppState.invertedAccentColor
                    Surface(
                        shape = dockChipShape,
                        color = snapColor.copy(alpha = 0.16f),
                        border = BorderStroke(0.7.dp, snapColor),
                        modifier = Modifier.clickable {
                            VisualizerManager.toggleSnapshotOverlay()
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AcUnit,
                                contentDescription = "Snapshot A/B Active",
                                tint = snapColor,
                                modifier = Modifier.size(9.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = if (VisualizerManager.showSnapshotOverlay) "SNAP: A/B ON" else "SNAP: OFF",
                                color = snapColor,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Maximize / Restore Toggle
                Surface(
                    shape = dockChipShape,
                    color = if (isDockMaximized) AppState.invertedAccentColor.copy(alpha = 0.16f) else dockChipBg,
                    border = BorderStroke(0.7.dp, if (isDockMaximized) AppState.invertedAccentColor else dockChipBorder),
                    modifier = Modifier.clickable {
                        isDockMaximized = !isDockMaximized
                    }
                ) {
                    Icon(
                        imageVector = if (isDockMaximized) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = "Maximize Visualizer",
                        tint = if (isDockMaximized) AppState.invertedAccentColor else dockLabelSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .padding(2.dp)
                    )
                }
            }
        }

        AnalysisVisualizerView(
            monitorMode = monitorMode,
            isMaximized = isDockMaximized,
            onToggleMaximize = { isDockMaximized = !isDockMaximized },
            playbackProgress = playbackProgress,
            isPlaying = isPlaying,
            onSeek = onSeek,
            onPlayPause = onPlayPause,
            onOpenAudioPicker = onOpenAudioPicker,
            progressProvider = progressProvider,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

@Composable
fun AnalysisVisualizerView(
    monitorMode: MonitorMode,
    isMaximized: Boolean = false,
    onToggleMaximize: (() -> Unit)? = null,
    playbackProgress: Float = 0f,
    isPlaying: Boolean = false,
    onSeek: (Float) -> Unit = {},
    onPlayPause: () -> Unit = {},
    onOpenAudioPicker: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    progressProvider: (() -> Float)? = null
) {
    var trigger by remember { mutableIntStateOf(0) }
    val scopeData = remember { FloatArray(512) }
    val vectorData = remember { FloatArray(512) } // 256 L/R pairs
    val levelsData = remember { FloatArray(4) }   // PeakL, PeakR, RmsL, RmsR

    val refreshIntervalMs by remember(AppState.scopeFpsMode) {
        derivedStateOf {
            when (AppState.scopeFpsMode) {
                0 -> 50L // 20 FPS (Eco)
                1 -> 33L // 30 FPS (Balanced)
                else -> 16L // 60 FPS (Fluid)
            }
        }
    }

    // Fluid frame-paced visualizer loop that stops cleanly once paused & silent
    LaunchedEffect(AppState.scopeFpsMode, isPlaying, monitorMode) {
        if (monitorMode == MonitorMode.WAVEFORM_PRO) return@LaunchedEffect
        var silentFrames = 0
        while (true) {
            DspNative.getVisualizerData(scopeData, vectorData, levelsData)
            val isSilent = !isPlaying && levelsData[0] < 0.001f && levelsData[1] < 0.001f
            trigger++
            if (isSilent) {
                silentFrames++
                if (silentFrames >= 3) break
            } else {
                silentFrames = 0
            }
            if (refreshIntervalMs <= 16L) {
                androidx.compose.runtime.withFrameNanos { }
            } else {
                delay(refreshIntervalMs)
            }
        }
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when (monitorMode) {
            MonitorMode.COMBINED -> {
                AnalysisPanel("Oscilloscope", modifier = Modifier.weight(1f)) {
                    OscilloscopeCanvas(scopeData, trigger, AppState.scopeSpeedMultiplier)
                }
                AnalysisPanel("Vectorscope", modifier = Modifier.weight(1f)) {
                    VectorscopeCanvas(vectorData, trigger)
                }
                AnalysisPanel("LUFS/Peak", modifier = Modifier.weight(1f)) {
                    LufsMeterCanvas(levelsData, trigger)
                }
            }
            MonitorMode.SCOPE_ONLY -> {
                AnalysisPanel("Oscilloscope (Wide View)", modifier = Modifier.weight(3.2f)) {
                    OscilloscopeCanvas(scopeData, trigger, AppState.scopeSpeedMultiplier)
                }
                AnalysisPanel("Levels", modifier = Modifier.weight(0.8f)) {
                    LufsMeterCanvas(levelsData, trigger)
                }
            }
            MonitorMode.VECTORSCOPE_ONLY -> {
                AnalysisPanel("Vectorscope (Wide Stereo Field)", modifier = Modifier.weight(3.2f)) {
                    VectorscopeCanvas(vectorData, trigger)
                }
                AnalysisPanel("Levels", modifier = Modifier.weight(0.8f)) {
                    LufsMeterCanvas(levelsData, trigger)
                }
            }
            MonitorMode.METERS_ONLY -> {
                AnalysisPanel("LUFS / True-Peak / RMS Precision Meters", modifier = Modifier.fillMaxWidth()) {
                    LufsMeterCanvas(levelsData, trigger)
                }
            }
            MonitorMode.MPEG_V_SPECTRUM -> {
                AnalysisPanel("MPEG-V Spatial Spectrum Analyzer (ISO 32-Band & Telemetry)", modifier = Modifier.fillMaxWidth()) {
                    MpegVSpectrumCanvas(scopeData, trigger)
                }
            }
            MonitorMode.PHASE_ONLY -> {
                AnalysisPanel("Stereo Phase Correlation & Balance Meter", modifier = Modifier.fillMaxWidth()) {
                    PhaseMeterCanvas(vectorData, trigger)
                }
            }
            MonitorMode.TONAL_BALANCE_X -> {
                AnalysisPanel("Tonal Balance X (Mastering Reference Analyzer)", modifier = Modifier.fillMaxWidth()) {
                    TonalBalanceXVisualizer(
                        trigger = trigger,
                        isExpanded = isMaximized,
                        onToggleExpand = onToggleMaximize
                    )
                }
            }
            MonitorMode.WAVEFORM_PRO -> {
                AnalysisPanel("Master Waveform Detail Pro (Precision Navigation)", modifier = Modifier.fillMaxWidth()) {
                    IsolatedWaveformDetailHost(
                        progressProvider = progressProvider ?: { playbackProgress },
                        isPlaying = isPlaying,
                        onSeek = onSeek,
                        onPlayPause = onPlayPause,
                        onOpenAudioPicker = onOpenAudioPicker,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
fun AnalysisPanel(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                  visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
    val panelShape = RoundedCornerShape(if (isPixel) 0.dp else 14.dp)
    val isAero = !isWhiteStudio && (
        visualTheme == com.example.ui.theme.AppVisualTheme.AERO_GLASS ||
        visualTheme == com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC ||
        AppState.bgUri != null
    )
    if (isAero) {
        com.example.ui.theme.AeroGlassCard(
            modifier = modifier
                .fillMaxHeight()
                .padding(2.dp),
            shape = panelShape,
            blurRadius = 16.dp,
            tint = Color(0x35141D2A),
            elevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            ) {
                Text(title, color = White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(2.dp))
                Box(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxHeight()
                .clip(panelShape)
                .background(if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else MediumGray)
                .then(
                    if (isWhiteStudio) Modifier.border(1.dp, com.example.ui.theme.WhiteStudioBorder, panelShape) else Modifier
                )
                .padding(6.dp)
        ) {
            Text(
                title,
                color = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else White,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(modifier = Modifier.fillMaxSize()) {
                content()
            }
        }
    }
}

@Composable
fun OscilloscopeCanvas(scopeData: FloatArray, trigger: Int, speedMultiplier: Float = 1.0f) {
    val path = remember { Path() }
    val waveColor = AppState.invertedAccentColor
    
    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val halfHeight = height * 0.5f

        path.reset()
        if (trigger >= 0) {
            val count = 512
            val step = width / (count - 1).toFloat()
            for (i in 0 until count) {
                val sampleIdx = ((i * speedMultiplier).toInt() % count).coerceIn(0, count - 1)
                val x = i * step
                val y = halfHeight - (scopeData[sampleIdx] * halfHeight).coerceIn(-halfHeight, halfHeight)
                if (i == 0) path.moveTo(x, y)
                else path.lineTo(x, y)
            }
        }
        drawPath(path, color = waveColor, style = Stroke(width = 2f, join = StrokeJoin.Round))
    }
}

@Composable
fun VectorscopeCanvas(vectorData: FloatArray, trigger: Int) {
    val points = remember { mutableListOf<Offset>().apply { repeat(256) { add(Offset.Zero) } } }
    val gridColor = if (AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO) {
        com.example.ui.theme.WhiteStudioBorder
    } else {
        DarkGray
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = Math.min(cx, cy)

        drawCircle(gridColor, r, style = Stroke(1f))
        drawLine(gridColor, Offset(cx, cy - r), Offset(cx, cy + r))
        drawLine(gridColor, Offset(cx - r, cy), Offset(cx + r, cy))

        if (trigger >= 0) {
            for (i in 0 until 256) {
                val left = vectorData[i * 2]
                val right = vectorData[i * 2 + 1]

                // M/S rotation mapping for standard Lissajous (L/R)
                val mid = (left + right) * 0.7071f
                val side = (left - right) * 0.7071f

                val px = cx + side * r
                val py = cy - mid * r
                points[i] = Offset(px, py)
            }
            drawPoints(
                points = points,
                pointMode = PointMode.Points,
                color = EmeraldGreen,
                strokeWidth = 2.5f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun LufsMeterCanvas(levelsData: FloatArray, trigger: Int) {
    val _t = trigger
    val isWhiteStudio = AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val normalTextColor = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else White
    val safeGreen = if (isWhiteStudio) Color(0xFF047857) else EmeraldGreen

    // Calculate DB with fast bounds
    val minDb = -60f
    fun toDb(linear: Float): Float = if (linear > 0.00001f) (20f * Math.log10(linear.toDouble())).toFloat() else minDb

    val peakL = toDb(levelsData[0])
    val peakR = toDb(levelsData[1])
    val lufsL = toDb(levelsData[2])
    val lufsR = toDb(levelsData[3])
    val lufsM = (lufsL + lufsR) * 0.5f

    val isClipping = peakL >= 0f || peakR >= 0f

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BarMeter(lufsL, peakL >= 0f)
            BarMeter(lufsR, peakR >= 0f)
        }
        Column {
            Readout("PK L:", String.format(java.util.Locale.US, "%.1f", peakL), if (peakL >= 0f) Color.Red else safeGreen)
            Readout("PK R:", String.format(java.util.Locale.US, "%.1f", peakR), if (peakR >= 0f) Color.Red else safeGreen)
            Readout("LUFS:", String.format(java.util.Locale.US, "%.1f", lufsM), if (isClipping) Color.Red else normalTextColor)
        }
    }
}

@Composable
fun Readout(label: String, value: String, valueColor: Color) {
    val isWhiteStudio = AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextSecondary else LightGray, fontSize = 7.sp)
        Text(value, color = valueColor, fontSize = 7.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BarMeter(levelDb: Float, isClipping: Boolean = false) {
    val isWhiteStudio = AppState.currentVisualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val trackBg = if (isWhiteStudio) Color(0xFFE2E8F0) else DarkGray
    val showClip = isClipping || levelDb >= 0f

    Spacer(
        modifier = Modifier
            .fillMaxHeight()
            .width(12.dp)
            .drawWithCache {
                val width = size.width
                val height = size.height
                val minDb = -60f
                val maxDb = 6f
                val clampedDb = Math.max(minDb, Math.min(maxDb, levelDb))
                val fillRatio = (clampedDb - minDb) / (maxDb - minDb)
                val fillHeight = height * fillRatio
                val topColor = if (showClip) Color.Red else EmeraldGreen
                val meterBrush = Brush.verticalGradient(
                    0.0f to topColor,
                    0.15f to (if (isClipping) Color.Red else EmeraldGreen),
                    1.0f to EmeraldGreen,
                    startY = 0f,
                    endY = height.coerceAtLeast(1f)
                )
                onDrawBehind {
                    drawRect(trackBg, size = size)
                    drawRect(
                        brush = meterBrush,
                        topLeft = Offset(0f, height - fillHeight),
                        size = androidx.compose.ui.geometry.Size(width, fillHeight)
                    )
                }
            }
    )
}

@Composable
private fun IsolatedWaveformDetailHost(
    progressProvider: () -> Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    onPlayPause: () -> Unit,
    onOpenAudioPicker: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    com.example.ui.components.MasterWaveformDetailPro(
        progress = progressProvider(),
        isPlaying = isPlaying,
        onSeek = onSeek,
        onPlayPause = onPlayPause,
        onOpenAudioPicker = onOpenAudioPicker,
        modifier = modifier
    )
}

@Composable
private fun IsolatedCharcoalProgressBarHost(
    progressProvider: () -> Float,
    onSeek: (Float) -> Unit,
    height: androidx.compose.ui.unit.Dp,
    activeColor: Color,
    trackGrooveColor: Color
) {
    CharcoalBrushedMetalProgressBar(
        progress = progressProvider(),
        onSeek = onSeek,
        height = height,
        activeColor = activeColor,
        trackGrooveColor = trackGrooveColor
    )
}

@Composable
private fun IsolatedMixerViewHost(
    context: Context,
    tracks: androidx.compose.runtime.snapshots.SnapshotStateList<MixerTrackState>,
    isPlaying: Boolean,
    progressProvider: () -> Float,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    onRenderDspEditor: @Composable (module: DspModuleState, onBypassToggle: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    MixerView(
        context = context,
        tracks = tracks,
        isPlaying = isPlaying,
        playbackProgress = progressProvider(),
        onPlayPause = onPlayPause,
        onSeek = onSeek,
        onRenderDspEditor = onRenderDspEditor,
        modifier = modifier
    )
}

@Composable
fun BottomPlayBar(
    isPlaying: Boolean,
    progress: Float = 0f,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    globalBypass: Boolean = false,
    onGlobalBypassChange: (Boolean) -> Unit = {},
    onOpenAudioPicker: (() -> Unit)? = null,
    progressProvider: (() -> Float)? = null
) {
    var showWaveformDetail by remember { mutableStateOf(false) }
    val visualTheme = AppState.currentVisualTheme
    val isWhiteStudio = visualTheme == com.example.ui.theme.AppVisualTheme.WHITE_STUDIO
    val isPixel = visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT ||
                  visualTheme == com.example.ui.theme.AppVisualTheme.PIXEL_16BIT_LITE
    val isAero = !isWhiteStudio && (
        visualTheme == com.example.ui.theme.AppVisualTheme.AERO_GLASS ||
        visualTheme == com.example.ui.theme.AppVisualTheme.IOS6_SKEUOMORPHIC ||
        AppState.bgUri != null
    )
    val barButtonBg = if (isWhiteStudio) Color(0xFFF1F5F9) else Color(0xFF181B22)
    val barButtonBorder = if (isWhiteStudio) com.example.ui.theme.WhiteStudioBorder else Color(0xFF475569)
    val barIconTint = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextPrimary else White
    val barSecondaryIconTint = if (isWhiteStudio) com.example.ui.theme.WhiteStudioTextSecondary else LightGray
    val trackGroove = if (isWhiteStudio) Color(0xFFE2E8F0) else Color(0xFF090A0D)
    val barShape = if (isPixel) RoundedCornerShape(0.dp) else RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)

    val barContent = @Composable {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            // Expandable Master Waveform Detail Pro Navigation Ribbon
            androidx.compose.animation.AnimatedVisibility(
                visible = showWaveformDetail,
                enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
            ) {
                IsolatedWaveformDetailHost(
                    progressProvider = progressProvider ?: { progress },
                    isPlaying = isPlaying,
                    onSeek = onSeek,
                    onPlayPause = onPlayPause,
                    onOpenAudioPicker = onOpenAudioPicker,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Play / Pause Tactile Button with subtle brushed chrome ring & icon
                Surface(
                    onClick = onPlayPause,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = if (isPlaying) AppState.invertedAccentColor.copy(alpha = 0.2f) else barButtonBg,
                    border = BorderStroke(
                        1.dp,
                        if (isPlaying) AppState.invertedAccentColor else barButtonBorder
                    ),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = if (isPlaying) AppState.invertedAccentColor else barIconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Toggle Waveform Detail Pro Ribbon Button
                Surface(
                    onClick = { showWaveformDetail = !showWaveformDetail },
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = if (showWaveformDetail) AppState.invertedAccentColor.copy(alpha = 0.2f) else barButtonBg,
                    border = BorderStroke(
                        1.dp,
                        if (showWaveformDetail) AppState.invertedAccentColor else barButtonBorder
                    ),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "Waveform Detail Pro",
                            tint = if (showWaveformDetail) AppState.invertedAccentColor else barSecondaryIconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Brushed Metal Progress Bar
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                ) {
                    IsolatedCharcoalProgressBarHost(
                        progressProvider = progressProvider ?: { progress },
                        onSeek = onSeek,
                        height = 36.dp,
                        activeColor = AppState.invertedAccentColor,
                        trackGrooveColor = trackGroove
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Bypass Switch with Mini LED Tag
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 2.dp)
                ) {
                    Switch(
                        checked = globalBypass,
                        onCheckedChange = onGlobalBypassChange,
                        modifier = Modifier.scale(0.72f),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFFEF4444),
                            checkedTrackColor = Color(0xFFEF4444).copy(alpha = 0.45f),
                            uncheckedThumbColor = Color(0xFF64748B),
                            uncheckedTrackColor = if (isWhiteStudio) Color(0xFFCBD5E1) else Color(0xFF1E293B)
                        )
                    )
                }
            }
        }
    }

    if (isAero) {
        com.example.ui.theme.AeroGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = barShape,
            blurRadius = 18.dp,
            tint = Color(0x35101622),
            border = BorderStroke(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color(0x60FFFFFF), Color(0x15FFFFFF), Color(0x40000000))
                )
            )
        ) {
            barContent()
        }
    } else {
        Surface(
            color = if (isWhiteStudio) com.example.ui.theme.WhiteStudioCard else Color(0xFF0C0E12),
            shape = barShape,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, if (isWhiteStudio) com.example.ui.theme.WhiteStudioBorder else Color(0xFF222630))
        ) {
            barContent()
        }
    }
}

private val colorExtractionCache = android.util.LruCache<String, androidx.compose.ui.graphics.Color>(64)

fun extractColorFromUri(context: android.content.Context, uri: android.net.Uri, onColorExtracted: (androidx.compose.ui.graphics.Color) -> Unit) {
    val key = uri.toString()
    colorExtractionCache.get(key)?.let { cachedColor ->
        onColorExtracted(cachedColor)
        return
    }

    com.example.audio.AudioRenderManager.applicationScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        var bitmap: android.graphics.Bitmap? = null
        var softwareBitmap: android.graphics.Bitmap? = null
        try {
            val type = context.contentResolver.getType(uri) ?: ""
            val uriStr = uri.toString().lowercase()
            
            // If it's a video file, retrieve representative frame using MediaMetadataRetriever
            if (type.startsWith("video/") || uriStr.endsWith(".mp4") || uriStr.endsWith(".mkv") || uriStr.endsWith(".webm") || uriStr.endsWith(".3gp") || uriStr.endsWith(".mov")) {
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    bitmap = retriever.getFrameAtTime(1000000, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                } catch (_: Exception) {
                } finally {
                    try { retriever.release() } catch (_: Exception) {}
                }
            }

            // If image or GIF, or if video retriever failed
            if (bitmap == null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    try {
                        bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                            decoder.setTargetSampleSize(8) // scale down for instant speed
                        }
                    } catch (_: Exception) {
                        context.contentResolver.openInputStream(uri)?.use { 
                            val options = BitmapFactory.Options().apply { inSampleSize = 8 }
                            bitmap = BitmapFactory.decodeStream(it, null, options) 
                        }
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { 
                        val options = BitmapFactory.Options().apply { inSampleSize = 8 }
                        bitmap = BitmapFactory.decodeStream(it, null, options) 
                    }
                }
            }

            bitmap?.let { b ->
                softwareBitmap = if (b.config != android.graphics.Bitmap.Config.ARGB_8888) {
                    b.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                } else {
                    b
                }
                val palette = Palette.from(softwareBitmap!!).generate()
                val dominantInt = palette.getVibrantColor(
                    palette.getDominantColor(
                        palette.getLightVibrantColor(
                            palette.getMutedColor(0xFF38BDF8.toInt())
                        )
                    )
                )
                val color = androidx.compose.ui.graphics.Color(dominantInt)
                colorExtractionCache.put(key, color)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onColorExtracted(color)
                }
            }
        } catch (_: Exception) {
        } finally {
            if (softwareBitmap != null && softwareBitmap !== bitmap) {
                try { softwareBitmap?.recycle() } catch (_: Throwable) {}
            }
            try { bitmap?.recycle() } catch (_: Throwable) {}
        }
    }
}


@Composable
fun ScriptModuleUI(module: DspModuleState, onCodeChange: (String) -> Unit, onSliderChange: (Int, Float) -> Unit) {
    var showEditor by remember { mutableStateOf(false) }
    
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("EEL2 / JSFX Processor", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { showEditor = true }, colors = ButtonDefaults.buttonColors(containerColor = AppState.themeColor)) {
                Icon(Icons.Default.Code, contentDescription = null, tint = DarkGray)
                Spacer(Modifier.width(8.dp))
                Text("Edit Script", color = DarkGray, fontWeight = FontWeight.Bold)
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        if (module.parsedSliders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No sliders defined in script header.\nUse @slider or slider1:0<0,1>Name", color = LightGray, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(module.parsedSliders) { slider ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(slider.name, color = White)
                            Text(String.format("%.2f", slider.current), color = AppState.themeColor)
                        }
                        Slider(
                            value = slider.current,
                            onValueChange = { onSliderChange(slider.id, it) },
                            valueRange = slider.minValue..slider.maxValue,
                            colors = SliderDefaults.colors(
                                thumbColor = AppState.themeColor,
                                activeTrackColor = AppState.themeColor,
                                inactiveTrackColor = DarkGray
                            )
                        )
                    }
                }
            }
        }
    }
    
    if (showEditor) {
        var tempCode by remember { mutableStateOf(module.scriptCode) }
        AlertDialog(
            onDismissRequest = { showEditor = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxSize().padding(16.dp),
            containerColor = DarkGray,
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("EEL2 Editor", color = AppState.themeColor, fontWeight = FontWeight.Bold)
                    Row {
                        IconButton(onClick = { /* Undo */ }) { Text("↺", color = White, fontSize = 20.sp) }
                        IconButton(onClick = { /* Redo */ }) { Text("↻", color = White, fontSize = 20.sp) }
                        Button(onClick = { 
                            onCodeChange(tempCode)
                            // DspNative.compileEelScript(tempCode)
                            showEditor = false 
                        }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen)) {
                            Text("Compile & Run", color = DarkGray)
                        }
                    }
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxSize()) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = tempCode,
                        onValueChange = { tempCode = it },
                        modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black).padding(8.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(color = White, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(AppState.themeColor)
                    )
                    
                    // Shortcut Bar
                    LazyRow(modifier = Modifier.fillMaxWidth().background(MediumGray).padding(4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        val symbols = listOf("{", "}", "(", ")", "[", "]", "=", ";", "$", "#", "@")
                        items(symbols.size) { i ->
                            TextButton(onClick = { tempCode += symbols[i] }) {
                                Text(symbols[i], color = White, fontSize = 18.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                            }
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}


@Composable
fun ImagerControls(module: DspModuleState? = null) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val bypass = if (isClone) module!!.bypassed else AppState.imBypass
    val fLowMid = if (isClone) (module!!.params["freqLowMid"] ?: 0.3f) else AppState.imFreqLowMid
    val fMidHigh = if (isClone) (module!!.params["freqMidHigh"] ?: 0.6f) else AppState.imFreqMidHigh
    val monomaker = if (isClone) (module!!.params["monomaker"] ?: 0.0f) else AppState.imMonomaker
    val w0 = if (isClone) (module!!.params["w0"] ?: 0.5f) else AppState.imWidth[0]
    val w1 = if (isClone) (module!!.params["w1"] ?: 0.5f) else AppState.imWidth[1]
    val w2 = if (isClone) (module!!.params["w2"] ?: 0.5f) else AppState.imWidth[2]
    fun bandWidth(b: Int) = when (b) { 0 -> w0; 1 -> w1; else -> w2 }
    fun setBandWidth(b: Int, v: Float) {
        if (isClone) module!!.params["w$b"] = v else AppState.imWidth[b] = v
    }

    var selectedBand by remember(module?.instanceId) { mutableStateOf(1) } // 0=Low, 1=Mid, 2=High
    
    var correlation by remember(module?.instanceId) { mutableStateOf(1.0f) }
    
    LaunchedEffect(module?.instanceId, slotId) {
        while(true) {
            val nextCorr = DspNative.withInstance(6, slotId) { DspNative.getImagerCorrelation() }
            if (kotlin.math.abs(nextCorr - correlation) > 0.004f) {
                correlation = nextCorr
            }
            kotlinx.coroutines.delay(90L)
        }
    }
    
    LaunchedEffect(module?.instanceId, module?.paramVersion, bypass, fLowMid, fMidHigh, monomaker, w0, w1, w2) {
        val lmf = 20f * Math.pow(10.0, (fLowMid * 3.0)).toFloat() // 20 to 20000
        val mhf = 20f * Math.pow(10.0, (fMidHigh * 3.0)).toFloat()
        DspNative.withInstance(6, slotId) {
            DspNative.setImagerBypass(bypass)
            DspNative.setImagerCrossovers(lmf, mhf)
            DspNative.setImagerMonomaker(monomaker * 300f) // 0 to 300Hz
            DspNative.setImagerBandWidth(0, w0 * 2f)
            DspNative.setImagerBandWidth(1, w1 * 2f)
            DspNative.setImagerBandWidth(2, w2 * 2f)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Multiband Stereo Imager", color = AppState.themeColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        
        // 3-band Crossover Visualizer
        Canvas(modifier = Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(8.dp))) {
            val w = size.width
            val h = size.height
            drawRect(DarkGray, size = androidx.compose.ui.geometry.Size(w, h))
            
            val x1 = fLowMid * w
            val x2 = fMidHigh * w
            
            // Widths visualized as alpha overlay
            val aL = w0 * 0.4f + 0.1f
            val aM = w1 * 0.4f + 0.1f
            val aH = w2 * 0.4f + 0.1f
            
            drawRect(color = EmeraldGreen.copy(alpha = aL), topLeft = Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(x1, h))
            drawRect(color = Amber.copy(alpha = aM), topLeft = Offset(x1, 0f), size = androidx.compose.ui.geometry.Size(x2-x1, h))
            drawRect(color = AppState.themeColor.copy(alpha = aH), topLeft = Offset(x2, 0f), size = androidx.compose.ui.geometry.Size(w-x2, h))
            
            // Lines
            drawLine(White.copy(alpha = 0.5f), Offset(x1, 0f), Offset(x1, h), 2f)
            drawLine(White.copy(alpha = 0.5f), Offset(x2, 0f), Offset(x2, h), 2f)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Crossover and Monomaker sliders
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Freq L-M", color = White, fontSize = 10.sp)
                    Text("${String.format("%.0f", 20f * Math.pow(10.0, (fLowMid * 3.0)))} Hz", color = LightGray, fontSize = 10.sp)
                }
                TactileSlider(
                    value = fLowMid,
                    onValueChange = {
                        val v = Math.min(it, fMidHigh - 0.05f)
                        if (isClone) module!!.params["freqLowMid"] = v else AppState.imFreqLowMid = v
                    },
                    activeColor = EmeraldGreen,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Freq M-H", color = White, fontSize = 10.sp)
                    Text("${String.format("%.0f", 20f * Math.pow(10.0, (fMidHigh * 3.0)))} Hz", color = LightGray, fontSize = 10.sp)
                }
                TactileSlider(
                    value = fMidHigh,
                    onValueChange = {
                        val v = Math.max(it, fLowMid + 0.05f)
                        if (isClone) module!!.params["freqMidHigh"] = v else AppState.imFreqMidHigh = v
                    },
                    activeColor = AppState.themeColor,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        
        // Monomaker and Phase Meter
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Monomaker", color = White, fontSize = 10.sp)
                    Text(if (monomaker > 0.05f) "${String.format("%.0f", monomaker * 300f)} Hz" else "Off", color = if (monomaker > 0.05f) NeonRed else LightGray, fontSize = 10.sp)
                }
                TactileSlider(
                    value = monomaker,
                    onValueChange = {
                        if (isClone) module!!.params["monomaker"] = it else AppState.imMonomaker = it
                    },
                    activeColor = NeonRed,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            
            // Phase Correlation Meter
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Phase Correl.", color = White, fontSize = 10.sp)
                Spacer(modifier = Modifier.height(4.dp))
                val phaseBrush = remember {
                    Brush.horizontalGradient(
                        0.0f to Color.Red,
                        0.5f to Amber,
                        1.0f to EmeraldGreen
                    )
                }
                Canvas(modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
                    drawRect(DarkGray)
                    val w = size.width
                    val cx = w / 2f
                    val px = cx + (correlation * cx)
                    drawRect(phaseBrush)
                    drawLine(White, Offset(px, 0f), Offset(px, size.height), 3f)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("-1", color = Color.Red, fontSize = 8.sp)
                    Text("0", color = Amber, fontSize = 8.sp)
                    Text("+1", color = EmeraldGreen, fontSize = 8.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        
        // Band Selector
        TabRow(selectedTabIndex = selectedBand, containerColor = Color.Transparent, contentColor = AppState.themeColor) {
            Tab(selected = selectedBand == 0, onClick = { selectedBand = 0 }) { Text("LOW", color = if (selectedBand == 0) EmeraldGreen else LightGray, modifier = Modifier.padding(8.dp)) }
            Tab(selected = selectedBand == 1, onClick = { selectedBand = 1 }) { Text("MID", color = if (selectedBand == 1) Amber else LightGray, modifier = Modifier.padding(8.dp)) }
            Tab(selected = selectedBand == 2, onClick = { selectedBand = 2 }) { Text("HIGH", color = if (selectedBand == 2) AppState.themeColor else LightGray, modifier = Modifier.padding(8.dp)) }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Width: ${String.format("%.0f", bandWidth(selectedBand) * 200f)}%", color = White, fontSize = 12.sp, modifier = Modifier.weight(0.3f))
            TactileSlider(
                value = bandWidth(selectedBand),
                onValueChange = { setBandWidth(selectedBand, it) },
                activeColor = AppState.themeColor,
                defaultValue = 0.5f,
                modifier = Modifier.weight(0.7f)
            )
        }
    }
}

@Composable
fun FftXControls(module: DspModuleState? = null) {
    GullfossSpectralEqScreen(module = module)
}

// ==================================================================================
// 8. MULTIBAND DYNAMICS (FabFilter Pro-MB Style 3-Band Dynamics Processor)
// ==================================================================================

@Composable
fun MbDynamicsSettingsDialog(module: DspModuleState? = null, onDismiss: () -> Unit) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val phaseMode = if (isClone) (module!!.params["phaseMode"]?.toInt() ?: 0) else AppState.mbDynPhaseMode
    val lookaheadEnabled = if (isClone) ((module!!.params["lookaheadEnabled"] ?: 1f) > 0.5f) else AppState.mbDynLookaheadEnabled
    val lookaheadMs = if (isClone) (module!!.params["lookaheadMs"] ?: 2.5f) else AppState.mbDynLookaheadMs
    val stereoLink = if (isClone) (module!!.params["stereoLink"] ?: 100f) else AppState.mbDynStereoLink

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = null,
                    tint = AppState.invertedAccentColor,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("MB Dynamics Engine", color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Configurações Avançadas & Fase", color = LightGray, fontSize = 11.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Phase Mode (Min Phase vs Linear Phase)
                Surface(
                    color = MediumGray.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Crossover Phase Mode", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Surface(
                                color = AppState.invertedAccentColor.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    if (phaseMode == 0) "Min-Phase (LR4)" else "Linear Phase",
                                    color = AppState.invertedAccentColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Min-Phase usa filtros Linkwitz-Riley 4ª ordem sem latência. Linear Phase neutraliza rotações de fase para masterização transparente.",
                            color = LightGray,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = phaseMode == 0,
                                onClick = {
                                    if (isClone) module!!.params["phaseMode"] = 0f else AppState.mbDynPhaseMode = 0
                                    DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsPhaseMode(0) }
                                    PresetManager.markModified()
                                },
                                label = { Text("Min Phase (LR4)") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = phaseMode == 1,
                                onClick = {
                                    if (isClone) module!!.params["phaseMode"] = 1f else AppState.mbDynPhaseMode = 1
                                    DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsPhaseMode(1) }
                                    PresetManager.markModified()
                                },
                                label = { Text("Linear Phase") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Lookahead Engine
                Surface(
                    color = MediumGray.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Lookahead Engine", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("Antecipação de transientes rápidos", color = LightGray, fontSize = 10.sp)
                            }
                            Switch(
                                checked = lookaheadEnabled,
                                onCheckedChange = {
                                    if (isClone) module!!.params["lookaheadEnabled"] = if (it) 1f else 0f else AppState.mbDynLookaheadEnabled = it
                                    DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsLookahead(lookaheadMs, it) }
                                    PresetManager.markModified()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AppState.invertedAccentColor,
                                    checkedTrackColor = AppState.themeColor.copy(alpha = 0.5f)
                                )
                            )
                        }
                        if (lookaheadEnabled) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Lookahead Time", color = LightGray, fontSize = 12.sp)
                                Text(
                                    String.format("%.1f ms", lookaheadMs),
                                    color = AppState.invertedAccentColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TactileSlider(
                                value = lookaheadMs,
                                onValueChange = {
                                    if (isClone) module!!.params["lookaheadMs"] = it else AppState.mbDynLookaheadMs = it
                                    DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsLookahead(it, lookaheadEnabled) }
                                    PresetManager.markModified()
                                },
                                valueRange = 0.0f..15.0f,
                                activeColor = AppState.themeColor,
                                defaultValue = 0.0f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Stereo Linking
                Surface(
                    color = MediumGray.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Stereo Link", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("0% = Dual Mono, 100% = Full Linked", color = LightGray, fontSize = 10.sp)
                            }
                            Text(
                                "${stereoLink.toInt()}%",
                                color = AppState.invertedAccentColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TactileSlider(
                            value = stereoLink,
                            onValueChange = {
                                if (isClone) module!!.params["stereoLink"] = it else AppState.mbDynStereoLink = it
                                DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsStereoLink(it / 100.0f) }
                                PresetManager.markModified()
                            },
                            valueRange = 0.0f..100.0f,
                            activeColor = AppState.themeColor,
                            defaultValue = 100.0f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AppState.themeColor)
            ) {
                Text("OK", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = DarkGray
    )
}

@Composable
fun MBDynamicsControls(
    module: DspModuleState? = null,
    onOpenSettings: () -> Unit = {}
) {
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null

    val defaultAttacks = floatArrayOf(20f, 15f, 10f)
    val defaultReleases = floatArrayOf(100f, 80f, 60f)

    fun getLowMid() = if (isClone) (module!!.params["freqLowMid"] ?: 250f) else AppState.mbDynFreqLowMid
    fun setLowMid(v: Float) { if (isClone) module!!.params["freqLowMid"] = v else AppState.mbDynFreqLowMid = v }
    fun getMidHigh() = if (isClone) (module!!.params["freqMidHigh"] ?: 3000f) else AppState.mbDynFreqMidHigh
    fun setMidHigh(v: Float) { if (isClone) module!!.params["freqMidHigh"] = v else AppState.mbDynFreqMidHigh = v }

    fun getMode(b: Int) = if (isClone) (module!!.params["m$b"]?.toInt() ?: 0) else AppState.mbDynModes[b]
    fun setMode(b: Int, v: Int) { if (isClone) module!!.params["m$b"] = v.toFloat() else AppState.mbDynModes[b] = v }
    fun getThresh(b: Int) = if (isClone) (module!!.params["th$b"] ?: 0f) else AppState.mbDynThresholds[b]
    fun setThresh(b: Int, v: Float) { if (isClone) module!!.params["th$b"] = v else AppState.mbDynThresholds[b] = v }
    fun getRatio(b: Int) = if (isClone) (module!!.params["r$b"] ?: 2.0f) else AppState.mbDynRatios[b]
    fun setRatio(b: Int, v: Float) { if (isClone) module!!.params["r$b"] = v else AppState.mbDynRatios[b] = v }
    fun getRange(b: Int) = if (isClone) (module!!.params["rg$b"] ?: -12f) else AppState.mbDynRanges[b]
    fun setRange(b: Int, v: Float) { if (isClone) module!!.params["rg$b"] = v else AppState.mbDynRanges[b] = v }
    fun getAttack(b: Int) = if (isClone) (module!!.params["a$b"] ?: defaultAttacks[b]) else AppState.mbDynAttacks[b]
    fun setAttack(b: Int, v: Float) { if (isClone) module!!.params["a$b"] = v else AppState.mbDynAttacks[b] = v }
    fun getRelease(b: Int) = if (isClone) (module!!.params["rl$b"] ?: defaultReleases[b]) else AppState.mbDynReleases[b]
    fun setRelease(b: Int, v: Float) { if (isClone) module!!.params["rl$b"] = v else AppState.mbDynReleases[b] = v }
    fun getGain(b: Int) = if (isClone) (module!!.params["g$b"] ?: 0f) else AppState.mbDynGains[b]
    fun setGain(b: Int, v: Float) { if (isClone) module!!.params["g$b"] = v else AppState.mbDynGains[b] = v }
    fun getKnee(b: Int) = if (isClone) (module!!.params["k$b"] ?: 4f) else AppState.mbDynKnees[b]
    fun setKnee(b: Int, v: Float) { if (isClone) module!!.params["k$b"] = v else AppState.mbDynKnees[b] = v }
    fun getBypass(b: Int) = if (isClone) ((module!!.params["bp$b"] ?: 0f) > 0.5f) else AppState.mbDynBypasses[b]
    fun setBypass(b: Int, v: Boolean) { if (isClone) module!!.params["bp$b"] = if (v) 1f else 0f else AppState.mbDynBypasses[b] = v }
    fun getSolo(b: Int) = if (isClone) ((module!!.params["sl$b"] ?: 0f) > 0.5f) else AppState.mbDynSolos[b]
    fun setSolo(b: Int, v: Boolean) { if (isClone) module!!.params["sl$b"] = if (v) 1f else 0f else AppState.mbDynSolos[b] = v }
    fun getMute(b: Int) = if (isClone) ((module!!.params["mt$b"] ?: 0f) > 0.5f) else AppState.mbDynMutes[b]
    fun setMute(b: Int, v: Boolean) { if (isClone) module!!.params["mt$b"] = if (v) 1f else 0f else AppState.mbDynMutes[b] = v }
    fun getAutoMakeup(b: Int) = if (isClone) ((module!!.params["am$b"] ?: 1f) > 0.5f) else AppState.mbDynAutoMakeups[b]
    fun setAutoMakeup(b: Int, v: Boolean) { if (isClone) module!!.params["am$b"] = if (v) 1f else 0f else AppState.mbDynAutoMakeups[b] = v }

    var selectedBand by remember(module?.instanceId) { mutableIntStateOf(1) } // 0=Low, 1=Mid, 2=High
    val telemetry = remember(module?.instanceId) { FloatArray(6) } // [0..2] = GR dB, [3..5] = Env Lin
    var gr0 by remember(module?.instanceId) { mutableFloatStateOf(0f) }
    var gr1 by remember(module?.instanceId) { mutableFloatStateOf(0f) }
    var gr2 by remember(module?.instanceId) { mutableFloatStateOf(0f) }

    // Sync clone or preset-applied state into native instance
    LaunchedEffect(module?.instanceId, module?.paramVersion, slotId) {
        if (isClone) {
            DspNative.withInstance(8, slotId) {
                DspNative.setMBDynamicsBypass(module!!.bypassed)
                DspNative.setMBDynamicsCrossoverLowMid(getLowMid())
                DspNative.setMBDynamicsCrossoverMidHigh(getMidHigh())
                DspNative.setMBDynamicsPhaseMode(module!!.params["phaseMode"]?.toInt() ?: 0)
                DspNative.setMBDynamicsLookahead(
                    module!!.params["lookaheadMs"] ?: 2.5f,
                    (module!!.params["lookaheadEnabled"] ?: 1f) > 0.5f
                )
                DspNative.setMBDynamicsStereoLink((module!!.params["stereoLink"] ?: 100f) / 100.0f)
                for (b in 0..2) {
                    DspNative.setMBDynamicsBandMode(b, getMode(b))
                    DspNative.setMBDynamicsBandThreshold(b, getThresh(b))
                    DspNative.setMBDynamicsBandRatio(b, getRatio(b))
                    DspNative.setMBDynamicsBandRange(b, getRange(b))
                    DspNative.setMBDynamicsBandAttack(b, getAttack(b))
                    DspNative.setMBDynamicsBandRelease(b, getRelease(b))
                    DspNative.setMBDynamicsBandGain(b, getGain(b))
                    DspNative.setMBDynamicsBandKnee(b, getKnee(b))
                    DspNative.setMBDynamicsBandBypass(b, getBypass(b))
                    DspNative.setMBDynamicsBandSolo(b, getSolo(b))
                    DspNative.setMBDynamicsBandMute(b, getMute(b))
                    DspNative.setMBDynamicsAutoMakeup(b, getAutoMakeup(b))
                }
            }
        }
    }

    // Live Telemetry Polling (gated on playback so idle stops spinning)
    LaunchedEffect(module?.instanceId, slotId, AppState.isAudioPlaying) {
        if (!AppState.isAudioPlaying) {
            while (kotlin.math.abs(gr0) > 0.05f || kotlin.math.abs(gr1) > 0.05f || kotlin.math.abs(gr2) > 0.05f) {
                gr0 *= 0.72f; gr1 *= 0.72f; gr2 *= 0.72f
                kotlinx.coroutines.delay(33)
            }
            gr0 = 0f; gr1 = 0f; gr2 = 0f
            return@LaunchedEffect
        }
        while (true) {
            DspNative.withInstance(8, slotId) {
                DspNative.getMBDynamicsTelemetry(telemetry)
            }
            gr0 = telemetry[0]
            gr1 = telemetry[1]
            gr2 = telemetry[2]
            kotlinx.coroutines.delay(33)
        }
    }

    val lowMid = getLowMid()
    val midHigh = getMidHigh()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // =================================================================
        // FABFILTER PRO-MB STYLE VISUAL RESPONSE & CROSSOVER EDITOR (CANVAS)
        // =================================================================
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1117)),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val canvasWidth = constraints.maxWidth.toFloat()
                val canvasHeight = constraints.maxHeight.toFloat()
                val logMin = kotlin.math.log10(20.0)
                val logMax = kotlin.math.log10(20000.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(module?.instanceId, selectedBand) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val touchX = change.position.x.coerceIn(0f, canvasWidth)
                                val touchY = change.position.y.coerceIn(0f, canvasHeight)

                                val curLowMid = getLowMid()
                                val curMidHigh = getMidHigh()
                                val lowMidX = (((kotlin.math.log10(curLowMid.toDouble()) - logMin) / (logMax - logMin)) * canvasWidth).toFloat()
                                val midHighX = (((kotlin.math.log10(curMidHigh.toDouble()) - logMin) / (logMax - logMin)) * canvasWidth).toFloat()

                                val distLowMid = kotlin.math.abs(touchX - lowMidX)
                                val distMidHigh = kotlin.math.abs(touchX - midHighX)

                                // Dragging crossover handles with liberated frequencies
                                if (distLowMid < 40f && distLowMid <= distMidHigh) {
                                    val norm = (touchX / canvasWidth).toDouble().coerceIn(0.001, 0.999)
                                    val newFreq = Math.pow(10.0, logMin + norm * (logMax - logMin)).toFloat().coerceIn(20f, (curMidHigh - 1f).coerceAtLeast(20f))
                                    setLowMid(newFreq)
                                    DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsCrossoverLowMid(newFreq) }
                                    PresetManager.markModified()
                                } else if (distMidHigh < 40f) {
                                    val norm = (touchX / canvasWidth).toDouble().coerceIn(0.001, 0.999)
                                    val newFreq = Math.pow(10.0, logMin + norm * (logMax - logMin)).toFloat().coerceIn((curLowMid + 1f).coerceAtMost(20000f), 20000f)
                                    setMidHigh(newFreq)
                                    DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsCrossoverMidHigh(newFreq) }
                                    PresetManager.markModified()
                                } else {
                                    // Vertical drag to change active band threshold
                                    val threshNorm = 1.0f - (touchY / canvasHeight)
                                    val newThresh = (-60f + threshNorm * 60f).coerceIn(-60f, 0f)
                                    setThresh(selectedBand, newThresh)
                                    DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandThreshold(selectedBand, newThresh) }
                                    PresetManager.markModified()
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height

                    // 1. Draw dB & Frequency Grid Lines
                    val gridDb = listOf(6f, 0f, -12f, -24f, -36f)
                    gridDb.forEach { db ->
                        val y = h * (1.0f - ((db + 36f) / 48f))
                        if (y in 0f..h) {
                            drawLine(
                                color = if (db == 0f) White.copy(alpha = 0.25f) else MediumGray.copy(alpha = 0.2f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = if (db == 0f) 1.5f else 1f
                            )
                        }
                    }

                    val gridFreqs = listOf(50.0, 100.0, 500.0, 1000.0, 5000.0, 10000.0)
                    gridFreqs.forEach { f ->
                        val x = (((kotlin.math.log10(f) - logMin) / (logMax - logMin)) * w).toFloat()
                        drawLine(
                            color = MediumGray.copy(alpha = 0.2f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 1f
                        )
                    }

                    // 2. Calculate Crossover X positions
                    val lowNorm = ((kotlin.math.log10(lowMid.toDouble()) - logMin) / (logMax - logMin)).coerceIn(0.0, 1.0)
                    val highNorm = ((kotlin.math.log10(midHigh.toDouble()) - logMin) / (logMax - logMin)).coerceIn(0.0, 1.0)
                    val x1 = (lowNorm * w).toFloat()
                    val x2 = (highNorm * w).toFloat()

                    // 3. Shaded Band Regions (use solid alpha tints instead of allocating 3 verticalGradient Brushes per frame)
                    val lowColor = if (selectedBand == 0) Color(0xFF38BDF8) else Color(0xFF0284C7)
                    val lowAlpha = if (getBypass(0)) 0.05f else if (selectedBand == 0) 0.16f else 0.08f
                    drawRect(
                        color = lowColor.copy(alpha = lowAlpha),
                        topLeft = Offset(0f, 0f),
                        size = androidx.compose.ui.geometry.Size(x1, h)
                    )

                    val midColor = if (selectedBand == 1) Color(0xFFF59E0B) else Color(0xFFD97706)
                    val midAlpha = if (getBypass(1)) 0.05f else if (selectedBand == 1) 0.16f else 0.08f
                    drawRect(
                        color = midColor.copy(alpha = midAlpha),
                        topLeft = Offset(x1, 0f),
                        size = androidx.compose.ui.geometry.Size(x2 - x1, h)
                    )

                    val highColor = if (selectedBand == 2) AppState.themeColor else Color(0xFF818CF8)
                    val highAlpha = if (getBypass(2)) 0.05f else if (selectedBand == 2) 0.16f else 0.08f
                    drawRect(
                        color = highColor.copy(alpha = highAlpha),
                        topLeft = Offset(x2, 0f),
                        size = androidx.compose.ui.geometry.Size(w - x2, h)
                    )

                    // 4. Dynamic Gain Reduction Waves / Curves per band
                    val zeroY = h * (1.0f - ((0f + 36f) / 48f))
                    val grValues = listOf(gr0, gr1, gr2)
                    val bandBounds = listOf(Pair(0f, x1), Pair(x1, x2), Pair(x2, w))

                    for (b in 0..2) {
                        val grDb = grValues[b]
                        val (bxStart, bxEnd) = bandBounds[b]
                        val grY = h * (1.0f - (((0f + grDb) + 36f) / 48f))
                        val bandColor = if (b == 0) lowColor else if (b == 1) midColor else highColor

                        if (kotlin.math.abs(grDb) > 0.1f && !getBypass(b)) {
                            drawRect(
                                color = bandColor.copy(alpha = 0.35f),
                                topLeft = Offset(bxStart, kotlin.math.min(zeroY, grY)),
                                size = androidx.compose.ui.geometry.Size(
                                    bxEnd - bxStart,
                                    kotlin.math.max(2f, kotlin.math.abs(grY - zeroY))
                                )
                            )
                        }

                        // Draw Threshold Bar for Active Band
                        if (b == selectedBand) {
                            val thDb = getThresh(b)
                            val thY = h * (1.0f - ((thDb + 60f) / 60f))
                            drawLine(
                                color = AppState.invertedAccentColor,
                                start = Offset(bxStart, thY),
                                end = Offset(bxEnd, thY),
                                strokeWidth = 2.5f
                            )
                            drawCircle(
                                color = AppState.invertedAccentColor,
                                radius = 5f,
                                center = Offset((bxStart + bxEnd) / 2f, thY)
                            )
                        }
                    }

                    // 5. Vertical Crossover Separators & Drag Handles
                    // Crossover 1 (Low-Mid)
                    drawLine(
                        color = White.copy(alpha = 0.8f),
                        start = Offset(x1, 0f),
                        end = Offset(x1, h),
                        strokeWidth = 2f
                    )
                    drawCircle(
                        color = White,
                        radius = 6f,
                        center = Offset(x1, h * 0.3f)
                    )

                    // Crossover 2 (Mid-High)
                    drawLine(
                        color = White.copy(alpha = 0.8f),
                        start = Offset(x2, 0f),
                        end = Offset(x2, h),
                        strokeWidth = 2f
                    )
                    drawCircle(
                        color = White,
                        radius = 6f,
                        center = Offset(x2, h * 0.3f)
                    )
                }

                // Crossover Readout Badges overlay
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "LOW (${lowMid.toInt()} Hz)",
                        color = Color(0xFF38BDF8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "MID (${lowMid.toInt()} - ${if (midHigh >= 1000f) String.format("%.1fk", midHigh/1000f) else "${midHigh.toInt()} Hz"})",
                        color = Color(0xFFF59E0B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "HIGH (${if (midHigh >= 1000f) String.format("%.1fk", midHigh/1000f) else "${midHigh.toInt()} Hz"})",
                        color = AppState.themeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // =================================================================
        // BAND SELECTOR TABS (LOW / MID / HIGH) WITH SOLO, MUTE, BYPASS
        // =================================================================
        Surface(
            color = DarkGray,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(6.dp)) {
                TabRow(
                    selectedTabIndex = selectedBand,
                    containerColor = Color.Transparent,
                    contentColor = AppState.invertedAccentColor,
                    divider = {}
                ) {
                    val bandNames = listOf("LOW", "MID", "HIGH")
                    val bandFreqs = listOf(
                        "< ${lowMid.toInt()} Hz",
                        "${lowMid.toInt()} - ${if (midHigh >= 1000f) String.format("%.1fk", midHigh/1000f) else "${midHigh.toInt()}"} Hz",
                        "> ${if (midHigh >= 1000f) String.format("%.1fk", midHigh/1000f) else "${midHigh.toInt()}"} Hz"
                    )

                    bandNames.forEachIndexed { index, name ->
                        val isSelected = selectedBand == index
                        val isSolo = getSolo(index)
                        val isMute = getMute(index)
                        val isBypass = getBypass(index)

                        Tab(
                            selected = isSelected,
                            onClick = { selectedBand = index },
                            text = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            name,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (isSelected) AppState.invertedAccentColor else White
                                        )
                                        if (isSolo) {
                                            Spacer(Modifier.width(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                                    .background(Color(0xFFFFD600))
                                            )
                                        }
                                        if (isMute) {
                                            Spacer(Modifier.width(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                                    .background(Color(0xFFFF1744))
                                            )
                                        }
                                        if (isBypass) {
                                            Spacer(Modifier.width(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                                    .background(Color(0xFFFF9100))
                                            )
                                        }
                                    }
                                    Text(
                                        bandFreqs[index],
                                        fontSize = 9.sp,
                                        color = if (isSelected) LightGray else Color.Gray
                                    )
                                }
                            }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Active Band Action Bar: Solo / Mute / Bypass / Mode / Auto Makeup
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mode Toggle (Compress vs Expand)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isExpand = getMode(selectedBand) == 1
                        FilterChip(
                            selected = !isExpand,
                            onClick = {
                                setMode(selectedBand, 0)
                                DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandMode(selectedBand, 0) }
                                PresetManager.markModified()
                            },
                            label = { Text("COMPRESS", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.height(28.dp)
                        )
                        FilterChip(
                            selected = isExpand,
                            onClick = {
                                setMode(selectedBand, 1)
                                DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandMode(selectedBand, 1) }
                                PresetManager.markModified()
                            },
                            label = { Text("EXPAND", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.height(28.dp)
                        )
                    }

                    // S / M / B / Auto-Gain Pills
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Solo Button
                        val isBandSolo = getSolo(selectedBand)
                        Surface(
                            onClick = {
                                val s = !isBandSolo
                                setSolo(selectedBand, s)
                                DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandSolo(selectedBand, s) }
                                PresetManager.markModified()
                            },
                            shape = RoundedCornerShape(4.dp),
                            color = if (isBandSolo) Color(0xFFFFD600) else MediumGray,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "S",
                                    color = if (isBandSolo) Color.Black else White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        // Mute Button
                        val isBandMute = getMute(selectedBand)
                        Surface(
                            onClick = {
                                val m = !isBandMute
                                setMute(selectedBand, m)
                                DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandMute(selectedBand, m) }
                                PresetManager.markModified()
                            },
                            shape = RoundedCornerShape(4.dp),
                            color = if (isBandMute) Color(0xFFFF1744) else MediumGray,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "M",
                                    color = White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        // Bypass Button
                        val isBandBypass = getBypass(selectedBand)
                        Surface(
                            onClick = {
                                val b = !isBandBypass
                                setBypass(selectedBand, b)
                                DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandBypass(selectedBand, b) }
                                PresetManager.markModified()
                            },
                            shape = RoundedCornerShape(4.dp),
                            color = if (isBandBypass) Color(0xFFFF9100) else MediumGray,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "B",
                                    color = if (isBandBypass) Color.Black else White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        // Auto-Makeup Pill
                        val isBandAutoMakeup = getAutoMakeup(selectedBand)
                        Surface(
                            onClick = {
                                val am = !isBandAutoMakeup
                                setAutoMakeup(selectedBand, am)
                                DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsAutoMakeup(selectedBand, am) }
                                PresetManager.markModified()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isBandAutoMakeup) AppState.invertedAccentColor.copy(alpha = 0.2f) else MediumGray,
                            border = BorderStroke(1.dp, if (isBandAutoMakeup) AppState.invertedAccentColor else Color.Transparent)
                        ) {
                            Text(
                                "AUTO GAIN",
                                color = if (isBandAutoMakeup) AppState.invertedAccentColor else LightGray,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // =================================================================
        // DYNAMICS CONTROLS & 3-BAND GAIN REDUCTION METERS
        // =================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left Column: Sliders for Active Band
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Threshold
                val curThresh = getThresh(selectedBand)
                MbParamSlider(
                    label = "Threshold",
                    value = curThresh,
                    valueRange = -60.0f..0.0f,
                    valueText = String.format("%.1f dB", curThresh),
                    onValueChange = {
                        setThresh(selectedBand, it)
                        DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandThreshold(selectedBand, it) }
                        PresetManager.markModified()
                    }
                )

                // Ratio (Bidirectional Single Control)
                val currentRatio = getRatio(selectedBand)
                val isExpMode = getMode(selectedBand) == 1
                val ratioText = if (isExpMode) {
                    String.format("1:%.2f", currentRatio)
                } else {
                    String.format("%.2f:1", currentRatio)
                }

                MbParamSlider(
                    label = if (isExpMode) "Ratio (Exp)" else "Ratio (Comp)",
                    value = currentRatio,
                    valueRange = 1.0f..20.0f,
                    valueText = ratioText,
                    onValueChange = {
                        setRatio(selectedBand, it)
                        DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandRatio(selectedBand, it) }
                        PresetManager.markModified()
                    }
                )

                // Attack
                val curAttack = getAttack(selectedBand)
                MbParamSlider(
                    label = "Attack",
                    value = curAttack,
                    valueRange = 0.1f..200.0f,
                    valueText = if (curAttack < 10f) String.format("%.1f ms", curAttack) else String.format("%.0f ms", curAttack),
                    onValueChange = {
                        setAttack(selectedBand, it)
                        DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandAttack(selectedBand, it) }
                        PresetManager.markModified()
                    }
                )

                // Release
                val curRelease = getRelease(selectedBand)
                MbParamSlider(
                    label = "Release",
                    value = curRelease,
                    valueRange = 5.0f..2000.0f,
                    valueText = String.format("%.0f ms", curRelease),
                    onValueChange = {
                        setRelease(selectedBand, it)
                        DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandRelease(selectedBand, it) }
                        PresetManager.markModified()
                    }
                )

                // Knee
                val curKnee = getKnee(selectedBand)
                MbParamSlider(
                    label = "Knee",
                    value = curKnee,
                    valueRange = 0.0f..20.0f,
                    valueText = String.format("%.1f dB", curKnee),
                    onValueChange = {
                        setKnee(selectedBand, it)
                        DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandKnee(selectedBand, it) }
                        PresetManager.markModified()
                    }
                )

                // Range
                val curRange = getRange(selectedBand)
                MbParamSlider(
                    label = "Range (Depth)",
                    value = curRange,
                    valueRange = -36.0f..36.0f,
                    valueText = String.format("%+.1f dB", curRange),
                    onValueChange = {
                        setRange(selectedBand, it)
                        DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandRange(selectedBand, it) }
                        PresetManager.markModified()
                    }
                )

                // Band Makeup Gain
                val curGain = getGain(selectedBand)
                MbParamSlider(
                    label = "Band Gain",
                    value = curGain,
                    valueRange = -24.0f..24.0f,
                    valueText = String.format("%+.1f dB", curGain),
                    onValueChange = {
                        setGain(selectedBand, it)
                        DspNative.withInstance(8, slotId) { DspNative.setMBDynamicsBandGain(selectedBand, it) }
                        PresetManager.markModified()
                    }
                )
            }

            // Right Column: 3-Band Gain Reduction (GR) Meters
            Surface(
                color = DarkGray,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MediumGray.copy(alpha = 0.5f)),
                modifier = Modifier
                    .width(115.dp)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "GR METERS",
                        color = LightGray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .height(210.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        // Low GR Bar
                        MbMeterBar(
                            label = "L",
                            grDb = gr0,
                            color = Color(0xFF38BDF8),
                            isSelected = selectedBand == 0
                        )
                        // Mid GR Bar
                        MbMeterBar(
                            label = "M",
                            grDb = gr1,
                            color = Color(0xFFF59E0B),
                            isSelected = selectedBand == 1
                        )
                        // High GR Bar
                        MbMeterBar(
                            label = "H",
                            grDb = gr2,
                            color = AppState.themeColor,
                            isSelected = selectedBand == 2
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MediumGray)
                    Spacer(Modifier.height(6.dp))

                    // Selected Band GR Numeric Readout
                    val activeGr = when (selectedBand) {
                        0 -> gr0
                        1 -> gr1
                        else -> gr2
                    }
                    Text(
                        "ACTIVE GR",
                        color = LightGray,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        String.format("%.1f dB", activeGr),
                        color = if (activeGr < -0.2f) Color(0xFFFFB300) else White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MbMeterBar(
    label: String,
    grDb: Float,
    color: Color,
    isSelected: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(26.dp)
    ) {
        // Meter Track
        Box(
            modifier = Modifier
                .width(12.dp)
                .weight(1f)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.Black)
                .border(
                    1.dp,
                    if (isSelected) color else MediumGray.copy(alpha = 0.4f),
                    RoundedCornerShape(3.dp)
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            // Fill from top down (for gain reduction <= 0dB)
            val fillFraction = (kotlin.math.abs(grDb) / 24.0f).coerceIn(0.0f, 1.0f)
            if (fillFraction > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fillFraction)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(color, color.copy(alpha = 0.5f))
                            )
                        )
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = if (isSelected) color else LightGray,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
        Text(
            String.format("%.0f", grDb),
            color = if (grDb < -0.5f) color else Color.Gray,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun MbParamSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = LightGray,
                fontSize = 11.sp
            )
            Surface(
                color = Color.Black.copy(alpha = 0.5f),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.5.dp, AppState.invertedAccentColor.copy(alpha = 0.4f))
            ) {
                Text(
                    text = valueText,
                    color = AppState.invertedAccentColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        TactileSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            defaultValue = (valueRange.start + valueRange.endInclusive) / 2f,
            activeColor = AppState.themeColor,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
