package com.pocketlab.android

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Full-resolution source is decoded with a bounded target before running the local model. */
internal object PhotoOcr {
    private const val MAX_EDGE=2400
    data class Reading(val text:String,val candidates:List<String>,val exercises:List<String>,val matrices:List<String> = emptyList())
    suspend fun recognize(resolver:ContentResolver,uri:Uri):String=read(resolver,uri).text
    suspend fun read(resolver:ContentResolver,uri:Uri,enhance:Boolean=false):Reading=withContext(Dispatchers.IO){
        var bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver,uri)){decoder,info,_->
            val w=info.size.width;val h=info.size.height
            require(w>0&&h>0&&w.toLong()*h<=150_000_000L)
            val factor=minOf(1.0,MAX_EDGE.toDouble()/maxOf(w,h))
            decoder.setTargetSize((w*factor).toInt().coerceAtLeast(1),(h*factor).toInt().coerceAtLeast(1))
            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired=enhance
        }
        if(enhance){
            try{
                val corrected=PhotoPerspective.rectify(bitmap)
                if(corrected!==bitmap){bitmap.recycle();bitmap=corrected}
                PhotoContrast.apply(bitmap)
            }catch(e:Exception){bitmap.recycle();throw e}
        }
        val image=bitmap
        // ML Kit may continue after coroutine cancellation. Release bitmap only when its task ends.
        suspendCancellableCoroutine{continuation->
            val recognizer=try{TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)}catch(e:Exception){
                image.recycle();continuation.resumeWithException(e);return@suspendCancellableCoroutine
            }
            try{
                recognizer.process(InputImage.fromBitmap(image,0)).addOnCompleteListener{task->
                    try{
                        if(continuation.isActive){
                            if(task.isSuccessful){
                                val text=task.result.text
                                if(text.length<=6000){
                                    val elements=task.result.textBlocks.flatMap{it.lines}.flatMap{it.elements}
                                    val candidates=if(elements.size<=256)runCatching{
                                        val tokens=elements.mapNotNull{e->e.boundingBox?.let{b->
                                            com.pocketlab.domain.FormulaLayout.Token(e.text,b.left,b.top,b.right,b.bottom)
                                        }}
                                        if(tokens.size==elements.size)com.pocketlab.domain.FormulaLayout.candidates(tokens)else emptyList()
                                    }.getOrDefault(emptyList())else emptyList()
                                    val blocks=task.result.textBlocks.take(128).map{it.text}
                                    val matrices=task.result.textBlocks.take(24).mapNotNull{block->
                                        val es=block.lines.flatMap{it.elements}
                                        runCatching{
                                            val ts=es.mapNotNull{e->e.boundingBox?.let{b->com.pocketlab.domain.FormulaLayout.Token(e.text,b.left,b.top,b.right,b.bottom)}}
                                            if(ts.size==es.size)com.pocketlab.domain.MatrixLayout.reconstruct(ts)else null
                                        }.getOrNull()
                                    }.distinct().take(8)
                                    continuation.resume(Reading(text,candidates,com.pocketlab.domain.PhotoTaskRouter.exercises(blocks),matrices))
                                }
                                else continuation.resumeWithException(IllegalArgumentException("Recognized text exceeds limit"))
                            }else continuation.resumeWithException(task.exception?:IllegalStateException("Recognition failed"))
                        }
                    }finally{recognizer.close();image.recycle()}
                }
            }catch(e:Exception){
                recognizer.close();image.recycle()
                if(continuation.isActive)continuation.resumeWithException(e)
            }
        }
    }
}
