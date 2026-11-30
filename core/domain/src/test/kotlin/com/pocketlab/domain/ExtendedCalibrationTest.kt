package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ExtendedCalibrationTest{
    @Test fun sixFacesPreserveGravity(){
        val means=ExtendedCalibration.faces.map{f->f.mapIndexed{a,v->v*9.80665f+listOf(.1f,-.2f,.3f)[a]}}
        val r=ExtendedCalibration.sixFace(means)
        assertEquals(ExtendedCalibration.Status.ACCEPTABLE,r.status)
        assertEquals(.3f,r.offsets[2],.0001f)
        assertEquals(1f,r.scale[0],.0001f)
    }
    @Test fun rejectsRepeatedFace(){assertEquals(ExtendedCalibration.Status.COVERAGE,ExtendedCalibration.sixFace(List(6){listOf(0f,0f,9.80665f)}).status)}
    @Test fun rejectsIncomplete(){assertEquals(ExtendedCalibration.Status.INVALID,ExtendedCalibration.sixFace(emptyList()).status)}
    @Test fun externalOffset(){
        val i=Instrument.PRESSURE
        val rows=List(20){SensorSample(i,it*200_000_000L,listOf(1002f),SampleQuality.HIGH,it.toLong())}
        val r=ExtendedCalibration.external(i,1000.0,rows)
        assertEquals(ExtendedCalibration.Status.ACCEPTABLE,r.status)
        assertEquals(2f,r.offsets.single(),.0001f)
    }
    @Test fun invalidReference(){assertEquals(ExtendedCalibration.Status.INVALID,ExtendedCalibration.external(Instrument.HUMIDITY,101.0,emptyList()).status)}
    @Test fun sparseReference(){assertEquals(ExtendedCalibration.Status.INSUFFICIENT,ExtendedCalibration.external(Instrument.LIGHT,10.0,emptyList()).status)}
    @Test fun magneticCoverage(){
        val i=Instrument.MAGNETOMETER
        val rows=List(160){k->SensorSample(i,k*50_000_000L,List(3){a->(if((k shr a) and 1==1)25f else -25f)+listOf(2f,3f,4f)[a]},SampleQuality.HIGH,k.toLong())}
        val r=ExtendedCalibration.magnetic(rows)
        assertEquals(ExtendedCalibration.Status.ACCEPTABLE,r.status)
        assertEquals(listOf(2f,3f,4f),r.offsets)
    }
    @Test fun magneticNoRotation(){
        val i=Instrument.MAGNETOMETER
        val rows=List(160){SensorSample(i,it*50_000_000L,listOf(20f,20f,20f),SampleQuality.HIGH,it.toLong())}
        assertEquals(ExtendedCalibration.Status.COVERAGE,ExtendedCalibration.magnetic(rows).status)
    }
}
