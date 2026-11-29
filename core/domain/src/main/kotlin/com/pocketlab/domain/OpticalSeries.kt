package com.pocketlab.domain
import kotlin.math.*

/** Bounded sampled video analysis. Coordinates use the analyzed image plane, not world coordinates. */
object OpticalSeries {
    data class Frame(val timeNs:Long,val width:Int,val height:Int,val gray:IntArray){
        init{require(timeNs>=0&&width in 1..160&&height in 1..160&&gray.size==width*height&&gray.all{it in 0..255})}
    }
    data class Point(val timeNs:Long,val x:Double,val y:Double)
    data class Motion(val points:List<Point>,val missing:Int,val distancePx:Double,val meanSpeedPxPerSecond:Double?)
    fun track(frames:List<Frame>,threshold:Int,dark:Boolean):Motion{
        require(frames.size in 1..120&&threshold in 1..254)
        require(frames.zipWithNext().all{(a,b)->b.timeNs>a.timeNs&&a.width==b.width&&a.height==b.height})
        val points=mutableListOf<Point>()
        var previous:Point?=null;var distance=0.0;var elapsed=0.0
        for(f in frames){
            // Ignore tiny specks; reject ambiguous frames rather than invent a midpoint.
            val mask=BooleanArray(f.gray.size){if(dark)f.gray[it]<=threshold else f.gray[it]>=threshold}
            val queue=IntArray(mask.size)
            var found:Point?=null
            var ambiguous=false
            for(i in mask.indices){
                if(!mask[i])continue
                var head=0;var tail=1;queue[0]=i;mask[i]=false
                var sx=0L;var sy=0L
                while(head<tail){
                    val j=queue[head++];val x=j%f.width;val y=j/f.width
                    sx+=x;sy+=y
                    fun add(k:Int){if(mask[k]){mask[k]=false;queue[tail++]=k}}
                    if(x>0)add(j-1);if(x<f.width-1)add(j+1)
                    if(y>0)add(j-f.width);if(y<f.height-1)add(j+f.width)
                }
                if(tail<3)continue
                if(tail>mask.size/2||found!=null){ambiguous=true;break}
                found=Point(f.timeNs,sx.toDouble()/tail,sy.toDouble()/tail)
            }
            val p=found
            if(ambiguous||p==null){previous=null;continue}
            previous?.let{q->distance+=hypot(p.x-q.x,p.y-q.y);elapsed+=(p.timeNs-q.timeNs)/1e9}
            points.add(p);previous=p
        }
        return Motion(points,frames.size-points.size,distance,if(elapsed>0)distance/elapsed else null)
    }
    data class Flicker(val mean:Double,val modulationPercent:Double?,val sampleRateHz:Double?,val frequencyHz:Double?)
    fun flicker(frames:List<Frame>):Flicker{
        require(frames.size in 1..120&&frames.zipWithNext().all{(a,b)->b.timeNs>a.timeNs})
        val values=frames.map{it.gray.average()}
        val mean=values.average();val lo=values.minOrNull()!!;val hi=values.maxOrNull()!!
        val modulation=if(hi+lo>0)100*(hi-lo)/(hi+lo)else null
        if(frames.size<12)return Flicker(mean,modulation,null,null)
        val span=(frames.last().timeNs-frames.first().timeNs)/1e9
        val rate=(frames.size-1)/span
        val intervals=frames.zipWithNext().map{(a,b)->(b.timeNs-a.timeNs)/1e9}
        if(intervals.any{abs(it-1/rate)>0.25/rate}||hi-lo<3||span<1)return Flicker(mean,modulation,rate,null)
        // Search only below 0.4*observed rate. High-frequency aliasing cannot be excluded.
        val times=frames.map{(it.timeNs-frames.first().timeNs)/1e9}
        val energy=values.sumOf{(it-mean)*(it-mean)}
        var best=0.0;var hz:Double?=null
        for(k in 2..minOf(60,(span*rate*.4).toInt())){
            val freq=k/span
            var re=0.0;var im=0.0
            values.forEachIndexed{i,v->val phase=2*PI*freq*times[i];re+=(v-mean)*cos(phase);im+=(v-mean)*sin(phase)}
            val power=(re*re+im*im)/(energy*values.size)
            if(power>best){best=power;hz=freq}
        }
        return Flicker(mean,modulation,rate,hz.takeIf{best>=.15})
    }
    fun wavelength(position:Double,p1:Double,nm1:Double,p2:Double,nm2:Double):Double{
        require(listOf(position,p1,p2,nm1,nm2).all{it.isFinite()}&&p1!=p2&&nm1>0&&nm2>0&&nm1!=nm2)
        require(position in minOf(p1,p2)..maxOf(p1,p2))
        return (nm1+(position-p1)/(p2-p1)*(nm2-nm1)).also{require(it.isFinite()&&it>0)}
    }
    /** Simple polygon in image coordinates; reject crossed/touching nonadjacent edges. */
    fun polygonArea(points:List<ImageMeasurements.Point>,w:Int,h:Int):Double{
        require(points.size in 3..12&&points.distinct().size==points.size&&w in 1..100000&&h in 1..100000)
        fun cross(a:ImageMeasurements.Point,b:ImageMeasurements.Point,c:ImageMeasurements.Point)=(b.x-a.x)*(c.y-a.y)-(b.y-a.y)*(c.x-a.x)
        fun intersects(a:ImageMeasurements.Point,b:ImageMeasurements.Point,c:ImageMeasurements.Point,d:ImageMeasurements.Point):Boolean{
            if(maxOf(a.x,b.x)<minOf(c.x,d.x)||maxOf(c.x,d.x)<minOf(a.x,b.x)||maxOf(a.y,b.y)<minOf(c.y,d.y)||maxOf(c.y,d.y)<minOf(a.y,b.y))return false
            return cross(a,b,c)*cross(a,b,d)<=0&&cross(c,d,a)*cross(c,d,b)<=0
        }
        for(i in points.indices)for(j in i+1 until points.size){
            if(j==i+1||(i==0&&j==points.lastIndex))continue
            require(!intersects(points[i],points[(i+1)%points.size],points[j],points[(j+1)%points.size]))
        }
        val sum=points.indices.sumOf{i->val a=points[i];val b=points[(i+1)%points.size];a.x*b.y-b.x*a.y}
        return (abs(sum)*w*h/2).also{require(it>0)}
    }
    enum class Filter{GRAY,INVERT,THRESHOLD,BLUR}
    fun filter(pixels:IntArray,w:Int,h:Int,mode:Filter,threshold:Int):IntArray{
        require(w in 1..512&&h in 1..512&&pixels.size==w*h&&threshold in 0..255)
        val g=IntArray(pixels.size){ImageAnalysis.gray(pixels[it])}
        return IntArray(g.size){i->when(mode){
            Filter.GRAY->g[i];Filter.INVERT->255-g[i];Filter.THRESHOLD->if(g[i]>=threshold)255 else 0
            Filter.BLUR->{val x=i%w;val y=i/w;var sum=0;var n=0
                for(yy in maxOf(0,y-1)..minOf(h-1,y+1))for(xx in maxOf(0,x-1)..minOf(w-1,x+1)){sum+=g[yy*w+xx];n++};sum/n}
        }}
    }
}
