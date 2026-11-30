package com.pocketlab.domain

import kotlin.math.*

/** One-sided Jacobi SVD, real thin decomposition, bounded sweeps.
 * Works directly on columns of A rather than forming A^T A. */
object SpectralMath {
    data class Svd(val singularValues:DoubleArray,val u:List<DoubleArray>,val v:List<DoubleArray>,val converged:Boolean,val sweeps:Int,val relativeResidual:Double)
    fun svd(rows:List<List<Double>>,maxSweeps:Int=60,check:()->Unit={}):Svd{
        val m=rows.size;val n=rows.firstOrNull()?.size?:0
        require(m in 1..8192&&n in 1..512&&m>=n&&maxSweeps in 1..100&&m.toLong()*n<=1048576L&&m.toLong()*n*n<=300000000L)
        require(rows.all{it.size==n&&it.all{v->v.isFinite()&&abs(v)<=1e100}})
        val scale=rows.maxOf{r->r.maxOf{abs(it)}}.let{if(it==0.0)1.0 else it}
        val a=Array(n){j->DoubleArray(m){i->rows[i][j]/scale}}
        val v=Array(n){j->DoubleArray(n){i->if(i==j)1.0 else 0.0}}
        fun dot(x:DoubleArray,y:DoubleArray):Double{
            var s=0.0;var c=0.0
            for(i in x.indices){val w=x[i]*y[i]-c;val t=s+w;c=(t-s)-w;s=t}
            return s
        }
        fun rotate(x:DoubleArray,y:DoubleArray,c:Double,s:Double){
            for(i in x.indices){val l=x[i];val r=y[i];x[i]=c*l-s*r;y[i]=s*l+c*r}
        }
        var done=false;var sweeps=0
        val sweepBudget=minOf(maxSweeps,(300000000L/(m.toLong()*n*n)).toInt().coerceAtLeast(1))
        for(k in 0 until sweepBudget){
            check();var changed=false
            for(p in 0 until n)for(q in p+1 until n){
                if(q%16==0)check()
                val aa=dot(a[p],a[p]);val bb=dot(a[q],a[q]);val ab=dot(a[p],a[q])
                if(aa==0.0||bb==0.0||abs(ab)<=1e-13*sqrt(aa)*sqrt(bb))continue
                val tau=(bb-aa)/(2*ab)
                val t=if(tau>=0)1/(tau+hypot(1.0,tau))else -1/(-tau+hypot(1.0,tau))
                if(t==0.0)continue
                val c=1/sqrt(1+t*t);val s=c*t
                rotate(a[p],a[q],c,s);rotate(v[p],v[q],c,s);changed=true
            }
            sweeps=k+1
            if(!changed){done=true;break}
        }
        val norms=DoubleArray(n){j->a[j].fold(0.0){s,x->hypot(s,x)}}
        val order=norms.indices.sortedByDescending{norms[it]}
        val sigma=DoubleArray(n){norms[order[it]]*scale}
        val u=order.map{j->if(norms[j]==0.0)DoubleArray(m)else DoubleArray(m){i->a[j][i]/norms[j]}}
        // Complete an orthonormal thin U for exact zero singular values.
        for(j in 0 until n)if(sigma[j]==0.0){
            for(i in 0 until m){
                val w=DoubleArray(m){if(it==i)1.0 else 0.0}
                repeat(2){for(p in 0 until j){val d=dot(w,u[p]);for(k in w.indices)w[k]-=d*u[p][k]}}
                val norm=sqrt(dot(w,w))
                if(norm>1e-8){for(k in w.indices)u[j][k]=w[k]/norm;break}
            }
        }
        val vv=order.map{v[it].copyOf()}
        var error=0.0;var norm=0.0
        for(i in 0 until m)for(j in 0 until n){
            var value=0.0
            for(k in 0 until n)value+=u[k][i]*(sigma[k]/scale)*vv[k][j]
            val original=rows[i][j]/scale
            error=hypot(error,value-original);norm=hypot(norm,original)
        }
        return Svd(sigma,u,vv,done,sweeps,if(norm==0.0)0.0 else error/norm)
    }

    /** Closed-form eigenvalues for a bounded complex 2x2 matrix; eigenvectors
     * are normalized and residual-checked. A defective matrix need not have two independent vectors. */
    data class Eigenpair(val value:ComplexValue,val vector:List<ComplexValue>,val residual:Double)
    fun eigen2(a:ComplexValue,b:ComplexValue,c:ComplexValue,d:ComplexValue):List<Eigenpair>{
        fun mag(z:ComplexValue)=hypot(z.re,z.im)
        val scale=listOf(a,b,c,d).maxOf{mag(it)}.let{if(it==0.0)1.0 else it}
        require(scale.isFinite()&&scale<=1e100)
        val k=ComplexValue(scale);val aa=a/k;val bb=b/k;val cc=c/k;val dd=d/k
        val roots=ComplexTools.quadratic(ComplexValue(1.0),-(aa+dd),aa*dd-bb*cc)
        return listOf(roots.first,roots.second).mapIndexed{i,l->
            val p=listOf(bb,l-aa);val q=listOf(l-dd,cc)
            fun norm(v:List<ComplexValue>)=hypot(mag(v[0]),mag(v[1]))
            val chosen=if(norm(p)>=norm(q))p else q
            val n=norm(chosen)
            val vector=if(n==0.0)List(2){j->ComplexValue(if(i==j)1.0 else 0.0)}else chosen.map{it/ComplexValue(n)}
            val residual=hypot(mag(aa*vector[0]+bb*vector[1]-l*vector[0]),mag(cc*vector[0]+dd*vector[1]-l*vector[1]))
            Eigenpair(l*k,vector,residual)
        }
    }
}

/** Distinct real linear factors: (a*x+b)/((x-r)*(x-s)).
 * Returns residues for the two simple poles; excludes coincident poles. */
object PartialFractions {
    data class Result(val first:Double,val second:Double)
    fun twoPoles(a:Double,b:Double,r:Double,s:Double):Result{
        require(listOf(a,b,r,s).all{it.isFinite()&&abs(it)<=1e50})
        require(abs(r-s)>1e-12*max(1.0,max(abs(r),abs(s)))){"coincident or ill-conditioned poles"}
        val p=(a*r+b)/(r-s);val q=(a*s+b)/(s-r)
        require(p.isFinite()&&q.isFinite())
        return Result(p,q)
    }
}
