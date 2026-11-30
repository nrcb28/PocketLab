package com.pocketlab.android
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import com.pocketlab.domain.*
import com.pocketlab.android.data.SessionStore
import kotlinx.coroutines.*
import java.util.Locale
import kotlin.math.*

private fun fmt(v:Double)=String.format(Locale.ROOT,"%.8g",v)
private fun words(s:String)=s.trim().split(Regex("\\s+"))
private data class LabOutput(val text:String,val mesh:List<List<Double?>>?=null,val curve:List<Pair<Double,Double>?>?=null,val arrows:List<FieldPlots.Arrow>?=null,val fieldBounds:FieldPlots.Bounds?=null,val raster:FractalMath.Raster?=null,val roots:List<ComplexValue>?=null,val latex:String?=null)
private fun labModeSymbol(id:Int):LabSymbol=when(id){
    R.string.ux_lab_poly->LabSymbol.FORMULA
    R.string.ux_lab_taylor->LabSymbol.FORMULA
    R.string.ux_lab_surface->LabSymbol.SURFACE
    R.string.ux_lab_ode->LabSymbol.MATH
    R.string.ux_lab_inverse->LabSymbol.MATRIX
    R.string.ux_lab_eigen->LabSymbol.MATRIX
    R.string.ux_lab_graphs->LabSymbol.GRAPH
    R.string.ux_lab_fourier->LabSymbol.WAVE
    R.string.ux_lab_laplace->LabSymbol.WAVE
    R.string.ux_lab_linear->LabSymbol.MATRIX
    R.string.ux_lab_truth->LabSymbol.LOGIC
    R.string.ux_lab_base->LabSymbol.BASE
    R.string.ux_lab_mc->LabSymbol.PROBABILITY
    R.string.ux_lab_symbolic->LabSymbol.FORMULA
    R.string.ux_lab_bool_expr->LabSymbol.LOGIC
    R.string.ux_lab_series->LabSymbol.FORMULA
    R.string.ux_precision_integral->LabSymbol.INTEGRAL
    R.string.ux_precision_roots->LabSymbol.ROOT
    R.string.ux_precision_eigen->LabSymbol.MATRIX
    R.string.ux_kernel_exact_int->LabSymbol.BASE
    R.string.ux_kernel_exact_dec->LabSymbol.BASE
    R.string.ux_kernel_exact_comb->LabSymbol.BASE
    R.string.ux_kernel_poly_ops->LabSymbol.FORMULA
    R.string.ux_kernel_lu->LabSymbol.MATRIX
    R.string.ux_kernel_qr->LabSymbol.MATRIX
    R.string.ux_kernel_svd->LabSymbol.MATRIX
    R.string.ux_kernel_poly_fit->LabSymbol.STATS
    R.string.ux_kernel_fft->LabSymbol.WAVE
    R.string.ux_kernel_conv->LabSymbol.WAVE
    R.string.ux_kernel_gradient->LabSymbol.DERIVATIVE
    R.string.ux_kernel_limit->LabSymbol.LIMIT
    R.string.ux_kernel_newton->LabSymbol.ROOT
    R.string.ux_kernel_nonlinear->LabSymbol.EQUATION
    R.string.ux_kernel_descent->LabSymbol.OPTIMIZE
    R.string.ux_opt_factor->LabSymbol.FORMULA
    R.string.ux_opt_simplify->LabSymbol.FORMULA
    R.string.ux_opt_simplex->LabSymbol.OPTIMIZE
    R.string.ux_opt_probability->LabSymbol.PROBABILITY
    R.string.ux_opt_hypothesis->LabSymbol.STATS
    R.string.ux_opt_parametric->LabSymbol.GRAPH
    R.string.ux_opt_polar->LabSymbol.GRAPH
    R.string.ux_bench_title->LabSymbol.BENCH
    R.string.ux_inference_simplex2->LabSymbol.OPTIMIZE
    R.string.ux_inference_tails->LabSymbol.PROBABILITY
    R.string.ux_inference_ttest->LabSymbol.STATS
    R.string.ux_extended_interval->LabSymbol.STATS
    R.string.ux_extended_anova->LabSymbol.STATS
    R.string.ux_extended_regression->LabSymbol.STATS
    R.string.ux_extended_autodiff->LabSymbol.DERIVATIVE
    R.string.ux_extended_adaptiveode->LabSymbol.MATH
    R.string.ux_extended_device->LabSymbol.CHIP
    R.string.ux_extended_matrix->LabSymbol.MATRIX
    R.string.ux_extended_implicit->LabSymbol.GRAPH
    R.string.ux_extended_vectors->LabSymbol.VECTOR
    R.string.ux_extended_number->LabSymbol.MATH
    R.string.ux_new_complex_roots->LabSymbol.ROOT
    R.string.ux_new_complex_system->LabSymbol.MATRIX
    R.string.ux_new_decimal_complex->LabSymbol.COMPLEX
    R.string.ux_new_fractal->LabSymbol.FRACTAL
    R.string.ux_new_laplace_finite->LabSymbol.INTEGRAL
    R.string.ux_new_z_finite->LabSymbol.WAVE
    R.string.ux_new_partial->LabSymbol.FORMULA
    R.string.ux_system_tensor->LabSymbol.TENSOR
    R.string.ux_system_odesystem->LabSymbol.NODES
    R.string.ux_sparse_sparse->LabSymbol.MATH
    R.string.ux_sparse_adaptive_system->LabSymbol.NODES
    R.string.ux_spectral_svd->LabSymbol.MATRIX
    R.string.ux_spectral_eigen->LabSymbol.MATRIX
    R.string.ux_spectral_fractions->LabSymbol.FRACTION
    R.string.ux_large_pinv->LabSymbol.MATRIX
    R.string.ux_large_pca->LabSymbol.STATS
    R.string.ux_large_cholesky->LabSymbol.MATRIX
    R.string.ux_large_iterative->LabSymbol.MATRIX
    R.string.ux_large_large_product->LabSymbol.MATRIX
    R.string.ux_large_inverse_laplace->LabSymbol.INTEGRAL
    R.string.ux_large_inverse_z->LabSymbol.WAVE
    R.string.ux_large_decimal->LabSymbol.BASE
    R.string.ux_large_box->LabSymbol.OPTIMIZE
    R.string.ux_large_stiff->LabSymbol.NODES
    R.string.ux_large_latex->LabSymbol.DOCUMENT
    R.string.ux_photo_expression->LabSymbol.CAMERA
    R.string.ux_photo_graph->LabSymbol.GRAPH
    R.string.ux_visual_equation->LabSymbol.ROOT
    R.string.ux_visual_definite->LabSymbol.INTEGRAL
    R.string.ux_relation_title->LabSymbol.EQUATION
    R.string.ux_next_trans->LabSymbol.ROOT
    R.string.ux_next_limit->LabSymbol.LIMIT
    R.string.ux_next_physics->LabSymbol.FORCE
    else->LabSymbol.MATH
}

