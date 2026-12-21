package com.akira.island.lyrics

import org.junit.Assert.*
import org.junit.Test

class TtmlLyricsParserTest {
    @Test fun `absolute TTML span boundaries become word timestamps`() {
        val source = """
            <tt xmlns="http://www.w3.org/ns/ttml">
              <body><div>
                <p begin="00:00:01.000" end="00:00:02.800">
                  <span begin="00:00:01.000" end="00:00:01.500">Hello </span>
                  <span begin="00:00:01.500" end="00:00:02.800">there</span>
                </p>
              </div></body>
            </tt>
        """.trimIndent()

        val line = TtmlLyricsParser.parse(source).single()
        assertEquals(1_000L, line.timeMs)
        assertEquals(2_800L, line.endTimeMs)
        assertEquals("Hello there", line.text)
        assertEquals(listOf("Hello", "there"), line.words.map { it.text })
        assertEquals(listOf(1_000L, 1_500L), line.words.map { it.startMs })
        assertEquals(listOf(1_500L, 2_800L), line.words.map { it.endMs })
    }

    @Test fun `relative TTML word boundaries are anchored to paragraph start`() {
        val source = """
            <tt xmlns="http://www.w3.org/ns/ttml">
              <body><div>
                <p begin="00:00:10.000" end="00:00:12.000">
                  <span begin="0s" end="0.5s">A </span>
                  <span begin="0.5s" end="2s">verse</span>
                </p>
              </div></body>
            </tt>
        """.trimIndent()

        val line = TtmlLyricsParser.parse(source).single()
        assertEquals(listOf(10_000L, 10_500L), line.words.map { it.startMs })
        assertEquals(listOf(10_500L, 12_000L), line.words.map { it.endMs })
    }

    @Test fun `line-only TTML is not given invented word boundaries`() {
        val source = """
            <tt xmlns="http://www.w3.org/ns/ttml">
              <body><div>
                <p begin="00:00:01.000" end="00:00:02.000">A plain line</p>
              </div></body>
            </tt>
        """.trimIndent()

        val line = TtmlLyricsParser.parse(source).single()
        assertEquals("A plain line", line.text)
        assertTrue(line.words.isEmpty())
        assertEquals(2_000L, line.endTimeMs)
    }

    @Test fun `unsafe XML declarations are rejected`() {
        val unsafe = """<!DOCTYPE tt [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <tt xmlns="http://www.w3.org/ns/ttml"><body><p begin="1s">&xxe;</p></body></tt>"""
        assertTrue(runCatching { TtmlLyricsParser.parse(unsafe) }.isFailure)
    }

    @Test fun `paragraph end can be inferred from next paragraph but last word is not forced to track end`() {
        val source = """
            <tt xmlns="http://www.w3.org/ns/ttml">
              <body><div>
                <p begin="1s"><span begin="1s" end="1.5s">First</span></p>
                <p begin="2s"><span begin="2s" end="2.5s">Second</span></p>
              </div></body>
            </tt>
        """.trimIndent()

        val lines = TtmlLyricsParser.parse(source)
        assertEquals(2_000L, lines.first().endTimeMs)
        assertNull(lines.last().endTimeMs)
        assertEquals(2_500L, lines.last().words.single().endMs)
    }
}
