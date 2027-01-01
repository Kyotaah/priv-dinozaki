package com.kyotaah.drizaki.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch

/** iOS press feedback: the pressed view fades to 70% opacity. No ripple. */
internal object IosPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = -1

    private class PressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private var alpha by mutableFloatStateOf(1f)
        private val anim = Animatable(1f)

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect { interaction ->
                    val target = when (interaction) {
                        is PressInteraction.Press -> 0.7f
                        is PressInteraction.Release, is PressInteraction.Cancel -> 1f
                        else -> return@collect
                    }
                    launch { anim.animateTo(target, tween(if (target < 1f) 60 else 180)) { alpha = value } }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            if (alpha >= 0.999f) {
                drawContent()
            } else {
                drawIntoCanvas { canvas ->
                    val paint = Paint().apply { this.alpha = this@PressNode.alpha }
                    canvas.saveLayer(size.toRect(), paint)
                    drawContent()
                    canvas.restore()
                }
            }
        }
    }
}

internal val IosIndication: Indication = IosPressIndication
