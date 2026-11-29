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
    var snapshot by remember{mutableStateOf<ResilienceSimulation.Snapshot?>(null)}
    var running by remember{mutableStateOf(false)}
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
            Button(enabled=enabled&&!running&&seconds!=null,onClick={
                val simulation=ResilienceSimulation(requireNotNull(seconds))
                running=true;cancelled=false;snapshot=simulation.snapshot(0)
                job=scope.launch{
                    try{
                        val start=SystemClock.elapsedRealtime()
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
                Text(stringResource(if(s.serviceAvailable)R.string.resilience_available else R.string.resilience_unavailable))
                s.fixtureIntact?.let{intact->
                    Text(stringResource(if(intact)R.string.resilience_integrity_ok else R.string.resilience_integrity_fail))
                    Text(stringResource(R.string.resilience_limit),style=MaterialTheme.typography.bodySmall)
                }
            }
            if(running)OutlinedButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}
            if(cancelled)Text(stringResource(R.string.resilience_cancelled))
        }
    }
}
