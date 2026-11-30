package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class PlotSamplingTest {
 @Test fun resamplesNarrowViewport(){
    val s=PlotSampling.sample(AdvancedMath.Expression.parse("sin(x)"),0.1,0.11,801)
    assertEquals(801,s.points.size);assertEquals(0.1,s.points.first().x,0.0);assertEquals(0.11,s.points.last().x,0.0)
    assertTrue(s.breaks.isEmpty());assertEquals(kotlin.math.sin(0.105),requireNotNull(s.points[400].y),1e-14)
 }
 @Test fun separatesUndefinedSamplesAndMidpoints(){
    val f=AdvancedMath.Expression.parse("1/x")
    val s=PlotSampling.sample(f,-1.0,1.0,5)
    assertNull(s.points[2].y);assertTrue(1 in s.breaks&&2 in s.breaks)
    val t=PlotSampling.sample(AdvancedMath.Expression.parse("1/(x-0.25)"),0.0,1.0,3)
    assertTrue(0 in t.breaks)
 }
 @Test fun respectsCancellation(){
    assertThrows(java.util.concurrent.CancellationException::class.java){
      PlotSampling.sample(AdvancedMath.Expression.parse("x"),0.0,1.0){throw java.util.concurrent.CancellationException()}
    }
 }
}
