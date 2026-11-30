package com.pocketlab.android

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.Instrument
import java.text.Normalizer
import java.util.Locale

internal val LocalAdvancedMode=staticCompositionLocalOf{false}

internal fun normalizedSearch(value:String):String=Normalizer.normalize(value,Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"),"").lowercase(Locale.ROOT).trim()

internal fun matchesSearch(query:String,vararg fields:String):Boolean {
    val tokens=normalizedSearch(query).split(Regex("\\s+")).filter{it.isNotBlank()}
    val haystack=normalizedSearch(fields.joinToString(" "))
    return tokens.all{it in haystack}
}

internal val scienceToolLabels=listOf(R.string.tool_calculator,R.string.tool_converter,R.string.tool_formulas,R.string.tool_stopwatch,R.string.tool_metronome,R.string.wave_generator,R.string.optical_distance,R.string.advanced_statistics,R.string.camera_lab,R.string.camera_inspection,R.string.video_lab,R.string.optical_extra,R.string.camera_controls,R.string.archive_verify,R.string.ux_math_advanced,R.string.ux_math_lab)
internal val scienceToolHelp=listOf(R.string.ux_tool_calculator,R.string.ux_tool_converter,R.string.ux_tool_formulas,R.string.ux_tool_stopwatch,R.string.ux_tool_metronome,R.string.ux_tool_wave,R.string.ux_tool_distance,R.string.ux_tool_stats,R.string.ux_tool_camera,R.string.ux_tool_inspection,R.string.ux_tool_video,R.string.ux_tool_optics,R.string.ux_tool_controls,R.string.ux_tool_archive,R.string.ux_math_help,R.string.ux_math_lab_help)

internal fun Instrument.exampleId():Int=when(this){
    Instrument.ACCELEROMETER->R.string.ux_example_accelerometer
    Instrument.GYROSCOPE->R.string.ux_example_gyroscope
    Instrument.MAGNETOMETER->R.string.ux_example_magnetometer
    Instrument.LIGHT->R.string.ux_example_light
    Instrument.PRESSURE->R.string.ux_example_pressure
    Instrument.VIBRATION->R.string.ux_example_vibration
    Instrument.AUDIO_LEVEL->R.string.ux_example_audio_level
    Instrument.AUDIO_SPECTRUM->R.string.ux_example_audio_spectrum
    Instrument.INCLINATION->R.string.ux_example_inclination
    Instrument.COMPASS->R.string.ux_example_compass
    Instrument.PROXIMITY->R.string.ux_example_proximity
    Instrument.ALTITUDE->R.string.ux_example_altitude
    Instrument.GPS->R.string.ux_example_gps
    Instrument.WIFI->R.string.ux_example_wifi
    Instrument.TEMPERATURE->R.string.ux_example_temperature
    Instrument.HUMIDITY->R.string.ux_example_humidity
    Instrument.COLOR->R.string.ux_example_color
    Instrument.BLE->R.string.ux_example_ble
}

internal fun Instrument.categoryId():Int=when(this){
    Instrument.ACCELEROMETER,Instrument.GYROSCOPE,Instrument.MAGNETOMETER,Instrument.VIBRATION,Instrument.INCLINATION,Instrument.COMPASS->R.string.ux_filter_motion
    Instrument.LIGHT,Instrument.COLOR,Instrument.PROXIMITY->R.string.ux_filter_optical
    Instrument.PRESSURE,Instrument.ALTITUDE,Instrument.TEMPERATURE,Instrument.HUMIDITY->R.string.ux_filter_environment
    Instrument.AUDIO_LEVEL,Instrument.AUDIO_SPECTRUM->R.string.ux_filter_audio
    Instrument.GPS,Instrument.WIFI,Instrument.BLE->R.string.ux_filter_connection
}

@Composable internal fun ModePanel(advanced:Boolean,choose:(Boolean)->Unit){
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(stringResource(R.string.ux_mode),style=MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                FilterChip(selected=!advanced,onClick={choose(false)},label={Text(stringResource(R.string.ux_beginner))})
                FilterChip(selected=advanced,onClick={choose(true)},label={Text(stringResource(R.string.ux_advanced))})
            }
            Text(stringResource(if(advanced)R.string.ux_advanced_desc else R.string.ux_beginner_desc),style=MaterialTheme.typography.bodyMedium)
        }
    }
}

private data class HelpEntry(@StringRes val title:Int,@StringRes val detail:Int,val destination:Int=-1,val target:Int=-1)

