package com.pocketlab.domain

import kotlin.math.*

/** Primal simplex for max c*x, Ax<=b, x>=0, b>=0. Bland tie breaking. */
object Simplex {
    enum class Status { OPTIMAL, UNBOUNDED, ITERATION_LIMIT, NUMERICAL_FAILURE }
    data class Result(val status:Status,val x:List<Double>,val objective:Double,val iterations:Int)
    fun maximize(c:List<Double>,rows:List<List<Double>>):Result{
        val n=c.size;val m=rows.size
        require(n in 1..16&&m in 1..32&&c.all{it.isFinite()&&abs(it)<=1e9}&&rows.all{it.size==n+1&&it.all{v->v.isFinite()&&abs(v)<=1e9}&&it.last()>=0})
        val w=n+m+1;val a=DoubleArray(Math.multiplyExact(m+1,w))
        val basis=IntArray(m){n+it}
        for(i in 0 until m){for(j in 0 until n)a[i*w+j]=rows[i][j];a[i*w+n+i]=1.0;a[i*w+w-1]=rows[i].last()}
        for(j in 0 until n)a[m*w+j]=-c[j]
        fun finish(status:Status,k:Int):Result{
            val x=DoubleArray(n)
            for(i in 0 until m)if(basis[i]<n)x[basis[i]]=a[i*w+w-1].coerceAtLeast(0.0)
            val objective=x.indices.sumOf{c[it]*x[it]}
            val valid=x.all{it.isFinite()}&&objective.isFinite()&&rows.all{r->x.indices.sumOf{r[it]*x[it]}<=r.last()+1e-7*max(1.0,abs(r.last()))}
            return Result(if(valid)status else Status.NUMERICAL_FAILURE,x.toList(),objective,k)
        }
        for(k in 0 until 2000){
            val enter=(0 until w-1).firstOrNull{a[m*w+it]<-1e-10}?:return finish(Status.OPTIMAL,k)
            var leave=-1;var ratio=Double.POSITIVE_INFINITY
            for(i in 0 until m){val p=a[i*w+enter];if(p<=1e-12)continue
                val r=a[i*w+w-1]/p
                if(r<ratio-1e-10||(abs(r-ratio)<=1e-10&&(leave<0||basis[i]<basis[leave]))){leave=i;ratio=r}
            }
            if(leave<0)return finish(Status.UNBOUNDED,k)
            val p=a[leave*w+enter]
            for(j in 0 until w)a[leave*w+j]/=p
            for(i in 0..m)if(i!=leave){val f=a[i*w+enter];for(j in 0 until w)a[i*w+j]-=f*a[leave*w+j]}
            if(a.any{!it.isFinite()||abs(it)>1e100})return finish(Status.NUMERICAL_FAILURE,k)
            basis[leave]=enter
        }
        return finish(Status.ITERATION_LIMIT,2000)
    }
}

object StatisticalMath{
    data class Test(val statistic:Double,val pValue:Double)
    // Abramowitz-Stegun style approximation; absolute error about 8e-8 for normal CDF.
    fun normalCdf(x:Double):Double{
        require(x.isFinite())
        if(x==0.0)return .5
        val z=abs(x);val t=1/(1+.2316419*z)
        val tail=exp(-z*z/2)/sqrt(2*PI)*t*(.319381530+t*(-.356563782+t*(1.781477937+t*(-1.821255978+t*1.330274429))))
        return (if(x<0)tail else 1-tail).coerceIn(0.0,1.0)
    }
    fun zTest(mean:Double,nullMean:Double,sigma:Double,n:Int):Test{
        require(listOf(mean,nullMean,sigma).all{it.isFinite()&&abs(it)<=1e100}&&sigma>0&&n in 1..1000000)
        val z=(mean-nullMean)/sigma*sqrt(n.toDouble());require(z.isFinite())
        return Test(z,(2*normalCdf(-abs(z))).coerceIn(0.0,1.0))
    }
    fun binomialPmf(n:Int,k:Int,p:Double):Double{
        require(n in 0..10000&&k in 0..n&&p in 0.0..1.0)
        if(p==0.0)return if(k==0)1.0 else 0.0
        if(p==1.0)return if(k==n)1.0 else 0.0
        val r=min(k,n-k);var logChoose=0.0
        for(i in 1..r)logChoose+=ln((n-r+i).toDouble()/i)
        return exp(logChoose+k*ln(p)+(n-k)*ln1p(-p)).coerceIn(0.0,1.0)
    }
    fun poissonPmf(lambda:Double,k:Int):Double{
        require(lambda.isFinite()&&lambda in 0.0..10000.0&&k in 0..10000)
        if(lambda==0.0)return if(k==0)1.0 else 0.0
        var logFactorial=0.0;for(i in 2..k)logFactorial+=ln(i.toDouble())
        return exp(-lambda+k*ln(lambda)-logFactorial).coerceIn(0.0,1.0)
    }
    /** Two-sided sign test, ties removed. Uses exact binomial p=0.5 in floating point. */
    fun signTest(positive:Int,negative:Int):Test{
        require(positive in 0..10000&&negative in 0..10000)
        val n=positive+negative;require(n in 1..10000)
        val k=min(positive,negative)
        if(k==n/2)return Test(k.toDouble(),1.0)
        // Sum from largest mass down; avoids underflow of 2^-n at the start.
        var term=binomialPmf(n,k,.5);var sum=term
        for(i in k downTo 1){term*=i.toDouble()/(n-i+1);sum+=term}
        return Test(k.toDouble(),(2*sum).coerceIn(0.0,1.0))
    }
}

