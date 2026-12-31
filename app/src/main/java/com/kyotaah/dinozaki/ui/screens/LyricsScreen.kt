package com.kyotaah.dinozaki.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.data.LyricsStyle
import com.kyotaah.dinozaki.data.ScreenLyricStyle
import com.kyotaah.dinozaki.data.SettingsRepo
import com.kyotaah.dinozaki.ui.ChoiceDialog
import com.kyotaah.dinozaki.ui.GroupItem
import com.kyotaah.dinozaki.ui.Group
import com.kyotaah.dinozaki.ui.GroupSlider
import com.kyotaah.dinozaki.ui.GroupToggle
import com.kyotaah.dinozaki.ui.Page
import com.kyotaah.dinozaki.ui.Pos
import com.kyotaah.dinozaki.ui.Tile

private fun offsetLabel(ms: Int) = if (ms > 0) "+$ms ms" else "$ms ms"

@Composable
fun LyricsScreen(onBack: () -> Unit) {
    val s by SettingsRepo.state.collectAsState()
    var pickStyle by remember { mutableStateOf(false) }
    var pickScreen by remember { mutableStateOf(false) }
    Page(tr("Текст песен", "Lyrics"), onBack) {
        Group {
            GroupToggle(if (s.lyricsEnabled) Pos.First else Pos.Single, Icons.Rounded.LibraryMusic, tr("Текст песен", "Lyrics"),
                tr("Строка песни в раскрытом плеере заливается белым по мере пения", "The current line in the expanded player fills with white as it's sung"),
                s.lyricsEnabled, color = Tile.Pink) { v -> SettingsRepo.update { copy(lyricsEnabled = v) } }
            if (s.lyricsEnabled) GroupItem(Pos.Middle, Icons.Rounded.LibraryMusic,
                tr("Стиль текста", "Lyrics style"), s.lyricsStyle.title, color = Tile.Pink,
                onClick = { pickStyle = true }) { Arrow() }
            if (s.lyricsEnabled && s.lyricsStyle.usesSweep) GroupToggle(Pos.Middle, Icons.Rounded.LibraryMusic,
                tr("Прокрутка длинных строк", "Scroll long lines"),
                tr("Длинные строки караоке идут в одну строку", "Keep long karaoke lyrics on one scrolling line"),
                s.lyricsScroll, color = Tile.Pink) { value -> SettingsRepo.update { copy(lyricsScroll = value) } }
            if (s.lyricsEnabled) GroupSlider(Pos.Middle, Icons.Rounded.LibraryMusic,
                tr("Сдвиг текста", "Lyrics timing"), (s.lyricsOffsetMs / 50).toFloat(), -20f..20f,
                offsetLabel(s.lyricsOffsetMs), steps = 39, color = Tile.Pink, reserveLabel = "+1000 ms",
            ) { v -> SettingsRepo.update { copy(lyricsOffsetMs = Math.round(v) * 50) } }
            if (s.lyricsEnabled) GroupToggle(if (s.lyricsConstellation) Pos.Middle else Pos.Last, Icons.Rounded.LibraryMusic,
                tr("Созвездия из слов", "Constellation lyrics"),
                tr("Каждое слово вылетает из острова звездой и складывается в созвездие на экране", "Each sung word flies out of the island as a star and joins a constellation on screen"),
                s.lyricsConstellation, color = Tile.Pink) { v -> SettingsRepo.update { copy(lyricsConstellation = v) } }
            if (s.lyricsEnabled && s.lyricsConstellation) GroupItem(Pos.Middle, Icons.Rounded.LibraryMusic,
                tr("Стиль на экране", "On-screen style"), s.screenLyricStyle.title, color = Tile.Pink,
                onClick = { pickScreen = true }) { Arrow() }
            if (s.lyricsEnabled && s.lyricsConstellation) GroupSlider(Pos.Last, Icons.Rounded.LibraryMusic,
                tr("Яркость созвездий", "Constellation strength"), (s.constellationStrength / 10).toFloat(), 1f..10f,
                "${s.constellationStrength}%", steps = 8, color = Tile.Pink, reserveLabel = "100%",
            ) { v -> SettingsRepo.update { copy(constellationStrength = Math.round(v) * 10) } }
        }
        SettingsHint(
            tr(
                "Текст ищется на LRCLIB, затем на NetEase. Для поиска отправляются название, исполнитель, альбом и длительность трека. Караоке использует только настоящие метки времени; обычный текст можно читать и прокручивать без автоматического перелистывания. Во время инструментального вступления строка не подсвечивается. Нужен плеер с системной медиасессией и доступ к уведомлениям.",
                "Lyrics are searched on LRCLIB, then NetEase. The title, artist, album and track length are sent for the search. Karaoke uses real timestamps only; plain lyrics can be read and scrolled without automatic progression. No line is highlighted during an instrumental intro. A player with a system media session and notification access is required.",
            ),
        )
    }
    if (pickScreen) ChoiceDialog(tr("Стиль на экране", "On-screen style"), ScreenLyricStyle.entries, s.screenLyricStyle, { it.title },
        { value -> SettingsRepo.update { copy(screenLyricStyle = value) } }) { pickScreen = false }
    if (pickStyle) ChoiceDialog(tr("Стиль текста", "Lyrics style"), LyricsStyle.entries, s.lyricsStyle, { it.title },
        { value -> SettingsRepo.update { copy(lyricsStyle = value) } }) { pickStyle = false }
}
