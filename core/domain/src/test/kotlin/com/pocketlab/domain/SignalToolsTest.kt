package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class SignalToolsTest {
    @Test fun gpsIsAccuracyNotMagnitude(){assertEquals(7f,Instrument.GPS.scalar(listOf(40f,-3f,7f)),0f)}
    @Test fun movingAverageAndGap(){
        val s=DisplaySmoother(DisplayFilter.MOVING_AVERAGE,size=2)
        assertEquals(2f,s.accept(0,2f),0f);assertEquals(3f,s.accept(10,4f),0f)
        assertEquals(5f,s.accept(20,6f),0f);assertEquals(9f,s.accept(2_000_000_000,9f),0f)
    }
    @Test fun lowPassStep(){
        val s=DisplaySmoother(DisplayFilter.LOW_PASS,1.0)
        s.accept(0,0f)
        val y=s.accept(100_000_000,10f)
        assertTrue(y>0&&y<10)
    }
}
