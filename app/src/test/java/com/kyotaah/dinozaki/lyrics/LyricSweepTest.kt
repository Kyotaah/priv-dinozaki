package com.kyotaah.dinozaki.lyrics

import com.kyotaah.dinozaki.core.LyricWord
import org.junit.Assert.*
import org.junit.Test

class LyricSweepTest {
    @Test fun `line sweep follows the complete source interval`() {
        assertEquals(0f, lyricSweepFraction(10_000, 10_000, 20_000), 0f)
        assertEquals(0.5f, lyricSweepFraction(15_000, 10_000, 20_000), 0.00001f)
        assertEquals(1f, lyricSweepFraction(20_000, 10_000, 20_000), 0f)
    }

    @Test fun `line position is clamped before and after its timestamps`() {
        assertEquals(0f, lyricSweepFraction(-1, 10_000, 20_000), 0f)
        assertEquals(1f, lyricSweepFraction(Long.MAX_VALUE, 10_000, 20_000), 0f)
    }

    @Test fun `unknown or duplicate end does not invent a timing interval`() {
        assertEquals(1f, lyricSweepFraction(12_000, 10_000, 0), 0f)
        assertEquals(1f, lyricSweepFraction(12_000, 10_000, 10_000), 0f)
    }

    @Test fun `small time steps change the line fraction continuously`() {
        val a = lyricSweepFraction(14_250, 10_000, 20_000)
        val b = lyricSweepFraction(14_270, 10_000, 20_000)
        assertTrue(b > a)
        assertTrue(b - a < 0.003f)
    }

    @Test fun `line fraction stays continuous and monotone to the next lyric`() {
        var previous = 0f
        for (position in 10_000L..20_000L step 5) {
            val current = lyricSweepFraction(position, 10_000, 20_000)
            assertTrue(current >= previous && current - previous < 0.001f)
            previous = current
        }
    }

    @Test fun `word sweep moves continuously inside native word durations`() {
        val words = listOf(
            LyricWord(1_000, "Hello ", 2_000),
            LyricWord(3_000, "world", 4_000),
        )
        assertEquals(0f, lyricWordHeadOffset(1_000, "Hello world", words, 1_000, 5_000), 0f)
        assertEquals(2.5f, lyricWordHeadOffset(1_500, "Hello world", words, 1_000, 5_000), 0.0001f)
        assertEquals(5f, lyricWordHeadOffset(2_000, "Hello world", words, 1_000, 5_000), 0f)
        assertEquals(8.5f, lyricWordHeadOffset(3_500, "Hello world", words, 1_000, 5_000), 0.0001f)
        assertEquals(11f, lyricWordHeadOffset(4_000, "Hello world", words, 1_000, 5_000), 0f)
    }

    @Test fun `word sweep glides through silence between words instead of jumping`() {
        val words = listOf(
            LyricWord(1_000, "Hello ", 2_000),
            LyricWord(3_000, "world", 4_000),
        )
        assertEquals(5.5f, lyricWordHeadOffset(2_500, "Hello world", words, 1_000, 5_000), 0.0001f)
        val before = lyricWordHeadOffset(2_490, "Hello world", words, 1_000, 5_000)
        val after = lyricWordHeadOffset(2_510, "Hello world", words, 1_000, 5_000)
        assertTrue(after > before)
        assertTrue(after - before < 0.1f)
    }

    @Test fun `word sweep infers missing word ends from the next source timestamp`() {
        val words = listOf(
            LyricWord(1_000, "Good "),
            LyricWord(2_000, "morning"),
        )
        // Mochy's 0.4 space weight shares a small part of the word interval with the separator.
        assertEquals(2.2f, lyricWordHeadOffset(1_500, "Good morning", words, 1_000, 3_000), 0.0001f)
        assertEquals(5f, lyricWordHeadOffset(2_000, "Good morning", words, 1_000, 3_000), 0f)
        val before = lyricWordHeadOffset(1_490, "Good morning", words, 1_000, 3_000)
        val after = lyricWordHeadOffset(1_510, "Good morning", words, 1_000, 3_000)
        assertTrue(after > before)
        assertTrue(after - before < 0.1f)
    }


    @Test fun `long silence gap advances at the same rate as its source timestamps`() {
        val words = listOf(
            LyricWord(1_000, "Hello ", 2_000),
            LyricWord(3_000, "world", 4_000),
        )
        assertEquals(5.25f, lyricWordHeadOffset(2_250, "Hello world", words, 1_000, 5_000), 0.0001f)
        assertEquals(5.75f, lyricWordHeadOffset(2_750, "Hello world", words, 1_000, 5_000), 0.0001f)
    }


    @Test fun `slightly out of order provider timestamps never rewind the word head`() {
        val words = listOf(
            LyricWord(1_000, "This ", 1_900),
            LyricWord(2_100, "is ", 2_400),
            // A small timestamp regression occasionally appears in fallback-provider data.
            LyricWord(2_050, "smooth", 3_000),
        )
        var previous = 0f
        for (position in 1_000L..3_000L step 5L) {
            val current = lyricWordHeadOffset(position, "This is smooth", words, 1_000L, 3_500L)
            assertTrue("head moved backwards at $position ms: $previous -> $current", current + 0.0001f >= previous)
            previous = current
        }
        assertEquals("This is smooth".length.toFloat(),
            lyricWordHeadOffset(3_000L, "This is smooth", words, 1_000L, 3_500L), 0.0001f)
    }

    @Test fun `overlapping word durations cannot make the cursor retreat`() {
        val words = listOf(
            LyricWord(1_000, "one ", 2_400),
            LyricWord(2_000, "two ", 2_900),
            LyricWord(2_700, "three", 3_600),
        )
        var previous = 0f
        for (position in 1_000L..3_600L step 5L) {
            val current = lyricWordHeadOffset(position, "one two three", words, 1_000L, 4_000L)
            assertTrue("head moved backwards at $position ms: $previous -> $current", current + 0.0001f >= previous)
            previous = current
        }
    }

    @Test fun `seek and wake jumps follow playback position without trailing animation`() {
        assertFalse(animateLyricSweep(12_000, 12_000, true))
        assertTrue(animateLyricSweep(12_000, 12_100, true))
        assertTrue(animateLyricSweep(12_000, 12_500, true))
        assertFalse(animateLyricSweep(12_000, 12_100, false))
        assertFalse(animateLyricSweep(12_000, 11_999, true))
        assertFalse(animateLyricSweep(12_000, 18_000, true))
    }

    @Test fun `large timestamp origin does not lose a small real interval`() {
        val start = Long.MAX_VALUE - 10_000
        assertEquals(0.5f, lyricSweepFraction(start + 5_000, start, Long.MAX_VALUE), 0.00001f)
    }

    @Test fun `provider whitespace is compacted without joining separate words`() {
        assertEquals("hello world", compactLyricSpacing("  hello     world  "))
        assertEquals("one two three", compactLyricSpacing("one\n\t two   three"))
        assertEquals("Dizem que", compactLyricSpacing("Dizem que"))
    }

    @Test fun `compacted display text keeps enhanced word clocks aligned`() {
        val words = listOf(LyricWord(1_000, "Hello   ", 2_000), LyricWord(3_000, "world", 4_000))
        val compacted = compactLyricSpacing("Hello   world")
        assertEquals("Hello world", compacted)
        assertEquals(2.5f, lyricWordHeadOffset(1_500, compacted, words, 1_000, 5_000), 0.0001f)
        assertEquals(compacted.length.toFloat(), lyricWordHeadOffset(4_000, compacted, words, 1_000, 5_000), 0f)
    }
}
