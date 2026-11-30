package com.pocketlab.domain

import kotlin.math.*

/** Bounded scalar and vector methods with explicit residuals and no unchecked iteration counts. */
object CalculusKernels{
    data class Gradient(val dx:Double,val dy:Double)
    fun gradient(f:AdvancedMath.Expression,x:Double,y:Double):Gradient{
        require(x.isFinite()&&y.isFinite()&&abs(x)<=1e6&&abs(y)<=1e6)
        val hx=1e-5*max(1.0,abs(x));val hy=1e-5*max(1.0,abs(y))
        val center=f.real(x,y)
        fun diff(a:Double,b:Double,h:Double):Double{
            val left=(center-a)/h;val right=(b-center)/h
            require(left.isFinite()&&right.isFinite()&&abs(left-right)<=.02*max(1.0,max(abs(left),abs(right)))){"non-smooth"}
            return ((b-a)/(2*h)).also{require(it.isFinite())}
        }
        return Gradient(diff(f.real(x-hx,y),f.real(x+hx,y),hx),diff(f.real(x,y-hy),f.real(x,y+hy),hy))
    }
    data class Limit(val left:Double?,val right:Double?,val estimate:Double?,val converged:Boolean)
    /** Heuristic finite one-sided limits; a result is not a proof of existence. */
    fun finiteLimit(f:AdvancedMath.Expression,x:Double):Limit{
        require(x.isFinite()&&abs(x)<=1e6)
        fun side(sign:Double):Double?{
            var last:Double?=null;var stable=0
            for(i in 1..10){
                val p=x+sign*max(1.0,abs(x))*10.0.pow(-i)
                if(p==x)break
                val v=runCatching{f.real(p)}.getOrNull()?:return null
                val old=last
                if(old!=null&&abs(v-old)<=1e-6*max(1.0,abs(v)))stable++ else stable=0
                last=v
            }
            return last?.takeIf{stable>=2}
        }
        val l=side(-1.0);val r=side(1.0);val both=if(l!=null&&r!=null&&abs(l-r)<=1e-6*max(1.0,max(abs(l),abs(r))))l/2+r/2 else null
        return Limit(l,r,both,both!=null)
    }
    data class Newton(val x:Double,val residual:Double,val iterations:Int,val converged:Boolean)
    fun newton(f:AdvancedMath.Expression,start:Double,tol:Double=1e-9):Newton{
        require(start.isFinite()&&abs(start)<=1e6&&tol in 1e-12..1e-3)
        var x=start;var y=f.real(x)
        for(i in 0 until 80){
            if(abs(y)<=tol)return Newton(x,abs(y),i,true)
            val h=1e-5*max(1.0,abs(x))
            val d=runCatching{(f.real(x+h)-f.real(x-h))/(2*h)}.getOrNull()?:break
            if(!d.isFinite()||abs(d)<1e-14)break
            val dx=y/d;var accepted=false
            for(k in 0..15){val next=x-dx*0.5.pow(k)
                if(!next.isFinite()||abs(next)>1e6||next==x)continue
                val value=runCatching{f.real(next)}.getOrNull()?:continue
                if(abs(value)<abs(y)){x=next;y=value;accepted=true;break}
            }
            if(!accepted)return Newton(x,abs(y),i+1,false)
        }
        return Newton(x,abs(y),80,abs(y)<=tol)
    }
    data class SystemResult(val x:Double,val y:Double,val residual:Double,val iterations:Int,val converged:Boolean)
    fun nonlinear(f:AdvancedMath.Expression,g:AdvancedMath.Expression,x0:Double,y0:Double,tol:Double=1e-8):SystemResult{
        require(x0.isFinite()&&y0.isFinite()&&abs(x0)<=1e6&&abs(y0)<=1e6&&tol in 1e-12..1e-3)
        var x=x0;var y=y0;var a=f.real(x,y);var b=g.real(x,y);var residual=hypot(a,b)
        for(i in 0 until 80){
            if(residual<=tol)return SystemResult(x,y,residual,i,true)
            val j=runCatching{gradient(f,x,y) to gradient(g,x,y)}.getOrNull()?:return SystemResult(x,y,residual,i,false)
            val (u,v)=j
            val scale=maxOf(abs(u.dx),abs(u.dy),abs(v.dx),abs(v.dy))
            if(scale==0.0)return SystemResult(x,y,residual,i,false)
            val p=u.dx/scale;val q=u.dy/scale;val r=v.dx/scale;val s=v.dy/scale;val det=p*s-q*r
            if(abs(det)<1e-12)return SystemResult(x,y,residual,i,false)
            val dx=(a/scale*s-b/scale*q)/det;val dy=(p*b/scale-r*a/scale)/det
            var accepted=false
            for(k in 0..15){
                val m=0.5.pow(k);val nx=x-m*dx;val ny=y-m*dy
                if(!nx.isFinite()||!ny.isFinite()||abs(nx)>1e6||abs(ny)>1e6)continue
                val na=runCatching{f.real(nx,ny)}.getOrNull()?:continue
                val nb=runCatching{g.real(nx,ny)}.getOrNull()?:continue
                val nr=hypot(na,nb)
                if(nr<residual){x=nx;y=ny;a=na;b=nb;residual=nr;accepted=true;break}
            }
            if(!accepted)return SystemResult(x,y,residual,i+1,false)
        }
        return SystemResult(x,y,residual,80,residual<=tol)
    }
    data class Minimum(val x:Double,val y:Double,val value:Double,val gradientNorm:Double,val iterations:Int,val stationary:Boolean)
    fun minimize(f:AdvancedMath.Expression,x0:Double,y0:Double,tol:Double=1e-7):Minimum{
        require(x0.isFinite()&&y0.isFinite()&&abs(x0)<=1e6&&abs(y0)<=1e6&&tol in 1e-10..1e-2)
        var x=x0;var y=y0;var value=f.real(x,y)
        for(i in 0 until 200){
            val g=gradient(f,x,y);val norm=hypot(g.dx,g.dy)
            if(norm<=tol)return Minimum(x,y,value,norm,i,true)
            val ux=g.dx/norm;val uy=g.dy/norm
            var accepted=false
            for(k in 0..25){val step=min(1.0,norm)*0.5.pow(k);val nx=x-step*ux;val ny=y-step*uy
                if(abs(nx)>1e6||abs(ny)>1e6)continue
                val next=runCatching{f.real(nx,ny)}.getOrNull()?:continue
                if(next<value){x=nx;y=ny;value=next;accepted=true;break}
            }
            if(!accepted)return Minimum(x,y,value,norm,i+1,false)
        }
        val g=gradient(f,x,y);val norm=hypot(g.dx,g.dy)
        return Minimum(x,y,value,norm,200,norm<=tol)
    }
}
