package com.pocketlab.android.engine
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import com.pocketlab.domain.PrivateProbeAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Proxy
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** One user-initiated health request. No load generation. */
object HealthProbe{
    data class Result(val status:Int,val elapsedMs:Long)
    private var busy=false
    private var lastStart:Long?=null
    @Synchronized private fun acquire():Boolean{
        val now=SystemClock.elapsedRealtime()
        if(busy||lastStart?.let{now-it<30_000L}==true)return false
        busy=true;lastStart=now;return true
    }
    @Synchronized private fun release(){busy=false}
    suspend fun check(context:Context,ip:String):Result=withContext(Dispatchers.IO){
        require(PrivateProbeAddress.valid(ip))
        check(acquire()){"Probe busy or cooldown"}
        try{
            val cm=context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network=cm.activeNetwork?:error("No active Wi-Fi")
            val caps=cm.getNetworkCapabilities(network)?:error("No network capabilities")
            check(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)){"Wi-Fi required"}
            val conn=network.openConnection(URL("https://"+ip+"/health"),Proxy.NO_PROXY) as HttpsURLConnection
            try{
                conn.requestMethod="HEAD";conn.instanceFollowRedirects=false;conn.useCaches=false
                conn.connectTimeout=3000;conn.readTimeout=3000
                val start=SystemClock.elapsedRealtime()
                Result(conn.responseCode,SystemClock.elapsedRealtime()-start)
            }finally{conn.disconnect()}
        }finally{release()}
    }
}
