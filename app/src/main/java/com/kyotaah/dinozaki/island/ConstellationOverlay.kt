package com.kyotaah.dinozaki.island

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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kyotaah.dinozaki.core.IslandBus
import com.kyotaah.dinozaki.core.Lyrics
import com.kyotaah.dinozaki.data.ScreenLyricStyle
import com.kyotaah.dinozaki.data.SettingsRepo
import com.kyotaah.dinozaki.lyrics.ConstellationArea
import com.kyotaah.dinozaki.lyrics.FLIGHT_MS
import com.kyotaah.dinozaki.lyrics.Star
import com.kyotaah.dinozaki.lyrics.constellationAlpha
import com.kyotaah.dinozaki.lyrics.constellationArea
import com.kyotaah.dinozaki.lyrics.constellationStars
import kotlin.math.PI
import kotlin.math.cos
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
    val originState = IslandBus.bodyCenter.collectAsState()
    val islandVisible by IslandBus.overlayVisible.collectAsState()

    val m = media ?: return
    val l: Lyrics = lyrics?.takeIf { it.key == m.key && it.synced && it.lines.isNotEmpty() } ?: return
    if (!islandVisible || !s.lyricsConstellation || s.reduceEffects || powerSave || locked || !screenOn || !m.playing) return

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
    val style = s.screenLyricStyle
    val strength = (s.constellationStrength / 100f).coerceIn(0.1f, 1f)
    var canvasWindowOrigin by remember { mutableStateOf(Offset.Zero) }

    Canvas(Modifier.fillMaxSize().onGloballyPositioned {
        canvasWindowOrigin = it.positionInWindow()
    }) {
        val pos = position.value + offset
        val origin = originState.value
        // Convert the island's screen-space centre into this overlay window's local coordinates.
        val localX = origin?.x?.minus(canvasWindowOrigin.x)
        val localY = origin?.y?.minus(canvasWindowOrigin.y)
        // Recomputed from the live canvas size, so rotation and cutout offsets cannot push it out of view.
        val area = constellationArea(size.width, size.height, localX, localY, dp)
        clipRect(0f, 0f, size.width, size.height) {
            groups.forEach { (stars, nextMs, _) ->
                when (style) {
                    ScreenLyricStyle.CONSTELLATION -> drawConstellation(stars, pos, nextMs, area, tint, strength, textPaint, dp)
                    ScreenLyricStyle.DRIFT -> drawDriftLyrics(stars, pos, nextMs, area, tint, strength, textPaint, dp)
                    ScreenLyricStyle.RIPPLE -> drawRippleLyrics(stars, pos, nextMs, area, tint, strength, textPaint, dp)
                    ScreenLyricStyle.ORBIT -> drawOrbitLyrics(stars, pos, nextMs, area, tint, strength, textPaint, dp)
                    ScreenLyricStyle.KARAOKE -> drawKaraokeLyrics(stars, pos, nextMs, area, tint, strength, textPaint, dp)
                    ScreenLyricStyle.GALAXY -> drawGalaxyLyrics(stars, pos, nextMs, area, tint, strength, textPaint, dp)
                    ScreenLyricStyle.CASCADE -> drawCascadeLyrics(stars, pos, nextMs, area, tint, strength, textPaint, dp)
                    ScreenLyricStyle.MARQUEE -> drawMarqueeLyrics(stars, pos, nextMs, area, tint, strength, textPaint, dp)
                    ScreenLyricStyle.RIBBON -> drawRibbonLyrics(stars, pos, nextMs, area, tint, strength, textPaint, dp)
                }
            }
        }
    }
}

private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

