package com.example.preset

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.AppState
import com.example.DspNative

object PresetManager {

    var activePresetName by mutableStateOf("Default Mastering")
    var activePresetId by mutableStateOf<Long?>(-7L)
    var isCurrentStateModified by mutableStateOf(false)

    /**
     * Captures the entire active DSP chain configuration from AppState as a MasteringPreset object.
     */
    fun captureCurrentState(
        name: String,
        category: String = "User Profile",
        description: String = ""
    ): MasteringPreset {
        val eqLeft = AppState.eqGains[0].toList()
        val eqRight = AppState.eqGains[1].toList()

        val eqPreset = EqPreset(
            bypass = AppState.eqBypass,
            mode = AppState.eqMode,
            activeChannel = AppState.eqActiveChannel,
            leftOrMidGains = eqLeft,
            rightOrSideGains = eqRight
        )

        val compPreset = CompPreset(
            bypass = AppState.compBypass,
            threshold = AppState.compThreshold,
            ratio = AppState.compRatio,
            attack = AppState.compAttackMs,
            release = AppState.compReleaseMs,
            makeup = AppState.compMakeupDb,
            knee = AppState.compKneeDb,
            lookaheadMs = AppState.compLookaheadMs,
            lookaheadEnabled = AppState.compLookaheadEnabled,
            timeFreqMode = AppState.compTimeFreqMode,
            granularityMode = AppState.compGranularityMode,
            mix = AppState.compMix,
            stereoLink = AppState.compStereoLink,
            autoMakeup = AppState.compAutoMakeup,
            sidechainHpf = AppState.compSidechainHpf
        )

        val clipperPreset = ClipperPreset(
            bypass = AppState.clipperBypass,
            shape = AppState.clipperShape,
            inputGain = AppState.clipperInputGain,
            threshold = AppState.clipperThreshold,
            softness = AppState.clipperSoftness,
            outputGain = AppState.clipperOutputGain
        )

        val inflatorPreset = InflatorPreset(
            bypass = AppState.inflatorBypass,
            drive = AppState.inflatorDrive,
            curve = AppState.inflatorCurve,
            mix = AppState.inflatorMix,
            autoGain = AppState.inflatorAutoGain,
            oversampling = AppState.inflatorOversampling
        )

        val tsPreset = TransientShaperPreset(
            bypass = AppState.tsBypass,
            freqLowMid = AppState.tsFreqLowMid,
            freqMidHigh = AppState.tsFreqMidHigh,
            thresholds = AppState.tsThresholds.toList(),
            drives = AppState.tsDrives.toList(),
            mixes = AppState.tsMixes.toList(),
            satTypes = AppState.tsSatTypes.toList(),
            deltas = AppState.tsDeltas.toList(),
            lookaheadMs = AppState.tsLookaheadMs,
            attackMs = AppState.tsAttackMs,
            releaseMs = AppState.tsReleaseMs,
            sensitivity = AppState.tsSensitivity
        )

        val imagerPreset = StereoImagerPreset(
            bypass = AppState.imBypass,
            freqLowMid = AppState.imFreqLowMid,
            freqMidHigh = AppState.imFreqMidHigh,
            widths = AppState.imWidth.toList(),
            monomaker = AppState.imMonomaker
        )

        val fftxPreset = FftXPreset(
            bypass = AppState.fftxBypass,
            intensity = AppState.fftxIntensity,
            tame = AppState.fftxTame,
            recover = AppState.fftxRecover,
            boost = AppState.fftxBoost,
            threshold = AppState.fftxThreshold,
            attackMs = AppState.fftxAttackMs,
            releaseMs = AppState.fftxReleaseMs,
            mix = AppState.fftxMix,
            oversampling = AppState.fftxOversampling,
            lowFreq = AppState.fftxLowFreq,
            highFreq = AppState.fftxHighFreq,
            sharpness = AppState.fftxSharpness,
            lookaheadMs = AppState.fftxLookaheadMs
        )

        val mbDynamicsBands = (0..2).map { i ->
            MbDynamicsBandPreset(
                mode = AppState.mbDynModes.getOrElse(i) { 0 },
                threshold = AppState.mbDynThresholds.getOrElse(i) { -18f },
                ratio = AppState.mbDynRatios.getOrElse(i) { 4.0f },
                range = AppState.mbDynRanges.getOrElse(i) { -12f },
                attack = AppState.mbDynAttacks.getOrElse(i) { 15f },
                release = AppState.mbDynReleases.getOrElse(i) { 100f },
                gain = AppState.mbDynGains.getOrElse(i) { 0f },
                knee = AppState.mbDynKnees.getOrElse(i) { 4f },
                bypass = AppState.mbDynBypasses.getOrElse(i) { false },
                solo = AppState.mbDynSolos.getOrElse(i) { false },
                mute = AppState.mbDynMutes.getOrElse(i) { false }
            )
        }

        val mbDynamicsPreset = MbDynamicsPreset(
            bypass = AppState.mbDynBypass,
            freqLowMid = AppState.mbDynFreqLowMid,
            freqMidHigh = AppState.mbDynFreqMidHigh,
            lookaheadMs = AppState.mbDynLookaheadMs,
            lookaheadEnabled = AppState.mbDynLookaheadEnabled,
            stereoLink = AppState.mbDynStereoLink,
            bands = mbDynamicsBands
        )

        val tsePreset = TransientStereoEnhancerPreset(
            bypass = AppState.tseBypass,
            lowMidFreq = AppState.tseLowMidFreq,
            midHighFreq = AppState.tseMidHighFreq,
            crossoverSlope = AppState.tseCrossoverSlope,
            sensitivity = AppState.tseSensitivity,
            threshold = AppState.tseThreshold,
            transientDecayMs = AppState.tseTransientDecayMs,
            bandWidths = AppState.tseBandWidths.toList(),
            phaseSafetyThreshold = AppState.tsePhaseSafetyThreshold,
            phaseSafetyEnabled = AppState.tsePhaseSafetyEnabled,
            blend = AppState.tseBlend
        )

        val montarboPreset = MontarboPreset(
            bypass = AppState.mbProBypass,
            lowMidFreq = AppState.mbProLowMidFreq,
            midHighFreq = AppState.mbProMidHighFreq,
            saturation = AppState.mbProSaturation.toList(),
            granular = AppState.mbProGranular.toList(),
            crunch = AppState.mbProCrunch.toList(),
            mix = AppState.mbProMix.toList(),
            bandBypass = AppState.mbProBandBypass.toList(),
            limiterCeiling = AppState.mbProLimiterCeiling,
            limiterRelease = AppState.mbProLimiterRelease,
            limiterEnabled = AppState.mbProLimiterEnabled,
            masterMix = AppState.mbProMasterMix
        )

        return MasteringPreset(
            name = name,
            category = category,
            description = description,
            isFactory = false,
            createdAt = System.currentTimeMillis(),
            globalBypass = AppState.globalBypass,
            chainOrder = AppState.chainOrder.toList(),
            eq = eqPreset,
            comp = compPreset,
            clipper = clipperPreset,
            inflator = inflatorPreset,
            transientShaper = tsPreset,
            imager = imagerPreset,
            fftx = fftxPreset,
            mbDynamics = mbDynamicsPreset,
            transientStereoEnhancer = tsePreset,
            montarbo = montarboPreset
        )
    }

