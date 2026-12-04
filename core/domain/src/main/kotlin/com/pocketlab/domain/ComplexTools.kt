package com.pocketlab.domain

import kotlin.math.*

/** Bounded complex utilities; principal angles in radians, not degrees. */
object ComplexTools {
    data class Polar(val modulus:Double,val radians:Double?)
    fun polar(z:AdvancedMath.Z):Polar {
        val magnitude=hypot(z.re,z.im);require(magnitude.isFinite())
        return Polar(magnitude,if(magnitude==0.0)null else atan2(z.im,z.re))
    }
    fun rectangular(r:Double,theta:Double):AdvancedMath.Z {
        require(r.isFinite()&&r>=0&&theta.isFinite())
        return AdvancedMath.Z(r*cos(theta),r*sin(theta))
    }
    fun roots(z:AdvancedMath.Z,n:Int):List<AdvancedMath.Z>{
        require(n in 1..64)
        if(z.re==0.0&&z.im==0.0)return List(n){AdvancedMath.Z(0.0)}
        val l=z.log()
        val r=exp(l.re/n)
        return List(n){k->rectangular(r,(l.im+2*PI*k)/n)}
    }
    data class Quadratic(val first:AdvancedMath.Z,val second:AdvancedMath.Z,val maxResidual:Double)
    /** Normalize coefficients, choose the larger quadratic numerator, recover other root by Vieta.
     * Residual is scale-normalized; it is not a forward-error guarantee for multiple roots.
     */
    fun quadratic(a:AdvancedMath.Z,b:AdvancedMath.Z,c:AdvancedMath.Z):Quadratic{
        require(a.re!=0.0||a.im!=0.0)
        val scale=listOf(a,b,c).maxOf{max(abs(it.re),abs(it.im))}
        fun normalized(z:AdvancedMath.Z)=AdvancedMath.Z(z.re/scale,z.im/scale)
        val aa=normalized(a);val bb=normalized(b);val cc=normalized(c)
        require(aa.re!=0.0||aa.im!=0.0){"coefficient scale exceeds binary64"}
        val d=(bb*bb-AdvancedMath.Z(4.0)*aa*cc).sqrt()
        val plus=-bb+d;val minus=-bb-d
        val numerator=if(hypot(plus.re,plus.im)>=hypot(minus.re,minus.im))plus else minus
        val first=numerator/(AdvancedMath.Z(2.0)*aa)
        val second=if(first.re==0.0&&first.im==0.0){
            require(cc.re==0.0&&cc.im==0.0);-bb/aa
        }else (cc/first)/aa
        fun residual(z:AdvancedMath.Z):Double{
            val m=max(1.0,max(abs(z.re),abs(z.im)))
            val w=AdvancedMath.Z(z.re/m,z.im/m)
            val t=1/m
            val p=aa*w*w+(bb*w)*AdvancedMath.Z(t)+cc*AdvancedMath.Z(t*t)
            val den=hypot(aa.re,aa.im)*hypot(w.re,w.im).pow(2)+hypot(bb.re,bb.im)*hypot(w.re,w.im)*t+hypot(cc.re,cc.im)*t*t
            return if(den==0.0)0.0 else hypot(p.re,p.im)/den
        }
        val error=max(residual(first),residual(second))
        require(error.isFinite()&&error<=1e-8){"quadratic residual too large"}
        return Quadratic(first,second,error)
    }
}
