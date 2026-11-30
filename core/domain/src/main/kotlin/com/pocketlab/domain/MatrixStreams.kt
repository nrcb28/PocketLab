package com.pocketlab.domain

import java.io.Reader
import java.io.Writer
import kotlin.math.abs

/** Streaming flat numeric input: DENSE m k n, then m*k and k*n finite doubles.
 * Separators are ASCII whitespace or commas. No unbounded token or input buffering. */
object MatrixStreams {
    data class ProductInput(val m:Int,val k:Int,val n:Int,val a:DoubleArray,val b:DoubleArray)
    fun read(reader:Reader,budgetBytes:Long,check:()->Unit={}):ProductInput{
        require(budgetBytes in 1024..100663296L)
        val r=reader.buffered();var consumed=0L
        fun nextChar():Int{val c=r.read();if(c>=0){consumed++;require(consumed<=200000000L)};return c}
        fun separator(c:Int)=c==32||c==9||c==10||c==13||c==44
        fun token():String?{
            var c=nextChar();while(c>=0&&separator(c))c=nextChar()
            if(c<0)return null
            val s=StringBuilder()
            while(c>=0&&!separator(c)){require(c in 33..126&&s.length<64);s.append(c.toChar());c=nextChar()}
            return s.toString()
        }
        fun required()=requireNotNull(token()){"incomplete matrix file"}
        require(required().equals("DENSE",true))
        val m=required().toInt();val k=required().toInt();val n=required().toInt()
        val a=LargeLinearMath.size(m,k);val b=LargeLinearMath.size(k,n);val c=LargeLinearMath.size(m,n)
        require(8L*(a.toLong()+b+c)<=budgetBytes&&m.toLong()*k*n<=300000000L){"memory/work budget"}
        fun readArray(size:Int)=DoubleArray(size){i->
            if(i%4096==0)check()
            required().toDouble().also{require(it.isFinite()&&abs(it)<=1e100)}
        }
        val left=readArray(a);val right=readArray(b)
        require(token()==null){"extra matrix values"}
        return ProductInput(m,k,n,left,right)
    }
    fun write(writer:Writer,rows:Int,cols:Int,data:DoubleArray,check:()->Unit={}){
        require(data.size==LargeLinearMath.size(rows,cols))
        val w=writer.buffered()
        for(i in 0 until rows){
            check()
            for(j in 0 until cols){if(j>0)w.write(",");w.write(data[i*cols+j].toString())}
            w.write("\n")
        }
        w.flush()
    }
}
