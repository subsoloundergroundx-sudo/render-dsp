package com.example.preset

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mastering_presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val category: String = "User",
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val jsonConfig: String
) {
    fun toMasteringPreset(): MasteringPreset {
        val preset = try {
            MasteringPreset.fromJsonString(jsonConfig)
        } catch (e: Exception) {
            MasteringPreset(name = name, description = description)
        }
        return preset.copy(
            id = id,
            name = name,
            category = category,
            description = description,
            isFactory = false,
            createdAt = createdAt
        )
    }

    companion object {
        fun fromMasteringPreset(preset: MasteringPreset): PresetEntity {
            return PresetEntity(
                id = if (preset.isFactory || preset.id < 0) 0 else preset.id,
                name = preset.name,
                category = if (preset.category.isEmpty()) "User" else preset.category,
                description = preset.description,
                createdAt = preset.createdAt,
                jsonConfig = preset.toJsonString()
            )
        }
    }
}
