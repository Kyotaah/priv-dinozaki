package com.kyotaah.dinozaki.data

import android.content.pm.ApplicationInfo
import org.junit.Assert.*
import org.junit.Test

class GameModeTest {
    @Test fun onlyAndroidGameCategoryActivatesGameDetection() {
        assertTrue(isAndroidGameCategory(ApplicationInfo.CATEGORY_GAME))
        assertFalse(isAndroidGameCategory(ApplicationInfo.CATEGORY_UNDEFINED))
        assertFalse(isAndroidGameCategory(ApplicationInfo.CATEGORY_PRODUCTIVITY))
    }

    @Test fun gameModeReducesEffectsOnlyInTheTransientEffectiveSettings() {
        val saved = IslandSettings(gameMode = true, reduceEffects = false)
        val effective = saved.forGameMode(active = true)
        assertTrue(effective.reduceEffects)
        assertFalse(saved.reduceEffects)
        assertEquals(true, saved.gameMode)
    }

    @Test fun gameModeTemporarilyUsesPlainSurfacesWithoutChangingSavedMaterial() {
        val saved = IslandSettings(gameMode = true, liquidGlass = true, frostedGlass = false)
        val effective = saved.forGameMode(active = true)
        assertEquals(IslandMaterial.PLAIN, effective.materialFor(card = false))
        assertEquals(IslandMaterial.PLAIN, effective.materialFor(card = true))
        assertEquals(IslandMaterial.GLASS, saved.materialFor(card = false))
        assertEquals(IslandMaterial.GLASS, saved.materialFor(card = true))
    }

    @Test fun gameModeDoesNotOverrideAnExplicitReducedEffectsSetting() {
        val saved = IslandSettings(gameMode = true, reduceEffects = true)
        assertTrue(saved.forGameMode(active = false).reduceEffects)
        assertTrue(saved.forGameMode(active = true).reduceEffects)
    }

    @Test fun disabledGameModeLeavesSettingsUnchanged() {
        val saved = IslandSettings(gameMode = false, reduceEffects = false)
        assertEquals(saved, saved.forGameMode(active = true))
    }
}
