package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class PhotoTaskRouterTest{
 @Test fun exactMathAndExplicitRequests(){
   assertEquals(PhotoTaskRouter.Route(PhotoTaskRouter.Tool.EXPRESSION,"(2+3*i)/(1-i)"),PhotoTaskRouter.detect("(2+3×i)/(1−i)"))
   assertEquals(PhotoTaskRouter.Route(PhotoTaskRouter.Tool.SYMBOLIC,"D\nx^2"),PhotoTaskRouter.detect("Deriva: x²"))
   assertEquals(PhotoTaskRouter.Route(PhotoTaskRouter.Tool.SYMBOLIC,"I\nsin(x)"),PhotoTaskRouter.detect("∫ sin(x) dx"))
   assertEquals(PhotoTaskRouter.Tool.CHOLESKY,PhotoTaskRouter.detect("Cholesky:\n4 2\n2 3")?.tool)
   assertEquals(PhotoTaskRouter.Route(PhotoTaskRouter.Tool.GRAPH,"sin(x)\n-10 10"),PhotoTaskRouter.detect("Gráfica: sin(x)"))
 }
 @Test fun refusesAmbiguityAndUnsupportedInputs(){
   assertNull(PhotoTaskRouter.detect("x^2+2x+1"))
   assertNull(PhotoTaskRouter.detect("Grafica: x+y"))
   assertEquals(PhotoTaskRouter.Tool.EXPRESSION,PhotoTaskRouter.detect("exp(1)")?.tool)
   assertEquals(setOf('x','y'),AdvancedMath.freeVariables("exp(x)+sin(y)"))
   assertNull(PhotoTaskRouter.detect("1 2\n3 4"))
   assertNull(PhotoTaskRouter.detect("Resuelve el problema de la foto"))
   assertNull(PhotoTaskRouter.detect("Derivada: x^"))
   assertNull(PhotoTaskRouter.detect("Cholesky:\n1 2\n3"))
   assertThrows(IllegalArgumentException::class.java){PhotoTaskRouter.detect("1".repeat(6001))}
 }
 @Test fun extendedUnicodeNormalization(){
    assertEquals("x^(12)-x^(-2)",PhotoTaskRouter.normalize("x¹²−x⁻²"))
    assertEquals("sqrt(25)+2*3",PhotoTaskRouter.normalize("√25＋2·3"))
    assertEquals(PhotoTaskRouter.Tool.RELATION,PhotoTaskRouter.detect("Resuelve la inecuación: x²≤4")?.tool)
 }
}
