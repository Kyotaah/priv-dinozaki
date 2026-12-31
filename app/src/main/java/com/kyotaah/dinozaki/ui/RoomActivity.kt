package com.kyotaah.dinozaki.ui

import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import com.kyotaah.dinozaki.core.Controls
import com.kyotaah.dinozaki.core.IslandBus
import com.kyotaah.dinozaki.core.MediaInfo
import com.kyotaah.dinozaki.core.formatDuration
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.data.IslandSettings
import com.kyotaah.dinozaki.data.SeekBarStyle
import com.kyotaah.dinozaki.data.LyricsStyle
import com.kyotaah.dinozaki.island.SmoothKaraokeText
import com.kyotaah.dinozaki.data.SettingsRepo
import com.kyotaah.dinozaki.island.ROOM_PRESETS
import com.kyotaah.dinozaki.island.RoomSpec
import com.kyotaah.dinozaki.island.roomSpec
import com.kyotaah.dinozaki.island.RoundButton
import com.kyotaah.dinozaki.island.SeekBar
import com.kyotaah.dinozaki.island.ambientGlow
import com.kyotaah.dinozaki.island.ambientGlowPalette
import com.kyotaah.dinozaki.island.rememberPlaybackTimeline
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

    override fun onResume() { super.onResume(); IslandBus.roomFocused.value = true }
    override fun onPause() { IslandBus.roomFocused.value = false; super.onPause() }

    override fun onDestroy() {
        IslandBus.lyricsRoom.value = false
        IslandBus.roomFocused.value = false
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

private val ROOM_QUOTES = listOf(
    "Dimming the lights…", "Tuning the walls to the key of the song…", "Finding the best seat in the house…",
    "Every song is a small room.", "Fluffing the cushions…", "Where the words slow down.",
    "Turning the volume of the world down…", "Warming up the vocal cords…", "Music is the shorthand of emotion.",
)

private const val ROOM_INTRO_MS = 3200

@Composable
private fun RoomScreen() {
    val s by SettingsRepo.state.collectAsState()
    val media by IslandBus.media.collectAsState()
    val intro = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(ROOM_INTRO_MS, easing = androidx.compose.animation.core.LinearEasing)) }
    val quote = remember { ROOM_QUOTES.random() }
    val m = media
    val done = intro.value >= 1f

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (m == null) {
            Text(tr("Включите музыку, и она появится здесь", "Start some music and it will appear here"), color = Color.White.copy(alpha = 0.7f),
                fontSize = 16.sp, modifier = Modifier.align(Alignment.Center))
        } else {
            // The room settles in as the intro lifts: a small zoom-out and fade.
            val reveal = ((intro.value - 0.82f) / 0.18f).coerceIn(0f, 1f)
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = reveal; val k = 1.04f - 0.04f * reveal; scaleX = k; scaleY = k }) { RoomContent(m, s) }
        }
        if (!done) RoomIntro(m, intro.value, quote)
    }
}

