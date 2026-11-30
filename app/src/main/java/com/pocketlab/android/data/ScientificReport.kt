package com.pocketlab.android.data

import android.content.Context
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextDirectionHeuristics
import com.pocketlab.android.R
import com.pocketlab.android.labelId
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.util.Locale

/** PDF generated locally; charts are bounded historical summaries, not raw traces. */
object ScientificReport{
    fun write(data:SessionStore.SessionDetail,out:OutputStream,context:Context){
        fun tr(id:Int)=context.getString(id)
        val rtl=context.resources.configuration.layoutDirection==android.view.View.LAYOUT_DIRECTION_RTL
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
            val tp=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{textSize=size;this.color=color;isFakeBoldText=bold}
            val layout=StaticLayout.Builder.obtain(value,0,value.length,tp,507)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(if(rtl)TextDirectionHeuristics.RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .setIncludePad(true).build()
            if(page==null||y+layout.height>790)next()
            val canvas=page!!.canvas
            canvas.save();canvas.translate(44f,y);layout.draw(canvas);canvas.restore()
            y+=layout.height+5
        }
        try{
            next()
            text(tr(R.string.report_title),20f,Color.rgb(12,105,99),true)
            text(data.title,15f,bold=true)
            text(tr(R.string.report_session)+": "+data.id)
            text(tr(R.string.duration)+": "+String.format(Locale.ROOT,"%.3f s",data.durationNs/1e9)+" · "+tr(if(data.complete)R.string.report_complete else R.string.incomplete))
            data.activeDurationNs?.let{text(tr(if(data.activeDurationFinal)R.string.active_duration else R.string.active_duration_checkpoint)+": "+String.format(Locale.ROOT,"%.3f s",it/1e9))}
            if(data.missingInstruments.isNotEmpty()){
                text(tr(R.string.no_sensor_data),11f,Color.rgb(150,50,40))
                data.missingInstruments.forEach{i->text(tr(i.labelId()))}
            }
            if(data.description.isNotBlank())text(data.description)
            if(data.tags.isNotEmpty())text(data.tags.joinToString(" · "))
            if(data.markers.isNotEmpty()){
                text(tr(R.string.event_markers),14f,bold=true)
                data.markers.forEach{marker->text(String.format(Locale.ROOT,"%.3f s",marker.timestampNs/1e9)+" · "+marker.label)}
            }
            text(tr(R.string.report_disclaimer))
            text(tr(R.string.report_summary))
            y+=12
            for(s in data.streams){
                if(y>620)next()
                text((s.instrument?.let{tr(it.labelId())}?:s.name)+" / "+s.unit,14f,Color.rgb(12,105,99),true)
                text(tr(R.string.samples)+": "+s.count+(if(s.spectrum)" · "+tr(R.string.spectral_max) else ""))
                if(s.damaged)text(tr(R.string.damaged),11f,Color.rgb(150,50,40))
                text(tr(R.string.ux_report_observations),11f,bold=true)
                if(s.count<10)text(tr(R.string.ux_report_low_count))
                if(s.stats==null)text(tr(R.string.ux_report_no_stats))else text(tr(R.string.ux_report_spread))
                s.stats?.let{st->
                    text(tr(R.string.minimum)+" "+String.format(Locale.ROOT,"%.4f",st.min)+" · "+tr(R.string.maximum)+" "+String.format(Locale.ROOT,"%.4f",st.max)+" · "+tr(R.string.mean)+" "+String.format(Locale.ROOT,"%.4f",st.mean))
                    text("RMS "+String.format(Locale.ROOT,"%.4f",st.rms)+" · "+tr(R.string.deviation)+" "+String.format(Locale.ROOT,"%.4f",st.standardDeviation))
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
            text(tr(R.string.report_footer),10f)
            page?.let{doc.finishPage(it)};page=null
            doc.writeTo(out)
        }finally{
            page?.let{runCatching{doc.finishPage(it)}}
            doc.close()
        }
    }
}
