package com.kyotaah.dinozaki.island

import com.kyotaah.dinozaki.data.CompactTrackInfo
import com.kyotaah.dinozaki.data.PlayerStyle
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.pow
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyotaah.dinozaki.core.BatteryInfo
import com.kyotaah.dinozaki.core.ChronoInfo
import com.kyotaah.dinozaki.core.Controls
import com.kyotaah.dinozaki.core.IslandBus
import com.kyotaah.dinozaki.core.Lyrics
import com.kyotaah.dinozaki.core.NoticeStyle
import com.kyotaah.dinozaki.core.RecordingKind
import com.kyotaah.dinozaki.core.Tints
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.core.trf
import com.kyotaah.dinozaki.data.usesCardSurface
import com.kyotaah.dinozaki.data.messageStyleFor
import com.kyotaah.dinozaki.data.BubbleSide
import com.kyotaah.dinozaki.data.Elasticity
import com.kyotaah.dinozaki.data.MessageStyle
import com.kyotaah.dinozaki.data.ExpandStyle
import com.kyotaah.dinozaki.data.IslandSettings
import com.kyotaah.dinozaki.data.LockScreenMode
import com.kyotaah.dinozaki.data.SettingsRepo
import com.kyotaah.dinozaki.data.forGameMode
import com.kyotaah.dinozaki.data.shouldTimeOutIdle
import com.kyotaah.dinozaki.data.shouldUpdateDeadlines
import com.kyotaah.dinozaki.data.TapAction
import com.kyotaah.dinozaki.service.CallMonitor
import com.kyotaah.dinozaki.service.NavScreen
import com.kyotaah.dinozaki.service.Inbox
import com.kyotaah.dinozaki.service.PayMonitor
import com.kyotaah.dinozaki.service.TrackRhythm
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/** Пример активности для подбора ширины: стрелка направо и «300 м». */
private val WidthDemo = com.kyotaah.dinozaki.core.LiveInfo(
    key = "width-demo", pkg = "", kind = com.kyotaah.dinozaki.core.LiveKind.NAV, title = "", text = "", sub = "",
    icon = null, art = null, postTime = 0L, open = null, distance = tr("300 м", "300 m"), turn = com.kyotaah.dinozaki.core.Turn.RIGHT,
)

/** Цвет острова на экране «Размер и положение»: его нужно спрятать под вырезом камеры. */
val CalibrationRed = Color(0xFFFF6B6B)

/** Запас вокруг острова в окне: под тень, «желе» и пузырь. */
const val ISLAND_PAD_DP = 12

private data class Frame(
    val activityId: String,
    val expanded: Boolean,
    val packageName: String?,
    val presentation: String?,
)

private fun Act.motionFrame(expanded: Boolean): Frame {
    val presentation = when (this) {
        is Act.NoticeA -> n.style.name
        is Act.LiveA -> l.kind.name
        is Act.ChronoA -> c.recordingKind?.name ?: if (c.countDown) "countdown" else "stopwatch"
        is Act.CallA -> if (c.incoming) "incoming" else "active"
        is Act.TimerA -> if (t.ringing) "ringing" else null
        else -> null
    }
    return Frame(id, expanded, pkg, presentation)
}

@Composable
private fun sceneActivity(frame: Frame, target: Frame, activity: Act): Act {
    val last = remember(frame) { arrayOf(activity) }
    if (frame == target) {
        SideEffect { last[0] = activity }
        return activity
    }
    return last[0]
}

