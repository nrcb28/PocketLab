package com.pocketlab.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.*

internal fun LabAdvisor.Difficulty.labelId():Int=when(this){
    LabAdvisor.Difficulty.BASIC->R.string.ux_level_basic
    LabAdvisor.Difficulty.INTERMEDIATE->R.string.ux_level_intermediate
    LabAdvisor.Difficulty.ADVANCED->R.string.ux_level_advanced
}

private fun LabAdvisor.Finding.labelId():Int=when(this){
    LabAdvisor.Finding.NO_DATA->R.string.ux_advisor_no_data
    LabAdvisor.Finding.NON_FINITE->R.string.ux_advisor_non_finite
    LabAdvisor.Finding.LOW_QUALITY->R.string.ux_advisor_low_quality
    LabAdvisor.Finding.UNKNOWN_QUALITY->R.string.ux_advisor_unknown_quality
    LabAdvisor.Finding.SEQUENCE_GAPS->R.string.ux_advisor_gaps
    LabAdvisor.Finding.CLIPPING->R.string.ux_advisor_clipping
    LabAdvisor.Finding.NO_RATE->R.string.ux_advisor_rate
    LabAdvisor.Finding.LIMITED_SAMPLE->R.string.ux_advisor_short
    LabAdvisor.Finding.NO_FLAGS->R.string.ux_advisor_no_flags
}

@Composable internal fun AdvisorFindings(reading:Reading?){
    val findings=LabAdvisor.assess(reading?.let{LabAdvisor.Snapshot(it.count,it.values,it.quality,it.dropped,it.clipped,it.rate)})
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(stringResource(R.string.ux_advisor_limit),style=MaterialTheme.typography.bodySmall)
        findings.forEach{finding->Text("• "+stringResource(finding.labelId()),style=MaterialTheme.typography.bodyMedium)}
    }
}

@Composable internal fun RecommendedExperiments(available:Set<Instrument>,enabled:Boolean,apply:(ExperimentPreset,Set<Instrument>)->Unit){
    var level by rememberSaveable{mutableIntStateOf(-1)}
    var partial by rememberSaveable{mutableStateOf(false)}
    val filter=LabAdvisor.Difficulty.entries.getOrNull(level)
    val recommendations=LabAdvisor.recommend(available,filter,partial)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(stringResource(R.string.ux_recommended),style=MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.ux_recommended_desc),style=MaterialTheme.typography.bodySmall)
        var expanded by remember{mutableStateOf(false)}
        Box{
            OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()){
                Text(stringResource(R.string.ux_level)+": "+stringResource(filter?.labelId()?:R.string.ux_filter_all))
            }
            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
                DropdownMenuItem(text={Text(stringResource(R.string.ux_filter_all))},onClick={level=-1;expanded=false})
                LabAdvisor.Difficulty.entries.forEach{d->DropdownMenuItem(text={Text(stringResource(d.labelId()))},onClick={level=d.ordinal;expanded=false})}
            }
        }
        FilterChip(selected=partial,onClick={partial=!partial},label={Text(stringResource(R.string.ux_partial_presets))})
        if(recommendations.isEmpty())Text(stringResource(R.string.ux_no_preset))
        recommendations.forEach{r->
            OutlinedCard(Modifier.fillMaxWidth()){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text(stringResource(r.preset.labelId()),style=MaterialTheme.typography.titleMedium)
                    Text(stringResource(LabAdvisor.difficulty(r.preset).labelId())+" · "+r.preset.durationSeconds+" s · "+r.usable.size+"/"+r.preset.instruments.size)
                    Text(stringResource(r.preset.instructionsId()),style=MaterialTheme.typography.bodyMedium)
                    if(r.complete)Text(stringResource(R.string.ux_preset_complete),style=MaterialTheme.typography.bodySmall)
                    else Text(stringResource(R.string.ux_missing_instruments)+": "+r.missing.map{stringResource(it.labelId())}.joinToString(", "),color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(enabled=enabled,onClick={apply(r.preset,r.usable)}){Text(stringResource(R.string.ux_prepare_preset))}
                }
            }
        }
    }
}

