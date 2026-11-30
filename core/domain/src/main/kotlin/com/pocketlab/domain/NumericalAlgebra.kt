package com.pocketlab.domain
import kotlin.math.abs

object NumericalAlgebra{
    data class Solution(val determinant:Double,val values:List<Double>)
    /** Gaussian elimination with partial pivoting on a bounded augmented matrix. */
    fun solve(rows:List<List<Double>>):Solution{
        val n=rows.size
        require(n in 1..8&&rows.all{it.size==n+1&&it.all{v->v.isFinite()&&abs(v)<=1e12}})
        val a=rows.map{it.toDoubleArray()}.toTypedArray()
        val scale=a.maxOf{row->(0 until n).maxOf{abs(row[it])}}
        require(scale>0)
        var determinant=1.0
        for(k in 0 until n){
            val p=(k until n).maxBy{abs(a[it][k])};require(abs(a[p][k])>scale*1e-12){"singular or ill-conditioned"}
            if(p!=k){val tmp=a[p];a[p]=a[k];a[k]=tmp;determinant=-determinant}
            determinant*=a[k][k]
            for(i in k+1 until n){val factor=a[i][k]/a[k][k];for(j in k..n)a[i][j]-=factor*a[k][j]}
        }
        val x=DoubleArray(n)
        for(i in n-1 downTo 0){var v=a[i][n];for(j in i+1 until n)v-=a[i][j]*x[j];x[i]=v/a[i][i]}
        require(determinant.isFinite()&&x.all{it.isFinite()})
        return Solution(determinant,x.toList())
    }
}
object WeightedGraphs{
    data class Edge(val from:String,val to:String,val weight:Double)
    data class Path(val vertices:List<String>,val distance:Double)
    /** Dijkstra, non-negative weights; disconnected graph returns null. */
    fun shortest(edges:List<Edge>,source:String,target:String,directed:Boolean):Path?{
        require(edges.size in 1..200&&edges.all{it.from.matches(Regex("[A-Za-z0-9_]{1,16}"))&&it.to.matches(Regex("[A-Za-z0-9_]{1,16}"))&&it.weight.isFinite()&&it.weight in 0.0..1e9})
        val nodes=edges.flatMap{listOf(it.from,it.to)}.toSet()
        require(nodes.size<=50&&source in nodes&&target in nodes)
        val adjacency=mutableMapOf<String,MutableList<Pair<String,Double>>>()
        fun add(a:String,b:String,w:Double){adjacency.getOrPut(a){mutableListOf()}.add(b to w)}
        edges.forEach{add(it.from,it.to,it.weight);if(!directed)add(it.to,it.from,it.weight)}
        val dist=mutableMapOf(source to 0.0);val prev=mutableMapOf<String,String>();val remaining=nodes.toMutableSet()
        while(remaining.isNotEmpty()){
            val v=remaining.minBy{dist[it]?:Double.POSITIVE_INFINITY};val best=dist[v]?:break
            remaining.remove(v);if(v==target)break
            for((next,w) in adjacency[v].orEmpty())if(next in remaining&&best+w<(dist[next]?:Double.POSITIVE_INFINITY)){dist[next]=best+w;prev[next]=v}
        }
        val length=dist[target]?:return null
        val path=mutableListOf(target);while(path.last()!=source)path.add(prev[path.last()]?:return null)
        return Path(path.asReversed(),length)
    }
}
