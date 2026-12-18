package com.akira.island.lyrics

import android.util.Xml
import com.akira.island.core.LyricLine
import com.akira.island.core.LyricWord
import com.akira.island.security.openTrustedHttpsRequest
import com.akira.island.security.readUtf8Bounded
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URI
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

internal data class ExternalLyricsCandidate(
    val provider: String,
    val lines: List<LyricLine>,
    val synced: Boolean,
)

internal object MochyLyricsProviders {
    private const val USER_AGENT = "Dinozaki-Android (https://github.com/Kyotaah/priv-dinozaki)"
    private const val PROVIDER_TIMEOUT_MS = 8_500L
    private val requestGate = Semaphore(5)
    private val retryAfterByHost = ConcurrentHashMap<String, Long>()
    private val videoIdPattern = Regex("^[A-Za-z0-9_-]{11}$")
    internal val providerNames = listOf(
        "YouLyPlus", "Paxsenix", "BetterLyrics", "Unison", "SimpMusic", "LRCLIB", "Kugou",
        "NetEase", "QQMusic", "Deezer", "LrcRed", "YouTubeSubtitle", "YouTubeMusic", "YouTubeCaptions",
    )

    /** Built-in provider set from Mochy 8.4.4. Each source fails independently. */
    suspend fun fetchAll(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
        mediaId: String,
        onCandidate: (ExternalLyricsCandidate) -> Unit = {},
    ): List<ExternalLyricsCandidate> = coroutineScope {
        val tasks = listOf<suspend () -> ExternalLyricsCandidate?>(
            { betterLyrics(title, artist, album, durationMs) },
            { unison(title, artist, album, durationMs, mediaId) },
            { youLyPlus(title, artist, album, durationMs, mediaId) },
            { paxsenix(title, artist, album, durationMs) },
            { simpMusic(title, artist, durationMs, mediaId) },
            { kugou(title, artist, album, durationMs) },
            { qqMusic(title, artist, durationMs) },
            { deezer(title, artist, durationMs) },
            { lrcRed(title, artist, durationMs) },
        ) + if (videoIdPattern.matches(mediaId)) {
            listOf<suspend () -> ExternalLyricsCandidate?>(
                { youtubeMusic(mediaId) },
                { youtubeCaption(mediaId, preferAuto = false) },
                { youtubeCaption(mediaId, preferAuto = true) },
            )
        } else {
            emptyList()
        }

        tasks.map { provider ->
            async(Dispatchers.IO) {
                // Include semaphore wait time in the deadline so a queued provider cannot extend
                // the track-change delay by another full timeout window.
                withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                    requestGate.withPermit {
                        try {
                            provider()?.also(onCandidate)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
            }
        }.awaitAll().filterNotNull()
    }

    private suspend fun betterLyrics(title: String, artist: String, album: String?, durationMs: Long): ExternalLyricsCandidate? {
        if (title.isBlank() || artist.isBlank()) return null
        val params = linkedMapOf("s" to title, "a" to artist)
        if (durationMs > 0L) params["d"] = (durationMs / 1000L).toString()
        if (!album.isNullOrBlank()) params["al"] = album
        val body = get("https://lyrics-api.boidu.dev/getLyrics?" + query(params)) ?: return null
        return fromTtml("BetterLyrics", JSONObject(body).optString("ttml"))
    }

    private suspend fun unison(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
        mediaId: String,
    ): ExternalLyricsCandidate? {
        if (title.isBlank() || artist.isBlank()) return null
        val params = linkedMapOf("song" to title, "artist" to artist)
        if (!album.isNullOrBlank()) params["album"] = album
        if (durationMs > 0L) params["duration"] = (durationMs / 1000L).toString()
        if (videoIdPattern.matches(mediaId)) params["v"] = mediaId
        val body = get("https://unison.betterlyrics.org/lyrics?" + query(params)) ?: return null
        val root = JSONObject(body)
        if (!root.optBoolean("success")) return null
        val data = root.optJSONObject("data") ?: return null
        if (!matchesTrack(title, artist, durationMs, data.optString("song"), data.optString("artist"), 0L)) return null
        return fromRaw("Unison", data.optString("lyrics"))
    }

    private suspend fun youLyPlus(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
        mediaId: String,
    ): ExternalLyricsCandidate? {
        if (title.isBlank()) return null
        val params = linkedMapOf(
            "title" to title,
            "artist" to artist,
            "duration" to (durationMs / 1000L).toString(),
        )
        if (!album.isNullOrBlank()) params["album"] = album
        if (mediaId.isNotBlank()) params["id"] = mediaId
        val servers = listOf("lyricsplus.prjktla.my.id", "lyricsplus.binimum.org")
        for (server in servers) {
            val body = get("https://" + server + "/v2/lyrics/get?" + query(params)) ?: continue
            val root = runCatching { JSONObject(body) }.getOrNull() ?: continue
            val foundTitle = root.optString("trackName").ifBlank { root.optString("title") }
            val foundArtist = root.optString("artistName")
            if (foundTitle.isNotBlank() && !matchesTrack(title, artist, durationMs, foundTitle, foundArtist, 0L)) continue
            fromRaw("YouLyPlus", root.optString("syncedLyrics"))?.let { return it }
            root.optJSONArray("lyrics")?.let { items ->
                fromRaw("YouLyPlus", lyricsPlusItems(items))?.let { return it }
            }
            val plain = root.optString("plainLyrics").ifBlank { root.optString("lyrics") }
            fromRaw("YouLyPlus", plain)?.let { return it }
        }
        return null
    }

    private fun lyricsPlusItems(items: JSONArray): String = buildString {
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val lineTime = item.optLong("time", -1L)
            if (lineTime < 0L) continue
            append(lrcTime(lineTime))
            val syllables = item.optJSONArray("syllabus") ?: item.optJSONArray("syllables")
            if (syllables != null && syllables.length() > 0) {
                // Syllables normally carry their own spaces. If a whole line has none, the entries are
                // bare words, so keep them apart (the same rule as the other providers).
                val texts = (0 until syllables.length()).mapNotNull { syllables.optJSONObject(it)?.optString("text") }
                val needsSpacing = texts.size >= 2 && texts.none { t -> t.any(Char::isWhitespace) }
                var previousEnd: Char? = null
                for (wordIndex in 0 until syllables.length()) {
                    val word = syllables.optJSONObject(wordIndex) ?: continue
                    val text = word.optString("text")
                    if (text.isEmpty()) continue
                    val continues = word.optBoolean("isPartOfWord", false) || word.optBoolean("part", false)
                    if (needsSpacing && !continues && needsLyricSpace(previousEnd, text.first())) append(' ')
                    append(wordTime(word.optLong("time", lineTime)))
                    append(text)
                    previousEnd = text.last()
                }
            } else {
                append(item.optString("text"))
            }
            append('\n')
        }
    }

    private suspend fun paxsenix(title: String, artist: String, album: String?, durationMs: Long): ExternalLyricsCandidate? {
        if (title.isBlank()) return null
        val clean = cleanTitle(title)
        val leadArtist = artist.substringBefore(",").substringBefore("&").trim()
        val queries = listOf(clean + " " + leadArtist, clean, clean + " " + leadArtist + " " + album.orEmpty()).distinct()
        var results = JSONArray()
        for (value in queries) {
            val body = get("https://lyrics.paxsenix.org/apple-music/search?" + query(mapOf("q" to value))) ?: continue
            results = runCatching { JSONArray(body) }.getOrDefault(JSONArray())
            if (results.length() > 0) break
        }
        val matches = (0 until results.length()).mapNotNull { results.optJSONObject(it) }
            .filter { item ->
                val itemTitle = item.optString("trackName").ifBlank { item.optString("songName") }
                matchesTrack(title, artist, durationMs, itemTitle, item.optString("artistName"), item.optLong("duration", 0L))
            }.take(5)
        var plain: ExternalLyricsCandidate? = null
        for (match in matches) {
            val id = match.optString("id")
            if (id.isBlank()) continue
            val body = get("https://lyrics.paxsenix.org/apple-music/lyrics?" + query(mapOf("id" to id))) ?: continue
            val root = runCatching { JSONObject(body) }.getOrNull() ?: continue
            fromTtml("Paxsenix", root.optString("ttmlContent"))?.let { return it }
            fromRaw("Paxsenix", root.optString("elrcMultiPerson"))?.let { return it }
            fromRaw("Paxsenix", root.optString("elrc"))?.let { return it }
            root.optJSONArray("content")?.let { content ->
                fromRaw("Paxsenix", paxsenixContent(content))?.let { return it }
            }
            if (plain == null) plain = fromRaw("Paxsenix", root.optString("plain"))
        }
        return plain
    }

    private fun paxsenixContent(content: JSONArray): String = buildString {
        for (index in 0 until content.length()) {
            val line = content.optJSONObject(index) ?: continue
            val at = line.optLong("timestamp", -1L)
            val fragments = line.optJSONArray("text") ?: continue
            if (at < 0L) continue
            append(lrcTime(at))
            var previousEnd: Char? = null
            for (fragmentIndex in 0 until fragments.length()) {
                val fragment = fragments.optJSONObject(fragmentIndex) ?: continue
                val text = fragment.optString("text")
                if (text.isEmpty()) continue
                // "part" marks a syllable that continues the previous word; otherwise it starts a new word.
                if (!fragment.optBoolean("part", false) && needsLyricSpace(previousEnd, text.first())) append(' ')
                append(wordTime(fragment.optLong("timestamp", at)))
                append(text)
                previousEnd = text.last()
            }
            append('\n')
        }
    }

    private suspend fun simpMusic(title: String, artist: String, durationMs: Long, mediaId: String): ExternalLyricsCandidate? {
        if (!videoIdPattern.matches(mediaId)) return null
        val servers = listOf("https://api-lyrics.simpmusic.org/v1/", "https://musicfy-yt-music-server.onrender.com/v1/")
        for (server in servers) {
            val body = get(server + encode(mediaId)) ?: continue
            val data = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: continue
            val matches = (0 until data.length()).mapNotNull { data.optJSONObject(it) }
                .filter { item ->
                    matchesTrack(
                        title, artist, durationMs, item.optString("songTitle"), item.optString("artistName"),
                        item.optLong("durationSeconds", 0L) * 1000L,
                    )
                }
                .sortedBy { abs(it.optLong("durationSeconds", 0L) * 1000L - durationMs) }
            for (item in matches) {
                fromRaw("SimpMusic", item.optString("richSyncLyrics"))?.let { return it }
                fromRaw("SimpMusic", item.optString("syncedLyrics"))?.let { return it }
                fromRaw("SimpMusic", item.optString("plainLyric"))?.let { return it }
            }
        }
        return null
    }

    private suspend fun kugou(title: String, artist: String, album: String?, durationMs: Long): ExternalLyricsCandidate? {
        if (title.isBlank()) return null
        val params = mapOf(
            "version" to "9108", "plat" to "0", "pagesize" to "8", "showtype" to "0",
            "keyword" to (title + " - " + artist + " " + album.orEmpty()).trim(),
        )
        val body = get("https://mobileservice.kugou.com/api/v3/search/song?" + query(params)) ?: return null
        val songs = JSONObject(body).optJSONObject("data")?.optJSONArray("info") ?: return null
        for (index in 0 until songs.length()) {
            val song = songs.optJSONObject(index) ?: continue
            if (!matchesTrack(
                    title, artist, durationMs, song.optString("songname"), song.optString("singername"),
                    song.optLong("duration", 0L) * 1000L,
                )
            ) continue
            val hash = song.optString("hash")
            if (hash.isBlank()) continue
            val search = get("https://lyrics.kugou.com/search?" + query(mapOf(
                "ver" to "1", "man" to "yes", "client" to "pc", "hash" to hash,
            ))) ?: continue
            val candidates = JSONObject(search).optJSONArray("candidates") ?: continue
            for (candidateIndex in 0 until candidates.length()) {
                val lyric = candidates.optJSONObject(candidateIndex) ?: continue
                val download = get("https://lyrics.kugou.com/download?" + query(mapOf(
                    "fmt" to "lrc", "charset" to "utf8", "client" to "pc", "ver" to "1",
                    "id" to lyric.optString("id"), "accesskey" to lyric.optString("accesskey"),
                ))) ?: continue
                val encoded = JSONObject(download).optString("content")
                val decoded = runCatching { Base64.getDecoder().decode(encoded).toString(Charsets.UTF_8) }.getOrNull() ?: continue
                fromRaw("Kugou", decoded)?.let { if (it.synced) return it }
            }
        }
        return null
    }

    private suspend fun qqMusic(title: String, artist: String, durationMs: Long): ExternalLyricsCandidate? {
        if (title.isBlank()) return null
        val searchRequest = JSONObject().put("req", JSONObject()
            .put("module", "music.search.SearchCgiService")
            .put("method", "DoSearchForQQMusicDesktop")
            .put("param", JSONObject()
                .put("query", title + " " + artist)
                .put("num_per_page", 10).put("page_num", 1).put("search_type", 0)))
        val search = post("https://u.y.qq.com/cgi-bin/musicu.fcg", searchRequest.toString()) ?: return null
        val songs = JSONObject(search).optJSONObject("req")?.optJSONObject("data")
            ?.optJSONObject("body")?.optJSONObject("song")?.optJSONArray("list") ?: return null
        for (index in 0 until songs.length()) {
            val song = songs.optJSONObject(index) ?: continue
            val singers = song.optJSONArray("singer")
            val names = if (singers == null) "" else (0 until singers.length())
                .mapNotNull { singers.optJSONObject(it)?.optString("name") }.joinToString(" ")
            if (!matchesTrack(
                    title, artist, durationMs, song.optString("name"), names, song.optLong("interval", 0L) * 1000L,
                )
            ) continue
            val lyricRequest = JSONObject().put("req", JSONObject()
                .put("module", "music.musichallSong.PlayLyricInfo")
                .put("method", "GetPlayLyricInfo")
                .put("param", JSONObject().put("songMID", song.optString("mid")).put("songID", song.optLong("id"))))
            val lyricBody = post("https://u.y.qq.com/cgi-bin/musicu.fcg", lyricRequest.toString()) ?: continue
            val encoded = JSONObject(lyricBody).optJSONObject("req")?.optJSONObject("data")?.optString("lyric").orEmpty()
            val decoded = runCatching { Base64.getDecoder().decode(encoded).toString(Charsets.UTF_8) }.getOrNull() ?: continue
            fromRaw("QQMusic", decoded)?.let { if (it.synced) return it }
        }
        return null
    }

    private suspend fun deezer(title: String, artist: String, durationMs: Long): ExternalLyricsCandidate? {
        if (title.isBlank()) return null
        val auth = get("https://auth.deezer.com/login/anonymous?jo=p&rto=c") ?: return null
        val token = runCatching { JSONObject(auth).optString("jwt") }.getOrNull().orEmpty()
        if (token.isBlank()) return null
        val searchBody = get("https://api.deezer.com/search?" + query(mapOf("q" to (title + " " + artist), "limit" to "10"))) ?: return null
        val tracks = JSONObject(searchBody).optJSONArray("data") ?: return null
        for (index in 0 until tracks.length()) {
            val track = tracks.optJSONObject(index) ?: continue
            val trackTitle = track.optString("title_short").ifBlank { track.optString("title") }
            val trackArtist = track.optJSONObject("artist")?.optString("name").orEmpty()
            if (!matchesTrack(title, artist, durationMs, trackTitle, trackArtist, track.optLong("duration", 0L) * 1000L)) continue
            val id = track.optLong("id")
            if (id <= 0L) continue
            val gql = """{"query":"query { track(trackId: \"$id\") { lyrics { text synchronizedLines { milliseconds line } synchronizedWordByWordLines { start words { start end word } } } } }"}"""
            val response = post("https://pipe.deezer.com/api", gql, mapOf("Authorization" to ("Bearer " + token))) ?: continue
            val lyrics = runCatching {
                JSONObject(response).optJSONObject("data")?.optJSONObject("track")?.optJSONObject("lyrics")
            }.getOrNull() ?: continue
            val wordLines = lyrics.optJSONArray("synchronizedWordByWordLines")
            if (wordLines != null && wordLines.length() > 0) {
                val lrc = buildString {
                    for (lineIndex in 0 until wordLines.length()) {
                        val line = wordLines.optJSONObject(lineIndex) ?: continue
                        val words = line.optJSONArray("words") ?: continue
                        append(lrcTime(line.optLong("start")))
                        var previousEnd: Char? = null
                        for (wordIndex in 0 until words.length()) {
                            val word = words.optJSONObject(wordIndex) ?: continue
                            val text = word.optString("word")
                            if (text.isEmpty()) continue
                            // Deezer sends bare words; keep them apart.
                            if (needsLyricSpace(previousEnd, text.first())) append(' ')
                            append(wordTime(word.optLong("start")))
                            append(text)
                            previousEnd = text.last()
                        }
                        append('\n')
                    }
                }
                fromRaw("Deezer", lrc)?.let { return it }
            }
            val lineArray = lyrics.optJSONArray("synchronizedLines")
            if (lineArray != null) {
                val lrc = buildString {
                    for (lineIndex in 0 until lineArray.length()) {
                        val line = lineArray.optJSONObject(lineIndex) ?: continue
                        append(lrcTime(line.optLong("milliseconds")))
                        append(line.optString("line")).append('\n')
                    }
                }
                fromRaw("Deezer", lrc)?.let { return it }
            }
            fromRaw("Deezer", lyrics.optString("text"))?.let { return it }
        }
        return null
    }

    private suspend fun lrcRed(title: String, artist: String, durationMs: Long): ExternalLyricsCandidate? {
        if (title.isBlank()) return null
        val body = get("https://lrc.red/search.json?" + query(mapOf("q" to (title + " " + artist)))) ?: return null
        val hits = JSONObject(body).optJSONArray("hits") ?: return null
        for (index in 0 until hits.length()) {
            val hit = hits.optJSONObject(index) ?: continue
            val duration = (hit.optDouble("duration", 0.0) * 1000.0).toLong()
            if (!matchesTrack(title, artist, durationMs, hit.optString("title"), hit.optString("artist"), duration)) continue
            val isrc = hit.optString("isrc")
            if (isrc.isBlank()) continue
            val ttml = get("https://lrc.red/s/" + encode(isrc) + ".ttml") ?: continue
            fromTtml("LrcRed", ttml)?.let { return it }
        }
        return null
    }

    private suspend fun youtubeMusic(videoId: String): ExternalLyricsCandidate? {
        val page = getYoutube("https://music.youtube.com/watch?v=" + encode(videoId)) ?: return null
        val key = Regex(""""INNERTUBE_API_KEY"\s*:\s*"([^"]+)"""").find(page)?.groupValues?.getOrNull(1) ?: return null
        val context = JSONObject().put("client", JSONObject()
            .put("clientName", "WEB_REMIX").put("clientVersion", "1.20241202.01.00"))
        val nextBody = post(
            "https://music.youtube.com/youtubei/v1/next?key=" + encode(key),
            JSONObject().put("context", context).put("videoId", videoId).toString(),
            allowedYoutube = true,
        ) ?: return null
        val endpoint = findJsonObject(JSONObject(nextBody), "lyricsEndpoint") ?: return null
        val browse = endpoint.optJSONObject("browseEndpoint") ?: return null
        val browseId = browse.optString("browseId")
        if (browseId.isBlank()) return null
        val body = JSONObject()
            .put("context", JSONObject().put("client", JSONObject()
                .put("clientName", "WEB_REMIX").put("clientVersion", "1.20241202.01.00")))
            .put("browseId", browseId)
        browse.optString("params").takeIf { it.isNotBlank() }?.let { body.put("params", it) }
        val lyricsBody = post(
            "https://music.youtube.com/youtubei/v1/browse?key=" + encode(key),
            body.toString(),
            allowedYoutube = true,
        ) ?: return null
        val text = findMusicDescription(JSONObject(lyricsBody)) ?: return null
        return fromRaw("YouTubeMusic", text)
    }

    private suspend fun youtubeCaption(videoId: String, preferAuto: Boolean): ExternalLyricsCandidate? {
        val page = getYoutube("https://www.youtube.com/watch?v=" + encode(videoId)) ?: return null
        val key = Regex(""""INNERTUBE_API_KEY"\s*:\s*"([^"]+)"""").find(page)?.groupValues?.getOrNull(1) ?: return null
        val playerBody = post(
            "https://www.youtube.com/youtubei/v1/player?key=" + encode(key),
            JSONObject().put("context", JSONObject().put("client", JSONObject()
                .put("clientName", "WEB").put("clientVersion", "2.20241202.01.00"))).put("videoId", videoId).toString(),
            allowedYoutube = true,
        ) ?: return null
        val tracks = JSONObject(playerBody).optJSONObject("captions")
            ?.optJSONObject("playerCaptionsTracklistRenderer")?.optJSONArray("captionTracks") ?: return null
        val allTracks = (0 until tracks.length()).mapNotNull { tracks.optJSONObject(it) }
        val selected = if (preferAuto) {
            allTracks.firstOrNull { it.optString("kind") == "asr" }
        } else {
            allTracks.firstOrNull { it.optString("kind") != "asr" }
        } ?: return null
        val baseUrl = selected.optString("baseUrl")
        if (baseUrl.isBlank()) return null
        val xml = getYoutube(baseUrl) ?: return null
        val lrc = timedTextXmlToLrc(xml)
        return fromRaw(if (preferAuto) "YouTubeCaptions" else "YouTubeSubtitle", lrc)
    }

    private fun findJsonObject(value: JSONObject, targetKey: String): JSONObject? {
        val keys = value.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val child = value.opt(key)
            if (key == targetKey && child is JSONObject) return child
            if (child is JSONObject) findJsonObject(child, targetKey)?.let { return it }
            if (child is JSONArray) {
                for (index in 0 until child.length()) {
                    val item = child.opt(index)
                    if (item is JSONObject) findJsonObject(item, targetKey)?.let { return it }
                }
            }
        }
        return null
    }

    private fun findMusicDescription(value: JSONObject): String? {
        val shelf = findJsonObject(value, "musicDescriptionShelfRenderer") ?: return null
        val description = shelf.optJSONObject("description") ?: return null
        val runs = description.optJSONArray("runs") ?: return description.optString("simpleText").takeIf { it.isNotBlank() }
        return (0 until runs.length()).mapNotNull { runs.optJSONObject(it)?.optString("text") }
            .joinToString("").takeIf { it.isNotBlank() }
    }

    private fun timedTextXmlToLrc(xml: String): String {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(StringReader(xml))
        val out = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "text") {
                val start = parser.getAttributeValue(null, "start")?.toDoubleOrNull()
                val text = parser.nextText().replace(Regex("\\s+"), " ").trim()
                if (start != null && text.isNotBlank()) {
                    out.append(lrcTime((start * 1000.0).toLong())).append(text).append('\n')
                }
            }
            event = parser.next()
        }
        return out.toString()
    }