@Composable
fun IslandOverlay(
    onBodyBounds: (Rect) -> Unit = {},
    onBubbleBounds: (Rect) -> Unit = {},
    onBackdropShape: ((BackdropGeometry) -> Unit)? = null,
    onBackdropSampler: (((() -> Unit)?) -> Unit)? = null,
    onIdleNetworkVisible: ((Boolean) -> Unit)? = null,
    rotation: Int = 0,
) {
    val saved by SettingsRepo.state.collectAsState()
    val powerSave by IslandBus.powerSave.collectAsState()
    val foreground by IslandBus.foregroundPackage.collectAsState()
    val context = LocalContext.current
    val gameForeground = remember(saved.gameMode, foreground) {
        val pkg = foreground
        saved.gameMode && !pkg.isNullOrBlank() && runCatching {
            context.packageManager.getApplicationInfo(pkg, 0).category ==
                android.content.pm.ApplicationInfo.CATEGORY_GAME
        }.getOrDefault(false)
    }
    // Power saver and Game Mode alter only this transient render copy; saved user choices remain intact.
    val s = remember(saved, powerSave, gameForeground) {
        saved.forPowerSave(powerSave).forGameMode(gameForeground)
    }
    SideEffect { IslandBus.gameModeActive.value = gameForeground }
    val media by IslandBus.media.collectAsState()
    val lyrics by IslandBus.lyrics.collectAsState()
    val progress by IslandBus.progress.collectAsState()
    val chrono by IslandBus.chrono.collectAsState()
    val calls by IslandBus.calls.collectAsState()
    val live by IslandBus.live.collectAsState()
    val torch by IslandBus.torch.collectAsState()
    val timer by IslandBus.timer.collectAsState()
    val stopwatch by IslandBus.stopwatch.collectAsState()
    val notice by IslandBus.notice.collectAsState()
    val videoUi by com.kyotaah.dinozaki.core.VideoPlayer.state.collectAsState()
    val battery by IslandBus.battery.collectAsState()
    val expanded by IslandBus.expanded.collectAsState()
    LaunchedEffect(expanded) { if (!expanded) com.kyotaah.dinozaki.core.VideoPlayer.pauseForCollapse() }
    val focus by IslandBus.focus.collectAsState()
    val pinned by IslandBus.pinnedActivity.collectAsState()
    val calibrating by IslandBus.calibrating.collectAsState()
    val nextAlarm by IslandBus.nextAlarm.collectAsState()
    val egg by IslandBus.egg.collectAsState()
    val payReady by IslandBus.payReady.collectAsState()
    val inbox by IslandBus.inbox.collectAsState()
    val hotspot by com.kyotaah.dinozaki.service.HotspotMonitor.state.collectAsState()
    val shadeOpen by IslandBus.shadeOpen.collectAsState()
    // Будильник появляется в острове за 12 часов и уходит, когда прозвенел: просыпаемся ровно в эти два момента,
    // а не каждые полминуты. Пока телефон спит, ожидание стоит — поэтому со включением экрана пересчитываем
    val screenOn by IslandBus.screenOn.collectAsState()
    val displayState by IslandBus.displayState.collectAsState()
    // Off and on can be conflated while the overlay is not drawing. A wake still resets wall-clock delays.
    val wakeRevision by IslandBus.screenWakeRevision.collectAsState()
    val updateDeadlines = shouldUpdateDeadlines(screenOn, displayState, s.hideOnAod)
    var alarmNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(nextAlarm, wakeRevision, updateDeadlines) {
        if (!updateDeadlines) return@LaunchedEffect
        val at = nextAlarm?.triggerAt ?: return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            alarmNow = now
            val next = when {
                now < at - ALARM_LEAD_MS -> at - ALARM_LEAD_MS
                now < at -> at
                else -> break
            }
            delay(next - now + 50)
        }
    }

    // Обратный отсчёт из чужого уведомления, дошедший до нуля, уходит через 3 секунды, а не висит «00:00».
    // Просыпаемся ровно к этому моменту; пока экран погашен, ожидание стоит — со включением пересчитываем
    var chronoNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(chrono, wakeRevision, updateDeadlines) {
        if (!updateDeadlines) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            chronoNow = now
            val next = chrono.values.filter { it.countDown && it.pausedMs == null }
                .map { it.base + ChronoInfo.DONE_MS }.filter { it >= now }.minOrNull() ?: break
            delay(next - now + 50)
        }
    }
    val chronoActive = remember(chrono, chronoNow) { chrono.values.filterNot { it.finished(chronoNow) } }

    // «История уведомлений»: уведомление уходит из острова ровно к своему сроку; пока экран погашен, ожидание
    // стоит — со включением экрана пересчитываем. Выключили историю — список очищается
    LaunchedEffect(inbox, wakeRevision, updateDeadlines, s.historyMinutes) {
        if (s.historyMinutes == 0) {
            Inbox.clear()
            return@LaunchedEffect
        }
        if (!updateDeadlines) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            Inbox.prune(now)
            val next = Inbox.nextExpiry(now) ?: break
            delay(next + 50)
        }
    }

    // Пробная «живая активность» исчезает по времени, даже если таймер удаления не сработал (сон телефона)
    val expirations = remember(live) { live.values.map { it.expiresAt }.filter { it > 0 }.distinct().sorted() }
    var wallNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(expirations, wakeRevision, updateDeadlines) {
        if (!updateDeadlines || expirations.isEmpty()) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            wallNow = now
            val next = expirations.firstOrNull { it > now } ?: break
            delay(next - now)
        }
    }
    // Навигатор, у которого в уведомлении пусто, дополняется тем, что видно на его экране
    val screenNav by NavScreen.data.collectAsState()
    val liveActive = remember(live, wallNow, screenNav) {
        val merged = live.values.filter { it.expiresAt == 0L || wallNow < it.expiresAt }
            .map { NavScreen.merge(it, screenNav[it.pkg]) }
        merged + screenNav.values.filter { sn -> sn.distance != null && merged.none { it.pkg == sn.pkg } }.map(NavScreen::synthetic)
    }

    val call = if (!s.cardCall) null else {
        val tel = calls[CallMonitor.KEY]
        val fromApp = calls.filterKeys { it != CallMonitor.KEY }.values.maxByOrNull { it.postTime }
        when {
            fromApp == null -> tel
            tel == null -> fromApp
            // У звонилки богаче карточка (имя, фото, кнопки), а состояние надёжнее у телефона
            else -> fromApp.copy(
                incoming = tel.incoming,
                base = if (!tel.incoming && fromApp.incoming) tel.base else fromApp.base,
                avatar = fromApp.avatar ?: tel.avatar,
            )
        }
    }
    // Смахнутый входящий не показываем, пока звонит (сбрасывает служба, когда звонить перестали)
    val callHidden by IslandBus.callHidden.collectAsState()
    val pulse by IslandBus.chargingPulse.collectAsState()
    val charging = chargingActivity(
        battery, sticky = s.cardCharging && !s.chargingBrief, expanded = expanded,
        pulse = pulse?.takeIf { screenOn && it.isCurrent(SystemClock.elapsedRealtime()) },
    )
    LaunchedEffect(expanded) {
        if (expanded) IslandBus.chargingPulse.value = null
    }
    val acts = buildList {
        // Входящий звонок важнее всего, как на iPhone
        if (call != null && call.incoming && !callHidden) add(Act.CallA(call))
        notice?.let { n ->
            // Hide only the presentation while its source is in front. Do not cancel the Android
            // notification or remove history; returning before expiry can show the banner again.
            val source = n.message?.pkg ?: n.live?.pkg ?: n.openPkg ?: n.alarm?.pkg
            if ((!s.hideWhenSourceOpen || source == null || source != foreground)) add(Act.NoticeA(n))
        }

        val persistent = mutableListOf<Act>()
        val t = timer
        if (t != null && t.ringing) persistent += Act.TimerA(t)
        // Оплата телефоном — пока ждём терминал, она главнее остального
        payReady?.let { persistent += Act.PayA(it) }
        if (call != null && !call.incoming) persistent += Act.CallA(call)
        videoUi?.let { persistent += Act.VideoA(it) }
        if (torch.on && s.cardTorch) persistent += Act.TorchA(torch)
        if (t != null && !t.ringing) persistent += Act.TimerA(t)
        if (s.cardLive) liveActive.maxByOrNull { it.postTime }?.let { persistent += Act.LiveA(it) }
        stopwatch?.let { persistent += Act.StopwatchA(it) }
        chronoActive.filter { if (it.recording) s.cardRecording else s.cardTimer }
            .maxByOrNull { it.postTime }?.let { persistent += Act.ChronoA(it) }
        val m = media
        if (s.cardMedia && m != null && !(s.hideWhenPlayerOpen && foreground == m.pkg)) {
            val at = if (s.preferMusic && (m.playing || m.loading)) persistent.indexOfFirst {
                it !is Act.PayA && it !is Act.CallA && !(it is Act.TimerA && it.t.ringing)
            }.let { if (it < 0) persistent.size else it } else persistent.size
            persistent.add(at, Act.MediaA(m))
        }
        if (s.cardProgress) groupedProgress(progress.values.toList())?.let { persistent += Act.ProgressA(it) }
        if (s.evHotspot && hotspot.enabled == true) persistent += Act.HotspotA(hotspot)
        // «Только при подключении» — зарядка не занимает остров всё время, пока телефон заряжается
        if (charging != null && !charging.brief) persistent += charging
        if (s.historyMinutes != 0 && inbox.isNotEmpty()) persistent += Act.InboxA(inbox)
        // Ожидающий будильник остаётся доступен в пузырьке, не занимая основную капсулу.
        val alarm = nextAlarm
        if (s.cardAlarm && alarm != null && alarm.triggerAt - alarmNow in 1..ALARM_LEAD_MS) persistent += Act.AlarmA(alarm)

        if (s.hideWhenSourceOpen) persistent.removeAll {
            it.pkg != null && it.pkg == foreground && (it as? Act.ChronoA)?.c?.recordingKind != RecordingKind.VOICE
        }

        // User order applies to ordinary activities. Payment and ringing timers remain protected.
        if (s.activityPriority.isNotEmpty()) {
            val protected = persistent.filter { it is Act.PayA || (it is Act.TimerA && it.t.ringing) }
            val priority = s.activityPriority.withIndex().associate { it.value to it.index }
            val movable = persistent.filterNot { it is Act.PayA || (it is Act.TimerA && it.t.ringing) }
                .sortedBy { priority[it.id] ?: Int.MAX_VALUE }
            persistent.clear()
            persistent.addAll(protected)
            persistent.addAll(movable)
        }

        // Выбранная активность выходит вперёд, но звонящий таймер всегда главный
        val ringing = (persistent.firstOrNull() as? Act.TimerA)?.t?.ringing == true || call?.incoming == true
        val selected = focus ?: pinned.takeIf { s.bubble && s.bubbleGestures }
        val i = persistent.indexOfFirst { it.id == selected }
        if (i > 0 && !ringing) persistent.add(0, persistent.removeAt(i))
        addAll(persistent)
    }

    // Пока двигают ползунок «Ширина с активностью», на острове пример: стрелка и метры
    val previewUntil by IslandBus.widthPreviewUntil.collectAsState()
    var previewNow by remember { mutableLongStateOf(0L) }
    LaunchedEffect(previewUntil) {
        while (true) {
            previewNow = android.os.SystemClock.elapsedRealtime()
            if (previewNow >= previewUntil) break
            delay(250)
        }
    }
    val previewing = previewNow < previewUntil

    // Во время подгонки размера показываем только пустую красную капсулу
    val primary = when {
        calibrating || s.collapseOnShade && shadeOpen -> Act.Idle
        previewing -> Act.LiveA(WidthDemo)
        else -> primaryWithPendingAlarm(acts, expanded, focus).let { main ->
            if (main is Act.Idle && charging?.brief == true) charging else main
        }
    }
    val incoming = (primary as? Act.CallA)?.c?.incoming == true
    // Вторая активность — кружком рядом, если его не выключили в «Поведении»
    val secondary = if (!s.bubble || primary.transient || incoming || calibrating || s.collapseOnShade && shadeOpen) null
    else secondaryWithPendingAlarm(acts, primary)
        ?: charging?.takeIf { it.brief && primary !is Act.ChargingA }
    val showExpanded = expanded && !primary.transient && !incoming && !calibrating && !(s.collapseOnShade && shadeOpen)
    val activitySettings = remember(s, primary.id) { s.forActivity(primary.id) }
    val h = s.heightDp.dp

    // Пузырь уходит с анимацией, поэтому помним последнюю активность в нём
    val lastSecondary = remember { arrayOfNulls<Act>(1) }
    if (secondary != null) lastSecondary[0] = secondary
    // The bubble can be tucked into the pill by dragging it in, and pulled back out by dragging the pill.
    val mergedId by BubbleMotion.merged.collectAsState()
    val pulling by BubbleMotion.pulling.collectAsState()
    val merged = secondary != null && mergedId == secondary.id
    LaunchedEffect(acts.map { it.id }, mergedId) {
        if (mergedId != null && acts.none { it.id == mergedId }) BubbleMotion.merged.value = null
    }
    val bubbleVisible = secondary != null && !showExpanded && (!merged || pulling)
    // Место под пузырь читается при измерении: кадр анимации не пересобирает остров
    val bubbleSlot = if (secondary != null) compactCapsuleHeight(primary, s) + 6.dp else 0.dp
    SideEffect {
        BubbleMotion.targetDp.value = bubbleSlot.value
        BubbleMotion.bubbleOnLeft = s.bubbleSide == BubbleSide.LEFT
    }
    val targetSlot = if (bubbleVisible) bubbleSlot else 0.dp
    val slotAnim = remember { Animatable(targetSlot, Dp.VectorConverter) }
    // While a finger holds the bubble, the slot is the finger; otherwise it springs, keeping its speed.
    LaunchedEffect(pulling) {
        if (pulling) BubbleMotion.pullDp.collect { slotAnim.snapTo(it.dp) }
    }
    LaunchedEffect(targetSlot, pulling, activitySettings) {
        if (!pulling) slotAnim.animateTo(targetSlot, islandSpec(activitySettings))
    }
    val slot: State<Dp> = slotAnim.asState()

    val pinAvailable = pinned != null && acts.any { it.id == pinned && !it.transient }
    LaunchedEffect(pinned, pinAvailable, s.bubble, s.bubbleGestures) {
        if (pinned != null && (!pinAvailable || !s.bubble || !s.bubbleGestures)) IslandBus.pinnedActivity.value = null
    }

    // Раскрытая активность пропала (музыку закрыли, таймер отменили) — сворачиваемся, а не показываем часы
    val focusGone = expanded && focus != null && focus != Act.Idle.id && acts.none { it.id == focus }
    LaunchedEffect(focusGone) { if (focusGone) Controls.collapse() }

    // «Сворачивать раскрытый остров»: если его столько секунд не трогают, он сворачивается сам
    LaunchedEffect(showExpanded, s.autoCollapseSec) {
        val limit = s.autoCollapseSec * 1000L
        if (!showExpanded || limit <= 0) return@LaunchedEffect
        val opened = SystemClock.elapsedRealtime()
        while (true) {
            // Never put a playing video away on a timer
            if (com.kyotaah.dinozaki.core.VideoPlayer.state.value?.playing == true) { delay(1000); continue }
            val idle = SystemClock.elapsedRealtime() - maxOf(opened, IslandBus.lastTouch)
            if (idle >= limit) break
            delay(limit - idle)
        }
        Controls.collapse()
    }

    val keyguard by IslandBus.keyguard.collectAsState()
    val autoHideEligible = shouldTimeOutIdle(s, primary is Act.Idle && secondary == null, showExpanded, calibrating, screenOn, keyguard, shadeOpen)
    var idleTimedOut by remember { mutableStateOf(false) }
    var idleWakeRevision by remember { mutableLongStateOf(0L) }
    LaunchedEffect(autoHideEligible, s.idleHideSec, idleWakeRevision) {
        idleTimedOut = false
        if (!autoHideEligible) return@LaunchedEffect
        val started = SystemClock.elapsedRealtime()
        val timeout = s.idleHideSec.coerceIn(1, 300) * 1000L
        // Sleep to the deadline; touches extend it without a polling loop.
        while (true) {
            val remaining = timeout - (SystemClock.elapsedRealtime() - maxOf(started, IslandBus.lastTouch))
            if (remaining <= 0) break
            delay(remaining)
        }
        idleTimedOut = true
    }
    val timedHidden = autoHideEligible && idleTimedOut
    // In Hide-on-lock-screen mode, keep only the dedicated Face ID card visible.
    val faceOnlyLockScreen = keyguard && s.faceUnlockOnly && s.lockScreen == LockScreenMode.HIDE
    // Explicitly hiding the empty capsule retains its previous non-interactive behavior.
    val hidden = faceOnlyLockScreen || timedHidden || s.hideIdle && primary is Act.Idle && secondary == null && !showExpanded && !calibrating && !(s.evLock && keyguard)
    val idleRateVisible = s.idleNetworkRate && !hidden && !showExpanded && !keyguard && !calibrating &&
        !(s.collapseOnShade && shadeOpen) && primary is Act.Idle
    if (onIdleNetworkVisible != null) {
        DisposableEffect(idleRateVisible) {
            onIdleNetworkVisible(idleRateVisible)
            onDispose { onIdleNetworkVisible(false) }
        }
    }
    val wakeBounds = remember { mutableStateOf(Rect.Zero) }

    // Спрятанный остров не ловит касания, даже пока уходит
    if (hidden) {
        SideEffect {
            onBodyBounds(if (timedHidden) wakeBounds.value else Rect.Zero)
            onBubbleBounds(Rect.Zero)
        }
    }
    val hiddenNow = rememberUpdatedState(hidden)
    val timedHiddenNow = rememberUpdatedState(timedHidden)

    // Где остров в окне — вокруг него рисуются эффекты пасхалки
    val body = remember { mutableStateOf(Rect.Zero) }
    val onBody = remember(onBodyBounds) {
        { r: Rect ->
            body.value = r
            BubbleMotion.bodyRect = r
            onBodyBounds(if (hiddenNow.value) { if (timedHiddenNow.value) wakeBounds.value else Rect.Zero } else r)
        }
    }
    val bubbleRect = remember { mutableStateOf(Rect.Zero) }
    val onBubble = remember(onBubbleBounds) {
        { r: Rect ->
            bubbleRect.value = if (hiddenNow.value) Rect.Zero else r
            onBubbleBounds(bubbleRect.value)
        }
    }
    val eggOn = egg && !calibrating && !faceOnlyLockScreen

    // Остров меряется по своему размеру, а не по окну, и стоит сверху по центру окна
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        // Оплата: волны NFC и вспышка успеха вокруг острова, как в ролике
        if (!calibrating && !faceOnlyLockScreen) PayEffects(primary, { body.value }, s)
        // Пасхалка: свечение за островом, вспышки и звёзды поверх
        if (eggOn) EggGlow { body.value }
        // Expanded card: the status bar behind it fades out smoothly (instead of the card dropping below it)
        if (s.fadeStatusBar && !s.rootStatusFade && !s.expandBelowStatusBar && !calibrating) StatusBarFade(showExpanded, s)
        // Gooey merge: while the second activity slides out of (or back into) the island, a neck of the
        // same colour stretches between them and pinches off, like blobs of liquid.
        if (!calibrating && !s.notch && !s.reduceEffects && s.expandStyle != ExpandStyle.INSTANT && s.bubble) {
            val bubbleTarget = compactCapsuleHeight(primary, s).value + 6f // dp, same unit as the animated slot
            // The neck is the same material as what it joins: the compact capsule's colour, or the card's when a card is showing.
            val cardNeck = s.usesCardSurface(false, (primary as? Act.NoticeA)?.n?.style, false, (primary as? Act.NoticeA)?.n?.message?.pkg)
            val neckBase = Color(if (cardNeck && s.expandedColorEnabled) s.expandedColor else s.color)
            val neckColor = if (s.usesBackdropBlur(cardNeck))
                neckBase.copy(alpha = neckBase.alpha * com.kyotaah.dinozaki.core.glassBodyDensity(s.glassOpacityFor(cardNeck) / 100f))
            else neckBase.copy(alpha = neckBase.alpha * s.islandOpacity.coerceIn(20, 100) / 100f)
            GooBridge({ body.value }, { bubbleRect.value }, { if (bubbleTarget > 0f) slot.value.value / bubbleTarget else 1f }, neckColor)
        }
        // «Скрывать пустой остров»: он не пропадает рывком, а уходит в камеру и выходит из неё
        val top = TransformOrigin(0.5f, 0f)
        AnimatedVisibility(
            !hidden,
            enter = if (activitySettings.reduceEffects) fadeIn() else scaleIn(islandSpec(activitySettings), initialScale = 0.3f, transformOrigin = top) + fadeIn(tween(120)),
            exit = if (activitySettings.reduceEffects) fadeOut() else scaleOut(islandSpec(activitySettings), targetScale = 0.3f, transformOrigin = top) + fadeOut(tween(160)),
        ) {
            CompositionLocalProvider(LocalActivities provides acts.filterNot { it.transient }) {
                val bubble = lastSecondary[0]?.withoutChargingWave(showExpanded)
                IslandRow(slot, s, primary, showExpanded, lyrics, battery, bubbleVisible, bubble, calibrating,
                    onBody, onBubble, onBackdropShape, onBackdropSampler, rotation, motionSettings = activitySettings)
            }
        }
        if (timedHidden && !faceOnlyLockScreen) CameraWakeTarget(s, onBounds = { r ->
            wakeBounds.value = r
            onBodyBounds(r)
        }) {
            IslandBus.lastTouch = SystemClock.elapsedRealtime()
            idleTimedOut = false
            idleWakeRevision++
        }
        if (eggOn) {
            EggSparks { body.value }
            EggDriver({ body.value }, s)
        }
        com.kyotaah.dinozaki.face.FaceUnlockLayer(s, allowed = !calibrating && !shadeOpen &&
            (faceOnlyLockScreen || !showExpanded && !eggOn))
    }
}

