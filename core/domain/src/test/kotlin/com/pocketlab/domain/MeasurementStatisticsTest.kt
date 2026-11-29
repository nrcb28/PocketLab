package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class MeasurementStatisticsTest{
    @Test fun descriptive(){
        val s=MeasurementStatistics.summarize(listOf(1.0,2.0,3.0,4.0,5.0))
        assertEquals(3.0,s.mean,1e-12);assertEquals(3.0,s.median,1e-12)
        assertEquals(2.0,s.q1,1e-12);assertEquals(4.0,s.q3,1e-12)
        assertEquals(kotlin.math.sqrt(2.5),s.sampleSd!!,1e-12)
        assertNull(MeasurementStatistics.summarize(listOf(3.0)).sampleSd)
    }
    @Test fun uncertainty(){
        val u=MeasurementStatistics.uncertainty(listOf(1.0,2.0,3.0),0.2)
        assertEquals(1/kotlin.math.sqrt(3.0),u.typeA,1e-12)
        assertEquals(2*kotlin.math.sqrt(1.0/3+0.04),u.expanded,1e-12)
        assertThrows(IllegalArgumentException::class.java){MeasurementStatistics.uncertainty(listOf(1.0),0.0)}
    }
    @Test fun regression(){
        val r=MeasurementStatistics.regress(listOf(1.0 to 3.0,2.0 to 5.0,3.0 to 7.0))
        assertEquals(2.0,r.slope,1e-12);assertEquals(1.0,r.intercept,1e-12)
        assertEquals(1.0,r.pearson!!,1e-12);assertEquals(0.0,r.residualRms,1e-12)
        assertNull(MeasurementStatistics.regress(listOf(1.0 to 2.0,2.0 to 2.0)).pearson)
        assertThrows(IllegalArgumentException::class.java){MeasurementStatistics.regress(listOf(1.0 to 1.0,1.0 to 3.0))}
        assertThrows(IllegalArgumentException::class.java){MeasurementStatistics.summarize(listOf(Double.NaN))}
    }
}
