#define DR_WAV_IMPLEMENTATION
#include "dr_wav.h"

#define DR_MP3_IMPLEMENTATION
#include "dr_mp3.h"

#define DR_FLAC_IMPLEMENTATION
#include "dr_flac.h"

#include "shine_mp3.h"

#include "AudioFileManager.h"
#include <algorithm>
#include <android/log.h>
#include <fstream>
#include <cstring>
#include <cmath>

#define TAG "AudioFileManager"

bool AudioFileManager::loadFileMultiChannel(const std::string& path, std::vector<float>& outInterleavedBuffer, int& outSampleRate, int& outChannels) {
    size_t dotPos = path.find_last_of('.');
    std::string ext = (dotPos != std::string::npos) ? path.substr(dotPos + 1) : "";
    std::transform(ext.begin(), ext.end(), ext.begin(), ::tolower);

    float* pSampleData = nullptr;
    unsigned int channels = 0;
    unsigned int sampleRate = 0;
    drwav_uint64 totalPCMFrameCount = 0;
    bool isDrAllocated = false;

    if (ext == "wav" || ext == "irs") {
        // .wav or .irs (JamesDSP / Viper4Android Impulse Response WAV format)
        pSampleData = drwav_open_file_and_read_pcm_frames_f32(path.c_str(), &channels, &sampleRate, &totalPCMFrameCount, nullptr);
        if (pSampleData) {
            isDrAllocated = true;
        } else {
            // Fallback: Check if it's a raw PCM / float dump with .irs or .wav extension
            std::ifstream file(path, std::ios::binary | std::ios::ate);
            if (file.is_open()) {
                std::streamsize fileSize = file.tellg();
                file.seekg(0, std::ios::beg);
                if (fileSize > 44) {
                    // Skip possible corrupted header and try raw 16-bit or 32-bit float
                    size_t numFloats = fileSize / sizeof(float);
                    if (numFloats > 0) {
                        outInterleavedBuffer.resize(numFloats);
                        file.read(reinterpret_cast<char*>(outInterleavedBuffer.data()), numFloats * sizeof(float));
                        outSampleRate = 48000;
                        outChannels = 2;
                        return true;
                    }
                }
            }
        }
    } else if (ext == "flac" || ext == "flc") {
        pSampleData = drflac_open_file_and_read_pcm_frames_f32(path.c_str(), &channels, &sampleRate, &totalPCMFrameCount, nullptr);
        if (pSampleData) isDrAllocated = true;
    } else if (ext == "mp3") {
        drmp3_config config;
        drmp3_uint64 mp3FrameCount;
        pSampleData = drmp3_open_file_and_read_pcm_frames_f32(path.c_str(), &config, &mp3FrameCount, nullptr);
        if (pSampleData) {
            channels = config.channels;
            sampleRate = config.sampleRate;
            totalPCMFrameCount = mp3FrameCount;
            isDrAllocated = true;
        }
    } else if (ext == "bin") {
        // Raw float/PCM dump: standard JamesDSP / DSP engine binary impulse dump
        // Binary files may either have a 16-byte header [uint32 magic, uint32 sampleRate, uint32 channels, uint32 numFrames]
        // or be pure raw IEEE 754 32-bit float stereo/mono stream.
        std::ifstream file(path, std::ios::binary | std::ios::ate);
        if (file.is_open()) {
            std::streamsize fileSize = file.tellg();
            file.seekg(0, std::ios::beg);
            if (fileSize >= 16) {
                uint32_t header[4];
                file.read(reinterpret_cast<char*>(header), 16);
                // Magic check: 'JIR0' (0x3052494A) or reasonable sample rates (44100, 48000, 88200, 96000, 192000)
                if (header[1] >= 8000 && header[1] <= 384000 && header[2] >= 1 && header[2] <= 8) {
                    sampleRate = header[1];
                    channels = header[2];
                    totalPCMFrameCount = header[3];
                    uint64_t samplesToRead64 = static_cast<uint64_t>(totalPCMFrameCount) * static_cast<uint64_t>(channels);
                    uint64_t maxAvailFloats = static_cast<uint64_t>(fileSize - 16) / sizeof(float);
                    if (samplesToRead64 > 0 && samplesToRead64 <= maxAvailFloats) {
                        size_t samplesToRead = static_cast<size_t>(samplesToRead64);
                        outInterleavedBuffer.resize(samplesToRead);
                        file.read(reinterpret_cast<char*>(outInterleavedBuffer.data()), samplesToRead * sizeof(float));
                        outSampleRate = sampleRate;
                        outChannels = channels;
                        return true;
                    }
                    return false;
                }
            }

            // Raw IEEE 32-bit float array without header (assume 48kHz stereo or mono)
            if (fileSize > 0) {
                file.seekg(0, std::ios::beg);
                size_t totalFloats = static_cast<size_t>(fileSize) / sizeof(float);
                if (totalFloats > 0) {
                    outInterleavedBuffer.resize(totalFloats);
                    file.read(reinterpret_cast<char*>(outInterleavedBuffer.data()), totalFloats * sizeof(float));
                    outSampleRate = 48000;
                    outChannels = 2; // Default stereo interleaved
                    return true;
                }
            }
        }
    } else {
        // Fallback: try drwav, then drflac
        pSampleData = drwav_open_file_and_read_pcm_frames_f32(path.c_str(), &channels, &sampleRate, &totalPCMFrameCount, nullptr);
        if (pSampleData) {
            isDrAllocated = true;
            ext = "wav";
        } else {
            pSampleData = drflac_open_file_and_read_pcm_frames_f32(path.c_str(), &channels, &sampleRate, &totalPCMFrameCount, nullptr);
            if (pSampleData) {
                isDrAllocated = true;
                ext = "flac";
            }
        }
    }

    if (pSampleData == nullptr || totalPCMFrameCount == 0) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "Failed to load audio file: %s", path.c_str());
        return false;
    }

    outSampleRate = sampleRate;
    outChannels = channels;
    outInterleavedBuffer.assign(pSampleData, pSampleData + (totalPCMFrameCount * channels));

    if (isDrAllocated) {
        if (ext == "wav" || ext == "irs") drwav_free(pSampleData, nullptr);
        else if (ext == "mp3") drmp3_free(pSampleData, nullptr);
        else if (ext == "flac" || ext == "flc") drflac_free(pSampleData, nullptr);
    }

    __android_log_print(ANDROID_LOG_INFO, TAG, "Loaded MultiChannel %s: %d Hz, %d channels, %llu frames",
                        path.c_str(), outSampleRate, outChannels, totalPCMFrameCount);
    return true;
}

