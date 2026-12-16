package com.akira.island.lyrics

import com.akira.island.core.LyricWord
import kotlin.math.floor

/** The line highlight consumes the full interval between the source line timestamps. */
internal fun lyricSweepFraction(positionMs: Long, startMs: Long, endMs: Long): Float {
    if (endMs <= startMs) return 1f
    if (positionMs <= startMs) return 0f
    if (positionMs >= endMs) return 1f
    return ((positionMs - startMs).toDouble() / (endMs - startMs).toDouble())
        .toFloat().coerceIn(0f, 1f)
}

/**
 * Continuous text offset for word-synchronised lyrics.
 *
 * The head advances through each word from its real start to end time. If a provider
 * leaves a gap between words, the head glides through the intervening whitespace rather
 * than waiting at the previous word and jumping when the next one begins.
 */
internal fun lyricWordHeadOffset(
    positionMs: Long,
    text: String,
    words: List<LyricWord>,
    lineStartMs: Long,
    lineEndMs: Long,
): Float {
    if (text.isEmpty() || words.isEmpty()) return 0f

    data class Range(
        val start: Int,
        val end: Int,
        val startMs: Long,
        val endMs: Long,
    )

    val ranges = ArrayList<Range>(words.size)
    var searchFrom = 0
    words.forEachIndexed { index, word ->
        val token = word.text.trim()
        if (token.isEmpty()) return@forEachIndexed
        val at = text.indexOf(token, searchFrom)
        if (at < 0) return@forEachIndexed
        val after = at + token.length
        searchFrom = after

        val nextStart = words.getOrNull(index + 1)?.timeMs
        val nativeEnd = word.endTimeMs.takeIf { it > word.timeMs }
        val inferredEnd = nextStart?.takeIf { it > word.timeMs }
            ?: lineEndMs.takeIf { it > word.timeMs }
        val endMs = nativeEnd ?: inferredEnd ?: (word.timeMs + 1L)
        ranges += Range(at, after, word.timeMs, endMs.coerceAtLeast(word.timeMs + 1L))
    }
    if (ranges.isEmpty()) return lyricSweepFraction(positionMs, lineStartMs, lineEndMs) * text.length

    if (positionMs < ranges.first().startMs) return 0f
    for (index in ranges.indices) {
        val current = ranges[index]
        if (positionMs < current.startMs) {
            val previous = ranges[index - 1]
            if (current.startMs > previous.endMs && positionMs >= previous.endMs) {
                val t = ((positionMs - previous.endMs).toDouble() /
                    (current.startMs - previous.endMs).toDouble()).toFloat().coerceIn(0f, 1f)
                return previous.end + (current.start - previous.end) * smoothstep(t)
            }
            return previous.end.toFloat()
        }

        if (positionMs <= current.endMs) {
            val t = ((positionMs - current.startMs).toDouble() /
                (current.endMs - current.startMs).toDouble()).toFloat().coerceIn(0f, 1f)
            return current.start + (current.end - current.start) * t
        }

        val next = ranges.getOrNull(index + 1) ?: continue
        if (next.startMs > current.endMs && positionMs < next.startMs) {
            val t = ((positionMs - current.endMs).toDouble() /
                (next.startMs - current.endMs).toDouble()).toFloat().coerceIn(0f, 1f)
            return current.end + (next.start - current.end) * smoothstep(t)
        }
    }
    return ranges.last().end.toFloat()
}

private fun smoothstep(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Seek and wake jumps are always read from the playback clock, never eased behind it. */
internal fun animateLyricSweep(previousMs: Long, positionMs: Long, playing: Boolean): Boolean =
    playing && positionMs > previousMs && positionMs.toDouble() - previousMs.toDouble() <= 500
