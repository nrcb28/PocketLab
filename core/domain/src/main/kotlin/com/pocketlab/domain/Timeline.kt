package com.pocketlab.domain

/** Online, bounded summary retaining extrema even when time resolution is reduced. */
class Timeline(private val capacity:Int=256, initialWidthNs:Long=100_000_000L){
    init { require(capacity in 2..4096 && capacity%2==0 && initialWidthNs>0) }
    data class Bucket(val startNs:Long,val endNs:Long,val min:Float,val max:Float,val mean:Double,val count:Long)
    private data class Acc(var start:Long,var end:Long,var min:Float,var max:Float,var sum:Double,var count:Long){
        fun merge(other:Acc){start=minOf(start,other.start);end=maxOf(end,other.end);min=minOf(min,other.min);max=maxOf(max,other.max);sum+=other.sum;count+=other.count}
    }
    private var width=initialWidthNs
    private var slots=arrayOfNulls<Acc>(capacity)
    fun accept(timeNs:Long,value:Float){
        if(timeNs<0||!value.isFinite())return
        while(timeNs/width>=capacity){
            val next=arrayOfNulls<Acc>(capacity)
            for(i in slots.indices){val a=slots[i]?:continue;val j=i/2;val prior=next[j];if(prior==null)next[j]=a else prior.merge(a)}
            slots=next
            if(width>Long.MAX_VALUE/2){width=Long.MAX_VALUE;break}
            width*=2
        }
        val index=(timeNs/width).toInt().coerceIn(0,capacity-1)
        val a=Acc(timeNs,timeNs,value,value,value.toDouble(),1)
        val previous=slots[index]
        if(previous==null)slots[index]=a else previous.merge(a)
    }
    fun buckets():List<Bucket> = slots.filterNotNull().map{Bucket(it.start,it.end,it.min,it.max,it.sum/it.count,it.count)}
}
