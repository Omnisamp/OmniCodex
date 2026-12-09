package com.omni.codex.catalog

import com.omni.codex.api.CatalogEntry
import com.omni.codex.api.CodexEntryKind
import com.omni.codex.api.EntryKey
import com.omni.codex.api.RewardDefinition
import com.omni.codex.api.RewardType
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File
import java.util.Locale

class CatalogConfigLoader(private val dataFolder: File) {
    fun load(previousRevision: Long = 0L): CatalogLoadResult {
        val issues = mutableListOf<CatalogIssue>()
        val entriesFile = File(dataFolder, "entries.yml")
        val bundlesFile = File(dataFolder, "bundles.yml")
        val milestonesFile = File(dataFolder, "milestones.yml")
        val generatedEntries = parseEntries(YamlConfiguration.loadConfiguration(File(dataFolder, "generated-entries.yml")), issues)
        val authoredEntries = parseEntries(YamlConfiguration.loadConfiguration(entriesFile), issues)
        val entries = mergeEntries(generatedEntries, authoredEntries)
        val bundles = parseBundles(YamlConfiguration.loadConfiguration(bundlesFile), entries, issues)
        val milestones = parseMilestones(YamlConfiguration.loadConfiguration(milestonesFile), issues)
        CatalogValidator.validate(entries, bundles, milestones, issues)
        if (issues.any { it.error }) return CatalogLoadResult(null, issues)
        val revision = previousRevision + 1L
        return CatalogLoadResult(CatalogRegistry(entries, bundles, milestones, revision), issues)
    }

    /** Hand-authored entries replace generated entries with the same canonical key. */
    private fun mergeEntries(generated: Map<String, CatalogEntry>, authored: Map<String, CatalogEntry>): Map<String, CatalogEntry> {
        val result = LinkedHashMap(generated)
        authored.values.forEach { entry ->
            result.entries.removeIf { (_, existing) -> existing.key.value == entry.key.value }
            result[entry.id] = entry
        }
        return result
    }

    private fun parseEntries(config: YamlConfiguration, issues: MutableList<CatalogIssue>): Map<String, CatalogEntry> {
        val section = config.getConfigurationSection("entries") ?: return emptyMap()
        val result = linkedMapOf<String, CatalogEntry>()
        section.getKeys(false).forEach { id ->
            val path = "entries.$id"
            val child = section.getConfigurationSection(id) ?: run {
                issues += CatalogIssue(path, true, "Entry must be a configuration section")
                return@forEach
            }
            runCatching {
                val key = EntryKey.parse(child.getString("key") ?: error("Missing key"))
                val kind = child.getString("kind")?.uppercase(Locale.ROOT)
                if (kind != null && kind != key.kind.name) error("kind does not match key")
                val icon = Material.matchMaterial(child.getString("icon", "BOOK")!!) ?: error("Unknown icon")
                val category = normalizeCatalogToken(child.getString("category", "general")!!)
                val keyType = key.parts.firstOrNull()
                result[id] = CatalogEntry(
                    id = id,
                    key = key,
                    displayName = child.getString("display-name", id)!!,
                    icon = icon,
                    category = category,
                    type = child.getString("type", keyType),
                    tier = child.getString("tier")?.uppercase(Locale.ROOT),
                    tags = child.getStringList("tags").map(::normalizeCatalogToken).toSet(),
                    description = child.getStringList("description")
                )
            }.onFailure { issues += CatalogIssue(path, true, it.message ?: "Invalid entry") }
        }
        return result
    }

    private fun parseBundles(
        config: YamlConfiguration,
        entries: Map<String, CatalogEntry>,
        issues: MutableList<CatalogIssue>
    ): Map<String, BundleDefinition> {
        val section = config.getConfigurationSection("bundles") ?: return emptyMap()
        val result = linkedMapOf<String, BundleDefinition>()
        section.getKeys(false).forEach { id ->
            val path = "bundles.$id"
            val child = section.getConfigurationSection(id) ?: run {
                issues += CatalogIssue(path, true, "Bundle must be a configuration section")
                return@forEach
            }
            runCatching {
                val selectors = parseSelectors(child.getConfigurationSection("selector"))
                val explicit = child.getStringList("entries")
                val completion = runCatching {
                    BundleCompletion.valueOf(child.getString("completion", "ALL")!!.uppercase(Locale.ROOT))
                }.getOrElse { error("completion must be ALL or THRESHOLD") }
                val rewards = parseRewards(child.getMapList("rewards"), "bundle:$id")
                val resolved = BundleMatcher.resolve(entries, explicit, selectors)
                result[id] = BundleDefinition(
                    id = id,
                    displayName = child.getString("display-name", id)!!,
                    category = normalizeCatalogToken(child.getString("category", "general")!!),
                    explicitEntryIds = explicit,
                    selectors = selectors,
                    completion = completion,
                    threshold = child.getInt("threshold").takeIf { child.contains("threshold") },
                    rewards = rewards,
                    resolvedEntryIds = resolved
                )
            }.onFailure { issues += CatalogIssue(path, true, it.message ?: "Invalid bundle") }
        }
        return result
    }

    private fun parseMilestones(config: YamlConfiguration, issues: MutableList<CatalogIssue>): Map<String, MilestoneDefinition> {
        val section = config.getConfigurationSection("milestones") ?: return emptyMap()
        val result = linkedMapOf<String, MilestoneDefinition>()
        section.getKeys(false).forEach { id ->
            val path = "milestones.$id"
            val child = section.getConfigurationSection(id) ?: run {
                issues += CatalogIssue(path, true, "Milestone must be a configuration section")
                return@forEach
            }
            runCatching {
                val scope = child.getString("scope", "ALL")!!.uppercase(Locale.ROOT)
                val kind = scope.takeIf { it in setOf("ITEM", "MOB", "CONTENT") }?.let(CodexEntryKind::valueOf)
                val rewards = parseRewards(child.getMapList("rewards"), "milestone:$id")
                result[id] = MilestoneDefinition(
                    id = id,
                    displayName = child.getString("display-name", id)!!,
                    scope = scope,
                    kind = kind,
                    category = child.getString("category")?.let(::normalizeCatalogToken),
                    threshold = child.getInt("threshold"),
                    rewards = rewards
                )
            }.onFailure { issues += CatalogIssue(path, true, it.message ?: "Invalid milestone") }
        }
        return result
    }

    private fun parseSelectors(section: ConfigurationSection?): List<SelectorCondition> {
        if (section == null) return emptyList()
        return section.getMapList("all").mapNotNull { map ->
            val field = map["field"]?.toString()?.trim() ?: return@mapNotNull null
            val equals = map["equals"]?.toString()
            val contains = map["contains"]?.toString()
            when {
                equals != null -> SelectorCondition(field, "equals", equals)
                contains != null -> SelectorCondition(field, "contains", contains)
                else -> SelectorCondition(field, "equals", "")
            }
        }
    }

    private fun parseRewards(maps: List<Map<*, *>>, namespace: String): List<RewardDefinition> = maps.map { map ->
        val id = map["id"]?.toString()?.trim() ?: error("Reward ID is missing")
        val type = RewardType.valueOf((map["type"]?.toString() ?: "MESSAGE").uppercase(Locale.ROOT))
        RewardDefinition(
            id = "$namespace:$id",
            type = type,
            value = map["value"]?.toString() ?: "",
            amount = (map["amount"]?.toString()?.toIntOrNull() ?: 1).coerceAtLeast(1),
            material = map["material"]?.toString()?.uppercase(Locale.ROOT)
        )
    }
}