/** Draws the liquid neck between the island and its bubble while they separate or rejoin. */
@Composable
private fun GooBridge(body: () -> Rect, bubble: () -> Rect, progress: () -> Float, color: Color) {
    val carried by BubbleMotion.dragCentre.collectAsState()
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val held = carried
        if (held != null) {
            // A finger carries the bubble: the neck stretches with it and snaps off when it is far enough away.
            val b = body()
            val home = bubble()
            if (b.isEmpty || home.isEmpty) return@Canvas
            val r1 = minOf(b.width, b.height) / 2f
            val r2 = minOf(home.width, home.height) / 2f * 0.94f
            val horizontal = abs(held.x - b.center.x) >= abs(held.y - b.center.y)
            val c1 = if (horizontal) Offset(if (held.x > b.center.x) b.right - r1 else b.left + r1, b.center.y)
            else Offset(b.center.x, if (held.y > b.center.y) b.bottom - r1 else b.top + r1)
            val reach = (r1 + r2) * 2.3f
            val d = (held - c1).getDistance()
            val ease = (1f - ((d - (r1 + r2)) / (reach - (r1 + r2))).coerceIn(0f, 1f))
            val n = metaballBridge(c1.x, c1.y, r1, held.x, held.y, r2, maxDistance = reach,
                v = 0.5f - 0.2f * (1f - ease), handleRate = 2.4f + 0.6f * ease) ?: return@Canvas
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(n[0], n[1]); cubicTo(n[2], n[3], n[4], n[5], n[6], n[7])
                lineTo(n[8], n[9]); cubicTo(n[10], n[11], n[12], n[13], n[14], n[15]); close()
            }
            drawPath(path, color, alpha = (ease * 3f).coerceIn(0f, 1f))
            return@Canvas
        }
        val p = progress()
        // The neck lives only while they move: full at the start, gone before they settle.
        val t = ((p - 0.5f) / 0.45f).coerceIn(0f, 1f)
        val gate = 1f - t * t * (3f - 2f * t)
        // The neck stays solid while it thins, and only fades in the last moment before it snaps.
        val solid = (gate / 0.25f).coerceIn(0f, 1f)
        if (p <= 0.01f || gate <= 0f) return@Canvas
        val b = body()
        val u = bubble()
        if (b.isEmpty || u.isEmpty) return@Canvas
        val horizontal = abs(u.center.x - b.center.x) >= abs(u.center.y - b.center.y)
        val r1 = minOf(b.width, b.height) / 2f
        val c1 = if (horizontal) Offset(if (u.center.x > b.center.x) b.right - r1 else b.left + r1, b.center.y)
        else Offset(b.center.x, if (u.center.y > b.center.y) b.bottom - r1 else b.top + r1)
        val r2 = minOf(u.width, u.height) / 2f
        val n = metaballBridge(c1.x, c1.y, r1, u.center.x, u.center.y, r2, maxDistance = (r1 + r2) * (1f + 0.9f * gate),
            v = 0.5f - 0.14f * (1f - gate), handleRate = 2.4f + 0.8f * gate)
            ?: return@Canvas
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(n[0], n[1]); cubicTo(n[2], n[3], n[4], n[5], n[6], n[7])
            lineTo(n[8], n[9]); cubicTo(n[10], n[11], n[12], n[13], n[14], n[15]); close()
        }
        drawPath(path, color, alpha = solid)
    }
}

/** Only the area at the camera remains tappable after a timed hide, not the old wide capsule. */
@Composable
internal fun CameraWakeTarget(s: IslandSettings, onBounds: (Rect) -> Unit, onWake: () -> Unit) {
    val label = tr("Показать остров", "Show the island")
    Box(Modifier.layout { measurable, constraints ->
        val p = measurable.measure(constraints)
        val room = ((constraints.maxWidth - s.widthDp.dp.roundToPx() - 2 * ISLAND_PAD_DP.dp.roundToPx()) / 2).coerceAtLeast(0)
        layout(p.width, p.height) { p.place(s.offsetXDp.dp.roundToPx().coerceIn(-room, room), 0) }
    }.padding(ISLAND_PAD_DP.dp)) {
        Box(Modifier.size(s.widthDp.coerceIn(24f, 48f).dp, s.heightDp.coerceIn(24f, 48f).dp)
            .onGloballyPositioned { onBounds(it.boundsInWindow()) }
            .testTag("idle-island-wake")
            .semantics { contentDescription = label }
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = label, onClick = onWake))
    }
}

@Composable
internal fun IslandRow(
    slot: State<Dp>,
    s: IslandSettings,
    primary: Act,
    showExpanded: Boolean,
    lyrics: Lyrics?,
    battery: BatteryInfo,
    bubbleVisible: Boolean,
    bubbleAct: Act?,
    calibrating: Boolean,
    onBodyBounds: (Rect) -> Unit,
    onBubbleBounds: (Rect) -> Unit,
    onBackdropShape: ((BackdropGeometry) -> Unit)? = null,
    onBackdropSampler: (((() -> Unit)?) -> Unit)? = null,
    rotation: Int = 0,
    fixedViewport: Boolean = false,
    motionSettings: IslandSettings = s,
) {
    val compactWidth = remember { mutableIntStateOf(0) }
    val wrapPreview = LocalIslandPreview.current && !fixedViewport
    val left = s.bubbleSide == BubbleSide.LEFT
    val detail by IslandBus.messageDetail.collectAsState()
    val bubbleDiameter = compactCapsuleHeight(primary, s)
    val landscape = !LocalIslandPreview.current && IslandBus.landscape.collectAsState().value
    val moveBelow = !calibrating && !wrapPreview && !landscape && rotation == 0 &&
        shouldDropBelowStatusBar(primary, showExpanded, s, detail && !LocalIslandPreview.current)
    val below = if (moveBelow) (statusBarHeight() + 4.dp - s.topOffsetDp.dp).coerceAtLeast(0.dp) else 0.dp
    val drop = animateDpAsState(below, if (motionSettings.reduceEffects || motionSettings.expandStyle == ExpandStyle.INSTANT) snap() else islandSpec(motionSettings), label = "belowStatusBar")
    val reportCompactWidth: (Int) -> Unit = remember { { compactWidth.intValue = it } }
    Layout(
        modifier = Modifier.padding(vertical = ISLAND_PAD_DP.dp),
        content = {
            BubbleSlot(bubbleVisible, bubbleAct, s, bubbleDiameter, onBubbleBounds, left)
            IslandBody(primary, showExpanded, motionSettings, lyrics, battery, calibrating, onBodyBounds,
                onBackdropShape, onBackdropSampler, onCompactWidth = reportCompactWidth, rotation = rotation, belowStatusBar = moveBelow)
        },
    ) { children, constraints ->
        val pad = ISLAND_PAD_DP.dp.roundToPx()
        val offset = s.offsetXDp.dp.roundToPx()
        val bubbleSpace = if (primary is Act.MediaA && !showExpanded && bubbleVisible &&
            s.compactTrackInfo != CompactTrackInfo.NONE) (bubbleDiameter + 6.dp).roundToPx() else 0
        val maxBodyWidth = if (wrapPreview || !constraints.hasBoundedWidth) Constraints.Infinity
            else islandBodyWidthLimit(constraints.maxWidth, pad, bubbleSpace)
        val loose = Constraints(maxWidth = maxBodyWidth, maxHeight = constraints.maxHeight)
        val dy = drop.value.roundToPx().coerceAtLeast(0)
        val bodyMaxHeight = if (constraints.hasBoundedHeight) (constraints.maxHeight - dy).coerceAtLeast(0) else Constraints.Infinity
        val body = children[1].measure(loose.copy(maxHeight = bodyMaxHeight))
        val bubble = children[0].measure(loose)
        val width = if (constraints.hasBoundedWidth && !wrapPreview) constraints.maxWidth
            else (body.width + 2 * (bubble.width + pad)).coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, maxOf(body.height + dy, bubble.height).coerceIn(constraints.minHeight, constraints.maxHeight)) {
            val placement = islandPlacement(width, body.width, compactWidth.intValue, bubble.width,
                slot.value.roundToPx(), pad, offset, left)
            bubble.place(placement.bubbleX, 0)
            body.place(placement.bodyX, dy)
        }
    }
}

/** Нужно ли опускать остров под строку состояния: всё, что шире/выше компактной капсулы у камеры. */
internal fun shouldDropBelowStatusBar(primary: Act, showExpanded: Boolean, s: IslandSettings, detail: Boolean = false): Boolean {
    if (!s.expandBelowStatusBar) return false
    if (showExpanded) return true
    return when (primary) {
        is Act.CallA -> primary.c.incoming
        is Act.PayA -> true
        is Act.NoticeA -> {
            val n = primary.n
            when {
                n.message != null && detail -> true
                n.style == NoticeStyle.MESSAGE && n.message != null && s.messageStyleFor(n.message.pkg) == MessageStyle.ICON -> false
                n.style == NoticeStyle.MESSAGE && n.message != null && s.messageStyleFor(n.message.pkg) == MessageStyle.PILL -> false
                n.style == NoticeStyle.PILL || (n.title.isBlank() && n.state == null) -> false
                else -> true
            }
        }
        else -> false
    }
}

internal fun islandBodyWidthLimit(viewportWidth: Int, padding: Int, bubbleSpace: Int): Int =
    (viewportWidth - 2 * (padding + bubbleSpace)).coerceAtLeast(0)

internal data class IslandPlacement(val bodyX: Int, val bubbleX: Int)

internal fun islandPlacement(
    width: Int,
    body: Int,
    compact: Int,
    bubble: Int,
    slot: Int,
    pad: Int,
    offset: Int,
    left: Boolean,
): IslandPlacement {
    val anchor = if (compact > 0) minOf(body, compact) else body
    val extent = slot.coerceAtLeast(0)
    val half = maxOf((body + 1) / 2, (anchor + 1) / 2 + extent)
    val room = (width / 2 - half - pad).coerceAtLeast(0)
    val center = width / 2 + offset.coerceIn(-room, room)
    val bubbleX = if (left) center - anchor / 2 - extent else center + anchor / 2 + extent - bubble
    return IslandPlacement(center - body / 2, bubbleX)
}

@Composable
private fun BubbleSlot(visible: Boolean, act: Act?, s: IslandSettings, diameter: Dp, onBounds: (Rect) -> Unit, left: Boolean) {
    LaunchedEffect(visible) { if (!visible) onBounds(Rect.Zero) }
    Box {
        val drop = TransformOrigin(if (left) 1f else 0f, 0.5f)
        val enter = fadeIn(tween(135, easing = FastOutSlowInEasing))
        val exit = fadeOut(tween(120))
        AnimatedVisibility(
            visible && act != null,
            enter = when {
                s.expandStyle == ExpandStyle.INSTANT -> EnterTransition.None
                s.reduceEffects -> enter
                else -> scaleIn(islandSpec(s), initialScale = 0.62f, transformOrigin = drop) + enter
            },
            exit = when {
                s.expandStyle == ExpandStyle.INSTANT -> ExitTransition.None
                s.reduceEffects -> exit
                else -> scaleOut(islandSpec(s), targetScale = 0.72f, transformOrigin = drop) + exit
            },
        ) {
            if (act != null) Box(Modifier.onGloballyPositioned {
                onBounds(if (visible) it.boundsInWindow() else Rect.Zero)
            }) { IslandTextTheme(s) { BubbleContent(act, s, diameter) } }
        }
    }
}

