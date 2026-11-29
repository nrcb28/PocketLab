package com.pocketlab.domain

import org.junit.Assert.*
import org.junit.Test

class MeasurementGateTest {
    private fun sample(time:Long,sequence:Long,values:List<Float> = listOf(0f,0f,9.81f)) =
        SensorSample(Instrument.ACCELEROMETER,time,values,SampleQuality.HIGH,sequence)
    @Test fun invalidSamplesDoNotAdvanceGate(){
        val g=MeasurementGate(100)
        assertFalse(g.accept(sample(99,0)))
        assertFalse(g.accept(sample(100,-1)))
        assertFalse(g.accept(sample(100,0,listOf(1f))))
        assertFalse(g.accept(sample(100,0,listOf(0f,Float.NaN,1f))))
        assertTrue(g.accept(sample(100,0)))
        assertFalse(g.accept(sample(100,1)))
        assertFalse(g.accept(sample(101,0)))
        assertTrue(g.accept(sample(102,3)))
    }
    @Test fun audioStreamsIndependentAndDimensionsChecked(){
        val g=MeasurementGate(0)
        val level=SensorSample(Instrument.AUDIO_LEVEL,10,listOf(-20f),SampleQuality.UNKNOWN,0)
        val spectrum=level.copy(instrument=Instrument.AUDIO_SPECTRUM,values=List(513){-80f})
        assertTrue(g.accept(level));assertTrue(g.accept(spectrum))
        assertFalse(g.accept(spectrum.copy(timestampNs=11,sequence=1,values=List(514){0f})))
        assertTrue(g.accept(spectrum.copy(timestampNs=11,sequence=1,values=List(1025){0f})))
    }
}
