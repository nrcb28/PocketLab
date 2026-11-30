package com.pocketlab.domain

import kotlin.math.*

/** One-sided Jacobi SVD. Returns thin U,V only for nonzero singular values. */
object SingularValues{
    data class Component(val sigma:Double,val left:List<Double>?,val right:List<Double>)
    data class Result(val components:List<Component>,val converged:Boolean,val relativeResidual:Double,val sweeps:Int)
    fun decompose(rows:List<List<Double>>):Result{
        val m=rows.size;val n=rows.firstOrNull()?.size?:0
        require(m in 1..16&&n in 1..16&&m>=n&&rows.all{it.size==n&&it.all{v->v.isFinite()&&abs(v)<=1e12}})
        val scale=rows.maxOf{it.maxOf{v->abs(v)}}.let{if(it==0.0)1.0 else it}
        val a=DoubleArray(m*n){rows[it/n][it%n]/scale}
        val v=DoubleArray(n*n){if(it/n==it%n)1.0 else 0.0}
        var sweeps=0;var done=false
        while(sweeps<80){
            var changed=false
            for(p in 0 until n)for(q in p+1 until n){
                var aa=0.0;var bb=0.0;var ab=0.0
                for(i in 0 until m){val x=a[i*n+p];val y=a[i*n+q];aa+=x*x;bb+=y*y;ab+=x*y}
                if(aa<=1e-28||bb<=1e-28||abs(ab)<=1e-13*sqrt(aa)*sqrt(bb))continue
                val theta=.5*atan2(2*ab,bb-aa);val c=cos(theta);val s=sin(theta)
                for(i in 0 until m){val x=a[i*n+p];val y=a[i*n+q];a[i*n+p]=c*x-s*y;a[i*n+q]=s*x+c*y}
                for(i in 0 until n){val x=v[i*n+p];val y=v[i*n+q];v[i*n+p]=c*x-s*y;v[i*n+q]=s*x+c*y}
                changed=true
            }
            sweeps++
            if(!changed){done=true;break}
        }
        val components=(0 until n).map{j->
            var norm=0.0;for(i in 0 until m)norm=hypot(norm,a[i*n+j])
            Component(norm*scale,if(norm<=1e-14)null else List(m){i->a[i*n+j]/norm},List(n){i->v[i*n+j]})
        }.sortedByDescending{it.sigma}
        var residual=0.0
        for(i in 0 until m)for(j in 0 until n){
            val reconstructed=components.sumOf{(it.left?.get(i)?:0.0)*(it.sigma/scale)*it.right[j]}
            residual=max(residual,abs(reconstructed-rows[i][j]/scale))
        }
        return Result(components,done&&residual<=1e-9,residual,sweeps)
    }
}
