/*
 * Original James DSP source (GPLv3):
 *   JdspImpResToolbox.c
 * Ported & fixed for Render DSP Pro:
 *   - Kept radix-2 DIT Fast Hartley Transform (LLdiscreteHartleyFloat) & cepstral mps()
 *   - Fixed negative-peak abs bug and sample-0 sentinel bug in checkStartEnd()
 *   - Added spectral magnitude response curve (20Hz-20kHz) & waveform envelope extractor
 */
#include "JdspIrToolbox.h"
#include <float.h>
#include <math.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

static unsigned int jdsp_ilog2(unsigned int v)
{
    unsigned int i = 0;
    while (v > 1) {
        ++i;
        v >>= 1;
    }
    return i;
}

static unsigned int jdsp_rev_bits(unsigned int x, unsigned int bits)
{
    unsigned int y = 0;
    while (bits--) {
        y = (y + y) + (x & 1u);
        x >>= 1;
    }
    return y;
}

unsigned int jdsp_ir_upper_pow2(unsigned int v)
{
    if (v <= 1u) return 1u;
    v--;
    v |= v >> 1;
    v |= v >> 2;
    v |= v >> 4;
    v |= v >> 8;
    v |= v >> 16;
    v++;
    return v;
}

void jdsp_ir_bit_reversal_tbl(unsigned int *dst, unsigned int n)
{
    unsigned int bits = jdsp_ilog2(n);
    for (unsigned int i = 0; i < n; ++i) {
        dst[i] = jdsp_rev_bits(i, bits);
    }
}

void jdsp_ir_sin_half_tbl(float *dst, unsigned int n)
{
    const double twopi_over_n = 6.283185307179586476925286766559 / (double)n;
    for (unsigned int i = 0; i < n; ++i) {
        dst[i] = (float)sin(twopi_over_n * (double)i);
    }
}

void jdsp_ir_discrete_hartley(float *A, const unsigned int nPoints, const float *sinTab)
{
    if (nPoints < 4) return;
    unsigned int i, j, n, n2, theta_inc, nptDiv2;
    float alpha, beta;

    /* Stage 1 and 2 (2 and 4 points) */
    for (i = 0; i < nPoints; i += 4) {
        const float x0 = A[i];
        const float x1 = A[i + 1];
        const float x2 = A[i + 2];
        const float x3 = A[i + 3];
        const float y0 = x0 + x1;
        const float y1 = x0 - x1;
        const float y2 = x2 + x3;
        const float y3 = x2 - x3;
        A[i] = y0 + y2;
        A[i + 2] = y0 - y2;
        A[i + 1] = y1 + y3;
        A[i + 3] = y1 - y3;
    }

    if (nPoints < 8) return;

    /* Stage 3 (8 points) */
    for (i = 0; i < nPoints; i += 8) {
        alpha = A[i];
        beta = A[i + 4];
        A[i] = alpha + beta;
        A[i + 4] = alpha - beta;
        alpha = A[i + 2];
        beta = A[i + 6];
        A[i + 2] = alpha + beta;
        A[i + 6] = alpha - beta;
        alpha = A[i + 1];
        const float beta1 = 0.70710678118654752440084436210485f * (A[i + 5] + A[i + 7]);
        const float beta2 = 0.70710678118654752440084436210485f * (A[i + 5] - A[i + 7]);
        A[i + 1] = alpha + beta1;
        A[i + 5] = alpha - beta1;
        alpha = A[i + 3];
        A[i + 3] = alpha + beta2;
        A[i + 7] = alpha - beta2;
    }

    n = 16;
    n2 = 8;
    theta_inc = nPoints >> 4;
    nptDiv2 = nPoints >> 2;
    while (n <= nPoints) {
        for (i = 0; i < nPoints; i += n) {
            unsigned int theta = theta_inc;
            const unsigned int n4 = n2 >> 1;
            alpha = A[i];
            beta = A[i + n2];
            A[i] = alpha + beta;
            A[i + n2] = alpha - beta;
            alpha = A[i + n4];
            beta = A[i + n2 + n4];
            A[i + n4] = alpha + beta;
            A[i + n2 + n4] = alpha - beta;
            for (j = 1; j < n4; j++) {
                float sinval = sinTab[theta];
                float cosval = sinTab[theta + nptDiv2];
                float alpha1 = A[i + j];
                float alpha2 = A[i - j + n2];
                float beta1 = A[i + j + n2] * cosval + A[i - j + n] * sinval;
                float beta2 = A[i + j + n2] * sinval - A[i - j + n] * cosval;
                theta += theta_inc;
                A[i + j] = alpha1 + beta1;
                A[i + j + n2] = alpha1 - beta1;
                A[i - j + n2] = alpha2 + beta2;
                A[i - j + n] = alpha2 - beta2;
            }
        }
        n <<= 1;
        n2 <<= 1;
        theta_inc >>= 1;
    }
}