bool AudioFileManager::loadFile(const std::string& path, std::vector<float>& outBuffer, int& outSampleRate, int& outChannels) {
    std::vector<float> multiBuf;
    int sr = 48000;
    int ch = 2;
    if (!loadFileMultiChannel(path, multiBuf, sr, ch) || ch <= 0 || multiBuf.empty()) {
        return false;
    }

    outSampleRate = sr;
    outChannels = 2;
    size_t numFrames = multiBuf.size() / static_cast<size_t>(ch);

    // Convert to interleaved stereo (2 channels) for unified DSP chain processing
    if (ch == 1) {
        outBuffer.resize(numFrames * 2);
        for (size_t i = 0; i < numFrames; ++i) {
            float s = multiBuf[i];
            outBuffer[i * 2] = s;
            outBuffer[i * 2 + 1] = s;
        }
    } else if (ch == 2) {
        outBuffer = std::move(multiBuf);
    } else {
        // Multi-channel (>2): downmix/extract first 2 channels
        outBuffer.resize(numFrames * 2);
        for (size_t i = 0; i < numFrames; ++i) {
            outBuffer[i * 2] = multiBuf[i * ch];
            outBuffer[i * 2 + 1] = multiBuf[i * ch + 1];
        }
    }

    return true;
}

static inline float preserveCeiling(float s) {
    if (!std::isfinite(s)) return 0.0f;
    if (s > 1.0f) {
        return 1.0f - std::exp(-(s - 1.0f)) * 0.0001f;
    } else if (s < -1.0f) {
        return -(1.0f - std::exp(-(-s - 1.0f)) * 0.0001f);
    }
    return s;
}

