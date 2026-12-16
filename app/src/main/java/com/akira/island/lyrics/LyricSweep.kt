package com.akira.island.lyrics

import com.akira.island.core.LyricWord

/** The line highlight consumes the full interval between the source line timestamps. */
internal fun lyricSweepFraction(positionMs: Long, startMs: Long, endMs: Long): Float {
    if (endMs <= startMs) return 1f
    if (positionMs <= startMs) return 0f
    if (positionMs >= endMs) return 1f
    return ((positionMs - startMs).toDouble() / (endMs - startMs).toDouble())
        .toFloat().coerceIn(0f, 1f)
}

/**
 * One precomputed word-to-text map for a lyric line. The frame loop only interpolates
 * the head against this immutable map; it does not allocate lists or search the text per frame.
 */
internal class LyricWordSweepTrack(
    text: String,
    words: List<LyricWord>,
    private val lineStartMs: Long,
    private val lineEndMs: Long,
) {
    private data class Range(
        val start: Int,
        val end: Int,
        val startMs: Long,
        val endMs: Long,
    )

    private val textLength = text.length
    private val ranges: List<Range> = buildList(words.size) {
        var searchFrom = 0
        words.forEachIndexed { index, word ->
            val token = word.text.trim()
            if (token.isEmpty()) return@forEachIndexed
            val at = text.indexOf(token, searchFrom)
            if (at < 0) return@forEachIndexed
            val nextStart = words.getOrNull(index + 1)?.timeMs
            val nativeEnd = word.endTimeMs.takeIf { it > word.timeMs }
            val inferredEnd = nextStart?.takeIf { it > word.timeMs }
                ?: lineEndMs.takeIf { it > word.timeMs }
            val endMs = (nativeEnd ?: inferredEnd ?: (word.timeMs + 1L))
                .coerceAtLeast(word.timeMs + 1L)

            // Attach the provider's trailing separator to this word only when the next
            // word starts at (or before) its end. If there is a real timing gap, leave
            // whitespace outside both word ranges so headOffset() can glide across it.
            val hasTimingGap = nextStart != null && nextStart > endMs
            val trailingSpaces = if (hasTimingGap) 0 else {
                word.text.length - word.text.trimEnd().length
            }
            val after = (at + token.length + trailingSpaces).coerceAtMost(text.length)
            searchFrom = after

            add(Range(at, after, word.timeMs, endMs))
        }
    }

    fun headOffset(positionMs: Long): Float {
        if (textLength == 0 || ranges.isEmpty()) {
            return lyricSweepFraction(positionMs, lineStartMs, lineEndMs) * textLength
        }
        if (positionMs < ranges.first().startMs) return 0f

        for (index in ranges.indices) {
            val current = ranges[index]
            if (positionMs < current.startMs) {
                val previous = ranges[index - 1]
                if (current.startMs > previous.endMs && positionMs >= previous.endMs) {
                    val t = ((positionMs - previous.endMs).toDouble() /
                        (current.startMs - previous.endMs).toDouble()).toFloat().coerceIn(0f, 1f)
                    // Playback time is already the easing curve. Keep the gap linear so
                    // the visual head never pauses at either end and then appears to jump.
                    return previous.end + (current.start - previous.end) * t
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
                return current.end + (next.start - current.end) * t
            }
        }
        return ranges.last().end.toFloat()
    }
}

/** Convenience for tests and non-compositional callers. UI code remembers [LyricWordSweepTrack] per line. */
internal fun lyricWordHeadOffset(
    positionMs: Long,
    text: String,
    words: List<LyricWord>,
    lineStartMs: Long,
    lineEndMs: Long,
): Float = LyricWordSweepTrack(text, words, lineStartMs, lineEndMs).headOffset(positionMs)

/** Seek and wake jumps are always read from the playback clock, never eased behind it. */
internal fun animateLyricSweep(previousMs: Long, positionMs: Long, playing: Boolean): Boolean =
    playing && positionMs > previousMs && positionMs.toDouble() - previousMs.toDouble() <= 500
