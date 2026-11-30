package com.pocketlab.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pocketlab.domain.FastSignalMath
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.*

/** Test the Android JNI bridge itself, not just host-side implementations. */
@RunWith(AndroidJUnit4::class)
class NativeMathIntegrationTest {
    private fun reference(re:DoubleArray,im:DoubleArray,inverse:Boolean):FastSignalMath.ComplexBuffer{
        val n=re.size
        val outR=DoubleArray(n);val outI=DoubleArray(n)
        val sign=if(inverse)1.0 else -1.0
        for(k in 0 until n){
            for(j in 0 until n){
                val angle=sign*2*PI*k*j/n
                val c=cos(angle);val s=sin(angle)
                outR[k]+=c*re[j]-s*im[j];outI[k]+=s*re[j]+c*im[j]
            }
            if(inverse){outR[k]/=n.toDouble();outI[k]/=n.toDouble()}
        }
        return FastSignalMath.ComplexBuffer(outR,outI)
    }
    private fun assertParity(expected:FastSignalMath.ComplexBuffer,actual:FastSignalMath.ComplexBuffer){
        assertEquals(expected.re.size,actual.re.size)
        assertEquals(expected.im.size,actual.im.size)
        var scale=1.0;var error=0.0
        for(i in expected.re.indices){
            assertTrue(actual.re[i].isFinite()&&actual.im[i].isFinite())
            scale=max(scale,hypot(expected.re[i],expected.im[i]))
            error=max(error,hypot(expected.re[i]-actual.re[i],expected.im[i]-actual.im[i]))
        }
        assertTrue("Relative error ${error/scale}",error/scale<=1e-9)
    }
    private fun required(re:DoubleArray,im:DoubleArray,inverse:Boolean,rust:Boolean):FastSignalMath.ComplexBuffer{
        val result=NativeFft.exactBackend(re,im,inverse,rust)
        assertNotNull(if(rust)"Rust JNI must execute, not fallback" else "C++ JNI must execute, not fallback",result)
        return requireNotNull(result)
    }
    @Test fun backendAvailabilityAndFallback(){
        val re=doubleArrayOf(1.0,-2.0,3.0,4.0);val im=DoubleArray(4)
        val r=NativeFft.transform(re,im,false)
        assertEquals(BuildConfig.NATIVE_MATH_INCLUDED,r.native)
        assertParity(reference(re,im,false),r.values)
        assertEquals(BuildConfig.NATIVE_MATH_INCLUDED,NativeFft.exactBackend(re,im,false,false)!=null)
        assertEquals(BuildConfig.RUST_MATH_INCLUDED,NativeFft.exactBackend(re,im,false,true)!=null)
    }
    @Test fun complexForwardAndInverseAgainstIndependentDft(){
        for(n in listOf(2,4,8,32,64)){
            val re=DoubleArray(n){sin(it*.17)+.25*cos(it*.071)}
            val im=DoubleArray(n){cos(it*.37)-.1*sin(it*.21)}
            val originalRe=re.copyOf();val originalIm=im.copyOf()
            for(inverse in listOf(false,true)){
                val expected=reference(re,im,inverse)
                assertParity(expected,FastSignalMath.transform(re,im,inverse))
                if(BuildConfig.NATIVE_MATH_INCLUDED)assertParity(expected,required(re,im,inverse,false))
                if(BuildConfig.RUST_MATH_INCLUDED)assertParity(expected,required(re,im,inverse,true))
            }
            assertArrayEquals(originalRe,re,0.0);assertArrayEquals(originalIm,im,0.0)
        }
    }
    @Test fun maximumLengthAndWorkspaceReuse(){
        // Changing size/direction repeatedly checks cached coefficients and reused buffers.
        for(n in listOf(16384,2,128,16384)){
            val re=DoubleArray(n){sin(it*.019)};val im=DoubleArray(n){cos(it*.031)}
            val expected=FastSignalMath.transform(re,im)
            for(rust in listOf(false,true)){
                if(if(rust)!BuildConfig.RUST_MATH_INCLUDED else !BuildConfig.NATIVE_MATH_INCLUDED)continue
                val forward=required(re,im,false,rust)
                assertParity(expected,forward)
                val inverse=required(forward.re,forward.im,true,rust)
                assertParity(FastSignalMath.ComplexBuffer(re,im),inverse)
            }
        }
    }
    @Test fun invalidInputsRejectedBeforeJni(){
        for(rust in listOf(false,true)){
            assertThrows(IllegalArgumentException::class.java){NativeFft.exactBackend(DoubleArray(3),DoubleArray(3),false,rust)}
            assertThrows(IllegalArgumentException::class.java){NativeFft.exactBackend(DoubleArray(4),DoubleArray(2),false,rust)}
            assertThrows(IllegalArgumentException::class.java){NativeFft.exactBackend(doubleArrayOf(Double.NaN,0.0),DoubleArray(2),false,rust)}
            assertThrows(IllegalArgumentException::class.java){NativeFft.exactBackend(DoubleArray(32768),DoubleArray(32768),false,rust)}
        }
    }
    @Test fun concurrentWorkspacesAreIndependent(){
        val pool=Executors.newFixedThreadPool(2)
        try{
            val tasks=(0..1).map{worker->Callable {
                for(n in listOf(256,1024,64,2048)){
                    val re=DoubleArray(n){sin(it*.13+worker)}
                    val im=DoubleArray(n){cos(it*.09+worker)}
                    val expected=FastSignalMath.transform(re,im)
                    if(BuildConfig.NATIVE_MATH_INCLUDED)assertParity(expected,required(re,im,false,false))
                    if(BuildConfig.RUST_MATH_INCLUDED)assertParity(expected,required(re,im,false,true))
                }
            }}
            val results=pool.invokeAll(tasks,60,TimeUnit.SECONDS)
            results.forEach{it.get()}
        }finally{pool.shutdownNow()}
    }

