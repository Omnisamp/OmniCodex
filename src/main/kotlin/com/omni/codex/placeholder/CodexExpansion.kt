package com.omni.codex.placeholder

import com.omni.codex.OmniCodexPlugin
import com.omni.codex.api.ProgressScope
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.OfflinePlayer

class CodexExpansion(private val plugin: OmniCodexPlugin) : PlaceholderExpansion() {
    override fun getIdentifier(): String = "omnicodex"
    override fun getAuthor(): String = "SalyVn"
    override fun getVersion(): String = plugin.description.version
    override fun persist(): Boolean = true

    override fun onRequest(player: OfflinePlayer?, params: String): String {
        if (player == null) return "0"
        val progress = plugin.discovery.getPlayerProgress(player.uniqueId)
        return when {
            params == "discovered_total" -> progress.total.toString()
            params == "discovered_items" -> progress.items.toString()
            params == "discovered_mobs" -> progress.mobs.toString()
            params == "discovered_content" -> progress.content.toString()
            params == "pending_rewards" -> plugin.discovery.getPendingRewards(player.uniqueId).size.toString()
            params.startsWith("bundle_") && params.endsWith("_progress") -> {
                val id = params.removePrefix("bundle_").removeSuffix("_progress")
                val (found, total) = plugin.discovery.getBundleProgress(player.uniqueId, id)
                "$found/$total"
            }
            params.startsWith("bundle_") && params.endsWith("_complete") -> {
                val id = params.removePrefix("bundle_").removeSuffix("_complete")
                val bundle = plugin.catalog.bundles[id] ?: return "false"
                val (found, total) = plugin.discovery.getBundleProgress(player.uniqueId, id)
                val complete = when (bundle.completion.name) {
                    "THRESHOLD" -> bundle.threshold != null && found >= bundle.threshold
                    else -> total > 0 && found >= total
                }
                complete.toString()
            }
            params.startsWith("milestone_") && params.endsWith("_progress") -> {
                val id = params.removePrefix("milestone_").removeSuffix("_progress")
                val milestone = plugin.catalog.milestones[id] ?: return "0/0"
                val scope = when (milestone.kind) {
                    com.omni.codex.api.CodexEntryKind.ITEM -> ProgressScope.ITEM
                    com.omni.codex.api.CodexEntryKind.MOB -> ProgressScope.MOB
                    com.omni.codex.api.CodexEntryKind.CONTENT -> ProgressScope.CONTENT
                    null -> ProgressScope.ALL
                }
                val count = plugin.discovery.discoveries(player.uniqueId).count { key ->
                    plugin.catalog.entriesByKey[key]?.let { entry ->
                        (scope == ProgressScope.ALL || entry.key.kind.name == scope.name) &&
                            (milestone.category == null || entry.category == milestone.category)
                    } == true
                }
                "$count/${milestone.threshold}"
            }
            else -> "0"
        }
    }
}
