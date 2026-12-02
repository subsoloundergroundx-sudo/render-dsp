package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppState
import com.example.DspModuleState
import com.example.DspNative
import com.example.ui.theme.NokiaSansFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

/**
 * DSP: SPIFF TEXTURE - ULTRA OPTIMIZED SPECTRAL TRANSIENT PROCESSOR UI
 * 
 * Optimized for Snapdragon Kryo/Adreno architectures and 60/90/120Hz display refresh.
 * Features isolated draw phases to minimize Compose recompositions, adaptive DPI sizing,
 * and immediate real-time parameter synchronization.
 */
@Composable
fun SpiffTextureControls(
    module: DspModuleState? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slotId = module?.slotId ?: 0
    val isClone = slotId > 0 && module != null
    val stateKey = Triple(module?.instanceId, module?.paramVersion, slotId)
    val pMap = module?.params

    var cBypass by remember(stateKey, module?.bypassed) { mutableStateOf(module?.bypassed ?: false) }
    var cModoProc by remember(stateKey) { mutableIntStateOf((pMap?.get("modoProc") ?: 0f).toInt()) }
    var cModoOp by remember(stateKey) { mutableIntStateOf((pMap?.get("modoOp") ?: 0f).toInt()) }
    var cModoAud by remember(stateKey) { mutableIntStateOf((pMap?.get("modoAud") ?: 0f).toInt()) }
    var cLookahead by remember(stateKey) { mutableIntStateOf((pMap?.get("lookahead") ?: 480f).toInt()) }
    var cProf by remember(stateKey) { mutableFloatStateOf(pMap?.get("prof") ?: 0.5f) }
    var cSens by remember(stateKey) { mutableFloatStateOf(pMap?.get("sens") ?: 0.5f) }
    var cAtkDec by remember(stateKey) { mutableFloatStateOf(pMap?.get("atkDec") ?: 0.5f) }
    var cSmart by remember(stateKey) { mutableStateOf((pMap?.get("smart") ?: 1f) > 0.5f) }
    var cLowCut by remember(stateKey) { mutableFloatStateOf(pMap?.get("lowCut") ?: 20f) }
    var cHighCut by remember(stateKey) { mutableFloatStateOf(pMap?.get("highCut") ?: 20000f) }

    val curBypass = if (isClone) cBypass else AppState.spiffTextureBypass
    val curModoProc = if (isClone) cModoProc else AppState.spiffTextureModoProcessamento
    val curModoOp = if (isClone) cModoOp else AppState.spiffTextureModoOperacao
    val curModoAud = if (isClone) cModoAud else AppState.spiffTextureModoAudicao
    val curLookahead = if (isClone) cLookahead else AppState.spiffTextureLookaheadAmostras
    val curProf = if (isClone) cProf else AppState.spiffTextureProfundidade
    val curSens = if (isClone) cSens else AppState.spiffTextureSensibilidadeBase
    val curAtkDec = if (isClone) cAtkDec else AppState.spiffTextureAtaqueDecaimento
    val curSmart = if (isClone) cSmart else AppState.spiffTextureModoSmartAtivo
    val curLowCut = if (isClone) cLowCut else AppState.spiffTextureLowCutHz
    val curHighCut = if (isClone) cHighCut else AppState.spiffTextureHighCutHz

    // High-frequency telemetry states (isolated from static controls)
    var telemetry by remember(stateKey) { mutableStateOf(FloatArray(10)) }
    var spectralCurve by remember(stateKey) { mutableStateOf(FloatArray(64) { 1.0f }) }

    fun syncAllParams() {
        if (!DspNative.isNativeLoaded) return
        try {
            DspNative.withInstance(16, slotId) {
                DspNative.setSpiffTextureBypass(if (isClone) cBypass else AppState.spiffTextureBypass)
                DspNative.setSpiffTextureModoProcessamento(if (isClone) cModoProc else AppState.spiffTextureModoProcessamento)
                DspNative.setSpiffTextureModoOperacao(if (isClone) cModoOp else AppState.spiffTextureModoOperacao)
                DspNative.setSpiffTextureModoAudicao(if (isClone) cModoAud else AppState.spiffTextureModoAudicao)
                DspNative.setSpiffTextureLookahead(if (isClone) cLookahead else AppState.spiffTextureLookaheadAmostras)
                DspNative.setSpiffTextureProfundidade(if (isClone) cProf else AppState.spiffTextureProfundidade)
                DspNative.setSpiffTextureSensibilidade(if (isClone) cSens else AppState.spiffTextureSensibilidadeBase)
                DspNative.setSpiffTextureAtaqueDecaimento(if (isClone) cAtkDec else AppState.spiffTextureAtaqueDecaimento)
                DspNative.setSpiffTextureModoSmart(if (isClone) cSmart else AppState.spiffTextureModoSmartAtivo)
                DspNative.setSpiffTextureFrequencyCut(
                    if (isClone) cLowCut else AppState.spiffTextureLowCutHz,
                    if (isClone) cHighCut else AppState.spiffTextureHighCutHz
                )
            }
        } catch (ignored: Throwable) {}
    }

    val telemPool = remember(stateKey) { arrayOf(FloatArray(10), FloatArray(10)) }
    val curvePool = remember(stateKey) { arrayOf(FloatArray(64) { 1.0f }, FloatArray(64) { 1.0f }) }

    LaunchedEffect(stateKey, AppState.isAudioPlaying, curBypass) {
        syncAllParams()
        var idx = 0
        try {
            if (DspNative.isNativeLoaded) {
                DspNative.withInstance(16, slotId) {
                    DspNative.getSpiffTextureTelemetry(telemPool[idx])
                    DspNative.getSpiffTextureCurve(curvePool[idx])
                }
                telemetry = telemPool[idx]
                spectralCurve = curvePool[idx]
            }
        } catch (ignored: Throwable) {}

        if (!AppState.isAudioPlaying || curBypass) return@LaunchedEffect

        while (isActive) {
            delay(33) // ~30 FPS telemetry polling without per-frame heap allocations
            idx = 1 - idx
            try {
                if (DspNative.isNativeLoaded) {
                    DspNative.withInstance(16, slotId) {
                        DspNative.getSpiffTextureTelemetry(telemPool[idx])
                        DspNative.getSpiffTextureCurve(curvePool[idx])
                    }
                    telemetry = telemPool[idx]
                    spectralCurve = curvePool[idx]
                }
            } catch (ignored: Throwable) {}
        }
    }

    val isBoost = curModoOp == 0
    val isDelta = curModoAud == 1
    val isInChain = if (module != null) true else AppState.chainOrder.contains(16)
    val chainIndex = if (module != null) {
        val firstIdx = AppState.chainOrder.indexOf(16)
        if (firstIdx >= 0) firstIdx + slotId else slotId
    } else {
        AppState.chainOrder.indexOf(16)
    }
    val primaryAccent = if (isDelta) Color(0xFFF59E0B) else if (isBoost) Color(0xFF38BDF8) else Color(0xFF818CF8)

    // Center layout for tablets, foldables, and wide screens with adaptive DPI
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10)),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. HEADER BANNER
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF10141E).copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = primaryAccent.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, primaryAccent),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = primaryAccent,
                                        modifier = Modifier.padding(5.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        if (isClone) "SPIFF TEXTURE #${slotId + 1}" else "SPIFF TEXTURE",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = NokiaSansFontFamily,
                                        letterSpacing = 0.5.sp
                                    )
                                    Text(
                                        "Processador Espectral • STFT Overlap-Add",
                                        color = Color(0xFF64748B),
                                        fontSize = 10.sp,
                                        fontFamily = NokiaSansFontFamily
                                    )
                                }
                            }

                            // Bypass Touch Button (48dp target)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (curBypass) Color(0xFF331A1D) else Color(0xFF0B2E24),
                                border = BorderStroke(
                                    1.dp,
                                    if (curBypass) Color(0xFFEF4444) else Color(0xFF10B981)
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val next = !curBypass
                                        if (isClone) cBypass = next else AppState.spiffTextureBypass = next
                                        module?.bypassed = next
                                        syncAllParams()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (curBypass) Color(0xFFEF4444) else Color(0xFF10B981))
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (curBypass) "BYPASS" else "ACTIVE",
                                        color = if (curBypass) Color(0xFFF87171) else Color(0xFF34D399),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = NokiaSansFontFamily
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SpiffBadge(
                                    label = if (curModoProc == 1) "OFFLINE (8192)" else "REALTIME (512)",
                                    color = if (curModoProc == 1) Color(0xFFA855F7) else Color(0xFF00E5FF)
                                )
                                SpiffBadge(
                                    label = if (isBoost) "BOOST" else "CUT",
                                    color = if (isBoost) Color(0xFF00E5FF) else Color(0xFFA855F7)
                                )
                                if (isDelta) SpiffBadge(label = "DELTA AUDITION", color = Color(0xFFF59E0B))
                            }

                            Text(
                                "${(curLookahead / 48f).toInt()} ms Lookahead",
                                color = Color(0xFF94A3B8),
                                fontSize = 9.sp,
                                fontFamily = NokiaSansFontFamily
                            )
                        }
                    }
                }
            }

            // 2. MASTER CHAIN ROUTING & VU METERS
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0D121B),
                    border = BorderStroke(1.dp, if (isInChain) Color(0xFF10B981).copy(alpha = 0.5f) else Color(0xFFEF4444).copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isInChain && !curBypass) Color(0xFF10B981) else Color(0xFFEF4444))
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isInChain) "MASTER CHAIN (SLOT ${chainIndex + 1})" else "FORA DA MASTER CHAIN",
                                    color = if (isInChain) Color(0xFF34D399) else Color(0xFFF87171),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = NokiaSansFontFamily
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (!curBypass) Color(0xFF0B2E24) else Color(0xFF263244),
                                    border = BorderStroke(1.dp, if (!curBypass) Color(0xFF10B981) else Color(0xFF475569)),
                                    modifier = Modifier.clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val next = !curBypass
                                        if (isClone) cBypass = next else AppState.spiffTextureBypass = next
                                        module?.bypassed = next
                                        syncAllParams()
                                    }
                                ) {
                                    Text(
                                        if (!curBypass) "NA CHAIN" else "BYPASSED",
                                        color = if (!curBypass) Color(0xFF34D399) else Color(0xFFF87171),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = NokiaSansFontFamily,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF1E2838),
                                    border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.6f)),
                                    modifier = Modifier.clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (isClone) {
                                            cBypass = false
                                            cModoOp = 0; pMap?.put("modoOp", 0f)
                                            cProf = 1.0f; pMap?.put("prof", 1.0f)
                                            cSens = 0.6f; pMap?.put("sens", 0.6f)
                                            cSmart = true; pMap?.put("smart", 1f)
                                            cModoAud = 0; pMap?.put("modoAud", 0f)
                                        } else {
                                            AppState.spiffTextureBypass = false
                                            AppState.spiffTextureModoOperacao = 0
                                            AppState.spiffTextureProfundidade = 1.0f
                                            AppState.spiffTextureSensibilidadeBase = 0.6f
                                            AppState.spiffTextureModoSmartAtivo = true
                                            AppState.spiffTextureModoAudicao = 0
                                        }
                                        module?.bypassed = false
                                        syncAllParams()
                                    }
                                ) {
                                    Text(
                                        "TESTE +12dB",
                                        color = Color(0xFF00E5FF),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = NokiaSansFontFamily,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Isolated Real-Time VU Meters (GPU Render)
                        SpiffLiveVuMeters(
                            inRms = telemetry.getOrElse(5) { 0f },
                            outRms = telemetry.getOrElse(6) { 0f }
                        )
                    }
                }
            }

            // 3. BOOST vs CUT & NORMAL vs DELTA
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0E121B),
                    border = BorderStroke(1.dp, Color(0xFF1E2838))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isBoost) Color(0xFF00E5FF).copy(alpha = 0.2f) else Color(0xFF141A24),
                                border = BorderStroke(1.dp, if (isBoost) Color(0xFF00E5FF) else Color(0xFF263244)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (isClone) { cModoOp = 0; pMap?.put("modoOp", 0f) }
                                            else AppState.spiffTextureModoOperacao = 0
                                            syncAllParams()
                                        }
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = if (isBoost) Color(0xFF00E5FF) else Color(0xFF64748B), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("BOOST", color = if (isBoost) Color(0xFF00E5FF) else Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = NokiaSansFontFamily)
                                    }
                                    Text("Acentuação com saturação", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (!isBoost) Color(0xFFA855F7).copy(alpha = 0.2f) else Color(0xFF141A24),
                                border = BorderStroke(1.dp, if (!isBoost) Color(0xFFA855F7) else Color(0xFF263244)),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (isClone) { cModoOp = 1; pMap?.put("modoOp", 1f) }
                                        else AppState.spiffTextureModoOperacao = 1
                                        syncAllParams()
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = if (!isBoost) Color(0xFFA855F7) else Color(0xFF64748B), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("CUT", color = if (!isBoost) Color(0xFFA855F7) else Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = NokiaSansFontFamily)
                                    }
                                    Text("Atenuação cirúrgica", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
                                }
                            }
                        }

                        // Delta Mode Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("MODO DELTA (AUDIÇÃO CIRÚRGICA)", color = if (isDelta) Color(0xFFF59E0B) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = NokiaSansFontFamily)
                                Text("Isola exclusivamente a variação de transiente processada", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
                            }

                            Switch(
                                checked = isDelta,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val v = if (it) 1 else 0
                                    if (isClone) { cModoAud = v; pMap?.put("modoAud", v.toFloat()) }
                                    else AppState.spiffTextureModoAudicao = v
                                    syncAllParams()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFF59E0B),
                                    checkedTrackColor = Color(0xFFF59E0B).copy(alpha = 0.3f)
                                )
                            )
                        }

                        // High Resolution Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("ALTA RESOLUÇÃO OFFLINE (8192 FFT)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = NokiaSansFontFamily)
                                Text("Resolução espectral cirúrgica para bounce e master", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
                            }

                            Switch(
                                checked = curModoProc == 1,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val v = if (it) 1 else 0
                                    if (isClone) { cModoProc = v; pMap?.put("modoProc", v.toFloat()) }
                                    else AppState.spiffTextureModoProcessamento = v
                                    syncAllParams()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFA855F7),
                                    checkedTrackColor = Color(0xFFA855F7).copy(alpha = 0.3f)
                                )
                            )
                        }
                    }
                }
            }

            // 4. ISOLATED SPECTRAL GAIN CANVAS (Renders on GPU at 60/90/120Hz)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0E121B),
                    border = BorderStroke(1.dp, Color(0xFF1E2838))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "CURVA ESPECTRAL DINÂMICA",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = NokiaSansFontFamily
                            )
                            Text(
                                if (isDelta) "AUDITANDO DELTA" else if (isBoost) "+ BOOST ATIVO" else "- CUT ATIVO",
                                color = primaryAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = NokiaSansFontFamily
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        SpiffSpectralCanvas(
                            curve = spectralCurve,
                            accentColor = primaryAccent
                        )
                    }
                }
            }

            // 5. SURGICAL KNOBS (Tactile & Instant Real-Time Response)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0E121B),
                    border = BorderStroke(1.dp, Color(0xFF1E2838))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "PARÂMETROS CIRÚRGICOS EM TEMPO REAL",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = NokiaSansFontFamily
                        )

                        // Depth Slider
                        SpiffControlSlider(
                            label = "Profundidade (Depth)",
                            valueStr = "${(curProf * 100).toInt()}%",
                            value = curProf,
                            accent = primaryAccent,
                            onValueChange = {
                                if (isClone) { cProf = it; pMap?.put("prof", it) }
                                else AppState.spiffTextureProfundidade = it
                                syncAllParams()
                            }
                        )

                        // Sensitivity Slider
                        SpiffControlSlider(
                            label = "Sensibilidade Base (Sensitivity)",
                            valueStr = "${(curSens * 100).toInt()}%",
                            value = curSens,
                            accent = primaryAccent,
                            onValueChange = {
                                if (isClone) { cSens = it; pMap?.put("sens", it) }
                                else AppState.spiffTextureSensibilidadeBase = it
                                syncAllParams()
                            }
                        )

                        // Decay Envelope Slider
                        SpiffControlSlider(
                            label = "Ataque & Decaimento (Decay)",
                            valueStr = "${(curAtkDec * 100).toInt()}%",
                            value = curAtkDec,
                            accent = primaryAccent,
                            onValueChange = {
                                if (isClone) { cAtkDec = it; pMap?.put("atkDec", it) }
                                else AppState.spiffTextureAtaqueDecaimento = it
                                syncAllParams()
                            }
                        )

                        // Lookahead Slider
                        SpiffControlSlider(
                            label = "Lookahead (Amostras / ms)",
                            valueStr = "$curLookahead spl (${String.format("%.1f", curLookahead / 48f)} ms)",
                            value = curLookahead / 2048f,
                            accent = primaryAccent,
                            onValueChange = {
                                val spl = (it * 2048f).toInt()
                                if (isClone) { cLookahead = spl; pMap?.put("lookahead", spl.toFloat()) }
                                else AppState.spiffTextureLookaheadAmostras = spl
                                syncAllParams()
                            }
                        )

                        // Smart Mode Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("ANÁLISE SMART ADAPTATIVA", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = NokiaSansFontFamily)
                                Text("Ajuste estatístico automático do limiar de detecção", color = Color(0xFF64748B), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
                            }

                            Switch(
                                checked = curSmart,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (isClone) { cSmart = it; pMap?.put("smart", if (it) 1f else 0f) }
                                    else AppState.spiffTextureModoSmartAtivo = it
                                    syncAllParams()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF10B981),
                                    checkedTrackColor = Color(0xFF10B981).copy(alpha = 0.3f)
                                )
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

