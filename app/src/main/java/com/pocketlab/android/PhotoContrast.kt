package com.pocketlab.android
import android.graphics.Bitmap
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Optional bounded histogram stretch, one row of scratch storage. */
internal object PhotoContrast {
    private val nativeLoaded by lazy{if(!BuildConfig.RUST_MATH_INCLUDED)false else try{System.loadLibrary("pocketlab_math");true}catch(e:LinkageError){false}}
    private external fun nativeStretch(pixels:IntArray):Boolean
    suspend fun apply(bitmap:Bitmap){
        require(bitmap.isMutable&&bitmap.width in 1..2400&&bitmap.height in 1..2400)
        val count=bitmap.width*bitmap.height
        if(nativeLoaded&&count<=262144){
            val pixels=IntArray(count);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
            currentCoroutineContext().ensureActive()
            val ok=try{nativeStretch(pixels)}catch(e:LinkageError){false}
            currentCoroutineContext().ensureActive()
            if(ok){bitmap.setPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height);return}
        }
        val row=IntArray(bitmap.width);val hist=IntArray(256)
        fun gray(p:Int)=(77*((p ushr 16) and 255)+150*((p ushr 8) and 255)+29*(p and 255)) ushr 8
        for(y in 0 until bitmap.height){
            if(y%16==0)currentCoroutineContext().ensureActive()
            bitmap.getPixels(row,0,row.size,0,y,row.size,1)
            for(p in row)hist[gray(p)]++
        }
        val tail=bitmap.width*bitmap.height/100
        var lo=0;var hi=255;var sum=0
        while(lo<255&&sum+hist[lo]<=tail){sum+=hist[lo];lo++}
        sum=0
        while(hi>0&&sum+hist[hi]<=tail){sum+=hist[hi];hi--}
        if(hi-lo<24)return
        for(y in 0 until bitmap.height){
            if(y%16==0)currentCoroutineContext().ensureActive()
            bitmap.getPixels(row,0,row.size,0,y,row.size,1)
            for(i in row.indices){val g=((gray(row[i])-lo)*255/(hi-lo)).coerceIn(0,255);row[i]=(row[i] and -16777216) or (g shl 16) or (g shl 8) or g}
            bitmap.setPixels(row,0,row.size,0,y,row.size,1)
        }
    }
}
