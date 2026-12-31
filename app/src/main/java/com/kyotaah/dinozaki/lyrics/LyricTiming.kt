package com.kyotaah.dinozaki.lyrics

import com.kyotaah.dinozaki.core.LyricLine
import com.kyotaah.dinozaki.core.LyricWord
import java.util.Locale

/** LRC timestamps belong to the recording; plain lyrics must never invent a clock. */
internal object LyricTiming {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2}(?:[.:]\d{1,3})?)]""")
    private val wordTimeTag = Regex("""<(\d{1,3}):(\d{1,2}(?:[.:]\d{1,3})?)>""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    fun parse(lrc: String): List<LyricLine> {
        val offset = offsetTag.find(lrc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val out = ArrayList<LyricLine>()
        lrc.lineSequence().forEach { raw ->
            val tags = timeTag.findAll(raw).toList()
            if (tags.isEmpty()) return@forEach
            val rawText = raw.substring(tags.last().range.last + 1)
            val text = enhancedLrcText(rawText).trim()
            val words = parseWords(rawText, offset, tags.last().let {
                clockMillis(it.groupValues[1], it.groupValues[2])?.minus(offset)?.coerceAtLeast(0L)
            } ?: 0L)
            tags.forEach tag@ { m ->
                val lineTime = clockMillis(m.groupValues[1], m.groupValues[2]) ?: return@tag
                // Positive LRC offset makes a line occur earlier relative to the player clock.
                out += LyricLine((lineTime - offset).coerceAtLeast(0L), text, words)
            }
        }
        return out.distinct().sortedBy { it.timeMs }
    }

    private fun clockMillis(minutesText: String, secondsText: String): Long? {
        val minutes = minutesText.toLongOrNull() ?: return null
        val seconds = secondsText.replace(':', '.').toDoubleOrNull() ?: return null
        if (seconds !in 0.0..<60.0) return null
        return minutes * 60_000L + (seconds * 1000.0).toLong()
    }

    /** Keep each Enhanced LRC segment attached to the clock immediately before it. */
    private fun parseWords(rawText: String, offset: Long, lineTimeMs: Long): List<LyricWord> {
        val tags = wordTimeTag.findAll(rawText).mapNotNull { match ->
            val time = clockMillis(match.groupValues[1], match.groupValues[2])
            if (time == null) null else match to (time - offset).coerceAtLeast(0L)
        }.toList()
        if (tags.isEmpty()) return emptyList()

        val segments = ArrayList<LyricWord>(tags.size + 1)
        val prefix = rawText.substring(0, tags.first().first.range.first)
        if (prefix.isNotEmpty()) segments += LyricWord(lineTimeMs, prefix)
        tags.forEachIndexed { index, (tag, timeMs) ->
            val end = tags.getOrNull(index + 1)?.first?.range?.first ?: rawText.length
            segments += LyricWord(timeMs, rawText.substring(tag.range.last + 1, end))
        }

        // Trim only the outside of the complete line; retain spaces between timed word fragments.
        var first = 0
        var last = segments.lastIndex
        while (first <= last && segments[first].text.isBlank()) first++
        while (last >= first && segments[last].text.isBlank()) last--
        if (first > last) return emptyList()
        val trimmed = segments.subList(first, last + 1).toMutableList()
        trimmed[0] = trimmed[0].copy(text = trimmed[0].text.trimStart())
        val finalIndex = trimmed.lastIndex
        trimmed[finalIndex] = trimmed[finalIndex].copy(text = trimmed[finalIndex].text.trimEnd())
        return trimmed.filter { it.text.isNotEmpty() }
    }

    fun plain(text: String): List<LyricLine> = text.lineSequence().map(::enhancedLrcText).map(String::trim)
        .filter(String::isNotEmpty).map { LyricLine(0, it) }.toList()

    fun identity(title: String, artist: String, album: String?, durationMs: Long): String =
        listOf(title, artist, album.orEmpty(), durationMs.coerceAtLeast(0).toString())
            .joinToString("\u001f") { it.trim().lowercase(Locale.ROOT) }

    fun normalized(text: String): String = text.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)

    /** Exact titles preserve live/remix/instrumental versions rather than matching a substring. */
    fun matchesTitle(wanted: String, candidate: String): Boolean =
        normalized(wanted).isNotEmpty() && normalized(wanted) == normalized(candidate)
}
