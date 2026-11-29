package com.pocketlab.android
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
import com.pocketlab.android.engine.HealthProbe
import com.pocketlab.domain.PrivateProbeAddress
import kotlinx.coroutines.*

@Composable internal fun HealthProbePanel(enabled:Boolean){
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val scope=rememberCoroutineScope()
    var ip by remember{mutableStateOf("")}
    var confirmed by remember{mutableStateOf(false)}
    var running by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var result by remember{mutableStateOf<HealthProbe.Result?>(null)}
    var failed by remember{mutableStateOf(false)}
    var baseline by remember{mutableStateOf<HealthProbe.Result?>(null)}
    var history by remember{mutableStateOf<List<HealthProbe.Result>>(emptyList())}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)job?.cancel()}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);job?.cancel()}
    }
    LaunchedEffect(enabled){if(!enabled)job?.cancel()}
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.health_probe),style=MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.health_probe_notice),style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(ip,{ip=it.take(15);confirmed=false;result=null;failed=false;baseline=null;history=emptyList()},enabled=enabled&&!running,
                singleLine=true,label={Text(stringResource(R.string.private_ip))},modifier=Modifier.fillMaxWidth())
            Row{
                Checkbox(checked=confirmed,onCheckedChange={confirmed=it},enabled=enabled&&!running)
                Text(stringResource(R.string.own_service))
            }
            Button(enabled=enabled&&!running&&confirmed&&PrivateProbeAddress.valid(ip),onClick={
                running=true;failed=false;result=null
                val target=ip
                job=scope.launch{
                    try{val measured=HealthProbe.check(context,target);result=measured;history=(history+measured).takeLast(20)}
                    catch(e:CancellationException){throw e}
                    catch(e:Exception){failed=true}
                    finally{running=false;confirmed=false}
                }
            }){Text(stringResource(R.string.health_probe_run))}
            if(running)OutlinedButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}
            result?.let{r->
                Text("HTTP "+r.status+" · "+r.elapsedMs+" ms")
                r.certificate?.let{c->
                    Text(stringResource(R.string.tls_certificate),style=MaterialTheme.typography.titleMedium)
                    val fmt=java.text.SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'",java.util.Locale.ROOT).apply{timeZone=java.util.TimeZone.getTimeZone("UTC")}
                    Text(stringResource(R.string.tls_subject)+": "+c.subject)
                    Text(stringResource(R.string.tls_issuer)+": "+c.issuer)
                    Text(fmt.format(java.util.Date(c.notBefore))+" — "+fmt.format(java.util.Date(c.notAfter)))
                    Text(c.cipher);Text("SHA-256: "+c.sha256)
                }
            }
            result?.let{current->
                OutlinedButton(enabled=!running,onClick={baseline=current}){Text(stringResource(R.string.save_baseline))}
                baseline?.let{before->
                    val delta=current.elapsedMs-before.elapsedMs
                    val certMatch=if(before.certificate!=null&&current.certificate!=null)(before.certificate.sha256==current.certificate.sha256).toString()else "—"
                    val lines=listOf(stringResource(R.string.compare_health),stringResource(R.string.health_probe_notice),"HTTP: "+before.status+" → "+current.status,"Δ: "+delta+" ms","SHA-256 match: "+certMatch)
                    lines.drop(2).forEach{Text(it)}
                    NetworkPdfExport(lines,enabled&&!running,"pocketlab-health-comparison.pdf")
                    OutlinedButton(onClick={baseline=null}){Text(stringResource(R.string.tool_reset))}
                }
            }
            if(history.isNotEmpty()){
                Text(stringResource(R.string.probe_history),style=MaterialTheme.typography.titleMedium)
                val data=history.map{it.elapsedMs}
                Text("n = "+data.size+" · min = "+data.minOrNull()+" ms · max = "+data.maxOrNull()+" ms")
                Text(stringResource(R.string.mean)+": "+String.format(java.util.Locale.ROOT,"%.1f ms",data.average()))
                history.takeLast(5).forEachIndexed{i,sample->Text("HTTP "+sample.status+" · "+sample.elapsedMs+" ms")}
                Text(stringResource(R.string.probe_history_hint),style=MaterialTheme.typography.bodySmall)
                TextExport("pocketlab-https-history.csv","text/csv",buildString{append("observation,http_status,elapsed_ms\n");history.forEachIndexed{i,sample->append(i+1).append(',').append(sample.status).append(',').append(sample.elapsedMs).append('\n')}},enabled&&!running)
                OutlinedButton(enabled=!running,onClick={history=emptyList();baseline=null;result=null}){Text(stringResource(R.string.tool_reset))}
            }
            if(failed)Text(stringResource(R.string.health_probe_error),color=MaterialTheme.colorScheme.error)
        }
    }
}
