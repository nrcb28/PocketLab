package com.pocketlab.android

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pocketlab.domain.ResilienceSimulation
import kotlinx.coroutines.*

@Composable internal fun ResiliencePanel(enabled:Boolean){
    var input by remember{mutableStateOf("60")}
    var recovery by remember{mutableIntStateOf(5)}
    var snapshot by remember{mutableStateOf<ResilienceSimulation.Snapshot?>(null)}
    var running by remember{mutableStateOf(false)}
    var scenario by remember{mutableStateOf(ResilienceSimulation.Scenario.OUTAGE)}
    var activeModel by remember{mutableStateOf<ResilienceSimulation?>(null)}
    var startMs by remember{mutableLongStateOf(0L)}
    var cancelled by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    val scope=rememberCoroutineScope()
    val owner=LocalLifecycleOwner.current
    val seconds=input.toIntOrNull()?.takeIf{it in 1..300}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)job?.cancel()}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);job?.cancel()}
    }
    LaunchedEffect(enabled){if(!enabled)job?.cancel()}
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.resilience_title),style=MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.resilience_notice),style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(input,{input=it.filter{c->c in '0'..'9'}.take(3);snapshot=null;cancelled=false},
                enabled=enabled&&!running,singleLine=true,isError=seconds==null,
                label={Text(stringResource(R.string.resilience_duration))},modifier=Modifier.fillMaxWidth())
            Text(stringResource(R.string.resilience_recovery)+": "+recovery+" s")
            Slider(recovery.toFloat(),{recovery=it.toInt();snapshot=null;cancelled=false},valueRange=1f..30f,enabled=enabled&&!running)
            ResilienceSimulation.Scenario.entries.forEach{mode->
                FilterChip(selected=scenario==mode,enabled=enabled&&!running,onClick={scenario=mode;snapshot=null;cancelled=false},label={Text(stringResource(when(mode){ResilienceSimulation.Scenario.OUTAGE->R.string.scenario_outage;ResilienceSimulation.Scenario.DEGRADED->R.string.scenario_degraded;ResilienceSimulation.Scenario.DATA_FAULT->R.string.scenario_data}))})
            }
            Button(enabled=enabled&&!running&&seconds!=null,onClick={
                val simulation=ResilienceSimulation(requireNotNull(seconds),scenario,recovery)
                activeModel=simulation;startMs=SystemClock.elapsedRealtime()
                running=true;cancelled=false;snapshot=simulation.snapshot(0)
                job=scope.launch{
                    try{
                        val start=startMs
                        while(isActive){
                            val s=simulation.snapshot(((SystemClock.elapsedRealtime()-start)/1000).toInt())
                            snapshot=s
                            if(s.phase==ResilienceSimulation.Phase.COMPLETE)break
                            delay(250)
                        }
                    }catch(e:CancellationException){cancelled=true;throw e}
                    finally{running=false}
                }
            }){Text(stringResource(R.string.resilience_start))}
            snapshot?.let{s->
                Text(stringResource(when(s.phase){
                    ResilienceSimulation.Phase.BASELINE->R.string.resilience_baseline
                    ResilienceSimulation.Phase.CONGESTION->R.string.resilience_congestion
                    ResilienceSimulation.Phase.RECOVERY->R.string.resilience_recovery
                    ResilienceSimulation.Phase.COMPLETE->R.string.report_complete
                }),style=MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(progress={s.elapsedSeconds.toFloat()/s.totalSeconds},modifier=Modifier.fillMaxWidth())
                Text("${s.elapsedSeconds} / ${s.totalSeconds} s")
                Text(stringResource(if(s.degraded)R.string.scenario_degraded else if(s.serviceAvailable)R.string.resilience_available else R.string.resilience_unavailable))
                Text(stringResource(R.string.virtual_unavailable_time)+": "+s.unavailableSeconds+" s")
                Text(stringResource(R.string.scenario_degraded)+": "+s.degradedSeconds+" s")
                s.fixtureIntact?.let{intact->
                    Text(stringResource(if(intact)R.string.resilience_integrity_ok else R.string.resilience_integrity_fail))
                    Text(stringResource(R.string.resilience_limit),style=MaterialTheme.typography.bodySmall)
                    if(!running&&!cancelled)NetworkPdfExport(listOf(stringResource(R.string.resilience_title),stringResource(R.string.resilience_limit),"Scenario: "+scenario.name,"Elapsed: "+s.elapsedSeconds+" s","Virtual downtime: "+s.unavailableSeconds+" s","Virtual degraded: "+s.degradedSeconds+" s","Stopped early: "+s.stoppedEarly,"Local SHA-256 intact: "+intact),enabled,"pocketlab-virtual-resilience.pdf")
                }
            }
            if(running){
                Button(enabled=snapshot?.phase in listOf(ResilienceSimulation.Phase.BASELINE,ResilienceSimulation.Phase.CONGESTION),onClick={
                    val elapsed=((SystemClock.elapsedRealtime()-startMs)/1000).toInt()
                    activeModel?.let{it.stopFault(elapsed);snapshot=it.snapshot(elapsed)}
                },colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error,contentColor=MaterialTheme.colorScheme.onError)){Text(stringResource(R.string.stop_fault))}
                OutlinedButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}
            }
            if(cancelled)Text(stringResource(R.string.resilience_cancelled))
        }
    }
}
