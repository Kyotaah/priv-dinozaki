package com.kyotaah.dinozaki.lyrics

import org.junit.Assert.*
import org.junit.Test

class EnhancedLrcRegressionTest {
    @Test fun enhancedLyricsKeepLineAndWordClocksWithTheSameOffset() {
        val line = LyricTiming.parse("[offset:+500]\n[00:08.880]<00:08.880>Dizem <00:09.760>que").single()
        assertEquals(8380L, line.timeMs)
        assertEquals("Dizem que", line.text)
        assertEquals(listOf("Dizem ", "que"), line.words.map { it.text })
        assertEquals(listOf(8380L, 9260L), line.words.map { it.timeMs })
    }

    @Test fun wordFragmentsKeepTheirOriginalTextBoundariesAndTimestamps() {
        val line = LyricTiming.parse("[00:01.000]<00:01.000>hel<00:01.500>lo <00:02.000>world").single()
        assertEquals("hello world", line.text)
        assertEquals(listOf("hel", "lo ", "world"), line.words.map { it.text })
        assertEquals(listOf(1000L, 1500L, 2000L), line.words.map { it.timeMs })
    }

    @Test fun lineOnlyLrcDoesNotInventWordTimes() {
        val line = LyricTiming.parse("[00:08.880]Dizem que").single()
        assertEquals("Dizem que", line.text)
        assertTrue(line.words.isEmpty())
    }

    @Test fun plainLyricsRemoveMetadataWithoutClaimingWordSynchronization() {
        val line = LyricTiming.plain("<00:08.880>Dizem <00:09.760>que").single()
        assertEquals(0L, line.timeMs)
        assertEquals("Dizem que", line.text)
        assertTrue(line.words.isEmpty())
    }
}
