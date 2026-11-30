package com.pocketlab.domain
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test
class LargeScienceTest{
 @Test fun pseudoinverseWideAndTall(){
   val a=LargeLinearMath.pinv(listOf(listOf(1.0,0.0),listOf(0.0,2.0),listOf(0.0,0.0)))
   assertEquals(2,a.rank);assertEquals(2.0,a.condition,1e-12)
   assertArrayEquals(doubleArrayOf(1.0,0.0,0.0,0.0,0.5,0.0),a.values,1e-12)
   val b=LargeLinearMath.pinv(listOf(listOf(1.0,0.0,0.0),listOf(0.0,2.0,0.0)))
   assertArrayEquals(doubleArrayOf(1.0,0.0,0.0,0.5,0.0,0.0),b.values,1e-12)
 }
 @Test fun pcaAndCholesky(){
   val p=LargeLinearMath.pca(listOf(listOf(1.0,2.0),listOf(2.0,4.0),listOf(3.0,6.0)))
   assertEquals(5.0,p.variance[0],1e-10)
   assertArrayEquals(doubleArrayOf(2.0,0.0,1.0,sqrt(2.0)),LargeLinearMath.cholesky(doubleArrayOf(4.0,2.0,2.0,3.0),2),1e-12)
 }
 @Test fun largeSparseAndIterative(){
   val a=LargeLinearMath.tridiagonal(10000,4.0,-1.0);val b=a.multiply(DoubleArray(10000){1.0})
   for(m in LargeLinearMath.Method.entries){
     val r=LargeLinearMath.iterative(a,b,m,1e-9,100)
     assertTrue(r.converged);assertTrue(r.values.all{abs(it-1)<1e-7})
   }
 }
 @Test fun largeDense(){
   val n=256;val a=DoubleArray(n*n){if(it/n==it%n)2.0 else 0.0};val b=DoubleArray(n*n){(it%13).toDouble()}
   assertArrayEquals(b.map{2*it}.toDoubleArray(),LargeLinearMath.multiply(a,b,n,n,n),0.0)
 }
 @Test fun inverseAndDecimal(){
   val p=listOf(InverseSimpleTransforms.Pole(ComplexValue(1.0),ComplexValue(-1.0)))
   assertEquals(exp(-2.0),InverseSimpleTransforms.laplace(p,2.0).re,1e-12)
   assertEquals(-1.0,InverseSimpleTransforms.z(p,3).re,0.0)
   val eReference=java.math.BigDecimal("2.718281828459045235360287471352662497757247093699959574966967627724076630353547594571")
   assertTrue(DecimalTranscendentals.evaluate("EXP","1",80).subtract(eReference).abs()<java.math.BigDecimal("1e-78"))
   assertTrue(DecimalTranscendentals.evaluate("LN","2",80).toPlainString().startsWith("0.693147180559945309417232121458"))
 }
 @Test fun boxAndStiff(){
   val r=BoxOptimization.minimize("(x-3)^2+(y-2)^2",0.0,0.0,-1.0,1.0,-1.0,4.0)
   assertTrue(r.converged);assertEquals(1.0,r.x,1e-8);assertEquals(2.0,r.y,1e-8)
   val s=StiffScalar.solve("-1000*y",0.0,1.0,1.0,32)
   assertTrue(abs(s.value)<1e-10)
 }
 @Test fun streamingMatrixInputAndExport(){
   val input=MatrixStreams.read(java.io.StringReader("DENSE 2 2 2\n1,2,3,4\n5,6,7,8"),1024)
   val out=LargeLinearMath.multiply(input.a,input.b,input.m,input.k,input.n)
   assertArrayEquals(doubleArrayOf(19.0,22.0,43.0,50.0),out,0.0)
   val writer=java.io.StringWriter();MatrixStreams.write(writer,2,2,out)
   assertEquals("19.0,22.0\n43.0,50.0\n",writer.toString())
   assertThrows(IllegalArgumentException::class.java){MatrixStreams.read(java.io.StringReader("DENSE 8192 8192 8192"),1024)}
 }
}
