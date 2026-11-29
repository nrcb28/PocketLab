package com.pocketlab.android
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.pocketlab.domain.ArchiveIntegrity
import kotlinx.coroutines.*

@Composable internal fun ArchiveIntegrityPanel(enabled:Boolean){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var result by remember{mutableStateOf<ArchiveIntegrity.Result?>(null)}
    var running by remember{mutableStateOf(false)}
    var failed by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null&&enabled&&!running){
            running=true;failed=false;result=null
            job=scope.launch{
                try{
                    result=withContext(Dispatchers.IO){
                        val ctx=currentCoroutineContext()
                        val input=context.contentResolver.openInputStream(uri)?:error("No input")
                        input.use{ArchiveIntegrity.verify(it){ctx.ensureActive()}}
                    }
                }catch(e:CancellationException){throw e}
                catch(e:Exception){failed=true}
                finally{running=false}
            }
        }
    }
    LaunchedEffect(enabled){if(!enabled)job?.cancel()}
    Text(stringResource(R.string.archive_verify_hint))
    Button(enabled=enabled&&!running,onClick={picker.launch("application/zip")}){Text(stringResource(R.string.archive_verify))}
    if(running){LinearProgressIndicator(Modifier.fillMaxWidth());OutlinedButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}}
    result?.let{r->
        val label=when(r.status){
            ArchiveIntegrity.Status.MATCH->R.string.archive_match
            ArchiveIntegrity.Status.MISMATCH->R.string.archive_mismatch
            ArchiveIntegrity.Status.NO_CHECKSUMS->R.string.archive_missing
            ArchiveIntegrity.Status.INVALID->R.string.archive_invalid
        }
        Text(stringResource(label),color=if(r.status==ArchiveIntegrity.Status.MATCH)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        Text("n = "+r.checked+" · "+r.bytes+" B")
    }
    if(failed)Text(stringResource(R.string.archive_invalid),color=MaterialTheme.colorScheme.error)
}
