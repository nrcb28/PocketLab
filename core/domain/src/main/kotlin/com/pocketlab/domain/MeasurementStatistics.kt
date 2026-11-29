package com.pocketlab.domain
import kotlin.math.*

/** Bounded descriptive statistics and ordinary least squares on paired observations. */
object MeasurementStatistics {
    const val MAX_COUNT=1000
    data class Summary(val n:Int,val min:Double,val max:Double,val mean:Double,val median:Double,val q1:Double,val q3:Double,val sampleSd:Double?,val rms:Double)
    data class Uncertainty(val typeA:Double,val typeB:Double,val combined:Double,val expanded:Double,val k:Double)
    data class Regression(val slope:Double,val intercept:Double,val pearson:Double?,val rSquared:Double?,val residualRms:Double)
    private fun valid(v:Double)=v.isFinite()&&abs(v)<=1e100
    fun summarize(values:List<Double>):Summary{
        require(values.size in 1..MAX_COUNT&&values.all(::valid))
        var mean=0.0;var m2=0.0;var squares=0.0
        values.forEachIndexed{i,v->val delta=v-mean;mean+=delta/(i+1);m2+=delta*(v-mean);squares+=v*v}
        val sorted=values.sorted()
        fun q(p:Double):Double{
            val index=p*(sorted.size-1);val lo=index.toInt();val fraction=index-lo
            return sorted[lo]+(sorted[minOf(lo+1,sorted.lastIndex)]-sorted[lo])*fraction
        }
        return Summary(values.size,sorted.first(),sorted.last(),mean,q(.5),q(.25),q(.75),if(values.size>1)sqrt(maxOf(0.0,m2)/(values.size-1))else null,sqrt(squares/values.size))
    }
    fun uncertainty(values:List<Double>,typeB:Double,k:Double=2.0):Uncertainty{
        require(valid(typeB)&&typeB>=0&&k.isFinite()&&k in 1.0..5.0)
        val s=summarize(values)
        val a=requireNotNull(s.sampleSd)/sqrt(s.n.toDouble())
        val combined=hypot(a,typeB)
        return Uncertainty(a,typeB,combined,k*combined,k)
    }
    fun regress(points:List<Pair<Double,Double>>):Regression{
        require(points.size in 2..MAX_COUNT&&points.all{valid(it.first)&&valid(it.second)})
        var mx=0.0;var my=0.0;var xx=0.0;var yy=0.0;var xy=0.0
        points.forEachIndexed{i,(x,y)->
            val dx=x-mx;val dy=y-my;mx+=dx/(i+1);my+=dy/(i+1)
            xx+=dx*(x-mx);yy+=dy*(y-my);xy+=dx*(y-my)
        }
        require(xx>0&&xx.isFinite())
        val slope=xy/xx;val intercept=my-slope*mx
        require(slope.isFinite()&&intercept.isFinite())
        val r=if(yy>0)(xy/sqrt(xx)/sqrt(yy)).coerceIn(-1.0,1.0)else null
        val rms=sqrt(points.sumOf{(x,y)->val e=(y-my)-slope*(x-mx);e*e}/points.size)
        require(rms.isFinite())
        return Regression(slope,intercept,r,r?.let{it*it},rms)
    }
}
