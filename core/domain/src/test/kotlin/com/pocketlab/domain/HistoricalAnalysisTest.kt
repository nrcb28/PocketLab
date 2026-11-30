package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class HistoricalAnalysisTest{
    private val a=Timeline.Bucket(0,10,1f,3f,2.0,2)
    private val b=Timeline.Bucket(20,30,4f,8f,6.0,6)
    @Test fun weightedMean(){val r=HistoricalAnalysis.summarize(listOf(a,b))!!;assertEquals(8L,r.count);assertEquals(5.0,r.mean,1e-9);assertEquals(1f,r.min,0f);assertEquals(8f,r.max,0f)}
    @Test fun noExtrapolation(){assertNull(HistoricalAnalysis.at(listOf(a,b),15));assertEquals(b,HistoricalAnalysis.at(listOf(a,b),25))}
    @Test fun completeBucketsOnly(){assertEquals(listOf(b),HistoricalAnalysis.inside(listOf(a,b),HistoricalAnalysis.Window(5,30)))}
    @Test fun invalidAggregate(){assertNull(HistoricalAnalysis.summarize(listOf(a.copy(count=0),b.copy(mean=Double.NaN))))}
    @Test fun rangeClamped(){assertEquals(HistoricalAnalysis.Window(0,100),HistoricalAnalysis.window(100,1.5f,-.2f))}
    @Test fun zeroBaseline(){assertNull(HistoricalAnalysis.difference(0.0,5.0)!!.percent)}
    @Test fun relativeDelta(){assertEquals(25.0,HistoricalAnalysis.difference(4.0,5.0)!!.percent!!,1e-9)}
    @Test fun overflowRejected(){assertNull(HistoricalAnalysis.summarize(listOf(a.copy(count=Long.MAX_VALUE),b)))}
    @Test fun invalidWindow(){assertEquals(HistoricalAnalysis.Window(0,0),HistoricalAnalysis.window(100,Float.NaN,1f))}
}
