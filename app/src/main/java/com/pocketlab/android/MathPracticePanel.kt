package com.pocketlab.android

import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.MathPractice
import kotlin.random.Random

internal fun MathPractice.Topic.labelId()=when(this){
    MathPractice.Topic.ARITHMETIC->R.string.ux_practice_arithmetic
    MathPractice.Topic.FRACTIONS->R.string.ux_practice_fractions
    MathPractice.Topic.LINEAR->R.string.ux_practice_linear
    MathPractice.Topic.QUADRATIC->R.string.ux_practice_quadratic
    MathPractice.Topic.DERIVATIVE->R.string.ux_practice_derivative
    MathPractice.Topic.INTEGRAL->R.string.ux_practice_integral
    MathPractice.Topic.MATRIX->R.string.ux_practice_matrix
    MathPractice.Topic.PROBABILITY->R.string.ux_practice_probability
    MathPractice.Topic.LIMIT->R.string.ux_practice_limit
    MathPractice.Topic.TAYLOR->R.string.ux_practice_taylor
    MathPractice.Topic.SYSTEM->R.string.ux_practice_system
    MathPractice.Topic.GRAPH->R.string.ux_practice_graph
    MathPractice.Topic.SERIES->R.string.ux_practice_series
    MathPractice.Topic.VECTOR->R.string.ux_practice_vector
}
internal fun MathPractice.Topic.symbol()=when(this){
    MathPractice.Topic.ARITHMETIC->LabSymbol.CALC
    MathPractice.Topic.FRACTIONS->LabSymbol.FRACTION
    MathPractice.Topic.LINEAR->LabSymbol.EQUATION
    MathPractice.Topic.QUADRATIC->LabSymbol.ROOT
    MathPractice.Topic.DERIVATIVE->LabSymbol.DERIVATIVE
    MathPractice.Topic.INTEGRAL->LabSymbol.INTEGRAL
    MathPractice.Topic.MATRIX->LabSymbol.MATRIX
    MathPractice.Topic.PROBABILITY->LabSymbol.PROBABILITY
    MathPractice.Topic.LIMIT->LabSymbol.LIMIT
    MathPractice.Topic.TAYLOR->LabSymbol.FORMULA
    MathPractice.Topic.SYSTEM->LabSymbol.MATRIX
    MathPractice.Topic.GRAPH->LabSymbol.GRAPH
    MathPractice.Topic.SERIES->LabSymbol.FORMULA
    MathPractice.Topic.VECTOR->LabSymbol.VECTOR
}
@Composable internal fun MathPracticePanel(openCalculator:()->Unit,openLaboratory:()->Unit,openPhoto:()->Unit){
    val context=LocalContext.current
    val progress=remember(context){MathStudyProgress(context)}
    var section by rememberSaveable{mutableIntStateOf(0)}
    val sectionState=rememberSaveableStateHolder()
    var expanded by rememberSaveable{mutableStateOf(false)}
    var topicIndex by rememberSaveable{mutableIntStateOf(0)}
    var levelIndex by rememberSaveable{mutableIntStateOf(0)}
    var seed by rememberSaveable{mutableLongStateOf(Random.nextLong())}
    var answer by rememberSaveable{mutableStateOf("")}
    var verdict by rememberSaveable{mutableIntStateOf(-1)}
    var attempted by rememberSaveable{mutableStateOf(false)}
    var solved by rememberSaveable{mutableStateOf(false)}
    var hint by rememberSaveable{mutableStateOf(false)}
    var solution by rememberSaveable{mutableStateOf(false)}
    var revealed by rememberSaveable{mutableStateOf(false)}
    var total by rememberSaveable{mutableIntStateOf(0)}
    var correct by rememberSaveable{mutableIntStateOf(0)}
    val topic=MathPractice.Topic.entries[topicIndex]
    val level=MathPractice.Level.entries[levelIndex]
    val exercise=remember(topic,level,seed){MathPractice.generate(topic,level,seed)}
    fun next(){
        seed=Random.nextLong();answer="";verdict=-1;attempted=false;solved=false;hint=false;solution=false;revealed=false
    }
    fun count(success:Boolean){
        if(!attempted){if(total<Int.MAX_VALUE){total++;if(success)correct++};progress.record(topic,success);attempted=true}
    }
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            SymbolHeading(LabSymbol.CALC,stringResource(R.string.ux_practice_title),MaterialTheme.typography.titleLarge,2)
            Text(stringResource(R.string.ux_practice_intro),style=MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){
                Text(stringResource(R.string.ux_practice_title)+(if(expanded)" ▴" else " ▾"))
            }
            if(expanded){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    FilterChip(section==0,{section=0},label={Text(stringResource(R.string.ux_practice_practice))},modifier=Modifier.weight(1f))
                    FilterChip(section==1,{section=1},label={Text(stringResource(R.string.ux_practice_exam))},modifier=Modifier.weight(1f))
                }
                OutlinedButton(onClick={section=2},modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.STATS,stringResource(R.string.ux_practice_progress))}
                if(section==1){sectionState.SaveableStateProvider("exam"){MathExamPanel(progress)}}else if(section==2){MathProgressPanel(progress)}else{
                var topicsOpen by remember{mutableStateOf(false)}
                Box{
                    OutlinedButton(onClick={topicsOpen=true},modifier=Modifier.fillMaxWidth()){
                        SymbolLabel(topic.symbol(),stringResource(R.string.ux_practice_topic)+": "+stringResource(topic.labelId()))
                    }
                    DropdownMenu(expanded=topicsOpen,onDismissRequest={topicsOpen=false}){
                        MathPractice.Topic.entries.forEach{item->
                            DropdownMenuItem(text={SymbolLabel(item.symbol(),stringResource(item.labelId()))},onClick={topicsOpen=false;if(topic!=item){topicIndex=item.ordinal;next()}})
                        }
                    }
                }
                var levelsOpen by remember{mutableStateOf(false)}
                val levels=listOf(R.string.ux_level_basic,R.string.ux_level_intermediate,R.string.ux_level_advanced)
                Box{
                    OutlinedButton(onClick={levelsOpen=true},modifier=Modifier.fillMaxWidth()){
                        Text(stringResource(R.string.ux_level)+": "+stringResource(levels[levelIndex]))
                    }
                    DropdownMenu(expanded=levelsOpen,onDismissRequest={levelsOpen=false}){
                        levels.forEachIndexed{i,id->DropdownMenuItem(text={Text(stringResource(id))},onClick={levelsOpen=false;if(levelIndex!=i){levelIndex=i;next()}})}
                    }
                }
                Text(stringResource(R.string.ux_practice_score,correct,total),style=MaterialTheme.typography.labelLarge)
                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
                    Text(exercise.expression,modifier=Modifier.padding(14.dp),style=MaterialTheme.typography.titleLarge)
                }
                if(topic==MathPractice.Topic.TAYLOR)Text(stringResource(R.string.ux_practice_coefficient),style=MaterialTheme.typography.labelMedium)
                exercise.graph?.let{PracticeGraph(it,solved||revealed)}
                OutlinedTextField(answer,{answer=it.take(96);verdict=-1},enabled=!solved&&!revealed,
                    label={Text(stringResource(R.string.ux_practice_answer))},singleLine=true,modifier=Modifier.fillMaxWidth())
                Button(enabled=answer.isNotBlank()&&!solved&&!revealed,onClick={
                    val result=MathPractice.check(exercise,answer)
                    verdict=result.ordinal
                    if(result!=MathPractice.Verdict.INVALID)count(result==MathPractice.Verdict.CORRECT&&!hint)
                    solved=result==MathPractice.Verdict.CORRECT
                },modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.CHECK,stringResource(R.string.ux_practice_check))}
                MathPractice.Verdict.entries.getOrNull(verdict)?.let{result->
                    Text(stringResource(when(result){
                        MathPractice.Verdict.CORRECT->R.string.ux_practice_correct
                        MathPractice.Verdict.INCORRECT->R.string.ux_practice_incorrect
                        MathPractice.Verdict.INVALID->R.string.ux_practice_invalid
                    }),color=if(result==MathPractice.Verdict.CORRECT)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                }
                OutlinedButton(onClick={hint=!hint;if(hint)count(false)},enabled=!solved&&!solution,modifier=Modifier.fillMaxWidth()){
                    SymbolLabel(LabSymbol.HELP,stringResource(R.string.ux_practice_hint))
                }
                if(hint)Text(exercise.hint)
                OutlinedButton(onClick={solution=!solution;if(solution){revealed=true;count(false)}},modifier=Modifier.fillMaxWidth()){
                    SymbolLabel(LabSymbol.DOCUMENT,stringResource(R.string.ux_practice_solution))
                }
                if(solution){
                    exercise.steps.forEachIndexed{i,step->Text("${i+1}. $step")}
                    Text(stringResource(R.string.ux_math_result)+": "+exercise.answer,style=MaterialTheme.typography.titleMedium)
                }
                Button(onClick={next()},modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.RESET,stringResource(R.string.ux_practice_new))}
                TextButton(onClick={total=0;correct=0;next()}){Text(stringResource(R.string.ux_practice_reset))}
                }
                HorizontalDivider()
                OutlinedButton(onClick=openCalculator,modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.CALC,stringResource(R.string.ux_practice_open_calc))}
                OutlinedButton(onClick=openLaboratory,modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.GRAPH,stringResource(R.string.ux_practice_open_lab))}
                OutlinedButton(onClick=openPhoto,modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.CAMERA,stringResource(R.string.ux_practice_photo))}
            }
        }
    }
}

