package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class CalculusKernelsTest{
    private fun e(s:String)=AdvancedMath.Expression.parse(s)
    @Test fun gradient(){val r=CalculusKernels.gradient(e("x^2+3*y^2"),2.0,1.0);assertEquals(4.0,r.dx,1e-7);assertEquals(6.0,r.dy,1e-7)}
    @Test fun removableLimit(){val r=CalculusKernels.finiteLimit(e("sin(x)/x"),0.0);assertTrue(r.converged);assertEquals(1.0,r.estimate!!,1e-7)}
    @Test fun unequalLimit(){assertFalse(CalculusKernels.finiteLimit(e("abs(x)/x"),0.0).converged)}
    @Test fun newton(){val r=CalculusKernels.newton(e("x^2-2"),1.0);assertTrue(r.converged);assertEquals(kotlin.math.sqrt(2.0),r.x,1e-8)}
    @Test fun nonlinear(){val r=CalculusKernels.nonlinear(e("x+y-3"),e("x-y-1"),0.0,0.0);assertTrue(r.converged);assertEquals(2.0,r.x,1e-8);assertEquals(1.0,r.y,1e-8)}
    @Test fun minimize(){val r=CalculusKernels.minimize(e("(x-1)^2+(y+2)^2"),0.0,0.0);assertTrue(r.stationary);assertEquals(1.0,r.x,1e-6);assertEquals(-2.0,r.y,1e-6)}
    @Test fun svd(){val r=SingularValues.decompose(listOf(listOf(3.0,0.0),listOf(0.0,2.0),listOf(0.0,0.0)));assertTrue(r.converged);assertEquals(3.0,r.components[0].sigma,1e-9);assertEquals(2.0,r.components[1].sigma,1e-9)}
    @Test fun svdRankDeficient(){val r=SingularValues.decompose(listOf(listOf(1.0,1.0),listOf(1.0,1.0)));assertTrue(r.converged);assertEquals(2.0,r.components[0].sigma,1e-9);assertEquals(0.0,r.components[1].sigma,1e-9)}
}
