package com.pocketlab.domain

import kotlin.math.*

/** Closed intervals of binary64 values. Basic operations enclose exact real arithmetic
 * on represented endpoints by rounding outward. Reject unbounded/undefined results.
 */
data class RealInterval(val lo:Double,val hi:Double){
    init { require(lo.isFinite()&&hi.isFinite()&&lo<=hi) }
    companion object {
        fun point(x:Double)=RealInterval(x,x)
        private fun outward(a:Double,b:Double):RealInterval {
            require(a.isFinite()&&b.isFinite())
            return RealInterval(Math.nextDown(a),Math.nextUp(b))
        }
        fun measurement(value:Double,radius:Double):RealInterval {
            require(radius.isFinite()&&radius>=0.0)
            return if(radius==0.0)point(value) else outward(value-radius,value+radius)
        }
    }
    operator fun plus(b:RealInterval)=outward(lo+b.lo,hi+b.hi)
    operator fun minus(b:RealInterval)=outward(lo-b.hi,hi-b.lo)
    operator fun times(b:RealInterval):RealInterval {
        val p=doubleArrayOf(lo*b.lo,lo*b.hi,hi*b.lo,hi*b.hi)
        require(p.all{it.isFinite()})
        return outward(p.min(),p.max())
    }
    operator fun div(b:RealInterval):RealInterval {
        require(b.lo>0.0||b.hi<0.0){"denominator includes zero"}
        return this*outward(1.0/b.hi,1.0/b.lo)
    }
    fun square():RealInterval {
        val top=max(lo*lo,hi*hi)
        require(top.isFinite())
        val bottom=if(lo<=0&&hi>=0)0.0 else min(lo*lo,hi*hi)
        return RealInterval(max(0.0,Math.nextDown(bottom)),Math.nextUp(top))
    }
    fun sqrt():RealInterval {
        require(lo>=0)
        return RealInterval(max(0.0,Math.nextDown(kotlin.math.sqrt(lo))),Math.nextUp(kotlin.math.sqrt(hi)))
    }
    fun contains(x:Double)=x in lo..hi
    fun width():Double=(hi-lo).also{require(it.isFinite())}
}

/** Classical one-way ANOVA and multiple linear regression (intercept, centered/scaled QR).
 * Inference assumes independent errors and the usual normality/homoscedasticity conditions.
 */
object MultivariateStatistics {
    data class Anova(val between:Double,val within:Double,val dfBetween:Int,val dfWithin:Int,val f:Double,val p:Double)
    fun anova(groups:List<List<Double>>):Anova {
        require(groups.size in 2..32&&groups.all{it.size in 2..512&&it.all{v->v.isFinite()&&abs(v)<=1e100}})
        val count=groups.sumOf{it.size};require(count<=10000)
        val means=groups.map{it.average()}
        val mean=groups.indices.sumOf{means[it]*groups[it].size}/count
        val between=groups.indices.sumOf{i->groups[i].size*(means[i]-mean).pow(2)}
        val within=groups.indices.sumOf{i->groups[i].sumOf{(it-means[i]).pow(2)}}
        require(within>0.0&&within.isFinite()&&between.isFinite()){"zero within-group variance"}
        val d1=groups.size-1;val d2=count-groups.size
        val f=(between/d1)/(within/d2)
        require(f.isFinite())
        return Anova(between,within,d1,d2,f,StatisticalInference.fTail(f,d1,d2))
    }
    data class Regression(val intercept:Double,val slopes:List<Double>,val residualRms:Double,val rSquared:Double?,val adjustedRSquared:Double?,val f:Double?,val p:Double?)
    fun regress(predictors:List<List<Double>>,target:List<Double>):Regression {
        val m=predictors.size;val n=predictors.firstOrNull()?.size?:0
        require(m in 3..512&&n in 1..15&&m>n+1&&target.size==m&&target.all{it.isFinite()&&abs(it)<=1e12})
        require(predictors.all{it.size==n&&it.all{v->v.isFinite()&&abs(v)<=1e12}})
        val means=List(n){j->predictors.sumOf{it[j]}/m}
        val scales=List(n){j->predictors.maxOf{abs(it[j]-means[j])}.also{require(it>0)}}
        val rows=predictors.map{row->listOf(1.0)+List(n){j->(row[j]-means[j])/scales[j]}}
        val fit=DenseMath.leastSquares(rows,target)
        val slopes=List(n){fit.coefficients[it+1]/scales[it]}
        val intercept=fit.coefficients[0]-slopes.indices.sumOf{slopes[it]*means[it]}
        require(intercept.isFinite()&&slopes.all{it.isFinite()})
        val mean=target.average()
        val sst=target.sumOf{(it-mean).pow(2)}
        val sse=fit.residualRms.pow(2)*m
        val r2=if(sst>0)1-sse/sst else null
        val df=m-n-1
        val f=if(sst>0&&sse>sst*1e-28)max(0.0,(sst-sse)/n)/(sse/df) else null
        return Regression(intercept,slopes,fit.residualRms,r2,r2?.let{1-(1-it)*(m-1)/df},f,f?.let{StatisticalInference.fTail(it,n,df)})
    }
}
