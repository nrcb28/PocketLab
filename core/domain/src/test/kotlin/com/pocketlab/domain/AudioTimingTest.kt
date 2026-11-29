package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class AudioTimingTest{
    @Test fun hardwareAndFallback(){
        val t=AudioTiming(48000,1024)
        val a=t.select(1_100_000_000,1024,512,1_000_000_000)!!
        assertEquals(1_000_000_000L,a.timestampNs);assertFalse(a.estimated)
        val b=t.select(1_120_000_000,1536,1024,2_000_000_000)!!
        assertTrue(b.estimated);assertTrue(b.timestampNs>a.timestampNs)
        assertNull(t.select(1_120_000_000,1536,null,null))
    }
    @Test fun staleFutureAndShortWindows(){
        val t=AudioTiming(44100,2048)
        assertNull(t.select(10,100,null,null))
        assertNull(t.select(10,2048,null,null))
        assertTrue(t.select(4_000_000_000,2048,1024,1)!!.estimated)
        assertTrue(t.select(4_100_000_000,3072,2048,Long.MAX_VALUE)!!.estimated)
    }
}
