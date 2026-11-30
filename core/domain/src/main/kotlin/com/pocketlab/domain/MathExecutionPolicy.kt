package com.pocketlab.domain

/** Conservative policy, not a benchmark-derived ranking. Thermal status uses Android's 0..6 scale. */
object MathExecutionPolicy {
    enum class Backend { KOTLIN, CPP, RUST }
    data class Device(val cpp:Boolean,val rust:Boolean,val thermal:Int?,val batterySaver:Boolean,val cores:Int)
    data class Decision(val candidates:List<Backend>,val workers:Int,val restricted:Boolean)
    fun choose(work:Long,device:Device):Decision {
        require(work>=0&&device.cores>0&&(device.thermal==null||device.thermal in 0..6))
        val limited=device.batterySaver||device.thermal==null||device.thermal>=2
        val workers=if(limited)1 else (device.cores/2).coerceIn(1,4)
        val nativeFirst=work>=16384L&&!limited
        val available=buildList{
            if(device.rust)add(Backend.RUST)
            if(device.cpp)add(Backend.CPP)
        }
        // Serial kernels remain serial. The worker budget is for callers scheduling independent tasks.
        return Decision(if(nativeFirst)available+Backend.KOTLIN else listOf(Backend.KOTLIN)+available,workers,limited)
    }
}
