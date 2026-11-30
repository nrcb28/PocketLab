package com.pocketlab.android

import com.pocketlab.domain.FastSignalMath
import kotlin.math.abs

/** JNI is optional: checked Kotlin remains the authoritative fallback. */
internal object NativeFft{
    private val loaded:Boolean by lazy {
        if(!BuildConfig.NATIVE_MATH_INCLUDED)false else try{
            System.loadLibrary("pocketlab_math")
            // Compare known nontrivial output before enabling JNI.
            val re=doubleArrayOf(1.0,2.0,-3.0,4.0,0.5,-1.0,0.0,2.0)
            val im=doubleArrayOf(0.0,1.0,0.0,-2.0,0.0,0.0,3.0,0.0)
            val expected=FastSignalMath.transform(re,im)
            val actual=invoke(re,im,false,false)
            actual!=null&&re.indices.all{
                abs(actual.re[it]-expected.re[it])<=1e-10&&abs(actual.im[it]-expected.im[it])<=1e-10
            }
        }catch(e:LinkageError){false}catch(e:Exception){false}
    }
    private external fun nativeTransform(real:DoubleArray,imaginary:DoubleArray,outRe:DoubleArray,outIm:DoubleArray,inverse:Boolean):Boolean
    private external fun nativeRustTransform(real:DoubleArray,imaginary:DoubleArray,outRe:DoubleArray,outIm:DoubleArray,inverse:Boolean):Boolean
    private fun invoke(re:DoubleArray,im:DoubleArray,inverse:Boolean,rust:Boolean):FastSignalMath.ComplexBuffer?{
        val outRe=DoubleArray(re.size);val outIm=DoubleArray(re.size)
        val ok=if(rust)nativeRustTransform(re,im,outRe,outIm,inverse)else nativeTransform(re,im,outRe,outIm,inverse)
        return if(ok&&outRe.all{it.isFinite()}&&outIm.all{it.isFinite()})FastSignalMath.ComplexBuffer(outRe,outIm)else null
    }
    private val rustLoaded:Boolean by lazy {
        if(!loaded||!BuildConfig.RUST_MATH_INCLUDED)false else try{
            val re=doubleArrayOf(1.0,-2.0,3.0,4.0);val im=doubleArrayOf(0.0,1.0,-1.0,2.0)
            val e=FastSignalMath.transform(re,im);val a=invoke(re,im,false,true)
            a!=null&&re.indices.all{abs(a.re[it]-e.re[it])<=1e-10&&abs(a.im[it]-e.im[it])<=1e-10}
        }catch(e:LinkageError){false}catch(e:Exception){false}
    }
    fun exactBackend(real:DoubleArray,imaginary:DoubleArray,inverse:Boolean,rust:Boolean):FastSignalMath.ComplexBuffer?{
        val n=real.size;require(n in 2..16384&&(n and (n-1))==0&&imaginary.size==n)
        require(real.all{it.isFinite()&&abs(it)<=1e100}&&imaginary.all{it.isFinite()&&abs(it)<=1e100})
        if(if(rust)!rustLoaded else !loaded)return null
        return try{invoke(real,imaginary,inverse,rust)}catch(e:LinkageError){null}catch(e:Exception){null}
    }
    data class Result(val values:FastSignalMath.ComplexBuffer,val native:Boolean)
    fun transform(real:DoubleArray,imaginary:DoubleArray,inverse:Boolean):Result{
        val n=real.size
        require(n in 2..16384&&(n and (n-1))==0&&imaginary.size==n)
        require(real.all{it.isFinite()&&abs(it)<=1e100}&&imaginary.all{it.isFinite()&&abs(it)<=1e100})
        if(loaded){
            val result=try{invoke(real,imaginary,inverse,false)}catch(e:LinkageError){null}catch(e:Exception){null}
            if(result!=null)return Result(result,true)
        }
        return Result(FastSignalMath.transform(real,imaginary,inverse),false)
    }
}
