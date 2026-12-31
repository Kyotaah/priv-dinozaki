package com.kyotaah.dinozaki.data

import org.junit.Assert.assertEquals
import com.kyotaah.dinozaki.island.compactMediaDecorationRotation
import org.junit.Test

class LandscapeRotationTest {
    @Test fun landscapeDetectionUsesDisplayBoundsWhenConfigurationIsStale() {
        assertEquals(true, isLandscapeViewport(2400, 1080, false))
        assertEquals(false, isLandscapeViewport(1080, 2400, false))
        assertEquals(true, isLandscapeViewport(1080, 2400, true))
    }

    @Test fun newSettingsRotateTheWholeIslandAtCameraEdgeByDefault() {
        assertEquals(LandscapeMode.CAMERA, IslandSettings().landscape)
    }

    @Test fun allVisibleLandscapeModesRotateContentButHideDoesNot() {
        assertEquals(-90, landscapeContentRotation(true, LandscapeMode.CAMERA, -90))
        assertEquals(90, landscapeContentRotation(true, LandscapeMode.CAMERA, 90))
        assertEquals(-90, landscapeContentRotation(true, LandscapeMode.TOP, -90))
        assertEquals(90, landscapeContentRotation(true, LandscapeMode.TOP, 90))
        assertEquals(0, landscapeContentRotation(true, LandscapeMode.HIDE, -90))
        assertEquals(0, landscapeContentRotation(false, LandscapeMode.TOP, 90))
    }

    @Test fun onlyCameraModeMovesTheWindowToTheSideEdge() {
        assertEquals(-90, landscapePlacementRotation(true, LandscapeMode.CAMERA, -90))
        assertEquals(90, landscapePlacementRotation(true, LandscapeMode.CAMERA, 90))
        assertEquals(0, landscapePlacementRotation(true, LandscapeMode.TOP, 90))
        assertEquals(0, landscapePlacementRotation(true, LandscapeMode.HIDE, 90))
        assertEquals(0, landscapePlacementRotation(false, LandscapeMode.CAMERA, 90))
    }

    @Test fun cameraModeUsesTheActualLandscapeSide() {
        assertEquals(-90, landscapeContentRotation(true, LandscapeMode.CAMERA, -90))
        assertEquals(90, landscapeContentRotation(true, LandscapeMode.CAMERA, 90))
    }

    @Test fun compactArtworkAndEqualizerCounterRotateInsideUprightPill() {
        assertEquals(-90f, compactMediaDecorationRotation(90), 0f)
        assertEquals(90f, compactMediaDecorationRotation(-90), 0f)
        assertEquals(0f, compactMediaDecorationRotation(0), 0f)
    }

    @Test fun cameraModeUsesFallbackWhenOemReportsNoQuarterTurn() {
        assertEquals(-90, landscapeContentRotation(true, LandscapeMode.CAMERA, 0))
    }

    @Test fun topCenterAnchorRemainsCenteredForEitherRotationDirection() {
        val width = 2_400
        val pillCenter = 12 + 31 / 2f
        assertEquals(width / 2f - pillCenter,
            com.kyotaah.dinozaki.island.landscapeTopCenterTranslation(width, 31, 12, -90), 0.001f)
        assertEquals(-width / 2f + pillCenter,
            com.kyotaah.dinozaki.island.landscapeTopCenterTranslation(width, 31, 12, 90), 0.001f)
    }
}
