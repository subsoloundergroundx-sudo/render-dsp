package com.example.preset

object FactoryPresets {

    val CHAIN_DSP_PRO = MasteringPreset(
        id = -10,
        name = "Chain DSP Pro",
        category = "Pro Mastering",
        description = "Calibrated process order: EQ -> Compressor -> Saturation -> Clipper -> Stereo with harmonic drive and precision peak control.",
        isFactory = true,
        chainOrder = listOf(0, 1, 4, 2, 6),
        eq = EqPreset(
            bypass = false,
            mode = 1,
            activeChannel = 0,
            leftOrMidGains = listOf(0.48f, 0.50f, 0.52f, 0.55f, 0.62f),
            rightOrSideGains = listOf(0.40f, 0.48f, 0.50f, 0.58f, 0.68f)
        ),
        comp = CompPreset(
            bypass = false,
            threshold = -14.0f,
            ratio = 2.0f,
            attack = 30.0f,
            release = 120.0f,
            makeup = 1.5f
        ),
        clipper = ClipperPreset(
            bypass = false,
            shape = 1, // Soft
            inputGain = 0.50f,
            threshold = 0.95f,
            softness = 0.15f,
            outputGain = 0.50f
        ),
        inflator = InflatorPreset(
            bypass = false,
            drive = 25f,
            curve = 45f,
            mix = 100f,
            autoGain = true,
            oversampling = 8
        ),
        imager = StereoImagerPreset(
            bypass = false,
            freqLowMid = 0.20f,
            freqMidHigh = 0.60f,
            widths = listOf(0.20f, 1.0f, 1.15f),
            monomaker = 120.0f
        )
    )

    val EDM_MASTER = MasteringPreset(
        id = -1,
        name = "Pumping EDM & Club",
        category = "Electronic / EDM",
        description = "Aggressive low-end punch, smile curve EQ, fast glued compression, and hard-clipped transient peaks for maximum loudness.",
        isFactory = true,
        eq = EqPreset(
            bypass = false,
            mode = 1, // Mid/Side
            activeChannel = 0,
            leftOrMidGains = listOf(0.70f, 0.45f, 0.42f, 0.60f, 0.78f),
            rightOrSideGains = listOf(0.35f, 0.45f, 0.50f, 0.65f, 0.82f)
        ),
        comp = CompPreset(
            bypass = false,
            threshold = 0.38f,
            ratio = 0.75f,
            attack = 0.08f,
            release = 0.22f,
            makeup = 0.60f
        ),
        clipper = ClipperPreset(
            bypass = false,
            shape = 0, // Hard
            inputGain = 0.70f,
            threshold = 0.82f,
            softness = 0.12f,
            outputGain = 0.50f
        ),
        inflator = InflatorPreset(
            bypass = false,
            drive = 42f,
            curve = 28f,
            mix = 100f,
            autoGain = true,
            oversampling = 2
        ),
        transientShaper = TransientShaperPreset(
            bypass = false,
            freqLowMid = 220f,
            freqMidHigh = 3200f,
            thresholds = listOf(0.25f, 0.15f, 0.18f),
            drives = listOf(3.5f, 1.2f, 2.0f),
            mixes = listOf(100f, 90f, 95f),
            satTypes = listOf(0, 1, 1),
            deltas = listOf(false, false, false)
        ),
        imager = StereoImagerPreset(
            bypass = false,
            freqLowMid = 0.25f,
            freqMidHigh = 0.65f,
            widths = listOf(0.15f, 0.55f, 0.78f), // Mono low, wide highs
            monomaker = 120.0f
        ),
        fftx = FftXPreset(
            bypass = false,
            intensity = 0.35f,
            oversampling = 1,
            lowFreq = 2500f,
            highFreq = 8500f,
            sharpness = 1.2f,
            lookaheadMs = 10f
        )
    )

