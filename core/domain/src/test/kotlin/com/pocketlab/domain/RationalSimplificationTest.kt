package com.pocketlab.domain

import org.junit.Assert.*
import org.junit.Test

class RationalSimplificationTest {
    @Test fun exactExpansionAndCoefficients(){
        val r=AdvancedMath.simplifyRational("(x+1)^2+(1/3)*x-(1/6)*x")
        assertEquals("1 + 13/6*x + x^2",r.numerator)
        assertEquals("1",r.denominator)
        assertTrue(r.exclusions.isEmpty())
    }
    @Test fun cancellationPreservesExcludedPoints(){
        val r=AdvancedMath.simplifyRational("(x^2-1)/(x-1)")
        assertEquals("1 + x",r.expression)
        assertEquals(listOf("- 1 + x"),r.exclusions)
        val zero=AdvancedMath.simplifyRational("0/x")
        assertEquals("0",zero.expression)
        assertEquals(listOf("x"),zero.exclusions)
    }
    @Test fun nestedDivisionPreservesBothRestrictions(){
        val r=AdvancedMath.simplifyRational("1/(x/(x-1))")
        assertEquals(setOf("x","- 1 + x"),r.exclusions.toSet())
        for(x in listOf(-3.0,0.5,2.0,8.0)){
            assertEquals(AdvancedMath.Expression.parse("1/(x/(x-1))").real(x),AdvancedMath.Expression.parse(r.expression).real(x),1e-10)
        }
    }
    @Test fun zeroAndNegativePowers(){
        assertEquals(listOf("x"),AdvancedMath.simplifyRational("x^0").exclusions)
        val r=AdvancedMath.simplifyRational("x^-2")
        assertEquals("1",r.numerator)
        assertEquals("x^2",r.denominator)
        assertEquals(listOf("x"),r.exclusions)
    }
    @Test fun boundedFactorization(){
        val r=AdvancedMath.simplifyRational("x^3-x")
        assertEquals("(x)*(- 1 + x)*(1 + x)",r.factoredNumerator)
        for(x in listOf(-5.0,0.0,0.25,4.0)){
            assertEquals(AdvancedMath.Expression.parse("x^3-x").real(x),AdvancedMath.Expression.parse(r.factoredNumerator).real(x),1e-10)
        }
    }
    @Test fun generatedEquivalence(){
        val random=java.util.Random(27)
        repeat(30){
            val a=random.nextInt(9)-4
            val b=random.nextInt(9)-4
            val source="((x-($a))*(x+($b)))/(x-($a))"
            val r=AdvancedMath.simplifyRational(source)
            for(x in listOf(-5.5,0.5,5.5)){
                assertEquals(AdvancedMath.Expression.parse(source).real(x),AdvancedMath.Expression.parse(r.expression).real(x),1e-9)
            }
        }
    }
    @Test fun rejectsUnsupportedOrUndefined(){
        for(source in listOf("sin(x)","x+y","x/(x-x)","0^0","x^33","x^(1/2)")){
            assertThrows(IllegalArgumentException::class.java){AdvancedMath.simplifyRational(source)}
        }
    }
}
