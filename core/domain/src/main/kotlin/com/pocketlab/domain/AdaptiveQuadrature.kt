package com.pocketlab.domain

import kotlin.math.*

/** Bounded adaptive Simpson quadrature, with estimated (not certified) error.
 * The caller must provide a smooth integrand on the interval. */
object AdaptiveQuadrature {
    enum class Status { CONVERGED, LIMIT_REACHED, INVALID_EVALUATION }
    data class Result(val value:Double?,val estimatedError:Double?,val evaluations:Int,val status:Status)
    private data class Segment(val a:Double,val b:Double,val fa:Double,val fm:Double,val fb:Double,val estimate:Double,val tolerance:Double,val depth:Int)
    fun integrate(f:(Double)->Double,a:Double,b:Double,atol:Double=1e-10,rtol:Double=1e-9,maxEvaluations:Int=16385):Result{
        require(a.isFinite()&&b.isFinite()&&abs(a)<=1e6&&abs(b)<=1e6)
        require(atol in 1e-14..1.0&&rtol in 1e-14..0.1&&maxEvaluations in 5..65537)
        if(a==b)return Result(0.0,0.0,0,Status.CONVERGED)
        val lo=min(a,b);val hi=max(a,b);val sign=if(a<b)1.0 else -1.0
        var calls=0
        fun eval(x:Double):Double{
            calls++;return f(x).also{require(it.isFinite()&&abs(it)<=1e100)}
        }
        fun simpson(x:Double,y:Double,fx:Double,fm:Double,fy:Double)=(y-x)/6*(fx+4*fm+fy)
        return try{
            val fa=eval(lo);val fb=eval(hi);val fm=eval(lo+(hi-lo)/2)
            val initial=simpson(lo,hi,fa,fm,fb)
            val stack=ArrayDeque<Segment>()
            stack.addLast(Segment(lo,hi,fa,fm,fb,initial,atol+rtol*abs(initial),0))
            var value=0.0;var correction=0.0;var errors=0.0;var limited=false
            fun add(v:Double){val y=v-correction;val t=value+y;correction=(t-value)-y;value=t}
            while(stack.isNotEmpty()){
                val s=stack.removeLast()
                val mid=s.a+(s.b-s.a)/2;val l=s.a+(mid-s.a)/2;val r=mid+(s.b-mid)/2
                if(calls+2>maxEvaluations||s.depth>=24||l==s.a||r==s.b||l==mid||r==mid){
                    // Report no error bound when any segment could not be refined.
                    add(s.estimate);limited=true;continue
                }
                val fl=eval(l);val fr=eval(r)
                val left=simpson(s.a,mid,s.fa,fl,s.fm);val right=simpson(mid,s.b,s.fm,fr,s.fb)
                val delta=left+right-s.estimate;val error=abs(delta)/15
                if(error<=s.tolerance){
                    add(left+right+delta/15);errors+=error
                }else{
                    stack.addLast(Segment(mid,s.b,s.fm,fr,s.fb,right,s.tolerance/2,s.depth+1))
                    stack.addLast(Segment(s.a,mid,s.fa,fl,s.fm,left,s.tolerance/2,s.depth+1))
                }
            }
            require(value.isFinite()&&errors.isFinite())
            // The initial estimate may overstate the final relative error allowance.
            if(errors>atol+rtol*abs(value))limited=true
            Result(sign*value,if(limited)null else errors,calls,if(limited)Status.LIMIT_REACHED else Status.CONVERGED)
        }catch(e:IllegalArgumentException){Result(null,null,calls,Status.INVALID_EVALUATION)}
    }
}