bool AudioFileManager::saveWav(const std::string& path, const std::vector<float>& buffer, int sampleRate, int channels, int bitDepth) {
    if (buffer.empty() || channels <= 0 || sampleRate <= 0) return false;

    drwav_data_format format;
    format.container = drwav_container_riff;
    format.channels = channels;
    format.sampleRate = sampleRate;

    drwav wav;
    drwav_uint64 framesWritten = 0;
    size_t numFrames = buffer.size() / channels;
    const size_t CHUNK_FRAMES = 8192;

    if (bitDepth == 16) {
        format.format = DR_WAVE_FORMAT_PCM;
        format.bitsPerSample = 16;
        if (!drwav_init_file_write(&wav, path.c_str(), &format, nullptr)) return false;
        
        std::vector<int16_t> pcm16(CHUNK_FRAMES * channels);
        for (size_t f = 0; f < numFrames; f += CHUNK_FRAMES) {
            size_t framesInChunk = std::min(CHUNK_FRAMES, numFrames - f);
            size_t samplesInChunk = framesInChunk * channels;
            size_t baseIdx = f * channels;
            for (size_t i = 0; i < samplesInChunk; ++i) {
                float s = preserveCeiling(buffer[baseIdx + i]);
                s = std::max(-1.0f, std::min(1.0f, s));
                pcm16[i] = static_cast<int16_t>(s * 32767.0f);
            }
            framesWritten += drwav_write_pcm_frames(&wav, framesInChunk, pcm16.data());
        }
    } else if (bitDepth == 24) {
        format.format = DR_WAVE_FORMAT_PCM;
        format.bitsPerSample = 24;
        if (!drwav_init_file_write(&wav, path.c_str(), &format, nullptr)) return false;
        
        std::vector<uint8_t> pcm24(CHUNK_FRAMES * channels * 3);
        for (size_t f = 0; f < numFrames; f += CHUNK_FRAMES) {
            size_t framesInChunk = std::min(CHUNK_FRAMES, numFrames - f);
            size_t baseIdx = f * channels;
            for (size_t i = 0; i < framesInChunk * channels; ++i) {
                float s = preserveCeiling(buffer[baseIdx + i]);
                s = std::max(-1.0f, std::min(1.0f, s));
                int32_t val = static_cast<int32_t>(s * 8388607.0f);
                pcm24[i * 3]     = static_cast<uint8_t>(val & 0xFF);
                pcm24[i * 3 + 1] = static_cast<uint8_t>((val >> 8) & 0xFF);
                pcm24[i * 3 + 2] = static_cast<uint8_t>((val >> 16) & 0xFF);
            }
            framesWritten += drwav_write_pcm_frames(&wav, framesInChunk, pcm24.data());
        }
    } else {
        format.format = DR_WAVE_FORMAT_IEEE_FLOAT;
        format.bitsPerSample = 32;
        if (!drwav_init_file_write(&wav, path.c_str(), &format, nullptr)) return false;
        std::vector<float> cleanFloat(CHUNK_FRAMES * channels);
        for (size_t f = 0; f < numFrames; f += CHUNK_FRAMES) {
            size_t framesInChunk = std::min(CHUNK_FRAMES, numFrames - f);
            size_t samplesInChunk = framesInChunk * channels;
            size_t baseIdx = f * channels;
            for (size_t i = 0; i < samplesInChunk; ++i) {
                float s = buffer[baseIdx + i];
                cleanFloat[i] = std::isfinite(s) ? s : 0.0f;
            }
            framesWritten += drwav_write_pcm_frames(&wav, framesInChunk, cleanFloat.data());
        }
    }

    drwav_uninit(&wav);
    return framesWritten == numFrames;
}

