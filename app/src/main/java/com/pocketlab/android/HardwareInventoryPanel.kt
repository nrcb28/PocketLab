package com.pocketlab.android
import android.app.ActivityManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.StatFs
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.util.Locale
private data class HardwareRow(val name:String,val vendor:String,val type:Int,val resolution:Float,val range:Float,val power:Float,val minDelay:Int)
private data class HardwareSnapshot(val ram:Long,val freeRam:Long,val freeStorage:Long,val rows:List<HardwareRow>)
@Composable internal fun HardwareInventoryPanel(){
    val context=LocalContext.current
    var snapshot by remember{mutableStateOf<HardwareSnapshot?>(null)}
    var error by remember{mutableStateOf(false)}
    LaunchedEffect(Unit){
        try{
            snapshot=withContext(Dispatchers.IO){
                val am=context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val mem=ActivityManager.MemoryInfo().also{am.getMemoryInfo(it)}
                val sm=context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
                val rows=sm.getSensorList(Sensor.TYPE_ALL).take(200).map{HardwareRow(it.name,it.vendor,it.type,it.resolution,it.maximumRange,it.power,it.minDelay)}
                HardwareSnapshot(mem.totalMem,mem.availMem,StatFs(context.filesDir.path).availableBytes,rows)
            }
        }catch(e:CancellationException){throw e}catch(e:Exception){error=true}
    }
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(stringResource(R.string.hardware_details),style=MaterialTheme.typography.titleLarge)
            Text(Build.MANUFACTURER+" "+Build.MODEL)
            Text("Android "+Build.VERSION.RELEASE+" · API "+Build.VERSION.SDK_INT)
            Text("ABI: "+Build.SUPPORTED_ABIS.joinToString())
            Text("CPU: "+Runtime.getRuntime().availableProcessors())
            snapshot?.let{s->
                fun gib(v:Long)=String.format(Locale.ROOT,"%.2f GiB",v/1073741824.0)
                Text("RAM: "+gib(s.freeRam)+" / "+gib(s.ram))
                Text(stringResource(R.string.free_storage)+": "+gib(s.freeStorage))
                Text(stringResource(R.string.android_sensor_list)+": "+s.rows.size,style=MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.hardware_values_hint),style=MaterialTheme.typography.bodySmall)
                s.rows.forEach{r->
                    HorizontalDivider()
                    Text(r.name,style=MaterialTheme.typography.titleSmall)
                    Text(r.vendor+" · TYPE "+r.type)
                    Text(stringResource(R.string.hardware_resolution)+": "+r.resolution+" · "+stringResource(R.string.hardware_range)+": "+r.range)
                    Text(r.power.toString()+" mA · minDelay "+r.minDelay+" µs")
                }
            }
            if(snapshot==null&&!error)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(error)Text(stringResource(R.string.tool_invalid))
        }
    }
}
