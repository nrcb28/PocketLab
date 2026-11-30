package com.pocketlab.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Conservative bright-page quadrilateral detector. Returns the original on ambiguity. */
internal object PhotoPerspective {
    suspend fun rectify(source:Bitmap):Bitmap{
        val w=source.width;val h=source.height
        if(w<160||h<160)return source
        val factor=minOf(1.0,192.0/max(w,h))
        val sw=(w*factor).roundToInt().coerceAtLeast(1);val sh=(h*factor).roundToInt().coerceAtLeast(1)
        val small=Bitmap.createScaledBitmap(source,sw,sh,true)
        val pixels=IntArray(sw*sh)
        try{small.getPixels(pixels,0,sw,0,0,sw,sh)}finally{if(small!==source)small.recycle()}
        fun gray(p:Int)=(77*((p ushr 16) and 255)+150*((p ushr 8) and 255)+29*(p and 255)) ushr 8
        var border=0L;var count=0
        for(y in 0 until sh)for(x in 0 until sw)if(x==0||x==sw-1||y==0||y==sh-1){border+=gray(pixels[y*sw+x]);count++}
        if(count==0||border/count>170)return source
        val threshold=max(175,(border/count+45).toInt())
        var tl=-1;var tr=-1;var br=-1;var bl=-1;var bright=0
        fun score(i:Int,kind:Int):Int{
            val x=i%sw;val y=i/sw
            return when(kind){0->x+y;1->-x+y;2->-x-y;else->x-y}
        }
        // Require a local bright neighborhood to suppress isolated highlights.
        for(y in 2 until sh-2){
            currentCoroutineContext().ensureActive()
            for(x in 2 until sw-2){
                val i=y*sw+x
                if(gray(pixels[i])<threshold||gray(pixels[i-1])<threshold||gray(pixels[i+1])<threshold||gray(pixels[i-sw])<threshold||gray(pixels[i+sw])<threshold)continue
                bright++
                if(tl<0||score(i,0)<score(tl,0))tl=i
                if(tr<0||score(i,1)<score(tr,1))tr=i
                if(br<0||score(i,2)<score(br,2))br=i
                if(bl<0||score(i,3)<score(bl,3))bl=i
            }
        }
        if(bright<sw*sh/5)return source
        val corners=intArrayOf(tl,tr,br,bl)
        if(corners.any{it<0}||corners.toSet().size!=4)return source
        val x=DoubleArray(4){corners[it]%sw.toDouble()};val y=DoubleArray(4){floor(corners[it]/sw.toDouble())}
        // Reject border-touching or heavily skewed estimates; never crop ambiguous pages.
        if(x.any{it<3||it>sw-4}||y.any{it<3||it>sh-4})return source
        var area=0.0
        for(i in 0..3){
            val j=(i+1)%4;val k=(i+2)%4
            area+=x[i]*y[j]-x[j]*y[i]
            if((x[j]-x[i])*(y[k]-y[j])-(y[j]-y[i])*(x[k]-x[j])<=0)return source
        }
        area/=2
        if(area<sw*sh*.30||bright/area !in .60..1.05)return source
        fun edge(i:Int,j:Int)=hypot((x[i]-x[j])*w/sw,(y[i]-y[j])*h/sh)
        val top=edge(0,1);val bottom=edge(2,3);val left=edge(0,3);val right=edge(1,2)
        if(min(top,bottom)/max(top,bottom)<.65||min(left,right)/max(left,right)<.65)return source
        val ow=((top+bottom)/2).roundToInt().coerceIn(1,2400);val oh=((left+right)/2).roundToInt().coerceIn(1,2400)
        if(ow<160||oh<160)return source
        // Expand slightly around the quadrilateral to preserve margins.
        val cx=x.average();val cy=y.average()
        val src=FloatArray(8){i->val j=i/2;if(i%2==0)((cx+(x[j]-cx)*1.025)*w/sw).toFloat() else ((cy+(y[j]-cy)*1.025)*h/sh).toFloat()}
        val dst=floatArrayOf(0f,0f,ow.toFloat(),0f,ow.toFloat(),oh.toFloat(),0f,oh.toFloat())
        val matrix=Matrix();if(!matrix.setPolyToPoly(src,0,dst,0,4))return source
        val result=Bitmap.createBitmap(ow,oh,Bitmap.Config.ARGB_8888)
        try{Canvas(result).apply{drawColor(android.graphics.Color.WHITE);drawBitmap(source,matrix,Paint(Paint.FILTER_BITMAP_FLAG))}}
        catch(e:Exception){result.recycle();throw e}
        return result
    }
}
