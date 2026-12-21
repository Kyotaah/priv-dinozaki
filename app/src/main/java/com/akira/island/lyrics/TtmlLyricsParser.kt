package com.akira.island.lyrics

import com.akira.island.core.LyricLine
import com.akira.island.core.LyricWord
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.roundToLong

/**
 * Reads the timed-text subset used by music lyric providers.
 *
 * Paragraph timing is line timing; timed spans are word/syllable timing. TTML can express
 * span times relative to their paragraph or against the media timeline, so both forms are
 * accepted only when the complete set fits inside the paragraph.
 */
internal object TtmlLyricsParser {
    private const val MAX_DOCUMENT_CHARS = 2_000_000
    private val unsafeXml = Regex("""<!\s*(?:DOCTYPE|ENTITY)\b""", RegexOption.IGNORE_CASE)
    private val whitespace = Regex("""\s+""")
    private val clockTime = Regex("""^(?:(\d+):)?(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?$""")
    private val unitTime = Regex("""^(\d+(?:\.\d+)?)(ms|s|m|h)$""", RegexOption.IGNORE_CASE)

    private data class RawWord(
        val text: String,
        val beginMs: Long,
        val endMs: Long?,
    )

    private data class RawLine(
        val timeMs: Long,
        val declaredEndMs: Long?,
        val text: String,
        val words: List<RawWord>,
    )

