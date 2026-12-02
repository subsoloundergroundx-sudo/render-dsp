package com.example.preset

import org.json.JSONArray
import org.json.JSONObject

data class EqPreset(
    val bypass: Boolean = false,
    val mode: Int = 1, // 0: Stereo, 1: M/S
    val activeChannel: Int = 0,
    val leftOrMidGains: List<Float> = listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
    val rightOrSideGains: List<Float> = listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bypass", bypass)
        put("mode", mode)
        put("activeChannel", activeChannel)
        put("leftOrMidGains", JSONArray(leftOrMidGains))
        put("rightOrSideGains", JSONArray(rightOrSideGains))
    }

    companion object {
        fun fromJson(json: JSONObject): EqPreset {
            val left = mutableListOf<Float>()
            val right = mutableListOf<Float>()
            val leftArr = json.optJSONArray("leftOrMidGains")
            if (leftArr != null) {
                for (i in 0 until leftArr.length()) left.add(leftArr.getDouble(i).toFloat())
            } else {
                left.addAll(listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f))
            }
            val rightArr = json.optJSONArray("rightOrSideGains")
            if (rightArr != null) {
                for (i in 0 until rightArr.length()) right.add(rightArr.getDouble(i).toFloat())
            } else {
                right.addAll(listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f))
            }
            return EqPreset(
                bypass = json.optBoolean("bypass", false),
                mode = json.optInt("mode", 1),
                activeChannel = json.optInt("activeChannel", 0),
                leftOrMidGains = left,
                rightOrSideGains = right
            )
        }
    }
}

data class CompPreset(
    val bypass: Boolean = false,
    val threshold: Float = -16.0f,
    val ratio: Float = 4.0f,
    val attack: Float = 5.0f,
    val release: Float = 80.0f,
    val makeup: Float = 0.0f,
    val knee: Float = 4.0f,
    val lookaheadMs: Float = 3.0f,
    val lookaheadEnabled: Boolean = true,
    val timeFreqMode: Int = 1,
    val granularityMode: Int = 1,
    val mix: Float = 100f,
    val stereoLink: Float = 100f,
    val autoMakeup: Boolean = false,
    val sidechainHpf: Float = 30f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bypass", bypass)
        put("threshold", threshold.toDouble())
        put("ratio", ratio.toDouble())
        put("attack", attack.toDouble())
        put("release", release.toDouble())
        put("makeup", makeup.toDouble())
        put("knee", knee.toDouble())
        put("lookaheadMs", lookaheadMs.toDouble())
        put("lookaheadEnabled", lookaheadEnabled)
        put("timeFreqMode", timeFreqMode)
        put("granularityMode", granularityMode)
        put("mix", mix.toDouble())
        put("stereoLink", stereoLink.toDouble())
        put("autoMakeup", autoMakeup)
        put("sidechainHpf", sidechainHpf.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject): CompPreset {
            val threshold = json.optDouble("threshold", -16.0).toFloat()
            val ratio = json.optDouble("ratio", 4.0).toFloat()
            val attack = json.optDouble("attack", 5.0).toFloat()
            val release = json.optDouble("release", 80.0).toFloat()
            val makeup = json.optDouble("makeup", 0.0).toFloat()

            return CompPreset(
                bypass = json.optBoolean("bypass", false),
                threshold = threshold,
                ratio = ratio,
                attack = attack,
                release = release,
                makeup = makeup,
                knee = json.optDouble("knee", 4.0).toFloat(),
                lookaheadMs = json.optDouble("lookaheadMs", 3.0).toFloat(),
                lookaheadEnabled = json.optBoolean("lookaheadEnabled", true),
                timeFreqMode = json.optInt("timeFreqMode", 1),
                granularityMode = json.optInt("granularityMode", 1),
                mix = json.optDouble("mix", 100.0).toFloat(),
                stereoLink = json.optDouble("stereoLink", 100.0).toFloat(),
                autoMakeup = json.optBoolean("autoMakeup", false),
                sidechainHpf = json.optDouble("sidechainHpf", 30.0).toFloat()
            )
        }
    }
}

