package com.pocketlab.android

import androidx.annotation.StringRes
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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

internal enum class LabSymbol(val path:String){
    PLUS("M12 5 V19 M5 12 H19"),
    MINUS("M5 12 H19"),
    MULTIPLY("M6 6 L18 18 M6 18 L18 6"),
    DIVIDE("M5 12 H19 M12 6 H12.1 M12 18 H12.1"),
    POWER("M3 19 L11 9 M3 9 L11 19 M15 4 Q19 1 21 4 Q22 7 15 11 H21"),
    ROOT("M3 13 H6 L9 20 L14 4 H22"),
    SIN("M2 12 C5 12 5 5 8 5 S12 19 16 19 S20 12 22 12"),
    COS("M2 5 C6 5 6 19 12 19 S18 5 22 5"),
    TAN("M5 21 Q10 15 11 3 M13 21 Q14 9 19 3 M12 3 V21"),
    LOG("M3 20 V4 M3 20 H21 M5 17 Q6 7 21 5"),
    ABS("M4 3 V21 M20 3 V21 M8 8 L16 16 M8 16 L16 8"),
    SPEED("M3 18 A9 9 0 1 1 21 18 M12 16 L18 9 M12 16 H12.1"),
    FORCE("M3 9 H13 V5 L21 12 L13 19 V15 H3 Z"),
    ENERGY("M13 2 L4 14 H11 L10 22 L20 10 H13 Z"),
    CIRCUIT("M3 6 H9 V3 H15 V9 H9 V6 M15 6 H21 V18 H15 V15 H9 V21 H15 V18 H3 Z"),
    DENSITY("M4 7 L12 3 L20 7 V17 L12 21 L4 17 Z M4 7 L12 11 L20 7 M12 11 V21"),
    MASS("M8 8 A4 4 0 1 1 16 8 M7 8 H17 L21 21 H3 Z"),
    ANGLE("M3 4 V20 H21 M3 20 L19 5 M3 13 Q9 13 10 20"),
    MATRIX("M7 3 H4 V21 H7 M17 3 H20 V21 H17 M9 7 H9.1 M15 7 H15.1 M9 12 H9.1 M15 12 H15.1 M9 17 H9.1 M15 17 H15.1"),
    DERIVATIVE("M3 3 V21 H21 M5 17 Q9 18 13 10 T21 5 M7 17 L20 5"),
    INTEGRAL("M3 3 V21 H21 M5 19 V15 Q10 5 14 12 T20 7 V19 Z"),
    NODES("M5 5 H5.1 M19 5 H19.1 M12 19 H12.1 M5 5 H19 L12 19 Z M12 19 L5 5"),
    COMPLEX("M12 3 V21 M3 12 H21 M12 12 L19 5 M16 5 H19 V8"),
    KEYBOARD("M2 5 H22 V19 H2 Z M5 9 H6 M9 9 H10 M14 9 H15 M18 9 H19 M5 13 H6 M9 13 H10 M14 13 H15 M18 13 H19 M7 16 H17"),
    DELETE("M3 5 H21 M6 5 L7 21 H17 L18 5 M9 5 V2 H15 V5 M10 9 V17 M14 9 V17"),
    COPY("M8 8 H21 V21 H8 Z M3 16 V3 H16 V5"),
    SHARE("M12 16 V3 M7 8 L12 3 L17 8 M4 11 V21 H20 V11"),
    SAVE("M3 3 H18 L21 6 V21 H3 Z M7 3 V10 H17 V3 M7 21 V15 H17 V21"),
    SEARCH("M10 3 A7 7 0 1 1 9.99 3 M15 15 L21 21"),
    CHECK("M4 12 L9 17 L20 6"),
    PLAY("M7 3 L21 12 L7 21 Z"),
    RESET("M4 8 A8 8 0 1 1 4 16 M4 3 V8 H9"),
    STAR("M12 2 L15 9 H22 L16 14 L18 21 L12 17 L6 21 L8 14 L2 9 H9 Z"),
    DOCUMENT("M5 3 H15 L20 8 V21 H5 Z M15 3 V8 H20 M8 12 H17 M8 16 H17"),
    LIMIT("M3 6 H20 M16 2 L20 6 L16 10 M3 18 H10 M14 14 V22 M18 14 V22"),
    FRACTAL("M12 2 L22 20 H2 Z M7 11 L17 11 L12 20 Z"),
    SURFACE("M2 16 L12 3 L22 16 L12 21 Z M2 16 L12 13 L22 16 M7 9 L17 19 M17 9 L7 19"),
    PROBABILITY("M3 3 H21 V21 H3 Z M7 7 H7.1 M17 7 H17.1 M12 12 H12.1 M7 17 H7.1 M17 17 H17.1"),
    VECTOR("M3 21 V3 M3 21 H21 M3 21 L19 5 M13 5 H19 V11"),
    LOGIC("M3 4 H9 Q19 4 19 12 Q19 20 9 20 H3 Z M19 12 H22 M1 8 H3 M1 16 H3"),
    OPTIMIZE("M3 3 V21 H21 M5 6 L11 17 L19 6 M16 6 H19 V9"),
    FRACTION("M4 12 H20 M9 3 H15 M9 21 H15"),
    TENSOR("M3 7 L12 2 L21 7 V17 L12 22 L3 17 Z M3 7 L12 12 L21 7 M12 12 V22 M7 5 L16 10 V19"),
    EQUATION("M4 9 H20 M4 15 H20"),
    BASE("M3 4 H9 V12 H3 Z M14 4 V12 M3 16 V21 M14 16 H20 V21 H14 Z"),
    BENCH("M3 20 H21 M5 16 V12 M10 16 V7 M15 16 V3 M20 16 V9"),
    HOME("M3 10 L12 3 L21 10 V21 H15 V14 H9 V21 H3 Z"),
    PULSE("M2 12 H6 L9 5 L13 19 L16 12 H22"),
    FLASK("M9 3 H15 M10 3 V9 L4 19 Q3 21 6 21 H18 Q21 21 20 19 L14 9 V3 M7 15 H17"),
    HISTORY("M4 3 H20 V21 H4 Z M8 8 H16 M8 12 H16 M8 16 H13"),
    WIFI("M2 8 Q12 0 22 8 M5 12 Q12 6 19 12 M9 16 Q12 13 15 16 M12 20 H12.1"),
    CHIP("M6 6 H18 V18 H6 Z M9 2 V6 M15 2 V6 M9 18 V22 M15 18 V22 M2 9 H6 M2 15 H6 M18 9 H22 M18 15 H22 M10 10 H14 V14 H10 Z"),
    BLE("M12 2 V22 L18 16 L6 6 M12 2 L18 8 L6 18"),
    SETTINGS("M4 6 H20 M4 12 H20 M4 18 H20 M8 3 V9 M15 9 V15 M10 15 V21"),
    HELP("M12 2 A10 10 0 1 1 11.99 2 M9 9 Q9 5 13 6 Q17 7 15 10 L12 13 V14 M12 18 H12.1"),
    ATOM("M12 2 A10 4 0 1 1 11.99 2 M12 2 A4 10 0 1 1 11.99 2 M12 11 V13"),
    TOOLS("M3 5 H21 V19 H3 Z M3 9 H21 M8 5 V9 M7 13 H10 M14 13 H17 M7 16 H17"),
    CHEVRON("M9 5 L16 12 L9 19"),
    BATTERY("M3 7 H19 V17 H3 Z M19 10 H22 V14 H19 M6 10 H15"),
    THERMAL("M10 4 A2 2 0 0 1 14 4 V15 A5 5 0 1 1 10 15 Z M12 9 V18"),
    CALC("M5 2 H19 V22 H5 Z M8 5 H16 V9 H8 Z M8 13 H10 M14 13 H16 M8 17 H10 M14 17 H16"),
    CONVERT("M3 7 H20 L16 3 M20 7 L16 11 M21 17 H4 L8 13 M4 17 L8 21"),
    FORMULA("M20 3 H5 L12 12 L5 21 H20"),
    STOPWATCH("M12 6 A8 8 0 1 1 11.99 6 M9 2 H15 M12 2 V6 M18 5 L20 3 M12 10 V14 L15 16"),
    METRONOME("M9 3 H15 L21 21 H3 Z M12 17 L17 7 M8 17 H16"),
    WAVE("M2 12 C5 12 5 5 8 5 S11 19 14 19 S17 5 20 5 L22 8"),
    DISTANCE("M3 6 V18 M21 6 V18 M3 12 H21 M7 8 L3 12 L7 16 M17 8 L21 12 L17 16"),
    STATS("M3 3 V21 H21 M7 17 V13 H10 V17 M12 17 V8 H15 V17 M17 17 V5 H20 V17"),
    CAMERA("M3 7 H7 L9 4 H15 L17 7 H21 V20 H3 Z M12 10 A4 4 0 1 1 11.99 10"),
    INSPECT("M10 3 A7 7 0 1 1 9.99 3 M15 15 L21 21 M10 7 V13 M7 10 H13"),
    VIDEO("M3 5 H15 V19 H3 Z M15 10 L21 6 V18 L15 14"),
    OPTICS("M3 5 L11 9 L21 4 M3 12 H21 M3 19 L11 15 L21 20 M12 3 Q19 12 12 21 Q5 12 12 3"),
    CONTROLS("M5 3 V21 M12 3 V21 M19 3 V21 M2 8 H8 M9 15 H15 M16 10 H22"),
    ARCHIVE("M4 3 H20 V8 H4 Z M6 8 V21 H18 V8 M9 14 L11 16 L15 12"),
    MATH("M4 4 H20 M4 20 H20 M8 4 V20 M16 4 V20 M10 9 L14 15 M14 9 L10 15"),
    GRAPH("M3 3 V21 H21 M5 16 Q9 3 12 12 T21 6"),
    ACCEL("M3 19 H21 M5 16 L12 6 L19 16 M12 6 V18 M8 10 L12 6 L16 10"),
    GYRO("M12 4 A8 8 0 1 1 11.99 4 M4 12 H20 M12 4 V20 M3 5 L6 2 M18 22 L21 19"),
    MAGNET("M4 4 H9 V13 A3 3 0 0 0 15 13 V4 H20 V13 A8 8 0 0 1 4 13 Z M4 9 H9 M15 9 H20"),
    LIGHT("M12 7 A5 5 0 1 1 11.99 7 M12 2 V4 M12 20 V22 M2 12 H4 M20 12 H22 M5 5 L7 7 M17 17 L19 19 M19 5 L17 7 M5 19 L7 17"),
    PRESSURE("M3 18 A9 9 0 1 1 21 18 Z M12 16 L16 9 M6 13 L7 14 M12 7 V9 M18 13 L17 14"),
    VIBRATION("M8 3 H16 V21 H8 Z M4 7 L2 10 L4 13 L2 16 M20 7 L22 10 L20 13 L22 16"),
    AUDIO("M9 4 H15 V13 A3 3 0 0 1 9 13 Z M5 12 A7 7 0 0 0 19 12 M12 19 V22 M8 22 H16"),
    SPECTRUM("M3 19 V13 M7 19 V8 M11 19 V3 M15 19 V10 M19 19 V5 M22 19 V15"),
    LEVEL("M3 19 H21 L3 7 Z M7 15 H11"),
    COMPASS("M12 2 A10 10 0 1 1 11.99 2 M16 8 L14 14 L8 16 L10 10 Z"),
    PROXIMITY("M5 4 V20 M10 7 Q15 12 10 17 M15 4 Q23 12 15 20"),
    ALTITUDE("M2 20 L9 8 L13 14 L17 5 L22 20 Z M17 5 V2"),
    GPS("M12 3 A7 7 0 0 1 19 10 Q19 15 12 22 Q5 15 5 10 A7 7 0 0 1 12 3 M12 7 A3 3 0 1 1 11.99 7"),
    HUMIDITY("M12 2 Q4 12 4 15 A8 8 0 0 0 20 15 Q20 12 12 2 M8 16 Q9 19 12 19"),
    COLOR("M8 3 A5 5 0 1 1 7.99 3 M16 3 A5 5 0 1 1 15.99 3 M12 11 A5 5 0 1 1 11.99 11")
}

