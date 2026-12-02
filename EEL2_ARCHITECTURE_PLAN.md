# EEL2 Script Processor Architecture Plan

## 1. Core Architecture Overview
The integration of an EEL2 (Jesusonic / WDL) script processor into "Render DSP Pro" requires a new native module (`EelScriptModule`) that wraps the Cockos WDL `NSEEL` Virtual Machine. This module will sit at the end of the `DspChain` and process audio buffers dynamically based on user-provided script code.

### Components:
- **UI Layer (Kotlin/Compose):** Script Editor, Dynamic UI Parameter Auto-generator (parsing `@slider` tags), File Picker.
- **JNI Layer (C++):** JNI bridge exposing `compileEelScript(String code)` and `setEelSliderValue(int index, float value)`.
- **DSP Layer (C++):** `EelScriptModule` inheriting from `DspModule`. It manages the `NSEEL_VM` instance, compiled code execution (`NSEEL_code_execute`), and parameter bridging.

## 2. JNI & Native C++ Implementation

### 2.1 EEL2 VM Wrapper (`EelScriptModule.h` & `.cpp`)
To keep latency low, the EEL2 virtual machine must be instantiated per script.
```cpp
#include "WDL/eel2/ns-eel.h"

class EelScriptModule : public DspModule {
private:
    NSEEL_VMctx vm;
    NSEEL_CODEHANDLE initCode, sliderCode, blockCode, sampleCode;
    
    // EEL Variable bindings
    EEL_F* spl0;
    EEL_F* spl1;
    EEL_F* slider[64];

public:
    EelScriptModule() {
        NSEEL_init();
        vm = NSEEL_VM_alloc();
        spl0 = NSEEL_VM_regvar(vm, "spl0");
        spl1 = NSEEL_VM_regvar(vm, "spl1");
        for(int i=0; i<64; ++i) {
            std::string sName = "slider" + std::to_string(i+1);
            slider[i] = NSEEL_VM_regvar(vm, sName.c_str());
        }
    }
    
    bool compileScript(const std::string& code) {
        // Parse @init, @slider, @block, @sample sections
        // Compile using NSEEL_code_compile()
        return true; 
    }

    void process(float* buffer, int numFrames) override {
        // 1. Run @block
        if (blockCode) NSEEL_code_execute(blockCode);
        
        // 2. Run @sample per frame
        for(int i=0; i < numFrames; ++i) {
            *spl0 = buffer[i*2];
            *spl1 = buffer[i*2+1];
            
            if (sampleCode) NSEEL_code_execute(sampleCode);
            
            buffer[i*2] = *spl0;
            buffer[i*2+1] = *spl1;
        }
    }
    
    void setSliderValue(int index, float value) {
        if (index >= 0 && index < 64) {
            *slider[index] = value;
            if (sliderCode) NSEEL_code_execute(sliderCode); // Notify script
        }
    }
};
```

## 3. UI Auto-Generation (Kotlin)
Scripts often define parameters via headers:
`slider1:0<-90,0,0.5>Wet Gain`

The UI layer will run a Regex parser when a script is loaded:
```kotlin
val sliderRegex = Regex("slider(\\d+):(-?[\\d\\.]+)<-?([\\d\\.]+),([\\d\\.]+),?([\\d\\.]+)?>(.*)")
```
This parsed data will dynamically populate a Compose `LazyColumn` of `Slider` components. When the user moves a slider, it calls `DspNative.setEelSliderValue(index, value)`, sending it directly to the C++ DSP thread.

## 4. Thread Synchronization & Memory Safety
- **Lock-Free Parameter Updates:** The `setSliderValue` will use atomic operations or a Lock-Free Ring Buffer (e.g., `SpscQueue`) to send slider events to the audio thread to avoid Priority Inversion or dropouts.
- **Hot-Swapping Scripts:** Recompiling a script (`@init`) must occur on a background thread. Once compiled successfully, a pointer swap via `std::atomic<NSEEL_CODEHANDLE>` ensures the audio thread seamlessly transitions to the new logic without stuttering.

## 5. Next Steps for Full Compilation
To fully build the EEL2 engine in this project:
1. Clone the Cockos WDL repository into `app/src/main/cpp/WDL`.
2. Update `CMakeLists.txt` to include `WDL/eel2/nseel-compiler.c`, `WDL/eel2/nseel-eval.c`, etc.
3. Wire the `EelScriptModule` to the `DspChain`.
