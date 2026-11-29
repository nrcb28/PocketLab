package com.pocketlab.android
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.MeasurementStatistics
import java.util.Locale

@Composable internal fun StatisticsPanel(){
    var paired by rememberSaveable{mutableStateOf(false)}
    var raw by rememberSaveable{mutableStateOf("")}
    var b by rememberSaveable{mutableStateOf("0")}
    var k by rememberSaveable{mutableStateOf("2")}
    fun parse(s:String)=s.trim().replace(',','.').toDouble()
    fun fmt(v:Double?)=v?.let{String.format(Locale.ROOT,"%.8g",it)}?:"—"
    FilterChip(selected=!paired,onClick={paired=false;raw=""},label={Text(stringResource(R.string.statistics))})
    FilterChip(selected=paired,onClick={paired=true;raw=""},label={Text(stringResource(R.string.regression))})
    Text(stringResource(if(paired)R.string.paired_data_hint else R.string.measurement_data_hint),style=MaterialTheme.typography.bodySmall)
    OutlinedTextField(raw,{raw=it.take(16000)},minLines=3,maxLines=6,modifier=Modifier.fillMaxWidth(),label={Text(stringResource(R.string.samples))})
    if(!paired){
        val values=remember(raw){runCatching{raw.trim().split(Regex("[;\\s]+")).map(::parse)}.getOrNull()}
        val s=remember(values){values?.let{runCatching{MeasurementStatistics.summarize(it)}.getOrNull()}}
        OutlinedTextField(b,{b=it.take(30)},singleLine=true,label={Text(stringResource(R.string.uncertainty_b))},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(k,{k=it.take(12)},singleLine=true,label={Text("k (1–5)")},modifier=Modifier.fillMaxWidth())
        val u=remember(values,b,k){values?.let{runCatching{MeasurementStatistics.uncertainty(it,parse(b),parse(k))}.getOrNull()}}
        if(s!=null){
            val lines=listOf("n = "+s.n,stringResource(R.string.mean)+": "+fmt(s.mean),stringResource(R.string.minimum)+": "+fmt(s.min),stringResource(R.string.maximum)+": "+fmt(s.max),stringResource(R.string.median)+": "+fmt(s.median),"Q1: "+fmt(s.q1)+" · Q3: "+fmt(s.q3),"s: "+fmt(s.sampleSd),"RMS: "+fmt(s.rms))
            lines.forEach{Text(it)}
            val uncertainty=if(u!=null)listOf("uA = "+fmt(u.typeA),"uB = "+fmt(u.typeB),"uc = "+fmt(u.combined),"U = "+fmt(u.expanded),"k = "+fmt(u.k))else emptyList()
            Text(stringResource(R.string.uncertainty_hint),style=MaterialTheme.typography.bodySmall)
            uncertainty.forEach{Text(it)}
            if(u==null)Text(stringResource(R.string.tool_invalid),style=MaterialTheme.typography.bodySmall)
            TextExport("pocketlab-statistics.txt","text/plain",(lines+uncertainty).joinToString("\n"))
        }else if(raw.isNotBlank())Text(stringResource(R.string.tool_invalid))
    }else{
        val points=remember(raw){runCatching{raw.lineSequence().filter{it.isNotBlank()}.map{line->val v=line.trim().split(Regex("[;\\s]+"));require(v.size==2);parse(v[0]) to parse(v[1])}.toList()}.getOrNull()}
        val fit=remember(points){points?.let{runCatching{MeasurementStatistics.regress(it)}.getOrNull()}}
        if(fit!=null&&points!=null){
            val lines=listOf("y = "+fmt(fit.intercept)+" + ("+fmt(fit.slope)+")x","r = "+fmt(fit.pearson),"R² = "+fmt(fit.rSquared),"RMSE = "+fmt(fit.residualRms))
            lines.forEach{Text(it)}
            Text(stringResource(R.string.regression_hint),style=MaterialTheme.typography.bodySmall)
            val color=MaterialTheme.colorScheme.primary;val lineColor=MaterialTheme.colorScheme.tertiary
            val xmin=points.minOf{it.first};val xmax=points.maxOf{it.first}
            val predA=fit.intercept+fit.slope*xmin;val predB=fit.intercept+fit.slope*xmax
            val ymin=minOf(points.minOf{it.second},predA,predB);val ymax=maxOf(points.maxOf{it.second},predA,predB)
            if(listOf(predA,predB,ymin,ymax).all{it.isFinite()})Canvas(Modifier.fillMaxWidth().height(160.dp)){
                fun pos(x:Double,y:Double)=Offset((8+(x-xmin)/(xmax-xmin)*(size.width-16)).toFloat(),if(ymax==ymin)size.height/2 else (size.height-8-(y-ymin)/(ymax-ymin)*(size.height-16)).toFloat())
                drawLine(lineColor,pos(xmin,predA),pos(xmax,predB),2f)
                points.forEach{(x,y)->drawCircle(color,3f,pos(x,y))}
            }
            TextExport("pocketlab-regression.txt","text/plain",lines.joinToString("\n"))
        }else if(raw.isNotBlank())Text(stringResource(R.string.tool_invalid))
    }
}
