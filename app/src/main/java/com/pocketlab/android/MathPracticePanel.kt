package com.pocketlab.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.MathPractice
import kotlin.random.Random

private fun MathPractice.Topic.labelId()=when(this){
    MathPractice.Topic.ARITHMETIC->R.string.ux_practice_arithmetic
    MathPractice.Topic.FRACTIONS->R.string.ux_practice_fractions
    MathPractice.Topic.LINEAR->R.string.ux_practice_linear
    MathPractice.Topic.QUADRATIC->R.string.ux_practice_quadratic
    MathPractice.Topic.DERIVATIVE->R.string.ux_practice_derivative
    MathPractice.Topic.INTEGRAL->R.string.ux_practice_integral
    MathPractice.Topic.MATRIX->R.string.ux_practice_matrix
    MathPractice.Topic.PROBABILITY->R.string.ux_practice_probability
}
private fun MathPractice.Topic.symbol()=when(this){
    MathPractice.Topic.ARITHMETIC->LabSymbol.CALC
    MathPractice.Topic.FRACTIONS->LabSymbol.FRACTION
    MathPractice.Topic.LINEAR->LabSymbol.EQUATION
    MathPractice.Topic.QUADRATIC->LabSymbol.ROOT
    MathPractice.Topic.DERIVATIVE->LabSymbol.DERIVATIVE
    MathPractice.Topic.INTEGRAL->LabSymbol.INTEGRAL
    MathPractice.Topic.MATRIX->LabSymbol.MATRIX
    MathPractice.Topic.PROBABILITY->LabSymbol.PROBABILITY
}
@Composable internal fun MathPracticePanel(openCalculator:()->Unit,openLaboratory:()->Unit){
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
    var total by rememberSaveable{mutableIntStateOf(0)}
    var correct by rememberSaveable{mutableIntStateOf(0)}
    val topic=MathPractice.Topic.entries[topicIndex]
    val level=MathPractice.Level.entries[levelIndex]
    val exercise=remember(topic,level,seed){MathPractice.generate(topic,level,seed)}
    fun next(){
        seed=Random.nextLong();answer="";verdict=-1;attempted=false;solved=false;hint=false;solution=false
    }
    fun count(success:Boolean){
        if(!attempted){if(total<Int.MAX_VALUE){total++;if(success)correct++};attempted=true}
    }
    OutlinedCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            SymbolHeading(LabSymbol.CALC,stringResource(R.string.ux_practice_title),MaterialTheme.typography.titleLarge,2)
            Text(stringResource(R.string.ux_practice_intro),style=MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){
                Text(stringResource(R.string.ux_practice_title)+(if(expanded)" ▴" else " ▾"))
            }
            if(expanded){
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
                OutlinedTextField(answer,{answer=it.take(96);verdict=-1},enabled=!solved&&!solution,
                    label={Text(stringResource(R.string.ux_practice_answer))},singleLine=true,modifier=Modifier.fillMaxWidth())
                Button(enabled=answer.isNotBlank()&&!solved&&!solution,onClick={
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
                OutlinedButton(onClick={solution=!solution;if(solution)count(false)},modifier=Modifier.fillMaxWidth()){
                    SymbolLabel(LabSymbol.DOCUMENT,stringResource(R.string.ux_practice_solution))
                }
                if(solution){
                    exercise.steps.forEachIndexed{i,step->Text("${i+1}. $step")}
                    Text(stringResource(R.string.ux_math_result)+": "+exercise.answer,style=MaterialTheme.typography.titleMedium)
                }
                Button(onClick={next()},modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.RESET,stringResource(R.string.ux_practice_new))}
                TextButton(onClick={total=0;correct=0;next()}){Text(stringResource(R.string.ux_practice_reset))}
                HorizontalDivider()
                OutlinedButton(onClick=openCalculator,modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.CALC,stringResource(R.string.ux_practice_open_calc))}
                OutlinedButton(onClick=openLaboratory,modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.GRAPH,stringResource(R.string.ux_practice_open_lab))}
            }
        }
    }
}
