package com.akira.island.core

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One shared ExoPlayer for the video card. The island only draws a surface for it while the card is
 * open; collapsing the card keeps the player (and its position) alive, so a paused video waits inside.
 * All calls are made on the main thread, which is also ExoPlayer's application thread.
 */
object VideoPlayer {
    data class Ui(
        val uri: String,
        val title: String,
        val playing: Boolean = false,
        val durationMs: Long = 0L,
        val aspect: Float = 16f / 9f,
        val speed: Float = 1f,
        val ended: Boolean = false,
        val error: String? = null,
        /** When false (default) a tap outside the card does not hide it while the video plays. */
        val outsideHide: Boolean = false,
    )

    private val mutable = MutableStateFlow<Ui?>(null)
    val state: StateFlow<Ui?> = mutable.asStateFlow()

    var player: ExoPlayer? = null
        private set

    private val speeds = floatArrayOf(1f, 1.25f, 1.5f, 2f, 0.75f)

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync()
        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.height > 0 && videoSize.width > 0) {
                val aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                mutable.value = mutable.value?.copy(aspect = aspect)
            }
        }
        override fun onPlayerError(error: PlaybackException) {
            val message = when (error.errorCode) {
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                    tr("Это веб-страница, а не видеофайл. Нужна прямая ссылка на .mp4, .m3u8 или .mpd",
                        "This is a web page, not a video file. Use a direct link to an .mp4, .m3u8 or .mpd")
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                    tr("Сервер не отдал видео (ошибка доступа или ссылка устарела)", "The server refused the video (access error or expired link)")
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                    tr("Нет соединения с сервером", "Can't reach the server")
                else -> tr("Не удалось воспроизвести", "Can't play this video") + " · " + error.errorCodeName
            }
            mutable.value = mutable.value?.copy(error = message, playing = false)
        }
    }

    fun open(context: Context, uri: Uri, title: String) {
        release()
        val p = ExoPlayer.Builder(context.applicationContext).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true,
            )
            setHandleAudioBecomingNoisy(true)
            addListener(listener)
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
        player = p
        mutable.value = Ui(uri.toString(), title)
        sync()
        // Show it straight away.
        IslandBus.expanded.value = true
    }

    fun toggle() {
        val p = player ?: return
        if (p.playbackState == Player.STATE_ENDED) { p.seekTo(0); p.playWhenReady = true; return }
        p.playWhenReady = !p.playWhenReady
    }

    fun seekTo(ms: Long) { player?.seekTo(ms.coerceAtLeast(0L)) }

    fun skip(deltaMs: Long) {
        val p = player ?: return
        val end = p.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
        p.seekTo((p.currentPosition + deltaMs).coerceIn(0L, end))
    }

    fun cycleSpeed() {
        val p = player ?: return
        val now = p.playbackParameters.speed
        val next = speeds[(speeds.indexOfFirst { it == now } + 1).mod(speeds.size)]
        p.setPlaybackSpeed(next)
    }

    fun toggleOutsideHide() {
        mutable.value = mutable.value?.let { it.copy(outsideHide = !it.outsideHide) }
    }

    fun positionMs(): Long = player?.currentPosition ?: 0L

    /** Stop and forget the video. */
    fun close() {
        release()
        mutable.value = null
    }

    private fun release() {
        player?.let { runCatching { it.removeListener(listener); it.release() } }
        player = null
    }

    private fun sync() {
        val p = player ?: return
        val state = mutable.value ?: return
        mutable.value = state.copy(
            playing = p.playWhenReady && (p.playbackState == Player.STATE_READY || p.playbackState == Player.STATE_BUFFERING),
            durationMs = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L,
            speed = p.playbackParameters.speed,
            ended = p.playbackState == Player.STATE_ENDED,
        )
    }
}
