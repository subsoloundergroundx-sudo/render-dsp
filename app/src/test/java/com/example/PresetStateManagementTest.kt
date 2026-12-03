package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.preset.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PresetStateManagementTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PresetRepository

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PresetRepository(db.presetDao())
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun testFactoryPresetsAvailability() {
        val factory = repository.getFactoryPresets()
        assertTrue("Factory presets should not be empty", factory.isNotEmpty())
        assertEquals(8, factory.size)
        assertTrue(factory.any { it.name.contains("Chain DSP Pro") })
        assertTrue(factory.any { it.name.contains("EDM") })
        assertTrue(factory.any { it.name.contains("Vintage") })
        assertTrue(factory.any { it.name.contains("Pop") })
    }

    @Test
    fun testPresetJsonSerializationAndDeserialization() {
        val original = FactoryPresets.EDM_MASTER
        val jsonString = original.toJsonString()
        assertNotNull(jsonString)
        assertTrue(jsonString.contains("Pumping EDM & Club"))

        val restored = MasteringPreset.fromJsonString(jsonString)
        assertEquals(original.name, restored.name)
        assertEquals(original.eq.mode, restored.eq.mode)
        assertEquals(original.comp.threshold, restored.comp.threshold, 0.001f)
        assertEquals(original.clipper.shape, restored.clipper.shape)
        assertEquals(original.inflator.drive, restored.inflator.drive, 0.001f)
        assertEquals(original.imager.monomaker, restored.imager.monomaker, 0.001f)
    }

    @Test
    fun testRoomDatabaseSaveAndRetrievePreset() = runBlocking {
        val newPreset = MasteringPreset(
            name = "Test My Master Profile",
            category = "Custom EDM",
            description = "Custom master for punchy kicks",
            isFactory = false,
            comp = CompPreset(threshold = 0.42f, ratio = 0.88f)
        )

        val id = repository.savePreset(newPreset)
        assertTrue(id > 0)

        val userPresets = repository.getAllUserPresets()
        assertEquals(1, userPresets.size)
        assertEquals("Test My Master Profile", userPresets[0].name)
        assertEquals("Custom EDM", userPresets[0].category)
        assertEquals(0.42f, userPresets[0].comp.threshold, 0.001f)

        // Delete test
        repository.deletePreset(id)
        val afterDelete = repository.getAllUserPresets()
        assertTrue(afterDelete.isEmpty())
    }

    @Test
    fun testPresetManagerCaptureAndApplyState() {
        // Set AppState values
        AppState.eqBypass = false
        AppState.compThreshold = 0.33f
        AppState.inflatorDrive = 55.0f
        AppState.clipperShape = 2

        // Capture
        val captured = PresetManager.captureCurrentState(
            name = "Snapshot 1",
            category = "Testing"
        )
        assertEquals("Snapshot 1", captured.name)
        assertEquals(0.33f, captured.comp.threshold, 0.001f)
        assertEquals(55.0f, captured.inflator.drive, 0.001f)
        assertEquals(2, captured.clipper.shape)

        // Apply a factory preset (without calling native DSP in unit test)
        PresetManager.applyPreset(FactoryPresets.WARM_VINTAGE, updateNative = false)
        assertEquals(FactoryPresets.WARM_VINTAGE.name, PresetManager.activePresetName)
        assertEquals(FactoryPresets.WARM_VINTAGE.comp.threshold, AppState.compThreshold, 0.001f)
        assertEquals(FactoryPresets.WARM_VINTAGE.inflator.drive, AppState.inflatorDrive, 0.001f)
        assertEquals(FactoryPresets.WARM_VINTAGE.clipper.shape, AppState.clipperShape)
    }

    @Test
    fun testTransientShaperLookaheadAndDistortionTypes() {
        // Test Transient Shaper Punch (5), Hard Clip (6), Soft Clip (7) & Lookahead
        AppState.tsLookaheadMs = 4.5f
        AppState.tsAttackMs = 0.8f
        AppState.tsReleaseMs = 45.0f
        AppState.tsSensitivity = 1.8f
        AppState.tsSatTypes[0] = 5 // Punch
        AppState.tsSatTypes[1] = 6 // Hard Clip
        AppState.tsSatTypes[2] = 7 // Soft Clip

        val captured = PresetManager.captureCurrentState(
            name = "Punch & Clip Master",
            category = "Aggressive Masters"
        )
        
        assertEquals(4.5f, captured.transientShaper.lookaheadMs, 0.001f)
        assertEquals(0.8f, captured.transientShaper.attackMs, 0.001f)
        assertEquals(45.0f, captured.transientShaper.releaseMs, 0.001f)
        assertEquals(1.8f, captured.transientShaper.sensitivity, 0.001f)
        assertEquals(5, captured.transientShaper.satTypes[0])
        assertEquals(6, captured.transientShaper.satTypes[1])
        assertEquals(7, captured.transientShaper.satTypes[2])

        // Verify JSON roundtrip
        val json = captured.toJsonString()
        val restored = MasteringPreset.fromJsonString(json)
        assertEquals(4.5f, restored.transientShaper.lookaheadMs, 0.001f)
        assertEquals(5, restored.transientShaper.satTypes[0])
        assertEquals(6, restored.transientShaper.satTypes[1])
        assertEquals(7, restored.transientShaper.satTypes[2])
    }

    @Test
    fun testChainDspProProcessOrder() {
        AppState.applyChainDspPro()
        // Process Order: EQ(0) -> Compressor(1) -> Saturation(4) -> Clipper(2) -> Stereo(6)
        val expectedOrder = listOf(0, 1, 4, 2, 6)
        assertEquals(expectedOrder, AppState.chainOrder.toList())
        assertFalse(AppState.eqBypass)
        assertFalse(AppState.compBypass)
        assertFalse(AppState.inflatorBypass)
        assertFalse(AppState.clipperBypass)
        assertFalse(AppState.imBypass)
    }

    @Test
    fun testAlignDspStateSerializationAndRestore() {
        // Configure Align parameters
        AppState.alignBypass = false
        AppState.alignSmartMode = true
        AppState.alignAutoAmount = 0.85f
        AppState.alignMonoLock = true
        AppState.alignOutGainDb = 1.5f
        AppState.alignBlend = 0.90f

        AppState.alignBandPhaseShift[0] = 45.0f
        AppState.alignBandDelayMs[0] = 0.25f
        AppState.alignBandStereoPreserve[0] = 0.75f
        AppState.alignBandBypass[0] = false

        AppState.alignBandPhaseShift[5] = -90.0f
        AppState.alignBandDelayMs[5] = -0.15f
        AppState.alignBandStereoPreserve[5] = 1.0f
        AppState.alignBandBypass[5] = true

        // Serialize
        val serialized = com.example.project.ProjectSerializer.serializeCurrentState()
        assertTrue(serialized.contains("\"align\":"))
        assertTrue(serialized.contains("\"smartMode\": true"))
        assertTrue(serialized.contains("\"monoLock\": true"))

        // Reset
        AppState.alignSmartMode = false
        AppState.alignBandPhaseShift[0] = 0.0f
        AppState.alignBandDelayMs[0] = 0.0f
        AppState.alignBandPhaseShift[5] = 0.0f
        AppState.alignBandBypass[5] = false

        // Restore
        com.example.project.ProjectSerializer.restoreState("[]", serialized)
        assertFalse(AppState.alignBypass)
        assertTrue(AppState.alignSmartMode)
        assertEquals(0.85f, AppState.alignAutoAmount, 0.001f)
        assertTrue(AppState.alignMonoLock)
        assertEquals(1.5f, AppState.alignOutGainDb, 0.001f)
        assertEquals(0.90f, AppState.alignBlend, 0.001f)

        assertEquals(45.0f, AppState.alignBandPhaseShift[0], 0.001f)
        assertEquals(0.25f, AppState.alignBandDelayMs[0], 0.001f)
        assertEquals(0.75f, AppState.alignBandStereoPreserve[0], 0.001f)
        assertFalse(AppState.alignBandBypass[0])

        assertEquals(-90.0f, AppState.alignBandPhaseShift[5], 0.001f)
        assertEquals(-0.15f, AppState.alignBandDelayMs[5], 0.001f)
        assertEquals(1.0f, AppState.alignBandStereoPreserve[5], 0.001f)
        assertTrue(AppState.alignBandBypass[5])
    }

    @Test
    fun testIrConvolverAndBloomMaxProSerializationAndRestore() {
        AppState.irConvolverBypass = false
        AppState.irConvolverMode = 2
        AppState.irDryWetMix = 0.72f
        AppState.irConvolverGainDb = 3.5f
        AppState.irConvolverDelayLMs = 4.0f
        AppState.irConvolverDelayRMs = 8.0f
        AppState.irProcessingMode = 2
        AppState.irNormalize = true
        AppState.irStartCutDb = -48.0f
        AppState.irEndCutDb = -60.0f
        AppState.irTubeEnabled = true
        AppState.irTubeDriveDb = 6.0f
        AppState.irTubeFatness = 0.45f

        AppState.bloomMaxProBypass = false
        AppState.bloomAmount = 0.78f
        AppState.bloomSquash = 0.62f
        AppState.bloomTilt = -0.25f
        AppState.bloomTransientFocus = 0.70f
        AppState.bloomTargetBlend = 0.40f
        AppState.bloomBiasLow = 0.30f
        AppState.bloomBiasLoMid = -0.15f
        AppState.bloomBiasHiMid = 0.20f
        AppState.bloomBiasHigh = 0.45f
        AppState.bloomHqRenderMode = true

        val serialized = com.example.project.ProjectSerializer.serializeCurrentState()
        assertTrue(serialized.contains("\"irConvolver\":"))
        assertTrue(serialized.contains("\"bloomMaxPro\":"))

        com.example.project.ProjectSerializer.resetToCleanState()
        assertEquals(1, AppState.irConvolverMode)
        assertEquals(0.55f, AppState.bloomAmount, 0.001f)
        assertFalse(AppState.bloomHqRenderMode)

        com.example.project.ProjectSerializer.restoreState("[12, 28]", serialized)
        assertEquals(listOf(12, 28), AppState.chainOrder.toList())
        assertEquals(2, AppState.irConvolverMode)
        assertEquals(0.72f, AppState.irDryWetMix, 0.001f)
        assertEquals(3.5f, AppState.irConvolverGainDb, 0.001f)
        assertEquals(4.0f, AppState.irConvolverDelayLMs, 0.001f)
        assertEquals(8.0f, AppState.irConvolverDelayRMs, 0.001f)
        assertEquals(2, AppState.irProcessingMode)
        assertTrue(AppState.irNormalize)
        assertEquals(-48.0f, AppState.irStartCutDb, 0.001f)
        assertEquals(-60.0f, AppState.irEndCutDb, 0.001f)
        assertTrue(AppState.irTubeEnabled)
        assertEquals(6.0f, AppState.irTubeDriveDb, 0.001f)
        assertEquals(0.45f, AppState.irTubeFatness, 0.001f)

        assertEquals(0.78f, AppState.bloomAmount, 0.001f)
        assertEquals(0.62f, AppState.bloomSquash, 0.001f)
        assertEquals(-0.25f, AppState.bloomTilt, 0.001f)
        assertEquals(0.70f, AppState.bloomTransientFocus, 0.001f)
        assertEquals(0.40f, AppState.bloomTargetBlend, 0.001f)
        assertEquals(0.30f, AppState.bloomBiasLow, 0.001f)
        assertEquals(-0.15f, AppState.bloomBiasLoMid, 0.001f)
        assertEquals(0.20f, AppState.bloomBiasHiMid, 0.001f)
        assertEquals(0.45f, AppState.bloomBiasHigh, 0.001f)
        assertTrue(AppState.bloomHqRenderMode)
    }
}