    /**
     * Applies a mastering preset to AppState and synchronously updates all DSP parameters in the native audio engine.
     */
    fun applyPreset(preset: MasteringPreset, updateNative: Boolean = true) {
        // 0. Chain Order
        val filteredChain = preset.chainOrder.filter { it != 3 && it != 14 }
        if (filteredChain.isNotEmpty()) {
            AppState.chainOrder.clear()
            AppState.chainOrder.addAll(filteredChain)
            if (updateNative) {
                DspNative.setDspChainOrder(filteredChain.toIntArray())
            }
        }

        // 1. Global Bypass
        AppState.globalBypass = preset.globalBypass
        if (updateNative) {
            DspNative.setGlobalBypass(preset.globalBypass)
        }

        // 2. EQ (Tonal EQ M/S)
        AppState.eqBypass = preset.eq.bypass
        AppState.eqMode = preset.eq.mode
        AppState.eqActiveChannel = preset.eq.activeChannel
        for (i in 0 until minOf(5, preset.eq.leftOrMidGains.size)) {
            AppState.eqGains[0][i] = preset.eq.leftOrMidGains[i]
            if (updateNative) {
                DspNative.setEqGain(i, preset.eq.leftOrMidGains[i], 0)
            }
        }
        for (i in 0 until minOf(5, preset.eq.rightOrSideGains.size)) {
            AppState.eqGains[1][i] = preset.eq.rightOrSideGains[i]
            if (updateNative) {
                DspNative.setEqGain(i, preset.eq.rightOrSideGains[i], 1)
            }
        }
        if (updateNative) {
            DspNative.setEqMode(preset.eq.mode)
            DspNative.setEqBypass(preset.eq.bypass)
        }

        // 3. Compressor (RComp)
        AppState.compBypass = preset.comp.bypass
        AppState.compThreshold = preset.comp.threshold
        AppState.compThresholdDb = preset.comp.threshold
        AppState.compRatio = preset.comp.ratio
        AppState.compAttackMs = preset.comp.attack
        AppState.compReleaseMs = preset.comp.release
        AppState.compMakeupDb = preset.comp.makeup
        AppState.compKneeDb = preset.comp.knee
        AppState.compLookaheadMs = preset.comp.lookaheadMs
        AppState.compLookaheadEnabled = preset.comp.lookaheadEnabled
        AppState.compTimeFreqMode = preset.comp.timeFreqMode
        AppState.compGranularityMode = preset.comp.granularityMode
        AppState.compMix = preset.comp.mix
        AppState.compStereoLink = preset.comp.stereoLink
        AppState.compAutoMakeup = preset.comp.autoMakeup
        AppState.compSidechainHpf = preset.comp.sidechainHpf

        // Sync legacy normalized aliases
        AppState.compAttack = ((preset.comp.attack - 0.1f) / 99.9f).coerceIn(0f, 1f)
        AppState.compRelease = ((preset.comp.release - 10f) / 990f).coerceIn(0f, 1f)
        AppState.compMakeup = ((preset.comp.makeup + 12f) / 36f).coerceIn(0f, 1f)

        if (updateNative) {
            DspNative.setCompThreshold(preset.comp.threshold)
            DspNative.setCompRatio(preset.comp.ratio)
            DspNative.setCompAttack(preset.comp.attack)
            DspNative.setCompRelease(preset.comp.release)
            DspNative.setCompMakeup(preset.comp.makeup)
            DspNative.setCompKnee(preset.comp.knee)
            DspNative.setCompLookahead(preset.comp.lookaheadMs, preset.comp.lookaheadEnabled)
            DspNative.setCompTimeFreqMode(preset.comp.timeFreqMode)
            DspNative.setCompGranularityMode(preset.comp.granularityMode)
            DspNative.setCompMix(preset.comp.mix / 100f)
            DspNative.setCompStereoLink(preset.comp.stereoLink / 100f)
            DspNative.setCompAutoMakeup(preset.comp.autoMakeup)
            DspNative.setCompSidechainHpf(preset.comp.sidechainHpf)
            DspNative.setCompBypass(preset.comp.bypass)
        }

        // 4. Clipper (Free Clipper)
        AppState.clipperBypass = preset.clipper.bypass
        AppState.clipperShape = preset.clipper.shape
        AppState.clipperInputGain = preset.clipper.inputGain
        AppState.clipperThreshold = preset.clipper.threshold
        AppState.clipperSoftness = preset.clipper.softness
        AppState.clipperOutputGain = preset.clipper.outputGain
        if (updateNative) {
            DspNative.setClipperShape(preset.clipper.shape)
            DspNative.setClipperInputGain(preset.clipper.inputGain)
            DspNative.setClipperThreshold(preset.clipper.threshold)
            DspNative.setClipperSoftness(preset.clipper.softness)
            DspNative.setClipperOutputGain(preset.clipper.outputGain)
            DspNative.setClipperBypass(preset.clipper.bypass)
        }

        // 5. Smart Inflator
        AppState.inflatorBypass = preset.inflator.bypass
        AppState.inflatorDrive = preset.inflator.drive
        AppState.inflatorCurve = preset.inflator.curve
        AppState.inflatorMix = preset.inflator.mix
        AppState.inflatorAutoGain = preset.inflator.autoGain
        AppState.inflatorOversampling = preset.inflator.oversampling
        if (updateNative) {
            DspNative.setInflatorDrive(preset.inflator.drive)
            DspNative.setInflatorCurve(preset.inflator.curve)
            DspNative.setInflatorMix(preset.inflator.mix)
            DspNative.setInflatorAutoGain(preset.inflator.autoGain)
            DspNative.setInflatorOversampling(preset.inflator.oversampling)
            DspNative.setInflatorBypass(preset.inflator.bypass)
        }

        // 7. Transient Shaper / Exciter
        AppState.tsBypass = preset.transientShaper.bypass
        AppState.tsFreqLowMid = preset.transientShaper.freqLowMid
        AppState.tsFreqMidHigh = preset.transientShaper.freqMidHigh
        AppState.tsLookaheadMs = preset.transientShaper.lookaheadMs
        AppState.tsAttackMs = preset.transientShaper.attackMs
        AppState.tsReleaseMs = preset.transientShaper.releaseMs
        AppState.tsSensitivity = preset.transientShaper.sensitivity
        for (i in 0 until minOf(3, preset.transientShaper.thresholds.size)) {
            AppState.tsThresholds[i] = preset.transientShaper.thresholds[i]
            AppState.tsDrives[i] = preset.transientShaper.drives.getOrElse(i) { 0.0f }
            AppState.tsMixes[i] = preset.transientShaper.mixes.getOrElse(i) { 100f }
            AppState.tsSatTypes[i] = preset.transientShaper.satTypes.getOrElse(i) { 0 }
            AppState.tsDeltas[i] = preset.transientShaper.deltas.getOrElse(i) { false }

            if (updateNative) {
                DspNative.setTsBandParams(i, AppState.tsThresholds[i], AppState.tsDrives[i], AppState.tsMixes[i])
                DspNative.setTsSatType(i, AppState.tsSatTypes[i])
                DspNative.setTsDelta(i, AppState.tsDeltas[i])
            }
        }
        if (updateNative) {
            DspNative.setTsFreqs(AppState.tsFreqLowMid, AppState.tsFreqMidHigh)
            DspNative.setTsLookahead(AppState.tsLookaheadMs)
            DspNative.setTsEnvelopeTimes(AppState.tsAttackMs, AppState.tsReleaseMs)
            DspNative.setTsSensitivity(AppState.tsSensitivity)
            DspNative.setTsBypass(preset.transientShaper.bypass)
        }

        // 8. Stereo Imager
        AppState.imBypass = preset.imager.bypass
        AppState.imFreqLowMid = preset.imager.freqLowMid
        AppState.imFreqMidHigh = preset.imager.freqMidHigh
        for (i in 0 until minOf(3, preset.imager.widths.size)) {
            AppState.imWidth[i] = preset.imager.widths[i]
            if (updateNative) {
                DspNative.setImagerBandWidth(i, preset.imager.widths[i])
            }
        }
        AppState.imMonomaker = preset.imager.monomaker
        if (updateNative) {
            DspNative.setImagerCrossovers(preset.imager.freqLowMid, preset.imager.freqMidHigh)
            DspNative.setImagerMonomaker(preset.imager.monomaker)
            DspNative.setImagerBypass(preset.imager.bypass)
        }

        // 9. Spectral Dynamic Equalizer (Gullfoss-Style FftX)
        AppState.fftxBypass = preset.fftx.bypass
        AppState.fftxIntensity = preset.fftx.intensity
        AppState.fftxTame = preset.fftx.tame
        AppState.fftxRecover = preset.fftx.recover
        AppState.fftxBoost = preset.fftx.boost
        AppState.fftxThreshold = preset.fftx.threshold
        AppState.fftxAttackMs = preset.fftx.attackMs
        AppState.fftxReleaseMs = preset.fftx.releaseMs
        AppState.fftxMix = preset.fftx.mix
        AppState.fftxOversampling = preset.fftx.oversampling
        AppState.fftxLowFreq = preset.fftx.lowFreq
        AppState.fftxHighFreq = preset.fftx.highFreq
        AppState.fftxSharpness = preset.fftx.sharpness
        AppState.fftxLookaheadMs = preset.fftx.lookaheadMs
        if (updateNative) {
            DspNative.setFftXBypass(preset.fftx.bypass)
            DspNative.setFftXTame(preset.fftx.tame)
            DspNative.setFftXRecover(preset.fftx.recover)
            DspNative.setFftXBoost(preset.fftx.boost)
            DspNative.setFftXThreshold(preset.fftx.threshold)
            DspNative.setFftXAttack(preset.fftx.attackMs)
            DspNative.setFftXRelease(preset.fftx.releaseMs)
            DspNative.setFftXMix(preset.fftx.mix)
            DspNative.setFftXIntensity(preset.fftx.intensity)
            DspNative.setFftXOversampling(preset.fftx.oversampling)
            DspNative.setFftXFilterBand(preset.fftx.lowFreq, preset.fftx.highFreq)
            DspNative.setFftXSharpness(preset.fftx.sharpness)
            DspNative.setFftXLookahead(preset.fftx.lookaheadMs)
        }

        // 10. Multiband Dynamics (FabFilter Pro-MB Style 3-Band Dynamics)
        AppState.mbDynBypass = preset.mbDynamics.bypass
        AppState.mbDynFreqLowMid = preset.mbDynamics.freqLowMid
        AppState.mbDynFreqMidHigh = preset.mbDynamics.freqMidHigh
        AppState.mbDynLookaheadMs = preset.mbDynamics.lookaheadMs
        AppState.mbDynLookaheadEnabled = preset.mbDynamics.lookaheadEnabled
        AppState.mbDynStereoLink = preset.mbDynamics.stereoLink
        for (i in 0 until minOf(3, preset.mbDynamics.bands.size)) {
            val band = preset.mbDynamics.bands[i]
            AppState.mbDynModes[i] = band.mode
            AppState.mbDynThresholds[i] = band.threshold
            AppState.mbDynRatios[i] = band.ratio
            AppState.mbDynRanges[i] = band.range
            AppState.mbDynAttacks[i] = band.attack
            AppState.mbDynReleases[i] = band.release
            AppState.mbDynGains[i] = band.gain
            AppState.mbDynKnees[i] = band.knee
            AppState.mbDynBypasses[i] = band.bypass
            AppState.mbDynSolos[i] = band.solo
            AppState.mbDynMutes[i] = band.mute

            if (updateNative) {
                DspNative.setMBDynamicsBandMode(i, band.mode)
                DspNative.setMBDynamicsBandThreshold(i, band.threshold)
                DspNative.setMBDynamicsBandRatio(i, band.ratio)
                DspNative.setMBDynamicsBandRange(i, band.range)
                DspNative.setMBDynamicsBandAttack(i, band.attack)
                DspNative.setMBDynamicsBandRelease(i, band.release)
                DspNative.setMBDynamicsBandGain(i, band.gain)
                DspNative.setMBDynamicsBandKnee(i, band.knee)
                DspNative.setMBDynamicsBandBypass(i, band.bypass)
                DspNative.setMBDynamicsBandSolo(i, band.solo)
                DspNative.setMBDynamicsBandMute(i, band.mute)
            }
        }
        if (updateNative) {
            DspNative.setMBDynamicsCrossoverLowMid(preset.mbDynamics.freqLowMid)
            DspNative.setMBDynamicsCrossoverMidHigh(preset.mbDynamics.freqMidHigh)
            DspNative.setMBDynamicsLookahead(preset.mbDynamics.lookaheadMs, preset.mbDynamics.lookaheadEnabled)
            DspNative.setMBDynamicsStereoLink(preset.mbDynamics.stereoLink)
            DspNative.setMBDynamicsBypass(preset.mbDynamics.bypass)
        }

        // 11. Transient Stereo Enhancer
        AppState.tseBypass = preset.transientStereoEnhancer.bypass
        AppState.tseLowMidFreq = preset.transientStereoEnhancer.lowMidFreq
        AppState.tseMidHighFreq = preset.transientStereoEnhancer.midHighFreq
        AppState.tseCrossoverSlope = preset.transientStereoEnhancer.crossoverSlope
        AppState.tseSensitivity = preset.transientStereoEnhancer.sensitivity
        AppState.tseThreshold = preset.transientStereoEnhancer.threshold
        AppState.tseTransientDecayMs = preset.transientStereoEnhancer.transientDecayMs
        for (i in 0 until minOf(3, preset.transientStereoEnhancer.bandWidths.size)) {
            AppState.tseBandWidths[i] = preset.transientStereoEnhancer.bandWidths[i]
            if (updateNative) {
                DspNative.setTSEBandWidth(i, preset.transientStereoEnhancer.bandWidths[i])
            }
        }
        AppState.tsePhaseSafetyThreshold = preset.transientStereoEnhancer.phaseSafetyThreshold
        AppState.tsePhaseSafetyEnabled = preset.transientStereoEnhancer.phaseSafetyEnabled
        AppState.tseBlend = preset.transientStereoEnhancer.blend
        if (updateNative) {
            DspNative.setTSELowMidFreq(preset.transientStereoEnhancer.lowMidFreq)
            DspNative.setTSEMidHighFreq(preset.transientStereoEnhancer.midHighFreq)
            DspNative.setTSECrossoverSlope(preset.transientStereoEnhancer.crossoverSlope)
            DspNative.setTSESensitivity(preset.transientStereoEnhancer.sensitivity)
            DspNative.setTSEThreshold(preset.transientStereoEnhancer.threshold)
            DspNative.setTSETransientDecay(preset.transientStereoEnhancer.transientDecayMs)
            DspNative.setTSEPhaseSafetyThreshold(preset.transientStereoEnhancer.phaseSafetyThreshold)
            DspNative.setTSEPhaseSafetyEnabled(preset.transientStereoEnhancer.phaseSafetyEnabled)
            DspNative.setTSEBlend(preset.transientStereoEnhancer.blend)
            DspNative.setTSEBypass(preset.transientStereoEnhancer.bypass)
        }

        // 12. Montarbo DSP Pro (Multiband Lo-Fi & Limiter)
        AppState.mbProBypass = preset.montarbo.bypass
        AppState.mbProLowMidFreq = preset.montarbo.lowMidFreq
        AppState.mbProMidHighFreq = preset.montarbo.midHighFreq
        for (i in 0 until minOf(3, preset.montarbo.saturation.size)) {
            AppState.mbProSaturation[i] = preset.montarbo.saturation[i]
            AppState.mbProGranular[i] = preset.montarbo.granular.getOrElse(i) { 0f }
            AppState.mbProCrunch[i] = preset.montarbo.crunch.getOrElse(i) { 0.15f }
            AppState.mbProMix[i] = preset.montarbo.mix.getOrElse(i) { 1.0f }
            AppState.mbProBandBypass[i] = preset.montarbo.bandBypass.getOrElse(i) { false }

            if (updateNative) {
                DspNative.setMultibandBandParams(
                    i,
                    AppState.mbProSaturation[i],
                    AppState.mbProGranular[i],
                    AppState.mbProCrunch[i],
                    AppState.mbProMix[i],
                    AppState.mbProBandBypass[i]
                )
            }
        }
        AppState.mbProLimiterCeiling = preset.montarbo.limiterCeiling
        AppState.mbProLimiterRelease = preset.montarbo.limiterRelease
        AppState.mbProLimiterEnabled = preset.montarbo.limiterEnabled
        AppState.mbProMasterMix = preset.montarbo.masterMix

        if (updateNative) {
            DspNative.setMultibandCrossover(preset.montarbo.lowMidFreq, preset.montarbo.midHighFreq)
            DspNative.setMultibandLimiterParams(
                preset.montarbo.limiterCeiling,
                preset.montarbo.limiterRelease,
                preset.montarbo.limiterEnabled
            )
            DspNative.setMultibandMasterMix(preset.montarbo.masterMix)
            DspNative.setMultibandBypass(preset.montarbo.bypass)
        }

        activePresetName = preset.name
        activePresetId = preset.id
        isCurrentStateModified = false
    }

    /**
     * Marks the current DSP profile state as modified by user tweaks.
     */
    fun markModified() {
        isCurrentStateModified = true
    }
}
