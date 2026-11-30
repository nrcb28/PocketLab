package com.pocketlab.android

import android.content.Context
import android.os.PowerManager
import com.pocketlab.domain.FastSignalMath
import com.pocketlab.domain.MathExecutionPolicy
import kotlin.math.abs

/** Android capability discovery only. No Vulkan pipeline is dispatched. */
internal object MathDeviceCapabilities {
    data class Vulkan(val version:Int?,val level:Int?)
    fun vulkan(context:Context):Vulkan {
        val entries=context.packageManager.systemAvailableFeatures
        return Vulkan(entries.firstOrNull{it.name=="android.hardware.vulkan.version"}?.version,
            entries.firstOrNull{it.name=="android.hardware.vulkan.level"}?.version)
    }
    fun snapshot(context:Context):MathExecutionPolicy.Device {
        val power=context.getSystemService(PowerManager::class.java)
        val thermal=runCatching{power?.currentThermalStatus}.getOrNull()?.takeIf{it in 0..6}
        val low=NativeMemoryMonitor.refresh(context)
        val saver=runCatching{power?.isPowerSaveMode?:true}.getOrDefault(true)||low
        return MathExecutionPolicy.Device(BuildConfig.NATIVE_MATH_INCLUDED,BuildConfig.RUST_MATH_INCLUDED,
            thermal,saver,Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
    }
}
internal object AutomaticMathBackend {
    data class FftResult(val values:FastSignalMath.ComplexBuffer,val backend:MathExecutionPolicy.Backend)
    fun fft(re:DoubleArray,im:DoubleArray,inverse:Boolean,device:MathExecutionPolicy.Device):FftResult {
        val n=re.size
        require(n in 2..16384&&(n and (n-1))==0&&im.size==n)
        require(re.all{it.isFinite()&&abs(it)<=1e100}&&im.all{it.isFinite()&&abs(it)<=1e100})
        val decision=MathExecutionPolicy.choose(n.toLong()*Integer.numberOfTrailingZeros(n),device)
        for(backend in decision.candidates){
            val result=when(backend){
                MathExecutionPolicy.Backend.KOTLIN->FastSignalMath.transform(re,im,inverse)
                MathExecutionPolicy.Backend.CPP->NativeFft.exactBackend(re,im,inverse,false)
                MathExecutionPolicy.Backend.RUST->NativeFft.exactBackend(re,im,inverse,true)
            }
            if(result!=null)return FftResult(result,backend)
        }
        error("no backend")
    }
    data class MatrixResult(val values:DoubleArray,val backend:MathExecutionPolicy.Backend)
    fun multiply(a:DoubleArray,b:DoubleArray,m:Int,k:Int,n:Int,device:MathExecutionPolicy.Device):MatrixResult {
        require(m in 1..128&&k in 1..128&&n in 1..128&&a.size==m*k&&b.size==k*n)
        require(a.all{it.isFinite()&&abs(it)<=1e100}&&b.all{it.isFinite()&&abs(it)<=1e100})
        val choice=MathExecutionPolicy.choose(m.toLong()*k*n,device)
        if(choice.candidates.firstOrNull()==MathExecutionPolicy.Backend.RUST){
            val r=NativeLinearAlgebra.multiply(a,b,m,k,n)
            if(r.status==NativeLinearAlgebra.Status.SUCCESS)return MatrixResult(r.values,MathExecutionPolicy.Backend.RUST)
            require(r.status==NativeLinearAlgebra.Status.UNAVAILABLE){"native matrix rejected input or result"}
        }
        val out=DoubleArray(m*n)
        for(i in 0 until m)for(p in 0 until k)for(j in 0 until n)out[i*n+j]+=a[i*k+p]*b[p*n+j]
        require(out.all{it.isFinite()})
        return MatrixResult(out,MathExecutionPolicy.Backend.KOTLIN)
    }
}
