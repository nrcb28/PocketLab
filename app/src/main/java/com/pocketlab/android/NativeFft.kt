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
            val actual=nativeTransform(re,im,false)
            actual!=null&&actual.size==2*re.size&&re.indices.all{
                abs(actual[it]-expected.re[it])<=1e-10&&abs(actual[it+re.size]-expected.im[it])<=1e-10
            }
        }catch(e:LinkageError){false}catch(e:Exception){false}
    }
    private external fun nativeTransform(real:DoubleArray,imaginary:DoubleArray,inverse:Boolean):DoubleArray?
    private external fun nativeRustTransform(real:DoubleArray,imaginary:DoubleArray,inverse:Boolean):DoubleArray?
    private val rustLoaded:Boolean by lazy {
        if(!loaded||!BuildConfig.RUST_MATH_INCLUDED)false else try{
            val re=doubleArrayOf(1.0,-2.0,3.0,4.0);val im=doubleArrayOf(0.0,1.0,-1.0,2.0)
            val e=FastSignalMath.transform(re,im);val a=nativeRustTransform(re,im,false)
            a!=null&&a.size==8&&re.indices.all{abs(a[it]-e.re[it])<=1e-10&&abs(a[it+4]-e.im[it])<=1e-10}
        }catch(e:LinkageError){false}catch(e:Exception){false}
    }
    fun exactBackend(real:DoubleArray,imaginary:DoubleArray,inverse:Boolean,rust:Boolean):FastSignalMath.ComplexBuffer?{
        val n=real.size;require(n in 2..16384&&(n and (n-1))==0&&imaginary.size==n)
        require(real.all{it.isFinite()&&abs(it)<=1e100}&&imaginary.all{it.isFinite()&&abs(it)<=1e100})
        if(if(rust)!rustLoaded else !loaded)return null
        val out=try{if(rust)nativeRustTransform(real,imaginary,inverse)else nativeTransform(real,imaginary,inverse)}catch(e:LinkageError){null}catch(e:Exception){null}
        return out?.takeIf{it.size==2*n&&it.all{v->v.isFinite()}}?.let{FastSignalMath.ComplexBuffer(it.copyOfRange(0,n),it.copyOfRange(n,2*n))}
    }
    data class Result(val values:FastSignalMath.ComplexBuffer,val native:Boolean)
    fun transform(real:DoubleArray,imaginary:DoubleArray,inverse:Boolean):Result{
        val n=real.size
        require(n in 2..16384&&(n and (n-1))==0&&imaginary.size==n)
        require(real.all{it.isFinite()&&abs(it)<=1e100}&&imaginary.all{it.isFinite()&&abs(it)<=1e100})
        if(loaded){
            val result=try{nativeTransform(real,imaginary,inverse)}catch(e:LinkageError){null}catch(e:Exception){null}
            if(result!=null&&result.size==2*n&&result.all{it.isFinite()})
                return Result(FastSignalMath.ComplexBuffer(result.copyOfRange(0,n),result.copyOfRange(n,2*n)),true)
        }
        return Result(FastSignalMath.transform(real,imaginary,inverse),false)
    }
}
