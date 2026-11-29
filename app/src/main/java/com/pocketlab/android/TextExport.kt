package com.pocketlab.android
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.*

@Composable internal fun TextExport(filename:String,mime:String,content:String,enabled:Boolean=true){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var pending by rememberSaveable{mutableStateOf<String?>(null)}
    var status by remember{mutableStateOf<Int?>(null)}
    var writing by remember{mutableStateOf(false)}
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)){uri->
        val payload=pending;pending=null
        if(uri!=null&&payload!=null){
            writing=true
            scope.launch{
                try{
                    withContext(Dispatchers.IO){
                        val out=context.contentResolver.openOutputStream(uri,"w")?:error("destination unavailable")
                        out.use{it.write(payload.toByteArray(Charsets.UTF_8))}
                    }
                    status=R.string.export_done
                }catch(e:CancellationException){throw e}
                catch(e:Exception){status=R.string.export_failed}
                finally{writing=false}
            }
        }
    }
    OutlinedButton(enabled=enabled&&!writing&&pending==null&&content.length<=65536,onClick={pending=content;status=null;try{launcher.launch(filename)}catch(e:Exception){pending=null;status=R.string.export_failed}}){
        Text(stringResource(R.string.export_file))
    }
    status?.let{Text(stringResource(it))}
}
