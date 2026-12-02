package com.example

object DspNative {
    var isNativeLoaded: Boolean = false
        private set

    init {
        try {
            System.loadLibrary("renderdsp")
            isNativeLoaded = true
        } catch (e: Throwable) {
            isNativeLoaded = false
        }
    }

    external fun startEngine()
    external fun stopEngine()
    external fun pauseEngine()
    external fun resumeEngine()
    external fun restartEngine(): Boolean
    external fun isEngineRunning(): Boolean
    external fun setEngineLookaheadMs(ms: Float)
    external fun getEngineLookaheadMs(): Float
    external fun getCoreSpectrum(outSpectrum: FloatArray)
    external fun getCoreSpectralTelemetry(outTelemetry: FloatArray)
    
    external fun loadAudioFile(path: String): Boolean
    external fun clearAudio()
    external fun exportAudioFile(path: String, sampleRate: Int, bitDepth: Int): Boolean
    external fun getRenderError(): String
    external fun setRenderSettings(interpolationPoints: Int, oversamplingFactor: Int)
    external fun getExportProgress(): Float
    external fun getAudioSampleRate(): Int
    external fun getAudioChannels(): Int
    external fun getAudioBufferSize(): Int
    external fun getAudioBufferData(outBuffer: FloatArray, maxSamples: Int): Boolean
    external fun setOboePerformanceMode(mode: Int) // 0=None, 1=LowLatency, 2=PowerSaving
    external fun setAudioBackend(backend: Int) // 0=Oboe, 1=AAudio, 2=OpenSLES
    external fun configureAudioStream(backend: Int, mode: Int, bufferSize: Int)
    external fun moveModule(fromIndex: Int, toIndex: Int)
    external fun setPlaying(playing: Boolean)
    external fun setPlaybackPosition(progress: Float)
    external fun getPlaybackPosition(): Float
    external fun setOboeBufferSize(size: Int)
    external fun setGlobalBypass(bypass: Boolean)
    external fun setDspChainOrder(order: IntArray)
    external fun setDspChainOrderWithSlots(order: IntArray, slotIds: IntArray, bypassStates: BooleanArray)
    external fun beginInstanceScope(pluginType: Int, slotId: Int)
    external fun endInstanceScope()

    inline fun <T> withInstance(pluginType: Int, slotId: Int, block: () -> T): T {
        if (slotId <= 0) return block()
        beginInstanceScope(pluginType, slotId)
        return try {
            block()
        } finally {
            endInstanceScope()
        }
    }

    external fun getVisualizerData(scope: FloatArray?, vector: FloatArray?, levels: FloatArray?)

    // EQ
    external fun setEqGain(band: Int, gainDb: Float, channel: Int)
    external fun setEqMode(mode: Int)
    external fun setEqBypass(bypass: Boolean)

    // Compressor (Pro Dynamic Range Compressor & Multi-Resolution Engine)
    external fun setCompThreshold(thresholdDb: Float)
    external fun setCompRatio(ratio: Float)
    external fun setCompAttack(attackMs: Float)
    external fun setCompRelease(releaseMs: Float)
    external fun setCompMakeup(makeupDb: Float)
    external fun setCompKnee(kneeDb: Float)
    external fun setCompAutoMakeup(enabled: Boolean)
    external fun setCompMix(mix: Float)
    external fun setCompStereoLink(link: Float)
    external fun setCompSidechainHpf(freqHz: Float)
    external fun setCompGranularityMode(mode: Int)
    external fun setCompGranularity(granularity: Float)
    external fun setCompLookahead(lookaheadMs: Float, enabled: Boolean)
    external fun setCompTimeFreqMode(mode: Int)
    external fun setCompNodeParams(index: Int, freq: Float, gainDb: Float, q: Float, ratioMult: Float, granularity: Float, active: Boolean)
    external fun setCompNodeTexture(index: Int, textureType: Int)
    external fun setCompBypass(bypass: Boolean)
    external fun getCompGainReduction(): Float
    external fun getCompTelemetry(outData: FloatArray)
    external fun getCompTransferCurve(outCurve: FloatArray)
    external fun getCompSpectrum(outSpectrum: FloatArray)

