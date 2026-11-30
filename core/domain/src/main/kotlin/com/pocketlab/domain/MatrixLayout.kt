package com.pocketlab.domain

import kotlin.math.*

/** Numeric matrix reconstruction from aligned OCR tokens. Does not choose an operation. */
object MatrixLayout {
    fun reconstruct(tokens:List<FormulaLayout.Token>):String?{
        if(tokens.size !in 4..256)return null
        val numbers=tokens.filter{it.text.trim().toDoubleOrNull()?.isFinite()==true}
        if(numbers.size!=tokens.size)return null
        val height=numbers.map{it.height}.sorted()[numbers.size/2].toDouble()
        val rows=mutableListOf<MutableList<FormulaLayout.Token>>()
        for(t in numbers.sortedBy{it.cy}){
            val last=rows.lastOrNull()
            if(last!=null&&abs(last.map{it.cy}.average()-t.cy)<=height*.45)last.add(t)
            else rows.add(mutableListOf(t))
        }
        if(rows.size !in 2..16)return null
        val sorted=rows.map{it.sortedBy{t->t.left}}
        val n=sorted[0].size
        if(n !in 2..16||sorted.any{it.size!=n})return null
        if(sorted.any{r->r.zipWithNext().any{(a,b)->b.left<a.right}})return null
        val centers=DoubleArray(n){j->sorted.map{r->(r[j].left+r[j].right)/2.0}.average()}
        val tolerance=height*.75
        if(sorted.any{r->r.indices.any{j->abs((r[j].left+r[j].right)/2.0-centers[j])>tolerance}})return null
        if(centers.asList().zipWithNext().any{(a,b)->b-a<height*.7})return null
        return sorted.joinToString("\n"){r->r.joinToString(" "){it.text.trim()}}
    }
}
