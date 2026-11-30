package com.pocketlab.domain
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class TensorSystemsTest{
 @Test fun tensorContractionAndShape(){
   val a=DenseTensor.of(intArrayOf(2,3),doubleArrayOf(1.0,2.0,3.0,4.0,5.0,6.0))
   val b=DenseTensor.of(intArrayOf(3,2),doubleArrayOf(7.0,8.0,9.0,10.0,11.0,12.0))
   val c=a.contract(b)
   assertArrayEquals(intArrayOf(2,2),c.shape)
   assertArrayEquals(doubleArrayOf(58.0,64.0,139.0,154.0),c.values(),0.0)
   assertArrayEquals(doubleArrayOf(1.0,4.0,2.0,5.0,3.0,6.0),a.permute(intArrayOf(1,0)).values(),0.0)
   assertArrayEquals(doubleArrayOf(6.0,15.0),a.sum(1).values(),0.0)
   val exposed=a.values();exposed[0]=99.0;assertEquals(1.0,a.reshape(intArrayOf(6)).values()[0],0.0)
 }
 @Test fun tensorBounds(){
   assertThrows(IllegalArgumentException::class.java){DenseTensor.of(intArrayOf(Int.MAX_VALUE,2),doubleArrayOf(0.0))}
   assertThrows(IllegalArgumentException::class.java){DenseTensor.of(intArrayOf(2),doubleArrayOf(1.0,2.0)).reshape(intArrayOf(3))}
 }
 @Test fun harmonicOscillator(){
   val r=DifferentialSystems.solve({_,y->doubleArrayOf(y[1],-y[0])},0.0,PI/2,doubleArrayOf(1.0,0.0),64)
   assertEquals(0.0,r.values[0],1e-8);assertEquals(-1.0,r.values[1],1e-8)
   assertEquals(768,r.evaluations)
   assertTrue(r.coarseFineDifference<1e-7)
 }
 @Test fun affineAndHyperbolicIntegrals(){
   for(source in listOf("(2*x+1)^3","3/(2*x+1)","sinh(2*x)","atan(3*x)")){
     val primitive=AdvancedMath.symbolicIntegral(source).expression
     val f=AdvancedMath.Expression.parse(primitive)
     val expected=AdvancedMath.Expression.parse(source).real(0.7)
     assertEquals(expected,AdvancedMath.derivative(f,0.7),1e-5)
   }
 }
}
