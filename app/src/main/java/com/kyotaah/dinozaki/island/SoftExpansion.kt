package com.kyotaah.dinozaki.island

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.kyotaah.dinozaki.data.ExpandStyle
import com.kyotaah.dinozaki.data.IslandSettings
import kotlin.math.abs

internal val IslandSettings.softExpansion: Boolean
    get() = expandStyle == ExpandStyle.SOFT && !reduceEffects

internal val SoftExpansionEasing = CubicBezierEasing(0.18f, 0f, 0.22f, 1f)

internal fun softExpansionDurationMs(s: IslandSettings, resizing: Boolean): Int =
    if (resizing) animDurationMs(s) else animDurationMs(s) * 3 / 4

/**
 * A critically damped spring that settles in about [durationMs]: no overshoot, so a collapse can never
 * shrink through the capsule, and unlike a tween it keeps the velocity it had when it was interrupted,
 * so tapping again mid-animation carries on smoothly instead of restarting with a jolt.
 */
internal fun <T> interruptibleSpec(durationMs: Int): FiniteAnimationSpec<T> {
    // x(t) = 1 - (1 + wt)e^(-wt) is within 1% at wt ~ 6.64.
    val omega = 6.64f / (durationMs.coerceAtLeast(60) / 1000f)
    return spring(dampingRatio = 1f, stiffness = omega * omega)
}

internal fun <T> softExpansionSpec(s: IslandSettings, resizing: Boolean = true): FiniteAnimationSpec<T> =
    interruptibleSpec(softExpansionDurationMs(s, resizing))

/** Leave room around the calibrated camera. Near an edge, allow the card to grow away from it. */
internal fun softExpansionWidth(available: Int, offset: Int, minimum: Int): Int {
    val symmetric = available - 2 * abs(offset.coerceIn(-available, available))
    return maxOf(symmetric, minOf(available, minimum))
}

internal fun collapseSwipe(dx: Float, dy: Float, threshold: Float, rotation: Int): Boolean {
    return when (rotation) {
        -90 -> dx > threshold && abs(dx) > abs(dy)
        90 -> dx < -threshold && abs(dx) > abs(dy)
        else -> dy < -threshold && abs(dy) > abs(dx)
    }
}

internal fun screenVerticalGradient(rotation: Int, vararg stops: Pair<Float, Color>): Brush = when (rotation) {
    -90 -> Brush.linearGradient(*stops, start = Offset(Float.POSITIVE_INFINITY, 0f), end = Offset.Zero)
    90 -> Brush.horizontalGradient(*stops)
    else -> Brush.verticalGradient(*stops)
}

internal fun screenToCameraPosition(position: Offset, rotation: Int): Offset = when (rotation) {
    -90 -> Offset(1f - position.y, position.x)
    90 -> Offset(position.y, 1f - position.x)
    else -> position
}

/** Lay out controls in screen axes while the outer surface grows in camera-relative axes. */
internal fun Modifier.uprightSideCard(rotation: Int): Modifier = layout { measurable, constraints ->
    val card = measurable.measure(Constraints(
        minWidth = constraints.minHeight,
        maxWidth = constraints.maxHeight,
        minHeight = constraints.minWidth,
        maxHeight = constraints.maxWidth,
    ))
    layout(card.height, card.width) {
        card.placeWithLayer(
            x = if (rotation < 0) card.height else 0,
            y = if (rotation > 0) card.width else 0,
        ) {
            rotationZ = -rotation.toFloat()
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}
