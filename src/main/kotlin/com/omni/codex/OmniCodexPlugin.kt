package com.omni.codex

import com.omni.codex.admin.AdminAuditLog
import com.omni.codex.catalog.CatalogConfigLoader
import com.omni.codex.catalog.CatalogIssue
import com.omni.codex.catalog.CatalogRegistry
import com.omni.codex.catalog.CatalogSyncService
import com.omni.codex.command.OmniCodexCommand
import com.omni.codex.config.CodexConfig
import com.omni.codex.discovery.DungeonEventBridge
import com.omni.codex.discovery.ItemDiscoveryListener
import com.omni.codex.discovery.ItemObservationService
import com.omni.codex.discovery.MobDiscoveryListener
import com.omni.codex.discovery.MythicMobsAdapter
import com.omni.codex.placeholder.CodexExpansion
import com.omni.codex.reward.RewardDeliveryService
import com.omni.codex.reward.RewardLedger
import com.omni.codex.state.DiscoveryService
import com.omni.codex.storage.PlayerStateCache
import com.omni.codex.storage.SqliteCodexDatabase
import com.omni.codex.update.UpdateChecker
import org.bukkit.ChatColor
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import java.io.File

class OmniCodexPlugin : JavaPlugin() {
    companion object {
        lateinit var instance: OmniCodexPlugin
            private set
    }

    lateinit var codexConfig: CodexConfig
        private set
    lateinit var catalog: CatalogRegistry
        private set
    lateinit var database: SqliteCodexDatabase
        private set
    lateinit var discovery: DiscoveryService
        private set
    lateinit var rewardDelivery: RewardDeliveryService
        private set
    lateinit var catalogSync: CatalogSyncService
        private set
    lateinit var auditLog: AdminAuditLog
        private set
    lateinit var updateChecker: UpdateChecker
        private set
    var lastCatalogIssues: List<CatalogIssue> = emptyList()
        private set

    private lateinit var messages: YamlConfiguration
    private var placeholderExpansion: CodexExpansion? = null

    override fun onEnable() {
        instance = this
        saveDefaultConfig()
        saveBundled("entries.yml")
        saveBundled("bundles.yml")
        saveBundled("milestones.yml")
        saveBundled("messages.yml")
        codexConfig = CodexConfig.from(config)
        messages = YamlConfiguration.loadConfiguration(File(dataFolder, "messages.yml"))

        database = SqliteCodexDatabase(File(dataFolder, codexConfig.databaseFile))
        if (!runCatching { database.open() }.isSuccess) {
            logger.severe("Could not open OmniCodex SQLite database; plugin will be disabled.")
            server.pluginManager.disablePlugin(this)
            return
        }

        val initial = CatalogConfigLoader(dataFolder).load()
        catalog = initial.registry ?: CatalogRegistry(emptyMap(), emptyMap(), emptyMap(), 1L)
        lastCatalogIssues = initial.issues
        if (!initial.valid) logCatalogIssues(initial.issues)

        val cache = PlayerStateCache(codexConfig.maxLoadingObservations)
        val ledger = RewardLedger { catalog }
        rewardDelivery = RewardDeliveryService(this, database, cache)
        discovery = DiscoveryService(this, database, cache, { catalog }, ledger, rewardDelivery, codexConfig.maxLoadingObservations)
        catalogSync = CatalogSyncService(this)
        auditLog = AdminAuditLog(File(dataFolder, "logs/admin-audit.log"))
        updateChecker = UpdateChecker(this, codexConfig.updateChecker)

        val observationService = ItemObservationService(this, codexConfig, discovery)
        server.pluginManager.registerEvents(ItemDiscoveryListener(this, discovery, observationService), this)

        val mobListener = MobDiscoveryListener(discovery, codexConfig.deathDedupeTtlMillis)
        server.pluginManager.registerEvents(mobListener, this)
        server.pluginManager.registerEvents(updateChecker, this)
        val mythicEnabled = MythicMobsAdapter(this, mobListener, discovery).register()
        val dungeonEnabled = DungeonEventBridge(this, discovery).register()

        getCommand("omnicodex")?.let { command ->
            val executor = OmniCodexCommand(this)
            command.setExecutor(executor)
            command.tabCompleter = executor
        }

        if (server.pluginManager.isPluginEnabled("PlaceholderAPI")) {
            placeholderExpansion = CodexExpansion(this).also { it.register() }
        }
        updateChecker.checkAsync()
        logger.info("OmniCodex enabled: ${catalog.entries.size} entries, ${catalog.bundles.size} bundles, ${catalog.milestones.size} milestones")
        logger.info("Optional adapters: MythicMobs=$mythicEnabled, OmniDungeon=$dungeonEnabled, PlaceholderAPI=${placeholderExpansion != null}")
    }

    override fun onDisable() {
        placeholderExpansion?.unregister()
        if (::auditLog.isInitialized) auditLog.shutdown(codexConfig.shutdownTimeoutSeconds)
        if (::database.isInitialized) database.shutdown(codexConfig.shutdownTimeoutSeconds)
        logger.info("OmniCodex disabled")
    }

    fun reloadCatalog(): Boolean {
        reloadConfig()
        codexConfig = CodexConfig.from(config)
        messages = YamlConfiguration.loadConfiguration(File(dataFolder, "messages.yml"))
        if (::updateChecker.isInitialized) {
            updateChecker.updateSettings(codexConfig.updateChecker)
        }
        val result = CatalogConfigLoader(dataFolder).load(catalog.revision)
        lastCatalogIssues = result.issues
        if (!result.valid || result.registry == null) {
            logCatalogIssues(result.issues)
            return false
        }
        catalog = result.registry
        discovery.reconcileAll()
        logger.info("Catalog reloaded: ${catalog.entries.size} entries, ${catalog.bundles.size} bundles, ${catalog.milestones.size} milestones")
        return true
    }

    fun message(key: String, replacements: Map<String, String> = emptyMap()): String {
        var text = messages.getString(key, key) ?: key
        val prefix = messages.getString("prefix", "") ?: ""
        if (key != "prefix") text = prefix + text
        replacements.forEach { (name, value) -> text = text.replace("{$name}", value) }
        return ChatColor.translateAlternateColorCodes('&', text)
    }

    fun uiText(key: String, default: String, replacements: Map<String, String> = emptyMap()): String {
        var text = messages.getString(key, default) ?: default
        replacements.forEach { (name, value) -> text = text.replace("{$name}", value) }
        return ChatColor.translateAlternateColorCodes('&', text)
    }

    private fun saveBundled(name: String) {
        if (!File(dataFolder, name).exists()) saveResource(name, false)
    }

    private fun logCatalogIssues(issues: List<CatalogIssue>) {
        issues.forEach { issue -> logger.warning("${issue.path}: ${issue.message}") }
    }
}
