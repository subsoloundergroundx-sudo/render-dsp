package com.example.renderdsp.puncher

import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean

class PuncherOneNative : Closeable {

    companion object {
        init {
            System.loadLibrary("renderdsp")
        }
    }

    private var nativeHandle: Long = nativeCreate()
    private val closed = AtomicBoolean(false)

    fun init(sampleRate: Double) {
        val h = nativeHandle
        if (h != 0L && !closed.get()) nativeInit(h, sampleRate)
    }

    fun processBlock(buffer: FloatArray, numChannels: Int = 2) {
        val h = nativeHandle
        if (h != 0L && !closed.get()) nativeProcessBlock(h, buffer, numChannels)
    }

    fun setPunch(punch: Float) {
        val h = nativeHandle
        if (h != 0L && !closed.get()) nativeSetPunch(h, punch)
    }

    fun setBias(bias: Float) {
        val h = nativeHandle
        if (h != 0L && !closed.get()) nativeSetBias(h, bias)
    }

    fun setCurve(curveIndex: Int) {
        val h = nativeHandle
        if (h != 0L && !closed.get()) nativeSetCurve(h, curveIndex)
    }

    fun setClipper(enabled: Boolean) {
        val h = nativeHandle
        if (h != 0L && !closed.get()) nativeSetClipper(h, enabled)
    }

    fun setFilterMode(filterMode: Int) {
        val h = nativeHandle
        if (h != 0L && !closed.get()) nativeSetFilterMode(h, filterMode)
    }

    fun setFilterIsolate(isolate: Boolean) {
        val h = nativeHandle
        if (h != 0L && !closed.get()) nativeSetFilterIsolate(h, isolate)
    }

    fun getTransientActivity(outActivity: FloatArray) {
        val h = nativeHandle
        if (h != 0L && !closed.get() && outActivity.size >= 2) {
            nativeGetTransientActivity(h, outActivity)
        }
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            val h = nativeHandle
            nativeHandle = 0L
            if (h != 0L) nativeDestroy(h)
        }
    }

    private external fun nativeCreate(): Long
    private external fun nativeDestroy(handle: Long)
    private external fun nativeInit(handle: Long, sampleRate: Double)
    private external fun nativeProcessBlock(handle: Long, buffer: FloatArray, numChannels: Int)
    private external fun nativeSetPunch(handle: Long, punch: Float)
    private external fun nativeSetBias(handle: Long, bias: Float)
    private external fun nativeSetCurve(handle: Long, curveIndex: Int)
    private external fun nativeSetClipper(handle: Long, enabled: Boolean)
    private external fun nativeSetFilterMode(handle: Long, filterMode: Int)
    private external fun nativeSetFilterIsolate(handle: Long, isolate: Boolean)
    private external fun nativeGetTransientActivity(handle: Long, outActivity: FloatArray)
}
