package com.akira.island.island

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import com.akira.island.core.IslandBus
import com.akira.island.core.Lyrics
import com.akira.island.data.SettingsRepo
import com.akira.island.lyrics.FLIGHT_MS
import com.akira.island.lyrics.Star
import com.akira.island.lyrics.constellationAlpha
import com.akira.island.lyrics.constellationStars
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Full-screen, touch-transparent layer: every sung word leaves the island as a star and joins a
 * line-shaped constellation. It draws only while synced lyrics play with the screen on.
 */
@Composable
internal fun ConstellationOverlay() {
    val s by SettingsRepo.state.collectAsState()
    val media by IslandBus.media.collectAsState()
    val lyrics by IslandBus.lyrics.collectAsState()
    val screenOn by IslandBus.screenOn.collectAsState()
    val locked by IslandBus.locked.collectAsState()
    val powerSave by IslandBus.powerSave.collectAsState()
    val origin by IslandBus.bodyCenter.collectAsState()

    val m = media ?: return
    val l: Lyrics = lyrics?.takeIf { it.key == m.key && it.synced && it.lines.isNotEmpty() } ?: return
    if (!s.lyricsConstellation || s.reduceEffects || powerSave || locked || !screenOn || !m.playing) return

    val position = rememberPlaybackTimeline(m, active = true)
    val offset = s.lyricsOffsetMs
    val index by remember(l, position, offset) { derivedStateOf { l.indexAt(position.value + offset) } }
    val current = index
    val durationMs = m.durationMs

    // Current line plus the previous one, which is still fading out.
    val groups = remember(l, current) {
        listOf(current - 1, current).mapNotNull { i ->
            val line = l.lines.getOrNull(i) ?: return@mapNotNull null
            val next = l.lines.getOrNull(i + 1)?.timeMs ?: durationMs.takeIf { it > line.timeMs } ?: Long.MAX_VALUE
            val stars = constellationStars(line, next)
            if (stars.isEmpty()) null else Triple(stars, next, line.timeMs)
        }
    }
    if (groups.isEmpty()) return

    val density = LocalDensity.current
    val dp = density.density
    val textPaint = remember(dp) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 12f * dp
            isFakeBoldText = true
        }
    }
    val tint = remember(m.accent) { lerp(m.accent, Color.White, 0.65f) }
    val strength = (s.constellationStrength / 100f).coerceIn(0.1f, 1f)

    Canvas(Modifier.fillMaxSize()) {
        val pos = position.value + offset
        val from = origin ?: Offset(size.width / 2f, 24f * dp)
        val top = from.y + 52f * dp
        val area = Offset(size.width, size.height * 0.30f)
        groups.forEach { (stars, nextMs, _) ->
            drawConstellation(stars, pos, nextMs, from, top, area, tint, strength, textPaint, dp)
        }
    }
}

private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

private fun DrawScope.drawConstellation(
    stars: List<Star>, pos: Long, nextMs: Long, from: Offset, top: Float, area: Offset,
    tint: Color, strength: Float, textPaint: Paint, dp: Float,
) {
    val alpha = constellationAlpha(pos, stars.last().timeMs, nextMs) * strength
    if (alpha <= 0.01f) return
    val targets = stars.map { Offset(it.x * area.x, top + it.y * area.y) }
    val flight = FLIGHT_MS.toFloat()

    for (i in stars.indices) {
        val age = (pos - stars[i].timeMs).toFloat()
        if (age < 0f) break
        val t = (age / flight).coerceIn(0f, 1f)
        val target = targets[i]
        val control = Offset(from.x + (target.x - from.x) * 0.2f, from.y + (target.y - from.y) * 0.85f)
        fun at(e: Float): Offset {
            val u = 1f - e
            return Offset(
                u * u * from.x + 2f * u * e * control.x + e * e * target.x,
                u * u * from.y + 2f * u * e * control.y + e * e * target.y,
            )
        }
        val p = at(easeOutCubic(t))

        if (t < 1f) for (k in 1..4) { // comet trail
            val q = at(easeOutCubic((t - k * 0.045f).coerceAtLeast(0f)))
            drawCircle(tint.copy(alpha = alpha * (0.35f - k * 0.07f).coerceAtLeast(0f)), 2.4f * dp * (1f - k * 0.15f), q)
        }

        if (i > 0) { // the line draws itself from the previous star
            val lineP = ((age - flight * 0.55f) / 320f).coerceIn(0f, 1f)
            if (lineP > 0f) {
                val a = targets[i - 1]
                val b = Offset(a.x + (target.x - a.x) * lineP, a.y + (target.y - a.y) * lineP)
                drawLine(tint.copy(alpha = alpha * 0.45f), a, b, strokeWidth = 1.2f * dp)
            }
        }

        val twinkle = if (t >= 1f) 0.75f + 0.25f * sin(age / 260f + i * 1.7f) else 1f
        val r = (if (t < 1f) 3.2f else 2.6f) * dp * twinkle
        drawCircle(tint.copy(alpha = alpha * 0.16f), r * 3.4f, p)
        drawCircle(tint.copy(alpha = alpha * 0.40f), r * 1.8f, p)
        drawCircle(Color.White.copy(alpha = alpha), r, p)

        val textA = ((age - flight * 0.85f) / 300f).coerceIn(0f, 1f) * alpha
        if (textA > 0.02f) {
            textPaint.color = tint.copy(alpha = textA).toArgb()
            drawIntoCanvas { it.nativeCanvas.drawText(stars[i].text, p.x, p.y - 10f * dp, textPaint) }
        }
    }
}
