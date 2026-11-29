package com.pocketlab.domain

/** Local, deterministic observations, not a medical, metrological or predictive model. */
object LabAdvisor {
    enum class Finding { NO_DATA, NON_FINITE, LOW_QUALITY, UNKNOWN_QUALITY, SEQUENCE_GAPS, CLIPPING, NO_RATE, LIMITED_SAMPLE, NO_FLAGS }
    data class Snapshot(val count:Long,val values:List<Float>,val quality:SampleQuality,val gaps:Long,val clipped:Boolean,val rateHz:Double?)
    fun assess(sample:Snapshot?):List<Finding>{
        if(sample==null||sample.count<=0||sample.values.isEmpty())return listOf(Finding.NO_DATA)
        val findings=mutableListOf<Finding>()
        if(sample.values.any{!it.isFinite()})findings+=Finding.NON_FINITE
        when(sample.quality){
            SampleQuality.LOW,SampleQuality.UNRELIABLE->findings+=Finding.LOW_QUALITY
            SampleQuality.UNKNOWN->findings+=Finding.UNKNOWN_QUALITY
            else->Unit
        }
        if(sample.gaps>0)findings+=Finding.SEQUENCE_GAPS
        if(sample.clipped)findings+=Finding.CLIPPING
        if(sample.rateHz==null||!sample.rateHz.isFinite()||sample.rateHz<=0) findings+=Finding.NO_RATE
        if(sample.count<10)findings+=Finding.LIMITED_SAMPLE
        return findings.ifEmpty{listOf(Finding.NO_FLAGS)}
    }

    enum class Difficulty { BASIC, INTERMEDIATE, ADVANCED }
    fun difficulty(preset:ExperimentPreset):Difficulty=when(preset){
        ExperimentPreset.LIGHT_COMPARISON,ExperimentPreset.COLOR_COMPARISON,ExperimentPreset.WIFI_COVERAGE,ExperimentPreset.PROXIMITY_TEST,ExperimentPreset.TILT_TEST->Difficulty.BASIC
        ExperimentPreset.MOTION,ExperimentPreset.ORIENTATION,ExperimentPreset.ENVIRONMENT,ExperimentPreset.ROTATION_TEST,ExperimentPreset.GNSS_ACCURACY,ExperimentPreset.MAGNETIC_FIELD,ExperimentPreset.VIBRATION_TEST->Difficulty.INTERMEDIATE
        ExperimentPreset.SOUND,ExperimentPreset.BAROMETRIC_HEIGHT->Difficulty.ADVANCED
    }
    data class Recommendation(val preset:ExperimentPreset,val usable:Set<Instrument>,val missing:Set<Instrument>){
        val complete:Boolean get()=missing.isEmpty()
    }
    fun recommend(available:Set<Instrument>,level:Difficulty?=null,includePartial:Boolean=false):List<Recommendation> =
        ExperimentPreset.entries.filter{level==null||difficulty(it)==level}
            .map{Recommendation(it,it.instruments.intersect(available),it.instruments-available)}
            .filter{it.usable.isNotEmpty()&&(includePartial||it.complete)}
            .sortedWith(compareByDescending<Recommendation>{it.complete}.thenBy{difficulty(it.preset).ordinal}.thenBy{it.preset.ordinal})

    /** The plot uses sample order, not actual timestamps. A cursor must not invent time. */
    fun sampleAt(values:List<Float>,fraction:Float):Pair<Int,Float>? {
        if(values.isEmpty()||!fraction.isFinite())return null
        val index=kotlin.math.round(fraction.coerceIn(0f,1f)*(values.size-1)).toInt()
        return values[index].takeIf{it.isFinite()}?.let{index to it}
    }
}
