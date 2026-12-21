package com.akira.island.island

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import com.akira.island.core.MediaInfo
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val PlayerBackdropDark = Color(0xFF110E18)

internal data class PlayerGradientColors(val main: Color, val highlight: Color)
internal data class PlayerLightTouch(
    val position: Offset = Offset(0.5f, 0.5f),
    val pressed: Boolean = false,
    val releasedAtMs: Long? = null,
) {
    fun release(nowMs: Long): PlayerLightTouch =
        if (pressed) copy(pressed = false, releasedAtMs = nowMs) else this
}

internal fun playerTouchStrength(touch: PlayerLightTouch, nowMs: Long, fadeMs: Int): Float {
    if (touch.pressed) return 1f
    val release = touch.releasedAtMs ?: return 0f
    val remaining = (1f - (nowMs - release).toFloat() / fadeMs).coerceIn(0f, 1f)
    return remaining * remaining * (3f - 2f * remaining)
}

internal fun playerTouchPosition(position: Offset, bounds: IntSize): Offset = Offset(
    (position.x / bounds.width.coerceAtLeast(1)).coerceIn(0f, 1f),
    (position.y / bounds.height.coerceAtLeast(1)).coerceIn(0f, 1f),
)

internal fun playerAmbientPosition(timeMs: Long): Offset {
    val phase = (timeMs % 8_000L) * (2 * PI / 8_000)
    return Offset(0.60f + 0.23f * cos(phase).toFloat(), 0.78f + 0.17f * sin(phase).toFloat())
}

internal fun playerGradientColors(accent: Color, secondary: Color?, vivid: Float = 0f): PlayerGradientColors {
    val base = accent.takeUnless { it == Color.Unspecified } ?: Color(0xFFC6C3F7)
    val glow = secondary?.takeUnless { it == Color.Unspecified } ?: lerp(base, Color(0xFFFF7594), 0.44f)
    return PlayerGradientColors(
        darkenForPlayer(vividColor(base, vivid), 0.60f + 0.34f * vivid, 0.18f + 0.15f * vivid),
        darkenForPlayer(vividColor(glow, vivid), 0.62f + 0.36f * vivid, 0.18f + 0.15f * vivid),
    )
}

/** Pushes a colour towards a richer, more saturated version of itself; 0 leaves it unchanged. */
internal fun vividColor(color: Color, vivid: Float): Color {
    if (vivid <= 0f || color == Color.Unspecified) return color
    val srgb = color.convert(ColorSpaces.Srgb)
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb((srgb.red * 255).toInt(), (srgb.green * 255).toInt(), (srgb.blue * 255).toInt()), hsv)
    hsv[1] = (hsv[1] * (1f + 0.6f * vivid) + 0.08f * vivid).coerceIn(0f, 1f)
    hsv[2] = (hsv[2] + 0.25f * vivid).coerceIn(0f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv)).copy(alpha = color.alpha)
}

private fun darkenForPlayer(color: Color, peakLimit: Float, lumaCap: Float = 0.18f): Color {
    val srgb = color.convert(ColorSpaces.Srgb)
    val peak = maxOf(srgb.red, srgb.green, srgb.blue)
    val scale = peakLimit / peak.coerceAtLeast(0.22f)
    val tint = lerp(PlayerBackdropDark, Color(srgb.red * scale, srgb.green * scale, srgb.blue * scale), 0.90f)
    val luminance = tint.luminance()
    if (luminance <= lumaCap) return tint

    // Scale in linear light so vivid colors keep their hue while white playback controls stay legible.
    val linear = tint.convert(ColorSpaces.LinearSrgb)
    val dim = lumaCap / luminance
    return Color(linear.red * dim, linear.green * dim, linear.blue * dim,
        colorSpace = ColorSpaces.LinearSrgb).convert(ColorSpaces.Srgb)
}

/**
 * Painted inside the island, above its fill and below its content and outline.
 * The glass version stays translucent. The cached brushes change only with color or size.
 */
