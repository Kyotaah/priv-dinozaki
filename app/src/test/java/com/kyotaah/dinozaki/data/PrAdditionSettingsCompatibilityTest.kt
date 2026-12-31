package com.kyotaah.dinozaki.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class PrAdditionSettingsCompatibilityTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun oldPreferencesDoNotOptIntoNewActionsOrChangeExistingChoices() {
        val restored = json.decodeFromString<IslandSettings>("""{"language":"FR","width":146,"batteryPercentOnly":true,"quickActions":["TIMER","STOPWATCH"],"glassBlurStrength":85,"textColorEnabled":true,"textColor":4281554286}""")
        assertFalse(restored.showAlarmCreator)
        assertFalse(restored.adaptiveChargeEta)
        assertFalse(restored.keepExpandedOnOutsideTouch)
        assertEquals(146, restored.width)
        assertEquals(AppLanguage.FR, restored.language)
        assertTrue(restored.batteryPercentOnly)
        assertEquals(listOf(QuickAction.TIMER, QuickAction.STOPWATCH), restored.quickActions)
        assertEquals(85, restored.glassBlurStrength)
        assertEquals(4281554286L, restored.textColor)
    }

    @Test fun optInsAndCustomColorsPersistWithoutReplacingOtherSettings() {
        val before = IslandSettings(language = AppLanguage.ID, width = 142, quickActions = listOf(QuickAction.TIMER),
            liquidGlass = true, glassBlurStrength = 72, batteryPercentOnly = true,
            showAlarmCreator = true, adaptiveChargeEta = true, keepExpandedOnOutsideTouch = true,
            textColorEnabled = true, textColor = 0xFF3596D8L, showPlayerBattery = true, trackRhythmEqualizer = true)
        assertEquals(before, json.decodeFromString<IslandSettings>(json.encodeToString(before)))
    }

    @Test fun previousAudioSettingDoesNotEnableOnlineRhythmLookup() {
        val restored = json.decodeFromString<IslandSettings>("""{"audioReactiveEqualizer":true,"fxEqualizer":true}""")
        assertTrue(restored.fxEqualizer)
        assertFalse(restored.trackRhythmEqualizer)
    }
    @Test fun previousGlassAndPlayerPreferencesKeepTheirBehavior() {
        val existing = json.decodeFromString<IslandSettings>("""{"liquidGlass":true,"vinylArt":true,"lyricsEnabled":true}""")
        assertEquals(IslandMaterial.GLASS, existing.material)
        assertEquals(PlayerStyle.IOS, existing.playerStyle)
        assertEquals(VinylStyle.CLASSIC, existing.vinylStyle)
        assertEquals(CompactTrackInfo.NONE, existing.compactTrackInfo)
        assertFalse(existing.lyricsScroll)
        assertFalse(existing.expandBelowStatusBar)
        assertFalse(existing.bubbleGestures)
        val matte = existing.withMaterial(IslandMaterial.FROSTED)
        assertTrue(matte.usesBackdropBlur)
        assertFalse(matte.liquidGlass)
        assertEquals(matte, json.decodeFromString<IslandSettings>(json.encodeToString(matte)))
        assertFalse(matte.withMaterial(IslandMaterial.PLAIN).usesBackdropBlur)
    }

    @Test fun pillAndCardMaterialsAndGlassTuningAreIndependent() {
        val legacy = IslandSettings(liquidGlass = true, glassOpacity = 68, glassBlurStrength = 50)
        assertEquals(IslandMaterial.GLASS, legacy.materialFor(card = false))
        assertEquals(IslandMaterial.GLASS, legacy.materialFor(card = true))

        val pillOnly = legacy.withMaterial(IslandMaterial.PLAIN, card = false).copy(
            pillGlassOpacityOverride = 44,
            pillGlassBlurStrengthOverride = 18,
        )
        assertEquals(IslandMaterial.PLAIN, pillOnly.materialFor(card = false))
        assertEquals(IslandMaterial.GLASS, pillOnly.materialFor(card = true))
        assertFalse(pillOnly.usesBackdropBlur(card = false))
        assertTrue(pillOnly.usesBackdropBlur(card = true))
        assertEquals(44, pillOnly.glassOpacityFor(card = false))
        assertEquals(68, pillOnly.glassOpacityFor(card = true))
        assertEquals(18, pillOnly.glassBlurStrengthFor(card = false))
        assertEquals(50, pillOnly.glassBlurStrengthFor(card = true))

        val cardsOnly = pillOnly.withMaterial(IslandMaterial.FROSTED, card = true).copy(
            cardGlassOpacityOverride = 82,
            cardGlassBlurStrengthOverride = 73,
        )
        assertEquals(IslandMaterial.PLAIN, cardsOnly.materialFor(card = false))
        assertEquals(IslandMaterial.FROSTED, cardsOnly.materialFor(card = true))
        assertEquals(44, cardsOnly.glassOpacityFor(card = false))
        assertEquals(82, cardsOnly.glassOpacityFor(card = true))
        assertEquals(18, cardsOnly.glassBlurStrengthFor(card = false))
        assertEquals(73, cardsOnly.glassBlurStrengthFor(card = true))
        assertEquals(cardsOnly, json.decodeFromString<IslandSettings>(json.encodeToString(cardsOnly)))
    }

    @Test fun removedPreferencesAreIgnoredAndOtherAppearanceSettingsSurvive() {
        val restored = json.decodeIslandSettings(
            """{"outlineAmbient":true,"outlineAmbientExpandedOnly":true,"keepSizeCenter":false,"outline":true,"outlineFromArt":true,"glowAmbient":true,"frostedGlass":true,"expandBelowStatusBar":true,"playerStyle":"WAVES","fineOffsetY":100,"fineHeight":300}""",
        )
        assertTrue(restored.resolveOutline(false).visible)
        assertTrue(restored.resolveOutline(false).fromActivity)
        assertTrue(restored.glowAmbient)
        assertTrue(restored.expandBelowStatusBar)
        assertEquals(IslandMaterial.FROSTED, restored.material)
        assertEquals(PlayerStyle.WAVES, restored.playerStyle)
        val saved = json.encodeToString(restored)
        assertFalse(saved.contains("outlineAmbient"))
        assertFalse(saved.contains("keepSizeCenter"))
        val resized = restored.withCalibrationHeight(340)
        assertEquals(80, resized.fineOffsetY)
        assertEquals(25f, resized.topOffsetDp + resized.heightDp / 2f, 0.0001f)
    }

    @Test fun resizingAroundCenterDoesNotDriftAcrossFineSteps() {
        val settings = IslandSettings(fineOffsetY = 100, fineHeight = 300)
        val center = settings.topOffsetDp + settings.heightDp / 2f
        val resized = (301..320).fold(settings) { value, height ->
            value.withCalibrationHeight(height).also {
                assertEquals(center, it.topOffsetDp + it.heightDp / 2f, 0.0001f)
            }
        }
        assertEquals(90, resized.fineOffsetY)
        assertEquals(0, resized.sizeCenterRemainder)
        assertEquals(100, resized.withCalibrationHeight(300).fineOffsetY)
    }

    @Test fun centeringKeepsNotchAndClampsTheTop() {
        val settings = IslandSettings(fineOffsetY = -95, fineHeight = 300)
        assertEquals(-10f, settings.withCalibrationHeight(800).topOffsetDp, 0.0001f)
        assertEquals(120f, settings.copy(fineOffsetY = 1200).withCalibrationHeight(180).topOffsetDp, 0.0001f)
        val notch = settings.copy(notch = true, fineNotchOffsetY = 27)
        val resized = notch.withCalibrationHeight(800)
        assertEquals(80f, resized.heightDp, 0.0001f)
        assertEquals(notch.topOffsetDp, resized.topOffsetDp, 0.0001f)
    }
}
