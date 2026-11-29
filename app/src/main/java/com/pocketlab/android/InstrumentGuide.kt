package com.pocketlab.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.*

internal fun Instrument.guideId():Int=when(this){
    Instrument.ACCELEROMETER->R.string.guide_accelerometer
    Instrument.GYROSCOPE->R.string.guide_gyroscope
    Instrument.MAGNETOMETER->R.string.guide_magnetometer
    Instrument.LIGHT->R.string.guide_light
    Instrument.PRESSURE->R.string.guide_pressure
    Instrument.VIBRATION->R.string.guide_vibration
    Instrument.AUDIO_LEVEL->R.string.guide_audio_level
    Instrument.AUDIO_SPECTRUM->R.string.guide_audio_spectrum
    Instrument.INCLINATION->R.string.guide_inclination
    Instrument.COMPASS->R.string.guide_compass
    Instrument.PROXIMITY->R.string.guide_proximity
    Instrument.ALTITUDE->R.string.guide_altitude
    Instrument.GPS->R.string.guide_gps
    Instrument.WIFI->R.string.guide_wifi
    Instrument.TEMPERATURE->R.string.guide_temperature
    Instrument.HUMIDITY->R.string.guide_humidity
    Instrument.COLOR->R.string.guide_color
    Instrument.BLE->R.string.guide_ble
}
@Composable internal fun InstrumentGuide(instrument:Instrument,descriptor:SensorDescriptor?,settings:AcquisitionSettings){
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.sensor_guide),style=MaterialTheme.typography.titleLarge)
            Text(stringResource(instrument.guideId()))
            HelpCard(instrument.stepsId(),true)
            Text(stringResource(R.string.ux_example),style=MaterialTheme.typography.titleSmall)
            Text(stringResource(instrument.exampleId()),style=MaterialTheme.typography.bodyMedium)
            HorizontalDivider()
            Text(stringResource(R.string.sensor_unit)+": "+instrument.unit)
            val dimensions=if(instrument==Instrument.AUDIO_SPECTRUM)settings.fftSize/2+1 else instrument.dimensions
            Text(stringResource(R.string.sensor_channels)+": "+dimensions)
            Text(stringResource(R.string.sensor_requested_rate)+": "+(instrument.rate?.let{"$it Hz"}?:stringResource(R.string.sensor_variable_rate)))
            Text(stringResource(R.string.sensor_rate_hint),style=MaterialTheme.typography.bodySmall)
            if(descriptor?.available==true){
                if(descriptor.name.isNotBlank())Text(stringResource(R.string.sensor_hardware)+": "+descriptor.name)
                if(descriptor.vendor.isNotBlank())Text(stringResource(R.string.sensor_vendor)+": "+descriptor.vendor)
            }else Text(stringResource(R.string.sensor_missing_hint),color=MaterialTheme.colorScheme.error)
        }
    }
}
internal fun ExperimentPreset.labelId():Int=when(this){
    ExperimentPreset.MOTION->R.string.preset_motion
    ExperimentPreset.SOUND->R.string.preset_sound
    ExperimentPreset.ENVIRONMENT->R.string.preset_environment
    ExperimentPreset.ORIENTATION->R.string.preset_orientation
    ExperimentPreset.LIGHT_COMPARISON->R.string.preset_light
    ExperimentPreset.BAROMETRIC_HEIGHT->R.string.preset_height
    ExperimentPreset.WIFI_COVERAGE->R.string.preset_wifi
    ExperimentPreset.COLOR_COMPARISON->R.string.preset_color
    ExperimentPreset.PROXIMITY_TEST->R.string.ux_preset_proximity
    ExperimentPreset.TILT_TEST->R.string.ux_preset_tilt
    ExperimentPreset.ROTATION_TEST->R.string.ux_preset_rotation
    ExperimentPreset.GNSS_ACCURACY->R.string.ux_preset_gnss
    ExperimentPreset.MAGNETIC_FIELD->R.string.ux_preset_magfield
    ExperimentPreset.VIBRATION_TEST->R.string.ux_preset_vibration
}
@Composable internal fun PresetPanel(available:Set<Instrument>,enabled:Boolean,apply:(ExperimentPreset,Set<Instrument>)->Unit){
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(stringResource(R.string.experiment_presets),style=MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.preset_hint),style=MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.guided_experiment),style=MaterialTheme.typography.titleSmall)
            ExperimentPreset.entries.forEach{preset->
                val usable=preset.availableIn(available)
                Text(stringResource(preset.instructionsId()),style=MaterialTheme.typography.bodySmall)
                OutlinedButton(enabled=enabled&&usable.isNotEmpty(),onClick={apply(preset,usable)},modifier=Modifier.fillMaxWidth()){
                    Text(stringResource(preset.labelId())+" · "+usable.size+"/"+preset.instruments.size+" · "+preset.durationSeconds+" s")
                }
            }
        }
    }
}

internal fun ExperimentPreset.instructionsId():Int=when(this){
    ExperimentPreset.MOTION->R.string.guided_motion
    ExperimentPreset.SOUND->R.string.guided_sound
    ExperimentPreset.ENVIRONMENT->R.string.guided_environment
    ExperimentPreset.ORIENTATION->R.string.guided_orientation
    ExperimentPreset.LIGHT_COMPARISON->R.string.guided_light
    ExperimentPreset.BAROMETRIC_HEIGHT->R.string.guided_height
    ExperimentPreset.WIFI_COVERAGE->R.string.guided_wifi
    ExperimentPreset.COLOR_COMPARISON->R.string.guided_color
    ExperimentPreset.PROXIMITY_TEST->R.string.ux_guided_proximity
    ExperimentPreset.TILT_TEST->R.string.ux_guided_tilt
    ExperimentPreset.ROTATION_TEST->R.string.ux_guided_rotation
    ExperimentPreset.GNSS_ACCURACY->R.string.ux_guided_gnss
    ExperimentPreset.MAGNETIC_FIELD->R.string.ux_guided_magfield
    ExperimentPreset.VIBRATION_TEST->R.string.ux_guided_vibration
}
