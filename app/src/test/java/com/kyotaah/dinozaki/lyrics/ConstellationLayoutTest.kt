package com.kyotaah.dinozaki.lyrics

import com.kyotaah.dinozaki.core.LyricLine
import com.kyotaah.dinozaki.core.LyricWord
import org.junit.Assert.*
import org.junit.Test

class ConstellationLayoutTest {
    private val tagged = LyricLine(1_000, "Dizem que", listOf(LyricWord(1_000, "Dizem "), LyricWord(1_900, "que")))

    @Test fun usesRealWordClocks() {
        val stars = constellationStars(tagged, 8_000)
        assertEquals(listOf("Dizem", "que"), stars.map { it.text.trim() })
        assertEquals(listOf(1_000L, 1_900L), stars.map { it.timeMs })
    }

    @Test fun starsKnowHowLongTheirWordIsSung() {
        val line = LyricLine(1_000, "Dizem que", listOf(LyricWord(1_000, "Dizem ", 1_600), LyricWord(1_900, "que", 2_300)))
        assertEquals(listOf(1_600L, 2_300L), constellationStars(line, 8_000).map { it.endMs })
        val held = LyricLine(0, "ooh", listOf(LyricWord(0, "ooh", 9_000)))
        assertEquals(3_000L, constellationStars(held, 20_000).single().endMs) // a long hold is capped
        assertTrue(constellationStars(LyricLine(0, "one two three"), 9_000).all { it.endMs > it.timeMs })
    }

    @Test fun shapeIsAWaveNotAStraightLine() {
        val stars = constellationStars(LyricLine(5_000, "a b c d e f g h", emptyList()), 20_000)
        val ys = stars.map { it.y }
        assertTrue((ys.max() - ys.min()) > 0.15f)
    }

    @Test fun untaggedLineSpreadsWordsInOrder() {
        val stars = constellationStars(LyricLine(0, "one two three four"), 30_000)
        assertEquals(4, stars.size)
        assertTrue(stars.zipWithNext().all { (a, b) -> b.timeMs > a.timeMs && b.x > a.x })
        assertTrue(stars.last().timeMs < 9_000) // never crawls across the instrumental gap
    }

    @Test fun longLinesAreCappedAndStayInsideTheArea() {
        val text = (1..40).joinToString(" ") { "w$it" }
        val stars = constellationStars(LyricLine(0, text), 60_000)
        assertTrue(stars.size <= MAX_CONSTELLATION_STARS)
        assertTrue(stars.all { it.x in 0f..1f && it.y in 0f..1f })
    }

    @Test fun longWordsAreNotEllipsizedInConstellationData() {
        val word = "supercalifragilisticexpialidocious"
        val stars = constellationStars(LyricLine(0, word), 5_000)
        assertEquals(word, stars.single().text)
    }

    @Test fun layoutIsDeterministicAndBlankLinesAreEmpty() {
        assertEquals(constellationStars(tagged, 8_000), constellationStars(tagged, 8_000))
        assertTrue(constellationStars(LyricLine(0, "  "), 5_000).isEmpty())
    }

    @Test fun lineFadesAfterHoldOrNextLine() {
        assertEquals(1f, constellationAlpha(2_000, 1_900, 60_000), 0f)
        assertEquals(0f, constellationAlpha(1_900 + FLIGHT_MS + HOLD_MS + FADE_MS, 1_900, 60_000), 0f)
        assertEquals(0f, constellationAlpha(5_000 + FADE_MS, 1_900, 5_000), 0f)
    }

    @Test fun portraitOpensBelowTheIslandInsideSafeScreenBounds() {
        val a = constellationArea(1080f, 2400f, 540f, 60f, 3f)
        assertTrue(a.top > 60f)
        assertTrue(a.left >= 192f && a.left + a.width <= 888f)
        assertTrue(a.top >= 72f && a.top + a.height <= 2328f)
    }

    @Test fun portraitWithBottomOriginAndStatusBarOffsetsStaysOnScreen() {
        val a = constellationArea(1080f, 2400f, 540f, 2_450f, 3f)
        assertTrue(a.left >= 192f && a.left + a.width <= 888f)
        assertTrue(a.top >= 72f && a.top + a.height <= 2328f)
        assertTrue(a.originY in 72f..2328f)
    }

    @Test fun landscapeSideCameraOpensAwayFromTheEdge() {
        val left = constellationArea(2400f, 1080f, 40f, 540f, 3f)
        assertTrue(left.left > 40f && left.left + left.width <= 2400f)
        val right = constellationArea(2400f, 1080f, 2360f, 540f, 3f)
        assertTrue(right.left + right.width < 2360f && right.left >= 0f)
    }

    @Test fun landscapeTopStaysShortAndHiddenIslandFallsBackToTopCentre() {
        val top = constellationArea(2400f, 1080f, 1200f, 50f, 3f)
        assertTrue(top.top > 50f && top.height < 1080f * 0.5f)
        val hidden = constellationArea(1080f, 2400f, null, null, 3f)
        assertEquals(540f, hidden.originX, 0f)
    }
}
