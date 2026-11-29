package com.pocketlab.domain
/** Pinhole approximation: same object size, focal length, image size and perpendicular target. */
object OpticalDistance {
    fun estimate(referenceDistance:Double,referenceWidthPixels:Double,targetWidthPixels:Double):Double{
        require(listOf(referenceDistance,referenceWidthPixels,targetWidthPixels).all{it.isFinite()&&it>0})
        val result=referenceDistance*(referenceWidthPixels/targetWidthPixels)
        require(result.isFinite()&&result>0)
        return result
    }
}
