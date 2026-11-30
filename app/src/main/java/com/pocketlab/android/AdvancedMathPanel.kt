package com.pocketlab.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import com.pocketlab.android.data.CalculatorDatabase
import com.pocketlab.android.data.CalculationRecord
import androidx.compose.ui.text.AnnotatedString
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import java.util.Locale
import kotlin.math.*

private fun fmtMath(n:Double)=String.format(Locale.ROOT,"%.10g",n)
private fun complexText(z:AdvancedMath.Z):String=if(z.im==0.0)fmtMath(z.re) else fmtMath(z.re)+(if(z.im<0)" − " else " + ")+fmtMath(abs(z.im))+"i"
private data class MathPlot(val a:Double,val b:Double,val lo:Double,val hi:Double,val first:PlotSampling.Series,val second:PlotSampling.Series?,val f:AdvancedMath.Expression,val g:AdvancedMath.Expression?)
private data class GraphView(val edges:List<WeightedGraphs.Edge>,val path:WeightedGraphs.Path?,val directed:Boolean)
private data class MathOutput(val text:String?=null,val plot:MathPlot?=null,val graph:GraphView?=null,val answer:String?=null,val complex:List<AdvancedMath.Z>?=null)
@Composable private fun MathField(text:String,change:(String)->Unit,label:String,limit:Int=240,multi:Boolean=false){
    OutlinedTextField(text,{change(it.take(limit))},label={Text(label)},singleLine=!multi,minLines=if(multi)3 else 1,modifier=Modifier.fillMaxWidth())
}
@Composable internal fun AdvancedMathPanel(){
    var tab by rememberSaveable{mutableIntStateOf(0)}
    var editor by rememberSaveable(stateSaver=TextFieldValue.Saver){mutableStateOf(TextFieldValue("(2+3*i)/(1-i)",TextRange(13)))}
    val expression=editor.text
    var showVariables by rememberSaveable{mutableStateOf(false)}
    var showTools by rememberSaveable{mutableStateOf(false)}
    var showKeypad by rememberSaveable{mutableStateOf(true)}
    var keypadLevel by rememberSaveable{mutableIntStateOf(0)}
    var complexPoints by remember{mutableStateOf<List<AdvancedMath.Z>?>(null)}
    var answer by rememberSaveable{mutableStateOf<String?>(null)}
    var x by rememberSaveable{mutableStateOf("2")}
    var y by rememberSaveable{mutableStateOf("0")}
    var rootDegree by rememberSaveable{mutableStateOf("3")}
    var quadratic by rememberSaveable{mutableStateOf("1\n0\n1")}
    var degrees by rememberSaveable{mutableStateOf(false)}
    var f by rememberSaveable{mutableStateOf("sin(x)")}
    var g by rememberSaveable{mutableStateOf("cos(x)")}
    var a by rememberSaveable{mutableStateOf("-6.28")}
    var b by rememberSaveable{mutableStateOf("6.28")}
    var low by rememberSaveable{mutableStateOf("-2")}
    var high by rememberSaveable{mutableStateOf("2")}
    var calc by rememberSaveable{mutableStateOf("x^2-2")}
    var ca by rememberSaveable{mutableStateOf("1")}
    var cb by rememberSaveable{mutableStateOf("2")}
    var mode by rememberSaveable{mutableIntStateOf(0)}
    var matrix by rememberSaveable{mutableStateOf("2 1 5\n1 -1 1")}
    var edges by rememberSaveable{mutableStateOf("A B 2\nB C 3\nA C 9")}
    var source by rememberSaveable{mutableStateOf("A")}
    var target by rememberSaveable{mutableStateOf("C")}
    var directed by rememberSaveable{mutableStateOf(false)}
    var result by remember{mutableStateOf<String?>(null)}
    var plot by remember{mutableStateOf<MathPlot?>(null)}
    var graph by remember{mutableStateOf<GraphView?>(null)}
    var history by rememberSaveable{mutableStateOf(arrayListOf<String>())}
    var error by remember{mutableStateOf(false)}
    var working by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    var job by remember{mutableStateOf<Job?>(null)}
    val clipboard=LocalClipboardManager.current
    val context=LocalContext.current
    val dao=remember(context){CalculatorDatabase.get(context).dao()}
    var libraryRevision by remember{mutableIntStateOf(0)}
    var storageError by remember{mutableStateOf(false)}
    val determinant=stringResource(R.string.ux_math_determinant)
    val noPath=stringResource(R.string.ux_math_no_path)
    val pathLabel=stringResource(R.string.ux_math_path)
    val costLabel=stringResource(R.string.ux_math_distance)
    val estimateLabel=stringResource(R.string.ux_math_error_est)
    fun clear(){job?.cancel();result=null;plot=null;graph=null;complexPoints=null;error=false}
    fun key(token:String){val e=CalculatorEditor.key(editor.text,editor.selection.start,editor.selection.end,token);editor=TextFieldValue(e.text,TextRange(e.cursor));clear()}
    fun run(action:()->MathOutput){
        if(working)return
        working=true;result=null;plot=null;graph=null;complexPoints=null;error=false;storageError=false
        val savedExpression=expression;val savedX=x;val savedY=y;val savedTab=tab
        job=scope.launch{
            try{
                val out=withContext(Dispatchers.Default){action()}
                ensureActive()
                result=out.text;plot=out.plot;graph=out.graph;complexPoints=out.complex
                out.answer?.let{answer=it}
                if(savedTab!=0)out.text?.let{history=ArrayList((listOf(it.take(2000))+history).take(8))}
                if(savedTab==0&&out.text!=null&&out.answer!=null){try{dao.record(CalculationRecord(expression=savedExpression,x=savedX,y=savedY,result=out.text,createdAt=System.currentTimeMillis()));libraryRevision++}catch(e:CancellationException){throw e}catch(e:Exception){storageError=true}}
            }catch(e:CancellationException){throw e}
            catch(e:Exception){error=true}
            finally{working=false}
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(stringResource(R.string.ux_math_local),style=MaterialTheme.typography.bodySmall)
        val labels=listOf(R.string.ux_math_expr,R.string.ux_math_graph,R.string.ux_math_calculus,R.string.ux_math_matrix,R.string.ux_math_network)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){labels.forEachIndexed{index,id->FilterChip(selected=tab==index,enabled=!working,onClick={clear();tab=index},label={Text(stringResource(id))},leadingIcon={SymbolIcon(listOf(LabSymbol.CALC,LabSymbol.GRAPH,LabSymbol.INTEGRAL,LabSymbol.MATRIX,LabSymbol.NODES)[index],modifier=Modifier.size(18.dp),tint=LocalContentColor.current)})}}
        when(tab){
            0->{
                Text(stringResource(R.string.ux_math_syntax),style=MaterialTheme.typography.bodySmall)
                OutlinedTextField(editor,{next->if(next.text.length<=240){val changed=next.text!=editor.text;editor=next;if(changed)clear()}},enabled=!working,
                    label={Text(stringResource(R.string.ux_math_expr))},minLines=2,maxLines=4,modifier=Modifier.fillMaxWidth(),
                    supportingText={Text(expression.length.toString()+" / 240")})
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    OutlinedButton(enabled=!working,onClick={key("AC")},modifier=Modifier.weight(1f)){Text("AC")}
                    OutlinedButton(enabled=!working&&answer!=null,onClick={answer?.let{key(it)}},modifier=Modifier.weight(1f)){Text("Ans")}
                    OutlinedButton(enabled=!working,onClick={showKeypad=!showKeypad},modifier=Modifier.weight(1f)){SymbolLabel(LabSymbol.KEYBOARD,if(showKeypad)"123 ▴" else "123 ▾")}
                }
                FractionPreview(expression)
                if(showKeypad){
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    listOf("123","f(x)","ℂ").forEachIndexed{i,label->FilterChip(selected=keypadLevel==i,onClick={keypadLevel=i},label={Text(label)},leadingIcon={SymbolIcon(listOf(LabSymbol.KEYBOARD,LabSymbol.FORMULA,LabSymbol.COMPLEX)[i],modifier=Modifier.size(18.dp),tint=LocalContentColor.current)})}
                }
                val keyRows=when(keypadLevel){
                    1->listOf(listOf("sin(","cos(","tan(","sqrt("),listOf("asin(","acos(","atan(","exp("),listOf("ln(","log(","fact(","abs("),listOf("floor(","ceil(","^","⌫"))
                    2->listOf(listOf("i","pi","e","^"),listOf("re(","im(","conj(","arg("),listOf("sinh(","cosh(","tanh(","abs("),listOf("(",")","*","⌫"))
                    else->listOf(listOf("7","8","9","/"),listOf("4","5","6","*"),listOf("1","2","3","-"),listOf("0",".","i","+"),listOf("(",")","^","pi"),listOf("sin(","cos(","sqrt(","⌫"))
                }
                BoxWithConstraints(Modifier.fillMaxWidth()){
                    val wide=maxWidth>=600.dp
                    val rows=if(wide)keyRows.chunked(2).map{it.flatten()}else keyRows
                    Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                        rows.forEach{keys->
                            Row(horizontalArrangement=Arrangement.spacedBy(4.dp),modifier=Modifier.fillMaxWidth()){
                                keys.forEach{token->OutlinedButton(enabled=!working,onClick={key(token)},modifier=Modifier.weight(1f).heightIn(min=48.dp),contentPadding=PaddingValues(2.dp)){if(token=="⌫")SymbolIcon(LabSymbol.DELETE,token,Modifier.size(18.dp),LocalContentColor.current)else Text(token)}}
                            }
                        }
                    }
                }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    FilterChip(selected=showVariables,onClick={showVariables=!showVariables},label={Text("x, y ∈ ℂ")},leadingIcon={SymbolIcon(LabSymbol.COMPLEX,modifier=Modifier.size(18.dp),tint=LocalContentColor.current)})
                    FilterChip(selected=degrees,onClick={degrees=!degrees;clear()},enabled=!working,label={Text(if(degrees)"arg · °" else "arg · rad")},leadingIcon={SymbolIcon(LabSymbol.ANGLE,modifier=Modifier.size(18.dp),tint=LocalContentColor.current)})
                }
                if(showVariables){
                    MathField(x,{x=it;clear()},"x ∈ ℂ",80)
                    MathField(y,{y=it;clear()},"y ∈ ℂ",80)
                }
                Button(enabled=!working&&expression.isNotBlank(),onClick={val exp=expression;val at=x;val yInput=y;val deg=degrees;run{
                    val z=AdvancedMath.Expression.parse(exp).complexAt(AdvancedMath.Expression.parse(at).complex(),AdvancedMath.Expression.parse(yInput).complex())
                    val polar=runCatching{ComplexTools.polar(z)}.getOrNull()
                    val angle=polar?.radians?.let{if(deg)it*180/PI else it}
                    MathOutput(text=exp+" = "+complexText(z)+"\n|z| = "+(polar?.modulus?.let(::fmtMath)?:"—")+"\narg(z) = "+(angle?.let(::fmtMath)?:"—")+(if(angle==null)"" else if(deg)"°" else " rad")+"\nconj(z) = "+complexText(z.conjugate()),answer="("+z.re.toString()+"+("+z.im.toString()+")*i)",complex=listOf(z))
                }},modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.PLAY,stringResource(R.string.ux_math_run))}
                OutlinedButton(onClick={showTools=!showTools},modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.FORMULA,"CAS · √z · az²+bz+c "+(if(showTools)"▴" else "▾"))}
                if(showTools){
                MathField(rootDegree,{rootDegree=it;clear()},"n ∈ [1,64]",2)
                OutlinedButton(enabled=!working,onClick={val exp=expression;val at=x;val yInput=y;val n=rootDegree;run{
                    val z=AdvancedMath.Expression.parse(exp).complexAt(AdvancedMath.Expression.parse(at).complex(),AdvancedMath.Expression.parse(yInput).complex())
                    val roots=ComplexTools.roots(z,n.toInt());MathOutput(text=roots.mapIndexed{i,r->"z"+(i+1)+" = "+complexText(r)}.joinToString("\n"),complex=roots)
                }}){SymbolLabel(LabSymbol.ROOT,"ⁿ√z")}
                MathField(quadratic,{quadratic=it;clear()},"a, b, c · az²+bz+c=0",720,true)
                OutlinedButton(enabled=!working,onClick={val input=quadratic;run{
                    val c=input.lineSequence().filter{it.isNotBlank()}.map{AdvancedMath.Expression.parse(it).complex()}.toList()
                    require(c.size==3);val r=ComplexTools.quadratic(c[0],c[1],c[2])
                    MathOutput(text="z₁ = "+complexText(r.first)+"\nz₂ = "+complexText(r.second)+"\nε = "+fmtMath(r.maxResidual),complex=listOf(r.first,r.second))
                }}){SymbolLabel(LabSymbol.EQUATION,"az²+bz+c=0")}
                OutlinedButton(enabled=!working,onClick={val exp=expression;run{
                    val r=AdvancedMath.simplifyRational(exp)
                    val factored=if(r.denominator=="1")r.factoredNumerator else "("+r.factoredNumerator+")/("+r.factoredDenominator+")"
                    val restrictions=r.exclusions.joinToString("\n"){ "("+it+") ≠ 0" }
                    MathOutput(text=exp+" = "+r.expression+"\n= "+factored+(if(restrictions.isEmpty())"" else "\n"+restrictions))
                }}){SymbolLabel(LabSymbol.FRACTION,"CAS · x")}
                }
            }
            1->{
                Text(stringResource(R.string.ux_math_graph_hint),style=MaterialTheme.typography.bodySmall)
                MathField(f,{f=it;clear()},stringResource(R.string.ux_math_f1));MathField(g,{g=it;clear()},stringResource(R.string.ux_math_f2))
                MathField(a,{a=it;clear()},"X min",30);MathField(b,{b=it;clear()},"X max",30)
                MathField(low,{low=it;clear()},stringResource(R.string.ux_math_ymin),30);MathField(high,{high=it;clear()},stringResource(R.string.ux_math_ymax),30)
                Button(enabled=!working,onClick={val f0=f;val g0=g;val aa=a;val bb=b;val ll=low;val hh=high
                    run{val left=aa.toDouble();val right=bb.toDouble();val lo=ll.toDouble();val hi=hh.toDouble();require(lo.isFinite()&&hi.isFinite()&&lo<hi&&abs(lo)<=1e12&&abs(hi)<=1e12)
                        val fn=AdvancedMath.Expression.parse(f0);val gn=if(g0.isBlank())null else AdvancedMath.Expression.parse(g0)
                        val p=PlotSampling.sample(fn,left,right)
                        val q=gn?.let{PlotSampling.sample(it,left,right)}
                        require(p.points.any{it.y!=null}||q?.points?.any{it.y!=null}==true)
                        MathOutput(plot=MathPlot(left,right,lo,hi,p,q,fn,gn))}
                }){SymbolLabel(LabSymbol.GRAPH,stringResource(R.string.ux_math_plot))}
            }
            2->{
                Text(stringResource(R.string.ux_math_numeric_hint),style=MaterialTheme.typography.bodySmall)
                listOf(R.string.ux_math_derivative,R.string.ux_math_integral,R.string.ux_math_root).forEachIndexed{index,id->FilterChip(selected=mode==index,enabled=!working,onClick={mode=index;clear()},label={Text(stringResource(id))},leadingIcon={SymbolIcon(listOf(LabSymbol.DERIVATIVE,LabSymbol.INTEGRAL,LabSymbol.ROOT)[index],modifier=Modifier.size(18.dp),tint=LocalContentColor.current)})}
                MathField(calc,{calc=it;clear()},stringResource(R.string.ux_math_f1))
                MathField(ca,{ca=it;clear()},if(mode==0)"x" else "a",30)
                if(mode!=0)MathField(cb,{cb=it;clear()},"b",30)
                if(mode==1)IntegralPreview(calc,ca,cb)
                Button(enabled=!working,onClick={val ex=calc;val start=ca;val end=cb;val operation=mode
                    run{val fn=AdvancedMath.Expression.parse(ex);val av=start.toDouble();val value=when(operation){
                        0->"f′("+fmtMath(av)+") = "+fmtMath(AdvancedMath.derivative(fn,av))
                        1->{val bv=end.toDouble();val r=AdaptiveQuadrature.integrate(fn::real,av,bv);"∫ ["+fmtMath(av)+", "+fmtMath(bv)+"] "+ex+" dx ≈ "+(r.value?.let(::fmtMath)?:"—")+"\n"+estimateLabel+": "+(r.estimatedError?.let(::fmtMath)?:"—")+"\nN = "+r.evaluations+" · "+r.status.name}
                        else->"x ≈ "+fmtMath(AdvancedMath.root(fn,av,end.toDouble()))
                    };MathOutput(text=value)}
                }){SymbolLabel(LabSymbol.PLAY,stringResource(R.string.ux_math_run))}
                if(mode in 0..1)OutlinedButton(enabled=!working,onClick={val ex=calc;val integralMode=mode==1;run{
                    val r=if(integralMode)AdvancedMath.symbolicIntegral(ex)else AdvancedMath.symbolicDerivative(ex)
                    MathOutput(text=r.expression+(if(integralMode)" + C" else "")+"\n\n"+r.steps.joinToString("\n"))
                }},modifier=Modifier.fillMaxWidth()){SymbolLabel(LabSymbol.DOCUMENT,stringResource(R.string.ux_calc_steps))}
            }
            3->{
                Text(stringResource(R.string.ux_math_matrix_hint),style=MaterialTheme.typography.bodySmall)
                MathField(matrix,{matrix=it;clear()},"[A | b]",2000,true)
                MatrixPreview(matrix)
                Button(enabled=!working,onClick={val m=matrix;run{
                    val rows=m.lineSequence().filter{it.isNotBlank()}.map{it.trim().split(Regex("\\s+")).map(String::toDouble)}.toList()
                    val r=NumericalAlgebra.solve(rows)
                    MathOutput(text=r.values.mapIndexed{i,v->"x"+(i+1)+" = "+fmtMath(v)}.joinToString("\n")+"\n"+determinant+": "+fmtMath(r.determinant))
                }}){SymbolLabel(LabSymbol.PLAY,stringResource(R.string.ux_math_run))}
            }
            4->{
                Text(stringResource(R.string.ux_math_graph_theory),style=MaterialTheme.typography.bodySmall)
                MathField(edges,{edges=it;clear()},stringResource(R.string.ux_math_edges),6000,true)
                MathField(source,{source=it;clear()},stringResource(R.string.ux_math_source),16);MathField(target,{target=it;clear()},stringResource(R.string.ux_math_target),16)
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Checkbox(directed,{directed=it;clear()});Text(stringResource(R.string.ux_math_directed))}
                Button(enabled=!working,onClick={val es=edges;val from=source.trim();val to=target.trim();val dir=directed;run{
                    val list=es.lineSequence().filter{it.isNotBlank()}.map{line->val s=line.trim().split(Regex("\\s+"));require(s.size==3);WeightedGraphs.Edge(s[0],s[1],s[2].toDouble())}.toList()
                    val r=WeightedGraphs.shortest(list,from,to,dir)
                    MathOutput(text=if(r==null)noPath else pathLabel+": "+r.vertices.joinToString(" → ")+"\n"+costLabel+": "+fmtMath(r.distance),graph=GraphView(list,r,dir))
                }}){SymbolLabel(LabSymbol.PLAY,stringResource(R.string.ux_math_run))}
            }
        }
        if(working){LinearProgressIndicator(Modifier.fillMaxWidth());Text(stringResource(R.string.ux_math_processing));TextButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}}
        if(error)Text(stringResource(R.string.ux_math_invalid),color=MaterialTheme.colorScheme.error)
        result?.let{value->OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(stringResource(R.string.ux_math_result),style=MaterialTheme.typography.titleMedium);SelectionContainer{Text(value,style=MaterialTheme.typography.bodyLarge)};ShareCalculation(value);TextButton(onClick={clipboard.setText(AnnotatedString(value))}){SymbolLabel(LabSymbol.COPY,stringResource(R.string.copy_result))}}}}
        complexPoints?.let{ComplexPlane(it)}
        plot?.let{FunctionCanvas(it)}
        graph?.let{GraphCanvas(it)}
        if(storageError)Text(stringResource(R.string.ux_calc_storage_error),color=MaterialTheme.colorScheme.error)
        if(tab==0)CalculatorLibrary(expression,{exp,oldX,oldY->editor=TextFieldValue(exp,TextRange(exp.length));oldX?.let{x=it};oldY?.let{y=it};clear()},libraryRevision,!working)
        if(tab!=0&&history.isNotEmpty()){
            Text(stringResource(R.string.ux_math_history),style=MaterialTheme.typography.titleMedium)
            history.take(5).forEach{entry->OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(8.dp)){Text(entry,style=MaterialTheme.typography.bodySmall,maxLines=4);TextButton(onClick={clipboard.setText(AnnotatedString(entry))}){SymbolLabel(LabSymbol.COPY,stringResource(R.string.copy_result))}}}}
            TextButton(onClick={history=arrayListOf();clear()}){Text(stringResource(R.string.ux_math_clear))}
        }
    }
}
@Composable private fun FunctionCanvas(p:MathPlot){
    val primary=MaterialTheme.colorScheme.primary;val secondary=MaterialTheme.colorScheme.tertiary;val grid=MaterialTheme.colorScheme.outlineVariant
    var cursor by remember(p){mutableFloatStateOf(.5f)}
    var view by remember(p){mutableStateOf(PlotViewport())}
    val candidateLeft=p.a+(p.b-p.a)*view.left;val candidateRight=candidateLeft+(p.b-p.a)*view.width
    val left=if(candidateRight>candidateLeft)candidateLeft else p.a;val right=if(candidateRight>candidateLeft)candidateRight else p.b
    var first by remember(p){mutableStateOf(p.first)}
    var second by remember(p){mutableStateOf(p.second)}
    var sampledBounds by remember(p){mutableStateOf(p.a to p.b)}
    var sampleError by remember(p){mutableStateOf(false)}
    val loading=sampledBounds!=(left to right)
    LaunchedEffect(p,left,right){
        sampleError=false
        if(left==p.a&&right==p.b){first=p.first;second=p.second;sampledBounds=left to right;return@LaunchedEffect}
        delay(120)
        try{
            val samples=withContext(Dispatchers.Default){
                val task=currentCoroutineContext()
                PlotSampling.sample(p.f,left,right,801){task.ensureActive()} to p.g?.let{PlotSampling.sample(it,left,right,801){task.ensureActive()}}
            }
            ensureActive();first=samples.first;second=samples.second;sampledBounds=left to right
        }catch(e:CancellationException){throw e}catch(e:Exception){sampleError=true}
    }
    val cursorX=left+(right-left)*cursor
    val rows=first.points
    val cursorIndex=remember(first,cursorX){rows.indices.minByOrNull{abs(rows[it].x-cursorX)}?:0}
    Text("f(x)",color=primary);if(p.g!=null)Text("g(x)",color=secondary)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        listOf("+","−","←","→","1:1").forEach{key->OutlinedButton(onClick={view=when(key){"+"->view.transform(1.5,0.0);"−"->view.transform(1/1.5,0.0);"←"->view.transform(1.0,0.25);"→"->view.transform(1.0,-0.25);else->PlotViewport()}},modifier=Modifier.heightIn(min=48.dp),contentPadding=PaddingValues(8.dp)){Text(key)}}
    }
    if(loading&&!sampleError)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(sampleError)Text(stringResource(R.string.ux_math_invalid),color=MaterialTheme.colorScheme.error)
    Canvas(Modifier.fillMaxWidth().height(280.dp).semantics{contentDescription="f(x), g(x)"}.pointerInput(p){detectTransformGestures{centroid,pan,zoom,_->if(size.width>0&&zoom.isFinite()&&zoom>0f&&pan.x.isFinite()&&centroid.x.isFinite())view=view.transform(zoom.toDouble(),pan.x.toDouble()/size.width,(centroid.x.toDouble()/size.width).coerceIn(0.0,1.0))}}){
        fun px(x:Double)=((x-left)/(right-left)*size.width).toFloat()
        fun py(y:Double)=((p.hi-y)/(p.hi-p.lo)*size.height).coerceIn(-4.0*size.height,5.0*size.height).toFloat()
        for(i in 0..8){val x=size.width*i/8;val y=size.height*i/8;drawLine(grid,Offset(x,0f),Offset(x,size.height));drawLine(grid,Offset(0f,y),Offset(size.width,y))}
        if(0.0 in left..right)drawLine(grid,Offset(px(0.0),0f),Offset(px(0.0),size.height),3f)
        if(0.0 in p.lo..p.hi)drawLine(grid,Offset(0f,py(0.0)),Offset(size.width,py(0.0)),3f)
        clipRect{
            fun drawSeries(series:PlotSampling.Series,color:androidx.compose.ui.graphics.Color){
                val points=series.points
                for(i in 0 until points.lastIndex){
                    if(i in series.breaks)continue
                    val a=points[i];val b=points[i+1];val ya=a.y;val yb=b.y
                    if(b.x>=left&&a.x<=right&&ya!=null&&yb!=null&&abs(ya-yb)<(p.hi-p.lo)*.7){
                        drawLine(color,Offset(px(a.x),py(ya)),Offset(px(b.x),py(yb)),2.5f)
                    }
                }
            }
            drawSeries(first,primary);second?.let{drawSeries(it,secondary)}
            val cx=px(cursorX)
            drawLine(grid,Offset(cx,0f),Offset(cx,size.height),2f)
            if(!loading){
                rows[cursorIndex].y?.takeIf{it in p.lo..p.hi}?.let{drawCircle(primary,4.dp.toPx(),Offset(px(rows[cursorIndex].x),py(it)))}
                second?.points?.getOrNull(cursorIndex)?.let{point->point.y?.takeIf{it in p.lo..p.hi}?.let{drawCircle(secondary,4.dp.toPx(),Offset(px(point.x),py(it)))}}
            }
        }
    }
    Text("X: "+fmtMath(left)+" … "+fmtMath(right)+"  ·  Y: "+fmtMath(p.lo)+" … "+fmtMath(p.hi),style=MaterialTheme.typography.bodySmall)
    Text(stringResource(R.string.ux_math_cursor),style=MaterialTheme.typography.titleSmall)
    Slider(value=cursor,onValueChange={cursor=it})
    if(!loading){
        Text("x = "+fmtMath(rows[cursorIndex].x)+" · f(x) = "+(rows[cursorIndex].y?.let(::fmtMath)?:"—"))
        if(second!=null)Text("g(x) = "+(second?.points?.getOrNull(cursorIndex)?.y?.let(::fmtMath)?:"—"))
    }
    Text(stringResource(R.string.ux_math_cursor_hint),style=MaterialTheme.typography.bodySmall)
}

