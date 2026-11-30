package com.pocketlab.android
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketlab.domain.FractalMath
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VulkanFractalTest{
    @Test fun packagedShaderAndStableRegion(){
        assumeTrue(BuildConfig.NATIVE_MATH_INCLUDED)
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        context.assets.open("shaders/fractal.comp.spv").use{stream->
            val magic=ByteArray(4)
            java.io.DataInputStream(stream).readFully(magic)
            assertArrayEquals(byteArrayOf(3,2,35,7),magic)
        }
        val r=VulkanFractal.render(context,null,3.0,3.0,0.5,64,32)
        assumeTrue("No compatible Vulkan compute device",r!=null)
        val expected=FractalMath.render(null,3.0,3.0,0.5,64,32)
        assertArrayEquals(expected.pixels,requireNotNull(r).pixels)
    }
    @Test fun deepZoomUsesCpu(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertNull(VulkanFractal.render(context,null,0.0,0.0,0.0001,64,32))
    }
}
