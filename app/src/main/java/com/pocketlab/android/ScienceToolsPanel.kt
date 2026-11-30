package com.pocketlab.android

import android.os.SystemClock
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import java.util.Locale

private fun number(text:String)=text.trim().replace(',','.').toDoubleOrNull()?.takeIf{it.isFinite()}
private fun display(value:Double)=String.format(Locale.ROOT,"%.10g",value)
@Composable private fun NumberField(value:String,change:(String)->Unit,label:String){
    OutlinedTextField(value,{change(it.take(40))},singleLine=true,label={Text(label)},modifier=Modifier.fillMaxWidth())
}
@Composable private fun <T> Choice(value:T,choices:List<T>,label:(T)->String,change:(T)->Unit)=Choice(value,choices,label,null,change)
@Composable private fun <T> Choice(value:T,choices:List<T>,label:(T)->String,icon:((T)->LabSymbol)?,change:(T)->Unit){
    var expanded by remember{mutableStateOf(false)}
    Box{
        OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()){if(icon==null)Text(label(value)+" ▾") else SymbolLabel(icon(value),label(value)+" ▾")}
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
            choices.forEach{item->DropdownMenuItem(text={if(icon==null)Text(label(item)) else SymbolLabel(icon(item),label(item))},onClick={expanded=false;change(item)})}
        }
    }
}
@Composable internal fun ScienceToolsPanel(enabled:Boolean,initialTab:Int=0){
    var tab by rememberSaveable(initialTab){mutableIntStateOf(initialTab.coerceIn(scienceToolLabels.indices))}
    var choosing by rememberSaveable(initialTab){mutableStateOf(initialTab==0)}
    var search by rememberSaveable{mutableStateOf("")}
    var photoOpen by rememberSaveable(initialTab){mutableStateOf(initialTab==16)}
    var routedMode by rememberSaveable{mutableIntStateOf(-1)}
    var routedInput by rememberSaveable{mutableStateOf("")}
    var routeRevision by rememberSaveable{mutableIntStateOf(0)}
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)){
        val labels=scienceToolLabels.map{stringResource(it)}
        Text(stringResource(R.string.ux_science_intro),style=MaterialTheme.typography.bodyMedium)
        Button(onClick={photoOpen=!photoOpen},modifier=Modifier.fillMaxWidth()){if(!photoOpen){SymbolIcon(LabSymbol.CAMERA,tint=MaterialTheme.colorScheme.onPrimary);Spacer(Modifier.width(8.dp))};Text(stringResource(if(photoOpen)R.string.cancel else R.string.ux_photo_title))}
        if(photoOpen){
            PhotoSmartPanel(enabled){route->routedMode=route.tool.mode;routedInput=route.input;routeRevision++;tab=15;choosing=false;photoOpen=false}
        }else{
        OutlinedButton(onClick={choosing=!choosing},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.ux_science_select))}
        if(choosing){
            OutlinedTextField(search,{search=it.take(100)},label={Text(stringResource(R.string.ux_science_search))},singleLine=true,modifier=Modifier.fillMaxWidth())
            val groups=listOf(R.string.ux_science_group_calc to listOf(15,14,0,1,2,7),R.string.ux_science_group_time to listOf(3,4,5),R.string.ux_science_group_camera to listOf(6,8,9,10,11,12),R.string.ux_science_group_files to listOf(13))
            var found=false
            groups.forEach{(title,indices)->
                val matches=indices.filter{matchesSearch(search,labels[it],stringResource(scienceToolHelp[it]))}
                if(matches.isNotEmpty()){
                    found=true
                    Text(stringResource(title),style=MaterialTheme.typography.titleMedium)
                    HomeModules(matches.map{index->HomeModule(scienceToolLabels[index],scienceToolHelp[index],if(index in 6..12&&index!=7)R.drawable.ic_ux_tools else R.drawable.ic_ux_atom,index,if(index in 6..12)2 else 0)}){index->tab=index;choosing=false;routedMode=-1;routedInput=""}
                }
            }
            if(!found)Text(stringResource(R.string.no_results))
        }else{
        SymbolHeading(scienceSymbol(tab),labels[tab.coerceIn(labels.indices)],MaterialTheme.typography.headlineSmall,accent=2)
        val helpIds=scienceToolHelp
        HelpCard(helpIds[tab.coerceIn(helpIds.indices)],true)
        HorizontalDivider()
        when(tab){
            0->CalculatorPanel()
            1->ConverterPanel()
            2->FormulaPanel()
            3->StopwatchPanel()
            4->MetronomePanel(enabled)
            5->WavePanel(enabled)
            6->OpticalPanel(enabled)
            7->StatisticsPanel()
            8->CameraLabPanel(enabled)
            9->CameraInspectionPanel(enabled)
            10->VideoLabPanel(enabled)
            11->OpticalExtraPanel(enabled)
            12->CameraControlsPanel(enabled)
            13->ArchiveIntegrityPanel(enabled)
            14->AdvancedMathPanel()
            15->key(routeRevision){MathLaboratoryPanel(if(routedMode>=0)routedMode else 0,routedInput.takeIf{routedMode>=0},routedMode>=0)}
        }
        }
        }
    }
}
@Composable private fun CalculatorPanel(){
    var op by remember{mutableStateOf(ScienceOperation.ADD)}
    var a by rememberSaveable{mutableStateOf("")}
    var b by rememberSaveable{mutableStateOf("")}
    val result=runCatching{op.calculate(requireNotNull(number(a)),if(op.binary)requireNotNull(number(b))else 0.0)}.getOrNull()
    Choice(op,ScienceOperation.entries,{it.symbol},icon={it.labSymbol()}){op=it}
    NumberField(a,{a=it},"x")
    if(op.binary)NumberField(b,{b=it},"y")
    Text(stringResource(R.string.tool_degrees),style=MaterialTheme.typography.bodySmall)
    ToolResult(result,a.isNotBlank()&&(!op.binary||b.isNotBlank()),details=op.symbol+"; x="+a+(if(op.binary)"; y="+b else ""))
}
@Composable private fun ConverterPanel(){
    var from by remember{mutableStateOf(PhysicalUnit.M)}
    var to by remember{mutableStateOf(PhysicalUnit.CM)}
    var input by rememberSaveable{mutableStateOf("")}
    Choice(from,PhysicalUnit.entries,{it.symbol},icon={it.labSymbol()}){unit->from=unit;if(to.group!=unit.group)to=unit}
    Choice(to,PhysicalUnit.entries.filter{it.group==from.group},{it.symbol},icon={it.labSymbol()}){to=it}
    NumberField(input,{input=it},from.symbol)
    val result=runCatching{from.convert(requireNotNull(number(input)),to)}.getOrNull()
    ToolResult(result,input.isNotBlank(),to.symbol,from.symbol+" → "+to.symbol+"; "+input)
}
@Composable private fun FormulaPanel(){
    var formula by remember{mutableStateOf(ScienceFormula.SPEED)}
    var a by rememberSaveable{mutableStateOf("")}
    var b by rememberSaveable{mutableStateOf("")}
    Choice(formula,ScienceFormula.entries,{it.equation},icon={it.labSymbol()}){formula=it;a="";b=""}
    Text(stringResource(R.string.tool_si),style=MaterialTheme.typography.bodySmall)
    NumberField(a,{a=it},formula.aUnit)
    NumberField(b,{b=it},formula.bUnit)
    ToolResult(runCatching{formula.calculate(requireNotNull(number(a)),requireNotNull(number(b)))}.getOrNull(),a.isNotBlank()&&b.isNotBlank(),formula.output,formula.equation+"; "+formula.aUnit+"="+a+"; "+formula.bUnit+"="+b)
}
@Composable private fun ToolResult(result:Double?,entered:Boolean,unit:String="",details:String=""){
    if(result!=null){
        val clipboard=LocalClipboardManager.current
        val text=(display(result)+" "+unit).trim()
        Text(text,style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.primary)
        OutlinedButton(onClick={clipboard.setText(AnnotatedString(text))}){SymbolLabel(LabSymbol.COPY,stringResource(R.string.copy_result))}
        TextExport("pocketlab-calculation.txt","text/plain",details+"\n"+text+"\n")
    }
    else if(entered)Text(stringResource(R.string.tool_invalid),color=MaterialTheme.colorScheme.error)
}
@Composable private fun StopwatchPanel(){
    var accumulated by rememberSaveable{mutableLongStateOf(0)}
    var start by remember{mutableStateOf<Long?>(null)}
    var elapsed by remember{mutableLongStateOf(accumulated)}
    var laps by remember{mutableStateOf<List<Long>>(emptyList())}
    val owner=LocalLifecycleOwner.current
    fun current()=accumulated+(start?.let{SystemClock.elapsedRealtime()-it}?:0)
    fun pause(){accumulated=current();start=null;elapsed=accumulated}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)pause()}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer)}
    }
    LaunchedEffect(start){while(start!=null){elapsed=current();delay(50)}}
    Text(String.format(Locale.ROOT,"%02d:%02d.%02d",elapsed/60000,(elapsed/1000)%60,(elapsed/10)%100),style=MaterialTheme.typography.displaySmall)
    Button(onClick={if(start==null)start=SystemClock.elapsedRealtime()else pause()}){
        Text(stringResource(if(start==null)R.string.tool_start else R.string.tool_pause))
    }
    OutlinedButton(enabled=start!=null&&laps.size<100,onClick={laps=laps+current()}){Text(stringResource(R.string.tool_lap))}
    OutlinedButton(onClick={start=null;accumulated=0;elapsed=0;laps=emptyList()}){Text(stringResource(R.string.tool_reset))}
    laps.forEachIndexed{i,v->Text("${i+1} · "+String.format(Locale.ROOT,"%.2f s",v/1000.0))}
}
@Composable private fun MetronomePanel(enabled:Boolean){
    val owner=LocalLifecycleOwner.current
    var bpm by rememberSaveable{mutableIntStateOf(60)}
    var running by remember{mutableStateOf(false)}
    var beat by remember{mutableIntStateOf(0)}
    var error by remember{mutableStateOf(false)}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)running=false}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer)}
    }
    LaunchedEffect(enabled){if(!enabled)running=false}
    LaunchedEffect(running,bpm){
        if(!running)return@LaunchedEffect
        val tone=try{ToneGenerator(AudioManager.STREAM_MUSIC,15)}catch(e:RuntimeException){error=true;running=false;return@LaunchedEffect}
        try{
            val start=SystemClock.elapsedRealtime()
            var index=0L
            while(isActive&&running){
                tone.startTone(ToneGenerator.TONE_PROP_BEEP,60)
                beat=(index%4).toInt()+1
                index++
                val next=start+index*60000L/bpm
                delay((next-SystemClock.elapsedRealtime()).coerceAtLeast(1))
            }
        }finally{tone.stopTone();tone.release()}
    }
    Text("$bpm BPM · "+stringResource(R.string.tool_metronome_hint))
    Slider(value=bpm.toFloat(),onValueChange={bpm=it.toInt()},valueRange=40f..180f,enabled=enabled&&!running)
    Text(if(running)"● "+beat else "—",style=MaterialTheme.typography.displaySmall)
    Button(enabled=enabled||running,onClick={error=false;running=!running}){Text(stringResource(if(running)R.string.tool_pause else R.string.tool_start))}
    if(error)Text(stringResource(R.string.tool_invalid),color=MaterialTheme.colorScheme.error)
}

@Composable private fun OpticalPanel(enabled:Boolean){
    var distance by rememberSaveable{mutableStateOf("")}
    var reference by rememberSaveable{mutableStateOf("")}
    var target by rememberSaveable{mutableStateOf("")}
    Text(stringResource(R.string.optical_hint),style=MaterialTheme.typography.bodySmall)
    NumberField(distance,{distance=it},stringResource(R.string.optical_reference_distance))
    OpticalCapturePanel(enabled,number(distance))
    HorizontalDivider()
    NumberField(reference,{reference=it},stringResource(R.string.optical_reference_pixels))
    NumberField(target,{target=it},stringResource(R.string.optical_target_pixels))
    val result=runCatching{OpticalDistance.estimate(requireNotNull(number(distance)),requireNotNull(number(reference)),requireNotNull(number(target)))}.getOrNull()
    ToolResult(result,listOf(distance,reference,target).all{it.isNotBlank()},"m","d_ref="+distance+" m; w_ref="+reference+" px; w_target="+target+" px")
}
