/* Ponte C para o Vacuum Tube do James DSP (GPLv2).
 * Chama VTInit/VTProcess originais sem depender de JamesDSPLib. */
#include <stdlib.h>
#include <math.h>
#include "jdsp/jdsp_header.h"

void VTInit(VacuumTube *tb, double fs);
void VTProcess(VacuumTube *tb, float *x1, float *x2, float *out1, float *out2, size_t n);

void *jdsp_vt_create(double fs)
{
    VacuumTube *tb = (VacuumTube *)calloc(1, sizeof(VacuumTube));
    if (!tb) return NULL;
    VTInit(tb, fs);
    return tb;
}

void jdsp_vt_destroy(void *p)
{
    free(p);
}

void jdsp_vt_set_gain(void *p, double dbGain)
{
    VacuumTube *tb = (VacuumTube *)p;
    if (dbGain > 12.0) dbGain = 12.0;
    if (dbGain < -3.0) dbGain = -3.0;
    tb->pregain = (float)pow(10.0, dbGain / 20.0);
    tb->postgain = 1.0f / tb->pregain;
}

void jdsp_vt_process(void *p, float *left, float *right, size_t n)
{
    VacuumTube *tb = (VacuumTube *)p;
    VTProcess(tb, left, right, left, right, n);
}
