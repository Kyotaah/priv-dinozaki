package com.kyotaah.dinozaki.island

import androidx.compose.ui.graphics.Color
import com.kyotaah.dinozaki.core.MediaInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EqualizerTimingTest {
    @Test fun unknownPlayerPositionNeverCountsAsATimedCue() {
        val media = MediaInfo("track", "test.player", "Title", "Artist", null, null, Color.White,
            8_000, -1, 1_000, 1f, playing = true, canSeek = false)
        assertFalse(media.hasPlaybackPosition)
        assertTrue(media.copy(positionMs = 0).hasPlaybackPosition)
    }

    @Test fun pulseFollowsUnevenBeatPositionsAndSeeksBackToPreviousBeat() {
        val timing = EqualizerTiming(listOf(460L, 920L, 1_530L))
        assertEquals(0f, timing.pulseAt(0), 0f)
        assertTrue(timing.pulseAt(442) in 0.1f..0.9f)
        assertEquals(1f, timing.pulseAt(460), 0f)
        assertTrue(timing.pulseAt(545) in 0.1f..0.9f)
        assertEquals(0f, timing.pulseAt(1_275), 0f)
        assertEquals(1f, timing.pulseAt(1_530), 0f)
        assertEquals(1f, timing.pulseAt(920), 0f)
    }

    @Test fun beatIndexTracksUnevenMarkersAndBackwardSeeks() {
        val markers = listOf(460L, 920L, 1_530L)
        assertEquals(-1, beatIndexAt(markers, 0L))
        assertEquals(-1, beatIndexAt(markers, 459L))
        assertEquals(0, beatIndexAt(markers, 460L))
        assertEquals(1, beatIndexAt(markers, 1_200L))
        assertEquals(2, beatIndexAt(markers, 2_000L))
        assertEquals(0, beatIndexAt(markers, 545L))
    }

    @Test fun stableMotionCyclesOnItsOwnClockWithEachBarOffset() {
        assertEquals(0.25f, stableEqualizerBar(0, 0), 0f)
        assertTrue(stableEqualizerBar(420, 0) > 0.9f)
        assertEquals(0.25f, stableEqualizerBar(4_200, 0), 0f)
        assertTrue(stableEqualizerBar(0, 1) > stableEqualizerBar(0, 0))
    }
}
