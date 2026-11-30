package com.pocketlab.android
internal fun createLocalAiEngine():LocalAiEngine=object:LocalAiEngine{
    override suspend fun status()=LocalAiStatus.NOT_INCLUDED
    override suspend fun download(progress:(Long)->Unit){error("Local AI not included")}
    override suspend fun generate(prompt:String):String=error("Local AI not included")
    override suspend fun transcribeImage(bitmap:android.graphics.Bitmap):String=error("Local AI not included")
    override fun close(){}
}
