package com.kyotaah.dinozaki.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.hardware.Sensor
import android.hardware.display.DisplayManager
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.kyotaah.dinozaki.core.Controls
import com.kyotaah.dinozaki.core.GlassTilt
import com.kyotaah.dinozaki.core.GlassTiltFilter
import com.kyotaah.dinozaki.core.glassTiltFromGravity
import com.kyotaah.dinozaki.core.IslandBus
import com.kyotaah.dinozaki.core.ServiceCommand
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.R
import com.kyotaah.dinozaki.core.LangScope
import com.kyotaah.dinozaki.data.IslandSettings
import com.kyotaah.dinozaki.data.LandscapeMode
import com.kyotaah.dinozaki.data.LockScreenMode
import com.kyotaah.dinozaki.data.SettingsRepo
import com.kyotaah.dinozaki.data.shouldUpdateDeadlines
import com.kyotaah.dinozaki.island.Egg
import com.kyotaah.dinozaki.island.ISLAND_PAD_DP
import com.kyotaah.dinozaki.island.IslandOverlay
import com.kyotaah.dinozaki.island.ConstellationOverlay
import com.kyotaah.dinozaki.island.IslandTheme
import com.kyotaah.dinozaki.island.IslandType
import com.kyotaah.dinozaki.island.Rotated
import com.kyotaah.dinozaki.update.UpdateChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Служба спец. возможностей: только она может рисовать поверх строки состояния
 * (TYPE_ACCESSIBILITY_OVERLAY), поэтому капсула живёт здесь.
 *
 * Окон два. Окно рисования — полоса во всю ширину экрана, сквозь неё проходят касания. Её размер
 * не меняется, пока остров работает: при перекладке окна система на миг показывает старую картинку
 * в новом месте или, на некоторых оболочках (ColorOS), не показывает окно вовсе — остров мигает.
 * Меняется оно только с настройками и поворотом экрана. Невидимое окно касаний лежит ровно над
 * островом и передаёт касания в окно рисования; его перекладывают, когда остров замер.
 */
