package com.akira.island.lyrics

import org.junit.Assert.*
import org.junit.Test

class LyricSweepTest {
    @Test fun `wave follows real line interval and keeps the earlier completion envelope`() {
        assertEquals(0f, lyricSweepFraction(10_000, 10_000, 20_000), 0f)
        assertEquals(0.5f, lyricSweepFraction(14_250, 10_000, 20_000), 0.00001f)
        assertEquals(1f, lyricSweepFraction(18_500, 10_000, 20_000), 0f)
    }

    @Test fun `position is clamped before and after a line`() {
        assertEquals(0f, lyricSweepFraction(-1, 10_000, 20_000), 0f)
        assertEquals(1f, lyricSweepFraction(Long.MAX_VALUE, 10_000, 20_000), 0f)
    }

    @Test fun `unknown or duplicate end does not invent a four second timing`() {
        assertEquals(1f, lyricSweepFraction(12_000, 10_000, 0), 0f)
        assertEquals(1f, lyricSweepFraction(12_000, 10_000, 10_000), 0f)
    }

    @Test fun `small time steps change the fraction without character quantization`() {
        val a = lyricSweepFraction(14_250, 10_000, 20_000)
        val b = lyricSweepFraction(14_270, 10_000, 20_000)
        assertTrue(b > a)
        assertTrue(b - a < 0.003f)
    }

    @Test fun `fraction stays continuous and monotone over the line`() {
        var previous = 0f
        for (position in 10_000L..18_500L step 5) {
            val current = lyricSweepFraction(position, 10_000, 20_000)
            assertTrue(current >= previous && current - previous < 0.001f)
            previous = current
        }
    }

    @Test fun `word sweep follows supplied word intervals and text positions`() {
        val words = listOf(
            com.akira.island.core.LyricWord("Hello", 1_000, 1_500),
            com.akira.island.core.LyricWord("there", 1_500, 2_500),
        )
        assertEquals(0f, lyricWordSweepOffset("Hello there", words, 1_000)!!, 0f)
        assertEquals(2.5f, lyricWordSweepOffset("Hello there", words, 1_250)!!, 0.0001f)
        assertEquals(6f, lyricWordSweepOffset("Hello there", words, 1_500)!!, 0.0001f)
        assertEquals(8.5f, lyricWordSweepOffset("Hello there", words, 2_000)!!, 0.0001f)
        assertEquals(11f, lyricWordSweepOffset("Hello there", words, 2_500)!!, 0.0001f)
    }

    @Test fun `incomplete or out of order word lists fall back instead of partially highlighting`() {
        val incomplete = listOf(
            com.akira.island.core.LyricWord("hello", 0, 500),
            com.akira.island.core.LyricWord("missing", 500, 1_000),
        )
        assertNull(lyricWordSweepOffset("hello world", incomplete, 250, 1_000))

        val reversed = listOf(
            com.akira.island.core.LyricWord("hello", 500, 1_000),
            com.akira.island.core.LyricWord("world", 100, 400),
        )
        assertNull(lyricWordSweepOffset("hello world", reversed, 600, 1_500))
    }

    @Test fun `word sweep eases across real pauses without fabricating word durations`() {
        val words = listOf(
            com.akira.island.core.LyricWord("one", 0, 1_000),
            com.akira.island.core.LyricWord("two", 2_000, 3_000),
        )
        assertEquals(3f, lyricWordSweepOffset("one two", words, 1_000)!!, 0.0001f)
        assertEquals(3.5f, lyricWordSweepOffset("one two", words, 1_500)!!, 0.0001f)
        assertNull(lyricWordSweepOffset("different text", words, 1_500))
    }

    @Test fun `ordinary playing updates interpolate`() {
        assertFalse(animateLyricSweep(12_000, 12_000, true))
        assertTrue(animateLyricSweep(12_000, 12_100, true))
        assertTrue(animateLyricSweep(12_000, 12_500, true))
    }

    @Test fun `pause reverse seek and large wake jump snap to the player`() {
        assertFalse(animateLyricSweep(12_000, 12_100, false))
        assertFalse(animateLyricSweep(12_000, 11_999, true))
        assertFalse(animateLyricSweep(12_000, 18_000, true))
    }

    @Test fun `large timestamp origin does not lose a small real interval`() {
        val start = Long.MAX_VALUE - 10_000
        assertEquals(0.5f, lyricSweepFraction(start + 4_250, start, Long.MAX_VALUE), 0.00001f)
    }
}
