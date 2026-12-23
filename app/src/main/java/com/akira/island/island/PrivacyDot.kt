package com.akira.island.island

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.akira.island.service.PrivacyUse

/**
 * The privacy dot: green for the camera, orange for the microphone. Collapsed, it sits inside
 * the pill at its right end like on an iPhone; in a card it sits inside the top-right corner.
 */
@Composable
internal fun Modifier.privacyDot(use: PrivacyUse?, card: Boolean, animate: Boolean): Modifier {
    // Keep the last use while the dot fades out, so it shrinks away instead of vanishing.
    val shown = androidx.compose.runtime.remember { arrayOf<PrivacyUse?>(null) }
    if (use != null && use.active) shown[0] = use
    val presence = androidx.compose.animation.core.animateFloatAsState(
        if (use != null && use.active) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 380f), label = "privacyPresence",
    )
    val last = shown[0] ?: return this
    if (presence.value <= 0.001f && (use == null || !use.active)) return this
    // Read only while drawing: the 60 fps pulse must not recompose the whole island.
    val pulseState = if (animate) {
        rememberInfiniteTransition(label = "privacy").animateFloat(
            0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "dot",
        )
    } else null
    val tints = last.tints.ifEmpty { listOf(last.tint) }
    return drawWithContent {
        drawContent()
        val p = presence.value.coerceAtLeast(0f)
        if (p <= 0f) return@drawWithContent
        val phase = pulseState?.value ?: 0.5f
        // Inside the pill, at its right end, like the dot sitting in the Dynamic Island.
        val r = 3.dp.toPx() * p
        val gap = 9.dp.toPx()
        // Several uses at once show as separate dots side by side — iOS folds them into one.
        tints.forEachIndexed { i, tint ->
            val center = if (card) Offset(size.width - 16.dp.toPx() - i * gap, 16.dp.toPx())
            else Offset(size.width - minOf(size.height / 2f, 14.dp.toPx()) - i * gap, size.height / 2f)
            // Each dot is a little out of step with the others.
            val ph = (phase + i * 0.35f) % 1f
            val breath = 0.5f + 0.5f * kotlin.math.sin(ph * 2f * Math.PI.toFloat() - Math.PI.toFloat() / 2f)
            val halo = (r * (1.9f + 0.7f * breath)).coerceAtLeast(0.01f)
            drawCircle(
                Brush.radialGradient(listOf(tint.copy(alpha = 0.45f), Color.Transparent), center, halo),
                radius = halo, center = center,
            )
            // A ripple that leaves the dot and fades, so the pulse reads even on a dark pill.
            val ring = r * (1f + 1.5f * ph)
            drawCircle(tint.copy(alpha = 0.55f * (1f - ph) * p), ring, center, style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()))
            drawCircle(tint, r, center)
        }
    }
}
