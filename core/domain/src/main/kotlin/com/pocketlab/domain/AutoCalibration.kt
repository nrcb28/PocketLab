package com.pocketlab.domain

import kotlin.math.abs
import kotlin.math.sqrt

/** One-position software offset check, not a factory or multi-axis calibration. */
object AutoCalibration {
    val supported=setOf(Instrument.GYROSCOPE,Instrument.VIBRATION,Instrument.ACCELEROMETER)
    const val MIN_SAMPLES=20
    const val MAX_SAMPLES=1000
    const val MIN_SPAN_NS=2_000_000_000L
    enum class Status { ACCEPTABLE, UNSUPPORTED, INSUFFICIENT, INVALID, QUALITY, UNSTABLE, EXCESSIVE_OFFSET }
    data class Result(val status:Status,val count:Int,val reference:List<Float> = emptyList(),
        val mean:List<Float> = emptyList(),val deviation:List<Float> = emptyList(),val offsets:List<Float> = emptyList())
    fun reference(instrument:Instrument):List<Float> = when(instrument){
        Instrument.ACCELEROMETER->listOf(0f,0f,9.80665f)
        Instrument.GYROSCOPE,Instrument.VIBRATION->listOf(0f,0f,0f)
        else->emptyList()
    }
    fun estimate(instrument:Instrument,samples:List<SensorSample>):Result {
        fun fail(status:Status)=Result(status,samples.size)
        if(instrument !in supported)return fail(Status.UNSUPPORTED)
        if(samples.size !in MIN_SAMPLES..MAX_SAMPLES)return fail(Status.INSUFFICIENT)
        if(samples.any{it.instrument!=instrument||it.timestampNs<0||it.values.size!=3||it.values.any{v->!v.isFinite()}}||
            samples.zipWithNext().any{(a,b)->b.timestampNs<=a.timestampNs||b.sequence<=a.sequence})return fail(Status.INVALID)
        if(samples.last().timestampNs-samples.first().timestampNs<MIN_SPAN_NS)return fail(Status.INSUFFICIENT)
        if(samples.any{it.quality==SampleQuality.LOW||it.quality==SampleQuality.UNRELIABLE})return fail(Status.QUALITY)
        val ref=reference(instrument)
        val mean=(0..2).map{axis->samples.map{it.values[axis].toDouble()}.average()}
        val sd=(0..2).map{axis->sqrt(samples.sumOf{val d=it.values[axis]-mean[axis];d*d}/samples.size)}
        val offsets=(0..2).map{axis->mean[axis]-ref[axis]}
        val sigmaLimit=if(instrument==Instrument.GYROSCOPE)0.04 else 0.15
        val offsetLimit=if(instrument==Instrument.GYROSCOPE)0.20 else 1.0
        val status=when{
            sd.any{it>sigmaLimit}->Status.UNSTABLE
            offsets.any{abs(it)>offsetLimit}->Status.EXCESSIVE_OFFSET
            else->Status.ACCEPTABLE
        }
        return Result(status,samples.size,ref,mean.map{it.toFloat()},sd.map{it.toFloat()},if(status==Status.ACCEPTABLE)offsets.map{it.toFloat()}else emptyList())
    }
}
