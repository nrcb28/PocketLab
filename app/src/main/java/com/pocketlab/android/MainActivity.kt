package com.pocketlab.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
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
    override fun onStart(){super.onStart();if(::model.isInitialized)model.onForeground()}
    override fun onStop(){
        super.onStop()
        if(!isChangingConfigurations && ::model.isInitialized) model.onBackground()
    }
    @Composable private fun PocketLab(vm:PocketLabViewModel){
        val ui by vm.ui.collectAsStateWithLifecycle()
        val history by vm.history.collectAsStateWithLifecycle()
        val detail by vm.detail.collectAsStateWithLifecycle()
        val fileBusy by vm.fileBusy.collectAsStateWithLifecycle()
        val devices by vm.bleDevices.collectAsStateWithLifecycle()
        val scanning by vm.bleScanning.collectAsStateWithLifecycle()
        val selectedDevice by vm.bleSelected.collectAsStateWithLifecycle()
        var showBle by rememberSaveable{mutableStateOf(false)}
        var deleteId by rememberSaveable{mutableStateOf<String?>(null)}
        var query by rememberSaveable{mutableStateOf("")}
        var page by rememberSaveable{mutableIntStateOf(0)}
        var showSettings by rememberSaveable{mutableStateOf(false)}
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
        var reportId by rememberSaveable{mutableStateOf<String?>(null)}
        fun granted(permission:String)=checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
        fun blePermissions()=if(Build.VERSION.SDK_INT>=31)listOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT) else listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        val scanPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){_->
            if(blePermissions().all{granted(it)})vm.scanBle()else message="E002 Permiso Bluetooth denegado"
        }
        fun scan(){val missing=blePermissions().filterNot{granted(it)};if(missing.isEmpty())vm.scanBle()else scanPermission.launch(missing.toTypedArray())}
        val permissions=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){_->
            val action=pendingNames.map{Instrument.valueOf(it)}.toSet();pendingNames=arrayListOf()
            val audioOk=action.none{it==Instrument.AUDIO_LEVEL||it==Instrument.AUDIO_SPECTRUM}||checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
            val gpsOk=Instrument.GPS !in action||checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
            val cameraOk=Instrument.COLOR !in action||granted(Manifest.permission.CAMERA)
            val bleOk=Instrument.BLE !in action||blePermissions().all{granted(it)}
            if(audioOk&&gpsOk&&cameraOk&&bleOk&&action.isNotEmpty())vm.start(action,pendingRecord,pendingTitle)
            else message="E002 Permiso denegado. Puedes usar los demás instrumentos."
        }
        val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
            val id=exportId;exportId=null
            if(uri!=null && id!=null){
                runCatching{contentResolver.openOutputStream(uri)}.onSuccess{out->
                    if(out!=null)vm.export(id,out)else message="E007 No se pudo abrir destino"
                }.onFailure{message=it.message}
            }
        }
        val report=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
            val id=reportId;reportId=null
            if(uri!=null&&id!=null)runCatching{contentResolver.openOutputStream(uri)}.onSuccess{out->
                if(out!=null)vm.report(id,out)else message="E007 No se pudo abrir destino"
            }.onFailure{message=it.message}
        }
        fun start(set:Set<Instrument>,record:Boolean,title:String){
            message=null
            val required=mutableListOf<String>()
            if(set.any{it==Instrument.AUDIO_LEVEL||it==Instrument.AUDIO_SPECTRUM}&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)required.add(Manifest.permission.RECORD_AUDIO)
            if(Instrument.GPS in set&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){required.add(Manifest.permission.ACCESS_COARSE_LOCATION);required.add(Manifest.permission.ACCESS_FINE_LOCATION)}
            if(Instrument.COLOR in set&&!granted(Manifest.permission.CAMERA))required.add(Manifest.permission.CAMERA)
            if(Instrument.BLE in set)required.addAll(blePermissions().filterNot{granted(it)})
            if(required.isNotEmpty()){
                pendingNames=ArrayList(set.map{it.name});pendingRecord=record;pendingTitle=title;permissions.launch(required.distinct().toTypedArray())
            }else vm.start(set,record,title)
        }
        val busy=ui.state in setOf(SessionState.PREPARING,SessionState.RECORDING,SessionState.PAUSED,SessionState.STOPPING,SessionState.SAVING)
        val canStart=ui.ready&&!busy&&!ui.transitioning&&!fileBusy&&!scanning
        deleteId?.let{id->AlertDialog(onDismissRequest={deleteId=null},title={Text("Eliminar sesión")},text={Text("Se eliminarán los datos locales de forma permanente. Las copias exportadas no se modifican.")},confirmButton={TextButton(onClick={deleteId=null;vm.delete(id)}){Text("Eliminar")}},dismissButton={TextButton(onClick={deleteId=null}){Text("Cancelar")}})}
        Scaffold(containerColor=Bg,bottomBar={
            NavigationBar(containerColor=SurfaceColor){
                listOf(stringResource(R.string.nav_home),stringResource(R.string.nav_instruments),stringResource(R.string.nav_studio),stringResource(R.string.nav_sessions)).forEachIndexed{i,label->
                    NavigationBarItem(selected=page==i,onClick={page=i},icon={Text(listOf("⌂","∿","⊕","▤")[i],fontSize=22.sp)},label={Text(label,fontSize=10.sp)})
                }
            }
        }){padding->
            LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{
                    Text("POCKETLAB",color=Primary,style=MaterialTheme.typography.labelLarge)
                    Text(listOf(stringResource(R.string.title_home),stringResource(R.string.nav_instruments),stringResource(R.string.title_studio),stringResource(R.string.nav_sessions))[page],style=MaterialTheme.typography.headlineMedium)
                    Text("OFFLINE · ANDROID · "+ui.state.name,color=if(ui.state==SessionState.RECORDING)Warning else Secondary,style=MaterialTheme.typography.labelMedium)
                }
                item{Text("Batería: "+(ui.batteryPercent?.let{it.toString()+" %"}?:"—")+" · Estado térmico: "+(ui.thermalStatus?.let{listOf("Normal","Ligero","Moderado","Severo","Crítico","Emergencia","Apagado").getOrElse(it){"Desconocido"}}?:"—"),color=Secondary,style=MaterialTheme.typography.bodySmall)}
                (message?:ui.error)?.let{err->item{Text(err,color=ErrorColor)}}
                if(busy){
                    item{SessionControls(ui,vm)}
                }
                when(page){
                    0->{
                        item{Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){Column(Modifier.padding(16.dp)){
                            Text(stringResource(R.string.hardware_inventory),style=MaterialTheme.typography.titleLarge)
                            Text("${vm.inventory.count{it.available}} / ${vm.inventory.size} instrumentos disponibles",color=Primary)
                            Text("Las mediciones proceden de los sensores físicos. La disponibilidad depende del dispositivo.")
                        }}}
                        item{OutlinedButton(onClick={showSettings=!showSettings}){Text(if(showSettings)"Cerrar ajustes" else "Ajustes y calibración")}}
                        if(showSettings)item{SettingsPanel(ui.settings,canStart,vm.inventory,vm::updateSettings)}
                        if(ui.readings.isNotEmpty())items(ui.readings.keys.toList()){i->ReadingCard(i,ui.readings[i],ui.settings)}
                        item{Button(onClick={page=1},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.explore))}}
                        item{OutlinedButton(onClick={showBle=!showBle},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.external_devices))}}
                        if(showBle)item{
                            Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){
                                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                    Text(stringResource(R.string.external_devices),style=MaterialTheme.typography.titleLarge)
                                    Text(selectedDevice?.let{it.name+" · "+it.address}?:stringResource(R.string.no_device))
                                    Text(stringResource(R.string.ble_protocol_hint),style=MaterialTheme.typography.bodySmall)
                                    Button(enabled=canStart,onClick={scan()}){Text(stringResource(R.string.scan_ble))}
                                    if(scanning)LinearProgressIndicator(Modifier.fillMaxWidth())
                                    devices.forEach{device->OutlinedButton(enabled=!busy,onClick={vm.selectBle(device)}){Text(device.name+" · "+device.rssi+" dBm")}}
                                }
                            }
                        }
                    }
                    1->{
                        if(focused!=null){
                            item{OutlinedButton(onClick={focusedName=null}){Text(stringResource(R.string.back_catalog))}}
                            item{ReadingCard(focused,ui.readings[focused],ui.settings)}
                            item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Button(enabled=canStart,onClick={start(setOf(focused),false,focused.label)}){Text(stringResource(R.string.measure))}
                                OutlinedButton(enabled=canStart,onClick={start(setOf(focused),true,focused.label)}){Text(stringResource(R.string.record))}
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
                        item{Button(enabled=canStart && selected.isNotEmpty(),onClick={start(selected,true,name)},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.start_experiment))}}
                        items(ui.readings.keys.toList()){i->ReadingCard(i,ui.readings[i],ui.settings)}
                    }
                    3->{
                        if(history.isEmpty())item{Text("Todavía no hay sesiones guardadas. Crea una en Studio.")}
                        item{OutlinedTextField(query,{query=it},label={Text("Buscar sesiones")},singleLine=true,modifier=Modifier.fillMaxWidth())}
                        if(fileBusy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
                        detail?.let{data->item{SessionDetailCard(data,vm::closeDetail)}}
                        items(history.filter{(!busy||it.complete)&&it.title.contains(query,ignoreCase=true)},key={it.id}){s->
                            Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){
                                Column(Modifier.fillMaxWidth().padding(16.dp)){
                                    Text(s.title,style=MaterialTheme.typography.titleMedium)
                                    Text(if(s.complete)"Guardada" else "Incompleta · datos parciales",color=if(s.complete)Primary else Warning)
                                    Text(s.id,style=MaterialTheme.typography.bodySmall)
                                    Text("Muestras persistidas: "+s.sampleCount)
                                    OutlinedButton(enabled=!fileBusy,onClick={vm.inspect(s.id)}){Text(stringResource(R.string.analyze_session))}
                                    OutlinedButton(enabled=!fileBusy,onClick={exportId=s.id;export.launch("pocketlab-"+s.id+".zip")}){Text(stringResource(R.string.export_zip))}
                                    OutlinedButton(enabled=!fileBusy,onClick={reportId=s.id;report.launch("pocketlab-"+s.id+".pdf")}){Text(stringResource(R.string.export_pdf))}
                                    TextButton(enabled=!fileBusy&&!busy,onClick={deleteId=s.id}){Text("Eliminar",color=ErrorColor)}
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
                if(ui.state==SessionState.RECORDING)OutlinedButton(onClick={vm.pause()}){Text(stringResource(R.string.pause))}
                if(ui.state==SessionState.PAUSED)OutlinedButton(enabled=!ui.transitioning,onClick={vm.resume()}){Text(stringResource(R.string.resume))}
                Button(enabled=ui.state==SessionState.RECORDING||ui.state==SessionState.PAUSED,onClick={vm.stop()}){Text(stringResource(R.string.finish))}
            }
        }
    }
}
@Composable private fun ReadingCard(i:Instrument,r:Reading?,settings:AcquisitionSettings){
    Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(i.label,style=MaterialTheme.typography.titleLarge)
            if(r==null){Text(if(i==Instrument.WIFI)"Sin muestras. Conecta el dispositivo a Wi-Fi e inicia la adquisición." else if(i==Instrument.GPS)"Sin posición GNSS. Activa la ubicación y espera una señal válida, preferiblemente al aire libre." else "Sin muestras. Inicia la adquisición.");return@Column}
            val shown=i.scalar(r.values)
            Text(String.format(Locale.ROOT,"%.2f",shown)+" "+i.unit,fontFamily=FontFamily.Monospace,fontSize=30.sp,color=Primary)
            if(i==Instrument.COLOR){
                val rgb=r.values.take(3)
                if(rgb.size==3&&rgb.all{it in 0f..255f}){
                    Box(Modifier.fillMaxWidth().height(80.dp).background(Color(rgb[0]/255f,rgb[1]/255f,rgb[2]/255f),RoundedCornerShape(12.dp)))
                    Text(ColorMath.hex(rgb)+" · RGB "+rgb.joinToString(" / "){String.format(Locale.ROOT,"%.0f",it)})
                    Text("HSV "+ColorMath.hsv(rgb).joinToString(" / "){String.format(Locale.ROOT,"%.1f",it)})
                    Text(stringResource(R.string.color_warning),color=Warning)
                }
            }else if(i==Instrument.GPS){Text(String.format(Locale.ROOT,"Lat %.6f° · Lon %.6f°",r.values[0],r.values[1]));Text("Gráfica: precisión horizontal estimada (m). Coordenadas Float32, precisión limitada.",color=Warning)}
            else if(r.values.size in 2..3)Text(r.values.mapIndexed{index,v->"${listOf("X","Y","Z")[index]}: ${String.format(Locale.ROOT,"%.2f",v)}"}.joinToString("   "),fontFamily=FontFamily.Monospace)
            Text("Muestras: ${r.count} · Calidad: ${r.quality.name}"+(r.rate?.let{" · %.1f Hz eventos".format(Locale.ROOT,it)}?:""))
            Text("Huecos de secuencia observados: "+r.dropped,style=MaterialTheme.typography.bodySmall)
            r.statistics?.let { st -> Text(String.format(Locale.ROOT,"Mín %.2f · Máx %.2f · Media %.2f · RMS %.2f",st.min,st.max,st.mean,st.rms),style=MaterialTheme.typography.bodySmall) }
            r.audioRate?.let { fs -> Text("PCM: "+fs+" Hz"+if(r.estimated)" · tiempo estimado" else " · reloj de audio") }
            if(r.clipped)Text("Saturación digital detectada",color=Warning)
            Plot(r.graph)
            if(i.supportsDisplayFilter&&settings.displayFilter!=DisplayFilter.NONE)Text("Filtro visual: "+settings.displayFilter.name+" · datos guardados sin este filtro",style=MaterialTheme.typography.bodySmall)
            if(i==Instrument.WIFI)Text("RSSI de la conexión Wi-Fi activa; no escanea redes cercanas.",color=Warning)
            if(i==Instrument.AUDIO_LEVEL){
                val offset=settings.splOffset
                if(offset!=null)Text(String.format(Locale.ROOT,"SPL estimado: %.1f dB (referencia externa)",shown+offset),color=Warning)
                else Text("dBFS digital; no equivale a dB SPL sin calibración externa.",color=Warning)
            }
            if(i==Instrument.AUDIO_SPECTRUM){
                val peak=r.audioRate?.let{Dsp.dominantFrequency(r.values,it)}
                Text(peak?.let{String.format(Locale.ROOT,"Pico dominante: %.1f Hz",it)}?:"Sin pico identificable")
                Text("FFT "+(2*(r.values.size-1))+" · "+settings.window.name+" · 50 % solapamiento · 0 a "+(r.audioRate?.div(2)?:"?")+" Hz.")
                if(r.spectrogram.isNotEmpty()){Text("Espectrograma · frecuencia horizontal · tiempo vertical",style=MaterialTheme.typography.bodySmall);Spectrogram(r.spectrogram)}
            }
            if(i==Instrument.ACCELEROMETER)Text("Incluye gravedad. Para aceleración lineal utiliza el vibrómetro.")
            if(i==Instrument.ALTITUDE)Text("Referencia: "+settings.pressureReference+" hPa. Altitud aproximada; depende de la meteorología.")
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

@Composable private fun SettingsPanel(cfg:AcquisitionSettings,enabled:Boolean,inventory:List<SensorDescriptor>,save:(AcquisitionSettings)->Unit){
    var size by remember(cfg){mutableIntStateOf(cfg.fftSize)}
    var window by remember(cfg){mutableStateOf(cfg.window)}
    var filter by remember(cfg){mutableStateOf(cfg.displayFilter)}
    var pressure by remember(cfg){mutableStateOf(cfg.pressureReference.toString())}
    var spl by remember(cfg){mutableStateOf(cfg.splOffset?.toString()?:"")}
    var selected by remember{mutableStateOf(Instrument.ACCELEROMETER)}
    var offsets by remember(cfg,selected){mutableStateOf(cfg.offsets[selected]?.joinToString(",")?:"")}
    var problem by remember{mutableStateOf<String?>(null)}
    val calibratable=inventory.filter{it.available&&it.instrument !in setOf(Instrument.AUDIO_LEVEL,Instrument.AUDIO_SPECTRUM,Instrument.COMPASS,Instrument.ALTITUDE,Instrument.GPS,Instrument.WIFI,Instrument.COLOR,Instrument.BLE)}.map{it.instrument}
    Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Adquisición y calibración",style=MaterialTheme.typography.titleLarge)
            Text("Tamaño FFT")
            listOf(listOf(1024,2048),listOf(4096,8192)).forEach{row->
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    row.forEach{n->FilterChip(selected=size==n,onClick={size=n},enabled=enabled,label={Text(n.toString())})}
                }
            }
            Text("Ventana")
            Dsp.Window.entries.forEach{w->FilterChip(selected=window==w,onClick={window=w},enabled=enabled,label={Text(w.name)})}
            Text("Filtro de visualización (movimiento)")
            DisplayFilter.entries.forEach{kind->FilterChip(selected=filter==kind,onClick={filter=kind},enabled=enabled,label={Text(kind.name)})}
            OutlinedTextField(pressure,{pressure=it},label={Text("Presión de referencia (hPa)")},enabled=enabled,singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(spl,{spl=it},label={Text("Offset SPL externo (dB, opcional)")},enabled=enabled,singleLine=true,modifier=Modifier.fillMaxWidth())
            Text("SPL requiere referencia externa conocida; no es una medición certificada.",color=Warning)
            Button(enabled=enabled,onClick={
                runCatching{
                    val ref=pressure.toDoubleOrNull()?:error("Presión no válida")
                    val offset=if(spl.isBlank())null else spl.toDoubleOrNull()?:error("Offset SPL no válido")
                    cfg.copy(fftSize=size,window=window,pressureReference=ref,splOffset=offset,displayFilter=filter)
                }.onSuccess{problem=null;save(it)}.onFailure{problem=it.message?:"Configuración inválida"}
            }){Text("Guardar adquisición")}
            HorizontalDivider()
            Text("Corrección manual de sensores")
            Text("Introduce los offsets de referencia separados por coma; se restan a los valores físicos. Deja vacío para eliminar el perfil.")
            calibratable.forEach{i->
                FilterChip(selected=selected==i,onClick={selected=i},enabled=enabled,label={Text(i.label)})
            }
            if(selected in calibratable){
                OutlinedTextField(offsets,{offsets=it},label={Text(selected.label+" · "+selected.dimensions+" valores")},singleLine=true,enabled=enabled,modifier=Modifier.fillMaxWidth())
                Button(enabled=enabled,onClick={
                    runCatching{
                        val all=cfg.offsets.toMutableMap()
                        if(offsets.isBlank())all.remove(selected)else all[selected]=offsets.split(",").map{it.trim().toFloat()}
                        cfg.copy(offsets=all)
                    }.onSuccess{problem=null;save(it)}.onFailure{problem=it.message?:"Calibración inválida"}
                }){Text("Guardar perfil")}
            }
            problem?.let{Text(it,color=ErrorColor)}
        }
    }
}

