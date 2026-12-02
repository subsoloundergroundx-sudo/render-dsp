#pragma once
#include "../DspModule.h"
#include "fast_math.h"
#include "param_smoother.h"
#include "voicing_profile.h"
#include "sidechain_detector.h"
#include "gain_computer.h"
#include "ballistics.h"
#include "lookahead_delay.h"
#include "smart_analyzer.h"
#include "saturator.h"
#include "midside_processor.h"
#include "meter_bank.h"
#include <atomic>
#include <vector>

namespace ultimate_comp {

enum ParamId : int {
    P_INPUT_GAIN_DB = 0,
    P_THRESHOLD_DB = 1,
    P_RATIO = 2,
    P_AUTO_RATIO = 3,
    P_ATTACK_MS = 4,
    P_AUTO_RECOVERY = 5,
    P_RELEASE_MS = 6,
    P_LOOKAHEAD_MS = 7,
    P_LOOKAHEAD_SAFE = 8,
    P_VOICING = 9,
    P_SATURATION_DRIVE = 10,
    P_MIX_PARALLEL = 11,
    P_STEREO_LINK = 12,
    P_MS_MODE = 13,
    P_SIDE_THR_OFFSET_DB = 14,
    P_STEREO_WIDTH = 15,
    P_MONO_GUARD = 16,
    P_MONO_FREQ_HZ = 17,
    P_SC_HPF_HZ = 18,
    P_AUTO_GAIN = 19,
    P_OUTPUT_GAIN_DB = 20,
    P_SAFETY_CEILING = 21,
    P_HQ_OVERSAMPLING = 22,
    P_BYPASS = 23,
    P_LINEAR_PHASE_4 = 24,
    P_COUNT = 25
};

class UltimateComp : public DspModule {
public:
    UltimateComp();
    void prepare(float sr, int maxBlock);
    void setSampleRate(int sampleRate) override {
        if (sampleRate <= 0 || std::abs(sr_ - static_cast<float>(sampleRate)) < 0.5f) return;
        prepare(static_cast<float>(sampleRate), 2048);
    }
    void reset() override;
    void process(float* buffer, int numFrames) override;
    void processPlanar(float* L, float* R, int n);

    void setParam(int id, float v);
    float getParam(int id) const;
    const UIMetrics& getMetrics() const { return meters_.getMetrics(); }
    int getLatencySamples() const;

private:
    float sr_ = 48000.0f;
    int maxBlock_ = 2048;
    std::atomic<float> params_[P_COUNT];

    ParamSmoother inGainSm_;
    ParamSmoother outGainSm_;
    ParamSmoother mixSm_;
    ParamSmoother widthSm_;
    ParamSmoother bypassSm_;

    SidechainDetector detL_, detR_;
    Ballistics balL_, balR_;
    LookaheadDelay audioDelay_;
    LookaheadDelay dryDelay_;
    SlidingWindowMax grWindowL_, grWindowR_;
    SmartAnalyzer smart_;
    Saturator saturator_;
    MidSideProcessor msProc_;
    MeterBank meters_;

    std::vector<float> planarL_, planarR_, dryL_, dryR_;
    float prevGrL_ = 0.0f, prevGrR_ = 0.0f;
    float autoGainDb_ = 0.0f;
    float preRms_ = 0.0f, postRms_ = 0.0f;
};

} // namespace ultimate_comp
