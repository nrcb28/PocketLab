package com.pocketlab.android

import android.content.Context
import com.pocketlab.domain.ComplexValue
import com.pocketlab.domain.FractalMath
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Explicit native Vulkan FP32 preview. A missing loader/asset/device falls back to CPU. */
internal object VulkanFractal {
    private val loaded by lazy{
        if(!BuildConfig.NATIVE_MATH_INCLUDED)false else try{System.loadLibrary("pocketlab_vulkan");true}catch(e:LinkageError){false}
    }
    // Cache only trusted, validated asset words; JNI copies them and never mutates the array.
    @Volatile private var cachedShader:IntArray?=null
    private fun shader(context:Context):IntArray?{
        cachedShader?.let{return it}
        return synchronized(this){
            cachedShader?.let{return@synchronized it}
            val bytes=context.assets.open("shaders/fractal.comp.spv").use{stream->
                val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){val n=stream.read(buffer);if(n<0)break;if(out.size()+n>1048576)return@synchronized null;out.write(buffer,0,n)}
                out.toByteArray()
            }
            if(bytes.size<20||bytes.size%4!=0)return@synchronized null
            val code=IntArray(bytes.size/4)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(code)
            if(code[0]!=0x07230203)return@synchronized null
            cachedShader=code
            code
        }
    }
    private external fun nativeRender(shader:IntArray,size:Int,iterations:Int,julia:Boolean,cx:Float,cy:Float,span:Float,re:Float,im:Float):IntArray?
    fun render(context:Context,julia:ComplexValue?,cx:Double,cy:Double,span:Double,size:Int,iterations:Int):FractalMath.Raster?{
        require(size in 64..512&&iterations in 16..512&&cx.isFinite()&&cy.isFinite()&&abs(cx)<=4&&abs(cy)<=4&&span in 1e-12..8.0)
        require(julia==null||(abs(julia.re)<=4&&abs(julia.im)<=4))
        if(!loaded||span<0.01)return null
        return try{
            val code=shader(context)?:return null
            val steps=nativeRender(code,size,iterations,julia!=null,cx.toFloat(),cy.toFloat(),span.toFloat(),(julia?.re?:0.0).toFloat(),(julia?.im?:0.0).toFloat())?:return null
            if(steps.size!=size*size||steps.any{it !in 0..iterations})return null
            FractalMath.Raster(size,size,IntArray(steps.size){i->
                if(steps[i]==iterations)0xff000000.toInt()else{
                    val t=steps[i].toDouble()/iterations
                    0xff000000.toInt() or ((255*sqrt(t)).toInt() shl 16) or ((255*t).toInt() shl 8) or (255*(1-t)).toInt()
                }
            })
        }catch(e:Exception){null}catch(e:LinkageError){null}
    }
}
