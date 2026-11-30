package com.pocketlab.domain

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class ComplexToolsTest {
    private fun z(a:Double,b:Double=0.0)=AdvancedMath.Z(a,b)
    private fun close(expected:AdvancedMath.Z,actual:AdvancedMath.Z,tol:Double=1e-12){
        assertEquals(expected.re,actual.re,tol);assertEquals(expected.im,actual.im,tol)
    }
    @Test fun parserImplicitProductsAndScientificNotation(){
        close(z(2.0,3.0),AdvancedMath.Expression.parse("2+3i").complex())
        close(z(8.0),AdvancedMath.Expression.parse("2(x+1)").complex(3.0))
        close(z(1000.0),AdvancedMath.Expression.parse("1e3").complex())
        close(z(2*E),AdvancedMath.Expression.parse("2e").complex())
        close(z(6.0),AdvancedMath.Expression.parse("(1+2)(3-1)").complex())
        close(z(-4.0),AdvancedMath.Expression.parse("-2^2").complex())
    }
    @Test fun explicitComplexVariables(){
        val f=AdvancedMath.Expression.parse("x^2+y")
        close(z(2.0,4.0),f.complexAt(z(2.0,1.0),z(-1.0)))
        assertEquals(7.0,f.real(2.0,3.0),0.0)
        assertEquals(4.0,f.real(2.0),0.0)
    }
    @Test fun extremeComplexDivisionAndLog(){
        val m=Double.MAX_VALUE
        close(z(1.0),z(m,m)/z(m,m))
        close(z(0.0,1.0),z(-m,m)/z(m,m))
        close(z(1.0),z(Double.MIN_VALUE,Double.MIN_VALUE)/z(Double.MIN_VALUE,Double.MIN_VALUE))
        assertTrue(z(m,m).log().re.isFinite())
        assertEquals(PI/4,z(m,m).log().im,1e-15)
    }
    @Test fun principalSquareRootAndHyperbolic(){
        close(z(0.0,2.0),z(-4.0).sqrt())
        close(z(2.0,-1.0),z(3.0,-4.0).sqrt())
        close(z(0.0),z(0.0).sqrt())
        assertTrue(z(Double.MAX_VALUE,Double.MAX_VALUE).sqrt().re.isFinite())
        close(z(0.0,1.0),z(0.0,1000.0).tan())
        close(z(1.0),z(1000.0,0.0).tanh())
        close(z(0.0,sin(1.0)),AdvancedMath.Expression.parse("sinh(i)").complex())
    }
    @Test fun rootsAndPolar(){
        val roots=ComplexTools.roots(z(-1.0),4)
        assertEquals(4,roots.size)
        roots.forEach{close(z(-1.0),it.pow(z(4.0)),1e-12)}
        assertNull(ComplexTools.polar(z(0.0)).radians)
        val p=ComplexTools.polar(z(3.0,4.0))
        close(z(3.0,4.0),ComplexTools.rectangular(p.modulus,requireNotNull(p.radians)))
    }
    @Test fun stableQuadratic(){
        val r=ComplexTools.quadratic(z(1.0),z(1e8),z(1.0))
        assertEquals(-1e8,r.first.re,1e-7)
        assertEquals(-1e-8,r.second.re,1e-18)
        val c=ComplexTools.quadratic(z(1.0),z(0.0),z(1.0))
        assertEquals(1.0,abs(c.first.im),1e-12)
        close(z(0.0),c.first+c.second)
        assertTrue(c.maxResidual<=1e-12)
        assertThrows(IllegalArgumentException::class.java){ComplexTools.quadratic(z(0.0),z(1.0),z(1.0))}
    }
    @Test fun largeComplexAnglesDoNotOverflowWhenDoubling(){
        val t=z(Double.MAX_VALUE,1000.0).tan()
        close(z(0.0,1.0),t)
        val h=z(1000.0,Double.MAX_VALUE).tanh()
        close(z(1.0),h)
    }
}