    val WARM_VINTAGE = MasteringPreset(
        id = -2,
        name = "Warm Vintage Tape & Tube",
        category = "Analog / Vintage",
        description = "Lush harmonic saturation, gentle slow-opto compression, smooth high roll-off, and asymmetrical analog soft-clipping.",
        isFactory = true,
        eq = EqPreset(
            bypass = false,
            mode = 1,
            activeChannel = 0,
            leftOrMidGains = listOf(0.58f, 0.62f, 0.64f, 0.50f, 0.42f),
            rightOrSideGains = listOf(0.52f, 0.55f, 0.58f, 0.48f, 0.40f)
        ),
        comp = CompPreset(
            bypass = false,
            threshold = 0.58f,
            ratio = 0.32f,
            attack = 0.65f,
            release = 0.75f,
            makeup = 0.54f
        ),
        clipper = ClipperPreset(
            bypass = false,
            shape = 2, // Asym
            inputGain = 0.52f,
            threshold = 0.88f,
            softness = 0.75f,
            outputGain = 0.50f
        ),
        inflator = InflatorPreset(
            bypass = false,
            drive = 32f,
            curve = 45f,
            mix = 100f,
            autoGain = true,
            oversampling = 2
        ),
        transientShaper = TransientShaperPreset(
            bypass = false,
            freqLowMid = 280f,
            freqMidHigh = 2800f,
            thresholds = listOf(0.12f, 0.10f, 0.08f),
            drives = listOf(1.5f, 2.8f, 1.0f),
            mixes = listOf(85f, 95f, 80f),
            satTypes = listOf(2, 2, 2),
            deltas = listOf(false, false, false)
        ),
        imager = StereoImagerPreset(
            bypass = false,
            freqLowMid = 0.30f,
            freqMidHigh = 0.60f,
            widths = listOf(0.20f, 0.48f, 0.58f),
            monomaker = 140.0f
        ),
        fftx = FftXPreset(
            bypass = false,
            intensity = 0.20f,
            oversampling = 1,
            lowFreq = 3000f,
            highFreq = 12000f,
            sharpness = 0.9f,
            lookaheadMs = 10f
        )
    )

    val CRYSTAL_POP = MasteringPreset(
        id = -3,
        name = "Crystal Pop & Vocal Polish",
        category = "Modern Pop / Vocal",
        description = "Silky air frequencies, ultra-transparent dynamic control, refined stereo wideness, and intelligent resonance suppression.",
        isFactory = true,
        eq = EqPreset(
            bypass = false,
            mode = 1,
            activeChannel = 0,
            leftOrMidGains = listOf(0.52f, 0.48f, 0.52f, 0.58f, 0.68f),
            rightOrSideGains = listOf(0.40f, 0.48f, 0.54f, 0.62f, 0.72f)
        ),
        comp = CompPreset(
            bypass = false,
            threshold = 0.66f,
            ratio = 0.24f,
            attack = 0.35f,
            release = 0.45f,
            makeup = 0.52f
        ),
        clipper = ClipperPreset(
            bypass = false,
            shape = 1, // Soft
            inputGain = 0.50f,
            threshold = 0.94f,
            softness = 0.45f,
            outputGain = 0.50f
        ),
        inflator = InflatorPreset(
            bypass = false,
            drive = 18f,
            curve = -8f,
            mix = 100f,
            autoGain = true,
            oversampling = 2
        ),
        transientShaper = TransientShaperPreset(
            bypass = false,
            freqLowMid = 250f,
            freqMidHigh = 3500f,
            thresholds = listOf(0.10f, 0.12f, 0.20f),
            drives = listOf(0.5f, 1.2f, 2.5f),
            mixes = listOf(80f, 90f, 100f),
            satTypes = listOf(1, 0, 1),
            deltas = listOf(false, false, false)
        ),
        imager = StereoImagerPreset(
            bypass = false,
            freqLowMid = 0.28f,
            freqMidHigh = 0.62f,
            widths = listOf(0.10f, 0.52f, 0.68f),
            monomaker = 100.0f
        ),
        fftx = FftXPreset(
            bypass = false,
            intensity = 0.45f,
            oversampling = 1,
            lowFreq = 2000f,
            highFreq = 7000f,
            sharpness = 1.4f,
            lookaheadMs = 10f
        )
    )

