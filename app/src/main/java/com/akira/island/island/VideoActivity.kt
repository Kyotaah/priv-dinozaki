package com.akira.island.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.Notice
import com.akira.island.core.Tints
import com.akira.island.core.tr
import androidx.compose.runtime.getValue
import com.akira.island.data.IslandSettings

/** A soft dot that breathes: blue while a video plays, amber while it waits, paused, behind the put-away card. */
@Composable
internal fun PulseDot(playing: Boolean, size: Dp) {
    val transition = rememberInfiniteTransition(label = "videoDot")
    val t by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(if (playing) 1400 else 1100, easing = LinearEasing), RepeatMode.Restart),
        label = "videoDotPulse",
    )
    val color = if (playing) Tints.Blue else Tints.Orange
    Canvas(Modifier.size(size * 2f)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = size.toPx() / 2f
        // The ring grows and fades, the core stays put.
        drawCircle(color.copy(alpha = (1f - t) * 0.55f), radius = r * (1f + t * 1.1f), center = c)
        drawCircle(color, radius = r, center = c)
    }
}

@Composable
internal fun VideoCompactLabel(playing: Boolean) {
    Text(
        if (playing) tr("Видео", "Video") else tr("Пауза", "Paused"),
        color = if (playing) Tints.Blue else Tints.Orange,
        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
    )
}

/** A notice that slides in under the open video or music card, then goes when the notice expires. */
@Composable
internal fun UnderCardNotice(n: Notice, s: IslandSettings, body: () -> Rect) {
    val show = remember(n.id) { Animatable(0f) }
    LaunchedEffect(n.id) { show.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f)) }
    val message = n.message
    val title = message?.appName ?: n.title
    val text = message?.text ?: n.state ?: n.caption
    Box(
        Modifier.fillMaxWidth().offset {
            val b = body()
            IntOffset(0, (b.bottom + 8.dp.toPx()).toInt())
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            Modifier
                .graphicsLayer {
                    alpha = show.value.coerceIn(0f, 1f)
                    translationY = (1f - show.value) * -18.dp.toPx()
                    val k = 0.92f + 0.08f * show.value
                    scaleX = k; scaleY = k
                }
                .widthIn(max = 340.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(islandFill(s).copy(alpha = 1f))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val picture = message?.avatar ?: message?.appIcon ?: n.appIcon
            if (picture != null) {
                Image(picture, null, Modifier.size(30.dp).clip(CircleShape))
            } else {
                Icon(n.icon, null, tint = n.tint, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f, fill = false)) {
                if (title.isNotBlank()) Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!text.isNullOrBlank()) Text(text, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
