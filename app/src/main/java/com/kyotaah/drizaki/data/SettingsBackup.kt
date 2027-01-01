package com.kyotaah.drizaki.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Versioned, portable copy of the user's complete Dynamic Rizaki settings. */
@Serializable
internal data class RizakiSettingsBackup(
    val app: String,
    val formatVersion: Int,
    val createdAtEpochMillis: Long,
    val settings: IslandSettings,
    val extras: ExtraSettings,
)

internal object SettingsBackupCodec {
    const val MAX_BACKUP_BYTES = 1_048_576
    private const val APP_MARKER = "Rizaki"
    private const val LEGACY_APP_MARKER = "Dynamic Rizaki"
    private const val FORMAT_VERSION = 1

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    fun encode(settings: IslandSettings, extras: ExtraSettings): String {
        val backup = RizakiSettingsBackup(
            app = APP_MARKER,
            formatVersion = FORMAT_VERSION,
            createdAtEpochMillis = System.currentTimeMillis(),
            settings = settings,
            extras = extras,
        )
        return json.encodeToString(backup)
    }

    fun decode(raw: String): RizakiSettingsBackup {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) {
            "Backup file is larger than 1 MB"
        }
        val backup = json.decodeFromString<RizakiSettingsBackup>(raw)
        require(backup.app == APP_MARKER || backup.app == LEGACY_APP_MARKER) { "This file is not a Rizaki settings backup" }
        require(backup.formatVersion == FORMAT_VERSION) { "This backup version is not supported" }
        return backup
    }
}
