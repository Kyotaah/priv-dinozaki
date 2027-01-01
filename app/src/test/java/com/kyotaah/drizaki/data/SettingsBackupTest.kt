package com.kyotaah.drizaki.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SettingsBackupTest {
    @Test fun newBackupsUseTheRizakiMarker() {
        val raw = SettingsBackupCodec.encode(IslandSettings(), ExtraSettings())
        assertEquals(true, raw.contains("\"app\":\"Rizaki\""))
    }

    @Test fun legacyDynamic RizakiBackupsRemainImportable() {
        val raw = SettingsBackupCodec.encode(IslandSettings(), ExtraSettings())
            .replace("\"app\":\"Rizaki\"", "\"app\":\"Dynamic Rizaki\"")
        val restored = SettingsBackupCodec.decode(raw)
        assertEquals(IslandSettings(), restored.settings)
    }

    @Test fun completeSettingsRoundTripThroughVersionedBackup() {
        val original = IslandSettings(
            width = 142,
            height = 39,
            activeExtra = 9,
            fineHeight = 417,
            liquidGlass = true,
            cardMaterialOverride = IslandMaterial.FROSTED,
            pillGlassBlurStrengthOverride = 22,
            cardGlassBlurStrengthOverride = 81,
            gameMode = true,
            quickActions = listOf(QuickAction.TIMER, QuickAction.FLASHLIGHT),
        )
        val extras = ExtraSettings(
            controls = true,
            apps = listOf("com.example.music"),
            weatherEnabled = true,
            weatherCity = "Manila",
            latitude = 14.5995,
            longitude = 120.9842,
            briefEnabled = true,
        )
        val raw = SettingsBackupCodec.encode(original, extras)
        val restored = SettingsBackupCodec.decode(raw)
        assertEquals(original, restored.settings)
        assertEquals(extras, restored.extras)
    }

    @Test fun backupRejectsFilesThatAreNotRizakiBackups() {
        assertThrows(IllegalArgumentException::class.java) {
            SettingsBackupCodec.decode("""{"app":"OtherApp","formatVersion":1,"createdAtEpochMillis":0,"settings":{},"extras":{}}""")
        }
    }

    @Test fun backupRejectsUnsupportedFormatVersions() {
        val raw = SettingsBackupCodec.encode(IslandSettings(), ExtraSettings())
            .replace("\"formatVersion\":1", "\"formatVersion\":99")
        assertThrows(IllegalArgumentException::class.java) { SettingsBackupCodec.decode(raw) }
    }

    @Test fun backupRejectsOversizedInputBeforeParsing() {
        val raw = " ".repeat(SettingsBackupCodec.MAX_BACKUP_BYTES + 1)
        assertThrows(IllegalArgumentException::class.java) { SettingsBackupCodec.decode(raw) }
    }
}
