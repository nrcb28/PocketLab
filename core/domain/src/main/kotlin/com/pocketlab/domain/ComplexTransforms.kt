package com.pocketlab.domain
import kotlin.math.*

/** Finite-window Laplace quadrature and finite-sequence Z transform.
 * Neither operation asserts convergence of an infinite transform. */
object ComplexTransforms {
    data class LaplaceResult(val value:ComplexValue?,val estimatedError:Double?,val evaluations:Int,val converged:Boolean)
    fun laplace(f:AdvancedMath.Expression,s:ComplexValue,end:Double,check:()->Unit={}):LaplaceResult{
        require(end.isFinite()&&end in 0.0..100.0&&abs(s.re)<=100&&abs(s.im)<=100&&abs(s.re*end)<=200)
        fun sample(t:Double):ComplexValue{check();return f.complex(t)*(s*ComplexValue(-t)).exp()}
        val re=AdaptiveQuadrature.integrate({sample(it).re},0.0,end)
        val im=AdaptiveQuadrature.integrate({sample(it).im},0.0,end)
        val done=re.status==AdaptiveQuadrature.Status.CONVERGED&&im.status==AdaptiveQuadrature.Status.CONVERGED
        return LaplaceResult(if(re.value!=null&&im.value!=null)ComplexValue(re.value,im.value)else null,
            if(done)hypot(requireNotNull(re.estimatedError),requireNotNull(im.estimatedError))else null,re.evaluations+im.evaluations,done)
    }
    fun zTransform(samples:List<ComplexValue>,z:ComplexValue):ComplexValue{
        require(samples.size in 1..1024&&(z.re!=0.0||z.im!=0.0))
        val inv=ComplexValue(1.0)/z
        var result=ComplexValue(0.0)
        for(v in samples.asReversed())result=result*inv+v
        return result
    }
}
