package com.pocketlab.android.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.util.Locale

/** PDF generated locally; charts are bounded historical summaries, not raw traces. */
object ScientificReport{
    fun write(data:SessionStore.SessionDetail,out:OutputStream){
        val doc=PdfDocument()
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        var page:PdfDocument.Page?=null
        var y=0f
        var number=0
        fun next(){
            page?.let{doc.finishPage(it)}
            number++
            page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,number).create())
            y=48f
        }
        fun text(value:String,size:Float=11f,color:Int=Color.DKGRAY,bold:Boolean=false){
            if(page==null||y>788)next()
            paint.color=color;paint.textSize=size;paint.isFakeBoldText=bold
            val words=value.replace(Regex("[\\r\\n]+")," ").split(" ")
            var line=""
            for(word in words){
                val candidate=if(line.isEmpty())word else "$line $word"
                if(line.isNotEmpty()&&paint.measureText(candidate)>507){
                    page!!.canvas.drawText(line,44f,y,paint);y+=size+5
                    if(y>788)next()
                    line=word
                }else line=candidate
                if(paint.measureText(line)>507){
                    while(line.isNotEmpty()&&paint.measureText(line)>507){
                        val count=paint.breakText(line,true,507f,null).coerceAtLeast(1)
                        page!!.canvas.drawText(line.take(count),44f,y,paint);y+=size+5
                        if(y>788)next()
                        line=line.drop(count)
                    }
                }
            }
            if(line.isNotEmpty())page!!.canvas.drawText(line,44f,y,paint)
            y+=size+5
        }
        try{
            next()
            text("POCKETLAB / INFORME CIENTÍFICO",20f,Color.rgb(12,105,99),true)
            text(data.title,15f,bold=true)
            text("Sesión: "+data.id)
            text(String.format(Locale.ROOT,"Duración: %.3f s · %s",data.durationNs/1e9,if(data.complete)"completa" else "incompleta"))
            text("Mediciones del dispositivo; no constituyen una certificación metrológica.")
            text("Las gráficas muestran mínimos, máximos y medias por intervalos de tiempo. Los datos originales se conservan en la exportación ZIP.")
            y+=12
            for(s in data.streams){
                if(y>620)next()
                text(s.name+" / "+s.unit,14f,Color.rgb(12,105,99),true)
                text("Muestras: "+s.count+(if(s.spectrum)" · máximo espectral por ventana" else ""))
                if(s.damaged)text("Advertencia: archivo con datos dañados o incompletos.",11f,Color.rgb(150,50,40))
                s.stats?.let{st->
                    text(String.format(Locale.ROOT,"Mín %.4f · Máx %.4f · Media %.4f",st.min,st.max,st.mean))
                    text(String.format(Locale.ROOT,"RMS %.4f · Desviación %.4f",st.rms,st.standardDeviation))
                }
                if(s.buckets.isNotEmpty()){
                    if(y>620)next()
                    val canvas:Canvas=page!!.canvas
                    val top=y+8;val bottom=top+105;val left=48f;val right=547f
                    val lo=s.buckets.minOf{it.min};val hi=s.buckets.maxOf{it.max}
                    val range=(hi-lo).coerceAtLeast(.0001f)
                    fun yy(v:Float)=if(hi==lo)(top+bottom)/2 else bottom-(v-lo)/range*(bottom-top)
                    val duration=data.durationNs.coerceAtLeast(1).toDouble()
                    paint.color=Color.LTGRAY;paint.strokeWidth=1f
                    canvas.drawLine(left,bottom,right,bottom,paint)
                    canvas.drawLine(left,top,left,bottom,paint)
                    paint.color=Color.rgb(12,105,99);paint.strokeWidth=1.6f
                    s.buckets.forEach{b->
                        val x=left+(b.startNs/duration*(right-left)).toFloat().coerceIn(0f,right-left)
                        canvas.drawLine(x,yy(b.min),x,yy(b.max),paint)
                        canvas.drawCircle(x,yy(b.mean.toFloat()),1.2f,paint)
                    }
                    y=bottom+16
                    text("0 s – "+String.format(Locale.ROOT,"%.2f s",data.durationNs/1e9),10f)
                }
                y+=12
            }
            text("Generado localmente por PocketLab. Consulte las limitaciones y metadatos de calibración del archivo original.",10f)
            page?.let{doc.finishPage(it)};page=null
            doc.writeTo(out)
        }finally{
            page?.let{runCatching{doc.finishPage(it)}}
            doc.close()
        }
    }
}
