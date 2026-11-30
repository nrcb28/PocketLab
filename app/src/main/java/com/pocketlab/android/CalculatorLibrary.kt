package com.pocketlab.android

import android.content.Intent
import android.app.Activity
import com.pocketlab.domain.CalculationCsv
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.android.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable internal fun ShareCalculation(text:String){
    val context=LocalContext.current
    var failed by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    var pending by rememberSaveable{mutableStateOf<String?>(null)}
    var format by rememberSaveable{mutableStateOf("txt")}
    var writing by remember{mutableStateOf(false)}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        val data=pending;val kind=format;pending=null
        val uri=result.data?.data
        if(result.resultCode==Activity.RESULT_OK&&uri!=null&&data!=null){
            writing=true;scope.launch{
                try{withContext(Dispatchers.IO){
                    requireNotNull(context.contentResolver.openOutputStream(uri,"w")).use{out->
                        when(kind){
                            "pdf"->CalculationPdf.write(data,out)
                            "csv"->out.write(CalculationCsv.encode(data).toByteArray(Charsets.UTF_8))
                            else->out.write(data.toByteArray(Charsets.UTF_8))
                        }
                    }
                }}catch(e:CancellationException){throw e}catch(e:Exception){failed=true}finally{writing=false}
            }
        }
    }
    fun save(kind:String,mime:String){
        if(pending!=null||writing)return
        failed=false
        if(text.length>120000){failed=true;return}
        pending=text;format=kind
        try{export.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply{
            addCategory(Intent.CATEGORY_OPENABLE);type=mime;putExtra(Intent.EXTRA_TITLE,"pocketlab-calculo."+kind)
        })}catch(e:Exception){pending=null;failed=true}
    }
    TextButton(onClick={
        try{context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,text)},null))}
        catch(e:Exception){failed=true}
    }){SymbolLabel(LabSymbol.SHARE,stringResource(R.string.ux_calc_share))}
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        TextButton(enabled=pending==null&&!writing,onClick={save("txt","text/plain")}){SymbolLabel(LabSymbol.DOCUMENT,"TXT")}
        TextButton(enabled=pending==null&&!writing,onClick={save("csv","text/csv")}){SymbolLabel(LabSymbol.DOCUMENT,"CSV")}
        TextButton(enabled=pending==null&&!writing,onClick={save("pdf","application/pdf")}){SymbolLabel(LabSymbol.DOCUMENT,"PDF")}
    }
    if(failed)Text(stringResource(R.string.ux_math_invalid),color=MaterialTheme.colorScheme.error)
}

