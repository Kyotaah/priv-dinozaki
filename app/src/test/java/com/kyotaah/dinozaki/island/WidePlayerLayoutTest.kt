package com.kyotaah.dinozaki.island

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidePlayerLayoutTest {
    @Test
    fun widthBelowBreakpointUsesCompactLayout() {
        assertFalse(usesWidePlayerLayout(419.9f))
        assertFalse(usesWidePlayerLayout(360f))
    }

    @Test
    fun breakpointAndWiderUseWideLayout() {
        assertTrue(usesWidePlayerLayout(420f))
        assertTrue(usesWidePlayerLayout(480f))
    }
}
