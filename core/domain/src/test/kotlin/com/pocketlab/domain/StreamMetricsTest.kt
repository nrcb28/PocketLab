package com.pocketlab.domain

import org.junit.Assert.*
import org.junit.Test

class StreamMetricsTest {
    @Test fun gapAndPause() {
        val m=StreamMetrics()
        m.accept(0,0,1.0);m.accept(3,30_000_000,3.0)
        assertEquals(2L,m.dropped);assertEquals(2L,m.count)
        m.newSegment();m.accept(0,5_000_000_000,5.0)
        assertEquals(2L,m.dropped);assertEquals(3L,m.count)
        assertEquals(3.0,m.statistics()!!.mean,1e-9)
        assertNull(m.rate())
    }
    @Test fun initialGapAndRate(){
        val m=StreamMetrics();m.accept(2,0,0.0);m.accept(3,10_000_000,1.0)
        assertEquals(2L,m.dropped);assertEquals(100.0,m.rate()!!,1e-9)
    }
    @Test fun dominantBin(){
        assertEquals(12000.0,Dsp.dominantFrequency(listOf(-50f,-40f,-5f,-20f,-60f),48000)!!,1e-9)
        assertNull(Dsp.dominantFrequency(List(5){-240f},48000))
    }
    @Test fun rejectInvalidAudio(){
        assertThrows(IllegalArgumentException::class.java){Dsp.dbfs(doubleArrayOf(Double.NaN))}
        assertThrows(IllegalArgumentException::class.java){Dsp.spectrum(DoubleArray(3))}
    }
}
