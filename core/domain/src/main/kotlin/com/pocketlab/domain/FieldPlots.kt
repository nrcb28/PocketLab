package com.pocketlab.domain

import kotlin.math.*

/** Sampled contours and vector fields, not proof of roots or absence of discontinuities. */
object FieldPlots {
    data class Point(val x:Double,val y:Double)
    data class Segment(val a:Point,val b:Point)
    data class Arrow(val origin:Point,val u:Double,val v:Double)
    data class Bounds(val xmin:Double,val xmax:Double,val ymin:Double,val ymax:Double){
        init { require(listOf(xmin,xmax,ymin,ymax).all{it.isFinite()&&abs(it)<=1e6}&&xmin<xmax&&ymin<ymax) }
        fun point(i:Int,j:Int,n:Int)=Point(xmin+(xmax-xmin)*i/n,ymin+(ymax-ymin)*j/n)
    }
    private fun sample(f:AdvancedMath.Expression,p:Point):Double? =
        runCatching{f.real(p.x,p.y)}.getOrNull()?.takeIf{it.isFinite()&&abs(it)<=1e100}
    fun contour(f:AdvancedMath.Expression,bounds:Bounds,level:Double=0.0,grid:Int=64):List<Segment>{
        require(level.isFinite()&&abs(level)<=1e100&&grid in 8..128)
        val samples=Array(grid+1){j->Array<Double?>(grid+1){i->sample(f,bounds.point(i,j,grid))?.minus(level)}}
        val out=mutableListOf<Segment>()
        for(j in 0 until grid)for(i in 0 until grid){
            val p=listOf(bounds.point(i,j,grid),bounds.point(i+1,j,grid),bounds.point(i+1,j+1,grid),bounds.point(i,j+1,grid))
            val v=listOf(samples[j][i],samples[j][i+1],samples[j+1][i+1],samples[j+1][i])
            if(v.any{it==null})continue
            val z=v.map{requireNotNull(it)}
            val hits=mutableListOf<Pair<Int,Point>>()
            for(e in 0..3){
                val q=(e+1)%4
                if((z[e]>=0)==(z[q]>=0))continue
                val ratio=abs(z[e])/(abs(z[e])+abs(z[q]))
                val cross=Point(p[e].x+(p[q].x-p[e].x)*ratio,p[e].y+(p[q].y-p[e].y)*ratio)
                if(sample(f,cross)==null)continue
                hits.add(e to cross)
            }
            fun add(a:Point,b:Point){if(a!=b)out.add(Segment(a,b))}
            if(hits.size==2)add(hits[0].second,hits[1].second)
            else if(hits.size==4){
                val center=Point((p[0].x+p[2].x)/2,(p[0].y+p[2].y)/2)
                val c=sample(f,center)?.minus(level)?:continue
                if((c>=0)==(z[0]>=0)){
                    add(hits[0].second,hits[1].second);add(hits[2].second,hits[3].second)
                }else{
                    add(hits[0].second,hits[3].second);add(hits[1].second,hits[2].second)
                }
            }
        }
        return out
    }
    fun vectors(u:AdvancedMath.Expression,v:AdvancedMath.Expression,bounds:Bounds,grid:Int=16):List<Arrow>{
        require(grid in 4..32)
        val out=mutableListOf<Arrow>()
        for(j in 0..grid)for(i in 0..grid){
            val p=bounds.point(i,j,grid)
            val a=sample(u,p)?:continue;val b=sample(v,p)?:continue
            out.add(Arrow(p,a,b))
        }
        return out
    }
}
