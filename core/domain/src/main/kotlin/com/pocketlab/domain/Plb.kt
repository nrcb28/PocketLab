package com.pocketlab.domain

import java.io.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/** PLAB v1: LE header, UTF-8 metadata, then length/count/payload/CRC32 blocks. */
object Plb {
    private val magic = byteArrayOf(80,76,65,66)
    private const val VERSION=1
    private const val MAX_META=65536
    private const val MAX_BLOCK=8*1024*1024
    data class Record(val timestampNs:Long,val sequence:Long,val quality:SampleQuality,val values:FloatArray)
    data class Header(val dimensions:Int,val metadata:String)
    data class Scan(val header:Header,val records:Long,val validBytes:Long,val damaged:Boolean)
    private fun le(size:Int)=ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
    private fun readInt(input:DataInputStream)=Integer.reverseBytes(input.readInt())
    private fun readShort(input:DataInputStream)=java.lang.Short.reverseBytes(input.readShort()).toInt() and 0xffff
    private fun writeInt(out:DataOutputStream,v:Int)=out.writeInt(Integer.reverseBytes(v))
    private fun readHeader(input:DataInputStream):Pair<Header,Int>{
        val m=ByteArray(4); input.readFully(m); require(m.contentEquals(magic)){"Invalid PLAB magic"}
        require(readShort(input)==VERSION){"Unsupported PLAB version"}
        val dimensions=readShort(input);require(dimensions in 1..4097)
        val length=readInt(input);require(length in 0..MAX_META)
        val metadata=ByteArray(length);input.readFully(metadata)
        return Header(dimensions,metadata.toString(Charsets.UTF_8)) to 12+length
    }
    class Writer(output:OutputStream,val dimensions:Int,metadata:String):Closeable{
        private val out=DataOutputStream(BufferedOutputStream(output,64*1024))
        private val recordSize=17+4*dimensions.also{require(it in 1..4097)}
        private val block=le(recordSize*minOf(128, maxOf(1,65536/recordSize)))
        private var count=0
        private var closed=false
        init{
            require(dimensions in 1..4097)
            val bytes=metadata.toByteArray(Charsets.UTF_8);require(bytes.size<=MAX_META)
            out.write(magic);out.writeShort(java.lang.Short.reverseBytes(VERSION.toShort()).toInt());out.writeShort(java.lang.Short.reverseBytes(dimensions.toShort()).toInt())
            writeInt(out,bytes.size);out.write(bytes)
        }
        fun append(record:Record){
            check(!closed);require(record.values.size==dimensions && record.timestampNs>=0 && record.sequence>=0 && record.values.all{it.isFinite()})
            if(block.remaining()<recordSize)writeBlock()
            block.putLong(record.timestampNs).putLong(record.sequence).put(record.quality.ordinal.toByte())
            record.values.forEach{block.putFloat(it)};count++
        }
        private fun writeBlock(){
            if(count==0)return
            val length=block.position();val bytes=block.array()
            val crc=CRC32().apply{update(bytes,0,length)}
            writeInt(out,length);writeInt(out,count);out.write(bytes,0,length);writeInt(out,crc.value.toInt())
            block.clear();count=0
        }
        fun flush(){check(!closed);writeBlock();out.flush()}
        override fun close(){if(!closed){try{flush()}finally{closed=true;out.close()}}}
    }
    /** Stops at first invalid/truncated block; emits only fully validated records. */
    fun scan(source:InputStream,onRecord:(Record)->Unit={}):Scan{
        val input=DataInputStream(BufferedInputStream(source))
        val (header,headerSize)=readHeader(input)
        val size=17+header.dimensions*4
        var valid=headerSize.toLong();var total=0L
        while(true){
            val first=input.read()
            if(first<0)return Scan(header,total,valid,false)
            val length:Int;val count:Int;val bytes:ByteArray
            try{
                length=first or (input.readUnsignedByte() shl 8) or (input.readUnsignedByte() shl 16) or (input.readUnsignedByte() shl 24)
                count=readInt(input)
                if(length !in 1..MAX_BLOCK || count<=0 || count.toLong()*size!=length.toLong())return Scan(header,total,valid,true)
                bytes=ByteArray(length);input.readFully(bytes)
                val expected=readInt(input).toLong() and 0xffffffffL
                if(CRC32().apply{update(bytes)}.value!=expected)return Scan(header,total,valid,true)
            }catch(_:EOFException){return Scan(header,total,valid,true)}
            val b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            // Validate the entire block before callbacks. Do not retain a Record/array per row.
            repeat(count){
                val time=b.long;val seq=b.long;val q=b.get().toInt() and 0xff
                if(time<0||seq<0||q !in SampleQuality.entries.indices)return Scan(header,total,valid,true)
                repeat(header.dimensions){if(!b.float.isFinite())return Scan(header,total,valid,true)}
            }
            b.rewind()
            repeat(count){
                val time=b.long;val seq=b.long;val q=b.get().toInt() and 0xff
                onRecord(Record(time,seq,SampleQuality.entries[q],FloatArray(header.dimensions){b.float}))
            }
            total+=count;valid+=12L+length
        }
    }
}