object RationalFactors{
    private val zero=SymbolicPolynomial.Q.ZERO
    private val one=SymbolicPolynomial.Q.ONE
    data class Factorization(val roots:List<SymbolicPolynomial.Q>,val remaining:SymbolicPolynomial.P,val complete:Boolean)
    /** Bounded rational-root search for integer coefficients, no claim of irreducibility. */
    fun factor(p:SymbolicPolynomial.P):Factorization{
        require(p.coefficients.any{it!=zero})
        require(p.coefficients.all{it.d==java.math.BigInteger.ONE&&it.n.abs()<=java.math.BigInteger.valueOf(1000000)})
        var rest=p;val roots=mutableListOf<SymbolicPolynomial.Q>()
        fun remove(r:SymbolicPolynomial.Q){val d=rest.divide(SymbolicPolynomial.P.of(listOf(-r,one)));require(d.remainder.coefficients.all{it==zero});rest=d.quotient;roots.add(r)}
        while(rest.coefficients.size>1&&rest.coefficients[0]==zero)remove(zero)
        fun divisors(n:Long):List<Long>{require(n>0);val out=mutableListOf<Long>();var i=1L;while(i<=n/i){if(n%i==0L){out.add(i);if(i!=n/i)out.add(n/i)};i++};return out}
        if(rest.coefficients.size>1){
            val first=rest.coefficients.first().n.abs().longValueExact();val last=rest.coefficients.last().n.abs().longValueExact()
            val candidates=linkedSetOf<SymbolicPolynomial.Q>()
            for(a in divisors(first))for(b in divisors(last)){
                if(candidates.size>=8192)break
                candidates.add(SymbolicPolynomial.Q.of(a,b));candidates.add(SymbolicPolynomial.Q.of(-a,b))
            }
            for(r in candidates)while(rest.coefficients.size>1&&rest.value(r)==zero)remove(r)
        }
        return Factorization(roots,rest,rest.coefficients.size==1)
    }
    fun gcd(a:SymbolicPolynomial.P,b:SymbolicPolynomial.P):SymbolicPolynomial.P{
        var x=a;var y=b;var k=0
        while(y.coefficients.any{it!=zero}){require(k++<=33);val r=x.divide(y).remainder;x=y;y=r}
        require(x.coefficients.any{it!=zero})
        val lead=x.coefficients.last();return SymbolicPolynomial.P.of(x.coefficients.map{it/lead})
    }
    fun simplify(a:SymbolicPolynomial.P,b:SymbolicPolynomial.P):Pair<SymbolicPolynomial.P,SymbolicPolynomial.P>{
        require(b.coefficients.any{it!=zero});val g=gcd(a,b)
        val x=a.divide(g).quotient;val y=b.divide(g).quotient;val lead=y.coefficients.last()
        return SymbolicPolynomial.P.of(x.coefficients.map{it/lead}) to SymbolicPolynomial.P.of(y.coefficients.map{it/lead})
    }
}
