package com.kyotaah.dinozaki.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.VectorConverter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Where a finger is on a surface, smoothed by springs: [pos] is -1..1 from the centre,
 * [down] is how firmly it is touching. Both are read only in the draw phase.
 */
internal class FingerState {
    val pos = Animatable(Offset.Zero, Offset.VectorConverter)
    val down = Animatable(0f)
    /** What the last event said, kept apart from the animation: a quick tap lifts before the press animation even starts. */
    var engaged = false
}

@Composable
internal fun rememberFinger(): FingerState = remember { FingerState() }

/** Watches the finger without consuming anything, so taps and drags keep working. */
@Composable
internal fun Modifier.trackFinger(f: FingerState, enabled: Boolean): Modifier {
    if (!enabled) return this
    val scope = rememberCoroutineScope()
    return pointerInput(f) {
        try {
        awaitPointerEventScope {
            var held = false
            while (true) {
                // A finger that never reports its lift (the window changed under it, the gesture was taken over)
                // would leave the glow stuck on, so a held finger that goes quiet for a while is treated as lifted.
                val e = (if (held) withTimeoutOrNull(1800L) { awaitPointerEvent(PointerEventPass.Initial) }
                    else awaitPointerEvent(PointerEventPass.Initial))
                if (e == null) {
                    held = false
                    f.engaged = false
                    scope.launch { f.down.animateTo(0f, tween(220)) }
                    continue
                }
                val c = e.changes.firstOrNull { it.pressed }
                held = c != null
                if (c != null) {
                    val w = size.width.coerceAtLeast(1)
                    val h = size.height.coerceAtLeast(1)
                    val n = Offset(
                        ((c.position.x / w - 0.5f) * 2f).coerceIn(-1.4f, 1.4f),
                        ((c.position.y / h - 0.5f) * 2f).coerceIn(-1.4f, 1.4f),
                    )
                    scope.launch { f.pos.animateTo(n, spring(dampingRatio = 0.72f, stiffness = 750f)) }
                    if (!f.engaged) { f.engaged = true; scope.launch { f.down.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 650f)) } }
                } else if (f.engaged) {
                    f.engaged = false
                    // Let go: the surface wobbles back like a drop of liquid.
                    // The light fades without bouncing (a bounce kept it hanging on the pill); only its position wobbles.
                    scope.launch { f.down.animateTo(0f, tween(240)) }
                    scope.launch { f.pos.animateTo(Offset.Zero, spring(dampingRatio = 0.5f, stiffness = 320f)) }
                }
            }
        }
        } finally {
            // The surface left the screen or was rebuilt mid-touch: never keep the glow.
            f.engaged = false
            scope.launch(kotlinx.coroutines.NonCancellable) { f.down.snapTo(0f); f.pos.snapTo(Offset.Zero) }
        }
    }
}

/** A soft light under the fingertip; it slides with the finger and fades out when it lifts. */
internal fun Modifier.fingerLight(f: FingerState, enabled: Boolean, tint: Color = Color.White): Modifier {
    if (!enabled) return this
    return drawBehind {
        val d = f.down.value
        if (d <= 0.01f) return@drawBehind
        val p = f.pos.value
        val center = Offset((p.x / 2f + 0.5f) * size.width, (p.y / 2f + 0.5f) * size.height)
        val r = maxOf(size.height * 0.9f, size.width * 0.28f)
        drawCircle(
            Brush.radialGradient(
                listOf(tint.copy(alpha = 0.20f * d), tint.copy(alpha = 0.07f * d), Color.Transparent),
                center = center, radius = r,
            ),
            radius = r, center = center,
        )
    }
}
