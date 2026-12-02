package com.example.util

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.DspNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import kotlin.math.min

data class AdpReferenceResult(
    val success: Boolean,
    val displayName: String,
    val curveDb32: FloatArray = FloatArray(32)
)

/**
 * Decodes local MP3, WAV, M4A, AAC, FLAC or OGG files via MediaExtractor + MediaCodec
 * (with native AudioFileManager fallback) and extracts the exact 32-band tonal target
 * curve inside AdaptiveEqModule.
 */
object AdpReferenceAnalyzer {

    private const val MAX_ANALYZE_SECONDS = 60

    suspend fun importReferenceTrack(
        context: Context,
        uri: Uri,
        slotId: Int
    ): AdpReferenceResult = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val decoded = decodeViaMediaCodec(context, uri)
        if (decoded != null && decoded.first.size >= 1024) {
            val (samples, sr) = decoded
            val ok = try {
                DspNative.withInstance(24, slotId) {
                    DspNative.analyzeAdaptiveEqReferencePcm(samples, samples.size, sr)
                }
            } catch (_: Throwable) {
                false
            }
            if (ok) {
                val extracted = FloatArray(32)
                try {
                    DspNative.withInstance(24, slotId) {
                        DspNative.getAdaptiveEqReferenceCurve(extracted)
                    }
                } catch (_: Throwable) {}
                return@withContext AdpReferenceResult(true, displayName, extracted)
            }
        }

        // Fallback: copy to cache and decode with native AudioFileManager (WAV/MP3/FLAC)
        val ext = displayName.substringAfterLast('.', "audio").lowercase()
        val tempFile = File(context.cacheDir, "adp_ref_temp.$ext")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }
            val ok = DspNative.withInstance(24, slotId) {
                DspNative.analyzeAdaptiveEqReferenceFile(tempFile.absolutePath)
            }
            if (ok) {
                val extracted = FloatArray(32)
                DspNative.withInstance(24, slotId) {
                    DspNative.getAdaptiveEqReferenceCurve(extracted)
                }
                return@withContext AdpReferenceResult(true, displayName, extracted)
            }
        } catch (_: Throwable) {
        } finally {
            try {
                if (tempFile.exists()) tempFile.delete()
            } catch (_: Throwable) {}
        }

        AdpReferenceResult(false, displayName)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        } catch (_: Throwable) {}
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Referência"
    }

    private fun decodeViaMediaCodec(context: Context, uri: Uri): Pair<FloatArray, Int>? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var trackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (trackIndex < 0 || trackFormat == null) return null
            extractor.selectTrack(trackIndex)

            val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            } else {
                48000
            }
            var channelCount = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else {
                2
            }
            var pcmEncoding = if (trackFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                trackFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }

            // Skip past initial 4 seconds on long tracks (> 25s) so intros don't dominate
            val durationUs = if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                trackFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }
            if (durationUs > 25_000_000L) {
                extractor.seekTo(4_000_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            val maxSamples = sampleRate * MAX_ANALYZE_SECONDS
            val monoList = ArrayList<Float>(min(maxSamples, sampleRate * 15))
            val bufferInfo = MediaCodec.BufferInfo()
            var isInputEos = false
            var isOutputEos = false
            val timeoutUs = 10_000L
            var stallCount = 0

            while (!isOutputEos && monoList.size < maxSamples && stallCount < 300) {
                var madeProgress = false
                if (!isInputEos) {
                    val inIdx = codec.dequeueInputBuffer(timeoutUs)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                isInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                            madeProgress = true
                        }
                    }
                }

                var outIdx = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                while (outIdx >= 0 || outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    madeProgress = true
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = newFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    } else if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)

                            if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                val fb = outBuf.asFloatBuffer()
                                val count = fb.remaining()
                                var i = 0
                                while (i + channelCount <= count && monoList.size < maxSamples) {
                                    var sum = 0f
                                    for (c in 0 until channelCount) {
                                        sum += fb.get(i + c)
                                    }
                                    monoList.add(sum / channelCount)
                                    i += channelCount
                                }
                            } else {
                                val sb = outBuf.asShortBuffer()
                                val count = sb.remaining()
                                var i = 0
                                while (i + channelCount <= count && monoList.size < maxSamples) {
                                    var sum = 0f
                                    for (c in 0 until channelCount) {
                                        sum += sb.get(i + c) / 32768.0f
                                    }
                                    monoList.add(sum / channelCount)
                                    i += channelCount
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            isOutputEos = true
                            break
                        }
                    }
                    outIdx = codec.dequeueOutputBuffer(bufferInfo, 0)
                }

                if (madeProgress) {
                    stallCount = 0
                } else if (isInputEos) {
                    stallCount++
                }
            }

            if (monoList.size < 1024) return null
            val outArr = FloatArray(monoList.size)
            for (i in monoList.indices) {
                outArr[i] = monoList[i]
            }
            return Pair(outArr, sampleRate)
        } catch (_: Throwable) {
            return null
        } finally {
            try { codec?.stop() } catch (_: Throwable) {}
            try { codec?.release() } catch (_: Throwable) {}
            try { extractor.release() } catch (_: Throwable) {}
        }
    }
}
