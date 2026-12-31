package com.kyotaah.dinozaki.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyotaah.dinozaki.core.VideoPlayer
import com.kyotaah.dinozaki.core.tr
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private data class ArchiveItem(val id: String, val title: String, val year: String)

private fun httpGet(url: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 15_000
    connection.setRequestProperty("User-Agent", "IslandVideo/1.0")
    return connection.inputStream.bufferedReader().use { it.readText() }
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

private val adultWords = Regex(
    "\\b(adult|erotic\\w*|porn\\w*|xxx|nsfw|sex\\w*|nude|nudity|naked|hentai|fetish|strip\\w*|playboy|18\\+)\\b",
    RegexOption.IGNORE_CASE,
)

private fun JSONObject.flat(name: String): String {
    val array = optJSONArray(name)
    return if (array != null) (0 until array.length()).joinToString(" ") { array.optString(it) } else optString(name)
}

private suspend fun archiveSearch(query: String): List<ArchiveItem> = withContext(Dispatchers.IO) {
    // Curated collections only (the open "movies" area takes anyone's uploads); adult tags are filtered here.
    val curated = "feature_films OR classic_tv OR animationandcartoons OR silent_films OR prelinger OR film_noir OR SciFi_Horror OR classic_cartoons"
    val q = enc("($query) AND mediatype:(movies) AND collection:($curated)")
    val url = "https://archive.org/advancedsearch.php?q=$q&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=year" +
        "&fl%5B%5D=subject&fl%5B%5D=collection&sort%5B%5D=downloads+desc&rows=60&page=1&output=json"
    val docs = JSONObject(httpGet(url)).getJSONObject("response").getJSONArray("docs")
    buildList {
        for (i in 0 until docs.length()) {
            val d = docs.getJSONObject(i)
            val title = d.flat("title").ifBlank { d.getString("identifier") }
            if (adultWords.containsMatchIn(title + " " + d.flat("subject") + " " + d.flat("collection"))) continue
            add(ArchiveItem(d.getString("identifier"), title, d.flat("year")))
            if (size >= 24) break
        }
    }
}

/** Direct URL of the best browser-playable file of an item: its standard h.264 derivative, else any mp4/webm. */
private suspend fun archivePlayableUrl(id: String): String? = withContext(Dispatchers.IO) {
    val files = JSONObject(httpGet("https://archive.org/metadata/${enc(id)}")).optJSONArray("files") ?: return@withContext null
    var best: Pair<Int, String>? = null
    for (i in 0 until files.length()) {
        val f = files.getJSONObject(i)
        val name = f.optString("name")
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext !in setOf("mp4", "m4v", "webm")) continue
        val format = f.optString("format").lowercase()
        val score = when {
            format.contains("h.264") -> 3
            ext == "mp4" -> 2
            else -> 1
        }
        if (best == null || score > best.first) best = score to name
    }
    best?.let { "https://archive.org/download/${enc(id)}/" + it.second.split("/").joinToString("/") { part -> enc(part).replace("+", "%20") } }
}

