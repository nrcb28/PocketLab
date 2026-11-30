package com.pocketlab.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.*

/** Bounded arbitrary decimal precision for real exp, sin, cos, sqrt and ln.
 * Guard digits and convergent series; not a certified correctly-rounded implementation. */
object DecimalTranscendentals {
    private val two=BigDecimal(2)
    fun evaluate(op:String,input:String,digits:Int,check:()->Unit={}):BigDecimal{
        require(digits in 16..200&&input.length in 1..240)
        val x=BigDecimal(input);require(x.scale() in -512..512&&x.abs()<=BigDecimal(100))
        val mc=MathContext(digits+18,RoundingMode.HALF_EVEN)
        val eps=BigDecimal.ONE.scaleByPowerOfTen(-mc.precision+3)
        fun exp(v:BigDecimal):BigDecimal{
            val z=v.divide(BigDecimal(256),mc)
            var term=BigDecimal.ONE;var sum=term
            for(i in 1..2000){
                if(i%32==0)check()
                term=term.multiply(z,mc).divide(BigDecimal(i),mc);sum=sum.add(term,mc)
                if(term.abs()<eps){repeat(8){sum=sum.multiply(sum,mc)};return sum}
            }
            error("series limit")
        }
        fun trig(sin:Boolean):BigDecimal{
            var term=if(sin)x else BigDecimal.ONE
            var sum=term
            val sq=x.multiply(x,mc).negate()
            // Restrict angle to avoid cancellation of hundreds of significant digits.
            require(x.abs()<=BigDecimal(3))
            for(i in 1..2000){
                if(i%32==0)check()
                val a=if(sin)2*i else 2*i-1
                term=term.multiply(sq,mc).divide(BigDecimal(a*(a+1)),mc);sum=sum.add(term,mc)
                if(term.abs()<eps)return sum
            }
            error("series limit")
        }
        fun squareRoot(v:BigDecimal):BigDecimal{
            require(v.signum()>=0);if(v.signum()==0)return BigDecimal.ZERO
            val exponent=v.precision()-v.scale()-1
            var y=BigDecimal.ONE.scaleByPowerOfTen(Math.floorDiv(exponent,2))
            repeat(64){
                check()
                val next=y.add(v.divide(y,mc),mc).divide(two,mc)
                if(next.compareTo(y)==0||next.subtract(y).abs()<=next.abs().multiply(eps,mc))return next
                y=next
            }
            error("sqrt iteration limit")
        }
        fun log(v:BigDecimal):BigDecimal{
            require(v.signum()>0&&v>=BigDecimal("0.000001"))
            var a=v;repeat(8){a=squareRoot(a)}
            val z=a.subtract(BigDecimal.ONE,mc).divide(a.add(BigDecimal.ONE,mc),mc)
            val zz=z.multiply(z,mc);var term=z;var sum=z
            for(i in 1..2000){
                if(i%32==0)check()
                term=term.multiply(zz,mc);val part=term.divide(BigDecimal(2*i+1),mc);sum=sum.add(part,mc)
                if(part.abs()<eps)return sum.multiply(BigDecimal(512),mc)
            }
            error("series limit")
        }
        val value=when(op.uppercase(java.util.Locale.ROOT)){
            "EXP"->exp(x);"SIN"->trig(true);"COS"->trig(false);"LN"->log(x);"SQRT"->{require(x.signum()>=0);squareRoot(x)}
            else->throw IllegalArgumentException("operation")
        }
        return value.round(MathContext(digits,RoundingMode.HALF_EVEN))
    }
}

