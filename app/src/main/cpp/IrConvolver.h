#pragma once

#include "NonLinearIRConvolver.h"

// NonLinearIRConvolver Master Aliases for full backward compatibility
using IrConvolver = NonLinearIRConvolver;
using IrConvolverMode = NonLinearIrMode;
using IROptimizationMode = NonLinearIrOptimizationMode;
using AdvancedWaveConfig = NonLinearIrAdvancedWaveConfig;
using IrConvolutionData = NonLinearIrConvolutionData;
using IrEngineKernel = NonLinearIrEngineKernel;
using IrPartition = NonLinearIrPartition;

constexpr IrConvolverMode IR_MODE_MONO = NL_IR_MODE_MONO;
constexpr IrConvolverMode IR_MODE_STEREO = NL_IR_MODE_STEREO;
constexpr IrConvolverMode IR_MODE_TRUE_STEREO = NL_IR_MODE_TRUE_STEREO;

constexpr IROptimizationMode IR_OPT_ORIGINAL = NL_IR_OPT_ORIGINAL;
constexpr IROptimizationMode IR_OPT_REDUCE = NL_IR_OPT_REDUCE;
constexpr IROptimizationMode IR_OPT_MINIMUM_PHASE = NL_IR_OPT_MINIMUM_PHASE;
