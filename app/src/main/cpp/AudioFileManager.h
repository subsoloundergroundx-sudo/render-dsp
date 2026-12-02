#pragma once

#include <string>
#include <vector>

class AudioFileManager {
public:
    // Loads audio preserving original multichannel count (1 = Mono, 2 = Stereo, 4 = Quad / True Stereo, etc.)
    static bool loadFileMultiChannel(const std::string& path, std::vector<float>& outInterleavedBuffer, int& outSampleRate, int& outChannels);

    // Standard stereo loader for track/mastering playback
    static bool loadFile(const std::string& path, std::vector<float>& outBuffer, int& outSampleRate, int& outChannels);
    static bool saveWav(const std::string& path, const std::vector<float>& buffer, int sampleRate, int channels, int bitDepth = 32);
    static bool saveFlac(const std::string& path, const std::vector<float>& buffer, int sampleRate, int channels, int bitDepth = 24);
    static bool saveMp3(const std::string& path, const std::vector<float>& buffer, int sampleRate, int channels, int bitrateKbps = 320);
    static bool saveAudio(const std::string& path, const std::vector<float>& buffer, int sampleRate, int channels, int bitDepth = 32);
};
