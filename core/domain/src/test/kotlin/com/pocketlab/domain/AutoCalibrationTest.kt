package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test

class AutoCalibrationTest {
    private fun samples(i:Instrument,v:List<Float>,n:Int=100)=List(n){k->SensorSample(i,k*30_000_000L,v,SampleQuality.HIGH,k.toLong())}
    @Test fun gravityPreserved(){
        val i=Instrument.ACCELEROMETER
        val result=AutoCalibration.estimate(i,samples(i,listOf(.1f,-.2f,9.90665f)))
        assertEquals(AutoCalibration.Status.ACCEPTABLE,result.status)
        val cfg=AcquisitionSettings(offsets=mapOf(i to result.offsets))
        val corrected=cfg.calibrate(samples(i,listOf(.1f,-.2f,9.90665f)).first())
        assertEquals(9.80665f,corrected.values[2],.0001f)
        assertEquals(0f,corrected.values[0],.0001f)
    }
    @Test fun gyroZero(){val r=AutoCalibration.estimate(Instrument.GYROSCOPE,samples(Instrument.GYROSCOPE,listOf(.02f,-.03f,0f)));assertEquals(AutoCalibration.Status.ACCEPTABLE,r.status);assertEquals(.02f,r.offsets[0],.00001f)}
    @Test fun vibrationZero(){assertEquals(AutoCalibration.Status.ACCEPTABLE,AutoCalibration.estimate(Instrument.VIBRATION,samples(Instrument.VIBRATION,listOf(.01f,.02f,0f))).status)}
    @Test fun noSamples(){assertEquals(AutoCalibration.Status.INSUFFICIENT,AutoCalibration.estimate(Instrument.GYROSCOPE,emptyList()).status)}
    @Test fun shortSpan(){assertEquals(AutoCalibration.Status.INSUFFICIENT,AutoCalibration.estimate(Instrument.GYROSCOPE,samples(Instrument.GYROSCOPE,listOf(0f,0f,0f),20)).status)}
    @Test fun unstable(){val i=Instrument.GYROSCOPE;val s=samples(i,listOf(0f,0f,0f)).mapIndexed{k,v->v.copy(values=listOf(if(k%2==0)1f else -1f,0f,0f))};assertEquals(AutoCalibration.Status.UNSTABLE,AutoCalibration.estimate(i,s).status)}
    @Test fun upsideDown(){val i=Instrument.ACCELEROMETER;val r=AutoCalibration.estimate(i,samples(i,listOf(0f,0f,-9.8f)));assertEquals(AutoCalibration.Status.EXCESSIVE_OFFSET,r.status);assertTrue(r.offsets.isEmpty())}
    @Test fun rejectsLowQuality(){val i=Instrument.GYROSCOPE;assertEquals(AutoCalibration.Status.QUALITY,AutoCalibration.estimate(i,samples(i,listOf(0f,0f,0f)).map{it.copy(quality=SampleQuality.LOW)}).status)}
    @Test fun invalidValues(){val i=Instrument.GYROSCOPE;assertEquals(AutoCalibration.Status.INVALID,AutoCalibration.estimate(i,samples(i,listOf(Float.NaN,0f,0f))).status)}
    @Test fun duplicateTimestamp(){val i=Instrument.GYROSCOPE;assertEquals(AutoCalibration.Status.INVALID,AutoCalibration.estimate(i,samples(i,listOf(0f,0f,0f)).map{it.copy(timestampNs=0L)}).status)}
    @Test fun unsupported(){assertEquals(AutoCalibration.Status.UNSUPPORTED,AutoCalibration.estimate(Instrument.MAGNETOMETER,emptyList()).status)}
}
