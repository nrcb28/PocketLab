package com.pocketlab.domain
import java.math.BigInteger
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Explicit bit and decimal precision budgets; no fixed-width integer wraparound. */
object ExactArithmetic {
    private const val BITS=4096
    fun integer(text:String):BigInteger {
        require(text.length in 1..1235 && text.matches(Regex("[+-]?[0-9]+")))
        return checked(text.toBigInteger())
    }
    private fun checked(x:BigInteger):BigInteger {require(x.bitLength()<=BITS){"integer budget"};return x}
    fun calculate(a:BigInteger,b:BigInteger,op:String):BigInteger{
        checked(a);checked(b)
        return checked(when(op){
            "+"->a+b;"-"->a-b;"*"->a*b;"/"->{require(b.signum()!=0);a/b}
            "%"->{require(b.signum()!=0);a.remainder(b)}
            "GCD"->a.gcd(b)
            "LCM"->if(a.signum()==0||b.signum()==0)BigInteger.ZERO else (a/a.gcd(b)*b).abs()
            else->throw IllegalArgumentException("operation")
        })
    }
    fun modularPower(a:BigInteger,e:BigInteger,m:BigInteger):BigInteger{
        checked(a);checked(e);checked(m);require(e.signum()>=0&&m.signum()>0)
        return a.modPow(e,m)
    }
    fun choose(n:Int,k:Int):BigInteger{
        require(n in 0..4096&&k in 0..n)
        val r=minOf(k,n-k);var v=BigInteger.ONE
        for(i in 1..r)v=checked(v*BigInteger.valueOf((n-r+i).toLong())/BigInteger.valueOf(i.toLong()))
        return v
    }
    fun decimal(a:String,b:String,op:String,digits:Int):String{
        require(digits in 2..200)
        fun parse(s:String):BigDecimal{require(s.length in 1..256);val v=s.toBigDecimal();require(kotlin.math.abs(v.scale().toLong())<=1024&&v.precision()<=256);return v}
        val x=parse(a);val y=parse(b);val mc=MathContext(digits,RoundingMode.HALF_EVEN)
        val r=when(op){"+"->x.add(y,mc);"-"->x.subtract(y,mc);"*"->x.multiply(y,mc);"/"->x.divide(y,mc);else->throw IllegalArgumentException("operation")}
        require(kotlin.math.abs(r.scale().toLong())<=2048)
        return r.stripTrailingZeros().toEngineeringString()
    }
}
