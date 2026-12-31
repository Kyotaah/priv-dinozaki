package com.kyotaah.dinozaki.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One big word at a time that pops in; the sweep fill runs through the word as it is sung. */
@Composable
internal fun PopWordLine(text: String, head: () -> Float, accent: Color, wave: Boolean) {
    val words = remember(text) { Regex("\\S+").findAll(text).map { it.value to it.range.first }.toList() }
    val index by remember(text) {
        derivedStateOf {
            val h = head().toInt()
            words.indexOfLast { it.second <= h }.coerceAtLeast(0)
        }
    }
    val word = words.getOrNull(index)?.first ?: text
    val wordStart = words.getOrNull(index)?.second ?: 0
    val mask = remember { LyricSweepMask() }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(index, text) {
        pop.snapTo(0.78f)
        pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f))
    }
    Box(Modifier.fillMaxWidth().height(46.dp), contentAlignment = Alignment.Center) {
        Text(
            word,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center,
            fontSize = if (word.length > 12) 21.sp else 29.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            style = TextStyle(shadow = Shadow(accent.copy(alpha = 0.8f), Offset.Zero, 24f)),
            onTextLayout = { mask.layout = it },
            modifier = Modifier
                .glowBleed(24.dp)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                    if (wave) compositingStrategy = CompositingStrategy.Offscreen
                }
                .padding(24.dp)
                .then(if (!wave) Modifier else Modifier.drawWithContent {
                    drawContent()
                    val local = (head() - wordStart).coerceAtLeast(0f)
                    if (local < word.length) {
                        drawIntoCanvas { mask.draw(it.nativeCanvas, local, 6.dp.toPx(), 2.dp.toPx()) }
                    }
                }),
        )
    }
}

