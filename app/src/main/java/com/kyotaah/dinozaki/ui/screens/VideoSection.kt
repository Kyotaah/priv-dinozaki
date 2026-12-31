package com.kyotaah.dinozaki.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyotaah.dinozaki.core.VideoPlayer
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.ui.Group
import com.kyotaah.dinozaki.ui.GroupItem
import com.kyotaah.dinozaki.ui.GroupToggle
import com.kyotaah.dinozaki.ui.Page
import com.kyotaah.dinozaki.ui.Pos
import com.kyotaah.dinozaki.ui.SectionHeader
import com.kyotaah.dinozaki.ui.Tile
import org.json.JSONArray
import org.json.JSONObject

private data class CustomSource(val name: String, val url: String)

private fun loadSources(context: Context): List<CustomSource> = runCatching {
    val raw = context.getSharedPreferences("video_sources", Context.MODE_PRIVATE).getString("list", "[]") ?: "[]"
    val array = JSONArray(raw)
    List(array.length()) { i -> array.getJSONObject(i).let { CustomSource(it.getString("n"), it.getString("u")) } }
}.getOrDefault(emptyList())

private fun saveSources(context: Context, list: List<CustomSource>) {
    val array = JSONArray()
    list.forEach { array.put(JSONObject().put("n", it.name).put("u", it.url)) }
    context.getSharedPreferences("video_sources", Context.MODE_PRIVATE).edit().putString("list", array.toString()).apply()
}

private fun displayName(context: Context, uri: Uri): String =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "Video"

private fun posOf(index: Int, count: Int) = when {
    count == 1 -> Pos.Single
    index == 0 -> Pos.First
    index == count - 1 -> Pos.Last
    else -> Pos.Middle
}

private val mediaExtensions = listOf(".mp4", ".m4v", ".webm", ".mkv", ".mov", ".m3u8", ".mpd", ".mp3")

/** A saved source: direct media plays in the player, YouTube in its embed, anything else as a page. */
private fun openSource(context: Context, source: CustomSource) {
    val url = source.url
    val path = url.substringBefore('?').lowercase()
    when {
        mediaExtensions.any { path.endsWith(it) } -> VideoPlayer.open(context, Uri.parse(url), source.name)
        Uri.parse(url).host?.contains("youtu") == true -> VideoPlayer.openLink(context, url)
        else -> VideoPlayer.openWeb(context, url)
    }
}

@Composable
fun VideoScreen(onBack: () -> Unit) {
    Page(tr("Видео", "Video"), onBack) { VideoSection() }
}

/** Start a video from a file, a link or a saved source; it opens inside the expanded island card. */
@Composable
internal fun VideoSection() {
    val context = LocalContext.current
    val current by VideoPlayer.state.collectAsState()
    val landscape by VideoPlayer.fullscreenLandscape.collectAsState()
    LaunchedEffect(Unit) { VideoPlayer.loadFullscreenMode(context) }
    var url by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            VideoPlayer.open(context, uri, displayName(context, uri))
        }
    }

    SectionHeader(tr("Воспроизведение", "Play"))
    Group {
        GroupItem(Pos.First, Icons.Rounded.VideoLibrary, tr("Видео из файла", "Play a video file"),
            tr("Откроется в раскрытом острове", "Opens inside the expanded island"),
            color = Tile.Purple, onClick = { picker.launch(arrayOf("video/*")) })
        current?.let { v ->
            GroupItem(Pos.Middle, Icons.Rounded.Close, tr("Закрыть видео", "Close video"), v.title,
                color = Tile.Red, onClick = { VideoPlayer.close() })
        }
        GroupToggle(Pos.Last, Icons.Rounded.ScreenRotation, tr("Полный экран боком", "Sideways fullscreen"),
            tr("Включено: полный экран на весь экран. Выключено: видео сайта остаётся в карточке",
                "On: fullscreen fills the screen sideways. Off: a site's fullscreen stays inside the card"),
            landscape, color = Tile.Teal) { VideoPlayer.setFullscreenLandscape(context, it) }
    }

    SectionHeader(tr("Открыть ссылку", "Open a link"))
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = url, onValueChange = { url = it }, singleLine = true,
            label = { Text(tr("Ссылка (https)", "Link (https)")) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = url.trim().startsWith("https://"), onClick = { VideoPlayer.openLink(context, url.trim()) }) {
                Text(tr("Играть", "Play"))
            }
            Button(enabled = url.trim().startsWith("https://"), onClick = { VideoPlayer.openWeb(context, url.trim()) }) {
                Text(tr("Как веб-страницу", "As a web page"))
            }
        }
    }

    // Sources: official free ones first, then the user's own.
    val custom = remember { mutableStateListOf<CustomSource>().also { it.addAll(loadSources(context)) } }
    val official = listOf(
        CustomSource("Tubi · Anime", "https://tubitv.com/category/anime"),
        CustomSource("YouTube · Ani-One Asia", "https://m.youtube.com/results?search_query=ani-one+asia+full+episode"),
        CustomSource("YouTube · Muse Asia", "https://m.youtube.com/results?search_query=muse+asia+full+episode"),
        CustomSource("Pluto TV", "https://pluto.tv/"),
    )
    SectionHeader(tr("Источники", "Sources"))
    Group {
        official.forEachIndexed { i, source ->
            GroupItem(posOf(i, official.size), Icons.Rounded.Language, source.name, tr("Официальный бесплатный источник", "Official free source"),
                color = Tile.Pink, onClick = { openSource(context, source) })
        }
    }
    if (custom.isNotEmpty()) {
        SectionHeader(tr("Мои источники", "My sources"))
        Group {
            custom.forEachIndexed { i, source ->
                GroupItem(posOf(i, custom.size), Icons.Rounded.Link, source.name, source.url,
                    color = Tile.Teal, onClick = { openSource(context, source) },
                    trailing = {
                        IconButton(onClick = { custom.remove(source); saveSources(context, custom) }) {
                            Icon(Icons.Rounded.Delete, tr("Удалить", "Remove"))
                        }
                    })
            }
        }
    }
    var newName by rememberSaveable { mutableStateOf("") }
    var newUrl by rememberSaveable { mutableStateOf("") }
    SectionHeader(tr("Добавить свой источник", "Add your own source"))
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true,
            label = { Text(tr("Название", "Name")) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = newUrl, onValueChange = { newUrl = it }, singleLine = true,
            label = { Text(tr("Ссылка на сайт, поток или видео", "Link to a site, stream or video")) }, modifier = Modifier.fillMaxWidth())
        Button(enabled = newUrl.isNotBlank() && newUrl.contains('.'), onClick = {
            val fixed = newUrl.trim().let { if (it.startsWith("http")) it else "https://$it" }
            val name = newName.trim().ifBlank { Uri.parse(fixed).host ?: fixed }
            custom.add(CustomSource(name, fixed))
            saveSources(context, custom)
            newName = ""; newUrl = ""
        }) {
            Icon(Icons.Rounded.Add, null)
            Text(tr("Добавить", "Add"), modifier = Modifier.padding(start = 6.dp), fontSize = 14.sp)
        }
    }

    SectionHeader(tr("Бесплатные фильмы", "Free films"))
    ArchiveSearch()
    CommonsSearch()
}
