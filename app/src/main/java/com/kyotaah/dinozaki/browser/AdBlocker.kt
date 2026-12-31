package com.kyotaah.dinozaki.browser

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * A small filter engine for the built-in browser: reads EasyList-style lines and blocks requests to listed hosts
 * (and to listed host + path fragments), and collects generic "##selector" rules for hiding what is left of an ad.
 * It does not try to look like anything it isn't: sites that notice an ad blocker will still notice this one.
 */
object AdBlocker {
    private val hosts = HashSet<String>()
    private val paths = HashMap<String, MutableList<String>>()
    private val selectors = LinkedHashSet<String>()
    val blocked = MutableStateFlow(0)
    val ruleCount = MutableStateFlow(0)
    @Volatile private var loaded = false

    private val LISTS = listOf(
        "https://easylist.to/easylist/easylist.txt",
        "https://easylist.to/easylist/easyprivacy.txt",
    )

    fun load(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            runCatching { context.assets.open("adblock_default.txt").bufferedReader().useLines { parse(it) } }
            val file = File(context.filesDir, "adblock_lists.txt")
            if (file.exists()) runCatching { file.bufferedReader().useLines { parse(it) } }
            ruleCount.value = hosts.size + paths.values.sumOf { it.size }
            loaded = true
        }
    }

    /** Downloads the public lists over HTTPS and keeps them for the next start. Returns the number of rules, or -1. */
    fun update(context: Context): Int = runCatching {
        val out = File(context.filesDir, "adblock_lists.txt.tmp")
        out.bufferedWriter().use { w ->
            for (u in LISTS) {
                val c = (URL(u).openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 30_000 }
                c.inputStream.bufferedReader().use { r -> r.forEachLine { w.appendLine(it) } }
            }
        }
        out.renameTo(File(context.filesDir, "adblock_lists.txt"))
        synchronized(this) {
            hosts.clear(); paths.clear(); selectors.clear(); loaded = false
        }
        load(context)
        ruleCount.value
    }.getOrDefault(-1)

    private fun parse(lines: Sequence<String>) {
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty() || line[0] == '!' || line[0] == '[' || line.startsWith("@@")) continue
            if (line.startsWith("##")) {
                val sel = line.substring(2)
                if (sel.length in 3..120 && selectors.size < 4000 && !sel.contains("#") && !sel.contains(":-abp") && !sel.contains(":has-text")) selectors += sel
                continue
            }
            if (line.contains("#@#") || line.contains("#?#") || line.contains("#\$#") || line.contains("##")) continue
            if (!line.startsWith("||")) continue
            var rule = line.substring(2)
            val dollar = rule.indexOf('$')
            if (dollar >= 0) {
                val opts = rule.substring(dollar + 1)
                // Only plain request-type options are understood; anything conditional is skipped rather than guessed.
                if (opts.split(',').any { it.startsWith("domain=") || it.startsWith("~") || it.startsWith("redirect") ||
                        it.startsWith("csp") || it.startsWith("removeparam") || it == "important" && false }) continue
                rule = rule.substring(0, dollar)
            }
            rule = rule.removeSuffix("^").removeSuffix("|")
            if (rule.contains('*') || rule.contains('^') || rule.contains('|')) continue
            val slash = rule.indexOf('/')
            if (slash < 0) {
                if (rule.contains('.') && rule.length > 3) hosts += rule.lowercase()
            } else {
                val host = rule.substring(0, slash).lowercase()
                val rest = rule.substring(slash)
                if (host.contains('.') && rest.length > 3) paths.getOrPut(host) { ArrayList() } += rest
            }
        }
    }

    fun shouldBlock(url: Uri): Boolean {
        val host = url.host?.lowercase() ?: return false
        var h = host
        while (true) {
            if (h in hosts) { blocked.value++; return true }
            val frags = paths[h]
            if (frags != null) {
                val rest = (url.encodedPath ?: "") + (url.encodedQuery?.let { "?$it" } ?: "")
                if (frags.any { rest.startsWith(it) }) { blocked.value++; return true }
            }
            val dot = h.indexOf('.')
            if (dot < 0 || h.indexOf('.', dot + 1) < 0) break
            h = h.substring(dot + 1)
        }
        return false
    }

    /** CSS that hides the leftovers of blocked ads (empty frames and banners). */
    fun cosmeticCss(): String = selectors.joinToString(",") + "{display:none!important}"
}