    val MODERN_ROCK_METAL = MasteringPreset(
        id = -4,
        name = "Loud & Heavy Modern Rock",
        category = "Rock / Metal",
        description = "Crisp aggressive guitars, heavy kick/bass control, controlled mid-side punch, and firm peak limiting.",
        isFactory = true,
        eq = EqPreset(
            bypass = false,
            mode = 1,
            activeChannel = 0,
            leftOrMidGains = listOf(0.65f, 0.42f, 0.56f, 0.62f, 0.70f),
            rightOrSideGains = listOf(0.30f, 0.45f, 0.60f, 0.68f, 0.72f)
        ),
        comp = CompPreset(
            bypass = false,
            threshold = 0.45f,
            ratio = 0.60f,
            attack = 0.15f,
            release = 0.28f,
            makeup = 0.58f
        ),
        clipper = ClipperPreset(
            bypass = false,
            shape = 3, // Oversampled Soft
            inputGain = 0.65f,
            threshold = 0.85f,
            softness = 0.25f,
            outputGain = 0.50f
        ),
        inflator = InflatorPreset(
            bypass = false,
            drive = 35f,
            curve = 15f,
            mix = 100f,
            autoGain = true,
            oversampling = 2
        ),
        transientShaper = TransientShaperPreset(
            bypass = false,
            freqLowMid = 200f,
            freqMidHigh = 2600f,
            thresholds = listOf(0.22f, 0.20f, 0.15f),
            drives = listOf(3.0f, 2.5f, 2.0f),
            mixes = listOf(95f, 100f, 90f),
            satTypes = listOf(0, 0, 1),
            deltas = listOf(false, false, false)
        ),
        imager = StereoImagerPreset(
            bypass = false,
            freqLowMid = 0.22f,
            freqMidHigh = 0.58f,
            widths = listOf(0.05f, 0.50f, 0.72f),
            monomaker = 160.0f
        ),
        fftx = FftXPreset(
            bypass = false,
            intensity = 0.38f,
            oversampling = 1,
            lowFreq = 3200f,
            highFreq = 6500f,
            sharpness = 1.3f,
            lookaheadMs = 10f
        )
    )

    val LO_FI_WARMTH = MasteringPreset(
        id = -5,
        name = "Lo-Fi Cassette & Beat Warmth",
        category = "Lo-Fi / Chillhop",
        description = "Bandpassed vintage warmth, analog flutter character, soft-clipped bass saturation, and nostalgic vibe.",
        isFactory = true,
        eq = EqPreset(
            bypass = false,
            mode = 0,
            activeChannel = 0,
            leftOrMidGains = listOf(0.25f, 0.62f, 0.68f, 0.38f, 0.18f),
            rightOrSideGains = listOf(0.25f, 0.62f, 0.68f, 0.38f, 0.18f)
        ),
        comp = CompPreset(
            bypass = false,
            threshold = 0.32f,
            ratio = 0.85f,
            attack = 0.05f,
            release = 0.18f,
            makeup = 0.66f
        ),
        clipper = ClipperPreset(
            bypass = false,
            shape = 1, // Soft
            inputGain = 0.78f,
            threshold = 0.65f,
            softness = 0.95f,
            outputGain = 0.50f
        ),
        inflator = InflatorPreset(
            bypass = false,
            drive = 55f,
            curve = 48f,
            mix = 100f,
            autoGain = true,
            oversampling = 1
        ),
        transientShaper = TransientShaperPreset(
            bypass = false,
            freqLowMid = 300f,
            freqMidHigh = 2200f,
            thresholds = listOf(0.08f, 0.12f, 0.05f),
            drives = listOf(2.2f, 3.8f, 0.5f),
            mixes = listOf(80f, 100f, 60f),
            satTypes = listOf(2, 2, 2),
            deltas = listOf(false, false, false)
        ),
        imager = StereoImagerPreset(
            bypass = false,
            freqLowMid = 0.35f,
            freqMidHigh = 0.55f,
            widths = listOf(0.10f, 0.40f, 0.45f),
            monomaker = 200.0f
        ),
        fftx = FftXPreset(
            bypass = true,
            intensity = 0.0f,
            oversampling = 1,
            lowFreq = 20f,
            highFreq = 20000f,
            sharpness = 1.0f,
            lookaheadMs = 10f
        )
    )

