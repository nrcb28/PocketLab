package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ResilienceRecoveryTest{
    @Test fun customRecovery(){
        val m=ResilienceSimulation(10,ResilienceSimulation.Scenario.DEGRADED,20)
        assertEquals(35,m.totalSeconds);assertEquals(10,m.snapshot(15).degradedSeconds)
        assertEquals(ResilienceSimulation.Phase.RECOVERY,m.snapshot(34).phase)
        assertEquals(ResilienceSimulation.Phase.COMPLETE,m.snapshot(35).phase)
        assertThrows(IllegalArgumentException::class.java){ResilienceSimulation(10,recoverySeconds=31)}
    }
}
