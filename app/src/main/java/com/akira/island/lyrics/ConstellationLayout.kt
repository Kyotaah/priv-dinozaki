package com.akira.island.lyrics

import com.akira.island.core.LyricLine
import java.util.Random

/** One sung word as a star. [x] and [y] are 0..1 inside the constellation area. */
internal data class Star(val text: String, val timeMs: Long, val x: Float, val y: Float)

internal const val MAX_CONSTELLATION_STARS = 14
private const val MIN_WORD_GAP_MS = 140L
private const val MAX_LABEL_CHARS = 14

/**
 * Turns a lyric line into stars at the real word clocks. Lines without word clocks spread their
 * words over an estimated sing time, so it still follows the song without inventing exact timings.
 * Layout is deterministic per line and runs left to right, so the connecting polyline never doubles back.
 */
internal fun constellationStars(line: LyricLine, endMs: Long): List<Star> {
    val timed: List<Pair<String, Long>> = line.words
        .mapNotNull { w -> w.text.trim().takeIf { it.isNotEmpty() }?.let { it to w.timeMs } }
        .ifEmpty {
            val tokens = line.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return emptyList()
            val span = (lyricLineSweepEnd(line.timeMs, endMs, line.text.length) - line.timeMs)
                .coerceAtLeast(tokens.size * MIN_WORD_GAP_MS)
            tokens.mapIndexed { i, t -> t to line.timeMs + span * i / tokens.size }
        }
    if (timed.isEmpty()) return emptyList()

    val groups = if (timed.size <= MAX_CONSTELLATION_STARS) timed.map { listOf(it) }
    else timed.chunked((timed.size + MAX_CONSTELLATION_STARS - 1) / MAX_CONSTELLATION_STARS)
    val merged = groups.map { g -> g.joinToString(" ") { it.first } to g.first().second }

    // Keep times non-decreasing even if a provider returns out-of-order words.
    var last = Long.MIN_VALUE
    val times = merged.map { (_, t) -> maxOf(t, last).also { last = it } }

    val random = Random(line.text.hashCode().toLong() * 31 + line.timeMs)
    val n = merged.size
    var y = 0.5f
    return merged.mapIndexed { i, (text, _) ->
        y = 0.5f * y + 0.5f * (0.12f + 0.76f * random.nextFloat())
        val x = 0.07f + 0.86f * (i + 0.5f) / n + (random.nextFloat() - 0.5f) * 0.3f / n
        Star(shorten(text), times[i], x.coerceIn(0.04f, 0.96f), y)
    }
}

private fun shorten(text: String): String =
    if (text.length <= MAX_LABEL_CHARS) text else text.take(MAX_LABEL_CHARS - 1) + "…"

/** 1 while the line is shown, then fades to 0 over [FADE_MS] after the hold or the next line, whichever is first. */
internal fun constellationAlpha(positionMs: Long, lastStarMs: Long, nextLineMs: Long): Float {
    val fadeStart = minOf(nextLineMs, lastStarMs + FLIGHT_MS + HOLD_MS)
    return (1f - (positionMs - fadeStart).toFloat() / FADE_MS).coerceIn(0f, 1f)
}

internal const val FLIGHT_MS = 700L
internal const val HOLD_MS = 2_200L
internal const val FADE_MS = 900L
