package com.kyotaah.dinozaki.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MochyLyricsProviderParsingTest {
    @Test
    fun neteaseYrcKeepsNativeWordClocks() {
        val line = LyricsRepo.parseNeteaseYrc(
            "[1000,2000](1000,400,0)Hello (1400,600,0)world"
        ).single()

        assertEquals(1000L, line.timeMs)
        assertEquals("Hello world", line.text)
        assertEquals(listOf("Hello ", "world"), line.words.map { it.text })
        assertEquals(listOf(1000L, 1400L), line.words.map { it.timeMs })
        assertEquals(listOf(1400L, 2000L), line.words.map { it.endTimeMs })
    }

    @Test
    fun providerRegistryContainsAllFourteenMochySources() {
        assertEquals(14, MochyLyricsProviders.providerNames.size)
        assertTrue(MochyLyricsProviders.providerNames.contains("LRCLIB"))
        assertTrue(MochyLyricsProviders.providerNames.contains("YouTubeMusic"))
        assertTrue(MochyLyricsProviders.providerNames.contains("YouTubeCaptions"))
    }

    @Test
    fun yrcWithoutWordFragmentsDoesNotInventWordClocks() {
        assertTrue(LyricsRepo.parseNeteaseYrc("[1000,2000]A lyric line").isEmpty())
    }
}