int jdsp_ir_compute_mps(const float *in, float *out, unsigned int len, float threshDb)
{
    if (!in || !out || len == 0) return 0;

    /* Use at least 2x zero-padding (and min 64) to minimize time-aliasing in cepstral liftering */
    unsigned int fftLen = jdsp_ir_upper_pow2(len * 2u);
    if (fftLen < 64u) fftLen = 64u;
    if (fftLen > 524288u) fftLen = jdsp_ir_upper_pow2(len);

    const unsigned int halfLen = fftLen >> 1;
    const unsigned int halfLenWdc = halfLen + 1u;
    const float threshold = powf(10.0f, threshDb / 20.0f);
    const float logThreshold = logf(threshold);
    const float normalizeGain = 1.0f / (float)fftLen;

    unsigned int *bitRev = (unsigned int *)malloc(fftLen * sizeof(unsigned int));
    float *sineTab = (float *)malloc(fftLen * sizeof(float));
    float *padded = (float *)malloc(fftLen * sizeof(float));
    float *cepstrum = (float *)malloc(fftLen * sizeof(float));
    if (!bitRev || !sineTab || !padded || !cepstrum) {
        free(bitRev);
        free(sineTab);
        free(padded);
        free(cepstrum);
        return 0;
    }

    jdsp_ir_bit_reversal_tbl(bitRev, fftLen);
    jdsp_ir_sin_half_tbl(sineTab, fftLen);

    unsigned int i;
    for (i = 0; i < len && i < fftLen; ++i) {
        padded[bitRev[i]] = in[i];
    }
    for (; i < fftLen; ++i) {
        padded[bitRev[i]] = 0.0f;
    }

    jdsp_ir_discrete_hartley(padded, fftLen, sineTab);

    float mag = fabsf(padded[0]);
    cepstrum[0] = (mag < threshold) ? logThreshold : logf(mag);
    for (i = 1; i < halfLenWdc; ++i) {
        unsigned int symIdx = fftLen - i;
        float lR = (padded[i] + padded[symIdx]) * 0.5f;
        float lI = (padded[i] - padded[symIdx]) * 0.5f;
        mag = hypotf(lR, lI);
        float logMag = (mag < threshold) ? logThreshold : logf(mag);
        cepstrum[bitRev[i]] = logMag;
        if (i != symIdx) {
            cepstrum[bitRev[symIdx]] = logMag;
        }
    }

    jdsp_ir_discrete_hartley(cepstrum, fftLen, sineTab);

    padded[0] = cepstrum[0] * normalizeGain;
    padded[bitRev[halfLen]] = cepstrum[halfLen] * normalizeGain;
    for (i = 1; i < halfLen; ++i) {
        padded[bitRev[i]] = (cepstrum[i] + cepstrum[fftLen - i]) * normalizeGain;
        padded[bitRev[fftLen - i]] = 0.0f;
    }

    jdsp_ir_discrete_hartley(padded, fftLen, sineTab);

    cepstrum[0] = expf(padded[0]);
    for (i = 1; i < halfLenWdc; ++i) {
        unsigned int symIdx = fftLen - i;
        float lR = (padded[i] + padded[symIdx]) * 0.5f;
        float lI = (padded[i] - padded[symIdx]) * 0.5f;
        float eR = expf(lR);
        float re = eR * cosf(lI);
        float im = eR * sinf(lI);
        cepstrum[bitRev[i]] = re + im;
        if (i != symIdx) {
            cepstrum[bitRev[symIdx]] = re - im;
        }
    }

    jdsp_ir_discrete_hartley(cepstrum, fftLen, sineTab);

    for (i = 0; i < len; ++i) {
        out[i] = cepstrum[i] * normalizeGain;
    }

    free(bitRev);
    free(sineTab);
    free(padded);
    free(cepstrum);
    return 1;
}