    // Clipper
    external fun setClipperInputGain(gainDb: Float)
    external fun setClipperOutputGain(gainDb: Float)
    external fun setClipperThreshold(threshold: Float)
    external fun setClipperSoftness(softness: Float)
    external fun setClipperShape(shape: Int)
    external fun setClipperMix(mix: Float)
    external fun setClipperBypass(bypass: Boolean)
    external fun setClipperEnableDPC(enable: Boolean)
    external fun getClipperEnableDPC(): Boolean
    external fun setClipperDpcCutoff(cutoffHz: Float)
    external fun setClipperDpcDetailMix(detailMix: Float)
    external fun setClipperErosion(erosion: Float)
    external fun setClipperSlew(slew: Float)
    external fun setClipperAsymmetry(asymmetry: Float)

    // JSFX Script Engine
    external fun setJsfxBypass(bypass: Boolean)
    external fun setJsfxSlider(index: Int, value: Float)
    external fun setJsfxScript(code: String, name: String)


    // Smart Inflator
    external fun setInflatorDrive(drive: Float)
    external fun setInflatorCurve(curve: Float)
    external fun setInflatorMix(mix: Float)
    external fun setInflatorAutoGain(autoGain: Boolean)
    external fun setInflatorOversampling(factor: Int)
    external fun setInflatorBypass(bypass: Boolean)

    // Transient Shaper
    external fun setTsBypass(bypass: Boolean)
    external fun setTsFreqs(lowMid: Float, midHigh: Float)
    external fun setTsBandParams(band: Int, thresh: Float, drive: Float, mix: Float)
    external fun getTsEnvelope(band: Int): Float
    external fun setTsSatType(band: Int, type: Int)
    external fun setTsDelta(band: Int, delta: Boolean)
    external fun setTsLookahead(lookaheadMs: Float)
    external fun setTsEnvelopeTimes(attackMs: Float, releaseMs: Float)
    external fun setTsSensitivity(sens: Float)

    // Stereo Imager
    external fun setImagerBypass(bypass: Boolean)
    external fun setImagerBandWidth(band: Int, width: Float)
    external fun setImagerCrossovers(lowMid: Float, midHigh: Float)
    external fun setImagerMonomaker(freq: Float)
    external fun getImagerCorrelation(): Float

    // FFTX / Gullfoss Dynamic Spectral Equalizer
    external fun setFftXBypass(bypass: Boolean)
    external fun setFftXTame(tame: Float)
    external fun setFftXRecover(recover: Float)
    external fun setFftXBoost(boost: Float)
    external fun setFftXThreshold(threshDb: Float)
    external fun setFftXAttack(attackMs: Float)
    external fun setFftXRelease(releaseMs: Float)
    external fun setFftXMix(mix: Float)
    external fun setFftXIntensity(intensity: Float)
    external fun setFftXOversampling(factor: Int)
    external fun getFftXSpectrum(numBins: Int): FloatArray
    external fun getFftXDynamicCurve(numBins: Int): FloatArray
    external fun getFftXResonances(numBins: Int): FloatArray
    external fun getFftXTelemetry(): FloatArray
    external fun setFftXFilterBand(lowFreq: Float, highFreq: Float)
    external fun setFftXSharpness(sharpness: Float)
    external fun setFftXLookahead(ms: Float)

    // Multiband Dynamics (FabFilter Pro-MB Style 3-Band Compressor & Expander)
    external fun setMBDynamicsBypass(bypass: Boolean)
    external fun setMBDynamicsCrossoverLowMid(freq: Float)
    external fun setMBDynamicsCrossoverMidHigh(freq: Float)
    external fun setMBDynamicsBandMode(band: Int, mode: Int)
    external fun setMBDynamicsBandThreshold(band: Int, threshDb: Float)
    external fun setMBDynamicsBandRatio(band: Int, ratio: Float)
    external fun setMBDynamicsBandRange(band: Int, rangeDb: Float)
    external fun setMBDynamicsBandAttack(band: Int, attackMs: Float)
    external fun setMBDynamicsBandRelease(band: Int, releaseMs: Float)
    external fun setMBDynamicsBandGain(band: Int, gainDb: Float)
    external fun setMBDynamicsBandKnee(band: Int, kneeDb: Float)
    external fun setMBDynamicsBandBypass(band: Int, bypass: Boolean)
    external fun setMBDynamicsBandSolo(band: Int, solo: Boolean)
    external fun setMBDynamicsBandMute(band: Int, mute: Boolean)
    external fun setMBDynamicsAutoMakeup(band: Int, enabled: Boolean)
    external fun setMBDynamicsPhaseMode(mode: Int)
    external fun setMBDynamicsLookahead(ms: Float, enabled: Boolean)
    external fun setMBDynamicsStereoLink(link: Float)
    external fun getMBDynamicsGainReduction(band: Int): Float
    external fun getMBDynamicsTelemetry(outTelemetry: FloatArray)

