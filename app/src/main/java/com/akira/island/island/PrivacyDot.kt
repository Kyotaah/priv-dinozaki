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
    if (use == null || !use.active) return this
    val pulse = if (animate) {
        rememberInfiniteTransition(label = "privacy").animateFloat(
            0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse), label = "dot",
        ).value
    } else 0.5f
    val tint = use.tint
    return drawWithContent {
        drawContent()
        val r = 3.5.dp.toPx()
        val center = if (card) Offset(size.width - 16.dp.toPx(), 16.dp.toPx())
        else Offset(size.width + 8.dp.toPx(), size.height / 2f)
        val halo = r * (2.4f + 1.2f * pulse)
        drawCircle(
            Brush.radialGradient(listOf(tint.copy(alpha = 0.5f), Color.Transparent), center, halo),
            radius = halo, center = center,
        )
        drawCircle(tint, r, center)
    }
}
