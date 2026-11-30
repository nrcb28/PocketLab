package com.pocketlab.domain

import kotlin.math.*

/** Canonical CSR with checked indices, bounded storage and deterministic duplicate reduction. */
class SparseMatrix private constructor(val rows:Int,val cols:Int,private val offsets:IntArray,private val indices:IntArray,private val data:DoubleArray){
    data class Entry(val row:Int,val col:Int,val value:Double)
    val nonzeros:Int get()=data.size
    companion object{
        fun fromEntries(rows:Int,cols:Int,entries:List<Entry>):SparseMatrix{
            require(rows in 1..1000000&&cols in 1..1000000&&entries.size<=1000000)
            require(entries.all{it.row in 0 until rows&&it.col in 0 until cols&&it.value.isFinite()&&abs(it.value)<=1e100})
            val sorted=entries.sortedWith(compareBy<Entry>{it.row}.thenBy{it.col})
            val offsets=IntArray(rows+1);val indices=IntArray(sorted.size);val data=DoubleArray(sorted.size)
            var k=0;var i=0
            while(i<sorted.size){
                val first=sorted[i];var total=0.0;var correction=0.0
                do{
                    val v=sorted[i].value-correction;val t=total+v;correction=(t-total)-v;total=t;i++
                }while(i<sorted.size&&sorted[i].row==first.row&&sorted[i].col==first.col)
                require(total.isFinite())
                if(total!=0.0){indices[k]=first.col;data[k]=total;k++;offsets[first.row+1]++}
            }
            for(r in 1..rows)offsets[r]+=offsets[r-1]
            return SparseMatrix(rows,cols,offsets,indices.copyOf(k),data.copyOf(k))
        }
    }
    fun multiply(vector:DoubleArray,check:()->Unit={}):DoubleArray{
        require(vector.size==cols&&vector.all{it.isFinite()&&abs(it)<=1e100})
        return DoubleArray(rows){r->
            if(r%32==0)check()
            var total=0.0;var correction=0.0
            for(i in offsets[r] until offsets[r+1]){
                val v=data[i]*vector[indices[i]]-correction;val t=total+v;correction=(t-total)-v;total=t
            }
            require(total.isFinite());total
        }
    }
    fun transpose():SparseMatrix{
        val start=IntArray(cols+1)
        for(c in indices)start[c+1]++
        for(i in 1..cols)start[i]+=start[i-1]
        val next=start.copyOf();val outIndex=IntArray(data.size);val out=DoubleArray(data.size)
        for(r in 0 until rows)for(i in offsets[r] until offsets[r+1]){
            val j=next[indices[i]]++;outIndex[j]=r;out[j]=data[i]
        }
        return SparseMatrix(cols,rows,start,outIndex,out)
    }
    data class Csr(val offsets:IntArray,val indices:IntArray,val values:DoubleArray)
    fun csr()=Csr(offsets.copyOf(),indices.copyOf(),data.copyOf())
    fun diagonal():DoubleArray{require(rows==cols);return DoubleArray(rows){r->var v=0.0;for(i in offsets[r] until offsets[r+1])if(indices[i]==r){v=data[i];break};v}}
    fun entries():List<Entry> = buildList{
        for(r in 0 until rows)for(i in offsets[r] until offsets[r+1])add(Entry(r,this@SparseMatrix.indices[i],data[i]))
    }
}

/** Adaptive RK4 step doubling for non-stiff coupled systems.
 * Componentwise local tolerance; no certified global bound. */
object AdaptiveSystems {
    enum class Status{COMPLETE,STEP_LIMIT,STEP_UNDERFLOW,INVALID_EVALUATION}
    data class Result(val time:Double,val values:DoubleArray,val accepted:Int,val rejected:Int,val evaluations:Int,val status:Status)
    fun solve(f:(Double,DoubleArray)->DoubleArray,start:Double,end:Double,initial:DoubleArray,atol:Double=1e-9,rtol:Double=1e-7,maxAttempts:Int=4096,check:()->Unit={}):Result{
        require(initial.size in 1..8&&initial.all{it.isFinite()&&abs(it)<=1e100})
        require(start.isFinite()&&end.isFinite()&&abs(start)<=1e6&&abs(end)<=1e6)
        require(atol in 1e-14..1.0&&rtol in 1e-14..0.1&&maxAttempts in 1..8192)
        var x=start;var y=initial.copyOf();var accepted=0;var rejected=0;var calls=0
        fun result(s:Status)=Result(x,y.copyOf(),accepted,rejected,calls,s)
        if(start==end)return result(Status.COMPLETE)
        val dir=if(end>start)1.0 else -1.0
        var h=dir*min(abs(end-start),max(abs(end-start)/100,Math.ulp(start)*8))
        fun eval(t:Double,v:DoubleArray):DoubleArray{
            check();require(t.isFinite()&&v.all{it.isFinite()&&abs(it)<=1e100})
            calls++;return f(t,v.copyOf()).also{require(it.size==v.size&&it.all{z->z.isFinite()&&abs(z)<=1e100})}.copyOf()
        }
        fun rk(t:Double,v:DoubleArray,d:Double):DoubleArray{
            val a=eval(t,v);val b=eval(t+d/2,DoubleArray(v.size){v[it]+d*a[it]/2})
            val c=eval(t+d/2,DoubleArray(v.size){v[it]+d*b[it]/2})
            val e=eval(t+d,DoubleArray(v.size){v[it]+d*c[it]})
            return DoubleArray(v.size){v[it]+d*(a[it]+2*b[it]+2*c[it]+e[it])/6}.also{require(it.all{z->z.isFinite()&&abs(z)<=1e100})}
        }
        repeat(maxAttempts){
            check()
            val remaining=end-x;val last=abs(h)>=abs(remaining)
            if(last)h=remaining
            val next=if(last)end else x+h
            if(next==x||x+h/2==x)return result(Status.STEP_UNDERFLOW)
            val trial=try{
                val coarse=rk(x,y,h);val fine=rk(x+h/2,rk(x,y,h/2),h/2)
                var ratio=0.0
                val candidate=DoubleArray(y.size){i->
                    val delta=(fine[i]-coarse[i])/15
                    val v=fine[i]+delta
                    require(v.isFinite()&&abs(v)<=1e100)
                    ratio=max(ratio,abs(delta)/(atol+rtol*max(abs(y[i]),abs(v))))
                    v
                }
                candidate to ratio
            }catch(e:IllegalArgumentException){return result(Status.INVALID_EVALUATION)}
            val (candidate,ratio)=trial
            if(ratio<=1.0){x=next;y=candidate;accepted++;if(last||x==end)return result(Status.COMPLETE)}
            else rejected++
            h*=if(ratio==0.0)4.0 else (0.9*ratio.pow(-0.2)).coerceIn(0.1,if(ratio>1.0)0.5 else 4.0)
        }
        return result(Status.STEP_LIMIT)
    }
}
