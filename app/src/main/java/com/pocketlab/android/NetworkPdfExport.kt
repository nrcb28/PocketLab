package com.pocketlab.android
import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import android.text.StaticLayout
import android.text.TextPaint
import android.text.Layout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.*

@Composable internal fun NetworkPdfExport(lines:List<String>,enabled:Boolean,filename:String="pocketlab-wifi-report.pdf"){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var pending by rememberSaveable{mutableStateOf<String?>(null)}
    var writing by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf<Int?>(null)}
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
        val payload=pending;pending=null
        if(uri!=null&&payload!=null){
            writing=true
            scope.launch{
                try{withContext(Dispatchers.IO){
                    val doc=PdfDocument()
                    try{
                        require(payload.length<=65536)
                        val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{textSize=12f}
                        val layout=StaticLayout.Builder.obtain(payload,0,payload.length,paint,505).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                        var first=0;var pageNumber=1
                        while(first<layout.lineCount){
                            val top=layout.getLineTop(first)
                            var end=first+1
                            while(end<layout.lineCount&&layout.getLineTop(end+1)-top<=730)end++
                            val bottom=layout.getLineTop(end)
                            check(bottom-top<=730&&pageNumber<=100)
                            val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,pageNumber).create())
                            try{
                                val canvas=page.canvas
                                canvas.save()
                                canvas.clipRect(45f,45f,550f,45f+(bottom-top))
                                canvas.translate(45f,45f-top)
                                layout.draw(canvas)
                                canvas.restore()
                                canvas.drawText(pageNumber.toString(),535f,810f,paint)
                            }finally{doc.finishPage(page)}
                            first=end;pageNumber++
                        }
                        val out=context.contentResolver.openOutputStream(uri,"w")?:error("destination")
                        out.use{doc.writeTo(it)}
                    }finally{doc.close()}
                };status=R.string.export_done}
                catch(e:CancellationException){throw e}catch(e:Exception){status=R.string.export_failed}finally{writing=false}
            }
        }
    }
    OutlinedButton(enabled=enabled&&!writing&&pending==null&&lines.sumOf{it.length+2}<=65536,onClick={pending=lines.joinToString("\n\n");status=null;try{launcher.launch(filename)}catch(e:Exception){pending=null;status=R.string.export_failed}}){Text(stringResource(R.string.export_pdf))}
    status?.let{Text(stringResource(it))}
}
