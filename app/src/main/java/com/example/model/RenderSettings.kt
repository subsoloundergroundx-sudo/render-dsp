package com.example.model

/**
 * Render & Processing Settings matching user specifications:
 *
 * Struct RenderSettings:
 *     InterpolationPoints: 500      // Ajuste Frequência/Sinc
 *     OversamplingMode: "8X"        // Anti-Aliasing Offline
 *     WaveformDetailLevel: High     // Visualização contínua
 */
enum class OversamplingMode(val label: String, val multiplier: Int, val description: String) {
    OFF("1X", 1, "Bypass"),
    X2("2X", 2, "HQ Resampling"),
    X4("4X", 4, "Studio 4X"),
    X8("8X", 8, "Anti-Aliasing Offline")
}

enum class WaveformDetailLevel(val label: String, val points: Int, val description: String) {
    LOW("Low", 60, "Rascunho Rápido"),
    MEDIUM("Medium", 120, "Padrão"),
    HIGH("High", 250, "Visualização contínua"),
    ULTRA("Ultra", 500, "500 Pontos Sinc Contínuo")
}

enum class AudioExportFormat(
    val extension: String,
    val displayName: String,
    val mimeType: String,
    val description: String
) {
    WAV("wav", "WAV", "audio/wav", "PCM Studio Sem Compressão"),
    MP3("mp3", "MP3", "audio/mpeg", "Alta Qualidade (320 kbps CBR)"),
    FLAC("flac", "FLAC", "audio/flac", "Lossless Studio (Sem Perdas)")
}

enum class RenderOutputOption(val id: String, val label: String, val description: String) {
    SAVE_LOCAL_STORAGE("save_local_storage", "Armazenamento Local", "Salvar no dispositivo / pasta"),
    UPLOAD_CLOUD("upload_cloud", "SoundCloud (OAuth2)", "Upload direto na nuvem"),
    BOTH("both", "Local & SoundCloud", "Salvar arquivo local e enviar para a nuvem")
}

data class RenderSettings(
    var interpolationPoints: Int = 500, // Ajuste Frequência/Sinc (Default: 500)
    var oversamplingMode: OversamplingMode = OversamplingMode.X8, // Anti-Aliasing Offline (Default: "8X")
    var waveformDetailLevel: WaveformDetailLevel = WaveformDetailLevel.HIGH, // Visualização contínua (Default: High)
    var exportFormat: AudioExportFormat = AudioExportFormat.WAV,
    var outputOption: RenderOutputOption = RenderOutputOption.SAVE_LOCAL_STORAGE
)
