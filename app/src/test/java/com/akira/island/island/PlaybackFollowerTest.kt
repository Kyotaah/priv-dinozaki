package com.akira.island.island

import org.junit.Assert.*
import org.junit.Test

class PlaybackFollowerTest {
    @Test fun lateReanchorBehindNeverRewindsTheClock() {
        val f = PlaybackFollower()
        var now = 1_000L
        var last = f.step(10_000, now, true, 1f)
        // Real clock keeps pace, then the anchor drops 400 ms behind.
        for (i in 1..120) {
            now += 16
            val target = 10_000 + (now - 1_000) - if (i > 30) 400 else 0
            val p = f.step(target, now, true, 1f)
            assertTrue("rewound at frame $i: $p < $last", p >= last)
            last = p
        }
        // It converges to the anchor instead of staying ahead forever.
        assertEquals((10_000 + (now - 1_000) - 400).toDouble(), last.toDouble(), 30.0)
    }

    @Test fun anchorAheadIsCaughtUpQuickly() {
        val f = PlaybackFollower()
        var now = 0L
        f.step(5_000, now, true, 1f)
        var p = 0L
        repeat(8) { now += 16; p = f.step(5_000 + now + 300, now, true, 1f) }
        assertTrue(p >= 5_000 + now + 290)
    }

    @Test fun seeksAndPausesSnap() {
        val f = PlaybackFollower()
        f.step(60_000, 0, true, 1f)
        assertEquals(12_000L, f.step(12_000, 16, true, 1f))
        assertEquals(12_500L, f.step(12_500, 32, false, 1f))
    }
}
