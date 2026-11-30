package com.pocketlab.domain

import kotlin.math.*

/** Adaptive scalar initial-value solver: RK4 step doubling with local error estimate.
 * Not a validated global error bound or a stiff solver.
 */
object AdaptiveOde {
    data class Point(val x:Double,val y:Double)
    enum class Status { COMPLETE, STEP_LIMIT, STEP_UNDERFLOW, INVALID_EVALUATION }
    data class Result(val points:List<Point>,val accepted:Int,val rejected:Int,val maxLocalError:Double,val status:Status)
    fun solve(f:(Double,Double)->Double,start:Double,initial:Double,end:Double,atol:Double=1e-9,rtol:Double=1e-7,maxAttempts:Int=10000):Result {
        require(start.isFinite()&&end.isFinite()&&initial.isFinite()&&abs(start)<=1e6&&abs(end)<=1e6&&abs(initial)<=1e100)
        require(atol in 1e-14..1.0&&rtol in 1e-14..0.1&&maxAttempts in 1..10000)
        var x=start;var y=initial;var accepted=0;var rejected=0;var maxError=0.0
        val points=mutableListOf(Point(x,y))
        fun result(s:Status)=Result(points.toList(),accepted,rejected,maxError,s)
        if(start==end)return result(Status.COMPLETE)
        val direction=if(end>start)1.0 else -1.0
        var h=direction*min(abs(end-start),max(abs(end-start)/100,Math.ulp(start)*8))
        fun value(t:Double,v:Double):Double {
            require(t.isFinite()&&v.isFinite()&&abs(v)<=1e100)
            return f(t,v).also{require(it.isFinite()&&abs(it)<=1e100)}
        }
        fun rk(t:Double,v:Double,d:Double):Double {
            val a=value(t,v);val b=value(t+d/2,v+d*a/2)
            val c=value(t+d/2,v+d*b/2);val e=value(t+d,v+d*c)
            return (v+d*(a+2*b+2*c+e)/6).also{require(it.isFinite()&&abs(it)<=1e100)}
        }
        repeat(maxAttempts){
            val remaining=end-x
            if(direction*remaining<=0.0)return result(Status.COMPLETE)
            val last=abs(h)>=abs(remaining)
            if(last)h=remaining
            val next=if(last)end else x+h
            if(next==x||x+h/2==x)return result(Status.STEP_UNDERFLOW)
            val trial=try {
                val coarse=rk(x,y,h)
                val half=rk(x,y,h/2)
                val fine=rk(x+h/2,half,h/2)
                val delta=(fine-coarse)/15
                val corrected=fine+delta
                require(corrected.isFinite()&&abs(corrected)<=1e100)
                corrected to abs(delta)
            }catch(e:IllegalArgumentException){return result(Status.INVALID_EVALUATION)}
            val (candidate,error)=trial
            val tolerance=atol+rtol*max(abs(y),abs(candidate))
            val ratio=error/tolerance
            if(ratio<=1.0){
                x=next;y=candidate;accepted++;maxError=max(maxError,error);points.add(Point(x,y))
                if(last)return result(Status.COMPLETE)
            }else rejected++
            val factor=if(ratio==0.0)4.0 else (0.9*ratio.pow(-0.2)).coerceIn(0.1,if(ratio>1.0)0.5 else 4.0)
            h*=factor
        }
        return result(Status.STEP_LIMIT)
    }
}
