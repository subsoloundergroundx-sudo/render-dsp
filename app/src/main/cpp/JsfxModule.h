#pragma once

#include "DspModule.h"
#include <string>
#include <vector>
#include <unordered_map>
#include <mutex>
#include <cmath>
#include <memory>

class JsfxModule : public DspModule {
public:
    JsfxModule();
    ~JsfxModule() override = default;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    void setSlider(int index, float value);
    float getSlider(int index) const;
    void setScript(const std::string& code, const std::string& name);

private:
    std::mutex scriptMutex_;
    std::string scriptCode_;
    std::string scriptName_;
    
    // Sliders state (1-indexed, up to 64 sliders)
    float sliders_[65] = {0.0f};

    // Detected DSP Mode (0=Generic Interpreter, 1=Reverb, 2=Tube Sat, 3=Haas Widener, 4=Tilt EQ, 5=Sub Exciter)
    int internalDspMode_ = 0;

    // --- State variables for DSP algorithms ---
    // Reverb state (Freeverb / Schroeder matrix)
    static constexpr int NUM_COMBS = 8;
    static constexpr int NUM_ALLPASS = 4;
    std::vector<float> combBuffersL_[NUM_COMBS];
    std::vector<float> combBuffersR_[NUM_COMBS];
    int combIndexL_[NUM_COMBS] = {0};
    int combIndexR_[NUM_COMBS] = {0};
    float combFilterStateL_[NUM_COMBS] = {0.0f};
    float combFilterStateR_[NUM_COMBS] = {0.0f};
    std::vector<float> allpassBuffersL_[NUM_ALLPASS];
    std::vector<float> allpassBuffersR_[NUM_ALLPASS];
    int allpassIndexL_[NUM_ALLPASS] = {0};
    int allpassIndexR_[NUM_ALLPASS] = {0};
    std::vector<float> predelayBufferL_;
    std::vector<float> predelayBufferR_;
    int predelayIndex_ = 0;

    // Haas / Delay state
    std::vector<float> delayBufferL_;
    std::vector<float> delayBufferR_;
    int delayWritePos_ = 0;

    // Tilt EQ / Filter state
    float tiltA0_ = 1.0f, tiltA1_ = 0.0f, tiltA2_ = 0.0f;
    float tiltB1_ = 0.0f, tiltB2_ = 0.0f;
    float tiltX1_L_ = 0.0f, tiltX2_L_ = 0.0f, tiltY1_L_ = 0.0f, tiltY2_L_ = 0.0f;
    float tiltX1_R_ = 0.0f, tiltX2_R_ = 0.0f, tiltY1_R_ = 0.0f, tiltY2_R_ = 0.0f;

    // Sub Harmonic Exciter state
    float subLpL_ = 0.0f;
    float subLpR_ = 0.0f;

    // Generic AST / Expression Interpreter variables
    std::unordered_map<std::string, float> vars_;
    std::vector<float> memoryBuffer_;

    void initDspBuffers();
    void detectDspMode();
    void updateTiltCoefficients();

    // Process specific models
    void processReverb(float& l, float& r);
    void processTubeSat(float& l, float& r);
    void processHaasWidener(float& l, float& r);
    void processTiltEq(float& l, float& r);
    void processSubExciter(float& l, float& r);
    void processGenericScript(float& l, float& r);
};