@Composable internal fun MathLaboratoryPanel(initialMode:Int=0,initialInput:String?=null,autoRun:Boolean=false){
    val modes=listOf(R.string.ux_lab_poly,R.string.ux_lab_taylor,R.string.ux_lab_surface,R.string.ux_lab_ode,R.string.ux_lab_inverse,R.string.ux_lab_eigen,R.string.ux_lab_graphs,R.string.ux_lab_fourier,R.string.ux_lab_laplace,R.string.ux_lab_linear,R.string.ux_lab_truth,R.string.ux_lab_base,R.string.ux_lab_mc,R.string.ux_lab_symbolic,R.string.ux_lab_bool_expr,R.string.ux_lab_series,R.string.ux_precision_integral,R.string.ux_precision_roots,R.string.ux_precision_eigen,R.string.ux_kernel_exact_int,R.string.ux_kernel_exact_dec,R.string.ux_kernel_exact_comb,R.string.ux_kernel_poly_ops,R.string.ux_kernel_lu,R.string.ux_kernel_qr,R.string.ux_kernel_svd,R.string.ux_kernel_poly_fit,R.string.ux_kernel_fft,R.string.ux_kernel_conv,R.string.ux_kernel_gradient,R.string.ux_kernel_limit,R.string.ux_kernel_newton,R.string.ux_kernel_nonlinear,R.string.ux_kernel_descent,R.string.ux_opt_factor,R.string.ux_opt_simplify,R.string.ux_opt_simplex,R.string.ux_opt_probability,R.string.ux_opt_hypothesis,R.string.ux_opt_parametric,R.string.ux_opt_polar,R.string.ux_bench_title,R.string.ux_inference_simplex2,R.string.ux_inference_tails,R.string.ux_inference_ttest,R.string.ux_extended_interval,R.string.ux_extended_anova,R.string.ux_extended_regression,R.string.ux_extended_autodiff,R.string.ux_extended_adaptiveode,R.string.ux_extended_device,R.string.ux_extended_matrix,R.string.ux_extended_implicit,R.string.ux_extended_vectors,R.string.ux_extended_number,R.string.ux_new_complex_roots,R.string.ux_new_complex_system,R.string.ux_new_decimal_complex,R.string.ux_new_fractal,R.string.ux_new_laplace_finite,R.string.ux_new_z_finite,R.string.ux_new_partial,R.string.ux_system_tensor,R.string.ux_system_odesystem,R.string.ux_sparse_sparse,R.string.ux_sparse_adaptive_system,R.string.ux_spectral_svd,R.string.ux_spectral_eigen,R.string.ux_spectral_fractions,R.string.ux_large_pinv,R.string.ux_large_pca,R.string.ux_large_cholesky,R.string.ux_large_iterative,R.string.ux_large_large_product,R.string.ux_large_inverse_laplace,R.string.ux_large_inverse_z,R.string.ux_large_decimal,R.string.ux_large_box,R.string.ux_large_stiff,R.string.ux_large_latex,R.string.ux_photo_expression,R.string.ux_photo_graph,R.string.ux_visual_equation,R.string.ux_visual_definite,R.string.ux_relation_title,R.string.ux_next_trans,R.string.ux_next_limit,R.string.ux_next_physics)
    val hints=listOf(R.string.ux_lab_poly_hint,R.string.ux_lab_taylor_hint,R.string.ux_lab_surface_hint,R.string.ux_lab_ode_hint,R.string.ux_lab_inverse_hint,R.string.ux_lab_eigen_hint,R.string.ux_lab_graph_hint,R.string.ux_lab_fourier_hint,R.string.ux_lab_laplace_hint,R.string.ux_lab_linear_hint,R.string.ux_lab_truth_hint,R.string.ux_lab_base_hint,R.string.ux_lab_mc_hint,R.string.ux_lab_symbolic_hint,R.string.ux_lab_bool_hint,R.string.ux_lab_series_hint,R.string.ux_precision_integral_hint,R.string.ux_precision_roots_hint,R.string.ux_precision_eigen_hint,R.string.ux_kernel_exact_int_hint,R.string.ux_kernel_exact_dec_hint,R.string.ux_kernel_exact_comb_hint,R.string.ux_kernel_poly_ops_hint,R.string.ux_kernel_lu_hint,R.string.ux_kernel_qr_hint,R.string.ux_kernel_svd_hint,R.string.ux_kernel_poly_fit_hint,R.string.ux_kernel_fft_hint,R.string.ux_kernel_conv_hint,R.string.ux_kernel_gradient_hint,R.string.ux_kernel_limit_hint,R.string.ux_kernel_newton_hint,R.string.ux_kernel_nonlinear_hint,R.string.ux_kernel_descent_hint,R.string.ux_opt_factor_hint,R.string.ux_opt_simplify_hint,R.string.ux_opt_simplex_hint,R.string.ux_opt_probability_hint,R.string.ux_opt_hypothesis_hint,R.string.ux_opt_parametric_hint,R.string.ux_opt_polar_hint,R.string.ux_bench_hint,R.string.ux_inference_simplex2_hint,R.string.ux_inference_tails_hint,R.string.ux_inference_ttest_hint,R.string.ux_extended_interval_hint,R.string.ux_extended_anova_hint,R.string.ux_extended_regression_hint,R.string.ux_extended_autodiff_hint,R.string.ux_extended_adaptiveode_hint,R.string.ux_extended_device_hint,R.string.ux_extended_matrix_hint,R.string.ux_extended_implicit_hint,R.string.ux_extended_vectors_hint,R.string.ux_extended_number_hint,R.string.ux_new_complex_roots_hint,R.string.ux_new_complex_system_hint,R.string.ux_new_decimal_complex_hint,R.string.ux_new_fractal_hint,R.string.ux_new_laplace_finite_hint,R.string.ux_new_z_finite_hint,R.string.ux_new_partial_hint,R.string.ux_system_tensor_hint,R.string.ux_system_odesystem_hint,R.string.ux_sparse_sparse_hint,R.string.ux_sparse_adaptive_system_hint,R.string.ux_spectral_svd_hint,R.string.ux_spectral_eigen_hint,R.string.ux_spectral_fractions_hint,R.string.ux_large_pinv_hint,R.string.ux_large_pca_hint,R.string.ux_large_cholesky_hint,R.string.ux_large_iterative_hint,R.string.ux_large_large_product_hint,R.string.ux_large_inverse_laplace_hint,R.string.ux_large_inverse_z_hint,R.string.ux_large_decimal_hint,R.string.ux_large_box_hint,R.string.ux_large_stiff_hint,R.string.ux_large_latex_hint,R.string.ux_photo_expression_hint,R.string.ux_photo_graph_hint,R.string.ux_visual_equation_hint,R.string.ux_visual_definite_hint,R.string.ux_relation_hint,R.string.ux_next_trans_hint,R.string.ux_next_limit_hint,R.string.ux_next_physics_hint)
    val examples=listOf("1 0 3","1 0 3\n1 2","x^2-y^2\n-2 2 -2 2","y\n0 1 1 100","2 1\n1 2","2 1 2","KRUSKAL A 0\nA B 2\nB C 3\nA C 9","1 0 -1 0 1 0 -1 0","1\n1 20","3 2 10\n1 1 4\n1 0 2","2 8","FF 16 10","100000 42","D\nx*sin(x)","!(A^B)","exp(x)*sin(x)\n0 5","sin(x)\n0 3.141592653589793 1e-8","x^3-x\n-2 2 1000","2 1 0\n1 2 0\n0 0 4","+ 9223372036854775807 1","/ 80 1 7","C 100 50","*\n1 1\n1 -1","0 2\n1 3","1 0 1\n1 1 3\n1 2 5","3 0\n0 2\n0 0","2\n-2 5\n-1 2\n0 1\n1 2\n2 5","FFT\n1\n0\n-1\n0","1 2\n3 4","x^2+3*y^2\n2 1","sin(x)/x\n0","x^2-2\n1 1e-9","x+y-3\nx-y-1\n0 0 1e-8","(x-1)^2+(y+2)^2\n0 0 1e-7","-1 0 1","-1 0 1\n-1 1","3 2\n1 1 4\n1 0 2","BINOM 10 5 0.5","Z 2 0 1 1","cos(x)\nsin(x)\n0 6.283185307","cos(3*x)\n0 6.283185307","4096 7 2","1\n-1 -2\n1 5","T 2.2281388519649385 10","WELCH\n1 2 3\n2 3 4","*\n0.1 0.2\n0.3 0.4","1 2 3\n4 5 6","0 0 3\n1 0 5\n0 1 -1\n2 3 -5\n4 -2 19","sin(x*y)+x^3\n2 0.4","y\n0 1 2 1e-9 1e-7","DEVICE","2 3 2\n1 2 3 4 5 6\n7 8 9 10 11 12","x^2+y^2-1\n-2 2 -2 2","-y\nx\n-2 2 -2 2","CRT\n2 6\n5 9","1\n0\n0\n-1","1+i 2 3-i\ni 3-i 2+4i","+ 80\n0.1 0.2\n0.2 0.1","MANDELBROT\n-0.5 0 3 256 160","1\n1+i\n5","2\n1\n2\n3","x^2*y+sin(y)","CONTRACT\n2 3\n1 2 3 4 5 6\n3 2\n7 8 9 10 11 12","y\n-x\n0 1.5707963267948966 128\n1 0","3 3\n0 0 2\n1 2 3\n2 1 4\n1 2 3","y\n-x\n0 1.5707963267948966 1e-10 1e-9\n1 0","3 0\n0 2\n0 0","1 i\n-i 1","1 0 1 -1","1 0\n0 2\n0 0","1 2\n2 4\n3 6","4 2\n2 3","CG 10000 4 -1 1e-8 100","DIAGONAL 1024 2 3","2\n1 -1","5\n1 0.5","EXP 80 1","(x-3)^2+(y-2)^2\n0 0 -1 1 -1 4","-1000*y\n0 1 1 128","\\frac{x^{2}+1}{\\sqrt{x}}+\\int_{0}^{1}x dx","(2+3i)/(1-i)","sin(x)\n-10 10","x^2-5*x+6=0","sin(x)\n0\npi","(x-2)/(x-1)>=0","cos(x)=x\n0\n1","(x^2-1)/(x-1)\n1","Calcula la velocidad de 100 m en 20 s")
    var mode by rememberSaveable{mutableIntStateOf(initialMode.coerceIn(modes.indices))}
    var input by rememberSaveable{mutableStateOf(initialInput?:examples[mode])}
    var autoConsumed by rememberSaveable{mutableStateOf(false)}
    var expanded by remember{mutableStateOf(false)}
    var query by remember{mutableStateOf("")}
    var output by remember{mutableStateOf<LabOutput?>(null)}
    var error by remember{mutableStateOf(false)}
    var working by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    var job by remember{mutableStateOf<Job?>(null)}
    val clipboard=LocalClipboardManager.current
    val context=LocalContext.current
    val components=stringResource(R.string.ux_lab_components)
    val noSolution=stringResource(R.string.ux_lab_no_solution)
    val allReal=stringResource(R.string.ux_visual_all_real)
    val derivative=stringResource(R.string.ux_math_derivative)
    val integral=stringResource(R.string.ux_math_integral)
    val estimate=stringResource(R.string.ux_math_error_est)
    val converged=stringResource(R.string.ux_precision_converged)
    val notConverged=stringResource(R.string.ux_precision_not_converged)
    val evaluations=stringResource(R.string.ux_precision_evaluations)
    val noRoots=stringResource(R.string.ux_precision_no_roots)
    val quotient=stringResource(R.string.ux_kernel_quotient)
    val remainder=stringResource(R.string.ux_kernel_remainder)
    val stationary=stringResource(R.string.ux_kernel_stationary)
    val outputTruncated=stringResource(R.string.ux_kernel_truncated)
    val partialFactor=stringResource(R.string.ux_opt_partial)
    val lp2Statuses=TwoPhaseSimplex.Status.entries.map{stringResource(when(it){TwoPhaseSimplex.Status.OPTIMAL->R.string.ux_opt_optimal;TwoPhaseSimplex.Status.INFEASIBLE->R.string.ux_inference_infeasible;TwoPhaseSimplex.Status.UNBOUNDED->R.string.ux_opt_unbounded;else->R.string.ux_precision_not_converged})}
    val benchUnavailable=stringResource(R.string.ux_bench_unavailable)
    val benchPass=stringResource(R.string.ux_bench_pass)
    val benchFail=stringResource(R.string.ux_bench_fail)
    val benchBatch=stringResource(R.string.ux_bench_batch)
    val domainWarning=stringResource(R.string.ux_opt_domain)
    val statuses=Simplex.Status.entries.map{stringResource(when(it){Simplex.Status.OPTIMAL->R.string.ux_opt_optimal;Simplex.Status.UNBOUNDED->R.string.ux_opt_unbounded;Simplex.Status.ITERATION_LIMIT->R.string.ux_precision_not_converged;Simplex.Status.NUMERICAL_FAILURE->R.string.ux_precision_not_converged})}
    val nativeBackend=stringResource(R.string.ux_kernel_native_backend)
    val rustBackend=stringResource(R.string.ux_kernel_rust_backend)
    val managedBackend=stringResource(R.string.ux_kernel_managed_backend)
    fun execute(){
        if(working||input.isBlank())return

        val raw=input;val op=mode;working=true;error=false;output=null
        job=scope.launch{
            try{output=withContext(Dispatchers.Default){
                val lines=raw.lineSequence().filter{it.isNotBlank()}.toList()
                fun row(i:Int)=words(lines[i]).map(String::toDouble)
                fun tokens()=words(raw)
                when(op){
                    0->{val p=SymbolicPolynomial.P.parse(raw);val steps=SymbolicPolynomial.derivativeSteps(p).joinToString("\n"){it.input+" → "+it.output};val ints=SymbolicPolynomial.integralSteps(p).joinToString("\n"){it.input+" → "+it.output};LabOutput("f(x) = "+p.text()+"\nf′(x) = "+p.derivative().text()+"\n"+steps+"\n∫ f(x) dx = "+p.integral().text()+" + C\n"+ints)}
                    1->{val p=SymbolicPolynomial.P.parse(lines[0]);val args=words(lines[1]);require(args.size==2);val center=SymbolicPolynomial.Q.parse(args[0]);val degree=args[1].toInt();val coeff=p.taylor(center,degree);LabOutput(coeff.mapIndexed{i,c->"f^($i)(a)/$i! = $c"}.joinToString("\n")+"\nP(x) = "+SymbolicPolynomial.P.of(coeff).text("(x-($center))"))}
                    2->{val v=row(1);require(v.size==4);val mesh=MathLaboratory.surface(AdvancedMath.Expression.parse(lines[0]),v[0],v[1],v[2],v[3]);val all=mesh.flatten().filterNotNull();require(all.isNotEmpty());LabOutput("z min = "+fmt(all.min())+"\nz max = "+fmt(all.max()),mesh)}
                    3->{val v=row(1);require(v.size==4&&v[3]%1.0==0.0&&v[3] in 1.0..2000.0);val points=MathLaboratory.ode(AdvancedMath.Expression.parse(lines[0]),v[0],v[1],v[2],v[3].toInt());LabOutput("y("+fmt(points.last().x)+") ≈ "+fmt(points.last().y)+"\n"+points.filterIndexed{i,_->i%max(1,points.size/12)==0||i==points.lastIndex}.joinToString("\n"){fmt(it.x)+" → "+fmt(it.y)})}
                    4->LabOutput(MathLaboratory.inverse(lines.indices.map(::row)).joinToString("\n"){it.joinToString("  ",transform=::fmt)})
                    5->{val v=row(0);require(v.size==3);LabOutput(MathLaboratory.eigenSymmetric2(v[0],v[1],v[2]).joinToString("\n"){ "λ = "+fmt(it.value)+" · v = ("+it.vector.joinToString(", ",transform=::fmt)+")"})}
                    6->{val h=words(lines[0]);require(h.size==3&&h[2] in listOf("0","1"));val dir=h[2]=="1";val edges=lines.drop(1).map{line->val s=words(line);require(s.size==3);WeightedGraphs.Edge(s[0],s[1],s[2].toDouble())}
                        val result=when(h[0].uppercase(Locale.ROOT)){
                            "BFS","DFS"->GraphAlgorithms.traversal(edges,h[1],dir,h[0].uppercase(Locale.ROOT)=="DFS").joinToString(" → ")
                            "PRIM","KRUSKAL"->{require(!dir);val forest=if(h[0].uppercase(Locale.ROOT)=="PRIM")GraphAlgorithms.prim(edges)else GraphAlgorithms.kruskal(edges);forest.edges.joinToString("\n"){it.from+" – "+it.to+": "+fmt(it.weight)}+"\nΣ = "+fmt(forest.weight)+"\n"+components+": "+forest.components}
                            "FLOYD"->{val r=GraphAlgorithms.floyd(edges,dir);r.nodes.joinToString("  ")+"\n"+r.values.mapIndexed{i,v->r.nodes[i]+": "+v.joinToString("  "){it?.let(::fmt)?:"∞"}}.joinToString("\n")}
                            else->error("algorithm")
                        };LabOutput(result)}
                    7->LabOutput(MathLaboratory.dft(tokens().map(String::toDouble)).joinToString("\n"){"k="+it.k+" · Re="+fmt(it.re)+" · Im="+fmt(it.im)+" · |F|="+fmt(it.magnitude)})
                    8->{val v=row(1);require(v.size==2);val r=MathLaboratory.laplace(AdvancedMath.Expression.parse(lines[0]),v[0],v[1]);LabOutput("L_T ≈ "+fmt(r.value)+"\n"+estimate+": "+fmt(r.difference))}
                    9->{val v=row(0);require(v.size==3);val constraints=lines.drop(1).map{val s=words(it).map(String::toDouble);require(s.size==3);MathLaboratory.Constraint(s[0],s[1],s[2])};val p=MathLaboratory.linearMax(v[0],v[1],v[2],constraints);LabOutput(if(p==null)noSolution else "x = "+fmt(p.x)+"\ny = "+fmt(p.y)+"\nmax = "+fmt(v[0]*p.x+v[1]*p.y))}
                    10->{val v=tokens();require(v.size==2);LabOutput(MathLaboratory.truth(v[0].toInt(),v[1].toInt()).joinToString("\n"){it.first+" → "+if(it.second)"1" else "0"})}
                    11->{val v=tokens();require(v.size==3);LabOutput(MathLaboratory.base(v[0],v[1].toInt(),v[2].toInt()))}
                    12->{val v=tokens();require(v.size==2);val r=MathLaboratory.monteCarloPi(v[0].toInt(),v[1].toInt());LabOutput("π ≈ "+fmt(r.estimate)+"\nSE = "+fmt(r.standardError)+"\nn = "+r.n)}
                    13->{require(lines.size==2&&lines[0].uppercase(Locale.ROOT) in listOf("D","I"));val integrate=lines[0].uppercase(Locale.ROOT)=="I";val r=if(integrate)AdvancedMath.symbolicIntegral(lines[1])else AdvancedMath.symbolicDerivative(lines[1]);LabOutput(r.expression+(if(integrate)" + C" else "")+"\n\n"+r.steps.joinToString("\n"))}
                    14->{val r=BooleanLogic.table(raw);LabOutput(r.variables.joinToString(" ")+" → F\n"+r.rows.joinToString("\n"){it.first.toList().joinToString(" ")+" → "+if(it.second)"1" else "0"})}
                    15->{require(lines.size==2);val v=words(lines[1]);require(v.size==2);val center=SymbolicPolynomial.Q.parse(v[0]);val coeff=AdvancedMath.exactTaylor(lines[0],center,v[1].toInt());LabOutput(coeff.mapIndexed{i,c->"f^($i)(a)/$i! = $c"}.joinToString("\n")+"\nP(x) = "+SymbolicPolynomial.P.of(coeff).text("(x-($center))"))}
                    16->{require(lines.size==2);val v=row(1);require(v.size==3);val r=PrecisionMath.integrate(AdvancedMath.Expression.parse(lines[0]),v[0],v[1],v[2]);LabOutput((if(r.converged)converged else notConverged)+"\nI ≈ "+fmt(r.value)+"\n"+estimate+": "+fmt(r.estimatedError)+"\n"+evaluations+": "+r.evaluations)}
                    17->{require(lines.size==2);val v=row(1);require(v.size==3&&v[2]%1.0==0.0&&v[2] in 16.0..4096.0);val r=PrecisionMath.roots(AdvancedMath.Expression.parse(lines[0]),v[0],v[1],v[2].toInt());LabOutput(if(r.isEmpty())noRoots else r.joinToString("\n"){"x ≈ "+fmt(it.x)+" · |f(x)| = "+fmt(it.residual)})}
                    18->{val r=PrecisionMath.eigenSymmetric(lines.indices.map(::row));LabOutput((if(r.converged)converged else notConverged)+"\n"+r.values.joinToString("\n"){ "λ = "+fmt(it.value)+" · v = ("+it.vector.joinToString(", ",transform=::fmt)+")"}+"\n"+ "residual = "+fmt(r.residual)+" · n = "+r.rotations)}
                    19->{val v=tokens();require(v.size==3);LabOutput(ExactArithmetic.calculate(ExactArithmetic.integer(v[1]),ExactArithmetic.integer(v[2]),v[0].uppercase(Locale.ROOT)).toString())}
                    20->{val v=tokens();require(v.size==4);LabOutput(ExactArithmetic.decimal(v[2],v[3],v[0],v[1].toInt()))}
                    21->{val v=tokens();val r=when(v[0].uppercase(Locale.ROOT)){"C"->{require(v.size==3);ExactArithmetic.choose(v[1].toInt(),v[2].toInt())};"MODPOW"->{require(v.size==4);ExactArithmetic.modularPower(ExactArithmetic.integer(v[1]),ExactArithmetic.integer(v[2]),ExactArithmetic.integer(v[3]))};else->error("operation")};LabOutput(r.toString())}
                    22->{require(lines.size==3);val a=SymbolicPolynomial.P.parse(lines[1]);val b=SymbolicPolynomial.P.parse(lines[2]);LabOutput(when(lines[0].trim()){ "+"->(a+b).text();"-"->(a-b).text();"*"->(a*b).text();"/"->{val r=a.divide(b);quotient+": "+r.quotient.text()+"\n"+remainder+": "+r.remainder.text()};else->error("operation")})}
                    23->{val r=DenseMath.lu(lines.indices.map(::row));val show:(List<List<Double>>)->String={matrix->matrix.joinToString("\n"){row->row.joinToString("  ",transform=::fmt)}};LabOutput("P: "+r.permutation.joinToString(" "){(it+1).toString()}+"\nL:\n"+show(r.lower)+"\nU:\n"+show(r.upper)+"\ndet = "+fmt(r.determinant))}
                    24->{val a=lines.indices.map(::row);require(a.all{it.size>=2});val r=DenseMath.leastSquares(a.map{it.dropLast(1)},a.map{it.last()});LabOutput(r.coefficients.mapIndexed{i,v->"x"+(i+1)+" = "+fmt(v)}.joinToString("\n")+"\nRMS = "+fmt(r.residualRms))}
                    25->{val r=SingularValues.decompose(lines.indices.map(::row));LabOutput((if(r.converged)converged else notConverged)+"\n"+r.components.joinToString("\n"){"σ = "+fmt(it.sigma)+"\nu = "+(it.left?.joinToString(" ",transform=::fmt)?:"—")+"\nv = "+it.right.joinToString(" ",transform=::fmt)}+"\nresidual = "+fmt(r.relativeResidual))}
                    26->{require(lines.size>=3);val degree=lines[0].trim().toInt();val points=lines.drop(1).map{val v=words(it).map(String::toDouble);require(v.size==2);v[0] to v[1]};val r=DenseMath.polynomialFit(points,degree);LabOutput("z = (x - "+fmt(r.center)+") / "+fmt(r.scale)+"\n"+r.coefficients.mapIndexed{i,v->"c"+i+" = "+fmt(v)}.joinToString("\n")+"\nRMS = "+fmt(r.residualRms))}
                    27->{
                        require(lines.size>=3)
                        val options=words(lines[0].uppercase(Locale.ROOT))
                        require(options.size in 1..2&&options[0] in listOf("FFT","IFFT"))
                        val requested=options.getOrElse(1){"AUTO"};require(requested in listOf("AUTO","KOTLIN","CPP","RUST"))
                        val a=lines.drop(1).map{words(it).map(String::toDouble).also{v->require(v.size in 1..2)}}
                        val re=DoubleArray(a.size){a[it][0]};val im=DoubleArray(a.size){a[it].getOrElse(1){0.0}};val inv=options[0]=="IFFT"
                        val selected=when(requested){
                            "RUST"->NativeFft.exactBackend(re,im,inv,true)?.let{it to rustBackend}
                            "CPP"->NativeFft.exactBackend(re,im,inv,false)?.let{it to nativeBackend}
                            "AUTO"->{val r=AutomaticMathBackend.fft(re,im,inv,MathDeviceCapabilities.snapshot(context));r.values to when(r.backend){MathExecutionPolicy.Backend.KOTLIN->managedBackend;MathExecutionPolicy.Backend.CPP->nativeBackend;MathExecutionPolicy.Backend.RUST->rustBackend}}
                            else->null
                        }
                        val (r,backend)=selected?: (FastSignalMath.transform(re,im,inv) to managedBackend)
                        LabOutput(backend+"\n"+(0 until minOf(r.re.size,512)).joinToString("\n"){i->"k="+i+" · Re="+fmt(r.re[i])+" · Im="+fmt(r.im[i])}+(if(r.re.size>512)"\n"+outputTruncated else ""))
                    }
                    28->{require(lines.size==2);val r=FastSignalMath.convolution(row(0).toDoubleArray(),row(1).toDoubleArray());LabOutput("n = "+r.size+"\n"+r.take(512).joinToString(" ",transform=::fmt)+(if(r.size>512)"\n"+outputTruncated else ""))}
                    29->{require(lines.size==2);val v=row(1);require(v.size==2);val r=CalculusKernels.gradient(AdvancedMath.Expression.parse(lines[0]),v[0],v[1]);LabOutput("∂f/∂x ≈ "+fmt(r.dx)+"\n∂f/∂y ≈ "+fmt(r.dy))}
                    30->{require(lines.size==2);val v=row(1);require(v.size==1);val r=CalculusKernels.finiteLimit(AdvancedMath.Expression.parse(lines[0]),v[0]);LabOutput((if(r.converged)converged else notConverged)+"\nL− ≈ "+(r.left?.let(::fmt)?:"—")+"\nL+ ≈ "+(r.right?.let(::fmt)?:"—")+"\nL ≈ "+(r.estimate?.let(::fmt)?:"—"))}
                    31->{require(lines.size==2);val v=row(1);require(v.size==2);val r=CalculusKernels.newton(AdvancedMath.Expression.parse(lines[0]),v[0],v[1]);LabOutput((if(r.converged)converged else notConverged)+"\nx ≈ "+fmt(r.x)+"\n|f(x)| = "+fmt(r.residual)+"\nn = "+r.iterations)}
                    32->{require(lines.size==3);val v=row(2);require(v.size==3);val r=CalculusKernels.nonlinear(AdvancedMath.Expression.parse(lines[0]),AdvancedMath.Expression.parse(lines[1]),v[0],v[1],v[2]);LabOutput((if(r.converged)converged else notConverged)+"\nx ≈ "+fmt(r.x)+"\ny ≈ "+fmt(r.y)+"\nresidual = "+fmt(r.residual)+"\nn = "+r.iterations)}
                    33->{require(lines.size==2);val v=row(1);require(v.size==3);val r=CalculusKernels.minimize(AdvancedMath.Expression.parse(lines[0]),v[0],v[1],v[2]);LabOutput((if(r.stationary)stationary else notConverged)+"\nx ≈ "+fmt(r.x)+"\ny ≈ "+fmt(r.y)+"\nf(x,y) ≈ "+fmt(r.value)+"\n||∇f|| ≈ "+fmt(r.gradientNorm)+"\nn = "+r.iterations)}
                    34->{val r=RationalFactors.factor(SymbolicPolynomial.P.parse(raw));LabOutput(r.roots.joinToString("\n"){"x = "+it}+"\nR(x) = "+r.remaining.text()+"\n"+(if(r.complete)converged else partialFactor))}
                    35->{require(lines.size==2);val r=RationalFactors.simplify(SymbolicPolynomial.P.parse(lines[0]),SymbolicPolynomial.P.parse(lines[1]));LabOutput("("+r.first.text()+") / ("+r.second.text()+")\n"+domainWarning)}
                    36->{require(lines.size>=2);val r=Simplex.maximize(row(0),lines.indices.drop(1).map(::row));LabOutput(statuses[r.status.ordinal]+"\n"+r.x.mapIndexed{i,v->"x"+(i+1)+" = "+fmt(v)}.joinToString("\n")+"\nz = "+fmt(r.objective)+"\nn = "+r.iterations)}
                    37->{val v=tokens();val p=when(v[0].uppercase(Locale.ROOT)){"NORMAL"->{require(v.size==2);StatisticalMath.normalCdf(v[1].toDouble())};"BINOM"->{require(v.size==4);StatisticalMath.binomialPmf(v[1].toInt(),v[2].toInt(),v[3].toDouble())};"POISSON"->{require(v.size==3);StatisticalMath.poissonPmf(v[1].toDouble(),v[2].toInt())};else->error("operation")};LabOutput("P ≈ "+fmt(p))}
                    38->{val v=tokens();val r=when(v[0].uppercase(Locale.ROOT)){"Z"->{require(v.size==5);StatisticalMath.zTest(v[1].toDouble(),v[2].toDouble(),v[3].toDouble(),v[4].toInt())};"SIGN"->{require(v.size==3);StatisticalMath.signTest(v[1].toInt(),v[2].toInt())};else->error("operation")};LabOutput("T = "+fmt(r.statistic)+"\np ≈ "+fmt(r.pValue))}
                    39,40->{val polar=op==40;require(lines.size==(if(polar)2 else 3));val bounds=row(lines.lastIndex);require(bounds.size==2&&bounds.all{it.isFinite()&&abs(it)<=1e4}&&bounds[0]<bounds[1]);val f=AdvancedMath.Expression.parse(lines[0]);val g=if(polar)null else AdvancedMath.Expression.parse(lines[1]);val curve=List(801){i->val t=bounds[0]+(bounds[1]-bounds[0])*i/800;runCatching{val x=f.real(t);val y=if(polar)x*sin(t)else requireNotNull(g).real(t);val px=if(polar)x*cos(t)else x;require(abs(px)<=1e8&&abs(y)<=1e8);px to y}.getOrNull()};require(curve.count{it!=null}>=2);LabOutput("n = "+curve.count{it!=null},curve=curve)}
                    41->{val v=tokens();require(v.size==3);val requested=v[2].toInt();require(requested in 1..4);val policy=MathExecutionPolicy.choose(100000,MathDeviceCapabilities.snapshot(context));val r=MathBenchmark.measure(v[0].toInt(),v[1].toInt(),minOf(requested,policy.workers));LabOutput("N = "+r.n+" · n = "+r.repeats+"\n"+r.rows.joinToString("\n"){row->row.backend.name+": "+(row.medianMs?.let{fmt(it)+" ms · "+(if(row.passed)benchPass else benchFail)+" · ε="+(row.relativeError?.let(::fmt)?:"—")}?:benchUnavailable)}+"\n"+benchBatch+": "+r.batchCount+" / "+r.workers+" · "+fmt(r.batchMs)+" ms")}
                    42->{require(lines.size>=2);val r=TwoPhaseSimplex.maximize(row(0),lines.indices.drop(1).map(::row));LabOutput(lp2Statuses[r.status.ordinal]+"\n"+r.x.mapIndexed{i,v->"x"+(i+1)+" = "+fmt(v)}.joinToString("\n")+(r.objective?.let{"\nz = "+fmt(it)}?:"")+(r.maxViolation?.let{"\nresidual = "+fmt(it)}?:"")+"\nn = "+r.iterations)}
                    43->{val v=tokens();require(v.size==3);val p=when(v[0].uppercase(Locale.ROOT)){"T"->StatisticalInference.studentTwoSided(v[1].toDouble(),v[2].toDouble());"CHI"->StatisticalInference.chiSquareTail(v[1].toDouble(),v[2].toInt());else->error("distribution")};LabOutput("p ≈ "+fmt(p))}
                    44->{val v=words(lines[0]);val r=when(v[0].uppercase(Locale.ROOT)){"T"->{require(v.size==2&&lines.size==2);StatisticalInference.oneSample(row(1),v[1].toDouble())};"WELCH"->{require(v.size==1&&lines.size==3);StatisticalInference.welch(row(1),row(2))};"CHI"->{require(v.size==1&&lines.size==3);StatisticalInference.chiGoodness(row(1),row(2))};else->error("test")};LabOutput("T = "+fmt(r.statistic)+"\ndf = "+fmt(r.df)+"\np ≈ "+fmt(r.pValue))}

                    45->{
                        val op=lines[0].trim().uppercase(Locale.ROOT)
                        val a=row(1);require(a.size==2)
                        val x=if(op=="MEASURE")null else RealInterval(a[0],a[1])
                        val r=when(op){
                            "MEASURE"->{require(lines.size==2);RealInterval.measurement(a[0],a[1])}
                            "SQRT"->{require(lines.size==2);requireNotNull(x).sqrt()}
                            "SQUARE"->{require(lines.size==2);requireNotNull(x).square()}
                            else->{require(lines.size==3);val b=row(2);require(b.size==2);val u=requireNotNull(x);val v=RealInterval(b[0],b[1]);when(op){"+"->u+v;"-"->u-v;"*"->u*v;"/"->u/v;else->error("operation")}}
                        }
                        // Do not round enclosing endpoints inward for display.
                        LabOutput("["+r.lo.toString()+", "+r.hi.toString()+"]")
                    }
                    46->{val r=MultivariateStatistics.anova(lines.indices.map(::row));LabOutput("SSB = "+fmt(r.between)+"\nSSW = "+fmt(r.within)+"\ndf = "+r.dfBetween+", "+r.dfWithin+"\nF = "+fmt(r.f)+"\np ≈ "+fmt(r.p))}
                    47->{val a=lines.indices.map(::row);require(a.all{it.size>=2});val r=MultivariateStatistics.regress(a.map{it.dropLast(1)},a.map{it.last()});LabOutput("β0 = "+fmt(r.intercept)+"\n"+r.slopes.mapIndexed{i,v->"β"+(i+1)+" = "+fmt(v)}.joinToString("\n")+"\nRMS = "+fmt(r.residualRms)+"\nR² = "+(r.rSquared?.let(::fmt)?:"—")+"\nR²adj = "+(r.adjustedRSquared?.let(::fmt)?:"—")+"\nF = "+(r.f?.let(::fmt)?:"—")+"\np ≈ "+(r.p?.let(::fmt)?:"—"))}
                    48->{require(lines.size==2);val v=row(1);require(v.size==2);val r=AdvancedMath.automaticGradient(lines[0],v[0],v[1]);LabOutput("f = "+fmt(r.value)+"\n∂f/∂x = "+fmt(r.dx)+"\n∂f/∂y = "+fmt(r.dy))}
                    49->{require(lines.size==2);val v=row(1);require(v.size==5);val f=AdvancedMath.Expression.parse(lines[0]);val r=AdaptiveOde.solve({x,y->f.real(x,y)},v[0],v[1],v[2],v[3],v[4]);val last=r.points.last();LabOutput(r.status.name+"\ny("+fmt(last.x)+") ≈ "+fmt(last.y)+"\nN+ = "+r.accepted+" · N− = "+r.rejected+"\nε ≈ "+fmt(r.maxLocalError),curve=r.points.map{it.x to it.y})}
                    50->{require(raw.trim().equals("DEVICE",true));val d=MathDeviceCapabilities.snapshot(context);val v=MathDeviceCapabilities.vulkan(context);val p=MathExecutionPolicy.choose(100000,d);LabOutput("Vulkan version (raw) = "+(v.version?: "—")+"\nVulkan level = "+(v.level?:"—")+"\nGPU compute = OFF\nCPU = "+d.cores+"\nThermal = "+(d.thermal?:"—")+"\nBattery saver = "+d.batterySaver+"\n"+p.candidates.joinToString(" → ")+"\nWorker budget = "+p.workers+NativeMemoryMonitor.snapshot(context).let{m->"\nNative heap bytes = "+m.nativeHeapBytes+"\nManaged used bytes = "+m.managedUsedBytes+"\nPSS KiB = "+m.pssKiB+"\nNative scratch (active, peak, limit, admitted, rejected) = "+(m.budget?.joinToString(", ")?: "—")+"\nPool (idle bytes, allocations, reuses) = "+(NativeMemoryMonitor.poolStats()?.joinToString(", ")?: "—")})}
                    51->{require(lines.size==3);val dims=words(lines[0]).map(String::toInt);require(dims.size==3);val (m,k,n)=dims;val r=AutomaticMathBackend.multiply(row(1).toDoubleArray(),row(2).toDoubleArray(),m,k,n,MathDeviceCapabilities.snapshot(context));LabOutput(r.backend.name+"\n"+(0 until minOf(m,16)).joinToString("\n"){i->(0 until minOf(n,16)).joinToString("  "){j->fmt(r.values[i*n+j])}}+(if(m>16||n>16)"\n"+outputTruncated else ""))}
                    52->{require(lines.size==2);val v=row(1);require(v.size==4);val bounds=FieldPlots.Bounds(v[0],v[1],v[2],v[3]);val segments=FieldPlots.contour(AdvancedMath.Expression.parse(lines[0]),bounds);LabOutput("N ≈ "+segments.size,curve=segments.flatMap{listOf(it.a.x to it.a.y,it.b.x to it.b.y,null)})}
                    53->{require(lines.size==3);val v=row(2);require(v.size==4);val bounds=FieldPlots.Bounds(v[0],v[1],v[2],v[3]);val arrows=FieldPlots.vectors(AdvancedMath.Expression.parse(lines[0]),AdvancedMath.Expression.parse(lines[1]),bounds);LabOutput("N = "+arrows.size,arrows=arrows,fieldBounds=bounds)}
                    54->{
                        val v=words(lines[0]);fun integer(s:String)=ExactArithmetic.integer(s)
                        val result=when(v[0].uppercase(Locale.ROOT)){
                            "PRIME"->{require(v.size==2&&lines.size==1);AdvancedNumberTheory.isPrime(v[1].toLong()).toString()}
                            "FACTOR"->{require(v.size==2&&lines.size==1);val r=AdvancedNumberTheory.factor(v[1].toLong());r.primes.joinToString(" × ")+"\nR = "+r.remainder+"\n"+(if(r.complete)converged else partialFactor)}
                            "BEZOUT"->{require(v.size==3&&lines.size==1);val r=AdvancedNumberTheory.bezout(integer(v[1]),integer(v[2]));"gcd = "+r.gcd+"\nx = "+r.x+"\ny = "+r.y}
                            "INV"->{require(v.size==3&&lines.size==1);AdvancedNumberTheory.inverse(integer(v[1]),integer(v[2])).toString()}
                            "CRT"->{require(v.size==1);val r=AdvancedNumberTheory.crt(lines.drop(1).map{val p=words(it);require(p.size==2);AdvancedNumberTheory.Congruence(integer(p[0]),integer(p[1]))});"x ≡ "+r.residue+" (mod "+r.modulus+")"}
                            else->error("operation")
                        };LabOutput(result)
                    }

                    55->{
                        val task=currentCoroutineContext()
                        val c=lines.map{AdvancedMath.Expression.parse(it).complex()}
                        val r=ComplexAlgebra.roots(c){task.ensureActive()}
                        LabOutput((if(r.converged)converged else notConverged)+"\nN = "+r.iterations+"\nε ≈ "+fmt(r.maxResidual)+"\n"+r.values.mapIndexed{i,z->"z"+(i+1)+" = "+formatExtendedComplex(z)}.joinToString("\n"),roots=r.values)
                    }
                    56->{
                        val rows=lines.map{words(it).map{v->AdvancedMath.Expression.parse(v).complex()}}
                        require(rows.isNotEmpty()&&rows.all{it.size==rows.size+1})
                        val r=ComplexAlgebra.solve(rows.map{it.dropLast(1)},rows.map{it.last()})
                        LabOutput(r.values.mapIndexed{i,z->"z"+(i+1)+" = "+formatExtendedComplex(z)}.joinToString("\n")+"\nε ≈ "+fmt(r.relativeResidual),roots=r.values)
                    }
                    57->{
                        require(lines.size==3);val args=words(lines[0]);require(args.size==2)
                        fun number(i:Int):DecimalComplex{val v=words(lines[i]);require(v.size==2);return DecimalComplex.parse(v[0],v[1])}
                        val r=number(1).operation(number(2),args[0],args[1].toInt())
                        LabOutput("Re = "+r.re.toEngineeringString()+"\nIm = "+r.im.toEngineeringString())
                    }
                    58->{
                        require(lines.size==2);val task=currentCoroutineContext()
                        val h=words(lines[0]);val v=row(1);require(v.size==5&&v[3]%1==0.0&&v[4]%1==0.0&&v[3] in 64.0..512.0&&v[4] in 16.0..512.0)
                        val useGpu=h[0].uppercase(Locale.ROOT).startsWith("GPU_")
                        val useVulkan=h[0].uppercase(Locale.ROOT).startsWith("VK_")
                        val julia=when(h[0].uppercase(Locale.ROOT).removePrefix("GPU_").removePrefix("VK_")){
                            "MANDELBROT"->{require(h.size==1);null}
                            "JULIA"->{require(h.size==2);AdvancedMath.Expression.parse(h[1]).complex()}
                            else->error("fractal")
                        }
                        val preview=if(useVulkan)VulkanFractal.render(context,julia,v[0],v[1],v[2],v[3].toInt(),v[4].toInt())else if(useGpu)GpuFractal.render(julia,v[0],v[1],v[2],v[3].toInt(),v[4].toInt())else null
                        task.ensureActive()
                        val r=preview?:FractalMath.render(julia,v[0],v[1],v[2],v[3].toInt(),v[4].toInt()){task.ensureActive()}
                        LabOutput((if(preview!=null&&useVulkan)"Vulkan FP32 · " else if(preview!=null)"GLES FP32 · " else "CPU FP64 · ")+h[0]+" · "+r.width+" × "+r.height+"\nN = "+v[4].toInt()+"\nX = "+fmt(v[0])+" · Y = "+fmt(v[1])+" · Δ = "+fmt(v[2]),raster=r)
                    }
                    59->{
                        require(lines.size==3);val task=currentCoroutineContext()
                        val r=ComplexTransforms.laplace(AdvancedMath.Expression.parse(lines[0]),AdvancedMath.Expression.parse(lines[1]).complex(),lines[2].toDouble()){task.ensureActive()}
                        LabOutput("L[0,T] ≈ "+(r.value?.let(::formatExtendedComplex)?:"—")+"\nε ≈ "+(r.estimatedError?.let(::fmt)?:"—")+"\nN = "+r.evaluations+"\n"+(if(r.converged)converged else notConverged))
                    }
                    60->{
                        require(lines.size in 2..1025)
                        val r=ComplexTransforms.zTransform(lines.drop(1).map{AdvancedMath.Expression.parse(it).complex()},AdvancedMath.Expression.parse(lines[0]).complex())
                        LabOutput("Z_N = "+formatExtendedComplex(r)+"\nN = "+(lines.size-1),roots=listOf(r))
                    }
                    61->{
                        require(lines.size==1)
                        val x=AdvancedMath.symbolicPartial(lines[0],'x')
                        val y=AdvancedMath.symbolicPartial(lines[0],'y')
                        LabOutput("∂f/∂x = "+x.expression+"\n∂f/∂y = "+y.expression+"\n\n"+x.steps.joinToString("\n")+"\n\n"+y.steps.joinToString("\n"))
                    }

                    62->{
                        require(lines.size>=3)
                        val task=currentCoroutineContext()
                        fun ints(i:Int)=words(lines[i]).map(String::toInt).toIntArray()
                        val a=DenseTensor.of(ints(1),row(2).toDoubleArray())
                        val r=when(lines[0].trim().uppercase(Locale.ROOT)){
                            "CONTRACT","ADD"->{require(lines.size==5);val b=DenseTensor.of(ints(3),row(4).toDoubleArray());if(lines[0].trim().equals("ADD",true))a.add(b)else a.contract(b){task.ensureActive()}}
                            "SUM"->{require(lines.size==4);a.sum(lines[3].trim().toInt())}
                            "PERMUTE"->{require(lines.size==4);a.permute(ints(3))}
                            "RESHAPE"->{require(lines.size==4);a.reshape(ints(3))}
                            else->error("tensor")
                        }
                        val values=r.values()
                        LabOutput("Shape = "+r.shape.joinToString(" × ")+"\nN = "+values.size+"\n"+values.take(512).joinToString("  ",transform=::fmt)+(if(values.size>512)"\n"+outputTruncated else ""))
                    }
                    63->{
                        require(lines.size==4)
                        val f=AdvancedMath.Expression.parse(lines[0]);val g=AdvancedMath.Expression.parse(lines[1])
                        val v=row(2);val initial=row(3)
                        require(v.size==3&&v[2] in 1.0..4096.0&&v[2]%1==0.0&&initial.size==2)
                        val task=currentCoroutineContext()
                        val r=DifferentialSystems.solve({_,y->doubleArrayOf(f.real(y[0],y[1]),g.real(y[0],y[1]))},v[0],v[1],initial.toDoubleArray(),v[2].toInt()){task.ensureActive()}
                        LabOutput("t = "+fmt(r.time)+"\nx = "+fmt(r.values[0])+"\ny = "+fmt(r.values[1])+"\nΔ ≈ "+fmt(r.coarseFineDifference)+"\nN = "+r.evaluations)
                    }

                    64->{
                        require(lines.size>=2)
                        val dims=words(lines[0]).map(String::toInt);require(dims.size==2)
                        val entries=lines.drop(1).dropLast(1).map{line->
                            val v=words(line);require(v.size==3)
                            SparseMatrix.Entry(v[0].toInt(),v[1].toInt(),v[2].toDouble())
                        }
                        val a=SparseMatrix.fromEntries(dims[0],dims[1],entries)
                        val task=currentCoroutineContext()
                        val result=NativeSparseMath.multiply(a,row(lines.lastIndex).toDoubleArray()){task.ensureActive()}
                        LabOutput(result.backend+" · "+a.rows+" × "+a.cols+"\nnnz = "+a.nonzeros+"\n"+result.values.take(512).joinToString("  ",transform=::fmt)+(if(result.values.size>512)"\n"+outputTruncated else ""))
                    }
                    65->{
                        require(lines.size==4)
                        val f=AdvancedMath.Expression.parse(lines[0]);val g=AdvancedMath.Expression.parse(lines[1])
                        val v=row(2);val initial=row(3);require(v.size==4&&initial.size==2)
                        val task=currentCoroutineContext()
                        val r=AdaptiveSystems.solve({_,y->doubleArrayOf(f.real(y[0],y[1]),g.real(y[0],y[1]))},v[0],v[1],initial.toDoubleArray(),v[2],v[3]){task.ensureActive()}
                        LabOutput(r.status.name+"\nt = "+fmt(r.time)+"\nx = "+fmt(r.values[0])+"\ny = "+fmt(r.values[1])+"\nN+ = "+r.accepted+" · N− = "+r.rejected+"\nN = "+r.evaluations)
                    }

                    66->{
                        val task=currentCoroutineContext()
                        val r=SpectralMath.svd(lines.indices.map(::row)){task.ensureActive()}
                        fun matrix(columns:List<DoubleArray>):String=(0 until columns[0].size).joinToString("\n"){i->columns.joinToString("  "){fmt(it[i])}}
                        LabOutput((if(r.converged)converged else notConverged)+"\nσ = "+r.singularValues.joinToString("  ",transform=::fmt)+"\nε ≈ "+fmt(r.relativeResidual)+"\nN = "+r.sweeps+"\nU:\n"+matrix(r.u)+"\nV:\n"+matrix(r.v))
                    }
                    67->{
                        require(lines.size==2)
                        val a=lines.map{words(it).map{v->AdvancedMath.Expression.parse(v).complex()}}
                        require(a.all{it.size==2})
                        val r=SpectralMath.eigen2(a[0][0],a[0][1],a[1][0],a[1][1])
                        LabOutput(r.mapIndexed{i,e->"λ"+(i+1)+" = "+formatExtendedComplex(e.value)+"\nv = "+e.vector.joinToString(" ; ",transform=::formatExtendedComplex)+"\nε ≈ "+fmt(e.residual)}.joinToString("\n\n"),roots=r.map{it.value})
                    }
                    68->{
                        require(lines.size==1)
                        val v=row(0);require(v.size==4)
                        val r=PartialFractions.twoPoles(v[0],v[1],v[2],v[3])
                        LabOutput("A = "+fmt(r.first)+"\nB = "+fmt(r.second)+"\nA/(x − r) + B/(x − s)\n∫ = A ln|x − r| + B ln|x − s| + C\nr = "+fmt(v[2])+" · s = "+fmt(v[3]))
                    }

                    69->{
                        val task=currentCoroutineContext();val r=LargeLinearMath.pinv(lines.indices.map(::row)){task.ensureActive()}
                        LabOutput("Rank = "+r.rank+"\nκ₂ ≈ "+fmt(r.condition)+"\n"+r.rows+" × "+r.cols+"\n"+(0 until minOf(r.rows,32)).joinToString("\n"){i->(0 until minOf(r.cols,32)).joinToString(" "){j->fmt(r.values[i*r.cols+j])}}+(if(r.rows>32||r.cols>32)"\n"+outputTruncated else ""))
                    }
                    70->{
                        val task=currentCoroutineContext();val r=LargeLinearMath.pca(lines.indices.map(::row)){task.ensureActive()}
                        LabOutput("μ = "+r.mean.joinToString(" ",transform=::fmt)+"\nλ = "+r.variance.joinToString(" ",transform=::fmt)+"\nV:\n"+r.components.take(32).joinToString("\n"){it.take(32).joinToString(" ",transform=::fmt)})
                    }
                    71->{
                        val task=currentCoroutineContext();val a=lines.indices.map(::row);val n=a.size
                        require(a.all{it.size==n})
                        val r=LargeLinearMath.cholesky(a.flatten().toDoubleArray(),n){task.ensureActive()}
                        LabOutput("L · "+n+" × "+n+"\n"+(0 until minOf(n,32)).joinToString("\n"){i->(0 until minOf(n,32)).joinToString(" "){j->fmt(r[i*n+j])}}+(if(n>32)"\n"+outputTruncated else ""))
                    }
                    72->{
                        require(lines.size==1);val v=words(lines[0]);require(v.size==6)
                        val method=LargeLinearMath.Method.valueOf(v[0].uppercase(Locale.ROOT));val n=v[1].toInt()
                        val a=LargeLinearMath.tridiagonal(n,v[2].toDouble(),v[3].toDouble())
                        val task=currentCoroutineContext()
                        val b=a.multiply(DoubleArray(n){1.0}){task.ensureActive()}
                        val r=LargeLinearMath.iterative(a,b,method,v[4].toDouble(),v[5].toInt()){task.ensureActive()}
                        LabOutput(method.name+" · "+n+" × "+n+"\n"+(if(r.converged)converged else notConverged)+"\nN = "+r.iterations+"\n||Ax−b|| = "+fmt(r.residual)+"\n"+r.values.take(64).joinToString(" ",transform=::fmt)+(if(n>64)"\n"+outputTruncated else ""))
                    }
                    73->{
                        val task=currentCoroutineContext();val h=words(lines[0]);require(h.size==4)
                        val n=h[1].toInt();require(n in 1..8192)
                        if(h[0].equals("DIAGONAL",true)){
                            require(lines.size==1);val a=h[2].toDouble();val b=h[3].toDouble()
                            val matrix=LargeLinearMath.tridiagonal(n,a,0.0)
                            val result=NativeSparseMath.multiply(matrix,DoubleArray(n){b}){task.ensureActive()}
                            LabOutput(result.backend+" · diagonal "+n+" × "+n+"\nA × (b · I) diagonal = "+result.values.take(32).joinToString(" ",transform=::fmt)+(if(n>32)"\n"+outputTruncated else ""))
                        }else{
                            require(h[0].equals("DENSE",true)&&lines.size==3)
                            val k=h[2].toInt();val cols=h[3].toInt()
                            val r=LargeLinearMath.multiply(row(1).toDoubleArray(),row(2).toDoubleArray(),n,k,cols){task.ensureActive()}
                            LabOutput(n.toString()+" × "+cols+"\n"+(0 until minOf(n,32)).joinToString("\n"){i->(0 until minOf(cols,32)).joinToString(" "){j->fmt(r[i*cols+j])}}+(if(n>32||cols>32)"\n"+outputTruncated else ""))
                        }
                    }
                    74,75->{
                        require(lines.size in 2..65)
                        val poles=lines.drop(1).map{line->val v=words(line);require(v.size==2);InverseSimpleTransforms.Pole(AdvancedMath.Expression.parse(v[0]).complex(),AdvancedMath.Expression.parse(v[1]).complex())}
                        val r=if(op==74)InverseSimpleTransforms.laplace(poles,lines[0].toDouble())else InverseSimpleTransforms.z(poles,lines[0].toInt())
                        LabOutput(formatExtendedComplex(r),roots=listOf(r))
                    }
                    76->{
                        require(lines.size==1);val v=words(lines[0]);require(v.size==3)
                        val task=currentCoroutineContext();val r=DecimalTranscendentals.evaluate(v[0],v[2],v[1].toInt()){task.ensureActive()}
                        LabOutput(r.toEngineeringString())
                    }
                    77->{
                        require(lines.size==2);val v=row(1);require(v.size==6);val task=currentCoroutineContext()
                        val r=BoxOptimization.minimize(lines[0],v[0],v[1],v[2],v[3],v[4],v[5]){task.ensureActive()}
                        LabOutput((if(r.converged)converged else notConverged)+"\nx = "+fmt(r.x)+"\ny = "+fmt(r.y)+"\nf = "+fmt(r.value)+"\n||G|| = "+fmt(r.projectedGradient)+"\nN = "+r.iterations)
                    }
                    78->{
                        require(lines.size==2);val v=row(1);require(v.size==4&&v[3] in 1.0..4096.0&&v[3]%1==0.0);val task=currentCoroutineContext()
                        val r=StiffScalar.solve(lines[0],v[0],v[1],v[2],v[3].toInt()){task.ensureActive()}
                        LabOutput("y = "+fmt(r.value)+"\nΔ ≈ "+fmt(r.difference)+"\nN = "+r.steps)
                    }
                    79->{MathTypesetting.parse(raw);LabOutput(raw,latex=raw)}

                    80->{
                        require(lines.size==1&&AdvancedMath.freeVariables(raw).isEmpty())
                        val z=AdvancedMath.Expression.parse(raw).complex()
                        LabOutput(formatExtendedComplex(z),roots=listOf(z))
                    }
                    81->{
                        require(lines.size==2);val bounds=row(1)
                        require(bounds.size==2&&bounds[0]<bounds[1]&&'y' !in AdvancedMath.freeVariables(lines[0]))
                        val task=currentCoroutineContext()
                        val samples=PlotSampling.sample(AdvancedMath.Expression.parse(lines[0]),bounds[0],bounds[1],801){task.ensureActive()}
                        val curve=buildList<Pair<Double,Double>?>{
                            samples.points.forEachIndexed{i,v->
                                if(i>0&&i-1 in samples.breaks)add(null)
                                add(v.y?.let{v.x to it})
                            }
                        }
                        require(curve.count{it!=null}>=2)
                        LabOutput("f(x) = "+lines[0]+"\n["+fmt(bounds[0])+", "+fmt(bounds[1])+"]",curve=curve)
                    }

                    82->{
                        val task=currentCoroutineContext()
                        val r=EquationSolver.solve(raw){task.ensureActive()}
                        val label=when(r.status){
                            EquationSolver.Status.FINITE->converged
                            EquationSolver.Status.ALL_REAL->allReal
                            EquationSolver.Status.NO_SOLUTION->noSolution
                            EquationSolver.Status.NOT_CONVERGED->notConverged
                        }
                        LabOutput(label+"\n"+r.steps.joinToString("\n")+"\n"+r.roots.mapIndexed{i,z->"x"+(i+1)+" ≈ "+formatExtendedComplex(z)}.joinToString("\n")+(r.residual?.let{"\nε ≈ "+fmt(it)}?:""),roots=r.roots.takeIf{it.isNotEmpty()})
                    }
                    83->{
                        require(lines.size==3&&'y' !in AdvancedMath.freeVariables(lines[0]))
                        fun bound(i:Int):Double{
                            require(AdvancedMath.freeVariables(lines[i]).isEmpty())
                            return AdvancedMath.Expression.parse(lines[i]).complex().real()
                        }
                        val a=bound(1);val b=bound(2)
                        val f=AdvancedMath.Expression.parse(lines[0]);val task=currentCoroutineContext()
                        val r=AdaptiveQuadrature.integrate({x->task.ensureActive();f.real(x)},a,b)
                        LabOutput("∫ ["+fmt(a)+", "+fmt(b)+"] "+lines[0]+" dx\n"+(r.value?.let(::fmt)?:"—")+"\nε ≈ "+(r.estimatedError?.let(::fmt)?:"—")+"\nN = "+r.evaluations+"\n"+r.status.name)
                    }

                    84->{
                        val task=currentCoroutineContext()
                        val r=RationalRelations.solve(raw){task.ensureActive()}
                        LabOutput("S = "+r.solution+"\n\n"+r.steps.joinToString("\n"))
                    }
                    85->{
                        require(lines.size==3)
                        fun bound(i:Int):Double{require(AdvancedMath.freeVariables(lines[i]).isEmpty());return AdvancedMath.Expression.parse(lines[i]).complex().real()}
                        val task=currentCoroutineContext();val r=TranscendentalEquations.solve(lines[0],bound(1),bound(2)){task.ensureActive()}
                        LabOutput((if(r.converged)converged else notConverged)+"\nx ≈ "+fmt(r.root)+"\nε = "+fmt(r.residual)+"\nN = "+r.iterations)
                    }
                    86->{
                        require(lines.size==2);val r=RationalLimits.solve(lines[0],lines[1])
                        LabOutput("lim = "+r.limit+"\n−: "+r.left+"\n+: "+r.right+"\n"+r.steps.joinToString("\n"))
                    }
                    87->{
                        val r=PhysicsWordProblems.solve(raw);LabOutput(r.formula+"\n"+fmt(r.value)+" "+r.unit)
                    }
                    else->error("operation")
                }
            }}catch(e:CancellationException){throw e}catch(e:Exception){error=true}finally{working=false}
        }

    }
    LaunchedEffect(autoRun){if(autoRun&&!autoConsumed){autoConsumed=true;execute()}}
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        val names=modes.map{stringResource(it)}
        OutlinedButton(enabled=!working,onClick={query="";expanded=true},modifier=Modifier.fillMaxWidth()){SymbolLabel(labModeSymbol(modes[mode]),names[mode]+" ▾",Modifier.fillMaxWidth())}
        if(expanded){
            val filtered=names.indices.filter{names[it].contains(query.trim(),ignoreCase=true)}
            AlertDialog(onDismissRequest={expanded=false},title={SymbolHeading(labModeSymbol(modes[mode]),names[mode],MaterialTheme.typography.titleLarge,accent=2)},text={
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedTextField(query,{query=it.take(80)},singleLine=true,modifier=Modifier.fillMaxWidth(),leadingIcon={SymbolIcon(LabSymbol.SEARCH)},label={Text(stringResource(R.string.ux_science_search))})
                    Text(filtered.size.toString()+" / "+names.size,style=MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.heightIn(max=320.dp)){
                        items(filtered,key={it}){i->
                            TextButton(onClick={
                                if(i!=mode){mode=i;input=examples[i];output=null;error=false}
                                expanded=false
                            },modifier=Modifier.fillMaxWidth()){Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){SymbolTile(labModeSymbol(modes[i]),if(i==mode)0 else 2);Text(names[i],modifier=Modifier.weight(1f));if(i==mode)SymbolIcon(LabSymbol.CHECK)}}
                        }
                    }
                }
            },confirmButton={TextButton(onClick={expanded=false}){Text(stringResource(R.string.cancel))}})
        }
        Text(stringResource(hints[mode]),style=MaterialTheme.typography.bodyMedium)
        if(mode==73)LargeMatrixFileTool()
        OutlinedTextField(input,{input=it.take(6000);output=null;error=false},label={Text(stringResource(R.string.ux_lab_input))},enabled=!working,minLines=3,modifier=Modifier.fillMaxWidth())
        OutlinedButton(enabled=!working,onClick={input=examples[mode];output=null;error=false}){SymbolLabel(LabSymbol.DOCUMENT,stringResource(R.string.ux_lab_example))}
        Button(enabled=!working&&input.isNotBlank(),onClick={execute()}){SymbolLabel(LabSymbol.PLAY,stringResource(R.string.ux_math_run))}

        if(working){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}){Text(stringResource(R.string.cancel))}}
        if(error)Text(stringResource(R.string.ux_math_invalid),color=MaterialTheme.colorScheme.error)
        output?.let{r->
            OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){SelectionContainer{Text(r.text)};TextButton(onClick={clipboard.setText(AnnotatedString(r.text))}){SymbolLabel(LabSymbol.COPY,stringResource(R.string.copy_result))}}}
            r.latex?.let{TypesetMath(it)}
            r.raster?.let{FractalPreview(it)}
            r.roots?.let{ComplexPlane(it)}
            ShareCalculation(r.text)
            r.mesh?.let{SurfaceCanvas(it)}
            r.curve?.let{CurveCanvas(it)}
            if(r.arrows!=null&&r.fieldBounds!=null)VectorFieldCanvas(r.arrows,r.fieldBounds)
        }
    }
}
@Composable private fun SurfaceCanvas(mesh:List<List<Double?>>){
    val bounds=remember(mesh){val valid=mesh.flatten().filterNotNull();if(valid.isEmpty())null else valid.min() to valid.max()}?:return
    val (lo,hi)=bounds
    val color=MaterialTheme.colorScheme.primary
    var angle by remember(mesh){mutableFloatStateOf(45f)}
    var zoom by remember(mesh){mutableFloatStateOf(1f)}
    var elevation by remember(mesh){mutableFloatStateOf(0.6f)}
    Text(stringResource(R.string.ux_lab_surface_label))
    Slider(value=angle,onValueChange={angle=it},valueRange=0f..360f)
    Text(angle.toInt().toString()+"°")
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){OutlinedButton(onClick={zoom=(zoom*1.25f).coerceAtMost(3f)}){Text("+")};OutlinedButton(onClick={zoom=(zoom/1.25f).coerceAtLeast(.5f)}){Text("−")};OutlinedButton(onClick={angle=45f;zoom=1f;elevation=.6f}){Text("1:1")}}
    Canvas(Modifier.fillMaxWidth().height(270.dp).pointerInput(mesh){detectTransformGestures{_,pan,z,rotation->if(z.isFinite()&&z>0&&pan.x.isFinite()&&pan.y.isFinite()&&rotation.isFinite()){zoom=(zoom*z).coerceIn(.5f,3f);angle=((angle+pan.x*.3f+rotation)%360+360)%360;elevation=(elevation+pan.y*.002f).coerceIn(.15f,.95f)}}}){
        val n=mesh.size
        fun p(i:Int,j:Int):Offset?{val z=mesh[j][i]?:return null;val x=i.toFloat()/(n-1)-.5f;val y=j.toFloat()/(n-1)-.5f;val h=if(hi==lo)0f else ((z-lo)/(hi-lo)-.5).toFloat()
            val rad=angle*PI/180;val u=(x*cos(rad)-y*sin(rad)).toFloat();val v=(x*sin(rad)+y*cos(rad)).toFloat();return Offset(size.width*(.5f+.58f*u*zoom),size.height*(.5f+(.56f*elevation*v-.42f*h)*zoom))}
        for(j in 0 until n)for(i in 0 until n){val a=p(i,j)?:continue;if(i+1<n)p(i+1,j)?.let{drawLine(color,a,it,1.3f)};if(j+1<n)p(i,j+1)?.let{drawLine(color.copy(alpha=.65f),a,it,1.3f)}}
    }
}
@Composable internal fun SensorFitPanel(data:SessionStore.SessionDetail){
    var selected by rememberSaveable(data.id){mutableIntStateOf(0)}
    var result by remember(data.id){mutableStateOf<MeasurementStatistics.Regression?>(null)}
    var n by remember(data.id){mutableIntStateOf(0)}
    var failed by remember(data.id){mutableStateOf(false)}
    val streams=data.streams.filter{!it.spectrum&&it.instrument !in setOf(Instrument.COMPASS,Instrument.GPS,Instrument.BLE,Instrument.COLOR,Instrument.INCLINATION)}
    if(streams.isEmpty())return
    var expanded by remember{mutableStateOf(false)}
    val s=streams[selected.coerceIn(streams.indices)]
    OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(stringResource(R.string.ux_lab_fit),style=MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.ux_lab_fit_hint),style=MaterialTheme.typography.bodySmall)
        Box{
            OutlinedButton(onClick={expanded=true}){Text(s.instrument?.let{stringResource(it.labelId())}?:s.name)}
            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){streams.forEachIndexed{i,item->DropdownMenuItem(text={Text(item.instrument?.let{stringResource(it.labelId())}?:item.name)},onClick={selected=i;expanded=false;result=null;failed=false})}}
        }
        Button(onClick={
            val points=s.buckets.filter(HistoricalAnalysis::valid).map{((it.startNs/2.0+it.endNs/2.0)/1e9) to it.mean}
            n=points.size;result=runCatching{MeasurementStatistics.regress(points)}.getOrNull();failed=result==null
        }){Text(stringResource(R.string.ux_lab_fit_run))}
        if(failed)Text(stringResource(R.string.ux_lab_fit_invalid))
        result?.let{r->Text(stringResource(R.string.ux_lab_fit_blocks)+": "+n);Text(stringResource(R.string.ux_lab_fit_slope)+": "+fmt(r.slope)+" "+s.unit+"/s");Text(stringResource(R.string.ux_lab_fit_intercept)+": "+fmt(r.intercept)+" "+s.unit);Text("R² = "+(r.rSquared?.let(::fmt)?:"—"));Text(stringResource(R.string.ux_lab_fit_rms)+": "+fmt(r.residualRms))}
    }}
}

