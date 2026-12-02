package com.example

data class PluginParameter(
    val id: Int,
    val name: String,
    val minValue: Float,
    val maxValue: Float,
    val defaultValue: Float,
    val controlType: Int
)
