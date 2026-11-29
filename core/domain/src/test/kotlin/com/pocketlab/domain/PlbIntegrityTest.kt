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
    @Test fun invalidDimensionsRejectedBeforeAllocation(){
        assertThrows(IllegalArgumentException::class.java){Plb.Writer(ByteArrayOutputStream(),Int.MAX_VALUE,"{}")}
    }
}
