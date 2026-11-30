package com.pocketlab.domain

import kotlin.math.*

object RationalLimits {
    data class Result(val left:String,val right:String,val limit:String,val steps:List<String>)
    private val zero=SymbolicPolynomial.Q.ZERO
    fun solve(source:String,at:String):Result{
        val r=AdvancedMath.simplifyRational(source)
        val a=AdvancedMath.exactPolynomial(r.numerator);val b=AdvancedMath.exactPolynomial(r.denominator)
        val steps=listOf(r.expression,"Original exclusions: "+r.exclusions.joinToString(", "))
        fun result(l:String,h:String)=Result(l,h,if(l==h)l else "DNE",steps)
        if(at in setOf("+inf","-inf","inf","∞","+∞","-∞","−∞")){
            val d=a.coefficients.lastIndex-b.coefficients.lastIndex
            if(a.coefficients.all{it==zero}||d<0)return result("0","0")
            val ratio=a.coefficients.last()/b.coefficients.last()
            if(d==0)return result(ratio.toString(),ratio.toString())
            val neg=ratio.n.signum()<0
            val sign=neg xor ((at.startsWith("-")||at.startsWith("−"))&&d%2!=0)
            val value=if(sign)"−∞" else "+∞";return result(value,value)
        }
        val point=SymbolicPolynomial.Q.parse(at)
        if(b.value(point)!=zero){val v=(a.value(point)/b.value(point)).toString();return result(v,v)}
        val divisor=SymbolicPolynomial.P.of(listOf(-point,SymbolicPolynomial.Q.ONE))
        var denominator=b;var order=0
        while(denominator.value(point)==zero){
            require(denominator.coefficients.size>1);denominator=denominator.divide(divisor).quotient;order++
        }
        val ratio=a.value(point)/denominator.value(point)
        require(ratio!=zero)
        val right=if(ratio.n.signum()<0)"−∞" else "+∞"
        val left=if(order%2==0)right else if(right=="−∞")"+∞" else "−∞"
        return result(left,right)
    }
}

object TranscendentalEquations {
    data class Result(val root:Double,val residual:Double,val iterations:Int,val converged:Boolean)
    /** A sign-changing bracket may contain a pole; residual check is mandatory. Not exhaustive. */
    fun solve(source:String,lo:Double,hi:Double,check:()->Unit={}):Result{
        require(lo.isFinite()&&hi.isFinite()&&lo<hi&&abs(lo)<=1e6&&abs(hi)<=1e6)
        val parts=source.split('=');require(parts.size==2&&parts.all{it.isNotBlank()})
        require(parts.all{'y' !in AdvancedMath.freeVariables(it)})
        val a=AdvancedMath.Expression.parse(parts[0]);val b=AdvancedMath.Expression.parse(parts[1])
        fun f(x:Double):Double{check();return (a.real(x)-b.real(x)).also{require(it.isFinite())}}
        var l=lo;var r=hi;var fl=f(l);val fr=f(r)
        if(abs(fl)<=1e-10)return Result(l,abs(fl),0,true)
        if(abs(fr)<=1e-10)return Result(r,abs(fr),0,true)
        require(fl.sign!=fr.sign){"sign-changing bracket required"}
        var mid=l;var fm=fl
        for(i in 1..160){
            mid=l+(r-l)/2;fm=f(mid)
            if(abs(fm)<=1e-10)return Result(mid,abs(fm),i,true)
            if(mid==l||mid==r)return Result(mid,abs(fm),i,false)
            if(fm.sign==fl.sign){l=mid;fl=fm}else r=mid
        }
        return Result(mid,abs(fm),160,false)
    }
}

/** Explicit SI quantities and a narrow, auditable set of word-problem patterns. */
object PhysicsWordProblems {
    data class Result(val formula:String,val value:Double,val unit:String)
    fun solve(source:String):Result{
        require(source.length<=1000)
        val s=source.lowercase(java.util.Locale.ROOT).replace(',','.')
        fun quantity(unit:String):Double?{
            val m=Regex("(?<![\\d.])(-?\\d+(?:\\.\\d+)?)\\s*(?:"+unit+")(?![a-z/²])").findAll(s).toList()
            return if(m.size==1)m.single().groupValues[1].toDouble().takeIf{it.isFinite()&&abs(it)<=1e100}else null
        }
        fun result(formula:String,value:Double,unit:String)=Result(formula,value.also{require(it.isFinite())},unit)
        fun asks(words:String)=Regex("(?:calcula|calcular|determina|halla|calculate|find|determine|cu[aá]l\\s+es)\\s+(?:(?:la|el|the)\\s+)?(?:"+words+")\\b").containsMatchIn(s)
        val requests=listOf("velocidad(?: media)?|speed","fuerza|force","voltaje|tensi[oó]n|voltage","energ[ií]a cin[eé]tica|kinetic energy","cantidad de movimiento|momentum","potencia el[eé]ctrica|electric power","resistencia|resistance","corriente|current")
        require(requests.count(::asks)==1){"ambiguous requested quantity"}
        return when{
            asks(requests[0])->{
                val d=requireNotNull(quantity("m|metros?"));val t=requireNotNull(quantity("s|segundos?"));require(d>=0&&t>0);result("v = d/t",d/t,"m/s")
            }
            asks(requests[1])->{
                val m=requireNotNull(quantity("kg|kilogramos?"));val a=requireNotNull(quantity("m/s\\^2|m/s²"));require(m>=0);result("F = m*a",m*a,"N")
            }
            asks(requests[2])->{
                val i=requireNotNull(quantity("a|amperios?"));val r=requireNotNull(quantity("ω|ohmios?|ohms?"));require(r>=0);result("V = I*R",i*r,"V")
            }
            asks(requests[3])||asks(requests[4])->{
                val m=requireNotNull(quantity("kg|kilogramos?"));val v=requireNotNull(quantity("m/s"));require(m>=0)
                if(asks(requests[3]))result("E = m*v²/2",m*v*v/2,"J")else result("p = m*v",m*v,"kg·m/s")
            }
            asks(requests[5])||asks(requests[6])->{
                val v=requireNotNull(quantity("v|voltios?|volts?"));val i=requireNotNull(quantity("a|amperios?"))
                if(asks(requests[5]))result("P = V*I",v*i,"W")else{require(i!=0.0);result("R = V/I",v/i,"Ω")}
            }
            asks(requests[7])->{
                val v=requireNotNull(quantity("v|voltios?|volts?"));val r=requireNotNull(quantity("ω|ohmios?|ohms?"));require(r>0);result("I = V/R",v/r,"A")
            }
            else->throw IllegalArgumentException("unsupported word problem")
        }
    }
}
