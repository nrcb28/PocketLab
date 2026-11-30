package com.pocketlab.android
import com.pocketlab.domain.SparseMatrix
internal object NativeSparseMath{
    private val loaded by lazy {
        if(!BuildConfig.RUST_MATH_INCLUDED)false else try{System.loadLibrary("pocketlab_math");true}catch(e:LinkageError){false}
    }
    private external fun nativeMultiply(offsets:IntArray,indices:IntArray,values:DoubleArray,x:DoubleArray):DoubleArray?
    data class Result(val values:DoubleArray,val backend:String)
    fun multiply(a:SparseMatrix,x:DoubleArray,check:()->Unit={}):Result{
        require(x.size==a.cols)
        val bytes=4L*(a.rows+1L+a.nonzeros)+8L*(a.nonzeros.toLong()+a.cols+a.rows)
        if(loaded&&bytes<=2L*1024*1024){
            check();val c=a.csr()
            val out=try{nativeMultiply(c.offsets,c.indices,c.values,x)}catch(e:LinkageError){null}
            if(out!=null){require(out.size==a.rows&&out.all{it.isFinite()});return Result(out,"Rust CSR")}
        }
        return Result(a.multiply(x,check),"Kotlin CSR")
    }
}
