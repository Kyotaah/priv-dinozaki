package com.kyotaah.drizaki.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.kyotaah.drizaki.R
import com.kyotaah.drizaki.core.IslandBus
import com.kyotaah.drizaki.core.Lang
import com.kyotaah.drizaki.core.Notice
import com.kyotaah.drizaki.core.NoticeStyle
import com.kyotaah.drizaki.core.Tints
import com.kyotaah.drizaki.core.tr
import com.kyotaah.drizaki.core.trf
import com.kyotaah.drizaki.data.SettingsRepo
import com.kyotaah.drizaki.island.Ios
import com.kyotaah.drizaki.island.releaseHighlights
import com.kyotaah.drizaki.service.NotificationParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import com.kyotaah.drizaki.security.copyBoundedTo
import com.kyotaah.drizaki.security.readUtf8Bounded
import com.kyotaah.drizaki.security.openTrustedHttps

/** New version in the private Dynamic Rizaki repository. */
data class Release(
    val version: String,
    val notes: String,
    val apkUrl: String?,
    val pageUrl: String,
    val sizeBytes: Long,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Error(val message: String) : UpdateState
}

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Running(val progress: Float) : DownloadState
    data class Ready(val file: File) : DownloadState
    data class Failed(val message: String) : DownloadState
}

private class MissingPrivateUpdateAccess : Exception()
private class InvalidPrivateUpdateToken : Exception()
private class PrivateRepositoryReadDenied : Exception()
private class NoPublishedPrivateRelease : Exception()
private class GitHubRateLimited : Exception()

/**
 * Checks private GitHub Releases, downloads the matching Dynamic Rizaki APK, verifies its package and
 * signing identity against the installed app, then asks Android's package installer to finish.
 */
object UpdateChecker {
    const val REPO = "Kyotaah/priv-dinozaki"
    private const val CHECK_EVERY_MS = 3 * 60 * 60 * 1000L

    val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val download = MutableStateFlow<DownloadState>(DownloadState.Idle)

    /** The release which has already been announced, avoiding repeated island banners. */
    private var announced: String? = null
    private var installation: Job? = null

    fun currentVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "0"

    fun hasPrivateAccess(context: Context): Boolean = UpdateTokenStore.hasToken(context)

    fun savePrivateAccess(context: Context, token: String) = UpdateTokenStore.save(context, token)

    fun removePrivateAccess(context: Context) {
        UpdateTokenStore.clear(context)
        state.value = UpdateState.Idle
        download.value = DownloadState.Idle
    }

