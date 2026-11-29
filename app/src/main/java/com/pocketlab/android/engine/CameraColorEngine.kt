package com.pocketlab.android.engine

import android.content.Context
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.pocketlab.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.util.concurrent.Executors

object CameraColorEngine{
    private class Owner:LifecycleOwner{
        private val registry=LifecycleRegistry(this)
        override val lifecycle:Lifecycle get()=registry
        fun start(){registry.currentState=Lifecycle.State.RESUMED}
        fun stop(){if(registry.currentState.isAtLeast(Lifecycle.State.CREATED))registry.currentState=Lifecycle.State.DESTROYED}
    }
    fun observe(context:Context):Flow<SensorSample> = callbackFlow{
        val owner=Owner()
        val executor=Executors.newSingleThreadExecutor()
        val future=ProcessCameraProvider.getInstance(context)
        var provider:ProcessCameraProvider?=null
        val analysis=ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        var last=0L;var sequence=0L
        analysis.setAnalyzer(executor){image->
            try{
                val now=SystemClock.elapsedRealtimeNanos()
                if(last==0L||now-last>=100_000_000L){
                    last=now
                    val values=meanCenter(image)
                    trySend(SensorSample(Instrument.COLOR,now,values,SampleQuality.UNKNOWN,sequence++,timestampEstimated=true))
                }
            }catch(e:Exception){close(e)}
            finally{image.close()}
        }
        future.addListener({
            if(!isClosedForSend){
                try{
                    val p=future.get();provider=p;owner.start()
                    p.bindToLifecycle(owner,CameraSelector.DEFAULT_BACK_CAMERA,analysis)
                }catch(e:Exception){close(e)}
            }
        },context.mainExecutor)
        awaitClose{
            analysis.clearAnalyzer()
            provider?.unbind(analysis)
            owner.stop()
            executor.shutdown()
        }
    }.flowOn(Dispatchers.Main.immediate).buffer(8)
    private fun meanCenter(image:ImageProxy):List<Float>{
        val planes=image.planes
        require(planes.size==3)
        val crop=image.cropRect
        val cx=(crop.left+crop.right)/2
        val cy=(crop.top+crop.bottom)/2
        val radius=minOf(24,crop.width()/4,crop.height()/4).coerceAtLeast(1)
        fun pixel(plane:ImageProxy.PlaneProxy,x:Int,y:Int):Int{
            val index=y*plane.rowStride+x*plane.pixelStride+plane.buffer.position()
            return plane.buffer.get(index).toInt() and 255
        }
        val sum=LongArray(3);var count=0
        for(y in maxOf(crop.top,cy-radius) until minOf(crop.bottom,cy+radius) step 2)
            for(x in maxOf(crop.left,cx-radius) until minOf(crop.right,cx+radius) step 2){
                val yy=pixel(planes[0],x,y);val uu=pixel(planes[1],x/2,y/2);val vv=pixel(planes[2],x/2,y/2)
                val rgb=ColorMath.packedRgb(yy,uu,vv)
                sum[0]+=(rgb shr 16 and 255).toLong();sum[1]+=(rgb shr 8 and 255).toLong();sum[2]+=(rgb and 255).toLong()
                count++
            }
        require(count>0)
        return sum.map{it.toFloat()/count}
    }
}