@Composable private fun CurveCanvas(points:List<Pair<Double,Double>?>){
    val valid=points.filterNotNull();if(valid.size<2)return
    val xmin=valid.minOf{it.first};val xmax=valid.maxOf{it.first};val ymin=valid.minOf{it.second};val ymax=valid.maxOf{it.second}
    val span=maxOf(xmax-xmin,ymax-ymin,1e-9);val cx=xmin+(xmax-xmin)/2;val cy=ymin+(ymax-ymin)/2
    val color=MaterialTheme.colorScheme.primary;val axes=MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(280.dp)){
        val factor=min(size.width,size.height)*.9/span
        fun p(v:Pair<Double,Double>)=Offset((size.width/2+(v.first-cx)*factor).toFloat(),(size.height/2-(v.second-cy)*factor).toFloat())
        val origin=p(0.0 to 0.0);if(origin.x in 0f..size.width)drawLine(axes,Offset(origin.x,0f),Offset(origin.x,size.height));if(origin.y in 0f..size.height)drawLine(axes,Offset(0f,origin.y),Offset(size.width,origin.y))
        for(i in 1 until points.size){val a=points[i-1]?:continue;val b=points[i]?:continue;if(hypot(a.first-b.first,a.second-b.second)<=span*.25)drawLine(color,p(a),p(b),2f)}
    }
    Text("X: "+fmt(xmin)+" … "+fmt(xmax)+" · Y: "+fmt(ymin)+" … "+fmt(ymax),style=MaterialTheme.typography.bodySmall)
}