    // Do not use an absolute floor of 1.0: it would hide complete loss of tiny signals.
    private fun assertScaled(expected:FastSignalMath.ComplexBuffer,actual:FastSignalMath.ComplexBuffer,scale:Double){
        assertEquals(expected.re.size,actual.re.size)
        assertEquals(expected.im.size,actual.im.size)
        assertTrue(scale.isFinite()&&scale>0.0)
        for(i in expected.re.indices){
            assertTrue("Nonfinite output at bin "+i,actual.re[i].isFinite()&&actual.im[i].isFinite())
            val error=hypot((actual.re[i]-expected.re[i])/scale,(actual.im[i]-expected.im[i])/scale)
            assertTrue("Scaled error at bin "+i+": "+error,error<=1e-9)
        }
    }
    private fun backends(re:DoubleArray,im:DoubleArray,inverse:Boolean):List<FastSignalMath.ComplexBuffer>{
        val outputs=mutableListOf(FastSignalMath.transform(re,im,inverse),NativeFft.transform(re,im,inverse).values)
        if(BuildConfig.NATIVE_MATH_INCLUDED)outputs.add(required(re,im,inverse,false))
        if(BuildConfig.RUST_MATH_INCLUDED)outputs.add(required(re,im,inverse,true))
        return outputs
    }
    @Test fun analyticSpectraAcrossDynamicRange(){
        // Constant complex signal and a quarter-period shifted impulse have exact spectra.
        for(n in listOf(4,64,1024,16384))for(amplitude in listOf(1e-100,1.0,1e100))for(inverse in listOf(false,true)){
            val factor=if(inverse)1.0/n else 1.0
            val re=DoubleArray(n){amplitude};val im=DoubleArray(n){-0.5*amplitude}
            val dc=FastSignalMath.ComplexBuffer(DoubleArray(n),DoubleArray(n))
            dc.re[0]=amplitude*n*factor;dc.im[0]=-0.5*amplitude*n*factor
            for(out in backends(re,im,inverse))assertScaled(dc,out,amplitude*n*factor)
            val impulseRe=DoubleArray(n);val impulseIm=DoubleArray(n)
            impulseRe[n/4]=amplitude
            val expected=FastSignalMath.ComplexBuffer(DoubleArray(n),DoubleArray(n))
            for(k in 0 until n){
                val a=amplitude*factor
                when(k%4){
                    0->expected.re[k]=a
                    1->expected.im[k]=if(inverse)a else -a
                    2->expected.re[k]=-a
                    3->expected.im[k]=if(inverse)-a else a
                }
            }
            for(out in backends(impulseRe,impulseIm,inverse))assertScaled(expected,out,amplitude*factor)
        }
    }
    @Test fun allSupportedLengthsPreserveEnergy(){
        for(power in 1..14){
            val n=1 shl power
            val random=java.util.Random(0x504f434bL+n)
            val re=DoubleArray(n){random.nextDouble()*2.0-1.0}
            val im=DoubleArray(n){random.nextDouble()*2.0-1.0}
            val energy=re.indices.sumOf{re[it]*re[it]+im[it]*im[it]}
            for(out in backends(re,im,false)){
                val transformed=out.re.indices.sumOf{out.re[it]*out.re[it]+out.im[it]*out.im[it]}/n
                assertTrue("Parseval mismatch for length "+n,abs(transformed-energy)/energy<=1e-9)
            }
        }
    }
    @Test fun publicAndExactBackendsRejectBoundaryViolations(){
        val invalid=listOf(
            DoubleArray(0) to DoubleArray(0),DoubleArray(1) to DoubleArray(1),
            DoubleArray(3) to DoubleArray(3),DoubleArray(4) to DoubleArray(2),
            DoubleArray(32768) to DoubleArray(32768),
            doubleArrayOf(Double.POSITIVE_INFINITY,0.0) to DoubleArray(2),
            DoubleArray(2) to doubleArrayOf(Double.NEGATIVE_INFINITY,0.0),
            DoubleArray(2) to doubleArrayOf(Double.NaN,0.0),
            doubleArrayOf(Math.nextUp(1e100),0.0) to DoubleArray(2),
            DoubleArray(2) to doubleArrayOf(-Math.nextUp(1e100),0.0)
        )
        for((re,im) in invalid)for(inverse in listOf(false,true)){
            assertThrows(IllegalArgumentException::class.java){FastSignalMath.transform(re,im,inverse)}
            assertThrows(IllegalArgumentException::class.java){NativeFft.transform(re,im,inverse)}
            for(rust in listOf(false,true))assertThrows(IllegalArgumentException::class.java){
                NativeFft.exactBackend(re,im,inverse,rust)
            }
        }
    }
    @Test fun returnedBuffersStayIndependentAcrossCalls(){
        val re=doubleArrayOf(1.0,-2.0,3.0,4.0)
        val im=doubleArrayOf(0.0,1.0,-1.0,2.0)
        val original=backends(re,im,false)
        val snapshots=original.map{FastSignalMath.ComplexBuffer(it.re.copyOf(),it.im.copyOf())}
        val later=backends(DoubleArray(4){it*0.25},DoubleArray(4),true)
        for(i in original.indices){
            assertNotSame(original[i].re,later[i].re)
            assertNotSame(original[i].im,later[i].im)
            later[i].re.fill(Double.NaN);later[i].im.fill(Double.NaN)
            assertArrayEquals(snapshots[i].re,original[i].re,0.0)
            assertArrayEquals(snapshots[i].im,original[i].im,0.0)
        }
        assertArrayEquals(doubleArrayOf(1.0,-2.0,3.0,4.0),re,0.0)
        assertArrayEquals(doubleArrayOf(0.0,1.0,-1.0,2.0),im,0.0)
    }


