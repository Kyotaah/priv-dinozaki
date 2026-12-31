package com.kyotaah.dinozaki.island

import org.junit.Assert.*
import org.junit.Test

class PlaybackFollowerTest {
    @Test fun smallBackwardAnchorCorrectionDoesNotSlowPlayback() {
        val f = PlaybackFollower()
        var now = 1_000L
        f.step(10_000, now, true, 1f)

        // The source anchor briefly reports 400 ms behind. The visual clock must not slow down.
        for (i in 1..120) {
            now += 16
            val target = 10_000 + (now - 1_000) - if (i > 30) 400 else 0
            val actual = f.step(target, now, true, 1f)
            val realTimePosition = 10_000 + (now - 1_000)
            assertEquals("slow playback at frame $i", realTimePosition, actual)
        }
    }

    @Test fun smallForwardAnchorCorrectionIsAppliedImmediately() {
        val f = PlaybackFollower()
        f.step(5_000, 0, true, 1f)

        val actual = f.step(5_316, 16, true, 1f)
        assertEquals(5_316L, actual)
    }

    @Test fun seeksAndPausesSnap() {
        val f = PlaybackFollower()
        f.step(60_000, 0, true, 1f)
        assertEquals(12_000L, f.step(12_000, 16, true, 1f))
        assertEquals(12_500L, f.step(12_500, 32, false, 1f))
    }
}
