package com.pocketlab.android

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    TextButton(onClick={
        try{context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,text)},null))}
        catch(e:Exception){failed=true}
    }){Text("⇧ "+stringResource(R.string.ux_calc_share))}
    if(failed)Text(stringResource(R.string.ux_math_invalid),color=MaterialTheme.colorScheme.error)
}

@Composable internal fun CalculatorLibrary(expression:String,onRestore:(String,String?,String?)->Unit,revision:Int,enabled:Boolean){
    val context=LocalContext.current
    val dao=remember(context){CalculatorDatabase.get(context).dao()}
    val scope=rememberCoroutineScope()
    var expanded by remember{mutableStateOf(false)}
    var history by remember{mutableStateOf(emptyList<CalculationRecord>())}
    var formulas by remember{mutableStateOf(emptyList<FormulaRecord>())}
    var title by remember{mutableStateOf("")}
    var failed by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    suspend fun refresh(){history=dao.history();formulas=dao.formulas()}
    LaunchedEffect(expanded,revision){
        if(expanded)try{refresh()}catch(e:CancellationException){throw e}catch(e:Exception){failed=true}
    }
    fun change(action:suspend ()->Unit){
        if(busy)return
        busy=true;failed=false
        scope.launch{try{action();refresh()}catch(e:CancellationException){throw e}catch(e:Exception){failed=true}finally{busy=false}}
    }
    OutlinedButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.ux_calc_library)+(if(expanded)" ▴" else " ▾"))}
    if(!expanded)return
    Text(stringResource(R.string.ux_calc_favorites),style=MaterialTheme.typography.titleMedium)
    OutlinedTextField(title,{title=it.take(80)},label={Text(stringResource(R.string.ux_calc_name))},singleLine=true,modifier=Modifier.fillMaxWidth())
    Button(enabled=enabled&&!busy&&title.isNotBlank()&&expression.isNotBlank()&&formulas.size<50,onClick={
        val row=FormulaRecord(title=title.trim(),expression=expression)
        change{dao.saveFormula(row);title=""}
    }){Text(stringResource(R.string.ux_calc_save))}
    formulas.take(50).forEach{row->
        Row(Modifier.fillMaxWidth()){
            TextButton(enabled=enabled&&!busy,onClick={onRestore(row.expression,null,null)},modifier=Modifier.weight(1f)){Text(row.title+" · "+row.expression,maxLines=2)}
            TextButton(enabled=!busy,onClick={change{dao.removeFormula(row.id)}}){Text("×")}
        }
    }
    Text(stringResource(R.string.ux_math_history)+" ("+history.size+")",style=MaterialTheme.typography.titleMedium)
    history.take(100).forEach{row->
        OutlinedCard(Modifier.fillMaxWidth()){
            Column(Modifier.padding(8.dp)){
                Text(row.result,maxLines=4)
                TextButton(enabled=enabled&&!busy,onClick={onRestore(row.expression,row.x,row.y)}){Text(stringResource(R.string.ux_calc_restore))}
                ShareCalculation(row.result)
            }
        }
    }
    TextButton(enabled=!busy&&history.isNotEmpty(),onClick={confirm=true}){Text(stringResource(R.string.ux_math_clear))}
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(stringResource(R.string.ux_math_clear))},confirmButton={TextButton(onClick={confirm=false;change{dao.clearHistory()}}){Text(stringResource(R.string.ux_math_clear))}},dismissButton={TextButton(onClick={confirm=false}){Text(stringResource(R.string.cancel))}})
    if(failed)Text(stringResource(R.string.ux_calc_storage_error),color=MaterialTheme.colorScheme.error)
}
