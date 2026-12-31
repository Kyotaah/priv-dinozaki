package com.kyotaah.dinozaki.island

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.kyotaah.dinozaki.lyrics.ConstellationArea
import com.kyotaah.dinozaki.lyrics.FLIGHT_MS
import com.kyotaah.dinozaki.lyrics.Star
import com.kyotaah.dinozaki.lyrics.constellationAlpha
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private fun easeOut(t: Float): Float = 1f - (1f - t).pow(3)

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Centred, width-fitted word with a soft glow. [scale] resizes it around [at]. */
private fun DrawScope.drawWord(text: String, at: Offset, alpha: Float, scale: Float, area: ConstellationArea,
    paint: Paint, tint: Color, glowRadius: Float, clamp: Boolean = true) {
    if (alpha <= 0.02f) return
    val originalSize = paint.textSize
    paint.textSize = originalSize * scale
    paint.color = tint.copy(alpha = alpha).toArgb()
    paint.setShadowLayer(glowRadius, 0f, 0f, tint.copy(alpha = alpha * 0.9f).toArgb())
    val measured = paint.measureText(text).coerceAtLeast(1f)
    val fit = ((area.width - 8f) / measured).coerceAtMost(1f)
    val originalScaleX = paint.textScaleX
    paint.textScaleX = originalScaleX * fit
    val half = measured * fit / 2f
    val x = if (clamp) at.x.coerceIn(area.left + half, (area.left + area.width - half).coerceAtLeast(area.left + half)) else at.x
    drawIntoCanvas { it.nativeCanvas.drawText(text, x, at.y, paint) }
    paint.textScaleX = originalScaleX
    paint.textSize = originalSize
    paint.clearShadowLayer()
}

private fun lineAlpha(stars: List<Star>, pos: Long, nextMs: Long, strength: Float) =
    constellationAlpha(pos, stars.last().timeMs, nextMs) * strength

/** Each word leaves the island, grows, and keeps floating away from it while it fades. No lines, just words. */
internal fun DrawScope.drawDriftLyrics(
    stars: List<Star>, pos: Long, nextMs: Long, area: ConstellationArea,
    tint: Color, strength: Float, paint: Paint, dp: Float,
) {
    val alpha = lineAlpha(stars, pos, nextMs, strength)
    if (alpha <= 0.01f) return
    val from = Offset(area.originX, area.originY)
    for (i in stars.indices) {
        val age = (pos - stars[i].timeMs).toFloat()
        if (age < 0f) break
        val target = Offset(area.left + stars[i].x * area.width, area.top + stars[i].y * area.height)
        val t = (age / (FLIGHT_MS * 1.3f)).coerceIn(0f, 1f)
        val e = easeOut(t)
        val dx = target.x - from.x
        val dy = target.y - from.y
        val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val away = (age / 3500f).coerceIn(0f, 1f) * 22f * dp
        val p = Offset(
            lerpF(from.x, target.x, e) + dx / len * away + sin(pos / 1700f + i * 1.7f) * 4f * dp * t,
            lerpF(from.y, target.y, e) + dy / len * away + cos(pos / 2100f + i) * 3f * dp * t,
        )
        val scale = 0.55f + 0.95f * e
        val fadeIn = (age / 260f).coerceIn(0f, 1f)
        drawWord(stars[i].text, p, alpha * fadeIn, scale * 1.25f, area, paint, tint, 14f * dp)
    }
}