data class ClipperPreset(
    val bypass: Boolean = false,
    val shape: Int = 1,
    val inputGain: Float = 0.5f,
    val threshold: Float = 0.8f,
    val softness: Float = 0.3f,
    val outputGain: Float = 0.5f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bypass", bypass)
        put("shape", shape)
        put("inputGain", inputGain.toDouble())
        put("threshold", threshold.toDouble())
        put("softness", softness.toDouble())
        put("outputGain", outputGain.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject): ClipperPreset = ClipperPreset(
            bypass = json.optBoolean("bypass", false),
            shape = json.optInt("shape", 1),
            inputGain = json.optDouble("inputGain", 0.5).toFloat(),
            threshold = json.optDouble("threshold", 0.8).toFloat(),
            softness = json.optDouble("softness", 0.3).toFloat(),
            outputGain = json.optDouble("outputGain", 0.5).toFloat()
        )
    }
}

data class InflatorPreset(
    val bypass: Boolean = false,
    val drive: Float = 0f,
    val curve: Float = 0f,
    val mix: Float = 100f,
    val autoGain: Boolean = true,
    val oversampling: Int = 1
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bypass", bypass)
        put("drive", drive.toDouble())
        put("curve", curve.toDouble())
        put("mix", mix.toDouble())
        put("autoGain", autoGain)
        put("oversampling", oversampling)
    }

    companion object {
        fun fromJson(json: JSONObject): InflatorPreset = InflatorPreset(
            bypass = json.optBoolean("bypass", false),
            drive = json.optDouble("drive", 0.0).toFloat(),
            curve = json.optDouble("curve", 0.0).toFloat(),
            mix = json.optDouble("mix", 100.0).toFloat(),
            autoGain = json.optBoolean("autoGain", true),
            oversampling = json.optInt("oversampling", 1)
        )
    }
}

data class TransientShaperPreset(
    val bypass: Boolean = false,
    val freqLowMid: Float = 250f,
    val freqMidHigh: Float = 2500f,
    val thresholds: List<Float> = listOf(0.1f, 0.1f, 0.1f),
    val drives: List<Float> = listOf(0.0f, 0.0f, 0.0f),
    val mixes: List<Float> = listOf(100f, 100f, 100f),
    val satTypes: List<Int> = listOf(0, 0, 0),
    val deltas: List<Boolean> = listOf(false, false, false),
    val lookaheadMs: Float = 2.5f,
    val attackMs: Float = 1.0f,
    val releaseMs: Float = 50.0f,
    val sensitivity: Float = 1.0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bypass", bypass)
        put("freqLowMid", freqLowMid.toDouble())
        put("freqMidHigh", freqMidHigh.toDouble())
        put("thresholds", JSONArray(thresholds))
        put("drives", JSONArray(drives))
        put("mixes", JSONArray(mixes))
        put("satTypes", JSONArray(satTypes))
        put("deltas", JSONArray(deltas))
        put("lookaheadMs", lookaheadMs.toDouble())
        put("attackMs", attackMs.toDouble())
        put("releaseMs", releaseMs.toDouble())
        put("sensitivity", sensitivity.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject): TransientShaperPreset {
            fun parseFloats(name: String, default: List<Float>): List<Float> {
                val arr = json.optJSONArray(name) ?: return default
                return (0 until arr.length()).map { arr.getDouble(it).toFloat() }
            }
            fun parseInts(name: String, default: List<Int>): List<Int> {
                val arr = json.optJSONArray(name) ?: return default
                return (0 until arr.length()).map { arr.getInt(it) }
            }
            fun parseBools(name: String, default: List<Boolean>): List<Boolean> {
                val arr = json.optJSONArray(name) ?: return default
                return (0 until arr.length()).map { arr.getBoolean(it) }
            }

            return TransientShaperPreset(
                bypass = json.optBoolean("bypass", false),
                freqLowMid = json.optDouble("freqLowMid", 250.0).toFloat(),
                freqMidHigh = json.optDouble("freqMidHigh", 2500.0).toFloat(),
                thresholds = parseFloats("thresholds", listOf(0.1f, 0.1f, 0.1f)),
                drives = parseFloats("drives", listOf(0.0f, 0.0f, 0.0f)),
                mixes = parseFloats("mixes", listOf(100f, 100f, 100f)),
                satTypes = parseInts("satTypes", listOf(0, 0, 0)),
                deltas = parseBools("deltas", listOf(false, false, false)),
                lookaheadMs = json.optDouble("lookaheadMs", 2.5).toFloat(),
                attackMs = json.optDouble("attackMs", 1.0).toFloat(),
                releaseMs = json.optDouble("releaseMs", 50.0).toFloat(),
                sensitivity = json.optDouble("sensitivity", 1.0).toFloat()
            )
        }
    }
}

