package com.pocketlab.domain

import java.security.MessageDigest

/** Offline teaching scenario. No network targets, traffic, sockets or hardware operations. */
class ResilienceSimulation(val durationSeconds:Int){
    init { require(durationSeconds in 1..300) }
    enum class Phase { BASELINE, CONGESTION, RECOVERY, COMPLETE }
    data class Snapshot(val phase:Phase,val elapsedSeconds:Int,val totalSeconds:Int,val serviceAvailable:Boolean,val fixtureIntact:Boolean?)
    private val fixture="PocketLab local integrity fixture v1".toByteArray(Charsets.UTF_8)
    private val expected=digest(fixture)
    val totalSeconds=durationSeconds+10
    fun snapshot(elapsedSeconds:Int):Snapshot{
        val t=elapsedSeconds.coerceIn(0,totalSeconds)
        val phase=when{
            t<5->Phase.BASELINE
            t<5+durationSeconds->Phase.CONGESTION
            t<totalSeconds->Phase.RECOVERY
            else->Phase.COMPLETE
        }
        // Availability is a scripted synthetic state, not measured network behavior.
        return Snapshot(phase,t,totalSeconds,phase!=Phase.CONGESTION,
            if(phase==Phase.COMPLETE)MessageDigest.isEqual(expected,digest(fixture))else null)
    }
    companion object{
        internal fun digest(bytes:ByteArray):ByteArray=MessageDigest.getInstance("SHA-256").digest(bytes)
    }
}