    // Transient Stereo Enhancer
    external fun setTSEBypass(bypass: Boolean)
    external fun setTSELowMidFreq(freq: Float)
    external fun setTSEMidHighFreq(freq: Float)
    external fun setTSECrossoverSlope(slope: Int)
    external fun setTSESensitivity(sens: Float)
    external fun setTSEThreshold(thresh: Float)
    external fun setTSETransientDecay(ms: Float)
    external fun setTSEBandWidth(band: Int, width: Float)
    external fun setTSEGlobalWidth(width: Float)
    external fun setTSEPhaseSafetyThreshold(thresh: Float)
    external fun setTSEPhaseSafetyEnabled(enabled: Boolean)
    external fun setTSEBlend(blend: Float)
    external fun getTSEPhaseCorrelation(): Float
    external fun getTSETelemetry(outTelemetry: FloatArray)

    // Multi-track Mixer
    external fun getTrackCount(): Int
    external fun addTrack(name: String): Int
    external fun removeTrack(index: Int)
    external fun clearTracks()
    external fun loadTrackAudioFile(index: Int, path: String): Boolean
    external fun setTrackVolume(index: Int, volume: Float)
    external fun setTrackPan(index: Int, pan: Float)
    external fun setTrackMute(index: Int, mute: Boolean)
    external fun setTrackSolo(index: Int, solo: Boolean)
    external fun setTrackPosition(index: Int, progress: Float)
    external fun getTrackPosition(index: Int): Float
    external fun setTrackLoop(index: Int, loop: Boolean)
    external fun getTrackPeaks(index: Int): FloatArray
    external fun getTrackPeaksInto(index: Int, outPeaks: FloatArray): Boolean
    external fun getTrackWaveform(index: Int, numPoints: Int): FloatArray
    external fun getTrackWaveformDetail(index: Int, numPoints: Int): FloatArray
    external fun getTrackRgbWaveformWindowInto(index: Int, startRatio: Float, endRatio: Float, outData: FloatArray, numBuckets: Int): Int
    external fun getTrackOscilloscopeWindowInto(index: Int, centerRatio: Float, windowSamples: Int, outData: FloatArray): Int
    external fun getTotalDurationSeconds(): Float
    external fun getTotalAudioFrames(): Long

    // Smart Sidechain Matrix
    external fun setSidechainConfig(
        moduleId: Int, enabled: Boolean, sourceTrack: Int, mode: Int,
        thresholdDb: Float, amount: Float, ratio: Float,
        attackMs: Float, releaseMs: Float,
        lowCrossover: Float, highCrossover: Float, targetBand: Int,
        spectralSensitivity: Float, spectralSharpness: Float, listen: Boolean
    )
    external fun setSidechainEnabled(moduleId: Int, enabled: Boolean)
    external fun setSidechainSource(moduleId: Int, sourceTrack: Int)
    external fun setSidechainMode(moduleId: Int, mode: Int)
    external fun setSidechainThreshold(moduleId: Int, threshDb: Float)
    external fun setSidechainAmount(moduleId: Int, amount: Float)
    external fun setSidechainRatio(moduleId: Int, ratio: Float)
    external fun setSidechainAttack(moduleId: Int, attackMs: Float)
    external fun setSidechainRelease(moduleId: Int, releaseMs: Float)
    external fun setSidechainCrossovers(moduleId: Int, lowCross: Float, highCross: Float)
    external fun setSidechainTargetBand(moduleId: Int, targetBand: Int)
    external fun setSidechainSpectralParams(moduleId: Int, sens: Float, sharpness: Float)
    external fun setSidechainListen(moduleId: Int, listen: Boolean)
    external fun getSidechainTelemetry(moduleId: Int, outTelemetry: FloatArray): Boolean
    external fun syncTrackDspChain(trackIndex: Int, moduleIds: IntArray, bypassStates: BooleanArray, occurrenceIndices: IntArray)
    external fun setUltimateCompParam(id: Int, value: Float)
    external fun getUltimateCompMetrics(outMetrics: FloatArray)

