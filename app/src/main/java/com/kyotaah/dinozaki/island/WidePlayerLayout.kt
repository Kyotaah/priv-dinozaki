package com.kyotaah.dinozaki.island

/**
 * Returns whether the expanded player should use its two-column layout.
 *
 * Kept as a pure width policy so the breakpoint can be regression-tested without Compose UI.
 */
internal const val WIDE_PLAYER_MIN_WIDTH_DP = 420f

internal fun usesWidePlayerLayout(widthDp: Float): Boolean =
    widthDp >= WIDE_PLAYER_MIN_WIDTH_DP
