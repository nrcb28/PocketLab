package com.pocketlab.domain

import java.math.BigInteger

/** Exact rational polynomial algebra, deliberately bounded; not a general CAS. */
object SymbolicPolynomial{
    data class Q private constructor(val n:BigInteger,val d:BigInteger){
        companion object{
            val ZERO=of(0);val ONE=of(1)
            fun of(n:Long,d:Long=1)=make(BigInteger.valueOf(n),BigInteger.valueOf(d))
            fun make(n:BigInteger,d:BigInteger):Q{
                require(d.signum()!=0&&n.bitLength()<=4096&&d.bitLength()<=4096)
                val g=n.gcd(d);val s=if(d.signum()<0)-1 else 1
                return Q(n.divide(g).multiply(BigInteger.valueOf(s.toLong())),d.abs().divide(g))
            }
            fun parse(s:String):Q{val parts=s.split('/');require(parts.size in 1..2&&parts.all{it.length<=80});return make(parts[0].toBigInteger(),if(parts.size==2)parts[1].toBigInteger()else BigInteger.ONE)}
        }
        operator fun plus(b:Q):Q{val g=d.gcd(b.d);return make(n*(b.d/g)+b.n*(d/g),(d/g)*b.d)}
        operator fun minus(b:Q)=this+(-b)
        operator fun times(b:Q):Q{val g=n.gcd(b.d);val h=b.n.gcd(d);return make((n/g)*(b.n/h),(d/h)*(b.d/g))}
        operator fun div(b:Q):Q{require(b.n.signum()!=0);return this*make(b.d,b.n)}
        operator fun unaryMinus()=make(-n,d)
        fun pow(k:Int):Q{require(k in 0..32);require(n.bitLength().toLong()*k<=4096L&&d.bitLength().toLong()*k<=4096L);return make(n.pow(k),d.pow(k))}
        override fun toString()=if(d==BigInteger.ONE)n.toString()else "$n/$d"
    }
    class P private constructor(val coefficients:List<Q>){
        companion object{
            fun of(values:List<Q>):P{require(values.size in 1..33);val last=values.indexOfLast{it!=Q.ZERO}.coerceAtLeast(0);return P(values.take(last+1))}
            fun parse(s:String)=of(s.trim().split(Regex("[,;\\s]+")).map(Q::parse))
        }
        operator fun plus(b:P)=of(List(maxOf(coefficients.size,b.coefficients.size)){i->(coefficients.getOrNull(i)?:Q.ZERO)+(b.coefficients.getOrNull(i)?:Q.ZERO)})
        operator fun minus(b:P)=this+of(b.coefficients.map{-it})
        operator fun times(b:P):P{val n=coefficients.size+b.coefficients.size-1;require(n<=33);val c=MutableList(n){Q.ZERO};for(i in coefficients.indices)for(j in b.coefficients.indices)c[i+j]=c[i+j]+coefficients[i]*b.coefficients[j];return of(c)}
        data class Division(val quotient:P,val remainder:P)
        fun divide(b:P):Division{require(b.coefficients.any{it!=Q.ZERO});val r=coefficients.toMutableList();val q=MutableList(maxOf(1,r.size-b.coefficients.size+1)){Q.ZERO};for(k in r.size-b.coefficients.size downTo 0){val factor=r[k+b.coefficients.lastIndex]/b.coefficients.last();q[k]=factor;for(j in b.coefficients.indices)r[k+j]=r[k+j]-factor*b.coefficients[j]};return Division(of(q),of(r))}
        fun derivative()=of(if(coefficients.size==1)listOf(Q.ZERO)else coefficients.drop(1).mapIndexed{i,c->c*Q.of((i+1).toLong())})
        fun integral()=of(listOf(Q.ZERO)+coefficients.mapIndexed{i,c->c/Q.of((i+1).toLong())})
        fun value(x:Q)=coefficients.asReversed().fold(Q.ZERO){sum,c->sum*x+c}
        fun taylor(center:Q,degree:Int):List<Q>{
            require(degree in 0..32)
            var p=this;var factorial=Q.ONE
            return List(degree+1){k->if(k>0)factorial=factorial*Q.of(k.toLong());val c=p.value(center)/factorial;p=p.derivative();c}
        }
        fun text(variable:String="x"):String=coefficients.mapIndexedNotNull{i,c->
            if(c==Q.ZERO)null else {
                val negative=c.n.signum()<0;val absolute=if(negative)-c else c
                val term=if(i==0)absolute.toString()else (if(absolute==Q.ONE)"" else "$absolute*")+variable+(if(i>1)"^$i"else "")
                (if(negative)" - " else " + ")+term
            }
        }.joinToString("").trim().removePrefix("+ ").ifBlank{"0"}
    }
    data class Step(val input:String,val rule:String,val output:String)
    fun derivativeSteps(p:P)=p.coefficients.mapIndexed{i,c->Step("$c*x^$i","d(x^n)/dx = n*x^(n-1)",if(i==0)"0" else P.of(List(i-1){Q.ZERO}+listOf(c*Q.of(i.toLong()))).text())}
    fun integralSteps(p:P)=p.coefficients.mapIndexed{i,c->Step("$c*x^$i","integral(x^n) = x^(n+1)/(n+1)",P.of(List(i+1){Q.ZERO}+listOf(c/Q.of((i+1).toLong()))).text())}
}
