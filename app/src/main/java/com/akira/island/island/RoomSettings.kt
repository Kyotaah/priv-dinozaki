package com.akira.island.island

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.tr
import com.akira.island.data.IslandSettings
import com.akira.island.data.SettingsRepo

/** Solid colours and gradient presets offered by the Lyrics Room; the room reads the same lists. */
internal val ROOM_SOLIDS = listOf(0xFF11131C, 0xFF000000, 0xFF2A1220, 0xFF10261F, 0xFF1B1F4A, 0xFF2B2B30, 0xFFF5F5F7, 0xFFF3E7D3).map { it.toInt() }
internal val ROOM_PRESETS: List<Pair<Int, Int>> = listOf(
    0xFF141E30 to 0xFF243B55, 0xFF42275A to 0xFF734B6D, 0xFFF3E7D3 to 0xFFE8C9A0,
    0xFF0F2027 to 0xFF2C5364, 0xFFFFDEE9 to 0xFFB5FFFC, 0xFF3A1C1C to 0xFFB4452B,
).map { it.first.toInt() to it.second.toInt() }

/** The layout the room actually draws: a preset, or the custom values. */
internal data class RoomSpec(val panelRight: Boolean, val panelWidth: Int, val art: Boolean, val info: Boolean,
                             val controls: Boolean, val seek: Boolean, val artSize: Int)

internal fun IslandSettings.roomSpec(): RoomSpec = when (roomLayout) {
    1 -> RoomSpec(true, 42, true, true, true, true, 100)
    2 -> RoomSpec(false, 30, true, true, true, true, 80)
    3 -> RoomSpec(false, 0, false, false, false, false, 100)
    4 -> RoomSpec(roomPanelRight, roomPanelWidth, roomShowArt, roomShowInfo, roomShowControls, roomShowSeek, roomArtSize)
    else -> RoomSpec(false, 42, true, true, true, true, 100)
}

