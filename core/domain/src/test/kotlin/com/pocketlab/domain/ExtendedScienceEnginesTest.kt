package com.pocketlab.domain

import java.math.BigInteger
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class ExtendedScienceEnginesTest {
    @Test fun intervalContainsRepresentedArithmetic(){
        val a=RealInterval(0.1,0.2);val b=RealInterval(0.3,0.4)
        for(x in listOf(a.lo,a.hi))for(y in listOf(b.lo,b.hi)){
            assertTrue((a+b).contains(x+y))
            assertTrue((a-b).contains(x-y))
            assertTrue((a*b).contains(x*y))
            assertTrue((a/b).contains(x/y))
        }
        assertTrue((RealInterval.point(0.1)+RealInterval.point(0.2)).contains(0.3))
        assertEquals(0.0,RealInterval(-2.0,1.0).square().lo,0.0)
        assertTrue(RealInterval(2.0,4.0).sqrt().contains(sqrt(2.0)))
        assertTrue(RealInterval.measurement(10.0,0.2).contains(10.2))
    }
    @Test fun intervalRejectsInvalidDomain(){
        assertThrows(IllegalArgumentException::class.java){RealInterval.point(1.0)/RealInterval(-1.0,1.0)}
        assertThrows(IllegalArgumentException::class.java){RealInterval(-1.0,2.0).sqrt()}
        assertThrows(IllegalArgumentException::class.java){RealInterval.point(Double.MAX_VALUE)+RealInterval.point(Double.MAX_VALUE)}
    }
    @Test fun fDistributionAndAnova(){
        assertEquals(0.5,StatisticalInference.fTail(1.0,2,2),1e-12)
        val r=MultivariateStatistics.anova(listOf(listOf(1.0,2.0,3.0),listOf(4.0,5.0,6.0)))
        assertEquals(13.5,r.f,1e-12);assertEquals(1,r.dfBetween);assertEquals(4,r.dfWithin)
        assertTrue(r.p in 0.02..0.03)
        assertThrows(IllegalArgumentException::class.java){MultivariateStatistics.anova(listOf(listOf(1.0,1.0),listOf(2.0,2.0)))}
    }
    @Test fun regressionWithTwoPredictors(){
        val a=listOf(listOf(0.0,0.0),listOf(1.0,0.0),listOf(0.0,1.0),listOf(2.0,3.0),listOf(4.0,-2.0))
        val r=MultivariateStatistics.regress(a,a.map{3+2*it[0]-4*it[1]})
        assertEquals(3.0,r.intercept,1e-10)
        assertEquals(2.0,r.slopes[0],1e-10);assertEquals(-4.0,r.slopes[1],1e-10)
        assertEquals(1.0,requireNotNull(r.rSquared),1e-10)
        assertThrows(IllegalArgumentException::class.java){MultivariateStatistics.regress(a.map{listOf(it[0],2*it[0])},a.map{it[0]})}
    }
    @Test fun automaticDifferentiationChainAndPower(){
        val r=AdvancedMath.automaticGradient("sin(x*y)+x^3",2.0,0.4)
        assertEquals(sin(0.8)+8,r.value,1e-12)
        assertEquals(0.4*cos(0.8)+12,r.dx,1e-12)
        assertEquals(2*cos(0.8),r.dy,1e-12)
        assertEquals(12.0,AdvancedMath.automaticGradient("x^3",-2.0).dx,1e-12)
        assertEquals(4*ln(2.0),AdvancedMath.automaticGradient("x^y",2.0,2.0).dy,1e-12)
        assertThrows(IllegalArgumentException::class.java){AdvancedMath.automaticGradient("abs(x)",0.0)}
        assertThrows(IllegalArgumentException::class.java){AdvancedMath.automaticGradient("0^0",0.0)}
    }
    @Test fun adaptiveOdeForwardAndBackward(){
        val r=AdaptiveOde.solve({_,y->y},0.0,1.0,2.0,1e-10,1e-9)
        assertEquals(AdaptiveOde.Status.COMPLETE,r.status);assertEquals(2.0,r.points.last().x,0.0)
        assertEquals(exp(2.0),r.points.last().y,1e-7)
        val b=AdaptiveOde.solve({_,y->y},2.0,exp(2.0),0.0,1e-10,1e-9)
        assertEquals(AdaptiveOde.Status.COMPLETE,b.status);assertEquals(1.0,b.points.last().y,1e-7)
        assertEquals(AdaptiveOde.Status.STEP_LIMIT,AdaptiveOde.solve({_,y->y},0.0,1.0,2.0,maxAttempts=1).status)
        assertEquals(AdaptiveOde.Status.INVALID_EVALUATION,AdaptiveOde.solve({_,_->Double.NaN},0.0,1.0,2.0).status)
    }
    @Test fun thermalAndBackendPolicy(){
        val cool=MathExecutionPolicy.Device(true,true,0,false,8)
        val fast=MathExecutionPolicy.choose(100000,cool)
        assertEquals(MathExecutionPolicy.Backend.RUST,fast.candidates.first())
        assertEquals(4,fast.workers)
        for(device in listOf(cool.copy(thermal=3),cool.copy(batterySaver=true),cool.copy(thermal=null))){
            val restricted=MathExecutionPolicy.choose(100000,device)
            assertTrue(restricted.restricted);assertEquals(1,restricted.workers)
            assertEquals(MathExecutionPolicy.Backend.KOTLIN,restricted.candidates.first())
        }
        assertEquals(listOf(MathExecutionPolicy.Backend.KOTLIN),MathExecutionPolicy.choose(100000,cool.copy(cpp=false,rust=false)).candidates)
    }
    @Test fun circleAndVectorSamples(){
        val bounds=FieldPlots.Bounds(-2.0,2.0,-2.0,2.0)
        val c=FieldPlots.contour(AdvancedMath.Expression.parse("x^2+y^2-1"),bounds,grid=64)
        assertTrue(c.size>40)
        for(s in c)for(p in listOf(s.a,s.b))assertEquals(1.0,p.x*p.x+p.y*p.y,0.005)
        val arrows=FieldPlots.vectors(AdvancedMath.Expression.parse("-y"),AdvancedMath.Expression.parse("x"),bounds,4)
        assertEquals(25,arrows.size)
        assertTrue(arrows.all{it.u == -it.origin.y && it.v == it.origin.x})
    }
    @Test fun deterministicPrimalityAndFactorization(){
        assertTrue(AdvancedNumberTheory.isPrime(2305843009213693951L))
        assertFalse(AdvancedNumberTheory.isPrime(341550071728321L))
        assertFalse(AdvancedNumberTheory.isPrime(Long.MAX_VALUE))
        val f=AdvancedNumberTheory.factor(360)
        assertEquals(listOf(2L,2L,2L,3L,3L,5L),f.primes);assertTrue(f.complete)
        val partial=AdvancedNumberTheory.factor(1009L*1013L,1)
        assertFalse(partial.complete);assertEquals(1009L*1013L,partial.remainder)
    }
    @Test fun bezoutInverseAndGeneralizedCrt(){
        fun b(n:Long)=BigInteger.valueOf(n)
        val eg=AdvancedNumberTheory.bezout(b(-30),b(21))
        assertEquals(b(3),eg.gcd);assertEquals(eg.gcd,b(-30)*eg.x+b(21)*eg.y)
        assertEquals(b(4),AdvancedNumberTheory.inverse(b(3),b(11)))
        val crt=AdvancedNumberTheory.crt(listOf(AdvancedNumberTheory.Congruence(b(2),b(6)),AdvancedNumberTheory.Congruence(b(5),b(9))))
        assertEquals(b(14),crt.residue);assertEquals(b(18),crt.modulus)
        assertThrows(IllegalArgumentException::class.java){AdvancedNumberTheory.crt(listOf(AdvancedNumberTheory.Congruence(b(1),b(4)),AdvancedNumberTheory.Congruence(b(2),b(6))))}
    }
}
