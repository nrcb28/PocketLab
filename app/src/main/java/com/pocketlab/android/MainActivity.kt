package com.pocketlab.android

import android.Manifest
import android.content.pm.PackageManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.content.res.Configuration
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.view.WindowCompat
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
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
private val darkScheme=darkColorScheme(primary=Primary,secondary=Secondary,background=Bg,surface=SurfaceColor,error=ErrorColor,onBackground=Color(0xFFE7EEF7),onSurface=Color(0xFFE7EEF7),onPrimary=Bg)
private val lightScheme=lightColorScheme(primary=Color(0xFF006C60),onPrimary=Color.White,primaryContainer=Color(0xFFD8F3EB),onPrimaryContainer=Color(0xFF004D42),secondary=Color(0xFF56439B),secondaryContainer=Color(0xFFEDE5FA),onSecondaryContainer=Color(0xFF493284),tertiary=Color(0xFF146782),tertiaryContainer=Color(0xFFD9F0FA),onTertiaryContainer=Color(0xFF124B62),background=Color(0xFFF4F7F9),surface=Color.White,onBackground=Color(0xFF18232D),onSurface=Color(0xFF18232D),surfaceVariant=Color(0xFFE4ECEC),onSurfaceVariant=Color(0xFF435254),outline=Color(0xFF748684),outlineVariant=Color(0xFFD9E2E2),error=Color(0xFFBA253D))

