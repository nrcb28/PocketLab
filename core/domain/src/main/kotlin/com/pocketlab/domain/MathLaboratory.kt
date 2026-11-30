package com.pocketlab.domain
import kotlin.math.*
import kotlin.random.Random

object MathLaboratory{
    data class Point(val x:Double,val y:Double)
    fun ode(f:AdvancedMath.Expression,x0:Double,y0:Double,x1:Double,steps:Int):List<Point>{
        require(listOf(x0,y0,x1).all{it.isFinite()&&abs(it)<=1e6}&&steps in 1..2000)
        val h=(x1-x0)/steps;var x=x0;var y=y0
        val out=mutableListOf(Point(x,y))
        repeat(steps){
            val a=f.real(x,y);val b=f.real(x+h/2,y+h*a/2);val c=f.real(x+h/2,y+h*b/2);val d=f.real(x+h,y+h*c)
            y+=h*(a+2*b+2*c+d)/6;x=x0+h*(it+1);require(y.isFinite()&&abs(y)<=1e100);out.add(Point(x,y))
        };return out
    }
    fun surface(f:AdvancedMath.Expression,a:Double,b:Double,c:Double,d:Double,n:Int=25):List<List<Double?>>{
        require(listOf(a,b,c,d).all{it.isFinite()&&abs(it)<=1e4}&&a<b&&c<d&&n in 5..41)
        return List(n){j->List(n){i->runCatching{f.real(a+(b-a)*i/(n-1),c+(d-c)*j/(n-1))}.getOrNull()?.takeIf{it.isFinite()&&abs(it)<=1e8}}}
    }
    fun inverse(a:List<List<Double>>):List<List<Double>>{
        val n=a.size;require(n in 1..8&&a.all{it.size==n})
        val columns=List(n){j->NumericalAlgebra.solve(a.mapIndexed{i,row->row+if(i==j)1.0 else 0.0}).values}
        return List(n){i->List(n){j->columns[j][i]}}
    }
    data class Eigen(val value:Double,val vector:List<Double>)
    fun eigenSymmetric2(a:Double,b:Double,d:Double):List<Eigen>{
        require(listOf(a,b,d).all{it.isFinite()&&abs(it)<=1e12})
        if(b==0.0)return listOf(Eigen(a,listOf(1.0,0.0)),Eigen(d,listOf(0.0,1.0))).sortedByDescending{it.value}
        val m=(a+d)/2;val r=hypot((a-d)/2,b)
        return listOf(m+r,m-r).map{l->val x=b;val y=l-a;val n=hypot(x,y);Eigen(l,listOf(x/n,y/n))}
    }
    data class Spectrum(val k:Int,val re:Double,val im:Double){val magnitude:Double get()=hypot(re,im)}
    fun dft(values:List<Double>):List<Spectrum>{
        require(values.size in 2..512&&values.all{it.isFinite()&&abs(it)<=1e100})
        val n=values.size
        return List(n/2+1){k->var re=0.0;var im=0.0;values.forEachIndexed{i,v->val a=-2*PI*k*i/n;re+=v*cos(a);im+=v*sin(a)};Spectrum(k,re,im)}
    }
    fun laplace(f:AdvancedMath.Expression,s:Double,t:Double):AdvancedMath.Integral{
        require(s.isFinite()&&s>0&&t.isFinite()&&t in .001..10000.0)
        fun calc(n:Int):Double{val h=t/n;var sum=0.0;for(i in 0..n){val x=i*h;val y=f.real(x)*exp(-s*x);sum+=y*(if(i==0||i==n)1 else if(i%2==0)2 else 4)};return (sum*h/3).also{require(it.isFinite())}}
        val a=calc(512);val b=calc(1024);return AdvancedMath.Integral(b,abs(b-a)/15)
    }
    data class Constraint(val a:Double,val b:Double,val c:Double)
    /** Enumerate vertices inside an explicit bounded box; no claim about the unbounded problem. */
    fun linearMax(p:Double,q:Double,box:Double,constraints:List<Constraint>):Point?{
        require(listOf(p,q,box).all{it.isFinite()&&abs(it)<=1e6}&&box>0&&constraints.size<=30&&constraints.all{listOf(it.a,it.b,it.c).all{v->v.isFinite()&&abs(v)<=1e6}})
        val rows=constraints+listOf(Constraint(-1.0,0.0,0.0),Constraint(0.0,-1.0,0.0),Constraint(1.0,0.0,box),Constraint(0.0,1.0,box))
        var best:Point?=null
        for(i in rows.indices)for(j in i+1 until rows.size){val a=rows[i];val b=rows[j];val det=a.a*b.b-a.b*b.a
            if(abs(det)<1e-12)continue
            val x=(a.c*b.b-a.b*b.c)/det;val y=(a.a*b.c-a.c*b.a)/det
            if(x.isFinite()&&y.isFinite()&&rows.all{it.a*x+it.b*y<=it.c+1e-8*max(1.0,abs(it.c))}&&(best==null||p*x+q*y>p*best.x+q*best.y))best=Point(x,y)
        };return best
    }
    fun truth(variables:Int,mask:Int):List<Pair<String,Boolean>>{
        require(variables in 1..4&&mask in 0 until (1 shl (1 shl variables)))
        return List(1 shl variables){i->i.toString(2).padStart(variables,'0') to ((mask ushr i) and 1==1)}
    }
    fun base(value:String,from:Int,to:Int):String{
        require(value.length in 1..128&&from in listOf(2,8,10,16)&&to in listOf(2,8,10,16))
        return value.toBigInteger(from).toString(to).uppercase(java.util.Locale.ROOT)
    }
    data class MonteCarlo(val estimate:Double,val standardError:Double,val n:Int)
    fun monteCarloPi(n:Int,seed:Int):MonteCarlo{
        require(n in 100..200000);val rng=Random(seed);var hits=0
        repeat(n){val x=rng.nextDouble();val y=rng.nextDouble();if(x*x+y*y<=1)hits++}
        val p=hits.toDouble()/n;return MonteCarlo(4*p,4*sqrt(p*(1-p)/n),n)
    }
}