    @Test fun rustMatrixProductsAndSolver(){
        val a=doubleArrayOf(1.0,2.0,3.0,4.0,5.0,6.0)
        val b=doubleArrayOf(7.0,8.0,9.0,10.0,11.0,12.0)
        val result=NativeLinearAlgebra.multiply(a,b,2,3,2)
        if(!BuildConfig.RUST_MATH_INCLUDED){
            assertEquals(NativeLinearAlgebra.Status.UNAVAILABLE,result.status)
            return
        }
        assertEquals(NativeLinearAlgebra.Status.SUCCESS,result.status)
        assertArrayEquals(doubleArrayOf(58.0,64.0,139.0,154.0),result.values,1e-12)
        for(scale in listOf(1e-100,1.0,1e100)){
            val matrix=doubleArrayOf(0.0,scale,scale,scale)
            val rhs=doubleArrayOf(scale,scale)
            val x=NativeLinearAlgebra.solve(matrix,rhs,2)
            assertEquals(NativeLinearAlgebra.Status.SUCCESS,x.status)
            assertArrayEquals(doubleArrayOf(0.0,1.0),x.values,1e-12)
            assertArrayEquals(doubleArrayOf(0.0,scale,scale,scale),matrix,0.0)
            assertArrayEquals(doubleArrayOf(scale,scale),rhs,0.0)
        }
        assertEquals(NativeLinearAlgebra.Status.SINGULAR,NativeLinearAlgebra.solve(doubleArrayOf(1.0,2.0,2.0,4.0),doubleArrayOf(1.0,2.0),2).status)
    }
    @Test fun rustMatrixLimitsAndIndependentReference(){
        assertEquals(NativeLinearAlgebra.Status.INVALID,NativeLinearAlgebra.multiply(DoubleArray(0),DoubleArray(0),129,1,1).status)
        assertEquals(NativeLinearAlgebra.Status.INVALID,NativeLinearAlgebra.solve(doubleArrayOf(Double.NaN),doubleArrayOf(1.0),1).status)
        if(!BuildConfig.RUST_MATH_INCLUDED)return
        val n=128
        val a=DoubleArray(n*n){((it%17)-8)*0.125}
        val b=DoubleArray(n*n){((it%19)-9)*0.25}
        val expected=DoubleArray(n*n){index->
            val row=index/n;val col=index%n
            (0 until n).sumOf{p->a[row*n+p]*b[p*n+col]}
        }
        val actual=NativeLinearAlgebra.multiply(a,b,n,n,n)
        assertEquals(NativeLinearAlgebra.Status.SUCCESS,actual.status)
        assertArrayEquals(expected,actual.values,1e-10)
        val matrix=DoubleArray(n*n){i->if(i/n==i%n)200.0 else ((i%7)-3)*0.125}
        val x=DoubleArray(n){sin(it*0.1)}
        val rhs=DoubleArray(n){i->(0 until n).sumOf{j->matrix[i*n+j]*x[j]}}
        val solved=NativeLinearAlgebra.solve(matrix,rhs,n)
        assertEquals(NativeLinearAlgebra.Status.SUCCESS,solved.status)
        assertArrayEquals(x,solved.values,1e-10)
    }


