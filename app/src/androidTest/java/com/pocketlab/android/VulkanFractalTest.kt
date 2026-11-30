package com.pocketlab.android

import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketlab.domain.ComplexValue
import com.pocketlab.domain.FractalMath
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VulkanFractalTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val requireGpu get() = InstrumentationRegistry.getArguments().getString("requireVulkan") == "true"

    private fun requireNative() {
        if (requireGpu) assertTrue("Native build required", BuildConfig.NATIVE_MATH_INCLUDED)
        else assumeTrue(BuildConfig.NATIVE_MATH_INCLUDED)
    }

    private fun gpuOrSkip(r: FractalMath.Raster?): FractalMath.Raster {
        if (requireGpu) assertNotNull("Physical validation requires a real Vulkan result", r)
        else assumeTrue("No compatible Vulkan compute device", r != null)
        return requireNotNull(r)
    }

    @Test fun packagedShaderAndStableRegion() {
        requireNative()
        context.assets.open("shaders/fractal.comp.spv").use { stream ->
            val magic = ByteArray(4)
            java.io.DataInputStream(stream).readFully(magic)
            assertArrayEquals(byteArrayOf(3, 2, 35, 7), magic)
        }
        val r = gpuOrSkip(VulkanFractal.render(context, null, 3.0, 3.0, 0.5, 64, 32))
        assertArrayEquals(FractalMath.render(null, 3.0, 3.0, 0.5, 64, 32).pixels, r.pixels)
    }

    @Test fun deepZoomUsesCpu() {
        assertNull(VulkanFractal.render(context, null, 0.0, 0.0, 0.0001, 64, 32))
        val cpu = FractalMath.render(null, 0.0, 0.0, 0.0001, 64, 32)
        assertEquals(64 * 64, cpu.pixels.size)
    }

    @Test fun oddDimensionsAndBoundedMaximum() {
        requireNative()
        // Stable interior/exterior regions avoid ambiguous FP32 boundary pixels.
        for (size in listOf(65, 257, 512)) {
            val r = gpuOrSkip(VulkanFractal.render(context, null, 3.0, 3.0, 0.5, size, 16))
            assertEquals(size * size, r.pixels.size)
            assertArrayEquals(FractalMath.render(null, 3.0, 3.0, 0.5, size, 16).pixels, r.pixels)
        }
        val julia = ComplexValue(0.0, 0.0)
        val r = gpuOrSkip(VulkanFractal.render(context, julia, 0.0, 0.0, 0.5, 65, 32))
        assertArrayEquals(FractalMath.render(julia, 0.0, 0.0, 0.5, 65, 32).pixels, r.pixels)
    }

    @Test fun repeatedDispatchAndTiming() {
        requireNative()
        val size = 256
        val cap = 64
        val power = context.getSystemService(PowerManager::class.java)
        fun thermal() = if (Build.VERSION.SDK_INT >= 29) power?.currentThermalStatus ?: -1 else -1
        // Warm both backends; timings include native setup, output and color conversion.
        gpuOrSkip(VulkanFractal.render(context, null, 0.0, 0.0, 0.5, size, cap))
        FractalMath.render(null, 0.0, 0.0, 0.5, size, cap)
        for (i in 0 until 5) {
            val before = thermal()
            var start = SystemClock.elapsedRealtimeNanos()
            val cpu = FractalMath.render(null, 0.0, 0.0, 0.5, size, cap)
            val cpuNs = SystemClock.elapsedRealtimeNanos() - start
            start = SystemClock.elapsedRealtimeNanos()
            val gpu = gpuOrSkip(VulkanFractal.render(context, null, 0.0, 0.0, 0.5, size, cap))
            val gpuNs = SystemClock.elapsedRealtimeNanos() - start
            assertArrayEquals(cpu.pixels, gpu.pixels)
            assertNotSame(cpu.pixels, gpu.pixels)
            Log.i("PocketLabVulkan", "sample=$i cpuNs=$cpuNs gpuNs=$gpuNs thermalBefore=$before thermalAfter=${thermal()}")
        }
    }
}
