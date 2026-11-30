package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class AdvancedMathTest{
    private fun e(s:String)=AdvancedMath.Expression.parse(s)
    @Test fun precedence(){assertEquals(-4.0,e("-2^2").real(0.0),1e-10);assertEquals(512.0,e("2^3^2").real(0.0),1e-10);assertEquals(.25,e("2^-2").real(0.0),1e-10)}
    @Test fun complex(){val z=e("(2+3*i)*(1-i)").complex();assertEquals(5.0,z.re,1e-10);assertEquals(1.0,z.im,1e-10);assertEquals(2.0,e("sqrt(-4)").complex().im,1e-10)}
    @Test fun functions(){assertEquals(1.0,e("sin(pi/2)").real(0.0),1e-10);assertEquals(120.0,e("fact(5)").real(0.0),1e-10)}
    @Test fun derivative(){assertEquals(6.0,AdvancedMath.derivative(e("x^2"),3.0),1e-6)}
    @Test fun integral(){assertEquals(1.0/3,AdvancedMath.integrate(e("x^2"),0.0,1.0).value,1e-9)}
    @Test fun root(){assertEquals(sqrt2(),AdvancedMath.root(e("x^2-2"),1.0,2.0),1e-8)}
    private fun sqrt2()=kotlin.math.sqrt(2.0)
    @Test fun gap(){assertNull(AdvancedMath.plot(e("1/x"),-1.0,1.0,3)[1].y)}
    @Test(expected=IllegalArgumentException::class) fun divideZero(){e("1/0").complex()}
    @Test(expected=IllegalArgumentException::class) fun invalidExpression(){e("system(1)")}
    @Test(expected=IllegalArgumentException::class) fun nondifferentiable(){AdvancedMath.derivative(e("abs(x)"),0.0)}
    @Test(expected=IllegalArgumentException::class) fun falseRoot(){AdvancedMath.root(e("1/(x-.2)"),0.0,1.0)}
    @Test fun linearSystem(){val s=NumericalAlgebra.solve(listOf(listOf(2.0,1.0,5.0),listOf(1.0,-1.0,1.0)));assertEquals(2.0,s.values[0],1e-9);assertEquals(1.0,s.values[1],1e-9);assertEquals(-3.0,s.determinant,1e-9)}
    @Test(expected=IllegalArgumentException::class) fun singular(){NumericalAlgebra.solve(listOf(listOf(1.0,1.0,2.0),listOf(2.0,2.0,4.0)))}
    @Test fun graph(){val edges=listOf(WeightedGraphs.Edge("A","B",2.0),WeightedGraphs.Edge("B","C",3.0),WeightedGraphs.Edge("A","C",9.0));val r=WeightedGraphs.shortest(edges,"A","C",true)!!;assertEquals(listOf("A","B","C"),r.vertices);assertEquals(5.0,r.distance,1e-9);assertNull(WeightedGraphs.shortest(edges,"C","A",true))}
    @Test(expected=IllegalArgumentException::class) fun negativeEdge(){WeightedGraphs.shortest(listOf(WeightedGraphs.Edge("A","B",-1.0)),"A","B",false)}
}