static uint8_t flac_crc8(const uint8_t *data, size_t len) {
    uint8_t crc = 0;
    while (len--) {
        crc ^= *data++;
        for (int i = 0; i < 8; ++i) {
            crc = (crc & 0x80) ? (crc << 1) ^ 0x07 : (crc << 1);
        }
    }
    return crc;
}

static uint16_t flac_crc16(const uint8_t *data, size_t len) {
    uint16_t crc = 0;
    while (len--) {
        crc ^= ((uint16_t)(*data++)) << 8;
        for (int i = 0; i < 8; ++i) {
            crc = (crc & 0x8000) ? (crc << 1) ^ 0x8005 : (crc << 1);
        }
    }
    return crc;
}

struct FlacBitWriter {
    std::vector<uint8_t> bytes;
    uint32_t bitBuf = 0;
    int bitCount = 0;

    void writeBits(uint32_t val, int bits) {
        if (bits <= 0) return;
        bitBuf = (bitBuf << bits) | (val & ((bits == 32) ? 0xFFFFFFFFU : ((1U << bits) - 1)));
        bitCount += bits;
        while (bitCount >= 8) {
            bitCount -= 8;
            bytes.push_back(static_cast<uint8_t>((bitBuf >> bitCount) & 0xFF));
        }
    }

    void flushToByte() {
        if (bitCount > 0) {
            bitBuf <<= (8 - bitCount);
            bytes.push_back(static_cast<uint8_t>(bitBuf & 0xFF));
            bitBuf = 0;
            bitCount = 0;
        }
    }
};

