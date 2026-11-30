package com.pocketlab.domain

/** Geometry-based candidates for isolated printed mathematical formulas.
 * Never overwrites OCR text. Not a trained handwriting recognition model. */
object FormulaLayout {
    data class Token(val text:String,val left:Int,val top:Int,val right:Int,val bottom:Int){
        init{require(text.length in 1..128&&left>=0&&top>=0&&right>left&&bottom>top&&right<=10000&&bottom<=10000)}
        val height:Int get()=bottom-top
        val width:Int get()=right-left
        val cy:Double get()=(top+bottom)/2.0
    }
    private fun join(tokens:List<Token>)=tokens.sortedBy{it.left}.joinToString(""){it.text}
    fun candidates(tokens:List<Token>):List<String>{
        require(tokens.size<=256)
        if(tokens.isEmpty())return emptyList()
        val out=linkedSetOf<String>()
        val bars=tokens.filter{it.text.matches(Regex("[-−—–_]+"))&&it.width>=2*it.height}
        if(bars.size==1){
            val bar=bars.single()
            val above=tokens.filter{it!==bar&&it.bottom<=bar.top+2&&it.left>=bar.left-8&&it.right<=bar.right+8}
            val below=tokens.filter{it!==bar&&it.top>=bar.bottom-2&&it.left>=bar.left-8&&it.right<=bar.right+8}
            if(above.isNotEmpty()&&below.isNotEmpty()&&above.size+below.size+1==tokens.size){
                fun singleRow(row:List<Token>)=row.maxOf{it.cy}-row.minOf{it.cy}<=row.maxOf{it.height}*0.55
                if(singleRow(above)&&singleRow(below))out.add("("+join(above)+")/("+join(below)+")")
            }
        }
        // Only reconstruct an isolated single baseline with small, raised integer scripts.
        val sorted=tokens.sortedBy{it.left}
        val baseline=sorted.map{it.height}.sorted()[sorted.size/2]
        val main=sorted.filter{it.height>=baseline*0.85}
        if(main.isNotEmpty()&&main.maxOf{it.cy}-main.minOf{it.cy}<=baseline*0.55){
            val text=StringBuilder();var prior:Token?=null;var changed=false;var valid=true
            for(t in sorted){
                val p=prior
                if(t in main){text.append(t.text);prior=t}
                else if(p!=null&&t.text.matches(Regex("-?[0-9]{1,3}"))&&t.height<=p.height*0.8&&t.bottom<=p.top+p.height*0.6&&t.left>=p.right-p.height/4&&t.left<=p.right+p.height/2){
                    text.append("^(").append(t.text).append(")");changed=true;prior=null
                }else{valid=false;break}
            }
            if(valid&&changed)out.add(text.toString())
        }
        return out.mapNotNull{candidate->runCatching{PhotoTaskRouter.normalize(candidate)}.getOrNull()}
            .filter{it.length<=240&&runCatching{AdvancedMath.Expression.parse(it)}.isSuccess}
    }
}