/** ENTERING TO YOUR ROOM...: the artwork lights up, the title types in, a thin line fills, then the room appears. */
@Composable
private fun RoomIntro(m: MediaInfo?, p: Float, quote: String) {
    val palette = remember(m?.accent, m?.artworkSecondaryAccent) {
        m?.let { ambientGlowPalette(it.accent, it.artworkSecondaryAccent, 0.5f) }
    }
    val a = palette?.get(0) ?: Color(0xFF6C6CFF)
    val b = palette?.get(1) ?: Color(0xFF29D3E3)
    val out = ((p - 0.82f) / 0.18f).coerceIn(0f, 1f)
    val pop = FastOutSlowInEasing.transform((p * 3.2f).coerceIn(0f, 1f))
    val title = tr("ВХОДИМ В ВАШУ КОМНАТУ…", "ENTERING TO YOUR ROOM...")
    Box(
        Modifier.fillMaxSize().alpha(1f - out)
            .background(Brush.radialGradient(listOf(lerp(a, Color.Black, 0.72f), Color.Black), radius = 1400f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val art = m?.art
            if (art != null) {
                Box(Modifier.graphicsLayer { val k = 0.78f + 0.22f * pop; scaleX = k; scaleY = k; alpha = pop }
                    .size(92.dp).clip(RoundedCornerShape(22.dp)).background(a.copy(alpha = 0.25f))) {
                    Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.height(18.dp))
            }
            // Letters arrive one after another, then settle.
            Row {
                title.forEachIndexed { i, ch ->
                    val t = ((p * 1.5f * title.length) - i * 0.55f).coerceIn(0f, 1f)
                    Text(ch.toString(), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp,
                        modifier = Modifier.graphicsLayer { alpha = t; translationY = (1f - t) * 10.dp.toPx() })
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(quote, color = Color.White.copy(alpha = 0.62f * ((p - 0.22f) / 0.18f).coerceIn(0f, 1f)), fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Box(Modifier.width(180.dp).height(3.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceIn(0f, 1f)).background(Brush.horizontalGradient(listOf(a, b))))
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
    val ink = if (s.roomMode != 3 && bgLuma > 0.45f) Color(0xFF14141A) else Color.White
    val base = rememberPlaybackTimeline(m, active = m.playing)
    // A jump shows at once instead of waiting for the player to report the new position: the timeline starts
    // from the target and keeps running, and hands back to the player as soon as it has caught up (or after 1.5 s).
    val jump = remember(m.key) { mutableStateOf<LongArray?>(null) }
    val latest = rememberUpdatedState(m)
    val position = remember(base) {
        derivedStateOf {
            val j = jump.value
            val b = base.value
            if (j == null) b else {
                val now = SystemClock.elapsedRealtime()
                val mm = latest.value
                val expected = j[0] + if (mm.playing) ((now - j[1]) * mm.speed.coerceAtLeast(0.1f)).toLong() else 0L
                if (now - j[1] > 1_500L || kotlin.math.abs(b - expected) < 250L) b else expected
            }
        }
    }
    val onJump: (Long) -> Unit = { ms ->
        val target = ms.coerceAtLeast(0L)
        jump.value = longArrayOf(target, SystemClock.elapsedRealtime())
        Controls.seekTo(target, m.pkg)
    }
    val lyr by IslandBus.lyrics.collectAsState()
    val hasLyrics = lyr?.let { it.key == m.key && it.lines.isNotEmpty() } ?: false
    val spec = s.roomSpec(hasLyrics)
    val hasPanel = spec.panelWidth > 0 && (spec.art || spec.info || spec.controls || spec.seek)

    Box(Modifier.fillMaxSize().background(brush)) {
        // Ambient light: the same rising gradient as the music card, upright because the room is always landscape.
        if (s.roomMode == 4) Box(Modifier.fillMaxSize().then(
            ambientGlow(m, glass = false, animated = !s.reduceEffects, vivid = 0.7f, rotation = 0)))
        if (s.roomMode == 3 && m.art != null) {
            val blurModifier = if (Build.VERSION.SDK_INT >= 31) Modifier.blur(26.dp) else Modifier
            Image(m.art, null, Modifier.fillMaxSize().then(blurModifier).graphicsLayer { scaleX = 1.25f; scaleY = 1.25f },
                contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
        }
        // Stay clear of the camera cut-out and the navigation bar, whichever way the phone is turned.
        Row(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.systemBars))
                .padding(horizontal = 32.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            val panel: @Composable () -> Unit = {
                if (hasPanel) RoomPanel(m, s, spec, ink, position, onJump, Modifier.fillMaxHeight().weight(spec.panelWidth / 100f))
            }
            if (!spec.panelRight) panel()
            LyricsPane(m, s, ink, position, onJump, Modifier.fillMaxHeight().weight(if (hasPanel) 1f - spec.panelWidth / 100f else 1f))
            if (spec.panelRight) panel()
        }
    }
}

@Composable
private fun RoomPanel(m: MediaInfo, s: IslandSettings, spec: RoomSpec, ink: Color, position: State<Long>, onJump: (Long) -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        val art = m.art
        // The album name sits above the artwork; a single (album = the song itself, or "… - Single") or no album shows nothing.
        val album = m.album?.trim()?.takeIf { a ->
            a.isNotBlank() && !a.equals(m.title.trim(), ignoreCase = true) &&
                !a.endsWith("- Single", ignoreCase = true) && !a.endsWith("(Single)", ignoreCase = true)
        }
        if (spec.art && album != null) {
            Text(album, color = ink.copy(alpha = 0.75f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        if (spec.art) {
            Box(Modifier.weight(1f, fill = false).fillMaxWidth(spec.artSize / 100f).aspectRatio(1f, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.25f))) {
                if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Spacer(Modifier.height(10.dp))
        }
        if (spec.info) {
            Text(m.title, color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(m.artist,
                color = ink.copy(alpha = 0.7f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
        }
        if (spec.controls) {
            // Three buttons, evenly spaced with the play button the largest.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.Rounded.SkipPrevious, size = 46.dp, bg = Color.Transparent, fg = ink, iconScale = 0.78f,
                    label = tr("Предыдущий трек", "Previous track")) { Controls.prev(m.pkg) }
                RoundButton(if (m.playing || m.loading) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, size = 58.dp,
                    bg = ink.copy(alpha = 0.16f), fg = ink, iconScale = 0.62f,
                    label = if (m.playing) tr("Приостановить", "Pause") else tr("Воспроизвести", "Play")) { Controls.playPause(m.pkg) }
                RoundButton(Icons.Rounded.SkipNext, size = 46.dp, bg = Color.Transparent, fg = ink, iconScale = 0.78f,
                    label = tr("Следующий трек", "Next track")) { Controls.next(m.pkg) }
            }
            Spacer(Modifier.height(4.dp))
        }
        if (spec.seek) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val pos = position.value
                Text(formatDuration(pos), color = ink.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
                SeekBar(
                    fraction = { if (m.durationMs > 0) (position.value.toFloat() / m.durationMs).coerceIn(0f, 1f) else 0f },
                    accessibleFraction = if (m.durationMs > 0) (pos.toFloat() / m.durationMs).coerceIn(0f, 1f) else 0f,
                    color = ink, enabled = m.canSeek, style = SeekBarStyle.PILL,
                    onSeek = { f -> onJump((f * m.durationMs).toLong()) },
                    modifier = Modifier.weight(1f),
                )
                Text(formatDuration(m.durationMs), color = ink.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

private const val ROOM_LEAD_MS = 90L

@Composable
private fun LyricsPane(m: MediaInfo, s: IslandSettings, ink: Color, position: State<Long>, onJump: (Long) -> Unit, modifier: Modifier) {
    val lyrics by IslandBus.lyrics.collectAsState()
    val l = lyrics?.takeIf { it.key == m.key && it.lines.isNotEmpty() }
    if (l == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(tr("Текст песни не найден", "No lyrics for this song"), color = ink.copy(alpha = 0.6f), fontSize = 16.sp)
        }
        return
    }
    // A touch ahead of the player so the fill is already moving when the word is heard.
    val offsetPosition = remember(position, s.lyricsOffsetMs) { derivedStateOf { position.value + s.lyricsOffsetMs + ROOM_LEAD_MS } }
    val index by remember(l, offsetPosition) { derivedStateOf { if (l.synced) l.indexAt(offsetPosition.value) else -1 } }
    val listState = rememberLazyListState()
    LaunchedEffect(l.key, index) {
        if (l.synced && index >= 0) listState.animateScrollToItem(index)
    }
    val scale = s.roomTextScale / 100f
    val dimAlpha = (1f - s.roomDim / 100f).coerceIn(0f, 1f)
    val align = if (s.roomAlign == 0) TextAlign.Start else TextAlign.Center
    val style = when (s.roomHighlight) { 0 -> LyricsStyle.SWEEP; 2 -> LyricsStyle.FOCUS; else -> LyricsStyle.GLOW }
    BoxWithConstraints(modifier) {
        LazyColumn(Modifier.fillMaxSize(), state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = maxHeight * 0.34f, bottom = maxHeight * 0.55f)) {
            itemsIndexed(l.lines) { i, line ->
                // When the next line starts before this one has finished, this one keeps sweeping to its last word
                // instead of being cut off, so the two lines hand over smoothly.
                val holdPrev by remember(l, i) {
                    derivedStateOf {
                        l.synced && i == index - 1 && (line.words.lastOrNull()?.endTimeMs ?: 0L) > offsetPosition.value
                    }
                }
                val active = !l.synced || i == index || holdPrev
                // The line about to be sung is a little brighter than the rest.
                val target = when { active -> 1f; l.synced && i == index + 1 && dimAlpha > 0f -> (dimAlpha + 0.18f).coerceAtMost(1f); else -> dimAlpha }
                val a by animateFloatAsState(target, tween(320), label = "line alpha")
                val z by animateFloatAsState(if (active) 1f else 0.88f, tween(320), label = "line scale")
                val canJump = l.synced && m.canSeek && m.durationMs > 0
                val wrap = Modifier.fillMaxWidth()
                    // Tap a line and the song jumps there.
                    .clickable(remember { MutableInteractionSource() }, indication = null, enabled = canJump) {
                        onJump(line.timeMs - s.lyricsOffsetMs - ROOM_LEAD_MS + 20L)
                    }
                    .padding(vertical = 8.dp)
                    .graphicsLayer {
                        alpha = a; scaleX = z; scaleY = z
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (s.roomAlign == 0) 0f else 0.5f, 0.5f)
                    }
                if (l.synced && (i == index || holdPrev) && line.text.isNotBlank()) {
                    val end = if (holdPrev) line.words.last().endTimeMs else l.lines.getOrNull(i + 1)?.timeMs ?: m.durationMs.takeIf { it > line.timeMs } ?: (line.timeMs + 4_000L)
                    Box(wrap) {
                        SmoothKaraokeText(
                            line.text, offsetPosition, line.timeMs, end,
                            s.copy(lyricsStyle = style, lyricsScroll = false), line.words, accent = ink,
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
