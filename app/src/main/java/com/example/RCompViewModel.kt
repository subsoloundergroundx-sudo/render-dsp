package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// ============================================================================
// 1. Immutable & High-Performance Data Class for R-COMP Parameters
// ============================================================================
data class RCompState(
    val threshold: Float = 0.0f,
    val ratio: Float = 1.0f,
    val attack: Float = 5.0f,
    val release: Float = 80.0f,
    val makeup: Float = 0.0f,
    val knee: Float = 0.0f,
    val lookaheadMs: Float = 0.0f,
    val lookaheadEnabled: Boolean = false,
    val timeFreqMode: Int = 1,
    val granularityMode: Int = 1,
    val granularity: Float = 0.0f,
    val mix: Float = 100.0f,
    val stereoLink: Float = 100.0f,
    val autoMakeup: Boolean = false,
    val sidechainHpf: Float = 30.0f,
    val bypass: Boolean = false,
    val nodeFreqs: List<Float> = listOf(80f, 450f, 2500f, 9000f),
    val nodeGains: List<Float> = listOf(0f, 0f, 0f, 0f),
    val nodeQs: List<Float> = listOf(0.707f, 1.0f, 1.0f, 0.707f),
    val nodeRatioMults: List<Float> = listOf(1.0f, 1.0f, 1.0f, 1.0f),
    val nodeGranularities: List<Float> = listOf(0.0f, 0.0f, 0.0f, 0.0f),
    val nodeTextures: List<Int> = listOf(0, 0, 0, 0)
)

// ============================================================================
// 2. Global Persistent Memory Store (Allocated RAM + SharedPreferences)
// Keeps both dynamics parameters and all 4 EQ/Granular nodes across screens
// and app restarts.
// ============================================================================
object RCompMemoryStore {
    private const val PREFS_NAME = "rcomp_user_state"
    private const val PREFS_SCHEMA_VERSION = 3
    private var isInitialized = false

    // Direct in-memory allocated state
    var allocatedState by mutableStateOf(
        RCompState(
            threshold = AppState.compThresholdDb,
            ratio = AppState.compRatio,
            attack = AppState.compAttackMs,
            release = AppState.compReleaseMs,
            makeup = AppState.compMakeupDb,
            knee = AppState.compKneeDb,
            lookaheadMs = AppState.compLookaheadMs,
            lookaheadEnabled = AppState.compLookaheadEnabled,
            timeFreqMode = AppState.compTimeFreqMode,
            granularityMode = AppState.compGranularityMode,
            granularity = AppState.compGranularity,
            mix = AppState.compMix,
            stereoLink = AppState.compStereoLink,
            autoMakeup = AppState.compAutoMakeup,
            sidechainHpf = AppState.compSidechainHpf,
            bypass = AppState.compBypass,
            nodeFreqs = AppState.compNodeFreqs.toList(),
            nodeGains = AppState.compNodeGains.toList(),
            nodeQs = AppState.compNodeQs.toList(),
            nodeRatioMults = AppState.compNodeRatioMults.toList(),
            nodeGranularities = AppState.compNodeGranularities.toList(),
            nodeTextures = AppState.compNodeTextures.toList()
        )
    )

    fun init(context: Context) {
        if (isInitialized) return
        loadFromPreferences(context)
        isInitialized = true
    }

    fun hasSavedUserPreferences(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt("schema_version", 1) >= 2 && prefs.contains("threshold")
    }

    fun syncFromAppState() {
        allocatedState = RCompState(
            threshold = AppState.compThresholdDb,
            ratio = AppState.compRatio,
            attack = AppState.compAttackMs,
            release = AppState.compReleaseMs,
            makeup = AppState.compMakeupDb,
            knee = AppState.compKneeDb,
            lookaheadMs = AppState.compLookaheadMs,
            lookaheadEnabled = AppState.compLookaheadEnabled,
            timeFreqMode = AppState.compTimeFreqMode,
            granularityMode = AppState.compGranularityMode,
            granularity = AppState.compGranularity,
            mix = AppState.compMix,
            stereoLink = AppState.compStereoLink,
            autoMakeup = AppState.compAutoMakeup,
            sidechainHpf = AppState.compSidechainHpf,
            bypass = AppState.compBypass,
            nodeFreqs = AppState.compNodeFreqs.toList(),
            nodeGains = AppState.compNodeGains.toList(),
            nodeQs = AppState.compNodeQs.toList(),
            nodeRatioMults = AppState.compNodeRatioMults.toList(),
            nodeGranularities = AppState.compNodeGranularities.toList(),
            nodeTextures = AppState.compNodeTextures.toList()
        )
    }

