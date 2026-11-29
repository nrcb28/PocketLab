package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class PerformanceMeterTest {
    @Test fun cpuHeapBattery(){
        val m=PerformanceMeter()
        assertNull(m.update(0,0,100,80).cpuPercentOneCore)
        val s=m.update(5_000_000_000,2500,200,78)
        assertEquals(50.0,s.cpuPercentOneCore!!,0.0)
        assertEquals(-2,s.batteryDeltaPoints!!)
        assertEquals(200.0,m.update(10_000_000_000,12500,50,79).cpuPercentOneCore!!,0.0)
        m.resetInterval()
        val r=m.update(15_000_000_000,14000,10,null)
        assertNull(r.cpuPercentOneCore);assertEquals(200L,r.peakJavaHeapBytes);assertNull(r.batteryDeltaPoints)
        assertNull(m.update(15_000_000_000,14000,10,101).cpuPercentOneCore)
    }
}
