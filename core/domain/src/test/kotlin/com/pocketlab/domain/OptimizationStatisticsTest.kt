package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class OptimizationStatisticsTest{
 @Test fun simplex(){val r=Simplex.maximize(listOf(3.0,2.0),listOf(listOf(1.0,1.0,4.0),listOf(1.0,0.0,2.0)));assertEquals(Simplex.Status.OPTIMAL,r.status);assertEquals(10.0,r.objective,1e-8)}
 @Test fun unbounded(){assertEquals(Simplex.Status.UNBOUNDED,Simplex.maximize(listOf(1.0),listOf(listOf(-1.0,0.0))).status)}
 @Test(expected=IllegalArgumentException::class) fun infeasibleOrigin(){Simplex.maximize(listOf(1.0),listOf(listOf(1.0,-1.0)))}
 @Test fun normal(){assertEquals(.5,StatisticalMath.normalCdf(0.0),1e-10);assertEquals(.975,StatisticalMath.normalCdf(1.959964),1e-6)}
 @Test fun z(){assertEquals(.0455003,StatisticalMath.zTest(2.0,0.0,1.0,1).pValue,1e-6)}
 @Test fun binomial(){assertEquals(.375,StatisticalMath.binomialPmf(4,2,.5),1e-10)}
 @Test fun poisson(){assertEquals(kotlin.math.exp(-2.0),StatisticalMath.poissonPmf(2.0,0),1e-10)}
 @Test fun sign(){assertEquals(.0625,StatisticalMath.signTest(5,0).pValue,1e-10)}
 @Test fun factors(){val r=RationalFactors.factor(SymbolicPolynomial.P.parse("-1 0 1"));assertTrue(r.complete);assertEquals(setOf("1","-1"),r.roots.map{it.toString()}.toSet())}
 @Test fun remaining(){assertFalse(RationalFactors.factor(SymbolicPolynomial.P.parse("1 0 1")).complete)}
 @Test fun simplify(){val r=RationalFactors.simplify(SymbolicPolynomial.P.parse("-1 0 1"),SymbolicPolynomial.P.parse("-1 1"));assertEquals("1 + x",r.first.text());assertEquals("1",r.second.text())}
}
