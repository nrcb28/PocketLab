package com.pocketlab.android

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pocketlab.domain.FractalMath
import com.pocketlab.domain.ComplexValue
import kotlinx.coroutines.*
import java.util.Locale
import kotlin.math.abs

internal fun formatExtendedComplex(z:ComplexValue):String =
    String.format(Locale.ROOT,"%.12g %s %.12gi",z.re,if(z.im<0)"−" else "+",abs(z.im))

@Composable internal fun FractalPreview(r:FractalMath.Raster){
    val bitmap=remember(r){Bitmap.createBitmap(r.pixels,r.width,r.height,Bitmap.Config.ARGB_8888)}
    val image=remember(bitmap){bitmap.asImageBitmap()}
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var busy by remember{mutableStateOf(false)};var failed by remember{mutableStateOf(false)}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")){uri->
        if(uri!=null){busy=true;scope.launch{
            try{withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri,"w")).use{check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}}}
            catch(e:CancellationException){throw e}catch(e:Exception){failed=true}finally{busy=false}
        }}else busy=false
    }
    Image(image,contentDescription=stringResource(R.string.ux_new_fractal),modifier=Modifier.fillMaxWidth().heightIn(max=480.dp).aspectRatio(1f))
    TextButton(enabled=!busy,onClick={failed=false;busy=true;try{export.launch("pocketlab-fractal.png")}catch(e:Exception){busy=false;failed=true}}){Text("PNG")}
    if(failed)Text(stringResource(R.string.ux_calc_storage_error),color=MaterialTheme.colorScheme.error)
}
