package com.pocketlab.android
import android.Manifest
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.TimeUnit
import androidx.camera.core.FocusMeteringAction

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
@Composable internal fun CameraControlsPanel(enabled:Boolean){
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    var started by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf(false)}
    var camera by remember{mutableStateOf<Camera?>(null)}
    var manualAe by remember{mutableStateOf(false)}
    var manualFocus by remember{mutableStateOf(false)}
    var exposure by remember{mutableFloatStateOf(0f)}
    var iso by remember{mutableFloatStateOf(0f)}
    var focus by remember{mutableFloatStateOf(0f)}
    var applying by remember{mutableStateOf(false)}
    val view=remember(context){PreviewView(context).apply{implementationMode=PreviewView.ImplementationMode.COMPATIBLE}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->started=granted&&enabled;error=!granted}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)started=false}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer)}
    }
    LaunchedEffect(enabled){if(!enabled)started=false}
    DisposableEffect(started,owner,view){
        var disposed=false
        var provider:ProcessCameraProvider?=null
        var preview:Preview?=null
        if(started){
            val future=ProcessCameraProvider.getInstance(context)
            future.addListener({
                if(!disposed)try{
                    val p=future.get();provider=p
                    val use=Preview.Builder().build();preview=use
                    use.setSurfaceProvider(view.surfaceProvider)
                    camera=p.bindToLifecycle(owner,CameraSelector.DEFAULT_BACK_CAMERA,use)
                    manualAe=false;manualFocus=false;applying=false
                }catch(e:Exception){error=true;started=false}
            },context.mainExecutor)
        }
        onDispose{disposed=true;preview?.let{provider?.unbind(it)};camera=null;applying=false}
    }
    Text(stringResource(R.string.camera_controls_hint),style=MaterialTheme.typography.bodySmall)
    Button(enabled=enabled||started,onClick={
        if(started)started=false
        else{error=false;if(context.checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)started=true else permission.launch(Manifest.permission.CAMERA)}
    }){Text(stringResource(if(started)R.string.cancel else R.string.tool_start))}
    if(started)AndroidView(factory={view},modifier=Modifier.fillMaxWidth().height(220.dp))
    camera?.let{c->
        val info=remember(c){Camera2CameraInfo.from(c.cameraInfo)}
        val control=remember(c){Camera2CameraControl.from(c.cameraControl)}
        val caps=remember(c){info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?:intArrayOf()}
        val exposureRange=remember(c){info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)}
        val isoRange=remember(c){info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)}
        val focusMax=remember(c){info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)?:0f}
        val canAe=caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)&&exposureRange!=null&&isoRange!=null
        val canFocus=focusMax.isFinite()&&focusMax>0f&&(info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)?.contains(CaptureRequest.CONTROL_AF_MODE_OFF)==true)
        if(canAe){
            FilterChip(selected=manualAe,enabled=!applying,onClick={manualAe=!manualAe},label={Text(stringResource(R.string.manual_exposure))})
            if(manualAe&&exposureRange!=null&&isoRange!=null){
                Text("t = "+(exposureRange.lower+(exposureRange.upper-exposureRange.lower)*exposure.toDouble()).toLong()/1000+" µs")
                Slider(exposure,{exposure=it},enabled=!applying)
                Text("ISO "+(isoRange.lower+(isoRange.upper-isoRange.lower)*iso).toInt())
                Slider(iso,{iso=it},enabled=!applying)
            }
        }
        if(canFocus){
            FilterChip(selected=manualFocus,enabled=!applying,onClick={manualFocus=!manualFocus},label={Text(stringResource(R.string.manual_focus))})
            if(manualFocus){Text("D = "+focus*focusMax+" m⁻¹");Slider(focus,{focus=it},enabled=!applying)}
        }
        if(!canAe&&!canFocus)Text(stringResource(R.string.manual_unavailable))
        Button(enabled=!applying,onClick={
            applying=true;error=false
            try{
                val builder=CaptureRequestOptions.Builder()
                if(manualAe&&canAe&&exposureRange!=null&&isoRange!=null){
                    val t=(exposureRange.lower+(exposureRange.upper-exposureRange.lower)*exposure.toDouble()).toLong().coerceIn(exposureRange.lower,exposureRange.upper)
                    val s=(isoRange.lower+(isoRange.upper-isoRange.lower)*iso).toInt().coerceIn(isoRange.lower,isoRange.upper)
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE,CaptureRequest.CONTROL_AE_MODE_OFF)
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME,t)
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY,s)
                }
                if(manualFocus&&canFocus){
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE,CaptureRequest.CONTROL_AF_MODE_OFF)
                    builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE,(focus*focusMax).coerceIn(0f,focusMax))
                }
                val future=if(manualAe||manualFocus)control.setCaptureRequestOptions(builder.build())else control.clearCaptureRequestOptions()
                future.addListener({if(camera===c){runCatching{future.get()}.onFailure{error=true};applying=false}},context.mainExecutor)
            }catch(e:Exception){error=true;applying=false}
        }){Text(stringResource(R.string.apply_camera))}
        OutlinedButton(enabled=!applying&&!manualAe&&!manualFocus,onClick={
            runCatching{
                val point=view.meteringPointFactory.createPoint(view.width/2f,view.height/2f)
                val future=c.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(point).setAutoCancelDuration(3,TimeUnit.SECONDS).build())
                future.addListener({if(camera===c)runCatching{future.get()}.onFailure{error=true}},context.mainExecutor)
            }.onFailure{error=true}
        }){Text(stringResource(R.string.focus_center))}
    }
    if(error)Text(stringResource(R.string.tool_invalid),color=MaterialTheme.colorScheme.error)
}