/** Inverse transforms represented by simple-pole expansions, not a general inversion engine. */
object InverseSimpleTransforms {
    data class Pole(val residue:ComplexValue,val pole:ComplexValue)
    /** F(s)=sum r/(s-p), causal inverse. */
    fun laplace(poles:List<Pole>,t:Double):ComplexValue{
        require(poles.size in 1..64&&t.isFinite()&&t in 0.0..100.0)
        return poles.fold(ComplexValue(0.0)){s,p->s+p.residue*(p.pole*ComplexValue(t)).exp()}
    }
    /** X(z)=sum r*z/(z-p), causal sequence for |z|>max |p|. */
    fun z(poles:List<Pole>,n:Int):ComplexValue{
        require(poles.size in 1..64&&n in 0..4096)
        fun pow(p:ComplexValue):ComplexValue{
            var base=p;var k=n;var v=ComplexValue(1.0)
            while(k>0){if(k%2==1)v=v*base;k/=2;if(k>0)base=base*base}
            return v
        }
        return poles.fold(ComplexValue(0.0)){s,p->s+p.residue*pow(p.pole)}
    }
}

/** Projected gradient with backtracking for box-constrained differentiable objectives. */
object BoxOptimization {
    data class Result(val x:Double,val y:Double,val value:Double,val projectedGradient:Double,val iterations:Int,val converged:Boolean)
    fun minimize(f:String,x0:Double,y0:Double,xmin:Double,xmax:Double,ymin:Double,ymax:Double,check:()->Unit={}):Result{
        require(listOf(x0,y0,xmin,xmax,ymin,ymax).all{it.isFinite()&&abs(it)<=1e6}&&xmin<xmax&&ymin<ymax)
        var x=x0.coerceIn(xmin,xmax);var y=y0.coerceIn(ymin,ymax)
        var g=AdvancedMath.automaticGradient(f,x,y)
        fun projected()=hypot(x-(x-g.dx).coerceIn(xmin,xmax),y-(y-g.dy).coerceIn(ymin,ymax))
        for(i in 0 until 500){
            check();val residual=projected()
            if(residual<=1e-8)return Result(x,y,g.value,residual,i,true)
            var step=1.0;var accepted=false
            for(j in 0 until 40){
                val a=(x-step*g.dx).coerceIn(xmin,xmax);val b=(y-step*g.dy).coerceIn(ymin,ymax)
                val v=try{AdvancedMath.automaticGradient(f,a,b)}catch(e:IllegalArgumentException){null}
                if(v!=null&&v.value<=g.value+1e-4*(g.dx*(a-x)+g.dy*(b-y))&&(a!=x||b!=y)){
                    x=a;y=b;g=v;accepted=true;break
                }
                step*=0.5
            }
            if(!accepted)return Result(x,y,g.value,projected(),i,false)
        }
        return Result(x,y,g.value,projected(),500,false)
    }
}

/** Backward Euler for scalar stiff equations, Newton iteration with analytic derivative from AD.
 * Fixed steps with coarse/fine comparison, not a certified global bound. */
object StiffScalar {
    data class Result(val value:Double,val difference:Double,val steps:Int)
    fun solve(source:String,start:Double,end:Double,initial:Double,steps:Int,check:()->Unit={}):Result{
        require(listOf(start,end,initial).all{it.isFinite()&&abs(it)<=1e6}&&steps in 1..4096)
        fun integrate(n:Int):Double{
            val h=(end-start)/n;var y=initial
            for(i in 1..n){
                check();val t=if(i==n)end else start+h*i
                var v=y;var ok=false
                for(j in 0 until 24){
                    val f=AdvancedMath.automaticGradient(source,t,v)
                    val r=v-y-h*f.value
                    if(abs(r)<=1e-12*max(1.0,abs(v)+abs(y))){ok=true;break}
                    val d=1-h*f.dy;require(d.isFinite()&&abs(d)>1e-14)
                    v-=r/d;require(v.isFinite()&&abs(v)<=1e100)
                }
                require(ok){"implicit step failed"};y=v
            }
            return y
        }
        val coarse=integrate(steps);val fine=integrate(steps*2)
        return Result(fine,abs(fine-coarse),steps*2)
    }
}
