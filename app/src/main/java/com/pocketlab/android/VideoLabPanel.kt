package com.pocketlab.android
import android.media.MediaMetadataRetriever
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import java.util.Locale

@Composable internal fun VideoLabPanel(enabled:Boolean){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val owner=LocalLifecycleOwner.current
    var frames by remember{mutableStateOf<List<OpticalSeries.Frame>>(emptyList())}
    var index by remember{mutableIntStateOf(0)}
    var threshold by remember{mutableIntStateOf(200)}
    var dark by remember{mutableStateOf(false)}
    var running by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var scale by remember{mutableStateOf("")}
    var motion by remember{mutableStateOf<OpticalSeries.Motion?>(null)}
    var flicker by remember{mutableStateOf<OpticalSeries.Flicker?>(null)}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)job?.cancel()}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);job?.cancel()}
    }
    LaunchedEffect(frames,threshold,dark){
        motion=null
        if(frames.isNotEmpty()){
            delay(150)
            motion=withContext(Dispatchers.Default){OpticalSeries.track(frames,threshold,dark)}
        }
    }
    LaunchedEffect(frames){
        flicker=null
        if(frames.isNotEmpty())flicker=withContext(Dispatchers.Default){OpticalSeries.flicker(frames)}
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null&&enabled&&!running){
            frames=emptyList();index=0;running=true;error=false
            job=scope.launch{
                try{
                    frames=withContext(Dispatchers.IO){
                        val reader=MediaMetadataRetriever()
                        try{
                            reader.setDataSource(context,uri)
                            val count=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull()?:error("Missing frame count")
                            val duration=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:error("Missing duration")
                            val w=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()?:0
                            val h=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()?:0
                            require(count in 2..100000&&duration in 1..600000&&w in 1..4096&&h in 1..4096&&w.toLong()*h<=12_000_000)
                            val limit=minOf(count,120)
                            val output=ArrayList<OpticalSeries.Frame>(limit)
                            for(i in 0 until limit){
                                ensureActive()
                                val bmp=reader.getFrameAtIndex(i)?:error("Frame unavailable")
                                try{
                                    val ratio=minOf(1.0,160.0/maxOf(bmp.width,bmp.height))
                                    val small=Bitmap.createScaledBitmap(bmp,(bmp.width*ratio).toInt().coerceAtLeast(1),(bmp.height*ratio).toInt().coerceAtLeast(1),true)
                                    try{
                                        val px=IntArray(small.width*small.height);small.getPixels(px,0,small.width,0,0,small.width,small.height)
                                        val ns=(i.toDouble()*duration*1_000_000/count).toLong()
                                        output.add(OpticalSeries.Frame(ns,small.width,small.height,IntArray(px.size){ImageAnalysis.gray(px[it])}))
                                    }finally{if(small!==bmp)small.recycle()}
                                }finally{bmp.recycle()}
                            }
                            require(output.zipWithNext().all{(a,b)->b.timeNs>a.timeNs&&a.width==b.width&&a.height==b.height})
                            output
                        }finally{reader.release()}
                    }
                }catch(e:CancellationException){throw e}catch(e:Exception){error=true}
                finally{running=false}
            }
        }
    }
    LaunchedEffect(enabled){if(!enabled)job?.cancel()}
    Text(stringResource(R.string.video_lab_hint),style=MaterialTheme.typography.bodySmall)
    Button(enabled=enabled&&!running,onClick={picker.launch("video/*")}){Text(stringResource(R.string.video_import))}
    if(running){LinearProgressIndicator(Modifier.fillMaxWidth());OutlinedButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}}
    if(frames.isNotEmpty()){
        val frame=frames[index.coerceIn(0,frames.lastIndex)]
        val bitmap=remember(frame){Bitmap.createBitmap(IntArray(frame.gray.size){val v=frame.gray[it];(0xff shl 24) or (v shl 16) or (v shl 8) or v},frame.width,frame.height,Bitmap.Config.ARGB_8888)}
        val trackResult=motion
        val lightResult=flicker
        val trace=MaterialTheme.colorScheme.tertiary
        Box(Modifier.fillMaxWidth().aspectRatio(frame.width.toFloat()/frame.height)){
            Image(remember(bitmap){bitmap.asImageBitmap()},contentDescription=stringResource(R.string.video_lab),modifier=Modifier.matchParentSize())
            Canvas(Modifier.matchParentSize()){
                fun pos(p:OpticalSeries.Point)=Offset(((p.x+.5)/frame.width*size.width).toFloat(),((p.y+.5)/frame.height*size.height).toFloat())
                val indices=frames.withIndex().associate{it.value.timeNs to it.index}
                trackResult?.points.orEmpty().filter{it.timeNs<=frame.timeNs}.zipWithNext().forEach{(a,b)->if((indices[b.timeNs]?:-2)-(indices[a.timeNs]?:-1)==1)drawLine(trace,pos(a),pos(b),2f)}
                trackResult?.points?.firstOrNull{it.timeNs==frame.timeNs}?.let{drawCircle(trace,5f,pos(it))}
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedButton(enabled=index>0,onClick={index--}){Text("−1")}
            Text("${index+1}/${frames.size}")
            OutlinedButton(enabled=index<frames.lastIndex,onClick={index++}){Text("+1")}
        }
        if(frames.size>1)Slider(index.toFloat(),{index=it.toInt().coerceIn(0,frames.lastIndex)},valueRange=0f..frames.lastIndex.toFloat())
        Text(stringResource(R.string.region_threshold)+": "+threshold)
        Slider(threshold.toFloat(),{threshold=it.toInt().coerceIn(1,254)},valueRange=1f..254f)
        FilterChip(selected=dark,onClick={dark=!dark},label={Text(stringResource(if(dark)R.string.image_dark else R.string.image_bright))})
        fun fmt(v:Double?)=v?.let{String.format(Locale.ROOT,"%.3f",it)}?:"—"
        val lines=mutableListOf(stringResource(R.string.video_lab),stringResource(R.string.video_lab_hint),"n = "+frames.size,"n tracked = "+(trackResult?.points?.size?:"—"),"n missing = "+(trackResult?.missing?:"—"),"Σd = "+fmt(trackResult?.distancePx)+" px","v = "+fmt(trackResult?.meanSpeedPxPerSecond)+" px/s")
        OutlinedTextField(scale,{scale=it.take(24)},singleLine=true,label={Text("mm/px")})
        val mm=scale.replace(',','.').toDoubleOrNull()?.takeIf{it.isFinite()&&it>0}
        if(mm!=null)lines.add("v = "+fmt(trackResult?.meanSpeedPxPerSecond?.times(mm)?.takeIf{it.isFinite()})+" mm/s")
        lines.add(stringResource(R.string.flicker_hint))
        lines.add("Modulation: "+fmt(lightResult?.modulationPercent)+" %")
        lines.add("f sample ≈ "+fmt(lightResult?.sampleRateHz)+" Hz")
        lines.add("f apparent ≈ "+fmt(lightResult?.frequencyHz)+" Hz")
        lines.drop(2).forEach{Text(it)}
        NetworkPdfExport(lines,enabled&&trackResult!=null&&lightResult!=null,"pocketlab-video-report.pdf")
        if(trackResult!=null){
            val csv=remember(frames,trackResult,mm){
                val byTime=trackResult.points.associateBy{it.timeNs}
                buildString{
                    append("frame_index,estimated_timestamp_ns,mean_gray,tracked,x_px,y_px,x_mm,y_mm\n")
                    frames.forEachIndexed{i,fr->
                        val pt=byTime[fr.timeNs]
                        append(i).append(',').append(fr.timeNs).append(',').append(fr.gray.average()).append(',').append(pt!=null).append(',')
                        append(pt?.x?:"").append(',').append(pt?.y?:"").append(',')
                        append(pt?.x?.let{x->mm?.let{x*it}?.takeIf{it.isFinite()}}?:"").append(',')
                        append(pt?.y?.let{y->mm?.let{y*it}?.takeIf{it.isFinite()}}?:"").append('\n')
                    }
                }
            }
            TextExport("pocketlab-video-series.csv","text/csv",csv,enabled)
        }
        OutlinedButton(onClick={frames=emptyList();index=0}){Text(stringResource(R.string.tool_reset))}
    }
    if(error)Text(stringResource(R.string.tool_invalid),color=MaterialTheme.colorScheme.error)
}
