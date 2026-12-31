package com.kyotaah.dinozaki.core

import kotlin.math.abs
import kotlin.math.exp

/**
 * Smooths small changes in an external player's reported playback position for visual consumers.
 * It does not alter the MediaSession position or player controls: it only stabilizes frame output.
 */
internal class PlaybackFrameSmoother(
    private val snapThresholdMs: Double = 320.0,
    private val correctionWindowMs: Double = 80.0,
    private val staleFrameLimitMs: Long = 300L,
) {
    private var displayedPositionMs: Double? = null
    private var lastFrameTimeMs: Long = Long.MIN_VALUE
    private var wasPlaying: Boolean? = null

    fun update(
        targetPositionMs: Long,
        frameTimeMs: Long,
        playing: Boolean,
        playbackSpeed: Float,
    ): Long {
        val target = targetPositionMs.coerceAtLeast(0L).toDouble()
        val speed = playbackSpeed.takeIf { it.isFinite() && it > 0f }?.toDouble() ?: 1.0
        val previous = displayedPositionMs
        val elapsed = frameTimeMs - lastFrameTimeMs

        val next = if (
            previous == null ||
            elapsed !in 1L..staleFrameLimitMs ||
            wasPlaying != playing ||
            !playing
        ) {
            target
        } else {
            val predicted = previous + elapsed.toDouble() * speed
            val error = target - predicted
            if (abs(error) > snapThresholdMs) {
                target
            } else {
                val correction = 1.0 - exp(-elapsed.toDouble() / correctionWindowMs)
                predicted + error * correction
            }
        }

        displayedPositionMs = next.coerceAtLeast(0.0)
        lastFrameTimeMs = frameTimeMs
        wasPlaying = playing
        return displayedPositionMs!!.toLong()
    }

    fun reset() {
        displayedPositionMs = null
        lastFrameTimeMs = Long.MIN_VALUE
        wasPlaying = null
    }
}
