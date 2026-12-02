package com.example.preset

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.jsfx.JsfxEngine
import com.example.jsfx.JsfxSliderState
import com.example.ui.theme.DarkGray
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LightGray
import com.example.ui.theme.MediumGray
import com.example.ui.theme.White

data class ModulePreset(
    val name: String,
    val tag: String,
    val description: String,
    val apply: () -> Unit
)

object ModulePresetRepository {

    // Active preset name for each module ID (0 to 7)
    val activeModulePresets = mutableStateMapOf<Int, String>()

    fun getPresetsForModule(moduleId: Int): List<ModulePreset> {
        return when (moduleId) {
            0 -> eqPresets
            1 -> compPresets
            2 -> clipperPresets
            4 -> inflatorPresets
            5 -> transientShaperPresets
            6 -> imagerPresets
            7 -> fftxPresets
            8 -> mbDynamicsPresets
            9 -> jsfxPresets
            10 -> tsePresets
            11 -> montarboPresets
            12 -> irConvolverPresets
            13 -> v3SpectralPresets
            15 -> neuralTransientPresets
            16 -> spiffTexturePresets
            17 -> vulfCompressorPresets
            18 -> alignPresets
            20 -> tryCompressPresets
            21 -> smartCompPresets
            22 -> blomDynamicsPresets
            24 -> adpAdaptiveEqPresets
            25 -> puncherOnePresets
            26 -> intensifyPresets
            27 -> perfectEndsPresets
            else -> emptyList()
        }
    }

