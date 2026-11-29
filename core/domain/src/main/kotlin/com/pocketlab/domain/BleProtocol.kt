package com.pocketlab.domain

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/** PocketLab BLE v1: little-endian uint32 source sequence + float32 finite scalar. */
object BleProtocol {
    val service:UUID=UUID.fromString("8e77d501-2b18-49de-91e8-8499f88d0001")
    val measurement:UUID=UUID.fromString("8e77d501-2b18-49de-91e8-8499f88d0002")
    val cccd:UUID=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    data class Measurement(val sequence:Long,val value:Float)
    fun parse(bytes:ByteArray):Measurement?{
        if(bytes.size!=8)return null
        val buffer=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val seq=buffer.int.toLong() and 0xffffffffL
        val value=buffer.float
        return if(value.isFinite())Measurement(seq,value)else null
    }
    /** Extend uint32 counters across wrap; reject duplicates and backwards jumps. */
    class Sequence{
        private var previous:Long?=null
        private var extended=0L
        fun accept(value:Long):Long?{
            require(value in 0..0xffffffffL)
            val old=previous
            if(old==null){previous=value;return 0}
            val delta=(value-old) and 0xffffffffL
            if(delta==0L||delta>=0x80000000L)return null
            previous=value;extended+=delta
            return extended
        }
    }
}
