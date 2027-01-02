package com.kyotaah.drizaki.island

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.offset
import androidx.compose.ui.layout.layout
import android.graphics.Canvas as NativeCanvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyotaah.drizaki.core.LyricWord
import com.kyotaah.drizaki.data.IslandSettings
import com.kyotaah.drizaki.data.LyricsStyle
import com.kyotaah.drizaki.lyrics.lyricSweepFraction
import com.kyotaah.drizaki.lyrics.LyricWordSweepTrack
import com.kyotaah.drizaki.lyrics.lyricLineSweepEnd
import com.kyotaah.drizaki.lyrics.compactLyricSpacing

@Composable
internal fun SmoothKaraokeText(
    text: String,
    position: State<Long>,
    startMs: Long,
    endMs: Long,
    settings: IslandSettings,
    words: List<LyricWord> = emptyList(),
    accent: Color = Color.White,
    color: Color = Color.White,
    fontSize: androidx.compose.ui.unit.TextUnit = 14.5.sp,
    lineHeight: androidx.compose.ui.unit.TextUnit = 18.sp,
    textAlign: androidx.compose.ui.text.style.TextAlign? = null,
    maxLines: Int = 5,
) {
    // Keep only one ordinary separator between words. This removes provider padding while
    // preserving readable word boundaries and keeps the karaoke offsets mapped to this exact text.
    val displayText = remember(text) { compactLyricSpacing(text) }
    val hasWordClocks = words.isNotEmpty() &&
        compactLyricSpacing(words.joinToString("") { it.text }) == displayText
    // Every style keeps the sweep fill; the style only changes how the unsung part and glyphs look.
    val style = settings.lyricsStyle
    val tail = when (style) {
        LyricsStyle.FOCUS, LyricsStyle.FOCUS_STACK -> 0x2A
        LyricsStyle.TYPEWRITER -> 0x00
        else -> 0x52
    }
    val glowing = style == LyricsStyle.GLOW || style == LyricsStyle.GLOW_STACK
    val mask = remember(tail) { LyricSweepMask(tail) }
    val wordTrack = remember(displayText, words, startMs, endMs) {
        LyricWordSweepTrack(displayText, words, startMs, endMs)
    }

    // The State is read inside drawing, not during composition. Playback position can therefore
    // advance every frame without repeatedly measuring or rebuilding the lyric text.
    // Keep a text-offset head as the canonical value. Mochy draws from the head's
    // actual glyph position instead of converting it into a full-line percentage.
    val head = {
        val playbackMs = position.value
        if (hasWordClocks) {
            wordTrack.headOffset(playbackMs)
        } else {
            lyricSweepFraction(playbackMs, startMs, lyricLineSweepEnd(startMs, endMs, displayText.length)) * displayText.length
        }
    }
    val sweep = { (head() / displayText.length.coerceAtLeast(1)).coerceIn(0f, 1f) }
    val wave = !settings.reduceEffects && (hasWordClocks || endMs > startMs)

    if (style == LyricsStyle.POP) {
        PopWordLine(displayText, head, accent, wave)
        return
    }

    if (settings.lyricsScroll) {
        ScrollingKaraokeLine(AnnotatedString(displayText), wave, mask, sweep, sweep, head)
        return
    }

    Text(
        displayText,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        textAlign = textAlign,
        fontWeight = (if (style == LyricsStyle.FOCUS || style == LyricsStyle.FOCUS_STACK) FontWeight.Bold else FontWeight.SemiBold).island,
        style = if (glowing) androidx.compose.ui.text.TextStyle(
            shadow = androidx.compose.ui.graphics.Shadow(accent.copy(alpha = 0.95f), androidx.compose.ui.geometry.Offset.Zero, 26f),
        ) else androidx.compose.ui.text.TextStyle.Default,
        maxLines = maxLines,
        softWrap = true,
        overflow = TextOverflow.Clip,
        onTextLayout = { mask.layout = it },
        modifier = Modifier.fillMaxWidth().then(
            if (!wave) Modifier else Modifier
                // The offscreen layer is only as big as the text, which cut the glow off at its edge:
                // give the layer room around the text and take the room back out of the layout.
                .then(if (glowing) Modifier.glowBleed(GLOW_BLEED) else Modifier)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .then(if (glowing) Modifier.padding(GLOW_BLEED) else Modifier)
                .drawWithContent {
                    drawContent()
                    val offset = head()
                    if (offset < displayText.length) {
                        drawIntoCanvas {
                            if (glowing) mask.drawGlow(it.nativeCanvas, offset, 6.dp.toPx(), GLOW_BLEED.toPx() * 2, size.width, size.height)
                            else mask.draw(it.nativeCanvas, offset, 8.dp.toPx(), 2.dp.toPx())
                        }
                    }
                }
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
    text: AnnotatedString,
    wave: Boolean,
    mask: LyricSweepMask,
    sweep: () -> Float,
    follow: () -> Float,
    headOffset: () -> Float,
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
        Text(text, color = Color.White, fontSize = 14.5.sp, lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold.island, maxLines = 1, softWrap = false,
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
                    val offset = headOffset()
                    if (offset < text.text.length) {
                        drawIntoCanvas { mask.draw(it.nativeCanvas, offset, 8.dp.toPx(), 2.dp.toPx()) }
                    }
                }))
    }
}

/** Какую долю ширины занимает уже пропетое, прежде чем строка начнёт сдвигаться. */
private const val FOLLOW_ANCHOR = 0.42f

/** Reuse shader, paint and matrix. The soft front moves in pixels, never UTF-16 characters. */
private const val BIG = 4000f

