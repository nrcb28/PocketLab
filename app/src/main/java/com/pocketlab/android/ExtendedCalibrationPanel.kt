package com.pocketlab.android
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.*
import com.pocketlab.android.data.CalibrationHistory
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable internal fun ExtendedCalibrationPanel(state:PocketLabViewModel.ExtendedUi,cfg:AcquisitionSettings,inventory:List<SensorDescriptor>,enabled:Boolean,
    select:(ExtendedCalibration.Mode,Instrument)->Unit,capture:(Double?)->Unit,cancel:()->Unit,apply:(Boolean)->Unit){
    var ref by rememberSaveable(state.instrument){mutableStateOf("")}
    var applyScale by remember(state.result){mutableStateOf(false)}
    val available=inventory.filter{it.available}.map{it.instrument}.toSet()
    val eligible=when(state.mode){
        ExtendedCalibration.Mode.SIX_FACE->setOf(Instrument.ACCELEROMETER)
        ExtendedCalibration.Mode.MAGNETIC->setOf(Instrument.MAGNETOMETER)
        ExtendedCalibration.Mode.REFERENCE->ExtendedCalibration.references
    }.intersect(available)
    fun fmt(v:List<Float>)=v.joinToString(" / "){String.format(Locale.ROOT,"%.4f",it)}
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.ux_ext_cal),style=MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.ux_ext_limit),style=MaterialTheme.typography.bodyMedium)
            ExtendedCalibration.Mode.entries.forEach{mode->
                val candidates=when(mode){ExtendedCalibration.Mode.SIX_FACE->setOf(Instrument.ACCELEROMETER);ExtendedCalibration.Mode.MAGNETIC->setOf(Instrument.MAGNETOMETER);ExtendedCalibration.Mode.REFERENCE->ExtendedCalibration.references}
                FilterChip(selected=state.mode==mode,enabled=enabled,onClick={select(mode,candidates.firstOrNull{it in available}?:candidates.first())},label={Text(stringResource(when(mode){ExtendedCalibration.Mode.SIX_FACE->R.string.ux_ext_six;ExtendedCalibration.Mode.MAGNETIC->R.string.ux_ext_mag;ExtendedCalibration.Mode.REFERENCE->R.string.ux_ext_ref}))})
            }
            if(eligible.isEmpty()){Text(stringResource(R.string.ux_ext_no_sensor));return@Column}
            if(state.mode==ExtendedCalibration.Mode.REFERENCE)eligible.forEach{i->FilterChip(selected=i==state.instrument,enabled=enabled,onClick={select(state.mode,i)},label={Text(stringResource(i.labelId()))})}
            Text(stringResource(when(state.mode){ExtendedCalibration.Mode.SIX_FACE->R.string.ux_ext_face;ExtendedCalibration.Mode.MAGNETIC->R.string.ux_ext_rotate;ExtendedCalibration.Mode.REFERENCE->R.string.ux_ext_reference}))
            if(state.mode==ExtendedCalibration.Mode.SIX_FACE){
                Text(stringResource(R.string.ux_ext_completed)+": "+state.faces.size+"/6")
                LinearProgressIndicator(progress={state.faces.size/6f},modifier=Modifier.fillMaxWidth())
                listOf(R.string.ux_ext_face_xp,R.string.ux_ext_face_xn,R.string.ux_ext_face_yp,R.string.ux_ext_face_yn,R.string.ux_ext_face_zp,R.string.ux_ext_face_zn).getOrNull(state.faces.size)?.let{id->Text(stringResource(id),style=MaterialTheme.typography.titleMedium)}
            }
            if(state.mode==ExtendedCalibration.Mode.REFERENCE)OutlinedTextField(ref,{ref=it.take(20)},label={Text(stringResource(R.string.ux_ext_reference_value)+" · "+state.instrument.unit)},singleLine=true,enabled=enabled,modifier=Modifier.fillMaxWidth())
            if(state.running){LinearProgressIndicator(Modifier.fillMaxWidth());Text(stringResource(R.string.samples)+": "+state.count)}
            else if(state.faces.size<6){
                val number=ref.replace(',','.').toDoubleOrNull()
                val refValid=state.mode!=ExtendedCalibration.Mode.REFERENCE||(number!=null&&ExtendedCalibration.referenceRange(state.instrument)?.contains(number)==true)
                Button(enabled=enabled&&state.instrument in eligible&&refValid,onClick={capture(number)}){Text(stringResource(R.string.ux_ext_capture))}
            }
            state.result?.let{r->
                val status=when(r.status){ExtendedCalibration.Status.ACCEPTABLE->R.string.ux_auto_cal_ok;ExtendedCalibration.Status.INVALID->R.string.ux_auto_cal_invalid;ExtendedCalibration.Status.INSUFFICIENT->R.string.ux_auto_cal_insufficient;ExtendedCalibration.Status.QUALITY->R.string.ux_auto_cal_quality;ExtendedCalibration.Status.UNSTABLE->R.string.ux_auto_cal_unstable;ExtendedCalibration.Status.COVERAGE->R.string.ux_ext_coverage;ExtendedCalibration.Status.EXCESSIVE->R.string.ux_auto_cal_excess}
                Text(stringResource(status))
                if(r.status==ExtendedCalibration.Status.ACCEPTABLE&&r.offsets.isNotEmpty()){
                    Text(stringResource(R.string.ux_auto_cal_new)+": "+fmt(r.offsets))
                    cfg.offsets[state.instrument]?.let{old->Text(stringResource(R.string.ux_ext_drift)+": "+fmt(r.offsets.mapIndexed{a,v->v-old[a]}))}
                    if(r.scale.isNotEmpty()){
                        Text(stringResource(R.string.ux_scale_estimate)+": "+fmt(r.scale))
                        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Checkbox(checked=applyScale,onCheckedChange={applyScale=it},enabled=enabled);Text(stringResource(R.string.ux_scale_choice),modifier=Modifier.weight(1f))}
                        Text(stringResource(R.string.ux_scale_explain),style=MaterialTheme.typography.bodySmall)
                    }
                    Button(enabled=enabled&&state.baseline==cfg,onClick={apply(applyScale&&r.scale.isNotEmpty())}){Text(stringResource(R.string.ux_auto_cal_apply))}
                }
            }
            if(state.running||state.faces.isNotEmpty()||state.result!=null)TextButton(onClick=cancel){Text(stringResource(R.string.ux_auto_cal_discard))}
        }
    }
}
@Composable internal fun CalibrationHistoryPanel(entries:List<CalibrationHistory.Entry>,last:Long,enabled:Boolean,restore:(CalibrationHistory.Entry)->Unit){
    var selected by remember{mutableStateOf<CalibrationHistory.Entry?>(null)}
    val dates=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT)
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.ux_ext_history),style=MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.ux_ext_history_desc))
            Text(if(last>0)stringResource(R.string.ux_ext_recent)+": "+dates.format(Date(last)) else stringResource(R.string.ux_ext_no_date))
            if(last>0&&System.currentTimeMillis()-last>=30L*86400000L)Text(stringResource(R.string.ux_ext_due),color=MaterialTheme.colorScheme.tertiary)
            if(entries.isEmpty())Text(stringResource(R.string.ux_ext_empty))
            entries.forEach{entry->
                HorizontalDivider()
                Text(dates.format(Date(entry.time))+" · "+entry.offsets.size)
                entry.offsets.forEach{(i,v)->Text(stringResource(i.labelId())+": "+v.joinToString(" / "),style=MaterialTheme.typography.bodySmall)}
                entry.scale?.let{Text(stringResource(R.string.ux_scale_history)+": "+it.joinToString(" / "),style=MaterialTheme.typography.bodySmall)}
                OutlinedButton(enabled=enabled,onClick={selected=entry}){Text(stringResource(R.string.ux_ext_restore))}
            }
        }
    }
    selected?.let{entry->AlertDialog(onDismissRequest={selected=null},title={Text(stringResource(R.string.ux_ext_restore))},text={Text(stringResource(R.string.ux_ext_restore_confirm))},confirmButton={TextButton(enabled=enabled,onClick={selected=null;restore(entry)}){Text(stringResource(R.string.ux_ext_restore))}},dismissButton={TextButton(onClick={selected=null}){Text(stringResource(R.string.cancel))}})}
}

@Composable internal fun VerificationPanel(dates:Map<Instrument,Long>,inventory:List<SensorDescriptor>){
    val supported=AutoCalibration.supported+Instrument.MAGNETOMETER+ExtendedCalibration.references
    val now=System.currentTimeMillis()
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(stringResource(R.string.ux_verify_title),style=MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ux_verify_desc),style=MaterialTheme.typography.bodySmall)
            inventory.filter{it.available&&it.instrument in supported}.forEach{d->
                val date=dates[d.instrument]
                val due=date==null||now-date>=30L*86400000L
                Text(stringResource(d.instrument.labelId()),style=MaterialTheme.typography.titleSmall)
                Text(stringResource(if(date==null)R.string.ux_verify_never else if(due)R.string.ux_verify_due else R.string.ux_verify_recent)+(date?.let{" · "+DateFormat.getDateInstance().format(Date(it))}?:""),style=MaterialTheme.typography.bodySmall)
            }
        }
    }
}
