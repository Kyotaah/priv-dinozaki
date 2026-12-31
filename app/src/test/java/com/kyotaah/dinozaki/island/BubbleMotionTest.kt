package com.kyotaah.dinozaki.island

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BubbleMotionTest {
    @Test fun releasedBubbleStaysOutOnlyPastHalfway() {
        assertTrue(releasedOut(20f, 36f))
        assertTrue(releasedOut(18f, 36f))
        assertFalse(releasedOut(17f, 36f))
        assertFalse(releasedOut(0f, 36f))
        assertFalse(releasedOut(10f, 0f))
    }

    @Test fun pullingOutOfThePillUnmergesAndDraggingInMerges() {
        BubbleMotion.targetDp.value = 36f
        BubbleMotion.merged.value = "timer"
        BubbleMotion.startPull(fromBody = true, startDp = 0f)
        BubbleMotion.updatePull(30f)
        BubbleMotion.endPull(null)
        assertTrue(BubbleMotion.merged.value == null)
        BubbleMotion.startPull(fromBody = false, startDp = 36f)
        BubbleMotion.updatePull(4f)
        BubbleMotion.endPull("timer")
        assertTrue(BubbleMotion.merged.value == "timer")
        assertFalse(BubbleMotion.pulling.value)
        BubbleMotion.merged.value = null
    }
}
