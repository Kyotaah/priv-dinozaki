package com.kyotaah.dinozaki.core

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
        /** A web page shown in a built-in browser view instead of a media stream. */
        val web: Boolean = false,
        /** The link is probably a page, not a stream: offer to open it as a page. */
        val canOpenAsPage: Boolean = false,
        /** Loading or error text for a web page. */
        val webStatus: String? = null,
        val desktop: Boolean = false,
    )

    private val mutable = MutableStateFlow<Ui?>(null)
    val state: StateFlow<Ui?> = mutable.asStateFlow()

    var player: ExoPlayer? = null
        private set

    private var appContext: Context? = null
    private fun resumePrefs() = appContext?.getSharedPreferences("video_resume", Context.MODE_PRIVATE)
    private fun resumeKey(uri: String) = uri.hashCode().toString()

    private fun saveProgress(p: ExoPlayer, uri: String) {
        val prefs = resumePrefs() ?: return
        val duration = p.duration
        when {
            p.playbackState == Player.STATE_ENDED -> prefs.edit().remove(resumeKey(uri)).apply()
            p.currentPosition > 5_000L && (duration <= 0L || p.currentPosition < duration - 10_000L) ->
                prefs.edit().putLong(resumeKey(uri), p.currentPosition).apply()
        }
    }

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
            val container = error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
            val current = mutable.value
            mutable.value = current?.copy(error = message, playing = false,
                canOpenAsPage = container && current.uri.startsWith("http"))
        }
    }

    fun open(context: Context, uri: Uri, title: String) {
        release()
        destroyWebView()
        appContext = context.applicationContext
        val resumeAt = resumePrefs()?.getLong(resumeKey(uri.toString()), 0L) ?: 0L
        val p = ExoPlayer.Builder(context.applicationContext).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true,
            )
            setHandleAudioBecomingNoisy(true)
            addListener(listener)
            setMediaItem(MediaItem.fromUri(uri), resumeAt)
            prepare()
            playWhenReady = true
        }
        player = p
        mutable.value = Ui(uri.toString(), title)
        sync()
        // Show it straight away.
        IslandBus.focus.value = "video"
        IslandBus.expanded.value = true
    }

    var webView: android.webkit.WebView? = null
        private set

    /**
     * Where the card wants the web page, in the island window's pixels; null while the card is closed.
     * The page itself lives in its own small overlay window (a WebView draws blank inside the card's
     * animated, blurred layers), which the service places over this rectangle once the card holds still.
     */
    val webAnchor = MutableStateFlow<androidx.compose.ui.geometry.Rect?>(null)

    /** The page's window may take keyboard focus (typing); off by default so it never steals focus from the app below. */
    val webTyping = MutableStateFlow(false)

    /** The page asked to show a video fullscreen: the view to show, handled by the service's page window. */
    val webFullscreen = MutableStateFlow<android.view.View?>(null)

    /** true: fullscreen fills the whole screen sideways; false: a site's fullscreen stays inside the card. */
    val fullscreenLandscape = MutableStateFlow(true)

    fun setFullscreenLandscape(context: Context, on: Boolean) {
        fullscreenLandscape.value = on
        context.applicationContext.getSharedPreferences("video_resume", Context.MODE_PRIVATE).edit().putBoolean("fs_landscape", on).apply()
    }

    fun loadFullscreenMode(context: Context) {
        fullscreenLandscape.value = context.applicationContext.getSharedPreferences("video_resume", Context.MODE_PRIVATE)
            .getBoolean("fs_landscape", true)
    }

    /** The card's own fullscreen button: the whole page window fills the screen, whatever the site does. */
    val webExpanded = MutableStateFlow(false)
    private var fullscreenCallback: android.webkit.WebChromeClient.CustomViewCallback? = null

    fun exitFullscreen() {
        webExpanded.value = false
        val callback = fullscreenCallback
        fullscreenCallback = null
        webFullscreen.value = null
        runCatching { callback?.onCustomViewHidden() }
    }

    private const val DESKTOP_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    /** Ask sites for their desktop version (many keep the full player and search there). */
    fun toggleDesktop(context: Context) {
        val view = webView ?: return
        val state = mutable.value ?: return
        val on = !state.desktop
        view.settings.userAgentString = if (on) DESKTOP_AGENT else android.webkit.WebSettings.getDefaultUserAgent(context.applicationContext)
        view.settings.useWideViewPort = on
        view.settings.loadWithOverviewMode = on
        mutable.value = state.copy(desktop = on)
        view.reload()
    }

    /** One long-lived browser view, so a page keeps playing while the card is collapsed. */
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    fun ensureWebView(context: Context): android.webkit.WebView =
        webView ?: android.webkit.WebView(context.applicationContext).also { view ->
            view.isFocusable = true
            view.isFocusableInTouchMode = true
            view.settings.javaScriptEnabled = true
            view.settings.domStorageEnabled = true
            view.settings.setSupportMultipleWindows(false)
            view.setBackgroundColor(android.graphics.Color.BLACK)
            view.webChromeClient = object : android.webkit.WebChromeClient() {
                override fun onShowCustomView(v: android.view.View, callback: CustomViewCallback) {
                    fullscreenCallback = callback
                    webFullscreen.value = v
                }
                override fun onHideCustomView() {
                    fullscreenCallback = null
                    webFullscreen.value = null
                }
                override fun onProgressChanged(v: android.webkit.WebView, progress: Int) {
                    val s = mutable.value ?: return
                    if (!s.web) return
                    if (progress < 100) { if (s.webStatus == null) mutable.value = s.copy(webStatus = tr("Загрузка…", "Loading…")) }
                    else if (s.webStatus == tr("Загрузка…", "Loading…")) mutable.value = s.copy(webStatus = null)
                }
            }
            view.webViewClient = object : android.webkit.WebViewClient() {
                override fun onReceivedError(v: android.webkit.WebView, request: android.webkit.WebResourceRequest, error: android.webkit.WebResourceError) {
                    if (request.isForMainFrame) mutable.value = mutable.value?.copy(
                        webStatus = tr("Страница не загрузилась", "The page didn't load") + ": " + error.description)
                }
                override fun onReceivedHttpError(v: android.webkit.WebView, request: android.webkit.WebResourceRequest, response: android.webkit.WebResourceResponse) {
                    if (request.isForMainFrame && response.statusCode >= 400) mutable.value = mutable.value?.copy(
                        webStatus = tr("Сайт ответил ошибкой", "The site returned an error") + " " + response.statusCode)
                }
                // Stay inside the card and ignore app-opening schemes.
                override fun shouldOverrideUrlLoading(v: android.webkit.WebView, request: android.webkit.WebResourceRequest): Boolean =
                    request.url.scheme?.lowercase() !in setOf("http", "https")
            }
            webView = view
        }

    /** A link typed or pasted by the user: YouTube goes to its official embedded player, other links to the media player. */
    fun openLink(context: Context, link: String) {
        val uri = Uri.parse(link)
        val host = uri.host?.lowercase().orEmpty()
        if (host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")) {
            val video = if (host == "youtu.be") uri.lastPathSegment else uri.getQueryParameter("v")
            val list = uri.getQueryParameter("list")
            val embed = when {
                !video.isNullOrBlank() -> "https://www.youtube.com/embed/$video?autoplay=1&playsinline=1" + (if (list != null) "&list=$list" else "")
                !list.isNullOrBlank() -> "https://www.youtube.com/embed/videoseries?list=$list&autoplay=1&playsinline=1"
                else -> null
            }
            if (embed != null) openEmbed(context, embed, link) else openWeb(context, link)
        } else open(context, uri, uri.lastPathSegment ?: host.ifBlank { "Video" })
    }

    /** YouTube's supported embedded player. The base URL gives it a proper origin; no stream is extracted. */
    private fun openEmbed(context: Context, embedUrl: String, original: String) {
        loadFullscreenMode(context)
        release()
        destroyWebView()
        val view = ensureWebView(context)
        val html = "<html><body style=\"margin:0;background:#000\"><iframe style=\"position:absolute;inset:0;width:100%;height:100%;border:0\" " +
            "src=\"$embedUrl\" allow=\"autoplay; encrypted-media; picture-in-picture\" allowfullscreen></iframe></body></html>"
        view.loadDataWithBaseURL("https://com.kyotaah.dinozaki/", html, "text/html", "utf-8", null)
        mutable.value = Ui(original, "YouTube", web = true)
        IslandBus.focus.value = "video"
        IslandBus.expanded.value = true
    }

    /** Show a web page (with the site's own player) in the card. */
    fun openWeb(context: Context, url: String) {
        loadFullscreenMode(context)
        release()
        destroyWebView()
        val view = ensureWebView(context)
        view.loadUrl(url)
        mutable.value = Ui(url, runCatching { Uri.parse(url).host }.getOrNull() ?: url, web = true)
        IslandBus.focus.value = "video"
        IslandBus.expanded.value = true
    }

    /** The page's audio is the only hint that it is playing; it decides whether the card is pinned. */
    fun setWebPlaying(playing: Boolean) {
        val s = mutable.value ?: return
        if (s.web && s.playing != playing) mutable.value = s.copy(playing = playing)
    }

    private fun destroyWebView() {
        webView?.let { v ->
            runCatching {
                (v.parent as? android.view.ViewGroup)?.removeView(v)
                v.stopLoading(); v.loadUrl("about:blank"); v.destroy()
            }
        }
        webView = null
    }

    /** The card was put away: stop the picture and sound, but keep the video (and fullscreen) where it is. */
    fun pauseForCollapse() {
        val s = mutable.value ?: return
        if (!s.web) { player?.playWhenReady = false; return }
        webView?.evaluateJavascript(
            "(function(){function p(d){try{d.querySelectorAll('video,audio').forEach(function(m){m.pause()});" +
            "d.querySelectorAll('iframe').forEach(function(f){try{p(f.contentDocument)}catch(e){}})}catch(e){}}p(document)})()", null)
        if (s.playing) mutable.value = s.copy(playing = false)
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
        exitFullscreen()
        webTyping.value = false
        release()
        destroyWebView()
        mutable.value = null
    }

    private fun release() {
        player?.let { p -> mutable.value?.let { if (!it.web) saveProgress(p, it.uri) } }
        player?.let { runCatching { it.removeListener(listener); it.release() } }
        player = null
    }

    private fun sync() {
        val p = player ?: return
        val state = mutable.value ?: return
        val nowPlaying = p.playWhenReady && (p.playbackState == Player.STATE_READY || p.playbackState == Player.STATE_BUFFERING)
        if (!nowPlaying) saveProgress(p, state.uri)
        mutable.value = state.copy(
            playing = p.playWhenReady && (p.playbackState == Player.STATE_READY || p.playbackState == Player.STATE_BUFFERING),
            durationMs = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L,
            speed = p.playbackParameters.speed,
            ended = p.playbackState == Player.STATE_ENDED,
        )
    }
}
