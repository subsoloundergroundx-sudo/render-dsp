#include "JamesVacuumTube.h"
#include <vector>
#include <cstddef>

extern "C" {
void *jdsp_vt_create(double fs);
void jdsp_vt_destroy(void *p);
void jdsp_vt_set_gain(void *p, double dbGain);
void jdsp_vt_process(void *p, float *left, float *right, size_t n);
}

JamesVacuumTube::JamesVacuumTube() {
    bypass_ = true;   // desligado por padrão
}

JamesVacuumTube::~JamesVacuumTube() {
    if (tube_) jdsp_vt_destroy(tube_);
}

void JamesVacuumTube::setSampleRate(int sampleRate) {
    sampleRate_ = sampleRate;
    rebuild();
}

void JamesVacuumTube::rebuild() {
    if (tube_) { jdsp_vt_destroy(tube_); tube_ = nullptr; }
    tube_ = jdsp_vt_create((double)sampleRate_);
    if (tube_) jdsp_vt_set_gain(tube_, gainDb_);
    lastRate_ = sampleRate_;
}

void JamesVacuumTube::reset() {
    rebuild();
}

void JamesVacuumTube::setGainDb(double dB) {
    gainDb_ = dB;
    if (tube_) jdsp_vt_set_gain(tube_, dB);
}

void JamesVacuumTube::process(float* buffer, int numFrames) {
    if (isBypassed() || !tube_ || numFrames <= 0) return;

    // buffer intercalado L,R -> separa em dois canais
    std::vector<float> left(numFrames), right(numFrames);
    for (int i = 0; i < numFrames; ++i) {
        left[i]  = buffer[2 * i];
        right[i] = buffer[2 * i + 1];
    }
    jdsp_vt_process(tube_, left.data(), right.data(), (size_t)numFrames);
    for (int i = 0; i < numFrames; ++i) {
        buffer[2 * i]     = left[i];
        buffer[2 * i + 1] = right[i];
    }
}
