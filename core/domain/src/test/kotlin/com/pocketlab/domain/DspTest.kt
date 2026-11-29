package com.pocketlab.domain
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*

class DspTest {
    @Test fun vector() { assertEquals(5.0, Dsp.magnitude(listOf(3f,4f,0f)).toDouble(), 1e-6) }
    @Test fun pressureReference() { assertEquals(0.0, Dsp.altitude(1013.25), 1e-6) }
    @Test fun sineRms() {
        val x = List(1024) { sin(2*PI*it/1024) }
        assertEquals(1/sqrt(2.0), Dsp.statistics(x)!!.rms, 1e-9)
    }
    @Test fun fftOneKilohertz() {
        val n=4096; val fs=48000.0
        val s=Dsp.spectrum(DoubleArray(n){sin(2*PI*1000*it/fs)})
        val peak=s.indices.maxByOrNull { s[it] }!!
        assertTrue(abs(peak*fs/n-1000)<=fs/n)
    }
    @Test fun silence() { assertEquals(-240.0,Dsp.dbfs(DoubleArray(32)),1e-8) }
    @Test fun invalidStats() { assertNull(Dsp.statistics(listOf(Double.NaN))) }
}
