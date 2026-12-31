package com.kyotaah.dinozaki.ui.screens

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.data.SettingsRepo
import com.kyotaah.dinozaki.service.KeepAliveService
import com.kyotaah.dinozaki.ui.Group
import com.kyotaah.dinozaki.ui.GroupItem
import com.kyotaah.dinozaki.ui.GroupToggle
import com.kyotaah.dinozaki.ui.Page
import com.kyotaah.dinozaki.ui.Perms
import com.kyotaah.dinozaki.ui.Perms.Vendor
import com.kyotaah.dinozaki.ui.Pos
import com.kyotaah.dinozaki.ui.Screen
import com.kyotaah.dinozaki.ui.SectionHeader
import com.kyotaah.dinozaki.ui.Tile

/**
 * «Чтобы остров не закрывался»: Xiaomi (HyperOS), Oppo, realme, OnePlus (ColorOS), Samsung и другие сами
 * выгружают приложения в фоне — особенно если смахнуть их из недавних. Здесь кнопки прямо в нужные
 * настройки этой прошивки и подсказка, как закрепить остров в недавних.
 */
@Composable
fun KeepAliveScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vendor = Perms.vendor()
    val (battery, _) = rememberOnResume { Perms.batteryUnrestricted(context) }
    val s by SettingsRepo.state.collectAsState()

    Page(tr("Чтобы остров не закрывался", "Keep the island running"), onBack,
        subtitle = tr("Прошивка телефона может выгружать остров в фоне — тогда он пропадает, пока его не включить снова",
            "Your phone's firmware may stop the island in the background — then it disappears until you turn it on again")) {
        // Процесс со службой на переднем плане Android не закрывает, когда приложение смахивают из недавних
        GroupToggle(
            Pos.Single, Icons.Rounded.PushPin, tr("Не выгружать остров", "Keep the island loaded"),
            tr("Остров не пропадёт, даже если смахнуть приложение из недавних. Android может показать тихое уведомление",
                "The island stays even if you swipe the app away from recent apps. Android may show a quiet notification"),
            s.keepAlive, color = Tile.Purple,
        ) { v ->
            SettingsRepo.update { copy(keepAlive = v) }
            KeepAliveService.sync(context)
        }

        Group {
            GroupItem(
                if (Perms.hasAutostart(context)) Pos.First else Pos.Single, Icons.Rounded.BatteryChargingFull,
                tr("Батарея без ограничений", "Unrestricted battery"),
                batteryHint(vendor), onClick = { Perms.openBattery(context) }, color = Tile.Green,
            ) { Status(battery) }
            if (Perms.hasAutostart(context)) {
                GroupItem(
                    Pos.Last, Icons.Rounded.RocketLaunch, tr("Автозапуск", "Autostart"),
                    tr("Включите для «Динамического острова» — тогда он запустится сам после перезагрузки и закрытия",
                        "Turn it on for Dynamic Island — then it starts by itself after a reboot or being closed"),
                    onClick = { Perms.openAutostart(context) }, color = Tile.Orange,
                ) { Arrow() }
            }
        }

        if (vendor == Vendor.TRANSSION) {
            SectionHeader(if (Build.VERSION.SDK_INT >= 36) tr("XOS 16 · работа в фоне", "XOS 16 · background activity")
                else tr("Infinix / TECNO · работа в фоне", "Infinix / TECNO · background activity"))
            InfoText(transsionBackgroundHint(Build.VERSION.SDK_INT >= 36))
        }

        SectionHeader(tr("Закрепите в недавних", "Lock it in recent apps"))
        InfoText(lockHint(vendor))

        SectionHeader(tr("Если остров всё равно пропал", "If the island still disappears"))
        Group {
            GroupItem(
                Pos.First, Icons.Rounded.Lock, tr("Спец. возможности", "Accessibility"),
                tr("Выключите и снова включите службу «Динамический остров»", "Turn the Dynamic Island service off and on again"),
                onClick = { Perms.openAccessibility(context) }, color = Tile.Blue,
            ) { Arrow() }
            AppDetailsItem(Pos.Last)
        }
    }
}

/** Пункт «Чтобы остров не закрывался» — в «Разрешениях» и «О приложении». */
@Composable
internal fun KeepAliveItem(pos: Pos, open: (Screen) -> Unit) {
    GroupItem(pos, Icons.Rounded.BatteryChargingFull, tr("Чтобы остров не закрывался", "Keep the island running"),
        tr("Батарея, автозапуск и закрепление в недавних", "Battery, autostart and locking in recent apps"),
        onClick = { open(Screen.KEEPALIVE) }, color = Tile.Green) { Arrow() }
}

