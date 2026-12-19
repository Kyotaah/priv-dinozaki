package com.akira.island.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.akira.island.core.VideoPlayer
import com.akira.island.core.tr
import com.akira.island.ui.Group
import com.akira.island.ui.GroupItem
import com.akira.island.ui.Pos
import com.akira.island.ui.Tile

private fun displayName(context: android.content.Context, uri: Uri): String =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "Video"

/** Start a video from a file or a link; it opens inside the expanded island card. */
@Composable
internal fun VideoSection() {
    val context = LocalContext.current
    val current by VideoPlayer.state.collectAsState()
    var url by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            VideoPlayer.open(context, uri, displayName(context, uri))
        }
    }
    Group {
        GroupItem(if (current != null) Pos.First else Pos.Single, Icons.Rounded.VideoLibrary,
            tr("Видео из файла", "Play a video file"),
            tr("Откроется в раскрытом острове", "Opens inside the expanded island"),
            color = Tile.Purple, onClick = { picker.launch(arrayOf("video/*")) })
        current?.let { v ->
            GroupItem(Pos.Last, Icons.Rounded.Close, tr("Закрыть видео", "Close video"), v.title,
                color = Tile.Red, onClick = { VideoPlayer.close() })
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = url, onValueChange = { url = it }, singleLine = true,
            label = { Text(tr("Ссылка на видео (https)", "Video link (https)")) },
            modifier = Modifier.weight(1f),
        )
        Button(
            enabled = url.trim().startsWith("https://"),
            onClick = {
                val uri = Uri.parse(url.trim())
                VideoPlayer.open(context, uri, uri.lastPathSegment ?: uri.host ?: "Video")
            },
        ) { Text(tr("Играть", "Play")) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
        Button(
            enabled = url.trim().startsWith("https://"),
            onClick = { VideoPlayer.openWeb(context, url.trim()) },
        ) { Text(tr("Открыть как веб-страницу", "Open as a web page")) }
    }
    ArchiveSearch()
}
