package com.akira.island.lyrics

import com.akira.island.core.LyricLine
import com.akira.island.core.LyricWord
import java.util.Locale

/** LRC timestamps belong to the recording; plain lyrics must never invent a clock. */
internal object LyricTiming {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2}(?:[.:]\d{1,3})?)]""")
    private val wordTag = Regex("""<(\d{1,3}):(\d{1,2}(?:[.:]\d{1,3})?)>""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    fun parse(lrc: String): List<LyricLine> {
        val offset = offsetTag.find(lrc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val out = ArrayList<LyricLine>()
        lrc.lineSequence().forEach { raw ->
            val lineTags = timeTag.findAll(raw).toList()
            if (lineTags.isEmpty()) return@forEach
            val content = raw.substring(lineTags.last().range.last + 1)
            val cleanText = enhancedLrcText(content).trim()
            if (cleanText.isEmpty()) return@forEach

            val wordTags = wordTag.findAll(content).toList()
            val parsedWords = wordTags.mapIndexedNotNull { index, tag ->
                val nextStart = wordTags.getOrNull(index + 1)?.range?.first ?: content.length
                val spoken = content.substring(tag.range.last + 1, nextStart).trim()
                val start = parseTimestamp(tag.groupValues[1], tag.groupValues[2]) ?: return@mapIndexedNotNull null
                if (spoken.isEmpty()) null else LyricWord(spoken, (start - offset).coerceAtLeast(0L))
            }

            val firstLineTime = parseTimestamp(lineTags.first().groupValues[1], lineTags.first().groupValues[2])
                ?: return@forEach
            lineTags.forEach lineTag@{ tag ->
                val lineTime = parseTimestamp(tag.groupValues[1], tag.groupValues[2]) ?: return@lineTag
                val duplicateShift = lineTime - firstLineTime
                val words = if (duplicateShift == 0L) parsedWords else parsedWords.map { word ->
                    word.copy(startMs = (word.startMs + duplicateShift).coerceAtLeast(0L))
                }
                out += LyricLine(
                    timeMs = (lineTime - offset).coerceAtLeast(0L),
                    text = cleanText,
                    words = words,
                )
            }
        }
        return resolveLrcWordEnds(out.distinct().sortedBy { it.timeMs })
    }

    private fun parseTimestamp(minutesRaw: String, secondsRaw: String): Long? {
        val minutes = minutesRaw.toLongOrNull() ?: return null
        val seconds = secondsRaw.replace(':', '.').toDoubleOrNull() ?: return null
        if (!seconds.isFinite() || seconds !in 0.0..<60.0) return null
        val value = minutes.toDouble() * 60_000.0 + seconds * 1000.0
        return if (value > Long.MAX_VALUE.toDouble()) null else value.toLong()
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
