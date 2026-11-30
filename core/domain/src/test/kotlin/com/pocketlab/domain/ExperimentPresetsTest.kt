package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ExperimentPresetsTest{
    @Test fun onlyAvailableHardware(){
        assertEquals(setOf(Instrument.ACCELEROMETER),ExperimentPreset.MOTION.availableIn(setOf(Instrument.ACCELEROMETER,Instrument.LIGHT)))
        assertTrue(ExperimentPreset.SOUND.availableIn(emptySet()).isEmpty())
    }
    @Test fun extendedPresets(){
        assertEquals(14,ExperimentPreset.entries.size)
        assertEquals(setOf(Instrument.GPS),ExperimentPreset.GNSS_ACCURACY.instruments)
        assertTrue(LabAdvisor.recommend(setOf(Instrument.PROXIMITY)).any{it.preset==ExperimentPreset.PROXIMITY_TEST})
    }
    @Test fun validPlans(){
        ExperimentPreset.entries.forEach{
            assertTrue(it.instruments.isNotEmpty())
            assertNotNull(ExperimentPlan(it.durationSeconds).limitNs)
        }
    }
}