bool AudioFileManager::saveFlac(const std::string& path, const std::vector<float>& buffer, int sampleRate, int channels, int bitDepth) {
    if (buffer.empty() || channels <= 0 || sampleRate <= 0) return false;

    std::ofstream outFile(path, std::ios::binary);
    if (!outFile.is_open()) return false;

    int actualBits = (bitDepth == 16) ? 16 : 24; // Standard FLAC supports 16 or 24-bit
    size_t numFrames = buffer.size() / channels;

    // 1. FLAC Stream Marker (4 bytes: "fLaC")
    outFile.write("fLaC", 4);

    // 2. Metadata Block Header: 0x80 (last block flag | type 0 = STREAMINFO), length 34 bytes
    uint8_t metaHeader[4] = { 0x80, 0x00, 0x00, 0x22 };
    outFile.write(reinterpret_cast<const char*>(metaHeader), 4);

    // 3. STREAMINFO Data (34 bytes)
    std::vector<uint8_t> streamInfo(34, 0);
    uint16_t blockSize = 4096;
    streamInfo[0] = (blockSize >> 8) & 0xFF; // min block size
    streamInfo[1] = blockSize & 0xFF;
    streamInfo[2] = (blockSize >> 8) & 0xFF; // max block size
    streamInfo[3] = blockSize & 0xFF;
    // Bytes 4..9: min/max frame size (0 = unknown)

    uint64_t sr20 = static_cast<uint64_t>(sampleRate & 0xFFFFF);
    uint64_t ch3 = static_cast<uint64_t>((channels - 1) & 0x07);
    uint64_t bps5 = static_cast<uint64_t>((actualBits - 1) & 0x1F);
    uint64_t total36 = static_cast<uint64_t>(numFrames & 0xFFFFFFFFFLL);

    uint64_t packed = (sr20 << 44) | (ch3 << 41) | (bps5 << 36) | total36;
    for (int i = 0; i < 8; ++i) {
        streamInfo[10 + i] = static_cast<uint8_t>((packed >> (56 - i * 8)) & 0xFF);
    }
    // Bytes 18..33: MD5 zeros (allowed by FLAC spec)
    outFile.write(reinterpret_cast<const char*>(streamInfo.data()), 34);

    // 4. Audio Frames
    uint32_t frameIndex = 0;
    for (size_t framePos = 0; framePos < numFrames; framePos += blockSize) {
        size_t curBlockSize = std::min(static_cast<size_t>(blockSize), numFrames - framePos);
        FlacBitWriter bw;

        // Sync code (14 bits)
        bw.writeBits(0x3FFE, 14);
        bw.writeBits(0, 1); // reserved
        bw.writeBits(0, 1); // blocking strategy: 0 (fixed)

        // Block size code (4 bits)
        if (curBlockSize == 4096) {
            bw.writeBits(12, 4); // 1100 = 4096
        } else {
            bw.writeBits(7, 4);  // 0111 = 16-bit custom blocksize at end of header
        }

        // Sample rate code (4 bits)
        uint32_t srCode = 0;
        if (sampleRate == 88200) srCode = 1;
        else if (sampleRate == 176400) srCode = 2;
        else if (sampleRate == 192000) srCode = 3;
        else if (sampleRate == 8000) srCode = 4;
        else if (sampleRate == 16000) srCode = 5;
        else if (sampleRate == 22050) srCode = 6;
        else if (sampleRate == 24000) srCode = 7;
        else if (sampleRate == 32000) srCode = 8;
        else if (sampleRate == 44100) srCode = 9;
        else if (sampleRate == 48000) srCode = 10;
        else if (sampleRate == 96000) srCode = 11;
        bw.writeBits(srCode, 4);

        // Channel assignment (4 bits)
        if (channels == 1) {
            bw.writeBits(0, 4); // mono
        } else {
            bw.writeBits(1, 4); // stereo independent (left, right)
        }

        // Sample size code (3 bits)
        if (actualBits == 16) {
            bw.writeBits(4, 3); // 100
        } else {
            bw.writeBits(6, 3); // 110 (24-bit)
        }

        bw.writeBits(0, 1); // reserved

        // Frame number UTF-8
        uint32_t fn = frameIndex++;
        if (fn < 0x80) {
            bw.writeBits(fn, 8);
        } else if (fn < 0x800) {
            bw.writeBits(0xC0 | (fn >> 6), 8);
            bw.writeBits(0x80 | (fn & 0x3F), 8);
        } else if (fn < 0x10000) {
            bw.writeBits(0xE0 | (fn >> 12), 8);
            bw.writeBits(0x80 | ((fn >> 6) & 0x3F), 8);
            bw.writeBits(0x80 | (fn & 0x3F), 8);
        } else {
            bw.writeBits(0xF0 | (fn >> 18), 8);
            bw.writeBits(0x80 | ((fn >> 12) & 0x3F), 8);
            bw.writeBits(0x80 | ((fn >> 6) & 0x3F), 8);
            bw.writeBits(0x80 | (fn & 0x3F), 8);
        }

        if (curBlockSize != 4096) {
            bw.writeBits(static_cast<uint32_t>(curBlockSize - 1), 16);
        }

        bw.flushToByte();

        // Header CRC-8
        uint8_t crc8 = flac_crc8(bw.bytes.data(), bw.bytes.size());
        bw.writeBits(crc8, 8);

        // Subframes for each channel (SUBFRAME_VERBATIM)
        for (int ch = 0; ch < channels; ++ch) {
            bw.writeBits(0, 1); // zero bit
            bw.writeBits(1, 6); // 000001 = SUBFRAME_VERBATIM
            bw.writeBits(0, 1); // wasted bits flag = 0

            for (size_t s = 0; s < curBlockSize; ++s) {
                size_t idx = (framePos + s) * channels + ch;
                float sampleF = preserveCeiling(buffer[idx]);
                sampleF = std::max(-1.0f, std::min(1.0f, sampleF));
                if (actualBits == 16) {
                    int32_t s16 = static_cast<int32_t>(sampleF * 32767.0f);
                    bw.writeBits(static_cast<uint32_t>(s16), 16);
                } else {
                    int32_t s24 = static_cast<int32_t>(sampleF * 8388607.0f);
                    bw.writeBits(static_cast<uint32_t>(s24), 24);
                }
            }
        }

        bw.flushToByte();

        // Frame CRC-16
        uint16_t crc16 = flac_crc16(bw.bytes.data(), bw.bytes.size());
        bw.writeBits(crc16 >> 8, 8);
        bw.writeBits(crc16 & 0xFF, 8);

        outFile.write(reinterpret_cast<const char*>(bw.bytes.data()), bw.bytes.size());
    }

    outFile.close();
    __android_log_print(ANDROID_LOG_INFO, TAG, "Saved Studio FLAC (%d-bit, %d Hz, %d ch): %s", actualBits, sampleRate, channels, path.c_str());
    return true;
}

