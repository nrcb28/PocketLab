package com.pocketlab.domain
import java.io.ByteArrayOutputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import org.junit.Assert.*
import org.junit.Test
class ArchiveIntegrityTest{
    private val hash="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private fun archive(vararg entries:Pair<String,String>):ByteArray{
        val out=ByteArrayOutputStream()
        ZipOutputStream(out).use{zip->entries.forEach{(n,v)->zip.putNextEntry(ZipEntry(n));zip.write(v.toByteArray());zip.closeEntry()}}
        return out.toByteArray()
    }
    @Test fun matchingAndTampered(){
        fun verify(data:String)=ArchiveIntegrity.verify(archive("manifest.json" to data,"SHA256SUMS" to "$hash  manifest.json\n").inputStream())
        assertEquals(ArchiveIntegrity.Status.MATCH,verify("abc").status)
        assertEquals(ArchiveIntegrity.Status.MISMATCH,verify("abd").status)
        assertEquals(ArchiveIntegrity.Status.NO_CHECKSUMS,ArchiveIntegrity.verify(archive("manifest.json" to "abc").inputStream()).status)
        assertEquals(ArchiveIntegrity.Status.MISMATCH,ArchiveIntegrity.verify(archive("manifest.json" to "abc","extra.csv" to "x","SHA256SUMS" to "$hash  manifest.json\n").inputStream()).status)
    }
    @Test fun rejectsUnsafeAndBounded(){
        assertEquals(ArchiveIntegrity.Status.INVALID,ArchiveIntegrity.verify(archive("../escape" to "x").inputStream()).status)
        assertEquals(ArchiveIntegrity.Status.INVALID,ArchiveIntegrity.verify(archive("manifest.json" to "abc").inputStream(),2).status)
        assertEquals(ArchiveIntegrity.Status.INVALID,ArchiveIntegrity.verify(archive("manifest.json" to "abc","SHA256SUMS" to "$hash  manifest.json\n$hash  manifest.json\n").inputStream()).status)
        assertEquals(ArchiveIntegrity.Status.INVALID,ArchiveIntegrity.verify(byteArrayOf().inputStream()).status)
    }
}
