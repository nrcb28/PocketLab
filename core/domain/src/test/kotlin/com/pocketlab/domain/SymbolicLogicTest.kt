package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class SymbolicLogicTest{
    @Test fun derivativeProduct(){val r=AdvancedMath.symbolicDerivative("x*sin(x)");assertEquals(kotlin.math.sin(.7)+.7*kotlin.math.cos(.7),AdvancedMath.Expression.parse(r.expression).real(.7),1e-9)}
    @Test fun derivativeChain(){val r=AdvancedMath.symbolicDerivative("exp(x^2)");assertEquals(2*kotlin.math.exp(1.0),AdvancedMath.Expression.parse(r.expression).real(1.0),1e-9)}
    @Test fun negativePowerPrimitive(){val r=AdvancedMath.symbolicIntegral("x^-1");assertEquals(kotlin.math.ln(2.0),AdvancedMath.Expression.parse(r.expression).real(-2.0),1e-9)}
    @Test fun elementaryPrimitive(){val r=AdvancedMath.symbolicIntegral("sin(x)+x^2");assertEquals(-kotlin.math.cos(1.0)+1.0/3,AdvancedMath.Expression.parse(r.expression).real(1.0),1e-9)}
    @Test(expected=IllegalStateException::class) fun unsupportedIntegral(){AdvancedMath.symbolicIntegral("sin(x^2)")}
    @Test fun booleanAnd(){assertEquals(listOf(false,false,false,true),BooleanLogic.table("A&B").rows.map{it.second})}
    @Test fun booleanPrecedence(){assertEquals(listOf(false,true,true,true),BooleanLogic.table("A|B").rows.map{it.second})}
    @Test fun booleanNot(){assertEquals(listOf(true,false,false,true),BooleanLogic.table("!(A^B)").rows.map{it.second})}
    @Test(expected=IllegalArgumentException::class) fun badBoolean(){BooleanLogic.table("A&")}
}