class MainActivity:ComponentActivity(){
    private lateinit var model:PocketLabViewModel
    override fun attachBaseContext(base:Context){
        val tag=base.getSharedPreferences("ui_language",Context.MODE_PRIVATE).getString("tag","").orEmpty()
        if(tag.isBlank()){super.attachBaseContext(base);return}
        val locale=Locale.forLanguageTag(tag)
        val config=Configuration(base.resources.configuration)
        config.setLocale(locale);config.setLayoutDirection(locale)
        super.attachBaseContext(base.createConfigurationContext(config))
    }
    private fun chooseLanguage(tag:String){getSharedPreferences("ui_language",Context.MODE_PRIVATE).edit().putString("tag",tag).apply();recreate()}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        model=ViewModelProvider(this)[PocketLabViewModel::class.java]
        setContent {
            var theme by remember{mutableStateOf(getSharedPreferences("appearance",Context.MODE_PRIVATE).getString("theme","system")?:"system")}
            val dark=when(theme){"dark"->true;"light"->false;else->isSystemInDarkTheme()}
            SideEffect {
                WindowCompat.getInsetsController(window,window.decorView).apply {
                    isAppearanceLightStatusBars=!dark
                    isAppearanceLightNavigationBars=!dark
                }
            }
            MaterialTheme(colorScheme=if(dark)darkScheme else lightScheme){PocketLab(model,theme){next->theme=next;getSharedPreferences("appearance",Context.MODE_PRIVATE).edit().putString("theme",next).apply()}}
        }
    }
    override fun onStart(){super.onStart();NativeMemoryMonitor.refresh(this);if(::model.isInitialized)model.onForeground()}
    override fun onTrimMemory(level:Int){super.onTrimMemory(level);if(level>=10)NativeMemoryMonitor.pressure(true)}
    override fun onLowMemory(){super.onLowMemory();NativeMemoryMonitor.pressure(true)}
    override fun onStop(){
        super.onStop()
        if(!isChangingConfigurations && ::model.isInitialized) model.onBackground()
    }
    @Composable private fun PocketLab(vm:PocketLabViewModel,theme:String,setTheme:(String)->Unit){
        val prefs=remember{getSharedPreferences("appearance",Context.MODE_PRIVATE)}
        var favorites by remember{mutableStateOf(prefs.getStringSet("favorites",emptySet()).orEmpty().toSet())}
        var compareIds by rememberSaveable{mutableStateOf(arrayListOf<String>())}
        val comparison by vm.comparison.collectAsStateWithLifecycle()
        fun toggleFavorite(i:Instrument){favorites=if(i.name in favorites)favorites-i.name else favorites+i.name;prefs.edit().putStringSet("favorites",favorites).apply()}
        val ui by vm.ui.collectAsStateWithLifecycle()
        val history by vm.history.collectAsStateWithLifecycle()
        val autoCal by vm.autoCalibration.collectAsStateWithLifecycle()
        val extendedCal by vm.extended.collectAsStateWithLifecycle()
        val profiles by vm.profileHistory.collectAsStateWithLifecycle()
        val lastCalibration by vm.lastCalibrationChange.collectAsStateWithLifecycle()
        val verificationDates by vm.verificationDates.collectAsStateWithLifecycle()
        val eco by vm.eco.collectAsStateWithLifecycle()
        val detail by vm.detail.collectAsStateWithLifecycle()
        val fileBusy by vm.fileBusy.collectAsStateWithLifecycle()
        val notice by vm.notice.collectAsStateWithLifecycle()
        val devices by vm.bleDevices.collectAsStateWithLifecycle()
        val scanning by vm.bleScanning.collectAsStateWithLifecycle()
        val selectedDevice by vm.bleSelected.collectAsStateWithLifecycle()
        var advanced by remember{mutableStateOf(prefs.getBoolean("advanced_mode",false))}
        fun chooseMode(value:Boolean){advanced=value;prefs.edit().putBoolean("advanced_mode",value).apply()}
        fun openPermissions(){runCatching{startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+packageName)))}}
        var shortcuts by remember{mutableStateOf(prefs.getStringSet("quick_modules",setOf("1","2","5","10")).orEmpty().mapNotNull{it.toIntOrNull()}.filter{it in 1..10}.take(4).toSet())}
        fun setShortcuts(value:Set<Int>){shortcuts=value;prefs.edit().putStringSet("quick_modules",value.map{it.toString()}.toSet()).apply()}
        var requirementsVersion by remember{mutableIntStateOf(0)}
        var scienceTab by rememberSaveable{mutableIntStateOf(0)}
        var categoryFilter by rememberSaveable{mutableIntStateOf(0)}
        var deleteId by rememberSaveable{mutableStateOf<String?>(null)}
        var query by rememberSaveable{mutableStateOf("")}
        var sessionFilter by rememberSaveable{mutableIntStateOf(0)}
        var sortSamples by rememberSaveable{mutableStateOf(false)}
        var instrumentQuery by rememberSaveable{mutableStateOf("")}
        var availableOnly by rememberSaveable{mutableStateOf(false)}
        var showDiagnostics by rememberSaveable{mutableStateOf(false)}
        var page by rememberSaveable{mutableIntStateOf(0)}
        var showTour by rememberSaveable{mutableStateOf(!prefs.getBoolean("tour_seen",false))}
        var homeQuery by rememberSaveable{mutableStateOf("")}
        fun dismissTour(){showTour=false;prefs.edit().putBoolean("tour_seen",true).apply()}
        var selectedNames by rememberSaveable{mutableStateOf(arrayListOf<String>())}
        val selected=selectedNames.map{Instrument.valueOf(it)}.toSet()
        val defaultName=stringResource(R.string.default_experiment)
        var name by rememberSaveable{mutableStateOf(defaultName)}
        var focusedName by rememberSaveable{mutableStateOf<String?>(null)}
        val focused=focusedName?.let{Instrument.valueOf(it)}
        val availableInstruments=vm.inventory.filter{it.available}.map{it.instrument}.toSet()
        var pendingNames by rememberSaveable{mutableStateOf(arrayListOf<String>())}
        var pendingRecord by rememberSaveable{mutableStateOf(false)}
        var pendingTitle by rememberSaveable{mutableStateOf("")}
        var pendingDuration by rememberSaveable{mutableIntStateOf(0)}
        var pendingDescription by rememberSaveable{mutableStateOf("")}
        var pendingTags by rememberSaveable{mutableStateOf(arrayListOf<String>())}
        var permittedNames by rememberSaveable{mutableStateOf(arrayListOf<String>())}
        var showPartialPermissions by rememberSaveable{mutableStateOf(false)}
        var durationInput by rememberSaveable{mutableStateOf("0")}
        var descriptionInput by rememberSaveable{mutableStateOf("")}
        var tagsInput by rememberSaveable{mutableStateOf("")}
        val studioPlan=runCatching{ExperimentPlan(durationInput.toInt(),descriptionInput,tagsInput.split(',').map{it.trim()}.filter{it.isNotBlank()}.distinct())}.getOrNull()
        var message by remember{mutableStateOf<String?>(null)}
        var exportId by rememberSaveable{mutableStateOf<String?>(null)}
        var reportId by rememberSaveable{mutableStateOf<String?>(null)}
        fun granted(permission:String)=checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
        fun blePermissions()=if(Build.VERSION.SDK_INT>=31)listOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT) else listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        fun requirement(i:Instrument):Int=when(i){
            Instrument.AUDIO_LEVEL,Instrument.AUDIO_SPECTRUM->if(granted(Manifest.permission.RECORD_AUDIO))R.string.ux_diag_ready else R.string.ux_diag_permission
            Instrument.GPS->if(granted(Manifest.permission.ACCESS_FINE_LOCATION))R.string.ux_diag_gps else R.string.ux_diag_permission
            Instrument.COLOR->if(granted(Manifest.permission.CAMERA))R.string.ux_diag_ready else R.string.ux_diag_permission
            Instrument.BLE->if(!blePermissions().all{granted(it)})R.string.ux_diag_permission else if(selectedDevice==null)R.string.ux_diag_ble else R.string.ux_diag_ready
            Instrument.WIFI->R.string.ux_diag_wifi
            else->R.string.ux_diag_ready
        }
        val scanPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){_->
            if(blePermissions().all{granted(it)})vm.scanBle()else message=getString(R.string.permission_denied)
        }
        fun scan(){val missing=blePermissions().filterNot{granted(it)};if(missing.isEmpty())vm.scanBle()else scanPermission.launch(missing.toTypedArray())}
        val permissions=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){_->
            val action=pendingNames.map{Instrument.valueOf(it)}.toSet();pendingNames=arrayListOf()
            val allowed=action.filter{instrument->when(instrument){
                Instrument.AUDIO_LEVEL,Instrument.AUDIO_SPECTRUM->granted(Manifest.permission.RECORD_AUDIO)
                Instrument.GPS->granted(Manifest.permission.ACCESS_FINE_LOCATION)
                Instrument.COLOR->granted(Manifest.permission.CAMERA)
                Instrument.BLE->blePermissions().all{granted(it)}
                else->true
            }}.toSet()
            if(allowed.isNotEmpty()&&allowed==action)vm.start(allowed,pendingRecord,pendingTitle,ExperimentPlan(pendingDuration,pendingDescription,pendingTags.toList()))
            else{
                message=getString(R.string.permission_denied)
                if(allowed.isNotEmpty()){permittedNames=ArrayList(allowed.map{it.name});showPartialPermissions=true}
            }
        }
        val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
            val id=exportId;exportId=null
            if(uri!=null && id!=null)vm.export(id,uri)
        }
        val report=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
            val id=reportId;reportId=null
            if(uri!=null&&id!=null)vm.report(id,uri,resources.configuration.locales[0].toLanguageTag())
        }
        fun start(set:Set<Instrument>,record:Boolean,title:String,plan:ExperimentPlan=ExperimentPlan()){
            message=null
            val required=mutableListOf<String>()
            if(set.any{it==Instrument.AUDIO_LEVEL||it==Instrument.AUDIO_SPECTRUM}&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)required.add(Manifest.permission.RECORD_AUDIO)
            if(Instrument.GPS in set&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){required.add(Manifest.permission.ACCESS_COARSE_LOCATION);required.add(Manifest.permission.ACCESS_FINE_LOCATION)}
            if(Instrument.COLOR in set&&!granted(Manifest.permission.CAMERA))required.add(Manifest.permission.CAMERA)
            if(Instrument.BLE in set)required.addAll(blePermissions().filterNot{granted(it)})
            if(required.isNotEmpty()){
                pendingNames=ArrayList(set.map{it.name});pendingRecord=record;pendingTitle=title;pendingDuration=plan.durationSeconds;pendingDescription=plan.description;pendingTags=ArrayList(plan.tags);permissions.launch(required.distinct().toTypedArray())
            }else vm.start(set,record,title,plan)
        }
        LaunchedEffect(history){compareIds=ArrayList(compareIds.filter{id->history.any{it.id==id}})}
        val busy=ui.state in setOf(SessionState.PREPARING,SessionState.RECORDING,SessionState.PAUSED,SessionState.STOPPING,SessionState.SAVING)
        val canStart=ui.ready&&!busy&&!ui.transitioning&&!fileBusy&&!scanning
        if(showPartialPermissions){
            AlertDialog(onDismissRequest={showPartialPermissions=false;permittedNames=arrayListOf()},
                title={Text(stringResource(R.string.partial_permissions))},
                text={Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(stringResource(R.string.partial_permissions_hint))
                    permittedNames.mapNotNull{runCatching{Instrument.valueOf(it)}.getOrNull()}.forEach{i->Text("• "+stringResource(i.labelId()))}
                }},
                confirmButton={TextButton(enabled=canStart,onClick={
                    val allowed=permittedNames.mapNotNull{runCatching{Instrument.valueOf(it)}.getOrNull()}.toSet()
                    showPartialPermissions=false;permittedNames=arrayListOf();message=null
                    vm.start(allowed,pendingRecord,pendingTitle,ExperimentPlan(pendingDuration,pendingDescription,pendingTags.toList()))
                }){Text(stringResource(R.string.continue_allowed))}},
                dismissButton={TextButton(onClick={showPartialPermissions=false;permittedNames=arrayListOf()}){Text(stringResource(R.string.cancel))}})
        }
        deleteId?.let{id->AlertDialog(onDismissRequest={deleteId=null},title={Text(stringResource(R.string.delete_session))},text={Text(stringResource(R.string.delete_warning))},confirmButton={TextButton(onClick={deleteId=null;vm.delete(id)}){Text(stringResource(R.string.delete))}},dismissButton={TextButton(onClick={deleteId=null}){Text(stringResource(R.string.cancel))}})}
        if(showTour)WelcomeTour(::dismissTour){dismissTour();focusedName=null;page=1}
        BackHandler(enabled=page!=0||focusedName!=null){
            when {
                page==1&&focusedName!=null -> focusedName=null
                page!=0 -> {page=0;focusedName=null}
                else -> focusedName=null
            }
        }
        val listState=rememberLazyListState()
        LaunchedEffect(page,focusedName){listState.scrollToItem(0);if(page!=7){vm.cancelAutoCalibration();vm.cancelExtendedCalibration()}}
        fun preparePreset(preset:ExperimentPreset,usable:Set<Instrument>){
            if(!canStart||usable.isEmpty())return
            selectedNames=ArrayList(usable.map{it.name});durationInput=preset.durationSeconds.toString();name=getString(preset.labelId());descriptionInput=getString(preset.instructionsId()).take(1000);focusedName=null;page=2
        }
        fun openModule(destination:Int){focusedName=null;if(destination==5)scienceTab=0;page=destination}
        val allModules=listOf(
            HomeModule(R.string.explore,R.string.ux_start_measure,R.drawable.ic_ux_measure,1),
            HomeModule(R.string.ux_create_experiment,R.string.ux_start_studio,R.drawable.ic_ux_create,2,1),
            HomeModule(R.string.science_tools,R.string.ux_start_science,R.drawable.ic_ux_tools,5,2),
            HomeModule(R.string.radio_tools,R.string.ux_start_network,R.drawable.ic_ux_network,4),
            HomeModule(R.string.nav_sessions,R.string.ux_start_history,R.drawable.ic_ux_history,3,1),
            HomeModule(R.string.external_devices,R.string.ux_start_ble,R.drawable.ic_ux_ble,8,2),
            HomeModule(R.string.settings,R.string.ux_start_settings,R.drawable.ic_ux_settings,7),
            HomeModule(R.string.hardware_details,R.string.ux_start_hardware,R.drawable.ic_ux_hardware,6,2),
            HomeModule(R.string.ux_help_center,R.string.ux_help_center_desc,R.drawable.ic_ux_help,9,1),
            HomeModule(R.string.ux_advisor,R.string.ux_advisor_desc,R.drawable.ic_ux_atom,10,1)
        )
        val compactNav=LocalDensity.current.fontScale>1.3f
        val navIcons=listOf(R.drawable.ic_ux_home,R.drawable.ic_ux_measure,R.drawable.ic_ux_create,R.drawable.ic_ux_history,R.drawable.ic_ux_network)
        CompositionLocalProvider(LocalAdvancedMode provides advanced){
        Scaffold(containerColor=MaterialTheme.colorScheme.background,bottomBar={
            NavigationBar(containerColor=MaterialTheme.colorScheme.surface){
                listOf(stringResource(R.string.nav_home),stringResource(R.string.ux_nav_measure),stringResource(R.string.ux_nav_create),stringResource(R.string.ux_nav_sessions),stringResource(R.string.radio_tools)).forEachIndexed{i,label->
                    NavigationBarItem(selected=page==i,onClick={page=i;if(i==1)focusedName=null},icon={LabIcon(navIcons[i],label,Modifier.size(24.dp),LocalContentColor.current)},label={Text(label,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelSmall)},alwaysShowLabel=!compactNav)
                }
            }
        }){padding->
            LazyColumn(Modifier.fillMaxSize().padding(padding),state=listState,contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        LabIcon(R.drawable.ic_ux_atom,modifier=Modifier.size(30.dp))
                        Text("POCKETLAB",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                        IconButton(onClick={page=9}){LabIcon(R.drawable.ic_ux_help,stringResource(R.string.ux_help_center))}
                    }
                    Text(listOf(stringResource(R.string.title_home),stringResource(R.string.nav_instruments),stringResource(R.string.title_studio),stringResource(R.string.nav_sessions),stringResource(R.string.radio_tools),stringResource(R.string.science_tools),stringResource(R.string.hardware_details),stringResource(R.string.settings),stringResource(R.string.external_devices),stringResource(R.string.ux_help_center),stringResource(R.string.ux_advisor))[page.coerceIn(0,10)],style=MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.ux_local_mode)+" · "+stringResource(ui.state.labelId()),color=if(ui.state==SessionState.RECORDING)MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,style=MaterialTheme.typography.labelMedium)
                }
                if(page==0)item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    HealthTile(stringResource(R.string.battery),ui.batteryPercent?.let{it.toString()+" %"}?:"—",Modifier.weight(1f),R.drawable.ic_ux_battery)
                    HealthTile(stringResource(R.string.thermal),stringResource(thermalLabel(ui.thermalStatus)),Modifier.weight(1f),R.drawable.ic_ux_thermal)
                }}
                if(page==0)item{HelpCard(R.string.ux_health_info)}
                notice?.let{id->item{OutlinedCard(Modifier.fillMaxWidth()){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text(stringResource(id),modifier=Modifier.weight(1f));TextButton(onClick=vm::clearNotice){Text(stringResource(R.string.ux_clear_message))}}}}}
                message?.let{err->item{OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
                    Text(err,color=MaterialTheme.colorScheme.error)
                    TextButton(onClick={openPermissions()}){Text(stringResource(R.string.ux_open_android_settings))}
                    TextButton(onClick={page=9}){Text(stringResource(R.string.ux_help_center))}
                }}}}
                ui.error?.let{err->item{Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){Column(Modifier.padding(12.dp)){
                    Text(stringResource(if(err.startsWith("E011"))R.string.thermal_pause else R.string.technical_error),color=MaterialTheme.colorScheme.error)
                    TextButton(onClick={showDiagnostics=!showDiagnostics}){Text(stringResource(R.string.diagnostics))}
                    if(showDiagnostics)Text(err,style=MaterialTheme.typography.bodySmall)
                }}}}
                if(busy){
                    item{SessionControls(ui,vm)}
                    ui.performance?.let{perf->item{PerformanceCard(perf)}}
                }
                when(page){
                    0->{
                        item{Card(onClick={page=6},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
                            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                    IconTile(R.drawable.ic_ux_hardware)
                                    Text(stringResource(R.string.hardware_inventory),style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                                    LabIcon(R.drawable.ic_ux_chevron)
                                }
                                Text("${vm.inventory.count{it.available}} / ${vm.inventory.size} · "+stringResource(R.string.available),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.headlineMedium)
                                LinearProgressIndicator(progress={if(vm.inventory.isEmpty())0f else vm.inventory.count{it.available}.toFloat()/vm.inventory.size},modifier=Modifier.fillMaxWidth())
                                Text(stringResource(R.string.hardware_hint),style=MaterialTheme.typography.bodySmall)
                            }
                        }}
                        if(!advanced)item{WelcomeCard{showTour=true}}
                        item{ModePanel(advanced,::chooseMode)}
                        item{Text(stringResource(R.string.ux_start_title),style=MaterialTheme.typography.titleLarge)}
                        item{OutlinedTextField(homeQuery,{homeQuery=it.take(100)},label={Text(stringResource(R.string.ux_global_search))},singleLine=true,modifier=Modifier.fillMaxWidth())}
                        val modules=allModules.filter{matchesSearch(homeQuery,getString(it.title),getString(it.description))}
                        if(homeQuery.isBlank())item{ShortcutPanel(allModules,shortcuts,::setShortcuts,::openModule)}
                        val sensorResults=if(homeQuery.isBlank())emptyList() else vm.inventory.filter{d->matchesSearch(homeQuery,getString(d.instrument.labelId()),d.instrument.name,getString(d.instrument.guideId()))}
                        val toolResults=if(homeQuery.isBlank())emptyList() else scienceToolLabels.indices.filter{matchesSearch(homeQuery,getString(scienceToolLabels[it]),getString(scienceToolHelp[it]))}
                        if(modules.isEmpty()&&sensorResults.isEmpty()&&toolResults.isEmpty())item{Text(stringResource(R.string.no_results))}
                        if(modules.isNotEmpty())item{HomeModules(modules,::openModule)}
                        if(sensorResults.isNotEmpty())item{Text(stringResource(R.string.ux_global_instruments),style=MaterialTheme.typography.titleLarge)}
                        items(sensorResults,key={"search-sensor-"+it.instrument.name}){d->OutlinedCard(onClick={focusedName=d.instrument.name;page=1},modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){SymbolHeading(d.instrument.labSymbol(),stringResource(d.instrument.labelId()));Text(if(d.available)d.instrument.unit else stringResource(R.string.ux_global_unavailable))}}}
                        if(toolResults.isNotEmpty())item{Text(stringResource(R.string.ux_global_tools),style=MaterialTheme.typography.titleLarge)}
                        items(toolResults,key={"search-tool-"+it}){index->OutlinedCard(onClick={scienceTab=index;page=5},modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){SymbolHeading(scienceSymbol(index),stringResource(scienceToolLabels[index]),accent=2);Text(stringResource(scienceToolHelp[index]),style=MaterialTheme.typography.bodySmall,maxLines=2)}}}
                        if(favorites.isNotEmpty()){
                            item{Text(stringResource(R.string.favorites),style=MaterialTheme.typography.titleLarge)}
                            items(vm.inventory.filter{it.instrument.name in favorites},key={"favorite-"+it.instrument.name}){d->
                                Card(onClick={focusedName=d.instrument.name;page=1},modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
                                    Column(Modifier.padding(16.dp)){SymbolHeading(d.instrument.labSymbol(),stringResource(d.instrument.labelId()));Text(if(d.available)d.instrument.unit else stringResource(R.string.unavailable))}
                                }
                            }
                        }
                        if(ui.readings.isNotEmpty())items(ui.readings.keys.toList(),key={"reading-"+it.name}){i->ReadingCard(i,ui.readings[i],ui.settings)}

                    }
                    6->{item{HardwareInventoryPanel()};item{
                        val version=requirementsVersion
                        key(version){AvailabilityPanel(vm.inventory,::requirement,{requirementsVersion++},::openPermissions){i->focusedName=i.name;page=1}}
                    }}
                    10->{item{Button(onClick={scienceTab=16;page=5},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.ux_photo_title))}};item{AssistantPanel(ui.readings,availableInstruments,canStart,{i->focusedName=i.name;page=1},::preparePreset,{scienceTab=14;page=5},{scienceTab=15;page=5},{scienceTab=16;page=5})}}
                    7->{item{ModePanel(advanced,::chooseMode)};item{ShortcutPanel(allModules,shortcuts,::setShortcuts,::openModule)};item{
                        Text(stringResource(R.string.ux_permissions_status),style=MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.ux_permissions_status_desc))
                        OutlinedButton(onClick={openPermissions()}){Text(stringResource(R.string.ux_open_android_settings))}
                    };item{AutoCalibrationPanel(ui.settings,vm.inventory,canStart,autoCal,vm::beginAutoCalibration,vm::cancelAutoCalibration,vm::applyAutoCalibration,vm::updateSettings)};item{ExtendedCalibrationPanel(extendedCal,ui.settings,vm.inventory,canStart,vm::selectExtended,vm::captureExtended,vm::cancelExtendedCalibration,vm::applyExtendedCalibration)};item{CalibrationHistoryPanel(profiles,lastCalibration,canStart,vm::restoreCalibrationProfile)};item{VerificationPanel(verificationDates,vm.inventory)};item{EnergyPanel(eco,vm::setEco)};item{BuildInfoPanel()};item{
                        SettingsPanel(ui.settings,canStart,vm.inventory,vm::updateSettings)
                        ThemePanel(theme,setTheme)
                        LanguagePanel(canStart,getSharedPreferences("ui_language",Context.MODE_PRIVATE).getString("tag","").orEmpty(),::chooseLanguage)
                    }}
                    9->{item{OfflineHelpCenter({i->focusedName=i.name;page=1},{index->scienceTab=index;page=5},{destination->focusedName=null;page=destination},{openPermissions()})}}
                    8->{
                        item{
                            Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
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
                            item{FilterChip(selected=focused.name in favorites,onClick={toggleFavorite(focused)},label={Text(stringResource(if(focused.name in favorites)R.string.remove_favorite else R.string.add_favorite))})}
                            if(!advanced)item{HelpCard(R.string.ux_measure_help,true)}
                            item{ReadingCard(focused,ui.readings[focused],ui.settings)}
                            item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Button(enabled=canStart&&focused in availableInstruments,onClick={start(setOf(focused),false,getString(focused.labelId()))}){Text(stringResource(R.string.measure))}
                                OutlinedButton(enabled=canStart&&focused in availableInstruments,onClick={start(setOf(focused),true,getString(focused.labelId()))}){Text(stringResource(R.string.record))}
                            }}
                            item{InstrumentGuide(focused,vm.inventory.firstOrNull{it.instrument==focused},ui.settings)}
                            item{OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                Text(stringResource(R.string.ux_advisor),style=MaterialTheme.typography.titleMedium)
                                AdvisorFindings(ui.readings[focused])
                            }}}
                        }else {
                            item{HelpCard(R.string.ux_catalog_intro,true)}
                            item{OutlinedTextField(instrumentQuery,{instrumentQuery=it},label={Text(stringResource(R.string.search_instruments))},singleLine=true,modifier=Modifier.fillMaxWidth())}
                            item{FilterChip(selected=availableOnly,onClick={availableOnly=!availableOnly},label={Text(stringResource(R.string.available_only))})}
                            val categories=listOf(0,R.string.ux_filter_motion,R.string.ux_filter_environment,R.string.ux_filter_audio,R.string.ux_filter_connection,R.string.ux_filter_optical)
                            item{var open by remember{mutableStateOf(false)};Box{
                                OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()){Text(stringResource(if(categoryFilter==0)R.string.ux_filter_all else categoryFilter))}
                                DropdownMenu(expanded=open,onDismissRequest={open=false}){categories.forEach{id->DropdownMenuItem(text={Text(stringResource(if(id==0)R.string.ux_filter_all else id))},onClick={categoryFilter=id;open=false})}}
                            }}
                            val filtered=vm.inventory.filter{d->(!availableOnly||d.available)&&(categoryFilter==0||d.instrument.categoryId()==categoryFilter)&&matchesSearch(instrumentQuery,getString(d.instrument.labelId()),d.instrument.name,getString(d.instrument.guideId()),getString(d.instrument.stepsId()))}
                            if(filtered.isEmpty())item{Text(stringResource(R.string.no_results))}
                            items(filtered,key={it.instrument.name}){d->
                            Card(onClick={focusedName=d.instrument.name},colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
                                Column(Modifier.fillMaxWidth().padding(16.dp)){
                                    SymbolHeading(d.instrument.labSymbol(),stringResource(d.instrument.labelId()))
                                    Text(d.instrument.unit+" · "+stringResource(if(d.available)R.string.available else R.string.unavailable),color=if(d.available)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary)
                                    Text(stringResource(d.instrument.guideId()),style=MaterialTheme.typography.bodySmall,maxLines=2)
                                    if(d.name.isNotBlank())Text(d.name+" "+d.vendor,style=MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        }
                    }
                    2->{
                        item{OutlinedTextField(value=name,onValueChange={name=it},label={Text(stringResource(R.string.experiment_name))},enabled=!busy,modifier=Modifier.fillMaxWidth(),singleLine=true)}
                        item{HelpCard(R.string.ux_studio_intro,true)}
                        item{Text(stringResource(R.string.studio_hint),style=MaterialTheme.typography.bodySmall)}
                        item{RecommendedExperiments(availableInstruments,canStart,::preparePreset)}
                        item{OutlinedTextField(durationInput,{durationInput=it.take(5)},label={Text(stringResource(R.string.planned_duration))},supportingText={Text(stringResource(R.string.ux_duration_help))},isError=studioPlan==null,enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth())}
                        item{OutlinedTextField(descriptionInput,{descriptionInput=it.take(1000)},label={Text(stringResource(R.string.experiment_description))},enabled=!busy,modifier=Modifier.fillMaxWidth())}
                        item{OutlinedTextField(tagsInput,{tagsInput=it.take(409)},label={Text(stringResource(R.string.experiment_tags))},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth())}
                        items(vm.inventory){d->
                            val chosen=d.instrument in selected
                            Row(Modifier.fillMaxWidth().toggleable(value=chosen,enabled=d.available&&!busy,onValueChange={checked->selectedNames=ArrayList((if(checked)selected+d.instrument else selected-d.instrument).map{it.name})}).padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                                Checkbox(checked=chosen,onCheckedChange=null,enabled=d.available&&!busy)
                                Column(Modifier.weight(1f)){Text(stringResource(d.instrument.labelId()));Text(if(d.available)d.instrument.unit else stringResource(R.string.unavailable),color=if(d.available)MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary)}
                            }
                        }
                        item{ProtocolPanel(name,selected,studioPlan,availableInstruments,canStart){p->
                            name=p.title;selectedNames=ArrayList(p.instruments.map{it.name});durationInput=p.plan.durationSeconds.toString();descriptionInput=p.plan.description;tagsInput=p.plan.tags.joinToString(",")
                        }}
                        item{Button(enabled=canStart && selected.isNotEmpty()&&studioPlan!=null,onClick={studioPlan?.let{start(selected,true,name,it)}},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.start_experiment))}}
                        items(ui.readings.keys.toList()){i->ReadingCard(i,ui.readings[i],ui.settings)}
                    }
                    5->{item{OutlinedButton(onClick={page=0}){Text(stringResource(R.string.nav_home))}};item{ScienceToolsPanel(canStart,scienceTab)}}
                    4->{item{RadioPanel(canStart)}}
                    3->{
                        item{HelpCard(R.string.ux_sessions_intro,true)}
                        if(history.isEmpty())item{Text(stringResource(R.string.empty_sessions))}
                        item{OutlinedTextField(query,{query=it},label={Text(stringResource(R.string.search_sessions))},singleLine=true,modifier=Modifier.fillMaxWidth())}
                        item{Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                            Text(stringResource(R.string.ux_hist_filter),style=MaterialTheme.typography.titleMedium)
                            listOf(R.string.ux_hist_all,R.string.ux_hist_complete,R.string.ux_hist_incomplete).forEachIndexed{index,id->FilterChip(selected=sessionFilter==index,onClick={sessionFilter=index},label={Text(stringResource(id))})}
                            FilterChip(selected=sortSamples,onClick={sortSamples=!sortSamples},label={Text(stringResource(R.string.ux_hist_sort))})
                            Text(stringResource(R.string.ux_hist_compare_hint),style=MaterialTheme.typography.bodySmall)
                            Text(stringResource(R.string.ux_hist_selected)+": "+compareIds.size+"/2")
                            compareIds.forEach{id->history.firstOrNull{it.id==id}?.let{Text(it.title,style=MaterialTheme.typography.bodySmall)}}
                            if(compareIds.isNotEmpty())TextButton(onClick={compareIds=arrayListOf()}){Text(stringResource(R.string.ux_hist_clear))}
                        }}
                        val visibleSessions=history.filter{(!busy||it.complete)&&(sessionFilter==0||(sessionFilter==1&&it.complete)||(sessionFilter==2&&!it.complete))&&matchesSearch(query,it.title,it.id)}.let{rows->if(sortSamples)rows.sortedByDescending{it.sampleCount}else rows}
                        item{Text(stringResource(R.string.ux_hist_count)+": "+visibleSessions.size)}
                        if(visibleSessions.isEmpty()&&history.isNotEmpty())item{Text(stringResource(R.string.ux_hist_empty))}
                        if(fileBusy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
                        detail?.let{data->item{SessionDetailCard(data,vm::closeDetail)}}
                        item{Button(enabled=compareIds.size==2&&!busy&&!fileBusy,onClick={vm.compare(compareIds[0],compareIds[1])}){Text(stringResource(R.string.compare_sessions)+" ("+compareIds.size+"/2)")}}
                        comparison?.let{pair->item{ComparisonCard(pair,vm::closeComparison)}}
                        items(visibleSessions,key={it.id}){s->
                            Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
                                Column(Modifier.fillMaxWidth().padding(16.dp)){
                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        Checkbox(checked=s.id in compareIds,onCheckedChange={checked->compareIds=ArrayList(if(checked)(compareIds+s.id).takeLast(2)else compareIds.filterNot{it==s.id})},enabled=!busy&&!fileBusy)
                                        Text(s.title,style=MaterialTheme.typography.titleMedium)
                                    }
                                    Text(stringResource(if(s.complete)R.string.saved else R.string.incomplete),color=if(s.complete)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary)
                                    Text(s.id,style=MaterialTheme.typography.bodySmall)
                                    Text(stringResource(R.string.samples)+": "+s.sampleCount)
                                    OutlinedButton(enabled=!fileBusy&&!busy,onClick={vm.inspect(s.id)}){Text(stringResource(R.string.analyze_session))}
                                    OutlinedButton(enabled=!fileBusy&&!busy,onClick={exportId=s.id;export.launch("pocketlab-"+s.id+".zip")}){Text(stringResource(R.string.export_zip))}
                                    OutlinedButton(enabled=!fileBusy&&!busy,onClick={reportId=s.id;report.launch("pocketlab-"+s.id+".pdf")}){Text(stringResource(R.string.export_pdf))}
                                    TextButton(enabled=!fileBusy&&!busy,onClick={compareIds=ArrayList(compareIds.filterNot{it==s.id});deleteId=s.id}){Text(stringResource(R.string.delete),color=MaterialTheme.colorScheme.error)}
                                }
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
    val seconds=ui.activeElapsedNs/1_000_000_000
    var markerLabel by rememberSaveable(ui.startNs){mutableStateOf("")}
    var markerFailed by remember(ui.startNs){mutableStateOf(false)}
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(ui.state==SessionState.RECORDING)"● "+stringResource(R.string.acquiring) else stringResource(ui.state.labelId()),color=MaterialTheme.colorScheme.tertiary)
            Text(String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60),fontFamily=FontFamily.Monospace,fontSize=28.sp)
            Text(stringResource(R.string.active_duration),style=MaterialTheme.typography.bodySmall)
            HelpCard(R.string.ux_session_controls)
            ui.limitNs?.let{limit->
                LinearProgressIndicator(progress={(ui.activeElapsedNs.toDouble()/limit).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                Text(stringResource(R.string.planned_duration_short)+": "+limit/1_000_000_000+" s")
            }
            if(ui.recordingToFile&&ui.state==SessionState.RECORDING){
                OutlinedTextField(markerLabel,{markerLabel=it.filterNot{c->c.isISOControl()}.take(80);markerFailed=false},label={Text(stringResource(R.string.marker_label))},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedButton(enabled=markerLabel.isNotBlank()&&ui.markerCount<ExperimentMarker.MAX_COUNT,onClick={
                    markerFailed=!vm.addMarker(markerLabel);if(!markerFailed)markerLabel=""
                }){Text(stringResource(R.string.add_marker)+" ("+ui.markerCount+"/"+ExperimentMarker.MAX_COUNT+")")}
                if(markerFailed)Text(stringResource(R.string.marker_failed),color=MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                if(ui.state==SessionState.RECORDING)OutlinedButton(onClick={vm.pause()}){Text(stringResource(R.string.pause))}
                if(ui.state==SessionState.PAUSED)OutlinedButton(enabled=!ui.transitioning,onClick={vm.resume()}){Text(stringResource(R.string.resume))}
                Button(enabled=ui.state==SessionState.RECORDING||ui.state==SessionState.PAUSED,onClick={vm.stop()}){Text(stringResource(R.string.finish))}
            }
        }
    }
}
@Composable private fun ReadingCard(i:Instrument,r:Reading?,settings:AcquisitionSettings){
    val advanced=LocalAdvancedMode.current
    var technical by rememberSaveable(i.name,advanced){mutableStateOf(advanced)}
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            SymbolHeading(i.labSymbol(),stringResource(i.labelId()),MaterialTheme.typography.titleLarge)
            if(r==null){Text(stringResource(when(i){Instrument.WIFI->R.string.no_wifi;Instrument.GPS->R.string.no_gps;else->R.string.no_samples}));return@Column}
            val shown=i.scalar(r.values)
            Text(String.format(Locale.ROOT,"%.2f",shown)+" "+i.unit,fontFamily=FontFamily.Monospace,fontSize=30.sp,color=MaterialTheme.colorScheme.primary)
            if(i==Instrument.COLOR){
                val rgb=r.values.take(3)
                if(rgb.size==3&&rgb.all{it in 0f..255f}){
                    Box(Modifier.fillMaxWidth().height(80.dp).background(Color(rgb[0]/255f,rgb[1]/255f,rgb[2]/255f),RoundedCornerShape(12.dp)))
                    Text(ColorMath.hex(rgb)+" · RGB "+rgb.joinToString(" / "){String.format(Locale.ROOT,"%.0f",it)})
                    Text("HSV "+ColorMath.hsv(rgb).joinToString(" / "){String.format(Locale.ROOT,"%.1f",it)})
                    Text(stringResource(R.string.color_warning),color=MaterialTheme.colorScheme.tertiary)
                }
            }else if(i==Instrument.GPS){Text(String.format(Locale.ROOT,"Lat %.6f° · Lon %.6f°",r.values[0],r.values[1]));Text(stringResource(R.string.gps_precision),color=MaterialTheme.colorScheme.tertiary)}
            else if(r.values.size in 2..3)Text(r.values.mapIndexed{index,v->"${listOf("X","Y","Z")[index]}: ${String.format(Locale.ROOT,"%.2f",v)}"}.joinToString("   "),fontFamily=FontFamily.Monospace)
            Text(stringResource(R.string.samples)+": "+r.count+" · "+stringResource(R.string.quality)+": "+stringResource(r.quality.labelId())+(r.rate?.let{" · %.1f Hz".format(Locale.ROOT,it)}?:""))
            if(!advanced){
                Text(stringResource(R.string.ux_interpretation),style=MaterialTheme.typography.titleSmall)
                Text(stringResource(when(r.quality){SampleQuality.LOW,SampleQuality.UNRELIABLE->R.string.ux_quality_caution;SampleQuality.UNKNOWN->R.string.ux_quality_unknown;else->R.string.ux_quality_ok}),style=MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick={technical=!technical}){Text(stringResource(if(technical)R.string.ux_hide_details else R.string.ux_show_details))}
            if(technical){
                Text(stringResource(R.string.sequence_gaps)+": "+r.dropped,style=MaterialTheme.typography.bodySmall)
                r.statistics?.let { st -> Text(statsLabel(st),style=MaterialTheme.typography.bodySmall) }
                r.audioRate?.let { fs -> Text("PCM: "+fs+" Hz · "+stringResource(if(r.estimated)R.string.estimated_time else R.string.audio_clock)) }
            }
            HelpCard(R.string.ux_graph_help)
            if(r.clipped)Text(stringResource(R.string.clipping),color=MaterialTheme.colorScheme.tertiary)
            if(i!=Instrument.AUDIO_SPECTRUM){
                var window by rememberSaveable(i.name){mutableIntStateOf(180)}
                var zero by rememberSaveable(i.name){mutableStateOf(false)}
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf(45,90,180).forEach{n->FilterChip(selected=window==n,onClick={window=n},label={Text(n.toString())})}}
                Text(stringResource(R.string.plot_recent_samples),style=MaterialTheme.typography.bodySmall)
                FilterChip(selected=zero,onClick={zero=!zero},label={Text(stringResource(R.string.plot_include_zero))})
                val visible=r.graph.takeLast(window)
                var inspect by rememberSaveable(i.name){mutableStateOf(false)}
                var cursor by rememberSaveable(i.name){mutableFloatStateOf(1f)}
                FilterChip(selected=inspect,onClick={inspect=!inspect},label={Text(stringResource(R.string.ux_cursor))})
                Plot(visible,zero,if(inspect)cursor else null)
                if(inspect){
                    Text(stringResource(R.string.ux_cursor_desc),style=MaterialTheme.typography.bodySmall)
                    Slider(cursor,{cursor=it},enabled=visible.isNotEmpty())
                    val point=LabAdvisor.sampleAt(visible,cursor)
                    Text(point?.let{stringResource(R.string.ux_cursor_sample)+" "+(it.first+1)+"/"+visible.size+" · "+String.format(Locale.ROOT,"%.4g",it.second)+" "+i.unit}?:stringResource(R.string.ux_cursor_empty))
                }
            }else Plot(r.graph)
            Text(stringResource(if(i==Instrument.AUDIO_SPECTRUM)R.string.ux_graph_axis_fft else R.string.ux_graph_axis_samples),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(i.supportsDisplayFilter&&settings.displayFilter!=DisplayFilter.NONE)Text(stringResource(R.string.filter_visual),style=MaterialTheme.typography.bodySmall)
            if(i==Instrument.WIFI)Text(stringResource(R.string.wifi_hint),color=MaterialTheme.colorScheme.tertiary)
            if(i==Instrument.AUDIO_LEVEL){
                val offset=settings.splOffset
                if(offset!=null)Text(stringResource(R.string.spl_estimated)+": "+String.format(Locale.ROOT,"%.1f dB",shown+offset),color=MaterialTheme.colorScheme.tertiary)
                else Text(stringResource(R.string.audio_hint),color=MaterialTheme.colorScheme.tertiary)
            }
            if(i==Instrument.AUDIO_SPECTRUM){
                val peak=r.audioRate?.let{Dsp.dominantFrequency(r.values,it)}
                Text(if(peak==null)stringResource(R.string.no_peak) else stringResource(R.string.dominant_peak)+": "+String.format(Locale.ROOT,"%.1f Hz",peak))
                Text("FFT "+(2*(r.values.size-1))+" · "+settings.window.name+" · 50% · 0 – "+(r.audioRate?.div(2)?:"?")+" Hz.")
                if(r.spectrogram.isNotEmpty()){Text(stringResource(R.string.spectrogram),style=MaterialTheme.typography.bodySmall);Spectrogram(r.spectrogram)}
            }
            if(i==Instrument.ACCELEROMETER)Text(stringResource(R.string.gravity_hint))
            if(i==Instrument.ALTITUDE)Text(stringResource(R.string.pressure_reference)+": "+settings.pressureReference+" hPa. "+stringResource(R.string.altitude_hint))
            if(i==Instrument.MAGNETOMETER)Text(stringResource(R.string.magnetic_hint))
        }
    }
}
@Composable private fun Plot(values:List<Float>,includeZero:Boolean=false,cursor:Float?=null){
    val points=values
    val finite=points.filter{it.isFinite()}
    val trace=MaterialTheme.colorScheme.primary
    val grid=MaterialTheme.colorScheme.outlineVariant
    val cursorColor=MaterialTheme.colorScheme.secondary
    val lo=finite.minOrNull()?.let{if(includeZero)minOf(it,0f)else it}
    val hi=finite.maxOrNull()?.let{if(includeZero)maxOf(it,0f)else it}
    if(lo!=null&&hi!=null)Text(String.format(Locale.ROOT,"%.4g … %.4g",lo,hi),style=MaterialTheme.typography.bodySmall)
    val description=stringResource(R.string.signal_graph)
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics{contentDescription=description}){
        for(k in 0..4){val y=size.height*k/4;drawLine(grid,Offset(0f,y),Offset(size.width,y),1f)}
        if(points.size<2)return@Canvas
        val low=lo?:return@Canvas;val high=hi?:return@Canvas;val range=(high.toDouble()-low).coerceAtLeast(1e-12)
        fun pos(index:Int)=Offset(index*size.width/(points.size-1),if(high==low) size.height/2 else size.height-((points[index].toDouble()-low)/range).toFloat()*(size.height-8f)-4f)
        for(index in 1 until points.size)if(points[index-1].isFinite()&&points[index].isFinite())drawLine(trace,pos(index-1),pos(index),2f,StrokeCap.Round)
        cursor?.let{fraction->LabAdvisor.sampleAt(points,fraction)?.let{(index,_)->
            val p=pos(index);drawLine(cursorColor,Offset(p.x,0f),Offset(p.x,size.height),2f);drawCircle(cursorColor,5f,p)
        }}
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
    var problem by remember{mutableStateOf<Int?>(null)}
    val calibratable=inventory.filter{it.available&&it.instrument !in setOf(Instrument.AUDIO_LEVEL,Instrument.AUDIO_SPECTRUM,Instrument.COMPASS,Instrument.ALTITUDE,Instrument.GPS,Instrument.WIFI,Instrument.COLOR,Instrument.BLE)}.map{it.instrument}
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.acquisition_settings),style=MaterialTheme.typography.titleLarge)
            HelpCard(R.string.ux_calibration_help,true)
            Text(stringResource(R.string.fft_size))
            listOf(listOf(1024,2048),listOf(4096,8192)).forEach{row->
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    row.forEach{n->FilterChip(selected=size==n,onClick={size=n},enabled=enabled,label={Text(n.toString())})}
                }
            }
            Text(stringResource(R.string.window))
            Dsp.Window.entries.forEach{w->FilterChip(selected=window==w,onClick={window=w},enabled=enabled,label={Text(w.name)})}
            Text(stringResource(R.string.display_filter))
            DisplayFilter.entries.forEach{kind->FilterChip(selected=filter==kind,onClick={filter=kind},enabled=enabled,label={Text(stringResource(kind.labelId()))})}
            OutlinedTextField(pressure,{pressure=it},label={Text(stringResource(R.string.pressure_reference))},enabled=enabled,singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(spl,{spl=it},label={Text(stringResource(R.string.spl_offset))},enabled=enabled,singleLine=true,modifier=Modifier.fillMaxWidth())
            Text(stringResource(R.string.spl_hint),color=MaterialTheme.colorScheme.tertiary)
            Button(enabled=enabled,onClick={
                runCatching{
                    val ref=pressure.toDoubleOrNull()?:error("Presión no válida")
                    val offset=if(spl.isBlank())null else spl.toDoubleOrNull()?:error("Offset SPL no válido")
                    cfg.copy(fftSize=size,window=window,pressureReference=ref,splOffset=offset,displayFilter=filter)
                }.onSuccess{problem=null;save(it)}.onFailure{problem=R.string.invalid_settings}
            }){Text(stringResource(R.string.save_acquisition))}
            HorizontalDivider()
            Text(stringResource(R.string.manual_correction))
            Text(stringResource(R.string.ux_scale_current)+": "+(cfg.accelerometerScale?.joinToString(" / "){String.format(Locale.ROOT,"%.4f",it)}?:stringResource(R.string.ux_scale_identity)))
            Text(stringResource(R.string.ux_scale_reset_note),style=MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.offset_hint))
            calibratable.forEach{i->
                FilterChip(selected=selected==i,onClick={selected=i},enabled=enabled,label={Text(stringResource(i.labelId()))})
            }
            if(selected in calibratable){
                OutlinedTextField(offsets,{offsets=it},label={Text(stringResource(selected.labelId())+" · "+selected.dimensions)},singleLine=true,enabled=enabled,modifier=Modifier.fillMaxWidth())
                Button(enabled=enabled,onClick={
                    runCatching{
                        val all=cfg.offsets.toMutableMap()
                        if(offsets.isBlank())all.remove(selected)else all[selected]=offsets.split(",").map{it.trim().toFloat()}
                        cfg.copy(offsets=all,accelerometerScale=if(selected==Instrument.ACCELEROMETER)null else cfg.accelerometerScale)
                    }.onSuccess{problem=null;save(it)}.onFailure{problem=R.string.invalid_calibration}
                }){Text(stringResource(R.string.save_profile))}
            }
            problem?.let{Text(stringResource(it),color=MaterialTheme.colorScheme.error)}
        }
    }
}

