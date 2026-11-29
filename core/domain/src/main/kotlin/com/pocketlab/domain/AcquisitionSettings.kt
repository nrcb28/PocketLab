package com.pocketlab.domain

data class AcquisitionSettings(
    val fftSize: Int = 1024,
    val window: Dsp.Window = Dsp.Window.HANN,
    val pressureReference: Double = 1013.25,
    val offsets: Map<Instrument,List<Float>> = emptyMap(),
    val splOffset: Double? = null,
    val displayFilter: DisplayFilter = DisplayFilter.NONE
) {
    init {
        require(fftSize in listOf(1024,2048,4096,8192))
        require(pressureReference.isFinite() && pressureReference in 300.0..1200.0)
        require(splOffset == null || splOffset.isFinite())
        require(offsets.all { (i,v) -> i !in setOf(Instrument.AUDIO_LEVEL,Instrument.AUDIO_SPECTRUM,Instrument.COMPASS,Instrument.ALTITUDE,Instrument.GPS,Instrument.WIFI,Instrument.COLOR,Instrument.BLE) && v.size == i.dimensions && v.all { it.isFinite() } })
    }
    fun calibrate(sample: SensorSample): SensorSample {
        val offset=offsets[sample.instrument] ?: return sample
        if(sample.values.size!=offset.size)return sample
        return sample.copy(values=sample.values.mapIndexed { i,v -> v-offset[i] })
    }
}