class IslandService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var display: FrameLayout? = null
    private var touch: TouchRoot? = null
    private var networkRateMonitor: NetworkRateMonitor? = null
    private var backdrop: IslandBackdropBlur? = null
    private var bubbleBackdrop: IslandBackdropBlur? = null
    private var backdropGeometry: com.kyotaah.dinozaki.island.BackdropGeometry? = null
    private var backdropPending = false
    private var backdropSampler: (() -> Unit)? = null
    private var backdropClosed = false
    private var backdropGeometryAt = 0L
    // The card blur window is re-laid-out on every animated frame otherwise; hold it back until the
    // card geometry has stopped changing (lightweight glass covers the card meanwhile).
    private val backdropSettle = Runnable { scheduleBackdrop() }
    private val backdropUpdate = Runnable {
        if (backdropPending && !backdropClosed) {
            backdropPending = false
            updateBackdrop()
        }
    }
    private val owner = OverlayLifecycleOwner()
    private var events: SystemEvents? = null
    private var faceUnlock: com.kyotaah.dinozaki.face.FaceUnlockController? = null
    private var torch: TorchController? = null
    private var privacy: PrivacyMonitor? = null
    private var alarm: TimerAlarm? = null
    private var calls: CallMonitor? = null
    private var navReader: NavScreenReader? = null
    private var clockReader: ClockScreenReader? = null
    private var payReader: PayScreenReader? = null
    private var scrollToTop: ScrollToTop? = null
    private var alarmMonitor: AlarmMonitor? = null
    private var screenEvents = false
    private var connected = false
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    /** Экран блокировки был на экране — ждём, когда он уйдёт, чтобы сразу показать разблокировку */
    private var keyguardShown = false

    /** Клавиатура уже появлялась, пока открыт ввод ответа: когда её спрячут, ввод закрывается */
    private var keyboardSeen = false
    /** Звонит таймер или идёт входящий вызов; [wakeBlocked] — экран выключили кнопкой, пока звонило */
    private var alerting = false
    private var wakeBlocked = false
    private var lastScreenOn = true
    private var replySince = 0L
    @Volatile private var imeSnapshot = ImeSnapshot(0L, emptySet())

    private var tiltOn = false
    private val tiltFilter = GlassTiltFilter()
    private var screenRotation = Surface.ROTATION_0
    private val tiltListener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val next = tiltFilter.update(glassTiltFromGravity(e.values[0], e.values[1], screenRotation,
                IslandBus.contentRotation.value), e.timestamp)
            val previous = IslandBus.glassTilt.value
            if (abs(next.x - previous.x) > 0.01f || abs(next.y - previous.y) > 0.01f) IslandBus.glassTilt.value = next
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private var visible = true
    private var body = Rect.Zero
    private var bubble = Rect.Zero
    private var touchPending = false
    private val touchUpdate = Runnable {
        touchPending = false
        updateTouchWindow()
    }
    /** Fires once the island has stopped changing size and trims the touch window back to its exact bounds. */
    private val touchSettle = Runnable { updateTouchWindow(exact = true) }
    /** Скриншот без острова: снимок — когда окно уже прозрачное, остров возвращается после */
    private val shoot = Runnable {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
    }
    private val showAgain = Runnable { display?.alpha = 1f; scheduleBackdrop() }

    /** Поворот экрана: при «У камеры» в альбомной ориентации окно острова встаёт у края с камерой */
    private val displays by lazy { getSystemService(DisplayManager::class.java) }
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) refreshDisplayOrientation()
        }
    }

    private val displayParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        title = "DynamicIsland"
        cutoutAlways()
    }

    // The video card's web page lives in its own window: a WebView draws blank inside the card's layers.
    private var webHost: FrameLayout? = null
    private var webParams: WindowManager.LayoutParams? = null
    private var webRect: android.graphics.Rect? = null
    private var webWanted: androidx.compose.ui.geometry.Rect? = null
    private val webApply = Runnable { applyWebWindow() }

    private fun onWebAnchor(anchor: androidx.compose.ui.geometry.Rect?) {
        webWanted = anchor
        handler.removeCallbacks(webApply)
        // A fullscreen video stays up when the card is put away; it is torn down only once fullscreen ends.
        if (fsView != null) return
        if (anchor == null) { hideWebWindow(); return }
        // The card is moving or resizing: drop the window once, and place it again after it holds still.
        if (webHost != null && webRect?.let { it.left != (anchor.left + displayParams.x).toInt() || it.top != (anchor.top + displayParams.y).toInt() } != false) hideWebWindow()
        if (webHost == null) handler.postDelayed(webApply, 140L)
    }

    private fun applyWebWindow() {
        val a = webWanted ?: return
        val state = com.kyotaah.dinozaki.core.VideoPlayer.state.value
        if (state?.web != true || a.isEmpty) return
        val manager = wm ?: return
        val page = com.kyotaah.dinozaki.core.VideoPlayer.ensureWebView(this)
        hideWebWindow()
        val corner = dp(16).toFloat()
        val host = object : FrameLayout(this) {
            // While typing, the window has focus and Back arrives here: end typing instead of swallowing the gesture.
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && com.kyotaah.dinozaki.core.VideoPlayer.webTyping.value) {
                    if (event.action == KeyEvent.ACTION_UP) com.kyotaah.dinozaki.core.VideoPlayer.webTyping.value = false
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, corner)
                }
            }
        }
        (page.parent as? android.view.ViewGroup)?.removeView(page)
        host.addView(page, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val left = (a.left + displayParams.x).toInt()
        val top = (a.top + displayParams.y).toInt()
        val params = WindowManager.LayoutParams(
            a.width.toInt(), a.height.toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = left; y = top
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            title = "DynamicIslandVideoPage"
            cutoutAlways()
        }
        runCatching { manager.addView(host, params) }.onSuccess {
            webHost = host
            webParams = params
            webRect = android.graphics.Rect(left, top, left + params.width, top + params.height)
            setWebFocus(com.kyotaah.dinozaki.core.VideoPlayer.webTyping.value)
        }
    }

    private var fsView: View? = null
    private val fsExtras = ArrayList<View>()
    private var fsRotated = true
    private var fsSaved: android.graphics.Rect? = null
    private var fsIsPage = false

    private fun realScreenSize(): Point {
        val p = Point()
        runCatching { displays?.getDisplay(Display.DEFAULT_DISPLAY)?.getRealSize(p) }
        if (p.x <= 0 || p.y <= 0) p.set(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        return p
    }

    private fun fullscreenLayout(screen: Point): FrameLayout.LayoutParams =
        if (fsRotated && screen.x < screen.y) FrameLayout.LayoutParams(screen.y, screen.x, Gravity.CENTER)
        else FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)

    /** The page's own fullscreen video: the page window grows to the whole screen, turned sideways by default. */
    private fun setWebFullscreen(view: View?) {
        if (view == null) { leaveWebFullscreen(); return }
        if (view === fsView) return
        val host = webHost
        val params = webParams
        if (host == null || params == null) { com.kyotaah.dinozaki.core.VideoPlayer.exitFullscreen(); return }
        leaveWebFullscreen()
        val screen = realScreenSize()
        fsIsPage = view === com.kyotaah.dinozaki.core.VideoPlayer.webView
        val landscape = com.kyotaah.dinozaki.core.VideoPlayer.fullscreenLandscape.value
        // A site's own fullscreen stays inside the card unless landscape is chosen; the card's button always goes full screen.
        val inCard = !fsIsPage && !landscape
        fsRotated = landscape
        fsView = view
        if (!inCard) {
            fsSaved = webRect?.let { android.graphics.Rect(it) }
            host.clipToOutline = false
            params.width = WindowManager.LayoutParams.MATCH_PARENT
            params.height = WindowManager.LayoutParams.MATCH_PARENT
            params.x = 0; params.y = 0
            runCatching { wm?.updateViewLayout(host, params) }
            webRect = android.graphics.Rect(0, 0, screen.x, screen.y)
        }
        if (fsIsPage) view.layoutParams = if (inCard) FrameLayout.LayoutParams(-1, -1) else fullscreenLayout(screen)
        else {
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            view.setBackgroundColor(android.graphics.Color.BLACK)
            host.addView(view, if (inCard) FrameLayout.LayoutParams(-1, -1) else fullscreenLayout(screen))
        }
        view.rotation = if (!inCard && fsRotated && screen.x < screen.y) 90f else 0f
        fun button(label: String, onClick: () -> Unit) = android.widget.TextView(this).apply {
            text = label
            setTextColor(android.graphics.Color.WHITE)
            textSize = 22f
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setBackgroundColor(0x66000000)
            setOnClickListener { onClick() }
        }
        val bar = android.widget.LinearLayout(this).apply {
            if (!inCard) addView(button("⟲") {
                fsRotated = !fsRotated
                val size = realScreenSize()
                fsView?.let { v -> v.layoutParams = fullscreenLayout(size); v.rotation = if (fsRotated && size.x < size.y) 90f else 0f }
            })
            if (!inCard) addView(button("⌨") { com.kyotaah.dinozaki.core.VideoPlayer.webTyping.value = !com.kyotaah.dinozaki.core.VideoPlayer.webTyping.value })
            addView(button("✕") { com.kyotaah.dinozaki.core.VideoPlayer.exitFullscreen() })
        }
        host.addView(bar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END).apply { topMargin = dp(if (inCard) 6 else 32); marginEnd = dp(8) })
        fsExtras += bar
    }

    private fun leaveWebFullscreen() {
        val view = fsView ?: return
        fsView = null
        val host = webHost
        val params = webParams
        host?.let { h ->
            if (fsIsPage) {
                view.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                view.rotation = 0f
            } else runCatching { h.removeView(view) }
            fsExtras.forEach { runCatching { h.removeView(it) } }
        }
        fsIsPage = false
        fsExtras.clear()
        val saved = fsSaved
        fsSaved = null
        if (host != null && params != null && saved != null) {
            host.clipToOutline = true
            params.width = saved.width(); params.height = saved.height()
            params.x = saved.left; params.y = saved.top
            runCatching { wm?.updateViewLayout(host, params) }
            webRect = saved
        }
    }

    /** Let the page's window take keyboard focus (typing) or give it back. */
    private fun setWebFocus(on: Boolean) {
        val host = webHost ?: return
        val params = webParams ?: return
        val flag = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        val flags = if (on) params.flags and flag.inv() else params.flags or flag
        if (flags != params.flags) {
            params.flags = flags
            runCatching { wm?.updateViewLayout(host, params) }
        }
        val input = getSystemService(InputMethodManager::class.java)
        val page = com.kyotaah.dinozaki.core.VideoPlayer.webView
        if (on) {
            // The window only gains input focus a moment after the layout change, so ask again a few times.
            for (delay in longArrayOf(0L, 200L, 600L)) host.postDelayed({
                page?.requestFocus()
                if (page != null) input?.showSoftInput(page, InputMethodManager.SHOW_IMPLICIT)
            }, delay)
        } else input?.hideSoftInputFromWindow(host.windowToken, 0)
    }

    private fun hideWebWindow() {
        if (fsView != null) com.kyotaah.dinozaki.core.VideoPlayer.exitFullscreen()
        webHost?.let { host ->
            runCatching { host.removeAllViews() }
            runCatching { wm?.removeView(host) }
        }
        webHost = null
        webParams = null
        webRect = null
        com.kyotaah.dinozaki.core.VideoPlayer.webTyping.value = false
    }

    private var constellation: FrameLayout? = null
    private val constellationParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        title = "DynamicIslandConstellation"
        cutoutAlways()
    }

    /** The constellation layer exists only while its setting is on, so it costs nothing otherwise. */
    private fun setConstellation(on: Boolean) {
        if (on == (constellation != null)) return
        if (on) {
            val compose = ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent { IslandTheme { ConstellationOverlay() } }
            }
            val root = FrameLayout(this).apply { addView(compose) }
            owner.attach(root)
            runCatching { wm?.addView(root, constellationParams) }.onSuccess { constellation = root }
        } else {
            constellation?.let { runCatching { wm?.removeView(it) } }
            constellation = null
        }
    }

    private val touchParams = WindowManager.LayoutParams(
        1,
        1,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        title = "DynamicIslandTouch"
        flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        x = -10
        y = -10
        cutoutAlways()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        SettingsRepo.init(this)
        // Android may reconnect this same service instance. Do not create duplicate collectors/windows.
        if (connected) {
            applyCurrentSettings()
            return
        }
        connected = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        IslandBus.landscape.value = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        readDisplayState()
        // Calculate the initial scene turn before Compose creates its first frame. The service can
        // start while another app is already in landscape, before any rotation callback is emitted.
        val initialSettings = SettingsRepo.current
        val initialLandscape = IslandBus.landscape.value ||
            IslandBus.displayRotation.value == -90 || IslandBus.displayRotation.value == 90
        IslandBus.contentRotation.value = com.kyotaah.dinozaki.data.landscapeContentRotation(
            initialLandscape, initialSettings.landscape, IslandBus.displayRotation.value,
        )
        // Поворот на 180° (из одной альбомной в другую) конфигурацию не меняет — о нём сообщает только экран
        runCatching { displays?.registerDisplayListener(displayListener, handler) }

        createWindows()
        KeepAliveService.sync(this)
        IslandTile.refresh(this)
        events = SystemEvents(this).also { runCatching { it.start() } }
        keyguardShown = keyguard?.isKeyguardLocked == true
        torch = TorchController(this).also { runCatching { it.start() } }
        privacy = PrivacyMonitor(this).also { runCatching { it.start() } }
        scope.launch {
            SettingsRepo.state.map { it.privacyLocation }.distinctUntilChanged().drop(1).collect { privacy?.registerLocation() }
        }
        alarm = TimerAlarm(this, scope).also { runCatching { it.start() } }
        calls = CallMonitor(this, scope).also { runCatching { it.start() } }
        navReader = NavScreenReader(this, scope)
        clockReader = ClockScreenReader(this, scope).also { ClockControl.reader = it }
        payReader = PayScreenReader(this, scope)
        scrollToTop = ScrollToTop(scope, { windows },
            canRun = { IslandBus.screenOn.value && !IslandBus.locked.value && !IslandBus.keyguard.value &&
                keyguard?.isKeyguardLocked == false && getSystemService(PowerManager::class.java)?.isInteractive == true },
            isExcluded = { pkg, cls -> pkg == packageName || pkg == "com.android.systemui" || isKeyboard(pkg, cls) },
            report = { result ->
                val message = when (result) {
                    ScrollTopResult.UNSUPPORTED -> tr("На этом экране нет доступной прокрутки вверх", "No supported upward scroll action on this screen")
                    ScrollTopResult.LIMIT_REACHED -> tr("Прокрутка остановлена. Повторите жест, чтобы продолжить.", "Scrolling stopped. Repeat the gesture to continue.")
                    else -> null
                }
                if (message != null) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            })
        alarmMonitor = AlarmMonitor(this).also { runCatching { it.start() } }
        WeatherRepo.start(this, scope)
        IslandBus.serviceRunning.value = display != null && touch != null
        faceUnlock = com.kyotaah.dinozaki.face.FaceUnlockController(this, scope).also { it.start() }
        networkRateMonitor = NetworkRates.monitor().also { it.start(scope) }

        // Входящий смахнули — он скрыт, пока звонит; перестал звонить — следующий входящий снова в острове.
        // Здесь, а не в острове: пока остров спрятан, он не рисуется и ничего бы не сбросил
        scope.launch {
            IslandBus.calls.map { calls -> calls.values.any { it.incoming } }.distinctUntilChanged()
                .collect { ringing -> if (!ringing) IslandBus.callHidden.value = false }
        }

        // То, что умеет только служба: скриншот, блокировка, выключение и прокрутка по жесту
        scope.launch {
            IslandBus.commands.collect { cmd ->
                when (cmd) {
                    ServiceCommand.SCREENSHOT -> screenshotWithoutIsland()
                    ServiceCommand.LOCK -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                    ServiceCommand.TURN_OFF -> disableSelf()
                    ServiceCommand.SCROLL_TOP -> scrollToTop?.request()
                }
            }
        }

        // Пока вводят ответ на уведомление, окну нужен фокус, иначе клавиатура не покажется
        scope.launch {
            IslandBus.reply.collect {
                keyboardSeen = false
                replySince = SystemClock.elapsedRealtime()
                setInputFocus(it != null)
            }
        }
        scope.launch { IslandBus.textInput.collect { setInputFocus(it || IslandBus.reply.value != null) } }
        // Звонит таймер, будильник «Часов» или входящий вызов: экран включается и не гаснет, пока звонит
        scope.launch {
            combine(IslandBus.timer, IslandBus.calls, IslandBus.ringingAlarms, IslandBus.screenOn) { t, calls, alarms, on ->
                (t?.ringing == true || calls.values.any { it.incoming } || alarms.isNotEmpty()) to on
            }.distinctUntilChanged().collect { (alert, on) -> onAlert(alert, on) }
        }
        // Экран погас — дальше будет экран блокировки, ждём его ухода; оплаты телефоном уже не будет
        scope.launch {
            IslandBus.screenOn.collect {
                applyCurrentSettings()
                if (!it) {
                    scrollToTop?.cancel()
                    IslandBus.shadeOpen.value = false
                    keyguardShown = true
                    PayMonitor.clearReady()
                }
            }
        }
        // Телефон заблокировали — отвечать с экрана блокировки нельзя
        scope.launch { IslandBus.locked.collect { if (it) { IslandBus.reply.value = null; scrollToTop?.cancel() } } }
        scope.launch { IslandBus.keyguard.collect { if (it) scrollToTop?.cancel() } }

        // Датчик не нужен при выключенном экране, статичных эффектах и экономии заряда.
        scope.launch {
            combine(SettingsRepo.state, IslandBus.screenOn, IslandBus.powerSave) { saved, on, saving ->
                val s = saved.forPowerSave(saving)
                s.liquidGlass && s.enabled && !s.reduceEffects && on
            }
                .distinctUntilChanged()
                .collect { refreshTilt() }
        }

        scope.launch {
            combine(SettingsRepo.state, IslandBus.landscape, IslandBus.offSchedule, IslandBus.keyguard, IslandBus.displayRotation) { s, land, _, kg, rot ->
                Placement(s, land, kg, rot)
            }.collect { p -> applySettings(p.s, p.landscape, p.keyguard, p.rotation) }
        }

        scope.launch {
            IslandBus.chrono.map { items -> items.values.any { it.screenRecording } }
                .distinctUntilChanged().collect { applyCurrentSettings() }
        }

        // «По расписанию»: проверяем ровно на границах часов и со включением экрана (пока телефон спит, ожидание стоит)
        scope.launch {
            val schedule = SettingsRepo.state.map { Triple(it.scheduleOn, it.scheduleFrom, it.scheduleTo) to it.hideOnAod }
                .distinctUntilChanged()
            combine(schedule, IslandBus.screenOn, IslandBus.displayState, IslandBus.screenWakeRevision) { (hours, hideOnAod), on, state, wake ->
                Triple(hours, wake, shouldUpdateDeadlines(on, state, hideOnAod))
            }.distinctUntilChanged()
                .collectLatest { (hours, _, updateDeadlines) ->
                    if (!updateDeadlines) return@collectLatest
                    val (on) = hours
                    while (true) {
                        val now = Calendar.getInstance()
                        IslandBus.offSchedule.value = !SettingsRepo.current.inSchedule(now.get(Calendar.HOUR_OF_DAY))
                        if (!on) break
                        val next = (now.clone() as Calendar).apply {
                            add(Calendar.HOUR_OF_DAY, 1)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        delay(next.timeInMillis - now.timeInMillis + 500)
                    }
                }
        }

        // Обновились — один раз карточка «Обновлено», как в ролике (первая установка молчит)
        val version = UpdateChecker.currentVersion(this)
        val seen = SettingsRepo.current.islandVersion
        if (seen != version) {
            if (seen.isNotEmpty() && SettingsRepo.current.autoUpdateCheck) {
                IslandBus.post(UpdateChecker.updatedNotice(this, version))
            }
            SettingsRepo.update { copy(islandVersion = version) }
        }

        // Пасхалка: та самая песня играет — остров празднует (эффектам хватает высоты окна)
        Egg.watch(this, scope)
    }

    private fun createWindows() {
        backdropClosed = false
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                IslandTheme {
                    LangScope {
                        // Rotate the whole scene in landscape; CAMERA changes its edge placement, TOP keeps it centered.
                        val rotation by IslandBus.contentRotation.collectAsState()
                        val savedSettings by SettingsRepo.state.collectAsState()
                        Rotated(
                            rotation,
                            topCenter = rotation != 0 && savedSettings.landscape == LandscapeMode.TOP,
                            capsuleHeightDp = savedSettings.heightDp.toInt(),
                        ) {
                            IslandOverlay(
                                // До целых пикселей: доли пикселя в конце пружины не двигают окна
                                onBodyBounds = { r ->
                                    val q = r.snapped()
                                    if (q != body) {
                                        body = q
                                        IslandBus.bodyCenter.value = if (q == Rect.Zero) null
                                            else androidx.compose.ui.geometry.Offset(q.center.x + displayParams.x, q.center.y + displayParams.y)
                                        onBoundsChanged()
                                    }
                                },
                                onBubbleBounds = { r -> val q = r.snapped(); if (q != bubble) { bubble = q; onBoundsChanged() } },
                                onIdleNetworkVisible = { NetworkRates.idleVisible.value = it },
                                rotation = rotation,
                                onBackdropSampler = { sampler ->
                                    backdropSampler = sampler
                                    if (sampler == null) { backdropGeometry = null; scheduleBackdrop() }
                                },
                                onBackdropShape = { geometry ->
                                    if (backdropGeometry != geometry) {
                                        backdropGeometry = geometry
                                        backdropGeometryAt = android.os.SystemClock.uptimeMillis()
                                        scheduleBackdrop()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        val drawRoot = object : FrameLayout(this) {
            // Пока вводят ответ, окно острова в фокусе и «Назад» приходит сюда: закрываем ввод, а не глотаем жест
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && IslandBus.reply.value != null) {
                    if (event.action == KeyEvent.ACTION_UP) IslandBus.reply.value = null
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        drawRoot.addView(compose)
        drawRoot.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> scheduleTouchWindow() }
        drawRoot.viewTreeObserver.addOnPreDrawListener {
            // Sample animated graphics-layer transforms even when content itself is cached.
            backdropSampler?.invoke()
            // Layout has supplied the current bounds; prepare the material before foreground draw.
            if (backdropPending) backdropUpdate.run()
            true
        }
        owner.create()
        owner.attach(drawRoot)
        val initialSettings = SettingsRepo.current
        val initialLandscape = IslandBus.landscape.value ||
            IslandBus.displayRotation.value == -90 || IslandBus.displayRotation.value == 90
        val initialPlacement = com.kyotaah.dinozaki.data.landscapePlacementRotation(
            initialLandscape, initialSettings.landscape, IslandBus.displayRotation.value,
        )
        placeDisplayWindow(initialSettings, initialPlacement)
        runCatching { wm?.addView(drawRoot, displayParams) }.onSuccess { display = drawRoot }

        scope.launch { SettingsRepo.state.collect { setConstellation(it.lyricsConstellation) } }
        scope.launch { com.kyotaah.dinozaki.core.VideoPlayer.webAnchor.collect { onWebAnchor(it) } }
        scope.launch { com.kyotaah.dinozaki.core.VideoPlayer.webTyping.collect { setWebFocus(it) } }
        scope.launch {
            kotlinx.coroutines.flow.combine(com.kyotaah.dinozaki.core.VideoPlayer.webFullscreen, com.kyotaah.dinozaki.core.VideoPlayer.webExpanded) { custom, whole ->
                custom ?: if (whole) com.kyotaah.dinozaki.core.VideoPlayer.webView else null
            }.collect {
                setWebFullscreen(it)
                if (it == null && webWanted == null) hideWebWindow()
            }
        }

        // With the LSPosed module active, the real status bar icons fade out and back (no overlay strip).
        scope.launch {
            combine(SettingsRepo.state, IslandBus.expanded) { st, open -> st.rootStatusFade && st.fadeStatusBar && !st.expandBelowStatusBar && open }
                .distinctUntilChanged().drop(1).collect { hidden -> sendStatusFade(if (hidden) 0f else 1f) }
        }

        val touchRoot = TouchRoot(this, { display }, { x, y -> onOutsideTouch(x, y) })
        runCatching { wm?.addView(touchRoot, touchParams) }.onSuccess { touch = touchRoot }
        // The faded status bar takes the colour of the app behind it, sampled just as a card opens.
        scope.launch {
            combine(SettingsRepo.state, IslandBus.expanded) { st, open -> open && st.fadeStatusBar && !st.rootStatusFade && !st.expandBelowStatusBar }
                .distinctUntilChanged().collectLatest { on ->
                    if (!on) { IslandBus.statusBarTint.value = null; return@collectLatest }
                    // Live: keep following whatever is under the bar (scrolling, videos, page changes) while the card is open.
                    while (true) { sampleStatusBar(); kotlinx.coroutines.delay(260) }
                }
        }
        scope.launch {
            combine(SettingsRepo.state, IslandBus.expanded, IslandBus.screenOn, IslandBus.powerSave, IslandBus.locked) {
                    _, _, _, _, _ -> Unit
            }.collect { scheduleBackdrop() }
        }
    }

    private fun sendStatusFade(alpha: Float) {
        runCatching {
            sendBroadcast(android.content.Intent("com.kyotaah.dinozaki.STATUS_FADE").setPackage("com.android.systemui")
                .putExtra("alpha", alpha).putExtra("duration", 220L))
        }
    }

    private var lastStatusShot = 0L
    private val STATUS_FX = floatArrayOf(0.02f, 0.07f, 0.13f, 0.19f, 0.25f, 0.31f, 0.69f, 0.75f, 0.81f, 0.87f, 0.93f, 0.98f)
    private val STATUS_SAMPLES get() = STATUS_FX.size

    /** Reads four colours from the row just under the status bar, away from the island itself. */
    private fun sampleStatusBar() {
        if (android.os.Build.VERSION.SDK_INT < 30) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastStatusShot < 240) return
        lastStatusShot = now
        runCatching {
            takeScreenshot(android.view.Display.DEFAULT_DISPLAY, mainExecutor, object : android.accessibilityservice.AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: android.accessibilityservice.AccessibilityService.ScreenshotResult) {
                    val buffer = result.hardwareBuffer
                    val space = result.colorSpace
                    scope.launch(kotlinx.coroutines.Dispatchers.Default) {
                        val colors = runCatching {
                            val hw = android.graphics.Bitmap.wrapHardwareBuffer(buffer, space) ?: return@runCatching null
                            val soft = hw.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                            hw.recycle()
                            val res = resources
                            val id = res.getIdentifier("status_bar_height", "dimen", "android")
                            val bar = if (id > 0) res.getDimensionPixelSize(id) else (24 * res.displayMetrics.density).toInt()
                            val y = (bar + 2).coerceIn(0, soft.height - 3)
                            // The middle is where the island sits, so sample both sides and let the strip join them.
                            val out = IntArray(STATUS_SAMPLES)
                            STATUS_FX.forEachIndexed { i, fx ->
                                val x = (soft.width * fx).toInt().coerceIn(6, soft.width - 7)
                                var r = 0; var g = 0; var b = 0; var n = 0
                                for (dx in -6..6 step 3) for (dy in 0..2) {
                                    val c = soft.getPixel(x + dx, y + dy)
                                    r += android.graphics.Color.red(c); g += android.graphics.Color.green(c); b += android.graphics.Color.blue(c); n++
                                }
                                out[i] = android.graphics.Color.rgb(r / n, g / n, b / n)
                            }
                            soft.recycle()
                            out
                        }.getOrNull()
                        runCatching { buffer.close() }
                        if (colors != null) IslandBus.statusBarTint.value = colors
                    }
                }

                override fun onFailure(errorCode: Int) = Unit
            })
        }
    }

    /**
     * Касание мимо раскрытого острова сворачивает его, если не включено сохранение карточки.
     * Касание мимо поля ответа закрывает ввод по прежнему правилу клавиатуры.
     * Нажатия на клавиатуру тоже приходят сюда как «мимо» (она — отдельное окно), а где именно
     * коснулись, система не сообщает. Поэтому, пока клавиатура на экране, ввод не закрываем:
     * его закрывает «Назад» (клавиатура прячется) или смахивание плашки вверх.
     */
    private fun onOutsideTouch(x: Float, y: Float) {
        // Touches on the video page's own window are not "outside" the card.
        if (webRect?.contains(x.toInt(), y.toInt()) == true) return
        val replyOpen = IslandBus.reply.value != null
        // A playing video pins the card open until the player's lock button allows hiding it again.
        val video = com.kyotaah.dinozaki.core.VideoPlayer.state.value
        val videoPinned = video != null && video.playing && !video.outsideHide
        when (com.kyotaah.dinozaki.core.outsideTouchDecision(IslandBus.expanded.value, IslandBus.messageDetail.value,
            replyOpen, replyOpen && keyboardShown(), SettingsRepo.current.keepExpandedOnOutsideTouch || videoPinned)) {
            com.kyotaah.dinozaki.core.OutsideTouchDecision.KEEP -> Unit
            com.kyotaah.dinozaki.core.OutsideTouchDecision.CLOSE_REPLY -> IslandBus.reply.value = null
            com.kyotaah.dinozaki.core.OutsideTouchDecision.COLLAPSE -> {
                IslandBus.messageDetail.value = false
                Controls.collapse()
            }
        }
    }

    /** Видна ли клавиатура. Если список окон недоступен, считаем, что видна, — так ввод не оборвётся. */
    private fun keyboardShown(): Boolean = withWindowSnapshot { keyboardShown(it) }

    private fun keyboardShown(openWindows: List<AccessibilityWindowInfo>): Boolean = runCatching {
        openWindows.isEmpty() || openWindows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
    }.getOrDefault(true)

    private fun applyCurrentSettings() {
        applySettings(SettingsRepo.current, IslandBus.landscape.value,
            IslandBus.keyguard.value, IslandBus.displayRotation.value)
        scheduleBackdrop()
    }

    private fun scheduleBackdrop() {
        val s = SettingsRepo.current
        val gameModeActive = s.gameMode && IslandBus.gameModeActive.value
        if (backdropClosed || (backdrop == null && bubbleBackdrop == null &&
                (!s.hasBackdropGlass || gameModeActive || Build.VERSION.SDK_INT < 31))) return
        if (!s.enabled || !visible || !IslandBus.screenOn.value || IslandBus.locked.value ||
            IslandBus.powerSave.value || s.reduceEffects || !s.hasBackdropGlass || gameModeActive) {
            backdrop?.hide(); bubbleBackdrop?.hide()
        }
        if (backdropPending) return
        backdropPending = true
        val view = display
        if (view?.isAttachedToWindow == true) view.postInvalidateOnAnimation()
        else handler.post(backdropUpdate)
    }

    private fun updateBackdrop() {
        val s = SettingsRepo.current
        if (s.gameMode && IslandBus.gameModeActive.value) {
            backdrop?.hide(); bubbleBackdrop?.hide()
            return
        }
        val geometry = backdropGeometry
        val cardGlass = geometry != null && s.usesBackdropBlur(geometry.card)
        val pillGlass = !IslandBus.expanded.value && s.usesBackdropBlur(false)
        val anyGlass = cardGlass || pillGlass
        val allowed = backdropAllowed(anyGlass, s.enabled, visible && display?.alpha == 1f,
            IslandBus.screenOn.value, IslandBus.locked.value, IslandBus.powerSave.value, s.reduceEffects, geometry?.usable == true)
        if (!allowed || Build.VERSION.SDK_INT < 31) {
            backdrop?.hide(); bubbleBackdrop?.hide()
            if (!s.hasBackdropGlass) {
                backdrop?.close(); backdrop = null
                bubbleBackdrop?.close(); bubbleBackdrop = null
            }
            return
        }
        val view = display ?: return
        val settling = android.os.SystemClock.uptimeMillis() - backdropGeometryAt < 110L
        if (settling) {
            backdrop?.hide()
            handler.removeCallbacks(backdropSettle)
            handler.postDelayed(backdropSettle, 130L)
        } else if (geometry != null && s.usesBackdropBlur(geometry.card) &&
            backdropTransmits(s, geometry.card) && !body.isEmpty && !geometry.area.isEmpty) {
            val layer = backdrop ?: IslandBackdropBlur(this, view).also { backdrop = it }
            layer.update(android.graphics.Rect(ceil(geometry.area.left).toInt(), ceil(geometry.area.top).toInt(),
                floor(geometry.area.right).toInt(), floor(geometry.area.bottom).toInt()), geometry.bottomRadius, true,
                geometry.topRadius, strengthPercent = s.glassBlurStrengthFor(geometry.card))
        } else backdrop?.hide()
        if (!IslandBus.expanded.value && !bubble.isEmpty && s.usesBackdropBlur(false) && backdropTransmits(s, card = false)) {
            val layer = bubbleBackdrop ?: IslandBackdropBlur(this, view).also { bubbleBackdrop = it }
            layer.update(android.graphics.Rect(floor(bubble.left).toInt(), floor(bubble.top).toInt(),
                ceil(bubble.right).toInt(), ceil(bubble.bottom).toInt()), minOf(bubble.width, bubble.height)/2f, true,
                strengthPercent = s.glassBlurStrengthFor(false))
        } else bubbleBackdrop?.hide()
    }

    private fun isAmbientDisplay(): Boolean {
        val state = IslandBus.displayState.value
        return !IslandBus.screenOn.value || state == Display.STATE_DOZE || state == Display.STATE_DOZE_SUSPEND || state == Display.STATE_OFF
    }

    private fun applySettings(s: IslandSettings, landscape: Boolean, keyguard: Boolean, rotation: Int) {
        IslandType.apply(this, s)
        // Read SystemUI panel identifiers only for features that react to the notification shade.
        val checkShade = s.collapseOnShade || s.faceUnlockOnly
        if (!checkShade) IslandBus.shadeOpen.value = false
        serviceInfo?.let { info ->
            val wanted = if (checkShade) info.flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                else info.flags and AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS.inv()
            if (wanted != info.flags) {
                info.flags = wanted
                runCatching { serviceInfo = info }
            }
        }
        val actualLandscape = landscape || rotation == -90 || rotation == 90
        visible = s.enabled && !(s.hideWhileRecording && IslandBus.chrono.value.values.any { it.screenRecording }) &&
            !(actualLandscape && s.landscape == LandscapeMode.HIDE) && !IslandBus.offSchedule.value &&
            // Face unlock has its own lock-screen card. Keep the host window alive for it,
            // while IslandOverlay suppresses the normal island content in this mode.
            !(keyguard && s.lockScreen == LockScreenMode.HIDE && !s.faceUnlockOnly) &&
            !(s.hideOnAod && isAmbientDisplay())
        // All visible landscape content rotates upright. Only CAMERA moves the window to the side edge;
        // TOP keeps the same content rotation while remaining centered on the top edge.
        val contentTurn = com.kyotaah.dinozaki.data.landscapeContentRotation(actualLandscape, s.landscape, rotation)
        val placementTurn = com.kyotaah.dinozaki.data.landscapePlacementRotation(actualLandscape, s.landscape, rotation)
        IslandBus.contentRotation.value = contentTurn
        IslandBus.overlayVisible.value = visible
        display?.visibility = if (visible) View.VISIBLE else View.GONE
        // A configuration callback can arrive before the window manager has resized an overlay.
        // Request a fresh Compose measure after the new rotation state has been published.
        display?.requestLayout()
        display?.invalidate()
        // Остров спрятан — выключен, вне расписания, на экране блокировки или в повороте (скажем, смотрят видео):
        // Compose в его окне не рисует и не просыпается ради анимаций и эквалайзера, пока остров снова не покажется.
        // С погашенным экраном так не делаем: включили экран — остров сразу показывает то, что есть сейчас,
        // а украшения и без того ждут экрана
        owner.setActive(visible)
        refreshTilt()
        if (!visible) Controls.collapse()
        if (placeDisplayWindow(s, placementTurn)) display?.let { v -> runCatching { wm?.updateViewLayout(v, displayParams) } }
        updateTouchWindow()
    }

    /**
     * Где окно острова: обычно — полоса сверху во всю ширину, высотой с раскрытый остров; «У камеры»
     * в альбомной ориентации — такая же полоса вдоль края с камерой. Возвращает true, если что-то поменялось.
     */
    private fun placeDisplayWindow(s: IslandSettings, rotation: Int): Boolean {
        val band = dp(windowBandDp(s))
        val offsetDp = s.topOffsetDp - ISLAND_PAD_DP
        val offset = if (offsetDp % 1f == 0f) dp(offsetDp.toInt()) else
            kotlin.math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, offsetDp, resources.displayMetrics)).toInt()
        val p = displayParams
        val old = listOf(p.width, p.height, p.x, p.y, p.gravity)
        if (rotation == 0) {
            p.width = WindowManager.LayoutParams.MATCH_PARENT
            p.height = band
            p.gravity = Gravity.TOP or Gravity.START
            p.x = 0
            p.y = offset
        } else {
            p.width = band
            p.height = WindowManager.LayoutParams.MATCH_PARENT
            p.gravity = (if (rotation < 0) Gravity.LEFT else Gravity.RIGHT) or Gravity.TOP
            p.x = offset
            p.y = 0
        }
        return old != listOf(p.width, p.height, p.x, p.y, p.gravity)
    }

    /** Поворот экрана: камера слева (90°) — остров повёрнут на −90°, камера справа (270°) — на 90°. */
    private fun readDisplayState(configurationLandscapeHint: Boolean? = null) {
        val current = runCatching { displays?.getDisplay(Display.DEFAULT_DISPLAY) }.getOrNull()
        IslandBus.displayState.value = current?.state ?: Display.STATE_UNKNOWN
        val rotation = current?.rotation ?: Surface.ROTATION_0
        screenRotation = rotation

        // OEMs can keep either the service Configuration or Display.getRealSize() stale during
        // rotation. Combine every independent viewport signal instead of letting one stale value
        // overwrite a correct landscape callback.
        val bounds = Point()
        val hasBounds = current != null && runCatching {
            current.getRealSize(bounds)
            bounds.x > 0 && bounds.y > 0
        }.getOrDefault(false)
        val metrics = resources.displayMetrics
        val configurationLandscape = configurationLandscapeHint
            ?: (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
        val quarterTurn = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
        val boundsLandscape = hasBounds && bounds.x > bounds.y
        val metricsLandscape = metrics.widthPixels > metrics.heightPixels
        IslandBus.landscape.value =
            configurationLandscape || quarterTurn || boundsLandscape || metricsLandscape

        IslandBus.displayRotation.value = when (rotation) {
            Surface.ROTATION_90 -> -90
            Surface.ROTATION_270 -> 90
            else -> 0
        }
    }

    /** Refresh display state and force the accessibility overlay through a fresh window measure. */
    private fun refreshDisplayOrientation(configurationLandscapeHint: Boolean? = null) {
        readDisplayState(configurationLandscapeHint)
        applyCurrentSettings()
        display?.let { view ->
            view.requestLayout()
            view.invalidate()
            runCatching { wm?.updateViewLayout(view, displayParams) }
        }
    }

    /**
     * Скриншот без острова. Системный скриншот кнопками острову не подвластен: Android не даёт прятать
     * наложение от него. Поэтому снимок делает сам остров: окно становится прозрачным, через кадр-другой
     * Android снимает экран уже без него, потом остров возвращается.
     */
    private fun screenshotWithoutIsland() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        Controls.collapse()
        backdrop?.hide()
        bubbleBackdrop?.hide()
        val view = display ?: return
        view.alpha = 0f
        handler.removeCallbacks(shoot)
        handler.removeCallbacks(showAgain)
        handler.postDelayed(shoot, 250)
        handler.postDelayed(showAgain, 1_600)
    }

    private fun onBoundsChanged() {
        scheduleBackdrop()
        scheduleTouchWindow()
    }

    private fun scheduleTouchWindow() {
        if (touchPending) return
        touchPending = true
        val view = display
        if (view?.isAttachedToWindow == true) view.postOnAnimation(touchUpdate)
        else handler.post(touchUpdate)
    }

    private fun updateTouchWindow(exact: Boolean = false) {
        val view = touch ?: return
        val area = when {
            body.isEmpty -> bubble
            bubble.isEmpty -> body
            else -> Rect(
                minOf(body.left, bubble.left), minOf(body.top, bubble.top),
                maxOf(body.right, bubble.right), maxOf(body.bottom, bubble.bottom),
            )
        }
        val origin = IntArray(2)
        display?.getLocationOnScreen(origin)
        val left = origin[0] + floor(area.left).toInt()
        val right = origin[0] + ceil(area.right).toInt()
        val bottom = origin[1] + ceil(area.bottom).toInt()
        val top = maxOf(origin[1] + floor(area.top).toInt(), if (IslandBus.contentRotation.value == 0) dp(STATUS_BAR_SWIPE_DP) else 0)
        val usable = visible && IslandBus.screenOn.value && !area.isEmpty && bottom > top && right > left
        var x = if (usable) left else -10
        var y = if (usable) top else -10
        var w = if (usable) right - left else 1
        var h = if (usable) bottom - top else 1
        if (usable && !exact && touchParams.width > 1) {
            // While the island changes size, resizing this window every frame is an IPC and a relayout per frame.
            // Grow it ahead of the animation in big steps and trim it once things settle.
            val curRight = touchParams.x + touchParams.width
            val curBottom = touchParams.y + touchParams.height
            val grew = x < touchParams.x || y < touchParams.y || x + w > curRight || y + h > curBottom
            if (grew) {
                val pad = dp(96)
                val screenW = resources.displayMetrics.widthPixels
                val nx = maxOf(0, minOf(x, touchParams.x) - pad)
                val nr = minOf(screenW, maxOf(x + w, curRight) + pad)
                val nb = maxOf(y + h, curBottom) + pad
                x = nx; w = nr - nx; h = nb - y
            } else {
                handler.removeCallbacks(touchSettle)
                handler.postDelayed(touchSettle, 160)
                return
            }
            handler.removeCallbacks(touchSettle)
            handler.postDelayed(touchSettle, 160)
        }
        val flags = if (usable) touchParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else touchParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        if (touchParams.x == x && touchParams.y == y && touchParams.width == w && touchParams.height == h &&
            touchParams.flags == flags
        ) return
        touchParams.x = x
        touchParams.y = y
        touchParams.width = w
        touchParams.height = h
        touchParams.flags = flags
        runCatching { wm?.updateViewLayout(view, touchParams) }
    }

    private fun refreshTilt() {
        val s = SettingsRepo.current.forPowerSave(IslandBus.powerSave.value)
        setTiltEnabled(visible && s.liquidGlass && s.enabled && !s.reduceEffects && IslandBus.screenOn.value)
    }

    private fun setTiltEnabled(on: Boolean) {
        if (on == tiltOn) return
        tiltOn = on
        val sm = getSystemService(SensorManager::class.java) ?: return
        if (on) {
            val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            sm.registerListener(tiltListener, sensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sm.unregisterListener(tiltListener)
            tiltFilter.reset()
            IslandBus.glassTilt.value = GlassTilt.Zero
        }
    }

    private fun setInputFocus(on: Boolean) {
        val view = display ?: return
        val flag = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        val flags = if (on) displayParams.flags and flag.inv() else displayParams.flags or flag
        if (flags == displayParams.flags) return
        displayParams.flags = flags
        displayParams.softInputMode = if (on) WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        else WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
        runCatching { wm?.updateViewLayout(view, displayParams) }
    }

    /**
     * Звонит таймер или идёт входящий вызов — экран включается и не гаснет. Если его выключили кнопкой
     * питания, пока звонит, остров больше не включает его до следующего звонка.
     */
    private fun onAlert(alert: Boolean, screenOn: Boolean) {
        if (!alert) {
            wakeBlocked = false
        } else if (alerting && lastScreenOn && !screenOn) {
            wakeBlocked = true
        }
        // Настройка «Включать экран» выключена — остров экран не трогает
        val wake = SettingsRepo.current.wakeForAlerts
        if (wake && alert && !alerting && !screenOn) ScreenWaker.wake(this, scope) { alerting && !wakeBlocked }
        alerting = alert
        lastScreenOn = screenOn
        setAlarmScreen(keepOn = wake && alert, turnOn = wake && alert && !wakeBlocked)
    }

    /**
     * Флаг «включить экран» у окна без Activity система выполняет при каждой его перекладке, если экран
     * погашен, — так остров будит телефон сам. «Не гасить экран» держит его включённым, пока звонит.
     */
    @Suppress("DEPRECATION")
    private fun setAlarmScreen(keepOn: Boolean, turnOn: Boolean) {
        val view = display ?: return
        val mask = WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        var flags = displayParams.flags and mask.inv()
        if (keepOn) flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (turnOn) flags = flags or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        if (flags == displayParams.flags) return
        displayParams.flags = flags
        runCatching { wm?.updateViewLayout(view, displayParams) }
    }

    /**
     * Высота окна острова: раскрытый остров, карточка уведомления и список истории помещаются с запасом,
     * а с крупным текстом из «Оформления» — ещё выше.
     */
    private fun windowBandDp(s: IslandSettings): Int = maxOf(
        (WINDOW_BAND_DP * maxOf(1f, s.contentScale / 100f)).toInt(),
        s.expandedMaxHeight.coerceIn(180, 480) + 2 * ISLAND_PAD_DP,
    ) + (if (s.expandBelowStatusBar) 96 else 0)

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        scrollToTop?.onAccessibilityEvent(event)
        when (event?.eventType) {
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> onWindowsChanged(event)
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindowState(event)
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                clockReader?.onContentChanged(event)
                payReader?.onContentChanged(event)
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> clockReader?.onClicked(event)
        }
    }

    /**
     * Пока открыты «Часы» или кошелёк, службе нужны изменения их экрана и нажатия — так таймер в острове
     * появляется сразу, а «Оплачено» — как только кошелёк показал сумму. В остальное время эти события
     * выключены: их много, а остров они не касаются.
     */
    private fun setScreenEvents(on: Boolean) {
        if (on == screenEvents) return
        screenEvents = on
        val info = serviceInfo ?: return
        val extra = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or AccessibilityEvent.TYPE_VIEW_CLICKED
        info.eventTypes = if (on) info.eventTypes or extra else info.eventTypes and extra.inv()
        runCatching { serviceInfo = info }
    }

    /**
     * Best effort from the accessible SystemUI tree. Never mistake the lock screen, keyboard or a
     * generic full-screen system window for the shade; OEMs without exposed panel IDs stay unchanged.
     */
    private fun updateShadeState(openWindows: List<AccessibilityWindowInfo>, collapseOnShade: Boolean) {
        if (keyguard?.isKeyguardLocked == true) {
            IslandBus.shadeOpen.value = false
            return
        }
        val open = runCatching { openWindows.any(::isShadeWindow) }.getOrDefault(false)
        if (open != IslandBus.shadeOpen.value) {
            IslandBus.shadeOpen.value = open
            if (open && collapseOnShade) {
                IslandBus.reply.value = null
                Controls.collapse()
            }
        }
    }

    @Suppress("DEPRECATION") // Node recycling is still useful on Android 12 and earlier.
    private fun isShadeWindow(window: AccessibilityWindowInfo): Boolean {
        if (window.type != AccessibilityWindowInfo.TYPE_SYSTEM || !window.isActive) return false
        val root = window.root ?: return false
        val pending = java.util.ArrayDeque<AccessibilityNodeInfo>()
        pending.add(root)
        var remaining = 128
        try {
            if (root.packageName?.toString() != "com.android.systemui") return false
            while (pending.isNotEmpty()) {
                val node = pending.removeFirst()
                remaining--
                try {
                    if (node.isVisibleToUser && ShadeDetection.isPanel(node.viewIdResourceName.orEmpty(), node.className?.toString().orEmpty())) {
                        return true
                    }
                    val childLimit = minOf(node.childCount, remaining - pending.size)
                    for (i in 0 until childLimit) node.getChild(i)?.let(pending::add)
                } finally {
                    node.recycle()
                }
            }
            return false
        } finally {
            pending.forEach { it.recycle() }
        }
    }

    @Suppress("DEPRECATION")
    private inline fun <T> withWindowSnapshot(action: (List<AccessibilityWindowInfo>) -> T): T {
        val list = runCatching { windows.orEmpty() }.getOrDefault(emptyList())
        try {
            return action(list)
        } finally {
            list.forEach { it.recycle() }
        }
    }

    /** Пока открыт ввод ответа: клавиатуру спрятали («Назад») — ввод закрывается, как в шторке. */
    private fun onWindowsChanged(event: AccessibilityEvent) {
        if (!IslandBus.screenOn.value) return
        checkUnlock()
        val settings = SettingsRepo.current
        val checkShade = settings.collapseOnShade || settings.faceUnlockOnly
        val foregroundChanges = AccessibilityEvent.WINDOWS_CHANGE_ACTIVE or AccessibilityEvent.WINDOWS_CHANGE_FOCUSED or
            AccessibilityEvent.WINDOWS_CHANGE_ADDED or AccessibilityEvent.WINDOWS_CHANGE_REMOVED
        val checkForeground = !IslandBus.keyguard.value && (Build.VERSION.SDK_INT < 28 || event.windowChanges and foregroundChanges != 0)
        if (!checkShade && !checkForeground && IslandBus.reply.value == null) return
        withWindowSnapshot { openWindows ->
            if (checkShade) updateShadeState(openWindows, settings.collapseOnShade)
            if (checkForeground) {
                foregroundWindow(openWindows)?.let { (pkg, cls) ->
                    if (pkg != IslandBus.foregroundPackage.value) updateForeground(pkg, cls)
                }
            }
            if (IslandBus.reply.value == null) return
            if (keyboardShown(openWindows)) {
                keyboardSeen = true
            } else if (keyboardSeen && SystemClock.elapsedRealtime() - replySince > 1000) {
                // Первую секунду не смотрим: клавиатура другого приложения может спрятаться перед нашей
                IslandBus.reply.value = null
            }
        }
    }

    /**
     * Экран блокировки ушёл — разблокировка показывается сразу, не дожидаясь USER_PRESENT. И наоборот:
     * если блокировка включилась позже экрана (блокировка через несколько секунд), замок появится и тогда.
     */
    private fun checkUnlock() {
        if (!keyguardShown && IslandBus.screenOn.value && !IslandBus.keyguard.value && keyguard?.isKeyguardLocked == true) {
            keyguardShown = true
            IslandBus.keyguard.value = true
            IslandBus.locked.value = keyguard?.isDeviceLocked == true
            return
        }
        if (!keyguardShown || !IslandBus.screenOn.value) return
        if (keyguard?.isKeyguardLocked == false) {
            keyguardShown = false
            faceUnlock?.onDevicePresent()
            events?.onUnlocked()
        }
    }

    private fun onWindowState(event: AccessibilityEvent) {
        if (!IslandBus.screenOn.value) return
        val settings = SettingsRepo.current
        withWindowSnapshot { openWindows ->
            if (settings.collapseOnShade || settings.faceUnlockOnly) updateShadeState(openWindows, settings.collapseOnShade)
            val pkg = event.packageName?.toString() ?: return
            // Шторка, клавиатура и сам остров не меняют «открытое приложение»
            val cls = event.className?.toString().orEmpty()
            if (pkg == "com.android.systemui" || isKeyboard(pkg, cls)) return
            // Окно оплаты из сервисов Google (поднесли телефон к терминалу) — не «открытое приложение»
            if (pkg == PayMonitor.GMS && PayScreenParser.isGooglePaymentCandidate(cls)) {
                payReader?.onTapAndPay()
                setScreenEvents(true)
                return
            }
            if (pkg == packageName && !cls.endsWith("Activity")) return
            val focused = foregroundWindow(openWindows)
            if (focused == null || pkg == focused.first) updateForeground(pkg, cls)
        }
    }

    private fun foregroundWindow(openWindows: List<AccessibilityWindowInfo>): Pair<String, String>? = runCatching {
        openWindows.asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.isActive || it.isFocused) }
            .sortedByDescending { it.isActive }
            .mapNotNull { window ->
                val root = window.root ?: return@mapNotNull null
                val pkg = root.packageName?.toString().orEmpty()
                val cls = root.className?.toString().orEmpty()
                @Suppress("DEPRECATION")
                root.recycle()
                (pkg to cls).takeIf {
                    pkg.isNotBlank() && pkg != "com.android.systemui" && !isKeyboard(pkg, cls) &&
                        !(pkg == PayMonitor.GMS && PayScreenParser.isGooglePaymentCandidate(cls))
                }
            }.firstOrNull()
    }.getOrNull()

    private fun updateForeground(pkg: String, cls: String) {
        // Открыли банк или кошелёк из другого приложения — подсказка оплаты; ушли из него — подсказка уходит
        PayMonitor.onForeground(pkg)
        if (IslandBus.foregroundPackage.value != pkg && pkg != packageName) PayMonitor.onAppOpened(this, pkg)
        // Открыт навигатор — читаем с его экрана расстояние и манёвр, ушли из него — перестаём
        navReader?.onForeground(pkg)
        // Открыты «Часы» — читаем с экрана таймер и секундомер (если их уведомления выключены)
        clockReader?.onForeground(pkg)
        // Открыт кошелёк или банк — смотрим, когда он покажет сумму оплаты
        payReader?.onForeground(pkg, cls)
        setScreenEvents(clockReader?.active == true || payReader?.active == true)
        IslandBus.foregroundPackage.value = pkg
    }

    /**
     * Окно клавиатуры: у всех клавиатур это android.inputmethodservice.SoftInputWindow, на всякий
     * случай сверяемся и со списком включённых клавиатур (обновляется раз в минуту).
     */
    private fun isKeyboard(pkg: String, cls: String): Boolean {
        if (cls.contains("inputmethod", ignoreCase = true)) return true
        val now = SystemClock.elapsedRealtime()
        val snapshot = imeSnapshot
        if (snapshot.checkedAt == 0L || now - snapshot.checkedAt > 60_000) {
            val packages = runCatching {
                getSystemService(InputMethodManager::class.java)?.enabledInputMethodList.orEmpty().map { it.packageName }.toSet()
            }.getOrDefault(emptySet())
            // Accessibility actions also consult this cache from their worker thread.
            imeSnapshot = ImeSnapshot(now, packages)
        }
        return pkg in imeSnapshot.packages
    }

    override fun onInterrupt() { scrollToTop?.cancel() }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        scrollToTop?.cancel()
        // Pass the callback's configuration directly: Resources may still expose the previous
        // orientation for one frame on some XOS builds.
        val configurationLandscape = when (newConfig.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> true
            Configuration.ORIENTATION_PORTRAIT -> false
            else -> null
        }
        refreshDisplayOrientation(configurationLandscape)
    }

    override fun onDestroy() {
        IslandBus.pinnedActivity.value = null
        faceUnlock?.stop(); faceUnlock = null
        IslandBus.overlayVisible.value = false
        NetworkRates.idleVisible.value = false
        networkRateMonitor?.stop(); networkRateMonitor = null
        backdropClosed = true
        backdropSampler = null
        display?.removeCallbacks(backdropUpdate)
        backdropPending = false
        handler.removeCallbacks(backdropUpdate)
        handler.removeCallbacks(backdropSettle)
        backdrop?.close(); backdrop = null
        bubbleBackdrop?.close(); bubbleBackdrop = null
        // Остров выключили в спец. возможностях — держать его процесс больше незачем
        stopService(Intent(this, KeepAliveService::class.java))
        handler.removeCallbacks(shoot)
        handler.removeCallbacks(showAgain)
        display?.removeCallbacks(touchUpdate)
        handler.removeCallbacks(touchSettle)
        handler.removeCallbacks(touchUpdate)
        runCatching { displays?.unregisterDisplayListener(displayListener) }
        IslandBus.egg.value = false
        setTiltEnabled(false)
        IslandBus.serviceRunning.value = false
        IslandBus.displayState.value = Display.STATE_UNKNOWN
        IslandBus.shadeOpen.value = false
        IslandTile.refresh(this)
        events?.stop()
        torch?.stop()
        privacy?.stop()
        sendStatusFade(1f)
        alarm?.stop()
        calls?.stop()
        navReader?.stop()
        clockReader?.stop()
        payReader?.stop()
        scrollToTop?.cancel()
        ClockControl.reader = null
        alarmMonitor?.stop()
        scope.cancel()
        setConstellation(false)
        handler.removeCallbacks(webApply)
        hideWebWindow()
        touch?.let { runCatching { wm?.removeView(it) } }
        display?.let { runCatching { wm?.removeView(it) } }
        touch = null
        display = null
        owner.destroy()
        super.onDestroy()
    }
}

