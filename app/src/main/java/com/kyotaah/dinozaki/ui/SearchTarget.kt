package com.kyotaah.dinozaki.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

/** The setting a search result points at: the screen opens, scrolls to it and lights it up. */
object SettingsFocus {
    val target = MutableStateFlow<String?>(null)
    private val main = Handler(Looper.getMainLooper())

    fun arm(title: String) {
        target.value = title
        // Not every result has a row with exactly that name; do not leave the target armed for a later screen.
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ target.value = null }, 6_000L)
    }

    internal fun matches(target: String?, title: String): Boolean {
        if (target == null) return false
        val a = target.trim().lowercase()
        val b = title.trim().lowercase()
        return a == b || (a.length >= 5 && b.length >= 5 && (a.contains(b) || b.contains(a)))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.searchTarget(title: String): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val target by SettingsFocus.target.collectAsState()
    val hit = SettingsFocus.matches(target, title)
    val flash = remember { Animatable(0f) }
    LaunchedEffect(hit) {
        if (!hit) return@LaunchedEffect
        delay(300)
        runCatching { requester.bringIntoView() }
        repeat(2) { flash.animateTo(1f, tween(260)); flash.animateTo(0f, tween(320)) }
        if (SettingsFocus.matches(SettingsFocus.target.value, title)) SettingsFocus.target.value = null
    }
    val glow = Ui.Primary
    return this.bringIntoViewRequester(requester).drawWithContent {
        drawContent()
        val f = flash.value
        if (f > 0f) drawRect(glow.copy(alpha = 0.24f * f))
    }
}
