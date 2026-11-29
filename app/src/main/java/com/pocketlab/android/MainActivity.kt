package com.pocketlab.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketlab.domain.*
import kotlinx.coroutines.delay
import java.util.Locale

private val Bg=Color(0xFF0B1018)
private val SurfaceColor=Color(0xFF151E29)
private val Primary=Color(0xFF40DFCB)
private val Secondary=Color(0xFFA58BFF)
private val Warning=Color(0xFFF4C274)
private val ErrorColor=Color(0xFFEF6475)
private val scheme=darkColorScheme(primary=Primary,secondary=Secondary,background=Bg,surface=SurfaceColor,error=ErrorColor,onBackground=Color(0xFFE7EEF7),onSurface=Color(0xFFE7EEF7),onPrimary=Bg)

class MainActivity:ComponentActivity(){
    private lateinit var model:PocketLabViewModel
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        model=ViewModelProvider(this)[PocketLabViewModel::class.java]
        setContent {MaterialTheme(colorScheme=scheme){PocketLab(model)}}
    }
    override fun onStop(){
        super.onStop()
        if(!isChangingConfigurations && ::model.isInitialized) model.pause()
    }
    @Composable private fun PocketLab(vm:PocketLabViewModel){
        val ui by vm.ui.collectAsStateWithLifecycle()
        val history by vm.history.collectAsStateWithLifecycle()
        var page by rememberSaveable{mutableIntStateOf(0)}
        var selectedNames by rememberSaveable{mutableStateOf(arrayListOf<String>())}
        val selected=selectedNames.map{Instrument.valueOf(it)}.toSet()
        var name by rememberSaveable{mutableStateOf("Mi experimento")}
        var focusedName by rememberSaveable{mutableStateOf<String?>(null)}
        val focused=focusedName?.let{Instrument.valueOf(it)}
        var pendingNames by rememberSaveable{mutableStateOf(arrayListOf<String>())}
        var pendingRecord by rememberSaveable{mutableStateOf(false)}
        var pendingTitle by rememberSaveable{mutableStateOf("")}
        var message by remember{mutableStateOf<String?>(null)}
        var exportId by rememberSaveable{mutableStateOf<String?>(null)}
        val microphone=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
            val action=pendingNames.map{Instrument.valueOf(it)}.toSet();pendingNames=arrayListOf()
            if(granted && action.isNotEmpty())vm.start(action,pendingRecord,pendingTitle)
            else message="E002 Permiso de micrófono denegado. Puedes concederlo desde Ajustes."
        }
        val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
            val id=exportId;exportId=null
            if(uri!=null && id!=null){
                runCatching{contentResolver.openOutputStream(uri)}.onSuccess{out->
                    if(out!=null)vm.export(id,out)else message="E007 No se pudo abrir destino"
                }.onFailure{message=it.message}
            }
        }
        fun start(set:Set<Instrument>,record:Boolean,title:String){
            message=null
            if(set.any{it==Instrument.AUDIO_LEVEL || it==Instrument.AUDIO_SPECTRUM} && checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
                pendingNames=ArrayList(set.map{it.name});pendingRecord=record;pendingTitle=title;microphone.launch(Manifest.permission.RECORD_AUDIO)
            }else vm.start(set,record,title)
        }
        val busy=ui.state in setOf(SessionState.PREPARING,SessionState.RECORDING,SessionState.PAUSED,SessionState.STOPPING,SessionState.SAVING)
        Scaffold(containerColor=Bg,bottomBar={
            NavigationBar(containerColor=SurfaceColor){
                listOf("Inicio","Instrumentos","Studio","Sesiones").forEachIndexed{i,label->
                    NavigationBarItem(selected=page==i,onClick={page=i},icon={Text(listOf("⌂","∿","⊕","▤")[i],fontSize=22.sp)},label={Text(label,fontSize=10.sp)})
                }
            }
        }){padding->
            LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{
                    Text("POCKETLAB",color=Primary,style=MaterialTheme.typography.labelLarge)
                    Text(listOf("Laboratorio portátil","Instrumentos","Lab Studio","Sesiones")[page],style=MaterialTheme.typography.headlineMedium)
                    Text("OFFLINE · ANDROID · "+ui.state.name,color=if(ui.state==SessionState.RECORDING)Warning else Secondary,style=MaterialTheme.typography.labelMedium)
                }
                (message?:ui.error)?.let{err->item{Text(err,color=ErrorColor)}}
                if(busy){
                    item{SessionControls(ui,vm)}
                }
                when(page){
                    0->{
                        item{Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){Column(Modifier.padding(16.dp)){
                            Text("Inventario de hardware",style=MaterialTheme.typography.titleLarge)
                            Text("${vm.inventory.count{it.available}} / ${vm.inventory.size} instrumentos disponibles",color=Primary)
                            Text("Las mediciones proceden de los sensores físicos. La disponibilidad depende del dispositivo.")
                        }}}
                        if(ui.readings.isNotEmpty())items(ui.readings.keys.toList()){i->ReadingCard(i,ui.readings[i])}
                        item{Button(onClick={page=1}){Text("Explorar instrumentos")}}
                    }
                    1->{
                        if(focused!=null){
                            item{OutlinedButton(onClick={focusedName=null}){Text("Volver al catálogo")}}
                            item{ReadingCard(focused,ui.readings[focused])}
                            item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Button(enabled=!busy,onClick={start(setOf(focused),false,focused.label)}){Text("Medir")}
                                OutlinedButton(enabled=!busy,onClick={start(setOf(focused),true,focused.label)}){Text("Grabar")}
                            }}
                        }else items(vm.inventory){d->
                            Card(onClick={focusedName=d.instrument.name},enabled=d.available,colors=CardDefaults.cardColors(containerColor=SurfaceColor)){
                                Column(Modifier.fillMaxWidth().padding(16.dp)){
                                    Text(d.instrument.label,style=MaterialTheme.typography.titleMedium)
                                    Text(d.instrument.unit+" · "+if(d.available)"Disponible" else "E001 No disponible",color=if(d.available)Primary else Warning)
                                    if(d.name.isNotBlank())Text(d.name+" "+d.vendor,style=MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    2->{
                        item{OutlinedTextField(value=name,onValueChange={name=it},label={Text("Nombre del experimento")},enabled=!busy,modifier=Modifier.fillMaxWidth(),singleLine=true)}
                        item{Text("Selecciona los instrumentos. Todos comparten el inicio monotónico de la sesión.")}
                        items(vm.inventory){d->
                            val chosen=d.instrument in selected
                            Row(Modifier.fillMaxWidth().toggleable(value=chosen,enabled=d.available&&!busy,onValueChange={checked->selectedNames=ArrayList((if(checked)selected+d.instrument else selected-d.instrument).map{it.name})}).padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                                Checkbox(checked=chosen,onCheckedChange=null,enabled=d.available&&!busy)
                                Column(Modifier.weight(1f)){Text(d.instrument.label);Text(if(d.available)d.instrument.unit else "No disponible",color=if(d.available)Secondary else Warning)}
                            }
                        }
                        item{Button(enabled=!busy && selected.isNotEmpty(),onClick={start(selected,true,name)},modifier=Modifier.fillMaxWidth()){Text("Iniciar experimento")}}
                        items(ui.readings.keys.toList()){i->ReadingCard(i,ui.readings[i])}
                    }
                    3->{
                        if(history.isEmpty())item{Text("Todavía no hay sesiones guardadas. Crea una en Studio.")}
                        items(history.filter{!busy || it.complete}){s->
                            Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){
                                Column(Modifier.fillMaxWidth().padding(16.dp)){
                                    Text(s.title,style=MaterialTheme.typography.titleMedium)
                                    Text(if(s.complete)"Guardada" else "Incompleta · datos parciales",color=if(s.complete)Primary else Warning)
                                    Text(s.id,style=MaterialTheme.typography.bodySmall)
                                    Text("Muestras persistidas: "+s.sampleCount)
                                    OutlinedButton(onClick={exportId=s.id;export.launch("pocketlab-"+s.id+".zip")}){Text("Exportar CSV + JSON")}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun SessionControls(ui:LabUi,vm:PocketLabViewModel){
    var now by remember{mutableLongStateOf(SystemClock.elapsedRealtimeNanos())}
    LaunchedEffect(ui.startNs){while(true){now=SystemClock.elapsedRealtimeNanos();delay(250)}}
    val seconds=((now-ui.startNs)/1_000_000_000).coerceAtLeast(0)
    Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(ui.state==SessionState.RECORDING)"● ADQUISICIÓN ACTIVA" else ui.state.name,color=Warning)
            Text(String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60),fontFamily=FontFamily.Monospace,fontSize=28.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                if(ui.state==SessionState.RECORDING)OutlinedButton(onClick={vm.pause()}){Text("Pausa")}
                if(ui.state==SessionState.PAUSED)OutlinedButton(enabled=!ui.transitioning,onClick={vm.resume()}){Text("Reanudar")}
                Button(enabled=ui.state==SessionState.RECORDING||ui.state==SessionState.PAUSED,onClick={vm.stop()}){Text("Finalizar")}
            }
        }
    }
}
@Composable private fun ReadingCard(i:Instrument,r:Reading?){
    Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(i.label,style=MaterialTheme.typography.titleLarge)
            if(r==null){Text("Sin muestras. Inicia la adquisición.");return@Column}
            val shown=if(i==Instrument.AUDIO_SPECTRUM)r.values.maxOrNull()?:Float.NaN else if(r.values.size==3)Dsp.magnitude(r.values)else r.values.first()
            Text(String.format(Locale.ROOT,"%.2f",shown)+" "+i.unit,fontFamily=FontFamily.Monospace,fontSize=30.sp,color=Primary)
            if(r.values.size in 2..3)Text(r.values.mapIndexed{index,v->"${listOf("X","Y","Z")[index]}: ${String.format(Locale.ROOT,"%.2f",v)}"}.joinToString("   "),fontFamily=FontFamily.Monospace)
            Text("Muestras: ${r.count} · Calidad: ${r.quality.name}"+(r.rate?.let{" · %.1f Hz eventos".format(Locale.ROOT,it)}?:""))
            Text("Huecos de secuencia observados: "+r.dropped,style=MaterialTheme.typography.bodySmall)
            r.statistics?.let { st -> Text(String.format(Locale.ROOT,"Mín %.2f · Máx %.2f · Media %.2f · RMS %.2f",st.min,st.max,st.mean,st.rms),style=MaterialTheme.typography.bodySmall) }
            r.audioRate?.let { fs -> Text("PCM: "+fs+" Hz"+if(r.estimated)" · tiempo estimado" else " · reloj de audio") }
            if(r.clipped)Text("Saturación digital detectada",color=Warning)
            Plot(r.graph)
            if(i==Instrument.AUDIO_LEVEL)Text("dBFS digital; no equivale a dB SPL sin calibración externa.",color=Warning)
            if(i==Instrument.AUDIO_SPECTRUM){
                val peak=r.audioRate?.let{Dsp.dominantFrequency(r.values,it)}
                Text(peak?.let{String.format(Locale.ROOT,"Pico dominante: %.1f Hz",it)}?:"Sin pico identificable")
                Text("FFT 1024 · Hann · 50 % solapamiento · 0 a "+(r.audioRate?.div(2)?:"?")+" Hz. No calibrado.")
            }
            if(i==Instrument.ACCELEROMETER)Text("Incluye gravedad. Para aceleración lineal utiliza el vibrómetro.")
            if(i==Instrument.ALTITUDE)Text("Referencia: 1013.25 hPa. Altitud aproximada; depende de la meteorología.")
            if(i==Instrument.MAGNETOMETER)Text("Campo magnético local; no es un detector universal de radiación.")
        }
    }
}
@Composable private fun Plot(values:List<Float>){
    val points=values.filter{it.isFinite()}
    Canvas(Modifier.fillMaxWidth().height(130.dp)){
        for(k in 0..4){val y=size.height*k/4;drawLine(Color(0xFF354454),Offset(0f,y),Offset(size.width,y),1f)}
        if(points.size<2)return@Canvas
        val lo=points.minOrNull()!!;val hi=points.maxOrNull()!!;val range=(hi-lo).coerceAtLeast(0.001f)
        fun pos(index:Int)=Offset(index*size.width/(points.size-1),if(hi==lo) size.height/2 else size.height-(points[index]-lo)/range*(size.height-8f)-4f)
        for(index in 1 until points.size)drawLine(Primary,pos(index-1),pos(index),2f,StrokeCap.Round)
    }
}
