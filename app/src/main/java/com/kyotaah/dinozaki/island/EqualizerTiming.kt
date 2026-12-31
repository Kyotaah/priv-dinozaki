package com.kyotaah.dinozaki.island

/** A short pulse around each timestamp, evaluated at the player's current position. */
internal class EqualizerTiming(private val markers: List<Long>) {
    fun pulseAt(positionMs: Long): Float {
        val index = markers.binarySearch(positionMs)
        if (index >= 0) return 1f
        val next = -index - 1
        val attack = markers.getOrNull(next)?.let { envelope(it - positionMs, 48) } ?: 0f
        val decay = markers.getOrNull(next - 1)?.let { envelope(positionMs - it, 210) } ?: 0f
        return maxOf(attack, decay)
    }

    private fun envelope(distanceMs: Long, lengthMs: Long): Float {
        val t = (1f - distanceMs.toFloat() / lengthMs).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}


/** Last catalog beat at or before the playhead, or -1 before the first beat. */
internal fun beatIndexAt(markers: List<Long>, positionMs: Long): Int {
    val found = markers.binarySearch(positionMs)
    return if (found >= 0) found else -found - 2
}

/** Gentle 120-BPM fallback when a track has no archived beat map. */
internal const val FALLBACK_BEAT_INTERVAL_MS = 500L