@Composable private fun GraphCanvas(g:GraphView){
    val nodes=remember(g){g.edges.flatMap{listOf(it.from,it.to)}.distinct().sorted()}
    val route=g.path?.vertices?.zipWithNext().orEmpty()
    val onSurface=MaterialTheme.colorScheme.onSurface
    val accent=MaterialTheme.colorScheme.primary
    val muted=MaterialTheme.colorScheme.outline
    val bg=MaterialTheme.colorScheme.surface
    Text(stringResource(R.string.ux_math_graph_visual),style=MaterialTheme.typography.titleMedium)
    if(nodes.size>20){Text(stringResource(R.string.ux_math_graph_large),style=MaterialTheme.typography.bodySmall);return}
    Canvas(Modifier.fillMaxWidth().height(300.dp)){
        val center=Offset(size.width/2,size.height/2)
        val radius=(min(size.width,size.height)/2-36.dp.toPx()).coerceAtLeast(1f)
        val nodeRadius=if(nodes.size>12)9.dp.toPx() else 15.dp.toPx()
        val positions=nodes.mapIndexed{i,n->val angle=-PI/2+2*PI*i/nodes.size;n to (center+Offset((radius*cos(angle)).toFloat(),(radius*sin(angle)).toFloat()))}.toMap()
        val textPaint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{
            color=onSurface.toArgb();textAlign=android.graphics.Paint.Align.CENTER;textSize=10.dp.toPx()
        }
        fun text(s:String,p:Offset){drawContext.canvas.nativeCanvas.drawText(s,p.x,p.y,textPaint)}
        val selected=route.mapNotNull{(a,b)->g.edges.filter{it.from==a&&it.to==b||(!g.directed&&it.from==b&&it.to==a)}.minByOrNull{it.weight}}.toSet()
        g.edges.forEach{e->
            val a=positions.getValue(e.from);val b=positions.getValue(e.to)
            val color=if(e in selected)accent else muted.copy(alpha=.65f)
            if(e.from==e.to){drawCircle(color,nodeRadius*1.35f,a+Offset(0f,-nodeRadius),style=androidx.compose.ui.graphics.drawscope.Stroke(2f));return@forEach}
            val delta=b-a;val length=delta.getDistance()
            if(length<=nodeRadius*2)return@forEach
            val v=delta/length;val start=a+v*nodeRadius;val end=b-v*nodeRadius
            drawLine(color,start,end,if(e in selected)4f else 1.5f)
            if(g.directed){val wing=Offset(-v.y,v.x);val back=end-v*10.dp.toPx();drawLine(color,end,back+wing*4.dp.toPx(),2f);drawLine(color,end,back-wing*4.dp.toPx(),2f)}
            if(nodes.size<=10&&g.edges.size<=18)text(fmtMath(e.weight),((a+b)/2f)+Offset(0f,-4.dp.toPx()))
        }
        nodes.forEach{n->
            val p=positions.getValue(n);val active=n in g.path?.vertices.orEmpty()
            drawCircle(bg,nodeRadius,p);drawCircle(if(active)accent else muted,nodeRadius,p,style=androidx.compose.ui.graphics.drawscope.Stroke(if(active)3f else 1.5f))
            text(n.take(8),p+Offset(0f,3.dp.toPx()))
        }
    }
    Text(stringResource(R.string.ux_math_graph_visual_hint),style=MaterialTheme.typography.bodySmall)
}
