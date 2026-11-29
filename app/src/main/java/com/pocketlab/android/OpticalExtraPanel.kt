package com.pocketlab.android
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import java.util.Locale

private data class OpticalImage(val width:Int,val height:Int,val pixels:IntArray)
@Composable internal fun OpticalExtraPanel(enabled:Boolean){
    val context=LocalContext.current
    var image by remember{mutableStateOf<Bitmap?>(null)}
    var data by remember{mutableStateOf<OpticalImage?>(null)}
    var points by remember{mutableStateOf<List<ImageMeasurements.Point>>(emptyList())}
    var mode by remember{mutableStateOf(OpticalSeries.Filter.GRAY)}
    var threshold by remember{mutableIntStateOf(128)}
    var filtered by remember{mutableStateOf<Bitmap?>(null)}
    var qr by remember{mutableStateOf<String?>(null)}
    var tried by remember{mutableStateOf(false)}
    var failed by remember{mutableStateOf(false)}
    var scale by remember{mutableStateOf("")}
    var p1 by remember{mutableStateOf("")};var p2 by remember{mutableStateOf("")}
    var nm1 by remember{mutableStateOf("")};var nm2 by remember{mutableStateOf("")}
    var probe by remember{mutableFloatStateOf(.5f)}
    val capture=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap->
        if(bitmap!=null){image=bitmap;points=emptyList();data=null;qr=null;tried=false;filtered=null;failed=false;scale="";p1="";p2="";nm1="";nm2=""}
    }
    fun launch(){try{capture.launch(null)}catch(e:Exception){failed=true}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted&&enabled)launch()else failed=true}
    Button(enabled=enabled,onClick={if(context.checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)launch()else permission.launch(Manifest.permission.CAMERA)}){Text(stringResource(R.string.camera_capture))}
    LaunchedEffect(image){
        val bmp=image
        if(bmp!=null)try{
            val result=withContext(Dispatchers.Default){
                val ratio=minOf(1.0,512.0/maxOf(bmp.width,bmp.height))
                val small=Bitmap.createScaledBitmap(bmp,(bmp.width*ratio).toInt().coerceAtLeast(1),(bmp.height*ratio).toInt().coerceAtLeast(1),true)
                try{
                    val pixels=IntArray(small.width*small.height);small.getPixels(pixels,0,small.width,0,0,small.width,small.height)
                    val value=runCatching{QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(small.width,small.height,pixels)))).text.take(4096)}.getOrNull()
                    OpticalImage(small.width,small.height,pixels) to value
                }finally{if(small!==bmp)small.recycle()}
            }
            data=result.first;qr=result.second;tried=true
        }catch(e:CancellationException){throw e}catch(e:Exception){failed=true}
    }
    LaunchedEffect(data,mode,threshold){
        val d=data
        filtered=null
        if(d!=null)try{
            delay(100)
            filtered=withContext(Dispatchers.Default){
                val gray=OpticalSeries.filter(d.pixels,d.width,d.height,mode,threshold)
                Bitmap.createBitmap(IntArray(gray.size){val v=gray[it];(0xff shl 24) or (v shl 16) or (v shl 8) or v},d.width,d.height,Bitmap.Config.ARGB_8888)
            }
        }catch(e:CancellationException){throw e}catch(e:Exception){failed=true}
    }
    val d=data;val bmp=image
    if(d!=null&&bmp!=null){
        val trace=MaterialTheme.colorScheme.tertiary
        Text(stringResource(R.string.polygon_hint),style=MaterialTheme.typography.bodySmall)
        Box(Modifier.fillMaxWidth().aspectRatio(bmp.width.toFloat()/bmp.height).pointerInput(points){
            detectTapGestures{p->if(points.size<12&&size.width>0&&size.height>0)points=points+ImageMeasurements.Point((p.x/size.width).toDouble().coerceIn(0.0,1.0),(p.y/size.height).toDouble().coerceIn(0.0,1.0))}
        }){
            Image(remember(bmp){bmp.asImageBitmap()},contentDescription=stringResource(R.string.polygon_hint),modifier=Modifier.matchParentSize())
            Canvas(Modifier.matchParentSize()){
                fun at(p:ImageMeasurements.Point)=Offset((p.x*size.width).toFloat(),(p.y*size.height).toFloat())
                points.zipWithNext().forEach{(a,b)->drawLine(trace,at(a),at(b),3f)}
                if(points.size>2)drawLine(trace,at(points.last()),at(points.first()),3f)
                points.forEach{drawCircle(trace,5f,at(it))}
            }
        }
        OutlinedButton(onClick={points=points.dropLast(1)},enabled=points.isNotEmpty()){Text("−1")}
        fun fmt(v:Double?)=v?.let{String.format(Locale.ROOT,"%.4g",it)}?:"—"
        fun num(v:String)=v.replace(',','.').toDoubleOrNull()?.takeIf{it.isFinite()}
        val area=runCatching{OpticalSeries.polygonArea(points,d.width,d.height)}.getOrNull()
        OutlinedTextField(scale,{scale=it.take(24)},singleLine=true,label={Text("mm/px")})
        val mm=num(scale)?.takeIf{it>0}
        val areaMm=if(area!=null&&mm!=null)(area*mm*mm).takeIf{it.isFinite()}else null
        Text("A = "+fmt(area)+" px² · "+fmt(areaMm)+" mm²")
        HorizontalDivider()
        Text(stringResource(R.string.image_filters),style=MaterialTheme.typography.titleMedium)
        OpticalSeries.Filter.entries.forEach{v->FilterChip(selected=mode==v,onClick={mode=v},label={Text(stringResource(when(v){OpticalSeries.Filter.GRAY->R.string.filter_gray;OpticalSeries.Filter.INVERT->R.string.filter_invert;OpticalSeries.Filter.THRESHOLD->R.string.filter_threshold;OpticalSeries.Filter.BLUR->R.string.filter_blur}))})}
        if(mode==OpticalSeries.Filter.THRESHOLD){Text(threshold.toString());Slider(threshold.toFloat(),{threshold=it.toInt()},valueRange=0f..255f)}
        filtered?.let{b->Image(remember(b){b.asImageBitmap()},contentDescription=stringResource(R.string.image_filters),modifier=Modifier.fillMaxWidth().aspectRatio(b.width.toFloat()/b.height))}
        HorizontalDivider()
        Text("QR",style=MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.qr_hint),style=MaterialTheme.typography.bodySmall)
        if(tried)Text(qr?:stringResource(R.string.no_results))
        HorizontalDivider()
        Text(stringResource(R.string.spectrum_optical),style=MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.spectrum_optical_hint),style=MaterialTheme.typography.bodySmall)
        val profile=remember(d){List(d.width){x->(0 until d.height).sumOf{y->ImageAnalysis.gray(d.pixels[y*d.width+x]).toLong()}.toDouble()/d.height}}
        Canvas(Modifier.fillMaxWidth().height(100.dp)){
            val dx=size.width/(profile.size-1).coerceAtLeast(1)
            for(i in 1 until profile.size)drawLine(trace,Offset((i-1)*dx,(size.height*(1-profile[i-1]/255)).toFloat()),Offset(i*dx,(size.height*(1-profile[i]/255)).toFloat()),2f)
            drawLine(trace.copy(alpha=.6f),Offset(probe*size.width,0f),Offset(probe*size.width,size.height),2f)
        }
        Slider(probe,{probe=it},valueRange=0f..1f)
        val position=probe*(d.width-1)
        Text("x = "+fmt(position.toDouble())+" px")
        OutlinedTextField(p1,{p1=it.take(20)},label={Text("x₁ (px)")},singleLine=true)
        OutlinedTextField(nm1,{nm1=it.take(20)},label={Text("λ₁ (nm)")},singleLine=true)
        OutlinedTextField(p2,{p2=it.take(20)},label={Text("x₂ (px)")},singleLine=true)
        OutlinedTextField(nm2,{nm2=it.take(20)},label={Text("λ₂ (nm)")},singleLine=true)
        val wave=runCatching{val a=requireNotNull(num(p1));val b=requireNotNull(num(p2));require(a in 0.0..(d.width-1).toDouble()&&b in 0.0..(d.width-1).toDouble());OpticalSeries.wavelength(position.toDouble(),a,requireNotNull(num(nm1)),b,requireNotNull(num(nm2)))}.getOrNull()
        Text("λ ≈ "+fmt(wave)+" nm")
        NetworkPdfExport(listOf("PocketLab · "+stringResource(R.string.optical_extra),stringResource(R.string.polygon_hint),"A = "+fmt(area)+" px² · "+fmt(areaMm)+" mm²","Filter: "+mode.name,stringResource(R.string.spectrum_optical_hint),"x = "+fmt(position.toDouble())+" px","λ ≈ "+fmt(wave)+" nm"),enabled,"pocketlab-optical-report.pdf")
        OutlinedButton(onClick={image=null;data=null;points=emptyList();qr=null;tried=false;filtered=null;failed=false}){Text(stringResource(R.string.tool_reset))}
    }
    if(failed)Text(stringResource(R.string.tool_invalid))
}
