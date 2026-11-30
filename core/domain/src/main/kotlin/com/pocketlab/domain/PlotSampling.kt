package com.pocketlab.domain

import kotlin.math.*

/** Uniform bounded sampling of the current viewport, with midpoint checks for
 * probable discontinuities. A sampled plot is not a proof of continuity. */
object PlotSampling {
    data class Series(val points:List<AdvancedMath.Point>,val breaks:Set<Int>)
    fun sample(f:AdvancedMath.Expression,a:Double,b:Double,n:Int=801,checkCancelled:()->Unit={}):Series {
        require(a.isFinite()&&b.isFinite()&&a<b&&abs(a)<=1e6&&abs(b)<=1e6&&n in 3..2001)
        fun eval(x:Double):Double?=try{f.real(x).takeIf{it.isFinite()}}catch(e:IllegalArgumentException){null}
        val points=List(n){i->
            if(i%32==0)checkCancelled()
            val x=if(i==n-1)b else a+(b-a)*i/(n-1)
            AdvancedMath.Point(x,eval(x))
        }
        val breaks=mutableSetOf<Int>()
        for(i in 0 until points.lastIndex){
            if(i%32==0)checkCancelled()
            val left=points[i];val right=points[i+1];val y=left.y;val z=right.y
            if(y==null||z==null||left.x>=right.x){breaks.add(i);continue}
            val mid=eval(left.x+(right.x-left.x)/2)
            if(mid==null){breaks.add(i);continue}
            val scale=max(1e-300,max(abs(y),abs(z)))
            val yl=y/scale;val zr=z/scale;val m=mid/scale
            // A jump with a severe midpoint inconsistency may be a pole.
            if(!m.isFinite() || (abs(yl-zr)>0.5&&abs(m-(yl+zr)/2)>2.0))breaks.add(i)
        }
        return Series(points,breaks)
    }
}
