package com.omni.codex.discovery

import com.omni.codex.state.DiscoveryService
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityPickupItemEvent
import org.bukkit.event.inventory.CraftItemEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.java.JavaPlugin

class ItemDiscoveryListener(
    private val plugin: JavaPlugin,
    private val discovery: DiscoveryService,
    private val observations: ItemObservationService
) : Listener {
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onPickup(event: EntityPickupItemEvent) {
        val player = event.entity as? Player ?: return
        observations.observe(player, event.item.itemStack, "item-pickup", event.item.uniqueId.toString())
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        scheduleScan(player, "inventory-click")
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        scheduleScan(player, "inventory-drag")
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onCraft(event: CraftItemEvent) {
        val player = event.whoClicked as? Player ?: return
        event.currentItem?.let { observations.observe(player, it, "item-craft") }
        scheduleScan(player, "item-craft")
    }

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        discovery.onJoin(event.player)
        scheduleScan(event.player, "player-join", 2L)
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        discovery.onQuit(event.player)
    }

    private fun scheduleScan(player: Player, source: String, delay: Long = 1L) {
        player.scheduler.runDelayed(plugin, { if (player.isOnline) observations.scan(player, source) }, null, delay.coerceAtLeast(1L))
    }
}