    private fun fromTtml(provider: String, ttml: String): ExternalLyricsCandidate? {
        if (ttml.isBlank()) return null
        val lines = parseTtml(ttml)
        return lines.takeIf { it.isNotEmpty() }?.let { ExternalLyricsCandidate(provider, it, true) }
    }

    private fun parseTtml(ttml: String): List<LyricLine> = runCatching {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(StringReader(ttml))
        val lines = ArrayList<LyricLine>()
        var lineStart = -1L
        var prefix = StringBuilder()
        var pending = StringBuilder()
        val words = ArrayList<LyricWord>()
        var spanStart = -1L
        var spanEnd = -1L
        var spanText: StringBuilder? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':')) {
                    "p" -> {
                        lineStart = parseTtmlTime(attribute(parser, "begin"))
                        prefix = StringBuilder()
                        pending = StringBuilder()
                        words.clear()
                        spanEnd = -1L
                        spanText = null
                    }
                    "span" -> if (lineStart >= 0L) {
                        if (pending.isNotEmpty()) {
                            if (words.isNotEmpty()) {
                                val previous = words.removeAt(words.lastIndex)
                                words += previous.copy(text = previous.text + pending)
                            } else prefix.append(pending)
                            pending = StringBuilder()
                        }
                        spanStart = parseTtmlTime(attribute(parser, "begin"))
                        spanEnd = parseTtmlTime(attribute(parser, "end"))
                        spanText = StringBuilder()
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    val value = parser.text.orEmpty()
                    if (spanText != null) spanText?.append(value)
                    else if (lineStart >= 0L) pending.append(value)
                }
                XmlPullParser.END_TAG -> when (parser.name.substringAfter(':')) {
                    "span" -> {
                        val value = spanText?.toString().orEmpty()
                        if (value.isNotBlank() && spanStart >= 0L) {
                            words += LyricWord(spanStart, value, spanEnd.takeIf { it > spanStart } ?: 0L)
                        }
                        spanStart = -1L
                        spanEnd = -1L
                        spanText = null
                    }
                    "p" -> {
                        if (pending.isNotEmpty()) {
                            if (words.isNotEmpty()) {
                                val previous = words.removeAt(words.lastIndex)
                                words += previous.copy(text = previous.text + pending)
                            } else prefix.append(pending)
                        }
                        if (lineStart < 0L && words.isNotEmpty()) lineStart = words.first().timeMs
                        val text = (prefix.toString() + words.joinToString("") { it.text }).trim()
                        if (lineStart >= 0L && text.isNotBlank()) {
                            val trimmed = if (words.isNotEmpty() && words.joinToString("") { it.text }.trim() == text) {
                                words.toMutableList().also { list ->
                                    list[0] = list[0].copy(text = list[0].text.trimStart())
                                    list[list.lastIndex] = list.last().copy(text = list.last().text.trimEnd())
                                }.filter { it.text.isNotEmpty() }
                            } else emptyList()
                            lines += LyricLine(lineStart, text, trimmed)
                        }
                        lineStart = -1L
                        spanText = null
                    }
                }
            }
            event = parser.next()
        }
        lines.sortedBy { it.timeMs }
    }.getOrDefault(emptyList())

    private fun attribute(parser: XmlPullParser, wanted: String): String {
        for (index in 0 until parser.attributeCount) {
            if (parser.getAttributeName(index).substringAfter(':') == wanted) return parser.getAttributeValue(index).orEmpty()
        }
        return ""
    }

    private fun parseTtmlTime(value: String): Long {
        val input = value.trim()
        Regex("""^(\d{1,2}):(\d{2}):(\d{2})(?:\.(\d{1,3}))?$""").matchEntire(input)?.let { match ->
            val hours = match.groupValues[1].toLongOrNull() ?: 0L
            val minutes = match.groupValues[2].toLongOrNull() ?: 0L
            val seconds = match.groupValues[3].toLongOrNull() ?: 0L
            val millis = match.groupValues[4].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            return (hours * 3600L + minutes * 60L + seconds) * 1000L + millis
        }
        Regex("""^(\d+(?:\.\d+)?)s$""").matchEntire(input)?.let {
            return ((it.groupValues[1].toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
        }
        Regex("""^(\d+(?:\.\d+)?)ms$""").matchEntire(input)?.let {
            return (it.groupValues[1].toDoubleOrNull() ?: 0.0).toLong()
        }
        return -1L
    }

    private fun fromRaw(provider: String, raw: String): ExternalLyricsCandidate? {
        if (raw.isBlank()) return null
        if (raw.contains("<tt", ignoreCase = true)) return fromTtml(provider, raw)
        val hasLrcClock = Regex("""\[\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?]""").containsMatchIn(raw)
        val lines = if (hasLrcClock) LyricTiming.parse(raw) else LyricTiming.plain(raw)
        if (lines.isEmpty()) return null
        return ExternalLyricsCandidate(provider, lines, hasLrcClock)
    }

    private fun matchesTrack(
        wantedTitle: String,
        wantedArtist: String,
        wantedDurationMs: Long,
        foundTitle: String,
        foundArtist: String,
        foundDurationMs: Long,
    ): Boolean {
        if (!LyricTiming.matchesTitle(cleanTitle(wantedTitle), cleanTitle(foundTitle))) return false
        val wantedArtistNorm = LyricTiming.normalized(wantedArtist)
        val foundArtistNorm = LyricTiming.normalized(foundArtist)
        if (wantedArtistNorm.isNotEmpty() && foundArtistNorm.isNotEmpty() &&
            !foundArtistNorm.contains(wantedArtistNorm) && !wantedArtistNorm.contains(foundArtistNorm)
        ) return false
        if (wantedDurationMs > 0L && foundDurationMs > 0L) {
            val tolerance = maxOf(8_000L, (wantedDurationMs * 0.02).toLong())
            if (abs(wantedDurationMs - foundDurationMs) > tolerance) return false
        }
        return true
    }

    private fun cleanTitle(title: String): String = title
        .replace(
            Regex("""\s*[\[(].*?(official|video|audio|lyrics|lyric|visualizer|hd|4k|mv)[^\])]*[\])]""", RegexOption.IGNORE_CASE),
            "",
        ).trim()

    private fun lrcTime(ms: Long): String {
        val time = ms.coerceAtLeast(0L)
        return "[%02d:%02d.%03d]".format(time / 60_000L, (time / 1000L) % 60L, time % 1000L)
    }

    private fun wordTime(ms: Long): String {
        val time = ms.coerceAtLeast(0L)
        return "<%02d:%02d.%03d>".format(time / 60_000L, (time / 1000L) % 60L, time % 1000L)
    }

    private fun query(parameters: Map<String, String>): String =
        parameters.entries.joinToString("&") { encode(it.key) + "=" + encode(it.value) }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun get(url: String): String? = request(url, "GET", null, emptyMap())

    private fun getYoutube(url: String): String? = request(url, "GET", null, emptyMap()) { host ->
        host.equals("youtube.com", true) || host.endsWith(".youtube.com", true)
    }

    private fun post(
        url: String,
        body: String,
        headers: Map<String, String> = emptyMap(),
        allowedYoutube: Boolean = false,
    ): String? = request(
        url,
        "POST",
        body,
        headers + mapOf("Content-Type" to "application/json"),
        if (allowedYoutube) ({ host -> host.equals("youtube.com", true) || host.endsWith(".youtube.com", true) }) else null,
    )

    private fun request(
        url: String,
        method: String,
        body: String?,
        headers: Map<String, String>,
        allowed: ((String) -> Boolean)? = null,
    ): String? {
        val originHost = URI(url).host ?: return null
        val now = System.currentTimeMillis()
        if ((retryAfterByHost[originHost] ?: 0L) > now) return null
        val connection = openTrustedHttpsRequest(
            url,
            connectTimeoutMs = 5_000,
            readTimeoutMs = 7_000,
            headers = mapOf("User-Agent" to USER_AGENT, "Accept" to "application/json, text/plain, */*") + headers,
            method = method,
            body = body?.toByteArray(Charsets.UTF_8),
            allowed = { destination ->
                val host = URI(destination).host.orEmpty()
                if (allowed != null) allowed(host) else host.equals(originHost, true)
            },
        )
        return try {
            val status = connection.responseCode
            val retryHeader = connection.getHeaderField("Retry-After")
            if (status == 429 || (status in 500..599 && retryHeader != null)) {
                val retrySeconds = retryHeader?.toLongOrNull()?.coerceIn(1L, 3_600L) ?: 60L
                retryAfterByHost[originHost] = System.currentTimeMillis() + retrySeconds * 1_000L
                return null
            }
            if (status == 404 || status == 204 || status !in 200..299) return null
            connection.inputStream.use { it.readUtf8Bounded(2_000_000) }
        } finally {
            connection.disconnect()
        }
    }
}