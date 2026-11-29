package com.pocketlab.domain

import kotlin.math.*

enum class DisplayFilter { NONE, LOW_PASS, MOVING_AVERAGE }

/** Filters affect display only; never modify stored calibrated samples. */
class DisplaySmoother(private val kind:DisplayFilter,private val cutoffHz:Double=5.0,private val size:Int=8){
    init { require(cutoffHz.isFinite()&&cutoffHz>0&&size in 1..1024) }
    private var lastTime:Long?=null
    private var last=0.0
    private val window=ArrayDeque<Float>()
    private var sum=0.0
    fun accept(t:Long,v:Float):Float{
        if(!v.isFinite())return v
        val prev=lastTime
        if(prev==null||t<=prev||t-prev>1_000_000_000L){window.clear();sum=0.0;last=v.toDouble()}
        val result=when(kind){
            DisplayFilter.NONE->v
            DisplayFilter.LOW_PASS->{
                if(prev!=null&&t>prev&&t-prev<=1_000_000_000L){
                    val dt=(t-prev)/1e9
                    val alpha=1-exp(-2*PI*cutoffHz*dt)
                    last+=alpha*(v-last)
                }
                last.toFloat()
            }
            DisplayFilter.MOVING_AVERAGE->{
                window.addLast(v);sum+=v
                if(window.size>size)sum-=window.removeFirst()
                (sum/window.size).toFloat()
            }
        }
        lastTime=t
        return result
    }
}
fun Instrument.scalar(values:List<Float>):Float = when(this){
    Instrument.COLOR -> values.take(3).takeIf{it.size==3}?.let{0.2126f*it[0]+0.7152f*it[1]+0.0722f*it[2]}?:Float.NaN
    Instrument.GPS -> values.getOrElse(2){Float.NaN}
    Instrument.AUDIO_SPECTRUM -> values.maxOrNull()?:Float.NaN
    else -> if(values.size==3)Dsp.magnitude(values) else values.firstOrNull()?:Float.NaN
}
val Instrument.supportsDisplayFilter:Boolean get()=this in setOf(Instrument.ACCELEROMETER,Instrument.GYROSCOPE,Instrument.MAGNETOMETER,Instrument.VIBRATION)
