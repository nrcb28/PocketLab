package com.pocketlab.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.*
import java.util.Locale

@Composable internal fun AutoCalibrationPanel(cfg:AcquisitionSettings,inventory:List<SensorDescriptor>,enabled:Boolean,
    state:PocketLabViewModel.AutoCalibrationUi,start:(Instrument)->Unit,cancel:()->Unit,apply:()->Unit,save:(AcquisitionSettings)->Unit){
    val instruments=inventory.filter{it.available&&it.instrument in AutoCalibration.supported}.map{it.instrument}
    var selectedName by rememberSaveable{mutableStateOf(instruments.firstOrNull()?.name.orEmpty())}
    val selected=instruments.firstOrNull{it.name==selectedName}?:instruments.firstOrNull()
    var reset by rememberSaveable{mutableStateOf(false)}
    val result=state.result?.takeIf{state.instrument==selected}
    fun format(values:List<Float>)=values.joinToString(" / "){String.format(Locale.ROOT,"%.4f",it)}
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.ux_auto_cal),style=MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.ux_auto_cal_desc))
            Text(stringResource(R.string.ux_auto_cal_limit),style=MaterialTheme.typography.bodySmall)
            if(selected==null){Text(stringResource(R.string.ux_auto_cal_none));return@Column}
            instruments.forEach{i->FilterChip(selected=i==selected,enabled=!state.running,onClick={selectedName=i.name;cancel()},label={Text(stringResource(i.labelId()))})}
            Text(stringResource(R.string.ux_auto_cal_pose))
            Text(stringResource(R.string.ux_auto_cal_reference)+": "+format(AutoCalibration.reference(selected))+" "+selected.unit)
            Text(stringResource(R.string.ux_auto_cal_old)+": "+(cfg.offsets[selected]?.let{format(it)}?:stringResource(R.string.ux_auto_cal_no_old)))
            if(selected==Instrument.ACCELEROMETER)Text(stringResource(R.string.ux_scale_reset_note),style=MaterialTheme.typography.bodySmall)
            if(state.running){
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(stringResource(R.string.ux_auto_cal_running)+" · "+state.count)
                OutlinedButton(onClick=cancel){Text(stringResource(R.string.cancel))}
            }else{
                Button(enabled=enabled,onClick={start(selected)}){Text(stringResource(R.string.ux_auto_cal_start))}
                if(state.failure)Text(stringResource(R.string.ux_auto_cal_failed),color=MaterialTheme.colorScheme.error)
                if(result!=null){
                    val label=when(result.status){
                        AutoCalibration.Status.ACCEPTABLE->R.string.ux_auto_cal_ok
                        AutoCalibration.Status.INSUFFICIENT->R.string.ux_auto_cal_insufficient
                        AutoCalibration.Status.INVALID,AutoCalibration.Status.UNSUPPORTED->R.string.ux_auto_cal_invalid
                        AutoCalibration.Status.QUALITY->R.string.ux_auto_cal_quality
                        AutoCalibration.Status.UNSTABLE->R.string.ux_auto_cal_unstable
                        AutoCalibration.Status.EXCESSIVE_OFFSET->R.string.ux_auto_cal_excess
                    }
                    Text(stringResource(label),color=if(result.status==AutoCalibration.Status.ACCEPTABLE)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    Text(stringResource(R.string.samples)+": "+result.count)
                    if(result.mean.isNotEmpty())Text(stringResource(R.string.ux_auto_cal_mean)+": "+format(result.mean))
                    if(result.deviation.isNotEmpty())Text(stringResource(R.string.ux_auto_cal_sd)+": "+format(result.deviation))
                    if(result.status==AutoCalibration.Status.ACCEPTABLE){
                        Text(stringResource(R.string.ux_auto_cal_new)+": "+format(result.offsets))
                        if(state.baseline!=cfg)Text(stringResource(R.string.ux_auto_cal_stale))
                        Button(enabled=enabled&&state.baseline==cfg,onClick=apply){Text(stringResource(R.string.ux_auto_cal_apply))}
                    }
                    TextButton(onClick=cancel){Text(stringResource(R.string.ux_auto_cal_discard))}
                }
                if(selected in cfg.offsets)TextButton(enabled=enabled,onClick={reset=true}){Text(stringResource(R.string.ux_auto_cal_reset))}
            }
            if(reset)AlertDialog(onDismissRequest={reset=false},title={Text(stringResource(R.string.ux_auto_cal_reset))},
                text={Text(stringResource(R.string.ux_auto_cal_reset_confirm))},
                confirmButton={TextButton(enabled=enabled,onClick={reset=false;cancel();save(cfg.copy(offsets=cfg.offsets-selected,accelerometerScale=if(selected==Instrument.ACCELEROMETER)null else cfg.accelerometerScale))}){Text(stringResource(R.string.ux_auto_cal_reset))}},
                dismissButton={TextButton(onClick={reset=false}){Text(stringResource(R.string.cancel))}})
        }
    }
}
