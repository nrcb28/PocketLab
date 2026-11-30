package com.pocketlab.domain
import kotlin.math.*

/** Bounded special-function approximations for statistical tails. */
object StatisticalInference {
    private val coeff=doubleArrayOf(676.5203681218851,-1259.1392167224028,771.3234287776531,-176.6150291621406,12.507343278686905,-.13857109526572012,9.984369578019572e-6,1.5056327351493116e-7)
    private fun logGamma(x:Double):Double{
        require(x>0&&x.isFinite())
        if(x<.5)return ln(PI)-ln(sin(PI*x))-logGamma(1-x)
        val z=x-1;var sum=.99999999999980993
        for(i in coeff.indices)sum+=coeff[i]/(z+i+1)
        val t=z+7.5
        return .5*ln(2*PI)+(z+.5)*ln(t)-t+ln(sum)
    }
    private const val TINY=1e-300
    private fun guard(x:Double)=if(abs(x)<TINY)if(x<0)-TINY else TINY else x
    private fun betaFraction(a:Double,b:Double,x:Double):Double{
        val qab=a+b;val qap=a+1;val qam=a-1
        var c=1.0;var d=1/guard(1-qab*x/qap);var h=d
        for(i in 1..10000){
            val m=i.toDouble();val m2=2*m
            var aa=m*(b-m)*x/((qam+m2)*(a+m2))
            d=1/guard(1+aa*d);c=guard(1+aa/c);h*=d*c
            aa=-(a+m)*(qab+m)*x/((a+m2)*(qap+m2))
            d=1/guard(1+aa*d);c=guard(1+aa/c);val delta=d*c;h*=delta
            require(h.isFinite())
            if(abs(delta-1)<3e-14)return h
        }
        throw IllegalArgumentException("beta did not converge")
    }
    private fun beta(x:Double,a:Double,b:Double):Double{
        require(x in 0.0..1.0&&a>0&&b>0)
        if(x==0.0||x==1.0)return x
        val factor=exp(logGamma(a+b)-logGamma(a)-logGamma(b)+a*ln(x)+b*ln1p(-x))
        val result=if(x<(a+1)/(a+b+2))factor*betaFraction(a,b,x)/a else 1-factor*betaFraction(b,a,1-x)/b
        require(result.isFinite());return result.coerceIn(0.0,1.0)
    }
    private fun gammaQ(a:Double,x:Double):Double{
        require(a>0&&x>=0&&x.isFinite())
        if(x==0.0)return 1.0
        val factor=exp(a*ln(x)-x-logGamma(a))
        if(x<a+1){
            var term=1/a;var sum=term
            for(i in 1..10000){term*=x/(a+i);sum+=term;if(abs(term)<=abs(sum)*3e-14)return (1-factor*sum).coerceIn(0.0,1.0)}
        }else{
            var b=x+1-a;var c=1/TINY;var d=1/guard(b);var h=d
            for(i in 1..10000){
                val an=-i.toDouble()*(i-a);b+=2;d=1/guard(an*d+b);c=guard(b+an/c);val delta=d*c;h*=delta
                require(h.isFinite())
                if(abs(delta-1)<3e-14)return (factor*h).coerceIn(0.0,1.0)
            }
        }
        throw IllegalArgumentException("gamma did not converge")
    }
    fun studentTwoSided(t:Double,df:Double):Double{
        require(t.isFinite()&&df in 1.0..10000.0)
        val r=abs(t)/sqrt(df);val x=if(r>1e150)0.0 else 1/(1+r*r)
        return beta(x,df/2,.5)
    }
    fun fTail(f:Double,df1:Int,df2:Int):Double {
        require(f.isFinite()&&f>=0&&df1 in 1..10000&&df2 in 1..10000)
        val x=1.0/(1.0+f*(df1.toDouble()/df2))
        return beta(x,df2/2.0,df1/2.0)
    }
    fun chiSquareTail(x:Double,df:Int):Double{
        require(x.isFinite()&&x>=0&&df in 1..10000)
        return gammaQ(df/2.0,x/2)
    }
    data class Test(val statistic:Double,val df:Double,val pValue:Double)
    private data class Summary(val n:Int,val mean:Double,val variance:Double)
    private fun summary(xs:List<Double>):Summary{
        require(xs.size in 2..10000&&xs.all{it.isFinite()&&abs(it)<=1e100})
        var mean=0.0;var m2=0.0
        for(i in xs.indices){val x=xs[i];val delta=x-mean;mean+=delta/(i+1);m2+=delta*(x-mean)}
        require(m2.isFinite()&&m2>=0)
        return Summary(xs.size,mean,m2/(xs.size-1))
    }
    fun oneSample(xs:List<Double>,nullMean:Double):Test{
        require(nullMean.isFinite()&&abs(nullMean)<=1e100)
        val s=summary(xs);require(s.variance>0)
        val t=(s.mean-nullMean)/sqrt(s.variance/s.n);require(t.isFinite())
        return Test(t,(s.n-1).toDouble(),studentTwoSided(t,(s.n-1).toDouble()))
    }
    fun welch(xs:List<Double>,ys:List<Double>):Test{
        val a=summary(xs);val b=summary(ys);val u=a.variance/a.n;val v=b.variance/b.n
        val scale=max(u,v);require(scale>0&&scale.isFinite())
        val p=u/scale;val q=v/scale
        val df=(p+q)*(p+q)/(p*p/(a.n-1)+q*q/(b.n-1))
        require(df in 1.0..10000.0)
        val t=(a.mean-b.mean)/(sqrt(scale)*sqrt(p+q));require(t.isFinite())
        return Test(t,df,studentTwoSided(t,df))
    }
    fun chiGoodness(observed:List<Double>,expected:List<Double>):Test{
        require(observed.size in 2..100&&expected.size==observed.size&&observed.all{it.isFinite()&&it>=0&&it<=1e12}&&expected.all{it.isFinite()&&it>=5&&it<=1e12})
        val a=observed.sum();val b=expected.sum();require(abs(a-b)<=1e-8*max(1.0,b))
        val x=observed.indices.sumOf{val d=observed[it]-expected[it];d*d/expected[it]}
        val df=observed.size-1
        return Test(x,df.toDouble(),chiSquareTail(x,df))
    }
}
