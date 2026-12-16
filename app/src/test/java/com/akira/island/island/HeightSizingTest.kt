package com.akira.island.island

import com.akira.island.data.IslandSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class HeightSizingTest {
    @Test fun eventAndCallCardsPreserveDefaultSizesButScaleWithCapsuleHeight() {
        val defaults = IslandSettings()
        assertEquals(56f, noticeHeight(defaults).value, 0.001f)
        assertEquals(76f, callHeight(defaults).value, 0.001f)

        val smaller = defaults.copy(height = 24, fineHeight = null)
        assertEquals(24f * 56f / 31f, noticeHeight(smaller).value, 0.001f)
        assertEquals(24f * 76f / 31f, callHeight(smaller).value, 0.001f)

        val largerFine = defaults.copy(height = 31, fineHeight = 420)
        assertEquals(42f * 56f / 31f, noticeHeight(largerFine).value, 0.001f)
        assertEquals(42f * 76f / 31f, callHeight(largerFine).value, 0.001f)
    }

    @Test fun activeCapsuleHeightTracksBaseHeightAndItsSeparateBoost() {
        val first = IslandSettings(height = 31, activeExtra = 6)
        assertEquals(37f, activeHeight(first).value, 0.001f)

        val resized = first.copy(fineHeight = 420)
        assertEquals(48f, activeHeight(resized).value, 0.001f)

        val reducedBoost = resized.copy(activeExtra = 2)
        assertEquals(44f, activeHeight(reducedBoost).value, 0.001f)
    }
}
