package com.pocketlab.domain

import kotlin.math.*

/** Bounded numerical methods. Error estimates are diagnostics, not rigorous interval bounds. */
object PrecisionMath {
    data class Quadrature(val value:Double,val estimatedError:Double,val evaluations:Int,val converged:Boolean)
    fun integrate(f:AdvancedMath.Expression,a:Double,b:Double,tolerance:Double=1e-8):Quadrature{
        require(a.isFinite()&&b.isFinite()&&abs(a)<=1e6&&abs(b)<=1e6&&tolerance in 1e-12..1e-2)
        if(a==b)return Quadrature(0.0,0.0,0,true)
        val left=min(a,b);val right=max(a,b)
        var calls=0
        fun value(x:Double):Double{require(calls<100000);calls++;return f.real(x)}
        fun simpson(l:Double,r:Double,fl:Double,fm:Double,fr:Double)=((r-l)*(fl+4*fm+fr)/6).also{require(it.isFinite())}
        data class Part(val area:Double,val error:Double,val ok:Boolean)
        fun recurse(l:Double,r:Double,fl:Double,fm:Double,fr:Double,whole:Double,eps:Double,depth:Int):Part{
            val m=l+(r-l)/2
            val lmid=l+(m-l)/2;val rmid=m+(r-m)/2
            if(calls>99996||lmid==l||rmid==r||lmid==m||rmid==m)return Part(whole,Double.POSITIVE_INFINITY,false)
            val u=value(lmid);val v=value(rmid)
            val first=simpson(l,m,fl,u,fm);val second=simpson(m,r,fm,v,fr)
            val delta=first+second-whole;val error=abs(delta)/15
            require(delta.isFinite())
            if(error<=eps)return Part(first+second+delta/15,error,true)
            if(depth==0)return Part(first+second,error,false)
            val x=recurse(l,m,fl,u,fm,first,eps/2,depth-1)
            val y=recurse(m,r,fm,v,fr,second,eps/2,depth-1)
            return Part(x.area+y.area,x.error+y.error,x.ok&&y.ok)
        }
        // Seed several panels to reduce aliasing; not a guarantee against undetected singularities.
        var total=0.0;var error=0.0;var converged=true
        for(i in 0 until 16){
            val l=left+(right-left)*i/16;val r=left+(right-left)*(i+1)/16
            if(calls>99990){return Quadrature(total*(if(a<=b)1 else -1),Double.POSITIVE_INFINITY,calls,false)}
            val fl=value(l);val fm=value(l+(r-l)/2);val fr=value(r)
            val part=recurse(l,r,fl,fm,fr,simpson(l,r,fl,fm,fr),tolerance/16,18)
            total+=part.area;error+=part.error;converged=converged&&part.ok
        }
        require(total.isFinite())
        return Quadrature(total*(if(a<=b)1 else -1),error,calls,converged&&error<=tolerance)
    }
    data class Root(val x:Double,val residual:Double)
    /** Finds sampled zeros and sign changes; tangencies or tightly spaced roots can be missed. */
    fun roots(f:AdvancedMath.Expression,a:Double,b:Double,segments:Int=1000):List<Root>{
        require(a.isFinite()&&b.isFinite()&&a<b&&abs(a)<=1e6&&abs(b)<=1e6&&segments in 16..4096)
        val out=mutableListOf<Root>()
        val step=(b-a)/segments
        fun add(x:Double){
            val residual=runCatching{abs(f.real(x))}.getOrNull()?:return
            if(residual<=1e-7&&out.none{abs(it.x-x)<=1e-8*max(1.0,abs(x))}&&out.size<128)out.add(Root(x,residual))
        }
        var previousX=a;var previous:Double?=null
        for(i in 0..segments){
            val x=if(i==segments)b else a+i*step
            val y=runCatching{f.real(x)}.getOrNull()
            if(y!=null){
                if(abs(y)<=1e-10)add(x)
                val p=previous
                if(p!=null&&p!=0.0&&y!=0.0&&p.sign!=y.sign)runCatching{AdvancedMath.root(f,previousX,x)}.getOrNull()?.let(::add)
            }
            previous=y;previousX=x
        }
        return out.sortedBy{it.x}
    }
    data class EigenResult(val values:List<MathLaboratory.Eigen>,val residual:Double,val converged:Boolean,val rotations:Int)
    /** Jacobi rotations for real symmetric matrices, with normalized residual. */
    fun eigenSymmetric(rows:List<List<Double>>):EigenResult{
        val n=rows.size
        require(n in 1..8&&rows.all{it.size==n&&it.all{v->v.isFinite()&&abs(v)<=1e12}})
        val scale=rows.maxOf{it.maxOf{v->abs(v)}}
        require(rows.indices.all{i->rows.indices.all{j->abs(rows[i][j]-rows[j][i])<=1e-12*max(1.0,scale)}})
        val divisor=if(scale==0.0)1.0 else scale
        val a=Array(n){i->DoubleArray(n){j->(rows[i][j]/2+rows[j][i]/2)/divisor}}
        val v=Array(n){i->DoubleArray(n){j->if(i==j)1.0 else 0.0}}
        var rotations=0;var done=false
        while(rotations<100*n*n){
            var p=0;var q=0;var largest=0.0
            for(i in 0 until n)for(j in i+1 until n)if(abs(a[i][j])>largest){largest=abs(a[i][j]);p=i;q=j}
            if(largest<=1e-13){done=true;break}
            val theta=.5*atan2(2*a[p][q],a[q][q]-a[p][p]);val c=cos(theta);val s=sin(theta)
            val app=a[p][p];val aqq=a[q][q];val apq=a[p][q]
            for(k in 0 until n)if(k!=p&&k!=q){
                val kp=a[k][p];val kq=a[k][q];a[k][p]=c*kp-s*kq;a[p][k]=a[k][p];a[k][q]=s*kp+c*kq;a[q][k]=a[k][q]
            }
            a[p][p]=c*c*app-2*s*c*apq+s*s*aqq;a[q][q]=s*s*app+2*s*c*apq+c*c*aqq;a[p][q]=0.0;a[q][p]=0.0
            for(k in 0 until n){val vp=v[k][p];val vq=v[k][q];v[k][p]=c*vp-s*vq;v[k][q]=s*vp+c*vq}
            rotations++
        }
        val values=(0 until n).map{j->MathLaboratory.Eigen(a[j][j]*divisor,List(n){i->v[i][j]})}.sortedByDescending{it.value}
        val residual=values.maxOf{e->(0 until n).maxOf{i->abs((0 until n).sumOf{j->rows[i][j]/divisor*e.vector[j]}-e.value/divisor*e.vector[i])}}
        return EigenResult(values,residual,done&&residual<=1e-9,rotations)
    }
}