    @Test fun rustMatrixSimdOddColumnsAndExtremeScales(){
        if(!BuildConfig.RUST_MATH_INCLUDED)return
        for((m,k,n) in listOf(Triple(1,1,1),Triple(3,7,5),Triple(11,3,127),Triple(128,128,127))){
            for(scale in listOf(1e-100,1.0,1e100)){
                val a=DoubleArray(m*k){((it%19)-9)*0.0625*scale}
                val b=DoubleArray(k*n){((it%23)-11)*0.0625}
                val result=NativeLinearAlgebra.multiply(a,b,m,k,n)
                assertEquals(NativeLinearAlgebra.Status.SUCCESS,result.status)
                assertEquals(m*n,result.values.size)
                for(i in 0 until m)for(j in 0 until n){
                    val expected=(0 until k).sumOf{p->a[i*k+p]*b[p*n+j]}
                    val error=abs((result.values[i*n+j]-expected)/scale)
                    assertTrue("SIMD matrix error at "+i+","+j+": "+error,error<=1e-10)
                }
            }
        }
    }


    @Test fun automaticDispatchReportsActualBackendAndMatchesReference(){
        val cool=com.pocketlab.domain.MathExecutionPolicy.Device(BuildConfig.NATIVE_MATH_INCLUDED,BuildConfig.RUST_MATH_INCLUDED,0,false,8)
        val restricted=cool.copy(thermal=3)
        val n=4096
        val re=DoubleArray(n){sin(it*0.17)}
        val im=DoubleArray(n){cos(it*0.21)}
        val expected=FastSignalMath.transform(re,im,false)
        val auto=AutomaticMathBackend.fft(re,im,false,cool)
        assertParity(expected,auto.values)
        if(BuildConfig.RUST_MATH_INCLUDED)assertEquals(com.pocketlab.domain.MathExecutionPolicy.Backend.RUST,auto.backend)
        else if(BuildConfig.NATIVE_MATH_INCLUDED)assertEquals(com.pocketlab.domain.MathExecutionPolicy.Backend.CPP,auto.backend)
        val safe=AutomaticMathBackend.fft(re,im,false,restricted)
        assertEquals(com.pocketlab.domain.MathExecutionPolicy.Backend.KOTLIN,safe.backend)
        assertParity(expected,safe.values)
    }
    @Test fun automaticMatrixMatchesManagedAndNativePaths(){
        val n=32
        val a=DoubleArray(n*n){((it%17)-8)*0.125}
        val b=DoubleArray(n*n){((it%19)-9)*0.25}
        val device=com.pocketlab.domain.MathExecutionPolicy.Device(BuildConfig.NATIVE_MATH_INCLUDED,BuildConfig.RUST_MATH_INCLUDED,0,false,8)
        val auto=AutomaticMathBackend.multiply(a,b,n,n,n,device)
        val managed=AutomaticMathBackend.multiply(a,b,n,n,n,device.copy(batterySaver=true))
        assertEquals(com.pocketlab.domain.MathExecutionPolicy.Backend.KOTLIN,managed.backend)
        if(BuildConfig.RUST_MATH_INCLUDED)assertEquals(com.pocketlab.domain.MathExecutionPolicy.Backend.RUST,auto.backend)
        assertArrayEquals(managed.values,auto.values,1e-10)
    }