@Composable
private fun RemoteThumb(url: String?) {
    val bitmap by produceState<ImageBitmap?>(null, url) {
        value = if (url == null) null else withContext(Dispatchers.IO) {
            runCatching { URL(url).openStream().use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }
    }
    Box(Modifier.size(72.dp, 54.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x22888888))) {
        bitmap?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
private fun ArchiveThumb(id: String) {
    val bitmap by produceState<ImageBitmap?>(null, id) {
        value = withContext(Dispatchers.IO) {
            runCatching { URL("https://archive.org/services/img/${enc(id)}").openStream().use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }
    }
    Box(Modifier.size(72.dp, 54.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x22888888))) {
        bitmap?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

/** Search the Internet Archive's free films and play one in the card. */
@Composable
internal fun ArchiveSearch() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ArchiveItem>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Spacer(Modifier.height(14.dp))
    Text(tr("Бесплатные фильмы (Internet Archive)", "Free films (Internet Archive)"), fontSize = 14.sp,
        modifier = Modifier.padding(horizontal = 4.dp))
    Text(tr("Подборки Internet Archive: художественные фильмы, мультфильмы, немое кино, старое ТВ. Взрослый контент отфильтрован", "Curated Internet Archive collections: feature films, cartoons, silent film, old TV. Adult content is filtered out"),
        fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true,
            label = { Text(tr("Поиск", "Search")) }, modifier = Modifier.weight(1f))
        Button(enabled = query.isNotBlank() && !busy, onClick = {
            busy = true; status = null
            scope.launch {
                runCatching { archiveSearch(query.trim()) }
                    .onSuccess { results = it; status = if (it.isEmpty()) tr("Ничего не найдено", "Nothing found") else null }
                    .onFailure { status = tr("Не удалось выполнить поиск", "Search failed") + ": " + (it.message ?: it.javaClass.simpleName) }
                busy = false
            }
        }) { Text(tr("Найти", "Search")) }
    }
    status?.let { Text(it, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 4.dp)) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
        for (item in results) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = !busy) {
                    busy = true; status = tr("Открываю…", "Opening…")
                    scope.launch {
                        val url = runCatching { archivePlayableUrl(item.id) }.getOrNull()
                        if (url == null) status = tr("У этого фильма нет файла для просмотра", "This item has no playable file")
                        else { status = null; VideoPlayer.open(context, Uri.parse(url), item.title) }
                        busy = false
                    }
                }.padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                ArchiveThumb(item.id)
                Column(Modifier.weight(1f)) {
                    Text(item.title, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (item.year.isNotBlank()) Text(item.year, fontSize = 12.sp, color = Color.Gray)
                }
            }
        }
    }
}

private data class CommonsItem(val title: String, val url: String, val thumb: String?)

private suspend fun commonsSearch(query: String): List<CommonsItem> = withContext(Dispatchers.IO) {
    val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrlimit=24" +
        "&gsrsearch=${enc("filetype:video $query")}&prop=imageinfo&iiprop=url%7Cmime&iiurlwidth=160&format=json"
    val pages = JSONObject(httpGet(url)).optJSONObject("query")?.optJSONObject("pages") ?: return@withContext emptyList()
    buildList {
        for (key in pages.keys()) {
            val page = pages.getJSONObject(key)
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val mime = info.optString("mime")
            // ExoPlayer plays WebM and MP4; Ogg Theora is skipped.
            if (mime != "video/webm" && mime != "video/mp4") continue
            val title = page.optString("title").removePrefix("File:").substringBeforeLast('.')
            if (adultWords.containsMatchIn(title)) continue
            add(CommonsItem(title, info.getString("url"), info.optString("thumburl").ifBlank { null }))
        }
    }
}

/** Freely licensed videos from Wikimedia Commons: documentaries, animation, educational media. */
@Composable
internal fun CommonsSearch() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<CommonsItem>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Spacer(Modifier.height(14.dp))
    Text(tr("Свободные видео (Wikimedia Commons)", "Free videos (Wikimedia Commons)"), fontSize = 14.sp,
        modifier = Modifier.padding(horizontal = 4.dp))
    Text(tr("Документальные, анимация и обучающие ролики со свободной лицензией", "Freely licensed documentaries, animation and educational clips"),
        fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true,
            label = { Text(tr("Поиск", "Search")) }, modifier = Modifier.weight(1f))
        Button(enabled = query.isNotBlank() && !busy, onClick = {
            busy = true; status = null
            scope.launch {
                runCatching { commonsSearch(query.trim()) }
                    .onSuccess { results = it; status = if (it.isEmpty()) tr("Ничего не найдено", "Nothing found") else null }
                    .onFailure { status = tr("Не удалось выполнить поиск", "Search failed") + ": " + (it.message ?: it.javaClass.simpleName) }
                busy = false
            }
        }) { Text(tr("Найти", "Search")) }
    }
    status?.let { Text(it, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 4.dp)) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
        for (item in results) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .clickable { VideoPlayer.open(context, Uri.parse(item.url), item.title) }.padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                RemoteThumb(item.thumb)
                Text(item.title, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
    }
}
