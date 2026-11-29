package com.pocketlab.android.engine

import android.annotation.SuppressLint
import android.media.*
import android.os.SystemClock
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

object AudioEngine {
    @SuppressLint("MissingPermission")
    fun observe(instrument: Instrument): Flow<SensorSample> = flow {
        val n=1024
        var rate=48000
        fun open(fs:Int):AudioRecord? {
            val min=AudioRecord.getMinBufferSize(fs,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
            if(min<=0)return null
            val r=AudioRecord(MediaRecorder.AudioSource.MIC,fs,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(min,n*4))
            if(r.state!=AudioRecord.STATE_INITIALIZED){r.release();return null}
            return r
        }
        val record=open(rate) ?: run {rate=44100;open(rate)} ?: error("E006 Audio no disponible")
        try {
            record.startRecording()
            check(record.recordingState==AudioRecord.RECORDSTATE_RECORDING) {"E006 Audio no disponible"}
            val buffer=ShortArray(n); var sequence=0L
            while(currentCoroutineContext().isActive){
                var pos=0
                while(pos<n){
                    currentCoroutineContext().ensureActive()
                    val count=record.read(buffer,pos,n-pos,AudioRecord.READ_BLOCKING)
                    if(count<=0)error("E006 Lectura audio: "+count)
                    pos+=count
                }
                val time=SystemClock.elapsedRealtimeNanos()
                val pcm=DoubleArray(n){buffer[it]/32768.0}
                val values=if(instrument==Instrument.AUDIO_LEVEL) listOf(Dsp.dbfs(pcm).toFloat()) else Dsp.spectrum(pcm).map{it.toFloat()}
                emit(SensorSample(instrument,time,values,SampleQuality.UNKNOWN,sequence++))
            }
        } finally {
            runCatching {record.stop()};record.release()
        }
    }.flowOn(Dispatchers.IO)
}
