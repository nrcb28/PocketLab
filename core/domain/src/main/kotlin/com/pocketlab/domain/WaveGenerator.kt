package com.pocketlab.domain

import kotlin.math.*

/** Bounded, band-limited educational audio. PCM amplitude is not acoustic SPL. */
enum class WaveShape { SINE, SQUARE, TRIANGLE }
object WaveGenerator {
    const val SAMPLE_RATE=48000
    const val AMPLITUDE=0.08
    fun samples(shape:WaveShape,frequencyHz:Int,seconds:Int):ShortArray{
        require(frequencyHz in 100..2000&&seconds in 1..5)
        val count=SAMPLE_RATE*seconds
        val harmonics=if(shape==WaveShape.SINE)listOf(1)else (1..minOf(15,10000/frequencyHz) step 2).toList()
        fun coefficient(n:Int)=when(shape){
            WaveShape.SINE->1.0
            WaveShape.SQUARE->1.0/n
            WaveShape.TRIANGLE->(if(n%4==1)1.0 else -1.0)/(n*n)
        }
        val weights=harmonics.map{coefficient(it)}
        val normalization=weights.sumOf{abs(it)}
        val cycle=DoubleArray(SAMPLE_RATE){i->
            val phase=2*PI*frequencyHz*i/SAMPLE_RATE
            harmonics.indices.sumOf{j->weights[j]*sin(harmonics[j]*phase)}/normalization
        }
        val fade=480
        return ShortArray(count){i->
            val envelope=minOf(1.0,i.toDouble()/fade,(count-1-i).toDouble()/fade)
            (cycle[i%SAMPLE_RATE]*AMPLITUDE*Short.MAX_VALUE*envelope).roundToInt().toShort()
        }
    }
}
data class ExperimentMarker(val timestampNs:Long,val label:String){
    init { require(timestampNs>=0&&label.isNotBlank()&&label.length<=80&&label.none{it.isISOControl()}) }
    companion object{const val MAX_COUNT=100}
}
