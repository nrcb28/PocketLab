package com.pocketlab.android

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import java.util.Locale

@Composable internal fun CameraLabPanel(enabled:Boolean){
    val context=LocalContext.current
    var image by remember{mutableStateOf<Bitmap?>(null)}
    var error by remember{mutableStateOf(false)}
    var summary by remember{mutableStateOf<ImageMeasurements.Summary?>(null)}
    var center by remember{mutableStateOf<List<Float>?>(null)}
    var points by remember{mutableStateOf(listOf(ImageMeasurements.Point(.2,.3),ImageMeasurements.Point(.7,.3),ImageMeasurements.Point(.7,.8)))}
    var refPixels by remember{mutableStateOf("")}
    var refLength by remember{mutableStateOf("")}
    val capture=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap->
        if(bitmap!=null){
            image=bitmap;summary=null;center=null;error=false;refPixels="";refLength=""
            points=listOf(ImageMeasurements.Point(.2,.3),ImageMeasurements.Point(.7,.3),ImageMeasurements.Point(.7,.8))
        }
    }
    fun launch(){try{capture.launch(null)}catch(e:Exception){error=true}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted&&enabled)launch()else error=true}
    Text(stringResource(R.string.camera_lab_hint),style=MaterialTheme.typography.bodySmall)
    Button(enabled=enabled,onClick={error=false;if(context.checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)launch()else permission.launch(Manifest.permission.CAMERA)}){
        Text(stringResource(R.string.camera_capture))
    }
    val bitmap=image
    LaunchedEffect(bitmap){
        summary=null;center=null
        if(bitmap!=null){
            try{
                val result=withContext(Dispatchers.Default){
                    val ratio=minOf(1.0,512.0/maxOf(bitmap.width,bitmap.height))
                    val scaled=Bitmap.createScaledBitmap(bitmap,(bitmap.width*ratio).toInt().coerceAtLeast(1),(bitmap.height*ratio).toInt().coerceAtLeast(1),true)
                    try{
                        val all=IntArray(scaled.width*scaled.height)
                        scaled.getPixels(all,0,scaled.width,0,0,scaled.width,scaled.height)
                        val s=ImageMeasurements.analyze(all)
                        val w=minOf(16,scaled.width);val h=minOf(16,scaled.height)
                        val region=IntArray(w*h)
                        scaled.getPixels(region,0,w,(scaled.width-w)/2,(scaled.height-h)/2,w,h)
                        val c=ImageMeasurements.analyze(region)
                        s to listOf(c.red.toFloat(),c.green.toFloat(),c.blue.toFloat())
                    }finally{if(scaled!==bitmap)scaled.recycle()}
                }
                summary=result.first;center=result.second
            }catch(e:CancellationException){throw e}catch(e:Exception){error=true}
        }
    }
    if(bitmap!=null){
        val preview=remember(bitmap){bitmap.asImageBitmap()}
        val trace=MaterialTheme.colorScheme.tertiary
        Box(Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat()/bitmap.height)){
            Image(preview,contentDescription=stringResource(R.string.camera_lab),modifier=Modifier.matchParentSize(),contentScale=ContentScale.FillBounds)
            Canvas(Modifier.matchParentSize()){
                fun pos(p:ImageMeasurements.Point)=Offset((p.x*size.width).toFloat(),(p.y*size.height).toFloat())
                drawLine(trace,pos(points[0]),pos(points[1]),3f)
                drawLine(trace,pos(points[1]),pos(points[2]),3f)
                drawLine(trace.copy(alpha=.65f),pos(points[2]),pos(points[0]),2f)
                points.forEach{drawCircle(trace,6f,pos(it))}
            }
        }
        fun fmt(x:Double)=String.format(Locale.ROOT,"%.3f",x)
        val s=summary
        if(s!=null){
            Text(stringResource(R.string.image_histogram),style=MaterialTheme.typography.titleMedium)
            val bars=MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxWidth().height(100.dp)){
                val max=s.histogram.maxOrNull()?.coerceAtLeast(1)?:1
                val width=size.width/s.histogram.size
                s.histogram.forEachIndexed{i,n->
                    val h=size.height*n/max
                    drawRect(bars,Offset(i*width,size.height-h),Size(width*.85f,h))
                }
            }
            Text("0 — 255")
            Text(stringResource(R.string.image_luma)+": "+fmt(s.luma)+" / 255")
            Text(stringResource(R.string.image_contrast)+": "+fmt(s.contrast))
            Text(stringResource(R.string.image_dark)+": "+fmt(s.darkFraction*100)+" %")
            Text(stringResource(R.string.image_bright)+": "+fmt(s.brightFraction*100)+" %")
            center?.let{rgb->
                Text(stringResource(R.string.image_center_color))
                Box(Modifier.fillMaxWidth().height(48.dp).background(Color(rgb[0]/255f,rgb[1]/255f,rgb[2]/255f)))
                Text(ColorMath.hex(rgb)+" · RGB "+rgb.joinToString(" / "){fmt(it.toDouble())})
                Text("HSV "+ColorMath.hsv(rgb).joinToString(" / "){fmt(it.toDouble())})
            }
            TextExport("pocketlab-image.json","application/json",org.json.JSONObject().put("mode","encoded_preview").put("sampleCount",s.count).put("luma",s.luma).put("contrast",s.contrast).put("darkFraction",s.darkFraction).put("brightFraction",s.brightFraction).put("histogram",org.json.JSONArray(s.histogram)).put("meanRGB",org.json.JSONArray(listOf(s.red,s.green,s.blue))).toString(2),enabled)
        }else if(!error)LinearProgressIndicator(Modifier.fillMaxWidth())
        HorizontalDivider()
        Text(stringResource(R.string.image_geometry),style=MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.image_geometry_hint),style=MaterialTheme.typography.bodySmall)
        points.forEachIndexed{i,p->
            Text(listOf("A","B","C")[i]+" · X / Y")
            Slider(p.x.toFloat(),{v->points=points.mapIndexed{j,q->if(j==i)ImageMeasurements.Point(v.toDouble(),q.y)else q}},valueRange=0f..1f)
            Slider(p.y.toFloat(),{v->points=points.mapIndexed{j,q->if(j==i)ImageMeasurements.Point(q.x,v.toDouble())else q}},valueRange=0f..1f)
        }
        val length=ImageMeasurements.length(points[0],points[1],bitmap.width,bitmap.height)
        val angle=runCatching{ImageMeasurements.angle(points[0],points[1],points[2],bitmap.width,bitmap.height)}.getOrNull()
        val area=ImageAnalysis.triangleArea(points[0],points[1],points[2],bitmap.width,bitmap.height)
        Text("AB: "+fmt(length)+" px")
        Text(stringResource(R.string.image_area)+": "+fmt(area)+" px²")
        Text("∠ ABC: "+(angle?.let{fmt(it)+"°"}?:"—"))
        OutlinedTextField(refPixels,{refPixels=it.take(30)},singleLine=true,label={Text(stringResource(R.string.optical_reference_pixels))})
        OutlinedTextField(refLength,{refLength=it.take(30)},singleLine=true,label={Text(stringResource(R.string.image_reference_length))})
        OutlinedButton(onClick={refPixels=length.toString()}){Text(stringResource(R.string.image_use_ab))}
        val calibrated=runCatching{ImageMeasurements.calibratedLength(length,refPixels.replace(',','.').toDouble(),refLength.replace(',','.').toDouble())}.getOrNull()
        calibrated?.let{Text("AB: "+fmt(it)+" mm",style=MaterialTheme.typography.headlineMedium)}
        runCatching{ImageAnalysis.calibratedArea(area,refPixels.replace(',','.').toDouble(),refLength.replace(',','.').toDouble())}.getOrNull()?.let{Text(stringResource(R.string.image_area)+": "+fmt(it)+" mm²")}
        OutlinedButton(onClick={image=null;summary=null;center=null;error=false}){Text(stringResource(R.string.tool_reset))}
    }
    if(error)Text(stringResource(R.string.tool_invalid),color=MaterialTheme.colorScheme.error)
}
