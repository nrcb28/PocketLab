package com.pocketlab.android
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream

/** Bounded plain-text calculation report, not a LaTeX renderer. */
internal object CalculationPdf {
    fun write(text:String,out:OutputStream){
        require(text.length<=120000)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK;textSize=11f;typeface=Typeface.MONOSPACE}
        val lines=ArrayList<String>()
        for(line in text.lineSequence()){
            if(line.isEmpty())lines.add("")
            else {
                var i=0
                while(i<line.length){
                    val count=paint.breakText(line,i,line.length,true,515f,null).coerceAtLeast(1)
                    var end=(i+count).coerceAtMost(line.length)
                    if(end<line.length&&Character.isHighSurrogate(line[end-1])&&Character.isLowSurrogate(line[end]))end++
                    lines.add(line.substring(i,end));i=end
                    require(lines.size<=4000){"report too long"}
                }
            }
            require(lines.size<=4000){"report too long"}
        }
        val chunks=lines.chunked(47)
        val document=PdfDocument()
        try{
            chunks.forEachIndexed{index,rows->
                val page=document.startPage(PdfDocument.PageInfo.Builder(595,842,index+1).create())
                try{
                    val canvas=page.canvas
                    val title=Paint(paint).apply{textSize=16f;typeface=Typeface.DEFAULT_BOLD}
                    canvas.drawText("PocketLab",40f,40f,title)
                    rows.forEachIndexed{i,line->canvas.drawText(line,40f,68f+i*15f,paint)}
                    canvas.drawText((index+1).toString()+" / "+chunks.size,40f,810f,paint)
                }finally{document.finishPage(page)}
            }
            document.writeTo(out)
        }finally{document.close()}
    }
}
