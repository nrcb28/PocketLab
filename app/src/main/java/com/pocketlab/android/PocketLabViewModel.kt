package com.pocketlab.android

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketlab.android.data.SessionStore
import com.pocketlab.android.data.SettingsStore
import com.pocketlab.android.engine.AndroidSensorEngine
import com.pocketlab.android.engine.AudioEngine
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import java.io.OutputStream

data class Reading(
    val values:List<Float>,val graph:List<Float>,val count:Long,val rate:Double?,
    val quality:SampleQuality,val dropped:Long,val statistics:SignalStatistics?,
    val audioRate:Int?,val clipped:Boolean,val estimated:Boolean,
    val spectrogram:List<List<Float>> = emptyList()
)
data class LabUi(
    val state:SessionState=SessionState.IDLE,val readings:Map<Instrument,Reading> = emptyMap(),
    val error:String?=null,val startNs:Long=0,val transitioning:Boolean=false,
    val ready:Boolean=false,val settings:AcquisitionSettings=AcquisitionSettings()
)
private sealed interface WriteCommand {
    data class Sample(val value:SensorSample):WriteCommand
    data object Segment:WriteCommand
    data class Finish(val elapsed:Long,val complete:Boolean):WriteCommand
}
class PocketLabViewModel(app:Application):AndroidViewModel(app){
    private val engine=AndroidSensorEngine(app)
    private val store=SessionStore(app)
    private val settingsStore=SettingsStore(app)
    val inventory=engine.discover()
    private val _ui=MutableStateFlow(LabUi())
    val ui=_ui.asStateFlow()
    private val _history=MutableStateFlow(emptyList<SessionStore.Saved>())
    val history=_history.asStateFlow()
    private var jobs=listOf<Job>()
    private var transition:Job?=null
    private var queue:Channel<WriteCommand>?=null
    private var actor:Job?=null
    private var actorResult:CompletableDeferred<Throwable?>?=null
    private var active=setOf<Instrument>()
    private var sessionStart=0L
    private var generation=0L
    private var foreground=true
    private var detailJob:Job?=null
    private val _detail=MutableStateFlow<SessionStore.SessionDetail?>(null)
    val detail=_detail.asStateFlow()
    private val _fileBusy=MutableStateFlow(false)
    val fileBusy=_fileBusy.asStateFlow()
    private var sessionSettings=AcquisitionSettings()
    private val metrics=mutableMapOf<Instrument,StreamMetrics>()
    private val graphs=mutableMapOf<Instrument,ArrayDeque<Float>>()
    private val heat=ArrayDeque<List<Float>>()
    private val audio=setOf(Instrument.AUDIO_LEVEL,Instrument.AUDIO_SPECTRUM)
    init {
        viewModelScope.launch {
            val result=withContext(Dispatchers.IO){
                runCatching { store.recover(); store.list() }
            }
            result.onSuccess{_history.value=it}
            val cfg=try{settingsStore.load()}catch(e:CancellationException){throw e}catch(e:Exception){_ui.update{it.copy(error="E008 "+e.message)};AcquisitionSettings()}
            _ui.update{it.copy(ready=true,settings=cfg,error=result.exceptionOrNull()?.let{e->"E009 "+e.message}?:it.error)}
        }
    }
    fun onForeground(){foreground=true}
    fun onBackground(){foreground=false;pause()}
    private fun busy()=_ui.value.state in setOf(SessionState.RECORDING,SessionState.PAUSED,SessionState.PREPARING,SessionState.STOPPING,SessionState.SAVING)
    fun updateSettings(value:AcquisitionSettings){
        if(busy()||!_ui.value.ready||_ui.value.transitioning)return
        _ui.update{it.copy(transitioning=true,error=null)}
        viewModelScope.launch{
            try{settingsStore.save(value);_ui.update{it.copy(settings=value,readings=emptyMap())}}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E008 "+e.message)}}
            finally{_ui.update{it.copy(transitioning=false)}}
        }
    }
    fun start(instruments:Set<Instrument>,record:Boolean,title:String){
        if(_fileBusy.value||busy()||!foreground||!_ui.value.ready||_ui.value.transitioning||instruments.isEmpty())return
        if(instruments.any{i->inventory.none{it.instrument==i&&it.available}}){_ui.update{it.copy(error="E001 Sensor ausente")};return}
        active=instruments.toSet();metrics.clear();graphs.clear();heat.clear()
        sessionSettings=_ui.value.settings
        sessionStart=SystemClock.elapsedRealtimeNanos()
        _ui.update{it.copy(state=SessionState.PREPARING,readings=emptyMap(),error=null,startNs=sessionStart)}
        transition=viewModelScope.launch{
            try{
                if(record){
                    // The writer is owned by one IO coroutine; samples no longer dispatch per record.
                    val commands=Channel<WriteCommand>(512)
                    val completion=CompletableDeferred<Throwable?>()
                    queue=commands;actorResult=completion
                    val opened=CompletableDeferred<Unit>()
                    actor=viewModelScope.launch(Dispatchers.IO){
                        var writer:SessionStore.Writer?=null
                        var failure:Throwable?=null
                        var finished=false
                        try{
                            val w=store.open(title.ifBlank{"Experimento"},sessionStart,sessionSettings)
                            writer=w;opened.complete(Unit)
                            for(cmd in commands){
                                when(cmd){
                                    is WriteCommand.Sample->w.write(cmd.value)
                                    WriteCommand.Segment->w.newSegment()
                                    is WriteCommand.Finish->{w.finish(cmd.elapsed,cmd.complete);finished=true;break}
                                }
                            }
                        }catch(e:CancellationException){failure=e;throw e}
                        catch(e:Exception){failure=e;opened.completeExceptionally(e)}
                        finally{
                            if(!finished)runCatching{writer?.close()}.onFailure{if(failure==null)failure=it}
                            if(!opened.isCompleted)opened.cancel()
                            commands.cancel();completion.complete(failure)
                            val err=failure
                            if(err!=null&&err !is CancellationException)viewModelScope.launch{
                                if(_ui.value.state in setOf(SessionState.RECORDING,SessionState.PAUSED)){
                                    _ui.update{it.copy(error="E005 "+err.message)};stop(false)
                                }
                            }
                        }
                    }
                    opened.await()
                }
                if(foreground){_ui.update{it.copy(state=SessionState.RECORDING)};subscribe()}
                else _ui.update{it.copy(state=SessionState.PAUSED)}
            }catch(e:CancellationException){throw e}
            catch(e:Exception){queue?.cancel();queue=null;_ui.update{it.copy(state=SessionState.ERROR,error=e.message)}}
        }
    }
    private fun subscribe(){
        val token=++generation
        val groups=active.filterNot{it in audio}.map{setOf(it)}.toMutableList()
        val selectedAudio=active.intersect(audio)
        if(selectedAudio.isNotEmpty())groups.add(selectedAudio)
        jobs=groups.map{group->
            viewModelScope.launch(start=CoroutineStart.LAZY){
                val lastUi=mutableMapOf<Instrument,Long>()
                try{
                    val source=if(group.any{it in audio})AudioEngine.observe(group,sessionSettings)else engine.observe(group.first(),sessionSettings)
                    source.collect{raw->
                        if(token!=generation||_ui.value.state!=SessionState.RECORDING||raw.timestampNs<sessionStart)return@collect
                        val s=sessionSettings.calibrate(raw)
                        // Bounded queue applies backpressure. Hardware buffer sequence gaps remain observable.
                        queue?.send(WriteCommand.Sample(s))
                        if(token!=generation)return@collect
                        val i=s.instrument
                        val m=metrics.getOrPut(i){StreamMetrics()}
                        val graph=graphs.getOrPut(i){ArrayDeque()}
                        val y=if(s.values.size==3)Dsp.magnitude(s.values)else s.values.first()
                        m.accept(s.sequence,s.timestampNs,if(i==Instrument.AUDIO_SPECTRUM)null else y.toDouble())
                        if(i!=Instrument.AUDIO_SPECTRUM){graph.addLast(y);if(graph.size>180)graph.removeFirst()}
                        val previous=lastUi[i]
                        if(previous==null||s.timestampNs-previous>=66_000_000L){
                            lastUi[i]=s.timestampNs
                            if(i==Instrument.AUDIO_SPECTRUM){
                                graph.clear()
                                // Limit rendered points; retain full-resolution values in binary storage and peak analysis.
                                graph.addAll(compressSpectrum(s.values,256))
                                heat.addLast(compressSpectrum(s.values,64))
                                if(heat.size>48)heat.removeFirst()
                            }
                            _ui.update{it.copy(readings=it.readings+(i to Reading(s.values,graph.toList(),m.count,m.rate(),s.quality,m.dropped,m.statistics(),s.audioSampleRateHz,s.clipped,s.timestampEstimated,if(i==Instrument.AUDIO_SPECTRUM)heat.toList()else emptyList())))}
                        }
                    }
                }catch(e:CancellationException){throw e}
                catch(e:Exception){if(token==generation){_ui.update{it.copy(error=e.message?:"E003 Adquisición")};stop(false)}}
            }
        }
        jobs.forEach{it.start()}
    }
    private fun compressSpectrum(values:List<Float>,limit:Int):List<Float>{
        if(values.size<=limit)return values.toList()
        return List(limit){i->
            val first=i*values.size/limit;val end=(i+1)*values.size/limit
            var max=Float.NEGATIVE_INFINITY
            for(k in first until end)max=maxOf(max,values[k])
            max
        }
    }
    fun pause(){
        if(_ui.value.state!=SessionState.RECORDING)return
        generation++;val pending=jobs;jobs=emptyList()
        _ui.update{it.copy(state=SessionState.PAUSED,transitioning=true)}
        pending.forEach{it.cancel()}
        transition=viewModelScope.launch{pending.joinAll();_ui.update{it.copy(transitioning=false)}}
    }
    fun resume(){
        if(!foreground||_ui.value.state!=SessionState.PAUSED||_ui.value.transitioning)return
        metrics.values.forEach{it.newSegment()};graphs.clear();heat.clear()
        _ui.update{it.copy(transitioning=true)}
        transition=viewModelScope.launch{
            try{
                queue?.send(WriteCommand.Segment)
                if(_ui.value.state==SessionState.PAUSED){
                    _ui.update{it.copy(state=if(foreground)SessionState.RECORDING else SessionState.PAUSED,transitioning=false)}
                    if(foreground)subscribe()
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error=e.message,transitioning=false)};stop(false)}
        }
    }
    fun stop(success:Boolean=true){
        if(_ui.value.state !in setOf(SessionState.RECORDING,SessionState.PAUSED))return
        generation++;val pending=jobs;jobs=emptyList();pending.forEach{it.cancel()}
        val prior=transition
        val elapsed=SystemClock.elapsedRealtimeNanos()-sessionStart
        _ui.update{it.copy(state=SessionState.STOPPING,transitioning=false)}
        transition=viewModelScope.launch{
            prior?.join();pending.joinAll()
            _ui.update{it.copy(state=SessionState.SAVING)}
            val q=queue;val a=actor;val result=actorResult
            val sendError=try{q?.send(WriteCommand.Finish(elapsed,success));null}catch(e:CancellationException){if(!currentCoroutineContext().isActive)throw e;e}catch(e:Exception){e}
            q?.close();a?.join()
            val failure=result?.await()?:sendError
            queue=null;actor=null;actorResult=null
            val listResult=withContext(Dispatchers.IO){runCatching{store.list()}}
            listResult.onSuccess{_history.value=it}
            _ui.update{it.copy(state=if(success&&failure==null)SessionState.COMPLETED else SessionState.ERROR,error=failure?.message?:listResult.exceptionOrNull()?.message?:it.error)}
        }
    }
    fun export(id:String,out:OutputStream){
        if(_fileBusy.value){runCatching{out.close()};return}
        _fileBusy.value=true
        viewModelScope.launch{
            try{withContext(Dispatchers.IO){out.use{store.export(id,it)}}}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E007 "+e.message)}}
            finally{_fileBusy.value=false}
        }
    }
    fun inspect(id:String){
        if(_fileBusy.value)return
        _detail.value=null;_fileBusy.value=true
        detailJob=viewModelScope.launch{
            try{_detail.value=withContext(Dispatchers.IO){val ctx=currentCoroutineContext();store.detail(id){ctx.ensureActive()}}}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E009 "+e.message)}}
            finally{_fileBusy.value=false}
        }
    }
    fun closeDetail(){detailJob?.cancel();_detail.value=null}
    fun delete(id:String){
        if(_fileBusy.value||busy())return
        _fileBusy.value=true
        viewModelScope.launch{
            try{_history.value=withContext(Dispatchers.IO){store.delete(id);store.list()};_detail.value=null}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E009 "+e.message)}}
            finally{_fileBusy.value=false}
        }
    }
    override fun onCleared(){jobs.forEach{it.cancel()};queue?.cancel();super.onCleared()}
}
