package com.pocketlab.domain

/** Process CPU time / elapsed wall time, expressed as percent of one logical core. */
data class PerformanceSnapshot(
    val cpuPercentOneCore:Double?,
    val javaHeapBytes:Long,
    val peakJavaHeapBytes:Long,
    val batteryPercent:Int?,
    val batteryDeltaPoints:Int?
)

class PerformanceMeter {
    private var lastTime:Long?=null
    private var lastCpu:Long?=null
    private var initialBattery:Int?=null
    private var peakHeap=0L
    fun resetInterval(){lastTime=null;lastCpu=null}
    fun update(timeNs:Long,cpuMs:Long,heapBytes:Long,battery:Int?):PerformanceSnapshot {
        require(timeNs>=0&&cpuMs>=0&&heapBytes>=0)
        val validBattery=battery?.takeIf{it in 0..100}
        if(initialBattery==null)initialBattery=validBattery
        peakHeap=maxOf(peakHeap,heapBytes)
        val t=lastTime;val c=lastCpu
        val percent=if(t!=null&&c!=null&&timeNs>t&&cpuMs>=c)
            (cpuMs-c).toDouble()*100_000_000.0/(timeNs-t) else null
        lastTime=timeNs;lastCpu=cpuMs
        return PerformanceSnapshot(percent,heapBytes,peakHeap,validBattery,validBattery?.let{v->initialBattery?.let{v-it}})
    }
}
