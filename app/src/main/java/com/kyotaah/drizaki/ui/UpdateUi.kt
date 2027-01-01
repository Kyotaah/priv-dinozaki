package com.kyotaah.drizaki.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.res.painterResource
import com.kyotaah.drizaki.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyotaah.drizaki.core.IslandBus
import com.kyotaah.drizaki.core.Lang
import com.kyotaah.drizaki.core.tr
import com.kyotaah.drizaki.core.trf
import com.kyotaah.drizaki.data.SettingsRepo
import com.kyotaah.drizaki.update.DownloadState
import com.kyotaah.drizaki.update.UpdateChecker
import com.kyotaah.drizaki.update.UpdateState
import com.kyotaah.drizaki.update.localNotes
import kotlinx.coroutines.launch

/**
 * Карточка «Доступна версия X». Кнопка «Обновить» скачивает APK и открывает установку,
 * «Позже» прячет напоминание об этой версии. «Что нового» показывает список изменений из релиза.
 */
/**
 * Connects this install to its own private GitHub repository. The fine-grained read token is
 * encrypted locally using Android Keystore; it is never copied into logs or sent to this chat.
 */
@Composable
fun PrivateUpdateAccessSection() {
    val context = LocalContext.current
    var connected by remember { mutableStateOf(UpdateChecker.hasPrivateAccess(context)) }
    var showDialog by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }
    var saveError by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Ui.Card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(tr("Приватные обновления Dynamic Rizaki", "Private Dynamic Rizaki updates"),
            color = Ui.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(
            if (connected)
                tr("GitHub-доступ сохранён на этом устройстве.", "GitHub access is saved on this device.")
            else
                tr("Подключите доступ только для чтения, чтобы приложение могло проверять приватные релизы.",
                    "Connect read-only access so the app can check private releases."),
            color = Ui.Sub, style = MaterialTheme.typography.bodySmall,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledPill(
                if (connected) tr("Изменить доступ", "Change access")
                else tr("Подключить GitHub", "Connect GitHub"),
            ) {
                token = ""
                saveError = null
                showDialog = true
            }
            if (connected) {
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    UpdateChecker.removePrivateAccess(context)
                    connected = false
                }) { Text(tr("Удалить", "Remove"), color = Ui.Sub) }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false; token = "" },
            containerColor = Ui.Card,
            titleContentColor = Ui.Text,
            title = { Text(tr("Подключить приватный GitHub", "Connect private GitHub")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        tr(
                            "Создайте Fine-grained token только для Kyotaah/priv-dinozaki и разрешите Contents: Read-only. Не выбирайте другие репозитории и не отправляйте токен никому.",
                            "Create a fine-grained token for Kyotaah/priv-dinozaki only and grant Contents: Read-only. Do not select other repositories or share the token.",
                        ),
                        color = Ui.Sub, style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it.take(512); saveError = null },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(tr("GitHub token", "GitHub token")) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    if (saveError != null) {
                        Text(saveError!!, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/personal-access-tokens/new"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }) { Text(tr("Открыть настройки токенов GitHub", "Open GitHub token settings")) }
                    Text(
                        tr(
                            "Токен шифруется Android Keystore и хранится только на этом телефоне. Удаление здесь не отзывает его в GitHub — при необходимости отзовите его там.",
                            "The token is encrypted with Android Keystore and kept on this phone only. Removing it here does not revoke it on GitHub; revoke it there when needed.",
                        ),
                        color = Ui.Sub, style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = token.trim().length >= 20,
                    onClick = {
                        runCatching { UpdateChecker.savePrivateAccess(context, token) }
                            .onSuccess {
                                connected = true
                                showDialog = false
                                token = ""
                                saveError = null
                                IslandBus.scope.launch {
                                    UpdateChecker.check(context.applicationContext, force = true, announce = false)
                                }
                            }
                            .onFailure {
                                saveError = tr("Не удалось сохранить токен на устройстве.", "Couldn't save the token on this device.")
                            }
                    },
                ) { Text(tr("Сохранить", "Save"), color = Ui.Primary) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false; token = "" }) {
                    Text(tr("Отмена", "Cancel"), color = Ui.Sub)
                }
            },
        )
    }
}

