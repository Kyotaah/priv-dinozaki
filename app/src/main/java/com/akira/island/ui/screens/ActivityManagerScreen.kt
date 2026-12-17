package com.akira.island.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.akira.island.core.IslandBus
import com.akira.island.core.tr
import com.akira.island.data.ExpandStyle
import com.akira.island.data.SettingsRepo
import com.akira.island.service.HotspotMonitor
import com.akira.island.ui.ChoiceDialog
import com.akira.island.ui.Group
import com.akira.island.ui.GroupItem
import com.akira.island.ui.Page
import com.akira.island.ui.Pos
import com.akira.island.ui.SectionHeader
import com.akira.island.ui.Tile
import com.akira.island.ui.Ui

private data class ManagedActivity(val id: String, val title: String, val description: String)

private fun managedActivities() = listOf(
    ManagedActivity("call", tr("Звонок", "Call"), tr("Телефонные и VoIP-вызовы", "Phone and VoIP calls")),
    ManagedActivity("pay", tr("Оплата", "Payment"), tr("Активная оплата телефоном", "Active tap-to-pay session")),
    ManagedActivity("timer", tr("Таймер", "Timer"), tr("Таймер Dinozaki и звонящий таймер", "Dinozaki timer and ringing timer")),
    ManagedActivity("live", tr("Навигация и поездки", "Navigation and rides"), tr("Навигация, поездки и доставка из уведомлений", "Navigation, rides, and delivery notifications")),
    ManagedActivity("stopwatch", tr("Секундомер", "Stopwatch"), tr("Секундомер Dinozaki", "Dinozaki stopwatch")),
    ManagedActivity("chrono", tr("Таймеры и запись", "Timers and recording"), tr("Системные таймеры, секундомеры и запись", "System timers, stopwatches, and recording")),
    ManagedActivity("media", tr("Музыка", "Media"), tr("Активный медиаплеер", "Active media player")),
    ManagedActivity("progress", tr("Прогресс", "Progress"), tr("Загрузки и прогресс уведомлений", "Downloads and notification progress")),
    ManagedActivity("torch", tr("Фонарик", "Flashlight"), tr("Состояние фонарика", "Flashlight state")),
    ManagedActivity("hotspot", tr("Точка доступа", "Hotspot"), tr("Состояние точки доступа", "Hotspot state")),
    ManagedActivity("charging", tr("Зарядка", "Charging"), tr("Подключение питания и заряд", "Power connection and battery level")),
    ManagedActivity("inbox", tr("История уведомлений", "Notification inbox"), tr("Ожидающие уведомления", "Notifications waiting in the island")),
    ManagedActivity("alarm", tr("Будильник", "Alarm"), tr("Ближайший будильник", "Next scheduled alarm")),
)

private val defaultActivityOrder = listOf(
    "call", "torch", "timer", "live", "stopwatch", "chrono", "media",
    "progress", "hotspot", "charging", "inbox", "alarm",
)