/** «О приложении» в настройках Android: ограниченные настройки, разрешения, батарея. */
@Composable
internal fun AppDetailsItem(pos: Pos) {
    val context = LocalContext.current
    GroupItem(pos, Icons.Rounded.Security, tr("О приложении в системе", "App info in Android"),
        tr("Ограниченные настройки, разрешения, батарея", "Restricted settings, permissions, battery"),
        onClick = { Perms.openAppDetails(context) }, color = Tile.Gray)
}

private fun batteryHint(v: Vendor): String = when (v) {
    Vendor.XIAOMI -> tr("«Контроль активности» или «Экономия энергии» → «Нет ограничений»",
        "Battery saver or “Activity control” → “No restrictions”")
    Vendor.SAMSUNG -> tr("«Батарея» → «Без ограничений», и уберите остров из «Приложений в спящем режиме»",
        "Battery → Unrestricted, and remove the island from Sleeping apps")
    Vendor.OPPO -> tr("«Использование батареи» → разрешите работу в фоне", "Battery usage → allow background activity")
    else -> tr("Найдите «Динамический остров» и выберите «Не оптимизировать» или «Без ограничений»",
        "Find Dynamic Island and choose “Don't optimize” or “Unrestricted”")
}

private fun lockHint(v: Vendor): String = when (v) {
    Vendor.XIAOMI -> tr(
        "Откройте недавние приложения, зажмите карточку «Динамический остров» и нажмите на замок. " +
            "Закреплённое приложение HyperOS и MIUI не закрывают, даже когда вы чистите недавние.",
        "Open recent apps, long-press the Dynamic Island card and tap the lock. HyperOS and MIUI don't close a " +
            "locked app, even when you clear recent apps.",
    )
    Vendor.OPPO -> tr(
        "Откройте недавние приложения, нажмите «⋮» над карточкой «Динамический остров» (или потяните её вниз) " +
            "и выберите «Заблокировать».",
        "Open recent apps, tap “⋮” above the Dynamic Island card (or pull it down) and choose “Lock”.",
    )
    Vendor.SAMSUNG -> tr(
        "Откройте недавние приложения, нажмите на значок над карточкой «Динамический остров» и выберите «Не закрывать».",
        "Open recent apps, tap the icon above the Dynamic Island card and choose “Keep open”.",
    )
    Vendor.TRANSSION -> tr(
        "Откройте недавние приложения. Если над карточкой Dinozaki есть меню рядом с названием приложения, выберите «Закрепить» или «Заблокировать». На некоторых сборках XOS этот пункт отсутствует.",
        "Open Recents. If a menu appears beside Dinozaki’s app name above its card, choose “Pin” or “Lock”. Some XOS builds do not show this option.",
    )
    else -> tr(
        "Откройте недавние приложения и потяните карточку «Динамический остров» вниз или зажмите её — " +
            "появится замок. Закреплённое приложение не закрывается, когда вы чистите недавние.",
        "Open recent apps and pull the Dynamic Island card down or long-press it — a lock appears. A locked app " +
            "isn't closed when you clear recent apps.",
    )
}


private fun transsionBackgroundHint(android16: Boolean): String = if (android16) tr(
    "В XOS 16 откройте Настройки → Управление приложениями → Список приложений → Dinozaki → Батарея. Разрешите работу в фоне и, если такой переключатель есть, выключите «Останавливать приложение при бездействии». Если на вашей прошивке есть Phone Master / Auto-start management, разрешите Dinozaki в автозапуске и Protected apps. Названия и наличие пунктов могут отличаться после обновлений.",
    "On XOS 16, open Settings → App management → App list → Dinozaki → Battery. Allow background activity and, if shown, turn off “Stop app when idle”. If your build includes Phone Master / Auto-start management, allow Dinozaki in Auto-start and Protected apps. Menu names and availability can vary by update."
) else tr(
    "Откройте Настройки → Управление приложениями → Dinozaki → Батарея и разрешите работу в фоне. Если Phone Master / Auto-start management доступен, разрешите Dinozaki в автозапуске и Protected apps. Названия пунктов зависят от версии XOS / HiOS.",
    "Open Settings → App management → Dinozaki → Battery and allow background activity. If Phone Master / Auto-start management is available, allow Dinozaki in Auto-start and Protected apps. Menu names vary by XOS / HiOS version."
)
