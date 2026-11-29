package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class OpticalSeriesTest{
    @Test fun motion(){
        val frames=(0..4).map{i->OpticalSeries.Frame(i*1000000000L,10,10,IntArray(100){j->if(j/10 in 2..3&&j%10 in i..i+1)255 else 0})}
        val m=OpticalSeries.track(frames,200,false)
        assertEquals(5,m.points.size);assertEquals(4.0,m.distancePx,1e-10);assertEquals(1.0,m.meanSpeedPxPerSecond!!,1e-10)
    }
    @Test fun rejectsAmbiguityAndDoesNotBridgeMissingFrames(){
        fun frame(t:Long,vararg xs:Int)=OpticalSeries.Frame(t,12,8,IntArray(96){i->if(i/12 in 2..3&&xs.any{x->i%12 in x..x+1})255 else 0})
        val m=OpticalSeries.track(listOf(frame(0,0),frame(1000000000,1,8),frame(2000000000,4),frame(3000000000,5)),200,false)
        assertEquals(1,m.missing)
        assertEquals(3,m.points.size)
        assertEquals(1.0,m.distancePx,1e-10)
        assertEquals(1.0,m.meanSpeedPxPerSecond!!,1e-10)
    }
    @Test fun flicker(){
        val f=(0..99).map{i->OpticalSeries.Frame(i*100000000L,1,1,intArrayOf((120+50*kotlin.math.sin(2*kotlin.math.PI*2*i/10)).toInt()))}
        assertEquals(2.0,OpticalSeries.flicker(f).frequencyHz!!,.12)
        assertNull(OpticalSeries.flicker(f.map{it.copy(gray=intArrayOf(100))}).frequencyHz)
    }
    @Test fun geometryAndSpectrum(){
        val p=listOf(ImageMeasurements.Point(0.0,0.0),ImageMeasurements.Point(1.0,0.0),ImageMeasurements.Point(1.0,1.0),ImageMeasurements.Point(0.0,1.0))
        assertEquals(200.0,OpticalSeries.polygonArea(p,10,20),1e-9)
        assertThrows(IllegalArgumentException::class.java){OpticalSeries.polygonArea(listOf(p[0],p[2],p[1],p[3]),10,20)}
        assertEquals(550.0,OpticalSeries.wavelength(5.0,0.0,500.0,10.0,600.0),1e-9)
        assertThrows(IllegalArgumentException::class.java){OpticalSeries.wavelength(11.0,0.0,500.0,10.0,600.0)}
        assertArrayEquals(intArrayOf(255,0),OpticalSeries.filter(intArrayOf(0,-1),2,1,OpticalSeries.Filter.INVERT,128))
    }
}
