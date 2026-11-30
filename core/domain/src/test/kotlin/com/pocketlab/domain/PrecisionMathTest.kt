package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class PrecisionMathTest{
    private fun e(s:String)=AdvancedMath.Expression.parse(s)
    @Test fun adaptiveIntegral(){val r=PrecisionMath.integrate(e("sin(x)"),0.0,kotlin.math.PI);assertTrue(r.converged);assertEquals(2.0,r.value,1e-8)}
    @Test fun reverseBounds(){assertEquals(-1.0/3,PrecisionMath.integrate(e("x^2"),1.0,0.0).value,1e-9)}
    @Test fun zeroInterval(){assertEquals(0.0,PrecisionMath.integrate(e("x"),1.0,1.0).value,0.0)}
    @Test(expected=IllegalArgumentException::class) fun singularIntegral(){PrecisionMath.integrate(e("1/x"),-1.0,1.0)}
    @Test fun multipleRoots(){val r=PrecisionMath.roots(e("x^3-x"),-2.0,2.0);assertEquals(3,r.size);assertEquals(-1.0,r[0].x,1e-7);assertEquals(1.0,r[2].x,1e-7)}
    @Test fun poleNotRoot(){assertTrue(PrecisionMath.roots(e("1/(x-.2345)"),0.0,1.0).isEmpty())}
    @Test fun jacobi(){val r=PrecisionMath.eigenSymmetric(listOf(listOf(2.0,1.0,0.0),listOf(1.0,2.0,0.0),listOf(0.0,0.0,4.0)));assertTrue(r.converged);assertEquals(4.0,r.values[0].value,1e-9);assertEquals(3.0,r.values[1].value,1e-9);assertEquals(1.0,r.values[2].value,1e-9);assertTrue(r.residual<1e-9)}
    @Test fun zeroMatrix(){val r=PrecisionMath.eigenSymmetric(List(3){List(3){0.0}});assertTrue(r.converged);assertTrue(r.values.all{it.value==0.0})}
    @Test(expected=IllegalArgumentException::class) fun notSymmetric(){PrecisionMath.eigenSymmetric(listOf(listOf(1.0,2.0),listOf(0.0,1.0)))}
    @Test fun variablePower(){val r=AdvancedMath.symbolicDerivative("x^x");assertEquals(4*(1+kotlin.math.ln(2.0)),e(r.expression).real(2.0),1e-8)}
    @Test fun affinePrimitive(){val r=AdvancedMath.symbolicIntegral("cos(2*x+1)");assertEquals(kotlin.math.sin(3.0)/2,e(r.expression).real(1.0),1e-9)}
}
