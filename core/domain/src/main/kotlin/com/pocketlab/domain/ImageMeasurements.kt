package com.pocketlab.domain

import kotlin.math.*

/** Educational measurements of encoded image pixels; not calibrated photometry. */
object ImageMeasurements{
    data class Point(val x:Double,val y:Double){
        init{require(x.isFinite()&&y.isFinite()&&x in 0.0..1.0&&y in 0.0..1.0)}
    }
    data class Summary(val count:Int,val red:Double,val green:Double,val blue:Double,val luma:Double,val contrast:Double,val darkFraction:Double,val brightFraction:Double,val histogram:List<Int>)
    fun analyze(pixels:IntArray):Summary{
        require(pixels.size in 1..262144)
        var r=0L;var g=0L;var b=0L;var mean=0.0;var m2=0.0;var dark=0;var bright=0
        val histogram=IntArray(32)
        pixels.forEachIndexed{i,p->
            val rr=p ushr 16 and 255;val gg=p ushr 8 and 255;val bb=p and 255
            r+=rr;g+=gg;b+=bb
            val l=(.2126*rr+.7152*gg+.0722*bb).coerceIn(0.0,255.0)
            val delta=l-mean;mean+=delta/(i+1);m2+=delta*(l-mean)
            histogram[(l.toInt()/8).coerceIn(0,31)]++
            if(l<=5)dark++
            if(l>=250)bright++
        }
        val n=pixels.size.toDouble()
        return Summary(pixels.size,r/n,g/n,b/n,mean,sqrt(maxOf(0.0,m2/n)),dark/n,bright/n,histogram.toList())
    }
    private fun dimensions(w:Int,h:Int){require(w in 1..100000&&h in 1..100000)}
    fun length(a:Point,b:Point,w:Int,h:Int):Double{
        dimensions(w,h)
        return hypot((a.x-b.x)*w,(a.y-b.y)*h)
    }
    fun angle(a:Point,b:Point,c:Point,w:Int,h:Int):Double{
        dimensions(w,h)
        val ux=(a.x-b.x)*w;val uy=(a.y-b.y)*h
        val vx=(c.x-b.x)*w;val vy=(c.y-b.y)*h
        val u=hypot(ux,uy);val v=hypot(vx,vy)
        require(u>0&&v>0)
        return Math.toDegrees(acos(((ux*vx+uy*vy)/u/v).coerceIn(-1.0,1.0)))
    }
    fun calibratedLength(measuredPixels:Double,referencePixels:Double,referenceLength:Double):Double{
        require(measuredPixels.isFinite()&&measuredPixels>=0&&referencePixels.isFinite()&&referencePixels>0&&referenceLength.isFinite()&&referenceLength>0)
        val result=measuredPixels/referencePixels*referenceLength
        require(result.isFinite())
        return result
    }
}
