package com.pocketlab.android

import kotlin.math.abs

/** Explicit native backend. Unavailability and numerical rejection are not silent successes. */
internal object NativeLinearAlgebra {
    private const val MAX_DIM=128
    enum class Status { SUCCESS, INVALID, SINGULAR, NON_FINITE, UNAVAILABLE }
    data class Result(val status:Status,val values:DoubleArray=DoubleArray(0))
    private external fun nativeOperation(a:DoubleArray,b:DoubleArray,m:Int,k:Int,n:Int,solve:Boolean):DoubleArray?
    private val loaded:Boolean by lazy {
        if(!BuildConfig.RUST_MATH_INCLUDED)false else try{
            System.loadLibrary("pocketlab_math")
            val probe=nativeOperation(doubleArrayOf(2.0),doubleArrayOf(3.0),1,1,1,false)
            probe!=null&&probe.contentEquals(doubleArrayOf(0.0,6.0))
        }catch(e:LinkageError){false}catch(e:Exception){false}
    }
    fun multiply(a:DoubleArray,b:DoubleArray,m:Int,k:Int,n:Int):Result=operation(a,b,m,k,n,false)
    fun solve(a:DoubleArray,b:DoubleArray,n:Int):Result=operation(a,b,n,n,1,true)
    private fun operation(a:DoubleArray,b:DoubleArray,m:Int,k:Int,n:Int,solve:Boolean):Result {
        if(m !in 1..MAX_DIM||k !in 1..MAX_DIM||n !in 1..MAX_DIM||a.size!=m*k||b.size!=k*n||
            a.any{!it.isFinite()||abs(it)>1e100}||b.any{!it.isFinite()||abs(it)>1e100})return Result(Status.INVALID)
        if(!loaded)return Result(Status.UNAVAILABLE)
        val out=try{nativeOperation(a,b,m,k,n,solve)}catch(e:LinkageError){null}catch(e:Exception){null}
        if(out==null||out.isEmpty())return Result(Status.UNAVAILABLE)
        return when(out[0]){
            0.0->if(out.size==1+m*n&&(1 until out.size).all{out[it].isFinite()})Result(Status.SUCCESS,out.copyOfRange(1,out.size))else Result(Status.NON_FINITE)
            1.0->Result(Status.INVALID)
            2.0->Result(Status.SINGULAR)
            3.0->Result(Status.NON_FINITE)
            else->Result(Status.UNAVAILABLE)
        }
    }
}