    fun updateMemory(
        threshold: Float = allocatedState.threshold,
        ratio: Float = allocatedState.ratio,
        attack: Float = allocatedState.attack,
        release: Float = allocatedState.release,
        makeup: Float = allocatedState.makeup,
        knee: Float = allocatedState.knee,
        lookaheadMs: Float = allocatedState.lookaheadMs,
        lookaheadEnabled: Boolean = allocatedState.lookaheadEnabled,
        timeFreqMode: Int = allocatedState.timeFreqMode,
        granularityMode: Int = allocatedState.granularityMode,
        granularity: Float = allocatedState.granularity,
        mix: Float = allocatedState.mix,
        stereoLink: Float = allocatedState.stereoLink,
        autoMakeup: Boolean = allocatedState.autoMakeup,
        sidechainHpf: Float = allocatedState.sidechainHpf,
        bypass: Boolean = allocatedState.bypass,
        context: Context? = null
    ) {
        allocatedState = allocatedState.copy(
            threshold = threshold,
            ratio = ratio,
            attack = attack,
            release = release,
            makeup = makeup,
            knee = knee,
            lookaheadMs = lookaheadMs,
            lookaheadEnabled = lookaheadEnabled,
            timeFreqMode = timeFreqMode,
            granularityMode = granularityMode,
            granularity = granularity,
            mix = mix,
            stereoLink = stereoLink,
            autoMakeup = autoMakeup,
            sidechainHpf = sidechainHpf,
            bypass = bypass
        )

        // Sync with global AppState
        AppState.compThresholdDb = threshold
        AppState.compRatio = ratio
        AppState.compAttackMs = attack
        AppState.compReleaseMs = release
        AppState.compMakeupDb = makeup
        AppState.compKneeDb = knee
        AppState.compLookaheadMs = lookaheadMs
        AppState.compLookaheadEnabled = lookaheadEnabled
        AppState.compTimeFreqMode = timeFreqMode
        AppState.compGranularityMode = granularityMode
        AppState.compGranularity = granularity
        AppState.compMix = mix
        AppState.compStereoLink = stereoLink
        AppState.compAutoMakeup = autoMakeup
        AppState.compSidechainHpf = sidechainHpf
        AppState.compBypass = bypass

        // Sync normalized aliases
        AppState.compThreshold = ((threshold + 60f) / 60f).coerceIn(0f, 1f)
        AppState.compAttack = ((attack - 0.1f) / 99.9f).coerceIn(0f, 1f)
        AppState.compRelease = ((release - 10f) / 990f).coerceIn(0f, 1f)
        AppState.compMakeup = ((makeup + 12f) / 36f).coerceIn(0f, 1f)

        // Apply immediately to native C++ engine
        if (DspNative.isNativeLoaded) {
            DspNative.setCompThreshold(threshold)
            DspNative.setCompRatio(ratio)
            DspNative.setCompAttack(attack)
            DspNative.setCompRelease(release)
            DspNative.setCompMakeup(makeup)
            DspNative.setCompKnee(knee)
            DspNative.setCompLookahead(lookaheadMs, lookaheadEnabled)
            DspNative.setCompTimeFreqMode(timeFreqMode)
            DspNative.setCompGranularityMode(granularityMode)
            DspNative.setCompGranularity(granularity)
            DspNative.setCompMix(mix / 100f)
            DspNative.setCompStereoLink(stereoLink / 100f)
            DspNative.setCompAutoMakeup(autoMakeup)
            DspNative.setCompSidechainHpf(sidechainHpf)
            DspNative.setCompBypass(bypass)
        }

        context?.let { saveToPreferences(it) }
    }

