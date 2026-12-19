package com.akira.island.island

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.akira.island.lyrics.ConstellationArea
import com.akira.island.lyrics.FLIGHT_MS
import com.akira.island.lyrics.Star
import com.akira.island.lyrics.constellationAlpha
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private fun easeOut(t: Float): Float = 1f - (1f - t).pow(3)

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Centred, width-fitted word with a soft glow. [scale] resizes it around [at]. */
private fun DrawScope.drawWord(text: String, at: Offset, alpha: Float, scale: Float, area: ConstellationArea,
    paint: Paint, tint: Color, glowRadius: Float) {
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
    val x = at.x.coerceIn(area.left + half, (area.left + area.width - half).coerceAtLeast(area.left + half))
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
