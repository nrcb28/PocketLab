package com.pocketlab.domain

/** Boolean expressions with explicit variables A-D; ! > & > ^ > |, parentheses. */
object BooleanLogic{
    data class Table(val variables:List<Char>,val rows:List<Pair<String,Boolean>>)
    fun table(expression:String):Table{
        val s=expression.filterNot{it.isWhitespace()}.uppercase(java.util.Locale.ROOT)
        require(s.length in 1..160)
        val variables=s.filter{it in 'A'..'D'}.toList().distinct().sorted()
        require(variables.isNotEmpty())
        fun evaluate(values:Map<Char,Boolean>):Boolean{
            var p=0
            fun take(c:Char):Boolean=if(p<s.length&&s[p]==c){p++;true}else false
            lateinit var parseOr:(Int)->Boolean
            fun atom(depth:Int):Boolean{
                require(depth<=32&&p<s.length)
                if(take('!'))return !atom(depth+1)
                if(take('(')){val result=parseOr(depth+1);require(take(')'));return result}
                val c=s[p++];return when(c){'0'->false;'1'->true;else->requireNotNull(values[c])}
            }
            fun and(depth:Int):Boolean{var v=atom(depth);while(take('&')){val b=atom(depth);v=v&&b};return v}
            fun xor(depth:Int):Boolean{var v=and(depth);while(take('^'))v=v xor and(depth);return v}
            parseOr={depth->var v=xor(depth);while(take('|')){val b=xor(depth);v=v||b};v}
            val result=parseOr(0);require(p==s.length);return result
        }
        return Table(variables,List(1 shl variables.size){i->val bits=i.toString(2).padStart(variables.size,'0');bits to evaluate(variables.zip(bits.map{it=='1'}).toMap())})
    }
}
