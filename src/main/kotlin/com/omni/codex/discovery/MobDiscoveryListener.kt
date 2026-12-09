package com.omni.codex.discovery

import com.omni.codex.api.EntryKey
import com.omni.codex.api.SourceContext
import com.omni.codex.state.DiscoveryService
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDeathEvent

class MobDiscoveryListener(
    private val discovery: DiscoveryService,
    ttlMillis: Long
) : Listener {
    private val dedupe = DiscoveryDedupeCache(ttlMillis)

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDeath(event: EntityDeathEvent) {
        val killer = event.entity.killer ?: return
        if (!dedupe.shouldProcess(event.entity.uniqueId)) return
        discovery.discover(
            killer.uniqueId,
            EntryKey.mobVanilla(event.entity.type.name),
            SourceContext("entity-death", event.entity.uniqueId.toString())
        )
    }

    fun markProcessed(entityUuid: java.util.UUID): Boolean = dedupe.shouldProcess(entityUuid)

    fun discoverMythic(entityUuid: java.util.UUID, killer: Player, internalName: String) {
        if (!dedupe.shouldProcess(entityUuid)) return
        discovery.discover(killer.uniqueId, EntryKey.mobMythic(internalName), SourceContext("mythic-mobs-death", entityUuid.toString()))
    }
}
