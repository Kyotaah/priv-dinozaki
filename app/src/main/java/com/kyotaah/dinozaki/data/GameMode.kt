package com.kyotaah.dinozaki.data

import android.content.pm.ApplicationInfo

/** Only apps explicitly categorized by Android as games activate automatic game mode. */
internal fun isAndroidGameCategory(category: Int): Boolean =
    category == ApplicationInfo.CATEGORY_GAME

/** Apply performance-only changes to a transient settings copy; saved preferences stay untouched. */
internal fun IslandSettings.forGameMode(active: Boolean): IslandSettings =
    if (gameMode && active) copy(
        reduceEffects = true,
        pillMaterialOverride = IslandMaterial.PLAIN,
        cardMaterialOverride = IslandMaterial.PLAIN,
    ) else this
