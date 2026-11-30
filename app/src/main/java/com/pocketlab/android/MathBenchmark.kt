package com.pocketlab.android

import com.pocketlab.domain.FastSignalMath
import kotlinx.coroutines.*
import kotlin.math.*

internal object MathBenchmark{
    enum class Backend{KOTLIN,CPP,RUST}
    data class Timing(val backend:Backend,val medianMs:Double?,val relativeError:Double?,val passed:Boolean)
    data class Report(val n:Int,val repeats:Int,val workers:Int,val rows:List<Timing>,val batchMs:Double,val batchCount:Int)
    private fun input(n:Int)=DoubleArray(n){sin(it*.17)+.25*cos(it*.071)}
    private fun run(b:Backend,re:DoubleArray,im:DoubleArray):FastSignalMath.ComplexBuffer?=when(b){
        Backend.KOTLIN->FastSignalMath.transform(re,im)
        Backend.CPP->NativeFft.exactBackend(re,im,false,false)
        Backend.RUST->NativeFft.exactBackend(re,im,false,true)
    }
    private fun relative(expected:FastSignalMath.ComplexBuffer,actual:FastSignalMath.ComplexBuffer):Double{
        require(expected.re.size==actual.re.size&&expected.im.size==actual.im.size)
        var scale=1.0;var error=0.0
        for(i in expected.re.indices){
            scale=max(scale,hypot(expected.re[i],expected.im[i]))
            error=max(error,hypot(expected.re[i]-actual.re[i],expected.im[i]-actual.im[i]))
        }
        return error/scale
    }
    suspend fun measure(n:Int,repeats:Int,requestedWorkers:Int):Report=coroutineScope{
        require(n in 64..16384&&(n and (n-1))==0&&repeats in 3..20&&requestedWorkers in 1..4)
        val workers=minOf(requestedWorkers,Runtime.getRuntime().availableProcessors().coerceAtLeast(1),4)
        val re=input(n);val im=DoubleArray(n)
        val expected=FastSignalMath.transform(re,im)
        val rows=Backend.entries.map{b->
            ensureActive()
            val first=run(b,re,im)
            if(first==null)Timing(b,null,null,false)
            else{
                var maxError=relative(expected,first)
                repeat(2){ensureActive();run(b,re,im)?.let{maxError=max(maxError,relative(expected,it))}?:run{maxError=Double.POSITIVE_INFINITY}}
                val times=mutableListOf<Long>()
                repeat(repeats){
                    ensureActive();val start=System.nanoTime();val actual=run(b,re,im);val elapsed=System.nanoTime()-start
                    if(actual==null)maxError=Double.POSITIVE_INFINITY
                    else{times.add(elapsed);maxError=max(maxError,relative(expected,actual))}
                }
                val sorted=times.sorted()
                Timing(b,if(sorted.size==repeats)sorted[sorted.size/2]/1e6 else null,maxError.takeIf{it.isFinite()},maxError<=1e-9)
            }
        }
        // Parallelize independent transforms, not dependent butterfly stages.
        // Kotlin fallback only: native workspaces are not shared across worker threads.
        val count=8;val start=System.nanoTime()
        val checks=(0 until workers).map{worker->async(Dispatchers.Default){
            var good=true
            for(i in worker until count step workers){ensureActive();val result=FastSignalMath.transform(re,im);good=good&&relative(expected,result)<=1e-9}
            good
        }}.awaitAll()
        check(checks.all{it})
        Report(n,repeats,workers,rows,(System.nanoTime()-start)/1e6,count)
    }
}
