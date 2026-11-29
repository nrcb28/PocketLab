package com.pocketlab.android
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.ImageAnalysis
import kotlinx.coroutines.*
import java.util.Locale

private data class PreviewPixels(val w:Int,val h:Int,val values:IntArray)
private fun pixels(bitmap:Bitmap):PreviewPixels{
    val ratio=minOf(1.0,512.0/maxOf(bitmap.width,bitmap.height))
    val scaled=Bitmap.createScaledBitmap(bitmap,(bitmap.width*ratio).toInt().coerceAtLeast(1),(bitmap.height*ratio).toInt().coerceAtLeast(1),true)
    try{
        val out=IntArray(scaled.width*scaled.height)
        scaled.getPixels(out,0,scaled.width,0,0,scaled.width,scaled.height)
        return PreviewPixels(scaled.width,scaled.height,out)
    }finally{if(scaled!==bitmap)scaled.recycle()}
}
private fun grayBitmap(values:IntArray,w:Int,h:Int):Bitmap{
    val colors=IntArray(values.size){val v=values[it].coerceIn(0,255);(0xff shl 24) or (v shl 16) or (v shl 8) or v}
    return Bitmap.createBitmap(colors,w,h,Bitmap.Config.ARGB_8888)
}
@Composable internal fun CameraInspectionPanel(enabled:Boolean){
    val context=LocalContext.current
    var a by remember{mutableStateOf<Bitmap?>(null)}
    var b by remember{mutableStateOf<Bitmap?>(null)}
    var mode by rememberSaveable{mutableIntStateOf(0)}
    var threshold by remember{mutableIntStateOf(128)}
    var dark by remember{mutableStateOf(false)}
    var minArea by remember{mutableIntStateOf(8)}
    var zoom by remember{mutableIntStateOf(1)}
    var showEdges by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf(false)}
    var pa by remember{mutableStateOf<PreviewPixels?>(null)}
    var pb by remember{mutableStateOf<PreviewPixels?>(null)}
    var edges by remember{mutableStateOf<ImageAnalysis.Edges?>(null)}
    var edgeImage by remember{mutableStateOf<Bitmap?>(null)}
    var count by remember{mutableStateOf<ImageAnalysis.Components?>(null)}
    var difference by remember{mutableStateOf<ImageAnalysis.Difference?>(null)}
    var diffImage by remember{mutableStateOf<Bitmap?>(null)}
    var compared by remember{mutableStateOf(false)}
    val capture=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap->
        if(bitmap!=null){if(mode==0){a=bitmap;pa=null;edges=null;edgeImage=null;count=null}else{b=bitmap;pb=null};difference=null;diffImage=null;compared=false;error=false}
    }
    fun launch(){try{capture.launch(null)}catch(e:Exception){error=true}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted&&enabled)launch()else error=true}
    fun request(next:Int){mode=next;error=false;if(context.checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)launch()else permission.launch(Manifest.permission.CAMERA)}
    LaunchedEffect(a){
        val image=a
        pa=null;edges=null;edgeImage=null;count=null
        if(image!=null)try{
            val result=withContext(Dispatchers.Default){
                val p=pixels(image)
                val e=if(p.w>=3&&p.h>=3)ImageAnalysis.edges(p.values,p.w,p.h)else null
                Triple(p,e,e?.let{grayBitmap(it.magnitude,p.w,p.h)})
            }
            pa=result.first;edges=result.second;edgeImage=result.third
        }catch(e:CancellationException){throw e}catch(e:Exception){error=true}
    }
    LaunchedEffect(b){
        pb=null
        b?.let{image->try{pb=withContext(Dispatchers.Default){pixels(image)}}catch(e:CancellationException){throw e}catch(e:Exception){error=true}}
    }
    LaunchedEffect(pa,threshold,dark,minArea){
        count=null
        val p=pa
        if(p!=null)try{delay(150);count=withContext(Dispatchers.Default){ImageAnalysis.components(p.values,p.w,p.h,threshold,dark,minArea.coerceAtMost(p.values.size))}}
        catch(e:CancellationException){throw e}catch(e:Exception){error=true}
    }
    LaunchedEffect(pa,pb){
        difference=null;diffImage=null;compared=false
        val first=pa;val second=pb
        if(first!=null&&second!=null)try{
            if(first.w==second.w&&first.h==second.h){
                val result=withContext(Dispatchers.Default){
                    val d=ImageAnalysis.difference(first.values,second.values,first.w,first.h,20)
                    d to grayBitmap(d.map,first.w,first.h)
                }
                difference=result.first;diffImage=result.second
            }
            compared=true
        }catch(e:CancellationException){throw e}catch(e:Exception){error=true}
    }
    Text(stringResource(R.string.inspection_hint),style=MaterialTheme.typography.bodySmall)
    Button(enabled=enabled,onClick={request(0)}){Text(stringResource(R.string.capture_reference))}
    a?.let{image->
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            FilterChip(selected=!showEdges,onClick={showEdges=false},label={Text(stringResource(R.string.capture_reference))})
            FilterChip(selected=showEdges,enabled=edgeImage!=null,onClick={showEdges=true},label={Text(stringResource(R.string.edge_detection))})
        }
        val visible=if(showEdges)edgeImage?:image else image
        val cropped=remember(visible,zoom){
            if(zoom==1)visible else{
                val w=(visible.width/zoom).coerceAtLeast(1);val h=(visible.height/zoom).coerceAtLeast(1)
                Bitmap.createBitmap(visible,(visible.width-w)/2,(visible.height-h)/2,w,h)
            }
        }
        Image(remember(cropped){cropped.asImageBitmap()},contentDescription=stringResource(R.string.camera_inspection),modifier=Modifier.fillMaxWidth().aspectRatio(cropped.width.toFloat()/cropped.height),contentScale=ContentScale.Fit)
        Text(stringResource(R.string.digital_zoom)+": "+zoom+"×")
        Slider(zoom.toFloat(),{zoom=it.toInt().coerceIn(1,8)},valueRange=1f..8f,steps=6)
        edges?.let{Text(stringResource(R.string.image_sharpness)+": "+String.format(Locale.ROOT,"%.2f",it.sharpness))}
        HorizontalDivider()
        Text(stringResource(R.string.region_count),style=MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.region_hint),style=MaterialTheme.typography.bodySmall)
        FilterChip(selected=dark,onClick={dark=!dark},label={Text(stringResource(if(dark)R.string.image_dark else R.string.image_bright))})
        Text(stringResource(R.string.region_threshold)+": "+threshold)
        Slider(threshold.toFloat(),{threshold=it.toInt()},valueRange=0f..255f)
        Text(stringResource(R.string.region_minimum)+": "+minArea+" px²")
        Slider(minArea.toFloat(),{minArea=it.toInt().coerceAtLeast(1)},valueRange=1f..100f)
        count?.let{Text(stringResource(R.string.region_count)+": "+it.count+" · "+it.foregroundPixels+" px²")}
        Button(enabled=enabled,onClick={request(1)}){Text(stringResource(R.string.capture_target))}
        b?.let{target->Image(remember(target){target.asImageBitmap()},contentDescription=stringResource(R.string.capture_target),modifier=Modifier.fillMaxWidth().height(160.dp),contentScale=ContentScale.Fit)}
        difference?.let{d->
            Text(stringResource(R.string.image_difference),style=MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.difference_hint),style=MaterialTheme.typography.bodySmall)
            Text("MAE: "+String.format(Locale.ROOT,"%.3f / 255",d.meanAbsolute))
            Text("Δ ≥ 20: "+String.format(Locale.ROOT,"%.2f %%",d.changedFraction*100))
            diffImage?.let{img->Image(remember(img){img.asImageBitmap()},contentDescription=stringResource(R.string.image_difference),modifier=Modifier.fillMaxWidth().aspectRatio(img.width.toFloat()/img.height))}
        }
        if(compared&&difference==null)Text(stringResource(R.string.difference_size))
        OutlinedButton(onClick={a=null;b=null;pa=null;pb=null;showEdges=false;error=false}){Text(stringResource(R.string.tool_reset))}
    }
    if(error)Text(stringResource(R.string.tool_invalid),color=MaterialTheme.colorScheme.error)
}
