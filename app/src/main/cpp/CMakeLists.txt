cmake_minimum_required(VERSION 3.22.1)
project("renderdsppro")

# Enable C++20
set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# DSP & SIMD Compiler Optimizations (avoid global -funroll-loops to prevent multi-ABI build timeouts)
add_compile_options(
    -O3
    -ffast-math
    -fvisibility=hidden
    -fomit-frame-pointer
    -Wno-pass-failed
)

find_package(oboe REQUIRED CONFIG)

add_library(
        renderdsp
        SHARED
        AudioEngine.cpp
        AudioEngineManager.cpp
        DspChain.cpp
        FreeClipper.cpp
        EqualizerMS.cpp
        MultibandProcessor.cpp
        RComp.cpp
        StereoImager.cpp FftX.cpp SmartInflator.cpp TransientShaper.cpp
        TransientStereoEnhancer.cpp
        NonLinearIRConvolver.cpp
        PrismaticDyn.cpp
        V3SpectralEngine.cpp
        NeuralTransientTextureModule.cpp
        SpiffTextureModule.cpp
        VulfCompressorModule.cpp
        AlignModule.cpp
        OttModule.cpp
        TryCompressModule.cpp
        SmartCompModule.cpp
        BlomDynamicsModule.cpp
        AdaptiveEqModule.cpp
        PuncherOneDSP.cpp
        IntensifyModule.cpp
        PerfectEndsModule.cpp
        MultibandDynamics.cpp
        JsfxModule.cpp
        SmartSidechain.cpp
        SidechainMatrix.cpp
        FFTAnalyzer.cpp
        LufsMeter.cpp
        AudioFileManager.cpp
        shine_mp3.c
        CpuAffinityManager.cpp
        TargetManager.cpp
        ReferenceAnalyzer.cpp
        TonalBalanceAnalyzer.cpp
        ultimate_comp/ultimate_comp.cpp
        ultimate_comp/sidechain_detector.cpp
        ultimate_comp/ballistics.cpp
        ultimate_comp/lookahead_delay.cpp
        ultimate_comp/smart_analyzer.cpp
        ultimate_comp/oversampler.cpp
        ultimate_comp/saturator.cpp
        ultimate_comp/midside_processor.cpp
        ultimate_comp/meter_bank.cpp
        jni_bridge.cpp
        puncher_jni.cpp
        james/cpthread.c
        james/jdsp/generalDSP/TwoStageFFTConvolver.c
        james/jdsp/generalDSP/ArbFIRGen.c
        james/jdsp/generalDSP/digitalFilters.c
        james/jdsp/generalDSP/interpolation.c
        james/jdsp/Effects/eel2/numericSys/FFTConvolver.c
        james/jdsp/Effects/eel2/numericSys/codelet.c
        james/jdsp/generalDSP/generalProg.c
        james/jdsp/Effects/eel2/numericSys/FilterDesign/generalFdesign.c
        james/jdsp/Effects/vacuumTube.c
        james/vacuum_wrapper.c
        james/JamesVacuumTube.cpp)

# JNI glue, file I/O, and metadata files do not benefit from -O3 loop vectorization;
# compiling them at -O1 dramatically speeds up multi-ABI builds without affecting DSP throughput.
set_source_files_properties(
        jni_bridge.cpp
        puncher_jni.cpp
        AudioFileManager.cpp
        CpuAffinityManager.cpp
        TargetManager.cpp
        PROPERTIES COMPILE_OPTIONS "-O1"
)


target_link_libraries(
        renderdsp
        oboe::oboe
        log
        android)

