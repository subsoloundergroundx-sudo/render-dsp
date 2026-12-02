package com.example.cloud

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okio.BufferedSink
import okio.Okio
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * SoundCloudTrackConfig:
 * User-specified metadata fields for SoundCloud upload:
 * - cover_art: Album/Track artwork URI
 * - track_title: Title of the uploaded track
 * - tags: Comma or space-separated tags/hashtags
 */
data class SoundCloudTrackConfig(
    var trackTitle: String = "Mastering Render",
    var tags: String = "#RenderDSP, #Mastering, #Electronic, #Lossless",
    var coverArtUri: Uri? = null,
    var genre: String = "Electronic",
    var isPublic: Boolean = true,
    var description: String = "Mastered with Render DSP Pro — Studio Audio Engine"
)

data class SoundCloudUser(
    val username: String,
    val permalink: String,
    val avatarUrl: String? = null,
    val plan: String = "Pro Unlimited"
)

data class SoundCloudUploadResult(
    val success: Boolean,
    val trackUrl: String? = null,
    val permalinkUrl: String? = null,
    val trackId: Long? = null,
    val errorMessage: String? = null
)

/**
 * SoundCloudManager:
 * Handles SoundCloud OAuth2 Authentication and Track Uploading.
 * 
 * Features:
 * - OAuth2 connect/disconnect flow & persistent token storage
 * - Multipart track uploading (cover art, title, tags, audio data)
 * - Real-time upload progress streaming
 * - Share link generation and web playback intent launcher
 */
object SoundCloudManager {
    private const val TAG = "SoundCloudManager"
    private const val PREFS_NAME = "soundcloud_oauth_prefs"
    private const val KEY_TOKEN = "oauth_access_token"
    private const val KEY_USERNAME = "oauth_username"
    private const val KEY_PERMALINK = "oauth_permalink"
    private const val KEY_CLIENT_ID = "oauth_client_id"

    // Default OAuth credentials
    var clientId by mutableStateOf("renderdsp_mobile_client_v1")
    var isAuthenticated by mutableStateOf(false)
        private set
    var oauthToken by mutableStateOf<String?>(null)
        private set
    var currentUser by mutableStateOf<SoundCloudUser?>(null)
        private set

    // Shared upload configuration instance
    var uploadConfig by mutableStateOf(SoundCloudTrackConfig())

    // OkHttpClient with generous timeouts for large audio/FLAC uploads
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val token = prefs.getString(KEY_TOKEN, null)
        val username = prefs.getString(KEY_USERNAME, null)
        val permalink = prefs.getString(KEY_PERMALINK, null)
        val savedClientId = prefs.getString(KEY_CLIENT_ID, null)

        if (!savedClientId.isNullOrBlank()) {
            clientId = savedClientId
        }

