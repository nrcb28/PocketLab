package com.pocketlab.domain
import kotlin.math.*

/** Bounded flat-array kernels; no dense expansion of sparse matrices. */
object LargeLinearMath {
    const val MAX_ELEMENTS=4194304
    fun size(m:Int,n:Int):Int{
        require(m in 1..8192&&n in 1..8192&&m.toLong()*n<=MAX_ELEMENTS)
        return m*n
    }
    fun multiply(a:DoubleArray,b:DoubleArray,m:Int,k:Int,n:Int,check:()->Unit={}):DoubleArray{
        require(a.size==size(m,k)&&b.size==size(k,n))
        val outputSize=size(m,n)
        require(m.toLong()*k*n<=300000000L&&a.all{it.isFinite()&&abs(it)<=1e100}&&b.all{it.isFinite()&&abs(it)<=1e100})
        val out=DoubleArray(outputSize)
        for(i in 0 until m){
            check()
            for(p in 0 until k){val v=a[i*k+p];for(j in 0 until n)out[i*n+j]+=v*b[p*n+j]}
        }
        require(out.all{it.isFinite()});return out
    }
    data class PseudoInverse(val rows:Int,val cols:Int,val values:DoubleArray,val rank:Int,val condition:Double)
    fun pinv(rows:List<List<Double>>,tol:Double=1e-12,check:()->Unit={}):PseudoInverse{
        val m=rows.size;val n=rows.firstOrNull()?.size?:0
        require(m>=1&&n>=1&&rows.all{it.size==n}&&tol in 1e-15..0.1)
        if(m<n){
            val t=pinv(List(n){j->List(m){i->rows[i][j]}},tol,check)
            return PseudoInverse(n,m,DoubleArray(n*m){i->t.values[(i%m)*n+i/m]},t.rank,t.condition)
        }
        val s=SpectralMath.svd(rows,check=check)
        require(s.converged&&s.relativeResidual<=1e-8){"SVD did not converge"}
        val cutoff=s.singularValues[0]*tol
        val rank=s.singularValues.count{it>cutoff}
        val out=DoubleArray(size(n,m))
        for(i in 0 until n){check();for(j in 0 until m){
            var v=0.0;for(k in 0 until rank)v+=s.v[k][i]*s.u[k][j]/s.singularValues[k]
            require(v.isFinite());out[i*m+j]=v
        }}
        return PseudoInverse(n,m,out,rank,if(rank<n)Double.POSITIVE_INFINITY else s.singularValues[0]/s.singularValues[n-1])
    }
    data class PCA(val mean:DoubleArray,val variance:DoubleArray,val components:List<DoubleArray>)
    fun pca(rows:List<List<Double>>,check:()->Unit={}):PCA{
        val m=rows.size;val n=rows.firstOrNull()?.size?:0
        require(m>=2&&m>=n&&n>0&&m.toLong()*n<=1048576&&rows.all{it.size==n&&it.all{v->v.isFinite()&&abs(v)<=1e100}})
        val mean=DoubleArray(n){j->rows.sumOf{it[j]/m}}
        val s=SpectralMath.svd(List(m){i->List(n){j->rows[i][j]-mean[j]}},check=check)
        require(s.converged&&s.relativeResidual<=1e-8)
        return PCA(mean,DoubleArray(n){s.singularValues[it].pow(2)/(m-1)},s.v)
    }
    fun cholesky(a:DoubleArray,n:Int,check:()->Unit={}):DoubleArray{
        require(n in 1..1024&&a.size==size(n,n)&&a.all{it.isFinite()&&abs(it)<=1e100})
        val scale=a.maxOf{abs(it)};require(scale>0)
        val l=DoubleArray(a.size)
        for(i in 0 until n){
            check()
            for(j in 0..i){
                require(abs(a[i*n+j]-a[j*n+i])<=1e-12*scale){"not symmetric"}
                var v=a[i*n+j]/scale
                for(k in 0 until j)v-=l[i*n+k]*l[j*n+k]
                l[i*n+j]=if(i==j){require(v>0){"not positive definite"};sqrt(v)}else v/l[j*n+j]
            }
        }
        val root=sqrt(scale);for(i in l.indices)l[i]*=root
        require(l.all{it.isFinite()});return l
    }
    enum class Method{CG,JACOBI,GAUSS_SEIDEL}
    data class Solution(val values:DoubleArray,val residual:Double,val iterations:Int,val converged:Boolean)
    fun iterative(a:SparseMatrix,b:DoubleArray,method:Method,tol:Double=1e-9,limit:Int=2000,check:()->Unit={}):Solution{
        require(a.rows==a.cols&&b.size==a.rows&&b.all{it.isFinite()&&abs(it)<=1e100})
        require(tol in 1e-14..0.1&&limit in 1..10000&&a.nonzeros.toLong()*limit<=300000000L&&a.rows.toLong()*limit<=300000000L)
        val n=a.rows;val x=DoubleArray(n);val diag=a.diagonal()
        require(diag.all{it.isFinite()&&it!=0.0})
        fun norm(v:DoubleArray)=v.fold(0.0){s,w->hypot(s,w)}
        val target=tol*max(1e-300,norm(b))
        fun residual():Double=norm(a.multiply(x,check).also{for(i in it.indices)it[i]-=b[i]})
        if(norm(b)==0.0)return Solution(x,0.0,0,true)
        if(method==Method.CG){
            require(diag.all{it>0})
            val r=b.copyOf();val p=r.copyOf()
            fun dot(u:DoubleArray,v:DoubleArray)=u.indices.sumOf{u[it]*v[it]}
            var rr=dot(r,r);require(rr.isFinite()&&rr>0)
            for(k in 1..limit){
                check();val ap=a.multiply(p,check);val den=dot(p,ap);require(den.isFinite()&&den>0){"nonpositive curvature"}
                val alpha=rr/den
                for(i in 0 until n){x[i]+=alpha*p[i];r[i]-=alpha*ap[i]}
                require(x.all{it.isFinite()}&&r.all{it.isFinite()})
                val next=dot(r,r);require(next.isFinite())
                if(sqrt(next)<=target||k==limit){val e=residual();return Solution(x,e,k,e<=target)}
                for(i in 0 until n)p[i]=r[i]+next/rr*p[i]
                rr=next
            }
        }else{
            // CSR entries are grouped once, not rebuilt each iteration.
            val entries=a.entries();val offsets=IntArray(n+1);for(e in entries)offsets[e.row+1]++
            for(i in 1..n)offsets[i]+=offsets[i-1]
            val previous=DoubleArray(n)
            for(k in 1..limit){
                check();x.copyInto(previous)
                for(i in 0 until n){
                    var v=b[i]
                    for(j in offsets[i] until offsets[i+1]){val e=entries[j];if(e.col!=i)v-=e.value*(if(method==Method.JACOBI)previous[e.col]else x[e.col])}
                    x[i]=v/diag[i];require(x[i].isFinite())
                }
                val e=residual();if(e<=target||k==limit)return Solution(x,e,k,e<=target)
            }
        }
        error("iteration limit")
    }
    fun tridiagonal(n:Int,diagonal:Double,off:Double):SparseMatrix{
        require(n in 1..200000&&diagonal.isFinite()&&off.isFinite())
        return SparseMatrix.fromEntries(n,n,buildList{
            for(i in 0 until n){add(SparseMatrix.Entry(i,i,diagonal));if(i>0)add(SparseMatrix.Entry(i,i-1,off));if(i+1<n)add(SparseMatrix.Entry(i,i+1,off))}
        })
    }
}
