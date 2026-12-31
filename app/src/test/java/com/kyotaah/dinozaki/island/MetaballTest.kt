package com.kyotaah.dinozaki.island

import org.junit.Assert.*
import org.junit.Test

class MetaballTest {
    @Test fun overlappingBlobsGetANeck() {
        val neck = metaballBridge(0f, 0f, 20f, 30f, 0f, 14f, maxDistance = 60f)
        assertNotNull(neck)
        assertEquals(16, neck!!.size)
        assertTrue(neck.all { it.isFinite() })
    }

    @Test fun farApartOrNestedBlobsHaveNoNeck() {
        assertNull(metaballBridge(0f, 0f, 20f, 100f, 0f, 14f, maxDistance = 60f))
        assertNull(metaballBridge(0f, 0f, 20f, 2f, 0f, 10f, maxDistance = 60f)) // one inside the other
        assertNull(metaballBridge(0f, 0f, 0f, 30f, 0f, 14f, maxDistance = 60f))
    }

    @Test fun neckIsPinchedBetweenTheBlobs() {
        val n = metaballBridge(0f, 0f, 20f, 36f, 0f, 20f, maxDistance = 80f)!!
        // Waist half-height at the middle of the first curve is smaller than the circle radius.
        val tangentGap = kotlin.math.abs(n[1] - n[9])
        assertTrue(tangentGap < 2 * 20f)
    }
}
