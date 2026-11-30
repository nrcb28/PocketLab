package com.pocketlab.domain

import kotlin.math.*

/** Two-phase primal simplex, max c*x subject to A*x<=b and x>=0. Bounded dense storage. */
object TwoPhaseSimplex {
    enum class Status { OPTIMAL, INFEASIBLE, UNBOUNDED, ITERATION_LIMIT, NUMERICAL_FAILURE }
    data class Result(val status:Status,val x:List<Double>,val objective:Double?,val iterations:Int,val maxViolation:Double?)
    private const val EPS=1e-10
    fun maximize(c:List<Double>,rows:List<List<Double>>):Result{
        val n=c.size;val m=rows.size
        require(n in 1..16&&m in 1..32&&c.all{it.isFinite()&&abs(it)<=1e9}&&rows.all{it.size==n+1&&it.all{v->v.isFinite()&&abs(v)<=1e9}})
        // Scale each row and objective to reduce magnitude differences.
        val normalized=rows.map{r->val scale=r.maxOf{abs(it)}.let{if(it==0.0)1.0 else it};r.map{it/scale}}
        val cs=c.maxOf{abs(it)}.let{if(it==0.0)1.0 else it}
        val w=n+2;val a=DoubleArray(Math.multiplyExact(m+2,w))
        val basic=IntArray(m){n+it};val nonbasic=IntArray(n+1){if(it==n)-1 else it}
        fun at(i:Int,j:Int)=a[i*w+j]
        fun set(i:Int,j:Int,v:Double){a[i*w+j]=v}
        for(i in 0 until m){for(j in 0 until n)set(i,j,normalized[i][j]);set(i,n,-1.0);set(i,n+1,normalized[i].last())}
        for(j in 0 until n)set(m,j,-c[j]/cs)
        set(m+1,n,1.0)
        var iterations=0
        fun pivot(r:Int,s:Int):Boolean{
            if(iterations>=3000)return false
            val v=at(r,s);if(!v.isFinite()||abs(v)<=EPS)return false
            val inv=1/v
            for(i in 0..m+1)if(i!=r)for(j in 0..n+1)if(j!=s)set(i,j,at(i,j)-at(r,j)*at(i,s)*inv)
            for(j in 0..n+1)if(j!=s)set(r,j,at(r,j)*inv)
            for(i in 0..m+1)if(i!=r)set(i,s,-at(i,s)*inv)
            set(r,s,inv)
            val tmp=basic[r];basic[r]=nonbasic[s];nonbasic[s]=tmp
            iterations++
            return a.all{it.isFinite()&&abs(it)<=1e100}
        }
        fun failure()=if(iterations>=3000)Status.ITERATION_LIMIT else Status.NUMERICAL_FAILURE
        fun phase(first:Boolean):Status{
            val objective=if(first)m+1 else m
            while(iterations<3000){
                val s=(0..n).filter{(first||nonbasic[it]!=-1)&&at(objective,it)<-EPS}.minByOrNull{nonbasic[it]}?:return Status.OPTIMAL
                var r=-1;var ratio=Double.POSITIVE_INFINITY
                for(i in 0 until m){
                    val k=at(i,s);if(k<=EPS)continue
                    val rhs=at(i,n+1);if(rhs < -1e-7)return Status.NUMERICAL_FAILURE
                    val candidate=max(0.0,rhs)/k
                    if(candidate<ratio-EPS||(abs(candidate-ratio)<=EPS&&(r<0||basic[i]<basic[r]))){r=i;ratio=candidate}
                }
                if(r<0)return Status.UNBOUNDED
                if(!pivot(r,s))return failure()
            }
            return Status.ITERATION_LIMIT
        }
        fun empty(status:Status)=Result(status,emptyList(),null,iterations,null)
        val r=(0 until m).minBy{at(it,n+1)}
        if(at(r,n+1)<-EPS){
            if(!pivot(r,n))return empty(failure())
            val s=phase(true)
            if(s==Status.UNBOUNDED)return empty(Status.NUMERICAL_FAILURE)
            if(s!=Status.OPTIMAL)return empty(s)
            if(at(m+1,n+1)<-EPS)return empty(Status.INFEASIBLE)
            if(abs(at(m+1,n+1))>EPS)return empty(Status.NUMERICAL_FAILURE)
            val artificial=basic.indexOf(-1)
            if(artificial>=0){
                val col=(0..n).filter{abs(at(artificial,it))>EPS&&nonbasic[it]!=-1}.minByOrNull{nonbasic[it]}
                if(col!=null&&!pivot(artificial,col))return empty(failure())
            }
        }
        val status=phase(false)
        if(status!=Status.OPTIMAL)return empty(status)
        val x=DoubleArray(n)
        for(i in 0 until m)if(basic[i] in 0 until n)x[basic[i]]=at(i,n+1).coerceAtLeast(0.0)
        val objective=x.indices.sumOf{c[it]*x[it]}
        val violation=normalized.maxOf{r0->max(0.0,x.indices.sumOf{r0[it]*x[it]}-r0.last())}
        if(!objective.isFinite()||!violation.isFinite()||violation>1e-7||x.any{!it.isFinite()})return empty(Status.NUMERICAL_FAILURE)
        // Verify objective against the scaled tableau as a second independent check.
        val predicted=at(m,n+1)*cs
        if(!predicted.isFinite()||abs(predicted-objective)>1e-7*max(1.0,abs(objective)))return empty(Status.NUMERICAL_FAILURE)
        return Result(Status.OPTIMAL,x.toList(),objective,iterations,violation)
    }
}
