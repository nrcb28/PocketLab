package com.pocketlab.domain

import kotlin.math.*

/** Dense row-major tensors with checked dimensions, bounded payload and immutable inputs. */
class DenseTensor private constructor(private val dims:IntArray,private val data:DoubleArray){
    val shape:IntArray get()=dims.copyOf()
    fun values()=data.copyOf()
    companion object{
        const val MAX_ELEMENTS=65536
        private fun count(shape:IntArray):Int{
            require(shape.size in 1..6)
            var n=1
            for(d in shape){require(d in 1..MAX_ELEMENTS&&n<=MAX_ELEMENTS/d);n*=d}
            return n
        }
        fun of(shape:IntArray,values:DoubleArray):DenseTensor{
            require(count(shape)==values.size&&values.all{it.isFinite()&&abs(it)<=1e100})
            return DenseTensor(shape.copyOf(),values.copyOf())
        }
        private fun strides(shape:IntArray):IntArray{
            val s=IntArray(shape.size);var n=1
            for(i in shape.lastIndex downTo 0){s[i]=n;n*=shape[i]}
            return s
        }
    }
    fun reshape(shape:IntArray):DenseTensor{
        require(count(shape)==data.size)
        return DenseTensor(shape.copyOf(),data) // immutable storage shared
    }
    fun permute(order:IntArray):DenseTensor{
        require(order.size==dims.size&&order.toSet()==dims.indices.toSet())
        val target=IntArray(dims.size){dims[order[it]]}
        val old=strides(dims);val next=strides(target)
        val out=DoubleArray(data.size)
        for(i in out.indices){var source=0;for(j in order.indices)source+=(i/next[j]%target[j])*old[order[j]];out[i]=data[source]}
        return DenseTensor(target,out)
    }
    fun sum(axis:Int):DenseTensor{
        require(axis in dims.indices&&dims.size>=2)
        val shape=dims.filterIndexed{i,_->i!=axis}.toIntArray()
        val out=DoubleArray(count(shape));val correction=DoubleArray(out.size)
        val s=strides(dims)
        val inner=s[axis];val length=dims[axis]
        for(i in data.indices){
            val j=(i/(inner*length))*inner+i%inner
            val v=data[i]-correction[j];val t=out[j]+v;correction[j]=(t-out[j])-v;out[j]=t
        }
        require(out.all{it.isFinite()})
        return DenseTensor(shape,out)
    }
    fun add(other:DenseTensor):DenseTensor{
        require(dims.contentEquals(other.dims))
        val out=DoubleArray(data.size){data[it]+other.data[it]}
        require(out.all{it.isFinite()})
        return DenseTensor(dims.copyOf(),out)
    }
    /** Contraction over the last dimension of this tensor and first of rhs. */
    fun contract(other:DenseTensor,check:()->Unit={}):DenseTensor{
        val k=dims.last();require(k==other.dims.first())
        val m=data.size/k;val n=other.data.size/k
        val shape=(dims.dropLast(1)+other.dims.drop(1)).ifEmpty{listOf(1)}.toIntArray()
        val size=count(shape);require(m.toLong()*n*k<=16000000L)
        val out=DoubleArray(size)
        for(i in 0 until m){
            check()
            for(j in 0 until n){
                var sum=0.0;var c=0.0
                for(p in 0 until k){val v=data[i*k+p]*other.data[p*n+j]-c;val t=sum+v;c=(t-sum)-v;sum=t}
                require(sum.isFinite());out[i*n+j]=sum
            }
        }
        return DenseTensor(shape,out)
    }
}

/** Fixed-step classical RK4 for a bounded coupled real initial-value system.
 * No adaptive or stiff-solver guarantee; compare successive step refinements. */
object DifferentialSystems{
    data class Result(val time:Double,val values:DoubleArray,val coarseFineDifference:Double,val evaluations:Int)
    fun solve(f:(Double,DoubleArray)->DoubleArray,start:Double,end:Double,initial:DoubleArray,steps:Int,check:()->Unit={}):Result{
        require(initial.size in 1..8&&initial.all{it.isFinite()&&abs(it)<=1e100})
        require(start.isFinite()&&end.isFinite()&&abs(start)<=1e6&&abs(end)<=1e6&&steps in 1..4096)
        var calls=0
        fun eval(t:Double,y:DoubleArray):DoubleArray{
            check();require(y.all{it.isFinite()&&abs(it)<=1e100})
            calls++;return f(t,y.copyOf()).also{require(it.size==y.size&&it.all{v->v.isFinite()&&abs(v)<=1e100})}
        }
        fun integrate(n:Int):DoubleArray{
            var y=initial.copyOf();val h=(end-start)/n
            for(i in 0 until n){
                val t=start+h*i
                val a=eval(t,y);val b=eval(t+h/2,DoubleArray(y.size){y[it]+h*a[it]/2})
                val c=eval(t+h/2,DoubleArray(y.size){y[it]+h*b[it]/2})
                val d=eval(t+h,DoubleArray(y.size){y[it]+h*c[it]})
                y=DoubleArray(y.size){y[it]+h*(a[it]+2*b[it]+2*c[it]+d[it])/6}
                require(y.all{it.isFinite()&&abs(it)<=1e100})
            }
            return y
        }
        if(start==end)return Result(end,initial.copyOf(),0.0,0)
        val coarse=integrate(steps);val fine=integrate(steps*2)
        return Result(end,fine,fine.indices.maxOf{abs(fine[it]-coarse[it])},calls)
    }
}
