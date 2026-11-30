package com.pocketlab.android

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.MathPractice
import kotlin.random.Random

internal class MathStudyProgress(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("math_study_progress_v1",Context.MODE_PRIVATE)
    fun stats(topic:MathPractice.Topic):Pair<Int,Int>{
        val total=prefs.getInt(topic.name+"_total",0).coerceIn(0,1000000)
        val correct=prefs.getInt(topic.name+"_correct",0).coerceIn(0,total)
        return correct to total
    }
    fun record(topic:MathPractice.Topic,correct:Boolean)=recordBatch(listOf(topic to correct))
    fun recordBatch(results:List<Pair<MathPractice.Topic,Boolean>>){
        val edit=prefs.edit()
        results.groupBy{it.first}.forEach{(topic,items)->
            val (oldCorrect,oldTotal)=stats(topic)
            val added=minOf(items.size,1000000-oldTotal)
            edit.putInt(topic.name+"_total",oldTotal+added)
            edit.putInt(topic.name+"_correct",oldCorrect+items.take(added).count{it.second})
        }
        edit.apply()
    }
    fun clear(){prefs.edit().clear().apply()}
}

@Composable internal fun MathProgressPanel(progress:MathStudyProgress){
    var revision by remember{mutableIntStateOf(0)}
    var confirm by remember{mutableStateOf(false)}
    val rows=remember(progress,revision){MathPractice.Topic.entries.map{it to progress.stats(it)}}
    val total=rows.sumOf{it.second.second}
    val correct=rows.sumOf{it.second.first}
    SymbolHeading(LabSymbol.STATS,stringResource(R.string.ux_practice_progress))
    if(total==0)Text(stringResource(R.string.ux_practice_no_progress))
    else{
        Text(stringResource(R.string.ux_practice_exam_result,correct,total),style=MaterialTheme.typography.titleLarge)
        rows.filter{it.second.second>0}.forEach{(topic,stat)->
            Text(stringResource(topic.labelId())+" · "+stat.first+"/"+stat.second)
            LinearProgressIndicator(progress={stat.first.toFloat()/stat.second},modifier=Modifier.fillMaxWidth())
        }
        TextButton(onClick={confirm=true}){SymbolLabel(LabSymbol.DELETE,stringResource(R.string.ux_practice_clear_progress))}
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(stringResource(R.string.ux_practice_reset_confirm))},
        confirmButton={TextButton(onClick={progress.clear();revision++;confirm=false}){Text(stringResource(R.string.ux_practice_clear_progress))}},
        dismissButton={TextButton(onClick={confirm=false}){Text(stringResource(R.string.cancel))}})
}