/** Words ping into place with expanding sonar rings. */
internal fun DrawScope.drawRippleLyrics(
    stars: List<Star>, pos: Long, nextMs: Long, area: ConstellationArea,
    tint: Color, strength: Float, paint: Paint, dp: Float,
) {
    val alpha = lineAlpha(stars, pos, nextMs, strength)
    if (alpha <= 0.01f) return
    for (i in stars.indices) {
        val age = (pos - stars[i].timeMs).toFloat()
        if (age < 0f) break
        val c = Offset(area.left + stars[i].x * area.width, area.top + stars[i].y * area.height)
        for (ring in 0..2) {
            val r = ((age - ring * 230f) / 1100f)
            if (r <= 0f || r >= 1f) continue
            val e = easeOut(r)
            drawCircle(tint.copy(alpha = alpha * (1f - r) * 0.5f), 8f * dp + 52f * dp * e, c, style = Stroke(width = (2.2f - ring * 0.5f) * dp))
        }
        val sung = (stars[i].endMs - stars[i].timeMs).coerceAtLeast(1L)
        val held = (age / sung).coerceIn(0f, 1f)
        // Overshooting pop, then a swell while the word is held.
        val pop = if (age < 380f) 0.4f + 0.75f * sin((age / 380f) * (PI.toFloat() * 0.62f)) / sin(PI.toFloat() * 0.62f) else 1.15f
        val scale = (if (age < 380f) pop else 1f) * (1f + 0.18f * sin(held * PI.toFloat()))
        drawCircle(Color.White.copy(alpha = alpha * (1f - (age / 700f).coerceIn(0f, 1f) * 0.6f)), 3f * dp, c)
        drawWord(stars[i].text, Offset(c.x, c.y - 14f * dp), alpha * (age / 160f).coerceIn(0f, 1f), scale * 1.15f, area, paint, tint, 10f * dp)
    }
}

/** Words fly out of the island and circle the screen centre on a tilted ring, nearer words larger and brighter. */
internal fun DrawScope.drawOrbitLyrics(
    stars: List<Star>, pos: Long, nextMs: Long, area: ConstellationArea,
    tint: Color, strength: Float, paint: Paint, dp: Float,
) {
    val alpha = lineAlpha(stars, pos, nextMs, strength)
    if (alpha <= 0.01f) return
    val cx = area.left + area.width / 2f
    val cy = area.top + area.height / 2f
    val rx = minOf(area.width * 0.4f, 150f * dp)
    val ry = (area.height * 0.34f).coerceAtMost(rx * 0.55f)
    drawOval(tint.copy(alpha = alpha * 0.14f), Offset(cx - rx, cy - ry), androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f), style = Stroke(1.2f * dp))
    val from = Offset(area.originX, area.originY)
    val n = stars.size
    val spin = pos / 5200f
    // Draw far words first so near ones sit on top.
    val order = stars.indices.sortedBy { i -> sin(i * 2f * PI.toFloat() / n + spin) }
    for (i in order) {
        val age = (pos - stars[i].timeMs).toFloat()
        if (age < 0f) continue
        val angle = i * 2f * PI.toFloat() / n + spin
        val depth = (sin(angle) + 1f) / 2f
        val onRing = Offset(cx + cos(angle) * rx, cy + sin(angle) * ry)
        val t = easeOut((age / FLIGHT_MS).coerceIn(0f, 1f))
        val p = Offset(lerpF(from.x, onRing.x, t), lerpF(from.y, onRing.y, t))
        val scale = 0.78f + 0.5f * depth
        drawCircle(tint.copy(alpha = alpha * 0.25f * (0.4f + depth)), 2.4f * dp * scale, Offset(p.x, p.y + 12f * dp))
        drawWord(stars[i].text, p, alpha * (0.45f + 0.55f * depth) * (age / 200f).coerceIn(0f, 1f), scale * 1.1f, area, paint, tint, 8f * dp * depth)
    }
}

