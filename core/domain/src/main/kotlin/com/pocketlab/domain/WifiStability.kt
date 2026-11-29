package com.pocketlab.domain

/** Passive indicators, not channel utilization or load capacity. */
object WifiStability {
    data class Neighbor(val address:String,val frequencyMHz:Int,val rssi:Int,val ageSeconds:Long)
    data class Crowding(val coChannel:Int,val nearby24GHz:Int,val ageSeconds:Long)
    fun crowding(target:Neighbor,neighbors:List<Neighbor>,maxAgeSeconds:Long=60):Crowding?{
        if(target.frequencyMHz<=0||target.ageSeconds !in 0..maxAgeSeconds)return null
        val others=neighbors.filter{!it.address.equals(target.address,true)&&it.ageSeconds in 0..maxAgeSeconds&&it.rssi in -85..0&&it.frequencyMHz>0}.distinctBy{it.address.lowercase(java.util.Locale.ROOT)}
        val co=others.count{it.frequencyMHz==target.frequencyMHz}
        val adjacent=if(target.frequencyMHz in 2412..2484)others.count{it.frequencyMHz in 2412..2484&&it.frequencyMHz!=target.frequencyMHz&&kotlin.math.abs(it.frequencyMHz-target.frequencyMHz)<20}else 0
        return Crowding(co,adjacent,target.ageSeconds)
    }
    enum class Association { SELECTED, OTHER, DISCONNECTED, UNKNOWN }
    data class Observation(val association:Association,val rssi:Int?=null,val linkMbps:Int?=null)
    data class Summary(val observations:Int,val selected:Int,val other:Int,val disconnected:Int,val unknown:Int,val meanRssi:Double?,val minRssi:Int?,val maxRssi:Int?,val minLinkMbps:Int?,val maxLinkMbps:Int?)
    fun summarize(samples:List<Observation>):Summary{
        val selected=samples.filter{it.association==Association.SELECTED}
        val rssi=selected.mapNotNull{it.rssi?.takeIf{v->v in -126..0}}
        val speeds=selected.mapNotNull{it.linkMbps?.takeIf{v->v>0}}
        return Summary(samples.size,selected.size,samples.count{it.association==Association.OTHER},samples.count{it.association==Association.DISCONNECTED},samples.count{it.association==Association.UNKNOWN},rssi.takeIf{it.isNotEmpty()}?.average(),rssi.minOrNull(),rssi.maxOrNull(),speeds.minOrNull(),speeds.maxOrNull())
    }
}
