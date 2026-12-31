package com.kyotaah.dinozaki.island

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.kyotaah.dinozaki.data.SeekBarStyle
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Extra seekbar looks. Returns true when [style] was drawn here, so the caller skips its own track.
 * [shown] is 0..1 progress, [lift] the current beat (0..1).
 */
internal fun DrawScope.drawExtraSeekBar(style: SeekBarStyle, shown: Float, color: Color, dragging: Boolean, lift: Float): Boolean {
    val h = size.height
    val w = size.width
    val dim = Color.White.copy(alpha = 0.2f)
    when (style) {
        SeekBarStyle.DOTS -> {
            val count = 28
            val step = w / (count - 1)
            for (i in 0 until count) {
                val frac = i / (count - 1f)
                val near = (1f - abs(frac - shown) * count / 3.5f).coerceAtLeast(0f)
                val r = (2.1f + 2.6f * near + if (dragging) 0.6f else 0f) * density
                val c = if (frac <= shown) (if (near > 0.85f) Color.White else color) else dim
                drawCircle(c, r, Offset(i * step, h / 2f))
            }
        }
        SeekBarStyle.TICKS -> {
            val count = 38
            val bar = 2.6f * density
            val step = (w - bar) / (count - 1)
            for (i in 0 until count) {
                val frac = i / (count - 1f)
                val shape = 0.32f + 0.68f * abs(sin(i * 1.7f) * cos(i * 0.6f + 1f))
                val near = (1f - abs(frac - shown) * count / 3f).coerceAtLeast(0f)
                val bh = (h * (shape + near * (0.25f + 0.3f * lift))).coerceAtMost(h)
                val c = if (frac <= shown) color else dim
                drawRoundRect(c, Offset(i * step, (h - bh) / 2f), Size(bar, bh), CornerRadius(bar / 2f))
            }
        }
        SeekBarStyle.SEGMENTS -> {
            val count = 24
            val gap = 3f * density
            val seg = (w - gap * (count - 1)) / count
            val radius = CornerRadius(h / 2f)
            for (i in 0 until count) {
                val x = i * (seg + gap)
                drawRoundRect(dim, Offset(x, 0f), Size(seg, h), radius)
                val fill = ((shown * count) - i).coerceIn(0f, 1f)
                if (fill > 0f) drawRoundRect(color, Offset(x, 0f), Size(seg * fill, h), radius)
            }
        }
        SeekBarStyle.LINE -> {
            val cy = h / 2f
            val head = w * shown
            drawRoundRect(dim, Offset(0f, 0f), Size(w, h), CornerRadius(h / 2f))
            if (head > 0f) drawRoundRect(color, Offset(0f, 0f), Size(head, h), CornerRadius(h / 2f))
            val r = (if (dragging) 8f else 5.5f) * density
            drawCircle(Color.White.copy(alpha = 0.22f), r + 4f * density, Offset(head, cy))
            drawCircle(Color.White, r, Offset(head, cy))
        }
        SeekBarStyle.COMET -> {
            val cy = h / 2f
            val head = w * shown
            val radius = CornerRadius(h / 2f)
            drawRoundRect(dim, Offset(0f, 0f), Size(w, h), radius)
            if (head > 0f) {
                drawRoundRect(color.copy(alpha = 0.3f), Offset(0f, 0f), Size(head, h), radius)
                val tail = (head).coerceAtMost(w * 0.38f)
                drawRoundRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, color, Color.White), startX = head - tail, endX = head),
                    Offset(head - tail, 0f), Size(tail, h), radius,
                )
                val glow = h * (2.6f + 2f * lift)
                drawCircle(
                    Brush.radialGradient(listOf(color.copy(alpha = 0.7f), Color.Transparent), Offset(head, cy), glow),
                    glow, Offset(head, cy),
                )
                drawCircle(Color.White, h * 0.42f, Offset(head, cy))
            }
        }
        else -> return false
    }
    return true
}

/** Styles that need the full 16 dp row instead of a thin track. */
internal fun SeekBarStyle.isTall() = this == SeekBarStyle.WAVE || this == SeekBarStyle.DOTS || this == SeekBarStyle.TICKS
