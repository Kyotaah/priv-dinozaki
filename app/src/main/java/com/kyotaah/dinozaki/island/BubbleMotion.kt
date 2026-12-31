package com.kyotaah.dinozaki.island

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The second activity's bubble can be dragged into the pill (it merges and disappears into it) and pulled
 * back out of the pill with the same liquid neck. While a finger is down, [pullDp] is how far the bubble
 * stands out of the pill, in dp; releasing past half of [targetDp] leaves it out, otherwise it is drawn in.
 */
object BubbleMotion {
    /** Id of the activity currently tucked into the pill, or null when the bubble is out. */
    val merged = MutableStateFlow<String?>(null)
    val pulling = MutableStateFlow(false)
    val pullDp = MutableStateFlow(0f)
    /** How far the bubble stands out when it is fully out, in dp. Set by the overlay. */
    val targetDp = MutableStateFlow(0f)
    @Volatile var bubbleOnLeft = false
    /** The pill's bounds in window coordinates, so a dragged bubble knows how close it is. */
    @Volatile var bodyRect: androidx.compose.ui.geometry.Rect = androidx.compose.ui.geometry.Rect.Zero
    /** Centre of the bubble in window coordinates while a finger carries it, else null. Drives the liquid neck. */
    val dragCentre = MutableStateFlow<androidx.compose.ui.geometry.Offset?>(null)
    private var fromBody = false

    fun startPull(fromBody: Boolean, startDp: Float) {
        this.fromBody = fromBody
        pullDp.value = startDp
        pulling.value = true
    }

    fun updatePull(dp: Float) {
        if (pulling.value) pullDp.value = dp.coerceIn(0f, targetDp.value * 1.25f)
    }

    /** True when a pull was in progress and has now been settled. */
    fun endPull(actId: String?): Boolean {
        if (!pulling.value) return false
        val out = releasedOut(pullDp.value, targetDp.value)
        if (fromBody) { if (out) merged.value = null } else if (!out && actId != null) merged.value = actId
        pulling.value = false
        return true
    }

    fun cancelPull() { pulling.value = false }

    val pullingFromBody get() = pulling.value && fromBody
}

/** Past half way, a released bubble stays out; before that it snaps into the pill. */
internal fun releasedOut(pullDp: Float, targetDp: Float): Boolean = targetDp > 0f && pullDp >= targetDp * 0.5f
