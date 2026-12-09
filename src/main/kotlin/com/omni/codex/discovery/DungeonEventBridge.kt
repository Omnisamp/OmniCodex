package com.omni.codex.discovery

import com.omni.codex.api.EntryKey
import com.omni.codex.api.SourceContext
import com.omni.codex.state.DiscoveryService
import org.bukkit.Bukkit
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.plugin.EventExecutor
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID

class DungeonEventBridge(
    private val plugin: JavaPlugin,
    private val discovery: DiscoveryService
) {
    fun register(): Boolean {
        if (!Bukkit.getPluginManager().isPluginEnabled("OmniDungeon")) return false
        return runCatching {
            val eventClass = Class.forName("com.salydeptrai.omnidungeon.api.DungeonCompleteEvent").asSubclass(Event::class.java)
            val listener = object : Listener {}
            Bukkit.getPluginManager().registerEvent(
                eventClass,
                listener,
                EventPriority.MONITOR,
                EventExecutor { _, event -> handle(event) },
                plugin
            )
            true
        }.getOrElse {
            plugin.logger.warning("OmniDungeon adapter disabled: ${it.message}")
            false
        }
    }

    private fun handle(event: Event) {
        val dungeonId = invoke(event, "getDungeonId")?.toString()?.takeIf(String::isNotBlank) ?: return
        val rank = (invoke(event, "getRank") ?: invoke(event, "getDifficulty"))?.toString().orEmpty()
        val players = (invoke(event, "getPlayerUUIDs") as? Set<*>)?.filterIsInstance<UUID>().orEmpty()
        if (players.isEmpty()) return
        val key = EntryKey.content("OMNIDUNGE", dungeonId, rank.ifBlank { "DEFAULT" })
        players.forEach { discovery.discover(it, key, SourceContext("omnidungeon-complete", dungeonId)) }
    }

    private fun invoke(target: Any, method: String): Any? = runCatching { target.javaClass.getMethod(method).invoke(target) }.getOrNull()
}
