package com.kyotaah.drizaki.ui

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/**
 * Frosted-glass bars (Telegram / iOS style): the page is recorded into one layer; each bar
 * redraws that layer blurred behind itself, so scrolling content shows through the glass.
 */
internal class GlassBackdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

internal val LocalGlassBackdrop = compositionLocalOf<GlassBackdrop?> { null }

@Composable
internal fun rememberGlassBackdrop(): GlassBackdrop = GlassBackdrop(rememberGraphicsLayer()).let { remember { it } }

/** Marks the page content that glass bars blur. Fill the whole screen. */
internal fun Modifier.glassSource(backdrop: GlassBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/** A translucent bar that blurs what is behind it. Below Android 12 it falls back to a denser tint. */
@Composable
internal fun Modifier.glassBar(
    shape: Shape,
    tint: Color = Ui.Nav,
    blurPx: Float = 40f,
    hairline: Color = Color.White.copy(alpha = 0.08f),
    tintAlpha: Float = 0.55f,
): Modifier {
    val backdrop = LocalGlassBackdrop.current
    val blur = backdrop != null && Build.VERSION.SDK_INT >= 31
    val blurLayer = rememberGraphicsLayer()
    var pos by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { pos = it.positionInRoot() }
        .drawWithContent {
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply {
                when (outline) {
                    is Outline.Rectangle -> addRect(outline.rect)
                    is Outline.Rounded -> addRoundRect(outline.roundRect)
                    is Outline.Generic -> addPath(outline.path)
                }
            }
            clipPath(path) {
                if (blur && backdrop != null) {
                    blurLayer.renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                    blurLayer.record {
                        translate(backdrop.origin.x - pos.x, backdrop.origin.y - pos.y) { drawLayer(backdrop.layer) }
                    }
                    drawLayer(blurLayer)
                    drawRect(tint.copy(alpha = tintAlpha))
                } else {
                    drawRect(tint.copy(alpha = 0.94f))
                }
            }
            drawPath(path, hairline, style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
            drawContent()
        }
}
