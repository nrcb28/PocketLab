package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class MatrixLayoutTest {
 @Test fun alignedMatrix(){
   fun t(s:String,x:Int,y:Int)=FormulaLayout.Token(s,x,y,x+12,y+20)
   val tokens=listOf(t("1",20,10),t("2",60,10),t("3",20,40),t("4",60,40))
   assertEquals("1 2\n3 4",MatrixLayout.reconstruct(tokens))
   assertNull(MatrixLayout.reconstruct(tokens.dropLast(1)))
   assertNull(MatrixLayout.reconstruct(tokens+t("x",100,40)))
 }
 @Test fun physicsTemplates(){
   assertEquals(18.0,PhysicsWordProblems.solve("Calcula la energía cinética de 4 kg a 3 m/s").value,0.0)
   assertEquals(6.0,PhysicsWordProblems.solve("Calcula la corriente con 12 V y 2 ohmios").value,0.0)
   assertThrows(IllegalArgumentException::class.java){PhysicsWordProblems.solve("Un coche tiene velocidad de 100 m en 20 s")}
 }
}
