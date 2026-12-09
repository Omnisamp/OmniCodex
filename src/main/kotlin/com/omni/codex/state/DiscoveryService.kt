package com.omni.codex.state

import com.omni.codex.api.CodexBundleCompletedEvent
import com.omni.codex.api.CodexDiscoveryEvent
import com.omni.codex.api.CodexEntryKind
import com.omni.codex.api.CodexMilestoneCompletedEvent
import com.omni.codex.api.EntryKey
import com.omni.codex.api.OmniCodexAPI
import com.omni.codex.api.ProgressSnapshot
import com.omni.codex.api.RewardEntitlement
import com.omni.codex.api.SourceContext
import com.omni.codex.catalog.CatalogRegistry
import com.omni.codex.reward.RewardDeliveryService
import com.omni.codex.reward.RewardLedger
import com.omni.codex.storage.CachedPlayerState
import com.omni.codex.storage.CodexDatabase
import com.omni.codex.storage.PlayerStateCache
import com.omni.codex.storage.QueuedObservation
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID

class DiscoveryService(
    private val plugin: JavaPlugin,
    private val database: CodexDatabase,
    private val cache: PlayerStateCache,
    private val registryProvider: () -> CatalogRegistry,
    private val rewardLedger: RewardLedger,
    private val rewardDelivery: RewardDeliveryService,
    private val maxLoadingObservations: Int
) : OmniCodexAPI {
    private val progress = ProgressCalculator(registryProvider)

    fun onJoin(player: Player) {
        val state = cache.getOrCreate(player.uniqueId)
        requestLoad(state)
    }

    fun onQuit(player: Player) {
        cache.remove(player.uniqueId)
    }

    private fun requestLoad(state: CachedPlayerState) {
        if (state.loadRequested) return
        state.loadRequested = true
        database.loadPlayer(state.playerUuid).whenComplete { snapshot, error ->
            Bukkit.getGlobalRegionScheduler().run(plugin) {
                if (error != null || snapshot == null) {
                    state.loading = false
                    plugin.logger.warning("Could not load OmniCodex state for ${state.playerUuid}: ${error?.message}")
                    processQueued(state)
                } else {
                    state.discoveries += snapshot.discoveries
                    snapshot.rewards.forEach { state.rewards[it.rewardKey] = it }
                    state.loading = false
                    reconcileRewards(state)
                    processQueued(state)
                }
            }
        }
    }

    /** Must be called on the Bukkit main thread. */
    override fun discover(playerUuid: UUID, entryKey: EntryKey, sourceContext: SourceContext): Boolean {
        val canonical = entryKey.value
        if (registryProvider().entriesByKey[canonical] == null) return false
        val state = cache.getOrCreate(playerUuid)
        if (state.loading) {
            if (state.queuedObservations.size < maxLoadingObservations) {
                state.queuedObservations.addLast(QueuedObservation(canonical, sourceContext))
            }
            requestLoad(state)
            return false
        }
        if (!state.discoveries.add(canonical)) return false
        database.insertDiscovery(playerUuid, canonical, sourceContext).exceptionally { error ->
            plugin.logger.warning("Could not persist discovery $canonical for $playerUuid: ${error.message}")
            false
        }
        reconcileRewards(state)
        Bukkit.getPluginManager().callEvent(CodexDiscoveryEvent(playerUuid, entryKey, sourceContext, true))
        Bukkit.getPlayer(playerUuid)?.sendMessage("§8[§5OmniCodex§8] §aDiscovered §f${registryProvider().entriesByKey[canonical]?.displayName ?: canonical}§a!")
        return true
    }

    private fun processQueued(state: CachedPlayerState) {
        val queued = state.queuedObservations.toList()
        state.queuedObservations.clear()
        queued.forEach { queuedObservation ->
            runCatching { discover(state.playerUuid, EntryKey.parse(queuedObservation.entryKey), queuedObservation.source) }
        }
    }

    private fun reconcileRewards(state: CachedPlayerState) {
        val reconciliation = rewardLedger.reconcile(state.playerUuid, state.discoveries, state.rewards.keys.toSet())
        reconciliation.rewards.forEach { entitlement ->
            state.rewards[entitlement.rewardKey] = entitlement
            database.insertReward(entitlement).exceptionally { error ->
                plugin.logger.warning("Could not persist reward ${entitlement.rewardKey}: ${error.message}")
                false
            }
        }
        reconciliation.completedBundles.forEach { (bundleId, keys) ->
            Bukkit.getPluginManager().callEvent(CodexBundleCompletedEvent(state.playerUuid, bundleId, registryProvider().revision, keys))
        }
        reconciliation.completedMilestones.forEach { (milestoneId, keys) ->
            val threshold = registryProvider().milestones[milestoneId]?.threshold ?: return@forEach
            Bukkit.getPluginManager().callEvent(CodexMilestoneCompletedEvent(state.playerUuid, milestoneId, threshold, keys))
        }
    }

    fun grant(playerUuid: UUID, reference: String): Boolean {
        val entry = registryProvider().resolveEntry(reference) ?: return false
        val state = cache.get(playerUuid)
        if (state == null || state.loading) return false
        return discover(playerUuid, entry.key, SourceContext("admin-grant", reference))
    }

    fun unlockSampleEntries(playerUuid: UUID, maxPerCategory: Int = 1): Int {
        val state = cache.get(playerUuid) ?: return 0
        if (state.loading) return 0
        val registry = registryProvider()
        val chosen = registry.categories().flatMap { category ->
            registry.entries.values
                .filter { it.category.equals(category, true) }
                .sortedBy { it.id }
                .filterNot { state.discoveries.contains(it.key.value) }
                .take(maxPerCategory.coerceAtLeast(1))
        }
        var unlocked = 0
        chosen.forEach { entry ->
            if (discover(playerUuid, entry.key, SourceContext("admin-sample", entry.id))) {
                unlocked++
            }
        }
        return unlocked
    }

    fun reset(playerUuid: UUID, reference: String): Boolean {
        val entry = registryProvider().resolveEntry(reference) ?: return false
        val state = cache.get(playerUuid) ?: return false
        if (state.loading || !state.discoveries.remove(entry.key.value)) return false
        database.deleteDiscovery(playerUuid, entry.key.value)
        return true
    }

    fun reconcileAll() {
        cache.all().filter { !it.loading }.forEach(::reconcileRewards)
    }

    override fun isDiscovered(playerUuid: UUID, entryKey: EntryKey): Boolean =
        cache.get(playerUuid)?.discoveries?.contains(entryKey.value) == true

    override fun getPlayerProgress(playerUuid: UUID): ProgressSnapshot =
        progress.snapshot(cache.get(playerUuid)?.discoveries.orEmpty())

    override fun getBundleProgress(playerUuid: UUID, bundleId: String): Pair<Int, Int> {
        val bundle = registryProvider().bundles[bundleId] ?: return 0 to 0
        return progress.bundleProgress(cache.get(playerUuid)?.discoveries.orEmpty(), bundle)
    }

    override fun getPendingRewards(playerUuid: UUID): List<RewardEntitlement> = rewardDelivery.pending(playerUuid)

    fun discoveries(playerUuid: UUID): Set<String> = cache.get(playerUuid)?.discoveries?.toSet().orEmpty()
    fun state(playerUuid: UUID): CachedPlayerState? = cache.get(playerUuid)
}
