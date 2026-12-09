package com.omni.codex.discovery

import com.omni.codex.api.SourceContext
import com.omni.codex.config.CodexConfig
import com.omni.codex.state.DiscoveryService
import org.bukkit.GameMode
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class ItemObservationService(
    private val plugin: JavaPlugin,
    private val config: CodexConfig,
    private val discovery: DiscoveryService,
    private val resolver: ItemIdentityResolver = ItemIdentityResolver()
) {
    private val lastScan = ConcurrentHashMap<UUID, Long>()

    fun observe(player: Player, item: ItemStack, source: String, reference: String? = null) {
        if (!shouldObserve(player, source)) return
        resolver.resolve(item)?.let { discovery.discover(player.uniqueId, it, SourceContext(source, reference)) }
    }

    fun scan(player: Player, source: String = "inventory-observed") {
        if (!shouldObserve(player, source)) return
        val now = System.currentTimeMillis()
        val previous = lastScan.put(player.uniqueId, now)
        if (previous != null && now - previous < config.inventoryScanDebounceMillis) return
        player.inventory.contents.filterNotNull().forEach { observe(player, it, source) }
    }

    private fun shouldObserve(player: Player, source: String): Boolean {
        if (player.gameMode == GameMode.CREATIVE && !config.creativeObserve && source != "admin-grant") return false
        return true
    }
}