data class StereoImagerPreset(
    val bypass: Boolean = false,
    val freqLowMid: Float = 0.3f,
    val freqMidHigh: Float = 0.6f,
    val widths: List<Float> = listOf(0.5f, 0.5f, 0.5f),
    val monomaker: Float = 0.0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bypass", bypass)
        put("freqLowMid", freqLowMid.toDouble())
        put("freqMidHigh", freqMidHigh.toDouble())
        put("widths", JSONArray(widths))
        put("monomaker", monomaker.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject): StereoImagerPreset {
            val wList = mutableListOf<Float>()
            val arr = json.optJSONArray("widths")
            if (arr != null) {
                for (i in 0 until arr.length()) wList.add(arr.getDouble(i).toFloat())
            } else {
                wList.addAll(listOf(0.5f, 0.5f, 0.5f))
            }
            return StereoImagerPreset(
                bypass = json.optBoolean("bypass", false),
                freqLowMid = json.optDouble("freqLowMid", 0.3).toFloat(),
                freqMidHigh = json.optDouble("freqMidHigh", 0.6).toFloat(),
                widths = wList,
                monomaker = json.optDouble("monomaker", 0.0).toFloat()
            )
        }
    }
}

data class FftXPreset(
    val bypass: Boolean = false,
    val intensity: Float = 0.0f,
    val tame: Float = 0.30f,
    val recover: Float = 0.20f,
    val boost: Float = 0.0f,
    val threshold: Float = -30.0f,
    val attackMs: Float = 20.0f,
    val releaseMs: Float = 80.0f,
    val mix: Float = 1.0f,
    val oversampling: Int = 1,
    val lowFreq: Float = 20f,
    val highFreq: Float = 20000f,
    val sharpness: Float = 1.0f,
    val lookaheadMs: Float = 10.0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bypass", bypass)
        put("intensity", intensity.toDouble())
        put("tame", tame.toDouble())
        put("recover", recover.toDouble())
        put("boost", boost.toDouble())
        put("threshold", threshold.toDouble())
        put("attackMs", attackMs.toDouble())
        put("releaseMs", releaseMs.toDouble())
        put("mix", mix.toDouble())
        put("oversampling", oversampling)
        put("lowFreq", lowFreq.toDouble())
        put("highFreq", highFreq.toDouble())
        put("sharpness", sharpness.toDouble())
        put("lookaheadMs", lookaheadMs.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject): FftXPreset = FftXPreset(
            bypass = json.optBoolean("bypass", false),
            intensity = json.optDouble("intensity", 0.0).toFloat(),
            tame = json.optDouble("tame", 0.30).toFloat(),
            recover = json.optDouble("recover", 0.20).toFloat(),
            boost = json.optDouble("boost", 0.0).toFloat(),
            threshold = json.optDouble("threshold", -30.0).toFloat(),
            attackMs = json.optDouble("attackMs", 20.0).toFloat(),
            releaseMs = json.optDouble("releaseMs", 80.0).toFloat(),
            mix = json.optDouble("mix", 1.0).toFloat(),
            oversampling = json.optInt("oversampling", 1),
            lowFreq = json.optDouble("lowFreq", 20.0).toFloat(),
            highFreq = json.optDouble("highFreq", 20000.0).toFloat(),
            sharpness = json.optDouble("sharpness", 1.0).toFloat(),
            lookaheadMs = json.optDouble("lookaheadMs", 10.0).toFloat()
        )
    }
}

