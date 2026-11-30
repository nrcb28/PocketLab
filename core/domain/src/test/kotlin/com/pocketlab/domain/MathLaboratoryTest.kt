package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class MathLaboratoryTest{
    @Test fun exactPolynomial(){val p=SymbolicPolynomial.P.parse("1 0 3");assertEquals("6*x",p.derivative().text());assertEquals("x + x^3",p.integral().text());assertEquals(listOf("4","6","3"),p.taylor(SymbolicPolynomial.Q.ONE,2).map{it.toString()})}
    @Test fun rational(){assertEquals("5/6",(SymbolicPolynomial.Q.parse("1/2")+SymbolicPolynomial.Q.parse("1/3")).toString())}
    @Test fun ode(){val r=MathLaboratory.ode(AdvancedMath.Expression.parse("y"),0.0,1.0,1.0,100);assertEquals(kotlin.math.E,r.last().y,1e-8)}
    @Test fun surface(){assertEquals(0.0,MathLaboratory.surface(AdvancedMath.Expression.parse("x^2+y^2"),-1.0,1.0,-1.0,1.0,5)[2][2]!!,1e-9)}
    @Test fun inverse(){val r=MathLaboratory.inverse(listOf(listOf(2.0,0.0),listOf(0.0,4.0)));assertEquals(.5,r[0][0],1e-9);assertEquals(.25,r[1][1],1e-9)}
    @Test fun eigen(){val r=MathLaboratory.eigenSymmetric2(2.0,1.0,2.0);assertEquals(3.0,r[0].value,1e-9);assertEquals(1.0,r[1].value,1e-9)}
    @Test fun spectrum(){assertEquals(4.0,MathLaboratory.dft(listOf(1.0,1.0,1.0,1.0))[0].magnitude,1e-9)}
    @Test fun laplace(){assertEquals(1.0,MathLaboratory.laplace(AdvancedMath.Expression.parse("1"),1.0,20.0).value,1e-6)}
    @Test fun linear(){val p=MathLaboratory.linearMax(1.0,1.0,10.0,listOf(MathLaboratory.Constraint(1.0,1.0,3.0)))!!;assertEquals(3.0,p.x+p.y,1e-9)}
    @Test fun bases(){assertEquals("FF",MathLaboratory.base("255",10,16))}
    @Test fun truth(){assertEquals(listOf(false,false,false,true),MathLaboratory.truth(2,8).map{it.second})}
    @Test fun monteCarlo(){val r=MathLaboratory.monteCarloPi(100000,42);assertEquals(kotlin.math.PI,r.estimate,.04);assertTrue(r.standardError>0)}
    private val edges=listOf(WeightedGraphs.Edge("A","B",2.0),WeightedGraphs.Edge("B","C",3.0),WeightedGraphs.Edge("A","C",9.0))
    @Test fun forests(){assertEquals(5.0,GraphAlgorithms.kruskal(edges).weight,1e-9);assertEquals(5.0,GraphAlgorithms.prim(edges).weight,1e-9)}
    @Test fun traverse(){assertEquals(listOf("A","B","C"),GraphAlgorithms.traversal(edges,"A",true,false))}
    @Test fun floyd(){assertEquals(5.0,GraphAlgorithms.floyd(edges,true).values[0][2]!!,1e-9);assertNull(GraphAlgorithms.floyd(edges,true).values[2][0])}
}
