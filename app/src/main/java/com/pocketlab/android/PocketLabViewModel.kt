package com.pocketlab.android

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketlab.android.data.SessionStore
import com.pocketlab.android.engine.AndroidSensorEngine
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.OutputStream

data class Reading(val values:List<Float>,val graph:List<Float>,val count:Long,val rate:Double?,val quality:SampleQuality)
data class LabUi(val state:SessionState=SessionState.IDLE,val readings:Map<Instrument,Reading> = emptyMap(),val error:String?=null,val startNs:Long=0)
class PocketLabViewModel(app:Application):AndroidViewModel(app){
    private val engine=AndroidSensorEngine(app)
    private val store=SessionStore(app)
    val inventory=engine.discover()
    private val _ui=MutableStateFlow(LabUi())
    val ui=_ui.asStateFlow()
    private val _history=MutableStateFlow(store.list())
    val history=_history.asStateFlow()
    private var jobs=listOf<Job>()
    private var writer:SessionStore.Writer?=null
    private var active=setOf<Instrument>()
    private var sessionStart=0L
    private var generation=0L
    fun start(instruments:Set<Instrument>,record:Boolean,title:String){
        if(_ui.value.state in setOf(SessionState.RECORDING,SessionState.PAUSED,SessionState.PREPARING,SessionState.STOPPING,SessionState.SAVING))return
        if(instruments.isEmpty())return
        if(instruments.any{i->inventory.none{it.instrument==i && it.available}}){_ui.value=LabUi(error="E001 Sensor ausente");return}
        if(Instrument.AUDIO_LEVEL in instruments && Instrument.AUDIO_SPECTRUM in instruments){_ui.value=LabUi(error="Seleccione solo un instrumento de audio por sesión");return}
        active=instruments;sessionStart=SystemClock.elapsedRealtimeNanos()
        _ui.value=LabUi(SessionState.PREPARING,startNs=sessionStart)
        try{writer=if(record)store.open(title.ifBlank{"Experimento"},sessionStart)else null}
        catch(e:Exception){_ui.value=LabUi(SessionState.ERROR,error=e.message);return}
        _ui.value=LabUi(SessionState.RECORDING,startNs=sessionStart);subscribe()
    }
    private fun subscribe(){
        val token=++generation
        jobs=active.map {i->
            viewModelScope.launch {
                var lastTime=0L;var lastUi=0L;var count=_ui.value.readings[i]?.count?:0;var firstTime=0L;var local=0L
                val graph=ArrayDeque<Float>()
                try{
                    engine.observe(i).collect{s->
                        if(token!=generation || _ui.value.state!=SessionState.RECORDING)return@collect
                        val w=writer
                        if(w!=null)withContext(Dispatchers.IO){w.write(s)}
                        if(token!=generation)return@collect
                        count++;local++
                        if(firstTime==0L)firstTime=s.timestampNs
                        if(s.timestampNs-lastUi>=66_000_000L || lastUi==0L){
                            val y=if(s.values.size==3)Dsp.magnitude(s.values)else s.values.first()
                            if(i==Instrument.AUDIO_SPECTRUM){graph.clear();graph.addAll(s.values)}
                            else{graph.addLast(y);if(graph.size>180)graph.removeFirst()}
                            val rate=if(local>1 && s.timestampNs>firstTime)(local-1)*1e9/(s.timestampNs-firstTime)else null
                            lastUi=s.timestampNs;lastTime=s.timestampNs
                            _ui.update{it.copy(readings=it.readings+(i to Reading(s.values,graph.toList(),count,rate,s.quality)))}
                        }
                    }
                }catch(e:CancellationException){throw e}
                catch(e:Exception){if(token==generation){_ui.update{it.copy(error=e.message?:"E003 Adquisición")};stop(false)}}
            }
        }
    }
    fun pause(){
        if(_ui.value.state!=SessionState.RECORDING)return
        generation++;jobs.forEach{it.cancel()};_ui.update{it.copy(state=SessionState.PAUSED)}
    }
    fun resume(){if(_ui.value.state==SessionState.PAUSED){_ui.update{it.copy(state=SessionState.RECORDING)};subscribe()}}
    fun stop(success:Boolean=true){
        if(_ui.value.state !in setOf(SessionState.RECORDING,SessionState.PAUSED))return
        generation++;jobs.forEach{it.cancel()};val pending=jobs;jobs=emptyList()
        val w=writer;writer=null
        _ui.update{it.copy(state=SessionState.STOPPING)}
        viewModelScope.launch{
            pending.joinAll()
            _ui.update{it.copy(state=SessionState.SAVING)}
            val result=withContext(Dispatchers.IO){runCatching{w?.finish(SystemClock.elapsedRealtimeNanos()-sessionStart,success)}}
            _history.value=store.list()
            _ui.update{it.copy(state=if(success && result.isSuccess)SessionState.COMPLETED else SessionState.ERROR,error=result.exceptionOrNull()?.message?:it.error)}
        }
    }
    fun export(id:String,out:OutputStream){viewModelScope.launch{withContext(Dispatchers.IO){runCatching{out.use{store.export(id,it)}}}.onFailure{e->_ui.update{it.copy(error="E007 "+e.message)}}}}
    override fun onCleared(){jobs.forEach{it.cancel()};runCatching{writer?.close()};super.onCleared()}
}