/** What the idle card turns into while the Lyrics Room is open. Everything saves as soon as it changes. */
@Composable
internal fun RoomSettings(s: IslandSettings) {
    fun set(block: IslandSettings.() -> IslandSettings) = SettingsRepo.update(block)
    var custom by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Настройки комнаты", "Room settings"), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f))
            val inRoom by com.akira.island.core.IslandBus.roomFocused.collectAsState()
            val ctx = androidx.compose.ui.platform.LocalContext.current
            // Outside the room (you left to another app) the button brings you back instead of closing it.
            if (inRoom) Chip(tr("Выйти", "Exit"), false) { com.akira.island.ui.RoomActivity.close() }
            else Chip(tr("Вернуться", "Return"), true) { com.akira.island.ui.RoomActivity.open(ctx) }
        }
        if (custom) CustomLayout(s) { custom = false } else {
        Label(tr("Макет", "Layout"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(tr("Слева", "Split"), tr("Справа", "Split right"), tr("Фокус", "Focus"), tr("Только текст", "Lyrics only")).forEachIndexed { i, t ->
                Chip(t, s.roomLayout == i) { set { copy(roomLayout = i) } }
            }
            Chip(tr("Свой макет", "Custom layout"), s.roomLayout == 4) {
                // Start from what is on screen now, then let the pieces be adjusted.
                val cur = s.roomSpec()
                set { copy(roomLayout = 4, roomPanelRight = cur.panelRight, roomPanelWidth = cur.panelWidth.coerceAtLeast(28),
                    roomShowArt = cur.art || cur.panelWidth == 0, roomShowInfo = true, roomShowControls = true, roomShowSeek = true, roomArtSize = cur.artSize) }
                custom = true
            }
        }
        Label(tr("Подсветка слов", "Word highlight"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(tr("Заливка", "Sweep"), tr("Свечение", "Glow"), tr("По словам", "Word focus")).forEachIndexed { i, t ->
                Chip(t, s.roomHighlight == i) { set { copy(roomHighlight = i) } }
            }
        }
        Label(tr("Фон", "Background"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(tr("Цвет", "Colour"), tr("Градиент", "Gradient"), tr("Из обложки", "Artwork colours"), tr("Обложка", "Artwork"), tr("Свет", "Ambient light")).forEachIndexed { i, t ->
                Chip(t, s.roomMode == i) { set { copy(roomMode = i) } }
            }
        }
        when (s.roomMode) {
            0 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ROOM_SOLIDS.forEach { c -> Swatch(Brush.linearGradient(listOf(Color(c), Color(c))), s.roomBg == c) { set { copy(roomBg = c) } } }
            }
            1 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ROOM_PRESETS.forEachIndexed { i, (a, b) ->
                    Swatch(Brush.linearGradient(listOf(Color(a), Color(b))), s.roomPreset == i) { set { copy(roomPreset = i) } }
                }
            }
            else -> Unit
        }
        Label(tr("Размер текста", "Lyrics size"))
        Stepper("${s.roomTextScale}%", { set { copy(roomTextScale = (roomTextScale - 10).coerceIn(60, 200)) } }, { set { copy(roomTextScale = (roomTextScale + 10).coerceIn(60, 200)) } })
        Label(tr("Выравнивание", "Alignment"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(tr("Слева", "Left"), s.roomAlign == 0) { set { copy(roomAlign = 0) } }
            Chip(tr("По центру", "Centre"), s.roomAlign == 1) { set { copy(roomAlign = 1) } }
        }
        Label(tr("Затемнение остальных строк", "Dim the other lines"))
        Stepper("${s.roomDim}%", { set { copy(roomDim = (roomDim - 8).coerceIn(10, 85)) } }, { set { copy(roomDim = (roomDim + 8).coerceIn(10, 85)) } })
        Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun CustomLayout(s: IslandSettings, done: () -> Unit) {
    fun set(block: IslandSettings.() -> IslandSettings) = SettingsRepo.update(block)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Свой макет", "Custom layout"), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Chip(tr("Готово", "Done"), true, done)
    }
    Label(tr("Панель", "Panel side"))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip(tr("Слева", "Left"), !s.roomPanelRight) { set { copy(roomPanelRight = false) } }
        Chip(tr("Справа", "Right"), s.roomPanelRight) { set { copy(roomPanelRight = true) } }
    }
    Label(tr("Ширина панели", "Panel width"))
    Stepper("${s.roomPanelWidth}%", { set { copy(roomPanelWidth = (roomPanelWidth - 3).coerceIn(24, 56)) } }, { set { copy(roomPanelWidth = (roomPanelWidth + 3).coerceIn(24, 56)) } })
    Label(tr("Размер обложки", "Artwork size"))
    Stepper("${s.roomArtSize}%", { set { copy(roomArtSize = (roomArtSize - 10).coerceIn(40, 100)) } }, { set { copy(roomArtSize = (roomArtSize + 10).coerceIn(40, 100)) } })
    Label(tr("Показывать", "Show"))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        Chip(tr("Обложка", "Artwork"), s.roomShowArt) { set { copy(roomShowArt = !roomShowArt) } }
        Chip(tr("Название", "Info"), s.roomShowInfo) { set { copy(roomShowInfo = !roomShowInfo) } }
        Chip(tr("Кнопки", "Controls"), s.roomShowControls) { set { copy(roomShowControls = !roomShowControls) } }
        Chip(tr("Полоса", "Seekbar"), s.roomShowSeek) { set { copy(roomShowSeek = !roomShowSeek) } }
    }
}

@Composable
private fun Label(text: String) = Text(text, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (selected) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, maxLines = 1) }
}

@Composable
private fun Swatch(brush: Brush, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(CircleShape).background(brush)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun Stepper(value: String, minus: () -> Unit, plus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Chip("−", false, minus)
        Text(value, color = Color.White, fontSize = 15.sp, modifier = Modifier.width(52.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Chip("+", false, plus)
    }
}
