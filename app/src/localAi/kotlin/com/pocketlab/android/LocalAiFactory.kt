package com.pocketlab.android

import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import kotlinx.coroutines.flow.collect

internal fun createLocalAiEngine():LocalAiEngine=object:LocalAiEngine{
    private val model=Generation.getClient()
    override suspend fun status()=when(model.checkStatus()){
        FeatureStatus.AVAILABLE->LocalAiStatus.READY
        FeatureStatus.DOWNLOADABLE->LocalAiStatus.DOWNLOADABLE
        FeatureStatus.DOWNLOADING->LocalAiStatus.DOWNLOADING
        else->LocalAiStatus.UNAVAILABLE
    }
    override suspend fun download(progress:(Long)->Unit){
        model.download().collect{state->
            when(state){
                is DownloadStatus.DownloadProgress->progress(state.totalBytesDownloaded)
                is DownloadStatus.DownloadFailed->throw IllegalStateException("Local model download failed")
                else->Unit
            }
        }
    }
    override suspend fun generate(prompt:String):String{
        check(status()==LocalAiStatus.READY)
        return model.generateContent(prompt).candidates.firstOrNull()?.text.orEmpty().trim().take(5000)
    }
    override fun close(){model.close()}
}
