package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class FormulaLayoutTest{
 @Test fun isolatedFraction(){
   val t=listOf(FormulaLayout.Token("x+1",20,5,80,25),FormulaLayout.Token("—",10,30,90,34),FormulaLayout.Token("2",40,40,55,60))
   assertEquals(listOf("(x+1)/(2)"),FormulaLayout.candidates(t))
 }
 @Test fun exponentAndAmbiguousLayout(){
   val t=listOf(FormulaLayout.Token("x",10,25,30,55),FormulaLayout.Token("2",30,10,40,29),FormulaLayout.Token("+1",45,25,80,55))
   assertEquals(listOf("x^(2)+1"),FormulaLayout.candidates(t))
   assertTrue(FormulaLayout.candidates(t+FormulaLayout.Token("text",0,100,50,120)).isEmpty())
 }
 @Test fun equationAndDefiniteIntegralRouting(){
   assertEquals(PhotoTaskRouter.Tool.EQUATION,PhotoTaskRouter.detect("Resuelve la ecuación: x²-5x+6=0")?.tool)
   assertEquals(PhotoTaskRouter.Route(PhotoTaskRouter.Tool.DEFINITE,"sin(x)\n0\npi"),PhotoTaskRouter.detect("Integral [0,pi]: sin(x) dx"))
   assertEquals(PhotoTaskRouter.Tool.RELATION,PhotoTaskRouter.detect("x/x=1")?.tool)
   assertEquals(PhotoTaskRouter.Tool.RELATION,PhotoTaskRouter.detect("(x-2)/(x-1)≥0")?.tool)
 }
}
