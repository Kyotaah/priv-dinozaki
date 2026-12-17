package com.akira.island.lyrics

import com.akira.island.core.LyricWord

/** Visual interpolation between real line timestamps; it is not a source of word timings. */
internal fun lyricSweepFraction(positionMs: Long, startMs: Long, endMs: Long): Float {
    val start = startMs.coerceAtLeast(0)
    if (endMs <= start) return 1f
    if (positionMs <= start) return 0f
    if (positionMs >= endMs) return 1f
    val interval = (endMs - start).toDouble() * 0.85
    return ((positionMs - start).toDouble() / interval).toFloat().coerceIn(0f, 1f)
}

/** Longest a single word (or a whole untagged line) is assumed to take to sing. */
private const val MAX_WORD_MS = 1_500L
private const val MS_PER_CHAR = 85L

/**
 * Line-level fallback. A line followed by a long instrumental gap must not crawl across the gap, so
 * the sweep ends after a sing-time estimated from the text length (never later than [endMs]).
 */
internal fun lyricLineSweepEnd(startMs: Long, endMs: Long, textLength: Int): Long {
    if (endMs <= startMs) return endMs
    val estimate = (textLength * MS_PER_CHAR).coerceIn(1_800L, 9_000L)
    return minOf(endMs, startMs + (estimate / 0.85).toLong())
}

/**
 * Highlight progress (0..1 of the line text) from real Enhanced LRC word clocks. Each word fills over
 * its own sung time, and rests between words are held, so the glow follows the singer, not a straight line.
 * Without [words] it degrades to [lyricSweepFraction] over [lyricLineSweepEnd].
 */
internal fun lyricFraction(
    positionMs: Long, startMs: Long, endMs: Long, textLength: Int, words: List<LyricWord>,
): Float {
    if (words.isEmpty() || textLength <= 0) {
        return lyricSweepFraction(positionMs, startMs, lyricLineSweepEnd(startMs, endMs, textLength))
    }
    if (positionMs <= words[0].startMs && words[0].charStart == 0) return 0f
    var i = words.lastIndex
    while (i > 0 && words[i].startMs > positionMs) i--
    val word = words[i]
    if (positionMs < word.startMs) {
        // Before the first clock: lead-in text (if any) fills from the line start.
        val from = startMs.coerceAtLeast(0)
        if (word.startMs <= from || positionMs <= from) return 0f
        return (word.charStart * ((positionMs - from).toFloat() / (word.startMs - from))) / textLength
    }
    val charEnd = words.getOrNull(i + 1)?.charStart ?: textLength
    val nextStart = words.getOrNull(i + 1)?.startMs ?: endMs
    val sung = (charEnd - word.charStart) * MS_PER_CHAR
    val wordEnd = minOf(if (nextStart > word.startMs) nextStart else word.startMs + MAX_WORD_MS,
        word.startMs + maxOf(sung, 350L).coerceAtMost(MAX_WORD_MS))
    val within = if (wordEnd <= word.startMs) 1f
        else ((positionMs - word.startMs).toFloat() / (wordEnd - word.startMs)).coerceIn(0f, 1f)
    return ((word.charStart + (charEnd - word.charStart) * within) / textLength).coerceIn(0f, 1f)
}

/** Seek and wake jumps follow the player immediately; ordinary ticks can interpolate. */
internal fun animateLyricSweep(previousMs: Long, positionMs: Long, playing: Boolean): Boolean =
    playing && positionMs > previousMs && positionMs.toDouble() - previousMs.toDouble() <= 500
