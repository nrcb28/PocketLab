package com.pocketlab.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pocketlab.android.engine.RadioDiagnostics
import com.pocketlab.domain.RadioChannels
import com.pocketlab.domain.WifiStability
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

@Composable internal fun RadioPanel(enabled:Boolean){
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val scope=rememberCoroutineScope()
    var job by remember{mutableStateOf<Job?>(null)}
    var running by remember{mutableStateOf(false)}
    var link by remember{mutableStateOf<RadioDiagnostics.Link?>(null)}
    var linkLoaded by remember{mutableStateOf(false)}
    var wifi by remember{mutableStateOf<RadioDiagnostics.WifiSurvey?>(null)}
    var nearby by remember{mutableStateOf<List<RadioDiagnostics.Nearby>>(emptyList())}
    var bleLoaded by remember{mutableStateOf(false)}
    var paired by remember{mutableStateOf<List<RadioDiagnostics.Paired>>(emptyList())}
    var pairedLoaded by remember{mutableStateOf(false)}
    var problem by remember{mutableStateOf(false)}
    var pending by remember{mutableStateOf("")}
    var selectedAp by remember{mutableStateOf<RadioDiagnostics.AccessPoint?>(null)}
    var duration by remember{mutableIntStateOf(60)}
    var observations by remember{mutableStateOf<List<WifiStability.Observation>>(emptyList())}
    var stabilityFinished by remember{mutableStateOf(false)}
    var currentTimeMs by remember{mutableLongStateOf(SystemClock.elapsedRealtime())}
    LaunchedEffect(wifi){
        if(wifi!=null)while(isActive){currentTimeMs=SystemClock.elapsedRealtime();delay(5000)}
    }
    fun start(kind:String){
        if(!enabled||running)return
        problem=false;running=true
        job=scope.launch{
            try{
                when(kind){
                    "link"->{link=withContext(Dispatchers.IO){RadioDiagnostics.link(context)};linkLoaded=true}
                    "wifi"->{wifi=null;selectedAp=null;observations=emptyList();stabilityFinished=false;wifi=RadioDiagnostics.wifi(context)}
                    "stability"->{
                        val target=selectedAp?:return@launch
                        observations=emptyList();stabilityFinished=false
                        RadioDiagnostics.observeSelectedWifi(context,target.address,duration).collect{observations=observations+it}
                        stabilityFinished=true
                    }
                    "paired"->{paired=withContext(Dispatchers.IO){RadioDiagnostics.paired(context)};pairedLoaded=true}
                    "ble"->{
                        nearby=emptyList();bleLoaded=true
                        RadioDiagnostics.bluetooth(context).collect{device->
                            nearby=(nearby.filterNot{it.address==device.address}+device).sortedByDescending{it.rssi}.take(100)
                        }
                    }
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){problem=true}
            finally{running=false}
        }
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){result->
        val kind=pending;pending=""
        val required=when{
            kind=="paired"->if(Build.VERSION.SDK_INT>=31)listOf(Manifest.permission.BLUETOOTH_CONNECT)else emptyList()
            kind=="wifi"||kind=="stability"||Build.VERSION.SDK_INT<31->listOf(Manifest.permission.ACCESS_FINE_LOCATION)
            else->listOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT)
        }
        if(required.all{context.checkSelfPermission(it)==PackageManager.PERMISSION_GRANTED})start(kind)else problem=true
    }
    fun request(kind:String){
        val permissions=when{
            kind=="paired"->if(Build.VERSION.SDK_INT>=31)listOf(Manifest.permission.BLUETOOTH_CONNECT)else emptyList()
            kind=="wifi"||kind=="stability"||Build.VERSION.SDK_INT<31->listOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
            else->listOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT)
        }
        val required=permissions.filterNot{it==Manifest.permission.ACCESS_COARSE_LOCATION}
        if(required.all{context.checkSelfPermission(it)==PackageManager.PERMISSION_GRANTED})start(kind)
        else{pending=kind;permission.launch(permissions.toTypedArray())}
    }
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP){job?.cancel();pending=""}}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);job?.cancel()}
    }
    LaunchedEffect(enabled){if(!enabled)job?.cancel()}
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(stringResource(R.string.radio_privacy),style=MaterialTheme.typography.bodySmall)
        RadioSection(R.string.ux_radio_status,R.drawable.ic_ux_network)
        HelpCard(R.string.ux_network_link,true)
        Button(enabled=enabled&&!running,onClick={start("link")},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.network_status))}
        if(linkLoaded){
            val l=link
            if(l==null)Text(stringResource(R.string.no_results))
            else{
                Text(l.transports.joinToString(" / ").ifBlank{"—"}+" · "+(l.iface?:"—"))
                Text("IP: "+l.addresses.joinToString(", "))
                Text("Gateway: "+l.gateways.joinToString(", "))
                Text("DNS: "+l.dns.joinToString(", "))
                Text("MTU: "+(l.mtu?:"—"))
                Text("↓ "+(l.rxKbps?:"—")+" kbps · ↑ "+(l.txKbps?:"—")+" kbps")
                Text(stringResource(if(l.validated)R.string.link_validated else R.string.link_not_validated))
                Text(stringResource(R.string.link_estimate),style=MaterialTheme.typography.bodySmall)
            }
        }
        HorizontalDivider()
        RadioSection(R.string.ux_radio_wifi,R.drawable.ic_ux_measure)
        HelpCard(R.string.ux_network_wifi,true)
        Button(enabled=enabled&&!running,onClick={request("wifi")},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.wifi_survey))}
        wifi?.let{s->
            if(!s.enabled)Text(stringResource(R.string.radio_unavailable))
            else{
                Text(stringResource(R.string.wifi_cache),style=MaterialTheme.typography.bodySmall)
                Text(stringResource(if(s.refreshAccepted)R.string.scan_requested else R.string.scan_cached))
                if(s.points.isEmpty())Text(stringResource(R.string.no_results))
                s.points.forEach{ap->
                    HorizontalDivider()
                    Text(ap.name.ifBlank{"—"},style=MaterialTheme.typography.titleSmall)
                    Text(ap.address+" · "+ap.rssi+" dBm")
                    Text(ap.mhz.toString()+" MHz · CH "+(RadioChannels.channel(ap.mhz)?:"—")+" · "+stringResource(R.string.scan_age)+": "+(ap.ageSeconds+((currentTimeMs-s.observedAtMs).coerceAtLeast(0))/1000)+" s")
                    Text(ap.security,style=MaterialTheme.typography.bodySmall)
                    OutlinedButton(enabled=enabled&&!running&&ap.address.isNotBlank(),onClick={selectedAp=ap;observations=emptyList();stabilityFinished=false}){Text(stringResource(R.string.select_network))}
                }
            }
        }
        HorizontalDivider()
        selectedAp?.let{ap->
            Card(Modifier.fillMaxWidth()){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(stringResource(R.string.wifi_stability),style=MaterialTheme.typography.titleLarge)
                    Text(ap.name.ifBlank{"—"}+" · "+ap.address)
                    HelpCard(R.string.ux_network_stability,true)
                    Text(stringResource(R.string.stability_notice),style=MaterialTheme.typography.bodySmall)
                    val survey=wifi
                    val points=survey?.points.orEmpty()
                    val additionalAge=survey?.let{((currentTimeMs-it.observedAtMs).coerceAtLeast(0))/1000}?:0
                    fun neighbor(p:RadioDiagnostics.AccessPoint)=WifiStability.Neighbor(p.address,p.mhz,p.rssi,p.ageSeconds+additionalAge)
                    val crowd=WifiStability.crowding(neighbor(ap),points.map{neighbor(it)})
                    if(crowd==null)Text(stringResource(R.string.stale_survey))
                    else{
                        Text(stringResource(R.string.cochannel)+": "+crowd.coChannel)
                        if(ap.mhz in 2412..2484)Text(stringResource(R.string.adjacent_channel)+": "+crowd.nearby24GHz)
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        listOf(30,60,120).forEach{seconds->FilterChip(selected=duration==seconds,enabled=!running,onClick={duration=seconds;observations=emptyList();stabilityFinished=false},label={Text("$seconds s")})}
                    }
                    Button(enabled=enabled&&!running,onClick={request("stability")},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.start_stability))}
                    if(observations.isNotEmpty()){
                        val summary=WifiStability.summarize(observations)
                        Text(stringResource(if(stabilityFinished)R.string.report_complete else R.string.samples)+": "+summary.observations)
                        Text(stringResource(R.string.associated_selected)+": "+summary.selected+"/"+summary.observations)
                        Text(stringResource(R.string.associated_other)+": "+summary.other)
                        Text(stringResource(R.string.disconnected_samples)+": "+summary.disconnected)
                        Text(stringResource(R.string.unknown)+": "+summary.unknown)
                        summary.meanRssi?.let{Text("RSSI "+stringResource(R.string.mean)+": "+String.format(Locale.ROOT,"%.1f dBm",it))}
                        if(summary.minRssi!=null)Text("RSSI "+summary.minRssi+" … "+summary.maxRssi+" dBm")
                        if(summary.minLinkMbps!=null)Text(stringResource(R.string.link_rate)+": "+summary.minLinkMbps+" … "+summary.maxLinkMbps+" Mbps")
                        if(!running){
                            val report=org.json.JSONObject().put("schemaVersion",1).put("mode","passive_wifi_observations").put("complete",stabilityFinished).put("plannedSeconds",duration).put("sampleCount",summary.observations).put("selected",summary.selected).put("other",summary.other).put("disconnected",summary.disconnected).put("unknown",summary.unknown).put("meanRssiDbm",summary.meanRssi?:org.json.JSONObject.NULL).put("minRssiDbm",summary.minRssi?:org.json.JSONObject.NULL).put("maxRssiDbm",summary.maxRssi?:org.json.JSONObject.NULL).put("minNegotiatedMbps",summary.minLinkMbps?:org.json.JSONObject.NULL).put("maxNegotiatedMbps",summary.maxLinkMbps?:org.json.JSONObject.NULL).put("observations",org.json.JSONArray(observations.map{org.json.JSONObject().put("association",it.association.name).put("rssiDbm",it.rssi?:org.json.JSONObject.NULL).put("negotiatedMbps",it.linkMbps?:org.json.JSONObject.NULL)})).toString(2)
                            Text(stringResource(R.string.network_export_hint),style=MaterialTheme.typography.bodySmall)
                            TextExport("pocketlab-wifi-report.json","application/json",report,enabled)
                            NetworkPdfExport(listOf("PocketLab · "+stringResource(R.string.wifi_stability),stringResource(R.string.network_export_hint),stringResource(if(stabilityFinished)R.string.report_complete else R.string.incomplete),stringResource(R.string.planned_duration_short)+": "+duration+" s",stringResource(R.string.samples)+": "+summary.observations,stringResource(R.string.associated_selected)+": "+summary.selected,stringResource(R.string.associated_other)+": "+summary.other,stringResource(R.string.disconnected_samples)+": "+summary.disconnected,stringResource(R.string.unknown)+": "+summary.unknown,"RSSI: "+(summary.meanRssi?.let{String.format(Locale.ROOT,"%.2f dBm",it)}?:"—"),stringResource(R.string.link_rate)+": "+(summary.minLinkMbps?:"—")+" … "+(summary.maxLinkMbps?:"—")+" Mbps"),enabled)
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        RadioSection(R.string.ux_radio_lab,R.drawable.ic_ux_tools)
        HelpCard(R.string.ux_network_sim,true)
        ResiliencePanel(enabled&&!running)
        HealthProbePanel(enabled&&!running)
        HorizontalDivider()
        RadioSection(R.string.ux_radio_ble,R.drawable.ic_ux_ble)
        HelpCard(R.string.ux_network_ble,true)
        Button(enabled=enabled&&!running,onClick={request("paired")},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.paired_devices))}
        if(pairedLoaded){
            if(paired.isEmpty())Text(stringResource(R.string.no_results))
            paired.forEach{device->
                Text(device.name.ifBlank{"—"},style=MaterialTheme.typography.titleSmall)
                Text(device.address+" · "+when(device.type){1->"Classic";2->"LE";3->"Classic + LE";else->"—"})
            }
        }
        Button(enabled=enabled&&!running,onClick={request("ble")},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.ble_survey))}
        if(bleLoaded){
            Text(stringResource(R.string.ble_scope),style=MaterialTheme.typography.bodySmall)
            if(nearby.isEmpty()&&!running)Text(stringResource(R.string.no_results))
            nearby.forEach{device->
                HorizontalDivider()
                Text(device.name.ifBlank{"—"},style=MaterialTheme.typography.titleSmall)
                Text(device.address+" · "+device.rssi+" dBm")
                Text(stringResource(if(device.connectable)R.string.ble_connectable else R.string.ble_not_connectable))
                device.services.forEach{Text(it.toString(),style=MaterialTheme.typography.bodySmall)}
            }
        }
        if(running){LinearProgressIndicator(Modifier.fillMaxWidth());OutlinedButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}}
        if(problem)Text(stringResource(R.string.radio_unavailable),color=MaterialTheme.colorScheme.error)
    }
}

@Composable private fun RadioSection(title:Int,icon:Int){
    OutlinedCard(Modifier.fillMaxWidth(),colors=CardDefaults.outlinedCardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            IconTile(icon)
            Text(stringResource(title),style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
        }
    }
}
