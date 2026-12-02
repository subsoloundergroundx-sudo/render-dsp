package com.example.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * AudioDecoder:
 * Decodes compressed audio formats (OGG, AAC, M4A, OPUS, etc.) into standard 16-bit PCM WAV
 * using Android's hardware/software MediaCodec and MediaExtractor APIs.
 */
object AudioDecoder {
    private const val TAG = "AudioDecoder"
    private const val TIMEOUT_US = 5000L

    /**
     * Decodes an audio file or URI into a standard PCM 16-bit WAV file in the cache directory.
     */
    fun decodeToWav(context: Context, sourceFile: File, outputFile: File): Boolean {
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        var fos: FileOutputStream? = null

        try {
            extractor = MediaExtractor()
            extractor.setDataSource(sourceFile.absolutePath)

            var audioTrackIndex = -1
            var format: MediaFormat? = null
            var mime: String? = null

            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val trackMime = trackFormat.getString(MediaFormat.KEY_MIME) ?: ""
                if (trackMime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = trackFormat
                    mime = trackMime
                    break
                }
            }

            if (audioTrackIndex == -1 || format == null || mime == null) {
                Log.e(TAG, "No audio track found in file: ${sourceFile.name}")
                return false
            }

            extractor.selectTrack(audioTrackIndex)

            var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000) else 44100
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1) else 2
            var pcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) format.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            fos = FileOutputStream(outputFile)
            // Write placeholder 44-byte WAV header
            val headerPlaceholder = ByteArray(44)
            fos.write(headerPlaceholder)

            var totalPcmBytes = 0L
            val bufferInfo = MediaCodec.BufferInfo()
            var isExtractorEOS = false
            var isCodecEOS = false
            var stallCount = 0

            while (!isCodecEOS && stallCount < 300) {
                var madeProgress = false
                if (!isExtractorEOS) {
                    val inputBufferIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inputBufferIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputBufferIndex)
                        if (inputBuffer != null) {
                            inputBuffer.clear()
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inputBufferIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                isExtractorEOS = true
                            } else {
                                val presentationTimeUs = extractor.sampleTime
                                codec.queueInputBuffer(inputBufferIndex, 0, sampleSize, presentationTimeUs, 0)
                                extractor.advance()
                            }
                            madeProgress = true
                        }
                    }
                }

                val outputBufferIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                if (outputBufferIndex >= 0) {
                    madeProgress = true
                    val outputBuffer = codec.getOutputBuffer(outputBufferIndex)
                    if (outputBuffer != null && bufferInfo.size > 0) {
                        outputBuffer.position(bufferInfo.offset)
                        outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                        outputBuffer.order(ByteOrder.LITTLE_ENDIAN)

                        if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            val floatBuf = outputBuffer.asFloatBuffer()
                            val floatCount = floatBuf.remaining()
                            val pcmBytes = ByteArray(floatCount * 2)
                            for (i in 0 until floatCount) {
                                val s = (floatBuf.get(i).coerceIn(-1.0f, 1.0f) * 32767.0f).toInt()
                                pcmBytes[i * 2] = (s and 0xFF).toByte()
                                pcmBytes[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                            }
                            fos.write(pcmBytes)
                            totalPcmBytes += pcmBytes.size
                        } else {
                            val chunk = ByteArray(bufferInfo.size)
                            outputBuffer.get(chunk)
                            fos.write(chunk)
                            totalPcmBytes += chunk.size
                        }
                    }
                    codec.releaseOutputBuffer(outputBufferIndex, false)

                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        isCodecEOS = true
                    }
                } else if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    madeProgress = true
                    val newFormat = codec.outputFormat
                    if (newFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = newFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                    }
                    if (newFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = newFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                    }
                    if (newFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        pcmEncoding = newFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                    }
                    Log.d(TAG, "Decoder output format changed: $sampleRate Hz, $channels channels")
                }

                if (madeProgress) {
                    stallCount = 0
                } else if (isExtractorEOS) {
                    stallCount++
                }
            }

            fos.flush()
            fos.close()
            fos = null

            if (totalPcmBytes == 0L) {
                try { if (outputFile.exists()) outputFile.delete() } catch (_: Exception) {}
                return false
            }

            // Write actual WAV header with correct sizes
            writeWavHeader(outputFile, totalPcmBytes, sampleRate, channels, 16)
            Log.d(TAG, "Successfully decoded ${sourceFile.name} to WAV: $totalPcmBytes PCM bytes, $sampleRate Hz, $channels ch")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error decoding audio with MediaCodec: ${e.message}", e)
            try { if (outputFile.exists()) outputFile.delete() } catch (_: Exception) {}
            return false
        } finally {
            try { fos?.close() } catch (ignored: Exception) {}
            try { codec?.stop(); codec?.release() } catch (ignored: Exception) {}
            try { extractor?.release() } catch (ignored: Exception) {}
        }
    }

    private fun writeWavHeader(
        file: File,
        totalAudioLen: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val totalDataLen = totalAudioLen + 36
        val byteRate = (sampleRate * channels * bitsPerSample / 8).toLong()
        val blockAlign = (channels * bitsPerSample / 8)

        val header = ByteArray(44)
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)

        // RIFF header
        buffer.put('R'.code.toByte())
        buffer.put('I'.code.toByte())
        buffer.put('F'.code.toByte())
        buffer.put('F'.code.toByte())
        buffer.putInt(totalDataLen.toInt())
        buffer.put('W'.code.toByte())
        buffer.put('A'.code.toByte())
        buffer.put('V'.code.toByte())
        buffer.put('E'.code.toByte())

        // 'fmt ' chunk
        buffer.put('f'.code.toByte())
        buffer.put('m'.code.toByte())
        buffer.put('t'.code.toByte())
        buffer.put(' '.code.toByte())
        buffer.putInt(16) // Subchunk1Size for PCM
        buffer.putShort(1.toShort()) // AudioFormat 1 = PCM
        buffer.putShort(channels.toShort())
        buffer.putInt(sampleRate)
        buffer.putInt(byteRate.toInt())
        buffer.putShort(blockAlign.toShort())
        buffer.putShort(bitsPerSample.toShort())

        // 'data' chunk
        buffer.put('d'.code.toByte())
        buffer.put('a'.code.toByte())
        buffer.put('t'.code.toByte())
        buffer.put('a'.code.toByte())
        buffer.putInt(totalAudioLen.toInt())

        try {
            val raf = RandomAccessFile(file, "rw")
            raf.seek(0)
            raf.write(header)
            raf.close()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write WAV header", e)
        }
    }
}