    /**
     * [force] checks on demand. Background checks are rate-limited and stay quiet when offline
     * or when the configured GitHub token has been removed.
     */
    suspend fun check(context: Context, force: Boolean, announce: Boolean = false) {
        val s = SettingsRepo.current
        val now = System.currentTimeMillis()
        if (!force && (!s.autoUpdateCheck || now - s.lastUpdateCheck < CHECK_EVERY_MS)) return
        if (state.value is UpdateState.Checking) return
        state.value = UpdateState.Checking
        val result = try {
            Result.success(withContext(Dispatchers.IO) { fetchLatest(context.applicationContext) })
        } catch (cancel: CancellationException) {
            state.value = UpdateState.Idle
            throw cancel
        } catch (error: Exception) {
            Result.failure(error)
        }
        // An unsuccessful request is not cached: retry when connectivity or credentials are fixed.
        if (result.isSuccess) SettingsRepo.update { copy(lastUpdateCheck = now) }
        val release = result.getOrNull()
        state.value = when {
            result.isFailure -> if (force) {
                val message = when (result.exceptionOrNull()) {
                    is MissingPrivateUpdateAccess -> tr(
                        "Подключите доступ к приватному GitHub-репозиторию Dynamic Rizaki.",
                        "Connect private GitHub access for Dynamic Rizaki.",
                    )
                    is InvalidPrivateUpdateToken -> tr(
                        "GitHub отклонил токен. Создайте новый Fine-grained token и подключите его снова.",
                        "GitHub rejected the token. Create a new fine-grained token and connect it again.",
                    )
                    is PrivateRepositoryReadDenied -> tr(
                        "У токена нет доступа к Kyotaah/priv-dinozaki. Выберите этот репозиторий и Contents: Read-only.",
                        "The token cannot read Kyotaah/priv-dinozaki. Select that repository and grant Contents: Read-only.",
                    )
                    is NoPublishedPrivateRelease -> tr(
                        "В Kyotaah/priv-dinozaki пока нет опубликованного релиза. Сначала создайте GitHub Release с Rizaki.apk.",
                        "No release is published in Kyotaah/priv-dinozaki yet. Create a GitHub Release with Rizaki.apk attached.",
                    )
                    is GitHubRateLimited -> tr(
                        "GitHub временно ограничил запросы. Попробуйте проверить обновления позже.",
                        "GitHub temporarily rate-limited this request. Try checking again later.",
                    )
                    else -> tr(
                        "Не удалось связаться с GitHub. Проверьте интернет и повторите проверку.",
                        "Couldn't reach GitHub. Check your internet connection and try again.",
                    )
                }
                UpdateState.Error(message)
            } else UpdateState.Idle
            release == null -> if (force) UpdateState.UpToDate else UpdateState.Idle
            !isNewer(release.version, currentVersion(context)) -> if (force) UpdateState.UpToDate else UpdateState.Idle
            !force && release.version == s.skippedVersion -> UpdateState.Idle
            else -> UpdateState.Available(release)
        }
        val available = (state.value as? UpdateState.Available)?.release
        if (available != null && download.value is DownloadState.Failed) download.value = DownloadState.Idle
        if (announce && available != null && available.version != announced) {
            announced = available.version
            IslandBus.post(
                Notice(
                    title = trf("Доступна версия {0}", "Version {0} is available", available.version),
                    icon = Ios.load(context, R.drawable.ios_download),
                    tint = Tints.Lavender,
                    caption = releaseHighlights(available.notes) ?: tr("Доступно обновление Dynamic Rizaki", "A Dynamic Rizaki update is available"),
                    style = NoticeStyle.UPDATE,
                    appIcon = NotificationParser.icon(context, context.packageName),
                    update = available,
                    openPkg = context.packageName,
                    extraMs = 3_500,
                ),
            )
        }
    }

    /** A preview-only update used by the in-app test screen. */
    const val DEMO_APK = "demo://update"

    fun updatedNotice(context: Context, version: String) = Notice(
        title = trf("Обновлено до {0}", "Updated to {0}", version),
        icon = Ios.load(context, R.drawable.ios_check),
        tint = Tints.Green,
        caption = tr("Всё готово, настройки сохранены", "All set, your settings are kept"),
        style = NoticeStyle.UPDATE,
        appIcon = NotificationParser.icon(context, context.packageName),
        openPkg = context.packageName,
        extraMs = 2_000,
    )

    fun showDemo(context: Context) {
        download.value = DownloadState.Idle
        IslandBus.post(
            Notice(
                title = tr("Доступна версия 1.7", "Version 1.7 is available"),
                icon = Ios.load(context, R.drawable.ios_download),
                tint = Tints.Lavender,
                caption = tr("Пример: так придёт новая версия", "Example: a new version arrives"),
                style = NoticeStyle.UPDATE,
                appIcon = NotificationParser.icon(context, context.packageName),
                update = Release("1.7", "", DEMO_APK, "", 0L),
                openPkg = context.packageName,
                extraMs = 3_500,
            ),
        )
    }

    private fun apkName(version: String) =
        "Rizaki-${version.filter { it.isLetterOrDigit() || it == '.' || it == '-' }}.apk"

    fun readyFile(release: Release, state: DownloadState): File? =
        (state as? DownloadState.Ready)?.file?.takeIf { it.name == apkName(release.version) && it.exists() }

    fun skip(version: String) {
        SettingsRepo.update { copy(skippedVersion = version) }
        state.value = UpdateState.Idle
        download.value = DownloadState.Idle
    }

