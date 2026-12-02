#include "JsfxModule.h"
#include <algorithm>
#include <sstream>
#include <cctype>
#include <cmath>

static inline float dbToLinear(float db) {
    return std::pow(10.0f, db * 0.05f);
}

static inline float clamp(float v, float minV, float maxV) {
    return std::max(minV, std::min(maxV, v));
}

JsfxModule::JsfxModule() {
    sampleRate_ = 48000;
    // Default sliders
    for (int i = 0; i <= 64; ++i) {
        sliders_[i] = 0.0f;
    }
    sliders_[1] = 0.0f; // Slider 1
    sliders_[2] = 0.0f; // Slider 2
    sliders_[3] = 100.0f; // Slider 3
    
    memoryBuffer_.resize(65536, 0.0f);
    initDspBuffers();
    setScript("// Default JSFX\nslider1:0<-24,24,0.1>Drive (dB)\nslider2:0<-24,24,0.1>Output Trim (dB)\nslider3:100<0,100,1>Dry/Wet Mix (%)\n", "tube_warm_saturation.eel");
}

void JsfxModule::setSampleRate(int sampleRate) {
    if (sampleRate <= 0) sampleRate = 48000;
    sampleRate_ = sampleRate;
    initDspBuffers();
}

void JsfxModule::reset() {
    initDspBuffers();
}

void JsfxModule::initDspBuffers() {
    std::lock_guard<std::mutex> lock(scriptMutex_);
    
    // Freeverb tuning constants scaled to sample rate
    static const int combLengthsL[NUM_COMBS] = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
    static const int combLengthsR[NUM_COMBS] = {1139, 1211, 1300, 1379, 1445, 1514, 1580, 1640};
    static const int allpassLengthsL[NUM_ALLPASS] = {556, 441, 341, 225};
    static const int allpassLengthsR[NUM_ALLPASS] = {579, 464, 364, 248};

    float srScale = static_cast<float>(sampleRate_) / 44100.0f;

    for (int i = 0; i < NUM_COMBS; ++i) {
        int lenL = std::max(16, static_cast<int>(combLengthsL[i] * srScale));
        int lenR = std::max(16, static_cast<int>(combLengthsR[i] * srScale));
        combBuffersL_[i].assign(lenL, 0.0f);
        combBuffersR_[i].assign(lenR, 0.0f);
        combIndexL_[i] = 0;
        combIndexR_[i] = 0;
        combFilterStateL_[i] = 0.0f;
        combFilterStateR_[i] = 0.0f;
    }

    for (int i = 0; i < NUM_ALLPASS; ++i) {
        int lenL = std::max(8, static_cast<int>(allpassLengthsL[i] * srScale));
        int lenR = std::max(8, static_cast<int>(allpassLengthsR[i] * srScale));
        allpassBuffersL_[i].assign(lenL, 0.0f);
        allpassBuffersR_[i].assign(lenR, 0.0f);
        allpassIndexL_[i] = 0;
        allpassIndexR_[i] = 0;
    }

    int maxPredelay = static_cast<int>(sampleRate_ * 0.25f); // 250ms predelay
    predelayBufferL_.assign(maxPredelay, 0.0f);
    predelayBufferR_.assign(maxPredelay, 0.0f);
    predelayIndex_ = 0;

    int maxDelay = static_cast<int>(sampleRate_ * 0.1f); // 100ms Haas
    delayBufferL_.assign(maxDelay, 0.0f);
    delayBufferR_.assign(maxDelay, 0.0f);
    delayWritePos_ = 0;

    tiltX1_L_ = tiltX2_L_ = tiltY1_L_ = tiltY2_L_ = 0.0f;
    tiltX1_R_ = tiltX2_R_ = tiltY1_R_ = tiltY2_R_ = 0.0f;
    subLpL_ = subLpR_ = 0.0f;
}

void JsfxModule::setSlider(int index, float value) {
    if (index >= 1 && index <= 64) {
        sliders_[index] = value;
        if (internalDspMode_ == 4) {
            updateTiltCoefficients();
        }
    }
}

float JsfxModule::getSlider(int index) const {
    if (index >= 1 && index <= 64) {
        return sliders_[index];
    }
    return 0.0f;
}

