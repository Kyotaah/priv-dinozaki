package com.kyotaah.dinozaki.island

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * The "gooey" neck between two circles (Sato's metaball construction). Returns 16 floats:
 * p1a, c1a, c2a, p2a (first curve), p2b, c1b, c2b, p1b (second curve), each as x, y; or null when the
 * circles are too far apart or one contains the other, so no neck exists. A neck vanishes smoothly as
 * [maxDistance] is approached, which is what makes the blobs look like they pinch off.
 */
internal fun metaballBridge(
    x1: Float, y1: Float, r1: Float, x2: Float, y2: Float, r2: Float,
    maxDistance: Float, v: Float = 0.5f, handleRate: Float = 2.4f,
): FloatArray? {
    if (r1 <= 0f || r2 <= 0f) return null
    val d = hypot(x2 - x1, y2 - y1)
    if (d > maxDistance || d <= abs(r1 - r2)) return null
    val u1: Float
    val u2: Float
    if (d < r1 + r2) {
        u1 = acos(((r1 * r1 + d * d - r2 * r2) / (2f * r1 * d)).coerceIn(-1f, 1f))
        u2 = acos(((r2 * r2 + d * d - r1 * r1) / (2f * r2 * d)).coerceIn(-1f, 1f))
    } else {
        u1 = 0f
        u2 = 0f
    }
    val base = atan2(y2 - y1, x2 - x1)
    val spread = acos(((r1 - r2) / d).coerceIn(-1f, 1f))
    val a1a = base + u1 + (spread - u1) * v
    val a1b = base - u1 - (spread - u1) * v
    val a2a = base + PI.toFloat() - u2 - (PI.toFloat() - u2 - spread) * v
    val a2b = base - PI.toFloat() + u2 + (PI.toFloat() - u2 - spread) * v
    val p1ax = x1 + r1 * cos(a1a); val p1ay = y1 + r1 * sin(a1a)
    val p1bx = x1 + r1 * cos(a1b); val p1by = y1 + r1 * sin(a1b)
    val p2ax = x2 + r2 * cos(a2a); val p2ay = y2 + r2 * sin(a2a)
    val p2bx = x2 + r2 * cos(a2b); val p2by = y2 + r2 * sin(a2b)
    var rate = min(v * handleRate, hypot(p1ax - p2ax, p1ay - p2ay) / (r1 + r2))
    rate *= min(1f, d * 2f / (r1 + r2))
    val h1 = r1 * rate
    val h2 = r2 * rate
    val q = (PI / 2).toFloat()
    return floatArrayOf(
        p1ax, p1ay,
        p1ax + h1 * cos(a1a - q), p1ay + h1 * sin(a1a - q),
        p2ax + h2 * cos(a2a + q), p2ay + h2 * sin(a2a + q),
        p2ax, p2ay,
        p2bx, p2by,
        p2bx + h2 * cos(a2b - q), p2by + h2 * sin(a2b - q),
        p1bx + h1 * cos(a1b + q), p1by + h1 * sin(a1b + q),
        p1bx, p1by,
    )
}
