package com.pocketlab.domain

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PerformanceRegressionTest {
    @Test fun reusableFftDoesNotRetainOldData(){
        for(n in listOf(1024,2048,4096,8192)){
            val plan=Dsp.FftPlan(n)
            val signal=DoubleArray(n){sin(2*PI*32*it/n)}
            val first=plan.spectrum(signal)
            assertEquals(32,first.indices.maxByOrNull{first[it]})
            assertTrue(plan.spectrum(DoubleArray(n)).all{it<=-239.0})
            assertArrayEquals(first,plan.spectrum(signal),1e-10)
        }
    }
    @Test fun packedColorMatchesArray(){
        for(y in listOf(16,64,128,235))for(u in listOf(16,128,240))for(v in listOf(16,128,240)){
            val packed=ColorMath.packedRgb(y,u,v)
            val rgb=ColorMath.rgb(y,u,v)
            assertEquals(rgb[0],packed shr 16 and 255)
            assertEquals(rgb[1],packed shr 8 and 255)
            assertEquals(rgb[2],packed and 255)
        }
    }
    @Test fun peakSkipsDcAndInvalid(){
        assertEquals(12000.0,Dsp.dominantFrequency(listOf(0f,Float.NaN,-3f,-10f,-20f),48000)!!,0.0)
    }
}