    // Montarbo DSP Pro / Multiband DSP Processor
    external fun setMultibandBypass(bypass: Boolean)
    external fun setMultibandCrossover(lowMidHz: Float, midHighHz: Float)
    external fun setMultibandCrossoverMode(mode: Int)
    external fun setMultibandLookahead(lookaheadMs: Float)
    external fun setMultibandBandParams(
        band: Int,
        satIntensity: Float,
        granularAmount: Float,
        crunchDrive: Float,
        mix: Float,
        bypass: Boolean
    )
    external fun setMultibandBandFull(
        band: Int,
        satType: Int,
        drive: Float,
        threshDb: Float,
        ratio: Float,
        attackMs: Float,
        releaseMs: Float,
        mix: Float,
        bypass: Boolean,
        mute: Boolean,
        solo: Boolean
    )
    external fun setMultibandBandTape(band: Int, tapeColor: Float, reelSpeed: Int)
    external fun getMultibandTelemetry(outTelemetry: FloatArray)
    external fun setMultibandLimiterParams(ceilingDb: Float, releaseMs: Float, enabled: Boolean)
    external fun setMultibandMasterMix(mix: Float)

    // IR Convolver (Impulse Response Convolver)
    external fun setIrConvolverBypass(bypass: Boolean)
    external fun setIrConvolverGain(gainDb: Float)
    external fun setIrConvolverNormalize(normalize: Boolean)
    external fun setIrConvolverMinPhase(minPhase: Boolean)
    external fun setIrConvolverChannelDelay(delayLMs: Float, delayRMs: Float)
    external fun setIrConvolverMode(mode: Int) // 0=Mono, 1=Stereo, 2=True Stereo
    external fun resetIrConvolverOriginalMode()
    external fun loadIrFromFile(path: String): Boolean
    external fun loadTrueStereoIrFromFiles(path1: String, path2: String): Boolean
    external fun loadIrFromBuffer(
        samplesL: FloatArray,
        samplesR: FloatArray?,
        samplesRL: FloatArray?,
        samplesRR: FloatArray?,
        length: Int,
        sampleRate: Int,
        channels: Int,
        isTrueStereo: Boolean,
        name: String
    ): Boolean
    external fun getIrWaveformData(outMinPeaks: FloatArray, outMaxPeaks: FloatArray, numPoints: Int): Int
    external fun getIrTelemetry(outTelemetry: FloatArray)
    external fun getIrAcousticEqCurve(outCurve: FloatArray, numBins: Int): Int
    external fun getIrLoadedName(): String
    external fun setIrConvolverOptimizationMode(mode: Int) // 0=Original, 1=Reduce, 2=Minimum Phase
    external fun setIrConvolverAdvancedWaveConfig(
        gainTrimDb: Float,
        highPassFreq: Float,
        lowPassFreq: Float,
        invertPhase: Boolean,
        timeTaperMs: Float,
        maxTailMs: Float
    )
    // NonLinearIRConvolver (Harmonic Saturation Waveshaper & Unified .IRS / .WAV)
    external fun setIrConvolverSaturationDrive(drive: Float)
    external fun getIrConvolverSaturationDrive(): Float
    external fun setIrConvolverDryWetMix(mix: Float)
    external fun getIrConvolverDryWetMix(): Float
    external fun loadNonLinearIrFile(path: String): Boolean

