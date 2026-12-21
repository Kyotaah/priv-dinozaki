package com.akira.island.island

import android.graphics.Canvas as NativeCanvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.LyricWord
import com.akira.island.data.IslandSettings
import com.akira.island.lyrics.animateLyricSweep
import com.akira.island.lyrics.lyricSweepFraction
import com.akira.island.lyrics.lyricWordSweepOffset

@Composable
internal fun SmoothKaraokeText(
    text: String,
    positionMs: Long,
    startMs: Long,
    endMs: Long,
    playing: Boolean,
    current: Boolean,
    settings: IslandSettings,
    words: List<LyricWord> = emptyList(),
    wordEndMs: Long? = null,
    positionProvider: () -> Long = { positionMs },
) {
    val wave = !settings.reduceEffects && endMs > startMs
    val fraction = if (wave) lyricSweepFraction(positionMs, startMs, endMs) else 1f
    val progress = remember(text) { Animatable(fraction) }
    val previousPosition = remember(text) { longArrayOf(positionMs) }

    // The system media-session position is already extrapolated from its timestamp and speed.
    // Sample that clock on every display frame, not at the slower notification/session poll rate.
    val framePosition = remember(text) { mutableLongStateOf(positionMs) }
    val latestPositionProvider = rememberUpdatedState(positionProvider)
    LaunchedEffect(text, current, playing, wave) {
        if (current && playing && wave) {
            while (true) {
                withFrameNanos {
                    framePosition.longValue = latestPositionProvider.value()
                }
            }
        } else {
            framePosition.longValue = positionMs
        }
    }
    LaunchedEffect(positionMs, current, playing, wave) {
        if (!current || !playing || !wave) framePosition.longValue = positionMs
    }

    LaunchedEffect(positionMs, playing, current, wave) {
        if (!current) return@LaunchedEffect // Keep the outgoing line's own last illumination.
        val animate = wave && animateLyricSweep(previousPosition[0], positionMs, playing)
        previousPosition[0] = positionMs
        if (animate) progress.animateTo(fraction, tween(100, easing = LinearEasing)) else progress.snapTo(fraction)
    }

    val mask = remember { LyricSweepMask() }
    val livePosition = { if (current && playing && wave) framePosition.longValue else positionMs }
    val wordOffset = {
        lyricWordSweepOffset(text, words, livePosition(), wordEndMs)
    }
    val sweep = {
        if (wave) progress.value else 1f
    }
    val follow = {
        val head = wordOffset()
        when {
            head != null && text.isNotEmpty() -> (head / text.length).coerceIn(0f, 1f)
            wave -> progress.value
            else -> lyricSweepFraction(positionMs, startMs, endMs)
        }
    }

    if (settings.lyricsScroll) {
        ScrollingKaraokeLine(
            text = text,
            wave = wave,
            mask = mask,
            sweep = sweep,
            follow = follow,
            wordOffset = wordOffset,
        )
        return
    }

    Text(
        text = text,
        color = Color.White,
        fontSize = 14.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold.island,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { mask.layout = it },
        modifier = Modifier.fillMaxWidth().then(
            if (!wave) Modifier else Modifier
                // Only the glyphs enter this small layer; the card and controls are never masked.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val head = wordOffset()
                    if (head != null) {
                        drawIntoCanvas { mask.drawAtCharacter(it.nativeCanvas, head, 24.dp.toPx()) }
                    } else {
                        val value = sweep()
                        if (value < 1f) drawIntoCanvas { mask.draw(it.nativeCanvas, value, 24.dp.toPx()) }
                    }
                },
        ),
    )
}

/**
 * «Прокручивать длинные строки»: строка идёт в одну линию и сдвигается вслед за заливкой караоке,
 * так что пропеваемое остаётся примерно на 40 % ширины. Края растворяются только с той стороны,
 * где есть скрытый текст; строка, которая помещается, не двигается и не растворяется.
 * Всё читается при отрисовке: ход трека не вызывает повторного измерения текста.
 */
@Composable
private fun ScrollingKaraokeLine(
    text: String,
    wave: Boolean,
    mask: LyricSweepMask,
    sweep: () -> Float,
    follow: () -> Float,
    wordOffset: () -> Float?,
) {
    var viewport by remember { mutableIntStateOf(0) }
    var rtl by remember(text) { mutableStateOf(false) }
    fun offset(): Float {
        val layout = mask.layout ?: return 0f
        val full = layout.size.width.toFloat()
        val visible = viewport.toFloat()
        val room = (full - visible).coerceAtLeast(0f)
        if (room <= 0f || visible <= 0f) return 0f
        return (follow().coerceIn(0f, 1f) * full - visible * FOLLOW_ANCHOR).coerceIn(0f, room)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clipToBounds()
            .onSizeChanged { viewport = it.width }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val layout = mask.layout ?: return@drawWithContent
                val room = (layout.size.width - size.width).coerceAtLeast(0f)
                if (room <= 0f) return@drawWithContent
                val shift = offset()
                val fade = 18.dp.toPx().coerceAtMost(size.width / 4)
                // Скрытый текст — за начальным краем, когда строка сдвинулась, и за дальним, пока она не кончилась
                val hiddenStart = shift > 0.5f
                val hiddenEnd = shift < room - 0.5f
                val (left, right) = if (rtl) hiddenEnd to hiddenStart else hiddenStart to hiddenEnd
                if (left) drawRect(Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.White, startX = 0f, endX = fade),
                    size = Size(fade, size.height), blendMode = BlendMode.DstIn)
                if (right) drawRect(Brush.horizontalGradient(0f to Color.White, 1f to Color.Transparent, startX = size.width - fade, endX = size.width),
                    topLeft = Offset(size.width - fade, 0f), size = Size(fade, size.height), blendMode = BlendMode.DstIn)
            },
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 14.5.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold.island,
            maxLines = 1,
            softWrap = false,
            onTextLayout = {
                mask.layout = it
                rtl = it.getParagraphDirection(0) == ResolvedTextDirection.Rtl
            },
            modifier = Modifier
                .wrapContentWidth(if (rtl) AbsoluteAlignment.Right else AbsoluteAlignment.Left, unbounded = true)
                .graphicsLayer {
                    val shift = offset()
                    translationX = if (rtl) shift else -shift
                    if (wave) compositingStrategy = CompositingStrategy.Offscreen
                }
                .then(if (!wave) Modifier else Modifier.drawWithContent {
                    drawContent()
                    val head = wordOffset()
                    if (head != null) drawIntoCanvas { mask.drawAtCharacter(it.nativeCanvas, head, 24.dp.toPx()) }
                    else {
                        val value = sweep()
                        if (value < 1f) drawIntoCanvas { mask.draw(it.nativeCanvas, value, 24.dp.toPx()) }
                    }
                }),
        )
    }
}

