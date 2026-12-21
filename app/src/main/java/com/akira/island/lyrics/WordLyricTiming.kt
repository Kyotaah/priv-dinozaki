package com.akira.island.lyrics

import com.akira.island.core.LyricLine
import com.akira.island.core.LyricWord

/** Returns the fractional character offset reached by the real word timestamps, or null if unusable. */
internal fun lyricWordSweepOffset(
    text: String,
    words: List<LyricWord>,
    positionMs: Long,
    lineEndMs: Long? = null,
): Float? {
    if (text.isEmpty() || words.isEmpty()) return null
    val finalWord = words.last()
    if (finalWord.endMs == null && (lineEndMs == null || lineEndMs <= finalWord.startMs)) return null

    data class Range(val start: Int, val end: Int, val startMs: Long, val endMs: Long?)
    val ranges = ArrayList<Range>(words.size)
    var searchFrom = 0
    for (word in words) {
        val spoken = word.text.trim()
        if (spoken.isEmpty()) continue
        val start = text.indexOf(spoken, searchFrom)
        if (start < 0) continue
        val end = start + spoken.length
        ranges += Range(start, end, word.startMs, word.endMs)
        searchFrom = end
    }
    if (ranges.isEmpty()) return null

    val first = ranges.first()
    if (positionMs < first.startMs) return 0f

    for (index in ranges.indices) {
        val word = ranges[index]
        val following = ranges.getOrNull(index + 1)
        val effectiveEnd = word.endMs?.takeIf { it > word.startMs }
            ?: following?.startMs?.takeIf { it > word.startMs }
            ?: lineEndMs?.takeIf { it > word.startMs }

        if (effectiveEnd == null) {
            if (positionMs >= word.startMs) return word.end.toFloat()
            return word.start.toFloat()
        }

        if (positionMs < effectiveEnd) {
            val amount = ((positionMs - word.startMs).toDouble() /
                (effectiveEnd - word.startMs).toDouble()).coerceIn(0.0, 1.0).toFloat()
            return word.start + (word.end - word.start) * amount
        }

        if (following == null) return word.end.toFloat()
        if (positionMs < following.startMs && following.startMs > effectiveEnd) {
            val amount = ((positionMs - effectiveEnd).toDouble() /
                (following.startMs - effectiveEnd).toDouble()).coerceIn(0.0, 1.0).toFloat()
            val eased = amount * amount * (3f - 2f * amount)
            return word.end + (following.start - word.end) * eased
        }
    }
    return ranges.last().end.toFloat()
}

/** Resolve missing Enhanced-LRC end tags from the next word or next line, without inventing a final end. */
internal fun resolveLrcWordEnds(lines: List<LyricLine>): List<LyricLine> =
    lines.mapIndexed { lineIndex, line ->
        val nextLine = lines.getOrNull(lineIndex + 1)?.timeMs
        val lineEnd = nextLine?.takeIf { it > line.timeMs }
        val words = line.words.mapIndexed { wordIndex, word ->
            val nextWord = line.words.getOrNull(wordIndex + 1)?.startMs
            val end = word.endMs?.takeIf { it > word.startMs }
                ?: nextWord?.takeIf { it > word.startMs }
                ?: if (wordIndex == line.words.lastIndex) lineEnd else null
            word.copy(endMs = end)
        }
        line.copy(words = words, endTimeMs = line.endTimeMs ?: lineEnd)
    }
