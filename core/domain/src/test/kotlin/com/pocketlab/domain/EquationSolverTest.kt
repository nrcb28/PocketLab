package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class EquationSolverTest{
 @Test fun exactLinearAndQuadratic(){
   val a=EquationSolver.solve("2*(x+1)=5")
   assertEquals(listOf("3/2"),a.exact)
   val b=EquationSolver.solve("x^2-5*x+6=0")
   assertEquals(setOf("2","3"),b.exact.toSet())
   assertEquals(EquationSolver.Status.FINITE,b.status)
   assertEquals(2,EquationSolver.solve("x^2+1=0").roots.size)
 }
 @Test fun degenerateAndUnsupported(){
   assertEquals(EquationSolver.Status.ALL_REAL,EquationSolver.solve("2*x=2*x").status)
   assertEquals(EquationSolver.Status.NO_SOLUTION,EquationSolver.solve("x=x+1").status)
   assertThrows(IllegalArgumentException::class.java){EquationSolver.solve("x/x=1")}
   assertThrows(IllegalArgumentException::class.java){EquationSolver.solve("sin(x)=0")}
 }
 @Test fun higherPolynomialAndZeroRoots(){
   val r=EquationSolver.solve("x^4-x^2=0")
   assertEquals(EquationSolver.Status.FINITE,r.status);assertEquals(4,r.roots.size)
   assertEquals(2,r.roots.count{it.re==0.0&&it.im==0.0})
 }
}
