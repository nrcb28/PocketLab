package com.pocketlab.android.engine

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.SystemClock
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.util.UUID

/** Explicit foreground diagnostics. No traffic interception, probing or remote connections. */
object RadioDiagnostics{
    data class Link(val transports:List<String>,val iface:String?,val addresses:List<String>,val gateways:List<String>,val dns:List<String>,val mtu:Int?,val rxKbps:Int?,val txKbps:Int?,val validated:Boolean)
    data class AccessPoint(val name:String,val address:String,val mhz:Int,val rssi:Int,val security:String,val ageSeconds:Long)
    data class WifiSurvey(val enabled:Boolean,val refreshAccepted:Boolean,val points:List<AccessPoint>)
    data class Nearby(val address:String,val name:String,val rssi:Int,val services:List<UUID>,val connectable:Boolean)

    fun link(context:Context):Link?{
        val cm=context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network=cm.activeNetwork?:return null
        val caps=cm.getNetworkCapabilities(network)?:return null
        val lp=cm.getLinkProperties(network)
        val transports=listOf(NetworkCapabilities.TRANSPORT_WIFI to "Wi-Fi",NetworkCapabilities.TRANSPORT_CELLULAR to "Cellular",NetworkCapabilities.TRANSPORT_ETHERNET to "Ethernet",NetworkCapabilities.TRANSPORT_VPN to "VPN",NetworkCapabilities.TRANSPORT_BLUETOOTH to "Bluetooth").filter{caps.hasTransport(it.first)}.map{it.second}
        return Link(transports,lp?.interfaceName,lp?.linkAddresses?.map{it.toString()}.orEmpty(),lp?.routes?.filter{it.isDefaultRoute}?.mapNotNull{it.gateway?.hostAddress}.orEmpty(),lp?.dnsServers?.mapNotNull{it.hostAddress}.orEmpty(),lp?.mtu?.takeIf{it>0},caps.linkDownstreamBandwidthKbps.takeIf{it>0},caps.linkUpstreamBandwidthKbps.takeIf{it>0},caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
    }
    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    suspend fun wifi(context:Context):WifiSurvey=withContext(Dispatchers.IO){
        val wm=context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        if(!wm.isWifiEnabled)return@withContext WifiSurvey(false,false,emptyList())
        val accepted=wm.startScan()
        // Android may throttle scans; cached results always include age and never imply freshness.
        if(accepted)delay(3500)
        val now=SystemClock.elapsedRealtimeNanos()/1000
        val points=wm.scanResults.distinctBy{it.BSSID}.sortedByDescending{it.level}.take(100).map{
            AccessPoint(it.SSID.orEmpty(),it.BSSID.orEmpty(),it.frequency,it.level,it.capabilities.orEmpty(),((now-it.timestamp).coerceAtLeast(0))/1_000_000)
        }
        WifiSurvey(true,accepted,points)
    }
    data class Paired(val name:String,val address:String,val type:Int)
    @SuppressLint("MissingPermission")
    fun paired(context:Context):List<Paired>{
        val adapter=(context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?:return emptyList()
        if(!adapter.isEnabled)return emptyList()
        return adapter.bondedDevices.orEmpty().map{Paired(it.name.orEmpty(),it.address,it.type)}.sortedBy{it.name}.take(100)
    }
    @SuppressLint("MissingPermission")
    fun bluetooth(context:Context):Flow<Nearby> = callbackFlow{
        val adapter=(context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        val scanner=adapter?.takeIf{it.isEnabled}?.bluetoothLeScanner
        if(scanner==null){close(IllegalStateException("Bluetooth unavailable or disabled"));return@callbackFlow}
        val callback=object:ScanCallback(){
            override fun onScanResult(callbackType:Int,result:ScanResult){
                val record=result.scanRecord
                trySend(Nearby(result.device.address,record?.deviceName.orEmpty(),result.rssi,record?.serviceUuids?.map{it.uuid}.orEmpty().take(24),result.isConnectable))
            }
            override fun onScanFailed(errorCode:Int){close(IllegalStateException("BLE scan: "+errorCode))}
        }
        try{scanner.startScan(null,ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_POWER).build(),callback)}
        catch(e:Exception){close(e);return@callbackFlow}
        val timeout=launch{delay(12_000);close()}
        awaitClose{timeout.cancel();runCatching{scanner.stopScan(callback)}}
    }.buffer(64)
}
