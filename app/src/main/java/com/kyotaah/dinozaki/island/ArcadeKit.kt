package com.kyotaah.dinozaki.island

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import kotlin.random.Random

internal val ArcadeBase = Color(0xFF0B1020)
internal val ArcadeSurface = Color(0xFF151D31)
internal val ArcadeSurfaceLight = Color(0xFF202B43)
internal val ArcadeText = Color(0xFFF5F7FF)
internal val ArcadeMuted = Color(0xFF9BAAC4)
internal val ArcadeMint = Color(0xFF74F0C0)
internal val ArcadeBlue = Color(0xFF73A8FF)
internal val ArcadeViolet = Color(0xFFB58BFF)
internal val ArcadeOrange = Color(0xFFFFB36B)
internal val ArcadePink = Color(0xFFFF7BAC)
internal val ArcadeGold = Color(0xFFFFD86B)
internal val ArcadeRed = Color(0xFFFF7A6B)

/** A personal best that survives the process. [lowerIsBetter] is for times, where 0 means "none yet". */
internal class BestScore(private val prefs: SharedPreferences, private val key: String, private val lowerIsBetter: Boolean = false) {
    var value by mutableIntStateOf(prefs.getInt(key, 0))
        private set

    /** Returns true when [score] is a new best. */
    fun submit(score: Int): Boolean {
        val better = if (lowerIsBetter) score > 0 && (value == 0 || score < value) else score > value
        if (better) {
            value = score
            prefs.edit().putInt(key, score).apply()
        }
        return better
    }
}

@Composable
internal fun rememberBest(key: String, lowerIsBetter: Boolean = false): BestScore {
    val context = LocalContext.current
    return remember(key) {
        BestScore(context.applicationContext.getSharedPreferences("arcade", Context.MODE_PRIVATE), key, lowerIsBetter)
    }
}

/** Runs [onFrame] with the seconds since the last frame while [active]; stops cleanly when it turns false. */
@Composable
internal fun GameLoop(active: Boolean, onFrame: (Float) -> Unit) {
    val latest = rememberUpdatedState(onFrame)
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var previous = 0L
        while (true) {
            withFrameNanos { frame ->
                val dt = if (previous == 0L) 0.016f else ((frame - previous) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                previous = frame
                latest.value(dt)
            }
        }
    }
}

internal class ArcadeSpark(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    var life: Float, val maxLife: Float, val color: Color, val size: Float,
)

/** Cheap confetti shared by every game. Positions are in dp. */
internal class Sparks {
    private val list = ArrayList<ArcadeSpark>()

    fun burst(x: Float, y: Float, count: Int, color: Color, speed: Float = 140f, size: Float = 2.4f, life: Float = 0.6f) {
        repeat(count) {
            val angle = Random.nextFloat() * 6.2831855f
            val v = speed * (0.35f + Random.nextFloat() * 0.65f)
            list += ArcadeSpark(x, y, kotlin.math.cos(angle) * v, kotlin.math.sin(angle) * v, 0f,
                life * (0.7f + Random.nextFloat() * 0.6f), color, size * (0.6f + Random.nextFloat() * 0.8f))
        }
        if (list.size > 220) list.subList(0, list.size - 220).clear()
    }

    fun step(dt: Float, gravity: Float = 260f) {
        val it = list.iterator()
        while (it.hasNext()) {
            val s = it.next()
            s.life += dt
            if (s.life >= s.maxLife) { it.remove(); continue }
            s.vy += gravity * dt
            s.x += s.vx * dt
            s.y += s.vy * dt
        }
    }

    val active get() = list.isNotEmpty()

    fun clear() = list.clear()

    fun draw(scope: DrawScope) = with(scope) {
        for (s in list) {
            val a = (1f - s.life / s.maxLife).coerceIn(0f, 1f)
            drawCircle(s.color.copy(alpha = a), s.size * density, Offset(s.x * density, s.y * density))
        }
    }
}

internal fun lerpColor(a: Color, b: Color, t: Float): Color = androidx.compose.ui.graphics.lerp(a, b, t.coerceIn(0f, 1f))
