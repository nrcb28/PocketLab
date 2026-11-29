package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
class ExternalToolsTest{
    @Test fun rgbAndHex(){
        assertArrayEquals(intArrayOf(0,0,0),ColorMath.rgb(16,128,128))
        assertArrayEquals(intArrayOf(255,255,255),ColorMath.rgb(235,128,128))
        assertEquals("#FF0080",ColorMath.hex(listOf(255f,0f,128f)))
        assertEquals(listOf(120f,100f,100f),ColorMath.hsv(listOf(0f,255f,0f)))
    }
    @Test fun packet(){
        val bytes=ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(-1).putFloat(12.5f).array()
        assertEquals(BleProtocol.Measurement(4294967295L,12.5f),BleProtocol.parse(bytes))
        assertNull(BleProtocol.parse(ByteArray(7)))
        assertNull(BleProtocol.parse(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(0).putFloat(Float.NaN).array()))
    }
    @Test fun sequenceWrap(){
        val s=BleProtocol.Sequence()
        assertEquals(0L,s.accept(0xfffffffeL))
        assertEquals(3L,s.accept(1))
        assertNull(s.accept(1));assertNull(s.accept(0))
    }
}
