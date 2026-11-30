package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class AdvancedInferenceTest{
    @Test fun phaseOne(){val r=TwoPhaseSimplex.maximize(listOf(1.0),listOf(listOf(-1.0,-2.0),listOf(1.0,5.0)));assertEquals(TwoPhaseSimplex.Status.OPTIMAL,r.status);assertEquals(5.0,r.objective!!,1e-8)}
    @Test fun infeasible(){assertEquals(TwoPhaseSimplex.Status.INFEASIBLE,TwoPhaseSimplex.maximize(listOf(1.0),listOf(listOf(-1.0,-3.0),listOf(1.0,2.0))).status)}
    @Test fun unboundedAfterPhaseOne(){assertEquals(TwoPhaseSimplex.Status.UNBOUNDED,TwoPhaseSimplex.maximize(listOf(1.0),listOf(listOf(-1.0,-2.0))).status)}
    @Test fun regular(){val r=TwoPhaseSimplex.maximize(listOf(3.0,2.0),listOf(listOf(1.0,1.0,4.0),listOf(1.0,0.0,2.0)));assertEquals(TwoPhaseSimplex.Status.OPTIMAL,r.status);assertEquals(10.0,r.objective!!,1e-8)}
    @Test fun negativeObjective(){val r=TwoPhaseSimplex.maximize(listOf(-1.0),listOf(listOf(-1.0,-2.0)));assertEquals(TwoPhaseSimplex.Status.OPTIMAL,r.status);assertEquals(-2.0,r.objective!!,1e-8)}
    @Test fun student(){assertEquals(.05,StatisticalInference.studentTwoSided(2.2281388519649385,10.0),1e-7);assertEquals(1.0,StatisticalInference.studentTwoSided(0.0,10.0),1e-12)}
    @Test fun chi(){assertEquals(.05,StatisticalInference.chiSquareTail(5.991464547107979,2),1e-8)}
    @Test fun oneSample(){val r=StatisticalInference.oneSample(listOf(1.0,2.0,3.0),2.0);assertEquals(0.0,r.statistic,1e-12);assertEquals(1.0,r.pValue,1e-12)}
    @Test fun welch(){val r=StatisticalInference.welch(listOf(1.0,2.0,3.0),listOf(2.0,3.0,4.0));assertEquals(-1.224744871391589,r.statistic,1e-9);assertEquals(4.0,r.df,1e-9);assertEquals(.2878641347266908,r.pValue,1e-8)}
    @Test fun goodness(){val r=StatisticalInference.chiGoodness(listOf(10.0,20.0,30.0),listOf(20.0,20.0,20.0));assertEquals(10.0,r.statistic,1e-12);assertEquals(kotlin.math.exp(-5.0),r.pValue,1e-10)}
    @Test(expected=IllegalArgumentException::class) fun zeroVariance(){StatisticalInference.oneSample(listOf(2.0,2.0),1.0)}
}
