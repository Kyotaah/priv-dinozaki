package com.kyotaah.dinozaki.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kyotaah.dinozaki.core.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

/** A plain browser with an ad and tracker blocker built in. It does not pretend to be another browser. */
class BrowserActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdBlocker.load(applicationContext)
        setContent { MaterialTheme { BrowserScreen(intent?.dataString) } }
    }

    companion object {
        fun open(context: Context) = context.startActivity(Intent(context, BrowserActivity::class.java))
    }
}

private val EMPTY = WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

private fun normalise(input: String): String {
    val t = input.trim()
    if (t.isEmpty()) return "about:blank"
    if (t.startsWith("https://", true)) return t
    if (t.startsWith("http://", true)) return "https://" + t.substring(7)
    return if (t.contains('.') && !t.contains(' ')) "https://$t"
    else "https://duckduckgo.com/?q=" + Uri.encode(t)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserScreen(start: String?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var web by remember { mutableStateOf<WebView?>(null) }
    var address by remember { mutableStateOf(start ?: "") }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val blocked by AdBlocker.blocked.collectAsState()
    val rules by AdBlocker.ruleCount.collectAsState()

    BackHandler(enabled = canBack) { web?.goBack() }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        OutlinedTextField(
            address, { address = it }, modifier = Modifier.fillMaxWidth().padding(8.dp), singleLine = true,
            label = { Text(tr("Адрес или запрос", "Address or search")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { web?.loadUrl(normalise(address)) }),
        )
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.setSupportMultipleWindows(true)
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                            if (AdBlocker.shouldBlock(request.url)) EMPTY else null

                        // Only web pages: redirects into intent:// or other app schemes are how many ads leave the page.
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val scheme = request.url.scheme?.lowercase()
                            if (scheme != "https" && scheme != "http") return true
                            return AdBlocker.shouldBlock(request.url)
                        }

                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            url?.let { address = it }
                            canBack = view.canGoBack(); canForward = view.canGoForward()
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            canBack = view.canGoBack(); canForward = view.canGoForward()
                            // Hide what the blocked requests left behind.
                            val css = AdBlocker.cosmeticCss().replace("\\", "\\\\").replace("'", "\\'")
                            view.evaluateJavascript(
                                "(function(){var s=document.createElement('style');s.textContent='$css';(document.head||document.documentElement).appendChild(s)})()", null)
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        // A window opened without a tap is a pop-up ad; one you asked for opens in this tab.
                        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                            if (!isUserGesture) { AdBlocker.blocked.value++; return false }
                            val tmp = WebView(view.context)
                            tmp.webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                                    if (!AdBlocker.shouldBlock(r.url)) view.loadUrl(r.url.toString())
                                    v.destroy(); return true
                                }
                            }
                            (resultMsg.obj as WebView.WebViewTransport).webView = tmp
                            resultMsg.sendToTarget()
                            return true
                        }
                    }
                    loadUrl(normalise(start ?: "https://duckduckgo.com"))
                    web = this
                }
            },
            onRelease = { it.destroy() },
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(onClick = { web?.goBack() }, enabled = canBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Назад", "Back")) }
            IconButton(onClick = { web?.goForward() }, enabled = canForward) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, tr("Вперёд", "Forward")) }
            IconButton(onClick = { web?.reload() }) { Icon(Icons.Rounded.Refresh, tr("Обновить", "Reload")) }
            Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.primary)
            Text(note ?: tr("Заблокировано: $blocked · правил: $rules", "Blocked: $blocked · rules: $rules"),
                modifier = Modifier.weight(1f).padding(start = 6.dp), style = MaterialTheme.typography.labelMedium)
            IconButton(enabled = !updating, onClick = {
                updating = true; note = tr("Загрузка списков…", "Downloading lists…")
                scope.launch {
                    val n = withContext(Dispatchers.IO) { AdBlocker.update(context.applicationContext) }
                    note = if (n >= 0) tr("Списки обновлены: $n правил", "Lists updated: $n rules") else tr("Не удалось скачать списки", "Couldn't download the lists")
                    updating = false
                }
            }) { Icon(Icons.Rounded.Sync, tr("Обновить фильтры", "Update filters")) }
        }
    }
}
