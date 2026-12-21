package com.akira.island.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.akira.island.core.Controls
import com.akira.island.core.IslandBus
import com.akira.island.core.MediaInfo
import com.akira.island.core.formatDuration
import com.akira.island.core.tr
import com.akira.island.data.IslandSettings
import com.akira.island.data.SeekBarStyle
import com.akira.island.data.LyricsStyle
import com.akira.island.island.SmoothKaraokeText
import com.akira.island.data.SettingsRepo
import com.akira.island.island.ROOM_PRESETS
import com.akira.island.island.RoundButton
import com.akira.island.island.SeekBar
import com.akira.island.island.ambientGlowPalette
import com.akira.island.island.rememberPlaybackTimeline
import kotlinx.coroutines.delay
import java.lang.ref.WeakReference

/**
 * The Lyrics Room: a landscape full-screen page. The song's artwork, details, controls and seekbar sit on the left,
 * the lyrics on the right, over a background you choose. While it is open the island's idle card shows the room settings.
 */
class RoomActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = WeakReference(this)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        }
        IslandBus.lyricsRoom.value = true
        setContent { RoomScreen() }
    }

    override fun onDestroy() {
        IslandBus.lyricsRoom.value = false
        if (current?.get() === this) current = null
        super.onDestroy()
    }

    companion object {
        private var current: WeakReference<RoomActivity>? = null

        fun open(context: Context) {
            context.startActivity(Intent(context, RoomActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }

        fun close() { current?.get()?.finish() }
    }
}

private enum class RoomRepeat { OFF, ONCE, LOOP }

private val ROOM_QUOTES = listOf(
    "Dimming the lights…", "Tuning the walls to the key of the song…", "Finding the best seat in the house…",
    "Every song is a small room.", "Fluffing the cushions…", "Where the words slow down.",
    "Turning the volume of the world down…", "Warming up the vocal cords…", "Music is the shorthand of emotion.",
)

@Composable
private fun RoomScreen() {
    val s by SettingsRepo.state.collectAsState()
    val media by IslandBus.media.collectAsState()
    var introDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(2800); introDone = true }
    val quote = remember { ROOM_QUOTES.random() }
    val m = media

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (m == null) {
            Text(tr("Включите музыку, и она появится здесь", "Start some music and it will appear here"), color = Color.White.copy(alpha = 0.7f),
                fontSize = 16.sp, modifier = Modifier.align(Alignment.Center))
        } else {
            RoomContent(m, s)
        }
        val introAlpha by animateFloatAsState(if (introDone) 0f else 1f, tween(700, easing = FastOutSlowInEasing), label = "room intro")
        if (introAlpha > 0.01f) {
            Box(Modifier.fillMaxSize().alpha(introAlpha).background(Color.Black), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tr("ВХОДИМ В ВАШУ КОМНАТУ…", "ENTERING TO YOUR ROOM..."), color = Color.White, fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(quote, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun RoomContent(m: MediaInfo, s: IslandSettings) {
    val palette = remember(m.accent, m.artworkSecondaryAccent) { ambientGlowPalette(m.accent, m.artworkSecondaryAccent, 0.4f) }
    val deep = { c: Color -> lerp(c, Color(0xFF0B0B10), 0.62f) }
    val brush: Brush = when (s.roomMode) {
        0 -> Brush.linearGradient(listOf(Color(s.roomBg), Color(s.roomBg)))
        1 -> ROOM_PRESETS[s.roomPreset.coerceIn(ROOM_PRESETS.indices)].let { Brush.linearGradient(listOf(Color(it.first), Color(it.second))) }
        else -> Brush.linearGradient(listOf(deep(palette[0]), deep(palette[1]), deep(palette[2])))
    }
    val bgLuma = when (s.roomMode) {
        0 -> Color(s.roomBg).luminance()
        1 -> ROOM_PRESETS[s.roomPreset.coerceIn(ROOM_PRESETS.indices)].let { (Color(it.first).luminance() + Color(it.second).luminance()) / 2f }
        else -> 0.05f
    }
    // Text follows the background: dark ink on light colours, white on dark ones.
    val ink = if (bgLuma > 0.45f) Color(0xFF14141A) else Color.White
    val position = rememberPlaybackTimeline(m, active = m.playing)
    var repeat by remember { mutableStateOf(RoomRepeat.OFF) }

    // Repeat: loop the track, or replay it once more. The player handles "play all" and "repeat all" itself.
    LaunchedEffect(m.key, repeat) {
        var cooldown = 0L
        while (repeat != RoomRepeat.OFF) {
            delay(250)
            val cur = IslandBus.media.value ?: continue
            val now = SystemClock.elapsedRealtime()
            if (cur.key == m.key && cur.playing && cur.durationMs > 0 && now > cooldown &&
                cur.positionAt(now) >= cur.durationMs - 900) {
                cooldown = now + 2_500
                Controls.seekTo(0, cur.pkg)
                if (repeat == RoomRepeat.ONCE) repeat = RoomRepeat.OFF
            }
        }
    }

    Box(Modifier.fillMaxSize().background(brush)) {
        if (s.roomMode == 3 && m.art != null) {
            val blurModifier = if (Build.VERSION.SDK_INT >= 31) Modifier.blur(26.dp) else Modifier
            Image(m.art, null, Modifier.fillMaxSize().then(blurModifier).graphicsLayer { scaleX = 1.25f; scaleY = 1.25f },
                contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
        }
        val textColor = if (s.roomMode == 3) Color.White else ink
        Row(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 22.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            Column(Modifier.fillMaxHeight().weight(0.42f), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                val art = m.art
                Box(Modifier.weight(1f, fill = false).aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.25f))) {
                    if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.height(12.dp))
                Text(m.title, color = textColor, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text(listOfNotNull(m.artist.takeIf { it.isNotBlank() }, m.album?.takeIf { it.isNotBlank() }).joinToString(" · "),
                    color = textColor.copy(alpha = 0.7f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    RoundButton(Icons.Rounded.SkipPrevious, size = 42.dp, bg = Color.Transparent, fg = textColor, iconScale = 0.74f,
                        label = tr("Предыдущий трек", "Previous track")) { Controls.prev(m.pkg) }
                    RoundButton(if (m.playing || m.loading) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, size = 50.dp,
                        bg = textColor.copy(alpha = 0.16f), fg = textColor, iconScale = 0.62f,
                        label = if (m.playing) tr("Приостановить", "Pause") else tr("Воспроизвести", "Play")) { Controls.playPause(m.pkg) }
                    RoundButton(Icons.Rounded.SkipNext, size = 42.dp, bg = Color.Transparent, fg = textColor, iconScale = 0.74f,
                        label = tr("Следующий трек", "Next track")) { Controls.next(m.pkg) }
                    RoundButton(if (repeat == RoomRepeat.ONCE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, size = 42.dp,
                        bg = if (repeat != RoomRepeat.OFF) textColor.copy(alpha = 0.18f) else Color.Transparent,
                        fg = if (repeat != RoomRepeat.OFF) textColor else textColor.copy(alpha = 0.6f), iconScale = 0.62f,
                        label = tr("Повтор", "Repeat")) {
                        repeat = when (repeat) { RoomRepeat.OFF -> RoomRepeat.ONCE; RoomRepeat.ONCE -> RoomRepeat.LOOP; RoomRepeat.LOOP -> RoomRepeat.OFF }
                    }
                }
                Text(when (repeat) {
                    RoomRepeat.OFF -> tr("Играть всё", "Play all")
                    RoomRepeat.ONCE -> tr("Повторить один раз", "Repeat once")
                    RoomRepeat.LOOP -> tr("Повтор трека", "Repeat track")
                }, color = textColor.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    val pos = position.value
                    Text(formatDuration(pos), color = textColor.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
                    SeekBar(
                        fraction = { if (m.durationMs > 0) (position.value.toFloat() / m.durationMs).coerceIn(0f, 1f) else 0f },
                        accessibleFraction = if (m.durationMs > 0) (pos.toFloat() / m.durationMs).coerceIn(0f, 1f) else 0f,
                        color = textColor, enabled = m.canSeek, style = SeekBarStyle.PILL,
                        onSeek = { f -> Controls.seekTo((f * m.durationMs).toLong(), m.pkg) },
                        modifier = Modifier.weight(1f),
                    )
                    Text(formatDuration(m.durationMs), color = textColor.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
                }
            }
            LyricsPane(m, s, textColor, position, Modifier.fillMaxHeight().weight(0.58f))
        }
    }
}

@Composable
private fun LyricsPane(m: MediaInfo, s: IslandSettings, ink: Color, position: State<Long>, modifier: Modifier) {
    val lyrics by IslandBus.lyrics.collectAsState()
    val l = lyrics?.takeIf { it.key == m.key && it.lines.isNotEmpty() }
    if (l == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(tr("Текст песни не найден", "No lyrics for this song"), color = ink.copy(alpha = 0.6f), fontSize = 16.sp)
        }
        return
    }
    val index by remember(l, position, s.lyricsOffsetMs) {
        derivedStateOf { if (l.synced) l.indexAt(position.value + s.lyricsOffsetMs) else -1 }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(l.key, index) {
        if (l.synced && index >= 0) listState.animateScrollToItem(index)
    }
    val scale = s.roomTextScale / 100f
    val offsetPosition = remember(position, s.lyricsOffsetMs) { derivedStateOf { position.value + s.lyricsOffsetMs } }
    val dimAlpha = (1f - s.roomDim / 100f).coerceIn(0.12f, 1f)
    val align = if (s.roomAlign == 0) TextAlign.Start else TextAlign.Center
    BoxWithConstraints(modifier) {
        LazyColumn(Modifier.fillMaxSize(), state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = maxHeight * 0.34f, bottom = maxHeight * 0.55f)) {
            itemsIndexed(l.lines) { i, line ->
                val active = !l.synced || i == index
                val a by animateFloatAsState(if (active) 1f else dimAlpha, tween(320), label = "line alpha")
                val z by animateFloatAsState(if (active) 1f else 0.88f, tween(320), label = "line scale")
                val wrap = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    .graphicsLayer {
                        alpha = a; scaleX = z; scaleY = z
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (s.roomAlign == 0) 0f else 0.5f, 0.5f)
                    }
                if (l.synced && i == index && line.text.isNotBlank()) {
                    // The current line uses the same word-timed sweep fill as the card (Mochy-style head tracking).
                    val end = l.lines.getOrNull(i + 1)?.timeMs ?: m.durationMs.takeIf { it > line.timeMs } ?: (line.timeMs + 4_000L)
                    Box(wrap) {
                        SmoothKaraokeText(
                            line.text, offsetPosition, line.timeMs, end,
                            s.copy(lyricsStyle = LyricsStyle.SWEEP, lyricsScroll = false), line.words, accent = ink,
                            color = ink, fontSize = (28 * scale).sp, lineHeight = (36 * scale).sp, textAlign = align, maxLines = 6,
                        )
                    }
                } else {
                    Text(
                        line.text.ifBlank { "♪" }, color = ink, fontSize = (28 * scale).sp, lineHeight = (36 * scale).sp,
                        fontWeight = FontWeight.Bold, textAlign = align, modifier = wrap,
                    )
                }
            }
        }
    }
}
