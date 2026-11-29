package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class OpticalDistanceTest{
    @Test fun inverseWidth(){
        assertEquals(2.0,OpticalDistance.estimate(1.0,400.0,200.0),1e-10)
        assertEquals(0.5,OpticalDistance.estimate(1.0,400.0,800.0),1e-10)
        assertThrows(IllegalArgumentException::class.java){OpticalDistance.estimate(1.0,400.0,0.0)}
        assertThrows(IllegalArgumentException::class.java){OpticalDistance.estimate(Double.NaN,400.0,200.0)}
        assertThrows(IllegalArgumentException::class.java){OpticalDistance.estimate(1.0,-400.0,200.0)}
    }
}
