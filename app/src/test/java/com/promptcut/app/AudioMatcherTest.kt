package com.promptcut.app

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class AudioMatcherTest {
    @Test fun findsEmbeddedClipPatternDespiteGainChange() {
        val hop = 0.02
        val song = FloatArray(9000) { i ->
            (0.12 + 0.025 * sin(i * 0.071) + 0.018 * sin(i * 0.019) +
                if (i in 3100..3600) 0.05 * abs(sin(i * 0.13)) else 0.0).toFloat()
        }
        val start = 3175
        val clip = FloatArray(900) { i -> song[start + i] * 0.43f + 0.002f }
        val match = AudioMatcher.find(song, clip, hop, 2.5)
        assertNotNull(match)
        assertTrue("offset was ${match!!.offsetSec}", abs(match.offsetSec - start * hop) <= 0.12)
        assertTrue("confidence was ${match.confidence}", match.confidence > 0.75)
    }

    @Test fun rejectsTooShortAndSilentClips() {
        assertTrue(AudioMatcher.find(FloatArray(500), FloatArray(50), 0.02) == null)
        assertTrue(AudioMatcher.find(FloatArray(500) { 0.1f }, FloatArray(200) { 0.1f }, 0.02) == null)
    }
}
