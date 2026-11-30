package com.pocketlab.domain
object CalculatorEditor {
    data class Edit(val text:String,val cursor:Int)
    fun key(text:String,start:Int,end:Int,token:String,limit:Int=240):Edit{
        require(limit in 1..240&&text.length<=limit&&start in 0..text.length&&end in 0..text.length)
        val lo=minOf(start,end);val hi=maxOf(start,end)
        if(token=="AC")return Edit("",0)
        if(token=="⌫"){
            if(lo!=hi)return Edit(text.removeRange(lo,hi),lo)
            if(lo==0)return Edit(text,0)
            val prev=text.offsetByCodePoints(lo,-1)
            return Edit(text.removeRange(prev,lo),prev)
        }
        require(token.length in 1..240)
        if(text.length-(hi-lo)+token.length>limit)return Edit(text,end)
        return Edit(text.replaceRange(lo,hi,token),lo+token.length)
    }
}
