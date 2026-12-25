package com.promptcut.app

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sin

class AudioFingerprintMatcherTest {
    @Test fun findsEmbeddedPattern() {
        val hop = 0.1
        val ref = FloatArray(900) { i -> (0.5 + 0.25 * sin(i * 0.071) + 0.18 * sin(i * 0.19)).toFloat() }
        val clip = ref.copyOfRange(317, 517)
        val match = AudioFingerprintMatcher.find(ref, clip, hop)
        assertNotNull(match)
        assertEquals(31.7, match!!.offsetSec, 0.2)
        assertTrue(match.correlation > 0.95)
    }

    @Test fun rejectsFlatAudio() {
        assertNull(AudioFingerprintMatcher.find(FloatArray(500) { 0.2f }, FloatArray(100) { 0.2f }, 0.1))
    }
}
