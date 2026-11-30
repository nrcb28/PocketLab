package com.pocketlab.android

import android.app.ActivityManager
import android.content.Context
import android.os.Debug

/** Process-wide native scratch admission; memory metrics are process snapshots, not leak proofs. */
internal object NativeMemoryMonitor {
    private val loaded by lazy {
        if(!BuildConfig.NATIVE_MATH_INCLUDED)false else try{System.loadLibrary("pocketlab_math");true}catch(e:LinkageError){false}catch(e:Exception){false}
    }
    private external fun nativeSetPressure(low:Boolean)
    private external fun nativeStats():LongArray?
    private external fun nativePoolStats():LongArray?
    data class Snapshot(val lowMemory:Boolean,val nativeHeapBytes:Long,val managedUsedBytes:Long,val pssKiB:Long,val budget:List<Long>?)
    fun pressure(low:Boolean){if(loaded)try{nativeSetPressure(low)}catch(e:LinkageError){}}
    fun refresh(context:Context):Boolean {
        val manager=context.getSystemService(ActivityManager::class.java)
        val info=ActivityManager.MemoryInfo()
        val low=try{if(manager==null)true else{manager.getMemoryInfo(info);info.lowMemory}}catch(e:Exception){true}
        pressure(low);return low
    }
    fun stats():LongArray?=if(loaded)try{nativeStats()?.takeIf{it.size==5}}catch(e:LinkageError){null}else null
    fun poolStats():LongArray?=if(loaded)try{nativePoolStats()?.takeIf{it.size==3}}catch(e:LinkageError){null}else null
    fun snapshot(context:Context):Snapshot{
        val low=refresh(context)
        val runtime=Runtime.getRuntime()
        val stats=stats()?.toList()
        return Snapshot(low,Debug.getNativeHeapAllocatedSize(),runtime.totalMemory()-runtime.freeMemory(),Debug.getPss(),stats)
    }
}