@Composable
internal fun IslandBody(
    primary: Act,
    expanded: Boolean,
    s: IslandSettings,
    lyrics: Lyrics?,
    battery: BatteryInfo,
    calibrating: Boolean,
    onBounds: (Rect) -> Unit,
    onBackdropShape: ((BackdropGeometry) -> Unit)? = null,
    onBackdropSampler: (((() -> Unit)?) -> Unit)? = null,
    onCompactWidth: ((Int) -> Unit)? = null,
    rotation: Int = 0,
    belowStatusBar: Boolean = false,
) {
    val preview = LocalIslandPreview.current
    val idleEditing by IslandBus.idleEditing.collectAsState()
    val context = LocalContext.current
    val mediaForGlow by IslandBus.media.collectAsState()
    val privacyUse by IslandBus.privacy.collectAsState()
    val catalogBeats by TrackRhythm.beats.collectAsState()
    val haptic = rememberHaptic()
    val activities by rememberUpdatedState(LocalActivities.current)
    val scope = rememberCoroutineScope()
    val conf = LocalConfiguration.current
    // Раскрытый остров iPhone — 371 pt при ширине экрана 393 pt, то есть по 11 с каждой стороны;
    // «Ширина раскрытого острова» в «Оформлении» делает его уже
    val expandedWidth = expandedWidth(conf.screenWidthDp.dp, s)
    val h = s.heightDp.dp

    // Скругления — как в ролике: плеер и фонарик 46, навигатор 42, обновление 36, уведомление 32
    val cornerDefault = when {
        expanded && (primary is Act.MediaA || primary is Act.TorchA) -> 46.dp
        expanded && primary is Act.LiveA -> 42.dp
        expanded -> 44.dp
        primary is Act.NoticeA && primary.n.style == NoticeStyle.MESSAGE && s.messageStyleFor(primary.n.message?.pkg) == MessageStyle.PILL -> 40.dp
        primary is Act.NoticeA && (primary.n.style == NoticeStyle.MESSAGE || primary.n.style == NoticeStyle.EGG) -> 32.dp
        primary is Act.NoticeA && primary.n.style == NoticeStyle.UPDATE -> 36.dp
        primary is Act.NoticeA && primary.n.style == NoticeStyle.WIDE && primary.n.title.isNotBlank() -> noticeHeight(s) / 2
        primary is Act.NoticeA && (primary.n.style == NoticeStyle.PAY_DONE ||
            primary.n.style == NoticeStyle.LIVE || primary.n.style == NoticeStyle.ALARM || primary.n.style == NoticeStyle.SENT) -> noticeHeight(s) / 2
        primary is Act.PayA -> noticeHeight(s) / 2
        primary is Act.CallA && primary.c.incoming -> callHeight(s) / 2
        primary is Act.Idle -> h / 2
        else -> activeHeight(s) / 2
    }
    val realDetail by IslandBus.messageDetail.collectAsState()
    val detail = realDetail && !preview
    val large = s.usesCardSurface(expanded, (primary as? Act.NoticeA)?.n?.style, detail, (primary as? Act.NoticeA)?.n?.message?.pkg)
    val radius = if (large) s.expandedCornerRadius else s.cornerRadius
    val cornerTarget = if (radius >= 0) radius.dp else cornerDefault
    // Скругление читается при рисовании: кадр раскрытия перерисовывает рамку и стекло, а не пересобирает остров
    val corner = animateDpAsState(cornerTarget, islandSpec(s, settle = !expanded), label = "corner")
    val shape = remember(corner, s.notch, s.notchTopRadius) { AnimatedIslandShape(corner, s.notch, s.notchTopRadius) }
    val accent = primary.surfaceAccent()
    val scene = primary.motionFrame(expanded)
    val frames = updateTransition(scene, label = "island")
    // True while the island is changing size. Read in draw lambdas only, so it never recomposes anything.
    val resizingNow = remember(frames) { derivedStateOf { frames.currentState != frames.targetState } }
    val gradientMedia = (primary as? Act.MediaA)?.m?.takeIf { expanded && s.playerGradient && !calibrating }
    val playerLightActive = gradientMedia != null
    val playerTouch = remember(playerLightActive) { mutableStateOf(PlayerLightTouch()) }
    val cardRotation = if (rotation != 0 &&
        (frames.currentState.expanded || frames.targetState.expanded)) rotation else 0
    val waveArtwork = (primary as? Act.MediaA)?.m?.art?.takeIf {
        expanded && !calibrating && s.playerStyle == PlayerStyle.WAVES
    }
    // Keep artwork visible but pause its moving backdrop while the card is resizing.
    // The album-art and controls remain; only decorative motion waits until the new size settles.
    val backdropMotion = !s.reduceEffects && !resizingNow.value
    val playerBackdrop = wavesArtworkBackdrop(waveArtwork, animate = backdropMotion, rotation = cardRotation)
        .then(
            if (s.ambientGlow) ambientGlow(gradientMedia, s.usesBackdropBlur(large), animated = backdropMotion, vivid = s.gradientVividness / 100f, rotation = cardRotation)
            else playerGradient(gradientMedia, s.usesBackdropBlur(large), animated = backdropMotion, rotation = cardRotation, vivid = s.gradientVividness / 100f),
        )
    val playerHighlight = if (gradientMedia != null)
        Modifier.playerTouchHighlight(gradientMedia, playerTouch, s.reduceEffects) else Modifier

    // One precise playback timeline feeds lyrics and seek progress.
    val mediaForTimeline = (primary as? Act.MediaA)?.m
    val playbackTimelinePosition = if (mediaForTimeline != null) {
        rememberPlaybackTimeline(
            mediaForTimeline,
            active = expanded && !preview && mediaForTimeline.playing && !mediaForTimeline.loading,
        )
    } else null

    // Artwork glow follows the active media session even while a notification or another activity is on top.
    val playingMedia = mediaForGlow?.takeIf { it.playing && !it.loading }
    val lastArt = remember { arrayOf(Color.White) }
    if (playingMedia != null) lastArt[0] = playingMedia.accent
    val glowOn = s.fxGlow && !s.reduceEffects && !calibrating && playingMedia != null
    val glowAlpha = animateFloatAsState(if (glowOn) 1f else 0f, tween(500), label = "glowAlpha")
    val glowTint = animateColorAsState(if (s.glowCustomColor) Color(s.glowColor) else lastArt[0], tween(700), label = "glowTint")
    // Both artwork colours of the inner glow cross-fade on a track change, read only while drawing.
    val artA = playingMedia?.accent ?: lastArt[0]
    val innerTintA = animateColorAsState(artA, tween(700), label = "innerA")
    val innerTintB = animateColorAsState(playingMedia?.artworkSecondaryAccent ?: artA, tween(700), label = "innerB")
    val glowClock = rememberFxClock(glowOn && (s.glowPulse || s.glowBooster))
    val matchedBeats = catalogBeats?.takeIf {
        s.glowBooster && s.trackRhythmEqualizer && it.trackKey == playingMedia?.key
    }
    val boosterTiming = remember(matchedBeats?.trackKey, matchedBeats?.positionsMs) {
        matchedBeats?.let { EqualizerTiming(it.positionsMs) }
    }
    // One beat value per frame, shared by the halo and the island's flinch. Fast attack, slow release,
    // so marker jitter never flickers; it leads the audio slightly because drawing trails the player.
    val beat = remember { mutableFloatStateOf(0f) }
    val boosterActive = glowOn && s.glowBooster && playingMedia != null
    val liveBeat by com.kyotaah.dinozaki.service.LiveBeat.active.collectAsState()
    val liveBeatOn = s.liveAudioBeats && liveBeat
    val latestPlaying = rememberUpdatedState(playingMedia)
    LaunchedEffect(boosterActive, boosterTiming, liveBeatOn) {
        if (!boosterActive) {
            beat.floatValue = 0f
            return@LaunchedEffect
        }
        var smoothed = 0f
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val media = latestPlaying.value
                val now = SystemClock.elapsedRealtime()
                // The card is resizing: leave the beat out so every frame goes to the animation.
                val resizing = frames.currentState != frames.targetState
                val raw = if (media == null || resizing) 0f else if (liveBeatOn) com.kyotaah.dinozaki.service.LiveBeat.pulse()
                    else boosterTiming?.pulseAt(media.positionAt(now) + BEAT_LEAD_MS)
                    // No beat map: a full, slow swell instead of tracking.
                    ?: ((glowBreath(now) - 0.7f) / 0.3f).coerceIn(0f, 1f)
                // Time-based, so it feels the same at 60 and 120 Hz: it eases into a beat and melts out of it.
                val dt = if (lastNanos == 0L) 16f else ((nanos - lastNanos) / 1_000_000f).coerceIn(1f, 50f)
                lastNanos = nanos
                val tau = if (raw >= smoothed) BEAT_ATTACK_MS else BEAT_RELEASE_MS
                smoothed += (raw - smoothed) * (1f - kotlin.math.exp(-dt / tau))
                // Only half strength: the glow should lift with the music, not flash.
                beat.floatValue = smoothed * BEAT_STRENGTH
            }
        }
    }
    // The island itself flinches only on real beat markers, never on the fallback swell.
    val flinchOn = boosterActive && (boosterTiming != null || liveBeatOn) && !s.reduceEffects && !resizingNow.value
    // Expanded music card: the glow also lights the inside of the card, rising from its bottom edge.
    val innerGlowOn = boosterActive && expanded && !s.notch && (primary as? Act.MediaA)?.m?.key.let { it != null && it == playingMedia?.key }
    val ambientOn = glowOn && s.glowAmbient && !s.glowCustomColor
    val ambient = if (ambientOn) remember { AmbientGlow() } else null
    val ambientBitmap = playingMedia?.art
    val ambientFallback = playingMedia?.accent
    LaunchedEffect(ambient, ambientBitmap, ambientFallback) {
        if (ambient == null || ambientFallback == null) return@LaunchedEffect
        val colors = ambientBitmap?.let { withContext(Dispatchers.Default) { ambientColors(it) } }
        val first = !ambient.ready
        ambient.retarget(colors ?: ambientColorsFromTint(ambientFallback.toArgb()))
        if (first) ambient.progress = 1f
        else animate(0f, 1f, animationSpec = tween(500, easing = FastOutSlowInEasing)) { value, _ -> ambient.progress = value }
    }

    // «Как фрукт»: при раскрытии остров сплющивается и отпружинивает
    val jellyX = remember { Animatable(1f) }
    val jellyY = remember { Animatable(1f) }
    var firstRun by remember { mutableStateOf(true) }
    val elastic = !s.notch && s.expandStyle == ExpandStyle.FRUIT && !s.reduceEffects && s.elasticity != Elasticity.NONE
    LaunchedEffect(expanded, elastic) {
        if (firstRun || !elastic) {
            firstRun = false
            jellyX.snapTo(1f)
            jellyY.snapTo(1f)
            return@LaunchedEffect
        }
        val amp = 0.045f * (1.25f - s.elasticity.damping)
        val rebound = spring<Float>(dampingRatio = (s.elasticity.damping + 0.12f).coerceAtMost(1f), stiffness = 340f)
        val dir = if (expanded) 1f else -1f
        launch {
            jellyX.animateTo(1f - amp * dir, tween(82))
            jellyX.animateTo(1f, rebound)
        }
        launch {
            jellyY.animateTo(1f + amp * dir, tween(82))
            jellyY.animateTo(1f, rebound)
        }
    }
    // Оттягивание вниз пальцем
    val pull = remember { Animatable(0f) }
    // Every touch is liquid: pressing squishes the island, dragging stretches it toward the finger and
    // letting go wobbles it back.
    val press = remember { Animatable(0f) }
    val stretch = remember { Animatable(0f) }
    // The surface leans towards the fingertip wherever it moves on the card or pill.
    val finger = rememberFinger()
    val liquid = !s.reduceEffects && !calibrating && !preview && !idleEditing

    // Liquid Glass: при смене содержимого по стеклу пробегает блик, при наклоне телефона блики сдвигаются
    val tilt = IslandBus.glassTilt.collectAsState()
    val previewTilt = LocalGlassTilt.current
    val sheen = remember { Animatable(-1f) }
    LaunchedEffect(primary.id, expanded, s.liquidGlass, s.reduceEffects, resizingNow.value) {
        sheen.snapTo(-1f)
        if (!s.liquidGlass || s.reduceEffects || resizingNow.value) return@LaunchedEffect
        sheen.snapTo(0f)
        sheen.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
        sheen.snapTo(-1f)
    }

    // Короткая пилюля (режим звука) вздрагивает вбок, как остров на iPhone при переключении «Звонок/Бесшумно»
    val shake = remember { Animatable(0f) }
    val pillId = (primary as? Act.NoticeA)?.n?.takeIf { it.style == NoticeStyle.PILL }?.id
    val shakeEnabled = s.fxShake && !s.reduceEffects && s.expandStyle != ExpandStyle.INSTANT
    LaunchedEffect(pillId, shakeEnabled) {
        if (pillId != null && shakeEnabled) {
            shake.animateTo(-4.5f, tween(65, easing = FastOutSlowInEasing))
            shake.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 440f))
        } else shake.snapTo(0f)
    }

    val current by rememberUpdatedState(primary)
    val isExpanded by rememberUpdatedState(expanded)
    val settings by rememberUpdatedState(s)
    val realEgg by IslandBus.egg.collectAsState()
    val egg = realEgg && !preview
    // Native material follows the drawn contour, including spring/drag transforms.
    // Touch bounds retain their existing behavior.
    val reportedBackdrop = remember { arrayOfNulls<BackdropGeometry>(1) }
    val backdropCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val backdropDensity = LocalDensity.current
    fun reportBackdrop() {
        if (s.usesBackdropBlur(large) && !preview && onBackdropShape != null) {
            // Resizing the Compose card every frame also used to resize a native blur dialog
            // every frame. That WindowManager work competes with SizeTransform on the UI thread.
            // Hide the native backdrop once at the start, then restore its final geometry at settle.
            if (resizingNow.value) {
                if (reportedBackdrop[0]?.usable != false || reportedBackdrop[0]?.area != Rect.Zero) {
                    val suppressed = BackdropGeometry(Rect.Zero, 0f, 0f, usable = false, card = large)
                    reportedBackdrop[0] = suppressed
                    onBackdropShape(suppressed)
                }
                return
            }
            val c = backdropCoordinates[0]?.takeIf { it.isAttached && it.size.width > 0 && it.size.height > 0 } ?: return
            val origin = c.localToWindow(Offset.Zero)
            val x = c.localToWindow(Offset(c.size.width.toFloat(), 0f))
            val y = c.localToWindow(Offset(0f, c.size.height.toFloat()))
            val scale = maxOf((x-origin).getDistance()/c.size.width, (y-origin).getDistance()/c.size.height)
            val geometry = BackdropGeometry(c.boundsInWindow(),
                with(backdropDensity) { corner.value.coerceAtLeast(0.dp).toPx() }*scale,
                with(backdropDensity) { (if (s.notch) s.notchTopRadius.coerceAtLeast(0).dp else corner.value.coerceAtLeast(0.dp)).toPx() }*scale,
                !calibrating && !egg && scale.isFinite(), large)
            if (reportedBackdrop[0] != geometry) {
                reportedBackdrop[0] = geometry
                onBackdropShape(geometry)
            }
        }
    }
    DisposableEffect(onBackdropSampler, s.usesBackdropBlur(large), s.notch, s.notchTopRadius, large, calibrating, egg, preview, backdropDensity) {
        onBackdropSampler?.invoke { reportBackdrop() }
        onDispose { onBackdropSampler?.invoke(null) }
    }
    Box(
        Modifier
            .onGloballyPositioned { onBounds(it.boundsInWindow()) }
            .trackFinger(finger, liquid)
            .graphicsLayer {
                // Пасхалка: остров подпрыгивает в такт песни; оплата прошла — на миг подрастает
                val kick = if (flinchOn) beat.floatValue else 0f
                val bump = (if (preview) 1f else Egg.bump() * PayFx.pop.floatValue) * (1f + 0.012f * kick)
                val squish = if (s.notch || s.reduceEffects) 0f else press.value
                val tug = if (s.notch || s.reduceEffects) 0f else stretch.value
                val fp = if (liquid && !s.notch) finger.pos.value else Offset.Zero
                val fd = if (liquid && !s.notch) finger.down.value else 0f
                scaleX = if (s.notch) 1f else jellyX.value * (1f + 0.03f * pull.value + 0.022f * squish + 0.05f * abs(tug) + 0.028f * fd + 0.012f * abs(fp.x)) * bump
                scaleY = if (s.notch) 1f else jellyY.value * (1f + 0.08f * pull.value - 0.07f * squish - 0.03f * abs(tug) - 0.02f * fd + 0.01f * abs(fp.y)) * bump
                translationX = shake.value.dp.toPx() + tug * 9.dp.toPx() + fp.x * 4.dp.toPx()
                translationY = 0.6.dp.toPx() * kick + fp.y * 2.5.dp.toPx() // flinch on a hit + lean to the finger
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .onGloballyPositioned { backdropCoordinates[0] = it; reportBackdrop() }
            .then(if (s.usesBackdropBlur(large) && !preview && onBackdropShape != null) Modifier.drawWithContent {
                reportBackdrop()
                drawContent()
            } else Modifier)
            // Outside the surface's clip, otherwise the dot beside the pill is cut off.
            .privacyDot(privacyUse.takeIf {
                // Music in the island (playing or paused) or a notification showing: the dot stays out of the way.
                !calibrating && !preview && !(primary is Act.NoticeA || primary is Act.InboxA || (!large && activities.any { it is Act.MediaA }))
            }, large, animate = !s.reduceEffects)
            .then(if (s.fxGlow && !s.reduceEffects && !calibrating) Modifier.drawBehind {
                // Glow is decorative; skip its halo passes while the card is resizing.
                // This avoids expensive repeated overdraw on top of the size/shape animation.
                if (resizingNow.value) return@drawBehind
                val opacity = glowAlpha.value
                if (opacity <= 0f) return@drawBehind
                val radiusPx = corner.value.coerceAtLeast(0.dp).toPx()
                val breath = if (s.glowPulse) {
                    if (liveBeatOn) 0.78f + 0.22f * com.kyotaah.dinozaki.service.LiveBeat.level().coerceIn(0f, 1f) + 0.3f * com.kyotaah.dinozaki.service.LiveBeat.pulse()
                    else glowBreath(glowClock.value)
                } else 1f
                val balance = if (s.glowBalance) glowBalance(glowTint.value, compact = !large) else 1f
                val alpha = (opacity * breath * balance).coerceAtMost(1f)
                // Render the music pulse in the same halo pass. The previous implementation drew
                // a second complete 10–32 ring halo every frame, doubling work during playback.
                val booster = s.glowBooster
                // Read the animation clock in the draw phase. Reading it while composing IslandBody
                // invalidates the entire Compose subtree on every 60-fps pulse.
                val beatPulse = if (booster && playingMedia != null) beat.floatValue else 0f
                val pulseGain = if (booster) 0.8f + 0.2f * beatPulse else 1f
                val combinedAlpha = alpha * pulseGain
                // The halo breathes outward with each beat instead of only getting brighter.
                val fullSpread = if (booster) (s.glowSpread + 5 + (5f * beatPulse).toInt()).coerceAtMost(36) else s.glowSpread
                // While resizing, a thinner halo is enough: the edge is moving too fast to read the detail.
                val combinedSpread = if (resizingNow.value) (fullSpread * 0.6f).toInt().coerceAtLeast(1) else fullSpread
                val combinedSoftness = if (booster) (s.glowSoftness + 6).coerceAtMost(100) else s.glowSoftness
                if (ambientOn && ambient?.ready == true) {
                    ambientIslandGlow(
                        ambient, combinedAlpha, radiusPx, s.notch,
                        s.glowStrength / 100f, combinedSpread.dp, combinedSoftness,
                    )
                } else {
                    islandGlow(
                        glowTint.value, combinedAlpha, radiusPx, s.notch,
                        s.glowStrength, combinedSpread, combinedSoftness,
                    )
                    // Bloom: a wider, fainter halo that only exists on the hit of a beat.
                    if (booster && beatPulse > 0.04f && !resizingNow.value) {
                        islandGlow(
                            glowTint.value, combinedAlpha * 0.4f * beatPulse * beatPulse, radiusPx, s.notch,
                            s.glowStrength, (combinedSpread * 1.7f).toInt().coerceAtMost(60), combinedSoftness,
                        )
                    }
                }
            } else Modifier)
            .then(
                if (calibrating) Modifier.clip(shape).background(CalibrationRed).border(2.dp, Color.White, shape)
                else Modifier.islandSurface(s, large, shape, accent,
                    tilt = { previewTilt ?: tilt.value }, sheen = { sheen.value },
                    artworkBackdrop = playerBackdrop, touchHighlight = playerHighlight,
                    rotation = cardRotation, transient = resizingNow.value)
                    .fingerLight(finger, liquid),
            )
            .then(
                if (egg && !calibrating) {
                    Modifier.drawWithContent {
                        drawContent()
                        eggRim(corner.value.coerceAtLeast(0.dp).toPx(), s.notch)
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (innerGlowOn) Modifier.musicInnerGlow(beat, innerTintA, innerTintB, corner, suppressed = resizingNow) else Modifier,
            )
            .then(if (playerLightActive) Modifier.trackPlayerLight(playerTouch) else Modifier)
            .then(if (preview) Modifier else Modifier
            // Любое касание — раскрытый остров не свернётся сам из-под пальца
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        IslandBus.lastTouch = SystemClock.elapsedRealtime()
                    }
                }
            }
            .pointerInput(idleEditing, s.doubleTapAction != TapAction.NOTHING, s.longPressAction != TapAction.NOTHING) {
                if (idleEditing) return@pointerInput
                val doubleOn = settings.doubleTapAction != TapAction.NOTHING
                val longOn = settings.longPressAction != TapAction.NOTHING
                val onDouble: ((Offset) -> Unit)? = if (!doubleOn) null else {
                    { _: Offset ->
                        haptic()
                        perform(context, settings.doubleTapAction, current)
                    }
                }
                val onLong: ((Offset) -> Unit)? = if (!longOn) null else {
                    { _: Offset ->
                        haptic()
                        perform(context, settings.longPressAction, current)
                    }
                }
                detectTapGestures(
                    onPress = {
                        haptic()
                        scope.launch { press.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 900f)) }
                        tryAwaitRelease()
                        scope.launch { press.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 420f)) }
                    },
                    onTap = { onTap(context, current, isExpanded, settings) },
                    onDoubleTap = onDouble,
                    onLongPress = onLong,
                )
            }
            .pointerInput(idleEditing, rotation) {
                if (idleEditing) return@pointerInput
                val threshold = 36.dp.toPx()
                val side = 56.dp.toPx()
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragStart = {
                        dx = 0f
                        dy = 0f
                    },
                    onDragEnd = {
                        scope.launch { pull.animateTo(0f, spring(dampingRatio = 0.45f)) }
                        scope.launch { stretch.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 380f)) }
                        // A bubble pulled out of the pill is settled first and swallows the gesture.
                        if (BubbleMotion.pullingFromBody) {
                            haptic()
                            BubbleMotion.endPull(null)
                            return@detectDragGestures
                        }
                        val vertical = abs(dy) > abs(dx)
                        val act = current
                        when {
                            !isExpanded && vertical && dy > threshold && settings.swipeExpand && !act.transient &&
                                (act !is Act.Idle || settings.idleExpand) -> {
                                haptic()
                                Controls.expand(act.expansionTarget)
                            }
                            isExpanded && collapseSwipe(dx, dy, threshold,
                                rotation) -> {
                                haptic()
                                Controls.collapse()
                            }
                            // Смахнуть уведомление вверх, как баннер на iPhone. Порог полный, чтобы палец,
                            // чуть съехавший при нажатии «Ответить», не убирал плашку.
                            // Сообщение приложения при этом отменяется и в самой шторке уведомлений.
                            !isExpanded && vertical && dy < -threshold && act is Act.NoticeA -> {
                                val key = act.n.message?.key
                                if (key != null && com.kyotaah.dinozaki.service.NotifListener.canDismiss(key)) {
                                    haptic()
                                    com.kyotaah.dinozaki.service.NotifListener.dismiss(key)
                                } else {
                                    IslandBus.notice.value = null
                                }
                            }
                            // Подсказку оплаты тоже можно смахнуть
                            !isExpanded && vertical && dy < -threshold && act is Act.PayA -> PayMonitor.clearReady()
                            // И входящий звонок, если не хочется отвечать: звонок идёт дальше, но остров свободен
                            !isExpanded && vertical && dy < -threshold && act is Act.CallA && act.c.incoming -> {
                                haptic()
                                Controls.hideIncomingCall()
                            }
                            !isExpanded && !vertical && abs(dx) > side && settings.swipeActivities && activities.size > 1 -> {
                                val i = activities.indexOfFirst { it.id == act.id }.coerceAtLeast(0)
                                val next = Math.floorMod(i + if (dx < 0) 1 else -1, activities.size)
                                IslandBus.focus.value = activities[next].id
                            }
                            !isExpanded && !vertical && abs(dx) > side && act is Act.MediaA && settings.swipeTracks -> {
                                haptic()
                                // Как в ПК-версии: толкнуть влево — следующий трек
                                if (dx < 0) Controls.next(act.m.pkg) else Controls.prev(act.m.pkg)
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch { pull.animateTo(0f) }
                        scope.launch { stretch.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 380f)) }
                        if (BubbleMotion.pullingFromBody) BubbleMotion.endPull(null)
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dx += amount.x
                        dy += amount.y
                        // A merged bubble is pulled out of the pill by dragging toward its side.
                        if (!isExpanded && BubbleMotion.merged.value != null) {
                            val outward = if (BubbleMotion.bubbleOnLeft) -dx else dx
                            if (!BubbleMotion.pulling.value && outward > 8.dp.toPx() && abs(dx) > abs(dy)) {
                                haptic()
                                BubbleMotion.startPull(fromBody = true, startDp = 0f)
                            }
                            if (BubbleMotion.pullingFromBody) {
                                BubbleMotion.updatePull(outward / density)
                                return@detectDragGestures
                            }
                        }
                        if (!isExpanded && abs(dx) > abs(dy)) {
                            scope.launch { stretch.snapTo((dx / 140.dp.toPx()).coerceIn(-1f, 1f)) }
                        }
                        if (!isExpanded && settings.swipeExpand) {
                            scope.launch { pull.snapTo((dy / (threshold * 3)).coerceIn(0f, 1f)) }
                        }
                    },
                )
            }),
    ) {
        // Keep live updates such as track position in the same scene.
        val widths = remember { HashMap<Frame, Int>() }
        // One live content tree during expansion/collapse. AnimatedContent previously kept
        // both the compact and expanded trees measured and clipped for the entire size animation.
        // The outer size animator now owns geometry; crossfades are reserved for same-size activity swaps.
        val resizing = frames.currentState.expanded != frames.targetState.expanded
        val frameContent: @Composable (Frame, AnimatedVisibilityScope?) -> Unit = { frame, visibilityScope ->
            val act = sceneActivity(frame, scene, primary).withoutChargingWave(expanded)
            val reportWidth = if (frame == scene && !frame.expanded && onCompactWidth != null)
                Modifier.onSizeChanged { onCompactWidth(it.width) } else Modifier
            val contentMotion = when {
                resizing -> Modifier
                frames.currentState.expanded && frames.targetState.expanded -> Modifier
                s.softExpansion && (frames.currentState.expanded || frames.targetState.expanded) -> Modifier
                s.notch || s.expandStyle == ExpandStyle.INSTANT || s.expandStyle == ExpandStyle.HYPEROS -> Modifier
                s.liquidExpand -> visibilityScope?.liquidFlow(frame, frames, widths, s) ?: Modifier
                else -> visibilityScope?.classicFlow(s) ?: Modifier
            }
            val fitAtCamera = if (frame.expanded && s.expandStyle == ExpandStyle.SOFT) Modifier.layout { measurable, constraints ->
                val width = if (constraints.hasBoundedWidth) {
                    val minimum = (if (rotation == 0) 240.dp else 180.dp).roundToPx()
                    softExpansionWidth(constraints.maxWidth, s.offsetXDp.dp.roundToPx(), minimum)
                        .coerceAtLeast(constraints.minWidth)
                } else constraints.maxWidth
                val card = measurable.measure(constraints.copy(maxWidth = width))
                layout(card.width, card.height) { card.place(0, 0) }
            } else Modifier
            Box(reportWidth.then(contentMotion).then(fitAtCamera)) {
                if (frame.expanded && rotation != 0) {
                    val scroll = rememberScrollState()
                    val inset = cameraInset(s)
                    Box(Modifier.uprightSideCard(rotation).absolutePadding(
                        left = if (rotation < 0) inset else 0.dp,
                        right = if (rotation > 0) inset else 0.dp,
                    ).verticalScroll(scroll, enabled = scroll.maxValue > 0)) {
                        CompositionLocalProvider(LocalMusicBeat provides beat) {
                            ExpandedContent(
                                act, s, lyrics, battery, expandedWidth,
                                sideCamera = true, playbackPosition = playbackTimelinePosition,
                            )
                        }
                    }
                } else if (frame.expanded) {
                    CompositionLocalProvider(LocalMusicBeat provides beat) {
                        ExpandedContent(
                            act, s, lyrics, battery, expandedWidth,
                            sideCamera = belowStatusBar, playbackPosition = playbackTimelinePosition,
                        )
                    }
                } else {
                    CompactContent(act, s, expandedWidth, belowStatusBar, contentRotation = rotation)
                }
            }
        }
        Box(
            Modifier.animateContentSize(animationSpec = islandSpec(s, settle = true)),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (resizing) {
                // Render only the destination; animateContentSize smoothly moves the card bounds
                // without composing the outgoing full-screen activity a second time.
                frameContent(frames.targetState, null)
            } else {
                frames.AnimatedContent(
                    contentAlignment = Alignment.TopCenter,
                    transitionSpec = {
                        val softCard = s.softExpansion && (initialState.expanded || targetState.expanded)
                        val change = when {
                            s.expandStyle == ExpandStyle.INSTANT -> EnterTransition.None togetherWith ExitTransition.None
                            softCard -> softContentChange(s, false, targetState.expanded)
                            initialState.expanded && targetState.expanded -> switchExpandedActivity(s)
                            s.notch || s.expandStyle == ExpandStyle.HYPEROS -> fadeIn(tween(165)) togetherWith fadeOut(tween(110))
                            s.liquidExpand -> EnterTransition.None togetherWith ExitTransition.None
                            else -> classicChange(s)
                        }
                        // The parent size animator handles card geometry. Avoid a second size animation
                        // and avoid clipping the entire card while its activity content crossfades.
                        change.using(SizeTransform(clip = false) { _, _ -> snap() })
                    },
                ) { frame ->
                    frameContent(frame, this)
                }
            }
        }
    }
}