/** A glowing sine ribbon unrolls through the area as the line is sung; each word rides it into place. */
internal fun DrawScope.drawRibbonLyrics(
    stars: List<Star>, pos: Long, nextMs: Long, area: ConstellationArea,
    tint: Color, strength: Float, paint: Paint, dp: Float,
) {
    val alpha = lineAlpha(stars, pos, nextMs, strength)
    if (alpha <= 0.01f) return
    val cy = area.top + area.height / 2f
    val amp = area.height * 0.26f
    val wavelength = area.width / 1.6f
    fun ribbonY(x: Float) = cy + amp * sin((x - area.left) / wavelength * 2f * PI.toFloat() + pos / 820f)
    val xs = stars.map { area.left + it.x * area.width }
    val started = stars.indexOfLast { it.timeMs <= pos }
    if (started < 0) return
    val headX = if (started + 1 < stars.size) {
        val span = (stars[started + 1].timeMs - stars[started].timeMs).coerceAtLeast(1L).toFloat()
        lerpF(xs[started], xs[started + 1], ((pos - stars[started].timeMs) / span).coerceIn(0f, 1f))
    } else xs[started]
    val startX = xs.first()
    val step = 5f * dp
    var x = startX
    var prev = Offset(x, ribbonY(x))
    while (x < headX) {
        x = (x + step).coerceAtMost(headX)
        val cur = Offset(x, ribbonY(x))
        val fade = 0.25f + 0.75f * ((x - startX) / (headX - startX).coerceAtLeast(1f))
        drawLine(tint.copy(alpha = alpha * 0.35f * fade), prev, cur, strokeWidth = 5f * dp)
        drawLine(Color.White.copy(alpha = alpha * 0.8f * fade), prev, cur, strokeWidth = 1.6f * dp)
        prev = cur
    }
    drawCircle(tint.copy(alpha = alpha * 0.4f), 9f * dp, prev)
    drawCircle(Color.White.copy(alpha = alpha), 3.4f * dp, prev)
    for (i in 0..started) {
        val age = (pos - stars[i].timeMs).toFloat()
        val drop = (1f - easeOut((age / 520f).coerceIn(0f, 1f))) * 16f * dp
        val at = Offset(xs[i], ribbonY(xs[i]) - 16f * dp - drop)
        drawWord(stars[i].text, at, alpha * (age / 200f).coerceIn(0f, 1f), 1.05f, area, paint, tint, 9f * dp)
    }
}

/** Words settle on a slowly turning spiral arm, with stardust between them and a faint core. */
internal fun DrawScope.drawGalaxyLyrics(
    stars: List<Star>, pos: Long, nextMs: Long, area: ConstellationArea,
    tint: Color, strength: Float, paint: Paint, dp: Float,
) {
    val alpha = lineAlpha(stars, pos, nextMs, strength)
    if (alpha <= 0.01f) return
    val cx = area.left + area.width / 2f
    val cy = area.top + area.height / 2f
    val rmax = minOf(area.width * 0.42f, 160f * dp)
    val n = stars.size
    val spin = pos / 6500f
    fun at(u: Float): Offset {
        val a = u * 0.95f + spin
        val r = rmax * (0.22f + 0.78f * u / (n - 1).coerceAtLeast(1))
        return Offset(cx + cos(a) * r, cy + sin(a) * r * 0.52f)
    }
    val started = stars.indexOfLast { it.timeMs <= pos }
    if (started < 0) return
    drawCircle(tint.copy(alpha = alpha * 0.12f), 26f * dp, Offset(cx, cy))
    for (i in 0 until started) for (k in 1..4) {
        val p = at(i + k / 5f)
        drawCircle(tint.copy(alpha = alpha * 0.3f), 1.1f * dp, p)
    }
    val from = Offset(area.originX, area.originY)
    for (i in 0..started) {
        val age = (pos - stars[i].timeMs).toFloat()
        val target = at(i.toFloat())
        val e = easeOut((age / FLIGHT_MS).coerceIn(0f, 1f))
        val p = Offset(lerpF(from.x, target.x, e), lerpF(from.y, target.y, e))
        drawCircle(Color.White.copy(alpha = alpha), 2.4f * dp, p)
        drawWord(stars[i].text, Offset(p.x, p.y - 9f * dp), alpha * (age / 220f).coerceIn(0f, 1f), 1.0f, area, paint, tint, 8f * dp)
    }
}

