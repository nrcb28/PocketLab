package com.pocketlab.domain

import kotlin.math.*
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

typealias ComplexValue = AdvancedMath.Z

object ComplexAlgebra {
    private fun mag(z:ComplexValue)=hypot(z.re,z.im)
    private fun zero(z:ComplexValue)=z.re==0.0&&z.im==0.0
    data class Roots(val values:List<ComplexValue>,val maxResidual:Double,val converged:Boolean,val iterations:Int)
    /** Simultaneous Durand-Kerner iteration. Residual alone is not a root-count certificate. */
    fun roots(coefficients:List<ComplexValue>,limit:Int=400,check:()->Unit={}):Roots{
        require(coefficients.size in 2..17&&limit in 1..1000)
        require(coefficients.all{mag(it)<=1e100}&&!zero(coefficients.first()))
        val n=coefficients.size-1
        val a=coefficients.map{it/coefficients.first()}
        require(a.all{mag(it)<=1e8})
        if(n==1)return Roots(listOf(-a[1]),0.0,true,0)
        val radius=1+a.drop(1).maxOf{mag(it)}
        // Normalize variable so iteration remains inside a moderate numerical scale.
        val scaled=a.mapIndexed{i,z->z/ComplexValue(radius.pow(i))}
        var z=List(n){i->ComplexTools.rectangular(0.9,2*PI*(i+0.37)/n)}
        fun value(t:ComplexValue):ComplexValue=scaled.fold(ComplexValue(0.0)){s,c->s*t+c}
        fun residual(t:ComplexValue):Double{
            val d=scaled.fold(0.0){s,c->s*mag(t)+mag(c)}
            return if(d==0.0)Double.POSITIVE_INFINITY else mag(value(t))/d
        }
        fun result(iter:Int,done:Boolean):Roots=Roots(z.map{it*ComplexValue(radius)},z.maxOf(::residual),done,iter)
        repeat(limit){i->
            check()
            var delta=0.0
            val next=z.mapIndexed{j,t->
                var den=ComplexValue(1.0)
                for(k in z.indices)if(k!=j)den=den*(t-z[k])
                if(mag(den)<1e-250)return result(i,false)
                val step=value(t)/den
                delta=max(delta,mag(step));t-step
            }
            if(next.any{mag(it)>1e6})return result(i,false)
            z=next
            if(delta<=1e-12&&z.maxOf(::residual)<=1e-10)return result(i+1,true)
        }
        return result(limit,false)
    }

    data class LinearSolution(val values:List<ComplexValue>,val relativeResidual:Double)
    fun solve(matrix:List<List<ComplexValue>>,rhs:List<ComplexValue>):LinearSolution{
        val n=matrix.size
        require(n in 1..32&&rhs.size==n&&matrix.all{it.size==n})
        require(matrix.flatten().plus(rhs).all{mag(it)<=1e100})
        val a=Array(n){i->matrix[i].toTypedArray()}
        val b=rhs.toTypedArray()
        val scales=DoubleArray(n){i->a[i].maxOf(::mag).also{require(it>0)}}
        for(k in 0 until n){
            val p=(k until n).maxByOrNull{mag(a[it][k])/scales[it]}!!
            require(mag(a[p][k])/scales[p]>1e-12){"singular or ill-conditioned pivot"}
            val row=a[k];a[k]=a[p];a[p]=row
            val v=b[k];b[k]=b[p];b[p]=v
            val scale=scales[k];scales[k]=scales[p];scales[p]=scale
            for(i in k+1 until n){
                val f=a[i][k]/a[k][k];a[i][k]=ComplexValue(0.0)
                for(j in k+1 until n)a[i][j]=a[i][j]-f*a[k][j]
                b[i]=b[i]-f*b[k]
            }
        }
        val x=Array(n){ComplexValue(0.0)}
        for(i in n-1 downTo 0){var v=b[i];for(j in i+1 until n)v=v-a[i][j]*x[j];x[i]=v/a[i][i]}
        val error=matrix.indices.maxOf{i->
            var value=ComplexValue(0.0);var denom=mag(rhs[i])
            for(j in 0 until n){value=value+matrix[i][j]*x[j];denom+=mag(matrix[i][j])*mag(x[j])}
            require(denom.isFinite())
            if(denom==0.0)0.0 else mag(value-rhs[i])/denom
        }
        require(error.isFinite())
        return LinearSolution(x.toList(),error)
    }
}

/** Decimal complex arithmetic with explicit significant-digit rounding; no transcendental functions. */
class DecimalComplex(val re:BigDecimal,val im:BigDecimal){
    init { require(listOf(re,im).all{it.precision()<=1024&&it.scale() in -2048..2048}) }
    fun operation(other:DecimalComplex,op:String,digits:Int):DecimalComplex{
        require(digits in 16..200)
        val ctx=MathContext(digits,RoundingMode.HALF_EVEN)
        val a=re;val b=im;val c=other.re;val d=other.im
        val result=when(op){
            "+"->DecimalComplex(a+c,b+d)
            "-"->DecimalComplex(a-c,b-d)
            "*"->DecimalComplex((a*c-b*d).round(ctx),(a*d+b*c).round(ctx))
            "/"->{val den=c*c+d*d;require(den.signum()!=0);DecimalComplex((a*c+b*d).divide(den,ctx),(b*c-a*d).divide(den,ctx))}
            else->throw IllegalArgumentException("operation")
        }
        return DecimalComplex(result.re.round(ctx),result.im.round(ctx))
    }
    companion object{
        fun parse(re:String,im:String):DecimalComplex{
            require(re.length in 1..240&&im.length in 1..240)
            return DecimalComplex(BigDecimal(re),BigDecimal(im))
        }
    }
}

object FractalMath {
    data class Raster(val width:Int,val height:Int,val pixels:IntArray)
    fun render(julia:ComplexValue?,cx:Double,cy:Double,span:Double,size:Int=256,iterations:Int=160,check:()->Unit={}):Raster{
        require(size in 64..512&&iterations in 16..512&&cx.isFinite()&&cy.isFinite()&&abs(cx)<=4&&abs(cy)<=4&&span in 1e-12..8.0)
        require(julia==null||(abs(julia.re)<=4&&abs(julia.im)<=4))
        val data=IntArray(size*size)
        for(y in 0 until size){
            check()
            for(x in 0 until size){
                val px=cx+(x.toDouble()/(size-1)-0.5)*span
                val py=cy+(0.5-y.toDouble()/(size-1))*span
                val a=julia?.re?:px;val b=julia?.im?:py
                var u=if(julia==null)0.0 else px;var v=if(julia==null)0.0 else py
                var i=0
                while(i<iterations&&u*u+v*v<=4.0){val q=u*u-v*v+a;v=2*u*v+b;u=q;i++}
                data[y*size+x]=if(i==iterations)0xff000000.toInt() else {
                    val t=i.toDouble()/iterations
                    val r=(255*sqrt(t)).toInt();val g=(255*t).toInt();val bl=(255*(1-t)).toInt()
                    0xff000000.toInt() or (r shl 16) or (g shl 8) or bl
                }
            }
        }
        return Raster(size,size,data)
    }
}