@Composable private fun Spectrogram(rows:List<List<Float>>){
    val description=stringResource(R.string.spectrogram)
    Canvas(Modifier.fillMaxWidth().height(150.dp).semantics{contentDescription=description}){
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
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(data.title,style=MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.duration)+": "+String.format(Locale.ROOT,"%.2f s",data.durationNs/1e9))
            data.activeDurationNs?.let{Text(stringResource(if(data.activeDurationFinal)R.string.active_duration else R.string.active_duration_checkpoint)+": "+String.format(Locale.ROOT,"%.2f s",it/1e9))}
            if(data.missingInstruments.isNotEmpty()){
                Text(stringResource(R.string.no_sensor_data),color=MaterialTheme.colorScheme.tertiary)
                data.missingInstruments.forEach{i->Text("• "+stringResource(i.labelId()))}
            }
            if(data.description.isNotBlank())Text(data.description)
            if(data.tags.isNotEmpty())Text(data.tags.joinToString(" · "))
            if(data.markers.isNotEmpty()){
                Text(stringResource(R.string.event_markers),style=MaterialTheme.typography.titleMedium)
                data.markers.forEach{marker->TextButton(onClick={playing=false;position=(marker.timestampNs.toDouble()/data.durationNs.coerceAtLeast(1)).toFloat().coerceIn(0f,1f)}){Text(String.format(Locale.ROOT,"%.3f s",marker.timestampNs/1e9)+" · "+marker.label)}}
            }
            Text(stringResource(R.string.playback_hint),style=MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.position)+": "+String.format(Locale.ROOT,"%.2f s",position*data.durationNs/1e9))
            Slider(value=position,onValueChange={playing=false;position=it},enabled=data.durationNs>0)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Button(enabled=data.durationNs>0,onClick={if(position>=1f)position=0f;playing=!playing}){Text(stringResource(if(playing)R.string.pause else R.string.play))}
                OutlinedButton(onClick={playing=false;position=0f}){Text(stringResource(R.string.reset))}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(1,10,60).forEach{n->FilterChip(selected=speed==n,onClick={speed=n},label={Text(n.toString()+"×")})}}
            if(!data.complete)Text(stringResource(R.string.recoverable),color=MaterialTheme.colorScheme.tertiary)
            HistoricalWindowPanel(data,position)
            SensorFitPanel(data)
            data.streams.forEach{s->
                HorizontalDivider()
                Text((s.instrument?.let{stringResource(it.labelId())}?:s.name)+" · "+s.unit,style=MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.samples)+": "+s.count+(if(s.spectrum)" · "+stringResource(R.string.spectral_max) else ""))
                if(s.damaged)Text(stringResource(R.string.damaged),color=MaterialTheme.colorScheme.tertiary)
                s.stats?.let{st->Text(statsLabel(st))}
                if(s.buckets.isNotEmpty())TimelinePlot(s.buckets,data.durationNs,position)
            }
            OutlinedButton(onClick=close){Text(stringResource(R.string.close_analysis))}
        }
    }
}
@Composable private fun TimelinePlot(buckets:List<Timeline.Bucket>,duration:Long,position:Float){
    val lo=buckets.minOf{it.min};val hi=buckets.maxOf{it.max}
    val trace=MaterialTheme.colorScheme.primary
    val cursorColor=MaterialTheme.colorScheme.tertiary
    val description=stringResource(R.string.timeline_graph)
    Canvas(Modifier.fillMaxWidth().height(120.dp).semantics{contentDescription=description}){
        val range=(hi-lo).coerceAtLeast(.0001f)
        val time=duration.coerceAtLeast(1).toDouble()
        fun y(v:Float)=if(hi==lo)size.height/2 else size.height-(v-lo)/range*size.height
        buckets.forEach{b->
            val x=((b.startNs/time)*size.width).toFloat().coerceIn(0f,size.width)
            val end=((b.endNs/time)*size.width).toFloat().coerceIn(0f,size.width)
            drawLine(trace.copy(alpha=.65f),Offset(x,y(b.min)),Offset(x,y(b.max)),2f)
            drawLine(trace,Offset(x,y(b.mean.toFloat())),Offset(maxOf(x+1f,end).coerceAtMost(size.width),y(b.mean.toFloat())),2f)
        }
        val cursor=position.coerceIn(0f,1f)*size.width
        drawLine(cursorColor,Offset(cursor,0f),Offset(cursor,size.height),2f)
    }
}

