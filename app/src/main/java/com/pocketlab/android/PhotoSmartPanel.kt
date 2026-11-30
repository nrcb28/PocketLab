package com.pocketlab.android

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.PhotoTaskRouter
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

private fun PhotoTaskRouter.Tool.label():Int=when(this){
    PhotoTaskRouter.Tool.TRANSCENDENTAL->R.string.ux_next_trans
    PhotoTaskRouter.Tool.LIMIT->R.string.ux_next_limit
    PhotoTaskRouter.Tool.PHYSICS->R.string.ux_next_physics
    PhotoTaskRouter.Tool.RELATION->R.string.ux_relation_title
    PhotoTaskRouter.Tool.EQUATION->R.string.ux_visual_equation
    PhotoTaskRouter.Tool.DEFINITE->R.string.ux_visual_definite
    PhotoTaskRouter.Tool.EXPRESSION->R.string.ux_photo_expression
    PhotoTaskRouter.Tool.SYMBOLIC->R.string.ux_lab_symbolic
    PhotoTaskRouter.Tool.ROOTS->R.string.ux_precision_roots
    PhotoTaskRouter.Tool.INVERSE->R.string.ux_lab_inverse
    PhotoTaskRouter.Tool.SVD->R.string.ux_spectral_svd
    PhotoTaskRouter.Tool.PINV->R.string.ux_large_pinv
    PhotoTaskRouter.Tool.PCA->R.string.ux_large_pca
    PhotoTaskRouter.Tool.CHOLESKY->R.string.ux_large_cholesky
    PhotoTaskRouter.Tool.COMPLEX_SYSTEM->R.string.ux_new_complex_system
    PhotoTaskRouter.Tool.MATRIX_PRODUCT->R.string.ux_large_large_product
    PhotoTaskRouter.Tool.SPARSE->R.string.ux_sparse_sparse
    PhotoTaskRouter.Tool.STATISTICS->R.string.ux_inference_ttest
    PhotoTaskRouter.Tool.LAPLACE->R.string.ux_new_laplace_finite
    PhotoTaskRouter.Tool.Z_TRANSFORM->R.string.ux_new_z_finite
    PhotoTaskRouter.Tool.GRAPH->R.string.ux_photo_graph
    PhotoTaskRouter.Tool.LATEX->R.string.ux_large_latex
}
@Composable internal fun PhotoSmartPanel(enabled:Boolean,onRun:(PhotoTaskRouter.Route)->Unit){
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var text by rememberSaveable{mutableStateOf("")}
    var matrices by remember{mutableStateOf(emptyList<String>())}
    var blocks by remember{mutableStateOf(emptyList<String>())}
    var neural by rememberSaveable{mutableStateOf(false)}
    var interpretation by remember{mutableStateOf<PhotoTaskRouter.Route?>(null)}
    var interpretedSource by remember{mutableStateOf("")}
    var neuralText by remember{mutableStateOf<String?>(null)}
    var neuralUnavailable by remember{mutableStateOf(false)}
    var enhance by rememberSaveable{mutableStateOf(false)}
    var alternatives by remember{mutableStateOf(emptyList<String>())}
    var manual by rememberSaveable{mutableStateOf<String?>(null)}
    var prepared by rememberSaveable{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var failed by remember{mutableStateOf(false)}
    var empty by remember{mutableStateOf(false)}
    var pending by rememberSaveable{mutableStateOf<String?>(null)}
    var job by remember{mutableStateOf<Job?>(null)}
    var menu by remember{mutableStateOf(false)}
    val directory=remember(context){File(context.cacheDir,"photo-scan")}
    fun file(name:String?):File?=name?.takeIf{it.matches(Regex("scan-[a-f0-9-]{36}\\.jpg"))}?.let{File(directory,it)}
    fun recognize(uri:Uri,owned:File?=null){
        if(busy){owned?.delete();return}
        busy=true;failed=false;empty=false;text="";manual=null;prepared="";alternatives=emptyList();blocks=emptyList()
        val improve=enhance;val useNeural=neural
        neuralText=null;neuralUnavailable=false;matrices=emptyList();interpretation=null;interpretedSource=""
        job=scope.launch{
            try{
                val found=PhotoOcr.read(context.contentResolver,uri,improve)
                ensureActive();text=found.text;alternatives=found.candidates;blocks=found.exercises;matrices=found.matrices;empty=found.text.isBlank()
                if(useNeural){val candidate=NeuralPhoto.transcribe(context.contentResolver,uri);ensureActive();neuralText=candidate;neuralUnavailable=candidate==null}
            }catch(e:CancellationException){throw e}catch(e:Exception){failed=true}
            finally{owned?.delete();busy=false}
        }
    }
    val capture=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){success->
        val f=file(pending);pending=null
        if(success&&f!=null&&f.isFile&&f.length()>0){
            try{recognize(FileProvider.getUriForFile(context,context.packageName+".photo",f),f)}catch(e:Exception){f.delete();failed=true}
        }else {f?.delete();if(success)failed=true}
    }
    fun launchCamera(){
        if(busy||pending!=null)return
        try{
            check(directory.mkdirs()||directory.isDirectory)
            // Clean abandoned captures from interrupted sessions, not current captures.
            directory.listFiles()?.filter{it.name.startsWith("scan-")&&System.currentTimeMillis()-it.lastModified()>86_400_000L}?.forEach{it.delete()}
            val f=File(directory,"scan-"+UUID.randomUUID()+".jpg")
            check(f.createNewFile());pending=f.name
            capture.launch(FileProvider.getUriForFile(context,context.packageName+".photo",f))
        }catch(e:Exception){file(pending)?.delete();pending=null;failed=true}
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted&&enabled)launchCamera()else failed=true}
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)recognize(uri)}
    val detected by produceState<Pair<String,PhotoTaskRouter.Route?>?>(null,text){
        val current=text;value=null;delay(150)
        value=current to withContext(Dispatchers.Default){runCatching{PhotoTaskRouter.detect(current)}.getOrNull()}
    }
    val route=detected?.takeIf{it.first==text}?.second
    val selected=manual?.let{runCatching{PhotoTaskRouter.Tool.valueOf(it)}.getOrNull()}?:route?.tool
    val input=if(manual!=null)prepared else route?.input.orEmpty()
    Text(stringResource(R.string.ux_photo_intro),style=MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Button(enabled=enabled&&!busy&&pending==null,onClick={
            failed=false
            if(context.checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)launchCamera()
            else permission.launch(Manifest.permission.CAMERA)
        }){Text(stringResource(R.string.camera_capture))}
        OutlinedButton(enabled=!busy&&pending==null,onClick={try{gallery.launch("image/*")}catch(e:Exception){failed=true}}){Text(stringResource(R.string.ux_photo_gallery))}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Checkbox(checked=enhance,onCheckedChange={enhance=it},enabled=!busy)
        Text(stringResource(R.string.ux_next_contrast))
    }
    if(BuildConfig.LOCAL_AI_INCLUDED){
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Checkbox(checked=neural,onCheckedChange={neural=it},enabled=!busy)
            Text(stringResource(R.string.ux_neural_photo))
        }
        if(neuralUnavailable)Text(stringResource(R.string.ux_neural_unavailable),style=MaterialTheme.typography.bodySmall)
        neuralText?.let{candidate->
            OutlinedCard(Modifier.fillMaxWidth()){
                Column(Modifier.padding(8.dp)){
                    Text(stringResource(R.string.ux_neural_review))
                    Text(candidate,maxLines=12)
                    TextButton(enabled=!busy,onClick={
                        text=candidate;manual=null;prepared="";empty=false
                        blocks=PhotoTaskRouter.exercises(listOf(candidate));alternatives=emptyList()
                    }){Text(stringResource(R.string.ux_neural_use))}
                }
            }
        }
    }
    if(matrices.isNotEmpty()){
        Text(stringResource(R.string.ux_matrix_candidate),style=MaterialTheme.typography.bodySmall)
        matrices.forEach{matrix->OutlinedButton(enabled=!busy,onClick={
            text=matrix;manual=null;prepared="";empty=false;alternatives=emptyList()
        },modifier=Modifier.fillMaxWidth()){Text(matrix,maxLines=8)}}
    }
    if(blocks.size>1){
        Text(stringResource(R.string.ux_next_blocks))
        blocks.forEachIndexed{i,block->OutlinedButton(enabled=!busy,onClick={text=block;manual=null;prepared="";alternatives=emptyList()},modifier=Modifier.fillMaxWidth()){Text((i+1).toString()+". "+block.take(100))}}
    }
    if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}}
    if(failed||empty)Text(stringResource(if(empty)R.string.ux_photo_empty else R.string.ux_photo_error),color=MaterialTheme.colorScheme.error)
    OutlinedTextField(text,{text=it.take(6000);manual=null;prepared="";empty=false},enabled=!busy,label={Text(stringResource(R.string.ux_photo_recognized))},minLines=3,maxLines=8,modifier=Modifier.fillMaxWidth())
    if(alternatives.isNotEmpty()){
        Text(stringResource(R.string.ux_visual_candidate),style=MaterialTheme.typography.bodySmall)
        alternatives.forEach{candidate->OutlinedButton(enabled=!busy,onClick={text=candidate;manual=null;prepared="";alternatives=emptyList()},modifier=Modifier.fillMaxWidth()){Text(candidate)}}
    }
    if(text.isNotBlank()){
        if(BuildConfig.LOCAL_AI_INCLUDED){
            OutlinedButton(enabled=!busy&&text.length<=3000,onClick={
                val source=text;busy=true;interpretation=null;interpretedSource=source;neuralUnavailable=false
                job=scope.launch{
                    try{val r=LocalProblemInterpreter.propose(source);ensureActive();interpretation=r;neuralUnavailable=r==null}
                    catch(e:CancellationException){throw e}catch(e:Exception){neuralUnavailable=true}finally{busy=false}
                }
            },modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.ux_interpret_problem))}
            interpretation?.takeIf{interpretedSource==text}?.let{proposal->
                OutlinedCard(Modifier.fillMaxWidth()){
                    Column(Modifier.padding(8.dp)){
                        Text(stringResource(R.string.ux_interpret_review))
                        Text(stringResource(proposal.tool.label()))
                        Text(proposal.input)
                        TextButton(enabled=!busy,onClick={manual=proposal.tool.name;prepared=proposal.input;interpretation=null}){Text(stringResource(R.string.ux_neural_use))}
                    }
                }
            }
        }
        Text(stringResource(if(route==null)R.string.ux_photo_ambiguous else R.string.ux_photo_detected),style=MaterialTheme.typography.bodySmall)
        Box{
            OutlinedButton(enabled=!busy,onClick={menu=true},modifier=Modifier.fillMaxWidth()){Text(selected?.let{stringResource(it.label())}?:stringResource(R.string.ux_science_select))}
            DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                PhotoTaskRouter.Tool.entries.forEach{tool->DropdownMenuItem(text={Text(stringResource(tool.label()))},onClick={
                    prepared=route?.takeIf{it.tool==tool}?.input?:text;manual=tool.name;menu=false
                })}
            }
        }
        if(selected!=null){
            OutlinedTextField(input,{prepared=it.take(6000);manual=selected.name},enabled=!busy,label={Text(stringResource(R.string.ux_photo_prepared))},minLines=2,maxLines=8,modifier=Modifier.fillMaxWidth())
            Button(enabled=!busy&&input.isNotBlank(),onClick={onRun(PhotoTaskRouter.Route(selected,input))},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.ux_photo_execute))}
        }
    }
}
