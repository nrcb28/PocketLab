package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ExperimentPresetsTest{
    @Test fun onlyAvailableHardware(){
        assertEquals(setOf(Instrument.ACCELEROMETER),ExperimentPreset.MOTION.availableIn(setOf(Instrument.ACCELEROMETER,Instrument.LIGHT)))
        assertTrue(ExperimentPreset.SOUND.availableIn(emptySet()).isEmpty())
    }
    @Test fun validPlans(){
        ExperimentPreset.entries.forEach{
            assertTrue(it.instruments.isNotEmpty())
            assertNotNull(ExperimentPlan(it.durationSeconds).limitNs)
        }
    }
}