void jdsp_ir_check_start_end(
    float * const *signal,
    int channels,
    int nsamples,
    float normalizedDbCutoff1,
    float normalizedDbCutoff2,
    int range[2]
)
{
    if (!signal || channels <= 0 || nsamples <= 0) {
        range[0] = 0;
        range[1] = nsamples;
        return;
    }

    float maxPeak = 0.0f;
    for (int i = 0; i < channels; ++i) {
        if (!signal[i]) continue;
        for (int j = 0; j < nsamples; ++j) {
            float v = fabsf(signal[i][j]);
            if (v > maxPeak) {
                maxPeak = v;
            }
        }
    }
    if (maxPeak < FLT_EPSILON) {
        range[0] = 0;
        range[1] = nsamples;
        return;
    }

    const float invMax = 1.0f / maxPeak;
    const float linGain1 = powf(10.0f, normalizedDbCutoff1 / 20.0f);
    const float linGain2 = powf(10.0f, normalizedDbCutoff2 / 20.0f);

    int earliestStart = nsamples;
    int latestEnd = -1;

    for (int i = 0; i < channels; ++i) {
        if (!signal[i]) continue;
        int firstSmps = -1;
        int lastSmps = -1;
        for (int j = 0; j < nsamples; ++j) {
            float normalized = fabsf(signal[i][j]) * invMax;
            if (firstSmps < 0 && normalized > linGain1) {
                firstSmps = j;
            }
            if (normalized > linGain2) {
                lastSmps = j;
            }
        }
        if (firstSmps >= 0 && firstSmps < earliestStart) {
            earliestStart = firstSmps;
        }
        if (lastSmps > latestEnd) {
            latestEnd = lastSmps;
        }
    }

    if (earliestStart >= nsamples || latestEnd < earliestStart) {
        range[0] = 0;
        range[1] = nsamples;
    } else {
        range[0] = earliestStart;
        range[1] = latestEnd + 1;
        if (range[1] > nsamples) range[1] = nsamples;
    }
}

static void jdsp_reverse_arr(float *arr, int32_t start, int32_t end)
{
    while (start < end) {
        float tmp = arr[start];
        arr[start] = arr[end];
        arr[end] = tmp;
        ++start;
        --end;
    }
}

static void jdsp_shift_arr(float *arr, int32_t k, int32_t n)
{
    if (n <= 1) return;
    k = k % n;
    if (k <= 0) return;
    jdsp_reverse_arr(arr, 0, n - 1);
    jdsp_reverse_arr(arr, 0, n - k - 1);
    jdsp_reverse_arr(arr, n - k, n - 1);
}

void jdsp_ir_circshift(float *x, int n, int k)
{
    if (!x || n <= 1 || k == 0) return;
    if (k < 0) {
        jdsp_shift_arr(x, -k, n);
    } else {
        int m = k % n;
        if (m > 0) {
            jdsp_shift_arr(x, n - m, n);
        }
    }
}