/** Words drop in with gravity, squash and bounce onto a loose floor, leaving a short streak behind. */
internal fun DrawScope.drawCascadeLyrics(
    stars: List<Star>, pos: Long, nextMs: Long, area: ConstellationArea,
    tint: Color, strength: Float, paint: Paint, dp: Float,
) {
    val alpha = lineAlpha(stars, pos, nextMs, strength)
    if (alpha <= 0.01f) return
    val fall = 620f
    for (i in stars.indices) {
        val age = (pos - stars[i].timeMs).toFloat()
        if (age < 0f) break
        val x = area.left + stars[i].x * area.width
        val floorY = area.top + area.height * (0.6f + 0.35f * stars[i].y)
        val startY = area.top
        if (age < fall) {
            val t = age / fall
            val y = startY + (floorY - startY) * t * t
            for (k in 1..5) drawCircle(tint.copy(alpha = alpha * (0.4f - k * 0.07f).coerceAtLeast(0f)), 2.4f * dp,
                Offset(x, y - k * 7f * dp * (0.4f + t)))
            drawWord(stars[i].text, Offset(x, y), alpha * (age / 120f).coerceIn(0f, 1f), 0.95f, area, paint, tint, 8f * dp)
        } else {
            val b = age - fall
            val lift = 20f * dp * kotlin.math.exp(-b / 260f) * kotlin.math.abs(sin(b / 95f))
            val squash = 1f + 0.22f * kotlin.math.exp(-b / 140f) * (if (lift < 2f * dp) 1f else 0f)
            drawLine(tint.copy(alpha = alpha * 0.25f), Offset(x - 22f * dp, floorY + 5f * dp), Offset(x + 22f * dp, floorY + 5f * dp), strokeWidth = 1.2f * dp)
            drawWord(stars[i].text, Offset(x, floorY - lift), alpha, 1.05f * squash, area, paint, tint, 10f * dp)
        }
    }
}

/** The line runs as a ticker through the middle: the word being sung is large and bright, the rest fade out to the edges. */
internal fun DrawScope.drawMarqueeLyrics(
    stars: List<Star>, pos: Long, nextMs: Long, area: ConstellationArea,
    tint: Color, strength: Float, paint: Paint, dp: Float,
) {
    val alpha = lineAlpha(stars, pos, nextMs, strength)
    if (alpha <= 0.01f) return
    val started = stars.indexOfLast { it.timeMs <= pos }
    if (started < 0) return
    val gap = 16f * dp
    val widths = stars.map { paint.measureText(it.text) }
    val centers = FloatArray(stars.size)
    var run = 0f
    for (i in stars.indices) { centers[i] = run + widths[i] / 2f; run += widths[i] + gap }
    val frac = if (started + 1 < stars.size) {
        val span = (stars[started + 1].timeMs - stars[started].timeMs).coerceAtLeast(1L).toFloat()
        easeOut(((pos - stars[started].timeMs) / span * 1.6f).coerceIn(0f, 1f))
    } else 0f
    val focus = if (started + 1 < stars.size) lerpF(centers[started], centers[started + 1], frac) else centers[started]
    val cx = area.left + area.width / 2f
    val y = area.top + area.height / 2f
    val fadeZone = 56f * dp
    for (i in stars.indices) {
        val x = cx + centers[i] - focus
        val dist = kotlin.math.abs(x - cx)
        if (x + widths[i] / 2f < area.left || x - widths[i] / 2f > area.left + area.width) continue
        val edge = (minOf(x - area.left, area.left + area.width - x) / fadeZone).coerceIn(0f, 1f)
        val near = (1f - dist / (area.width * 0.45f)).coerceIn(0f, 1f)
        val current = i == started
        val a = alpha * edge * (if (current) 1f else 0.25f + 0.35f * near)
        val scale = if (current) 1.3f else 0.95f
        drawWord(stars[i].text, Offset(x, y), a, scale, area, paint, tint, if (current) 12f * dp else 4f * dp, clamp = false)
        if (current) {
            val sung = (stars[i].endMs - stars[i].timeMs).coerceAtLeast(1L)
            val prog = ((pos - stars[i].timeMs).toFloat() / sung).coerceIn(0f, 1f)
            val w = widths[i] * scale
            drawLine(Color.White.copy(alpha = a), Offset(x - w / 2f, y + 6f * dp), Offset(x - w / 2f + w * prog, y + 6f * dp), strokeWidth = 2f * dp)
        }
    }
}

