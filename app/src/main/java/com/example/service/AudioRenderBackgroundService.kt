package com.example.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import kotlinx.coroutines.*
import java.io.File

/**
 * AudioRenderBackgroundService:
 * Android Foreground Service para Renderização Offline em Segundo Plano com Máxima Prioridade.
 *
 * Otimizações de Segundo Plano e Pós-Processamento:
 * - CPU WakeLock dedicado (PARTIAL_WAKE_LOCK) que previne Doze Mode e suspensão do SO durante o render e pós-processamento.
 * - Priorização Linux da Thread de Áudio (THREAD_PRIORITY_URGENT_AUDIO).
 * - Notificação em tempo real de Foreground com barra de progresso.
 * - Bip sonoro profissional de estúdio (AudioTrack / ToneGenerator / Ringtone) ao concluir a renderização.
 * - Vibração haptic dupla e notificação final com ações seguras (FileProvider) para reprodução e compartilhamento.
 * - Tratamento de erros seguro no background, informando o usuário via notificação caso ocorra falha.
 */
class AudioRenderBackgroundService : Service() {

    companion object {
        private const val TAG = "AudioRenderBgService"
        const val PROGRESS_CHANNEL_ID = "render_progress_channel"
        const val COMPLETE_CHANNEL_ID = "render_complete_channel"
        const val ERROR_CHANNEL_ID = "render_error_channel"
        const val NOTIFICATION_PROGRESS_ID = 3001
        const val NOTIFICATION_COMPLETE_ID = 3002
        const val NOTIFICATION_ERROR_ID = 3003

        const val ACTION_START_RENDER = "com.example.service.action.START_RENDER"
        const val ACTION_UPDATE_PROGRESS = "com.example.service.action.UPDATE_PROGRESS"
        const val ACTION_RENDER_COMPLETE = "com.example.service.action.RENDER_COMPLETE"
        const val ACTION_RENDER_ERROR = "com.example.service.action.RENDER_ERROR"
        const val ACTION_CANCEL_RENDER = "com.example.service.action.CANCEL_RENDER"

        const val EXTRA_FILE_NAME = "extra_file_name"
        const val EXTRA_FILE_PATH = "extra_file_path"
        const val EXTRA_URI_STRING = "extra_uri_string"
        const val EXTRA_FORMAT = "extra_format"
        const val EXTRA_PROGRESS = "extra_progress"
        const val EXTRA_STEP_LABEL = "extra_step_label"
        const val EXTRA_ETA_TEXT = "extra_eta_text"
        const val EXTRA_SAMPLE_RATE = "extra_sample_rate"
        const val EXTRA_BIT_DEPTH = "extra_bit_depth"
        const val EXTRA_ERROR_MESSAGE = "extra_error_message"

        fun startService(context: Context, fileName: String, format: String) {
            try {
                val intent = Intent(context, AudioRenderBackgroundService::class.java).apply {
                    action = ACTION_START_RENDER
                    putExtra(EXTRA_FILE_NAME, fileName)
                    putExtra(EXTRA_FORMAT, format)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not startForegroundService: ${e.message}")
            }
        }

        fun updateProgress(
            context: Context,
            progress: Float,
            stepLabel: String,
            etaText: String = ""
        ) {
            try {
                val intent = Intent(context, AudioRenderBackgroundService::class.java).apply {
                    action = ACTION_UPDATE_PROGRESS
                    putExtra(EXTRA_PROGRESS, progress)
                    putExtra(EXTRA_STEP_LABEL, stepLabel)
                    putExtra(EXTRA_ETA_TEXT, etaText)
                }
                context.startService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Could not update progress in service: ${e.message}")
            }
        }

        fun notifyCompletion(
            context: Context,
            file: File?,
            displayFileName: String,
            format: String,
            sampleRate: Int,
            bitDepth: Int,
            outputUri: Uri? = null
        ) {
            try {
                val intent = Intent(context, AudioRenderBackgroundService::class.java).apply {
                    action = ACTION_RENDER_COMPLETE
                    putExtra(EXTRA_FILE_NAME, displayFileName)
                    putExtra(EXTRA_FILE_PATH, file?.absolutePath ?: "")
                    putExtra(EXTRA_URI_STRING, outputUri?.toString() ?: "")
                    putExtra(EXTRA_FORMAT, format)
                    putExtra(EXTRA_SAMPLE_RATE, sampleRate)
                    putExtra(EXTRA_BIT_DEPTH, bitDepth)
                }
                // The service is already running as a foreground service.
                // Using startService delivers ACTION_RENDER_COMPLETE safely without triggering
                // ForegroundServiceDidNotStartInTimeException.
                context.startService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Could not dispatch notifyCompletion: ${e.message}")
                playCompletionBip(context)
            }
        }

        fun notifyError(context: Context, errorMessage: String) {
            try {
                val intent = Intent(context, AudioRenderBackgroundService::class.java).apply {
                    action = ACTION_RENDER_ERROR
                    putExtra(EXTRA_ERROR_MESSAGE, errorMessage)
                }
                context.startService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Could not notify error: ${e.message}")
            }
        }

        fun stopService(context: Context) {
            try {
                val intent = Intent(context, AudioRenderBackgroundService::class.java).apply {
                    action = ACTION_CANCEL_RENDER
                }
                context.startService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Could not stop service: ${e.message}")
            }
        }

        /**
         * Emite um bip de notificação seguro usando RingtoneManager sem instanciar AudioTrack/ToneGenerator de baixo nível.
         * Evita o erro nativo do Android AudioTrack (EVENT_MORE_DATA / callback -1).
         */
        fun playCompletionBip(context: Context) {
            try {
                val appCtx = context.applicationContext
                val alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
                val ringtone = RingtoneManager.getRingtone(appCtx, alertUri) ?: return
                ringtone.play()
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    try {
                        if (ringtone.isPlaying) {
                            ringtone.stop()
                        }
                    } catch (_: Throwable) {}
                }, 1200L)
            } catch (e: Throwable) {
                Log.w(TAG, "Notification beep unavailable: ${e.message}")
            }
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var notificationManager: NotificationManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var pendingStopJob: Job? = null
    private var activeFileName: String = "Master Audio"
    private var activeFormat: String = "WAV"
    private var isCompleted: Boolean = false

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannels()
        acquireWakeLock()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY

        when (action) {
            ACTION_START_RENDER -> {
                pendingStopJob?.cancel()
                pendingStopJob = null
                activeFileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: "Master Audio"
                activeFormat = intent.getStringExtra(EXTRA_FORMAT) ?: "WAV"
                isCompleted = false
                acquireWakeLock()
                startForegroundRenderNotification(0f, "Iniciando renderização em segundo plano...", "")
            }
            ACTION_UPDATE_PROGRESS -> {
                if (!isCompleted) {
                    pendingStopJob?.cancel()
                    pendingStopJob = null
                    val p = intent.getFloatExtra(EXTRA_PROGRESS, 0f)
                    val step = intent.getStringExtra(EXTRA_STEP_LABEL) ?: "Processando Cadeia DSP..."
                    val eta = intent.getStringExtra(EXTRA_ETA_TEXT) ?: ""
                    updateForegroundNotification(p, step, eta)
                }
            }
            ACTION_RENDER_COMPLETE -> {
                isCompleted = true
                val fileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: activeFileName
                val filePath = intent.getStringExtra(EXTRA_FILE_PATH) ?: ""
                val uriStr = intent.getStringExtra(EXTRA_URI_STRING) ?: ""
                val format = intent.getStringExtra(EXTRA_FORMAT) ?: activeFormat
                val sampleRate = intent.getIntExtra(EXTRA_SAMPLE_RATE, 48000)
                val bitDepth = intent.getIntExtra(EXTRA_BIT_DEPTH, 24)
                handleRenderComplete(fileName, filePath, uriStr, format, sampleRate, bitDepth)
            }
            ACTION_RENDER_ERROR -> {
                isCompleted = true
                val errorMsg = intent.getStringExtra(EXTRA_ERROR_MESSAGE) ?: "Erro desconhecido na renderização"
                handleRenderError(errorMsg)
            }
            ACTION_CANCEL_RENDER -> {
                stopSelf()
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "RenderDSP:AudioRenderWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire(45 * 60 * 1000L) // 45 minutes max safety timeout
            }
            Log.i(TAG, "✓ CPU WakeLock acquired for background render.")
        } catch (e: Exception) {
            Log.w(TAG, "Could not acquire WakeLock: ${e.message}")
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
                Log.i(TAG, "CPU WakeLock released.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing WakeLock: ${e.message}")
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // 1. Progress Channel: Silent so it doesn't chime on every update
            val progressChannel = NotificationChannel(
                PROGRESS_CHANNEL_ID,
                "Renderização de Áudio (Progresso)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progresso em tempo real da renderização de áudio em segundo plano"
                enableLights(false)
                enableVibration(false)
                setShowBadge(false)
            }

            // 2. Completion Channel: High importance with Sound & Vibration for the BIP
            val completeChannel = NotificationChannel(
                COMPLETE_CHANNEL_ID,
                "Renderização Concluída (Alerta)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificação com som (bip) e vibração ao finalizar a renderização"
                enableLights(true)
                lightColor = Color.GREEN
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 180, 100, 240)
                setShowBadge(true)
                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .build()
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), audioAttributes)
            }

            // 3. Error Channel
            val errorChannel = NotificationChannel(
                ERROR_CHANNEL_ID,
                "Erros de Renderização",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas de erro durante a renderização em segundo plano"
                enableLights(true)
                lightColor = Color.RED
                enableVibration(true)
                setShowBadge(true)
            }

            notificationManager.createNotificationChannel(progressChannel)
            notificationManager.createNotificationChannel(completeChannel)
            notificationManager.createNotificationChannel(errorChannel)
        }
    }

    private fun buildPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getActivity(this, 0, intent, flags)
    }

    private fun startForegroundRenderNotification(progress: Float, step: String, eta: String) {
        val notification = createProgressNotification(progress, step, eta)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_PROGRESS_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_PROGRESS_ID, notification)
        }
    }

    private fun updateForegroundNotification(progress: Float, step: String, eta: String) {
        val notification = createProgressNotification(progress, step, eta)
        notificationManager.notify(NOTIFICATION_PROGRESS_ID, notification)
    }

    private fun createProgressNotification(progress: Float, step: String, eta: String): Notification {
        val percent = (progress * 100).toInt().coerceIn(0, 100)
        val contentText = if (eta.isNotBlank()) "$step • $eta" else step

        val cancelIntent = Intent(this, AudioRenderBackgroundService::class.java).apply {
            action = ACTION_CANCEL_RENDER
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE else PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, PROGRESS_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Renderizando Áudio Master ($percent%)")
            .setContentText(contentText)
            .setSubText("$activeFileName • $activeFormat")
            .setProgress(100, percent, progress <= 0.02f)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(buildPendingIntent())
            .setColor(0xFF22C55E.toInt())
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancelar", cancelPendingIntent)
            .build()
    }

    private fun handleRenderComplete(
        fileName: String,
        filePath: String,
        uriStr: String,
        format: String,
        sampleRate: Int,
        bitDepth: Int
    ) {
        Log.i(TAG, "✓ Background Render Completed: $fileName ($filePath)")

        // 1. Play Studio BIP immediately
        try {
            playCompletionBip(this)
        } catch (t: Throwable) {
            Log.w(TAG, "Notice: could not play audio BIP: ${t.message}")
        }

        // 2. Trigger Haptic Vibration feedback
        try {
            triggerVibration()
        } catch (t: Throwable) {
            Log.w(TAG, "Notice: could not trigger vibration: ${t.message}")
        }

        // 3. Detach foreground mode safely so completion notification stays in status bar
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_DETACH)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(false)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Could not detach foreground notification: ${t.message}")
        }

        // 4. Resolve safe URI via FileProvider or Content Uri
        val targetUri: Uri? = try {
            if (uriStr.isNotBlank()) {
                Uri.parse(uriStr)
            } else if (filePath.isNotBlank()) {
                val f = File(filePath)
                if (f.exists()) {
                    FileProvider.getUriForFile(this, "${packageName}.fileprovider", f)
                } else null
            } else null
        } catch (e: Exception) {
            Log.w(TAG, "Could not obtain content URI for notification actions: ${e.message}")
            null
        }

        // Open/Play Action
        val openPending = if (targetUri != null) {
            val mime = when (format.lowercase()) {
                "mp3" -> "audio/mpeg"
                "flac" -> "audio/flac"
                else -> "audio/wav"
            }
            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(targetUri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PendingIntent.getActivity(
                this,
                2,
                openIntent,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE else PendingIntent.FLAG_UPDATE_CURRENT
            )
        } else null

        // Share Action
        val sharePending = if (targetUri != null) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/*"
                putExtra(Intent.EXTRA_STREAM, targetUri)
                putExtra(Intent.EXTRA_TEXT, "Master exportado com Render DSP Pro: $fileName")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PendingIntent.getActivity(
                this,
                3,
                Intent.createChooser(shareIntent, "Compartilhar Áudio Master"),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE else PendingIntent.FLAG_UPDATE_CURRENT
            )
        } else null

        val rateLabel = "${sampleRate / 1000}kHz"
        val completeNotification = NotificationCompat.Builder(this, COMPLETE_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("✓ Renderização Concluída!")
            .setContentText("$fileName ($format • $rateLabel • ${bitDepth}-bit)")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Seu áudio master foi processado e salvo com sucesso em segundo plano com prioridade máxima.\nArquivo: $fileName\nFormato: $format ($rateLabel, $bitDepth-bit)")
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(buildPendingIntent())
            .setColor(0xFF22C55E.toInt())
            .apply {
                if (openPending != null) {
                    addAction(android.R.drawable.ic_media_play, "Ouvir", openPending)
                }
                if (sharePending != null) {
                    addAction(android.R.drawable.ic_menu_share, "Compartilhar", sharePending)
                }
            }
            .build()

        notificationManager.notify(NOTIFICATION_COMPLETE_ID, completeNotification)

        // Keep WakeLock for 3 seconds to guarantee the audio BIP finishes playing
        // before releasing the lock and cleanly stopping the service.
        pendingStopJob?.cancel()
        pendingStopJob = serviceScope.launch {
            delay(3000)
            releaseWakeLock()
            stopSelf()
        }
    }

    private fun handleRenderError(errorMessage: String) {
        Log.e(TAG, "Background Render Error: $errorMessage")
        stopForeground(STOP_FOREGROUND_REMOVE)

        val errorNotification = NotificationCompat.Builder(this, ERROR_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("⚠ Erro na Renderização")
            .setContentText(errorMessage)
            .setStyle(NotificationCompat.BigTextStyle().bigText("Ocorreu uma falha durante o processamento em segundo plano:\n$errorMessage"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setAutoCancel(true)
            .setContentIntent(buildPendingIntent())
            .setColor(Color.RED)
            .build()

        notificationManager.notify(NOTIFICATION_ERROR_ID, errorNotification)

        pendingStopJob?.cancel()
        pendingStopJob = serviceScope.launch {
            delay(3000)
            releaseWakeLock()
            stopSelf()
        }
    }

    private fun triggerVibration() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 160, 80, 220), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        VibrationEffect.createWaveform(longArrayOf(0, 160, 80, 220), -1)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(longArrayOf(0, 160, 80, 220), -1)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Vibration feedback unavailable: ${e.message}")
        }
    }
}
