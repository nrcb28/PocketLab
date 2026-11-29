package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ResilienceAdvancedTest{
    @Test fun earlyStop(){
        val s=ResilienceSimulation(300)
        s.snapshot(20);s.stopFault(20)
        assertEquals(ResilienceSimulation.Phase.RECOVERY,s.snapshot(20).phase)
        assertEquals(15,s.snapshot(20).unavailableSeconds)
        assertEquals(25,s.totalSeconds);assertTrue(s.snapshot(25).stoppedEarly)
        assertEquals(true,s.snapshot(25).fixtureIntact)
    }
    @Test fun scenarios(){
        val s=ResilienceSimulation(10,ResilienceSimulation.Scenario.DEGRADED)
        assertTrue(s.snapshot(10).degraded);assertTrue(s.snapshot(10).serviceAvailable)
        assertEquals(false,ResilienceSimulation(10,ResilienceSimulation.Scenario.DATA_FAULT).snapshot(20).fixtureIntact)
    }
}
