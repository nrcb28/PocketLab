package com.pocketlab.domain
import java.io.*
import org.junit.Assert.*
import org.junit.Test

class PlbTest {
    private fun bytes():ByteArray {
        val out=ByteArrayOutputStream()
        Plb.Writer(out,2,"{}").use { w ->
            w.append(Plb.Record(10,0,SampleQuality.HIGH,floatArrayOf(1f,2f)));w.flush()
            w.append(Plb.Record(20,1,SampleQuality.LOW,floatArrayOf(3f,4f)))
        };return out.toByteArray()
    }
    @Test fun roundTrip(){
        val rows=mutableListOf<Plb.Record>()
        val scan=Plb.scan(bytes().inputStream()){rows.add(it)}
        assertFalse(scan.damaged);assertEquals(2L,scan.records);assertEquals(20L,rows.last().timestampNs);assertArrayEquals(floatArrayOf(3f,4f),rows.last().values,0f)
    }
    @Test fun truncatedTail(){
        val scan=Plb.scan(bytes().dropLast(2).toByteArray().inputStream())
        assertTrue(scan.damaged);assertEquals(1L,scan.records)
    }
    @Test fun corruptCrc(){
        val data=bytes();data[data.lastIndex]=(data.last().toInt() xor 1).toByte()
        val scan=Plb.scan(data.inputStream());assertTrue(scan.damaged);assertEquals(1L,scan.records)
    }
    @Test fun calibration(){
        val s=SensorSample(Instrument.ACCELEROMETER,10,listOf(2f,3f,10f),SampleQuality.HIGH,0)
        val cfg=AcquisitionSettings(offsets=mapOf(Instrument.ACCELEROMETER to listOf(1f,2f,0f)))
        assertEquals(listOf(1f,1f,10f),cfg.calibrate(s).values)
        assertThrows(IllegalArgumentException::class.java){AcquisitionSettings(fftSize=1000)}
    }
}
