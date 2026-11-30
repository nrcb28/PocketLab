package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class RationalRelationsTest{
 @Test fun inequalitiesAndBoundaryPoints(){
   assertEquals("[2, 3]",RationalRelations.solve("x^2-5*x+6<=0").solution)
   assertEquals("(−∞, 1) ∪ [2, +∞)",RationalRelations.solve("(x-2)/(x-1)>=0").solution)
   assertEquals("{2} ∪ {3}",RationalRelations.solve("x^2-5*x+6=0").solution)
 }
 @Test fun domainSurvivesCancellation(){
   assertEquals("(−∞, 1) ∪ (1, +∞)",RationalRelations.solve("(x-1)/(x-1)=1").solution)
   assertEquals("∅",RationalRelations.solve("(x^2-1)/(x-1)=2").solution)
   assertEquals("(−∞, +∞)",RationalRelations.solve("x^2+1>0").solution)
 }
 @Test fun rejectsUnsupported(){
   assertEquals("((0 − √(8))/2, (0 + √(8))/2)",RationalRelations.solve("x^2<2").solution)
   assertEquals("[1, 2]",RationalRelations.solve("x>=1\nx<=2").solution)
   assertEquals("∅",RationalRelations.solve("x^2=2\nx>2").solution)
   assertThrows(IllegalArgumentException::class.java){RationalRelations.solve("0<x<1")}
 }
}
