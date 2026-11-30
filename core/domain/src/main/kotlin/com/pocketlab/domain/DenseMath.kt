package com.pocketlab.domain
import kotlin.math.*

/** Dense, bounded kernels. Flat arrays eliminate per-element boxing and reduce allocations. */
object DenseMath {
    data class LU(val lower:List<List<Double>>,val upper:List<List<Double>>,val permutation:List<Int>,val determinant:Double)
    fun lu(rows:List<List<Double>>):LU{
        val n=rows.size;require(n in 1..16&&rows.all{it.size==n&&it.all{v->v.isFinite()&&abs(v)<=1e12}})
        val a=DoubleArray(n*n){rows[it/n][it%n]}
        val p=IntArray(n){it};val scale=a.maxOf{abs(it)};require(scale>0)
        var sign=1.0
        for(k in 0 until n){
            var pivot=k;for(i in k+1 until n)if(abs(a[i*n+k])>abs(a[pivot*n+k]))pivot=i
            require(abs(a[pivot*n+k])>scale*1e-12){"singular or ill conditioned"}
            if(pivot!=k){for(j in 0 until n){val t=a[k*n+j];a[k*n+j]=a[pivot*n+j];a[pivot*n+j]=t};val t=p[k];p[k]=p[pivot];p[pivot]=t;sign=-sign}
            for(i in k+1 until n){val v=i*n+k;a[v]/=a[k*n+k];for(j in k+1 until n)a[i*n+j]-=a[v]*a[k*n+j]}
        }
        var det=sign;for(i in 0 until n)det*=a[i*n+i]
        require(det.isFinite()&&det!=0.0&&a.all{it.isFinite()})
        return LU(List(n){i->List(n){j->if(i==j)1.0 else if(i>j)a[i*n+j]else 0.0}},List(n){i->List(n){j->if(i<=j)a[i*n+j]else 0.0}},p.toList(),det)
    }
    data class QR(val coefficients:List<Double>,val residualRms:Double)
    /** Householder QR least squares; no normal equations. Reject rank deficiency. */
    fun leastSquares(rows:List<List<Double>>,target:List<Double>):QR{
        val m=rows.size;val n=rows.firstOrNull()?.size?:0
        require(m in 1..512&&n in 1..16&&m>=n&&target.size==m&&rows.all{it.size==n&&it.all{v->v.isFinite()&&abs(v)<=1e12}}&&target.all{it.isFinite()&&abs(it)<=1e12})
        val a=DoubleArray(m*n){rows[it/n][it%n]};val b=target.toDoubleArray()
        val scale=a.maxOf{abs(it)};require(scale>0)
        val v=DoubleArray(m)
        for(k in 0 until n){
            var norm=0.0;for(i in k until m)norm=hypot(norm,a[i*n+k])
            require(norm>scale*1e-12){"rank deficient"}
            val alpha=if(a[k*n+k]>=0)-norm else norm
            for(i in k until m)v[i]=a[i*n+k]
            v[k]-=alpha
            var vn=0.0;for(i in k until m)vn=hypot(vn,v[i])
            require(vn>0);for(i in k until m)v[i]/=vn
            for(j in k until n){var dot=0.0;for(i in k until m)dot+=v[i]*a[i*n+j];for(i in k until m)a[i*n+j]-=2*v[i]*dot}
            var dot=0.0;for(i in k until m)dot+=v[i]*b[i];for(i in k until m)b[i]-=2*v[i]*dot
        }
        val x=DoubleArray(n)
        for(i in n-1 downTo 0){var r=b[i];for(j in i+1 until n)r-=a[i*n+j]*x[j];x[i]=r/a[i*n+i]}
        var norm=0.0;for(i in n until m)norm=hypot(norm,b[i])
        require(x.all{it.isFinite()}&&norm.isFinite())
        return QR(x.toList(),norm/sqrt(m.toDouble()))
    }
    data class PolynomialFit(val center:Double,val scale:Double,val coefficients:List<Double>,val residualRms:Double)
    fun polynomialFit(points:List<Pair<Double,Double>>,degree:Int):PolynomialFit{
        require(points.size in 2..512&&degree in 0..8&&points.size>degree&&points.all{it.first.isFinite()&&it.second.isFinite()&&abs(it.first)<=1e12&&abs(it.second)<=1e12})
        val lo=points.minOf{it.first};val hi=points.maxOf{it.first};val center=lo+(hi-lo)/2
        val scale=max(abs(hi-center),abs(lo-center));require(scale>0||degree==0)
        val s=if(scale==0.0)1.0 else scale
        val matrix=points.map{(x,_)->val z=(x-center)/s;List(degree+1){k->z.pow(k)}}
        val qr=leastSquares(matrix,points.map{it.second})
        return PolynomialFit(center,s,qr.coefficients,qr.residualRms)
    }
}
