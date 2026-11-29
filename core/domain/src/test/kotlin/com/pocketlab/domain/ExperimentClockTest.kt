package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ExperimentClockTest{
    @Test fun excludesPauseAndStopsAtLimit(){
        val clock=ExperimentClock(10_000_000_000)
        clock.resume(1_000_000_000)
        clock.pause(4_000_000_000)
        assertEquals(3_000_000_000L,clock.elapsed(99_000_000_000))
        clock.resume(100_000_000_000)
        assertFalse(clock.expired(106_999_999_999))
        assertTrue(clock.expired(107_000_000_000))
        clock.pause(107_000_000_000)
        assertEquals(10_000_000_000L,clock.elapsed(200_000_000_000))
    }
    @Test fun idempotentAndUnlimited(){
        val clock=ExperimentClock()
        clock.resume(10);clock.resume(20);clock.pause(30);clock.pause(100)
        assertEquals(20L,clock.elapsed(500));assertNull(clock.remaining(500))
        assertFalse(clock.expired(500))
    }
    @Test fun planBounds(){
        assertNull(ExperimentPlan().limitNs)
        assertEquals(60_000_000_000L,ExperimentPlan(60).limitNs!!)
        assertThrows(IllegalArgumentException::class.java){ExperimentPlan(-1)}
        assertThrows(IllegalArgumentException::class.java){ExperimentPlan(86401)}
        assertThrows(IllegalArgumentException::class.java){ExperimentPlan(tags=List(11){"tag"})}
    }
}