@Composable private fun VectorFieldCanvas(arrows:List<FieldPlots.Arrow>,bounds:FieldPlots.Bounds){
    val color=MaterialTheme.colorScheme.primary
    val peak=arrows.maxOfOrNull{hypot(it.u,it.v)}?:return
    Canvas(Modifier.fillMaxWidth().height(280.dp)){
        val sx=size.width/(bounds.xmax-bounds.xmin)
        val sy=size.height/(bounds.ymax-bounds.ymin)
        val length=min(size.width,size.height)/24
        for(a in arrows){
            val p=Offset(((a.origin.x-bounds.xmin)*sx).toFloat(),(size.height-(a.origin.y-bounds.ymin)*sy).toFloat())
            if(peak==0.0){drawCircle(color,1.5f,p);continue}
            val d=Offset((a.u/peak*length).toFloat(),(-a.v/peak*length).toFloat())
            val q=p+d;drawLine(color,p,q,1.5f)
            val norm=d.getDistance()
            if(norm>1f){
                val unit=d/norm;val normal=Offset(-unit.y,unit.x)
                val head=min(5f,norm*.4f)
                drawLine(color,q,q-unit*head+normal*head*.5f,1.5f)
                drawLine(color,q,q-unit*head-normal*head*.5f,1.5f)
            }
        }
    }
    Text("X: "+fmt(bounds.xmin)+" … "+fmt(bounds.xmax)+" · Y: "+fmt(bounds.ymin)+" … "+fmt(bounds.ymax),style=MaterialTheme.typography.bodySmall)
}
