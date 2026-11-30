package com.pocketlab.android

internal enum class LocalAiStatus { READY, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE, NOT_INCLUDED }
internal interface LocalAiEngine : AutoCloseable {
    suspend fun status():LocalAiStatus
    suspend fun download(progress:(Long)->Unit)
    suspend fun generate(prompt:String):String
    suspend fun transcribeImage(bitmap:android.graphics.Bitmap):String
}
