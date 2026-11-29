package com.pocketlab.domain

import org.junit.Assert.*
import org.junit.Test
class WifiStabilityTest {
    @Test fun excludesTargetDuplicatesWeakAndStale(){
        val t=WifiStability.Neighbor("a",2412,-45,10)
        val c=WifiStability.crowding(t,listOf(t,
            WifiStability.Neighbor("b",2412,-55,5),WifiStability.Neighbor("B",2412,-56,6),
            WifiStability.Neighbor("c",2417,-60,10),WifiStability.Neighbor("d",2437,-50,0),
            WifiStability.Neighbor("e",2412,-90,5),WifiStability.Neighbor("f",2412,-50,61)))!!
        assertEquals(1,c.coChannel);assertEquals(1,c.nearby24GHz)
        assertNull(WifiStability.crowding(t.copy(ageSeconds=61),emptyList()))
    }
    @Test fun noInventedMeasurements(){
        val s=WifiStability.summarize(listOf(
            WifiStability.Observation(WifiStability.Association.SELECTED,-50,100),
            WifiStability.Observation(WifiStability.Association.SELECTED,-70,50),
            WifiStability.Observation(WifiStability.Association.OTHER,-30,200),
            WifiStability.Observation(WifiStability.Association.DISCONNECTED),
            WifiStability.Observation(WifiStability.Association.UNKNOWN)))
        assertEquals(5,s.observations);assertEquals(2,s.selected);assertEquals(1,s.other)
        assertEquals(1,s.disconnected);assertEquals(1,s.unknown)
        assertEquals(-60.0,s.meanRssi!!,0.0);assertEquals(-70,s.minRssi!!)
        assertEquals(50,s.minLinkMbps!!);assertEquals(100,s.maxLinkMbps!!)
        assertNull(WifiStability.summarize(emptyList()).meanRssi)
    }
}
