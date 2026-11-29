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
    private val root=File(context.filesDir,"sessions").apply{mkdirs()}
    private val db=LabDatabase.get(context)
    data class Saved(val id:String,val title:String,val complete:Boolean,val sampleCount:Long=0)
    private fun meta(dir:File)=runCatching{JSONObject(File(dir,"manifest.json").readText())}.getOrNull()
    private fun saveMeta(dir:File,value:JSONObject){
        val tmp=File(dir,"manifest.json.tmp")
        tmp.writeText(value.toString(2));check(tmp.renameTo(File(dir,"manifest.json"))){"E005 No se puede escribir manifiesto"}
    }
    /** Startup only, before allowing a new recording. Preserve legacy CSV sessions. */
    fun recover(){
        root.listFiles().orEmpty().filter{it.isDirectory}.forEach{dir->
            val m=meta(dir)?:JSONObject().put("sessionId",dir.name).put("name",dir.name)
            if(m.optBoolean("complete"))return@forEach
            val bins=dir.listFiles().orEmpty().filter{it.extension=="plb"}
            if(bins.isEmpty())return@forEach
            var total=0L;var duration=0L
            val recovered=org.json.JSONArray()
            bins.forEach{file->
                runCatching{
                    val scan=file.inputStream().use{Plb.scan(it){r->duration=maxOf(duration,r.timestampNs)}}
                    if(scan.damaged)RandomAccessFile(file,"rw").use{it.setLength(scan.validBytes)}
                    total+=scan.records
                    recovered.put(JSONObject().put("file",file.name).put("sampleCount",scan.records).put("truncated",scan.damaged))
                }.onFailure{recovered.put(JSONObject().put("file",file.name).put("error","Invalid or unreadable header"))}
            }
            saveMeta(dir,m.put("complete",false).put("recovered",true).put("sampleCount",total).put("durationNs",maxOf(m.optLong("durationNs"),duration)).put("recoveredStreams",recovered))
        }
    }
    fun list():List<Saved>{
        val rows=root.listFiles().orEmpty().filter{it.isDirectory}.map{dir->
            val m=meta(dir)
            SessionIndex(dir.name,m?.optString("name")?.takeIf{it.isNotBlank()}?:dir.name,m?.optBoolean("complete")==true,m?.optLong("sampleCount")?:0,dir.lastModified())
        }
        db.runInTransaction{db.dao().clearSessions();db.dao().upsertSessions(rows)}
        return db.dao().sessions().map{Saved(it.id,it.title,it.complete,it.sampleCount)}
    }
    fun open(title:String,startNs:Long,settings:AcquisitionSettings):Writer{
        val dir=File(root,UUID.randomUUID().toString());check(dir.mkdirs()){"E005 No se puede crear sesión"}
        return Writer(dir,title,startNs,settings)
    }
    fun export(id:String,out:OutputStream){
        require(UUID.fromString(id).toString()==id)
        val dir=File(root,id);require(dir.isDirectory)
        ZipOutputStream(out).use{zip->
            dir.listFiles().orEmpty().filter{it.isFile&&!it.name.endsWith(".tmp")}.sortedBy{it.name}.forEach{file->
                zip.putNextEntry(ZipEntry(file.name));file.inputStream().use{it.copyTo(zip)};zip.closeEntry()
                if(file.extension=="plb"){
                    zip.putNextEntry(ZipEntry(file.nameWithoutExtension+".csv"))
                    val writer=OutputStreamWriter(zip,Charsets.UTF_8).buffered(64*1024)
                    var header=false
                    try{
                        file.inputStream().use{input->Plb.scan(input){r->
                            if(!header){writer.write("timestamp_ns,sequence,quality,"+r.values.indices.joinToString(","){"v"+it}+"\n");header=true}
                            writer.write(r.timestampNs.toString());writer.write(",");writer.write(r.sequence.toString());writer.write(",");writer.write(r.quality.name)
                            r.values.forEach{v->writer.write(",");writer.write(v.toString())};writer.newLine()
                        }}
                    }catch(e:IllegalArgumentException){writer.write("# invalid PLB header\n")}
                    catch(e:EOFException){writer.write("# incomplete PLB header\n")}
                    writer.flush();zip.closeEntry()
                }
            }
        }
    }
    class Writer(private val dir:File,private val title:String,private val startNs:Long,private val settings:AcquisitionSettings):Closeable{
        private val outputs=mutableMapOf<Instrument,Plb.Writer>()
        private val metrics=mutableMapOf<Instrument,StreamMetrics>()
        private val rates=mutableMapOf<Instrument,Int>()
        private val clips=mutableMapOf<Instrument,Long>()
        private val estimated=mutableSetOf<Instrument>()
        private var lastFlush=SystemClock.elapsedRealtimeNanos()
        private var lastMeta=lastFlush
        private var duration=0L
        private var closed=false
        init{manifest(false)}
        fun newSegment(){metrics.values.forEach{it.newSegment()}}
        fun write(s:SensorSample){
            check(!closed);if(s.timestampNs<startNs)return
            val m=metrics.getOrPut(s.instrument){StreamMetrics()}
            val output=outputs.getOrPut(s.instrument){
                val json=JSONObject().put("sensorId",s.instrument.name).put("unit",s.instrument.unit).put("audioSampleRateHz",s.audioSampleRateHz?:JSONObject.NULL)
                Plb.Writer(File(dir,s.instrument.name.lowercase()+".plb").outputStream(),s.values.size,json.toString())
            }
            val value=if(s.instrument==Instrument.AUDIO_SPECTRUM)null else if(s.values.size==3)Dsp.magnitude(s.values).toDouble() else s.values.firstOrNull()?.toDouble()
            output.append(Plb.Record(s.timestampNs-startNs,m.count,s.quality,s.values.toFloatArray()))
            m.accept(s.sequence,s.timestampNs,value)
            s.audioSampleRateHz?.let{rates[s.instrument]=it}
            if(s.clipped)clips[s.instrument]=(clips[s.instrument]?:0)+1
            if(s.timestampEstimated)estimated.add(s.instrument)
            duration=maxOf(duration,s.timestampNs-startNs)
            val now=SystemClock.elapsedRealtimeNanos()
            if(now-lastFlush>=1_000_000_000L){outputs.values.forEach{it.flush()};lastFlush=now}
            if(now-lastMeta>=5_000_000_000L){manifest(false);lastMeta=now}
        }
        private fun manifest(complete:Boolean){
            val streams=org.json.JSONArray()
            metrics.forEach{(i,m)->
                val row=JSONObject().put("sensorId",i.name).put("unit",i.unit).put("sampleCount",m.count).put("observedSequenceGaps",m.dropped).put("file",i.name.lowercase()+".plb").put("requestedRateHz",i.rate?:JSONObject.NULL).put("effectiveRateHzLastSegment",m.rate()?:JSONObject.NULL).put("audioSampleRateHz",rates[i]?:JSONObject.NULL).put("hasEstimatedTimestamps",i in estimated).put("clippedFrames",clips[i]?:0)
                m.statistics()?.let{st->row.put("statistics",JSONObject().put("min",st.min).put("max",st.max).put("mean",st.mean).put("rms",st.rms).put("standardDeviation",st.standardDeviation))}
                streams.put(row)
            }
            val calibration=JSONObject()
            settings.offsets.forEach{(i,v)->calibration.put(i.name,org.json.JSONArray(v))}
            val config=JSONObject().put("fftSize",settings.fftSize).put("window",settings.window.name).put("pressureReference",settings.pressureReference).put("splOffset",settings.splOffset?:JSONObject.NULL).put("offsets",calibration)
            val meta=JSONObject().put("schemaVersion",3).put("sessionId",dir.name).put("name",title).put("complete",complete).put("durationNs",duration).put("sampleCount",metrics.values.sumOf{it.count}).put("streams",streams).put("settings",config)
            val tmp=File(dir,"manifest.json.tmp");tmp.writeText(meta.toString(2));check(tmp.renameTo(File(dir,"manifest.json"))){"E005 No se puede escribir manifiesto"}
        }
        fun finish(elapsed:Long,complete:Boolean=true){
            if(closed)return
            closed=true;duration=maxOf(duration,elapsed)
            var failure:Throwable?=null
            outputs.values.forEach{runCatching{it.close()}.onFailure{e->failure=e}}
            manifest(complete&&failure==null);failure?.let{throw it}
        }
        override fun close(){finish(duration,false)}
    }
}