private fun softContentChange(s: IslandSettings, resizing: Boolean, opening: Boolean): ContentTransform {
    val duration = softExpansionDurationMs(s, resizing)
    val delay = if (resizing && opening) duration / 6 else 0
    val enter = fadeIn(tween(duration * 2 / 3, delayMillis = delay, easing = SoftExpansionEasing))
    val exit = fadeOut(tween(duration * 2 / 3))
    if (!resizing || !opening) return enter togetherWith exit
    return (enter + slideInVertically(tween(duration, easing = SoftExpansionEasing)) { it / 18 }) togetherWith exit
}

private fun switchExpandedActivity(s: IslandSettings): ContentTransform {
    val duration = (210 * motionScale(s)).toInt()
    val enter = fadeIn(tween(duration, easing = FastOutSlowInEasing))
    val exit = fadeOut(tween(duration * 3 / 4))
    if (s.reduceEffects || s.notch) return enter togetherWith exit
    return (enter + slideInHorizontally(tween(duration)) { it / 10 }) togetherWith
        (exit + slideOutHorizontally(tween(duration)) { -it / 10 })
}

private fun classicChange(s: IslandSettings): ContentTransform {
    val m = motionScale(s)
    val origin = TransformOrigin(0.5f, 0.3f)
    val inSpec = tween<Float>((225 * m).toInt(), easing = ExpoOut)
    val outSpec = tween<Float>((150 * m).toInt(), easing = LinearEasing)
    val enter = if (s.reduceEffects) {
        fadeIn(tween(150))
    } else {
        fadeIn(inSpec) + scaleIn(inSpec, initialScale = 0.95f, transformOrigin = origin)
    }
    val exit = if (s.reduceEffects) {
        fadeOut(tween(90))
    } else {
        fadeOut(outSpec) + scaleOut(outSpec, targetScale = 0.97f, transformOrigin = origin)
    }
    return enter togetherWith exit
}