/**
 * The whole line as big centred text on the screen: unsung words dim, and a white sweep fill runs
 * through them at the real word clocks. Rows wrap to the area width.
 */
internal fun DrawScope.drawKaraokeLyrics(
    stars: List<Star>, pos: Long, nextMs: Long, area: ConstellationArea,
    tint: Color, strength: Float, paint: Paint, dp: Float,
) {
    val alpha = lineAlpha(stars, pos, nextMs, strength)
    if (alpha <= 0.01f) return
    val originalSize = paint.textSize
    val originalAlign = paint.textAlign
    paint.textSize = 22f * dp
    paint.textAlign = Paint.Align.LEFT
    val space = paint.measureText(" ")
    val widths = stars.map { paint.measureText(it.text) }
    val maxW = (area.width - 16f * dp).coerceAtLeast(1f)
    val rows = ArrayList<List<Int>>()
    var current = ArrayList<Int>()
    var rowW = 0f
    for (i in stars.indices) {
        val add = widths[i] + if (current.isEmpty()) 0f else space
        if (current.isNotEmpty() && rowW + add > maxW) {
            rows += current
            current = ArrayList()
            rowW = 0f
        }
        rowW += widths[i] + if (current.isEmpty()) 0f else space
        current += i
    }
    if (current.isNotEmpty()) rows += current

    val started = stars.indexOfLast { it.timeMs <= pos }
    val frac = if (started >= 0) {
        val span = (stars[started].endMs - stars[started].timeMs).coerceAtLeast(1L).toFloat()
        ((pos - stars[started].timeMs) / span).coerceIn(0f, 1f)
    } else 0f
    val lineH = paint.textSize * 1.38f
    val rise = (1f - easeOut(((pos - stars.first().timeMs) / 450f).coerceIn(0f, 1f))) * 14f * dp
    var baseline = area.top + (area.height - rows.size * lineH) / 2f + paint.textSize + rise

    for (row in rows) {
        val joined = row.joinToString(" ") { stars[it].text }
        val total = row.sumOf { widths[it].toDouble() }.toFloat() + space * (row.size - 1)
        val x0 = area.left + (area.width - total) / 2f
        paint.clearShadowLayer()
        paint.color = tint.copy(alpha = alpha * 0.32f).toArgb()
        drawIntoCanvas { it.nativeCanvas.drawText(joined, x0, baseline, paint) }

        var lit = 0f
        for ((n, idx) in row.withIndex()) {
            val gap = if (n < row.size - 1) space else 0f
            if (idx < started) lit += widths[idx] + gap
            else if (idx == started) { lit += widths[idx] * frac; break } else break
        }
        if (lit > 0f) {
            paint.color = Color.White.copy(alpha = alpha).toArgb()
            paint.setShadowLayer(10f * dp, 0f, 0f, tint.copy(alpha = alpha * 0.8f).toArgb())
            clipRect(x0 - 6f * dp, baseline - paint.textSize * 1.1f, x0 + lit, baseline + paint.textSize * 0.4f) {
                drawIntoCanvas { it.nativeCanvas.drawText(joined, x0, baseline, paint) }
            }
        }
        baseline += lineH
    }
    paint.clearShadowLayer()
    paint.textSize = originalSize
    paint.textAlign = originalAlign
}
