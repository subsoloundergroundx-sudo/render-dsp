/*
 * High-precision Kaiser-windowed bandlimited sinc resampler implementing the
 * libsamplerate C API used by James DSP (Effects/eel2/numericSys/libsamplerate).
 * Supports SRC_SINC_BEST_QUALITY, SRC_SINC_MEDIUM_QUALITY, SRC_SINC_FASTEST,
 * SRC_LINEAR, and SRC_ZERO_ORDER_HOLD.
 */
#include "samplerate.h"
#include <math.h>
#include <stdlib.h>
#include <string.h>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

enum {
    SRC_ERR_NO_ERROR = 0,
    SRC_ERR_MALLOC_FAILED = 1,
    SRC_ERR_BAD_STATE = 2,
    SRC_ERR_BAD_DATA = 3,
    SRC_ERR_BAD_DATA_PTR = 4,
    SRC_ERR_BAD_CONVERTER = 6,
    SRC_ERR_BAD_CHANNEL_COUNT = 8,
    SRC_ERR_BAD_SRC_RATIO = 12
};

struct SRC_STATE_tag {
    int converter_type;
    int channels;
    int last_error;
    double input_pos;
};

static double bessel_i0(double x)
{
    double sum = 1.0;
    double term = 1.0;
    const double halfX = 0.5 * x;
    for (int k = 1; k <= 25; ++k) {
        const double r = halfX / (double)k;
        term *= r * r;
        sum += term;
        if (term < 1e-14 * sum) break;
    }
    return sum;
}

int src_is_valid_ratio(double ratio)
{
    return (ratio >= (1.0 / 256.0) && ratio <= 256.0) ? 1 : 0;
}

const char *src_strerror(int error)
{
    switch (error) {
        case SRC_ERR_NO_ERROR: return "No error.";
        case SRC_ERR_MALLOC_FAILED: return "Memory allocation failed.";
        case SRC_ERR_BAD_STATE: return "Bad SRC_STATE pointer.";
        case SRC_ERR_BAD_DATA: return "Bad SRC_DATA values.";
        case SRC_ERR_BAD_DATA_PTR: return "Null data pointer.";
        case SRC_ERR_BAD_CONVERTER: return "Invalid converter type.";
        case SRC_ERR_BAD_CHANNEL_COUNT: return "Invalid channel count.";
        case SRC_ERR_BAD_SRC_RATIO: return "Invalid sample rate conversion ratio.";
        default: return "Unknown error.";
    }
}

SRC_STATE *src_new(int converter_type, int channels, int *error)
{
    if (converter_type < SRC_SINC_BEST_QUALITY || converter_type > SRC_LINEAR) {
        if (error) *error = SRC_ERR_BAD_CONVERTER;
        return NULL;
    }
    if (channels < 1 || channels > 64) {
        if (error) *error = SRC_ERR_BAD_CHANNEL_COUNT;
        return NULL;
    }
    SRC_STATE *state = (SRC_STATE *)calloc(1, sizeof(SRC_STATE));
    if (!state) {
        if (error) *error = SRC_ERR_MALLOC_FAILED;
        return NULL;
    }
    state->converter_type = converter_type;
    state->channels = channels;
    state->last_error = SRC_ERR_NO_ERROR;
    state->input_pos = 0.0;
    if (error) *error = SRC_ERR_NO_ERROR;
    return state;
}

SRC_STATE *src_delete(SRC_STATE *state)
{
    free(state);
    return NULL;
}

int src_reset(SRC_STATE *state)
{
    if (!state) return SRC_ERR_BAD_STATE;
    state->last_error = SRC_ERR_NO_ERROR;
    state->input_pos = 0.0;
    return SRC_ERR_NO_ERROR;
}

int src_error(SRC_STATE *state)
{
    return state ? state->last_error : SRC_ERR_BAD_STATE;
}

static void get_sinc_params(int converter_type, int *half_width, double *beta, double *cutoff)
{
    switch (converter_type) {
        case SRC_SINC_BEST_QUALITY:
            *half_width = 64;
            *beta = 9.65;
            *cutoff = 0.96;
            break;
        case SRC_SINC_MEDIUM_QUALITY:
            *half_width = 24;
            *beta = 8.0;
            *cutoff = 0.94;
            break;
        case SRC_SINC_FASTEST:
        default:
            *half_width = 12;
            *beta = 6.5;
            *cutoff = 0.90;
            break;
    }
}