@Composable
fun UpdateSection() {
    val context = LocalContext.current
    val state by UpdateChecker.state.collectAsState()
    val download by UpdateChecker.download.collectAsState()
    val release = (state as? UpdateState.Available)?.release ?: return
    var notes by remember(release.version) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Ui.Card).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(18.dp)).background(Ui.Primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SystemUpdate, null, tint = Ui.OnPrimary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(trf("Доступна версия {0}", "Version {0} is available", release.version),
                    color = Ui.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                val size = if (release.sizeBytes > 0) tr(" · %.1f МБ", " · %.1f MB").format(release.sizeBytes / 1_048_576.0) else ""
                Text(trf("Сейчас установлена {0}{1}", "Installed: {0}{1}", UpdateChecker.currentVersion(context), size),
                    color = Ui.Sub, fontSize = 14.sp)
            }
        }
        if (release.notes.isNotBlank()) {
            Row(
                Modifier.padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).clickable { notes = !notes }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(tr("Что нового", "What's new"), color = Ui.Primary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Icon(
                    Icons.Rounded.KeyboardArrowDown, null, tint = Ui.Primary,
                    modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = if (notes) 180f else 0f },
                )
            }
            AnimatedVisibility(notes) {
                ReleaseNotes(release.notes, Modifier.padding(top = 6.dp).heightIn(max = 360.dp).verticalScroll(rememberScrollState()))
            }
        }
        Spacer(Modifier.height(14.dp))
        val d = download
        val ready = UpdateChecker.readyFile(release, d)
        when {
            d is DownloadState.Running -> {
                LinearProgressIndicator(
                    progress = { d.progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    color = Ui.Primary,
                    trackColor = Ui.IconBg,
                )
                Text(trf("Скачиваю… {0}%", "Downloading… {0}%", (d.progress * 100).toInt()),
                    color = Ui.Sub, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            }
            ready != null -> {
                Text(
                    tr("Если установка не открылась, разрешите острову устанавливать приложения и нажмите «Установить» ещё раз.",
                        "If the installer didn't open, allow the island to install apps and tap Install again."),
                    color = Ui.Sub, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 10.dp),
                )
                FilledPill(tr("Установить", "Install")) { UpdateChecker.install(context, ready, release) }
            }
            else -> {
                if (d is DownloadState.Failed) {
                    Text(d.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 10.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Загрузка не обрывается, если уйти с экрана: она идёт в общей области приложения, как из острова
                    FilledPill(tr("Обновить", "Update")) {
                        IslandBus.scope.launch { UpdateChecker.downloadAndInstall(context.applicationContext, release) }
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier.clip(CircleShape).clickable { UpdateChecker.skip(release.version) }.padding(horizontal = 16.dp, vertical = 12.dp),
                    ) { Text(tr("Позже", "Later"), color = Ui.Sub, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
                }
            }
        }
    }
}

@Composable
private fun FilledPill(text: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(Ui.Primary).clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Ui.OnPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

/** Что показать про проверку обновлений: подпись под «Проверить сейчас». */
fun updateStatusText(state: UpdateState, current: String): String = when (state) {
    UpdateState.Checking -> tr("Проверяю…", "Checking…")
    UpdateState.UpToDate -> trf("У вас последняя версия {0}", "You have the latest version {0}", current)
    is UpdateState.Available -> trf("Доступна версия {0}", "Version {0} is available", state.release.version)
    is UpdateState.Error -> state.message
    UpdateState.Idle -> trf("Сейчас установлена версия {0}", "Installed version: {0}", current)
}

/**
 * «Что нового» после обновления: один раз показывает изменения текущей версии (assets/whatsnew.md).
 * После первой установки молчит, после обновления со старой версии — показывает.
 */
@Composable
fun WhatsNewDialog() {
    val context = LocalContext.current
    val current = remember { UpdateChecker.currentVersion(context) }
    val notes = remember {
        runCatching { context.assets.open(whatsNewFile(context)).bufferedReader().use { it.readText() } }.getOrNull()
    }
    val seen = SettingsRepo.current.lastSeenVersion
    var show by remember {
        mutableStateOf(notes != null && seen != current && (seen.isNotEmpty() || SettingsRepo.hadSavedSettings))
    }
    // Первая установка: ничего не показываем, просто запоминаем версию
    LaunchedEffect(Unit) {
        if (!show && seen != current) SettingsRepo.update { copy(lastSeenVersion = current) }
    }
    if (show && notes != null) {
        NotesDialog {
            SettingsRepo.update { copy(lastSeenVersion = current) }
            show = false
        }
    }
}

/** Изменения текущей версии (assets/whatsnew.md): после обновления и по кнопке «Что нового» в «О приложении». */
@Composable
fun NotesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val current = remember { UpdateChecker.currentVersion(context) }
    val notes = remember {
        runCatching { context.assets.open(whatsNewFile(context)).bufferedReader().use { it.readText() } }.getOrNull()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Ui.Card,
        titleContentColor = Ui.Text,
        title = { Text(trf("Что нового в {0}", "What's new in {0}", current)) },
        text = {
            if (notes != null) {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Image(
                        painterResource(R.drawable.whatsnew_banner),
                        contentDescription = tr("Dynamic Rizaki: остров с музыкой, уведомлениями и индикаторами", "Dynamic Rizaki: the island with music, notifications and privacy dots"),
                        modifier = Modifier.fillMaxWidth().aspectRatio(1000f / 460f),
                    )
                    ReleaseNotes(notes)
                }
            } else {
                Text(tr("Список изменений не найден", "No list of changes found"), color = Ui.Sub, fontSize = 14.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Понятно", "Got it"), color = Ui.Primary) } },
    )
}

/** Список изменений: «### Раздел» — заголовок, «- пункт» — маркер, **жирное** выделяется. */
@Composable
fun ReleaseNotes(markdown: String, modifier: Modifier = Modifier) {
    // В релизе описание на двух языках — показываем часть на языке приложения
    val lines = localNotes(markdown)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { raw ->
            val line = raw.trimEnd()
            when {
                line.isBlank() || line.startsWith("## ") || line.startsWith("# ") || line == "---" ||
                    line.startsWith("**Установка") || line.startsWith("**Install") -> Unit
                line.startsWith("### ") -> Text(
                    line.removePrefix("### "), color = Ui.Primary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp),
                )
                line.startsWith("- ") || line.startsWith("* ") -> Row {
                    Text("•", color = Ui.Sub, fontSize = 14.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(inline(line.drop(2)), color = Ui.Sub, style = MaterialTheme.typography.bodyMedium)
                }
                else -> Text(inline(line), color = Ui.Sub, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private val link = Regex("""\[([^\]]+)]\([^)]+\)""")

@Composable
private fun inline(text: String): AnnotatedString {
    val emphasis = Ui.Text
    val clean = link.replace(text.replace("`", ""), "$1")
    return buildAnnotatedString {
        clean.split("**").forEachIndexed { i, part ->
            if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = emphasis)) { append(part) } else append(part)
        }
    }
}

/** «Что нового» внутри приложения на его языке: свой файл языка, если он есть, иначе английский. */
private fun whatsNewFile(context: android.content.Context): String {
    val c = Lang.code
    if (c == "ru") return "whatsnew.md"
    val own = "whatsnew.$c.md"
    val has = c != "en" && runCatching { context.assets.list("")?.contains(own) == true }.getOrDefault(false)
    return if (has) own else "whatsnew.en.md"
}
