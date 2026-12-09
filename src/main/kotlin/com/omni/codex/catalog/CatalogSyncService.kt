package com.omni.codex.catalog

import com.omni.codex.api.EntryKey
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant

data class CatalogSyncResult(val success: Boolean, val count: Int, val message: String)

/** Generates suggestions in generated-entries.yml; entries.yml always remains owner-authored. */
class CatalogSyncService(private val plugin: JavaPlugin) {
    private val generatedFile = File(plugin.dataFolder, "generated-entries.yml")

    fun syncItems(): CatalogSyncResult {
        if (!Bukkit.getPluginManager().isPluginEnabled("MMOItems")) return CatalogSyncResult(false, 0, "MMOItems is not enabled.")
        return runCatching {
            val mmoItems = Class.forName("net.Indyuce.mmoitems.MMOItems")
            val instance = mmoItems.getField("plugin").get(null)
            val types = instance.javaClass.getMethod("getTypes").invoke(instance)
            val typeNames = types.javaClass.getMethod("getAllTypeNames").invoke(types) as? Iterable<*> ?: emptyList<Any>()
            val entries = typeNames.mapNotNull { it?.toString() }.flatMap { type ->
                val typeObject = runCatching { types.javaClass.getMethod("get", String::class.java).invoke(types, type) }.getOrNull() ?: return@flatMap emptyList()
                val templates = instance.javaClass.getMethod("getTemplates").invoke(instance)
                val ids = templates.javaClass.methods.firstOrNull { it.name == "getTemplateNames" && it.parameterTypes.size == 1 }
                    ?.invoke(templates, typeObject) as? Iterable<*> ?: emptyList<Any>()
                ids.mapNotNull { id -> id?.toString() }.map { id -> GeneratedEntry(EntryKey.itemMmo(type, id), type, id) }
            }
            write("MMOITEMS", entries)
        }.getOrElse { CatalogSyncResult(false, 0, "Could not read MMOItems: ${it.message ?: "unknown error"}") }
    }

    fun syncMobs(): CatalogSyncResult {
        if (!Bukkit.getPluginManager().isPluginEnabled("MythicMobs")) return CatalogSyncResult(false, 0, "MythicMobs is not enabled.")
        return runCatching {
            val api = Class.forName("io.lumine.mythic.bukkit.MythicBukkit")
            val instance = api.getMethod("inst").invoke(null)
            val manager = instance.javaClass.getMethod("getMobManager").invoke(instance)
            val rawNames: Iterable<*> = sequenceOf("getMobNames", "getMobTypes", "getMobs")
                .mapNotNull { method -> runCatching { manager.javaClass.getMethod(method).invoke(manager) }.getOrNull() as? Iterable<*> }
                .firstOrNull() ?: emptyList<Any>()
            val names = rawNames.mapNotNull { value -> resolveMobName(value) }
                .distinct()
                .map { id -> GeneratedEntry(EntryKey.mobMythic(id), null, id) }
                .toList()
            write("MYTHICMOBS", names)
        }.getOrElse { CatalogSyncResult(false, 0, "Could not read MythicMobs: ${it.message ?: "unknown error"}") }
    }

    private fun write(source: String, entries: List<GeneratedEntry>): CatalogSyncResult {
        val config = YamlConfiguration.loadConfiguration(generatedFile)
        val section = config.getConfigurationSection("entries")
        section?.getKeys(false)?.forEach { id ->
            if (config.getString("entries.$id.source")?.equals(source, true) == true) config.set("entries.$id", null)
        }
        config.set("generated-at", Instant.now().toString())
        entries.sortedBy { it.key.value }.forEach { entry ->
            val id = "generated-${source.lowercase()}-${slug(entry.key.value)}"
            val path = "entries.$id"
            config.set("$path.key", entry.key.value)
            config.set("$path.kind", entry.key.kind.name)
            config.set("$path.source", source)
            entry.type?.let { config.set("$path.type", it) }
            config.set("$path.id", entry.id)
            config.set("$path.display-name", title(entry.id))
            config.set("$path.icon", if (source == "MYTHICMOBS") Material.ZOMBIE_HEAD.name else Material.PAPER.name)
            config.set("$path.category", if (source == "MYTHICMOBS") "generated-mobs" else "generated-items")
            config.set("$path.tags", listOf("generated", source.lowercase()))
        }
        generatedFile.parentFile.mkdirs()
        val temp = File(generatedFile.parentFile, "${generatedFile.name}.tmp")
        config.save(temp)
        runCatching { Files.move(temp.toPath(), generatedFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
            .getOrElse { Files.move(temp.toPath(), generatedFile.toPath(), StandardCopyOption.REPLACE_EXISTING) }
        return CatalogSyncResult(true, entries.size, "Generated ${entries.size} $source entries in ${generatedFile.name}. Run /oc reload to activate them.")
    }

    private fun resolveMobName(value: Any?): String? = when (value) {
        null -> null
        is String -> value
        else -> sequenceOf("getInternalName", "getName").mapNotNull { method ->
            runCatching { value.javaClass.getMethod(method).invoke(value)?.toString() }.getOrNull()
        }.firstOrNull()
    }?.takeIf(String::isNotBlank)

    private fun slug(value: String): String = value.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
    private fun title(value: String): String = value.lowercase().split(Regex("[_-]+")).joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

    private data class GeneratedEntry(val key: EntryKey, val type: String?, val id: String)
}
