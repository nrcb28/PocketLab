package com.pocketlab.android

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.pocketlab.domain.MathTypesetting

@Composable internal fun TypesetMath(source:String){
    val parsed=remember(source){runCatching{MathTypesetting.parse(source)}.getOrNull()}
    if(parsed==null){Text(stringResourceFallback(),color=MaterialTheme.colorScheme.error);return}
    Surface(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surfaceVariant,shape=MaterialTheme.shapes.medium){
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp).semantics{contentDescription=source},verticalAlignment=Alignment.CenterVertically){MathNode(parsed,20)}
    }
}
@Composable private fun stringResourceFallback()=androidx.compose.ui.res.stringResource(R.string.ux_math_invalid)
@Composable private fun MathNode(node:MathTypesetting.Node,size:Int){
    when(node){
        is MathTypesetting.Text->Text(node.value,fontSize=size.sp)
        is MathTypesetting.Row->Row(verticalAlignment=Alignment.CenterVertically){node.items.forEach{MathNode(it,size)}}
        is MathTypesetting.Fraction->Column(horizontalAlignment=Alignment.CenterHorizontally){
            MathNode(node.numerator,(size-2).coerceAtLeast(10));HorizontalDivider(Modifier.widthIn(min=24.dp,max=220.dp));MathNode(node.denominator,(size-2).coerceAtLeast(10))
        }
        is MathTypesetting.Root->Row(verticalAlignment=Alignment.CenterVertically){
            Text("√",fontSize=(size+6).sp);Column{HorizontalDivider(Modifier.widthIn(min=24.dp,max=220.dp));MathNode(node.radicand,size)}
        }
        is MathTypesetting.Script->Row(verticalAlignment=Alignment.CenterVertically){
            MathNode(node.base,size);Column{node.superscript?.let{MathNode(it,(size*0.65).toInt().coerceAtLeast(10))};node.subscript?.let{MathNode(it,(size*0.65).toInt().coerceAtLeast(10))}}
        }
    }
}
