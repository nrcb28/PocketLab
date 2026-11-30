package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class MathTypesettingTest {
 @Test fun boundedNotation(){
    val parsed=MathTypesetting.parse("\\frac{x^2}{\\sqrt{x}}") as MathTypesetting.Row
    assertTrue(parsed.items.single() is MathTypesetting.Fraction)
    assertThrows(IllegalArgumentException::class.java){MathTypesetting.parse("\\input{file}")}
    assertThrows(IllegalArgumentException::class.java){MathTypesetting.parse("\\frac{x}")}
 }
}
