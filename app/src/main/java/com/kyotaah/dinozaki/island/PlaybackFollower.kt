package com.kyotaah.dinozaki.island

import kotlin.math.abs

/**
 * Frame clock following the stabilized media-session anchor.
 *
 * Small backward anchor corrections are treated as stale/jitter: the display keeps advancing at
 * the real playback rate instead of entering slow motion. Small forward corrections are applied
 * immediately so lyrics do not trail the singer. Large discontinuities, pauses and seeks re-anchor.
 */
internal class PlaybackFollower {
    private var position = Double.NaN
    private var lastNow = 0L

    fun reset() {
        position = Double.NaN
    }

    fun step(targetMs: Long, now: Long, playing: Boolean, speed: Float): Long {
        if (position.isNaN() || !playing || abs(targetMs - position) > SEEK_MS) {
            position = targetMs.toDouble()
            lastNow = now
            return targetMs
        }

        val rate = speed.takeIf { it.isFinite() && it > 0f } ?: 1f
        val advance = (now - lastNow).coerceIn(0L, 100L) * rate.toDouble()
        lastNow = now
        val predicted = position + advance

        // Never reduce playback rate to follow a slightly stale session sample.
        // If the source is ahead, follow it immediately; if it is behind, keep real-time pace.
        position = maxOf(predicted, targetMs.toDouble())
        return position.toLong()
    }

    companion object {
        /** A discontinuity this large is treated as a seek, not ordinary sample jitter. */
        const val SEEK_MS = 1_200L
    }
}