    /** Downloads into app-private cache and opens Android's confirmed install flow. */
    suspend fun downloadAndInstall(context: Context, release: Release) {
        val url = release.apkUrl
        if (url == DEMO_APK) {
            if (download.value is DownloadState.Running) return
            for (p in 0..100 step 5) {
                download.value = DownloadState.Running(p / 100f)
                delay(70)
            }
            download.value = DownloadState.Idle
            IslandBus.notice.value = null
            delay(350)
            IslandBus.post(updatedNotice(context, release.version))
            return
        }
        if (url == null) {
            download.value = DownloadState.Failed(tr("В релизе нет Rizaki.apk.", "The release has no Rizaki.apk asset."))
            return
        }
        val token = UpdateTokenStore.get(context)
        if (token == null) {
            download.value = DownloadState.Failed(tr("Сначала подключите приватный GitHub-доступ.",
                "Connect private GitHub access first."))
            return
        }
        if (download.value is DownloadState.Running) return
        download.value = DownloadState.Running(0f)
        val result = try {
            val downloaded = withContext(Dispatchers.IO) {
                require(UpdateDownloadPolicy.isReleaseAssetUrl(url))
                require(release.sizeBytes in 1..UpdateDownloadPolicy.MAX_APK_BYTES)
                val job = currentCoroutineContext()
                val dir = File(context.cacheDir, "update").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val file = File(dir, apkName(release.version))
                val partial = File(dir, file.name + ".part")
                val conn = openTrustedHttps(
                    url, 15_000, 30_000,
                    mapOf(
                        "User-Agent" to "Rizaki-Android",
                        "Accept" to "application/octet-stream",
                        "Authorization" to "Bearer $token",
                    ),
                    UpdateDownloadPolicy::isDownloadHop,
                )
                try {
                    if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.sizeBytes
                    require(total in 1..UpdateDownloadPolicy.MAX_APK_BYTES)
                    if (release.sizeBytes > 0 && total > 0) require(total == release.sizeBytes)
                    conn.inputStream.use { input ->
                        partial.outputStream().use { out ->
                            var lastShown = -1
                            input.copyBoundedTo(out, UpdateDownloadPolicy.MAX_APK_BYTES, total) { done ->
                                job.ensureActive()
                                if (total > 0) {
                                    val percent = (done * 100 / total).toInt()
                                    if (percent != lastShown) {
                                        lastShown = percent
                                        download.value = DownloadState.Running(percent / 100f)
                                    }
                                }
                            }
                        }
                    }
                    job.ensureActive()
                    check(trustedUpdate(context, partial, release.version))
                    check(partial.renameTo(file))
                    file
                } finally {
                    conn.disconnect()
                    partial.delete()
                }
            }
            Result.success(downloaded)
        } catch (cancel: CancellationException) {
            download.value = DownloadState.Idle
            throw cancel
        } catch (error: Exception) {
            Result.failure(error)
        }
        val file = result.getOrNull()
        if (file == null) {
            download.value = DownloadState.Failed(tr("Не удалось скачать или проверить Dynamic Rizaki. Проверьте доступ и попробуйте ещё раз.",
                "Couldn't download or verify Dynamic Rizaki. Check access and try again."))
            return
        }
        download.value = DownloadState.Ready(file)
        install(context, file, release)
    }

