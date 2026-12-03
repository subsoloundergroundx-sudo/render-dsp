package com.example.project

import com.example.AppState
import com.example.DspNative
import org.json.JSONArray
import org.json.JSONObject

object ProjectSerializer {

    /**
     * Serializes current session into a JSON string containing all plugin parameters.
     */
    fun serializeCurrentState(): String {
        val root = JSONObject()

        // Global / Master
        root.put("globalBypass", AppState.globalBypass)
        root.put("sourceSampleRate", AppState.sourceSampleRate)
        root.put("sourceChannels", AppState.sourceChannels)
        root.put("lastImportedTrackName", AppState.lastImportedTrackName ?: "")
        root.put("importedAudioPath", AppState.importedAudioPath ?: "")
        root.put("audioSourceUri", AppState.audioSourceUri ?: "")

        // 0: EQ
        val eqObj = JSONObject().apply {
            put("bypass", AppState.eqBypass)
            put("mode", AppState.eqMode)
            put("activeChannel", AppState.eqActiveChannel)
            val leftGains = JSONArray()
            for (g in AppState.eqGains[0]) leftGains.put(g.toDouble())
            val rightGains = JSONArray()
            for (g in AppState.eqGains[1]) rightGains.put(g.toDouble())
            put("leftGains", leftGains)
            put("rightGains", rightGains)
        }
        root.put("eq", eqObj)

        // 1: Comp
        val compObj = JSONObject().apply {
            put("bypass", AppState.compBypass)
            put("threshold", AppState.compThreshold.toDouble())
            put("ratio", AppState.compRatio.toDouble())
            put("attack", AppState.compAttack.toDouble())
            put("release", AppState.compRelease.toDouble())
            put("makeup", AppState.compMakeup.toDouble())
            put("thresholdDb", AppState.compThresholdDb.toDouble())
            put("attackMs", AppState.compAttackMs.toDouble())
            put("releaseMs", AppState.compReleaseMs.toDouble())
            put("makeupDb", AppState.compMakeupDb.toDouble())
            put("kneeDb", AppState.compKneeDb.toDouble())
            put("lookaheadMs", AppState.compLookaheadMs.toDouble())
            put("lookaheadEnabled", AppState.compLookaheadEnabled)
            put("timeFreqMode", AppState.compTimeFreqMode)
            put("granularityMode", AppState.compGranularityMode)
            put("granularity", AppState.compGranularity.toDouble())
            put("mix", AppState.compMix.toDouble())
            put("stereoLink", AppState.compStereoLink.toDouble())
            put("autoMakeup", AppState.compAutoMakeup)
            put("sidechainHpf", AppState.compSidechainHpf.toDouble())
            val nodesArr = JSONArray()
            for (i in 0..3) {
                nodesArr.put(JSONObject().apply {
                    put("freq", AppState.compNodeFreqs[i].toDouble())
                    put("gainDb", AppState.compNodeGains[i].toDouble())
                    put("q", AppState.compNodeQs[i].toDouble())
                    put("ratioMult", AppState.compNodeRatioMults[i].toDouble())
                    put("granularity", AppState.compNodeGranularities[i].toDouble())
                    put("textureType", AppState.compNodeTextures[i])
                })
            }
            put("nodes", nodesArr)
        }
        root.put("comp", compObj)

        // 2: Clipper
        val clipperObj = JSONObject().apply {
            put("bypass", AppState.clipperBypass)
            put("shape", AppState.clipperShape)
            put("inputGain", AppState.clipperInputGain.toDouble())
            put("threshold", AppState.clipperThreshold.toDouble())
            put("softness", AppState.clipperSoftness.toDouble())
            put("outputGain", AppState.clipperOutputGain.toDouble())
            put("mix", AppState.clipperMix.toDouble())
            put("erosion", AppState.clipperErosion.toDouble())
            put("slew", AppState.clipperSlew.toDouble())
            put("asymmetry", AppState.clipperAsymmetry.toDouble())
            put("enableDPC", AppState.clipperEnableDPC)
            put("dpcCutoff", AppState.clipperDpcCutoff.toDouble())
            put("dpcDetailMix", AppState.clipperDpcDetailMix.toDouble())
        }
        root.put("clipper", clipperObj)

        // 4: Inflator
        val inflatorObj = JSONObject().apply {
            put("bypass", AppState.inflatorBypass)
            put("drive", AppState.inflatorDrive.toDouble())
            put("curve", AppState.inflatorCurve.toDouble())
            put("mix", AppState.inflatorMix.toDouble())
            put("autoGain", AppState.inflatorAutoGain)
            put("oversampling", AppState.inflatorOversampling)
        }
        root.put("inflator", inflatorObj)

        // 5: Transient Shaper
        val tsObj = JSONObject().apply {
            put("bypass", AppState.tsBypass)
            put("freqLowMid", AppState.tsFreqLowMid.toDouble())
            put("freqMidHigh", AppState.tsFreqMidHigh.toDouble())
            put("lookaheadMs", AppState.tsLookaheadMs.toDouble())
            put("attackMs", AppState.tsAttackMs.toDouble())
            put("releaseMs", AppState.tsReleaseMs.toDouble())
            put("sensitivity", AppState.tsSensitivity.toDouble())
            val thresh = JSONArray()
            for (v in AppState.tsThresholds) thresh.put(v.toDouble())
            val drives = JSONArray()
            for (v in AppState.tsDrives) drives.put(v.toDouble())
            val mixes = JSONArray()
            for (v in AppState.tsMixes) mixes.put(v.toDouble())
            val sats = JSONArray()
            for (v in AppState.tsSatTypes) sats.put(v)
            val deltas = JSONArray()
            for (v in AppState.tsDeltas) deltas.put(v)
            put("thresholds", thresh)
            put("drives", drives)
            put("mixes", mixes)
            put("satTypes", sats)
            put("deltas", deltas)
        }
        root.put("transientShaper", tsObj)

        // 6: Imager
        val imagerObj = JSONObject().apply {
            put("bypass", AppState.imBypass)
            put("freqLowMid", AppState.imFreqLowMid.toDouble())
            put("freqMidHigh", AppState.imFreqMidHigh.toDouble())
            put("monomaker", AppState.imMonomaker.toDouble())
            val widths = JSONArray()
            for (w in AppState.imWidth) widths.put(w.toDouble())
            put("widths", widths)
        }
        root.put("imager", imagerObj)

        // 7: FFTX
        val fftxObj = JSONObject().apply {
            put("bypass", AppState.fftxBypass)
            put("intensity", AppState.fftxIntensity.toDouble())
            put("tame", AppState.fftxTame.toDouble())
            put("recover", AppState.fftxRecover.toDouble())
            put("boost", AppState.fftxBoost.toDouble())
            put("threshold", AppState.fftxThreshold.toDouble())
            put("attackMs", AppState.fftxAttackMs.toDouble())
            put("releaseMs", AppState.fftxReleaseMs.toDouble())
            put("mix", AppState.fftxMix.toDouble())
            put("oversampling", AppState.fftxOversampling)
            put("lowFreq", AppState.fftxLowFreq.toDouble())
            put("highFreq", AppState.fftxHighFreq.toDouble())
            put("sharpness", AppState.fftxSharpness.toDouble())
            put("lookaheadMs", AppState.fftxLookaheadMs.toDouble())
        }
        root.put("fftx", fftxObj)

        // 8: MB Dynamics
        val mbDynObj = JSONObject().apply {
            put("bypass", AppState.mbDynBypass)
            put("freqLowMid", AppState.mbDynFreqLowMid.toDouble())
            put("freqMidHigh", AppState.mbDynFreqMidHigh.toDouble())
            put("lookaheadMs", AppState.mbDynLookaheadMs.toDouble())
            put("lookaheadEnabled", AppState.mbDynLookaheadEnabled)
            put("stereoLink", AppState.mbDynStereoLink.toDouble())
            put("phaseMode", AppState.mbDynPhaseMode)
            val modes = JSONArray()
            for (v in AppState.mbDynModes) modes.put(v)
            val thresh = JSONArray()
            for (v in AppState.mbDynThresholds) thresh.put(v.toDouble())
            val ratios = JSONArray()
            for (v in AppState.mbDynRatios) ratios.put(v.toDouble())
            val ranges = JSONArray()
            for (v in AppState.mbDynRanges) ranges.put(v.toDouble())
            val attacks = JSONArray()
            for (v in AppState.mbDynAttacks) attacks.put(v.toDouble())
            val releases = JSONArray()
            for (v in AppState.mbDynReleases) releases.put(v.toDouble())
            val gains = JSONArray()
            for (v in AppState.mbDynGains) gains.put(v.toDouble())
            val knees = JSONArray()
            for (v in AppState.mbDynKnees) knees.put(v.toDouble())
            val bypasses = JSONArray()
            for (v in AppState.mbDynBypasses) bypasses.put(v)
            val solos = JSONArray()
            for (v in AppState.mbDynSolos) solos.put(v)
            val mutes = JSONArray()
            for (v in AppState.mbDynMutes) mutes.put(v)
            val makeups = JSONArray()
            for (v in AppState.mbDynAutoMakeups) makeups.put(v)
            put("modes", modes)
            put("thresholds", thresh)
            put("ratios", ratios)
            put("ranges", ranges)
            put("attacks", attacks)
            put("releases", releases)
            put("gains", gains)
            put("knees", knees)
            put("bypasses", bypasses)
            put("solos", solos)
            put("mutes", mutes)
            put("makeups", makeups)
        }
        root.put("mbDynamics", mbDynObj)

        // 9: JSFX
        val jsfxObj = JSONObject().apply {
            put("bypass", AppState.jsfxBypass)
            put("scriptName", AppState.jsfxLoadedScriptName)
            put("scriptCode", AppState.jsfxScriptCode)
        }
        root.put("jsfx", jsfxObj)

        // 10: TSE
        val tseObj = JSONObject().apply {
            put("bypass", AppState.tseBypass)
            put("lowMidFreq", AppState.tseLowMidFreq.toDouble())
            put("midHighFreq", AppState.tseMidHighFreq.toDouble())
            put("crossoverSlope", AppState.tseCrossoverSlope)
            put("sensitivity", AppState.tseSensitivity.toDouble())
            put("threshold", AppState.tseThreshold.toDouble())
            put("transientDecayMs", AppState.tseTransientDecayMs.toDouble())
            put("phaseSafetyThreshold", AppState.tsePhaseSafetyThreshold.toDouble())
            put("phaseSafetyEnabled", AppState.tsePhaseSafetyEnabled)
            put("blend", AppState.tseBlend.toDouble())
            val widths = JSONArray()
            for (w in AppState.tseBandWidths) widths.put(w.toDouble())
            put("bandWidths", widths)
        }
        root.put("tse", tseObj)

        // 11: Montarbo DSP Pro / Multiband Processor
        val mbProObj = JSONObject().apply {
            put("bypass", AppState.mbProBypass)
            put("crossoverMode", AppState.mbProCrossoverMode)
            put("lowMidFreq", AppState.mbProLowMidFreq.toDouble())
            put("midHighFreq", AppState.mbProMidHighFreq.toDouble())
            put("lookaheadMs", AppState.mbProLookaheadMs.toDouble())
            put("masterMix", AppState.mbProMasterMix.toDouble())
            put("limiterEnabled", AppState.mbProLimiterEnabled)
            put("limiterCeiling", AppState.mbProLimiterCeiling.toDouble())
            put("limiterRelease", AppState.mbProLimiterRelease.toDouble())

            val satTypes = JSONArray()
            for (st in AppState.mbProSatType) satTypes.put(st)
            val drives = JSONArray()
            for (d in AppState.mbProDrive) drives.put(d.toDouble())
            val threshs = JSONArray()
            for (t in AppState.mbProThreshold) threshs.put(t.toDouble())
            val ratios = JSONArray()
            for (r in AppState.mbProRatio) ratios.put(r.toDouble())
            val attacks = JSONArray()
            for (a in AppState.mbProAttack) attacks.put(a.toDouble())
            val releases = JSONArray()
            for (rel in AppState.mbProRelease) releases.put(rel.toDouble())
            val mix = JSONArray()
            for (m in AppState.mbProMix) mix.put(m.toDouble())
            val bypass = JSONArray()
            for (b in AppState.mbProBandBypass) bypass.put(b)
            val mutes = JSONArray()
            for (mu in AppState.mbProBandMute) mutes.put(mu)
            val solos = JSONArray()
            for (so in AppState.mbProBandSolo) solos.put(so)
            val tapeColors = JSONArray()
            for (tc in AppState.mbProTapeColor) tapeColors.put(tc.toDouble())
            val reelSpeeds = JSONArray()
            for (rs in AppState.mbProReelSpeed) reelSpeeds.put(rs)

            put("satTypes", satTypes)
            put("drives", drives)
            put("thresholds", threshs)
            put("ratios", ratios)
            put("attacks", attacks)
            put("releases", releases)
            put("mix", mix)
            put("bandBypass", bypass)
            put("bandMute", mutes)
            put("bandSolo", solos)
            put("tapeColors", tapeColors)
            put("reelSpeeds", reelSpeeds)
        }
        root.put("montarbo", mbProObj)

        // 12: IR Convolver (James DSP TwoStageFFTConvolver + JdspImpResToolbox + VacuumTube)
        val irObj = JSONObject().apply {
            put("bypass", AppState.irConvolverBypass)
            put("mode", AppState.irConvolverMode)
            put("dryWet", AppState.irDryWetMix.toDouble())
            put("gainDb", AppState.irConvolverGainDb.toDouble())
            put("delayLMs", AppState.irConvolverDelayLMs.toDouble())
            put("delayRMs", AppState.irConvolverDelayRMs.toDouble())
            put("processingMode", AppState.irProcessingMode)
            put("startCutDb", AppState.irStartCutDb.toDouble())
            put("endCutDb", AppState.irEndCutDb.toDouble())
            put("normalize", AppState.irNormalize)
            put("tubeEnabled", AppState.irTubeEnabled)
            put("tubeDriveDb", AppState.irTubeDriveDb.toDouble())
            put("tubeFatness", AppState.irTubeFatness.toDouble())
        }
        root.put("irConvolver", irObj)

        // 15: Neural Transient Texture
        val ntObj = JSONObject().apply {
            put("bypass", AppState.neuralTransientBypass)
            put("inGain", AppState.neuralTransientInGain.toDouble())
            put("outGain", AppState.neuralTransientOutGain.toDouble())
            put("lookaheadMs", AppState.neuralTransientLookaheadMs.toDouble())
            put("fftSize", AppState.neuralTransientFftSize)
            put("sensitivity", AppState.neuralTransientSensitivity.toDouble())
            put("targetEnabled", AppState.neuralTransientTargetEnabled)
            put("targetLowHz", AppState.neuralTransientTargetLowHz.toDouble())
            put("targetHighHz", AppState.neuralTransientTargetHighHz.toDouble())
            put("softEnabled", AppState.neuralTransientSoftEnabled)
            put("softAmount", AppState.neuralTransientSoftAmount.toDouble())
            put("punchEnabled", AppState.neuralTransientPunchEnabled)
            put("punchAmount", AppState.neuralTransientPunchAmount.toDouble())
            put("textureEnabled", AppState.neuralTransientTextureEnabled)
            put("textureAmount", AppState.neuralTransientTextureAmount.toDouble())
            put("textureDensity", AppState.neuralTransientTextureDensity.toDouble())
            put("textureCharacter", AppState.neuralTransientTextureCharacter.toDouble())
            put("saturateEnabled", AppState.neuralTransientSaturateEnabled)
            put("saturateModel", AppState.neuralTransientSaturateModel)
            put("saturateDrive", AppState.neuralTransientSaturateDrive.toDouble())
            put("saturateMix", AppState.neuralTransientSaturateMix.toDouble())
            put("limiterSafeguard", AppState.neuralTransientLimiterSafeguard)
        }
        root.put("neuralTransient", ntObj)

        // 16: Spiff Texture
        val spiffObj = JSONObject().apply {
            put("bypass", AppState.spiffTextureBypass)
            put("modoProcessamento", AppState.spiffTextureModoProcessamento)
            put("modoOperacao", AppState.spiffTextureModoOperacao)
            put("modoAudicao", AppState.spiffTextureModoAudicao)
            put("lookaheadAmostras", AppState.spiffTextureLookaheadAmostras)
            put("profundidade", AppState.spiffTextureProfundidade.toDouble())
            put("sensibilidade", AppState.spiffTextureSensibilidadeBase.toDouble())
            put("ataqueDecaimento", AppState.spiffTextureAtaqueDecaimento.toDouble())
            put("modoSmart", AppState.spiffTextureModoSmartAtivo)
            put("lowCutHz", AppState.spiffTextureLowCutHz.toDouble())
            put("highCutHz", AppState.spiffTextureHighCutHz.toDouble())
        }
        root.put("spiffTexture", spiffObj)

        // 17: Vulf Compressor
        val vulfObj = JSONObject().apply {
            put("bypass", AppState.vulfCompBypass)
            put("compAmount", AppState.vulfCompAmount.toDouble())
            put("speed", AppState.vulfCompSpeed.toDouble())
            put("mix", AppState.vulfCompMix.toDouble())
            put("crunch", AppState.vulfCompCrunch.toDouble())
            put("wow", AppState.vulfCompWow.toDouble())
            put("flutter", AppState.vulfCompFlutter.toDouble())
            put("noise", AppState.vulfCompNoise.toDouble())
            put("noiseMode", AppState.vulfCompNoiseMode)
            put("noiseDuck", AppState.vulfCompNoiseDuck.toDouble())
            put("loss", AppState.vulfCompLoss.toDouble())
            put("highCutHz", AppState.vulfCompHighCutHz.toDouble())
            put("lowCutHz", AppState.vulfCompLowCutHz.toDouble())
            put("sidechainHpfHz", AppState.vulfCompSidechainHpfHz.toDouble())
            put("stereoLink", AppState.vulfCompStereoLink.toDouble())
            put("outGainDb", AppState.vulfCompOutGainDb.toDouble())
            put("oversampling", AppState.vulfCompOversampling)
            put("analogWarmth", AppState.vulfCompAnalogWarmth.toDouble())
        }
        root.put("vulfCompressor", vulfObj)

        val alignObj = JSONObject().apply {
            put("bypass", AppState.alignBypass)
            put("smartMode", AppState.alignSmartMode)
            put("autoAmount", AppState.alignAutoAmount.toDouble())
            put("monoLock", AppState.alignMonoLock)
            put("outGainDb", AppState.alignOutGainDb.toDouble())
            put("blend", AppState.alignBlend.toDouble())
            val phaseArr = JSONArray()
            val delayArr = JSONArray()
            val preserveArr = JSONArray()
            val bypassArr = JSONArray()
            for (b in 0 until 6) {
                phaseArr.put(AppState.alignBandPhaseShift.getOrElse(b) { 0f }.toDouble())
                delayArr.put(AppState.alignBandDelayMs.getOrElse(b) { 0f }.toDouble())
                preserveArr.put(AppState.alignBandStereoPreserve.getOrElse(b) { 1f }.toDouble())
                bypassArr.put(AppState.alignBandBypass.getOrElse(b) { false })
            }
            put("phaseShift", phaseArr)
            put("delayMs", delayArr)
            put("stereoPreserve", preserveArr)
            put("bandBypass", bypassArr)
        }
        root.put("align", alignObj)

        // 20: TryCompress
        val tryCompObj = JSONObject().apply {
            put("bypass", AppState.tryCompressBypass)
            put("gr", AppState.tryCompressGr.toDouble())
            put("recovery", AppState.tryCompressRecovery.toDouble())
            put("recAuto", AppState.tryCompressRecAuto)
            put("mix", AppState.tryCompressMix.toDouble())
            put("outDb", AppState.tryCompressOutDb.toDouble())
            put("detector", AppState.tryCompressDetector)
            put("voicing", AppState.tryCompressVoicing)
        }
        root.put("tryCompress", tryCompObj)

        // 21: SmartComp
        val smartCompObj = JSONObject().apply {
            put("bypass", AppState.smartCompBypass)
            put("amount", AppState.smartCompAmount.toDouble())
            put("drive", AppState.smartCompDrive.toDouble())
            put("mix", AppState.smartCompMix.toDouble())
            put("hpf", AppState.smartCompHpf.toDouble())
            put("lpf", AppState.smartCompLpf.toDouble())
            put("focusFreq", AppState.smartCompFocusFreq.toDouble())
            put("focusGain", AppState.smartCompFocusGain.toDouble())
            put("mode", AppState.smartCompMode)
        }
        root.put("smartComp", smartCompObj)

        // 22: BlomDynamics
        val blomDynObj = JSONObject().apply {
            put("bypass", AppState.blomDynamicsBypass)
            put("amount", AppState.blomDynamicsAmount.toDouble())
            put("punch", AppState.blomDynamicsPunch.toDouble())
            put("body", AppState.blomDynamicsBody.toDouble())
            put("air", AppState.blomDynamicsAir.toDouble())
            put("mix", AppState.blomDynamicsMix.toDouble())
        }
        root.put("blomDynamics", blomDynObj)

        // 24: ADP Adaptive EQ X
        val adpEqObj = JSONObject().apply {
            put("bypass", AppState.adpEqBypass)
            put("presetId", AppState.adpEqPresetId)
            put("recover", AppState.adpEqRecover.toDouble())
            put("tame", AppState.adpEqTame.toDouble())
            put("bias", AppState.adpEqBias.toDouble())
            put("brighten", AppState.adpEqBrighten.toDouble())
            put("hpfFreq", AppState.adpEqHpfFreq.toDouble())
            put("lpfFreq", AppState.adpEqLpfFreq.toDouble())
            put("msEnabled", AppState.adpEqMsEnabled)
            put("sideWidth", AppState.adpEqSideWidth.toDouble())
            put("sideTameFactor", AppState.adpEqSideTameFactor.toDouble())
            put("calibrationId", AppState.adpEqCalibrationId)
            put("calibrationMix", AppState.adpEqCalibrationMix.toDouble())
            put("limiterEnabled", AppState.adpEqLimiterEnabled)
            put("ceilingDb", AppState.adpEqCeilingDb.toDouble())
            put("limiterReleaseMs", AppState.adpEqLimiterReleaseMs.toDouble())
            put("stereoMode", AppState.adpEqStereoMode)
            put("stereoSpreadProfile", AppState.adpEqStereoSpreadProfile)
            put("monoCompatEnabled", AppState.adpEqMonoCompatEnabled)
            put("refTrackName", AppState.adpEqRefTrackName)
            put("hasRefCurve", AppState.adpEqHasRefCurve)
            val refArr = JSONArray()
            for (v in AppState.adpEqRefCurve) refArr.put(v.toDouble())
            put("refCurve", refArr)
        }
        root.put("adpAdaptiveEq", adpEqObj)

        // 25: Puncher One
        val puncherObj = JSONObject().apply {
            put("bypass", AppState.puncherBypass)
            put("punch", AppState.puncherPunch.toDouble())
            put("bias", AppState.puncherBias.toDouble())
            put("curveIndex", AppState.puncherCurve)
            put("clipperEnabled", AppState.puncherClipper)
            put("filterMode", AppState.puncherFilterMode)
            put("filterIsolate", AppState.puncherFilterIsolate)
        }
        root.put("puncherOne", puncherObj)

        // 26: Intensify
        val intensifyObj = JSONObject().apply {
            put("bypass", AppState.intensifyBypass)
            put("intensity", AppState.intensifyIntensity.toDouble())
            put("bias", AppState.intensifyBias.toDouble())
            put("detailMix", AppState.intensifyDetailMix.toDouble())
            put("drive", AppState.intensifyDrive.toDouble())
            put("satMode", AppState.intensifySatMode)
            put("dynPreserve", AppState.intensifyDynPreserve.toDouble())
            put("ceilingDb", AppState.intensifyCeilingDb.toDouble())
        }
        root.put("intensify", intensifyObj)

        // 27: Perfect Ends
        val perfectEndsObj = JSONObject().apply {
            put("bypass", AppState.perfectEndsBypass)
            put("mode", AppState.perfectEndsMode)
            put("hatLowHz", AppState.perfectEndsHatLowHz.toDouble())
            put("hatHighHz", AppState.perfectEndsHatHighHz.toDouble())
            put("softness", AppState.perfectEndsSoftness.toDouble())
            put("stereoWidth", AppState.perfectEndsStereoWidth.toDouble())
            put("mix", AppState.perfectEndsMix.toDouble())
        }
        root.put("perfectEnds", perfectEndsObj)

        // 28: Bloom Max Pro
        val bloomMaxProObj = JSONObject().apply {
            put("bypass", AppState.bloomMaxProBypass)
            put("amount", AppState.bloomAmount.toDouble())
            put("squash", AppState.bloomSquash.toDouble())
            put("tilt", AppState.bloomTilt.toDouble())
            put("transientFocus", AppState.bloomTransientFocus.toDouble())
            put("targetBlend", AppState.bloomTargetBlend.toDouble())
            put("biasLow", AppState.bloomBiasLow.toDouble())
            put("biasLoMid", AppState.bloomBiasLoMid.toDouble())
            put("biasHiMid", AppState.bloomBiasHiMid.toDouble())
            put("biasHigh", AppState.bloomBiasHigh.toDouble())
            put("hqRenderMode", AppState.bloomHqRenderMode)
        }
        root.put("bloomMaxPro", bloomMaxProObj)

        return root.toString(2)
    }

