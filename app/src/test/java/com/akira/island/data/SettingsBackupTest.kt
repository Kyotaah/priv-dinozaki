package com.akira.island.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SettingsBackupTest {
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
        val raw = SettingsBackupCodec.encode(original)
        val restored = SettingsBackupCodec.decode(raw)
        assertEquals(original, restored)
    }

    @Test fun backupRejectsFilesThatAreNotDinozakiBackups() {
        assertThrows(IllegalArgumentException::class.java) {
            SettingsBackupCodec.decode("""{"app":"OtherApp","formatVersion":1,"createdAtEpochMillis":0,"settings":{}}""")
        }
    }

    @Test fun backupRejectsUnsupportedFormatVersions() {
        val raw = SettingsBackupCodec.encode(IslandSettings())
            .replace("\"formatVersion\":1", "\"formatVersion\":99")
        assertThrows(IllegalArgumentException::class.java) { SettingsBackupCodec.decode(raw) }
    }

    @Test fun backupRejectsOversizedInputBeforeParsing() {
        val raw = " ".repeat(SettingsBackupCodec.MAX_BACKUP_BYTES + 1)
        assertThrows(IllegalArgumentException::class.java) { SettingsBackupCodec.decode(raw) }
    }
}
