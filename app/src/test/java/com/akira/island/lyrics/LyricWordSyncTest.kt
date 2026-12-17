package com.akira.island.lyrics

import org.junit.Assert.*
import org.junit.Test

class LyricWordSyncTest {
    private val line = LyricTiming.parse("[offset:+500]\n[00:08.880]<00:08.880>Dizem <00:09.760>que").single()

    @Test fun wordClocksAreParsedWithTheLrcOffset() {
        assertEquals("Dizem que", line.text)
        assertEquals(listOf(8380L, 9260L), line.words.map { it.startMs })
        assertEquals(listOf(0, 6), line.words.map { it.charStart })
    }

    @Test fun lineWithoutWordClocksHasNoWords() {
        assertTrue(LyricTiming.parse("[00:01.00]hello").single().words.isEmpty())
    }

    @Test fun highlightFollowsWordsNotAStraightLine() {
        val w = line.words
        val end = 20_000L
        assertEquals(0f, lyricFraction(8_380, line.timeMs, end, line.text.length, w), 0f)
        // Second word has not started: first word is complete, nothing of the second is lit.
        val before = lyricFraction(9_259, line.timeMs, end, line.text.length, w)
        assertEquals(6f / 9f, before, 0.02f)
        assertEquals(6f / 9f, lyricFraction(9_260, line.timeMs, end, line.text.length, w), 0.001f)
        assertEquals(1f, lyricFraction(15_000, line.timeMs, end, line.text.length, w), 0f)
    }

    @Test fun fractionIsMonotone() {
        var prev = 0f
        for (p in 8_000L..14_000L step 10) {
            val f = lyricFraction(p, line.timeMs, 20_000, line.text.length, line.words)
            assertTrue(f >= prev - 1e-6f)
            prev = f
        }
    }

    @Test fun untaggedLineDoesNotCrawlAcrossALongGap() {
        // 20 s gap after a 10-char line: done well before the next line, not at 17 s.
        assertEquals(1f, lyricFraction(14_000, 10_000, 30_000, 10, emptyList()), 0f)
        assertTrue(lyricFraction(10_500, 10_000, 30_000, 10, emptyList()) in 0.01f..0.9f)
    }
}