    // ==========================================
    // PRISMATIC SPECTRAL DYNAMICS NATIVE BINDINGS
    // ==========================================
    external fun setPrismaticBypass(bypass: Boolean)
    external fun setPrismaticCrossovers(lowMidHz: Float, midHighHz: Float)
    external fun setPrismaticBandParams(
        bandIdx: Int,
        thresh: Float,
        ratio: Float,
        attackMs: Float,
        releaseMs: Float,
        expandRatio: Float,
        limitThresh: Float
    )
    external fun setPrismaticMix(mix: Float)
    external fun setPrismaticOutputGain(gainDb: Float)
    external fun triggerPrismaticCapture()
    external fun resetPrismaticTarget()
    external fun getPrismaticSpectrumData(
        outCurrentMag: FloatArray,
        outTargetProfile: FloatArray,
        outGainCurve: FloatArray
    )
    external fun getPrismaticTelemetry(outTelemetry: FloatArray)
    external fun setPrismaticGlobalParams(
        thresholdDb: Float,
        ratio: Float,
        attackMs: Float,
        releaseMs: Float,
        kneeDb: Float,
        dryWet: Float,
        limiterDb: Float,
        limiterOn: Boolean,
        outGainDb: Float,
        lfTiming: Float,
        hfTiming: Float,
        mode: Int,
        sidechainMode: Int
    )
    external fun setPrismaticBandFilter(
        bandIdx: Int,
        freqHz: Float,
        threshOffsetDb: Float,
        qFactor: Float,
        active: Boolean
    )
    external fun setPrismaticZeroLatency(zeroLatency: Boolean)
    external fun setPrismaticTargetProfile(targetBins: FloatArray)
    external fun setPrismaticContinuousCapture(active: Boolean)
    external fun setPrismaticFFTResolution(windowSize: Int)
    external fun setPrismaticOversampleFactor(factor: Int)

    // ========================================================================
    // NEURAL TRANSIENT TEXTURE - AI Spectral Transient Intelligence
    // ========================================================================
    external fun setNeuralTransientBypass(bypass: Boolean)
    external fun setNeuralTransientGains(inGain: Float, outGain: Float)
    external fun setNeuralTransientLookahead(ms: Float, fftSize: Int)
    external fun setNeuralTransientSensitivity(sens: Float)
    external fun setNeuralTransientSpectralTarget(lowHz: Float, highHz: Float, enabled: Boolean)
    external fun setNeuralTransientSoftMode(enabled: Boolean, amount: Float)
    external fun setNeuralTransientPunchMode(enabled: Boolean, amount: Float)
    external fun setNeuralTransientTextureMode(enabled: Boolean, amount: Float, density: Float, character: Float)
    external fun setNeuralTransientSaturateMode(enabled: Boolean, model: Int, drive: Float, mix: Float)
    external fun setNeuralTransientLimiter(enabled: Boolean)
    external fun setNeuralTransientForceTestMode(enabled: Boolean)
    external fun setNeuralTransientDeltaMode(enabled: Boolean)
    external fun setNeuralTransientWetMix(mix: Float)
    external fun setNeuralTransientOversampling(factor: Int)

    // JNI Bridge mapping full UI knobs to NeuralTransientTexture Configuration Struct
    external fun setNeuralTransientConfig(
        bypass: Boolean, inGain: Float, outGain: Float,
        lookaheadMs: Float, fftSize: Int, sensitivity: Float,
        targetLow: Float, targetHigh: Float, targetEnabled: Boolean,
        softEnabled: Boolean, softAmount: Float,
        punchEnabled: Boolean, punchAmount: Float,
        textureEnabled: Boolean, textureAmount: Float, textureDensity: Float, textureCharacter: Float,
        satEnabled: Boolean, satModel: Int, satDrive: Float, satMix: Float,
        limiter: Boolean, forceTest: Boolean, wetMix: Float, oversample: Int,
        deltaMode: Boolean = false
    )
    external fun setNeuralTransientConfigArray(configArray: FloatArray)

    external fun getNeuralTransientTelemetry(outTelemetry: FloatArray)
    external fun getNeuralTransientSpectrum(outSpectrum: FloatArray)

    // ========================================================================
    // SPIFF TEXTURE - SPECTRAL TRANSIENT PROCESSOR
    // ========================================================================
    external fun setSpiffTextureBypass(bypass: Boolean)
    external fun setSpiffTextureModoProcessamento(modo: Int) // 0=REALTIME, 1=OFFLINE_RENDER
    external fun setSpiffTextureModoOperacao(modo: Int) // 0=BOOST, 1=CUT
    external fun setSpiffTextureModoAudicao(modo: Int) // 0=NORMAL, 1=DELTA
    external fun setSpiffTextureLookahead(amostras: Int)
    external fun setSpiffTextureProfundidade(profundidade: Float)
    external fun setSpiffTextureSensibilidade(sensibilidade: Float)
    external fun setSpiffTextureAtaqueDecaimento(ataqueDecaimento: Float)
    external fun setSpiffTextureModoSmart(ativo: Boolean)
    external fun setSpiffTextureFrequencyCut(lowHz: Float, highHz: Float)
    external fun getSpiffTextureTelemetry(outTelemetry: FloatArray)
    external fun getSpiffTextureCurve(outCurve: FloatArray)