bool AudioFileManager::saveMp3(const std::string& path, const std::vector<float>& buffer, int sampleRate, int channels, int bitrateKbps) {
    if (buffer.empty() || channels <= 0 || sampleRate <= 0) return false;

    shine_config_t config;
    shine_set_config_mpeg_defaults(&config.mpeg);
    config.wave.samplerate = sampleRate;
    config.wave.channels = (channels == 1) ? PCM_MONO : PCM_STEREO;
    config.mpeg.mode = (channels == 1) ? MONO : STEREO;
    config.mpeg.bitr = (bitrateKbps > 0) ? bitrateKbps : 320; // Default High Quality 320 kbps

    if (shine_check_config(config.wave.samplerate, config.mpeg.bitr) < 0) {
        config.mpeg.bitr = 320;
        if (shine_check_config(config.wave.samplerate, config.mpeg.bitr) < 0) {
            config.mpeg.bitr = 256;
            if (shine_check_config(config.wave.samplerate, config.mpeg.bitr) < 0) {
                config.mpeg.bitr = 192;
            }
        }
    }

    shine_t s = shine_initialise(&config);
    if (!s) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "Failed to initialize Shine MP3 encoder");
        return false;
    }

    FILE* fp = fopen(path.c_str(), "wb");
    if (!fp) {
        shine_close(s);
        return false;
    }

    int samplesPerPass = shine_samples_per_pass(s);
    size_t numFrames = buffer.size() / channels;

    int written = 0;
    size_t framePos = 0;
    std::vector<int16_t> blockBuffer(samplesPerPass * channels, 0);

    while (framePos < numFrames) {
        size_t framesInBlock = std::min(static_cast<size_t>(samplesPerPass), numFrames - framePos);
        size_t baseIdx = framePos * channels;
        for (size_t i = 0; i < framesInBlock * channels; ++i) {
            float sample = preserveCeiling(buffer[baseIdx + i]);
            sample = std::max(-1.0f, std::min(1.0f, sample));
            blockBuffer[i] = static_cast<int16_t>(sample * 32767.0f);
        }
        for (size_t i = framesInBlock * channels; i < blockBuffer.size(); ++i) {
            blockBuffer[i] = 0;
        }

        unsigned char* data = shine_encode_buffer_interleaved(s, blockBuffer.data(), &written);
        if (written > 0 && data) {
            fwrite(data, 1, written, fp);
        }
        framePos += framesInBlock;
    }

    unsigned char* flushed = shine_flush(s, &written);
    if (written > 0 && flushed) {
        fwrite(flushed, 1, written, fp);
    }

    fclose(fp);
    shine_close(s);
    __android_log_print(ANDROID_LOG_INFO, TAG, "Saved High Quality MP3 (%d kbps, %d Hz, %d ch): %s", config.mpeg.bitr, sampleRate, channels, path.c_str());
    return true;
}

bool AudioFileManager::saveAudio(const std::string& path, const std::vector<float>& buffer, int sampleRate, int channels, int bitDepth) {
    size_t dotPos = path.find_last_of('.');
    std::string ext = (dotPos != std::string::npos) ? path.substr(dotPos + 1) : "";
    std::transform(ext.begin(), ext.end(), ext.begin(), ::tolower);

    if (ext == "mp3") {
        return saveMp3(path, buffer, sampleRate, channels, 320);
    } else if (ext == "flac" || ext == "flc") {
        return saveFlac(path, buffer, sampleRate, channels, bitDepth);
    } else {
        return saveWav(path, buffer, sampleRate, channels, bitDepth);
    }
}