private fun resourceSymbol(icon:Int):LabSymbol?=when(icon){
    R.drawable.ic_ux_home->LabSymbol.HOME
    R.drawable.ic_ux_measure->LabSymbol.PULSE
    R.drawable.ic_ux_create->LabSymbol.FLASK
    R.drawable.ic_ux_history->LabSymbol.HISTORY
    R.drawable.ic_ux_network->LabSymbol.WIFI
    R.drawable.ic_ux_hardware->LabSymbol.CHIP
    R.drawable.ic_ux_ble->LabSymbol.BLE
    R.drawable.ic_ux_settings->LabSymbol.SETTINGS
    R.drawable.ic_ux_help->LabSymbol.HELP
    R.drawable.ic_ux_atom->LabSymbol.ATOM
    R.drawable.ic_ux_tools->LabSymbol.TOOLS
    R.drawable.ic_ux_chevron->LabSymbol.CHEVRON
    R.drawable.ic_ux_battery->LabSymbol.BATTERY
    R.drawable.ic_ux_thermal->LabSymbol.THERMAL
    else->null
}
internal fun scienceSymbol(index:Int):LabSymbol=when(index){
    0->LabSymbol.CALC;1->LabSymbol.CONVERT;2->LabSymbol.FORMULA;3->LabSymbol.STOPWATCH
    4->LabSymbol.METRONOME;5->LabSymbol.WAVE;6->LabSymbol.DISTANCE;7->LabSymbol.STATS
    8->LabSymbol.CAMERA;9->LabSymbol.INSPECT;10->LabSymbol.VIDEO;11->LabSymbol.OPTICS
    12->LabSymbol.CONTROLS;13->LabSymbol.ARCHIVE;14->LabSymbol.MATH;15->LabSymbol.GRAPH
    16->LabSymbol.CAMERA;else->LabSymbol.TOOLS
}
internal fun com.pocketlab.domain.Instrument.labSymbol():LabSymbol=when(this){
    com.pocketlab.domain.Instrument.ACCELEROMETER->LabSymbol.ACCEL
    com.pocketlab.domain.Instrument.GYROSCOPE->LabSymbol.GYRO
    com.pocketlab.domain.Instrument.MAGNETOMETER->LabSymbol.MAGNET
    com.pocketlab.domain.Instrument.LIGHT->LabSymbol.LIGHT
    com.pocketlab.domain.Instrument.PRESSURE->LabSymbol.PRESSURE
    com.pocketlab.domain.Instrument.VIBRATION->LabSymbol.VIBRATION
    com.pocketlab.domain.Instrument.AUDIO_LEVEL->LabSymbol.AUDIO
    com.pocketlab.domain.Instrument.AUDIO_SPECTRUM->LabSymbol.SPECTRUM
    com.pocketlab.domain.Instrument.INCLINATION->LabSymbol.LEVEL
    com.pocketlab.domain.Instrument.COMPASS->LabSymbol.COMPASS
    com.pocketlab.domain.Instrument.PROXIMITY->LabSymbol.PROXIMITY
    com.pocketlab.domain.Instrument.ALTITUDE->LabSymbol.ALTITUDE
    com.pocketlab.domain.Instrument.GPS->LabSymbol.GPS
    com.pocketlab.domain.Instrument.WIFI->LabSymbol.WIFI
    com.pocketlab.domain.Instrument.TEMPERATURE->LabSymbol.THERMAL
    com.pocketlab.domain.Instrument.HUMIDITY->LabSymbol.HUMIDITY
    com.pocketlab.domain.Instrument.COLOR->LabSymbol.COLOR
    com.pocketlab.domain.Instrument.BLE->LabSymbol.BLE
}
@Composable internal fun SymbolIcon(symbol:LabSymbol,description:String?=null,modifier:Modifier=Modifier,tint:Color=MaterialTheme.colorScheme.primary){
    val path=remember(symbol){PathParser().parsePathString(symbol.path).toPath()}
    val accessible=if(description==null)modifier else modifier.semantics{contentDescription=description}
    Canvas(accessible.size(24.dp)){
        val factor=minOf(size.width,size.height)/24f
        scale(factor,factor,pivot=Offset.Zero){drawPath(path,tint,style=Stroke(width=1.8f,cap=StrokeCap.Round,join=StrokeJoin.Round))}
    }
}
@Composable internal fun SymbolLabel(symbol:LabSymbol,label:String,modifier:Modifier=Modifier){
    Row(modifier,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
        SymbolIcon(symbol,modifier=Modifier.size(18.dp),tint=LocalContentColor.current)
        Text(label,modifier=Modifier.weight(1f,fill=false))
    }
}
internal fun com.pocketlab.domain.ScienceOperation.labSymbol():LabSymbol=when(this){
    com.pocketlab.domain.ScienceOperation.ADD->LabSymbol.PLUS
    com.pocketlab.domain.ScienceOperation.SUBTRACT->LabSymbol.MINUS
    com.pocketlab.domain.ScienceOperation.MULTIPLY->LabSymbol.MULTIPLY
    com.pocketlab.domain.ScienceOperation.DIVIDE->LabSymbol.DIVIDE
    com.pocketlab.domain.ScienceOperation.POWER->LabSymbol.POWER
    com.pocketlab.domain.ScienceOperation.SQRT->LabSymbol.ROOT
    com.pocketlab.domain.ScienceOperation.SIN->LabSymbol.SIN
    com.pocketlab.domain.ScienceOperation.COS->LabSymbol.COS
    com.pocketlab.domain.ScienceOperation.TAN->LabSymbol.TAN
    com.pocketlab.domain.ScienceOperation.LN,com.pocketlab.domain.ScienceOperation.LOG10->LabSymbol.LOG
    com.pocketlab.domain.ScienceOperation.ABS->LabSymbol.ABS
}
internal fun com.pocketlab.domain.ScienceFormula.labSymbol():LabSymbol=when(this){
    com.pocketlab.domain.ScienceFormula.SPEED->LabSymbol.SPEED
    com.pocketlab.domain.ScienceFormula.FORCE->LabSymbol.FORCE
    com.pocketlab.domain.ScienceFormula.ENERGY->LabSymbol.ENERGY
    com.pocketlab.domain.ScienceFormula.OHM->LabSymbol.CIRCUIT
    com.pocketlab.domain.ScienceFormula.POWER->LabSymbol.BATTERY
    com.pocketlab.domain.ScienceFormula.DENSITY->LabSymbol.DENSITY
    com.pocketlab.domain.ScienceFormula.PRESSURE->LabSymbol.PRESSURE
}
internal fun com.pocketlab.domain.PhysicalUnit.labSymbol():LabSymbol=when(group){
    0->LabSymbol.DISTANCE;1->LabSymbol.MASS;2->LabSymbol.STOPWATCH;3->LabSymbol.SPEED
    4->LabSymbol.PRESSURE;5->LabSymbol.THERMAL;6->LabSymbol.WAVE;7->LabSymbol.ANGLE
    8->LabSymbol.ENERGY;else->LabSymbol.CONVERT
}

