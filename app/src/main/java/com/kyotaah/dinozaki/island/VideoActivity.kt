package com.kyotaah.dinozaki.island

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
import com.kyotaah.dinozaki.core.Notice
import com.kyotaah.dinozaki.core.Tints
import com.kyotaah.dinozaki.core.tr
import androidx.compose.runtime.getValue
import com.kyotaah.dinozaki.data.IslandSettings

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
