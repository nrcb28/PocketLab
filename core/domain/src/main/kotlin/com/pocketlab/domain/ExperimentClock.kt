package com.pocketlab.domain

/** Monotonic active-time accounting. Pause intervals are excluded, wall timeline is preserved separately. */
class ExperimentClock(private val limitNs:Long?=null){
    init { require(limitNs==null || limitNs in 1..86_400_000_000_000L) }
    private var start:Long?=null
    private var accumulated=0L
    fun resume(now:Long){require(now>=0);if(start==null)start=now}
    fun elapsed(now:Long):Long{
        require(now>=0)
        val delta=start?.let{(now-it).coerceAtLeast(0)}?:0
        return accumulated+delta.coerceAtMost(Long.MAX_VALUE-accumulated)
    }
    fun pause(now:Long){accumulated=elapsed(now);start=null}
    fun remaining(now:Long):Long?=limitNs?.let{(it-elapsed(now)).coerceAtLeast(0)}
    fun expired(now:Long)=remaining(now)==0L
}

data class ExperimentPlan(val durationSeconds:Int=0,val description:String="",val tags:List<String> = emptyList()){
    init{
        require(durationSeconds in 0..86400)
        require(description.length<=1000)
        require(tags.size<=10 && tags.all{it.isNotBlank()&&it.length<=40})
    }
    val limitNs:Long? get()=durationSeconds.takeIf{it>0}?.times(1_000_000_000L)
}
