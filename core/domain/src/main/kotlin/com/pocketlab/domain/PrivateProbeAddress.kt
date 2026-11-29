package com.pocketlab.domain
/** Canonical private IPv4 literals only. */
object PrivateProbeAddress {
    fun valid(value:String):Boolean {
        val parts=value.split('.')
        if(parts.size!=4||parts.any{it.length !in 1..3||it.any{c->c !in '0'..'9'}||(it.length>1&&it.startsWith('0'))})return false
        val n=parts.map{it.toIntOrNull()?:return false}
        if(n.any{it !in 0..255}||n[3]==0||n[3]==255)return false
        return n[0]==10||(n[0]==172&&n[1] in 16..31)||(n[0]==192&&n[1]==168)
    }
}
