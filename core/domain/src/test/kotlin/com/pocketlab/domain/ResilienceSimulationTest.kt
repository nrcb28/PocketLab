package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ResilienceSimulationTest{
    @Test fun phasesAndIntegrity(){
        val s=ResilienceSimulation(60)
        assertEquals(ResilienceSimulation.Phase.BASELINE,s.snapshot(0).phase)
        assertEquals(ResilienceSimulation.Phase.CONGESTION,s.snapshot(5).phase)
        assertFalse(s.snapshot(64).serviceAvailable)
        assertEquals(ResilienceSimulation.Phase.RECOVERY,s.snapshot(65).phase)
        assertNull(s.snapshot(69).fixtureIntact)
        assertEquals(ResilienceSimulation.Phase.COMPLETE,s.snapshot(70).phase)
        assertEquals(true,s.snapshot(70).fixtureIntact)
        assertTrue(s.snapshot(70).serviceAvailable)
    }
    @Test fun durationBounds(){
        assertThrows(IllegalArgumentException::class.java){ResilienceSimulation(0)}
        assertThrows(IllegalArgumentException::class.java){ResilienceSimulation(301)}
        assertEquals(11,ResilienceSimulation(1).totalSeconds)
        assertEquals(310,ResilienceSimulation(300).totalSeconds)
    }
    @Test fun changedFixtureHasDifferentDigest(){
        assertFalse(java.security.MessageDigest.isEqual(
            ResilienceSimulation.digest(byteArrayOf(1,2,3)),
            ResilienceSimulation.digest(byteArrayOf(1,2,4))))
    }
}
