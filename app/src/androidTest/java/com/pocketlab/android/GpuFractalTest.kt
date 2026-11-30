package com.pocketlab.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pocketlab.domain.FractalMath
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GpuFractalTest {
    @Test fun optionalComputePreviewMatchesStableRegion(){
        val r=GpuFractal.render(null,3.0,3.0,0.5,64,32)
        assumeTrue("No ES 3.1 compute context",r!=null)
        val actual=requireNotNull(r)
        val expected=FractalMath.render(null,3.0,3.0,0.5,64,32)
        assertArrayEquals(expected.pixels,actual.pixels)
    }
    @Test fun rejectsDeepZoomForFp32(){
        assertNull(GpuFractal.render(null,0.0,0.0,0.0001,64,32))
    }
}