/** Размытие к прежнему перетеканию (Android 12+): новое проявляется из 7 dp, уходящее размывается до 5 dp. */
@Composable
private fun AnimatedVisibilityScope.classicFlow(s: IslandSettings): Modifier {
    val m = motionScale(s)
    val blurCache = remember { BlurEffectCache() }
    val blur = transition.animateFloat(
        transitionSpec = {
            if (targetState == EnterExitState.Visible) tween((225 * m).toInt(), easing = ExpoOut)
            else tween((150 * m).toInt())
        },
        label = "blur",
    ) { state ->
        when {
            s.reduceEffects || !s.fxBlur -> 0f
            state == EnterExitState.PreEnter -> 7f
            state == EnterExitState.PostExit -> 5f
            else -> 0f
        }
    }
    return Modifier.graphicsLayer { blurLayer(blur.value, blurCache) }
}

/**
 * «Жидкое раскрытие», как в образце: новое содержимое вырастает из прежнего вместе с формой острова и проявляется
 * из размытия, прежнее растягивается или сжимается к размеру нового и тает. Ход — та же пружина, что у формы,
 * поэтому содержимое не обгоняет форму и не отстаёт. [widths] — ширина каждого содержимого, запомненная при измерении.
 */
@Composable
private fun AnimatedVisibilityScope.liquidFlow(key: Frame, frames: Transition<Frame>, widths: HashMap<Frame, Int>, s: IslandSettings): Modifier {
    val blurCache = remember { BlurEffectCache() }
    // «Другое» содержимое: для нового — прежнее, для уходящего — новое. Если на полпути направление
    // сменилось (раскрыли и тут же свернули), «другое» остаётся прежним — масштаб идёт дальше без скачка
    val target = frames.targetState
    val other = if (key == target) frames.currentState else target
    val from = remember { arrayOfNulls<Frame>(1) }
    if (other != key) from[0] = other
    // 0 — содержимого ещё (или уже) нет, 1 — оно на месте; читается только при рисовании
    val presence = transition.animateFloat({ islandSpec(s) }, label = "presence") { if (it == EnterExitState.Visible) 1f else 0f }
    // Проявление и таяние — своя пружина, быстрее и без отскока: новое видно уже в начале хода
    val fade = transition.animateFloat({ fadeSpec(s) }, label = "fade") { if (it == EnterExitState.Visible) 1f else 0f }
    DisposableEffect(key) { onDispose { widths.remove(key) } }
    val zoom = !s.reduceEffects
    // Blur render effects are disproportionately expensive while SizeTransform is already
    // resizing and clipping the full card. Keep the liquid scale/fade motion, then restore blur
    // for ordinary content switches once the card has settled.
    val resizing = frames.currentState != frames.targetState
    val blurDp = if (s.reduceEffects || !s.fxBlur || resizing) 0f else 8f
    return Modifier.layout { measurable, constraints ->
        val content = measurable.measure(constraints)
        widths[key] = content.width
        layout(content.width, content.height) {
            content.placeWithLayer(0, 0) {
                val p = presence.value.coerceIn(0f, 1f)
                alpha = fade.value.coerceIn(0f, 1f)
                val ow = from[0]?.let { widths[it] }
                if (zoom && ow != null && content.width > 0) {
                    val k = (ow.toFloat() / content.width).coerceIn(0.82f, 1.14f)
                    scaleX = k + (1f - k) * p
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                // Размытие сильное в начале и сходит к концу хода, а не тянется до последнего кадра
                val rest = (1f - p).coerceAtLeast(0f)
                blurLayer(blurDp * rest * sqrt(rest), blurCache)
            }
        }
    }
}

/** Размытие слоя на [dp] — на Android 12+, где оно есть, и только когда заметно. */
private class BlurEffectCache {
    private val effects = object : LinkedHashMap<Int, BlurEffect>(48, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, BlurEffect>?) = size > 48
    }
    fun effect(px: Float): BlurEffect {
        val key = (px * 2f).toInt().coerceAtLeast(1)
        return effects.getOrPut(key) { BlurEffect(key / 2f, key / 2f, TileMode.Decal) }
    }
}

private fun GraphicsLayerScope.blurLayer(dp: Float, cache: BlurEffectCache) {
    // Graphics layers retain their properties: explicitly clear a previous effect on the final frame.
    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dp > 0.3f) cache.effect(dp.dp.toPx()) else null
}

private fun Act.withoutChargingWave(opening: Boolean): Act =
    if (opening && this is Act.ChargingA && waveStartedAt != null) copy(waveStartedAt = null) else this

private val Act.expansionTarget: String get() = if (this is Act.ChargingA) Act.Idle.id else id