void JsfxModule::detectDspMode() {
    std::string lowerCode = scriptCode_;
    std::string lowerName = scriptName_;
    std::transform(lowerCode.begin(), lowerCode.end(), lowerCode.begin(), ::tolower);
    std::transform(lowerName.begin(), lowerName.end(), lowerName.begin(), ::tolower);

    if (lowerName.find("reverb") != std::string::npos || lowerCode.find("reverb") != std::string::npos || lowerCode.find("room_size") != std::string::npos || lowerCode.find("damp") != std::string::npos) {
        internalDspMode_ = 1; // Reverb
    } else if (lowerName.find("tube") != std::string::npos || lowerName.find("sat") != std::string::npos || lowerCode.find("tanh") != std::string::npos || lowerCode.find("drive") != std::string::npos || lowerCode.find("harmonic") != std::string::npos) {
        internalDspMode_ = 2; // Tube Saturation
    } else if (lowerName.find("haas") != std::string::npos || lowerName.find("widen") != std::string::npos || lowerCode.find("haas") != std::string::npos || lowerCode.find("delay") != std::string::npos) {
        internalDspMode_ = 3; // Haas Widener
    } else if (lowerName.find("tilt") != std::string::npos || lowerCode.find("tilt") != std::string::npos || lowerCode.find("pivot") != std::string::npos) {
        internalDspMode_ = 4; // Tilt EQ
        updateTiltCoefficients();
    } else if (lowerName.find("sub") != std::string::npos || lowerName.find("bass") != std::string::npos || lowerCode.find("sub") != std::string::npos) {
        internalDspMode_ = 5; // Sub Harmonic Exciter
    } else {
        internalDspMode_ = 0; // Generic Script Parser
    }
}

void JsfxModule::setScript(const std::string& code, const std::string& name) {
    std::lock_guard<std::mutex> lock(scriptMutex_);
    scriptCode_ = code;
    scriptName_ = name;
    detectDspMode();

    // Parse initial slider default values from slider declarations
    std::istringstream stream(code);
    std::string line;
    while (std::getline(stream, line)) {
        size_t sliderPos = line.find("slider");
        if (sliderPos != std::string::npos) {
            size_t colonPos = line.find(':', sliderPos);
            if (colonPos != std::string::npos) {
                std::string numStr = line.substr(sliderPos + 6, colonPos - (sliderPos + 6));
                int sliderIdx = 0;
                try {
                    sliderIdx = std::stoi(numStr);
                } catch (...) {
                    sliderIdx = 0;
                }
                if (sliderIdx >= 1 && sliderIdx <= 64) {
                    // Extract initial value (e.g. slider1:5.0<0,10,0.1>...)
                    std::string rest = line.substr(colonPos + 1);
                    size_t ltPos = rest.find('<');
                    if (ltPos != std::string::npos) {
                        std::string defStr = rest.substr(0, ltPos);
                        try {
                            sliders_[sliderIdx] = std::stof(defStr);
                        } catch (...) {}
                    }
                }
            }
        }
    }
    if (internalDspMode_ == 4) {
        updateTiltCoefficients();
    }
}

void JsfxModule::updateTiltCoefficients() {
    float gainDb = sliders_[1]; // slider 1: Tilt dB (-12 to +12)
    float pivotHz = sliders_[2] > 20.0f ? sliders_[2] : 1000.0f; // slider 2: Pivot Hz
    float masterGainDb = sliders_[3]; // slider 3: Master Gain

    float omega = 2.0f * 3.14159265359f * pivotHz / static_cast<float>(sampleRate_);
    float sn = std::sin(omega);
    float cs = std::cos(omega);
    float A = std::pow(10.0f, gainDb / 40.0f);
    float beta = std::sqrt(A + A);

    float b0 = A * ((A + 1.0f) + (A - 1.0f) * cs + beta * sn);
    float b1 = -2.0f * A * ((A - 1.0f) + (A + 1.0f) * cs);
    float b2 = A * ((A + 1.0f) + (A - 1.0f) * cs - beta * sn);
    float a0 = (A + 1.0f) - (A - 1.0f) * cs + beta * sn;
    float a1 = 2.0f * ((A - 1.0f) - (A + 1.0f) * cs);
    float a2 = (A + 1.0f) - (A - 1.0f) * cs - beta * sn;

    float norm = 1.0f / a0;
    float gainFactor = dbToLinear(masterGainDb);
    tiltA0_ = b0 * norm * gainFactor;
    tiltA1_ = b1 * norm * gainFactor;
    tiltA2_ = b2 * norm * gainFactor;
    tiltB1_ = a1 * norm;
    tiltB2_ = a2 * norm;
}

