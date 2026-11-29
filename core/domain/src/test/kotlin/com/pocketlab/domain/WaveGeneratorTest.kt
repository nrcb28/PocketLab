package com.pocketlab.domain
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test
class WaveGeneratorTest{
    @Test fun boundedAndFaded(){
        WaveShape.entries.forEach{shape->
            val a=WaveGenerator.samples(shape,440,1)
            assertEquals(48000,a.size);assertEquals(0,a.first().toInt());assertEquals(0,a.last().toInt())
            assertTrue(a.any{it.toInt()!=0});assertTrue(a.all{abs(it.toInt())<=2622})
        }
        assertThrows(IllegalArgumentException::class.java){WaveGenerator.samples(WaveShape.SINE,20,1)}
        assertThrows(IllegalArgumentException::class.java){WaveGenerator.samples(WaveShape.SINE,440,6)}
    }
    @Test fun sinePeriod(){
        val a=WaveGenerator.samples(WaveShape.SINE,1000,1)
        for(i in 500..1000)assertEquals(a[i],a[i+48])
    }
    @Test fun markerBounds(){
        assertEquals(0L,ExperimentMarker(0,"Start").timestampNs)
        assertThrows(IllegalArgumentException::class.java){ExperimentMarker(-1,"x")}
        assertThrows(IllegalArgumentException::class.java){ExperimentMarker(0," ")}
        assertThrows(IllegalArgumentException::class.java){ExperimentMarker(0,"x".repeat(81))}
        assertThrows(IllegalArgumentException::class.java){ExperimentMarker(0,"a\nb")}
    }
}
