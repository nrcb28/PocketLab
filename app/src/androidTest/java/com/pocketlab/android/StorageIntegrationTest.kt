package com.pocketlab.android

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketlab.android.data.SessionStore
import com.pocketlab.android.data.ScientificReport
import com.pocketlab.domain.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StorageIntegrationTest{
    @Test fun recordingRecoveryExportAndPdf(){
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        val root=File(app.cacheDir,"integration-"+UUID.randomUUID()).apply{mkdirs()}
        val ctx=object:ContextWrapper(app){override fun getFilesDir():File=root}
        try{
            val store=SessionStore(ctx)
            store.open("test session",100,AcquisitionSettings(),requested=setOf(Instrument.ACCELEROMETER,Instrument.LIGHT)).use{writer->
                repeat(100){i->writer.write(SensorSample(Instrument.ACCELEROMETER,100+i*10_000_000L,listOf(0f,0f,9.81f),SampleQuality.HIGH,i.toLong()))}
                writer.mark(ExperimentMarker(600_000_000,"Test event"))
                writer.checkpoint(900_000_000,800_000_000)
                writer.finish(1_000_000_000,activeElapsed=950_000_000)
            }
            val dir=File(root,"sessions").listFiles()!!.single()
            val id=dir.name
            val detail=store.detail(id)
            assertTrue(detail.complete);assertEquals(100L,detail.streams.single().count)
            assertEquals(listOf(Instrument.LIGHT),detail.missingInstruments)
            assertEquals(listOf(ExperimentMarker(600_000_000,"Test event")),detail.markers)
            assertEquals(950_000_000L,detail.activeDurationNs!!);assertTrue(detail.activeDurationFinal)
            val bytes=ByteArrayOutputStream()
            store.export(id,bytes)
            val names=mutableSetOf<String>()
            val digests=mutableMapOf<String,String>()
            var checksumText=""
            ZipInputStream(bytes.toByteArray().inputStream()).use{zip->
                while(true){val entry=zip.nextEntry?:break;assertTrue(names.add(entry.name));val data=zip.readBytes();if(entry.name=="SHA256SUMS")checksumText=data.toString(Charsets.UTF_8)else digests[entry.name]=java.security.MessageDigest.getInstance("SHA-256").digest(data).joinToString(""){b->"%02x".format(java.util.Locale.ROOT,b.toInt() and 255)};zip.closeEntry()}
            }
            assertTrue(names.containsAll(listOf("manifest.json","accelerometer.plb","accelerometer.csv","SHA256SUMS")))
            assertEquals(digests.size,checksumText.lineSequence().count{it.isNotBlank()})
            digests.forEach{(name,hash)->assertTrue(checksumText.lineSequence().any{it==hash+"  "+name})}
            assertEquals(ArchiveIntegrity.Status.MATCH,ArchiveIntegrity.verify(bytes.toByteArray().inputStream()).status)
            val pdf=ByteArrayOutputStream()
            ScientificReport.write(detail,pdf,ctx)
            assertEquals("%PDF",pdf.toByteArray().take(4).toByteArray().toString(Charsets.US_ASCII))
            assertThrows(IllegalArgumentException::class.java){store.detail("../outside")}
            store.open("interrupted",100,AcquisitionSettings()).use{writer->
                writer.write(SensorSample(Instrument.LIGHT,100,listOf(1f),SampleQuality.HIGH,0))
                writer.checkpoint(500_000_000,400_000_000)
            }
            val interrupted=File(root,"sessions").listFiles()!!.first{it.name!=id}
            File(interrupted,"light.plb").appendBytes(byteArrayOf(1,2))
            store.recover()
            val recovered=store.detail(interrupted.name)
            assertFalse(recovered.complete);assertEquals(1L,recovered.streams.single().count)
            assertEquals(400_000_000L,recovered.activeDurationNs!!);assertFalse(recovered.activeDurationFinal)
            store.delete(id);assertFalse(dir.exists())
        }finally{root.deleteRecursively()}
    }
}
