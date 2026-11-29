package com.pocketlab.domain
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class StorageStressTest {
    @Test fun oneHourEquivalent100Hz(){
        val file=File.createTempFile("pocketlab-stress",".plb")
        try{
            val count=360_000
            Plb.Writer(file.outputStream(),3,"{}").use{w->
                repeat(count){i->w.append(Plb.Record(i*10_000_000L,i.toLong(),SampleQuality.HIGH,floatArrayOf(i.toFloat(),-1f,9.81f)))}
            }
            val timeline=Timeline()
            var expected=0L
            val scan=file.inputStream().use{Plb.scan(it){r->
                assertEquals(expected,r.sequence);assertEquals(expected*10_000_000L,r.timestampNs)
                timeline.accept(r.timestampNs,r.values[0]);expected++
            }}
            assertFalse(scan.damaged);assertEquals(count.toLong(),scan.records)
            assertEquals(count.toLong(),timeline.buckets().sumOf{it.count})
            assertTrue(timeline.buckets().size<=256)
        }finally{file.delete()}
    }
    @Test fun malformedBinaryInputs(){
        val random=Random(72)
        repeat(512){
            val bytes=random.nextBytes(random.nextInt(0,256))
            try{Plb.scan(bytes.inputStream())}catch(_:IllegalArgumentException){}catch(_:java.io.EOFException){}
        }
    }
}
