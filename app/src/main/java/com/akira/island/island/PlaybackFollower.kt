package com.akira.island.island

import kotlin.math.abs

/**
 * Display clock that follows the stabilized media-session anchor without ever stepping backwards
 * during normal playback. A re-anchor that lands behind us (player jitter, Bluetooth, repeated
 * samples) is absorbed by running slower for a moment; one that lands ahead is caught up quickly,
 * so the lyric highlight neither rewinds nor trails. Real seeks and pauses snap immediately.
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
        position += advance
        val error = targetMs - position
        position += if (error > 0) error * CATCH_UP else (error * EASE_BACK).coerceAtLeast(-advance * MAX_SLOWDOWN)
        return position.toLong()
    }

    companion object {
        /** A gap this large is a seek, not jitter. */
        const val SEEK_MS = 1_200L
        private const val CATCH_UP = 0.5
        private const val EASE_BACK = 0.15
        private const val MAX_SLOWDOWN = 0.75
    }
}
