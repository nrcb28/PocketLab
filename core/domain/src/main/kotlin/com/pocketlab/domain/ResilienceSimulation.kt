package com.pocketlab.domain

import java.security.MessageDigest

/** Offline teaching scenario. No network targets, traffic, sockets or hardware operations. */
class ResilienceSimulation(val durationSeconds:Int,val scenario:Scenario=Scenario.OUTAGE,val recoverySeconds:Int=5){
    init { require(durationSeconds in 1..300&&recoverySeconds in 1..30) }
    enum class Scenario { OUTAGE, DEGRADED, DATA_FAULT }
    enum class Phase { BASELINE, CONGESTION, RECOVERY, COMPLETE }
    data class Snapshot(val phase:Phase,val elapsedSeconds:Int,val totalSeconds:Int,val serviceAvailable:Boolean,val fixtureIntact:Boolean?,val degraded:Boolean=false,val stoppedEarly:Boolean=false,val unavailableSeconds:Int=0,val degradedSeconds:Int=0)
    private val fixture="PocketLab local integrity fixture v1".toByteArray(Charsets.UTF_8)
    private val expected=digest(fixture)
    private var stoppedAt:Int?=null
    private var lastElapsed=0
    val totalSeconds:Int get()=(stoppedAt?: (5+durationSeconds))+recoverySeconds
    fun stopFault(elapsedSeconds:Int){
        val t=maxOf(lastElapsed,elapsedSeconds.coerceIn(0,totalSeconds))
        if(stoppedAt==null&&t<5+durationSeconds)stoppedAt=t
    }
    fun snapshot(elapsedSeconds:Int):Snapshot{
        val t=maxOf(lastElapsed,elapsedSeconds.coerceIn(0,totalSeconds)).coerceAtMost(totalSeconds)
        lastElapsed=t
        val end=stoppedAt?: (5+durationSeconds)
        val affected=(minOf(t,end)-5).coerceAtLeast(0)
        val phase=when{
            t<minOf(5,end)->Phase.BASELINE
            t<end->Phase.CONGESTION
            t<totalSeconds->Phase.RECOVERY
            else->Phase.COMPLETE
        }
        // Availability is a scripted synthetic state, not measured network behavior.
        val copy=fixture.copyOf()
        if(scenario==Scenario.DATA_FAULT&&affected>0)copy[0]=(copy[0].toInt() xor 1).toByte()
        return Snapshot(phase,t,totalSeconds,phase!=Phase.CONGESTION||scenario!=Scenario.OUTAGE,
            if(phase==Phase.COMPLETE)MessageDigest.isEqual(expected,digest(copy))else null,
            phase==Phase.CONGESTION&&scenario==Scenario.DEGRADED,stoppedAt!=null,if(scenario==Scenario.OUTAGE)affected else 0,if(scenario==Scenario.DEGRADED)affected else 0)
    }
    companion object{
        internal fun digest(bytes:ByteArray):ByteArray=MessageDigest.getInstance("SHA-256").digest(bytes)
    }
}
