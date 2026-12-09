package com.omni.codex.discovery

import com.omni.codex.state.DiscoveryService
import org.bukkit.Bukkit
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.plugin.EventExecutor
import org.bukkit.plugin.java.JavaPlugin

class MythicMobsAdapter(
    private val plugin: JavaPlugin,
    private val mobDiscovery: MobDiscoveryListener,
    private val discovery: DiscoveryService
) {
    fun register(): Boolean {
        if (!Bukkit.getPluginManager().isPluginEnabled("MythicMobs")) return false
        return runCatching {
            val eventClass = Class.forName("io.lumine.mythic.bukkit.events.MythicMobDeathEvent").asSubclass(Event::class.java)
            val listener = object : Listener {}
            val executor = EventExecutor { _, event -> handle(event) }
            Bukkit.getPluginManager().registerEvent(eventClass, listener, EventPriority.HIGH, executor, plugin)
            true
        }.getOrElse {
            plugin.logger.warning("MythicMobs adapter disabled: ${it.message}")
            false
        }
    }

    private fun handle(event: Event) {
        val entity = invoke(event, "getEntity") as? Entity ?: return
        val killer = invoke(event, "getKiller") as? Player ?: return
        val mobType = invoke(event, "getMobType") ?: invoke(event, "getMob") ?: return
        val internalName = invokeString(mobType, "getInternalName", "getName", "getTypeName") ?: return
        mobDiscovery.discoverMythic(entity.uniqueId, killer, internalName)
    }

    private fun invoke(target: Any, method: String): Any? = runCatching { target.javaClass.getMethod(method).invoke(target) }.getOrNull()
    private fun invokeString(target: Any, vararg methods: String): String? = methods.asSequence()
        .mapNotNull { invoke(target, it)?.toString()?.takeIf(String::isNotBlank) }
        .firstOrNull()
}