@Composable private fun Spectrogram(rows:List<List<Float>>){
    Canvas(Modifier.fillMaxWidth().height(150.dp)){
        if(rows.isEmpty())return@Canvas
        val h=size.height/48
        rows.forEachIndexed{r,bins->
            if(bins.isNotEmpty()){
                val w=size.width/bins.size
                bins.forEachIndexed{c,v->
                    val t=((v+100f)/100f).coerceIn(0f,1f)
                    val color=Color(red=t,green=t*t,blue=(0.2f+0.65f*t)*(1f-t),alpha=1f)
                    drawRect(color,Offset(c*w,(48-rows.size+r)*h),Size(w+0.5f,h+0.5f))
                }
            }
        }
    }
}

@Composable private fun SessionDetailCard(data:com.pocketlab.android.data.SessionStore.SessionDetail,close:()->Unit){
    var position by rememberSaveable(data.id){mutableFloatStateOf(0f)}
    var playing by rememberSaveable(data.id){mutableStateOf(false)}
    var speed by rememberSaveable(data.id){mutableIntStateOf(1)}
    LaunchedEffect(playing,speed,data.id){
        if(!playing)return@LaunchedEffect
        var last=SystemClock.elapsedRealtimeNanos()
        while(playing&&position<1f){
            delay(50)
            val now=SystemClock.elapsedRealtimeNanos()
            position=(position+(now-last).toDouble().times(speed).div(data.durationNs.coerceAtLeast(1)).toFloat()).coerceAtMost(1f)
            last=now
        }
        playing=false
    }
    Card(colors=CardDefaults.cardColors(containerColor=SurfaceColor)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(data.title,style=MaterialTheme.typography.titleLarge)
            Text(String.format(Locale.ROOT,"Duración: %.2f s",data.durationNs/1e9))
            Text("Reproducción de resumen temporal · no interpola muestras ni reconstruye audio",style=MaterialTheme.typography.bodySmall)
            Text(String.format(Locale.ROOT,"Posición: %.2f s",position*data.durationNs/1e9))
            Slider(value=position,onValueChange={playing=false;position=it},enabled=data.durationNs>0)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Button(enabled=data.durationNs>0,onClick={if(position>=1f)position=0f;playing=!playing}){Text(if(playing)"Pausar" else "Reproducir")}
                OutlinedButton(onClick={playing=false;position=0f}){Text("Reiniciar")}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(1,10,60).forEach{n->FilterChip(selected=speed==n,onClick={speed=n},label={Text(n.toString()+"×")})}}
            if(!data.complete)Text("Sesión incompleta: se analizan los datos recuperables.",color=Warning)
            data.streams.forEach{s->
                HorizontalDivider()
                Text(s.name+" · "+s.unit,style=MaterialTheme.typography.titleMedium)
                Text("Muestras: "+s.count+(if(s.spectrum)" · máximo espectral por ventana" else ""))
                if(s.damaged)Text("Archivo con datos dañados o incompletos",color=Warning)
                s.stats?.let{st->Text(String.format(Locale.ROOT,"Mín %.2f · Máx %.2f · Media %.2f · RMS %.2f",st.min,st.max,st.mean,st.rms))}
                if(s.buckets.isNotEmpty())TimelinePlot(s.buckets,data.durationNs,position)
            }
            OutlinedButton(onClick=close){Text("Cerrar análisis")}
        }
    }
}
@Composable private fun TimelinePlot(buckets:List<Timeline.Bucket>,duration:Long,position:Float){
    val lo=buckets.minOf{it.min};val hi=buckets.maxOf{it.max}
    Canvas(Modifier.fillMaxWidth().height(120.dp)){
        val range=(hi-lo).coerceAtLeast(.0001f)
        val time=duration.coerceAtLeast(1).toDouble()
        fun y(v:Float)=if(hi==lo)size.height/2 else size.height-(v-lo)/range*size.height
        buckets.forEach{b->
            val x=((b.startNs/time)*size.width).toFloat().coerceIn(0f,size.width)
            val end=((b.endNs/time)*size.width).toFloat().coerceIn(0f,size.width)
            drawLine(Primary.copy(alpha=.65f),Offset(x,y(b.min)),Offset(x,y(b.max)),2f)
            drawLine(Primary,Offset(x,y(b.mean.toFloat())),Offset(maxOf(x+1f,end).coerceAtMost(size.width),y(b.mean.toFloat())),2f)
        }
        val cursor=position.coerceIn(0f,1f)*size.width
        drawLine(Warning,Offset(cursor,0f),Offset(cursor,size.height),2f)
    }
}
