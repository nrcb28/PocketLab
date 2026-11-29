package com.pocketlab.android.engine

import android.annotation.SuppressLint
import android.media.*
import android.os.SystemClock
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.math.abs

object AudioEngine {
    /** One microphone for both instruments; 50% overlap, actual sample rate in each event. */
    @SuppressLint("MissingPermission")
    fun observe(instruments: Set<Instrument>, settings: AcquisitionSettings = AcquisitionSettings()): Flow<SensorSample> = flow {
        require(instruments.isNotEmpty() && instruments.all { it == Instrument.AUDIO_LEVEL || it == Instrument.AUDIO_SPECTRUM })
        val n = settings.fftSize
        val fft = if (Instrument.AUDIO_SPECTRUM in instruments) Dsp.FftPlan(n,settings.window) else null
        val pcm = DoubleArray(n)
        val hop = n / 2
        fun open(fs: Int): AudioRecord? {
            val min = AudioRecord.getMinBufferSize(fs, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (min <= 0) return null
            val r = AudioRecord(MediaRecorder.AudioSource.MIC, fs, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, n * 4))
            if (r.state != AudioRecord.STATE_INITIALIZED) { r.release(); return null }
            return r
        }
        val record = open(48000) ?: open(44100) ?: error("E006 Audio no disponible")
        val rate = record.sampleRate
        val stamp = AudioTimestamp()
        val timing = AudioTiming(rate,n)
        var lastRead = SystemClock.elapsedRealtimeNanos()
        var frames = 0L
        var sequence = 0L
        val buffer = ShortArray(n)
        try {
            record.startRecording()
            check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "E006 Audio no disponible" }
            var pos = 0
            while (currentCoroutineContext().isActive) {
                while (pos < n) {
                    currentCoroutineContext().ensureActive()
                    val count = record.read(buffer, pos, n - pos, AudioRecord.READ_NON_BLOCKING)
                    if (count < 0) error("E006 Lectura audio: " + count)
                    if (count == 0) {
                        check(SystemClock.elapsedRealtimeNanos()-lastRead<5_000_000_000L){"E006 Audio read timeout"}
                        delay(4); continue
                    }
                    lastRead=SystemClock.elapsedRealtimeNanos()
                    frames += count; pos += count
                }
                val now = SystemClock.elapsedRealtimeNanos()
                val hasTimestamp = record.getTimestamp(stamp, AudioTimestamp.TIMEBASE_BOOTTIME) == AudioRecord.SUCCESS
                val selected = timing.select(now,frames,stamp.framePosition.takeIf{hasTimestamp},stamp.nanoTime.takeIf{hasTimestamp})
                if(selected==null){sequence++;buffer.copyInto(buffer,0,hop,n);pos=hop;continue}
                val time=selected.timestampNs
                for (i in 0 until n) pcm[i] = buffer[i] / 32768.0
                val clipped = buffer.any { abs(it.toInt()) >= 32767 }
                if (Instrument.AUDIO_LEVEL in instruments)
                    emit(SensorSample(Instrument.AUDIO_LEVEL, time, listOf(Dsp.dbfs(pcm).toFloat()), SampleQuality.UNKNOWN, sequence, rate, clipped, selected.estimated))
                if (Instrument.AUDIO_SPECTRUM in instruments)
                    emit(SensorSample(Instrument.AUDIO_SPECTRUM, time, requireNotNull(fft).spectrum(pcm).map { it.toFloat() }, SampleQuality.UNKNOWN, sequence, rate, clipped, selected.estimated))
                sequence++
                buffer.copyInto(buffer, 0, hop, n)
                pos = hop
            }
        } finally {
            runCatching { record.stop() }; record.release()
        }
    }.flowOn(Dispatchers.IO)
}