internal fun Instrument.labelId():Int=when(this){
    Instrument.ACCELEROMETER -> R.string.instrument_accelerometer
    Instrument.GYROSCOPE -> R.string.instrument_gyroscope
    Instrument.MAGNETOMETER -> R.string.instrument_magnetometer
    Instrument.LIGHT -> R.string.instrument_light
    Instrument.PRESSURE -> R.string.instrument_pressure
    Instrument.VIBRATION -> R.string.instrument_vibration
    Instrument.AUDIO_LEVEL -> R.string.instrument_audio_level
    Instrument.AUDIO_SPECTRUM -> R.string.instrument_audio_spectrum
    Instrument.INCLINATION -> R.string.instrument_inclination
    Instrument.COMPASS -> R.string.instrument_compass
    Instrument.PROXIMITY -> R.string.instrument_proximity
    Instrument.ALTITUDE -> R.string.instrument_altitude
    Instrument.GPS -> R.string.instrument_gps
    Instrument.WIFI -> R.string.instrument_wifi
    Instrument.TEMPERATURE -> R.string.instrument_temperature
    Instrument.HUMIDITY -> R.string.instrument_humidity
    Instrument.COLOR -> R.string.instrument_color
    Instrument.BLE -> R.string.instrument_ble
}

@Composable private fun LanguagePanel(enabled:Boolean,selected:String,choose:(String)->Unit){
    var expanded by remember{mutableStateOf(false)}
    val choices=listOf("" to stringResource(R.string.system_language),"es" to "Español","en" to "English","fr" to "Français","it" to "Italiano","zh-CN" to "简体中文","ru" to "Русский","ja" to "日本語","ar" to "العربية")
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(16.dp)){
            Text(stringResource(R.string.language),style=MaterialTheme.typography.titleLarge)
            Box{
                OutlinedButton(enabled=enabled,onClick={expanded=true}){Text(choices.firstOrNull{it.first==selected}?.second?:choices.first().second)}
                DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
                    choices.forEach{(tag,label)->DropdownMenuItem(text={Text(label)},onClick={expanded=false;if(tag!=selected)choose(tag)})}
                }
            }
        }
    }
}

