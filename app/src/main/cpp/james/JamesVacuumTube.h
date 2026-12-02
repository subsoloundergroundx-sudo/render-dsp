#pragma once
#include "../DspModule.h"

// Vacuum Tube (saturação/"gordura") do James DSP. Desligado por padrão.
class JamesVacuumTube : public DspModule {
public:
    JamesVacuumTube();
    ~JamesVacuumTube() override;

    void process(float* buffer, int numFrames) override;
    void setSampleRate(int sampleRate) override;
    void reset() override;

    // Faixa do James: -3 dB a +12 dB
    void setGainDb(double dB);

private:
    void* tube_ = nullptr;   // VacuumTube* (ponte C)
    int lastRate_ = 0;
    double gainDb_ = 0.0;
    void rebuild();
};
