package com.pocketlab.domain
import kotlin.math.*

/** Iterative radix-2 FFT using contiguous primitive buffers, not boxed complex numbers. */
object FastSignalMath{
    data class ComplexBuffer(val re:DoubleArray,val im:DoubleArray)
    private data class Plan(val n:Int,val inverse:Boolean,val c:DoubleArray,val s:DoubleArray)
    private val cache=ThreadLocal<Plan>()
    private fun plan(n:Int,inverse:Boolean):Plan{
        cache.get()?.takeIf{it.n==n&&it.inverse==inverse}?.let{return it}
        return Plan(n,inverse,DoubleArray(n/2){cos(2*PI*it/n)},DoubleArray(n/2){sin((if(inverse)2 else -2)*PI*it/n)}).also{cache.set(it)}
    }
    fun transform(real:DoubleArray,imaginary:DoubleArray=DoubleArray(real.size),inverse:Boolean=false):ComplexBuffer{
        val n=real.size
        require(n in 2..16384&&n and (n-1)==0&&imaginary.size==n)
        require(real.all{it.isFinite()&&abs(it)<=1e100}&&imaginary.all{it.isFinite()&&abs(it)<=1e100})
        val re=DoubleArray(n);val im=DoubleArray(n)
        val bits=Integer.numberOfTrailingZeros(n)
        for(i in 0 until n){val j=Integer.reverse(i) ushr (32-bits);re[j]=real[i];im[j]=imaginary[i]}
        val plan=plan(n,inverse);val c=plan.c;val s=plan.s
        var len=2
        while(len<=n){
            val half=len/2;val stride=n/len
            for(base in 0 until n step len)for(j in 0 until half){
                val k=j*stride;val u=base+j;val v=u+half
                val tr=c[k]*re[v]-s[k]*im[v];val ti=c[k]*im[v]+s[k]*re[v]
                re[v]=re[u]-tr;im[v]=im[u]-ti;re[u]+=tr;im[u]+=ti
            }
            len*=2
        }
        if(inverse)for(i in 0 until n){re[i]/=n.toDouble();im[i]/=n.toDouble()}
        require(re.all{it.isFinite()}&&im.all{it.isFinite()})
        return ComplexBuffer(re,im)
    }
    fun convolution(a:DoubleArray,b:DoubleArray):DoubleArray{
        require(a.size in 1..4096&&b.size in 1..4096)
        require(a.all{it.isFinite()&&abs(it)<=1e40}&&b.all{it.isFinite()&&abs(it)<=1e40})
        val size=Math.addExact(a.size,b.size)-1
        var n=2;while(n<size)n=Math.multiplyExact(n,2)
        val x=transform(a.copyOf(n));val y=transform(b.copyOf(n))
        for(i in 0 until n){val r=x.re[i]*y.re[i]-x.im[i]*y.im[i];val q=x.re[i]*y.im[i]+x.im[i]*y.re[i];x.re[i]=r;x.im[i]=q}
        return transform(x.re,x.im,true).re.copyOf(size)
    }
}