    // ========================================================================
    // VULF COMPRESSOR - (GOODHERTZ & SP-303 VINYL SIM DSP)
    // ========================================================================
    external fun setVulfCompressorBypass(bypass: Boolean)
    external fun setVulfCompressorComp(comp: Float)
    external fun setVulfCompressorSpeed(speed: Float)
    external fun setVulfCompressorMix(mix: Float)
    external fun setVulfCompressorCrunch(crunch: Float)
    external fun setVulfCompressorWow(wow: Float)
    external fun setVulfCompressorFlutter(flutter: Float)
    external fun setVulfCompressorNoise(noise: Float)
    external fun setVulfCompressorNoiseMode(mode: Int) // 0=Cassette, 1=Vinyl, 2=Digital
    external fun setVulfCompressorNoiseDuck(duck: Float)
    external fun setVulfCompressorLoss(loss: Float)
    external fun setVulfCompressorHighCut(hz: Float)
    external fun setVulfCompressorLowCut(hz: Float)
    external fun setVulfCompressorSidechainHpf(hz: Float)
    external fun setVulfCompressorStereoLink(link: Float)
    external fun setVulfCompressorOutGainDb(gainDb: Float)
    external fun setVulfCompressorOversampling(factor: Int)
    external fun setVulfCompressorAnalogWarmth(warmth: Float)
    external fun setVulfCompressorAllParams(
        comp: Float,
        speed: Float,
        mix: Float,
        crunch: Float,
        wow: Float,
        flutter: Float,
        noise: Float,
        noiseMode: Int,
        noiseDuck: Float,
        loss: Float,
        highCut: Float,
        lowCut: Float,
        sidechainHpf: Float,
        stereoLink: Float,
        outGainDb: Float,
        oversampling: Int,
        analogWarmth: Float
    )
    external fun getVulfCompressorTelemetry(outTelemetry: FloatArray)
    external fun getVulfCompressorCurve(outCurve: FloatArray)

    // ========================================================================
    // CPU CORE PINNING & REAL-TIME PRIORITY (ARM / Snapdragon Mobile Optimization)
    // ========================================================================
    external fun setCpuPinningMode(mode: Int, manualCore: Int = -1)
    external fun getCpuPinningMode(): Int
    external fun getPinnedCpuCore(): Int
    external fun getCurrentCpuCore(): Int
    external fun isRealtimePriorityActive(): Boolean
    external fun getCpuTelemetry(outTelemetry: FloatArray)
    external fun getCpuCoreCount(): Int
    external fun getCpuCoreFreq(coreIndex: Int): Int

    // ========================================================================
    // ALIGN (Stereo Phase Coherence & Alignment DSP)
    // ========================================================================
    external fun setAlignBypass(bypass: Boolean)
    external fun setAlignSmartMode(enabled: Boolean)
    external fun triggerAlignAutoAnalyze()
    external fun setAlignBandParams(band: Int, phaseShiftDeg: Float, delayMs: Float, stereoPreserve: Float, bypass: Boolean)
    external fun setAlignGlobalParams(autoAmount: Float, monoLock: Boolean, outGainDb: Float, blend: Float)
    external fun getAlignTelemetry(outTelemetry: FloatArray)
    external fun getAlignGoniometer(outPoints: FloatArray)

    // ========================================================================
    // TONAL BALANCE X (Mastering Reference Analyzer - Read-Only)
    // ========================================================================
    external fun getTonalBalanceData(
        outCurrentCurve: FloatArray,
        outTargetCurve: FloatArray,
        outUpperTol: FloatArray,
        outLowerTol: FloatArray,
        outDeviation: FloatArray,
        outBandData: FloatArray,
        outPhaseData: FloatArray
    ): Boolean
    external fun setTonalBalanceTarget(targetName: String)
    external fun getTonalBalanceTargetName(): String
    external fun getTonalBalanceTargets(): Array<String>
    external fun importTonalBalanceReference(filePath: String, profileName: String): Boolean
    external fun deleteTonalBalanceReference(profileName: String): Boolean

