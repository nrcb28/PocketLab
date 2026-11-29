package com.pocketlab.android

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable internal fun HelpCard(@StringRes detail:Int, expandedInitially:Boolean=false){
    var expanded by rememberSaveable(detail){mutableStateOf(expandedInitially)}
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
        Column(Modifier.padding(12.dp)){
            TextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){
                Text(stringResource(R.string.ux_help_title)+if(expanded)"  −" else "  +")
            }
            if(expanded)Text(stringResource(detail),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable internal fun HomeAction(@StringRes title:Int,@StringRes description:Int,onClick:()->Unit){
    Card(onClick=onClick,modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(stringResource(title),style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
            Text(stringResource(description),style=MaterialTheme.typography.bodyMedium)
        }
    }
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
