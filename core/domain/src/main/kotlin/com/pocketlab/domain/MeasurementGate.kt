package com.pocketlab.domain

/** One gate per acquisition group, retaining a timestamp and source sequence per instrument.
 * Does not synthesize measurements or rewrite source counters.
 */
class MeasurementGate(private val segmentStartNs:Long){
    init { require(segmentStartNs>=0) }
    private data class Last(val time:Long,val sequence:Long)
    private val last=mutableMapOf<Instrument,Last>()
    fun accept(sample:SensorSample):Boolean{
        if(sample.timestampNs<segmentStartNs||sample.sequence<0||sample.values.isEmpty()||sample.values.any{!it.isFinite()})return false
        val expected=if(sample.instrument==Instrument.AUDIO_SPECTRUM)sample.values.size in setOf(513,1025,2049,4097) else sample.values.size==sample.instrument.dimensions
        if(!expected)return false
        val previous=last[sample.instrument]
        if(previous!=null&&(sample.timestampNs<=previous.time||sample.sequence<=previous.sequence))return false
        last[sample.instrument]=Last(sample.timestampNs,sample.sequence)
        return true
    }
}
