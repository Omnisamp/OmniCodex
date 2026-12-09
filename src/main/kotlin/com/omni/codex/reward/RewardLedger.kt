package com.omni.codex.reward

import com.omni.codex.api.CodexEntryKind
import com.omni.codex.api.RewardEntitlement
import com.omni.codex.api.RewardDefinition
import com.omni.codex.catalog.BundleDefinition
import com.omni.codex.catalog.CatalogRegistry
import com.omni.codex.catalog.MilestoneDefinition
import com.omni.codex.state.ProgressCalculator
import java.util.UUID

data class RewardReconciliation(
    val rewards: List<RewardEntitlement>,
    val completedBundles: Map<String, List<String>>,
    val completedMilestones: Map<String, List<String>>
)

class RewardLedger(private val registryProvider: () -> CatalogRegistry) {
    private val progress = ProgressCalculator(registryProvider)

    fun reconcile(playerUuid: UUID, discoveries: Set<String>, existingRewardKeys: Set<String>): RewardReconciliation {
        val registry = registryProvider()
        val rewards = mutableListOf<RewardEntitlement>()
        val completedBundles = linkedMapOf<String, MutableList<String>>()
        val completedMilestones = linkedMapOf<String, MutableList<String>>()

        registry.bundles.values.forEach { bundle ->
            if (!progress.bundleComplete(discoveries, bundle)) return@forEach
            val newKeys = mutableListOf<String>()
            bundle.rewards.forEach { definition ->
                if (definition.rewardKey !in existingRewardKeys && rewards.none { it.rewardKey == definition.rewardKey }) {
                    rewards += entitlement(playerUuid, definition)
                    newKeys += definition.rewardKey
                }
            }
            if (newKeys.isNotEmpty()) completedBundles[bundle.id] = newKeys
        }

        registry.milestones.values.forEach { milestone ->
            val scope = when (milestone.kind) {
                CodexEntryKind.ITEM -> com.omni.codex.api.ProgressScope.ITEM
                CodexEntryKind.MOB -> com.omni.codex.api.ProgressScope.MOB
                CodexEntryKind.CONTENT -> com.omni.codex.api.ProgressScope.CONTENT
                null -> com.omni.codex.api.ProgressScope.ALL
            }
            val count = progress.countScope(discoveries, scope, milestone.category)
            if (count < milestone.threshold) return@forEach
            val newKeys = mutableListOf<String>()
            milestone.rewards.forEach { definition ->
                if (definition.rewardKey !in existingRewardKeys && rewards.none { it.rewardKey == definition.rewardKey }) {
                    rewards += entitlement(playerUuid, definition)
                    newKeys += definition.rewardKey
                }
            }
            if (newKeys.isNotEmpty()) completedMilestones[milestone.id] = newKeys
        }
        return RewardReconciliation(rewards, completedBundles, completedMilestones)
    }

    private fun entitlement(playerUuid: UUID, definition: RewardDefinition): RewardEntitlement = RewardEntitlement(
        playerUuid = playerUuid,
        rewardKey = definition.rewardKey,
        type = definition.type,
        payload = RewardPayload.encode(definition),
        state = com.omni.codex.api.RewardState.PENDING,
        createdAt = System.currentTimeMillis()
    )
}
