package com.pocketlab.android.engine

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.util.concurrent.atomic.AtomicLong

object ExternalSensors{
    @SuppressLint("MissingPermission")
    fun gps(context:Context):Flow<SensorSample> = callbackFlow{
        val manager=context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if(!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)){close(IllegalStateException("E003 Activa la ubicación GPS"));return@callbackFlow}
        val seq=AtomicLong()
        val listener=object:LocationListener{
            override fun onLocationChanged(location:Location){
                if(!location.hasAccuracy()||!location.latitude.isFinite()||!location.longitude.isFinite()||!location.accuracy.isFinite())return
                val q=when{location.accuracy<=5->SampleQuality.HIGH;location.accuracy<=20->SampleQuality.MEDIUM;else->SampleQuality.LOW}
                trySend(SensorSample(Instrument.GPS,location.elapsedRealtimeNanos,listOf(location.latitude.toFloat(),location.longitude.toFloat(),location.accuracy),q,seq.getAndIncrement()))
            }
            override fun onProviderDisabled(provider:String){close(IllegalStateException("E003 GPS desactivado"))}
            override fun onProviderEnabled(provider:String){}
            @Deprecated("Legacy listener callback") override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
        }
        try{manager.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,0f,listener,Looper.getMainLooper())}
        catch(e:Exception){close(e);return@callbackFlow}
        awaitClose{runCatching{manager.removeUpdates(listener)}}
    }.buffer(32)

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun wifi(context:Context):Flow<SensorSample> = flow{
        val cm=context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val wm=context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        var seq=0L
        while(currentCoroutineContext().isActive){
            val network=cm.activeNetwork
            val caps=network?.let{cm.getNetworkCapabilities(it)}
            val info=if(caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true){
                if(Build.VERSION.SDK_INT>=31)caps.transportInfo as? WifiInfo else wm.connectionInfo
            }else null
            val rssi=info?.rssi
            if(rssi!=null&&rssi in -126..0)emit(SensorSample(Instrument.WIFI,SystemClock.elapsedRealtimeNanos(),listOf(rssi.toFloat()),SampleQuality.UNKNOWN,seq++,timestampEstimated=true))
            delay(1000)
        }
    }.flowOn(Dispatchers.IO)
}