    @Test fun boundedNativeStressAndIndependentOutputs(){
        if(!BuildConfig.NATIVE_MATH_INCLUDED)return
        val pool=Executors.newFixedThreadPool(3)
        try{
            val tasks=(0..2).map{worker->Callable {
                val n=16384
                val re=DoubleArray(n){sin(it*0.01+worker)}
                val im=DoubleArray(n){cos(it*0.02-worker)}
                val expected=FastSignalMath.transform(re,im)
                val backends=if(BuildConfig.RUST_MATH_INCLUDED)listOf(false,true)else listOf(false)
                for(rust in backends){
                    val first=required(re,im,false,rust)
                    val saved=first.re.copyOf()
                    for(size in listOf(2,128,4096,16384,8,16384)){
                        val a=re.copyOf(size);val b=im.copyOf(size)
                        val actual=required(a,b,false,rust)
                        val inverse=required(actual.re,actual.im,true,rust)
                        assertParity(FastSignalMath.ComplexBuffer(a,b),inverse)
                        if(size==n)assertParity(expected,actual)
                        actual.re.fill(0.0);actual.im.fill(0.0)
                    }
                    assertArrayEquals(saved,first.re,0.0)
                    assertParity(expected,first)
                }
                if(BuildConfig.RUST_MATH_INCLUDED){
                    val m=127;val k=128;val cols=127
                    val a=DoubleArray(m*k){1.0};val b=DoubleArray(k*cols){2.0}
                    repeat(4){
                        val r=NativeLinearAlgebra.multiply(a,b,m,k,cols)
                        assertEquals(NativeLinearAlgebra.Status.SUCCESS,r.status)
                        assertEquals(m*cols,r.values.size)
                        assertTrue(r.values.all{it==256.0})
                        r.values.fill(Double.NaN)
                    }
                    assertTrue(a.all{it==1.0}&&b.all{it==2.0})
                }
            }}
            pool.invokeAll(tasks,90,TimeUnit.SECONDS).forEach{it.get()}
        }finally{pool.shutdownNow()}
    }


