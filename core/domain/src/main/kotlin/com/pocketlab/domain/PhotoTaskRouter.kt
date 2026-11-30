package com.pocketlab.domain

/** Local, deterministic dispatch. Recognized text is data, never executable code.
 * The selected input must be confirmed by the user before a calculation starts. */
object PhotoTaskRouter {
    enum class Tool(val mode:Int){
        EXPRESSION(80), EQUATION(82), DEFINITE(83), RELATION(84), TRANSCENDENTAL(85), LIMIT(86), PHYSICS(87), SYMBOLIC(13), ROOTS(17), INVERSE(4), SVD(66),
        PINV(69), PCA(70), CHOLESKY(71), COMPLEX_SYSTEM(56), MATRIX_PRODUCT(73),
        SPARSE(64), STATISTICS(44), LAPLACE(59), Z_TRANSFORM(60), GRAPH(81), LATEX(79)
    }
    data class Route(val tool:Tool,val input:String)
    private val headers=listOf(
        listOf("deriva","derivar","derivada","differentiate","derivative","d/dx") to Tool.SYMBOLIC,
        listOf("integra","integrar","integral","integrate","antiderivative") to Tool.SYMBOLIC,
        listOf("raices","raíces","roots") to Tool.ROOTS,
        listOf("inversa","inverse","matrix inverse","matriz inversa") to Tool.INVERSE,
        listOf("svd","descomposicion svd","descomposición svd") to Tool.SVD,
        listOf("pseudoinversa","pseudoinverse","moore-penrose") to Tool.PINV,
        listOf("pca","componentes principales") to Tool.PCA,
        listOf("cholesky") to Tool.CHOLESKY,
        listOf("sistema complejo","complex system") to Tool.COMPLEX_SYSTEM,
        listOf("producto matricial","matrix product") to Tool.MATRIX_PRODUCT,
        listOf("csr","matriz dispersa","sparse matrix") to Tool.SPARSE,
        listOf("test estadistico","test estadístico","statistical test") to Tool.STATISTICS,
        listOf("laplace","transformada de laplace") to Tool.LAPLACE,
        listOf("transformada z","z transform") to Tool.Z_TRANSFORM,
        listOf("grafica","gráfica","graficar","representa","plot","graph") to Tool.GRAPH,
        listOf("latex") to Tool.LATEX,
        listOf("calcula","calcular","evaluate","calculate") to Tool.EXPRESSION
    )
    fun normalize(text:String):String{
        require(text.length<=6000)
        return text.replace("\r\n","\n").replace('\r','\n')
            .replace('−','-').replace('×','*').replace('÷','/').replace("π","pi")
            .replace('·','*').replace('⋅','*').replace('＋','+').replace('＝','=')
            .replace('（','(').replace('）',')')
            .replace(Regex("[⁰¹²³⁴⁵⁶⁷⁸⁹⁻⁺]+")){m->
                val map="⁰¹²³⁴⁵⁶⁷⁸⁹⁻⁺";val ascii="0123456789-+"
                val exponent=m.value.map{ascii[map.indexOf(it)]}.joinToString("")
                if(exponent.length==1&&exponent[0].isDigit())"^"+exponent else "^("+exponent+")"
            }.replace(Regex("√\\s*\\("),"sqrt(")
            .replace(Regex("√\\s*([0-9]+(?:\\.[0-9]+)?)")){m->"sqrt("+m.groupValues[1]+")"}
            .trim()
    }
    private fun expression(s:String):Boolean{
        if(s.isBlank()||s.length>240||s.contains('\n'))return false
        return runCatching{AdvancedMath.Expression.parse(s)}.isSuccess
    }
    private fun constant(s:String):Boolean=expression(s)&&runCatching{AdvancedMath.freeVariables(s).isEmpty()}.getOrDefault(false)
    private fun realRows(s:String):Boolean{
        val rows=s.lines().filter{it.isNotBlank()}
        if(rows.isEmpty()||rows.size>128)return false
        val parsed=rows.map{it.trim().split(Regex("\\s+"))}
        return parsed[0].isNotEmpty()&&parsed[0].size<=128&&parsed.all{row->
            row.size==parsed[0].size&&row.all{it.toDoubleOrNull()?.isFinite()==true}
        }
    }
    /** Split independently reviewable OCR blocks; never infer where a multi-line matrix ends. */
    fun exercises(blocks:List<String>):List<String>{
        require(blocks.size<=128)
        return blocks.flatMap{block->block.split(Regex("\\n\\s*\\n"))}.map{it.trim()}
            .filter{it.isNotBlank()&&it.length<=6000}.distinct().take(24)
    }
    fun detect(raw:String):Route?{
        var text=normalize(raw);if(text.isBlank())return null
        val limit=Regex("^(?:l[ií]mite|limit|lim)\\s+(?:x\\s*(?:→|->)\\s*)?([^:\\n]+):\\s*(.+)$",RegexOption.IGNORE_CASE).matchEntire(text)
        if(limit!=null&&expression(limit.groupValues[2]))return Route(Tool.LIMIT,limit.groupValues[2]+"\n"+limit.groupValues[1].trim())
        val bracket=Regex("^(.+=.+)\\n\\s*\\[([^,\\]]+),([^\\]]+)\\]\\s*$").matchEntire(text)
        if(bracket!=null){
            val eq=bracket.groupValues[1];val a=bracket.groupValues[2].trim();val b=bracket.groupValues[3].trim()
            if(eq.split('=').size==2&&eq.split('=').all(::expression)&&constant(a)&&constant(b))return Route(Tool.TRANSCENDENTAL,"$eq\n$a\n$b")
        }
        if(runCatching{PhysicsWordProblems.solve(text)}.isSuccess)return Route(Tool.PHYSICS,text)
        if(text.lines().size in 2..12&&text.lines().all{line->Regex("<=|>=|!=|≤|≥|≠|=|<|>").findAll(line).count()==1}&&runCatching{RationalRelations.solve(text)}.isSuccess)return Route(Tool.RELATION,text)
        // Accept an explicit request for a sign relation in either language.
        text=text.replace(Regex("^(?:resuelve|resolver|solve)\\s+(?:(?:la|the)\\s+)?(?:inecuaci[oó]n|desigualdad|inequality)(?:\\s*:\\s*|\\s+)",RegexOption.IGNORE_CASE),"")
        // Explicit equation requests or a standalone equality; no assumed values.
        text=text.replace(Regex("^(resuelve|resolver|solve)(\\s+(la\\s+)?ecuaci[oó]n|\\s+the\\s+equation)?(?:\\s*:\\s*|\\s+)",RegexOption.IGNORE_CASE),"")
        if(text.count{it=='='}==1&&!text.contains('\n')){
            val parts=text.split('=')
            if(parts.all(::expression)&&runCatching{
                parts.forEach{AdvancedMath.exactPolynomial(it)}
            }.isSuccess)return Route(Tool.EQUATION,text)
        }
        // Rational relations: require exact supported algebra and explicit comparison.
        val relation=Regex("<=|>=|!=|≤|≥|≠|=|<|>").findAll(text).toList()
        if(relation.size==1&&!text.contains('\n')){
            val op=relation.single()
            val left=text.substring(0,op.range.first);val right=text.substring(op.range.last+1)
            if(expression(left)&&expression(right)&&runCatching{
                AdvancedMath.simplifyRational("($left)-($right)")
            }.isSuccess)return Route(Tool.RELATION,text)
        }
        // Plain-text bounded integral notation: integral [a,b]: expression.
        val bounded=Regex("^(?:integral|integrate|∫)\\s*\\[([^,\\]]+),([^\\]]+)\\]\\s*:?\\s*(.+)$",RegexOption.IGNORE_CASE).matchEntire(text)
        if(bounded!=null){
            val a=bounded.groupValues[1].trim();val b=bounded.groupValues[2].trim()
            val f=bounded.groupValues[3].removeSuffix("dx").trim()
            if(expression(f)&&constant(a)&&constant(b)&&runCatching{'y' !in AdvancedMath.freeVariables(f)}.getOrDefault(false))
                return Route(Tool.DEFINITE,"$f\n$a\n$b")
        }
        // Explicit symbolic prefixes, not a guess about bounds or unknown variables.
        if(text.startsWith("∫")&&text.endsWith("dx")){
            val body=text.removePrefix("∫").removeSuffix("dx").trim()
            if(expression(body))return Route(Tool.SYMBOLIC,"I\n$body")
        }
        for((names,tool)in headers)for(name in names){
            val lower=text.lowercase(java.util.Locale.ROOT)
            if(!lower.startsWith(name))continue
            val rest=text.substring(name.length)
            if(rest.isEmpty()||rest.first() !in listOf(' ',':','\n','\t'))continue
            var body=rest.trimStart(' ',':','\n','\t')
            if(tool in setOf(Tool.SVD,Tool.PINV,Tool.PCA,Tool.INVERSE,Tool.CHOLESKY))body=body.lines().joinToString("\n"){it.trim().trim('[',']','(',')','│','|').trim()}
            if(body.isBlank())return null
            return when(tool){
                Tool.SYMBOLIC->if(expression(body))Route(tool,(if(names.first()=="integra")"I" else "D")+"\n"+body)else null
                Tool.EXPRESSION->if(constant(body))Route(tool,body)else null
                Tool.SVD,Tool.PINV,Tool.PCA,Tool.INVERSE,Tool.CHOLESKY->if(realRows(body))Route(tool,body)else null
                Tool.GRAPH->{
                    val lines=body.lines().filter{it.isNotBlank()}
                    val f=lines.first().removePrefix("y=").removePrefix("y =").trim()
                    if(expression(f)&&runCatching{'y' !in AdvancedMath.freeVariables(f)}.getOrDefault(false)&&lines.size<=2)Route(tool,f+"\n"+(lines.getOrNull(1)?:"-10 10"))else null
                }
                else->Route(tool,body)
            }
        }
        // Only standalone constant expressions; never silently assign x or y.
        if(constant(text))return Route(Tool.EXPRESSION,text)
        return null
    }
}