int src_process(SRC_STATE *state, SRC_DATA *data)
{
    if (!state) return SRC_ERR_BAD_STATE;
    if (!data) return (state->last_error = SRC_ERR_BAD_DATA);
    if (!data->data_in || !data->data_out) return (state->last_error = SRC_ERR_BAD_DATA_PTR);
    if (data->input_frames < 0 || data->output_frames < 0) return (state->last_error = SRC_ERR_BAD_DATA);
    if (!src_is_valid_ratio(data->src_ratio)) return (state->last_error = SRC_ERR_BAD_SRC_RATIO);

    const int ch = state->channels;
    const long inLen = data->input_frames;
    const long outMax = data->output_frames;
    const double ratio = data->src_ratio;
    const double step = 1.0 / ratio;

    if (inLen == 0 || outMax == 0) {
        data->input_frames_used = 0;
        data->output_frames_gen = 0;
        return SRC_ERR_NO_ERROR;
    }

    if (state->converter_type == SRC_ZERO_ORDER_HOLD) {
        long outCount = 0;
        double pos = state->input_pos;
        while (outCount < outMax) {
            long idx = (long)floor(pos);
            if (idx >= inLen) break;
            if (idx < 0) idx = 0;
            for (int c = 0; c < ch; ++c) {
                data->data_out[outCount * ch + c] = data->data_in[idx * ch + c];
            }
            pos += step;
            ++outCount;
        }
        state->input_pos = pos;
        data->input_frames_used = inLen;
        data->output_frames_gen = outCount;
        return SRC_ERR_NO_ERROR;
    }

    if (state->converter_type == SRC_LINEAR) {
        long outCount = 0;
        double pos = state->input_pos;
        while (outCount < outMax) {
            long i0 = (long)floor(pos);
            if (i0 >= inLen) break;
            long i1 = (i0 + 1 < inLen) ? (i0 + 1) : (inLen - 1);
            if (i0 < 0) { i0 = 0; i1 = 0; }
            const float frac = (float)(pos - (double)i0);
            for (int c = 0; c < ch; ++c) {
                const float s0 = data->data_in[i0 * ch + c];
                const float s1 = data->data_in[i1 * ch + c];
                data->data_out[outCount * ch + c] = s0 + frac * (s1 - s0);
            }
            pos += step;
            ++outCount;
        }
        state->input_pos = pos;
        data->input_frames_used = inLen;
        data->output_frames_gen = outCount;
        return SRC_ERR_NO_ERROR;
    }

    /* Bandlimited Kaiser-windowed sinc interpolation via precomputed symmetric LUT */
    int halfWidth = 64;
    double beta = 9.65;
    double cutoff = 0.96;
    get_sinc_params(state->converter_type, &halfWidth, &beta, &cutoff);

    const double lpScale = (ratio < 1.0) ? (ratio * cutoff) : cutoff;
    const double invI0Beta = 1.0 / bessel_i0(beta);
    const double wingSamples = (ratio < 1.0) ? ((double)halfWidth / lpScale) : (double)halfWidth;
    const long wingInt = (long)ceil(wingSamples) + 1;
    const double invWingSamples = 1.0 / (double)wingInt;

    long phases = 512;
    if (wingInt > 512) phases = 128;
    else if (wingInt > 256) phases = 256;
    const long maxTableIdx = wingInt * phases;
    double *sincLut = (double *)malloc((size_t)(maxTableIdx + 2) * sizeof(double));
    if (!sincLut) {
        return (state->last_error = SRC_ERR_MALLOC_FAILED);
    }

    const double invPhases = 1.0 / (double)phases;
    for (long idx = 0; idx <= maxTableIdx + 1; ++idx) {
        const double d = (double)idx * invPhases;
        const double norm = d * invWingSamples;
        const double arg = 1.0 - norm * norm;
        if (arg <= 0.0) {
            sincLut[idx] = 0.0;
        } else {
            const double win = bessel_i0(beta * sqrt(arg)) * invI0Beta;
            const double x = M_PI * lpScale * d;
            const double sincVal = (fabs(x) < 1e-9) ? 1.0 : (sin(x) / x);
            sincLut[idx] = sincVal * win * lpScale;
        }
    }

    double chAcc[64];
    long outCount = 0;
    double pos = state->input_pos;

    while (outCount < outMax) {
        const long center = (long)floor(pos);
        if (center >= inLen) break;

        long kStart = center - wingInt;
        long kEnd = center + wingInt;
        if (kStart < 0) kStart = 0;
        if (kEnd >= inLen) kEnd = inLen - 1;

        double wsum = 0.0;
        if (ch == 1) {
            double acc = 0.0;
            for (long k = kStart; k <= kEnd; ++k) {
                const double absD = fabs((double)k - pos);
                const double t = absD * (double)phases;
                const long idx = (long)t;
                if (idx >= maxTableIdx) continue;
                const double frac = t - (double)idx;
                const double coeff = sincLut[idx] + frac * (sincLut[idx + 1] - sincLut[idx]);
                acc += (double)data->data_in[k] * coeff;
                wsum += coeff;
            }
            if (fabs(wsum) > 1e-12) {
                acc /= wsum;
            }
            data->data_out[outCount] = (float)acc;
        } else {
            for (int c = 0; c < ch; ++c) chAcc[c] = 0.0;
            for (long k = kStart; k <= kEnd; ++k) {
                const double absD = fabs((double)k - pos);
                const double t = absD * (double)phases;
                const long idx = (long)t;
                if (idx >= maxTableIdx) continue;
                const double frac = t - (double)idx;
                const double coeff = sincLut[idx] + frac * (sincLut[idx + 1] - sincLut[idx]);
                const float *inFrame = data->data_in + k * ch;
                for (int c = 0; c < ch; ++c) {
                    chAcc[c] += (double)inFrame[c] * coeff;
                }
                wsum += coeff;
            }
            const double invWsum = (fabs(wsum) > 1e-12) ? (1.0 / wsum) : 1.0;
            float *outFrame = data->data_out + outCount * ch;
            for (int c = 0; c < ch; ++c) {
                outFrame[c] = (float)(chAcc[c] * invWsum);
            }
        }
        pos += step;
        ++outCount;
    }

    free(sincLut);

    state->input_pos = pos;
    data->input_frames_used = inLen;
    data->output_frames_gen = outCount;
    return SRC_ERR_NO_ERROR;
}

int src_simple(SRC_DATA *data, int converter_type, int channels)
{
    int error = SRC_ERR_NO_ERROR;
    SRC_STATE *state = src_new(converter_type, channels, &error);
    if (!state) return error;

    data->end_of_input = 1;
    error = src_process(state, data);
    src_delete(state);
    return error;
}
