package com.kyotaah.dinozaki.island

import android.media.AudioManager
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kyotaah.dinozaki.core.VideoPlayer
import com.kyotaah.dinozaki.core.formatDuration
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.data.SeekBarStyle
import kotlinx.coroutines.delay

private val VideoDim = Color.White.copy(alpha = 0.55f)

/**
 * The video card: picture, seekbar and controls. The lock button decides whether a tap outside the
 * card may hide it while the video plays; a paused video can always be hidden and waits inside.
 */
@Composable
internal fun VideoExpanded(ui: VideoPlayer.Ui) {
    val context = LocalContext.current
    var position by remember { mutableLongStateOf(VideoPlayer.positionMs()) }
    LaunchedEffect(ui.playing, ui.ended) {
        while (true) {
            position = VideoPlayer.positionMs()
            delay(if (ui.playing) 200L else 600L)
        }
    }
    val duration = ui.durationMs
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(ui.aspect.coerceIn(0.6f, 2.4f))
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .clickable { VideoPlayer.toggle() },
            contentAlignment = Alignment.Center,
        ) {
            // TextureView, not SurfaceView: it follows the card's clip, rounding and expand animation.
            AndroidView(
                factory = { context -> TextureView(context) },
                update = { view -> VideoPlayer.player?.setVideoTextureView(view) },
                onRelease = { view -> VideoPlayer.player?.clearVideoTextureView(view) },
                modifier = Modifier.fillMaxSize(),
            )
            if (!ui.playing || ui.error != null) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Icon(if (ui.ended) Icons.Rounded.Replay else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
            if (ui.error != null) {
                Column(Modifier.align(Alignment.BottomCenter).background(Color.Black.copy(alpha = 0.6f)).fillMaxWidth().padding(8.dp)) {
                    Text(ui.error, color = Color.White, fontSize = 12.sp, lineHeight = 15.sp)
                    if (ui.canOpenAsPage) Text(tr("Открыть как веб-страницу", "Open as a web page"), color = Color(0xFFB8D8FF),
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp).clickable { VideoPlayer.openWeb(context, ui.uri) })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(ui.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(formatDuration(position), color = VideoDim, fontSize = 11.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(36.dp))
            SeekBar(
                fraction = { if (duration > 0) position.toFloat() / duration else 0f },
                accessibleFraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                color = Color.White,
                enabled = duration > 0,
                style = SeekBarStyle.CLASSIC,
                onSeek = { f ->
                    val target = (f * duration).toLong()
                    position = target
                    VideoPlayer.seekTo(target)
                },
                modifier = Modifier.weight(1f),
            )
            Text(if (duration > 0) "−" + formatDuration((duration - position).coerceAtLeast(0L)) else "--:--",
                color = VideoDim, fontSize = 11.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(40.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            VideoButton(Icons.Rounded.Replay10) { VideoPlayer.skip(-10_000L) }
            VideoButton(if (ui.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, big = true) { VideoPlayer.toggle() }
            VideoButton(Icons.Rounded.Forward10) { VideoPlayer.skip(10_000L) }
            Box(
                Modifier.height(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))
                    .clickable { VideoPlayer.cycleSpeed() }.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(speedLabel(ui.speed), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            // Lit while the card is pinned open (outside taps ignored); tap to allow hiding again.
            VideoButton(if (ui.outsideHide) Icons.Rounded.LockOpen else Icons.Rounded.Lock, lit = !ui.outsideHide) {
                VideoPlayer.toggleOutsideHide()
            }
            VideoButton(Icons.Rounded.Close) { VideoPlayer.close() }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                ui.outsideHide -> tr("Касание мимо скрывает карточку, видео остаётся внутри", "Tapping outside hides the card; the video stays inside")
                ui.playing -> tr("Карточка закреплена, пока идёт видео. Замок включает скрытие касанием мимо", "Card stays open while the video plays. The lock turns on hiding by tapping outside")
                else -> tr("На паузе карточку можно скрыть касанием мимо, видео останется внутри", "Paused: tap outside to hide the card; the video stays inside")
            },
            color = VideoDim, fontSize = 11.sp, lineHeight = 14.sp,
        )
    }
}

private fun speedLabel(speed: Float): String =
    (if (speed == speed.toInt().toFloat()) speed.toInt().toString() else speed.toString()) + "×"

@Composable
private fun VideoButton(icon: ImageVector, big: Boolean = false, lit: Boolean = false, compact: Boolean = false, onClick: () -> Unit) {
    val size = if (big) 46.dp else if (compact) 38.dp else 38.dp
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(if (big) Color.White else if (lit) Color(0xFF78AFFF).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (big) Color.Black else if (lit) Color(0xFFB8D8FF) else Color.White, modifier = Modifier.size(if (big) 26.dp else 21.dp))
    }
}

/** A web page in a built-in browser view. The page's own player does the playing; the card adds back, reload, lock and close. */
@Composable
internal fun WebExpanded(ui: VideoPlayer.Ui) {
    val context = LocalContext.current
    // Page audio is the only playing signal available; it decides whether the card is pinned open.
    LaunchedEffect(Unit) {
        val audio = context.getSystemService(AudioManager::class.java)
        while (true) {
            VideoPlayer.setWebPlaying(audio?.isMusicActive == true)
            delay(700L)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.45f).clip(RoundedCornerShape(16.dp)).background(Color.Black)) {
            // Empty placeholder: the service puts the page's own window exactly over this area.
            Box(Modifier.fillMaxSize().onGloballyPositioned { VideoPlayer.webAnchor.value = it.boundsInWindow() })
            androidx.compose.runtime.DisposableEffect(Unit) { onDispose { VideoPlayer.webAnchor.value = null } }
        }
        ui.webStatus?.let { status ->
            Text(status, color = Color(0xFFFFD27A), fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(ui.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        val typing by VideoPlayer.webTyping.collectAsState()
        val landscape by VideoPlayer.fullscreenLandscape.collectAsState()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            // The reliable fallback for YouTube and other sites: hand the link to the real app or browser.
            VideoButton(Icons.AutoMirrored.Rounded.OpenInNew, compact = true) {
                runCatching {
                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(ui.uri))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            VideoButton(Icons.Rounded.Fullscreen, compact = true) { VideoPlayer.webExpanded.value = true }
            // Where a site's own fullscreen goes: lit = the whole screen, sideways; off = stays inside the card.
            VideoButton(Icons.Rounded.ScreenRotation, lit = landscape, compact = true) { VideoPlayer.setFullscreenLandscape(context, !landscape) }
            VideoButton(Icons.AutoMirrored.Rounded.ArrowBack, compact = true) { VideoPlayer.webView?.let { if (it.canGoBack()) it.goBack() } }
            VideoButton(Icons.Rounded.Refresh, compact = true) { VideoPlayer.webView?.reload() }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            // Typing: lets the page take keyboard focus; Back or a second tap turns it off again.
            VideoButton(Icons.Rounded.Keyboard, lit = typing, compact = true) { VideoPlayer.webTyping.value = !typing }
            VideoButton(Icons.Rounded.DesktopWindows, lit = ui.desktop, compact = true) { VideoPlayer.toggleDesktop(context) }
            VideoButton(if (ui.outsideHide) Icons.Rounded.LockOpen else Icons.Rounded.Lock, lit = !ui.outsideHide, compact = true) {
                VideoPlayer.toggleOutsideHide()
            }
            VideoButton(Icons.Rounded.Close, compact = true) { VideoPlayer.close() }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                ui.outsideHide -> tr("Касание мимо скрывает карточку, страница остаётся внутри", "Tapping outside hides the card; the page stays inside")
                ui.playing -> tr("Карточка закреплена, пока звучит страница. Замок включает скрытие касанием мимо", "Card stays open while the page plays sound. The lock turns on hiding by tapping outside")
                else -> tr("Тишина: карточку можно скрыть касанием мимо, страница останется внутри", "No sound: tap outside to hide the card; the page stays inside")
            },
            color = VideoDim, fontSize = 11.sp, lineHeight = 14.sp,
        )
    }
}
