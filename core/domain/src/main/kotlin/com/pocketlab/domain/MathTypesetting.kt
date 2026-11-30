package com.pocketlab.domain

/** Bounded offline LaTeX subset. Unknown commands are rejected, never executed. */
object MathTypesetting {
    sealed interface Node
    data class Text(val value:String):Node
    data class Row(val items:List<Node>):Node
    data class Fraction(val numerator:Node,val denominator:Node):Node
    data class Root(val radicand:Node):Node
    data class Script(val base:Node,val superscript:Node?,val subscript:Node?):Node
    fun parse(source:String):Node{
        require(source.length in 1..1024)
        var i=0;var count=0
        fun <T:Node> counted(node:T):T{require(++count<=256);return node}
        val symbols=mapOf("alpha" to "α","beta" to "β","gamma" to "γ","theta" to "θ","lambda" to "λ","mu" to "μ","pi" to "π","sigma" to "σ","infty" to "∞","int" to "∫","sum" to "∑","prod" to "∏","partial" to "∂","times" to "×","cdot" to "·","pm" to "±","le" to "≤","ge" to "≥","neq" to "≠","rightarrow" to "→","sin" to "sin","cos" to "cos","tan" to "tan","ln" to "ln","log" to "log","exp" to "exp")
        lateinit var atom:(Int)->Node
        lateinit var sequence:(Int)->Node
        fun group(d:Int):Node{
            require(d<=12&&i<source.length&&source[i]=='{');i++
            val node=sequence(d+1)
            require(i<source.length&&source[i]=='}');i++;return node
        }
        atom={d->
            require(d<=12&&i<source.length)
            val ch=source[i++]
            when(ch){
                '{'->{i--;group(d)}
                '\\'->{
                    val start=i
                    while(i<source.length&&source[i].isLetter())i++
                    require(i>start)
                    val cmd=source.substring(start,i)
                    when(cmd){
                        "frac"->counted(Fraction(group(d),group(d)))
                        "sqrt"->counted(Root(group(d)))
                        else->counted(Text(requireNotNull(symbols[cmd]){"unsupported LaTeX command"}))
                    }
                }
                '}','^','_'->throw IllegalArgumentException("unexpected token")
                else->counted(Text(ch.toString()))
            }
        }
        sequence={d->
            require(d<=12)
            val items=mutableListOf<Node>()
            while(i<source.length&&source[i]!='}'){
                if(source[i].isWhitespace()){i++;continue}
                val base=atom(d)
                var sup:Node?=null;var sub:Node?=null
                while(i<source.length&&source[i] in "^_"){
                    val sign=source[i++];val script=atom(d+1)
                    if(sign=='^'){require(sup==null);sup=script}else{require(sub==null);sub=script}
                }
                items.add(if(sup!=null||sub!=null)counted(Script(base,sup,sub))else base)
            }
            counted(Row(items))
        }
        val result=sequence(0);require(i==source.length);return result
    }
}
