package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class SymbolicLogicTest{
    @Test fun derivativeProduct(){val r=AdvancedMath.symbolicDerivative("x*sin(x)");assertEquals(kotlin.math.sin(.7)+.7*kotlin.math.cos(.7),AdvancedMath.Expression.parse(r.expression).real(.7),1e-9)}
    @Test fun derivativeChain(){val r=AdvancedMath.symbolicDerivative("exp(x^2)");assertEquals(2*kotlin.math.exp(1.0),AdvancedMath.Expression.parse(r.expression).real(1.0),1e-9)}
    @Test fun negativePowerPrimitive(){val r=AdvancedMath.symbolicIntegral("x^-1");assertEquals(kotlin.math.ln(2.0),AdvancedMath.Expression.parse(r.expression).real(-2.0),1e-9)}
    @Test fun elementaryPrimitive(){val r=AdvancedMath.symbolicIntegral("sin(x)+x^2");assertEquals(-kotlin.math.cos(1.0)+1.0/3,AdvancedMath.Expression.parse(r.expression).real(1.0),1e-9)}
    @Test(expected=IllegalArgumentException::class) fun unsupportedIntegral(){AdvancedMath.symbolicIntegral("sin(x^2)")}
    @Test fun exactMaclaurin(){val r=AdvancedMath.exactTaylor("exp(x)*sin(x)",SymbolicPolynomial.Q.ZERO,5);assertEquals(listOf("0","1","1","1/3","0","-1/30"),r.map{it.toString()})}
    @Test fun logarithmSeries(){assertEquals(listOf("0","-1","-1/2","-1/3"),AdvancedMath.exactTaylor("ln(1-x)",SymbolicPolynomial.Q.ZERO,3).map{it.toString()})}
    @Test fun squareRootSeries(){assertEquals(listOf("1","1/2","-1/8","1/16"),AdvancedMath.exactTaylor("sqrt(1+x)",SymbolicPolynomial.Q.ZERO,3).map{it.toString()})}
    @Test fun inverseSeries(){assertEquals(listOf("1","1","1","1"),AdvancedMath.exactTaylor("1/(1-x)",SymbolicPolynomial.Q.ZERO,3).map{it.toString()})}
    @Test(expected=IllegalArgumentException::class) fun singularSeries(){AdvancedMath.exactTaylor("1/x",SymbolicPolynomial.Q.ZERO,3)}
    @Test fun booleanAnd(){assertEquals(listOf(false,false,false,true),BooleanLogic.table("A&B").rows.map{it.second})}
    @Test fun booleanPrecedence(){assertEquals(listOf(false,true,true,true),BooleanLogic.table("A|B").rows.map{it.second})}
    @Test fun booleanNot(){assertEquals(listOf(true,false,false,true),BooleanLogic.table("!(A^B)").rows.map{it.second})}
    @Test(expected=IllegalArgumentException::class) fun badBoolean(){BooleanLogic.table("A&")}
}