    private inline fun safeNative(crossinline action: () -> Unit) {
        if (DspNative.isNativeLoaded) {
            try {
                action()
            } catch (ignored: Throwable) {}
        }
    }

    /**
     * Restores state from JSON and synchronizes all parameters safely to C++ DSP Engine.
     */
    fun restoreState(chainJson: String, stateJson: String) {
        try {
            val root = JSONObject(stateJson)
            val chainArr = JSONArray(chainJson)

            // 1. Restore Master Chain (Allow duplicate instances for cloned modules)
            AppState.chainOrder.clear()
            val newChain = mutableListOf<Int>()
            for (i in 0 until chainArr.length()) {
                val modId = chainArr.getInt(i)
                if (modId in 0..32 && modId != 3 && modId != 14) {
                    newChain.add(modId)
                }
            }
            AppState.chainOrder.addAll(newChain)
            safeNative { DspNative.setDspChainOrder(newChain.toIntArray()) }

            // Global
            AppState.globalBypass = root.optBoolean("globalBypass", false)
            safeNative { DspNative.setGlobalBypass(AppState.globalBypass) }

            // Restore Audio File Path & Auto-Load into Audio Engine for immediate playback
            val savedAudioPath = root.optString("importedAudioPath", "")
            if (savedAudioPath.isNotBlank()) {
                val audioFile = java.io.File(savedAudioPath)
                if (audioFile.exists() && audioFile.length() > 0) {
                    AppState.importedAudioPath = savedAudioPath
                    safeNative {
                        val loaded = DspNative.loadAudioFile(savedAudioPath)
                        if (loaded) {
                            val detectedSr = DspNative.getAudioSampleRate()
                            if (detectedSr > 0) AppState.sourceSampleRate = detectedSr
                            val detectedCh = DspNative.getAudioChannels()
                            if (detectedCh > 0) AppState.sourceChannels = detectedCh
                            val tName = root.optString("lastImportedTrackName", audioFile.nameWithoutExtension)
                            AppState.lastImportedTrackName = tName
                            AppState.audioImportEvent = AppState.AudioImportEvent(
                                filePath = savedAudioPath,
                                fileName = audioFile.name,
                                sampleRate = if (detectedSr > 0) detectedSr else 48000,
                                channels = if (detectedCh > 0) detectedCh else 2
                            )
                        }
                    }
                }
            }
            val savedAudioUri = root.optString("audioSourceUri", "")
            if (savedAudioUri.isNotBlank()) {
                AppState.audioSourceUri = savedAudioUri
            }
            val trackName = root.optString("lastImportedTrackName", "")
            if (trackName.isNotBlank()) {
                AppState.lastImportedTrackName = trackName
            }

            // EQ
            root.optJSONObject("eq")?.let { eq ->
                AppState.eqBypass = eq.optBoolean("bypass", false)
                AppState.eqMode = eq.optInt("mode", 1)
                AppState.eqActiveChannel = eq.optInt("activeChannel", 0)
                safeNative {
                    DspNative.setEqBypass(AppState.eqBypass)
                    DspNative.setEqMode(AppState.eqMode)
                }
                eq.optJSONArray("leftGains")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 5)) {
                        val g = arr.getDouble(i).toFloat().coerceIn(0f, 1f)
                        AppState.eqGains[0][i] = g
                        safeNative { DspNative.setEqGain(i, (g - 0.5f) * 24f, 0) }
                    }
                }
                eq.optJSONArray("rightGains")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 5)) {
                        val g = arr.getDouble(i).toFloat().coerceIn(0f, 1f)
                        AppState.eqGains[1][i] = g
                        safeNative { DspNative.setEqGain(i, (g - 0.5f) * 24f, 1) }
                    }
                }
            }

            // Comp
            root.optJSONObject("comp")?.let { comp ->
                AppState.compBypass = comp.optBoolean("bypass", false)
                AppState.compRatio = comp.optDouble("ratio", 1.0).toFloat()
                AppState.compThresholdDb = comp.optDouble("thresholdDb", 0.0).toFloat()
                AppState.compAttackMs = comp.optDouble("attackMs", 5.0).toFloat()
                AppState.compReleaseMs = comp.optDouble("releaseMs", 80.0).toFloat()
                AppState.compMakeupDb = comp.optDouble("makeupDb", 0.0).toFloat()
                AppState.compThreshold = comp.optDouble("threshold", ((AppState.compThresholdDb + 60f) / 60f).toDouble()).toFloat()
                AppState.compAttack = comp.optDouble("attack", ((AppState.compAttackMs - 0.1f) / 99.9f).toDouble()).toFloat()
                AppState.compRelease = comp.optDouble("release", ((AppState.compReleaseMs - 10f) / 990f).toDouble()).toFloat()
                AppState.compMakeup = comp.optDouble("makeup", ((AppState.compMakeupDb + 12f) / 36f).toDouble()).toFloat()
                AppState.compKneeDb = comp.optDouble("kneeDb", 0.0).toFloat()
                AppState.compLookaheadMs = comp.optDouble("lookaheadMs", 0.0).toFloat()
                AppState.compLookaheadEnabled = comp.optBoolean("lookaheadEnabled", false)
                AppState.compTimeFreqMode = comp.optInt("timeFreqMode", 1)
                AppState.compGranularityMode = comp.optInt("granularityMode", 1)
                AppState.compGranularity = comp.optDouble("granularity", 0.0).toFloat()
                AppState.compMix = comp.optDouble("mix", 100.0).toFloat()
                AppState.compStereoLink = comp.optDouble("stereoLink", 100.0).toFloat()
                AppState.compAutoMakeup = comp.optBoolean("autoMakeup", false)
                AppState.compSidechainHpf = comp.optDouble("sidechainHpf", 30.0).toFloat()

                val defFreqs = floatArrayOf(80f, 450f, 2500f, 9000f)
                val defQs = floatArrayOf(0.707f, 1.0f, 1.0f, 0.707f)
                val nodesArr = comp.optJSONArray("nodes")
                for (i in 0..3) {
                    val nodeObj = nodesArr?.optJSONObject(i)
                    AppState.compNodeFreqs[i] = (nodeObj?.optDouble("freq", defFreqs[i].toDouble())?.toFloat() ?: defFreqs[i]).coerceIn(20f, 20000f)
                    AppState.compNodeGains[i] = (nodeObj?.optDouble("gainDb", 0.0)?.toFloat() ?: 0.0f).coerceIn(-18f, 18f)
                    AppState.compNodeQs[i] = (nodeObj?.optDouble("q", defQs[i].toDouble())?.toFloat() ?: defQs[i]).coerceIn(0.1f, 6.0f)
                    AppState.compNodeRatioMults[i] = (nodeObj?.optDouble("ratioMult", 1.0)?.toFloat() ?: 1.0f).coerceIn(0.2f, 3.0f)
                    AppState.compNodeGranularities[i] = (nodeObj?.optDouble("granularity", 0.0)?.toFloat() ?: 0.0f).coerceIn(0f, 1f)
                    AppState.compNodeTextures[i] = (nodeObj?.optInt("textureType", 0) ?: 0).coerceIn(0, 7)
                }

                com.example.RCompMemoryStore.syncFromAppState()
                safeNative {
                    DspNative.setCompBypass(AppState.compBypass)
                    DspNative.setCompThreshold(AppState.compThresholdDb)
                    DspNative.setCompRatio(AppState.compRatio)
                    DspNative.setCompAttack(AppState.compAttackMs)
                    DspNative.setCompRelease(AppState.compReleaseMs)
                    DspNative.setCompMakeup(AppState.compMakeupDb)
                    DspNative.setCompKnee(AppState.compKneeDb)
                    DspNative.setCompLookahead(AppState.compLookaheadMs, AppState.compLookaheadEnabled)
                    DspNative.setCompTimeFreqMode(AppState.compTimeFreqMode)
                    DspNative.setCompGranularityMode(AppState.compGranularityMode)
                    DspNative.setCompGranularity(AppState.compGranularity)
                    DspNative.setCompMix(AppState.compMix / 100f)
                    DspNative.setCompStereoLink(AppState.compStereoLink / 100f)
                    DspNative.setCompAutoMakeup(AppState.compAutoMakeup)
                    DspNative.setCompSidechainHpf(AppState.compSidechainHpf)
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

            // Clipper
            root.optJSONObject("clipper")?.let { cl ->
                AppState.clipperBypass = cl.optBoolean("bypass", false)
                AppState.clipperShape = cl.optInt("shape", 1)
                AppState.clipperInputGain = cl.optDouble("inputGain", 0.5).toFloat()
                AppState.clipperThreshold = cl.optDouble("threshold", 1.0).toFloat()
                AppState.clipperSoftness = cl.optDouble("softness", 0.3).toFloat()
                AppState.clipperOutputGain = cl.optDouble("outputGain", 0.5).toFloat()
                AppState.clipperMix = cl.optDouble("mix", 1.0).toFloat()
                AppState.clipperErosion = cl.optDouble("erosion", 0.15).toFloat().coerceIn(0f, 1f)
                AppState.clipperSlew = cl.optDouble("slew", 0.25).toFloat().coerceIn(0f, 1f)
                AppState.clipperAsymmetry = cl.optDouble("asymmetry", 0.0).toFloat().coerceIn(-1f, 1f)
                AppState.clipperEnableDPC = cl.optBoolean("enableDPC", true)
                AppState.clipperDpcCutoff = cl.optDouble("dpcCutoff", 8000.0).toFloat().coerceIn(200f, 20000f)
                AppState.clipperDpcDetailMix = cl.optDouble("dpcDetailMix", 0.40).toFloat().coerceIn(0f, 2f)
                safeNative {
                    DspNative.setClipperBypass(AppState.clipperBypass)
                    DspNative.setClipperShape(AppState.clipperShape)
                    DspNative.setClipperInputGain((AppState.clipperInputGain * 48f) - 24f)
                    DspNative.setClipperThreshold(AppState.clipperThreshold)
                    DspNative.setClipperSoftness(AppState.clipperSoftness)
                    DspNative.setClipperOutputGain((AppState.clipperOutputGain * 48f) - 24f)
                    DspNative.setClipperMix(AppState.clipperMix)
                    DspNative.setClipperErosion(AppState.clipperErosion)
                    DspNative.setClipperSlew(AppState.clipperSlew)
                    DspNative.setClipperAsymmetry(AppState.clipperAsymmetry)
                    DspNative.setClipperEnableDPC(AppState.clipperEnableDPC)
                    DspNative.setClipperDpcCutoff(AppState.clipperDpcCutoff)
                    DspNative.setClipperDpcDetailMix(AppState.clipperDpcDetailMix)
                }
            }

            // Inflator
            root.optJSONObject("inflator")?.let { inf ->
                AppState.inflatorBypass = inf.optBoolean("bypass", false)
                AppState.inflatorDrive = inf.optDouble("drive", 0.0).toFloat()
                AppState.inflatorCurve = inf.optDouble("curve", 0.0).toFloat()
                AppState.inflatorMix = inf.optDouble("mix", 100.0).toFloat()
                AppState.inflatorAutoGain = inf.optBoolean("autoGain", true)
                AppState.inflatorOversampling = inf.optInt("oversampling", 1)
                safeNative {
                    DspNative.setInflatorBypass(AppState.inflatorBypass)
                    DspNative.setInflatorDrive(AppState.inflatorDrive)
                    DspNative.setInflatorCurve(AppState.inflatorCurve)
                    DspNative.setInflatorMix(AppState.inflatorMix)
                    DspNative.setInflatorAutoGain(AppState.inflatorAutoGain)
                    DspNative.setInflatorOversampling(AppState.inflatorOversampling)
                }
            }

            // Transient Shaper
            root.optJSONObject("transientShaper")?.let { ts ->
                AppState.tsBypass = ts.optBoolean("bypass", false)
                AppState.tsFreqLowMid = ts.optDouble("freqLowMid", 250.0).toFloat()
                AppState.tsFreqMidHigh = ts.optDouble("freqMidHigh", 2500.0).toFloat()
                AppState.tsLookaheadMs = ts.optDouble("lookaheadMs", 2.5).toFloat()
                AppState.tsAttackMs = ts.optDouble("attackMs", 1.0).toFloat()
                AppState.tsReleaseMs = ts.optDouble("releaseMs", 50.0).toFloat()
                AppState.tsSensitivity = ts.optDouble("sensitivity", 1.0).toFloat()
                ts.optJSONArray("thresholds")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.tsThresholds[i] = arr.getDouble(i).toFloat()
                }
                ts.optJSONArray("drives")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.tsDrives[i] = arr.getDouble(i).toFloat()
                }
                ts.optJSONArray("mixes")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.tsMixes[i] = arr.getDouble(i).toFloat()
                }
                ts.optJSONArray("satTypes")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.tsSatTypes[i] = arr.getInt(i)
                }
                ts.optJSONArray("deltas")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.tsDeltas[i] = arr.getBoolean(i)
                }
                safeNative {
                    DspNative.setTsBypass(AppState.tsBypass)
                    DspNative.setTsFreqs(AppState.tsFreqLowMid, AppState.tsFreqMidHigh)
                    DspNative.setTsLookahead(AppState.tsLookaheadMs)
                    DspNative.setTsEnvelopeTimes(AppState.tsAttackMs, AppState.tsReleaseMs)
                    DspNative.setTsSensitivity(AppState.tsSensitivity)
                    for (b in 0..2) {
                        DspNative.setTsBandParams(b, AppState.tsThresholds[b], AppState.tsDrives[b], AppState.tsMixes[b])
                        DspNative.setTsSatType(b, AppState.tsSatTypes[b])
                        DspNative.setTsDelta(b, AppState.tsDeltas[b])
                    }
                }
            }

            // Stereo Imager
            root.optJSONObject("imager")?.let { im ->
                AppState.imBypass = im.optBoolean("bypass", false)
                AppState.imFreqLowMid = im.optDouble("freqLowMid", 0.3).toFloat()
                AppState.imFreqMidHigh = im.optDouble("freqMidHigh", 0.6).toFloat()
                AppState.imMonomaker = im.optDouble("monomaker", 0.0).toFloat()
                im.optJSONArray("widths")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) {
                        val w = arr.getDouble(i).toFloat()
                        AppState.imWidth[i] = w
                        safeNative { DspNative.setImagerBandWidth(i, w) }
                    }
                }
                safeNative {
                    DspNative.setImagerBypass(AppState.imBypass)
                    DspNative.setImagerCrossovers(AppState.imFreqLowMid, AppState.imFreqMidHigh)
                    DspNative.setImagerMonomaker(AppState.imMonomaker)
                }
            }

            // FFTX
            root.optJSONObject("fftx")?.let { fftx ->
                AppState.fftxBypass = fftx.optBoolean("bypass", false)
                AppState.fftxIntensity = fftx.optDouble("intensity", 0.0).toFloat()
                AppState.fftxTame = fftx.optDouble("tame", 0.35).toFloat()
                AppState.fftxRecover = fftx.optDouble("recover", 0.25).toFloat()
                AppState.fftxBoost = fftx.optDouble("boost", 0.0).toFloat()
                AppState.fftxThreshold = fftx.optDouble("threshold", -30.0).toFloat()
                AppState.fftxAttackMs = fftx.optDouble("attackMs", 20.0).toFloat()
                AppState.fftxReleaseMs = fftx.optDouble("releaseMs", 80.0).toFloat()
                AppState.fftxMix = fftx.optDouble("mix", 1.0).toFloat()
                AppState.fftxOversampling = fftx.optInt("oversampling", 1)
                AppState.fftxLowFreq = fftx.optDouble("lowFreq", 20.0).toFloat()
                AppState.fftxHighFreq = fftx.optDouble("highFreq", 20000.0).toFloat()
                AppState.fftxSharpness = fftx.optDouble("sharpness", 1.0).toFloat()
                AppState.fftxLookaheadMs = fftx.optDouble("lookaheadMs", 10.0).toFloat()
                safeNative {
                    DspNative.setFftXBypass(AppState.fftxBypass)
                    DspNative.setFftXIntensity(AppState.fftxIntensity)
                    DspNative.setFftXTame(AppState.fftxTame)
                    DspNative.setFftXRecover(AppState.fftxRecover)
                    DspNative.setFftXBoost(AppState.fftxBoost)
                    DspNative.setFftXThreshold(AppState.fftxThreshold)
                    DspNative.setFftXAttack(AppState.fftxAttackMs)
                    DspNative.setFftXRelease(AppState.fftxReleaseMs)
                    DspNative.setFftXMix(AppState.fftxMix)
                    DspNative.setFftXOversampling(AppState.fftxOversampling)
                    DspNative.setFftXFilterBand(AppState.fftxLowFreq, AppState.fftxHighFreq)
                    DspNative.setFftXSharpness(AppState.fftxSharpness)
                    DspNative.setFftXLookahead(AppState.fftxLookaheadMs)
                }
            }

            // MB Dynamics
            root.optJSONObject("mbDynamics")?.let { mb ->
                AppState.mbDynBypass = mb.optBoolean("bypass", false)
                AppState.mbDynFreqLowMid = mb.optDouble("freqLowMid", 250.0).toFloat()
                AppState.mbDynFreqMidHigh = mb.optDouble("freqMidHigh", 3000.0).toFloat()
                AppState.mbDynLookaheadMs = mb.optDouble("lookaheadMs", 2.5).toFloat()
                AppState.mbDynLookaheadEnabled = mb.optBoolean("lookaheadEnabled", true)
                AppState.mbDynStereoLink = mb.optDouble("stereoLink", 100.0).toFloat()
                AppState.mbDynPhaseMode = mb.optInt("phaseMode", 0)
                mb.optJSONArray("thresholds")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) {
                        val t = arr.getDouble(i).toFloat()
                        AppState.mbDynThresholds[i] = t
                        safeNative { DspNative.setMBDynamicsBandThreshold(i, t) }
                    }
                }
                mb.optJSONArray("ratios")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) {
                        val r = arr.getDouble(i).toFloat()
                        AppState.mbDynRatios[i] = r
                        safeNative { DspNative.setMBDynamicsBandRatio(i, r) }
                    }
                }
                mb.optJSONArray("attacks")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) {
                        val a = arr.getDouble(i).toFloat()
                        AppState.mbDynAttacks[i] = a
                        safeNative { DspNative.setMBDynamicsBandAttack(i, a) }
                    }
                }
                mb.optJSONArray("releases")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) {
                        val rel = arr.getDouble(i).toFloat()
                        AppState.mbDynReleases[i] = rel
                        safeNative { DspNative.setMBDynamicsBandRelease(i, rel) }
                    }
                }
                safeNative {
                    DspNative.setMBDynamicsBypass(AppState.mbDynBypass)
                    DspNative.setMBDynamicsCrossoverLowMid(AppState.mbDynFreqLowMid)
                    DspNative.setMBDynamicsCrossoverMidHigh(AppState.mbDynFreqMidHigh)
                    DspNative.setMBDynamicsLookahead(AppState.mbDynLookaheadMs, AppState.mbDynLookaheadEnabled)
                    DspNative.setMBDynamicsStereoLink(AppState.mbDynStereoLink / 100f)
                    DspNative.setMBDynamicsPhaseMode(AppState.mbDynPhaseMode)
                }
            }

            // TSE
            root.optJSONObject("tse")?.let { tse ->
                AppState.tseBypass = tse.optBoolean("bypass", false)
                AppState.tseLowMidFreq = tse.optDouble("lowMidFreq", 250.0).toFloat()
                AppState.tseMidHighFreq = tse.optDouble("midHighFreq", 3000.0).toFloat()
                AppState.tseCrossoverSlope = tse.optInt("crossoverSlope", 1)
                AppState.tseSensitivity = tse.optDouble("sensitivity", 1.0).toFloat()
                AppState.tseThreshold = tse.optDouble("threshold", 0.12).toFloat()
                AppState.tseTransientDecayMs = tse.optDouble("transientDecayMs", 35.0).toFloat()
                AppState.tsePhaseSafetyThreshold = tse.optDouble("phaseSafetyThreshold", 0.25).toFloat()
                AppState.tsePhaseSafetyEnabled = tse.optBoolean("phaseSafetyEnabled", true)
                AppState.tseBlend = tse.optDouble("blend", 1.0).toFloat()
                tse.optJSONArray("bandWidths")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) {
                        val bw = arr.getDouble(i).toFloat()
                        AppState.tseBandWidths[i] = bw
                        safeNative { DspNative.setTSEBandWidth(i, bw) }
                    }
                }
                safeNative {
                    DspNative.setTSEBypass(AppState.tseBypass)
                    DspNative.setTSELowMidFreq(AppState.tseLowMidFreq)
                    DspNative.setTSEMidHighFreq(AppState.tseMidHighFreq)
                    DspNative.setTSECrossoverSlope(AppState.tseCrossoverSlope)
                    DspNative.setTSESensitivity(AppState.tseSensitivity)
                    DspNative.setTSEThreshold(AppState.tseThreshold)
                    DspNative.setTSETransientDecay(AppState.tseTransientDecayMs)
                    DspNative.setTSEPhaseSafetyThreshold(AppState.tsePhaseSafetyThreshold)
                    DspNative.setTSEPhaseSafetyEnabled(AppState.tsePhaseSafetyEnabled)
                    DspNative.setTSEBlend(AppState.tseBlend)
                }
            }

            // Montarbo DSP Pro / Multiband Processor
            root.optJSONObject("montarbo")?.let { mb ->
                AppState.mbProBypass = mb.optBoolean("bypass", false)
                AppState.mbProCrossoverMode = mb.optInt("crossoverMode", 0)
                AppState.mbProLowMidFreq = mb.optDouble("lowMidFreq", 250.0).toFloat()
                AppState.mbProMidHighFreq = mb.optDouble("midHighFreq", 3500.0).toFloat()
                AppState.mbProLookaheadMs = mb.optDouble("lookaheadMs", 0.0).toFloat()
                AppState.mbProMasterMix = mb.optDouble("masterMix", 1.0).toFloat()
                AppState.mbProLimiterEnabled = mb.optBoolean("limiterEnabled", true)
                AppState.mbProLimiterCeiling = mb.optDouble("limiterCeiling", -0.1).toFloat()
                AppState.mbProLimiterRelease = mb.optDouble("limiterRelease", 50.0).toFloat()

                mb.optJSONArray("satTypes")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProSatType[i] = arr.getInt(i)
                }
                mb.optJSONArray("drives")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProDrive[i] = arr.getDouble(i).toFloat()
                }
                mb.optJSONArray("thresholds")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProThreshold[i] = arr.getDouble(i).toFloat()
                }
                mb.optJSONArray("ratios")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProRatio[i] = arr.getDouble(i).toFloat()
                }
                mb.optJSONArray("attacks")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProAttack[i] = arr.getDouble(i).toFloat()
                }
                mb.optJSONArray("releases")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProRelease[i] = arr.getDouble(i).toFloat()
                }
                mb.optJSONArray("mix")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProMix[i] = arr.getDouble(i).toFloat()
                }
                mb.optJSONArray("bandBypass")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProBandBypass[i] = arr.getBoolean(i)
                }
                mb.optJSONArray("bandMute")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProBandMute[i] = arr.getBoolean(i)
                }
                mb.optJSONArray("bandSolo")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProBandSolo[i] = arr.getBoolean(i)
                }
                mb.optJSONArray("tapeColors")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProTapeColor[i] = arr.getDouble(i).toFloat()
                }
                mb.optJSONArray("reelSpeeds")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 3)) AppState.mbProReelSpeed[i] = arr.getInt(i)
                }

                safeNative {
                    DspNative.setMultibandBypass(AppState.mbProBypass)
                    DspNative.setMultibandCrossover(AppState.mbProLowMidFreq, AppState.mbProMidHighFreq)
                    DspNative.setMultibandCrossoverMode(AppState.mbProCrossoverMode)
                    DspNative.setMultibandLookahead(AppState.mbProLookaheadMs)
                    DspNative.setMultibandLimiterParams(AppState.mbProLimiterCeiling, AppState.mbProLimiterRelease, AppState.mbProLimiterEnabled)
                    DspNative.setMultibandMasterMix(AppState.mbProMasterMix)

                    for (b in 0..2) {
                        DspNative.setMultibandBandFull(
                            b,
                            AppState.mbProSatType[b],
                            AppState.mbProDrive[b],
                            AppState.mbProThreshold[b],
                            AppState.mbProRatio[b],
                            AppState.mbProAttack[b],
                            AppState.mbProRelease[b],
                            AppState.mbProMix[b],
                            AppState.mbProBandBypass[b],
                            AppState.mbProBandMute[b],
                            AppState.mbProBandSolo[b]
                        )
                        DspNative.setMultibandBandTape(
                            b,
                            AppState.mbProTapeColor[b],
                            AppState.mbProReelSpeed[b]
                        )
                    }
                }
            }

            // 12: IR Convolver
            root.optJSONObject("irConvolver")?.let { ir ->
                AppState.irConvolverBypass = ir.optBoolean("bypass", false)
                AppState.irConvolverMode = ir.optInt("mode", 1).coerceIn(0, 2)
                AppState.irDryWetMix = ir.optDouble("dryWet", 1.0).toFloat().coerceIn(0f, 1f)
                AppState.irConvolverGainDb = ir.optDouble("gainDb", 0.0).toFloat().coerceIn(-12f, 12f)
                AppState.irConvolverDelayLMs = ir.optDouble("delayLMs", 0.0).toFloat().coerceIn(0f, 200f)
                AppState.irConvolverDelayRMs = ir.optDouble("delayRMs", 0.0).toFloat().coerceIn(0f, 200f)
                AppState.irProcessingMode = ir.optInt("processingMode", 0).coerceIn(0, 2)
                AppState.irStartCutDb = ir.optDouble("startCutDb", -80.0).toFloat().coerceIn(-120f, -6f)
                AppState.irEndCutDb = ir.optDouble("endCutDb", -80.0).toFloat().coerceIn(-120f, -6f)
                AppState.irNormalize = ir.optBoolean("normalize", false)
                AppState.irTubeEnabled = ir.optBoolean("tubeEnabled", false)
                AppState.irTubeDriveDb = ir.optDouble("tubeDriveDb", 0.0).toFloat().coerceIn(-3f, 12f)
                AppState.irTubeFatness = ir.optDouble("tubeFatness", 0.40).toFloat().coerceIn(0f, 1f)

                safeNative {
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
                }
            }

            // 15: Neural Transient Texture
            root.optJSONObject("neuralTransient")?.let { nt ->
                AppState.neuralTransientBypass = nt.optBoolean("bypass", false)
                AppState.neuralTransientInGain = nt.optDouble("inGain", 0.0).toFloat()
                AppState.neuralTransientOutGain = nt.optDouble("outGain", 0.0).toFloat()
                AppState.neuralTransientLookaheadMs = nt.optDouble("lookaheadMs", 10.0).toFloat()
                AppState.neuralTransientFftSize = nt.optInt("fftSize", 1024)
                AppState.neuralTransientSensitivity = nt.optDouble("sensitivity", 0.5).toFloat()
                AppState.neuralTransientTargetEnabled = nt.optBoolean("targetEnabled", false)
                AppState.neuralTransientTargetLowHz = nt.optDouble("targetLowHz", 80.0).toFloat()
                AppState.neuralTransientTargetHighHz = nt.optDouble("targetHighHz", 16000.0).toFloat()
                AppState.neuralTransientSoftEnabled = nt.optBoolean("softEnabled", true)
                AppState.neuralTransientSoftAmount = nt.optDouble("softAmount", 0.4).toFloat()
                AppState.neuralTransientPunchEnabled = nt.optBoolean("punchEnabled", true)
                AppState.neuralTransientPunchAmount = nt.optDouble("punchAmount", 0.5).toFloat()
                AppState.neuralTransientTextureEnabled = nt.optBoolean("textureEnabled", true)
                AppState.neuralTransientTextureAmount = nt.optDouble("textureAmount", 0.35).toFloat()
                AppState.neuralTransientTextureDensity = nt.optDouble("textureDensity", 0.5).toFloat()
                AppState.neuralTransientTextureCharacter = nt.optDouble("textureCharacter", 0.5).toFloat()
                AppState.neuralTransientSaturateEnabled = nt.optBoolean("saturateEnabled", true)
                AppState.neuralTransientSaturateModel = nt.optInt("saturateModel", 6)
                AppState.neuralTransientSaturateDrive = nt.optDouble("saturateDrive", 0.3).toFloat()
                AppState.neuralTransientSaturateMix = nt.optDouble("saturateMix", 0.5).toFloat()
                AppState.neuralTransientLimiterSafeguard = nt.optBoolean("limiterSafeguard", true)

                safeNative {
                    DspNative.setNeuralTransientBypass(AppState.neuralTransientBypass)
                    DspNative.setNeuralTransientGains(AppState.neuralTransientInGain, AppState.neuralTransientOutGain)
                    DspNative.setNeuralTransientLookahead(AppState.neuralTransientLookaheadMs, AppState.neuralTransientFftSize)
                    DspNative.setNeuralTransientSensitivity(AppState.neuralTransientSensitivity)
                    DspNative.setNeuralTransientSpectralTarget(
                        AppState.neuralTransientTargetLowHz,
                        AppState.neuralTransientTargetHighHz,
                        AppState.neuralTransientTargetEnabled
                    )
                    DspNative.setNeuralTransientSoftMode(AppState.neuralTransientSoftEnabled, AppState.neuralTransientSoftAmount)
                    DspNative.setNeuralTransientPunchMode(AppState.neuralTransientPunchEnabled, AppState.neuralTransientPunchAmount)
                    DspNative.setNeuralTransientTextureMode(
                        AppState.neuralTransientTextureEnabled,
                        AppState.neuralTransientTextureAmount,
                        AppState.neuralTransientTextureDensity,
                        AppState.neuralTransientTextureCharacter
                    )
                    DspNative.setNeuralTransientSaturateMode(
                        AppState.neuralTransientSaturateEnabled,
                        AppState.neuralTransientSaturateModel,
                        AppState.neuralTransientSaturateDrive,
                        AppState.neuralTransientSaturateMix
                    )
                    DspNative.setNeuralTransientLimiter(AppState.neuralTransientLimiterSafeguard)
                }
            }

            if (root.has("spiffTexture")) {
                val sp = root.getJSONObject("spiffTexture")
                AppState.spiffTextureBypass = sp.optBoolean("bypass", true)
                AppState.spiffTextureModoProcessamento = sp.optInt("modoProcessamento", 0)
                AppState.spiffTextureModoOperacao = sp.optInt("modoOperacao", 0)
                AppState.spiffTextureModoAudicao = sp.optInt("modoAudicao", 0)
                AppState.spiffTextureLookaheadAmostras = sp.optInt("lookaheadAmostras", 480)
                AppState.spiffTextureProfundidade = sp.optDouble("profundidade", 0.5).toFloat()
                AppState.spiffTextureSensibilidadeBase = sp.optDouble("sensibilidade", 0.5).toFloat()
                AppState.spiffTextureAtaqueDecaimento = sp.optDouble("ataqueDecaimento", 0.5).toFloat()
                AppState.spiffTextureModoSmartAtivo = sp.optBoolean("modoSmart", true)
                AppState.spiffTextureLowCutHz = sp.optDouble("lowCutHz", 20.0).toFloat()
                AppState.spiffTextureHighCutHz = sp.optDouble("highCutHz", 20000.0).toFloat()

                safeNative {
                    DspNative.setSpiffTextureBypass(AppState.spiffTextureBypass)
                    DspNative.setSpiffTextureModoProcessamento(AppState.spiffTextureModoProcessamento)
                    DspNative.setSpiffTextureModoOperacao(AppState.spiffTextureModoOperacao)
                    DspNative.setSpiffTextureModoAudicao(AppState.spiffTextureModoAudicao)
                    DspNative.setSpiffTextureLookahead(AppState.spiffTextureLookaheadAmostras)
                    DspNative.setSpiffTextureProfundidade(AppState.spiffTextureProfundidade)
                    DspNative.setSpiffTextureSensibilidade(AppState.spiffTextureSensibilidadeBase)
                    DspNative.setSpiffTextureAtaqueDecaimento(AppState.spiffTextureAtaqueDecaimento)
                    DspNative.setSpiffTextureModoSmart(AppState.spiffTextureModoSmartAtivo)
                    DspNative.setSpiffTextureFrequencyCut(AppState.spiffTextureLowCutHz, AppState.spiffTextureHighCutHz)
                }
            }

            if (root.has("vulfCompressor")) {
                val vf = root.getJSONObject("vulfCompressor")
                AppState.vulfCompBypass = vf.optBoolean("bypass", false)
                AppState.vulfCompAmount = vf.optDouble("compAmount", 0.60).toFloat()
                AppState.vulfCompSpeed = vf.optDouble("speed", 0.55).toFloat()
                AppState.vulfCompMix = vf.optDouble("mix", 1.0).toFloat()
                AppState.vulfCompCrunch = vf.optDouble("crunch", 0.35).toFloat()
                AppState.vulfCompWow = vf.optDouble("wow", 0.20).toFloat()
                AppState.vulfCompFlutter = vf.optDouble("flutter", 0.15).toFloat()
                AppState.vulfCompNoise = vf.optDouble("noise", 0.10).toFloat()
                AppState.vulfCompNoiseMode = vf.optInt("noiseMode", 1)
                AppState.vulfCompNoiseDuck = vf.optDouble("noiseDuck", 0.75).toFloat()
                AppState.vulfCompLoss = vf.optDouble("loss", 0.10).toFloat()
                AppState.vulfCompHighCutHz = vf.optDouble("highCutHz", 18000.0).toFloat()
                AppState.vulfCompLowCutHz = vf.optDouble("lowCutHz", 30.0).toFloat()
                AppState.vulfCompSidechainHpfHz = vf.optDouble("sidechainHpfHz", 90.0).toFloat()
                AppState.vulfCompStereoLink = vf.optDouble("stereoLink", 0.85).toFloat()
                AppState.vulfCompOutGainDb = vf.optDouble("outGainDb", 0.0).toFloat()
                AppState.vulfCompOversampling = vf.optInt("oversampling", 2)
                AppState.vulfCompAnalogWarmth = vf.optDouble("analogWarmth", 0.40).toFloat()

                safeNative {
                    DspNative.setVulfCompressorBypass(AppState.vulfCompBypass)
                    DspNative.setVulfCompressorAllParams(
                        AppState.vulfCompAmount,
                        AppState.vulfCompSpeed,
                        AppState.vulfCompMix,
                        AppState.vulfCompCrunch,
                        AppState.vulfCompWow,
                        AppState.vulfCompFlutter,
                        AppState.vulfCompNoise,
                        AppState.vulfCompNoiseMode,
                        AppState.vulfCompNoiseDuck,
                        AppState.vulfCompLoss,
                        AppState.vulfCompHighCutHz,
                        AppState.vulfCompLowCutHz,
                        AppState.vulfCompSidechainHpfHz,
                        AppState.vulfCompStereoLink,
                        AppState.vulfCompOutGainDb,
                        AppState.vulfCompOversampling,
                        AppState.vulfCompAnalogWarmth
                    )
                }
            }

            if (root.has("align")) {
                val al = root.getJSONObject("align")
                AppState.alignBypass = al.optBoolean("bypass", false)
                AppState.alignSmartMode = al.optBoolean("smartMode", false)
                AppState.alignAutoAmount = al.optDouble("autoAmount", 0.75).toFloat()
                AppState.alignMonoLock = al.optBoolean("monoLock", true)
                AppState.alignOutGainDb = al.optDouble("outGainDb", 0.0).toFloat()
                AppState.alignBlend = al.optDouble("blend", 1.0).toFloat()

                val phaseArr = al.optJSONArray("phaseShift")
                val delayArr = al.optJSONArray("delayMs")
                val preserveArr = al.optJSONArray("stereoPreserve")
                val bypassArr = al.optJSONArray("bandBypass")

                for (b in 0 until 6) {
                    if (phaseArr != null && b < phaseArr.length()) {
                        AppState.alignBandPhaseShift[b] = phaseArr.getDouble(b).toFloat()
                    }
                    if (delayArr != null && b < delayArr.length()) {
                        AppState.alignBandDelayMs[b] = delayArr.getDouble(b).toFloat()
                    }
                    if (preserveArr != null && b < preserveArr.length()) {
                        AppState.alignBandStereoPreserve[b] = preserveArr.getDouble(b).toFloat()
                    }
                    if (bypassArr != null && b < bypassArr.length()) {
                        AppState.alignBandBypass[b] = bypassArr.getBoolean(b)
                    }
                    safeNative {
                        DspNative.setAlignBandParams(
                            b,
                            AppState.alignBandPhaseShift[b],
                            AppState.alignBandDelayMs[b],
                            AppState.alignBandStereoPreserve[b],
                            AppState.alignBandBypass[b]
                        )
                    }
                }
                safeNative {
                    DspNative.setAlignBypass(AppState.alignBypass)
                    DspNative.setAlignSmartMode(AppState.alignSmartMode)
                    DspNative.setAlignGlobalParams(AppState.alignAutoAmount, AppState.alignMonoLock, AppState.alignOutGainDb, AppState.alignBlend)
                }
            }

            if (root.has("tryCompress")) {
                val tc = root.getJSONObject("tryCompress")
                AppState.tryCompressBypass = tc.optBoolean("bypass", false)
                AppState.tryCompressGr = tc.optDouble("gr", 0.50).toFloat()
                AppState.tryCompressRecovery = tc.optDouble("recovery", 250.0).toFloat()
                AppState.tryCompressRecAuto = tc.optBoolean("recAuto", false)
                AppState.tryCompressMix = tc.optDouble("mix", 1.0).toFloat()
                AppState.tryCompressOutDb = tc.optDouble("outDb", 0.0).toFloat()
                AppState.tryCompressDetector = tc.optInt("detector", 0)
                AppState.tryCompressVoicing = tc.optInt("voicing", 0)

                safeNative {
                    DspNative.setTryCompressBypass(AppState.tryCompressBypass)
                    DspNative.setTryCompressAllParams(
                        AppState.tryCompressGr,
                        AppState.tryCompressRecovery,
                        AppState.tryCompressRecAuto,
                        AppState.tryCompressMix,
                        AppState.tryCompressOutDb,
                        AppState.tryCompressDetector,
                        AppState.tryCompressVoicing
                    )
                }
            }

            if (root.has("smartComp")) {
                val sc = root.getJSONObject("smartComp")
                AppState.smartCompBypass = sc.optBoolean("bypass", false)
                AppState.smartCompAmount = sc.optDouble("amount", 0.50).toFloat()
                AppState.smartCompDrive = sc.optDouble("drive", 0.30).toFloat()
                AppState.smartCompMix = sc.optDouble("mix", 1.0).toFloat()
                AppState.smartCompHpf = sc.optDouble("hpf", 40.0).toFloat()
                AppState.smartCompLpf = sc.optDouble("lpf", 20000.0).toFloat()
                AppState.smartCompFocusFreq = sc.optDouble("focusFreq", 1000.0).toFloat()
                AppState.smartCompFocusGain = sc.optDouble("focusGain", 0.0).toFloat()
                AppState.smartCompMode = sc.optInt("mode", 0)

                safeNative {
                    DspNative.setSmartCompBypass(AppState.smartCompBypass)
                    DspNative.setSmartCompParams(
                        AppState.smartCompAmount,
                        AppState.smartCompDrive,
                        AppState.smartCompMix,
                        AppState.smartCompHpf,
                        AppState.smartCompLpf,
                        AppState.smartCompFocusFreq,
                        AppState.smartCompFocusGain,
                        AppState.smartCompMode
                    )
                }
            }

            if (root.has("blomDynamics")) {
                val bd = root.getJSONObject("blomDynamics")
                AppState.blomDynamicsBypass = bd.optBoolean("bypass", false)
                AppState.blomDynamicsAmount = bd.optDouble("amount", 0.50).toFloat()
                AppState.blomDynamicsPunch = bd.optDouble("punch", 0.50).toFloat()
                AppState.blomDynamicsBody = bd.optDouble("body", 0.50).toFloat()
                AppState.blomDynamicsAir = bd.optDouble("air", 0.40).toFloat()
                AppState.blomDynamicsMix = bd.optDouble("mix", 1.0).toFloat()

                safeNative {
                    DspNative.setBlomDynamicsBypass(AppState.blomDynamicsBypass)
                    DspNative.setBlomDynamicsParams(
                        AppState.blomDynamicsAmount,
                        AppState.blomDynamicsPunch,
                        AppState.blomDynamicsBody,
                        AppState.blomDynamicsAir,
                        AppState.blomDynamicsMix
                    )
                }
            }

            if (root.has("adpAdaptiveEq")) {
                val adp = root.getJSONObject("adpAdaptiveEq")
                AppState.adpEqBypass = adp.optBoolean("bypass", false)
                AppState.adpEqPresetId = adp.optInt("presetId", 0).coerceIn(0, 10)
                AppState.adpEqRecover = adp.optDouble("recover", 0.55).toFloat()
                AppState.adpEqTame = adp.optDouble("tame", 0.55).toFloat()
                AppState.adpEqBias = adp.optDouble("bias", 0.0).toFloat()
                AppState.adpEqBrighten = adp.optDouble("brighten", 0.0).toFloat()
                AppState.adpEqHpfFreq = adp.optDouble("hpfFreq", 20.0).toFloat()
                AppState.adpEqLpfFreq = adp.optDouble("lpfFreq", 20000.0).toFloat()
                AppState.adpEqMsEnabled = adp.optBoolean("msEnabled", true)
                AppState.adpEqSideWidth = adp.optDouble("sideWidth", 1.0).toFloat()
                AppState.adpEqSideTameFactor = adp.optDouble("sideTameFactor", 0.6).toFloat()
                AppState.adpEqCalibrationId = adp.optInt("calibrationId", 0).coerceIn(0, 5)
                AppState.adpEqCalibrationMix = adp.optDouble("calibrationMix", 1.0).toFloat()
                AppState.adpEqLimiterEnabled = adp.optBoolean("limiterEnabled", true)
                AppState.adpEqCeilingDb = adp.optDouble("ceilingDb", -0.3).toFloat()
                AppState.adpEqLimiterReleaseMs = adp.optDouble("limiterReleaseMs", 60.0).toFloat()
                AppState.adpEqStereoMode = adp.optInt("stereoMode", 0).coerceIn(0, 3)
                AppState.adpEqStereoSpreadProfile = adp.optInt("stereoSpreadProfile", 0).coerceIn(0, 2)
                AppState.adpEqMonoCompatEnabled = adp.optBoolean("monoCompatEnabled", false)
                AppState.adpEqRefTrackName = adp.optString("refTrackName", "")
                AppState.adpEqHasRefCurve = adp.optBoolean("hasRefCurve", false)
                adp.optJSONArray("refCurve")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 32)) {
                        AppState.adpEqRefCurve[i] = arr.getDouble(i).toFloat().coerceIn(-18f, 18f)
                    }
                }

                safeNative {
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
                }
            }

            if (root.has("puncherOne")) {
                val p1 = root.getJSONObject("puncherOne")
                AppState.puncherBypass = p1.optBoolean("bypass", false)
                AppState.puncherPunch = p1.optDouble("punch", 0.5).toFloat().coerceIn(0f, 2f)
                AppState.puncherBias = p1.optDouble("bias", 0.0).toFloat().coerceIn(-1f, 1f)
                AppState.puncherCurve = p1.optInt("curveIndex", 2).coerceIn(0, 3)
                AppState.puncherClipper = p1.optBoolean("clipperEnabled", true)
                AppState.puncherFilterMode = p1.optInt("filterMode", 0).coerceIn(0, 2)
                AppState.puncherFilterIsolate = p1.optBoolean("filterIsolate", true)

                safeNative {
                    DspNative.setPuncherOneBypass(AppState.puncherBypass)
                    DspNative.setPuncherOneParams(
                        AppState.puncherPunch,
                        AppState.puncherBias,
                        AppState.puncherCurve,
                        AppState.puncherClipper
                    )
                    DspNative.setPuncherOneFilter(AppState.puncherFilterMode, AppState.puncherFilterIsolate)
                }
            }

            if (root.has("intensify")) {
                val inten = root.getJSONObject("intensify")
                AppState.intensifyBypass = inten.optBoolean("bypass", false)
                AppState.intensifyIntensity = inten.optDouble("intensity", 0.35).toFloat().coerceIn(0f, 1f)
                AppState.intensifyBias = inten.optDouble("bias", 0.00).toFloat().coerceIn(-1f, 1f)
                AppState.intensifyDetailMix = inten.optDouble("detailMix", 0.65).toFloat().coerceIn(0f, 1f)
                AppState.intensifyDrive = inten.optDouble("drive", 0.25).toFloat().coerceIn(0f, 1f)
                AppState.intensifySatMode = inten.optInt("satMode", 0).coerceIn(0, 2)
                AppState.intensifyDynPreserve = inten.optDouble("dynPreserve", 0.70).toFloat().coerceIn(0f, 1f)
                AppState.intensifyCeilingDb = inten.optDouble("ceilingDb", -0.30).toFloat().coerceIn(-6f, -0.1f)

                safeNative {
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
                }
            }

            if (root.has("perfectEnds")) {
                val pe = root.getJSONObject("perfectEnds")
                AppState.perfectEndsBypass = pe.optBoolean("bypass", false)
                AppState.perfectEndsMode = pe.optInt("mode", 0).coerceIn(0, 2)
                val lowHz = pe.optDouble("hatLowHz", 6000.0).toFloat().coerceIn(4500f, 10000f)
                val highHz = pe.optDouble("hatHighHz", 14000.0).toFloat().coerceIn(10000f, 18000f).coerceAtLeast(lowHz + 500f)
                AppState.perfectEndsHatLowHz = lowHz
                AppState.perfectEndsHatHighHz = highHz
                AppState.perfectEndsSoftness = pe.optDouble("softness", 0.45).toFloat().coerceIn(0f, 1f)
                AppState.perfectEndsStereoWidth = pe.optDouble("stereoWidth", 1.25).toFloat().coerceIn(0f, 2f)
                AppState.perfectEndsMix = pe.optDouble("mix", 1.0).toFloat().coerceIn(0f, 1f)

                safeNative {
                    DspNative.setPerfectEndsBypass(AppState.perfectEndsBypass)
                    DspNative.setPerfectEndsParams(
                        AppState.perfectEndsMode,
                        AppState.perfectEndsHatLowHz,
                        AppState.perfectEndsHatHighHz,
                        AppState.perfectEndsSoftness,
                        AppState.perfectEndsStereoWidth,
                        AppState.perfectEndsMix
                    )
                }
            }

            if (root.has("bloomMaxPro")) {
                val bmp = root.getJSONObject("bloomMaxPro")
                AppState.bloomMaxProBypass = bmp.optBoolean("bypass", false)
                AppState.bloomAmount = bmp.optDouble("amount", 0.55).toFloat().coerceIn(0f, 1f)
                AppState.bloomSquash = bmp.optDouble("squash", 0.40).toFloat().coerceIn(0f, 1f)
                AppState.bloomTilt = bmp.optDouble("tilt", 0.00).toFloat().coerceIn(-1f, 1f)
                AppState.bloomTransientFocus = bmp.optDouble("transientFocus", 0.35).toFloat().coerceIn(0f, 1f)
                AppState.bloomTargetBlend = bmp.optDouble("targetBlend", 0.55).toFloat().coerceIn(0f, 1f)
                AppState.bloomBiasLow = bmp.optDouble("biasLow", 0.00).toFloat().coerceIn(-1f, 1f)
                AppState.bloomBiasLoMid = bmp.optDouble("biasLoMid", 0.00).toFloat().coerceIn(-1f, 1f)
                AppState.bloomBiasHiMid = bmp.optDouble("biasHiMid", 0.00).toFloat().coerceIn(-1f, 1f)
                AppState.bloomBiasHigh = bmp.optDouble("biasHigh", 0.00).toFloat().coerceIn(-1f, 1f)
                AppState.bloomHqRenderMode = bmp.optBoolean("hqRenderMode", false)

                safeNative {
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
                }
            }

        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    /**
     * Resets the session to a clean, empty startup state with all plugin parameters and bypasses wiped.
     */
    fun resetToCleanState() {
        AppState.chainOrder.clear()
        AppState.globalBypass = false

        // 0: EQ
        AppState.eqBypass = false
        AppState.eqMode = 1
        AppState.eqActiveChannel = 0
        AppState.masterGainDb = 0.0f
        AppState.eqFrequency = 1000.0f
        for (ch in 0..1) {
            for (b in 0..4) {
                AppState.eqGains[ch][b] = 0.5f // 0 dB neutral
            }
        }

        // 1: Compressor (0% effect by default until user raises controls)
        AppState.compBypass = false
        AppState.compThreshold = 1.0f
        AppState.compRatio = 1.0f
        AppState.compAttack = 0.049f
        AppState.compRelease = 0.0707f
        AppState.compMakeup = 0.333f
        AppState.compThresholdDb = 0.0f
        AppState.compAttackMs = 5.0f
        AppState.compReleaseMs = 80.0f
        AppState.compMakeupDb = 0.0f
        AppState.compKneeDb = 0.0f
        AppState.compLookaheadMs = 0.0f
        AppState.compLookaheadEnabled = false
        AppState.compTimeFreqMode = 1
        AppState.compGranularityMode = 1
        AppState.compGranularity = 0.0f
        AppState.compMix = 100f
        AppState.compStereoLink = 100f
        AppState.compAutoMakeup = false
        AppState.compSidechainHpf = 30f
        val defNodeFreqs = floatArrayOf(80f, 450f, 2500f, 9000f)
        val defNodeQs = floatArrayOf(0.707f, 1.0f, 1.0f, 0.707f)
        for (i in 0..3) {
            AppState.compNodeFreqs[i] = defNodeFreqs[i]
            AppState.compNodeGains[i] = 0.0f
            AppState.compNodeQs[i] = defNodeQs[i]
            AppState.compNodeRatioMults[i] = 1.0f
            AppState.compNodeGranularities[i] = 0.0f
            AppState.compNodeTextures[i] = 0
        }
        com.example.RCompMemoryStore.syncFromAppState()

        // 2: Clipper
        AppState.clipperBypass = false
        AppState.clipperShape = 1
        AppState.clipperInputGain = 0.5f
        AppState.clipperThreshold = 1.0f
        AppState.clipperSoftness = 0.3f
        AppState.clipperOutputGain = 0.5f
        AppState.clipperMix = 1.0f
        AppState.clipperErosion = 0.15f
        AppState.clipperSlew = 0.25f
        AppState.clipperAsymmetry = 0.0f
        AppState.clipperEnableDPC = true
        AppState.clipperDpcCutoff = 8000f
        AppState.clipperDpcDetailMix = 0.40f

        // 4: Inflator
        AppState.inflatorBypass = false
        AppState.inflatorDrive = 0f
        AppState.inflatorCurve = 0f
        AppState.inflatorMix = 100f
        AppState.inflatorAutoGain = true
        AppState.inflatorOversampling = 1

        // 5: Transient Shaper
        AppState.tsBypass = false
        AppState.tsFreqLowMid = 250f
        AppState.tsFreqMidHigh = 2500f
        AppState.tsLookaheadMs = 2.5f
        AppState.tsAttackMs = 1.0f
        AppState.tsReleaseMs = 50.0f
        AppState.tsSensitivity = 1.0f
        for (i in 0..2) {
            AppState.tsThresholds[i] = 0.1f
            AppState.tsDrives[i] = 0.0f
            AppState.tsMixes[i] = 100f
            AppState.tsSatTypes[i] = 0
            AppState.tsDeltas[i] = false
        }

        // 6: Stereo Imager
        AppState.imBypass = false
        AppState.imFreqLowMid = 0.3f
        AppState.imFreqMidHigh = 0.6f
        AppState.imMonomaker = 0.0f
        for (i in 0..2) AppState.imWidth[i] = 0.5f

        // 7: FFTX / Gullfoss
        AppState.fftxBypass = false
        AppState.fftxIntensity = 0.0f
        AppState.fftxTame = 0.35f
        AppState.fftxRecover = 0.25f
        AppState.fftxBoost = 0.0f
        AppState.fftxThreshold = -30.0f
        AppState.fftxAttackMs = 20.0f
        AppState.fftxReleaseMs = 80.0f
        AppState.fftxMix = 1.0f
        AppState.fftxOversampling = 1
        AppState.fftxLowFreq = 20f
        AppState.fftxHighFreq = 20000f
        AppState.fftxSharpness = 1.0f
        AppState.fftxLookaheadMs = 10.0f

        // 8: MB Dynamics
        AppState.mbDynBypass = false
        AppState.mbDynFreqLowMid = 250f
        AppState.mbDynFreqMidHigh = 3000f
        AppState.mbDynLookaheadMs = 2.5f
        AppState.mbDynLookaheadEnabled = true
        AppState.mbDynStereoLink = 100f
        AppState.mbDynPhaseMode = 0
        for (i in 0..2) {
            AppState.mbDynModes[i] = 0
            AppState.mbDynThresholds[i] = 0f
            AppState.mbDynRatios[i] = 2.0f
            AppState.mbDynRanges[i] = -12f
            AppState.mbDynAttacks[i] = if (i == 0) 20f else if (i == 1) 15f else 10f
            AppState.mbDynReleases[i] = if (i == 0) 100f else if (i == 1) 80f else 60f
            AppState.mbDynGains[i] = 0f
            AppState.mbDynKnees[i] = 4f
            AppState.mbDynBypasses[i] = false
            AppState.mbDynSolos[i] = false
            AppState.mbDynMutes[i] = false
            AppState.mbDynAutoMakeups[i] = true
        }

        // 9: TSE (Transient Stereo Enhancer)
        AppState.tseBypass = false
        AppState.tseLowMidFreq = 250f
        AppState.tseMidHighFreq = 3000f
        AppState.tseCrossoverSlope = 1
        AppState.tseSensitivity = 1.0f
        AppState.tseThreshold = 0.12f
        AppState.tseTransientDecayMs = 35f
        AppState.tseBandWidths[0] = 1.0f
        AppState.tseBandWidths[1] = 1.6f
        AppState.tseBandWidths[2] = 2.0f
        AppState.tsePhaseSafetyThreshold = 0.25f
        AppState.tsePhaseSafetyEnabled = true
        AppState.tseBlend = 1.0f

        // 10: Montarbo DSP Pro
        AppState.mbProBypass = false
        AppState.mbProCrossoverMode = 0
        AppState.mbProLowMidFreq = 250f
        AppState.mbProMidHighFreq = 3500f
        AppState.mbProLookaheadMs = 0.0f
        AppState.mbProMasterMix = 1.0f
        AppState.mbProLimiterEnabled = true
        AppState.mbProLimiterCeiling = -0.1f
        AppState.mbProLimiterRelease = 50f
        for (i in 0..2) {
            AppState.mbProSatType[i] = if (i == 0) 2 else if (i == 1) 1 else 0
            AppState.mbProDrive[i] = if (i == 0) 0.2f else if (i == 1) 0.35f else 0.55f
            AppState.mbProThreshold[i] = 0.0f
            AppState.mbProRatio[i] = 2.0f
            AppState.mbProAttack[i] = if (i == 0) 10.0f else if (i == 1) 15.0f else 20.0f
            AppState.mbProRelease[i] = 100.0f
            AppState.mbProMix[i] = 1.0f
            AppState.mbProBandBypass[i] = false
            AppState.mbProBandMute[i] = false
            AppState.mbProBandSolo[i] = false
            AppState.mbProTapeColor[i] = 0.0f
            AppState.mbProReelSpeed[i] = 1
        }

        // 12: IR Convolver
        AppState.irConvolverBypass = false
        AppState.irConvolverGainDb = 0.0f
        AppState.irDryWetMix = 1.0f
        AppState.irConvolverDelayLMs = 0.0f
        AppState.irConvolverDelayRMs = 0.0f
        AppState.irConvolverMode = 1
        AppState.irProcessingMode = 0
        AppState.irStartCutDb = -80.0f
        AppState.irEndCutDb = -80.0f
        AppState.irNormalize = false
        AppState.irTubeEnabled = false
        AppState.irTubeDriveDb = 0.0f
        AppState.irTubeFatness = 0.40f

        // 13: Prismatic Dyn (DSM V3)
        AppState.prismaticBypass = false
        AppState.v3ThresholdDb = -10.0f
        AppState.v3Ratio = 2.5f
        AppState.v3AttackMs = 10.0f
        AppState.v3ReleaseMs = 80.0f
        AppState.v3KneeDb = 4.0f
        AppState.prismaticMix = 1.0f
        AppState.v3LimiterDb = 0.0f
        AppState.v3LimiterOn = true
        AppState.prismaticOutputGainDb = 0.0f
        AppState.v3LfTiming = 0.0f
        AppState.v3HfTiming = 0.0f
        AppState.v3Mode = 0
        AppState.v3SidechainMode = 0
        AppState.v3ZeroLatency = false
        AppState.prismaticLowMidCrossover = 250.0f
        AppState.prismaticMidHighCrossover = 4000.0f

        // 15: Neural Transient Texture
        AppState.neuralTransientBypass = false
        AppState.neuralTransientInGain = 0f
        AppState.neuralTransientOutGain = 0f
        AppState.neuralTransientLookaheadMs = 10f
        AppState.neuralTransientFftSize = 1024
        AppState.neuralTransientSensitivity = 0.5f
        AppState.neuralTransientTargetEnabled = false
        AppState.neuralTransientSoftEnabled = true
        AppState.neuralTransientSoftAmount = 0.4f
        AppState.neuralTransientPunchEnabled = true
        AppState.neuralTransientPunchAmount = 0.5f
        AppState.neuralTransientTextureEnabled = true
        AppState.neuralTransientTextureAmount = 0.35f
        AppState.neuralTransientTextureDensity = 0.5f
        AppState.neuralTransientTextureCharacter = 0.5f
        AppState.neuralTransientSaturateEnabled = true
        AppState.neuralTransientSaturateModel = 6
        AppState.neuralTransientSaturateDrive = 0.3f
        AppState.neuralTransientSaturateMix = 0.5f
        AppState.neuralTransientLimiterSafeguard = true
        AppState.neuralTransientWetMix = 1.0f
        AppState.neuralTransientDeltaMode = false

        // 16: Spiff Texture
        AppState.spiffTextureBypass = true
        AppState.spiffTextureModoProcessamento = 0
        AppState.spiffTextureModoOperacao = 0
        AppState.spiffTextureModoAudicao = 0
        AppState.spiffTextureLookaheadAmostras = 480
        AppState.spiffTextureProfundidade = 0.5f
        AppState.spiffTextureSensibilidadeBase = 0.5f
        AppState.spiffTextureAtaqueDecaimento = 0.5f
        AppState.spiffTextureModoSmartAtivo = true

        // 17: Vulf Compressor
        AppState.vulfCompBypass = false
        AppState.vulfCompAmount = 0.60f
        AppState.vulfCompSpeed = 0.55f
        AppState.vulfCompMix = 1.0f
        AppState.vulfCompCrunch = 0.35f
        AppState.vulfCompWow = 0.20f
        AppState.vulfCompFlutter = 0.15f
        AppState.vulfCompNoise = 0.10f
        AppState.vulfCompNoiseMode = 1
        AppState.vulfCompNoiseDuck = 0.75f
        AppState.vulfCompLoss = 0.10f
        AppState.vulfCompHighCutHz = 18000f
        AppState.vulfCompLowCutHz = 30f
        AppState.vulfCompSidechainHpfHz = 90f
        AppState.vulfCompStereoLink = 0.85f
        AppState.vulfCompOutGainDb = 0.0f
        AppState.vulfCompAnalogWarmth = 0.40f

        // 18: Align
        AppState.alignBypass = false
        AppState.alignSmartMode = false
        AppState.alignAutoAmount = 0.75f
        AppState.alignMonoLock = true
        AppState.alignOutGainDb = 0.0f
        AppState.alignBlend = 1.0f

        // 19: OTT
        AppState.ottBypass = false

        // 20: TryCompress
        AppState.tryCompressBypass = false
        AppState.tryCompressGr = 0.5f
        AppState.tryCompressRecovery = 250.0f
        AppState.tryCompressRecAuto = false
        AppState.tryCompressMix = 1.0f
        AppState.tryCompressOutDb = 0.0f
        AppState.tryCompressDetector = 0
        AppState.tryCompressVoicing = 0

        // 21: SmartComp
        AppState.smartCompBypass = false
        AppState.smartCompAmount = 0.5f
        AppState.smartCompDrive = 0.3f
        AppState.smartCompMix = 1.0f
        AppState.smartCompHpf = 40.0f
        AppState.smartCompLpf = 20000.0f
        AppState.smartCompFocusFreq = 1000.0f
        AppState.smartCompFocusGain = 0.0f
        AppState.smartCompMode = 0

        // 22: BlomDynamics
        AppState.blomDynamicsBypass = false
        AppState.blomDynamicsAmount = 0.5f
        AppState.blomDynamicsPunch = 0.5f
        AppState.blomDynamicsBody = 0.5f
        AppState.blomDynamicsAir = 0.4f
        AppState.blomDynamicsMix = 1.0f

        // 24: ADP Adaptive EQ X
        AppState.adpEqBypass = false
        AppState.adpEqPresetId = 0
        AppState.adpEqRecover = 0.55f
        AppState.adpEqTame = 0.55f
        AppState.adpEqBias = 0.0f
        AppState.adpEqBrighten = 0.0f
        AppState.adpEqHpfFreq = 20.0f
        AppState.adpEqLpfFreq = 20000.0f
        AppState.adpEqMsEnabled = true
        AppState.adpEqSideWidth = 1.0f
        AppState.adpEqSideTameFactor = 0.6f
        AppState.adpEqCalibrationId = 0
        AppState.adpEqCalibrationMix = 1.0f
        AppState.adpEqLimiterEnabled = true
        AppState.adpEqCeilingDb = -0.3f
        AppState.adpEqLimiterReleaseMs = 60.0f
        AppState.adpEqStereoMode = 0
        AppState.adpEqStereoSpreadProfile = 0
        AppState.adpEqMonoCompatEnabled = false
        AppState.adpEqRefTrackName = ""
        AppState.adpEqHasRefCurve = false
        AppState.adpEqRefCurve.fill(0f)

        // 25: Puncher One
        AppState.puncherBypass = false
        AppState.puncherPunch = 0.5f
        AppState.puncherBias = 0.0f
        AppState.puncherCurve = 2
        AppState.puncherClipper = true
        AppState.puncherFilterMode = 0
        AppState.puncherFilterIsolate = true

        // 26: Intensify
        AppState.intensifyBypass = false
        AppState.intensifyIntensity = 0.35f
        AppState.intensifyBias = 0.00f
        AppState.intensifyDetailMix = 0.65f
        AppState.intensifyDrive = 0.25f
        AppState.intensifySatMode = 0
        AppState.intensifyDynPreserve = 0.70f
        AppState.intensifyCeilingDb = -0.30f

        // 27: Perfect Ends
        AppState.perfectEndsBypass = false
        AppState.perfectEndsMode = 0
        AppState.perfectEndsHatLowHz = 6000.0f
        AppState.perfectEndsHatHighHz = 14000.0f
        AppState.perfectEndsSoftness = 0.45f
        AppState.perfectEndsStereoWidth = 1.25f
        AppState.perfectEndsMix = 1.0f

        // 28: Bloom Max Pro
        AppState.bloomMaxProBypass = false
        AppState.bloomAmount = 0.55f
        AppState.bloomSquash = 0.40f
        AppState.bloomTilt = 0.00f
        AppState.bloomTransientFocus = 0.35f
        AppState.bloomTargetBlend = 0.55f
        AppState.bloomBiasLow = 0.00f
        AppState.bloomBiasLoMid = 0.00f
        AppState.bloomBiasHiMid = 0.00f
        AppState.bloomBiasHigh = 0.00f
        AppState.bloomHqRenderMode = false

        safeNative {
            DspNative.setDspChainOrder(intArrayOf())
            DspNative.setGlobalBypass(false)

            // Sync all clean defaults to Native DSP engine
            DspNative.setTryCompressAllParams(
                AppState.tryCompressGr,
                AppState.tryCompressRecovery,
                AppState.tryCompressRecAuto,
                AppState.tryCompressMix,
                AppState.tryCompressOutDb,
                AppState.tryCompressDetector,
                AppState.tryCompressVoicing
            )
            DspNative.setSmartCompParams(
                AppState.smartCompAmount,
                AppState.smartCompDrive,
                AppState.smartCompMix,
                AppState.smartCompHpf,
                AppState.smartCompLpf,
                AppState.smartCompFocusFreq,
                AppState.smartCompFocusGain,
                AppState.smartCompMode
            )
            DspNative.setBlomDynamicsParams(
                AppState.blomDynamicsAmount,
                AppState.blomDynamicsPunch,
                AppState.blomDynamicsBody,
                AppState.blomDynamicsAir,
                AppState.blomDynamicsMix
            )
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
            DspNative.setAdaptiveEqStereoLabParams(0, 0, false)
            DspNative.resetAdaptiveEqManualOffsets()
            DspNative.setAdaptiveEqBypass(false)
            DspNative.setPuncherOneParams(
                AppState.puncherPunch,
                AppState.puncherBias,
                AppState.puncherCurve,
                AppState.puncherClipper
            )
            DspNative.setPuncherOneFilter(AppState.puncherFilterMode, AppState.puncherFilterIsolate)
            DspNative.setPuncherOneBypass(false)
            DspNative.setIntensifyParams(
                AppState.intensifyIntensity,
                AppState.intensifyBias,
                AppState.intensifyDetailMix,
                AppState.intensifyDrive,
                AppState.intensifySatMode,
                AppState.intensifyDynPreserve,
                AppState.intensifyCeilingDb
            )
            DspNative.setIntensifyBypass(false)
            DspNative.setPerfectEndsParams(
                AppState.perfectEndsMode,
                AppState.perfectEndsHatLowHz,
                AppState.perfectEndsHatHighHz,
                AppState.perfectEndsSoftness,
                AppState.perfectEndsStereoWidth,
                AppState.perfectEndsMix
            )
            DspNative.setPerfectEndsBypass(false)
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
            DspNative.setBloomMaxProBypass(false)
            DspNative.setTryCompressBypass(false)
            DspNative.setSmartCompBypass(false)
            DspNative.setBlomDynamicsBypass(false)
            DspNative.setMultibandBypass(true)
            DspNative.setEqBypass(true)
            DspNative.setCompThreshold(AppState.compThresholdDb)
            DspNative.setCompRatio(AppState.compRatio)
            DspNative.setCompAttack(AppState.compAttackMs)
            DspNative.setCompRelease(AppState.compReleaseMs)
            DspNative.setCompMakeup(AppState.compMakeupDb)
            DspNative.setCompKnee(AppState.compKneeDb)
            DspNative.setCompLookahead(AppState.compLookaheadMs, AppState.compLookaheadEnabled)
            DspNative.setCompTimeFreqMode(AppState.compTimeFreqMode)
            DspNative.setCompGranularityMode(AppState.compGranularityMode)
            DspNative.setCompGranularity(AppState.compGranularity)
            DspNative.setCompMix(AppState.compMix / 100f)
            DspNative.setCompStereoLink(AppState.compStereoLink / 100f)
            DspNative.setCompAutoMakeup(AppState.compAutoMakeup)
            DspNative.setCompSidechainHpf(AppState.compSidechainHpf)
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
            DspNative.setCompBypass(true)
            DspNative.setClipperBypass(true)
            DspNative.setInflatorBypass(true)
            DspNative.setTsBypass(true)
            DspNative.setImagerBypass(true)
            DspNative.setFftXBypass(true)
            DspNative.setMBDynamicsBypass(true)
            DspNative.setTSEBypass(true)
            DspNative.setNeuralTransientBypass(true)
            DspNative.setSpiffTextureBypass(true)
            DspNative.setVulfCompressorBypass(true)
            DspNative.setAlignBypass(true)
        }
    }
}