data class MbDynamicsBandPreset(
    val mode: Int = 0,
    val threshold: Float = -18f,
    val ratio: Float = 4f,
    val range: Float = -12f,
    val attack: Float = 15f,
    val release: Float = 100f,
    val gain: Float = 0f,
    val knee: Float = 4f,
    val bypass: Boolean = false,
    val solo: Boolean = false,
    val mute: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("mode", mode)
        put("threshold", threshold.toDouble())
        put("ratio", ratio.toDouble())
        put("range", range.toDouble())
        put("attack", attack.toDouble())
        put("release", release.toDouble())
        put("gain", gain.toDouble())
        put("knee", knee.toDouble())
        put("bypass", bypass)
        put("solo", solo)
        put("mute", mute)
    }

    companion object {
        fun fromJson(json: JSONObject): MbDynamicsBandPreset = MbDynamicsBandPreset(
            mode = json.optInt("mode", 0),
            threshold = json.optDouble("threshold", -18.0).toFloat(),
            ratio = json.optDouble("ratio", 4.0).toFloat(),
            range = json.optDouble("range", -12.0).toFloat(),
            attack = json.optDouble("attack", 15.0).toFloat(),
            release = json.optDouble("release", 100.0).toFloat(),
            gain = json.optDouble("gain", 0.0).toFloat(),
            knee = json.optDouble("knee", 4.0).toFloat(),
            bypass = json.optBoolean("bypass", false),
            solo = json.optBoolean("solo", false),
            mute = json.optBoolean("mute", false)
        )
    }
}

data class MbDynamicsPreset(
    val bypass: Boolean = false,
    val freqLowMid: Float = 200f,
    val freqMidHigh: Float = 3200f,
    val lookaheadMs: Float = 3.0f,
    val lookaheadEnabled: Boolean = true,
    val stereoLink: Float = 1.0f,
    val bands: List<MbDynamicsBandPreset> = listOf(
        MbDynamicsBandPreset(mode = 0, threshold = -18f, ratio = 4.0f, range = -12f, attack = 20f, release = 120f, gain = 0f),
        MbDynamicsBandPreset(mode = 0, threshold = -16f, ratio = 3.0f, range = -10f, attack = 12f, release = 80f, gain = 0f),
        MbDynamicsBandPreset(mode = 0, threshold = -20f, ratio = 4.0f, range = -8f, attack = 5f, release = 50f, gain = 0f)
    )
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bypass", bypass)
        put("freqLowMid", freqLowMid.toDouble())
        put("freqMidHigh", freqMidHigh.toDouble())
        put("lookaheadMs", lookaheadMs.toDouble())
        put("lookaheadEnabled", lookaheadEnabled)
        put("stereoLink", stereoLink.toDouble())
        val bandsArr = JSONArray()
        bands.forEach { bandsArr.put(it.toJson()) }
        put("bands", bandsArr)
    }

    companion object {
        fun fromJson(json: JSONObject): MbDynamicsPreset {
            val list = mutableListOf<MbDynamicsBandPreset>()
            val arr = json.optJSONArray("bands")
            if (arr != null && arr.length() == 3) {
                for (i in 0 until arr.length()) {
                    list.add(MbDynamicsBandPreset.fromJson(arr.getJSONObject(i)))
                }
            } else {
                list.addAll(
                    listOf(
                        MbDynamicsBandPreset(mode = 0, threshold = -18f, ratio = 4.0f, range = -12f, attack = 20f, release = 120f, gain = 0f),
                        MbDynamicsBandPreset(mode = 0, threshold = -16f, ratio = 3.0f, range = -10f, attack = 12f, release = 80f, gain = 0f),
                        MbDynamicsBandPreset(mode = 0, threshold = -20f, ratio = 4.0f, range = -8f, attack = 5f, release = 50f, gain = 0f)
                    )
                )
            }
            return MbDynamicsPreset(
                bypass = json.optBoolean("bypass", false),
                freqLowMid = json.optDouble("freqLowMid", 200.0).toFloat(),
                freqMidHigh = json.optDouble("freqMidHigh", 3200.0).toFloat(),
                lookaheadMs = json.optDouble("lookaheadMs", 3.0).toFloat(),
                lookaheadEnabled = json.optBoolean("lookaheadEnabled", true),
                stereoLink = json.optDouble("stereoLink", 1.0).toFloat(),
                bands = list
            )
        }
    }
}

