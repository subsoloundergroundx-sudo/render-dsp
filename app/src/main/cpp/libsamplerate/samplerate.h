/*
 * libsamplerate-compatible API header (BSD-2-Clause style).
 * Mirrors the public API used by James DSP:
 *   Effects/eel2/numericSys/libsamplerate/samplerate.h (GPLv3 / BSD-2-Clause).
 */
#ifndef JAMESDSP_SAMPLERATE_H
#define JAMESDSP_SAMPLERATE_H

#ifdef __cplusplus
extern "C" {
#endif

typedef struct SRC_STATE_tag SRC_STATE;

typedef struct
{
    const float *data_in;
    float       *data_out;

    long         input_frames;
    long         output_frames;

    long         input_frames_used;
    long         output_frames_gen;

    int          end_of_input;

    double       src_ratio;
} SRC_DATA;

enum
{
    SRC_SINC_BEST_QUALITY   = 0,
    SRC_SINC_MEDIUM_QUALITY = 1,
    SRC_SINC_FASTEST        = 2,
    SRC_ZERO_ORDER_HOLD     = 3,
    SRC_LINEAR              = 4
};

SRC_STATE *src_new(int converter_type, int channels, int *error);
SRC_STATE *src_delete(SRC_STATE *state);
int        src_process(SRC_STATE *state, SRC_DATA *data);
int        src_simple(SRC_DATA *data, int converter_type, int channels);
int        src_reset(SRC_STATE *state);
int        src_is_valid_ratio(double ratio);
int        src_error(SRC_STATE *state);
const char *src_strerror(int error);

#ifdef __cplusplus
}
#endif

#endif /* JAMESDSP_SAMPLERATE_H */