    // ========================================================================
    // OTT MULTIBAND DYNAMICS PROCESSOR
    // ========================================================================
    external fun setOttBypass(bypass: Boolean)
    external fun setOttGlobal(depth: Float, timeScale: Float, inGainDb: Float, outGainDb: Float)
    external fun setOttBand(band: Int, upward: Float, downward: Float, gainDb: Float, thresholdDb: Float)
    external fun setOttCrossovers(lowMidHz: Float, midHighHz: Float)
    external fun getOttTelemetry(): FloatArray

    // ========================================================================
    // TRYCOMPRESS (Vintage Tube Compressor & Saturator)
    // ========================================================================
    external fun setTryCompressBypass(bypass: Boolean)
    external fun setTryCompressGr(gr: Float)
    external fun setTryCompressRecovery(recoveryMs: Float)
    external fun setTryCompressRecAuto(recAuto: Boolean)
    external fun setTryCompressMix(mix: Float)
    external fun setTryCompressOutDb(outDb: Float)
    external fun setTryCompressDetector(detector: Int) // 0=PEAK, 1=RMS
    external fun setTryCompressVoicing(voicing: Int) // 0=A, 1=B, 2=C, 3=RADIO
    external fun setTryCompressAllParams(
        gr: Float,
        recoveryMs: Float,
        recAuto: Boolean,
        mix: Float,
        outDb: Float,
        detector: Int,
        voicing: Int
    )
    external fun getTryCompressTelemetry(outTelemetry: FloatArray)

    // ========================================================================
    // PER-INSTANCE DSP DISPATCH (Multi-Instance Signal Chain Isolation)
    // ========================================================================
    external fun setTSEInstanceParams(
        occurrenceIndex: Int,
        bypass: Boolean, lowMidFreq: Float, midHighFreq: Float, slope: Int,
        sensitivity: Float, threshold: Float, decayMs: Float,
        widthLow: Float, widthMid: Float, widthHigh: Float,
        phaseThresh: Float, phaseEnabled: Boolean, blend: Float
    )
    external fun setTsInstanceBandParams(
        occurrenceIndex: Int,
        band: Int, thresh: Float, drive: Float, mix: Float, satType: Int, delta: Boolean
    )
    external fun setTryCompressInstanceAllParams(
        occurrenceIndex: Int,
        bypass: Boolean,
        gr: Float, recoveryMs: Float, recAuto: Boolean,
        mix: Float, outDb: Float, detector: Int, voicing: Int
    )
    external fun setModuleInstanceBypass(pluginType: Int, occurrenceIndex: Int, bypass: Boolean)

    // ========================================================================
    // SMART COMP (100% Automatic Musical Compressor)
    // ========================================================================
    external fun setSmartCompBypass(bypass: Boolean)
    external fun setSmartCompParams(
        amount: Float,
        drive: Float,
        mix: Float,
        hpf: Float,
        lpf: Float,
        focusFreq: Float,
        focusGain: Float,
        mode: Int
    )
    external fun getSmartCompTelemetry(outTelemetry: FloatArray)
    external fun setSmartCompInstanceParams(
        occurrenceIndex: Int,
        bypass: Boolean,
        amount: Float,
        drive: Float,
        mix: Float,
        hpf: Float,
        lpf: Float,
        focusFreq: Float,
        focusGain: Float,
        mode: Int
    )

    // ========================================================================
    // BLOM DYNAMICS (Automatic Upward Expander & Transient Shaper)
    // ========================================================================
    external fun setBlomDynamicsBypass(bypass: Boolean)
    external fun setBlomDynamicsParams(
        amount: Float,
        punch: Float,
        body: Float,
        air: Float,
        mix: Float
    )
    external fun getBlomDynamicsTelemetry(outTelemetry: FloatArray)
    external fun setBlomDynamicsInstanceParams(
        occurrenceIndex: Int,
        bypass: Boolean,
        amount: Float,
        punch: Float,
        body: Float,
        air: Float,
        mix: Float
    )