data class TransientStereoEnhancerPreset(
    val bypass: Boolean = false,
    val lowMidFreq: Float = 250f,
    val midHighFreq: Float = 3000f,
    val crossoverSlope: Int = 1,
    val sensitivity: Float = 1.0f,
    val threshold: Float = 0.12f,
    val transientDecayMs: Float = 35f,
    val bandWidths: List<Float> = listOf(1.0f, 1.6f, 2.0f),
    val phaseSafetyThreshold: Float = 0.25f,
    val phaseSafetyEnabled: Boolean = true,
    val blend: Float = 1.0f
) {
    fun toJson(): JSONObject {
        val json = JSONObject()
        json.put("bypass", bypass)
        json.put("lowMidFreq", lowMidFreq.toDouble())
        json.put("midHighFreq", midHighFreq.toDouble())
        json.put("crossoverSlope", crossoverSlope)
        json.put("sensitivity", sensitivity.toDouble())
        json.put("threshold", threshold.toDouble())
        json.put("transientDecayMs", transientDecayMs.toDouble())
        val bwArr = JSONArray()
        bandWidths.forEach { bwArr.put(it.toDouble()) }
        json.put("bandWidths", bwArr)
        json.put("phaseSafetyThreshold", phaseSafetyThreshold.toDouble())
        json.put("phaseSafetyEnabled", phaseSafetyEnabled)
        json.put("blend", blend.toDouble())
        return json
    }

    companion object {
        fun fromJson(json: JSONObject): TransientStereoEnhancerPreset {
            val widths = mutableListOf<Float>()
            val bwArr = json.optJSONArray("bandWidths")
            if (bwArr != null && bwArr.length() == 3) {
                for (i in 0 until 3) {
                    widths.add(bwArr.getDouble(i).toFloat())
                }
            } else {
                widths.addAll(listOf(1.0f, 1.6f, 2.0f))
            }
            return TransientStereoEnhancerPreset(
                bypass = json.optBoolean("bypass", false),
                lowMidFreq = json.optDouble("lowMidFreq", 250.0).toFloat(),
                midHighFreq = json.optDouble("midHighFreq", 3000.0).toFloat(),
                crossoverSlope = json.optInt("crossoverSlope", 1),
                sensitivity = json.optDouble("sensitivity", 1.0).toFloat(),
                threshold = json.optDouble("threshold", 0.12).toFloat(),
                transientDecayMs = json.optDouble("transientDecayMs", 35.0).toFloat(),
                bandWidths = widths,
                phaseSafetyThreshold = json.optDouble("phaseSafetyThreshold", 0.25).toFloat(),
                phaseSafetyEnabled = json.optBoolean("phaseSafetyEnabled", true),
                blend = json.optDouble("blend", 1.0).toFloat()
            )
        }
    }
}

