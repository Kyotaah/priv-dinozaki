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
 * The privacy dot: green for the camera, orange for the microphone. Collapsed, it sits just outside
 * the pill's right edge like on an iPhone; in a card it sits inside the top-right corner.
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
    val pulse = if (animate) {
        rememberInfiniteTransition(label = "privacy").animateFloat(
            0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse), label = "dot",
        ).value
    } else 0.5f
    val tints = last.tints.ifEmpty { listOf(last.tint) }
    return drawWithContent {
        drawContent()
        val p = presence.value.coerceAtLeast(0f)
        val r = 3.5.dp.toPx() * p
        val gap = 10.dp.toPx()
        // Several uses at once show as separate dots side by side — iOS folds them into one.
        tints.forEachIndexed { i, tint ->
            val center = if (card) Offset(size.width - 16.dp.toPx() - i * gap, 16.dp.toPx())
            else Offset(size.width + 8.dp.toPx() + i * gap, size.height / 2f)
            // Each dot breathes a little out of step with the others.
            val wave = if (tints.size > 1 && i % 2 == 1) 1f - pulse else pulse
            val halo = (r * (2.4f + 1.2f * wave)).coerceAtLeast(0.01f)
            drawCircle(
                Brush.radialGradient(listOf(tint.copy(alpha = 0.5f), Color.Transparent), center, halo),
                radius = halo, center = center,
            )
            drawCircle(tint, r, center)
        }
    }
}
