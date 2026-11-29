package com.pocketlab.android.data

import android.content.Context
import android.os.SystemClock
import android.os.StatFs
import android.util.AtomicFile
import com.pocketlab.domain.*
import java.io.*
import java.util.UUID
import java.security.MessageDigest
import java.security.DigestOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONObject

class SessionStore(context: Context) {
    private val root=File(context.filesDir.canonicalFile,"sessions").apply{mkdirs();require(isDirectory&&canonicalFile==absoluteFile)}
    private val db=LabDatabase.get(context)
    data class Saved(val id:String,val title:String,val complete:Boolean,val sampleCount:Long=0)
    data class StreamSummary(val name:String,val unit:String,val count:Long,val stats:SignalStatistics?,val buckets:List<Timeline.Bucket>,val damaged:Boolean,val spectrum:Boolean,val instrument:Instrument?=null)
    data class SessionDetail(val id:String,val title:String,val complete:Boolean,val durationNs:Long,val streams:List<StreamSummary>,val activeDurationNs:Long?=null,val description:String="",val tags:List<String> = emptyList(),val missingInstruments:List<Instrument> = emptyList(),val activeDurationFinal:Boolean=true,val markers:List<ExperimentMarker> = emptyList())
    private fun directory(id:String):File{
        require(UUID.fromString(id).toString()==id)
        val requested=File(root,id).absoluteFile
        return requested.canonicalFile.also{require(it==requested&&it.isDirectory&&it.parentFile==root.canonicalFile)}
    }
    fun detail(id:String,checkCancelled:()->Unit={}):SessionDetail{
        val dir=directory(id)
        val m=meta(dir)
        val files=dir.listFiles().orEmpty().filter{it.isFile&&it.canonicalFile.parentFile==dir&&it.canonicalFile==it.absoluteFile&&(it.extension=="plb"||it.extension=="csv")}.sortedBy{it.name}
        val summaries=files.filter{file->file.extension!="csv"||files.none{it.extension=="plb"&&it.nameWithoutExtension==file.nameWithoutExtension}}.map{file->
            val instrument=runCatching{Instrument.valueOf(file.nameWithoutExtension.uppercase(java.util.Locale.ROOT))}.getOrNull()
            val spectrum=instrument==Instrument.AUDIO_SPECTRUM
            val timeline=Timeline()
            val metrics=StreamMetrics()
            var damaged=false
            var count=0L
            fun add(time:Long,values:FloatArray){
                if(count%256L==0L)checkCancelled()
                count++
                val v=instrument?.scalar(values.asList())?:values.firstOrNull()
                if(v!=null&&v.isFinite()){timeline.accept(time,v);metrics.accept(count-1,time,v.toDouble())}
            }
            if(file.extension=="plb"){
                try{
                    val scan=file.inputStream().use{Plb.scan(it){r->add(r.timestampNs,r.values)}}
                    damaged=scan.damaged
                }catch(e:IllegalArgumentException){damaged=true}
                catch(e:EOFException){damaged=true}
            }else{
                file.bufferedReader().use{reader->
                    val names=reader.readLine()?.split(",").orEmpty()
                    val timeIndex=names.indexOf("timestamp_ns")
                    val valueIndices=names.indices.filter{names[it].matches(Regex("v[0-9]+"))}
                    if(timeIndex<0||valueIndices.isEmpty())damaged=true
                    else reader.forEachLine{line->
                        checkCancelled()
                        val parts=line.split(",")
                        val time=parts.getOrNull(timeIndex)?.toLongOrNull()
                        val values=valueIndices.map{parts.getOrNull(it)?.toFloatOrNull()}
                        if(time==null||time<0||values.any{it==null||!it.isFinite()})damaged=true
                        else add(time,values.map{it!!}.toFloatArray())
                    }
                }
            }
            StreamSummary(instrument?.label?:file.nameWithoutExtension,instrument?.unit?:"",count,metrics.statistics(),timeline.buckets(),damaged,spectrum,instrument)
        }
        val duration=maxOf(m?.optLong("durationNs")?:0,summaries.maxOfOrNull{it.buckets.lastOrNull()?.endNs?:0}?:0)
        val requested=m?.optJSONArray("requestedInstruments")?.let{a->(0 until minOf(a.length(),Instrument.entries.size)).mapNotNull{runCatching{Instrument.valueOf(a.optString(it))}.getOrNull()}}.orEmpty()
        val missing=requested.distinct().filter{i->summaries.none{it.instrument==i&&it.count>0}}
        val markers=m?.optJSONArray("markers")?.let{a->(0 until minOf(a.length(),ExperimentMarker.MAX_COUNT)).mapNotNull{index->a.optJSONObject(index)?.let{row->runCatching{ExperimentMarker(row.optLong("timestampNs",-1),row.optString("label"))}.getOrNull()}}}.orEmpty()
        return SessionDetail(id,m?.optString("name")?.takeIf{it.isNotBlank()}?:id,m?.optBoolean("complete")==true,duration,summaries,m?.takeIf{it.has("activeDurationNs")&&!it.isNull("activeDurationNs")}?.optLong("activeDurationNs"),m?.optString("description").orEmpty(),m?.optJSONArray("tags")?.let{a->(0 until minOf(a.length(),10)).map{a.optString(it)}}?:emptyList(),missing,m?.optBoolean("activeDurationFinal",m.optBoolean("complete"))==true,markers)
    }
    fun delete(id:String){
        val dir=directory(id)
        // Files.walk does not follow symbolic links by default.
        java.nio.file.Files.walk(dir.toPath()).use{paths->paths.sorted(java.util.Comparator.reverseOrder()).forEach{java.nio.file.Files.delete(it)}}
    }
    private fun safeMeta(dir:File)=runCatching{listOf("manifest.json","manifest.json.bak","manifest.json.new").all{name->val file=File(dir,name);file.canonicalFile==file.absoluteFile}}.getOrDefault(false)
    private fun meta(dir:File)=runCatching{
        require(safeMeta(dir))
        val atomic=AtomicFile(File(dir,"manifest.json"))
        atomic.openRead().use{input->
            val bytes=input.readNBytesCompat(1024*1024+1)
            require(bytes.size<=1024*1024){"Oversized manifest"}
            JSONObject(bytes.toString(Charsets.UTF_8))
        }
    }.getOrNull()
    private fun InputStream.readNBytesCompat(limit:Int):ByteArray{
        val out=ByteArrayOutputStream();val buffer=ByteArray(8192)
        while(out.size()<limit){val n=read(buffer,0,minOf(buffer.size,limit-out.size()));if(n<=0)break;out.write(buffer,0,n)}
        return out.toByteArray()
    }
    private fun saveMeta(dir:File,value:JSONObject){
        require(safeMeta(dir))
        val atomic=AtomicFile(File(dir,"manifest.json"))
        val out=atomic.startWrite()
        try{out.write(value.toString(2).toByteArray(Charsets.UTF_8));atomic.finishWrite(out)}catch(e:Exception){atomic.failWrite(out);throw e}
    }
    /** Startup only, before allowing a new recording. Preserve legacy CSV sessions. */
    fun recover(){
        root.listFiles().orEmpty().filter{it.isDirectory&&runCatching{it.canonicalFile.parentFile==root.canonicalFile&&it.canonicalFile==it.absoluteFile&&UUID.fromString(it.name).toString()==it.name}.getOrDefault(false)}.forEach{dir->
            if(!safeMeta(dir))return@forEach
            val m=meta(dir)?:JSONObject().put("sessionId",dir.name).put("name",dir.name)
            if(m.optBoolean("complete")||m.optBoolean("recovered"))return@forEach
            val bins=dir.listFiles().orEmpty().filter{it.isFile&&it.extension=="plb"&&runCatching{it.canonicalFile.parentFile==dir.canonicalFile&&it.canonicalFile==it.absoluteFile}.getOrDefault(false)}
            if(bins.isEmpty()&&dir.listFiles().orEmpty().any{it.extension=="csv"})return@forEach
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
            m.remove("streams")
            saveMeta(dir,m.put("complete",false).put("activeDurationFinal",false).put("recovered",true).put("sampleCount",total).put("durationNs",maxOf(m.optLong("durationNs"),duration)).put("recoveredStreams",recovered))
        }
    }
    fun list():List<Saved>{
        val rows=root.listFiles().orEmpty().filter{it.isDirectory&&runCatching{it.canonicalFile.parentFile==root.canonicalFile&&it.canonicalFile==it.absoluteFile&&UUID.fromString(it.name).toString()==it.name}.getOrDefault(false)}.map{dir->
            val m=meta(dir)
            SessionIndex(dir.name,m?.optString("name")?.takeIf{it.isNotBlank()}?:dir.name,m?.optBoolean("complete")==true,m?.optLong("sampleCount")?:0,dir.lastModified())
        }
        db.runInTransaction{db.dao().clearSessions();db.dao().upsertSessions(rows)}
        return db.dao().sessions().map{Saved(it.id,it.title,it.complete,it.sampleCount)}
    }
    fun open(title:String,startNs:Long,settings:AcquisitionSettings,plan:ExperimentPlan=ExperimentPlan(),requested:Set<Instrument> = emptySet()):Writer{
        check(StatFs(root.path).availableBytes>=16L*1024*1024){"E005 Insufficient storage"}
        val dir=File(root,UUID.randomUUID().toString());check(dir.mkdirs()){"E005 No se puede crear sesión"}
        return Writer(dir,title,startNs,settings,plan,requested.toSet())
    }
    fun export(id:String,out:OutputStream,checkCancelled:()->Unit={}){
        val dir=directory(id)
        ZipOutputStream(out).use{zip->
            val files=dir.listFiles().orEmpty().filter{it.isFile&&it.canonicalFile.parentFile==dir&&it.canonicalFile==it.absoluteFile&& (it.name=="manifest.json"||it.extension in setOf("csv","plb"))}.sortedBy{it.name}
            val warnings=mutableListOf<String>()
            val checksums=mutableListOf<String>()
            fun entry(name:String,write:(OutputStream)->Unit){
                require(name.none{it.isISOControl()}&&name.isNotBlank())
                val digest=MessageDigest.getInstance("SHA-256")
                zip.putNextEntry(ZipEntry(name))
                val sink=DigestOutputStream(zip,digest)
                write(sink);sink.flush();zip.closeEntry()
                checksums.add(digest.digest().joinToString(""){b->"%02x".format(java.util.Locale.ROOT,b.toInt() and 255)}+"  "+name)
            }
            files.forEach{file->
                checkCancelled()
                entry(file.name){sink->file.inputStream().use{input->val buffer=ByteArray(32768);while(true){checkCancelled();val n=input.read(buffer);if(n<0)break;if(n>0)sink.write(buffer,0,n)}}}
                if(file.extension=="plb"&&files.none{it.name==file.nameWithoutExtension+".csv"}){
                    entry(file.nameWithoutExtension+".csv"){sink->
                    val writer=OutputStreamWriter(sink,Charsets.UTF_8).buffered(64*1024)
                    var header=false
                    try{
                        val scan=file.inputStream().use{input->Plb.scan(input){r->
                            checkCancelled()
                            if(!header){writer.write("timestamp_ns,sequence,quality,"+r.values.indices.joinToString(","){"v"+it}+"\n");header=true}
                            writer.write(r.timestampNs.toString());writer.write(",");writer.write(r.sequence.toString());writer.write(",");writer.write(r.quality.name)
                            r.values.forEach{v->writer.write(",");writer.write(v.toString())};writer.newLine()
                        }}
                        if(scan.damaged)warnings.add(file.name+": damaged tail omitted from CSV")
                        if(!header)writer.write("timestamp_ns,sequence,quality,"+(0 until scan.header.dimensions).joinToString(","){"v"+it}+"\n")
                    }catch(e:IllegalArgumentException){warnings.add(file.name+": invalid PLB header")}
                    catch(e:EOFException){warnings.add(file.name+": incomplete PLB header")}
                    writer.flush()
                    }
                }
            }
            if(warnings.isNotEmpty())entry("pocketlab-export-warnings.txt"){it.write(warnings.joinToString("\n").toByteArray(Charsets.UTF_8))}
            zip.putNextEntry(ZipEntry("SHA256SUMS"));zip.write(checksums.joinToString("\n",postfix="\n").toByteArray(Charsets.UTF_8));zip.closeEntry()
        }
    }
    class Writer(private val dir:File,private val title:String,private val startNs:Long,private val settings:AcquisitionSettings,private val plan:ExperimentPlan,private val requested:Set<Instrument>):Closeable{
        private val outputs=mutableMapOf<Instrument,Plb.Writer>()
        private val metrics=mutableMapOf<Instrument,StreamMetrics>()
        private val rates=mutableMapOf<Instrument,Int>()
        private val clips=mutableMapOf<Instrument,Long>()
        private val estimated=mutableSetOf<Instrument>()
        private var lastFlush=SystemClock.elapsedRealtimeNanos()
        private var lastMeta=lastFlush
        private var lastSpaceCheck=lastFlush
        private var duration=0L
        private var activeDuration:Long?=null
        private var activeDurationFinal=false
        private val markers=mutableListOf<ExperimentMarker>()
        private var closed=false
        init{manifest(false)}
        fun mark(marker:ExperimentMarker){
            check(!closed&&markers.size<ExperimentMarker.MAX_COUNT)
            require(markers.lastOrNull()?.let{marker.timestampNs>=it.timestampNs}?:true)
            markers.add(marker);duration=maxOf(duration,marker.timestampNs)
            outputs.values.forEach{it.flush()};manifest(false);lastMeta=SystemClock.elapsedRealtimeNanos()
        }
        fun newSegment(){metrics.values.forEach{it.newSegment()}}
        fun checkpoint(elapsed:Long,activeElapsed:Long){
            check(!closed)
            duration=maxOf(duration,elapsed)
            activeDuration=maxOf(activeDuration?:0,activeElapsed)
            val now=SystemClock.elapsedRealtimeNanos()
            maintain(now)
        }
        fun write(s:SensorSample){
            check(!closed);if(s.timestampNs<startNs)return
            require(s.values.isNotEmpty()&&s.values.all{it.isFinite()}){"E003 Nonfinite measurement"}
            val previousRate=rates[s.instrument]
            check(previousRate==null||s.audioSampleRateHz==previousRate){"E006 La frecuencia PCM cambió; sesión finalizada para preservar el eje de frecuencia"}
            val m=metrics.getOrPut(s.instrument){StreamMetrics()}
            val output=outputs.getOrPut(s.instrument){
                val json=JSONObject().put("sensorId",s.instrument.name).put("unit",s.instrument.unit).put("audioSampleRateHz",s.audioSampleRateHz?:JSONObject.NULL)
                if(s.instrument==Instrument.GPS)json.put("dimensions",org.json.JSONArray(listOf("latitude_deg","longitude_deg","accuracy_m")))
                Plb.Writer(File(dir,s.instrument.name.lowercase()+".plb").outputStream(),s.values.size,json.toString())
            }
            val value=if(s.instrument==Instrument.AUDIO_SPECTRUM)null else s.instrument.scalar(s.values).toDouble()
            output.append(Plb.Record(s.timestampNs-startNs,m.count,s.quality,s.values.toFloatArray()))
            m.accept(s.sequence,s.timestampNs,value)
            s.audioSampleRateHz?.let{rates[s.instrument]=it}
            if(s.clipped)clips[s.instrument]=(clips[s.instrument]?:0)+1
            if(s.timestampEstimated)estimated.add(s.instrument)
            duration=maxOf(duration,s.timestampNs-startNs)
            maintain(SystemClock.elapsedRealtimeNanos())
        }
        private fun maintain(now:Long){
            if(now-lastFlush>=1_000_000_000L){outputs.values.forEach{it.flush()};lastFlush=now}
            if(now-lastSpaceCheck>=2_000_000_000L){check(StatFs(dir.path).availableBytes>=16L*1024*1024){"E005 Espacio insuficiente; reserva de seguridad de 16 MiB"};lastSpaceCheck=now}
            if(now-lastMeta>=5_000_000_000L){outputs.values.forEach{it.flush()};manifest(false);lastMeta=now}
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
            val config=JSONObject().put("fftSize",settings.fftSize).put("window",settings.window.name).put("displayFilter",settings.displayFilter.name).put("pressureReference",settings.pressureReference).put("splOffset",settings.splOffset?:JSONObject.NULL).put("offsets",calibration).put("accelerometerScale",settings.accelerometerScale?.let{org.json.JSONArray(it)}?:JSONObject.NULL)
            val meta=JSONObject().put("schemaVersion",3).put("sessionId",dir.name).put("name",title).put("complete",complete).put("durationNs",duration).put("sampleCount",metrics.values.sumOf{it.count}).put("streams",streams).put("settings",config).put("description",plan.description).put("tags",org.json.JSONArray(plan.tags)).put("plannedDurationSeconds",plan.durationSeconds).put("activeDurationNs",activeDuration?:JSONObject.NULL).put("activeDurationFinal",activeDurationFinal).put("requestedInstruments",org.json.JSONArray(requested.map{it.name}.sorted())).put("markers",org.json.JSONArray(markers.map{JSONObject().put("timestampNs",it.timestampNs).put("label",it.label)}))
            val atomic=AtomicFile(File(dir,"manifest.json"));val out=atomic.startWrite()
            try{out.write(meta.toString(2).toByteArray(Charsets.UTF_8));atomic.finishWrite(out)}catch(e:Exception){atomic.failWrite(out);throw e}
        }
        fun finish(elapsed:Long,complete:Boolean=true,activeElapsed:Long?=null){
            if(closed)return
            if(activeElapsed!=null){activeDuration=maxOf(activeDuration?:0,activeElapsed);activeDurationFinal=true}
            closed=true;duration=maxOf(duration,elapsed)
            var failure:Throwable?=null
            outputs.values.forEach{runCatching{it.close()}.onFailure{e->failure=e}}
            manifest(complete&&failure==null);failure?.let{throw it}
        }
        override fun close(){finish(duration,false)}
    }
}
