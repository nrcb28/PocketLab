package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class TimelineTest{
    @Test fun boundedAndPreservesExtrema(){
        val t=Timeline(8,10)
        repeat(10000){i->t.accept(i*100L,if(i==123)-100f else if(i==456)200f else 1f)}
        val b=t.buckets()
        assertTrue(b.size<=8);assertEquals(10000L,b.sumOf{it.count})
        assertEquals(-100f,b.minOf{it.min},0f);assertEquals(200f,b.maxOf{it.max},0f)
        assertTrue(b.zipWithNext().all{(a,c)->a.endNs<=c.startNs})
    }
    @Test fun ignoresInvalidAndKeepsGap(){
        val t=Timeline(8,10)
        t.accept(0,2f);t.accept(60,4f);t.accept(10,Float.NaN);t.accept(-1,5f)
        assertEquals(2,t.buckets().size);assertEquals(60L,t.buckets().last().startNs)
    }
    @Test fun hugeTime(){
        val t=Timeline(8,10);t.accept(Long.MAX_VALUE,3f)
        assertEquals(1L,t.buckets().single().count)
    }
}
