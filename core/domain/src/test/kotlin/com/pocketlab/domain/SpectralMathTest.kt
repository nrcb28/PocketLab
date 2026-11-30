package com.pocketlab.domain
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test
class SpectralMathTest{
 @Test fun diagonalAndRotatedSvd(){
   val a=listOf(listOf(3.0,0.0),listOf(0.0,2.0),listOf(0.0,0.0))
   val d=SpectralMath.svd(a)
   assertTrue(d.converged);assertArrayEquals(doubleArrayOf(3.0,2.0),d.singularValues,1e-12)
   val b=listOf(listOf(1.0,2.0),listOf(3.0,4.0),listOf(5.0,6.0))
   val r=SpectralMath.svd(b)
   assertTrue(r.converged);assertTrue(r.relativeResidual<1e-12)
   assertEquals(91.0,r.singularValues.sumOf{it*it},1e-10)
   assertEquals(0.0,r.u[0].indices.sumOf{r.u[0][it]*r.u[1][it]},1e-10)
   assertEquals(0.0,r.v[0].indices.sumOf{r.v[0][it]*r.v[1][it]},1e-10)
 }
 @Test fun zeroAndRankDeficientSvd(){
   val z=SpectralMath.svd(List(3){List(2){0.0}})
   assertArrayEquals(doubleArrayOf(0.0,0.0),z.singularValues,0.0)
   assertEquals(1.0,z.u[0].sumOf{it*it},1e-12)
   val r=SpectralMath.svd(listOf(listOf(1.0,1.0),listOf(2.0,2.0)))
   assertTrue(r.relativeResidual<1e-12);assertEquals(0.0,r.singularValues[1],1e-12)
 }
 @Test fun complexEigenpairs(){
   val r=SpectralMath.eigen2(ComplexValue(1.0),ComplexValue(0.0,1.0),ComplexValue(0.0,-1.0),ComplexValue(1.0))
   assertEquals(0.0,r.minOf{it.value.re},1e-12);assertEquals(2.0,r.maxOf{it.value.re},1e-12)
   assertTrue(r.all{it.residual<1e-12})
   val rotation=SpectralMath.eigen2(ComplexValue(0.0),ComplexValue(-1.0),ComplexValue(1.0),ComplexValue(0.0))
   assertEquals(-1.0,rotation.minOf{it.value.im},1e-12);assertEquals(1.0,rotation.maxOf{it.value.im},1e-12)
   assertTrue(rotation.all{it.residual<1e-12})
 }
 @Test fun partialFractions(){
   val r=PartialFractions.twoPoles(2.0,3.0,1.0,-2.0)
   for(x in listOf(-3.0,0.0,2.0))assertEquals((2*x+3)/((x-1)*(x+2)),r.first/(x-1)+r.second/(x+2),1e-12)
   assertThrows(IllegalArgumentException::class.java){PartialFractions.twoPoles(1.0,0.0,2.0,2.0)}
 }
}