@Composable private fun HealthTile(label:String,value:String,modifier:Modifier=Modifier,icon:Int=R.drawable.ic_ux_hardware){
    Card(modifier,colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            IconTile(icon,if(icon==R.drawable.ic_ux_thermal)1 else 0)
            Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.secondary)
            Text(value,style=MaterialTheme.typography.titleMedium)
        }
    }
}
@Composable private fun statsLabel(s:SignalStatistics):String=
    stringResource(R.string.minimum)+" "+String.format(Locale.ROOT,"%.2f",s.min)+" · "+
    stringResource(R.string.maximum)+" "+String.format(Locale.ROOT,"%.2f",s.max)+" · "+
    stringResource(R.string.mean)+" "+String.format(Locale.ROOT,"%.2f",s.mean)+" · RMS "+String.format(Locale.ROOT,"%.2f",s.rms)
private fun thermalLabel(status:Int?):Int=when(status){
    0->R.string.thermal_normal;1->R.string.thermal_light;2->R.string.thermal_moderate
    3->R.string.thermal_severe;4->R.string.thermal_critical;5->R.string.thermal_emergency
    6->R.string.thermal_shutdown;else->R.string.unknown
}
private fun SessionState.labelId():Int=when(this){
    SessionState.IDLE->R.string.state_idle
    SessionState.PREPARING->R.string.state_preparing
    SessionState.RECORDING->R.string.state_recording
    SessionState.PAUSED->R.string.state_paused
    SessionState.STOPPING->R.string.state_stopping
    SessionState.SAVING->R.string.state_saving
    SessionState.COMPLETED->R.string.state_completed
    SessionState.ERROR->R.string.state_error
}
private fun DisplayFilter.labelId():Int=when(this){
    DisplayFilter.NONE->R.string.filter_none
    DisplayFilter.LOW_PASS->R.string.filter_low_pass
    DisplayFilter.MOVING_AVERAGE->R.string.filter_moving_average
}
private fun SampleQuality.labelId():Int=when(this){
    SampleQuality.HIGH->R.string.quality_high
    SampleQuality.MEDIUM->R.string.quality_medium
    SampleQuality.LOW->R.string.quality_low
    SampleQuality.UNRELIABLE->R.string.quality_unreliable
    SampleQuality.UNKNOWN->R.string.unknown
}

