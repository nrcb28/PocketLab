package com.pocketlab.android.data

import android.content.Context
import com.pocketlab.domain.*
import java.io.*
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONObject

class SessionStore(context: Context) {
    private val root=File(context.filesDir,"sessions").apply{mkdirs()}
    data class Saved(val id:String,val title:String,val complete:Boolean)
    fun list():List<Saved> = root.listFiles().orEmpty().filter{it.isDirectory}.sortedByDescending{it.lastModified()}.map {
        val meta=runCatching{JSONObject(File(it,"manifest.json").readText())}.getOrNull()
        Saved(it.name,meta?.optString("name")?.takeIf{v->v.isNotBlank()} ?: it.name,meta?.optBoolean("complete")==true)
    }
    fun open(title:String,startNs:Long):Writer {
        val dir=File(root,UUID.randomUUID().toString()).apply{mkdirs()}
        return Writer(dir,title,startNs)
    }
    fun export(id:String,out:OutputStream){
        require(UUID.fromString(id).toString()==id)
        val dir=File(root,id);require(dir.isDirectory)
        ZipOutputStream(out).use {zip->
            dir.listFiles().orEmpty().filter{it.isFile && !it.name.endsWith(".tmp")}.forEach{
                zip.putNextEntry(ZipEntry(it.name));it.inputStream().use{input->input.copyTo(zip)};zip.closeEntry()
            }
        }
    }
    class Writer(private val dir:File,private val title:String,private val startNs:Long):Closeable {
        private val outputs=mutableMapOf<Instrument,BufferedWriter>()
        private val counts=mutableMapOf<Instrument,Long>()
        private val last=mutableMapOf<Instrument,Long>()
        private val drops=mutableMapOf<Instrument,Long>()
        private var lastFlush=startNs
        private var closed=false
        init{manifest(false,0)}
        @Synchronized fun write(s:SensorSample){
            check(!closed); if(s.timestampNs<startNs)return
            val out=outputs.getOrPut(s.instrument){
                File(dir,s.instrument.name.lowercase()+".csv").bufferedWriter().apply{
                    write("timestamp_ns,sensor_id,sequence,quality,"+(0 until s.instrument.dimensions).joinToString(","){"v"+it}+"\n")
                }
            }
            val previous=last.put(s.instrument,s.sequence)
            if(previous!=null && s.sequence>previous+1) drops[s.instrument]=(drops[s.instrument]?:0)+(s.sequence-previous-1)
            out.write((s.timestampNs-startNs).toString()+","+s.instrument.name+","+s.sequence+","+s.quality.name+","+s.values.joinToString(",")+"\n")
            counts[s.instrument]=(counts[s.instrument]?:0)+1
            if(s.timestampNs-lastFlush>=1_000_000_000L){outputs.values.forEach{it.flush()};lastFlush=s.timestampNs}
        }
        private fun manifest(complete:Boolean,duration:Long){
            val streams=org.json.JSONArray()
            counts.forEach{(i,n)->streams.put(JSONObject().put("sensorId",i.name).put("unit",i.unit).put("sampleCount",n).put("droppedSamples",drops[i]?:0).put("file",i.name.lowercase()+".csv"))}
            val meta=JSONObject().put("schemaVersion",1).put("sessionId",dir.name).put("name",title).put("complete",complete).put("durationNs",duration).put("streams",streams)
            val temp=File(dir,"manifest.json.tmp");temp.writeText(meta.toString(2));check(temp.renameTo(File(dir,"manifest.json"))){"E005 No se puede escribir manifiesto"}
        }
        @Synchronized fun finish(duration:Long,complete:Boolean=true){
            if(closed)return
            closed=true
            var failure:Throwable?=null
            outputs.values.forEach{runCatching{it.close()}.onFailure{e->failure=e}}
            manifest(complete && failure==null,duration)
            failure?.let{throw it}
        }
        override fun close(){finish(0,false)}
    }
}
