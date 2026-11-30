package com.pocketlab.android

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import java.util.Locale

/** Large file is never retained in Compose state; only the bounded flat result is retained. */
@Composable internal fun LargeMatrixFileTool(){
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var result by remember{mutableStateOf<DoubleArray?>(null)}
    var rows by remember{mutableIntStateOf(0)};var cols by remember{mutableIntStateOf(0)}
    var job by remember{mutableStateOf<Job?>(null)}
    var busy by remember{mutableStateOf(false)};var failed by remember{mutableStateOf(false)}
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&!busy){
            result=null;busy=true;failed=false
            job=scope.launch{
                try{
                    val r=withContext(Dispatchers.IO){
                        val task=currentCoroutineContext()
                        val runtime=Runtime.getRuntime()
                        val available=runtime.maxMemory()-(runtime.totalMemory()-runtime.freeMemory())
                        val budget=minOf(96L*1024*1024,available/2)
                        require(budget>=1024)
                        val input=requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader(Charsets.UTF_8).use{
                            MatrixStreams.read(it,budget){task.ensureActive()}
                        }
                        Triple(input.m,input.n,LargeLinearMath.multiply(input.a,input.b,input.m,input.k,input.n){task.ensureActive()})
                    }
                    ensureActive();rows=r.first;cols=r.second;result=r.third
                }catch(e:CancellationException){throw e}catch(e:Exception){failed=true}finally{busy=false}
            }
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
        val data=result
        if(uri!=null&&data!=null&&!busy){busy=true;failed=false
            val m=rows;val n=cols
            job=scope.launch{
                try{withContext(Dispatchers.IO){
                    val task=currentCoroutineContext()
                    requireNotNull(context.contentResolver.openOutputStream(uri,"w")).bufferedWriter(Charsets.UTF_8).use{
                        MatrixStreams.write(it,m,n,data){task.ensureActive()}
                    }
                }}catch(e:CancellationException){throw e}catch(e:Exception){failed=true}finally{busy=false}
            }
        }
    }
    Text("DENSE m k n · A · B")
    OutlinedButton(enabled=!busy,onClick={try{open.launch(arrayOf("text/*","application/octet-stream"))}catch(e:Exception){failed=true}}){Text("CSV / TXT ↗")}
    if(busy){LinearProgressIndicator();TextButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}}
    if(failed)Text(stringResource(R.string.ux_math_invalid),color=MaterialTheme.colorScheme.error)
    result?.let{data->
        Text(rows.toString()+" × "+cols+" · "+data.size)
        val preview=remember(data,rows,cols){(0 until minOf(rows,8)).joinToString("\n"){i->(0 until minOf(cols,8)).joinToString(" "){j->String.format(Locale.ROOT,"%.6g",data[i*cols+j])}}}
        Text(preview)
        OutlinedButton(enabled=!busy,onClick={try{save.launch("pocketlab-matrix.csv")}catch(e:Exception){failed=true}}){Text("CSV ↓")}
        TextButton(enabled=!busy,onClick={result=null}){Text(stringResource(R.string.ux_math_clear))}
    }
}
