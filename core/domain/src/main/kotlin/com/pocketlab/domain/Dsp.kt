package com.pocketlab.domain

import kotlin.math.*

object Dsp {
    fun magnitude(values: List<Float>): Float = sqrt(values.sumOf { it.toDouble() * it }.toFloat())
    fun altitude(pressure: Double, reference: Double = 1013.25): Double {
        require(pressure > 0 && reference > 0 && pressure.isFinite() && reference.isFinite())
        return 44330.0 * (1.0 - (pressure / reference).pow(0.1903))
    }
    fun statistics(values: Iterable<Double>): SignalStatistics? {
        var count = 0L; var mean = 0.0; var m2 = 0.0; var squares = 0.0
        var lo = Double.POSITIVE_INFINITY; var hi = Double.NEGATIVE_INFINITY
        for (x in values) {
            if (!x.isFinite()) continue
            count++; val delta = x - mean; mean += delta / count; m2 += delta * (x - mean)
            squares += x * x; lo = min(lo, x); hi = max(hi, x)
        }
        return if (count == 0L) null else SignalStatistics(lo, hi, mean, sqrt(squares / count), sqrt(max(0.0, m2 / count)), count)
    }
    fun dbfs(samples: DoubleArray): Double {
        require(samples.isNotEmpty() && samples.all { it.isFinite() })
        return 20 * log10(sqrt(samples.sumOf { it * it } / samples.size).coerceAtLeast(1e-12))
    }
    fun dominantFrequency(spectrum: List<Float>, sampleRate: Int): Double? {
        if (sampleRate <= 0 || spectrum.size < 3) return null
        val peak = (1 until spectrum.size).filter { spectrum[it].isFinite() }.maxByOrNull { spectrum[it] } ?: return null
        if (spectrum[peak] <= -239f) return null
        return peak.toDouble() * sampleRate / (2 * (spectrum.size - 1))
    }
    enum class Window { HANN, HAMMING, RECTANGULAR }
    fun spectrum(samples: DoubleArray, window: Window = Window.HANN): DoubleArray {
        val n = samples.size
        require(n >= 4 && (n and (n - 1)) == 0 && samples.all { it.isFinite() })
        val re = DoubleArray(n); val im = DoubleArray(n)
        var j = 0; var gain = 0.0
        for (i in 0 until n) {
            val a = 2 * PI * i / (n - 1)
            val w = when(window) { Window.HANN -> 0.5 - 0.5*cos(a); Window.HAMMING -> 0.54 - 0.46*cos(a); Window.RECTANGULAR -> 1.0 }
            gain += w; re[j] = samples[i] * w
            var bit = n shr 1
            while (bit > 0 && (j and bit) != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
        }
        var len = 2
        while (len <= n) {
            for (base in 0 until n step len) for (k in 0 until len/2) {
                val angle = -2 * PI * k / len; val c = cos(angle); val s = sin(angle)
                val u = base+k; val v = u+len/2
                val tr = re[v]*c-im[v]*s; val ti = re[v]*s+im[v]*c
                re[v]=re[u]-tr; im[v]=im[u]-ti; re[u]+=tr; im[u]+=ti
            }
            len *= 2
        }
        return DoubleArray(n/2+1) { k ->
            val amplitude = hypot(re[k], im[k]) * (if(k==0 || k==n/2) 1 else 2) / gain.coerceAtLeast(1e-12)
            20 * log10(amplitude.coerceAtLeast(1e-12))
        }
    }
}
