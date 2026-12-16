package com.akira.island.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LandscapeRotationTest {
    @Test fun newSettingsRotateTheWholeIslandAtCameraEdgeByDefault() {
        assertEquals(LandscapeMode.CAMERA, IslandSettings().landscape)
    }

    @Test fun hideAndTopCenterDoNotApplyTheCameraEdgeRotation() {
        assertEquals(0, landscapeContentRotation(true, LandscapeMode.HIDE, -90))
        assertEquals(0, landscapeContentRotation(true, LandscapeMode.TOP, 90))
        assertEquals(0, landscapeContentRotation(false, LandscapeMode.CAMERA, -90))
    }

    @Test fun cameraModeUsesTheActualLandscapeSide() {
        assertEquals(-90, landscapeContentRotation(true, LandscapeMode.CAMERA, -90))
        assertEquals(90, landscapeContentRotation(true, LandscapeMode.CAMERA, 90))
    }

    @Test fun cameraModeUsesFallbackWhenOemReportsNoQuarterTurn() {
        assertEquals(-90, landscapeContentRotation(true, LandscapeMode.CAMERA, 0))
    }
}
