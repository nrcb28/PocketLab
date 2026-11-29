package com.pocketlab.domain
import kotlin.math.*

/** Bounded processing of encoded RGB previews, not calibrated imaging. */
object ImageAnalysis{
    data class Edges(val magnitude:IntArray,val sharpness:Double)
    data class Components(val count:Int,val foregroundPixels:Int)
    data class Difference(val meanAbsolute:Double,val changedFraction:Double,val map:IntArray)
    private fun validate(pixels:IntArray,w:Int,h:Int){
        require(w in 1..512&&h in 1..512&&pixels.size==w*h)
    }
    fun gray(p:Int)=((p ushr 16 and 255)*54+(p ushr 8 and 255)*183+(p and 255)*19+128)/256
    fun edges(pixels:IntArray,w:Int,h:Int):Edges{
        validate(pixels,w,h);require(w>=3&&h>=3)
        val g=IntArray(pixels.size){gray(pixels[it])}
        val out=IntArray(g.size)
        var mean=0.0;var m2=0.0;var count=0
        for(y in 1 until h-1)for(x in 1 until w-1){
            val i=y*w+x
            val gx=-g[i-w-1]+g[i-w+1]-2*g[i-1]+2*g[i+1]-g[i+w-1]+g[i+w+1]
            val gy=-g[i-w-1]-2*g[i-w]-g[i-w+1]+g[i+w-1]+2*g[i+w]+g[i+w+1]
            out[i]=(hypot(gx.toDouble(),gy.toDouble())/4).roundToInt().coerceIn(0,255)
            val lap=(g[i-w]+g[i+w]+g[i-1]+g[i+1]-4*g[i]).toDouble()
            count++;val delta=lap-mean;mean+=delta/count;m2+=delta*(lap-mean)
        }
        return Edges(out,maxOf(0.0,m2/count))
    }
    /** Counts connected threshold regions, not semantic objects. */
    fun components(pixels:IntArray,w:Int,h:Int,threshold:Int,dark:Boolean,minArea:Int):Components{
        validate(pixels,w,h);require(threshold in 0..255&&minArea in 1..pixels.size)
        val mask=BooleanArray(pixels.size){if(dark)gray(pixels[it])<=threshold else gray(pixels[it])>=threshold}
        val queue=IntArray(pixels.size);var count=0;var foreground=0
        for(i in mask.indices){
            if(!mask[i])continue
            var head=0;var tail=1;queue[0]=i;mask[i]=false
            while(head<tail){
                val j=queue[head++];val x=j%w;val y=j/w
                fun add(k:Int){if(mask[k]){mask[k]=false;queue[tail++]=k}}
                if(x>0)add(j-1);if(x<w-1)add(j+1);if(y>0)add(j-w);if(y<h-1)add(j+w)
            }
            if(tail>=minArea){count++;foreground+=tail}
        }
        return Components(count,foreground)
    }
    fun difference(a:IntArray,b:IntArray,w:Int,h:Int,threshold:Int):Difference{
        validate(a,w,h);validate(b,w,h);require(threshold in 1..255)
        var total=0L;var changed=0
        val out=IntArray(a.size){i->
            val v=abs(gray(a[i])-gray(b[i]));total+=v;if(v>=threshold)changed++;v
        }
        return Difference(total.toDouble()/a.size,changed.toDouble()/a.size,out)
    }
    fun triangleArea(a:ImageMeasurements.Point,b:ImageMeasurements.Point,c:ImageMeasurements.Point,w:Int,h:Int):Double{
        require(w in 1..100000&&h in 1..100000)
        return abs((b.x-a.x)*(c.y-a.y)-(b.y-a.y)*(c.x-a.x))*w*h/2
    }
    fun calibratedArea(areaPixels:Double,referencePixels:Double,referenceMm:Double):Double{
        require(areaPixels.isFinite()&&areaPixels>=0&&referencePixels.isFinite()&&referencePixels>0&&referenceMm.isFinite()&&referenceMm>0)
        val scale=referenceMm/referencePixels
        val result=areaPixels*scale*scale
        require(result.isFinite())
        return result
    }
}