    /** Android owns the final install confirmation. */
    fun install(context: Context, file: File, release: Release) {
        if (installation?.isActive == true) return
        installation = IslandBus.scope.launch {
            try {
                val verified = withContext(Dispatchers.IO) {
                    file.canonicalFile.parentFile == File(context.cacheDir, "update").canonicalFile &&
                        readyFile(release, DownloadState.Ready(file)) != null &&
                        trustedUpdate(context, file, release.version)
                }
                check(verified)
                if (!context.packageManager.canRequestPackageInstalls()) {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                    return@launch
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                context.startActivity(
                    Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                download.value = DownloadState.Failed(tr("Не удалось открыть установку", "Couldn't open the installer"))
            }
        }
    }

    private fun fetchLatest(context: Context): Release? {
        val token = UpdateTokenStore.get(context) ?: throw MissingPrivateUpdateAccess()

        // First verify that this token can actually read this private repository's contents.
        // GitHub may return 404 for private resources when the repository or permission is missing.
        val accessProbe = openTrustedHttps(
            "https://api.github.com/repos/$REPO",
            10_000, 15_000,
            mapOf(
                "Accept" to "application/vnd.github+json",
                "User-Agent" to "Rizaki-Android",
                "Authorization" to "Bearer $token",
            ),
        )
        try {
            when (accessProbe.responseCode) {
                in 200..299 -> Unit
                401 -> throw InvalidPrivateUpdateToken()
                403 -> {
                    if (accessProbe.getHeaderField("X-RateLimit-Remaining") == "0") {
                        throw GitHubRateLimited()
                    }
                    throw PrivateRepositoryReadDenied()
                }
                404 -> throw PrivateRepositoryReadDenied()
                else -> error("GitHub repository access check failed: HTTP ${accessProbe.responseCode}")
            }
        } finally {
            accessProbe.disconnect()
        }

        val conn = openTrustedHttps(
            "https://api.github.com/repos/$REPO/releases/latest",
            10_000, 15_000,
            mapOf(
                "Accept" to "application/vnd.github+json",
                "User-Agent" to "Rizaki-Android",
                "Authorization" to "Bearer $token",
            ),
        )
        try {
            when (conn.responseCode) {
                in 200..299 -> return parseRelease(conn.inputStream.use { it.readUtf8Bounded(1_000_000) })
                401 -> throw InvalidPrivateUpdateToken()
                403 -> {
                    if (conn.getHeaderField("X-RateLimit-Remaining") == "0") {
                        throw GitHubRateLimited()
                    }
                    throw PrivateRepositoryReadDenied()
                }
                404 -> throw NoPublishedPrivateRelease()
                else -> error("GitHub release check failed: HTTP ${conn.responseCode}")
            }
        } finally {
            conn.disconnect()
        }
    }

    /** Parses a private GitHub Releases response and selects only the Dynamic Rizaki APK asset. */
    internal fun parseRelease(json: String): Release? {
        val o = Json.parseToJsonElement(json).jsonObject
        val tag = o["tag_name"]?.jsonPrimitive?.contentOrNull ?: return null
        val apk: JsonObject? = o["assets"]?.jsonArray?.map { it.jsonObject }?.firstOrNull { a ->
            val name = a["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val size = a["size"]?.jsonPrimitive?.longOrNull ?: 0L
            val id = a["id"]?.jsonPrimitive?.longOrNull ?: 0L
            name.equals("Rizaki.apk", ignoreCase = true) &&
                id > 0L && size in 1..UpdateDownloadPolicy.MAX_APK_BYTES
        }
        val assetId = apk?.get("id")?.jsonPrimitive?.longOrNull
        return Release(
            version = tag.removePrefix("v").removePrefix("V"),
            notes = o["body"]?.jsonPrimitive?.contentOrNull.orEmpty().trim(),
            apkUrl = assetId?.let { "https://api.github.com/repos/$REPO/releases/assets/$it" },
            pageUrl = o["html_url"]?.jsonPrimitive?.contentOrNull ?: "https://github.com/$REPO/releases",
            sizeBytes = apk?.get("size")?.jsonPrimitive?.longOrNull ?: 0L,
        )
    }

    /** Compares regular versions and Dynamic Rizaki's numeric suffix (for example .dinozaki.4). */
    internal fun isNewer(remote: String, local: String): Boolean {
        data class Parsed(val base: List<Int>, val revision: Int, val prerelease: Boolean)
        fun parse(value: String): Parsed {
            val raw = value.removePrefix("v").removePrefix("V")
            val baseText = raw.substringBefore('-')
            val base = baseText.split('.').map { it.toIntOrNull() ?: 0 }
            val revision = Regex("dinozaki[.-](\\d+)", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val suffix = raw.substringAfter('-', "")
            val prerelease = suffix.isNotEmpty() && revision == 0
            return Parsed(base, revision, prerelease)
        }
        val r = parse(remote)
        val l = parse(local)
        for (i in 0 until maxOf(r.base.size, l.base.size)) {
            val a = r.base.getOrElse(i) { 0 }
            val b = l.base.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        if (r.prerelease != l.prerelease) return !r.prerelease
        return r.revision > l.revision
    }
}

/** Selects the release-note section written in the app's language. */
fun localNotes(markdown: String): List<String> {
    val all = markdown.lines()
    val start = all.indexOfFirst { it.startsWith("## ") && (if (Lang.en) "English" in it else "Русский" in it) }
    if (start < 0) return all
    val rest = all.drop(start + 1)
    val end = rest.indexOfFirst { it.startsWith("## ") && ("English" in it || "Русский" in it) }
    return if (end < 0) rest else rest.take(end)
}
