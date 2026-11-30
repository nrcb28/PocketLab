package com.pocketlab.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhotoOcrTest{
    @Test fun bundledOcrReadsSyntheticPrintedDigits()=runBlocking{
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val directory=File(context.cacheDir,"photo-scan").apply{mkdirs()}
        val file=File.createTempFile("ocr-test-",".png",directory)
        try{
            val bitmap=Bitmap.createBitmap(1000,320,Bitmap.Config.ARGB_8888)
            try{
                Canvas(bitmap).apply{
                    drawColor(Color.WHITE)
                    drawText("12345",70f,220f,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK;textSize=150f})
                }
                file.outputStream().use{assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
            }finally{bitmap.recycle()}
            val uri=FileProvider.getUriForFile(context,context.packageName+".photo",file)
            val text=withTimeout(30000){PhotoOcr.recognize(context.contentResolver,uri)}
            assertEquals("12345",text.trim())
        }finally{file.delete()}
    }
}
