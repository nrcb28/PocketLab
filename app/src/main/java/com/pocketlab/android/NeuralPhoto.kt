package com.pocketlab.android

import android.content.ContentResolver
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.*

/** Independent multimodal transcription, never a calculator or trusted command source. */
internal object NeuralPhoto {
    suspend fun transcribe(resolver:ContentResolver,uri:Uri):String?=withContext(Dispatchers.IO){
        val engine=try{createLocalAiEngine()}catch(e:Exception){return@withContext null}
        try{
            if(engine.status()!=LocalAiStatus.READY)return@withContext null
            val bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver,uri)){decoder,info,_->
                val w=info.size.width;val h=info.size.height
                require(w>0&&h>0&&w.toLong()*h<=150_000_000L)
                val f=minOf(1.0,1600.0/maxOf(w,h))
                decoder.setTargetSize((w*f).toInt().coerceAtLeast(1),(h*f).toInt().coerceAtLeast(1))
                decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
            }
            // Do not recycle while an asynchronous platform inference may still hold the bitmap.
            withTimeoutOrNull(45000){engine.transcribeImage(bitmap).takeIf{it.isNotBlank()&&it.length<=6000}}
        }catch(e:CancellationException){throw e}catch(e:Exception){null}finally{engine.close()}
    }
}
