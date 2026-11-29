package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ImageMeasurementsTest{
    @Test fun histogramAndColor(){
        val s=ImageMeasurements.analyze(intArrayOf(0xff000000.toInt(),0xffffffff.toInt()))
        assertEquals(127.5,s.luma,1e-8);assertEquals(127.5,s.contrast,1e-8)
        assertEquals(0.5,s.darkFraction,1e-8);assertEquals(0.5,s.brightFraction,1e-8)
        assertEquals(2,s.histogram.sum());assertEquals(1,s.histogram.first());assertEquals(1,s.histogram.last())
        val red=ImageMeasurements.analyze(intArrayOf(0xffff0000.toInt()))
        assertEquals(255.0,red.red,0.0);assertEquals(0.0,red.green,0.0)
    }
    @Test fun geometry(){
        val a=ImageMeasurements.Point(0.0,0.0);val b=ImageMeasurements.Point(1.0,0.0);val c=ImageMeasurements.Point(1.0,1.0)
        assertEquals(100.0,ImageMeasurements.length(a,b,100,200),1e-8)
        assertEquals(90.0,ImageMeasurements.angle(a,b,c,100,200),1e-8)
        assertEquals(5.0,ImageMeasurements.calibratedLength(100.0,200.0,10.0),1e-8)
        assertThrows(IllegalArgumentException::class.java){ImageMeasurements.angle(a,a,c,100,200)}
        assertThrows(IllegalArgumentException::class.java){ImageMeasurements.calibratedLength(1.0,0.0,1.0)}
    }
}
