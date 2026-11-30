package com.pocketlab.domain

/** Analysis of bounded, aggregated historical data; never reconstructs raw samples. */
object HistoricalAnalysis {
    data class Window(val startNs:Long,val endNs:Long)
    fun window(durationNs:Long,start:Float,end:Float):Window {
        if(durationNs<=0||!start.isFinite()||!end.isFinite())return Window(0,0)
        val a=minOf(start,end).coerceIn(0f,1f)
        val b=maxOf(start,end).coerceIn(0f,1f)
        return Window((durationNs.toDouble()*a).toLong().coerceIn(0,durationNs),(durationNs.toDouble()*b).toLong().coerceIn(0,durationNs))
    }
    fun valid(b:Timeline.Bucket):Boolean=b.startNs>=0&&b.endNs>=b.startNs&&b.count>0&&b.min.isFinite()&&b.max.isFinite()&&b.mean.isFinite()&&b.min<=b.max&&b.mean>=b.min-1e-5*maxOf(1f,kotlin.math.abs(b.min))&&b.mean<=b.max+1e-5*maxOf(1f,kotlin.math.abs(b.max))
    /** Only complete buckets: splitting an aggregate would invent samples. */
    fun inside(buckets:List<Timeline.Bucket>,window:Window)=buckets.filter{valid(it)&&it.startNs>=window.startNs&&it.endNs<=window.endNs}
    /** A cursor in a gap returns no bucket rather than a nearest extrapolation. */
    fun at(buckets:List<Timeline.Bucket>,timestampNs:Long):Timeline.Bucket?=buckets.firstOrNull{valid(it)&&timestampNs in it.startNs..it.endNs}
    data class Summary(val count:Long,val min:Float,val max:Float,val mean:Double,val bucketCount:Int)
    fun summarize(buckets:List<Timeline.Bucket>):Summary?{
        val rows=buckets.filter(::valid)
        if(rows.isEmpty())return null
        var count=0L;var mean=0.0
        for(b in rows){
            if(Long.MAX_VALUE-count<b.count)return null
            val next=count+b.count
            mean+=(b.mean-mean)*(b.count.toDouble()/next)
            count=next
        }
        if(!mean.isFinite())return null
        return Summary(count,rows.minOf{it.min},rows.maxOf{it.max},mean,rows.size)
    }
    data class Difference(val absolute:Double,val percent:Double?)
    fun difference(a:Double,b:Double):Difference?{
        if(!a.isFinite()||!b.isFinite())return null
        val delta=b-a
        if(!delta.isFinite())return null
        val relative=if(a==0.0)null else (delta/kotlin.math.abs(a)*100).takeIf{it.isFinite()}
        return Difference(delta,relative)
    }
}
