package com.pocketlab.android
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.OpticalDistance

@Composable internal fun OpticalCapturePanel(enabled:Boolean,referenceDistance:Double?){
    val context=LocalContext.current
    var ref by remember{mutableStateOf<Bitmap?>(null)}
    var target by remember{mutableStateOf<Bitmap?>(null)}
    var mode by rememberSaveable{mutableIntStateOf(0)}
    var leftA by remember{mutableFloatStateOf(.25f)}
    var rightA by remember{mutableFloatStateOf(.75f)}
    var leftB by remember{mutableFloatStateOf(.25f)}
    var rightB by remember{mutableFloatStateOf(.75f)}
    var failed by remember{mutableStateOf(false)}
    val capture=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap->
        if(bitmap!=null){
            if(mode==0){ref=bitmap;leftA=.25f;rightA=.75f}else{target=bitmap;leftB=.25f;rightB=.75f}
        }
    }
    fun launch(){try{capture.launch(null)}catch(e:Exception){failed=true}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted&&enabled)launch()else failed=true}
    fun request(next:Int){mode=next;failed=false;if(context.checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)launch()else permission.launch(Manifest.permission.CAMERA)}
    Text(stringResource(R.string.camera_measure_hint),style=MaterialTheme.typography.bodySmall)
    Button(enabled=enabled,onClick={request(0)}){Text(stringResource(R.string.capture_reference))}
    ref?.let{WidthImage(it,leftA,rightA,{leftA=it},{rightA=it})}
    Button(enabled=enabled,onClick={request(1)}){Text(stringResource(R.string.capture_target))}
    target?.let{WidthImage(it,leftB,rightB,{leftB=it},{rightB=it})}
    val a=ref;val b=target
    if(a!=null&&b!=null){
        val sameAspect=kotlin.math.abs(a.width.toDouble()/a.height-b.width.toDouble()/b.height)<.01
        val result=runCatching{require(sameAspect);require(rightA-leftA>=.02f&&rightB-leftB>=.02f);OpticalDistance.estimate(requireNotNull(referenceDistance),(rightA-leftA).toDouble(),(rightB-leftB).toDouble())}.getOrNull()
        if(result!=null)Text(java.lang.String.format(java.util.Locale.ROOT,"%.3f m",result),style=MaterialTheme.typography.headlineMedium)
        else Text(stringResource(R.string.tool_invalid))
    }
    OutlinedButton(onClick={ref=null;target=null;failed=false}){Text(stringResource(R.string.tool_reset))}
    if(failed)Text(stringResource(R.string.tool_invalid))
}
@Composable private fun WidthImage(bitmap:Bitmap,left:Float,right:Float,setLeft:(Float)->Unit,setRight:(Float)->Unit){
    val img=remember(bitmap){bitmap.asImageBitmap()}
    val color=MaterialTheme.colorScheme.tertiary
    Box(Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat()/bitmap.height)){
        Image(img,contentDescription=stringResource(R.string.camera_measure_hint),modifier=Modifier.matchParentSize(),contentScale=ContentScale.FillBounds)
        Canvas(Modifier.matchParentSize()){listOf(left,right).forEach{x->drawLine(color,Offset(x*size.width,0f),Offset(x*size.width,size.height),3f)}}
    }
    Text("L: "+(left*100).toInt()+"%")
    Slider(left,setLeft,valueRange=0f..1f)
    Text("R: "+(right*100).toInt()+"%")
    Slider(right,setRight,valueRange=0f..1f)
}
