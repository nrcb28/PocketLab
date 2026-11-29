package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class PrivateProbeAddressTest{
    @Test fun privateOnly(){
        listOf("10.0.0.2","172.16.0.1","172.31.0.2","192.168.1.50").forEach{assertTrue(it,PrivateProbeAddress.valid(it))}
        listOf("8.8.8.8","127.0.0.1","169.254.1.1","172.32.0.1","192.168.1.255","192.168.1.0","192.168.01.2","10.0.0.256","10.0.0.1:443","https://10.0.0.1","example.com","::1","10.0.0.1/path").forEach{assertFalse(it,PrivateProbeAddress.valid(it))}
    }
}
