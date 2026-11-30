package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class VisualScienceTest{
 @Test fun exactLimits(){
   assertEquals("2",RationalLimits.solve("(x^2-1)/(x-1)","1").limit)
   assertEquals("DNE",RationalLimits.solve("1/x","0").limit)
   assertEquals("+∞",RationalLimits.solve("1/x^2","0").limit)
   assertEquals("2",RationalLimits.solve("(2*x^2+1)/(x^2+3)","+inf").limit)
 }
 @Test fun bracketedTranscendental(){
   val r=TranscendentalEquations.solve("cos(x)=x",0.0,1.0)
   assertTrue(r.converged);assertEquals(0.7390851332,r.root,1e-9)
   assertThrows(IllegalArgumentException::class.java){TranscendentalEquations.solve("1/x=0",-1.0,1.0)}
 }
 @Test fun explicitPhysics(){
   assertEquals(5.0,PhysicsWordProblems.solve("Calcula la velocidad de 100 m en 20 s").value,0.0)
   assertEquals(12.0,PhysicsWordProblems.solve("Calcula la fuerza de 3 kg con 4 m/s²").value,0.0)
   assertEquals(10.0,PhysicsWordProblems.solve("Calcula el voltaje con 2 A y 5 ohmios").value,0.0)
   assertThrows(IllegalArgumentException::class.java){PhysicsWordProblems.solve("Calcula la velocidad de 100 m")}
 }
}
