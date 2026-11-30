package com.pocketlab.domain
import java.util.ArrayDeque

object GraphAlgorithms{
    private fun nodes(edges:List<WeightedGraphs.Edge>):List<String>{
        require(edges.size in 1..200&&edges.all{it.from.matches(Regex("[A-Za-z0-9_]{1,16}"))&&it.to.matches(Regex("[A-Za-z0-9_]{1,16}"))&&it.weight.isFinite()&&it.weight in 0.0..1e9})
        return edges.flatMap{listOf(it.from,it.to)}.distinct().sorted().also{require(it.size<=50)}
    }
    fun traversal(edges:List<WeightedGraphs.Edge>,start:String,directed:Boolean,depthFirst:Boolean):List<String>{
        val n=nodes(edges);require(start in n)
        val adj=n.associateWith{v->edges.flatMap{e->listOfNotNull(e.to.takeIf{e.from==v},e.from.takeIf{!directed&&e.to==v})}.distinct().sorted()}
        val seen=mutableSetOf<String>();val out=mutableListOf<String>();val q=ArrayDeque<String>();q.add(start)
        while(q.isNotEmpty()){val v=if(depthFirst)q.removeLast()else q.removeFirst();if(!seen.add(v))continue;out.add(v)
            val next=adj.getValue(v);(if(depthFirst)next.asReversed()else next).filterNot{it in seen}.forEach{q.addLast(it)}
        };return out
    }
    data class Forest(val edges:List<WeightedGraphs.Edge>,val components:Int){val weight get()=edges.sumOf{it.weight}}
    fun kruskal(edges:List<WeightedGraphs.Edge>):Forest{
        val n=nodes(edges);val parent=n.associateWith{it}.toMutableMap()
        fun root(v:String):String{var x=v;while(parent.getValue(x)!=x)x=parent.getValue(x);return x}
        val selected=mutableListOf<WeightedGraphs.Edge>()
        edges.sortedBy{it.weight}.forEach{e->val a=root(e.from);val b=root(e.to);if(a!=b){parent[a]=b;selected.add(e)}}
        return Forest(selected,n.map(::root).distinct().size)
    }
    fun prim(edges:List<WeightedGraphs.Edge>):Forest{
        val n=nodes(edges);val seen=mutableSetOf<String>();val selected=mutableListOf<WeightedGraphs.Edge>();var components=0
        for(v in n){if(!seen.add(v))continue;components++
            while(true){val e=edges.filter{(it.from in seen)!=(it.to in seen)}.minByOrNull{it.weight}?:break;seen.add(e.from);seen.add(e.to);selected.add(e)}
        };return Forest(selected,components)
    }
    data class Distances(val nodes:List<String>,val values:List<List<Double?>>)
    fun floyd(edges:List<WeightedGraphs.Edge>,directed:Boolean):Distances{
        val n=nodes(edges);val index=n.withIndex().associate{it.value to it.index}
        val d=Array(n.size){i->DoubleArray(n.size){j->if(i==j)0.0 else Double.POSITIVE_INFINITY}}
        edges.forEach{e->val a=index.getValue(e.from);val b=index.getValue(e.to);d[a][b]=minOf(d[a][b],e.weight);if(!directed)d[b][a]=minOf(d[b][a],e.weight)}
        for(k in n.indices)for(i in n.indices)for(j in n.indices)d[i][j]=minOf(d[i][j],d[i][k]+d[k][j])
        return Distances(n,d.map{r->r.map{it.takeIf(Double::isFinite)}})
    }
}
