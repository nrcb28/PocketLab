package com.pocketlab.domain

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class ExtendedCalculatorTest {
    private fun z(a:Double,b:Double=0.0)=ComplexValue(a,b)
    @Test fun cubicAndQuartic(){
        for(n in listOf(3,4)){
            val coeff=List(n+1){i->z(if(i==0)1.0 else if(i==n)-1.0 else 0.0)}
            val r=ComplexAlgebra.roots(coeff)
            assertTrue(r.converged);assertEquals(n,r.values.size)
            assertTrue(r.maxResidual<1e-10)
            r.values.forEach{assertEquals(1.0,hypot(it.re,it.im),1e-8)}
            for(i in r.values.indices)for(j in i+1 until n)assertTrue(hypot(r.values[i].re-r.values[j].re,r.values[i].im-r.values[j].im)>0.1)
        }
    }
    @Test fun complexLinearSystem(){
        val a=listOf(listOf(z(1.0,1.0),z(2.0)),listOf(z(0.0,1.0),z(3.0,-1.0)))
        val expected=listOf(z(2.0,-1.0),z(-1.0,2.0))
        val rhs=a.map{row->row.indices.fold(z(0.0)){s,i->s+row[i]*expected[i]}}
        val result=ComplexAlgebra.solve(a,rhs)
        for(i in expected.indices){assertEquals(expected[i].re,result.values[i].re,1e-10);assertEquals(expected[i].im,result.values[i].im,1e-10)}
        assertTrue(result.relativeResidual<1e-12)
    }
    @Test fun decimalComplexAvoidsBinaryRounding(){
        val a=DecimalComplex.parse("0.1","0.2");val b=DecimalComplex.parse("0.2","0.1")
        val sum=a.operation(b,"+",80)
        assertEquals("0.3",sum.re.toPlainString());assertEquals("0.3",sum.im.toPlainString())
        val q=a.operation(a,"/",80)
        assertEquals(0,q.re.compareTo(java.math.BigDecimal.ONE));assertEquals(0,q.im.signum())
    }
    @Test fun fractalBoundsAndCancellation(){
        val r=FractalMath.render(null,0.0,0.0,4.0,65,32)
        assertEquals(65*65,r.pixels.size);assertEquals(0xff000000.toInt(),r.pixels[32*65+32])
        assertNotEquals(r.pixels[0],r.pixels[32*65+32])
        assertThrows(IllegalArgumentException::class.java){FractalMath.render(null,0.0,0.0,4.0,513)}
        assertThrows(java.util.concurrent.CancellationException::class.java){FractalMath.render(null,0.0,0.0,4.0,64,16){throw java.util.concurrent.CancellationException()}}
    }
    @Test fun finiteTransforms(){
        val r=ComplexTransforms.laplace(AdvancedMath.Expression.parse("1"),z(1.0),2.0)
        assertTrue(r.converged);assertEquals(1-exp(-2.0),requireNotNull(r.value).re,1e-8)
        val q=ComplexTransforms.zTransform(listOf(z(1.0),z(2.0),z(3.0)),z(2.0))
        assertEquals(2.75,q.re,1e-12)
    }
    @Test fun symbolicPartialDerivatives(){
        val source="x^2*y+sin(y)"
        val dx=AdvancedMath.symbolicPartial(source,'x')
        val dy=AdvancedMath.symbolicPartial(source,'y')
        assertEquals(12.0,AdvancedMath.Expression.parse(dx.expression).real(2.0,3.0),1e-10)
        assertEquals(4.0+cos(3.0),AdvancedMath.Expression.parse(dy.expression).real(2.0,3.0),1e-10)
        assertThrows(IllegalArgumentException::class.java){AdvancedMath.symbolicDerivative(source)}
    }
}
