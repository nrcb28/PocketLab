package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ImageAnalysisTest{
    @Test fun flatAndEdges(){
        val flat=IntArray(25){0xff808080.toInt()}
        assertEquals(0.0,ImageAnalysis.edges(flat,5,5).sharpness,0.0)
        assertTrue(ImageAnalysis.edges(flat,5,5).magnitude.all{it==0})
        val edge=IntArray(25){if(it%5<2)0xff000000.toInt()else 0xffffffff.toInt()}
        assertTrue(ImageAnalysis.edges(edge,5,5).sharpness>0)
        assertTrue(ImageAnalysis.edges(edge,5,5).magnitude.any{it>0})
    }
    @Test fun componentsAndDifference(){
        val a=IntArray(25){0xff000000.toInt()}
        val b=a.copyOf();b[0]=-1;b[1]=-1;b[24]=-1
        assertEquals(2,ImageAnalysis.components(b,5,5,128,false,1).count)
        assertEquals(1,ImageAnalysis.components(b,5,5,128,false,2).count)
        assertEquals(2,ImageAnalysis.components(b,5,5,128,false,2).foregroundPixels)
        val d=ImageAnalysis.difference(a,b,5,5,10)
        assertEquals(3.0/25,d.changedFraction,1e-12);assertEquals(765.0/25,d.meanAbsolute,1e-12)
    }
    @Test fun calibratedArea(){
        val p=ImageMeasurements.Point(0.0,0.0)
        val q=ImageMeasurements.Point(1.0,0.0)
        val r=ImageMeasurements.Point(0.0,1.0)
        assertEquals(10000.0,ImageAnalysis.triangleArea(p,q,r,100,200),1e-12)
        assertEquals(100.0,ImageAnalysis.calibratedArea(10000.0,100.0,10.0),1e-12)
        assertThrows(IllegalArgumentException::class.java){ImageAnalysis.calibratedArea(5.0,0.0,10.0)}
    }
}
