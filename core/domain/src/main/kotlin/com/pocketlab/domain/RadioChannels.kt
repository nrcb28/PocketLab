package com.pocketlab.domain

/** IEEE channel numbering for commonly reported Wi-Fi center frequencies. */
object RadioChannels {
    fun channel(mhz:Int):Int?=when{
        mhz==2484->14
        mhz in 2412..2472&&(mhz-2407)%5==0->(mhz-2407)/5
        mhz in 4910..4980&&(mhz-4000)%5==0->(mhz-4000)/5
        mhz in 5005..5895&&(mhz-5000)%5==0->(mhz-5000)/5
        mhz==5935->2
        mhz in 5955..7115&&(mhz-5950)%5==0->(mhz-5950)/5
        else->null
    }
}
