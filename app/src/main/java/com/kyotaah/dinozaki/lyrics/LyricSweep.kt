package com.kyotaah.dinozaki.lyrics

import com.kyotaah.dinozaki.core.LyricWord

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
    private data class RawRange(
        val start: Int,
        val end: Int,
        val startMs: Long,
        val nativeEndMs: Long?,
    )

    private data class Range(
        val start: Int,
        val end: Int,
        val startMs: Long,
        val endMs: Long,
    )

    private val textLength = text.length
    private val ranges: List<Range> = run {
        val rawRanges = buildList(words.size) {
            var searchFrom = 0
            words.forEach { word ->
                val token = word.text.trim()
                if (token.isEmpty()) return@forEach
                val at = text.indexOf(token, searchFrom)
                if (at < 0) return@forEach
                val after = (at + token.length).coerceAtMost(text.length)
                searchFrom = after
                add(
                    RawRange(
                        start = at,
                        end = after,
                        startMs = word.timeMs,
                        nativeEndMs = word.endTimeMs.takeIf { it > word.timeMs },
                    )
                )
            }
        }

        // Some providers return tiny out-of-order word timestamps. Keep the text order
        // authoritative and normalize the timing order once, rather than letting the
        // draw loop jump to the end and then rewind when it reaches the late timestamp.
        val starts = ArrayList<Long>(rawRanges.size)
        rawRanges.forEach { raw ->
            val previous = starts.lastOrNull()
            starts += if (previous == null) raw.startMs else maxOf(raw.startMs, previous)
        }

        rawRanges.mapIndexed { index, raw ->
            val startMs = starts[index]
            val nextStartMs = starts.getOrNull(index + 1)
            val fallbackEndMs = nextStartMs?.takeIf { it > startMs }
                ?: lineEndMs.takeIf { it > startMs }
                ?: (startMs + 1L)
            val sourceEnd = raw.nativeEndMs ?: fallbackEndMs
            // A word cannot run past the next word's start: otherwise overlapping native
            // ranges can make the cursor switch between two different text offsets.
            val boundedEnd = nextStartMs?.takeIf { it > startMs }?.let { minOf(sourceEnd, it) }
                ?: sourceEnd
            Range(
                start = raw.start,
                end = raw.end,
                startMs = startMs,
                endMs = boundedEnd.coerceAtLeast(startMs + 1L),
            )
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
                // Defensive fallback for malformed provider timing: never jump to the
                // last glyph merely because a later word starts after this sample.
                return ranges.getOrNull(index - 1)?.end?.toFloat() ?: 0f
            }

            if (positionMs >= current.endMs) {
                val following = ranges.getOrNull(index + 1)
                if (following != null) {
                    val gapMs = following.startMs - current.endMs
                    if (gapMs > 0L && positionMs < following.startMs) {
                        val through = ((positionMs - current.endMs).toDouble() / gapMs.toDouble())
                            .toFloat().coerceIn(0f, 1f)
                        return current.end + (following.start - current.end) * through
                    }
                    continue
                }
                return current.end.toFloat()
            }

            val spanMs = (current.endMs - current.startMs).coerceAtLeast(1L)
            val within = ((positionMs - current.startMs).toDouble() / spanMs.toDouble())
                .toFloat().coerceIn(0f, 1f)
            val length = (current.end - current.start).coerceAtLeast(1)
            val following = ranges.getOrNull(index + 1)
            // Match Mochy's no-gap handling: let the last part of this word's duration
            // carry the cursor through the separator instead of jumping at the next word.
            val tail = if (
                following != null &&
                following.startMs - current.endMs <= NO_GAP_MS &&
                following.start > current.end
            ) following.start - current.end else 0

            if (tail > 0) {
                val letterShare = length.toFloat() / (length + tail * SPACE_TIME_WEIGHT)
                return if (within <= letterShare) {
                    current.start + length * (within / letterShare)
                } else {
                    current.end + tail * ((within - letterShare) / (1f - letterShare))
                }
            }
            return current.start + length * within
        }
        return ranges.last().end.toFloat()
    }

}

private const val NO_GAP_MS = 30L
private const val SPACE_TIME_WEIGHT = 0.4f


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

/**
 * Line-only fallback (no word clocks): a line followed by a long instrumental gap must not crawl
 * across the gap. The sweep ends after an estimated sing time from the text length, never later
 * than [endMs]. Lines that really fill their interval are unchanged.
 */
internal fun lyricLineSweepEnd(startMs: Long, endMs: Long, textLength: Int): Long {
    if (endMs <= startMs) return endMs
    val estimate = (textLength * 85L).coerceIn(1_800L, 9_000L)
    return minOf(endMs, startMs + estimate)
}


/** Collapse provider padding/repeated whitespace without merging separate lyric words. */
internal fun compactLyricSpacing(text: String): String = lyricWhitespace.replace(text.replace('\u00A0', ' '), " ").trim()

private val lyricWhitespace = Regex("[\\s\\u00A0]+")


/** Scripts written without spaces between words: never insert one inside them. */
private fun isUnspacedScript(c: Char): Boolean = when (Character.UnicodeScript.of(c.code)) {
    Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.HANGUL, Character.UnicodeScript.THAI, Character.UnicodeScript.LAO,
    Character.UnicodeScript.KHMER, Character.UnicodeScript.MYANMAR -> true
    else -> false
}

/**
 * Some providers send each word as bare text with its own clock, so gluing them gives "Dizemque".
 * True when a space belongs between a word ending in [previous] and one starting with [next];
 * false for existing whitespace, spaceless scripts, and punctuation that hugs a neighbour.
 */
internal fun needsLyricSpace(previous: Char?, next: Char?): Boolean {
    if (previous == null || next == null) return false
    if (previous.isWhitespace() || next.isWhitespace()) return false
    if (isUnspacedScript(previous) || isUnspacedScript(next)) return false
    if (next in ",.!?;:)]}\u2019'\u201D\u2026%") return false
    if (previous in "([{\u2018\u201C\u00BF\u00A1-/") return false
    return true
}