private fun DrawScope.drawConstellation(
    stars: List<Star>, pos: Long, nextMs: Long, area: ConstellationArea,
    tint: Color, strength: Float, textPaint: Paint, dp: Float,
) {
    val alpha = constellationAlpha(pos, stars.last().timeMs, nextMs) * strength
    if (alpha <= 0.01f) return
    val from = Offset(area.originX, area.originY)
    val base = stars.map { Offset(area.left + it.x * area.width, area.top + it.y * area.height) }
    // Quick phrases fly out quickly; a word after a long rest takes its time.
    val flights = stars.mapIndexed { i, st ->
        if (i == 0) FLIGHT_MS.toFloat() else (st.timeMs - stars[i - 1].timeMs).toFloat().coerceIn(320f, FLIGHT_MS.toFloat())
    }
    val clock = pos.toFloat()
    // Once a star has arrived the whole shape keeps drifting gently, so quiet moments never look frozen.
    fun settled(i: Int): Offset {
        val k = ((pos - stars[i].timeMs) / flights[i]).coerceIn(0f, 1f)
        return Offset(
            base[i].x + sin(clock / 2300f + i * 1.9f) * 3.5f * dp * k,
            base[i].y + cos(clock / 2900f + i * 1.3f) * 3.5f * dp * k,
        )
    }

    // Each connector grows from the moment the previous word starts until the next one lands, slowly
    // through a held note or a breath and quicker into the next word, so it leans toward the voice.
    for (i in 1 until stars.size) {
        val prevAge = (pos - stars[i - 1].timeMs).toFloat()
        if (prevAge < 0f) break
        val span = (stars[i].timeMs + flights[i] * 0.6f - stars[i - 1].timeMs).coerceAtLeast(1f)
        val p = (prevAge / span).coerceIn(0f, 1f).pow(1.5f)
        if (p <= 0f) continue
        val a = settled(i - 1)
        val b = settled(i)
        drawLine(tint.copy(alpha = alpha * 0.45f), a, Offset(a.x + (b.x - a.x) * p, a.y + (b.y - a.y) * p), strokeWidth = 1.2f * dp)
    }

    for (i in stars.indices) {
        val age = (pos - stars[i].timeMs).toFloat()
        if (age < 0f) break
        val flight = flights[i]
        val t = (age / flight).coerceIn(0f, 1f)
        val target = settled(i)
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

        // The star swells while its word is being sung and relaxes after: held notes visibly breathe.
        val sung = stars[i].endMs - stars[i].timeMs
        val held = if (sung > 0L) (age / sung).coerceIn(0f, 1f) else 1f
        val swell = sin(held * PI.toFloat())
        val twinkle = if (t >= 1f) 0.82f + 0.18f * sin(age / 260f + i * 1.7f) else 1f
        val r = (if (t < 1f) 3.2f else 2.6f) * dp * twinkle * (1f + 0.45f * swell)
        drawCircle(tint.copy(alpha = alpha * (0.14f + 0.14f * swell)), r * 3.4f, p)
        drawCircle(tint.copy(alpha = alpha * 0.40f), r * 1.8f, p)
        drawCircle(Color.White.copy(alpha = alpha), r, p)

        val textA = ((age - flight * 0.85f) / 300f).coerceIn(0f, 1f) * alpha
        if (textA > 0.02f) {
            textPaint.color = tint.copy(alpha = textA).toArgb()
            val originalScaleX = textPaint.textScaleX
            val measuredWidth = textPaint.measureText(stars[i].text).coerceAtLeast(1f)
            val maxLabelWidth = (area.width - 12f * dp).coerceAtLeast(1f)
            val fitScale = (maxLabelWidth / measuredWidth).coerceAtMost(1f)
            textPaint.textScaleX = originalScaleX * fitScale
            val renderedWidth = measuredWidth * fitScale
            val labelX = p.x.coerceIn(
                area.left + renderedWidth / 2f,
                area.left + area.width - renderedWidth / 2f,
            )
            val metrics = textPaint.fontMetrics
            val baseline = (p.y - 10f * dp).coerceIn(
                area.top - metrics.ascent,
                area.top + area.height - metrics.descent,
            )
            drawIntoCanvas { it.nativeCanvas.drawText(stars[i].text, labelX, baseline, textPaint) }
            textPaint.textScaleX = originalScaleX
        }
    }
}