@Composable private fun PerformanceCard(perf:PerformanceSnapshot){
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(stringResource(R.string.performance),style=MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.cpu_one_core)+": "+(perf.cpuPercentOneCore?.let{String.format(Locale.ROOT,"%.1f %%",it)}?:"—"))
            Text(stringResource(R.string.java_heap)+": "+String.format(Locale.ROOT,"%.1f MiB",perf.javaHeapBytes/1048576.0))
            Text(stringResource(R.string.peak_heap)+": "+String.format(Locale.ROOT,"%.1f MiB",perf.peakJavaHeapBytes/1048576.0))
            Text(stringResource(R.string.battery_delta)+": "+(perf.batteryDeltaPoints?.let{String.format(Locale.ROOT,"%+d",it)}?:"—"))
            Text(stringResource(R.string.performance_hint),style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun ThemePanel(theme:String,setTheme:(String)->Unit){
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(16.dp)){
            Text(stringResource(R.string.appearance),style=MaterialTheme.typography.titleLarge)
            listOf("system" to R.string.theme_system,"light" to R.string.theme_light,"dark" to R.string.theme_dark).forEach{(key,id)->
                FilterChip(selected=theme==key,onClick={setTheme(key)},label={Text(stringResource(id))})
            }
        }
    }
}
@Composable private fun ComparisonCard(pair:Pair<com.pocketlab.android.data.SessionStore.SessionDetail,com.pocketlab.android.data.SessionStore.SessionDetail>,close:()->Unit){
    val (a,b)=pair
    var overlay by rememberSaveable(a.id,b.id){mutableStateOf(true)}
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.compare_sessions),style=MaterialTheme.typography.titleLarge)
            Text("A · "+a.title);Text("B · "+b.title)
            Text(stringResource(R.string.compare_hint),style=MaterialTheme.typography.bodySmall)
            FilterChip(selected=overlay,onClick={overlay=!overlay},label={Text(stringResource(if(overlay)R.string.ux_overlay_shared else R.string.ux_overlay_separate))})
            Text(stringResource(R.string.ux_overlay_warning),style=MaterialTheme.typography.bodySmall)
            val common=a.streams.filter{it.instrument!=null}.mapNotNull{left->b.streams.firstOrNull{it.instrument==left.instrument&&it.unit==left.unit}?.let{left to it}}
            if(common.isEmpty())Text(stringResource(R.string.no_common))
            common.forEach{(left,right)->
                HorizontalDivider()
                Text(stringResource(requireNotNull(left.instrument).labelId())+" · "+left.unit,style=MaterialTheme.typography.titleMedium)
                Text("A · "+stringResource(R.string.samples)+": "+left.count)
                left.stats?.let{Text(statsLabel(it))}
                Text("B · "+stringResource(R.string.samples)+": "+right.count)
                right.stats?.let{Text(statsLabel(it))}
                val meanDelta=left.stats?.let{l->right.stats?.let{r->r.mean-l.mean}}
                meanDelta?.takeIf{it.isFinite()}?.let{Text("Δ B − A · "+stringResource(R.string.mean)+": "+String.format(Locale.ROOT,"%.4g",it)+" "+left.unit)}
                // Ratio comparisons are restricted to quantities with an interpretable zero.
                if(left.instrument in setOf(Instrument.LIGHT,Instrument.PRESSURE,Instrument.HUMIDITY,Instrument.VIBRATION)){
                    val delta=left.stats?.let{l->right.stats?.let{r->HistoricalAnalysis.difference(l.mean,r.mean)}}
                    if(delta!=null){Text(delta.percent?.let{stringResource(R.string.ux_hist_relative)+": "+String.format(Locale.ROOT,"%+.2f %%",it)}?:stringResource(R.string.ux_hist_relative_zero));Text(stringResource(R.string.ux_hist_relative_limit),style=MaterialTheme.typography.bodySmall)}
                }
                if(left.damaged||right.damaged||!a.complete||!b.complete)Text(stringResource(R.string.recoverable),color=MaterialTheme.colorScheme.error)
                if(overlay&&left.buckets.isNotEmpty()&&right.buckets.isNotEmpty())OverlayPlot(left.buckets,right.buckets,maxOf(a.durationNs,b.durationNs))
                else {
                    if(left.buckets.isNotEmpty()){Text("A");TimelinePlot(left.buckets,a.durationNs,0f)}
                    if(right.buckets.isNotEmpty()){Text("B");TimelinePlot(right.buckets,b.durationNs,0f)}
                }
            }
            OutlinedButton(onClick=close){Text(stringResource(R.string.close_analysis))}
        }
    }
}