@Composable
private fun SpiffLiveVuMeters(inRms: Float, outRms: Float) {
    val inDb = if (inRms > 1e-5f) (20f * log10(inRms)).coerceIn(-60f, 6f) else -60f
    val outDb = if (outRms > 1e-5f) (20f * log10(outRms)).coerceIn(-60f, 6f) else -60f

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Input RMS", color = Color(0xFF94A3B8), fontSize = 9.sp, fontFamily = NokiaSansFontFamily)
                Text("${String.format("%.1f", inDb)} dB", color = Color(0xFF38BDF8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF1E2838))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(((inDb + 60f) / 66f).coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(Color(0xFF38BDF8))
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Output RMS", color = Color(0xFF94A3B8), fontSize = 9.sp, fontFamily = NokiaSansFontFamily)
                Text("${String.format("%.1f", outDb)} dB", color = Color(0xFF34D399), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF1E2838))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(((outDb + 60f) / 66f).coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(Color(0xFF34D399))
                )
            }
        }
    }
}

@Composable
private fun SpiffSpectralCanvas(curve: FloatArray, accentColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF080B10))
            .border(1.dp, Color(0xFF1E2838), RoundedCornerShape(10.dp))
    ) {
        val path = remember { Path() }
        val fillPath = remember { Path() }
        val gridNormX = remember {
            floatArrayOf(100f, 1000f, 10000f).map { freq ->
                (ln(freq / 20.0) / ln(1000.0)).toFloat().coerceIn(0f, 1f)
            }.toFloatArray()
        }
        val fillBrush = remember(accentColor) {
            Brush.verticalGradient(colors = listOf(accentColor.copy(alpha = 0.25f), Color.Transparent))
        }
        val strokeBrush = remember(accentColor) {
            Brush.horizontalGradient(listOf(accentColor, accentColor.copy(alpha = 0.8f)))
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val midY = h * 0.5f

            // Baseline 0 dB
            drawLine(Color(0xFF263244), Offset(0f, midY), Offset(w, midY), 1f)

            // Logarithmic grid
            for (normX in gridNormX) {
                val x = normX * w
                drawLine(Color(0xFF151C28), Offset(x, 0f), Offset(x, h), 1f)
            }

            if (curve.size > 1) {
                path.reset()
                fillPath.reset()
                val stepX = w / (curve.size - 1)

                fillPath.moveTo(0f, midY)
                for (i in curve.indices) {
                    val g = curve[i].coerceIn(0.05f, 4.0f)
                    val dbDiff = 20f * log10(g)
                    val y = (midY - (dbDiff / 14f) * (midY * 0.85f)).coerceIn(4f, h - 4f)
                    val x = i * stepX

                    if (i == 0) {
                        path.moveTo(x, y)
                        fillPath.lineTo(x, y)
                    } else {
                        path.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, midY)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = fillBrush
                )

                drawPath(
                    path = path,
                    brush = strokeBrush,
                    style = Stroke(width = 2.5f)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp)
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("20 Hz", color = Color(0xFF475569), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
            Text("1 kHz", color = Color(0xFF475569), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
            Text("20 kHz", color = Color(0xFF475569), fontSize = 8.sp, fontFamily = NokiaSansFontFamily)
        }
    }
}

@Composable
private fun SpiffControlSlider(
    label: String,
    valueStr: String,
    value: Float,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 10.sp, fontFamily = NokiaSansFontFamily)
            Text(valueStr, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
        )
    }
}

@Composable
private fun SpiffBadge(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            label,
            color = color,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = NokiaSansFontFamily,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