@Composable internal fun SymbolTile(symbol:LabSymbol,accent:Int=0){
    val scheme=MaterialTheme.colorScheme
    val background=when(accent){1->scheme.secondaryContainer;2->scheme.tertiaryContainer;else->scheme.primaryContainer}
    val tint=when(accent){1->scheme.onSecondaryContainer;2->scheme.onTertiaryContainer;else->scheme.onPrimaryContainer}
    Box(Modifier.size(42.dp).background(background,RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center){
        SymbolIcon(symbol,tint=tint)
    }
}
@Composable internal fun SymbolHeading(symbol:LabSymbol,title:String,style:androidx.compose.ui.text.TextStyle=MaterialTheme.typography.titleMedium,accent:Int=0){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        SymbolTile(symbol,accent)
        Text(title,style=style,modifier=Modifier.weight(1f))
    }
}

@Composable internal fun LabIcon(@DrawableRes icon:Int,description:String?=null,modifier:Modifier=Modifier,tint:Color=MaterialTheme.colorScheme.primary){
    val symbol=resourceSymbol(icon)
    if(symbol!=null)SymbolIcon(symbol,description,modifier,tint)
    else Icon(painterResource(icon),contentDescription=description,modifier=modifier,tint=tint)
}

@Composable internal fun IconTile(@DrawableRes icon:Int,accent:Int=0){
    val scheme=MaterialTheme.colorScheme
    val background=when(accent){1->scheme.secondaryContainer;2->scheme.tertiaryContainer;else->scheme.primaryContainer}
    Box(Modifier.size(42.dp).background(background,RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center){
        LabIcon(icon,modifier=Modifier.size(24.dp),tint=when(accent){1->scheme.onSecondaryContainer;2->scheme.onTertiaryContainer;else->scheme.onPrimaryContainer})
    }
}

@Composable internal fun HomeAction(module:HomeModule,modifier:Modifier=Modifier,onClick:()->Unit){
    OutlinedCard(onClick=onClick,modifier=modifier.fillMaxWidth().fillMaxHeight(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.outlinedCardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                val scienceIndex=scienceToolLabels.indexOf(module.title)
                if(scienceIndex>=0)SymbolTile(scienceSymbol(scienceIndex),module.accent) else IconTile(module.icon,module.accent)
                Spacer(Modifier.weight(1f))
                LabIcon(R.drawable.ic_ux_chevron,modifier=Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stringResource(module.title),style=MaterialTheme.typography.titleMedium)
            Text(stringResource(module.description),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=3,overflow=TextOverflow.Ellipsis)
        }
    }
}

@Composable internal fun HomeModules(modules:List<HomeModule>,open:(Int)->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val columns=if(maxWidth>=360.dp&&LocalDensity.current.fontScale<=1.1f)2 else 1
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            modules.chunked(columns).forEach{row->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(10.dp)){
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
