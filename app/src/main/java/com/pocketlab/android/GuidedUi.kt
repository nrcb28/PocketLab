package com.pocketlab.android

import androidx.annotation.StringRes
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable internal fun HelpCard(@StringRes detail:Int, expandedInitially:Boolean=false){
    val advanced=LocalAdvancedMode.current
    var expanded by rememberSaveable(detail,advanced){mutableStateOf(expandedInitially&&!advanced)}
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
        Column(Modifier.padding(12.dp)){
            TextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){
                Text(stringResource(R.string.ux_help_title)+if(expanded)"  −" else "  +")
            }
            if(expanded)Text(stringResource(detail),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal data class HomeModule(@StringRes val title:Int,@StringRes val description:Int,@DrawableRes val icon:Int,val page:Int,val accent:Int=0)

@Composable internal fun LabIcon(@DrawableRes icon:Int,description:String?=null,modifier:Modifier=Modifier,tint:Color=MaterialTheme.colorScheme.primary){
    Icon(painterResource(icon),contentDescription=description,modifier=modifier,tint=tint)
}

@Composable internal fun IconTile(@DrawableRes icon:Int,accent:Int=0){
    val scheme=MaterialTheme.colorScheme
    val background=when(accent){1->scheme.secondaryContainer;2->scheme.tertiaryContainer;else->scheme.primaryContainer}
    Box(Modifier.size(42.dp).background(background,RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center){
        LabIcon(icon,modifier=Modifier.size(24.dp),tint=when(accent){1->scheme.onSecondaryContainer;2->scheme.onTertiaryContainer;else->scheme.onPrimaryContainer})
    }
}

@Composable internal fun HomeAction(module:HomeModule,modifier:Modifier=Modifier,onClick:()->Unit){
    OutlinedCard(onClick=onClick,modifier=modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.outlinedCardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                IconTile(module.icon,module.accent)
                Spacer(Modifier.weight(1f))
                LabIcon(R.drawable.ic_ux_chevron,modifier=Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stringResource(module.title),style=MaterialTheme.typography.titleMedium)
            Text(stringResource(module.description),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable internal fun HomeModules(modules:List<HomeModule>,open:(Int)->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val columns=if(maxWidth>=320.dp&&LocalDensity.current.fontScale<=1.15f)2 else 1
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            modules.chunked(columns).forEach{row->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    row.forEach{module->HomeAction(module,Modifier.weight(1f)){open(module.page)}}
                    repeat(columns-row.size){Spacer(Modifier.weight(1f))}
                }
            }
        }
    }
}

@Composable internal fun WelcomeCard(open:()->Unit){
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                LabIcon(R.drawable.ic_ux_help,modifier=Modifier.size(32.dp),tint=MaterialTheme.colorScheme.onPrimaryContainer)
                Text(stringResource(R.string.ux_welcome_title),style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(stringResource(R.string.ux_home_intro),color=MaterialTheme.colorScheme.onPrimaryContainer)
            Button(onClick=open){Text(stringResource(R.string.ux_tour_open))}
        }
    }
}

@Composable internal fun WelcomeTour(close:()->Unit,measure:()->Unit){
    var step by rememberSaveable{mutableIntStateOf(0)}
    val steps=listOf(R.string.ux_tour_step_measure,R.string.ux_tour_step_create,R.string.ux_tour_step_history,R.string.ux_tour_step_tools)
    AlertDialog(onDismissRequest=close,title={Text(stringResource(R.string.ux_welcome_title))},text={
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            LinearProgressIndicator(progress={(step+1f)/steps.size},modifier=Modifier.fillMaxWidth())
            Text("${step+1} / ${steps.size}",style=MaterialTheme.typography.labelMedium)
            Text(stringResource(steps[step]),style=MaterialTheme.typography.bodyLarge)
        }
    },confirmButton={TextButton(onClick={if(step<steps.lastIndex)step++ else measure()}){Text(stringResource(if(step<steps.lastIndex)R.string.ux_tour_next else R.string.explore))}},
    dismissButton={TextButton(onClick={if(step>0)step-- else close()}){Text(stringResource(if(step>0)R.string.ux_tour_back else R.string.cancel))}})
}

internal fun com.pocketlab.domain.Instrument.stepsId():Int=when(this){
    com.pocketlab.domain.Instrument.ACCELEROMETER->R.string.ux_steps_accelerometer
    com.pocketlab.domain.Instrument.GYROSCOPE->R.string.ux_steps_gyroscope
    com.pocketlab.domain.Instrument.MAGNETOMETER->R.string.ux_steps_magnetometer
    com.pocketlab.domain.Instrument.LIGHT->R.string.ux_steps_light
    com.pocketlab.domain.Instrument.PRESSURE->R.string.ux_steps_pressure
    com.pocketlab.domain.Instrument.VIBRATION->R.string.ux_steps_vibration
    com.pocketlab.domain.Instrument.AUDIO_LEVEL->R.string.ux_steps_audio_level
    com.pocketlab.domain.Instrument.AUDIO_SPECTRUM->R.string.ux_steps_audio_spectrum
    com.pocketlab.domain.Instrument.INCLINATION->R.string.ux_steps_inclination
    com.pocketlab.domain.Instrument.COMPASS->R.string.ux_steps_compass
    com.pocketlab.domain.Instrument.PROXIMITY->R.string.ux_steps_proximity
    com.pocketlab.domain.Instrument.ALTITUDE->R.string.ux_steps_altitude
    com.pocketlab.domain.Instrument.GPS->R.string.ux_steps_gps
    com.pocketlab.domain.Instrument.WIFI->R.string.ux_steps_wifi
    com.pocketlab.domain.Instrument.TEMPERATURE->R.string.ux_steps_temperature
    com.pocketlab.domain.Instrument.HUMIDITY->R.string.ux_steps_humidity
    com.pocketlab.domain.Instrument.COLOR->R.string.ux_steps_color
    com.pocketlab.domain.Instrument.BLE->R.string.ux_steps_ble
}