private fun onTap(context: Context, act: Act, expanded: Boolean, s: IslandSettings) {
    if (expanded) {
        if (act is Act.MediaA && s.playerGradient) return

        Controls.collapse()
        return
    }
    if (s.tapAction == TapAction.SCROLL_TOP) {
        perform(context, s.tapAction, act)
        return
    }
    when (act) {
        is Act.NoticeA -> {
            // Пока вводят ответ, нажатие по карточке не должно открывать приложение
            if (IslandBus.reply.value != null) return
            if (act.n.message != null) {
                when (s.tapAction) {
                    TapAction.OPEN_APP, TapAction.DISMISS_NOTIFICATION -> perform(context, s.tapAction, act)
                    TapAction.NOTHING -> Unit
                    else -> {
                        if (IslandBus.notice.value?.id != act.n.id) return
                        if (IslandBus.messageDetail.value) Controls.openNotice(context, act.n)
                        else IslandBus.messageDetail.value = true
                    }
                }
                return
            }
            act.n.openPkg?.let { Controls.openApp(context, it) }
            act.n.alarm?.let { openAlarm(context, it) }
            IslandBus.notice.value = null
        }
        // Пустой остров раскрывается, если это не выключили в «Поведении»
        is Act.Idle -> if (s.idleExpand) Controls.expand(act.expansionTarget)
        // Оплата: нажатие открывает приложение оплаты (окно Google открывать нечего)
        is Act.PayA -> if (act.pkg != PayMonitor.GMS) Controls.openApp(context, act.pkg)
        is Act.TimerA -> if (act.t.ringing) Controls.cancelTimer() else perform(context, s.tapAction, act)
        is Act.CallA -> if (act.c.incoming) {
            Controls.openCall(context, act.c)
        } else {
            perform(context, s.tapAction, act)
        }
        else -> perform(context, s.tapAction, act)
    }
}

private fun perform(context: Context, action: TapAction, act: Act) {
    if (action == TapAction.SCROLL_TOP) {
        Controls.scrollToTop()
        return
    }
    if (act is Act.NoticeA && act.n.message != null) {
        if (IslandBus.locked.value) return
        val message = act.n.message
        when (action) {
            TapAction.OPEN_APP -> Controls.openNotice(context, act.n)
            TapAction.DISMISS_NOTIFICATION -> {
                if (!com.kyotaah.dinozaki.service.NotifListener.dismiss(message.key)) android.widget.Toast.makeText(context,
                    tr("Не удалось удалить уведомление", "Couldn't dismiss notification"), android.widget.Toast.LENGTH_SHORT).show()
            }
            else -> Unit
        }
        return
    }
    if (act.transient) return
    val hasMedia = IslandBus.media.value != null
    when (action) {
        TapAction.EXPAND -> Controls.expand(act.expansionTarget)
        TapAction.OPEN_APP -> act.pkg?.let { Controls.openApp(context, it) } ?: Controls.expand(act.expansionTarget)
        TapAction.PLAY_PAUSE -> if (hasMedia) Controls.playPause() else Controls.expand(act.expansionTarget)
        TapAction.NEXT_TRACK -> if (hasMedia) Controls.next() else Controls.expand(act.expansionTarget)
        TapAction.SCREENSHOT -> Controls.screenshot()
        TapAction.SCROLL_TOP -> Unit // Handled above, including the idle island and transient cards.
        TapAction.NOTHING -> Unit
        TapAction.DISMISS_NOTIFICATION -> Unit
    }
}

/** Вторая активность — круглый пузырь справа от острова. */
private fun Act.surfaceAccent(): Color? = when (this) {
    is Act.MediaA -> m.accent
    is Act.NoticeA -> n.message?.accent ?: n.tint
    is Act.ChargingA, is Act.CallA -> Tints.Green
    is Act.TimerA, is Act.StopwatchA, is Act.ChronoA -> Tints.Orange
    is Act.TorchA -> Tints.Yellow
    is Act.ProgressA, is Act.HotspotA -> Tints.Blue
    is Act.LiveA -> liveTint(l.kind)
    else -> null
}

private const val BEAT_STRENGTH = 0.5f
private const val BEAT_LEAD_MS = 45L
private const val BEAT_ATTACK_MS = 55f
private const val BEAT_RELEASE_MS = 240f

private fun glowBreath(timeMs: Long): Float =
    0.85f + 0.15f * kotlin.math.sin(2 * Math.PI * (timeMs % 3_200L) / 3_200.0).toFloat()

@Composable
private fun BubbleContent(act: Act, s: IslandSettings, h: Dp) {
    val haptic = rememberHaptic()
    val tilt = IslandBus.glassTilt.collectAsState()
    val previewTilt = LocalGlassTilt.current
    val now = rememberNow(500, active = act is Act.TimerA && !act.t.paused && !act.t.ringing)
    val currentAct by rememberUpdatedState(act)
    val isLeft by rememberUpdatedState(s.bubbleSide == BubbleSide.LEFT)
    val gestures = s.bubbleGestures && !LocalIslandPreview.current
    val wave = (act as? Act.ChargingA)?.waveStartedAt?.let { chargingWave(s, it) } ?: Modifier
    val scope = rememberCoroutineScope()
    // Pressing squashes the bubble and letting go wobbles it back, like a drop of liquid.
    val squash = remember { Animatable(0f) }
    val finger = rememberFinger()
    val liquid = !s.reduceEffects && !LocalIslandPreview.current
    val turn by IslandBus.contentRotation.collectAsState()
    // Grab the bubble and carry it across the island to put it on the other side.
    val dragX = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    var nearPill by remember { mutableStateOf(false) }
    var crossed by remember { mutableStateOf(false) }
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val openLabel = tr("Открыть", "Open")
    Box(
        Modifier
            .size(h)
            .trackFinger(finger, liquid)
            .graphicsLayer {
                val q = if (s.reduceEffects) 0f else squash.value
                val fp = if (liquid) finger.pos.value else Offset.Zero
                val fd = if (liquid) finger.down.value else 0f
                scaleX = 1f + 0.10f * q + 0.05f * fd + 0.03f * abs(fp.x)
                scaleY = 1f - 0.14f * q + 0.03f * abs(fp.y)
                translationX = fp.x * 3.dp.toPx() + dragX.value
                translationY = fp.y * 3.dp.toPx() + dragY.value
                if (nearPill) { scaleX *= 0.86f; scaleY *= 0.86f }
            }
            .islandSurface(s, false, CircleShape, act.surfaceAccent(), tilt = { previewTilt ?: tilt.value })
            .fingerLight(finger, liquid)
            .then(wave)
            .onGloballyPositioned { coords = it }
            .then(if (gestures) Modifier.pointerInput(Unit) {
                // Free drag in any direction, portrait or landscape. Positions are read in window coordinates because
                // the bubble itself moves; they are turned into the island's own axes through the node's transform,
                // so a rotated (landscape) scene works the same way.
                var startX = 0f
                var startY = 0f
                var dxRoot = 0f
                var dyRoot = 0f
                var homeLocalX = 0f
                var fingerSide = 0f
                var startCentre = Offset.Zero
                var exX = 1f; var exY = 0f; var eyX = 0f; var eyY = 1f
                fun root(p: Offset) = coords?.localToRoot(p) ?: p
                fun readBasis() {
                    val c = coords ?: return
                    val o = c.localToRoot(Offset.Zero)
                    val a = c.localToRoot(Offset(1f, 0f)) - o
                    val b = c.localToRoot(Offset(0f, 1f)) - o
                    val la = kotlin.math.hypot(a.x, a.y).coerceAtLeast(1e-3f)
                    val lb = kotlin.math.hypot(b.x, b.y).coerceAtLeast(1e-3f)
                    exX = a.x / la; exY = a.y / la; eyX = b.x / lb; eyY = b.y / lb
                }
                fun localX(dx: Float, dy: Float) = dx * exX + dy * exY
                fun localY(dx: Float, dy: Float) = dx * eyX + dy * eyY
                fun bubbleCentre() = coords?.let { it.localToRoot(Offset(it.size.width / 2f, it.size.height / 2f)) }
                // How close the dragged bubble's centre is to the pill, in px (0 when touching or inside it).
                fun gapToPill(): Float {
                    val body = BubbleMotion.bodyRect
                    val c = bubbleCentre() ?: return Float.MAX_VALUE
                    if (body == Rect.Zero) return Float.MAX_VALUE
                    val dx = maxOf(body.left - c.x, 0f, c.x - body.right)
                    val dy = maxOf(body.top - c.y, 0f, c.y - body.bottom)
                    return kotlin.math.hypot(dx, dy)
                }
                detectDragGestures(
                    onDragStart = { p ->
                        readBasis()
                        val r = root(p); startX = r.x; startY = r.y; dxRoot = 0f; dyRoot = 0f; crossed = false
                        val body = BubbleMotion.bodyRect
                        val c = bubbleCentre()
                        homeLocalX = if (c == null || body == Rect.Zero) 0f
                        else localX(c.x - body.center.x, c.y - body.center.y) - dragX.value
                        fingerSide = homeLocalX
                        nearPill = false
                        startCentre = c ?: Offset.Zero
                        BubbleMotion.dragCentre.value = c
                    },
                    onDragEnd = {
                        val target = currentAct
                        val wasNear = nearPill
                        nearPill = false
                        BubbleMotion.dragCentre.value = null
                        if (wasNear) {
                            // Let go near the pill, from any direction: the bubble tucks into it.
                            haptic()
                            BubbleMotion.merged.value = target.id
                            scope.launch { dragX.snapTo(0f); dragY.snapTo(0f) }
                        } else {
                            val wantLeft = fingerSide < 0f
                            if (wantLeft != isLeft) {
                                haptic()
                                // The new home sits on the mirrored side; keep the bubble where it is and glide it there.
                                SettingsRepo.update { copy(bubbleSide = if (wantLeft) BubbleSide.LEFT else BubbleSide.RIGHT) }
                                scope.launch { dragX.snapTo(dragX.value + 2f * homeLocalX); dragX.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 380f)) }
                            } else {
                                scope.launch { dragX.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 420f)) }
                                val ly = localY(dxRoot, dyRoot)
                                if (ly > 36.dp.toPx() && ly > abs(localX(dxRoot, dyRoot))) { haptic(); Controls.expand(target.expansionTarget) }
                            }
                            scope.launch { dragY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 420f)) }
                        }
                        scope.launch { squash.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 420f)) }
                    },
                    onDragCancel = {
                        crossed = false
                        nearPill = false
                        BubbleMotion.dragCentre.value = null
                        scope.launch { dragX.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 400f)) }
                        scope.launch { dragY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 400f)) }
                        scope.launch { squash.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 420f)) }
                    },
                ) { change, _ ->
                    change.consume()
                    val r = root(change.position)
                    dxRoot = r.x - startX
                    dyRoot = r.y - startY
                    scope.launch { dragX.snapTo(localX(dxRoot, dyRoot)); dragY.snapTo(localY(dxRoot, dyRoot)) }
                    val body = BubbleMotion.bodyRect
                    val c = bubbleCentre()
                    if (c != null && body != Rect.Zero) fingerSide = localX(c.x - body.center.x, c.y - body.center.y)
                    BubbleMotion.dragCentre.value = Offset(startCentre.x + dxRoot, startCentre.y + dyRoot)
                    val near = kotlin.math.hypot(dxRoot, dyRoot) > 48.dp.toPx() && gapToPill() < 14.dp.toPx()
                    if (near != nearPill) { nearPill = near; if (near) haptic() }
                }
            } else Modifier)
            .pointerInput(act.id) {
                detectTapGestures(
                    onPress = {
                        scope.launch { squash.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 900f)) }
                        tryAwaitRelease()
                        scope.launch { squash.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 420f)) }
                    },
                    onTap = {
                        haptic()
                        Controls.expand(currentAct.expansionTarget)
                    },
                    // Hold the bubble to swap it with the main activity.
                    onLongPress = {
                        val target = currentAct
                        if (gestures && !target.transient && target !is Act.AlarmA && target.expansionTarget == target.id) {
                            haptic()
                            IslandBus.pinnedActivity.value = target.id
                            if (!IslandBus.expanded.value) IslandBus.focus.value = null
                        }
                    },
                )
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick(openLabel) { Controls.expand(currentAct.expansionTarget); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        val inner: Dp = h * 0.62f
        // In landscape the whole island is turned; the icon turns back so it reads upright.
        Box(Modifier.uprightGlyph(turn), contentAlignment = Alignment.Center) {
        when (act) {
            is Act.MediaA -> {
                if (act.m.loading) PlayerIndicator(act.m, s, Modifier.size(inner))
                else Art(act.m.art, h * 0.72f, h / 2)
            }
            is Act.TimerA -> {
                ProgressRing(
                    progress = if (act.t.totalMs > 0) act.t.left(now).toFloat() / act.t.totalMs else 0f,
                    color = Tints.Orange,
                    modifier = Modifier.size(inner),
                    stroke = 2.5.dp,
                )
                Icon(act.t.statusIcon, if (act.t.paused) tr("Пауза", "Paused") else tr("Таймер", "Timer"),
                    tint = Tints.Orange, modifier = Modifier.size(inner * 0.55f))
            }
            is Act.StopwatchA -> Icon(act.w.statusIcon, if (act.w.running) tr("Секундомер", "Stopwatch") else tr("Пауза", "Paused"),
                tint = Tints.Orange, modifier = Modifier.size(inner * 0.8f))
            is Act.AlarmA -> Icon(Ios.alarm, tr("Будильник", "Alarm"), tint = AlarmTint, modifier = Modifier.size(inner * 0.8f))
            is Act.TorchA -> Icon(Ios.flashlight, null, tint = Tints.Yellow, modifier = Modifier.size(inner * 0.75f))
            is Act.ChronoA -> {
                val kind = act.c.recordingKind
                val tint = if (kind != null) Tints.Red else Tints.Orange
                when {
                    act.c.pausedMs != null -> Icon(Ios.pause, tr("Пауза", "Paused"), tint = tint, modifier = Modifier.size(inner))
                    kind != null -> Icon(kind.icon, kind.title, tint = tint, modifier = Modifier.size(inner))
                    else -> AppIcon(act.c.icon, inner, Ios.timer, tint)
                }
            }
            is Act.ProgressA -> {
                ProgressRing(act.p.fraction.takeUnless { act.p.indeterminate }, Tints.Blue,
                    Modifier.size(inner), stroke = 2.5.dp, animate = !s.reduceEffects)
                Icon(act.p.transferIcon, null, tint = Tints.Blue, modifier = Modifier.size(inner * 0.5f))
            }
            is Act.CallA -> Icon(Ios.call, null, tint = Tints.Green, modifier = Modifier.size(inner * 0.7f))
            is Act.LiveA -> LiveGlyph(act.l, inner, liveTint(act.l.kind))
            is Act.ChargingA -> Icon(Ios.flash, tr("Зарядка", "Charging"), tint = Tints.Green, modifier = Modifier.size(inner * 0.7f))
            is Act.HotspotA -> Icon(androidx.compose.material.icons.Icons.Rounded.WifiTethering,
                tr("Точка доступа", "Hotspot"), tint = Tints.Blue, modifier = Modifier.size(inner))
            is Act.InboxA -> AppIcon(act.items.last().appIcon, inner, Ios.chatbubble, Tints.Blue)
            is Act.VideoA -> PulseDot(act.v.playing, inner * 0.5f)
            else -> Unit
        }
        }
    }
}

