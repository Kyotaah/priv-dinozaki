package com.kyotaah.dinozaki.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackFrameSmootherTest {
    @Test fun `first frame anchors to the player estimate`() {
        val clock = PlaybackFrameSmoother()
        assertEquals(4_200L, clock.update(4_200L, 1_000L, true, 1f))
    }

    @Test fun `small forward correction is eased instead of jumping`() {
        val clock = PlaybackFrameSmoother()
        clock.update(1_000L, 1_000L, true, 1f)

        val corrected = clock.update(1_116L, 1_016L, true, 1f)
        assertTrue(corrected > 1_016L)
        assertTrue(corrected < 1_116L)
    }

    @Test fun `small backward correction keeps the visual clock moving forward`() {
        val clock = PlaybackFrameSmoother()
        clock.update(1_000L, 1_000L, true, 1f)

        val corrected = clock.update(1_000L, 1_016L, true, 1f)
        assertTrue(corrected > 1_000L)
        assertTrue(corrected < 1_016L)
    }

    @Test fun `large position change snaps as a seek`() {
        val clock = PlaybackFrameSmoother()
        clock.update(1_000L, 1_000L, true, 1f)

        assertEquals(8_500L, clock.update(8_500L, 1_016L, true, 1f))
    }

    @Test fun `pause and resume transitions reanchor without carrying paused time`() {
        val clock = PlaybackFrameSmoother()
        clock.update(5_000L, 1_000L, true, 1f)

        assertEquals(5_040L, clock.update(5_040L, 1_040L, false, 1f))
        assertEquals(5_040L, clock.update(5_040L, 9_000L, true, 1f))
        assertEquals(5_056L, clock.update(5_056L, 9_016L, true, 1f))
    }

    @Test fun `stale frame gap starts from the latest player estimate`() {
        val clock = PlaybackFrameSmoother()
        clock.update(2_000L, 1_000L, true, 1f)

        assertEquals(6_000L, clock.update(6_000L, 1_500L, true, 1f))
    }

    @Test fun `invalid speed falls back to normal playback rate`() {
        val clock = PlaybackFrameSmoother()
        clock.update(1_000L, 1_000L, true, Float.NaN)

        assertEquals(1_016L, clock.update(1_016L, 1_016L, true, Float.NaN))
    }
}