data class MasteringPreset(
    val id: Long = 0,
    val name: String,
    val category: String = "Mastering",
    val description: String = "",
    val isFactory: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val globalBypass: Boolean = false,
    val eq: EqPreset = EqPreset(),
    val comp: CompPreset = CompPreset(),
    val clipper: ClipperPreset = ClipperPreset(),
    val inflator: InflatorPreset = InflatorPreset(),
    val transientShaper: TransientShaperPreset = TransientShaperPreset(),
    val imager: StereoImagerPreset = StereoImagerPreset(),
    val fftx: FftXPreset = FftXPreset(),
    val mbDynamics: MbDynamicsPreset = MbDynamicsPreset(),
    val transientStereoEnhancer: TransientStereoEnhancerPreset = TransientStereoEnhancerPreset(),
    val montarbo: MontarboPreset = MontarboPreset(),
    val chainOrder: List<Int> = listOf(0, 1, 2, 4, 5, 6, 7, 8, 9, 10, 11)
) {
    fun toJsonString(): String {
        val json = JSONObject()
        json.put("id", id)
        json.put("name", name)
        json.put("category", category)
        json.put("description", description)
        json.put("isFactory", isFactory)
        json.put("createdAt", createdAt)
        json.put("globalBypass", globalBypass)
        json.put("chainOrder", JSONArray(chainOrder))
        json.put("eq", eq.toJson())
        json.put("comp", comp.toJson())
        json.put("clipper", clipper.toJson())
        json.put("inflator", inflator.toJson())
        json.put("transientShaper", transientShaper.toJson())
        json.put("imager", imager.toJson())
        json.put("fftx", fftx.toJson())
        json.put("mbDynamics", mbDynamics.toJson())
        json.put("transientStereoEnhancer", transientStereoEnhancer.toJson())
        json.put("montarbo", montarbo.toJson())
        return json.toString(2)
    }

    companion object {
        fun fromJsonString(jsonStr: String): MasteringPreset {
            val json = JSONObject(jsonStr)
            val chainOrderList = mutableListOf<Int>()
            val chainArr = json.optJSONArray("chainOrder")
            if (chainArr != null) {
                for (i in 0 until chainArr.length()) {
                    val id = chainArr.getInt(i)
                    if (id != 3 && id != 14) chainOrderList.add(id)
                }
            } else {
                chainOrderList.addAll(listOf(0, 1, 2, 4, 5, 6, 7, 8, 9, 10, 11))
            }
            if (!chainOrderList.contains(8)) {
                chainOrderList.add(8)
            }
            if (!chainOrderList.contains(9)) {
                chainOrderList.add(9)
            }
            if (!chainOrderList.contains(10)) {
                chainOrderList.add(10)
            }
            if (!chainOrderList.contains(11)) {
                chainOrderList.add(11)
            }
            return MasteringPreset(
                id = json.optLong("id", 0),
                name = json.optString("name", "Untitled Preset"),
                category = json.optString("category", "Custom"),
                description = json.optString("description", ""),
                isFactory = json.optBoolean("isFactory", false),
                createdAt = json.optLong("createdAt", System.currentTimeMillis()),
                globalBypass = json.optBoolean("globalBypass", false),
                chainOrder = chainOrderList,
                eq = json.optJSONObject("eq")?.let { EqPreset.fromJson(it) } ?: EqPreset(),
                comp = json.optJSONObject("comp")?.let { CompPreset.fromJson(it) } ?: CompPreset(),
                clipper = json.optJSONObject("clipper")?.let { ClipperPreset.fromJson(it) } ?: ClipperPreset(),
                inflator = json.optJSONObject("inflator")?.let { InflatorPreset.fromJson(it) } ?: InflatorPreset(),
                transientShaper = json.optJSONObject("transientShaper")?.let { TransientShaperPreset.fromJson(it) } ?: TransientShaperPreset(),
                imager = json.optJSONObject("imager")?.let { StereoImagerPreset.fromJson(it) } ?: StereoImagerPreset(),
                fftx = json.optJSONObject("fftx")?.let { FftXPreset.fromJson(it) } ?: FftXPreset(),
                mbDynamics = json.optJSONObject("mbDynamics")?.let { MbDynamicsPreset.fromJson(it) } ?: MbDynamicsPreset(),
                transientStereoEnhancer = json.optJSONObject("transientStereoEnhancer")?.let { TransientStereoEnhancerPreset.fromJson(it) } ?: TransientStereoEnhancerPreset(),
                montarbo = json.optJSONObject("montarbo")?.let { MontarboPreset.fromJson(it) } ?: MontarboPreset()
            )
        }
    }
}