@Composable internal fun AvailabilityPanel(inventory:List<SensorDescriptor>,requirements:(Instrument)->Int,refresh:()->Unit,openPermissions:()->Unit,open:(Instrument)->Unit){
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(stringResource(R.string.ux_diagnosis),style=MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.ux_diagnosis_desc),style=MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick=refresh){Text(stringResource(R.string.ux_diag_refresh))}
        TextButton(onClick=openPermissions){Text(stringResource(R.string.ux_open_android_settings))}
        inventory.forEach{d->
            val status=if(!d.available)R.string.ux_diag_absent else requirements(d.instrument)
            OutlinedCard(onClick={open(d.instrument)},modifier=Modifier.fillMaxWidth()){
                Column(Modifier.padding(12.dp)){
                    Text(stringResource(d.instrument.labelId()),style=MaterialTheme.typography.titleMedium)
                    Text(stringResource(status),style=MaterialTheme.typography.bodySmall,color=if(status==R.string.ux_diag_absent)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable internal fun AssistantPanel(readings:Map<Instrument,Reading>,available:Set<Instrument>,enabled:Boolean,open:(Instrument)->Unit,apply:(ExperimentPreset,Set<Instrument>)->Unit,openCalculator:()->Unit,openLaboratory:()->Unit,openPhoto:()->Unit){
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(stringResource(R.string.ux_advisor_limit),style=MaterialTheme.typography.bodyMedium)
        MathPracticePanel(openCalculator,openLaboratory,openPhoto)
        GenerativeSciencePanel(readings,enabled)
        LocalQuestionPanel()
        if(readings.isEmpty())Text(stringResource(R.string.ux_advisor_no_data))
        readings.forEach{(instrument,reading)->
            OutlinedCard(Modifier.fillMaxWidth()){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text(stringResource(instrument.labelId()),style=MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.ux_advisor_last),style=MaterialTheme.typography.bodySmall)
                    AdvisorFindings(reading)
                    TextButton(onClick={open(instrument)}){Text(stringResource(R.string.ux_advisor_open_reading))}
                }
            }
        }
        RecommendedExperiments(available,enabled,apply)
    }
}

@Composable internal fun ShortcutPanel(modules:List<HomeModule>,selected:Set<Int>,choose:(Set<Int>)->Unit,open:(Int)->Unit){
    var editing by rememberSaveable{mutableStateOf(false)}
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.ux_shortcuts),style=MaterialTheme.typography.titleMedium)
            TextButton(onClick={editing=!editing}){Text(stringResource(R.string.ux_edit_shortcuts))}
            if(editing){
                Text(stringResource(R.string.ux_shortcuts_desc),style=MaterialTheme.typography.bodySmall)
                modules.forEach{m->Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                    val checked=m.page in selected
                    Checkbox(checked=checked,enabled=checked||selected.size<4,onCheckedChange={v->choose(if(v)selected+m.page else selected-m.page)})
                    Text(stringResource(m.title))
                }}
            }else{
                val shortcuts=modules.filter{it.page in selected}
                if(shortcuts.isEmpty())Text(stringResource(R.string.ux_shortcuts_empty))
                else HomeModules(shortcuts,open)
            }
        }
    }
}

@Composable private fun LocalQuestionPanel(){
    var query by rememberSaveable{mutableStateOf("")}
    var selected by rememberSaveable{mutableIntStateOf(-1)}
    val questions=listOf(
        R.string.ux_ask_cal to R.string.ux_auto_cal_desc,
        R.string.ux_ask_quality to R.string.ux_advisor_low_quality,
        R.string.ux_ask_save to R.string.ux_sessions_intro,
        R.string.ux_ask_fft to R.string.ux_gloss_fft_desc,
        R.string.ux_ask_wifi to R.string.ux_gloss_rssi_desc,
        R.string.ux_ask_precision to R.string.ux_gloss_uncertainty_desc,
        R.string.ux_ask_ble to R.string.ux_faq_network_desc
    )
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(stringResource(R.string.ux_ask_local),style=MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ux_ask_hint),style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(query,{query=it.take(100);selected=-1},label={Text(stringResource(R.string.ux_search_help))},modifier=Modifier.fillMaxWidth())
            val visible=questions.mapIndexedNotNull{index,pair->
                if(matchesSearch(query,stringResource(pair.first),stringResource(pair.second)))index else null
            }
            if(visible.isEmpty())Text(stringResource(R.string.ux_ask_no_match))
            visible.forEach{index->
                TextButton(onClick={selected=if(selected==index)-1 else index}){Text(stringResource(questions[index].first))}
                if(selected==index)Text(stringResource(questions[index].second))
            }
        }
    }
}
