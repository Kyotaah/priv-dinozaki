package com.kyotaah.dinozaki.island

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.kyotaah.dinozaki.core.GlassTilt
import com.kyotaah.dinozaki.core.glassBodyDensity
import com.kyotaah.dinozaki.data.IslandSettings
import com.kyotaah.dinozaki.data.resolveOutline

/** Shared by the overlay and local previews: fill, glass, gradient, border and shadow. */
fun Modifier.islandSurface(
    s: IslandSettings,
    card: Boolean,
    shape: Shape,
    accent: Color? = null,
    tilt: () -> GlassTilt = { GlassTilt.Zero },
    sheen: () -> Float = { -1f },
    artworkBackdrop: Modifier = Modifier,
    touchHighlight: Modifier = Modifier,
    rotation: Int = 0,
    transient: Boolean = false,
): Modifier {
    val outline = s.resolveOutline(card)
    val base = Color(if (card && s.expandedColorEnabled) s.expandedColor else s.color)
    val fill = base.copy(alpha = base.alpha * s.islandOpacity.coerceIn(20, 100) / 100f)
    val material = s.materialFor(card)
    val usesGlass = s.usesBackdropBlur(card)
    val glassOpacity = s.glassOpacityFor(card) / 100f
    val balance = if (outline.fromActivity && accent != null && s.glowBalance) glowBalance(accent, compact = !card) else 1f
    val color = (if (outline.fromActivity) accent ?: Color(outline.color) else Color(outline.color)).let {
        it.copy(alpha = it.alpha * outline.opacity / 100f * balance)
    }
    val edgeShift = when (rotation) {
        -90 -> 3
        90 -> 1
        else -> 0
    }
    fun widthAt(edge: Int) = outline.edges[(edge + edgeShift) % 4].dp
    // During card resizing, avoid the multi-pass shadow and full optical shader. The frosted fallback
    // keeps a translucent glass surface while the bounds are changing, then the full material returns.
    val shadow = if (!transient && (s.shadow || usesGlass) && !s.reduceEffects) {
        val elevation = if (usesGlass) 6.dp else 10.dp
        val alpha = if (usesGlass) base.alpha * glassBodyDensity(glassOpacity) else fill.alpha
        if (alpha < 1f) Modifier.outsideSurfaceShadow(shape, elevation)
        else Modifier.shadow(elevation, shape, clip = false)
    } else Modifier
    return this
        .then(shadow)
        .clip(shape)
        .then(when (material) {
            com.kyotaah.dinozaki.data.IslandMaterial.GLASS -> if (transient) {
                Modifier.frostedSurface(shape, base, glassOpacity)
            } else Modifier.glassSurface(shape, base, glassOpacity,
                tilt = { if (s.reduceEffects) GlassTilt.Zero else tilt() },
                sheen = { if (s.reduceEffects) -1f else sheen() })
            com.kyotaah.dinozaki.data.IslandMaterial.FROSTED -> Modifier.frostedSurface(shape, base, glassOpacity)
            com.kyotaah.dinozaki.data.IslandMaterial.PLAIN -> Modifier.background(fill)
        })
        .then(artworkBackdrop)
        .then(if (s.bottomGradient > 0) Modifier.background(screenVerticalGradient(rotation,
            0f to Color.Transparent, 1f to Color.Black.copy(alpha = s.bottomGradient.coerceIn(0, 80) / 100f))) else Modifier)
        .then(touchHighlight)
        .then(if (outline.visible) Modifier.islandEdgeOutline(shape, color, widthAt(0), widthAt(1), widthAt(2), widthAt(3)) else Modifier)
}