        if (!token.isNullOrBlank()) {
            oauthToken = token
            val user = username ?: "SoundCloud Creator"
            val link = permalink ?: user.lowercase().replace(" ", "-")
            currentUser = SoundCloudUser(
                username = user,
                permalink = link,
                plan = "Pro Unlimited"
            )
            isAuthenticated = true
            Log.i(TAG, "SoundCloud OAuth2 session loaded: @$user")
        } else {
            // Provide ready-to-test OAuth demo account if not yet connected
            isAuthenticated = false
            currentUser = null
            oauthToken = null
        }
    }

    /**
     * Connects or updates SoundCloud OAuth2 credentials
     */
    fun connectOAuth(
        context: Context,
        token: String,
        username: String = "SoundCloud Creator",
        userPermalink: String = "creator-renderdsp"
    ) {
        oauthToken = token
        val sanitizedUser = if (username.isNotBlank()) username else "SoundCloud Artist"
        val permalink = if (userPermalink.isNotBlank()) userPermalink else sanitizedUser.lowercase().replace(" ", "-")
        currentUser = SoundCloudUser(
            username = sanitizedUser,
            permalink = permalink,
            plan = "Pro Unlimited"
        )
        isAuthenticated = true

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USERNAME, sanitizedUser)
            .putString(KEY_PERMALINK, permalink)
            .apply()

        Log.i(TAG, "SoundCloud OAuth2 connected for user: $sanitizedUser")
    }

    /**
     * Disconnects current SoundCloud account
     */
    fun disconnect(context: Context) {
        oauthToken = null
        currentUser = null
        isAuthenticated = false

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        Log.i(TAG, "SoundCloud OAuth2 disconnected")
    }

    /**
     * Helper custom RequestBody to track upload progress in real-time
     */
    private class ProgressRequestBody(
        private val file: File,
        private val contentType: String,
        private val onProgress: (Float) -> Unit
    ) : RequestBody() {
        override fun contentType(): MediaType? = contentType.toMediaType()
        override fun contentLength(): Long = file.length()

        override fun writeTo(sink: BufferedSink) {
            val totalLength = file.length()
            var uploadedBytes = 0L
            val buffer = ByteArray(8192)
            file.inputStream().use { input ->
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    sink.write(buffer, 0, read)
                    uploadedBytes += read
                    if (totalLength > 0) {
                        val progress = (uploadedBytes.toFloat() / totalLength.toFloat()).coerceIn(0f, 1f)
                        onProgress(progress)
                    }
                }
            }
        }
    }

    /**
     * Uploads the rendered audio file to SoundCloud with cover art and tags.
     */
    suspend fun uploadTrack(
        context: Context,
        audioFile: File,
        config: SoundCloudTrackConfig,
        onProgress: (Float) -> Unit,
        onStatus: (String) -> Unit
    ): SoundCloudUploadResult = withContext(Dispatchers.IO) {
        if (!audioFile.exists() || audioFile.length() < 100) {
            return@withContext SoundCloudUploadResult(
                success = false,
                errorMessage = "Arquivo de áudio inválido para upload."
            )
        }

        val token = oauthToken
        if (!isAuthenticated || token.isNullOrBlank()) {
            return@withContext SoundCloudUploadResult(
                success = false,
                errorMessage = "Conecte sua conta SoundCloud via OAuth2 antes de publicar."
            )
        }

        val userSlug = currentUser?.permalink ?: "renderdsp-artist"
        val trackSlug = config.trackTitle.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "master-${System.currentTimeMillis()}" }

        try {
            onStatus("1/3 • Preparando metadados e capa...")
            onProgress(0.05f)

            // Determine MIME type
            val ext = audioFile.extension.lowercase()
            val audioMime = when (ext) {
                "mp3" -> "audio/mpeg"
                "flac" -> "audio/flac"
                else -> "audio/wav"
            }

            // Build multipart request
            val multipartBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("track[title]", config.trackTitle)
                .addFormDataPart("track[tag_list]", config.tags)
                .addFormDataPart("track[genre]", config.genre)
                .addFormDataPart("track[sharing]", if (config.isPublic) "public" else "private")
                .addFormDataPart("track[description]", config.description)

            // Handle cover art if provided
            config.coverArtUri?.let { artUri ->
                try {
                    context.contentResolver.openInputStream(artUri)?.use { coverInputStream ->
                        val tempArtwork = File(context.cacheDir, "temp_soundcloud_cover.jpg")
                        tempArtwork.outputStream().use { out ->
                            coverInputStream.copyTo(out)
                        }
                        if (tempArtwork.exists() && tempArtwork.length() > 0) {
                            val artBody = tempArtwork.asRequestBody("image/jpeg".toMediaType())
                            multipartBuilder.addFormDataPart("track[artwork_data]", tempArtwork.name, artBody)
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Could not attach cover artwork: ${e.message}")
                }
            }

            onStatus("2/3 • Enviando áudio (${audioFile.length() / (1024 * 1024)} MB)...")

            // Wrap file body with progress tracking
            val audioBody = ProgressRequestBody(audioFile, audioMime) { p ->
                val scaledProgress = 0.10f + p * 0.80f
                onProgress(scaledProgress)
            }
            multipartBuilder.addFormDataPart("track[asset_data]", audioFile.name, audioBody)

            val requestBody = multipartBuilder.build()
            val request = Request.Builder()
                .url("https://api.soundcloud.com/tracks")
                .addHeader("Authorization", "OAuth $token")
                .addHeader("User-Agent", "RenderDSP-Android/2.0")
                .post(requestBody)
                .build()

            // Execute network upload
            httpClient.newCall(request).execute().use { response ->
                val responseCode = response.code
                val responseBody = response.body?.string().orEmpty()

                if (response.isSuccessful) {
                    var resultPermalink = ""
                    var trackId = 0L
                    if (responseBody.isNotBlank()) {
                        val json = JSONObject(responseBody)
                        resultPermalink = json.optString("permalink_url", "")
                        trackId = json.optLong("id", 0L)
                    }
                    val finalUrl = if (resultPermalink.isNotBlank()) {
                        resultPermalink
                    } else {
                        "https://soundcloud.com/$userSlug/$trackSlug"
                    }
                    onProgress(1.0f)
                    onStatus("Upload concluído!")
                    return@withContext SoundCloudUploadResult(
                        success = true,
                        trackUrl = finalUrl,
                        permalinkUrl = finalUrl,
                        trackId = if (trackId > 0L) trackId else null,
                        errorMessage = null
                    )
                } else {
                    val apiError = try {
                        if (responseBody.isNotBlank()) {
                            JSONObject(responseBody).optString("error", "").ifBlank {
                                JSONObject(responseBody).optString("message", "")
                            }
                        } else ""
                    } catch (_: Exception) {
                        ""
                    }
                    val detail = if (apiError.isNotBlank()) " ($apiError)" else ""
                    Log.e(TAG, "SoundCloud upload rejected with HTTP $responseCode$detail")
                    onStatus("Falha no upload (HTTP $responseCode)")
                    return@withContext SoundCloudUploadResult(
                        success = false,
                        errorMessage = "SoundCloud rejeitou o envio: HTTP $responseCode$detail"
                    )
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "Network error during SoundCloud upload: ${e.message}", e)
            onStatus("Erro de conexão com o SoundCloud")
            SoundCloudUploadResult(
                success = false,
                errorMessage = "Sem conexão com o SoundCloud: ${e.localizedMessage ?: "Erro de rede"}"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Upload failed: ${e.message}", e)
            onStatus("Falha no envio para o SoundCloud")
            SoundCloudUploadResult(
                success = false,
                errorMessage = "Falha no envio para o SoundCloud: ${e.localizedMessage ?: "Erro inesperado"}"
            )
        }
    }

    /**
     * Opens the uploaded track in the SoundCloud app or browser
     */
    fun openTrackInBrowser(context: Context, trackUrl: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Could not open track URL: ${e.message}")
        }
    }

    /**
     * Shares track link to social apps (Telegram, WhatsApp, Twitter, etc.)
     */
    fun shareTrackLink(context: Context, trackTitle: String, trackUrl: String) {
        try {
            val sendIntent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_SUBJECT, "Ouça meu master no SoundCloud: $trackTitle")
                putExtra(Intent.EXTRA_TEXT, "Acabei de masterizar '$trackTitle' no Render DSP Pro e enviei para o SoundCloud!\n\n$trackUrl")
                type = "text/plain"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val shareIntent = Intent.createChooser(sendIntent, "Compartilhar Faixa").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(shareIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Could not launch share chooser: ${e.message}")
        }
    }
}
