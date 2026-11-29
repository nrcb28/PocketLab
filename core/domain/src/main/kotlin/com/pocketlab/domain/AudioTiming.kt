package com.pocketlab.domain

/** Reject timestamps that are stale, future or nonmonotonic; never manufacture a monotonic timestamp. */
class AudioTiming(private val rate:Int,private val windowSize:Int){
    init { require(rate>0 && windowSize>0) }
    data class Stamp(val timestampNs:Long,val estimated:Boolean)
    private var last:Long?=null
    fun select(nowNs:Long,framesRead:Long,hardwareFrame:Long?,hardwareNs:Long?):Stamp?{
        if(nowNs<0||framesRead<windowSize)return null
        val center=framesRead-windowSize/2
        val estimate=nowNs-(windowSize*0.5e9/rate).toLong()
        val actual=if(hardwareFrame!=null&&hardwareNs!=null&&hardwareFrame>=0&&hardwareNs>=0){
            val offset=(center.toDouble()-hardwareFrame.toDouble())*1e9/rate
            val candidate=hardwareNs.toDouble()+offset
            candidate.takeIf{it.isFinite()&&it>=0&&it<=Long.MAX_VALUE.toDouble()}?.toLong()
        }else null
        val previous=last
        fun valid(t:Long)=t>=0&&t<=nowNs&&nowNs-t<=2_000_000_000L&&(previous==null||t>previous)
        val stamp=when{
            actual!=null&&valid(actual)->Stamp(actual,false)
            valid(estimate)->Stamp(estimate,true)
            else->return null
        }
        last=stamp.timestampNs
        return stamp
    }
}
