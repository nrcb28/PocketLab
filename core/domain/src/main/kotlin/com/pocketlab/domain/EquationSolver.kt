package com.pocketlab.domain

import kotlin.math.*
import java.math.BigDecimal
import java.math.MathContext

/** Exact normalization and bounded polynomial equation solving. */
object EquationSolver {
    enum class Status { FINITE, ALL_REAL, NO_SOLUTION, NOT_CONVERGED }
    data class Result(val status:Status,val polynomial:String,val steps:List<String>,val roots:List<ComplexValue>,val exact:List<String>,val residual:Double?)
    private fun numeric(q:SymbolicPolynomial.Q):Double=BigDecimal(q.n).divide(BigDecimal(q.d),MathContext.DECIMAL128).toDouble().also{require(it.isFinite()&&abs(it)<=1e100)}
    private fun squareRoot(q:SymbolicPolynomial.Q):SymbolicPolynomial.Q?{
        if(q.n.signum()<0)return null
        // BigInteger.sqrt is not required on older Android runtimes.
        fun isqrt(n:java.math.BigInteger):java.math.BigInteger{
            if(n.signum()==0)return n
            var x=java.math.BigInteger.ONE.shiftLeft((n.bitLength()+1)/2)
            repeat(4096){val next=(x+n/x).shiftRight(1);if(next>=x)return x;x=next}
            error("integer sqrt limit")
        }
        val n=isqrt(q.n);val d=isqrt(q.d)
        return if(n*n==q.n&&d*d==q.d)SymbolicPolynomial.Q.make(n,d)else null
    }
    fun solve(source:String,check:()->Unit={}):Result{
        require(source.length in 1..1024)
        val sides=source.split('=');require(sides.size==2&&sides.all{it.isNotBlank()})
        val p=AdvancedMath.exactPolynomial(sides[0])-AdvancedMath.exactPolynomial(sides[1])
        val c=p.coefficients;val degree=c.lastIndex;require(degree<=16)
        val steps=mutableListOf(source,p.text()+" = 0")
        fun result(s:Status,roots:List<ComplexValue> = emptyList(),exact:List<String> = emptyList(),residual:Double?=null)=Result(s,p.text(),steps.toList(),roots,exact,residual)
        if(degree==0)return result(if(c[0]==SymbolicPolynomial.Q.ZERO)Status.ALL_REAL else Status.NO_SOLUTION)
        if(degree==1){
            val q=-c[0]/c[1];steps.add("x = -("+c[0]+")/("+c[1]+") = "+q)
            return result(Status.FINITE,listOf(ComplexValue(numeric(q))),listOf(q.toString()),0.0)
        }
        if(degree==2){
            val a=c[2];val b=c[1];val d=c[0]
            val delta=b*b-SymbolicPolynomial.Q.of(4)*a*d
            val den=SymbolicPolynomial.Q.of(2)*a
            steps.add("Δ = b² − 4ac = "+delta)
            val exact=if(delta.n.signum()>=0){
                val s=squareRoot(delta)
                if(s!=null)listOf(((-b+s)/den).toString(),((-b-s)/den).toString()).distinct()
                else listOf("("+(-b)+" + sqrt("+delta+"))/("+den+")","("+(-b)+" - sqrt("+delta+"))/("+den+")")
            }else listOf("("+(-b)+" + i*sqrt("+(-delta)+"))/("+den+")","("+(-b)+" - i*sqrt("+(-delta)+"))/("+den+")")
            steps.addAll(exact.mapIndexed{i,x->"x"+(i+1)+" = "+x})
            val roots=ComplexTools.quadratic(ComplexValue(numeric(a)),ComplexValue(numeric(b)),ComplexValue(numeric(d)))
            return result(Status.FINITE,listOf(roots.first,roots.second).distinct(),exact,roots.maxResidual)
        }
        // Factor exact zero roots before iterative solver; repeated nonzero roots may not converge.
        var first=0;while(first<c.lastIndex&&c[first]==SymbolicPolynomial.Q.ZERO)first++
        val rest=c.drop(first).asReversed().map{ComplexValue(numeric(it))}
        val zeros=List(first){ComplexValue(0.0)}
        if(rest.size==1)return result(Status.FINITE,zeros,listOf("0"),0.0)
        check()
        val r=ComplexAlgebra.roots(rest,check=check)
        steps.add("N = "+r.iterations+"; residual ≈ "+r.maxResidual)
        return result(if(r.converged)Status.FINITE else Status.NOT_CONVERGED,zeros+r.values,if(first>0)listOf("0")else emptyList(),r.maxResidual)
    }
}
