package com.pocketlab.domain
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class SparseAdaptiveTest{
 @Test fun canonicalDuplicatesAndTranspose(){
   val a=SparseMatrix.fromEntries(3,4,listOf(SparseMatrix.Entry(0,1,2.0),SparseMatrix.Entry(0,1,3.0),SparseMatrix.Entry(1,2,7.0),SparseMatrix.Entry(1,2,-7.0),SparseMatrix.Entry(2,3,-2.0)))
   assertEquals(2,a.nonzeros)
   assertArrayEquals(doubleArrayOf(10.0,0.0,-8.0),a.multiply(doubleArrayOf(1.0,2.0,3.0,4.0)),0.0)
   assertEquals(a.entries(),a.transpose().transpose().entries())
   assertArrayEquals(doubleArrayOf(0.0,5.0,0.0,-6.0),a.transpose().multiply(doubleArrayOf(1.0,2.0,3.0)),0.0)
   assertThrows(IllegalArgumentException::class.java){SparseMatrix.fromEntries(2,2,listOf(SparseMatrix.Entry(2,0,1.0)))}
 }
 @Test fun adaptiveOscillatorAndReverse(){
   val f={_:Double,y:DoubleArray->doubleArrayOf(y[1],-y[0])}
   val r=AdaptiveSystems.solve(f,0.0,PI/2,doubleArrayOf(1.0,0.0),1e-10,1e-9)
   assertEquals(AdaptiveSystems.Status.COMPLETE,r.status)
   assertEquals(PI/2,r.time,0.0);assertEquals(0.0,r.values[0],1e-8);assertEquals(-1.0,r.values[1],1e-8)
   val back=AdaptiveSystems.solve(f,PI/2,0.0,r.values,1e-10,1e-9)
   assertEquals(AdaptiveSystems.Status.COMPLETE,back.status);assertEquals(1.0,back.values[0],1e-8)
 }
 @Test fun adaptiveLimitsAndInvalidEvaluation(){
   assertEquals(AdaptiveSystems.Status.STEP_LIMIT,AdaptiveSystems.solve({_,y->y},0.0,1.0,doubleArrayOf(1.0),maxAttempts=1).status)
   assertEquals(AdaptiveSystems.Status.INVALID_EVALUATION,AdaptiveSystems.solve({_,_->doubleArrayOf(Double.NaN)},0.0,1.0,doubleArrayOf(1.0)).status)
 }
 @Test fun repeatedIntegrationByParts(){
   for(source in listOf("x*exp(x)","x^3*exp(2*x)","x^2*sin(3*x)","cos(2*x)*x^3")){
      val result=AdvancedMath.symbolicIntegral(source)
      val f=AdvancedMath.Expression.parse(result.expression)
      val expected=AdvancedMath.Expression.parse(source)
      for(x in listOf(-0.4,0.2,0.7))assertEquals(expected.real(x),AdvancedMath.derivative(f,x),1e-5)
   }
 }
}
