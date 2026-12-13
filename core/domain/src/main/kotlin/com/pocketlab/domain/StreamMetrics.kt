package com.pocketlab.domain

import kotlin.math.*

/** Segment boundaries do not count as lost samples. Timestamp gaps are preserved. */
class StreamMetrics {
    private var previous: Long? = null
    private var segmentFirst: Long? = null
    private var segmentLast: Long? = null
    private var segmentCount = 0L
    private var mean = 0.0
    private var m2 = 0.0
    private var scale = 0.0
    private var scaledSquares = 0.0
    private var low = Double.POSITIVE_INFINITY
    private var high = Double.NEGATIVE_INFINITY
    private var numericCount = 0L
    var count = 0L
        private set
    var dropped = 0L
        private set
    fun newSegment() {
        previous = null
        segmentFirst = null
        segmentLast = null
        segmentCount = 0
    }
    fun accept(sequence: Long, timestampNs: Long, value: Double?) {
        val prior = previous
        if (prior == null && sequence >= 0) dropped += sequence
        else if (prior != null && sequence > prior + 1) dropped += sequence - prior - 1
        previous = sequence
        if (segmentFirst == null) segmentFirst = timestampNs
        segmentLast = timestampNs
        segmentCount++
        count++
        if (value == null || !value.isFinite()) return
        numericCount++
        val delta = value - mean
        mean += delta / numericCount
        m2 += delta * (value - mean)
        // Accumulate relative to the largest magnitude to avoid squaring extreme inputs.
        val magnitude = abs(value)
        if (magnitude > scale) {
            val ratio = scale / magnitude
            scaledSquares = 1.0 + scaledSquares * ratio * ratio
            scale = magnitude
        } else if (scale > 0.0) {
            val ratio = magnitude / scale
            scaledSquares += ratio * ratio
        }
        low = min(low, value); high = max(high, value)
    }
    fun rate(): Double? {
        val duration = (segmentLast ?: return null) - (segmentFirst ?: return null)
        return if (segmentCount > 1 && duration > 0) (segmentCount - 1) * 1e9 / duration else null
    }
    fun statistics(): SignalStatistics? = if (numericCount == 0L) null else
        SignalStatistics(low, high, mean, scale * sqrt(scaledSquares / numericCount), sqrt(max(0.0, m2 / numericCount)), numericCount)
}