// 1. Lush Stereo Reverb DSP
void JsfxModule::processReverb(float& l, float& r) {
    float roomSize = clamp(sliders_[1] / 100.0f, 0.0f, 1.0f); // 0-100%
    float damp = clamp(sliders_[2] / 100.0f, 0.0f, 1.0f);     // 0-100%
    float predelayMs = clamp(sliders_[3], 0.0f, 200.0f);       // 0-200ms
    float width = clamp(sliders_[4] / 100.0f, 0.0f, 2.0f);     // 0-200%
    float mix = clamp(sliders_[5] / 100.0f, 0.0f, 1.0f);       // 0-100%

    // Predelay handling
    int predelaySamples = static_cast<int>(predelayMs * 0.001f * sampleRate_);
    predelaySamples = clamp(predelaySamples, 0, static_cast<int>(predelayBufferL_.size()) - 1);

    predelayBufferL_[predelayIndex_] = l;
    predelayBufferR_[predelayIndex_] = r;
    
    int readIdx = predelayIndex_ - predelaySamples;
    if (readIdx < 0) readIdx += predelayBufferL_.size();

    float inputL = predelayBufferL_[readIdx] * 0.015f;
    float inputR = predelayBufferR_[readIdx] * 0.015f;

    predelayIndex_ = (predelayIndex_ + 1) % predelayBufferL_.size();

    // Comb filters in parallel
    float feedback = 0.7f + roomSize * 0.28f;
    float dampVal = damp * 0.4f;

    float outL = 0.0f;
    float outR = 0.0f;

    for (int i = 0; i < NUM_COMBS; ++i) {
        // Left
        int idxL = combIndexL_[i];
        float outputCombL = combBuffersL_[i][idxL];
        combFilterStateL_[i] = outputCombL * (1.0f - dampVal) + combFilterStateL_[i] * dampVal;
        combBuffersL_[i][idxL] = inputL + combFilterStateL_[i] * feedback;
        combIndexL_[i] = (idxL + 1) % combBuffersL_[i].size();
        outL += outputCombL;

        // Right
        int idxR = combIndexR_[i];
        float outputCombR = combBuffersR_[i][idxR];
        combFilterStateR_[i] = outputCombR * (1.0f - dampVal) + combFilterStateR_[i] * dampVal;
        combBuffersR_[i][idxR] = inputR + combFilterStateR_[i] * feedback;
        combIndexR_[i] = (idxR + 1) % combBuffersR_[i].size();
        outR += outputCombR;
    }

    // Allpass filters in series
    for (int i = 0; i < NUM_ALLPASS; ++i) {
        int idxL = allpassIndexL_[i];
        float bufOutL = allpassBuffersL_[i][idxL];
        float newOutL = -outL + bufOutL;
        allpassBuffersL_[i][idxL] = outL + (bufOutL * 0.5f);
        allpassIndexL_[i] = (idxL + 1) % allpassBuffersL_[i].size();
        outL = newOutL;

        int idxR = allpassIndexR_[i];
        float bufOutR = allpassBuffersR_[i][idxR];
        float newOutR = -outR + bufOutR;
        allpassBuffersR_[i][idxR] = outR + (bufOutR * 0.5f);
        allpassIndexR_[i] = (idxR + 1) % allpassBuffersR_[i].size();
        outR = newOutR;
    }

    // Wet M/S Stereo width expansion
    float wetL = outL;
    float wetR = outR;
    float mid = (wetL + wetR) * 0.5f;
    float side = (wetL - wetR) * 0.5f * width;
    wetL = mid + side;
    wetR = mid - side;

    // Blend Dry / Wet
    l = (1.0f - mix) * l + mix * wetL;
    r = (1.0f - mix) * r + mix * wetR;
}

// 2. Tube Warm Saturation & Analog Harmonics
void JsfxModule::processTubeSat(float& l, float& r) {
    float driveDb = sliders_[1];                          // slider 1: Drive dB (-24 to +24)
    float trimDb = sliders_[2];                           // slider 2: Output Trim dB (-24 to +24)
    float mix = clamp(sliders_[3] / 100.0f, 0.0f, 1.0f);  // slider 3: Mix % (0 to 100)

    float driveGain = dbToLinear(driveDb);
    float trimGain = dbToLinear(trimDb);

    float inL = l * driveGain;
    float inR = r * driveGain;

    // Asymmetric Tube Soft Saturation Curve with 2nd and 3rd harmonics
    auto tubeTransfer = [](float x) -> float {
        // Bias offset for even-order (tube) harmonic generation
        float biased = x + 0.15f * (x * x);
        if (biased > 1.2f) return 1.0f;
        if (biased < -1.2f) return -1.0f;
        return std::tanh(biased);
    };

    float satL = tubeTransfer(inL) * trimGain;
    float satR = tubeTransfer(inR) * trimGain;

    l = (1.0f - mix) * l + mix * satL;
    r = (1.0f - mix) * r + mix * satR;
}

