package com.pocketlab.domain
/** One-column CSV of result lines; neutralizes spreadsheet formula prefixes. */
object CalculationCsv {
    fun encode(text:String):String{
        require(text.length<=120000)
        return buildString{
            append("result\r\n")
            text.lineSequence().forEach{line->
                val leading=line.trimStart()
                val safe=if(leading.firstOrNull() in listOf('=','+','-','@')||line.startsWith("\t")||line.startsWith("\r"))"'"+line else line
                append('"');append(safe.replace("\"","\"\""));append("\"\r\n")
            }
        }
    }
}