data class MontarboPreset(
    val bypass: Boolean = false,
    val lowMidFreq: Float = 250f,
    val midHighFreq: Float = 4000f,
    val saturation: List<Float> = listOf(0.15f, 0.25f, 0.35f),
    val granular: List<Float> = listOf(0.0f, 0.0f, 0.0f),
    val crunch: List<Float> = listOf(0.1f, 0.15f, 0.2f),
    val mix: List<Float> = listOf(1.0f, 1.0f, 1.0f),
    val bandBypass: List<Boolean> = listOf(false, false, false),
    val limiterCeiling: Float = -0.1f,
    val limiterRelease: Float = 50f,
    val limiterEnabled: Boolean = true,
    val masterMix: Float = 1.0f
) {
    fun toJson(): JSONObject {
        val json = JSONObject()
        json.put("bypass", bypass)
        json.put("lowMidFreq", lowMidFreq.toDouble())
        json.put("midHighFreq", midHighFreq.toDouble())
        json.put("saturation", JSONArray(saturation))
        json.put("granular", JSONArray(granular))
        json.put("crunch", JSONArray(crunch))
        json.put("mix", JSONArray(mix))
        json.put("bandBypass", JSONArray(bandBypass))
        json.put("limiterCeiling", limiterCeiling.toDouble())
        json.put("limiterRelease", limiterRelease.toDouble())
        json.put("limiterEnabled", limiterEnabled)
        json.put("masterMix", masterMix.toDouble())
        return json
    }

    companion object {
        fun fromJson(json: JSONObject?): MontarboPreset {
            if (json == null) return MontarboPreset()
            val sat = json.optJSONArray("saturation")
            val satList = if (sat != null) (0 until sat.length()).map { sat.getDouble(it).toFloat() } else listOf(0.15f, 0.25f, 0.35f)
            val gran = json.optJSONArray("granular")
            val granList = if (gran != null) (0 until gran.length()).map { gran.getDouble(it).toFloat() } else listOf(0.0f, 0.0f, 0.0f)
            val crn = json.optJSONArray("crunch")
            val crnList = if (crn != null) (0 until crn.length()).map { crn.getDouble(it).toFloat() } else listOf(0.1f, 0.15f, 0.2f)
            val mx = json.optJSONArray("mix")
            val mxList = if (mx != null) (0 until mx.length()).map { mx.getDouble(it).toFloat() } else listOf(1.0f, 1.0f, 1.0f)
            val bb = json.optJSONArray("bandBypass")
            val bbList = if (bb != null) (0 until bb.length()).map { bb.getBoolean(it) } else listOf(false, false, false)

            return MontarboPreset(
                bypass = json.optBoolean("bypass", false),
                lowMidFreq = json.optDouble("lowMidFreq", 250.0).toFloat(),
                midHighFreq = json.optDouble("midHighFreq", 4000.0).toFloat(),
                saturation = satList,
                granular = granList,
                crunch = crnList,
                mix = mxList,
                bandBypass = bbList,
                limiterCeiling = json.optDouble("limiterCeiling", -0.1).toFloat(),
                limiterRelease = json.optDouble("limiterRelease", 50.0).toFloat(),
                limiterEnabled = json.optBoolean("limiterEnabled", true),
                masterMix = json.optDouble("masterMix", 1.0).toFloat()
            )
        }
    }
}
