package com.pocketlab.android.data

import android.content.Context
import android.os.SystemClock
import com.pocketlab.domain.*
import java.io.*
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONObject

class SessionStore(context: Context) {
    private val root = File(context.filesDir, "sessions").apply { mkdirs() }
    data class Saved(val id: String, val title: String, val complete: Boolean, val sampleCount: Long = 0)
    fun list(): List<Saved> = root.listFiles().orEmpty().filter { it.isDirectory }.sortedByDescending { it.lastModified() }.map {
        val meta = runCatching { JSONObject(File(it, "manifest.json").readText()) }.getOrNull()
        Saved(it.name, meta?.optString("name")?.takeIf { v -> v.isNotBlank() } ?: it.name, meta?.optBoolean("complete") == true, meta?.optLong("sampleCount") ?: 0)
    }
    fun open(title: String, startNs: Long): Writer {
        val dir = File(root, UUID.randomUUID().toString())
        check(dir.mkdirs()) { "E005 No se puede crear sesión" }
        return Writer(dir, title, startNs)
    }
    fun export(id: String, out: OutputStream) {
        require(UUID.fromString(id).toString() == id)
        val dir = File(root, id); require(dir.isDirectory)
        ZipOutputStream(out).use { zip ->
            dir.listFiles().orEmpty().filter { it.isFile && !it.name.endsWith(".tmp") }.sortedBy { it.name }.forEach {
                zip.putNextEntry(ZipEntry(it.name)); it.inputStream().use { input -> input.copyTo(zip) }; zip.closeEntry()
            }
        }
    }
    class Writer(private val dir: File, private val title: String, private val startNs: Long): Closeable {
        private val outputs = mutableMapOf<Instrument, BufferedWriter>()
        private val metrics = mutableMapOf<Instrument, StreamMetrics>()
        private val rates = mutableMapOf<Instrument, Int>()
        private val estimated = mutableSetOf<Instrument>()
        private val clipCounts = mutableMapOf<Instrument, Long>()
        private var lastFlush = SystemClock.elapsedRealtimeNanos()
        private var lastMeta = lastFlush
        private var duration = 0L
        private var closed = false
        init { manifest(false) }
        @Synchronized fun newSegment() { metrics.values.forEach { it.newSegment() } }
        @Synchronized fun write(s: SensorSample) {
            check(!closed)
            if (s.timestampNs < startNs) return
            val out = outputs.getOrPut(s.instrument) {
                File(dir, s.instrument.name.lowercase() + ".csv").bufferedWriter().apply {
                    write("timestamp_ns,sensor_id,sequence,source_sequence,quality,audio_sample_rate_hz,clipped,timestamp_estimated," + (0 until s.instrument.dimensions).joinToString(",") { "v" + it } + "\n")
                }
            }
            val m = metrics.getOrPut(s.instrument) { StreamMetrics() }
            val value = when {
                s.instrument == Instrument.AUDIO_SPECTRUM -> null
                s.values.size == 3 -> Dsp.magnitude(s.values).toDouble()
                else -> s.values.firstOrNull()?.toDouble()
            }
            val index = m.count
            out.write(listOf(s.timestampNs-startNs,s.instrument.name,index,s.sequence,s.quality.name,s.audioSampleRateHz ?: "",s.clipped,s.timestampEstimated).joinToString(",") + "," + s.values.joinToString(",") + "\n")
            m.accept(s.sequence, s.timestampNs, value)
            s.audioSampleRateHz?.let { rates[s.instrument] = it }
            if (s.timestampEstimated) estimated.add(s.instrument)
            if (s.clipped) clipCounts[s.instrument] = (clipCounts[s.instrument] ?: 0) + 1
            duration = maxOf(duration, s.timestampNs-startNs)
            val now = SystemClock.elapsedRealtimeNanos()
            if (now-lastFlush >= 1_000_000_000L) { outputs.values.forEach { it.flush() }; lastFlush = now }
            if (now-lastMeta >= 5_000_000_000L) { manifest(false); lastMeta = now }
        }
        private fun manifest(complete: Boolean) {
            val streams = org.json.JSONArray()
            metrics.forEach { (i,m) ->
                val row = JSONObject().put("sensorId",i.name).put("unit",i.unit).put("sampleCount",m.count).put("observedSequenceGaps",m.dropped).put("file",i.name.lowercase()+".csv").put("requestedRateHz",i.rate ?: JSONObject.NULL).put("effectiveRateHzLastSegment",m.rate() ?: JSONObject.NULL).put("audioSampleRateHz",rates[i] ?: JSONObject.NULL).put("hasEstimatedTimestamps",i in estimated).put("clippedFrames",clipCounts[i] ?: 0)
                m.statistics()?.let { st -> row.put("statistics",JSONObject().put("min",st.min).put("max",st.max).put("mean",st.mean).put("rms",st.rms).put("standardDeviation",st.standardDeviation)) }
                streams.put(row)
            }
            val meta = JSONObject().put("schemaVersion",2).put("sessionId",dir.name).put("name",title).put("complete",complete).put("durationNs",duration).put("sampleCount",metrics.values.sumOf { it.count }).put("streams",streams)
            val temp=File(dir,"manifest.json.tmp")
            temp.writeText(meta.toString(2))
            check(temp.renameTo(File(dir,"manifest.json"))) { "E005 No se puede escribir manifiesto" }
        }
        @Synchronized fun finish(elapsed: Long, complete: Boolean = true) {
            if (closed) return
            closed = true; duration = maxOf(duration, elapsed)
            var failure: Throwable? = null
            outputs.values.forEach { runCatching { it.close() }.onFailure { e -> failure = e } }
            manifest(complete && failure == null)
            failure?.let { throw it }
        }
        override fun close() { finish(duration,false) }
    }
}
