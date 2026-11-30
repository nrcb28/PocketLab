package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class KernelMathTest{
    @Test fun exactLarge(){val a=ExactArithmetic.integer("9223372036854775807");assertEquals("9223372036854775808",ExactArithmetic.calculate(a,ExactArithmetic.integer("1"),"+").toString())}
    @Test fun choose(){assertEquals("100891344545564193334812497256",ExactArithmetic.choose(100,50).toString())}
    @Test fun modular(){assertEquals("24",ExactArithmetic.modularPower(ExactArithmetic.integer("2"),ExactArithmetic.integer("10"),ExactArithmetic.integer("1000")).toString())}
    @Test fun decimal(){assertEquals("0.3",ExactArithmetic.decimal("0.1","0.2","+",50))}
    @Test(expected=IllegalArgumentException::class) fun excessiveInteger(){ExactArithmetic.integer("9".repeat(1235))}
    @Test fun polynomialDivision(){val a=SymbolicPolynomial.P.parse("-1 0 1");val b=SymbolicPolynomial.P.parse("-1 1");val r=a.divide(b);assertEquals("1 + x",r.quotient.text());assertEquals("0",r.remainder.text())}
    @Test fun polynomialExpand(){assertEquals("1 + 2*x + x^2",(SymbolicPolynomial.P.parse("1 1")*SymbolicPolynomial.P.parse("1 1")).text())}
    @Test fun fftRoundTrip(){val a=DoubleArray(64){kotlin.math.sin(it*.2)};val f=FastSignalMath.transform(a);val r=FastSignalMath.transform(f.re,f.im,true);a.indices.forEach{assertEquals(a[it],r.re[it],1e-10);assertEquals(0.0,r.im[it],1e-10)}}
    @Test fun convolution(){assertArrayEquals(doubleArrayOf(3.0,10.0,8.0),FastSignalMath.convolution(doubleArrayOf(1.0,2.0),doubleArrayOf(3.0,4.0)),1e-9)}
    @Test(expected=IllegalArgumentException::class) fun invalidFft(){FastSignalMath.transform(doubleArrayOf(1.0,2.0,3.0))}
    @Test fun luPivot(){val a=listOf(listOf(0.0,2.0),listOf(1.0,3.0));val r=DenseMath.lu(a);assertEquals(listOf(1,0),r.permutation);assertEquals(-2.0,r.determinant,1e-9);for(i in 0..1)for(j in 0..1)assertEquals(a[r.permutation[i]][j],(0..1).sumOf{k->r.lower[i][k]*r.upper[k][j]},1e-9)}
    @Test fun qr(){val r=DenseMath.leastSquares(listOf(listOf(1.0,0.0),listOf(1.0,1.0),listOf(1.0,2.0)),listOf(1.0,3.0,5.0));assertEquals(1.0,r.coefficients[0],1e-9);assertEquals(2.0,r.coefficients[1],1e-9)}
    @Test fun fit(){val r=DenseMath.polynomialFit((-2..2).map{it.toDouble() to (1.0+it*it)},2);assertEquals(1.0,r.coefficients[0],1e-9);assertEquals(4.0,r.coefficients[2],1e-9);assertEquals(0.0,r.residualRms,1e-9)}
    @Test(expected=IllegalArgumentException::class) fun rankDeficient(){DenseMath.leastSquares(listOf(listOf(1.0,1.0),listOf(2.0,2.0)),listOf(1.0,2.0))}
}