@Composable internal fun PracticeGraph(graph:MathPractice.LineGraph,reveal:Boolean){
    val axis=MaterialTheme.colorScheme.onSurfaceVariant
    val curve=MaterialTheme.colorScheme.primary
    val xMax=maxOf(5.0,kotlin.math.abs(graph.target.toDouble())+2)
    val yMax=maxOf(5.0,kotlin.math.abs(graph.slope*xMax)+kotlin.math.abs(graph.intercept.toDouble())+2)
    Canvas(Modifier.fillMaxWidth().height(160.dp)){
        val pad=12.dp.toPx()
        val w=size.width-2*pad;val h=size.height-2*pad
        if(w<=0||h<=0)return@Canvas
        fun p(x:Double,y:Double)=Offset((pad+w*(x+xMax)/(2*xMax)).toFloat(),(pad+h*(yMax-y)/(2*yMax)).toFloat())
        drawLine(axis,p(-xMax,0.0),p(xMax,0.0),1.dp.toPx())
        drawLine(axis,p(0.0,-yMax),p(0.0,yMax),1.dp.toPx())
        fun y(x:Double)=graph.slope*x+graph.intercept
        drawLine(curve,p(-xMax,y(-xMax)),p(xMax,y(xMax)),2.dp.toPx())
        if(reveal){
            val x=graph.target.toDouble()
            drawLine(axis,p(x,0.0),p(x,y(x)),1.dp.toPx())
            drawCircle(curve,4.dp.toPx(),p(x,y(x)))
        }
    }
    Text("x ∈ [−${xMax.toInt()}, ${xMax.toInt()}] · y ∈ [−${yMax.toInt()}, ${yMax.toInt()}]",style=MaterialTheme.typography.bodySmall)
}