@Composable internal fun CalculatorLibrary(expression:String,onRestore:(String,String?,String?)->Unit,revision:Int,enabled:Boolean){
    val context=LocalContext.current
    val dao=remember(context){CalculatorDatabase.get(context).dao()}
    val scope=rememberCoroutineScope()
    var expanded by remember{mutableStateOf(false)}
    var history by remember{mutableStateOf(emptyList<CalculationRecord>())}
    var formulas by remember{mutableStateOf(emptyList<FormulaRecord>())}
    var title by rememberSaveable{mutableStateOf("")}
    var query by rememberSaveable{mutableStateOf("")}
    var selectedHistory by remember{mutableStateOf<CalculationRecord?>(null)}
    var failed by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var historyLimit by remember{mutableIntStateOf(10)}
    suspend fun refresh(){history=dao.history();formulas=dao.formulas()}
    LaunchedEffect(expanded,revision){
        if(expanded)try{refresh()}catch(e:CancellationException){throw e}catch(e:Exception){failed=true}
    }
    fun change(action:suspend ()->Unit){
        if(busy)return
        busy=true;failed=false
        scope.launch{try{action();refresh()}catch(e:CancellationException){throw e}catch(e:Exception){failed=true}finally{busy=false}}
    }
    OutlinedButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.ARCHIVE,stringResource(R.string.ux_calc_library)+(if(expanded)" ▴" else " ▾"))}
    if(!expanded)return
    SymbolHeading(LabSymbol.STAR,stringResource(R.string.ux_calc_favorites))
    OutlinedTextField(title,{title=it.take(80)},label={Text(stringResource(R.string.ux_calc_name))},singleLine=true,modifier=Modifier.fillMaxWidth())
    Button(enabled=enabled&&!busy&&title.isNotBlank()&&expression.isNotBlank()&&formulas.size<50,onClick={
        val row=FormulaRecord(title=title.trim(),expression=expression)
        change{dao.saveFormula(row);title=""}
    }){SymbolLabel(LabSymbol.SAVE,stringResource(R.string.ux_calc_save))}
    OutlinedTextField(query,{query=it.take(80);historyLimit=10},leadingIcon={SymbolIcon(LabSymbol.SEARCH)},label={Text(stringResource(R.string.ux_calc_search))},singleLine=true,modifier=Modifier.fillMaxWidth())
    val needle=query.trim()
    val filteredFormulas=remember(formulas,needle){formulas.filter{it.title.contains(needle,true)||it.expression.contains(needle,true)}}
    val filteredHistory=remember(history,needle){history.filter{it.expression.contains(needle,true)||it.result.contains(needle,true)}}
    filteredFormulas.forEach{row->
        Row(Modifier.fillMaxWidth()){
            TextButton(enabled=enabled&&!busy,onClick={onRestore(row.expression,null,null)},modifier=Modifier.weight(1f)){Text(row.title+" · "+row.expression,maxLines=2)}
            TextButton(enabled=!busy,onClick={change{dao.removeFormula(row.id)}}){SymbolIcon(LabSymbol.DELETE,stringResource(R.string.delete),Modifier.size(18.dp),LocalContentColor.current)}
        }
    }
    Text(stringResource(R.string.ux_math_history)+" ("+filteredHistory.size+"/"+history.size+")",style=MaterialTheme.typography.titleMedium)
    filteredHistory.take(historyLimit).forEach{row->key(row.id){
        OutlinedCard(Modifier.fillMaxWidth()){
            Column(Modifier.padding(8.dp)){
                Text(row.result,maxLines=4)
                TextButton(enabled=enabled&&!busy,onClick={onRestore(row.expression,row.x,row.y)}){SymbolLabel(LabSymbol.RESET,stringResource(R.string.ux_calc_restore))}
                TextButton(onClick={selectedHistory=row}){SymbolLabel(LabSymbol.DOCUMENT,stringResource(R.string.ux_calc_details))}
            }
        }
    }}
    if(filteredHistory.size>historyLimit)TextButton(onClick={historyLimit=(historyLimit+10).coerceAtMost(100)}){Text("+ 10")}
    TextButton(enabled=!busy&&history.isNotEmpty(),onClick={confirm=true}){Text(stringResource(R.string.ux_math_clear))}
    selectedHistory?.let{row->
        AlertDialog(onDismissRequest={selectedHistory=null},title={Text(row.expression)},text={Column{
            Text(row.result,maxLines=16)
            ShareCalculation(row.result)
        }},confirmButton={TextButton(enabled=!busy,onClick={selectedHistory=null;change{dao.removeHistory(row.id)}}){SymbolLabel(LabSymbol.DELETE,stringResource(R.string.ux_calc_delete_entry))}},dismissButton={TextButton(onClick={selectedHistory=null}){Text(stringResource(R.string.cancel))}})
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(stringResource(R.string.ux_math_clear))},confirmButton={TextButton(onClick={confirm=false;change{dao.clearHistory()}}){Text(stringResource(R.string.ux_math_clear))}},dismissButton={TextButton(onClick={confirm=false}){Text(stringResource(R.string.cancel))}})
    if(failed)Text(stringResource(R.string.ux_calc_storage_error),color=MaterialTheme.colorScheme.error)
}
