package com.pocketlab.android
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable internal fun EnergyPanel(eco:Boolean,choose:(Boolean)->Unit){
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(stringResource(R.string.ux_performance_title),style=MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.ux_performance_desc))
            Row(verticalAlignment=Alignment.CenterVertically){
                Text(stringResource(R.string.ux_performance_eco),modifier=Modifier.weight(1f))
                Switch(checked=eco,onCheckedChange=choose)
            }
            Text(stringResource(if(eco)R.string.ux_performance_saving else R.string.ux_performance_normal),style=MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.ux_performance_adaptive),style=MaterialTheme.typography.bodySmall)
        }
    }
}
