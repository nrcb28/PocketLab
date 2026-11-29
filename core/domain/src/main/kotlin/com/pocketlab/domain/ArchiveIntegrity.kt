package com.pocketlab.domain

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

/** Streaming verifier of local ZIP entry checksums; no extraction, no authenticity claim. */
object ArchiveIntegrity {
    const val MAX_BYTES=512L*1024*1024
    private const val MAX_ENTRIES=64
    private const val MAX_LIST=16384
    private val filename=Regex("[A-Za-z0-9._-]{1,128}")
    private val row=Regex("([a-fA-F0-9]{64})  ([A-Za-z0-9._-]{1,128})")
    enum class Status { MATCH, MISMATCH, NO_CHECKSUMS, INVALID }
    data class Result(val status:Status,val checked:Int,val bytes:Long)
    fun verify(input:InputStream,limit:Long=MAX_BYTES,checkCancelled:()->Unit={}):Result{
        require(limit in 1..MAX_BYTES)
        val actual=linkedMapOf<String,String>()
        val seen=hashSetOf<String>()
        var listing:String?=null
        var total=0L
        fun invalid()=Result(Status.INVALID,actual.size,total)
        ZipInputStream(input).use{zip->
            val buffer=ByteArray(32768)
            while(true){
                checkCancelled()
                val entry=zip.nextEntry?:break
                val name=entry.name
                if(entry.isDirectory||!filename.matches(name)||name=="."||name==".."||!seen.add(name)||seen.size>MAX_ENTRIES)return invalid()
                val digest=MessageDigest.getInstance("SHA-256")
                val text=if(name=="SHA256SUMS")ByteArrayOutputStream()else null
                while(true){
                    checkCancelled()
                    val n=zip.read(buffer)
                    if(n<0)break
                    if(n==0)continue
                    total+=n
                    if(total>limit)return invalid()
                    if(text!=null){if(text.size()+n>MAX_LIST)return invalid();text.write(buffer,0,n)}
                    else digest.update(buffer,0,n)
                }
                zip.closeEntry()
                if(text!=null)listing=text.toString(Charsets.UTF_8.name())
                else actual[name]=digest.digest().joinToString(""){b->String.format(Locale.ROOT,"%02x",b.toInt() and 255)}
            }
        }
        if(actual.isEmpty())return invalid()
        val checks=listing?:return Result(Status.NO_CHECKSUMS,actual.size,total)
        val expected=linkedMapOf<String,String>()
        for(line in checks.lineSequence()){
            if(line.isEmpty())continue
            val match=row.matchEntire(line)?:return invalid()
            val name=match.groupValues[2]
            if(name=="SHA256SUMS"||expected.put(name,match.groupValues[1].lowercase(Locale.ROOT))!=null)return invalid()
        }
        return Result(if(expected==actual)Status.MATCH else Status.MISMATCH,actual.size,total)
    }
}
