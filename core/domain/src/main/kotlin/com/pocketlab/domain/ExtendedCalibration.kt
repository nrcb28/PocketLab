package com.pocketlab.domain

import kotlin.math.*

/** Educational software-offset estimates. Scale, cross-axis coupling and soft iron are not corrected. */
object ExtendedCalibration {
    enum class Mode { SIX_FACE, MAGNETIC, REFERENCE }
    enum class Status { ACCEPTABLE, INSUFFICIENT, INVALID, QUALITY, UNSTABLE, COVERAGE, EXCESSIVE }
    data class Result(val status:Status,val offsets:List<Float> = emptyList(),val observed:List<Float> = emptyList(),val scale:List<Float> = emptyList())
    val references=setOf(Instrument.LIGHT,Instrument.PRESSURE,Instrument.TEMPERATURE,Instrument.HUMIDITY)
    val faces=listOf(listOf(1,0,0),listOf(-1,0,0),listOf(0,1,0),listOf(0,-1,0),listOf(0,0,1),listOf(0,0,-1))
    private fun valid(rows:List<SensorSample>,i:Instrument,min:Int,span:Long):Status? {
        if(rows.size !in min..3000)return Status.INSUFFICIENT
        if(rows.any{it.instrument!=i||it.timestampNs<0||it.values.size!=i.dimensions||it.values.any{v->!v.isFinite()}}||
            rows.zipWithNext().any{(a,b)->b.timestampNs<=a.timestampNs||b.sequence<=a.sequence})return Status.INVALID
        if(rows.last().timestampNs-rows.first().timestampNs<span)return Status.INSUFFICIENT
        if(rows.any{it.quality==SampleQuality.LOW||it.quality==SampleQuality.UNRELIABLE})return Status.QUALITY
        return null
    }
    private fun mean(rows:List<SensorSample>,axis:Int)=rows.map{it.values[axis].toDouble()}.average()
    private fun sd(rows:List<SensorSample>,axis:Int,m:Double)=sqrt(rows.sumOf{val d=it.values[axis]-m;d*d}/rows.size)
    fun face(rows:List<SensorSample>,index:Int):Result{
        if(index !in faces.indices)return Result(Status.INVALID)
        valid(rows,Instrument.ACCELEROMETER,20,2_000_000_000L)?.let{return Result(it)}
        val m=(0..2).map{mean(rows,it)}
        if((0..2).any{sd(rows,it,m[it])>0.15})return Result(Status.UNSTABLE)
        if((0..2).any{abs(m[it]-9.80665*faces[index][it])>1.5})return Result(Status.COVERAGE)
        return Result(Status.ACCEPTABLE,observed=m.map{it.toFloat()})
    }
    fun sixFace(means:List<List<Float>>):Result{
        if(means.size!=6||means.any{it.size!=3||it.any{v->!v.isFinite()}})return Result(Status.INVALID)
        if(means.indices.any{j->(0..2).any{abs(means[j][it]-9.80665*faces[j][it])>1.5}})return Result(Status.COVERAGE)
        val offsets=(0..2).map{(means[2*it][it]+means[2*it+1][it])/2f}
        val scale=(0..2).map{(means[2*it][it]-means[2*it+1][it])/19.6133f}
        if(offsets.any{abs(it)>1f}||scale.any{it !in .85f..1.15f})return Result(Status.EXCESSIVE)
        return Result(Status.ACCEPTABLE,offsets,scale=scale)
    }
    fun magnetic(rows:List<SensorSample>):Result{
        valid(rows,Instrument.MAGNETOMETER,100,5_000_000_000L)?.let{return Result(it)}
        val lo=(0..2).map{a->rows.minOf{it.values[a]}}
        val hi=(0..2).map{a->rows.maxOf{it.values[a]}}
        val center=(0..2).map{(hi[it]+lo[it])/2f}
        val radius=(0..2).map{(hi[it]-lo[it])/2f}
        if(radius.any{it !in 10f..100f}||radius.max()/radius.min()>2f)return Result(Status.COVERAGE)
        val octants=rows.map{r->(0..2).fold(0){mask,a->if(r.values[a]>=center[a])mask or (1 shl a) else mask}}.toSet()
        if(octants.size<6)return Result(Status.COVERAGE)
        if(center.any{abs(it)>100f})return Result(Status.EXCESSIVE)
        return Result(Status.ACCEPTABLE,center,observed=radius)
    }
    fun referenceRange(i:Instrument):ClosedFloatingPointRange<Double>?=when(i){
        Instrument.LIGHT->0.0..100000.0
        Instrument.PRESSURE->300.0..1200.0
        Instrument.TEMPERATURE->-30.0..60.0
        Instrument.HUMIDITY->0.0..100.0
        else->null
    }
    fun external(i:Instrument,ref:Double,rows:List<SensorSample>):Result{
        val range=referenceRange(i)?:return Result(Status.INVALID)
        if(!ref.isFinite()||ref !in range)return Result(Status.INVALID)
        // On-change sensors may not emit while steady. Refuse rather than fabricate samples.
        valid(rows,i,5,2_000_000_000L)?.let{return Result(it)}
        val m=mean(rows,0);val deviation=sd(rows,0,m)
        val limit=when(i){Instrument.LIGHT->max(2.0,ref*.03);Instrument.PRESSURE->.3;Instrument.TEMPERATURE->.3;else->1.0}
        val maxOffset=when(i){Instrument.LIGHT->max(5.0,ref*.25);Instrument.PRESSURE->30.0;Instrument.TEMPERATURE->5.0;else->15.0}
        if(m !in range)return Result(Status.INVALID)
        if(deviation>limit)return Result(Status.UNSTABLE)
        if(abs(m-ref)>maxOffset)return Result(Status.EXCESSIVE)
        return Result(Status.ACCEPTABLE,listOf((m-ref).toFloat()),listOf(m.toFloat()))
    }
}