@Composable private fun OverlayPlot(a:List<Timeline.Bucket>,b:List<Timeline.Bucket>,duration:Long){
    val lo=minOf(a.minOf{it.min},b.minOf{it.min}).toDouble()
    val hi=maxOf(a.maxOf{it.max},b.maxOf{it.max}).toDouble()
    val first=MaterialTheme.colorScheme.primary;val second=MaterialTheme.colorScheme.tertiary
    val description=stringResource(R.string.overlay_hint)
    Text(description,style=MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){Text("A",color=first);Text("B",color=second);Text(String.format(Locale.ROOT,"%.3g … %.3g",lo,hi))}
    Canvas(Modifier.fillMaxWidth().height(160.dp).semantics{contentDescription=description}){
        val time=duration.coerceAtLeast(1).toDouble()
        fun y(v:Double)=if(hi==lo)size.height/2 else (size.height-(v-lo)/(hi-lo)*size.height).toFloat()
        listOf(a to first,b to second).forEach{(rows,color)->
            rows.forEach{bucket->
                val x=(bucket.startNs/time*size.width).toFloat().coerceIn(0f,size.width)
                val end=(bucket.endNs/time*size.width).toFloat().coerceIn(x,size.width)
                drawLine(color.copy(alpha=.55f),Offset(x,y(bucket.min.toDouble())),Offset(x,y(bucket.max.toDouble())),2f)
                drawLine(color,Offset(x,y(bucket.mean)),Offset(maxOf(x+1,end).coerceAtMost(size.width),y(bucket.mean)),2f)
            }
        }
    }
    Text(String.format(Locale.ROOT,"0 – %.2f s",duration/1e9))
}