@Composable
fun ActivityManagerScreen(onBack: () -> Unit) {
    val settings by SettingsRepo.state.collectAsState()
    val media by IslandBus.media.collectAsState()
    val progress by IslandBus.progress.collectAsState()
    val chrono by IslandBus.chrono.collectAsState()
    val calls by IslandBus.calls.collectAsState()
    val live by IslandBus.live.collectAsState()
    val timer by IslandBus.timer.collectAsState()
    val stopwatch by IslandBus.stopwatch.collectAsState()
    val torch by IslandBus.torch.collectAsState()
    val battery by IslandBus.battery.collectAsState()
    val inbox by IslandBus.inbox.collectAsState()
    val alarm by IslandBus.nextAlarm.collectAsState()
    val pay by IslandBus.payReady.collectAsState()
    val hotspot by HotspotMonitor.state.collectAsState()
    val focus by IslandBus.focus.collectAsState()
    val pinned by IslandBus.pinnedActivity.collectAsState()

    var styleTarget by remember { mutableStateOf<String?>(null) }
    val activities = managedActivities()
    val activeIds = buildSet {
        if (calls.isNotEmpty()) add("call")
        if (pay != null) add("pay")
        if (timer != null) add("timer")
        if (live.isNotEmpty()) add("live")
        if (stopwatch != null) add("stopwatch")
        if (chrono.isNotEmpty()) add("chrono")
        if (media != null) add("media")
        if (progress.isNotEmpty()) add("progress")
        if (torch.on) add("torch")
        if (hotspot.enabled == true) add("hotspot")
        if (battery.charging) add("charging")
        if (inbox.isNotEmpty()) add("inbox")
        if (alarm != null) add("alarm")
    }

    fun selectMain(id: String) {
        IslandBus.focus.value = id
        IslandBus.pinnedActivity.value = id
        IslandBus.expanded.value = true
    }

    val configuredOrder = if (settings.activityPriority.isEmpty()) defaultActivityOrder
        else settings.activityPriority + defaultActivityOrder.filterNot { it in settings.activityPriority }

    fun moveActivity(id: String, direction: Int) {
        val index = configuredOrder.indexOf(id)
        val target = index + direction
        if (index < 0 || target !in configuredOrder.indices) return
        val reordered = configuredOrder.toMutableList()
        val item = reordered.removeAt(index)
        reordered.add(target, item)
        SettingsRepo.update { copy(activityPriority = reordered) }
    }

    Page(
        title = tr("Менеджер активностей", "Activity manager"),
        onBack = onBack,
        subtitle = tr(
            "Управляйте тем, что получает главное место в капсуле, и настройте отдельную анимацию для каждого типа.",
            "Choose what takes the main capsule and customize the expansion animation for each activity type.",
        ),
    ) {
        SectionHeader(tr("Главная активность", "Main activity"), topSpace = 0)
        Group {
            GroupItem(
                Pos.Single, Icons.Rounded.Tune,
                tr("Автоматический выбор", "Automatic selection"),
                tr("Сбросить ручной выбор и вернуть приоритеты", "Clear manual focus and restore priority selection"),
                color = Tile.Blue,
                onClick = {
                    IslandBus.focus.value = null
                    IslandBus.pinnedActivity.value = null
                },
                trailing = {
                    Text(if (focus == null && pinned == null) tr("АКТИВНО", "ACTIVE") else tr("СБРОС", "RESET"),
                        color = Ui.Sub)
                },
            )
        }

        val active = activities.filter { it.id in activeIds }
        Group {
            if (active.isEmpty()) {
                GroupItem(
                    Pos.Single, Icons.Rounded.Tune,
                    tr("Нет активностей", "No active activities"),
                    tr("Запустите музыку, таймер или другое поддерживаемое действие — оно появится здесь.", "Start music, a timer, or another supported activity and it will appear here."),
                    color = Tile.Gray,
                )
            } else {
                active.forEachIndexed { index, item ->
                    val selected = focus == item.id || pinned == item.id
                    GroupItem(
                        when {
                            active.size == 1 -> Pos.Single
                            index == 0 -> Pos.First
                            index == active.lastIndex -> Pos.Last
                            else -> Pos.Middle
                        },
                        Icons.Rounded.Tune,
                        item.title,
                        item.description,
                        color = if (selected) Tile.Green else Tile.Purple,
                        onClick = { selectMain(item.id) },
                        trailing = {
                            Text(if (selected) tr("ГЛАВНАЯ", "MAIN") else tr("ВЫБРАТЬ", "SELECT"),
                                color = if (selected) Tile.Green else Ui.Sub)
                        },
                    )
                }
            }
        }

        SectionHeader(tr("Порядок приоритета", "Priority order"))
        Text(
            tr("Перемещайте типы вверх или вниз. Входящие вызовы, звонящие таймеры и активная оплата сохраняют системный приоритет.",
                "Move activity types up or down. Incoming calls, ringing timers, and active payment retain their system priority."),
            color = Ui.Sub,
        )
        Group {
            configuredOrder.forEachIndexed { index, id ->
                val item = activities.firstOrNull { it.id == id } ?: return@forEachIndexed
                GroupItem(
                    when {
                        configuredOrder.size == 1 -> Pos.Single
                        index == 0 -> Pos.First
                        index == configuredOrder.lastIndex -> Pos.Last
                        else -> Pos.Middle
                    },
                    Icons.Rounded.Tune,
                    item.title,
                    tr("Приоритет {0} · Нажмите, чтобы изменить анимацию", "Priority {0} · Tap to customize motion").replace("{0}", (index + 1).toString()),
                    color = Tile.Indigo,
                    onClick = { styleTarget = id },
                    trailing = {
                        TextButton(enabled = index > 0, onClick = { moveActivity(id, -1) }) { Text("↑") }
                        TextButton(enabled = index < configuredOrder.lastIndex, onClick = { moveActivity(id, 1) }) { Text("↓") }
                    },
                )
            }
        }

        SectionHeader(tr("Анимация по типу активности", "Per-activity animation"))
        Group {
            activities.forEachIndexed { index, item ->
                val selectedStyle = settings.activityExpandStyles[item.id]
                GroupItem(
                    when {
                        activities.size == 1 -> Pos.Single
                        index == 0 -> Pos.First
                        index == activities.lastIndex -> Pos.Last
                        else -> Pos.Middle
                    },
                    Icons.Rounded.Tune,
                    item.title,
                    selectedStyle?.title ?: tr("Как в общих настройках · {0}", "Use global setting · {0}")
                        .replace("{0}", settings.expandStyle.title),
                    color = Tile.Purple,
                    onClick = { styleTarget = item.id },
                ) {
                    Text(tr("ИЗМЕНИТЬ", "EDIT"), color = Ui.Sub)
                }
            }
        }
    }

    styleTarget?.let { id ->
        val item = activities.firstOrNull { it.id == id }
        val current = settings.activityExpandStyles[id]
        ChoiceDialog(
            title = tr("Анимация · {0}", "Animation · {0}").replace("{0}", item?.title ?: id),
            options = listOf<ExpandStyle?>(null) + ExpandStyle.entries,
            selected = current,
            label = { value -> value?.title ?: tr("Общие настройки", "Global setting") },
            onPick = { value ->
                SettingsRepo.update {
                    copy(activityExpandStyles = if (value == null) activityExpandStyles - id
                        else activityExpandStyles + (id to value))
                }
            },
            onDismiss = { styleTarget = null },
        )
    }
}
