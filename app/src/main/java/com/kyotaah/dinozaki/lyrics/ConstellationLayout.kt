package com.kyotaah.dinozaki.lyrics

import com.kyotaah.dinozaki.core.LyricLine
import java.util.Random

/** One sung word as a star. [endMs] is when the word stops being sung; [x] and [y] are 0..1 inside the area. */
internal data class Star(val text: String, val timeMs: Long, val endMs: Long, val x: Float, val y: Float)

internal const val MAX_CONSTELLATION_STARS = 14
private const val MIN_WORD_GAP_MS = 140L
private const val MIN_SUNG_MS = 120L
private const val MAX_HELD_MS = 3_000L

/**
 * Turns a lyric line into stars at the real word clocks. Each star also knows how long its word is
 * actually sung, so held notes can swell and rests between words can be felt. Lines without word
 * clocks spread their words over an estimated sing time. Stars run left to right, with spacing that
 * partly follows the rhythm and a gentle wave in height, so the shape is organic and never doubles back.
 */
internal fun constellationStars(line: LyricLine, endMs: Long): List<Star> {
    // text, start, explicit end (0 when the source has none)
    val timed: List<Triple<String, Long, Long>> = line.words
        .mapNotNull { w ->
            w.text.trim().takeIf { it.isNotEmpty() }?.let { Triple(it, w.timeMs, w.endTimeMs.takeIf { e -> e > w.timeMs } ?: 0L) }
        }
        .ifEmpty {
            val tokens = line.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return emptyList()
            val span = (lyricLineSweepEnd(line.timeMs, endMs, line.text.length) - line.timeMs)
                .coerceAtLeast(tokens.size * MIN_WORD_GAP_MS)
            tokens.mapIndexed { i, t -> Triple(t, line.timeMs + span * i / tokens.size, 0L) }
        }
    if (timed.isEmpty()) return emptyList()

    // Sung end of each word: its own end if known, else the next onset; capped so a rest is not "held".
    val ends = timed.mapIndexed { i, (_, start, explicit) ->
        val next = timed.getOrNull(i + 1)?.second ?: endMs
        val raw = if (explicit > 0L) explicit else if (next > start) next else start + 700L
        raw.coerceIn(start + MIN_SUNG_MS, start + MAX_HELD_MS)
    }
    val items = timed.mapIndexed { i, (text, start, _) -> Triple(text, start, ends[i]) }

    val groups = if (items.size <= MAX_CONSTELLATION_STARS) items.map { listOf(it) }
    else items.chunked((items.size + MAX_CONSTELLATION_STARS - 1) / MAX_CONSTELLATION_STARS)
    val merged = groups.map { g -> Triple(g.joinToString(" ") { it.first }, g.first().second, g.last().third) }

    // Keep times non-decreasing even if a provider returns out-of-order words.
    var last = Long.MIN_VALUE
    val starts = merged.map { (_, t, _) -> maxOf(t, last).also { last = it } }

    val random = Random(line.text.hashCode().toLong() * 31 + line.timeMs)
    val n = merged.size
    val t0 = starts.first()
    val span = (starts.last() - t0).coerceAtLeast(1L).toFloat()
    val phase = random.nextFloat() * 6.2831855f
    val cycles = 0.9f + random.nextFloat() * 0.8f
    return merged.mapIndexed { i, (text, _, end) ->
        // Spacing follows the rhythm a little (held words spread out) but stays strictly increasing.
        val u = if (n == 1) 0.5f else 0.6f * i / (n - 1) + 0.4f * (starts[i] - t0) / span
        val x = 0.07f + 0.86f * u + (random.nextFloat() - 0.5f) * 0.1f / n
        val wave = 0.5f + 0.34f * kotlin.math.sin(6.2831855f * cycles * u + phase)
        val y = (wave + (random.nextFloat() - 0.5f) * 0.22f).coerceIn(0.1f, 0.9f)
        Star(text, starts[i], maxOf(end, starts[i] + MIN_SUNG_MS), x.coerceIn(0.04f, 0.96f), y)
    }
}

/** 1 while the line is shown, then fades to 0 over [FADE_MS] after the hold or the next line, whichever is first. */
internal fun constellationAlpha(positionMs: Long, lastStarMs: Long, nextLineMs: Long): Float {
    val fadeStart = minOf(nextLineMs, lastStarMs + FLIGHT_MS + HOLD_MS)
    return (1f - (positionMs - fadeStart).toFloat() / FADE_MS).coerceIn(0f, 1f)
}

internal const val FLIGHT_MS = 700L
internal const val HOLD_MS = 2_200L
internal const val FADE_MS = 900L

/** Where stars leave from and the screen rectangle they settle in, in pixels. */
internal data class ConstellationArea(
    val originX: Float, val originY: Float,
    val left: Float, val top: Float, val width: Float, val height: Float,
)

/**
 * Works for portrait, landscape with the island at the top, and landscape with the island on the
 * camera's side edge: the constellation always opens away from the nearest screen edge. [cx]/[cy] is
 * the island centre in screen pixels, or null while it is hidden.
 */
internal fun constellationArea(w: Float, h: Float, cx: Float?, cy: Float?, dp: Float): ConstellationArea {
    val width = w.coerceAtLeast(1f)
    val height = h.coerceAtLeast(1f)

    // Reserve room for labels and system-screen edges instead of laying stars against the bezel.
    val insetX = minOf(64f * dp, width * 0.18f)
    val insetY = minOf(24f * dp, height * 0.08f)
    val safeLeft = insetX
    val safeRight = (width - insetX).coerceAtLeast(safeLeft)
    val safeTop = insetY
    val safeBottom = (height - insetY).coerceAtLeast(safeTop)
    val safeWidth = (safeRight - safeLeft).coerceAtLeast(1f)
    val safeHeight = (safeBottom - safeTop).coerceAtLeast(1f)

    // Clamp the source point too: window coordinates can include cutout/status-bar offsets.
    val x = (cx ?: width / 2f).coerceIn(safeLeft, safeRight)
    val y = (cy ?: 24f * dp).coerceIn(safeTop, safeBottom)
    val margin = 52f * dp
    val minWidth = (120f * dp).coerceAtMost(safeWidth)
    val minHeight = (60f * dp).coerceAtMost(safeHeight)
    val nearest = minOf(y, x, width - x, height - y)

    return when {
        nearest == y || nearest == height - y -> {
            val depth = (height * (if (width > height) 0.42f else 0.30f))
                .coerceAtMost(safeHeight).coerceAtLeast(minHeight)
            val desiredTop = if (nearest == y) y + margin else y - margin - depth
            val maxTop = (safeBottom - depth).coerceAtLeast(safeTop)
            val top = desiredTop.coerceIn(safeTop, maxTop)
            ConstellationArea(x, y, safeLeft, top, safeWidth, depth)
        }
        nearest == x -> {
            val leftLimit = (safeRight - minWidth).coerceAtLeast(safeLeft)
            val left = (x + margin).coerceIn(safeLeft, leftLimit)
            ConstellationArea(x, y, left, safeTop, (safeRight - left).coerceAtLeast(1f), safeHeight)
        }
        else -> {
            val rightLimit = (safeLeft + minWidth).coerceAtMost(safeRight)
            val right = (x - margin).coerceIn(rightLimit, safeRight)
            ConstellationArea(x, y, safeLeft, safeTop, (right - safeLeft).coerceAtLeast(1f), safeHeight)
        }
    }
}
