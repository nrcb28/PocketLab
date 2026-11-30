package com.pocketlab.android

import android.app.Application
import android.os.SystemClock
import android.os.PowerManager
import android.os.BatteryManager
import android.os.Process
import android.net.Uri
import android.content.Context
import com.pocketlab.android.data.ScientificReport
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketlab.android.data.SessionStore
import com.pocketlab.android.data.SettingsStore
import com.pocketlab.android.data.CalibrationHistory
import com.pocketlab.android.engine.AndroidSensorEngine
import com.pocketlab.android.engine.AudioEngine
import com.pocketlab.android.engine.BleEngine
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
    val ready:Boolean=false,val settings:AcquisitionSettings=AcquisitionSettings(),
    val thermalStatus:Int?=null,val batteryPercent:Int?=null,
    val performance:PerformanceSnapshot?=null,
    val activeElapsedNs:Long=0,val limitNs:Long?=null,val recordingToFile:Boolean=false,val markerCount:Int=0
)
private sealed interface WriteCommand {
    data class Sample(val value:SensorSample):WriteCommand
    data object Segment:WriteCommand
    data class Marker(val value:ExperimentMarker):WriteCommand
    data class Checkpoint(val elapsed:Long,val activeElapsed:Long):WriteCommand
    data class Finish(val elapsed:Long,val complete:Boolean,val activeElapsed:Long):WriteCommand
}
class PocketLabViewModel(app:Application):AndroidViewModel(app){
    private val engine=AndroidSensorEngine(app)
    private val store=SessionStore(app)
    private val settingsStore=SettingsStore(app)
    private val calibrationHistory=CalibrationHistory(app)
    internal val profileHistory=MutableStateFlow(calibrationHistory.read())
    internal val lastCalibrationChange=MutableStateFlow(calibrationHistory.lastChanged())
    internal val verificationDates=MutableStateFlow(calibrationHistory.verificationDates())
    private val performancePrefs=app.getSharedPreferences("performance",Context.MODE_PRIVATE)
    private val _eco=MutableStateFlow(performancePrefs.getBoolean("eco",false))
    val eco=_eco.asStateFlow()
    fun setEco(value:Boolean){_eco.value=value;performancePrefs.edit().putBoolean("eco",value).apply()}
    private fun refreshIntervalMs():Long=if(_eco.value||(_ui.value.batteryPercent?:100)<=20||(_ui.value.thermalStatus?:0)>=PowerManager.THERMAL_STATUS_MODERATE)500L else 100L
    private fun markVerification(i:Instrument){calibrationHistory.markVerified(i,System.currentTimeMillis());verificationDates.value=calibrationHistory.verificationDates()}
    val inventory=engine.discover()
    private val _ui=MutableStateFlow(LabUi())
    val ui=_ui.asStateFlow()
    private val _notice=MutableStateFlow<Int?>(null)
    val notice=_notice.asStateFlow()
    fun clearNotice(){_notice.value=null}
    private val _history=MutableStateFlow(emptyList<SessionStore.Saved>())
    val history=_history.asStateFlow()
    private var jobs=listOf<Job>()
    private var transition:Job?=null
    private var queue:Channel<WriteCommand>?=null
    private var actor:Job?=null
    private var actorResult:CompletableDeferred<Throwable?>?=null
    private var active=setOf<Instrument>()
    private var sessionStart=0L
    private var segmentStart=0L
    private var experimentClock=ExperimentClock()
    private var timerJob:Job?=null
    private var checkpointJob:Job?=null
    private var generation=0L
    private var foreground=true
    private var scanJob:Job?=null
    private val _bleDevices=MutableStateFlow<List<BleEngine.Device>>(emptyList())
    val bleDevices=_bleDevices.asStateFlow()
    private val _bleScanning=MutableStateFlow(false)
    val bleScanning=_bleScanning.asStateFlow()
    private val _bleSelected=MutableStateFlow<BleEngine.Device?>(null)
    val bleSelected=_bleSelected.asStateFlow()
    private var detailJob:Job?=null
    private var healthJob:Job?=null
    private val power=app.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val battery=app.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val _detail=MutableStateFlow<SessionStore.SessionDetail?>(null)
    val detail=_detail.asStateFlow()
    private val _comparison=MutableStateFlow<Pair<SessionStore.SessionDetail,SessionStore.SessionDetail>?>(null)
    val comparison=_comparison.asStateFlow()
    private val _fileBusy=MutableStateFlow(false)
    val fileBusy=_fileBusy.asStateFlow()
    private var sessionSettings=AcquisitionSettings()
    private var performanceMeter=PerformanceMeter()
    private val metrics=mutableMapOf<Instrument,StreamMetrics>()
    private val graphs=mutableMapOf<Instrument,ArrayDeque<Float>>()
    private val heat=ArrayDeque<List<Float>>()
    private val pendingReadings=mutableMapOf<Instrument,Reading>()
    private var renderJob:Job?=null
    private fun publishReadings(){if(pendingReadings.isNotEmpty()){val updates=pendingReadings.toMap();pendingReadings.clear();_ui.update{it.copy(readings=it.readings+updates)}}}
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
    fun onForeground(){foreground=true;refreshHealth()}
    private fun refreshHealth(){
        val status=runCatching{power.currentThermalStatus}.getOrNull()
        val percent=runCatching{battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}.getOrNull()?.takeIf{it in 0..100}
        _ui.update{it.copy(thermalStatus=status,batteryPercent=percent)}
    }
    fun onBackground(){foreground=false;scanJob?.cancel();cancelAutoCalibration();cancelExtendedCalibration();pause()}
    fun scanBle(){
        if(!foreground||busy()||_ui.value.transitioning||_bleScanning.value)return
        _bleDevices.value=emptyList();_bleScanning.value=true
        scanJob=viewModelScope.launch{
            try{engine.ble.scan().collect{device->_bleDevices.update{list->(list.filterNot{it.address==device.address}+device).sortedByDescending{it.rssi}.take(30)}}}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E003 BLE: "+e.message)}}
            finally{_bleScanning.value=false}
        }
    }
    fun selectBle(device:BleEngine.Device){if(!busy()){_bleSelected.value=device;engine.bleAddress=device.address}}
    private fun busy()=_ui.value.state in setOf(SessionState.RECORDING,SessionState.PAUSED,SessionState.PREPARING,SessionState.STOPPING,SessionState.SAVING)
    data class AutoCalibrationUi(val running:Boolean=false,val instrument:Instrument?=null,val count:Int=0,
        val result:AutoCalibration.Result?=null,val baseline:AcquisitionSettings?=null,val failure:Boolean=false)
    private val _autoCalibration=MutableStateFlow(AutoCalibrationUi())
    val autoCalibration=_autoCalibration.asStateFlow()
    private var calibrationJob:Job?=null
    fun beginAutoCalibration(instrument:Instrument){
        val current=_ui.value
        if(!foreground||busy()||!current.ready||current.transitioning||_fileBusy.value||_bleScanning.value||
            instrument !in AutoCalibration.supported||inventory.none{it.instrument==instrument&&it.available})return
        refreshHealth()
        if((_ui.value.thermalStatus?:0)>=PowerManager.THERMAL_STATUS_SEVERE){_ui.update{it.copy(error="E011")};return}
        _ui.update{it.copy(transitioning=true,error=null)}
        _autoCalibration.value=AutoCalibrationUi(true,instrument,baseline=current.settings)
        calibrationJob=viewModelScope.launch{
            val rows=ArrayList<SensorSample>()
            try{
                withTimeoutOrNull(4500L){
                    engine.observe(instrument,current.settings).take(AutoCalibration.MAX_SAMPLES).collect{sample->
                        rows.add(sample)
                        if(rows.size%10==0){
                            _autoCalibration.update{it.copy(count=rows.size)}
                            if(power.currentThermalStatus>=PowerManager.THERMAL_STATUS_SEVERE)throw IllegalStateException("E011")
                        }
                    }
                }
                val result=AutoCalibration.estimate(instrument,rows)
                if(result.status==AutoCalibration.Status.ACCEPTABLE)markVerification(instrument)
                _autoCalibration.value=AutoCalibrationUi(false,instrument,rows.size,result,current.settings)
            }catch(e:CancellationException){_autoCalibration.value=AutoCalibrationUi();throw e}
            catch(e:Exception){_autoCalibration.value=AutoCalibrationUi(instrument=instrument,failure=true);if(e.message=="E011")_ui.update{it.copy(error="E011")}}
            finally{_ui.update{it.copy(transitioning=false)}}
        }
    }
    fun cancelAutoCalibration(){
        if(_autoCalibration.value.running)calibrationJob?.cancel()
        _autoCalibration.value=AutoCalibrationUi()
    }
    fun applyAutoCalibration(){
        val candidate=_autoCalibration.value
        val result=candidate.result?:return
        val instrument=candidate.instrument?:return
        val current=_ui.value
        if(!foreground||busy()||current.transitioning||candidate.baseline!=current.settings||
            result.status!=AutoCalibration.Status.ACCEPTABLE)return
        val next=current.settings.copy(offsets=current.settings.offsets+(instrument to result.offsets),accelerometerScale=if(instrument==Instrument.ACCELEROMETER)null else current.settings.accelerometerScale)
        _autoCalibration.value=AutoCalibrationUi()
        updateSettings(next)
    }
    data class ExtendedUi(val mode:ExtendedCalibration.Mode=ExtendedCalibration.Mode.SIX_FACE,val instrument:Instrument=Instrument.ACCELEROMETER,
        val running:Boolean=false,val faces:List<List<Float>> = emptyList(),val count:Int=0,
        val result:ExtendedCalibration.Result?=null,val baseline:AcquisitionSettings?=null)
    private val _extended=MutableStateFlow(ExtendedUi())
    val extended=_extended.asStateFlow()
    private var extendedJob:Job?=null
    fun selectExtended(mode:ExtendedCalibration.Mode,instrument:Instrument){
        if(_ui.value.transitioning)return
        val valid=when(mode){ExtendedCalibration.Mode.SIX_FACE->instrument==Instrument.ACCELEROMETER;ExtendedCalibration.Mode.MAGNETIC->instrument==Instrument.MAGNETOMETER;ExtendedCalibration.Mode.REFERENCE->instrument in ExtendedCalibration.references}
        if(valid)_extended.value=ExtendedUi(mode,instrument)
    }
    fun captureExtended(reference:Double?=null){
        val old=_extended.value;val cfg=_ui.value
        if(!foreground||busy()||!cfg.ready||cfg.transitioning||_fileBusy.value||_bleScanning.value||
            inventory.none{it.instrument==old.instrument&&it.available}||old.faces.size>=6)return
        if(old.mode==ExtendedCalibration.Mode.REFERENCE&&(reference==null||!reference.isFinite()))return
        if(old.baseline!=null&&old.baseline!=cfg.settings){_extended.value=ExtendedUi(old.mode,old.instrument);return}
        refreshHealth()
        if((_ui.value.thermalStatus?:0)>=PowerManager.THERMAL_STATUS_SEVERE){_ui.update{it.copy(error="E011")};return}
        _ui.update{it.copy(transitioning=true,error=null)}
        _extended.value=old.copy(running=true,count=0,result=null,baseline=cfg.settings)
        extendedJob=viewModelScope.launch{
            val rows=ArrayList<SensorSample>()
            try{
                val duration=if(old.mode==ExtendedCalibration.Mode.MAGNETIC)16000L else if(old.mode==ExtendedCalibration.Mode.REFERENCE)12000L else 4500L
                withTimeoutOrNull(duration){
                    engine.observe(old.instrument,cfg.settings).take(3000).collect{sample->
                        rows.add(sample)
                        if(rows.size%10==0){
                            _extended.update{it.copy(count=rows.size)}
                            if(power.currentThermalStatus>=PowerManager.THERMAL_STATUS_SEVERE)throw IllegalStateException("E011")
                        }
                    }
                }
                val result=when(old.mode){
                    ExtendedCalibration.Mode.SIX_FACE->ExtendedCalibration.face(rows,old.faces.size)
                    ExtendedCalibration.Mode.MAGNETIC->ExtendedCalibration.magnetic(rows)
                    ExtendedCalibration.Mode.REFERENCE->ExtendedCalibration.external(old.instrument,requireNotNull(reference),rows)
                }
                if(old.mode==ExtendedCalibration.Mode.SIX_FACE&&result.status==ExtendedCalibration.Status.ACCEPTABLE){
                    val faces=old.faces+listOf(result.observed)
                    val finalResult=if(faces.size==6)ExtendedCalibration.sixFace(faces)else null
                    if(finalResult?.status==ExtendedCalibration.Status.ACCEPTABLE)markVerification(old.instrument)
                    _extended.value=old.copy(running=false,faces=faces,count=rows.size,result=finalResult,baseline=cfg.settings)
                }else {
                    if(result.status==ExtendedCalibration.Status.ACCEPTABLE)markVerification(old.instrument)
                    _extended.value=old.copy(running=false,count=rows.size,result=result,baseline=cfg.settings)
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){_extended.value=old.copy(running=false,result=ExtendedCalibration.Result(ExtendedCalibration.Status.INVALID),baseline=cfg.settings);if(e.message=="E011")_ui.update{it.copy(error="E011")}}
            finally{_ui.update{it.copy(transitioning=false)}}
        }
    }
    fun cancelExtendedCalibration(){
        if(_extended.value.running)extendedJob?.cancel()
        val old=_extended.value;_extended.value=ExtendedUi(old.mode,old.instrument)
    }
    fun applyExtendedCalibration(applyScale:Boolean){
        val old=_extended.value;val result=old.result?:return;val cfg=_ui.value
        if(!foreground||busy()||cfg.transitioning||old.baseline!=cfg.settings||result.status!=ExtendedCalibration.Status.ACCEPTABLE||result.offsets.size!=old.instrument.dimensions)return
        val scale=if(old.instrument!=Instrument.ACCELEROMETER)cfg.settings.accelerometerScale else if(applyScale&&old.mode==ExtendedCalibration.Mode.SIX_FACE)result.scale.takeIf{it.size==3&&it.all{v->v.isFinite()&&v in .85f..1.15f}} else null
        if(applyScale&&old.instrument==Instrument.ACCELEROMETER&&scale==null)return
        updateSettings(cfg.settings.copy(offsets=cfg.settings.offsets+(old.instrument to result.offsets),accelerometerScale=scale))
        cancelExtendedCalibration()
    }
    internal fun restoreCalibrationProfile(entry:CalibrationHistory.Entry){
        val cfg=_ui.value
        if(!foreground||busy()||cfg.transitioning||!cfg.ready)return
        updateSettings(cfg.settings.copy(offsets=entry.offsets,accelerometerScale=entry.scale))
    }
    fun updateSettings(value:AcquisitionSettings){
        if(busy()||!_ui.value.ready||_ui.value.transitioning)return
        val previous=_ui.value.settings
        _ui.update{it.copy(transitioning=true,error=null)}
        viewModelScope.launch{
            try{settingsStore.save(value);_ui.update{it.copy(settings=value,readings=emptyMap())};_notice.value=R.string.ux_settings_success
                if(previous.offsets!=value.offsets||previous.accelerometerScale!=value.accelerometerScale){runCatching{calibrationHistory.record(previous.offsets,System.currentTimeMillis(),previous.accelerometerScale);profileHistory.value=calibrationHistory.read();lastCalibrationChange.value=calibrationHistory.lastChanged()}}
            }
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E008 "+e.message)}}
            finally{_ui.update{it.copy(transitioning=false)}}
        }
    }
    fun start(instruments:Set<Instrument>,record:Boolean,title:String,plan:ExperimentPlan=ExperimentPlan()){
        if(_bleScanning.value||_fileBusy.value||busy()||!foreground||!_ui.value.ready||_ui.value.transitioning||instruments.isEmpty())return
        refreshHealth()
        if((_ui.value.thermalStatus?:0)>=PowerManager.THERMAL_STATUS_SEVERE){_ui.update{it.copy(error="E011 Espera a que se enfríe el dispositivo")};return}
        if(instruments.any{i->inventory.none{it.instrument==i&&it.available}}){_ui.update{it.copy(error="E001 Sensor ausente")};return}
        if(Instrument.BLE in instruments&&engine.bleAddress==null){_ui.update{it.copy(error="Selecciona un dispositivo BLE en Inicio")};return}
        active=instruments.toSet();metrics.clear();graphs.clear();heat.clear();pendingReadings.clear()
        performanceMeter=PerformanceMeter()
        experimentClock=ExperimentClock(plan.limitNs)
        sessionSettings=_ui.value.settings
        sessionStart=SystemClock.elapsedRealtimeNanos()
        _ui.update{it.copy(state=SessionState.PREPARING,readings=emptyMap(),error=null,startNs=sessionStart,performance=null,activeElapsedNs=0,limitNs=plan.limitNs,recordingToFile=record,markerCount=0)}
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
                            val w=store.open(title.trim().take(160).ifBlank{"Experiment"},sessionStart,sessionSettings,plan,active)
                            writer=w;opened.complete(Unit)
                            for(cmd in commands){
                                when(cmd){
                                    is WriteCommand.Sample->w.write(cmd.value)
                                    WriteCommand.Segment->w.newSegment()
                                    is WriteCommand.Marker->w.mark(cmd.value)
                                    is WriteCommand.Checkpoint->w.checkpoint(cmd.elapsed,cmd.activeElapsed)
                                    is WriteCommand.Finish->{w.finish(cmd.elapsed,cmd.complete,cmd.activeElapsed);finished=true;break}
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
                                if(queue===commands&&_ui.value.state in setOf(SessionState.RECORDING,SessionState.PAUSED)){
                                    _ui.update{it.copy(error="E005 "+err.message)};stop(false)
                                }
                            }
                        }
                    }
                    opened.await()
                    checkpointJob=viewModelScope.launch{
                        while(isActive){
                            delay(1000)
                            val now=SystemClock.elapsedRealtimeNanos()
                            // A busy writer will receive a later heartbeat; do not queue unbounded ticks.
                            commands.trySend(WriteCommand.Checkpoint((now-sessionStart).coerceAtLeast(0),experimentClock.elapsed(now)))
                        }
                    }
                }
                if(foreground){_ui.update{it.copy(state=SessionState.RECORDING)};subscribe()}
                else _ui.update{it.copy(state=SessionState.PAUSED)}
            }catch(e:CancellationException){throw e}
            catch(e:Exception){checkpointJob?.cancel();checkpointJob=null;queue?.cancel();queue=null;_ui.update{it.copy(state=SessionState.ERROR,error=e.message)}}
        }
    }
    private fun subscribe(){
        val token=++generation
        segmentStart=SystemClock.elapsedRealtimeNanos()
        experimentClock.resume(segmentStart)
        timerJob?.cancel()
        timerJob=viewModelScope.launch(start=CoroutineStart.LAZY){
            while(isActive){
                val now=SystemClock.elapsedRealtimeNanos()
                _ui.update{it.copy(activeElapsedNs=experimentClock.elapsed(now))}
                if(experimentClock.expired(now)){stop();break}
                delay(minOf(200L,experimentClock.remaining(now)?.let{(it/1_000_000L).coerceAtLeast(1)}?:200L))
            }
        }
        renderJob?.cancel()
        renderJob=viewModelScope.launch{while(isActive){delay(refreshIntervalMs());publishReadings()}}
        healthJob?.cancel()
        healthJob=viewModelScope.launch(start=CoroutineStart.LAZY){
            while(isActive){
                refreshHealth()
                val runtime=Runtime.getRuntime()
                val snapshot=performanceMeter.update(SystemClock.elapsedRealtimeNanos(),Process.getElapsedCpuTime(),runtime.totalMemory()-runtime.freeMemory(),_ui.value.batteryPercent)
                _ui.update{it.copy(performance=snapshot)}
                if((_ui.value.thermalStatus?:0)>=PowerManager.THERMAL_STATUS_SEVERE){
                    _ui.update{it.copy(error="E011 Temperatura elevada; adquisición pausada para proteger el dispositivo")};pause();break
                }
                delay(5000)
            }
        }
        performanceMeter.resetInterval()
        val groups=active.filterNot{it in audio}.map{setOf(it)}.toMutableList()
        val selectedAudio=active.intersect(audio)
        if(selectedAudio.isNotEmpty())groups.add(selectedAudio)
        jobs=groups.map{group->
            viewModelScope.launch(start=CoroutineStart.LAZY){
                val lastUi=mutableMapOf<Instrument,Long>()
                val smoothers=mutableMapOf<Instrument,DisplaySmoother>()
                val gate=MeasurementGate(maxOf(sessionStart,segmentStart))
                try{
                    val source=if(group.any{it in audio})AudioEngine.observe(group,sessionSettings)else engine.observe(group.first(),sessionSettings)
                    source.collect{raw->
                        if(token!=generation||_ui.value.state!=SessionState.RECORDING||raw.timestampNs<maxOf(sessionStart,segmentStart))return@collect
                        val s=sessionSettings.calibrate(raw)
                        if(!gate.accept(s))return@collect
                        // Bounded queue applies backpressure. Hardware buffer sequence gaps remain observable.
                        queue?.send(WriteCommand.Sample(s))
                        if(token!=generation)return@collect
                        val i=s.instrument
                        val m=metrics.getOrPut(i){StreamMetrics()}
                        val graph=graphs.getOrPut(i){ArrayDeque()}
                        val y=i.scalar(s.values)
                        val display=if(i.supportsDisplayFilter)smoothers.getOrPut(i){DisplaySmoother(sessionSettings.displayFilter)}.accept(s.timestampNs,y)else y
                        m.accept(s.sequence,s.timestampNs,if(i==Instrument.AUDIO_SPECTRUM)null else y.toDouble())
                        if(i!=Instrument.AUDIO_SPECTRUM){graph.addLast(display);if(graph.size>180)graph.removeFirst()}
                        val previous=lastUi[i]
                        if(previous==null||s.timestampNs-previous>=refreshIntervalMs()*1_000_000L){
                            lastUi[i]=s.timestampNs
                            if(i==Instrument.AUDIO_SPECTRUM){
                                graph.clear()
                                // Limit rendered points; retain full-resolution values in binary storage and peak analysis.
                                graph.addAll(compressSpectrum(s.values,256))
                                heat.addLast(compressSpectrum(s.values,64))
                                if(heat.size>48)heat.removeFirst()
                            }
                            pendingReadings[i]=Reading(s.values,graph.toList(),m.count,m.rate(),s.quality,m.dropped,m.statistics(),s.audioSampleRateHz,s.clipped,s.timestampEstimated,if(i==Instrument.AUDIO_SPECTRUM)heat.toList()else emptyList())
                        }
                    }
                }catch(e:CancellationException){if(currentCoroutineContext().isActive&&token==generation){_ui.update{it.copy(error="E005 Writer unavailable")};stop(false)}else throw e}
                catch(e:Exception){if(token==generation){_ui.update{it.copy(error=e.message?:"E003 Adquisición")};stop(false)}}
            }
        }
        jobs.forEach{it.start()}
        if(_ui.value.state==SessionState.RECORDING){healthJob?.start();timerJob?.start()}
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
    fun addMarker(label:String):Boolean{
        val ui=_ui.value
        if(ui.state!=SessionState.RECORDING||!ui.recordingToFile||ui.markerCount>=ExperimentMarker.MAX_COUNT)return false
        val marker=runCatching{ExperimentMarker((SystemClock.elapsedRealtimeNanos()-sessionStart).coerceAtLeast(0),label.trim())}.getOrNull()?:return false
        val accepted=queue?.trySend(WriteCommand.Marker(marker))?.isSuccess==true
        if(accepted)_ui.update{it.copy(markerCount=it.markerCount+1)}
        return accepted
    }
    fun pause(){
        if(_ui.value.state!=SessionState.RECORDING)return
        freezeClock()
        renderJob?.cancel();publishReadings();healthJob?.cancel();generation++;val pending=jobs;jobs=emptyList()
        _ui.update{it.copy(state=SessionState.PAUSED,transitioning=true)}
        pending.forEach{it.cancel()}
        transition=viewModelScope.launch{pending.joinAll();_ui.update{it.copy(transitioning=false)}}
    }
    fun resume(){
        if(!foreground||_ui.value.state!=SessionState.PAUSED||_ui.value.transitioning)return
        refreshHealth()
        if((_ui.value.thermalStatus?:0)>=PowerManager.THERMAL_STATUS_SEVERE){_ui.update{it.copy(error="E011 Espera a que se enfríe el dispositivo")};return}
        metrics.values.forEach{it.newSegment()};graphs.clear();heat.clear()
        _ui.update{it.copy(transitioning=true)}
        transition=viewModelScope.launch{
            try{
                queue?.send(WriteCommand.Segment)
                if(_ui.value.state==SessionState.PAUSED){
                    _ui.update{it.copy(state=if(foreground)SessionState.RECORDING else SessionState.PAUSED,transitioning=false)}
                    if(foreground)subscribe()
                }
            }catch(e:CancellationException){if(!currentCoroutineContext().isActive)throw e;_ui.update{it.copy(error="E005 Writer unavailable",transitioning=false)};stop(false)}
            catch(e:Exception){_ui.update{it.copy(error=e.message,transitioning=false)};stop(false)}
        }
    }
    private fun freezeClock(){
        timerJob?.cancel();timerJob=null
        val now=SystemClock.elapsedRealtimeNanos();experimentClock.pause(now)
        _ui.update{it.copy(activeElapsedNs=experimentClock.elapsed(now))}
    }
    fun stop(success:Boolean=true){
        if(_ui.value.state !in setOf(SessionState.RECORDING,SessionState.PAUSED))return
        freezeClock()
        checkpointJob?.cancel();checkpointJob=null
        val activeElapsed=_ui.value.activeElapsedNs
        renderJob?.cancel();publishReadings();healthJob?.cancel();generation++;val pending=jobs;jobs=emptyList();pending.forEach{it.cancel()}
        val prior=transition
        val elapsed=SystemClock.elapsedRealtimeNanos()-sessionStart
        _ui.update{it.copy(state=SessionState.STOPPING,transitioning=false)}
        transition=viewModelScope.launch{
            prior?.join();pending.joinAll()
            _ui.update{it.copy(state=SessionState.SAVING)}
            val q=queue;val a=actor;val result=actorResult
            val sendError=try{q?.send(WriteCommand.Finish(elapsed,success,activeElapsed));null}catch(e:CancellationException){if(!currentCoroutineContext().isActive)throw e;e}catch(e:Exception){e}
            q?.close();a?.join()
            val failure=result?.await()?:sendError
            queue=null;actor=null;actorResult=null
            val listResult=withContext(Dispatchers.IO){runCatching{store.list()}}
            listResult.onSuccess{_history.value=it}
            _ui.update{it.copy(state=if(success&&failure==null)SessionState.COMPLETED else SessionState.ERROR,error=failure?.message?:listResult.exceptionOrNull()?.message?:it.error)}
        }
    }
    fun export(id:String,uri:Uri){
        if(_fileBusy.value||busy()||_ui.value.transitioning)return
        _fileBusy.value=true
        viewModelScope.launch{
            try{withContext(Dispatchers.IO){
                val out=getApplication<Application>().contentResolver.openOutputStream(uri,"w")?:error("E007 Cannot open destination")
                val ctx=currentCoroutineContext()
                out.use{store.export(id,it){ctx.ensureActive()}}
            };_notice.value=R.string.ux_export_success}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E007 "+e.message)}}
            finally{_fileBusy.value=false}
        }
    }
    fun report(id:String,uri:Uri,languageTag:String){
        if(_fileBusy.value||busy()||_ui.value.transitioning)return
        _fileBusy.value=true
        viewModelScope.launch{
            try{withContext(Dispatchers.IO){
                val ctx=currentCoroutineContext()
                val app=getApplication<Application>()
                val locale=java.util.Locale.forLanguageTag(languageTag)
                val cfg=android.content.res.Configuration(app.resources.configuration).apply{setLocale(locale);setLayoutDirection(locale)}
                val localized=app.createConfigurationContext(cfg)
                val out=app.contentResolver.openOutputStream(uri,"w")?:error("E007 Cannot open destination")
                out.use{stream->ScientificReport.write(store.detail(id){ctx.ensureActive()},stream,localized)}
            };_notice.value=R.string.ux_export_success}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E007 Informe: "+e.message)}}
            finally{_fileBusy.value=false}
        }
    }
    fun inspect(id:String){
        if(_fileBusy.value||busy()||_ui.value.transitioning)return
        _detail.value=null;_fileBusy.value=true
        detailJob=viewModelScope.launch{
            try{_detail.value=withContext(Dispatchers.IO){val ctx=currentCoroutineContext();store.detail(id){ctx.ensureActive()}}}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E009 "+e.message)}}
            finally{_fileBusy.value=false}
        }
    }
    fun closeDetail(){detailJob?.cancel();_detail.value=null}
    fun compare(a:String,b:String){
        if(a==b||_fileBusy.value||busy()||_ui.value.transitioning)return
        _comparison.value=null;_fileBusy.value=true
        viewModelScope.launch{
            try{_comparison.value=withContext(Dispatchers.IO){val ctx=currentCoroutineContext();store.detail(a){ctx.ensureActive()} to store.detail(b){ctx.ensureActive()}}}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E009 "+e.message)}}
            finally{_fileBusy.value=false}
        }
    }
    fun closeComparison(){_comparison.value=null}
    fun delete(id:String){
        if(_fileBusy.value||busy()||_ui.value.transitioning)return
        _fileBusy.value=true
        viewModelScope.launch{
            try{_history.value=withContext(Dispatchers.IO){store.delete(id);store.list()};_detail.value=null;_comparison.value=null;_notice.value=R.string.ux_delete_success}
            catch(e:CancellationException){throw e}
            catch(e:Exception){_ui.update{it.copy(error="E009 "+e.message)}}
            finally{_fileBusy.value=false}
        }
    }
    override fun onCleared(){extendedJob?.cancel();calibrationJob?.cancel();checkpointJob?.cancel();timerJob?.cancel();renderJob?.cancel();scanJob?.cancel();healthJob?.cancel();jobs.forEach{it.cancel()};queue?.cancel();super.onCleared()}
}
