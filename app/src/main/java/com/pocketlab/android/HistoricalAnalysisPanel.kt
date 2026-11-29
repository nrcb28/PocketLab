package com.pocketlab.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.android.data.SessionStore
import com.pocketlab.domain.*
import java.util.Locale

@Composable internal fun HistoricalWindowPanel(data:SessionStore.SessionDetail,position:Float){
    var start by rememberSaveable(data.id){mutableFloatStateOf(0f)}
    var end by rememberSaveable(data.id){mutableFloatStateOf(1f)}
    var expanded by rememberSaveable(data.id){mutableStateOf(false)}
    val window=remember(data.durationNs,start,end){HistoricalAnalysis.window(data.durationNs,start,end)}
    fun sec(ns:Long)=String.format(Locale.ROOT,"%.2f s",ns/1e9)
    fun fmt(value:Double)=String.format(Locale.ROOT,"%.5g",value)
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            TextButton(onClick={expanded=!expanded}){Text(stringResource(R.string.ux_hist_window)+(if(expanded)" −" else " +"))}
            if(expanded){
                Text(stringResource(R.string.ux_hist_window_desc),style=MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.ux_hist_start)+": "+sec(window.startNs))
                Slider(start,{start=it.coerceAtMost(end)},enabled=data.durationNs>0)
                Text(stringResource(R.string.ux_hist_end)+": "+sec(window.endNs))
                Slider(end,{end=it.coerceAtLeast(start)},enabled=data.durationNs>0)
                OutlinedButton(onClick={start=0f;end=1f}){Text(stringResource(R.string.reset))}
                data.streams.forEach{s->
                    HorizontalDivider()
                    Text((s.instrument?.let{stringResource(it.labelId())}?:s.name)+" · "+s.unit,style=MaterialTheme.typography.titleMedium)
                    val summary=remember(s.buckets,window){HistoricalAnalysis.summarize(HistoricalAnalysis.inside(s.buckets,window))}
                    if(summary==null)Text(stringResource(R.string.ux_hist_window_empty))
                    else{
                        Text(stringResource(R.string.samples)+": "+summary.count+" · "+stringResource(R.string.ux_hist_bucket_count)+": "+summary.bucketCount)
                        Text(stringResource(R.string.minimum)+" "+fmt(summary.min.toDouble())+" · "+stringResource(R.string.maximum)+" "+fmt(summary.max.toDouble())+" · "+stringResource(R.string.mean)+" "+fmt(summary.mean))
                    }
                    if(s.damaged||!data.complete)Text(stringResource(R.string.recoverable),color=MaterialTheme.colorScheme.tertiary)
                    Text(stringResource(R.string.ux_hist_bucket),style=MaterialTheme.typography.titleSmall)
                    val at=HistoricalAnalysis.at(s.buckets,(data.durationNs.toDouble()*position.coerceIn(0f,1f)).toLong())
                    if(at==null)Text(stringResource(R.string.ux_hist_gap),style=MaterialTheme.typography.bodySmall)
                    else Text(sec(at.startNs)+" – "+sec(at.endNs)+" · "+stringResource(R.string.mean)+" "+fmt(at.mean)+" "+s.unit+" · n="+at.count)
                }
                Text(stringResource(R.string.ux_hist_cursor_hint),style=MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable internal fun BuildInfoPanel(){
    val context=androidx.compose.ui.platform.LocalContext.current
    val info=remember(context){runCatching{context.packageManager.getPackageInfo(context.packageName,0)}.getOrNull()}
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(stringResource(R.string.ux_release_info),style=MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ux_release_version)+": "+(info?.versionName?:"—"))
            Text(stringResource(if(BuildConfig.LOCAL_AI_INCLUDED)R.string.ux_release_full else R.string.ux_release_core))
            Text("Android "+android.os.Build.VERSION.RELEASE+" · API "+android.os.Build.VERSION.SDK_INT,style=MaterialTheme.typography.bodySmall)
        }
    }
}