    fun updateNode(
        index: Int,
        freq: Float? = null,
        gainDb: Float? = null,
        q: Float? = null,
        ratioMult: Float? = null,
        granularity: Float? = null,
        textureType: Int? = null,
        context: Context? = null
    ) {
        if (index !in 0..3) return

        val f = (freq ?: AppState.compNodeFreqs[index]).coerceIn(20f, 20000f)
        val g = (gainDb ?: AppState.compNodeGains[index]).coerceIn(-18f, 18f)
        val qVal = (q ?: AppState.compNodeQs[index]).coerceIn(0.1f, 6.0f)
        val rMult = (ratioMult ?: AppState.compNodeRatioMults[index]).coerceIn(0.2f, 3.0f)
        val gran = (granularity ?: AppState.compNodeGranularities[index]).coerceIn(0f, 1f)
        val tex = (textureType ?: AppState.compNodeTextures[index]).coerceIn(0, 7)

        AppState.compNodeFreqs[index] = f
        AppState.compNodeGains[index] = g
        AppState.compNodeQs[index] = qVal
        AppState.compNodeRatioMults[index] = rMult
        AppState.compNodeGranularities[index] = gran
        AppState.compNodeTextures[index] = tex

        allocatedState = allocatedState.copy(
            nodeFreqs = AppState.compNodeFreqs.toList(),
            nodeGains = AppState.compNodeGains.toList(),
            nodeQs = AppState.compNodeQs.toList(),
            nodeRatioMults = AppState.compNodeRatioMults.toList(),
            nodeGranularities = AppState.compNodeGranularities.toList(),
            nodeTextures = AppState.compNodeTextures.toList()
        )

        if (DspNative.isNativeLoaded) {
            DspNative.setCompNodeParams(index, f, g, qVal, rMult, gran, true)
            DspNative.setCompNodeTexture(index, tex)
        }

        context?.let { saveToPreferences(it) }
    }

    fun resetToNeutral(context: Context? = null) {
        val defFreqs = listOf(80f, 450f, 2500f, 9000f)
        val defGains = listOf(0f, 0f, 0f, 0f)
        val defQs = listOf(0.707f, 1.0f, 1.0f, 0.707f)
        val defRatios = listOf(1.0f, 1.0f, 1.0f, 1.0f)
        val defGrans = listOf(0.0f, 0.0f, 0.0f, 0.0f)
        val defTextures = listOf(0, 0, 0, 0)

        for (i in 0..3) {
            AppState.compNodeFreqs[i] = defFreqs[i]
            AppState.compNodeGains[i] = defGains[i]
            AppState.compNodeQs[i] = defQs[i]
            AppState.compNodeRatioMults[i] = defRatios[i]
            AppState.compNodeGranularities[i] = defGrans[i]
            AppState.compNodeTextures[i] = defTextures[i]
            if (DspNative.isNativeLoaded) {
                DspNative.setCompNodeParams(i, defFreqs[i], defGains[i], defQs[i], defRatios[i], defGrans[i], true)
                DspNative.setCompNodeTexture(i, defTextures[i])
            }
        }

        allocatedState = allocatedState.copy(
            nodeFreqs = defFreqs,
            nodeGains = defGains,
            nodeQs = defQs,
            nodeRatioMults = defRatios,
            nodeGranularities = defGrans,
            nodeTextures = defTextures
        )

        updateMemory(
            threshold = 0.0f,
            ratio = 1.0f,
            attack = 5.0f,
            release = 80.0f,
            makeup = 0.0f,
            knee = 0.0f,
            lookaheadMs = 0.0f,
            lookaheadEnabled = false,
            timeFreqMode = 1,
            granularityMode = 1,
            granularity = 0.0f,
            mix = 100.0f,
            stereoLink = 100.0f,
            autoMakeup = false,
            sidechainHpf = 30.0f,
            bypass = false,
            context = context
        )
    }

