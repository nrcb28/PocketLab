package com.pocketlab.domain

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

class PlbIntegrityTest {
    @Test fun invalidRecordWithValidCrcEmitsNoPartialBlock(){
        val out=ByteArrayOutputStream()
        Plb.Writer(out,1,"{}").use{w->
            w.append(Plb.Record(0,0,SampleQuality.HIGH,floatArrayOf(1f)))
            w.append(Plb.Record(1,1,SampleQuality.HIGH,floatArrayOf(2f)))
        }
        val bytes=out.toByteArray()
        val buffer=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val header=14
        val length=buffer.getInt(header)
        val payload=header+8
        buffer.putFloat(payload+21+17,Float.NaN)
        buffer.putInt(payload+length,CRC32().apply{update(bytes,payload,length)}.value.toInt())
        var seen=0
        val scan=Plb.scan(bytes.inputStream()){seen++}
        assertTrue(scan.damaged);assertEquals(0,seen);assertEquals(0L,scan.records);assertEquals(header.toLong(),scan.validBytes)
    }
    @Test fun corruptedAndTruncatedBlocks(){
        val out=ByteArrayOutputStream()
        Plb.Writer(out,3,"{}").use{w->repeat(16){i->w.append(Plb.Record(i.toLong(),i.toLong(),SampleQuality.HIGH,floatArrayOf(i.toFloat(),1f,2f)))}}
        val valid=out.toByteArray()
        val random=kotlin.random.Random(72)
        repeat(1024){
            val mutated=valid.copyOf()
            val index=random.nextInt(14,mutated.size)
            mutated[index]=(mutated[index].toInt() xor (1 shl random.nextInt(8))).toByte()
            var emitted=0
            val result=Plb.scan(mutated.inputStream()){emitted++}
            assertTrue(result.damaged);assertEquals(0L,result.records);assertEquals(0,emitted)
        }
        for(size in 15 until valid.size){
            var emitted=0
            val result=Plb.scan(valid.copyOf(size).inputStream()){emitted++}
            assertTrue(result.damaged);assertEquals(0,emitted)
        }
    }
    @Test fun invalidDimensionsRejectedBeforeAllocation(){
        assertThrows(IllegalArgumentException::class.java){Plb.Writer(ByteArrayOutputStream(),Int.MAX_VALUE,"{}")}
    }
}