@Composable internal fun OfflineHelpCenter(openInstrument:(Instrument)->Unit,openTool:(Int)->Unit,openPage:(Int)->Unit,openPermissions:()->Unit){
    var query by rememberSaveable{mutableStateOf("")}
    var category by rememberSaveable{mutableIntStateOf(0)}
    val context=LocalContext.current
    val manual=listOf(
        HelpEntry(R.string.explore,R.string.ux_measure_help,1),
        HelpEntry(R.string.title_studio,R.string.ux_studio_intro,2),
        HelpEntry(R.string.nav_sessions,R.string.ux_sessions_intro,3),
        HelpEntry(R.string.radio_tools,R.string.ux_network_link,4),
        HelpEntry(R.string.settings,R.string.ux_calibration_help,7),
        HelpEntry(R.string.external_devices,R.string.ux_start_ble,8),
        HelpEntry(R.string.hardware_details,R.string.hardware_hint,6)
    )
    val instruments=Instrument.entries.mapIndexed{index,i->HelpEntry(i.labelId(),i.guideId(),1,index)}
    val tools=scienceToolLabels.mapIndexed{index,title->HelpEntry(title,scienceToolHelp[index],5,index)}
    val glossary=listOf(HelpEntry(R.string.ux_gloss_hz,R.string.ux_gloss_hz_desc),HelpEntry(R.string.ux_gloss_db,R.string.ux_gloss_db_desc),HelpEntry(R.string.ux_gloss_rssi,R.string.ux_gloss_rssi_desc),HelpEntry(R.string.ux_gloss_fft,R.string.ux_gloss_fft_desc),HelpEntry(R.string.ux_gloss_rms,R.string.ux_gloss_rms_desc),HelpEntry(R.string.ux_gloss_uncertainty,R.string.ux_gloss_uncertainty_desc),HelpEntry(R.string.ux_gloss_corr,R.string.ux_gloss_corr_desc),HelpEntry(R.string.ux_gloss_ble,R.string.ux_gloss_ble_desc),HelpEntry(R.string.ux_gloss_rgb,R.string.ux_gloss_rgb_desc),HelpEntry(R.string.ux_gloss_gnss,R.string.ux_gloss_gnss_desc),HelpEntry(R.string.ux_gloss_cal,R.string.ux_gloss_cal_desc),HelpEntry(R.string.ux_gloss_lux,R.string.ux_gloss_lux_desc))
    val troubleshooting=listOf(HelpEntry(R.string.ux_faq_permission,R.string.ux_faq_permission_desc),HelpEntry(R.string.ux_faq_sensor,R.string.ux_faq_sensor_desc),HelpEntry(R.string.ux_faq_save,R.string.ux_faq_save_desc),HelpEntry(R.string.ux_faq_network,R.string.ux_faq_network_desc),HelpEntry(R.string.ux_faq_thermal,R.string.ux_faq_thermal_desc))
    val groups=listOf(manual,instruments,tools,glossary,troubleshooting)
    val titles=listOf(R.string.ux_help_manual,R.string.ux_help_instruments,R.string.ux_help_tools,R.string.ux_help_glossary,R.string.ux_help_troubleshoot)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(stringResource(R.string.ux_help_offline),style=MaterialTheme.typography.bodyMedium)
        OutlinedTextField(query,{query=it.take(100)},label={Text(stringResource(R.string.ux_search_help))},singleLine=true,keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),modifier=Modifier.fillMaxWidth())
        var expanded by remember{mutableStateOf(false)}
        OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()){
            Text(if(category==0)stringResource(R.string.ux_filter_all) else stringResource(titles[category-1]))
        }
        Box{
            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
                DropdownMenuItem(text={Text(stringResource(R.string.ux_filter_all))},onClick={category=0;expanded=false})
                titles.forEachIndexed{index,title->DropdownMenuItem(text={Text(stringResource(title))},onClick={category=index+1;expanded=false})}
            }
        }
        val filtered=groups.mapIndexed{index,entries->
            if(category!=0&&category!=index+1)emptyList() else entries.filter{matchesSearch(query,context.getString(it.title),context.getString(it.detail))}
        }
        if(filtered.all{it.isEmpty()})Text(stringResource(R.string.no_results))
        filtered.forEachIndexed{index,entries->
            if(entries.isNotEmpty()){
                Text(stringResource(titles[index]),style=MaterialTheme.typography.titleLarge)
                entries.forEach{entry->
                    key(entry.title){
                        var open by rememberSaveable{mutableStateOf(false)}
                        OutlinedCard(Modifier.fillMaxWidth()){
                            Column(Modifier.padding(10.dp)){
                                TextButton(onClick={open=!open},modifier=Modifier.fillMaxWidth()){
                                    Text(stringResource(entry.title)+if(open)"  −" else "  +")
                                }
                                if(open){
                                    Text(stringResource(entry.detail),style=MaterialTheme.typography.bodyMedium)
                                    if(index==1&&entry.target>=0)Text(stringResource(Instrument.entries[entry.target].stepsId()),style=MaterialTheme.typography.bodyMedium)
                                    if(entry.title==R.string.ux_faq_permission)TextButton(onClick=openPermissions){Text(stringResource(R.string.ux_open_android_settings))}
                                    if(entry.destination>=0)TextButton(onClick={
                                        when(index){1->openInstrument(Instrument.entries[entry.target]);2->openTool(entry.target);else->openPage(entry.destination)}
                                    }){Text(stringResource(R.string.ux_help_open))}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
