package com.kyotaah.drizaki.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import android.view.WindowManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Monitor
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.kyotaah.drizaki.core.tr
import com.kyotaah.drizaki.data.FxRate
import com.kyotaah.drizaki.data.SettingsRepo
import com.kyotaah.drizaki.ui.Group
import com.kyotaah.drizaki.ui.GroupItem
import com.kyotaah.drizaki.ui.SectionHeader
import com.kyotaah.drizaki.ui.Page
import com.kyotaah.drizaki.ui.Pos
import com.kyotaah.drizaki.ui.Tile
import com.kyotaah.drizaki.ui.Ui

private data class DeviceSnapshot(
    val model: String,
    val android: String,
    val resolution: String,
    val currentRefresh: Int,
    val peakRefresh: Int,
    val appHeapMb: Int,
    val batteryPercent: Int?,
    val batterySaver: Boolean,
    val blurEnabled: Boolean?,
    val thermal: String,
)

@Composable
fun DeviceInsightsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val snapshot = remember(context) { readDeviceSnapshot(context) }
    val settings by SettingsRepo.state.collectAsState()

    val fluidRate = if (snapshot.peakRefresh >= 90) FxRate.MAX else FxRate.SMOOTH
    val balancedActive = !settings.reduceEffects &&
        settings.fxRate == FxRate.SMOOTH &&
        !settings.fxGlow && !settings.glowBooster
    val fluidActive = !settings.reduceEffects &&
        settings.fxRate == fluidRate &&
        settings.fxGlow
    val saverActive = settings.reduceEffects &&
        settings.fxRate == FxRate.ECO &&
        !settings.fxGlow && !settings.glowBooster

    Page(
        title = tr("Интеллект устройства", "Device intelligence"),
        onBack = onBack,
        subtitle = tr(
            "Сводка возможностей телефона и локальные профили Dynamic Rizaki.",
            "A local overview of your phone's capabilities and Dynamic Rizaki performance profiles.",
        ),
    ) {
        SectionHeader(tr("Профиль устройства", "Device profile"))
        Group {
            GroupItem(
                Pos.First, Icons.Rounded.Smartphone,
                tr("Устройство", "Device"),
                snapshot.model,
                color = Tile.Device,
            )
            GroupItem(
                Pos.Middle, Icons.Rounded.Monitor,
                tr("Версия Android", "Android version"),
                snapshot.android,
                color = Tile.Indigo,
            )
            GroupItem(
                Pos.Middle, Icons.Rounded.Monitor,
                tr("Разрешение экрана", "Display resolution"),
                snapshot.resolution,
                color = Tile.Blue,
            )
            GroupItem(
                Pos.Last, Icons.Rounded.Speed,
                tr("Частота обновления", "Refresh rate"),
                tr(
                    "Сейчас {0} Гц · поддерживается до {1} Гц",
                    "Current {0} Hz · supports up to {1} Hz",
                ).replace("{0}", snapshot.currentRefresh.toString())
                    .replace("{1}", snapshot.peakRefresh.toString()),
                color = Tile.Purple,
            )
        }

        SectionHeader(tr("Системные возможности", "System capabilities"))
        Group {
            GroupItem(
                Pos.First, Icons.Rounded.Memory,
                tr("Лимит памяти приложения", "App memory class"),
                tr(
                    "{0} МБ — лимит класса кучи Android, не объём всей ОЗУ",
                    "{0} MB — Android app heap class, not total device RAM",
                ).replace("{0}", snapshot.appHeapMb.toString()),
                color = Tile.Teal,
            )
            GroupItem(
                Pos.Middle, Icons.Rounded.BatterySaver,
                tr("Энергосбережение", "Battery saver"),
                if (snapshot.batterySaver) tr("Включено в Android", "Enabled by Android")
                else tr("Сейчас выключено", "Currently off"),
                color = if (snapshot.batterySaver) Tile.Orange else Tile.Green,
            )
            GroupItem(
                Pos.Middle, Icons.Rounded.BatterySaver,
                tr("Уровень заряда", "Battery level"),
                snapshot.batteryPercent?.let { "$it%" } ?: tr("Недоступно", "Unavailable"),
                color = Tile.Green,
            )
            GroupItem(
                Pos.Middle, Icons.Rounded.BlurOn,
                tr("Системное размытие", "System backdrop blur"),
                when (snapshot.blurEnabled) {
                    true -> tr("Доступно сейчас", "Available right now")
                    false -> tr("Недоступно или отключено системой", "Unavailable or disabled by the system")
                    null -> tr("Эта версия Android не предоставляет API размытия", "This Android version does not expose the blur API")
                },
                color = if (snapshot.blurEnabled == true) Tile.Teal else Tile.Gray,
            )
            GroupItem(
                Pos.Last, Icons.Rounded.Tune,
                tr("Тепловой статус", "Thermal status"),
                snapshot.thermal,
                color = Tile.Orange,
            )
        }

        SectionHeader(tr("Умные профили Dynamic Rizaki", "Dynamic Rizaki smart profiles"))
        Group {
            GroupItem(
                Pos.First, Icons.Rounded.Tune,
                tr("Сбалансированный", "Balanced"),
                tr("Плавность и умеренные эффекты для повседневного использования.", "Smooth everyday use with moderate effects."),
                color = Tile.Blue,
                onClick = {
                    SettingsRepo.update {
                        copy(
                            reduceEffects = false,
                            fxRate = FxRate.SMOOTH,
                            fxBlur = true,
                            fxEqualizer = true,
                            fxGlow = false,
                            glowBooster = false,
                            batterySaver = false,
                        )
                    }
                },
                trailing = { ProfileState(balancedActive) },
            )
            GroupItem(
                Pos.Middle, Icons.Rounded.Speed,
                tr("Максимальная плавность", "Fluid"),
                tr("Использует доступную частоту экрана и включает визуальные эффекты.", "Uses the available display rate and enables visual effects."),
                color = Tile.Purple,
                onClick = {
                    SettingsRepo.update {
                        copy(
                            reduceEffects = false,
                            fxRate = fluidRate,
                            fxBlur = true,
                            fxEqualizer = true,
                            fxGlow = true,
                            glowBooster = false,
                            batterySaver = false,
                        )
                    }
                },
                trailing = { ProfileState(fluidActive) },
            )
            GroupItem(
                Pos.Last, Icons.Rounded.BatterySaver,
                tr("Экономия энергии", "Battery friendly"),
                tr("Снижает частоту анимаций и отключает тяжёлые визуальные эффекты Dynamic Rizaki.", "Reduces animation updates and disables heavier Dynamic Rizaki visual effects."),
                color = Tile.Green,
                onClick = {
                    SettingsRepo.update {
                        copy(
                            reduceEffects = true,
                            fxRate = FxRate.ECO,
                            fxBlur = false,
                            fxEqualizer = false,
                            fxGlow = false,
                            glowBooster = false,
                            batterySaver = true,
                        )
                    }
                },
                trailing = { ProfileState(saverActive) },
            )
        }
        Text(
            tr(
                "Профили меняют только настройки эффектов Dynamic Rizaki. Они не разгоняют процессор и не меняют системный режим питания Android.",
                "Profiles only change Dynamic Rizaki effect settings. They do not overclock the processor or change Android's system power mode.",
            ),
            color = Ui.Sub,
        )
        Text(
            tr(
                "Данные считываются на телефоне и никуда не отправляются. Значение памяти — это лимит кучи для приложения, а не показатель свободной ОЗУ.",
                "These details are read locally and are not sent anywhere. The memory value is the app heap class, not free device RAM.",
            ),
            color = Ui.Sub,
        )
    }
}