/** Какую долю ширины занимает уже пропетое, прежде чем строка начнёт сдвигаться. */
private const val FOLLOW_ANCHOR = 0.42f

/** Reuse shader, paint and matrix. The soft front moves in pixels, never UTF-16 characters. */
private class LyricSweepMask {
    var layout: TextLayoutResult? = null
    private val gradient = LinearGradient(
        0f, 0f, 1f, 0f,
        android.graphics.Color.WHITE,
        0x52FFFFFF,
        Shader.TileMode.CLAMP,
    )
    private val transform = Matrix()
    private val paint = Paint().apply {
        shader = gradient
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val solidPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        color = android.graphics.Color.WHITE
    }

    fun draw(canvas: NativeCanvas, fraction: Float, feather: Float) {
        val text = layout ?: return
        var total = 0f
        for (i in 0 until text.lineCount) total += (text.getLineRight(i) - text.getLineLeft(i)).coerceAtLeast(0f)
        if (total <= 0f) return
        var remaining = fraction.coerceIn(0f, 1f) * total
        for (i in 0 until text.lineCount) {
            val left = text.getLineLeft(i)
            val right = text.getLineRight(i)
            val width = (right - left).coerceAtLeast(0f)
            if (width <= 0f) continue
            val part = (remaining / width).coerceIn(0f, 1f)
            remaining -= width
            val band = feather.coerceAtMost(width / 4f).coerceAtLeast(1f)
            val rtl = text.getBidiRunDirection(text.getLineStart(i)) == ResolvedTextDirection.Rtl
            transform.setScale(if (rtl) -band else band, 1f)
            transform.postTranslate(
                if (rtl) right + band - part * (width + band)
                else left - band + part * (width + band),
                0f,
            )
            gradient.setLocalMatrix(transform)
            canvas.drawRect(0f, text.getLineTop(i), text.size.width.toFloat(), text.getLineBottom(i), paint)
        }
    }

    /** Draws a character-accurate head from real word boundaries, including wrapped and RTL lines. */
    fun drawAtCharacter(canvas: NativeCanvas, characterOffset: Float, feather: Float) {
        val text = layout ?: return
        if (text.lineCount <= 0) return
        val length = text.layoutInput.text.text.length
        if (length == 0) return
        val head = characterOffset.coerceIn(0f, length.toFloat())
        if (head >= length.toFloat()) {
            solidPaint.color = android.graphics.Color.WHITE
            for (line in 0 until text.lineCount) {
                canvas.drawRect(text.getLineLeft(line), text.getLineTop(line), text.getLineRight(line), text.getLineBottom(line), solidPaint)
            }
            return
        }

        val headIndex = head.toInt().coerceIn(0, length - 1)
        val currentLine = text.getLineForOffset(headIndex).coerceIn(0, text.lineCount - 1)
        for (line in 0 until text.lineCount) {
            val left = text.getLineLeft(line)
            val right = text.getLineRight(line)
            val top = text.getLineTop(line)
            val bottom = text.getLineBottom(line)
            if (line < currentLine) {
                solidPaint.color = android.graphics.Color.WHITE
                canvas.drawRect(left, top, right, bottom, solidPaint)
            } else if (line > currentLine) {
                solidPaint.color = 0x52FFFFFF
                canvas.drawRect(left, top, right, bottom, solidPaint)
            } else {
                val rtl = text.getBidiRunDirection(text.getLineStart(line)) == ResolvedTextDirection.Rtl
                val nextIndex = (headIndex + 1).coerceAtMost(length)
                val x0 = text.getHorizontalPosition(headIndex, true)
                val x1 = text.getHorizontalPosition(nextIndex, true)
                val headX = x0 + (x1 - x0) * (head - headIndex)
                val band = feather.coerceAtMost((right - left) / 4f).coerceAtLeast(1f)
                transform.setScale(if (rtl) -band else band, 1f)
                transform.postTranslate(if (rtl) headX + band else headX - band, 0f)
                gradient.setLocalMatrix(transform)
                canvas.drawRect(left, top, right, bottom, paint)
            }
        }
    }
}