    // ==========================================
    // 0. Tonal EQ (M/S) Presets
    // ==========================================
    val eqPresets = listOf(
        ModulePreset(
            name = "Voz Destacada na Master",
            tag = "Vocal / Master",
            description = "Destaca os vocais na masterização: realça a presença no canal Mid (3.5k-5kHz) e ar nos agudos (12k), limpando o excesso no mid-grave e abrindo os lados.",
            apply = {
                AppState.eqBypass = false
                AppState.eqMode = 1 // M/S
                AppState.eqActiveChannel = 0
                // Mid: Low slightly tight, LowMid clean (-1.5dB), Mid flat, HighMid presence (+2.5dB), High air (+3dB)
                AppState.eqGains[0][0] = 0.50f
                AppState.eqGains[0][1] = 0.46f
                AppState.eqGains[0][2] = 0.50f
                AppState.eqGains[0][3] = 0.55f
                AppState.eqGains[0][4] = 0.56f

                // Side: Low cut slightly, Mid clean, HighMid & High open (+2dB)
                AppState.eqGains[1][0] = 0.44f
                AppState.eqGains[1][1] = 0.48f
                AppState.eqGains[1][2] = 0.50f
                AppState.eqGains[1][3] = 0.53f
                AppState.eqGains[1][4] = 0.55f

                for (i in 0..4) {
                    DspNative.setEqGain(i, (AppState.eqGains[0][i] - 0.5f) * 48f, 0)
                    DspNative.setEqGain(i, (AppState.eqGains[1][i] - 0.5f) * 48f, 1)
                }
                DspNative.setEqMode(1)
                DspNative.setEqBypass(false)
                activeModulePresets[0] = "Voz Destacada na Master"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Cola & Clareza (Master Glue & Clarity)",
            tag = "Glue / Clarity",
            description = "Graves firmes no centro, corte suave de ressonâncias turvas em 350Hz e curva sutil de ar no Side para colar a música com elegância.",
            apply = {
                AppState.eqBypass = false
                AppState.eqMode = 1
                AppState.eqActiveChannel = 0
                AppState.eqGains[0][0] = 0.52f
                AppState.eqGains[0][1] = 0.47f
                AppState.eqGains[0][2] = 0.50f
                AppState.eqGains[0][3] = 0.52f
                AppState.eqGains[0][4] = 0.54f

                AppState.eqGains[1][0] = 0.45f
                AppState.eqGains[1][1] = 0.49f
                AppState.eqGains[1][2] = 0.51f
                AppState.eqGains[1][3] = 0.52f
                AppState.eqGains[1][4] = 0.54f

                for (i in 0..4) {
                    DspNative.setEqGain(i, (AppState.eqGains[0][i] - 0.5f) * 48f, 0)
                    DspNative.setEqGain(i, (AppState.eqGains[1][i] - 0.5f) * 48f, 1)
                }
                DspNative.setEqMode(1)
                DspNative.setEqBypass(false)
                activeModulePresets[0] = "Cola & Clareza (Master Glue & Clarity)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Warm Analog Master",
            tag = "Vintage / Warmth",
            description = "Graves acolhedores e médios ricos com atenuação suave de agudos cortantes, recriando o calor de equalizadores valvulados clássicos.",
            apply = {
                AppState.eqBypass = false
                AppState.eqMode = 1
                AppState.eqActiveChannel = 0
                AppState.eqGains[0][0] = 0.54f
                AppState.eqGains[0][1] = 0.53f
                AppState.eqGains[0][2] = 0.51f
                AppState.eqGains[0][3] = 0.49f
                AppState.eqGains[0][4] = 0.47f

                AppState.eqGains[1][0] = 0.48f
                AppState.eqGains[1][1] = 0.51f
                AppState.eqGains[1][2] = 0.50f
                AppState.eqGains[1][3] = 0.49f
                AppState.eqGains[1][4] = 0.47f

                for (i in 0..4) {
                    DspNative.setEqGain(i, (AppState.eqGains[0][i] - 0.5f) * 48f, 0)
                    DspNative.setEqGain(i, (AppState.eqGains[1][i] - 0.5f) * 48f, 1)
                }
                DspNative.setEqMode(1)
                DspNative.setEqBypass(false)
                activeModulePresets[0] = "Warm Analog Master"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Punch & Peso nos Graves",
            tag = "Bass / Punch",
            description = "Foco total no impacto do bumbo e subgrave com agudos limpos e cristalinos para masterizações modernas de alta energia.",
            apply = {
                AppState.eqBypass = false
                AppState.eqMode = 1
                AppState.eqActiveChannel = 0
                AppState.eqGains[0][0] = 0.56f
                AppState.eqGains[0][1] = 0.48f
                AppState.eqGains[0][2] = 0.49f
                AppState.eqGains[0][3] = 0.52f
                AppState.eqGains[0][4] = 0.55f

                AppState.eqGains[1][0] = 0.42f
                AppState.eqGains[1][1] = 0.48f
                AppState.eqGains[1][2] = 0.51f
                AppState.eqGains[1][3] = 0.53f
                AppState.eqGains[1][4] = 0.56f

                for (i in 0..4) {
                    DspNative.setEqGain(i, (AppState.eqGains[0][i] - 0.5f) * 48f, 0)
                    DspNative.setEqGain(i, (AppState.eqGains[1][i] - 0.5f) * 48f, 1)
                }
                DspNative.setEqMode(1)
                DspNative.setEqBypass(false)
                activeModulePresets[0] = "Punch & Peso nos Graves"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Dimensão & Ar Stereo (M/S)",
            tag = "Spatial / 3D Air",
            description = "Preserva o centro intacto e sólido enquanto abre os médios-altos e agudos nos canais laterais para máxima largura estéreo.",
            apply = {
                AppState.eqBypass = false
                AppState.eqMode = 1
                AppState.eqActiveChannel = 1
                AppState.eqGains[0][0] = 0.51f
                AppState.eqGains[0][1] = 0.49f
                AppState.eqGains[0][2] = 0.50f
                AppState.eqGains[0][3] = 0.51f
                AppState.eqGains[0][4] = 0.52f

                AppState.eqGains[1][0] = 0.40f
                AppState.eqGains[1][1] = 0.47f
                AppState.eqGains[1][2] = 0.52f
                AppState.eqGains[1][3] = 0.56f
                AppState.eqGains[1][4] = 0.58f

                for (i in 0..4) {
                    DspNative.setEqGain(i, (AppState.eqGains[0][i] - 0.5f) * 48f, 0)
                    DspNative.setEqGain(i, (AppState.eqGains[1][i] - 0.5f) * 48f, 1)
                }
                DspNative.setEqMode(1)
                DspNative.setEqBypass(false)
                activeModulePresets[0] = "Dimensão & Ar Stereo (M/S)"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 1. RComp (Compressor) Presets
    // ==========================================
    val compPresets = listOf(
        ModulePreset(
            name = "Compressão de Cola (Master Glue)",
            tag = "SSL Bus Glue",
            description = "A clássica compressão de cola estilo SSL Bus: ratio 2.5:1, ataque médio-lento para deixar o punch passar e release suave que une toda a mixagem como uma só.",
            apply = {
                val threshDb = -32.4f
                val ratioVal = 3.28f
                val attMs = 30.0f
                val relMs = 168.0f
                val mkDb = 1.0f

                AppState.compBypass = false
                AppState.compThresholdDb = threshDb
                AppState.compRatio = ratioVal
                AppState.compAttackMs = attMs
                AppState.compReleaseMs = relMs
                AppState.compMakeupDb = mkDb
                AppState.compKneeDb = 4.0f
                AppState.compMix = 100f

                AppState.compThreshold = ((threshDb + 60f) / 60f).coerceIn(0f, 1f)
                AppState.compAttack = ((attMs - 0.1f) / 99.9f).coerceIn(0f, 1f)
                AppState.compRelease = ((relMs - 10f) / 990f).coerceIn(0f, 1f)
                AppState.compMakeup = ((mkDb + 12f) / 36f).coerceIn(0f, 1f)

                DspNative.setCompThreshold(threshDb)
                DspNative.setCompRatio(ratioVal)
                DspNative.setCompAttack(attMs)
                DspNative.setCompRelease(relMs)
                DspNative.setCompMakeup(mkDb)
                DspNative.setCompKnee(4.0f)
                DspNative.setCompBypass(false)
                activeModulePresets[1] = "Compressão de Cola (Master Glue)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Compressão de Ataque (Punch & Snap)",
            tag = "Transient Punch",
            description = "Ataque rápido com pega firme e release ágil: agarra os picos rapidamente, adicionando estalo firme à caixa e bumbo sem apagar a dinâmica.",
            apply = {
                val threshDb = -37.2f
                val ratioVal = 4.42f
                val attMs = 8.1f
                val relMs = 79.3f
                val mkDb = 2.0f

                AppState.compBypass = false
                AppState.compThresholdDb = threshDb
                AppState.compRatio = ratioVal
                AppState.compAttackMs = attMs
                AppState.compReleaseMs = relMs
                AppState.compMakeupDb = mkDb
                AppState.compKneeDb = 3.0f
                AppState.compMix = 100f

                AppState.compThreshold = ((threshDb + 60f) / 60f).coerceIn(0f, 1f)
                AppState.compAttack = ((attMs - 0.1f) / 99.9f).coerceIn(0f, 1f)
                AppState.compRelease = ((relMs - 10f) / 990f).coerceIn(0f, 1f)
                AppState.compMakeup = ((mkDb + 12f) / 36f).coerceIn(0f, 1f)

                DspNative.setCompThreshold(threshDb)
                DspNative.setCompRatio(ratioVal)
                DspNative.setCompAttack(attMs)
                DspNative.setCompRelease(relMs)
                DspNative.setCompMakeup(mkDb)
                DspNative.setCompKnee(3.0f)
                DspNative.setCompBypass(false)
                activeModulePresets[1] = "Compressão de Ataque (Punch & Snap)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Compressão Transparente (Clean & Level)",
            tag = "Transparent",
            description = "Nivelamento ultra transparente com ratio suave 1.5:1 e joelho suave: controla a faixa dinâmica de forma invisível sem alterar o timbre ou coloração.",
            apply = {
                val threshDb = -27.6f
                val ratioVal = 1.76f
                val attMs = 25.0f
                val relMs = 227.8f
                val mkDb = 0.5f

                AppState.compBypass = false
                AppState.compThresholdDb = threshDb
                AppState.compRatio = ratioVal
                AppState.compAttackMs = attMs
                AppState.compReleaseMs = relMs
                AppState.compMakeupDb = mkDb
                AppState.compKneeDb = 6.0f
                AppState.compMix = 100f

                AppState.compThreshold = ((threshDb + 60f) / 60f).coerceIn(0f, 1f)
                AppState.compAttack = ((attMs - 0.1f) / 99.9f).coerceIn(0f, 1f)
                AppState.compRelease = ((relMs - 10f) / 990f).coerceIn(0f, 1f)
                AppState.compMakeup = ((mkDb + 12f) / 36f).coerceIn(0f, 1f)

                DspNative.setCompThreshold(threshDb)
                DspNative.setCompRatio(ratioVal)
                DspNative.setCompAttack(attMs)
                DspNative.setCompRelease(relMs)
                DspNative.setCompMakeup(mkDb)
                DspNative.setCompKnee(6.0f)
                DspNative.setCompBypass(false)
                activeModulePresets[1] = "Compressão Transparente (Clean & Level)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Compressão de Dinheiro (The Money Master)",
            tag = "Commercial / Pro Master",
            description = "O som 'caro' de grandes produções comerciais: corpo denso, graves amarrados no ponto exato, médios sedosos e controle dinâmico robusto pronto para o mercado.",
            apply = {
                val threshDb = -34.8f
                val ratioVal = 3.85f
                val attMs = 35.0f
                val relMs = 188.2f
                val mkDb = 1.5f

                AppState.compBypass = false
                AppState.compThresholdDb = threshDb
                AppState.compRatio = ratioVal
                AppState.compAttackMs = attMs
                AppState.compReleaseMs = relMs
                AppState.compMakeupDb = mkDb
                AppState.compKneeDb = 5.0f
                AppState.compMix = 100f

                AppState.compThreshold = ((threshDb + 60f) / 60f).coerceIn(0f, 1f)
                AppState.compAttack = ((attMs - 0.1f) / 99.9f).coerceIn(0f, 1f)
                AppState.compRelease = ((relMs - 10f) / 990f).coerceIn(0f, 1f)
                AppState.compMakeup = ((mkDb + 12f) / 36f).coerceIn(0f, 1f)

                DspNative.setCompThreshold(threshDb)
                DspNative.setCompRatio(ratioVal)
                DspNative.setCompAttack(attMs)
                DspNative.setCompRelease(relMs)
                DspNative.setCompMakeup(mkDb)
                DspNative.setCompKnee(5.0f)
                DspNative.setCompBypass(false)
                activeModulePresets[1] = "Compressão de Dinheiro (The Money Master)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Nivelador de Voz & Master (Vocal Anchor)",
            tag = "Vocal Forward",
            description = "Segura os vocais na frente da masterização com consistência impecável, evitando que variações de volume empurrem a voz para trás na mix.",
            apply = {
                val threshDb = -31.2f
                val ratioVal = 2.90f
                val attMs = 18.0f
                val relMs = 287.2f
                val mkDb = 0.8f

                AppState.compBypass = false
                AppState.compThresholdDb = threshDb
                AppState.compRatio = ratioVal
                AppState.compAttackMs = attMs
                AppState.compReleaseMs = relMs
                AppState.compMakeupDb = mkDb
                AppState.compKneeDb = 4.0f
                AppState.compMix = 100f

                AppState.compThreshold = ((threshDb + 60f) / 60f).coerceIn(0f, 1f)
                AppState.compAttack = ((attMs - 0.1f) / 99.9f).coerceIn(0f, 1f)
                AppState.compRelease = ((relMs - 10f) / 990f).coerceIn(0f, 1f)
                AppState.compMakeup = ((mkDb + 12f) / 36f).coerceIn(0f, 1f)

                DspNative.setCompThreshold(threshDb)
                DspNative.setCompRatio(ratioVal)
                DspNative.setCompAttack(attMs)
                DspNative.setCompRelease(relMs)
                DspNative.setCompMakeup(mkDb)
                DspNative.setCompKnee(4.0f)
                DspNative.setCompBypass(false)
                activeModulePresets[1] = "Nivelador de Voz & Master (Vocal Anchor)"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 2. Free Clipper Presets
    // ==========================================
    val clipperPresets = listOf(
        ModulePreset(
            name = "Maximizer de Loudness (Hard Clip)",
            tag = "Loudness / Punch",
            description = "Corte reto e firme dos picos transitórios para empurrar o volume LUFS ao limite comercial sem distorcer o corpo da mix.",
            apply = {
                AppState.clipperBypass = false
                AppState.clipperShape = 0 // Hard
                AppState.clipperInputGain = 0.56f // +2.8dB
                AppState.clipperThreshold = 0.96f
                AppState.clipperSoftness = 0.05f
                AppState.clipperOutputGain = 0.50f // 0dB
                DspNative.setClipperBypass(false)
                DspNative.setClipperShape(0)
                DspNative.setClipperInputGain((0.56f * 48f) - 24f)
                DspNative.setClipperThreshold(0.96f)
                DspNative.setClipperSoftness(0.05f)
                DspNative.setClipperOutputGain(0f)
                activeModulePresets[2] = "Maximizer de Loudness (Hard Clip)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Soft Clip Analógico Quente",
            tag = "Analog Warmth",
            description = "Curva suave cúbica que arredonda os picos com calor harmônico vintage e textura acolhedora sem arestas duras.",
            apply = {
                AppState.clipperBypass = false
                AppState.clipperShape = 1 // Soft
                AppState.clipperInputGain = 0.53f // +1.4dB
                AppState.clipperThreshold = 0.90f
                AppState.clipperSoftness = 0.65f
                AppState.clipperOutputGain = 0.50f
                DspNative.setClipperBypass(false)
                DspNative.setClipperShape(1)
                DspNative.setClipperInputGain((0.53f * 48f) - 24f)
                DspNative.setClipperThreshold(0.90f)
                DspNative.setClipperSoftness(0.65f)
                DspNative.setClipperOutputGain(0f)
                activeModulePresets[2] = "Soft Clip Analógico Quente"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Punch & Transient Clip (Drive)",
            tag = "Dynamic Drive",
            description = "Saturação de drive assimétrica que mantém o punch percussivo da bateria enquanto corta os milissegundos excessivos de pico.",
            apply = {
                AppState.clipperBypass = false
                AppState.clipperShape = 2 // Drive
                AppState.clipperInputGain = 0.54f // +1.9dB
                AppState.clipperThreshold = 0.88f
                AppState.clipperSoftness = 0.35f
                AppState.clipperOutputGain = 0.50f
                DspNative.setClipperBypass(false)
                DspNative.setClipperShape(2)
                DspNative.setClipperInputGain((0.54f * 48f) - 24f)
                DspNative.setClipperThreshold(0.88f)
                DspNative.setClipperSoftness(0.35f)
                DspNative.setClipperOutputGain(0f)
                activeModulePresets[2] = "Punch & Transient Clip (Drive)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Teto Comercial Transparente",
            tag = "Clean Ceiling",
            description = "Soft knee transparente atuando exatamente no teto de master para segurar picos interamostrais com fidelidade cristalina.",
            apply = {
                AppState.clipperBypass = false
                AppState.clipperShape = 1 // Soft
                AppState.clipperInputGain = 0.51f // +0.5dB
                AppState.clipperThreshold = 0.98f
                AppState.clipperSoftness = 0.22f
                AppState.clipperOutputGain = 0.50f
                DspNative.setClipperBypass(false)
                DspNative.setClipperShape(1)
                DspNative.setClipperInputGain((0.51f * 48f) - 24f)
                DspNative.setClipperThreshold(0.98f)
                DspNative.setClipperSoftness(0.22f)
                DspNative.setClipperOutputGain(0f)
                activeModulePresets[2] = "Teto Comercial Transparente"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Diode Bite & Presença",
            tag = "Diode Edge",
            description = "Curva de diodo com leve agressividade harmônica para trazer presença e brilho cortante aos instrumentos e voz.",
            apply = {
                AppState.clipperBypass = false
                AppState.clipperShape = 3 // Diode
                AppState.clipperInputGain = 0.54f
                AppState.clipperThreshold = 0.85f
                AppState.clipperSoftness = 0.45f
                AppState.clipperOutputGain = 0.50f
                DspNative.setClipperBypass(false)
                DspNative.setClipperShape(3)
                DspNative.setClipperInputGain((0.54f * 48f) - 24f)
                DspNative.setClipperThreshold(0.85f)
                DspNative.setClipperSoftness(0.45f)
                DspNative.setClipperOutputGain(0f)
                activeModulePresets[2] = "Diode Bite & Presença"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 4. Smart Inflator Presets
    // ==========================================
    val inflatorPresets = listOf(
        ModulePreset(
            name = "Densidade Quente & Loudness",
            tag = "Warm Density",
            description = "Aumenta o volume percebido e a densidade sem esmagar os picos: drive +42%, curva positiva +25% e ganho automático ativo.",
            apply = {
                AppState.inflatorBypass = false
                AppState.inflatorDrive = 42f
                AppState.inflatorCurve = 25f
                AppState.inflatorMix = 100f
                AppState.inflatorAutoGain = true
                AppState.inflatorOversampling = 2
                DspNative.setInflatorBypass(false)
                DspNative.setInflatorDrive(42f)
                DspNative.setInflatorCurve(25f)
                DspNative.setInflatorMix(100f)
                DspNative.setInflatorAutoGain(true)
                DspNative.setInflatorOversampling(2)
                activeModulePresets[4] = "Densidade Quente & Loudness"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Presença Valvulada (Tube Richness)",
            tag = "Tube Warmth",
            description = "Curva negativa (-18%) com drive em 55%: adiciona harmônicos de segunda e terceira ordem ricos com textura aveludada.",
            apply = {
                AppState.inflatorBypass = false
                AppState.inflatorDrive = 55f
                AppState.inflatorCurve = -18f
                AppState.inflatorMix = 90f
                AppState.inflatorAutoGain = true
                AppState.inflatorOversampling = 2
                DspNative.setInflatorBypass(false)
                DspNative.setInflatorDrive(55f)
                DspNative.setInflatorCurve(-18f)
                DspNative.setInflatorMix(90f)
                DspNative.setInflatorAutoGain(true)
                DspNative.setInflatorOversampling(2)
                activeModulePresets[4] = "Presença Valvulada (Tube Richness)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Polimento Sutil de Master",
            tag = "Master Polish",
            description = "Apenas uma pitada mágica de excitação (20% drive) para abrir os detalhes escondidos na mixagem sem alterar o balanço.",
            apply = {
                AppState.inflatorBypass = false
                AppState.inflatorDrive = 20f
                AppState.inflatorCurve = 0f
                AppState.inflatorMix = 80f
                AppState.inflatorAutoGain = true
                AppState.inflatorOversampling = 1
                DspNative.setInflatorBypass(false)
                DspNative.setInflatorDrive(20f)
                DspNative.setInflatorCurve(0f)
                DspNative.setInflatorMix(80f)
                DspNative.setInflatorAutoGain(true)
                DspNative.setInflatorOversampling(1)
                activeModulePresets[4] = "Polimento Sutil de Master"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Energia Máxima & Hype",
            tag = "Max Loudness",
            description = "Drive em 75% e curva em +35% com 4x Oversampling: energia vibrante no limite para estilos eletrônicos, pop e trap.",
            apply = {
                AppState.inflatorBypass = false
                AppState.inflatorDrive = 75f
                AppState.inflatorCurve = 35f
                AppState.inflatorMix = 100f
                AppState.inflatorAutoGain = true
                AppState.inflatorOversampling = 4
                DspNative.setInflatorBypass(false)
                DspNative.setInflatorDrive(75f)
                DspNative.setInflatorCurve(35f)
                DspNative.setInflatorMix(100f)
                DspNative.setInflatorAutoGain(true)
                DspNative.setInflatorOversampling(4)
                activeModulePresets[4] = "Energia Máxima & Hype"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Ar & Espaçamento Harmônico",
            tag = "Air & Space",
            description = "Curva alta +45% com mix equilibrada (75%): realça o brilho e a profundidade tridimensional da música.",
            apply = {
                AppState.inflatorBypass = false
                AppState.inflatorDrive = 30f
                AppState.inflatorCurve = 45f
                AppState.inflatorMix = 75f
                AppState.inflatorAutoGain = true
                AppState.inflatorOversampling = 2
                DspNative.setInflatorBypass(false)
                DspNative.setInflatorDrive(30f)
                DspNative.setInflatorCurve(45f)
                DspNative.setInflatorMix(75f)
                DspNative.setInflatorAutoGain(true)
                DspNative.setInflatorOversampling(2)
                activeModulePresets[4] = "Ar & Espaçamento Harmônico"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 5. MB Exciter / Transient Shaper Presets
    // ==========================================
    val transientShaperPresets = listOf(
        ModulePreset(
            name = "Snap de Voz & Caixa (Vocal/Snare Punch)",
            tag = "Punch & Snap",
            description = "Realça o impacto e o ataque da caixa e a dicção dos vocais nos médios com saturação Punch e calor Tape nos graves.",
            apply = {
                AppState.tsBypass = false
                AppState.tsFreqLowMid = 250f
                AppState.tsFreqMidHigh = 2800f
                AppState.tsLookaheadMs = 2.5f
                AppState.tsAttackMs = 1.2f
                AppState.tsReleaseMs = 45.0f
                AppState.tsSensitivity = 1.1f

                AppState.tsSatTypes[0] = 0 // Tape
                AppState.tsSatTypes[1] = 5 // Punch
                AppState.tsSatTypes[2] = 1 // Tube

                AppState.tsThresholds[0] = 0.15f
                AppState.tsThresholds[1] = 0.20f
                AppState.tsThresholds[2] = 0.12f

                AppState.tsDrives[0] = 1.5f
                AppState.tsDrives[1] = 2.8f
                AppState.tsDrives[2] = 1.8f

                AppState.tsMixes[0] = 90f
                AppState.tsMixes[1] = 95f
                AppState.tsMixes[2] = 90f

                DspNative.setTsBypass(false)
                DspNative.setTsFreqs(250f, 2800f)
                DspNative.setTsLookahead(2.5f)
                DspNative.setTsEnvelopeTimes(1.2f, 45.0f)
                DspNative.setTsSensitivity(1.1f)
                for (b in 0..2) {
                    DspNative.setTsBandParams(b, AppState.tsThresholds[b], AppState.tsDrives[b], AppState.tsMixes[b] / 100f)
                    DspNative.setTsSatType(b, AppState.tsSatTypes[b])
                    DspNative.setTsDelta(b, false)
                }
                activeModulePresets[5] = "Snap de Voz & Caixa (Vocal/Snare Punch)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Cola de Fita & Graves Quentes (Warm Tape)",
            tag = "Analog Tape",
            description = "Emulação de fita magnética nos graves e médios para amarrar o bumbo, baixo e arranjos com riqueza vintage.",
            apply = {
                AppState.tsBypass = false
                AppState.tsFreqLowMid = 220f
                AppState.tsFreqMidHigh = 3200f
                AppState.tsLookaheadMs = 3.0f
                AppState.tsAttackMs = 2.0f
                AppState.tsReleaseMs = 60.0f
                AppState.tsSensitivity = 1.0f

                AppState.tsSatTypes[0] = 0 // Tape
                AppState.tsSatTypes[1] = 0 // Tape
                AppState.tsSatTypes[2] = 3 // Warm

                AppState.tsThresholds[0] = 0.22f
                AppState.tsThresholds[1] = 0.18f
                AppState.tsThresholds[2] = 0.14f

                AppState.tsDrives[0] = 2.5f
                AppState.tsDrives[1] = 1.8f
                AppState.tsDrives[2] = 1.2f

                DspNative.setTsBypass(false)
                DspNative.setTsFreqs(220f, 3200f)
                DspNative.setTsLookahead(3.0f)
                DspNative.setTsEnvelopeTimes(2.0f, 60.0f)
                DspNative.setTsSensitivity(1.0f)
                for (b in 0..2) {
                    DspNative.setTsBandParams(b, AppState.tsThresholds[b], AppState.tsDrives[b], AppState.tsMixes[b] / 100f)
                    DspNative.setTsSatType(b, AppState.tsSatTypes[b])
                    DspNative.setTsDelta(b, false)
                }
                activeModulePresets[5] = "Cola de Fita & Graves Quentes (Warm Tape)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Ar Hi-Fi & Brilho de Master",
            tag = "Triode Air",
            description = "Harmônicos Triode cristalinos focados na banda alta (>3kHz) para dar acabamento cintilante de estúdio sem dureza.",
            apply = {
                AppState.tsBypass = false
                AppState.tsFreqLowMid = 280f
                AppState.tsFreqMidHigh = 3500f
                AppState.tsLookaheadMs = 1.5f
                AppState.tsAttackMs = 0.8f
                AppState.tsReleaseMs = 40.0f
                AppState.tsSensitivity = 1.2f

                AppState.tsSatTypes[0] = 0 // Tape
                AppState.tsSatTypes[1] = 7 // Soft Clip
                AppState.tsSatTypes[2] = 4 // Triode

                AppState.tsThresholds[0] = 0.10f
                AppState.tsThresholds[1] = 0.12f
                AppState.tsThresholds[2] = 0.25f

                AppState.tsDrives[0] = 0.8f
                AppState.tsDrives[1] = 1.0f
                AppState.tsDrives[2] = 3.2f

                DspNative.setTsBypass(false)
                DspNative.setTsFreqs(280f, 3500f)
                DspNative.setTsLookahead(1.5f)
                DspNative.setTsEnvelopeTimes(0.8f, 40.0f)
                DspNative.setTsSensitivity(1.2f)
                for (b in 0..2) {
                    DspNative.setTsBandParams(b, AppState.tsThresholds[b], AppState.tsDrives[b], AppState.tsMixes[b] / 100f)
                    DspNative.setTsSatType(b, AppState.tsSatTypes[b])
                    DspNative.setTsDelta(b, false)
                }
                activeModulePresets[5] = "Ar Hi-Fi & Brilho de Master"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Ataque Rápido & Punch Moderno",
            tag = "Fast Snap",
            description = "Lookahead preditivo e sensibilidade alta para destacar cada transiente percussivo com nitidez cirúrgica.",
            apply = {
                AppState.tsBypass = false
                AppState.tsFreqLowMid = 200f
                AppState.tsFreqMidHigh = 2600f
                AppState.tsLookaheadMs = 3.5f
                AppState.tsAttackMs = 0.5f
                AppState.tsReleaseMs = 35.0f
                AppState.tsSensitivity = 1.4f

                AppState.tsSatTypes[0] = 6 // Hard Clip
                AppState.tsSatTypes[1] = 5 // Punch
                AppState.tsSatTypes[2] = 2 // Diode

                AppState.tsThresholds[0] = 0.20f
                AppState.tsThresholds[1] = 0.25f
                AppState.tsThresholds[2] = 0.20f

                AppState.tsDrives[0] = 2.0f
                AppState.tsDrives[1] = 3.0f
                AppState.tsDrives[2] = 2.5f

                DspNative.setTsBypass(false)
                DspNative.setTsFreqs(200f, 2600f)
                DspNative.setTsLookahead(3.5f)
                DspNative.setTsEnvelopeTimes(0.5f, 35.0f)
                DspNative.setTsSensitivity(1.4f)
                for (b in 0..2) {
                    DspNative.setTsBandParams(b, AppState.tsThresholds[b], AppState.tsDrives[b], AppState.tsMixes[b] / 100f)
                    DspNative.setTsSatType(b, AppState.tsSatTypes[b])
                    DspNative.setTsDelta(b, false)
                }
                activeModulePresets[5] = "Ataque Rápido & Punch Moderno"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 6. Stereo Imager Presets
    // ==========================================
    val imagerPresets = listOf(
        ModulePreset(
            name = "Master Aberta & Ar (Wide Air Master)",
            tag = "Wide & Solid",
            description = "Monomaker travando os graves em 120Hz para compatibilidade mono perfeita, médios naturais (100%) e agudos ampliados em 140% para sensação panorâmica.",
            apply = {
                AppState.imBypass = false
                AppState.imFreqLowMid = 0.28f
                AppState.imFreqMidHigh = 0.65f
                AppState.imMonomaker = 0.40f // ~120Hz
                AppState.imWidth[0] = 0.45f // 90%
                AppState.imWidth[1] = 0.52f // 104%
                AppState.imWidth[2] = 0.70f // 140%

                DspNative.setImagerBypass(false)
                val lmf = 20f * Math.pow(10.0, (0.28 * 3.0)).toFloat()
                val mhf = 20f * Math.pow(10.0, (0.65 * 3.0)).toFloat()
                DspNative.setImagerCrossovers(lmf, mhf)
                DspNative.setImagerMonomaker(0.40f * 300f)
                for (b in 0..2) DspNative.setImagerBandWidth(b, AppState.imWidth[b] * 2f)
                activeModulePresets[6] = "Master Aberta & Ar (Wide Air Master)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Mix de Clube Firme (Tight Club Mix)",
            tag = "Club / SoundSystem",
            description = "Monomaker firme em 180Hz para sistemas de som potentes, centro com máxima energia e agudos com abertura controlada (115%).",
            apply = {
                AppState.imBypass = false
                AppState.imFreqLowMid = 0.32f
                AppState.imFreqMidHigh = 0.60f
                AppState.imMonomaker = 0.60f // ~180Hz
                AppState.imWidth[0] = 0.40f // 80%
                AppState.imWidth[1] = 0.50f // 100%
                AppState.imWidth[2] = 0.58f // 116%

                DspNative.setImagerBypass(false)
                val lmf = 20f * Math.pow(10.0, (0.32 * 3.0)).toFloat()
                val mhf = 20f * Math.pow(10.0, (0.60 * 3.0)).toFloat()
                DspNative.setImagerCrossovers(lmf, mhf)
                DspNative.setImagerMonomaker(0.60f * 300f)
                for (b in 0..2) DspNative.setImagerBandWidth(b, AppState.imWidth[b] * 2f)
                activeModulePresets[6] = "Mix de Clube Firme (Tight Club Mix)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Imersão Espacial (Spatial Immersion)",
            tag = "3D Width",
            description = "Abertura generosa em médios (125%) e agudos (150%) para criar uma experiência auditiva cinematográfica e envolvente.",
            apply = {
                AppState.imBypass = false
                AppState.imFreqLowMid = 0.25f
                AppState.imFreqMidHigh = 0.62f
                AppState.imMonomaker = 0.30f // ~90Hz
                AppState.imWidth[0] = 0.50f // 100%
                AppState.imWidth[1] = 0.62f // 124%
                AppState.imWidth[2] = 0.75f // 150%

                DspNative.setImagerBypass(false)
                val lmf = 20f * Math.pow(10.0, (0.25 * 3.0)).toFloat()
                val mhf = 20f * Math.pow(10.0, (0.62 * 3.0)).toFloat()
                DspNative.setImagerCrossovers(lmf, mhf)
                DspNative.setImagerMonomaker(0.30f * 300f)
                for (b in 0..2) DspNative.setImagerBandWidth(b, AppState.imWidth[b] * 2f)
                activeModulePresets[6] = "Imersão Espacial (Spatial Immersion)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Checagem Mono & Foco Central",
            tag = "Mono Check",
            description = "Foca todo o corpo da mixagem no centro com monomaker elevado para audição crítica de coerência de fase e cancelamento.",
            apply = {
                AppState.imBypass = false
                AppState.imFreqLowMid = 0.35f
                AppState.imFreqMidHigh = 0.70f
                AppState.imMonomaker = 0.85f // ~255Hz
                AppState.imWidth[0] = 0.35f // 70%
                AppState.imWidth[1] = 0.45f // 90%
                AppState.imWidth[2] = 0.50f // 100%

                DspNative.setImagerBypass(false)
                val lmf = 20f * Math.pow(10.0, (0.35 * 3.0)).toFloat()
                val mhf = 20f * Math.pow(10.0, (0.70 * 3.0)).toFloat()
                DspNative.setImagerCrossovers(lmf, mhf)
                DspNative.setImagerMonomaker(0.85f * 300f)
                for (b in 0..2) DspNative.setImagerBandWidth(b, AppState.imWidth[b] * 2f)
                activeModulePresets[6] = "Checagem Mono & Foco Central"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 7. Gullfoss Dynamic Spectral Equalizer Presets
    // ==========================================
    val fftxPresets = listOf(
        ModulePreset(
            name = "Mastering Clarity & Balance",
            tag = "Gullfoss Balanced",
            description = "Equilíbrio espectral inteligente para masterização: atenua acúmulo de ressonâncias caóticas e desmascara detalhes escondidos com linear phase ultra transparente.",
            apply = {
                AppState.fftxBypass = false
                AppState.fftxTame = 0.35f
                AppState.fftxRecover = 0.30f
                AppState.fftxBoost = 0.15f
                AppState.fftxThreshold = -32.0f
                AppState.fftxAttackMs = 20.0f
                AppState.fftxReleaseMs = 80.0f
                AppState.fftxMix = 1.0f
                AppState.fftxLowFreq = 20f
                AppState.fftxHighFreq = 20000f
                AppState.fftxSharpness = 1.2f
                AppState.fftxLookaheadMs = 12.0f
                AppState.fftxOversampling = 2

                DspNative.setFftXBypass(false)
                DspNative.setFftXTame(0.35f)
                DspNative.setFftXRecover(0.30f)
                DspNative.setFftXBoost(0.15f)
                DspNative.setFftXThreshold(-32.0f)
                DspNative.setFftXAttack(20.0f)
                DspNative.setFftXRelease(80.0f)
                DspNative.setFftXMix(1.0f)
                DspNative.setFftXFilterBand(20f, 20000f)
                DspNative.setFftXSharpness(1.2f)
                DspNative.setFftXLookahead(12.0f)
                DspNative.setFftXOversampling(2)
                activeModulePresets[7] = "Mastering Clarity & Balance"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Anti-Aspereza / De-Harsh (Tame Highs)",
            tag = "3.5kHz - 12.0kHz",
            description = "Atenua agressividade, 'S' sibilantes estridentes e ressonâncias cortantes de pratos e vocais com ataque ágil e alta seletividade espectral.",
            apply = {
                AppState.fftxBypass = false
                AppState.fftxTame = 0.65f
                AppState.fftxRecover = 0.10f
                AppState.fftxBoost = -0.10f
                AppState.fftxThreshold = -36.0f
                AppState.fftxAttackMs = 10.0f
                AppState.fftxReleaseMs = 50.0f
                AppState.fftxMix = 1.0f
                AppState.fftxLowFreq = 3500f
                AppState.fftxHighFreq = 14000f
                AppState.fftxSharpness = 2.8f
                AppState.fftxLookaheadMs = 10.0f
                AppState.fftxOversampling = 2

                DspNative.setFftXBypass(false)
                DspNative.setFftXTame(0.65f)
                DspNative.setFftXRecover(0.10f)
                DspNative.setFftXBoost(-0.10f)
                DspNative.setFftXThreshold(-36.0f)
                DspNative.setFftXAttack(10.0f)
                DspNative.setFftXRelease(50.0f)
                DspNative.setFftXMix(1.0f)
                DspNative.setFftXFilterBand(3500f, 14000f)
                DspNative.setFftXSharpness(2.8f)
                DspNative.setFftXLookahead(10.0f)
                DspNative.setFftXOversampling(2)
                activeModulePresets[7] = "Anti-Aspereza / De-Harsh (Tame Highs)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Vocal Detail & Air Recovery",
            tag = "Recover Masked Details",
            description = "Restaura elementos sutis e nuances vocais encobertos pela mixagem, trazendo presença 'arejada' e profundidade tridimensional.",
            apply = {
                AppState.fftxBypass = false
                AppState.fftxTame = 0.20f
                AppState.fftxRecover = 0.55f
                AppState.fftxBoost = 0.35f
                AppState.fftxThreshold = -40.0f
                AppState.fftxAttackMs = 25.0f
                AppState.fftxReleaseMs = 120.0f
                AppState.fftxMix = 1.0f
                AppState.fftxLowFreq = 800f
                AppState.fftxHighFreq = 18000f
                AppState.fftxSharpness = 1.5f
                AppState.fftxLookaheadMs = 10.0f
                AppState.fftxOversampling = 2

                DspNative.setFftXBypass(false)
                DspNative.setFftXTame(0.20f)
                DspNative.setFftXRecover(0.55f)
                DspNative.setFftXBoost(0.35f)
                DspNative.setFftXThreshold(-40.0f)
                DspNative.setFftXAttack(25.0f)
                DspNative.setFftXRelease(120.0f)
                DspNative.setFftXMix(1.0f)
                DspNative.setFftXFilterBand(800f, 18000f)
                DspNative.setFftXSharpness(1.5f)
                DspNative.setFftXLookahead(10.0f)
                DspNative.setFftXOversampling(2)
                activeModulePresets[7] = "Vocal Detail & Air Recovery"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Anti-Mudez / De-Mud Cleaner",
            tag = "120Hz - 600Hz",
            description = "Elimina acúmulo de lama e embolamento na região grave-média, desmascarando a transição entre subgraves e corpo harmônico dos instrumentos.",
            apply = {
                AppState.fftxBypass = false
                AppState.fftxTame = 0.50f
                AppState.fftxRecover = 0.25f
                AppState.fftxBoost = 0.0f
                AppState.fftxThreshold = -30.0f
                AppState.fftxAttackMs = 30.0f
                AppState.fftxReleaseMs = 90.0f
                AppState.fftxMix = 1.0f
                AppState.fftxLowFreq = 120f
                AppState.fftxHighFreq = 600f
                AppState.fftxSharpness = 2.0f
                AppState.fftxLookaheadMs = 12.0f
                AppState.fftxOversampling = 2

                DspNative.setFftXBypass(false)
                DspNative.setFftXTame(0.50f)
                DspNative.setFftXRecover(0.25f)
                DspNative.setFftXBoost(0.0f)
                DspNative.setFftXThreshold(-30.0f)
                DspNative.setFftXAttack(30.0f)
                DspNative.setFftXRelease(90.0f)
                DspNative.setFftXMix(1.0f)
                DspNative.setFftXFilterBand(120f, 600f)
                DspNative.setFftXSharpness(2.0f)
                DspNative.setFftXLookahead(12.0f)
                DspNative.setFftXOversampling(2)
                activeModulePresets[7] = "Anti-Mudez / De-Mud Cleaner"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Cola & Polimento Geral de Master",
            tag = "Full Spectrum Glue",
            description = "Equalização espectral dinâmica global contínua para homogeneizar a resposta, amarrar a faixa inteira e garantir compatibilidade sonora em qualquer sistema.",
            apply = {
                AppState.fftxBypass = false
                AppState.fftxTame = 0.30f
                AppState.fftxRecover = 0.30f
                AppState.fftxBoost = 0.10f
                AppState.fftxThreshold = -28.0f
                AppState.fftxAttackMs = 15.0f
                AppState.fftxReleaseMs = 70.0f
                AppState.fftxMix = 0.85f
                AppState.fftxLowFreq = 30f
                AppState.fftxHighFreq = 19000f
                AppState.fftxSharpness = 1.0f
                AppState.fftxLookaheadMs = 15.0f
                AppState.fftxOversampling = 2

                DspNative.setFftXBypass(false)
                DspNative.setFftXTame(0.30f)
                DspNative.setFftXRecover(0.30f)
                DspNative.setFftXBoost(0.10f)
                DspNative.setFftXThreshold(-28.0f)
                DspNative.setFftXAttack(15.0f)
                DspNative.setFftXRelease(70.0f)
                DspNative.setFftXMix(0.85f)
                DspNative.setFftXFilterBand(30f, 19000f)
                DspNative.setFftXSharpness(1.0f)
                DspNative.setFftXLookahead(15.0f)
                DspNative.setFftXOversampling(2)
                activeModulePresets[7] = "Cola & Polimento Geral de Master"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 8. MB Dynamics (FabFilter Pro-MB Style) Presets
    // ==========================================
    val mbDynamicsPresets = listOf(
        ModulePreset(
            name = "Cola Transparente de Master (Pro-MB Glue)",
            tag = "Mastering / Glue",
            description = "Compressão sutil e musical de 3 bandas (crossovers em 250Hz e 3kHz) com ratios moderados e auto makeup para unir e amaciar a masterização.",
            apply = {
                AppState.mbDynBypass = false
                AppState.mbDynFreqLowMid = 250f
                AppState.mbDynFreqMidHigh = 3000f
                AppState.mbDynLookaheadMs = 3.0f
                AppState.mbDynLookaheadEnabled = true
                AppState.mbDynStereoLink = 1.0f

                val threshs = listOf(-18f, -16f, -20f)
                val ratios = listOf(1.8f, 1.4f, 1.6f)
                val attacks = listOf(30f, 20f, 10f)
                val releases = listOf(150f, 100f, 80f)
                val knees = listOf(6f, 6f, 4f)

                for (i in 0..2) {
                    AppState.mbDynModes[i] = 0 // Compression
                    AppState.mbDynThresholds[i] = threshs[i]
                    AppState.mbDynRatios[i] = ratios[i]
                    AppState.mbDynRanges[i] = -6f
                    AppState.mbDynAttacks[i] = attacks[i]
                    AppState.mbDynReleases[i] = releases[i]
                    AppState.mbDynGains[i] = 0f
                    AppState.mbDynKnees[i] = knees[i]
                    AppState.mbDynBypasses[i] = false
                    AppState.mbDynSolos[i] = false
                    AppState.mbDynMutes[i] = false
                    AppState.mbDynAutoMakeups[i] = true

                    DspNative.setMBDynamicsBandMode(i, 0)
                    DspNative.setMBDynamicsBandThreshold(i, threshs[i])
                    DspNative.setMBDynamicsBandRatio(i, ratios[i])
                    DspNative.setMBDynamicsBandRange(i, -6f)
                    DspNative.setMBDynamicsBandAttack(i, attacks[i])
                    DspNative.setMBDynamicsBandRelease(i, releases[i])
                    DspNative.setMBDynamicsBandGain(i, 0f)
                    DspNative.setMBDynamicsBandKnee(i, knees[i])
                    DspNative.setMBDynamicsBandBypass(i, false)
                    DspNative.setMBDynamicsBandSolo(i, false)
                    DspNative.setMBDynamicsBandMute(i, false)
                    DspNative.setMBDynamicsAutoMakeup(i, true)
                }

                DspNative.setMBDynamicsCrossoverLowMid(250f)
                DspNative.setMBDynamicsCrossoverMidHigh(3000f)
                DspNative.setMBDynamicsLookahead(3.0f, true)
                DspNative.setMBDynamicsStereoLink(1.0f)
                DspNative.setMBDynamicsBypass(false)

                activeModulePresets[8] = "Cola Transparente de Master (Pro-MB Glue)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Controle de Graves & Sub Punch",
            tag = "Low-End / Tight Sub",
            description = "Foco total na contenção dinâmica do subgrave (<200Hz) evitando embolamento, médios abertos e ar nos agudos.",
            apply = {
                AppState.mbDynBypass = false
                AppState.mbDynFreqLowMid = 180f
                AppState.mbDynFreqMidHigh = 2500f
                AppState.mbDynLookaheadMs = 4.0f
                AppState.mbDynLookaheadEnabled = true
                AppState.mbDynStereoLink = 1.0f

                val threshs = listOf(-14f, -18f, -16f)
                val ratios = listOf(3.5f, 1.3f, 1.5f)
                val attacks = listOf(15f, 25f, 10f)
                val releases = listOf(80f, 120f, 60f)

                for (i in 0..2) {
                    AppState.mbDynModes[i] = 0
                    AppState.mbDynThresholds[i] = threshs[i]
                    AppState.mbDynRatios[i] = ratios[i]
                    AppState.mbDynRanges[i] = -8f
                    AppState.mbDynAttacks[i] = attacks[i]
                    AppState.mbDynReleases[i] = releases[i]
                    AppState.mbDynGains[i] = if (i == 0) 1.0f else 0f
                    AppState.mbDynKnees[i] = 4f
                    AppState.mbDynBypasses[i] = false
                    AppState.mbDynSolos[i] = false
                    AppState.mbDynMutes[i] = false
                    AppState.mbDynAutoMakeups[i] = (i == 0)

                    DspNative.setMBDynamicsBandMode(i, 0)
                    DspNative.setMBDynamicsBandThreshold(i, threshs[i])
                    DspNative.setMBDynamicsBandRatio(i, ratios[i])
                    DspNative.setMBDynamicsBandRange(i, -8f)
                    DspNative.setMBDynamicsBandAttack(i, attacks[i])
                    DspNative.setMBDynamicsBandRelease(i, releases[i])
                    DspNative.setMBDynamicsBandGain(i, if (i == 0) 1.0f else 0f)
                    DspNative.setMBDynamicsBandKnee(i, 4f)
                    DspNative.setMBDynamicsBandBypass(i, false)
                    DspNative.setMBDynamicsBandSolo(i, false)
                    DspNative.setMBDynamicsBandMute(i, false)
                    DspNative.setMBDynamicsAutoMakeup(i, (i == 0))
                }

                DspNative.setMBDynamicsCrossoverLowMid(180f)
                DspNative.setMBDynamicsCrossoverMidHigh(2500f)
                DspNative.setMBDynamicsLookahead(4.0f, true)
                DspNative.setMBDynamicsStereoLink(1.0f)
                DspNative.setMBDynamicsBypass(false)

                activeModulePresets[8] = "Controle de Graves & Sub Punch"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Nivelador Vocal & Presença na Master",
            tag = "Vocal / Mid Focus",
            description = "Suaviza flutuações excessivas na região média (300Hz-3.5kHz) onde residem vozes e guitarras, mantendo o vocal firme na frente do mix.",
            apply = {
                AppState.mbDynBypass = false
                AppState.mbDynFreqLowMid = 300f
                AppState.mbDynFreqMidHigh = 3500f
                AppState.mbDynLookaheadMs = 2.5f
                AppState.mbDynLookaheadEnabled = true
                AppState.mbDynStereoLink = 1.0f

                val threshs = listOf(-20f, -22f, -18f)
                val ratios = listOf(1.5f, 3.0f, 1.8f)
                val attacks = listOf(35f, 8f, 12f)
                val releases = listOf(140f, 60f, 70f)

                for (i in 0..2) {
                    AppState.mbDynModes[i] = 0
                    AppState.mbDynThresholds[i] = threshs[i]
                    AppState.mbDynRatios[i] = ratios[i]
                    AppState.mbDynRanges[i] = -6f
                    AppState.mbDynAttacks[i] = attacks[i]
                    AppState.mbDynReleases[i] = releases[i]
                    AppState.mbDynGains[i] = if (i == 1) 0.8f else 0f
                    AppState.mbDynKnees[i] = 5f
                    AppState.mbDynBypasses[i] = false
                    AppState.mbDynSolos[i] = false
                    AppState.mbDynMutes[i] = false
                    AppState.mbDynAutoMakeups[i] = true

                    DspNative.setMBDynamicsBandMode(i, 0)
                    DspNative.setMBDynamicsBandThreshold(i, threshs[i])
                    DspNative.setMBDynamicsBandRatio(i, ratios[i])
                    DspNative.setMBDynamicsBandRange(i, -6f)
                    DspNative.setMBDynamicsBandAttack(i, attacks[i])
                    DspNative.setMBDynamicsBandRelease(i, releases[i])
                    DspNative.setMBDynamicsBandGain(i, if (i == 1) 0.8f else 0f)
                    DspNative.setMBDynamicsBandKnee(i, 5f)
                    DspNative.setMBDynamicsBandBypass(i, false)
                    DspNative.setMBDynamicsBandSolo(i, false)
                    DspNative.setMBDynamicsBandMute(i, false)
                    DspNative.setMBDynamicsAutoMakeup(i, true)
                }

                DspNative.setMBDynamicsCrossoverLowMid(300f)
                DspNative.setMBDynamicsCrossoverMidHigh(3500f)
                DspNative.setMBDynamicsLookahead(2.5f, true)
                DspNative.setMBDynamicsStereoLink(1.0f)
                DspNative.setMBDynamicsBypass(false)

                activeModulePresets[8] = "Nivelador Vocal & Presença na Master"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "De-Esser Dinâmico & Ar Sedoso",
            tag = "De-Ess / High Polish",
            description = "Atua como um de-esser cirúrgico e de alta fidelidade em frequências acima de 4.5kHz com ataque ultra rápido (2ms), eliminando estridências sem fechar o som.",
            apply = {
                AppState.mbDynBypass = false
                AppState.mbDynFreqLowMid = 250f
                AppState.mbDynFreqMidHigh = 4500f
                AppState.mbDynLookaheadMs = 2.0f
                AppState.mbDynLookaheadEnabled = true
                AppState.mbDynStereoLink = 1.0f

                for (i in 0..1) {
                    AppState.mbDynModes[i] = 0
                    AppState.mbDynThresholds[i] = -24f
                    AppState.mbDynRatios[i] = 1.2f
                    AppState.mbDynRanges[i] = -4f
                    AppState.mbDynAttacks[i] = 40f
                    AppState.mbDynReleases[i] = 150f
                    AppState.mbDynGains[i] = 0f
                    AppState.mbDynKnees[i] = 6f
                    AppState.mbDynBypasses[i] = false
                    AppState.mbDynSolos[i] = false
                    AppState.mbDynMutes[i] = false
                    AppState.mbDynAutoMakeups[i] = false

                    DspNative.setMBDynamicsBandMode(i, 0)
                    DspNative.setMBDynamicsBandThreshold(i, -24f)
                    DspNative.setMBDynamicsBandRatio(i, 1.2f)
                    DspNative.setMBDynamicsBandRange(i, -4f)
                    DspNative.setMBDynamicsBandAttack(i, 40f)
                    DspNative.setMBDynamicsBandRelease(i, 150f)
                    DspNative.setMBDynamicsBandGain(i, 0f)
                    DspNative.setMBDynamicsBandKnee(i, 6f)
                    DspNative.setMBDynamicsBandBypass(i, false)
                    DspNative.setMBDynamicsBandSolo(i, false)
                    DspNative.setMBDynamicsBandMute(i, false)
                    DspNative.setMBDynamicsAutoMakeup(i, false)
                }

                // High band (De-Esser)
                AppState.mbDynModes[2] = 0
                AppState.mbDynThresholds[2] = -24f
                AppState.mbDynRatios[2] = 5.0f
                AppState.mbDynRanges[2] = -10f
                AppState.mbDynAttacks[2] = 2.0f
                AppState.mbDynReleases[2] = 35.0f
                AppState.mbDynGains[2] = 0f
                AppState.mbDynKnees[2] = 3f
                AppState.mbDynBypasses[2] = false
                AppState.mbDynSolos[2] = false
                AppState.mbDynMutes[2] = false
                AppState.mbDynAutoMakeups[2] = false

                DspNative.setMBDynamicsBandMode(2, 0)
                DspNative.setMBDynamicsBandThreshold(2, -24f)
                DspNative.setMBDynamicsBandRatio(2, 5.0f)
                DspNative.setMBDynamicsBandRange(2, -10f)
                DspNative.setMBDynamicsBandAttack(2, 2.0f)
                DspNative.setMBDynamicsBandRelease(2, 35.0f)
                DspNative.setMBDynamicsBandGain(2, 0f)
                DspNative.setMBDynamicsBandKnee(2, 3f)
                DspNative.setMBDynamicsBandBypass(2, false)
                DspNative.setMBDynamicsBandSolo(2, false)
                DspNative.setMBDynamicsBandMute(2, false)
                DspNative.setMBDynamicsAutoMakeup(2, false)

                DspNative.setMBDynamicsCrossoverLowMid(250f)
                DspNative.setMBDynamicsCrossoverMidHigh(4500f)
                DspNative.setMBDynamicsLookahead(2.0f, true)
                DspNative.setMBDynamicsStereoLink(1.0f)
                DspNative.setMBDynamicsBypass(false)

                activeModulePresets[8] = "De-Esser Dinâmico & Ar Sedoso"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Punch Comercial & Master EDM",
            tag = "Commercial / Punch",
            description = "Pressão máxima e controle de transientes para masterizações comerciais pesadas, maximizando o volume percebido com total controle de distorção.",
            apply = {
                AppState.mbDynBypass = false
                AppState.mbDynFreqLowMid = 200f
                AppState.mbDynFreqMidHigh = 3200f
                AppState.mbDynLookaheadMs = 4.5f
                AppState.mbDynLookaheadEnabled = true
                AppState.mbDynStereoLink = 1.0f

                val threshs = listOf(-16f, -14f, -18f)
                val ratios = listOf(4.0f, 2.5f, 2.0f)
                val attacks = listOf(20f, 15f, 5f)
                val releases = listOf(100f, 80f, 50f)
                val gains = listOf(0.5f, 0.5f, 0.5f)

                for (i in 0..2) {
                    AppState.mbDynModes[i] = 0
                    AppState.mbDynThresholds[i] = threshs[i]
                    AppState.mbDynRatios[i] = ratios[i]
                    AppState.mbDynRanges[i] = -12f
                    AppState.mbDynAttacks[i] = attacks[i]
                    AppState.mbDynReleases[i] = releases[i]
                    AppState.mbDynGains[i] = gains[i]
                    AppState.mbDynKnees[i] = 4f
                    AppState.mbDynBypasses[i] = false
                    AppState.mbDynSolos[i] = false
                    AppState.mbDynMutes[i] = false
                    AppState.mbDynAutoMakeups[i] = true

                    DspNative.setMBDynamicsBandMode(i, 0)
                    DspNative.setMBDynamicsBandThreshold(i, threshs[i])
                    DspNative.setMBDynamicsBandRatio(i, ratios[i])
                    DspNative.setMBDynamicsBandRange(i, -12f)
                    DspNative.setMBDynamicsBandAttack(i, attacks[i])
                    DspNative.setMBDynamicsBandRelease(i, releases[i])
                    DspNative.setMBDynamicsBandGain(i, gains[i])
                    DspNative.setMBDynamicsBandKnee(i, 4f)
                    DspNative.setMBDynamicsBandBypass(i, false)
                    DspNative.setMBDynamicsBandSolo(i, false)
                    DspNative.setMBDynamicsBandMute(i, false)
                    DspNative.setMBDynamicsAutoMakeup(i, true)
                }

                DspNative.setMBDynamicsCrossoverLowMid(200f)
                DspNative.setMBDynamicsCrossoverMidHigh(3200f)
                DspNative.setMBDynamicsLookahead(4.5f, true)
                DspNative.setMBDynamicsStereoLink(1.0f)
                DspNative.setMBDynamicsBypass(false)

                activeModulePresets[8] = "Punch Comercial & Master EDM"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 9. JSFX Script Plugin Presets
    // ==========================================
    val jsfxPresets = listOf(
        ModulePreset(
            name = "Mastering Lush Reverb & Space",
            tag = "Reverb / Space",
            description = "Processador de reverberação estéreo de alta densidade com modelagem de reflexões, damping e difusão.",
            apply = {
                val tmpl = JsfxEngine.templates[0]
                AppState.jsfxBypass = false
                AppState.jsfxLoadedScriptName = tmpl.filename
                AppState.jsfxScriptCode = tmpl.code
                AppState.jsfxIsCompiled = true
                val parsed = JsfxEngine.parseSliders(tmpl.code)
                AppState.jsfxSliders.clear()
                AppState.jsfxSliders.addAll(parsed)
                activeModulePresets[9] = tmpl.name
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Tube Warm Saturation",
            tag = "Saturation / Harmonics",
            description = "Saturação analógica suave com modelagem harmônica de válvulas para calor e espessura na masterização.",
            apply = {
                val tmpl = JsfxEngine.templates[1]
                AppState.jsfxBypass = false
                AppState.jsfxLoadedScriptName = tmpl.filename
                AppState.jsfxScriptCode = tmpl.code
                AppState.jsfxIsCompiled = true
                val parsed = JsfxEngine.parseSliders(tmpl.code)
                AppState.jsfxSliders.clear()
                AppState.jsfxSliders.addAll(parsed)
                activeModulePresets[9] = tmpl.name
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Stereo Haas & Air Widener",
            tag = "Stereo / Space",
            description = "Efeito psicoacústico de Haas e abertura estéreo M/S com micro-delay transparente.",
            apply = {
                val tmpl = JsfxEngine.templates[2]
                AppState.jsfxBypass = false
                AppState.jsfxLoadedScriptName = tmpl.filename
                AppState.jsfxScriptCode = tmpl.code
                AppState.jsfxIsCompiled = true
                val parsed = JsfxEngine.parseSliders(tmpl.code)
                AppState.jsfxSliders.clear()
                AppState.jsfxSliders.addAll(parsed)
                activeModulePresets[9] = tmpl.name
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Mastering Tilt EQ",
            tag = "EQ / Tonal Balance",
            description = "Equalizador de balanço espectral Tilt em torno de uma frequência central pivotante.",
            apply = {
                val tmpl = JsfxEngine.templates[3]
                AppState.jsfxBypass = false
                AppState.jsfxLoadedScriptName = tmpl.filename
                AppState.jsfxScriptCode = tmpl.code
                AppState.jsfxIsCompiled = true
                val parsed = JsfxEngine.parseSliders(tmpl.code)
                AppState.jsfxSliders.clear()
                AppState.jsfxSliders.addAll(parsed)
                activeModulePresets[9] = tmpl.name
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Sub-Bass Harmonic Exciter",
            tag = "Bass / Exciter",
            description = "Geração harmônica para sub-graves, aumentando a tradução em fones e caixas pequenas.",
            apply = {
                val tmpl = JsfxEngine.templates[4]
                AppState.jsfxBypass = false
                AppState.jsfxLoadedScriptName = tmpl.filename
                AppState.jsfxScriptCode = tmpl.code
                AppState.jsfxIsCompiled = true
                val parsed = JsfxEngine.parseSliders(tmpl.code)
                AppState.jsfxSliders.clear()
                AppState.jsfxSliders.addAll(parsed)
                activeModulePresets[9] = tmpl.name
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 11. Montarbo DSP Pro (Mega Lo-Fi) Presets
    // ==========================================
    val montarboPresets = listOf(
        ModulePreset(
            name = "SP-404 Classic Lo-Fi (Mega Lo-Fi)",
            tag = "Lo-Fi / Vinyl",
            description = "Roland SP-404 style diode overdrive on high band, vinyl granular texture, warm tape mid saturation, and lookahead master limiter.",
            apply = {
                AppState.mbProBypass = false
                AppState.mbProLowMidFreq = 220f
                AppState.mbProMidHighFreq = 3200f
                AppState.mbProMasterMix = 1.0f
                AppState.mbProLimiterEnabled = true
                AppState.mbProLimiterCeiling = -0.1f
                AppState.mbProLimiterRelease = 50f

                AppState.mbProSaturation[0] = 0.25f
                AppState.mbProSaturation[1] = 0.40f
                AppState.mbProSaturation[2] = 0.68f

                AppState.mbProGranular[0] = 0.0f
                AppState.mbProGranular[1] = 0.10f
                AppState.mbProGranular[2] = 0.45f

                AppState.mbProCrunch[0] = 0.15f
                AppState.mbProCrunch[1] = 0.28f
                AppState.mbProCrunch[2] = 0.20f

                AppState.mbProMix[0] = 1.0f
                AppState.mbProMix[1] = 1.0f
                AppState.mbProMix[2] = 1.0f

                AppState.mbProBandBypass[0] = false
                AppState.mbProBandBypass[1] = false
                AppState.mbProBandBypass[2] = false

                syncMontarboNative()
                activeModulePresets[11] = "SP-404 Classic Lo-Fi (Mega Lo-Fi)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Sub-Bass & Punchy Tape Warmth",
            tag = "Warmth / Bass",
            description = "Deep sub saturation on lows, vintage analog tape body on mids, transparent highs with master ceiling protection.",
            apply = {
                AppState.mbProBypass = false
                AppState.mbProLowMidFreq = 180f
                AppState.mbProMidHighFreq = 4000f
                AppState.mbProMasterMix = 1.0f
                AppState.mbProLimiterEnabled = true
                AppState.mbProLimiterCeiling = -0.2f
                AppState.mbProLimiterRelease = 60f

                AppState.mbProSaturation[0] = 0.45f
                AppState.mbProSaturation[1] = 0.55f
                AppState.mbProSaturation[2] = 0.18f

                AppState.mbProGranular[0] = 0.0f
                AppState.mbProGranular[1] = 0.0f
                AppState.mbProGranular[2] = 0.05f

                AppState.mbProCrunch[0] = 0.30f
                AppState.mbProCrunch[1] = 0.35f
                AppState.mbProCrunch[2] = 0.05f

                AppState.mbProMix[0] = 1.0f
                AppState.mbProMix[1] = 1.0f
                AppState.mbProMix[2] = 1.0f

                AppState.mbProBandBypass[0] = false
                AppState.mbProBandBypass[1] = false
                AppState.mbProBandBypass[2] = false

                syncMontarboNative()
                activeModulePresets[11] = "Sub-Bass & Punchy Tape Warmth"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Granular Dust & Micro-Loops",
            tag = "Texture / Experimental",
            description = "Textured granular micro-loop clouds on mids and highs, giving an organic dusty vinyl shimmer.",
            apply = {
                AppState.mbProBypass = false
                AppState.mbProLowMidFreq = 300f
                AppState.mbProMidHighFreq = 3500f
                AppState.mbProMasterMix = 1.0f
                AppState.mbProLimiterEnabled = true
                AppState.mbProLimiterCeiling = -0.1f
                AppState.mbProLimiterRelease = 45f

                AppState.mbProSaturation[0] = 0.15f
                AppState.mbProSaturation[1] = 0.30f
                AppState.mbProSaturation[2] = 0.50f

                AppState.mbProGranular[0] = 0.10f
                AppState.mbProGranular[1] = 0.40f
                AppState.mbProGranular[2] = 0.65f

                AppState.mbProCrunch[0] = 0.10f
                AppState.mbProCrunch[1] = 0.15f
                AppState.mbProCrunch[2] = 0.15f

                AppState.mbProMix[0] = 1.0f
                AppState.mbProMix[1] = 1.0f
                AppState.mbProMix[2] = 1.0f

                AppState.mbProBandBypass[0] = false
                AppState.mbProBandBypass[1] = false
                AppState.mbProBandBypass[2] = false

                syncMontarboNative()
                activeModulePresets[11] = "Granular Dust & Micro-Loops"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Modern Air & Clean Master Polish",
            tag = "Mastering / Polish",
            description = "Subtle analog gloss and exciter drive on highs, controlled punch on lows, with pristine lookahead peak limiter.",
            apply = {
                AppState.mbProBypass = false
                AppState.mbProLowMidFreq = 250f
                AppState.mbProMidHighFreq = 5000f
                AppState.mbProMasterMix = 1.0f
                AppState.mbProLimiterEnabled = true
                AppState.mbProLimiterCeiling = -0.1f
                AppState.mbProLimiterRelease = 50f

                AppState.mbProSaturation[0] = 0.10f
                AppState.mbProSaturation[1] = 0.18f
                AppState.mbProSaturation[2] = 0.25f

                AppState.mbProGranular[0] = 0.0f
                AppState.mbProGranular[1] = 0.0f
                AppState.mbProGranular[2] = 0.0f

                AppState.mbProCrunch[0] = 0.05f
                AppState.mbProCrunch[1] = 0.10f
                AppState.mbProCrunch[2] = 0.05f

                AppState.mbProMix[0] = 1.0f
                AppState.mbProMix[1] = 1.0f
                AppState.mbProMix[2] = 1.0f

                AppState.mbProBandBypass[0] = false
                AppState.mbProBandBypass[1] = false
                AppState.mbProBandBypass[2] = false

                syncMontarboNative()
                activeModulePresets[11] = "Modern Air & Clean Master Polish"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Extreme Lo-Fi Crunch & Foldback",
            tag = "Heavy Lo-Fi / Crunch",
            description = "Maximum foldback distortion, heavy SP-404 drive on highs, aggressive granular texture.",
            apply = {
                AppState.mbProBypass = false
                AppState.mbProLowMidFreq = 250f
                AppState.mbProMidHighFreq = 3000f
                AppState.mbProMasterMix = 1.0f
                AppState.mbProLimiterEnabled = true
                AppState.mbProLimiterCeiling = -0.3f
                AppState.mbProLimiterRelease = 30f

                AppState.mbProSaturation[0] = 0.50f
                AppState.mbProSaturation[1] = 0.65f
                AppState.mbProSaturation[2] = 0.85f

                AppState.mbProGranular[0] = 0.20f
                AppState.mbProGranular[1] = 0.35f
                AppState.mbProGranular[2] = 0.55f

                AppState.mbProCrunch[0] = 0.45f
                AppState.mbProCrunch[1] = 0.55f
                AppState.mbProCrunch[2] = 0.60f

                AppState.mbProMix[0] = 1.0f
                AppState.mbProMix[1] = 1.0f
                AppState.mbProMix[2] = 1.0f

                AppState.mbProBandBypass[0] = false
                AppState.mbProBandBypass[1] = false
                AppState.mbProBandBypass[2] = false

                syncMontarboNative()
                activeModulePresets[11] = "Extreme Lo-Fi Crunch & Foldback"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 10. Transient Stereo Enhancer (TSE) Presets
    // ==========================================
    val tsePresets = listOf(
        ModulePreset(
            name = "Subtle High-End Air & Width",
            tag = "Master Air",
            description = "Alarga exclusivamente os transientes de pratos, shakers e ar nos agudos, mantendo o grave em mono sólido e o meio intocado.",
            apply = {
                AppState.tseBypass = false
                AppState.tseBandWidths[0] = 1.0f
                AppState.tseBandWidths[1] = 1.25f
                AppState.tseBandWidths[2] = 1.65f
                AppState.tsePhaseSafetyEnabled = true
                DspNative.setTSEBypass(false)
                DspNative.setTSELowMidFreq(AppState.tseLowMidFreq)
                DspNative.setTSEMidHighFreq(AppState.tseMidHighFreq)
                for (b in 0..2) DspNative.setTSEBandWidth(b, AppState.tseBandWidths[b])
                DspNative.setTSEPhaseSafetyEnabled(true)
                activeModulePresets[10] = "Subtle High-End Air & Width"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Dynamic Drum Snap Expander",
            tag = "Drums / Punch",
            description = "Abre os transientes médios da caixa e toms no estéreo a cada batida, criando sensação de amplitude dinâmica 3D sem perda de punch mono.",
            apply = {
                AppState.tseBypass = false
                AppState.tseBandWidths[0] = 1.0f
                AppState.tseBandWidths[1] = 1.70f
                AppState.tseBandWidths[2] = 1.50f
                AppState.tsePhaseSafetyEnabled = true
                DspNative.setTSEBypass(false)
                DspNative.setTSELowMidFreq(AppState.tseLowMidFreq)
                DspNative.setTSEMidHighFreq(AppState.tseMidHighFreq)
                for (b in 0..2) DspNative.setTSEBandWidth(b, AppState.tseBandWidths[b])
                DspNative.setTSEPhaseSafetyEnabled(true)
                activeModulePresets[10] = "Dynamic Drum Snap Expander"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Immersive Spatial Field",
            tag = "Spatial / Synth",
            description = "Alargamento estéreo expressivo em médios e agudos com salvaguarda de correlação de fase para evitar cancelamento em sistemas mono de celular.",
            apply = {
                AppState.tseBypass = false
                AppState.tseBandWidths[0] = 1.0f
                AppState.tseBandWidths[1] = 1.85f
                AppState.tseBandWidths[2] = 1.90f
                AppState.tsePhaseSafetyEnabled = true
                DspNative.setTSEBypass(false)
                DspNative.setTSELowMidFreq(AppState.tseLowMidFreq)
                DspNative.setTSEMidHighFreq(AppState.tseMidHighFreq)
                for (b in 0..2) DspNative.setTSEBandWidth(b, AppState.tseBandWidths[b])
                DspNative.setTSEPhaseSafetyEnabled(true)
                activeModulePresets[10] = "Immersive Spatial Field"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 12. IR Convolver Presets
    // ==========================================
    val irConvolverPresets = listOf(
        ModulePreset(
            name = "Studio Mastering Room A",
            tag = "Acoustic Space",
            description = "Ambiente sutil de sala de controle acústica de alto padrão para conferir coesão tridimensional e profundidade natural à master.",
            apply = {
                AppState.irConvolverBypass = false
                AppState.irConvolverGainDb = 0f
                AppState.irConvolverNormalize = true
                DspNative.setIrConvolverBypass(false)
                DspNative.setIrConvolverGain(0f)
                DspNative.setIrConvolverDryWetMix(0.18f)
                DspNative.setIrConvolverNormalize(true)
                activeModulePresets[12] = "Studio Mastering Room A"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Vintage Plate 140 Silk",
            tag = "Plate Reverb",
            description = "Decaimento suave de chapa analógica alemã com difusão sedosa em frequências altas para vocais e instrumentos acústicos.",
            apply = {
                AppState.irConvolverBypass = false
                AppState.irConvolverGainDb = 0f
                AppState.irConvolverNormalize = true
                DspNative.setIrConvolverBypass(false)
                DspNative.setIrConvolverGain(0f)
                DspNative.setIrConvolverDryWetMix(0.28f)
                DspNative.setIrConvolverNormalize(true)
                activeModulePresets[12] = "Vintage Plate 140 Silk"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Analog Console Preamp IR",
            tag = "Coloration",
            description = "Curva de resposta de impulso de console analógico britânico com saturação de transformador e transformações de fase mínima.",
            apply = {
                AppState.irConvolverBypass = false
                AppState.irConvolverGainDb = 0.5f
                AppState.irConvolverNormalize = true
                DspNative.setIrConvolverBypass(false)
                DspNative.setIrConvolverGain(0.5f)
                DspNative.setIrConvolverDryWetMix(0.40f)
                DspNative.setIrConvolverNormalize(true)
                activeModulePresets[12] = "Analog Console Preamp IR"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 13. V3 Spectral / Prismatic Dynamics Presets
    // ==========================================
    val v3SpectralPresets = listOf(
        ModulePreset(
            name = "Prismatic Dynamic Match",
            tag = "DSM V3 / Match",
            description = "Mapeamento espectral prismático com compressão dinâmica em 3 bandas, alinhando a curva de energia da música à assinatura de referências comerciais.",
            apply = {
                AppState.prismaticBypass = false
                AppState.prismaticLowThresh = 0.04f; AppState.prismaticLowRatio = 2.5f
                AppState.prismaticMidThresh = 0.05f; AppState.prismaticMidRatio = 2.0f
                AppState.prismaticHighThresh = 0.03f; AppState.prismaticHighRatio = 2.2f
                AppState.prismaticMix = 1.0f; AppState.prismaticOutputGainDb = 0f
                DspNative.setPrismaticBypass(false)
                DspNative.setPrismaticCrossovers(AppState.prismaticLowMidCrossover, AppState.prismaticMidHighCrossover)
                DspNative.setPrismaticMix(1.0f)
                DspNative.setPrismaticOutputGain(0f)
                activeModulePresets[13] = "Prismatic Dynamic Match"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Tame Low-End Resonance",
            tag = "Sub / Tight",
            description = "Compressão seletiva nos graves para controlar ressonâncias de 808 e bumbos descontrolados mantendo a definição dos médios intacta.",
            apply = {
                AppState.prismaticBypass = false
                AppState.prismaticLowThresh = 0.02f; AppState.prismaticLowRatio = 4.0f
                AppState.prismaticMidThresh = 0.08f; AppState.prismaticMidRatio = 1.5f
                AppState.prismaticHighThresh = 0.09f; AppState.prismaticHighRatio = 1.2f
                DspNative.setPrismaticBypass(false)
                DspNative.setPrismaticCrossovers(AppState.prismaticLowMidCrossover, AppState.prismaticMidHighCrossover)
                DspNative.setPrismaticMix(1.0f)
                activeModulePresets[13] = "Tame Low-End Resonance"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Crisp Air & Transient Lift",
            tag = "Air / Sparkle",
            description = "Expansão dinâmica suave na banda de altas frequências para dar brilho e abertura sem aspereza digital.",
            apply = {
                AppState.prismaticBypass = false
                AppState.prismaticLowThresh = 0.08f; AppState.prismaticLowRatio = 1.5f
                AppState.prismaticMidThresh = 0.06f; AppState.prismaticMidRatio = 1.8f
                AppState.prismaticHighThresh = 0.02f; AppState.prismaticHighRatio = 3.0f
                DspNative.setPrismaticBypass(false)
                DspNative.setPrismaticCrossovers(AppState.prismaticLowMidCrossover, AppState.prismaticMidHighCrossover)
                DspNative.setPrismaticMix(1.0f)
                activeModulePresets[13] = "Crisp Air & Transient Lift"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 15. Neural Transient Texture Presets
    // ==========================================
    val neuralTransientPresets = listOf(
        ModulePreset(
            name = "AI Punch & Snap Tightening",
            tag = "AI Punch",
            description = "Detecção neural de transientes com modo Punch ativo (+50%) e saturação híbrida analógica para baterias de alto impacto.",
            apply = {
                AppState.neuralTransientBypass = false
                AppState.neuralTransientSensitivity = 0.60f
                AppState.neuralTransientPunchEnabled = true
                AppState.neuralTransientPunchAmount = 0.55f
                AppState.neuralTransientSoftEnabled = false
                AppState.neuralTransientTextureEnabled = true
                AppState.neuralTransientTextureAmount = 0.30f
                AppState.neuralTransientSaturateEnabled = true
                AppState.neuralTransientSaturateModel = 6
                AppState.neuralTransientSaturateDrive = 0.35f
                DspNative.setNeuralTransientBypass(false)
                DspNative.setNeuralTransientSensitivity(0.60f)
                DspNative.setNeuralTransientPunchMode(true, 0.55f)
                DspNative.setNeuralTransientSoftMode(false, 0.0f)
                DspNative.setNeuralTransientTextureMode(true, 0.30f, 0.5f, 0.5f)
                DspNative.setNeuralTransientSaturateMode(true, 6, 0.35f, 0.5f)
                activeModulePresets[15] = "AI Punch & Snap Tightening"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Silky Smooth Softening",
            tag = "De-Harsh / Smooth",
            description = "Amacia transientes estridentes em gravações ríspidas, pratos agressivos ou percussões agressivas com inteligência espectral adaptativa.",
            apply = {
                AppState.neuralTransientBypass = false
                AppState.neuralTransientSensitivity = 0.50f
                AppState.neuralTransientPunchEnabled = false
                AppState.neuralTransientSoftEnabled = true
                AppState.neuralTransientSoftAmount = 0.60f
                AppState.neuralTransientTextureEnabled = false
                AppState.neuralTransientSaturateEnabled = false
                DspNative.setNeuralTransientBypass(false)
                DspNative.setNeuralTransientSensitivity(0.50f)
                DspNative.setNeuralTransientPunchMode(false, 0.0f)
                DspNative.setNeuralTransientSoftMode(true, 0.60f)
                activeModulePresets[15] = "Silky Smooth Softening"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Neural Texture Density",
            tag = "Micro-Texture",
            description = "Injeta micro-textura harmônica orgânica guiada por redes neurais nos momentos de transientes para corpo sonoro extra.",
            apply = {
                AppState.neuralTransientBypass = false
                AppState.neuralTransientSensitivity = 0.70f
                AppState.neuralTransientPunchEnabled = true
                AppState.neuralTransientPunchAmount = 0.35f
                AppState.neuralTransientTextureEnabled = true
                AppState.neuralTransientTextureAmount = 0.60f
                AppState.neuralTransientTextureDensity = 0.75f
                AppState.neuralTransientTextureCharacter = 0.65f
                AppState.neuralTransientSaturateEnabled = true
                AppState.neuralTransientSaturateModel = 3
                AppState.neuralTransientSaturateDrive = 0.40f
                DspNative.setNeuralTransientBypass(false)
                DspNative.setNeuralTransientTextureMode(true, 0.60f, 0.75f, 0.65f)
                activeModulePresets[15] = "Neural Texture Density"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 16. Spiff Texture (Spectral Transient) Presets
    // ==========================================
    val spiffTexturePresets = listOf(
        ModulePreset(
            name = "Surgical Snare & Kick Boost",
            tag = "Boost / Punch",
            description = "Boost espectral cirúrgico de transientes em bandas seletivas com reconstrução STFT overlap-add sem alterar o corpo do sustain.",
            apply = {
                AppState.spiffTextureBypass = false
                AppState.spiffTextureModoOperacao = 0 // BOOST
                AppState.spiffTextureModoAudicao = 0 // NORMAL
                AppState.spiffTextureProfundidade = 0.65f
                AppState.spiffTextureSensibilidadeBase = 0.55f
                AppState.spiffTextureAtaqueDecaimento = 0.50f
                AppState.spiffTextureModoSmartAtivo = true
                DspNative.setSpiffTextureBypass(false)
                DspNative.setSpiffTextureModoOperacao(0)
                DspNative.setSpiffTextureModoAudicao(0)
                DspNative.setSpiffTextureProfundidade(0.65f)
                DspNative.setSpiffTextureSensibilidade(0.55f)
                DspNative.setSpiffTextureAtaqueDecaimento(0.50f)
                DspNative.setSpiffTextureModoSmart(true)
                activeModulePresets[16] = "Surgical Snare & Kick Boost"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Gentle Transient Soften & De-Click",
            tag = "Cut / De-Click",
            description = "Corte espectral adaptativo de picos transientes pontiagudos e cliques de estúdio indesejados mantendo o brilho musical.",
            apply = {
                AppState.spiffTextureBypass = false
                AppState.spiffTextureModoOperacao = 1 // CUT
                AppState.spiffTextureModoAudicao = 0 // NORMAL
                AppState.spiffTextureProfundidade = 0.50f
                AppState.spiffTextureSensibilidadeBase = 0.60f
                AppState.spiffTextureAtaqueDecaimento = 0.40f
                AppState.spiffTextureModoSmartAtivo = true
                DspNative.setSpiffTextureBypass(false)
                DspNative.setSpiffTextureModoOperacao(1)
                DspNative.setSpiffTextureModoAudicao(0)
                DspNative.setSpiffTextureProfundidade(0.50f)
                DspNative.setSpiffTextureSensibilidade(0.60f)
                DspNative.setSpiffTextureAtaqueDecaimento(0.40f)
                DspNative.setSpiffTextureModoSmart(true)
                activeModulePresets[16] = "Gentle Transient Soften & De-Click"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Delta Transient Audition",
            tag = "Delta Solo",
            description = "Modo de audição Delta estrito que isola apenas os eventos transientes processados para monitoração cirúrgica.",
            apply = {
                AppState.spiffTextureBypass = false
                AppState.spiffTextureModoAudicao = 1 // DELTA
                DspNative.setSpiffTextureBypass(false)
                DspNative.setSpiffTextureModoAudicao(1)
                activeModulePresets[16] = "Delta Transient Audition"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 17. Vulf Compressor (Goodhertz / SP-303) Presets
    // ==========================================
    val vulfCompressorPresets = listOf(
        ModulePreset(
            name = "Vulf Classic SP-303",
            tag = "Signature Smash",
            description = "A clássica curva de compressão extrema do algoritmo Boss SP-303 Vinyl Sim com crunch analógico, wow & flutter e ducking de ruído.",
            apply = {
                AppState.vulfCompBypass = false
                AppState.vulfCompAmount = 0.70f
                AppState.vulfCompSpeed = 0.65f
                AppState.vulfCompMix = 1.0f
                AppState.vulfCompCrunch = 0.45f
                AppState.vulfCompWow = 0.25f
                AppState.vulfCompFlutter = 0.18f
                AppState.vulfCompNoise = 0.12f
                AppState.vulfCompNoiseMode = 1
                AppState.vulfCompNoiseDuck = 0.85f
                AppState.vulfCompLoss = 0.15f
                AppState.vulfCompHighCutHz = 16000f
                AppState.vulfCompLowCutHz = 35f
                AppState.vulfCompSidechainHpfHz = 100f
                AppState.vulfCompStereoLink = 0.85f
                AppState.vulfCompOutGainDb = 1.5f
                DspNative.setVulfCompressorBypass(false)
                DspNative.setVulfCompressorAllParams(
                    AppState.vulfCompAmount, AppState.vulfCompSpeed, AppState.vulfCompMix,
                    AppState.vulfCompCrunch, AppState.vulfCompWow, AppState.vulfCompFlutter,
                    AppState.vulfCompNoise, AppState.vulfCompNoiseMode, AppState.vulfCompNoiseDuck,
                    AppState.vulfCompLoss, AppState.vulfCompHighCutHz, AppState.vulfCompLowCutHz,
                    AppState.vulfCompSidechainHpfHz, AppState.vulfCompStereoLink,
                    AppState.vulfCompOutGainDb, AppState.vulfCompOversampling, AppState.vulfCompAnalogWarmth
                )
                activeModulePresets[17] = "Vulf Classic SP-303"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Tokyo Lo-Fi Beat",
            tag = "Lo-Fi / Vinyl",
            description = "Fita desgastada com warble marcante, ruído dinâmico de vinil e perda digital de 12-bit para batidas lo-fi e hip-hop autêntico.",
            apply = {
                AppState.vulfCompBypass = false
                AppState.vulfCompAmount = 0.55f
                AppState.vulfCompSpeed = 0.40f
                AppState.vulfCompMix = 0.90f
                AppState.vulfCompCrunch = 0.50f
                AppState.vulfCompWow = 0.40f
                AppState.vulfCompFlutter = 0.30f
                AppState.vulfCompNoise = 0.18f
                AppState.vulfCompNoiseMode = 1
                AppState.vulfCompNoiseDuck = 0.70f
                AppState.vulfCompLoss = 0.35f
                AppState.vulfCompHighCutHz = 12000f
                AppState.vulfCompLowCutHz = 50f
                AppState.vulfCompSidechainHpfHz = 120f
                AppState.vulfCompStereoLink = 0.50f
                AppState.vulfCompOutGainDb = 0.0f
                DspNative.setVulfCompressorBypass(false)
                DspNative.setVulfCompressorAllParams(
                    AppState.vulfCompAmount, AppState.vulfCompSpeed, AppState.vulfCompMix,
                    AppState.vulfCompCrunch, AppState.vulfCompWow, AppState.vulfCompFlutter,
                    AppState.vulfCompNoise, AppState.vulfCompNoiseMode, AppState.vulfCompNoiseDuck,
                    AppState.vulfCompLoss, AppState.vulfCompHighCutHz, AppState.vulfCompLowCutHz,
                    AppState.vulfCompSidechainHpfHz, AppState.vulfCompStereoLink,
                    AppState.vulfCompOutGainDb, AppState.vulfCompOversampling, AppState.vulfCompAnalogWarmth
                )
                activeModulePresets[17] = "Tokyo Lo-Fi Beat"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Beastie 808 Slam",
            tag = "Parallel Smash",
            description = "Compressão paralela de impacto estrondoso para 808s e baterias pesadas de trap e boom-bap moderno.",
            apply = {
                AppState.vulfCompBypass = false
                AppState.vulfCompAmount = 0.85f
                AppState.vulfCompSpeed = 0.80f
                AppState.vulfCompMix = 0.65f
                AppState.vulfCompCrunch = 0.60f
                AppState.vulfCompWow = 0.05f
                AppState.vulfCompFlutter = 0.05f
                AppState.vulfCompNoise = 0.02f
                AppState.vulfCompNoiseMode = 0
                AppState.vulfCompNoiseDuck = 0.90f
                AppState.vulfCompLoss = 0.0f
                AppState.vulfCompHighCutHz = 20000f
                AppState.vulfCompLowCutHz = 20f
                AppState.vulfCompSidechainHpfHz = 65f
                AppState.vulfCompStereoLink = 1.0f
                AppState.vulfCompOutGainDb = 3.0f
                DspNative.setVulfCompressorBypass(false)
                DspNative.setVulfCompressorAllParams(
                    AppState.vulfCompAmount, AppState.vulfCompSpeed, AppState.vulfCompMix,
                    AppState.vulfCompCrunch, AppState.vulfCompWow, AppState.vulfCompFlutter,
                    AppState.vulfCompNoise, AppState.vulfCompNoiseMode, AppState.vulfCompNoiseDuck,
                    AppState.vulfCompLoss, AppState.vulfCompHighCutHz, AppState.vulfCompLowCutHz,
                    AppState.vulfCompSidechainHpfHz, AppState.vulfCompStereoLink,
                    AppState.vulfCompOutGainDb, AppState.vulfCompOversampling, AppState.vulfCompAnalogWarmth
                )
                activeModulePresets[17] = "Beastie 808 Slam"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Cassette Warmth Glue",
            tag = "Tape Master",
            description = "Cola sutil de fita cassete analógica com aquecimento harmônico, leve flutter e resposta suave para o master bus.",
            apply = {
                AppState.vulfCompBypass = false
                AppState.vulfCompAmount = 0.35f
                AppState.vulfCompSpeed = 0.30f
                AppState.vulfCompMix = 1.0f
                AppState.vulfCompCrunch = 0.25f
                AppState.vulfCompWow = 0.15f
                AppState.vulfCompFlutter = 0.22f
                AppState.vulfCompNoise = 0.08f
                AppState.vulfCompNoiseMode = 0
                AppState.vulfCompNoiseDuck = 0.60f
                AppState.vulfCompLoss = 0.05f
                AppState.vulfCompHighCutHz = 17500f
                AppState.vulfCompLowCutHz = 25f
                AppState.vulfCompSidechainHpfHz = 80f
                AppState.vulfCompStereoLink = 0.90f
                AppState.vulfCompOutGainDb = 0.5f
                DspNative.setVulfCompressorBypass(false)
                DspNative.setVulfCompressorAllParams(
                    AppState.vulfCompAmount, AppState.vulfCompSpeed, AppState.vulfCompMix,
                    AppState.vulfCompCrunch, AppState.vulfCompWow, AppState.vulfCompFlutter,
                    AppState.vulfCompNoise, AppState.vulfCompNoiseMode, AppState.vulfCompNoiseDuck,
                    AppState.vulfCompLoss, AppState.vulfCompHighCutHz, AppState.vulfCompLowCutHz,
                    AppState.vulfCompSidechainHpfHz, AppState.vulfCompStereoLink,
                    AppState.vulfCompOutGainDb, AppState.vulfCompOversampling, AppState.vulfCompAnalogWarmth
                )
                activeModulePresets[17] = "Cassette Warmth Glue"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 18. Align (Stereo Phase Coherence & Alignment DSP) Presets
    // ==========================================
    val alignPresets = listOf(
        ModulePreset(
            name = "Smart Transparent Alignment",
            tag = "Auto / Mastering",
            description = "Ativa o motor de inteligência adaptativa de fase. Alinha automaticamente a coerência estéreo com preservação de 100% de largura estéreo e sem artefatos audíveis.",
            apply = {
                AppState.alignBypass = false
                AppState.alignSmartMode = true
                AppState.alignAutoAmount = 0.80f
                AppState.alignMonoLock = true
                AppState.alignOutGainDb = 0.0f
                AppState.alignBlend = 1.0f
                for (b in 0 until 6) {
                    AppState.alignBandStereoPreserve[b] = 1.0f
                    AppState.alignBandBypass[b] = false
                    DspNative.setAlignBandParams(b, AppState.alignBandPhaseShift[b], AppState.alignBandDelayMs[b], 1.0f, false)
                }
                DspNative.setAlignBypass(false)
                DspNative.setAlignSmartMode(true)
                DspNative.triggerAlignAutoAnalyze()
                DspNative.setAlignGlobalParams(0.80f, true, 0.0f, 1.0f)
                activeModulePresets[18] = "Smart Transparent Alignment"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Sub & Bass Mono Lock",
            tag = "Low-End / Safe",
            description = "Bloqueia a fase nas frequências sub-graves (<250 Hz) eliminando cancelamento destrutivo em sistemas de PA e mono, mantendo médios e agudos abertos e tridimensionais.",
            apply = {
                AppState.alignBypass = false
                AppState.alignSmartMode = false
                AppState.alignMonoLock = true
                AppState.alignOutGainDb = 0.0f
                AppState.alignBlend = 1.0f
                AppState.alignBandPhaseShift[0] = 0.0f; AppState.alignBandDelayMs[0] = 0.0f; AppState.alignBandStereoPreserve[0] = 0.90f
                AppState.alignBandPhaseShift[1] = 0.0f; AppState.alignBandDelayMs[1] = 0.0f; AppState.alignBandStereoPreserve[1] = 0.95f
                for (b in 0 until 6) {
                    AppState.alignBandBypass[b] = false
                    DspNative.setAlignBandParams(b, AppState.alignBandPhaseShift[b], AppState.alignBandDelayMs[b], AppState.alignBandStereoPreserve[b], false)
                }
                DspNative.setAlignBypass(false)
                DspNative.setAlignSmartMode(false)
                DspNative.setAlignGlobalParams(0.75f, true, 0.0f, 1.0f)
                activeModulePresets[18] = "Sub & Bass Mono Lock"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Vocal & Lead Coherence",
            tag = "Vocals / Mid",
            description = "Alinha a fase das bandas médias (1kHz - 4kHz) para trazer vocais e instrumentos principais para o centro sem perder a espacialidade dos reverbs e delays estéreo.",
            apply = {
                AppState.alignBypass = false
                AppState.alignSmartMode = false
                AppState.alignMonoLock = true
                AppState.alignBandPhaseShift[3] = 0.0f
                AppState.alignBandDelayMs[3] = 0.0f
                AppState.alignBandStereoPreserve[3] = 0.85f
                for (b in 0 until 6) {
                    DspNative.setAlignBandParams(b, AppState.alignBandPhaseShift[b], AppState.alignBandDelayMs[b], AppState.alignBandStereoPreserve[b], AppState.alignBandBypass[b])
                }
                DspNative.setAlignBypass(false)
                DspNative.setAlignSmartMode(false)
                DspNative.setAlignGlobalParams(0.70f, true, 0.0f, 1.0f)
                activeModulePresets[18] = "Vocal & Lead Coherence"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Drum Overhead Phase Correction",
            tag = "Drums / Transient",
            description = "Correção de atraso fracionário de sub-amostras para overheads de bateria. Elimina o borramento de transientes no kick e na caixa com rotação de fase passa-tudo.",
            apply = {
                AppState.alignBypass = false
                AppState.alignSmartMode = true
                AppState.alignAutoAmount = 1.0f
                AppState.alignMonoLock = true
                AppState.alignBlend = 1.0f
                DspNative.setAlignBypass(false)
                DspNative.setAlignSmartMode(true)
                DspNative.triggerAlignAutoAnalyze()
                DspNative.setAlignGlobalParams(1.0f, true, 0.0f, 1.0f)
                activeModulePresets[18] = "Drum Overhead Phase Correction"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Mastering Safe Wide Field",
            tag = "Mastering / Width",
            description = "Ajuste cirúrgico sutil para masters com mixagens ultra-largas. Garante nota máxima de compatibilidade mono sem estreitar o campo estéreo.",
            apply = {
                AppState.alignBypass = false
                AppState.alignSmartMode = false
                AppState.alignMonoLock = true
                for (b in 0 until 6) {
                    AppState.alignBandStereoPreserve[b] = 1.0f
                    AppState.alignBandBypass[b] = false
                    DspNative.setAlignBandParams(b, 0.0f, 0.0f, 1.0f, false)
                }
                DspNative.setAlignBypass(false)
                DspNative.setAlignSmartMode(false)
                DspNative.setAlignGlobalParams(0.50f, true, 0.0f, 1.0f)
                activeModulePresets[18] = "Mastering Safe Wide Field"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 20. TryCompress (Vintage Tube Compressor & Saturator)
    // ==========================================
    val tryCompressPresets = listOf(
        ModulePreset(
            name = "Punchy Drum Bus",
            tag = "Drums / Transient",
            description = "Voicing B (ataque lento 30ms para preservar o punch dos transientes), joelho suave de 8dB e saturação valvulada moderada para colar a bateria com impacto.",
            apply = {
                AppState.tryCompressBypass = false
                AppState.tryCompressGr = 0.65f
                AppState.tryCompressRecovery = 120f
                AppState.tryCompressRecAuto = false
                AppState.tryCompressMix = 1.0f
                AppState.tryCompressOutDb = 1.0f
                AppState.tryCompressDetector = 0 // PEAK
                AppState.tryCompressVoicing = 1 // B (SLOW PUNCH)
                DspNative.setTryCompressBypass(false)
                DspNative.setTryCompressAllParams(
                    AppState.tryCompressGr, AppState.tryCompressRecovery, AppState.tryCompressRecAuto,
                    AppState.tryCompressMix, AppState.tryCompressOutDb, AppState.tryCompressDetector, AppState.tryCompressVoicing
                )
                activeModulePresets[20] = "Punchy Drum Bus"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Silky Vocal Glue",
            tag = "Vocals / Smooth",
            description = "Voicing A clássico com detecção RMS e release automático adaptativo. Proporciona controle dinâmico transparente com textura sedosa.",
            apply = {
                AppState.tryCompressBypass = false
                AppState.tryCompressGr = 0.45f
                AppState.tryCompressRecovery = 350f
                AppState.tryCompressRecAuto = true
                AppState.tryCompressMix = 0.85f
                AppState.tryCompressOutDb = 0.5f
                AppState.tryCompressDetector = 1 // RMS
                AppState.tryCompressVoicing = 0 // A (CLASSIC)
                DspNative.setTryCompressBypass(false)
                DspNative.setTryCompressAllParams(
                    AppState.tryCompressGr, AppState.tryCompressRecovery, AppState.tryCompressRecAuto,
                    AppState.tryCompressMix, AppState.tryCompressOutDb, AppState.tryCompressDetector, AppState.tryCompressVoicing
                )
                activeModulePresets[20] = "Silky Vocal Glue"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Aggressive Mix Smash",
            tag = "Parallel / Smash",
            description = "Voicing C ultrarrápido (ataque 3ms, ratio 8:1, drive 2.5x) para compressão paralela agressiva, trazendo harmônicos quentes e energia densa.",
            apply = {
                AppState.tryCompressBypass = false
                AppState.tryCompressGr = 0.85f
                AppState.tryCompressRecovery = 60f
                AppState.tryCompressRecAuto = false
                AppState.tryCompressMix = 0.65f
                AppState.tryCompressOutDb = 2.0f
                AppState.tryCompressDetector = 0 // PEAK
                AppState.tryCompressVoicing = 2 // C (FAST SMASH)
                DspNative.setTryCompressBypass(false)
                DspNative.setTryCompressAllParams(
                    AppState.tryCompressGr, AppState.tryCompressRecovery, AppState.tryCompressRecAuto,
                    AppState.tryCompressMix, AppState.tryCompressOutDb, AppState.tryCompressDetector, AppState.tryCompressVoicing
                )
                activeModulePresets[20] = "Aggressive Mix Smash"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Vintage Radio Broadcast",
            tag = "Lo-Fi / Broadcast",
            description = "Voicing RADIO com filtros passa-banda de 100Hz a 10kHz, saturação pesada 3.5x e compressão 10:1 para som de rádio clássico dos anos 70.",
            apply = {
                AppState.tryCompressBypass = false
                AppState.tryCompressGr = 0.75f
                AppState.tryCompressRecovery = 150f
                AppState.tryCompressRecAuto = true
                AppState.tryCompressMix = 1.0f
                AppState.tryCompressOutDb = 1.5f
                AppState.tryCompressDetector = 1 // RMS
                AppState.tryCompressVoicing = 3 // RADIO
                DspNative.setTryCompressBypass(false)
                DspNative.setTryCompressAllParams(
                    AppState.tryCompressGr, AppState.tryCompressRecovery, AppState.tryCompressRecAuto,
                    AppState.tryCompressMix, AppState.tryCompressOutDb, AppState.tryCompressDetector, AppState.tryCompressVoicing
                )
                activeModulePresets[20] = "Vintage Radio Broadcast"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Master Tube Warmth",
            tag = "Mastering / Warmth",
            description = "Compressão suave de 1 a 2 dB com recuperação automática e calor harmônico sutil de válvula para polir e unificar o master final.",
            apply = {
                AppState.tryCompressBypass = false
                AppState.tryCompressGr = 0.28f
                AppState.tryCompressRecovery = 450f
                AppState.tryCompressRecAuto = true
                AppState.tryCompressMix = 0.95f
                AppState.tryCompressOutDb = 0.0f
                AppState.tryCompressDetector = 1 // RMS
                AppState.tryCompressVoicing = 0 // A
                DspNative.setTryCompressBypass(false)
                DspNative.setTryCompressAllParams(
                    AppState.tryCompressGr, AppState.tryCompressRecovery, AppState.tryCompressRecAuto,
                    AppState.tryCompressMix, AppState.tryCompressOutDb, AppState.tryCompressDetector, AppState.tryCompressVoicing
                )
                activeModulePresets[20] = "Master Tube Warmth"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 21. Smart Comp (100% Automatic Musical Compressor)
    // ==========================================
    val smartCompPresets = listOf(
        ModulePreset(
            name = "Master Glue & Polimento",
            tag = "Mastering / Glue",
            description = "Compressão suave de 1 a 2 dB com envelope adaptativo, saturação quente leve de válvula e fita, preservando a dinâmica original da música.",
            apply = {
                AppState.smartCompBypass = false
                AppState.smartCompAmount = 0.40f
                AppState.smartCompDrive = 0.25f
                AppState.smartCompMix = 1.0f
                AppState.smartCompHpf = 45f
                AppState.smartCompLpf = 20000f
                AppState.smartCompFocusFreq = 1500f
                AppState.smartCompFocusGain = 0f
                AppState.smartCompMode = 0 // FULL
                DspNative.setSmartCompBypass(false)
                DspNative.setSmartCompParams(
                    AppState.smartCompAmount, AppState.smartCompDrive, AppState.smartCompMix,
                    AppState.smartCompHpf, AppState.smartCompLpf, AppState.smartCompFocusFreq,
                    AppState.smartCompFocusGain, AppState.smartCompMode
                )
                activeModulePresets[21] = "Master Glue & Polimento"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Punch & Calor Valvulado",
            tag = "Buss / Warmth",
            description = "Amount mais ativo com saturação de tubo presente e sidechain HPF em 60Hz para deixar os transientes baterem com firmeza e punch analógico.",
            apply = {
                AppState.smartCompBypass = false
                AppState.smartCompAmount = 0.65f
                AppState.smartCompDrive = 0.55f
                AppState.smartCompMix = 0.90f
                AppState.smartCompHpf = 60f
                AppState.smartCompLpf = 18000f
                AppState.smartCompFocusFreq = 2500f
                AppState.smartCompFocusGain = 2.0f
                AppState.smartCompMode = 0 // FULL
                DspNative.setSmartCompBypass(false)
                DspNative.setSmartCompParams(
                    AppState.smartCompAmount, AppState.smartCompDrive, AppState.smartCompMix,
                    AppState.smartCompHpf, AppState.smartCompLpf, AppState.smartCompFocusFreq,
                    AppState.smartCompFocusGain, AppState.smartCompMode
                )
                activeModulePresets[21] = "Punch & Calor Valvulado"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Multiband Commercial Squeeze",
            tag = "Multiband / EDM",
            description = "Atuação em 3 faixas com crossover Linkwitz-Riley; controle independente de graves, médios e agudos para densidade e consistência comercial.",
            apply = {
                AppState.smartCompBypass = false
                AppState.smartCompAmount = 0.75f
                AppState.smartCompDrive = 0.40f
                AppState.smartCompMix = 1.0f
                AppState.smartCompHpf = 30f
                AppState.smartCompLpf = 21000f
                AppState.smartCompFocusFreq = 800f
                AppState.smartCompFocusGain = 0f
                AppState.smartCompMode = 1 // MULTI
                DspNative.setSmartCompBypass(false)
                DspNative.setSmartCompParams(
                    AppState.smartCompAmount, AppState.smartCompDrive, AppState.smartCompMix,
                    AppState.smartCompHpf, AppState.smartCompLpf, AppState.smartCompFocusFreq,
                    AppState.smartCompFocusGain, AppState.smartCompMode
                )
                activeModulePresets[21] = "Multiband Commercial Squeeze"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Sutil Acoustic Transparency",
            tag = "Acoustic / Natural",
            description = "Nivelamento ultra-transparente para instrumentos acústicos, jazz e clássico, com distorção harmônica mínima e resposta fluida.",
            apply = {
                AppState.smartCompBypass = false
                AppState.smartCompAmount = 0.25f
                AppState.smartCompDrive = 0.10f
                AppState.smartCompMix = 1.0f
                AppState.smartCompHpf = 50f
                AppState.smartCompLpf = 22000f
                AppState.smartCompFocusFreq = 1000f
                AppState.smartCompFocusGain = 0f
                AppState.smartCompMode = 0 // FULL
                DspNative.setSmartCompBypass(false)
                DspNative.setSmartCompParams(
                    AppState.smartCompAmount, AppState.smartCompDrive, AppState.smartCompMix,
                    AppState.smartCompHpf, AppState.smartCompLpf, AppState.smartCompFocusFreq,
                    AppState.smartCompFocusGain, AppState.smartCompMode
                )
                activeModulePresets[21] = "Sutil Acoustic Transparency"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 22. Blom Dynamics (Upward Expander & Transient Shaper)
    // ==========================================
    val blomDynamicsPresets = listOf(
        ModulePreset(
            name = "Impacto de Bumbo & Caixa",
            tag = "Drums / Punch",
            description = "Punch acentuado em 75% para dar destaque ao estalo do ataque da bateria e do bumbo, mantendo os médios focados.",
            apply = {
                AppState.blomDynamicsBypass = false
                AppState.blomDynamicsAmount = 0.60f
                AppState.blomDynamicsPunch = 0.75f
                AppState.blomDynamicsBody = 0.45f
                AppState.blomDynamicsAir = 0.35f
                AppState.blomDynamicsMix = 1.0f
                DspNative.setBlomDynamicsBypass(false)
                DspNative.setBlomDynamicsParams(
                    AppState.blomDynamicsAmount, AppState.blomDynamicsPunch, AppState.blomDynamicsBody,
                    AppState.blomDynamicsAir, AppState.blomDynamicsMix
                )
                activeModulePresets[22] = "Impacto de Bumbo & Caixa"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Ar Sedoso & Presença Aérea",
            tag = "Master / Silk Air",
            description = "Realce suave da faixa superior sem aspereza ou sibilância, trazendo abertura 3D para vozes e pratos.",
            apply = {
                AppState.blomDynamicsBypass = false
                AppState.blomDynamicsAmount = 0.50f
                AppState.blomDynamicsPunch = 0.40f
                AppState.blomDynamicsBody = 0.40f
                AppState.blomDynamicsAir = 0.80f
                AppState.blomDynamicsMix = 0.95f
                DspNative.setBlomDynamicsBypass(false)
                DspNative.setBlomDynamicsParams(
                    AppState.blomDynamicsAmount, AppState.blomDynamicsPunch, AppState.blomDynamicsBody,
                    AppState.blomDynamicsAir, AppState.blomDynamicsMix
                )
                activeModulePresets[22] = "Ar Sedoso & Presença Aérea"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Sustain & Encorpamento de Mix",
            tag = "Glue / Sustain",
            description = "Controle de Body elevado em 75% para estender a sustentação de guitarras, sintetizadores e cauda da mixagem com calor e corpo.",
            apply = {
                AppState.blomDynamicsBypass = false
                AppState.blomDynamicsAmount = 0.55f
                AppState.blomDynamicsPunch = 0.35f
                AppState.blomDynamicsBody = 0.75f
                AppState.blomDynamicsAir = 0.30f
                AppState.blomDynamicsMix = 1.0f
                DspNative.setBlomDynamicsBypass(false)
                DspNative.setBlomDynamicsParams(
                    AppState.blomDynamicsAmount, AppState.blomDynamicsPunch, AppState.blomDynamicsBody,
                    AppState.blomDynamicsAir, AppState.blomDynamicsMix
                )
                activeModulePresets[22] = "Sustain & Encorpamento de Mix"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Mastering Upward Polish",
            tag = "Mastering / Upward",
            description = "Expansão upward delicada de passagens com energia elevada, dando dinamismo e vigor sem clipping.",
            apply = {
                AppState.blomDynamicsBypass = false
                AppState.blomDynamicsAmount = 0.35f
                AppState.blomDynamicsPunch = 0.50f
                AppState.blomDynamicsBody = 0.50f
                AppState.blomDynamicsAir = 0.45f
                AppState.blomDynamicsMix = 1.0f
                DspNative.setBlomDynamicsBypass(false)
                DspNative.setBlomDynamicsParams(
                    AppState.blomDynamicsAmount, AppState.blomDynamicsPunch, AppState.blomDynamicsBody,
                    AppState.blomDynamicsAir, AppState.blomDynamicsMix
                )
                activeModulePresets[22] = "Mastering Upward Polish"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 24. ADP Adaptive EQ X (32-Band Spectral Adaptive EQ)
    // ==========================================
    val adpAdaptiveEqPresets = listOf(
        ModulePreset(
            name = "AUTO Mastering Balance",
            tag = "AUTO / Fullrange",
            description = "Detecção espectral automática com equilíbrio musical entre Recover e Tame em toda a faixa audível.",
            apply = {
                AppState.adpEqBypass = false
                AppState.adpEqPresetId = 0
                AppState.adpEqRecover = 0.55f
                AppState.adpEqTame = 0.55f
                AppState.adpEqBias = 0.0f
                AppState.adpEqBrighten = 0.0f
                AppState.adpEqHpfFreq = 20.0f
                AppState.adpEqLpfFreq = 20000.0f
                DspNative.setAdaptiveEqBypass(false)
                DspNative.setAdaptiveEqPreset(0)
                DspNative.setAdaptiveEqParams(0.55f, 0.55f, 0.0f, 0.0f, 20.0f, 20000.0f)
                activeModulePresets[24] = "AUTO Mastering Balance"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "JM-1 Meta Reference",
            tag = "Reference / Meta",
            description = "Curva alvo JM-1 Meta com controle suave de ressonâncias nos médios e clareza natural.",
            apply = {
                AppState.adpEqBypass = false
                AppState.adpEqPresetId = 1
                AppState.adpEqRecover = 0.50f
                AppState.adpEqTame = 0.65f
                AppState.adpEqBias = 0.10f
                AppState.adpEqBrighten = 0.10f
                AppState.adpEqHpfFreq = 25.0f
                AppState.adpEqLpfFreq = 20000.0f
                DspNative.setAdaptiveEqBypass(false)
                DspNative.setAdaptiveEqPreset(1)
                DspNative.setAdaptiveEqParams(0.50f, 0.65f, 0.10f, 0.10f, 25.0f, 20000.0f)
                activeModulePresets[24] = "JM-1 Meta Reference"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Midrange Focus (200Hz - 5kHz)",
            tag = "Window / Mids",
            description = "Restringe o processamento adaptativo exclusivamente à região dos médios via janela HPF/LPF.",
            apply = {
                AppState.adpEqBypass = false
                AppState.adpEqPresetId = 0
                AppState.adpEqRecover = 0.60f
                AppState.adpEqTame = 0.70f
                AppState.adpEqBias = 0.0f
                AppState.adpEqBrighten = 0.0f
                AppState.adpEqHpfFreq = 200.0f
                AppState.adpEqLpfFreq = 5000.0f
                DspNative.setAdaptiveEqBypass(false)
                DspNative.setAdaptiveEqPreset(0)
                DspNative.setAdaptiveEqParams(0.60f, 0.70f, 0.0f, 0.0f, 200.0f, 5000.0f)
                activeModulePresets[24] = "Midrange Focus (200Hz - 5kHz)"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Club Sub & Crisp Air",
            tag = "EDM / Club",
            description = "Perfil EDM / Club com recuperação de subgrave e brilho controlado acima de 6 kHz.",
            apply = {
                AppState.adpEqBypass = false
                AppState.adpEqPresetId = 4
                AppState.adpEqRecover = 0.65f
                AppState.adpEqTame = 0.55f
                AppState.adpEqBias = 0.05f
                AppState.adpEqBrighten = 0.25f
                AppState.adpEqHpfFreq = 28.0f
                AppState.adpEqLpfFreq = 19000.0f
                DspNative.setAdaptiveEqBypass(false)
                DspNative.setAdaptiveEqPreset(4)
                DspNative.setAdaptiveEqParams(0.65f, 0.55f, 0.05f, 0.25f, 28.0f, 19000.0f)
                activeModulePresets[24] = "Club Sub & Crisp Air"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 25. Puncher One (Zero-Latency 4-Band Transient Shaper)
    // ==========================================
    val puncherOnePresets = listOf(
        ModulePreset(
            name = "Kick & Sub Punch",
            tag = "Drums / Low End",
            description = "Foca os transientes nos graves (<120 Hz) com curva S-Curve e Soft Clipper ativo.",
            apply = {
                AppState.puncherBypass = false
                AppState.puncherPunch = 0.85f
                AppState.puncherBias = -0.65f
                AppState.puncherCurve = 2
                AppState.puncherClipper = true
                AppState.puncherFilterMode = 0
                AppState.puncherFilterIsolate = true
                DspNative.setPuncherOneBypass(false)
                DspNative.setPuncherOneParams(0.85f, -0.65f, 2, true)
                DspNative.setPuncherOneFilter(0, true)
                activeModulePresets[25] = "Kick & Sub Punch"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Only Kick Isolate",
            tag = "Filter / <800 Hz",
            description = "Filtro multibanda isolado apenas para Kick (<800 Hz) com ataque sub/corpo definido.",
            apply = {
                AppState.puncherBypass = false
                AppState.puncherPunch = 0.90f
                AppState.puncherBias = -0.55f
                AppState.puncherCurve = 2
                AppState.puncherClipper = true
                AppState.puncherFilterMode = 1
                AppState.puncherFilterIsolate = true
                DspNative.setPuncherOneBypass(false)
                DspNative.setPuncherOneParams(0.90f, -0.55f, 2, true)
                DspNative.setPuncherOneFilter(1, true)
                activeModulePresets[25] = "Only Kick Isolate"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Only Snare Isolate",
            tag = "Filter / 120Hz–5kHz",
            description = "Filtro multibanda isolado apenas para Snare (120 Hz – 5 kHz) cortando sub e agudos extremos.",
            apply = {
                AppState.puncherBypass = false
                AppState.puncherPunch = 0.95f
                AppState.puncherBias = 0.45f
                AppState.puncherCurve = 1
                AppState.puncherClipper = true
                AppState.puncherFilterMode = 2
                AppState.puncherFilterIsolate = true
                DspNative.setPuncherOneBypass(false)
                DspNative.setPuncherOneParams(0.95f, 0.45f, 1, true)
                DspNative.setPuncherOneFilter(2, true)
                activeModulePresets[25] = "Only Snare Isolate"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Snare & Hi-Hat Snap",
            tag = "Percussion / Air",
            description = "Isola o estalo de caixa e chimbal (>800 Hz) com curva Exponencial cirúrgica.",
            apply = {
                AppState.puncherBypass = false
                AppState.puncherPunch = 0.95f
                AppState.puncherBias = 0.70f
                AppState.puncherCurve = 1
                AppState.puncherClipper = true
                AppState.puncherFilterMode = 0
                AppState.puncherFilterIsolate = true
                DspNative.setPuncherOneBypass(false)
                DspNative.setPuncherOneParams(0.95f, 0.70f, 1, true)
                DspNative.setPuncherOneFilter(0, true)
                activeModulePresets[25] = "Snare & Hi-Hat Snap"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Full Mix Thick Punch",
            tag = "Master / Bus",
            description = "Engorda o corpo dos transientes na masterização usando curva Logarítmica e Clipper suave.",
            apply = {
                AppState.puncherBypass = false
                AppState.puncherPunch = 0.45f
                AppState.puncherBias = 0.0f
                AppState.puncherCurve = 3
                AppState.puncherClipper = true
                AppState.puncherFilterMode = 0
                AppState.puncherFilterIsolate = true
                DspNative.setPuncherOneBypass(false)
                DspNative.setPuncherOneParams(0.45f, 0.0f, 3, true)
                DspNative.setPuncherOneFilter(0, true)
                activeModulePresets[25] = "Full Mix Thick Punch"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 26. Intensify (Real-Time Density, Clarity & Loudness)
    // ==========================================
    val intensifyPresets = listOf(
        ModulePreset(
            name = "Mastering Clarity & Glue",
            tag = "Soft Tube / Balanced",
            description = "Aumenta densidade, microdetalhes e loudness percebido mantendo o balanço espectral neutro com Soft Tube.",
            apply = {
                AppState.intensifyBypass = false
                AppState.intensifyIntensity = 0.35f
                AppState.intensifyBias = 0.00f
                AppState.intensifyDetailMix = 0.65f
                AppState.intensifyDrive = 0.25f
                AppState.intensifySatMode = 0
                AppState.intensifyDynPreserve = 0.70f
                AppState.intensifyCeilingDb = -0.30f
                DspNative.setIntensifyBypass(false)
                DspNative.setIntensifyParams(0.35f, 0.00f, 0.65f, 0.25f, 0, 0.70f, -0.30f)
                activeModulePresets[26] = "Mastering Clarity & Glue"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Presence & Air Lift",
            tag = "Crisp Harmonic / Top End",
            description = "Direciona o peso do Intensify para médios-altos e brilho de ar com saturação Crisp Harmonic e preservação dinâmica.",
            apply = {
                AppState.intensifyBypass = false
                AppState.intensifyIntensity = 0.50f
                AppState.intensifyBias = 0.55f
                AppState.intensifyDetailMix = 0.80f
                AppState.intensifyDrive = 0.30f
                AppState.intensifySatMode = 2
                AppState.intensifyDynPreserve = 0.75f
                AppState.intensifyCeilingDb = -0.30f
                DspNative.setIntensifyBypass(false)
                DspNative.setIntensifyParams(0.50f, 0.55f, 0.80f, 0.30f, 2, 0.75f, -0.30f)
                activeModulePresets[26] = "Presence & Air Lift"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Warm Analog Mass",
            tag = "Warm Tape / Body",
            description = "Reforça peso nos graves/médios-baixos com saturação Warm Tape magnética e teto em -0.5 dB.",
            apply = {
                AppState.intensifyBypass = false
                AppState.intensifyIntensity = 0.52f
                AppState.intensifyBias = -0.55f
                AppState.intensifyDetailMix = 0.55f
                AppState.intensifyDrive = 0.45f
                AppState.intensifySatMode = 1
                AppState.intensifyDynPreserve = 0.65f
                AppState.intensifyCeilingDb = -0.50f
                DspNative.setIntensifyBypass(false)
                DspNative.setIntensifyParams(0.52f, -0.55f, 0.55f, 0.45f, 1, 0.65f, -0.50f)
                activeModulePresets[26] = "Warm Analog Mass"
                PresetManager.markModified()
            }
        )
    )

    // ==========================================
    // 27. Perfect Ends Presets
    // ==========================================
    val perfectEndsPresets = listOf(
        ModulePreset(
            name = "Silk De-Ring Master",
            tag = "Spectral / Clean",
            description = "Remove ressonâncias finas de pratos entre 6 kHz e 14 kHz com janela Hann e abertura estéreo sutil.",
            apply = {
                AppState.perfectEndsBypass = false
                AppState.perfectEndsMode = 0
                AppState.perfectEndsHatLowHz = 6000.0f
                AppState.perfectEndsHatHighHz = 14000.0f
                AppState.perfectEndsSoftness = 0.50f
                AppState.perfectEndsStereoWidth = 1.25f
                AppState.perfectEndsMix = 1.0f
                DspNative.setPerfectEndsBypass(false)
                DspNative.setPerfectEndsParams(0, 6000.0f, 14000.0f, 0.50f, 1.25f, 1.0f)
                activeModulePresets[27] = "Silk De-Ring Master"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Velvet Tape Hi-Hats",
            tag = "Analog / Saturation",
            description = "Arredonda agudos duros de hi-hat com saturação tanh 2x oversampled e damping suave sem tocar nos graves/médios.",
            apply = {
                AppState.perfectEndsBypass = false
                AppState.perfectEndsMode = 1
                AppState.perfectEndsHatLowHz = 5500.0f
                AppState.perfectEndsHatHighHz = 15500.0f
                AppState.perfectEndsSoftness = 0.55f
                AppState.perfectEndsStereoWidth = 1.35f
                AppState.perfectEndsMix = 0.90f
                DspNative.setPerfectEndsBypass(false)
                DspNative.setPerfectEndsParams(1, 5500.0f, 15500.0f, 0.55f, 1.35f, 0.90f)
                activeModulePresets[27] = "Velvet Tape Hi-Hats"
                PresetManager.markModified()
            }
        ),
        ModulePreset(
            name = "Needle Tame Wide",
            tag = "Transient / M/S",
            description = "Doma estalos agudos de baqueta mantendo o wash do prato e abre a imagem estéreo apenas acima de 6.5 kHz.",
            apply = {
                AppState.perfectEndsBypass = false
                AppState.perfectEndsMode = 2
                AppState.perfectEndsHatLowHz = 6500.0f
                AppState.perfectEndsHatHighHz = 16000.0f
                AppState.perfectEndsSoftness = 0.60f
                AppState.perfectEndsStereoWidth = 1.45f
                AppState.perfectEndsMix = 1.0f
                DspNative.setPerfectEndsBypass(false)
                DspNative.setPerfectEndsParams(2, 6500.0f, 16000.0f, 0.60f, 1.45f, 1.0f)
                activeModulePresets[27] = "Needle Tame Wide"
                PresetManager.markModified()
            }
        )
    )

    private fun syncMontarboNative() {
        DspNative.setMultibandBypass(AppState.mbProBypass)
        DspNative.setMultibandCrossover(AppState.mbProLowMidFreq, AppState.mbProMidHighFreq)
        for (b in 0..2) {
            DspNative.setMultibandBandParams(
                b,
                AppState.mbProSaturation[b],
                AppState.mbProGranular[b],
                AppState.mbProCrunch[b],
                AppState.mbProMix[b],
                AppState.mbProBandBypass[b]
            )
        }
        DspNative.setMultibandLimiterParams(AppState.mbProLimiterCeiling, AppState.mbProLimiterRelease, AppState.mbProLimiterEnabled)
        DspNative.setMultibandMasterMix(AppState.mbProMasterMix)
    }

    /**
     * Applies a preset to a specific [DspModuleState].
     * For primary instances (`slotId <= 0`), runs `preset.apply()` directly on [AppState].
     * For cloned instances (`slotId > 0`), snapshots primary [AppState] fields, executes
     * `preset.apply()` inside `DspNative.withInstance(moduleId, slotId)`, captures the
     * resulting state into `module.params`/`module.stringParams`/`module.instanceAny`,
     * increments `module.paramVersion`, and restores primary [AppState] untouched.
     */
    fun applyPresetToModule(moduleId: Int, preset: ModulePreset, module: DspModuleState?) {
        if (module == null || module.slotId <= 0) {
            preset.apply()
            return
        }
        val slotId = module.slotId
        val prevActivePreset = activeModulePresets[moduleId]

        when (moduleId) {
            0 -> {
                val prevBypass = AppState.eqBypass
                val prevMode = AppState.eqMode
                val prevCh = AppState.eqActiveChannel
                val prevGains = Array(2) { ch -> AppState.eqGains[ch].clone() }
                DspNative.withInstance(0, slotId) { preset.apply() }
                module.bypassed = false
                module.params["eqMode"] = AppState.eqMode.toFloat()
                module.params["eqChannel"] = AppState.eqActiveChannel.toFloat()
                @Suppress("UNCHECKED_CAST")
                val list = module.instanceAny.getOrPut("eqGains") {
                    mutableStateListOf(
                        floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
                        floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
                    )
                } as androidx.compose.runtime.snapshots.SnapshotStateList<FloatArray>
                list[0] = AppState.eqGains[0].clone()
                list[1] = AppState.eqGains[1].clone()
                AppState.eqBypass = prevBypass
                AppState.eqMode = prevMode
                AppState.eqActiveChannel = prevCh
                AppState.eqGains[0] = prevGains[0]
                AppState.eqGains[1] = prevGains[1]
            }
            1 -> {
                val prevBypass = AppState.compBypass
                val prevThrDb = AppState.compThresholdDb
                val prevRatio = AppState.compRatio
                val prevAttMs = AppState.compAttackMs
                val prevRelMs = AppState.compReleaseMs
                val prevMkDb = AppState.compMakeupDb
                val prevKnee = AppState.compKneeDb
                val prevMix = AppState.compMix
                val prevThr = AppState.compThreshold
                val prevAtt = AppState.compAttack
                val prevRel = AppState.compRelease
                val prevMk = AppState.compMakeup
                DspNative.withInstance(1, slotId) { preset.apply() }
                module.bypassed = false
                module.params["threshold"] = AppState.compThresholdDb
                module.params["ratio"] = AppState.compRatio
                module.params["attack"] = AppState.compAttackMs
                module.params["release"] = AppState.compReleaseMs
                module.params["makeup"] = AppState.compMakeupDb
                module.params["knee"] = AppState.compKneeDb
                module.params["mix"] = AppState.compMix
                AppState.compBypass = prevBypass
                AppState.compThresholdDb = prevThrDb
                AppState.compRatio = prevRatio
                AppState.compAttackMs = prevAttMs
                AppState.compReleaseMs = prevRelMs
                AppState.compMakeupDb = prevMkDb
                AppState.compKneeDb = prevKnee
                AppState.compMix = prevMix
                AppState.compThreshold = prevThr
                AppState.compAttack = prevAtt
                AppState.compRelease = prevRel
                AppState.compMakeup = prevMk
            }
            2 -> {
                val prevBypass = AppState.clipperBypass
                val prevShape = AppState.clipperShape
                val prevIn = AppState.clipperInputGain
                val prevThr = AppState.clipperThreshold
                val prevSoft = AppState.clipperSoftness
                val prevOut = AppState.clipperOutputGain
                DspNative.withInstance(2, slotId) { preset.apply() }
                module.bypassed = false
                module.params["shape"] = AppState.clipperShape.toFloat()
                module.params["inGain"] = AppState.clipperInputGain
                module.params["threshold"] = AppState.clipperThreshold
                module.params["softness"] = AppState.clipperSoftness
                module.params["outGain"] = AppState.clipperOutputGain
                AppState.clipperBypass = prevBypass
                AppState.clipperShape = prevShape
                AppState.clipperInputGain = prevIn
                AppState.clipperThreshold = prevThr
                AppState.clipperSoftness = prevSoft
                AppState.clipperOutputGain = prevOut
            }
            4 -> {
                val prevBypass = AppState.inflatorBypass
                val prevDrive = AppState.inflatorDrive
                val prevCurve = AppState.inflatorCurve
                val prevMix = AppState.inflatorMix
                val prevAuto = AppState.inflatorAutoGain
                val prevOs = AppState.inflatorOversampling
                DspNative.withInstance(4, slotId) { preset.apply() }
                module.bypassed = false
                module.params["drive"] = AppState.inflatorDrive
                module.params["curve"] = AppState.inflatorCurve
                module.params["mix"] = AppState.inflatorMix
                module.params["autoGain"] = if (AppState.inflatorAutoGain) 1f else 0f
                module.params["oversampling"] = AppState.inflatorOversampling.toFloat()
                AppState.inflatorBypass = prevBypass
                AppState.inflatorDrive = prevDrive
                AppState.inflatorCurve = prevCurve
                AppState.inflatorMix = prevMix
                AppState.inflatorAutoGain = prevAuto
                AppState.inflatorOversampling = prevOs
            }
            5 -> {
                val prevBypass = AppState.tsBypass
                val prevLowMid = AppState.tsFreqLowMid
                val prevMidHigh = AppState.tsFreqMidHigh
                val prevLa = AppState.tsLookaheadMs
                val prevAtt = AppState.tsAttackMs
                val prevRel = AppState.tsReleaseMs
                val prevSens = AppState.tsSensitivity
                val prevThr = AppState.tsThresholds.toList()
                val prevDrv = AppState.tsDrives.toList()
                val prevMix = AppState.tsMixes.toList()
                val prevSat = AppState.tsSatTypes.toList()
                DspNative.withInstance(5, slotId) { preset.apply() }
                module.bypassed = false
                module.params["freqLowMid"] = AppState.tsFreqLowMid
                module.params["freqMidHigh"] = AppState.tsFreqMidHigh
                module.params["lookaheadMs"] = AppState.tsLookaheadMs
                module.params["attackMs"] = AppState.tsAttackMs
                module.params["releaseMs"] = AppState.tsReleaseMs
                module.params["sensitivity"] = AppState.tsSensitivity
                for (b in 0..2) {
                    module.params["t$b"] = AppState.tsThresholds[b]
                    module.params["d$b"] = AppState.tsDrives[b]
                    module.params["m$b"] = AppState.tsMixes[b]
                    module.params["s$b"] = AppState.tsSatTypes[b].toFloat()
                }
                AppState.tsBypass = prevBypass
                AppState.tsFreqLowMid = prevLowMid
                AppState.tsFreqMidHigh = prevMidHigh
                AppState.tsLookaheadMs = prevLa
                AppState.tsAttackMs = prevAtt
                AppState.tsReleaseMs = prevRel
                AppState.tsSensitivity = prevSens
                for (b in 0..2) {
                    AppState.tsThresholds[b] = prevThr[b]
                    AppState.tsDrives[b] = prevDrv[b]
                    AppState.tsMixes[b] = prevMix[b]
                    AppState.tsSatTypes[b] = prevSat[b]
                }
            }
            6 -> {
                val prevBypass = AppState.imBypass
                val prevLm = AppState.imFreqLowMid
                val prevMh = AppState.imFreqMidHigh
                val prevMono = AppState.imMonomaker
                val prevW = AppState.imWidth.toList()
                DspNative.withInstance(6, slotId) { preset.apply() }
                module.bypassed = false
                module.params["freqLowMid"] = AppState.imFreqLowMid
                module.params["freqMidHigh"] = AppState.imFreqMidHigh
                module.params["monomaker"] = AppState.imMonomaker
                for (b in 0..2) module.params["w$b"] = AppState.imWidth[b]
                AppState.imBypass = prevBypass
                AppState.imFreqLowMid = prevLm
                AppState.imFreqMidHigh = prevMh
                AppState.imMonomaker = prevMono
                for (b in 0..2) AppState.imWidth[b] = prevW[b]
            }
            7 -> {
                val prevBypass = AppState.fftxBypass
                val prevTame = AppState.fftxTame
                val prevRec = AppState.fftxRecover
                val prevBoost = AppState.fftxBoost
                val prevThr = AppState.fftxThreshold
                val prevAtt = AppState.fftxAttackMs
                val prevRel = AppState.fftxReleaseMs
                val prevMix = AppState.fftxMix
                val prevOs = AppState.fftxOversampling
                val prevLf = AppState.fftxLowFreq
                val prevHf = AppState.fftxHighFreq
                val prevSharp = AppState.fftxSharpness
                val prevLa = AppState.fftxLookaheadMs
                DspNative.withInstance(7, slotId) { preset.apply() }
                module.bypassed = false
                module.params["tame"] = AppState.fftxTame
                module.params["recover"] = AppState.fftxRecover
                module.params["boost"] = AppState.fftxBoost
                module.params["threshold"] = AppState.fftxThreshold
                module.params["attackMs"] = AppState.fftxAttackMs
                module.params["releaseMs"] = AppState.fftxReleaseMs
                module.params["mix"] = AppState.fftxMix
                module.params["oversampling"] = AppState.fftxOversampling.toFloat()
                module.params["lowFreq"] = AppState.fftxLowFreq
                module.params["highFreq"] = AppState.fftxHighFreq
                module.params["sharpness"] = AppState.fftxSharpness
                module.params["lookaheadMs"] = AppState.fftxLookaheadMs
                AppState.fftxBypass = prevBypass
                AppState.fftxTame = prevTame
                AppState.fftxRecover = prevRec
                AppState.fftxBoost = prevBoost
                AppState.fftxThreshold = prevThr
                AppState.fftxAttackMs = prevAtt
                AppState.fftxReleaseMs = prevRel
                AppState.fftxMix = prevMix
                AppState.fftxOversampling = prevOs
                AppState.fftxLowFreq = prevLf
                AppState.fftxHighFreq = prevHf
                AppState.fftxSharpness = prevSharp
                AppState.fftxLookaheadMs = prevLa
            }
            8 -> {
                val prevBypass = AppState.mbDynBypass
                val prevLm = AppState.mbDynFreqLowMid
                val prevMh = AppState.mbDynFreqMidHigh
                val prevLaMs = AppState.mbDynLookaheadMs
                val prevLaEn = AppState.mbDynLookaheadEnabled
                val prevLink = AppState.mbDynStereoLink
                val prevM = AppState.mbDynModes.toList()
                val prevTh = AppState.mbDynThresholds.toList()
                val prevR = AppState.mbDynRatios.toList()
                val prevRg = AppState.mbDynRanges.toList()
                val prevA = AppState.mbDynAttacks.toList()
                val prevRl = AppState.mbDynReleases.toList()
                val prevG = AppState.mbDynGains.toList()
                val prevK = AppState.mbDynKnees.toList()
                val prevBp = AppState.mbDynBypasses.toList()
                val prevSl = AppState.mbDynSolos.toList()
                val prevMt = AppState.mbDynMutes.toList()
                val prevAm = AppState.mbDynAutoMakeups.toList()
                DspNative.withInstance(8, slotId) { preset.apply() }
                module.bypassed = false
                module.params["freqLowMid"] = AppState.mbDynFreqLowMid
                module.params["freqMidHigh"] = AppState.mbDynFreqMidHigh
                module.params["lookaheadMs"] = AppState.mbDynLookaheadMs
                module.params["lookaheadEnabled"] = if (AppState.mbDynLookaheadEnabled) 1f else 0f
                module.params["stereoLink"] = if (AppState.mbDynStereoLink <= 1f) AppState.mbDynStereoLink * 100f else AppState.mbDynStereoLink
                for (b in 0..2) {
                    module.params["m$b"] = AppState.mbDynModes[b].toFloat()
                    module.params["th$b"] = AppState.mbDynThresholds[b]
                    module.params["r$b"] = AppState.mbDynRatios[b]
                    module.params["rg$b"] = AppState.mbDynRanges[b]
                    module.params["a$b"] = AppState.mbDynAttacks[b]
                    module.params["rl$b"] = AppState.mbDynReleases[b]
                    module.params["g$b"] = AppState.mbDynGains[b]
                    module.params["k$b"] = AppState.mbDynKnees[b]
                    module.params["bp$b"] = if (AppState.mbDynBypasses[b]) 1f else 0f
                    module.params["sl$b"] = if (AppState.mbDynSolos[b]) 1f else 0f
                    module.params["mt$b"] = if (AppState.mbDynMutes[b]) 1f else 0f
                    module.params["am$b"] = if (AppState.mbDynAutoMakeups[b]) 1f else 0f
                }
                AppState.mbDynBypass = prevBypass
                AppState.mbDynFreqLowMid = prevLm
                AppState.mbDynFreqMidHigh = prevMh
                AppState.mbDynLookaheadMs = prevLaMs
                AppState.mbDynLookaheadEnabled = prevLaEn
                AppState.mbDynStereoLink = prevLink
                for (b in 0..2) {
                    AppState.mbDynModes[b] = prevM[b]
                    AppState.mbDynThresholds[b] = prevTh[b]
                    AppState.mbDynRatios[b] = prevR[b]
                    AppState.mbDynRanges[b] = prevRg[b]
                    AppState.mbDynAttacks[b] = prevA[b]
                    AppState.mbDynReleases[b] = prevRl[b]
                    AppState.mbDynGains[b] = prevG[b]
                    AppState.mbDynKnees[b] = prevK[b]
                    AppState.mbDynBypasses[b] = prevBp[b]
                    AppState.mbDynSolos[b] = prevSl[b]
                    AppState.mbDynMutes[b] = prevMt[b]
                    AppState.mbDynAutoMakeups[b] = prevAm[b]
                }
            }
            9 -> {
                val prevBypass = AppState.jsfxBypass
                val prevName = AppState.jsfxLoadedScriptName
                val prevCode = AppState.jsfxScriptCode
                val prevComp = AppState.jsfxIsCompiled
                val prevSliders = AppState.jsfxSliders.toList()
                DspNative.withInstance(9, slotId) { preset.apply() }
                module.bypassed = false
                module.stringParams["jsfxName"] = AppState.jsfxLoadedScriptName
                module.scriptCode = AppState.jsfxScriptCode
                module.params["jsfxCompiled"] = if (AppState.jsfxIsCompiled) 1f else 0f
                @Suppress("UNCHECKED_CAST")
                val cloneSliders = module.instanceAny.getOrPut("jsfxSliders") {
                    mutableStateListOf<JsfxSliderState>()
                } as androidx.compose.runtime.snapshots.SnapshotStateList<JsfxSliderState>
                cloneSliders.clear()
                cloneSliders.addAll(AppState.jsfxSliders)
                AppState.jsfxBypass = prevBypass
                AppState.jsfxLoadedScriptName = prevName
                AppState.jsfxScriptCode = prevCode
                AppState.jsfxIsCompiled = prevComp
                AppState.jsfxSliders.clear()
                AppState.jsfxSliders.addAll(prevSliders)
            }
            10 -> {
                val prevBypass = AppState.tseBypass
                val prevLm = AppState.tseLowMidFreq
                val prevMh = AppState.tseMidHighFreq
                val prevSens = AppState.tseSensitivity
                val prevPhase = AppState.tsePhaseSafetyEnabled
                val prevWidths = AppState.tseBandWidths.toList()
                DspNative.withInstance(10, slotId) { preset.apply() }
                module.bypassed = false
                module.params["lowMidFreq"] = AppState.tseLowMidFreq
                module.params["midHighFreq"] = AppState.tseMidHighFreq
                module.params["sensitivity"] = AppState.tseSensitivity
                module.params["phaseEnabled"] = if (AppState.tsePhaseSafetyEnabled) 1f else 0f
                module.params["widthLow"] = AppState.tseBandWidths.getOrElse(0) { 1.0f }
                module.params["widthMid"] = AppState.tseBandWidths.getOrElse(1) { 1.6f }
                module.params["widthHigh"] = AppState.tseBandWidths.getOrElse(2) { 2.0f }
                AppState.tseBypass = prevBypass
                AppState.tseLowMidFreq = prevLm
                AppState.tseMidHighFreq = prevMh
                AppState.tseSensitivity = prevSens
                AppState.tsePhaseSafetyEnabled = prevPhase
                for (b in 0..2) {
                    if (b < prevWidths.size && b < AppState.tseBandWidths.size) {
                        AppState.tseBandWidths[b] = prevWidths[b]
                    }
                }
            }
            11 -> {
                val prevBypass = AppState.mbProBypass
                val prevLm = AppState.mbProLowMidFreq
                val prevMh = AppState.mbProMidHighFreq
                val prevMix = AppState.mbProMasterMix
                val prevLimEn = AppState.mbProLimiterEnabled
                val prevLimCeil = AppState.mbProLimiterCeiling
                val prevLimRel = AppState.mbProLimiterRelease
                val prevSat = AppState.mbProSaturation.toList()
                val prevGran = AppState.mbProGranular.toList()
                val prevCr = AppState.mbProCrunch.toList()
                val prevBMix = AppState.mbProMix.toList()
                val prevBBp = AppState.mbProBandBypass.toList()
                DspNative.withInstance(11, slotId) { preset.apply() }
                module.bypassed = false
                module.params["lowMidFreq"] = AppState.mbProLowMidFreq
                module.params["midHighFreq"] = AppState.mbProMidHighFreq
                module.params["masterMix"] = AppState.mbProMasterMix
                module.params["limiterEnabled"] = if (AppState.mbProLimiterEnabled) 1f else 0f
                module.params["limiterCeiling"] = AppState.mbProLimiterCeiling
                module.params["limiterRelease"] = AppState.mbProLimiterRelease
                for (b in 0..2) {
                    module.params["drive$b"] = AppState.mbProSaturation[b]
                    module.params["granular$b"] = AppState.mbProGranular[b]
                    module.params["crunch$b"] = AppState.mbProCrunch[b]
                    module.params["mix$b"] = AppState.mbProMix[b]
                    module.params["bp$b"] = if (AppState.mbProBandBypass[b]) 1f else 0f
                }
                AppState.mbProBypass = prevBypass
                AppState.mbProLowMidFreq = prevLm
                AppState.mbProMidHighFreq = prevMh
                AppState.mbProMasterMix = prevMix
                AppState.mbProLimiterEnabled = prevLimEn
                AppState.mbProLimiterCeiling = prevLimCeil
                AppState.mbProLimiterRelease = prevLimRel
                for (b in 0..2) {
                    AppState.mbProSaturation[b] = prevSat[b]
                    AppState.mbProGranular[b] = prevGran[b]
                    AppState.mbProCrunch[b] = prevCr[b]
                    AppState.mbProMix[b] = prevBMix[b]
                    AppState.mbProBandBypass[b] = prevBBp[b]
                }
            }
            12 -> {
                val prevBypass = AppState.irConvolverBypass
                val prevGain = AppState.irConvolverGainDb
                val prevNorm = AppState.irConvolverNormalize
                DspNative.withInstance(12, slotId) { preset.apply() }
                module.bypassed = false
                module.params["gainDb"] = AppState.irConvolverGainDb
                module.params["normalize"] = if (AppState.irConvolverNormalize) 1f else 0f
                AppState.irConvolverBypass = prevBypass
                AppState.irConvolverGainDb = prevGain
                AppState.irConvolverNormalize = prevNorm
            }
            13 -> {
                val prevBypass = AppState.prismaticBypass
                val prevLm = AppState.prismaticLowMidCrossover
                val prevMh = AppState.prismaticMidHighCrossover
                val prevMix = AppState.prismaticMix
                val prevOut = AppState.prismaticOutputGainDb
                val prevLr = AppState.prismaticLowRatio
                val prevLt = AppState.prismaticLowThresh
                val prevMr = AppState.prismaticMidRatio
                val prevMt = AppState.prismaticMidThresh
                val prevHr = AppState.prismaticHighRatio
                val prevHt = AppState.prismaticHighThresh
                DspNative.withInstance(13, slotId) { preset.apply() }
                module.bypassed = false
                module.params["lowMidCrossover"] = AppState.prismaticLowMidCrossover
                module.params["midHighCrossover"] = AppState.prismaticMidHighCrossover
                module.params["mix"] = AppState.prismaticMix
                module.params["outputGainDb"] = AppState.prismaticOutputGainDb
                module.params["lowRatio"] = AppState.prismaticLowRatio
                module.params["lowThresh"] = AppState.prismaticLowThresh
                module.params["midRatio"] = AppState.prismaticMidRatio
                module.params["midThresh"] = AppState.prismaticMidThresh
                module.params["highRatio"] = AppState.prismaticHighRatio
                module.params["highThresh"] = AppState.prismaticHighThresh
                AppState.prismaticBypass = prevBypass
                AppState.prismaticLowMidCrossover = prevLm
                AppState.prismaticMidHighCrossover = prevMh
                AppState.prismaticMix = prevMix
                AppState.prismaticOutputGainDb = prevOut
                AppState.prismaticLowRatio = prevLr
                AppState.prismaticLowThresh = prevLt
                AppState.prismaticMidRatio = prevMr
                AppState.prismaticMidThresh = prevMt
                AppState.prismaticHighRatio = prevHr
                AppState.prismaticHighThresh = prevHt
            }
            15 -> {
                val prevBypass = AppState.neuralTransientBypass
                val prevSens = AppState.neuralTransientSensitivity
                val prevPunchEn = AppState.neuralTransientPunchEnabled
                val prevPunchAmt = AppState.neuralTransientPunchAmount
                val prevSoftEn = AppState.neuralTransientSoftEnabled
                val prevSoftAmt = AppState.neuralTransientSoftAmount
                val prevTexEn = AppState.neuralTransientTextureEnabled
                val prevTexAmt = AppState.neuralTransientTextureAmount
                val prevTexDen = AppState.neuralTransientTextureDensity
                val prevTexChar = AppState.neuralTransientTextureCharacter
                val prevSatEn = AppState.neuralTransientSaturateEnabled
                val prevSatMod = AppState.neuralTransientSaturateModel
                val prevSatDrv = AppState.neuralTransientSaturateDrive
                DspNative.withInstance(15, slotId) { preset.apply() }
                module.bypassed = false
                module.params["sensitivity"] = AppState.neuralTransientSensitivity
                module.params["punchEnabled"] = if (AppState.neuralTransientPunchEnabled) 1f else 0f
                module.params["punchAmount"] = AppState.neuralTransientPunchAmount
                module.params["softEnabled"] = if (AppState.neuralTransientSoftEnabled) 1f else 0f
                module.params["softAmount"] = AppState.neuralTransientSoftAmount
                module.params["textureEnabled"] = if (AppState.neuralTransientTextureEnabled) 1f else 0f
                module.params["textureAmount"] = AppState.neuralTransientTextureAmount
                module.params["textureDensity"] = AppState.neuralTransientTextureDensity
                module.params["textureCharacter"] = AppState.neuralTransientTextureCharacter
                module.params["satEnabled"] = if (AppState.neuralTransientSaturateEnabled) 1f else 0f
                module.params["satModel"] = AppState.neuralTransientSaturateModel.toFloat()
                module.params["satDrive"] = AppState.neuralTransientSaturateDrive
                AppState.neuralTransientBypass = prevBypass
                AppState.neuralTransientSensitivity = prevSens
                AppState.neuralTransientPunchEnabled = prevPunchEn
                AppState.neuralTransientPunchAmount = prevPunchAmt
                AppState.neuralTransientSoftEnabled = prevSoftEn
                AppState.neuralTransientSoftAmount = prevSoftAmt
                AppState.neuralTransientTextureEnabled = prevTexEn
                AppState.neuralTransientTextureAmount = prevTexAmt
                AppState.neuralTransientTextureDensity = prevTexDen
                AppState.neuralTransientTextureCharacter = prevTexChar
                AppState.neuralTransientSaturateEnabled = prevSatEn
                AppState.neuralTransientSaturateModel = prevSatMod
                AppState.neuralTransientSaturateDrive = prevSatDrv
            }
            16 -> {
                val prevBypass = AppState.spiffTextureBypass
                val prevOp = AppState.spiffTextureModoOperacao
                val prevAud = AppState.spiffTextureModoAudicao
                val prevProf = AppState.spiffTextureProfundidade
                val prevSens = AppState.spiffTextureSensibilidadeBase
                val prevAtk = AppState.spiffTextureAtaqueDecaimento
                val prevSmart = AppState.spiffTextureModoSmartAtivo
                DspNative.withInstance(16, slotId) { preset.apply() }
                module.bypassed = false
                module.params["modoOp"] = AppState.spiffTextureModoOperacao.toFloat()
                module.params["modoAud"] = AppState.spiffTextureModoAudicao.toFloat()
                module.params["prof"] = AppState.spiffTextureProfundidade
                module.params["sens"] = AppState.spiffTextureSensibilidadeBase
                module.params["atkDec"] = AppState.spiffTextureAtaqueDecaimento
                module.params["smart"] = if (AppState.spiffTextureModoSmartAtivo) 1f else 0f
                AppState.spiffTextureBypass = prevBypass
                AppState.spiffTextureModoOperacao = prevOp
                AppState.spiffTextureModoAudicao = prevAud
                AppState.spiffTextureProfundidade = prevProf
                AppState.spiffTextureSensibilidadeBase = prevSens
                AppState.spiffTextureAtaqueDecaimento = prevAtk
                AppState.spiffTextureModoSmartAtivo = prevSmart
            }
            17 -> {
                val prevBypass = AppState.vulfCompBypass
                val prevAmt = AppState.vulfCompAmount
                val prevSpd = AppState.vulfCompSpeed
                val prevMix = AppState.vulfCompMix
                val prevCr = AppState.vulfCompCrunch
                val prevWow = AppState.vulfCompWow
                val prevFl = AppState.vulfCompFlutter
                val prevNs = AppState.vulfCompNoise
                val prevNm = AppState.vulfCompNoiseMode
                val prevNd = AppState.vulfCompNoiseDuck
                val prevLoss = AppState.vulfCompLoss
                val prevHc = AppState.vulfCompHighCutHz
                val prevLc = AppState.vulfCompLowCutHz
                val prevSc = AppState.vulfCompSidechainHpfHz
                val prevLink = AppState.vulfCompStereoLink
                val prevOut = AppState.vulfCompOutGainDb
                val prevOs = AppState.vulfCompOversampling
                val prevWarm = AppState.vulfCompAnalogWarmth
                DspNative.withInstance(17, slotId) { preset.apply() }
                module.bypassed = false
                module.params["amount"] = AppState.vulfCompAmount
                module.params["speed"] = AppState.vulfCompSpeed
                module.params["mix"] = AppState.vulfCompMix
                module.params["crunch"] = AppState.vulfCompCrunch
                module.params["wow"] = AppState.vulfCompWow
                module.params["flutter"] = AppState.vulfCompFlutter
                module.params["noise"] = AppState.vulfCompNoise
                module.params["noiseMode"] = AppState.vulfCompNoiseMode.toFloat()
                module.params["noiseDuck"] = AppState.vulfCompNoiseDuck
                module.params["loss"] = AppState.vulfCompLoss
                module.params["highCut"] = AppState.vulfCompHighCutHz
                module.params["lowCut"] = AppState.vulfCompLowCutHz
                module.params["scHpf"] = AppState.vulfCompSidechainHpfHz
                module.params["stereoLink"] = AppState.vulfCompStereoLink
                module.params["outGain"] = AppState.vulfCompOutGainDb
                module.params["oversampling"] = AppState.vulfCompOversampling.toFloat()
                module.params["warmth"] = AppState.vulfCompAnalogWarmth
                module.stringParams["vulfPreset"] = preset.name
                AppState.vulfCompBypass = prevBypass
                AppState.vulfCompAmount = prevAmt
                AppState.vulfCompSpeed = prevSpd
                AppState.vulfCompMix = prevMix
                AppState.vulfCompCrunch = prevCr
                AppState.vulfCompWow = prevWow
                AppState.vulfCompFlutter = prevFl
                AppState.vulfCompNoise = prevNs
                AppState.vulfCompNoiseMode = prevNm
                AppState.vulfCompNoiseDuck = prevNd
                AppState.vulfCompLoss = prevLoss
                AppState.vulfCompHighCutHz = prevHc
                AppState.vulfCompLowCutHz = prevLc
                AppState.vulfCompSidechainHpfHz = prevSc
                AppState.vulfCompStereoLink = prevLink
                AppState.vulfCompOutGainDb = prevOut
                AppState.vulfCompOversampling = prevOs
                AppState.vulfCompAnalogWarmth = prevWarm
            }
            18 -> {
                val prevBypass = AppState.alignBypass
                val prevSmart = AppState.alignSmartMode
                val prevAuto = AppState.alignAutoAmount
                val prevMono = AppState.alignMonoLock
                val prevOut = AppState.alignOutGainDb
                val prevBlend = AppState.alignBlend
                val prevPh = AppState.alignBandPhaseShift.toList()
                val prevDl = AppState.alignBandDelayMs.toList()
                val prevSp = AppState.alignBandStereoPreserve.toList()
                val prevBp = AppState.alignBandBypass.toList()
                DspNative.withInstance(18, slotId) { preset.apply() }
                module.bypassed = false
                module.params["smartMode"] = if (AppState.alignSmartMode) 1f else 0f
                module.params["autoAmount"] = AppState.alignAutoAmount
                module.params["monoLock"] = if (AppState.alignMonoLock) 1f else 0f
                module.params["outGainDb"] = AppState.alignOutGainDb
                module.params["blend"] = AppState.alignBlend
                @Suppress("UNCHECKED_CAST")
                val ph = module.instanceAny.getOrPut("alignPhaseShift") { mutableStateListOf(0f, 0f, 0f, 0f, 0f, 0f) } as androidx.compose.runtime.snapshots.SnapshotStateList<Float>
                @Suppress("UNCHECKED_CAST")
                val dl = module.instanceAny.getOrPut("alignDelayMs") { mutableStateListOf(0f, 0f, 0f, 0f, 0f, 0f) } as androidx.compose.runtime.snapshots.SnapshotStateList<Float>
                @Suppress("UNCHECKED_CAST")
                val sp = module.instanceAny.getOrPut("alignStereoPreserve") { mutableStateListOf(1f, 1f, 1f, 1f, 1f, 1f) } as androidx.compose.runtime.snapshots.SnapshotStateList<Float>
                @Suppress("UNCHECKED_CAST")
                val bp = module.instanceAny.getOrPut("alignBandBypass") { mutableStateListOf(false, false, false, false, false, false) } as androidx.compose.runtime.snapshots.SnapshotStateList<Boolean>
                for (b in 0 until 6) {
                    ph[b] = AppState.alignBandPhaseShift[b]
                    dl[b] = AppState.alignBandDelayMs[b]
                    sp[b] = AppState.alignBandStereoPreserve[b]
                    bp[b] = AppState.alignBandBypass[b]
                }
                AppState.alignBypass = prevBypass
                AppState.alignSmartMode = prevSmart
                AppState.alignAutoAmount = prevAuto
                AppState.alignMonoLock = prevMono
                AppState.alignOutGainDb = prevOut
                AppState.alignBlend = prevBlend
                for (b in 0 until 6) {
                    AppState.alignBandPhaseShift[b] = prevPh[b]
                    AppState.alignBandDelayMs[b] = prevDl[b]
                    AppState.alignBandStereoPreserve[b] = prevSp[b]
                    AppState.alignBandBypass[b] = prevBp[b]
                }
            }
            20 -> {
                val prevBypass = AppState.tryCompressBypass
                val prevGr = AppState.tryCompressGr
                val prevRec = AppState.tryCompressRecovery
                val prevRecAuto = AppState.tryCompressRecAuto
                val prevMix = AppState.tryCompressMix
                val prevOut = AppState.tryCompressOutDb
                val prevDet = AppState.tryCompressDetector
                val prevVoic = AppState.tryCompressVoicing
                DspNative.withInstance(20, slotId) { preset.apply() }
                module.bypassed = false
                module.params["gr"] = AppState.tryCompressGr
                module.params["recovery"] = AppState.tryCompressRecovery
                module.params["recAuto"] = if (AppState.tryCompressRecAuto) 1f else 0f
                module.params["mix"] = AppState.tryCompressMix
                module.params["outDb"] = AppState.tryCompressOutDb
                module.params["detector"] = AppState.tryCompressDetector.toFloat()
                module.params["voicing"] = AppState.tryCompressVoicing.toFloat()
                AppState.tryCompressBypass = prevBypass
                AppState.tryCompressGr = prevGr
                AppState.tryCompressRecovery = prevRec
                AppState.tryCompressRecAuto = prevRecAuto
                AppState.tryCompressMix = prevMix
                AppState.tryCompressOutDb = prevOut
                AppState.tryCompressDetector = prevDet
                AppState.tryCompressVoicing = prevVoic
            }
            21 -> {
                val prevBypass = AppState.smartCompBypass
                val prevAmt = AppState.smartCompAmount
                val prevDrv = AppState.smartCompDrive
                val prevMix = AppState.smartCompMix
                val prevHpf = AppState.smartCompHpf
                val prevLpf = AppState.smartCompLpf
                val prevFf = AppState.smartCompFocusFreq
                val prevFg = AppState.smartCompFocusGain
                val prevMode = AppState.smartCompMode
                DspNative.withInstance(21, slotId) { preset.apply() }
                module.bypassed = false
                module.params["amount"] = AppState.smartCompAmount
                module.params["drive"] = AppState.smartCompDrive
                module.params["mix"] = AppState.smartCompMix
                module.params["hpf"] = AppState.smartCompHpf
                module.params["lpf"] = AppState.smartCompLpf
                module.params["focusFreq"] = AppState.smartCompFocusFreq
                module.params["focusGain"] = AppState.smartCompFocusGain
                module.params["mode"] = AppState.smartCompMode.toFloat()
                AppState.smartCompBypass = prevBypass
                AppState.smartCompAmount = prevAmt
                AppState.smartCompDrive = prevDrv
                AppState.smartCompMix = prevMix
                AppState.smartCompHpf = prevHpf
                AppState.smartCompLpf = prevLpf
                AppState.smartCompFocusFreq = prevFf
                AppState.smartCompFocusGain = prevFg
                AppState.smartCompMode = prevMode
            }
            22 -> {
                val prevBypass = AppState.blomDynamicsBypass
                val prevAmt = AppState.blomDynamicsAmount
                val prevPunch = AppState.blomDynamicsPunch
                val prevBody = AppState.blomDynamicsBody
                val prevAir = AppState.blomDynamicsAir
                val prevMix = AppState.blomDynamicsMix
                DspNative.withInstance(22, slotId) { preset.apply() }
                module.bypassed = false
                module.params["amount"] = AppState.blomDynamicsAmount
                module.params["punch"] = AppState.blomDynamicsPunch
                module.params["body"] = AppState.blomDynamicsBody
                module.params["air"] = AppState.blomDynamicsAir
                module.params["mix"] = AppState.blomDynamicsMix
                AppState.blomDynamicsBypass = prevBypass
                AppState.blomDynamicsAmount = prevAmt
                AppState.blomDynamicsPunch = prevPunch
                AppState.blomDynamicsBody = prevBody
                AppState.blomDynamicsAir = prevAir
                AppState.blomDynamicsMix = prevMix
            }
            24 -> {
                val prevBypass = AppState.adpEqBypass
                val prevPreset = AppState.adpEqPresetId
                val prevRec = AppState.adpEqRecover
                val prevTame = AppState.adpEqTame
                val prevBias = AppState.adpEqBias
                val prevBright = AppState.adpEqBrighten
                val prevHpf = AppState.adpEqHpfFreq
                val prevLpf = AppState.adpEqLpfFreq
                DspNative.withInstance(24, slotId) { preset.apply() }
                module.bypassed = false
                module.params["presetId"] = AppState.adpEqPresetId.toFloat()
                module.params["recover"] = AppState.adpEqRecover
                module.params["tame"] = AppState.adpEqTame
                module.params["bias"] = AppState.adpEqBias
                module.params["brighten"] = AppState.adpEqBrighten
                module.params["hpfFreq"] = AppState.adpEqHpfFreq
                module.params["lpfFreq"] = AppState.adpEqLpfFreq
                AppState.adpEqBypass = prevBypass
                AppState.adpEqPresetId = prevPreset
                AppState.adpEqRecover = prevRec
                AppState.adpEqTame = prevTame
                AppState.adpEqBias = prevBias
                AppState.adpEqBrighten = prevBright
                AppState.adpEqHpfFreq = prevHpf
                AppState.adpEqLpfFreq = prevLpf
            }
            25 -> {
                val prevBypass = AppState.puncherBypass
                val prevPunch = AppState.puncherPunch
                val prevBias = AppState.puncherBias
                val prevCurve = AppState.puncherCurve
                val prevClipper = AppState.puncherClipper
                val prevFilterMode = AppState.puncherFilterMode
                val prevFilterIsolate = AppState.puncherFilterIsolate
                DspNative.withInstance(25, slotId) { preset.apply() }
                module.bypassed = false
                module.params["punch"] = AppState.puncherPunch
                module.params["bias"] = AppState.puncherBias
                module.params["curveIndex"] = AppState.puncherCurve.toFloat()
                module.params["clipperEnabled"] = if (AppState.puncherClipper) 1f else 0f
                module.params["filterMode"] = AppState.puncherFilterMode.toFloat()
                module.params["filterIsolate"] = if (AppState.puncherFilterIsolate) 1f else 0f
                AppState.puncherBypass = prevBypass
                AppState.puncherPunch = prevPunch
                AppState.puncherBias = prevBias
                AppState.puncherCurve = prevCurve
                AppState.puncherClipper = prevClipper
                AppState.puncherFilterMode = prevFilterMode
                AppState.puncherFilterIsolate = prevFilterIsolate
            }
            26 -> {
                val prevBypass = AppState.intensifyBypass
                val prevIntensity = AppState.intensifyIntensity
                val prevBias = AppState.intensifyBias
                val prevDetail = AppState.intensifyDetailMix
                val prevDrive = AppState.intensifyDrive
                val prevSatMode = AppState.intensifySatMode
                val prevDynPreserve = AppState.intensifyDynPreserve
                val prevCeiling = AppState.intensifyCeilingDb
                DspNative.withInstance(26, slotId) { preset.apply() }
                module.bypassed = false
                module.params["intensity"] = AppState.intensifyIntensity
                module.params["bias"] = AppState.intensifyBias
                module.params["detailMix"] = AppState.intensifyDetailMix
                module.params["drive"] = AppState.intensifyDrive
                module.params["satMode"] = AppState.intensifySatMode.toFloat()
                module.params["dynPreserve"] = AppState.intensifyDynPreserve
                module.params["ceilingDb"] = AppState.intensifyCeilingDb
                AppState.intensifyBypass = prevBypass
                AppState.intensifyIntensity = prevIntensity
                AppState.intensifyBias = prevBias
                AppState.intensifyDetailMix = prevDetail
                AppState.intensifyDrive = prevDrive
                AppState.intensifySatMode = prevSatMode
                AppState.intensifyDynPreserve = prevDynPreserve
                AppState.intensifyCeilingDb = prevCeiling
            }
            27 -> {
                val prevBypass = AppState.perfectEndsBypass
                val prevMode = AppState.perfectEndsMode
                val prevLow = AppState.perfectEndsHatLowHz
                val prevHigh = AppState.perfectEndsHatHighHz
                val prevSoft = AppState.perfectEndsSoftness
                val prevWidth = AppState.perfectEndsStereoWidth
                val prevMix = AppState.perfectEndsMix
                DspNative.withInstance(27, slotId) { preset.apply() }
                module.bypassed = false
                module.params["mode"] = AppState.perfectEndsMode.toFloat()
                module.params["hatLowHz"] = AppState.perfectEndsHatLowHz
                module.params["hatHighHz"] = AppState.perfectEndsHatHighHz
                module.params["softness"] = AppState.perfectEndsSoftness
                module.params["stereoWidth"] = AppState.perfectEndsStereoWidth
                module.params["mix"] = AppState.perfectEndsMix
                AppState.perfectEndsBypass = prevBypass
                AppState.perfectEndsMode = prevMode
                AppState.perfectEndsHatLowHz = prevLow
                AppState.perfectEndsHatHighHz = prevHigh
                AppState.perfectEndsSoftness = prevSoft
                AppState.perfectEndsStereoWidth = prevWidth
                AppState.perfectEndsMix = prevMix
            }
            else -> DspNative.withInstance(moduleId, slotId) { preset.apply() }
        }

        try {
            DspNative.setModuleInstanceBypass(moduleId, slotId, false)
        } catch (_: Throwable) {}

        if (prevActivePreset != null) {
            activeModulePresets[moduleId] = prevActivePreset
        } else {
            activeModulePresets.remove(moduleId)
        }
        module.stringParams["activePreset"] = preset.name
        module.paramVersion++
    }
}

@Composable
fun ModulePresetSelectorDialog(
    moduleId: Int,
    moduleName: String,
    module: DspModuleState? = null,
    onDismiss: () -> Unit
) {
    val presets = remember(moduleId) { ModulePresetRepository.getPresetsForModule(moduleId) }
    val activePreset = if ((module?.slotId ?: 0) > 0) {
        module?.stringParams?.get("activePreset")
    } else {
        ModulePresetRepository.activeModulePresets[moduleId]
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkGray),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, AppState.invertedAccentColor.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = AppState.invertedAccentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Presets: ${moduleName.replace("\n", " ")}",
                                color = White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Configurações profissionais de masterização",
                                color = LightGray,
                                fontSize = 10.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = LightGray)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MediumGray)
                Spacer(modifier = Modifier.height(12.dp))

                if (presets.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Nenhum preset específico para este módulo.", color = LightGray, fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(presets) { preset ->
                            val isSelected = activePreset == preset.name
                            Surface(
                                onClick = {
                                    ModulePresetRepository.applyPresetToModule(moduleId, preset, module)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) AppState.themeColor.copy(alpha = 0.2f) else MediumGray,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) AppState.invertedAccentColor else Color.Transparent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = preset.name,
                                                color = if (isSelected) AppState.invertedAccentColor else White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Surface(
                                                color = AppState.invertedAccentColor.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = preset.tag,
                                                    color = AppState.invertedAccentColor,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        if (isSelected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Active",
                                                tint = AppState.invertedAccentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = preset.description,
                                        color = LightGray,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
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