@Composable internal fun MathExamPanel(progress:MathStudyProgress){
    var topicIndex by rememberSaveable{mutableIntStateOf(-1)}
    var levelIndex by rememberSaveable{mutableIntStateOf(1)}
    var count by rememberSaveable{mutableIntStateOf(10)}
    var seed by rememberSaveable{mutableLongStateOf(0)}
    var phase by rememberSaveable{mutableIntStateOf(0)} // 0 setup, 1 active, 2 result
    var index by rememberSaveable{mutableIntStateOf(0)}
    var answers by rememberSaveable{mutableStateOf(arrayListOf<String>())}
    var review by rememberSaveable{mutableStateOf(false)}
    val levels=listOf(R.string.ux_level_basic,R.string.ux_level_intermediate,R.string.ux_level_advanced)
    val topics=if(topicIndex<0)MathPractice.Topic.entries.toSet() else setOf(MathPractice.Topic.entries[topicIndex])
    val questions=remember(seed,topicIndex,levelIndex,count){MathPractice.exam(topics,MathPractice.Level.entries[levelIndex],count,seed)}
    fun finish(){
        if(phase!=1)return
        val results=questions.mapIndexed{i,q->q.exercise.topic to (MathPractice.check(q.exercise,answers.getOrElse(i){""})==MathPractice.Verdict.CORRECT)}
        progress.recordBatch(results)
        phase=2
    }
    SymbolHeading(LabSymbol.DOCUMENT,stringResource(R.string.ux_practice_exam))
    Text(stringResource(R.string.ux_practice_exam_notice),style=MaterialTheme.typography.bodySmall)
    when(phase){
        0->{
            var open by remember{mutableStateOf(false)}
            Box{
                OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()){
                    Text(stringResource(if(topicIndex<0)R.string.ux_practice_mixed else MathPractice.Topic.entries[topicIndex].labelId()))
                }
                DropdownMenu(expanded=open,onDismissRequest={open=false}){
                    DropdownMenuItem(text={Text(stringResource(R.string.ux_practice_mixed))},onClick={topicIndex=-1;open=false})
                    MathPractice.Topic.entries.forEach{topic->DropdownMenuItem(text={SymbolLabel(topic.symbol(),stringResource(topic.labelId()))},onClick={topicIndex=topic.ordinal;open=false})}
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                levels.forEachIndexed{i,id->FilterChip(levelIndex==i,{levelIndex=i},label={Text(stringResource(id))},modifier=Modifier.weight(1f))}
            }
            Text(stringResource(R.string.ux_practice_questions))
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf(5,10,20).forEach{n->FilterChip(count==n,{count=n},label={Text(n.toString())})}
            }
            Button(onClick={seed=Random.nextLong();answers=ArrayList(List(count){""});index=0;review=false;phase=1},modifier=Modifier.fillMaxWidth()){
                SymbolLabel(LabSymbol.PLAY,stringResource(R.string.ux_practice_start_exam))
            }
        }
        1->{
            val q=questions[index].exercise
            Text(stringResource(R.string.ux_practice_exam_progress,index+1,count))
            LinearProgressIndicator(progress={(index+1f)/count},modifier=Modifier.fillMaxWidth())
            Text(stringResource(q.topic.labelId()),style=MaterialTheme.typography.labelLarge)
            Card(Modifier.fillMaxWidth()){Text(q.expression,Modifier.padding(14.dp),style=MaterialTheme.typography.titleLarge)}
            q.graph?.let{PracticeGraph(it,false)}
            OutlinedTextField(answers.getOrElse(index){""},{v->answers=ArrayList(answers).also{it[index]=v.take(96)}},
                label={Text(stringResource(R.string.ux_practice_answer))},singleLine=true,modifier=Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton(enabled=index>0,onClick={index--},modifier=Modifier.weight(1f)){Text(stringResource(R.string.ux_tour_back))}
                Button(enabled=index<count-1,onClick={index++},modifier=Modifier.weight(1f)){Text(stringResource(R.string.ux_tour_next))}
            }
            Button(onClick={finish()},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.ux_practice_finish_exam))}
        }
        2->{
            val correct=questions.indices.count{MathPractice.check(questions[it].exercise,answers.getOrElse(it){""})==MathPractice.Verdict.CORRECT}
            Text(stringResource(R.string.ux_practice_exam_result,correct,count),style=MaterialTheme.typography.headlineSmall)
            LinearProgressIndicator(progress={correct.toFloat()/count},modifier=Modifier.fillMaxWidth())
            OutlinedButton(onClick={review=!review},modifier=Modifier.fillMaxWidth()){Text(stringResource(R.string.ux_practice_review))}
            if(review)questions.forEachIndexed{i,q->
                val entered=answers.getOrElse(i){""}
                val valid=MathPractice.check(q.exercise,entered)==MathPractice.Verdict.CORRECT
                HorizontalDivider()
                Text("${i+1}. "+q.exercise.expression,style=MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.ux_practice_answer)+": "+entered.ifBlank{stringResource(R.string.ux_practice_unanswered)})
                Text(stringResource(if(valid)R.string.ux_practice_correct else R.string.ux_practice_incorrect),color=if(valid)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                q.exercise.steps.forEach{Text(it)}
                Text(stringResource(R.string.ux_math_result)+": "+q.exercise.answer)
            }
            Button(onClick={phase=0;answers=arrayListOf();review=false},modifier=Modifier.fillMaxWidth()){
                SymbolLabel(LabSymbol.RESET,stringResource(R.string.ux_practice_start_exam))
            }
        }
    }
}