@Composable
internal fun playerGradient(
    media: MediaInfo?,
    glass: Boolean,
    animated: Boolean,
    rotation: Int = 0,
    vivid: Float = 0f,
): Modifier {
    val colors = remember(media?.accent, media?.artworkSecondaryAccent, vivid) {
        media?.let { playerGradientColors(it.accent, it.artworkSecondaryAccent, vivid) }
    }
    val duration = if (colors == null) 170 else 340
    val spec = if (animated) tween<Color>(duration) else snap<Color>()
    val main = animateColorAsState(
        colors?.main?.copy(alpha = if (glass) 0.52f else 0.87f) ?: Color.Transparent,
        spec,
        label = "player gradient",
    )
    val highlight = animateColorAsState(
        colors?.highlight?.copy(alpha = if (glass) 0.40f else 0.78f) ?: Color.Transparent,
        spec,
        label = "player gradient highlight",
    )
    val visible by remember(main, highlight) {
        derivedStateOf { main.value.alpha > 0.001f || highlight.value.alpha > 0.001f }
    }
    if (!visible && colors == null) return Modifier

    val time = rememberFxClock(animated && media?.playing == true)
    return Modifier.drawWithCache {
        val base = main.value
        val glow = highlight.value
        val vertical = screenVerticalGradient(rotation,
            0f to PlayerBackdropDark.copy(alpha = base.alpha * 0.12f),
            0.24f to PlayerBackdropDark.copy(alpha = base.alpha * 0.18f),
            0.54f to base.copy(alpha = base.alpha * 0.58f),
            0.80f to base,
            1f to lerp(base, glow, 0.55f),
        )
        val radius = maxOf(1f, size.width * 0.67f, size.height * 0.65f)
        val halo = Brush.radialGradient(
            0f to glow.copy(alpha = glow.alpha),
            0.55f to glow.copy(alpha = glow.alpha * 0.42f),
            1f to glow.copy(alpha = 0f),
            center = Offset.Zero,
            radius = radius,
        )
        onDrawBehind {
            drawRect(vertical)
            val center = screenToCameraPosition(playerAmbientPosition(time.value), rotation)
            translate(size.width * center.x, size.height * center.y) {
                drawCircle(halo, center = Offset.Zero, radius = radius, alpha = 0.69f)
            }
        }
    }
}

/** Draws the local response over the shaded background and underneath playback controls. */
@Composable
internal fun Modifier.playerTouchHighlight(
    media: MediaInfo,
    touch: State<PlayerLightTouch>,
    reduceEffects: Boolean,
): Modifier {
    val accent = media.artworkSecondaryAccent?.takeUnless { it == Color.Unspecified }
        ?: media.accent.takeUnless { it == Color.Unspecified } ?: Color(0xFFC6C3F7)
    val glow = remember(accent) { darkenForPlayer(lerp(accent, Color(0xFFADA5EE), 0.52f), 0.68f) }
    val fadeMs = if (reduceEffects) 200 else 560
    val releasedAt by remember(touch) { derivedStateOf { touch.value.releasedAtMs } }
    var fading by remember { mutableStateOf(false) }
    LaunchedEffect(releasedAt, fadeMs) {
        fading = releasedAt != null
        if (fading) {
            delay(fadeMs.toLong())
            fading = false
        }
    }
    val frame = rememberFxClock(fading)
    return drawWithCache {
        val radius = maxOf(1f, size.width * 0.56f, size.height * 0.76f)
        val brush = Brush.radialGradient(
            0f to glow.copy(alpha = 0.92f),
            0.42f to glow.copy(alpha = 0.52f),
            1f to glow.copy(alpha = 0f),
            center = Offset.Zero,
            radius = radius,
        )
        onDrawBehind {
            val point = touch.value
            // Use a draw-phase frame read so even a tap completed before recomposition still lights up.
            val now = frame.value.let { SystemClock.uptimeMillis() }
            val strength = playerTouchStrength(point, now, fadeMs)
            if (strength > 0f) {
                translate(size.width * point.position.x, size.height * point.position.y) {
                    drawCircle(brush, center = Offset.Zero, radius = radius, alpha = strength)
                }
            }
        }
    }
}

/** Observe the touch before child recognizers handle it. Buttons, seeking and island swipes retain ownership. */
internal fun Modifier.trackPlayerLight(touch: MutableState<PlayerLightTouch>) = pointerInput(touch) {
    awaitPointerEventScope {
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val finger = event.changes.firstOrNull { it.pressed }
                touch.value = if (finger != null) {
                    PlayerLightTouch(playerTouchPosition(finger.position, size), pressed = true)
                } else {
                    touch.value.release(SystemClock.uptimeMillis())
                }
            }
        } finally {
            touch.value = touch.value.release(SystemClock.uptimeMillis())
        }
    }
}

