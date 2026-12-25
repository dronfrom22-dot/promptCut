package com.promptcut.app

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Finds where a clip's audio envelope occurs inside a complete song.
 *
 * The input is a low-rate RMS envelope, not decoded PCM. Log compression and
 * first-difference whitening reduce sensitivity to recording gain and steady
 * background music. This is a lightweight first-pass matcher; callers must
 * expose confidence and must not silently accept weak matches.
 */
object AudioMatcher {
    data class Match(
        val offsetSec: Double,
        val confidence: Double,
        val matchedDurationSec: Double,
    )

    /**
     * @param reference complete song RMS envelope
     * @param query clip RMS envelope
     * @param hopSec seconds represented by one envelope value
     * @param minDurationSec ignore very short clips, which are ambiguous
     */
    fun find(
        reference: FloatArray,
        query: FloatArray,
        hopSec: Double = 0.02,
        minDurationSec: Double = 2.5,
    ): Match? {
        if (hopSec <= 0.0 || reference.size < 3 || query.size < 3) return null
        val n = minOf(query.size, reference.size)
        if (n * hopSec < minDurationSec || reference.size < n) return null

        val ref = whiten(reference)
        val q = whiten(query.copyOf(n))
        val qNorm = norm(q)
        if (qNorm < 1e-6) return null

        // Coarse scan first, then refine around the best offset at one-envelope-step resolution.
        val coarseStep = maxOf(1, (0.10 / hopSec).toInt())
        var bestAt = -1
        var best = -1.0
        var at = 0
        while (at + n <= ref.size) {
            val score = correlation(ref, q, at, qNorm)
            if (score > best) { best = score; bestAt = at }
            at += coarseStep
        }
        if (bestAt < 0) return null

        val from = (bestAt - coarseStep).coerceAtLeast(0)
        val to = (bestAt + coarseStep).coerceAtMost(ref.size - n)
        for (i in from..to) {
            val score = correlation(ref, q, i, qNorm)
            if (score > best) { best = score; bestAt = i }
        }
        if (best < 0.30) return null
        return Match(bestAt * hopSec, best.coerceIn(0.0, 1.0), n * hopSec)
    }

    private fun whiten(input: FloatArray): DoubleArray {
        val logged = DoubleArray(input.size) { ln(1.0 + input[it].coerceAtLeast(0f) * 100.0) }
        if (logged.size < 2) return DoubleArray(0)
        val delta = DoubleArray(logged.size - 1) { i -> logged[i + 1] - logged[i] }
        val mean = delta.average()
        val variance = delta.sumOf { (it - mean) * (it - mean) } / delta.size
        val sd = sqrt(variance).coerceAtLeast(1e-5)
        return DoubleArray(delta.size) { i -> ((delta[i] - mean) / sd).coerceIn(-4.0, 4.0) }
    }

    private fun norm(a: DoubleArray): Double = sqrt(a.sumOf { it * it })

    private fun correlation(ref: DoubleArray, query: DoubleArray, offset: Int, queryNorm: Double): Double {
        var dot = 0.0
        var refEnergy = 0.0
        for (i in query.indices) {
            val v = ref[offset + i]
            dot += v * query[i]
            refEnergy += v * v
        }
        if (refEnergy < 1e-8) return -1.0
        return dot / (sqrt(refEnergy) * queryNorm)
    }
}
