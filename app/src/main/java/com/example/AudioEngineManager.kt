package com.example

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * ============================================================================
 * RENDER DSP PRO - AUDIO ENGINE MANAGER & MULTI-INSTANCE MANAGER
 * ============================================================================
 */
object AudioEngineManager {
    private const val TAG = "AudioEngineManager"

    // 1. Correção de Foco na Interface (UI)
    var activeInstanceID by mutableStateOf<String?>(null)
    var isFocusLocked by mutableStateOf(true)

    /**
     * LockPluginFocus:
     * Garante que o foco visual e de parâmetros permaneça estritamente
     * na instância selecionada, evitando alternância automática indevida.
     */
    fun lockPluginFocus(signalChain: List<DspModuleState>, targetInstanceID: String): Int {
        if (activeInstanceID != targetInstanceID) {
            activeInstanceID = targetInstanceID
            Log.d(TAG, "Plugin focus locked to instance ID: $targetInstanceID")
        }
        val targetIndex = signalChain.indexOfFirst { it.instanceId == targetInstanceID }
        return if (targetIndex != -1) targetIndex else 0
    }

    fun lockPluginFocusByIndex(signalChain: List<DspModuleState>, targetIndex: Int) {
        if (targetIndex in signalChain.indices) {
            val inst = signalChain[targetIndex]
            activeInstanceID = inst.instanceId
            Log.d(TAG, "Plugin focus locked to index: $targetIndex (Instance ID: ${inst.instanceId})")
        }
    }

    // 2. Gerenciamento de Múltiplas Instâncias Idênticas na Signal Chain
    private val nextSlotId = java.util.concurrent.atomic.AtomicInteger(1)

    fun allocateNextSlotId(): Int = nextSlotId.getAndIncrement()

    fun ensureNextSlotIdAbove(slotId: Int) {
        while (true) {
            val cur = nextSlotId.get()
            if (slotId < cur) return
            if (nextSlotId.compareAndSet(cur, slotId + 1)) return
        }
    }

    /**
     * AllocatePluginInstance:
     * Permite instanciar o mesmo plugin (ex: Free Clipper, RComp, etc.) múltiplas vezes
     * na mesma cadeia de sinal sem conflitos de ponteiros ou buffer.
     * A primeira instância usa slotId = 0 (primária); instâncias adicionais usam slotId > 0 com defaults limpos.
     */
    fun allocatePluginInstance(
        pluginType: Int,
        activeModules: List<DspModuleState> = emptyList(),
        instanceID: String = java.util.UUID.randomUUID().toString()
    ): DspModuleState {
        val hasPrimarySlot = activeModules.any { it.id == pluginType && it.slotId == 0 }
        val slotId = if (!hasPrimarySlot) 0 else allocateNextSlotId()
        val newContext = createDspModuleState(
            id = pluginType,
            bypassed = false,
            instanceId = instanceID,
            slotId = slotId,
            useAppStateDefaults = (slotId == 0)
        )
        Log.d(TAG, "Allocated new DSP context for pluginType $pluginType slotId $slotId with instanceID $instanceID")
        return newContext
    }

    /**
     * Clones ONLY the plugin type into a brand-new isolated instance with clean default parameters.
     * Source parameters are never copied so each instance has completely independent parameters.
     */
    fun clonePluginInstance(source: DspModuleState): DspModuleState {
        val newSlotId = allocateNextSlotId()
        val isolatedContext = createDspModuleState(
            id = source.id,
            bypassed = false,
            instanceId = java.util.UUID.randomUUID().toString(),
            slotId = newSlotId,
            useAppStateDefaults = false
        )
        Log.d(TAG, "Cloned DSP plugin type ${source.name} with fresh defaults into slotId $newSlotId instanceID ${isolatedContext.instanceId}")
        return isolatedContext
    }

    /**
     * Retrieve the current loaded audio track buffer from Native Oboe Audio Engine.
     */
    fun getAudioBuffer(): FloatArray? {
        val size = DspNative.getAudioBufferSize()
        if (size <= 0) return null
        val buffer = FloatArray(size)
        val success = DspNative.getAudioBufferData(buffer, size)
        return if (success) buffer else null
    }

    /**
     * Retrieve current audio track sample rate.
     */
    fun getAudioSampleRate(): Int {
        return DspNative.getAudioSampleRate()
    }
}