internal class LyricSweepMask(tailAlpha: Int = 0x52) {
    private val tailColor = (tailAlpha shl 24) or 0x00FFFFFF
    var layout: TextLayoutResult? = null
    private val gradient = LinearGradient(
        0f, 0f, 1f, 0f,
        android.graphics.Color.WHITE,
        tailColor,
        Shader.TileMode.CLAMP,
    )
    private val transform = Matrix()
    private val paint = Paint().apply {
        shader = gradient
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        color = android.graphics.Color.WHITE
    }

    private val dstIn = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val sung = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    private val sungPath = android.graphics.Path()
    private var blurRadius = 0f

    /**
     * Mask for glowing text. The glow of one line spills into its neighbours, so splitting the mask into hard
     * per-line rectangles leaves visible box edges on wrapped lyrics. Here the sung area is a single shape with
     * blurred edges, dim everywhere else.
     */
    fun drawGlow(canvas: NativeCanvas, head: Float, feather: Float, extent: Float, width: Float, height: Float) {
        val text = layout ?: return
        val textLength = text.layoutInput.text.length
        if (text.lineCount == 0 || textLength == 0 || head >= textLength) return
        val line = text.getLineForOffset(head.toInt().coerceIn(0, textLength - 1)).coerceIn(0, text.lineCount - 1)
        val rtl = text.getParagraphDirection(text.getLineStart(line)) == ResolvedTextDirection.Rtl
        val x = headX(text, head, line)
        val top = if (line == 0) -extent else text.getLineTop(line)
        val bottom = if (line == text.lineCount - 1) height + extent else text.getLineBottom(line)
        sungPath.rewind()
        if (line > 0) sungPath.addRect(-extent, -extent, width + extent, top, android.graphics.Path.Direction.CW)
        if (rtl) sungPath.addRect(x, top, width + extent, bottom, android.graphics.Path.Direction.CW)
        else sungPath.addRect(-extent, top, x, bottom, android.graphics.Path.Direction.CW)
        if (blurRadius != feather) {
            blurRadius = feather
            sung.maskFilter = android.graphics.BlurMaskFilter(feather, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        val layer = canvas.saveLayer(-extent, -extent, width + extent, height + extent, dstIn)
        canvas.drawColor(tailColor)
        canvas.drawPath(sungPath, sung)
        canvas.restoreToCount(layer)
    }

    private fun headX(text: TextLayoutResult, head: Float, line: Int): Float {
        val start = text.getLineStart(line)
        val end = text.getLineEnd(line).coerceAtMost(text.layoutInput.text.length)
        val local = head.coerceIn(start.toFloat(), end.toFloat())
        val offset = local.toInt().coerceIn(start, end)
        val x0 = text.getHorizontalPosition(offset, true)
        val x1 = text.getHorizontalPosition((offset + 1).coerceAtMost(end), true)
        val rtl = text.getParagraphDirection(start) == ResolvedTextDirection.Rtl
        val forward = if (rtl) x1 <= x0 else x1 >= x0
        return if (forward) x0 + (x1 - x0) * (local - offset) else x0
    }

    /**
     * Draw the same tight moving edge as Mochy's SweepBrush: 0.55 em behind the head
     * and 2 dp ahead. The previous 24 dp feather made the sung edge visibly trail.
     */
    fun draw(canvas: NativeCanvas, head: Float, softPx: Float, leadPx: Float) {
        val text = layout ?: return
        if (text.lineCount == 0) return
        val textLength = text.layoutInput.text.length
        if (head >= textLength || textLength == 0) return

        val headIndex = head.toInt().coerceIn(0, textLength - 1)
        val headLine = text.getLineForOffset(headIndex).coerceIn(0, text.lineCount - 1)

        // Lines after the active line remain dim; earlier lines stay fully sung.
        paint.shader = null
        paint.color = tailColor
        // The glow reaches past the text box, so every rect is stretched outward: left of the head stays lit, right of
        // it stays dim, and the first/last lines extend up/down. Otherwise the halo outside the box would be fully
        // bright and the box edge would show as an outline.
        val last = text.lineCount - 1
        fun top(line: Int) = if (line == 0) -BIG else text.getLineTop(line)
        fun bottom(line: Int) = if (line == last) BIG else text.getLineBottom(line)
        for (line in (headLine + 1) until text.lineCount) {
            canvas.drawRect(-BIG, top(line), BIG, bottom(line), paint)
        }

        val rtl = text.getParagraphDirection(text.getLineStart(headLine)) == ResolvedTextDirection.Rtl
        val headX = headX(text, head, headLine)

        val soft = softPx.coerceAtLeast(1f)
        val lead = leadPx.coerceAtLeast(0.5f)
        val span = soft + lead
        transform.setScale(if (rtl) -span else span, 1f)
        transform.postTranslate(if (rtl) headX + soft else headX - soft, 0f)
        gradient.setLocalMatrix(transform)
        paint.shader = gradient
        paint.color = android.graphics.Color.WHITE
        canvas.drawRect(-BIG, top(headLine), BIG, bottom(headLine), paint)
        paint.shader = null
        paint.color = android.graphics.Color.WHITE
    }
}


private val GLOW_BLEED = 24.dp

/**
 * Lets whatever is drawn inside spill [pad] past the edges without changing layout: the child is measured [pad] larger
 * on every side and placed [pad] up and left, while the parent still sees the original size.
 */
internal fun Modifier.glowBleed(pad: androidx.compose.ui.unit.Dp): Modifier = this.layout { measurable, constraints ->
    val p = pad.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = 2 * p, vertical = 2 * p))
    layout((placeable.width - 2 * p).coerceAtLeast(0), (placeable.height - 2 * p).coerceAtLeast(0)) { placeable.place(-p, -p) }
}
