package com.kyotaah.dinozaki.island

import com.kyotaah.dinozaki.data.IslandSettings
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

    @Test fun capsuleHeightUsesTheSelectedHeightAndIgnoresLegacyActivityBoost() {
        val defaults = IslandSettings(height = 31, activeExtra = 6)
        assertEquals(31f, activeHeight(defaults).value, 0.001f)
        assertEquals(31f, compactCapsuleHeight(Act.Idle, defaults).value, 0.001f)

        val resized = defaults.copy(fineHeight = 420)
        assertEquals(42f, activeHeight(resized).value, 0.001f)
        assertEquals(42f, compactCapsuleHeight(Act.Idle, resized).value, 0.001f)

        val oldSavedBoost = resized.copy(activeExtra = 20)
        assertEquals(42f, activeHeight(oldSavedBoost).value, 0.001f)
        assertEquals(42f, compactCapsuleHeight(Act.Idle, oldSavedBoost).value, 0.001f)
    }
}
