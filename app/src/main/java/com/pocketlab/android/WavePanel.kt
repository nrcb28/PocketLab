package com.pocketlab.android

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pocketlab.domain.*
import kotlinx.coroutines.*

@Composable internal fun WavePanel(enabled:Boolean){
    var shape by remember{mutableStateOf(WaveShape.SINE)}
    var frequency by remember{mutableIntStateOf(440)}
    var seconds by remember{mutableIntStateOf(2)}
    var running by remember{mutableStateOf(false)}
    var failed by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    val scope=rememberCoroutineScope()
    val owner=LocalLifecycleOwner.current
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)job?.cancel()}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);job?.cancel()}
    }
    LaunchedEffect(enabled){if(!enabled)job?.cancel()}
    Text(stringResource(R.string.wave_notice),style=MaterialTheme.typography.bodySmall)
    WaveShape.entries.forEach{item->
        FilterChip(selected=shape==item,enabled=enabled&&!running,onClick={shape=item},label={Text(stringResource(when(item){
            WaveShape.SINE->R.string.wave_sine
            WaveShape.SQUARE->R.string.wave_square
            WaveShape.TRIANGLE->R.string.wave_triangle
        }))})
    }
    Text("$frequency Hz")
    Slider(value=frequency.toFloat(),onValueChange={frequency=it.toInt()},valueRange=100f..2000f,enabled=enabled&&!running)
    Text("$seconds s")
    Slider(value=seconds.toFloat(),onValueChange={seconds=it.toInt()},valueRange=1f..5f,steps=3,enabled=enabled&&!running)
    Button(enabled=enabled&&!running,onClick={
        val selected=shape;val hz=frequency;val duration=seconds
        running=true;failed=false
        job=scope.launch{
            try{
                val pcm=withContext(Dispatchers.Default){WaveGenerator.samples(selected,hz,duration)}
                ensureActive()
                val track=AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(WaveGenerator.SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size*2).build()
                try{
                    check(track.state==AudioTrack.STATE_INITIALIZED)
                    check(track.write(pcm,0,pcm.size)==pcm.size)
                    ensureActive();track.play();delay(duration*1000L)
                }finally{runCatching{track.stop()};track.release()}
            }catch(e:CancellationException){throw e}
            catch(e:Exception){failed=true}
            finally{running=false}
        }
    }){Text(stringResource(R.string.tool_start))}
    if(running)OutlinedButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}
    if(failed)Text(stringResource(R.string.tool_invalid),color=MaterialTheme.colorScheme.error)
}