    // ========================================================================
    // TONAL BALANCE VISUALIZER (C++ Real-Time FFT Analyzer with Inertia & Targets)
    // ========================================================================
    external fun getTonalBalanceVisualizerData(
        outCurrentSpectrum: FloatArray,
        outSmoothedSpectrum: FloatArray,
        outTargetLower: FloatArray,
        outTargetUpper: FloatArray
    ): Boolean
    external fun setTonalBalanceVisualizerProfile(profileName: String): Boolean
    external fun setTonalBalanceVisualizerSmoothing(alpha: Float)
    external fun notifyTonalBalanceVisualizerEqChange(deltaGainDb: Float)

    // ========================================================================
    // ADP ADAPTIVE EQ X (Module ID: 24)
    // ========================================================================
    external fun setAdaptiveEqBypass(bypass: Boolean)
    external fun setAdaptiveEqPreset(presetId: Int)
    external fun setAdaptiveEqParams(
        recover: Float,
        tame: Float,
        bias: Float,
        brighten: Float,
        hpfFreq: Float,
        lpfFreq: Float
    )
    external fun setAdaptiveEqManualBrush(centerBand: Int, deltaDb: Float)
    external fun setAdaptiveEqManualOffsets(offsets: FloatArray)
    external fun resetAdaptiveEqManualOffsets()
    external fun getAdaptiveEqVisualizer(
        outTargetDb: FloatArray,
        outDynamicGainDb: FloatArray,
        outInputDb: FloatArray
    ): Int
    external fun getAdaptiveEqManualOffsets(outOffsets: FloatArray)
    external fun setAdaptiveEqExtendedParams(
        msEnabled: Boolean,
        sideWidth: Float,
        sideTameFactor: Float,
        calibrationId: Int,
        calibrationMix: Float,
        limiterEnabled: Boolean,
        ceilingDb: Float,
        limiterReleaseMs: Float
    )
    external fun getAdaptiveEqLimiterGrDb(): Float
    external fun setAdaptiveEqStereoLabParams(
        stereoMode: Int,
        spreadProfile: Int,
        monoCompatEnabled: Boolean
    )
    external fun getAdaptiveEqStereoTelemetry(outTelemetry: FloatArray)
    external fun analyzeAdaptiveEqReferencePcm(
        monoSamples: FloatArray,
        numFrames: Int,
        sampleRate: Int
    ): Boolean
    external fun analyzeAdaptiveEqReferenceFile(filePath: String): Boolean
    external fun setAdaptiveEqReferenceCurve(targetDb32: FloatArray)
    external fun getAdaptiveEqReferenceCurve(outTargetDb32: FloatArray)

    // ========================================================================
    // PUNCHER ONE (Module ID: 25 - Zero-Latency 4-Band Transient Shaper)
    // ========================================================================
    external fun setPuncherOneBypass(bypass: Boolean)
    external fun setPuncherOneParams(
        punch: Float,
        bias: Float,
        curveIndex: Int,
        clipperEnabled: Boolean
    )
    external fun setPuncherOneFilter(filterMode: Int, isolate: Boolean)
    external fun getPuncherOneTelemetry(outTelemetry: FloatArray)

    // ========================================================================
    // INTENSIFY (Module ID: 26 - Real-Time Density, Clarity & Loudness Engine)
    // ========================================================================
    external fun setIntensifyBypass(bypass: Boolean)
    external fun setIntensifyParams(
        intensity: Float,
        bias: Float,
        detailMix: Float,
        drive: Float,
        satMode: Int,
        dynPreserve: Float,
        ceilingDb: Float
    )
    external fun getIntensifyTelemetry(outTelemetry: FloatArray)

    // ========================================================================
    // PERFECT ENDS (Module ID: 27 - Hi-Hat Band Mastering Processor)
    // ========================================================================
    external fun setPerfectEndsBypass(bypass: Boolean)
    external fun setPerfectEndsParams(
        mode: Int,
        hatLowHz: Float,
        hatHighHz: Float,
        softness: Float,
        stereoWidth: Float,
        mix: Float
    )
    external fun getPerfectEndsTelemetry(outTelemetry: FloatArray)
}


