package com.akira.island.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Word-level lyric styles. [head] is the karaoke head as a character offset into [text]; it is read
 * inside derived state so the line recomposes only when the lit word changes, not every frame.
 */
@Composable
internal fun LitWordsLine(text: String, head: () -> Float, glow: Boolean, accent: Color) {
    val lit by remember(text) {
        derivedStateOf {
            val h = head()
            if (h <= 0f || text.isEmpty()) 0
            else {
                val i = h.toInt().coerceAtMost(text.length - 1)
                val space = text.indexOf(' ', i)
                if (space < 0) text.length else space
            }
        }
    }
    val shadow = if (glow) Shadow(accent.copy(alpha = 0.95f), Offset.Zero, 26f) else null
    val annotated = remember(text, lit, glow, accent) {
        buildAnnotatedString {
            append(text)
            if (lit > 0) addStyle(SpanStyle(color = Color.White, shadow = shadow), 0, lit)
            if (lit < text.length) addStyle(SpanStyle(color = Color.White.copy(alpha = 0.32f)), lit, text.length)
        }
    }
    Text(
        annotated,
        fontSize = 14.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 5,
        overflow = TextOverflow.Clip,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** One big word at a time that pops in as it is sung. */
@Composable
internal fun PopWordLine(text: String, head: () -> Float, accent: Color) {
    val words = remember(text) { Regex("\\S+").findAll(text).map { it.value to it.range.first }.toList() }
    val index by remember(text) {
        derivedStateOf {
            val h = head().toInt()
            words.indexOfLast { it.second <= h }.coerceAtLeast(0)
        }
    }
    val word = words.getOrNull(index)?.first ?: text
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
            modifier = Modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
        )
    }
}

/** Characters appear as they are sung; the next one is tinted like a cursor. Unsung text keeps its space. */
@Composable
internal fun TypewriterLine(text: String, head: () -> Float, accent: Color) {
    val typed by remember(text) { derivedStateOf { head().toInt().coerceIn(0, text.length) } }
    val annotated = remember(text, typed, accent) {
        buildAnnotatedString {
            append(text)
            if (typed > 0) addStyle(SpanStyle(color = Color.White), 0, typed)
            if (typed < text.length) {
                addStyle(SpanStyle(color = accent, fontWeight = FontWeight.ExtraBold), typed, typed + 1)
                if (typed + 1 < text.length) addStyle(SpanStyle(color = Color.Transparent), typed + 1, text.length)
            }
        }
    }
    Text(
        annotated,
        fontSize = 14.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 5,
        overflow = TextOverflow.Clip,
        modifier = Modifier.fillMaxWidth(),
    )
}
