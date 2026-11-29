package com.pocketlab.domain

import kotlin.math.*

object ColorMath {
    /** Limited-range BT.601 YUV approximation; not a calibrated colorimeter. */
    fun rgb(y:Int,u:Int,v:Int):IntArray {
        val packed=packedRgb(y,u,v)
        return intArrayOf(packed shr 16 and 255,packed shr 8 and 255,packed and 255)
    }
    fun packedRgb(y:Int,u:Int,v:Int):Int {
        require(y in 0..255&&u in 0..255&&v in 0..255)
        val c=(y-16).coerceAtLeast(0);val d=u-128;val e=v-128
        fun channel(x:Int)=((x+128) shr 8).coerceIn(0,255)
        return (channel(298*c+409*e) shl 16) or (channel(298*c-100*d-208*e) shl 8) or channel(298*c+516*d)
    }
    fun hex(rgb:List<Float>):String{
        require(rgb.size==3&&rgb.all{it.isFinite()&&it in 0f..255f})
        return "#"+rgb.joinToString(""){it.roundToInt().toString(16).padStart(2,'0')}.uppercase(java.util.Locale.ROOT)
    }
    fun hsv(rgb:List<Float>):List<Float>{
        require(rgb.size==3&&rgb.all{it.isFinite()&&it in 0f..255f})
        val (r,g,b)=rgb.map{it/255f}
        val max=maxOf(r,g,b);val min=minOf(r,g,b);val delta=max-min
        val h=when{delta==0f->0f;max==r->60*((g-b)/delta);max==g->60*((b-r)/delta+2);else->60*((r-g)/delta+4)}
        return listOf((h+360)%360,if(max==0f)0f else delta/max*100,max*100)
    }
}
