package com.pocketlab.domain
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class AdaptiveQuadratureTest {
    @Test fun smoothAnalyticIntegrals(){
        val r=AdaptiveQuadrature.integrate(::sin,0.0,PI)
        assertEquals(AdaptiveQuadrature.Status.CONVERGED,r.status)
        assertEquals(2.0,requireNotNull(r.value),1e-9)
        val e=AdaptiveQuadrature.integrate(::exp,1.0,0.0)
        assertEquals(1-E,requireNotNull(e.value),1e-9)
        assertEquals(AdaptiveQuadrature.Status.CONVERGED,e.status)
        val p=AdaptiveQuadrature.integrate({it*it},0.0,3.0)
        assertEquals(9.0,requireNotNull(p.value),1e-12)
    }
    @Test fun budgetsAndInvalidEvaluations(){
        val limit=AdaptiveQuadrature.integrate(::exp,0.0,10.0,1e-14,1e-14,5)
        assertEquals(AdaptiveQuadrature.Status.LIMIT_REACHED,limit.status)
        assertNull(limit.estimatedError);assertTrue(limit.evaluations<=5)
        val bad=AdaptiveQuadrature.integrate({1/it},-1.0,1.0)
        assertEquals(AdaptiveQuadrature.Status.INVALID_EVALUATION,bad.status);assertNull(bad.value)
    }
}