    @Test fun nativeBudgetTracksAdmissionAndPressure(){
        if(!BuildConfig.NATIVE_MATH_INCLUDED)return
        try{
            NativeMemoryMonitor.pressure(false)
            val before=requireNotNull(NativeMemoryMonitor.stats())
            assertEquals(0L,before[0]);assertEquals(2097152L,before[2])
            NativeMemoryMonitor.pressure(true)
            assertEquals(524288L,requireNotNull(NativeMemoryMonitor.stats())[2])
            val re=DoubleArray(16384){sin(it*0.1)};val im=DoubleArray(16384)
            repeat(8){assertNotNull(NativeFft.exactBackend(re,im,false,false))}
            val after=requireNotNull(NativeMemoryMonitor.stats())
            assertEquals(0L,after[0]);assertTrue(after[3]>=before[3]+8)
            assertTrue(after[1]<=2097152L)
        }finally{NativeMemoryMonitor.pressure(false)}
    }

    @Test fun sustainedNativeMemoryProfile(){
        if(!BuildConfig.NATIVE_MATH_INCLUDED)return
        try{
            NativeMemoryMonitor.pressure(false)
            val baseline=requireNotNull(NativeMemoryMonitor.stats())
            assertEquals(0L,baseline[0])
            for(i in 0 until 120){
                val n=if(i%2==0)4096 else 16384
                val re=DoubleArray(n){sin(it*0.1)};val im=DoubleArray(n)
                val result=required(re,im,false,BuildConfig.RUST_MATH_INCLUDED)
                if(i%20==0){
                    val inverse=required(result.re,result.im,true,BuildConfig.RUST_MATH_INCLUDED)
                    assertParity(FastSignalMath.ComplexBuffer(re,im),inverse)
                    val s=requireNotNull(NativeMemoryMonitor.stats())
                    assertEquals(0L,s[0])
                    android.util.Log.i("PocketLabMemory","iteration="+i+" scratch="+s.joinToString(",")+" nativeHeap="+android.os.Debug.getNativeHeapAllocatedSize()+" pssKiB="+android.os.Debug.getPss())
                }
            }
            val end=requireNotNull(NativeMemoryMonitor.stats())
            assertEquals(0L,end[0]);assertTrue(end[3]>=baseline[3]+120)
            android.util.Log.i("PocketLabMemory","complete scratch="+end.joinToString(","))
        }finally{NativeMemoryMonitor.pressure(false)}
    }

    @Test fun alignedPoolReuseAndPressureEviction(){
        if(!BuildConfig.RUST_MATH_INCLUDED)return
        try{
            NativeMemoryMonitor.pressure(true)
            assertEquals(0L,requireNotNull(NativeMemoryMonitor.poolStats())[0])
            NativeMemoryMonitor.pressure(false)
            val a=DoubleArray(128*128){1.0};val b=DoubleArray(128*128){2.0}
            val before=requireNotNull(NativeMemoryMonitor.poolStats())
            repeat(3){
                val result=NativeLinearAlgebra.multiply(a,b,128,128,128)
                assertEquals(NativeLinearAlgebra.Status.SUCCESS,result.status)
                assertTrue(result.values.all{it==256.0})
                result.values.fill(Double.NaN)
            }
            val after=requireNotNull(NativeMemoryMonitor.poolStats())
            assertEquals(393216L,after[0])
            assertTrue(after[2]>=before[2]+2)
            assertEquals(0L,requireNotNull(NativeMemoryMonitor.stats())[0])
            NativeMemoryMonitor.pressure(true)
            assertEquals(0L,requireNotNull(NativeMemoryMonitor.poolStats())[0])
        }finally{NativeMemoryMonitor.pressure(false)}
    }
}
