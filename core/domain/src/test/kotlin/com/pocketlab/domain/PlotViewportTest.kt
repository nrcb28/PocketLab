package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class PlotViewportTest{
 @Test fun boundedZoomAndPan(){
   val v=PlotViewport().transform(2.0,0.0)
   assertEquals(0.25,v.left,0.0);assertEquals(0.5,v.width,0.0)
   assertEquals(0.0,v.transform(1.0,100.0).left,0.0)
   assertEquals(0.5,v.transform(1.0,-100.0).left,0.0)
   assertEquals(PlotViewport(),v.transform(0.001,0.0))
 }
 @Test fun zoomAnchorAndMinimum(){
   val v=PlotViewport().transform(10000.0,0.0,1.0)
   assertEquals(0.05,v.width,0.0);assertEquals(0.95,v.left,1e-12)
 }
}