/**
 * Свечение вокруг острова: десять колец, всё прозрачнее наружу, — мягкий ореол без размытия, в запасе окна.
 * У «Как вырез» верх прямой, как у самого острова.
 */
fun DrawScope.islandGlow(color: Color, alpha: Float, corner: Float, notch: Boolean = false,
    strength: Int = 50, spreadDp: Int = 10, softness: Int = 50,
) {
    if (strength <= 0 || spreadDp <= 0) return
    val spread = spreadDp.dp.toPx()
    val opacities = FloatArray(10) { k ->
        val i = k + 1
        val falloff = if (softness == 50) 1f else (1f - (i - 1) / 10f).pow((50 - softness) / 50f)
        (0.06f * alpha * strength / 50f * falloff).coerceAtMost(0.35f)
    }
    if (notch) {
        for (i in 1..10) {
            val d = spread * i / 10f
            drawIslandRect(color, Offset(-d, -d), Size(size.width + 2 * d, size.height + 2 * d), corner + d, notch, alpha = opacities[i - 1])
        }
        return
    }
    // Ten stacked full-size fills overdraw the whole card ten times, which is what made opening it stutter.
    // The same look is one fill plus ten thin bands: band k carries what the rings k..10 would have
    // composited to there, and nothing is drawn twice.
    val band = spread / 10f
    var remaining = 1f
    val cumulative = FloatArray(10)
    for (k in 9 downTo 0) {
        remaining *= 1f - opacities[k]
        cumulative[k] = 1f - remaining
    }
    for (k in 9 downTo 1) {
        val d = band * (k + 1)
        val mid = d - band / 2f
        drawRoundRect(
            color = color, topLeft = Offset(-mid, -mid),
            size = Size(size.width + 2 * mid, size.height + 2 * mid),
            cornerRadius = CornerRadius((corner + mid).coerceAtLeast(0f)),
            style = Stroke(width = band + 0.75f), alpha = cumulative[k],
        )
    }
    val d = band
    drawRoundRect(
        color = color, topLeft = Offset(-d, -d), size = Size(size.width + 2 * d, size.height + 2 * d),
        cornerRadius = CornerRadius((corner + d).coerceAtLeast(0f)), alpha = cumulative[0],
    )
}

/** Контур формы острова со скруглением [corner] в [topLeft] — для свечения, волн и кромки вокруг него. */
private fun DrawScope.islandOutline(topLeft: Offset, size: Size, corner: Float, notch: Boolean, draw: DrawScope.(Outline) -> Unit) {
    val outline = islandShape(corner.coerceAtLeast(0f).toDp(), notch).createOutline(size, layoutDirection, this)
    translate(topLeft.x, topLeft.y) { draw(outline) }
}

/** Прямоугольник той же формы, что остров: у «Как вырез» верхние углы прямые. */
fun DrawScope.drawIslandRect(
    color: Color,
    topLeft: Offset,
    size: Size,
    corner: Float,
    notch: Boolean,
    style: DrawStyle = Fill,
    alpha: Float = 1f,
) {
    // A plain capsule is one GPU rounded-rect primitive; only the notch shape needs an Outline.
    // The glow draws ten of these every frame, so skipping the per-ring shape and path allocation matters.
    if (!notch) drawRoundRect(color = color, topLeft = topLeft, size = size,
        cornerRadius = CornerRadius(corner.coerceAtLeast(0f)), style = style, alpha = alpha)
    else islandOutline(topLeft, size, corner, notch) { drawOutline(it, color, alpha, style) }
}

fun DrawScope.drawIslandRect(
    brush: Brush,
    topLeft: Offset,
    size: Size,
    corner: Float,
    notch: Boolean,
    style: DrawStyle = Fill,
    alpha: Float = 1f,
) {
    if (!notch) drawRoundRect(brush = brush, topLeft = topLeft, size = size,
        cornerRadius = CornerRadius(corner.coerceAtLeast(0f)), alpha = alpha, style = style)
    else islandOutline(topLeft, size, corner, notch) { drawOutline(it, brush, alpha, style) }
}

/** Форма острова: капсула со скруглениями или, у «Как вырез», прямой верх у края экрана. */
fun islandShape(corner: Dp, s: IslandSettings): RoundedCornerShape =
    if (s.notch) RoundedCornerShape(s.notchTopRadius.dp, s.notchTopRadius.dp, corner, corner) else RoundedCornerShape(corner)

fun islandShape(corner: Dp, notch: Boolean): RoundedCornerShape =
    if (notch) RoundedCornerShape(0.dp, 0.dp, corner, corner) else RoundedCornerShape(corner)

/** Форма острова со скруглением из анимации: рамка и стекло читают его при рисовании и обновляются без пересборки. */
internal class AnimatedIslandShape(private val corner: State<Dp>, private val notch: Boolean, private val topRadius: Int) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val bottom = corner.value.coerceAtLeast(0.dp)
        val top = if (notch) topRadius.coerceAtLeast(0).dp else bottom
        return RoundedCornerShape(top, top, bottom, bottom).createOutline(size, layoutDirection, density)
    }
}

/** Заливка острова: цвет из «Цвета капсулы» с непрозрачностью из «Оформления». */
fun islandFill(s: IslandSettings): Color = Color(s.color).let { it.copy(alpha = it.alpha * s.islandOpacity.coerceIn(10, 100) / 100f) }

/**
 * Ширина раскрытого острова и широких плашек: почти во всю ширину экрана, уже — по «Ширине раскрытого острова»,
 * но не уже капсулы и не шире экрана.
 */
fun expandedWidth(screen: Dp, s: IslandSettings): Dp {
    val full = (screen - 22.dp).coerceAtMost(460.dp)
    return (full * (s.expandedWidthPercent.coerceIn(60, 100) / 100f)).coerceAtLeast((s.widthDp.dp + 60.dp).coerceAtMost(full))
}


private val LocalActivities = staticCompositionLocalOf<List<Act>> { emptyList() }

/** Stable aggregate: notification update times must not switch between downloads every second. */
internal fun groupedProgress(items: List<com.kyotaah.dinozaki.core.ProgressInfo>): com.kyotaah.dinozaki.core.ProgressInfo? {
    if (items.isEmpty()) return null
    val first = items.minWithOrNull(compareBy<com.kyotaah.dinozaki.core.ProgressInfo> { it.postTime }.thenBy { it.key })!!
    if (items.size == 1) return first
    val unknown = items.any { it.indeterminate || it.max <= 0 }
    return first.copy(key = "downloads", title = trf("Загрузок: {0}", "Downloads: {0}", items.size),
        progress = (items.sumOf { it.fraction.toDouble() } / items.size * 1000).toInt(), max = 1000,
        indeterminate = unknown, transferDetails = null)
}

/**
 * Makes the status bar icons melt away while a card is open: a strip in the colour of the app behind the bar
 * (sampled from the screen as the card opens) fades in over them, and its lower edge feathers into the app,
 * so it reads as the bar simply thinning out rather than a black box.
 */
@Composable
private fun StatusBarFade(visible: Boolean, s: IslandSettings) {
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        if (visible) 1f else 0f,
        androidx.compose.animation.core.tween(if (visible) 260 else 200, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "statusBarFade",
    )
    val sampled by IslandBus.statusBarTint.collectAsState()
    // Follow the app underneath smoothly: each new sample eases in instead of snapping.
    val shown = remember { androidx.compose.runtime.mutableStateOf<List<Color>?>(null) }
    val fade = remember { androidx.compose.animation.core.Animatable(1f) }
    val from = remember { androidx.compose.runtime.mutableStateOf<List<Color>?>(null) }
    LaunchedEffect(sampled) {
        val next = sampled?.map { Color(it) }
        val cur = shown.value
        if (next == null) { shown.value = null; return@LaunchedEffect }
        if (cur == null || cur.size != next.size) { shown.value = next; return@LaunchedEffect }
        from.value = cur
        fade.snapTo(0f)
        fade.animateTo(1f, androidx.compose.animation.core.tween(240, easing = androidx.compose.animation.core.LinearEasing)) {
            shown.value = cur.indices.map { lerp(cur[it], next[it], value) }
        }
        shown.value = next
    }
    val tint = shown.value
    if (alpha <= 0.01f) return
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize()
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawBehind {
                val res = android.content.res.Resources.getSystem()
                val id = res.getIdentifier("status_bar_height", "dimen", "android")
                val bar = if (id > 0) res.getDimensionPixelSize(id).toFloat() else 24.dp.toPx()
                // The window starts a little below the screen top; cover only what it can reach.
                val windowTop = (s.topOffsetDp - ISLAND_PAD_DP).dp.toPx()
                val h = (bar - windowTop).coerceAtLeast(0f)
                if (h <= 0f) return@drawBehind
                val fallback = Color(s.color)
                val c = tint ?: List(12) { fallback }
                val feather = 7.dp.toPx()
                // Colour: the app's own colour across the bar, blended towards the island's near the middle.
                drawRect(
                    Brush.horizontalGradient(
                        colorStops = Array(c.size) { i ->
                            val fx = if (c.size == 12) floatArrayOf(0.02f, 0.07f, 0.13f, 0.19f, 0.25f, 0.31f, 0.69f, 0.75f, 0.81f, 0.87f, 0.93f, 0.98f)[i] else i / (c.size - 1f)
                            fx to c[i]
                        },
                    ),
                    size = androidx.compose.ui.geometry.Size(size.width, h + feather),
                )
                // Opacity: solid over the icons, then a soft edge into the app.
                drawRect(
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = alpha), (h / (h + feather)) to Color.Black.copy(alpha = alpha), 1f to Color.Transparent,
                        endY = h + feather),
                    size = androidx.compose.ui.geometry.Size(size.width, h + feather),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
            },
    )
}