    fun loadFromPreferences(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val schemaVer = prefs.getInt("schema_version", 1)
            if (schemaVer < 2) {
                // Migrate away from legacy v1 pre-calibrated defaults so plugin starts clean/transparent
                prefs.edit().clear().apply()
                return
            }

            if (prefs.contains("threshold")) {
                val thresh = prefs.getFloat("threshold", 0.0f)
                val rat = prefs.getFloat("ratio", 1.0f)
                val att = prefs.getFloat("attack", 5.0f)
                val rel = prefs.getFloat("release", 80.0f)
                val mk = prefs.getFloat("makeup", 0.0f)
                val kn = prefs.getFloat("knee", 0.0f)
                val laMs = prefs.getFloat("lookahead_ms", 0.0f)
                val laEn = prefs.getBoolean("lookahead_enabled", false)
                val tfMode = prefs.getInt("time_freq_mode", 1)
                val granMode = prefs.getInt("granularity_mode", 1)
                val gran = prefs.getFloat("granularity", 0.0f)
                val mx = prefs.getFloat("mix", 100.0f)
                val stLink = prefs.getFloat("stereo_link", 100.0f)
                val autoMk = prefs.getBoolean("auto_makeup", false)
                val scHpf = prefs.getFloat("sidechain_hpf", 30.0f)
                val byp = prefs.getBoolean("bypass", false)

                val defFreqs = floatArrayOf(80f, 450f, 2500f, 9000f)
                val defQs = floatArrayOf(0.707f, 1.0f, 1.0f, 0.707f)
                for (i in 0..3) {
                    AppState.compNodeFreqs[i] = prefs.getFloat("node_freq_$i", defFreqs[i]).coerceIn(20f, 20000f)
                    AppState.compNodeGains[i] = prefs.getFloat("node_gain_$i", 0.0f).coerceIn(-18f, 18f)
                    AppState.compNodeQs[i] = prefs.getFloat("node_q_$i", defQs[i]).coerceIn(0.1f, 6.0f)
                    AppState.compNodeRatioMults[i] = prefs.getFloat("node_ratio_mult_$i", 1.0f).coerceIn(0.2f, 3.0f)
                    AppState.compNodeGranularities[i] = prefs.getFloat("node_granularity_$i", 0.0f).coerceIn(0f, 1f)
                    AppState.compNodeTextures[i] = prefs.getInt("node_texture_$i", 0).coerceIn(0, 7)
                }

                allocatedState = RCompState(
                    threshold = thresh,
                    ratio = rat,
                    attack = att,
                    release = rel,
                    makeup = mk,
                    knee = kn,
                    lookaheadMs = laMs,
                    lookaheadEnabled = laEn,
                    timeFreqMode = tfMode,
                    granularityMode = granMode,
                    granularity = gran,
                    mix = mx,
                    stereoLink = stLink,
                    autoMakeup = autoMk,
                    sidechainHpf = scHpf,
                    bypass = byp,
                    nodeFreqs = AppState.compNodeFreqs.toList(),
                    nodeGains = AppState.compNodeGains.toList(),
                    nodeQs = AppState.compNodeQs.toList(),
                    nodeRatioMults = AppState.compNodeRatioMults.toList(),
                    nodeGranularities = AppState.compNodeGranularities.toList(),
                    nodeTextures = AppState.compNodeTextures.toList()
                )

                // Sync with AppState
                AppState.compThresholdDb = thresh
                AppState.compRatio = rat
                AppState.compAttackMs = att
                AppState.compReleaseMs = rel
                AppState.compMakeupDb = mk
                AppState.compKneeDb = kn
                AppState.compLookaheadMs = laMs
                AppState.compLookaheadEnabled = laEn
                AppState.compTimeFreqMode = tfMode
                AppState.compGranularityMode = granMode
                AppState.compGranularity = gran
                AppState.compMix = mx
                AppState.compStereoLink = stLink
                AppState.compAutoMakeup = autoMk
                AppState.compSidechainHpf = scHpf
                AppState.compBypass = byp

                // Sync normalized aliases
                AppState.compThreshold = ((thresh + 60f) / 60f).coerceIn(0f, 1f)
                AppState.compAttack = ((att - 0.1f) / 99.9f).coerceIn(0f, 1f)
                AppState.compRelease = ((rel - 10f) / 990f).coerceIn(0f, 1f)
                AppState.compMakeup = ((mk + 12f) / 36f).coerceIn(0f, 1f)

                // Apply to C++ Engine if loaded
                if (DspNative.isNativeLoaded) {
                    DspNative.setCompThreshold(thresh)
                    DspNative.setCompRatio(rat)
                    DspNative.setCompAttack(att)
                    DspNative.setCompRelease(rel)
                    DspNative.setCompMakeup(mk)
                    DspNative.setCompKnee(kn)
                    DspNative.setCompLookahead(laMs, laEn)
                    DspNative.setCompTimeFreqMode(tfMode)
                    DspNative.setCompGranularityMode(granMode)
                    DspNative.setCompGranularity(gran)
                    DspNative.setCompMix(mx / 100f)
                    DspNative.setCompStereoLink(stLink / 100f)
                    DspNative.setCompAutoMakeup(autoMk)
                    DspNative.setCompSidechainHpf(scHpf)
                    DspNative.setCompBypass(byp)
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
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun saveToPreferences(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().apply {
                putInt("schema_version", PREFS_SCHEMA_VERSION)
                putFloat("threshold", AppState.compThresholdDb)
                putFloat("ratio", AppState.compRatio)
                putFloat("attack", AppState.compAttackMs)
                putFloat("release", AppState.compReleaseMs)
                putFloat("makeup", AppState.compMakeupDb)
                putFloat("knee", AppState.compKneeDb)
                putFloat("lookahead_ms", AppState.compLookaheadMs)
                putBoolean("lookahead_enabled", AppState.compLookaheadEnabled)
                putInt("time_freq_mode", AppState.compTimeFreqMode)
                putInt("granularity_mode", AppState.compGranularityMode)
                putFloat("granularity", AppState.compGranularity)
                putFloat("mix", AppState.compMix)
                putFloat("stereo_link", AppState.compStereoLink)
                putBoolean("auto_makeup", AppState.compAutoMakeup)
                putFloat("sidechain_hpf", AppState.compSidechainHpf)
                putBoolean("bypass", AppState.compBypass)
                for (i in 0..3) {
                    putFloat("node_freq_$i", AppState.compNodeFreqs[i])
                    putFloat("node_gain_$i", AppState.compNodeGains[i])
                    putFloat("node_q_$i", AppState.compNodeQs[i])
                    putFloat("node_ratio_mult_$i", AppState.compNodeRatioMults[i])
                    putFloat("node_granularity_$i", AppState.compNodeGranularities[i])
                    putInt("node_texture_$i", AppState.compNodeTextures[i])
                }
                apply()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

// ============================================================================
// 3. ViewModel for UI Layer (Reactive Flow + Zero-Allocation Updates)
// ============================================================================
class RCompViewModel(
    context: Context? = null
) : ViewModel() {

    private val appContext: Context? = context?.applicationContext

    private val _uiState = MutableStateFlow(RCompMemoryStore.allocatedState)
    val uiState: StateFlow<RCompState> = _uiState.asStateFlow()

    init {
        appContext?.let { RCompMemoryStore.init(it) }
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateThreshold(value: Float) {
        RCompMemoryStore.updateMemory(threshold = value, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateRatio(value: Float) {
        RCompMemoryStore.updateMemory(ratio = value, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateAttack(value: Float) {
        RCompMemoryStore.updateMemory(attack = value, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateRelease(value: Float) {
        RCompMemoryStore.updateMemory(release = value, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateMakeup(value: Float) {
        RCompMemoryStore.updateMemory(makeup = value, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateKnee(value: Float) {
        RCompMemoryStore.updateMemory(knee = value, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateLookahead(ms: Float, enabled: Boolean) {
        RCompMemoryStore.updateMemory(lookaheadMs = ms, lookaheadEnabled = enabled, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateTimeFreqMode(mode: Int) {
        RCompMemoryStore.updateMemory(timeFreqMode = mode, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateGranularityMode(mode: Int) {
        RCompMemoryStore.updateMemory(granularityMode = mode, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateMix(value: Float) {
        RCompMemoryStore.updateMemory(mix = value, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateStereoLink(value: Float) {
        RCompMemoryStore.updateMemory(stereoLink = value, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateAutoMakeup(enabled: Boolean) {
        RCompMemoryStore.updateMemory(autoMakeup = enabled, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun updateSidechainHpf(freq: Float) {
        RCompMemoryStore.updateMemory(sidechainHpf = freq, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    fun setBypass(bypass: Boolean) {
        RCompMemoryStore.updateMemory(bypass = bypass, context = appContext)
        _uiState.value = RCompMemoryStore.allocatedState
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RCompViewModel(context.applicationContext) as T
        }
    }
}