private fun WindowManager.LayoutParams.cutoutAlways() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
}

/** Невидимое окно над островом: пересылает касания в окно рисования. */
@SuppressLint("ViewConstructor")
class TouchRoot(
    context: Context,
    private val target: () -> View?,
    private val onOutside: (Float, Float) -> Unit,
) : View(context) {
    private val origin = IntArray(2)

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            onOutside(ev.rawX, ev.rawY)
            return true
        }
        val view = target() ?: return false
        view.getLocationOnScreen(origin)
        val copy = MotionEvent.obtain(ev)
        // rawX - x — это левый верхний угол окна касаний на экране
        copy.offsetLocation(ev.rawX - ev.x - origin[0], ev.rawY - ev.y - origin[1])
        view.dispatchTouchEvent(copy)
        copy.recycle()
        return true
    }
}

/** Высота окна острова без поправки на крупный текст, dp */
private const val WINDOW_BAND_DP = 480
private const val STATUS_BAR_SWIPE_DP = 8

/** Границы до целых пикселей наружу */
private fun Rect.snapped() = Rect(floor(left), floor(top), ceil(right), ceil(bottom))

/** Что определяет, где и виден ли остров: настройки, поворот, экран блокировки. */
private data class Placement(val s: IslandSettings, val landscape: Boolean, val keyguard: Boolean, val rotation: Int)

/** Immutable cache shared by the service callbacks and the scroll action worker. */
private data class ImeSnapshot(val checkedAt: Long, val packages: Set<String>)
