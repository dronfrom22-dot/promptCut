package com.promptcut.app

import kotlin.math.sqrt

/** Approximate location search for a clip's audio envelope inside a reference song. */
data class AudioMatch(
    val offsetSec: Double,
    val correlation: Double,
    val margin: Double,
    val reliable: Boolean,
)

object AudioFingerprintMatcher {
    /**
     * Compares short-time loudness patterns. This is a coarse first-pass matcher, not
     * a spectral fingerprint: voice, compression and repeated choruses can reduce certainty.
     * Inputs must use the same hop duration.
     */
    fun find(reference: FloatArray, sample: FloatArray, hopSec: Double): AudioMatch? {
        if (hopSec <= 0.0 || sample.size < 60 || reference.size < sample.size) return null
        val query = normalize(sample) ?: return null
        if (normalize(reference) == null) return null

        val scores = ArrayList<Pair<Int, Double>>()
        val stride = (0.10 / hopSec).toInt().coerceAtLeast(1)
        var i = 0
        while (i + query.size <= reference.size) {
            var mean = 0.0
            for (j in query.indices) mean += reference[i + j]
            mean /= query.size
            var dot = 0.0
            var energy = 0.0
            for (j in query.indices) {
                val centered = reference[i + j] - mean
                dot += centered * query[j]
                energy += centered * centered
            }
            val score = if (energy < 1e-8) -1.0 else dot / sqrt(energy * query.size)
            scores += i to score.coerceIn(-1.0, 1.0)
            i += stride
        }
        if (scores.isEmpty()) return null
        val best = scores.maxByOrNull { it.second } ?: return null
        val exclusion = (maxOf(2.0, sample.size * hopSec * 0.25) / hopSec).toInt()
        val second = scores.asSequence().filter { kotlin.math.abs(it.first - best.first) > exclusion }
            .maxOfOrNull { it.second } ?: -1.0
        val margin = (best.second - second).coerceAtLeast(0.0)
        return AudioMatch(
            offsetSec = best.first * hopSec,
            correlation = best.second.coerceIn(-1.0, 1.0),
            margin = margin,
            reliable = best.second >= 0.72 && margin >= 0.035,
        )
    }

    private fun normalize(values: FloatArray): DoubleArray? {
        val mean = values.average()
        var energy = 0.0
        val out = DoubleArray(values.size) { i ->
            val v = values[i] - mean
            energy += v * v
            v
        }
        if (energy < 1e-8) return null
        val scale = sqrt(energy / values.size)
        for (i in out.indices) out[i] /= scale
        return out
    }
}
