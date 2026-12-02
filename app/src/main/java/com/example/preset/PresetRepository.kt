package com.example.preset

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class PresetRepository(private val presetDao: PresetDao) {

    val userPresetsFlow: Flow<List<MasteringPreset>> = presetDao.getAllPresetsFlow().map { list ->
        list.map { it.toMasteringPreset() }
    }

    suspend fun getAllUserPresets(): List<MasteringPreset> = withContext(Dispatchers.IO) {
        presetDao.getAllPresets().map { it.toMasteringPreset() }
    }

    suspend fun getPresetById(id: Long): MasteringPreset? = withContext(Dispatchers.IO) {
        if (id < 0) {
            FactoryPresets.ALL_FACTORY_PRESETS.find { it.id == id }
        } else {
            presetDao.getPresetById(id)?.toMasteringPreset()
        }
    }

    suspend fun savePreset(preset: MasteringPreset): Long = withContext(Dispatchers.IO) {
        val entity = PresetEntity.fromMasteringPreset(preset)
        presetDao.insertPreset(entity)
    }

    suspend fun deletePreset(id: Long) = withContext(Dispatchers.IO) {
        presetDao.deletePresetById(id)
    }

    fun getFactoryPresets(): List<MasteringPreset> = FactoryPresets.ALL_FACTORY_PRESETS
}
