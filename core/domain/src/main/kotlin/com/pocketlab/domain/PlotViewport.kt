package com.pocketlab.domain
import kotlin.math.*

/** Fractional viewport restricted to the sampled domain. No extrapolation. */
data class PlotViewport(val left:Double=0.0,val width:Double=1.0){
    init{require(left.isFinite()&&width.isFinite()&&width in 0.05..1.0&&left>=0&&left<=1-width)}
    fun transform(zoom:Double,pan:Double,anchor:Double=0.5):PlotViewport{
        require(zoom.isFinite()&&zoom>0&&pan.isFinite()&&anchor in 0.0..1.0)
        val next=(width/zoom).coerceIn(0.05,1.0)
        val start=(left+(width-next)*anchor-pan*next).coerceIn(0.0,1-next)
        return PlotViewport(start,next)
    }
}
