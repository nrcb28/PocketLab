package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ScaleAndProtocolTest{
    @Test fun scaleCorrectsOnlyAccelerometer(){
        val i=Instrument.ACCELEROMETER
        val cfg=AcquisitionSettings(offsets=mapOf(i to listOf(.1f,.2f,.3f),Instrument.GYROSCOPE to listOf(.01f,0f,0f)),accelerometerScale=listOf(1.05f,.95f,1.1f))
        val s=SensorSample(i,0,listOf(.1f,.2f,9.80665f*1.1f+.3f),SampleQuality.HIGH,0)
        val corrected=cfg.calibrate(s)
        assertEquals(9.80665f,corrected.values[2],.0001f)
        assertEquals(0f,corrected.values[0],.0001f)
        assertEquals(1f,cfg.calibrate(s.copy(instrument=Instrument.GYROSCOPE,values=listOf(1.01f,0f,0f))).values[0],.0001f)
    }
    @Test fun oldProfilesUnchanged(){val i=Instrument.ACCELEROMETER;val c=AcquisitionSettings(offsets=mapOf(i to listOf(1f,2f,3f)));assertEquals(listOf(0f,0f,0f),c.calibrate(SensorSample(i,0,listOf(1f,2f,3f),SampleQuality.HIGH,0)).values)}
    @Test(expected=IllegalArgumentException::class) fun scaleRequiresOffset(){AcquisitionSettings(accelerometerScale=listOf(1f,1f,1f))}
    @Test(expected=IllegalArgumentException::class) fun rejectsZeroScale(){AcquisitionSettings(offsets=mapOf(Instrument.ACCELEROMETER to listOf(0f,0f,0f)),accelerometerScale=listOf(1f,0f,1f))}
    @Test(expected=IllegalArgumentException::class) fun rejectsNonFiniteScale(){AcquisitionSettings(offsets=mapOf(Instrument.ACCELEROMETER to listOf(0f,0f,0f)),accelerometerScale=listOf(1f,Float.NaN,1f))}
    @Test fun protocolHardware(){val p=UserProtocol("p","Light",setOf(Instrument.LIGHT,Instrument.COLOR),ExperimentPlan(30));assertEquals(setOf(Instrument.COLOR),p.missing(setOf(Instrument.LIGHT)))}
    @Test(expected=IllegalArgumentException::class) fun emptyProtocol(){UserProtocol("p","Empty",emptySet(),ExperimentPlan())}
    @Test(expected=IllegalArgumentException::class) fun blankTitle(){UserProtocol("p"," ",setOf(Instrument.LIGHT),ExperimentPlan())}
}