    val CINEMATIC_AMBIENT = MasteringPreset(
        id = -6,
        name = "Wide Cinematic & Ambient",
        category = "Cinematic / Ambient",
        description = "Spacious stereophonic field, deep sub-rumble clarity, pristine high end, and expansive depth.",
        isFactory = true,
        eq = EqPreset(
            bypass = false,
            mode = 1,
            activeChannel = 0,
            leftOrMidGains = listOf(0.60f, 0.48f, 0.45f, 0.55f, 0.72f),
            rightOrSideGains = listOf(0.42f, 0.52f, 0.60f, 0.75f, 0.88f)
        ),
        comp = CompPreset(
            bypass = false,
            threshold = 0.72f,
            ratio = 0.20f,
            attack = 0.50f,
            release = 0.80f,
            makeup = 0.52f
        ),
        clipper = ClipperPreset(
            bypass = false,
            shape = 1,
            inputGain = 0.48f,
            threshold = 0.95f,
            softness = 0.50f,
            outputGain = 0.50f
        ),
        inflator = InflatorPreset(
            bypass = false,
            drive = 20f,
            curve = 10f,
            mix = 90f,
            autoGain = true,
            oversampling = 2
        ),
        transientShaper = TransientShaperPreset(
            bypass = false,
            freqLowMid = 180f,
            freqMidHigh = 3000f,
            thresholds = listOf(0.08f, 0.10f, 0.15f),
            drives = listOf(1.0f, 1.0f, 2.2f),
            mixes = listOf(70f, 85f, 100f),
            satTypes = listOf(1, 1, 1),
            deltas = listOf(false, false, false)
        ),
        imager = StereoImagerPreset(
            bypass = false,
            freqLowMid = 0.20f,
            freqMidHigh = 0.65f,
            widths = listOf(0.20f, 0.65f, 0.85f),
            monomaker = 80.0f
        ),
        fftx = FftXPreset(
            bypass = false,
            intensity = 0.25f,
            oversampling = 1,
            lowFreq = 2200f,
            highFreq = 8000f,
            sharpness = 1.0f,
            lookaheadMs = 10f
        )
    )

    val CLEAN_FLAT = MasteringPreset(
        id = -7,
        name = "Clean & Transparent Baseline",
        category = "Utility / Default",
        description = "Neutral flat baseline with transparent mastering modules active for starting custom DSP chains.",
        isFactory = true,
        eq = EqPreset(
            bypass = false,
            mode = 1,
            activeChannel = 0,
            leftOrMidGains = listOf(0.50f, 0.50f, 0.50f, 0.50f, 0.50f),
            rightOrSideGains = listOf(0.50f, 0.50f, 0.50f, 0.50f, 0.50f)
        ),
        comp = CompPreset(
            bypass = false,
            threshold = 0.60f,
            ratio = 0.25f,
            attack = 0.25f,
            release = 0.35f,
            makeup = 0.50f
        ),
        clipper = ClipperPreset(
            bypass = false,
            shape = 1,
            inputGain = 0.50f,
            threshold = 0.90f,
            softness = 0.30f,
            outputGain = 0.50f
        ),
        inflator = InflatorPreset(
            bypass = false,
            drive = 0f,
            curve = 0f,
            mix = 100f,
            autoGain = true,
            oversampling = 1
        ),
        transientShaper = TransientShaperPreset(
            bypass = false,
            freqLowMid = 250f,
            freqMidHigh = 2500f,
            thresholds = listOf(0.10f, 0.10f, 0.10f),
            drives = listOf(0.0f, 0.0f, 0.0f),
            mixes = listOf(100f, 100f, 100f),
            satTypes = listOf(0, 0, 0),
            deltas = listOf(false, false, false)
        ),
        imager = StereoImagerPreset(
            bypass = false,
            freqLowMid = 0.30f,
            freqMidHigh = 0.60f,
            widths = listOf(0.50f, 0.50f, 0.50f),
            monomaker = 0.0f
        ),
        fftx = FftXPreset(
            bypass = true,
            intensity = 0.0f,
            oversampling = 1,
            lowFreq = 20f,
            highFreq = 20000f,
            sharpness = 1.0f,
            lookaheadMs = 10f
        )
    )

    val ALL_FACTORY_PRESETS: List<MasteringPreset> = listOf(
        CHAIN_DSP_PRO,
        EDM_MASTER,
        WARM_VINTAGE,
        CRYSTAL_POP,
        MODERN_ROCK_METAL,
        LO_FI_WARMTH,
        CINEMATIC_AMBIENT,
        CLEAN_FLAT
    )
}