    fun parse(documentText: String, trackDurationMs: Long = 0L): List<LyricLine> {
        require(documentText.length <= MAX_DOCUMENT_CHARS) { "TTML document is too large" }
        require(!unsafeXml.containsMatchIn(documentText)) { "DTD and entity declarations are not supported" }

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            setFeatureIfSupported(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeatureIfSupported("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeatureIfSupported("http://xml.org/sax/features/external-general-entities", false)
            setFeatureIfSupported("http://xml.org/sax/features/external-parameter-entities", false)
            setFeatureIfSupported("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            setAttributeIfSupported(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttributeIfSupported(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        }
        val builder = factory.newDocumentBuilder().apply {
            setEntityResolver { _, _ -> throw org.xml.sax.SAXException("External XML entities are not supported") }
        }
        val root = builder.parse(InputSource(StringReader(documentText))).documentElement
            ?: return emptyList()

        val rawLines = descendants(root)
            .filter { it.localTagName() == "p" }
            .mapNotNull { paragraph ->
                val start = paragraph.attrTime("begin") ?: return@mapNotNull null
                val declaredEnd = paragraph.attrTime("end")
                    ?: paragraph.attrTime("dur")?.let { safeAdd(start, it) }

                val timedSpans = descendants(paragraph)
                    .filter { it.localTagName() == "span" && it.attrTime("begin") != null }
                    .filter { span -> descendants(span).none { nested ->
                        nested !== span && nested.localTagName() == "span" && nested.attrTime("begin") != null
                    } }
                    .mapNotNull { span ->
                        val begin = span.attrTime("begin") ?: return@mapNotNull null
                        val end = span.attrTime("end")
                            ?: span.attrTime("dur")?.let { safeAdd(begin, it) }
                        val text = span.textContent.normalized()
                        if (text.isEmpty()) null else RawWord(text, begin, end)
                    }
                    .toList()

                val lineText = paragraph.textContent.normalized()
                if (lineText.isEmpty()) null
                else RawLine(start, declaredEnd, lineText, timedSpans)
            }
            .sortedBy { it.timeMs }
            .toList()

        if (rawLines.isEmpty()) return emptyList()

        return rawLines.mapIndexed { index, line ->
            val nextStart = rawLines.getOrNull(index + 1)?.timeMs
            val end = line.declaredEndMs?.takeIf { it > line.timeMs }
                ?: nextStart?.takeIf { it > line.timeMs }
                ?: trackDurationMs.takeIf { it > line.timeMs }

            // Resolve relative span clocks after the next paragraph is known, because it can
            // supply the missing paragraph end and validate the relative-time interpretation.
            val timedWords = resolveWordClockOrigin(line.words, line.timeMs, end)
            val words = timedWords.mapIndexed { wordIndex, word ->
                val nextWordStart = timedWords.getOrNull(wordIndex + 1)?.beginMs
                val wordEnd = word.endMs?.takeIf { it > word.beginMs }
                    ?: nextWordStart?.takeIf { it > word.beginMs }
                    ?: end?.takeIf { it > word.beginMs }
                LyricWord(word.text, word.beginMs, wordEnd)
            }.filter { it.startMs >= line.timeMs && (end == null || it.startMs < end) }

            LyricLine(
                timeMs = line.timeMs.coerceAtLeast(0L),
                text = line.text,
                words = words,
                endTimeMs = end,
            )
        }
    }

    private fun resolveWordClockOrigin(
        words: List<RawWord>,
        lineStartMs: Long,
        lineEndMs: Long?,
    ): List<RawWord> {
        if (words.isEmpty()) return emptyList()
        val absoluteFits = words.all { word ->
            word.beginMs >= lineStartMs &&
                (lineEndMs == null || word.endMs == null || word.endMs <= lineEndMs)
        }
        if (absoluteFits) return words

        val relativeFits = words.all { word ->
            word.beginMs >= 0L &&
                (lineEndMs == null || safeAdd(lineStartMs, word.beginMs) < lineEndMs) &&
                (lineEndMs == null || word.endMs == null || safeAdd(lineStartMs, word.endMs) <= lineEndMs)
        }
        val offset = if (relativeFits) lineStartMs else 0L
        return words.map { word ->
            word.copy(
                beginMs = safeAdd(offset, word.beginMs),
                endMs = word.endMs?.let { safeAdd(offset, it) },
            )
        }
    }

    private fun Element.attrTime(name: String): Long? {
        val attrs = attributes ?: return null
        for (i in 0 until attrs.length) {
            val item = attrs.item(i) ?: continue
            val local = item.localName ?: item.nodeName.substringAfter(':')
            if (local.equals(name, ignoreCase = true)) return parseTime(item.nodeValue.orEmpty())
        }
        return null
    }

    private fun parseTime(raw: String): Long? {
        val value = raw.trim()
        if (value.isEmpty()) return null

        unitTime.matchEntire(value)?.let { match ->
            val number = match.groupValues[1].toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
            val multiplier = when (match.groupValues[2].lowercase()) {
                "ms" -> 1.0
                "s" -> 1_000.0
                "m" -> 60_000.0
                "h" -> 3_600_000.0
                else -> return null
            }
            return (number * multiplier).toLongSafely()
        }

        clockTime.matchEntire(value)?.let { match ->
            val hours = match.groupValues[1].toLongOrNull() ?: 0L
            val minutes = match.groupValues[2].toLongOrNull() ?: return null
            val seconds = match.groupValues[3].toLongOrNull() ?: return null
            val fraction = match.groupValues[4].padEnd(3, '0').toLongOrNull() ?: 0L
            if (minutes >= 60L || seconds >= 60L) return null
            if (hours > Long.MAX_VALUE / 3_600_000L) return null
            val hourMs = hours * 3_600_000L
            val minuteMs = minutes * 60_000L
            return safeAdd(safeAdd(hourMs, minuteMs), seconds * 1_000L + fraction)
        }

        // TTML media-time values without a unit are interpreted as seconds.
        return value.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0.0 }
            ?.let { (it * 1_000.0).toLongSafely() }
    }

    private fun Double.toLongSafely(): Long? =
        if (!isFinite() || this < 0.0 || this > Long.MAX_VALUE.toDouble()) null else roundToLong()

    private fun safeAdd(a: Long, b: Long): Long =
        if (b > 0L && a > Long.MAX_VALUE - b) Long.MAX_VALUE
        else if (b < 0L && a < Long.MIN_VALUE - b) Long.MIN_VALUE
        else a + b

    private fun String.normalized(): String =
        replace('\u00A0', ' ').replace(whitespace, " ").trim()

    private fun Element.localTagName(): String =
        (localName ?: tagName.substringAfter(':')).lowercase()

    private fun descendants(parent: Element): Sequence<Element> = sequence {
        val children = parent.childNodes
        for (index in 0 until children.length) {
            val node = children.item(index)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val element = node as Element
            yield(element)
            yieldAll(descendants(element))
        }
    }

    private fun DocumentBuilderFactory.setFeatureIfSupported(name: String, value: Boolean) {
        runCatching { setFeature(name, value) }
    }

    private fun DocumentBuilderFactory.setAttributeIfSupported(name: String, value: String) {
        runCatching { setAttribute(name, value) }
    }
}
