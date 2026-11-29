package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class RadioChannelsTest{
    @Test fun frequencyMapping(){
        assertEquals(1,RadioChannels.channel(2412)!!)
        assertEquals(14,RadioChannels.channel(2484)!!)
        assertEquals(36,RadioChannels.channel(5180)!!)
        assertEquals(149,RadioChannels.channel(5745)!!)
        assertEquals(1,RadioChannels.channel(5955)!!)
        assertEquals(233,RadioChannels.channel(7115)!!)
        assertNull(RadioChannels.channel(2413))
        assertNull(RadioChannels.channel(0))
    }
}
