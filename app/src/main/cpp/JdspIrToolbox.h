/*
 * Original James DSP source (GPLv3):
 *   JdspImpResToolbox.c
 * Ported for Render DSP Pro:
 *   - Cepstral Minimum-Phase Reconstruction (mps) via radix-2 Discrete Hartley Transform
 *   - Start/End threshold trimming (checkStartEnd, with negative-peak & index-0 fixes)
 *   - Circular shift, peak normalization, tonal magnitude curve & waveform peak extraction
 */
#ifndef JDSP_IR_TOOLBOX_H
#define JDSP_IR_TOOLBOX_H

#ifdef __cplusplus
extern "C" {
#endif

enum {
    JDSP_IR_PROC_ORIGINAL = 0,
    JDSP_IR_PROC_TRIM_CUTS = 1,
    JDSP_IR_PROC_MIN_PHASE = 2
};

unsigned int jdsp_ir_upper_pow2(unsigned int v);
void jdsp_ir_bit_reversal_tbl(unsigned int *dst, unsigned int n);
void jdsp_ir_sin_half_tbl(float *dst, unsigned int n);
void jdsp_ir_discrete_hartley(float *A, const unsigned int nPoints, const float *sinTab);

/* Minimum-Phase Reconstruction via real cepstrum (FHT) */
int jdsp_ir_compute_mps(const float *in, float *out, unsigned int len, float threshDb);

/* Silence/threshold trim across N channels (fixes negative peak and sample-0 sentinel bugs) */
void jdsp_ir_check_start_end(
    float * const *signal,
    int channels,
    int nsamples,
    float normalizedDbCutoff1,
    float normalizedDbCutoff2,
    int range[2]
);

void jdsp_ir_circshift(float *x, int n, int k);

/* Peak-safe normalization across all channels preserving stereo balance */
void jdsp_ir_normalize(float **channels, int numChannels, unsigned int numSamples, float targetPeakLinear);

/*
 * Extract full IR signature for UI & telemetry:
 * - outSpectrumDb[0..numSpecBins-1]: log-spaced 20 Hz..Nyquist magnitude response in dB (relative to mean midband)
 * - outWaveMin/Max[0..numWavePts-1]: peak-normalized min/max envelope
 * - outStats[0..3]: [peakDb, rmsDb, spectralCentroidHz, decayTailMs]
 */
void jdsp_ir_analyze_profile(
    const float *irL,
    const float *irR,
    unsigned int len,
    int sampleRate,
    float *outSpectrumDb,
    int numSpecBins,
    float *outWaveMin,
    float *outWaveMax,
    int numWavePts,
    float *outStats
);

#ifdef __cplusplus
}
#endif

#endif /* JDSP_IR_TOOLBOX_H */