@Composable
private fun ProfileState(active: Boolean) {
    Text(
        if (active) tr("АКТИВЕН", "ACTIVE") else tr("ПРИМЕНИТЬ", "APPLY"),
        color = if (active) Tile.Green else Ui.Sub,
    )
}

private fun readDeviceSnapshot(context: Context): DeviceSnapshot {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    @Suppress("DEPRECATION")
    val display: Display? = windowManager.defaultDisplay
    val metrics = context.resources.displayMetrics
    val width = metrics.widthPixels
    val height = metrics.heightPixels
    val resolution = "$width × $height px · ${metrics.densityDpi} dpi"

    @Suppress("DEPRECATION")
    val currentRefresh = display?.refreshRate?.toInt()?.coerceAtLeast(1) ?: 60
    val supportedRates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && display != null) {
        runCatching { display.supportedModes.map { it.refreshRate.toInt() }.filter { it > 0 } }
            .getOrDefault(emptyList())
    } else emptyList()
    val peakRefresh = (supportedRates.maxOrNull() ?: currentRefresh).coerceAtLeast(currentRefresh)

    val batteryRaw = runCatching {
        batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }.getOrNull()
    val battery = batteryRaw?.takeIf { it in 1..100 }

    val blur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { windowManager.isCrossWindowBlurEnabled }.getOrNull()
    } else null

    val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> tr("Нормальный", "Normal")
            PowerManager.THERMAL_STATUS_LIGHT -> tr("Небольшая нагрузка", "Light")
            PowerManager.THERMAL_STATUS_MODERATE -> tr("Умеренный", "Moderate")
            PowerManager.THERMAL_STATUS_SEVERE -> tr("Высокий", "High")
            PowerManager.THERMAL_STATUS_CRITICAL -> tr("Критический", "Critical")
            PowerManager.THERMAL_STATUS_EMERGENCY -> tr("Экстренный", "Emergency")
            PowerManager.THERMAL_STATUS_SHUTDOWN -> tr("Отключение", "Shutdown")
            else -> tr("Неизвестно", "Unknown")
        }
    } else tr("Не поддерживается API Android", "Not exposed by this Android API")

    return DeviceSnapshot(
        model = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        android = "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
        resolution = resolution,
        currentRefresh = currentRefresh,
        peakRefresh = peakRefresh,
        appHeapMb = activityManager.memoryClass,
        batteryPercent = battery,
        batterySaver = powerManager.isPowerSaveMode,
        blurEnabled = blur,
        thermal = thermal,
    )
}