void jdsp_ir_normalize(float **channels, int numChannels, unsigned int numSamples, float targetPeakLinear)
{
    if (!channels || numChannels <= 0 || numSamples == 0) return;
    float maxPeak = 0.0f;
    for (int c = 0; c < numChannels; ++c) {
        if (!channels[c]) continue;
        for (unsigned int i = 0; i < numSamples; ++i) {
            float v = fabsf(channels[c][i]);
            if (v > maxPeak) maxPeak = v;
        }
    }
    if (maxPeak < 1e-8f) return;

    const float scale = targetPeakLinear / maxPeak;
    for (int c = 0; c < numChannels; ++c) {
        if (!channels[c]) continue;
        for (unsigned int i = 0; i < numSamples; ++i) {
            channels[c][i] *= scale;
        }
    }
}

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
)
{
    if (outSpectrumDb && numSpecBins > 0) {
        memset(outSpectrumDb, 0, (size_t)numSpecBins * sizeof(float));
    }
    if (outWaveMin && numWavePts > 0) {
        memset(outWaveMin, 0, (size_t)numWavePts * sizeof(float));
    }
    if (outWaveMax && numWavePts > 0) {
        memset(outWaveMax, 0, (size_t)numWavePts * sizeof(float));
    }
    if (outStats) {
        outStats[0] = -120.0f;
        outStats[1] = -120.0f;
        outStats[2] = 0.0f;
        outStats[3] = 0.0f;
    }

    if (!irL || len == 0 || sampleRate <= 0) return;

    double peak = 0.0;
    double sumSq = 0.0;
    double totalEnergy = 0.0;
    for (unsigned int i = 0; i < len; ++i) {
        float sL = irL[i];
        float sR = irR ? irR[i] : sL;
        float mono = 0.5f * (sL + sR);
        double aL = fabs((double)sL);
        double aR = fabs((double)sR);
        if (aL > peak) peak = aL;
        if (aR > peak) peak = aR;
        double e = (double)(sL * sL + sR * sR) * 0.5;
        sumSq += (double)(mono * mono);
        totalEnergy += e;
    }

    /* Waveform min/max envelope normalized to IR peak */
    if (outWaveMin && outWaveMax && numWavePts > 0) {
        const float normPeak = (peak > 1e-9) ? (1.0f / (float)peak) : 1.0f;
        for (int p = 0; p < numWavePts; ++p) {
            unsigned int sIdx = (unsigned int)(((uint64_t)p * len) / (uint64_t)numWavePts);
            unsigned int eIdx = (unsigned int)(((uint64_t)(p + 1) * len) / (uint64_t)numWavePts);
            if (eIdx <= sIdx) eIdx = sIdx + 1;
            if (eIdx > len) eIdx = len;
            float mn = 0.0f;
            float mx = 0.0f;
            for (unsigned int k = sIdx; k < eIdx; ++k) {
                float v = irR ? 0.5f * (irL[k] + irR[k]) : irL[k];
                if (v < mn) mn = v;
                if (v > mx) mx = v;
            }
            outWaveMin[p] = mn * normPeak;
            outWaveMax[p] = mx * normPeak;
        }
    }

    /* Decay tail (-60 dB energy decay estimation) */
    float decayTailMs = 0.0f;
    if (totalEnergy > 1e-18) {
        double cum = 0.0;
        const double threshold = totalEnergy * 0.999; /* -30 dB cumulative tail ~ EDC -60dB proxy */
        unsigned int tailIdx = len - 1;
        for (unsigned int i = 0; i < len; ++i) {
            float sL = irL[i];
            float sR = irR ? irR[i] : sL;
            cum += (double)(sL * sL + sR * sR) * 0.5;
            if (cum >= threshold) {
                tailIdx = i;
                break;
            }
        }
        decayTailMs = ((float)(tailIdx + 1) * 1000.0f) / (float)sampleRate;
    }

    if (outStats) {
        double rms = sqrt(sumSq / (double)len);
        outStats[0] = (peak > 1e-9) ? (float)(20.0 * log10(peak)) : -120.0f;
        outStats[1] = (rms > 1e-9) ? (float)(20.0 * log10(rms)) : -120.0f;
        outStats[3] = decayTailMs;
    }

    /* Spectral magnitude curve via FHT up to 32768 bins */
    unsigned int fftLen = jdsp_ir_upper_pow2(len);
    if (fftLen < 512u) fftLen = 512u;
    if (fftLen > 32768u) fftLen = 32768u;

    const unsigned int halfLen = (fftLen >> 1);
    unsigned int *bitRev = (unsigned int *)malloc(fftLen * sizeof(unsigned int));
    float *sineTab = (float *)malloc(fftLen * sizeof(float));
    float *fftBufL = (float *)malloc(fftLen * sizeof(float));
    float *fftBufR = irR ? (float *)malloc(fftLen * sizeof(float)) : NULL;
    float *magSpectrum = (float *)malloc((halfLen + 1u) * sizeof(float));

    if (!bitRev || !sineTab || !fftBufL || (irR && !fftBufR) || !magSpectrum) {
        free(bitRev);
        free(sineTab);
        free(fftBufL);
        free(fftBufR);
        free(magSpectrum);
        return;
    }

    jdsp_ir_bit_reversal_tbl(bitRev, fftLen);
    jdsp_ir_sin_half_tbl(sineTab, fftLen);

    const unsigned int copyLen = (len < fftLen) ? len : fftLen;
    unsigned int i;
    for (i = 0; i < copyLen; ++i) {
        fftBufL[bitRev[i]] = irL[i];
        if (fftBufR) fftBufR[bitRev[i]] = irR[i];
    }
    for (; i < fftLen; ++i) {
        fftBufL[bitRev[i]] = 0.0f;
        if (fftBufR) fftBufR[bitRev[i]] = 0.0f;
    }

    jdsp_ir_discrete_hartley(fftBufL, fftLen, sineTab);
    if (fftBufR) jdsp_ir_discrete_hartley(fftBufR, fftLen, sineTab);

    double weightedFreqSum = 0.0;
    double magWeightSum = 0.0;
    const double binHz = (double)sampleRate / (double)fftLen;

    magSpectrum[0] = fabsf(fftBufL[0]);
    if (fftBufR) magSpectrum[0] = sqrtf(0.5f * (fftBufL[0] * fftBufL[0] + fftBufR[0] * fftBufR[0]));

    for (i = 1; i <= halfLen; ++i) {
        unsigned int symIdx = fftLen - i;
        float reL = (fftBufL[i] + fftBufL[symIdx]) * 0.5f;
        float imL = (fftBufL[i] - fftBufL[symIdx]) * 0.5f;
        float pwr = reL * reL + imL * imL;
        if (fftBufR) {
            float reR = (fftBufR[i] + fftBufR[symIdx]) * 0.5f;
            float imR = (fftBufR[i] - fftBufR[symIdx]) * 0.5f;
            pwr = 0.5f * (pwr + reR * reR + imR * imR);
        }
        float mag = sqrtf(pwr);
        magSpectrum[i] = mag;
        double f = (double)i * binHz;
        if (f >= 20.0 && f <= 20000.0) {
            weightedFreqSum += f * (double)mag;
            magWeightSum += (double)mag;
        }
    }

    if (outStats && magWeightSum > 1e-12) {
        outStats[2] = (float)(weightedFreqSum / magWeightSum);
    }

    if (outSpectrumDb && numSpecBins > 0) {
        const double minFreq = 20.0;
        const double maxFreq = (sampleRate * 0.48 < 20000.0) ? ((double)sampleRate * 0.48) : 20000.0;
        const double logRatio = log(maxFreq / minFreq);

        double midBandSumDb = 0.0;
        int midBandCount = 0;

        for (int b = 0; b < numSpecBins; ++b) {
            double t0 = (double)b / (double)numSpecBins;
            double t1 = (double)(b + 1) / (double)numSpecBins;
            double f0 = minFreq * exp(t0 * logRatio);
            double f1 = minFreq * exp(t1 * logRatio);

            unsigned int k0 = (unsigned int)floor(f0 / binHz);
            unsigned int k1 = (unsigned int)ceil(f1 / binHz);
            if (k0 < 1u) k0 = 1u;
            if (k1 > halfLen) k1 = halfLen;
            if (k1 < k0) k1 = k0;

            double sumPwr = 0.0;
            unsigned int cnt = 0;
            for (unsigned int k = k0; k <= k1; ++k) {
                double m = (double)magSpectrum[k];
                sumPwr += m * m;
                ++cnt;
            }
            double avgMag = (cnt > 0) ? sqrt(sumPwr / (double)cnt) : 1e-6;
            float db = (float)(20.0 * log10(avgMag > 1e-6 ? avgMag : 1e-6));
            outSpectrumDb[b] = db;

            double fc = sqrt(f0 * f1);
            if (fc >= 250.0 && fc <= 4000.0) {
                midBandSumDb += db;
                ++midBandCount;
            }
        }

        /* Center spectral display around midband average (like an EQ tonal curve) */
        const float offsetDb = (midBandCount > 0) ? (float)(midBandSumDb / (double)midBandCount) : 0.0f;
        for (int b = 0; b < numSpecBins; ++b) {
            float v = outSpectrumDb[b] - offsetDb;
            if (v < -30.0f) v = -30.0f;
            if (v > 30.0f) v = 30.0f;
            outSpectrumDb[b] = v;
        }
    }

    free(bitRev);
    free(sineTab);
    free(fftBufL);
    free(fftBufR);
    free(magSpectrum);
}
