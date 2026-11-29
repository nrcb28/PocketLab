package com.pocketlab.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.android.data.ProtocolStore
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import java.util.UUID

@Composable internal fun ProtocolPanel(title:String,selected:Set<Instrument>,plan:ExperimentPlan?,available:Set<Instrument>,enabled:Boolean,load:(UserProtocol)->Unit){
    val context=androidx.compose.ui.platform.LocalContext.current
    val store=remember(context){ProtocolStore(context)}
    var items by remember{mutableStateOf<List<UserProtocol>>(emptyList())}
    var loaded by remember{mutableStateOf(false)}
    var working by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf<Int?>(null)}
    var query by rememberSaveable{mutableStateOf("")}
    var pendingLoad by remember{mutableStateOf<UserProtocol?>(null)}
    var pendingDelete by remember{mutableStateOf<UserProtocol?>(null)}
    val scope=rememberCoroutineScope()
    LaunchedEffect(store){items=withContext(Dispatchers.IO){store.read()};loaded=true}
    fun persist(next:List<UserProtocol>){
        if(!enabled||working||!loaded)return
        working=true;message=null
        scope.launch{
            try{
                if(withContext(Dispatchers.IO){store.save(next)}){items=next;message=R.string.ux_protocol_saved}
                else message=R.string.ux_protocol_error
            }catch(e:CancellationException){throw e}
            catch(e:Exception){message=R.string.ux_protocol_error}
            finally{working=false}
        }
    }
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.ux_protocols),style=MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.ux_protocol_desc),style=MaterialTheme.typography.bodySmall)
            val valid=plan!=null&&title.isNotBlank()&&title.trim().length<=160&&selected.isNotEmpty()&&selected.all{it in available}
            Button(enabled=enabled&&loaded&&!working&&valid&&items.size<30,onClick={
                if(plan!=null)persist(listOf(UserProtocol(UUID.randomUUID().toString(),title.trim(),selected,plan))+items)
            }){Text(stringResource(R.string.ux_protocol_save))}
            if(!valid)Text(stringResource(R.string.ux_protocol_invalid),style=MaterialTheme.typography.bodySmall)
            if(items.size>=30)Text(stringResource(R.string.ux_protocol_limit))
            if(!loaded||working)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(loaded&&items.isEmpty())Text(stringResource(R.string.ux_protocol_empty))
            if(items.isNotEmpty())OutlinedTextField(query,{query=it.take(100)},label={Text(stringResource(R.string.ux_protocol_search))},singleLine=true,modifier=Modifier.fillMaxWidth())
            items.filter{matchesSearch(query,it.title,it.plan.description,it.plan.tags.joinToString(" "))}.forEach{p->
                HorizontalDivider()
                Text(p.title,style=MaterialTheme.typography.titleMedium)
                Text(p.instruments.map{stringResource(it.labelId())}.joinToString(", "),style=MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.planned_duration)+": "+p.plan.durationSeconds+" s")
                val missing=p.missing(available)
                if(missing.isNotEmpty())Text(stringResource(R.string.ux_protocol_unavailable),color=MaterialTheme.colorScheme.tertiary)
                OutlinedButton(enabled=enabled&&!working&&missing.isEmpty(),onClick={pendingLoad=p}){Text(stringResource(R.string.ux_protocol_load))}
                TextButton(enabled=enabled&&!working,onClick={pendingDelete=p}){Text(stringResource(R.string.ux_protocol_delete))}
            }
            message?.let{Text(stringResource(it))}
        }
    }
    pendingLoad?.let{p->AlertDialog(onDismissRequest={pendingLoad=null},title={Text(stringResource(R.string.ux_protocol_load))},text={Text(stringResource(R.string.ux_protocol_load_confirm))},confirmButton={TextButton(enabled=enabled&&p.missing(available).isEmpty(),onClick={pendingLoad=null;load(p)}){Text(stringResource(R.string.ux_protocol_load))}},dismissButton={TextButton(onClick={pendingLoad=null}){Text(stringResource(R.string.cancel))}})}
    pendingDelete?.let{p->AlertDialog(onDismissRequest={pendingDelete=null},title={Text(stringResource(R.string.ux_protocol_delete))},text={Text(stringResource(R.string.ux_protocol_delete_confirm))},confirmButton={TextButton(enabled=enabled&&!working,onClick={pendingDelete=null;persist(items.filterNot{it.id==p.id})}){Text(stringResource(R.string.ux_protocol_delete))}},dismissButton={TextButton(onClick={pendingDelete=null}){Text(stringResource(R.string.cancel))}})}
}
