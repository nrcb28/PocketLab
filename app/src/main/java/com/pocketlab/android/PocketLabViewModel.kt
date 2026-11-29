package com.pocketlab.android

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketlab.android.data.SessionStore
import com.pocketlab.android.engine.AndroidSensorEngine
import com.pocketlab.android.engine.AudioEngine
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.OutputStream

data class Reading(val values: List<Float>, val graph: List<Float>, val count: Long, val rate: Double?, val quality: SampleQuality, val dropped: Long, val statistics: SignalStatistics?, val audioRate: Int?, val clipped: Boolean, val estimated: Boolean)
data class LabUi(val state: SessionState = SessionState.IDLE, val readings: Map<Instrument,Reading> = emptyMap(), val error: String? = null, val startNs: Long = 0, val transitioning: Boolean = false)
class PocketLabViewModel(app: Application): AndroidViewModel(app) {
    private val engine = AndroidSensorEngine(app)
    private val store = SessionStore(app)
    val inventory = engine.discover()
    private val _ui = MutableStateFlow(LabUi())
    val ui = _ui.asStateFlow()
    private val _history = MutableStateFlow(store.list())
    val history = _history.asStateFlow()
    private var jobs = listOf<Job>()
    private var transition: Job? = null
    private var writer: SessionStore.Writer? = null
    private var active = setOf<Instrument>()
    private var sessionStart = 0L
    private var generation = 0L
    private val metrics = mutableMapOf<Instrument,StreamMetrics>()
    private val graphs = mutableMapOf<Instrument,ArrayDeque<Float>>()
    private val audio = setOf(Instrument.AUDIO_LEVEL,Instrument.AUDIO_SPECTRUM)
    fun start(instruments: Set<Instrument>, record: Boolean, title: String) {
        if (_ui.value.state in setOf(SessionState.RECORDING,SessionState.PAUSED,SessionState.PREPARING,SessionState.STOPPING,SessionState.SAVING)) return
        if (instruments.isEmpty()) return
        if (instruments.any { i -> inventory.none { it.instrument == i && it.available } }) { _ui.value=LabUi(error="E001 Sensor ausente"); return }
        active=instruments.toSet(); metrics.clear(); graphs.clear()
        sessionStart=SystemClock.elapsedRealtimeNanos()
        _ui.value=LabUi(SessionState.PREPARING,startNs=sessionStart)
        transition=viewModelScope.launch {
            try {
                if(record) writer=withContext(Dispatchers.IO){store.open(title.ifBlank{"Experimento"},sessionStart)}
                if (_ui.value.state != SessionState.PREPARING) return@launch
                _ui.value=LabUi(SessionState.RECORDING,startNs=sessionStart); subscribe()
            } catch(e: CancellationException){throw e}
            catch(e: Exception){_ui.value=LabUi(SessionState.ERROR,error=e.message)}
        }
    }
    private fun subscribe() {
        val token=++generation
        val groups=active.filterNot{it in audio}.map { setOf(it) }.toMutableList()
        val selectedAudio=active.intersect(audio)
        if(selectedAudio.isNotEmpty()) groups.add(selectedAudio)
        jobs=groups.map { group ->
            viewModelScope.launch(start=CoroutineStart.LAZY) {
                val lastUi=mutableMapOf<Instrument,Long>()
                try {
                    val source=if(group.any{it in audio}) AudioEngine.observe(group) else engine.observe(group.first())
                    source.collect { s ->
                        if(token!=generation || _ui.value.state!=SessionState.RECORDING || s.timestampNs<sessionStart)return@collect
                        val w=writer
                        if(w!=null)withContext(Dispatchers.IO){w.write(s)}
                        if(token!=generation)return@collect
                        val i=s.instrument
                        val m=metrics.getOrPut(i){StreamMetrics()}
                        val graph=graphs.getOrPut(i){ArrayDeque()}
                        val y=if(s.values.size==3)Dsp.magnitude(s.values)else s.values.first()
                        m.accept(s.sequence,s.timestampNs,if(i==Instrument.AUDIO_SPECTRUM)null else y.toDouble())
                        if(i==Instrument.AUDIO_SPECTRUM){graph.clear();graph.addAll(s.values)}
                        else {graph.addLast(y);if(graph.size>180)graph.removeFirst()}
                        val previous=lastUi[i]
                        if(previous==null || s.timestampNs-previous>=66_000_000L){
                            lastUi[i]=s.timestampNs
                            _ui.update{it.copy(readings=it.readings+(i to Reading(s.values,graph.toList(),m.count,m.rate(),s.quality,m.dropped,m.statistics(),s.audioSampleRateHz,s.clipped,s.timestampEstimated)))}
                        }
                    }
                }catch(e:CancellationException){throw e}
                catch(e:Exception){if(token==generation){_ui.update{it.copy(error=e.message?:"E003 Adquisición")};stop(false)}}
            }
        }
        jobs.forEach{it.start()}
    }
    fun pause(){
        if(_ui.value.state!=SessionState.RECORDING)return
        generation++;val pending=jobs;jobs=emptyList()
        _ui.update{it.copy(state=SessionState.PAUSED,transitioning=true)}
        pending.forEach{it.cancel()}
        transition=viewModelScope.launch{
            pending.joinAll()
            _ui.update{it.copy(transitioning=false)}
        }
    }
    fun resume(){
        if(_ui.value.state!=SessionState.PAUSED || _ui.value.transitioning)return
        metrics.values.forEach{it.newSegment()};graphs.clear()
        _ui.update{it.copy(transitioning=true)}
        transition=viewModelScope.launch{
            try {
                withContext(Dispatchers.IO){writer?.newSegment()}
                if(_ui.value.state==SessionState.PAUSED){
                    _ui.update{it.copy(state=SessionState.RECORDING,transitioning=false)};subscribe()
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error=e.message,transitioning=false)};stop(false)}
        }
    }
    fun stop(success:Boolean=true){
        if(_ui.value.state !in setOf(SessionState.RECORDING,SessionState.PAUSED,SessionState.PREPARING))return
        if(_ui.value.state==SessionState.PREPARING)return
        generation++;val pending=jobs;jobs=emptyList();pending.forEach{it.cancel()}
        val prior=transition
        _ui.update{it.copy(state=SessionState.STOPPING,transitioning=false)}
        transition=viewModelScope.launch{
            prior?.join();pending.joinAll()
            val w=writer;writer=null
            _ui.update{it.copy(state=SessionState.SAVING)}
            val result=withContext(Dispatchers.IO){runCatching{w?.finish(SystemClock.elapsedRealtimeNanos()-sessionStart,success)}}
            _history.value=withContext(Dispatchers.IO){store.list()}
            _ui.update{it.copy(state=if(success && result.isSuccess)SessionState.COMPLETED else SessionState.ERROR,error=result.exceptionOrNull()?.message?:it.error)}
        }
    }
    fun export(id:String,out:OutputStream){viewModelScope.launch{withContext(Dispatchers.IO){runCatching{out.use{store.export(id,it)}}}.onFailure{e->_ui.update{it.copy(error="E007 "+e.message)}}}}
    override fun onCleared(){jobs.forEach{it.cancel()};runCatching{writer?.close()};super.onCleared()}
}
