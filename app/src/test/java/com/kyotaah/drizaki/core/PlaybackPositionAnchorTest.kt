package com.kyotaah.drizaki.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackPositionAnchorTest {
    @Test fun `repeated progress sample does not reset the advancing clock`() {
        val previous = PlaybackPositionAnchor("track", 10_000L, 1_000L, 1f, true)
        val next = stabilizePlaybackPositionAnchor(previous, "track", 10_000L, 2_000L, 1f, true, 2_000L)
        assertEquals(11_000L, next.positionAt(2_000L))
        assertEquals(11_000L, next.positionMs)
        assertEquals(2_000L, next.sourcePositionTime)
    }

    @Test fun `unknown position preserves current playback instead of jumping to zero`() {
        val previous = PlaybackPositionAnchor("track", 5_000L, 1_000L, 1f, true)
        val next = stabilizePlaybackPositionAnchor(previous, "track", -1L, null, 1f, true, 2_000L)
        assertEquals(6_000L, next.positionAt(2_000L))
    }

    @Test fun `small backward sample is absorbed without rewinding the timeline`() {
        val previous = PlaybackPositionAnchor("track", 5_000L, 1_000L, 1f, true)
        val next = stabilizePlaybackPositionAnchor(previous, "track", 5_800L, 2_000L, 1f, true, 2_000L)
        assertEquals(6_000L, next.positionAt(2_000L))
        assertEquals(2_000L, next.sourcePositionTime)
    }

    @Test fun `old source timestamp cannot replace a newer sample`() {
        val previous = PlaybackPositionAnchor("track", 10_000L, 2_000L, 1f, true)
        val next = stabilizePlaybackPositionAnchor(previous, "track", 2_000L, 1_500L, 1f, true, 3_000L)
        assertEquals(11_000L, next.positionAt(3_000L))
        assertEquals(2_000L, next.sourcePositionTime)
    }

    @Test fun `fresh source sample is accepted even if its timestamp trails local extrapolation`() {
        val previous = PlaybackPositionAnchor(
            "track", 10_000L, 2_000L, 1f, true,
            sourcePositionMs = 9_500L,
            sourcePositionTime = 1_500L,
        )
        val next = stabilizePlaybackPositionAnchor(previous, "track", 11_000L, 1_800L, 1f, true, 3_000L)
        assertEquals(12_200L, next.positionAt(3_000L))
        assertEquals(1_800L, next.sourcePositionTime)
    }

    @Test fun `fresh large backward movement is treated as a user seek`() {
        val previous = PlaybackPositionAnchor("track", 10_000L, 1_000L, 1f, true)
        val next = stabilizePlaybackPositionAnchor(previous, "track", 2_000L, 2_000L, 1f, true, 2_000L)
        assertEquals(2_000L, next.positionAt(2_000L))
    }

    @Test fun `resume does not count time spent paused`() {
        val previous = PlaybackPositionAnchor("track", 5_000L, 1_000L, 1f, false)
        val next = stabilizePlaybackPositionAnchor(previous, "track", 5_000L, 1_000L, 1f, true, 10_000L)
        assertEquals(5_000L, next.positionAt(10_000L))
    }

    @Test fun `new track accepts its own playback position`() {
        val previous = PlaybackPositionAnchor("old", 20_000L, 1_000L, 1f, true)
        val next = stabilizePlaybackPositionAnchor(previous, "new", 1_500L, 2_000L, 1f, true, 2_000L)
        assertEquals(1_500L, next.positionAt(2_000L))
    }

    @Test fun `stale sample after a seek does not pull the clock back`() {
        val previous = PlaybackPositionAnchor("track", 10_000L, 1_000L, 1f, true)
        val seek = PendingSeek(1, "player", 60_000L, 2_000L)
        val next = stabilizePlaybackPositionAnchor(previous, "track", 10_000L, 1_000L, 1f, true, 2_500L, seek)
        assertEquals(60_500L, next.positionAt(2_500L))
        val later = stabilizePlaybackPositionAnchor(next, "track", 10_000L, 1_000L, 1f, true, 7_000L, seek)
        assertEquals(65_000L, later.positionAt(7_000L))
    }

    @Test fun `resume with the pre-pause sample keeps the paused position`() {
        val paused = PlaybackPositionAnchor("track", 30_000L, 5_000L, 1f, false, 0L, 1_000L)
        val next = stabilizePlaybackPositionAnchor(paused, "track", 0L, 1_000L, 1f, true, 10_000L)
        assertEquals(30_000L, next.positionAt(10_000L))
    }
}
