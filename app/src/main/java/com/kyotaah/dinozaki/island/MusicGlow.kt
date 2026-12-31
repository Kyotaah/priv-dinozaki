package com.kyotaah.dinozaki.island

import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.Dp

/** The island's smoothed beat (0..1), shared with the expanded player so its seek bar can breathe with it. */
internal val LocalMusicBeat = staticCompositionLocalOf<State<Float>?> { null }

/**
 * A warm wash that rises from the card's bottom edge and swells on every beat, like the
 * music card in the reference video. Drawn between the card surface and its content, so
 * text and buttons stay crisp. Reads the beat in the draw phase only: no recomposition.
 */
internal fun Modifier.musicInnerGlow(
    beat: State<Float>,
    tint: State<Color>,
    secondary: State<Color>,
    corner: State<Dp>,
    strength: Float = 1f,
    suppressed: State<Boolean>? = null,
): Modifier = drawBehind {
    if (suppressed?.value == true) return@drawBehind
    val b = beat.value.coerceIn(0f, 1f)
    val h = size.height
    if (h <= 0f || strength <= 0f) return@drawBehind
    // Resting level is a calm ember; a hit lifts the wash higher and brightens it.
    val rise = h * (0.30f + 0.26f * b)
    // The wash moves between the artwork's two colours as the beat hits.
    val base = lerp(tint.value, secondary.value, 0.2f + 0.6f * b)
    val glow = lerp(base, Color.White, 0.10f)
    val top = h - rise
    drawRoundRect(
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.55f to glow.copy(alpha = (0.10f + 0.16f * b) * strength),
            1f to glow.copy(alpha = (0.46f + 0.34f * b).coerceAtMost(0.9f) * strength),
            startY = top,
            endY = h,
        ),
        cornerRadius = CornerRadius(corner.value.toPx()),
    )
}
