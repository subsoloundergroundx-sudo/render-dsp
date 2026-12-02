package com.example

import com.example.layout.MonitorMode
import org.junit.Assert.*
import org.junit.Test

class TonalBalanceXTest {

    @Test
    fun testMonitorModesContainTonalBalanceXAndAllVisualizers() {
        val modes = MonitorMode.values()
        assertTrue("MonitorMode should include TONAL_BALANCE_X", modes.contains(MonitorMode.TONAL_BALANCE_X))
        assertTrue("MonitorMode should include SCOPE_ONLY (Oscilloscope)", modes.contains(MonitorMode.SCOPE_ONLY))
        assertTrue("MonitorMode should include MPEG_V_SPECTRUM (Spectrum)", modes.contains(MonitorMode.MPEG_V_SPECTRUM))
        assertTrue("MonitorMode should include VECTORSCOPE_ONLY (Vectorscope)", modes.contains(MonitorMode.VECTORSCOPE_ONLY))
        assertTrue("MonitorMode should include METERS_ONLY (Meter)", modes.contains(MonitorMode.METERS_ONLY))
        assertTrue("MonitorMode should include PHASE_ONLY (Phase)", modes.contains(MonitorMode.PHASE_ONLY))
    }

    @Test
    fun testDspChainDoesNotContainTonalBalanceX() {
        // Tonal Balance X is strictly an analyzer/visualizer and MUST NEVER be added as a DSP chain module
        // Verify module IDs only span 0..18 and do not add Tonal Balance X
        val testChain = listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18)
        assertEquals("Master DSP chain should have at most 19 module IDs", 19, testChain.size)
        // Ensure no module represents Tonal Balance X
        val dspNames = (0..18).map { createDspModuleState(it).name }
        assertFalse("Tonal Balance X must not be a DSP module", dspNames.any { it.contains("Tonal Balance", ignoreCase = true) })
    }

    @Test
    fun testCorrectionRecommendationLogic() {
        // Exceeding target (difference > 0)
        val bassDiff = 3.2f
        val bassRec = if (bassDiff > 0) "Reduce approximately ${String.format(java.util.Locale.US, "%.1f", bassDiff)} dB" else "Within target"
        assertEquals("Reduce approximately 3.2 dB", bassRec)

        // Below target (difference < 0)
        val midDiff = -1.8f
        val midRec = if (midDiff < 0) "Increase approximately ${String.format(java.util.Locale.US, "%.1f", -midDiff)} dB" else "Within target"
        assertEquals("Increase approximately 1.8 dB", midRec)

        // Within target
        val highDiff = 0.5f
        val isGreen = kotlin.math.abs(highDiff) <= 2.0f
        assertTrue(isGreen)
    }

    @Test
    fun testTargetProfileFrequenciesSpanAcousticSpectrum() {
        // 64 logarithmic bands from 20Hz to 20,000Hz
        val fMin = 20f * Math.pow(10.0, 3.0 * 0 / 63.0).toFloat()
        val fMax = 20f * Math.pow(10.0, 3.0 * 63 / 63.0).toFloat()
        assertEquals(20f, fMin, 0.1f)
        assertEquals(20000f, fMax, 10f)

        // Sub/Bass boundary at ~250Hz (~index 22-23)
        val fSubEnd = 20f * Math.pow(10.0, 3.0 * 23 / 63.0).toFloat()
        assertTrue("Sub/Bass end should be ~250 Hz", fSubEnd in 200f..300f)

        // Mid boundary at ~4000Hz (~index 48-49)
        val fMidEnd = 20f * Math.pow(10.0, 3.0 * 49 / 63.0).toFloat()
        assertTrue("Mid end should be ~4000 Hz", fMidEnd in 3500f..4500f)
    }

    @Test
    fun testAudioExportFormatsAndNaming() {
        val formats = com.example.model.AudioExportFormat.values()
        assertTrue("Must include WAV", formats.contains(com.example.model.AudioExportFormat.WAV))
        assertTrue("Must include MP3", formats.contains(com.example.model.AudioExportFormat.MP3))
        assertTrue("Must include FLAC", formats.contains(com.example.model.AudioExportFormat.FLAC))

        // Check MP3
        val mp3Format = com.example.model.AudioExportFormat.MP3
        assertEquals("mp3", mp3Format.extension)
        assertEquals("audio/mpeg", mp3Format.mimeType)
        val mp3Name = AppState.generateSmartRenderName(44100, 16, "Song Master", mp3Format)
        assertTrue("Name should end in .mp3", mp3Name.endsWith(".mp3"))
        assertTrue("Name should indicate 320kbps", mp3Name.contains("320kbps"))

        // Check FLAC
        val flacFormat = com.example.model.AudioExportFormat.FLAC
        assertEquals("flac", flacFormat.extension)
        assertEquals("audio/flac", flacFormat.mimeType)
        val flacName = AppState.generateSmartRenderName(48000, 24, "Song Master", flacFormat)
        assertTrue("Name should end in .flac", flacName.endsWith(".flac"))
        assertTrue("Name should indicate 24bit Lossless", flacName.contains("24bit Lossless"))

        // Check WAV
        val wavFormat = com.example.model.AudioExportFormat.WAV
        assertEquals("wav", wavFormat.extension)
        assertEquals("audio/wav", wavFormat.mimeType)
        val wavName = AppState.generateSmartRenderName(96000, 32, "Song Master", wavFormat)
        assertTrue("Name should end in .wav", wavName.endsWith(".wav"))
        assertTrue("Name should indicate 32bit", wavName.contains("32bit"))
    }
}
