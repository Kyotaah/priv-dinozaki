package com.akira.island.lyrics

import com.akira.island.core.LyricWord

/** Remove only valid Enhanced LRC word clocks; preserve lyric text and ordinary angle brackets. */
internal fun enhancedLrcText(text: String): String = wordClock.replace(text) { match ->
    val seconds = match.groupValues[2].toDoubleOrNull()
    if (seconds != null && seconds >= 0.0 && seconds < 60.0) "" else match.value
}

/**
 * Splits Enhanced LRC text into clean text plus real per-word clocks. Text is trimmed like
 * [enhancedLrcText] + trim(); word offsets refer to the trimmed text. [offsetMs] is the LRC offset.
 */
internal fun enhancedLrcWords(raw: String, offsetMs: Long): Pair<String, List<LyricWord>> {
    val sb = StringBuilder()
    val clocks = ArrayList<Pair<Int, Long>>()
    var last = 0
    for (m in wordClock.findAll(raw)) {
        val minutes = m.groupValues[1].toLongOrNull()
        val seconds = m.groupValues[2].toDoubleOrNull()
        if (minutes == null || seconds == null || seconds < 0.0 || seconds >= 60.0) continue
        sb.append(raw, last, m.range.first)
        last = m.range.last + 1
        clocks += sb.length to (minutes * 60_000 + (seconds * 1000).toLong() - offsetMs).coerceAtLeast(0L)
    }
    sb.append(raw, last, raw.length)
    val full = sb.toString()
    val lead = full.length - full.trimStart().length
    val text = full.trim()
    val words = ArrayList<LyricWord>()
    for ((pos, ms) in clocks) {
        val index = (pos - lead).coerceIn(0, text.length)
        if (index >= text.length) continue // clock after the last glyph (line end marker)
        if (words.isNotEmpty() && (ms < words.last().startMs || index <= words.last().charStart)) continue
        words += LyricWord(ms, index)
    }
    return text to words
}

private val wordClock = Regex("""<(\d{1,3}):(\d{1,2}(?:\.\d{1,3})?)>""")
