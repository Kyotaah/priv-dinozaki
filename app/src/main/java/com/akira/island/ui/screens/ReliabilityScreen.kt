package com.akira.island.ui.screens

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.akira.island.core.IslandBus
import com.akira.island.core.tr
import com.akira.island.ui.Group
import com.akira.island.ui.GroupItem
import com.akira.island.ui.Page
import com.akira.island.ui.Perms
import com.akira.island.ui.Pos
import com.akira.island.ui.SectionHeader
import com.akira.island.ui.Tile
import com.akira.island.ui.Ui
import kotlinx.coroutines.delay

@Composable
fun ReliabilityScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val running by IslandBus.serviceRunning.collectAsState()
    val promoted by IslandBus.promotedLiveUpdates.collectAsState()

    var refreshKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1200)
            refreshKey++
        }
    }
    val accessibility = remember(refreshKey) { Perms.accessibility(context) }
    val notificationAccess = remember(refreshKey) { Perms.notifications(context) }
    val batteryUnrestricted = remember(refreshKey) { Perms.batteryUnrestricted(context) }
    val autoStartPage = remember(refreshKey) { Perms.hasAutostart(context) }
    val liveUpdateAllowed = remember(refreshKey) { Perms.canPostLiveUpdates(context) }
    val promotedApps = promoted.values.distinct().map { pkg ->
        runCatching {
            context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
    }.distinct()

    Page(
        title = tr("Центр надёжности", "Reliability center"),
        onBack = onBack,
        subtitle = tr(
            "Проверка того, что позволяет острову работать стабильно в фоне на вашей прошивке.",
            "Checks the access and background settings that help the island stay reliable on your device.",
        ),
    ) {
        SectionHeader(tr("Состояние службы", "Service status"), topSpace = 0)
        Group {
            GroupItem(
                Pos.Single, Icons.Rounded.Tune,
                tr("Служба острова", "Island service"),
                when {
                    running -> tr("Работает сейчас", "Running now")
                    accessibility -> tr("Доступ включён, но служба сейчас не запущена", "Access is enabled, but the service is not currently running")
                    else -> tr("Требуется включить специальный доступ", "Accessibility access needs to be enabled")
                },
                color = if (running) Tile.Green else Tile.Orange,
                onClick = { Perms.openAccessibility(context) },
                trailing = { Text(if (running) tr("ГОТОВО", "READY") else tr("ПРОВЕРИТЬ", "CHECK"), color = Ui.Sub) },
            )
        }

        SectionHeader(tr("Обязательные разрешения", "Required access"))
        Group {
            GroupItem(Pos.First, Icons.Rounded.Tune,
                tr("Специальные возможности", "Accessibility service"),
                if (accessibility) tr("Включено", "Enabled") else tr("Не включено", "Not enabled"),
                color = if (accessibility) Tile.Green else Tile.Red,
                onClick = { Perms.openAccessibility(context) })
            GroupItem(Pos.Last, Icons.Rounded.Tune,
                tr("Доступ к уведомлениям", "Notification access"),
                if (notificationAccess) tr("Включён", "Enabled") else tr("Не включён", "Not enabled"),
                color = if (notificationAccess) Tile.Green else Tile.Red,
                onClick = { Perms.openNotifications(context) })
        }

        SectionHeader(tr("Работа в фоне", "Background operation"))
        Group {
            GroupItem(Pos.First, Icons.Rounded.Tune,
                tr("Батарея · без ограничений", "Battery · unrestricted"),
                if (batteryUnrestricted) tr("Ограничения сняты", "No battery optimization restrictions")
                else tr("Android может приостанавливать службу", "Android may pause the service"),
                color = if (batteryUnrestricted) Tile.Green else Tile.Orange,
                onClick = { Perms.openBattery(context) })
            GroupItem(Pos.Last, Icons.Rounded.Tune,
                tr("Автозапуск производителя", "Manufacturer auto-start"),
                if (autoStartPage) tr("Для этой прошивки есть отдельная страница", "A vendor-specific settings page is available")
                else tr("Отдельная страница не обнаружена — проверьте настройки приложения вручную", "No vendor page was detected; check app settings manually"),
                color = if (autoStartPage) Tile.Green else Tile.Gray,
                onClick = { Perms.openAutostart(context) })
        }

        SectionHeader(tr("Android 16 Live Updates", "Android 16 Live Updates"))
        Group {
            GroupItem(
                Pos.Single, Icons.Rounded.Tune,
                tr("Публикация Dinozaki", "Dinozaki promotion access"),
                when {
                    Build.VERSION.SDK_INT < 36 -> tr("Нужен Android 16 или новее", "Requires Android 16 or newer")
                    liveUpdateAllowed -> tr("Разрешено системой", "Allowed by Android")
                    else -> tr("Не разрешено для Dinozaki", "Not allowed for Dinozaki")
                },
                color = if (liveUpdateAllowed) Tile.Green else Tile.Orange,
                onClick = { Perms.openLiveUpdateSettings(context) },
            )
            GroupItem(
                Pos.Single, Icons.Rounded.Tune,
                tr("Обнаружено от других приложений", "Detected from other apps"),
                if (promotedApps.isEmpty()) tr("Пока нет активных системно-продвинутых уведомлений", "No currently promoted notifications detected")
                else promotedApps.joinToString(" · "),
                color = if (promotedApps.isEmpty()) Tile.Gray else Tile.Teal,
            )
        }
        Text(
            tr(
                "Dinozaki распознаёт уведомления, которые Android действительно пометил как Live Updates. Само продвижение создаёт исходное приложение; Dinozaki не подменяет его уведомление и не повторно публикует его содержимое.",
                "Dinozaki recognizes notifications that Android has actually promoted as Live Updates. The source app owns the promotion; Dinozaki does not impersonate it or repost its contents.",
            ),
            color = Ui.Sub,
        )
    }
}
