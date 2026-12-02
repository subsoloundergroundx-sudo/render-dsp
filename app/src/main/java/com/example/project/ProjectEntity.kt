package com.example.project

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "mastering_projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val dateTime: Long = System.currentTimeMillis(),
    val audioFilePath: String? = null,
    val audioFileName: String? = null,
    val pluginChainJson: String = "[]",
    val parameterStateJson: String = "{}",
    val sampleRate: Int = 44100,
    val channels: Int = 2
) {
    /**
     * Validates project data to prevent corruption or DSP crashes.
     */
    fun isValid(): Boolean {
        if (name.isBlank()) return false
        try {
            // Verify plugin chain JSON is a valid JSON array
            val chainArr = JSONArray(pluginChainJson)
            for (i in 0 until chainArr.length()) {
                val moduleId = chainArr.getInt(i)
                if (moduleId < 0 || moduleId > 32) return false
            }
            // Verify parameter state is valid JSON
            JSONObject(parameterStateJson)
            return true
        } catch (e: Exception) {
            return false
        }
    }
}
