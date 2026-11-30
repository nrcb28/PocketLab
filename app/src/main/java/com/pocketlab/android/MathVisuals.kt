package com.pocketlab.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.AdvancedMath
import kotlin.math.*

@Composable internal fun FractionPreview(expression:String){
    // Display a single top-level slash only; never reinterpret an ambiguous expression.
    val split=remember(expression){
        var depth=0;var slash=-1;var valid=true
        for(i in expression.indices)when(expression[i]){
            '('->depth++
            ')'->{depth--;if(depth<0)valid=false}
            '/'->if(depth==0){if(slash>=0)valid=false;slash=i}
            '+','-'->if(depth==0&&i>0)valid=false
            '*'->if(depth==0)valid=false
        }
        fun simple(s:String):Boolean{
            val t=s.trim()
            if(t.matches(Regex("[0-9]+(\\.[0-9]+)?|[a-zA-Z]+")))return true
            if(!t.startsWith("(")||!t.endsWith(")"))return false
            var d=0
            for(i in t.indices){if(t[i]=='(')d++;if(t[i]==')')d--;if(d<0||(d==0&&i<t.lastIndex))return false}
            return d==0
        }
        if(valid&&depth==0&&slash in 1 until expression.lastIndex){
            val a=expression.take(slash);val b=expression.substring(slash+1)
            if(simple(a)&&simple(b))a to b else null
        }else null
    }?:return
    Column(Modifier.fillMaxWidth().padding(8.dp).semantics{contentDescription=expression},horizontalAlignment=Alignment.CenterHorizontally){
        Text(split.first,style=MaterialTheme.typography.titleMedium)
        HorizontalDivider(Modifier.widthIn(min=48.dp,max=220.dp))
        Text(split.second,style=MaterialTheme.typography.titleMedium)
    }
}
@Composable internal fun MatrixPreview(input:String){
    val rows=remember(input){input.lineSequence().filter{it.isNotBlank()}.take(9).map{it.trim().split(Regex("\\s+"))}.toList()}
    if(rows.isEmpty()||rows.size>8||rows[0].size !in 2..9||rows.any{r->r.size!=rows[0].size||r.any{it.length>20||it.toDoubleOrNull()?.isFinite()!=true}})return
    Surface(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surfaceVariant,shape=MaterialTheme.shapes.medium){
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(8.dp),verticalAlignment=Alignment.CenterVertically){
            Text("[",style=MaterialTheme.typography.headlineMedium)
            Column{rows.forEach{r->Row{r.forEachIndexed{i,v->if(i==r.lastIndex)Text("│",Modifier.padding(horizontal=4.dp));Text(v,Modifier.widthIn(min=40.dp).padding(horizontal=4.dp))}}}}
            Text("]",style=MaterialTheme.typography.headlineMedium)
        }
    }
}
@Composable internal fun IntegralPreview(expression:String,a:String,b:String){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(6.dp),verticalAlignment=Alignment.CenterVertically){
        Text("∫",style=MaterialTheme.typography.displaySmall)
        Column{Text(b,style=MaterialTheme.typography.labelSmall);Spacer(Modifier.height(8.dp));Text(a,style=MaterialTheme.typography.labelSmall)}
        Text("  "+expression+" dx",style=MaterialTheme.typography.titleMedium)
    }
}
@Composable internal fun ComplexPlane(values:List<AdvancedMath.Z>){
    if(values.isEmpty())return
    val accent=MaterialTheme.colorScheme.primary;val axes=MaterialTheme.colorScheme.outline
    val maxComponent=values.maxOf{max(abs(it.re),abs(it.im))}
    val scale=if(maxComponent==0.0)1.0 else maxComponent
    val description=values.take(8).joinToString("; "){it.re.toString()+", "+it.im}
    Canvas(Modifier.fillMaxWidth().height(220.dp).semantics{contentDescription="Re, Im: "+description}){
        val center=Offset(size.width/2,size.height/2)
        val radius=min(size.width,size.height)*0.43f
        drawLine(axes,Offset(0f,center.y),Offset(size.width,center.y))
        drawLine(axes,Offset(center.x,0f),Offset(center.x,size.height))
        for(z in values){
            val p=center+Offset((z.re/scale*radius).toFloat(),(-z.im/scale*radius).toFloat())
            drawLine(accent,center,p,2f);drawCircle(accent,4.dp.toPx(),p)
        }
    }
    Text("Re / Im · ±"+scale.toString(),style=MaterialTheme.typography.bodySmall)
}