/** Colours for the ambient glow: the artwork's own two accents, two neighbours on the colour wheel and a pale rim. */
internal fun ambientGlowPalette(accent: Color, secondary: Color?, vivid: Float): List<Color> {
    val a = vividColor(accent.takeUnless { it == Color.Unspecified } ?: Color(0xFFC6C3F7), 0.35f + 0.65f * vivid)
    val b = vividColor(secondary?.takeUnless { it == Color.Unspecified } ?: shiftHue(a, 38f), 0.35f + 0.65f * vivid)
    return listOf(a, b, shiftHue(a, -34f), shiftHue(b, 30f), lerp(a, Color.White, 0.62f))
}

private fun shiftHue(color: Color, degrees: Float): Color {
    val srgb = color.convert(ColorSpaces.Srgb)
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb((srgb.red * 255).toInt(), (srgb.green * 255).toInt(), (srgb.blue * 255).toInt()), hsv)
    hsv[0] = (hsv[0] + degrees + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * "Ambient light" behind the music card: a deep black card with soft, album-coloured light welling up from the bottom edge.
 * Several blurred colour blobs drift sideways, and the glow rises and falls with the music (real audio level when
 * live beats are on, a gentle breathing otherwise). Cached brushes; only translations change per frame.
 */
@Composable
internal fun ambientGlow(media: MediaInfo?, glass: Boolean, animated: Boolean, vivid: Float): Modifier {
    if (media == null) return Modifier
    val palette = remember(media.accent, media.artworkSecondaryAccent, vivid) {
        ambientGlowPalette(media.accent, media.artworkSecondaryAccent, vivid)
    }
    val playing = media.playing
    val time = rememberFxClock(animated && playing)
    val energy = remember { floatArrayOf(0.35f) }
    return Modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val blobRadius = floatArrayOf(0.58f, 0.52f, 0.5f, 0.46f, 0.7f).map { it * maxOf(w, h * 1.4f) }
        val brushes = palette.mapIndexed { i, c ->
            val r = blobRadius[i]
            Brush.radialGradient(
                0f to c.copy(alpha = 0.95f), 0.5f to c.copy(alpha = 0.42f), 1f to c.copy(alpha = 0f),
                center = Offset.Zero, radius = r,
            )
        }
        val rim = Brush.verticalGradient(
            0f to Color.Transparent,
            0.62f to Color.Transparent,
            1f to lerp(palette[0], Color.White, 0.55f).copy(alpha = if (glass) 0.55f else 0.85f),
        )
        val base = PlayerBackdropDark.copy(alpha = if (glass) 0.40f else 0.93f)
        val speeds = floatArrayOf(0.00031f, -0.00042f, 0.00052f, -0.00027f, 0.00036f)
        val phases = floatArrayOf(0f, 1.7f, 3.1f, 4.4f, 5.6f)
        val homes = floatArrayOf(0.08f, 0.30f, 0.52f, 0.76f, 0.5f)
        onDrawBehind {
            drawRect(base)
            val t = time.value.toFloat()
            val live = com.akira.island.service.LiveBeat.active.value
            val target = when {
                !playing -> 0.18f
                live -> (0.25f + com.akira.island.service.LiveBeat.level() * 1.1f + com.akira.island.service.LiveBeat.pulse() * 0.35f).coerceIn(0f, 1f)
                else -> 0.5f + 0.3f * sin(t * 0.0021f) + 0.2f * sin(t * 0.0057f + 1f)
            }
            // Rises quickly on a beat and settles slowly, like a light with some weight.
            val e = energy[0] + (target - energy[0]) * (if (target > energy[0]) 0.35f else 0.08f)
            energy[0] = e
            val alpha = if (glass) 0.62f else 1f
            for (i in brushes.indices) {
                val wave = 0.75f + 0.25f * sin(t * (0.0009f + i * 0.00018f) + phases[i])
                val cx = w * (homes[i] + 0.10f * sin(t * speeds[i] * 6.28f + phases[i]))
                val rise = (0.12f + 0.30f * e) * wave
                val cy = h * (1.06f - rise - (if (i == 4) 0f else 0.04f * i.coerceAtMost(2)))
                translate(cx, cy) {
                    drawCircle(brushes[i], center = Offset.Zero, radius = blobRadius[i] * (0.85f + 0.3f * e), alpha = alpha * (0.7f + 0.3f * e))
                }
            }
            drawRect(rim)
        }
    }
}