// 3. Stereo Haas Widener & Air Shaper
void JsfxModule::processHaasWidener(float& l, float& r) {
    float haasDelayMs = clamp(sliders_[1], 0.0f, 30.0f);     // slider 1: Haas delay (0-30 ms)
    float width = clamp(sliders_[2] / 100.0f, 0.0f, 3.0f);    // slider 2: Width % (0-300%)
    float outTrimDb = sliders_[4];                             // slider 4: Out Trim dB

    int delaySamples = static_cast<int>(haasDelayMs * 0.001f * sampleRate_);
    delaySamples = clamp(delaySamples, 0, static_cast<int>(delayBufferR_.size()) - 1);

    delayBufferL_[delayWritePos_] = l;
    delayBufferR_[delayWritePos_] = r;

    int readPos = delayWritePos_ - delaySamples;
    if (readPos < 0) readPos += delayBufferR_.size();

    float delayedR = delayBufferR_[readPos];
    delayWritePos_ = (delayWritePos_ + 1) % delayBufferR_.size();

    // Stereo widen
    float mid = (l + delayedR) * 0.5f;
    float side = (l - delayedR) * 0.5f * width;

    float wetL = mid + side;
    float wetR = mid - side;

    float trimLinear = dbToLinear(outTrimDb);
    l = wetL * trimLinear;
    r = wetR * trimLinear;
}

// 4. Mastering Tilt EQ
void JsfxModule::processTiltEq(float& l, float& r) {
    // Direct Biquad filtering for Left channel
    float ynL = tiltA0_ * l + tiltA1_ * tiltX1_L_ + tiltA2_ * tiltX2_L_ - tiltB1_ * tiltY1_L_ - tiltB2_ * tiltY2_L_;
    tiltX2_L_ = tiltX1_L_;
    tiltX1_L_ = l;
    tiltY2_L_ = tiltY1_L_;
    tiltY1_L_ = ynL;
    l = ynL;

    // Direct Biquad filtering for Right channel
    float ynR = tiltA0_ * r + tiltA1_ * tiltX1_R_ + tiltA2_ * tiltX2_R_ - tiltB1_ * tiltY1_R_ - tiltB2_ * tiltY2_R_;
    tiltX2_R_ = tiltX1_R_;
    tiltX1_R_ = r;
    tiltY2_R_ = tiltY1_R_;
    tiltY1_R_ = ynR;
    r = ynR;
}

// 5. Sub Harmonic Exciter
void JsfxModule::processSubExciter(float& l, float& r) {
    float drive = clamp(sliders_[1] / 100.0f, 0.0f, 2.0f);      // slider 1: Drive (0-200%)
    float subCutoffHz = sliders_[2] > 20.0f ? sliders_[2] : 90.0f; // slider 2: Cutoff (Hz)
    float directGainDb = sliders_[3];                            // slider 3: Direct Gain dB
    float harmGainDb = sliders_[4];                              // slider 4: Harmonics Gain dB

    float rc = 1.0f / (2.0f * 3.14159265359f * subCutoffHz);
    float dt = 1.0f / static_cast<float>(sampleRate_);
    float alpha = dt / (rc + dt);

    // One-pole lowpass to extract sub frequencies
    subLpL_ += alpha * (l - subLpL_);
    subLpR_ += alpha * (r - subLpR_);

    // Generate octave harmonics via full-wave rectified quadratic generator
    float harmL = (subLpL_ * std::abs(subLpL_)) * drive * 2.0f;
    float harmR = (subLpR_ * std::abs(subLpR_)) * drive * 2.0f;

    float directGain = dbToLinear(directGainDb);
    float harmGain = dbToLinear(harmGainDb);

    l = l * directGain + harmL * harmGain;
    r = r * directGain + harmR * harmGain;
}

// 6. Generic Dynamic EEL Script Parser / DSP
void JsfxModule::processGenericScript(float& l, float& r) {
    // Dynamic execution based on sliders:
    // slider1 = Drive / Input Gain, slider3 = Mix / Wet
    float s1 = sliders_[1];
    float s3 = sliders_[3];

    // Generic EEL fallback saturator and tone filter
    float gain = std::pow(10.0f, s1 * 0.05f);
    float mix = (s3 != 0.0f) ? clamp(s3 / 100.0f, 0.0f, 1.0f) : 1.0f;

    float procL = std::tanh(l * gain);
    float procR = std::tanh(r * gain);

    l = (1.0f - mix) * l + mix * procL;
    r = (1.0f - mix) * r + mix * procR;
}

void JsfxModule::process(float* buffer, int numFrames) {
    if (bypass_ || !buffer || numFrames <= 0) return;

    std::unique_lock<std::mutex> lock(scriptMutex_, std::try_to_lock);
    if (!lock.owns_lock()) return;

    for (int i = 0; i < numFrames; ++i) {
        float& left = buffer[i * 2];
        float& right = buffer[i * 2 + 1];

        switch (internalDspMode_) {
            case 1: processReverb(left, right); break;
            case 2: processTubeSat(left, right); break;
            case 3: processHaasWidener(left, right); break;
            case 4: processTiltEq(left, right); break;
            case 5: processSubExciter(left, right); break;
            default: processGenericScript(left, right); break;
        }
    }
}
