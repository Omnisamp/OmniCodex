package com.omni.codex.config

import org.bukkit.configuration.file.FileConfiguration

enum class UnknownEntryMode { HIDDEN, SILHOUETTE, NAME_ONLY }

data class UpdateCheckerSettings(
    val enabled: Boolean = true,
    val modrinthProjectId: String = "omnicodex",
    val spigotResourceId: Int = 0
)

data class CodexConfig(
    val databaseFile: String,
    val creativeObserve: Boolean,
    val unknownEntryMode: UnknownEntryMode,
    val inventoryScanDebounceMillis: Long,
    val deathDedupeTtlMillis: Long,
    val maxLoadingObservations: Int,
    val shutdownTimeoutSeconds: Long,
    val debug: Boolean,
    val updateChecker: UpdateCheckerSettings = UpdateCheckerSettings()
) {
    companion object {
        fun from(config: FileConfiguration): CodexConfig = CodexConfig(
            databaseFile = config.getString("database-file", "data/codex.db")!!,
            creativeObserve = config.getBoolean("creative-observe", false),
            unknownEntryMode = runCatching {
                UnknownEntryMode.valueOf(config.getString("unknown-entry-mode", "SILHOUETTE")!!.uppercase())
            }.getOrDefault(UnknownEntryMode.SILHOUETTE),
            inventoryScanDebounceMillis = config.getLong("inventory-scan-debounce-millis", 250L).coerceAtLeast(0L),
            deathDedupeTtlMillis = config.getLong("death-dedupe-ttl-millis", 5000L).coerceAtLeast(100L),
            maxLoadingObservations = config.getInt("max-loading-observations", 128).coerceIn(8, 2048),
            shutdownTimeoutSeconds = config.getLong("shutdown-timeout-seconds", 10L).coerceIn(1L, 60L),
            debug = config.getBoolean("debug", false),
            updateChecker = UpdateCheckerSettings(
                enabled = config.getBoolean("update-checker.enabled", true),
                modrinthProjectId = (config.getString("update-checker.modrinth-project-id", "omnicodex") ?: "omnicodex").trim(),
                spigotResourceId = config.getInt("update-checker.spigot-resource-id", 0).coerceAtLeast(0)
            )
        )
    }
}
